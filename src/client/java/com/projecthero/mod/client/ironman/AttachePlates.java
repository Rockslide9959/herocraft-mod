package com.projecthero.mod.client.ironman;

import com.projecthero.mod.client.ironman.IronManPlates.Hinge;
import com.projecthero.mod.client.ironman.IronManPlates.Plate;
import com.projecthero.mod.ironman.suit.AttacheFilm;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.PortableForm;
import com.projecthero.mod.ironman.suit.PortableForms;

import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: the Stark Attache's suit-up and suit-down in plates ({@link IronManPlates}), on the {@link AttacheFilm} timetable.
 */
public final class AttachePlates {
	private AttachePlates() {
	}

	/** Is {@code form} one of the attache's two (drawn in plates, never texel by texel)? */
	public static boolean film(PortableForm form) {
		return form == PortableForms.MK3_ATTACHE_UNFOLD || form == PortableForms.MK3_ATTACHE_FOLD;
	}

	/** Suiting up (true) or down. */
	public static boolean up(PortableForm form) {
		return form == PortableForms.MK3_ATTACHE_UNFOLD;
	}

	/** Ticks into the sequence (it stops at the last one). */
	public static float age(PortableForm form, float frame) {
		return up(form) ? frame : form.beats().total() - frame;
	}

	static IronManPlates.Choreo of(Player player, float partialTick) {
		if (!IronManSuitFx.of(player).portable()) {
			return null;
		}
		PortableForm form = IronManPortableClient.form(player);
		float frame = IronManPortableClient.frame(player, partialTick);
		if (!film(form) || Float.isNaN(frame)) {
			return null;
		}
		boolean up = up(form);
		float age = age(form, frame);
		return (part, face, row, rows, col, cols, p) -> plate(up, age, part, face, row, col, p);
	}

	private static void plate(boolean up, float age, int part, int face, int row, int col, Plate p) {
		if (part == IronManPlates.HEAD && face == IronManPlates.FRONT) {
			// the faceplate: up over the brow, then down
			float k = AttacheFilm.face(up, age);
			if (k <= 0.02f) {
				p.hide();
			} else if (k < 1f) {
				p.shut(0.25f + 0.75f * k, Hinge.TOP_EDGE, 100f);
			}
			return;
		}
		float late = face == IronManPlates.FRONT ? 0f : face == IronManPlates.BACK ? 2f : face == IronManPlates.TOP ? 0.6f : 1.2f;
		int r = row;
		if (part == IronManPlates.HEAD) {
			// from behind the neck: the back, then the crown (its back half first), then the sides
			late = face == IronManPlates.BACK ? 0f : face == IronManPlates.TOP ? 1.7f - 0.7f * row : 1f + 0.8f * (1 - col);
			r = face == IronManPlates.TOP ? 1 : row;
		} else if (face == IronManPlates.BOTTOM && (part == IronManPlates.R_ARM || part == IronManPlates.L_ARM)) {
			r = 3; // the fist closes with the last band
		}
		float t = up ? (age - AttacheFilm.shutAt(part, r, late)) / AttacheFilm.PLATE
				: 1f - (age - AttacheFilm.openAt(part, r, late)) / AttacheFilm.PLATE;
		switch (part) {
			case IronManPlates.R_BOOT, IronManPlates.L_BOOT -> {
				if (face == IronManPlates.BOTTOM) {
					// the sole lies ready under the foot
					if (t <= -0.4f) {
						p.hide();
					}
					return;
				}
				// petals lying open on the floor round the foot
				p.shut(t, Hinge.BOTTOM_EDGE, 88f);
			}
			case IronManPlates.HEAD -> {
				if (face == IronManPlates.BACK) {
					p.shut(t, Hinge.BOTTOM_EDGE, 125f);
				} else if (face == IronManPlates.BOTTOM) {
					p.shut(t, Hinge.BACK_EDGE, 40f);
				} else {
					p.shut(t, Hinge.BACK_EDGE, 115f);
				}
			}
			case IronManPlates.BODY -> {
				switch (face) {
					// the front opens like a pair of doors, the sides and the back follow it round
					case IronManPlates.FRONT, IronManPlates.BACK -> p.shut(t, col == 0 ? Hinge.OUTER_EDGE : Hinge.INNER_EDGE, 125f);
					case IronManPlates.TOP -> p.shut(t, Hinge.BACK_EDGE, 110f);
					case IronManPlates.BOTTOM -> p.shut(t, Hinge.FRONT_EDGE, 30f);
					default -> p.shut(t, Hinge.BACK_EDGE, 100f);
				}
			}
			default -> {
				// arms and legs: scales, each hinged at its upper edge, laid down one after another away from the chest
				if (face == IronManPlates.TOP) {
					p.shut(t, Hinge.INNER_EDGE, 100f);
				} else if (face == IronManPlates.BOTTOM) {
					p.shut(t, Hinge.BACK_EDGE, 60f);
				} else {
					p.shut(t, Hinge.TOP_EDGE, face == IronManPlates.INNER ? 45f : 120f);
				}
			}
		}
	}
}
