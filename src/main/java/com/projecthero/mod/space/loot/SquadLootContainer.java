package com.projecthero.mod.space.loot;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.5: one squad's own copy of a space structure chest. Shared by everyone who sees that copy (so two squadmates looking at once see
 * the same items), saved inside the chest's block entity. Opening it moves the chest's lid / the barrel's door like the real thing.
 */
public final class SquadLootContainer extends SimpleContainer {
	private final RandomizableContainerBlockEntity be;
	private int viewers;

	public SquadLootContainer(RandomizableContainerBlockEntity be, int size) {
		super(size);
		this.be = be;
	}

	@Override
	public void setChanged() {
		super.setChanged();
		be.setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return !be.isRemoved() && Container.stillValidBlockEntity(be, player);
	}

	@Override
	public void startOpen(Player player) {
		if (!player.isSpectator()) {
			viewers++;
			show(true);
		}
	}

	@Override
	public void stopOpen(Player player) {
		if (!player.isSpectator()) {
			viewers = Math.max(0, viewers - 1);
			show(false);
		}
	}

	/** The lid or door, and the vanilla sound the first opener / last closer makes. */
	private void show(boolean opening) {
		Level level = be.getLevel();
		if (level == null || level.isClientSide) {
			return;
		}
		BlockPos pos = be.getBlockPos();
		BlockState state = level.getBlockState(pos);
		boolean edge = opening ? viewers == 1 : viewers == 0;
		if (state.getBlock() instanceof ChestBlock) {
			level.blockEvent(pos, state.getBlock(), 1, viewers);
			if (edge) {
				level.playSound(null, pos, opening ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5f, level.random.nextFloat() * 0.1f + 0.9f);
			}
		} else if (state.getBlock() instanceof BarrelBlock && state.hasProperty(BarrelBlock.OPEN)) {
			if (edge) {
				level.setBlock(pos, state.setValue(BarrelBlock.OPEN, opening), 3);
				level.playSound(null, pos, opening ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5f, level.random.nextFloat() * 0.1f + 0.9f);
			}
		}
	}

	public int viewers() {
		return viewers;
	}
}
