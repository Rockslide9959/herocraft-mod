package com.projecthero.mod.city;

import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/** v0.18.11 City v2: the {@link CityLayout} of a City made of template pieces (today's jigsaw City), read through {@link CityBlueprint}. */
public final class TemplateCityLayout implements CityLayout {
	/** The City reaches this far around its pieces: the grass between the houses is part of it, the woods beyond aren't. */
	public static final int MARGIN = 12;
	/** A street bent onto the land can end up this far above or below its piece's box. */
	private static final int BEND = 24;
	private static final StructurePiece[] NONE = {};

	private final int margin;
	private final BoundingBox bounds;
	private final List<StructurePiece> pieces;
	/** chunk -> the pieces over it, last placed first (a building comes after the plate it stands on). */
	private final Long2ObjectOpenHashMap<StructurePiece[]> byChunk = new Long2ObjectOpenHashMap<>();
	/** Street level of each 4x4 column group, worked out on first use. */
	private final Long2ObjectOpenHashMap<Integer> levels = new Long2ObjectOpenHashMap<>();

	public TemplateCityLayout(BoundingBox bounds, List<StructurePiece> pieces) {
		this(bounds, pieces, MARGIN);
	}

	/** {@code margin}: how far the City reaches around its pieces. */
	TemplateCityLayout(BoundingBox bounds, List<StructurePiece> pieces, int margin) {
		this.margin = margin;
		this.bounds = bounds;
		this.pieces = pieces;
	}

	private StructurePiece[] over(int x, int z) {
		long key = ChunkPos.asLong(x >> 4, z >> 4);
		StructurePiece[] found = byChunk.get(key);
		if (found == null) {
			int x0 = x >> 4 << 4, z0 = z >> 4 << 4;
			List<StructurePiece> out = new ArrayList<>();
			for (int i = pieces.size() - 1; i >= 0; i--) {
				if (pieces.get(i).getBoundingBox().intersects(x0, z0, x0 + 15, z0 + 15)) {
					out.add(pieces.get(i));
				}
			}
			found = out.isEmpty() ? NONE : out.toArray(NONE);
			byChunk.put(key, found);
		}
		return found;
	}

	/** The pieces whose footprint touches the chunk at {@code x, z}, last placed first. */
	List<StructurePiece> piecesOver(int x, int z) {
		return List.of(over(x, z));
	}

	@Override
	public Part at(ServerLevel level, BlockPos pos) {
		for (StructurePiece piece : over(pos.getX(), pos.getZ())) {
			BlockState s = CityBlueprint.expectedIn(level, piece, pos);
			if (s != null) {
				return new Part(s, kind(piece, pos, s));
			}
		}
		return null;
	}

	@Override
	public Part identify(ServerLevel level, BlockPos pos, BlockState was) {
		Part p = CityLayout.super.identify(level, pos, was);
		if (p != null) {
			return p;
		}
		for (StructurePiece piece : over(pos.getX(), pos.getZ())) {
			BoundingBox b = piece.getBoundingBox();
			if (pos.getX() < b.minX() || pos.getX() > b.maxX() || pos.getZ() < b.minZ() || pos.getZ() > b.maxZ()
					|| pos.getY() < b.minY() - BEND || pos.getY() > b.maxY() + BEND) {
				continue;
			}
			int row = CityBlueprint.bentRow(level, piece, pos, was);
			if (row >= 0) {
				return new Part(was, row == 0 ? was.is(BlockTags.DIRT) ? Kind.GROUND : Kind.ROAD : Kind.BUILDING);
			}
		}
		return null;
	}

	@Override
	public void forEach(ServerLevel level, BoundingBox clip, Visitor out) {
		for (int i = 0; i < pieces.size(); i++) {
			StructurePiece piece = pieces.get(i);
			if (!piece.getBoundingBox().intersects(clip)) {
				continue;
			}
			// a piece placed later clears its own box: what an earlier one had in there says nothing any more
			List<BoundingBox> later = new ArrayList<>();
			for (StructurePiece other : pieces.subList(i + 1, pieces.size())) {
				if (!CityBlueprint.isBent(other) && other.getBoundingBox().intersects(clip) && other.getBoundingBox().intersects(piece.getBoundingBox())) {
					later.add(other.getBoundingBox());
				}
			}
			CityBlueprint.forEachExpected(level, piece, clip, (pos, state) -> {
				for (BoundingBox b : later) {
					if (b.isInside(pos)) {
						return;
					}
				}
				out.accept(pos, state, kind(piece, pos, state));
			});
		}
	}

	private Kind kind(StructurePiece piece, BlockPos pos, BlockState s) {
		if (s.is(BlockTags.DIRT) && pos.getY() <= piece.getBoundingBox().minY() + 3) {
			return Kind.GROUND;
		}
		ResourceLocation id = CityBlueprint.templateId(piece);
		String path = id == null ? "" : id.getPath();
		if (path.contains("street/") || path.contains("streets/")) {
			return pos.getY() == piece.getBoundingBox().minY() ? Kind.ROAD : Kind.BUILDING;
		}
		// a downtown block's plate: its pavement is road, what stands on it (benches, lamps) isn't
		return path.contains("city/block/") && s.canOcclude() ? Kind.ROAD : Kind.BUILDING;
	}

	@Override
	public int streetLevel(int x, int z) {
		if (x < bounds.minX() - margin || x > bounds.maxX() + margin || z < bounds.minZ() - margin || z > bounds.maxZ() + margin) {
			return NOT_CITY;
		}
		long key = ChunkPos.asLong(x >> 2, z >> 2);
		Integer known = levels.get(key);
		if (known == null) {
			known = nearestLevel((x >> 2 << 2) + 2, (z >> 2 << 2) + 2);
			levels.put(key, known);
		}
		return known;
	}

	private int nearestLevel(int x, int z) {
		int best = NOT_CITY;
		int bestDist = margin + 3;
		for (StructurePiece piece : pieces) {
			BoundingBox b = piece.getBoundingBox();
			int dist = Math.max(Math.max(b.minX() - x, x - b.maxX()), Math.max(Math.max(b.minZ() - z, z - b.maxZ()), 0));
			if (dist < bestDist || dist == bestDist && b.minY() > best) {
				bestDist = dist;
				best = b.minY();
			}
		}
		return best;
	}
}
