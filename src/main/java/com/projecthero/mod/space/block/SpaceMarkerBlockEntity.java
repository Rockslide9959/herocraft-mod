package com.projecthero.mod.space.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.17.7 space travel, phase 2: the {@link SpaceMarkerBlock}'s once-a-second player check.
 * <p>
 * v0.18.5: also keeps a free-form {@link #data()} tag for a re-arming kind's hook (which Colossus is out, the guard crew, timers, the
 * chamber's blocks), saved with the block.
 */
public final class SpaceMarkerBlockEntity extends BlockEntity {
	private CompoundTag data = new CompoundTag();

	public SpaceMarkerBlockEntity(BlockPos pos, BlockState state) {
		super(SpaceBlockEntities.MARKER, pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, SpaceMarkerBlockEntity be) {
		if (level instanceof ServerLevel sl && Math.floorMod(level.getGameTime() + pos.hashCode(), 20L) == 0) {
			SpaceMarkerBlock.second(sl, pos, state, be);
		}
	}

	/** The hook's own state. Call {@link #setChanged()} after changing it. */
	public CompoundTag data() {
		return data;
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
		super.loadAdditional(tag, lookup);
		data = tag.getCompound("MarkerData").copy();
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
		super.saveAdditional(tag, lookup);
		if (!data.isEmpty()) {
			tag.put("MarkerData", data.copy());
		}
	}
}
