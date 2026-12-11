package com.projecthero.mod.space.ares;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.event.EventBossBar;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.space.mob.MartianRaiderEntity;
import com.projecthero.mod.space.mob.SpaceMobSounds;
import com.projecthero.mod.space.mob.SpaceMobs;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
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
 * v0.17.7 space phase 3: <b>THE ARES COLOSSUS</b> -- a 9-block ancient Martian war machine of rust-red stone plating and bronze,
 * with a red crystal eye and a crystal core in its chest (custom GeckoLib body, {@code scratchpad/space_v0177_phase3_assets.js}).
 *
 * <h2>Sleep and wake</h2>
 * It kneels {@linkplain #dormant() dormant} on the dais of the Martian Ruins arena ({@link AresArena} raises it from the arena's
 * marker, or {@code /phares summon}). A player within {@code arenaRadius} of its {@link #home()} -- or a hit -- wakes it
 * ({@link #WAKE_TICKS} of rising, the boss bar and the music start). With nobody to fight for {@code resetTicks} it walks home,
 * kneels and heals to full.
 *
 * <h2>Fight</h2>
 * The shared {@link BossThreat} table picks its target (it turns on whoever hurts it most). One attack at a time:
 * <ul>
 *   <li><b>Phase 1</b> ({@code > phase2At}): {@link #ACT_SLAM Ground Slam} (fists, then a shockwave ring to jump over),
 *       {@link #ACT_BEAM Crystal Beam} (a red beam from the eye that sweeps after the target; BeamClash rules), and
 *       {@link #ACT_STOMP Stomp} for anyone underfoot.</li>
 *   <li><b>Phase 2</b>: it roars up a dust storm ({@link AresStorm}; phase 2's Mars storms see it too) and calls Martian Raiders in
 *       waves.</li>
 *   <li><b>Phase 3</b> ({@code < phase3At}): its chest plates open -- the {@link #coreExposed() core is exposed} (armour 14 -> 4,
 *       hits on the core take {@code coreMultiplier}x) -- and it frenzies: shorter cooldowns, faster steps, triple slams.</li>
 * </ul>
 * Drops: the Ares Crystal Core and its boss loot ({@code loot_table/entities/ares_colossus.json}).
 */
public class AresColossusEntity extends Monster implements GeoEntity {
	public static final float WIDTH = 4.0f, HEIGHT = 9.0f;
	/** The geo model's own height in blocks (the renderer scales it to {@link #HEIGHT}). */
	public static final float MODEL_HEIGHT = 4.5f;

	public static final byte STATE_DORMANT = 0, STATE_WAKING = 1, STATE_ACTIVE = 2, STATE_DYING = 3;
	public static final byte ACT_NONE = 0, ACT_SLAM = 1, ACT_BEAM = 2, ACT_STOMP = 3, ACT_SUMMON = 4, ACT_PHASE = 5;

	public static final int WAKE_TICKS = 60;
	public static final int SLAM_IMPACT = 20, SLAM_END = 34, SLAM_COMBO_GAP = 14;
	public static final int BEAM_CHARGE = 30, BEAM_END = 80, BEAM_DONE = 88;
	public static final int STOMP_IMPACT = 10, STOMP_END = 20;
	public static final int SUMMON_CALL = 16, SUMMON_END = 40;
	public static final int PHASE_END = 40;
	public static final int DEATH_TICKS = 70;
	/** The ring's speed (blocks a tick). */
	public static final double WAVE_SPEED = 0.8;

	private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(AresColossusEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(AresColossusEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> DATA_ACTION = SynchedEntityData.defineId(AresColossusEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_ACTION_TICK = SynchedEntityData.defineId(AresColossusEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Vector3f> DATA_BEAM = SynchedEntityData.defineId(AresColossusEntity.class, EntityDataSerializers.VECTOR3);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final BossThreat threat = new BossThreat(this).filter(this::inArena).holdWhile(() -> action() != ACT_NONE);
	private EventBossBar bossBar;

	private BlockPos home;
	/** v0.18.5: every player who has hurt it since it last went to sleep. Each gets their own reward when it dies ({@link AresData}). */
	private final Set<java.util.UUID> fighters = new HashSet<>();
	private int stateTicks;
	private int actionTicks;
	private int comboLeft;
	private int noTargetTicks;
	private int slamReady, beamReady, stompReady, waveReady;
	private boolean musicOn;
	private Vec3 beamAim;
	private int deathTicks = -1;

	/** Rolling shockwaves: centre, radius, who it already hit. */
	private final List<Wave> waves = new ArrayList<>();

	private static final class Wave {
		final Vec3 centre;
		double radius = 2.0;
		final Set<Integer> hit = new HashSet<>();

		Wave(Vec3 centre) {
			this.centre = centre;
		}
	}

	public AresColossusEntity(EntityType<? extends AresColossusEntity> type, Level level) {
		super(type, level);
		this.xpReward = 0; // dropped by hand in die() (the long death never calls super.die)
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		AresConfig.Stats s = AresConfig.stats();
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, s.health)
				.add(Attributes.ARMOR, s.armor)
				.add(Attributes.ARMOR_TOUGHNESS, s.armorToughness)
				.add(Attributes.KNOCKBACK_RESISTANCE, s.knockbackResistance)
				.add(Attributes.MOVEMENT_SPEED, s.speed)
				.add(Attributes.ATTACK_DAMAGE, AresConfig.attacks().stompDamage)
				.add(Attributes.FOLLOW_RANGE, 64.0)
				.add(Attributes.STEP_HEIGHT, 1.6);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, STATE_DORMANT);
		builder.define(DATA_PHASE, (byte) 1);
		builder.define(DATA_ACTION, ACT_NONE);
		builder.define(DATA_ACTION_TICK, 0);
		builder.define(DATA_BEAM, new Vector3f());
	}

	// ---------------------------------------------------------------- state accessors

	public byte state() {
		return entityData.get(DATA_STATE);
	}

	public boolean dormant() {
		return state() == STATE_DORMANT;
	}

	public int phase() {
		return entityData.get(DATA_PHASE);
	}

	public boolean coreExposed() {
		return phase() >= 3 && state() != STATE_DORMANT;
	}

	public byte action() {
		return entityData.get(DATA_ACTION);
	}

	/** The tick the current action started (client poses and the beam's fade). */
	public int actionTick() {
		return entityData.get(DATA_ACTION_TICK);
	}

	/** Where the Crystal Beam ends (world), or null when it is not firing. */
	public Vec3 beamEnd() {
		if (action() != ACT_BEAM) {
			return null;
		}
		// the end point is only set while the beam fires (zero while charging and after): tickCount is not synced, so the client
		// can't time it from actionTick()
		Vector3f v = entityData.get(DATA_BEAM);
		return v.lengthSquared() < 1.0e-6 ? null : new Vec3(v.x, v.y, v.z);
	}

	public BlockPos home() {
		return home == null ? blockPosition() : home;
	}

	public void setHome(BlockPos pos) {
		this.home = pos.immutable();
	}

	public BossThreat threat() {
		return threat;
	}

	/** Its eye crystal (the beam's origin). */
	public Vec3 eye() {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		return position().add(-Mth.sin(yaw) * 1.1, HEIGHT * 0.86, Mth.cos(yaw) * 1.1);
	}

	/** Its chest core (the phase 3 weak point). */
	public Vec3 core() {
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		return position().add(-Mth.sin(yaw) * 1.3, HEIGHT * 0.62, Mth.cos(yaw) * 1.3);
	}

	private void setState(byte s) {
		entityData.set(DATA_STATE, s);
		stateTicks = 0;
	}

	private void setPhase(int p) {
		entityData.set(DATA_PHASE, (byte) p);
		var armor = getAttribute(Attributes.ARMOR);
		if (armor != null) {
			armor.setBaseValue(p >= 3 ? AresConfig.stats().exposedArmor : AresConfig.stats().armor);
		}
	}

	private void startAction(byte a) {
		entityData.set(DATA_ACTION, a);
		entityData.set(DATA_ACTION_TICK, tickCount);
		actionTicks = 0;
	}

	private void endAction() {
		entityData.set(DATA_ACTION, ACT_NONE);
		entityData.set(DATA_BEAM, new Vector3f());
		actionTicks = 0;
	}

	// ---------------------------------------------------------------- vanilla knobs

	@Override
	protected void registerGoals() {
		// none: the whole fight is the tick-driven machine below (a boss this size can't afford a pathfinder)
	}

	@Override
	public boolean removeWhenFarAway(double d) {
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
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		return false; // no contact melee: every hit is an attack below
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		if (home == null) {
			home = blockPosition();
		}
		return out;
	}

	// ---------------------------------------------------------------- damage

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (state() == STATE_DYING || deathTicks >= 0) {
			return false;
		}
		if (!level().isClientSide && dormant() && source.getEntity() instanceof LivingEntity) {
			wake();
		}
		if (coreExposed() && hitsCore(source)) {
			amount *= AresConfig.phases().coreMultiplier;
			if (level() instanceof ServerLevel server) {
				Vec3 c = core();
				server.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.25f, 0.2f), 2.0f), c.x, c.y, c.z, 10, 0.4, 0.4, 0.4, 0.0);
			}
		}
		return super.hurt(source, amount);
	}

	/** Does this hit land on the exposed core? Any projectile does; a melee / direct hit from in front at chest height does. */
	public boolean hitsCore(DamageSource source) {
		Entity direct = source.getDirectEntity();
		if (direct instanceof Projectile) {
			return true;
		}
		Entity attacker = source.getEntity();
		if (attacker == null) {
			return false;
		}
		Vec3 to = attacker.position().subtract(position());
		float yaw = yBodyRot * Mth.DEG_TO_RAD;
		Vec3 facing = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
		Vec3 flat = new Vec3(to.x, 0, to.z);
		if (flat.lengthSqr() < 1.0e-4) {
			return false;
		}
		boolean inFront = flat.normalize().dot(facing) > 0.5; // within 60 degrees of its front
		double eyeY = attacker.getEyeY();
		boolean chest = eyeY >= getY() + HEIGHT * 0.38 || attacker.distanceToSqr(this) > 36; // up at the chest, or reaching from afar
		return inFront && chest;
	}

	@Override
	protected void actuallyHurt(DamageSource source, float amount) {
		super.actuallyHurt(source, amount);
		if (level() instanceof ServerLevel server) {
			threat.record(source, amount);
			if (source.getEntity() instanceof ServerPlayer p && !p.isSpectator()) {
				fighters.add(p.getUUID());
			}
			updateBossBar(server);
			if (random.nextInt(4) == 0) {
				server.playSound(null, getX(), getY() + 4, getZ(), SpaceMobSounds.COLOSSUS_HURT, SoundSource.HOSTILE, 2.0f, 0.8f + random.nextFloat() * 0.2f);
			}
		}
	}

	// ---------------------------------------------------------------- tick

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(level() instanceof ServerLevel server) || deathTicks >= 0) {
			return;
		}
		syncMaxHealth();
		stateTicks++;
		switch (state()) {
			case STATE_DORMANT -> tickDormant(server);
			case STATE_WAKING -> tickWaking(server);
			case STATE_ACTIVE -> tickActive(server);
			default -> {
			}
		}
		tickWaves(server);
	}

	/** A config health change reaches an existing Colossus too (current health scaled), as the Behemoth's does. */
	private void syncMaxHealth() {
		var max = getAttribute(Attributes.MAX_HEALTH);
		double want = AresConfig.stats().health;
		if (max != null && Math.abs(max.getBaseValue() - want) > 1.0e-3) {
			float frac = getHealth() / (float) max.getBaseValue();
			max.setBaseValue(want);
			setHealth((float) Mth.clamp(want * frac, 1.0, want));
		}
	}

	private void tickDormant(ServerLevel server) {
		setDeltaMovement(getDeltaMovement().multiply(0, 1, 0));
		if (stateTicks % 10 == 0 && nearestWaker(server) != null) {
			wake();
		}
		if (stateTicks % 20 == 0) {
			// a faint pulse in the eye: it is only sleeping
			Vec3 e = eye();
			server.sendParticles(new DustParticleOptions(new Vector3f(0.9f, 0.15f, 0.12f), 1.4f), e.x, e.y, e.z, 2, 0.1, 0.1, 0.1, 0.0);
		}
	}

	/** A player who should wake it: in the arena, close enough in height, not creative / spectator. */
	private Player nearestWaker(ServerLevel server) {
		double r = AresConfig.stats().arenaRadius;
		BlockPos h = home();
		for (ServerPlayer p : server.players()) {
			if (p.isSpectator() || p.isCreative() || !p.isAlive()) {
				continue;
			}
			double dx = p.getX() - (h.getX() + 0.5), dz = p.getZ() - (h.getZ() + 0.5);
			if (dx * dx + dz * dz <= r * r && Math.abs(p.getY() - h.getY()) < 16) {
				return p;
			}
		}
		return null;
	}

	/** Starts it waking (no-op unless dormant). */
	public void wake() {
		if (!dormant() || !(level() instanceof ServerLevel server)) {
			return;
		}
		setState(STATE_WAKING);
		triggerAnim("action", "awaken");
		server.playSound(null, getX(), getY() + 4, getZ(), SpaceMobSounds.COLOSSUS_WAKE, SoundSource.HOSTILE, 4.0f, 0.7f);
		server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundState()), getX(), getY() + 0.2, getZ(), 60, WIDTH * 0.6, 0.2, WIDTH * 0.6, 0.15);
		startMusic(server);
	}

	private BlockState groundState() {
		BlockState s = level().getBlockState(blockPosition().below());
		return s.isAir() ? net.minecraft.world.level.block.Blocks.RED_SAND.defaultBlockState() : s;
	}

	private void tickWaking(ServerLevel server) {
		updateBossBar(server);
		if (stateTicks % 8 == 0) {
			server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 6, WIDTH * 0.4, 0.5, WIDTH * 0.4, 0.02);
		}
		if (stateTicks >= WAKE_TICKS) {
			setState(STATE_ACTIVE);
			server.playSound(null, getX(), getY() + 4, getZ(), SpaceMobSounds.COLOSSUS_ROAR, SoundSource.HOSTILE, 4.0f, 0.8f);
			slamReady = 40;
			beamReady = 80;
			stompReady = 20;
			waveReady = 0;
		}
	}

	private void tickActive(ServerLevel server) {
		LivingEntity target = acquire(server);
		updatePhase(server);
		if (slamReady > 0) {
			slamReady--;
		}
		if (beamReady > 0) {
			beamReady--;
		}
		if (stompReady > 0) {
			stompReady--;
		}
		if (waveReady > 0) {
			waveReady--;
		}
		if (action() != ACT_NONE) {
			tickAction(server, target);
		} else if (target == null) {
			goHomeOrSleep(server);
		} else {
			noTargetTicks = 0;
			chooseAttack(server, target);
			if (action() == ACT_NONE) {
				walkToward(target.position(), 1.0);
			}
		}
		if (phase() >= 2) {
			AresStorm.keep(server, this, AresConfig.stats().arenaRadius + 8);
		}
		updateBossBar(server);
		if (tickCount % 24 == 0 && getDeltaMovement().horizontalDistanceSqr() > 1.0e-3) {
			server.playSound(null, getX(), getY(), getZ(), SpaceMobSounds.COLOSSUS_STEP, SoundSource.HOSTILE, 2.5f, 0.6f);
		}
		if (coreExposed() && tickCount % 5 == 0) {
			Vec3 c = core();
			server.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.2f, 0.15f), 1.6f), c.x, c.y, c.z, 2, 0.25, 0.25, 0.25, 0.0);
		}
	}

	/** The arena's rule for the threat table and fallback acquisition: within arenaRadius + 12 of home, same height band. */
	public boolean inArena(LivingEntity e) {
		double r = AresConfig.stats().arenaRadius + 12;
		BlockPos h = home();
		double dx = e.getX() - (h.getX() + 0.5), dz = e.getZ() - (h.getZ() + 0.5);
		return dx * dx + dz * dz <= r * r && Math.abs(e.getY() - h.getY()) < 24;
	}

	private LivingEntity acquire(ServerLevel server) {
		threat.tick();
		LivingEntity t = getTarget();
		if (t != null && (!t.isAlive() || !BossTargets.isVictim(this, t) || !inArena(t) || t.level() != level())) {
			setTarget(null);
			t = null;
		}
		if (t == null) {
			Player best = null;
			double bestD = Double.MAX_VALUE;
			for (ServerPlayer p : server.players()) {
				if (BossTargets.isVictim(this, p) && inArena(p)) {
					double d = p.distanceToSqr(this);
					if (d < bestD) {
						bestD = d;
						best = p;
					}
				}
			}
			if (best != null) {
				setTarget(best);
				t = best;
			}
		}
		return t;
	}

	private void updatePhase(ServerLevel server) {
		float frac = getHealth() / getMaxHealth();
		int want = phaseFor(frac);
		if (want > phase()) {
			setPhase(want);
			endAction();
			comboLeft = 0;
			startAction(ACT_PHASE);
			triggerAnim("action", want >= 3 ? "core_burst" : "roar");
			server.playSound(null, getX(), getY() + 4, getZ(), SpaceMobSounds.COLOSSUS_ROAR, SoundSource.HOSTILE, 4.0f, want >= 3 ? 1.0f : 0.75f);
			Component msg = Component.translatable(want >= 3 ? "entity.projecthero.ares_colossus.phase3" : "entity.projecthero.ares_colossus.phase2")
					.withStyle(ChatFormatting.RED);
			for (ServerPlayer p : server.players()) {
				if (inArena(p)) {
					p.displayClientMessage(msg, true);
				}
			}
			if (want >= 2) {
				waveReady = SUMMON_CALL; // the storm and the first wave right after the roar
				if (server.dimension() == com.projecthero.mod.space.SpaceDimensions.MARS) {
					com.projecthero.mod.space.weather.MarsDustStorm.force(true, 6 * 60 * 20); // phase 2's real Mars storm (fog, wind) on top of its own local dust
				}
			}
		}
	}

	/** Pure: the phase for a health fraction. */
	public static int phaseFor(float frac) {
		AresConfig.Phases p = AresConfig.phases();
		return frac <= (float) p.phase3At ? 3 : frac <= (float) p.phase2At ? 2 : 1; // compared as floats: 0.66f is a hair above 0.66
	}

	private int cd(int base) {
		return phase() >= 3 ? (int) Math.round(base * AresConfig.phases().frenzyCooldown) : base;
	}

	private void chooseAttack(ServerLevel server, LivingEntity t) {
		AresConfig.Attacks a = AresConfig.attacks();
		double dist = Math.sqrt(t.distanceToSqr(this)) - WIDTH * 0.5;
		boolean sees = getSensing().hasLineOfSight(t);
		face(t.position());
		if (phase() >= 2 && waveReady <= 0 && liveRaiders(server) < a.raiderCap) {
			startAction(ACT_SUMMON);
			triggerAnim("action", "roar");
			return;
		}
		if (dist < 3.5 && stompReady <= 0) {
			startAction(ACT_STOMP);
			triggerAnim("action", "stomp");
			return;
		}
		if (dist <= 12 && slamReady <= 0) {
			comboLeft = phase() >= 3 ? 2 : 0;
			startAction(ACT_SLAM);
			triggerAnim("action", "slam");
			return;
		}
		if (dist >= 5 && sees && beamReady <= 0) {
			beamAim = t.position().add(0, t.getBbHeight() * 0.5, 0);
			startAction(ACT_BEAM);
			triggerAnim("action", "beam");
		}
	}

	private void tickAction(ServerLevel server, LivingEntity target) {
		actionTicks++;
		setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2));
		getNavigation().stop();
		switch (action()) {
			case ACT_SLAM -> tickSlam(server, target);
			case ACT_BEAM -> tickBeam(server, target);
			case ACT_STOMP -> tickStomp(server);
			case ACT_SUMMON -> tickSummon(server);
			case ACT_PHASE -> {
				if (actionTicks == 10 && phase() >= 3) {
					Vec3 c = core();
					server.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 3, 0.6, 0.6, 0.6, 0.0);
				}
				if (actionTicks >= PHASE_END) {
					endAction();
				}
			}
			default -> endAction();
		}
	}

	// ---------------------------------------------------------------- attacks

	private void tickSlam(ServerLevel server, LivingEntity target) {
		AresConfig.Attacks a = AresConfig.attacks();
		if (actionTicks < SLAM_IMPACT && target != null) {
			face(target.position());
		}
		if (actionTicks == SLAM_IMPACT) {
			float yaw = yBodyRot * Mth.DEG_TO_RAD;
			Vec3 at = position().add(-Mth.sin(yaw) * 3.0, 0, Mth.cos(yaw) * 3.0);
			server.playSound(null, at.x, at.y, at.z, SpaceMobSounds.COLOSSUS_SLAM, SoundSource.HOSTILE, 4.0f, 0.6f + random.nextFloat() * 0.1f);
			server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.3, at.z, 1, 0, 0, 0, 0);
			server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundState()), at.x, at.y + 0.3, at.z, 50, 2.0, 0.3, 2.0, 0.3);
			for (LivingEntity v : server.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(5.0, 3.0, 5.0), this::canHit)) {
				if (v.distanceToSqr(at) <= 25.0 && strike(server, v, a.slamDamage)) {
					v.push(0, 0.7, 0);
					v.hurtMarked = true;
				}
			}
			waves.add(new Wave(at));
		}
		if (actionTicks >= SLAM_END) {
			if (comboLeft > 0) {
				comboLeft--;
				actionTicks = SLAM_IMPACT - SLAM_COMBO_GAP;
				entityData.set(DATA_ACTION_TICK, tickCount - actionTicks);
				triggerAnim("action", "slam_fast");
				return;
			}
			slamReady = cd(a.slamCooldownTicks);
			endAction();
		}
	}

	private void tickWaves(ServerLevel server) {
		if (waves.isEmpty()) {
			return;
		}
		AresConfig.Attacks a = AresConfig.attacks();
		for (var it = waves.iterator(); it.hasNext();) {
			Wave w = it.next();
			w.radius += WAVE_SPEED;
			if (w.radius > a.shockwaveRadius) {
				it.remove();
				continue;
			}
			int n = Math.min(48, (int) (w.radius * 4));
			for (int i = 0; i < n; i++) {
				double ang = Math.PI * 2 * i / n;
				server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundState()), w.centre.x + Math.cos(ang) * w.radius, w.centre.y + 0.2,
						w.centre.z + Math.sin(ang) * w.radius, 1, 0.1, 0.1, 0.1, 0.05);
			}
			AABB box = new AABB(w.centre, w.centre).inflate(w.radius + 1, 2.5, w.radius + 1);
			for (LivingEntity v : server.getEntitiesOfClass(LivingEntity.class, box, this::canHit)) {
				if (w.hit.contains(v.getId())) {
					continue;
				}
				if (shockwaveHits(w.centre, w.radius, v.position(), v.onGround())) {
					w.hit.add(v.getId());
					if (strike(server, v, a.shockwaveDamage)) {
						Vec3 out = v.position().subtract(w.centre).multiply(1, 0, 1);
						out = out.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : out.normalize();
						v.push(out.x * 0.9, 0.35, out.z * 0.9);
						v.hurtMarked = true;
					}
				}
			}
		}
	}

	/** Pure: does a ring of {@code radius} round {@code centre} catch someone at {@code pos}? Only on the ground -- jump it. */
	public static boolean shockwaveHits(Vec3 centre, double radius, Vec3 pos, boolean onGround) {
		if (!onGround || Math.abs(pos.y - centre.y) > 2.0) {
			return false;
		}
		double d = Math.sqrt((pos.x - centre.x) * (pos.x - centre.x) + (pos.z - centre.z) * (pos.z - centre.z));
		return d >= radius - WAVE_SPEED - 0.4 && d <= radius + 0.6;
	}

	private void tickBeam(ServerLevel server, LivingEntity target) {
		AresConfig.Attacks a = AresConfig.attacks();
		Vec3 want = target != null && target.isAlive() ? target.position().add(0, target.getBbHeight() * 0.5, 0) : beamAim;
		if (want != null) {
			face(want);
		}
		if (beamAim == null) {
			beamAim = want != null ? want : eye().add(getLookAngle().scale(10));
		}
		if (actionTicks < BEAM_CHARGE) {
			if (actionTicks == 1) {
				server.playSound(null, getX(), getY() + 7, getZ(), net.minecraft.sounds.SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 3.0f, 0.5f);
			}
			if (actionTicks % 3 == 0) {
				Vec3 e = eye();
				server.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.15f, 0.1f), 2.0f), e.x, e.y, e.z, 4, 0.3, 0.3, 0.3, 0.0);
			}
			return;
		}
		if (actionTicks <= BEAM_END) {
			if (want != null) {
				beamAim = beamAim.lerp(want, 0.12); // it sweeps after you, a little behind: keep moving
			}
			Vec3 from = eye();
			Vec3 dir = beamAim.subtract(from);
			if (dir.lengthSqr() < 1.0e-4) {
				dir = getLookAngle();
			}
			Vec3 end = from.add(dir.normalize().scale(a.beamRange));
			BeamClash.report(this, from, dir, a.beamRange, 1.8f, 0xFF3020);
			HitResult hr = server.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			if (hr.getType() != HitResult.Type.MISS) {
				end = hr.getLocation();
			}
			entityData.set(DATA_BEAM, new Vector3f((float) end.x, (float) end.y, (float) end.z));
			if (actionTicks % 6 == 0) {
				server.playSound(null, end.x, end.y, end.z, SpaceMobSounds.COLOSSUS_BEAM, SoundSource.HOSTILE, 1.5f, 0.8f);
			}
			if (actionTicks % 2 == 0) {
				server.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.3f, 0.2f), 1.5f), end.x, end.y, end.z, 4, 0.2, 0.2, 0.2, 0.0);
			}
			if (actionTicks % 4 == 0 && !BeamClash.locked(this)) {
				AABB box = new AABB(from, end).inflate(1.0);
				for (LivingEntity v : server.getEntitiesOfClass(LivingEntity.class, box, this::canHit)) {
					AABB fat = v.getBoundingBox().inflate(0.6);
					if (fat.clip(from, end).isPresent() || fat.contains(end)) {
						strike(server, v, a.beamDamage);
					}
				}
			}
			return;
		}
		entityData.set(DATA_BEAM, new Vector3f());
		if (actionTicks >= BEAM_DONE) {
			beamReady = cd(a.beamCooldownTicks);
			endAction();
		}
	}

	private void tickStomp(ServerLevel server) {
		AresConfig.Attacks a = AresConfig.attacks();
		if (actionTicks == STOMP_IMPACT) {
			server.playSound(null, getX(), getY(), getZ(), SpaceMobSounds.COLOSSUS_SLAM, SoundSource.HOSTILE, 3.0f, 0.9f);
			server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundState()), getX(), getY() + 0.2, getZ(), 40, 2.5, 0.2, 2.5, 0.2);
			for (LivingEntity v : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(2.5, 1.0, 2.5), this::canHit)) {
				if (strike(server, v, a.stompDamage)) {
					Vec3 out = v.position().subtract(position()).multiply(1, 0, 1);
					out = out.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : out.normalize();
					v.push(out.x * 1.2, 0.4, out.z * 1.2);
					v.hurtMarked = true;
				}
			}
		}
		if (actionTicks >= STOMP_END) {
			stompReady = cd(a.stompCooldownTicks);
			endAction();
		}
	}

	private void tickSummon(ServerLevel server) {
		AresConfig.Attacks a = AresConfig.attacks();
		if (actionTicks == SUMMON_CALL) {
			AresStorm.keep(server, this, AresConfig.stats().arenaRadius + 8);
			int players = 0;
			for (ServerPlayer p : server.players()) {
				if (inArena(p) && BossTargets.isVictim(this, p)) {
					players++;
				}
			}
			int n = Math.min(a.raiderCap - liveRaiders(server), a.raidersPerWave + Math.max(0, players - 1));
			for (int i = 0; i < n; i++) {
				double ang = random.nextDouble() * Math.PI * 2;
				double r = 8 + random.nextDouble() * 5;
				BlockPos at = BlockPos.containing(getX() + Math.cos(ang) * r, getY() + 1, getZ() + Math.sin(ang) * r);
				at = server.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
				if (Math.abs(at.getY() - getY()) > 8) {
					at = BlockPos.containing(getX() + Math.cos(ang) * r, getY(), getZ() + Math.sin(ang) * r);
				}
				MartianRaiderEntity raider = SpaceMobs.MARTIAN_RAIDER.create(server);
				if (raider == null) {
					continue;
				}
				raider.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, random.nextFloat() * 360f, 0f);
				raider.finalizeSpawn(server, server.getCurrentDifficultyAt(at), MobSpawnType.MOB_SUMMONED, null);
				raider.addTag(SUMMON_TAG);
				if (getTarget() != null) {
					raider.setTarget(getTarget());
				}
				server.addFreshEntity(raider);
				server.sendParticles(new DustParticleOptions(new Vector3f(0.85f, 0.45f, 0.25f), 3.0f), raider.getX(), raider.getY() + 1, raider.getZ(), 20, 0.6, 1.0, 0.6, 0.0);
			}
		}
		if (actionTicks >= SUMMON_END) {
			waveReady = cd(a.waveGapTicks);
			endAction();
		}
	}

	/** The tag on the Raiders it called (tests count them). */
	public static final String SUMMON_TAG = "projecthero_ares_summon";

	public int liveRaiders(ServerLevel server) {
		return server.getEntitiesOfClass(MartianRaiderEntity.class, getBoundingBox().inflate(48), r -> r.isAlive() && r.getTags().contains(SUMMON_TAG)).size();
	}

	private boolean canHit(LivingEntity v) {
		return v != this && v.isAlive() && !(v instanceof MartianRaiderEntity) && BossTargets.isVictim(this, v);
	}

	/** One hit from the Colossus (mob-attack damage). True when it landed. */
	private boolean strike(ServerLevel server, LivingEntity v, float damage) {
		return v.hurt(damageSources().mobAttack(this), damage);
	}

	private void face(Vec3 at) {
		double dx = at.x - getX(), dz = at.z - getZ();
		float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
		float turned = Mth.approachDegrees(getYRot(), yaw, phase() >= 3 ? 12f : 8f);
		setYRot(turned);
		yBodyRot = turned;
		yHeadRot = turned;
	}

	private void walkToward(Vec3 at, double speed) {
		BlockPos h = home();
		double r = AresConfig.stats().arenaRadius;
		Vec3 c = new Vec3(h.getX() + 0.5, at.y, h.getZ() + 0.5);
		Vec3 off = at.subtract(c);
		if (off.horizontalDistanceSqr() > r * r) {
			Vec3 flat = new Vec3(off.x, 0, off.z).normalize().scale(r);
			at = c.add(flat);
		}
		double mult = phase() >= 3 ? AresConfig.phases().frenzySpeed : 1.0;
		if (distanceToSqr(at.x, getY(), at.z) > 9.0) {
			getMoveControl().setWantedPosition(at.x, at.y, at.z, speed * mult);
		}
		face(at);
	}

	private void goHomeOrSleep(ServerLevel server) {
		noTargetTicks++;
		if (noTargetTicks < AresConfig.stats().resetTicks) {
			return;
		}
		BlockPos h = home();
		if (distanceToSqr(h.getX() + 0.5, getY(), h.getZ() + 0.5) > 4.0) {
			walkToward(new Vec3(h.getX() + 0.5, h.getY(), h.getZ() + 0.5), 1.0);
			if (noTargetTicks > AresConfig.stats().resetTicks + 400) {
				teleportTo(h.getX() + 0.5, h.getY(), h.getZ() + 0.5); // wedged somewhere: home anyway
			}
			return;
		}
		resetToSleep(server);
	}

	/** Back to sleep on its dais at full health (nobody left to fight). */
	public void resetToSleep(ServerLevel server) {
		calmMars(server);
		endAction();
		waves.clear();
		threat.clear();
		fighters.clear(); // healed to full: the next fight's rewards go to the next fight's fighters
		setTarget(null);
		setPhase(1);
		setHealth(getMaxHealth());
		setState(STATE_DORMANT);
		noTargetTicks = 0;
		triggerAnim("action", "kneel");
		AresStorm.stop(this);
		stopMusic(server);
		if (bossBar != null) {
			bossBar.clear(server);
		}
	}

	/** Ends the Mars storm it called (if it called one). */
	private void calmMars(ServerLevel server) {
		if (phase() >= 2 && server.dimension() == com.projecthero.mod.space.SpaceDimensions.MARS) {
			com.projecthero.mod.space.weather.MarsDustStorm.force(false, 0);
		}
	}

	// ---------------------------------------------------------------- boss bar, music

	private EventBossBar bossBar() {
		if (bossBar == null) {
			bossBar = new EventBossBar(getUUID(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10, false);
		}
		return bossBar;
	}

	private void updateBossBar(ServerLevel server) {
		if (isRemoved() || deathTicks >= 0 || dormant()) {
			return;
		}
		Component name = Component.translatable("entity.projecthero.ares_colossus").withStyle(ChatFormatting.DARK_RED);
		bossBar().update(server, home(), AresConfig.stats().arenaRadius + 24, name, getHealth() / getMaxHealth());
	}

	private void startMusic(ServerLevel server) {
		if (musicOn) {
			return;
		}
		musicOn = true;
		for (ServerPlayer p : server.players()) {
			if (inArena(p)) {
				p.connection.send(new ClientboundSoundEntityPacket(SpaceMobSounds.holder(SpaceMobSounds.COLOSSUS_MUSIC), SoundSource.RECORDS, p, 1.0f, 1.0f,
						server.random.nextLong()));
			}
		}
	}

	private void stopMusic(ServerLevel server) {
		if (!musicOn) {
			return;
		}
		musicOn = false;
		var stop = new ClientboundStopSoundPacket(SpaceMobSounds.COLOSSUS_MUSIC.getLocation(), SoundSource.RECORDS);
		for (ServerPlayer p : server.players()) {
			p.connection.send(stop);
		}
	}

	// ---------------------------------------------------------------- death

	@Override
	public void die(DamageSource source) {
		if (deathTicks >= 0) {
			return;
		}
		deathTicks = DEATH_TICKS;
		setState(STATE_DYING);
		endAction();
		waves.clear();
		setTarget(null);
		setDeltaMovement(Vec3.ZERO);
		triggerAnim("action", "death");
		if (level() instanceof ServerLevel server) {
			server.playSound(null, getX(), getY() + 4, getZ(), SpaceMobSounds.COLOSSUS_DEATH, SoundSource.HOSTILE, 5.0f, 0.6f);
			bossBar().clear(server);
			calmMars(server);
			AresStorm.stop(this);
			stopMusic(server);
			if (source.getEntity() instanceof ServerPlayer p && !p.isSpectator()) {
				fighters.add(p.getUUID());
			}
			if (!fighters.isEmpty()) {
				// v0.18.5: every fighter gets their own roll and experience once the death is over (later if offline or dead), like the Sandworm
				AresData.get(server.getServer()).owe(fighters, server.getServer().overworld().getGameTime() + DEATH_TICKS);
			} else {
				dropLoot(server, source); // nobody fought it (/kill): the old single drop
				if (lastHurtByPlayerTime > 0 && server.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
					ExperienceOrb.award(server, position(), AresConfig.stats().experience);
				}
			}
		}
	}

	/** Drops {@code entities/ares_colossus} (the Core and its loot). */
	public void dropLoot(ServerLevel server, DamageSource source) {
		var table = server.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, LOOT));
		LootParams.Builder params = new LootParams.Builder(server)
				.withParameter(LootContextParams.THIS_ENTITY, this)
				.withParameter(LootContextParams.ORIGIN, position())
				.withParameter(LootContextParams.DAMAGE_SOURCE, source)
				.withOptionalParameter(LootContextParams.ATTACKING_ENTITY, source.getEntity())
				.withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, source.getDirectEntity());
		table.getRandomItems(params.create(LootContextParamSets.ENTITY), getLootTableSeed(), stack -> spawnAtLocation(stack, 2.0f));
	}

	public static final net.minecraft.resources.ResourceLocation LOOT = ProjectHeroMod.id("entities/ares_colossus");

	@Override
	public void tick() {
		super.tick();
		if (deathTicks < 0 || !(level() instanceof ServerLevel server)) {
			return;
		}
		if (deathTicks % 5 == 0) {
			server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + HEIGHT * 0.5, getZ(), 16, WIDTH * 0.4, HEIGHT * 0.3, WIDTH * 0.4, 0.04);
			server.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.2f, 0.15f), 2.5f), getX(), getY() + HEIGHT * 0.6, getZ(), 10, 1.0, 1.5, 1.0, 0.0);
		}
		if (deathTicks == 20) {
			server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 2, getZ(), 1, 0, 0, 0, 0);
		}
		if (--deathTicks <= 0) {
			remove(RemovalReason.KILLED);
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel server) {
			AresStorm.stop(this);
			if (bossBar != null) {
				bossBar.clear(server);
			}
			if (reason.shouldDestroy()) {
				stopMusic(server);
				if (!isRemoved()) {
					AresArena.colossusGone(server, this); // v0.18.5: its marker re-arms
				}
			}
		}
		super.remove(reason);
	}

	@Override
	protected void tickDeath() {
		// the long death above owns removal
	}

	// ---------------------------------------------------------------- GeckoLib

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		AnimationController<AresColossusEntity> act = new AnimationController<>(this, "action", 4, s -> PlayState.STOP);
		for (String n : new String[] { "awaken", "kneel", "slam", "slam_fast", "beam", "stomp", "roar", "core_burst", "death" }) {
			act.triggerableAnim(n, RawAnimation.begin().thenPlay("animation.ares_colossus." + n));
		}
		controllers.add(new AnimationController<>(this, "main", 6, this::mainAnim));
		controllers.add(new AnimationController<>(this, "core", 4, this::coreAnim));
		controllers.add(act);
	}

	private PlayState mainAnim(AnimationState<AresColossusEntity> s) {
		if (deathTicks >= 0 || state() == STATE_DYING) {
			return PlayState.STOP;
		}
		if (dormant()) {
			return s.setAndContinue(RawAnimation.begin().thenLoop("animation.ares_colossus.dormant"));
		}
		if (s.isMoving()) {
			return s.setAndContinue(RawAnimation.begin().thenLoop(phase() >= 3 ? "animation.ares_colossus.walk_frenzy" : "animation.ares_colossus.walk"));
		}
		return s.setAndContinue(RawAnimation.begin().thenLoop(phase() >= 3 ? "animation.ares_colossus.idle_frenzy" : "animation.ares_colossus.idle"));
	}

	private PlayState coreAnim(AnimationState<AresColossusEntity> s) {
		return s.setAndContinue(RawAnimation.begin().thenLoop(coreExposed() ? "animation.ares_colossus.core_open" : "animation.ares_colossus.core_shut"));
	}

	// ---------------------------------------------------------------- save

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.put("AresHome", NbtUtils.writeBlockPos(home()));
		tag.putByte("AresState", state() == STATE_ACTIVE || state() == STATE_WAKING ? STATE_ACTIVE : STATE_DORMANT);
		tag.putByte("AresPhase", (byte) phase());
		ListTag f = new ListTag();
		fighters.forEach(id -> f.add(NbtUtils.createUUID(id)));
		tag.put("AresFighters", f);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		NbtUtils.readBlockPos(tag, "AresHome").ifPresent(this::setHome);
		entityData.set(DATA_STATE, tag.getByte("AresState"));
		setPhase(Math.max(1, tag.getByte("AresPhase")));
		fighters.clear();
		tag.getList("AresFighters", Tag.TAG_INT_ARRAY).forEach(t -> fighters.add(NbtUtils.loadUUID(t)));
	}

	/** v0.18.5: who has hurt it this fight (each gets their own reward). */
	public Set<java.util.UUID> fighters() {
		return java.util.Collections.unmodifiableSet(fighters);
	}

	// ---------------------------------------------------------------- tests

	/** Test hook: wake fully at once. */
	public void wakeNowForTest() {
		setState(STATE_ACTIVE);
	}

	/** Test hook: run the phase check now. */
	public void updatePhaseForTest(ServerLevel server) {
		updatePhase(server);
	}
}
