package com.projecthero.mod.leviathan.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.7: a Glow Node's secret -- its place (0, 1, 2) in the Litany's order, or -1 for a decoy. Saved. */
public class GlowNodeBlockEntity extends BlockEntity {
	private int order = -1;

	public GlowNodeBlockEntity(BlockPos pos, BlockState state) {
		super(LeviathanBlocks.GLOW_NODE_BE, pos, state);
	}

	public int order() {
		return order;
	}

	public void setOrder(int order) {
		this.order = order;
		setChanged();
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putInt("Order", order);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		order = tag.contains("Order") ? tag.getInt("Order") : -1;
	}
}
