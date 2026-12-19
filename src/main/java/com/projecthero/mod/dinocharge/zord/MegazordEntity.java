package com.projecthero.mod.dinocharge.zord;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import com.projecthero.mod.dinocharge.Rangers;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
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
 * v0.18.7: the Dino Charge Megazord -- a ~20-block humanoid built from three Zords (v0.18.8: the T-Rex body and two arm Zords, one {@link MegazordFormation}) ({@link Zords#formMegazord}). The Ranger
 * who called "Megazord Formation!" pilots it (their client moves it, as with a Zord); the other Rangers ride along on the shoulders
 * and back with one assist move each. It lasts until the pilot splits it (Shift + hold Z: everyone back on their Zord) or it is
 * destroyed (every Zord in it on the 5-minute cooldown). Never saved; nothing it does changes a block.
 */
public class MegazordEntity extends Mob implements GeoEntity {
	public static final int STATE_FORMING = 0, STATE_ACTIVE = 1, STATE_SPLITTING = 2, STATE_DESTROYED = 3;
	public static final int FORM_TICKS = 120, SPLIT_TICKS = 40, DESTROY_TICKS = 60;
	/** v0.18.7 balance: 1200, about twice an Armoured Titan for a team of three to five (was 900). */
	public static final double MAX_HEALTH = 1200.0;

	public static final int FLAG_GUARD = 1, FLAG_SHIELD = 2, FLAG_FINAL = 4, FLAG_BEAM = 8;
	public static final String[] ACTIONS = { "sword_combo", "roar_beam", "stomp", "final_strike", "assist" };

	/** One Zord in the Megazord: who it belongs to, which, its health on the way in, and whether it is that Ranger's own Zord. */
	public record Member(UUID owner, Kind kind, float healthFraction, boolean primary) {
	}

	private static final EntityDataAccessor<Optional<UUID>> PILOT = SynchedEntityData.defineId(MegazordEntity.class, EntityDataSerializers.OPTIONAL_UUID);
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(MegazordEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Long> STATE_AT = SynchedEntityData.defineId(MegazordEntity.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Integer> FLAGS = SynchedEntityData.defineId(MegazordEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> KINDS = SynchedEntityData.defineId(MegazordEntity.class, EntityDataSerializers.INT);
	/** v0.18.8: which {@link MegazordFormation} (ordinal): picks the arm modules the renderer draws and the arm moves. */
	private static final EntityDataAccessor<Integer> FORMATION = SynchedEntityData.defineId(MegazordEntity.class, EntityDataSerializers.INT);
	/** v0.18.8: each arm's form -- bit 0 the left arm, bit 1 the right; set = the hand (regular arm), clear = the weapon. */
	private static final EntityDataAccessor<Integer> ARM_FORM = SynchedEntityData.defineId(MegazordEntity.class, EntityDataSerializers.INT);
	/** v0.18.8: an arm's weapon / hand switch takes this long (its to_weapon / to_hand clip). */
	public static final int ARM_SWITCH_TICKS = 20;
	private static final EntityDataAccessor<Vector3f> BEAM_DIR = SynchedEntityData.defineId(MegazordEntity.class, EntityDataSerializers.VECTOR3);
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Long>[] READY = new EntityDataAccessor[6];
	static {
		for (int i = 0; i < READY.length; i++) {
			READY[i] = SynchedEntityData.defineId(MegazordEntity.class, EntityDataSerializers.LONG);
		}
	}

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final List<Member> members = new ArrayList<>();
	/** Server: the move running ({@link ZordMoves#MZ_SWORD}.. , -1 none), its age, and when the shield ends. */
	int runMove = -1;
	int runAge;
	long shieldUntil;
	long guardSince;
	final java.util.Set<Integer> runHits = new java.util.HashSet<>();
	public float clientSpeed;
	/** v0.18.8 client only: the arm modules' animation state (MegazordArmLayer), kept on the entity so no static map holds it. */
	public Object clientArms;
	private Vec3 lastPos = Vec3.ZERO;
	/** Server: ticks with no pilot aboard and the pilot far away (it then splits on its own). */
	private int unpiloted;

	public MegazordEntity(EntityType<? extends MegazordEntity> type, Level level) {
		super(type, level);
		this.noCulling = true;
		this.xpReward = 0;
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.ARMOR, 20.0) // v0.18.7 balance: past the Armoured Titan's 18 / 8 (was 16 / 10)
				.add(Attributes.ARMOR_TOUGHNESS, 10.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.STEP_HEIGHT, 3.1)
				.add(Attributes.SAFE_FALL_DISTANCE, 128.0)
				.add(Attributes.FOLLOW_RANGE, 16.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PILOT, Optional.empty());
		builder.define(STATE, STATE_FORMING);
		builder.define(STATE_AT, 0L);
		builder.define(FLAGS, 0);
		builder.define(KINDS, 0);
		builder.define(FORMATION, 0);
		builder.define(ARM_FORM, 0);
		builder.define(BEAM_DIR, new Vector3f(0, 0, 1));
		for (EntityDataAccessor<Long> r : READY) {
			builder.define(r, 0L);
		}
	}

	void setup(ServerPlayer pilot, List<Member> team, MegazordFormation formation) {
		entityData.set(PILOT, Optional.of(pilot.getUUID()));
		entityData.set(FORMATION, formation.ordinal());
		entityData.set(ARM_FORM, 0); // both arms form as weapons
		members.clear();
		members.addAll(team);
		int mask = 0;
		for (Member m : team) {
			mask |= 1 << m.kind().ordinal();
		}
		entityData.set(KINDS, mask);
		float frac = 0f;
		for (Member m : team) {
			frac += m.healthFraction();
		}
		frac /= Math.max(1, team.size());
		setHealth((float) (MAX_HEALTH * Math.max(0.35f, frac)));
		setState(STATE_FORMING);
	}

	// ---------------------------------------------------------------- reads

	public List<Member> members() {
		return members;
	}

	public MegazordFormation formation() {
		return MegazordFormation.byIndex(entityData.get(FORMATION));
	}

	/** v0.18.8: true if this arm is in its regular (hand) form, false for its weapon form. */
	public boolean armHand(boolean left) {
		return (entityData.get(ARM_FORM) & (left ? 1 : 2)) != 0;
	}

	void setArmHand(boolean left, boolean hand) {
		int bit = left ? 1 : 2;
		int v = entityData.get(ARM_FORM);
		entityData.set(ARM_FORM, hand ? v | bit : v & ~bit);
		armSwitchAt[left ? 0 : 1] = level().getGameTime();
	}

	/** Server: when each arm last switched form (an arm mid-switch neither strikes nor switches again). */
	final long[] armSwitchAt = { -1000L, -1000L };

	/** True if a Stego arm is out in weapon form (its shield takes the guard). */
	public boolean stegoShieldUp() {
		MegazordFormation f = formation();
		return f.left == Kind.STEGO && !armHand(true) || f.right == Kind.STEGO && !armHand(false);
	}

	public boolean armSwitching(boolean left) {
		return level().getGameTime() - armSwitchAt[left ? 0 : 1] < ARM_SWITCH_TICKS;
	}

	/** The Ranger whose Zord is this arm (its own Zord, not a demo one), or null. */
	public @Nullable UUID armOwner(boolean left) {
		Kind k = left ? formation().left : formation().right;
		for (Member m : members) {
			if (m.kind() == k) {
				return m.owner();
			}
		}
		return null;
	}

	public boolean hasKind(Kind k) {
		return (entityData.get(KINDS) & (1 << k.ordinal())) != 0;
	}

	public @Nullable UUID pilotId() {
		return entityData.get(PILOT).orElse(null);
	}

	public boolean isPilot(@Nullable Entity e) {
		return e != null && e.getUUID().equals(pilotId());
	}

	public @Nullable ServerPlayer pilot() {
		UUID id = pilotId();
		if (id == null || !(level() instanceof ServerLevel sl)) {
			return null;
		}
		return sl.getServer().getPlayerList().getPlayer(id);
	}

	public boolean isMember(Entity e) {
		if (isPilot(e)) {
			return true;
		}
		for (Member m : members) {
			if (m.owner().equals(e.getUUID())) {
				return true;
			}
		}
		return false;
	}

	public @Nullable Kind kindOf(Entity rider) {
		for (Member m : members) {
			if (m.primary() && m.owner().equals(rider.getUUID())) {
				return m.kind();
			}
		}
		return null;
	}

	public int state() {
		return entityData.get(STATE);
	}

	public int stateAge() {
		return (int) (level().getGameTime() - entityData.get(STATE_AT));
	}

	public boolean isActive() {
		return state() == STATE_ACTIVE;
	}

	public void setState(int s) {
		entityData.set(STATE, s);
		entityData.set(STATE_AT, level().getGameTime());
	}

	public boolean hasFlag(int f) {
		return (entityData.get(FLAGS) & f) != 0;
	}

	public void setFlag(int f, boolean on) {
		int v = entityData.get(FLAGS);
		entityData.set(FLAGS, on ? v | f : v & ~f);
	}

	public Vec3 beamDir() {
		Vector3f v = entityData.get(BEAM_DIR);
		return new Vec3(v.x, v.y, v.z);
	}

	void setBeamDir(Vec3 d) {
		entityData.set(BEAM_DIR, new Vector3f((float) d.x, (float) d.y, (float) d.z));
	}

	public int cooldownLeft(int i) {
		return (int) Math.max(0L, entityData.get(READY[i]) - level().getGameTime());
	}

	public void setCooldown(int i, int ticks) {
		entityData.set(READY[i], level().getGameTime() + Math.max(1, ticks));
	}

	/** The game time move {@code i} is ready again (kept on the pilot when it splits, {@link Zords#keepCooldowns}). */
	public long readyAt(int i) {
		return entityData.get(READY[i]);
	}

	public void setReadyAt(int i, long at) {
		entityData.set(READY[i], at);
	}

	public static int moveCount() {
		return READY.length;
	}

	// ---------------------------------------------------------------- geometry (from the rig: the model faces -Z)

	public Vec3 local(double x, double y, double z) {
		double yaw = Math.toRadians(getYRot());
		double sin = Math.sin(yaw), cos = Math.cos(yaw);
		return new Vec3(getX() + x * cos - z * sin, getY() + y, getZ() + x * sin + z * cos);
	}

	public Vec3 forward() {
		double yaw = Math.toRadians(getYRot());
		return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
	}

	/** v0.18.8: the T-Rex head on the RIGHT shoulder (rig locator {@code beam_origin}, its open mouth): the roar beam starts here. */
	public Vec3 beamOrigin() {
		return local(-3.75, 17.75, 4.12);
	}

	/** The right arm's weapon tip (rig locator {@code sword_tip} under {@code hand_right}, model x -58): local x is the left, so -3.63. */
	public Vec3 swordTip() {
		return local(-3.63, 7.94, 8.13);
	}

	public Vec3 chest() {
		return local(0, 12.0, 1.0);
	}

	/** v0.18.8: rig locators seat_1..4 -- on top of the shoulder T-Rex, on the left pauldron, then the back. */
	private static final Vec3[] SEATS = { new Vec3(-3.62, 19.13, -0.63), new Vec3(3.63, 17.69, 0.37), new Vec3(-1.37, 16.38, -1.75),
			new Vec3(1.38, 16.38, -1.75) };

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dims, float scale) {
		Vec3 seat;
		if (isPilot(passenger)) {
			seat = new Vec3(0, 14.13, 0.5);
		} else {
			int i = 0;
			for (Entity p : getPassengers()) {
				if (p == passenger) {
					break;
				}
				if (!isPilot(p)) {
					i++;
				}
			}
			seat = SEATS[Math.min(i, SEATS.length - 1)];
		}
		return seat.yRot(-getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return passenger instanceof Player && isMember(passenger) && getPassengers().size() < 5;
	}

	@Override
	public LivingEntity getControllingPassenger() {
		if (!isActive()) {
			return null;
		}
		for (Entity p : getPassengers()) {
			if (p instanceof Player pl && isPilot(pl)) {
				return pl;
			}
		}
		return null;
	}

	@Override
	protected Vec3 getRiddenInput(Player player, Vec3 travelVector) {
		if (!isActive() || hasFlag(FLAG_GUARD) || hasFlag(FLAG_FINAL) || hasFlag(FLAG_BEAM)) {
			return Vec3.ZERO;
		}
		float forward = player.zza;
		if (forward < 0f) {
			forward *= 0.5f;
		}
		return new Vec3(player.xxa * 0.4f, 0.0, forward);
	}

	@Override
	protected float getRiddenSpeed(Player player) {
		return (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
	}

	@Override
	protected void tickRidden(Player player, Vec3 input) {
		super.tickRidden(player, input);
		float turn = Mth.wrapDegrees(player.getYRot() - getYRot());
		setRot(getYRot() + Mth.clamp(turn, -6f, 6f), 0f);
		yRotO = yBodyRot = yHeadRot = getYRot();
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		Vec3 side = local(6.5, 0, 0);
		return new Vec3(side.x, Zords.ground(level(), side, getY()).y, side.z);
	}

	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);
		if (passenger instanceof ServerPlayer sp && !level().isClientSide) {
			Rangers.safeLanding(sp);
			sp.resetFallDistance();
		}
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (isActive() && isMember(player) && !player.isPassenger()) {
			if (!level().isClientSide && player instanceof ServerPlayer sp && Rangers.transformed(sp)) {
				sp.startRiding(this, true);
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		return InteractionResult.PASS;
	}

	// ---------------------------------------------------------------- tick

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			clientSpeed = (float) position().subtract(lastPos).horizontalDistance();
			lastPos = position();
			if (isActive() && onGround() && clientSpeed > 0.08f && tickCount % 10 == 0) {
				for (int i = 0; i < 20; i++) {
					level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() + (random.nextDouble() - 0.5) * 6, getY() + 0.2,
							getZ() + (random.nextDouble() - 0.5) * 6, 0, 0.02, 0);
				}
			}
			return;
		}
		ServerLevel sl = (ServerLevel) level();
		int age = stateAge();
		switch (state()) {
			case STATE_FORMING -> formingTick(sl, age);
			case STATE_SPLITTING -> {
				if (age % 2 == 0) {
					sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 10, getZ(), 20, 3, 8, 3, 0.1);
				}
				if (age >= SPLIT_TICKS) {
					discard();
				}
			}
			case STATE_DESTROYED -> {
				if (age == 1) {
					ZordFx.shake(this, 1.2f, 30, 60);
					sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.0f, 0.5f);
				}
				if (age % 4 == 0) {
					sl.sendParticles(ParticleTypes.EXPLOSION, getX() + (random.nextDouble() - 0.5) * 6, getY() + random.nextDouble() * 18,
							getZ() + (random.nextDouble() - 0.5) * 6, 2, 0, 0, 0, 0);
					sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 12, getZ(), 20, 3, 6, 3, 0.03);
				}
				if (age >= DESTROY_TICKS) {
					sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 8, getZ(), 3, 2, 4, 2, 0);
					discard();
				}
			}
			default -> activeTick(sl);
		}
	}

	private void formingTick(ServerLevel sl, int age) {
		// the Zords fly in and lock together (the "form" clip), the Energem colours swirling round it
		if (age % 3 == 0) {
			for (Member m : members) {
				double a = age * 0.12 + m.kind().ordinal() * Math.PI * 2 / 5;
				double r = Math.max(2.0, 9.0 - age * 0.06);
				Vec3 p = position().add(Math.cos(a) * r, 2 + age * 0.14, Math.sin(a) * r);
				sl.sendParticles(ZordFx.dust(Zords.energemOf(m.kind()), 2.6f), p.x, p.y, p.z, 6, 0.4, 0.4, 0.4, 0);
			}
		}
		if (age == 1) {
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 3.0f, 0.6f);
		}
		if (age == 40 || age == 60 || age == 80) {
			sl.playSound(null, getX(), getY() + 10, getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 2.0f, 0.5f + age * 0.004f);
			sl.sendParticles(ParticleTypes.FLASH, getX(), getY() + 8 + age * 0.05, getZ(), 1, 0, 0, 0, 0);
			ZordFx.shake(this, 0.4f, 8, 40);
		}
		if (age == 100) {
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 3.5f, 0.7f);
			ZordFx.shake(this, 1.0f, 24, 60);
			sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
			for (Member m : members) {
				ZordFx.ring(this, position(), 6 + m.kind().ordinal() * 1.5, Zords.energemOf(m.kind()));
			}
		}
		if (age >= FORM_TICKS) {
			setState(STATE_ACTIVE);
			// climb aboard: the pilot first
			ServerPlayer pilot = pilot();
			if (pilot != null && pilot.level() == level() && !pilot.isPassenger() && pilot.distanceTo(this) < 48) {
				pilot.startRiding(this, true);
			}
			ServerLevel s = (ServerLevel) level();
			for (Member m : members) {
				ServerPlayer o = s.getServer().getPlayerList().getPlayer(m.owner());
				if (o != null && m.primary() && !isPilot(o) && o.level() == level() && !o.isPassenger() && o.distanceTo(this) < 48
						&& Rangers.transformed(o)) {
					o.startRiding(this, true);
				}
			}
		}
	}

	private void activeTick(ServerLevel sl) {
		ServerPlayer pilot = pilot();
		if (pilot == null || !pilot.isAlive() || pilot.level() != level()) {
			Zords.dissolveMegazord(this);
			return;
		}
		if (pilot.getVehicle() != this && pilot.distanceTo(this) > 96) {
			if (++unpiloted > 40) {
				Zords.split(this, false);
				return;
			}
		} else {
			unpiloted = 0;
		}
		if (hasFlag(FLAG_SHIELD) && sl.getGameTime() > shieldUntil) {
			setFlag(FLAG_SHIELD, false);
		}
		if (hasFlag(FLAG_SHIELD) && tickCount % 4 == 0) {
			for (int i = 0; i < 10; i++) {
				double a = Math.PI * 2 * i / 10 + tickCount * 0.05;
				Vec3 p = position().add(Math.cos(a) * 5, 2 + (i % 5) * 3.5, Math.sin(a) * 5);
				sl.sendParticles(ZordFx.dust(com.projecthero.mod.dinocharge.Energem.BLUE_ENERGEM, 2.0f), p.x, p.y, p.z, 1, 0, 0, 0, 0);
			}
		}
		MegazordActions.tickRunning(this);
		if (tickCount % 20 == 0 && getHealth() < getMaxHealth()) {
			heal(2.0f);
		}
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
		ServerPlayer pilot = pilot();
		if (attacker != null && (isMember(attacker) || attacker instanceof ZordEntity || attacker instanceof MegazordEntity
				|| (pilot != null && com.projecthero.mod.squad.Squads.areAllies(pilot, attacker)))) {
			return false;
		}
		float dmg = amount;
		if (hasFlag(FLAG_SHIELD)) {
			dmg *= 0.75f; // Blue's Stego Shield assist
		}
		if (hasFlag(FLAG_GUARD)) {
			Vec3 from = source.getSourcePosition();
			boolean front = from == null || from.subtract(position()).normalize().dot(forward()) > -0.2;
			if (front) {
				dmg *= stegoShieldUp() ? 0.2f : 0.3f; // v0.18.8: a Stego arm in weapon form blocks with its shield (80%)
				Vec3 c = chest().add(forward().scale(2));
				((ServerLevel) level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 12, 1.5, 1.5, 1.5, 0.2);
				level().playSound(null, getX(), getY() + 10, getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 2.0f, 0.6f);
			}
		}
		if (getHealth() - dmg <= 0.5f) {
			Zords.destroyMegazord(this);
			return true;
		}
		return super.hurt(source, dmg);
	}

	@Override
	public void die(DamageSource source) {
		if (!level().isClientSide && state() != STATE_DESTROYED) {
			Zords.destroyMegazord(this);
		}
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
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
	public boolean isInvulnerableTo(DamageSource source) {
		return !isActive() || super.isInvulnerableTo(source);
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

	// ---------------------------------------------------------------- GeckoLib

	private static final String ANIM = "animation.dino_megazord.";

	public void play(String action) {
		triggerAnim("action", action);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 6, this::mainPredicate));
		AnimationController<MegazordEntity> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
		for (String a : ACTIONS) {
			action.triggerableAnim(a, RawAnimation.begin().thenPlay(ANIM + a));
		}
		controllers.add(action);
	}

	private PlayState mainPredicate(AnimationState<MegazordEntity> state) {
		switch (state()) {
			case STATE_FORMING:
				return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(ANIM + "form"));
			case STATE_SPLITTING, STATE_DESTROYED:
				return state.setAndContinue(RawAnimation.begin().thenPlayAndHold(ANIM + "split"));
			default:
				break;
		}
		if (hasFlag(FLAG_GUARD)) {
			return state.setAndContinue(RawAnimation.begin().thenLoop(ANIM + "guard"));
		}
		if (clientSpeed > 0.03f) {
			return state.setAndContinue(RawAnimation.begin().thenLoop(ANIM + "walk"));
		}
		return state.setAndContinue(RawAnimation.begin().thenLoop(ANIM + "idle"));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

}
