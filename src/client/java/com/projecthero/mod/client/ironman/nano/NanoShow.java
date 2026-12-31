package com.projecthero.mod.client.ironman.nano;

import com.projecthero.mod.client.ironman.nanite.NaniteView;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.endosym.EndoSymClip;
import com.projecthero.mod.ironman.nanite.EraFourUnit;
import com.projecthero.mod.ironman.nano.NanoClip;
import com.projecthero.mod.ironman.endosym.EndoSymSuit;
import com.projecthero.mod.ironman.suit.EraFour;

import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: a player's nanotech as it is drawn: the clip, whose suit it is, how fast it runs and which parts there are nanites for. The Mk XII
 * runs its own clip at its own speed (1). An Era IV suit plays the same clip on a faster clock ({@link EraFourUnit}).
 *
 * @param parts bit n: part n of {@code NanoRig.PARTS} is built
 * @param endo the Mk XVIII's own clip: where it took hold (null: another suit)
 */
record NanoShow(NanoClip clip, NanoLook look, float speed, int parts, EndoSymClip endo) {
	static final int ALL = 63;
	private static final int[] PART = { NaniteView.HEAD, NaniteView.BODY, NaniteView.RIGHT_ARM, NaniteView.LEFT_ARM, NaniteView.LEGS, NaniteView.LEGS };

	static NanoShow of(Player p) {
		NanoClip c = NanoClip.of(p);
		EndoSymClip flow = EndoSymClip.of(p);
		if (flow.dir() != 0 && !c.active()) {
			return new NanoShow(new NanoClip(false, flow.dir() > 0 ? NanoClip.UP : NanoClip.DOWN, flow.start(), 0L, 0f, flow.done()), NanoLook.of(EndoSymSuit.SUIT),
					NanoClip.UP_DONE * 20f / Math.max(1, flow.ticks()), parts(p, EndoSymSuit.SUIT), flow);
		}
		EraFourUnit.Clip e;
		if (c.active() || c.unit() || (e = EraFourUnit.clip(p)).suit().isEmpty() && !EraFour.is(IronManArmor.wornSuitId(p))) {
			return new NanoShow(c, NanoLook.WRAITH, 1f, ALL, null);
		}
		String suit = e.suit().isEmpty() ? IronManArmor.wornSuitId(p) : e.suit();
		int parts = parts(p, suit);
		boolean unit = !EndoSymSuit.SUIT.equals(suit) && (e.folded() || (parts & 1 << NanoRig.BODY) == 0); // (an empty suit is down to its unit; the living one has none)
		if (e.dir() == 0) {
			return new NanoShow(NanoClip.idle(unit), NanoLook.of(suit), 1f, parts, null);
		}
		float speed = NanoClip.UP_DONE * 20f / Math.max(1, e.ticks());
		return new NanoShow(new NanoClip(unit, e.dir() > 0 ? NanoClip.UP : NanoClip.DOWN, e.start(), 0L, 0f, e.done()), NanoLook.of(suit), speed, parts, null);
	}

	private static int parts(Player p, String suit) {
		int parts = 0;
		for (int i = 0; i < 6; i++) {
			parts |= NaniteView.shows(p, null, suit, PART[i]) ? 1 << i : 0;
		}
		return parts;
	}

	float time(double now) {
		return speed == 1f ? clip.time(now) : (float) (Math.max(0.0, now - clip.start()) / 20.0 * speed);
	}

	boolean active() {
		return clip.active();
	}

	boolean up() {
		return clip.up();
	}

	boolean unit() {
		return clip.unit();
	}

	boolean done() {
		return clip.done();
	}

	float end() {
		return clip.end();
	}

	boolean has(int part) {
		return (parts & 1 << part) != 0;
	}
}
