package com.projecthero.mod.shangchi.temple;

import com.projecthero.mod.coraltemple.worldgen.TempleCanvas;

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

/** v0.18.11 Shang-Chi: the whole temple as one piece (origin and rotation saved); each chunk draws its own share. */
public class RingTemplePiece extends StructurePiece {
	private final BlockPos origin;
	private final Rotation rot;

	public RingTemplePiece(BlockPos origin, Rotation rot) {
		super(RingTempleWorldgen.PIECE, 0, box(origin, rot, 0, 0));
		this.origin = origin.immutable();
		this.rot = rot;
	}

	public RingTemplePiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(RingTempleWorldgen.PIECE, tag);
		origin = BlockPos.of(tag.getLong("Origin"));
		rot = Rotation.values()[Math.floorMod(tag.getInt("Rot"), 4)];
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putLong("Origin", origin.asLong());
		tag.putInt("Rot", rot.ordinal());
	}

	private static BoundingBox box(BlockPos origin, Rotation rot, int out, int down) {
		TempleCanvas c = new TempleCanvas(null, null, origin, rot, 0L);
		return BoundingBox.fromCorners(c.at(-RingTempleBuilder.X - 1 - out, -down, RingTempleBuilder.NORTH - 13 - out),
				c.at(RingTempleBuilder.X + 1 + out, RingTempleBuilder.TOP, RingTempleBuilder.SOUTH + 1 + out));
	}

	public TempleCanvas canvas(ServerLevelAccessor level, BoundingBox clip) {
		return new TempleCanvas(level, clip, origin, rot, origin.asLong() * 341873128712L ^ 0x10A1L);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBox, ChunkPos chunk,
			BlockPos pos) {
		RingTempleBuilder.build(canvas(level, chunkBox));
	}

	/** All of it at once on a live level (gametests, the film harness). */
	public void buildAll(ServerLevel level) {
		RingTempleBuilder.build(canvas(level, box(origin, rot, 1, 24)));
	}
}
