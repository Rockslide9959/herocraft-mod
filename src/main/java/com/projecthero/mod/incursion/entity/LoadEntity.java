package com.projecthero.mod.incursion.entity;

import java.util.UUID;

import com.projecthero.mod.incursion.battleworld.BattleworldItems;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: something that is carried in Battleworld and is never an item, so it can't be put away or copied: a land's power source
 * ({@link #kind} 0 to 3) or a crate of supplies ({@link #CRATE}). It floats behind whoever carries it, or lies there and waits. Never saved.
 */
public class LoadEntity extends Entity {
	public static final int CRATE = 4;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(LoadEntity.class, EntityDataSerializers.INT);
	/** The entity id of the one who carries it, or -1. */
	private static final EntityDataAccessor<Integer> CARRIER = SynchedEntityData.defineId(LoadEntity.class, EntityDataSerializers.INT);
	public UUID carrier;
	/** Ticks it has been lying there. */
	public int lies;
	/** Which place behind the carrier. */
	public int place;

	public LoadEntity(EntityType<? extends LoadEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public static LoadEntity create(ServerLevel level, Vec3 at, int kind, ServerPlayer carrier, int place) {
		LoadEntity e = BattleworldItems.LOAD.create(level);
		if (e == null) {
			return null;
		}
		e.entityData.set(KIND, kind);
		e.place = place;
		e.moveTo(at.x, at.y, at.z, 0, 0);
		if (carrier != null) {
			e.take(carrier);
		}
		level.addFreshEntity(e);
		return e;
	}

	public int kind() {
		return entityData.get(KIND);
	}

	public int carrierId() {
		return entityData.get(CARRIER);
	}

	public void take(ServerPlayer p) {
		carrier = p.getUUID();
		entityData.set(CARRIER, p.getId());
		lies = 0;
	}

	public void drop() {
		carrier = null;
		entityData.set(CARRIER, -1);
		lies = 0;
	}

	/** Where it floats, seen from {@code at} with {@code yaw}. */
	public static Vec3 behind(Vec3 at, float yaw, int place, int kind) {
		double side = kind == CRATE ? 0 : (place - 1) * 0.62;
		Vec3 f = Vec3.directionFromRotation(0, yaw);
		return at.add(f.scale(-0.65)).add(new Vec3(-f.z, 0, f.x).scale(side)).add(0, kind == CRATE ? 0.75 : 1.75 - Math.abs(side) * 0.3, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel level) {
			if (carrier != null && level.getPlayerByUUID(carrier) instanceof ServerPlayer p) {
				Vec3 at = behind(p.position(), p.yBodyRot, place, kind());
				setPos(at.x, at.y, at.z);
			} else {
				lies++;
			}
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, 0).define(CARRIER, -1);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean canChangeDimensions(Level from, Level to) {
		return false;
	}
}
