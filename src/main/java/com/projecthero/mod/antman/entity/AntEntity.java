package com.projecthero.mod.antman.entity;

import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.antman.AntManConfig;
import com.projecthero.mod.antman.block.AnthillBlockEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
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
 * v0.18.11: an ant (GeckoLib; the user asked for ant models, which overrides the player-model rule for regular mobs). One class for
 * the four {@link AntKind}s, each its own entity type.
 *
 * <ul>
 *   <li><b>Wild</b> (from an anthill, {@link #home}): wanders near home, neutral (hit one and the ants around bite back). Right-click
 *       it with food, or drop food on the ground near it (round 10: it notices food within {@link AntManConfig#ANT_FOOD_RANGE}
 *       blocks, sweets first), and it carries one over its head back to the anthill and goes in, like a bee into its hive; 20-30 s
 *       later it comes back out ({@link AnthillBlockEntity#enter}). The food fills the hill's saturation bar.</li>
 *   <li><b>Summoned</b> by an Ant-Man suit ({@link #summon}, {@link OwnableEntity}, so its owner's moves never hit it): a swarm that
 *       bites a target, a bullet ant that flies to one and stings, crazy ants that draw mobs off, or Antony, the carpenter ant he
 *       rides (look where to fly, W to go). Summons never save, drop nothing and leave when their time is up.</li>
 * </ul>
 */
public class AntEntity extends PathfinderMob implements GeoEntity, OwnableEntity {
	public static final int MODE_WILD = 0;
	public static final int MODE_SWARM = 1;
	public static final int MODE_STING = 2;
	public static final int MODE_DISTRACT = 3;
	public static final int MODE_MOUNT = 4;
	/** v0.18.11 round 10: called with Shift+C, follows him, obeys C and the ant wheel (Guard me, Gather food). */
	public static final int MODE_FOLLOW = 5;

	private static final EntityDataAccessor<ItemStack> DATA_CARRY = SynchedEntityData.defineId(AntEntity.class, EntityDataSerializers.ITEM_STACK);
	private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(AntEntity.class, EntityDataSerializers.INT);

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.ant.idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.ant.walk");
	private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.ant.fly");
	private static final RawAnimation CARRY = RawAnimation.begin().thenLoop("animation.ant.carry");
	private static final RawAnimation BITE = RawAnimation.begin().thenPlay("animation.ant.bite");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final AntKind kind;
	private @Nullable BlockPos home;
	private @Nullable UUID owner;
	/** Summons: ticks left (-1 = no limit while ridden). */
	private int life = -1;
	private boolean carryRed;
	private float stingDamage;
	private int idleMountTicks;
	private int commandTicks;
	/** A follower set to Guard me. */
	private boolean guarding;
	/** A follower fetching this item for its owner (Gather food); round 10: a wild ant fetching food lying on the ground. */
	private int fetchId = -1;

	public AntEntity(EntityType<? extends AntEntity> type, Level level, AntKind kind) {
		super(type, level);
		this.kind = kind;
		this.xpReward = 1;
	}

	public static AttributeSupplier.Builder attributes(AntKind kind) {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, kind.health).add(Attributes.MOVEMENT_SPEED, kind.speed)
				.add(Attributes.ATTACK_DAMAGE, kind.damage).add(Attributes.FOLLOW_RANGE, 20.0).add(Attributes.FLYING_SPEED, 0.6)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	public AntKind kind() {
		return kind;
	}

	public @Nullable BlockPos home() {
		return home;
	}

	public int mode() {
		return entityData.get(DATA_MODE);
	}

	public ItemStack carried() {
		return entityData.get(DATA_CARRY);
	}

	public boolean summoned() {
		return owner != null;
	}

	@Override
	public @Nullable UUID getOwnerUUID() {
		return owner;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_CARRY, ItemStack.EMPTY);
		builder.define(DATA_MODE, MODE_WILD);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3, true));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8) {
			@Override
			public boolean canUse() {
				return !summoned() && carried().isEmpty() && fetchId < 0 && super.canUse();
			}
		});
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6f));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this) {
			@Override
			public boolean canUse() {
				return !summoned() && super.canUse();
			}
		}.setAlertOthers(AntEntity.class));
	}

	// ---------------------------------------------------------------- spawning

	/** A wild ant comes out of the anthill at {@code hill}. */
	public static @Nullable AntEntity spawnWild(ServerLevel level, AntKind kind, BlockPos hill) {
		AntEntity ant = AntManEntityTypes.type(kind).create(level);
		if (ant == null) {
			return null;
		}
		ant.home = hill.immutable();
		ant.restrictTo(hill, AntManConfig.WILD_ANT_LEASH);
		ant.moveTo(hill.getX() + 0.5, hill.getY() + 0.7, hill.getZ() + 0.5, level.random.nextFloat() * 360f, 0f);
		ant.finalizeSpawn(level, level.getCurrentDifficultyAt(hill), MobSpawnType.STRUCTURE, null);
		level.addFreshEntity(ant);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()), hill.getX() + 0.5, hill.getY() + 0.7,
				hill.getZ() + 0.5, 8, 0.2, 0.1, 0.2, 0);
		return ant;
	}

	/** An ant the suit calls out (it lives {@code life} ticks; -1 = until its job is done). */
	public static @Nullable AntEntity summon(ServerPlayer owner, AntKind kind, Vec3 at, int mode, int life) {
		ServerLevel level = owner.serverLevel();
		AntEntity ant = AntManEntityTypes.type(kind).create(level);
		if (ant == null) {
			return null;
		}
		ant.owner = owner.getUUID();
		ant.life = life;
		ant.entityData.set(DATA_MODE, mode);
		ant.moveTo(at.x, at.y, at.z, owner.getYRot(), 0f);
		ant.setPersistenceRequired();
		level.addFreshEntity(ant);
		level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1f, 0.25f, 0.25f), 0.7f), at.x, at.y + 0.1, at.z, 6, 0.15,
				0.1, 0.15, 0);
		return ant;
	}

	/** Ant Command: go for {@code target}; a wild ant gives up after {@code ticks}. */
	public void command(LivingEntity target, int ticks) {
		setTarget(target);
		commandTicks = ticks;
	}

	public void guard(boolean on) {
		this.guarding = on;
	}

	/** Gather food: go and pick one of {@code item} up, and bring it back to the owner. */
	public void fetch(net.minecraft.world.entity.item.ItemEntity item) {
		this.fetchId = item.getId();
		setTarget(null);
	}

	public void sting(LivingEntity target, float damage) {
		this.stingDamage = damage;
		setTarget(target);
	}

	public @Nullable ServerPlayer ownerPlayer() {
		if (owner == null || !(level() instanceof ServerLevel sl)) {
			return null;
		}
		return sl.getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer sp && sp.level() == level() ? sp : null;
	}

	// ---------------------------------------------------------------- feeding

	/** Sweet food grows the red (shrink) mushroom more often; anything else the blue (grow). */
	public static boolean sweet(ItemStack food) {
		return food.is(Items.SUGAR) || food.is(Items.SWEET_BERRIES) || food.is(Items.GLOW_BERRIES) || food.is(Items.COOKIE) || food.is(Items.HONEY_BOTTLE)
				|| food.is(Items.MELON_SLICE) || food.is(Items.HONEYCOMB) || food.is(Items.PUMPKIN_PIE);
	}

	public static boolean feedable(ItemStack food) {
		return !food.isEmpty() && (sweet(food) || food.is(Items.WHEAT) || food.has(DataComponents.FOOD));
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (mode() == MODE_MOUNT && player.getUUID().equals(owner) && !isVehicle()) {
			if (!level().isClientSide) {
				player.startRiding(this);
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		if (summoned() || home == null || !carried().isEmpty() || !feedable(stack)) {
			return super.mobInteract(player, hand);
		}
		if (!level().isClientSide) {
			ItemStack one = stack.copyWithCount(1);
			if (!player.getAbilities().instabuild) {
				stack.shrink(1);
			}
			entityData.set(DATA_CARRY, one);
			fetchId = -1;
			setTarget(null);
			playSound(SoundEvents.ITEM_PICKUP, 0.6f, 1.6f);
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	// ---------------------------------------------------------------- ticking

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			return;
		}
		if (summoned()) {
			tickSummon();
			return;
		}
		if (commandTicks > 0 && --commandTicks == 0) {
			setTarget(null); // the command wore off: back to foraging
		}
		if (home != null && tickCount % 10 == 0) {
			if (!(level().getBlockEntity(home) instanceof AnthillBlockEntity)) {
				home = null; // the anthill was dug up: a stray
				clearRestriction();
				fetchId = -1;
			} else if (!carried().isEmpty()) {
				tickCarryHome();
			} else if (getTarget() == null) {
				tickForage();
			}
		}
	}

	/** Round 10: food lying about -- sweets first, then the nearest -- is fetched and carried home. */
	private void tickForage() {
		if (fetchId >= 0) {
			Entity e = level().getEntity(fetchId);
			if (!(e instanceof net.minecraft.world.entity.item.ItemEntity item) || !item.isAlive() || item.getItem().isEmpty()) {
				fetchId = -1;
			} else if (distanceToSqr(item) < 0.45 * 0.45) {
				entityData.set(DATA_CARRY, item.getItem().split(1));
				if (item.getItem().isEmpty()) {
					item.discard();
				}
				fetchId = -1;
				playSound(SoundEvents.ITEM_PICKUP, 0.4f, 1.8f);
				return;
			} else {
				approach(item.position(), 1.15);
				return;
			}
		}
		if (tickCount % 20 != 0) {
			return;
		}
		net.minecraft.world.entity.item.ItemEntity best = null;
		double bd = Double.MAX_VALUE;
		double r = AntManConfig.ANT_FOOD_RANGE;
		for (net.minecraft.world.entity.item.ItemEntity item : level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				getBoundingBox().inflate(r), i -> i.isAlive() && feedable(i.getItem()) && i.distanceToSqr(this) < r * r)) {
			double d = item.distanceToSqr(this) - (sweet(item.getItem()) ? 10000 : 0);
			if (d < bd) {
				bd = d;
				best = item;
			}
		}
		if (best != null) {
			fetchId = best.getId();
			getNavigation().moveTo(best.getX(), best.getY(), best.getZ(), 1.15);
		}
	}

	/** Round 10: what it carried has gone into the anthill. */
	public void dropCarried() {
		entityData.set(DATA_CARRY, ItemStack.EMPTY);
		fetchId = -1;
	}

	/** Round 10: back out of the anthill at {@code hill}. */
	public void comeOut(BlockPos hill) {
		home = hill.immutable();
		restrictTo(hill, AntManConfig.WILD_ANT_LEASH);
		setTarget(null);
		fetchId = -1;
		entityData.set(DATA_CARRY, ItemStack.EMPTY);
	}

	private void tickCarryHome() {
		double d = position().distanceTo(Vec3.atBottomCenterOf(home));
		if (d < 1.1) {
			// round 10: in it goes, like a bee into its hive; it comes back out 20-30 s later
			if (level().getBlockEntity(home) instanceof AnthillBlockEntity hill) {
				hill.enter(this);
			}
			return;
		}
		approach(Vec3.atBottomCenterOf(home), 1.15);
	}

	/**
	 * Round 10: walk to {@code at}. A path counts as finished within about 0.7 blocks of its last node, which leaves a 1 px ant stood
	 * a block short of a sugar grain for ever, so the last two blocks are walked straight in.
	 */
	private void approach(Vec3 at, double speed) {
		if (position().distanceToSqr(at) < 2.5 * 2.5 || getNavigation().isDone() && position().distanceToSqr(at) < 4 * 4) {
			getNavigation().stop();
			getMoveControl().setWantedPosition(at.x, at.y, at.z, speed);
		} else {
			getNavigation().moveTo(at.x, at.y, at.z, speed);
		}
	}

	private void tickSummon() {
		ServerPlayer o = ownerPlayer();
		if (o == null || !o.isAlive()) {
			vanish();
			return;
		}
		if (life > 0 && --life == 0 && !isVehicle()) {
			vanish();
			return;
		}
		int mode = mode();
		LivingEntity t = getTarget();
		if (t != null && (!t.isAlive() || t == o || t.distanceToSqr(this) > 40 * 40)) {
			setTarget(null);
			t = null;
		}
		switch (mode) {
			case MODE_STING -> {
				if (t == null) {
					vanish();
					return;
				}
				// it flies at the target in a low arc, then stings
				setNoGravity(true);
				Vec3 to = t.position().add(0, t.getBbHeight() * 0.6, 0).subtract(position());
				if (to.length() < 1.2 + t.getBbWidth() * 0.5) {
					var src = o.damageSources().mobAttack(this);
					if (com.projecthero.mod.hero.power.AbilityHelpers.hurtBurst(o, t, src, stingDamage)) {
						t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
						t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
					}
					((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 14, 0.2, 0.2, 0.2, 0.3);
					level().playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.BEE_STING, SoundSource.PLAYERS, 1.2f, 0.6f);
					vanish();
					return;
				}
				setDeltaMovement(to.normalize().scale(0.75));
				lookAt(t, 30f, 30f);
				hasImpulse = true;
			}
			case MODE_DISTRACT -> {
				// jittery zig-zags; the mobs it drew off keep chasing it
				if (tickCount % 6 == 0) {
					Vec3 j = position().add(random.nextDouble() * 6 - 3, 0, random.nextDouble() * 6 - 3);
					getNavigation().moveTo(j.x, j.y, j.z, 1.6);
				}
			}
			case MODE_MOUNT -> {
				if (isVehicle()) {
					idleMountTicks = 0;
				} else {
					setNoGravity(false);
					if (++idleMountTicks > 200) {
						vanish();
						return;
					}
					if (distanceToSqr(o) > 9) {
						getNavigation().moveTo(o, 1.2);
					}
				}
			}
			case MODE_FOLLOW -> tickFollow(o, t);
			default -> {
				if (t == null) {
					if (distanceToSqr(o) > 16) {
						getNavigation().moveTo(o, 1.3);
					}
				}
			}
		}
	}

	/** A called ant: at his heels; guarding, it goes for what comes at him; gathering, it fetches food to him. */
	private void tickFollow(ServerPlayer o, @Nullable LivingEntity t) {
		if (!carried().isEmpty()) {
			// bringing food back to him
			if (distanceToSqr(o) < 2.2 * 2.2) {
				ItemStack food = carried().copy();
				entityData.set(DATA_CARRY, ItemStack.EMPTY);
				if (!o.getInventory().add(food) && !food.isEmpty()) {
					o.drop(food, false);
				}
				playSound(SoundEvents.ITEM_PICKUP, 0.5f, 1.6f);
			} else if (tickCount % 5 == 0) {
				getNavigation().moveTo(o, 1.3);
			}
			return;
		}
		if (fetchId >= 0) {
			Entity e = level().getEntity(fetchId);
			if (!(e instanceof net.minecraft.world.entity.item.ItemEntity item) || !item.isAlive() || item.getItem().isEmpty()) {
				fetchId = -1;
			} else if (distanceToSqr(item) < 1.4 * 1.4) {
				entityData.set(DATA_CARRY, item.getItem().split(1));
				if (item.getItem().isEmpty()) {
					item.discard();
				}
				fetchId = -1;
				playSound(SoundEvents.ITEM_PICKUP, 0.4f, 1.8f);
				return;
			} else {
				if (tickCount % 5 == 0) {
					getNavigation().moveTo(item, 1.3);
				}
				return;
			}
		}
		if (t == null && guarding && tickCount % 10 == 0) {
			// anything after him, else any monster close to him
			Mob best = null;
			double bd = 10 * 10;
			for (Mob m : level().getEntitiesOfClass(Mob.class, o.getBoundingBox().inflate(10), m -> m.isAlive() && !(m instanceof AntEntity)
					&& (m.getTarget() == o || m instanceof net.minecraft.world.entity.monster.Enemy))) {
				double d = m.distanceToSqr(o) - (m.getTarget() == o ? 1000 : 0);
				if (d < bd) {
					bd = d;
					best = m;
				}
			}
			if (best != null) {
				setTarget(best);
				t = best;
			}
		}
		if (t == null && distanceToSqr(o) > 3.5 * 3.5 && tickCount % 5 == 0) {
			getNavigation().moveTo(o, 1.35);
		}
	}

	/** It scuttles back to wherever it came from (a puff of dust). */
	public void vanish() {
		if (level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.1, getZ(), 3, 0.1, 0.05, 0.1, 0.01);
		}
		ejectPassengers();
		discard();
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		boolean hit = super.doHurtTarget(target);
		if (hit) {
			triggerAnim("bite", "bite");
		}
		if (hit && target instanceof LivingEntity le) {
			switch (kind) {
				case FIRE -> le.igniteForSeconds(2f);
				case BULLET -> le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
				default -> {
				}
			}
		}
		return hit;
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		if (owner != null && (owner.equals(target.getUUID()) || target instanceof AntEntity a && owner.equals(a.owner))) {
			return false;
		}
		return super.canAttack(target);
	}

	@Override
	public boolean isAlliedTo(Entity other) {
		if (other instanceof AntEntity a && java.util.Objects.equals(a.owner, owner)) {
			return true;
		}
		return owner != null && owner.equals(other.getUUID()) || super.isAlliedTo(other);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (owner != null && source.getEntity() != null && owner.equals(source.getEntity().getUUID())) {
			return false; // his own swings never squash his ants
		}
		if (mode() == MODE_DISTRACT && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false; // the decoys stay up for the whole distraction
		}
		return super.hurt(source, amount);
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
		super.dropCustomDeathLoot(level, source, recentlyHit);
		if (!carried().isEmpty()) {
			spawnAtLocation(carried());
		}
	}

	@Override
	public boolean shouldDropExperience() {
		return !summoned() && super.shouldDropExperience();
	}

	@Override
	protected boolean shouldDropLoot() {
		return !summoned();
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false; // ants shrug off any fall
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SILVERFISH_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SILVERFISH_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.SILVERFISH_STEP, 0.08f, 1.8f);
	}

	@Override
	public float getVoicePitch() {
		return 1.6f;
	}

	// ---------------------------------------------------------------- Antony (riding)

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return mode() == MODE_MOUNT && getFirstPassenger() instanceof Player p ? p : null;
	}

	@Override
	public void travel(Vec3 input) {
		if (getControllingPassenger() instanceof Player rider) {
			// look where to fly, W to go; let go and it hovers, sinking slowly
			setYRot(rider.getYRot());
			yRotO = getYRot();
			setXRot(rider.getXRot() * 0.5f);
			yBodyRot = getYRot();
			yHeadRot = getYRot();
			setNoGravity(true);
			Vec3 v = getDeltaMovement();
			if (rider.zza > 0) {
				v = v.scale(0.7).add(rider.getLookAngle().scale(0.16));
			} else if (rider.zza < 0) {
				v = v.scale(0.6);
			} else {
				v = v.scale(0.8).add(0, -0.004, 0);
			}
			if (v.lengthSqr() > 0.9 * 0.9) {
				v = v.normalize().scale(0.9);
			}
			setDeltaMovement(v);
			move(MoverType.SELF, v);
			resetFallDistance();
			calculateEntityAnimation(true);
			return;
		}
		super.travel(input);
	}

	/** Round 10: a one-pixel ant would vanish past a few blocks (vanilla scales the render distance by the hitbox); 40 blocks. */
	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		double d = 40.0 * getViewScale();
		return distance < d * d;
	}

	/** Round 10: a one-pixel ant is still easy to click (feed, ride, hit). */
	@Override
	public float getPickRadius() {
		return 0.18f;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, net.minecraft.world.entity.EntityDimensions dims, float scale) {
		return new Vec3(0, dims.height() * 0.85, -dims.width() * 0.1);
	}

	// ---------------------------------------------------------------- saving

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (home != null) {
			tag.put("home", NbtUtils.writeBlockPos(home));
		}
		if (!carried().isEmpty()) {
			tag.putBoolean("carry_red", carryRed);
			tag.put("carry", carried().save(registryAccess()));
		}
		if (owner != null) {
			tag.putBoolean("summoned", true); // summons never come back from a save
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		home = NbtUtils.readBlockPos(tag, "home").orElse(null);
		if (home != null) {
			restrictTo(home, AntManConfig.WILD_ANT_LEASH);
		}
		carryRed = tag.getBoolean("carry_red");
		if (tag.contains("carry")) {
			entityData.set(DATA_CARRY, ItemStack.parseOptional(registryAccess(), tag.getCompound("carry")));
		}
		if (tag.getBoolean("summoned")) {
			discard();
		}
	}

	// ---------------------------------------------------------------- GeckoLib

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "legs", 3, this::legs));
		controllers.add(new AnimationController<>(this, "carry", 4, state -> {
			if (carried().isEmpty()) {
				return PlayState.STOP;
			}
			return state.setAndContinue(CARRY);
		}));
		controllers.add(new AnimationController<>(this, "bite", 0, state -> PlayState.STOP).triggerableAnim("bite", BITE));
	}

	private PlayState legs(AnimationState<AntEntity> state) {
		if ((isVehicle() && !onGround()) || (mode() == MODE_STING && !onGround())) {
			return state.setAndContinue(FLY);
		}
		if (state.isMoving()) {
			state.getController().setAnimationSpeed(kind == AntKind.CRAZY ? 2.2 : 1.4);
			return state.setAndContinue(WALK);
		}
		state.getController().setAnimationSpeed(1.0);
		return state.setAndContinue(IDLE);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	/** Every summoned ant of {@code owner} near him. */
	public static List<AntEntity> summonsOf(ServerPlayer owner, double radius) {
		return owner.serverLevel().getEntitiesOfClass(AntEntity.class, new AABB(owner.blockPosition()).inflate(radius),
				a -> owner.getUUID().equals(a.owner));
	}
}
