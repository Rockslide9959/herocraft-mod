package com.projecthero.mod.shangchi.dojo;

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

/** v0.18.11 Shang-Chi: the whole dojo as one piece (origin and rotation saved); each chunk draws its own share. */
public class DojoPiece extends StructurePiece {
	private final BlockPos origin;
	private final Rotation rot;

	public DojoPiece(BlockPos origin, Rotation rot) {
		super(Dojo.PIECE, 0, box(origin, rot, 0, 0));
		this.origin = origin.immutable();
		this.rot = rot;
	}

	public DojoPiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(Dojo.PIECE, tag);
		origin = BlockPos.of(tag.getLong("Origin"));
		rot = Rotation.values()[Math.floorMod(tag.getInt("Rot"), 4)];
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putLong("Origin", origin.asLong());
		tag.putInt("Rot", rot.ordinal());
	}

	static BoundingBox box(BlockPos origin, Rotation rot, int out, int down) {
		TempleCanvas c = new TempleCanvas(null, null, origin, rot, 0L);
		return BoundingBox.fromCorners(c.at(-DojoBuilder.X - out, -down, DojoBuilder.NORTH - 10 - out), c.at(DojoBuilder.X + out, DojoBuilder.TOP, DojoBuilder.SOUTH + 1 + out));
	}

	static TempleCanvas canvas(ServerLevelAccessor level, BoundingBox clip, BlockPos origin, Rotation rot) {
		return new TempleCanvas(level, clip, origin, rot, origin.asLong() * 341873128712L ^ 0xD030L);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBox, ChunkPos chunk,
			BlockPos pos) {
		DojoBuilder.build(canvas(level, chunkBox, origin, rot));
	}

	/** All of it at once on a live level (gametests, the film harness). */
	public void buildAll(ServerLevel level) {
		DojoBuilder.build(canvas(level, box(origin, rot, 1, 24), origin, rot));
	}
}
