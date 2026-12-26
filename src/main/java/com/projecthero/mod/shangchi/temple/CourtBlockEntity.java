package com.projecthero.mod.shangchi.temple;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What was here before the fight, and whose fight it is ({@link CourtBlock}). */
public class CourtBlockEntity extends BlockEntity {
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE; // (what stood on the floor, or leaned on it, stays as it is)
	private BlockState was = Blocks.AIR.defaultBlockState();
	private UUID master;

	public CourtBlockEntity(BlockPos pos, BlockState state) {
		super(CourtBlock.ENTITY, pos, state);
	}

	/** Changes one place; false where he must not (something with contents, or changed already). */
	static boolean change(ServerLevel level, BlockPos pos, TempleMaster m, boolean risen) {
		return change(level, pos, m, risen, 0);
	}

	static boolean change(ServerLevel level, BlockPos pos, TempleMaster m, boolean risen, int look) {
		BlockState was = level.getBlockState(pos);
		if (was.hasBlockEntity() || risen != was.isAir() || !level.isLoaded(pos)) {
			return false;
		}
		level.setBlock(pos, CourtBlock.BLOCK.defaultBlockState().setValue(CourtBlock.RISEN, risen).setValue(CourtBlock.LOOK, look), QUIET);
		if (level.getBlockEntity(pos) instanceof CourtBlockEntity e) {
			e.was = was;
			e.master = m.getUUID();
			e.setChanged();
			return true;
		}
		level.setBlock(pos, was, QUIET);
		return false;
	}

	static void restore(Level level, BlockPos pos) {
		if (level.getBlockEntity(pos) instanceof CourtBlockEntity e) {
			level.setBlock(pos, e.was, QUIET);
		}
	}

	static void tick(Level level, BlockPos pos, BlockState state, CourtBlockEntity e) {
		if ((level.getGameTime() + pos.hashCode()) % 20 == 0
				&& !(e.master != null && ((ServerLevel) level).getEntity(e.master) instanceof TempleMaster m && m.holds(pos))) {
			restore(level, pos);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider r) {
		super.saveAdditional(tag, r);
		tag.put("Was", NbtUtils.writeBlockState(was));
		if (master != null) {
			tag.putUUID("Master", master);
		}
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider r) {
		super.loadAdditional(tag, r);
		was = NbtUtils.readBlockState(r.lookupOrThrow(Registries.BLOCK), tag.getCompound("Was"));
		master = tag.hasUUID("Master") ? tag.getUUID("Master") : null;
	}
}
