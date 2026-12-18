package com.projecthero.mod.atlantis.worldgen;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * v0.18.7: the whole Sunken City as one procedural piece -- origin (local 0,0,0 = standing height on the city floor at the
 * palace's centre), rotation and seed fixed at construction and saved. {@link #postProcess} hands each chunk to
 * {@link AtlantisBuilder} on an {@link AtlantisCanvas}.
 */
public class AtlantisPiece extends StructurePiece {
	private final BlockPos origin;
	private final Rotation rotation;
	private final long seed;

	public AtlantisPiece(BlockPos origin, Rotation rotation) {
		super(AtlantisWorldgen.PIECE, 0, box(origin, rotation));
		this.origin = origin.immutable();
		this.rotation = rotation;
		this.seed = ((long) origin.getX() * 341873128712L) ^ ((long) origin.getZ() * 132897987541L) ^ 0xA71A5L;
	}

	public AtlantisPiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(AtlantisWorldgen.PIECE, tag);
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
		AtlantisBuilder b = AtlantisBuilder.INSTANCE;
		AtlantisCanvas probe = new AtlantisCanvas(null, null, origin, rot, 0L);
		BlockPos a = probe.at(b.minX - 1, b.minY - 1, b.minZ - 1);
		BlockPos c = probe.at(b.maxX + 1, b.maxY + 1, b.maxZ + 1);
		return BoundingBox.fromCorners(a, c);
	}

	public BlockPos origin() {
		return origin;
	}

	public Rotation rotation() {
		return rotation;
	}

	public AtlantisCanvas canvas(ServerLevelAccessor level, BoundingBox clip) {
		return new AtlantisCanvas(level, clip, origin, rotation, seed);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
			BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pos) {
		AtlantisBuilder.INSTANCE.build(canvas(level, chunkBox));
	}

	/** Builds the whole city in one go on a live level (gametests, film harnesses). */
	public void buildAll(ServerLevel level) {
		AtlantisBuilder.INSTANCE.build(canvas(level, getBoundingBox()));
	}

	/** World position of local {@code l}. */
	public BlockPos world(BlockPos l) {
		return canvas(null, getBoundingBox()).at(l);
	}

	public Direction dir(Direction local) {
		return rotation.rotate(local);
	}

	public BlockPos bossHome() {
		return world(AtlantisBuilder.BOSS_HOME);
	}

	/** v0.18.7 Charybdis rework: the Maelstrom Heart at the bottom of the Maw's pit. */
	public BlockPos heart() {
		return world(AtlantisBuilder.HEART);
	}

	/** The Maw's floor centre. */
	public BlockPos mawCentre() {
		return world(AtlantisBuilder.MAW_CENTRE);
	}

	public List<BlockPos> altars() {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos l : AtlantisBuilder.ALTARS) {
			out.add(world(l));
		}
		return out;
	}

	public List<BlockPos> vaults() {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos l : AtlantisBuilder.VAULTS) {
			out.add(world(l));
		}
		return out;
	}

	/** The setting each valve needs (as carved at the towers). */
	public int[] targets() {
		return AtlantisBuilder.targets(canvas(null, getBoundingBox()));
	}
}
