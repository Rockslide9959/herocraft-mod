package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.incursion.latveria.Latveria;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** v0.18.11 The Incursion: Latveria is written over the land when its trees and flowers would grow, and no other place comes near it. */
@Mixin(ChunkGenerator.class)
public abstract class LatveriaWorldgenMixin {
	@Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
	private void projecthero$latveriaAlone(StructureSet.StructureSelectionEntry entry, StructureManager manager, RegistryAccess access, RandomState random,
			StructureTemplateManager templates, long seed, ChunkAccess chunk, ChunkPos pos, SectionPos section, CallbackInfoReturnable<Boolean> cir) {
		if (Latveria.keepsOut(random, pos)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "applyBiomeDecoration", at = @At("HEAD"), cancellable = true)
	private void projecthero$latveria(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, CallbackInfo ci) {
		if (Latveria.paint(level, chunk)) {
			ci.cancel();
		}
	}
}
