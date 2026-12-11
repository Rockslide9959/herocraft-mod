package com.projecthero.mod.space.loot;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;

/** v0.18.5: the save/load entry points the mixins (another package) use. */
public final class SquadLootAccess {
	private SquadLootAccess() {
	}

	public static CompoundTag save(SquadLootData d, HolderLookup.Provider lookup) {
		return d.save(lookup);
	}

	public static SquadLootData load(CompoundTag tag, HolderLookup.Provider lookup, RandomizableContainerBlockEntity be) {
		return SquadLootData.load(tag, lookup, be);
	}
}
