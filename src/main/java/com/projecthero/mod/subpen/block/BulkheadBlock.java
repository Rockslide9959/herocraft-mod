package com.projecthero.mod.subpen.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: a <b>pressure bulkhead</b> -- the command bunker's door. Unbreakable; it swings open (all of it turns to air)
 * when the pen pump has drained the pen ({@link SubPenPumps#openBulkheads}). Right-click says so.
 */
public class BulkheadBlock extends Block {
	public static final MapCodec<BulkheadBlock> CODEC = simpleCodec(BulkheadBlock::new);

	public BulkheadBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel) {
			player.displayClientMessage(Component.translatable("block.projecthero.sub_pen_bulkhead.locked").withStyle(ChatFormatting.GOLD), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}
}
