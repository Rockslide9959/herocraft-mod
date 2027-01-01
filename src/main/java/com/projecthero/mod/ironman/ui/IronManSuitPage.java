package com.projecthero.mod.ironman.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.ironman.IronManPassives;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManHKey;
import com.projecthero.mod.ironman.ability.IronManComicMoves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * v0.17.7 (user: "when player presses I in an armour the armour information is very limited, please make it more fleshed out
 * and give more explanations and information as if its a regular power"): the full page for one Iron Man suit, built from the
 * suit's own data ({@link IronManSuit}, {@link IronManComicKit}) plus a few per-suit lang lines. One source for the I-key page
 * ({@code IronManSuitInfoScreen}, which adds the live status on top) and the suit sections of the Guidebook's Iron Man chapter.
 *
 * <p>Every line is one {@link Component}; the callers word-wrap (TooltipWrap rule). A line that starts with spaces keeps its
 * wrapped rows under the same indent (both callers do a hanging indent), which is how a move's description sits under its key.
 *
 * <p>Page order: era + intro, Suit Stats, Keys &amp; Moves, Passives, Getting the Suit, Putting It On &amp; Taking It Off, HUD,
 * Tips. Per-suit lang: {@code projecthero.ironman_page.<suit>.lore / .passive / .obtain / .wear / .tips} (and {@code .hud} for
 * the suits in {@link #HUD_EXTRA}).
 */
public final class IronManSuitPage {
	/** The default key labels (the Guidebook; the I page passes the player's real binds). */
	public static final String[] DEFAULT_KEYS = { "R", "G", "X", "Z", "V", "C", "H" };
	private static final String P = "projecthero.ironman_page.";
	/** Moves whose kit input is HOLD but that are used as a tap (the hold is a separate move, listed on its own). */
	private static final Set<String> TAP_LIKE_HOLDS = Set.of(EraOneMk7Moves.SENTRY_ID, com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.C_ID, com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.COMBO_ID, com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.GRAB_ID,
			"e1mk1_smoke_screen", EraOneMk2Moves.POUND_ID, EraOneMk3Moves.RAM_ID, EraOneMk2Moves.SWING_ID,
			com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SMOKE_ID, EraOneMk4Moves.SONAR_ID, EraTwoMk6Moves.RAM_ID,
			EraTwoMk8Moves.ZERO_G_ID, EraTwoMk8Moves.WEAPON_ID); // v0.17.7: + the Mk VIII's C and Z
	/** Suits with an extra HUD meter of their own ({@code projecthero.ironman_page.<suit>.hud}). */
	private static final Set<String> HUD_EXTRA = Set.of("mark_9", "mark_6", "mark_vii", "mark_8", "mark_v", "mark_1_v2", "mark_1", "mark_iii", "mark_4",
			"mark_2", "mark_18"); // v0.18.12: + mark_18 = SPARE METAL; v0.17.7: mark_1 = HEAT, mark_iii = OIL (round 3), mark_2 = BOOST / OVERCHARGE / marks

	private IronManSuitPage() {
	}

	private static String fmt(double v) {
		return v == Math.floor(v) ? String.valueOf((long) v) : String.format(java.util.Locale.ROOT, "%.1f", v);
	}

	private static String roman(int n) {
		return switch (n) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			default -> String.valueOf(n);
		};
	}

	/** "Mk I Cave-Forged". */
	public static MutableComponent fullName(IronManSuit suit) {
		return Component.translatable(suit.nameKey()).append(" ").append(Component.translatable(suit.displayKey()));
	}

	/** The suits in progression order: Era I first (Mk I to Mk V), then Era II (Mk VI to the Hulkbuster I). */
	public static List<IronManSuit> progression() {
		List<IronManSuit> out = new ArrayList<>();
		for (IronManSuit s : IronManSuits.all()) {
			if (s.eraOne()) {
				out.add(s);
			}
		}
		for (String id : new String[] { "mark_2", "mark_6", "mark_vii", "mark_9", "mark_8" }) {
			IronManSuit s = IronManSuits.byId(id);
			if (s != null) {
				out.add(s);
			}
		}
		for (IronManSuit s : IronManSuits.all()) {
			if (!out.contains(s) && !com.projecthero.mod.ironman.suit.EraThree.hidden(s.id())) { // v0.18.11: Era III last, unless this install holds it back
				out.add(s);
			}
		}
		return out;
	}

	// ------------------------------------------------------------------ the page

	private static String era(IronManSuit suit) {
		return suit.eraOne() ? "era1" : com.projecthero.mod.ironman.suit.EraFour.is(suit.id()) ? "era4" : com.projecthero.mod.ironman.suit.EraThree.is(suit.id()) ? "era3" : "era2";
	}

	/** The era line and the short intro. */
	public static List<Component> intro(IronManSuit suit) {
		List<Component> out = new ArrayList<>();
		out.add(Component.translatable(P + "era." + era(suit)).withStyle(ChatFormatting.DARK_AQUA));
		out.add(Component.translatable(P + suit.id() + ".lore").withStyle(ChatFormatting.GRAY));
		return out;
	}

	/** Everything after the intro (and after the live status the I page puts in between). */
	public static List<Component> details(IronManSuit suit, String[] keys) {
		String[] k = keys == null || keys.length < 6 ? DEFAULT_KEYS : keys;
		List<Component> out = new ArrayList<>();
		head(out, "stats");
		out.addAll(stats(suit));
		head(out, "keys");
		para(out, P + "keys.intro." + era(suit));
		out.addAll(moves(suit, k));
		head(out, "passives");
		out.addAll(passives(suit));
		head(out, "obtain");
		para(out, P + suit.id() + ".obtain");
		head(out, "wear");
		if (!com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER.equals(suit.id())) { // too big for the Gantry the era's lines speak of
			para(out, P + "wear." + era(suit));
		}
		para(out, P + suit.id() + ".wear");
		head(out, "hud");
		out.addAll(hud(suit));
		head(out, "tips");
		para(out, P + suit.id() + ".tips");
		return out;
	}

	/** The Guidebook's section for one suit: the same page, without the live status. */
	public static List<Component> guide(IronManSuit suit) {
		List<Component> out = new ArrayList<>(intro(suit));
		out.addAll(details(suit, DEFAULT_KEYS));
		return out;
	}

	private static void head(List<Component> out, String section) {
		out.add(Component.empty());
		out.add(Component.translatable(P + "section." + section).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
	}

	private static void para(List<Component> out, String key) {
		out.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
	}

	private static Component row(Component label, String value) {
		return Component.literal(" ").append(label.copy().withStyle(ChatFormatting.GRAY))
				.append(Component.literal("  " + value).withStyle(ChatFormatting.WHITE));
	}

	private static Component bullet(Component text) {
		return Component.literal("  • ").withStyle(ChatFormatting.DARK_GRAY).append(text.copy().withStyle(ChatFormatting.GRAY));
	}

	// ------------------------------------------------------------------ stats

	/** The stat rows: the shared comic stats plus the helmet systems and the full-suit bonuses. */
	public static List<Component> stats(IronManSuit suit) {
		List<Component> out = new ArrayList<>();
		for (IronManComicText.Row r : IronManComicText.stats(suit)) {
			out.add(row(r.label(), r.value()));
		}
		out.add(row(Component.translatable(P + "stat.haste"), "Haste " + roman(IronManPassives.hasteAmplifier(suit) + 1)));
		if (suit.walkSpeedBonus() != 0.0) {
			out.add(row(Component.translatable(P + "stat.walk"), (suit.walkSpeedBonus() > 0 ? "+" : "")
					+ Math.round(suit.walkSpeedBonus() * 100.0) + "%"));
		}
		if (suit.scale() != 1.0f) {
			out.add(row(Component.translatable(P + "stat.scale"), "x" + fmt(suit.scale())));
		}
		// v0.17.7 (user): Resistance is one of the shared comic stat rows now (IronManComicText.stats)
		if (suit.altitudeCeiling() > 0 && suit.altitudeCeiling() < 10000) {
			out.add(row(Component.translatable("screen.projecthero.ironman_info.ceiling"), "Y " + fmt(suit.altitudeCeiling())
					+ (suit.ceilingFreeze() ? "  " + Component.translatable(P + "stat.ceiling_freeze").getString() : "")));
		} else {
			out.add(row(Component.translatable("screen.projecthero.ironman_info.ceiling"), Component.translatable(P + "stat.no_ceiling").getString()));
		}
		out.add(row(Component.translatable("screen.projecthero.ironman_info.scanner"), "mark_1".equals(suit.id()) ? "-"
				: ("mark_2".equals(suit.id()) ? "25" : "100") + " m"));
		out.add(row(Component.translatable(P + "stat.highlight"), fmt(suit.targetScanRange()) + " m"));
		out.add(row(Component.translatable("screen.projecthero.ironman_info.targeting"), yesNo(IronManTargeting.hasTargeting(suit))));
		out.add(row(Component.translatable("screen.projecthero.ironman_info.night_vision"), suit.helmetNightVision()
				? Component.translatable("screen.projecthero.ironman_info.night_vision_auto").getString() : yesNo(false)));
		String air = suit.waterBreathing() ? Component.translatable("screen.projecthero.ironman_info.air_unlimited").getString()
				: suit.airTankSeconds() > 0 ? suit.airTankSeconds() + " s" : yesNo(false);
		out.add(row(Component.translatable("screen.projecthero.ironman_info.air"), air));
		out.add(row(Component.translatable("screen.projecthero.ironman_info.auto_feed"), yesNo(suit.autoFeed())));
		return out;
	}

	private static String yesNo(boolean b) {
		return Component.translatable(b ? "screen.projecthero.ironman_info.yes" : "screen.projecthero.ironman_info.no").getString();
	}

	// ------------------------------------------------------------------ moves

	/**
	 * Every key: "[R] Flamethrower  hold, 8 damage, 5 energy/s" and the description indented under it, then the Shift move the
	 * same way, and last the H key (v0.18.11): helmet, getting out, taking the suit off, calling it. {@code keys} = the key labels,
	 * R G X Z V C and H.
	 */
	public static List<Component> moves(IronManSuit suit, String[] keys) {
		String[] k = keys == null || keys.length < 6 ? DEFAULT_KEYS : keys;
		List<Component> out = new ArrayList<>();
		IronManComicKit.Kit kit = IronManComicKit.kit(suit.id());
		if (kit == null) {
			return out;
		}
		for (int slot = 1; slot <= kit.keys().size() && slot <= 6; slot++) {
			IronManComicKit.Key key = kit.key(slot);
			if (key == null) {
				continue;
			}
			String label = k[slot - 1];
			// v0.17.7 Mk VII round (user): the Mk VII's C tap does nothing now (hold = overload, Shift + hold = Sentry Mode, below)
			// v0.17.7 (user): the Mk IX's C is hold-only too
			// v0.17.7 (user) the unified kit: the Mk VII's C tap is the Energy Redirect, the Mk IX's the Heat Dump (listed again)
			if (key.tap() != null) {
				move(out, suit, "[" + label + "]", key.tap());
			}
			var aSpec = com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(suit.id());
			if (slot == 1 && aSpec != null) {
				// v0.17.7 (user) the unified kit: hold R = the Charged Repulsor Blast (both palms at once)
				IronManComicKit.Move ch = IronManComicKit.byId(aSpec.chargedId());
				line(out, Component.translatable(P + "move.hold", label).getString(), Component.translatable(ch.nameKey()),
						stats(ch.damage() * 2f, ch.cooldownTicks(), IronManComicKit.energyCost(ch.id()), 0f, false), ch.descKey());
			}
			String heldId = com.projecthero.mod.ironman.ability.era1.EraFourHold.heldMove(suit.id(), slot);
			if (heldId != null) { // v0.18.11 Era IV: G or Z held
				IronManComicKit.Move held = IronManComicKit.byId(heldId);
				line(out, Component.translatable(P + "move.hold_for", label, seconds(com.projecthero.mod.ironman.ability.era1.EraFourHold.holdTicks(suit.id(), slot))).getString(), Component.translatable(held.nameKey()),
						stats(held.damage(), held.cooldownTicks(), IronManComicKit.energyCost(heldId), 0f, false), held.descKey());
			}
			if (key.shift() != null) {
				move(out, suit, "[Shift+" + label + "]", key.shift());
			}
			if (slot == 5 && aSpec != null) {
				// v0.17.7 (user) the unified kit: the wheel's weapons (what V uses), each with its own numbers
				for (String w : aSpec.weapons()) {
					IronManComicKit.Move wm = IronManComicKit.byId(w);
					line(out, Component.translatable(P + "move.wheel_weapon", label).getString(), Component.translatable(wm.nameKey()),
							stats(wm.damage(), wm.cooldownTicks(), IronManComicKit.energyCost(w), IronManComicKit.energyPerSecond(w),
									wm.input() == IronManComicKit.Input.HOLD),
							wm.descKey());
				}
			}
			if (slot == 3 && EraOneMk2Moves.SUIT.equals(suit.id())) {
				// v0.17.7 round 2 (user): the Mk II's Shift+X held 2 s = the Jet Skates toggle (1 energy a second, no cooldown)
				IronManComicKit.Move skates = IronManComicKit.byId(EraOneMk2Moves.SKATES_ID);
				line(out, Component.translatable(P + "move.shift_hold_s", label, EraOneMk2Moves.SKATES_HOLD_TICKS / 20).getString(),
						Component.translatable("hud.projecthero.ironman.comic." + EraOneMk2Moves.SKATES_ID),
						stats(0f, 0, 0f, skates == null ? 0f : IronManComicKit.energyPerSecond(skates.id()), false),
						"projecthero.guide.iron_man.comic." + EraOneMk2Moves.SKATES_ID);
			}
			if (slot == 6) {
				IronManComicKit.Move sneakC = com.projecthero.mod.ironman.ability.IronManSneakC.move(suit.id()); // v0.18.11 (user)
				if (sneakC != null) {
					move(out, suit, "[Shift+" + label + "]", sneakC);
				}
				// the C key's extras: the hold moves
				if ("mark_1".equals(suit.id())) {
					// v0.17.7 (user): the Mk I's C held 1 s = Reactor Overload (its own cooldown / energy, EraOneMk1Moves)
					line(out, Component.translatable(P + "move.hold", label).getString(),
							Component.translatable("hud.projecthero.ironman.comic." + EraOneMk1Moves.OVERLOAD_ID),
							stats(0f, EraOneMk1Moves.OVERLOAD_COOLDOWN_TICKS, EraOneMk1Moves.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + EraOneMk1Moves.OVERLOAD_ID);
				} else if (EraOneMk2Moves.SUIT.equals(suit.id())) {
					// v0.17.7 (user): the Mk II's C held 1 s = the same Reactor Overload (its own cooldown / energy, EraOneMk2Moves)
					line(out, Component.translatable(P + "move.hold", label).getString(),
							Component.translatable("hud.projecthero.ironman.comic." + EraOneMk2Moves.OVERLOAD_ID),
							stats(0f, EraOneMk2Moves.OVERLOAD_COOLDOWN_TICKS, EraOneMk2Moves.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + EraOneMk2Moves.OVERLOAD_ID);
				} else if (EraOneMk3Moves.SUIT.equals(suit.id())) {
					// v0.17.7 (user): the Mk III's C held 1 s = the same Reactor Overload (its own cooldown / energy, EraOneMk3Moves)
					line(out, Component.translatable(P + "move.hold", label).getString(),
							Component.translatable("hud.projecthero.ironman.comic." + EraOneMk3Moves.OVERLOAD_ID),
							stats(0f, EraOneMk3Moves.OVERLOAD_COOLDOWN_TICKS, EraOneMk3Moves.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + EraOneMk3Moves.OVERLOAD_ID);
				} else if (EraOneMk4Moves.SUIT.equals(suit.id())) {
					// v0.17.7 (user): the Mk IV's C held 1 s = the same Reactor Overload (its own cooldown / energy, EraOneMk4Moves)
					line(out, Component.translatable(P + "move.hold", label).getString(),
							Component.translatable("hud.projecthero.ironman.comic." + EraOneMk4Moves.OVERLOAD_ID),
							stats(0f, EraOneMk4Moves.OVERLOAD_COOLDOWN_TICKS, EraOneMk4Moves.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + EraOneMk4Moves.OVERLOAD_ID);
				} else if (com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SUIT.equals(suit.id())) {
					// v0.17.7 (user): the Mk V's C held 1 s = the same Reactor Overload (its own cooldown / energy, EraOneMk5Moves)
					line(out, Component.translatable(P + "move.hold", label).getString(),
							Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.OVERLOAD_ID),
							stats(0f, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.OVERLOAD_COOLDOWN_TICKS,
									com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.OVERLOAD_ID);
				} else if (EraOneMk7Moves.SUIT.equals(suit.id())) {
					// v0.17.7 (user): the Mk VII's C held 1 s = Reactor Overload (its own cooldown / energy)
					line(out, Component.translatable(P + "move.hold", label).getString(),
							Component.translatable("hud.projecthero.ironman.comic." + EraOneMk7Moves.OVERLOAD_ID),
							stats(0f, EraOneMk7Moves.OVERLOAD_COOLDOWN_TICKS, EraOneMk7Moves.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + EraOneMk7Moves.OVERLOAD_ID);
				} else if (EraTwoMk6Moves.SUIT.equals(suit.id())) {
					// v0.17.7 (user): the Mk VI's C held 1 s = the same Reactor Overload (its own cooldown / energy, EraTwoMk6Moves)
					line(out, Component.translatable(P + "move.hold", label).getString(),
							Component.translatable("hud.projecthero.ironman.comic." + EraTwoMk6Moves.OVERLOAD_ID),
							stats(0f, EraTwoMk6Moves.OVERLOAD_COOLDOWN_TICKS, EraTwoMk6Moves.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + EraTwoMk6Moves.OVERLOAD_ID);
				} else if (EraTwoMk8Moves.SUIT.equals(suit.id())) {
					// v0.17.7 (user): the Mk VIII's C held 1 s = the same Reactor Overload (its own cooldown / energy, EraTwoMk8Moves)
					line(out, Component.translatable(P + "move.hold", label).getString(),
							Component.translatable("hud.projecthero.ironman.comic." + EraTwoMk8Moves.OVERLOAD_ID),
							stats(0f, EraTwoMk8Moves.OVERLOAD_COOLDOWN_TICKS, EraTwoMk8Moves.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + EraTwoMk8Moves.OVERLOAD_ID);
				} else if (com.projecthero.mod.ironman.suit.EraThree.is(suit.id()) || com.projecthero.mod.ironman.suit.EraFour.is(suit.id())) {
					// v0.18.11 Era III: C held 1 s = Reactor Overload
					String overload = com.projecthero.mod.ironman.ability.era1.EraThreeCommon.overloadId(suit.id());
					line(out, Component.translatable(P + "move.hold", label).getString(), Component.translatable("hud.projecthero.ironman.comic." + overload),
							stats(0f, com.projecthero.mod.ironman.ability.era1.EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraThreeCommon.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + overload);
				} else if (EraTwoMk9Moves.SUIT.equals(suit.id())) {
					// v0.17.7 (user): the Mk IX's C held 1 s = the same Reactor Overload (its own cooldown / energy, EraTwoMk9Moves)
					line(out, Component.translatable(P + "move.hold", label).getString(),
							Component.translatable("hud.projecthero.ironman.comic." + EraTwoMk9Moves.OVERLOAD_ID),
							stats(0f, EraTwoMk9Moves.OVERLOAD_COOLDOWN_TICKS, EraTwoMk9Moves.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + EraTwoMk9Moves.OVERLOAD_ID);
				} else if (com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.SUIT.equals(suit.id())) {
					// v0.17.7 (user-approved): the Hulkbuster's C held 1 s = the shared Reactor Overload
					line(out, Component.translatable(P + "move.hold", label).getString(),
							Component.translatable("hud.projecthero.ironman.comic." + com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.OVERLOAD_ID),
							stats(0f, com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.OVERLOAD_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.OVERLOAD_ENERGY, 0f, false),
							"projecthero.guide.iron_man.comic." + com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.OVERLOAD_ID);
				}
			}
			out.add(Component.empty());
		}
		hKey(out, suit, k.length > 6 ? k[6] : DEFAULT_KEYS[6], k.length > 2 ? k[2] : DEFAULT_KEYS[2]);
		if (!out.isEmpty() && out.get(out.size() - 1).getString().isEmpty()) {
			out.remove(out.size() - 1);
		}
		return out;
	}

	private static void move(List<Component> out, IronManSuit suit, String key, IronManComicKit.Move m) {
		line(out, key, Component.translatable(m.nameKey()), moveStats(suit, m), m.descKey());
	}

	private static void line(List<Component> out, String key, Component name, String stats, String descKey) {
		MutableComponent head = Component.literal(" " + key + " ").withStyle(ChatFormatting.AQUA)
				.append(name.copy().withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
		if (!stats.isEmpty()) {
			head.append(Component.literal("  " + stats).withStyle(ChatFormatting.YELLOW));
		}
		out.add(head);
		out.add(Component.literal("      ").append(Component.translatable(descKey).withStyle(ChatFormatting.GRAY)));
	}

	/** "hold, 36 damage, 8s cooldown, 20 energy" -- straight from the kit (and the few numbers the move code keeps itself). */
	public static String moveStats(IronManSuit suit, IronManComicKit.Move m) {
		int cd = m.cooldownTicks();
		float cost = IronManComicKit.energyCost(m.id());
		float[] era3 = com.projecthero.mod.ironman.ability.era1.EraThreeCommon.cMove(m.id());
		if (era3 != null) { // v0.18.11: an Era III C tap keeps its own cooldown / energy
			cd = (int) era3[0];
			cost = era3[1];
		}
		switch (m.id()) {
			case com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.BLINK_ID -> cd = com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.BLINK_CHARGE_TICKS; // v0.18.11: a charge
			case EraTwoMk6Moves.RAM_ID -> { // v0.17.7 (user): the Mk VI's C tap keeps its own cooldown / energy
				cd = EraTwoMk6Moves.TURBO_RAM_COOLDOWN_TICKS;
				cost = EraTwoMk6Moves.TURBO_RAM_ENERGY;
			}
			case EraOneMk7Moves.SENTRY_ID -> { // v0.17.7 (user): the Mk VII's C tap (Sentry Mode) is free, no cooldown
				cd = 0;
				cost = 0f;
			}
			case EraTwoMk8Moves.ZERO_G_ID -> { // v0.17.7 (user): the Mk VIII's C tap keeps its own cooldown / energy
				cd = EraTwoMk8Moves.ZERO_G_COOLDOWN_TICKS;
				cost = EraTwoMk8Moves.ZERO_G_ENERGY;
			}
			case EraTwoMk8Moves.WEAPON_ID -> { // v0.17.7 (user): the Mk VIII's Z -- the wheel pick's numbers are listed under it
				return Component.translatable(P + "move.e2mk8_weapon_stats").getString();
			}
			case EraTwoMk8Moves.UNIBEAM_ID -> { // v0.17.7 (user): a damage tick every 0.5 s, up to 5 s, x1.5 in sunlight; cooldown from the release
				return stats(m.damage(), cd, cost, IronManComicKit.energyPerSecond(m.id()), true) + ", "
						+ Component.translatable(P + "move.e2mk8_beam", fmt(EraTwoMk8Moves.UNIBEAM_HIT_EVERY / 20.0),
								fmt(EraTwoMk8Moves.unibeamDamage(true))).getString();
			}
			case EraTwoMk8Moves.LANCE_ID -> { // v0.17.7 (user): 10 a damage tick, 15 in sunlight
				return stats(m.damage(), cd, cost, IronManComicKit.energyPerSecond(m.id()), true) + ", "
						+ Component.translatable(P + "move.e2mk8_beam", fmt(EraTwoMk8Moves.LANCE_HIT_EVERY / 20.0),
								fmt(EraTwoMk8Moves.lanceDamage(true))).getString();
			}
			case EraTwoMk8Moves.SUPERNOVA_ID -> { // v0.17.7 (user): ULTIMATE -- a 1.5 s charge, 12 blocks, x1.5 in sunlight
				return stats(m.damage(), cd, cost, 0f, true) + ", " + Component.translatable(P + "move.e2mk8_supernova",
						fmt(EraTwoMk8Moves.SUPERNOVA_CHARGE_TICKS / 20.0), fmt(EraTwoMk8Moves.SUPERNOVA_RADIUS),
						fmt(EraTwoMk8Moves.supernovaDamage(true))).getString();
			}
			// v0.17.7 (user) Mk IX Inferno: the stream's damage tick + Heat, the Nova's half-bar rule and scaling, the Heat Dump's scaling
			case EraTwoMk9Moves.STREAM_ID -> {
				return stats(m.damage(), cd, cost, IronManComicKit.energyPerSecond(m.id()), true) + ", "
						+ Component.translatable(P + "move.e2mk9_stream", fmt(EraTwoMk9Moves.STREAM_HIT_EVERY / 20.0),
								fmt(EraTwoMk9Moves.STREAM_HEAT_PER_SECOND)).getString();
			}
			case EraTwoMk9Moves.NOVA_ID -> {
				return stats(0f, cd, cost, 0f, false) + ", " + Component.translatable(P + "move.e2mk9_nova", fmt(EraTwoMk9Moves.NOVA_MIN_HEAT),
						fmt(EraTwoMk9Moves.novaDamage(EraTwoMk9Moves.NOVA_MIN_HEAT, false)), fmt(EraTwoMk9Moves.novaDamage(EraTwoMk9Moves.HEAT_MAX, false)),
						fmt(EraTwoMk9Moves.novaDamage(EraTwoMk9Moves.HEAT_MAX, true)), fmt(EraTwoMk9Moves.NOVA_RADIUS)).getString();
			}
			case EraTwoMk9Moves.DUMP_ID -> {
				return stats(0f, cd, cost, 0f, false) + ", " + Component.translatable(P + "move.e2mk9_dump", fmt(EraTwoMk9Moves.DUMP_BASE_DAMAGE),
						fmt(EraTwoMk9Moves.dumpDamage(EraTwoMk9Moves.HEAT_MAX))).getString();
			}
			case EraTwoMk8Moves.DIVE_ID -> { // v0.17.7 (user): 15 + 1.5 a block, max 60
				return stats(m.damage(), cd, cost, 0f, false) + ", " + Component.translatable(P + "move.e2mk8_dive",
						fmt(EraTwoMk8Moves.DIVE_PER_BLOCK), fmt(EraTwoMk8Moves.DIVE_MAX_DAMAGE)).getString();
			}
			case com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.C_ID -> { // v0.17.7 (user-approved): the Hulkbuster's C tap is the Mega-Beam (its own cooldown / energy)
				return stats(com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.BEAM_DAMAGE, com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.BEAM_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.BEAM_ENERGY, 0f, false) + ", "
						+ Component.translatable(P + "move.hbm_beam", fmt(com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.BEAM_PULSE / 20.0),
								fmt((com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.BEAM_END - com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.BEAM_START) / 20.0),
								fmt(com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.BEAM_DAMAGE * ((com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.BEAM_END - com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.BEAM_START) / com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.BEAM_PULSE))).getString();
			}
			case com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.COMBO_ID -> { // jab, jab, hammer
				return stats(com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.JAB_DAMAGE, 0, cost, 0f, false) + ", " + Component.translatable(P + "move.hbm_hammer",
						fmt(com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.HAMMER_DAMAGE)).getString();
			}
			case com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.GRAB_ID -> { // the seize, then the pound / throw numbers
				return stats(0f, com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.GRAB_COOLDOWN_TICKS, cost, 0f, false) + ", " + Component.translatable(P + "move.hbm_grab",
						fmt(com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.POUND_DAMAGE), fmt(com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.THROW_DAMAGE), fmt(com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.THROW_IMPACT_DAMAGE)).getString();
			}
			case com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.MISSILES_ID -> { // per missile, and the total
				return stats(m.damage(), cd, cost, 0f, false) + " " + Component.translatable(P + "move.hbm_missiles",
						fmt(com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.MISSILE_DAMAGE * com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.MISSILE_COUNT)).getString();
			}
			case com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves.UPLINK_ID -> { // a pod charge, no energy
				return stats(0f, cd, 0f, 0f, false) + ", " + Component.translatable(P + "move.hbm_uplink",
						com.projecthero.mod.ironman.HulkbusterParts.POD_CHARGES_MAX,
						fmt(com.projecthero.mod.ironman.HulkbusterParts.POD_REGEN_TICKS / 20.0)).getString();
			}
			case "e1mk1_smoke_screen" -> { // v0.17.7 (user): the Mk I's C tap keeps its own cooldown / energy
				cd = EraOneMk1Moves.SMOKE_COOLDOWN_TICKS;
				cost = EraOneMk1Moves.SMOKE_ENERGY;
			}
			case EraOneMk2Moves.POUND_ID -> { // v0.17.7 (user): the Mk II's C tap keeps its own cooldown / energy
				cd = EraOneMk2Moves.POUND_COOLDOWN_TICKS;
				cost = EraOneMk2Moves.POUND_ENERGY;
			}
			case EraOneMk2Moves.BOOT_JETS_ID -> { // v0.17.7 round 2 (user): the Mk II's X keeps its own cooldown / energy (the re-boost)
				cd = EraOneMk2Moves.BOOT_JETS_COOLDOWN_TICKS;
				cost = EraOneMk2Moves.BOOT_JETS_ENERGY;
			}
			case EraOneMk2Moves.SWING_ID -> { // v0.17.7 round 2 (user): the Mk II's Shift+X tap keeps its own cooldown / energy
				cd = EraOneMk2Moves.SWING_COOLDOWN_TICKS;
				cost = EraOneMk2Moves.SWING_ENERGY;
			}
			case EraOneMk3Moves.RAM_ID -> { // v0.17.7 (user): the Mk III's C tap keeps its own cooldown / energy
				cd = EraOneMk3Moves.TURBO_RAM_COOLDOWN_TICKS;
				cost = EraOneMk3Moves.TURBO_RAM_ENERGY;
			}
			case EraOneMk4Moves.SONAR_ID -> { // v0.17.7 (user): the Mk IV's C tap keeps its own cooldown / energy
				cd = EraOneMk4Moves.SONAR_COOLDOWN_TICKS;
				cost = EraOneMk4Moves.SONAR_ENERGY;
			}
			case EraOneMk4Moves.TRACTOR_ID, EraOneMk3Moves.TRACTOR_ID -> cd = EraOneMk4Moves.TRACTOR_COOLDOWN_TICKS; // v0.17.7 (user): from when it lets go
			case EraOneMk4Moves.HARPOON_ID -> cd = EraOneMk4Moves.HARPOON_COOLDOWN_TICKS; // v0.17.7 round 2 (user): from when it is back
			case com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SMOKE_ID -> { // v0.17.7 (user): the Mk V's C tap keeps its own
				cd = com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SMOKE_COOLDOWN_TICKS;
				cost = com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SMOKE_ENERGY;
			}
			default -> {
			}
		}
		String s = stats(m.damage(), cd, cost, IronManComicKit.energyPerSecond(m.id()),
				m.input() == IronManComicKit.Input.HOLD && !TAP_LIKE_HOLDS.contains(m.id())
						&& !m.id().matches("im([236789]|1[1-9]|20)_(repulsor|wheel)")); // v0.17.7 unified kit: tap R / Shift+V read as taps
		// v0.17.7 (user) Mk VI: the no-cooldown weapons' fire-rate floor, the charge, the pierce
		// (v0.17.7 Mk VI round: the Mk VI Repulsor has a real 0.3 s cooldown now, shown with the stats)
		if (EraTwoMk6Moves.UNIBEAM_ID.equals(m.id())) { // v0.17.7 Mk VI round (user): overheats after 6 s, 5 s lockout
			s += ", " + Component.translatable(P + "move.overheat", fmt(EraTwoMk6Moves.UNIBEAM_MAX_HOLD_TICKS / 20.0),
					fmt(EraTwoMk6Moves.UNIBEAM_LOCKOUT_TICKS / 20.0)).getString();
		}
		if (EraTwoMk6Moves.ROLL_ID.equals(m.id())) { // v0.17.7 Mk VI round: the Repulsor Vault's burst
			s += ", " + Component.translatable(P + "move.vault_burst", fmt(EraTwoMk6Moves.VAULT_BURST_DAMAGE), fmt(EraTwoMk6Moves.VAULT_BURST_RADIUS))
					.getString();
		}
		if (EraTwoMk6Moves.ROCKETS_ID.equals(m.id())) {
			s += ", " + Component.translatable(P + "move.rate", fmt(20.0 / EraTwoMk6Moves.ROCKETS_MIN_INTERVAL_TICKS)).getString();
		}
		if (EraTwoMk6Moves.CHARGED_ID.equals(m.id())) {
			s += ", " + Component.translatable(P + "move.charge_pierce", fmt(EraTwoMk6Moves.CHARGE_TICKS / 20.0), EraTwoMk6Moves.CHARGED_PIERCE)
					.getString();
			// v0.17.7 Mk VI round (user): two hits of 14
			s += ", " + Component.translatable(P + "move.two_hits", fmt(EraTwoMk6Moves.CHARGED_DAMAGE / EraTwoMk6Moves.CHARGED_HITS)).getString();
		}
		if (EraOneMk7Moves.PULSE_ID.equals(m.id())) { // v0.17.7 Mk VII round (user): homing, range 50
			s += ", " + Component.translatable(P + "move.pulse_homing", fmt(EraOneMk7Moves.PULSE_MAX_RANGE)).getString();
		}
		if (EraOneMk3Moves.BARRAGE_ID.equals(m.id())) { // v0.17.7 (user): 7 a shot, 10 shots
			s += ", " + Component.translatable(P + "move.shots", EraOneMk3Moves.BARRAGE_SHOTS).getString();
		}
		if ("e1mk2_charged_repulsor".equals(m.id())) { // v0.17.7 (user): two hits of 12
			s += ", " + Component.translatable(P + "move.two_hits", fmt(EraOneMk2Moves.CHARGED_DAMAGE / EraOneMk2Moves.CHARGED_HITS)).getString();
		}
		if ("mk2_repulsor".equals(m.id())) {
			s += ", " + Component.translatable(P + "move.charged", fmt(suit.chargedRepulsorDamage())).getString();
		}
		if (EraOneMk4Moves.isTractor(m.id())) { // v0.17.7 (user): a toggle, 30 blocks, scroll for 2-30
			s += ", " + Component.translatable(P + "move.tractor", fmt(EraOneMk4Moves.TRACTOR_RANGE), fmt(EraOneMk4Moves.TRACTOR_MIN_DISTANCE),
					fmt(EraOneMk4Moves.TRACTOR_MAX_DISTANCE)).getString();
		}
		if (EraOneMk3Moves.OIL_ID.equals(m.id())) { // v0.17.7 round 3 (user): the Mk III's spray runs on its oil reserve
			s += ", " + Component.translatable(P + "move.oil", fmt(EraOneMk3Moves.OIL_DRAIN_PER_SECOND), fmt(EraOneMk3Moves.OIL_MAX),
					fmt(EraOneMk3Moves.OIL_RECHARGE_PER_SECOND)).getString();
		}
		return s;
	}

	private static String stats(float damage, int cooldownTicks, float energy, float energyPerSecond, boolean hold) {
		List<String> parts = new ArrayList<>();
		if (hold) {
			parts.add(Component.translatable(P + "move.hold_tag").getString());
		}
		if (damage > 0f) {
			parts.add(Component.translatable(P + "move.damage", fmt(damage)).getString());
		}
		parts.add(cooldownTicks > 0 ? Component.translatable(P + "move.cooldown", fmt(cooldownTicks / 20.0)).getString()
				: Component.translatable(P + "move.no_cooldown").getString());
		if (energy > 0f) {
			parts.add(Component.translatable(P + "move.energy", fmt(energy)).getString());
		}
		if (energyPerSecond > 0f) {
			parts.add(Component.translatable(P + "move.energy_per_second", fmt(energyPerSecond)).getString());
		}
		if (energy <= 0f && energyPerSecond <= 0f) {
			parts.add(Component.translatable(P + "move.no_energy").getString());
		}
		return String.join(", ", parts);
	}

	// ------------------------------------------------------------------ passives

	/** One bullet per passive: the shared rules with this suit's numbers, then its own specials. */
	public static List<Component> passives(IronManSuit suit) {
		List<Component> out = new ArrayList<>();
		// v0.17.7 (user, one armour system): every suit -- its plate + Resistance, the suit loses the full hit (v0.18.11); the
		// Hulkbuster's shield takes the hits itself
		int[] at = IronManComicText.armourTotals(suit);
		if (com.projecthero.mod.ironman.suit.EraFour.nano(suit.id())) { // v0.18.11: nanites instead of integrity
			com.projecthero.mod.ironman.suit.EraFour.Def d = com.projecthero.mod.ironman.suit.EraFour.def(suit.id());
			out.add(bullet(Component.translatable(P + "passive.nanites", fmt(d.nanites()))));
			out.add(bullet(Component.translatable(P + "passive.stops", at[0], at[1], IronManComicText.roman(suit.resistanceAmplifier() + 1),
					com.projecthero.mod.ironman.suit.SuitDefence.percent(suit.resistanceAmplifier() + 1), fmt(d.stoppedPerNanite()))));
		} else if (suit.mirrorsDamage()) {
			out.add(bullet(Component.translatable(P + "passive.mirror", at[0], at[1],
					IronManComicText.roman(suit.resistanceAmplifier() + 1), com.projecthero.mod.ironman.suit.SuitDefence.percent(suit.resistanceAmplifier() + 1))));
			out.add(bullet(Component.translatable(P + "passive.integrity", fmt(suit.maxIntegrity()))));
		} else {
			out.add(bullet(Component.translatable(P + "passive.shield", at[0], at[1], fmt(suit.maxIntegrity()))));
		}
		if (suit.hasReactor()) {
			out.add(bullet(Component.translatable(P + "passive.reactor", fmt(suit.energyCapacity()), fmt(suit.energyRegenPerSecond()), com.projecthero.mod.ironman.IronManEnergy.PLATFORM_CHARGE_SECONDS / 60)));
		}
		if (suit.manualFlight()) {
			out.add(bullet(suit.sprintFlight() && suit.flightSprintBps() > suit.flightNormalBps()
					? Component.translatable(P + "passive.flight", fmt(suit.flightNormalBps()), fmt(suit.flightSprintBps()))
					: Component.translatable(P + "passive.flight_hover", fmt(suit.flightNormalBps()))));
			if (suit.sprintFlight() && com.projecthero.mod.flight.FlightSpeeds.ironMan(suit.id()) != null) { // v0.17.7 (user)
				out.add(bullet(Component.translatable(P + (EraTwoMk8Moves.SUIT.equals(suit.id()) ? "passive.e2mk8_escape" : "passive.sprint_boost"),
						fmt(com.projecthero.mod.flight.FlightSpeeds.ironMan(suit.id()).boost))));
			}
		} else {
			out.add(bullet(Component.translatable(P + "passive.no_flight")));
		}
		out.add(bullet(Component.translatable(P + "passive.armour")));
		out.add(bullet(Component.translatable(P + "passive.strength", fmt(suit.strengthBonus()), fmt(suit.strengthBonus()),
				roman(IronManPassives.hasteAmplifier(suit) + 1))));
		if (suit.eraOne()) {
			out.add(bullet(Component.translatable(P + "passive.repair_gantry")));
		} else if (com.projecthero.mod.ironman.suit.EraFour.nano(suit.id())) {
			out.add(bullet(Component.translatable(P + "passive.regrow", Math.round(com.projecthero.mod.ironman.nanite.Nanites.REGROW_SECONDS / 60f))));
		} else if (suit.selfRepairPerSecond() > 0f) {
			out.add(bullet(Component.translatable(P + "passive.repair_self", fmt(suit.selfRepairPerSecond()))));
		} else {
			out.add(bullet(Component.translatable(P + "passive.repair_platform")));
		}
		if (suit.waterBreathing()) {
			out.add(bullet(Component.translatable(P + "passive.water_breathing")));
		} else if (suit.airTankSeconds() > 0) {
			out.add(bullet(Component.translatable(P + "passive.air_tank", suit.airTankSeconds())));
		} else {
			out.add(bullet(Component.translatable(P + "passive.no_air")));
		}
		if (suit.helmetNightVision()) {
			out.add(bullet(Component.translatable(P + "passive.night_vision")));
		}
		if (suit.autoFeed()) {
			out.add(bullet(Component.translatable(P + "passive.auto_feed")));
		}
		if (IronManTargeting.hasTargeting(suit)) {
			out.add(bullet(Component.translatable(P + "passive.targeting")));
		}
		out.add(bullet(Component.translatable(P + ("mark_1".equals(suit.id()) ? "passive.system" : "passive.jarvis"))));
		out.add(bullet(Component.translatable(P + suit.id() + ".passive")));
		return out;
	}

	/** v0.18.11 (user): everything on H in this suit ({@code IronManHKey} has the rules). */
	private static void hKey(List<Component> out, IronManSuit suit, String h, String x) {
		String id = suit.id();
		String free = Component.translatable(P + "move.free").getString();
		String hold = Component.translatable(P + "move.hold_for", h, seconds(IronManHKey.holdTicks(id, false))).getString();
		line(out, "[" + h + "]", Component.translatable(P + "move.h_helmet"), "",
				P + (com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.SUIT.equals(id) ? "move.h_helmet_sealed.desc" : "move.h_helmet.desc"));
		if (com.projecthero.mod.ironman.suit.EraFour.nano(id)) { // v0.18.11: back into the chest unit, and out of it
			line(out, hold, Component.translatable(P + "move.era4_unit"), free, P + "move.era4_unit.desc");
			line(out, Component.translatable(P + "move.unsuited", h).getString(), Component.translatable(P + "move.era4_grow"), free, P + "move.era4_grow.desc");
			return;
		}
		if (com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.ownsShiftC(id)) {
			line(out, hold, Component.translatable(P + "move.mk5_suitcase"), "", P + "move.mk5_suitcase.desc");
			line(out, hold, Component.translatable(P + "move.mk5_cloak"), Component.translatable(P + "move.mk5_cloak.breaks",
					(int) com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.BREAK_DAMAGE).getString(), P + "move.mk5_cloak.desc");
		} else if (EraTwoMk6Moves.ownsShiftC(id)) {
			line(out, hold, Component.translatable(P + "move.mk5_suitcase"), "", P + "move.e2mk6_suitcase.desc");
			line(out, hold, Component.translatable(P + "move.sentry_mode"), free, P + "move.e2mk6_sentry.desc");
		} else if (com.projecthero.mod.ironman.ability.era1.EraOneAttache.folds(id)) {
			line(out, hold, Component.translatable(P + "move.attache"), "", P + "move.attache.desc");
		} else if (suit.eraOne()) {
			line(out, hold, Component.translatable(P + "move.eject"), "", P + "move."
					+ (com.projecthero.mod.ironman.ability.era1.EraOneEject.domed(id) ? "eject_stand_dome"
							: com.projecthero.mod.ironman.ability.era1.EraOneEject.standsAfterEject(id) ? "eject_stand" : "eject") + ".desc");
		} else if (com.projecthero.mod.ironman.HulkbusterParts.SUIT_ID.equals(id)) {
			line(out, hold, Component.translatable(P + "move.hbm_exit"), free, P + "move.hbm_sentry.desc");
		} else {
			line(out, hold, Component.translatable(P + "move.sentry_mode"), free, P + "move." + (EraOneMk7Moves.SUIT.equals(id) ? "e2mk7"
					: EraTwoMk8Moves.SUIT.equals(id) ? "e2mk8" : EraTwoMk9Moves.SUIT.equals(id) ? "mk9" : id) + "_sentry.desc");
			if (com.projecthero.mod.ironman.ability.era1.EraThreeWraith.SUIT.equals(id)) { // v0.18.11 (user): hold H is a choice, X the standing one's cloak
				line(out, hold, Component.translatable(P + "move.mk5_cloak"), Component.translatable(P + "move.mk5_cloak.breaks",
						(int) com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.BREAK_DAMAGE).getString(), P + "move.mk12_cloak.desc");
				line(out, hold, Component.translatable(P + "move.mk12_nanotech"), free, P + "move.mk12_nanotech.desc");
				line(out, Component.translatable(P + "move.unsuited", x).getString(), Component.translatable(P + "move.mk12_sentry_x"), free,
						P + "move.mk12_sentry_x.desc");
			}
		}
		if (com.projecthero.mod.ironman.entity.SentrySend.kind(id)) {
			line(out, Component.translatable(P + "move.shift_hold_s", h, seconds(IronManHKey.holdTicks(id, true))).getString(),
					Component.translatable(P + "move.send"), free, P + "move.send.desc");
		}
		String unsuited = Component.translatable(P + "move.unsuited", h).getString();
		if (com.projecthero.mod.ironman.suit.EraThree.standing(id)) {
			line(out, unsuited, Component.translatable(P + "move.era3_call"), Component.translatable(P + "move.era3_call_cost").getString(),
					P + "move.era3_call.desc");
		} else if (EraOneMk7Moves.ownsShiftC(id) && !com.projecthero.mod.ironman.HulkbusterParts.SUIT_ID.equals(id) || EraTwoMk6Moves.ownsShiftC(id)) {
			line(out, unsuited, Component.translatable(P + "move.e2mk7_sentry_modes"), free, P + "move.e2mk7_sentry_modes.desc");
		}
	}

	private static String seconds(int ticks) {
		return ticks % 20 == 0 ? String.valueOf(ticks / 20) : String.format(java.util.Locale.ROOT, "%.1f", ticks / 20f);
	}

	// ------------------------------------------------------------------ HUD

	/** What the helmet HUD shows in this suit. */
	public static List<Component> hud(IronManSuit suit) {
		List<Component> out = new ArrayList<>();
		out.add(bullet(Component.translatable(P + (com.projecthero.mod.ironman.suit.EraFour.nano(suit.id()) ? "hud.nanites" : "hud.integrity"))));
		if (suit.hasReactor()) {
			out.add(bullet(Component.translatable(P + "hud.reactor")));
		}
		if (!com.projecthero.mod.ironman.HulkbusterHealth.has(suit.id())) {
			out.add(bullet(Component.translatable(P + "hud.parts")));
		}
		if (!"mark_1".equals(suit.id())) {
			out.add(bullet(Component.translatable(P + "hud.corner")));
		}
		out.add(bullet(Component.translatable(P + "hud.keys")));
		if (!"mark_1".equals(suit.id())) {
			out.add(bullet(Component.translatable(P + "hud.scanner")));
		}
		out.add(bullet(Component.translatable(P + "hud.targeting"))); // v0.18.12
		out.add(bullet(Component.translatable(P + "hud.h_hold"))); // v0.18.11: the fill bar of every H hold
		if (HUD_EXTRA.contains(suit.id())) {
			out.add(bullet(Component.translatable(P + suit.id() + ".hud")));
		}
		out.add(bullet(Component.translatable(P + "hud.faceplate")));
		return out;
	}

	// ------------------------------------------------------------------ no suit on

	/**
	 * Tony Stark with no suit on (the I page, before the Iron Man chapter): how to get and wear a suit, then every suit in order
	 * with its era and how you get it.
	 */
	public static List<Component> unsuited() {
		List<Component> out = new ArrayList<>();
		out.add(Component.translatable(P + "unsuited.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		para(out, P + "unsuited.body");
		para(out, P + "unsuited.wear");
		out.add(Component.empty());
		out.add(Component.translatable(P + "unsuited.suits").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		boolean era2 = false;
		out.add(Component.translatable(P + "era.era1").withStyle(ChatFormatting.DARK_AQUA));
		for (IronManSuit s : progression()) {
			if (!s.eraOne() && !era2) {
				era2 = true;
				out.add(Component.translatable(P + "era.era2").withStyle(ChatFormatting.DARK_AQUA));
			}
			out.add(Component.literal("  ").append(fullName(s).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
					.append(Component.literal(" -- ").withStyle(ChatFormatting.DARK_GRAY))
					.append(Component.translatable(P + s.id() + ".obtain").withStyle(ChatFormatting.GRAY)));
		}
		out.add(Component.empty());
		para(out, P + "unsuited.more");
		return out;
	}
}
