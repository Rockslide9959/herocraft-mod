package com.projecthero.mod.viltrumite;

import java.util.List;
import java.util.UUID;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.squad.SquadKnockdown;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: a <b>Viltrumite</b> ({@code projecthero:viltrumite}), the soldier of the invasion and the base of every named one. A regular
 * mob, so a player model (wide for men, slim for women) in the PlanetMinecraft uniform with one of sixteen painted faces
 * ({@link #variant}, saved; 0..7 men, 8..15 women). About Kryptonian level: a powerless player in netherite can only run.
 *
 * <p>It flies (no pathfinder: it steers itself, hovers when close, dashes when far), opens on the <b>strongest-powered</b> player in range
 * ({@link #powerScore}) and then follows the shared threat table ({@link #threat}: whoever hurts it most clearly takes it), and fights with a four-hit punch combo, a grab and throw, a dive slam, and a sonic clap. Out of combat it
 * regenerates fast; it never flees, it fights to the end. It cruises a little slow, ramps into a faster chase (with a
 * speed trail) when its target is far or pulling away, and has three telegraphed dashes ({@link #pickDash}). Knocked-down players and players in a
 * cutscene are never targets. The named ones ({@link ViltrumiteBossEntity}) add their own moves through {@link #pickMove}.
 */
public class ViltrumiteEntity extends Monster {
	/** Poses (client {@code ViltrumiteModel}). */
	public static final int POSE_HOVER = 0, POSE_FLY = 1, POSE_PUNCH_R = 2, POSE_PUNCH_L = 3, POSE_GRAB = 4, POSE_THROW = 5, POSE_DIVE = 6,
			POSE_CLAP_WIND = 7, POSE_CLAP = 8, POSE_SLAM = 9, POSE_CROSSED = 10, POSE_RISE = 11, POSE_DASH_WIND = 12;
	public static final int VARIANTS = 16;
	/** Scoreboard tag on every Viltrumite the invasion made (cleared with it). */
	public static final String TAG = "projecthero_viltrum";

	private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(ViltrumiteEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(ViltrumiteEntity.class, EntityDataSerializers.INT);

	protected enum Act {
		NONE, COMBO, GRAB, DIVE_RISE, DIVE, CLAP_WIND, CLAP, SLAM_REST, SPECIAL, DASH_WIND, DASH_STRIKE, FLYBY, FLYBY_TURN, SIDESTEP
	}

	protected Act act = Act.NONE;
	protected int actT;
	protected int comboHits = 4;
	protected LivingEntity grabbed;
	private LivingEntity thrown;
	private int thrownT;
	protected int comboCd, grabCd, diveCd, clapCd;
	/** v0.18.7 flight: the dash cooldowns, the chase ramp (0 cruise .. 1 full chase) and the gap it saw last tick. */
	protected int dashStrikeCd = 40, flybyCd = 80, sidestepCd;
	private float chaseRamp;
	private double lastGap = -1;
	/** The dash in flight: which one the wind-up leads to, its locked direction, whether the flyby hit landed. */
	private Act dashNext = Act.DASH_STRIKE;
	private Vec3 dashDir = Vec3.ZERO;
	private boolean dashHit;
	private int retargetT;
	/**
	 * v0.18.7: every Viltrumite (soldier, scout, named ones) runs the shared threat table: damage dealt to it is threat, the
	 * strongest-powered player within 48 gets a standing floor ({@link #powerThreat}) so it still opens on them, and it switches to
	 * whoever passes the current target by 20%. The move in flight (grab, throw, combo, dive) finishes first, at most 5 s.
	 */
	protected final BossThreat threat = new BossThreat(this).range(64).filter(ViltrumiteEntity::validTarget).holdWhile(() -> act != Act.NONE);
	private int lastHurtTick = -1000;
	/** Where it patrols when it has no one to fight (its outpost's core), and how far. */
	protected BlockPos home;
	protected int patrolRadius = 24;
	protected UUID outpost;
	private Vec3 wander;

	public ViltrumiteEntity(EntityType<? extends ViltrumiteEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		xpReward = 40;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return attributes(ViltrumKind.REGULAR);
	}

	public static AttributeSupplier.Builder attributes(ViltrumKind k) {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, k.health).add(Attributes.ARMOR, k.armour)
				.add(Attributes.ARMOR_TOUGHNESS, k.toughness).add(Attributes.ATTACK_DAMAGE, k.punch).add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FLYING_SPEED, k.speed).add(Attributes.FOLLOW_RANGE, 64.0).add(Attributes.KNOCKBACK_RESISTANCE, k.boss() ? 1.0 : 0.8)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	public ViltrumKind kind() {
		return ViltrumKind.REGULAR;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(VARIANT, 0);
		builder.define(POSE, POSE_HOVER);
	}

	public int variant() {
		return Mth.clamp(entityData.get(VARIANT), 0, VARIANTS - 1);
	}

	public void setVariant(int v) {
		entityData.set(VARIANT, Mth.clamp(v, 0, VARIANTS - 1));
	}

	/** Women (variants 8..15, and the named women) use the slim model. */
	public boolean slim() {
		return kind() == ViltrumKind.REGULAR ? variant() >= 8 : kind().slim;
	}

	public int pose() {
		return entityData.get(POSE);
	}

	public void setPoseId(int p) {
		if (entityData.get(POSE) != p) {
			entityData.set(POSE, p);
		}
	}

	public void setHome(BlockPos home, int radius, UUID outpost) {
		this.home = home;
		this.patrolRadius = radius;
		this.outpost = outpost;
	}

	public UUID outpost() {
		return outpost;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		setVariant(random.nextInt(VARIANTS));
		return super.finalizeSpawn(level, difficulty, reason, data);
	}

	// ---------------------------------------------------------------- flight

	@Override
	public void travel(Vec3 input) {
		if (isControlledByLocalInstance()) {
			move(MoverType.SELF, getDeltaMovement());
			setDeltaMovement(getDeltaMovement().scale(0.9));
		}
		calculateEntityAnimation(false);
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) {
	}

	@Override
	public boolean onClimbable() {
		return false;
	}

	/** Steers toward {@code to} at {@code speed} blocks a tick, easing in. */
	protected void steer(Vec3 to, double speed, double ease) {
		Vec3 d = to.subtract(position());
		double len = d.length();
		Vec3 want = len < 0.05 ? Vec3.ZERO : d.scale(Math.min(speed, len * 0.5) / len);
		setDeltaMovement(getDeltaMovement().lerp(want, ease));
	}

	protected void face(Vec3 at) {
		double dx = at.x - getX(), dz = at.z - getZ(), dy = at.y - getEyeY();
		if (dx * dx + dz * dz < 1.0e-4) {
			return;
		}
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
		setXRot((float) Mth.clamp(-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))), -60, 60));
	}

	protected double speed() {
		return getAttributeValue(Attributes.FLYING_SPEED);
	}

	/** Cruising / closing-in speed: 70% of the kind's speed (regular 0.385 b/t = 7.7 b/s, Thula 0.504, Kregg 0.35). */
	public static final double CRUISE = 0.7;
	/** Full chase speed: 130% of the kind's speed (regular 0.715 b/t = 14.3 b/s: beats normal creative-style flight, ~10.9 b/s). */
	public static final double CHASE = 1.3;
	/** Dash Strike / Flyby burst speed, blocks a tick. */
	public static final double DASH_SPEED = 2.0;
	/** The dash wind-up (the tell): ticks between the flash and the burst. */
	public static final int DASH_WIND_TICKS = 8;
	public static final int DASH_STRIKE_CD = 90, FLYBY_CD = 160, SIDESTEP_CD = 60;

	public double cruiseSpeed() {
		return speed() * CRUISE;
	}

	public double chaseSpeed() {
		return speed() * CHASE;
	}

	/** The speed it is flying at towards its target right now: cruise, ramping up to chase. */
	public double flySpeed() {
		return cruiseSpeed() + (chaseSpeed() - cruiseSpeed()) * chaseRamp;
	}

	public float chaseRamp() {
		return chaseRamp;
	}

	/**
	 * The chase ramp: up (full in about a second) while the target is more than 12 away or the gap is growing, down again once
	 * within 8. Returns the speed to fly at this tick.
	 */
	protected double updateChase(double gap) {
		boolean pulling = lastGap >= 0 && gap > lastGap + 0.03 && gap > 6;
		if (gap > 12 || pulling) {
			chaseRamp = Math.min(1f, chaseRamp + 0.06f);
		} else if (gap < 8) {
			chaseRamp = Math.max(0f, chaseRamp - 0.1f);
		}
		lastGap = gap;
		if (chaseRamp > 0.4f && level() instanceof ServerLevel sl) {
			// the speed trail
			Vec3 back = getDeltaMovement().lengthSqr() > 1.0e-4 ? getDeltaMovement().normalize().scale(-0.6) : Vec3.ZERO;
			sl.sendParticles(ParticleTypes.CLOUD, getX() + back.x, getY() + 1.0 + back.y, getZ() + back.z, 2, 0.12, 0.12, 0.12, 0.0);
			if (chaseRamp > 0.9f && tickCount % 2 == 0) {
				sl.sendParticles(ParticleTypes.END_ROD, getX() + back.x, getY() + 1.0, getZ() + back.z, 1, 0.05, 0.05, 0.05, 0.0);
			}
		}
		return flySpeed();
	}

	// ---------------------------------------------------------------- targets

	/**
	 * How strong {@code p} is, for "the strongest-powered player first": a Hero-Tier power counts most, then every other power, then
	 * their attack damage, health and armour (so between two powerless players the better-armed one).
	 */
	public static double powerScore(Player p) {
		double s = 0;
		if (p instanceof ServerPlayer sp) {
			if (HeroTiers.hasHeroTier(sp)) {
				s += 100;
			}
			s += 40 * HeroTiers.heroCount(sp);
			if (HeroTiers.hasExperimental(sp)) {
				s += 30;
			}
		}
		s += p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 2 + p.getMaxHealth() * 0.5 + p.getArmorValue();
		return s;
	}

	/** May a Viltrumite go after {@code e}: alive survival players and their kind, not knocked down, not in a cutscene, not one of us. */
	public static boolean validTarget(LivingEntity e) {
		if (e == null || !e.isAlive() || e.isRemoved() || e instanceof ViltrumiteEntity) {
			return false;
		}
		if (e instanceof Player p) {
			if (p.isCreative() || p.isSpectator() || SquadKnockdown.isKnocked(p)) {
				return false;
			}
			if (p instanceof ServerPlayer sp && Cinematics.playing(sp)) {
				return false;
			}
		}
		return true;
	}

	/** The strongest-powered valid player within {@code range}, or null. */
	protected Player strongest(double range) {
		Player best = null;
		double bestScore = -1;
		for (Player p : level().players()) {
			if (!validTarget(p) || p.distanceToSqr(this) > range * range) {
				continue;
			}
			double s = powerScore(p);
			if (s > bestScore) {
				bestScore = s;
				best = p;
			}
		}
		return best;
	}

	/** Threat a player's {@link #powerScore} is worth as a standing floor: a Hero-Tier hero (~200) about 20, a netherite player ~5. */
	public static final float POWER_THREAT = 0.1f;

	public BossThreat threat() {
		return threat;
	}

	/** The standing floor {@code p}'s power gives them on this one's table. */
	public static float powerThreat(Player p) {
		return (float) (powerScore(p) * POWER_THREAT);
	}

	/** Puts {@code p}'s power floor on the table (players in range, every second; tests call it directly for mock players). */
	public void notice(Player p) {
		if (validTarget(p)) {
			threat.atLeast(p, powerThreat(p));
		}
	}

	/** Who to fight now: the threat table (power floors + damage taken), else the strongest-powered player in range. */
	protected LivingEntity acquire() {
		LivingEntity t = getTarget();
		if (t != null && (!validTarget(t) || t.distanceToSqr(this) > 80 * 80 || t.level() != level())) {
			setTarget(null);
		}
		if (--retargetT <= 0) {
			retargetT = 20;
			for (Player p : level().players()) {
				if (p.distanceToSqr(this) <= 48 * 48) {
					notice(p);
				}
			}
		}
		threat.tick();
		if (getTarget() == null) {
			Player best = strongest(48);
			if (best != null) {
				setTarget(best);
				threat.noteSwitched();
			}
		}
		return getTarget();
	}

	// ---------------------------------------------------------------- the brain

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		tickCooldowns();
		regenerate();
		tickThrown();
		if (serverOverride()) {
			return;
		}
		LivingEntity t = acquire();
		if (act != Act.NONE) {
			actT++;
			tickAct(t);
			return;
		}
		if (t == null) {
			lastGap = -1;
			chaseRamp = 0f;
			idle();
			return;
		}
		chase(t);
	}

	/** A hook for the scout's cutscene and leaving, Thragg's descent: true = the normal brain is skipped this tick. */
	protected boolean serverOverride() {
		return false;
	}

	private void tickCooldowns() {
		comboCd--;
		grabCd--;
		diveCd--;
		clapCd--;
		dashStrikeCd--;
		flybyCd--;
		sidestepCd--;
	}

	/** Fast regeneration out of combat (5 s since the last hit): 1% of max health a second. It never retreats to heal. */
	private void regenerate() {
		if (tickCount % 20 != 0 || getHealth() >= getMaxHealth() || tickCount - lastHurtTick < 100) {
			return;
		}
		heal(getMaxHealth() * 0.01f * regenScale());
	}

	protected float regenScale() {
		return 1f;
	}

	protected void idle() {
		setPoseId(POSE_CROSSED);
		BlockPos h = home != null ? home : blockPosition();
		if (wander == null || position().distanceToSqr(wander) < 4 || random.nextInt(200) == 0) {
			double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * Math.max(4, patrolRadius * 0.8);
			int ground = level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, h.getX() + (int) (Math.cos(a) * r),
					h.getZ() + (int) (Math.sin(a) * r));
			wander = new Vec3(h.getX() + 0.5 + Math.cos(a) * r, Math.max(ground + 3 + random.nextInt(6), h.getY() + 2), h.getZ() + 0.5 + Math.sin(a) * r);
		}
		steer(wander, speed() * 0.35, 0.08);
		Vec3 v = getDeltaMovement();
		if (v.horizontalDistanceSqr() > 0.001) {
			face(position().add(v.x, 0, v.z));
		}
	}

	/** Close in (cruise, ramping up into a chase when far or falling behind), hover near, dodge, and start a move. */
	protected void chase(LivingEntity t) {
		double dist = distanceTo(t);
		face(t.getEyePosition());
		double sp = updateChase(dist);
		setPoseId(dist > 6 ? POSE_FLY : POSE_HOVER);
		Vec3 side = new Vec3(-(t.getZ() - getZ()), 0, t.getX() - getX()).normalize().scale(Math.sin(tickCount * 0.05) * 0.8);
		steer(t.position().add(side).add(0, 0.4, 0).add(position().subtract(t.position()).normalize().scale(1.6)), sp, chaseRamp > 0.5f ? 0.4 : 0.25);
		if (watchForAttack(t)) {
			return;
		}
		if (!pickMove(t, dist)) {
			pickBasic(t, dist);
		}
	}

	/** Named ones add their own moves here; true when one started. */
	protected boolean pickMove(LivingEntity t, double dist) {
		return false;
	}

	protected void pickBasic(LivingEntity t, double dist) {
		if (dist < 3.2) {
			int roll = random.nextInt(10);
			if (grabCd <= 0 && roll < 2) {
				start(Act.GRAB);
				grabCd = 160;
			} else if (clapCd <= 0 && roll < 4) {
				start(Act.CLAP_WIND);
				clapCd = 180;
			} else if (comboCd <= 0) {
				start(Act.COMBO);
				comboCd = 30;
			}
		} else if (pickDash(t, dist)) {
			return;
		} else if (dist < 14 && dist > 4 && diveCd <= 0 && random.nextInt(30) == 0) {
			start(Act.DIVE_RISE);
			diveCd = 220;
		} else if (dist < 8 && clapCd <= 0 && random.nextInt(40) == 0) {
			start(Act.CLAP_WIND);
			clapCd = 180;
		}
	}

	protected void start(Act a) {
		act = a;
		actT = 0;
	}

	protected void endAct() {
		act = Act.NONE;
		actT = 0;
		grabbed = null;
		setPoseId(POSE_HOVER);
	}

	/** Damage this one deals with its fists. */
	protected float punch() {
		return (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
	}

	protected void tickAct(LivingEntity t) {
		switch (act) {
			case COMBO -> tickCombo(t);
			case GRAB -> tickGrab(t);
			case DIVE_RISE, DIVE -> tickDive(t);
			case CLAP_WIND, CLAP -> tickClap(t, 9.0, 0.5);
			case DASH_WIND -> tickDashWind(t);
			case DASH_STRIKE -> tickDashStrike(t);
			case FLYBY, FLYBY_TURN -> tickFlyby(t);
			case SIDESTEP -> tickSidestep();
			case SLAM_REST -> {
				setDeltaMovement(getDeltaMovement().scale(0.5));
				if (actT >= 10) {
					endAct();
				}
			}
			default -> tickSpecial(t);
		}
	}

	protected void tickSpecial(LivingEntity t) {
		endAct();
	}

	// ---------------------------------------------------------------- the combo

	private void tickCombo(LivingEntity t) {
		if (t == null) {
			endAct();
			return;
		}
		face(t.getEyePosition());
		steer(t.position().add(position().subtract(t.position()).normalize().scale(1.2)).add(0, 0.2, 0), speed() * 1.2, 0.4);
		int gap = comboGap();
		if (actT % gap == 1) {
			int hit = actT / gap;
			boolean last = hit == comboHits - 1;
			setPoseId(hit % 2 == 0 ? POSE_PUNCH_R : POSE_PUNCH_L);
			if (distanceTo(t) < 3.4) {
				hitWith(t, punch() * (last ? 1.4f : 1f), last ? 1.6 : 0.35, last ? 0.45 : 0.1);
			}
			if (last) {
				comboCd = 40;
			}
		}
		if (actT >= comboHits * gap + 4) {
			endAct();
		}
	}

	protected int comboGap() {
		return 5;
	}

	/** One blow: damage, a push away from us, the punch sound. */
	protected boolean hitWith(LivingEntity t, float damage, double push, double up) {
		boolean landed = t.hurt(damageSources().mobAttack(this), damage);
		if (landed) {
			Vec3 away = t.position().subtract(position()).multiply(1, 0, 1).normalize();
			t.setDeltaMovement(t.getDeltaMovement().add(away.scale(push)).add(0, up, 0));
			t.hurtMarked = true;
			playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.2f, 0.7f + random.nextFloat() * 0.2f);
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + 1.2, t.getZ(), 8, 0.3, 0.3, 0.3, 0.3);
			}
		}
		return landed;
	}

	// ---------------------------------------------------------------- grab and throw

	private void tickGrab(LivingEntity t) {
		if (actT == 1) {
			if (t == null || distanceTo(t) > 3.0) {
				endAct();
				return;
			}
			grabbed = t;
			setPoseId(POSE_GRAB);
			hitWith(t, punch() * 0.25f, 0, 0);
		}
		if (grabbed == null || !grabbed.isAlive() || grabbed.distanceTo(this) > 6) {
			endAct();
			return;
		}
		if (actT < 24) {
			setDeltaMovement(new Vec3(0, 0.12, 0));
			Vec3 look = Vec3.directionFromRotation(0, getYRot());
			Vec3 at = position().add(look.scale(1.1)).add(0, 0.2, 0);
			if (level().noCollision(grabbed, grabbed.getDimensions(grabbed.getPose()).makeBoundingBox(at))) {
				hold(grabbed, at);
				return;
			}
			actT = 24; // never hold anyone inside the ground or a wall: throw them now
		}
		setPoseId(POSE_THROW);
		onGrabRelease(grabbed);
		if (actT >= 30) {
			endAct();
		}
	}

	/** At the end of a grab: a throw (Kregg slams them into the ground instead). */
	protected void onGrabRelease(LivingEntity g) {
		if (actT != 24) {
			return;
		}
		Vec3 look = Vec3.directionFromRotation(-10, getYRot());
		g.hurt(damageSources().mobAttack(this), punch() * 0.45f);
		g.setDeltaMovement(look.scale(2.4).add(0, 0.35, 0));
		g.hurtMarked = true;
		thrown = g;
		thrownT = 25;
		playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.5f, 0.6f);
	}

	/** Pins {@code e} at {@code at} (players are moved by a teleport packet so they can't walk out of it). */
	protected static void hold(LivingEntity e, Vec3 at) {
		if (e instanceof ServerPlayer sp) {
			sp.connection.teleport(at.x, at.y, at.z, sp.getYRot(), sp.getXRot());
		} else {
			e.teleportTo(at.x, at.y, at.z);
		}
		e.setDeltaMovement(Vec3.ZERO);
		e.resetFallDistance();
	}

	/** A thrown one that hits a wall takes a second blow. */
	private void tickThrown() {
		if (thrown == null) {
			return;
		}
		if (--thrownT <= 0 || !thrown.isAlive()) {
			thrown = null;
			return;
		}
		if (thrown.horizontalCollision && thrownT < 23) {
			thrown.hurt(damageSources().mobAttack(this), punch() * 0.35f);
			if (level() instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.EXPLOSION, thrown.getX(), thrown.getY() + 1, thrown.getZ(), 1, 0, 0, 0, 0);
			}
			playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.4f);
			thrown = null;
		}
	}

	// ---------------------------------------------------------------- the dive slam

	private void tickDive(LivingEntity t) {
		if (act == Act.DIVE_RISE) {
			setPoseId(POSE_RISE);
			if (t == null) {
				endAct();
				return;
			}
			Vec3 above = t.position().add(0, diveHeight(), 0);
			steer(above, speed() * 1.6, 0.3);
			face(t.position());
			if (actT >= 30 || position().distanceToSqr(above) < 4) {
				act = Act.DIVE;
				actT = 0;
				playSound(SoundEvents.PHANTOM_SWOOP, 2f, 0.6f);
			}
			return;
		}
		setPoseId(POSE_DIVE);
		Vec3 aim = t != null ? t.position() : position().add(0, -10, 0);
		steer(aim, 2.0, 0.6);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1, getZ(), 2, 0.2, 0.2, 0.2, 0.02);
		}
		boolean impact = onGround() || verticalCollision || horizontalCollision || t != null && distanceToSqr(t) < 2.5 || actT > 30;
		if (impact) {
			slam(slamRadius(), punch() * 0.85f, 0.9);
			act = Act.SLAM_REST;
			actT = 0;
			setPoseId(POSE_SLAM);
		}
	}

	protected double diveHeight() {
		return 10;
	}

	protected double slamRadius() {
		return 4.5;
	}

	/** A shockwave round us: damage falling off with distance, a knock up. No blocks are touched. */
	protected void slam(double radius, float damage, double knockUp) {
		if (!(level() instanceof ServerLevel sl)) {
			return;
		}
		sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
		for (int i = 0; i < 24; i++) {
			double a = i * Math.PI * 2 / 24;
			sl.sendParticles(ParticleTypes.CLOUD, getX() + Math.cos(a) * radius, getY() + 0.2, getZ() + Math.sin(a) * radius, 1, 0, 0.05, 0, 0.02);
		}
		sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.5f, 0.6f);
		for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(blockPosition()).inflate(radius, 3, radius), this::mayHarm)) {
			double d = e.distanceTo(this);
			if (d > radius) {
				continue;
			}
			float k = (float) (1 - 0.5 * d / radius);
			if (e.hurt(damageSources().mobAttack(this), damage * k)) {
				Vec3 away = e.position().subtract(position()).multiply(1, 0, 1).normalize();
				e.setDeltaMovement(e.getDeltaMovement().add(away.scale(0.8 * k)).add(0, knockUp * k, 0));
				e.hurtMarked = true;
			}
		}
	}

	/** Not ourselves, not other Viltrumites, only things we may fight. */
	protected boolean mayHarm(LivingEntity e) {
		return e != this && validTarget(e) && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand);
	}

	// ---------------------------------------------------------------- the sonic clap

	/** Wind up (arms wide) then clap: a cone of {@code range} in front, a hard push, slowness. */
	protected void tickClap(LivingEntity t, double range, double cone) {
		if (act == Act.CLAP_WIND) {
			setPoseId(POSE_CLAP_WIND);
			setDeltaMovement(getDeltaMovement().scale(0.6));
			if (t != null) {
				face(t.getEyePosition());
			}
			if (actT == 1) {
				playSound(SoundEvents.WARDEN_SONIC_CHARGE, 1.2f, 1.3f);
			}
			if (actT >= 14) {
				act = Act.CLAP;
				actT = 0;
				clap(range, cone, punch() * 0.5f);
			}
			return;
		}
		setPoseId(POSE_CLAP);
		if (actT >= 8) {
			endAct();
		}
	}

	protected void clap(double range, double cone, float damage) {
		if (!(level() instanceof ServerLevel sl)) {
			return;
		}
		Vec3 look = Vec3.directionFromRotation(getXRot(), getYRot());
		Vec3 eye = getEyePosition();
		sl.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.5f, 1.2f);
		for (double s = 1.5; s <= range; s += 1.5) {
			Vec3 p = eye.add(look.scale(s));
			sl.sendParticles(ParticleTypes.SONIC_BOOM, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		List<LivingEntity> hit = sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range), this::mayHarm);
		for (LivingEntity e : hit) {
			Vec3 to = e.getEyePosition().subtract(eye);
			double d = to.length();
			if (d > range || d < 0.01 || to.normalize().dot(look) < cone) {
				continue;
			}
			if (e.hurt(damageSources().mobAttack(this), damage)) {
				e.setDeltaMovement(e.getDeltaMovement().add(to.normalize().scale(2.0)).add(0, 0.4, 0));
				e.hurtMarked = true;
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
				e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0), this);
			}
		}
	}

	// ---------------------------------------------------------------- dashes (v0.18.7)

	/**
	 * The two attack dashes, from the chase. <b>Dash Strike</b> (5..14 away): a burst straight at the target that ends in a punch.
	 * <b>Flyby</b> (7..20 away): shoots past the target, hits them on the way through, turns and comes back at chase speed. Both are
	 * telegraphed: {@link #DASH_WIND_TICKS} of the {@link #POSE_DASH_WIND} pose (braking, fist drawn back) with a flash, sparks and a
	 * whoosh, and the direction locks when it goes, so a sidestep dodges it. The <b>Sidestep</b> ({@link #watchForAttack}) is its own
	 * dodge. True when one started.
	 */
	protected boolean pickDash(LivingEntity t, double dist) {
		if (dist > 5 && dist < 14 && dashStrikeCd <= 0 && random.nextInt(15) == 0) {
			windUp(Act.DASH_STRIKE);
			return true;
		}
		if (dist > 7 && dist < 20 && flybyCd <= 0 && random.nextInt(25) == 0) {
			windUp(Act.FLYBY);
			return true;
		}
		return false;
	}

	/** Starts the tell for {@code next} (DASH_STRIKE or FLYBY) and its cooldown. */
	protected void windUp(Act next) {
		dashNext = next;
		if (next == Act.FLYBY) {
			flybyCd = FLYBY_CD;
		} else {
			dashStrikeCd = DASH_STRIKE_CD;
		}
		start(Act.DASH_WIND);
		setPoseId(POSE_DASH_WIND);
		playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.5f);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.FLASH, getX(), getY() + 1.2, getZ(), 1, 0, 0, 0, 0);
			sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.2, getZ(), 14, 0.4, 0.5, 0.4, 0.15);
		}
	}

	private void tickDashWind(LivingEntity t) {
		setPoseId(POSE_DASH_WIND);
		setDeltaMovement(getDeltaMovement().scale(0.6)); // it brakes: the tell
		if (t == null) {
			endAct();
			return;
		}
		face(t.getEyePosition());
		if (actT >= DASH_WIND_TICKS) {
			// the flyby aims over the head so it skims past instead of ploughing into the ground behind
			Vec3 aim = t.position().add(0, dashNext == Act.FLYBY ? t.getBbHeight() + 0.3 : t.getBbHeight() * 0.5, 0);
			Vec3 to = aim.subtract(position().add(0, getBbHeight() * 0.5, 0));
			Vec3 dir = to.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, getYRot()) : to.normalize();
			if (dashNext == Act.FLYBY && dir.y < -0.35) {
				dir = new Vec3(dir.x, -0.35, dir.z).normalize();
			}
			dashDir = dir;
			dashHit = false;
			start(dashNext);
			setPoseId(POSE_FLY);
			playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.6f, 0.5f);
		}
	}

	private void dashTrail() {
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.0, getZ(), 3, 0.15, 0.15, 0.15, 0.0);
			sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.0, getZ(), 1, 0.05, 0.05, 0.05, 0.0);
		}
	}

	private void tickDashStrike(LivingEntity t) {
		setPoseId(POSE_FLY);
		setDeltaMovement(dashDir.scale(DASH_SPEED));
		dashTrail();
		if (t != null && distanceTo(t) < 2.2) {
			hitWith(t, punch() * 1.25f, 1.4, 0.35);
			setDeltaMovement(dashDir.scale(0.2));
			endAct();
			setPoseId(POSE_PUNCH_R);
			return;
		}
		if (actT >= 12 || horizontalCollision || verticalCollision && actT > 2) {
			setDeltaMovement(getDeltaMovement().scale(0.3));
			endAct();
		}
	}

	private void tickFlyby(LivingEntity t) {
		setPoseId(POSE_FLY);
		if (act == Act.FLYBY) {
			setDeltaMovement(dashDir.scale(DASH_SPEED));
			dashTrail();
			if (t != null && !dashHit && distanceTo(t) < 2.6) {
				dashHit = true;
				hitWith(t, punch() * 0.9f, 0.7, 0.3);
			}
			boolean past = t == null || t.position().subtract(position()).dot(dashDir) < -4;
			if (past || actT >= 20 || horizontalCollision || verticalCollision) {
				act = Act.FLYBY_TURN;
				actT = 0;
			}
			return;
		}
		// the turn: bleed the speed off, swing round, come back at full chase
		if (t == null) {
			endAct();
			return;
		}
		face(t.getEyePosition());
		chaseRamp = 1f;
		steer(t.position().add(0, 1.0, 0), chaseSpeed(), 0.25);
		if (actT >= 12) {
			endAct();
		}
	}

	/**
	 * The Sidestep: when the target swings at it (within 6, looking at it) or points a beam at it, it dodges sideways -- 60% of the
	 * time, at most once every {@link #SIDESTEP_CD} ticks. True when it dodged.
	 */
	protected boolean watchForAttack(LivingEntity t) {
		if (sidestepCd > 0 || act != Act.NONE || t == null) {
			return false;
		}
		boolean threatened = false;
		if (t instanceof Player p && p.swinging && p.swingTime <= 1 && distanceTo(p) < 6) {
			Vec3 to = position().add(0, 1.0, 0).subtract(p.getEyePosition()).normalize();
			threatened = p.getViewVector(1f).dot(to) > 0.8;
		}
		if (!threatened && BeamClash.aimedAt(t, this, 2)) {
			threatened = true;
		}
		if (!threatened) {
			return false;
		}
		if (random.nextFloat() > 0.6f) {
			sidestepCd = 10; // read it, didn't react this time
			return false;
		}
		sidestep(t);
		return true;
	}

	/** Dodges sideways from {@code t}. */
	protected void sidestep(LivingEntity t) {
		Vec3 to = t.position().subtract(position()).multiply(1, 0, 1);
		Vec3 side = to.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : new Vec3(-to.z, 0, to.x).normalize();
		dashDir = random.nextBoolean() ? side : side.scale(-1);
		sidestepCd = SIDESTEP_CD;
		start(Act.SIDESTEP);
		playSound(SoundEvents.ENDER_DRAGON_FLAP, 0.8f, 1.6f);
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.0, getZ(), 6, 0.2, 0.3, 0.2, 0.05);
		}
	}

	private void tickSidestep() {
		setPoseId(POSE_HOVER);
		setDeltaMovement(dashDir.scale(actT <= 4 ? 1.3 : 0.4).add(0, 0.05, 0));
		if (actT >= 6) {
			endAct();
		}
	}

	/** Test hooks. */
	public void dashStrikeForTest() {
		windUp(Act.DASH_STRIKE);
	}

	public void flybyForTest() {
		windUp(Act.FLYBY);
	}

	public void sidestepForTest(LivingEntity t) {
		sidestep(t);
	}

	public int dashStrikeCooldown() {
		return dashStrikeCd;
	}

	public String actForTest() {
		return act.name();
	}

	// ---------------------------------------------------------------- hurt

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() instanceof ViltrumiteEntity) {
			return false; // no friendly fire among them
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt) {
			lastHurtTick = tickCount;
			if (source.getEntity() instanceof LivingEntity attacker && validTarget(attacker)) {
				threat.record(source, amount); // damage is threat; acquire() switches when someone clearly out-threatens the target
				if (getTarget() == null) {
					threat.applyNow();
				}
			}
		}
		return hurt;
	}

	public int lastHurtTick() {
		return lastHurtTick;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return !isPersistenceRequired() && !getTags().contains(TAG) && distance > 128 * 128;
	}

	@Override
	public boolean isPushable() {
		return act != Act.GRAB;
	}

	// ---------------------------------------------------------------- save

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Variant", variant());
		if (home != null) {
			tag.put("Home", NbtUtils.writeBlockPos(home));
			tag.putInt("Patrol", patrolRadius);
		}
		if (outpost != null) {
			tag.putUUID("Outpost", outpost);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		setVariant(tag.getInt("Variant"));
		home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
		if (tag.contains("Patrol")) {
			patrolRadius = tag.getInt("Patrol");
		}
		outpost = tag.hasUUID("Outpost") ? tag.getUUID("Outpost") : null;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel sl) {
			ViltrumInvasion.onViltrumiteDied(sl, this);
		}
	}

	/** Lets a wrapped-up Viltrumite stop holding anyone (the invasion cleaning up). */
	public void dropEverything() {
		grabbed = null;
		thrown = null;
		act = Act.NONE;
	}

	/** Moves {@code e} (a test helper): no wandering. */
	public Entity grabbedForTest() {
		return grabbed;
	}

	/** Test hook: as if a grab had just caught {@code e} (the move in flight the threat table must not interrupt). */
	public void grabForTest(LivingEntity e) {
		start(Act.GRAB);
		actT = 2;
		grabbed = e;
	}

	/** Test hook: the move ends. */
	public void endActForTest() {
		endAct();
	}

	public boolean busyForTest() {
		return act != Act.NONE;
	}
}
