package com.projecthero.mod.doctordoom;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7: the Doomsday Clock's structures (Rift Anchor pylons, the Latverian Embassy, the Time Platform) are temporary: every block
 * placed is remembered with what was there, and {@link #restore} puts it all back when the event ends. They are only ever placed
 * into air, plants or plain natural ground ({@link #mayReplace}) -- never into anything a player might have built -- and a restore
 * only touches a position that still holds the block the event put there (if a player changed it since, it is left alone).
 * Saved with the event.
 */
public final class TempBlocks {
	private final Map<BlockPos, BlockState[]> placed = new LinkedHashMap<>();

	/** Natural ground and air: what a structure may stand in. Never a block entity, never a fluid source players might rely on. */
	public static boolean mayReplace(ServerLevel level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (level.getBlockEntity(pos) != null) {
			return false;
		}
		if (s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty()) {
			return true;
		}
		return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.GRAVEL)
				|| s.is(Blocks.SNOW_BLOCK) || s.is(BlockTags.LEAVES) || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.SANDSTONE)
				|| s.is(Blocks.RED_SANDSTONE) || s.is(Blocks.CLAY) || s.is(Blocks.MUD);
	}

	/** Places {@code state} at {@code pos} if the spot is fair game; false if not (nothing changed). */
	public boolean place(ServerLevel level, BlockPos pos, BlockState state) {
		BlockPos p = pos.immutable();
		BlockState[] mine = placed.get(p);
		if (mine == null && !mayReplace(level, p)) {
			return false;
		}
		BlockState original = mine == null ? level.getBlockState(p) : mine[0];
		level.setBlock(p, state, Block.UPDATE_CLIENTS);
		placed.put(p, new BlockState[] { original, state });
		return true;
	}

	/** Takes one of our blocks away early (the vault bars opening): back to what was there. */
	public void remove(ServerLevel level, BlockPos pos) {
		BlockState[] mine = placed.remove(pos);
		if (mine != null && level.getBlockState(pos) == mine[1]) {
			level.setBlock(pos, mine[0], Block.UPDATE_CLIENTS);
		}
	}

	public boolean owns(BlockPos pos) {
		return placed.containsKey(pos);
	}

	public int size() {
		return placed.size();
	}

	/** Everything back as it was (only where our block still stands). Returns how many were restored. */
	public int restore(ServerLevel level) {
		int n = 0;
		// top down, so a pillar never leaves floating plants
		var list = new java.util.ArrayList<>(placed.entrySet());
		list.sort((a, b) -> Integer.compare(b.getKey().getY(), a.getKey().getY()));
		for (var e : list) {
			if (!level.isLoaded(e.getKey())) {
				level.getChunk(e.getKey()); // a restore must happen even if nobody is near
			}
			if (level.getBlockState(e.getKey()) == e.getValue()[1]) {
				level.setBlock(e.getKey(), e.getValue()[0], Block.UPDATE_CLIENTS);
				n++;
			}
		}
		placed.clear();
		return n;
	}

	public ListTag save() {
		ListTag list = new ListTag();
		placed.forEach((pos, st) -> {
			CompoundTag t = new CompoundTag();
			t.put("Pos", NbtUtils.writeBlockPos(pos));
			t.put("Was", NbtUtils.writeBlockState(st[0]));
			t.put("Now", NbtUtils.writeBlockState(st[1]));
			list.add(t);
		});
		return list;
	}

	public void load(ServerLevel level, ListTag list) {
		placed.clear();
		var blocks = level.holderLookup(Registries.BLOCK);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag t = list.getCompound(i);
			BlockPos pos = NbtUtils.readBlockPos(t, "Pos").orElse(null);
			if (pos != null) {
				placed.put(pos, new BlockState[] { NbtUtils.readBlockState(blocks, t.getCompound("Was")), NbtUtils.readBlockState(blocks, t.getCompound("Now")) });
			}
		}
	}

	/** {@link #load} needs a level for the block registry; events load before they have one, so they keep the raw list. */
	public static ListTag copy(CompoundTag tag, String key) {
		return tag.getList(key, Tag.TAG_COMPOUND).copy();
	}
}
