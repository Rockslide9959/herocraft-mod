package com.projecthero.mod.client.ironman.nano;

import com.projecthero.mod.client.ironman.nanite.NaniteView;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.nanite.EraFourUnit;
import com.projecthero.mod.ironman.nano.NanoClip;
import com.projecthero.mod.ironman.suit.EraFour;

import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: a player's nanotech as it is drawn: the clip, whose suit it is, how fast it runs and which parts there are nanites for. All five
 * Era IV suits play a clip of the same length, each on a clock of its own ({@link EraFourUnit}). The Mk XII is not one of them: {@link WraithShift}.
 *
 * @param parts bit n: part n of {@code NanoRig.PARTS} is built
 */
record NanoShow(NanoClip clip, NanoLook look, float speed, int parts) {
	static final int ALL = 63;
	/** No nanotech of Era IV on this player. */
	private static final NanoShow NOTHING = new NanoShow(NanoClip.IDLE, null, 1f, 0);
	private static final int[] PART = { NaniteView.HEAD, NaniteView.BODY, NaniteView.RIGHT_ARM, NaniteView.LEFT_ARM, NaniteView.LEGS, NaniteView.LEGS };

	static NanoShow of(Player p) {
		EraFourUnit.Clip e = EraFourUnit.clip(p);
		if (e.suit().isEmpty() && !EraFour.is(IronManArmor.wornSuitId(p))) {
			return NOTHING;
		}
		String suit = e.suit().isEmpty() ? IronManArmor.wornSuitId(p) : e.suit();
		int parts = 0;
		for (int i = 0; i < 6; i++) {
			parts |= NaniteView.shows(p, null, suit, PART[i]) ? 1 << i : 0;
		}
		boolean unit = e.folded() || (parts & 1 << NanoRig.BODY) == 0; // (an empty suit is down to its unit)
		if (e.dir() == 0) {
			return new NanoShow(NanoClip.idle(unit), NanoLook.of(suit), 1f, parts);
		}
		float speed = NanoClip.UP_DONE * 20f / Math.max(1, e.ticks());
		return new NanoShow(new NanoClip(unit, e.dir() > 0 ? NanoClip.UP : NanoClip.DOWN, e.start(), 0L, 0f, e.done()), NanoLook.of(suit), speed, parts);
	}

	float time(double now) {
		return (float) (Math.max(0.0, now - clip.start()) / 20.0 * speed);
	}

	/** Is it a nanotech suit of Era IV at all? */
	boolean any() {
		return look != null;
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
