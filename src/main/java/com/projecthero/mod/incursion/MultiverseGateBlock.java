package com.projecthero.mod.incursion;

import java.util.List;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11: the <b>Multiverse Gate</b>. Faces away from whoever puts it down and opens its portal nine blocks that way. The first press
 * warns, the second starts the Incursion ({@link Incursion#press}). While {@link #ACTIVE} (the opening scene) it can't be broken and its
 * turning ring is drawn by the scene.
 */
public final class MultiverseGateBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<MultiverseGateBlock> CODEC = simpleCodec(MultiverseGateBlock::new);
	public static final BooleanProperty ACTIVE = BlockStateProperties.LIT;
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);

	public MultiverseGateBlock(BlockBehaviour.Properties properties) {
		super(properties.pushReaction(PushReaction.BLOCK));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, ACTIVE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext c) {
		return defaultBlockState().setValue(FACING, c.getHorizontalDirection());
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return SHAPE;
	}

	/** The scene's camera looks over it. */
	@Override
	protected VoxelShape getVisualShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return net.minecraft.world.phys.shapes.Shapes.empty();
	}

	@Override
	protected float getDestroyProgress(BlockState s, Player p, BlockGetter l, BlockPos pos) {
		return s.getValue(ACTIVE) ? 0 : super.getDestroyProgress(s, p, l, pos);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer p) {
			Incursion.press(p, pos, s);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
		if (!s.getValue(ACTIVE) && r.nextInt(6) == 0) {
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + r.nextDouble(), pos.getY() + 0.7 + r.nextDouble() * 0.6, pos.getZ() + r.nextDouble(), 0, 0.02, 0);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("block.projecthero.multiverse_gate.hint").withStyle(ChatFormatting.YELLOW));
		tooltip.add(Component.translatable("block.projecthero.multiverse_gate.hint2").withStyle(ChatFormatting.GRAY));
	}
}
