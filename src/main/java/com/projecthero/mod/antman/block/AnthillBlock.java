package com.projecthero.mod.antman.block;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.antman.AntManItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11: the Anthill, the cone of packed earth on top of a mound ({@code AnthillFeature}). Its block entity keeps wild ants
 * around it, keeps the ones resting inside, and fills its saturation bar with the food they carry in; a full bar grows a Red Shrink or
 * Blue Grow Mushroom nearby. It drops itself, so a colony can be moved.
 */
public class AnthillBlock extends BaseEntityBlock {
	public static final MapCodec<AnthillBlock> CODEC = simpleCodec(AnthillBlock::new);
	private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 4, 15), box(3, 4, 3, 13, 8, 13), box(5, 8, 5, 11, 11, 11));

	public AnthillBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AnthillBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, AntManItems.ANTHILL_BE, AnthillBlockEntity::serverTick);
	}

	/** Round 10: break the anthill and the ants inside come out angry at you, like bees from a broken hive. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof AnthillBlockEntity be) {
			be.releaseAll(player);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** Any other way it goes (explosions, pistons, giants): the ants inside still come out. */
	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof AnthillBlockEntity be) {
			be.releaseAll(null);
		}
		super.onRemove(state, level, pos, newState, moved);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(6) == 0) {
			level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()),
					pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.3, pos.getY() + 0.7, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.3, 0, 0, 0);
		}
	}
}
