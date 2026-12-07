package com.projecthero.mod.spin.quest.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: Gyro's own horse in the Steel Ball Run. It has no mind: {@link #drive} gives it a point and a speed, and it gallops there over
 * real ground, steering round cacti, water and walls and hopping what it bumps into. Not saved, can't be hurt, ridden, fed or looted.
 */
public class GyroHorseEntity extends Horse {
	private Vec3 goal;
	private double pace;
	private double speed;
	private double bias;

	public GyroHorseEntity(EntityType<? extends GyroHorseEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	/** Gyro in the saddle at {@code at}. Null if the world refused them. */
	public static GyroHorseEntity spawn(ServerLevel level, Vec3 at, float yaw) {
		GyroHorseEntity horse = new GyroHorseEntity(QuestEntities.GYRO_HORSE, level);
		horse.moveTo(at.x, at.y, at.z, yaw, 0f);
		horse.yBodyRot = horse.yHeadRot = yaw;
		horse.setVariant(Variant.DARK_BROWN);
		horse.setTamed(true);
		horse.equipSaddle(new ItemStack(Items.SADDLE), null);
		GyroEntity gyro = new GyroEntity(QuestEntities.GYRO, level);
		gyro.moveTo(at.x, at.y, at.z, yaw, 0f);
		gyro.startRiding(horse, true);
		return level.tryAddFreshEntityWithPassengers(horse) ? horse : null;
	}

	/** Gone, with a puff of dust. */
	public void vanish() {
		if (level() instanceof ServerLevel sl && !isRemoved()) {
			sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.8, getZ(), 24, 0.7, 0.6, 0.7, 0.02);
		}
		getPassengers().forEach(Entity::discard);
		discard();
	}

	/** Gallop toward {@code goal} at {@code pace} blocks a tick (null: stand). Call every tick. */
	public void drive(Vec3 goal, double pace) {
		this.goal = goal;
		this.pace = pace;
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public void travel(Vec3 input) {
		if (level().isClientSide()) {
			super.travel(input);
			return;
		}
		double vy = isInWater() ? 0.12 : (getDeltaMovement().y - 0.08) * 0.98;
		Vec3 flat = goal == null ? Vec3.ZERO : goal.subtract(position()).multiply(1, 0, 1);
		double left = flat.length();
		double want = goal == null || left < 0.4 ? 0 : Math.min(pace, left);
		speed = want > speed ? Math.min(want, speed + 0.03) : Math.max(want, speed - 0.06);
		Vec3 dir = Vec3.ZERO;
		if (speed > 0.001 && left > 0.4) {
			dir = steer(flat.normalize());
			float yaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
			setYRot(Mth.approachDegrees(getYRot(), yaw, 14f));
		}
		yBodyRot = yHeadRot = getYRot();
		setDeltaMovement(dir.x * speed, vy, dir.z * speed);
		move(MoverType.SELF, getDeltaMovement());
		if (horizontalCollision && onGround() && speed > 0.05) {
			setDeltaMovement(getDeltaMovement().x, 0.62, getDeltaMovement().z);
		} else if (onGround()) {
			setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
		}
		resetFallDistance();
		calculateEntityAnimation(false);
	}

	/** Straight on if it's clear, else the nearest clear heading (it keeps to the side it picked). */
	private Vec3 steer(Vec3 dir) {
		for (double turn : new double[] { 0, 0.45, -0.45, 0.9, -0.9, 1.4, -1.4 }) {
			double t = bias < 0 ? -turn : turn;
			Vec3 d = dir.yRot((float) t);
			if (clear(position().add(d.scale(1.8))) && clear(position().add(d.scale(3.4)))) {
				bias = t == 0 ? bias : t;
				return d;
			}
		}
		return dir;
	}

	private boolean clear(Vec3 at) {
		BlockPos p = BlockPos.containing(at);
		if (!level().hasChunkAt(p)) {
			return true;
		}
		BlockPos top = level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
		if (top.getY() - getY() > 1.6 && !level().noCollision(this, getBoundingBox().move(at.subtract(position())).move(0, 1.05, 0))) {
			return false;
		}
		for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 1, 1))) {
			if (level().getBlockState(q).is(Blocks.CACTUS)) {
				return false;
			}
		}
		return level().getFluidState(p.below()).isEmpty() && level().getFluidState(p).isEmpty();
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return null;
	}

	@Override
	protected boolean canAddPassenger(Entity e) {
		return e instanceof GyroEntity && getPassengers().isEmpty();
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		return InteractionResult.PASS;
	}

	@Override
	public void openCustomInventoryScreen(Player player) {
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity e) {
	}

	@Override
	protected boolean shouldDropLoot() {
		return false;
	}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
	}
}
