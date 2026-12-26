package com.projecthero.mod.city.big;

import com.projecthero.mod.city.CityLayout;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** What belongs where in a big City, for the repair system: the very chunks the City was painted from. */
public final class BigCityLayout implements CityLayout {
	public final CityPlan plan;

	BigCityLayout(CityPlan plan) {
		this.plan = plan;
	}

	/** The painted chunk, or null if it can't be known just now (a chunk of the outer edge that isn't loaded). */
	private ChunkCanvas canvas(ServerLevel level, int chunkX, int chunkZ) {
		if (!plan.covers(chunkX, chunkZ, 0)) {
			return null;
		}
		int[] natural = null;
		if (BigCityPiece.wild(plan, new net.minecraft.world.level.ChunkPos(chunkX, chunkZ))) {
			LevelChunk c = level.getChunkSource().getChunkNow(chunkX, chunkZ);
			StructureStart s = c == null ? null : c.getStartForStructure(level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BigCityStructure.KEY));
			if (s == null || !s.isValid() || !(s.getPieces().get(0) instanceof BigCityPiece p) || p.natural() == null) {
				return null;
			}
			natural = p.natural();
		}
		return CityPainter.canvas(plan, chunkX, chunkZ, natural);
	}

	private static Part part(ChunkCanvas c, int row) {
		BlockState s = c.cells[row];
		if (s == null || s.isAir() || s.getBlock() instanceof LiquidBlock) {
			return null;
		}
		return new Part(s, switch (c.kinds[row]) {
			case ChunkCanvas.GROUND -> Kind.GROUND;
			case ChunkCanvas.ROAD -> Kind.ROAD;
			default -> Kind.BUILDING;
		});
	}

	@Override
	public Part at(ServerLevel level, BlockPos pos) {
		ChunkCanvas c = canvas(level, pos.getX() >> 4, pos.getZ() >> 4);
		int row = c == null ? -1 : pos.getY() - c.minY;
		return row < 0 || row >= c.height ? null : part(c, (row << 8) | ((pos.getZ() & 15) << 4) | (pos.getX() & 15));
	}

	@Override
	public void forEach(ServerLevel level, BoundingBox clip, Visitor out) {
		for (int cz = clip.minZ() >> 4; cz <= clip.maxZ() >> 4; cz++) {
			for (int cx = clip.minX() >> 4; cx <= clip.maxX() >> 4; cx++) {
				ChunkCanvas c = canvas(level, cx, cz);
				if (c == null) {
					continue;
				}
				for (int y = Math.max(clip.minY(), c.minY); y <= Math.min(clip.maxY(), c.minY + c.height - 1); y++) {
					for (int i = 0; i < 256; i++) {
						int x = (cx << 4) + (i & 15);
						int z = (cz << 4) + (i >> 4);
						if (x < clip.minX() || x > clip.maxX() || z < clip.minZ() || z > clip.maxZ()) {
							continue;
						}
						Part p = part(c, ((y - c.minY) << 8) | i);
						if (p != null) {
							out.accept(new BlockPos(x, y, z), p.state(), p.kind());
						}
					}
				}
			}
		}
	}

	@Override
	public int streetLevel(int x, int z) {
		int u = x - plan.cx;
		int v = z - plan.cz;
		if (u < -plan.half || v < -plan.half || u >= plan.half || v >= plan.half || plan.wildness(u, v) > 0.6) {
			return NOT_CITY;
		}
		return (int) Math.floor(plan.groundAt(u, v));
	}

	/** The building at a world position ({@link Lot#type}), or null on the street. */
	public Lot lotAt(BlockPos pos) {
		return plan.lotAt(pos.getX() - plan.cx, pos.getZ() - plan.cz);
	}

	public BoundingBox boxOf(Lot l) {
		Model m = Models.of(l);
		return new BoundingBox(l.u() + plan.cx, l.level() + m.lowest(), l.v() + plan.cz, l.maxU() + plan.cx, l.level() + m.highest(), l.maxV() + plan.cz);
	}
}
