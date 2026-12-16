package com.projecthero.mod.kree.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.kree.KreeShip;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: a <b>sealed Kree strongbox</b> in the warship's nose. Unbreakable; when the commander falls
 * ({@link KreeShip#commanderDefeated}) each one opens into a Tier 4 Hero Vault (per-player loot) with the same facing. Used
 * while no commander is within reach (Peaceful, a command) it opens anyway, so the ship can never get stuck.
 */
public class KreeVaultSealBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<KreeVaultSealBlock> CODEC = simpleCodec(KreeVaultSealBlock::new);

	public KreeVaultSealBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			KreeShip.pokeSeal(server, pos, player);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}
}
