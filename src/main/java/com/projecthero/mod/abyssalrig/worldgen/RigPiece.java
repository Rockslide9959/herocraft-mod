package com.projecthero.mod.abyssalrig.worldgen;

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
 * v0.18.7: the whole Abyssal Research Rig as one procedural piece -- origin (local 0,0,0 = the seabed under the junction),
 * rotation, the water depth there (how long the fallen leg is) and the seed, fixed at construction and saved.
 * {@link #postProcess} hands each chunk to {@link RigBuilder} on a {@link HideoutCanvas} (rotates every write, clips it to
 * the chunk).
 */
public class RigPiece extends StructurePiece {
	private final BlockPos origin;
	private final Rotation rotation;
	private final int depth;
	private final long seed;

	public RigPiece(BlockPos origin, Rotation rotation, int depth) {
		super(RigWorldgen.PIECE, 0, box(origin, rotation, depth));
		this.origin = origin.immutable();
		this.rotation = rotation;
		this.depth = depth;
		this.seed = ((long) origin.getX() * 341873128712L) ^ ((long) origin.getZ() * 132897987541L) ^ 0xAB5A1L;
	}

	public RigPiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(RigWorldgen.PIECE, tag);
		this.origin = BlockPos.of(tag.getLong("Origin"));
		this.rotation = Rotation.values()[Math.floorMod(tag.getInt("Rot"), 4)];
		this.depth = tag.getInt("Depth");
		this.seed = tag.getLong("Seed");
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putLong("Origin", origin.asLong());
		tag.putInt("Rot", rotation.ordinal());
		tag.putInt("Depth", depth);
		tag.putLong("Seed", seed);
	}

	public static BoundingBox box(BlockPos origin, Rotation rot, int depth) {
		HideoutCanvas probe = new HideoutCanvas(null, null, origin, rot, 0L, null);
		BlockPos a = probe.at(RigBuilder.MIN_X - 1, RigBuilder.MIN_Y, RigBuilder.minZ(RigBuilder.legLength(depth)));
		BlockPos c = probe.at(RigBuilder.MAX_X + 1, RigBuilder.maxY(depth), RigBuilder.MAX_Z + 1);
		return BoundingBox.fromCorners(a, c);
	}

	public BlockPos origin() {
		return origin;
	}

	public Rotation rotation() {
		return rotation;
	}

	public int depth() {
		return depth;
	}

	public HideoutCanvas canvas(ServerLevelAccessor level, BoundingBox clip) {
		return new HideoutCanvas(level, clip, origin, rotation, seed, null);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
			BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pos) {
		RigBuilder.INSTANCE.build(canvas(level, chunkBox), depth);
	}

	/** Builds the whole rig in one go on a live level (gametests, the harness). */
	public void buildAll(ServerLevel level) {
		RigBuilder.INSTANCE.build(canvas(level, getBoundingBox()), depth);
	}

	/** World position of local {@code l}. */
	public BlockPos world(BlockPos l) {
		return canvas(null, getBoundingBox()).at(l.getX(), l.getY(), l.getZ());
	}

	public Direction dir(Direction d) {
		return rotation.rotate(d);
	}

	public BlockPos bossHome() {
		return world(RigBuilder.BOSS_HOME);
	}

	public List<BlockPos> vaults() {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos l : RigBuilder.VAULTS) {
			out.add(world(l));
		}
		return out;
	}

	/** The gauge level of line {@code channel} in this rig. */
	public int gaugeLevel(int channel) {
		return RigBuilder.gaugeLevel(canvas(null, getBoundingBox()), channel);
	}

	public boolean[] brokenTanks() {
		return RigBuilder.brokenTanks(canvas(null, getBoundingBox()));
	}
}
