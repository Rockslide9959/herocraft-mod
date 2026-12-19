package com.projecthero.mod.asta.worldgen;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * v0.18.7 Asta: the Lost Grimoire Tower, a rare ruined library tower in the Nether (Soul Sand Valley and Nether Wastes, datapack
 * placement {@code worldgen/structure_set/grimoire_tower.json}). One code-built {@link GrimoireTowerPiece}. It stands on the lowest
 * open floor of the column at the chunk's centre (y 33-70, above the lava sea); a column with no such floor gets no tower.
 */
public class GrimoireTowerStructure extends Structure {
	public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, ProjectHeroMod.id("grimoire_tower"));
	public static final MapCodec<GrimoireTowerStructure> CODEC = simpleCodec(GrimoireTowerStructure::new);

	public static StructureType<GrimoireTowerStructure> TYPE;
	public static StructurePieceType PIECE;

	public GrimoireTowerStructure(StructureSettings settings) {
		super(settings);
	}

	public static void initialize() {
		if (TYPE != null) {
			return;
		}
		TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ProjectHeroMod.id("grimoire_tower"), () -> CODEC);
		PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ProjectHeroMod.id("grimoire_tower"), GrimoireTowerPiece::new);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(com.projecthero.mod.asta.Asta.KEY)) {
			return Optional.empty(); // v0.18.8: while Asta is held back (ReleaseGate) no Grimoire Tower generates
		}
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
		NoiseColumn column = context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState());
		for (int y = 33; y <= 70; y++) {
			if (!column.getBlock(y).isAir() && column.getBlock(y).getFluidState().isEmpty()
					&& column.getBlock(y + 1).isAir() && column.getBlock(y + 2).isAir() && column.getBlock(y + 3).isAir()) {
				int ground = y;
				BlockPos at = new BlockPos(x, ground + 1, z);
				return Optional.of(new GenerationStub(at, builder -> builder.addPiece(new GrimoireTowerPiece(x, ground, z))));
			}
		}
		return Optional.empty();
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}
}
