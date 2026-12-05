package com.projecthero.mod.dinocharge.temple;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2: the altar's memory: failed runs in a row (three = dark for 5 minutes), when the darkness lifts, and the temple's
 * entrance (where the Messenger steps out; null for a hand-placed altar).
 */
public class EnergemAltarBlockEntity extends BlockEntity {
	public static final int DARK_TICKS = 5 * 60 * 20;
	public static final int FAILS_TO_DARK = 3;

	private int fails;
	private long darkUntil;
	private @Nullable BlockPos entrance;

	public EnergemAltarBlockEntity(BlockPos pos, BlockState state) {
		super(DinoTempleWorldgen.ALTAR_BE, pos, state);
	}

	public int fails() {
		return fails;
	}

	public long darkUntil() {
		return darkUntil;
	}

	public @Nullable BlockPos entrance() {
		return entrance;
	}

	public void setEntrance(@Nullable BlockPos pos) {
		entrance = pos;
		setChanged();
	}

	/** A failed run. True if that was the third: the Energem goes dark. */
	public boolean fail(Level level) {
		fails++;
		boolean dark = fails >= FAILS_TO_DARK;
		if (dark) {
			fails = 0;
			darkUntil = level.getGameTime() + DARK_TICKS;
			level.setBlock(worldPosition, getBlockState().setValue(EnergemAltarBlock.PHASE, EnergemAltarBlock.DARK), 3);
		}
		setChanged();
		return dark;
	}

	public void succeed(Level level) {
		fails = 0;
		level.setBlock(worldPosition, getBlockState().setValue(EnergemAltarBlock.PHASE, EnergemAltarBlock.EMPTY), 3);
		setChanged();
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, EnergemAltarBlockEntity be) {
		int phase = state.getValue(EnergemAltarBlock.PHASE);
		if (phase == EnergemAltarBlock.DARK && level.getGameTime() >= be.darkUntil) {
			level.setBlock(pos, state.setValue(EnergemAltarBlock.PHASE, EnergemAltarBlock.READY), 3);
		} else if (phase == EnergemAltarBlock.READY && level.getGameTime() % 10 == 0 && level instanceof ServerLevel sl) {
			int c = DinoTempleWorldgen.colorOf(state);
			sl.sendParticles(new DustParticleOptions(new org.joml.Vector3f(((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f), 1.2f),
					pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, 3, 0.25, 0.25, 0.25, 0);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putInt("Fails", fails);
		tag.putLong("DarkUntil", darkUntil);
		if (entrance != null) {
			tag.put("Entrance", NbtUtils.writeBlockPos(entrance));
		}
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		fails = tag.getInt("Fails");
		darkUntil = tag.getLong("DarkUntil");
		entrance = NbtUtils.readBlockPos(tag, "Entrance").orElse(null);
	}
}
