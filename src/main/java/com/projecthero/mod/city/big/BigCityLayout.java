package com.projecthero.mod.city.big;

import com.projecthero.mod.city.CityLayout;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** What belongs where in a big City, for the repair system: the very chunks the City was painted from. */
public final class BigCityLayout implements CityLayout {
	public final CityPlan plan;

	BigCityLayout(CityPlan plan) {
		this.plan = plan;
	}

	/** The chunk's drawing, or null if it can't be known just now (a chunk of the outer edge that isn't loaded). */
	private Drawings.Drawn drawn(ServerLevel level, int chunkX, int chunkZ) {
		if (!plan.covers(chunkX, chunkZ, 0)) {
			return null;
		}
		int[] natural = null;
		if (BigCityPiece.wild(plan, new ChunkPos(chunkX, chunkZ))) {
			LevelChunk c = level.getChunkSource().getChunkNow(chunkX, chunkZ);
			natural = c == null ? null : natural(level, c);
			if (natural == null) {
				return null;
			}
		}
		return Drawings.get(plan, chunkX, chunkZ, natural);
	}

	/** How high the land was before the City came, as the chunk's own piece remembers it; or null. */
	private static int[] natural(ServerLevel level, LevelChunk c) {
		StructureStart s = c.getStartForStructure(level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BigCityStructure.KEY));
		return s != null && s.isValid() && s.getPieces().get(0) instanceof BigCityPiece p ? p.natural() : null;
	}

	/** One of the City's chunks has loaded: draw it now, in the background, so that the first question finds it ready. */
	static void chunkLoaded(CityPlan plan, ServerLevel level, LevelChunk c) {
		int[] natural = null;
		if (BigCityPiece.wild(plan, c.getPos())) {
			natural = natural(level, c);
			if (natural == null) {
				return;
			}
		}
		Drawings.loaded(plan, c.getPos().x, c.getPos().z, natural);
	}

	@Override
	public Part at(ServerLevel level, BlockPos pos) {
		if (com.projecthero.mod.city.lair.Lairs.covers(level, pos)) {
			return null; // a hidden base is here for now
		}
		Drawings.Drawn d = drawn(level, pos.getX() >> 4, pos.getZ() >> 4);
		return d == null ? null : d.at(pos.getY() - d.minY, ((pos.getZ() & 15) << 4) | (pos.getX() & 15));
	}

	@Override
	public void forEach(ServerLevel level, BoundingBox clip, Visitor out) {
		for (int cz = clip.minZ() >> 4; cz <= clip.maxZ() >> 4; cz++) {
			for (int cx = clip.minX() >> 4; cx <= clip.maxX() >> 4; cx++) {
				Drawings.Drawn d = drawn(level, cx, cz);
				if (d == null) {
					continue;
				}
				for (int y = Math.max(clip.minY(), d.minY); y <= Math.min(clip.maxY(), d.minY + d.height - 1); y++) {
					if (d.blank(y - d.minY)) {
						continue;
					}
					for (int i = 0; i < 256; i++) {
						int x = (cx << 4) + (i & 15);
						int z = (cz << 4) + (i >> 4);
						if (x < clip.minX() || x > clip.maxX() || z < clip.minZ() || z > clip.maxZ()) {
							continue;
						}
						Part p = d.at(y - d.minY, i);
						BlockPos at = p == null ? null : new BlockPos(x, y, z);
						if (at != null && !com.projecthero.mod.city.lair.Lairs.covers(level, at)) {
							out.accept(at, p.state(), p.kind());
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
