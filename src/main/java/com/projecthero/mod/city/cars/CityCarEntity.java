package com.projecthero.mod.city.cars;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: a car of the City. Anybody can get in and drive; the driver's own game moves it, like a horse. It is a living thing
 * only so that every power that can lift, hold and throw something can do that with a car too. A car that flies through the air
 * knocks over whoever it meets and is a wreck where it lands hard; wrecks disappear after a while. Parked cars hardly cost anything:
 * while nothing happens to them they don't tick.
 */
public class CityCarEntity extends Mob {
	/** So much damage makes a wreck. */
	public static final float STRENGTH = 70;
	/** Faster than this (blocks a tick) without a driver, it is flying through the air. */
	private static final double FLUNG = 0.55;
	private static final double CRASH = 0.7;
	private static final int WRECK_TIME = 20 * 75;
	/** Left standing in the City by a player, it is towed away after this long without anybody near. */
	private static final int TOW_TIME = 20 * 60 * 10;

	private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(CityCarEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> PAINT = SynchedEntityData.defineId(CityCarEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Float> WEAR = SynchedEntityData.defineId(CityCarEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> SIREN = SynchedEntityData.defineId(CityCarEntity.class, EntityDataSerializers.BOOLEAN);

	/** Speed along its nose, blocks a tick (whoever moves it). */
	private double speed;
	/** The place it is parked at, if it still belongs there. */
	private BlockPos home;
	private float homeYaw;
	private boolean known;
	private int wrecked;
	private int alone;
	private boolean flung;
	private UUID thrower;
	private final Set<Integer> struck = new HashSet<>();
	private Vec3 rest = Vec3.ZERO;
	private double highest = Double.NaN;
	private int calm;
	private int scraped;
	private int hint;

	/** Clients: the turning wheels (radians), the steering (degrees), and how far it tumbles in the air (degrees). */
	public float wheel;
	public float wheelO;
	public float steer;
	public float steerO;
	public float tumble;
	public float tumbleO;
	public float lean;
	public float leanO;
	/** Both sides: the body climbs a step a little later than the wheels. */
	private double lag;
	private double lagO;
	/** Client: the engine's sound. */
	public Object motor;

	public CityCarEntity(EntityType<? extends CityCarEntity> type, Level level) {
		super(type, level);
		blocksBuilding = true;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.FOLLOW_RANGE, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(KIND, (byte) 0);
		b.define(PAINT, (byte) 0);
		b.define(WEAR, 0f);
		b.define(SIREN, false);
	}

	// ---------------------------------------------------------------- what it is

	public CarKind kind() {
		return CarKind.of(entityData.get(KIND));
	}

	public int paint() {
		return entityData.get(PAINT);
	}

	public void look(CarKind kind, int paint) {
		entityData.set(KIND, (byte) kind.ordinal());
		entityData.set(PAINT, (byte) Math.floorMod(paint, CarKind.PAINTS.length));
	}

	/** 0 as new, 1 a wreck. */
	public float wear() {
		return entityData.get(WEAR);
	}

	public boolean wreck() {
		return wear() >= 1;
	}

	public boolean siren() {
		return entityData.get(SIREN);
	}

	/** Signed, blocks a tick, along its nose. */
	public double speed() {
		return level().isClientSide() && !isControlledByLocalInstance() ? new Vec3(getX() - xo, 0, getZ() - zo).dot(nose()) : speed;
	}

	public Vec3 nose() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	public double lag(float pt) {
		return Mth.lerp(pt, lagO, lag);
	}

	/** Belongs at this kerb: another comes when it is gone. */
	public void parkedAt(BlockPos at, float yaw) {
		home = at;
		homeYaw = yaw;
	}

	public BlockPos home() {
		return home;
	}

	/** Not moving, nobody in it, on the ground: nothing to work out. */
	public boolean asleep() {
		return calm > 20;
	}

	// ---------------------------------------------------------------- ticking

	@Override
	protected void registerGoals() {
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel server) {
			if (!known) {
				known = true;
				if (home != null && !CarPark.get(server).arrived(this, home, homeYaw)) {
					discard();
					return;
				}
			}
			if (sleeps(server)) {
				return;
			}
		}
		double before = getY();
		boolean ground = onGround();
		super.tick();
		yBodyRot = yHeadRot = getYRot();
		yBodyRotO = yHeadRotO = yRotO;
		lagO = lag;
		double up = getY() - before;
		if (ground && up > 0.3 && up < 1.3) {
			lag += up;
		}
		lag *= 0.68;
		if (level().isClientSide()) {
			show();
			return;
		}
		ServerLevel server = (ServerLevel) level();
		if (getFirstPassenger() instanceof ServerPlayer p && hint > 0 && --hint == 0) {
			p.displayClientMessage(Component.translatable(kind().siren() ? "city.projecthero.car.keys_police" : "city.projecthero.car.keys"), true);
		}
		if (isVehicle()) {
			alone = 0;
			ram(server);
		}
		drop(server);
		if (home != null && home.distToCenterSqr(position()) > 25) {
			CarPark.get(server).left(this, home);
			home = null;
		}
		if (wreck()) {
			if (++wrecked > WRECK_TIME) {
				server.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.8, getZ(), 40, 1, 0.5, 1, 0.03);
				discard();
			}
		}
	}

	/** Driven off a roof: the car takes the worst of it. (One without a driver is {@link #fly flung} instead.) */
	private void drop(ServerLevel server) {
		boolean down = onGround() || isInWater() || !server.noBlockCollision(this, getBoundingBox().move(0, -0.1, 0));
		if (!down) {
			highest = Double.isNaN(highest) ? getY() : Math.max(highest, getY());
			return;
		}
		double fell = highest - getY(); // (NaN: did not fall)
		highest = Double.NaN;
		if (fell > 6 && isVehicle() && !isInWater()) {
			for (Entity e : List.copyOf(getPassengers())) {
				e.hurt(damageSources().fall(), (float) ((fell - 6) * 0.4));
			}
			crash(server, Math.min(1.2, (fell - 6) * 0.05 + 0.1));
		}
	}

	private boolean sleeps(ServerLevel server) {
		boolean still = position().equals(rest) && getDeltaMovement().horizontalDistanceSqr() < 1.0e-4 && Math.abs(getDeltaMovement().y) < 0.1 && !isVehicle() && hurtTime == 0 && !flung && onGround();
		rest = position();
		calm = still ? calm + 1 : 0;
		if (calm <= 20 || (tickCount + getId()) % 20 == 0 && server.noBlockCollision(this, getBoundingBox().move(0, -0.1, 0))) {
			return false; // (or what it stood on is gone)
		}
		if ((tickCount + getId()) % 20 == 0) {
			if (wreck()) {
				wrecked += 20;
				if (wrecked > WRECK_TIME) {
					calm = 0;
				}
			} else if (home == null) {
				alone += 20;
				if (alone > TOW_TIME && !server.hasNearbyAlivePlayer(getX(), getY(), getZ(), 64) && com.projecthero.mod.city.big.BigCities.at(server, blockPosition()) != null) {
					discard();
				}
			}
		}
		return true;
	}

	/** Everything only to be seen. */
	private void show() {
		wheelO = wheel;
		steerO = steer;
		tumbleO = tumble;
		leanO = lean;
		Vec3 d = position().subtract(xo, yo, zo);
		double v = d.dot(nose());
		wheel += (float) (v / 0.42);
		float turn = Mth.wrapDegrees(getYRot() - yRotO);
		steer += (Mth.clamp(getControllingPassenger() instanceof Player p && p.isLocalPlayer() ? -p.xxa * 30 : turn * 8, -30, 30) - steer) * 0.35f;
		boolean air = !isVehicle() && d.lengthSqr() > 0.3 && level().noBlockCollision(this, getBoundingBox().move(0, -0.6, 0));
		if (air) {
			tumble += (float) Math.min(24, d.length() * 16);
		} else if (tumble != 0) { // back onto its wheels the short way
			tumble = Mth.wrapDegrees(tumble) * 0.55f;
			tumbleO = Mth.wrapDegrees(tumbleO);
			if (Math.abs(tumble) < 0.5f) {
				tumble = 0;
			}
		}
		lean += (float) ((Mth.clamp(turn * Math.abs(v) * 1.3, -7, 7) - lean) * 0.25);
		if (wear() > 0.5f && !wreck() && random.nextFloat() < wear() * 0.5f || wreck() && tickCount % 4 == 0) {
			Vec3 f = nose().scale(1.6);
			level().addParticle(wreck() ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.SMOKE, getX() + f.x + random.nextGaussian() * 0.25, getY() + 1.05, getZ() + f.z + random.nextGaussian() * 0.25, 0, 0.04, 0);
		}
		if (isVehicle() && tickCount % 4 == 0) {
			Vec3 b = nose().scale(-kind().half);
			level().addParticle(ParticleTypes.SMOKE, getX() + b.x, getY() + 0.3, getZ() + b.z, 0, 0.01, 0);
		}
	}

	// ---------------------------------------------------------------- driving

	@Override
	public LivingEntity getControllingPassenger() {
		return !wreck() && getFirstPassenger() instanceof Player p ? p : null;
	}

	@Override
	public void travel(Vec3 ignored) {
		if (!isControlledByLocalInstance()) {
			return;
		}
		if (getControllingPassenger() instanceof Player p) {
			drive(p);
		} else {
			roll();
		}
	}

	private void drive(Player p) {
		CarKind k = kind();
		float gas = Mth.clamp(p.zza, -1, 1);
		float wheelTurn = Mth.clamp(p.xxa, -1, 1);
		boolean firm = onGround();
		double top = k.top * (1 - 0.35 * wear()) * (isInWater() ? 0.25 : 1);
		double want = gas > 0 ? top : gas < 0 ? -top * 0.35 : 0;
		double step = gas == 0 ? 0.008 : want * speed < 0 ? 0.045 : k.pull; // (rolling out, braking, pulling away)
		speed += Mth.clamp(want - speed, -step, step) * (firm ? 1 : 0.15);
		double v = Math.abs(speed);
		float lock = wheelTurn * k.turn * (float) (Mth.clamp(v / 0.22, 0, 1) * (1 - 0.35 * Mth.clamp((v - 0.45) / 0.5, 0, 1))) * (firm ? 1 : 0.3f);
		setYRot(getYRot() - (speed < 0 ? -lock : lock));
		Vec3 f = nose();
		if (v > 0.03 && nosed(f.scale(Math.signum(speed)))) {
			bang(v);
			speed = v > 0.25 ? -speed * 0.25 : 0;
		}
		Vec3 m = getDeltaMovement();
		Vec3 flat = new Vec3(m.x, 0, m.z).lerp(f.scale(speed), firm ? 0.5 : 0.05);
		double up = isInWater() ? Math.max(m.y * 0.8, -0.02) + (isUnderWater() ? 0.05 : 0) : m.y - 0.08;
		setDeltaMovement(flat.x, Math.max(up, -2.5), flat.z);
		Vec3 from = position();
		move(MoverType.SELF, getDeltaMovement());
		double went = position().subtract(from).horizontalDistance();
		if (horizontalCollision && v > 0.05 && went < v * 0.5) {
			bang(v);
			speed *= 0.3;
		}
		if (onGround() && getDeltaMovement().y < 0) {
			setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
		}
	}

	/** Its bumpers reach further than its box: is there a wall in front of them, too high to climb? */
	private boolean nosed(Vec3 way) {
		Vec3 side = new Vec3(-way.z, 0, way.x);
		for (double s : new double[] {-0.75, 0, 0.75}) {
			Vec3 at = position().add(way.scale(kind().half + 0.1)).add(side.scale(s));
			for (double h : new double[] {1.25, 1.75}) {
				BlockPos b = BlockPos.containing(at.x, getY() + h, at.z);
				for (AABB a : level().getBlockState(b).getCollisionShape(level(), b).toAabbs()) {
					if (a.move(b).contains(at.x, getY() + h, at.z)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private void bang(double v) {
		if (v < 0.3 || tickCount - scraped < 10) {
			return;
		}
		scraped = tickCount;
		if (level() instanceof ServerLevel s) {
			bumped(s, v);
		} else {
			CityCars.clientBump.accept(this, (float) v);
		}
	}

	/** It ran into something at this speed (the driver's game says so). */
	void bumped(ServerLevel s, double v) {
		s.playSound(null, this, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.5f, 1.2f);
		s.playSound(null, this, SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, 0.9f, 0.6f);
		Vec3 f = nose().scale(kind().half);
		s.sendParticles(ParticleTypes.CRIT, getX() + f.x, getY() + 0.7, getZ() + f.z, 12, 0.5, 0.3, 0.5, 0.2);
		wearOff(s, (float) Math.min(12, v * 9));
	}

	/** On its own: rolls out, falls, flies. */
	private void roll() {
		speed = 0;
		Vec3 m = getDeltaMovement();
		boolean water = isInWater();
		double up = water ? Math.max(m.y * 0.85 - 0.02, -0.12) : isNoGravity() ? m.y : m.y - 0.08;
		double drag = onGround() ? 0.72 : water ? 0.8 : 0.985;
		if (m.length() > FLUNG && !flung && level() instanceof ServerLevel) {
			flung = true;
			struck.clear();
			thrower = null;
			Player by = getLastHurtByMob() instanceof Player q ? q : level().getNearestPlayer(this, 12);
			if (by != null) {
				thrower = by.getUUID();
			}
		}
		setDeltaMovement(m.x * drag, Math.max(up, -3), m.z * drag);
		Vec3 going = getDeltaMovement();
		move(MoverType.SELF, going);
		if (flung && level() instanceof ServerLevel s) {
			fly(s, going);
		}
		if (onGround() && getDeltaMovement().y < 0) {
			setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
		}
	}

	// ---------------------------------------------------------------- thrown

	private void fly(ServerLevel level, Vec3 going) {
		double v = going.length();
		Player by = thrower == null ? null : level.getPlayerByUUID(thrower);
		AABB way = getBoundingBox().inflate(0.5, 0.2, 0.5).expandTowards(going.scale(0.6));
		if (v > 0.4) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, way, e -> e != this && e != by && e.isAlive() && !e.isSpectator() && !struck.contains(e.getId()))) {
				if (by != null && !HeroTargets.canHarm(by, e)) {
					continue;
				}
				struck.add(e.getId());
				e.hurt(by != null ? damageSources().source(CityCars.HIT_BY_CAR, this, by) : damageSources().source(CityCars.HIT_BY_CAR, this), (float) Math.min(30, 8 + v * 9));
				Vec3 push = new Vec3(going.x, 0, going.z).scale(0.8);
				e.setDeltaMovement(push.x, 0.4, push.z);
				e.hurtMarked = true;
				level.playSound(null, this, SoundEvents.IRON_GOLEM_ATTACK, SoundSource.NEUTRAL, 1.2f, 0.6f);
			}
		}
		if (horizontalCollision || verticalCollision) {
			double hit = Math.max(horizontalCollision ? going.horizontalDistance() : 0, verticalCollision ? Math.abs(going.y) : 0);
			if (hit >= CRASH) {
				crash(level, hit);
				flung = false;
				return;
			}
		}
		if (onGround() && v < 0.3) {
			flung = false;
		}
	}

	/** Comes down hard, or into a wall. */
	private void crash(ServerLevel level, double v) {
		level.playSound(null, this, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 1.6f, 0.55f);
		level.playSound(null, this, SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 1.6f, 0.7f);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.8, getZ(), 25, 1, 0.4, 1, 0.04);
		level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 0.8, getZ(), 40, 1, 0.4, 1, 0.5);
		wearOff(level, (float) (STRENGTH * Math.min(1, v * 0.85)));
	}

	private void wearOff(ServerLevel level, float amount) {
		if (wreck()) {
			return;
		}
		float now = Math.min(1, wear() + amount / STRENGTH);
		entityData.set(WEAR, now);
		if (now >= 1) {
			entityData.set(SIREN, false);
			ejectPassengers();
			level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 3, 0.8, 0.4, 0.8, 0);
			level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1, getZ(), 30, 0.9, 0.4, 0.9, 0.05);
			level.playSound(null, this, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1.3f, 1.2f);
		}
	}

	/** Whoever is in the way of a driven car is shoved aside; only monsters and crooks are hurt. */
	private void ram(ServerLevel level) {
		Vec3 d = position().subtract(xo, yo, zo).multiply(1, 0, 1);
		double v = Math.min(1.2, d.length());
		if (v < 0.22 || !(getFirstPassenger() instanceof Player driver)) {
			return;
		}
		Vec3 way = d.normalize();
		AABB front = getBoundingBox().move(way.scale(1.2)).inflate(0.15, 0, 0.15);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, front, e -> e != this && e.isAlive() && !e.isSpectator() && e.getRootVehicle() != this && !(e instanceof CityCarEntity))) {
			Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
			Vec3 aside = to.subtract(way.scale(to.dot(way)));
			aside = aside.lengthSqr() < 0.01 ? new Vec3(-way.z, 0, way.x) : aside.normalize();
			if (e instanceof Enemy && HeroTargets.canHarm(driver, e)) {
				e.hurt(damageSources().source(CityCars.HIT_BY_CAR, this, driver), (float) (3 + v * 11));
			}
			e.setDeltaMovement(aside.scale(0.45).add(way.scale(v * 0.7)).add(0, 0.25, 0));
			e.hurtMarked = true;
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		if (!(level() instanceof ServerLevel server) || amount <= 0 || isRemoved() || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.getEntity() != null && hasPassenger(source.getEntity())) {
			return false;
		}
		if (source.getEntity() instanceof LivingEntity by) {
			setLastHurtByMob(by);
		}
		calm = 0;
		hurtTime = hurtDuration = 10;
		server.broadcastDamageEvent(this, source);
		if (!wreck()) {
			server.playSound(null, this, SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.NEUTRAL, 0.7f, 1.3f);
			wearOff(server, amount);
		}
		return true;
	}

	@Override
	public void remove(RemovalReason reason) {
		if (reason.shouldDestroy() && home != null && level() instanceof ServerLevel server) {
			CarPark.get(server).left(this, home);
			home = null;
		}
		super.remove(reason);
	}

	// ---------------------------------------------------------------- getting in and out

	@Override
	protected InteractionResult mobInteract(Player p, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || p.isSecondaryUseActive() || p.isPassenger() || wreck()) {
			return InteractionResult.PASS;
		}
		if (!(p instanceof ServerPlayer sp)) {
			return InteractionResult.CONSUME;
		}
		if (getPassengers().size() >= kind().seats()) {
			sp.displayClientMessage(Component.translatable("city.projecthero.car.full").withStyle(ChatFormatting.RED), true);
		} else if (!canAddPassenger(sp)) {
			sp.displayClientMessage(Component.translatable("city.projecthero.car.too_big").withStyle(ChatFormatting.RED), true);
		} else if (sp.startRiding(this)) {
			calm = 0;
			if (getFirstPassenger() == sp) {
				hint = 3;
			}
			level().playSound(null, this, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.NEUTRAL, 1, 0.8f);
		}
		return InteractionResult.CONSUME;
	}

	@Override
	protected boolean canAddPassenger(Entity e) {
		return !wreck() && getPassengers().size() < kind().seats() && e instanceof Player && e.getBbHeight() <= 2.4f && e.getBbWidth() <= 1.2f;
	}

	@Override
	protected void removePassenger(Entity e) {
		super.removePassenger(e);
		if (!level().isClientSide()) {
			speed = 0;
			setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2));
			if (!isVehicle()) {
				entityData.set(SIREN, false);
			}
		}
	}

	@Override
	protected void positionRider(Entity e, MoveFunction move) {
		int i = Math.max(0, getPassengers().indexOf(e));
		Vec3 s = kind().seat(i);
		Vec3 f = nose();
		move.accept(e, getX() + f.x * s.z - f.z * s.x, getY() - lag + s.y, getZ() + f.z * s.z + f.x * s.x);
		float turn = Mth.wrapDegrees(getYRot() - yRotO);
		if (!(e instanceof Player p) || p.isLocalPlayer()) { // one's view turns with it
			e.setYRot(e.getYRot() + turn);
			e.setYHeadRot(e.getYHeadRot() + turn);
		}
		e.setYBodyRot(getYRot());
	}

	@Override
	protected void addPassenger(Entity e) {
		super.addPassenger(e);
		if (e instanceof Player) { // looks where the car goes
			e.setYRot(getYRot());
			e.yRotO = getYRot();
			e.setYHeadRot(getYRot());
			e.setXRot(8);
			e.xRotO = 8;
		}
	}

	/** The hunger bar stays. */
	@Override
	public boolean showVehicleHealth() {
		return false;
	}

	@Override
	public void onPassengerTurned(Entity e) {
		e.setYBodyRot(getYRot());
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity e) {
		Vec3 f = nose();
		Vec3 right = new Vec3(-f.z, 0, f.x);
		for (int k = 0; k < 16; k++) {
			double side = (k % 2 == 0 ? -1 : 1) * (1.5 + e.getBbWidth() / 2);
			double fwd = k / 2 % 4 * -0.9;
			Vec3 at = position().add(right.scale(side)).add(f.scale(fwd));
			for (double up : k < 8 ? new double[] {0, 1} : new double[] {-1, 2}) {
				AABB box = e.getDimensions(Pose.STANDING).makeBoundingBox(at.x, Math.floor(getY() + 0.01) + up, at.z);
				if (level().noCollision(e, box) && !level().noBlockCollision(e, box.move(0, -1.05, 0))) {
					return new Vec3(at.x, Math.floor(getY() + 0.01) + up, at.z);
				}
			}
		}
		return new Vec3(getX(), getBoundingBox().maxY + 0.05, getZ());
	}

	/** The horn; on a police car the siren goes on and off with it. */
	void horn(ServerPlayer p) {
		if (getFirstPassenger() != p || wreck()) {
			return;
		}
		if (kind().siren()) {
			entityData.set(SIREN, !siren());
		} else {
			level().playSound(null, this, CityCars.HORN, SoundSource.NEUTRAL, 1.6f, kind() == CarKind.VAN || kind() == CarKind.PICKUP ? 0.82f : kind() == CarKind.SPORTS ? 1.15f : 1);
		}
	}

	// ---------------------------------------------------------------- a thing, not a creature

	@Override
	public EntityDimensions getDefaultDimensions(Pose pose) {
		return getType().getDimensions();
	}

	@Override
	public boolean canBeCollidedWith() {
		return isAlive() && onGround() && !flung && !isNoGravity(); // (not while somebody carries it)
	}

	@Override
	public boolean canCollideWith(Entity e) {
		return !(e instanceof LivingEntity) && super.canCollideWith(e) || e instanceof CityCarEntity && !flung;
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
	protected void pushEntities() {
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean ground, net.minecraft.world.level.block.state.BlockState s, BlockPos p) {
	}

	@Override
	public boolean onClimbable() {
		return false;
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
	public boolean shouldDropExperience() {
		return false;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource s) {
		return SoundEvents.IRON_GOLEM_DAMAGE;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return SoundEvents.IRON_GOLEM_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos p, net.minecraft.world.level.block.state.BlockState s) {
	}

	@Override
	public boolean dampensVibrations() {
		return true;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(1.6, 1.2, 1.6);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.putByte("Kind", entityData.get(KIND));
		t.putByte("Paint", entityData.get(PAINT));
		t.putFloat("Wear", wear());
		t.putInt("Wrecked", wrecked);
		t.putInt("Alone", alone);
		if (home != null) {
			t.putLong("Home", home.asLong());
			t.putFloat("HomeYaw", homeYaw);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		if (t.contains("Kind")) {
			entityData.set(KIND, t.getByte("Kind"));
		}
		entityData.set(PAINT, t.getByte("Paint"));
		entityData.set(WEAR, t.getFloat("Wear"));
		wrecked = t.getInt("Wrecked");
		alone = t.getInt("Alone");
		if (t.contains("Home")) {
			home = BlockPos.of(t.getLong("Home"));
			homeYaw = t.getFloat("HomeYaw");
		}
	}
}
