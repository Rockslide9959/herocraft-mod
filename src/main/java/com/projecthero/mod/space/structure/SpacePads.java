package com.projecthero.mod.space.structure;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * v0.17.7 space travel, phase 2: the level ground the planet generator makes under a flattening {@link SpaceTemplateStructure}
 * (the planet generators don't run vanilla's beardifier). Inside a pad's footprint the ground is set to the pad's height; round
 * it the natural ground blends back over {@link #MARGIN} blocks.
 */
public final class SpacePads {
	public static final int MARGIN = 10;

	/** One pad: the footprint (inclusive) and the ground Y (the top solid block). */
	public record Pad(int x0, int z0, int x1, int z1, int ground) {
		/** Horizontal distance from (x, z) to the footprint (0 inside). */
		public double distance(int x, int z) {
			int dx = Math.max(0, Math.max(x0 - x, x - x1)), dz = Math.max(0, Math.max(z0 - z, z - z1));
			return Math.sqrt(dx * dx + dz * dz);
		}
	}

	private SpacePads() {
	}

	/** The pads that reach chunk {@code cp} (from the structure starts referenced there). */
	public static List<Pad> near(StructureManager structures, ChunkPos cp) {
		List<Pad> out = new ArrayList<>();
		if (structures == null) {
			return out;
		}
		for (StructureStart s : structures.startsForStructure(cp, st -> st instanceof SpaceTemplateStructure t && t.flatten())) {
			SpaceTemplateStructure t = (SpaceTemplateStructure) s.getStructure();
			for (StructurePiece p : s.getPieces()) {
				if (p instanceof SpaceTemplatePiece sp) {
					BoundingBox b = p.getBoundingBox();
					out.add(new Pad(b.minX(), b.minZ(), b.maxX(), b.maxZ(), sp.templatePosition().getY() + t.groundLayer()));
				}
			}
		}
		return out;
	}

	/** The ground height after the pads (natural {@code h} far away, the pad's height inside). */
	public static double apply(List<Pad> pads, int x, int z, double h) {
		for (Pad p : pads) {
			double d = p.distance(x, z);
			if (d < MARGIN) {
				double w = d <= 0 ? 0 : smooth(d / MARGIN);
				h = p.ground + 0.5 + (h - p.ground - 0.5) * w;
			}
		}
		return h;
	}

	/** Whether (x, z) is on or near a pad (no boulders, spires or vents there). */
	public static boolean touches(List<Pad> pads, double x, double z, double extra) {
		for (Pad p : pads) {
			if (p.distance((int) Math.floor(x), (int) Math.floor(z)) < MARGIN + extra) {
				return true;
			}
		}
		return false;
	}

	private static double smooth(double t) {
		t = Math.max(0, Math.min(1, t));
		return t * t * (3 - 2 * t);
	}
}
