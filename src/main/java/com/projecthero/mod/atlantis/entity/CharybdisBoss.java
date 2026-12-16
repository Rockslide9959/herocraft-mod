package com.projecthero.mod.atlantis.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.joml.Vector3f;

import com.projecthero.mod.atlantis.AtlantisClearing;
import com.projecthero.mod.atlantis.AtlantisEntityTypes;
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
 * v0.18.7: <b>Charybdis, the Maelstrom</b> -- the Sunken City's boss, a sea beast coiled in the flooded palace dome over the
 * treasury. An original creature in its own GeckoLib body: an armoured serpent's head with a split jaw of needle teeth and
 * four glowing eyes, a crest of fin-spines, a long scaled body in five segments and a fan tail, two great pectoral fins and
 * a beard of feelers. It <b>swims</b> freely through the dome (never past {@link #LEASH} of its lair) and fights with:
 * <ul>
 * <li><b>Bite</b>: a short rear-back, then a lunge: {@link #BITE_DAMAGE} to whoever its jaws reach.</li>
 * <li><b>Tidal Slam</b>: it rises high ({@link #SLAM_WINDUP} ticks), then crashes down: a ring of force out to
 * {@link #SLAM_RADIUS}, {@link #SLAM_DAMAGE} and a hard shove.</li>
 * <li><b>Water Vortex</b>: it spins in place and the sea turns into a whirlpool for {@link #VORTEX_RUN} ticks (half as long
 * again in phase 2): everyone within {@link #VORTEX_RADIUS} is dragged toward it; inside {@link #VORTEX_CORE} it tears at
 * you and your breath. Swim against it, or shelter in an air bell.</li>
 * <li><b>Call of the Deep</b>: two guardians answer (and an Atlantean soldier in phase 2), never more than {@link #MAX_MINIONS}.</li>
 * </ul>
 * At half health it <b>roars</b> (phase 2, "the Maelstrom Wakes"): eyes blaze red, it swims faster and its cooldowns shorten.
 *
 * <p>Damage rules like the other Tier 4 bosses: one hit never takes more than {@link #HIT_CAP} of its max health (an
 * ultimate's ceiling; the powers' own boss rule already holds an ordinary hit to 8%), and it is never knocked about. Shared
 * {@link BossThreat} table (switches to whoever hurts it most), boss bar within {@link #BAR_RANGE}. Its death (a slow sink)
 * clears the city ({@link AtlantisClearing#bossDefeated}). No static state.
 */
public class CharybdisBoss extends Monster implements GeoEntity {
	public static final double MAX_HEALTH = 1000.0;
	public static final float HIT_CAP = 0.15f;
	public static final double LEASH = 16.0;
	public static final double BAR_RANGE = 48.0;
	public static final int MAX_MINIONS = 4;
	public static final int DEATH_TICKS = 60;

	public static final byte MOVE_NONE = 0;
	public static final byte MOVE_BITE = 1;
	public static final byte MOVE_SLAM = 2;
	public static final byte MOVE_VORTEX = 3;
	public static final byte MOVE_SUMMON = 4;
	public static final byte MOVE_ROAR = 5;

	public static final int BITE_WINDUP = 8;
	public static final int BITE_TICKS = 18;
	public static final float BITE_DAMAGE = 14f;
	public static final int SLAM_WINDUP = 24;
	public static final int SLAM_TICKS = 40;
	public static final double SLAM_RADIUS = 8.0;
	public static final float SLAM_DAMAGE = 10f;
	public static final int VORTEX_WINDUP = 20;
	public static final int VORTEX_RUN = 60;
	public static final double VORTEX_RADIUS = 14.0;
	public static final double VORTEX_CORE = 3.5;
	public static final int SUMMON_WINDUP = 30;
	public static final int SUMMON_TICKS = 40;
	public static final int ROAR_TICKS = 40;
	public static final int ROAR_FLIP = 20;

	private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(CharybdisBoss.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> DATA_BUSY = SynchedEntityData.defineId(CharybdisBoss.class, EntityDataSerializers.BOOLEAN);
	private static final DustParticleOptions FOAM = new DustParticleOptions(new Vector3f(0.75f, 0.95f, 1.0f), 1.6f);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final BossThreat threat = new BossThreat(this).range(40).holdWhile(() -> this.move != MOVE_NONE);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.charybdis").withStyle(ChatFormatting.AQUA),
			BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Set<ServerPlayer> viewers = new HashSet<>();
	private final List<UUID> minions = new ArrayList<>();
	private final Set<UUID> struck = new HashSet<>();
	private BlockPos home;
	private boolean awake;
	private boolean reported;

	byte move;
	int moveTicks;
	int biteCd = 20;
	int slamCd = 100;
	int vortexCd = 160;
	int summonCd = 240;
	private Vec3 vortexCentre = Vec3.ZERO;
	public int movesUsed;

	public CharybdisBoss(EntityType<? extends CharybdisBoss> type, Level level) {
		super(type, level);
		this.xpReward = 500;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, BITE_DAMAGE)
				.add(Attributes.ARMOR, 12.0)
				.add(Attributes.ARMOR_TOUGHNESS, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 40.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_PHASE, (byte) 1);
		builder.define(DATA_BUSY, false);
	}

	@Override
	protected void registerGoals() {
		// no movement goals (it steers itself through the water) and no HurtByTargetGoal: the threat table decides
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, p -> inLair(p)));
	}

	// ---------------------------------------------------------------- state

	public int phase() {
		return entityData.get(DATA_PHASE);
	}

	public boolean enraged() {
		return phase() >= 2;
	}

	public boolean isBusy() {
		return entityData.get(DATA_BUSY);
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

	public boolean awake() {
		return awake;
	}

	public int liveMinions() {
		return minions.size();
	}

	public Vec3 vortexCentre() {
		return vortexCentre;
	}

	private boolean inLair(LivingEntity e) {
		BlockPos h = home != null ? home : blockPosition();
		return e.distanceToSqr(Vec3.atCenterOf(h)) <= (LEASH + 10) * (LEASH + 10);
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
	public boolean canBeAffected(MobEffectInstance effect) {
		return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.LEVITATION) && super.canBeAffected(effect);
	}

	// ---------------------------------------------------------------- damage

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			amount = Math.min(amount, getMaxHealth() * HIT_CAP);
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt && level() instanceof ServerLevel server) {
			threat.record(source, amount);
			if (!awake) {
				awaken(server);
			}
			if (phase() == 1 && isAlive() && getHealth() <= getMaxHealth() * 0.5f && move != MOVE_ROAR) {
				startMove(MOVE_ROAR);
			}
		}
		return hurt;
	}

	@Override
	public void knockback(double strength, double x, double z) {
		// never knocked about
	}

	// ---------------------------------------------------------------- tick

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		setAirSupply(getMaxAirSupply()); // a sea beast never drowns (canBreatheUnderwater is final in 1.21.1)
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		if (home == null) {
			home = blockPosition();
		}
		setNoGravity(isInWater());
		threat.tick();
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f));
		if (tickCount % 10 == 0) {
			refreshViewers(server);
			minions.removeIf(id -> !(server.getEntity(id) instanceof LivingEntity l) || !l.isAlive());
		}
		LivingEntity target = getTarget();
		if (!awake && target != null && target.isAlive() && distanceToSqr(target) < 18 * 18) {
			awaken(server);
		}
		biteCd = Math.max(0, biteCd - 1);
		slamCd = Math.max(0, slamCd - 1);
		vortexCd = Math.max(0, vortexCd - 1);
		summonCd = Math.max(0, summonCd - 1);
		if (move != MOVE_NONE) {
			tickMove(server);
			syncBusy();
			return;
		}
		syncBusy();
		swim(target);
		if (!awake || target == null || !target.isAlive()) {
			return;
		}
		double d = distanceTo(target);
		if (biteCd == 0 && d < 5.0) {
			startMove(MOVE_BITE);
		} else if (vortexCd == 0 && d < VORTEX_RADIUS - 2) {
			startMove(MOVE_VORTEX);
		} else if (slamCd == 0 && d < 12) {
			startMove(MOVE_SLAM);
		} else if (summonCd == 0 && minions.size() < MAX_MINIONS) {
			startMove(MOVE_SUMMON);
		}
	}

	/** Test seam: server AI steps now (tickCount advances too, as in a real tick). */
	public void stepForTest(int ticks) {
		for (int i = 0; i < ticks; i++) {
			tickCount++;
			customServerAiStep();
		}
	}

	private double speed() {
		return enraged() ? 0.42 : 0.32;
	}

	/** Steers through the water toward its target (or circles its lair), never past its leash. */
	private void swim(LivingEntity target) {
		Vec3 h = Vec3.atCenterOf(home);
		Vec3 want;
		if (target != null && target.isAlive() && awake) {
			Vec3 to = target.position().add(0, target.getBbHeight() * 0.5, 0);
			Vec3 off = position().subtract(to);
			Vec3 flat = new Vec3(off.x, 0, off.z);
			want = flat.lengthSqr() < 1.0e-4 ? to : to.add(flat.normalize().scale(2.6)); // hold just out of reach, head on
		} else {
			double a = tickCount * 0.025;
			want = h.add(Math.cos(a) * 6.0, 2.0 + Math.sin(a * 0.7), Math.sin(a) * 6.0);
		}
		want = clampToLair(want);
		steerTo(want, speed());
		if (target != null && awake) {
			face(target.position().subtract(position()));
		}
	}

	Vec3 clampToLair(Vec3 want) {
		Vec3 h = Vec3.atCenterOf(home);
		Vec3 off = want.subtract(h);
		Vec3 flat = new Vec3(off.x, 0, off.z);
		if (flat.length() > LEASH) {
			flat = flat.normalize().scale(LEASH);
		}
		double y = Mth.clamp(off.y, -3.0, 9.0);
		return h.add(flat.x, y, flat.z);
	}

	private void steerTo(Vec3 want, double speed) {
		Vec3 d = want.subtract(position());
		double len = d.length();
		Vec3 v;
		if (!isInWater()) {
			v = new Vec3(d.x, 0, d.z).normalize().scale(Math.min(speed * 0.5, len)).add(0, getDeltaMovement().y, 0); // stranded: flop toward it
		} else if (len < 0.4) {
			v = getDeltaMovement().scale(0.6);
		} else {
			Vec3 aim = d.scale(Math.min(speed, len) / len);
			v = getDeltaMovement().scale(0.55).add(aim.scale(0.45)); // smooth turns
		}
		setDeltaMovement(v);
		if (v.horizontalDistanceSqr() > 1.0e-3) {
			face(v);
		}
	}

	private void face(Vec3 dir) {
		if (dir.horizontalDistanceSqr() < 1.0e-5) {
			return;
		}
		float yaw = (float) (Mth.atan2(dir.z, dir.x) * (180.0 / Math.PI)) - 90.0f;
		float now = Mth.approachDegrees(getYRot(), yaw, 12.0f);
		setYRot(now);
		yBodyRot = now;
		yHeadRot = now;
	}

	/** The fight begins. */
	public void awaken(ServerLevel level) {
		if (awake) {
			return;
		}
		awake = true;
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 2.0f, 0.5f);
		for (ServerPlayer p : AtlantisClearing.playersNear(level, blockPosition(), 48)) {
			p.displayClientMessage(Component.translatable("projecthero.atlantis.charybdis.awake").withStyle(ChatFormatting.AQUA), false);
		}
	}

	/** The jaws, about two blocks ahead of its centre. */
	public Vec3 headPos() {
		Vec3 look = Vec3.directionFromRotation(0, getYRot());
		return position().add(0, getBbHeight() * 0.5, 0).add(look.scale(1.8));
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
		struck.clear();
		String clip = switch (which) {
			case MOVE_BITE -> "bite";
			case MOVE_SLAM -> "slam";
			case MOVE_VORTEX -> "vortex";
			case MOVE_SUMMON -> "summon";
			case MOVE_ROAR -> "roar";
			default -> null;
		};
		if (clip != null) {
			triggerAnim("action", clip);
		}
		switch (which) {
			case MOVE_BITE -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.4f, 0.6f);
			case MOVE_SLAM -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.HOSTILE, 2.0f, 0.5f);
			case MOVE_VORTEX -> {
				vortexCentre = position().add(0, getBbHeight() * 0.5, 0);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.CONDUIT_ATTACK_TARGET, SoundSource.HOSTILE, 2.0f, 0.5f);
				for (ServerPlayer p : AtlantisClearing.playersNear(level, blockPosition(), 32)) {
					p.displayClientMessage(Component.translatable("projecthero.atlantis.charybdis.vortex").withStyle(ChatFormatting.DARK_AQUA), true);
				}
			}
			case MOVE_SUMMON -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.HOSTILE, 1.6f, 1.2f);
			case MOVE_ROAR -> {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.0f, 0.6f);
				for (ServerPlayer p : AtlantisClearing.playersNear(level, blockPosition(), 48)) {
					p.displayClientMessage(Component.translatable("projecthero.atlantis.charybdis.roar").withStyle(ChatFormatting.RED), false);
				}
			}
			default -> {
			}
		}
		syncBusy();
	}

	private int cd(int base, int spread) {
		int v = base + random.nextInt(spread);
		return enraged() ? (int) (v * 0.7f) : v;
	}

	private void endMove() {
		move = MOVE_NONE;
		moveTicks = 0;
		syncBusy();
	}

	private void tickMove(ServerLevel level) {
		moveTicks++;
		LivingEntity t = getTarget();
		switch (move) {
			case MOVE_BITE -> tickBite(level, t);
			case MOVE_SLAM -> tickSlam(level, t);
			case MOVE_VORTEX -> tickVortex(level);
			case MOVE_SUMMON -> {
				setDeltaMovement(getDeltaMovement().scale(0.5));
				if (t != null) {
					face(t.position().subtract(position()));
				}
				if (moveTicks % 3 == 0) {
					level.sendParticles(ParticleTypes.NAUTILUS, getX(), getY() + 1.2, getZ(), 6, 1.2, 0.6, 1.2, 0.4);
				}
				if (moveTicks == SUMMON_WINDUP) {
					summon(level, enraged() ? 3 : 2);
				}
				if (moveTicks >= SUMMON_TICKS) {
					endMove();
					summonCd = cd(320, 120);
				}
			}
			case MOVE_ROAR -> {
				setDeltaMovement(getDeltaMovement().scale(0.4));
				if (moveTicks % 2 == 0) {
					level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 1.0, getZ(), 12, 1.5, 1.0, 1.5, 0.2);
				}
				if (moveTicks == ROAR_FLIP) {
					enterPhaseTwo(level);
				}
				if (moveTicks >= ROAR_TICKS) {
					endMove();
				}
			}
			default -> endMove();
		}
	}

	private void tickBite(ServerLevel level, LivingEntity t) {
		if (moveTicks < BITE_WINDUP) {
			// rear back a little, eyes on the prey
			if (t != null) {
				face(t.position().subtract(position()));
				Vec3 back = position().subtract(t.position()).normalize().scale(0.08);
				setDeltaMovement(back);
			}
			return;
		}
		if (moveTicks == BITE_WINDUP && t != null) {
			Vec3 lunge = t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(position().add(0, getBbHeight() * 0.5, 0));
			setDeltaMovement(lunge.normalize().scale(Math.min(1.1, lunge.length() * 0.35)));
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 1.6f, 0.6f);
		}
		if (moveTicks >= BITE_WINDUP && moveTicks <= BITE_WINDUP + 6) {
			Vec3 jaws = headPos();
			for (ServerPlayer p : AtlantisClearing.playersNear(level, blockPosition(), 8)) {
				if (enemy(p) && !struck.contains(p.getUUID()) && p.getBoundingBox().inflate(1.4).contains(jaws)) {
					struck.add(p.getUUID());
					p.hurt(damageSources().mobAttack(this), BITE_DAMAGE);
					p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), this);
					level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, p.getX(), p.getY() + 1, p.getZ(), 6, 0.3, 0.3, 0.3, 0.1);
				}
			}
		}
		if (moveTicks > BITE_WINDUP + 6) {
			setDeltaMovement(getDeltaMovement().scale(0.6));
		}
		if (moveTicks >= BITE_TICKS) {
			endMove();
			biteCd = cd(30, 20);
		}
	}

	private void tickSlam(ServerLevel level, LivingEntity t) {
		if (moveTicks < SLAM_WINDUP - 8) {
			setDeltaMovement(new Vec3(0, 0.22, 0)); // rise
			if (moveTicks % 3 == 0) {
				level.sendParticles(ParticleTypes.BUBBLE, getX(), getY(), getZ(), 10, 1.0, 0.3, 1.0, 0.05);
			}
		} else if (moveTicks < SLAM_WINDUP) {
			Vec3 to = t != null ? t.position() : Vec3.atBottomCenterOf(home);
			Vec3 d = clampToLair(to).subtract(position());
			setDeltaMovement(d.normalize().scale(Math.min(1.3, d.length() / Math.max(1, SLAM_WINDUP - moveTicks))));
		} else if (moveTicks == SLAM_WINDUP) {
			setDeltaMovement(Vec3.ZERO);
			slamImpact(level);
		} else {
			setDeltaMovement(getDeltaMovement().scale(0.5));
		}
		if (moveTicks >= SLAM_TICKS) {
			endMove();
			slamCd = cd(130, 50);
		}
	}

	/** The Tidal Slam's ring (test seam too). Returns how many players it struck. */
	public int slamImpact(ServerLevel level) {
		int n = 0;
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0f, 0.6f);
		for (int k = 0; k < 32; k++) {
			double a = k * Math.PI * 2 / 32;
			level.sendParticles(FOAM, getX() + Math.cos(a) * SLAM_RADIUS * 0.6, getY() + 0.3, getZ() + Math.sin(a) * SLAM_RADIUS * 0.6, 3, 0.4, 0.2, 0.4, 0.0);
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX() + Math.cos(a) * SLAM_RADIUS, getY() + 0.3, getZ() + Math.sin(a) * SLAM_RADIUS, 2, 0.2, 0.2, 0.2, 0.1);
		}
		for (ServerPlayer p : AtlantisClearing.playersNear(level, blockPosition(), SLAM_RADIUS + 1)) {
			if (!enemy(p) || p.distanceTo(this) > SLAM_RADIUS + 1) {
				continue;
			}
			p.hurt(damageSources().mobAttack(this), SLAM_DAMAGE);
			Vec3 away = p.position().subtract(position()).multiply(1, 0, 1);
			away = away.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : away.normalize();
			p.push(away.x * 1.3, 0.5, away.z * 1.3);
			p.hurtMarked = true;
			n++;
		}
		return n;
	}

	private void tickVortex(ServerLevel level) {
		setDeltaMovement(getDeltaMovement().scale(0.3));
		setYRot(getYRot() + 18f);
		yBodyRot = getYRot();
		yHeadRot = getYRot();
		int run = enraged() ? VORTEX_RUN * 3 / 2 : VORTEX_RUN;
		if (moveTicks < VORTEX_WINDUP) {
			if (moveTicks % 2 == 0) {
				spiral(level, moveTicks * 0.5, VORTEX_RADIUS * 0.5);
			}
			return;
		}
		int k = moveTicks - VORTEX_WINDUP;
		if (k % 2 == 0) {
			spiral(level, k * 0.6, VORTEX_RADIUS);
		}
		pullTick(level, k);
		if (k >= run) {
			endMove();
			vortexCd = cd(240, 80);
		}
	}

	/** One tick of the whirlpool's pull (test seam too): drags players in, tears at those in the core. Returns how many it pulled. */
	public int pullTick(ServerLevel level, int k) {
		int n = 0;
		for (ServerPlayer p : AtlantisClearing.playersNear(level, BlockPos.containing(vortexCentre), VORTEX_RADIUS + 1)) {
			if (!enemy(p) || !p.isInWater()) {
				continue; // an air bell shelters you
			}
			Vec3 to = vortexCentre.subtract(p.position().add(0, p.getBbHeight() * 0.5, 0));
			double d = to.length();
			if (d > VORTEX_RADIUS || d < 1.0e-3) {
				continue;
			}
			double pull = 0.035 + 0.075 * (1.0 - d / VORTEX_RADIUS);
			Vec3 tangent = new Vec3(-to.z, 0, to.x).normalize().scale(pull * 0.6); // it swirls as well as pulls
			p.push(to.x / d * pull + tangent.x, to.y / d * pull * 0.5, to.z / d * pull + tangent.z);
			p.hurtMarked = true;
			n++;
			if (d <= VORTEX_CORE && k % 10 == 0) {
				p.hurt(damageSources().mobAttack(this), 3f);
				p.setAirSupply(Math.max(-19, p.getAirSupply() - 40));
			}
		}
		return n;
	}

	private void spiral(ServerLevel level, double a, double r) {
		for (int arm = 0; arm < 3; arm++) {
			for (int i = 0; i < 6; i++) {
				double rr = r * (i + 1) / 6.0;
				double b = a + arm * Math.PI * 2 / 3 + i * 0.5;
				level.sendParticles(ParticleTypes.BUBBLE, vortexCentre.x + Math.cos(b) * rr, vortexCentre.y - 1.5 + i * 0.4, vortexCentre.z + Math.sin(b) * rr,
						1, 0.05, 0.05, 0.05, 0.0);
			}
		}
		level.sendParticles(FOAM, vortexCentre.x, vortexCentre.y, vortexCentre.z, 3, 0.6, 1.2, 0.6, 0.0);
	}

	/** Call of the Deep (test seam): up to {@code count} guardians (and in phase 2 a soldier), never past the cap. */
	public int summon(ServerLevel level, int count) {
		int raised = 0;
		for (int i = 0; i < count && minions.size() < MAX_MINIONS; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			Vec3 at = clampToLair(position().add(Math.cos(a) * 5, 1.0, Math.sin(a) * 5));
			BlockPos spot = BlockPos.containing(at);
			if (!level.getFluidState(spot).isSource() && !level.getBlockState(spot).isAir()) {
				spot = blockPosition().above();
			}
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
		vortexCd = Math.min(vortexCd, 60);
		level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 3, 1.0, 0.5, 1.0, 0.0);
		for (ServerPlayer p : AtlantisClearing.playersNear(level, blockPosition(), 8)) {
			if (enemy(p)) {
				Vec3 away = p.position().subtract(position()).normalize();
				p.push(away.x, 0.4, away.z);
				p.hurtMarked = true;
			}
		}
	}

	static boolean enemy(Player p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator();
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
		super.die(source);
		triggerAnim("action", "death");
		syncBusy();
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
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_DEATH, SoundSource.HOSTILE, 2.5f, 0.5f);
			if (!reported) {
				reported = true;
				AtlantisClearing.bossDefeated(server, home != null ? home : blockPosition());
			}
		}
	}

	@Override
	protected void tickDeath() {
		++deathTime;
		setDeltaMovement(0, -0.03, 0);
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		if (deathTime % 3 == 0) {
			server.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 1.0, getZ(), 10, 1.2, 0.6, 1.2, 0.1);
		}
		if (deathTime >= DEATH_TICKS && !isRemoved()) {
			server.sendParticles(ParticleTypes.BUBBLE_POP, getX(), getY() + 1.0, getZ(), 120, 1.6, 1.0, 1.6, 0.1);
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.CONDUIT_DEACTIVATE, SoundSource.HOSTILE, 2.5f, 0.5f);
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
			tag.put("LairHome", NbtUtils.writeBlockPos(home));
		}
		tag.putByte("BeastPhase", (byte) phase());
		tag.putBoolean("Awake", awake);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		NbtUtils.readBlockPos(tag, "LairHome").ifPresent(this::setHome);
		int phase = Math.max(1, Math.min(2, tag.getByte("BeastPhase")));
		entityData.set(DATA_PHASE, (byte) phase);
		if (phase == 2) {
			bar.setColor(BossEvent.BossBarColor.RED);
			bar.setName(Component.translatable("projecthero.atlantis.charybdis.enraged_bar").withStyle(ChatFormatting.RED));
		}
		awake = tag.getBoolean("Awake");
	}

	// ---------------------------------------------------------------- GeckoLib

	public static final String[] ACTION_CLIPS = { "bite", "slam", "vortex", "summon", "roar", "death" };

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		AnimationController<CharybdisBoss> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
		for (String name : ACTION_CLIPS) {
			action.triggerableAnim(name, RawAnimation.begin().thenPlay("animation.charybdis." + name));
		}
		controllers.add(action);
		controllers.add(new AnimationController<>(this, "main", 6, this::mainPredicate));
	}

	private PlayState mainPredicate(AnimationState<CharybdisBoss> state) {
		if (isDeadOrDying() || entityData.get(DATA_BUSY)) {
			return PlayState.STOP;
		}
		boolean moving = state.getLimbSwingAmount() > 0.08f; // the client's deltaMovement isn't synced; the walk animation is
		return state.setAndContinue(RawAnimation.begin().thenLoop(moving ? "animation.charybdis.swim" : "animation.charybdis.idle"));
	}
}
