package com.projecthero.mod.gambit.entity;

import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.gambit.GambitConfig;
import com.projecthero.mod.gambit.GambitMoves;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the pulsing glow on a block Gambit charged. When the fuse is up the block goes off, unless it has changed since. */
public class ChargedBlockEntity extends Entity {
	private ServerPlayer owner;
	private BlockPos block;
	private BlockState was;

	public ChargedBlockEntity(EntityType<?> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public ChargedBlockEntity(ServerPlayer owner, BlockPos block) {
		this(GambitEntities.BLOCK, owner.level());
		this.owner = owner;
		this.block = block;
		this.was = owner.level().getBlockState(block);
		setPos(Vec3.atBottomCenterOf(block));
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (owner == null || owner.isRemoved() || owner.level() != level || level.getBlockState(block) != was) {
			discard();
			return;
		}
		Vec3 c = Vec3.atCenterOf(block);
		int left = GambitConfig.BLOCK_FUSE - tickCount;
		if (left <= 0) {
			discard();
			GambitMoves.blockGoesOff(owner, block, was);
		} else if (tickCount % Math.max(2, left / 4) == 0) {
			Gambit.sound(level, c, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 2.0f - left / (float) GambitConfig.BLOCK_FUSE);
			level.sendParticles(Gambit.dust(Gambit.PINK, 1.0f), c.x, c.y, c.z, 5, 0.5, 0.5, 0.5, 0);
		}
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
