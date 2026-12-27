package com.projecthero.mod.ironman.gear;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.ui.IronManUiLayout;

/**
 * v0.15.1, redesigned v0.17.7 (user: "make the stark gear screen better"): the pure (no client classes) layout and status rules of
 * the Stark Gear screen, kept in the common source set so the menu places its slots with the same numbers and gametests can check
 * every line fits without a client.
 *
 * <pre>
 *   y 5                 title
 *   x 6..110    y 16..140  INFO panel   -- the hovered / worn item: what it does, what it calls, its range
 *   x 114..198  y 16..140  BODY panel   -- a holographic, slowly turning model of you; each gear slot sits on the body where it is
 *                                          worn ({@link #BODY_SLOTS}: today only the IMPLANT at the right forearm)
 *   x 202..306  y 16..140  STATUS panel -- live: suit calling, bound platforms, suits ready, the Hulkbuster Uplink
 *   y 148 / 206          player inventory / hotbar, centred
 * </pre>
 * New body slots are new {@link BodySlot} rows (a place inside the body panel plus the point on the model its leader line goes
 * to); the menu adds one slot per row, the screen draws them, nothing else moves.
 */
public final class StarkGearLayout {
	public static final int W = 312;
	public static final int H = 230;
	public static final int TITLE_Y = 5;
	public static final int PANEL_Y = 16;
	public static final int PANEL_H = 124;
	public static final int INFO_X = 6;
	public static final int INFO_W = 104;
	public static final int BODY_X = 114;
	public static final int BODY_W = 84;
	public static final int STATUS_X = 202;
	public static final int STATUS_W = 104;
	public static final int PAD = 5;
	public static final int LINE_H = 10;
	/** Inventory: 9 x 18 px, centred. */
	public static final int INV_X = (W - 9 * 18) / 2 + 1;
	public static final int INV_Y = 148;
	public static final int HOTBAR_Y = 206;

	/**
	 * A gear slot on the body: where its 16 px slot sits (screen space, top-left) and the point on the turning model its leader
	 * line goes to -- {@code side} blocks to the model's right (negative = its own right side) and {@code height} blocks up from the
	 * feet.
	 */
	public record BodySlot(String id, String labelKey, int x, int y, float side, float height) {
	}

	/** Today: the Subdermal Micro-Repeaters implant, at the right forearm. */
	public static final BodySlot[] BODY_SLOTS = {
			new BodySlot("implant", "screen.projecthero.stark_gear.slot", BODY_X + BODY_W - 22, PANEL_Y + PANEL_H - 24, -0.36f, 0.78f) };

	private StarkGearLayout() {
	}

	/** One status line's colour family. */
	public enum Tone {
		GOOD, BAD, WARN, OFF
	}

	/** One status line: label, value (with its format args) and tone. */
	public record Row(String labelKey, String valueKey, Object[] valueArgs, Tone tone) {
	}

	private static final String P = "screen.projecthero.stark_gear.";

	/**
	 * The live status lines: {@code repeaters} worn, {@code platforms} bound to you, {@code callable} suits you could call now (-1 = not known yet), and whether you carry the
	 * Hulkbuster Uplink.
	 */
	public static List<Row> rows(boolean repeaters, int platforms, int callable, boolean uplink) {
		return rows(repeaters, platforms, callable, uplink, false);
	}

	/** v0.18.11: as above, saying whose Uplink it is: the Hulkbuster I's, the V2's ({@code uplink2}) or both. */
	public static List<Row> rows(boolean repeaters, int platforms, int callable, boolean uplink, boolean uplink2) {
		List<Row> out = new ArrayList<>();
		out.add(repeaters ? new Row(P + "calling", P + "on", new Object[0], Tone.GOOD)
				: new Row(P + "calling", P + "off", new Object[0], Tone.BAD));
		out.add(new Row(P + "platforms", P + "count", new Object[] { Math.max(0, platforms) }, platforms > 0 ? Tone.GOOD : Tone.OFF));
		if (callable < 0 || !repeaters) {
			out.add(new Row(P + "suits", P + "none", new Object[0], Tone.OFF));
		} else {
			out.add(new Row(P + "suits", P + "count", new Object[] { callable }, callable > 0 ? Tone.GOOD : Tone.WARN));
		}
		out.add(uplink || uplink2 ? new Row(P + "uplink", P + (!uplink2 ? "carried" : uplink ? "carried_both" : "carried_v2"), new Object[0], Tone.GOOD)
				: new Row(P + "uplink", P + "none", new Object[0], Tone.OFF));
		return out;
	}

	/** The INFO panel's lines (lang keys, each wrapped to the panel) for the item in focus: the Micro-Repeaters, or an empty slot. */
	/** v0.18.11 (user): what the House Party Protocol does. */
	public static String[] partyKeys() {
		return new String[] { P + "info.party.what", P + "info.party.home", P + "info.party.wait" };
	}

	public static String[] infoKeys(boolean repeaters) {
		return repeaters
				? new String[] { P + "info.repeaters.what", P + "info.repeaters.calls", P + "info.repeaters.range" }
				: new String[] { P + "info.empty" };
	}

	/** Every key the screen can show, for the layout-fit gametest. */
	public static String[] allLabelKeys() {
		return new String[] { P + "calling", P + "platforms", P + "suits", P + "uplink" };
	}

	public static String[] allValueKeys() {
		return new String[] { P + "on", P + "off", P + "count", P + "none", P + "carried", P + "carried_v2", P + "carried_both" };
	}

	public static String[] allInfoKeys() {
		return new String[] { P + "info.repeaters.what", P + "info.repeaters.calls", P + "info.repeaters.range", P + "info.empty",
				P + "info.title", P + "status.title", P + "slot", P + "slot_tip" };
	}
}
