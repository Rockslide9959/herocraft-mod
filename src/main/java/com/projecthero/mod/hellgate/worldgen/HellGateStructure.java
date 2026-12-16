package com.projecthero.mod.hellgate.worldgen;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import com.projecthero.mod.hideout.worldgen.HideoutCanvas;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * v0.18.7: Mephisto's Hell Gate ({@code "type": "projecthero:hell_gate"}). One {@link HellGatePiece} at the chunk centre in a
 * random rotation, standing on the lowest open cavern floor of the Nether's noise column between {@link #MIN_Y} and
 * {@link #MAX_Y} (solid ground or the lava sea, with {@link #HEADROOM} air above), so it usually rises from the lava sea's
 * shore. Placement, rarity and biomes are datapack JSON ({@code worldgen/structure(_set)/hell_gate.json}; kept 10 chunks
 * clear of the Grimoire Tower).
 */
public class HellGateStructure extends Structure {
	public static final MapCodec<HellGateStructure> CODEC = simpleCodec(HellGateStructure::new);
	public static final int MIN_Y = 31;
	public static final int MAX_Y = 90;
	public static final int HEADROOM = 10;
	/** The local z put over the start chunk (the box runs z -18..146: at most 82 blocks either side, inside the 8-chunk reach). */
	public static final int CENTRE_Z = 64;

	public HellGateStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		ChunkPos chunk = context.chunkPos();
		Rotation rot = Rotation.getRandom(context.random());
		// The start chunk sits under the Gate's MIDDLE (local z CENTRE_Z), not its front: vanilla only generates the parts of a
		// structure within 8 chunks of its start chunk, and the Gate is ~165 blocks long.
		BlockPos front = originFor(chunk, rot, 0);
		int x = front.getX();
		int z = front.getZ();
		NoiseColumn column = context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState());
		int ground = -1;
		for (int y = MIN_Y; y <= MAX_Y && ground < 0; y++) {
			BlockState s = column.getBlock(y);
			if (s.isAir()) {
				continue;
			}
			boolean open = true;
			for (int k = 1; k <= HEADROOM; k++) {
				if (!column.getBlock(y + k).isAir()) {
					open = false;
					break;
				}
			}
			if (open) {
				ground = y;
			}
		}
		if (ground < 0) {
			return Optional.empty();
		}
		BlockPos origin = new BlockPos(x, ground, z);
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new HellGatePiece(origin, rot))));
	}

	/** The Gate's origin (its front, local 0,0,0) for a start chunk: local z {@link #CENTRE_Z} lands on the chunk's middle. */
	public static BlockPos originFor(ChunkPos chunk, Rotation rot, int y) {
		BlockPos middle = new BlockPos(chunk.getMiddleBlockX(), y, chunk.getMiddleBlockZ());
		BlockPos ahead = new HideoutCanvas(null, null, middle, rot, 0L, null).at(0, 0, CENTRE_Z);
		return new BlockPos(2 * middle.getX() - ahead.getX(), y, 2 * middle.getZ() - ahead.getZ());
	}

	@Override
	public StructureType<?> type() {
		return HellGateWorldgen.TYPE;
	}
}
