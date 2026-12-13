package com.projecthero.mod.saiyan.trial;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: <b>Vegeta</b>, who stops a Saiyan Blood drinker and makes them prove themselves ({@link VegetaTrial}). A regular figure, so
 * the plain slim player model in the user's PlanetMinecraft skin with the Vegeta hair on his head (client {@code VegetaRenderer}),
 * Base form only. No AI of his own: the trial places, turns and dashes him. He never attacks, can't be pushed, never loses health
 * (only the trial player's hits are counted, by the trial) and is never saved; one left without a trial (a reload) is removed at once.
 * {@code /kill} and the void still take him away, which fails the trial.
 */
public class VegetaEntity extends PathfinderMob {
	/** Arm poses (client {@code VegetaModel}): arms crossed, the wrist grab, the bottle held up, the toss, the speed blitz. */
	public static final int POSE_CROSSED = 0, POSE_GRAB = 1, POSE_HOLD = 2, POSE_TOSS = 3, POSE_BLITZ = 4;
	private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(VegetaEntity.class, EntityDataSerializers.INT);

	public VegetaEntity(EntityType<? extends VegetaEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
		setPersistenceRequired();
		setCustomName(Component.translatable("entity.projecthero.vegeta"));
		for (EquipmentSlot s : EquipmentSlot.values()) {
			setDropChance(s, 0f);
		}
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 100.0).add(Attributes.MOVEMENT_SPEED, 0.3);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(POSE, POSE_CROSSED);
	}

	public int armPose() {
		return entityData.get(POSE);
	}

	public void setArmPose(int pose) {
		entityData.set(POSE, pose);
	}

	/** Puts him at {@code at} facing the point {@code look}. */
	public void place(Vec3 at, Vec3 look) {
		setPos(at.x, at.y, at.z);
		face(look);
	}

	public void face(Vec3 look) {
		if (look == null) {
			return;
		}
		double dx = look.x - getX(), dz = look.z - getZ();
		if (dx * dx + dz * dz < 1.0e-4) {
			return;
		}
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
		double dy = look.y - getEyeY();
		setXRot((float) Math.max(-30, Math.min(30, -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))))));
	}

	@Override
	public void travel(Vec3 input) {
		// moved only by the trial; no walking animation (a dash is a glide)
	}

	/**
	 * v0.18.7 (user: "vegetas legs keep moving as if hes running"): a landed hit's damage event (the red flash) makes vanilla kick the
	 * walk cycle ({@code walkAnimation.setSpeed(1.5f)}), which only ever decays in {@link #travel} -- and he has no travel, so his legs
	 * stayed in a stride for the rest of the trial and its scenes. Keep the flash, drop the kick.
	 */
	@Override
	public void handleDamageEvent(DamageSource source) {
		super.handleDamageEvent(source);
		walkAnimation.setSpeed(0f);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide() || isRemoved()) {
			return false;
		}
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
			VegetaTrial.vegetaGone(this);
			discard();
			return false;
		}
		VegetaTrial.onHit(this, source, amount);
		return false; // never real damage, never knockback; the trial counts the trial player's hits itself
	}

	@Override
	public void setHealth(float health) {
		super.setHealth(Math.max(health, (float) getAttributeBaseValueSafe()));
	}

	private double getAttributeBaseValueSafe() {
		return getAttributes() == null || getAttribute(Attributes.MAX_HEALTH) == null ? 1.0 : getMaxHealth();
	}

	/** Client only: where he was the last {@link #TRAIL} ticks ({x, y, z, body yaw}), newest at {@link #trailHead}; the afterimages. */
	public static final int TRAIL = 8;
	public final double[][] trail = new double[TRAIL][4];
	public int trailHead = -1;
	/** Client only: the arm angles drawn last frame (eased toward the pose), and when. */
	public float[] arms;
	public long armsAt;

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel && !VegetaTrial.owns(this)) {
			discard(); // left over from a trial that ended (or a world loaded from disk)
		}
		if (level().isClientSide()) {
			trailHead = (trailHead + 1) % TRAIL;
			double[] s = trail[trailHead];
			s[0] = getX();
			s[1] = getY();
			s[2] = getZ();
			s[3] = yBodyRot;
			if (tickCount < TRAIL) {
				for (double[] o : trail) {
					System.arraycopy(s, 0, o, 0, 4); // a fresh one leaves no trail from the world origin
				}
			}
		}
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(net.minecraft.world.entity.Entity entity) {
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean shouldShowName() {
		return false;
	}

	@Override
	protected boolean shouldDropLoot() {
		return false;
	}
}
