package com.projecthero.mod.adamwarlock;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * v0.18.2 Adam Warlock's Transmutation (Shift+G), the block half: each block changes one step along a fixed, non-economic table
 * (no ores, no gold from blocks). Never bedrock or anything unbreakable, never a block entity (chests, spawners, signs...), never
 * where he may not build (spawn protection, adventure mode), and only while ability terrain damage is on.
 */
public final class AdamWarlockTransmute {
	private AdamWarlockTransmute() {
	}

	/** What {@code state} becomes, or null when it doesn't change. Public for the tests. */
	public static BlockState result(BlockState state) {
		if (state.hasBlockEntity()) {
			return null;
		}
		FluidState fluid = state.getFluidState();
		if (state.is(Blocks.WATER) && fluid.isSource() && fluid.getType() == Fluids.WATER) {
			return Blocks.ICE.defaultBlockState();
		}
		if (state.is(Blocks.LAVA) && fluid.isSource()) {
			return Blocks.OBSIDIAN.defaultBlockState();
		}
		if (state.is(BlockTags.LEAVES)) {
			return Blocks.MOSS_BLOCK.defaultBlockState();
		}
		Block b = state.getBlock();
		Block to = null;
		if (b == Blocks.COBBLESTONE) {
			to = Blocks.STONE;
		} else if (b == Blocks.STONE) {
			to = Blocks.STONE_BRICKS;
		} else if (b == Blocks.COBBLED_DEEPSLATE) {
			to = Blocks.DEEPSLATE;
		} else if (b == Blocks.DEEPSLATE) {
			to = Blocks.DEEPSLATE_BRICKS;
		} else if (b == Blocks.DIRT || b == Blocks.GRASS_BLOCK || b == Blocks.PODZOL || b == Blocks.MYCELIUM || b == Blocks.COARSE_DIRT
				|| b == Blocks.ROOTED_DIRT) {
			to = Blocks.SAND;
		} else if (b == Blocks.SAND || b == Blocks.RED_SAND) {
			to = Blocks.GLASS;
		} else if (b == Blocks.GRAVEL) {
			to = Blocks.CLAY;
		} else if (b == Blocks.NETHERRACK) {
			to = Blocks.MAGMA_BLOCK;
		} else if (b == Blocks.ICE) {
			to = Blocks.PACKED_ICE;
		} else if (b == Blocks.PACKED_ICE) {
			to = Blocks.BLUE_ICE;
		}
		return to == null ? null : to.defaultBlockState();
	}

	/** He may change the block at {@code pos}. */
	public static boolean mayChange(ServerPlayer player, Level level, BlockPos pos, BlockState state) {
		if (state.hasBlockEntity() || state.is(Blocks.BEDROCK) || (state.getDestroySpeed(level, pos) < 0f && state.getFluidState().isEmpty())) {
			return false;
		}
		return player.mayBuild() && level.mayInteract(player, pos) && level.getWorldBorder().isWithinBounds(pos);
	}

	/** Every block within {@link AdamWarlockConfig#TRANSMUTE_RADIUS} of {@code centre} takes one step. Returns how many changed. */
	public static int transmuteAround(ServerPlayer player, BlockPos centre) {
		if (!com.projecthero.mod.hero.power.AbilityHelpers.canGrief()) {
			return 0;
		}
		Level level = player.level();
		int r = AdamWarlockConfig.TRANSMUTE_RADIUS;
		int n = 0;
		for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-r, -r, -r), centre.offset(r, r, r))) {
			BlockState state = level.getBlockState(pos);
			BlockState to = result(state);
			if (to == null || !mayChange(player, level, pos, state)) {
				continue;
			}
			if (level.setBlock(pos.immutable(), to, Block.UPDATE_ALL)) {
				n++;
			}
		}
		return n;
	}
}
