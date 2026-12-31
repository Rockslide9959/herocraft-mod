package com.projecthero.mod.city.crime;

import java.util.List;

import com.projecthero.mod.city.cars.CarKind;
import com.projecthero.mod.crime.CrimeConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * City v2 part 6: the getaway car. It follows a line of points along the avenues and stops for good when it is wrecked, when its
 * driver is down, or when something solid stands across the road. Never saved: it goes with its {@link CarChaseCrime}.
 */
public class GetawayCarEntity extends Mob {
	public enum State {
		WAITING, DRIVING, STOPPED
	}

	private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(GetawayCarEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Float> WEAR = SynchedEntityData.defineId(GetawayCarEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> PAINT = SynchedEntityData.defineId(GetawayCarEntity.class, EntityDataSerializers.INT);

	private List<Vec3> way = List.of();
	private int next;
	private double speed;
	private float hits;
	private int waited;
	private int honked;
	/** The crime it belongs to, for whoever hits the car. */
	CarChaseCrime crime;

	/** Client: how far the wheels have turned (radians). */
	public float wheel;
	public float wheelO;
	/** Client: the wheels' steering angle, degrees. */
	public float steer;

	public GetawayCarEntity(EntityType<? extends GetawayCarEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(STATE, (byte) 0);
		b.define(WEAR, 0f);
		b.define(PAINT, 0);
	}

	public State state() {
		return State.values()[Mth.clamp(entityData.get(STATE), 0, 2)];
	}

	private void state(State s) {
		entityData.set(STATE, (byte) s.ordinal());
	}

	/** 0 as new, 1 a wreck. */
	public float wear() {
		return entityData.get(WEAR);
	}

	/** Which of the colours it has. */
	public int paint() {
		return entityData.get(PAINT);
	}

	/** All with room for four. */
	public CarKind kind() {
		return Math.floorMod(paint(), 4) == 2 ? CarKind.TAXI : CarKind.SEDAN;
	}

	public void paint(int p) {
		entityData.set(PAINT, p);
	}

	public void drive(List<Vec3> points) {
		way = points;
		next = 0;
		state(State.DRIVING);
	}

	/** Blocks still to drive. */
	public double toGo() {
		return Math.max(0, way.size() - next) * 2.0;
	}

	public boolean arrived() {
		return state() == State.DRIVING && (next >= way.size() || waited > 200); // (or out of everybody's reach for ten seconds)
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public void tick() {
		super.tick();
		setDeltaMovement(Vec3.ZERO);
		if (level().isClientSide()) {
			wheelO = wheel;
			double d = Math.sqrt((getX() - xo) * (getX() - xo) + (getZ() - zo) * (getZ() - zo));
			wheel += (float) (d / 0.42);
			steer = Mth.lerp(0.3f, steer, Mth.clamp(Mth.wrapDegrees(getYRot() - yRotO) * 6, -30, 30));
			smoke();
			return;
		}
		if (level() instanceof ServerLevel sl) {
			if (state() == State.DRIVING) {
				roll(sl);
			}
			yBodyRot = yHeadRot = getYRot();
		}
	}

	private void smoke() {
		if (wear() > 0.45f && random.nextFloat() < wear() || state() == State.STOPPED && tickCount % 3 == 0) {
			Vec3 f = Vec3.directionFromRotation(0, getYRot());
			level().addParticle(wear() > 0.95f ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.SMOKE, getX() + f.x * 1.7 + random.nextGaussian() * 0.3, getY() + 1.1, getZ() + f.z * 1.7 + random.nextGaussian() * 0.3, 0,
					0.05, 0);
		}
		if (state() == State.DRIVING) {
			Vec3 f = Vec3.directionFromRotation(0, getYRot());
			level().addParticle(ParticleTypes.SMOKE, getX() - f.x * 2.4, getY() + 0.3, getZ() - f.z * 2.4, 0, 0.02, 0);
		}
	}

	private void roll(ServerLevel level) {
		if (next >= way.size()) {
			return;
		}
		if (!(getFirstPassenger() instanceof LivingEntity driver) || !driver.isAlive()) {
			crash(level, false);
			return;
		}
		double top = CrimeConfig.city().carSpeed * (1 - 0.35 * wear());
		// slower into a bend
		Vec3 far = way.get(Math.min(way.size() - 1, next + 5));
		double turn = Math.abs(Mth.wrapDegrees(Mth.atan2(far.z - getZ(), far.x - getX()) * Mth.RAD_TO_DEG - 90 - getYRot()));
		speed = Math.min(top * (turn > 35 ? 0.55 : 1), speed + 0.012);
		Vec3 at = position();
		double left = speed;
		while (left > 0 && next < way.size()) {
			Vec3 to = way.get(next);
			double d = Math.hypot(to.x - at.x, to.z - at.z);
			if (d <= left) {
				at = to;
				left -= d;
				next++;
			} else {
				at = at.add((to.x - at.x) / d * left, (to.y - at.y) * left / d, (to.z - at.z) / d * left);
				left = 0;
			}
		}
		if (!level.isPositionEntityTicking(BlockPos.containing(at))) {
			waited++;
			speed = 0;
			return;
		}
		waited = 0;
		Vec3 dir = at.subtract(position()).multiply(1, 0, 1);
		if (dir.lengthSqr() > 1.0e-5) {
			float want = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90;
			setYRot(Mth.approachDegrees(getYRot(), want, 9));
			Vec3 nose = at.add(dir.normalize().scale(1.9));
			if (wall(level, nose)) {
				crash(level, true);
				return;
			}
		}
		setPos(at.x, at.y, at.z);
		run(level, dir);
		if (tickCount % 5 == 0) {
			level.playSound(null, this, SoundEvents.MINECART_RIDING, SoundSource.HOSTILE, 0.35f, 1.2f + (float) speed);
		}
	}

	/** Something solid across the road in front, more than a step high? (Broken road and holes don't stop it.) */
	private boolean wall(ServerLevel level, Vec3 nose) {
		double road = next < way.size() ? way.get(Math.min(way.size() - 1, next + 1)).y : getY(); // (up a steep street the road itself is in front)
		BlockPos p = BlockPos.containing(nose.x, Math.max(getY(), road) + 1.2, nose.z);
		BlockState s = level.getBlockState(p);
		return !s.getCollisionShape(level, p).isEmpty();
	}

	/** Whoever stands in the way is thrown aside. */
	private void run(ServerLevel level, Vec3 dir) {
		if (speed < 0.15) {
			return;
		}
		Vec3 n = dir.normalize();
		AABB front = getBoundingBox().move(n.scale(1.2)).inflate(0.1, 0, 0.1);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, front, e -> e != this && e.isAlive() && !e.isPassengerOfSameVehicle(this) && !hasPassenger(e) && !e.isSpectator())) {
			Vec3 side = e.position().subtract(position()).multiply(1, 0, 1);
			Vec3 push = side.subtract(n.scale(side.dot(n)));
			push = push.lengthSqr() < 0.01 ? new Vec3(-n.z, 0, n.x) : push.normalize();
			if (e instanceof net.minecraft.world.entity.player.Player p) {
				if (!p.isCreative()) {
					p.hurt(damageSources().mobAttack(getFirstPassenger() instanceof Mob m ? m : this), 5);
				}
			} else if (honked < tickCount) {
				honked = tickCount + 40;
				level.playSound(null, this, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.HOSTILE, 1.5f, 0.6f);
			}
			e.setDeltaMovement(push.scale(0.6).add(n.scale(0.25)).add(0, 0.3, 0));
			e.hurtMarked = true;
		}
	}

	/** That was it: it stands where it is, and they have to get out. */
	void crash(ServerLevel level, boolean wall) {
		if (state() == State.STOPPED) {
			return;
		}
		state(State.STOPPED);
		speed = 0;
		entityData.set(WEAR, Math.max(wear(), wall ? 0.8f : 0.6f));
		level.playSound(null, this, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.2f, 0.6f);
		level.playSound(null, this, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.4f, 0.8f);
		Vec3 f = Vec3.directionFromRotation(0, getYRot()).scale(1.8);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, getX() + f.x, getY() + 1, getZ() + f.z, 25, 0.5, 0.4, 0.5, 0.03);
		level.sendParticles(ParticleTypes.CRIT, getX() + f.x, getY() + 0.8, getZ() + f.z, 30, 0.5, 0.4, 0.5, 0.4);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		if (!(level() instanceof ServerLevel sl) || state() == State.STOPPED || amount <= 0 || !(source.getEntity() instanceof ServerPlayer by)) {
			return false;
		}
		float max = (float) CrimeConfig.city().carHealth;
		hits += amount;
		entityData.set(WEAR, Math.min(1, hits / max));
		if (crime != null) {
			crime.addContribution(by.getUUID(), Math.min(amount, max) * 0.3f);
		}
		sl.broadcastDamageEvent(this, source);
		sl.playSound(null, this, SoundEvents.IRON_GOLEM_HURT, SoundSource.HOSTILE, 0.9f, 1.3f);
		if (hits >= max) {
			sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 3, 0.8, 0.4, 0.8, 0);
			sl.playSound(null, this, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5f, 1.2f);
			crash(sl, false);
		}
		return true;
	}

	// ---------------------------------------------------------------- who sits in it

	@Override
	protected boolean canAddPassenger(Entity e) {
		return getPassengers().size() < 4 && state() != State.STOPPED;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity e, EntityDimensions size, float scale) {
		int i = getPassengers().indexOf(e);
		Vec3 s = kind().seat(Math.max(0, i));
		return new Vec3(-s.x, s.y + 0.6, s.z).yRot(-getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	protected void positionRider(Entity e, MoveFunction move) {
		super.positionRider(e, move);
		if (e instanceof LivingEntity l && (!(e instanceof Mob m) || m.getTarget() == null)) {
			l.setYRot(getYRot());
			l.setYHeadRot(getYRot());
			l.yBodyRot = getYRot();
		}
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity e) {
		Vec3 side = new Vec3(random.nextBoolean() ? 1.9 : -1.9, 0, random.nextDouble() - 0.5).yRot(-getYRot() * Mth.DEG_TO_RAD);
		return position().add(side);
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return null;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void push(Entity e) {
	}

	@Override
	protected void doPush(Entity e) {
	}

	@Override
	public boolean canBeCollidedWith() {
		return isAlive();
	}

	@Override
	public boolean isAffectedByPotions() {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	public HumanoidArm getMainArm() {
		return HumanoidArm.RIGHT;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(2);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
	}
}
