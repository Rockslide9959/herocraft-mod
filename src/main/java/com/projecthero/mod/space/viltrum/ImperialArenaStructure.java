package com.projecthero.mod.space.viltrum;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * v0.18.7 {@code projecthero:imperial_arena}: Thragg's arena on Viltrum. The blocks are drawn by the generator
 * ({@link ViltrumArenaBuilder}); this structure is only its box, at the one fixed spot ({@link ViltrumPlan}), so it can be located
 * ({@code /locate structure projecthero:imperial_arena}, the Locator) and asked about ({@code getStructureWithPieceAt}).
 */
public final class ImperialArenaStructure extends Structure {
	public static final MapCodec<ImperialArenaStructure> CODEC = simpleCodec(ImperialArenaStructure::new);
	public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, ProjectHeroMod.id("imperial_arena"));

	public static StructureType<ImperialArenaStructure> TYPE;
	public static StructurePieceType PIECE;
	public static StructurePlacementType<Placement> PLACEMENT;

	public ImperialArenaStructure(StructureSettings settings) {
		super(settings);
	}

	public static void register() {
		TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ProjectHeroMod.id("imperial_arena"), () -> CODEC);
		PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ProjectHeroMod.id("imperial_arena"), (StructurePieceType) Piece::new);
		PLACEMENT = Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, ProjectHeroMod.id("imperial_arena"), () -> Placement.CODEC);
	}

	/** The chunk the arena's centre column is in. */
	public static boolean isArenaChunk(int cx, int cz) {
		return cx == ViltrumPlan.ARENA_X >> 4 && cz == ViltrumPlan.ARENA_Z >> 4;
	}

	public static BoundingBox box() {
		int r = ViltrumPlan.ARENA_RADIUS;
		return new BoundingBox(ViltrumPlan.ARENA_X - r, ViltrumArenaBuilder.BOTTOM, ViltrumPlan.ARENA_Z - r, ViltrumPlan.ARENA_X + r,
				ViltrumArenaBuilder.TOP, ViltrumPlan.ARENA_Z + r);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
		if (!isArenaChunk(ctx.chunkPos().x, ctx.chunkPos().z)) {
			return Optional.empty();
		}
		return Optional.of(new GenerationStub(ViltrumArena.CENTRE, b -> b.addPiece(new Piece())));
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}

	/** Nothing to build here: the generator draws the arena. Its box is what "in the arena" means. */
	public static final class Piece extends StructurePiece {
		public Piece() {
			super(PIECE, 0, box());
		}

		public Piece(StructurePieceSerializationContext ctx, CompoundTag tag) {
			super(PIECE, tag);
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box,
				ChunkPos chunk, BlockPos pos) {
		}
	}

	/** {@code "type": "projecthero:imperial_arena"}: only the arena's own chunk. */
	public static final class Placement extends StructurePlacement {
		public static final MapCodec<Placement> CODEC = RecordCodecBuilder.mapCodec(i -> placementCodec(i).apply(i, Placement::new));

		public Placement(Vec3i offset, FrequencyReductionMethod method, float frequency, int salt, Optional<ExclusionZone> exclusion) {
			super(offset, method, frequency, salt, exclusion);
		}

		@Override
		protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
			return isArenaChunk(x, z);
		}

		@Override
		public StructurePlacementType<?> type() {
			return PLACEMENT;
		}
	}
}
