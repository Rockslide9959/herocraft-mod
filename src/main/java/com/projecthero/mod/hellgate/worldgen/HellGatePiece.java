package com.projecthero.mod.hellgate.worldgen;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.hideout.worldgen.HideoutCanvas;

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
 * v0.18.7: the whole Hell Gate as one procedural piece -- origin (local 0,0,0 = the floor block under the gate's bridge end),
 * rotation and seed fixed at construction and saved. {@link #postProcess} hands each chunk to {@link HellGateBuilder} on a
 * {@link HideoutCanvas} (rotates every write, clips it to the chunk). No alarm zone.
 */
public class HellGatePiece extends StructurePiece {
	private final BlockPos origin;
	private final Rotation rotation;
	private final long seed;

	public HellGatePiece(BlockPos origin, Rotation rotation) {
		super(HellGateWorldgen.PIECE, 0, box(origin, rotation));
		this.origin = origin.immutable();
		this.rotation = rotation;
		this.seed = ((long) origin.getX() * 341873128712L) ^ ((long) origin.getZ() * 132897987541L) ^ 0x4E11_6A7EL;
	}

	public HellGatePiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(HellGateWorldgen.PIECE, tag);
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
		HellGateBuilder b = HellGateBuilder.INSTANCE;
		HideoutCanvas probe = new HideoutCanvas(null, null, origin, rot, 0L, null);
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

	public HideoutCanvas canvas(ServerLevelAccessor level, BoundingBox clip) {
		return new HideoutCanvas(level, clip, origin, rotation, seed, null);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
			BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pos) {
		HellGateBuilder.INSTANCE.build(canvas(level, chunkBox));
	}

	/** Builds the whole Gate in one go on a live level (gametests, the harness). */
	public void buildAll(ServerLevel level) {
		HellGateBuilder.INSTANCE.build(canvas(level, getBoundingBox()));
	}

	/** World position of local {@code l}. */
	public BlockPos world(BlockPos l) {
		return canvas(null, getBoundingBox()).at(l.getX(), l.getY(), l.getZ());
	}

	public BlockPos lordHome() {
		return world(HellGateBuilder.LORD_HOME);
	}

	public List<BlockPos> vaults() {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos l : HellGateBuilder.VAULTS) {
			out.add(world(l));
		}
		return out;
	}

	public List<BlockPos> contracts() {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos l : HellGateBuilder.CONTRACTS) {
			out.add(world(l));
		}
		return out;
	}

	/** Which contracts (by index into {@link HellGateBuilder#CONTRACTS}) have run out, for this Gate's seed. */
	public boolean[] expired() {
		return HellGateBuilder.puzzle(canvas(null, getBoundingBox())).expired();
	}

	/** A world direction for local {@code d}. */
	public Direction dir(Direction d) {
		return rotation.rotate(d);
	}
}
