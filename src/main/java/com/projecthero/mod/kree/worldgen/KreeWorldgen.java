package com.projecthero.mod.kree.worldgen;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** v0.18.7: the Kree Warship's structure type and piece type. */
public final class KreeWorldgen {
	public static final StructureType<KreeWarshipStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
			ResourceKey.create(Registries.STRUCTURE_TYPE, ProjectHeroMod.id("kree_warship")), () -> KreeWarshipStructure.CODEC);

	public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
			ResourceKey.create(Registries.STRUCTURE_PIECE, ProjectHeroMod.id("kree_warship")), KreeWarshipPiece::new);

	private KreeWorldgen() {
	}

	public static void initialize() {
		// referencing the class registers both
	}
}
