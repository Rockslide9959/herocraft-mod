package com.projecthero.mod.ghostrider.entity;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.ghostrider.GhostRiderAbilities;
import com.projecthero.mod.ghostrider.GhostRiderCombat;
import com.projecthero.mod.ghostrider.GhostRiderConfig;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.5: <b>the Hell Cycle</b> -- Ghost Rider's flaming motorbike, summoned under him with X and sent back with X.
 * Ridden like a horse (the rider's client simulates it): 15 blocks a second, 30 while the rider sprints (v0.16.5 rework),
 * a 4-block step, it <b>slides along walls</b> it meets at an angle instead of stopping dead, <b>drives up walls</b>
 * (hold forward against one), <b>skims over lava</b>, and leaves a <b>fire trail</b> that burns enemies standing in it.
 * X while riding is the Cycle Jump (a long leap that lands in a ring of fire); Shift+X (Shift doesn't dismount it)
 * sends it back. Never saved (it goes back to hell with
 * the rider), can't be hurt except by the void / {@code /kill}.
 */
public class HellCycleEntity extends Mob {
	private record TrailPoint(Vec3 pos, long at) {
	}

	/** v0.16.5: on fire only under the Spirit -- a human rider's bike is a plain (if hellish) motorbike. Synced. */
	private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> BURNING = net.minecraft.network.syncher.SynchedEntityData
			.defineId(HellCycleEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

	private UUID owner;
	private int idle;
	private boolean leaping;
	private int leapAge;
	private final Deque<TrailPoint> trail = new ArrayDeque<>();
	/** v0.18.11: climbing out of the ground (drawn only: it stands where it stands). Synced. */
	private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> RISING = net.minecraft.network.syncher.SynchedEntityData
			.defineId(HellCycleEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
	/** v0.18.11: the drift: 0 = none, 1 = a circle to the right, -1 = to the left. Synced. */
	private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> DRIFT = net.minecraft.network.syncher.SynchedEntityData
			.defineId(HellCycleEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
	/** Ticks of the rise and of the drift, counted on each side for itself. */
	private int riseAge;
	private int saddled;
	private int driftAge;
	private float driftYaw;
	private Vec3 driftCentre;
	private final Set<Integer> driftHit = new HashSet<>();
	/** Entity id -> when the bike may run it down again. */
	private final java.util.Map<Integer, Long> rammed = new java.util.HashMap<>();
	/** Where the bike stood last server tick (its real speed while a client steers it). */
	private Vec3 lastServerPos;
	/** Client: wheel spin angle (radians), advanced by the renderer from the ground speed. */
	public float wheelSpin;
	public float wheelSpinO;

	public HellCycleEntity(EntityType<? extends HellCycleEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 100.0)
				.add(Attributes.MOVEMENT_SPEED, GhostRiderConfig.CYCLE_SPEED)
				.add(Attributes.STEP_HEIGHT, GhostRiderConfig.CYCLE_STEP)
				.add(Attributes.SAFE_FALL_DISTANCE, 1000.0);
	}

	@Override
	protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(BURNING, true);
		builder.define(RISING, false);
		builder.define(DRIFT, 0);
	}

	/** Whether the bike is ablaze (its rider -- or, unridden, its owner -- is the Ghost Rider). */
	public boolean burning() {
		return entityData.get(BURNING);
	}

	/** Bursts out of the ground from now on (set before it is added to the world). */
	public void rise() {
		riseAge = 0;
		entityData.set(RISING, true);
	}

	/** How far out of the ground it is, 0..1. */
	public float risen(float partial) {
		return entityData.get(RISING) ? net.minecraft.util.Mth.clamp((riseAge + partial) / GhostRiderConfig.CYCLE_RISE_TICKS, 0f, 1f) : 1f;
	}

	/** Which way it is circling: 1 right, -1 left, 0 not at all. */
	public int drifting() {
		return entityData.get(DRIFT);
	}

	/** Starts the drift. The rider's own client drives the circle ({@link #tickRidden}); the server keeps the fire and the damage. */
	public void drift(int way) {
		startDrift();
		driftHit.clear();
		driftCentre = position().add(Vec3.directionFromRotation(0f, driftYaw + 90f * way).scale(GhostRiderConfig.DRIFT_RADIUS));
		entityData.set(DRIFT, way);
	}

	private void startDrift() {
		driftAge = 0;
		driftYaw = getYRot();
	}

	@Override
	public void onSyncedDataUpdated(net.minecraft.network.syncher.EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DRIFT.equals(key) && level().isClientSide() && drifting() != 0) {
			startDrift();
		}
	}

	private boolean circling() {
		return drifting() != 0 && driftAge < GhostRiderConfig.DRIFT_TICKS;
	}

	public void setOwner(UUID owner) {
		this.owner = owner;
	}

	public UUID owner() {
		return owner;
	}

	/** Ticks without a rider (the owner's tick sends an abandoned bike back). */
	public int idleTicks() {
		return idle;
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean canBeCollidedWith() {
		return false;
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return getFirstPassenger() instanceof Player p ? p : null;
	}

	@Override
	protected Vec3 getRiddenInput(Player player, Vec3 travelVector) {
		if (circling()) {
			return Vec3.ZERO;
		}
		float forward = player.zza;
		if (forward < 0f) {
			forward *= 0.4f; // reverses slowly
		}
		return new Vec3(player.xxa * 0.35, 0, forward);
	}

	@Override
	protected float getRiddenSpeed(Player player) {
		// the rider's sprint reaches both sides (the client simulates the bike, the server checks its moves);
		// v0.18.7 (user): the Half Spirit loses the top-speed boost (the full Spirit and the human, as before, keep it)
		return (float) (player.isSprinting() && !com.projecthero.mod.ghostrider.GhostRider.halfSpirit(player) ? GhostRiderConfig.cycleSpeedFor(GhostRiderConfig.CYCLE_SPRINT_BPS)
				: getAttributeValue(Attributes.MOVEMENT_SPEED));
	}

	/** The rider may sprint on it (vanilla stops a passenger sprinting unless the vehicle can). */
	@Override
	public boolean canSprint() {
		return true;
	}

	/**
	 * Slides instead of sticking: vanilla zeroes only the blocked axis of the velocity, so a bike meeting a wall at an
	 * angle crawls along it at a fraction of its speed. While ridden, the part that still runs along the wall keeps
	 * most of the speed the bike had (head-on, nothing runs along it, and the wall climb takes over).
	 */
	@Override
	public void move(net.minecraft.world.entity.MoverType type, Vec3 delta) {
		double before = getDeltaMovement().horizontalDistance();
		super.move(type, delta);
		if (type != net.minecraft.world.entity.MoverType.SELF || !horizontalCollision || getControllingPassenger() == null || before < 0.1) {
			return;
		}
		Vec3 v = getDeltaMovement();
		double along = v.horizontalDistance();
		if (along > Math.max(0.03, before * 0.25) && along < before) {
			double k = Math.min(before * 0.9, Math.max(along, before * 0.75)) / along;
			setDeltaMovement(v.x * k, v.y, v.z * k);
		}
	}

	@Override
	protected void tickRidden(Player player, Vec3 input) {
		super.tickRidden(player, input);
		if (circling()) {
			// once round at an even speed, the tail hanging out
			float k = (driftAge + 0.5f) / GhostRiderConfig.DRIFT_TICKS;
			float heading = driftYaw + 360f * k * drifting();
			float slide = 40f * Math.min(1f, Math.min(k, 1f - k) * 5f) * drifting();
			Vec3 along = Vec3.directionFromRotation(0f, heading).scale(Math.PI * 2 * GhostRiderConfig.DRIFT_RADIUS / GhostRiderConfig.DRIFT_TICKS);
			setDeltaMovement(along.x, getDeltaMovement().y, along.z);
			yRotO = getYRot();
			setRot(heading + slide, 0f);
			yBodyRot = yHeadRot = getYRot();
			driftAge++;
			return;
		}
		// steers where the rider looks, like a horse
		setRot(player.getYRot(), 0f);
		yRotO = yBodyRot = yHeadRot = getYRot();
		Vec3 v = getDeltaMovement();
		// up walls: hold forward against one (taller than the 4-block step) and the bike climbs it
		if (horizontalCollision && input.z > 0.1 && v.horizontalDistance() < 0.2) { // head-on (a glancing wall is slid along)
			setDeltaMovement(v.x, Math.max(v.y, 0.32), v.z);
			fallDistance = 0f;
		}
		// skims over lava: buoyed to the surface instead of sinking
		if (isInLava()) {
			setDeltaMovement(v.x * 1.3, Math.max(v.y, 0.12), v.z * 1.3);
		}
	}

	@Override
	public boolean canStandOnFluid(net.minecraft.world.level.material.FluidState fluid) {
		// v0.17.2 (user: "make ghost rider able to ride his bike across water"): water rides like lava -- a road under the wheels
		return fluid.is(net.minecraft.tags.FluidTags.LAVA) || fluid.is(net.minecraft.tags.FluidTags.WATER);
	}

	/**
	 * v0.17.2: dropped into water or lava (a jump, a waterfall, flowing water that is no road), the bike bobs back up to the
	 * surface the way a strider does, then rides on it.
	 */
	private void floatUp() {
		if (!isInWater() && !isInLava()) {
			return;
		}
		net.minecraft.world.phys.shapes.CollisionContext ctx = net.minecraft.world.phys.shapes.CollisionContext.of(this);
		net.minecraft.core.BlockPos at = blockPosition();
		if (ctx.isAbove(net.minecraft.world.level.block.LiquidBlock.STABLE_SHAPE, at, true)
				&& !level().getFluidState(at.above()).is(net.minecraft.tags.FluidTags.WATER)
				&& !level().getFluidState(at.above()).is(net.minecraft.tags.FluidTags.LAVA)) {
			setOnGround(true);
		} else {
			setDeltaMovement(getDeltaMovement().scale(0.5).add(0.0, 0.08, 0.0));
		}
	}

	@Override
	public boolean isSensitiveToWater() {
		return false;
	}

	/**
	 * Cycle Jump (X while riding): the rider's client simulates the bike, so the leap is sent to it alone. v0.16.5 fix
	 * (user: "it just looks like the player gets stuck on the floor"): it used to be set on the server bike too, with
	 * hurtMarked -- but the server zeroes a player-ridden vehicle's velocity every tick, and the entity tracker then sent
	 * that zero straight back to the rider, cancelling the jump a tick after it began. The server bike's velocity is
	 * never touched now, so the tracker has nothing to send.
	 */
	public void leap(Vec3 velocity, ServerPlayer rider) {
		leaping = true;
		leapAge = 0;
		fallDistance = 0f;
		rider.connection.send(new ClientboundSetEntityMotionPacket(getId(), velocity));
	}

	/** In a Cycle Jump (gametests: the leap itself only ever reaches the rider's client). */
	public boolean leaping() {
		return leaping;
	}

	@Override
	public void tick() {
		super.tick();
		floatUp();
		riseAge++;
		if (level().isClientSide()) {
			// the wheels roll with the ground speed (radius 5 px)
			wheelSpinO = wheelSpin;
			double dx = getX() - xo;
			double dz = getZ() - zo;
			Vec3 fwd = Vec3.directionFromRotation(0f, getYRot());
			double dist = Math.sqrt(dx * dx + dz * dz);
			double sign = dx * fwd.x + dz * fwd.z >= 0 ? 1.0 : -1.0;
			wheelSpin -= (float) (sign * dist / (5.0 / 16.0));
			return;
		}
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		boolean ridden = getFirstPassenger() != null;
		idle = ridden ? 0 : idle + 1;
		saddled = ridden ? saddled + 1 : 0;
		if (saddled == 4 && getFirstPassenger() instanceof ServerPlayer rider) {
			// (over vanilla's "press Shift to dismount", which is not so on this bike)
			rider.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.ghost_rider.cycle_keys").withStyle(net.minecraft.ChatFormatting.GOLD), true);
		}
		// v0.16.5: ablaze only while the Ghost Rider rides it (or, standing, while its owner is him)
		ServerPlayer who = getFirstPassenger() instanceof ServerPlayer rp ? rp : owner == null ? null : server.getServer().getPlayerList().getPlayer(owner);
		boolean fire = who != null && GhostRider.transformed(who);
		if (fire != burning()) {
			entityData.set(BURNING, fire);
		}
		if (!ridden && idle > 400) {
			discard(); // nobody came back for it
			return;
		}
		long now = server.getGameTime();
		if (entityData.get(RISING)) {
			var ground = getBlockStateOn();
			if (!ground.isAir()) {
				server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 14, 0.5, 0.1, 0.5, 0.15);
			}
			if (fire) {
				server.sendParticles(who == null ? ParticleTypes.FLAME : GhostRider.flame(who), getX(), getY() + 0.2, getZ(), 5, 0.4, 0.1, 0.4, 0.06);
			}
			if (riseAge > GhostRiderConfig.CYCLE_RISE_TICKS) {
				entityData.set(RISING, false);
			}
		}
		// v0.16.5 fix: a ridden bike is steered by the rider's client, so its server-side velocity sits near 0 -- the speed
		// (and the fire trail behind it) comes from how far it really moved since last tick
		Vec3 v = getDeltaMovement();
		Vec3 here = position();
		if (lastServerPos != null && ridden) {
			Vec3 moved = here.subtract(lastServerPos);
			if (moved.horizontalDistance() > v.horizontalDistance() && moved.horizontalDistance() < 4.0) {
				v = moved;
			}
		}
		lastServerPos = here;
		double speed = v.horizontalDistance();
		if (leaping) {
			leapAge++;
			if (leapAge % 2 == 0 && fire) {
				server.sendParticles(GhostRider.flame(who), getX(), getY() + 0.4, getZ(), 6, 0.3, 0.2, 0.3, 0.02);
			}
			if (leapAge > 4 && onGround()) {
				leaping = false;
				if (getFirstPassenger() instanceof ServerPlayer rider) {
					GhostRiderAbilities.cycleLanded(rider, position());
				}
			} else if (leapAge > 100) {
				leaping = false;
			}
		}
		if (getFirstPassenger() instanceof ServerPlayer rider) {
			if (drifting() != 0) {
				tickDrift(server, rider);
			} else if (speed > GhostRiderConfig.RAM_SPEED) {
				ram(server, rider, v.multiply(1, 0, 1).normalize(), now);
			}
		} else if (drifting() != 0) {
			entityData.set(DRIFT, 0);
		}
		// the burning tyre tracks (only while it burns)
		if (fire && ridden && speed > 0.08 && tickCount % 2 == 0) {
			trail.addLast(new TrailPoint(position(), now));
			// v0.16.5 (user): "leave a trail of fire wherever it rides" -- real fire just behind the back wheel
			if (getFirstPassenger() instanceof ServerPlayer rider) {
				lightTrail(rider, position().subtract(v.normalize().scale(1.1)));
			}
		}
		while (!trail.isEmpty() && now - trail.peekFirst().at() > GhostRiderConfig.TRAIL_LIFE) {
			trail.pollFirst();
		}
		if (!fire) {
			trail.clear();
		}
		if (tickCount % 3 == 0) {
			for (TrailPoint t : trail) {
				server.sendParticles(ParticleTypes.FLAME, t.pos().x, t.pos().y + 0.1, t.pos().z, 1, 0.15, 0.02, 0.15, 0.005);
			}
		}
		if (ridden && speed > 0.15) {
			Vec3 back = position().subtract(v.normalize().scale(0.9));
			if (fire) {
				server.sendParticles(GhostRider.flame(who), back.x, getY() + 0.35, back.z, 3, 0.1, 0.1, 0.1, 0.01);
			}
			server.sendParticles(ParticleTypes.SMOKE, back.x, getY() + 0.5, back.z, 1, 0.05, 0.05, 0.05, 0.01);
		}
		if (tickCount % 20 == 0 && !trail.isEmpty() && getFirstPassenger() instanceof ServerPlayer rider) {
			burnTrail(server, rider);
		}
	}

	/** A patch of fire under {@code at}. v0.18.11: by the rules of {@link com.projecthero.mod.ghostrider.HellfireGround} (never near anything that burns). */
	private void lightTrail(ServerPlayer rider, Vec3 at) {
		if (!isInWater()) {
			com.projecthero.mod.ghostrider.HellfireGround.light(rider, net.minecraft.core.BlockPos.containing(at.x, getY() + 0.2, at.z));
		}
	}

	private void tickDrift(ServerLevel server, ServerPlayer rider) {
		Vec3 back = position().subtract(Vec3.directionFromRotation(0f, getYRot()).scale(0.9));
		server.sendParticles(GhostRider.flame(rider), back.x, getY() + 0.2, back.z, 8, 0.25, 0.1, 0.25, 0.05);
		server.sendParticles(ParticleTypes.LARGE_SMOKE, back.x, getY() + 0.2, back.z, 2, 0.2, 0.1, 0.2, 0.02);
		for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.1, 0.5, 1.1),
				e -> e != rider && e != this && GhostRiderCombat.isTarget(rider, e))) {
			if (driftHit.add(e.getId())) {
				GhostRiderCombat.strike(rider, e, position(), GhostRiderConfig.DRIFT_DAMAGE, 1.0, 0.3, 4);
			}
		}
		if (driftAge >= GhostRiderConfig.DRIFT_TICKS) {
			entityData.set(DRIFT, 0);
			GhostRiderAbilities.drifted(rider, driftCentre == null ? position() : driftCentre, driftHit);
		}
	}

	/** At speed the bike runs its enemies down (never bystanders, nor whoever is being dragged behind it). */
	private void ram(ServerLevel server, ServerPlayer rider, Vec3 way, long now) {
		rammed.values().removeIf(at -> at <= now);
		for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.5, 0.2, 0.5).expandTowards(way.scale(1.2)),
				e -> e != rider && e != this && GhostRiderCombat.isHostile(rider, e) && e != com.projecthero.mod.ghostrider.GhostRiderChain.hookTarget(rider))) {
			if (!rammed.containsKey(e.getId())) {
				rammed.put(e.getId(), now + GhostRiderConfig.RAM_INTERVAL);
				if (GhostRiderCombat.strike(rider, e, e.position().subtract(way), GhostRiderConfig.RAM_DAMAGE, GhostRiderConfig.RAM_KNOCKBACK, 0.45, 3)) {
					server.playSound(null, e.getX(), e.getY(), e.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_KNOCKBACK,
							net.minecraft.sounds.SoundSource.PLAYERS, 1.2f, 0.6f);
					GhostRiderCombat.shake(server, e.position(), 0.4f, 6, 8.0);
				}
			}
		}
	}

	private void burnTrail(ServerLevel server, ServerPlayer rider) {
		Set<Integer> hit = new HashSet<>();
		for (TrailPoint t : trail) {
			AABB box = new AABB(t.pos(), t.pos()).inflate(0.8, 1.0, 0.8);
			for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, box,
					e -> e != rider && e != this && GhostRiderCombat.isHostile(rider, e))) {
				if (hit.add(e.getId())) {
					GhostRiderCombat.strike(rider, e, t.pos(), GhostRiderConfig.TRAIL_DAMAGE, 0.0, 0.0, 3);
				}
			}
		}
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, net.minecraft.world.entity.EntityDimensions dimensions, float scale) {
		// vehicle-local, but an override is not rotated for us (the v0.15.21 Hulk-seat lesson)
		return new Vec3(0, 0.62, -0.15).yRot(-getYRot() * net.minecraft.util.Mth.DEG_TO_RAD);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (owner != null) {
			tag.putUUID("Owner", owner);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
	}
}
