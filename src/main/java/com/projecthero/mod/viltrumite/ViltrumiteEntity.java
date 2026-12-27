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
 * mob, so a player model (wide for men, slim for women) in the PlanetMinecraft uniform with one of twenty faces taken from skins found
 * online (v0.18.8, {@code scratchpad/viltrumite_faces}; {@link #variant}, saved; 0..{@code MEN-1} men, the rest women). About Kryptonian level: a powerless player in netherite can only run.
 *
 * <p>v0.18.11 (user: "stay ... kind of on the same Y level as you"): it fights at its target's height ({@link #beside}): standing, or floating
 * up to a block over the ground beside them. It only goes up for a move that needs it, at most once every {@link #ALOFT_CD} ticks, and
 * after one it comes straight back down and gives them {@link #OPENING} ticks on their level to hit it.
 *
 * <p>It flies (no pathfinder: it steers itself, hovers when close, dashes when far), opens on the <b>strongest-powered</b> player in range
 * ({@link #powerScore}) and then follows the shared threat table ({@link #threat}: whoever hurts it most clearly takes it), and fights with a four-hit punch combo, a grab and throw, a dive slam, and a sonic clap. Out of combat it
 * heals (the named ones slowly); it never flees, it fights to the end. It cruises a little slow, ramps into a faster chase (with a
 * speed trail) when its target is far or pulling away, and has three telegraphed dashes ({@link #pickDash}). Knocked-down players and players in a
 * cutscene are never targets. The named ones ({@link ViltrumiteBossEntity}) add their own moves through {@link #pickMove}.
 */
public class ViltrumiteEntity extends Monster {
	/** Poses (client {@code ViltrumiteModel}). */
	public static final int POSE_HOVER = 0, POSE_FLY = 1, POSE_PUNCH_R = 2, POSE_PUNCH_L = 3, POSE_GRAB = 4, POSE_THROW = 5, POSE_DIVE = 6,
			POSE_CLAP_WIND = 7, POSE_CLAP = 8, POSE_SLAM = 9, POSE_CROSSED = 10, POSE_RISE = 11, POSE_DASH_WIND = 12,
			/** v0.18.8: both fists overhead (Hammer Fist), down on one knee (Thragg beaten), the guard (Conquest's Bring It), reeling (staggered). */
			POSE_HAMMER = 13, POSE_KNEEL = 14, POSE_GUARD = 15, POSE_STAGGER = 16;
	/** v0.18.8: the face pool, variants 0..MEN-1 men with moustaches (wide model), MEN..VARIANTS-1 women (slim model). */
	public static final int MEN = 11, VARIANTS = 20;
	/** How far to look for squad mates when making sure a new Viltrumite's face is not already in the group. */
	static final double FACE_MIX_RANGE = 48;
	/** Set once the face has been checked against the squad (saved, so a reload does not re-pick). */
	private boolean faceMixed;
	/** Scoreboard tag on every Viltrumite the invasion made (cleared with it). */
	public static final String TAG = "projecthero_viltrum";

	private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(ViltrumiteEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(ViltrumiteEntity.class, EntityDataSerializers.INT);

	protected enum Act {
		NONE, COMBO, GRAB, DIVE_RISE, DIVE, CLAP_WIND, CLAP, SLAM_REST, SPECIAL, DASH_WIND, DASH_STRIKE, FLYBY, FLYBY_TURN, SIDESTEP,
		/** v0.18.8: the Grab and Drag, the Hammer Fist, staggered after a Clash (its Punch Rush is gone since v0.18.11, user: "too powerful"). */
		DRAG, HAMMER, STAGGER
	}

	protected Act act = Act.NONE;
	protected int actT;
	protected int comboHits = 4;
	protected LivingEntity grabbed;
	private LivingEntity thrown;
	private int thrownT;
	/** v0.18.8: how fast the thrown/spiked one was going last tick (a crash needs speed). */
	private double thrownSpeed;
	/** v0.18.8 the Grab and Drag: how long, which way, whether the grab drags. */
	protected int hammerCd = 60, dragTicks = 14;
	private Vec3 dragDir = Vec3.ZERO;
	protected boolean dragNext;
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
	/** v0.18.11: health each player has taken off it (what counts as having fought it, {@link ViltrumRewards}). */
	protected final java.util.Map<UUID, Float> dealt = new java.util.HashMap<>();
	/** Its health when the blow now landing began, -1 once that blow is counted: the killing blow has to count before the loot is handed out. */
	private float beforeBlow = -1;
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
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, k.health).add(Attributes.ATTACK_DAMAGE, k.punch).add(Attributes.MOVEMENT_SPEED, 0.3)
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

	/** Women (variants MEN.., and the named women) use the slim model. */
	public boolean slim() {
		return kind() == ViltrumKind.REGULAR ? isWoman(variant()) : kind().slim;
	}

	public static boolean isWoman(int variant) {
		return variant >= MEN;
	}

	/**
	 * v0.18.8: on its first server tick a regular Viltrumite swaps its face for one nobody within {@link #FACE_MIX_RANGE} is wearing, so a
	 * squad (spawned one by one, each with a random face) never shows clones while there are faces left. Picks among the free faces
	 * evenly, so the men/women mix stays the pool's.
	 */
	void mixFace() {
		faceMixed = true;
		if (kind() != ViltrumKind.REGULAR) {
			return;
		}
		boolean[] used = new boolean[VARIANTS];
		for (ViltrumiteEntity e : level().getEntitiesOfClass(ViltrumiteEntity.class, getBoundingBox().inflate(FACE_MIX_RANGE),
				e -> e != this && e.kind() == ViltrumKind.REGULAR)) {
			used[e.variant()] = true;
		}
		setVariant(freeFace(used, variant(), random.nextInt(VARIANTS)));
	}

	/** {@code current} if nobody uses it, else the {@code roll}-th (mod the count) free face; {@code current} when all are taken. */
	public static int freeFace(boolean[] used, int current, int roll) {
		if (!used[current]) {
			return current;
		}
		int free = 0;
		for (boolean u : used) {
			free += u ? 0 : 1;
		}
		if (free == 0) {
			return current;
		}
		int k = Math.floorMod(roll, free);
		for (int i = 0; i < used.length; i++) {
			if (!used[i] && k-- == 0) {
				return i;
			}
		}
		return current;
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

	/**
	 * v0.18.11 (user: "they follow you too quickly"): how fast it really follows you, as a share of the kind's speed. Closing in: a soldier 5
	 * blocks a second (a sprint is 5.6), Thragg 6. {@link #fly} makes these the speeds it reaches.
	 */
	public static final double CRUISE = 0.4545;
	/** Full chase: a soldier 9 blocks a second, Thragg 11. */
	public static final double CHASE = 0.825;
	/** Rage, Unleashed and Bloodlust make its moves faster, but it follows at most this much faster. */
	public static final double FOLLOW_BOOST = 1.1;
	/** Half a second before it comes after you once you step out of its reach. */
	public static final int REACT_TICKS = 10;
	private int reactT;
	/** Dash Strike / Flyby burst speed, blocks a tick. */
	public static final double DASH_SPEED = 2.0;
	/** The dash wind-up (the tell): ticks between the flash and the burst. */
	public static final int DASH_WIND_TICKS = 8;
	public static final int DASH_STRIKE_CD = 90, FLYBY_CD = 160, SIDESTEP_CD = 80;

	private double followSpeed() {
		return Math.min(speed(), kind().speed * FOLLOW_BOOST);
	}

	public double cruiseSpeed() {
		return followSpeed() * CRUISE;
	}

	public double chaseSpeed() {
		return followSpeed() * CHASE;
	}

	/** {@link #steer}, but {@code speed} is what it really reaches (the drag in {@link #travel} takes its share of a plain steer). */
	protected void fly(Vec3 to, double speed, double ease) {
		steer(to, speed * (1 - 0.9 * (1 - ease)) / ease, ease);
	}

	/** You just stepped out of its reach: it slows down where it is until it has caught on. */
	protected boolean reacting(LivingEntity t, double dist) {
		if (dist < 3.4) {
			reactT = REACT_TICKS;
			return false;
		}
		if (reactT <= 0) {
			return false;
		}
		reactT--;
		lastGap = dist;
		chaseRamp = Math.max(0f, chaseRamp - 0.1f);
		setPoseId(POSE_HOVER);
		setDeltaMovement(getDeltaMovement().scale(0.7));
		return true;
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
		if (!faceMixed) {
			mixFace();
		}
		tickCooldowns();
		regenerate();
		tickThrown();
		leaveIfOver();
		if (tickScripted()) {
			return;
		}
		if (serverOverride()) {
			return;
		}
		LivingEntity t = acquire();
		watchFlight(t);
		keepTurn(t);
		if (act != Act.NONE) {
			actT++;
			tickAct(t);
			if (grabbed != null) {
				noteGrab(grabbed);
			}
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

	// ---------------------------------------------------------------- v0.18.8: cutscenes (frozen, scripted flight, leaving)

	/** Frozen in a cutscene (the scout's speech, Thragg's arrival): no brain, no damage. */
	private int frozenT;
	/** Flying away (the scout escaping, Thragg leaving a fight he won, the escort he sends off). */
	private boolean leaving;
	private int leaveT;
	/** A scripted flight while frozen: from, to, how long, how far along, the pose on the way and at the end. */
	private Vec3 scriptFrom, scriptTo;
	/** v0.18.8: while frozen it keeps facing this (Thragg looks at the one he came for), or null. */
	private Vec3 scriptFace;
	private int scriptLen, scriptT, scriptPose = POSE_FLY, restPose = POSE_CROSSED;
	/** When the freeze ends: open with a Dash Strike at the strongest player (the scout after his speech). */
	private boolean openWithDash;

	public void openWithDash() {
		openWithDash = true;
	}

	/** The scripted flight just reached its end (Thragg's landing shockwave). */
	protected void onScriptLanded() {
	}

	public void freeze(int ticks) {
		frozenT = ticks;
	}

	public boolean frozen() {
		return frozenT > 0;
	}

	/** While frozen: fly from where it is now to {@code to} over {@code ticks} (eased), then hang there in {@code rest}. */
	public void script(Vec3 to, int ticks, int flyPose, int rest) {
		scriptFrom = position();
		scriptTo = to;
		scriptLen = Math.max(1, ticks);
		scriptT = 0;
		scriptPose = flyPose;
		restPose = rest;
	}

	/** While frozen, keep facing {@code at} (null: whatever way it was). */
	public void scriptFace(Vec3 at) {
		scriptFace = at;
	}

	/** The pose it holds while frozen with no flight left (a scene changes it as it goes). */
	public void restPose(int p) {
		restPose = p;
	}

	public void leave() {
		leaving = true;
		leaveT = 0;
		frozenT = 0;
		setTarget(null);
		dropEverything();
		if (level() instanceof ServerLevel sl && !sl.isPositionEntityTicking(blockPosition())) {
			discard(); // out where nothing moves: it would hang there until somebody came by
		}
	}

	/** v0.18.11: it was away (unloaded) when its invasion ended: it leaves now that somebody is back. Asked once, after loading. */
	private void leaveIfOver() {
		if (!fromSave) {
			return;
		}
		fromSave = false;
		if (level() instanceof ServerLevel sl && sl.dimension() == net.minecraft.world.level.Level.OVERWORLD
				&& (getTags().contains(TAG) || getTags().contains(ViltrumInvasion.TAG_LONE))) {
			ViltrumState.Stage stage = ViltrumState.get(sl).stage;
			if (stage == ViltrumState.Stage.WON || stage == ViltrumState.Stage.OCCUPIED && kind() == ViltrumKind.THRAGG) {
				leave();
			}
		}
	}

	private boolean fromSave;

	public boolean leaving() {
		return leaving;
	}

	/** Leaving or frozen: the cutscene brain. True = the normal brain is skipped. */
	private boolean tickScripted() {
		if (leaving) {
			leaveT++;
			setPoseId(POSE_RISE);
			setDeltaMovement(new Vec3(0, Math.min(2.0, 0.2 + leaveT * 0.05), 0));
			noPhysics = true;
			if (level() instanceof ServerLevel sl && leaveT % 2 == 0) {
				sl.sendParticles(ParticleTypes.CLOUD, getX(), getY(), getZ(), 3, 0.2, 0.2, 0.2, 0.02);
			}
			if (leaveT > 90 || getY() > level().getMaxBuildHeight() + 32) {
				discard();
			}
			return true;
		}
		if (frozenT <= 0) {
			return false;
		}
		frozenT--;
		if (scriptFace != null) {
			face(scriptFace);
			if (frozenT <= 0) {
				scriptFace = null;
			}
		}
		if (scriptTo != null && scriptT < scriptLen) {
			scriptT++;
			float k = scriptT / (float) scriptLen;
			k = k * k * (3 - 2 * k);
			Vec3 want = scriptFrom.lerp(scriptTo, k);
			setDeltaMovement(want.subtract(position()));
			noPhysics = true;
			setPoseId(scriptT < scriptLen - 6 ? scriptPose : POSE_HOVER);
			if (level() instanceof ServerLevel sl && scriptT < scriptLen - 4 && getDeltaMovement().lengthSqr() > 0.09) {
				sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.0, getZ(), 2, 0.15, 0.15, 0.15, 0.0);
			}
			if (scriptT >= scriptLen) {
				noPhysics = false;
				onScriptLanded();
			}
			return true;
		}
		noPhysics = false;
		setDeltaMovement(getDeltaMovement().scale(0.5));
		setPoseId(restPose);
		if (frozenT == 0 && openWithDash) {
			openWithDash = false;
			Player p = strongest(48);
			if (p != null) {
				setTarget(p);
				threat.noteSwitched();
				face(p.getEyePosition());
				windUp(Act.DASH_STRIKE);
			}
			return false;
		}
		return true;
	}

	/** A hook for the bosses (bars, phases): true = the normal brain is skipped this tick. */
	protected boolean serverOverride() {
		return false;
	}

	private void tickCooldowns() {
		comboCd--;
		grabCd--;
		hammerCd--;
		diveCd--;
		clapCd--;
		dashStrikeCd--;
		flybyCd--;
		sidestepCd--;
		aloftCd--;
	}

	/** Healing out of combat, from the last hit on: a soldier 1% of max health a second after 5 s, the named ones half that after 10 s. It never retreats to heal. */
	private void regenerate() {
		if (tickCount % 20 != 0 || getHealth() >= getMaxHealth() || tickCount - lastHurtTick < (kind().boss() ? 200 : 100)) {
			return;
		}
		heal(getMaxHealth() * (kind().boss() ? 0.005f : 0.01f) * regenScale());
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

	/** Close in (cruise, ramping up into a chase when far or falling behind), stay beside them at their height, dodge, and start a move. */
	protected void chase(LivingEntity t) {
		double dist = distanceTo(t);
		face(t.getEyePosition());
		if (opening <= 0 && !takeTurn(t, dist)) {
			circle(t, dist);
			return;
		}
		if (reacting(t, dist)) {
			return;
		}
		double sp = updateChase(dist);
		setPoseId(dist > 6 ? POSE_FLY : POSE_HOVER);
		Vec3 spot = beside(t, standOff(), stance());
		if (opening > 0 && Math.abs(spot.y - getY()) >= 1.2) {
			// straight back down, but no faster after you than a chase
			steer(aroundBlocks(t, spot, 1.2), 1.2, 0.4);
			Vec3 v = getDeltaMovement();
			double across = v.horizontalDistance(), k = across > chaseSpeed() ? chaseSpeed() / across : 1;
			setDeltaMovement(v.x * k, v.y, v.z * k);
		} else {
			fly(aroundBlocks(t, spot, sp), sp, chaseRamp > 0.5f ? 0.4 : 0.25);
		}
		if (opening > 0) {
			// a breather on their level: no dodge, no new move
			if (Math.abs(spot.y - getY()) < 1.2 && dist < 5) {
				opening--;
			} else if (++openingLate > 60) {
				opening = 0; // they went somewhere it can't follow: fight on
			}
			return;
		}
		if (routing(t) || watchForAttack(t)) {
			return;
		}
		if (!pickMove(t, dist)) {
			pickBasic(t, dist);
		}
	}

	// ---------------------------------------------------------------- v0.18.11: taking turns

	/**
	 * User: "when there are a few viltrumites they can overpower you easily by all attacking ... at the same time". At most this many fight one
	 * target at once and only one of them is in a big move; the others circle it at {@link #RING} blocks until a turn comes free. Nothing is
	 * kept outside the Viltrumites themselves: everyone who wants a turn counts those near the target, so one that dies, unloads or leaves
	 * is simply not counted any more.
	 */
	public static final int ATTACKERS = 2;
	public static final double RING = 7;
	/** How long a turn lasts once others are waiting (a soldier's also ends with its first big move), and the rest after it. */
	private static final int TURN = 90, TURN_NAMED = 200, REST = 50, REST_NAMED = 25;
	/** From how near it may ask for a turn, how near it must wait to be given one's place, how far off it loses its turn; and ticks out of sight. */
	private static final double ASK_RANGE = 20, WAIT_RANGE = 14, LOSE_RANGE = 28;
	private static final int LOSE_SIGHT = 40;
	private UUID turnOn;
	private int turnT, turnRest, blind, asks, ringT, ringDir = 1;
	private boolean waiting;
	/** Game time its brain last ran: one that stands still somewhere (unloaded, in a scene) holds no turn. */
	private long awake = -1000;

	private boolean attacks(LivingEntity t) {
		return t.getUUID().equals(turnOn);
	}

	private boolean waitsFor(LivingEntity t) {
		return waiting && turnRest <= 0 && act == Act.NONE && getTarget() == t && distanceToSqr(t) <= WAIT_RANGE * WAIT_RANGE;
	}

	/** The other Viltrumites fighting {@code t} or waiting to. */
	private List<ViltrumiteEntity> matesOn(LivingEntity t) {
		long now = level().getGameTime();
		return level().getEntitiesOfClass(ViltrumiteEntity.class, t.getBoundingBox().inflate(LOSE_RANGE + 12), v -> v != this && v.isAlive() && !v.leaving
				&& now - v.awake <= 20 && (v.attacks(t) || v.getTarget() == t));
	}

	/** Is there room for one more to fight {@code t}? */
	protected boolean roomOn(LivingEntity t) {
		return matesOn(t).stream().filter(v -> v.attacks(t)).count() < ATTACKERS;
	}

	/** May it start a big move on {@code t}: nobody else is in one? */
	protected boolean mayGoBig(LivingEntity t) {
		return matesOn(t).stream().noneMatch(v -> v.attacks(t) && v.inBigMove());
	}

	/** Everything but the punch combo, a dodge and reeling is a big move. */
	protected boolean inBigMove() {
		return act != Act.NONE && act != Act.COMBO && act != Act.SIDESTEP && act != Act.STAGGER;
	}

	/** Its turn on {@code t} starts now, room or not (the brothers' moves together ask nobody). */
	protected void beginTurn(LivingEntity t) {
		turnOn = t.getUUID();
		turnT = kind().boss() ? TURN_NAMED : TURN;
		turnRest = 0;
		waiting = false;
	}

	protected void endTurn(int rest) {
		turnOn = null;
		turnRest = rest;
		waiting = false;
	}

	/** Every tick, also in the middle of a move: a turn is on whoever it is fighting now, or it is over. */
	private void keepTurn(LivingEntity t) {
		awake = level().getGameTime();
		turnT--;
		if (t == null) {
			endTurn(0);
		} else if (act != Act.NONE && turnOn != null && !attacks(t) && grabbed == null && !picksItsOwnVictim()) {
			// its target changed in the middle of a move
			if (roomOn(t)) {
				beginTurn(t);
			} else {
				breakOff();
				endTurn(0);
			}
		}
	}

	/** A move that chooses who it hits by itself (Conquest's Bring It). */
	protected boolean picksItsOwnVictim() {
		return false;
	}

	/** Ends the move at once, with whatever it still had to come. */
	protected void breakOff() {
		endAct();
	}

	/** Between two moves: is it (still) its turn to fight {@code t}? */
	private boolean takeTurn(LivingEntity t, double dist) {
		blind = getSensing().hasLineOfSight(t) ? 0 : blind + 1;
		boolean look = asks++ % 3 == 0;
		if (turnOn != null && !attacks(t)) {
			endTurn(0);
			look = true;
		}
		if (turnOn != null) {
			if (look && (turnT <= 0 || blind > LOSE_SIGHT || dist > LOSE_RANGE) && matesOn(t).stream().anyMatch(v -> v.waitsFor(t))) {
				endTurn(kind().boss() ? REST_NAMED : REST);
				return false;
			}
			return true;
		}
		turnRest = Math.max(0, turnRest - 1);
		if (!look) {
			return false;
		}
		List<ViltrumiteEntity> mates = matesOn(t);
		if (mates.isEmpty()) {
			turnRest = 0; // alone with you: nobody to make room for
		}
		long busy = mates.stream().filter(v -> v.attacks(t)).count();
		if (turnRest <= 0 && dist <= ASK_RANGE && busy < ATTACKERS && (blind == 0 || busy == 0)) {
			beginTurn(t);
			return true;
		}
		waiting = true;
		for (ViltrumiteEntity v : mates) {
			if (v.waiting && distanceToSqr(v) < 9) {
				// not on top of each other: the one behind turns round
				Vec3 me = position().subtract(t.position()), it = v.position().subtract(t.position());
				double side = it.x * me.z - it.z * me.x;
				ringDir = side > 0 || side == 0 && getId() > v.getId() ? 1 : -1;
				ringT = 40;
			}
		}
		return false;
	}

	/** {@link #takeTurn} for a kind with a chase of its own. */
	protected boolean mine(LivingEntity t) {
		return takeTurn(t, distanceTo(t));
	}

	public boolean waitingForTest() {
		return waiting;
	}

	public boolean attacksForTest(LivingEntity t) {
		return attacks(t);
	}

	/** Waiting for its turn: round and round you, {@link #RING} blocks off and on your level, dodging but starting nothing. */
	private void circle(LivingEntity t, double dist) {
		double sp = cruiseSpeed();
		if (dist > RING + 2) {
			sp = updateChase(dist);
		} else {
			lastGap = dist;
			chaseRamp = Math.max(0f, chaseRamp - 0.1f);
		}
		setPoseId(dist > RING + 3 ? POSE_FLY : POSE_HOVER);
		if (--ringT <= 0) {
			ringT = 60 + random.nextInt(80);
			ringDir = random.nextBoolean() ? 1 : -1;
		}
		Vec3 out = position().subtract(t.position());
		double a = Math.atan2(out.z, out.x) + ringDir * 0.35, r = RING + Math.sin((tickCount + getId() * 17) * 0.05) * 0.7;
		double x = t.getX() + Math.cos(a) * r, z = t.getZ() + Math.sin(a) * r, level = levelOf(t);
		double f = flying(t) ? Double.NaN : floor(x, z, level + 3.3, 7, true);
		Vec3 spot = new Vec3(x, (Double.isNaN(f) ? level : f) + 0.5 + Math.sin(tickCount * 0.08) * 0.25, z);
		if (!fits(spot)) {
			spot = new Vec3(x, level + 3, z);
		}
		fly(aroundBlocks(t, spot, sp), sp, 0.2);
		if (!routing(t)) {
			watchForAttack(t);
		}
	}

	// ---------------------------------------------------------------- v0.18.11: no grab chains

	/** After any grab, drag, carry or throw nobody can grab the same one again for this long (4 s). */
	public static final int GRAB_REST = 80;
	/** Who was grabbed, and the server tick until which nobody may grab them again. */
	private static final java.util.Map<UUID, Integer> GRABBED = new java.util.HashMap<>();

	public static void clearStatics() {
		GRABBED.clear();
	}

	protected static void noteGrab(LivingEntity e) {
		if (e.getServer() != null) {
			int now = e.getServer().getTickCount();
			GRABBED.values().removeIf(until -> until <= now);
			GRABBED.put(e.getUUID(), now + GRAB_REST);
		}
	}

	/** Test hook: as if the four seconds were over. */
	static void forgetGrabForTest(LivingEntity e) {
		GRABBED.remove(e.getUUID());
	}

	public static boolean mayGrab(LivingEntity e) {
		Integer until = GRABBED.get(e.getUUID());
		return until == null || e.getServer() == null || e.getServer().getTickCount() >= until;
	}

	// ---------------------------------------------------------------- v0.18.11: at your height

	/** Ticks between two moves that take it into the air (Thula: less, {@link #aloftCooldown}). */
	public static final int ALOFT_CD = 200;
	/** Ticks beside you, not dodging and not starting anything, once it is back from the air. */
	public static final int OPENING = 25;
	private int aloftCd = 60, opening, openingLate;
	private boolean aloft;
	private int stanceT;
	private double stance = 0.4;
	private int climbT, climbStuck, aroundT, roofs;
	private Vec3 around = Vec3.ZERO;

	protected int aloftCooldown() {
		return ALOFT_CD;
	}

	/** May it start a move that goes up now? */
	protected boolean mayGoUp() {
		return aloftCd <= 0;
	}

	/** A move that takes it up starts now: it owes an {@link #OPENING} afterwards. */
	protected void goUp() {
		aloft = true;
		aloftCd = aloftCooldown();
	}

	public boolean opening() {
		return opening > 0;
	}

	/** How far from the target's middle it stands: bigger ones a little further, so they don't stand inside you. */
	protected double standOff() {
		return 1.6 + Math.max(0, getBbWidth() - 0.6) * 0.5;
	}

	/** How high its feet are over the ground (or yours, in the air): standing about a third of the time, else floating, changed every 2-4 s. */
	protected double stance() {
		if (--stanceT <= 0) {
			stanceT = 40 + random.nextInt(40);
			int r = random.nextInt(6);
			stance = r < 2 ? 0 : r < 4 ? 0.3 : 0.5 + random.nextDouble() * 0.3;
		}
		return stance;
	}

	/** The top of what one could stand on ({@code water}: or the water's face) under {@code x, z}, from {@code from} down {@code depth} blocks; NaN: nothing. */
	protected double floor(double x, double z, double from, double depth, boolean water) {
		for (int y = Mth.floor(from); y >= Mth.floor(from - depth); y--) {
			BlockPos at = BlockPos.containing(x, y, z);
			net.minecraft.world.level.block.state.BlockState s = level().getBlockState(at);
			net.minecraft.world.phys.shapes.VoxelShape shape = s.getCollisionShape(level(), at);
			double top = !shape.isEmpty() ? y + shape.max(net.minecraft.core.Direction.Axis.Y)
					: water && !s.getFluidState().isEmpty() ? y + s.getFluidState().getHeight(level(), at) : Double.NaN;
			if (!Double.isNaN(top) && top <= from + 1.0e-3) {
				return top;
			}
		}
		return Double.NaN;
	}

	/** The ground at {@code x, z} for a move along it: what is under its own height (a roof over it doesn't count), a step up included. */
	protected double groundUnder(double x, double z) {
		double f = floor(x, z, getY() + 1.3, 12, true);
		return Double.isNaN(f) ? level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z)) : f;
	}

	/** Ticks the target has been off the ground without a break, and whose they are. */
	private int offGround;
	private LivingEntity watched;
	/** Off the ground longer than this is flying; shorter is a jump, a throw or an uppercut, and it waits for them below. */
	public static final int THROWN_TICKS = 40;

	private void watchFlight(LivingEntity t) {
		offGround = t == null || t != watched || t.onGround() || t.isInWater() || t.onClimbable() ? 0 : offGround + 1;
		watched = t;
	}

	/** Really flying (creative-style flight, an elytra, or staying up by a power), not on the way down from a blow. */
	protected boolean flying(LivingEntity t) {
		return t.isFallFlying() || t instanceof Player p && p.getAbilities().flying || t.isNoGravity() || t == watched && offGround > THROWN_TICKS;
	}

	/** The height {@code t} fights at: their own feet when flying, else the ground they will come down on. */
	protected double levelOf(LivingEntity t) {
		if (t.onGround() || t.isInWater()) {
			return t.getY();
		}
		double f = floor(t.getX(), t.getZ(), t.getY() + 0.1, flying(t) ? 1.2 : 16, true);
		return Double.isNaN(f) ? t.getY() : f;
	}

	private boolean fits(Vec3 at) {
		return level().noCollision(this, getDimensions(getPose()).makeBoundingBox(at).deflate(0.05));
	}

	/**
	 * Where to fight {@code t} from: {@code gap} blocks to the side it is already on (level: how high it is now doesn't count), its feet
	 * {@code lift} over the ground there. A wall there and it tries further round them; no room anywhere and it hangs right over them.
	 */
	protected Vec3 beside(LivingEntity t, double gap, double lift) {
		Vec3 out = position().subtract(t.position()).multiply(1, 0, 1);
		out = out.lengthSqr() < 1.0e-3 ? Vec3.directionFromRotation(0, getYRot()).scale(-1) : out;
		double a = Math.atan2(out.z, out.x) + Math.sin(tickCount * 0.05) * 0.4, level = levelOf(t);
		for (int i = 0; i < 8; i++) {
			double turn = a + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 4;
			double x = t.getX() + Math.cos(turn) * gap, z = t.getZ() + Math.sin(turn) * gap;
			double f = floor(x, z, level + 1.3, 2.6, !t.isInWater());
			Vec3 at = new Vec3(x, (Double.isNaN(f) ? level : f) + lift, z);
			if (fits(at) || lift > 0 && fits(at = at.add(0, -lift, 0))) {
				return lift <= 0 ? at.add(0, -0.08, 0) : at; // standing: its feet pressed to the ground
			}
		}
		return t.position().add(0, t.getBbHeight() + 0.1, 0);
	}

	/**
	 * {@code spot}, or a detour when blocks are in the way: over them (a step, a wall, a hill), and if there is a roof on top, by turns low
	 * along the ground (a doorway) and sideways. Down a hole it goes to the middle first.
	 */
	protected Vec3 aroundBlocks(LivingEntity t, Vec3 spot, double speed) {
		Vec3 flat = spot.subtract(position()).multiply(1, 0, 1);
		if (flat.lengthSqr() < 0.36 && Math.abs(spot.y - getY()) < 1.2) {
			climbT = aroundT = climbStuck = 0;
			return spot;
		}
		Vec3 way = route(t);
		if (way != null) {
			climbT = aroundT = climbStuck = 0;
			return way;
		}
		if (aroundT > 0) {
			aroundT--;
			return position().add(around.scale(3));
		}
		if (horizontalCollision) {
			climbT = 8;
		}
		if (climbT > 0) {
			climbT--;
			if (verticalCollision && !onGround() && ++climbStuck > 6) {
				climbStuck = climbT = 0;
				aroundT = 20;
				Vec3 d = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
				around = roofs++ % 2 == 0 ? new Vec3(d.x, -0.5, d.z) : random.nextBoolean() ? new Vec3(-d.z, 0, d.x) : new Vec3(d.z, 0, -d.x);
			}
			Vec3 on = flat.lengthSqr() < 1.0e-4 ? Vec3.ZERO : flat.normalize().scale(Math.min(1, flat.length()));
			return position().add(on).add(0, 2, 0);
		}
		if (onGround() && spot.y < getY() - 1.2) {
			return new Vec3(t.getX(), getY(), t.getZ()); // they are below the ledge it is on
		}
		return spot;
	}

	/** Finds the way when it can't see them or bumped into something (a roof, a doorway, a corner); only asked, never left to steer. */
	private net.minecraft.world.entity.ai.navigation.FlyingPathNavigation finder;
	private net.minecraft.world.level.pathfinder.Path route;
	private int routeNode, routeCd, bumped, routeStuck;
	private boolean routeWide;
	private int routeFails;
	/** Game time of the last long search by any of them: they are slow, so one a second for all of them together. */
	static long lastWide;
	private Vec3 routeFrom = Vec3.ZERO;

	/** The next point of the way round the blocks to {@code t}; null: the straight line is fine, or there is no way at all. */
	private Vec3 route(LivingEntity t) {
		bumped = horizontalCollision ? 30 : Math.max(0, bumped - 1);
		if (--routeCd <= 0) {
			// a way that gets it nowhere: back to plain climbing for a while
			routeStuck = route != null && routeFrom.distanceToSqr(position()) < 0.25 ? routeStuck + 1 : 0;
			routeFrom = position();
			route = null;
			routeCd = 10;
			if (routeStuck >= 3) {
				routeStuck = 0;
				routeCd = 60;
				routeWide = false;
			} else if (routeWide && Math.abs(level().getGameTime() - lastWide) < 20) {
				routeCd = 2 + random.nextInt(6); // another one is looking
			} else if (distanceToSqr(t) < 48 * 48 && (bumped > 0 || !hasLineOfSight(t))) {
				if (finder == null) {
					finder = new net.minecraft.world.entity.ai.navigation.FlyingPathNavigation(this, level());
					finder.setCanFloat(true);
				}
				if (routeWide) {
					lastWide = level().getGameTime();
				}
				finder.setMaxVisitedNodesMultiplier(routeWide ? 6 : 1);
				net.minecraft.world.level.pathfinder.Path found = finder.createPath(BlockPos.containing(t.getX(), levelOf(t) + 0.1, t.getZ()), 1);
				route = found != null && found.canReach() ? found : null;
				// not found: once more, looking further (down from a roof there is a lot of open air to search), then a rest, longer each time
				routeFails = route != null ? 0 : routeWide ? Math.min(4, routeFails + 1) : routeFails;
				routeCd = route != null ? 20 : routeWide ? 100 * routeFails : 1;
				routeWide = route == null && !routeWide;
				routeNode = 1;
			}
		}
		if (route == null) {
			return null;
		}
		while (routeNode < route.getNodeCount()) {
			Vec3 at = route.getEntityPosAtNode(this, routeNode).add(0, 0.05, 0);
			if (at.distanceToSqr(position()) > 0.2) {
				// slower than the ease would carry it past a corner
				Vec3 d = at.subtract(position());
				return d.lengthSqr() < 1 ? at.add(d.normalize().scale(0.3)) : at;
			}
			routeNode++;
		}
		route = null;
		return null;
	}

	/** On a way round blocks to somebody it can't see: it gets there first, instead of diving onto their roof. */
	protected boolean routing(LivingEntity t) {
		return route != null && !hasLineOfSight(t);
	}

	/** Named ones add their own moves here; true when one started. */
	protected boolean pickMove(LivingEntity t, double dist) {
		return false;
	}

	protected void pickBasic(LivingEntity t, double dist) {
		if (dist < 3.2) {
			int roll = random.nextInt(10);
			if (hammerCd <= 0 && airborne(t) && mayGoBig(t)) {
				start(Act.HAMMER);
				hammerCd = 140;
			} else if (grabCd <= 0 && roll < 2 && mayGrab(t) && mayGoBig(t)) {
				startGrab(random.nextFloat() < dragChance());
				grabCd = 160;
			} else if (clapCd <= 0 && roll < 4 && mayGoBig(t)) {
				start(Act.CLAP_WIND);
				clapCd = 180;
			} else if (comboCd <= 0) {
				start(Act.COMBO);
				comboCd = 30;
			}
		} else if (pickDash(t, dist)) {
			return;
		} else if (dist < 14 && dist > 4 && diveCd <= 0 && mayGoUp() && random.nextInt(30) == 0 && mayGoBig(t)) {
			start(Act.DIVE_RISE);
			diveCd = 220;
		} else if (dist < 8 && clapCd <= 0 && random.nextInt(40) == 0 && mayGoBig(t)) {
			start(Act.CLAP_WIND);
			clapCd = 180;
		}
	}

	protected void start(Act a) {
		act = a;
		actT = 0;
		if (a == Act.STAGGER) {
			endTurn(20);
		} else if (a != Act.SIDESTEP && turnOn == null && getTarget() != null) {
			beginTurn(getTarget()); // a move started from outside (the scout's opening, the other brother): it counts as attacking
		}
		if (a == Act.DIVE_RISE || a == Act.FLYBY) {
			goUp();
		}
	}

	/** v0.18.8: a grab; {@code drag} = the Grab and Drag along the ground instead of the throw. */
	protected void startGrab(boolean drag) {
		dragNext = drag;
		start(Act.GRAB);
	}

	/** v0.18.8: how often a grab becomes a Grab and Drag (soldiers 1 in 3). */
	protected float dragChance() {
		return 0.33f;
	}

	/** v0.18.8: whoever a move let go of is never left inside blocks: up to the first free spot (at most 6 blocks), if they're in one. */
	public static void unstick(LivingEntity e) {
		if (e == null || !e.isAlive() || e.level().noCollision(e, e.getBoundingBox().deflate(0.05))) {
			return;
		}
		for (int up = 1; up <= 6; up++) {
			Vec3 at = e.position().add(0, up, 0);
			if (e.level().noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(at).deflate(0.05))) {
				hold(e, at);
				return;
			}
		}
	}

	/** v0.18.8: {@code e} is in the air, three or more blocks clear of the ground under it. */
	protected boolean airborne(LivingEntity e) {
		return e != null && !e.onGround() && level().noCollision(e, e.getBoundingBox().expandTowards(0, -3, 0));
	}

	protected void endAct() {
		unstick(grabbed);
		if (aloft) {
			aloft = false;
			opening = OPENING;
			openingLate = 0;
		}
		if (inBigMove() && !kind().boss()) {
			turnT = Math.min(turnT, 0); // one big move a turn, then somebody else
		}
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
			case DRAG -> tickDrag();
			case HAMMER -> tickHammer(t);
			case STAGGER -> tickStagger();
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
		fly(beside(t, standOff() - 0.4, 0.15), cruiseSpeed() * 1.2, 0.4); // v0.18.11: no longer stuck to you, you can walk out of it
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
			if (t == null || distanceTo(t) > 3.0 || !mayGrab(t)) {
				endAct();
				return;
			}
			grabbed = t;
			setPoseId(POSE_GRAB);
			hitWith(t, punch() * 0.25f, 0, 0);
			if (dragNext) {
				dragNext = false;
				Vec3 f = Vec3.directionFromRotation(0, getYRot());
				dragDir = new Vec3(f.x, 0, f.z).normalize();
				act = Act.DRAG;
				actT = 0;
				playSound(SoundEvents.PHANTOM_SWOOP, 1.8f, 0.7f);
				return;
			}
		}
		if (grabbed == null || !grabbed.isAlive() || grabbed.distanceTo(this) > 6) {
			endAct();
			return;
		}
		if (actT < 24) {
			setDeltaMovement(new Vec3(0, 0.02, 0)); // off their feet, not off into the sky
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
		launch(g, 25);
		playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.5f, 0.6f);
	}

	/**
	 * Pins {@code e} at {@code at} (players are moved by a teleport packet so they can't walk out of it). v0.18.8: never into blocks --
	 * a spot inside terrain leaves them where they are.
	 */
	protected static void hold(LivingEntity e, Vec3 at) {
		if (!e.level().noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(at))) {
			e.setDeltaMovement(Vec3.ZERO);
			e.resetFallDistance();
			return;
		}
		if (e instanceof ServerPlayer sp) {
			sp.connection.teleport(at.x, at.y, at.z, sp.getYRot(), sp.getXRot());
		} else {
			e.teleportTo(at.x, at.y, at.z);
		}
		e.setDeltaMovement(Vec3.ZERO);
		e.resetFallDistance();
	}

	/** v0.18.8: {@code g} is flying away from a blow for up to {@code ticks}: a wall or the ground on the way is a crash. */
	protected void launch(LivingEntity g, int ticks) {
		thrown = g;
		thrownT = ticks;
		thrownSpeed = g.getDeltaMovement().length();
	}

	/**
	 * A thrown (or spiked) one that hits a wall or the ground at speed takes a second blow -- v0.18.8 "through the terrain": a burst
	 * of the hit block's own crack particles, dust, a boom and a camera shake. Nothing is broken.
	 */
	private void tickThrown() {
		if (thrown == null) {
			return;
		}
		if (--thrownT <= 0 || !thrown.isAlive()) {
			thrown = null;
			return;
		}
		boolean wall = thrown.horizontalCollision, ground = thrown.verticalCollision || thrown.onGround();
		if ((wall || ground) && thrownT < 23 && thrownSpeed > 0.6) {
			thrown.invulnerableTime = 0;
			thrown.hurt(damageSources().mobAttack(this), punch() * (ground && !wall ? 0.3f : 0.35f));
			crash(thrown, wall);
			thrown = null;
			return;
		}
		thrownSpeed = Math.max(thrownSpeed * 0.85, thrown.getDeltaMovement().length());
	}

	/** v0.18.8: the effects of {@code e} crashing into the terrain (a wall when {@code wall}, else the ground). No block is touched. */
	protected void crash(LivingEntity e, boolean wall) {
		if (!(level() instanceof ServerLevel sl)) {
			return;
		}
		unstick(e);
		BlockPos hit = wall ? BlockPos.containing(e.position().add(e.getDeltaMovement().multiply(1, 0, 1).normalize().scale(0.8)).add(0, 0.5, 0))
				: e.blockPosition().below();
		net.minecraft.world.level.block.state.BlockState st = sl.getBlockState(hit);
		if (st.isAir()) {
			st = sl.getBlockState(e.blockPosition().below());
		}
		if (!st.isAir()) {
			sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, st), e.getX(), e.getY() + 0.6, e.getZ(), 60, 0.7, 0.6, 0.7, 0.25);
			sl.playSound(null, e.getX(), e.getY(), e.getZ(), st.getSoundType().getBreakSound(), SoundSource.HOSTILE, 2f, 0.6f);
		}
		sl.sendParticles(ParticleTypes.EXPLOSION, e.getX(), e.getY() + 0.8, e.getZ(), 2, 0.3, 0.3, 0.3, 0);
		sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, e.getX(), e.getY() + 0.3, e.getZ(), 8, 0.6, 0.2, 0.6, 0.02);
		sl.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 1.2f);
		shake(sl, e.position(), 16, 0.6f, 12);
	}

	/** v0.18.8: a camera shake for every player within {@code r} of {@code at} (falling off with distance). */
	public static void shake(ServerLevel sl, Vec3 at, double r, float strength, int ticks) {
		for (ServerPlayer p : sl.players()) {
			double d = p.position().distanceTo(at);
			if (d < r) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p,
						new com.projecthero.mod.network.TitanShakePayload((float) (strength * (1 - d / r * 0.7)), ticks));
			}
		}
	}

	// ---------------------------------------------------------------- v0.18.8: the Grab and Drag, the Hammer Fist

	/**
	 * The Grab and Drag: holding the target in front, it drops to just above the ground and flies {@link #dragTicks} ticks along it,
	 * scraping them over the ground (the ground's own crack particles, a blow every 5 ticks), then throws. It never drags anyone
	 * through a solid block: anything in the way and it throws at once.
	 */
	private void tickDrag() {
		LivingEntity g = grabbed;
		if (g == null || !g.isAlive() || g.distanceTo(this) > 6) {
			endAct();
			return;
		}
		setPoseId(POSE_GRAB);
		Vec3 next = position().add(dragDir.scale(1.0));
		double ground = groundUnder(next.x, next.z);
		Vec3 self = new Vec3(next.x, Math.max(ground + 0.4, Math.min(getY(), ground + 1.2) - 0.4), next.z);
		if (actT < 4) {
			self = new Vec3(next.x, getY() + (ground + 0.6 - getY()) * 0.4, next.z);
		}
		Vec3 at = self.add(dragDir.scale(1.1)).add(0, -0.3, 0);
		boolean blocked = !level().noCollision(this, getBoundingBox().move(self.subtract(position())))
				|| !level().noCollision(g, g.getDimensions(g.getPose()).makeBoundingBox(at));
		if (blocked || actT >= dragTicks) {
			throwFromDrag(g);
			return;
		}
		setDeltaMovement(self.subtract(position()));
		hold(g, at);
		face(at.add(dragDir));
		if (level() instanceof ServerLevel sl) {
			net.minecraft.world.level.block.state.BlockState st = sl.getBlockState(BlockPos.containing(at.x, ground - 1, at.z));
			if (!st.isAir()) {
				sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, st), at.x, ground + 0.1, at.z, 14, 0.4, 0.1, 0.4, 0.15);
			}
			sl.sendParticles(ParticleTypes.CLOUD, at.x, ground + 0.2, at.z, 2, 0.3, 0.05, 0.3, 0.02);
			if (actT % 5 == 0) {
				g.invulnerableTime = 0;
				g.hurt(damageSources().mobAttack(this), punch() * 0.18f);
				shake(sl, at, 10, 0.3f, 6);
				sl.playSound(null, at.x, at.y, at.z, st.getSoundType().getBreakSound(), SoundSource.HOSTILE, 1.4f, 0.7f);
			}
		}
	}

	private void throwFromDrag(LivingEntity g) {
		g.invulnerableTime = 0;
		g.hurt(damageSources().mobAttack(this), punch() * 0.45f);
		g.setDeltaMovement(dragDir.scale(2.2).add(0, 0.5, 0));
		g.hurtMarked = true;
		launch(g, 25);
		playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.5f, 0.6f);
		act = Act.SLAM_REST;
		actT = 0;
		grabbed = null;
		setPoseId(POSE_THROW);
	}

	/** The Hammer Fist: over an airborne target, both fists down -- it is spiked into the ground (the landing is a crash). */
	private void tickHammer(LivingEntity t) {
		if (t == null) {
			endAct();
			return;
		}
		face(t.getEyePosition());
		if (actT < 7) {
			setPoseId(POSE_HAMMER);
			steer(t.position().add(0, t.getBbHeight() + 1.0, 0), speed() * 2.5, 0.6);
			return;
		}
		if (actT == 7) {
			setPoseId(POSE_DIVE);
			if (distanceTo(t) < 3.6) {
				t.invulnerableTime = 0;
				if (t.hurt(damageSources().mobAttack(this), punch() * 1.1f)) {
					t.setDeltaMovement(t.getDeltaMovement().multiply(0.2, 0, 0.2).add(0, -3.2, 0));
					t.hurtMarked = true;
					launch(t, 30);
					thrownSpeed = 3.2;
					playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2f, 0.5f);
					if (level() instanceof ServerLevel sl) {
						sl.sendParticles(ParticleTypes.FLASH, t.getX(), t.getY() + 1, t.getZ(), 1, 0, 0, 0, 0);
					}
				}
			}
		}
		setDeltaMovement(getDeltaMovement().scale(0.5));
		if (actT >= 14) {
			endAct();
		}
	}

	// ---------------------------------------------------------------- v0.18.8: the Clash

	/** Ticks a Viltrumite reels after a Clash, and the extra damage it takes meanwhile. */
	public static final int STAGGER_TICKS = 30;
	public static final float STAGGER_DAMAGE = 1.5f;

	/**
	 * v0.18.8: does {@code p} meet this one's incoming dash head on -- a powered player swinging at it in the last moment (within 3.5,
	 * looking at it) or flying straight at it fast (0.8 b/t or more)? Powerless players never clash: they can only run.
	 */
	protected boolean clashes(Player p) {
		if (!(p instanceof ServerPlayer sp) || !powered(sp) || distanceTo(p) > 3.5) {
			return false;
		}
		Vec3 toUs = position().add(0, 1.0, 0).subtract(p.getEyePosition()).normalize();
		if (p.swinging && p.swingTime <= 3 && p.getViewVector(1f).dot(toUs) > 0.7) {
			return true;
		}
		Vec3 moved = p.position().subtract(p.xo, p.yo, p.zo);
		return moved.length() > 0.8 && moved.normalize().dot(toUs) > 0.75;
	}

	/** The Clash: both thrown apart in a shockwave, no damage either way, and this one staggers. */
	protected void clash(Player p) {
		Vec3 apart = position().subtract(p.position()).normalize();
		setDeltaMovement(apart.scale(1.4).add(0, 0.2, 0));
		p.setDeltaMovement(apart.scale(-1.4).add(0, 0.3, 0));
		p.hurtMarked = true;
		if (level() instanceof ServerLevel sl) {
			Vec3 mid = position().add(p.position()).scale(0.5).add(0, 1.0, 0);
			sl.sendParticles(ParticleTypes.FLASH, mid.x, mid.y, mid.z, 1, 0, 0, 0, 0);
			sl.sendParticles(ParticleTypes.EXPLOSION, mid.x, mid.y, mid.z, 1, 0, 0, 0, 0);
			for (int i = 0; i < 28; i++) {
				double a = i * Math.PI * 2 / 28;
				Vec3 ring = new Vec3(Math.cos(a), 0, Math.sin(a));
				sl.sendParticles(ParticleTypes.CLOUD, mid.x + ring.x * 1.2, mid.y, mid.z + ring.z * 1.2, 0, ring.x, 0.02, ring.z, 0.6);
			}
			sl.playSound(null, mid.x, mid.y, mid.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.4f, 0.5f);
			sl.playSound(null, mid.x, mid.y, mid.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6f, 1.4f);
			shake(sl, mid, 20, 0.7f, 12);
		}
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.viltrumite.clash").withStyle(net.minecraft.ChatFormatting.GOLD), true);
		stagger();
	}

	/** Reels for {@link #STAGGER_TICKS}, taking {@link #STAGGER_DAMAGE}x damage. */
	public void stagger() {
		grabbed = null;
		start(Act.STAGGER);
		setPoseId(POSE_STAGGER);
	}

	public boolean staggered() {
		return act == Act.STAGGER;
	}

	private void tickStagger() {
		setPoseId(POSE_STAGGER);
		setDeltaMovement(getDeltaMovement().scale(0.8));
		if (level() instanceof ServerLevel sl && actT % 4 == 0) {
			sl.sendParticles(ParticleTypes.CRIT, getX(), getY() + 2.1, getZ(), 3, 0.3, 0.1, 0.3, 0.05);
		}
		if (actT >= STAGGER_TICKS) {
			endAct();
		}
	}

	/**
	 * v0.18.8: a player with a real power -- any Hero-Tier power, mutation or Symbiote, or a suit of the mod's (Iron Man, power armour:
	 * anything from this mod in the chest slot). Everyone else hits a Viltrumite for {@link #POWERLESS_DAMAGE} of the damage.
	 */
	public static boolean powered(ServerPlayer p) {
		if (HeroTiers.hasAnyPower(p)) {
			return true;
		}
		net.minecraft.world.item.ItemStack chest = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
		return !chest.isEmpty() && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(chest.getItem()).getNamespace().equals(com.projecthero.mod.ProjectHeroMod.MOD_ID);
	}

	/** What a powerless player's blows are worth against a Viltrumite. */
	public static final float POWERLESS_DAMAGE = 0.25f;
	/**
	 * v0.18.11 (user: "Yes, extra damage"): Viltrumite weapons are the best way to fight them. A blow struck with one ignores what makes a
	 * powerless player's weapon weak here ({@link #POWERLESS_DAMAGE}) and lands for this much: soldiers, and the named ones.
	 */
	public static final float PLATING_DAMAGE = 1.5f, PLATING_DAMAGE_NAMED = 1.25f;

	/** What a blow is multiplied by: by who struck it, and with what. */
	protected float blowFactor(DamageSource source) {
		if (com.projecthero.mod.viltrumite.gear.ViltrumiteWeaponItem.struck(source)) {
			return kind().boss() ? PLATING_DAMAGE_NAMED : PLATING_DAMAGE;
		}
		return source.getEntity() instanceof ServerPlayer sp && !powered(sp) ? POWERLESS_DAMAGE : 1f; // v0.18.8: without a power, run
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
		if (dist > 5 && dist < 14 && dashStrikeCd <= 0 && random.nextInt(15) == 0 && mayGoBig(t)) {
			windUp(Act.DASH_STRIKE);
			return true;
		}
		if (dist > 7 && dist < 20 && flybyCd <= 0 && mayGoUp() && random.nextInt(25) == 0 && mayGoBig(t)) {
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
		if (verticalCollision && dashDir.y < 0) {
			dashDir = dashDir.multiply(1, 0, 1).normalize(); // along the ground, not into it
		}
		setDeltaMovement(dashDir.scale(DASH_SPEED));
		dashTrail();
		if (t instanceof Player p && clashes(p)) {
			clash(p);
			return;
		}
		if (t != null && distanceTo(t) < 2.2) {
			hitWith(t, punch() * 1.25f, 1.4, 0.35);
			setDeltaMovement(dashDir.scale(0.2));
			endAct();
			setPoseId(POSE_PUNCH_R);
			return;
		}
		if (actT >= 12 || horizontalCollision) {
			setDeltaMovement(getDeltaMovement().scale(0.3));
			endAct();
		}
	}

	private void tickFlyby(LivingEntity t) {
		setPoseId(POSE_FLY);
		if (act == Act.FLYBY) {
			setDeltaMovement(dashDir.scale(DASH_SPEED));
			dashTrail();
			if (!dashHit && t instanceof Player p && clashes(p)) {
				clash(p);
				return;
			}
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
		fly(beside(t, standOff(), 0.3), chaseSpeed(), 0.25);
		if (actT >= 12) {
			endAct();
		}
	}

	/**
	 * The Sidestep: when the target points a beam at it (60% of the time) or swings at it (within 6, looking at it; v0.18.11: 35%, or your
	 * sword would hit air all fight), it dodges sideways, at most once every {@link #SIDESTEP_CD} ticks. True when it dodged.
	 */
	protected boolean watchForAttack(LivingEntity t) {
		if (sidestepCd > 0 || act != Act.NONE || t == null) {
			return false;
		}
		boolean threatened = false, beam = false;
		if (t instanceof Player p && p.swinging && p.swingTime <= 1 && distanceTo(p) < 6) {
			Vec3 to = position().add(0, 1.0, 0).subtract(p.getEyePosition()).normalize();
			threatened = p.getViewVector(1f).dot(to) > 0.8;
		}
		if (BeamClash.aimedAt(t, this, 2)) {
			threatened = beam = true;
		}
		if (!threatened) {
			return false;
		}
		if (random.nextFloat() > (beam ? 0.6f : 0.35f)) {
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
		setDeltaMovement(dashDir.scale(actT <= 4 ? 0.8 : 0.3)); // about 4 blocks: one step and you can swing again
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
		if ((frozenT > 0 || leaving) && !source.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) {
			return false; // a cutscene: untouchable
		}
		amount *= blowFactor(source);
		if (act == Act.STAGGER) {
			amount *= STAGGER_DAMAGE;
		}
		beforeBlow = getHealth();
		boolean hurt = super.hurt(source, amount);
		if (hurt) {
			lastHurtTick = tickCount;
			countBlow(source);
			if (source.getEntity() instanceof LivingEntity attacker && validTarget(attacker)) {
				threat.record(source, amount); // damage is threat; acquire() switches when someone clearly out-threatens the target
				if (getTarget() == null) {
					threat.applyNow();
				}
			}
		}
		return hurt;
	}

	private void countBlow(DamageSource source) {
		if (beforeBlow >= 0) {
			credit(source.getEntity(), beforeBlow - Math.max(0, getHealth()));
			beforeBlow = -1;
		}
	}

	/** v0.18.11: {@code who} took {@code health} off it. */
	protected void credit(Entity who, float health) {
		if (who instanceof Player p && health > 0) {
			dealt.merge(p.getUUID(), health, Float::sum);
		}
	}

	/** The players who dealt at least {@code share} of its max health. */
	public java.util.Set<UUID> damagers(float share) {
		java.util.Set<UUID> out = new java.util.LinkedHashSet<>();
		dealt.forEach((u, d) -> {
			if (d >= getMaxHealth() * share) {
				out.add(u);
			}
		});
		return out;
	}

	/** v0.18.11: an outpost keeps sending soldiers, but only the first ones carry Plating. */
	@Override
	protected void dropFromLootTable(DamageSource source, boolean byPlayer) {
		if (!byPlayer || !(level() instanceof ServerLevel sl) || ViltrumRewards.crewDrops(sl, outpost)) {
			super.dropFromLootTable(source, byPlayer);
		}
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

	/** Goes up when {@link ViltrumKind}'s health, damage or armour changes: attributes are saved with the mob, so one from an older save is refreshed. */
	private static final int NUMBERS = 3;

	/** What its max health should be (Thragg's grows with the fighters he was scaled for). */
	protected double savedMaxHealth(CompoundTag tag) {
		return kind().health;
	}

	/** One saved with older numbers gets today's: no armour, this kind's damage and max health, the same share of health left. */
	private void refreshNumbers(CompoundTag tag) {
		if (tag.getInt("Numbers") >= NUMBERS) {
			return;
		}
		float share = Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f);
		getAttribute(Attributes.ARMOR).setBaseValue(0);
		getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(kind().punch);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(savedMaxHealth(tag));
		setHealth(getMaxHealth() * share);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Numbers", NUMBERS);
		tag.putInt("Variant", variant());
		if (leaving) {
			tag.putBoolean("Leaving", true);
		}
		tag.putBoolean("FaceMixed", faceMixed);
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
		refreshNumbers(tag);
		leaving = tag.getBoolean("Leaving");
		fromSave = true;
		setVariant(tag.getInt("Variant"));
		faceMixed = tag.getBoolean("FaceMixed");
		home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
		if (tag.contains("Patrol")) {
			patrolRadius = tag.getInt("Patrol");
		}
		outpost = tag.hasUUID("Outpost") ? tag.getUUID("Outpost") : null;
	}

	@Override
	public void die(DamageSource source) {
		countBlow(source);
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
		endTurn(0);
	}

	/** Test hooks (v0.18.8). */
	public void dragForTest(LivingEntity e) {
		dragNext = true;
		start(Act.GRAB);
		face(e.getEyePosition());
	}

	public void clashForTest(Player p) {
		clash(p);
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
