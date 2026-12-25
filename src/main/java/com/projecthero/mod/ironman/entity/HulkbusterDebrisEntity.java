package com.projecthero.mod.ironman.entity;

import com.projecthero.mod.ironman.HulkbusterParts;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.17.7 (user-approved Hulkbuster moveset): an ejected Hulkbuster part -- it blows off the suit with a clank and smoke,
 * tumbles, lands, lies smoking and fades away after {@link #LIFE_TICKS}. Never an item, never saved, no collision with
 * entities. Drawn by the client as the Hulkbuster body's own bones of that part ({@code HulkbusterDebrisRenderer}).
 */
public class HulkbusterDebrisEntity extends Entity implements GeoEntity {
	private static final EntityDataAccessor<Byte> PART = SynchedEntityData.defineId(HulkbusterDebrisEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Float> SPIN = SynchedEntityData.defineId(HulkbusterDebrisEntity.class, EntityDataSerializers.FLOAT);
	/** How long a piece lies before it is gone, and the fade at the end. */
	public static final int LIFE_TICKS = 30 * 20;
	public static final int FADE_TICKS = 40;
	/** The blast-off speed (blocks / tick) out from the body and up. */
	public static final double BLAST_OUT = 0.3, BLAST_UP = 0.32;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	/** Tumble angle (degrees) and its speed; settles once on the ground. Client-side look only. */
	public float tumble, tumbleO;
	private float tumbleSpeed;

	public HulkbusterDebrisEntity(EntityType<? extends HulkbusterDebrisEntity> type, Level level) {
		super(type, level);
	}

	/** Blow part {@code part} off {@code owner}'s suit from {@code at}. */
	public static HulkbusterDebrisEntity spawn(ServerPlayer owner, int part, Vec3 at) {
		ServerLevel level = owner.serverLevel();
		HulkbusterDebrisEntity d = new HulkbusterDebrisEntity(IronManEntityTypes.HULKBUSTER_DEBRIS, level);
		d.entityData.set(PART, (byte) part);
		d.entityData.set(SPIN, (owner.getRandom().nextFloat() - 0.5f) * 50f);
		Vec3 out = at.subtract(owner.position()).multiply(1, 0, 1);
		if (out.lengthSqr() < 0.04) {
			out = owner.getLookAngle().multiply(-1, 0, -1); // the head / chest fly off backwards
		}
		out = out.normalize();
		// v0.18.11 (approved from the film sheet): what is left of an arm / leg just lets go and drops beside him
		boolean drops = com.projecthero.mod.ironman.HulkbusterCallSchedule.limb(part);
		if (drops) {
			d.entityData.set(SPIN, (owner.getRandom().nextFloat() - 0.5f) * 14f);
		}
		d.moveTo(at.x, at.y - 0.3, at.z, owner.getYRot(), 0f);
		d.setDeltaMovement(out.scale(drops ? com.projecthero.mod.ironman.HulkbusterCallSchedule.arm(part) ? 0.14 : 0.45 : BLAST_OUT).add(0, drops ? 0.02 : BLAST_UP, 0));
		level.addFreshEntity(d);
		return d;
	}

	public int part() {
		return Math.floorMod(entityData.get(PART), HulkbusterParts.COUNT);
	}

	/** 1 while it lies there, falling to 0 over the last {@link #FADE_TICKS}. */
	public float alpha(float partial) {
		float left = LIFE_TICKS - (tickCount + partial);
		return Math.max(0f, Math.min(1f, left / FADE_TICKS));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(PART, (byte) 0);
		builder.define(SPIN, 20f);
	}

	@Override
	public void tick() {
		super.tick();
		tumbleO = tumble;
		if (tickCount == 1) {
			tumbleSpeed = entityData.get(SPIN);
		}
		Vec3 v = getDeltaMovement();
		if (!isNoGravity()) {
			v = v.add(0, -0.06, 0);
		}
		setDeltaMovement(v); // gravity into the velocity (it used to be lost, so the parts kept rising)
		move(MoverType.SELF, v);
		boolean ground = onGround();
		v = getDeltaMovement().scale(ground ? 0.55 : 0.98);
		setDeltaMovement(ground ? new Vec3(v.x, 0, v.z) : v);
		if (ground) {
			tumbleSpeed *= 0.6f;
			// rolls onto a flat side; v0.18.11: an arm or leg topples over, it never stands up like a post
			float flat = com.projecthero.mod.ironman.HulkbusterCallSchedule.limb(part()) ? 90f + Math.round((tumble - 90f) / 180f) * 180f : Math.round(tumble / 90f) * 90f;
			tumble += (flat - tumble) * 0.22f;
		} else {
			tumble += tumbleSpeed;
		}
		Level level = level();
		if (level.isClientSide()) {
			if (tickCount % 3 == 0 && tickCount < LIFE_TICKS - FADE_TICKS) {
				level.addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.3, getZ(), 0, 0.03, 0);
			}
			if (tickCount < 60 && random.nextInt(4) == 0) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.3, getZ(), (random.nextFloat() - 0.5f) * 0.2, 0.1,
						(random.nextFloat() - 0.5f) * 0.2);
			}
			return;
		}
		if (ground && !landed) {
			landed = true;
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.6f, 0.6f);
			((ServerLevel) level).sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.2, getZ(), 3, 0.2, 0.05, 0.2, 0.01);
		}
		if (tickCount >= LIFE_TICKS) {
			discard();
		}
	}

	private boolean landed;

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}
}
