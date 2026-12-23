package com.projecthero.mod.antman.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.antman.AntManCrafting;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11: the Pym Workbench, Hank Pym's lab table. Right-click it to make Hank Pym's Ant-Man suit from what you carry, or, holding
 * Hank's suit, to upgrade it into Scott Lang's ({@link AntManCrafting}); it says what is missing.
 */
public class PymWorkbenchBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<PymWorkbenchBlock> CODEC = simpleCodec(PymWorkbenchBlock::new);
	private static final VoxelShape SHAPE = Shapes.or(box(0, 12, 0, 16, 15, 16), box(1, 0, 1, 3, 12, 3), box(13, 0, 1, 15, 12, 3),
			box(1, 0, 13, 3, 12, 15), box(13, 0, 13, 15, 12, 15));

	public PymWorkbenchBlock(Properties properties) {
		super(properties);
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
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide && player instanceof ServerPlayer sp) {
			AntManCrafting.use(sp, pos);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
		// every item goes through the bench (holding Hank's suit upgrades it; anything else crafts or lists what's missing)
		if (hand != net.minecraft.world.InteractionHand.MAIN_HAND) {
			return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (!level.isClientSide && player instanceof ServerPlayer sp) {
			AntManCrafting.use(sp, pos);
		}
		return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
	}
}
