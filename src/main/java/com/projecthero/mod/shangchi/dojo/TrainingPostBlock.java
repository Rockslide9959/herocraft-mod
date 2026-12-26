package com.projecthero.mod.shangchi.dojo;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11 Shang-Chi: the wooden post of the martial artist's yard, with three arms. {@link #LIT} is only ever shown to the one who is having
 * the lesson of the posts ({@link FocusLesson}): in the world it is never lit.
 */
public class TrainingPostBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<TrainingPostBlock> CODEC = simpleCodec(TrainingPostBlock::new);
	public static final BooleanProperty LIT = BooleanProperty.create("lit");
	private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 16, 12);
	public static final TrainingPostBlock BLOCK = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("training_post"), new TrainingPostBlock(
			BlockBehaviour.Properties.of().strength(2, 3).sound(SoundType.WOOD).noOcclusion().ignitedByLava().lightLevel(s -> s.getValue(LIT) ? 11 : 0)));

	public TrainingPostBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH).setValue(LIT, false));
	}

	static void initialize() {
	}

	@Override
	protected MapCodec<TrainingPostBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext c) {
		return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return SHAPE;
	}
}
