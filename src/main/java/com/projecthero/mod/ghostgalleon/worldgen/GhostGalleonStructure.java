package com.projecthero.mod.ghostgalleon.worldgen;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * v0.18.7 Ghost Galleon Wreck: a rare Tier 3 underwater dungeon on deep ocean floors (datapack placement
 * {@code worldgen/structure_set/ghost_galleon.json}, biomes {@code #projecthero:has_structure/ghost_galleon}). One code-built
 * {@link GhostGalleonPiece}, keel on the sea floor at the chunk centre, in a random rotation. Needs {@link #MIN_DEPTH} blocks of water
 * over the floor so the whole hull and cabin sit underwater (the broken masts may break the surface: a landmark).
 */
public class GhostGalleonStructure extends Structure {
	public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, ProjectHeroMod.id("ghost_galleon"));
	public static final MapCodec<GhostGalleonStructure> CODEC = simpleCodec(GhostGalleonStructure::new);
	/** Water needed between the sea floor and the sea surface. */
	public static final int MIN_DEPTH = 21;

	public static StructureType<GhostGalleonStructure> TYPE;
	public static StructurePieceType PIECE;

	public GhostGalleonStructure(StructureSettings settings) {
		super(settings);
	}

	public static void initialize() {
		if (TYPE != null) {
			return;
		}
		TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ProjectHeroMod.id("ghost_galleon"), () -> CODEC);
		PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ProjectHeroMod.id("ghost_galleon"), GhostGalleonPiece::new);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
		int floor = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
		int sea = context.chunkGenerator().getSeaLevel();
		if (sea - floor < MIN_DEPTH) {
			return Optional.empty();
		}
		BlockPos origin = new BlockPos(x, floor - 1, z);
		Rotation rot = Rotation.getRandom(context.random());
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new GhostGalleonPiece(origin, rot, sea))));
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}
}
