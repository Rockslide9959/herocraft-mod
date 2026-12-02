package com.projecthero.mod.supersoldier.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.supersoldier.SuperSoldier;
import com.projecthero.mod.supersoldier.SuperSoldierAbilities;
import com.projecthero.mod.supersoldier.SuperSoldierConfig;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * C: the thrown shield (v0.14.8 as G; v0.14.9 it is the real shield from his hand).
 *
 * <h2>Flight (v0.17.7 rework)</h2>
 * User: "make it so that the shield throws where the player aims with some aim assist, the shield can bounce between
 * enemies if they are in close proximity to whats being hit, maximum 5 bounces, make the shield get thrown slower".
 * <ul>
 * <li>It flies along his look vector, pitch included, at {@link SuperSoldierConfig#SHIELD_SPEED}.</li>
 * <li>Aim assist ({@link #assistTarget}): a hostile within {@link SuperSoldierConfig#SHIELD_ASSIST_CONE_DEG} of the aim, in
 * range and in his sight, turns the throw onto its centre; in flight the shield keeps tracking it by at most
 * {@link SuperSoldierConfig#SHIELD_ASSIST_TURN_DEG} a tick and lets go once it is more than
 * {@link SuperSoldierConfig#SHIELD_ASSIST_KEEP_DEG} off the heading or out of sight. Nothing in the cone: dead straight.</li>
 * <li>Blocks always stop it (a wall glance sends it home); it never flies through blocks on the way out.</li>
 * <li>A bounce happens only off an enemy it hit: the nearest unhit hostile within {@link SuperSoldierConfig#SHIELD_BOUNCE_RANGE}
 * of that enemy, in that enemy's line of sight. At most the throw's bounce count (5 for the Captain America shields, 2 for
 * an ordinary one), then -- or with nothing close -- it turns for home.</li>
 * <li>The flight home goes straight through blocks and is caught.</li>
 * <li>Never the thrower, squadmates or pets ({@link #canHit}); bosses follow {@link SuperSoldierAbilities#strike}.</li>
 * </ul>
 *
 * <h2>The item is never lost or duplicated</h2>
 * The thrown {@link ItemStack} is <em>moved</em> out of his hand into this entity (and synced, so the renderer draws the
 * real thing). It goes back on the catch -- the same stack object, durability / banner / enchantments intact -- into the
 * hand it left if that hand is free, otherwise his inventory, otherwise at his feet. If the thrower is gone (logged
 * out, dead) the shield drops as an item where it is; it is saved with the chunk (stack included) so a server stop
 * mid-flight cannot eat it, and a reloaded shield whose thrower is not back yet drops itself the same way. Killing the
 * entity (/kill) drops the stack too.
 *
 * <p>Server-authoritative: it moves itself every tick and is tracked every tick; the client only extrapolates along the
 * synced velocity between updates ({@code SoldierShieldRenderer} spins it flat like a discus).
 */
public class SoldierShieldEntity extends Entity {
	private static final EntityDataAccessor<Boolean> RETURNING = SynchedEntityData.defineId(SoldierShieldEntity.class,
			EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(SoldierShieldEntity.class,
			EntityDataSerializers.ITEM_STACK);
	/** v0.17.5: the thrower's entity id and the hand it left (synced: the client animates his throw, reach and catch). */
	private static final EntityDataAccessor<Integer> OWNER_ID = SynchedEntityData.defineId(SoldierShieldEntity.class,
			EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> OFF_HAND = SynchedEntityData.defineId(SoldierShieldEntity.class,
			EntityDataSerializers.BOOLEAN);
	/** v0.17.7: thrown by the Shield Storm ultimate (synced: the bright red / white / blue trail). */
	private static final EntityDataAccessor<Boolean> STORM = SynchedEntityData.defineId(SoldierShieldEntity.class,
			EntityDataSerializers.BOOLEAN);

	// server-only
	private UUID ownerId;
	private Vec3 origin;
	/** v0.17.7: the look vector it was thrown along (re-aimed by {@link #storm} / {@link #upgrade}, which change speed and range). */
	private Vec3 look;
	/** A chosen bounce target: it homes on this exactly (it was picked in sight, close to the enemy just hit). */
	private int targetId = -1;
	/** v0.17.7: the aim-assist target -- only a gentle pull, dropped when it drifts off the heading or out of sight. */
	private int assistId = -1;
	/** Hits still allowed: the first hit plus the bounces. */
	private int hitsLeft = SuperSoldierConfig.SHIELD_MAX_BOUNCES + 1;
	private int bounces;
	private float damage = SuperSoldierConfig.SHIELD_DAMAGE;
	private double range = SuperSoldierConfig.SHIELD_RANGE;
	private double speed = SuperSoldierConfig.SHIELD_SPEED;
	private InteractionHand hand = InteractionHand.MAIN_HAND;
	/** v0.17.5: thrown from the Battle Suit's shield slot -- it goes back into the slot (the hand only if the slot is gone). */
	private boolean toSlot;
	/** The thrown shield itself. Empty once it has been handed back or dropped. */
	private ItemStack stack = ItemStack.EMPTY;
	private final Set<Integer> hit = new HashSet<>();

	public SoldierShieldEntity(EntityType<? extends SoldierShieldEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/**
	 * Throw {@code thrown} (already taken out of {@code hand}) from {@code from} along {@code dir} (his look vector). v0.17.7:
	 * no lock-on any more -- the aim assist ({@link #assistTarget}) only bends the throw onto an enemy within a few degrees of
	 * the aim. {@code adamantium} picks the full-strength numbers.
	 */
	public static SoldierShieldEntity launch(ServerPlayer owner, Vec3 from, Vec3 dir, ItemStack thrown, InteractionHand hand,
			boolean adamantium) {
		SoldierShieldEntity shield = new SoldierShieldEntity(SuperSoldierEntities.SOLDIER_SHIELD, owner.level());
		shield.ownerId = owner.getUUID();
		shield.origin = from;
		shield.look = dir.normalize();
		shield.hand = hand;
		shield.stack = thrown;
		shield.entityData.set(ITEM, thrown);
		shield.entityData.set(OWNER_ID, owner.getId());
		shield.entityData.set(OFF_HAND, hand == InteractionHand.OFF_HAND);
		shield.damage = adamantium ? SuperSoldierConfig.SHIELD_DAMAGE : SuperSoldierConfig.NORMAL_SHIELD_DAMAGE;
		shield.hitsLeft = (adamantium ? SuperSoldierConfig.SHIELD_MAX_BOUNCES : SuperSoldierConfig.NORMAL_SHIELD_MAX_BOUNCES) + 1;
		shield.range = adamantium ? SuperSoldierConfig.SHIELD_RANGE : SuperSoldierConfig.NORMAL_SHIELD_RANGE;
		shield.setPos(from.x, from.y, from.z);
		shield.aim(owner);
		owner.level().addFreshEntity(shield);
		return shield;
	}

	/** v0.17.7: points the throw along his look, bent onto the aim-assist target if there is one (at launch, and again on a re-tune). */
	private void aim(ServerPlayer owner) {
		if (look == null || owner == null || !hit.isEmpty()) {
			return;
		}
		Vec3 dir = look;
		LivingEntity assist = assistTarget(owner, owner.getEyePosition(), look, range);
		assistId = -1;
		if (assist != null) {
			Vec3 to = assist.getBoundingBox().getCenter().subtract(position());
			if (to.lengthSqr() > 1.0e-6) {
				dir = to.normalize();
				assistId = assist.getId();
			}
		}
		setDeltaMovement(dir.scale(speed));
	}

	/**
	 * v0.17.7, the aim assist: the hostile {@code owner} may hit whose centre is within
	 * {@link SuperSoldierConfig#SHIELD_ASSIST_CONE_DEG} of {@code look} from {@code eye}, within {@code range} and in his line
	 * of sight -- the one closest to the aim (one the crosshair is actually on counts as dead centre, nearest first). Null if
	 * none: the throw flies straight.
	 */
	public static LivingEntity assistTarget(ServerPlayer owner, Vec3 eye, Vec3 look, double range) {
		Vec3 dir = look.normalize();
		Vec3 end = eye.add(dir.scale(range));
		double minCos = Math.cos(Math.toRadians(SuperSoldierConfig.SHIELD_ASSIST_CONE_DEG));
		LivingEntity best = null;
		double bestScore = -Double.MAX_VALUE;
		for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, eye).inflate(range),
				e -> canHit(owner, e) && seeks(owner, e))) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double d = to.length();
			if (d < 1.0e-3 || d > range) {
				continue;
			}
			double cos = to.dot(dir) / d;
			boolean crosshair = e.getBoundingBox().clip(eye, end).isPresent();
			if (!crosshair && cos < minCos) {
				continue;
			}
			if (!inSight(owner.level(), owner, eye, e)) {
				continue;
			}
			double score = crosshair ? 2.0 - d / range : cos;
			if (score > bestScore) {
				bestScore = score;
				best = e;
			}
		}
		return best;
	}

	/**
	 * v0.17.7 (user: "shield throw should be able to target players"): what the aim assist and the bounces look for -- hostiles, and
	 * other players the shield may strike ({@link #canHit}: PvP rules allow it, never a squadmate).
	 */
	public static boolean seeks(ServerPlayer owner, LivingEntity e) {
		return e instanceof Player ? e != owner : SuperSoldierAbilities.isHostile(owner, e); // creative / spectators / PvP: canHit
	}

	/** v0.17.7: what the shield may strike -- the shared rule, and never a squadmate unless their squad has friendly fire on. */
	public static boolean canHit(ServerPlayer owner, LivingEntity e) {
		if (!SuperSoldierAbilities.canTarget(owner, e)) {
			return false;
		}
		return !(e instanceof Player other && com.projecthero.mod.squad.Squads.sparesFromHarm(owner, other));
	}

	private static boolean inSight(Level level, Entity viewer, Vec3 from, LivingEntity e) {
		Vec3[] tos = { e.getBoundingBox().getCenter(), e.getEyePosition() };
		for (Vec3 b : tos) {
			if (level.clip(new ClipContext(from, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer)).getType() == HitResult.Type.MISS) {
				return true;
			}
		}
		return false;
	}

	/** v0.17.5: this throw came from the Battle Suit's shield slot and goes home into it. */
	public void returnToSlot() {
		this.toSlot = true;
	}

	/** v0.17.5: thrown from (and going back to) the shield slot (server only). */
	public boolean returnsToSlot() {
		return toSlot;
	}

	/**
	 * v0.17.7: the Shield Storm ultimate -- its own damage, bounce count, reach and speed, the storm trail, and the catch hands
	 * over to {@link SuperSoldierAbilities#stormCaught} (the dive and the slam). It flies and bounces by the same rules as C.
	 */
	public void storm(float damage, int bounces, double range, double speed) {
		this.damage = damage;
		this.hitsLeft = bounces + 1;
		this.range = Math.max(this.range, range);
		this.speed = speed;
		this.entityData.set(STORM, true);
		aim(owner());
	}

	/** v0.17.7: thrown by the Shield Storm (either side). */
	public boolean isStorm() {
		return entityData.get(STORM);
	}

	/** v0.17.7: hand it straight back to the thrower now (server; a Storm that ran too long). */
	public void recall() {
		if (!level().isClientSide && !isRemoved()) {
			ServerPlayer owner = owner();
			if (owner != null && owner.isAlive()) {
				deliver(owner);
			} else {
				dropHere();
			}
		}
	}

	/** v0.16.1: a stronger shield (the Vibranium Shield): its own damage, bounces (v0.17.7: after the first hit) and range. */
	public void upgrade(float damage, int bounces, double range) {
		this.damage = damage;
		this.hitsLeft = bounces + 1;
		this.range = range;
		aim(owner()); // the longer range can reach an assist target the first aim could not
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(RETURNING, false);
		builder.define(ITEM, ItemStack.EMPTY);
		builder.define(OWNER_ID, -1);
		builder.define(OFF_HAND, false);
		builder.define(STORM, false);
	}

	public boolean isReturning() {
		return entityData.get(RETURNING);
	}

	/** The shield being thrown (synced: what the renderer draws). */
	public ItemStack getItem() {
		return entityData.get(ITEM);
	}

	/** v0.17.5: the thrower's entity id on either side (-1 unknown) -- for the client's throw / catch animation. */
	public int ownerEntityId() {
		return entityData.get(OWNER_ID);
	}

	/** v0.17.5: thrown from (and going back to) his off hand. */
	public boolean thrownFromOffHand() {
		return entityData.get(OFF_HAND);
	}

	/** How many more enemies this throw can still hit (tests). */
	public int hitsLeft() {
		return hitsLeft;
	}

	public int hitCount() {
		return hit.size();
	}

	/** v0.17.7: bounces made so far this throw (tests). */
	public int bounceCount() {
		return bounces;
	}

	/** v0.17.7: the aim-assist target's entity id, -1 for none (tests). */
	public int assistTargetId() {
		return assistId;
	}

	/** v0.17.7: the outbound speed (blocks / tick; tests). */
	public double flightSpeed() {
		return speed;
	}

	public float damagePerHit() {
		return damage;
	}

	/** The thrower's UUID (server only; null on the client). */
	public UUID ownerId() {
		return ownerId;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			Vec3 v = getDeltaMovement();
			setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
			// v0.17.5: a thin streak in the shield's own colours (the renderer adds the see-through after-images)
			if (isStorm()) {
				// v0.17.7: the Shield Storm -- a bright, thick red / white / blue ribbon along the whole tick's travel, and sparkle
				for (int i = 0; i < 3; i++) {
					double k = i / 3.0;
					Vector3f col = switch ((tickCount + i) % 3) {
					case 0 -> new Vector3f(1.0f, 0.15f, 0.15f);
					case 1 -> new Vector3f(1.0f, 1.0f, 1.0f);
					default -> new Vector3f(0.2f, 0.4f, 1.0f);
					};
					level().addParticle(new DustParticleOptions(col, 1.4f), getX() - v.x * k, getY() - v.y * k, getZ() - v.z * k, 0, 0, 0);
				}
				if (tickCount % 2 == 0) {
					level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), -v.x * 0.05, -v.y * 0.05, -v.z * 0.05);
				}
			} else if (tickCount % 2 == 0) {
				level().addParticle(new DustParticleOptions(trailColour(tickCount / 2), 0.6f), getX() - v.x * 0.5, getY() - v.y * 0.5,
						getZ() - v.z * 0.5, 0, 0, 0);
			}
			return;
		}
		if (stack.isEmpty()) {
			discard(); // nothing to carry (a stale entity)
			return;
		}
		ServerPlayer owner = owner();
		if (owner != null && entityData.get(OWNER_ID) != owner.getId()) {
			entityData.set(OWNER_ID, owner.getId()); // a reloaded shield: the client learns its thrower again
		}
		if (owner == null || !owner.isAlive()) {
			dropHere(); // logged out / dead: the shield falls where it is
			return;
		}
		if (owner.level() != level() || tickCount > SuperSoldierConfig.SHIELD_MAX_LIFE || !SuperSoldier.hasPower(owner)) {
			deliver(owner); // another dimension, a lost power, or a throw that never came home: straight back to him
			return;
		}
		if (isReturning()) {
			tickReturn(owner);
			return;
		}
		Vec3 pos = position();
		Vec3 vel = getDeltaMovement();
		if (targetId >= 0) {
			// a bounce: straight at the enemy it chose (in sight and close when chosen); gone or run off -> home
			Entity t = level().getEntity(targetId);
			if (t instanceof LivingEntity living && living.isAlive() && !hit.contains(t.getId())
					&& living.getBoundingBox().getCenter().distanceTo(pos) <= SuperSoldierConfig.SHIELD_BOUNCE_RANGE * 2.0) {
				vel = living.getBoundingBox().getCenter().subtract(pos).normalize().scale(speed);
			} else {
				startReturn();
				tickReturn(owner);
				return;
			}
		} else if (assistId >= 0) {
			vel = steer(pos, vel);
		}
		Vec3 next = pos.add(vel);
		LivingEntity struck = firstEntity(owner, pos, next);
		// v0.17.7: blocks always stop it on the way out (no flying through walls to a target)
		BlockHitResult block = level().clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		boolean blockFirst = block.getType() != HitResult.Type.MISS
				&& (struck == null || block.getLocation().distanceToSqr(pos) < struck.getBoundingBox().getCenter().distanceToSqr(pos));
		setDeltaMovement(vel);
		if (struck != null && !blockFirst) {
			Vec3 at = struck.getBoundingBox().getCenter();
			setPos(at.x, at.y, at.z);
			onStrike(owner, struck);
			return;
		}
		if (blockFirst) {
			Vec3 at = block.getLocation().subtract(vel.normalize().scale(0.2));
			setPos(at.x, at.y, at.z);
			level().playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35f, 1.9f);
			((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.2);
			((ServerLevel) level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.05, 0.05, 0.05, 0.35); // v0.17.5: ricochet sparks
			startReturn(); // v0.17.7: a wall glance sends it home (bounces come only off enemies)
			return;
		}
		setPos(next.x, next.y, next.z);
		if (targetId < 0 && origin != null && next.distanceTo(origin) > range) {
			startReturn();
		}
	}

	/**
	 * v0.17.7, the in-flight aim assist: turn the heading toward the assist target by at most
	 * {@link SuperSoldierConfig#SHIELD_ASSIST_TURN_DEG}; let it go (straight on) if it is gone, already hit, out of sight or more
	 * than {@link SuperSoldierConfig#SHIELD_ASSIST_KEEP_DEG} off the heading.
	 */
	private Vec3 steer(Vec3 pos, Vec3 vel) {
		Entity t = level().getEntity(assistId);
		if (!(t instanceof LivingEntity living) || !living.isAlive() || hit.contains(t.getId()) || vel.lengthSqr() < 1.0e-9) {
			assistId = -1;
			return vel;
		}
		Vec3 to = living.getBoundingBox().getCenter().subtract(pos);
		if (to.lengthSqr() < 1.0e-6) {
			return vel;
		}
		Vec3 cur = vel.normalize();
		Vec3 want = to.normalize();
		double angle = Math.acos(Math.max(-1.0, Math.min(1.0, cur.dot(want))));
		if (angle > Math.toRadians(SuperSoldierConfig.SHIELD_ASSIST_KEEP_DEG) || !inSight(level(), this, pos, living)) {
			assistId = -1;
			return vel;
		}
		return turnToward(cur, want, angle, Math.toRadians(SuperSoldierConfig.SHIELD_ASSIST_TURN_DEG)).scale(speed);
	}

	/** {@code cur} turned toward {@code want} (both unit, {@code angle} apart) by at most {@code max} radians. */
	static Vec3 turnToward(Vec3 cur, Vec3 want, double angle, double max) {
		if (angle <= max || angle < 1.0e-6) {
			return want;
		}
		double sin = Math.sin(angle);
		double a = Math.sin(angle - max) / sin;
		double b = Math.sin(max) / sin;
		return cur.scale(a).add(want.scale(b)).normalize();
	}

	/** v0.17.5: the streak colours -- red / white / blue for the painted shields, steel for Adamantium, violet-blue for Vibranium. */
	private Vector3f trailColour(int i) {
		ItemStack s = getItem();
		if (s.getItem() instanceof com.projecthero.mod.ultron.contagion.item.VibraniumShieldItem) {
			return i % 2 == 0 ? new Vector3f(0.45f, 0.4f, 1.0f) : new Vector3f(0.85f, 0.85f, 1.0f);
		}
		if (s.is(com.projecthero.mod.supersoldier.item.SuperSoldierItems.ADAMANTIUM_SHIELD)) {
			return i % 2 == 0 ? new Vector3f(0.75f, 0.78f, 0.82f) : new Vector3f(0.45f, 0.48f, 0.53f);
		}
		return switch (i % 3) {
		case 0 -> new Vector3f(0.75f, 0.12f, 0.15f);
		case 1 -> new Vector3f(0.92f, 0.92f, 0.9f);
		default -> new Vector3f(0.15f, 0.25f, 0.65f);
		};
	}

	private ServerPlayer owner() {
		if (ownerId == null) {
			return null;
		}
		if (level().getPlayerByUUID(ownerId) instanceof ServerPlayer sp) {
			return sp;
		}
		return level().getServer() == null ? null : level().getServer().getPlayerList().getPlayer(ownerId);
	}

	private void onStrike(ServerPlayer owner, LivingEntity target) {
		hit.add(target.getId());
		hitsLeft--;
		targetId = -1;
		assistId = -1;
		Vec3 from = position().subtract(getDeltaMovement());
		SuperSoldierAbilities.strike(owner, target, damage, from, SuperSoldierConfig.SHIELD_KNOCKBACK, 0.1);
		level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5f, 1.7f);
		level().playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8f, 1.2f);
		((ServerLevel) level()).sendParticles(new DustParticleOptions(new Vector3f(0.3f, 0.5f, 1.0f), 1.2f),
				getX(), getY(), getZ(), 10, 0.3, 0.3, 0.3, 0.0);
		// v0.17.5: the ricochet -- a burst of sparks and crits off the rim
		((ServerLevel) level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 14, 0.1, 0.1, 0.1, 0.45);
		((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 8, 0.15, 0.15, 0.15, 0.35);
		if (hitsLeft > 0 && pickBounce(owner, target)) {
			bounces++;
		} else {
			startReturn();
		}
	}

	/**
	 * v0.17.7: the bounce -- the nearest hostile it has not hit within {@link SuperSoldierConfig#SHIELD_BOUNCE_RANGE} of the
	 * enemy just struck (centre to centre) and in that enemy's line of sight. False if there is none (it goes home).
	 */
	private boolean pickBounce(ServerPlayer owner, LivingEntity struck) {
		Vec3 from = struck.getBoundingBox().getCenter();
		double r = SuperSoldierConfig.SHIELD_BOUNCE_RANGE;
		LivingEntity best = null;
		double bestD = r * r;
		for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(r),
				e -> e != struck && !hit.contains(e.getId()) && canHit(owner, e) && seeks(owner, e))) {
			double d = e.getBoundingBox().getCenter().distanceToSqr(from);
			if (d <= bestD && (inSight(level(), this, from, e) || inSight(level(), this, from.add(0, 0.5, 0), e))) {
				bestD = d;
				best = e;
			}
		}
		if (best == null) {
			return false;
		}
		targetId = best.getId();
		setDeltaMovement(best.getBoundingBox().getCenter().subtract(position()).normalize().scale(speed));
		return true;
	}

	private LivingEntity firstEntity(ServerPlayer owner, Vec3 from, Vec3 to) {
		AABB sweep = new AABB(from, to).inflate(0.6);
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, sweep,
				e -> !hit.contains(e.getId()) && canHit(owner, e))) {
			AABB box = e.getBoundingBox().inflate(0.35);
			if (!box.contains(from) && box.clip(from, to).isEmpty()) {
				continue;
			}
			double d = e.getBoundingBox().getCenter().distanceToSqr(from);
			if (d < bestD) {
				bestD = d;
				best = e;
			}
		}
		return best;
	}

	private void startReturn() {
		entityData.set(RETURNING, true);
		targetId = -1;
		assistId = -1;
	}

	private void tickReturn(ServerPlayer owner) {
		Vec3 home = owner.getEyePosition().add(0, -0.4, 0);
		Vec3 to = home.subtract(position());
		double dist = to.length();
		if (dist < 1.6) {
			level().playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0f, 1.2f);
			((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, home.x, home.y, home.z, 5, 0.15, 0.15, 0.15, 0.15); // v0.17.5: the catch
			deliver(owner);
			return;
		}
		// v0.17.7: a calmer flight home -- 1.2 b/t, picking up speed with distance to at most 2.0 (was up to 3.0)
		double speed = Math.max(SuperSoldierConfig.SHIELD_RETURN_SPEED,
				Math.min(SuperSoldierConfig.SHIELD_RETURN_MAX_SPEED, dist * SuperSoldierConfig.SHIELD_RETURN_ACCEL));
		Vec3 vel = to.normalize().scale(Math.min(speed, dist));
		setDeltaMovement(vel);
		setPos(getX() + vel.x, getY() + vel.y, getZ() + vel.z);
	}

	/** Hands the shield back: the hand it left if free, else the inventory, else at his feet. Then the entity goes. */
	private void deliver(ServerPlayer owner) {
		ItemStack give = takeStack();
		if (!give.isEmpty()) {
			if (toSlot && com.projecthero.mod.supersoldier.CapShieldSlot.putBack(owner, give)) {
				// v0.17.5: home into the shield slot
			} else if (owner.getItemInHand(hand).isEmpty()) {
				owner.setItemInHand(hand, give);
			} else if (!owner.getInventory().add(give) || !give.isEmpty()) {
				spawnItem((ServerLevel) owner.level(), owner.position(), give);
			}
		}
		discard();
		if (isStorm()) {
			SuperSoldierAbilities.stormCaught(owner); // v0.17.7: the Shield Storm's catch -> the dive and the slam
		}
	}

	/** Drops the shield as an item where it is, then the entity goes. */
	private void dropHere() {
		ItemStack give = takeStack();
		if (!give.isEmpty()) {
			spawnItem((ServerLevel) level(), position(), give);
		}
		discard();
	}

	private ItemStack takeStack() {
		ItemStack give = stack;
		stack = ItemStack.EMPTY;
		return give;
	}

	private static void spawnItem(ServerLevel level, Vec3 at, ItemStack give) {
		ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, give);
		item.setDeltaMovement(Vec3.ZERO);
		item.setNoPickUpDelay();
		level.addFreshEntity(item);
	}

	@Override
	public void remove(RemovalReason reason) {
		// /kill or any other destroying removal before the shield got home: the item must not vanish with it
		if (!level().isClientSide && reason.shouldDestroy() && !stack.isEmpty()) {
			ItemStack give = takeStack();
			spawnItem((ServerLevel) level(), position(), give);
		}
		super.remove(reason);
	}

	@Override
	public boolean canChangeDimensions(Level from, Level to) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		// a reloaded shield resumes for a thrower who is still here, or drops itself as an item on its first tick
		if (tag.hasUUID("Owner")) {
			ownerId = tag.getUUID("Owner");
		}
		hand = tag.getBoolean("OffHand") ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
		toSlot = tag.getBoolean("ToSlot");
		hitsLeft = tag.getInt("HitsLeft");
		damage = tag.getFloat("Damage");
		range = tag.getDouble("Range");
		if (tag.contains("Item", Tag.TAG_COMPOUND)) {
			stack = ItemStack.parse(registryAccess(), tag.getCompound("Item")).orElse(ItemStack.EMPTY);
			entityData.set(ITEM, stack);
		}
		entityData.set(RETURNING, true); // whatever it was doing, it heads home
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		if (ownerId != null) {
			tag.putUUID("Owner", ownerId);
		}
		tag.putBoolean("OffHand", hand == InteractionHand.OFF_HAND);
		tag.putBoolean("ToSlot", toSlot);
		tag.putInt("HitsLeft", hitsLeft);
		tag.putFloat("Damage", damage);
		tag.putDouble("Range", range);
		if (!stack.isEmpty()) {
			tag.put("Item", stack.save(registryAccess()));
		}
	}
}
