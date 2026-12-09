package com.projecthero.mod.crime;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** v0.18.2: the Village Watch Post block (see {@link WatchPosts}). A post with a sign board and a lantern on top. */
public class WatchPostBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<WatchPostBlock> CODEC = simpleCodec(WatchPostBlock::new);

	private static final VoxelShape SHAPE = Shapes.or(
			Block.box(2, 0, 2, 14, 2, 14), // iron foot
			Block.box(6, 2, 6, 10, 8, 10), // post
			Block.box(5, 8, 5, 11, 16, 11)); // lantern

	public WatchPostBlock(Properties properties) {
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
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		// the sign board faces whoever placed it
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level instanceof ServerLevel server && placer instanceof ServerPlayer player) {
			Optional<BlockPos> bell = WatchPosts.bellFor(server, pos);
			if (bell.isPresent()) {
				player.displayClientMessage(Component.translatable("block.projecthero.village_watch_post.placed",
						CrimeVillages.nameFor(bell.get())).withStyle(ChatFormatting.GREEN), true);
			} else {
				player.displayClientMessage(Component.translatable("block.projecthero.village_watch_post.no_village", WatchPosts.RADIUS)
						.withStyle(ChatFormatting.YELLOW), true);
			}
		}
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		// the POI is still registered at this point (it goes after onRemove), so don't count this post
		if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
			WatchPosts.bellFor(server, pos).ifPresent(bell -> {
				if (!WatchPosts.watched(server, bell, pos)) {
					Component msg = Component.translatable("block.projecthero.village_watch_post.removed", CrimeVillages.nameFor(bell))
							.withStyle(ChatFormatting.YELLOW);
					for (ServerPlayer p : server.players()) {
						if (p.blockPosition().closerThan(pos, 16)) {
							p.displayClientMessage(msg, true);
						}
					}
				}
			});
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}
}
