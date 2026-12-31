package com.projecthero.mod.city.big;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** One chunk of a big City. It only remembers which City, and at the outer edge how high the land was before. */
public final class BigCityPiece extends StructurePiece {
	private final long city;
	/** The natural ground per column (x + z * 16), where the City runs out into the land; else null. Kept for repairs. */
	private int[] natural;
	/** The {@link CityLook} the chunk was built with (0: before there were any). */
	private int look;

	BigCityPiece(CityPlan p, ChunkPos chunk) {
		super(BigCities.PIECE, 0, new BoundingBox(chunk.getMinBlockX(), Underground.lowest(p) - 2, chunk.getMinBlockZ(), chunk.getMaxBlockX(),
				p.maxLevel() + 147, chunk.getMaxBlockZ()));
		this.city = p.id();
	}

	public BigCityPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
		super(BigCities.PIECE, tag);
		this.city = tag.getLong("City");
		int[] n = tag.getIntArray("Natural");
		this.natural = n.length == 256 ? n : null;
		this.look = tag.getInt("Look");
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
		tag.putLong("City", city);
		tag.putInt("Look", look);
		if (natural != null) {
			tag.putIntArray("Natural", natural);
		}
	}

	public long city() {
		return city;
	}

	int look() {
		return look;
	}

	void look(int version) {
		look = version;
	}

	public int[] natural() {
		return natural;
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
		CitySites sites = CitySites.of(level.getLevel());
		CityPlan p = sites == null ? null : sites.byId(city);
		if (p != null) {
			build(p, level, chunk);
		}
	}

	void build(CityPlan p, WorldGenLevel level, ChunkPos chunk) {
		if (natural == null && wild(p, chunk)) {
			ChunkAccess c = level.getChunk(chunk.x, chunk.z);
			int[] n = new int[256];
			for (int i = 0; i < 256; i++) {
				n[i] = c.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, i & 15, i >> 4);
			}
			natural = n;
		}
		look = CityLook.current();
		CityWriter.write(CityPainter.paint(p, chunk.x, chunk.z, natural), level);
	}

	/** True if any column of the chunk is out where the City's ground gives way to the land. */
	static boolean wild(CityPlan p, ChunkPos chunk) {
		int u0 = chunk.getMinBlockX() - p.cx;
		int v0 = chunk.getMinBlockZ() - p.cz;
		return p.wildness(u0, v0) > 0 || p.wildness(u0 + 15, v0) > 0 || p.wildness(u0, v0 + 15) > 0 || p.wildness(u0 + 15, v0 + 15) > 0;
	}
}
