package com.projecthero.mod.ironman.sorter;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.11: where the Sorting Stations of one dimension are, so that a suit can find one in land nobody loads. A station writes itself in when it
 * ticks for the first time and is taken out when it is broken (or when somebody comes and there is none).
 */
public final class SorterStations extends SavedData {
	private static final String FILE_ID = ProjectHeroMod.MOD_ID + "_sorting_stations";

	private final Set<BlockPos> all = new HashSet<>();

	public static SorterStations get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(SorterStations::new, SorterStations::load, null), FILE_ID);
	}

	private static SorterStations load(CompoundTag tag, HolderLookup.Provider registries) {
		SorterStations s = new SorterStations();
		for (long l : tag.getLongArray("Stations")) {
			s.all.add(BlockPos.of(l));
		}
		return s;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putLongArray("Stations", all.stream().mapToLong(BlockPos::asLong).toArray());
		return tag;
	}

	void add(BlockPos pos) {
		if (all.add(pos.immutable())) {
			setDirty();
		}
	}

	public void remove(BlockPos pos) {
		if (all.remove(pos)) {
			setDirty();
		}
	}

	/** Within {@code range} blocks of {@code from}, the nearest first. */
	public List<BlockPos> near(BlockPos from, double range) {
		return all.stream().filter(p -> p.distSqr(from) <= range * range).sorted(Comparator.comparingDouble((BlockPos p) -> p.distSqr(from)).thenComparingLong(BlockPos::asLong)).toList();
	}
}
