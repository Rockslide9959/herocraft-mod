package com.projecthero.mod.atlantis.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * v0.18.7 Charybdis rework: a <b>Tide Altar</b> on the rim of the Maw, where an Abyssal Chanter calls Charybdis up. {@link #LIT} while
 * its chanter lives. Kill the chanter or break the altar (a pickaxe, slowly) and it goes dark: the {@link MaelstromHeartBlockEntity}
 * counts it as silenced, and Charybdis rises weaker. A dungeon reset puts it back lit.
 */
public class TideAltarBlock extends Block {
	public static final MapCodec<TideAltarBlock> CODEC = simpleCodec(TideAltarBlock::new);
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public TideAltarBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(LIT, true));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}
}
