package com.projecthero.mod.dinocharge.zord;

import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind;
import com.projecthero.mod.mixin.LivingEntityAccessor;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.18.7: a Ranger's own rideable Zord (user: "add a way for the power rangers to summon and ride their megazords please by making
 * it hold Z or shift+hold Z"). Shift + hold Z calls it: it bursts up out of the ground ({@link #STATE_ARRIVING}, 3 s) and the Ranger
 * climbs on. It lasts until dismissed (Shift + hold Z again), has its own health (the rider is never hurt -- hits on the rider land
 * on the Zord), and if it is destroyed it leaves ({@link #STATE_WRECKED}) and the cooldown is longer ({@link Zords}).
 *
 * <h2>Movement: the rider's client simulates it</h2>
 * As with a horse (and the Hard-Light Mech): {@link #getControllingPassenger()} is the owner, so the rider's client is authoritative
 * for its movement; the server sends dashes and jumps to the rider alone ({@link #impulse}). The Para Zord flies ({@link #FLAG_FLYING}):
 * no gravity, it goes where the rider looks, Space climbs.
 *
 * <h2>Moves: the server</h2>
 * The rider's keys come to {@link ZordActions} through {@link Zords#handleKey}; clips are triggered server side (GeckoLib syncs them).
 * Never saved: logging out or changing dimension sends it home.
 */
public class ZordEntity extends Mob implements GeoEntity {
	public static final int STATE_ARRIVING = 0, STATE_ACTIVE = 1, STATE_DISMISSING = 2, STATE_WRECKED = 3, STATE_MERGING = 4;
	public static final int ARRIVE_TICKS = 60, MOUNT_AT = 44, DISMISS_TICKS = 30, WRECK_TICKS = 40, MERGE_TICKS = 50;

	public static final int FLAG_FLYING = 1, FLAG_CHARGING = 2, FLAG_SUPER = 4;

	/** One clip per move (the "action" controller); names {@code animation.<id>.<clip>}. */
	public static final String[] ACTIONS = { "bite", "signature", "charge_burst", "jump", "finisher" };

	private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(ZordEntity.class, EntityDataSerializers.OPTIONAL_UUID);
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ZordEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(ZordEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Long> STATE_AT = SynchedEntityData.defineId(ZordEntity.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Integer> FLAGS = SynchedEntityData.defineId(ZordEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Long> BEAM_UNTIL = SynchedEntityData.defineId(ZordEntity.class, EntityDataSerializers.LONG);
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Long>[] READY = new EntityDataAccessor[5];
	static {
		for (int i = 0; i < READY.length; i++) {
			READY[i] = SynchedEntityData.defineId(ZordEntity.class, EntityDataSerializers.LONG);
		}
	}

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	/** Server: where a merge (the Megazord formation) is heading. */
	@Nullable Vec3 mergeTo;
	/** Server: set by {@link Zords#formMegazord} so the entity knows it is part of a formation. */
	int formationId = -1;
	/** Server: the move running over several ticks ({@link ZordMoves#R}..{@link ZordMoves#FINISHER}, -1 none), its age, who it hit. */
	int runMove = -1;
	int runAge;
	boolean runLeftGround;
	int runMark;
	final java.util.Set<Integer> runHits = new java.util.HashSet<>();
	/** Client: the speed it moved last tick (walk / run clip). */
	public float clientSpeed;
	private Vec3 lastPos = Vec3.ZERO;

	public ZordEntity(EntityType<? extends ZordEntity> type, Level level) {
		super(type, level);
		this.noCulling = true;
		this.xpReward = 0;
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 320.0)
				.add(Attributes.MOVEMENT_SPEED, 0.32)
				.add(Attributes.ARMOR, 16.0) // v0.18.7 balance: the Attack Titan's 16 / 6 (was 10 / 6)
				.add(Attributes.ARMOR_TOUGHNESS, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.STEP_HEIGHT, 2.1)
				.add(Attributes.SAFE_FALL_DISTANCE, 64.0)
				.add(Attributes.FOLLOW_RANGE, 16.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(OWNER, Optional.empty());
		builder.define(KIND, 0);
		builder.define(STATE, STATE_ARRIVING);
		builder.define(STATE_AT, 0L);
		builder.define(FLAGS, 0);
		builder.define(BEAM_UNTIL, 0L);
		for (EntityDataAccessor<Long> r : READY) {
			builder.define(r, 0L);
		}
	}

	// ---------------------------------------------------------------- per kind

	/** Health, speed, size and the seat, per Zord (blocks; the model faces -Z, so the seat's z is forward). */
	public static double maxHealthOf(Kind k) {
		return switch (k) {
			// v0.18.7 balance (user: Zords "on par with the titan shifter"): the Titan bodies' health -- T-Rex = the Attack Titan,
			// Stego = the Armoured, Tricera = the Beast, Para / Raptor = the Female (was 340 / 260 / 400 / 240 / 360)
			case TREX -> 400;
			case PARA -> 360;
			case STEGO -> 640;
			case RAPTOR -> 360;
			case TRICERA -> 480;
		};
	}

	public static double speedOf(Kind k) {
		return switch (k) {
			case TREX -> 0.34;
			case PARA -> 0.32;
			case STEGO -> 0.27;
			case RAPTOR -> 0.44;
			case TRICERA -> 0.31;
		};
	}

	public static EntityDimensions dimensionsOf(Kind k) {
		return switch (k) {
			case TREX -> EntityDimensions.scalable(4.25f, 6.0f);
			case PARA -> EntityDimensions.scalable(3.75f, 4.75f);
			case STEGO -> EntityDimensions.scalable(4.5f, 4.25f);
			case RAPTOR -> EntityDimensions.scalable(3.25f, 3.5f);
			case TRICERA -> EntityDimensions.scalable(4.25f, 3.75f);
		};
	}

	/** Where the rider sits: {x up, z forward} in blocks. */
	public static Vec3 seatOf(Kind k) {
		return switch (k) {
			case TREX -> new Vec3(0, 5.35, 1.18);
			case PARA -> new Vec3(0, 4.11, 1.41);
			case STEGO -> new Vec3(0, 3.55, 2.33);
			case RAPTOR -> new Vec3(0, 3.37, 0.67);
			case TRICERA -> new Vec3(0, 3.62, -0.06);
		};
	}

	/** The mouth / horn tip (attack origin), blocks: {y up, z forward}. */
	public static Vec3 mouthOf(Kind k) {
		return switch (k) {
			case TREX -> new Vec3(0, 5.41, 5.64);
			case PARA -> new Vec3(0, 4.11, 4.64);
			case STEGO -> new Vec3(0, 1.59, 5.39);
			case RAPTOR -> new Vec3(0, 3.43, 3.8);
			case TRICERA -> new Vec3(0, 1.84, 4.83);
		};
	}

	public static String modelId(Kind k) {
		return switch (k) {
			case TREX -> "trex_zord";
			case PARA -> "para_zord";
			case STEGO -> "stego_zord";
			case RAPTOR -> "raptor_zord";
			case TRICERA -> "tricera_zord";
		};
	}

	// ---------------------------------------------------------------- synced reads

	public Kind kind() {
		int i = entityData.get(KIND);
		Kind[] all = Kind.values();
		return all[Math.max(0, Math.min(all.length - 1, i))];
	}

	public Energem energem() {
		for (Energem e : Energem.values()) {
			if (e.zord == kind()) {
				return e;
			}
		}
		return Energem.RED_ENERGEM;
	}

	public @Nullable UUID ownerId() {
		return entityData.get(OWNER).orElse(null);
	}

	public boolean isOwner(@Nullable Entity e) {
		return e != null && e.getUUID().equals(ownerId());
	}

	public @Nullable ServerPlayer ownerPlayer() {
		UUID id = ownerId();
		if (id == null || !(level() instanceof ServerLevel sl)) {
			return null;
		}
		return sl.getServer().getPlayerList().getPlayer(id);
	}

	public int state() {
		return entityData.get(STATE);
	}

	public long stateAt() {
		return entityData.get(STATE_AT);
	}

	public int stateAge() {
		return (int) (level().getGameTime() - stateAt());
	}

	public boolean isActive() {
		return state() == STATE_ACTIVE;
	}

	public boolean hasFlag(int f) {
		return (entityData.get(FLAGS) & f) != 0;
	}

	public void setFlag(int f, boolean on) {
		int v = entityData.get(FLAGS);
		entityData.set(FLAGS, on ? v | f : v & ~f);
	}

	public boolean flying() {
		return hasFlag(FLAG_FLYING);
	}

	/** Ticks until move {@code i} (R, G, C, X, finisher) is ready. */
	public int cooldownLeft(int i) {
		return (int) Math.max(0L, entityData.get(READY[i]) - level().getGameTime());
	}

	public void setCooldown(int i, int ticks) {
		entityData.set(READY[i], level().getGameTime() + Math.max(1, ticks));
	}

	/** The game time move {@code i} is ready again (kept on the Ranger when the Zord leaves, {@link Zords#keepCooldowns}). */
	public long readyAt(int i) {
		return entityData.get(READY[i]);
	}

	public void setReadyAt(int i, long at) {
		entityData.set(READY[i], at);
	}

	public static int moveCount() {
		return READY.length;
	}

	/** The Para's sonic beam is live until this game time (the renderer draws it). */
	public long beamUntil() {
		return entityData.get(BEAM_UNTIL);
	}

	public void setBeamUntil(long t) {
		entityData.set(BEAM_UNTIL, t);
	}

	void setup(ServerPlayer owner, Kind kind) {
		entityData.set(OWNER, Optional.of(owner.getUUID()));
		entityData.set(KIND, kind.ordinal());
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealthOf(kind));
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speedOf(kind));
		setHealth(getMaxHealth());
		refreshDimensions();
		setState(STATE_ARRIVING);
	}

	public void setState(int s) {
		entityData.set(STATE, s);
		entityData.set(STATE_AT, level().getGameTime());
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (KIND.equals(key)) {
			refreshDimensions();
		}
	}

	@Override
	protected EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
		EntityDimensions d = dimensionsOf(kind());
		return d.withEyeHeight(d.height() * 0.85f);
	}

	// ---------------------------------------------------------------- tick

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			clientSpeed = (float) position().subtract(lastPos).horizontalDistance();
			lastPos = position();
			clientFx();
			return;
		}
		int age = stateAge();
		ServerLevel sl = (ServerLevel) level();
		switch (state()) {
			case STATE_ARRIVING -> {
				if (age == 1) {
					sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 0.7f);
					ZordFx.groundBurst(this, 4.5, 60);
				}
				if (age > 1 && age < 36 && age % 4 == 0) {
					ZordFx.groundBurst(this, 3.0, 14);
				}
				if (age == 40) {
					sl.playSound(null, getX(), getY(), getZ(), roarSound(), SoundSource.PLAYERS, 2.0f, roarPitch());
					ZordFx.shake(this, 0.7f, 18, 40);
					ZordFx.ring(this, position(), 6.0, energem());
				}
				if (age >= MOUNT_AT) {
					ServerPlayer owner = ownerPlayer();
					if (owner != null && age == MOUNT_AT && owner.getVehicle() == null && owner.distanceToSqr(this) < 40 * 40) {
						Zords.mount(owner, this);
					}
				}
				if (age >= ARRIVE_TICKS) {
					setState(STATE_ACTIVE);
				}
			}
			case STATE_DISMISSING -> {
				if (age == 1) {
					sl.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.5f, 0.8f);
					ejectPassengers();
				}
				if (age % 3 == 0) {
					ZordFx.dissolve(this, 12);
				}
				if (age >= DISMISS_TICKS) {
					ZordFx.burst(this, 50);
					discard();
				}
			}
			case STATE_WRECKED -> {
				if (age == 1) {
					ejectPassengers();
					sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0f, 0.6f);
					ZordFx.shake(this, 0.8f, 16, 32);
				}
				if (age % 5 == 0) {
					sl.sendParticles(ParticleTypes.EXPLOSION, getX() + (random.nextDouble() - 0.5) * getBbWidth(), getY() + random.nextDouble() * getBbHeight(),
							getZ() + (random.nextDouble() - 0.5) * getBbWidth(), 1, 0, 0, 0, 0);
					sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() * 0.6, getZ(), 12, getBbWidth() * 0.4, 0.8, getBbWidth() * 0.4, 0.02);
				}
				if (age >= WRECK_TICKS) {
					ZordFx.burst(this, 60);
					discard();
				}
			}
			case STATE_MERGING -> {
				ejectPassengers();
				if (mergeTo != null) {
					Vec3 to = mergeTo.subtract(position());
					double step = Math.min(to.length(), 0.6 + age * 0.04);
					if (to.lengthSqr() > 1.0e-4) {
						Vec3 next = position().add(to.normalize().scale(step)).add(0, age < 20 ? 0.25 : 0.0, 0);
						setPos(next.x, next.y, next.z);
					}
				}
				if (age % 2 == 0) {
					ZordFx.trail(this, 6);
				}
				if (age >= MERGE_TICKS) {
					discard();
				}
			}
			default -> activeTick(sl);
		}
	}

	private void activeTick(ServerLevel sl) {
		ServerPlayer owner = ownerPlayer();
		if (owner == null || !owner.isAlive() || owner.level() != level() || owner.distanceToSqr(this) > 96 * 96) {
			Zords.dismiss(this, false, false);
			return;
		}
		if (flying() && getFirstPassenger() == null) {
			setNoGravity(false);
			setFlag(FLAG_FLYING, false); // nobody flying it: it lands
		}
		ZordActions.tickRunning(this);
		if (tickCount % 20 == 0 && getHealth() < getMaxHealth() && !hasFlag(FLAG_CHARGING)) {
			heal(1.0f); // a slow self-repair
		}
	}

	private void clientFx() {
		if (state() == STATE_ARRIVING && stateAge() < 40) {
			for (int i = 0; i < 6; i++) {
				double a = random.nextDouble() * Math.PI * 2;
				double r = getBbWidth() * 0.6 + random.nextDouble() * 2.0;
				BlockState below = level().getBlockState(blockPosition().below());
				if (!below.isAir()) {
					level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, below), getX() + Math.cos(a) * r, getY() + 0.2, getZ() + Math.sin(a) * r,
							Math.cos(a) * 0.2, 0.4 + random.nextDouble() * 0.4, Math.sin(a) * 0.2);
				}
			}
		}
		if (isActive() && onGround() && clientSpeed > 0.12f && tickCount % 6 == 0) {
			// footfall dust
			BlockState below = level().getBlockState(blockPosition().below());
			if (!below.isAir()) {
				for (int i = 0; i < 10; i++) {
					level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, below), getX() + (random.nextDouble() - 0.5) * getBbWidth(), getY() + 0.1,
							getZ() + (random.nextDouble() - 0.5) * getBbWidth(), 0, 0.15, 0);
				}
			}
		}
		if (flying() && tickCount % 2 == 0) {
			ZordFx.clientThruster(this);
		}
	}

	net.minecraft.sounds.SoundEvent roarSound() {
		return switch (kind()) {
			case TREX -> SoundEvents.ENDER_DRAGON_GROWL;
			case PARA -> SoundEvents.WARDEN_SONIC_CHARGE;
			case STEGO -> SoundEvents.RAVAGER_ROAR;
			case RAPTOR -> SoundEvents.RAVAGER_CELEBRATE;
			case TRICERA -> SoundEvents.RAVAGER_ROAR;
		};
	}

	float roarPitch() {
		return switch (kind()) {
			case TREX -> 0.9f;
			case PARA -> 1.2f;
			case STEGO -> 0.6f;
			case RAPTOR -> 1.4f;
			case TRICERA -> 0.8f;
		};
	}

	// ---------------------------------------------------------------- geometry helpers

	/** A point in the Zord's own frame (x = its left, y up, z = forward), blocks, to the world. */
	public Vec3 local(double x, double y, double z) {
		double yaw = Math.toRadians(getYRot());
		double sin = Math.sin(yaw), cos = Math.cos(yaw);
		return new Vec3(getX() + x * cos - z * sin, getY() + y, getZ() + x * sin + z * cos);
	}

	public Vec3 forward() {
		double yaw = Math.toRadians(getYRot());
		return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
	}

	public Vec3 mouth() {
		Vec3 m = mouthOf(kind());
		return local(m.x, m.y, m.z);
	}

	// ---------------------------------------------------------------- riding

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dims, float scale) {
		Vec3 s = seatOf(kind());
		return new Vec3(0.0, s.y, s.z).yRot(-getYRot() * net.minecraft.util.Mth.DEG_TO_RAD);
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return passenger instanceof Player && isOwner(passenger) && getPassengers().isEmpty();
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return getFirstPassenger() instanceof Player p && isOwner(p) && (isActive() || state() == STATE_ARRIVING) ? p : null;
	}

	public static @Nullable ZordEntity ridden(Entity e) {
		return e != null && e.getVehicle() instanceof ZordEntity z && z.isOwner(e) ? z : null;
	}

	@Override
	protected Vec3 getRiddenInput(Player player, Vec3 travelVector) {
		if (!isActive() || hasFlag(FLAG_CHARGING)) {
			return Vec3.ZERO;
		}
		float forward = player.zza;
		if (forward < 0f) {
			forward *= 0.4f;
		}
		return new Vec3(player.xxa * 0.5f, 0.0, forward);
	}

	@Override
	protected float getRiddenSpeed(Player player) {
		return (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
	}

	@Override
	protected void tickRidden(Player player, Vec3 input) {
		super.tickRidden(player, input);
		// turn toward where the rider looks, with some weight (a big animal does not snap round)
		float want = player.getYRot();
		float turn = net.minecraft.util.Mth.wrapDegrees(want - getYRot());
		float max = kind() == Kind.RAPTOR ? 16f : kind() == Kind.STEGO ? 7f : 10f;
		setRot(getYRot() + net.minecraft.util.Mth.clamp(turn, -max, max), 0f);
		yRotO = yBodyRot = yHeadRot = getYRot();
		if (level().isClientSide && isActive() && !flying() && onGround() && ((LivingEntityAccessor) player).projecthero$isJumping()) {
			Vec3 v = getDeltaMovement();
			setDeltaMovement(v.x, jumpVelocity(), v.z);
			this.hasImpulse = true;
		}
	}

	double jumpVelocity() {
		return switch (kind()) {
			case RAPTOR -> 1.15;
			case STEGO -> 0.7;
			default -> 0.85;
		};
	}

	@Override
	public void travel(Vec3 input) {
		if (flying() && getControllingPassenger() instanceof Player rider && isControlledByLocalInstance()) {
			// v0.18.7: the Para Zord flies where the rider looks; Space climbs, sneak is the Shift modifier so it does not dive
			setNoGravity(true);
			Vec3 look = rider.getLookAngle();
			double speed = 0.95;
			Vec3 want = look.scale(input.z * speed);
			Vec3 side = new Vec3(-look.z, 0, look.x).normalize().scale(input.x * speed * 0.5);
			want = want.add(side);
			if (((LivingEntityAccessor) rider).projecthero$isJumping()) {
				want = want.add(0, 0.55, 0);
			}
			if (input.lengthSqr() < 1.0e-4) {
				want = want.add(0, Math.sin(tickCount * 0.1) * 0.02, 0); // hover bob
			}
			Vec3 v = getDeltaMovement().scale(0.82).add(want.scale(0.18));
			setDeltaMovement(v);
			move(MoverType.SELF, v);
			calculateEntityAnimation(false);
			return;
		}
		setNoGravity(false);
		super.travel(input);
	}

	/** Send a velocity to the rider's client (which moves the Zord). With no rider, the server moves it itself. */
	public void impulse(Vec3 velocity) {
		if (getControllingPassenger() instanceof ServerPlayer p) {
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(getId(), velocity));
		} else {
			setDeltaMovement(velocity);
			hasImpulse = true;
		}
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (isOwner(player) && isActive() && getPassengers().isEmpty()) {
			if (!level().isClientSide && player instanceof ServerPlayer sp) {
				Zords.mount(sp, this);
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		return InteractionResult.PASS;
	}

	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);
		if (passenger instanceof ServerPlayer sp && !level().isClientSide) {
			com.projecthero.mod.dinocharge.Rangers.safeLanding(sp);
			sp.resetFallDistance();
		}
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		Vec3 side = local(getBbWidth() * 0.5 + 1.2, 0, 0);
		return new Vec3(side.x, getY(), side.z);
	}

	// ---------------------------------------------------------------- damage

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide) {
			return false;
		}
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
			return super.hurt(source, amount);
		}
		if (!isActive() || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.DROWN)) {
			return false;
		}
		Entity attacker = source.getEntity();
		ServerPlayer owner = ownerPlayer();
		if (attacker != null && (isOwner(attacker) || (owner != null && com.projecthero.mod.squad.Squads.areAllies(owner, attacker)) || attacker instanceof ZordEntity
				|| attacker instanceof MegazordEntity)) {
			return false;
		}
		if (getHealth() - amount <= 0.5f) {
			Zords.wreck(this);
			return true;
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt && owner != null && getControllingPassenger() == owner) {
			owner.playNotifySound(SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.PLAYERS, 0.6f, 0.8f);
		}
		return hurt;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		if (distance > 4f && !level().isClientSide) {
			ZordActions.landing(this, distance);
		}
		return false;
	}

	@Override
	public void die(DamageSource source) {
		if (!level().isClientSide && state() != STATE_WRECKED) {
			Zords.wreck(this);
		}
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean canBeCollidedWith() {
		return isActive();
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean canChangeDimensions(Level from, Level to) {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return !isActive() || super.isInvulnerableTo(source);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
	}

	// ---------------------------------------------------------------- GeckoLib

	private static final String ANIM = "animation.";

	public void play(String action) {
		triggerAnim("action", action);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 5, this::mainPredicate)
				.setAnimationSpeedHandler(z -> z.isActive() && z.clientSpeed > 0.05f && !z.flying() ? Math.max(0.6, Math.min(1.8, z.clientSpeed / 0.32)) : 1.0));
		AnimationController<ZordEntity> action = new AnimationController<>(this, "action", 2, state -> PlayState.STOP);
		for (String a : ACTIONS) {
			action.triggerableAnim(a, RawAnimation.begin().thenPlay(ANIM + modelId(kind()) + "." + (a.equals("charge_burst") ? "charge" : a)));
		}
		controllers.add(action);
	}

	private PlayState mainPredicate(AnimationState<ZordEntity> state) {
		String id = ANIM + modelId(kind()) + ".";
		switch (state()) {
			case STATE_ARRIVING:
				return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(id + "arrive"));
			case STATE_DISMISSING, STATE_WRECKED, STATE_MERGING:
				return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(id + "dismiss"));
			default:
				break;
		}
		if (flying()) {
			return state.setAndContinue(RawAnimation.begin().thenLoop(id + "fly"));
		}
		if (hasFlag(FLAG_CHARGING)) {
			return state.setAndContinue(RawAnimation.begin().thenLoop(id + "charge"));
		}
		if (clientSpeed > 0.22f) {
			return state.setAndContinue(RawAnimation.begin().thenLoop(id + "run"));
		}
		if (clientSpeed > 0.04f) {
			return state.setAndContinue(RawAnimation.begin().thenLoop(id + "walk"));
		}
		return state.setAndContinue(RawAnimation.begin().thenLoop(id + "idle"));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}
}
