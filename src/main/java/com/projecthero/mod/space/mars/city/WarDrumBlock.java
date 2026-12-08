package com.projecthero.mod.space.mars.city;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v0.18.2: a drum of the games. Hit it (right-click) and it booms. */
public class WarDrumBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

	public WarDrumBlock(Properties p) {
		super(p);
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		boom(level, player, pos, 0.55f + level.random.nextFloat() * 0.08f);
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	public static void boom(Level level, Player by, BlockPos pos, float pitch) {
		level.playSound(by, pos, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS, 2.5f, pitch);
	}
}
