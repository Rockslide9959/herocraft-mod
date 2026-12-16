package com.projecthero.mod.leviathan.worldgen;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** v0.18.7: Leviathan's Graveyard's structure type and piece type. */
public final class GraveyardWorldgen {
	public static final StructureType<GraveyardStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
			ResourceKey.create(Registries.STRUCTURE_TYPE, ProjectHeroMod.id("leviathan_graveyard")), () -> GraveyardStructure.CODEC);

	public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
			ResourceKey.create(Registries.STRUCTURE_PIECE, ProjectHeroMod.id("leviathan_graveyard")), GraveyardPiece::new);

	private GraveyardWorldgen() {
	}

	public static void initialize() {
		// referencing the class registers both
	}
}
