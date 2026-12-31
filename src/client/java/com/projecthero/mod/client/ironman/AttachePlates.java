package com.projecthero.mod.client.ironman;

import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.suit.AttacheFilm;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.PortableForm;
import com.projecthero.mod.ironman.suit.PortableForms;

import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: the Stark Attache's suit-up and suit-down as the film {@link AttacheFilm}, in solid pieces ({@link SuitFilmPlates}).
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
		return new SuitFilmPlates.Solid(new AttacheFilm.Moment(up(form), age(form, frame), own(player)));
	}

	/** Is this the wearer's own first person (he then holds his arms up in front of him, where he can see them)? */
	static boolean own(Player player) {
		return IronManGantryPlates.armsRound(player) != GantryTimeline.SIDEWAYS;
	}

	/** The film second {@code player}'s suitcase film is at, or NaN outside one. */
	public static float second(Player player, float partialTick) {
		PortableForm form = IronManPortableClient.form(player);
		float frame = IronManPortableClient.frame(player, partialTick);
		return form == null || !film(form) || Float.isNaN(frame) ? Float.NaN : AttacheFilm.film(up(form), age(form, frame));
	}
}
