package com.projecthero.mod.shangchi.temple;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11 Shang-Chi: a place in the Temple Master's court that he has changed for the length of a fight: a hole where the floor was, or
 * ({@link #RISEN}) a stone that stands where there was air. It remembers what was there and puts it back <b>by itself</b> as soon as no
 * fight holds it ({@link CourtBlockEntity}), so the court is whole again after a crash, a restart or an unloaded chunk too.
 */
public class CourtBlock extends BaseEntityBlock {
	public static final MapCodec<CourtBlock> CODEC = simpleCodec(CourtBlock::new);
	public static final BooleanProperty RISEN = BooleanProperty.create("risen");
	/** How a risen one looks: 0 the plain stones, 1 a pillar, 2 the red band round it. */
	public static final net.minecraft.world.level.block.state.properties.IntegerProperty LOOK = net.minecraft.world.level.block.state.properties.IntegerProperty.create("look", 0, 2);
	public static final CourtBlock BLOCK = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("temple_court"), new CourtBlock(BlockBehaviour.Properties.of()
			.strength(-1, 3600000).noLootTable().noOcclusion().sound(SoundType.POLISHED_DEEPSLATE).pushReaction(PushReaction.BLOCK).isValidSpawn((s, l, p, t) -> false)
			.isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));
	public static final BlockEntityType<CourtBlockEntity> ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectHeroMod.id("temple_court"),
			BlockEntityType.Builder.of(CourtBlockEntity::new, BLOCK).build(null));

	public CourtBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(RISEN, false).setValue(LOOK, 0));
	}

	static void initialize() {
	}

	@Override
	protected MapCodec<CourtBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(RISEN, LOOK);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new CourtBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, ENTITY, CourtBlockEntity::tick);
	}

	@Override
	protected RenderShape getRenderShape(BlockState s) {
		return s.getValue(RISEN) ? RenderShape.MODEL : RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return s.getValue(RISEN) ? Shapes.block() : Shapes.empty();
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) {
		return true;
	}

	@Override
	protected boolean canBeReplaced(BlockState s, Fluid f) {
		return false;
	}

	@Override
	protected boolean canBeReplaced(BlockState s, BlockPlaceContext c) {
		return false;
	}
}
