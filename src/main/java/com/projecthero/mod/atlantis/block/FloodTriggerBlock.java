package com.projecthero.mod.atlantis.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7: a <b>Pressure Tile</b> in a flooding chamber's floor -- a slightly paler square of prismarine. A survival player
 * walking on it (not sneaking: careful feet don't press it) springs the nearest {@link FloodSluiceBlockEntity} whose room
 * holds the tile. Unbreakable.
 */
public class FloodTriggerBlock extends Block {
	public static final MapCodec<FloodTriggerBlock> CODEC = simpleCodec(FloodTriggerBlock::new);
	public static final int SEARCH = 8;

	public FloodTriggerBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (level instanceof ServerLevel server && entity instanceof Player p && !p.isCreative() && !p.isSpectator() && !p.isSteppingCarefully()
				&& Math.floorMod(server.getGameTime() + pos.asLong(), 5L) == 0) { // stepOn runs every tick: look for the sluice 4 times a second

			spring(server, pos);
		}
		super.stepOn(level, pos, state, entity);
	}

	/** Springs the sluice whose room holds the tile at {@code pos} (the room is above the tile). Returns whether one started. */
	public static boolean spring(ServerLevel level, BlockPos pos) {
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-SEARCH, -2, -SEARCH), pos.offset(SEARCH, SEARCH, SEARCH))) {
			if (level.getBlockEntity(p) instanceof FloodSluiceBlockEntity s && s.contains(pos.above())) {
				return s.trigger(level);
			}
		}
		return false;
	}
}
