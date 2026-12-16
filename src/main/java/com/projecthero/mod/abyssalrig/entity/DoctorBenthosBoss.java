package com.projecthero.mod.abyssalrig.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.joml.Vector3f;

import com.projecthero.mod.abyssalrig.RigClearing;
import com.projecthero.mod.abyssalrig.RigEntityTypes;
import com.projecthero.mod.abyssalrig.RigMobs;
import com.projecthero.mod.event.boss.BossThreat;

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
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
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
 * v0.18.7: <b>Doctor Benthos</b>, the Abyssal Research Rig's boss -- a marine biologist who spliced himself with his own
 * specimens, sealed inside a heavy brass-and-steel diving mech (a domed glass helmet full of murky water with his
 * mutated face behind it, a harpoon launcher on the right arm, a three-fingered crusher claw on the left, torpedo racks
 * on the shoulders, ballast tanks and a sonar dish on the back). Custom GeckoLib body (~3 blocks).
 *
 * <p>Tier 4: {@link #MAX_HEALTH} health, 14 armour / 6 toughness, full knockback resistance, no fall damage, breathes
 * water. Shared {@link BossThreat} table (range 48, held while a move is in flight) so he switches to whoever hurts him
 * most; boss bar within {@link #BAR_RANGE}; bound to the reactor room (walked home past {@link #LEASH}, put back past
 * {@link #TETHER}).
 *
 * <table>
 * <caption>Moves</caption>
 * <tr><td>Harpoon Pull</td><td>6-22, sight</td><td>{@link #HARPOON_AIM}-tick aim (a cable of sparks tracks the target,
 * locking {@link #HARPOON_LOCK} ticks before the shot); the harpoon flies the locked line: the first player on it takes
 * {@link #HARPOON_DAMAGE} and is reeled in for {@link #REEL_TICKS} ticks. Side-step after the lock.</td></tr>
 * <tr><td>Sonar Pulse</td><td>within 14</td><td>{@link #SONAR_CHARGE}-tick charge, then a ring sweeps out to
 * {@link #SONAR_RADIUS} over {@link #SONAR_SWEEP} ticks: {@link #SONAR_DAMAGE}, Darkness and Glowing, thrown outward -- unless
 * a solid block (the reactor pillars) stands between you and his helmet. Phase 2: a second ring.</td></tr>
 * <tr><td>Torpedo Volley</td><td>sight</td><td>{@link #TORPEDO_LOCK}-tick lock, then 4 (6 in phase 2) slow homing
 * {@link RigTorpedo}s one per {@link #TORPEDO_GAP} ticks.</td></tr>
 * <tr><td>Release the Specimens</td><td>any</td><td>{@link #SUMMON_CAST}-tick call; the specimen pods round the room
 * shatter one by one: 2 (+1 per extra player) mutants, at most 4 (+1 per extra player, max 6) of his alive.</td></tr>
 * <tr><td>Crusher Claw</td><td>within 4</td><td>{@link #CLAW_WINDUP}-tick raise, then {@link #CLAW_DAMAGE} + a hard throw
 * in front.</td></tr>
 * <tr><td>Overpressure</td><td>at 50%</td><td>{@link #OVERPRESSURE_TICKS} ticks, untouchable: the mech vents, phase 2
 * (bar red, moves 30% sooner, more torpedoes, double sonar).</td></tr>
 * </table>
 * No beams (nothing for {@code BeamClash}). Death: {@link #DEATH_TICKS} ticks of sparks and bubbles, his specimens die
 * with him, {@link RigClearing#bossDefeated} opens the specimen vaults.
 */
public class DoctorBenthosBoss extends Monster implements GeoEntity {
	public static final double MAX_HEALTH = 1100.0;
	public static final double BAR_RANGE = 48.0;
	public static final double LEASH = 18.0;
	public static final double TETHER = 30.0;
	public static final int HARPOON_AIM = 16;
	public static final int HARPOON_LOCK = 6;
	public static final double HARPOON_RANGE = 24.0;
	public static final float HARPOON_DAMAGE = 6.0f;
	public static final int REEL_TICKS = 12;
	public static final int SONAR_CHARGE = 20;
	public static final int SONAR_SWEEP = 12;
	public static final double SONAR_RADIUS = 14.0;
	public static final float SONAR_DAMAGE = 7.0f;
	public static final int TORPEDO_LOCK = 16;
	public static final int TORPEDO_GAP = 4;
	public static final int SUMMON_CAST = 30;
	public static final int CLAW_WINDUP = 12;
	public static final float CLAW_DAMAGE = 12.0f;
	public static final int OVERPRESSURE_TICKS = 40;
	public static final int DEATH_TICKS = 60;

	public static final byte MOVE_NONE = 0;
	public static final byte MOVE_HARPOON = 1;
	public static final byte MOVE_SONAR = 2;
	public static final byte MOVE_TORPEDO = 3;
	public static final byte MOVE_SUMMON = 4;
	public static final byte MOVE_CLAW = 5;
	public static final byte MOVE_OVERPRESSURE = 6;
	static final String[] CLIPS = { "", "harpoon", "sonar", "torpedo", "summon", "claw", "overpressure" };

	private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(DoctorBenthosBoss.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> DATA_MOVE = SynchedEntityData.defineId(DoctorBenthosBoss.class, EntityDataSerializers.BYTE);
	private static final DustParticleOptions CABLE = new DustParticleOptions(new Vector3f(0.75f, 0.8f, 0.85f), 0.8f);
	private static final DustParticleOptions SONAR = new DustParticleOptions(new Vector3f(0.3f, 0.95f, 1.0f), 1.6f);
	private static final DustParticleOptions LOCK = new DustParticleOptions(new Vector3f(1.0f, 0.25f, 0.2f), 1.2f);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final BossThreat threat = new BossThreat(this).range(48).holdWhile(() -> this.move != MOVE_NONE);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.doctor_benthos").withStyle(ChatFormatting.AQUA),
			BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Set<ServerPlayer> viewers = new HashSet<>();
	private final List<UUID> minions = new ArrayList<>();
	private final List<BlockPos> pods = new ArrayList<>();
	private BlockPos home;
	private boolean reported;
	private boolean overpressured;
	byte move = MOVE_NONE;
	int moveTicks;
	int harpoonCd = 60;
	int sonarCd = 120;
	int torpedoCd = 90;
	int summonCd = 200;
	int clawCd = 20;
	private Vec3 aimPoint;
	private int hookedId = -1;
	private int reelLeft;
	private double sonarPrev;
	private final Set<UUID> sonarHit = new HashSet<>();
	private int torpedoTargetId = -1;
	public int movesUsed;

	public DoctorBenthosBoss(EntityType<? extends DoctorBenthosBoss> type, Level level) {
		super(type, level);
		this.xpReward = 400;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, 0.22)
				.add(Attributes.ATTACK_DAMAGE, 12.0)
				.add(Attributes.ARMOR, 14.0)
				.add(Attributes.ARMOR_TOUGHNESS, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_PHASE, (byte) 1);
		builder.define(DATA_MOVE, MOVE_NONE);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 24f));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true)); // the threat table takes over once hit
	}

	// ---------------------------------------------------------------- accessors / seams

	public BossThreat threat() {
		return threat;
	}

	public int phase() {
		return entityData.get(DATA_PHASE);
	}

	public byte move() {
		return move;
	}

	public byte syncedMove() {
		return entityData.get(DATA_MOVE);
	}

	public BlockPos home() {
		return home;
	}

	public void setHome(BlockPos home) {
		this.home = home == null ? null : home.immutable();
		if (home != null) {
			restrictTo(home, (int) LEASH);
		}
	}

	/** The specimen pods he releases mutants from (world positions, the pod's water cell). */
	public void setPods(List<BlockPos> pods) {
		this.pods.clear();
		for (BlockPos p : pods) {
			this.pods.add(p.immutable());
		}
	}

	public List<BlockPos> pods() {
		return pods;
	}

	public int minionsAlive() {
		if (!(level() instanceof ServerLevel server)) {
			return 0;
		}
		minions.removeIf(id -> !(server.getEntity(id) instanceof Mob m) || !m.isAlive());
		return minions.size();
	}

	public int hookedId() {
		return hookedId;
	}

	// ---------------------------------------------------------------- vanilla rules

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
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (move == MOVE_OVERPRESSURE && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		if (source.getEntity() != null && RigMobs.isRigMob(source.getEntity())) {
			return false;
		}
		float before = getHealth();
		boolean hit = super.hurt(source, amount);
		if (hit) {
			threat.record(source, Math.max(0f, before - getHealth()));
		}
		return hit;
	}

	// ---------------------------------------------------------------- tick

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		if (home == null) {
			setHome(blockPosition());
		}
		threat.tick();
		refreshViewers(server);
		bar.setProgress(getHealth() / getMaxHealth());
		tether(server);
		if (!overpressured && getHealth() <= getMaxHealth() * 0.5f && move == MOVE_NONE) {
			startOverpressure();
		}
		if (move != MOVE_NONE) {
			tickMove(server);
		} else {
			coolDown();
			LivingEntity target = getTarget();
			if (target != null && target.isAlive()) {
				chooseMove(server, target);
				if (move == MOVE_NONE) {
					approach(target);
				}
			}
		}
		syncMove();
	}

	private void coolDown() {
		harpoonCd--;
		sonarCd--;
		torpedoCd--;
		summonCd--;
		clawCd--;
	}

	private void approach(LivingEntity target) {
		double d = distanceTo(target);
		getLookControl().setLookAt(target, 30f, 30f);
		if (d > 7.0) {
			getNavigation().moveTo(target, 1.0);
		} else if (d < 3.0 && clawCd > 0) {
			getNavigation().stop();
		}
	}

	private void tether(ServerLevel level) {
		if (home == null) {
			return;
		}
		double d = Math.sqrt(distanceToSqr(Vec3.atBottomCenterOf(home)));
		if (d > TETHER) {
			teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
			getNavigation().stop();
		} else if (d > LEASH && move == MOVE_NONE) {
			getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.0);
		}
	}

	private float cdScale() {
		return phase() >= 2 ? 0.7f : 1.0f;
	}

	private int cd(int base) {
		return Math.round(base * cdScale());
	}

	private void chooseMove(ServerLevel level, LivingEntity target) {
		double d = distanceTo(target);
		boolean sight = hasLineOfSight(target);
		int players = Math.max(1, playersNear(level, 40).size());
		if (d < 4.0 && clawCd <= 0) {
			startClaw();
		} else if (summonCd <= 0 && minionsAlive() < Math.min(6, 4 + (players - 1))) {
			startSummon();
		} else if (sonarCd <= 0 && d < SONAR_RADIUS) {
			startSonar();
		} else if (harpoonCd <= 0 && sight && d >= 6 && d <= HARPOON_RANGE - 2) {
			startHarpoon(target);
		} else if (torpedoCd <= 0 && sight) {
			startTorpedo(target);
		}
	}

	private void begin(byte m) {
		move = m;
		moveTicks = 0;
		movesUsed++;
		getNavigation().stop();
		syncMove();
		if (m > 0 && m < CLIPS.length) {
			triggerAnim("action", CLIPS[m]);
		}
	}

	private void end() {
		move = MOVE_NONE;
		moveTicks = 0;
		syncMove();
	}

	private void syncMove() {
		if (entityData.get(DATA_MOVE) != move) {
			entityData.set(DATA_MOVE, move);
		}
	}

	public void startHarpoon(LivingEntity target) {
		begin(MOVE_HARPOON);
		setTarget(target);
		aimPoint = target.position().add(0, target.getBbHeight() * 0.55, 0);
		hookedId = -1;
		reelLeft = 0;
		playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 2.0f, 0.5f);
	}

	public void startSonar() {
		begin(MOVE_SONAR);
		sonarPrev = 0;
		sonarHit.clear();
		playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2.5f, 0.8f);
	}

	public void startTorpedo(LivingEntity target) {
		begin(MOVE_TORPEDO);
		torpedoTargetId = target.getId();
		playSound(SoundEvents.DISPENSER_LAUNCH, 2.0f, 0.5f);
	}

	public void startSummon() {
		begin(MOVE_SUMMON);
		if (level() instanceof ServerLevel server) {
			Component line = Component.translatable("projecthero.abyssal_rig.benthos.summon").withStyle(ChatFormatting.DARK_AQUA);
			for (ServerPlayer p : playersNear(server, 40)) {
				p.displayClientMessage(line, true);
			}
		}
		playSound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.6f, 0.7f);
	}

	public void startClaw() {
		begin(MOVE_CLAW);
		playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.0f, 0.5f);
	}

	public void startOverpressure() {
		overpressured = true;
		begin(MOVE_OVERPRESSURE);
		playSound(SoundEvents.FIRE_EXTINGUISH, 3.0f, 0.4f);
		if (level() instanceof ServerLevel server) {
			Component line = Component.translatable("projecthero.abyssal_rig.benthos.overpressure").withStyle(ChatFormatting.RED);
			for (ServerPlayer p : playersNear(server, 48)) {
				p.displayClientMessage(line, false);
			}
		}
	}

	private void tickMove(ServerLevel level) {
		moveTicks++;
		switch (move) {
			case MOVE_HARPOON -> tickHarpoon(level);
			case MOVE_SONAR -> tickSonar(level);
			case MOVE_TORPEDO -> tickTorpedo(level);
			case MOVE_SUMMON -> tickSummon(level);
			case MOVE_CLAW -> tickClaw(level);
			case MOVE_OVERPRESSURE -> tickOverpressure(level);
			default -> end();
		}
	}

	// ---- Harpoon Pull

	private Vec3 muzzle() {
		Vec3 look = Vec3.directionFromRotation(0, getYRot());
		Vec3 right = new Vec3(-look.z, 0, look.x);
		return position().add(0, 1.9, 0).add(right.scale(0.9)).add(look.scale(0.9));
	}

	private void tickHarpoon(ServerLevel level) {
		LivingEntity target = getTarget();
		if (moveTicks <= HARPOON_AIM - HARPOON_LOCK && target != null && target.isAlive()) {
			aimPoint = target.position().add(0, target.getBbHeight() * 0.55, 0);
		}
		if (aimPoint != null) {
			getLookControl().setLookAt(aimPoint.x, aimPoint.y, aimPoint.z, 40f, 40f);
		}
		if (moveTicks < HARPOON_AIM) {
			if (aimPoint != null && moveTicks % 2 == 0) {
				line(level, muzzle(), aimPoint, moveTicks > HARPOON_AIM - HARPOON_LOCK ? LOCK : CABLE, 0.8);
			}
			return;
		}
		if (moveTicks == HARPOON_AIM) {
			fireHarpoon(level);
			return;
		}
		Entity hooked = hookedId >= 0 ? level.getEntity(hookedId) : null;
		if (hooked instanceof LivingEntity victim && victim.isAlive() && reelLeft > 0) {
			reelLeft--;
			Vec3 to = position().add(0, 1.0, 0).subtract(victim.position());
			if (to.length() > 2.6) {
				Vec3 pull = to.normalize().scale(0.85);
				victim.setDeltaMovement(pull.x, Math.max(pull.y, 0.1), pull.z);
				victim.hurtMarked = true;
				victim.fallDistance = 0;
			} else {
				reelLeft = 0;
			}
			line(level, muzzle(), victim.position().add(0, victim.getBbHeight() * 0.5, 0), CABLE, 0.6);
			if (reelLeft % 4 == 0) {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_STEP, SoundSource.HOSTILE, 1.5f, 0.6f);
			}
			return;
		}
		harpoonCd = cd(110);
		end();
	}

	/** Fires along the locked line; returns who was hooked (null = a miss). Public for tests. */
	public LivingEntity fireHarpoon(ServerLevel level) {
		Vec3 from = muzzle();
		Vec3 dir = (aimPoint == null ? Vec3.directionFromRotation(getXRot(), getYRot()) : aimPoint.subtract(from)).normalize();
		Vec3 to = from.add(dir.scale(HARPOON_RANGE));
		BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.0),
				e -> e != this && e.isAlive() && !RigMobs.isRigMob(e) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			if (e.getBoundingBox().inflate(0.4).clip(from, end).isPresent()) {
				double d = e.distanceToSqr(from);
				if (d < bestD) {
					bestD = d;
					best = e;
				}
			}
		}
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 2.0f, 0.6f);
		line(level, from, best != null ? best.position().add(0, best.getBbHeight() * 0.5, 0) : end, CABLE, 0.5);
		if (best != null) {
			best.hurt(damageSources().mobAttack(this), HARPOON_DAMAGE);
			hookedId = best.getId();
			reelLeft = REEL_TICKS;
			level.playSound(null, best.getX(), best.getY(), best.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.HOSTILE, 1.8f, 0.7f);
			if (best instanceof ServerPlayer p) {
				p.displayClientMessage(Component.translatable("projecthero.abyssal_rig.benthos.hooked").withStyle(ChatFormatting.GRAY), true);
			}
		} else {
			level.sendParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 10, 0.2, 0.2, 0.2, 0.2);
			level.playSound(null, end.x, end.y, end.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.HOSTILE, 1.5f, 0.8f);
		}
		return best;
	}

	// ---- Sonar Pulse

	/** The sonar ring's radius {@code ticks} into the sweep. */
	public static double sonarRadius(int ticks) {
		return Mth.clamp(ticks, 0, SONAR_SWEEP) * SONAR_RADIUS / SONAR_SWEEP;
	}

	private void tickSonar(ServerLevel level) {
		int secondDelay = 8;
		int last = SONAR_CHARGE + SONAR_SWEEP + (phase() >= 2 ? secondDelay : 0);
		if (moveTicks < SONAR_CHARGE) {
			if (moveTicks % 4 == 0) {
				ring(level, 1.2 + moveTicks * 0.06, SONAR, getY() + 2.4);
			}
			return;
		}
		int t = moveTicks - SONAR_CHARGE;
		if (t == 0) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.5f, 1.2f);
		}
		sweep(level, t, sonarHit);
		if (phase() >= 2 && t >= secondDelay) {
			if (t == secondDelay) {
				sonarHit.clear();
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.5f, 1.5f);
			}
			sweep(level, t - secondDelay, sonarHit);
		}
		if (moveTicks >= last) {
			sonarCd = cd(170);
			end();
		}
	}

	private void sweep(ServerLevel level, int t, Set<UUID> hit) {
		if (t > SONAR_SWEEP) {
			return;
		}
		double r = sonarRadius(t);
		double r0 = sonarRadius(t - 1);
		ring(level, r, SONAR, getY() + 1.2);
		Vec3 eye = position().add(0, 2.4, 0);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r + 1, 4, r + 1),
				e -> e != this && e.isAlive() && !RigMobs.isRigMob(e) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			double d = Math.sqrt(e.distanceToSqr(getX(), e.getY(), getZ()));
			if (d > r + 0.6 || d < r0 - 0.6 || hit.contains(e.getUUID())) {
				continue;
			}
			hit.add(e.getUUID());
			if (shielded(level, eye, e)) {
				continue;
			}
			sonarStrike(e);
		}
	}

	/** Is something solid between his helmet and {@code e}'s eyes (the pillars are cover)? */
	public boolean shielded(Level level, Vec3 eye, LivingEntity e) {
		return level.clip(new ClipContext(eye, e.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
	}

	/** One sonar hit (public for tests). */
	public void sonarStrike(LivingEntity e) {
		if (e.hurt(damageSources().sonicBoom(this), SONAR_DAMAGE)) {
			e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0), this);
			e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0), this);
			Vec3 out = e.position().subtract(position()).multiply(1, 0, 1);
			out = out.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : out.normalize();
			e.setDeltaMovement(e.getDeltaMovement().add(out.x * 0.8, 0.35, out.z * 0.8));
			e.hurtMarked = true;
		}
	}

	// ---- Torpedo Volley

	private void tickTorpedo(ServerLevel level) {
		Entity target = torpedoTargetId >= 0 ? level.getEntity(torpedoTargetId) : null;
		if (target instanceof LivingEntity t) {
			getLookControl().setLookAt(t, 30f, 30f);
		}
		int count = phase() >= 2 ? 6 : 4;
		if (moveTicks < TORPEDO_LOCK) {
			if (target != null && moveTicks % 3 == 0) {
				ringAt(level, target.position(), 0.9, LOCK);
			}
			return;
		}
		int k = moveTicks - TORPEDO_LOCK;
		if (k % TORPEDO_GAP == 0 && k / TORPEDO_GAP < count) {
			fireTorpedo(level, target, k / TORPEDO_GAP);
		}
		if (k >= count * TORPEDO_GAP) {
			torpedoCd = cd(150);
			end();
		}
	}

	/** Launches one torpedo from a shoulder rack (public for tests). */
	public RigTorpedo fireTorpedo(ServerLevel level, Entity target, int index) {
		RigTorpedo t = RigEntityTypes.TORPEDO.create(level);
		if (t == null) {
			return null;
		}
		Vec3 look = Vec3.directionFromRotation(0, getYRot());
		Vec3 right = new Vec3(-look.z, 0, look.x);
		double side = index % 2 == 0 ? 1.0 : -1.0;
		Vec3 from = position().add(0, 2.9, 0).add(right.scale(side * 0.9)).add(look.scale(-0.2));
		t.setOwner(this);
		t.setTarget(target);
		t.moveTo(from.x, from.y, from.z, getYRot(), 0f);
		Vec3 v = look.scale(0.25).add(right.scale(side * 0.25)).add(0, 0.3, 0);
		t.setDeltaMovement(v);
		level.addFreshEntity(t);
		level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 1.5f, 0.6f);
		level.sendParticles(ParticleTypes.CLOUD, from.x, from.y, from.z, 4, 0.1, 0.1, 0.1, 0.02);
		return t;
	}

	// ---- Release the Specimens

	private void tickSummon(ServerLevel level) {
		if (moveTicks == 20) {
			summon(level);
		}
		if (moveTicks >= SUMMON_CAST) {
			summonCd = cd(500);
			end();
		}
	}

	/** Releases his specimens from the pods. Returns how many came out (public for tests). */
	public int summon(ServerLevel level) {
		int players = Math.max(1, playersNear(level, 40).size());
		int cap = Math.min(6, 4 + (players - 1));
		int want = Math.min(2 + (players - 1), cap - minionsAlive());
		int n = 0;
		List<BlockPos> spots = new ArrayList<>(pods);
		if (spots.isEmpty()) {
			spots.add(blockPosition().offset(3, 0, 0));
			spots.add(blockPosition().offset(-3, 0, 0));
		}
		int start = random.nextInt(spots.size());
		for (int i = 0; i < spots.size() && n < want; i++) {
			BlockPos pod = spots.get((start + i) % spots.size());
			shatterPod(level, pod);
			RigMutant m = RigMobs.mutant(level, pod.below(), getYRot() + 180f, random.nextBoolean(), false, 20);
			if (m != null) {
				m.addTag(RigMobs.TAG);
				LivingEntity target = getTarget();
				if (target != null) {
					m.setTarget(target);
				}
				minions.add(m.getUUID());
				n++;
			}
		}
		return n;
	}

	private static void shatterPod(ServerLevel level, BlockPos water) {
		for (BlockPos p : BlockPos.betweenClosed(water.offset(-1, -1, -1), water.offset(1, 1, 1))) {
			var s = level.getBlockState(p);
			if (s.is(Blocks.GLASS) || s.is(Blocks.LIGHT_BLUE_STAINED_GLASS) || s.is(Blocks.WATER)) {
				level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
			}
		}
		level.sendParticles(ParticleTypes.SPLASH, water.getX() + 0.5, water.getY() + 0.5, water.getZ() + 0.5, 40, 0.6, 0.8, 0.6, 0.2);
		level.playSound(null, water, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.6f, 0.7f);
	}

	// ---- Crusher Claw

	private void tickClaw(ServerLevel level) {
		LivingEntity target = getTarget();
		if (target != null) {
			getLookControl().setLookAt(target, 30f, 30f);
		}
		if (moveTicks == CLAW_WINDUP) {
			Vec3 look = Vec3.directionFromRotation(0, getYRot());
			Vec3 centre = position().add(look.scale(2.0));
			level.sendParticles(ParticleTypes.EXPLOSION, centre.x, centre.y + 0.5, centre.z, 1, 0, 0, 0, 0);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.6f, 0.5f);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(2.6, 2.0, 2.6),
					e -> e != this && e.isAlive() && !RigMobs.isRigMob(e) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
				if (e.hurt(damageSources().mobAttack(this), CLAW_DAMAGE)) {
					e.setDeltaMovement(look.x * 1.3, 0.55, look.z * 1.3);
					e.hurtMarked = true;
				}
			}
		}
		if (moveTicks >= CLAW_WINDUP + 8) {
			clawCd = cd(40);
			end();
		}
	}

	// ---- Overpressure

	private void tickOverpressure(ServerLevel level) {
		if (moveTicks % 3 == 0) {
			level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 2.6, getZ(), 8, 0.8, 0.6, 0.8, 0.08);
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 1.5, getZ(), 6, 0.6, 1.0, 0.6, 0.1);
		}
		if (moveTicks == 24) {
			entityData.set(DATA_PHASE, (byte) 2);
			bar.setColor(BossEvent.BossBarColor.RED);
			bar.setName(Component.translatable("projecthero.abyssal_rig.benthos.bar2").withStyle(ChatFormatting.RED));
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0f, 0.6f);
			var speed = getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed != null) {
				speed.setBaseValue(0.26);
			}
		}
		if (moveTicks >= OVERPRESSURE_TICKS) {
			sonarCd = Math.min(sonarCd, 20);
			end();
		}
	}

	// ---------------------------------------------------------------- particles

	private static void line(ServerLevel level, Vec3 a, Vec3 b, DustParticleOptions dust, double step) {
		Vec3 d = b.subtract(a);
		double len = d.length();
		if (len < 1.0e-3) {
			return;
		}
		Vec3 u = d.scale(1.0 / len);
		for (double s = 0; s <= len; s += step) {
			level.sendParticles(dust, a.x + u.x * s, a.y + u.y * s, a.z + u.z * s, 1, 0, 0, 0, 0);
		}
	}

	private void ring(ServerLevel level, double r, DustParticleOptions dust, double y) {
		int n = Math.max(12, (int) (r * 8));
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			level.sendParticles(dust, getX() + Math.cos(a) * r, y, getZ() + Math.sin(a) * r, 1, 0, 0.05, 0, 0);
		}
	}

	private static void ringAt(ServerLevel level, Vec3 at, double r, DustParticleOptions dust) {
		for (int i = 0; i < 14; i++) {
			double a = i * Math.PI * 2 / 14;
			level.sendParticles(dust, at.x + Math.cos(a) * r, at.y + 0.1, at.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
		}
	}

	private List<ServerPlayer> playersNear(ServerLevel level, double r) {
		return level.getPlayers(p -> !p.isSpectator() && p.distanceToSqr(this) <= r * r);
	}

	// ---------------------------------------------------------------- boss bar

	private void refreshViewers(ServerLevel level) {
		viewers.removeIf(p -> {
			boolean keep = p.isAlive() && !p.isRemoved() && p.level() == level && p.distanceToSqr(this) <= (BAR_RANGE + 8) * (BAR_RANGE + 8);
			if (!keep) {
				bar.removePlayer(p);
			}
			return !keep;
		});
		for (ServerPlayer p : level.players()) {
			if (!viewers.contains(p) && !p.isSpectator() && p.distanceToSqr(this) <= BAR_RANGE * BAR_RANGE) {
				viewers.add(p);
				bar.addPlayer(p);
			}
		}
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
		move = MOVE_NONE;
		syncMove();
		super.die(source);
		getNavigation().stop();
		triggerAnim("action", "death");
		bar.removeAllPlayers();
		viewers.clear();
		if (level() instanceof ServerLevel server) {
			for (UUID id : minions) {
				if (server.getEntity(id) instanceof Mob m && m.isAlive()) {
					server.sendParticles(ParticleTypes.BUBBLE_POP, m.getX(), m.getY() + 1, m.getZ(), 20, 0.3, 0.6, 0.3, 0.05);
					m.discard();
				}
			}
			minions.clear();
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_DEATH, SoundSource.HOSTILE, 2.0f, 0.6f);
			if (!reported) {
				reported = true;
				RigClearing.bossDefeated(server, home != null ? home : blockPosition());
			}
		}
	}

	@Override
	protected void tickDeath() {
		++deathTime;
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		if (deathTime % 4 == 0) {
			server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 2, getZ(), 12, 0.7, 1.0, 0.7, 0.2);
			server.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 1, getZ(), 8, 0.6, 1.0, 0.6, 0.1);
		}
		if (deathTime >= DEATH_TICKS && !isRemoved()) {
			server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.5, getZ(), 1, 0, 0, 0, 0);
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.5f, 0.7f);
			level().broadcastEntityEvent(this, (byte) 60);
			remove(Entity.RemovalReason.KILLED);
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		bar.removeAllPlayers();
		viewers.clear();
		super.remove(reason);
	}

	// ---------------------------------------------------------------- sounds

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.CONDUIT_AMBIENT_SHORT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.IRON_GOLEM_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
		playSound(SoundEvents.IRON_GOLEM_STEP, 1.0f, 0.6f);
	}

	@Override
	public float getVoicePitch() {
		return 0.6f;
	}

	@Override
	protected float getSoundVolume() {
		return 2.0f;
	}

	// ---------------------------------------------------------------- save

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (home != null) {
			tag.put("RigHome", NbtUtils.writeBlockPos(home));
		}
		tag.putByte("BenthosPhase", (byte) phase());
		tag.putBoolean("Overpressured", overpressured);
		long[] p = new long[pods.size()];
		for (int i = 0; i < p.length; i++) {
			p[i] = pods.get(i).asLong();
		}
		tag.putLongArray("Pods", p);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		NbtUtils.readBlockPos(tag, "RigHome").ifPresent(this::setHome);
		int phase = Math.max(1, Math.min(2, tag.getByte("BenthosPhase")));
		entityData.set(DATA_PHASE, (byte) phase);
		overpressured = tag.getBoolean("Overpressured") || phase == 2;
		if (phase == 2) {
			bar.setColor(BossEvent.BossBarColor.RED);
			bar.setName(Component.translatable("projecthero.abyssal_rig.benthos.bar2").withStyle(ChatFormatting.RED));
		}
		pods.clear();
		for (long l : tag.getLongArray("Pods")) {
			pods.add(BlockPos.of(l));
		}
	}

	// ---------------------------------------------------------------- GeckoLib

	public static final String[] ACTION_CLIPS = { "harpoon", "sonar", "torpedo", "summon", "claw", "overpressure", "death" };

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		AnimationController<DoctorBenthosBoss> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
		for (String name : ACTION_CLIPS) {
			action.triggerableAnim(name, RawAnimation.begin().thenPlay("animation.doctor_benthos." + name));
		}
		controllers.add(action);
		controllers.add(new AnimationController<>(this, "main", 5, this::mainPredicate));
	}

	private PlayState mainPredicate(AnimationState<DoctorBenthosBoss> state) {
		if (isDeadOrDying() || entityData.get(DATA_MOVE) != MOVE_NONE) {
			return PlayState.STOP;
		}
		if (state.getLimbSwingAmount() > 0.04f) {
			return state.setAndContinue(RawAnimation.begin().thenLoop("animation.doctor_benthos.walk"));
		}
		return state.setAndContinue(RawAnimation.begin().thenLoop("animation.doctor_benthos.idle"));
	}
}
