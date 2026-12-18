package com.projecthero.mod.atlantis.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.joml.Vector3f;

import com.projecthero.mod.atlantis.AtlantisClearing;
import com.projecthero.mod.atlantis.AtlantisEntityTypes;
import com.projecthero.mod.atlantis.CharybdisNet;
import com.projecthero.mod.atlantis.block.MaelstromHeartBlockEntity;
import com.projecthero.mod.entity.BigHitboxes;
import com.projecthero.mod.event.boss.BossThreat;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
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
 * v0.18.7 rework: <b>Charybdis, the Maelstrom</b> -- the Sunken City's boss, called up out of the Maw (the basin south of the city) by
 * the Ritual of the Maw ({@link MaelstromHeartBlockEntity}). A sea serpent {@link CharybdisSpine#LENGTH} blocks from the crown of her
 * head to her tail fan that rears {@link #REAR_HEIGHT} blocks out of the abyss -- twice the Titan Shifter's 15-block Titan. Her own
 * GeckoLib body: an armoured head with three glowing violet eyes a side, a round lamprey maw of eight toothed petals that opens wide,
 * a crown of spines, whisker tendrils, a spiked back ridge, swept flippers and a fan tail. The body follows her head's exact path
 * ({@link CharybdisSpine}) and {@link CharybdisPart} hit-boxes ride along it, so every part of her can be hit.
 *
 * <p>She <b>rises</b> out of the pit ({@link #beginRise}, invulnerable, a roar at the top), then swims the basin (never past {@link #LEASH}
 * of its centre) and fights with:
 * <ul>
 * <li><b>Lunge</b>: her maw opens as she turns on you, then she darts {@link #LUNGE_SPEED} a tick: {@link #BITE_DAMAGE} and Slowness.</li>
 * <li><b>Tail Slam</b>: if you hide by her tail, it rises and crashes down: {@link #TAIL_DAMAGE} and a hard shove within
 * {@link #TAIL_RADIUS} of her tail.</li>
 * <li><b>The Gulp</b> (the myth: she swallows the sea three times a day): she faces you, her maw opens wide and the sea pours in for
 * {@link #GULP_RUN} ticks, dragging everyone within {@link #GULP_RADIUS} toward it (every third gulp, the <b>Great Gulp</b>, reaches
 * further). Inside her maw you are torn at and lose your breath; then she <b>spits</b> it all back out. A block between you and her
 * maw shelters you.</li>
 * <li><b>Water Jet</b>: at range, a telegraphed jet of sea along a line (the aim locks before it fires).</li>
 * <li><b>Call of the Deep</b>: guardians (and in phase 2 an Atlantean soldier), never more than {@link #MAX_MINIONS}.</li>
 * </ul>
 * At half health she <b>roars</b> (phase 2): red eyes, faster, shorter cooldowns, longer gulps.
 *
 * <p>Tier 4 boss rules: armour 14, toughness 8, her own hits stay at 14 or less, one hit never takes more than {@link #HIT_CAP} of her
 * health, never knocked about. Shared {@link BossThreat} table (switches to whoever hurts her most). Her death (she sinks back into the
 * pit) clears the city ({@link AtlantisClearing#bossDefeated} at the palace anchor) and calms the heart. No static state.
 */
public class CharybdisBoss extends Monster implements GeoEntity, BigHitboxes.Big, com.projecthero.mod.entity.GiantTracking.AlwaysTracked {
	/** A 72-block serpent: sent to and ticked on every client in range whatever its render distance ({@link com.projecthero.mod.entity.GiantTracking}). */
	@Override
	public boolean isAlwaysTicking() {
		return com.projecthero.mod.entity.GiantTracking.alwaysTicking(this, super.isAlwaysTicking());
	}

	public static final double MAX_HEALTH = 1600.0;
	public static final float HIT_CAP = 0.05f;
	/** Rear height: the Titan Shifter's Titan ({@code TitanShifterConfig} heightBlocks, 15) twice over. */
	public static final double REAR_HEIGHT = 30.0;
	public static final double LEASH = 32.0;
	/** Her lowest and highest swimming heights (head centre) above the basin floor. */
	public static final double SWIM_LOW = 6.0, SWIM_HIGH = 34.0;
	public static final double BAR_RANGE = 72.0;
	public static final int MAX_MINIONS = 4;
	public static final int DEATH_TICKS = 100;
	public static final int PARTS = 9;

	public static final byte ACT_SWIM = 0, ACT_RISE = 1, ACT_LUNGE = 2, ACT_TAIL = 3, ACT_GULP = 4, ACT_JET = 5, ACT_SUMMON = 6, ACT_ROAR = 7;

	public static final double SWIM_SPEED = 0.42, SWIM_SPEED_ENRAGED = 0.52;
	public static final double RISE_SPEED = 0.42;
	public static final int RISE_ROAR = 40;

	public static final int LUNGE_WINDUP = 14, LUNGE_TICKS = 34;
	public static final double LUNGE_SPEED = 1.35, LUNGE_RANGE = 20.0, BITE_REACH = 4.5;
	public static final float BITE_DAMAGE = 14f;

	public static final int TAIL_WINDUP = 22, TAIL_TICKS = 40;
	public static final double TAIL_RADIUS = 7.5, TAIL_FROM = 44.0;
	public static final float TAIL_DAMAGE = 12f;

	public static final int GULP_WINDUP = 30, GULP_RUN = 100, GULP_SPIT = 12;
	public static final double GULP_RADIUS = 30.0, GREAT_GULP_RADIUS = 38.0, SWALLOW_RADIUS = 5.0, SPIT_RADIUS = 14.0;
	public static final float SWALLOW_DAMAGE = 4f, SPIT_DAMAGE = 10f;

	public static final int JET_WINDUP = 18, JET_LOCK = 12, JET_TICKS = 30;
	public static final double JET_LENGTH = 40.0, JET_WIDTH = 2.0, JET_MIN = 18.0;
	public static final float JET_DAMAGE = 9f;

	public static final int SUMMON_WINDUP = 30, SUMMON_TICKS = 40;
	public static final int ROAR_TICKS = 40, ROAR_FLIP = 20;

	private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(CharybdisBoss.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> DATA_ACT = SynchedEntityData.defineId(CharybdisBoss.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Vector3f> DATA_JET = SynchedEntityData.defineId(CharybdisBoss.class, EntityDataSerializers.VECTOR3);
	private static final DustParticleOptions FOAM = new DustParticleOptions(new Vector3f(0.75f, 0.95f, 1.0f), 2.2f);
	private static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.7f, 0.35f, 1.0f), 2.0f);

	public final CharybdisSpine spine = new CharybdisSpine();
	/** Client: when the current act began (its tick count), for the tail bend. */
	public int actStart;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final BossThreat threat = new BossThreat(this).range(64).holdWhile(() -> act() != ACT_SWIM);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.charybdis").withStyle(ChatFormatting.AQUA),
			BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Set<ServerPlayer> viewers = new HashSet<>();
	private final List<UUID> minions = new ArrayList<>();
	private final Set<UUID> struck = new HashSet<>();
	private final List<CharybdisPart> parts = new ArrayList<>();
	private final List<ServerPlayer> newcomers = new ArrayList<>();
	/** The heart that raised her, the palace anchor her death clears, the basin floor's centre. */
	private BlockPos heart, anchor, floor;
	private boolean reported;
	private Vec3 vel = Vec3.ZERO;
	private Vec3 jetFrom = Vec3.ZERO, jetDir = new Vec3(0, 0, 1);
	private double orbit;

	int moveTicks;
	int lungeCd = 40, tailCd = 60, gulpCd = 200, jetCd = 100, summonCd = 300;
	int gulps;
	int flinchCd;
	public int movesUsed;

	public CharybdisBoss(EntityType<? extends CharybdisBoss> type, Level level) {
		super(type, level);
		this.xpReward = 800;
		noPhysics = true;
		setNoGravity(true);
		setPersistenceRequired();
		orbit = level.random.nextDouble() * Math.PI * 2;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, BITE_DAMAGE)
				.add(Attributes.ARMOR, 14.0)
				.add(Attributes.ARMOR_TOUGHNESS, 8.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 64.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_PHASE, (byte) 1);
		builder.define(DATA_ACT, ACT_SWIM);
		builder.define(DATA_JET, new Vector3f());
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DATA_ACT.equals(key)) {
			actStart = tickCount;
		}
	}

	@Override
	protected void registerGoals() {
		// no movement goals (she steers herself) and no HurtByTargetGoal: the threat table decides
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, this::inBasin));
	}

	// ---------------------------------------------------------------- state

	public int phase() {
		return entityData.get(DATA_PHASE);
	}

	public boolean enraged() {
		return phase() >= 2;
	}

	public byte act() {
		return entityData.get(DATA_ACT);
	}

	public boolean isBusy() {
		return act() != ACT_SWIM;
	}

	public BossThreat threat() {
		return threat;
	}

	public int liveMinions() {
		return minions.size();
	}

	public int gulps() {
		return gulps;
	}

	public List<CharybdisPart> parts() {
		return List.copyOf(parts);
	}

	/** The basin floor's centre she circles (her spawn point until a heart is set). */
	public BlockPos floor() {
		return floor != null ? floor : blockPosition();
	}

	public BlockPos anchor() {
		return anchor != null ? anchor : floor();
	}

	public BlockPos heart() {
		return heart;
	}

	/** Where the jet runs (client: the particles' line). */
	public Vec3 jetLine() {
		return new Vec3(entityData.get(DATA_JET));
	}

	/** The middle of her head (the spine's start). */
	public Vec3 headCentre() {
		return position().add(0, getBbHeight() * 0.5, 0);
	}

	/** Which way her head points. */
	public Vec3 look() {
		return Vec3.directionFromRotation(getXRot(), getYHeadRot());
	}

	/** The mouth of her maw. */
	public Vec3 mawPos() {
		return headCentre().add(look().scale(CharybdisSpine.HEAD_BACK));
	}

	private boolean inBasin(LivingEntity e) {
		Vec3 c = Vec3.atBottomCenterOf(floor());
		double dx = e.getX() - c.x, dz = e.getZ() - c.z;
		return dx * dx + dz * dz <= (LEASH + 14) * (LEASH + 14) && e.getY() > c.y - 4 && e.getY() < c.y + SWIM_HIGH + 24;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity e) {
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean isInWall() {
		return false;
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.LEVITATION) && !effect.is(MobEffects.MOVEMENT_SLOWDOWN)
				&& super.canBeAffected(effect);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 240 * 240;
	}

	@Override
	public void travel(Vec3 input) {
		// she moves herself (setPos), through her own water
	}

	// ---------------------------------------------------------------- the ritual's call

	/**
	 * Before she is added: she was called up by the heart at {@code heart} (the pit's bottom); {@code anchor} is the palace her death clears;
	 * {@code floor} the basin floor's centre; {@code share} of her health remains after the silenced altars.
	 */
	public void beginRise(BlockPos heart, BlockPos anchor, BlockPos floor, float share) {
		this.heart = heart.immutable();
		this.anchor = anchor.immutable();
		this.floor = floor.immutable();
		float hp = (float) (getMaxHealth() * Mth.clamp(share, 0.4f, 1f));
		var max = getAttribute(Attributes.MAX_HEALTH);
		if (max != null) {
			max.setBaseValue(hp);
		}
		setHealth(hp);
		setXRot(-90f);
		vel = new Vec3(0, RISE_SPEED, 0);
		spine.reset(headCentre(), new Vec3(0, -1, 0));
		entityData.set(DATA_ACT, ACT_RISE);
		moveTicks = 0;
	}

	/** For a Charybdis placed by hand (/summon, old saves): circle where she is. */
	public void setFloor(BlockPos floor) {
		this.floor = floor == null ? null : floor.immutable();
	}

	public void setAnchor(BlockPos anchor) {
		this.anchor = anchor == null ? null : anchor.immutable();
	}

	// ---------------------------------------------------------------- damage

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide) {
			return false;
		}
		boolean bypass = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		if (!bypass && (act() == ACT_RISE || isDeadOrDying())) {
			return false; // the call isn't finished: she can't be hurt while she rises
		}
		if (source.is(DamageTypeTags.IS_DROWNING)) {
			return false;
		}
		Entity by = source.getEntity();
		if (by instanceof CharybdisBoss || BigHitboxes.body(by) == this) {
			return false;
		}
		if (!bypass) {
			amount = Math.min(amount, getMaxHealth() * HIT_CAP);
		}
		float before = getHealth();
		boolean hurt = super.hurt(source, amount);
		if (hurt && level() instanceof ServerLevel server) {
			threat.record(source, Math.max(0, before - getHealth()));
			if (act() == ACT_SWIM && flinchCd <= 0) {
				triggerAnim("flinch", "hurt");
				flinchCd = 30;
			}
			if (phase() == 1 && isAlive() && getHealth() <= getMaxHealth() * 0.5f && act() != ACT_ROAR) {
				startAct(ACT_ROAR);
			}
		}
		return hurt;
	}

	boolean hurtPart(CharybdisPart part, DamageSource source, float amount) {
		return hurt(source, amount);
	}

	boolean owns(CharybdisPart part) {
		return parts.contains(part);
	}

	@Override
	public void knockback(double strength, double x, double z) {
		// never knocked about
	}

	// ---------------------------------------------------------------- tick

	@Override
	public void tick() {
		super.tick();
		setDeltaMovement(Vec3.ZERO);
		if (level().isClientSide) {
			spine.push(headCentre());
			return;
		}
		if (isRemoved()) {
			return;
		}
		spine.push(headCentre());
		fitParts((ServerLevel) level());
		newcomers.removeIf(p -> {
			if (ServerPlayNetworking.canSend(p, CharybdisNet.Path.TYPE)) {
				ServerPlayNetworking.send(p, new CharybdisNet.Path(getId(), spine.path().stream().map(Vec3::toVector3f).toList()));
			}
			return true;
		});
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		setAirSupply(getMaxAirSupply()); // a sea beast never drowns (canBreatheUnderwater is final in 1.21.1)
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		if (floor == null) {
			floor = BlockPos.containing(position().subtract(0, 12, 0));
		}
		if (spine.empty()) {
			spine.reset(headCentre(), look().scale(-1));
		}
		threat.tick();
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f));
		if (tickCount % 10 == 0) {
			refreshViewers(server);
			minions.removeIf(id -> !(server.getEntity(id) instanceof LivingEntity l) || !l.isAlive());
		}
		flinchCd--;
		lungeCd = Math.max(0, lungeCd - 1);
		tailCd = Math.max(0, tailCd - 1);
		gulpCd = Math.max(0, gulpCd - 1);
		jetCd = Math.max(0, jetCd - 1);
		summonCd = Math.max(0, summonCd - 1);
		LivingEntity target = getTarget();
		if (target != null && (!target.isAlive() || !inBasin(target))) {
			target = null;
		}
		if (act() != ACT_SWIM) {
			tickAct(server, target);
		} else {
			swim(target);
			choose(target);
		}
		setPos(position().add(vel));
		if (enraged() && act() == ACT_SWIM && tickCount % 4 == 0) {
			server.sendParticles(ParticleTypes.BUBBLE, getX(), getY() + 2, getZ(), 8, 4, 3, 4, 0.05);
		}
	}

	/** Test seam: server AI steps now (tickCount advances, the spine and hit-boxes follow, as in a real tick). */
	public void stepForTest(int ticks) {
		for (int i = 0; i < ticks; i++) {
			tickCount++;
			customServerAiStep();
			spine.push(headCentre());
			if (level() instanceof ServerLevel server) {
				fitParts(server);
			}
		}
	}

	private void choose(LivingEntity target) {
		if (target == null) {
			return;
		}
		double toMaw = mawPos().distanceTo(target.position());
		double along = spine.nearest(target.position());
		double fromBody = spine.at(along).distanceTo(target.position()) - CharybdisSpine.radius(along);
		if (tailCd == 0 && along > TAIL_FROM && fromBody < TAIL_RADIUS) {
			startAct(ACT_TAIL);
		} else if (gulpCd == 0 && toMaw < GULP_RADIUS && target.isInWater()) {
			startAct(ACT_GULP);
		} else if (lungeCd == 0 && toMaw < LUNGE_RANGE) {
			startAct(ACT_LUNGE);
		} else if (jetCd == 0 && toMaw > JET_MIN && toMaw < JET_LENGTH) {
			startAct(ACT_JET);
		} else if (summonCd == 0 && minions.size() < MAX_MINIONS) {
			startAct(ACT_SUMMON);
		}
	}

	private double speed() {
		return enraged() ? SWIM_SPEED_ENRAGED : SWIM_SPEED;
	}

	/** Circles the basin, or swims at her target, and always back inside it. */
	private void swim(LivingEntity target) {
		Vec3 c = Vec3.atBottomCenterOf(floor());
		Vec3 want;
		if (target != null) {
			Vec3 to = target.position().add(0, target.getBbHeight() * 0.5, 0);
			Vec3 flat = new Vec3(to.x - getX(), 0, to.z - getZ());
			if (flat.length() > 26) {
				want = to; // closing in
			} else {
				// sweep past them on a wide circle, head turned in
				orbit += 0.018;
				Vec3 around = new Vec3(Math.cos(orbit), 0, Math.sin(orbit)).scale(16);
				want = to.add(around).add(0, 4, 0);
			}
		} else {
			orbit += 0.01;
			want = c.add(Math.cos(orbit) * 22, 14 + Math.sin(orbit * 1.7) * 6, Math.sin(orbit) * 22);
		}
		steer(clamp(want), speed(), 0.06);
		if (target != null) {
			turnHead(target.position().add(0, target.getBbHeight() * 0.5, 0), 10f);
		}
	}

	Vec3 clamp(Vec3 want) {
		Vec3 c = Vec3.atBottomCenterOf(floor());
		Vec3 off = want.subtract(c);
		Vec3 flat = new Vec3(off.x, 0, off.z);
		if (flat.length() > LEASH) {
			flat = flat.normalize().scale(LEASH);
		}
		double y = Mth.clamp(off.y, SWIM_LOW, SWIM_HIGH);
		return c.add(flat.x, y, flat.z);
	}

	/** Swims toward {@code want}: the velocity turns {@code turn} of the way each tick, so her long body curves smoothly. */
	private void steer(Vec3 want, double speed, double turn) {
		Vec3 d = want.subtract(headCentre());
		double len = d.length();
		Vec3 aim = len < 1e-3 ? vel : d.scale(Math.min(speed, len) / len);
		vel = vel.lerp(aim, turn);
		if (vel.length() > speed) {
			vel = vel.normalize().scale(speed);
		}
		if (vel.lengthSqr() > 1.0e-4) {
			face(vel, 6f);
		}
	}

	private void face(Vec3 dir, float maxStep) {
		if (dir.horizontalDistanceSqr() > 1.0e-5) {
			float yaw = (float) (Mth.atan2(dir.z, dir.x) * (180.0 / Math.PI)) - 90.0f;
			float now = Mth.approachDegrees(getYRot(), yaw, maxStep);
			setYRot(now);
			yBodyRot = now;
			yHeadRot = Mth.approachDegrees(yHeadRot, now, maxStep * 1.5f);
		}
		float pitch = (float) -(Mth.atan2(dir.y, Math.sqrt(dir.horizontalDistanceSqr())) * (180.0 / Math.PI));
		setXRot(Mth.approach(getXRot(), pitch, maxStep));
	}

	/** Her head turns toward {@code at} (up to 70 degrees off her body). */
	private void turnHead(Vec3 at, float maxStep) {
		Vec3 d = at.subtract(headCentre());
		float yaw = (float) (Mth.atan2(d.z, d.x) * (180.0 / Math.PI)) - 90.0f;
		float rel = Mth.clamp(Mth.wrapDegrees(yaw - yBodyRot), -70f, 70f);
		yHeadRot = Mth.approachDegrees(yHeadRot, yBodyRot + rel, maxStep);
		float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.horizontalDistanceSqr())) * (180.0 / Math.PI));
		setXRot(Mth.approach(getXRot(), Mth.clamp(pitch, -80f, 80f), maxStep));
	}

	// ---------------------------------------------------------------- acts

	/** Starts an act (test seam too). */
	public void startAct(byte which) {
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		entityData.set(DATA_ACT, which);
		moveTicks = 0;
		movesUsed++;
		struck.clear();
		String clip = switch (which) {
			case ACT_RISE -> "rise";
			case ACT_LUNGE -> "bite";
			case ACT_TAIL -> "tail_slam";
			case ACT_GULP -> "gulp";
			case ACT_JET -> "jet";
			case ACT_SUMMON -> "summon";
			case ACT_ROAR -> "roar";
			default -> null;
		};
		if (clip != null) {
			triggerAnim("action", clip);
		}
		switch (which) {
			case ACT_LUNGE -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.5f, 0.5f);
			case ACT_TAIL -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.HOSTILE, 2.5f, 0.5f);
			case ACT_GULP -> {
				gulps++;
				boolean great = gulps % 3 == 0;
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.HOSTILE, 3.0f, 0.4f);
				Component msg = Component.translatable(great ? "projecthero.atlantis.charybdis.great_gulp" : "projecthero.atlantis.charybdis.gulp",
						(gulps - 1) % 3 + 1).withStyle(great ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.DARK_AQUA);
				for (ServerPlayer p : AtlantisClearing.playersNear(level, blockPosition(), BAR_RANGE)) {
					p.displayClientMessage(msg, true);
				}
			}
			case ACT_JET -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.GUARDIAN_ATTACK, SoundSource.HOSTILE, 3.0f, 0.4f);
			case ACT_SUMMON -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.HOSTILE, 2.0f, 1.2f);
			case ACT_ROAR -> {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 4.0f, 0.5f);
				for (ServerPlayer p : AtlantisClearing.playersNear(level, blockPosition(), BAR_RANGE)) {
					p.displayClientMessage(Component.translatable("projecthero.atlantis.charybdis.roar").withStyle(ChatFormatting.RED), false);
				}
			}
			default -> {
			}
		}
	}

	private int cd(int base, int spread) {
		int v = base + random.nextInt(spread);
		return enraged() ? (int) (v * 0.7f) : v;
	}

	private void endAct() {
		entityData.set(DATA_ACT, ACT_SWIM);
		moveTicks = 0;
	}

	private void tickAct(ServerLevel level, LivingEntity t) {
		moveTicks++;
		switch (act()) {
			case ACT_RISE -> tickRise(level, t);
			case ACT_LUNGE -> tickLunge(level, t);
			case ACT_TAIL -> tickTail(level);
			case ACT_GULP -> tickGulp(level, t);
			case ACT_JET -> tickJet(level, t);
			case ACT_SUMMON -> {
				vel = vel.scale(0.85);
				if (t != null) {
					turnHead(t.position(), 6f);
				}
				if (moveTicks % 3 == 0) {
					Vec3 m = mawPos();
					level.sendParticles(ParticleTypes.NAUTILUS, m.x, m.y, m.z, 10, 2.0, 2.0, 2.0, 0.6);
				}
				if (moveTicks == SUMMON_WINDUP) {
					summon(level, enraged() ? 3 : 2);
				}
				if (moveTicks >= SUMMON_TICKS) {
					endAct();
					summonCd = cd(360, 120);
				}
			}
			case ACT_ROAR -> {
				vel = vel.scale(0.8);
				if (moveTicks % 2 == 0) {
					level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 2, getZ(), 20, 3.0, 2.0, 3.0, 0.3);
				}
				if (moveTicks == ROAR_FLIP) {
					enterPhaseTwo(level);
				}
				if (moveTicks >= ROAR_TICKS) {
					endAct();
				}
			}
			default -> endAct();
		}
	}

	/** Out of the pit, straight up, then a roar at the top that throws everyone back. */
	private void tickRise(ServerLevel level, LivingEntity t) {
		Vec3 c = Vec3.atBottomCenterOf(floor());
		double apex = c.y + REAR_HEIGHT - CharybdisSpine.HEAD_BACK;
		if (headCentre().y < apex) {
			vel = new Vec3(0, RISE_SPEED, 0);
			setXRot(-90f);
			moveTicks = Math.min(moveTicks, 1);
			if (tickCount % 2 == 0) {
				level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY(), getZ(), 30, 4.0, 1.0, 4.0, 0.5);
				level.sendParticles(VIOLET, getX(), getY() + 3, getZ(), 6, 3.0, 2.0, 3.0, 0.0);
			}
			return;
		}
		vel = Vec3.ZERO;
		if (moveTicks == 2) {
			triggerAnim("action", "roar");
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 5.0f, 0.4f);
			for (ServerPlayer p : AtlantisClearing.playersNear(level, blockPosition(), BAR_RANGE)) {
				p.displayClientMessage(Component.translatable("projecthero.atlantis.charybdis.awake").withStyle(ChatFormatting.AQUA), false);
			}
		}
		// she bows her head from the sky down toward the fight
		float want = t != null ? (float) -(Mth.atan2(t.getY() - headCentre().y, Math.sqrt(t.distanceToSqr(headCentre().x, t.getY(), headCentre().z)))
				* (180.0 / Math.PI)) : -20f;
		setXRot(Mth.approach(getXRot(), Mth.clamp(want, -70f, 50f), 2.5f));
		if (t != null) {
			turnHead(t.position(), 3f);
		}
		if (moveTicks == 2 + ROAR_FLIP) {
			Vec3 m = mawPos();
			level.sendParticles(ParticleTypes.SONIC_BOOM, m.x, m.y, m.z, 1, 0, 0, 0, 0);
			for (ServerPlayer p : AtlantisClearing.playersNear(level, blockPosition(), 16)) {
				if (enemy(p)) {
					Vec3 away = p.position().subtract(position()).multiply(1, 0, 1);
					away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
					p.push(away.x * 1.6, 0.4, away.z * 1.6);
					p.hurtMarked = true;
				}
			}
		}
		if (moveTicks >= 2 + RISE_ROAR) {
			endAct();
			vel = look().multiply(1, 0, 1).normalize().scale(0.2).add(0, -0.15, 0);
			lungeCd = 30;
			gulpCd = 160;
		}
	}

	private void tickLunge(ServerLevel level, LivingEntity t) {
		if (moveTicks < LUNGE_WINDUP) {
			vel = vel.scale(0.8);
			if (t != null) {
				turnHead(t.position().add(0, t.getBbHeight() * 0.5, 0), 9f);
				face(t.position().subtract(headCentre()), 4f);
			}
			return;
		}
		if (moveTicks == LUNGE_WINDUP) {
			Vec3 aim = t != null ? t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(mawPos()) : look();
			vel = aim.lengthSqr() < 1e-4 ? look().scale(LUNGE_SPEED) : aim.normalize().scale(LUNGE_SPEED);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 3.0f, 0.5f);
		}
		if (moveTicks <= LUNGE_WINDUP + 12) {
			Vec3 c = clamp(headCentre().add(vel));
			if (c.distanceToSqr(headCentre().add(vel)) > 0.25) {
				vel = c.subtract(headCentre()); // the basin's edge stops her
			}
			face(vel, 3f);
			biteAt(level);
		} else {
			vel = vel.scale(0.75);
		}
		if (moveTicks >= LUNGE_TICKS) {
			endAct();
			lungeCd = cd(70, 40);
		}
	}

	/** Her jaws close on whoever is in her maw (test seam too). Returns how many she bit. */
	public int biteAt(ServerLevel level) {
		Vec3 jaws = mawPos();
		int n = 0;
		for (ServerPlayer p : AtlantisClearing.playersNear(level, BlockPos.containing(jaws), BITE_REACH + 2)) {
			if (enemy(p) && !struck.contains(p.getUUID()) && p.position().add(0, p.getBbHeight() * 0.5, 0).distanceTo(jaws) <= BITE_REACH) {
				struck.add(p.getUUID());
				p.hurt(damageSources().mobAttack(this), BITE_DAMAGE);
				p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
				level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, p.getX(), p.getY() + 1, p.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
				n++;
			}
		}
		return n;
	}

	private void tickTail(ServerLevel level) {
		vel = vel.scale(0.85);
		if (moveTicks < TAIL_WINDUP) {
			if (moveTicks % 3 == 0) {
				Vec3 tip = spine.at(CharybdisSpine.LENGTH - 6);
				level.sendParticles(ParticleTypes.BUBBLE, tip.x, tip.y + 4, tip.z, 12, 2.0, 3.0, 2.0, 0.1);
			}
		} else if (moveTicks == TAIL_WINDUP) {
			tailImpact(level);
		}
		if (moveTicks >= TAIL_TICKS) {
			endAct();
			tailCd = cd(140, 60);
		}
	}

	/** The tail crashes down (test seam too): everyone within {@link #TAIL_RADIUS} of her tail. Returns how many it struck. */
	public int tailImpact(ServerLevel level) {
		int n = 0;
		Vec3 tip = spine.at(CharybdisSpine.LENGTH - 8);
		level.playSound(null, tip.x, tip.y, tip.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.0f, 0.5f);
		for (int k = 0; k < 24; k++) {
			double a = k * Math.PI * 2 / 24;
			level.sendParticles(FOAM, tip.x + Math.cos(a) * TAIL_RADIUS * 0.7, tip.y, tip.z + Math.sin(a) * TAIL_RADIUS * 0.7, 3, 0.4, 0.4, 0.4, 0);
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, tip.x + Math.cos(a) * TAIL_RADIUS, tip.y, tip.z + Math.sin(a) * TAIL_RADIUS, 2, 0.2, 0.2, 0.2, 0.1);
		}
		for (ServerPlayer p : AtlantisClearing.playersNear(level, BlockPos.containing(tip), CharybdisSpine.LENGTH)) {
			if (!enemy(p)) {
				continue;
			}
			double best = Double.MAX_VALUE;
			Vec3 near = tip;
			for (double s = TAIL_FROM; s <= CharybdisSpine.LENGTH; s += 2) {
				Vec3 q = spine.at(s);
				double d = q.distanceTo(p.position().add(0, 0.9, 0)) - CharybdisSpine.radius(s);
				if (d < best) {
					best = d;
					near = q;
				}
			}
			if (best > TAIL_RADIUS) {
				continue;
			}
			p.hurt(damageSources().mobAttack(this), TAIL_DAMAGE);
			Vec3 away = p.position().subtract(near).multiply(1, 0, 1);
			away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
			p.push(away.x * 1.6, 0.6, away.z * 1.6);
			p.hurtMarked = true;
			n++;
		}
		return n;
	}

	private int gulpRun() {
		return enraged() ? GULP_RUN * 7 / 5 : GULP_RUN;
	}

	private boolean greatGulp() {
		return gulps > 0 && gulps % 3 == 0;
	}

	private void tickGulp(ServerLevel level, LivingEntity t) {
		vel = vel.scale(0.8).add(0, 0.01, 0);
		if (t != null) {
			turnHead(t.position().add(0, t.getBbHeight() * 0.5, 0), moveTicks < GULP_WINDUP ? 6f : 1.2f);
		}
		if (moveTicks < GULP_WINDUP) {
			return;
		}
		int k = moveTicks - GULP_WINDUP;
		if (k < gulpRun()) {
			pullTick(level, k);
			if (k % 2 == 0) {
				inflow(level, k);
			}
			if (k % 20 == 0) {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.HOSTILE, 3.0f, 0.5f);
			}
		} else if (k == gulpRun()) {
			triggerAnim("action", "spit");
			spit(level);
		} else if (k >= gulpRun() + GULP_SPIT) {
			endAct();
			gulpCd = cd(300, 100);
		}
	}

	/** One tick of the gulp's pull (test seam too): drags swimmers toward her maw, tears at those in it. Returns how many it pulled. */
	public int pullTick(ServerLevel level, int k) {
		Vec3 maw = mawPos();
		double radius = greatGulp() ? GREAT_GULP_RADIUS : GULP_RADIUS;
		int n = 0;
		for (ServerPlayer p : AtlantisClearing.playersNear(level, BlockPos.containing(maw), radius + 1)) {
			if (!enemy(p) || !p.isInWater()) {
				continue; // only the sea flows into her
			}
			Vec3 at = p.position().add(0, p.getBbHeight() * 0.5, 0);
			Vec3 to = maw.subtract(at);
			double d = to.length();
			if (d > radius || d < 1.0e-3 || sheltered(level, maw, p)) {
				continue;
			}
			double pull = (0.03 + 0.09 * (1.0 - d / radius)) * (greatGulp() ? 1.25 : 1.0);
			p.push(to.x / d * pull, to.y / d * pull, to.z / d * pull);
			p.hurtMarked = true;
			n++;
			if (d <= SWALLOW_RADIUS && k % 10 == 0) {
				p.hurt(damageSources().mobAttack(this), SWALLOW_DAMAGE);
				p.setAirSupply(Math.max(-19, p.getAirSupply() - 40));
			}
		}
		return n;
	}

	/** A wall or a pillar between you and her maw keeps the sea from dragging you in. */
	private boolean sheltered(ServerLevel level, Vec3 maw, Player p) {
		Vec3 eye = p.getEyePosition();
		Vec3 from = maw.add(eye.subtract(maw).normalize().scale(1.5));
		return level.clip(new ClipContext(from, eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.BLOCK;
	}

	private void inflow(ServerLevel level, int k) {
		Vec3 maw = mawPos();
		double radius = greatGulp() ? GREAT_GULP_RADIUS : GULP_RADIUS;
		for (int arm = 0; arm < 6; arm++) {
			double a = k * 0.2 + arm * Math.PI / 3;
			Vec3 side = new Vec3(Math.cos(a), Math.sin(a) * 0.6, Math.sin(a + 1.3));
			for (int i = 1; i <= 6; i++) {
				Vec3 p = maw.add(side.scale(radius * (1 - i / 7.0)));
				level.sendParticles(ParticleTypes.BUBBLE, p.x, p.y, p.z, 1, 0.2, 0.2, 0.2, 0);
			}
		}
		level.sendParticles(FOAM, maw.x, maw.y, maw.z, 4, 1.0, 1.0, 1.0, 0);
	}

	/** She spits the sea back out (test seam too): everyone close in front of her maw. Returns how many it struck. */
	public int spit(ServerLevel level) {
		Vec3 maw = mawPos(), look = look();
		level.playSound(null, maw.x, maw.y, maw.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.5f, 0.7f);
		for (int i = 0; i < 40; i++) {
			Vec3 p = maw.add(look.scale(1 + random.nextDouble() * SPIT_RADIUS)).add(random.nextGaussian() * 2, random.nextGaussian() * 2, random.nextGaussian() * 2);
			level.sendParticles(FOAM, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0);
		}
		int n = 0;
		for (ServerPlayer p : AtlantisClearing.playersNear(level, BlockPos.containing(maw), SPIT_RADIUS + 1)) {
			Vec3 off = p.position().add(0, p.getBbHeight() * 0.5, 0).subtract(maw);
			if (!enemy(p) || off.length() > SPIT_RADIUS || (off.lengthSqr() > 4 && off.normalize().dot(look) < 0.0)) {
				continue;
			}
			p.hurt(damageSources().mobAttack(this), SPIT_DAMAGE);
			Vec3 away = off.lengthSqr() < 1e-4 ? look : off.normalize();
			p.push(away.x * 2.0, away.y * 2.0 + 0.3, away.z * 2.0);
			p.hurtMarked = true;
			n++;
		}
		return n;
	}

	private void tickJet(ServerLevel level, LivingEntity t) {
		vel = vel.scale(0.8);
		Vec3 maw = mawPos();
		if (moveTicks <= JET_LOCK && t != null) {
			turnHead(t.position().add(0, t.getBbHeight() * 0.5, 0), 8f);
			Vec3 d = t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(maw);
			jetDir = d.lengthSqr() < 1e-4 ? look() : d.normalize();
			jetFrom = maw;
			entityData.set(DATA_JET, jetDir.toVector3f());
		}
		if (moveTicks < JET_WINDUP) {
			level.sendParticles(VIOLET, maw.x, maw.y, maw.z, 6, 1.0, 1.0, 1.0, 0);
			if (moveTicks > JET_LOCK) {
				for (int i = 2; i < 12; i++) { // the aim, shown before it fires
					Vec3 p = jetFrom.add(jetDir.scale(i * 3.0));
					level.sendParticles(ParticleTypes.BUBBLE, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0);
				}
			}
			return;
		}
		if (moveTicks == JET_WINDUP) {
			jetHit(level);
		}
		if (moveTicks >= JET_TICKS) {
			endAct();
			jetCd = cd(90, 40);
		}
	}

	/** The jet fires along its locked line (test seam too). Returns how many it struck. */
	public int jetHit(ServerLevel level) {
		if (jetFrom.equals(Vec3.ZERO)) {
			jetFrom = mawPos();
			jetDir = look();
		}
		level.playSound(null, jetFrom.x, jetFrom.y, jetFrom.z, SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.HOSTILE, 3.0f, 0.5f);
		for (double s = 1; s <= JET_LENGTH; s += 0.8) {
			Vec3 p = jetFrom.add(jetDir.scale(s));
			level.sendParticles(FOAM, p.x, p.y, p.z, 2, 0.3, 0.3, 0.3, 0);
			if ((int) s % 3 == 0) {
				level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.x, p.y, p.z, 1, 0.2, 0.2, 0.2, 0.1);
			}
		}
		int n = 0;
		for (ServerPlayer p : AtlantisClearing.playersNear(level, BlockPos.containing(jetFrom), JET_LENGTH + 2)) {
			if (!enemy(p)) {
				continue;
			}
			Vec3 at = p.position().add(0, p.getBbHeight() * 0.5, 0);
			double along = at.subtract(jetFrom).dot(jetDir);
			if (along < 0 || along > JET_LENGTH || jetFrom.add(jetDir.scale(along)).distanceTo(at) > JET_WIDTH) {
				continue;
			}
			p.hurt(damageSources().mobAttack(this), JET_DAMAGE);
			p.push(jetDir.x * 1.2, jetDir.y * 1.2 + 0.2, jetDir.z * 1.2);
			p.hurtMarked = true;
			n++;
		}
		return n;
	}

	/** Call of the Deep (test seam): up to {@code count} guardians (and in phase 2 a soldier), never past the cap. */
	public int summon(ServerLevel level, int count) {
		int raised = 0;
		for (int i = 0; i < count && minions.size() < MAX_MINIONS; i++) {
			Vec3 at = clamp(mawPos().add(random.nextGaussian() * 4, random.nextGaussian() * 2, random.nextGaussian() * 4));
			BlockPos spot = BlockPos.containing(at);
			Mob m;
			if (enraged() && i == count - 1) {
				AtlanteanSoldier s = AtlantisEntityTypes.SOLDIER.create(level);
				if (s != null) {
					s.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, random.nextFloat() * 360f, 0f);
					s.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), MobSpawnType.MOB_SUMMONED, null);
				}
				m = s;
			} else {
				Guardian g = EntityType.GUARDIAN.create(level);
				if (g != null) {
					g.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, random.nextFloat() * 360f, 0f);
					g.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), MobSpawnType.MOB_SUMMONED, null);
				}
				m = g;
			}
			if (m == null) {
				continue;
			}
			m.setPersistenceRequired();
			if (getTarget() != null) {
				m.setTarget(getTarget());
			}
			level.addFreshEntity(m);
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, m.getX(), m.getY() + 0.5, m.getZ(), 20, 0.4, 0.6, 0.4, 0.2);
			minions.add(m.getUUID());
			raised++;
		}
		return raised;
	}

	private void enterPhaseTwo(ServerLevel level) {
		entityData.set(DATA_PHASE, (byte) 2);
		bar.setColor(BossEvent.BossBarColor.RED);
		bar.setName(Component.translatable("projecthero.atlantis.charybdis.enraged_bar").withStyle(ChatFormatting.RED));
		gulpCd = Math.min(gulpCd, 60);
		Vec3 m = mawPos();
		level.sendParticles(ParticleTypes.EXPLOSION, m.x, m.y, m.z, 4, 2.0, 1.0, 2.0, 0.0);
		for (ServerPlayer p : AtlantisClearing.playersNear(level, BlockPos.containing(m), 12)) {
			if (enemy(p)) {
				Vec3 away = p.position().subtract(m).normalize();
				p.push(away.x * 1.2, 0.4, away.z * 1.2);
				p.hurtMarked = true;
			}
		}
	}

	static boolean enemy(Player p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator();
	}

	// ---------------------------------------------------------------- hit-boxes

	private void fitParts(ServerLevel server) {
		if (spine.empty() || isDeadOrDying()) {
			return;
		}
		double from = CharybdisSpine.HEAD_BACK, seg = (CharybdisSpine.LENGTH - 3 - from) / PARTS;
		for (int i = 0; i < PARTS; i++) {
			AABB want = spine.box(from + i * seg, from + (i + 1) * seg);
			if (i == parts.size() || parts.get(i).isRemoved() || !parts.get(i).isAlive()) {
				CharybdisPart p = new CharybdisPart(this, i, want);
				server.addFreshEntity(p);
				if (i == parts.size()) {
					parts.add(p);
				} else {
					parts.set(i, p).discard();
				}
			} else {
				parts.get(i).fit(want);
			}
		}
	}

	// ---------------------------------------------------------------- boss bar

	private void refreshViewers(ServerLevel level) {
		Vec3 c = Vec3.atCenterOf(floor());
		viewers.removeIf(p -> {
			boolean keep = p.isAlive() && !p.isRemoved() && p.level() == level && (p.distanceToSqr(c) <= (BAR_RANGE + 8) * (BAR_RANGE + 8)
					|| p.distanceToSqr(this) <= (BAR_RANGE + 8) * (BAR_RANGE + 8));
			if (!keep) {
				bar.removePlayer(p);
			}
			return !keep;
		});
		for (ServerPlayer p : level.players()) {
			if (!viewers.contains(p) && !p.isSpectator() && (p.distanceToSqr(c) <= BAR_RANGE * BAR_RANGE || p.distanceToSqr(this) <= BAR_RANGE * BAR_RANGE)) {
				viewers.add(p);
				bar.addPlayer(p);
			}
		}
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		newcomers.add(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		viewers.remove(player);
		bar.removePlayer(player);
	}

	// ---------------------------------------------------------------- death

	@Override
	public void die(DamageSource source) {
		if (dead || isRemoved()) {
			return;
		}
		entityData.set(DATA_ACT, ACT_SWIM);
		super.die(source);
		triggerAnim("action", "death");
		bar.removeAllPlayers();
		viewers.clear();
		if (level() instanceof ServerLevel server) {
			for (UUID id : minions) {
				if (server.getEntity(id) instanceof Mob m && m.isAlive()) {
					server.sendParticles(ParticleTypes.BUBBLE_POP, m.getX(), m.getY() + 0.5, m.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
					m.discard();
				}
			}
			minions.clear();
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_DEATH, SoundSource.HOSTILE, 4.0f, 0.4f);
			if (!reported) {
				reported = true;
				AtlantisClearing.bossDefeated(server, anchor());
				if (heart != null && server.getBlockEntity(heart) instanceof MaelstromHeartBlockEntity be) {
					be.onSlain(server);
				}
			}
		}
	}

	/** Her death: she sinks, head first, back down into the pit she came from. */
	@Override
	protected void tickDeath() {
		++deathTime;
		if (level() instanceof ServerLevel server) {
			Vec3 pit = Vec3.atBottomCenterOf(heart != null ? heart : floor()).add(0, -12, 0);
			Vec3 d = pit.subtract(headCentre());
			Vec3 aim = d.lengthSqr() < 1 ? new Vec3(0, -0.3, 0) : d.normalize().scale(0.36);
			vel = vel.lerp(aim, 0.08);
			setPos(position().add(vel));
			face(vel, 3f);
			spine.push(headCentre());
			if (deathTime % 3 == 0) {
				server.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 2, getZ(), 16, 3.0, 2.0, 3.0, 0.1);
				Vec3 mid = spine.at(CharybdisSpine.LENGTH * 0.5);
				server.sendParticles(ParticleTypes.BUBBLE, mid.x, mid.y, mid.z, 10, 3.0, 2.0, 3.0, 0.05);
			}
			if (deathTime >= DEATH_TICKS && !isRemoved()) {
				server.sendParticles(ParticleTypes.BUBBLE_POP, getX(), getY() + 2, getZ(), 200, 4.0, 3.0, 4.0, 0.1);
				server.playSound(null, getX(), getY(), getZ(), SoundEvents.CONDUIT_DEACTIVATE, SoundSource.HOSTILE, 4.0f, 0.4f);
				level().broadcastEntityEvent(this, (byte) 60);
				remove(Entity.RemovalReason.KILLED);
			}
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		bar.removeAllPlayers();
		viewers.clear();
		if (level() instanceof ServerLevel && !isRemoved()) {
			List<CharybdisPart> old = List.copyOf(parts);
			parts.clear();
			old.forEach(Entity::discard);
		}
		super.remove(reason);
	}

	// ---------------------------------------------------------------- sounds

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ELDER_GUARDIAN_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ELDER_GUARDIAN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ELDER_GUARDIAN_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.45f;
	}

	@Override
	protected float getSoundVolume() {
		return 4.0f;
	}

	// ---------------------------------------------------------------- save

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (floor != null) {
			tag.put("BasinFloor", NbtUtils.writeBlockPos(floor));
		}
		if (anchor != null) {
			tag.put("LairHome", NbtUtils.writeBlockPos(anchor));
		}
		if (heart != null) {
			tag.put("Heart", NbtUtils.writeBlockPos(heart));
		}
		tag.putByte("BeastPhase", (byte) phase());
		tag.putInt("Gulps", gulps);
		// her body's path, so a reloaded chunk brings her back coiled where she was, not straightened out
		// doubles, not floats: far from the origin (CI runs tests at x ~ -11,500,000) a float is only good to about a block
		List<Vec3> path = spine.path();
		net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
		for (Vec3 v : path) {
			list.add(net.minecraft.nbt.DoubleTag.valueOf(v.x));
			list.add(net.minecraft.nbt.DoubleTag.valueOf(v.y));
			list.add(net.minecraft.nbt.DoubleTag.valueOf(v.z));
		}
		tag.put("SpineD", list);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		NbtUtils.readBlockPos(tag, "BasinFloor").ifPresent(p -> floor = p);
		NbtUtils.readBlockPos(tag, "LairHome").ifPresent(p -> anchor = p);
		NbtUtils.readBlockPos(tag, "Heart").ifPresent(p -> heart = p);
		int phase = Math.max(1, Math.min(2, tag.getByte("BeastPhase")));
		entityData.set(DATA_PHASE, (byte) phase);
		if (phase == 2) {
			bar.setColor(BossEvent.BossBarColor.RED);
			bar.setName(Component.translatable("projecthero.atlantis.charybdis.enraged_bar").withStyle(ChatFormatting.RED));
		}
		gulps = tag.getInt("Gulps");
		net.minecraft.nbt.ListTag list = tag.getList("SpineD", net.minecraft.nbt.Tag.TAG_DOUBLE);
		boolean doubles = list.size() >= 6;
		if (!doubles) {
			list = tag.getList("Spine", net.minecraft.nbt.Tag.TAG_FLOAT); // a save from before the doubles
		}
		if (list.size() >= 6) {
			List<Vec3> path = new java.util.ArrayList<>();
			for (int i = 0; i + 2 < list.size(); i += 3) {
				path.add(doubles ? new Vec3(list.getDouble(i), list.getDouble(i + 1), list.getDouble(i + 2))
						: new Vec3(list.getFloat(i), list.getFloat(i + 1), list.getFloat(i + 2)));
			}
			spine.load(path);
		}
	}

	// ---------------------------------------------------------------- GeckoLib

	public static final String[] ACTION_CLIPS = { "rise", "bite", "tail_slam", "gulp", "spit", "jet", "summon", "roar", "death" };

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		AnimationController<CharybdisBoss> action = new AnimationController<>(this, "action", 4,
				state -> state.setAndContinue(RawAnimation.begin().thenLoop("animation.charybdis.maw_idle")));
		for (String name : ACTION_CLIPS) {
			action.triggerableAnim(name, RawAnimation.begin().thenPlay("animation.charybdis." + name));
		}
		controllers.add(action);
		controllers.add(new AnimationController<>(this, "main", 6, this::mainPredicate));
		AnimationController<CharybdisBoss> flinch = new AnimationController<>(this, "flinch", 2, state -> PlayState.STOP);
		flinch.triggerableAnim("hurt", RawAnimation.begin().thenPlay("animation.charybdis.hurt"));
		controllers.add(flinch);
	}

	private PlayState mainPredicate(AnimationState<CharybdisBoss> state) {
		if (isDeadOrDying()) {
			return PlayState.STOP;
		}
		return state.setAndContinue(RawAnimation.begin().thenLoop(act() == ACT_SWIM ? "animation.charybdis.swim" : "animation.charybdis.idle"));
	}
}
