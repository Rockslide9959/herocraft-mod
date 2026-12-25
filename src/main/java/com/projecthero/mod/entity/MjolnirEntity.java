package com.projecthero.mod.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.diagnostics.TickWatchdog;
import com.projecthero.mod.hammer.MjolnirRegistry;
import com.projecthero.mod.hammer.MjolnirStatus;
import com.projecthero.mod.item.ModItems;
import com.projecthero.mod.power.ThorFeedback;
import com.projecthero.mod.sound.ProjectHeroSounds;
import com.projecthero.mod.worthiness.Worthiness;
import com.projecthero.mod.worthiness.WorthinessEnforcer;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The thrown/flying/dropped Mjolnir.
 *
 * <h2>One authoritative state</h2>
 * Everything the hammer does hangs off a single {@link State}, which is server-authoritative and
 * {@linkplain #DATA_STATE synced} to clients rather than being inferred from a pile of booleans.
 * The whole lifecycle is {@code THROWN -> IMPACT -> RETURNING -> (caught)}, with {@link State#RESTING}
 * as the "lying in the world, waiting" branch.
 *
 * <h2>Why the flight is smooth</h2>
 * The client runs the <em>same</em> simulation the server does and the server barely corrects it.
 * Two things make that possible:
 * <ul>
 *   <li>{@link #DATA_OWNER_ID} carries the owner's entity id over the wire. {@code Projectile}'s own
 *   owner field resolves to {@code null} on the client ({@code findOwner} only looks entities up on a
 *   {@code ServerLevel}), which is what used to make the client bail out of the homing branch
 *   entirely: the returning hammer did not move client-side at all and was dragged along purely by
 *   periodic position packets, which is exactly what the stutter was.</li>
 *   <li>{@link #lerpTo} no longer teleports. Small corrections (the normal case, since both sides
 *   simulate identically) are ignored outright; genuinely large ones are folded in over
 *   {@link #CORRECTION_TICKS} ticks as a decaying offset, so the hammer keeps flying while it
 *   converges instead of snapping backwards.</li>
 * </ul>
 * The entity type's tracking interval is correspondingly relaxed (see {@link ModEntityTypes}):
 * fewer, softer corrections rather than a hard snap every other tick.
 */
public class MjolnirEntity extends ThrowableItemProjectile {
	/**
	 * Outbound speed, in blocks per tick. ~38.5 blocks/second (v0.13.4: raised 10% from the original
	 * ~35): quick enough to feel hurled rather than lobbed, still slow enough to watch it cross a field.
	 * Held exactly every tick (see {@link #tick()}) rather than being a one-off impulse, which -- with
	 * gravity off while airborne -- is what makes the throw a dead-straight line instead of a
	 * trident-style arc.
	 */
	private static final double THROW_SPEED = 1.925;
	/** Return flight starts here and accelerates, so a long recall arrives with real momentum.
	 * v0.13.4: both raised 10%, same as {@link #THROW_SPEED}. */
	private static final double RETURN_SPEED_MIN = 1.21;
	private static final double RETURN_SPEED_MAX = 2.86;
	private static final double RETURN_ACCELERATION = 0.14;
	/**
	 * Final-approach easing: within this distance the hammer is speed-limited to a fraction of the
	 * remaining gap, so the catch decelerates into the hand instead of the hammer vanishing from
	 * five blocks out at full tilt.
	 */
	private static final double RETURN_EASE_DISTANCE = 4.0;
	private static final double RETURN_EASE_FACTOR = 0.5;

	/** ~62 blocks of outbound travel before it turns around on its own. */
	private static final int MAX_OUTBOUND_TICKS = 36;
	/** How long the hammer stays embedded in what it struck before turning for home. */
	private static final int IMPACT_TICKS = 5;
	private static final double RETURN_CATCH_DISTANCE = 1.1;
	/** v0.13.6: raised 11 -> 18. v0.17.7 (Cosmic tier): 18 -> 22, the bottom of the ability range. */
	private static final float DAMAGE = 22.0f;
	/** The return trip hits hard too, but not as hard as a committed throw. */
	private static final float RETURN_DAMAGE = 6.0f;

	/** How close a player has to be to collect a resting hammer by walking into it. */
	private static final double PICKUP_RADIUS = 1.0;
	/** Matches vanilla {@code ItemEntity}'s post-drop grace period before an item can be re-collected. */
	private static final int PICKUP_DELAY_TICKS = 40;

	/**
	 * Squared position error below which a server correction is simply ignored. Both sides run the
	 * same simulation, so anything under half a block is latency, not desync -- and applying it would
	 * yank the hammer backwards by roughly one tick of travel on every single update, which reads as
	 * a stutter even though nothing is actually wrong.
	 */
	private static final double CORRECTION_TOLERANCE_SQR = 0.5 * 0.5;
	/** A real correction is blended in over this many ticks rather than teleporting. */
	private static final int CORRECTION_TICKS = 4;

	/** How often the flight whoosh is emitted while airborne. */
	private static final int WHOOSH_INTERVAL_TICKS = 8;


	private static final EntityDataAccessor<Byte> DATA_STATE =
			SynchedEntityData.defineId(MjolnirEntity.class, EntityDataSerializers.BYTE);
	/** The owner's entity id, or -1. Present so the client can run the homing simulation too. */
	private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
			SynchedEntityData.defineId(MjolnirEntity.class, EntityDataSerializers.INT);
	/** Hammer Volley's current target entity id, or -1 -- synced (same reasoning as {@link #DATA_OWNER_ID})
	 * so the client can render the same flight/orbit the server is actually doing, rather than the
	 * client falling back to "no target" every tick since {@code getEntitiesOfClass} target *selection*
	 * only ever runs on the server. */
	private static final EntityDataAccessor<Integer> DATA_VOLLEY_TARGET_ID =
			SynchedEntityData.defineId(MjolnirEntity.class, EntityDataSerializers.INT);
	/** Whether the hammer is currently orbiting {@link #DATA_VOLLEY_TARGET_ID} (single-target case)
	 * rather than closing in on it. */
	private static final EntityDataAccessor<Boolean> DATA_VOLLEY_ORBITING =
			SynchedEntityData.defineId(MjolnirEntity.class, EntityDataSerializers.BOOLEAN);
	/** v0.16.1: stuck in a Thunder Field's ground (see {@link #pinAt}). */
	private static final EntityDataAccessor<Boolean> DATA_PINNED =
			SynchedEntityData.defineId(MjolnirEntity.class, EntityDataSerializers.BOOLEAN);
	/** Server: ticks left pinned. Not saved (a reload lets it fly home). */
	private int pinTicks;

	/**
	 * v0.16.1: Thunder Field -- stay slammed into the ground where it struck for {@code ticks}, then fly home as a
	 * struck hammer always does. Only from a throw that has just struck (IMPACT) or is still flying.
	 */
	public void pinAt(Vec3 at, int ticks) {
		if (level().isClientSide()) {
			return;
		}
		State state = getState();
		if (state != State.IMPACT && state != State.THROWN) {
			return;
		}
		if (state == State.THROWN) {
			this.impactTicks = 0;
			setState(State.IMPACT);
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

	/** v0.18.11: where it is this tick on a way home that isn't the straight line ({@link com.projecthero.mod.hammer.HomeFlight}). */
	private static final EntityDataAccessor<org.joml.Vector3f> DATA_GUIDE =
			SynchedEntityData.defineId(MjolnirEntity.class, EntityDataSerializers.VECTOR3);
	/** v0.18.11 (user: "it cant return to the player through blocks it must find an open path"). */
	private final com.projecthero.mod.hammer.HomeFlight home = new com.projecthero.mod.hammer.HomeFlight(this);

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DATA_GUIDE.equals(key) && home != null && level().isClientSide()) {
			home.guide(this.entityData.get(DATA_GUIDE));
		}
	}

	private static final String TAG_STATE = "ProjectHeroState";
	private static final String TAG_TICKS_ALIVE = "ProjectHeroTicksAlive";
	private static final String TAG_PICKUP_DELAY = "ProjectHeroPickupDelay";
	private static final String TAG_PICKUP_ARMED = "ProjectHeroPickupArmed";
	private static final String TAG_IMPACT_TICKS = "ProjectHeroImpactTicks";
	private static final String TAG_THROWN_FROM = "ProjectHeroThrownFrom";

	/**
	 * v0.17.7: the hand it was thrown from (null: not thrown from a hand -- a drop, a crater, a rebuilt recall). It comes back
	 * to that hand ({@link com.projecthero.mod.hammer.ThorWeaponHands}). Server, saved.
	 */
	private InteractionHand thrownFrom;

	/** v0.17.7: the hand it will land in on the way home ({@code ThorWeaponHands.HAND_*}), so every client raises that arm. */
	private static final EntityDataAccessor<Byte> DATA_CATCH_HAND =
			SynchedEntityData.defineId(MjolnirEntity.class, EntityDataSerializers.BYTE);

	/** v0.17.7: which hand threw it -- it lands back in that hand when it returns, if the hand is still free. */
	public void setThrownFrom(InteractionHand hand) {
		this.thrownFrom = hand;
	}

	public InteractionHand thrownFrom() {
		return thrownFrom;
	}

	/** v0.17.7: the hand the returning hammer will land in, or null (the pack, or not returning). Both sides. */
	public InteractionHand catchHand() {
		SynchedEntityData data = this.getEntityData();
		return data == null || getState() != State.RETURNING ? null
				: com.projecthero.mod.hammer.ThorWeaponHands.decode(data.get(DATA_CATCH_HAND));
	}

	/** v0.17.7: who the returning hammer is flying to (both sides), or null. */
	public Player catchOwner() {
		return getState() == State.RETURNING ? resolveOwner() : null;
	}

	/**
	 * What the hammer is currently doing -- the single switch the rest of the class reads. Mirrored
	 * into the persistent {@link com.projecthero.mod.hammer.HammerRecord} as a {@link MjolnirStatus} so
	 * an unloaded hammer can still be described accurately.
	 */
	public enum State {
		/** Thrown, flying away from the player. Collides with blocks normally. */
		THROWN,
		/** Just struck something; held in place for a beat before turning for home. */
		IMPACT,
		/** Flying home (impact, throw timeout, or the call keybind). v0.18.11: along an open way, never through a block. */
		RETURNING,
		/** Lying in the world: dropped, ejected, or set down. Waits to be picked up or called. */
		RESTING,
		/** v0.13.4: "Hammer Volley" -- autonomously strikes nearby enemies in sequence for a fixed
		 * duration, or orbits and re-strikes a single target if there is only one. Phases through
		 * terrain (unlike {@link #RETURNING}); ends early into {@link #RETURNING} if recalled. See
		 * {@link com.projecthero.mod.power.ThorPowers#hammerVolley}. */
		VOLLEY;

		private static final State[] BY_ID = values();

		static State byId(byte id) {
			return id >= 0 && id < BY_ID.length ? BY_ID[id] : RESTING;
		}
	}

	private int ticksAlive = 0;
	private int impactTicks = 0;
	private int pickupDelay = 0;
	private double returnSpeed = RETURN_SPEED_MIN;

	// ---------------- volley state (v0.13.4) ----------------
	/** Server-only: ticks left in the whole volley, and ticks left before the next orbit re-strike.
	 * The current target and whether it's being orbited are synced (see {@link #DATA_VOLLEY_TARGET_ID}
	 * / {@link #DATA_VOLLEY_ORBITING}) since the client needs those to render the same flight the
	 * server is actually doing -- target *selection* only ever runs on the server. */
	private int volleyTicksLeft = 0;
	private int volleyOrbitTicksLeft = 0;

	/** Entities already struck during the current return flight -- see {@link #onHitEntity}. */
	private final Set<UUID> hitDuringReturn = new HashSet<>();

	/**
	 * v0.17.7 Whirlwind Throw ({@code ThorMjolnirKit}): the outbound throw's damage per hit and how many more living
	 * things it may tear through before it stops (0 = the ordinary throw, which stops on the first). Server only, not saved.
	 */
	private float throwDamage = DAMAGE;
	private int pierceLeft = 0;
	private final Set<UUID> piercedOutbound = new HashSet<>();

	/** v0.17.7: a piercing throw -- {@code damage} on each of up to {@code pierce} targets before it turns for home. */
	public void setSpecialThrow(float damage, int pierce) {
		this.throwDamage = damage;
		this.pierceLeft = Math.max(0, pierce);
		this.piercedOutbound.clear();
	}

	/** Decaying client-side correction toward the last server position. See {@link #lerpTo}. */
	private Vec3 correction = Vec3.ZERO;
	private int correctionTicks = 0;

	/** Set once the server has given this hammer its identity and told the registry where it is. */
	private boolean registered = false;

	/**
	 * Whether the catch should announce itself. Only a return the player actually <em>asked</em> for
	 * says "Mjolnir returned" -- an ordinary throw comes back every single time, and narrating that
	 * on the action bar would be constant noise rather than feedback.
	 */
	private boolean announceArrival = false;

	/**
	 * Walk-over pickup is disarmed until every player has stepped out of {@link #PICKUP_RADIUS} at
	 * least once. Without this, a hammer dropped with the drop key lands on top of the player who
	 * dropped it and is instantly collected again. Dropping and calling stay two separate deliberate
	 * actions: a dropped hammer stays put until you walk back to it or press the call key.
	 *
	 * <p>Only correct for a hammer that starts at a player's own feet, though -- see
	 * {@link #createResting(Level, Entity, ItemStack, Vec3, Vec3, boolean)}'s {@code armedImmediately}
	 * parameter for the natural-crater case, where nobody has touched it yet and this default would
	 * otherwise strand a player who walks straight up to it and stops.
	 */
	private boolean pickupArmed = true;

	public MjolnirEntity(EntityType<? extends MjolnirEntity> type, Level level) {
		super(type, level);
	}

	public MjolnirEntity(Level level, LivingEntity owner) {
		super(ModEntityTypes.MJOLNIR, owner, level);
		this.setItem(new ItemStack(ModItems.MJOLNIR));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, (byte) State.THROWN.ordinal());
		builder.define(DATA_OWNER_ID, -1);
		builder.define(DATA_VOLLEY_TARGET_ID, -1);
		builder.define(DATA_VOLLEY_ORBITING, false);
		builder.define(DATA_PINNED, false);
		builder.define(DATA_CATCH_HAND, com.projecthero.mod.hammer.ThorWeaponHands.HAND_NONE);
		builder.define(DATA_GUIDE, com.projecthero.mod.hammer.HomeFlight.NO_GUIDE);
	}

	/**
	 * A hammer lying in the world rather than one actively in flight -- a drop, a worthiness
	 * ejection, or a vanilla {@link ItemEntity} converted by {@code ItemEntityMixin}. Carries over
	 * the real item stack (so the bound owner and the hammer's identity survive) instead of a blank
	 * one, and starts with pickup disarmed so it stays on the ground where it landed.
	 */
	public static MjolnirEntity createResting(Level level, Entity owner, ItemStack stack, Vec3 pos, Vec3 velocity) {
		return createResting(level, owner, stack, pos, velocity, false);
	}

	/**
	 * @param armedImmediately Whether walk-over pickup is live from the very first tick, instead of
	 *                         requiring every player to step out of {@link #PICKUP_RADIUS} once first
	 *                         (see {@link #pickupArmed}'s own javadoc). {@code false} (the 5-arg
	 *                         overload) is correct for anything that lands at a player's own feet --
	 *                         a Q-drop or a worthiness ejection -- so they cannot instantly re-collect
	 *                         what they just let go of. It is the WRONG default for a natural crater's
	 *                         hammer, which has never been near any player: found the hard way via
	 *                         this project's gametest suite ({@code restingHammerIsPickedUpByWorthyPlayer}
	 *                         failed) -- a player who walks straight up to a freshly discovered hammer
	 *                         and stops within {@link #PICKUP_RADIUS} never gets it, because arming
	 *                         requires the radius to have been empty at some point, which it never is
	 *                         if they walked in and stayed. {@link com.projecthero.mod.worldgen.CraterAmbience}
	 *                         passes {@code true} for exactly this reason.
	 */
	public static MjolnirEntity createResting(Level level, Entity owner, ItemStack stack, Vec3 pos, Vec3 velocity,
			boolean armedImmediately) {
		MjolnirEntity entity = new MjolnirEntity(ModEntityTypes.MJOLNIR, level);
		entity.setItem(stack.copy());
		entity.setPos(pos.x, pos.y, pos.z);
		if (owner != null) {
			entity.setOwner(owner);
		}
		// Keeps whatever velocity the caller handed in (a Q-drop's normal forward-toss impulse from
		// vanilla's own drop physics, most notably -- see ItemEntityMixin) rather than the zero
		// settleAsResting() normally settles to, so a dropped hammer arcs forward and down like any
		// other dropped item instead of falling straight from wherever it was promoted.
		entity.settleAsResting(velocity);
		if (armedImmediately) {
			entity.pickupArmed = true;
		}
		return entity;
	}

	/**
	 * A hammer that has just been recalled from somewhere it could not be reached (an unloaded
	 * chunk, another dimension) and is flying in from a distance. See
	 * {@link com.projecthero.mod.hammer.MjolnirRecall}.
	 */
	public static MjolnirEntity createReturning(Level level, Player owner, ItemStack stack, Vec3 pos) {
		MjolnirEntity entity = new MjolnirEntity(ModEntityTypes.MJOLNIR, level);
		entity.setItem(stack.copy());
		entity.setPos(pos.x, pos.y, pos.z);
		entity.setOwner(owner);
		entity.beginReturn();
		entity.announceArrival = true;
		return entity;
	}

	/** v0.18.11: one that flew the empty stretch as a {@link com.projecthero.mod.hammer.FarReturn} is in sight again. */
	public static MjolnirEntity comingHome(Level level, Player owner, ItemStack stack, com.projecthero.mod.ironman.suit.flight.SoloFlight flight,
			double speed, boolean announce, InteractionHand from) {
		MjolnirEntity entity = createReturning(level, owner, stack, flight.pos());
		entity.home.take(flight);
		entity.returnSpeed = speed;
		entity.announceArrival = announce;
		entity.thrownFrom = from;
		return entity;
	}

	/** v0.18.11: it can't get in to its owner (or out to them) and waits there. Server. */
	public boolean waitingOutside() {
		return getState() == State.RETURNING && home.waiting();
	}

	/** v0.18.11: called again while it waits: it lies down where it is, still theirs. */
	public void leaveHere() {
		settleAsResting();
	}

	/** v0.18.11: for the tests and trials. */
	public com.projecthero.mod.hammer.HomeFlight homeFlight() {
		return home;
	}

	/** v0.18.11: its way home may lead past a portal; it doesn't go in. */
	@Override
	public boolean canUsePortal(boolean allowPassengers) {
		return getState() != State.RETURNING && super.canUsePortal(allowPassengers);
	}

	public void throwFromPlayer(Player player, Vec3 direction) {
		Vec3 aim = direction.normalize();
		this.setPos(player.getX() + aim.x, player.getEyeY() - 0.1, player.getZ() + aim.z);
		this.setDeltaMovement(aim.scale(THROW_SPEED));
		this.hasImpulse = true;
		this.ticksAlive = 0;
		setState(State.THROWN);
	}

	// ---------------- state ----------------

	public State getState() {
		// Reachable from the superclass constructor (getDefaultGravity) before the synched data is
		// built; the airborne default is the safe answer there.
		SynchedEntityData data = this.getEntityData();
		return data == null ? State.THROWN : State.byId(data.get(DATA_STATE));
	}

	private void setState(State state) {
		if (level().isClientSide()) {
			// Server-authoritative: clients read the synced value and never write it. A client that
			// locally decides "that was a block hit" would otherwise fight the incoming sync.
			return;
		}
		if (getState() != state) {
			this.entityData.set(DATA_STATE, (byte) state.ordinal());
			noteToRegistry();
		}
	}

	/** Maps the entity's state onto the value stored in the persistent record. */
	private MjolnirStatus statusForRecord() {
		return switch (getState()) {
			case THROWN -> MjolnirStatus.THROWN;
			case IMPACT -> MjolnirStatus.IMPACT;
			case RETURNING -> MjolnirStatus.RETURNING;
			case RESTING -> MjolnirStatus.RESTING;
			// No dedicated record status for a volley -- it is a form of being "out and flying under its
			// own power," same as THROWN, for the purpose of describing an unloaded hammer's whereabouts.
			case VOLLEY -> MjolnirStatus.THROWN;
		};
	}

	@Override
	public void setOwner(Entity owner) {
		super.setOwner(owner);
		if (!level().isClientSide()) {
			this.entityData.set(DATA_OWNER_ID, owner == null ? -1 : owner.getId());
		}
	}

	/**
	 * The owner, resolved on either side. On the server this is {@code Projectile}'s own field; on
	 * the client it comes from {@link #DATA_OWNER_ID}, because {@code Projectile.findOwner} only
	 * looks entities up on a {@code ServerLevel} and therefore always answers {@code null} there.
	 */
	private Player resolveOwner() {
		Entity owner = this.getOwner();
		if (owner instanceof Player player) {
			return player;
		}
		int id = this.entityData.get(DATA_OWNER_ID);
		if (id >= 0 && level().getEntity(id) instanceof Player player) {
			return player;
		}
		return null;
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.MJOLNIR;
	}

	/**
	 * Zero while the hammer is airborne: Thor's hammer flies in a straight line, it does not arc like
	 * a thrown trident. Gravity comes back only once it has {@linkplain State#RESTING settled}, so a
	 * dropped/ejected hammer still falls to the floor instead of hanging in mid-air -- a little
	 * stronger than a vanilla dropped item's own gravity (~0.04) so it reads as heavy rather than
	 * floaty on the way down, without needing any bounce (there isn't one: {@link #onHitBlock} stops
	 * it dead on contact) to sell the weight.
	 */
	@Override
	protected double getDefaultGravity() {
		return getState() == State.RESTING ? 0.055 : 0.0;
	}

	// ---------------- client/server position sync ----------------

	/**
	 * Folds a server position update into the local simulation instead of teleporting to it.
	 *
	 * <p>Vanilla's {@code Entity.lerpTo} is a hard {@code setPos}, and the packet it comes from
	 * describes where the hammer was when the packet was <em>sent</em>. For a fast projectile that
	 * means every update yanks it a tick's worth of travel backwards -- the visible stutter. Since
	 * both sides run the same simulation here, a small disagreement is latency and is discarded; a
	 * large one is a real desync and is blended in over a few ticks as an offset applied on top of
	 * ordinary movement, so the hammer never stops or reverses while it converges.
	 *
	 * <p>Rotation is deliberately ignored for a flying hammer: it is derived from the velocity
	 * locally every tick and is far smoother than the byte-quantised angle on the wire.
	 */
	@Override
	public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
		if (getState() == State.RESTING) {
			// Nothing to simulate -- take the server's word for it, rotation included.
			super.lerpTo(x, y, z, yRot, xRot, steps);
			return;
		}

		double errorSqr = this.distanceToSqr(x, y, z);
		if (home.guided() && errorSqr < 8 * 8) {
			return; // v0.18.11: it flies from guide to guide; a correction would pull it off the way
		}
		if (errorSqr < CORRECTION_TOLERANCE_SQR) {
			this.correction = Vec3.ZERO;
			this.correctionTicks = 0;
			return;
		}

		if (getState() == State.RETURNING && (errorSqr > 16 * 16 || !home.clear(this.position(), new Vec3(x, y, z)))) {
			this.correction = Vec3.ZERO; // v0.18.11: far behind, or something solid in between: there at once, never drawn through it
			this.correctionTicks = 0;
			this.home.clearGuide();
			this.setPos(x, y, z);
			this.setOldPosAndRot();
			return;
		}
		this.correction = new Vec3(x, y, z).subtract(this.position());
		this.correctionTicks = CORRECTION_TICKS;
	}

	private void applyPendingCorrection() {
		if (correctionTicks <= 0) {
			return;
		}
		Vec3 step = correction.scale(1.0 / correctionTicks);
		this.setPos(this.getX() + step.x, this.getY() + step.y, this.getZ() + step.z);
		this.correction = correction.subtract(step);
		this.correctionTicks--;
	}

	// ---------------- tick ----------------

	@Override
	public void tick() {
		// Order matters: the staleness check has to run *before* registration. Registering brings the
		// stack's generation up to the record's, which for a ghost hammer -- the original, whose
		// chunk has just loaded after a recall already reconstructed it elsewhere -- would quietly
		// promote it back to valid and leave two Mjolnirs in the world.
		if (!level().isClientSide()) {
			if (discardIfStale()) {
				return;
			}
			if (!registered) {
				registerWithRegistry();
			}
		}

		if (pickupDelay > 0) {
			pickupDelay--;
		}

		applyPendingCorrection();

		State state = getState();

		if (!level().isClientSide() && state != State.RESTING && state != State.RETURNING) {
			home.outbound(resolveOwner(), state == State.VOLLEY); // v0.18.11: the owner's steps are its way back
		}

		if (state == State.RESTING) {
			// See TickWatchdog's javadoc -- a permanent, silent-unless-anomalous timing guard around
			// exactly the tick path a "the world sometimes completely freezes" report named (a
			// natural, unclaimed hammer's own per-tick work), not temporary debug spam.
			TickWatchdog.run("MjolnirEntity.tickResting", this::tickResting);
			return;
		}

		switch (state) {
			case IMPACT -> {
				if (isPinned()) { // v0.16.1: held in a Thunder Field's ground; the impact pause resumes after
					this.setDeltaMovement(Vec3.ZERO);
					this.xo = this.getX();
					this.yo = this.getY();
					this.zo = this.getZ();
					this.yRotO = this.getYRot();
					this.xRotO = this.getXRot();
					if (!level().isClientSide() && --pinTicks <= 0) {
						this.entityData.set(DATA_PINNED, false);
					}
					return;
				}
				tickImpact();
				return;
			}
			case VOLLEY -> {
				tickVolley();
				return;
			}
			case RETURNING -> {
				if (!tickReturning()) {
					return;
				}
			}
			case THROWN -> {
				tickThrown();
				if (atTheEdge(this)) { // v0.18.11: it would stop there, out of everyone's reach
					beginReturn();
					return;
				}
			}
			default -> {
			}
		}

		// super.tick() calls updateRotation() itself, which reads the velocity we just set above and
		// eases the model's heading 20% of the way toward it. Doing it here as well would double that
		// rate and lose the smoothing; the important part is only that the velocity is final before
		// the call. It runs on both sides, so the renderer always has a locally-derived heading
		// rather than the byte-quantised one off the wire.
		super.tick();

		ticksAlive++;
		if (getState() == State.THROWN && ticksAlive > MAX_OUTBOUND_TICKS) {
			beginReturn();
		}

		spawnFlightEffects();
	}

	private void tickResting() {
		// Lying in the world: just fall/settle normally (onHitBlock stops it dead on contact instead
		// of letting it sink through the floor), no homing or timeout logic.
		//
		// The rotation is held across the tick because vanilla's updateRotation() derives facing from
		// velocity, and a stopped hammer's velocity is zero -- which would keep snapping its yaw to a
		// fixed compass direction as it settles. MjolnirEntityRenderer stands a resting hammer
		// upright and uses only that yaw, so holding it steady keeps the hammer pointing the way it
		// was travelling when it landed.
		float restingYRot = this.getYRot();
		float restingXRot = this.getXRot();

		super.tick();

		this.setYRot(restingYRot);
		this.setXRot(restingXRot);
		this.yRotO = restingYRot;
		this.xRotO = restingXRot;

		if (!level().isClientSide()) {
			updatePickupArming();
			// No walk-over pickup any more ("changes 14"): a resting Mjolnir is collected only by
			// right-clicking it (see #interact), so it doesn't silently jump into your inventory as
			// you pass by. tryPickup() still exists for that interaction path.
		}
	}

	private void tickImpact() {
		this.setDeltaMovement(Vec3.ZERO);

		// Projectile.updateRotation() (called inside super.tick(), unconditionally, every tick) eases
		// yaw/pitch 20% of the way toward atan2(0, 0) = (0, 0) whenever velocity is zero -- it has no
		// "don't touch rotation if not moving" guard. Left alone, that would make the hammer visibly
		// drift back toward a level, forward-facing angle during the impact pause instead of staying
		// stuck at the angle it struck, undoing the whole point of a freeze. Same fix as
		// tickResting() below: hold the angle across the super.tick() call.
		float frozenYRot = this.getYRot();
		float frozenXRot = this.getXRot();

		super.tick();

		this.setYRot(frozenYRot);
		this.setXRot(frozenXRot);
		this.yRotO = frozenYRot;
		this.xRotO = frozenXRot;

		if (!level().isClientSide() && ++impactTicks >= IMPACT_TICKS) {
			beginReturn();
		}
	}

	/** @return true if the flight should continue this tick, false if the hammer is done. */
	private boolean tickReturning() {
		Player owner = resolveOwner();
		if (owner == null || !owner.isAlive() || owner.level() != this.level()) {
			// The owner logged out, died, or changed dimension mid-flight. Settle where we are; the
			// persistent record keeps the hammer callable, so nothing is lost.
			if (!level().isClientSide()) {
				settleAsResting();
			}
			return false;
		}

		if (!level().isClientSide()) {
			// v0.17.7: which hand it will land in (the hand it left, or the call key's dual-wield rule) -- synced for the catch pose
			this.entityData.set(DATA_CATCH_HAND, com.projecthero.mod.hammer.ThorWeaponHands.encode(
					com.projecthero.mod.hammer.ThorWeaponHands.plan(owner, com.projecthero.mod.hammer.ThorWeapon.MJOLNIR, thrownFrom,
							announceArrival)));
		}
		Vec3 target = catchTarget(owner);
		if (level().isClientSide()) {
			if (home.guided()) { // v0.18.11: round something, from guide to guide
				Vec3 next = home.next();
				if (next == null) {
					return hold();
				}
				returnSpeed = Math.min(RETURN_SPEED_MAX, returnSpeed + RETURN_ACCELERATION);
				this.setDeltaMovement(next.subtract(this.position()));
				return true;
			}
		} else {
			if (!home.look(owner, target)) {
				this.entityData.set(DATA_GUIDE, this.position().toVector3f());
				return hold();
			}
			if (home.direct()) {
				target = home.flight().target();
			}
		}
		Vec3 toTarget = target.subtract(this.position());
		double distance = toTarget.length();

		if (distance < RETURN_CATCH_DISTANCE && (level().isClientSide() || home.direct())) {
			if (!level().isClientSide()) {
				catchBy(owner);
			}
			return false;
		}

		returnSpeed = Math.min(RETURN_SPEED_MAX, returnSpeed + RETURN_ACCELERATION);
		double speed = returnSpeed;
		if (distance < RETURN_EASE_DISTANCE && (level().isClientSide() || home.direct())) {
			// Ease the last few blocks so the catch decelerates into the hand.
			speed = Math.min(speed, Math.max(RETURN_SPEED_MIN * 0.6, distance * RETURN_EASE_FACTOR));
		}

		// Head straight for the target. This used to steer the heading toward the target by a
		// bounded turn per tick instead of re-aiming dead-on every tick -- meant to read as smooth
		// curved flight, but in practice (especially recalling a hammer that was flying off at an
		// angle, or lying somewhere off to the side) it produced a wide, looping arc before the
		// hammer even pointed at the player, which read as wrong, not smooth. Direct homing is what
		// "just fly back to me" actually looks like.
		if (level().isClientSide()) {
			Vec3 step = toTarget.scale(speed / distance);
			if (!home.clear(this.position(), this.position().add(step))) {
				return hold(); // v0.18.11: the server's word on the way round is still coming
			}
			this.setDeltaMovement(step);
			return true;
		}
		// v0.18.11: the server flies it, straight at the hand when that can be seen, else along the open way
		Vec3 next = home.fly(owner, speed);
		if (home.waiting()) {
			returnSpeed = RETURN_SPEED_MIN;
		}
		if (owner instanceof net.minecraft.server.level.ServerPlayer sp && this.getItem().has(com.projecthero.mod.item.ModDataComponents.HAMMER_ID)
				&& !((ServerLevel) level()).isPositionEntityTicking(net.minecraft.core.BlockPos.containing(next))) {
			com.projecthero.mod.hammer.FarReturn.carryOn(sp, com.projecthero.mod.hammer.ThorWeapon.MJOLNIR, this.getItem(), home.flight(), returnSpeed,
					announceArrival, thrownFrom);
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

	/** v0.18.11: it hangs where it is for this tick, facing the way it came. */
	private boolean hold() {
		this.setDeltaMovement(Vec3.ZERO);
		this.setOldPosAndRot();
		if (this.tickCount % 12 == 0 && level() instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(), 1, 0.15, 0.15, 0.15, 0.0);
		}
		return false;
	}

	/** Its next step would take it out of the land that is ticking. */
	public static boolean atTheEdge(Entity e) {
		return e.level() instanceof ServerLevel l && !l.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(e.position().add(e.getDeltaMovement())));
	}

	private void tickThrown() {
		// ThrowableProjectile.tick() bleeds 1% of the velocity away every tick as air drag. Left
		// alone that decelerates the throw over its life; re-asserting the speed along the current
		// heading each tick keeps it constant. Direction is read back off the velocity rather than
		// stored, because with gravity off nothing else ever changes it.
		Vec3 velocity = this.getDeltaMovement();
		if (velocity.lengthSqr() > 1.0E-6) {
			this.setDeltaMovement(velocity.scale(THROW_SPEED / velocity.length()));
		}
	}

	// ---------------- hammer volley (v0.13.4, key V) ----------------

	private static final double VOLLEY_RANGE = 25.0;
	/** v0.13.6: slowed 20% (2.0 -> 1.6) -- players wanted the volley to read less like a teleport. */
	private static final double VOLLEY_SPEED = 1.6;
	private static final double VOLLEY_CATCH_DISTANCE = 1.3;
	private static final float VOLLEY_DAMAGE = 11.0f; // same as a thrown hammer's own hit (see DAMAGE above)
	private static final int VOLLEY_ORBIT_TICKS = 2 * 20;
	private static final double VOLLEY_ORBIT_RADIUS = 2.5;
	private static final double VOLLEY_ORBIT_ANGULAR_SPEED = 0.35; // radians/tick
	/** v0.13.6: with no target in range, Mjolnir circles the owner at this radius instead of just
	 * hovering in place. */
	private static final double VOLLEY_IDLE_ORBIT_RADIUS = 3.0;

	/** Launches the hammer out of {@code player}'s hand into Hammer Volley for {@code durationTicks}. */
	public void startVolley(Player player, int durationTicks) {
		this.setOwner(player);
		this.setPos(player.getX(), player.getEyeY() - 0.1, player.getZ());
		this.setDeltaMovement(Vec3.ZERO);
		this.volleyTicksLeft = durationTicks;
		this.volleyOrbitTicksLeft = 0;
		setVolleyTarget(-1, false);
		setState(State.VOLLEY);
	}

	/**
	 * Autonomously strikes the nearest-to-owner living entities within {@link #VOLLEY_RANGE} in
	 * sequence, looping through all of them for the volley's whole duration; a single target is
	 * orbited for {@link #VOLLEY_ORBIT_TICKS} between hits instead (there is nowhere else to fly to).
	 * Ends into {@link #RETURNING} when the duration runs out, or immediately if {@link #recall} is
	 * called on this entity from anywhere (the outer {@link #tick} dispatch just reads the new state
	 * next tick, same as any other interruption of an in-progress flight).
	 *
	 * <p>Target <em>selection</em> only ever runs on the server ({@code getEntitiesOfClass} against
	 * whatever candidates the server considers valid), but the actual flight/orbit movement below runs
	 * identically on both sides against the synced {@link #DATA_VOLLEY_TARGET_ID} /
	 * {@link #DATA_VOLLEY_ORBITING} -- the same "client simulates the same thing the server does" shape
	 * {@link #tickReturning} already uses, so the client renders the real flight instead of guessing.
	 */
	private void tickVolley() {
		Player owner = resolveOwner();
		if (owner == null || !owner.isAlive() || owner.level() != this.level()) {
			if (!level().isClientSide()) {
				settleAsResting();
			}
			return;
		}

		if (!level().isClientSide() && --volleyTicksLeft <= 0) {
			beginReturn();
			super.tick();
			spawnFlightEffects();
			return;
		}

		LivingEntity target = resolveVolleyTarget();
		if (target == null && !level().isClientSide()) {
			advanceVolleyTarget(owner, -1);
			target = resolveVolleyTarget();
		}

		if (target == null) {
			// Nothing in range: circle the owner at a 3-block radius rather than idling in place.
			double angle = this.tickCount * VOLLEY_ORBIT_ANGULAR_SPEED;
			Vec3 idleCenter = owner.position().add(0.0, owner.getBbHeight() + 1.0, 0.0);
			Vec3 idleOrbitPoint = idleCenter.add(Math.cos(angle) * VOLLEY_IDLE_ORBIT_RADIUS, 0.0,
					Math.sin(angle) * VOLLEY_IDLE_ORBIT_RADIUS);
			this.setDeltaMovement(idleOrbitPoint.subtract(this.position()).scale(0.3));
			super.tick();
			spawnFlightEffects();
			return;
		}

		Vec3 center = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
		if (this.entityData.get(DATA_VOLLEY_ORBITING)) {
			// A deterministic, unsynced angle derived from tickCount: both sides increment it every
			// tick they exist, so the swirl looks the same on each side without needing to sync the
			// angle itself -- only whether we are orbiting at all.
			double angle = this.tickCount * VOLLEY_ORBIT_ANGULAR_SPEED;
			Vec3 orbitPoint = center.add(Math.cos(angle) * VOLLEY_ORBIT_RADIUS, 0.0, Math.sin(angle) * VOLLEY_ORBIT_RADIUS);
			this.setDeltaMovement(orbitPoint.subtract(this.position()).scale(0.5));
			if (!level().isClientSide() && --volleyOrbitTicksLeft <= 0) {
				strikeVolleyTarget(owner, target);
			}
		} else {
			Vec3 toTarget = center.subtract(this.position());
			double distance = toTarget.length();
			if (distance < VOLLEY_CATCH_DISTANCE) {
				if (!level().isClientSide()) {
					strikeVolleyTarget(owner, target);
				}
			} else {
				this.setDeltaMovement(toTarget.scale(VOLLEY_SPEED / distance));
			}
		}
		super.tick();
		spawnFlightEffects();
	}

	private void strikeVolleyTarget(Player owner, LivingEntity target) {
		var damageSource = level().damageSources().trident(this, owner);
		if (com.projecthero.mod.power.ThorTargets.canAffect(owner, target) && target.hurt(damageSource, VOLLEY_DAMAGE)) {
			target.knockback(0.5, this.getX() - target.getX(), this.getZ() - target.getZ());
			level().playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0f, 1.0f);
			if (level() instanceof ServerLevel serverLevel) {
				serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
						target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 12, 0.3, 0.3, 0.3, 0.05);
			}
		}
		advanceVolleyTarget(owner, target.getId());
	}

	/**
	 * Picks the next target, closest-to-owner first among anything not just struck; if exactly one
	 * candidate exists (so the "next" pick is unavoidably the one just hit), arms the orbit instead of
	 * an instant re-hit. Also the initial pick (called with {@code justHitId == -1}), where the orbit
	 * never arms before a target's first hit. Server-only -- every call site is already gated.
	 *
	 * <p>v0.14.0: excludes the owner's own squadmates, the same {@code SquadManager.sameSquad} check
	 * {@link com.projecthero.mod.greenlantern.construct.GreenLanternConstructs} already uses to keep a
	 * friendly-fire-off ability from ever picking a teammate -- the hammer used to happily orbit-strike
	 * squadmates standing near the fight.
	 */
	private void advanceVolleyTarget(Player owner, int justHitId) {
		// v0.14.4: the shared Thor target rule -- also spares squad pets and, with PvP off, every other player
		List<LivingEntity> candidates = new ArrayList<>(level().getEntitiesOfClass(LivingEntity.class,
				owner.getBoundingBox().inflate(VOLLEY_RANGE), e -> com.projecthero.mod.power.ThorTargets.isHostile(owner, e))); // v0.14.20: auto-picks, rule 2
		candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(owner)));

		if (candidates.isEmpty()) {
			setVolleyTarget(-1, false);
			return;
		}

		LivingEntity chosen = candidates.size() == 1 ? candidates.get(0)
				: candidates.stream().filter(e -> e.getId() != justHitId).findFirst().orElse(candidates.get(0));
		boolean orbit = candidates.size() == 1 && chosen.getId() == justHitId;
		setVolleyTarget(chosen.getId(), orbit);
		volleyOrbitTicksLeft = orbit ? VOLLEY_ORBIT_TICKS : 0;
	}

	private void setVolleyTarget(int id, boolean orbiting) {
		if (!level().isClientSide()) {
			this.entityData.set(DATA_VOLLEY_TARGET_ID, id);
			this.entityData.set(DATA_VOLLEY_ORBITING, orbiting);
		}
	}

	/** The current volley target, re-resolved by id every tick so a despawned/dead one is noticed.
	 * Cross-side, like {@link #resolveOwner}: {@code DATA_VOLLEY_TARGET_ID} is synced, and
	 * {@code level().getEntity(int)} (unlike the UUID-keyed registry lookups elsewhere in this class)
	 * works on both a {@code ServerLevel} and a {@code ClientLevel}. */
	private LivingEntity resolveVolleyTarget() {
		int id = this.entityData.get(DATA_VOLLEY_TARGET_ID);
		if (id < 0) {
			return null;
		}
		Entity e = level().getEntity(id);
		return (e instanceof LivingEntity living && living.isAlive()) ? living : null;
	}

	/**
	 * Where the hammer aims for on the way home: the owner's <em>hand</em>, not their feet or their
	 * eyes. Computed from position and look angle only, both of which the client also has for a
	 * remote player, so the two sides agree on the target and the flight path stays identical.
	 */
	private Vec3 catchTarget(Player owner) {
		Vec3 look = owner.getLookAngle();
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (forward.lengthSqr() < 1.0E-6) {
			forward = new Vec3(0.0, 0.0, 1.0);
		} else {
			forward = forward.normalize();
		}
		// Perpendicular in the horizontal plane, on the side of the hand it will land in (v0.17.7: the off hand too).
		Vec3 side = new Vec3(-forward.z, 0.0, forward.x);
		net.minecraft.world.entity.HumanoidArm arm = catchHand() == InteractionHand.OFF_HAND ? owner.getMainArm().getOpposite()
				: owner.getMainArm();
		double sideSign = arm == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1.0 : -1.0;
		return owner.position()
				.add(0.0, owner.getBbHeight() * 0.72, 0.0)
				.add(side.scale(0.45 * sideSign))
				.add(forward.scale(0.25));
	}

	// ---------------- transitions ----------------

	/** Turn for home. Idempotent, and safe to call from recall, impact, or the outbound timeout. */
	public void beginReturn() {
		if (getState() == State.RETURNING) {
			return;
		}
		if (getState() == State.RESTING) { // seen to stay put until its first tick on the way: its land may not be ticking yet
			this.entityData.set(DATA_GUIDE, this.position().toVector3f());
		}
		setState(State.RETURNING);
		this.ticksAlive = 0;
		this.impactTicks = 0;
		this.returnSpeed = RETURN_SPEED_MIN;
		this.home.begin();
		this.hitDuringReturn.clear();
		this.hasImpulse = true;
	}

	/**
	 * Called by the "call hammer" keybind (via {@link com.projecthero.mod.hammer.MjolnirRecall}) to
	 * recall an in-flight or resting hammer.
	 *
	 * <p>The summoner becomes the entity's owner, which is what the returning branch homes toward --
	 * without this, a hammer that reached the ground with no owner (a death drop, which vanilla
	 * spawns with no thrower) would answer the call and then immediately settle again, having
	 * nobody to fly to.
	 */
	public void recall(Player summoner) {
		if (!level().isClientSide()) { // v0.16.1: the call key pulls it out of a Thunder Field's ground at once
			this.pinTicks = 0;
			this.entityData.set(DATA_PINNED, false);
		}
		this.setOwner(summoner);
		beginReturn();
		this.announceArrival = true;
		if (level() instanceof ServerLevel serverLevel) {
			// A rising whoosh with electric energy -- see ProjectHeroSounds' javadoc for the placeholder
			// .ogg this will pick up automatically once it exists; the vanilla layer alongside it is
			// what makes the cue audible today. Deliberately not TRIDENT_RETURN (used here and at the
			// catch below before this pass) -- same "don't sound like a trident" ask that covers throw.
			serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
					ProjectHeroSounds.MJOLNIR_RECALL, SoundSource.PLAYERS, 0.8f, 1.0f);
			serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
					SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 0.5f, 1.3f);
		}
	}

	// ---------------- collisions ----------------

	@Override
	protected boolean canHitEntity(Entity target) {
		if (!super.canHitEntity(target)) {
			return false;
		}
		if (getState() == State.RESTING || getState() == State.IMPACT || getState() == State.VOLLEY) {
			// Volley damage is applied by hand in tickVolley/strikeVolleyTarget on deliberate arrival at
			// a chosen target, not by the generic projectile-collision path -- otherwise flying past an
			// unrelated mob on the way to its actual target would hit it too.
			return false;
		}
		Player owner = resolveOwner();
		if (owner != null && target == owner) {
			// Mjolnir never strikes the hand that threw it, outbound or on the way back.
			return false;
		}
		if (owner != null && target instanceof net.minecraft.world.entity.LivingEntity
				&& !com.projecthero.mod.power.ThorTargets.canAffect(owner, target)) {
			// v0.14.4: nor the owner's squad (or their pets) -- it flies straight past them instead of stopping dead
			return false;
		}
		// v0.17.7: a piercing Whirlwind Throw strikes each thing once on the way out
		if (getState() == State.THROWN && piercedOutbound.contains(target.getUUID())) {
			return false;
		}
		// One hit per entity per return trip: without this the hammer, which is travelling toward the
		// player and can pass straight through a mob, re-hits it every tick it overlaps.
		return getState() != State.RETURNING || !hitDuringReturn.contains(target.getUUID());
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);

		State state = getState();
		if (state == State.RESTING || state == State.IMPACT) {
			// A hammer lying on the ground is scenery, not a weapon.
			return;
		}

		Entity target = result.getEntity();
		Player owner = resolveOwner();
		if (target == owner) {
			return;
		}

		if (!level().isClientSide()) {
			boolean returning = state == State.RETURNING;
			float damage = returning ? RETURN_DAMAGE : throwDamage;
			var damageSource = level().damageSources().trident(this, owner == null ? this : owner);
			if (target.hurt(damageSource, damage)) {
				if (target instanceof LivingEntity living) {
					living.knockback(returning ? 0.4 : 0.8, this.getX() - target.getX(), this.getZ() - target.getZ());
				}
				level().playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0f, 1.0f);
			}
			if (returning) {
				hitDuringReturn.add(target.getUUID());
			}
		}

		if (state == State.THROWN) {
			// v0.17.7: a Whirlwind Throw tears on through the next target until its pierces run out
			if (pierceLeft > 0 && target instanceof net.minecraft.world.entity.LivingEntity) {
				piercedOutbound.add(target.getUUID());
				pierceLeft--;
				if (pierceLeft > 0) {
					return;
				}
			}
			// A landed hit sends it home rather than letting it sail on.
			beginImpact();
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		State state = getState();

		if (state == State.RETURNING || state == State.VOLLEY) {
			// Hunting volley targets it phases through terrain. Flying home (v0.18.11) its steps are already
			// checked against the blocks, so all that can be met here is a graze. Either way the hit is ignored.
			//
			// It also has to stay a no-op rather than "stop and re-home": ThrowableProjectile.tick()
			// re-reads deltaMovement *after* onHitBlock, so zeroing the velocity while the homing
			// vector keeps re-aiming into the same wall re-triggers every tick and it never unsticks.
			return;
		}

		if (state == State.IMPACT) {
			return;
		}

		this.setDeltaMovement(Vec3.ZERO);

		if (state == State.THROWN) {
			if (!level().isClientSide()) {
				level().playSound(null, this.blockPosition(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1.0f, 0.8f);
				if (level() instanceof ServerLevel serverLevel) {
					serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(),
							12, 0.2, 0.2, 0.2, 0.08);
				}
			}
			beginImpact();
		}
	}

	/**
	 * A struck hammer pauses in place for a beat and then flies home by itself -- no second keypress
	 * needed. If it has nobody to fly home to it settles instead, so an ownerless hammer does not
	 * hang in the air forever.
	 */
	private void beginImpact() {
		if (level().isClientSide()) {
			return;
		}
		if (resolveOwner() == null) {
			settleAsResting();
			return;
		}
		this.impactTicks = 0;
		setState(State.IMPACT);
	}

	// ---------------- pickup / catch ----------------

	/**
	 * Re-arms pickup once nobody is standing on the hammer any more. Combined with {@link #pickupDelay}
	 * this is what makes a dropped Mjolnir stay dropped for its grace period. Pickup itself is a
	 * right-click now (see {@link #interact}), not walk-over.
	 */
	private void updatePickupArming() {
		if (pickupArmed) {
			return;
		}
		if (level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(PICKUP_RADIUS)).isEmpty()) {
			pickupArmed = true;
		}
	}

	/** Resting Mjolnir can be crosshair-targeted so it can be right-clicked to pick up ("changes 14"). */
	@Override
	public boolean isPickable() {
		return !isRemoved() && getState() == State.RESTING;
	}

	/**
	 * Right-click to pick a resting Mjolnir up off the ground ("changes 14" -- it no longer collects
	 * itself as a worthy player walks past). Worthiness gates the pickup; ownership does not -- a
	 * worthy player who is not the bound owner can still physically take it and wield its abilities
	 * (see {@link com.projecthero.mod.power.ThorPassives}'s class javadoc). Unworthy players get the
	 * usual throttled "it will not budge" feedback.
	 */
	@Override
	public net.minecraft.world.InteractionResult interact(Player player, InteractionHand hand) {
		if (level().isClientSide()) {
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
		if (getState() != State.RESTING || pickupDelay > 0) {
			return net.minecraft.world.InteractionResult.PASS;
		}
		// v0.17.7 Thor x Super Soldier: the Super Soldier it is lent to may pick it back up
		if (Worthiness.canLift(player) || com.projecthero.mod.worthy.WorthyLending.mayLift(player, getItem())) {
			if (giveTo(player, null, false)) {
				level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0f, 1.2f);
				this.discard();
			}
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
		// v0.17.7: an outsider -- Valor, the storm and the Trial of Asgard decide (Hero of the Village no longer opens it)
		if (player instanceof net.minecraft.server.level.ServerPlayer sp && !com.projecthero.mod.hulk.Hulk.isHulk(sp)) {
			com.projecthero.mod.thoracquire.MjolnirLift.tryLift(sp, this);
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
		WorthinessEnforcer.playRejectionFeedback(player, this.position());
		return net.minecraft.world.InteractionResult.SUCCESS;
	}

	private void catchBy(Player player) {
		// v0.14.0: a recall (announceArrival) is a deliberate mid-fight call for the hammer, so a full
		// hand-and-backpack forces it into the main hand and drops whatever was displaced instead of
		// leaving the hammer uncollected at the owner's feet -- a walk-over/manual pickup (announceArrival
		// false, via #interact) keeps the old gentle "stays on the ground" behaviour.
		if (!giveTo(player, thrownFrom, announceArrival)) {
			// Inventory full: the hammer still comes home, it just waits at the owner's feet rather
			// than being deleted. It stays a MjolnirEntity, so it is still callable.
			ThorFeedback.recallInventoryFull(player);
			this.setPos(player.getX(), player.getY(), player.getZ());
			settleAsResting();
			return;
		}

		// A solid metallic catch/thud -- distinct from the recall's rising whoosh above, and again not
		// TRIDENT_RETURN. MACE_SMASH_GROUND is a genuinely heavy metal-weapon-impact sample (added
		// alongside vanilla's own Mace), which is a much closer match for "hammer lands in hand" than
		// anything trident-flavoured.
		level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0f, 1.2f);
		level().playSound(null, player.blockPosition(), ProjectHeroSounds.MJOLNIR_CATCH, SoundSource.PLAYERS, 0.8f, 1.2f);
		level().playSound(null, player.blockPosition(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.6f, 1.3f);
		if (level() instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getEyeY(), player.getZ(),
					10, 0.3, 0.3, 0.3, 0.02);
		}
		if (announceArrival) {
			ThorFeedback.recallArrived(player);
		}
		this.home.end();
		this.discard();
	}

	/**
	 * Puts the hammer where a returning Mjolnir should go: the empty main hand, then the next free
	 * inventory slot (v0.11.12). v0.17.7: back into the hand it was thrown from first, and on a call
	 * the off hand when the player wields Stormbreaker (see {@link com.projecthero.mod.hammer.ThorWeaponHands}
	 * -- the only case the off hand's item is moved, into the pack). Carries over the entity's actual held
	 * stack (not a fresh plain one) so the bound owner, the hammer id and the generation all survive the round trip.
	 *
	 * @param from          the hand it was thrown from, or null

	 * @param forceIntoHand v0.14.0: if true and there is nowhere free to put it (main hand occupied,
	 *        backpack full), the hammer still goes into the main hand and whatever was held is dropped
	 *        on the ground instead of this method returning false -- used for a deliberate recall
	 *        ({@link #catchBy}, {@code announceArrival}), never for a passive walk-over/manual pickup.
	 * @return false if there was nowhere to put it -- the caller must not delete the hammer.
	 */
	private boolean giveTo(Player player, InteractionHand from, boolean forceIntoHand) {
		// v0.17.7: one rule for every arrival (ThorWeaponHands) -- back to the hand it was thrown from; on a call, the off hand
		// when he holds Stormbreaker (dual wielding, replacing v0.15.1's "the axe steps back into the pack"); else as before
		ItemStack stack = this.getItem().copy();
		return com.projecthero.mod.hammer.ThorWeaponHands.place(player, stack, com.projecthero.mod.hammer.ThorWeapon.MJOLNIR, from,
				forceIntoHand) != com.projecthero.mod.hammer.ThorWeaponHands.Landing.NOWHERE;
	}

	/**
	 * A lost/dropped Mjolnir always remains a tracked {@code MjolnirEntity} in the world rather than
	 * reverting to a plain {@link ItemEntity} -- used when a throw is orphaned, when a return trip
	 * cannot complete (owner gone, or their inventory is full), and by {@link #createResting}. Keeps
	 * this same entity instance alive rather than discarding and respawning a new one.
	 */
	private void settleAsResting() {
		settleAsResting(Vec3.ZERO);
	}

	/**
	 * @param velocity carried into the settle rather than zeroed -- see {@link #createResting}, the
	 *                 only caller that ever passes something other than {@link Vec3#ZERO}. Every
	 *                 internal "just stop where you are" call site (an abandoned return flight, an
	 *                 inventory-full catch, an ownerless throw's impact) still goes through the
	 *                 zero-argument overload above, unchanged.
	 */
	private void settleAsResting(Vec3 velocity) {
		setState(State.RESTING);
		if (!level().isClientSide()) {
			this.home.end();
			this.entityData.set(DATA_GUIDE, com.projecthero.mod.hammer.HomeFlight.NO_GUIDE);
		}
		this.ticksAlive = 0;
		this.impactTicks = 0;
		this.pickupDelay = PICKUP_DELAY_TICKS;
		this.pickupArmed = false;
		this.hitDuringReturn.clear();
		this.setDeltaMovement(velocity);
	}

	// ---------------- registry bookkeeping ----------------

	/**
	 * Gives the hammer its identity and tells the persistent registry where it is, once, on the
	 * first server tick. Everything after that is event-driven ({@link #setState}, removal), so the
	 * registry is never written on a per-tick basis.
	 */
	private void registerWithRegistry() {
		registered = true;
		noteToRegistry();
	}

	/**
	 * Both registry calls can write components back onto the stack (its id, its generation), so they
	 * run against a working copy which is then stored through {@link #setItem} -- writing through
	 * {@code getItem()} in place would mutate the synched value without ever marking it dirty, and
	 * the client would never learn the hammer's identity.
	 */
	private void noteToRegistry() {
		if (!registered || !(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		ItemStack working = this.getItem().copy();
		MjolnirRegistry registry = MjolnirRegistry.get(serverLevel);
		registry.identify(working);
		registry.noteEntity(working, this, statusForRecord());
		this.setItem(working);
	}

	/**
	 * Deletes this hammer if a newer generation of it exists -- i.e. if it is the original that a
	 * recall already reconstructed elsewhere while this chunk was unloaded. This is the other half of
	 * the duplication guarantee described on {@link MjolnirRegistry}: without it, loading the old
	 * chunk would put a second, identical Mjolnir back into the world.
	 */
	private boolean discardIfStale() {
		if (!(level() instanceof ServerLevel serverLevel)) {
			return false;
		}
		if (!MjolnirRegistry.get(serverLevel).isStale(this.getItem())) {
			return false;
		}
		this.discard();
		return true;
	}

	// Note: there is deliberately no chunk-unload hook. The record is written on the hammer's first
	// tick and again on every state change, and RESTING -- the state a hammer is in for essentially
	// all of the time it spends sitting in a chunk that later unloads -- does not move. What recall
	// actually needs from the record (the owner, the dimension, the entity UUID) is fixed by then;
	// the stored position is informational only.

	// ---------------- presentation ----------------

	private void spawnFlightEffects() {
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		// Sparse on purpose: a trail, not a smoke screen -- the hammer has to stay easy to follow.
		if (this.tickCount % 3 == 0) {
			Vec3 behind = this.position().subtract(this.getDeltaMovement().scale(0.5));
			serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, behind.x, behind.y, behind.z, 1, 0.05, 0.05, 0.05, 0.0);
		}

		// The whirl, heard rather than seen. Emitted at the hammer, so vanilla's own distance
		// attenuation does the "getting closer" work for free -- no manual volume ramp needed.
		if (this.tickCount % WHOOSH_INTERVAL_TICKS == 0) {
			serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
					SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.35f, 1.5f);
		}
	}

	// ---------------- persistence ----------------

	// Without these, a hammer resting on the ground came back from a world reload as a freshly
	// thrown projectile: it would time out and fly at whoever last threw it, entirely unprompted.
	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putString(TAG_STATE, getState().name());
		tag.putInt(TAG_TICKS_ALIVE, ticksAlive);
		tag.putInt(TAG_IMPACT_TICKS, impactTicks);
		tag.putInt(TAG_PICKUP_DELAY, pickupDelay);
		tag.putBoolean(TAG_PICKUP_ARMED, pickupArmed);
		tag.putByte(TAG_THROWN_FROM, com.projecthero.mod.hammer.ThorWeaponHands.encode(thrownFrom));
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		this.entityData.set(DATA_STATE, (byte) readState(tag).ordinal());
		ticksAlive = tag.getInt(TAG_TICKS_ALIVE);
		impactTicks = tag.getInt(TAG_IMPACT_TICKS);
		pickupDelay = tag.getInt(TAG_PICKUP_DELAY);
		// Default true (rather than false) so a hammer saved mid-flight does not come back
		// permanently uncollectable if nobody ever steps away from it.
		pickupArmed = !tag.contains(TAG_PICKUP_ARMED) || tag.getBoolean(TAG_PICKUP_ARMED);
		thrownFrom = tag.contains(TAG_THROWN_FROM) ? com.projecthero.mod.hammer.ThorWeaponHands.decode(tag.getByte(TAG_THROWN_FROM)) : null;
	}

	/**
	 * A hammer that was mid-flight when the server stopped has no owner to fly to on the way back up
	 * (the {@code Projectile} owner is a UUID that may belong to an offline player), so it is
	 * recovered into the one state that is safe to sit in indefinitely rather than resuming a flight
	 * with nothing to home toward. The persistent record keeps it callable, so nothing is lost.
	 */
	private static State readState(CompoundTag tag) {
		// Every state collapses to RESTING on load, deliberately -- see the javadoc above. The tag is
		// still written by addAdditionalSaveData so a save file can be inspected/debugged, and so a
		// future state that genuinely should survive a restart has somewhere to be read back from.
		return State.RESTING;
	}
}
