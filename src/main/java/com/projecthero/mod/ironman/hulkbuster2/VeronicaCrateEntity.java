package com.projecthero.mod.ironman.hulkbuster2;

import com.projecthero.mod.ironman.entity.IronManEntityTypes;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2, Veronica Drop: the steel crate itself. Only a picture: the move does the damage. It never moves (its height is drawn
 * off its age), it is never saved, and it is gone after {@link #LIFE} ticks: down, stands in its crater, burns off again.
 */
public class VeronicaCrateEntity extends Entity {
	/** From the sky to the ground, standing there, and away. */
	public static final int FALL = 12, STAND = 26, LIFT = 22, LIFE = FALL + STAND + LIFT;
	public static final float HEIGHT = 44f;

	public VeronicaCrateEntity(EntityType<? extends VeronicaCrateEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** It hits {@code spot} {@link #FALL} ticks from now. */
	public static void drop(ServerLevel level, Vec3 spot, float yaw) {
		VeronicaCrateEntity c = new VeronicaCrateEntity(IronManEntityTypes.VERONICA_CRATE, level);
		c.moveTo(spot.x, spot.y, spot.z, yaw, 0f);
		level.addFreshEntity(c);
	}

	/** How high over its spot it is, {@code age} ticks in. */
	public static float height(float age) {
		if (age < FALL) {
			float u = Mth.clamp(age / FALL, 0f, 1f);
			return HEIGHT * (1f - u * (0.55f + 0.45f * u));
		}
		float up = Mth.clamp((age - FALL - STAND) / LIFT, 0f, 1f);
		return HEIGHT * up * up;
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && tickCount > LIFE) {
			discard();
		}
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128 * 128;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
