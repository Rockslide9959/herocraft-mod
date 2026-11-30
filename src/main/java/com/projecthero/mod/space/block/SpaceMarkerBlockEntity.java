package com.projecthero.mod.space.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** v0.17.7 space travel, phase 2: the {@link SpaceMarkerBlock}'s once-a-second player check. */
public final class SpaceMarkerBlockEntity extends BlockEntity {
	public SpaceMarkerBlockEntity(BlockPos pos, BlockState state) {
		super(SpaceBlockEntities.MARKER, pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, SpaceMarkerBlockEntity be) {
		if (level instanceof ServerLevel sl && Math.floorMod(level.getGameTime() + pos.hashCode(), 20L) == 0) {
			SpaceMarkerBlock.fire(sl, pos, state);
		}
	}
}
