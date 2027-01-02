package com.projecthero.mod.ironman.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * v0.14.21: the pure (no client classes) layout + formatting rules behind every Iron Man screen and the helmet
 * HUD, kept in the common source set so gametests can check that everything fits a 320 x 240 scaled screen (GUI
 * scale 4 / a small window) without a client. The client screens call these same functions, so a test that
 * passes here is a statement about the real layout.
 *
 * <p>Text width: the client measures with the real {@code Font}; the tests use {@link #approxWidth}, a
 * deliberately pessimistic copy of the vanilla default font's glyph advances (unknown glyphs count as 9 px).
 */
public final class IronManUiLayout {
	/** The smallest scaled screen every Iron Man UI must fit: GUI scale 4 on a 1280 x 960 window. */
	public static final int MIN_W = 320;
	public static final int MIN_H = 240;

	private IronManUiLayout() {
	}

	/** A screen-space rectangle. */
	public record Rect(int x, int y, int w, int h) {
		public boolean contains(double px, double py) {
			return px >= x && px < x + w && py >= y && py < y + h;
		}

		public int right() {
			return x + w;
		}

		public int bottom() {
			return y + h;
		}

		public boolean insideScreen(int sw, int sh) {
			return x >= 0 && y >= 0 && x + w <= sw && y + h <= sh;
		}

		public boolean overlaps(Rect o) {
			return x < o.x + o.w && o.x < x + w && y < o.y + o.h && o.y < y + h;
		}
	}

	// ------------------------------------------------------------------ text

	/** Pessimistic vanilla-font width of {@code s} (advance incl. the 1 px spacing); {@code bold} adds 1 px a glyph. */
	public static int approxWidth(String s, boolean bold) {
		int w = 0;
		for (int i = 0; i < s.length(); i++) {
			w += advance(s.charAt(i)) + (bold ? 1 : 0);
		}
		return w;
	}

	public static int approxWidth(String s) {
		return approxWidth(s, false);
	}

	private static int advance(char c) {
		switch (c) {
			case ' ':
				return 4;
			case 'i': case '!': case '.': case ',': case ':': case ';': case '\'': case '|':
				return 2;
			case 'l': case '`':
				return 3;
			case 'I': case 't': case '[': case ']': case '"':
				return 4;
			case 'f': case 'k': case '(': case ')': case '{': case '}': case '<': case '>': case '*':
				return 5;
			case '@': case '~':
				return 7;
			default:
				return c < 128 ? 6 : 9;
		}
	}

	/** {@code s} cut to fit {@code maxW} px with a trailing "..." (unchanged if it already fits). */
	public static String ellipsize(String s, int maxW, ToIntFunction<String> width) {
		if (width.applyAsInt(s) <= maxW) {
			return s;
		}
		String dots = "...";
		int dotsW = width.applyAsInt(dots);
		int end = s.length();
		while (end > 0 && width.applyAsInt(s.substring(0, end)) + dotsW > maxW) {
			end--;
		}
		return end <= 0 ? (dotsW <= maxW ? dots : "") : s.substring(0, end).stripTrailing() + dots;
	}

	// ------------------------------------------------------------------ number formats (the HUD's house style)

	/** "76,67%" -- two decimals with a comma separator, as the HUD has always shown it. */
	public static String pct(float frac) {
		return String.format(Locale.ROOT, "%.2f", clamp01(frac) * 100f).replace('.', ',') + "%";
	}

	/** "(7667 / 10000)" -- the HUD's real current / max pair. */
	public static String amount(float current, float max) {
		return "(" + exact(current, max) + ")";
	}

	/** "7667 / 10000". */
	public static String exact(float current, float max) {
		return Math.round(current) + " / " + Math.round(max);
	}

	/** "4,5s" -- seconds with one decimal, comma separator (matches {@link #pct}). */
	public static String secs(long ticks) {
		return String.format(Locale.ROOT, "%.1f", Math.max(0L, ticks) / 20.0).replace('.', ',') + "s";
	}

	/** "02:13" (minutes:seconds), rounding partial seconds up. */
	public static String mmss(long ticks) {
		long s = (Math.max(0L, ticks) + 19) / 20;
		return String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60);
	}

	/** Whole seconds left, rounded up -- the number drawn over a cooling ability slot. */
	public static int ceilSecs(long ticks) {
		return (int) ((Math.max(0L, ticks) + 19) / 20);
	}

	public static float clamp01(float f) {
		return Math.max(0f, Math.min(1f, f));
	}

	// ------------------------------------------------------------------ helmet HUD

	/**
	 * v0.16.7 (user) HUD redesign: the top-left anchor (the slim telemetry strip, then the contextual meters / chips) and
	 * the width of both the top-left block and the top-right suit status block.
	 */
	public static final int HUD_X = 6;
	public static final int HUD_Y = 6;
	public static final int HUD_W = 150;
	/** One Gauge row: a 9 px label/value line over a 3 px bar, 2 px gap. */
	public static final int GAUGE_ROW_H = 15;

	/** v0.16.7 (user): the top-right suit status block -- margin, the header line, the dial and one gauge (label, bar, detail). */
	public static final int STATUS_MARGIN = 6;
	public static final int STATUS_PAD = 4;
	public static final int STATUS_HEADER_H = 12;
	public static final int STATUS_DIAL = 36;
	public static final int STATUS_GAUGE_H = 24;
	public static final int STATUS_GAUGE_GAP = 3;

	/** v0.16.7 (user): the top-LEFT status block (two gauges with a reactor, one without). */
	public static Rect statusBlock(int screenW, boolean reactor) {
		int gauges = reactor ? 2 * STATUS_GAUGE_H + STATUS_GAUGE_GAP : STATUS_GAUGE_H;
		int h = STATUS_PAD + STATUS_HEADER_H + Math.max(STATUS_DIAL, gauges) + STATUS_PAD - 1;
		return new Rect(STATUS_MARGIN, STATUS_MARGIN, HUD_W, h);
	}

	/** v0.16.7 (user): the widest the top-RIGHT telemetry strip may be -- back to the status block, with a gap. */
	public static int stripMaxWidth(int screenW) {
		return Math.max(60, screenW - HUD_X - statusBlock(screenW, true).right() - 10);
	}

	/** v0.16.7 (user): the x of the top-right column (the telemetry strip's meters / chips, {@link #HUD_W} wide). */
	public static int rightColumnX(int screenW) {
		return screenW - HUD_X - HUD_W;
	}

	/**
	 * v0.16.7 (user): the telemetry strip's segments flowed onto lines no wider than {@code maxW} ({@code sep} px between
	 * two segments on one line). Returns the line index of each segment.
	 */
	public static int[] flowSegments(int[] widths, int sep, int maxW) {
		int[] line = new int[widths.length];
		int l = 0;
		int x = 0;
		for (int i = 0; i < widths.length; i++) {
			if (x > 0 && x + sep + widths[i] > maxW) {
				l++;
				x = 0;
			}
			x += (x > 0 ? sep : 0) + widths[i];
			line[i] = l;
		}
		return line;
	}

	// ------------------------------------------------------------------ v0.17.7 (user) concept A: the JARVIS visor

	/** The top-left paper doll's frame, the gap to the words beside it, one "[bar] Label (value)" row. */
	public static final int VISOR_DOLL_W = 36;
	public static final int VISOR_DOLL_H = 54;
	public static final int VISOR_GAP = 6;
	public static final int VISOR_ROW_H = 12;
	/** The top-left Meter bars. v0.17.7 (user: "make the bars less long, make them a normal length"): 72 px, the same as the key column's Meter bars (was 124), never shorter than 40 on one line. */
	public static final int VISOR_BAR_MAX = 72;
	public static final int VISOR_BAR_MIN = 40;
	/** How far the paper doll is turned off straight-on (degrees). */
	public static final float VISOR_DOLL_YAW = 28f;
	/** The gap between two telemetry-strip segments, and how far its arc curves down at the ends. */
	public static final int VISOR_ARC_GAP = 14;
	public static final int VISOR_ARC_DEPTH = 7;

	/**
	 * v0.17.7 (user: "it should show the players full coordinates where the 'alt' part is"): where the visor strip's segments go.
	 * Order on screen: [coordinates] HDG [SPD] [clock]. Tries, best first: full coordinates + SPD + clock, full + SPD, compact
	 * coordinates + SPD, compact alone, heading alone. Each try first centres HDG on the gold centre notch (sides balanced); if that
	 * is too wide, the whole group is centred instead. Nothing ever passes {@code maxW}.
	 *
	 * @param xyzFull    width of "X 1234  Y 87  Z -560"
	 * @param xyzCompact width of "X1234 Y87 Z-560"
	 * @return the plan, or null when even the heading does not fit
	 */
	public static StripPlan visorStripPlan(int xyzFull, int xyzCompact, int hdg, int spd, int clock, int gap, int maxW) {
		if (hdg > maxW) {
			return null;
		}
		int[][] tries = { { 0, 1, 1 }, { 0, 1, 0 }, { 1, 1, 0 }, { 1, 0, 0 }, { -1, 0, 0 } };
		for (int[] t : tries) {
			int left = t[0] < 0 ? 0 : (t[0] == 0 ? xyzFull : xyzCompact) + gap;
			int right = (t[1] == 1 ? gap + spd : 0) + (t[2] == 1 ? gap + clock : 0);
			int side = Math.max(left, right);
			if (hdg + 2 * side <= maxW) {
				int hdgX = -hdg / 2;
				return new StripPlan(t[0], t[1] == 1, t[2] == 1, hdgX - left, hdg - hdg / 2 + side);
			}
			int total = left + hdg + right;
			if (total <= maxW) {
				return new StripPlan(t[0], t[1] == 1, t[2] == 1, -total / 2, total - total / 2);
			}
		}
		return null;
	}

	/**
	 * The visor strip's plan: which coordinates form (0 full, 1 compact, -1 none), whether SPD and the clock show, the first
	 * segment's left edge from the screen's centre, and how far the strip reaches from the centre (either side).
	 */
	public record StripPlan(int xyz, boolean spd, boolean clock, int startX, int reach) {
	}

	/** The widest the top telemetry strip may be (the clock, then SPD, then the full coordinates are left off past this). */
	public static int visorArcMaxWidth(int screenW) {
		return Math.max(120, Math.min(320, screenW - 2 * (HUD_X + VISOR_DOLL_W + VISOR_GAP + 60)));
	}

	/** The shortest the biome's name is cut to beside the strip; with less room than that it goes on a line of its own under it. */
	public static final int VISOR_BIOME_MIN = 48;

	/**
	 * v0.18.12 (user: "have the part that says the biome that youre in be in top next to everything else"): how wide the biome may be after the
	 * strip's last segment, which ends {@code end} px right of the screen's middle; {@code icons} px at the right edge are taken by the effect
	 * icons. -1 when there is no room worth using.
	 */
	public static int visorBiomeRoom(int screenW, int end, int icons, int gap, int biomeW) {
		int room = screenW - screenW / 2 - end - gap - icons - HUD_X - 3;
		return room >= Math.min(biomeW, VISOR_BIOME_MIN) ? Math.min(biomeW, room) : -1;
	}

	/** The telemetry strip's top: the top edge, or just under the boss bars (19 px each, from y 12) when a boss is up. */
	public static int visorArcTop(int bossBars, int screenH) {
		return bossBars <= 0 ? 3 : Math.min(19 * bossBars + 2, screenH / 3);
	}

	/**
	 * How far right the top-left rows may reach: short of the screen's middle, or clear of the boss bars (182 px, centred)
	 * and the telemetry strip under them while a boss is on screen.
	 */
	public static int visorRowsRight(int screenW, int bossBars, int arcHalf) {
		if (bossBars > 0) {
			return Math.min(screenW / 2 - 91 - 4, screenW / 2 - arcHalf - 6);
		}
		return arcHalf > 0 ? Math.min(screenW / 2 - 12, screenW / 2 - arcHalf - 6) : screenW / 2 - 12; // never under the strip
	}

	/**
	 * The top-left bar length for {@code room} px beside the doll and {@code textW} px of words after the bar: up to
	 * {@link #VISOR_BAR_MAX}; -1 when even {@link #VISOR_BAR_MIN} leaves no room for the words (they then go under the bar).
	 */
	public static int visorBarWidth(int room, int textW) {
		int w = Math.min(VISOR_BAR_MAX, room - textW - 4);
		return w < VISOR_BAR_MIN ? -1 : w;
	}

	/** Ability column box size and gap. */
	public static final int SLOT_W = 22;
	public static final int SLOT_H = 22;
	public static final int SLOT_GAP = 3;
	/** The column's left margin (its key letters sit in it, left of the boxes) and its gap under the status block. */
	public static final int COLUMN_MARGIN_LEFT = 6;
	public static final int COLUMN_GAP_BELOW_STATUS = 8;
	public static final int KEY_LABEL_W = 9;

	/**
	 * The six ability boxes (R G X Z V C, top to bottom), v0.16.7 (user): stacked in a column down the LEFT edge, right
	 * under the status block (they used to sit in a row above the hotbar). The key letters sit {@link #KEY_LABEL_W} px to
	 * the left; the move list opens to the right.
	 */
	public static Rect[] abilityStrip(int screenW, int screenH) {
		Rect[] out = new Rect[6];
		int total = 6 * SLOT_H + 5 * SLOT_GAP;
		int x0 = COLUMN_MARGIN_LEFT + KEY_LABEL_W;
		int y0 = Math.max(2, Math.min(statusBlock(screenW, true).bottom() + COLUMN_GAP_BELOW_STATUS, screenH - 2 - total));
		for (int i = 0; i < 6; i++) {
			out[i] = new Rect(x0, y0 + i * (SLOT_H + SLOT_GAP), SLOT_W, SLOT_H);
		}
		return out;
	}

	/**
	 * v0.16.7 (user): where the target card goes -- just right of the crosshair, or just left of it when it would run off
	 * the right edge (very narrow screens only); never over the crosshair, kept on screen.
	 */
	public static final int CARD_BOTTOM_CLEAR = 52;

	public static Rect targetCard(int screenW, int screenH, int w, int h) {
		int cx = screenW / 2;
		int cy = screenH / 2;
		int x = cx + 18;
		if (x + w > screenW - 2) {
			x = cx - 18 - w; // only on very narrow screens: it may then cover the left key column, never the crosshair
		}
		x = Math.max(2, Math.min(x, screenW - 2 - w));
		// above vanilla's bottom-centre stack (hotbar, XP, hearts / food, air bubbles) -- the card sits beside the crosshair
		int y = Math.max(2, Math.min(cy - 10, screenH - CARD_BOTTOM_CLEAR - h));
		return new Rect(x, y, w, h);
	}

	/**
	 * Lays out status chips of the given widths left to right from ({@code x}, {@code y}), wrapping to a new row
	 * whenever the next chip would pass {@code maxW}. A chip wider than {@code maxW} gets a row of its own,
	 * clamped to {@code maxW} (its text is ellipsized by the caller).
	 */
	public static List<Rect> flowChips(int[] widths, int x, int y, int maxW, int gap, int rowH) {
		List<Rect> out = new ArrayList<>();
		int cx = x;
		int cy = y;
		for (int w : widths) {
			int cw = Math.min(w, maxW);
			if (cx > x && cx + cw > x + maxW) {
				cx = x;
				cy += rowH + gap;
			}
			out.add(new Rect(cx, cy, cw, rowH));
			cx += cw + gap;
		}
		return out;
	}

	/**
	 * Client-side cooldown bookkeeping for the sweep: the server only syncs a ready-at tick, so the total length
	 * of a cooldown is taken as what was left the first time a new ready-at value was seen. Returns the sweep
	 * fraction 0..1 still to go (1 = just started).
	 */
	public static float cooldownFraction(long readyAt, long firstSeenRemaining, long now) {
		long left = readyAt - now;
		if (left <= 0 || firstSeenRemaining <= 0) {
			return 0f;
		}
		return clamp01(left / (float) firstSeenRemaining);
	}

	// ------------------------------------------------------------------ suit-call card grid

	public static final int CARD_W = 150;
	/** v0.18.11: 86 (was 72): a line below for why it can't come, and Send home. Two of them fit a 240-high screen exactly. */
	public static final int CARD_H = 86;
	/** The part of the card above that line: the preview and the bars. */
	public static final int CARD_TOP_H = 70;
	public static final int CARD_GAP = 4;
	public static final int GRID_MARGIN = 6;
	/** Grid viewport top (below the title) and bottom reserve (hint line at h-35, cancel button at h-22..h-6). */
	public static final int GRID_TOP = 24;
	public static final int GRID_BOTTOM_RESERVE = 40;

	public static int gridColumns(int screenW) {
		int avail = screenW - 2 * GRID_MARGIN;
		return Math.max(1, Math.min(4, (avail + CARD_GAP) / (CARD_W + CARD_GAP)));
	}

	public static int gridWidth(int cols) {
		return cols * CARD_W + (cols - 1) * CARD_GAP;
	}

	public static int gridRows(int count, int cols) {
		return (count + cols - 1) / Math.max(1, cols);
	}

	public static int gridContentHeight(int count, int cols) {
		int rows = gridRows(count, cols);
		return rows <= 0 ? 0 : rows * CARD_H + (rows - 1) * CARD_GAP;
	}

	public static int gridViewportHeight(int screenH) {
		return Math.max(CARD_H, screenH - GRID_TOP - GRID_BOTTOM_RESERVE);
	}

	public static int gridMaxScroll(int count, int screenW, int screenH) {
		return Math.max(0, gridContentHeight(count, gridColumns(screenW)) - gridViewportHeight(screenH));
	}

	/** Card {@code index} in screen space at the given scroll offset (may be partly outside the viewport). */
	public static Rect card(int index, int screenW, int scroll) {
		int cols = gridColumns(screenW);
		int x0 = screenW / 2 - gridWidth(cols) / 2;
		int col = index % cols;
		int row = index / cols;
		return new Rect(x0 + col * (CARD_W + CARD_GAP), GRID_TOP + row * (CARD_H + CARD_GAP) - scroll, CARD_W, CARD_H);
	}

	/** The scroll offset that brings card {@code index} fully into view (keyboard navigation). */
	public static int scrollToShow(int index, int screenW, int screenH, int scroll, int count) {
		Rect r = card(index, screenW, 0);
		int top = r.y() - GRID_TOP;
		int view = gridViewportHeight(screenH);
		int s = scroll;
		if (top < s) {
			s = top;
		} else if (top + CARD_H > s + view) {
			s = top + CARD_H - view;
		}
		return Math.max(0, Math.min(gridMaxScroll(count, screenW, screenH), s));
	}

	/** Card info column (right of the 3D preview), relative to the card's left edge. */
	public static final int CARD_PREVIEW_W = 40;
	public static final int CARD_INFO_X = CARD_PREVIEW_W + 6;
	public static final int CARD_INFO_W = CARD_W - CARD_INFO_X - 4;

	/** v0.18.11: the Send home button in a card's bottom line, and what is left for the words before it. */
	public static final int CARD_HOME_W = 56, CARD_WORDS_W = CARD_W - CARD_HOME_W - 12;

	public static Rect cardHome(Rect card) {
		return new Rect(card.right() - CARD_HOME_W - 4, card.y() + CARD_TOP_H + 1, CARD_HOME_W, 12);
	}

	/** v0.18.12 (user): Send to..., over the foot of a card's picture. */
	public static Rect cardSend(Rect card) {
		return new Rect(card.x() + 4, card.y() + CARD_TOP_H - 14, CARD_PREVIEW_W - 2, 12);
	}

	/** The Send all home button, right of the title. */
	public static Rect allHome(int screenW) {
		return new Rect(screenW - GRID_MARGIN - 86, 4, 86, 13);
	}

	/** v0.18.12: the "..." at the end of the Targeting line. */
	public static final int TARGETING_MORE_W = 15;
	/** What the Armour menu's title needs between the two corners, with a little air. */
	public static final int SUIT_CALL_TITLE_W = 84;

	/** v0.18.12 (user): Targeting in the Armour menu's other corner, as long as the title leaves it. */
	public static Rect targeting(int screenW) {
		return new Rect(GRID_MARGIN, 4, Math.min(176, allHome(screenW).x() - SUIT_CALL_TITLE_W - GRID_MARGIN), 13);
	}

	/** Where the Armour menu's title is centred: in the middle, or as near to it as the corners let it. */
	public static int suitCallTitleX(int screenW) {
		int half = SUIT_CALL_TITLE_W / 2;
		return Math.min(allHome(screenW).x() - half, Math.max(targeting(screenW).right() + half, screenW / 2));
	}

	// ------------------------------------------------------------------ blank-blueprint progression track

	public static final int NODE = 18; // v0.16.1: 20 (was 24) so the nine-Mark track fits a 320-wide screen; v0.16.7: 18 for ten (+ the Mk IX)

	/**
	 * v0.18.11 (Era III): a track of more than {@link #TRACK_ROW} marks runs on in a second row (Eras I and II above, Era III
	 * below), {@link #TRACK_ROW_H} further down and lined up with the first.
	 */
	public static final int TRACK_ROW = 10, TRACK_ROW_H = 46;

	public static int trackRows(int n) {
		return Math.max(1, (n + TRACK_ROW - 1) / TRACK_ROW);
	}

	/**
	 * Node rectangles for an {@code n}-mark track, centred on a row (see {@link #TRACK_ROW}): spacing shrinks with the screen but
	 * never below {@code NODE + 14}, and the track always stays inside a {@code screenW}-wide screen.
	 */
	public static Rect[] trackNodes(int n, int screenW, int centreY) {
		Rect[] out = new Rect[n];
		if (n == 0) {
			return out;
		}
		int spacing = trackSpacing(n, screenW);
		int total = (Math.min(n, TRACK_ROW) - 1) * spacing;
		int x0 = screenW / 2 - total / 2;
		for (int i = 0; i < n; i++) {
			int cx = x0 + i % TRACK_ROW * spacing;
			out[i] = new Rect(cx - NODE / 2, centreY + i / TRACK_ROW * TRACK_ROW_H - NODE / 2, NODE, NODE);
		}
		return out;
	}

	public static int trackSpacing(int n, int screenW) {
		if (n <= 1) {
			return 0;
		}
		int avail = Math.min(screenW, 420) - 2 * 18 - NODE;
		return Math.max(NODE + 12, Math.min(64, avail / (Math.min(n, TRACK_ROW) - 1)));
	}

	/** Labels alternate below / above the line, so each label may use up to two node spacings. */
	public static int trackLabelMaxWidth(int n, int screenW) {
		return n <= 1 ? 120 : Math.min(120, 2 * trackSpacing(n, screenW) - 6);
	}

	// ------------------------------------------------------------------ weapon wheel

	/**
	 * Which of {@code n} sectors the offset ({@code dx}, {@code dy}) from the wheel centre points into, or -1 inside
	 * {@code deadZone}. Sector 0 is centred straight up, increasing clockwise; the half-sector offset ("changes 17"
	 * fix) makes each sector's hit wedge the wedge drawn around its centre angle.
	 */
	public static int wheelSector(double dx, double dy, int n, double deadZone) {
		return wheelSectorImpl(dx, dy, n, deadZone);
	}

	/**
	 * v0.15.3, explicit user request: the weapon wheel is open only while V is held, and letting go of V equips the wedge
	 * under the cursor. This is what a release sends: the hovered wedge if it is not already the current pick (the
	 * {@code toggleId} wedge -- the coloured highlight -- always toggles), else null = keep the current weapon (nothing
	 * hovered / the centre, or the wedge that is already bound -- so a quick tap of V never changes anything).
	 */
	public static String wheelReleaseChoice(String[] sectors, int hovered, String current, String toggleId) {
		if (hovered < 0 || hovered >= sectors.length) {
			return null;
		}
		String pick = sectors[hovered];
		if (pick.equals(toggleId)) {
			return pick;
		}
		return pick.equals(current) ? null : pick;
	}

	private static int wheelSectorImpl(double dx, double dy, int n, double deadZone) {
		if (n <= 0 || Math.hypot(dx, dy) <= deadZone) {
			return -1;
		}
		double ang = Math.atan2(dy, dx);
		double norm = (ang + Math.PI / 2 + Math.PI / n + Math.PI * 2) % (Math.PI * 2);
		return (int) (norm / (Math.PI * 2) * n) % n;
	}

	/** Centre angle (radians, screen space: 0 = right, +y down) of sector {@code i}. */
	public static double sectorCentre(int i, int n) {
		return -Math.PI / 2 + i * (Math.PI * 2 / n);
	}

	/** Wheel ring thickness: room for a 16 px icon and one label line. */
	public static final int WHEEL_RING = 34;

	/** Wheel ring radii that fit the screen (title above, hint below): {inner, outer}. */
	public static int[] wheelRadii(int screenW, int screenH) {
		int outer = Math.max(70, Math.min(100, Math.min(screenW, screenH) / 2 - 28));
		return new int[] { outer - WHEEL_RING, outer };
	}

	/** Usable text width inside the centre disc (radius {@code inner - 6}) for lines within 16 px of the centre. */
	public static int wheelTextWidth(int inner) {
		double r = inner - 6;
		return (int) Math.floor(2 * Math.sqrt(Math.max(0, r * r - 16 * 16))) - 6;
	}

	/** How many lines a greedy word wrap of {@code s} at {@code maxW} takes (a single over-long word counts once). */
	public static int wrapLines(String s, int maxW, ToIntFunction<String> width) {
		int lines = 0;
		String cur = "";
		for (String word : s.trim().split(" +")) {
			String next = cur.isEmpty() ? word : cur + " " + word;
			if (!cur.isEmpty() && width.applyAsInt(next) > maxW) {
				lines++;
				cur = word;
			} else {
				cur = next;
			}
		}
		return cur.isEmpty() ? lines : lines + 1;
	}

	// ------------------------------------------------------------------ Stark Workbench (320 x 236, panel-relative)
	// v0.18.11 (user: "use the assembly line layout please"). Panel 320 x 236 (fits a 320 x 240 screen):
	//   y 2..15     title | View more | suit picker (arrows; its name opens the list of suits with the era tabs and the stats)
	//   y 17..56    the assembly line: what is going on, the parts in the order they are made, the armour, the job's bar
	//   y 58..143   the four pieces + Whole suit | the turning suit | raw materials in two columns, Fill + the main button
	//   y 145..232  tray (or the left-over parts), blueprint, 4 outputs | the player's inventory

	public static final int FAB_W = 320;
	public static final int FAB_H = 236;
	/** Small print. */
	public static final float FAB_SMALL = 0.75f;
	/** The least a button's words are scaled down to before they are cut. */
	public static final float FAB_LEAST = 0.6f;

	/** Room for the title. */
	public static final int FAB_TITLE_W = 90;
	public static final int FAB_PICK_X = 146;
	public static final int FAB_PICK_W = 170;
	public static final int FAB_PICK_ARROW = 14;

	/** The assembly line. */
	public static final int FAB_LINE_Y = 17;
	public static final int FAB_LINE_H = 39;
	public static final int FAB_CHIP_Y = 28;
	public static final int FAB_CHIP = 19;
	public static final int FAB_CHIP_STEP = 22;
	/** The part of the line that scrolls (twelve parts in view) and the armour at its end. */
	public static final int FAB_LINE_X = 15;
	public static final int FAB_LINE_W = 12 * FAB_CHIP_STEP;
	public static final int FAB_LINE_BAR_Y = 49;

	/** The piece buttons, 5 = Whole suit. */
	public static final int FAB_MID_Y = 58;
	public static final int FAB_MID_H = 85;
	public static final int FAB_PIECE_X = 5;
	public static final int FAB_PIECE_W = 62;
	/** The turning suit. */
	public static final int FAB_HOLO_X = 69;
	public static final int FAB_HOLO_W = 83;
	/** The raw materials: two columns of five in view, the rest scrolls. */
	public static final int FAB_BOX_X = 154;
	public static final int FAB_BOX_W = 161;
	public static final int FAB_NEED_TOP = FAB_MID_Y + 2;
	public static final int FAB_NEED_ROW_H = 13;
	public static final int FAB_NEED_ROWS = 5;
	public static final int FAB_NEED_W = 76;
	/** The strip of a row its have / need numbers get, at {@link #FAB_SMALL} scale. */
	public static final int FAB_NEED_COUNT_W = 34;
	public static final int FAB_BUTTON_Y = FAB_NEED_TOP + FAB_NEED_ROWS * FAB_NEED_ROW_H + 1;
	public static final int FAB_BUTTON_H = 15;

	/** The machine's slots (bottom left) under the two page tabs (tray / left-over parts). */
	public static final int FAB_MACHINE_X = 7;
	public static final int FAB_PAGE_Y = 145;
	public static final int FAB_PAGE_H = 10;
	public static final int FAB_TRAY_Y = 157;
	public static final int FAB_TRAY_COLS = 7;
	public static final int FAB_OUT_Y = 215;
	public static final int FAB_OUT_X = 61;
	/** Player inventory rows / hotbar. */
	public static final int FAB_INV_X = 151;
	public static final int FAB_INV_Y = 157;
	public static final int FAB_HOTBAR_Y = 215;

	/** The open suit picker, over the middle of the panel. */
	public static final int FAB_MENU_X = 100;
	public static final int FAB_MENU_Y = 16;
	public static final int FAB_MENU_W = 216;
	public static final int FAB_MENU_H = 128;
	public static final int FAB_MENU_ROWS = 7;
	public static final int FAB_MENU_ROW_H = 15;
	public static final int FAB_MENU_LIST_W = 112;
	public static final int FAB_STAT_LABEL_W = 48;

	/**
	 * Every slot the Workbench menu places (item top-left), in menu order: tray 1-9, blueprint, output 1, tray 10-21, outputs
	 * 2-4, and the shelf's 21 in the same place as the tray (one of the two shows at a time).
	 */
	public static final int[][] FAB_SLOTS = fabSlots();

	private static int[][] fabSlots() {
		int[][] out = new int[47][];
		for (int i = 0; i < 47; i++) {
			int tray = i < 9 ? i : i >= 11 && i < 23 ? i - 2 : i >= 26 ? i - 26 : -1;
			int output = i == 10 ? 0 : i >= 23 && i < 26 ? i - 22 : -1;
			out[i] = tray >= 0 ? new int[] { FAB_MACHINE_X + tray % FAB_TRAY_COLS * 18, FAB_TRAY_Y + tray / FAB_TRAY_COLS * 18 }
					: output >= 0 ? new int[] { FAB_OUT_X + output * 18, FAB_OUT_Y } : new int[] { FAB_MACHINE_X, FAB_OUT_Y };
		}
		return out;
	}

	/** The whole suit picker, and its two arrows ({@code dir} -1 / 1). */
	public static Rect fabPick() {
		return new Rect(FAB_PICK_X, 2, FAB_PICK_W, 14);
	}

	public static Rect fabPickArrow(int dir) {
		return new Rect(dir < 0 ? FAB_PICK_X : FAB_PICK_X + FAB_PICK_W - FAB_PICK_ARROW, 2, FAB_PICK_ARROW, 14);
	}

	public static Rect fabMore() {
		return new Rect(100, 3, 43, 12);
	}

	public static Rect fabMenu() {
		return new Rect(FAB_MENU_X, FAB_MENU_Y, FAB_MENU_W, FAB_MENU_H);
	}

	/** Era tab {@code i} (0 = Era I .. 3 = Era IV) of the open picker. */
	public static Rect fabEraTab(int i) {
		return new Rect(FAB_MENU_X + 4 + i * 52, FAB_MENU_Y + 3, 50, 13);
	}

	/** Suit {@code i} in view in the open picker. */
	public static Rect fabListRow(int i) {
		return new Rect(FAB_MENU_X + 4, FAB_MENU_Y + 19 + i * FAB_MENU_ROW_H, FAB_MENU_LIST_W, FAB_MENU_ROW_H - 1);
	}

	public static Rect fabLine() {
		return new Rect(5, FAB_LINE_Y, FAB_W - 10, FAB_LINE_H);
	}

	/** Chip {@code i} in view on the line. */
	public static Rect fabChip(int i) {
		return new Rect(FAB_LINE_X + i * FAB_CHIP_STEP, FAB_CHIP_Y, FAB_CHIP, FAB_CHIP);
	}

	/** The armour at the end of the line. */
	public static Rect fabGoal() {
		return new Rect(291, FAB_CHIP_Y - 1, 21, 21);
	}

	/** Piece button {@code i}: 0 = helmet .. 3 = boots, 4 = the whole suit. */
	public static Rect fabTab(int i) {
		return new Rect(FAB_PIECE_X, FAB_MID_Y + i * 17, FAB_PIECE_W, i == 4 ? 17 : 16);
	}

	public static Rect fabWhole() {
		return fabTab(4);
	}

	public static Rect fabHolo() {
		return new Rect(FAB_HOLO_X, FAB_MID_Y, FAB_HOLO_W, FAB_MID_H);
	}

	public static Rect fabBox() {
		return new Rect(FAB_BOX_X, FAB_MID_Y, FAB_BOX_W, FAB_MID_H);
	}

	/** Visible material cell {@code i}, left to right, then down. */
	public static Rect fabNeedRow(int i) {
		return new Rect(FAB_BOX_X + 2 + i % 2 * (FAB_NEED_W + 1), FAB_NEED_TOP + i / 2 * FAB_NEED_ROW_H, FAB_NEED_W, FAB_NEED_ROW_H - 1);
	}

	public static Rect fabFill() {
		return new Rect(FAB_BOX_X + 2, FAB_BUTTON_Y, 38, FAB_BUTTON_H);
	}

	/** The main button. */
	public static Rect fabBuild() {
		return new Rect(FAB_BOX_X + 42, FAB_BUTTON_Y, FAB_BOX_W - 44, FAB_BUTTON_H);
	}

	/** Page tab 0 = the tray, 1 = left-over parts. */
	public static Rect fabPage(int i) {
		return i == 0 ? new Rect(FAB_MACHINE_X - 1, FAB_PAGE_Y, 32, FAB_PAGE_H) : new Rect(FAB_MACHINE_X + 33, FAB_PAGE_Y, 92, FAB_PAGE_H);
	}

	// ------------------------------------------------------------------ Suit Platform (176 x 202, panel-relative)

	public static final int PLAT_W = 176;
	public static final int PLAT_H = 202;
	public static final int PLAT_METER_X = 52;
	public static final int PLAT_METER_W = 118;

	// ------------------------------------------------------------------ Stark Fabricator checklist

	/** How many of {@code item} the nine input slots hold between them (the Fabricator's own matching rule). */
	public static int have(List<ItemStack> inputs, Item item) {
		int found = 0;
		for (int i = 0; i < inputs.size() && i < 9; i++) {
			ItemStack s = inputs.get(i);
			if (s.is(item)) {
				found += s.getCount();
			}
		}
		return found;
	}

	/** Checklist entry cells inside the Fabricator's checklist box: {@code perRow} across, {@code cellW} wide. */
	public static Rect checklistCell(int index, int boxX, int boxY, int perRow, int cellW, int rowH) {
		return new Rect(boxX + (index % perRow) * cellW, boxY + (index / perRow) * rowH, cellW, rowH);
	}
}
