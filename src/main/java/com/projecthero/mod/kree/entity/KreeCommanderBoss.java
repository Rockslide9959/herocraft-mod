package com.projecthero.mod.kree.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.kree.KreeGuards;
import com.projecthero.mod.kree.KreeShip;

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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.18.7: <b>Commander Kal-Vorr</b> of the Kree Starforce -- the warship's boss, holding its bridge. An original Kree
 * warlord, 2.9 blocks tall in his own GeckoLib body: blue skin, a crested green-and-gold war helm with a glowing visor,
 * black-and-green plate with a gold Starforce sigil, a tattered command cape, and a great two-handed energy hammer whose
 * head burns green-gold. {@link #MAX_HEALTH} health (the Tier 4 boss caps: 14 armour, 8 toughness, no knockback).
 * <ul>
 * <li><b>Hammer Smash</b> (target within {@link #SMASH_REACH}): 0.7 s wind-up, {@link #SMASH_DAMAGE} and a throw to
 * everyone in front of him.</li>
 * <li><b>Nega-Beam</b>: 1 s charge, then a green-gold beam from the hammer head for 2 s, turning after its target at
 * {@link #BEAM_TURN_DEG} a tick; {@link #BEAM_DAMAGE} every {@link #BEAM_HURT_EVERY} ticks to the first creature on it. It
 * reports to {@link BeamClash} every live tick, so a hero's beam can clash with it.</li>
 * <li><b>Orbital Strike</b>: the hammer raised to the sky (1.5 s); {@link #STRIKES} (phase 2: {@link #STRIKES_P2}) target
 * rings mark the deck under the players, and {@link #STRIKE_DELAY} ticks later the fleet's guns hit each for
 * {@link #STRIKE_DAMAGE}. Get out of the rings.</li>
 * <li><b>Call the Guard</b>: two Kree soldiers (three in phase 2) teleport in, at most {@link #MAX_MINIONS} alive.</li>
 * </ul>
 * <b>Phase 2, Starforce Surge</b> (half health): 2 s, immune, a shockwave; faster, cooldowns x0.7, the bar turns red.
 *
 * <p>Shared {@link BossThreat} table (switches to whoever hurts him most), boss bar within {@link #BAR_RANGE}; never more
 * than {@link #REACH} from his bridge. His death (a 3 s collapse) clears the ship ({@link KreeShip#commanderDefeated}). No
 * static state.
 */
public class KreeCommanderBoss extends Monster implements GeoEntity {
	public static final double MAX_HEALTH = 1100.0;
	public static final double REACH = 20.0;
	public static final double BAR_RANGE = 48.0;
	public static final double SMASH_REACH = 4.2;
	public static final float SMASH_DAMAGE = 14.0f;
	public static final double BEAM_RANGE = 26.0;
	public static final float BEAM_DAMAGE = 3.0f;
	public static final int BEAM_HURT_EVERY = 4;
	public static final float BEAM_TURN_DEG = 3.5f;
	public static final int BEAM_RGB = 0x9CFF4A;
	public static final int STRIKES = 3;
	public static final int STRIKES_P2 = 5;
	public static final double STRIKE_RADIUS = 2.5;
	public static final float STRIKE_DAMAGE = 12.0f;
	public static final int MAX_MINIONS = 4;
	public static final int DEATH_TICKS = 60;

	public static final byte MOVE_NONE = 0;
	public static final byte MOVE_SMASH = 1;
	public static final byte MOVE_BEAM = 2;
	public static final byte MOVE_ORBITAL = 3;
	public static final byte MOVE_SUMMON = 4;
	public static final byte MOVE_SURGE = 5;

	public static final int SMASH_WINDUP = 14;
	public static final int SMASH_TICKS = 26;
	public static final int BEAM_CHARGE = 20;
	public static final int BEAM_END = 60;
	public static final int BEAM_TICKS = 70;
	public static final int ORBITAL_CAST = 30;
	public static final int STRIKE_DELAY = 40;
	public static final int ORBITAL_TICKS = 40;
	public static final int SUMMON_CAST = 24;
	public static final int SUMMON_TICKS = 36;
	public static final int SURGE_BLAST = 26;
	public static final int SURGE_TICKS = 40;

	private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(KreeCommanderBoss.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> DATA_BUSY = SynchedEntityData.defineId(KreeCommanderBoss.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_BEAM = SynchedEntityData.defineId(KreeCommanderBoss.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Vector3f> DATA_BEAM_END = SynchedEntityData.defineId(KreeCommanderBoss.class, EntityDataSerializers.VECTOR3);
	private static final DustParticleOptions GLOW = new DustParticleOptions(new Vector3f(0.6f, 1.0f, 0.3f), 1.4f);
	private static final DustParticleOptions MARK = new DustParticleOptions(new Vector3f(1.0f, 0.35f, 0.15f), 1.6f);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final BossThreat threat = new BossThreat(this).range(48).holdWhile(() -> this.move != MOVE_NONE);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.kree_commander").withStyle(ChatFormatting.GREEN),
			BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Set<ServerPlayer> viewers = new HashSet<>();
	private final List<UUID> minions = new ArrayList<>();
	private final List<Vec3> strikes = new ArrayList<>();
	private int strikeTimer = -1;
	private BlockPos home;
	private boolean awake;
	private boolean reported;

	byte move;
	int moveTicks;
	int smashCd = 20;
	int beamCd = 60;
	int orbitalCd = 120;
	int summonCd = 160;
	private Vec3 beamDir = new Vec3(0, 0, 1);
	public int movesUsed;
	public int beamHits;

	public KreeCommanderBoss(EntityType<? extends KreeCommanderBoss> type, Level level) {
		super(type, level);
		this.xpReward = 500;
		setPersistenceRequired();
		addTag(KreeShip.CREW_TAG);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.ATTACK_DAMAGE, 12.0)
				.add(Attributes.ARMOR, 14.0)
				.add(Attributes.ARMOR_TOUGHNESS, 8.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_PHASE, (byte) 1);
		builder.define(DATA_BUSY, false);
		builder.define(DATA_BEAM, false);
		builder.define(DATA_BEAM_END, new Vector3f());
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 24f));
		// no HurtByTargetGoal: the shared threat table decides who he fights
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	// ---------------------------------------------------------------- state

	public int phase() {
		return entityData.get(DATA_PHASE);
	}

	public boolean isBusy() {
		return entityData.get(DATA_BUSY);
	}

	/** Client + server: the Nega-Beam is live. */
	public boolean beamLive() {
		return entityData.get(DATA_BEAM);
	}

	/** Client + server: where the live beam ends. */
	public Vec3 beamEnd() {
		Vector3f v = entityData.get(DATA_BEAM_END);
		return new Vec3(v.x, v.y, v.z);
	}

	/** Where the beam leaves the hammer head: chest height, out in front. */
	public Vec3 beamOrigin(float partialTick) {
		Vec3 pos = getPosition(partialTick);
		float yaw = Mth.lerp(partialTick, yBodyRotO, yBodyRot) * Mth.DEG_TO_RAD;
		return pos.add(-Math.sin(yaw) * 1.1, 1.85, Math.cos(yaw) * 1.1);
	}

	public BlockPos home() {
		return home;
	}

	public void setHome(BlockPos home) {
		this.home = home == null ? null : home.immutable();
	}

	public BossThreat threat() {
		return threat;
	}

	public byte move() {
		return move;
	}

	public List<Vec3> strikeMarks() {
		return List.copyOf(strikes);
	}

	public int liveMinions() {
		return minions.size();
	}

	// ---------------------------------------------------------------- damage

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (move == MOVE_SURGE && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		if (source.getEntity() != null && KreeShip.isCrew(source.getEntity())) {
			return false;
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt && level() instanceof ServerLevel server) {
			threat.record(source, amount);
			if (!awake) {
				awaken(server);
			}
			if (phase() == 1 && isAlive() && getHealth() <= getMaxHealth() * 0.5f && move != MOVE_SURGE) {
				startMove(MOVE_SURGE);
			}
		}
		return hurt;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return !effect.is(MobEffects.LEVITATION) && super.canBeAffected(effect);
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	// ---------------------------------------------------------------- tick

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		if (home == null) {
			home = blockPosition();
		}
		threat.tick();
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f));
		if (tickCount % 10 == 0) {
			refreshViewers(server);
			minions.removeIf(id -> !(server.getEntity(id) instanceof LivingEntity l) || !l.isAlive());
		}
		tickStrikes(server);
		LivingEntity target = getTarget();
		if (!awake && target != null && target.isAlive() && distanceToSqr(target) < 22 * 22 && hasLineOfSight(target)) {
			awaken(server);
		}
		smashCd = Math.max(0, smashCd - 1);
		beamCd = Math.max(0, beamCd - 1);
		orbitalCd = Math.max(0, orbitalCd - 1);
		summonCd = Math.max(0, summonCd - 1);
		if (move != MOVE_NONE) {
			tickMove(server);
			syncBusy();
			return;
		}
		syncBusy();
		tickMovement(target);
		if (!awake || target == null || !target.isAlive()) {
			return;
		}
		double d = distanceTo(target);
		if (smashCd == 0 && d < SMASH_REACH) {
			startMove(MOVE_SMASH);
		} else if (summonCd == 0 && minions.size() < MAX_MINIONS) {
			startMove(MOVE_SUMMON);
		} else if (orbitalCd == 0 && strikeTimer < 0) {
			startMove(MOVE_ORBITAL);
		} else if (beamCd == 0 && d < BEAM_RANGE - 2 && d > 3 && hasLineOfSight(target)) {
			startMove(MOVE_BEAM);
		}
	}

	/** Test seam: server AI steps now (tickCount advances too, as in a real tick). */
	public void stepForTest(int ticks) {
		for (int i = 0; i < ticks; i++) {
			tickCount++;
			customServerAiStep();
		}
	}

	private void tickMovement(LivingEntity target) {
		if (tickCount % 8 != 0) {
			return;
		}
		Vec3 h = Vec3.atBottomCenterOf(home);
		double fromHome = Math.sqrt(distanceToSqr(h));
		if (target == null || !target.isAlive()) {
			if (fromHome > 1.5) {
				getNavigation().moveTo(h.x, h.y, h.z, 0.9);
			}
			return;
		}
		Vec3 want = target.position();
		Vec3 off = want.subtract(h).multiply(1, 0, 1);
		if (off.length() > REACH - 0.5) {
			want = h.add(off.normalize().scale(REACH - 0.5));
		}
		if (want.distanceToSqr(position()) > 2.8 * 2.8) {
			getNavigation().moveTo(want.x, h.y, want.z, phase() == 1 ? 1.0 : 1.2);
		} else {
			getNavigation().stop();
		}
		if (fromHome > REACH + 12) {
			moveTo(h.x, h.y, h.z, getYRot(), 0f); // dragged far away: back to the bridge
		}
	}

	public void awaken(ServerLevel level) {
		if (awake) {
			return;
		}
		awake = true;
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2.0f, 0.8f);
		for (ServerPlayer p : KreeShip.playersNear(level, blockPosition(), 48)) {
			p.displayClientMessage(Component.translatable("projecthero.kree.commander.awake").withStyle(ChatFormatting.GREEN), false);
		}
	}

	// ---------------------------------------------------------------- moves

	/** Starts a move (test seam too). */
	public void startMove(byte which) {
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		move = which;
		moveTicks = 0;
		movesUsed++;
		getNavigation().stop();
		String clip = switch (which) {
			case MOVE_SMASH -> "smash";
			case MOVE_BEAM -> "beam";
			case MOVE_ORBITAL -> "orbital";
			case MOVE_SUMMON -> "summon";
			case MOVE_SURGE -> "surge";
			default -> null;
		};
		if (clip != null) {
			triggerAnim("action", clip);
		}
		switch (which) {
			case MOVE_SMASH -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 1.5f, 0.6f);
			case MOVE_BEAM -> {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2.0f, 0.7f);
				LivingEntity t = getTarget();
				Vec3 from = beamOrigin(1f);
				Vec3 aim = t != null ? t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(from) : Vec3.directionFromRotation(0, yBodyRot);
				beamDir = aim.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : aim.normalize();
			}
			case MOVE_ORBITAL -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 1.8f, 0.5f);
			case MOVE_SUMMON -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.6f, 0.8f);
			case MOVE_SURGE -> {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.0f, 1.2f);
				for (ServerPlayer p : KreeShip.playersNear(level, blockPosition(), 48)) {
					p.displayClientMessage(Component.translatable("projecthero.kree.commander.surge").withStyle(ChatFormatting.RED), false);
				}
			}
			default -> {
			}
		}
	}

	private void tickMove(ServerLevel level) {
		moveTicks++;
		LivingEntity t = getTarget();
		if (t != null && move != MOVE_BEAM) {
			getLookControl().setLookAt(t, 30f, 30f);
			faceTarget(t, 20f);
		}
		float cdScale = phase() >= 2 ? 0.7f : 1.0f;
		switch (move) {
			case MOVE_SMASH -> {
				if (moveTicks == SMASH_WINDUP) {
					smashImpact(level);
				}
				if (moveTicks >= SMASH_TICKS) {
					endMove((int) (40 * cdScale), MOVE_SMASH);
				}
			}
			case MOVE_BEAM -> {
				tickBeam(level, t);
				if (moveTicks >= BEAM_TICKS) {
					endMove((int) (160 * cdScale), MOVE_BEAM);
				}
			}
			case MOVE_ORBITAL -> {
				if (moveTicks % 3 == 0) {
					level.sendParticles(GLOW, getX(), getY() + 3.6, getZ(), 4, 0.2, 0.4, 0.2, 0.02);
				}
				if (moveTicks == ORBITAL_CAST) {
					markStrikes(level);
				}
				if (moveTicks >= ORBITAL_TICKS) {
					endMove((int) (220 * cdScale), MOVE_ORBITAL);
				}
			}
			case MOVE_SUMMON -> {
				if (moveTicks == SUMMON_CAST) {
					summon(level);
				}
				if (moveTicks >= SUMMON_TICKS) {
					endMove((int) (320 * cdScale), MOVE_SUMMON);
				}
			}
			case MOVE_SURGE -> {
				if (moveTicks == SURGE_BLAST) {
					surge(level);
				}
				if (moveTicks >= SURGE_TICKS) {
					endMove(0, MOVE_SURGE);
				}
			}
			default -> move = MOVE_NONE;
		}
	}

	private void endMove(int cooldown, byte which) {
		switch (which) {
			case MOVE_SMASH -> smashCd = cooldown;
			case MOVE_BEAM -> beamCd = cooldown;
			case MOVE_ORBITAL -> orbitalCd = cooldown;
			case MOVE_SUMMON -> summonCd = cooldown;
			default -> {
			}
		}
		move = MOVE_NONE;
		moveTicks = 0;
		setBeam(false, Vec3.ZERO);
	}

	private void faceTarget(LivingEntity t, float maxTurn) {
		double dx = t.getX() - getX();
		double dz = t.getZ() - getZ();
		float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
		float yaw = Mth.approachDegrees(getYRot(), want, maxTurn);
		setYRot(yaw);
		yBodyRot = yaw;
		yHeadRot = yaw;
	}

	/** The smash lands: everyone in front within reach. Returns how many were hit. */
	public int smashImpact(ServerLevel level) {
		Vec3 facing = Vec3.directionFromRotation(0, yBodyRot);
		Vec3 c = position().add(facing.scale(1.6));
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.2, c.z, 2, 0.5, 0.1, 0.5, 0.0);
		level.sendParticles(GLOW, c.x, c.y + 0.2, c.z, 30, 1.4, 0.1, 1.4, 0.0);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.HOSTILE, 1.8f, 0.7f);
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SMASH_REACH, 2, SMASH_REACH), this::enemy)) {
			Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
			if (to.length() > SMASH_REACH + 0.6 || (to.lengthSqr() > 0.5 && to.normalize().dot(facing) < -0.2)) {
				continue;
			}
			if (e.hurt(damageSources().mobAttack(this), SMASH_DAMAGE)) {
				n++;
			}
			Vec3 push = to.lengthSqr() < 1.0e-4 ? facing : to.normalize();
			e.push(push.x * 1.3, 0.55, push.z * 1.3);
			e.hurtMarked = true;
		}
		return n;
	}

	private void tickBeam(ServerLevel level, LivingEntity t) {
		if (moveTicks < BEAM_CHARGE) {
			Vec3 o = beamOrigin(1f);
			level.sendParticles(GLOW, o.x, o.y, o.z, 3, 0.2, 0.2, 0.2, 0.02);
			faceDir(beamDir);
			return;
		}
		if (moveTicks > BEAM_END) {
			setBeam(false, Vec3.ZERO);
			return;
		}
		Vec3 from = beamOrigin(1f);
		if (t != null && t.isAlive()) {
			Vec3 want = t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(from);
			if (want.lengthSqr() > 1.0e-4) {
				beamDir = turnToward(beamDir, want.normalize(), BEAM_TURN_DEG);
			}
		}
		faceDir(beamDir);
		from = beamOrigin(1f);
		BeamClash.report(this, from, beamDir, BEAM_RANGE, 1.4f, BEAM_RGB);
		Vec3 end = from.add(beamDir.scale(BEAM_RANGE));
		HitResult block = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (block.getType() != HitResult.Type.MISS) {
			end = block.getLocation();
		}
		LivingEntity hit = firstOnRay(level, from, end);
		if (hit != null) {
			end = hit.position().add(0, hit.getBbHeight() * 0.5, 0);
			if (moveTicks % BEAM_HURT_EVERY == 0 && !BeamClash.inClash(this)) {
				if (hit.hurt(damageSources().indirectMagic(this, this), BEAM_DAMAGE)) {
					beamHits++;
				}
			}
		}
		setBeam(true, end);
		if (moveTicks % 2 == 0) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 4, 0.15, 0.15, 0.15, 0.1);
		}
		if (moveTicks % 10 == 0) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 1.5f, 1.8f);
		}
	}

	private LivingEntity firstOnRay(ServerLevel level, Vec3 from, Vec3 to) {
		AABB box = new AABB(from, to).inflate(1.0);
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, this::enemy)) {
			var clip = e.getBoundingBox().inflate(0.3).clip(from, to);
			if (clip.isPresent()) {
				double d = clip.get().distanceToSqr(from);
				if (d < bestD) {
					bestD = d;
					best = e;
				}
			}
		}
		return best;
	}

	private void faceDir(Vec3 dir) {
		float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90f;
		setYRot(yaw);
		yBodyRot = yaw;
		yHeadRot = yaw;
	}

	static Vec3 turnToward(Vec3 from, Vec3 to, float maxDeg) {
		double dot = Mth.clamp(from.dot(to), -1.0, 1.0);
		double angle = Math.acos(dot);
		double max = Math.toRadians(maxDeg);
		if (angle <= max || angle < 1.0e-5) {
			return to;
		}
		double t = max / angle;
		return from.scale(1 - t).add(to.scale(t)).normalize();
	}

	private void setBeam(boolean live, Vec3 end) {
		if (entityData.get(DATA_BEAM) != live) {
			entityData.set(DATA_BEAM, live);
		}
		if (live) {
			entityData.set(DATA_BEAM_END, new Vector3f((float) end.x, (float) end.y, (float) end.z));
		}
	}

	/** Picks the strike points: under each player in reach, then a few round the target. Returns how many. */
	public int markStrikes(ServerLevel level) {
		strikes.clear();
		int want = phase() >= 2 ? STRIKES_P2 : STRIKES;
		for (ServerPlayer p : KreeShip.playersNear(level, blockPosition(), 32)) {
			if (strikes.size() < want && enemy(p)) {
				strikes.add(p.position());
			}
		}
		LivingEntity t = getTarget();
		Vec3 around = t != null ? t.position() : position();
		for (int i = 0; strikes.size() < want && i < 20; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 2.5 + random.nextDouble() * 4;
			strikes.add(around.add(Math.cos(a) * r, 0, Math.sin(a) * r));
		}
		strikeTimer = STRIKE_DELAY;
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.0f, 0.5f);
		return strikes.size();
	}

	private void tickStrikes(ServerLevel level) {
		if (strikeTimer < 0) {
			return;
		}
		if (strikeTimer > 0) {
			strikeTimer--;
			if (strikeTimer % 2 == 0) {
				for (Vec3 s : strikes) {
					for (int i = 0; i < 10; i++) {
						double a = (i / 10.0 + tickCount * 0.02) * Math.PI * 2;
						level.sendParticles(MARK, s.x + Math.cos(a) * STRIKE_RADIUS, s.y + 0.15, s.z + Math.sin(a) * STRIKE_RADIUS, 1, 0, 0, 0, 0);
					}
					level.sendParticles(ParticleTypes.END_ROD, s.x, s.y + 6 + random.nextDouble() * 8, s.z, 1, 0.05, 0.6, 0.05, 0.0);
				}
			}
			return;
		}
		strikeTimer = -1;
		detonateStrikes(level);
	}

	/** The fleet's guns hit every mark (test seam). Returns how many enemies were hit. */
	public int detonateStrikes(ServerLevel level) {
		int n = 0;
		for (Vec3 s : strikes) {
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, s.x, s.y + 0.5, s.z, 1, 0, 0, 0, 0);
			for (int y = 0; y < 14; y++) {
				level.sendParticles(GLOW, s.x, s.y + y, s.z, 3, 0.25, 0.3, 0.25, 0.0);
			}
			level.playSound(null, s.x, s.y, s.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6f, 1.2f);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(s, s).inflate(STRIKE_RADIUS, 3, STRIKE_RADIUS), this::enemy)) {
				if (e.position().multiply(1, 0, 1).distanceTo(s.multiply(1, 0, 1)) > STRIKE_RADIUS + 0.3) {
					continue;
				}
				if (e.hurt(damageSources().explosion(this, this), STRIKE_DAMAGE)) {
					n++;
				}
				e.igniteForSeconds(2);
			}
		}
		strikes.clear();
		return n;
	}

	/** Calls soldiers in beside him. Returns how many came. */
	public int summon(ServerLevel level) {
		int want = Math.min(phase() >= 2 ? 3 : 2, MAX_MINIONS - minions.size());
		int n = 0;
		for (int i = 0; i < want; i++) {
			BlockPos spot = KreeGuards.findSpot(level, blockPosition(), 3, 7, random);
			if (spot == null) {
				continue;
			}
			Mob m = KreeGuards.spawn(level, i % 2 == 0 ? KreeSoldier.Role.RIFLE : KreeSoldier.Role.SHIELD, spot, random.nextFloat() * 360f, 20);
			if (m != null) {
				KreeGuards.beamIn(level, spot);
				minions.add(m.getUUID());
				if (getTarget() != null) {
					m.setTarget(getTarget());
				}
				n++;
			}
		}
		return n;
	}

	private void surge(ServerLevel level) {
		entityData.set(DATA_PHASE, (byte) 2);
		var speed = getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.setBaseValue(0.32);
		}
		bar.setColor(BossEvent.BossBarColor.RED);
		bar.setName(Component.translatable("projecthero.kree.commander.surge_bar").withStyle(ChatFormatting.RED));
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
		level.sendParticles(GLOW, getX(), getY() + 1.2, getZ(), 80, 3, 1, 3, 0.05);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(8), this::enemy)) {
			e.hurt(damageSources().mobAttack(this), 6f);
			Vec3 push = e.position().subtract(position()).multiply(1, 0, 1);
			push = push.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : push.normalize();
			e.push(push.x * 1.6, 0.6, push.z * 1.6);
			e.hurtMarked = true;
		}
	}

	boolean enemy(LivingEntity e) {
		if (e == this || !e.isAlive() || KreeShip.isCrew(e)) {
			return false;
		}
		if (e instanceof Player p) {
			return !p.isCreative() && !p.isSpectator();
		}
		return true;
	}

	private void syncBusy() {
		boolean busy = move != MOVE_NONE || isDeadOrDying();
		if (entityData.get(DATA_BUSY) != busy) {
			entityData.set(DATA_BUSY, busy);
		}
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
		setBeam(false, Vec3.ZERO);
		strikes.clear();
		strikeTimer = -1;
		super.die(source);
		getNavigation().stop();
		triggerAnim("action", "death");
		syncBusy();
		bar.removeAllPlayers();
		viewers.clear();
		if (level() instanceof ServerLevel server) {
			for (UUID id : minions) {
				if (server.getEntity(id) instanceof Mob m && m.isAlive()) {
					KreeGuards.beamIn(server, m.blockPosition());
					m.discard();
				}
			}
			minions.clear();
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 1.6f, 1.1f);
			if (!reported) {
				reported = true;
				KreeShip.commanderDefeated(server, home != null ? home : blockPosition());
			}
		}
	}

	@Override
	protected void tickDeath() {
		++deathTime;
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		if (deathTime % 3 == 0) {
			server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.4, getZ(), 6, 0.5, 0.8, 0.5, 0.1);
		}
		if (deathTime >= DEATH_TICKS && !isRemoved()) {
			server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1.2, getZ(), 4, 0.6, 0.8, 0.6, 0.0);
			server.sendParticles(GLOW, getX(), getY() + 1.2, getZ(), 60, 0.8, 1.2, 0.8, 0.05);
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
		return SoundEvents.VINDICATOR_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.VINDICATOR_DEATH;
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
			tag.put("KreeHome", NbtUtils.writeBlockPos(home));
		}
		tag.putByte("KreePhase", (byte) phase());
		tag.putBoolean("Awake", awake);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		NbtUtils.readBlockPos(tag, "KreeHome").ifPresent(this::setHome);
		int phase = Math.max(1, Math.min(2, tag.getByte("KreePhase")));
		entityData.set(DATA_PHASE, (byte) phase);
		if (phase == 2) {
			var speed = getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed != null) {
				speed.setBaseValue(0.32);
			}
			bar.setColor(BossEvent.BossBarColor.RED);
			bar.setName(Component.translatable("projecthero.kree.commander.surge_bar").withStyle(ChatFormatting.RED));
		}
		awake = tag.getBoolean("Awake");
	}

	// ---------------------------------------------------------------- GeckoLib

	public static final String[] ACTION_CLIPS = { "smash", "beam", "orbital", "summon", "surge", "death" };

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		AnimationController<KreeCommanderBoss> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
		for (String name : ACTION_CLIPS) {
			action.triggerableAnim(name, RawAnimation.begin().thenPlay("animation.kree_commander." + name));
		}
		controllers.add(action);
		controllers.add(new AnimationController<>(this, "main", 5, this::mainPredicate));
	}

	private PlayState mainPredicate(AnimationState<KreeCommanderBoss> state) {
		if (isDeadOrDying() || entityData.get(DATA_BUSY)) {
			return PlayState.STOP;
		}
		if (state.getLimbSwingAmount() > 0.04f) {
			return state.setAndContinue(RawAnimation.begin().thenLoop("animation.kree_commander.walk"));
		}
		return state.setAndContinue(RawAnimation.begin().thenLoop("animation.kree_commander.idle"));
	}
}
