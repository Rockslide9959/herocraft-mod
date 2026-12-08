package com.projecthero.mod.space.eclipsetoad;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.allmight.AllMightShockwave;
import com.projecthero.mod.entity.BigHitboxes;
import com.projecthero.mod.event.EventBossBar;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.mob.HollowEntity;
import com.projecthero.mod.space.mob.SpaceMobs;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.18.2: <b>THE ECLIPSE TOAD, Eater of the Moon</b>, the boss under the Maw: 33 blocks wide, 19 tall with its mouth open (model,
 * clips and sounds: {@code scratchpad/eclipse_toad_v0182_*.js}).
 *
 * <p>The Bone Horn, blown at the bottom of the Maw, wakes a fresh one ({@link EclipseToads#hornBlown}); it is never saved. With nobody
 * to fight it sinks back into the floor, and the next one wakes at full health.
 *
 * <p>It moves itself (no pathfinder, no physics): it heaves along the floor in time with its crawl, and the client plants its feet
 * ({@code EclipseToadIk}). Every attack is an {@link Act} whose ticks match its clip. {@link EclipseToadPart}s follow the posed body
 * ({@link ToadPose}) and are what gets hit; its own box is a smaller one inside the trunk. Phases: 1 bite, swat, slam, inhale, tongue, hop; 2 adds the dive, the high leap and the
 * Hollow; in 3 the inhale and the tongue swallow you ({@link ToadStomach}). An explosion in the open mouth chokes and stuns it.
 */
public class EclipseToadEntity extends Monster implements GeoEntity, BigHitboxes.Big {
	public static final float WIDTH = 13f, HEIGHT = 12f;
	/** 4.7 model units to a block. */
	public static final float MODEL_SCALE = 16f / 4.7f;
	/** How far from home its middle goes (the Maw's floor is 43 across from the middle, and it is 16 to the side). */
	public static final double ROAM = 28;
	public static final String HOLLOW_TAG = "projecthero_toad_hollow";
	private static final ParticleOptions EMBER = new DustParticleOptions(new Vector3f(1f, 0.62f, 0.16f), 2.4f);
	private static final int MUSIC_TICKS = 3540; // "Creator" runs 176.4 s
	/** Ticks the controller blends into a clip before it plays: every act counts from minus this, so its moments match the clip's. */
	static final int BLEND = 4;

	/** What it is doing; {@code ticks} is how long its clip (or the whole move) lasts. */
	public enum Act {
		NONE(0), WAKE(214), ROAR(64), BITE(44), SLAM(70), SWAT_R(40), SWAT_L(40), INHALE(0), CHOMP(34), STUN(0), STUN_END(24), TONGUE(0), GULP(50), SPIT(48), LEAP(0), LAND(46), DIVE(0),
		BURST(60), SINK(60), DEATH(190);

		final int ticks;

		Act(int ticks) {
			this.ticks = ticks;
		}
	}

	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(EclipseToadEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(EclipseToadEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> HIDDEN = SynchedEntityData.defineId(EclipseToadEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> CRAWLING = SynchedEntityData.defineId(EclipseToadEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> FULL = SynchedEntityData.defineId(EclipseToadEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> PULLING = SynchedEntityData.defineId(EclipseToadEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(EclipseToadEntity.class, EntityDataSerializers.INT);
	/** The end of its tongue, from {@link #mouth()} (zero = in its mouth). */
	private static final EntityDataAccessor<Vector3f> TONGUE = SynchedEntityData.defineId(EclipseToadEntity.class, EntityDataSerializers.VECTOR3);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	/** Its hit-boxes: the body's, then the tongue's while that is out. */
	private final List<EclipseToadPart> parts = new ArrayList<>();
	/** Server: the pose the clients are drawing. */
	private ToadPose pose;
	/** The middle of its trunk, from its feet. */
	private Vec3 core;
	private final BossThreat threat = new BossThreat(this).filter(this::inArena).holdWhile(() -> act() != Act.NONE);
	private final ToadStomach stomach = new ToadStomach(this);
	private final Set<UUID> fighters = new LinkedHashSet<>();
	private final Map<UUID, Integer> musicAt = new HashMap<>();
	private final Map<Act, Integer> ready = new EnumMap<>(Act.class);
	private final List<Wave> waves = new ArrayList<>();
	private EventBossBar bossBar;
	private BlockPos home;
	private int t, gap = 30, heave, lead, noTarget, hollowReady, crowd = 1, stun;
	private Act last = Act.NONE;
	private Vec3 spot, from, tongueDir;
	private double tongueLength, air;
	private LivingEntity caught;
	private boolean high, tongueBack, spitNext;
	private float acted;
	/** This tick's attacks, so that one blast reaching ten of its boxes is one hit. */
	private final Map<Blow, Map<Entity, Integer>> blows = new HashMap<>();
	private long blowTick;
	/** Client: ticks of inhaling so far. */
	private int pullTicks;

	private record Blow(Entity by, Entity direct, Holder<DamageType> type) {
	}

	private static final class Wave {
		final Vec3 centre;
		double radius = 9;
		final Set<Integer> hit = new HashSet<>();

		Wave(Vec3 centre) {
			this.centre = centre;
		}
	}

	public EclipseToadEntity(EntityType<? extends EclipseToadEntity> type, Level level) {
		super(type, level);
		xpReward = 0;
		noPhysics = true;
		noCulling = true;
		setNoGravity(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		EclipseToadConfig.Stats s = EclipseToadConfig.stats();
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, s.health).add(Attributes.ARMOR, s.armor).add(Attributes.ARMOR_TOUGHNESS, s.armorToughness)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ATTACK_DAMAGE, EclipseToadConfig.attacks().bite).add(Attributes.FOLLOW_RANGE, 64);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(ACT, 0);
		b.define(PHASE, 1);
		b.define(HIDDEN, false);
		b.define(CRAWLING, false);
		b.define(FULL, false);
		b.define(PULLING, false);
		b.define(TARGET, -1);
		b.define(TONGUE, new Vector3f());
	}

	// ---------------------------------------------------------------- state

	public Act act() {
		return Act.values()[Math.floorMod(entityData.get(ACT), Act.values().length)];
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	/** Under the ground (the dive): nothing to see or hit. */
	public boolean hiding() {
		return entityData.get(HIDDEN);
	}

	public boolean crawling() {
		return entityData.get(CRAWLING);
	}

	/** Somebody is in its stomach. */
	public boolean full() {
		return entityData.get(FULL);
	}

	public boolean pulling() {
		return entityData.get(PULLING);
	}

	/** Who its eyes follow (client too), or null. */
	public Entity watching() {
		return level().getEntity(entityData.get(TARGET));
	}

	/** The end of its tongue in the world, or null while it is in its mouth. */
	public Vec3 tongueTip() {
		Vector3f v = entityData.get(TONGUE);
		return v.lengthSquared() < 1e-4 ? null : mouth().add(v.x, v.y, v.z);
	}

	public ToadStomach stomach() {
		return stomach;
	}

	public BossThreat threat() {
		return threat;
	}

	public Set<UUID> fighters() {
		return fighters;
	}

	public BlockPos home() {
		return home == null ? blockPosition() : home;
	}

	public void setHome(BlockPos pos) {
		home = pos.immutable();
	}

	public Vec3 facing() {
		float yaw = getYRot() * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
	}

	/** A spot given in blocks to its right, up and forward. */
	public Vec3 local(double right, double up, double forward) {
		Vec3 f = facing();
		return new Vec3(getX() + f.x * forward - f.z * right, getY() + up, getZ() + f.z * forward + f.x * right);
	}

	/** (right, up, forward) of a spot in the world. */
	public Vec3 toLocal(Vec3 p) {
		Vec3 f = facing(), d = p.subtract(position());
		return new Vec3(-d.x * f.z + d.z * f.x, d.y, d.x * f.x + d.z * f.z);
	}

	public Vec3 mouth() {
		return local(0, 6, 8);
	}

	/** Is its mouth wide open right now (server)? */
	public boolean mouthOpen() {
		return switch (act()) {
			case INHALE -> t > 18;
			case ROAR -> t >= 20 && t <= 50;
			case TONGUE -> t > 20;
			case BITE -> t > 8 && t < 19;
			case WAKE, DEATH, SINK, DIVE, LEAP, LAND, NONE, STUN -> false;
			default -> false;
		};
	}

	/** The first solid floor under (or a little over) this spot, near its home's height. */
	public double ground(double x, double z) {
		int top = home().getY() + 12;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(Mth.floor(x), top, Mth.floor(z));
		for (int y = top; y > home().getY() - 14; y--) {
			BlockState s = level().getBlockState(m.setY(y));
			var shape = s.getCollisionShape(level(), m);
			if (!shape.isEmpty() && !s.is(EclipseToads.FLESH) && level().getBlockState(m.setY(y + 1)).getCollisionShape(level(), m).isEmpty()) {
				return y + Math.min(1, shape.max(net.minecraft.core.Direction.Axis.Y));
			}
		}
		return home().getY();
	}

	private Vec3 onFloor(Vec3 p, double reach) {
		Vec3 c = home().getBottomCenter(), d = p.subtract(c).multiply(1, 0, 1);
		Vec3 at = d.length() > reach ? c.add(d.normalize().scale(reach)) : new Vec3(p.x, c.y, p.z);
		return new Vec3(at.x, ground(at.x, at.z), at.z);
	}

	private void start(Act a) {
		entityData.set(ACT, a.ordinal());
		entityData.set(CRAWLING, false);
		entityData.set(PULLING, false);
		if (a != Act.TONGUE) {
			letGo();
		}
		t = a == Act.NONE || a == Act.LAND ? 0 : -BLEND;
		acted = 0;
		String clip = switch (a) {
			case INHALE -> "inhale";
			case TONGUE -> "tongue";
			case STUN -> "stun";
			case LEAP -> "leap";
			case NONE, LAND -> null; // leap() starts the landing's clip before it touches down
			default -> a.name().toLowerCase(java.util.Locale.ROOT);
		};
		if (clip != null) {
			play(clip);
		}
	}

	/** Plays a clip for the clients and for the hit-boxes. */
	private void play(String clip) {
		triggerAnim("action", clip);
		switch (clip) {
			case "inhale" -> pose().play("inhale_start", "inhale_loop");
			case "tongue" -> pose().play("tongue_ready", "tongue_hold");
			case "stun" -> pose().play("gag", "stun_loop");
			case "leap" -> pose().play("leap_ready", "leap_air");
			case "leap_fall" -> pose().play("leap_fall", "leap_fall");
			default -> pose().play(clip, null);
		}
	}

	private void end() {
		Act a = act();
		if (a != Act.NONE && a != Act.ROAR) {
			last = a;
		}
		start(Act.NONE);
		stopTriggeredAnim("action", null);
		gap = phase() >= 3 ? 8 + random.nextInt(8) : 16 + random.nextInt(14);
	}

	private void letGo() {
		caught = null;
		tongueDir = null;
		tongueBack = false;
		tongueLength = 0;
		entityData.set(TONGUE, new Vector3f());
	}

	private boolean isReady(Act a) {
		return ready.getOrDefault(a, 0) <= tickCount;
	}

	private void cool(Act a, int ticks) {
		ready.put(a, tickCount + (int) (phase() >= 3 ? ticks * EclipseToadConfig.stats().frenzyCooldown : ticks));
	}

	/** Grounded and able to be interrupted. */
	private boolean steady() {
		return switch (act()) {
			case WAKE, DIVE, LEAP, LAND, BURST, SINK, DEATH, STUN, SPIT -> false;
			default -> true;
		};
	}

	// ---------------------------------------------------------------- vanilla knobs

	@Override
	protected void registerGoals() {
	}

	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
			}
		};
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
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
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		return false;
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	@Override
	public boolean addEffect(MobEffectInstance effect, Entity source) {
		return false;
	}

	@Override
	public void travel(Vec3 input) {
		setDeltaMovement(Vec3.ZERO);
	}

	@Override
	public boolean isPickable() {
		return !hiding() && super.isPickable();
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 200 * 200;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return pillar().inflate(14, 10, 14);
	}

	/** The middle of its body, whatever its pose: nobody stands in here. */
	private AABB pillar() {
		return getDimensions(getPose()).makeBoundingBox(position());
	}

	/** A box inside the trunk, wherever the pose puts that: the parts around it are what people hit. */
	@Override
	protected AABB makeBoundingBox() {
		Vec3 c = position().add(core == null ? new Vec3(0, 6, 0) : core);
		return new AABB(c, c).inflate(4, 3.5, 4);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return EclipseToads.HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return null;
	}

	@Override
	protected float getSoundVolume() {
		return 2.5f;
	}

	@Override
	public void playHurtSound(DamageSource source) {
		if (random.nextInt(3) == 0) {
			super.playHurtSound(source);
		}
	}

	/** It comes out of the ground somewhere else: no gliding there. */
	@Override
	public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
		if (distanceToSqr(x, y, z) > 12 * 12) {
			moveTo(x, y, z, yRot, xRot);
			yBodyRotO = yBodyRot = yRot;
		}
		super.lerpTo(x, y, z, yRot, xRot, steps);
	}

	boolean owns(EclipseToadPart part) {
		return parts.contains(part);
	}

	private ToadPose pose() {
		return pose == null ? pose = new ToadPose(this) : pose;
	}

	/** Puts its hit-boxes where its body is, and makes (or remakes) any that are missing. */
	private void fit(ServerLevel server) {
		core = pose().core();
		setBoundingBox(makeBoundingBox());
		List<AABB> want = new ArrayList<>();
		for (int i = 0; i < ToadPose.boxes(); i++) {
			want.add(pose().box(i));
		}
		Vec3 tip = tongueTip();
		if (tip != null) {
			// the same rope the client draws
			Vec3 root = position().add(facing().scale(2)).add(0, 5.2, 0), along = tip.subtract(root);
			int n = Mth.clamp(Mth.ceil(along.length() / 4), 1, 14);
			for (int i = 0; i < n; i++) {
				want.add(new AABB(root.add(along.scale(i / (double) n)), root.add(along.scale((i + 1.0) / n))).inflate(Mth.lerp((i + 0.5) / n, 1.4, i == n - 1 ? 1 : 0.7)));
			}
		}
		for (int i = 0; i < want.size(); i++) {
			if (i == parts.size() || parts.get(i).isRemoved() || !parts.get(i).isAlive()) {
				EclipseToadPart p = new EclipseToadPart(this, want.get(i));
				p.invulnerableTime = invulnerableTime;
				if (i == parts.size()) {
					parts.add(p);
				} else {
					parts.set(i, p).discard();
				}
				server.addFreshEntity(p);
			} else {
				parts.get(i).fit(want.get(i));
			}
		}
		while (parts.size() > want.size()) {
			parts.removeLast().discard();
		}
	}

	/** For the tests and the film: hold this moment of a clip, hit-boxes and all. */
	public void hold(ServerLevel server, String clip, float share) {
		pose().set(clip, ToadPose.length(clip) * share);
		fit(server);
	}

	public static Set<String> clips() {
		return ToadPose.names();
	}

	public Map<String, List<Vec3>> skin() {
		return pose().skin();
	}

	public List<EclipseToadPart> parts() {
		return List.copyOf(parts);
	}

	// ---------------------------------------------------------------- being hit

	/** A hit on one of its parts. */
	boolean hurtPart(EclipseToadPart part, DamageSource source, float amount) {
		return hit(part, source, amount);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? super.hurt(source, amount) : hit(this, source, amount);
	}

	/**
	 * Is this the same attack reaching yet another of its boxes? An area attack hits every box once, so only a box hit more often than
	 * any other so far this tick is a new hit.
	 */
	private boolean again(Entity box, DamageSource source) {
		if (blowTick != level().getGameTime()) {
			blowTick = level().getGameTime();
			blows.clear();
		}
		Map<Entity, Integer> seen = blows.computeIfAbsent(new Blow(source.getEntity(), source.getDirectEntity(), source.typeHolder()), k -> new HashMap<>());
		int most = seen.values().stream().mapToInt(i -> i).max().orElse(0);
		return seen.merge(box, 1, Integer::sum) <= most;
	}

	private boolean hit(Entity box, DamageSource source, float amount) {
		Act a = act();
		if (level().isClientSide || hiding() || a == Act.WAKE || a == Act.SINK || a == Act.DEATH || source.getEntity() == this) {
			return false;
		}
		Entity by = source.getEntity(), direct = source.getDirectEntity();
		if (by == null && direct == null) {
			return false; // falling, lava, suffocating: not for something this size
		}
		boolean again = again(box, source);
		int keep = invulnerableTime;
		if (again) {
			if (source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
				return false;
			}
			for (EclipseToadPart p : parts) {
				keep = Math.max(keep, p.invulnerableTime);
			}
			invulnerableTime = 20; // vanilla's rule for a second hit: only what is stronger than the first counts
		} else {
			// an attack that clears the hurt time of what it hit (the mod's rapid ones do, before or after) clears the whole toad's
			for (EclipseToadPart p : parts) {
				if (p.invulnerableTime < invulnerableTime - 2) {
					invulnerableTime = p.invulnerableTime;
				}
			}
		}
		if (by instanceof LivingEntity l && !inArena(l) && !stomach.holds(l)) {
			amount *= (float) EclipseToadConfig.stats().outsideDamage;
		}
		Vec3 at = direct != null ? direct.position() : source.getSourcePosition();
		if (mouthOpen() && at != null && a != Act.TONGUE) {
			if (source.is(DamageTypeTags.IS_EXPLOSION) && inMouth(at, 7)) {
				choke();
			} else if (direct instanceof Projectile && inMouth(at, 5)) {
				amount *= 1.75f;
			}
		}
		if (a == Act.STUN) {
			amount *= 1.3f;
		}
		boolean done = super.hurt(source, amount);
		if (again) {
			invulnerableTime = keep;
		}
		for (EclipseToadPart p : parts) {
			p.invulnerableTime = invulnerableTime;
		}
		return done;
	}

	/** Is this spot in its mouth (or within {@code slack} blocks of it)? */
	public boolean inMouth(Vec3 p, double slack) {
		Vec3 l = toLocal(p);
		return Math.abs(l.x) < 7.5 + slack * 0.4 && l.y > 0.5 - slack * 0.3 && l.y < 13 + slack * 0.4 && l.z > 1 && l.z < 11 + slack;
	}

	@Override
	protected void actuallyHurt(DamageSource source, float amount) {
		float before = getHealth();
		super.actuallyHurt(source, amount);
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		EclipseToadConfig.Stats s = EclipseToadConfig.stats();
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && phase() < 3) {
			float floor = (float) (getMaxHealth() * (phase() == 1 ? s.phase2At : s.phase3At));
			if (getHealth() < floor) {
				setHealth(floor); // every phase gets played
			}
		}
		float done = before - getHealth();
		threat.record(source, amount);
		if (source.getEntity() instanceof ServerPlayer p) {
			fighters.add(p.getUUID());
		}
		acted += done;
		EclipseToadConfig.Attacks c = EclipseToadConfig.attacks();
		if (act() == Act.INHALE && mouthOpen() && acted >= c.gagDamage) {
			choke();
		} else if (act() == Act.TONGUE && caught != null && acted >= c.tongueBreakDamage) {
			server.playSound(null, caught, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 2, 0.6f);
			caught = null;
			tongueBack = true;
		}
	}

	/** Something blew up in its throat: it gags, then sits there stunned. */
	public void choke() {
		if (!(level() instanceof ServerLevel server) || !steady()) {
			return;
		}
		Vec3 m = mouth();
		server.sendParticles(ParticleTypes.EXPLOSION, m.x, m.y, m.z, 8, 3, 2, 3, 0);
		server.sendParticles(ParticleTypes.LARGE_SMOKE, m.x, m.y, m.z, 50, 3, 2, 3, 0.08);
		server.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4, 0.6f);
		sound(EclipseToads.SPIT, 4, 0.8f);
		stun(EclipseToadConfig.attacks().stunTicks);
		cool(Act.INHALE, EclipseToadConfig.attacks().inhaleCooldown);
	}

	private void stun(int ticks) {
		start(Act.STUN);
		stun = 34 + ticks;
	}

	/** Its heart gave out: it takes the damage and throws up everyone inside. */
	void heartBurst(DamageSource source) {
		if (!(level() instanceof ServerLevel server) || act() == Act.DEATH) {
			return;
		}
		sound(EclipseToads.ROAR, 5, 1.2f);
		if (source.getEntity() instanceof ServerPlayer p) {
			threat.record(source, 60);
			fighters.add(p.getUUID());
		}
		stomach.heartGone();
		spitNext = true;
		if (steady()) {
			start(Act.SPIT);
		}
		float cost = (float) (getMaxHealth() * EclipseToadConfig.swallow().burstDamage);
		if (getHealth() - cost <= 0) {
			setHealth(0);
			die(source);
		} else {
			setHealth(getHealth() - cost);
		}
		updateBar(server);
	}

	// ---------------------------------------------------------------- tick

	@Override
	public void tick() {
		super.tick();
		yBodyRot = yHeadRot = getYRot();
		if (level().isClientSide) {
			pullTicks = pulling() ? pullTicks + 1 : 0;
			if (pulling()) {
				for (Player p : level().players()) {
					if (p.isLocalPlayer() && !p.getAbilities().invulnerable && !p.isSpectator()) {
						pull(p, pullTicks);
					}
				}
			}
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(level() instanceof ServerLevel server) || isRemoved() || isNoAi()) {
			return;
		}
		if (home == null) {
			home = blockPosition();
		}
		t++;
		LivingEntity target = act() == Act.DEATH || act() == Act.SINK ? null : acquire(server);
		entityData.set(TARGET, target == null ? -1 : target.getId());
		stomach.tick(server);
		entityData.set(FULL, stomach.occupied());
		switch (act()) {
			case NONE -> idle(server, target);
			case WAKE -> wake(server);
			case ROAR -> roar(server);
			case BITE -> bite(server, target);
			case SLAM -> slam(server, target);
			case SWAT_R, SWAT_L -> swat(server);
			case INHALE -> inhale(server, target);
			case CHOMP -> finish();
			case STUN -> {
				if (t % 12 == 0) {
					Vec3 m = local(0, 14, 5);
					server.sendParticles(ParticleTypes.CRIT, m.x, m.y, m.z, 10, 4, 0.6, 3, 0.1);
				}
				if (t >= stun) {
					start(Act.STUN_END);
				}
			}
			case STUN_END -> finish();
			case TONGUE -> tongue(server, target);
			case GULP -> {
				if (t == 8) {
					sound(EclipseToads.GULP, 4, 1);
				}
				finish();
			}
			case SPIT -> spit(server);
			case LEAP -> leap(server, target);
			case LAND -> land(server);
			case DIVE -> dive(server, target);
			case BURST -> burst(server);
			case SINK -> {
				if (t % 4 == 0) {
					dirt(server, position(), 60, 11);
				}
				if (t >= Act.SINK.ticks) {
					discard();
				}
			}
			case DEATH -> death(server);
		}
		if (isRemoved()) {
			return;
		}
		if (act() == Act.NONE) {
			pose().rest(crawling() ? "crawl" : full() ? "queasy" : "idle");
		}
		pose().tick();
		fit(server);
		ripple(server);
		if (act() != Act.WAKE && act() != Act.SINK && act() != Act.DEATH) {
			phases(server);
			updateBar(server);
			music(server);
			if (tickCount % 20 == 0) {
				scale(server);
			}
			if (!hiding() && act() != Act.LEAP) {
				shoulderOut(server);
			}
		}
	}

	private void finish() {
		if (t >= act().ticks) {
			end();
		}
	}

	/** In the fight: near enough to its home, not too high over it, and not in its stomach. */
	public boolean inArena(LivingEntity e) {
		if (e.level() != level() || stomach.holds(e)) {
			return false;
		}
		EclipseToadConfig.Stats s = EclipseToadConfig.stats();
		Vec3 d = e.position().subtract(home().getBottomCenter());
		return d.horizontalDistance() <= s.arenaRadius && d.y > -14 && d.y < s.arenaHeight;
	}

	private LivingEntity acquire(ServerLevel server) {
		threat.tick();
		LivingEntity e = getTarget();
		if (e != null && (!BossTargets.isVictim(this, e) || !inArena(e))) {
			setTarget(e = null);
		}
		if (e == null) {
			double best = Double.MAX_VALUE;
			for (ServerPlayer p : server.players()) {
				if (BossTargets.isVictim(this, p) && inArena(p) && p.distanceToSqr(this) < best) {
					best = p.distanceToSqr(this);
					e = p;
				}
			}
			setTarget(e);
		}
		return e;
	}

	private void idle(ServerLevel server, LivingEntity target) {
		if (spitNext) {
			start(Act.SPIT);
			return;
		}
		if (tickCount % 130 == 0) {
			sound(EclipseToads.CROAK, 3, 0.9f + random.nextFloat() * 0.15f);
		}
		if (target == null) {
			entityData.set(CRAWLING, false);
			heave = 0;
			noTarget = stomach.occupied() ? 0 : noTarget + 1;
			if (noTarget > EclipseToadConfig.stats().resetTicks) {
				sink(server);
			}
			return;
		}
		noTarget = 0;
		Vec3 l = toLocal(target.position());
		double dist = l.horizontalDistance();
		if (--gap <= 0 && heave == 0) {
			Act pick = choose(server, target, l, dist);
			if (pick != Act.NONE) {
				begin(pick, target);
				return;
			}
		}
		crawl(server, target, dist);
	}

	private Act choose(ServerLevel server, LivingEntity target, Vec3 l, double dist) {
		EclipseToadConfig.Attacks c = EclipseToadConfig.attacks();
		if (phase() >= 2 && hollowReady <= tickCount && hollows(server).size() < c.hollowCap) {
			return Act.ROAR;
		}
		double angle = Math.toDegrees(Math.atan2(l.x, l.z));
		boolean up = l.y > 9;
		if (up) {
			return isReady(Act.TONGUE) && dist < c.tongueRange && Math.abs(angle) < 70 ? Act.TONGUE : phase() >= 2 && isReady(Act.INHALE) && Math.abs(angle) < 50 ? Act.INHALE : Act.NONE;
		}
		List<Act> can = new ArrayList<>();
		if (dist < 18 && Math.abs(angle) < 38 && l.z > 4) {
			add(can, Act.BITE, 4);
		}
		if (dist < 20 && Math.abs(angle) >= 38 && Math.abs(angle) < 130) {
			add(can, angle > 0 ? Act.SWAT_R : Act.SWAT_L, 5);
		}
		if (dist < 22) {
			add(can, Act.SLAM, Math.abs(angle) > 130 ? 5 : 2);
		}
		if (dist > 13 && dist < c.inhaleRange && Math.abs(angle) < 45) {
			add(can, Act.INHALE, 3);
		}
		if (dist > 16 && dist < c.tongueRange && Math.abs(angle) < 45) {
			add(can, Act.TONGUE, 3);
		}
		if (dist > 18 || phase() >= 2) {
			add(can, Act.LEAP, dist > 24 ? 3 : 1);
		}
		if (phase() >= 2) {
			add(can, Act.DIVE, 2);
		}
		return can.isEmpty() ? Act.NONE : can.get(random.nextInt(can.size()));
	}

	private void add(List<Act> can, Act a, int weight) {
		if (isReady(a)) {
			for (int i = 0; i < (a == last ? Math.max(1, weight / 3) : weight); i++) {
				can.add(a);
			}
		}
	}

	private void begin(Act a, LivingEntity target) {
		EclipseToadConfig.Attacks c = EclipseToadConfig.attacks();
		start(a);
		switch (a) {
			case BITE -> cool(a, c.biteCooldown);
			case SWAT_R, SWAT_L -> {
				cool(Act.SWAT_R, c.swatCooldown);
				cool(Act.SWAT_L, c.swatCooldown);
			}
			case SLAM -> cool(a, c.slamCooldown);
			case INHALE -> cool(a, c.inhaleCooldown);
			case TONGUE -> {
				letGo();
				cool(a, target != null && target.getY() > getY() + 9 ? c.tongueCooldown / 3 : c.tongueCooldown);
			}
			case LEAP -> {
				high = phase() >= 2;
				from = position();
				spot = null;
				cool(a, c.hopCooldown);
			}
			case DIVE -> {
				spot = null;
				cool(a, c.diveCooldown);
			}
			default -> {
			}
		}
	}

	/** For the op command and the tests: start this attack now. */
	public void force(Act a) {
		entityData.set(HIDDEN, false);
		gap = 60;
		begin(a, getTarget());
	}

	// ---------------------------------------------------------------- moving

	private void turn(Vec3 at, float max) {
		double dx = at.x - getX(), dz = at.z - getZ();
		if (dx * dx + dz * dz > 4) {
			setYRot(Mth.approachDegrees(getYRot(), (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90, max));
		}
	}

	/** One heave a second, with the push of the crawl clip: ticks 0-12 of every 20. */
	private void crawl(ServerLevel server, LivingEntity target, double dist) {
		Vec3 l = toLocal(target.position());
		double angle = Math.abs(Math.toDegrees(Math.atan2(l.x, l.z)));
		if (heave == 0 && dist < 14 && angle < 25) {
			entityData.set(CRAWLING, false);
			return;
		}
		if (!crawling()) {
			entityData.set(CRAWLING, true);
			lead = BLEND;
		}
		if (lead-- > 0) {
			return;
		}
		int k = heave;
		heave = (heave + 1) % 20;
		if (k < 12) {
			double push = Math.sin(Math.PI * (k + 0.5) / 12) / 7.64; // sums to one
			turn(target.position(), (float) (push * 34));
			double step = EclipseToadConfig.stats().stride * (phase() >= 3 ? 1.3 : 1) * push * Mth.clamp((dist - 11) / 5, 0, 1) * (angle > 70 ? 0.2 : 1);
			place(position().add(facing().scale(step)));
		}
		if (k == 12) {
			server.playSound(null, getX(), getY(), getZ(), EclipseToads.STEP, SoundSource.HOSTILE, 3, 0.9f + random.nextFloat() * 0.2f);
			AllMightShockwave.shake(server, position(), 0.25f, 5);
			dirt(server, local(11, 0, 4), 12, 2);
			dirt(server, local(-11, 0, 4), 12, 2);
		}
	}

	/** Moves along the floor, inside its part of the arena. */
	private void place(Vec3 p) {
		Vec3 c = home().getBottomCenter(), d = p.subtract(c).multiply(1, 0, 1);
		if (d.length() > ROAM) {
			d = d.normalize().scale(ROAM);
		}
		double x = c.x + d.x, z = c.z + d.z;
		setPos(x, getY() + Mth.clamp(ground(x, z) - getY(), -0.35, 0.35), z);
	}

	/** Nobody stands inside it: whoever is in its middle is eased out. */
	private void shoulderOut(ServerLevel server) {
		for (ServerPlayer p : server.players()) {
			if (p == caught || p.isSpectator() || p.getAbilities().invulnerable || !pillar().deflate(1.5, 1, 1.5).intersects(p.getBoundingBox())) {
				continue;
			}
			Vec3 out = p.position().subtract(position()).multiply(1, 0, 1);
			out = out.lengthSqr() < 0.01 ? facing() : out.normalize();
			p.setDeltaMovement(out.x * 0.55, 0.12, out.z * 0.55);
			p.hurtMarked = true;
		}
	}

	// ---------------------------------------------------------------- attacks

	private boolean strike(LivingEntity v, float damage) {
		if (v instanceof ServerPlayer p) {
			fighters.add(p.getUUID());
			damage = Math.min(damage, p.getMaxHealth() * EclipseToadConfig.attacks().maxHitFraction);
		}
		return v.hurt(damageSources().mobAttack(this), damage);
	}

	private static void shove(LivingEntity v, double x, double y, double z) {
		v.setDeltaMovement(x, y, z);
		v.hurtMarked = true;
	}

	private List<LivingEntity> victims(ServerLevel server, Vec3 at, double radius, double height) {
		return server.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius, height, radius),
				v -> BossTargets.isVictim(this, v) && !stomach.holds(v) && v.position().subtract(at).horizontalDistance() <= radius + v.getBbWidth() * 0.5);
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		Vec3 m = mouth();
		level().playSound(null, m.x, m.y, m.z, s, SoundSource.HOSTILE, volume, pitch);
	}

	private void far(ServerLevel server, ParticleOptions p, Vec3 at, int n, double dx, double dy, double dz, double speed) {
		for (ServerPlayer who : server.players()) {
			server.sendParticles(who, p, true, at.x, at.y, at.z, n, dx, dy, dz, speed);
		}
	}

	private BlockParticleOption dirt() {
		BlockState s = level().getBlockState(BlockPos.containing(getX(), ground(getX(), getZ()) - 0.5, getZ()));
		return new BlockParticleOption(ParticleTypes.BLOCK, s.isAir() ? Blocks.DEEPSLATE.defaultBlockState() : s);
	}

	private void dirt(ServerLevel server, Vec3 at, int n, double spread) {
		far(server, dirt(), at.add(0, 0.3, 0), n, spread, 0.25, spread, 0.25);
		far(server, ParticleTypes.POOF, at.add(0, 0.4, 0), Math.max(2, n / 4), spread, 0.2, spread, 0.05); // smoke is lit, so it can't be seen down here
	}

	/** Lumps of the floor thrown up by an impact: falling blocks that break when they land and never place or drop anything. */
	private void rocks(ServerLevel server, Vec3 at, int n, double radius) {
		for (int i = 0; i < n; i++) {
			double a = random.nextDouble() * Math.PI * 2, r = radius * (0.5 + random.nextDouble() * 0.6), x = at.x + Math.cos(a) * r, z = at.z + Math.sin(a) * r, y = ground(x, z);
			BlockState s = server.getBlockState(BlockPos.containing(x, y - 0.5, z));
			FallingBlockEntity rock = s.isAir() || s.hasBlockEntity() ? null : EntityType.FALLING_BLOCK.create(server);
			if (rock == null) {
				continue;
			}
			CompoundTag tag = new CompoundTag();
			tag.put("BlockState", NbtUtils.writeBlockState(s.is(SpaceBlocks.SHADOW_ROCK) || s.is(SpaceBlocks.POLISHED_SHADOW_ROCK) || s.is(SpaceBlocks.SHADOW_ROCK_BRICKS)
					? SpaceBlocks.MOON_ROCK.defaultBlockState() : s)); // the pale rock under the floor: the dark one reads as a hole
			tag.putInt("Time", 1);
			tag.putBoolean("DropItem", false);
			tag.putBoolean("CancelDrop", true);
			rock.load(tag);
			rock.setUUID(UUID.randomUUID());
			rock.moveTo(x, y + 0.3, z);
			rock.setStartPos(BlockPos.containing(x, y, z));
			double out = 0.12 + random.nextDouble() * 0.22;
			rock.setDeltaMovement(Math.cos(a) * out, 0.2 + random.nextDouble() * 0.3, Math.sin(a) * out);
			server.addFreshEntity(rock);
		}
	}

	private void ring(ServerLevel server, ParticleOptions p, Vec3 at, double radius, int n) {
		double off = random.nextDouble() * Math.PI;
		for (int i = 0; i < n; i++) {
			double a = off + Math.PI * 2 * i / n, x = at.x + Math.cos(a) * radius, z = at.z + Math.sin(a) * radius;
			far(server, p, new Vec3(x, at.y + 0.25, z), 1, 0.1, 0.05, 0.1, 0);
		}
	}

	private void wake(ServerLevel server) {
		Vec3 floor = home().getBottomCenter();
		if (t == 1) {
			sound(EclipseToads.WAKE, 6, 1);
		}
		if (t < 70 && t % 3 == 0) {
			dirt(server, floor, 24 + t / 2, 10);
		}
		if (t == 2 || t == 24 || t == 46) {
			AllMightShockwave.shake(server, floor, 0.5f + t / 60f, 24);
		}
		if (t == 10) {
			tell(server, "entity.projecthero.eclipse_toad.stirs", ChatFormatting.GRAY);
		}
		if (t == 123 || t == 137) {
			dirt(server, local(t == 123 ? 13 : -13, 0, 5), 60, 3);
			sound(EclipseToads.STEP, 5, 0.8f);
			AllMightShockwave.shake(server, floor, 0.8f, 10);
		}
		if (t == 158) {
			dirt(server, floor, 140, 11);
			rocks(server, floor, 18, 13);
		}
		if (t == 172) {
			sound(EclipseToads.ROAR, 7, 0.9f);
			AllMightShockwave.shake(server, floor, 1.4f, 40);
			for (ServerPlayer p : server.players()) {
				if (inArena(p)) {
					p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(8, 50, 20));
					p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.translatable("entity.projecthero.eclipse_toad.title").withStyle(ChatFormatting.GRAY)));
					p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.translatable("entity.projecthero.eclipse_toad").withStyle(ChatFormatting.GOLD)));
				}
			}
		}
		if (t < 160) {
			// off its back before it stands up
			for (LivingEntity v : victims(server, position(), 12, 8)) {
				Vec3 out = v.position().subtract(position()).multiply(1, 0, 1);
				out = out.lengthSqr() < 0.01 ? facing() : out.normalize();
				if (t % 5 == 0) {
					shove(v, out.x * 0.6, 0.2, out.z * 0.6);
				}
			}
		}
		if (t >= Act.WAKE.ticks) {
			end();
			gap = 10;
		}
	}

	private void roar(ServerLevel server) {
		if (t == 20) {
			sound(EclipseToads.ROAR, 6, phase() >= 3 ? 0.85f : 1);
			AllMightShockwave.shake(server, position(), 1.1f, 28);
		}
		if (t == 34 && phase() >= 2) {
			callHollow(server);
		}
		finish();
	}

	private List<HollowEntity> hollows(ServerLevel server) {
		return server.getEntitiesOfClass(HollowEntity.class, new AABB(home()).inflate(90), h -> h.isAlive() && h.getTags().contains(HOLLOW_TAG));
	}

	/** Hollow climb out of the walls: a ray from the middle finds the wall. */
	private void callHollow(ServerLevel server) {
		EclipseToadConfig.Attacks c = EclipseToadConfig.attacks();
		cool(Act.ROAR, 0);
		hollowReady = tickCount + c.hollowCooldown;
		int n = Math.min(c.hollowCap - hollows(server).size(), c.hollowPerWave + crowd - 1);
		Vec3 mid = home().getBottomCenter().add(0, 3, 0);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * (i + random.nextDouble() * 0.6) / n;
			Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
			HitResult wall = server.clip(new ClipContext(mid, mid.add(dir.scale(56)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			Vec3 at = mid.add(dir.scale(Math.max(6, wall.getLocation().distanceTo(mid) - 1.6)));
			HollowEntity h = SpaceMobs.HOLLOW.create(server);
			if (h == null) {
				continue;
			}
			h.moveTo(at.x, ground(at.x, at.z), at.z, random.nextFloat() * 360, 0);
			h.finalizeSpawn(server, server.getCurrentDifficultyAt(h.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
			h.addTag(HOLLOW_TAG);
			server.addFreshEntity(h);
			dirt(server, at, 30, 1);
			server.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 2, 0.6f);
		}
		if (getTarget() instanceof Player p) {
			HollowEntity.noise(server, p.position(), p, 64); // they are blind: its roar points them at someone
		}
	}

	private void bite(ServerLevel server, LivingEntity target) {
		if (t < 12 && target != null) {
			turn(target.position(), 4);
		}
		if (t == 8) {
			sound(EclipseToads.CROAK, 3, 1.25f);
		}
		if (t == 19) {
			snap(server, EclipseToadConfig.attacks().bite, 18);
		}
		finish();
	}

	/** The jaws shut on everyone in front of them. */
	private void snap(ServerLevel server, float damage, double reach) {
		sound(EclipseToads.BITE, 4, 0.95f + random.nextFloat() * 0.1f);
		AllMightShockwave.shake(server, mouth(), 0.6f, 8);
		for (LivingEntity v : inFront(server, reach)) {
			if (strike(v, damage)) {
				Vec3 f = facing();
				shove(v, f.x * 1.1, 0.45, f.z * 1.1);
			}
		}
	}

	private List<LivingEntity> inFront(ServerLevel server, double reach) {
		return victims(server, position(), reach + 4, 16).stream().filter(v -> {
			Vec3 l = toLocal(v.position());
			return l.z > 2 && l.z < reach && Math.abs(l.x) < 8.5 && l.y > -2.5 && l.y < 13;
		}).toList();
	}

	private void swat(ServerLevel server) {
		if (t == 18) {
			double side = act() == Act.SWAT_R ? 1 : -1;
			Vec3 hand = local(side * 14, 0, 5);
			dirt(server, hand, 50, 4);
			rocks(server, hand, 4, 4);
			server.playSound(null, hand.x, hand.y, hand.z, EclipseToads.STEP, SoundSource.HOSTILE, 4, 1.15f);
			AllMightShockwave.shake(server, hand, 0.5f, 7);
			for (LivingEntity v : victims(server, position(), 24, 9)) {
				Vec3 l = toLocal(v.position());
				if (l.x * side > 3 && l.x * side < 21 && l.z > -8 && l.z < 15 && l.y > -2.5 && l.y < 8 && strike(v, EclipseToadConfig.attacks().swat)) {
					Vec3 out = v.position().subtract(position()).multiply(1, 0, 1).normalize();
					shove(v, out.x * 1.3, 0.5, out.z * 1.3);
				}
			}
		}
		finish();
	}

	private void slam(ServerLevel server, LivingEntity target) {
		if (t < 16 && target != null) {
			turn(target.position(), 2.5f);
		}
		if (t == 12) {
			sound(EclipseToads.CROAK, 4, 0.75f);
		}
		if (t == 32) {
			crash(server, local(0, 0, 5), 11, EclipseToadConfig.attacks().slam);
		}
		finish();
	}

	/** All its weight comes down at once, and a ring of broken ground runs out from it. */
	private void crash(ServerLevel server, Vec3 at, double radius, float damage) {
		at = new Vec3(at.x, ground(at.x, at.z), at.z);
		server.playSound(null, at.x, at.y, at.z, EclipseToads.SLAM, SoundSource.HOSTILE, 7, 0.95f + random.nextFloat() * 0.1f);
		AllMightShockwave.shake(server, at, 1.7f, 18);
		dirt(server, at, 220, radius * 0.6);
		rocks(server, at, 18, radius);
		ring(server, ParticleTypes.EXPLOSION, at.add(0, 0.6, 0), radius * 0.9, 16);
		for (int i = 0; i < 40; i++) {
			double a = Math.PI * 2 * i / 40;
			for (double s = 0.5; s < 1.3; s += 0.35) {
				far(server, ParticleTypes.CLOUD, at.add(Math.cos(a) * radius * 0.8, 0.5, Math.sin(a) * radius * 0.8), 0, Math.cos(a), 0.12 + 0.1 * s, Math.sin(a), s);
			}
		}
		for (LivingEntity v : victims(server, at, radius, 6)) {
			if (strike(v, damage)) {
				Vec3 out = v.position().subtract(at).multiply(1, 0, 1);
				out = out.lengthSqr() < 0.01 ? facing() : out.normalize();
				shove(v, out.x * 0.9, 0.7, out.z * 0.9);
			}
		}
		Wave w = new Wave(at);
		w.radius = radius;
		waves.add(w);
	}

	private void ripple(ServerLevel server) {
		EclipseToadConfig.Attacks c = EclipseToadConfig.attacks();
		BlockParticleOption dirt = waves.isEmpty() ? null : dirt();
		for (var it = waves.iterator(); it.hasNext();) {
			Wave w = it.next();
			w.radius += 0.95;
			if (w.radius > c.shockwaveRadius || act() == Act.DEATH) {
				it.remove();
				continue;
			}
			int n = (int) (w.radius * 3);
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n, x = w.centre.x + Math.cos(a) * w.radius, z = w.centre.z + Math.sin(a) * w.radius;
				far(server, dirt, new Vec3(x, w.centre.y + 0.4, z), 3, 0.2, 0.3, 0.2, 0.2);
			}
			for (LivingEntity v : victims(server, w.centre, w.radius + 2, 5)) {
				if (!w.hit.contains(v.getId()) && waveHits(w.centre, w.radius, v.position(), ground(v.getX(), v.getZ())) && strike(v, c.shockwave)) {
					w.hit.add(v.getId());
					Vec3 out = v.position().subtract(w.centre).multiply(1, 0, 1).normalize();
					shove(v, out.x * 0.8, 0.4, out.z * 0.8);
				}
			}
		}
	}

	/** Pure: the ring only catches feet within a block of the floor, so it can be jumped. */
	public static boolean waveHits(Vec3 centre, double radius, Vec3 feet, double floor) {
		double d = feet.subtract(centre).horizontalDistance();
		return feet.y - floor < 1.0 && d > radius - 1.6 && d < radius + 0.7;
	}

	// ---------------------------------------------------------------- inhale

	/** Draws something in front of it towards its mouth; stronger the longer it breathes in. Runs on the client for its own player. */
	private void pull(Entity e, int ticks) {
		EclipseToadConfig.Attacks c = EclipseToadConfig.attacks();
		Vec3 l = toLocal(e.position()), to = local(0, 9, 7).subtract(e.position());
		double dist = to.length();
		if (dist > c.inhaleRange + 4 || l.z < 2 || Math.abs(l.x) > 8 + l.z * 1.2 || l.y > 34) {
			return;
		}
		double grow = Math.min(1, ticks / (double) c.inhaleTicks), s = (0.035 + 0.1 * grow) * (1.15 - 0.6 * dist / c.inhaleRange);
		Vec3 dir = to.normalize(), v = e.getDeltaMovement();
		if (l.z < 19 && grow > 0.35) {
			// the last stretch: off your feet, over the teeth and in
			double fast = 0.25 + 0.35 * grow;
			e.setDeltaMovement(v.lerp(dist < 2 ? Vec3.ZERO : new Vec3(dir.x * fast * (l.y < 7 && l.z < 15 ? 0.15 : 1), l.y < 8 ? 0.55 : dir.y * fast, dir.z * fast * (l.y < 7 && l.z < 15 ? 0.15 : 1)), 0.35));
			e.fallDistance = 0;
			return;
		}
		if (v.dot(dir) < 0.95) {
			e.setDeltaMovement(v.add(dir.x * s, dir.y * s * 0.7, dir.z * s));
		}
	}

	private void inhale(ServerLevel server, LivingEntity target) {
		EclipseToadConfig.Attacks c = EclipseToadConfig.attacks();
		int k = t - 24;
		if (target != null) {
			turn(target.position(), k < 0 ? 3 : 1.1f);
		}
		if (t == 10) {
			sound(EclipseToads.INHALE, 6, 1);
		}
		if (k < 0) {
			return;
		}
		entityData.set(PULLING, true);
		Vec3 m = mouth();
		for (int i = 0; i < 14; i++) {
			Vec3 p = local((random.nextDouble() - 0.5) * 34, random.nextDouble() * 12, 14 + random.nextDouble() * 22), d = m.subtract(p).normalize();
			far(server, i % 2 == 0 ? ParticleTypes.CLOUD : ParticleTypes.POOF, p, 0, d.x, d.y, d.z, 1.1);
		}
		for (Entity e : server.getEntities(this, new AABB(m, m).inflate(c.inhaleRange), x -> !(x instanceof Player) && !(x instanceof EclipseToadPart)
				&& (x instanceof ItemEntity || x instanceof PrimedTnt || x instanceof Projectile || x instanceof HollowEntity || BossTargets.isVictim(this, x)))) {
			if (e instanceof PrimedTnt || e instanceof AbstractHurtingProjectile || e instanceof FireworkRocketEntity) {
				if (inMouth(e.position(), 0.5)) {
					if (e instanceof PrimedTnt tnt && tnt.getOwner() instanceof ServerPlayer p) {
						fighters.add(p.getUUID());
					}
					e.discard();
					choke();
					return;
				}
			}
			pull(e, k);
		}
		if (k >= c.inhaleTicks) {
			List<LivingEntity> near = inFront(server, 17);
			start(Act.CHOMP);
			if (phase() >= 3 && !stomach.occupied() && near.stream().anyMatch(v -> v instanceof ServerPlayer)) {
				sound(EclipseToads.BITE, 4, 0.9f);
				start(Act.GULP);
				int n = 0;
				for (LivingEntity v : near) {
					if (v instanceof ServerPlayer p && n++ < 4) {
						stomach.swallow(server, p);
					}
				}
			} else {
				snap(server, c.bite, 17);
			}
		}
	}

	// ---------------------------------------------------------------- tongue

	private void tongue(ServerLevel server, LivingEntity target) {
		EclipseToadConfig.Attacks c = EclipseToadConfig.attacks();
		Vec3 m = mouth();
		if (t < 17 && target != null) {
			turn(target.position(), 5);
			tongueDir = target.getBoundingBox().getCenter().subtract(m).normalize(); // locked from here: it can be side-stepped
		}
		if (t < 22) {
			return;
		}
		if (t == 22) {
			sound(EclipseToads.TONGUE, 5, 1);
			tongueDir = tongueDir == null ? facing() : tongueDir;
		}
		if (caught != null) {
			Vec3 tip = m.add(tongueDir.scale(tongueLength)), at = caught.getBoundingBox().getCenter();
			if (!BossTargets.isVictim(this, caught) || caught.level() != level() || at.distanceTo(tip) > 9 || t > 140) {
				caught = null; // they got away (teleport, stuck behind something)
				tongueBack = true;
			} else {
				tongueDir = at.subtract(m).normalize();
				tongueLength = Math.max(0, Math.min(tongueLength, at.distanceTo(m) + 1) - 0.95);
				Vec3 d = m.add(tongueDir.scale(tongueLength)).subtract(at);
				shove(caught, d.x, d.y, d.z);
				caught.fallDistance = 0;
				if (tongueLength < 4) {
					LivingEntity v = caught;
					if (phase() >= 3 && !stomach.occupied() && v instanceof ServerPlayer p) {
						start(Act.GULP);
						stomach.swallow(server, p);
					} else {
						start(Act.CHOMP);
						sound(EclipseToads.BITE, 4, 1.05f);
						strike(v, c.tongue);
						Vec3 f = facing();
						shove(v, f.x * 1.4, 0.5, f.z * 1.4);
					}
					return;
				}
			}
		} else if (tongueBack) {
			tongueLength -= 4;
			if (tongueLength <= 0) {
				start(Act.CHOMP);
				return;
			}
		} else {
			double next = tongueLength + 2.8;
			Vec3 a = m.add(tongueDir.scale(Math.max(0, tongueLength - 1))), b = m.add(tongueDir.scale(next));
			HitResult wall = server.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			for (LivingEntity v : server.getEntitiesOfClass(LivingEntity.class, new AABB(a, wall.getLocation()).inflate(2), v -> BossTargets.isVictim(this, v) && !stomach.holds(v))) {
				if (v.getBoundingBox().inflate(1.1).clip(a, wall.getLocation()).isPresent() || v.getBoundingBox().inflate(1.1).contains(a)) {
					caught = v;
					next = v.getBoundingBox().getCenter().distanceTo(m);
					acted = 0;
					strike(v, 4);
					server.playSound(null, v, SoundEvents.SLIME_ATTACK, SoundSource.HOSTILE, 3, 0.5f);
					if (v instanceof Player p) {
						p.stopFallFlying();
						p.displayClientMessage(Component.translatable("entity.projecthero.eclipse_toad.tongue").withStyle(ChatFormatting.GOLD), true);
					}
					break;
				}
			}
			tongueLength = next;
			if (caught == null && (wall.getType() != HitResult.Type.MISS || next > c.tongueRange)) {
				tongueLength = Math.min(next, wall.getLocation().distanceTo(m));
				tongueBack = true;
			}
		}
		entityData.set(TONGUE, tongueDir.scale(Math.max(0.1, tongueLength)).toVector3f());
	}

	/** Everyone in the stomach goes out through the mouth on the clip's 18th tick. */
	private void spit(ServerLevel server) {
		if (t == 1) {
			spitNext = true;
			sound(EclipseToads.CROAK, 4, 0.7f);
		}
		if (t == 18) {
			spitNext = false;
			sound(EclipseToads.SPIT, 6, 1);
			Vec3 f = facing(), m = local(0, 5, 11);
			for (int i = 0; i < 60; i++) {
				far(server, i % 2 == 0 ? ParticleTypes.ITEM_SLIME : ParticleTypes.SPIT, m, 0, f.x + random.nextGaussian() * 0.3, 0.25 + random.nextGaussian() * 0.2, f.z + random.nextGaussian() * 0.3, 0.9);
			}
			stomach.empty(server);
		}
		if (t >= Act.SPIT.ticks) {
			if (stomach.burst()) {
				stomach.clearBurst();
				stun(60);
			} else {
				end();
			}
		}
	}

	/** Its stomach wants rid of them (heart burst or time up). */
	void spitOut() {
		if (!spitNext) {
			spitNext = true;
			if (steady()) {
				start(Act.SPIT);
			}
		}
	}

	// ---------------------------------------------------------------- leap and dive

	private void leap(ServerLevel server, LivingEntity target) {
		int up = high ? 18 : 14, hang = high ? 26 : 0, down = high ? 11 : 14, k = t - 24;
		if (k < 0) {
			if (target != null) {
				turn(target.position(), 4);
			}
			if (t == 14) {
				sound(EclipseToads.CROAK, 4, 0.65f);
			}
			return;
		}
		if (k == 0) {
			from = position();
			air = high ? 52 : 15;
			spot = onFloor(target == null ? position() : target.position(), ROAM);
			dirt(server, position(), 160, 9);
			server.playSound(null, getX(), getY(), getZ(), EclipseToads.SLAM, SoundSource.HOSTILE, 4, 1.35f);
			AllMightShockwave.shake(server, position(), 0.9f, 12);
		}
		if (high && k < up + hang - 14 && target != null) {
			spot = onFloor(target.position(), ROAM); // over you until a moment before it drops
		}
		if (high ? k > up : k > 0) {
			double close = Mth.clamp((up + hang + down - k) / (double) (hang + down), 0, 1);
			if (k % 2 == 0) {
				ring(server, dirt(), spot, 10, 26);
				ring(server, EMBER, spot, 1 + 9 * close, 18);
			}
		}
		if (k <= up) {
			double f = k / (double) up, rise = high ? f * (2 - f) : Math.sin(f * Math.PI / 2);
			double along = high ? 0 : 0.5 * f;
			setPos(Mth.lerp(along, from.x, spot.x), from.y + air * rise, Mth.lerp(along, from.z, spot.z));
		} else if (k <= up + hang) {
			Vec3 over = position().lerp(new Vec3(spot.x, from.y + air, spot.z), 0.3);
			setPos(over);
			from = new Vec3(over.x, from.y, over.z);
		} else {
			int d = k - up - hang;
			if (d == 1) {
				play("leap_fall");
			}
			double f = Math.min(1, d / (double) down), fall = f * f;
			double along = high ? f : 0.5 + 0.5 * f;
			setPos(Mth.lerp(along, from.x, spot.x), Mth.lerp(fall, from.y + air, spot.y), Mth.lerp(along, from.z, spot.z));
			if (d == down - 5) {
				play("land");
			}
			if (d >= down) {
				setPos(spot);
				start(Act.LAND);
			}
		}
	}

	private void land(ServerLevel server) {
		if (t == 2) {
			crash(server, position(), 11, EclipseToadConfig.attacks().crush);
		}
		finish();
	}

	private void dive(ServerLevel server, LivingEntity target) {
		int under = t - 40;
		if (t == 6) {
			sound(EclipseToads.CROAK, 4, 0.7f);
		}
		if (under < 0) {
			if (t > 10 && t % 3 == 0) {
				dirt(server, position(), 70, 10);
				AllMightShockwave.shake(server, position(), 0.4f, 5);
			}
			return;
		}
		if (under == 0) {
			entityData.set(HIDDEN, true);
			from = position();
			setPos(getX(), home().getY() - 24, getZ());
		}
		if (under < 46) {
			if (target != null) {
				Vec3 to = onFloor(target.position(), ROAM), d = to.subtract(from).multiply(1, 0, 1);
				from = d.length() < 0.8 ? to : from.add(d.normalize().scale(0.8));
				from = new Vec3(from.x, ground(from.x, from.z), from.z);
			}
			dirt(server, from, 22, 2.4);
			if (under % 8 == 0) {
				server.playSound(null, from.x, from.y, from.z, EclipseToads.STEP, SoundSource.HOSTILE, 3, 0.6f);
				AllMightShockwave.shake(server, from, 0.35f, 8);
			}
			return;
		}
		// the ground cracks in a ring where it will come up: get off it
		if (under % 2 == 0) {
			ring(server, dirt(), from, 10, 30);
			ring(server, EMBER, from, 10.0 * (72 - under) / 26, 18);
			dirt(server, from, 16, 5);
		}
		if (under == 46) {
			server.playSound(null, from.x, from.y, from.z, EclipseToads.CROAK, SoundSource.HOSTILE, 5, 0.55f);
			AllMightShockwave.shake(server, from, 0.8f, 26);
		}
		if (under >= 72) {
			float yaw = target == null || target.position().subtract(from).horizontalDistance() < 7 ? getYRot() : (float) (Mth.atan2(target.getZ() - from.z, target.getX() - from.x) * Mth.RAD_TO_DEG) - 90;
			moveTo(from.x, from.y, from.z, yaw, 0);
			entityData.set(HIDDEN, false);
			start(Act.BURST);
		}
	}

	private void burst(ServerLevel server) {
		if (t == 3) {
			dirt(server, position(), 300, 8);
			rocks(server, position(), 24, 11);
			ring(server, ParticleTypes.EXPLOSION, position().add(0, 0.6, 0), 10, 16);
			server.playSound(null, getX(), getY(), getZ(), EclipseToads.SLAM, SoundSource.HOSTILE, 7, 1.1f);
			AllMightShockwave.shake(server, position(), 1.8f, 16);
			for (LivingEntity v : victims(server, position(), 10, 10)) {
				if (strike(v, EclipseToadConfig.attacks().crush)) {
					Vec3 out = v.position().subtract(position()).multiply(1, 0, 1);
					out = out.lengthSqr() < 0.01 ? facing() : out.normalize();
					shove(v, out.x * 1.0, 0.95, out.z * 1.0);
				}
			}
		}
		if (t == 9) {
			sound(EclipseToads.BITE, 4, 0.9f);
		}
		if (t == 17) {
			dirt(server, position(), 120, 11);
			sound(EclipseToads.STEP, 5, 0.8f);
			AllMightShockwave.shake(server, position(), 0.8f, 8);
		}
		finish();
	}

	// ---------------------------------------------------------------- phases, bar, music

	public static int phaseFor(float fraction) {
		EclipseToadConfig.Stats s = EclipseToadConfig.stats();
		return fraction <= (float) s.phase3At + 1e-4f ? 3 : fraction <= (float) s.phase2At + 1e-4f ? 2 : 1;
	}

	private void phases(ServerLevel server) {
		int want = Math.min(phase() + 1, phaseFor(getHealth() / getMaxHealth()));
		if (want > phase() && steady() && !spitNext) {
			entityData.set(PHASE, want);
			tell(server, "entity.projecthero.eclipse_toad.phase" + want, ChatFormatting.GOLD);
			hollowReady = 0;
			ready.clear();
			start(Act.ROAR);
		}
	}

	/** {@code /pheclipse phase}: straight to this phase, at the health it starts at. */
	public void forcePhase(int phase) {
		EclipseToadConfig.Stats s = EclipseToadConfig.stats();
		setHealth((float) (getMaxHealth() * (phase <= 1 ? 1 : phase == 2 ? s.phase2At : s.phase3At)));
		entityData.set(PHASE, Mth.clamp(phase - 1, 1, 3));
	}

	/** More fighters, more health; it never shrinks again during the fight. */
	private void scale(ServerLevel server) {
		int n = 0;
		for (ServerPlayer p : server.players()) {
			if (BossTargets.isVictim(this, p) && (inArena(p) || stomach.holds(p))) {
				n++;
			}
		}
		EclipseToadConfig.Stats s = EclipseToadConfig.stats();
		crowd = Math.max(crowd, Math.min(8, n));
		double want = s.health * (1 + s.healthPerPlayer * (crowd - 1));
		var max = getAttribute(Attributes.MAX_HEALTH);
		if (max != null && want > max.getBaseValue() + 0.5) {
			float fraction = getHealth() / getMaxHealth();
			max.setBaseValue(want);
			setHealth(getMaxHealth() * fraction);
		}
	}

	private void tell(ServerLevel server, String key, ChatFormatting colour) {
		for (ServerPlayer p : server.players()) {
			if (inArena(p)) {
				p.displayClientMessage(Component.translatable(key).withStyle(colour, ChatFormatting.ITALIC), true);
			}
		}
	}

	private void updateBar(ServerLevel server) {
		if (isRemoved() || act() == Act.DEATH) {
			return;
		}
		if (bossBar == null) {
			bossBar = new EventBossBar(getUUID(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10, false);
		}
		bossBar.update(server, home(), EclipseToadConfig.stats().arenaRadius + 16, Component.translatable("entity.projecthero.eclipse_toad.bar").withStyle(ChatFormatting.GOLD),
				getHealth() / getMaxHealth());
	}

	private void music(ServerLevel server) {
		if (tickCount % 10 != 0) {
			return;
		}
		for (ServerPlayer p : server.players()) {
			if ((inArena(p) || stomach.holds(p)) && musicAt.getOrDefault(p.getUUID(), 0) <= tickCount) {
				musicAt.put(p.getUUID(), tickCount + MUSIC_TICKS);
				Holder<SoundEvent> music = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(EclipseToads.MUSIC);
				p.connection.send(new ClientboundSoundEntityPacket(music, SoundSource.RECORDS, p, 1, 1, random.nextLong()));
			}
		}
	}

	private void silence(ServerLevel server) {
		if (musicAt.isEmpty()) {
			return;
		}
		var stop = new ClientboundStopSoundPacket(EclipseToads.MUSIC.getLocation(), SoundSource.RECORDS);
		for (UUID id : musicAt.keySet()) {
			if (server.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p) {
				p.connection.send(stop);
			}
		}
		musicAt.clear();
	}

	// ---------------------------------------------------------------- the end of the fight

	private void over(ServerLevel server) {
		stomach.close(server);
		waves.clear();
		entityData.set(HIDDEN, false);
		if (bossBar != null) {
			bossBar.clear(server);
		}
		silence(server);
		for (HollowEntity h : hollows(server)) {
			server.sendParticles(ParticleTypes.POOF, h.getX(), h.getY() + 1, h.getZ(), 12, 0.4, 0.8, 0.4, 0.02);
			h.discard();
		}
	}

	/** Nobody left: it sinks back under the Maw, and the next horn wakes it at full health. */
	public void sink(ServerLevel server) {
		if (act() == Act.SINK || act() == Act.DEATH) {
			return;
		}
		over(server);
		Vec3 at = onFloor(position(), ROAM);
		setPos(at);
		start(Act.SINK);
		sound(EclipseToads.CROAK, 4, 0.6f);
	}

	/** The op command: up at once, without the wake-up. */
	public void skipWake() {
		end();
		gap = 40;
	}

	/** Before it is in the world, so nobody sees it standing there for a moment. */
	void bury() {
		entityData.set(ACT, Act.WAKE.ordinal());
	}

	void beginWake() {
		start(Act.WAKE);
	}

	@Override
	public void die(DamageSource source) {
		if (act() == Act.DEATH || !(level() instanceof ServerLevel server)) {
			return;
		}
		List<UUID> inside = stomach.players();
		fighters.addAll(inside);
		over(server);
		setPos(onFloor(position(), ROAM));
		start(Act.DEATH);
		sound(EclipseToads.DEATH, 7, 1);
		ToadData.get(server.getServer()).owe(fighters, server.getServer().overworld().getGameTime() + 112);
	}

	private void death(ServerLevel server) {
		if (t == 84 || t == 94 || t == 106) {
			dirt(server, t == 106 ? local(0, 0, 9) : position(), t == 94 ? 260 : 90, t == 106 ? 5 : 11);
			server.playSound(null, getX(), getY(), getZ(), t == 94 ? EclipseToads.SLAM : EclipseToads.STEP, SoundSource.HOSTILE, 6, t == 94 ? 0.8f : 0.7f);
			AllMightShockwave.shake(server, position(), t == 94 ? 1.6f : 0.8f, 16);
		}
		if (t > 150 && t % 3 == 0) {
			far(server, ParticleTypes.POOF, local(0, 4, 0), 14, 9, 3, 7, 0.02);
			far(server, EMBER, local(0, 5, 0), 10, 9, 3, 7, 0);
		}
		if (t >= Act.DEATH.ticks) {
			far(server, ParticleTypes.POOF, local(0, 4, 0), 260, 10, 3, 7, 0.06);
			dirt(server, position(), 160, 10);
			remove(RemovalReason.KILLED);
		}
	}

	@Override
	protected void tickDeath() {
	}

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel server && !isRemoved()) {
			if (reason.shouldDestroy()) {
				over(server);
			} else if (bossBar != null) {
				bossBar.clear(server);
			}
			List<EclipseToadPart> old = List.copyOf(parts);
			parts.clear();
			if (reason.shouldDestroy()) {
				old.forEach(Entity::discard);
			}
		}
		super.remove(reason);
	}

	// ---------------------------------------------------------------- GeckoLib

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	private static String clip(String n) {
		return "animation.eclipse_toad." + n;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		AnimationController<EclipseToadEntity> a = new AnimationController<>(this, "action", BLEND,
				s -> s.setAndContinue(RawAnimation.begin().thenLoop(clip(crawling() ? "crawl" : full() ? "queasy" : "idle"))));
		for (String n : new String[] { "wake", "roar", "bite", "slam", "swat_r", "swat_l", "chomp", "stun_end", "gulp", "spit", "land", "dive", "burst", "sink", "death" }) {
			a.triggerableAnim(n, RawAnimation.begin().thenPlay(clip(n)));
		}
		a.triggerableAnim("inhale", RawAnimation.begin().thenPlay(clip("inhale_start")).thenLoop(clip("inhale_loop")));
		a.triggerableAnim("tongue", RawAnimation.begin().thenPlay(clip("tongue_ready")).thenLoop(clip("tongue_hold")));
		a.triggerableAnim("stun", RawAnimation.begin().thenPlay(clip("gag")).thenLoop(clip("stun_loop")));
		a.triggerableAnim("leap", RawAnimation.begin().thenPlay(clip("leap_ready")).thenLoop(clip("leap_air")));
		a.triggerableAnim("leap_fall", RawAnimation.begin().thenLoop(clip("leap_fall")));
		controllers.add(a);
	}
}
