package com.projecthero.mod.space.mars.rover;

import com.projecthero.mod.combat.HeroTargets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: anything that drives like the Mars Rover (docs/MARS_WORM_ROVER_REFERENCE.md). Seat 0 steers: a player's own client drives it
 * (like a boat), a mob driver is steered on the server with {@link #drive}. A subclass changes the numbers ({@link #topSpeed} and so on),
 * who may get in ({@link #canBoard}) and what being rammed does ({@link #ram}).
 *
 * <p>The wheels climb a block and a half and keep to the ground down a slope; what is drawn (and where the crew sit) glides over the steps
 * ({@link #bodyY}, {@link #pitch}, {@link #roll}).
 */
public abstract class RoverVehicle extends Entity {
	public static final float WIDTH = 2.9f, HEIGHT = 2.6f;
	/** Half the distance between the front and back wheels, and between the sides. */
	private static final double AXLE = 1.9, TRACK = 1.35;
	private static final double STICK = 1.6;

	/** Where a mob driver steers, for the front wheels on other screens; -1 to 1. */
	private static final EntityDataAccessor<Float> STEER = SynchedEntityData.defineId(RoverVehicle.class, EntityDataSerializers.FLOAT);

	private float throttle, steer;
	private boolean hop, boost;
	/** Speed along its nose, blocks a tick. */
	private double speed;
	private int hopReady;
	private int lerpSteps;
	private double lerpX, lerpY, lerpZ, lerpYaw;
	private Vec3 lastPos;
	private double measured;
	/** Both sides: the drawn body, easing after the wheels. */
	private double bodyY = Double.NaN, bodyYO;
	private float pitch, pitchO, roll, rollO, wheel, wheelO, turned, turnedO;

	protected RoverVehicle(EntityType<? extends RoverVehicle> type, Level level) {
		super(type, level);
		blocksBuilding = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(STEER, 0f);
	}

	// ---------------------------------------------------------------- for subclasses

	public int seats() {
		return 2;
	}

	/** Blocks a tick with the throttle down. */
	protected double topSpeed() {
		return 0.75;
	}

	/** Blocks a tick while sprint is held. */
	protected double boostSpeed() {
		return 1.1;
	}

	protected double acceleration() {
		return 0.022;
	}

	/** Degrees a tick at full lock. */
	protected float turnRate() {
		return 4.2f;
	}

	/** Upward blocks a tick of the jump key's thrusters; 0 = none. */
	protected double hopPower() {
		return 0.5;
	}

	/** Does it run at all? (A wreck doesn't.) */
	public boolean drivable() {
		return true;
	}

	/** Server: may {@code e} take a seat? Called before anyone gets in, on both sides for mobs and players. */
	protected boolean canBoard(Entity e) {
		return e instanceof LivingEntity && e.getBbHeight() <= 2.6f && e.getBbWidth() <= 1.6f;
	}

	/** Server: it ran into {@code e} at {@code speed} blocks a tick (0.25 or more). Called at most every half second per victim. */
	protected void ram(LivingEntity e, double speed, Vec3 heading) {
		if (e instanceof Player || HeroTargets.ownerOf(e) != null) {
			return;
		}
		LivingEntity by = getControllingPassenger();
		e.hurt(by instanceof Player p ? damageSources().playerAttack(p) : by != null ? damageSources().mobAttack(by) : damageSources().cramming(), (float) (3 + speed * 9));
		e.setDeltaMovement(heading.x * speed * 1.4, 0.3, heading.z * speed * 1.4);
		e.hurtMarked = true;
	}

	/** The seat's spot: blocks right, up and forward of the rover's middle on the ground (a rider's feet). */
	protected Vec3 seat(int i) {
		return new Vec3(i % 2 == 0 ? -0.475 : 0.475, 0.95, -0.05 - (i / 2) * 1.1);
	}

	/** Server: throws out a mob driver and puts {@code p} at the wheel. False if a player is driving or {@code p} can't get in. */
	public boolean steal(Player p) {
		if (level().isClientSide || getFirstPassenger() instanceof Player || !drivable() || !canBoard(p)) {
			return false;
		}
		ejectPassengers();
		return p.startRiding(this, true);
	}

	// ---------------------------------------------------------------- input

	/** Server: steers it for a mob driver (call every tick). throttle and steer -1 to 1; steer 1 turns right. */
	public void drive(float throttle, float steer, boolean boost) {
		input(throttle, steer, false, boost);
		entityData.set(STEER, this.steer);
	}

	/** Server: {@link #drive} toward a spot, slowing for sharp turns. */
	public void driveTo(Vec3 at, float throttle, boolean boost) {
		float want = Mth.wrapDegrees((float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90 - getYRot());
		drive(Math.abs(want) > 70 ? throttle * 0.55f : throttle, Mth.clamp(want / 25, -1, 1), boost && Math.abs(want) < 30);
	}

	/** The driver's keys (their own client, every tick). */
	public void input(float throttle, float steer, boolean hop, boolean boost) {
		this.throttle = Mth.clamp(throttle, -1, 1);
		this.steer = Mth.clamp(steer, -1, 1);
		this.hop = hop;
		this.boost = boost;
	}

	// ---------------------------------------------------------------- tick

	@Override
	public void tick() {
		super.tick();
		if (getControllingPassenger() == null) {
			throttle = steer = 0;
			hop = boost = false;
		}
		float yaw = getYRot();
		if (isControlledByLocalInstance()) {
			lerpSteps = 0;
			syncPacketPositionCodec(getX(), getY(), getZ());
			simulate();
		} else {
			if (lerpSteps > 0) {
				lerpPositionAndRotationStep(lerpSteps--, lerpX, lerpY, lerpZ, lerpYaw, 0);
			}
			setDeltaMovement(Vec3.ZERO);
			speed = 0;
		}
		yRotO = yaw;
		for (Entity e : getPassengers()) {
			e.resetFallDistance();
		}
		resetFallDistance();
		Vec3 now = position(), d = lastPos == null ? Vec3.ZERO : now.subtract(lastPos);
		lastPos = now;
		measured = d.horizontalDistance() > 4 ? 0 : d.dot(nose());
		pose(Mth.wrapDegrees(getYRot() - yaw));
		if (level() instanceof ServerLevel server) {
			bump(server);
		} else if (Math.abs(measured) > 0.18 && onGroundNow()) {
			dust();
		}
	}

	private void simulate() {
		double grip = onGround() ? 1 : 0.25, top = boost && throttle > 0 ? boostSpeed() : topSpeed(), want = throttle > 0 ? throttle * top : throttle * topSpeed() * 0.4;
		if (!drivable()) {
			want = 0;
		}
		double step = throttle == 0 ? 0.014 : want * speed < 0 ? 0.06 : acceleration() * (boost ? 1.4 : 1);
		speed = Mth.approach((float) speed, (float) want, (float) (step * grip));
		float lock = steer * turnRate() * (float) (Mth.clamp(Math.abs(speed) / 0.28, 0, 1) * (1 - 0.45 * Mth.clamp((Math.abs(speed) - 0.4) / 0.7, 0, 1))) * (onGround() ? 1 : 0.4f);
		if (Math.abs(throttle) < 0.1 && Math.abs(speed) < 0.05 && drivable()) {
			lock = steer * 1.4f; // it can turn on the spot
		}
		setYRot(getYRot() + (speed < -0.01 ? -lock : lock));
		Vec3 v = getDeltaMovement(), f = nose(), flat = new Vec3(v.x, 0, v.z), aim = f.scale(speed);
		// the sideways slide dies away quickly on the ground, slowly in the air
		flat = onGround() ? flat.lerp(aim, 0.45) : flat.lerp(aim, 0.04);
		double up = v.y - getGravity();
		boolean grounded = onGround();
		if (hop && hopPower() > 0 && hopReady <= tickCount && grounded && drivable()) {
			up = hopPower();
			hopReady = tickCount + 30;
			grounded = false;
			level().playLocalSound(getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 1, 0.6f, false);
		}
		if (isInWater() || isInLava()) {
			up = Math.max(up * 0.8, 0.06);
		}
		setDeltaMovement(flat.x, Math.max(up, -2.2), flat.z);
		double before = getDeltaMovement().horizontalDistance();
		Vec3 from = position();
		move(MoverType.SELF, getDeltaMovement());
		if (grounded && !onGround() && up <= 0) {
			// down a slope: the wheels keep to the ground instead of floating off every step in low gravity
			double drop = drop();
			if (drop <= STICK && drop > 0) {
				move(MoverType.SELF, new Vec3(0, -drop - 0.02, 0));
			}
		}
		double went = position().subtract(from).horizontalDistance();
		if (horizontalCollision && before > 0.05) {
			speed *= Mth.clamp(went / before, 0, 1) * 0.6 + 0.2;
		}
		if (onGround() && getDeltaMovement().y < 0) {
			setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
		}
	}

	/** Blocks down to the ground under its box; more than {@link #STICK} = a real drop. */
	private double drop() {
		AABB box = getBoundingBox();
		for (double d = 0.25; d <= STICK; d += 0.25) {
			if (!level().noBlockCollision(this, box.move(0, -d, 0))) {
				return d;
			}
		}
		return 99;
	}

	private boolean onGroundNow() {
		return !level().noBlockCollision(this, getBoundingBox().move(0, -0.3, 0));
	}

	private static final double DEEP = 3.5;

	/** Eases the drawn body, its tilt and its wheels after where it really is. */
	private void pose(float turn) {
		bodyYO = Double.isNaN(bodyY) ? getY() : bodyY;
		pitchO = pitch;
		rollO = roll;
		wheelO = wheel;
		turnedO = turned;
		boolean low = onGroundNow();
		Vec3 f = nose(), r = new Vec3(-f.z, 0, f.x);
		double front = ground(f.scale(AXLE)), back = ground(f.scale(-AXLE)), right = ground(r.scale(TRACK)), left = ground(r.scale(-TRACK));
		// on a steep slope its box only catches the hill with one edge: the body lies on the slope itself. A ledge doesn't tip it over, a crack doesn't swallow it
		double mid = Math.max(ground(Vec3.ZERO), Math.max((front + back) / 2, (right + left) / 2));
		front = Mth.clamp(front, mid - 1.5, mid + 1.5);
		back = Mth.clamp(back, mid - 1.5, mid + 1.5);
		right = Mth.clamp(right, mid - 1.5, mid + 1.5);
		left = Mth.clamp(left, mid - 1.5, mid + 1.5);
		double wantY = low ? getY() + Mth.clamp((front + back + right + left) / 4, -1.8, 0.5) : getY();
		double old = Double.isNaN(bodyY) || Math.abs(bodyY - getY()) > 3 ? wantY : bodyY;
		bodyY = low ? Mth.lerp(0.34, old, wantY) : Mth.lerp(0.6, old, wantY);
		if (Math.abs(bodyYO - bodyY) > 3) {
			bodyYO = bodyY;
		}
		float p = low ? (float) (Mth.atan2(front - back, AXLE * 2) * Mth.RAD_TO_DEG) : Mth.clamp((float) (getY() - yo) * 22, -22, 22);
		float q = low ? (float) (Mth.atan2(left - right, TRACK * 2) * Mth.RAD_TO_DEG) : 0;
		pitch += (Mth.clamp(p, -45, 45) - pitch) * (low ? 0.22f : 0.08f);
		roll += (Mth.clamp(q + turn * (float) Math.abs(measured) * 2.2f, -42, 42) - roll) * 0.2f;
		wheel += (float) (measured / 0.6);
		float s = getControllingPassenger() instanceof Player && !isControlledByLocalInstance() ? Mth.clamp(turn / 3, -1, 1) : level().isClientSide && !isControlledByLocalInstance() ? entityData.get(STEER) : steer;
		turned += (s - turned) * 0.3f;
	}

	/** How high the ground is at an offset from it, compared with its own feet: {@code -DEEP} to 1.5. */
	private double ground(Vec3 off) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		double x = getX() + off.x, z = getZ() + off.z;
		for (int y = Mth.floor(getY() + 1.45); y >= Mth.floor(getY() - DEEP); y--) {
			BlockState s = level().getBlockState(m.set(Mth.floor(x), y, Mth.floor(z)));
			var shape = s.getCollisionShape(level(), m);
			if (!shape.isEmpty()) {
				return Mth.clamp(y + shape.max(net.minecraft.core.Direction.Axis.Y) - getY(), -DEEP, 1.5);
			}
		}
		return -DEEP;
	}

	private void dust() {
		Vec3 f = nose(), r = new Vec3(-f.z, 0, f.x);
		BlockPos under = BlockPos.containing(getX(), getY() - 0.4, getZ());
		BlockState s = level().getBlockState(under);
		if (s.isAir()) {
			return;
		}
		int n = Math.abs(measured) > 0.7 ? 2 : 1;
		for (int i = 0; i < n; i++) {
			for (int side = -1; side <= 1; side += 2) {
				Vec3 at = position().subtract(f.scale(Math.signum(measured) * (AXLE + 0.4))).add(r.scale(side * TRACK));
				level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, s), at.x, getY() + 0.2, at.z, -f.x * measured * 4, 1.5 + random.nextDouble() * 2, -f.z * measured * 4);
				if (random.nextInt(3) == 0) {
					level().addParticle(new BlockParticleOption(ParticleTypes.DUST_PILLAR, s), at.x, getY() + 0.1, at.z, -f.x * measured * 0.4, 0.08, -f.z * measured * 0.4);
				}
			}
		}
	}

	private void bump(ServerLevel server) {
		double v = Math.abs(measured);
		if (v < 0.25) {
			return;
		}
		Vec3 way = nose().scale(Math.signum(measured));
		for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.3, 0, 0.3).move(way.scale(1.1)), e -> e.isAlive() && e.getRootVehicle() != this && !e.isSpectator())) {
			if (e.invulnerableTime <= 10) {
				ram(e, v, way);
				if (e.invulnerableTime < 20) {
					e.invulnerableTime = 20;
				}
			}
		}
	}

	// ---------------------------------------------------------------- where things are

	/** The way its nose points, flat. */
	public Vec3 nose() {
		float a = getYRot() * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(a), 0, Mth.cos(a));
	}

	/** Real speed along the nose, blocks a tick, on both sides. */
	public double groundSpeed() {
		return measured;
	}

	public double bodyY(float partial) {
		return Double.isNaN(bodyY) ? getY(partial) : Mth.lerp(partial, bodyYO, bodyY);
	}

	/** Degrees, nose up. */
	public float pitch(float partial) {
		return Mth.lerp(partial, pitchO, pitch);
	}

	/** Degrees, right side down. */
	public float roll(float partial) {
		return Mth.lerp(partial, rollO, roll);
	}

	/** Radians the wheels have rolled. */
	public float wheel(float partial) {
		return Mth.lerp(partial, wheelO, wheel);
	}

	/** -1 to 1: the front wheels; 1 = right. */
	public float turned(float partial) {
		return Mth.lerp(partial, turnedO, turned);
	}

	@Override
	protected void positionRider(Entity e, MoveFunction move) {
		int i = getPassengers().indexOf(e);
		if (i < 0) {
			return;
		}
		Vec3 s = world(seat(i));
		move.accept(e, getX() + s.x, (Double.isNaN(bodyY) ? getY() : bodyY) + s.y, getZ() + s.z);
		float turn = Mth.wrapDegrees(getYRot() - yRotO);
		if (e instanceof Player p ? p.isLocalPlayer() : true) { // your view turns with it, like a boat's
			e.setYRot(e.getYRot() + turn);
			e.setYHeadRot(e.getYHeadRot() + turn);
		}
		e.setYBodyRot(getYRot());
	}

	/** Seat offsets are (right, up, forward); turned into the world with the pitch and the yaw. */
	private Vec3 world(Vec3 seat) {
		float p = pitch * Mth.DEG_TO_RAD;
		double fwd = seat.z * Mth.cos(p) - seat.y * Mth.sin(p), up = seat.y * Mth.cos(p) + seat.z * Mth.sin(p) - seat.x * Mth.sin(roll * Mth.DEG_TO_RAD);
		Vec3 f = nose();
		return new Vec3(f.x * fwd - f.z * seat.x, up, f.z * fwd + f.x * seat.x);
	}

	// ---------------------------------------------------------------- riding

	@Override
	public LivingEntity getControllingPassenger() {
		return drivable() && getFirstPassenger() instanceof LivingEntity l ? l : null;
	}

	@Override
	protected boolean canAddPassenger(Entity e) {
		return getPassengers().size() < seats() && drivable() && canBoard(e);
	}

	@Override
	public void onPassengerTurned(Entity e) {
		e.setYBodyRot(getYRot());
	}

	@Override
	public boolean hasExactlyOnePlayerPassenger() {
		return false; // vanilla would save the whole rover inside a lone rider who logs out
	}

	/** Out of the door on your own side, then anywhere clear. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity e) {
		for (int k = 0; k < 24; k++) {
			double a = Math.toRadians(getYRot() + 90 + (k % 2 == 0 ? k / 2 : -k / 2 - 1) * 30), d = 2.1 + e.getBbWidth() / 2 + (k >= 12 ? 1 : 0);
			double x = getX() - Math.sin(a) * d, z = getZ() + Math.cos(a) * d;
			for (int up = 0; up < 6; up++) {
				double y = Math.floor(getY()) + (up % 2 == 0 ? up / 2 : -up / 2 - 1);
				AABB box = e.getDimensions(Pose.STANDING).makeBoundingBox(x, y, z);
				if (level().noCollision(e, box) && !level().noBlockCollision(e, box.move(0, -1, 0))) {
					return new Vec3(x, y, z);
				}
			}
		}
		return new Vec3(getX(), getBoundingBox().maxY + 0.1, getZ());
	}

	// ---------------------------------------------------------------- a solid thing

	@Override
	public float maxUpStep() {
		return 1.6f;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.08;
	}

	@Override
	protected MovementEmission getMovementEmission() {
		return MovementEmission.NONE;
	}

	@Override
	public boolean canBeCollidedWith() {
		return true;
	}

	@Override
	public boolean canCollideWith(Entity e) {
		return (e.canBeCollidedWith() || e.isPushable()) && !isPassengerOfSameVehicle(e) && !(e instanceof LivingEntity);
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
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
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isInvulnerableTo(DamageSource s) {
		return true;
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean ignoreExplosion(Explosion e) {
		return true;
	}

	@Override
	public PushReaction getPistonPushReaction() {
		return PushReaction.IGNORE;
	}

	@Override
	public boolean canUsePortal(boolean b) {
		return false;
	}

	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
		lerpX = x;
		lerpY = y;
		lerpZ = z;
		lerpYaw = yaw;
		lerpSteps = 4;
	}

	@Override
	public double lerpTargetX() {
		return lerpSteps > 0 ? lerpX : getX();
	}

	@Override
	public double lerpTargetY() {
		return lerpSteps > 0 ? lerpY : getY();
	}

	@Override
	public double lerpTargetZ() {
		return lerpSteps > 0 ? lerpZ : getZ();
	}

	@Override
	public float lerpTargetYRot() {
		return lerpSteps > 0 ? (float) lerpYaw : getYRot();
	}

	/** Server: thrown into the air (the Sandworm). The driver's own client has to be told. */
	public void toss(double x, double y, double z) {
		Vec3 v = new Vec3(x, y, z);
		setOnGround(false);
		if (getControllingPassenger() instanceof net.minecraft.server.level.ServerPlayer p) {
			p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(getId(), v));
		} else {
			setDeltaMovement(v);
		}
	}

	@Override
	public void lerpMotion(double x, double y, double z) {
		if (isControlledByLocalInstance() && x * x + y * y + z * z > 0.01) {
			setOnGround(false);
			speed = new Vec3(x, 0, z).dot(nose());
			setDeltaMovement(x, y, z);
		}
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(2, 2.5, 2);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 256 * 256;
	}
}
