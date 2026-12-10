package com.projecthero.mod.dinocharge.temple;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.2: the Dino Charge Temple -- a half-buried three-level temple in deserts and badlands (spacing / biomes in
 * {@code worldgen/structure[_set]/dino_temple.json}), one procedural {@link DinoTemplePiece}. Badlands temples are built in
 * red sandstone and terracotta. Each rolls which Energem its altar holds.
 */
public class DinoTempleStructure extends Structure {
	public static final MapCodec<DinoTempleStructure> CODEC = simpleCodec(DinoTempleStructure::new);

	public DinoTempleStructure(StructureSettings settings) {
		super(settings);
	}

	/** v0.18.2: temples only generate while Dino Charge is not held back by {@code ReleaseGate} (the gametests check this). */
	public static boolean generates() {
		return !com.projecthero.mod.hero.ReleaseGate.hidesHero("red_ranger");
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		if (!generates()) {
			return Optional.empty(); // v0.18.2: while Dino Charge is held back (ReleaseGate) no temples generate
		}
		return onTopOfChunkCenter(context, Heightmap.Types.WORLD_SURFACE_WG, builder -> {
			ChunkPos chunk = context.chunkPos();
			int x = chunk.getMiddleBlockX();
			int z = chunk.getMiddleBlockZ();
			int y = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(),
					context.randomState());
			Holder<Biome> biome = context.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y),
					QuartPos.fromBlock(z), context.randomState().sampler());
			boolean badlands = biome.is(BiomeTags.IS_BADLANDS);
			int color = context.random().nextInt(5);
			builder.addPiece(new DinoTemplePiece(x, y, z, badlands, color));
		});
	}

	@Override
	public StructureType<?> type() {
		return DinoTempleWorldgen.TEMPLE;
	}
}
