package com.projecthero.mod.leviathan.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.leviathan.LeviathanClearing;
import com.projecthero.mod.leviathan.LeviathanGuards;
import com.projecthero.mod.leviathan.LeviathanMod;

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
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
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
 * v0.18.7: <b>the Bone Leviathan</b> -- Leviathan's Graveyard's boss: the monster itself, raised by its cult. A colossal
 * skeletal sea serpent rising out of the heart pool at the centre of the Heart Cavern (its own GeckoLib body: a horned
 * skull with a hinged jaw, eight neck vertebrae with rib-spines, two bone flippers, and the reawakened heart glowing in
 * its chest cage). It never leaves its pool; it turns to follow its target. {@link #MAX_HEALTH} health.
 *
 * <ul>
 * <li><b>Whirlpool</b>: 1.5 s of churning, then 4 s of a maelstrom out to {@link #WHIRL_RADIUS}: everyone in it is
 * dragged round and in toward the pool; within {@link #WHIRL_CORE} of it, 5 every half second + Slowness. Sprint out.</li>
 * <li><b>Bone-Spear Volley</b>: 1 s rearing back, then five jagged rib spears (seven when the heart wakes) fanned at its
 * target, {@link BoneSpearEntity#DAMAGE} each. Strafe.</li>
 * <li><b>Crushing Jaw Lunge</b>: the head rears for 1.1 s while a line of bubbles marks the path (locked at half way), then
 * the skull slams down it {@link #LUNGE_REACH} blocks: 14 + thrown. Step off the line.</li>
 * <li><b>Call the Cult</b>: two drowned cultists rise from the heart pool (three when the heart wakes; at most
 * {@link #MAX_MINIONS}).</li>
 * <li>A bite (10) when someone stands at its base.</li>
 * </ul>
 * <b>The heart wakes</b> at half health: 2.5 s of rage (immune) ending in a shockwave; its heart burns red, the volley gets
 * seven spears, the maelstrom pulls harder and its cooldowns shorten.
 *
 * <p>Tier 4 boss caps: no single hit takes more than {@link #HIT_CAP} health (it can't be one-shot), its own hits stay at
 * 14 or less. Shared {@link BossThreat} table (switches to whoever hurts it most), boss bar within {@link #BAR_RANGE}.
 * Death (a 3.5 s collapse into the pool) clears the graveyard ({@link LeviathanClearing#bossDefeated}). No static state.
 */
public class BoneLeviathanBoss extends Monster implements GeoEntity {
	public static final double MAX_HEALTH = 1150.0;
	public static final float HIT_CAP = 60.0f;
	public static final double BAR_RANGE = 48.0;
	public static final double WAKE_RANGE = 24.0;
	public static final double WHIRL_RADIUS = 15.0;
	public static final double WHIRL_CORE = 4.0;
	public static final double LUNGE_REACH = 11.0;
	public static final double LUNGE_WIDTH = 1.7;
	public static final double BITE_RANGE = 5.5;
	public static final int MAX_MINIONS = 4;
	public static final int DEATH_TICKS = 70;

	public static final byte MOVE_NONE = 0;
	public static final byte MOVE_WHIRL = 1;
	public static final byte MOVE_VOLLEY = 2;
	public static final byte MOVE_LUNGE = 3;
	public static final byte MOVE_SUMMON = 4;
	public static final byte MOVE_BITE = 5;
	public static final byte MOVE_RAGE = 6;

	public static final int WHIRL_WINDUP = 30;
	public static final int WHIRL_RUN = 80;
	public static final int VOLLEY_WINDUP = 20;
	public static final int VOLLEY_TICKS = 40;
	public static final int LUNGE_LOCK = 12;
	public static final int LUNGE_WINDUP = 22;
	public static final int LUNGE_TICKS = 44;
	public static final int SUMMON_WINDUP = 30;
	public static final int SUMMON_TICKS = 40;
	public static final int BITE_WINDUP = 10;
	public static final int BITE_TICKS = 20;
	public static final int RAGE_SNAP = 30;
	public static final int RAGE_TICKS = 50;

	private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(BoneLeviathanBoss.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> DATA_BUSY = SynchedEntityData.defineId(BoneLeviathanBoss.class, EntityDataSerializers.BOOLEAN);
	private static final DustParticleOptions TEAL = new DustParticleOptions(new Vector3f(0.25f, 0.88f, 0.78f), 1.6f);
	private static final DustParticleOptions HEART = new DustParticleOptions(new Vector3f(0.95f, 0.25f, 0.3f), 1.6f);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final BossThreat threat = new BossThreat(this).range(40).holdWhile(() -> this.move != MOVE_NONE);
	private final ServerBossEvent bar = new ServerBossEvent(
			Component.translatable("entity.projecthero.bone_leviathan").withStyle(s -> s.withColor(LeviathanMod.COLOUR)),
			BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Set<ServerPlayer> viewers = new HashSet<>();
	private final List<UUID> minions = new ArrayList<>();
	private final Set<UUID> struck = new HashSet<>();
	private BlockPos home;
	private boolean awake;
	private boolean reported;

	byte move;
	int moveTicks;
	int whirlCd = 120;
	int volleyCd = 50;
	int lungeCd = 80;
	int summonCd = 220;
	int biteCd;
	private Vec3 lungeDir = new Vec3(0, 0, 1);
	public int movesUsed;
	/** Spears thrown so far (tests). */
	public int spearsThrown;

	public BoneLeviathanBoss(EntityType<? extends BoneLeviathanBoss> type, Level level) {
		super(type, level);
		this.xpReward = 550;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.ATTACK_DAMAGE, 10.0)
				.add(Attributes.ARMOR, 14.0)
				.add(Attributes.ARMOR_TOUGHNESS, 8.0)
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
		// no HurtByTargetGoal: the shared threat table decides who it fights; no movement goals: it never leaves its pool
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	// ---------------------------------------------------------------- state

	public int phase() {
		return entityData.get(DATA_PHASE);
	}

	/** Client + server: the heart has woken (phase 2, red heart). */
	public boolean heartAwake() {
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

	public Vec3 lungeDir() {
		return lungeDir;
	}

	// ---------------------------------------------------------------- damage

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean bypass = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		if (move == MOVE_RAGE && !bypass) {
			return false;
		}
		if (source.is(DamageTypeTags.IS_DROWNING)) {
			return false;
		}
		if (!bypass) {
			amount = Math.min(amount, HIT_CAP); // Tier 4 cap: no one-shots
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt && level() instanceof ServerLevel server) {
			threat.record(source, amount);
			if (!awake) {
				awaken(server);
			}
			if (phase() == 1 && isAlive() && getHealth() <= getMaxHealth() * 0.5f && move != MOVE_RAGE) {
				startMove(MOVE_RAGE);
			}
		}
		return hurt;
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return !effect.is(MobEffects.WITHER) && !effect.is(MobEffects.POISON) && !effect.is(MobEffects.LEVITATION) && super.canBeAffected(effect);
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
	public void push(double x, double y, double z) {
		// rooted in its pool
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
		stayHome();
		threat.tick();
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f));
		if (tickCount % 10 == 0) {
			refreshViewers(server);
			minions.removeIf(id -> !(server.getEntity(id) instanceof LivingEntity l) || !l.isAlive());
		}
		if (tickCount % 4 == 0) {
			server.sendParticles(heartAwake() ? HEART : TEAL, getX(), getY() + 4.4, getZ(), 1, 0.4, 0.4, 0.4, 0.0); // the heart's glow
		}
		LivingEntity target = getTarget();
		if (!awake && target != null && target.isAlive() && distanceToSqr(target) < WAKE_RANGE * WAKE_RANGE && hasLineOfSight(target)) {
			awaken(server);
		}
		whirlCd = Math.max(0, whirlCd - 1);
		volleyCd = Math.max(0, volleyCd - 1);
		lungeCd = Math.max(0, lungeCd - 1);
		summonCd = Math.max(0, summonCd - 1);
		biteCd = Math.max(0, biteCd - 1);
		if (move != MOVE_NONE) {
			tickMove(server);
			syncBusy();
			return;
		}
		syncBusy();
		if (target != null) {
			turnToward(target.position(), 8f);
		}
		if (!awake || target == null || !target.isAlive()) {
			return;
		}
		double d = horizontalTo(target);
		if (biteCd == 0 && d < BITE_RANGE) {
			startMove(MOVE_BITE);
		} else if (whirlCd == 0 && d < WHIRL_RADIUS) {
			startMove(MOVE_WHIRL);
		} else if (lungeCd == 0 && d < LUNGE_REACH + 1) {
			startMove(MOVE_LUNGE);
		} else if (summonCd == 0 && minions.size() < MAX_MINIONS) {
			startMove(MOVE_SUMMON);
		} else if (volleyCd == 0 && hasLineOfSight(target)) {
			startMove(MOVE_VOLLEY);
		}
	}

	/** Test seam: one server AI step now (tickCount advances too, as in a real tick). */
	public void stepForTest(int ticks) {
		for (int i = 0; i < ticks; i++) {
			tickCount++;
			customServerAiStep();
		}
	}

	private double horizontalTo(Entity e) {
		double dx = e.getX() - getX(), dz = e.getZ() - getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** Rooted: drifted or shoved off its pool, it is pulled straight back. */
	private void stayHome() {
		getNavigation().stop();
		Vec3 h = Vec3.atBottomCenterOf(home);
		double dx = getX() - h.x, dz = getZ() - h.z;
		if (dx * dx + dz * dz > 1.0 || Math.abs(getY() - h.y) > 3.0) {
			moveTo(h.x, h.y, h.z, getYRot(), 0f);
		}
		setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
	}

	/** Swings the whole body round toward {@code at}, at most {@code step} degrees a tick. */
	private void turnToward(Vec3 at, float step) {
		double dx = at.x - getX(), dz = at.z - getZ();
		if (dx * dx + dz * dz < 1.0e-4) {
			return;
		}
		float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
		float yaw = Mth.approachDegrees(getYRot(), want, step);
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
	}

	/** The fight begins: a roar. */
	public void awaken(ServerLevel level) {
		if (awake) {
			return;
		}
		awake = true;
		triggerAnim("action", "roar");
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 2.0f, 0.5f);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.0f, 0.6f);
		for (ServerPlayer p : LeviathanClearing.playersNear(level, blockPosition(), 48)) {
			p.displayClientMessage(Component.translatable("projecthero.leviathan.boss.awake").withStyle(s -> s.withColor(LeviathanMod.COLOUR)), false);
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
		struck.clear();
		String clip = switch (which) {
			case MOVE_WHIRL -> "whirlpool";
			case MOVE_VOLLEY -> "volley";
			case MOVE_LUNGE -> "lunge";
			case MOVE_SUMMON -> "summon";
			case MOVE_BITE -> "bite";
			case MOVE_RAGE -> "rage";
			default -> null;
		};
		if (clip != null) {
			triggerAnim("action", clip);
		}
		LivingEntity t = getTarget();
		lungeDir = aimAt(t);
		switch (which) {
			case MOVE_WHIRL -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.HOSTILE, 2.0f, 0.5f);
			case MOVE_VOLLEY -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.SKELETON_AMBIENT, SoundSource.HOSTILE, 2.0f, 0.4f);
			case MOVE_LUNGE -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.0f, 0.5f);
			case MOVE_SUMMON -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.DROWNED_AMBIENT_WATER, SoundSource.HOSTILE, 2.0f, 0.5f);
			case MOVE_RAGE -> {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 3.0f, 0.6f);
				for (ServerPlayer p : LeviathanClearing.playersNear(level, blockPosition(), 48)) {
					p.displayClientMessage(Component.translatable("projecthero.leviathan.boss.heart").withStyle(ChatFormatting.RED), false);
				}
			}
			default -> {
			}
		}
		syncBusy();
	}

	private Vec3 aimAt(LivingEntity t) {
		Vec3 aim = t != null ? t.position().subtract(position()).multiply(1, 0, 1) : getLookAngle().multiply(1, 0, 1);
		return aim.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : aim.normalize();
	}

	private int cd(int base, int spread) {
		int v = base + random.nextInt(spread);
		return heartAwake() ? (int) (v * 0.7f) : v;
	}

	private void tickMove(ServerLevel level) {
		moveTicks++;
		LivingEntity t = getTarget();
		switch (move) {
			case MOVE_WHIRL -> tickWhirl(level);
			case MOVE_VOLLEY -> tickVolley(level, t);
			case MOVE_LUNGE -> tickLunge(level, t);
			case MOVE_SUMMON -> {
				if (moveTicks % 3 == 0) {
					level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 0.6, getZ(), 10, 2.2, 0.3, 2.2, 0.05);
				}
				if (moveTicks == SUMMON_WINDUP) {
					summon(level, heartAwake() ? 3 : 2);
				}
				if (moveTicks >= SUMMON_TICKS) {
					endMove();
					summonCd = cd(340, 120);
				}
			}
			case MOVE_BITE -> {
				if (t != null) {
					turnToward(t.position(), 20f);
				}
				if (moveTicks == BITE_WINDUP && t != null && t.isAlive() && horizontalTo(t) < BITE_RANGE + 1 && Math.abs(t.getY() - getY()) < 9) {
					t.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
					Vec3 away = t.position().subtract(position()).multiply(1, 0, 1).normalize();
					t.push(away.x * 1.0, 0.4, away.z * 1.0);
					t.hurtMarked = true;
					level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 1.6f, 0.6f);
				}
				if (moveTicks >= BITE_TICKS) {
					endMove();
					biteCd = cd(40, 20);
				}
			}
			case MOVE_RAGE -> tickRage(level);
			default -> endMove();
		}
	}

	private void endMove() {
		move = MOVE_NONE;
		moveTicks = 0;
	}

	/** The maelstrom's pull at the moment (stronger once the heart wakes). */
	public double whirlPull() {
		return heartAwake() ? 0.05 : 0.036;
	}

	private void tickWhirl(ServerLevel level) {
		double y = getY() + 1.0;
		if (moveTicks < WHIRL_WINDUP) {
			if (moveTicks % 2 == 0) {
				double a = moveTicks * 0.45;
				for (int k = 0; k < 4; k++) {
					double b = a + k * Math.PI / 2, r = 2.5 + moveTicks * 0.12;
					level.sendParticles(ParticleTypes.SPLASH, getX() + Math.cos(b) * r, y, getZ() + Math.sin(b) * r, 3, 0.1, 0.1, 0.1, 0.1);
				}
			}
			return;
		}
		int k = moveTicks - WHIRL_WINDUP;
		if (k % 2 == 0) {
			for (int arm = 0; arm < 4; arm++) {
				for (int i = 0; i < 14; i++) {
					double r = 1.5 + i * (WHIRL_RADIUS - 1.5) / 14;
					double a = arm * Math.PI / 2 + k * 0.22 - r * 0.32;
					double px = getX() + Math.cos(a) * r, pz = getZ() + Math.sin(a) * r;
					level.sendParticles(i % 3 == 0 ? TEAL : ParticleTypes.SPLASH, px, y - 0.6 + (i % 2) * 0.4, pz, 1, 0.1, 0.05, 0.1, 0.0);
					if (i % 4 == 1) {
						level.sendParticles(ParticleTypes.BUBBLE_POP, px, y, pz, 1, 0.1, 0.2, 0.1, 0.01);
					}
				}
			}
		}
		if (k % 20 == 0) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_ULTRA_RARE, SoundSource.HOSTILE, 1.6f, 0.6f);
		}
		double pull = whirlPull();
		for (Player p : level.getEntitiesOfClass(Player.class, new AABB(getX() - WHIRL_RADIUS, getY() - 3, getZ() - WHIRL_RADIUS,
				getX() + WHIRL_RADIUS, getY() + 10, getZ() + WHIRL_RADIUS), BoneLeviathanBoss::enemy)) {
			Vec3 to = new Vec3(getX() - p.getX(), 0, getZ() - p.getZ());
			double d = to.length();
			if (d > WHIRL_RADIUS || d < 1.0e-3) {
				continue;
			}
			Vec3 in = to.scale(1 / d);
			Vec3 round = new Vec3(-in.z, 0, in.x);
			Vec3 v = p.getDeltaMovement().add(in.scale(pull)).add(round.scale(pull * 0.9));
			double inward = v.x * in.x + v.z * in.z;
			if (inward > 0.4) {
				v = v.subtract(in.scale(inward - 0.4)); // never faster than a run inward: it can be outswum
			}
			p.setDeltaMovement(v);
			p.hurtMarked = true;
			if (d < WHIRL_CORE && k % 10 == 0) {
				p.hurt(damageSources().mobAttack(this), 5f);
				p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), this);
			}
		}
		if (k >= WHIRL_RUN) {
			endMove();
			whirlCd = cd(220, 80);
		}
	}

	private void tickVolley(ServerLevel level, LivingEntity t) {
		if (t != null) {
			turnToward(t.position(), 10f);
		}
		if (moveTicks < VOLLEY_WINDUP) {
			if (moveTicks % 3 == 0) {
				level.sendParticles(TEAL, getX(), getY() + 6.5, getZ(), 6, 0.8, 0.6, 0.8, 0.0);
			}
			return;
		}
		int n = heartAwake() ? 7 : 5;
		int k = moveTicks - VOLLEY_WINDUP;
		if (k % 2 == 0 && k / 2 < n) {
			int i = k / 2;
			Vec3 from = new Vec3(getX(), getY() + 6.6, getZ()).add(lungeDir.scale(2.0));
			Vec3 at = t != null && t.isAlive() ? t.position().add(0, t.getBbHeight() * 0.5, 0) : from.add(lungeDir.scale(10));
			Vec3 dir = at.subtract(from).normalize();
			double spread = Math.toRadians((i - (n - 1) / 2.0) * 9.0);
			Vec3 fanned = new Vec3(dir.x * Math.cos(spread) - dir.z * Math.sin(spread), dir.y, dir.x * Math.sin(spread) + dir.z * Math.cos(spread));
			BoneSpearEntity.launch(level, this, from, fanned, 1.3);
			spearsThrown++;
			level.playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 1.4f, 0.6f);
		}
		if (moveTicks >= VOLLEY_TICKS) {
			endMove();
			volleyCd = cd(90, 50);
		}
	}

	/** Players inside the lunge's strip from its base out to {@link #LUNGE_REACH} along {@code dir}. */
	public List<Player> inLungePath(ServerLevel level, Vec3 dir) {
		List<Player> out = new ArrayList<>();
		for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(LUNGE_REACH + 2, 4, LUNGE_REACH + 2), BoneLeviathanBoss::enemy)) {
			double rx = p.getX() - getX(), rz = p.getZ() - getZ();
			double along = rx * dir.x + rz * dir.z;
			double side = Math.abs(rx * dir.z - rz * dir.x);
			if (along > -1 && along < LUNGE_REACH && side < LUNGE_WIDTH + p.getBbWidth() * 0.5 && p.getY() > getY() - 2 && p.getY() < getY() + 9) {
				out.add(p);
			}
		}
		return out;
	}

	private void tickLunge(ServerLevel level, LivingEntity t) {
		if (moveTicks < LUNGE_LOCK) {
			lungeDir = aimAt(t); // tracks its target for the first half of the wind-up...
			turnToward(position().add(lungeDir), 30f);
		}
		if (moveTicks < LUNGE_WINDUP) {
			if (moveTicks >= LUNGE_LOCK - 4 && moveTicks % 2 == 0) { // ...then the bubble line marks the locked path
				for (double s = 2; s < LUNGE_REACH; s += 1.0) {
					level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX() + lungeDir.x * s, getY() + 1.1, getZ() + lungeDir.z * s, 1, 0.3, 0.05, 0.3, 0.0);
					level.sendParticles(TEAL, getX() + lungeDir.x * s, getY() + 1.2, getZ() + lungeDir.z * s, 1, 0.2, 0.02, 0.2, 0.0);
				}
			}
			return;
		}
		if (moveTicks <= LUNGE_WINDUP + 4) {
			if (moveTicks == LUNGE_WINDUP) {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2f, 0.5f);
				for (double s = 2; s < LUNGE_REACH; s += 0.8) {
					level.sendParticles(ParticleTypes.SPLASH, getX() + lungeDir.x * s, getY() + 1.4, getZ() + lungeDir.z * s, 6, 0.4, 0.3, 0.4, 0.2);
				}
			}
			for (Player p : inLungePath(level, lungeDir)) {
				if (struck.add(p.getUUID())) {
					p.hurt(damageSources().mobAttack(this), 14f);
					p.push(lungeDir.x * 1.6, 0.55, lungeDir.z * 1.6);
					p.hurtMarked = true;
				}
			}
		}
		if (moveTicks >= LUNGE_TICKS) {
			endMove();
			lungeCd = cd(110, 50);
		}
	}

	private void tickRage(ServerLevel level) {
		if (moveTicks < RAGE_SNAP && moveTicks % 3 == 0) {
			level.sendParticles(HEART, getX(), getY() + 4.4, getZ(), 10, 0.6, 0.6, 0.6, 0.0);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2.0f, 0.7f);
		}
		if (moveTicks == RAGE_SNAP) {
			entityData.set(DATA_PHASE, (byte) 2);
			bar.setColor(BossEvent.BossBarColor.RED);
			bar.setName(Component.translatable("projecthero.leviathan.boss.heart_bar").withStyle(ChatFormatting.RED));
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 3.0f, 0.5f);
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 3, getZ(), 1, 0, 0, 0, 0);
			level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 1, getZ(), 120, 5, 0.5, 5, 0.4);
			for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(9, 3, 9), BoneLeviathanBoss::enemy)) {
				p.hurt(damageSources().mobAttack(this), 6f);
				Vec3 away = p.position().subtract(position()).multiply(1, 0, 1).normalize();
				p.push(away.x * 1.6, 0.6, away.z * 1.6);
				p.hurtMarked = true;
			}
			whirlCd = Math.min(whirlCd, 40);
		}
		if (moveTicks >= RAGE_TICKS) {
			endMove();
		}
	}

	/** Calls up to {@code count} cultists out of the heart pool (never past {@link #MAX_MINIONS}). Returns how many. */
	public int summon(ServerLevel level, int count) {
		int raised = 0;
		for (int i = 0; i < count && minions.size() < MAX_MINIONS; i++) {
			BlockPos spot = LeviathanGuards.findSpot(level, blockPosition().above(2), 5, 9, random);
			if (spot == null) {
				continue;
			}
			LeviathanGuards.Role role = i == 2 ? LeviathanGuards.Role.BONEMASK : LeviathanGuards.Role.CULTIST;
			Mob m = LeviathanGuards.spawn(level, role, spot, random.nextFloat() * 360f, 16);
			if (m != null) {
				m.removeTag(LeviathanGuards.TAG); // a summon, not one of the dungeon's posted guards
				LeviathanGuards.rise(level, spot);
				minions.add(m.getUUID());
				if (getTarget() != null) {
					m.setTarget(getTarget());
				}
				raised++;
			}
		}
		return raised;
	}

	public int liveMinions() {
		return minions.size();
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
					LeviathanGuards.rise(server, m.blockPosition());
					m.discard();
				}
			}
			minions.clear();
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_DEATH, SoundSource.HOSTILE, 2.5f, 0.5f);
			if (!reported) {
				reported = true;
				LeviathanClearing.bossDefeated(server, home != null ? home : blockPosition());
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
			server.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 1, getZ(), 10, 1.5, 0.5, 1.5, 0.05);
			server.sendParticles(TEAL, getX(), getY() + 4.4, getZ(), 4, 0.5, 0.5, 0.5, 0.0);
		}
		if (deathTime >= DEATH_TICKS && !isRemoved()) {
			server.sendParticles(ParticleTypes.GLOW, getX(), getY() + 3, getZ(), 120, 1.5, 3.0, 1.5, 0.1);
			server.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 1, getZ(), 120, 3, 0.5, 3, 0.3);
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.SKELETON_DEATH, SoundSource.HOSTILE, 2.5f, 0.4f);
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
		return SoundEvents.SKELETON_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ELDER_GUARDIAN_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.5f;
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
			tag.put("LeviathanHome", NbtUtils.writeBlockPos(home));
		}
		tag.putByte("HeartPhase", (byte) phase());
		tag.putBoolean("Awake", awake);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		NbtUtils.readBlockPos(tag, "LeviathanHome").ifPresent(this::setHome);
		int phase = Math.max(1, Math.min(2, tag.getByte("HeartPhase")));
		entityData.set(DATA_PHASE, (byte) phase);
		if (phase == 2) {
			bar.setColor(BossEvent.BossBarColor.RED);
			bar.setName(Component.translatable("projecthero.leviathan.boss.heart_bar").withStyle(ChatFormatting.RED));
		}
		awake = tag.getBoolean("Awake");
	}

	// ---------------------------------------------------------------- GeckoLib

	public static final String[] ACTION_CLIPS = { "whirlpool", "volley", "lunge", "summon", "bite", "rage", "roar", "death" };

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		AnimationController<BoneLeviathanBoss> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
		for (String name : ACTION_CLIPS) {
			action.triggerableAnim(name, RawAnimation.begin().thenPlay("animation.bone_leviathan." + name));
		}
		controllers.add(action);
		controllers.add(new AnimationController<>(this, "main", 6, this::mainPredicate));
	}

	private PlayState mainPredicate(AnimationState<BoneLeviathanBoss> state) {
		if (isDeadOrDying() || entityData.get(DATA_BUSY)) {
			return PlayState.STOP;
		}
		return state.setAndContinue(RawAnimation.begin().thenLoop(heartAwake() ? "animation.bone_leviathan.idle_rage" : "animation.bone_leviathan.idle"));
	}
}
