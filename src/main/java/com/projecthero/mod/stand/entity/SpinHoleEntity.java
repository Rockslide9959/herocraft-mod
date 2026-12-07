package com.projecthero.mod.stand.entity;

import java.util.UUID;

import com.projecthero.mod.stand.TuskMoves;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * v0.18.2: Tusk Act 2's hole -- where a Golden Rectangle nail struck, a spinning hole opens and crawls after the nearest enemy (or,
 * after Hole Hunt, the one its owner picked), cutting what it touches. A Stand effect: drawn only for Stand users. No physics; the
 * server moves it ({@link TuskMoves#tickHole}). Not saved.
 */
public class SpinHoleEntity extends Entity {
	public UUID owner;
	/** Hole Hunt: this entity id is the target and it moves twice as fast until {@link #huntUntil}. */
	public int huntTarget = -1;
	public long huntUntil;
	public long nextCut;

	public SpinHoleEntity(EntityType<? extends SpinHoleEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			return;
		}
		ServerPlayer p = owner == null || level().getServer() == null ? null : level().getServer().getPlayerList().getPlayer(owner);
		if (p == null || p.level() != level() || tickCount > TuskMoves.HOLE_LIFE) {
			discard();
			return;
		}
		TuskMoves.tickHole(p, this);
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
