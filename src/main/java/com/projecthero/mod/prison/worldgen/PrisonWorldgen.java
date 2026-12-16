package com.projecthero.mod.prison.worldgen;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** v0.18.7: the Supervillain Prison's structure type and piece type (kept in its own package). */
public final class PrisonWorldgen {
	public static final StructureType<PrisonStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
			ResourceKey.create(Registries.STRUCTURE_TYPE, ProjectHeroMod.id("supervillain_prison")), () -> PrisonStructure.CODEC);

	public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
			ResourceKey.create(Registries.STRUCTURE_PIECE, ProjectHeroMod.id("supervillain_prison")), PrisonPiece::new);

	private PrisonWorldgen() {
	}

	public static void initialize() {
		// referencing the class registers both
	}
}
