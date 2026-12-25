package com.projecthero.mod.stormbreaker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.entity.ModEntityTypes;
import com.projecthero.mod.hammer.MjolnirRegistry;
import com.projecthero.mod.hammer.MjolnirStatus;
import com.projecthero.mod.hammer.ThorWeapon;
import com.projecthero.mod.hammer.ThorWeaponHands;
import com.projecthero.mod.item.ModDataComponents;
import com.projecthero.mod.item.ModItems;
import com.projecthero.mod.power.ThorFeedback;
import com.projecthero.mod.power.ThorFx;
import com.projecthero.mod.power.ThorPowers;
import com.projecthero.mod.power.ThorTargets;
import com.projecthero.mod.power.ThorVisuals;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.14.19: the thrown Stormbreaker. Two phases, server-authoritative and synced:
 * <ol>
 *   <li><b>Outbound</b> -- flies straight (light gravity) for up to {@link #MAX_RANGE} blocks, passing through up to
 *   {@link #MAX_PIERCE} living things for {@link #DAMAGE} each; the first one hit also gets a lightning bolt. A
 *   block, the range limit or the last pierce turns it round.</li>
 *   <li><b>Returning</b> -- back to the thrower, no key needed: straight when nothing is in the way, else round it along an
 *   open way, never through a block (v0.18.11, {@link com.projecthero.mod.hammer.HomeFlight}, shared with Mjolnir), and lands in the empty main hand, else the inventory, else at their feet.</li>
 * </ol>
 * The thrown stack rides on the entity ({@link #getItem}, saved by {@link ThrowableItemProjectile}) and the hand is
 * emptied on throw, so there is only ever one axe. Squad-safe through {@link ThorTargets#canAffect}, like Mjolnir.
 *
 * <h2>v0.15.3: resting -- Stormbreaker on the ground, like Mjolnir</h2>
 * A third, synced state ({@link #isResting}): the axe lying in the world. Every way it reaches the ground ends here --
 * a Q-drop, dropping it out of the inventory screen, a death drop, a dispenser (all promoted from the vanilla item on
 * its first tick by {@code ItemEntityMixin}, exactly as Mjolnir is), a throw whose thrower is gone (offline, dead,
 * another dimension), and a catch with nowhere to put it. Like a resting Mjolnir it never despawns or burns, falls a
 * little heavier than an item and stops dead where it lands (it floats up out of lava, so a freshly forged axe can be
 * fished out), is picked up only by right-clicking it ({@link #interact}) and only by the worthy, is tracked by
 * {@link MjolnirRegistry} as {@link MjolnirStatus#RESTING} (so R finds it and {@link #recall} lifts this very entity off
 * the ground), and a ghost a recall has already superseded deletes itself on its next tick.
 */
public class StormbreakerEntity extends ThrowableItemProjectile {
	public static final float DAMAGE = 24.0f; // v0.17.7 (Cosmic tier): 20 -> 24
	public static final int MAX_PIERCE = 4;
	public static final double MAX_RANGE = 40.0;
	public static final double THROW_SPEED = 2.4;
	private static final double OUTBOUND_GRAVITY = 0.01;
	private static final double RETURN_SPEED_MIN = 0.9;
	private static final double RETURN_SPEED_MAX = 3.2;
	private static final double RETURN_ACCELERATION = 0.12;
	private static final double CATCH_DISTANCE = 1.6;
	/** Client position updates closer than this are latency, not desync -- both sides run the same flight. */
	private static final double CORRECTION_TOLERANCE_SQR = 2.5 * 2.5;

	private static final EntityDataAccessor<Boolean> DATA_RETURNING =
			SynchedEntityData.defineId(StormbreakerEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
			SynchedEntityData.defineId(StormbreakerEntity.class, EntityDataSerializers.INT);

	/** v0.18.11: where it is this tick on a way home that isn't the straight line. */
	private static final EntityDataAccessor<org.joml.Vector3f> DATA_GUIDE =
			SynchedEntityData.defineId(StormbreakerEntity.class, EntityDataSerializers.VECTOR3);
	private final com.projecthero.mod.hammer.HomeFlight home = new com.projecthero.mod.hammer.HomeFlight(this);

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DATA_GUIDE.equals(key) && home != null && level().isClientSide()) {
			home.guide(this.entityData.get(DATA_GUIDE));
		}
	}

	private static final String TAG_RETURNING = "Returning";
	private static final String TAG_FLOWN = "Flown";
	private static final String TAG_PIERCED = "Pierced";
	private static final String TAG_LIGHTNING = "LightningCalled";

	private static final String TAG_RECALLED = "Recalled";
	private static final String TAG_RESTING = "Resting";
	private static final String TAG_PICKUP_DELAY = "PickupDelay";

	private static final EntityDataAccessor<Boolean> DATA_RESTING =
			SynchedEntityData.defineId(StormbreakerEntity.class, EntityDataSerializers.BOOLEAN);
	/** v0.15.3: a resting axe falls like Mjolnir does -- a touch heavier than a dropped item (0.04). */
	private static final double RESTING_GRAVITY = 0.055;
	/** v0.15.3: in lava it rises (Stormbreaker is fire-proof and floats, like the item did) no faster than this. */
	private static final double LAVA_RISE = 0.04;
	/** v0.15.3: a dropped axe cannot be picked straight back up for this long (vanilla's item grace period). */
	public static final int PICKUP_DELAY_TICKS = 40;

	/** v0.15.3: ticks before a resting axe can be picked up again. Saved. */
	private int pickupDelay;

	private double flown;
	private int pierced;
	private boolean lightningCalled;
	/** v0.15.1: brought home by the call key (not a plain throw's return) -- it announces itself and takes the hand. */
	private boolean recalled;
	/** v0.15.1: whether this entity has told {@link MjolnirRegistry} where it is yet (first server tick). Not saved. */
	private boolean registered;
	private double returnSpeed = RETURN_SPEED_MIN;
	/** Everything struck on this outbound flight -- one hit each. Not saved: a reload simply allows a fresh hit. */
	private final Set<UUID> struck = new HashSet<>();
	/** v0.17.7 Storm Hurl ({@code ThorStormbreakerKit}): per-pierce damage, pierces, and whether each hit Sunders. Not saved. */
	private float throwDamage = DAMAGE;
	private int maxPierce = MAX_PIERCE;
	private boolean sunders;

	private static final String TAG_THROWN_FROM = "ThrownFrom";
	/** v0.17.7: the hand it was thrown from (null: not thrown from a hand) -- it comes back to that hand. Saved. */
	private InteractionHand thrownFrom;
	/** v0.17.7: the hand it will land in on the way home ({@code ThorWeaponHands.HAND_*}), so every client raises that arm. */
	private static final EntityDataAccessor<Byte> DATA_CATCH_HAND =
			SynchedEntityData.defineId(StormbreakerEntity.class, EntityDataSerializers.BYTE);

	/** v0.17.7: which hand threw it -- it lands back in that hand when it returns, if the hand is still free. */
	public void setThrownFrom(InteractionHand hand) {
		this.thrownFrom = hand;
	}

	public InteractionHand thrownFrom() {
		return thrownFrom;
	}

	/** v0.17.7: the hand the returning axe will land in, or null (the pack, or not returning). Both sides. */
	public InteractionHand catchHand() {
		SynchedEntityData data = this.getEntityData();
		return data == null || !isReturning() ? null : ThorWeaponHands.decode(data.get(DATA_CATCH_HAND));
	}

	/** v0.17.7: who the returning axe is flying to (both sides), or null. */
	public Player catchOwner() {
		return isReturning() ? resolveOwner() : null;
	}

	/** v0.17.7: a special throw -- {@code damage} per pierce, {@code pierce} pierces, each victim Sundered if asked. */
	public void setSpecialThrow(float damage, int pierce, boolean sunder) {
		this.throwDamage = damage;
		this.maxPierce = Math.max(1, pierce);
		this.sunders = sunder;
	}

	public StormbreakerEntity(EntityType<? extends StormbreakerEntity> type, Level level) {
		super(type, level);
	}

	public StormbreakerEntity(Level level, LivingEntity owner) {
		super(ModEntityTypes.STORMBREAKER, owner, level);
		this.setItem(new ItemStack(ModItems.STORMBREAKER));
		this.setOwner(owner);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_RETURNING, false);
		builder.define(DATA_OWNER_ID, -1);
		builder.define(DATA_RESTING, false);
		builder.define(DATA_PINNED, false);
		builder.define(DATA_CATCH_HAND, ThorWeaponHands.HAND_NONE);
		builder.define(DATA_GUIDE, com.projecthero.mod.hammer.HomeFlight.NO_GUIDE);
	}

	// ---------------- v0.16.1: pinned in the ground (Thunder Field) ----------------

	private static final EntityDataAccessor<Boolean> DATA_PINNED =
			SynchedEntityData.defineId(StormbreakerEntity.class, EntityDataSerializers.BOOLEAN);
	/** Server: ticks left stuck in the ground. Not saved (a reload lets it fly home). */
	private int pinTicks;

	/** v0.16.1: Thunder Field -- stand blade-down in the ground at {@code at} for {@code ticks}, then fly home. */
	public void pinAt(Vec3 at, int ticks) {
		if (level().isClientSide() || isResting()) {
			return;
		}
		this.setPos(at.x, at.y, at.z);
		this.setDeltaMovement(Vec3.ZERO);
		this.pinTicks = ticks;
		this.entityData.set(DATA_PINNED, true);
	}

	public boolean isPinned() {
		SynchedEntityData data = this.getEntityData();
		return data != null && data.get(DATA_PINNED);
	}

	/** @return true while pinned (the tick does nothing else). */
	private boolean tickPinned() {
		if (!isPinned()) {
			return false;
		}
		this.setDeltaMovement(Vec3.ZERO);
		this.xo = this.getX();
		this.yo = this.getY();
		this.zo = this.getZ();
		if (!level().isClientSide() && --pinTicks <= 0) {
			this.entityData.set(DATA_PINNED, false);
			beginReturn();
		}
		return true;
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.STORMBREAKER;
	}

	// ---------------- throwing ----------------

	/**
	 * Throws the Stormbreaker in {@code player}'s main hand. Carries the real held stack onto the entity (never a fresh
	 * one) and empties the hand. Worthiness is the caller's check ({@link StormbreakerItem#use}).
	 */
	public static boolean throwFrom(ServerPlayer player) {
		ItemStack stack = player.getMainHandItem();
		if (!stack.is(ModItems.STORMBREAKER)) {
			return false;
		}
		ItemStack thrown = stack.copy();
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

		StormbreakerEntity entity = new StormbreakerEntity(player.level(), player);
		entity.setItem(thrown);
		entity.setThrownFrom(InteractionHand.MAIN_HAND);
		entity.launch(player, player.getLookAngle());
		player.level().addFreshEntity(entity);

		double x = player.getX();
		double y = player.getY();
		double z = player.getZ();
		Level level = player.level();
		level.playSound(null, x, y, z, SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 0.45f, 0.75f);
		level.playSound(null, x, y, z, SoundEvents.WIND_CHARGE_THROW, SoundSource.PLAYERS, 0.4f, 0.7f);
		level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.12f, 1.8f);
		ThorVisuals.anim(player, ThorFx.ANIM_THROW);
		ThorPowers.grantThrowFlightGrace(player);
		return true;
	}

	/** Places the axe just in front of the thrower's eyes and sends it along {@code direction}. */
	public void launch(Player player, Vec3 direction) {
		Vec3 aim = direction.normalize();
		this.setPos(player.getX() + aim.x * 0.8, player.getEyeY() - 0.15, player.getZ() + aim.z * 0.8);
		this.setDeltaMovement(aim.scale(THROW_SPEED));
		this.hasImpulse = true;
		this.flown = 0.0;
		this.pierced = 0;
		this.lightningCalled = false;
		this.struck.clear();
		setReturning(false);
	}

	// ---------------- state ----------------

	public boolean isReturning() {
		SynchedEntityData data = this.getEntityData();
		// reachable from the superclass constructor (getDefaultGravity) before the synched data exists
		return data != null && data.get(DATA_RETURNING);
	}

	private void setReturning(boolean returning) {
		if (!level().isClientSide()) {
			this.entityData.set(DATA_RETURNING, returning);
		}
	}

	public int piercedCount() {
		return pierced;
	}

	@Override
	public void setOwner(Entity owner) {
		super.setOwner(owner);
		if (!level().isClientSide()) {
			this.entityData.set(DATA_OWNER_ID, owner == null ? -1 : owner.getId());
		}
	}

	/** The thrower on either side ({@code Projectile.getOwner} only resolves on the server). */
	private Player resolveOwner() {
		if (this.getOwner() instanceof Player player) {
			return player;
		}
		int id = this.entityData.get(DATA_OWNER_ID);
		if (id >= 0 && level().getEntity(id) instanceof Player player) {
			return player;
		}
		return null;
	}

	/** Turn for home. Idempotent. */
	public void beginReturn() {
		if (isReturning()) {
			return;
		}
		if (isResting()) { // seen to stay put until its first tick on the way: its land may not be ticking yet
			this.entityData.set(DATA_GUIDE, this.position().toVector3f());
		}
		setResting(false);
		setReturning(true);
		this.returnSpeed = RETURN_SPEED_MIN;
		this.home.begin();
		this.hasImpulse = true;
		noteToRegistry();
	}

	public boolean wasRecalled() {
		return recalled;
	}

	/**
	 * v0.15.1: the call key (via {@link com.projecthero.mod.hammer.MjolnirRecall}) brings this axe home -- mid-throw
	 * or otherwise. The summoner becomes the thrower it homes toward, exactly like Mjolnir's recall.
	 */
	public void recall(Player summoner) {
		this.setOwner(summoner);
		this.recalled = true;
		if (!level().isClientSide()) { // v0.16.1: the call key pulls it out of a Thunder Field's ground at once
			this.pinTicks = 0;
			this.entityData.set(DATA_PINNED, false);
		}
		beginReturn();
		if (level() instanceof ServerLevel serverLevel) {
			serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
					SoundEvents.WIND_CHARGE_THROW, SoundSource.PLAYERS, 0.6f, 0.6f);
			serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
					SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 0.5f, 1.3f);
		}
	}

	/**
	 * v0.15.1: a Stormbreaker the call key has just pulled out of somewhere it could not fly from on its own (a
	 * chest, another player, an unloaded chunk, the ground) -- it appears at {@code pos} already on its return flight.
	 */
	public static StormbreakerEntity createReturning(Level level, Player owner, ItemStack stack, Vec3 pos) {
		StormbreakerEntity entity = new StormbreakerEntity(ModEntityTypes.STORMBREAKER, level);
		entity.setItem(stack.copy());
		entity.setPos(pos.x, pos.y, pos.z);
		entity.setOwner(owner);
		entity.recalled = true;
		entity.beginReturn();
		return entity;
	}

	/** v0.18.11: see {@code MjolnirEntity.comingHome}. */
	public static StormbreakerEntity comingHome(Level level, Player owner, ItemStack stack, com.projecthero.mod.ironman.suit.flight.SoloFlight flight,
			double speed, boolean recalled, InteractionHand from) {
		StormbreakerEntity entity = createReturning(level, owner, stack, flight.pos());
		entity.home.take(flight);
		entity.returnSpeed = speed;
		entity.recalled = recalled;
		entity.thrownFrom = from;
		return entity;
	}

	/** v0.18.11: it can't get in to its owner (or out to them) and waits there. Server. */
	public boolean waitingOutside() {
		return isReturning() && home.waiting();
	}

	/** v0.18.11: called again while it waits: it lies down where it is, still theirs. */
	public void leaveHere() {
		settleAsResting(Vec3.ZERO);
	}

	/** v0.18.11: for the tests and trials. */
	public com.projecthero.mod.hammer.HomeFlight homeFlight() {
		return home;
	}

	/** v0.18.11: its way home may lead past a portal; it doesn't go in. */
	@Override
	public boolean canUsePortal(boolean allowPassengers) {
		return !isReturning() && super.canUsePortal(allowPassengers);
	}

	// ---------------- v0.15.3: resting ----------------

	/**
	 * v0.15.3: a Stormbreaker lying in the world -- a drop of any kind (see the class javadoc). Carries the real stack
	 * (identity, owner, generation, every component) and keeps the toss velocity it was handed, so a Q-drop arcs
	 * forward like any dropped item before it lands. Starts with the pickup grace period.
	 */
	public static StormbreakerEntity createResting(Level level, Entity owner, ItemStack stack, Vec3 pos, Vec3 velocity) {
		StormbreakerEntity entity = new StormbreakerEntity(ModEntityTypes.STORMBREAKER, level);
		entity.setItem(stack.copy());
		entity.setPos(pos.x, pos.y, pos.z);
		if (owner != null) {
			entity.setOwner(owner);
		}
		// lie along the way it was tossed (or the dropper's facing) -- the renderer keeps this yaw
		double horizontal = velocity.horizontalDistance();
		float yaw = horizontal > 1.0E-3
				? (float) (Math.atan2(velocity.x, velocity.z) * (180.0 / Math.PI))
				: owner != null ? -owner.getYRot() : level.getRandom().nextFloat() * 360.0f;
		entity.setYRot(yaw);
		entity.yRotO = yaw;
		entity.settleAsResting(velocity);
		return entity;
	}

	public boolean isResting() {
		SynchedEntityData data = this.getEntityData();
		// reachable from the superclass constructor (getDefaultGravity) before the synched data exists
		return data != null && data.get(DATA_RESTING);
	}

	private void setResting(boolean resting) {
		if (!level().isClientSide()) {
			this.entityData.set(DATA_RESTING, resting);
		}
	}

	public int pickupDelay() {
		return pickupDelay;
	}

	/** Lies down where it is (keeping {@code velocity} for the fall), the same entity -- never swapped for an item. */
	private void settleAsResting(Vec3 velocity) {
		setReturning(false);
		setResting(true);
		if (!level().isClientSide()) {
			this.home.end();
			this.entityData.set(DATA_GUIDE, com.projecthero.mod.hammer.HomeFlight.NO_GUIDE);
		}
		this.recalled = false;
		this.flown = 0.0;
		this.pierced = 0;
		this.struck.clear();
		this.pickupDelay = PICKUP_DELAY_TICKS;
		this.noPhysics = false;
		this.setDeltaMovement(velocity);
		noteToRegistry();
	}

	// ---------------- v0.15.1: ownership tracking ----------------

	/** Same as Mjolnir: a copy a recall has already superseded deletes itself rather than becoming a second axe. */
	private boolean discardIfStale() {
		if (!(level() instanceof ServerLevel serverLevel) || !MjolnirRegistry.get(serverLevel).isStale(this.getItem())) {
			return false;
		}
		this.discard();
		return true;
	}

	/** Writes through a working copy + {@link #setItem} so the synched stack is marked dirty (see MjolnirEntity). */
	private void noteToRegistry() {
		if (!registered || !(level() instanceof ServerLevel serverLevel) || this.isRemoved()) {
			return;
		}
		ItemStack working = this.getItem().copy();
		if (!working.is(ModItems.STORMBREAKER)) {
			return;
		}
		MjolnirRegistry registry = MjolnirRegistry.get(serverLevel);
		registry.identify(working);
		registry.noteEntity(working, this, isResting() ? MjolnirStatus.RESTING
				: isReturning() ? MjolnirStatus.RETURNING : MjolnirStatus.THROWN);
		this.setItem(working);
	}

	@Override
	protected double getDefaultGravity() {
		if (isResting()) {
			return isInLava() ? -RESTING_GRAVITY : RESTING_GRAVITY;
		}
		return isReturning() ? 0.0 : OUTBOUND_GRAVITY;
	}

	// ---------------- tick ----------------

	@Override
	public void tick() {
		if (!level().isClientSide()) {
			// v0.15.1: staleness before registration, exactly as MjolnirEntity -- registering would stamp a ghost current
			if (discardIfStale()) {
				return;
			}
			if (!registered) {
				registered = true;
				noteToRegistry();
			}
		}
		if (isResting()) {
			tickResting();
			return;
		}
		if (!level().isClientSide() && !isReturning()) {
			home.outbound(resolveOwner(), false); // v0.18.11: the owner's steps are its way back
		}
		if (tickPinned()) { // v0.16.1: stuck in a Thunder Field's ground
			return;
		}
		boolean returning = isReturning();
		if (returning) {
			if (!steerHome()) {
				return;
			}
		} else if (!level().isClientSide()) {
			flown += this.getDeltaMovement().length();
			sweepPath();
			if (!isReturning() && (flown >= MAX_RANGE || com.projecthero.mod.entity.MjolnirEntity.atTheEdge(this))) {
				beginReturn();
			}
		}
		// (v0.18.11: its steps home are checked against the blocks before they are taken)
		this.noPhysics = isReturning();

		super.tick();

		spawnFlightEffects();
	}

	/** @return false if the axe is done (caught or dropped) and nothing else should run this tick. */
	private boolean steerHome() {
		Player owner = resolveOwner();
		boolean server = !level().isClientSide();
		if (owner == null || !owner.isAlive() || owner.isSpectator() || owner.level() != this.level()) {
			if (server) {
				// v0.15.3: it lies down right here as this same entity, still tracked and callable (it used to become an item)
				settleAsResting(Vec3.ZERO);
			}
			return !server;
		}
		if (server) {
			// v0.17.7: which hand it will land in (the hand it left, or the call key's dual-wield rule) -- synced for the catch pose
			this.entityData.set(DATA_CATCH_HAND, ThorWeaponHands.encode(ThorWeaponHands.plan(owner, ThorWeapon.STORMBREAKER, thrownFrom, recalled)));
		}
		Vec3 target = owner.getEyePosition().subtract(0.0, 0.4, 0.0);
		InteractionHand catchHand = catchHand();
		if (catchHand != null) {
			// v0.17.7: home on that hand's side, so it visibly flies into the raised hand
			Vec3 look = owner.getLookAngle();
			Vec3 flat = new Vec3(look.x, 0.0, look.z);
			flat = flat.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
			net.minecraft.world.entity.HumanoidArm arm = catchHand == InteractionHand.MAIN_HAND ? owner.getMainArm()
					: owner.getMainArm().getOpposite();
			target = target.add(new Vec3(-flat.z, 0.0, flat.x).scale(arm == net.minecraft.world.entity.HumanoidArm.RIGHT ? 0.4 : -0.4));
		}
		if (server) {
			if (!home.look(owner, target)) {
				this.entityData.set(DATA_GUIDE, this.position().toVector3f());
				return hold();
			}
			if (home.direct()) {
				target = home.flight().target();
			}
		} else if (home.guided()) { // v0.18.11: round something, from guide to guide
			Vec3 next = home.next();
			if (next == null) {
				return hold();
			}
			returnSpeed = Math.min(RETURN_SPEED_MAX, returnSpeed + RETURN_ACCELERATION);
			this.setDeltaMovement(next.subtract(this.position()));
			return true;
		}
		boolean direct = !server || home.direct();
		Vec3 toTarget = target.subtract(this.position());
		double distance = toTarget.length();
		if (distance < CATCH_DISTANCE && direct) {
			if (server) {
				catchBy(owner);
				return false;
			}
			this.setDeltaMovement(Vec3.ZERO);
			return true;
		}
		returnSpeed = Math.min(RETURN_SPEED_MAX, returnSpeed + RETURN_ACCELERATION);
		double speed = distance < 4.0 && direct ? Math.min(returnSpeed, Math.max(0.6, distance * 0.6)) : returnSpeed;
		if (!server) {
			Vec3 step = toTarget.scale(speed / distance);
			if (!home.clear(this.position(), this.position().add(step))) {
				return hold(); // v0.18.11: the server's word on the way round is still coming
			}
			this.setDeltaMovement(step);
			return true;
		}
		Vec3 next = home.fly(owner, speed);
		if (home.waiting()) {
			returnSpeed = RETURN_SPEED_MIN;
		}
		if (owner instanceof ServerPlayer sp && this.getItem().has(ModDataComponents.HAMMER_ID)
				&& !((ServerLevel) level()).isPositionEntityTicking(net.minecraft.core.BlockPos.containing(next))) {
			com.projecthero.mod.hammer.FarReturn.carryOn(sp, ThorWeapon.STORMBREAKER, this.getItem(), home.flight(), returnSpeed, recalled, thrownFrom);
			this.discard();
			return false;
		}
		this.entityData.set(DATA_GUIDE, home.direct() ? com.projecthero.mod.hammer.HomeFlight.NO_GUIDE : next.toVector3f());
		Vec3 step = next.subtract(this.position());
		if (step.lengthSqr() < 1.0E-6) {
			return hold();
		}
		this.setDeltaMovement(step);
		return true;
	}

	/** v0.18.11: it hangs where it is for this tick. */
	private boolean hold() {
		this.setDeltaMovement(Vec3.ZERO);
		this.setOldPosAndRot();
		if (this.tickCount % 12 == 0 && level() instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(), 1, 0.15, 0.15, 0.15, 0.0);
		}
		return false;
	}

	/** Lets the client keep simulating the same flight instead of snapping to every (slightly stale) update. */
	@Override
	public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
		if (isResting()) {
			// nothing to simulate -- take the server's word for it, rotation included
			super.lerpTo(x, y, z, yRot, xRot, steps);
			return;
		}
		if (this.distanceToSqr(x, y, z) < (home.guided() ? 8 * 8 : CORRECTION_TOLERANCE_SQR)) {
			return;
		}
		if (isReturning() && (this.distanceToSqr(x, y, z) > 16 * 16 || !home.clear(this.position(), new Vec3(x, y, z)))) {
			this.home.clearGuide(); // v0.18.11: far behind, or something solid in between: there at once, never drawn through it
			this.setPos(x, y, z);
			this.setOldPosAndRot();
			return;
		}
		super.lerpTo(x, y, z, yRot, xRot, steps);
	}

	// ---------------- hitting things ----------------

	/**
	 * Strikes every eligible living thing along this tick's path (up to the first solid block), nearest first. Done by
	 * hand because the projectile's own collision only ever reports the single nearest entity per tick, and a 2.4
	 * block/tick axe would otherwise sail straight past the second mob in a tight group.
	 */
	private void sweepPath() {
		Vec3 start = this.position();
		Vec3 velocity = this.getDeltaMovement();
		Vec3 end = start.add(velocity);
		BlockHitResult wall = level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (wall.getType() != HitResult.Type.MISS) {
			end = wall.getLocation();
		}
		AABB area = this.getBoundingBox().expandTowards(velocity).inflate(1.0);
		List<Entity> candidates = new ArrayList<>(level().getEntities(this, area, this::canHitEntity));
		candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(start)));
		for (Entity candidate : candidates) {
			AABB box = candidate.getBoundingBox().inflate(0.35);
			if (box.contains(start) || box.clip(start, end).isPresent()) {
				strike(candidate);
				if (isReturning()) {
					return;
				}
			}
		}
	}

	@Override
	protected boolean canHitEntity(Entity target) {
		if (level().isClientSide() || isReturning() || isResting() || !(target instanceof LivingEntity)
				|| !super.canHitEntity(target)) {
			return false;
		}
		if (struck.contains(target.getUUID())) {
			return false;
		}
		Player owner = resolveOwner();
		if (target == owner) {
			return false;
		}
		// the thrower's squad and pets, players without PvP, armour stands: it flies straight past them
		return owner == null || ThorTargets.canAffect(owner, target);
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		// Deliberately no super call and no stop: the axe pierces. Damage is all in strike().
		if (!level().isClientSide() && !isResting()) {
			strike(result.getEntity());
		}
	}

	/** One pierce: 20 damage, a shove, lightning on the very first victim; the fourth turns it round. */
	private void strike(Entity target) {
		if (isReturning() || !struck.add(target.getUUID())) {
			return;
		}
		Player owner = resolveOwner();
		var source = level().damageSources().trident(this, owner == null ? this : owner);
		if (target.hurt(source, throwDamage)) {
			if (sunders && target instanceof LivingEntity sundered) {
				com.projecthero.mod.power.ThorSunder.apply(sundered); // v0.17.7 Storm Hurl
			}
			if (target instanceof LivingEntity living) {
				Vec3 push = this.getDeltaMovement().normalize();
				living.knockback(0.6, -push.x, -push.z);
			}
			level().playSound(null, target.blockPosition(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.7f, 1.4f);
		}
		if (!lightningCalled && level() instanceof ServerLevel serverLevel) {
			lightningCalled = true;
			callLightning(serverLevel, owner, target.position());
		}
		pierced++;
		if (pierced >= maxPierce) {
			beginReturn();
		}
	}

	/** Visual-only, like every Thor bolt in the mod: the strike is the axe's 20 damage, the bolt is the spectacle. */
	private static void callLightning(ServerLevel level, Player owner, Vec3 pos) {
		LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
		if (bolt != null) {
			bolt.moveTo(pos.x, pos.y, pos.z);
			bolt.setVisualOnly(true);
			if (owner instanceof ServerPlayer serverPlayer) {
				bolt.setCause(serverPlayer);
			}
			level.addFreshEntity(bolt);
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y + 1.0, pos.z, 30, 0.4, 0.8, 0.4, 0.15);
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		if (isResting()) {
			landOn(result);
			return;
		}
		if (isReturning()) {
			// phasing home through terrain; never pokes buttons, targets or dripstone on the way
			return;
		}
		super.onHitBlock(result);
		if (!level().isClientSide()) {
			level().playSound(null, result.getBlockPos(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.35f, 1.6f);
			if (level() instanceof ServerLevel serverLevel) {
				Vec3 at = result.getLocation();
				serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 14, 0.2, 0.2, 0.2, 0.08);
			}
			beginReturn();
		}
	}

	// ---------------- landing ----------------

	private void catchBy(Player player) {
		ItemStack stack = this.getItem().copy();
		// v0.17.7: one rule for every arrival (ThorWeaponHands) -- back to the hand it was thrown from; on a call, the off hand
		// when he holds Mjolnir (dual wielding, replacing v0.15.1's "the hammer steps back into the pack"); a deliberate call
		// with a full pack still forces the main hand and drops what was held; the registry is noted there
		if (ThorWeaponHands.place(player, stack, ThorWeapon.STORMBREAKER, thrownFrom, recalled) == ThorWeaponHands.Landing.NOWHERE) {
			// v0.15.3: it waits at their feet as a resting axe (still tracked and callable), not as an item
			ThorFeedback.recallInventoryFull(player, ThorWeapon.STORMBREAKER);
			this.setPos(player.getX(), player.getY(), player.getZ());
			settleAsResting(Vec3.ZERO);
			return;
		}
		if (recalled) {
			ThorFeedback.recallArrived(player, ThorWeapon.STORMBREAKER);
		}
		level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8f, 1.1f);
		level().playSound(null, player.blockPosition(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.5f, 1.25f);
		if (level() instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getEyeY() - 0.3, player.getZ(),
					10, 0.3, 0.3, 0.3, 0.02);
		}
		this.home.end();
		this.discard();
	}

	// ---------------- v0.15.3: lying in the world ----------------

	/**
	 * Falls and settles like a resting Mjolnir: the projectile tick moves it, {@link #landOn} stops it dead on the floor,
	 * and its heading is held steady (a stopped projectile's {@code updateRotation} would otherwise swing it round to a
	 * fixed compass direction). In lava it rises gently to the surface instead.
	 */
	private void tickResting() {
		if (pickupDelay > 0) {
			pickupDelay--;
		}
		this.noPhysics = false;
		if (isInLava()) {
			Vec3 v = this.getDeltaMovement();
			this.setDeltaMovement(v.x * 0.9, Math.min(v.y, LAVA_RISE), v.z * 0.9);
		}
		float yaw = this.getYRot();
		float pitch = this.getXRot();
		super.tick();
		this.setYRot(yaw);
		this.setXRot(pitch);
		this.yRotO = yaw;
		this.xRotO = pitch;
	}

	/**
	 * A resting axe meeting a block: on a floor it is set down exactly on the surface and stops; against a wall it loses
	 * its sideways speed and keeps falling; under a ceiling it stops rising. Never a sound -- it is a drop, not a throw.
	 */
	private void landOn(BlockHitResult result) {
		Vec3 v = this.getDeltaMovement();
		switch (result.getDirection()) {
			case UP -> {
				Vec3 at = result.getLocation();
				this.setPos(at.x, at.y, at.z);
				this.setDeltaMovement(Vec3.ZERO);
			}
			case DOWN -> this.setDeltaMovement(v.x, Math.min(0.0, v.y), v.z);
			default -> this.setDeltaMovement(0.0, v.y, 0.0);
		}
	}

	/** A resting axe can be crosshair-targeted, so it can be right-clicked up. */
	@Override
	public boolean isPickable() {
		return !isRemoved() && isResting();
	}

	/** Whether {@code player} may lift a resting axe: creative, or worthy and not the Hulk -- Mjolnir's rule. */
	public static boolean canLift(Player player) {
		return com.projecthero.mod.worthiness.WorthinessEnforcer.bypassesWorthiness(player)
				|| (com.projecthero.mod.worthiness.Worthiness.isWorthy(player)
						&& !com.projecthero.mod.hulk.Hulk.isHulk(player));
	}

	/**
	 * Right-click picks a resting axe up -- like Mjolnir, it never jumps into your pack as you walk past. Only the worthy
	 * can lift it off the ground; anyone else gets Mjolnir's "it will not budge" clang. Main hand if free, else the pack;
	 * with no room at all it stays where it is.
	 */
	@Override
	public net.minecraft.world.InteractionResult interact(Player player, InteractionHand hand) {
		if (level().isClientSide()) {
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
		if (!isResting() || pickupDelay > 0 || this.isRemoved()) {
			return net.minecraft.world.InteractionResult.PASS;
		}
		// v0.17.7 Thor x Super Soldier: the Super Soldier it is lent to may pick it back up
		if (!canLift(player) && !com.projecthero.mod.worthy.WorthyLending.mayLift(player, getItem())) {
			com.projecthero.mod.worthiness.WorthinessEnforcer.playRejectionFeedback(player, this.position());
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
		pickUp(player);
		return net.minecraft.world.InteractionResult.SUCCESS;
	}

	/** Puts the axe in {@code player}'s empty main hand, else the pack. @return false (and nothing moves) if there is no room. */
	public boolean pickUp(Player player) {
		ItemStack stack = this.getItem().copy();
		if (player.getMainHandItem().isEmpty()) {
			player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		} else if (!player.getInventory().add(stack)) {
			return false;
		}
		if (level() instanceof ServerLevel serverLevel && stack.get(ModDataComponents.HAMMER_ID) != null) {
			MjolnirRegistry.get(serverLevel).noteCarried(stack, player, player.getMainHandItem() == stack);
		}
		level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0f, 1.1f);
		this.discard();
		return true;
	}

	// ---------------- presentation ----------------

	private void spawnFlightEffects() {
		if (!(level() instanceof ServerLevel serverLevel) || this.isRemoved() || isResting()) {
			return;
		}
		if (this.tickCount % 2 == 0) {
			Vec3 behind = this.position().subtract(this.getDeltaMovement().scale(0.4));
			serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, behind.x, behind.y, behind.z, 1, 0.05, 0.05, 0.05, 0.0);
		}
		if (this.tickCount % 5 == 0) {
			serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
					SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.3f, 1.2f);
		}
	}

	// ---------------- persistence ----------------
	// The stack ("Item") and the thrower ("Owner") are saved by the superclasses.

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putBoolean(TAG_RETURNING, isReturning());
		tag.putDouble(TAG_FLOWN, flown);
		tag.putInt(TAG_PIERCED, pierced);
		tag.putBoolean(TAG_LIGHTNING, lightningCalled);
		tag.putBoolean(TAG_RECALLED, recalled);
		tag.putBoolean(TAG_RESTING, isResting());
		tag.putInt(TAG_PICKUP_DELAY, pickupDelay);
		tag.putByte(TAG_THROWN_FROM, ThorWeaponHands.encode(thrownFrom));
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		this.entityData.set(DATA_RETURNING, tag.getBoolean(TAG_RETURNING));
		flown = tag.getDouble(TAG_FLOWN);
		pierced = tag.getInt(TAG_PIERCED);
		lightningCalled = tag.getBoolean(TAG_LIGHTNING);
		recalled = tag.getBoolean(TAG_RECALLED);
		this.entityData.set(DATA_RESTING, tag.getBoolean(TAG_RESTING));
		pickupDelay = tag.getInt(TAG_PICKUP_DELAY);
		thrownFrom = tag.contains(TAG_THROWN_FROM) ? ThorWeaponHands.decode(tag.getByte(TAG_THROWN_FROM)) : null;
	}
}
