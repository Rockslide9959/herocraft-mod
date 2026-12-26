package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.city.big.BigCityGuard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** v0.18.11 City v2: no village, ruin, tree, pond or geode grows into a big City ({@link BigCityGuard} decides). */
@Mixin(ChunkGenerator.class)
public abstract class BigCityWorldgenMixin {
	@Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
	private void projecthero$noOtherPlaces(StructureSet.StructureSelectionEntry entry, StructureManager manager, RegistryAccess access, RandomState random,
			StructureTemplateManager templates, long seed, ChunkAccess chunk, ChunkPos pos, SectionPos section, CallbackInfoReturnable<Boolean> cir) {
		if (BigCityGuard.blocksStructure(random, entry.structure().value(), pos)) {
			cir.setReturnValue(false);
		}
	}

	@WrapOperation(method = "applyBiomeDecoration", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/levelgen/placement/PlacedFeature;placeWithBiomeCheck(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;)Z"))
	private boolean projecthero$noWildGrowth(PlacedFeature feature, WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos pos, Operation<Boolean> original) {
		return !BigCityGuard.blocksFeature(level, feature, pos) && original.call(feature, level, generator, random, pos);
	}
}
