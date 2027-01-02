package com.projecthero.mod.gametest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.IronManAbilities;
import com.projecthero.mod.ironman.fabricator.FabricationRecipe;
import com.projecthero.mod.ironman.fabricator.FabricatorRecipes;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.scan.IronManThreat;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ui.IronManUiLayout;
import com.projecthero.mod.ironman.ui.IronManUiLayout.Rect;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * v0.14.21 Iron Man UI redesign. The screens themselves are client-only, so these check the pure layout + format
 * rules they all draw with ({@link IronManUiLayout}) against the smallest supported scaled screen, 320 x 240 (GUI
 * scale 4), using the real English strings from {@code en_us.json} and a pessimistic copy of the vanilla font's
 * glyph widths -- so a string that passes here also fits on screen.
 */
public class IronManUiV01421GameTests implements FabricGameTest {
	private static final int W = IronManUiLayout.MIN_W;
	private static final int H = IronManUiLayout.MIN_H;
	/** The scaled sizes we care about: GUI scale 4 at 1280x960, scale 3 at 1280x720, scale 2 at 1920x1080. */
	private static final int[][] SCREENS = { { 320, 240 }, { 426, 240 }, { 480, 270 }, { 960, 540 } };

	private static JsonObject lang;

	private static String t(String key) {
		if (lang == null) {
			try (InputStream in = IronManUiV01421GameTests.class.getResourceAsStream("/assets/projecthero/lang/en_us.json")) {
				lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			} catch (Exception e) {
				throw new IllegalStateException("cannot read en_us.json", e);
			}
		}
		if (!lang.has(key)) {
			throw new IllegalStateException("missing lang key " + key);
		}
		return lang.get(key).getAsString();
	}

	private static String f(String key, Object... args) {
		return String.format(java.util.Locale.ROOT, t(key), args);
	}

	private static int w(String s) {
		return IronManUiLayout.approxWidth(s);
	}

	private static List<IronManSuit> suits() {
		return new ArrayList<>(IronManSuits.all());
	}

	// ------------------------------------------------------------------ formats

