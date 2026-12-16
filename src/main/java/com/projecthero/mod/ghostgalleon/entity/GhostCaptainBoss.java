package com.projecthero.mod.ghostgalleon.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.ghostgalleon.GalleonEntityTypes;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * v0.18.7 Ghost Galleon: <b>Captain Mordecai Vane</b>, the ghost captain -- the wreck's mini-boss, waiting in his dry stern cabin. A
 * tall player-model ghost in a tricorne and a rotted captain's coat (glowing eyes), gilded cutlass. {@link #MAX_HEALTH} HP. Shared
 * {@link BossThreat} table: whoever hurts him most gets his attention (no HurtByTargetGoal).
 * <ul>
 *   <li><b>Cutlass Combo</b> ({@link #CUTLASS}): three quick slashes in a cone in front of him (four in his second phase).</li>
 *   <li><b>Cannon Call</b> ({@link #CANNON}): he points his blade and marks the floor under up to three foes with a ring of smoke; a
 *   moment later the drowned guns fire and each mark bursts ({@link #CANNON_DAMAGE}). Move off the ring.</li>
 *   <li><b>Curse of Drowning</b> ({@link #CURSE}): his target (every foe near him in phase 2) starts losing breath fast for
 *   {@link #CURSE_TICKS} ticks -- deadly underwater, only winding in the air, halved by Water Breathing or Conduit Power.</li>
 *   <li><b>All Hands</b> ({@link #SUMMON}): calls up two Ghost Pirates (three in phase 2), never more than {@link #CREW_CAP} near him.</li>
 *   <li>At half health he roars ({@link #ROAR}, untouchable for the moment) and fights faster: shorter cooldowns, a fourth slash.</li>
 * </ul>
 * Drops the last Captain's Log Page and his Cursed Doubloon ({@code loot_table/entities/ghost_captain.json}). Instance state only.
 */
public class GhostCaptainBoss extends Monster {
	private static final EntityDataAccessor<Byte> DATA_ACTION = SynchedEntityData.defineId(GhostCaptainBoss.class, EntityDataSerializers.BYTE);
	public static final byte NONE = 0, CUTLASS = 1, CANNON = 2, CURSE = 3, SUMMON = 4, ROAR = 5;

	public static final double MAX_HEALTH = 300.0;
	public static final double BAR_RANGE = 40.0;
	public static final int HOME_RADIUS = 18;
	public static final int CREW_CAP = 5;
	public static final float CANNON_DAMAGE = 10.0f;
	public static final double CANNON_RADIUS = 2.5;
	public static final int CANNON_FUSE = 30;
	public static final int CURSE_TICKS = 120;
	/** Breath taken per tick by the curse (on top of the normal underwater loss; a player recovers 4 a tick in the air). */
	public static final int CURSE_DRAIN = 6;

	private final BossThreat threat = new BossThreat(this).range(40).holdWhile(this::busy);
	private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projecthero.ghost_captain").withStyle(ChatFormatting.DARK_AQUA),
			BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Set<ServerPlayer> viewers = new HashSet<>();
	/** Cursed foes and the ticks of curse they have left. */
	private final Map<LivingEntity, Integer> cursed = new IdentityHashMap<>();
	private final List<Vec3> marks = new ArrayList<>();

	private BlockPos home;
	private boolean secondPhase;
	private int moveTicks;
	private int comboCd = 30, cannonCd = 80, curseCd = 140, summonCd = 200;
	/** Client: the tick the current action started (the model poses from it). */
	public float actionStartTick;

	public GhostCaptainBoss(EntityType<? extends GhostCaptainBoss> type, Level level) {
		super(type, level);
		this.moveControl = new FlyingMoveControl(this, 20, true);
		GhostFlight.setUp(this);
		this.xpReward = 120;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.ATTACK_DAMAGE, 10.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.FLYING_SPEED, 0.22)
				.add(Attributes.ARMOR, 8.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
				.add(Attributes.FOLLOW_RANGE, 40.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ACTION, NONE);
	}

	public byte action() {
		return entityData.get(DATA_ACTION);
	}

	public boolean busy() {
		return action() != NONE;
	}

	public boolean secondPhase() {
		return secondPhase;
	}

	public BossThreat threat() {
		return threat;
	}

	public List<Vec3> cannonMarks() {
		return marks;
	}

	public boolean isCursed(LivingEntity e) {
		return cursed.containsKey(e);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (DATA_ACTION.equals(accessor)) {
			actionStartTick = tickCount;
		}
	}

	/** Where he haunts (the cabin); he never strays more than {@link #HOME_RADIUS} from it. */
	public void setHome(BlockPos pos) {
		home = pos.immutable();
		restrictTo(home, HOME_RADIUS);
	}

	public BlockPos home() {
		return home;
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return GhostFlight.navigation(this, level);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true) {
			@Override
			public boolean canUse() {
				return !busy() && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return !busy() && super.canContinueToUse();
			}
		});
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 16f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
		setDropChance(EquipmentSlot.MAINHAND, 0f);
		return out;
	}

	@Override
	public void travel(Vec3 input) {
		GhostFlight.travel(this, input);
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
	public boolean isAlliedTo(Entity other) {
		return GhostFlight.isCrew(other) || super.isAlliedTo(other);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() != null && source.getEntity() != this && GhostFlight.isCrew(source.getEntity())) {
			return false;
		}
		if (action() == ROAR && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false; // the phase change
		}
		boolean hurt = super.hurt(source, amount);
		if (hurt && !level().isClientSide()) {
			threat.record(source, amount);
		}
		return hurt;
	}

	// ------------------------------------------------------------------------------------------------ AI

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		LivingEntity t = threat.tick();
		if (t != null && t != getTarget()) {
			setTarget(t);
		}
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f));
		if (tickCount % 10 == 0) {
			refreshViewers(server);
		}
		tickCurses(server);
		comboCd--;
		cannonCd--;
		curseCd--;
		summonCd--;
		if (!secondPhase && getHealth() <= getMaxHealth() * 0.5f && !busy()) {
			start(ROAR);
		}
		if (busy()) {
			moveTicks++;
			getNavigation().stop();
			LivingEntity tt = getTarget();
			if (tt != null) {
				getLookControl().setLookAt(tt, 30f, 30f);
			}
			tickMove(server, action(), moveTicks);
			return;
		}
		if (t == null) {
			t = getTarget();
		}
		if (t == null || !t.isAlive()) {
			return;
		}
		double d = distanceTo(t);
		if (summonCd <= 0 && crewNear() < CREW_CAP) {
			start(SUMMON);
		} else if (curseCd <= 0 && d < 14) {
			start(CURSE);
		} else if (cannonCd <= 0 && d < 24) {
			start(CANNON);
		} else if (comboCd <= 0 && d < 3.5) {
			start(CUTLASS);
		}
	}

	/** Starts a move now (the AI's choice; the tests call it too). */
	public void start(byte action) {
		entityData.set(DATA_ACTION, action);
		moveTicks = 0;
		getNavigation().stop();
		if (level() instanceof ServerLevel server) {
			onStart(server, action);
		}
	}

	private void end() {
		entityData.set(DATA_ACTION, NONE);
	}

	private void onStart(ServerLevel level, byte action) {
		switch (action) {
			case CANNON -> {
				marks.clear();
				for (LivingEntity f : foes(20)) {
					if (marks.size() >= 3) {
						break;
					}
					marks.add(f.position());
				}
				if (marks.isEmpty() && getTarget() != null) {
					marks.add(getTarget().position());
				}
				level.playSound(null, blockPosition(), SoundEvents.PILLAGER_CELEBRATE, SoundSource.HOSTILE, 1.4f, 0.5f);
				say(level, "entity.projecthero.ghost_captain.cannon");
			}
			case CURSE -> {
				level.playSound(null, blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 0.6f, 0.8f);
				say(level, "entity.projecthero.ghost_captain.curse");
			}
			case SUMMON -> {
				level.playSound(null, blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.4f, 0.6f);
				say(level, "entity.projecthero.ghost_captain.summon");
			}
			case ROAR -> {
				level.playSound(null, blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1.4f, 1.3f);
				say(level, "entity.projecthero.ghost_captain.phase");
			}
			default -> {
			}
		}
	}

	private void tickMove(ServerLevel level, byte action, int ticks) {
		switch (action) {
			case CUTLASS -> {
				int slashes = secondPhase ? 4 : 3;
				if (ticks % 8 == 6 && ticks / 8 < slashes) {
					slash(level);
				}
				if (ticks >= slashes * 8 + 4) {
					comboCd = secondPhase ? 30 : 45;
					end();
				}
			}
			case CANNON -> {
				if (ticks < CANNON_FUSE) {
					if (ticks % 3 == 0) {
						for (Vec3 m : marks) {
							ring(level, m, CANNON_RADIUS);
						}
					}
					if (ticks == 6) {
						swing(InteractionHand.MAIN_HAND, true);
					}
				} else if (ticks == CANNON_FUSE) {
					for (Vec3 m : marks) {
						fireCannon(level, m);
					}
					marks.clear();
				} else if (ticks >= CANNON_FUSE + 8) {
					cannonCd = secondPhase ? 90 : 140;
					end();
				}
			}
			case CURSE -> {
				if (ticks % 2 == 0) {
					level.sendParticles(new DustParticleOptions(new Vector3f(0.3f, 0.95f, 0.75f), 1.4f), getX(), getY() + 1.6, getZ(), 6, 0.5, 0.4, 0.5, 0);
				}
				if (ticks == 14) {
					if (secondPhase) {
						for (LivingEntity f : foes(12)) {
							curse(f);
						}
					} else if (getTarget() != null && BossTargets.isVictim(this, getTarget())) {
						curse(getTarget());
					}
				}
				if (ticks >= 22) {
					curseCd = secondPhase ? 160 : 240;
					end();
				}
			}
			case SUMMON -> {
				if (ticks % 2 == 0) {
					level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.2, getZ(), 6, 1.4, 0.1, 1.4, 0.01);
				}
				if (ticks == 20) {
					summonCrew(level, secondPhase ? 3 : 2);
				}
				if (ticks >= 28) {
					summonCd = secondPhase ? 320 : 420;
					end();
				}
			}
			case ROAR -> {
				if (ticks % 2 == 0) {
					level.sendParticles(ParticleTypes.SCULK_SOUL, getX(), getY() + 1.2, getZ(), 8, 0.8, 0.8, 0.8, 0.05);
				}
				if (ticks >= 30) {
					secondPhase = true;
					comboCd = 10;
					cannonCd = 40;
					summonCd = Math.min(summonCd, 60);
					end();
				}
			}
			default -> end();
		}
	}

	private void slash(ServerLevel level) {
		swing(InteractionHand.MAIN_HAND, true);
		level.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.0f, 0.7f);
		Vec3 look = flatLook();
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + look.x * 1.6, getY() + 1.1, getZ() + look.z * 1.6, 1, 0, 0, 0, 0);
		float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.75f;
		for (LivingEntity f : foes(4.5)) {
			if (inCone(f, 3.4, 110)) {
				f.hurt(damageSources().mobAttack(this), dmg);
				f.knockback(0.3, -look.x, -look.z);
			}
		}
	}

	private void fireCannon(ServerLevel level, Vec3 m) {
		level.playSound(null, BlockPos.containing(m), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6f, 0.7f);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, m.x, m.y + 0.5, m.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, m.x, m.y + 0.5, m.z, 20, 0.8, 0.5, 0.8, 0.05);
		for (LivingEntity f : level.getEntitiesOfClass(LivingEntity.class, new AABB(m, m).inflate(CANNON_RADIUS + 0.5), this::victim)) {
			if (f.position().distanceTo(m) <= CANNON_RADIUS + f.getBbWidth() * 0.5) {
				f.hurt(damageSources().mobAttack(this), CANNON_DAMAGE);
				Vec3 push = f.position().subtract(m).multiply(1, 0, 1);
				push = push.lengthSqr() < 1e-4 ? new Vec3(0, 0, 0) : push.normalize();
				f.push(push.x * 0.6, 0.45, push.z * 0.6);
				f.hurtMarked = true;
			}
		}
	}

	private static void ring(ServerLevel level, Vec3 c, double r) {
		for (int i = 0; i < 16; i++) {
			double a = i * Math.PI * 2 / 16;
			level.sendParticles(ParticleTypes.SMOKE, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0, 0.02, 0, 0);
		}
		level.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.1, c.z, 2, 0.2, 0, 0.2, 0);
	}

	/** Puts the curse of drowning on {@code e} (restarts it). */
	public void curse(LivingEntity e) {
		cursed.put(e, CURSE_TICKS);
		e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CURSE_TICKS, 0, false, true));
		if (e instanceof Player p) {
			p.displayClientMessage(Component.translatable("entity.projecthero.ghost_captain.cursed").withStyle(ChatFormatting.DARK_AQUA), true);
		}
	}

	private void tickCurses(ServerLevel level) {
		Iterator<Map.Entry<LivingEntity, Integer>> it = cursed.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<LivingEntity, Integer> en = it.next();
			LivingEntity e = en.getKey();
			int left = en.getValue() - 1;
			if (left <= 0 || !e.isAlive() || e.isRemoved() || e.level() != level) {
				it.remove();
				continue;
			}
			en.setValue(left);
			boolean warded = e.hasEffect(MobEffects.WATER_BREATHING) || e.hasEffect(MobEffects.CONDUIT_POWER);
			int drain = warded ? CURSE_DRAIN / 2 : CURSE_DRAIN;
			int air = e.getAirSupply() - drain;
			if (air <= -20) {
				air = 0;
				e.hurt(damageSources().drown(), 2.0f);
			}
			e.setAirSupply(air);
			if (left % 4 == 0) {
				level.sendParticles(ParticleTypes.BUBBLE, e.getX(), e.getEyeY(), e.getZ(), 4, 0.2, 0.1, 0.2, 0.05);
				level.sendParticles(ParticleTypes.SOUL, e.getX(), e.getEyeY() + 0.2, e.getZ(), 1, 0.2, 0.1, 0.2, 0.01);
			}
		}
	}

	private void summonCrew(ServerLevel level, int n) {
		for (int i = 0; i < n && crewNear() < CREW_CAP; i++) {
			GhostPirate p = GalleonEntityTypes.GHOST_PIRATE.create(level);
			if (p == null) {
				return;
			}
			double a = random.nextDouble() * Math.PI * 2;
			double x = getX() + Math.cos(a) * 2.0, z = getZ() + Math.sin(a) * 2.0;
			p.moveTo(x, getY() + 0.2, z, getYRot(), 0f);
			if (!level.noCollision(p)) {
				p.moveTo(getX(), getY() + 0.2, getZ(), getYRot(), 0f);
			}
			p.finalizeSpawn(level, level.getCurrentDifficultyAt(p.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
			p.setTarget(getTarget());
			if (home != null) {
				p.restrictTo(home, HOME_RADIUS);
			}
			level.addFreshEntity(p);
			level.sendParticles(ParticleTypes.SOUL, x, getY() + 1.0, z, 16, 0.3, 0.6, 0.3, 0.03);
		}
	}

	/** Ghost Pirates within 16 blocks. */
	public int crewNear() {
		return level().getEntitiesOfClass(GhostPirate.class, getBoundingBox().inflate(16), Entity::isAlive).size();
	}

	private List<LivingEntity> foes(double r) {
		return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r), this::victim);
	}

	private boolean victim(LivingEntity e) {
		return e != this && e.isAlive() && !GhostFlight.isCrew(e) && BossTargets.isVictim(this, e);
	}

	private Vec3 flatLook() {
		double r = Math.toRadians(getYRot());
		return new Vec3(-Math.sin(r), 0, Math.cos(r));
	}

	private boolean inCone(LivingEntity e, double range, double degrees) {
		Vec3 d = e.position().subtract(position()).multiply(1, 0, 1);
		double len = d.length();
		if (len > range + e.getBbWidth() * 0.5) {
			return false;
		}
		return len < 1.0 || d.normalize().dot(flatLook()) >= Math.cos(Math.toRadians(degrees / 2));
	}

	private void say(ServerLevel level, String key) {
		Component line = Component.translatable(key).withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC);
		for (ServerPlayer p : viewers) {
			p.displayClientMessage(line, true);
		}
	}

	// ------------------------------------------------------------------------------------------------ bar, death, save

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

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel server) {
			Component line = Component.translatable("entity.projecthero.ghost_captain.defeated").withStyle(ChatFormatting.DARK_AQUA);
			for (ServerPlayer p : viewers) {
				p.displayClientMessage(line, false);
			}
			server.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.0, getZ(), 60, 0.6, 1.0, 0.6, 0.06);
		}
		cleanUp();
	}

	@Override
	public void remove(RemovalReason reason) {
		super.remove(reason);
		cleanUp();
	}

	private void cleanUp() {
		bar.removeAllPlayers();
		viewers.clear();
		cursed.clear();
		marks.clear();
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.DROWNED_AMBIENT_WATER;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.VEX_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.WARDEN_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.6f;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide() && tickCount % 5 == 0) {
			level().addParticle(isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.SOUL, getRandomX(0.6), getY() + random.nextDouble() * 2.0,
					getRandomZ(0.6), 0, 0.02, 0);
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (home != null) {
			tag.putLong("GalleonHome", home.asLong());
		}
		tag.putBoolean("SecondPhase", secondPhase);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("GalleonHome")) {
			setHome(BlockPos.of(tag.getLong("GalleonHome")));
		}
		secondPhase = tag.getBoolean("SecondPhase");
		if (hasCustomName()) {
			bar.setName(getDisplayName());
		}
	}
}
