package com.projecthero.mod.hellgate.worldgen;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** v0.18.7: the Hell Gate's structure type and piece type. */
public final class HellGateWorldgen {
	public static final StructureType<HellGateStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
			ResourceKey.create(Registries.STRUCTURE_TYPE, ProjectHeroMod.id("hell_gate")), () -> HellGateStructure.CODEC);

	public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
			ResourceKey.create(Registries.STRUCTURE_PIECE, ProjectHeroMod.id("hell_gate")), HellGatePiece::new);

	private HellGateWorldgen() {
	}

	public static void initialize() {
		// referencing the class registers both
	}
}