	@GameTest(template = EMPTY_STRUCTURE)
	public void hudNumberFormatsKeepCommaDecimals(GameTestHelper helper) {
		helper.assertTrue("76,67%".equals(IronManUiLayout.pct(0.7667f)), "pct uses two comma decimals: " + IronManUiLayout.pct(0.7667f));
		helper.assertTrue("100,00%".equals(IronManUiLayout.pct(1.5f)), "pct clamps to 100");
		helper.assertTrue("(7667 / 10000)".equals(IronManUiLayout.amount(7667.4f, 10000f)), "amount = (cur / max)");
		helper.assertTrue("4,5s".equals(IronManUiLayout.secs(90)), "secs one comma decimal: " + IronManUiLayout.secs(90));
		helper.assertTrue("02:11".equals(IronManUiLayout.mmss(2601)), "mm:ss rounds up: " + IronManUiLayout.mmss(2601));
		helper.assertTrue(IronManUiLayout.ceilSecs(21) == 2 && IronManUiLayout.ceilSecs(20) == 1 && IronManUiLayout.ceilSecs(0) == 0,
				"cooldown seconds round up");
		helper.assertTrue(Math.abs(IronManUiLayout.cooldownFraction(200, 100, 150) - 0.5f) < 1e-6f, "sweep half way");
		helper.assertTrue(IronManUiLayout.cooldownFraction(200, 100, 200) == 0f, "sweep done at ready-at");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ellipsizeAlwaysFits(GameTestHelper helper) {
		String s = t("hud.projecthero.ironman.offline");
		for (int max : new int[] { 10, 40, 90, 150, 400 }) {
			String e = IronManUiLayout.ellipsize(s, max, IronManUiLayout::approxWidth);
			helper.assertTrue(w(e) <= max, "ellipsized text fits " + max + ": '" + e + "'");
		}
		helper.assertTrue(s.equals(IronManUiLayout.ellipsize(s, 1000, IronManUiLayout::approxWidth)), "a fitting string is untouched");
		helper.succeed();
	}

	// ------------------------------------------------------------------ helmet HUD

	@GameTest(template = EMPTY_STRUCTURE)
	public void hudMeterLinesFitTheBlock(GameTestHelper helper) {
		int bw = IronManUiLayout.HUD_W;
		helper.assertTrue(IronManUiLayout.HUD_X + bw <= W / 2, "the HUD block stays in the left half at 320 wide");
		for (IronManSuit suit : suits()) {
			float cap = suit.energyCapacity();
			float maxI = IronManEnergy.maxIntegrity(suit.id());
			String e = IronManUiLayout.pct(1f) + " " + IronManUiLayout.amount(cap, cap);
			String i = IronManUiLayout.pct(1f) + " " + IronManUiLayout.amount(maxI, maxI);
			helper.assertTrue(w(t("hud.projecthero.ironman.energy_short")) + 6 + w(e) <= bw,
					"ENERGY line fits for " + suit.id() + ": " + e);
			helper.assertTrue(w(t("hud.projecthero.ironman.integrity_short")) + 6 + w(i) <= bw,
					"INTEGRITY line fits for " + suit.id() + ": " + i);
			float heat = IronManAbilities.flamethrowerMaxHeat(suit);
			String h = IronManUiLayout.pct(1f) + " " + IronManUiLayout.amount(heat, heat);
			helper.assertTrue(w(t("hud.projecthero.ironman.heat")) + 6 + w(h) <= bw, "HEAT line fits: " + h);
			// v0.16.7 (user): the suit's full name heads the top-right status block (the client ellipsizes, but none should need it)
			String header = (t(suit.nameKey()) + " " + t(suit.displayKey())).toUpperCase(java.util.Locale.ROOT);
			int innerW = bw - 2 * IronManUiLayout.STATUS_PAD;
			helper.assertTrue(IronManUiLayout.approxWidth(header, false) <= innerW - 9, "status header fits (bold, or regular when long) for " + suit.id() + ": " + header);
			// the gauges beside the dial: label + percentage, then the exact value (v0.17.7: no absorb share on any HUD)
			int gw = innerW - IronManUiLayout.STATUS_DIAL - 6;
			helper.assertTrue(w(t("hud.projecthero.ironman.status.integrity")) + 4 + w("100%") <= gw, "INTEGRITY label + % fit");
			helper.assertTrue(w(Math.round(maxI) + "/" + Math.round(maxI)) <= gw, "INTEGRITY value fits for " + suit.id());
			if (suit.hasReactor()) { // v0.16.7 (user): Era I and Era II
				helper.assertTrue(w(t("hud.projecthero.ironman.status.reactor")) + 4 + w("100%") <= gw, "REACTOR label + % fit");
				for (String k : new String[] { "low_power", "brownout" }) {
					helper.assertTrue(w(t("hud.projecthero.ironman.status." + k)) <= gw, k + " fits the gauge");
				}
				// the client drops "/max" when the right-hand note is long; the bare value must still fit beside it
				helper.assertTrue(w(Math.round(cap) + "") + 5 + w(f("hud.projecthero.ironman.status.gantry", 50)) <= gw,
						"REACTOR value + gantry regen fit for " + suit.id());
			}
		}
		helper.assertTrue(w(t("hud.projecthero.ironman.overloaded")) + 6 + w(IronManUiLayout.secs(600)) <= bw, "OVERLOAD line fits");
		helper.assertTrue(w(t("hud.projecthero.ironman.ability.wrist_laser")) + 6 + w(IronManUiLayout.secs(80)) <= bw, "laser line fits");
		helper.assertTrue(w(t("hud.projecthero.ironman.missiles_short")) + 6
				+ w(f("hud.projecthero.ironman.reload", IronManUiLayout.secs(400))) <= bw, "missile reload line fits");
		helper.assertTrue(w(t("hud.projecthero.ironman.critical_short")) + 6 <= bw, "the critical banner fits without wrapping");
		helper.succeed();
	}

	/** v0.18.11: the small suit panel's lines are in the language file and short enough for its narrowest screen (they wrap, a word never does). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void suitPanelWordsFit(GameTestHelper helper) {
		int room = 150; // an ordinary screen
		String panel = "hud.projecthero.ironman.panel.";
		for (int mode = 0; mode < com.projecthero.mod.ironman.entity.IronManSentryEntity.MODE_COUNT; mode++) {
			String key = panel + "mode." + mode;
			helper.assertFalse(t(key).equals(key), "a short name for mode " + mode);
			// the face, the mode, both numbers and the key on one line, on an ordinary screen (150)
			helper.assertTrue(17 + w(t(key)) + 5 + w(t(panel + "int")) + 7 + w(t(panel + "pwr")) + 7 + 2 * w("100%") + 7 + w("H") <= 150, "the line of mode " + mode + " fits");
		}
		for (String s : new String[] { "waiting", "destroyed", "empty", "offline", "off", "broken" }) {
			helper.assertFalse(t(panel + s).equals(panel + s), "a word for " + s);
			helper.assertTrue(w(t(panel + s)) <= room, "'" + t(panel + s) + "' fits a line");
		}
		helper.assertTrue(w(f(panel + "lent_home", "H")) <= room, "the Shift + H line fits");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hudChipsWrapInsideTheBlock(GameTestHelper helper) {
		int bw = IronManUiLayout.HUD_W;
		String[] chips = {
				t("hud.projecthero.ironman.chip.highlight_on") + " " + IronManUiLayout.secs(400),
				f("hud.projecthero.ironman.chip.scan", 48),
				f("hud.projecthero.ironman.chip.wheel", t("hud.projecthero.ironman.ability.supersonic_flight")),
				t("hud.projecthero.ironman.chip.blades"),
				f("hud.projecthero.ironman.missiles", 12),
				t("hud.projecthero.ironman.chip.visor_open") };
		int[] widths = new int[chips.length];
		for (int i = 0; i < chips.length; i++) {
			widths[i] = Math.min(bw, w(chips[i]) + 7);
			helper.assertTrue(w(chips[i]) + 7 <= bw, "chip '" + chips[i] + "' fits the block unclipped");
		}
		List<Rect> rects = IronManUiLayout.flowChips(widths, IronManUiLayout.HUD_X, 100, bw, 2, 11);
		for (Rect r : rects) {
			helper.assertTrue(r.x() >= IronManUiLayout.HUD_X && r.right() <= IronManUiLayout.HUD_X + bw, "chip inside block: " + r);
		}
		for (int a = 0; a < rects.size(); a++) {
			for (int b = a + 1; b < rects.size(); b++) {
				helper.assertFalse(rects.get(a).overlaps(rects.get(b)), "chips never overlap");
			}
		}
		helper.succeed();
	}

	/**
	 * v0.16.7 (user): the key boxes are a column along the bottom-right edge -- on screen, in order, clear of the hotbar,
	 * the offhand slot and the hotbar attack indicator (key letters included), and below the top-right status block.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void abilityColumnSitsOnTheLeft(GameTestHelper helper) {
		for (int[] s : SCREENS) {
			Rect[] slots = IronManUiLayout.abilityStrip(s[0], s[1]);
			helper.assertTrue(slots.length == 6, "six slots");
			// v0.16.7 (user): the HUD is on the LEFT -- the column hugs the left edge, right under the status block, and its
			// right edge stays left of the offhand slot (29) left of the hotbar
			int vanillaLeft = s[0] / 2 - 91 - 29;
			Rect status = IronManUiLayout.statusBlock(s[0], true);
			for (int i = 0; i < 6; i++) {
				Rect r = slots[i];
				helper.assertTrue(r.insideScreen(s[0], s[1]), "slot on screen at " + s[0] + "x" + s[1]);
				helper.assertTrue(r.x() - IronManUiLayout.KEY_LABEL_W >= 2, "key letters on screen at " + s[0] + "x" + s[1]);
				helper.assertTrue(r.right() <= vanillaLeft - 2,
						"column clear of the hotbar / offhand slot at " + s[0] + "x" + s[1]);
				helper.assertTrue(r.x() <= 20, "column hugs the left edge");
				if (i > 0) {
					helper.assertTrue(r.y() >= slots[i - 1].bottom() && r.x() == slots[i - 1].x(), "slots stacked in order, no overlap");
				}
			}
			helper.assertTrue(status.x() <= 8, "the status block is top-left at " + s[0] + "x" + s[1]);
			helper.assertTrue(status.bottom() + 3 <= slots[0].y() - 5, // the column's red tick sits 5 px above its first box
					"the status block stays above the column at " + s[0] + "x" + s[1] + " (" + status + ")");
			// the top-right column (strip + its meters / chips) stays right of the status block
			helper.assertTrue(IronManUiLayout.rightColumnX(s[0]) >= status.right() || s[0] < 320,
					"top-right block and status block side by side at " + s[0] + "x" + s[1]);
		}
		helper.succeed();
	}

	/**
	 * v0.17.7 (user: "it should show the players full coordinates where the 'alt' part is ... make it fit and look good"): the
	 * visor strip shows X / Y / Z where ALT was, HDG and SPD beside it, and never runs wider than its room -- at GUI scales 1-4
	 * on a 1080p and a 480p window and with long negative coordinates.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void telemetryStripFitsBesideTheStatusBlock(GameTestHelper helper) {
		int gap = IronManUiLayout.VISOR_ARC_GAP;
		int keepLeft = IronManUiLayout.HUD_X + IronManUiLayout.VISOR_DOLL_W + IronManUiLayout.VISOR_GAP + 140; // the top-left rows beside the doll
		int hdg = w(f("hud.projecthero.ironman.strip.hdg", "359° NW"));
		int spd = w(f("hud.projecthero.ironman.strip.spd", 99));
		int clock = w(f("hud.projecthero.ironman.strip.clock", "23:59"));
		int[][] coords = { { 1234, 87, -560 }, { -29999999, -64, -29999999 }, { 0, 320, 0 } };
		for (int sw : new int[] { 1920, 960, 640, 480, 854, 427, 284, 213 }) {
			int maxW = Math.min(IronManUiLayout.visorArcMaxWidth(sw), sw - 2 * keepLeft - 28);
			for (int[] c : coords) {
				int full = w(f("hud.projecthero.ironman.strip.xyz", c[0], c[1], c[2]));
				int compact = w(f("hud.projecthero.ironman.strip.xyz_short", c[0], c[1], c[2]));
				helper.assertTrue(compact < full, "the compact coordinates are narrower");
				IronManUiLayout.StripPlan plan = IronManUiLayout.visorStripPlan(full, compact, hdg, spd, clock, gap, maxW);
				if (plan == null) {
					helper.assertTrue(hdg > maxW, "the strip only disappears when even HDG does not fit (" + sw + ")");
					continue;
				}
				// lay it out the way IronManVisorHud does: [xyz] HDG [SPD] [clock], left to right from startX
				int x = plan.startX();
				List<int[]> boxes = new ArrayList<>();
				if (plan.xyz() >= 0) {
					boxes.add(new int[] { x, plan.xyz() == 0 ? full : compact });
					x += boxes.get(boxes.size() - 1)[1] + gap;
				}
				boxes.add(new int[] { x, hdg });
				x += hdg + gap;
				if (plan.spd()) {
					boxes.add(new int[] { x, spd });
					x += spd + gap;
				}
				if (plan.clock()) {
					boxes.add(new int[] { x, clock });
				}
				for (int i = 0; i < boxes.size(); i++) {
					int[] b = boxes.get(i);
					helper.assertTrue(b[0] >= -plan.reach() && b[0] + b[1] <= plan.reach(), "segment inside the strip's reach at " + sw);
					if (i > 0) {
						int[] a = boxes.get(i - 1);
						helper.assertTrue(a[0] + a[1] + 3 < b[0] - 3, "segment backings never overlap at " + sw);
					}
				}
				helper.assertTrue(2 * plan.reach() <= maxW, "the strip fits its room at " + sw + ": " + plan + " / " + maxW);
			}
		}
		// a normal reading at GUI scale 2 on a 1080p window: the full coordinates, HDG over the centre notch, and SPD
		int full = w(f("hud.projecthero.ironman.strip.xyz", 1234, 87, -560));
		int compact = w(f("hud.projecthero.ironman.strip.xyz_short", 1234, 87, -560));
		IronManUiLayout.StripPlan plan = IronManUiLayout.visorStripPlan(full, compact, hdg, spd, clock, gap,
				Math.min(IronManUiLayout.visorArcMaxWidth(960), 960 - 2 * keepLeft - 28));
		helper.assertTrue(plan != null && plan.xyz() == 0 && plan.spd(), "full coordinates and SPD at 960 wide: " + plan);
		helper.assertTrue(plan.startX() + full + gap == -hdg / 2, "HDG centred on the notch at 960 wide: " + plan);
		// the longest coordinates still show (compact) at GUI scale 2
		int lf = w(f("hud.projecthero.ironman.strip.xyz", -29999999, -64, -29999999));
		int lc = w(f("hud.projecthero.ironman.strip.xyz_short", -29999999, -64, -29999999));
		IronManUiLayout.StripPlan longPlan = IronManUiLayout.visorStripPlan(lf, lc, hdg, spd, clock, gap,
				Math.min(IronManUiLayout.visorArcMaxWidth(960), 960 - 2 * keepLeft - 28));
		helper.assertTrue(longPlan != null && longPlan.xyz() >= 0, "world-border coordinates still show at 960 wide: " + longPlan);
		helper.succeed();
	}

	/** v0.18.12 (user): the biome after the strip's last segment stays on the screen and clear of the effect icons, or goes under the strip. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theBiomeFitsBesideTheStrip(GameTestHelper helper) {
		int gap = IronManUiLayout.VISOR_ARC_GAP;
		for (int sw : new int[] { 1920, 960, 854, 640, 480, 427 }) {
			for (int end : new int[] { 30, 91, 150 }) {
				for (int icons : new int[] { 0, 25, 100, 200 }) {
					for (int biome : new int[] { 30, 130, 220 }) {
						int room = IronManUiLayout.visorBiomeRoom(sw, end, icons, gap, biome);
						String at = sw + "/" + end + "/" + icons + "/" + biome + ": " + room;
						helper.assertTrue(room <= biome && (room < 0 || room >= Math.min(biome, IronManUiLayout.VISOR_BIOME_MIN)), "readable " + at);
						helper.assertTrue(room < 0 || sw / 2 + end + gap + room + 3 <= sw - icons, "on the screen " + at);
					}
				}
			}
		}
		helper.assertTrue(IronManUiLayout.visorBiomeRoom(640, 120, 0, gap, 130) == 130, "a long name whole at 640 wide");
		helper.assertTrue(IronManUiLayout.visorBiomeRoom(480, 120, 100, gap, 130) < 0, "no room: under the strip");
		helper.succeed();
	}

	/** v0.16.7 (user): the target card never covers the crosshair or the key column, and stays on screen. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void targetCardKeepsClear(GameTestHelper helper) {
		for (int[] s : SCREENS) {
			for (int h : new int[] { 60, 110 }) {
				Rect card = IronManUiLayout.targetCard(s[0], s[1], 150, h);
				helper.assertTrue(card.insideScreen(s[0], s[1]), "card on screen at " + s[0] + "x" + s[1]);
				Rect crosshair = new Rect(s[0] / 2 - 8, s[1] / 2 - 8, 16, 16);
				helper.assertFalse(card.overlaps(crosshair), "card clear of the crosshair at " + s[0] + "x" + s[1]);
				Rect[] slots = IronManUiLayout.abilityStrip(s[0], s[1]);
				Rect column = new Rect(slots[0].x() - IronManUiLayout.KEY_LABEL_W, slots[0].y(), slots[0].w() + IronManUiLayout.KEY_LABEL_W,
						slots[5].bottom() - slots[0].y());
				// (on a 320-wide screen the card has to flip left of the crosshair; it may cover the left column there)
				helper.assertTrue(s[0] <= 320 || !card.overlaps(column), "card clear of the key column at " + s[0] + "x" + s[1]);
				// hotbar (22) + XP bar + hearts / food + air bubbles end 49 px above the bottom
				helper.assertTrue(card.bottom() <= s[1] - 49, "card clear of the hotbar, hearts and food at " + s[0] + "x" + s[1]);
			}
		}
		helper.succeed();
	}

	/** v0.16.7 (user): the threat levels read the way a player would expect. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void threatLevelsAreIntuitive(GameTestHelper helper) {
		IronManThreat.Level cow = IronManThreat.level(0f, 20f, 2, false, false, false);
		IronManThreat.Level zombie = IronManThreat.level(1.5f, 20f, 2, false, false, true);
		IronManThreat.Level vindicator = IronManThreat.level(6f, 20f, 3, false, false, true);
		IronManThreat.Level wounded = IronManThreat.level(6f, 8f, 3, false, false, true);
		IronManThreat.Level golem = IronManThreat.level(12f, 20f, 10, false, false, false);
		IronManThreat.Level boss = IronManThreat.level(3f, 20f, 60, true, false, true);
		IronManThreat.Level bigBoss = IronManThreat.level(8f, 20f, 60, true, false, true);
		IronManThreat.Level hero = IronManThreat.level(1f, 20f, 4, false, true, true);
		helper.assertTrue(cow == IronManThreat.Level.MINIMAL, "a harmless mob is MINIMAL: " + cow);
		helper.assertTrue(zombie == IronManThreat.Level.LOW, "a zombie against an armoured suit is LOW: " + zombie);
		helper.assertTrue(vindicator == IronManThreat.Level.HIGH, "a hit taking ~30% of you is HIGH: " + vindicator);
		helper.assertTrue(wounded == IronManThreat.Level.EXTREME, "the same hit at 8 HP is EXTREME: " + wounded);
		helper.assertTrue(golem == IronManThreat.Level.LOW, "a neutral golem stays LOW until provoked: " + golem);
		helper.assertTrue(boss == IronManThreat.Level.HIGH && bigBoss == IronManThreat.Level.EXTREME, "bosses: " + boss + " / " + bigBoss);
		helper.assertTrue(hero == IronManThreat.Level.MODERATE, "a player with a power is at least MODERATE: " + hero);
		helper.assertTrue(IronManThreat.hitsToDown(20f, 7f) == 3 && IronManThreat.hitsToDown(20f, 0f) == 0, "hits to down");
		helper.assertTrue("3".equals(IronManThreat.hearts(6f)) && "1.5".equals(IronManThreat.hearts(3f)), "hearts format");
		for (IronManThreat.Level l : IronManThreat.Level.values()) {
			helper.assertTrue(w(t(l.langKey())) + 8 + w(t("hud.projecthero.ironman.threat.title")) + 5 + 25 <= 140, "threat pill fits: " + l);
		}
		helper.succeed();
	}

	// ------------------------------------------------------------------ call armour grid

	@GameTest(template = EMPTY_STRUCTURE)
	public void callGridFitsAndScrolls(GameTestHelper helper) {
		int count = suits().size();
		for (int[] s : SCREENS) {
			int cols = IronManUiLayout.gridColumns(s[0]);
			helper.assertTrue(cols >= 1, "at least one column");
			helper.assertTrue(IronManUiLayout.gridViewportHeight(s[1]) >= IronManUiLayout.CARD_H, "a whole card is always visible");
			for (int i = 0; i < count; i++) {
				Rect r = IronManUiLayout.card(i, s[0], 0);
				helper.assertTrue(r.x() >= 0 && r.right() <= s[0], "card " + i + " inside the width at " + s[0]);
				int scroll = IronManUiLayout.scrollToShow(i, s[0], s[1], 0, count);
				Rect shown = IronManUiLayout.card(i, s[0], scroll);
				helper.assertTrue(shown.y() >= IronManUiLayout.GRID_TOP
						&& shown.bottom() <= IronManUiLayout.GRID_TOP + IronManUiLayout.gridViewportHeight(s[1]),
						"keyboard focus scrolls card " + i + " fully into view at " + s[0] + "x" + s[1]);
				helper.assertTrue(scroll <= IronManUiLayout.gridMaxScroll(count, s[0], s[1]), "scroll within range");
			}
			helper.assertTrue(IronManUiLayout.GRID_TOP + IronManUiLayout.gridViewportHeight(s[1]) <= s[1] - 36,
					"the viewport leaves room for the hint line and the Cancel button");
		}
		helper.assertTrue(IronManUiLayout.gridColumns(W) == 2, "two columns at 320 wide");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void callCardTextFits(GameTestHelper helper) {
		int iw = IronManUiLayout.CARD_INFO_W;
		helper.assertTrue(IronManUiLayout.CARD_INFO_X + iw <= IronManUiLayout.CARD_W, "info column inside the card");
		for (IronManSuit suit : suits()) {
			helper.assertTrue(w(t(suit.nameKey())) + 1 <= iw, "suit name fits a card: " + suit.id());
			float cap = suit.energyCapacity();
			float maxI = IronManEnergy.maxIntegrity(suit.id());
			helper.assertTrue(w(IronManUiLayout.exact(cap, cap)) <= iw - 6, "exact charge fits inside the Slab");
			helper.assertTrue(w(IronManUiLayout.exact(maxI, maxI)) <= iw - 6, "exact integrity fits inside the Slab");
		}
		helper.assertTrue(w(t("screen.projecthero.suit_call.charge")) + 6 + w("100,00%") <= iw, "CHARGE + % fit");
		helper.assertTrue(w(t("screen.projecthero.suit_call.integrity")) + 6 + w("100,00%") <= iw, "INTEGRITY + % fit");
		for (com.projecthero.mod.ironman.suit.SuitStatus.State st : com.projecthero.mod.ironman.suit.SuitStatus.State.values()) {
			helper.assertTrue(w(t("screen.projecthero.suit_call.state." + st.name().toLowerCase(java.util.Locale.ROOT))) <= iw - 6, "what it is doing fits: " + st);
		}
		// v0.18.11: the bottom line, beside the Send home button when there can be one
		String k = "screen.projecthero.suit_call.";
		for (String why : new String[] { "take_off", "incomplete", "low_charge", "cant_fly", "blocked", "wrecked", "extremis", "busy", "gantry" }) {
			helper.assertTrue(w(t(k + "why." + why)) <= IronManUiLayout.CARD_WORDS_W, "why not, beside the button: " + why);
		}
		for (String why : new String[] { "worn", "coming", "unknown", "unpack", "uplink", "wrecked", "take_off", "gantry", "incomplete", "low_charge", "other_dimension", "cant_fly",
				"blocked", "extremis", "repeaters", "busy", "no_platform", "land" }) {
			helper.assertTrue(w(t(k + "why." + why)) <= IronManUiLayout.CARD_W - 10, "why not: " + why);
			helper.assertTrue(w(t(k + "why_long." + why)) <= W - 12, "the whole reason at 320: " + why);
		}
		for (String s : new String[] { "come", "come_on", "come_swap" }) {
			helper.assertTrue(w(t(k + s)) <= IronManUiLayout.CARD_WORDS_W, "what a click does: " + s);
		}
		helper.assertTrue(w(t(k + "home")) <= IronManUiLayout.CARD_HOME_W - 4, "Send home fits its button");
		for (String s : new String[] { "hint", "hint_home", "hint_swap", "hint_swap_home", "hint_worn", "hint_worn_stays" }) {
			helper.assertTrue(w(t(k + s)) <= W - 12, "fits at 320: " + s);
		}
		Rect card = IronManUiLayout.card(0, W, 0), home = IronManUiLayout.cardHome(card), all = IronManUiLayout.allHome(W);
		helper.assertTrue(home.x() > card.x() + IronManUiLayout.CARD_WORDS_W && home.right() < card.right() && home.bottom() <= card.bottom(), "the button is in its card: " + home);
		helper.assertTrue(all.x() >= 0 && all.right() <= W && all.bottom() <= IronManUiLayout.GRID_TOP && w(t(k + "all_home")) <= all.w() - 4, "Send all home above the cards: " + all);
		helper.succeed();
	}

	// ------------------------------------------------------------------ blueprint track

	@GameTest(template = EMPTY_STRUCTURE)
	public void blueprintTrackFits(GameTestHelper helper) {
		List<IronManSuit> marks = suits();
		int n = marks.size();
		for (int[] s : SCREENS) {
			Rect[] nodes = IronManUiLayout.trackNodes(n, s[0], s[1] / 2);
			int panelL = s[0] / 2 - (Math.min(s[0], 420) - 16) / 2;
			int panelR = panelL + Math.min(s[0], 420) - 16;
			int labelMax = IronManUiLayout.trackLabelMaxWidth(n, s[0]);
			for (int i = 0; i < n; i++) {
				helper.assertTrue(nodes[i].x() >= panelL + 4 && nodes[i].right() <= panelR - 4, "node inside the panel at " + s[0]);
				if (i > 0 && nodes[i].y() == nodes[i - 1].y()) { // v0.18.11: Era III is a second row
					helper.assertTrue(nodes[i].x() - nodes[i - 1].right() >= 12, "room for the connecting line");
				}
				int lw = Math.min(labelMax, w(t(marks.get(i).nameKey())));
				int cx = nodes[i].x() + IronManUiLayout.NODE / 2;
				helper.assertTrue(cx - lw / 2 >= 0 && cx + lw / 2 <= s[0], "label on screen");
				if (i >= 2 && nodes[i].y() == nodes[i - 2].y()) {
					int pcx = nodes[i - 2].x() + IronManUiLayout.NODE / 2;
					int plw = Math.min(labelMax, w(t(marks.get(i - 2).nameKey())));
					helper.assertTrue(pcx + plw / 2 + 2 <= cx - lw / 2, "same-side labels never overlap");
				}
				helper.assertTrue(w(t(marks.get(i).nameKey())) <= labelMax, "mark name never needs ellipsizing at " + s[0]);
			}
		}
		helper.assertTrue(w(f("screen.projecthero.blank_blueprint.locked_short", "Mark VII")) <= W - 32, "locked line fits");
		helper.assertTrue(w(f("screen.projecthero.blank_blueprint.make", "Mark VII")) <= W - 32, "stamp line fits");
		helper.assertTrue(w(t("screen.projecthero.blank_blueprint.subtitle")) <= W - 28, "subtitle fits");
		helper.succeed();
	}

	// ------------------------------------------------------------------ weapon wheel

	@GameTest(template = EMPTY_STRUCTURE)
	public void weaponWheelHitTestMatchesTheDrawnWedges(GameTestHelper helper) {
		int n = IronManAbilities.WEAPON_WHEEL_SECTORS.length;
		double r = 70;
		for (int i = 0; i < n; i++) {
			double c = IronManUiLayout.sectorCentre(i, n);
			helper.assertTrue(IronManUiLayout.wheelSector(Math.cos(c) * r, Math.sin(c) * r, n, 20) == i,
					"pointing at wedge " + i + "'s centre selects it");
			double half = Math.PI / n;
			for (double off : new double[] { -half + 0.02, half - 0.02 }) {
				helper.assertTrue(IronManUiLayout.wheelSector(Math.cos(c + off) * r, Math.sin(c + off) * r, n, 20) == i,
						"anywhere inside wedge " + i + " selects it (half-sector offset)");
			}
			helper.assertTrue(IronManUiLayout.wheelSector(Math.cos(c + half + 0.02) * r, Math.sin(c + half + 0.02) * r, n, 20) == (i + 1) % n,
					"just past the edge is the next wedge");
		}
		helper.assertTrue(IronManUiLayout.wheelSector(0, -70, n, 20) == 0, "straight up is sector 0");
		helper.assertTrue(IronManUiLayout.wheelSector(5, 5, n, 20) == -1, "the centre is a dead zone");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void weaponWheelFitsAndLabelsFit(GameTestHelper helper) {
		for (int[] s : SCREENS) {
			int[] radii = IronManUiLayout.wheelRadii(s[0], s[1]);
			int cy = s[1] / 2;
			helper.assertTrue(cy - radii[1] - 18 >= 0, "title above the wheel stays on screen at " + s[0] + "x" + s[1]);
			helper.assertTrue(cy + radii[1] + 10 + 9 <= s[1], "hint below the wheel stays on screen");
			helper.assertTrue(radii[1] - radii[0] >= 26, "the ring holds an icon plus a label line");
			int tw = IronManUiLayout.wheelTextWidth(radii[0]);
			for (String sector : IronManAbilities.WEAPON_WHEEL_SECTORS) {
				helper.assertTrue(w(t("hud.projecthero.ironman.ability." + sector)) <= tw,
						"name fits the centre disc: " + sector + " (" + tw + " px)");
				helper.assertTrue(IronManUiLayout.wrapLines(t("screen.projecthero.weapon_wheel.desc." + sector), tw,
						IronManUiLayout::approxWidth) <= 2, "description wraps to at most two lines: " + sector);
			}
		}
		helper.assertTrue(w(t("screen.projecthero.weapon_wheel.hint")) <= W - 12, "hint fits at 320");
		helper.succeed();
	}

	// ------------------------------------------------------------------ Stark Fabricator + Suit Platform

	@GameTest(template = EMPTY_STRUCTURE)
	public void fabricatorChecklistCountsLikeTheMachine(GameTestHelper helper) {
		List<ItemStack> grid = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			grid.add(ItemStack.EMPTY);
		}
		grid.set(0, new ItemStack(Items.IRON_INGOT, 3));
		grid.set(4, new ItemStack(Items.IRON_INGOT, 5));
		grid.set(8, new ItemStack(Items.GOLD_INGOT, 2));
		helper.assertTrue(IronManUiLayout.have(grid, Items.IRON_INGOT) == 8, "have sums every input slot");
		helper.assertTrue(IronManUiLayout.have(grid, Items.DIAMOND) == 0, "missing = 0");
		List<ItemStack> withOutput = new ArrayList<>(grid);
		withOutput.add(new ItemStack(Items.IRON_INGOT, 64)); // slot 9+ (blueprint / output) is not an input
		helper.assertTrue(IronManUiLayout.have(withOutput, Items.IRON_INGOT) == 8, "only the nine inputs count");
		helper.succeed();
	}

	private static final String WB = "screen.projecthero.stark_workbench.";

	/** Does {@code text} fit {@code room} px without being cut (the Workbench shrinks long words to 0.6 at least)? */
	private static boolean shrinks(String text, int room) {
		return w(text) * IronManUiLayout.FAB_LEAST <= room;
	}

	/** v0.18.11: the Stark Workbench's assembly line screen: nothing overlaps, all of it fits 320 x 240. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void fabricatorLayoutFits(GameTestHelper helper) {
		Rect panel = new Rect(0, 0, IronManUiLayout.FAB_W, IronManUiLayout.FAB_H);
		helper.assertTrue(panel.w() <= W && panel.h() <= H, "the workbench panel fits " + W + " x " + H);
		java.util.Map<String, Rect> all = new java.util.LinkedHashMap<>();
		all.put("title", new Rect(6, 3, IronManUiLayout.FAB_TITLE_W, 12));
		all.put("view more", IronManUiLayout.fabMore());
		all.put("suit picker", IronManUiLayout.fabPick());
		all.put("line", IronManUiLayout.fabLine());
		for (int i = 0; i < 5; i++) {
			all.put("piece " + i, IronManUiLayout.fabTab(i));
		}
		all.put("suit", IronManUiLayout.fabHolo());
		all.put("materials", IronManUiLayout.fabBox());
		all.put("tray tab", IronManUiLayout.fabPage(0));
		all.put("left over tab", IronManUiLayout.fabPage(1));
		for (int i = 0; i < 26; i++) {
			all.put("machine slot " + i, new Rect(IronManUiLayout.FAB_SLOTS[i][0] - 1, IronManUiLayout.FAB_SLOTS[i][1] - 1, 18, 18));
		}
		for (int i = 0; i < 36; i++) {
			all.put("player slot " + i, new Rect(IronManUiLayout.FAB_INV_X - 1 + i % 9 * 18, (i < 27 ? IronManUiLayout.FAB_INV_Y + i / 9 * 18 : IronManUiLayout.FAB_HOTBAR_Y) - 1, 18, 18));
		}
		List<String> names = new ArrayList<>(all.keySet());
		for (int i = 0; i < names.size(); i++) {
			Rect a = all.get(names.get(i));
			helper.assertTrue(a.x() >= 2 && a.y() >= 2 && a.right() <= panel.w() - 2 && a.bottom() <= panel.h() - 2, names.get(i) + " inside the panel");
			for (int j = i + 1; j < names.size(); j++) {
				helper.assertFalse(a.overlaps(all.get(names.get(j))), names.get(i) + " clear of " + names.get(j));
			}
		}
		// inside the boxes
		Rect line = IronManUiLayout.fabLine();
		for (int i = 0; i < 12; i++) {
			Rect chip = IronManUiLayout.fabChip(i);
			helper.assertTrue(chip.right() <= IronManUiLayout.FAB_LINE_X + IronManUiLayout.FAB_LINE_W && chip.y() > line.y() + 9
					&& chip.bottom() <= IronManUiLayout.FAB_LINE_BAR_Y, "part " + i + " on the line");
		}
		helper.assertTrue(IronManUiLayout.fabGoal().right() < line.right() && IronManUiLayout.fabGoal().x() >= IronManUiLayout.FAB_LINE_X + IronManUiLayout.FAB_LINE_W + 10
				&& IronManUiLayout.fabGoal().bottom() <= IronManUiLayout.FAB_LINE_BAR_Y && IronManUiLayout.FAB_LINE_BAR_Y + 5 < line.bottom() + 1, "the armour and the bar on the line");
		Rect box = IronManUiLayout.fabBox();
		for (int i = 0; i < 2 * IronManUiLayout.FAB_NEED_ROWS; i++) {
			Rect cell = IronManUiLayout.fabNeedRow(i);
			helper.assertTrue(cell.x() > box.x() && cell.right() <= box.right() - 5 && cell.bottom() <= IronManUiLayout.FAB_BUTTON_Y, "material " + i + " in its box, clear of the scroll bar");
		}
		helper.assertTrue(IronManUiLayout.fabBuild().bottom() < box.bottom() && IronManUiLayout.fabBuild().right() < box.right()
				&& !IronManUiLayout.fabFill().overlaps(IronManUiLayout.fabBuild()), "the two buttons in the box");
		Rect menu = IronManUiLayout.fabMenu();
		helper.assertTrue(menu.right() <= panel.w() - 2 && menu.y() >= IronManUiLayout.fabPick().bottom(), "the suit list under its button");
		for (int i = 0; i < 4; i++) {
			helper.assertTrue(IronManUiLayout.fabEraTab(i).right() < menu.right() && w(f(WB + "era", new String[] { "I", "II", "III", "IV" }[i])) <= IronManUiLayout.fabEraTab(i).w() - 13,
					"era tab " + i);
			helper.assertTrue(w(t(WB + "stat." + new String[] { "armour", "integrity", "reactor", "flight" }[i])) * IronManUiLayout.FAB_SMALL <= IronManUiLayout.FAB_STAT_LABEL_W - 9, "stat label " + i);
		}
		helper.assertTrue(IronManUiLayout.fabListRow(IronManUiLayout.FAB_MENU_ROWS - 1).bottom() < menu.bottom(), "the suit rows in the list");
		helper.succeed();
	}

	/** v0.18.11: no word on the Stark Workbench's screen is ever cut. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void fabricatorWordsFit(GameTestHelper helper) {
		String[] pieces = { "helmet", "chestplate", "leggings", "boots" };
		helper.assertTrue(w(t(WB + "title")) <= IronManUiLayout.FAB_TITLE_W, "the title");
		for (int i = 0; i < 5; i++) {
			String name = i == 4 ? t(WB + "whole_suit") : t("screen.projecthero.stark_fabricator.piece." + pieces[i]);
			helper.assertTrue(w(name) * 0.8f <= IronManUiLayout.fabTab(i).w() - (i == 4 ? 5 : 19) - 11, "piece button: " + name);
		}
		helper.assertTrue(shrinks(t(WB + "fill"), IronManUiLayout.fabFill().w() - 6), "Fill");
		int main = IronManUiLayout.fabBuild().w() - 6;
		for (String k : new String[] { "fabricate", "cancel", "main.nothing", "main.locked", "main.blueprint", "main.done", "main.output" }) {
			helper.assertTrue(shrinks(t(WB + k), main), "main button: " + k);
		}
		int lineW = IronManUiLayout.fabLine().w() - 14;
		int time = (int) (Math.max(w(f(WB + "time_left", f(WB + "for_min_s", 19, 59))), w(f(WB + "time", f(WB + "for_min", 20)))) * IronManUiLayout.FAB_SMALL) + 1;
		for (String k : new String[] { "line", "line_none", "finished", "wait.output", "wait.shelf" }) {
			helper.assertTrue(shrinks(t(WB + k), lineW - time), "the line says: " + k);
		}
		helper.assertTrue(shrinks(f(WB + "ready_first", "Helmet"), lineW - time), "the line says what can start");
		var book = com.projecthero.mod.ironman.fabricator.PartBook.of(helper.getLevel());
		for (var part : book.parts()) {
			String name = part.result().getHoverName().getString();
			helper.assertTrue(shrinks(f(WB + "job_of", "Mk XIII Helmet", f(WB + "making", name, 18, 18)), lineW - time), "making " + name);
		}
		int nameW = IronManUiLayout.fabNeedRow(0).w() - 19;
		for (String suit : com.projecthero.mod.ironman.item.IronManItems.MARK_ORDER) {
			String full = t("projecthero.ironman.suit." + suit + ".name") + "  " + t("projecthero.ironman.suit." + suit + ".comic");
			helper.assertTrue(shrinks(full, IronManUiLayout.FAB_PICK_W - 2 * IronManUiLayout.FAB_PICK_ARROW - 22) && shrinks(full, IronManUiLayout.FAB_MENU_LIST_W - 16), "suit name " + full);
			for (var e : com.projecthero.mod.ironman.fabricator.FabricationPlan.of(book, book.choice(suit,
					com.projecthero.mod.ironman.fabricator.StarkWorkbench.WHOLE_SUIT), i -> 0).raw().entrySet()) {
				String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getKey()).getPath();
				String own = new ItemStack(e.getKey()).getHoverName().getString();
				String name = lang.has(WB + "short." + path) ? t(WB + "short." + path) : own;
				float count = w("999/" + e.getValue()) * IronManUiLayout.FAB_SMALL;
				helper.assertTrue(count <= IronManUiLayout.FAB_NEED_COUNT_W, "the numbers fit: 999/" + e.getValue());
				int room = (int) (nameW - count);
				helper.assertTrue(shrinks(name, room) || IronManUiLayout.wrapLines(name, (int) (room / 0.6f), IronManUiV01421GameTests::w) <= 2,
						"the material's name fits its cell: " + name);
				helper.assertTrue(shrinks(f(WB + "main.need", 99, name), main), "the main button names " + name);
				helper.assertTrue(lang.has(WB + "get." + path), "a hint where to get " + own);
			}
		}
		helper.succeed();
	}

	/** v0.18.11: the line of parts is the job in the order the machine does it: each part after its own ingredients, the piece last. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void fabricatorLineIsInTheOrderOfWork(GameTestHelper helper) {
		var book = com.projecthero.mod.ironman.fabricator.PartBook.of(helper.getLevel());
		for (String suit : com.projecthero.mod.ironman.item.IronManItems.MARK_ORDER) {
			var pieces = book.choice(suit, com.projecthero.mod.ironman.fabricator.StarkWorkbench.WHOLE_SUIT);
			var line = com.projecthero.mod.ironman.fabricator.FabricationPlan.line(book, pieces, i -> 0);
			java.util.Map<net.minecraft.world.item.Item, Integer> made = new java.util.HashMap<>();
			int built = 0;
			for (var step : line) {
				for (var in : step.recipe().inputs()) {
					if (book.isPart(in.item())) {
						helper.assertTrue(made.merge(in.item(), -in.count() * step.runs(), Integer::sum) >= 0, suit + ": " + in.item() + " is made before it is used");
					}
				}
				if (step.build()) {
					helper.assertTrue(step.recipe() == pieces.get(built++), suit + ": the pieces in order");
				} else {
					made.merge(step.item(), step.makes(), Integer::sum);
				}
			}
			helper.assertTrue(built == (com.projecthero.mod.ironman.fabricator.FabricatorRecipes.oneJob(suit) ? 1 : 4) && line.get(line.size() - 1).build(), suit + ": all four pieces, the last thing on the line is armour");
			helper.assertTrue(line.stream().mapToInt(com.projecthero.mod.ironman.fabricator.FabricationPlan.Step::ticks).sum()
					== com.projecthero.mod.ironman.fabricator.FabricationPlan.ticks(book, pieces, i -> 0), "the time shown is the line's");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void fabricatorAndPlatformMenusMatchTheirScreens(GameTestHelper helper) {
		net.minecraft.world.entity.player.Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		var fab = new com.projecthero.mod.ironman.fabricator.StarkFabricatorMenu(1, player.getInventory(), helper.absolutePos(net.minecraft.core.BlockPos.ZERO));
		for (int i = 0; i < IronManUiLayout.FAB_SLOTS.length; i++) {
			var sl = fab.slots.get(i);
			helper.assertTrue(sl.x == IronManUiLayout.FAB_SLOTS[i][0] && sl.y == IronManUiLayout.FAB_SLOTS[i][1],
					"fabricator slot " + i + " where the texture's well is (" + sl.x + "," + sl.y + ")");
		}
		for (int i = IronManUiLayout.FAB_SLOTS.length; i < fab.slots.size(); i++) {
			var sl = fab.slots.get(i);
			helper.assertTrue(sl.y >= IronManUiLayout.FAB_INV_Y && sl.y + 17 <= IronManUiLayout.FAB_H - 4 && sl.x + 17 <= IronManUiLayout.FAB_W,
					"player slot " + i + " inside the workbench panel");
			helper.assertTrue(sl.y > IronManUiLayout.fabBox().bottom(), "player slots below the materials");
			helper.assertTrue(sl.x > IronManUiLayout.FAB_SLOTS[6][0] + 17, "player slots right of the machine slots");
		}
		var plat = new com.projecthero.mod.ironman.fabricator.IronManSuitPlatformMenu(2, player.getInventory(), helper.absolutePos(net.minecraft.core.BlockPos.ZERO));
		for (int i = 0; i < 4; i++) {
			var sl = plat.slots.get(i);
			helper.assertTrue(sl.x == 53 + i * 20 && sl.y == 32, "platform armour slot " + i + " unchanged");
		}
		for (int i = 4; i < plat.slots.size(); i++) {
			helper.assertTrue(plat.slots.get(i).y + 17 <= IronManUiLayout.PLAT_H - 2, "platform player slot inside the panel");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void platformMetersFit(GameTestHelper helper) {
		int mw = IronManUiLayout.PLAT_METER_W;
		helper.assertTrue(IronManUiLayout.PLAT_METER_X + mw <= IronManUiLayout.PLAT_W - 5, "meters inside the panel");
		helper.assertTrue(IronManUiLayout.PLAT_H <= H, "the platform panel fits 240 high");
		for (IronManSuit suit : suits()) {
			float cap = suit.energyCapacity();
			float maxI = IronManEnergy.maxIntegrity(suit.id());
			helper.assertTrue(w(IronManUiLayout.exact(cap, cap)) <= mw - 6, "exact charge fits the Slab");
			helper.assertTrue(w(IronManUiLayout.exact(maxI, maxI)) <= mw - 6, "exact integrity fits the Slab");
			helper.assertTrue(w(t(suit.nameKey())) <= 80, "stored mark name fits over the slots");
		}
		helper.assertTrue(w(t("screen.projecthero.suit_platform.empty")) <= 80, "'no suit' fits over the slots");
		helper.assertTrue(w("+10/s") <= 30 && w(t("screen.projecthero.suit_platform.regen_short")) <= 30, "regen plate text fits");
		// v0.15.4: the Deploy / Retrieve buttons are gone; the Stark Gantry hint wraps into their two-line strip
		helper.assertTrue(w(t("screen.projecthero.suit_platform.gantry_hint")) <= 2 * (mw - 12), "gantry hint fits in two lines");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void guiTexturesAreSized(GameTestHelper helper) {
		for (Map.Entry<String, int[]> e : Map.of( // v0.16.7 (user): the Stark Workbench screen is drawn in code (no texture)
				"iron_man_suit_platform", new int[] { 256, 256 }).entrySet()) {
			try (InputStream in = IronManUiV01421GameTests.class.getResourceAsStream(
					"/assets/projecthero/textures/gui/" + e.getKey() + ".png")) {
				helper.assertTrue(in != null, "texture present: " + e.getKey());
				byte[] head = in.readNBytes(24);
				int pw = ((head[16] & 0xFF) << 24) | ((head[17] & 0xFF) << 16) | ((head[18] & 0xFF) << 8) | (head[19] & 0xFF);
				int ph = ((head[20] & 0xFF) << 24) | ((head[21] & 0xFF) << 16) | ((head[22] & 0xFF) << 8) | (head[23] & 0xFF);
				helper.assertTrue(pw == e.getValue()[0] && ph == e.getValue()[1], e.getKey() + " is " + pw + "x" + ph);
			} catch (java.io.IOException ex) {
				throw new IllegalStateException(ex);
			}
		}
		helper.succeed();
	}
}
