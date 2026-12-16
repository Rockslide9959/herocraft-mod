package com.projecthero.mod.leviathan.worldgen;

import java.util.ArrayList;
import java.util.List;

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
 * v0.18.7: the whole Leviathan's Graveyard as one procedural piece -- origin (local 0,0,0 = the seabed at the jaw),
 * rotation and seed fixed at construction and saved. {@link #postProcess} hands each chunk to {@link GraveyardBuilder}.
 */
public class GraveyardPiece extends StructurePiece {
	private final BlockPos origin;
	private final Rotation rotation;
	private final long seed;

	public GraveyardPiece(BlockPos origin, Rotation rotation) {
		super(GraveyardWorldgen.PIECE, 0, box(origin, rotation));
		this.origin = origin.immutable();
		this.rotation = rotation;
		this.seed = ((long) origin.getX() * 341873128712L) ^ ((long) origin.getZ() * 132897987541L) ^ 0x1E71A7L;
	}

	public GraveyardPiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(GraveyardWorldgen.PIECE, tag);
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

	public static BoundingBox box(BlockPos origin, Rotation rot) {
		GraveyardBuilder b = GraveyardBuilder.INSTANCE;
		GraveCanvas probe = new GraveCanvas(null, null, origin, rot, 0L);
		BlockPos a = probe.at(b.minX, b.minY, b.minZ);
		BlockPos c = probe.at(b.maxX, b.maxY, b.maxZ);
		return BoundingBox.fromCorners(a, c);
	}

	public BlockPos origin() {
		return origin;
	}

	public Rotation rotation() {
		return rotation;
	}

	public GraveCanvas canvas(ServerLevelAccessor level, BoundingBox clip) {
		return new GraveCanvas(level, clip, origin, rotation, seed);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
			BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pos) {
		GraveyardBuilder.INSTANCE.build(canvas(level, chunkBox));
	}

	/** Builds the whole graveyard in one go on a live level (gametests, the film harness). */
	public void buildAll(ServerLevel level) {
		GraveyardBuilder.INSTANCE.build(canvas(level, getBoundingBox()));
	}

	/** World position of local {@code l}. */
	public BlockPos world(BlockPos l) {
		return canvas(null, getBoundingBox()).at(l.getX(), l.getY(), l.getZ());
	}

	public BlockPos bossHome() {
		return world(GraveyardBuilder.BOSS_HOME);
	}

	public List<BlockPos> reliquary() {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos l : GraveyardBuilder.RELIQUARY) {
			out.add(world(l));
		}
		return out;
	}

	public List<BlockPos> nodes() {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos l : GraveyardBuilder.NODES) {
			out.add(world(l));
		}
		return out;
	}

	/** The Litany this graveyard carved: node indices in order. */
	public int[] litany() {
		return GraveyardBuilder.litany(canvas(null, getBoundingBox()));
	}

	public net.minecraft.core.Direction dir(net.minecraft.core.Direction d) {
		return rotation.rotate(d);
	}
}
