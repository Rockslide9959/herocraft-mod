package com.projecthero.mod.space.structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.space.worldgen.MoonRegions;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * v0.18.2 Moon update: {@code projecthero:moon_maw}. The pit itself is terrain ({@code MoonMaw}); this structure marks it: one
 * piece whose box is the whole Maw (floor to fangs), so it can be located and asked about, and placed by {@link Placement} at the
 * centre chunk {@link MoonRegions} picks. The marker block is at the box's centre X/Z, on the floor ({@link #marker}).
 */
public final class MoonMawStructure extends Structure {
	public static final MapCodec<MoonMawStructure> CODEC = simpleCodec(MoonMawStructure::new);

	public MoonMawStructure(StructureSettings settings) {
		super(settings);
	}

	/** The boss marker's position in the Maw centred on column (x, z). */
	public static BlockPos marker(int x, int z) {
		return new BlockPos(x, MoonRegions.MAW_FLOOR + 1, z);
	}

	/**
	 * The nearest Maw's marker, or null. A Maw spot whose chunk was explored before v0.18.2 has no Maw and is passed over.
	 */
	public static BlockPos nearest(ServerLevel level, Structure structure, long seed, BlockPos from, boolean skipKnown) {
		List<int[]> spots = new ArrayList<>();
		for (long i = MoonRegions.group(from.getX()) - 2; i <= MoonRegions.group(from.getX()) + 2; i++) {
			for (long j = MoonRegions.group(from.getZ()) - 2; j <= MoonRegions.group(from.getZ()) + 2; j++) {
				spots.add(MoonRegions.maw(seed, i, j));
			}
		}
		spots.sort(Comparator.comparingDouble(m -> Math.hypot(m[0] - from.getX(), m[1] - from.getZ())));
		for (int[] m : spots) {
			ChunkAccess chunk = level.getChunk(m[0] >> 4, m[1] >> 4, ChunkStatus.STRUCTURE_STARTS);
			StructureStart start = level.structureManager().getStartForStructure(SectionPos.bottomOf(chunk), structure, chunk);
			if (start == null || !start.isValid() || (skipKnown && !start.canBeReferenced())) {
				continue;
			}
			if (skipKnown) {
				level.structureManager().addReference(start);
			}
			return marker(m[0], m[1]);
		}
		return null;
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
		int x = ctx.chunkPos().getMinBlockX() + 8, z = ctx.chunkPos().getMinBlockZ() + 8;
		int[] m = MoonRegions.nearestMaw(MoonRegions.terrainSeed(ctx.randomState(), PlanetTerrain.Planet.MOON), x, z);
		if (m[0] != x || m[1] != z) {
			return Optional.empty();
		}
		return Optional.of(new GenerationStub(marker(x, z), b -> b.addPiece(new Piece(x, z))));
	}

	@Override
	public StructureType<?> type() {
		return SpaceStructures.MOON_MAW_TYPE;
	}

	/** Nothing to build: the terrain is the Maw. Its box is what "inside the Maw" means. */
	public static final class Piece extends StructurePiece {
		public Piece(int x, int z) {
			super(SpaceStructures.MOON_MAW_PIECE, 0, new BoundingBox(x - MoonRegions.MAW_HALF, MoonRegions.MAW_FLOOR, z - MoonRegions.MAW_HALF,
					x + MoonRegions.MAW_HALF, MoonRegions.MAW_TOP, z + MoonRegions.MAW_HALF));
		}

		public Piece(StructurePieceSerializationContext ctx, CompoundTag tag) {
			super(SpaceStructures.MOON_MAW_PIECE, tag);
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box,
				ChunkPos chunk, BlockPos pos) {
		}
	}

	/** {@code "type": "projecthero:moon_maw"}: the chunks {@link MoonRegions} puts a Maw in. */
	public static final class Placement extends StructurePlacement {
		public static final MapCodec<Placement> CODEC = RecordCodecBuilder.mapCodec(i -> placementCodec(i).apply(i, Placement::new));

		public Placement(Vec3i offset, FrequencyReductionMethod method, float frequency, int salt, Optional<ExclusionZone> exclusion) {
			super(offset, method, frequency, salt, exclusion);
		}

		@Override
		protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
			int bx = x * 16 + 8, bz = z * 16 + 8;
			int[] m = MoonRegions.maw(MoonRegions.terrainSeed(state.randomState(), PlanetTerrain.Planet.MOON), MoonRegions.group(bx), MoonRegions.group(bz));
			return m[0] == bx && m[1] == bz;
		}

		@Override
		public StructurePlacementType<?> type() {
			return SpaceStructures.MOON_MAW_PLACEMENT;
		}
	}
}
