package com.projecthero.mod.hellgate.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.hellgate.HellGateClearing;
import com.projecthero.mod.hellgate.HellGateGuards;
import com.projecthero.mod.hellgate.item.HellGateItems;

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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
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
 * v0.18.7: <b>Mephisto, Lord of the Hell Gate</b> -- the Hell Gate's boss (Tier 4, the same caps as Ankhatep and Admiral
 * Kestrel: 1100 health, 14 armour, 8 toughness). A 3.4-block GeckoLib demon lord: crimson skin, swept horns, a high-collared
 * black-and-crimson cloak, a contract-rune chest, a hellfire orb in his left hand, a barbed tail.
 *
 * <ul>
 * <li><b>Hellfire Brand</b> ({@link #BRAND_WINDUP}-tick tell): burning rings under every player near him (and spares
 * around them), then each erupts -- {@link #BRAND_DAMAGE} + fire inside {@link #BRAND_RADIUS}. Move off the ring.</li>
 * <li><b>Chains of Damnation</b>: soul-fire chains lash up to 3 (5) players in sight -- {@link #CHAINS_DAMAGE}, Slowness II and a
 * yank toward him.</li>
 * <li><b>Soul Drain</b>: a {@link #DRAIN_TICKS}-tick channel; every {@link #DRAIN_EVERY} ticks it tears {@link #DRAIN_DAMAGE}
 * (magic) from each player within {@link #DRAIN_RANGE} and heals him {@link #DRAIN_HEAL} each. {@link #DRAIN_BREAK} damage
 * during the channel breaks it and staggers him. A Ghost Rider's soul is already spoken for: draining one burns <i>him</i>.</li>
 * <li><b>Summon the Damned</b>: 2 (3) demons and damned claw up out of the floor (at most {@link #MAX_MINIONS}).</li>
 * <li><b>Claw</b>: within 4 blocks, 12 + a shove.</li>
 * <li><b>True Form</b> at half health ({@link #RISE_TICKS} ticks, immune): a hellfire nova, phase 2 (faster, cooldowns x0.7,
 * more brands and chains), the bar turns red.</li>
 * </ul>
 *
 * <p><b>Ghost Rider</b>: the Spirit of Vengeance's hellfire was his to begin with, and it burns him -- every hit from a
 * transformed Ghost Rider deals x{@link #GR_FULL_MULT} (full Spirit) or x{@link #GR_HALF_MULT} (Half Spirit), a Penance Stare
 * judges him for {@link #PENANCE_DAMAGE} and staggers him {@link #PENANCE_STAGGER} ticks; he hates his Rider (extra threat).
 * Every Ghost Rider who wounded him gets a {@code torn_contract} when he falls.
 *
 * <p>Shared {@link BossThreat} table (switches to whoever hurts him most), leashed to {@link #ARENA} blocks round his throne,
 * boss bar within {@link #BAR_RANGE}. Death: a {@link #DEATH_TICKS}-tick sink into hellfire, minions burn away,
 * {@link HellGateClearing#lordDefeated}. No static state (viewers, minions, Riders are instance fields).
 */
public class MephistoBoss extends Monster implements GeoEntity {
	public static final double MAX_HEALTH = 1100.0;
	public static final double ARENA = 18.0;
	public static final double BAR_RANGE = 48.0;
	public static final int MAX_MINIONS = 4;
	public static final int DEATH_TICKS = 60;
	public static final float STAGGER_MULT = 1.5f;

	public static final float GR_FULL_MULT = 1.5f;
	public static final float GR_HALF_MULT = 1.25f;
	public static final float GR_THREAT_BONUS = 0.5f;
	public static final float PENANCE_DAMAGE = 40f;
	public static final int PENANCE_STAGGER = 60;

	public static final byte MOVE_NONE = 0;
	public static final byte MOVE_BRAND = 1;
	public static final byte MOVE_CHAINS = 2;
	public static final byte MOVE_DRAIN = 3;
	public static final byte MOVE_SUMMON = 4;
	public static final byte MOVE_CLAW = 5;
	public static final byte MOVE_RISE = 6;

	public static final int BRAND_WINDUP = 24;
	public static final int BRAND_TICKS = 34;
	public static final double BRAND_RADIUS = 2.2;
	public static final float BRAND_DAMAGE = 10f;
	public static final int CHAINS_WINDUP = 16;
	public static final int CHAINS_TICKS = 30;
	public static final double CHAINS_RANGE = 20.0;
	public static final float CHAINS_DAMAGE = 7f;
	public static final int DRAIN_WINDUP = 10;
	public static final int DRAIN_TICKS = 60;
	public static final int DRAIN_EVERY = 10;
	public static final double DRAIN_RANGE = 14.0;
	public static final float DRAIN_DAMAGE = 2f;
	public static final float DRAIN_HEAL = 4f;
	public static final float DRAIN_BACKLASH = 8f;
	public static final float DRAIN_BREAK = 60f;
	public static final int DRAIN_STAGGER = 40;
	public static final int SUMMON_WINDUP = 30;
	public static final int SUMMON_TICKS = 40;
	public static final int CLAW_WINDUP = 10;
	public static final int CLAW_TICKS = 18;
	public static final int RISE_TICKS = 50;
	public static final int RISE_SNAP = 30;
	public static final float NOVA_DAMAGE = 6f;

	private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(MephistoBoss.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> DATA_BUSY = SynchedEntityData.defineId(MephistoBoss.class, EntityDataSerializers.BOOLEAN);
	private static final DustParticleOptions HELLFIRE = new DustParticleOptions(new Vector3f(1.0f, 0.35f, 0.05f), 1.6f);
	private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.55f, 0.02f, 0.04f), 1.4f);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final BossThreat threat = new BossThreat(this).range(48).holdWhile(() -> this.move != MOVE_NONE);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.mephisto").withStyle(s -> s.withColor(0xFF5A1E)),
			BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Set<ServerPlayer> viewers = new HashSet<>();
	private final List<UUID> minions = new ArrayList<>();
	private final Set<UUID> riders = new HashSet<>();
	private final List<Vec3> brands = new ArrayList<>();
	private final List<Integer> chained = new ArrayList<>();
	private BlockPos home;
	private boolean awake;
	private boolean reported;
	private int stagger;
	private float drainTaken;

	byte move;
	int moveTicks;
	int brandCd = 60;
	int chainsCd = 40;
	int drainCd = 160;
	int summonCd = 220;
	int clawCd;
	public int movesUsed;

	public MephistoBoss(EntityType<? extends MephistoBoss> type, Level level) {
		super(type, level);
		this.xpReward = 500;
		setPersistenceRequired();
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

	public boolean staggered() {
		return stagger > 0;
	}

	public List<Vec3> brands() {
		return List.copyOf(brands);
	}

	public int liveMinions() {
		return minions.size();
	}

	/** The Ghost Riders who have wounded him (UUIDs). */
	public Set<UUID> riders() {
		return Set.copyOf(riders);
	}

	/** Is {@code p} a transformed Ghost Rider (the hellfire that burns him)? */
	public static boolean isRider(Entity p) {
		return p instanceof Player player && GhostRider.hasPower(player) && GhostRider.transformed(player);
	}

	/** The multiplier a hit from {@code attacker} gets on him. */
	public static float riderMultiplier(Entity attacker) {
		if (!isRider(attacker)) {
			return 1f;
		}
		return GhostRider.fullSpirit((Player) attacker) ? GR_FULL_MULT : GR_HALF_MULT;
	}

	// ---------------------------------------------------------------- damage

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (move == MOVE_RISE && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		Entity attacker = source.getEntity();
		float mult = riderMultiplier(attacker);
		amount *= mult;
		if (stagger > 0) {
			amount *= STAGGER_MULT;
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt && level() instanceof ServerLevel server) {
			threat.record(source, amount);
			if (mult > 1f && attacker instanceof ServerPlayer rider) {
				riders.add(rider.getUUID());
				threat.add(rider, amount * GR_THREAT_BONUS); // he wants his Rider back
				server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 2.0, getZ(), 10, 0.5, 0.8, 0.5, 0.03);
			}
			if (!awake) {
				awaken(server);
			}
			if (move == MOVE_DRAIN) {
				drainTaken += amount;
				if (drainTaken >= DRAIN_BREAK) {
					endMove();
					drainCd = cd(260, 80);
					startStagger(server, DRAIN_STAGGER);
				}
			}
			if (phase() == 1 && isAlive() && getHealth() <= getMaxHealth() * 0.5f && move != MOVE_RISE) {
				startMove(MOVE_RISE);
			}
		}
		return hurt;
	}

	/** The Penance Stare judged him (called by the Ghost Rider's Penance Stare after it lands). */
	public void penance(ServerPlayer rider) {
		if (!(level() instanceof ServerLevel server) || !isAlive()) {
			return;
		}
		riders.add(rider.getUUID());
		if (move != MOVE_RISE) {
			endMove();
			startStagger(server, PENANCE_STAGGER);
		}
		for (ServerPlayer p : HellGateClearing.playersNear(server, blockPosition(), 48)) {
			p.displayClientMessage(Component.translatable("projecthero.hellgate.mephisto.penance").withStyle(ChatFormatting.AQUA), false);
		}
	}

	private void startStagger(ServerLevel level, int ticks) {
		stagger = Math.max(stagger, ticks);
		triggerAnim("action", "stagger");
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 1.5f, 0.6f);
		level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 2, getZ(), 30, 0.8, 1.0, 0.8, 0.06);
		syncBusy();
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return !effect.is(MobEffects.WITHER) && !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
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
		if (tickCount % 4 == 0) {
			server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.1, getZ(), 1, 0.5, 0.0, 0.5, 0.01);
		}
		LivingEntity target = getTarget();
		if (!awake && target != null && target.isAlive() && distanceToSqr(target) < 20 * 20 && hasLineOfSight(target)) {
			awaken(server);
		}
		brandCd = Math.max(0, brandCd - 1);
		chainsCd = Math.max(0, chainsCd - 1);
		drainCd = Math.max(0, drainCd - 1);
		summonCd = Math.max(0, summonCd - 1);
		clawCd = Math.max(0, clawCd - 1);
		if (stagger > 0) {
			stagger--;
			getNavigation().stop();
			setDeltaMovement(0, getDeltaMovement().y, 0);
			if (tickCount % 5 == 0) {
				server.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight() + 0.2, getZ(), 4, 0.4, 0.1, 0.4, 0.0);
			}
			syncBusy();
			return;
		}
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
		if (clawCd == 0 && d < 4.0) {
			startMove(MOVE_CLAW);
		} else if (drainCd == 0 && d < DRAIN_RANGE - 2) {
			startMove(MOVE_DRAIN);
		} else if (brandCd == 0) {
			startMove(MOVE_BRAND);
		} else if (chainsCd == 0 && d > 5 && d < CHAINS_RANGE && hasLineOfSight(target)) {
			startMove(MOVE_CHAINS);
		} else if (summonCd == 0 && minions.size() < MAX_MINIONS) {
			startMove(MOVE_SUMMON);
		}
	}

	/** Test seam: one server AI step now (tickCount advances too, as in a real tick). */
	public void stepForTest(int ticks) {
		for (int i = 0; i < ticks; i++) {
			tickCount++;
			customServerAiStep();
		}
	}

	/** Walks toward his target, never past his arena round the throne. */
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
		if (off.length() > ARENA - 0.5) {
			want = h.add(off.normalize().scale(ARENA - 0.5));
		}
		if (want.distanceToSqr(position()) > 2.5 * 2.5) {
			getNavigation().moveTo(want.x, h.y, want.z, phase() == 1 ? 1.0 : 1.2);
		} else {
			getNavigation().stop();
		}
		if (fromHome > ARENA + 12) {
			moveTo(h.x, h.y, h.z, getYRot(), 0f); // dragged far away: back to the throne
		}
	}

	/** The fight begins. */
	public void awaken(ServerLevel level) {
		if (awake) {
			return;
		}
		awake = true;
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.4f, 0.5f);
		boolean rider = false;
		for (ServerPlayer p : HellGateClearing.playersNear(level, blockPosition(), 48)) {
			rider |= isRider(p) || GhostRider.hasPower(p);
		}
		String key = rider ? "projecthero.hellgate.mephisto.awake_rider" : "projecthero.hellgate.mephisto.awake";
		for (ServerPlayer p : HellGateClearing.playersNear(level, blockPosition(), 48)) {
			p.displayClientMessage(Component.translatable(key).withStyle(s -> s.withColor(0xFF5A1E)), false);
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
		drainTaken = 0f;
		getNavigation().stop();
		String clip = switch (which) {
			case MOVE_BRAND -> "brand";
			case MOVE_CHAINS -> "chains";
			case MOVE_DRAIN -> "drain";
			case MOVE_SUMMON -> "summon";
			case MOVE_CLAW -> "claw";
			case MOVE_RISE -> "rise";
			default -> null;
		};
		if (clip != null) {
			triggerAnim("action", clip);
		}
		switch (which) {
			case MOVE_BRAND -> {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 2.0f, 0.4f);
				placeBrands(level);
			}
			case MOVE_CHAINS -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 2.0f, 0.5f);
			case MOVE_DRAIN -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 2.0f, 0.4f);
			case MOVE_SUMMON -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.6f, 0.5f);
			case MOVE_RISE -> {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.6f, 0.6f);
				for (ServerPlayer p : HellGateClearing.playersNear(level, blockPosition(), 48)) {
					p.displayClientMessage(Component.translatable("projecthero.hellgate.mephisto.rise").withStyle(ChatFormatting.RED), false);
				}
			}
			default -> {
			}
		}
		syncBusy();
	}

	private int cd(int base, int spread) {
		int v = base + random.nextInt(spread);
		return phase() >= 2 ? (int) (v * 0.7f) : v;
	}

	/** A ring under every player near him, plus spares round them (more in phase 2). */
	private void placeBrands(ServerLevel level) {
		brands.clear();
		int spares = phase() >= 2 ? 2 : 1;
		for (ServerPlayer p : HellGateClearing.playersNear(level, blockPosition(), 24)) {
			if (!enemy(p)) {
				continue;
			}
			brands.add(p.position());
			for (int i = 0; i < spares; i++) {
				double a = random.nextDouble() * Math.PI * 2;
				double r = 3.5 + random.nextDouble() * 2.5;
				brands.add(p.position().add(Math.cos(a) * r, 0, Math.sin(a) * r));
			}
		}
		if (brands.isEmpty()) {
			LivingEntity t = getTarget();
			if (t != null) {
				brands.add(t.position());
			}
		}
	}

	private void tickMove(ServerLevel level) {
		moveTicks++;
		getNavigation().stop();
		setDeltaMovement(0, getDeltaMovement().y, 0);
		LivingEntity t = getTarget();
		if (t != null) {
			getLookControl().setLookAt(t, 30f, 30f);
		}
		switch (move) {
			case MOVE_BRAND -> tickBrand(level);
			case MOVE_CHAINS -> tickChains(level);
			case MOVE_DRAIN -> tickDrain(level);
			case MOVE_SUMMON -> {
				if (moveTicks % 3 == 0) {
					level.sendParticles(HELLFIRE, getX(), getY() + 3.0, getZ(), 6, 0.6, 0.4, 0.6, 0.0);
				}
				if (moveTicks == SUMMON_WINDUP) {
					summon(level, phase() >= 2 ? 3 : 2);
				}
				if (moveTicks >= SUMMON_TICKS) {
					endMove();
					summonCd = cd(320, 120);
				}
			}
			case MOVE_CLAW -> {
				if (moveTicks == CLAW_WINDUP && t != null && t.isAlive() && distanceTo(t) < 4.6) {
					t.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
					Vec3 away = t.position().subtract(position()).multiply(1, 0, 1).normalize();
					t.push(away.x * 0.9, 0.35, away.z * 0.9);
					t.hurtMarked = true;
					if (!t.fireImmune()) {
						t.igniteForSeconds(3);
					}
					level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 1.2f, 0.6f);
				}
				if (moveTicks >= CLAW_TICKS) {
					endMove();
					clawCd = cd(30, 20);
				}
			}
			case MOVE_RISE -> tickRise(level);
			default -> endMove();
		}
	}

	private void endMove() {
		move = MOVE_NONE;
		moveTicks = 0;
		chained.clear();
	}

	private void tickBrand(ServerLevel level) {
		if (moveTicks < BRAND_WINDUP) {
			if (moveTicks % 2 == 0) {
				for (Vec3 b : brands) {
					for (int k = 0; k < 10; k++) {
						double a = k * Math.PI * 2 / 10 + moveTicks * 0.15;
						level.sendParticles(ParticleTypes.FLAME, b.x + Math.cos(a) * BRAND_RADIUS, b.y + 0.1, b.z + Math.sin(a) * BRAND_RADIUS, 1, 0, 0, 0, 0);
					}
					level.sendParticles(ParticleTypes.SMALL_FLAME, b.x, b.y + 0.1, b.z, 3, BRAND_RADIUS * 0.4, 0.0, BRAND_RADIUS * 0.4, 0.0);
				}
			}
			if (moveTicks % 6 == 0) {
				level.sendParticles(HELLFIRE, getX(), getY() + 2.4, getZ(), 6, 0.3, 0.3, 0.3, 0.0);
			}
			return;
		}
		if (moveTicks == BRAND_WINDUP) {
			erupt(level);
		}
		if (moveTicks >= BRAND_TICKS) {
			endMove();
			brandCd = cd(90, 50);
		}
	}

	/** Every brand erupts. Returns the players hit (tests). */
	public int erupt(ServerLevel level) {
		int hit = 0;
		Set<UUID> struck = new HashSet<>();
		for (Vec3 b : brands) {
			for (int i = 0; i < 4; i++) {
				level.sendParticles(ParticleTypes.FLAME, b.x, b.y + 0.5 + i * 0.8, b.z, 10, 0.5, 0.4, 0.5, 0.04);
			}
			level.sendParticles(ParticleTypes.LAVA, b.x, b.y + 0.5, b.z, 6, 0.6, 0.2, 0.6, 0.0);
			level.playSound(null, b.x, b.y, b.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.9f, 0.6f);
			for (ServerPlayer p : HellGateClearing.playersNear(level, BlockPos.containing(b), BRAND_RADIUS + 2)) {
				double dx = p.getX() - b.x, dz = p.getZ() - b.z;
				if (!enemy(p) || struck.contains(p.getUUID()) || dx * dx + dz * dz > BRAND_RADIUS * BRAND_RADIUS || Math.abs(p.getY() - b.y) > 3) {
					continue;
				}
				struck.add(p.getUUID());
				p.hurt(damageSources().mobAttack(this), BRAND_DAMAGE);
				p.igniteForSeconds(4);
				p.push(0, 0.5, 0);
				p.hurtMarked = true;
				hit++;
			}
		}
		return hit;
	}

	private void tickChains(ServerLevel level) {
		if (moveTicks < CHAINS_WINDUP) {
			if (moveTicks % 3 == 0) {
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 2.2, getZ(), 6, 0.6, 0.4, 0.6, 0.02);
			}
			return;
		}
		if (moveTicks == CHAINS_WINDUP) {
			lash(level);
		}
		Vec3 hand = position().add(0, 2.2, 0);
		for (int id : chained) {
			if (level.getEntity(id) instanceof LivingEntity e && e.isAlive()) {
				Vec3 to = e.position().add(0, e.getBbHeight() * 0.55, 0);
				double len = hand.distanceTo(to);
				Vec3 dir = to.subtract(hand).normalize();
				for (double s = 0; s < len; s += 0.5) {
					Vec3 at = hand.add(dir.scale(s));
					level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
				}
			}
		}
		if (moveTicks >= CHAINS_TICKS) {
			endMove();
			chainsCd = cd(70, 40);
		}
	}

	/** The chains strike. Returns the players hit (tests). */
	public int lash(ServerLevel level) {
		chained.clear();
		int max = phase() >= 2 ? 5 : 3;
		List<ServerPlayer> in = HellGateClearing.playersNear(level, blockPosition(), CHAINS_RANGE);
		in.sort((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this)));
		for (ServerPlayer p : in) {
			if (chained.size() >= max) {
				break;
			}
			if (!enemy(p) || !hasLineOfSight(p)) {
				continue;
			}
			chained.add(p.getId());
			p.hurt(damageSources().mobAttack(this), CHAINS_DAMAGE);
			p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), this);
			Vec3 pull = position().subtract(p.position()).multiply(1, 0, 1);
			if (pull.lengthSqr() > 1.0e-4) {
				pull = pull.normalize().scale(Math.min(1.4, 0.25 + pull.length() * 0.08));
				p.setDeltaMovement(pull.x, 0.35, pull.z);
				p.hurtMarked = true;
			}
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1.5f, 0.5f);
		}
		return chained.size();
	}

	private void tickDrain(ServerLevel level) {
		if (moveTicks % 2 == 0) {
			double a = moveTicks * 0.3;
			level.sendParticles(ParticleTypes.SOUL, getX() + Math.cos(a) * 1.2, getY() + 2.0, getZ() + Math.sin(a) * 1.2, 1, 0, 0.1, 0, 0.01);
		}
		if (moveTicks > DRAIN_WINDUP && (moveTicks - DRAIN_WINDUP) % DRAIN_EVERY == 0) {
			drainPulse(level);
		}
		if (moveTicks >= DRAIN_TICKS) {
			endMove();
			drainCd = cd(260, 80);
		}
	}

	/** One pulse of the Soul Drain. Returns the players drained (tests). */
	public int drainPulse(ServerLevel level) {
		int n = 0;
		Vec3 chest = position().add(0, 2.0, 0);
		for (ServerPlayer p : HellGateClearing.playersNear(level, blockPosition(), DRAIN_RANGE)) {
			if (!enemy(p) || !hasLineOfSight(p)) {
				continue;
			}
			Vec3 from = p.position().add(0, 1.0, 0);
			Vec3 dir = chest.subtract(from);
			double len = dir.length();
			dir = dir.normalize();
			if (GhostRider.hasPower(p)) {
				// the Rider's soul already belongs to the Spirit of Vengeance: the drain recoils into him as hellfire
				for (double s = 0; s < len; s += 0.6) {
					Vec3 at = from.add(dir.scale(s));
					level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0.0);
				}
				super.hurt(damageSources().magic(), DRAIN_BACKLASH);
				p.displayClientMessage(Component.translatable("projecthero.hellgate.mephisto.drain_rider").withStyle(ChatFormatting.AQUA), true);
				continue;
			}
			for (double s = 0; s < len; s += 0.6) {
				Vec3 at = from.add(dir.scale(s));
				level.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0.0);
				level.sendParticles(BLOOD, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0.0);
			}
			if (p.hurt(damageSources().indirectMagic(this, this), DRAIN_DAMAGE)) {
				heal(DRAIN_HEAL);
				n++;
			}
		}
		return n;
	}

	private void tickRise(ServerLevel level) {
		if (moveTicks < RISE_SNAP) {
			if (moveTicks % 2 == 0) {
				level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.6, getZ(), 12, 0.7, 1.4, 0.7, 0.04);
			}
			return;
		}
		if (moveTicks == RISE_SNAP) {
			setPhase(2);
			level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.0, getZ(), 120, 3.0, 0.5, 3.0, 0.15);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 2.0, getZ(), 60, 2.0, 1.0, 2.0, 0.1);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6f, 0.5f);
			for (ServerPlayer p : HellGateClearing.playersNear(level, blockPosition(), 8)) {
				if (!enemy(p)) {
					continue;
				}
				p.hurt(damageSources().mobAttack(this), NOVA_DAMAGE);
				p.igniteForSeconds(5);
				Vec3 away = p.position().subtract(position()).multiply(1, 0, 1).normalize();
				p.push(away.x * 1.4, 0.6, away.z * 1.4);
				p.hurtMarked = true;
			}
		}
		if (moveTicks >= RISE_TICKS) {
			endMove();
		}
	}

	/** Phase 1 / 2: speed, bar colour, name. */
	public void setPhase(int phase) {
		entityData.set(DATA_PHASE, (byte) phase);
		var speed = getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.setBaseValue(phase >= 2 ? 0.32 : 0.26);
		}
		if (phase >= 2) {
			bar.setColor(BossEvent.BossBarColor.RED);
			bar.setName(Component.translatable("projecthero.hellgate.mephisto.true_bar").withStyle(ChatFormatting.RED));
		}
	}

	/** Raises up to {@code n} demons / damned round him (never past {@link #MAX_MINIONS}). Returns how many. */
	public int summon(ServerLevel level, int n) {
		int raised = 0;
		for (int i = 0; i < n && minions.size() < MAX_MINIONS; i++) {
			BlockPos spot = HellGateGuards.findSpot(level, blockPosition(), 3, 7, random);
			if (spot == null) {
				continue;
			}
			Mob m = HellGateGuards.spawn(level, i % 2 == 0 ? HellGateGuards.Role.DEMON : HellGateGuards.Role.DAMNED, spot, random.nextFloat() * 360f, 20);
			if (m != null) {
				HellGateGuards.hellRise(level, spot);
				minions.add(m.getUUID());
				if (getTarget() != null) {
					m.setTarget(getTarget());
				}
				raised++;
			}
		}
		return raised;
	}

	static boolean enemy(Player p) {
		return p.isAlive() && !p.isCreative() && !p.isSpectator();
	}

	private void syncBusy() {
		boolean busy = move != MOVE_NONE || stagger > 0 || isDeadOrDying();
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
		getNavigation().stop();
		triggerAnim("action", "death");
		syncBusy();
		bar.removeAllPlayers();
		viewers.clear();
		if (level() instanceof ServerLevel server) {
			for (UUID id : minions) {
				if (server.getEntity(id) instanceof Mob m && m.isAlive()) {
					HellGateGuards.hellRise(server, m.blockPosition());
					m.discard();
				}
			}
			minions.clear();
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 2.0f, 0.5f);
			giveRiderRewards(server);
			if (!reported) {
				reported = true;
				HellGateClearing.lordDefeated(server, home != null ? home : blockPosition());
			}
		}
	}

	/** Every Ghost Rider who wounded him gets a Torn Contract (in hand if there is room, else at their feet). Returns how many. */
	public int giveRiderRewards(ServerLevel level) {
		int n = 0;
		for (UUID id : riders) {
			if (level.getPlayerByUUID(id) instanceof ServerPlayer p && p.distanceToSqr(this) < 96 * 96) {
				if (p.getInventory().contains(s -> s.is(HellGateItems.TORN_CONTRACT))) {
					continue; // v0.18.7 dungeon resets: one contract at a time -- a reset Mephisto doesn't hand out a second
				}
				ItemStack contract = new ItemStack(HellGateItems.TORN_CONTRACT);
				if (!p.getInventory().add(contract)) {
					level.addFreshEntity(new ItemEntity(level, p.getX(), p.getY() + 0.5, p.getZ(), contract));
				}
				p.displayClientMessage(Component.translatable("projecthero.hellgate.mephisto.rider_reward").withStyle(ChatFormatting.AQUA), false);
				n++;
			}
		}
		return n;
	}

	@Override
	protected void tickDeath() {
		++deathTime;
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		if (deathTime % 2 == 0) {
			server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.6, getZ(), 10, 0.6, 1.2, 0.6, 0.03);
			server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 2.4, getZ(), 2, 0.5, 0.6, 0.5, 0.01);
		}
		if (deathTime >= DEATH_TICKS && !isRemoved()) {
			server.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.2, getZ(), 160, 0.8, 1.4, 0.8, 0.2);
			server.sendParticles(ParticleTypes.SOUL, getX(), getY() + 2, getZ(), 40, 0.6, 1.0, 0.6, 0.08);
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0f, 0.5f);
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
		return SoundEvents.BLAZE_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PIGLIN_BRUTE_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WITHER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.45f;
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
			tag.put("GateHome", NbtUtils.writeBlockPos(home));
		}
		tag.putByte("LordPhase", (byte) phase());
		tag.putBoolean("Awake", awake);
		long[] ids = new long[riders.size() * 2];
		int i = 0;
		for (UUID id : riders) {
			ids[i++] = id.getMostSignificantBits();
			ids[i++] = id.getLeastSignificantBits();
		}
		tag.putLongArray("Riders", ids);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		NbtUtils.readBlockPos(tag, "GateHome").ifPresent(this::setHome);
		setPhase(Math.max(1, Math.min(2, tag.getByte("LordPhase"))));
		awake = tag.getBoolean("Awake");
		riders.clear();
		long[] ids = tag.getLongArray("Riders");
		for (int i = 0; i + 1 < ids.length; i += 2) {
			riders.add(new UUID(ids[i], ids[i + 1]));
		}
	}

	// ---------------------------------------------------------------- GeckoLib

	public static final String[] ACTION_CLIPS = { "brand", "chains", "drain", "summon", "claw", "rise", "stagger", "death" };

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		AnimationController<MephistoBoss> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
		for (String name : ACTION_CLIPS) {
			action.triggerableAnim(name, RawAnimation.begin().thenPlay("animation.mephisto." + name));
		}
		controllers.add(action);
		controllers.add(new AnimationController<>(this, "main", 5, this::mainPredicate));
	}

	private PlayState mainPredicate(AnimationState<MephistoBoss> state) {
		if (isDeadOrDying() || entityData.get(DATA_BUSY)) {
			return PlayState.STOP;
		}
		if (state.getLimbSwingAmount() > 0.04f) {
			return state.setAndContinue(RawAnimation.begin().thenLoop("animation.mephisto.walk"));
		}
		return state.setAndContinue(RawAnimation.begin().thenLoop("animation.mephisto.idle"));
	}
}
