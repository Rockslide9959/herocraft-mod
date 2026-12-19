package com.projecthero.mod.dinocharge.zord;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind;

/**
 * v0.18.8 (user: "all 5 Zords never combine at once"): the Dino Charge Megazord is always THREE Zords -- the T-Rex as the body
 * and two more as the arms. The four formations, in the order a formation is picked or cycled through:
 * <ul>
 * <li>Tri-Stego (the default): Tricera drill on the left arm, Stego shield on the right.</li>
 * <li>Stego-Raptor: Raptor blade on the left, Stego shield on the right.</li>
 * <li>Para-Raptor: Raptor blade on the left, Para blaster on the right.</li>
 * <li>Para-Stego: Stego shield on the left, Para blaster on the right.</li>
 * </ul>
 * Left and right are the Megazord's own (left = model +X). The five-Zord Megazord of v0.18.7 is retired.
 */
public enum MegazordFormation {
	TRI_STEGO("tri_stego", Kind.TRICERA, Kind.STEGO),
	STEGO_RAPTOR("stego_raptor", Kind.RAPTOR, Kind.STEGO),
	PARA_RAPTOR("para_raptor", Kind.RAPTOR, Kind.PARA),
	PARA_STEGO("para_stego", Kind.STEGO, Kind.PARA);

	public final String id;
	public final Kind left, right;

	MegazordFormation(String id, Kind left, Kind right) {
		this.id = id;
		this.left = left;
		this.right = right;
	}

	public static MegazordFormation byIndex(int i) {
		MegazordFormation[] v = values();
		return v[Math.floorMod(i, v.length)];
	}

	public boolean uses(Kind k) {
		return k == Kind.TREX || k == left || k == right;
	}

	public boolean has(Kind k) {
		return k == left || k == right;
	}

	/** The arm module's texture / geo name for one side: tricera, stego, raptor or para. */
	public static String armName(Kind k) {
		return switch (k) {
			case TRICERA -> "tricera";
			case STEGO -> "stego";
			case RAPTOR -> "raptor";
			case PARA -> "para";
			case TREX -> "trex";
		};
	}

	/** Can this formation form from these Zord kinds, with {@code must} (the caller's own Zord) in it? */
	public boolean possible(Collection<Kind> kinds, @Nullable Kind must) {
		return kinds.contains(Kind.TREX) && kinds.contains(left) && kinds.contains(right) && (must == null || uses(must));
	}

	/** Every formation possible from these kinds (with the caller's Zord in it), in order. */
	public static List<MegazordFormation> possibleFrom(Collection<Kind> kinds, @Nullable Kind must) {
		List<MegazordFormation> out = new ArrayList<>();
		for (MegazordFormation f : values()) {
			if (f.possible(kinds, must)) {
				out.add(f);
			}
		}
		return out;
	}

	/** The caller's pick ({@code wanted}, an index) if it is possible, otherwise the first possible one; null if none is. */
	public static @Nullable MegazordFormation pick(Collection<Kind> kinds, @Nullable Kind must, int wanted) {
		List<MegazordFormation> ok = possibleFrom(kinds, must);
		if (ok.isEmpty()) {
			return null;
		}
		MegazordFormation w = byIndex(wanted);
		return ok.contains(w) ? w : ok.get(0);
	}

	/** The next possible formation after {@code current} (for the V tap), or {@code current} if it is the only one. */
	public static @Nullable MegazordFormation next(Collection<Kind> kinds, @Nullable Kind must, int current) {
		List<MegazordFormation> ok = possibleFrom(kinds, must);
		if (ok.isEmpty()) {
			return null;
		}
		for (int i = 1; i <= values().length; i++) {
			MegazordFormation f = byIndex(current + i);
			if (ok.contains(f)) {
				return f;
			}
		}
		return ok.get(0);
	}
}
