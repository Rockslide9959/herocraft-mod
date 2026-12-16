package com.projecthero.mod.prison.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * v0.18.7: the whole Supervillain Prison as one procedural piece -- origin (local 0,0,0) and rotation are saved;
 * {@link #postProcess} hands each chunk to {@link PrisonBuilder}.
 */
public class PrisonPiece extends StructurePiece {
	private final BlockPos origin;
	private final Rotation rotation;
	private final long seed;

	public PrisonPiece(BlockPos origin, Rotation rotation) {
		super(PrisonWorldgen.PIECE, 0, box(origin, rotation));
		this.origin = origin.immutable();
		this.rotation = rotation;
		this.seed = ((long) origin.getX() * 341873128712L) ^ ((long) origin.getZ() * 132897987541L) ^ 0x50F1;
	}

	public PrisonPiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(PrisonWorldgen.PIECE, tag);
		this.origin = BlockPos.of(tag.getLong("Origin"));
		this.rotation = Rotation.values()[Math.floorMod(tag.getInt("Rot"), 4)];
		this.seed = tag.getLong("Seed");
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putLong("Origin", origin.asLong());
		tag.putInt("Rot", rotation.ordinal());
		tag.putLong("Seed", seed);
	}

	/** The world box the builder's local extents cover at this origin / rotation. */
	public static BoundingBox box(BlockPos origin, Rotation rot) {
		PrisonCanvas probe = new PrisonCanvas(null, null, origin, rot, 0L);
		BlockPos a = probe.at(PrisonBuilder.MIN_X, PrisonBuilder.MIN_Y, PrisonBuilder.MIN_Z);
		BlockPos c = probe.at(PrisonBuilder.MAX_X, PrisonBuilder.MAX_Y, PrisonBuilder.MAX_Z);
		return BoundingBox.fromCorners(a, c);
	}

	public BlockPos origin() {
		return origin;
	}

	public Rotation rotation() {
		return rotation;
	}

	public PrisonCanvas canvas(ServerLevelAccessor level, BoundingBox clip) {
		return new PrisonCanvas(level, clip, origin, rotation, seed);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
			BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pos) {
		PrisonBuilder.build(canvas(level, chunkBox));
	}

	/** Builds the whole prison in one go on a live level (gametests, film harness). */
	public void buildAll(ServerLevel level) {
		PrisonBuilder.build(canvas(level, getBoundingBox()));
	}

	/** Local -> world for this prison. */
	public BlockPos world(BlockPos local) {
		return canvas(null, getBoundingBox()).at(local.getX(), local.getY(), local.getZ());
	}
}
