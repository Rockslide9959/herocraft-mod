package com.projecthero.mod.subpen.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * v0.18.7: a <b>pump intake</b> -- a floor grate. Unbreakable. A running pump drains the water touching every intake
 * of its {@link PumpLine} ({@link SubPenPumps#waterRegion}).
 */
public class IntakeBlock extends Block {
	public static final MapCodec<IntakeBlock> CODEC = simpleCodec(IntakeBlock::new);

	public IntakeBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(PumpLine.PROPERTY, PumpLine.PEN));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PumpLine.PROPERTY);
	}
}
