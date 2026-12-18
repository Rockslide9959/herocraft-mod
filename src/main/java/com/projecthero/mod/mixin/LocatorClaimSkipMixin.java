package com.projecthero.mod.mixin;

import java.util.Set;
import java.util.function.Predicate;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.datafixers.util.Pair;
import com.projecthero.mod.loot.LocatorSearch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

/**
 * v0.18.8: while a Locator searches ({@link LocatorSearch#skipping}), a structure start it must skip (claimed by another
 * Locator) reads as "nothing here" to the vanilla ring search, so the search carries on outward to the next one.
 * Every other caller (/locate, maps) sees no change.
 */
@Mixin(ChunkGenerator.class)
public abstract class LocatorClaimSkipMixin {
	@Inject(method = "getStructureGeneratingAt", at = @At("RETURN"), cancellable = true)
	private static void projecthero$skipClaimed(Set<Holder<Structure>> structures, LevelReader level, StructureManager manager,
			boolean skipKnown, StructurePlacement placement, ChunkPos chunk, CallbackInfoReturnable<Pair<BlockPos, Holder<Structure>>> cir) {
		Pair<BlockPos, Holder<Structure>> hit = cir.getReturnValue();
		Predicate<BlockPos> skip = LocatorSearch.skipping();
		if (hit != null && skip != null && skip.test(hit.getFirst())) {
			cir.setReturnValue(null);
		}
	}
}
