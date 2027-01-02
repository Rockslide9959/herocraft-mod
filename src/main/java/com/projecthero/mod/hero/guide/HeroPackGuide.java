package com.projecthero.mod.hero.guide;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.hero.Ability;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.Power;
import com.projecthero.mod.hero.PowerCategory;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.hero.power.PowerCombos;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * The data-driven content of the {@code HeroPack Guide}. Chapters are built once from {@link Powers}
 * and the shared translation keys, so the in-game guide and {@code docs/HEROPACK_CONTENT_REFERENCE.md}
 * are drawn from the same source and cannot drift far apart. Pure data -- the rendering screen lives
 * in the client source set.
 *
 * <p>{@link #chapters()} is the flat list of pages (stable order). {@link #index()} is a separate
 * table-of-contents view over that list: section headings, category sub-headings and indented,
 * clickable chapter links, so the navigation reads like a document outline rather than one long list.
 */
public final class HeroPackGuide {
	public record Chapter(Component title, List<Component> lines) {
	}

	/**
	 * One row of the navigation outline.
	 *
	 * @param label        display text (headings carry their own bold/colour style)
	 * @param depth        indentation level: 0 = section, 1 = category / top-level link, 2 = power link
	 * @param chapterIndex index into {@link #chapters()} this row opens, or {@code -1} for a
	 *                     non-clickable heading / spacer
	 */
	public record IndexEntry(Component label, int depth, int chapterIndex) {
		public boolean isHeading() {
			return chapterIndex < 0;
		}
	}

	private static volatile List<Chapter> chapters;
	private static List<IndexEntry> index;

	private HeroPackGuide() {
	}

	public static List<Chapter> chapters() {
		List<Chapter> c = chapters;
		if (c == null) {
			synchronized (HeroPackGuide.class) { // v0.17.5: built once, even if two threads open it at the same moment
				c = chapters;
				if (c == null) {
					c = build();
					chapters = c;
				}
			}
		}
		return c;
	}

	/**
	 * v0.17.5 (Guidebook crash fixes): the chapter at {@code index}, or a one-line "This page couldn't be shown" chapter when the
	 * index is out of range -- the screen reads chapters only through here, so a stale index can never crash the game.
	 */
	public static Chapter chapterAt(int index) {
		List<Chapter> all = chapters();
		if (index >= 0 && index < all.size()) {
			Chapter ch = all.get(index);
			if (ch != null) {
				return ch;
			}
		}
		return new Chapter(Component.translatableWithFallback("projecthero.guide.ui.page_error.title", "Missing page"), List.of(pageError()));
	}

	/** v0.17.5: the line shown in place of a page that failed to build or draw. */
	public static Component pageError() {
		return Component.translatableWithFallback("projecthero.guide.ui.page_error", "This page couldn't be shown.").withStyle(ChatFormatting.RED);
	}

	/** v0.17.5: whether {@code index} names a chapter that exists. */
	public static boolean validChapter(int index) {
		return index >= 0 && index < chapters().size();
	}

	private static final java.util.Set<String> REPORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/** v0.17.5: logs a Guidebook failure with its stack trace, once per place + exception type (a page that fails every frame logs once). */
	public static void report(String where, Throwable t) {
		if (REPORTED.add(where + "|" + t.getClass().getName() + "|" + t.getMessage())) {
			com.projecthero.mod.ProjectHeroMod.LOGGER.error("[Guidebook] {} failed; showing a placeholder instead of crashing", where, t);
		}
	}

	public static List<IndexEntry> index() {
		if (index == null) {
			buildCategories();
			index = buildIndex();
		}
		return index;
	}

	// ---- Hero-Tier chapter accessors ----
	// The "Your Power" info screen (I key) shows these for a player who holds the matching Hero-Tier
	// power, exactly as they read in the book, so the two never drift.

	public static Chapter thorChapter() {
		return chapters().get(CH_THOR);
	}

	public static Chapter ironManChapter() {
		return chapters().get(CH_IRON_MAN);
	}

	public static Chapter spiderManChapter() {
		return chapters().get(CH_SPIDER_MAN);
	}

	public static Chapter maxSteelChapter() {
		return chapters().get(CH_MAX_STEEL);
	}

	public static Chapter punisherChapter() {
		return chapters().get(CH_PUNISHER);
	}

	public static Chapter greenLanternChapter() {
		return chapters().get(CH_GREEN_LANTERN);
	}

	public static Chapter wolverineChapter() {
		return chapters().get(CH_WOLVERINE);
	}

	public static Chapter titanShifterChapter() {
		return chapters().get(CH_TITAN_SHIFTER);
	}

	public static Chapter allMightChapter() {
		return chapters().get(CH_ALL_MIGHT);
	}

	/** Moon Knight (v0.13.20). */
	public static Chapter moonKnightChapter() {
		return chapters().get(CH_MOON_KNIGHT);
	}

	/** v0.14.8: the Super Soldier chapter (the P power-info screen). */
	public static Chapter superSoldierChapter() {
		return chapters().get(CH_SUPER_SOLDIER);
	}

	public static Chapter hulkChapter() {
		return chapters().get(CH_HULK);
	}

	/** The Kryptonian (v0.14.8). */
	public static Chapter kryptonianChapter() {
		return chapters().get(CH_KRYPTONIAN);
	}

	/** Nova (v0.15.13). */
	public static Chapter novaChapter() {
		return chapters().get(CH_NOVA);
	}

	/** Blue Beetle (v0.16.5). */
	public static Chapter blueBeetleChapter() {
		return chapters().get(CH_BLUE_BEETLE);
	}

	/** Cyborg (v0.16.5). */
	public static Chapter cyborgChapter() {
		return chapters().get(CH_CYBORG);
	}

	/** Undead (v0.17.3). */
	public static Chapter undeadChapter() {
		return chapters().get(CH_UNDEAD);
	}

	/** Black Panther (v0.17.3). */
	/**
	 * v0.17.3 Saiyan revamp: the Saiyan chapter's control rows {key, ability id}; each shows
	 * {@code projecthero.saiyan.ability.<id>} and its {@code .desc} (the kit's moves and the core's own).
	 */
	public static final String[][] SAIYAN_CONTROLS = { { "Left click", "combo" }, { "R", "rush" }, { "Shift+R", "dragon_throw" }, { "Tap G", "ki_blast" },
			{ "Hold G", "beam" }, { "X while charging G", "instant_kamehameha" }, { "Shift+G", "ki_explosion" }, { "X", "blink" }, { "Hold X", "transmit" },
			{ "Shift+X", "afterimage" }, { "C", "kiai" }, { "Shift+C", "breaker" },
			// v0.18.7 (user-approved): tap Z single-target, hold Z area, Shift+Z teleport, hold G the form beam
			{ "Tap Z Base", "power_pole" }, { "Hold Z Base", "spirit_bomb" }, { "Shift+Z Base", "afterimage_strike" },
			{ "Tap Z Kaioken", "kaioken_raise" }, { "Hold Z Kaioken", "kaioken_burst" }, { "Shift+Z Kaioken", "kaioken_blink_rush" }, { "Hold G Kaioken", "kaioken_kamehameha" }, { "Kaioken", "kaioken_attack" },
			{ "Tap Z SSJ", "meteor_smash" }, { "Hold Z SSJ", "explosive_wave" }, { "Shift+Z SSJ", "instant_transmission_smash" }, { "Hold G SSJ", "super_kamehameha" },
			{ "Tap Z SSJ2", "thunder_knee" }, { "Hold Z SSJ2", "lightning_strike" }, { "Shift+Z SSJ2", "lightning_blink" }, { "Hold G SSJ2", "lightning_kamehameha" },
			{ "Tap Z SSJ3", "dragon_fist" }, { "Hold Z SSJ3", "super_ki_storm" }, { "Shift+Z SSJ3", "meteor_combination" },
			{ "Tap Z SSJ4", "dragon_fist_explosion" }, { "Hold Z SSJ4", "red_ki_eruption" }, { "Shift+Z SSJ4", "primal_blitz" }, { "Hold G SSJ4", "ten_x_kamehameha" },
			{ "Tap Z God", "divine_palm" }, { "Hold Z God", "god_pulse" }, { "Shift+Z God", "god_speed_strike" }, { "Hold G God", "god_kamehameha" },
			{ "Tap Z Blue", "meteor_crash" }, { "Hold Z Blue", "blue_ki_nova" }, { "Shift+Z Blue", "blue_blink_barrage" }, { "Hold G Blue", "blue_kamehameha_surge" },
			{ "Tap Z Blue Kaioken", "blue_kaioken_rush" }, { "Hold Z Blue Kaioken", "kaioken_x20_burst" }, { "Shift+Z Blue Kaioken", "x20_flash_strike" }, { "Hold G Blue Kaioken", "kaioken_x20_kamehameha" },
			{ "Tap Z UI Sign", "silver_palm" }, { "Hold Z UI Sign", "silver_shockwave" }, { "Shift+Z UI Sign", "blitz" }, { "Hold G UI Sign", "silver_kamehameha" },
			{ "Tap Z Mastered UI", "silver_impact" }, { "Hold Z Mastered UI", "blitz_mastered" }, { "Shift+Z Mastered UI", "silver_dragon_flash" },
			{ "Ultra Instinct", "auto_counter" },
			// v0.18.7 Vegeta path ("the Prince's path", picked after Vegeta's trial): what changes; everything else is the same
			{ "Prince: Hold G", "galick_gun" }, { "Prince: X while charging G", "instant_galick_gun" }, { "Tap Z Base (Prince)", "dirty_fireworks" },
			{ "Hold Z Base (Prince)", "final_flash" }, { "Hold G SSJ (Prince)", "super_galick_gun" }, { "Hold G SSJ2 (Prince)", "lightning_galick_gun" },
			{ "Tap Z SSJ3 (Prince)", "big_bang_attack" }, { "Tap Z SSJ4 (Prince)", "primal_big_bang" }, { "Hold G SSJ4 (Prince)", "final_shine_attack" },
			{ "Hold G God (Prince)", "god_galick_gun" }, { "Hold G Blue (Prince)", "blue_galick_surge" },
			{ "Tap Z Blue Evolved", "meteor_crash" }, { "Hold Z Blue Evolved", "blue_ki_nova" }, { "Shift+Z Blue Evolved", "blue_blink_barrage" }, { "Hold G Blue Evolved", "evolved_galick_cannon" },
			{ "Tap Z Ultra Ego", "destruction_strike" }, { "Hold Z Ultra Ego", "ultra_ego_burst" }, { "Shift+Z Ultra Ego", "ego_blitz" }, { "Hold G Ultra Ego", "destruction_galick_gun" },
			{ "Hold V", "charge" }, { "Shift+V", "flare" }, { "2x Space", "flight" }, { "2x Sprint", "boost" },
			{ "N", "look" }, { "H", "next_form" }, { "Hold H", "form_wheel" }, { "Shift+H", "power_down" } };

	/** The Saiyan (v0.17.3). */
	public static Chapter saiyanChapter() {
		return chapters().get(CH_SAIYAN);
	}

	/** v0.18.7: the Saiyan sections about the always-on kit (the I menu's Moves tab); the rest are the Forms tab's. */
	private static final String[] SAIYAN_KIT_SECTIONS = { "getting", "path", "traits", "ki", "power", "hunger", "zenkai", "flight", "landing", "transmission",
			"beacon", "ritual_beacon", "outfits", "potara", "tail" };

	/** v0.18.7: a control row that belongs to a form (Z, Shift+Z, Ultra Instinct's counter), shown on the Forms tab instead. */
	private static boolean saiyanFormRow(String[] row) {
		return row[0].contains("Z") || row[0].startsWith("Hold G ") || row[0].equals("Kaioken") || row[0].startsWith("Ultra Instinct");
	}

	/**
	 * v0.18.7 (user: "In the I menu have 2 different tabs, 1 for the moves and passives and abilities and stuff and 1 for the forms and
	 * the forms moves and stuff"): the Moves tab -- the core, passives, Ki and every key that works in every form.
	 */
	public static Chapter saiyanMovesTab() {
		return chapter("projecthero.guide.saiyan.tab.moves", lines -> {
			lines.add(Component.translatable("projecthero.guide.saiyan.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.saiyan.body");
			blank(lines);
			for (String section : SAIYAN_KIT_SECTIONS) {
				head(lines, "projecthero.guide.saiyan." + section);
				para(lines, "projecthero.guide.saiyan." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.saiyan.controls");
			for (String[] row : SAIYAN_CONTROLS) {
				if (!saiyanFormRow(row)) {
					saiyanRow(lines, row[0], row[1], true);
				}
			}
			lines.add(Component.literal(" Z / Shift+Z  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.guide.saiyan.tab.form_moves").withStyle(ChatFormatting.WHITE)));
			para(lines, "projecthero.guide.saiyan.tab.form_moves.desc");
			blank(lines);
			head(lines, "projecthero.guide.saiyan.commands");
			para(lines, "projecthero.guide.saiyan.commands.body");
		});
	}

	/** v0.18.7: the Forms tab's groups: a guide section and the forms it covers, in the order they unlock. */
	private static final Object[][] SAIYAN_FORM_GROUPS = {
			{ null, new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.BASE } },
			{ "kaioken", com.projecthero.mod.saiyan.SaiyanForm.KAIOKEN_STEPS },
			{ "ssj", new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.SSJ, com.projecthero.mod.saiyan.SaiyanForm.SSJ_FULL } },
			{ "ssj2", new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.SSJ2 } },
			{ "ssj3", new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.SSJ3 } },
			{ "ssg", new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.SSG } },
			{ "ssb", new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.SSB } },
			{ "ssb_kaioken", new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.SSB_KAIOKEN } },
			{ "ultra", new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.UI_SIGN, com.projecthero.mod.saiyan.SaiyanForm.MASTERED_UI } },
			// v0.18.7: the Prince's path's two divine forms (in place of Blue Kaioken and Ultra Instinct)
			{ "ssb_evolved", new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.SSB_EVOLVED } },
			{ "ultra_ego", new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.ULTRA_EGO } },
			{ "moon", new com.projecthero.mod.saiyan.SaiyanForm[0] },
			{ "ape", new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.GREAT_APE, com.projecthero.mod.saiyan.SaiyanForm.GOLDEN_GREAT_APE } },
			{ "ssj4", new com.projecthero.mod.saiyan.SaiyanForm[] { com.projecthero.mod.saiyan.SaiyanForm.SSJ4 } },
			{ "flicker", new com.projecthero.mod.saiyan.SaiyanForm[0] },
			{ "calm", new com.projecthero.mod.saiyan.SaiyanForm[0] } };

	/**
	 * v0.18.7: the Forms tab -- every form with how to unlock it (your own progress when {@code p} is given), its numbers, and the moves
	 * it gives: hold G (the beam {@code SaiyanKitSignature.beamFor} picks), Z and Shift+Z. Built fresh each time (progress is live).
	 */
	public static Chapter saiyanFormsTab(net.minecraft.world.entity.player.Player p) {
		// v0.18.7: the path picks the forms shown and their moves (no player: both paths, each form with its own path's moves)
		Boolean path = p == null ? null : com.projecthero.mod.saiyan.SaiyanPath.vegeta(p);
		return chapter("projecthero.guide.saiyan.tab.forms", lines -> {
			para(lines, "projecthero.guide.saiyan.tab.forms.intro");
			if (path != null) {
				para(lines, path ? "projecthero.guide.saiyan.tab.forms.prince" : "projecthero.guide.saiyan.tab.forms.kakarot");
			}
			blank(lines);
			for (String section : new String[] { "changing", "signature" }) {
				head(lines, "projecthero.guide.saiyan." + section);
				para(lines, "projecthero.guide.saiyan." + section + ".body");
				blank(lines);
			}
			for (Object[] group : SAIYAN_FORM_GROUPS) {
				String section = (String) group[0];
				com.projecthero.mod.saiyan.SaiyanForm[] all = (com.projecthero.mod.saiyan.SaiyanForm[]) group[1];
				com.projecthero.mod.saiyan.SaiyanForm[] forms = java.util.Arrays.stream(all)
						.filter(f -> path == null || com.projecthero.mod.saiyan.SaiyanPath.allows(path, f)).toArray(com.projecthero.mod.saiyan.SaiyanForm[]::new);
				if (all.length > 0 && forms.length == 0) {
					continue; // the other path's form
				}
				if (section != null) { // (Base has no section of its own: its form line is the heading)
					head(lines, "projecthero.guide.saiyan." + section);
					para(lines, "projecthero.guide.saiyan." + section + ".body");
				}
				String[] shown = null;
				for (int i = 0; i < forms.length; i++) {
					com.projecthero.mod.saiyan.SaiyanForm f = forms[i];
					saiyanFormLine(lines, p, f);
					boolean veg = path != null ? path : !com.projecthero.mod.saiyan.SaiyanPath.allows(false, f);
					String[][] moves = saiyanFormMoves(f, veg);
					String[] ids = new String[moves.length];
					for (int m = 0; m < moves.length; m++) {
						ids[m] = moves[m][1];
					}
					boolean last = i == forms.length - 1;
					boolean sameAsNext = !last && java.util.Arrays.equals(ids, saiyanFormIds(forms[i + 1], veg));
					if (sameAsNext) {
						continue; // the steps share their moves: listed once, after the last
					}
					if (shown != null && java.util.Arrays.equals(ids, shown)) {
						continue;
					}
					shown = ids;
					for (String[] row : moves) {
						if (f.ape()) { // the ape moves are described in the ape section above
							lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
									.append(Component.translatable("projecthero.saiyan.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
						} else {
							saiyanRow(lines, row[0], row[1], !com.projecthero.mod.saiyan.kit.SaiyanKit.BEAM.equals(row[1])
									&& !com.projecthero.mod.saiyan.kit.SaiyanKit.GALICK.equals(row[1]));
						}
					}
				}
				blank(lines);
			}
		});
	}

	/** v0.18.7: one form's name, unlocked or what it still needs, and its numbers. */
	private static void saiyanFormLine(List<Component> lines, net.minecraft.world.entity.player.Player p, com.projecthero.mod.saiyan.SaiyanForm f) {
		net.minecraft.network.chat.MutableComponent name = Component.literal(" ").append(Component.translatable(f.nameKey())).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD);
		if (p != null && f != com.projecthero.mod.saiyan.SaiyanForm.BASE) {
			boolean has = com.projecthero.mod.saiyan.SaiyanForms.unlocked(p, f);
			name.append(Component.literal("  ").append(Component.translatable(has ? "projecthero.guide.saiyan.tab.unlocked" : "projecthero.guide.saiyan.tab.locked"))
					.withStyle(has ? ChatFormatting.GREEN : ChatFormatting.RED));
		}
		lines.add(name);
		// v0.18.7: and its punch / finisher (SaiyanKitConfig.PUNCH / FINISHER at this Power %)
		float punch = saiyanHit(f.power, com.projecthero.mod.saiyan.kit.SaiyanKitConfig.PUNCH);
		float finisher = saiyanHit(f.power, com.projecthero.mod.saiyan.kit.SaiyanKitConfig.FINISHER);
		Component stats = Component.translatable("projecthero.guide.saiyan.tab.stats", Math.round(f.power * 100f), oneDp(punch), oneDp(finisher),
				f == com.projecthero.mod.saiyan.SaiyanForm.ULTRA_EGO ? com.projecthero.mod.saiyan.SaiyanUltraEgo.toughRange() : String.valueOf(Math.round(f.tough * 100f)), num(f.drain));
		if (f.burn > 0f) {
			stats = Component.empty().append(stats).append(Component.translatable("projecthero.guide.saiyan.tab.burn", num(f.burn)));
		}
		lines.add(Component.empty().append(stats).withStyle(ChatFormatting.GRAY));
		// what it still needs, with your progress (the Kaioken steps x2-x4 come with Kaioken itself: its section says how)
		boolean step = f.kaiokenLevel() > 0 && f.kaiokenLevel() <= 3;
		if (p != null && f != com.projecthero.mod.saiyan.SaiyanForm.BASE && !step && !com.projecthero.mod.saiyan.SaiyanForms.unlocked(p, f)) {
			lines.add(Component.translatable("projecthero.guide.saiyan.tab.unlock", com.projecthero.mod.saiyan.SaiyanForms.requirement(p, f)).withStyle(ChatFormatting.DARK_AQUA));
		}
	}

	private static float saiyanHit(float power, float[] range) {
		return range[0] + (range[1] - range[0]) * power;
	}

	/** 15, 8.3, 16.7: one decimal, none when whole. */
	private static String oneDp(float v) {
		float r = Math.round(v * 10f) / 10f;
		return r == Math.round(r) ? Integer.toString(Math.round(r)) : String.format(java.util.Locale.ROOT, "%.1f", r);
	}

	private static String num(float v) {
		return v == Math.round(v) ? Integer.toString(Math.round(v)) : String.format(java.util.Locale.ROOT, "%.3f", v).replaceAll("0+$", "");
	}

	/** v0.18.7: {key label, move id} for every move a form gives (the apes have their own keys). */
	private static String[][] saiyanFormMoves(com.projecthero.mod.saiyan.SaiyanForm f, boolean vegeta) {
		if (f.ape()) {
			return new String[][] { { "R", "ape_stomp" }, { "Z", "ape_blast" }, { "Shift+Z", "ape_quake" }, { "X", "ape_leap" }, { "V", "ape_beat" },
					{ "C", "ape_pound" } };
		}
		List<String[]> out = new ArrayList<>();
		out.add(new String[] { "Hold G", com.projecthero.mod.saiyan.kit.SaiyanKitSignature.beamFor(f, vegeta) });
		// v0.18.7: Z tap single-target, Z held area, Shift+Z teleport
		out.add(new String[] { "Tap Z", com.projecthero.mod.saiyan.kit.SaiyanKitSignature.tapFor(f, vegeta) });
		out.add(new String[] { "Hold Z", com.projecthero.mod.saiyan.kit.SaiyanKitSignature.aoeFor(f, vegeta) });
		out.add(new String[] { "Shift+Z", com.projecthero.mod.saiyan.kit.SaiyanKitSignature.teleportFor(f, vegeta) });
		if (f.ultra()) {
			out.add(new String[] { "Ultra Instinct", "auto_counter" });
		}
		return out.toArray(new String[0][]);
	}

	private static String[] saiyanFormIds(com.projecthero.mod.saiyan.SaiyanForm f, boolean vegeta) {
		String[][] moves = saiyanFormMoves(f, vegeta);
		String[] ids = new String[moves.length];
		for (int m = 0; m < moves.length; m++) {
			ids[m] = moves[m][1];
		}
		return ids;
	}

	/** A key row: the key in gold, the move's name, and (when {@code desc}) its description; else a pointer to the Moves tab. */
	private static void saiyanRow(List<Component> lines, String key, String id, boolean desc) {
		net.minecraft.network.chat.MutableComponent row = Component.literal(" " + key + "  ").withStyle(ChatFormatting.GOLD)
				.append(Component.translatable("projecthero.saiyan.ability." + id).withStyle(ChatFormatting.WHITE));
		if (!desc) {
			row.append(Component.translatable("projecthero.guide.saiyan.tab.see_moves").withStyle(ChatFormatting.DARK_GRAY));
		}
		lines.add(row);
		if (desc) {
			para(lines, "projecthero.saiyan.ability." + id + ".desc");
		}
	}

	/**
	 * v0.17.3 the Spin: the chapter's control rows {key, ability id}; each shows {@code projecthero.spin.ability.<id>} and its
	 * {@code .desc}.
	 */
	public static final String[][] SPIN_CONTROLS = { { "R", "steel_ball" }, { "Shift+R", "wrecking_ball" }, { "G", "spin_touch" },
			{ "Shift+G", "spin_quake" }, { "Hold Z", "golden_spin" }, { "Shift+hold Z", "ball_breaker" }, { "X", "spin_step" },
			{ "Shift+X", "valkyrie" }, { "V", "spin_scan" }, { "Shift+V", "spin_heal" }, { "Hold C", "spin_shield" }, { "Shift+C", "face_spin" } };

	/** v0.17.3 Starfire: the chapter's control rows {key, ability id}; each shows {@code projecthero.starfire.ability.<id>} and its .desc. */
	public static final String[][] STARFIRE_CONTROLS = { { "R", "starbolt" }, { "Shift+hold R", "star_burst" }, { "G", "grab" },
			{ "Shift+hold G", "eye_beams" }, { "Z", "barrage" }, { "Shift+Z", "supernova" }, { "Double-tap Space", "flight" }, { "X", "star_dash" },
			{ "Shift+X", "comet_dive" }, { "C", "charge" }, { "Shift+C", "ground_pound" }, { "V", "kiss" }, { "Shift+V", "radiance" } };

	/** Starfire (v0.17.3). */
	public static Chapter starfireChapter() {
		return chapters().get(CH_STARFIRE);
	}

	/** the Spin, the Spin (v0.17.3). */
	public static Chapter spinChapter() {
		return chapters().get(CH_SPIN);
	}

	/**
	 * v0.17.3 Raven (revamp, docs/RAVEN_REVAMP_DESIGN.md): the chapter's control rows {key, ability id}; each shows
	 * {@code projecthero.raven.ability.<id>} and its {@code .desc}. The wheel's spells follow in their own section.
	 */
	public static final String[][] RAVEN_CONTROLS = { { "R", "dark_bolt" }, { "Shift+hold R", "telekinesis" }, { "G", "soul_shield" },
			{ "Shift+G", "soul_self" }, { "Z", "telekinetic_crush" }, { "Shift+Z", "trigons_wrath" }, { "X", "shadow_dash" },
			{ "Shift+X", "shadow_step" }, { "C", "energy_wave" }, { "Shift+C", "demonic_ascension" }, { "Tap V", "cast_spell" },
			{ "Hold V", "spell_wheel" }, { "Shift+hold V", "meditate" }, { "2x Space", "flight" } };

	/** Raven (v0.17.3). */
	public static Chapter ravenChapter() {
		return chapters().get(CH_RAVEN);
	}

	/**
	 * v0.17.3 Beast Boy: the chapter's control rows {key, ability id}; each shows {@code projecthero.beast_boy.ability.<id>} and its
	 * {@code .desc}.
	 */
	public static final String[][] BEAST_BOY_CONTROLS = { { "R", "ram" }, { "Shift+R", "pounce" }, { "G", "gorilla_smash" },
			{ "Shift+G", "snake_strike" }, { "Z", "trex_roar_quick" }, { "Shift+Z", "the_beast" }, { "X", "context_morph" },
			{ "Shift+X", "fly_morph" }, { "C", "elephant_stomp_quick" }, { "Shift+C", "octopus_grab" }, { "Hold V", "animal_wheel" },
			{ "Shift+V", "animal_senses" } };

	/** v0.17.3 Beast Boy: the wheel's forms and the keys they bring, one row each ({@code projecthero.guide.beast_boy.form.<id>}). */
	public static final String[] BEAST_BOY_FORMS = { "trex", "gorilla", "rhino", "elephant", "wolf", "bear", "pterodactyl", "hawk", "bat",
			"shark", "octopus", "whale", "mouse", "beast" };

	/** Beast Boy (v0.17.3). */
	public static Chapter beastBoyChapter() {
		return chapters().get(CH_BEAST_BOY);
	}

	/** v0.17.3 Shazam: the chapter's control rows {key, ability id} ({@code projecthero.shazam.ability.<id>} and its {@code .desc}). */
	public static final String[][] SHAZAM_CONTROLS = { { "Chat", "word" }, { "N", "billy_size" }, { "N (transformed)", "hood" }, { "Double Space", "flight" },
			// v0.17.7 Planet-tier kit (S-H-A-Z-A-M, with hold moves)
			{ "R", "hercules_combo" }, { "Shift+R", "herculean_uppercut" }, { "Hold R", "haymaker" },
			{ "G", "zeus_lightning" }, { "Shift+G", "thunderhead_slam" }, { "Hold G", "zeus_wrath" },
			{ "C", "mercury_blitz" }, { "Shift+C", "thunderclap" }, { "Hold C", "mercury_rush" },
			{ "Z", "atlas_quake" }, { "Shift+Z", "thunderstrike" }, { "Hold Z", "titans_grip" },
			{ "X", "mercury_dash" }, { "Shift+X", "sonic_leap" },
			{ "V", "wisdom" }, { "Shift+V", "courage" }, { "Hold V", "share_power" } };

	/** Shazam (v0.17.3). */
	public static Chapter shazamChapter() {
		return chapters().get(CH_SHAZAM);
	}

	/**
	 * v0.17.3 Doctor Fate: the chapter's control rows {key, ability id}; each shows {@code projecthero.doctor_fate.ability.<id>} and
	 * its {@code .desc}.
	 */
	public static final String[][] DOCTOR_FATE_CONTROLS = { { "H", "helmet" }, { "2x Space", "flight" }, { "R", "ankh_bolt" }, { "Shift+R", "golden_chains" },
			{ "Hold G", "ankh_shield" }, { "Shift+G", "banishment" }, { "Z", "glyph_storm" }, { "Shift+Z", "avatar_of_order" }, { "X", "ankh_step" },
			{ "Shift+X", "gate_drop" }, { "C", "order_blast" }, { "Shift+C", "ward_of_order" }, { "V", "sight_of_nabu" }, { "Shift+V", "amulet_of_anubis" }, { "Hold Shift+V", "mindscape" } };

	/** Doctor Fate (v0.17.3). */
	public static Chapter doctorFateChapter() {
		return chapters().get(CH_DOCTOR_FATE);
	}

	/** v0.17.3 Vision: the chapter's control rows {key, ability id}; each shows {@code projecthero.vision.ability.<id>} and its {@code .desc}. */
	public static final String[][] VISION_CONTROLS = { { "2x Space", "flight" }, { "H", "hologram" }, { "R", "mind_beam" },
			{ "Hold Shift+R", "solar_lance" }, { "G", "density_punch" }, { "Shift+G", "phase_strike" }, { "Z", "mind_control" }, { "Shift+Z", "unleashed" },
			{ "X", "phase_dash" }, { "Shift+X", "density_dive" }, { "C", "entomb" }, { "Shift+C", "diamond_density" }, { "V", "phase_veil" },
			{ "Shift+V", "intangibility" } };

	/** v0.17.5 Sentry: the chapter's control rows {key, ability id}; each shows {@code projecthero.sentry.ability.<id>} and its {@code .desc}. */
	public static final String[][] SENTRY_CONTROLS = { { "H", "suit" }, { "Hold H", "let_it_out" }, { "R", "golden_fury" },
			{ "R after the Haymaker", "chase" }, { "Hold R", "sun_breaker" }, { "Shift+R", "solar_flare" }, { "G", "photon_blasts" },
			{ "Hold G", "solar_gaze" }, { "Shift+G", "light_lances" }, { "Hold Shift+G", "light_and_shadow" }, { "Z", "sunfall" },
			{ "Hold Z", "solar_storm" }, { "Shift+Z", "million_suns" }, { "C", "sky_drag" }, { "Hold C", "golden_cyclone" },
			{ "Shift+C", "skyward_hurl" }, { "X", "sonic_dash" }, { "X while flying", "comet" }, { "Shift+X", "light_step" },
			{ "V", "molecular_shield" }, { "Hold V", "golden_guardian" }, { "Shift+V", "golden_sense" }, { "2x Space", "flight" } }; // moveset 3 (v0.18.11)
	/** v0.17.5 the Void's rows (merged; round 3). */
	public static final String[][] VOID_CONTROLS = { { "H", "void_suit" }, { "Hold H", "return" }, { "R", "tendril_lash" }, { "Shift+R", "erase" }, { "G", "shadow_pool" },
			{ "Shift+G", "void_sphere" }, { "Z", "nightmare" }, { "Shift+Z", "shadow_eclipse" }, { "C", "blot_out" }, { "Shift+C", "shadow_clones" },
			{ "X", "shadow_step" }, { "V", "umbral_shroud" }, { "Shift+V", "shadow_meld" }, { "2x Space", "flight" } };

	/** Sentry & the Void (v0.17.5). */
	public static Chapter sentryChapter() {
		return chapters().get(CH_SENTRY);
	}

	/** v0.18.2 Arthur Pendragon: the chapter's control rows {key, ability id}; each shows {@code projecthero.arthur.ability.<id>} and its {@code .desc}. */
	public static final String[][] ARTHUR_CONTROLS = { { "Left click", "slash" }, { "Right click", "guard" }, { "R", "strike_air" },
			{ "Shift+R", "wind_blade" }, { "G", "smash" }, { "Shift+G", "giant_slayer" },
			{ "X", "thrust" }, { "Shift+X", "journey" }, { "Z", "rhongomyniad" }, { "Shift+Z", "excalibur" }, { "C", "red_dragon" },
			{ "Shift+C", "mana_burst" }, { "V", "invisible_air" }, { "Shift+V", "charisma" } };

	/** Arthur Pendragon (v0.18.2): after Space, so no index moves. */
	public static Chapter arthurChapter() {
		return chapters().get(arthurChapterIndex());
	}

	public static int arthurChapterIndex() {
		return adamWarlockChapterIndex() + 1; // after Adam Warlock (both v0.18.2)
	}

	/** Vision (v0.17.3). */
	public static Chapter visionChapter() {
		return chapters().get(CH_VISION);
	}


	/** v0.18.2 Gambit: the chapter's control rows {key, ability id}; each shows {@code projecthero.gambit.ability.<id>} and its {@code .desc}. */
	public static final String[][] GAMBIT_CONTROLS = { { "R", "charged_cards" }, { "Shift+R", "piercing_card" }, { "Shift+hold R", "card_volley" },
			{ "G", "bo_staff" }, { "Shift+G", "staff_sweep" }, { "Z", "pickup" }, { "Shift+Z", "house_of_cards" }, { "X", "cajun_vault" },
			{ "Shift+X", "back_vault" }, { "V", "charge_object" }, { "Shift+V", "charge_block" }, { "C", "royal_flush" }, { "Shift+C", "ace_of_spades" } }; // v0.18.7: the Shift moves

	/** v0.18.2: Gambit's sections, in order (each a {@code _head} and a {@code _text} key). */
	public static final java.util.List<String> GAMBIT_SECTIONS = java.util.List.of("getting", "body", "charge", "lucky", "royal", "rogue", "suit");

	public static Chapter gambitChapter() {
		return chapters().get(gambitChapterIndex());
	}

	/** v0.18.2: Gambit's chapter (right after the X-Gene). */
	public static int gambitChapterIndex() {
		return xGeneChapterIndex() + 1;
	}

	private static Chapter buildGambitChapter() {
		return chapter("projecthero.guide.gambit", lines -> {
			lines.add(Component.translatable("projecthero.guide.gambit.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.gambit.body");
			blank(lines);
			for (String section : GAMBIT_SECTIONS) {
				head(lines, "projecthero.guide.gambit." + section + "_head");
				para(lines, "projecthero.guide.gambit." + section + "_text");
				blank(lines);
			}
			head(lines, "projecthero.guide.gambit.controls");
			for (String[] row : GAMBIT_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.gambit.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.gambit.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.gambit.commands");
			para(lines, "projecthero.guide.gambit.commands.body");
		});
	}

	/** v0.18.2 Adam Warlock: the chapter's control rows {key, ability id}; each shows {@code projecthero.adam_warlock.ability.<id>} and its {@code .desc}. */
	public static final String[][] ADAM_WARLOCK_CONTROLS = { { "2x Space", "flight" }, { "R", "quantum_blast" }, { "Hold Shift+R", "soul_beam" },
			{ "G", "cosmic_strike" }, { "Shift+G", "transmutation" }, { "Z", "cosmic_nova" }, { "Shift+Z", "judgement" }, { "X", "quantum_step" },
			{ "Shift+X", "quantum_portal" }, { "C", "telepathy" }, { "Shift+C", "soul_siphon" }, { "V", "awareness" }, { "Shift+V", "cocoon" } };

	/** Adam Warlock (v0.18.2). */
	public static Chapter adamWarlockChapter() {
		return chapters().get(adamWarlockChapterIndex());
	}
	public static Chapter blackPantherChapter() {
		return chapters().get(CH_BLACK_PANTHER);
	}

	/** The Falcon (v0.17.1). */
	public static Chapter falconChapter() {
		return chapters().get(CH_FALCON);
	}

	/** v0.17.1: the Falcon -- the gear, how it stacks on a Primary (v0.17.5: a Secondary power), Thrust, the flight and the twelve moves. */
	private static Chapter falcon() {
		return chapter("projecthero.guide.falcon", lines -> {
			lines.add(Component.translatable("projecthero.guide.falcon.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.falcon.body");
			blank(lines);
			for (String section : new String[]{"gear", "stacking", "thrust", "flight", "passives"}) { // v0.17.5: + stacking (a Secondary power)
				head(lines, "projecthero.guide.falcon." + section);
				para(lines, "projecthero.guide.falcon." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.falcon.controls");
			for (String[] row : new String[][] { { "Space x2", "flight" }, { "R", "wrist_guns" },
					{ "Shift+R", "micro_missiles" }, { "G", "wing_slash" }, { "Shift+G", "wing_shield" }, { "X", "afterburner" },
					{ "Shift+X", "barrel_roll" }, { "Z", "redwing_strike" }, { "Shift+Z", "redwing_bombing_run" }, { "V", "tactical_goggles" },
					{ "Shift+V", "lift_and_carry" }, { "C", "dive_bomb" }, { "Shift+C", "talon_drop" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.falcon.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.falcon.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.falcon.commands");
			para(lines, "projecthero.guide.falcon.commands.body");
		});
	}

	/** v0.17.1: the Silver Surfer. */
	public static Chapter silverSurferChapter() {
		return chapters().get(CH_SILVER_SURFER);
	}

	/** v0.17.1: the Speed Force Speedster. */
	/** v0.17.1: the Omnitrix. */
	public static Chapter omnitrixChapter() {
		return chapters().get(CH_OMNITRIX);
	}

	public static Chapter speedForceChapter() {
		return chapters().get(CH_SPEED_FORCE);
	}

	/** v0.16.6: Ladybug / Cat Noir / Rena Rouge / Hawk Moth / Carapace / Pegasus, by the Kwami. */
	public static Chapter miraculousChapter(com.projecthero.mod.miraculous.Kwami kwami) {
		return chapters().get(switch (kwami) {
			case TIKKI -> CH_LADYBUG;
			case PLAGG -> CH_CAT_NOIR;
			case TRIXX -> CH_RENA_ROUGE;
			case NOOROO -> CH_HAWK_MOTH;
			case WAYZZ -> CH_CARAPACE;
			case KAALKI -> CH_PEGASUS;
			case SASS -> CH_VIPERION;
			case MULLO -> CH_MULTIMOUSE;
			case POLLEN -> CH_QUEEN_BEE;
			case LONGG -> CH_RYUKO;
		});
	}

	/** The key labels of the six slots, [plain, shift] (the Miraculous controls tables). */
	private static final String[][] SLOT_LABELS = { { "R", "Shift+R" }, { "G", "Shift+G" }, { "X", "Shift+X" }, { "Z", "Shift+Z" },
			{ "V", "Shift+V" }, { "C", "Shift+C" } };

	/**
	 * v0.16.6: one Miraculous hero's chapter. The origin sections are shared text where the three are the same (the box,
	 * the countdown, the passives) and the hero's own otherwise; the controls table is built from the kit
	 * ({@code KwamiKit.idsOf} SLOT_1..SLOT_6, names and descriptions from {@code projecthero.miraculous.ability.<id>}).
	 */
	private static Chapter miraculous(com.projecthero.mod.miraculous.Kwami kwami) {
		String hero = kwami.heroKey;
		return chapter("projecthero.guide." + hero, lines -> {
			lines.add(Component.translatable("projecthero.guide." + hero + ".tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide." + hero + ".body");
			blank(lines);
			// v0.16.7: Viperion adds his special's own section (Second Chance) after the passives
			String[] sections = kwami == com.projecthero.mod.miraculous.Kwami.SASS
					? new String[]{"box", "jewel", "kwami", "transform", "countdown", "food", "passives", "second_chance"}
					: kwami == com.projecthero.mod.miraculous.Kwami.MULLO // v0.17.1: Multimouse adds her own passives + Multitude
							? new String[]{"box", "jewel", "kwami", "transform", "countdown", "food", "passives", "mouse", "multitude"}
					: kwami == com.projecthero.mod.miraculous.Kwami.LONGG // v0.17.3: Ryuko adds her elements + Dragon Form
							? new String[]{"box", "jewel", "kwami", "transform", "countdown", "food", "passives", "elements", "dragon_form"}
					: kwami == com.projecthero.mod.miraculous.Kwami.POLLEN // v0.17.2: Queen Bee adds her glide + Venom
							? new String[]{"box", "jewel", "kwami", "transform", "countdown", "food", "passives", "glide", "venom"}
					: new String[]{"box", "jewel", "kwami", "transform", "countdown", "food", "passives"};
			// v0.16.7: Rena Rouge adds the Mirage wheel and one section per illusion
			if (kwami == com.projecthero.mod.miraculous.Kwami.TRIXX) {
				sections = new String[]{"box", "jewel", "kwami", "transform", "countdown", "food", "passives", "mirage", "mirage_foxes",
						"mirage_monster", "mirage_vanish", "mirage_zone", "mirage_lure", "mirage_pitfall", "mirage_eclipse", "mirage_mirrors"};
			}
			for (String section : sections) {
				boolean shared = section.equals("box") || section.equals("countdown") || section.equals("passives");
				String key = "projecthero.guide." + (shared ? "miraculous" : hero) + "." + section;
				head(lines, key);
				para(lines, key + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.miraculous.controls");
			com.projecthero.mod.miraculous.KwamiKit kit = com.projecthero.mod.miraculous.MiraculousKits.of(kwami);
			com.projecthero.mod.hero.AbilitySlot[] slots = { com.projecthero.mod.hero.AbilitySlot.SLOT_1, com.projecthero.mod.hero.AbilitySlot.SLOT_2,
					com.projecthero.mod.hero.AbilitySlot.SLOT_3, com.projecthero.mod.hero.AbilitySlot.SLOT_4,
					com.projecthero.mod.hero.AbilitySlot.SLOT_5, com.projecthero.mod.hero.AbilitySlot.SLOT_6 };
			for (int i = 0; i < slots.length; i++) {
				String[] ids = kit.idsOf(slots[i]);
				for (int j = 0; j < Math.min(2, ids.length); j++) {
					lines.add(Component.literal(" " + SLOT_LABELS[i][j] + "  ").withStyle(ChatFormatting.GOLD)
							.append(Component.translatable("projecthero.miraculous.ability." + ids[j]).withStyle(ChatFormatting.WHITE)));
					para(lines, "projecthero.miraculous.ability." + ids[j] + ".desc");
				}
			}
			blank(lines);
			head(lines, "projecthero.guide.miraculous.commands");
			para(lines, "projecthero.guide.miraculous.commands.body");
		});
	}

	/** Ghost Rider (v0.16.5). */
	public static Chapter ghostRiderChapter() {
		return chapters().get(CH_GHOST_RIDER);
	}

	/** v0.18.2 (user: "Give each stand its own I menu please and section in the guidebook aswell"): this Stand's own chapter. */
	public static Chapter standChapter(com.projecthero.mod.stand.StandType type) {
		return chapters().get(standChapterIndex(type));
	}

	private static final List<com.projecthero.mod.stand.StandType> STANDS = List.of(com.projecthero.mod.stand.StandType.STAR_PLATINUM, com.projecthero.mod.stand.StandType.THE_WORLD,
			com.projecthero.mod.stand.StandType.TUSK, com.projecthero.mod.stand.StandType.MANDOM);

	/** The four Stand chapters, right after Dino Charge. */
	public static int standChapterIndex(com.projecthero.mod.stand.StandType type) {
		return dinoChargeChapterIndex() + 1 + Math.max(0, STANDS.indexOf(type));
	}

	/** v0.18.2: the X-Gene's chapter, right after the Stands. */
	public static int xGeneChapterIndex() {
		return dinoChargeChapterIndex() + 1 + STANDS.size();
	}

	/** v0.18.2 Rogue: right after Gambit. */
	public static int rogueChapterIndex() {
		return gambitChapterIndex() + 1;
	}

	/** v0.18.7 the Viltrumite invasion: right after Rogue, last so no index moves. */
	public static int viltrumInvasionChapterIndex() {
		return rogueChapterIndex() + 1;
	}

	/** v0.18.7 Doctor Doom and the Doomsday Clock: right after the Viltrumite invasion, last so no index moves. */
	public static int doctorDoomChapterIndex() {
		return viltrumInvasionChapterIndex() + 1;
	}

	/** v0.18.7 Luffy (the Gomu Gomu no Mi): right after Doctor Doom, last so no index moves. */
	public static int luffyChapterIndex() {
		return doctorDoomChapterIndex() + 1;
	}

	public static Chapter luffyChapter() {
		return chapters().get(luffyChapterIndex());
	}

	/** v0.18.7 Luffy: the always-on sections (the I menu's Moves tab); the Gears tab has the rest. */
	private static final String[] LUFFY_KIT_SECTIONS = { "getting", "one_fruit", "water", "rubber", "stamina", "haki", "damage" };

	/** v0.18.7 Luffy: one Gear's moves, each key with its name and what it does. */
	private static void luffyGearMoves(List<Component> lines, com.projecthero.mod.luffy.LuffyGear gear) {
		for (com.projecthero.mod.luffy.LuffyMoves.Move m : com.projecthero.mod.luffy.LuffyMoves.of(gear)) {
			lines.add(Component.literal(" " + com.projecthero.mod.luffy.LuffyMoves.slotKey(m.slot()) + "  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable(m.nameKey()).withStyle(ChatFormatting.WHITE))
					// v0.18.7 rework: the move's damage (every blow on one target), in the A-tier bands
					.append(m.total() > 0f || m.kind() == com.projecthero.mod.luffy.LuffyMoves.Kind.RELEASE ? Component.literal("  ").append(Component.translatable("projecthero.luffy.dmg",
							m.kind() == com.projecthero.mod.luffy.LuffyMoves.Kind.RELEASE ? Math.round(com.projecthero.mod.luffy.LuffyConfig.RELEASE_MIN) + "-" + Math.round(com.projecthero.mod.luffy.LuffyConfig.RELEASE_MAX)
									: String.valueOf(Math.round(m.total())))).withStyle(ChatFormatting.DARK_AQUA) : Component.empty()));
			para(lines, m.descKey());
		}
	}

	/** v0.18.7 (user: A tier, Gear 5 a lower S tier): the Gear's damage cut, one wrapped line. */
	private static void luffyTough(List<Component> lines, com.projecthero.mod.luffy.LuffyGear g) {
		lines.add(Component.translatable("projecthero.luffy.tough", com.projecthero.mod.luffy.LuffyDamage.lessPercent(g)).withStyle(ChatFormatting.AQUA));
	}

	private static void luffyHaki(List<Component> lines) {
		for (String[] row : new String[][] { { "V", "armament" }, { "Shift+V", "observation" }, { "Hold V (Gear 5)", "conqueror" } }) {
			lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.luffy.move." + row[1]).withStyle(ChatFormatting.WHITE)));
			para(lines, "projecthero.luffy.move." + row[1] + ".desc");
		}
	}

	/** v0.18.7: the whole Guidebook chapter (docs/LUFFY_DESIGN.md). */
	private static Chapter buildLuffyChapter() {
		return chapter("projecthero.guide.luffy", lines -> {
			lines.add(Component.translatable("projecthero.guide.luffy.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.luffy.body");
			for (String s : new String[] { "getting", "one_fruit", "water", "rubber", "stamina", "gears", "gear4", "gear5", "haki", "damage" }) {
				blank(lines);
				head(lines, "projecthero.guide.luffy." + s + "_head");
				para(lines, "projecthero.guide.luffy." + s + "_text");
			}
			blank(lines);
			head(lines, "projecthero.guide.luffy.controls");
			luffyHaki(lines);
			for (com.projecthero.mod.luffy.LuffyGear g : com.projecthero.mod.luffy.LuffyGear.values()) {
				blank(lines);
				lines.add(Component.translatable("projecthero.guide.luffy.gear_moves", Component.translatable(g.nameKey()))
						.withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(g.colour).withBold(true)));
				para(lines, g.descKey());
				luffyTough(lines, g);
				luffyGearMoves(lines, g);
			}
			blank(lines);
			head(lines, "projecthero.guide.luffy.commands");
			para(lines, "projecthero.guide.luffy.commands.body");
		});
	}

	/** v0.18.7: the I menu's Moves tab -- the fruit, the body, stamina, Haki, the Base moves. */
	public static Chapter luffyMovesTab() {
		return chapter("projecthero.guide.luffy", lines -> {
			lines.add(Component.translatable("projecthero.guide.luffy.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.luffy.body");
			for (String s : LUFFY_KIT_SECTIONS) {
				blank(lines);
				head(lines, "projecthero.guide.luffy." + s + "_head");
				para(lines, "projecthero.guide.luffy." + s + "_text");
			}
			blank(lines);
			head(lines, "projecthero.guide.luffy.controls");
			luffyHaki(lines);
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.luffy.gear_moves", Component.translatable(com.projecthero.mod.luffy.LuffyGear.BASE.nameKey()))
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			luffyTough(lines, com.projecthero.mod.luffy.LuffyGear.BASE);
			luffyGearMoves(lines, com.projecthero.mod.luffy.LuffyGear.BASE);
			blank(lines);
			head(lines, "projecthero.guide.luffy.commands");
			para(lines, "projecthero.guide.luffy.commands.body");
		});
	}

	/** v0.18.7: the I menu's Gears tab -- every Gear, your unlock progress (when {@code p} is given) and its moves. Built fresh each time. */
	public static Chapter luffyGearsTab(net.minecraft.world.entity.player.Player p) {
		return chapter("projecthero.guide.luffy", lines -> {
			for (String s : new String[] { "gears", "gear4", "gear5" }) {
				head(lines, "projecthero.guide.luffy." + s + "_head");
				para(lines, "projecthero.guide.luffy." + s + "_text");
				blank(lines);
			}
			for (com.projecthero.mod.luffy.LuffyGear g : com.projecthero.mod.luffy.LuffyGear.values()) {
				if (g == com.projecthero.mod.luffy.LuffyGear.BASE) {
					continue;
				}
				lines.add(Component.translatable(g.nameKey()).withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(g.colour).withBold(true)));
				para(lines, g.descKey());
				luffyTough(lines, g);
				if (p != null) {
					boolean open = com.projecthero.mod.luffy.Luffy.unlocked(p, g);
					lines.add((open ? Component.translatable("projecthero.luffy.unlock." + (g.fifth ? "gear5" : g.fourth ? "gear4" : g == com.projecthero.mod.luffy.LuffyGear.GEAR3 ? "gear3" : "gear3"))
							.withStyle(ChatFormatting.GREEN) : luffyProgress(p, g).copy().withStyle(ChatFormatting.RED)));
				}
				luffyGearMoves(lines, g);
				blank(lines);
			}
		});
	}

	private static Component luffyProgress(net.minecraft.world.entity.player.Player p, com.projecthero.mod.luffy.LuffyGear g) {
		com.projecthero.mod.luffy.data.LuffyState s = com.projecthero.mod.luffy.Luffy.peek(p);
		if (s == null) {
			return Component.empty();
		}
		return switch (g) {
			case GEAR3 -> Component.translatable("screen.projecthero.luffy.progress.gear3", Math.min(s.gear2Uses, com.projecthero.mod.luffy.LuffyConfig.GEAR3_USES),
					com.projecthero.mod.luffy.LuffyConfig.GEAR3_USES);
			case BOUNDMAN, SNAKEMAN, TANKMAN -> s.gear3 ? Component.translatable("screen.projecthero.luffy.progress.gear4",
					Math.min(s.gear3Uses, com.projecthero.mod.luffy.LuffyConfig.GEAR4_USES), com.projecthero.mod.luffy.LuffyConfig.GEAR4_USES)
					: Component.translatable("screen.projecthero.luffy.progress.need_gear3");
			case GEAR5 -> s.gear4 ? Component.translatable("screen.projecthero.luffy.progress.gear5") : Component.translatable("screen.projecthero.luffy.progress.need_gear4");
			default -> Component.empty();
		};
	}
	/** v0.18.7 Asta (Black Clover): right after Luffy, last so no index moves. */
	public static int astaChapterIndex() {
		return luffyChapterIndex() + 1;
	}

	public static Chapter astaChapter() {
		return chapters().get(astaChapterIndex());
	}

	/** v0.18.11 Ant-Man (a Secondary power from a crafted suit): right after Asta, last so no index moves. Held back with Ant-Man. */
	public static int antManChapterIndex() {
		return astaChapterIndex() + 1;
	}

	/** v0.18.11 Doom's Armour (the reward for beating Doctor Doom): right after Ant-Man, last so no index moves. */
	public static int doomArmourChapterIndex() {
		return antManChapterIndex() + 1;
	}

	public static Chapter doomArmourChapter() {
		return chapters().get(doomArmourChapterIndex());
	}

	/** v0.18.11 Shang-Chi and the Ten Rings: right after Doom's Armour, last so no index moves. */
	public static int shangChiChapterIndex() {
		return doomArmourChapterIndex() + 1;
	}

	/** v0.18.11 the Viltrumite power: right after the Power Dampener, last so no index moves. */
	public static int viltrumiteChapterIndex() {
		return dampenerChapterIndex() + 1;
	}

	/** v0.18.11 The Incursion: right after the Viltrumite power, last so no index moves. */
	public static int incursionChapterIndex() {
		return viltrumiteChapterIndex() + 1;
	}

	public static Chapter viltrumiteChapter() {
		return chapters().get(viltrumiteChapterIndex());
	}

	public static Chapter shangChiChapter() {
		return chapters().get(shangChiChapterIndex());
	}

	/** v0.18.11 Power Dampeners and Power Cuffs: right after Shang-Chi, last so no index moves. */
	public static int dampenerChapterIndex() {
		return shangChiChapterIndex() + 1;
	}

	public static Chapter antManChapter() {
		return chapters().get(antManChapterIndex());
	}

	public static Chapter rogueChapter() {
		return chapters().get(rogueChapterIndex());
	}

	/** Her keys and what they do ({@code projecthero.rogue.ability.<id>} and {@code .desc}). */
	public static final String[][] ROGUE_CONTROLS = { { "R", "haymaker" }, { "G", "draining_grab" }, { "Z", "meteor_slam" }, { "Shift+Z", "ultimate" },
			{ "X", "power_dive" }, { "Shift+X", "evade" }, { "C", "stolen_power" }, { "Shift+C", "wrecking_throw" }, { "V", "gloves" },
			{ "Shift+V", "psyche_wheel" }, { "2x Space", "flight" } }; // v0.18.5 moveset rework

	private static Chapter buildRogueChapter() {
		return chapter("projecthero.guide.rogue", lines -> {
			lines.add(Component.translatable("projecthero.guide.rogue.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.rogue.body");
			blank(lines);
			for (String section : new String[] { "getting", "awaken", "gloves", "absorb", "stealing", "players", "tech", "mobs", "bosses", "memories", "total",
					"suit" }) { // v0.18.5: the Absorb Meter, memories and Total Drain; v0.18.7: tech
				head(lines, "projecthero.guide.rogue." + section + "_head");
				para(lines, "projecthero.guide.rogue." + section + "_text");
				blank(lines);
			}
			head(lines, "projecthero.guide.rogue.controls");
			for (String[] row : ROGUE_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.rogue.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.rogue.ability." + row[1] + ".desc");
			}
		});
	}

	private static Chapter xGeneChapter() {
		return chapter("projecthero.guide.x_gene", lines -> {
			para(lines, "projecthero.guide.x_gene.body");
			for (String section : List.of("dormant", "awakened", "pool", "sentinels")) {
				blank(lines);
				head(lines, "projecthero.guide.x_gene." + section);
				para(lines, "projecthero.guide.x_gene." + section + ".body");
			}
		});
	}

	public static Chapter symbioteChapter() {
		return chapters().get(CH_SYMBIOTE);
	}

	/**
	 * The "Your Power" (I) screen's entry for a plain Normal Symbiote Host -- bonded, but not also Spider-Man. Its own
	 * live-built chapter rather than the cached {@link #symbioteChapter()} (the shared book page, which covers every host
	 * variant): a Normal Host's menu shows only their own kit.
	 *
	 * <p>v0.15.15 restructure (user request: "hard to see all the information"): laid out like the other powers' pages --
	 * short sections (how to get it, the suit, Biomass, moves, sneak combos, always-on, weaknesses, tips), one row per key
	 * with its cooldown beside the name and a one- or two-line description under it.
	 */
	public static Chapter symbioteNormalHostChapter() {
		return chapter("projecthero.guide.symbiote", lines -> {
			lines.add(Component.translatable("projecthero.guide.symbiote.tier").withStyle(ChatFormatting.LIGHT_PURPLE));
			para(lines, "projecthero.guide.symbiote.overview");
			blank(lines);
			symbioteHowToGet(lines);
			symbioteSuit(lines);
			symbioteBiomass(lines);
			symbioteMoves(lines);
			symbiotePassives(lines, true);
			symbioteWeaknesses(lines);
			symbioteTips(lines);
		});
	}

	/**
	 * The "Your Power" info screen's entry for a player who is BOTH bonded with a Symbiote AND currently holds Spider-Man
	 * -- Black Suit Spider-Man. Built fresh each call (the physical book cannot show a per-player combination). Shows
	 * Spider-Man's REAL keybinds plus the three sneak-modified Symbiote extras layered on top of them. v0.15.15: same
	 * sectioned layout as the Normal host's page.
	 */
	public static Chapter symbioteSpiderManChapter() {
		return chapter("projecthero.guide.symbiote_spider_man", lines -> {
			lines.add(Component.translatable("projecthero.guide.symbiote_spider_man.tier").withStyle(ChatFormatting.LIGHT_PURPLE));
			para(lines, "projecthero.guide.symbiote_spider_man.body");
			blank(lines);
			head(lines, "projecthero.guide.symbiote_spider_man.suit");
			para(lines, "projecthero.guide.symbiote_spider_man.suit.body");
			blank(lines);
			spiderControls(lines); // v0.16.1
			blank(lines);
			symbioteBlackSuitExtras(lines);
			head(lines, "projecthero.guide.symbiote_spider_man.passives");
			for (String p : new String[]{"armour", "web_capacity"}) {
				bullet(lines, "projecthero.guide.symbiote_spider_man.passive." + p);
			}
			for (String p : new String[]{"protect", "resurrect", "predator", "squad", "pet", "vial"}) {
				bullet(lines, "projecthero.guide.symbiote.s.passive." + p);
			}
			blank(lines);
			symbioteWeaknesses(lines);
			symbioteTips(lines);
		});
	}

	// ---- v0.15.15: the Symbiote pages' shared sections ----

	/** One key row: {@code key} in gold, the move's name in white, its cooldown (or "toggle") in dark grey, then its line. */
	private static void symbioteRow(List<Component> lines, String key, String move, String cooldown) {
		net.minecraft.network.chat.MutableComponent row = Component.literal(" " + key + "  ").withStyle(ChatFormatting.GOLD)
				.append(Component.translatable("projecthero.symbiote.ability." + move).withStyle(ChatFormatting.WHITE));
		if (cooldown != null) {
			row.append(Component.literal("  "))
					.append((cooldown.equals("toggle") ? Component.translatable("projecthero.guide.symbiote.s.toggle")
							: Component.translatable("projecthero.guide.symbiote.s.cd", cooldown)).withStyle(ChatFormatting.DARK_GRAY));
		}
		lines.add(row);
		para(lines, "projecthero.guide.symbiote.s.move." + move);
	}

	private static void bullet(List<Component> lines, String key) {
		lines.add(Component.literal(" • ").append(Component.translatable(key)).withStyle(ChatFormatting.GRAY));
	}

	private static void symbioteHowToGet(List<Component> lines) {
		head(lines, "projecthero.guide.symbiote.progression");
		for (String step : new String[]{"find", "bond", "lose", "settle"}) {
			para(lines, "projecthero.guide.symbiote.s.get." + step);
		}
		lines.add(Component.translatable("projecthero.guide.symbiote.s.get.purge").withStyle(ChatFormatting.DARK_GRAY));
		// v0.17.7: wild Symbiotes dissolve when nobody is around, and a crowded area stops freeing new ones
		lines.add(Component.translatable("projecthero.guide.symbiote.s.get.wild").withStyle(ChatFormatting.DARK_GRAY));
		// v0.18.7: the Symbiote is never unique -- any number of players can be bonded at once, gamerule or not
		lines.add(Component.translatable("projecthero.guide.symbiote.s.get.many").withStyle(ChatFormatting.DARK_GRAY));
		blank(lines);
	}

	private static void symbioteSuit(List<Component> lines) {
		head(lines, "projecthero.guide.symbiote.s.suit");
		para(lines, "projecthero.guide.symbiote.s.suit.body");
		for (String b : new String[]{"armour", "resistance", "stats", "bonded", "colours", "style"}) { // v0.17.5: + colours, + suit style
			bullet(lines, "projecthero.guide.symbiote.s.suit." + b);
		}
		blank(lines);
	}

	private static void symbioteBiomass(List<Component> lines) {
		head(lines, "projecthero.guide.symbiote.s.biomass");
		para(lines, "projecthero.guide.symbiote.s.biomass.body");
		for (String b : new String[]{"regen", "costs", "empty", "death"}) {
			bullet(lines, "projecthero.guide.symbiote.s.biomass." + b);
		}
		blank(lines);
	}

	private static void symbioteMoves(List<Component> lines) {
		head(lines, "projecthero.guide.symbiote.s.moves");
		// v0.17.5 moveset v3: R and G 1 s, every Z 8 s, Spike Surge on Z in Thorns form, Spike Nova on Shift+G, the grab without a limit
		symbioteRow(lines, "R", "tendril_strike", "1");
		symbioteRow(lines, "G", "spike_shot", "1");
		symbioteRow(lines, "R x3", "tendril_slam", "1"); // v0.17.5 moveset v2
		symbioteRow(lines, "X", "leap", "2");
		symbioteRow(lines, "X (air)", "dive_bomb", "6");
		symbioteRow(lines, "Z", "barrage", "8");
		symbioteRow(lines, "C", "maw_bite", "5");
		symbioteRow(lines, "V", "form", null);
		symbioteRow(lines, "", "blade", null);
		// v0.17.5 weapons: Axe, Mace and Whip come after the Blade in V's cycle, each with its own Z
		symbioteRow(lines, "", "axe", null);
		symbioteRow(lines, "", "mace", null);
		symbioteRow(lines, "", "whip", null);
		symbioteRow(lines, "", "spikes", null);
		symbioteRow(lines, "Z (Blade)", "blade_slash", "8");
		symbioteRow(lines, "Z (Axe)", "cleave", "8");
		symbioteRow(lines, "Z (Mace)", "ground_smash", "8");
		symbioteRow(lines, "Z (Whip)", "lash", "8");
		symbioteRow(lines, "Z (Thorns)", "spike_surge", "10");
		// v0.17.5 Symbiote Wings: double-tap Space in the air
		symbioteRow(lines, "Space x2 (air)", "wings", "20");
		blank(lines);
		// v0.17.5: the hold moves -- a tap fires on release, holding the key 0.4 s is the hold move
		head(lines, "projecthero.guide.symbiote.s.holds");
		para(lines, "projecthero.guide.symbiote.s.holds.body");
		symbioteRow(lines, "Hold R", "impaling_spear", "8");
		symbioteRow(lines, "Hold G", "spike_rain", "14");
		symbioteRow(lines, "Hold Z", "ground_eruption", "8");
		symbioteRow(lines, "Hold C", "devour", "20");
		symbioteRow(lines, "Hold V", "form_wheel", null);
		blank(lines);
		head(lines, "projecthero.guide.symbiote.s.combos");
		symbioteRow(lines, "Sneak+R", "tendril_sweep", "4");
		symbioteRow(lines, "Sneak+G", "spike_nova", "8");
		symbioteRow(lines, "Sneak+X", "grapple", "3");
		symbioteRow(lines, "Sneak+hold Z", "monster_form", "240"); // v0.17.5: the Monster form replaced Onslaught
		symbioteRow(lines, "Sneak+V", "shield", "toggle");
		symbioteRow(lines, "Sneak+C", "tendril_grab", "5");
		blank(lines);
		// v0.17.5: the Monster form's own moves (the normal kit is locked out while transformed)
		head(lines, "projecthero.guide.symbiote.s.monster");
		para(lines, "projecthero.guide.symbiote.s.monster.body");
		symbioteRow(lines, "R", "monster_swipe", "1");
		symbioteRow(lines, "G", "monster_pound", "6");
		symbioteRow(lines, "X", "monster_leap", "5");
		symbioteRow(lines, "Z", "monster_roar", "10");
		symbioteRow(lines, "C", "monster_devour", "8");
		symbioteRow(lines, "V", "monster_pull", "8");
		symbioteRow(lines, "Sneak+Z", "monster_end", null);
		blank(lines);
	}

	/**
	 * v0.16.1: Spider-Man's controls -- six keys, each with a tap / Shift / hold move (and what each does), then the key-free
	 * traversal and the web structures. Shared by the Spider-Man and Black Suit Spider-Man chapters.
	 */
	private static void spiderControls(List<Component> lines) {
		head(lines, "projecthero.guide.spider_man.controls");
		para(lines, "projecthero.guide.spider_man.controls.body");
		for (int i = 0; i < 6; i++) {
			char key = com.projecthero.mod.hero.AbilitySlot.byNumber(i + 1).defaultKey();
			String[] ids = {com.projecthero.mod.spider.SpiderMoves.TAP[i], com.projecthero.mod.spider.SpiderMoves.SHIFT[i],
					com.projecthero.mod.spider.SpiderMoves.HOLD[i]};
			String[] how = {"projecthero.guide.spider_man.how.tap", "projecthero.guide.spider_man.how.shift",
					"projecthero.guide.spider_man.how.hold"};
			for (int k = 0; k < 3; k++) {
				lines.add(Component.literal(" " + key + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable(how[k]).withStyle(ChatFormatting.DARK_GRAY))
						.append(Component.literal(" "))
						.append(Component.translatable("projecthero.spider_man.ability." + ids[k]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.spider_man.ability." + ids[k] + ".desc");
			}
		}
		blank(lines);
		head(lines, "projecthero.guide.spider_man.traversal");
		for (String t : new String[]{"swing", "flyer", "tricks", "dive", "zip_boost", "crawl", "wall_run", "perch", "stealth", "rope", "hang", "takedown", "perfect_dodge", "sounds", "cut"}) {
			// v0.16.2 (user): it was all grey and hard to read -- a gold title per entry, white text, a gap between
			lines.add(Component.literal("▸ ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.guide.spider_man.traversal." + t + ".title")
							.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
			lines.add(Component.translatable("projecthero.guide.spider_man.traversal." + t).withStyle(ChatFormatting.WHITE));
			blank(lines);
		}
		blank(lines);
		head(lines, "projecthero.guide.spider_man.webs");
		para(lines, "projecthero.guide.spider_man.webs.body");
		para(lines, "projecthero.guide.spider_man.webs.players"); // v0.18.11: every 4th web webs a player up
		para(lines, "projecthero.guide.spider_man.webs.struggle"); // v0.16.4: players struggle out of a cocoon
		blank(lines);
	}

	/** v0.16.2: the Spider-Man Suit v2 -- what it is, the keep-your-old-suit recipe, Web Wings and the Trip Mine. */
	private static void spiderSuitV2(List<Component> lines) {
		head(lines, "projecthero.guide.spider_man.suit_v2");
		para(lines, "projecthero.guide.spider_man.suit_v2.body");
		for (String t : new String[]{"recipe", "wings", "trip_mine"}) {
			bullet(lines, "projecthero.guide.spider_man.suit_v2." + t);
		}
		blank(lines);
		// v0.16.5 (user): the six film / comic suits and where to show them off
		head(lines, "projecthero.guide.spider_man.suits");
		para(lines, "projecthero.guide.spider_man.suits.body");
		for (String t : new String[]{"recipe", "display"}) {
			bullet(lines, "projecthero.guide.spider_man.suits." + t);
		}
		blank(lines);
	}

	private static void symbioteBlackSuitExtras(List<Component> lines) {
		// v0.16.2: the Hunger meter, then the six symbiote moves that replace Spider-Man's while suited
		head(lines, "projecthero.guide.symbiote.hunger");
		para(lines, "projecthero.guide.symbiote.hunger.body");
		for (String t : new String[]{"restrained", "bonded", "overdrive", "takeover"}) {
			bullet(lines, "projecthero.guide.symbiote.hunger.tier." + t);
		}
		blank(lines);
		head(lines, "projecthero.guide.symbiote.black_suit");
		para(lines, "projecthero.guide.symbiote.black_suit.intro");
		String[] moves = {com.projecthero.mod.symbiote.SymbioteBlackSuitAbilities.TENDRIL_LASH, com.projecthero.mod.symbiote.SymbioteBlackSuitAbilities.SPIKE_BURST, com.projecthero.mod.symbiote.SymbioteBlackSuitAbilities.CONSUME,
				com.projecthero.mod.symbiote.SymbioteBlackSuitAbilities.INK_SHROUD, com.projecthero.mod.symbiote.SymbioteBlackSuitAbilities.TAKE_OVER, com.projecthero.mod.symbiote.SymbioteBlackSuitAbilities.SLAM};
		char x = com.projecthero.mod.hero.AbilitySlot.byNumber(3).defaultKey();
		char z = com.projecthero.mod.hero.AbilitySlot.byNumber(4).defaultKey();
		char v = com.projecthero.mod.hero.AbilitySlot.byNumber(5).defaultKey();
		char c = com.projecthero.mod.hero.AbilitySlot.byNumber(6).defaultKey();
		String[] keys = {String.valueOf(x), "Sneak+" + x, "Sneak+hold " + z, "Sneak+" + v, "Hold " + v, "Sneak+" + c};
		String[] cooldowns = {"1.5", "6", "14", "12", null, "14"};
		for (int i = 0; i < moves.length; i++) {
			symbioteRow(lines, keys[i], moves[i], cooldowns[i]);
		}
		blank(lines);
	}

	private static void symbiotePassives(List<Component> lines, boolean normalHost) {
		head(lines, "projecthero.guide.symbiote.passives");
		for (String p : normalHost
				? new String[]{"suit_melee", "recovery", "protect", "resurrect", "falls", "arrows", "cloak", "predator", "claws", "diet", "squad", "pet", "vial"}
				: new String[]{"protect", "resurrect", "predator", "squad", "pet", "vial"}) {
			bullet(lines, "projecthero.guide.symbiote.s.passive." + p);
		}
		blank(lines);
	}

	private static void symbioteWeaknesses(List<Component> lines) {
		head(lines, "projecthero.guide.symbiote.weaknesses");
		bullet(lines, "projecthero.guide.symbiote.s.weakness.sonic");
		bullet(lines, "projecthero.guide.symbiote.s.weakness.fire");
		blank(lines);
	}

	private static void symbioteTips(List<Component> lines) {
		head(lines, "projecthero.guide.symbiote.s.tips");
		for (String t : new String[]{"carnage", "burn", "biomass"}) {
			bullet(lines, "projecthero.guide.symbiote.s.tip." + t);
		}
	}

	// The framing chapters are always added in this order by build(); the outline references them by
	// these indices. Powers follow, one per Powers.all() entry, at CHAPTER_POWER_BASE + registration
	// index.
	private static final int CH_OVERVIEW = 0;
	private static final int CH_MUTATION = 1;
	private static final int CH_STRUCTURES = 2;
	private static final int CH_DEVICES = 3;
	private static final int CH_COMBOS = 4;
	private static final int CH_THOR = 5;
	private static final int CH_IRON_MAN = 6;
	private static final int CH_SPIDER_MAN = 7;
	private static final int CH_MAX_STEEL = 8;
	private static final int CH_PUNISHER = 9;
	private static final int CH_GREEN_LANTERN = 10;
	private static final int CH_SYMBIOTE = 11;
	private static final int CH_ZOMBIE_RAID = 12;
	private static final int CH_SUPERVILLAIN_RAID = 13;
	private static final int CH_TITAN = 14;
	private static final int CH_SQUADS = 15;
	private static final int CH_WOLVERINE = 16;
	private static final int CH_TITAN_SHIFTER = 17;
	private static final int CH_ALL_MIGHT = 18;
	private static final int CH_ABYSSAL_BEHEMOTH = 19;
	private static final int CH_OATHBREAKER = 20;
	private static final int CH_HULK = 21;
	private static final int CH_DARKSEID_RAID = 22;
	private static final int CH_MOON_KNIGHT = 23;
	private static final int CH_SUPER_SOLDIER = 24;
	private static final int CH_KRYPTONIAN = 25;
	private static final int CH_HORDES = 26;
	private static final int CH_STARK_SORTER = 27;
	private static final int CH_SYNDICATE = 28; // v0.14.25
	private static final int CH_CARNAGE = 29; // v0.14.25
	private static final int CH_SENTINEL_PURGE = 30; // v0.15.1
	private static final int CH_ULTRON = 31; // v0.15.12
	private static final int CH_NOVA = 32; // v0.15.13
	private static final int CH_FROST_GIANTS = 33; // v0.16.1
	private static final int CH_ULTRON_CONTAGION = 34; // v0.16.1
	private static final int CH_GALACTUS = 35; // v0.16.1
	private static final int CH_CRIME = 36; // v0.16.2
	private static final int CH_CITY = 37; // v0.16.2 City part A: Cities
	private static final int CH_CITY_SERVICES = 38; // v0.16.2 City part B: City Services
	private static final int CH_GHOST_RIDER = 39; // v0.16.5
	private static final int CH_CYBORG = 40; // v0.16.5
	private static final int CH_BLUE_BEETLE = 41; // v0.16.5
	private static final int CH_LADYBUG = 42; // v0.16.6
	private static final int CH_CAT_NOIR = 43; // v0.16.6
	private static final int CH_RENA_ROUGE = 44; // v0.16.6
	private static final int CH_HAWK_MOTH = 45; // v0.16.6
	private static final int CH_CARAPACE = 46; // v0.16.6
	private static final int CH_PEGASUS = 47; // v0.16.6
	private static final int CH_QUIRKS = 48; // v0.16.7: the Quirks overview
	/**
	 * v0.16.7: one chapter per kit Quirk, in {@link com.projecthero.mod.quirk.Quirk#kitQuirks()} order (One For All, the eighth
	 * Quirk, is standalone: its chapter is the All Might one, {@link #CH_ALL_MIGHT}, so these indices stay put).
	 */
	private static final int CH_QUIRK_BASE = 49;
	/** v0.16.7: Viperion (after the Quirks, so their indices stay put). */
	private static final int CH_VIPERION = CH_QUIRK_BASE + com.projecthero.mod.quirk.Quirk.kitQuirks().length; // 56
	/** v0.17.1: the Falcon and the Silver Surfer (after Viperion, so every earlier index stays put). */
	private static final int CH_FALCON = CH_VIPERION + 1; // 57
	private static final int CH_SILVER_SURFER = CH_FALCON + 1; // 58
	/** v0.17.1: the Speed Force Speedster (after the Silver Surfer). */
	private static final int CH_SPEED_FORCE = CH_SILVER_SURFER + 1; // 59
	/** v0.17.1: Multimouse (after the Speed Force Speedster, so every earlier index stays put). */
	private static final int CH_MULTIMOUSE = CH_SPEED_FORCE + 1; // 60
	/** v0.17.1: the Omnitrix (after Multimouse, so every earlier index stays put). */
	private static final int CH_OMNITRIX = CH_MULTIMOUSE + 1; // 61
	/** v0.17.2: Stands -- Star Platinum (after the Omnitrix, so every earlier index stays put). */
	private static final int CH_STANDS = CH_OMNITRIX + 1; // 62
	/** v0.17.2: Queen Bee (after the Stands, so every earlier index stays put). */
	private static final int CH_QUEEN_BEE = CH_STANDS + 1; // 63
	private static final int CH_BLACK_PANTHER = CH_QUEEN_BEE + 1; // 64, v0.17.3
	private static final int CH_BEAM_CLASH = CH_BLACK_PANTHER + 1; // 65, v0.17.3
	private static final int CH_RYUKO = CH_BEAM_CLASH + 1; // 66, v0.17.3
	private static final int CH_UNDEAD = CH_RYUKO + 1; // 67, v0.17.3
	private static final int CH_SAIYAN = CH_UNDEAD + 1; // 68, v0.17.3
	private static final int CH_SPIN = CH_SAIYAN + 1; // 69, v0.17.3: the Spin (the Spin)
	private static final int CH_STARFIRE = CH_SPIN + 1; // 70, v0.17.3: Starfire (Teen Titans)
	private static final int CH_RAVEN = CH_STARFIRE + 1; // 71, v0.17.3: Raven (Teen Titans)
	private static final int CH_BEAST_BOY = CH_RAVEN + 1; // 72, v0.17.3: Beast Boy
	private static final int CH_SHAZAM = CH_BEAST_BOY + 1; // 73, v0.17.3: Shazam
	private static final int CH_DOCTOR_FATE = CH_SHAZAM + 1; // 74, v0.17.3: Doctor Fate
	private static final int CH_VISION = CH_DOCTOR_FATE + 1; // 75, v0.17.3: Vision (Marvel)
	/** v0.17.4: the Omnitrix's hidden Master Control page (only listed once the reader has woken it, {@link #masterControlRevealed}). */
	private static final int CH_MASTER_CONTROL = CH_VISION + 1; // 76
	private static final int CH_LOOT = CH_MASTER_CONTROL + 1; // 77, v0.17.5: Loot & Progression
	private static final int CH_HIDEOUTS = CH_LOOT + 1; // 78, v0.17.5: Villain Hideouts (Tier 3)
	private static final int CH_SENTRY = CH_HIDEOUTS + 1; // 79, v0.17.5: Sentry & the Void
	/** v0.17.5: Power Armour, a Secondary power (after Sentry, so every earlier index stays put). */
	private static final int CH_POWER_ARMOUR = CH_SENTRY + 1; // 80
	private static final int CHAPTER_POWER_BASE = CH_POWER_ARMOUR + 1; // 81

	/**
	 * v0.17.4: whether the reader may see the hidden Master Control page -- the client sets this to "the local player has woken
	 * Master Control once" ({@code Omnitrix.masterKnown}); the server never lists it.
	 */
	public static java.util.function.BooleanSupplier masterControlRevealed = () -> false;

	/**
	 * v0.17.5: the reader's own "what you have found" lines on the Master Control page (the known digits "_ 7 _ _ 3 _" and the
	 * hidden-alien codes) -- set by the client from its synced Omnitrix state; the server has none. The client calls
	 * {@link #refreshMasterControl} when they change.
	 */
	public static java.util.function.Supplier<List<Component>> masterControlLive = List::of;

	/** v0.17.7: the reader's own Valor lines on the Thor page -- set by the client from its synced Valor; the server has none. */
	public static java.util.function.Supplier<List<Component>> thorValorLive = List::of;

	/** v0.17.7: the reader's Valor changed -- rebuild the pages (the Thor chapter is built inline with the rest). */
	public static void refreshThor() {
		synchronized (HeroPackGuide.class) {
			chapters = null;
			searchText = null;
		}
	}

	/** v0.17.5: rebuilds the Master Control page (its found digits changed). */
	public static void refreshMasterControl() {
		List<Chapter> all = chapters;
		if (all != null && CH_MASTER_CONTROL < all.size()) {
			all.set(CH_MASTER_CONTROL, masterControlChapter());
			// v0.17.5 crash fix: the search cache held the OLD page's lines; a page that got shorter (fewer found codes after a
			// world switch, a reset code) made the next search read past its end -> IndexOutOfBoundsException in search()
			searchText = null;
		}
	}

	/**
	 * v0.17.5 (user: "change how master control is gained, it should be a random 6 number combination"): the note found inside the
	 * watch -- function mode and its controls, that the code is the wearer's own and comes out a digit at a time, what the reader
	 * has found so far, and a hint at the self-destruct easter egg.
	 */
	private static Chapter masterControlChapter() {
		return chapter("projecthero.guide.omnitrix.master", lines -> {
			lines.add(Component.translatable("projecthero.guide.omnitrix.master.tier").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.ITALIC));
			blank(lines);
			para(lines, "projecthero.guide.omnitrix.master.function");
			blank(lines);
			head(lines, "projecthero.guide.omnitrix.master.controls");
			for (String k : new String[] { "scroll", "middle", "back", "leave" }) {
				lines.add(Component.literal(" ").append(Component.translatable("projecthero.guide.omnitrix.master.key." + k).withStyle(ChatFormatting.GREEN))
						.append(Component.literal("  "))
						.append(Component.translatable("projecthero.guide.omnitrix.master.do." + k).withStyle(ChatFormatting.WHITE)));
			}
			blank(lines);
			para(lines, "projecthero.guide.omnitrix.master.code");
			blank(lines);
			para(lines, "projecthero.guide.omnitrix.master.finding");
			blank(lines);
			para(lines, "projecthero.guide.omnitrix.master.wrong");
			blank(lines);
			para(lines, "projecthero.guide.omnitrix.master.off");
			blank(lines);
			para(lines, "projecthero.guide.omnitrix.master.recal"); // v0.18.3: on the Recalibrated Omnitrix it opens the prototype aliens too
			blank(lines);
			head(lines, "projecthero.guide.omnitrix.master.found");
			List<Component> live = masterControlLive.get();
			if (live.isEmpty()) {
				para(lines, "projecthero.guide.omnitrix.master.found.none");
			} else {
				lines.addAll(live);
			}
			blank(lines);
			para(lines, "projecthero.guide.omnitrix.master.hidden");
			blank(lines);
			para(lines, "projecthero.guide.omnitrix.master.number");
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.omnitrix.master.sign").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.ITALIC));
		});
	}

	/** v0.17.4: a chapter the reader cannot see yet (left out of its category page and of search). */
	public static boolean hidden(int chapter) {
		if (heldBack(chapter)) {
			return true; // v0.18.2: held back from the public release (ReleaseGate)
		}
		if (chapter != CH_MASTER_CONTROL) {
			return false;
		}
		try {
			return !(com.projecthero.mod.omnitrix.OmnitrixFeature.enabled() && masterControlRevealed.getAsBoolean());
		} catch (RuntimeException e) {
			report("Master Control check", e); // v0.17.5: a client-state hiccup keeps the page hidden instead of crashing the book
			return true;
		}
	}

	/**
	 * v0.18.2: a chapter of a power held back from this release ({@code ReleaseGate.HELD_GUIDE_KEYS}: Rogue, Gambit, Adam
	 * Warlock, Arthur and Dino Charge) while the gate is off -- left out of the category pages, search and the Rebalance list.
	 */
	public static boolean heldBack(int chapter) {
		if (com.projecthero.mod.hero.ReleaseGate.HELD_GUIDE_KEYS.isEmpty()) {
			return false;
		}
		// v0.18.3: never call titleKey()/chapters() here while the book is being built -- build() asks heldBack() (through the
		// Rebalance chapter), so that recursed into build() until the stack overflowed. The five held-back chapters are found by
		// their fixed indices; any other chapter by title key once the book exists.
		String key = chapter == rogueChapterIndex() ? "projecthero.guide.rogue"
				: chapter == gambitChapterIndex() ? "projecthero.guide.gambit"
				: chapter == adamWarlockChapterIndex() ? "projecthero.guide.adam_warlock"
				: chapter == arthurChapterIndex() ? "projecthero.guide.arthur"
				: chapter == dinoChargeChapterIndex() ? "projecthero.guide.dino_charge"
				: chapter == viltrumInvasionChapterIndex() ? "projecthero.guide.viltrum_invasion" // v0.18.7 held back
				: chapter == doctorDoomChapterIndex() ? "projecthero.guide.doctor_doom" // v0.18.7 held back
				: chapter == astaChapterIndex() ? "projecthero.guide.asta" // v0.18.8 held back
				: chapter == luffyChapterIndex() ? "projecthero.guide.luffy" // v0.18.8 held back
				: chapters != null ? titleKey(chapter) : null;
		return com.projecthero.mod.hero.ReleaseGate.hidesGuideChapter(key);
	}

	private static List<Chapter> build() {
		List<Chapter> out = new ArrayList<>();

		out.add(chapter("projecthero.guide.overview", lines -> {
			para(lines, "projecthero.guide.overview.body");
			blank(lines);
			head(lines, "projecthero.guide.powerclass");
			// the number of mutations that can actually be obtained, so it follows Powers.ENABLED
			lines.add(Component.translatable("projecthero.guide.powerclass.body", Powers.mutations().size())
					.withStyle(ChatFormatting.GRAY));
			blank(lines);
			// v0.16.1: the projectheroUniquePowers gamerule
			head(lines, "projecthero.guide.unique_powers");
			para(lines, "projecthero.guide.unique_powers.body");
			// v0.18.2 (user): server tools -- per-dimension borders and dimension locks
			blank(lines);
			head(lines, "projecthero.guide.server_rules");
			para(lines, "projecthero.guide.server_rules.body");
			blank(lines);
			para(lines, "projecthero.guide.server_rules.border");
			blank(lines);
			para(lines, "projecthero.guide.server_rules.lock");
			// v0.16.6: the spawn-in callings
			blank(lines);
			head(lines, "projecthero.guide.spawn_callings");
			para(lines, "projecthero.guide.spawn_callings.body");
			blank(lines);
			head(lines, "projecthero.guide.controls.title");
			para(lines, "projecthero.guide.controls.body");
			for (AbilitySlot slot : AbilitySlot.values()) {
				lines.add(Component.literal("  " + slot.defaultKey() + "  ")
						.withStyle(ChatFormatting.GOLD)
						.append(Component.translatable(slot.keyBindingTranslationKey()).withStyle(ChatFormatting.WHITE))
						.append(Component.literal("  — " + slot.role()).withStyle(ChatFormatting.GRAY)));
			}
			lines.add(Component.translatable("projecthero.guide.controls.select").withStyle(ChatFormatting.GRAY));
			lines.add(Component.translatable("projecthero.guide.controls.utility2").withStyle(ChatFormatting.GRAY));
			lines.add(Component.translatable("projecthero.guide.controls.info").withStyle(ChatFormatting.GRAY));
			lines.add(Component.translatable("projecthero.guide.controls.squad").withStyle(ChatFormatting.GRAY));
			lines.add(Component.translatable("projecthero.guide.controls.flight_mode").withStyle(ChatFormatting.GRAY)); // v0.16.2
			// v0.14.16: every flight in the mod steers the same way now
			blank(lines);
			head(lines, "projecthero.guide.flight");
			para(lines, "projecthero.guide.flight.body");
			blank(lines);
			para(lines, "projecthero.guide.flight.speeds"); // v0.18.2: flight.FlightSpeeds
			blank(lines);
			para(lines, "projecthero.guide.flight.physics"); // v0.16.2: the , Flight Mode menu
			blank(lines);
			para(lines, "projecthero.guide.flight.hero_landing"); // v0.17.1: the shared superhero landing
			// v0.18.8 (user): the comma menu's Armour and Title tabs
			blank(lines);
			head(lines, "projecthero.guide.comma_menu");
			para(lines, "projecthero.guide.comma_menu.body");
			blank(lines);
			para(lines, "projecthero.guide.comma_menu.armour");
			blank(lines);
			para(lines, "projecthero.guide.comma_menu.title");
			for (String s : new String[] {"waypoints", "map", "markers"}) { // v0.18.11 (user)
				blank(lines);
				para(lines, "projecthero.guide.comma_menu." + s);
			}
			// v0.18.11 (user): a super suit changes your name
			blank(lines);
			head(lines, "projecthero.guide.hero_names");
			para(lines, "projecthero.guide.hero_names.body");
			blank(lines);
			para(lines, "projecthero.guide.hero_names.rules");
			blank(lines);
			para(lines, "projecthero.guide.hero_names.account");
		}));

		out.add(chapter("projecthero.guide.mutation", lines -> {
			para(lines, "projecthero.guide.mutation.body");
			blank(lines);
			para(lines, "projecthero.guide.mutation.capacity");
			blank(lines);
			para(lines, "projecthero.guide.mutation.research");
			blank(lines);
			para(lines, "projecthero.guide.mutation.notes"); // v0.15.11: 4 notes + a bottle = a serum
			blank(lines);
			para(lines, "projecthero.guide.mutation.random_serums");
		}));

		out.add(chapter("projecthero.guide.structures", lines -> {
			para(lines, "projecthero.guide.structures.body");
			para(lines, "projecthero.guide.structures.alarms"); // v0.17.7: guarded places run the alarm system (Loot & Progression)
			blank(lines);
			for (String s : new String[]{"research_facility", "meteor_impact", "power_station",
					"geological_site", "government_site", "hydrostatic_facility", "gamma_lab", "temple_of_khonshu"}) {
				lines.add(Component.translatable("projecthero.guide.structure." + s).withStyle(ChatFormatting.WHITE));
				para(lines, "projecthero.guide.structure." + s + ".desc");
			}
			// v0.17.7: the small world places (detailed in Loot & Progression)
			blank(lines);
			head(lines, "projecthero.guide.structures.places");
			para(lines, "projecthero.guide.structures.places.body");
			// v0.17.7: the Sky Fortress (Tier 4; detailed in Villain Hideouts)
			blank(lines);
			head(lines, "projecthero.guide.structures.sky_fortress");
			para(lines, "projecthero.guide.structures.sky_fortress.body");
			// v0.18.7: the Kree Warship (Tier 4; detailed in Villain Hideouts)
			blank(lines);
			head(lines, "projecthero.guide.structures.kree_warship");
			para(lines, "projecthero.guide.structures.kree_warship.body");
			// v0.17.7: the eight villain hideouts (three new: Gravebound Crypt, Carnage Nest, Oathbreaker Keep)
			blank(lines);
			head(lines, "projecthero.guide.structures.hideouts");
			para(lines, "projecthero.guide.structures.hideouts.body");
			// v0.17.7: the Ancient Temple (Tier 4 dungeon; full guide in Villain Hideouts)
			blank(lines);
			para(lines, "projecthero.guide.structures.temple");
			// v0.18.7: the Coral Temple of the Tide (underwater Tier 3; full guide in Villain Hideouts)
			blank(lines);
			head(lines, "projecthero.guide.structures.coral_temple");
			para(lines, "projecthero.guide.structures.coral_temple.body");
			// v0.18.11: the Temple of the Ten Rings (its trial is on Shang-Chi's page)
			blank(lines);
			head(lines, "projecthero.guide.structures.ten_rings_temple");
			para(lines, "projecthero.guide.structures.ten_rings_temple.body");
			head(lines, "projecthero.guide.structures.martial_dojo");
			para(lines, "projecthero.guide.structures.martial_dojo.body");
			// v0.18.7: the Abyssal Research Rig (Tier 4 underwater dungeon; full guide in Villain Hideouts)
			blank(lines);
			head(lines, "projecthero.guide.structures.abyssal_rig");
			para(lines, "projecthero.guide.structures.abyssal_rig.body");
			com.projecthero.mod.prison.PrisonGuide.addStructureLine(lines); // v0.18.7
			// v0.18.7: Leviathan's Graveyard (underwater Tier 4; full guide in Villain Hideouts)
			para(lines, "projecthero.guide.structures.leviathan");
			// v0.18.7: the Sunken Atlantean City (Tier 4 dungeon; full guide in Villain Hideouts)
			blank(lines);
			para(lines, "projecthero.guide.structures.sunken_city");
			blank(lines);
			// v0.18.7: Mephisto's Hell Gate (Tier 4 dungeon in the Nether; full guide in Villain Hideouts)
			para(lines, "projecthero.guide.structures.hell_gate");
		}));

		out.add(chapter("projecthero.guide.devices", lines -> {
			para(lines, "projecthero.guide.devices.body");
			blank(lines);
			for (String d : new String[]{"overloaded_redstone_coil", "experimental_light_projector",
					"unstable_gravity_plate", "geological_resonance_chamber", "molecular_compression_chamber",
					"mass_compression_chamber", "pressure_chamber", "hydrostatic_test_tank", "electromagnetic_coil"}) {
				lines.add(Component.translatable("block.projecthero." + d).withStyle(ChatFormatting.WHITE));
			}
			// v0.16.5 (user): the Mannequin and the ten-suit Wardrobe
			blank(lines);
			head(lines, "projecthero.guide.devices.wardrobe");
			para(lines, "projecthero.guide.devices.wardrobe.mannequin");
			para(lines, "projecthero.guide.devices.wardrobe.wardrobe");
			// v0.17.5 (user): the Target Dummy
			blank(lines);
			head(lines, "projecthero.guide.devices.target_dummy");
			para(lines, "projecthero.guide.devices.target_dummy.body");
			para(lines, "projecthero.guide.devices.target_dummy.stats");
			para(lines, "projecthero.guide.devices.target_dummy.controls");
			// v0.17.5 (user): backpacks
			blank(lines);
			head(lines, "projecthero.guide.devices.backpacks");
			para(lines, "projecthero.guide.devices.backpacks.body");
			para(lines, "projecthero.guide.devices.backpacks.tiers");
			para(lines, "projecthero.guide.devices.backpacks.wearing");
			para(lines, "projecthero.guide.devices.backpacks.bedroll"); // v0.18.3: bed slot + bedroll
		}));

		out.add(chapter("projecthero.guide.combos", lines -> {
			para(lines, "projecthero.guide.combos.body");
			blank(lines);
			for (String[] combo : COMBOS) {
				// hidden while either half is a switched-off mutation (Powers.ENABLED)
				if (!Powers.isEnabled(combo[1]) || !Powers.isEnabled(combo[2])) {
					continue;
				}
				lines.add(Component.literal("• ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.combo." + combo[0]).withStyle(ChatFormatting.GRAY)));
			}
		}));

		// Thor (v0.13.3 rewrite) -- brought up to the same tier-line / progression / controls / bulleted
		// passives structure every other Hero-Tier page already uses (see Wolverine above for the
		// clearest example of the pattern).
		out.add(chapter("projecthero.guide.thor", lines -> {
			lines.add(Component.translatable("projecthero.guide.thor.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.thor.body");
			blank(lines);
			head(lines, "projecthero.guide.thor.progression");
			// v0.17.7: Valor (earned unpowered) -> the crater -> a thunderstorm -> the Trial of Asgard (unpowered) -> the lift
			for (String step : new String[]{"valor", "find_hammer", "storm", "trial", "lift"}) {
				lines.add(Component.literal("  ↓  ").withStyle(ChatFormatting.DARK_GRAY)
						.append(Component.translatable("projecthero.guide.thor.step." + step).withStyle(ChatFormatting.WHITE)));
			}
			blank(lines);
			// v0.17.7: Valor, the crater and the Trial of Asgard, with the reader's own Valor (thorValorLive)
			head(lines, "projecthero.guide.thor.valor");
			lines.addAll(thorValorLive.get());
			for (String part : new String[]{"body", "sources", "unpowered"}) {
				para(lines, "projecthero.guide.thor.valor." + part);
			}
			blank(lines);
			head(lines, "projecthero.guide.thor.crater");
			para(lines, "projecthero.guide.thor.crater.body");
			blank(lines);
			head(lines, "projecthero.guide.thor.trial");
			for (String part : new String[]{"body", "unpowered", "boss", "rules"}) {
				para(lines, "projecthero.guide.thor.trial." + part);
			}
			blank(lines);
			para(lines, "projecthero.guide.thor.bind");
			blank(lines);
			head(lines, "projecthero.guide.thor.perks");
			for (String perk : new String[]{"melee", "hearts", "speed", "damage_reduction", "regen", "hammer_damage", "hud", "squad",
					"storm"}) { // v0.16.1: the thunderstorm buff
				lines.add(Component.literal("• ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.guide.thor.perk." + perk).withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			// v0.17.7 Cosmic revamp: the controls in four weapon states (the key table is ThorKit.moveId, the same the HUD shows)
			head(lines, "projecthero.guide.thor.states");
			para(lines, "projecthero.guide.thor.states.intro");
			blank(lines);
			head(lines, "projecthero.guide.thor.shared");
			para(lines, "projecthero.guide.thor.shared.r");
			for (String[] shared : new String[][]{ {"V", "storm_call"}, {"Shift+V", "god_of_thunder"}, {"N", "weapon_select"} }) {
				lines.add(Component.literal(" " + shared[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.thor.ability." + shared[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, shared[1].equals("weapon_select") ? "projecthero.guide.thor.ability.weapon_select"
						: "projecthero.guide.thor.move." + shared[1]);
			}
			com.projecthero.mod.hero.AbilitySlot[] keyOrder = {
					com.projecthero.mod.hero.AbilitySlot.SLOT_1, com.projecthero.mod.hero.AbilitySlot.SLOT_2,
					com.projecthero.mod.hero.AbilitySlot.SLOT_6, com.projecthero.mod.hero.AbilitySlot.SLOT_4,
					com.projecthero.mod.hero.AbilitySlot.SLOT_3 };
			for (com.projecthero.mod.power.ThorState st : com.projecthero.mod.power.ThorState.values()) {
				blank(lines);
				head(lines, "projecthero.guide.thor.state." + st.id);
				para(lines, "projecthero.guide.thor.state." + st.id + ".body");
				for (com.projecthero.mod.hero.AbilitySlot slot : keyOrder) {
					for (boolean shift : new boolean[]{ false, true }) {
						if (slot == com.projecthero.mod.hero.AbilitySlot.SLOT_1 && !shift) {
							continue; // R is the same everywhere (above)
						}
						String id = com.projecthero.mod.power.ThorKit.moveId(st, slot, shift);
						String key = (shift ? "Shift+" : "") + slot.defaultKey();
						lines.add(Component.literal(" " + key + "  ").withStyle(ChatFormatting.GOLD)
								.append(Component.translatable("projecthero.thor.ability." + id).withStyle(ChatFormatting.WHITE)));
						para(lines, "projecthero.guide.thor.move." + id);
					}
				}
			}
			blank(lines);
			head(lines, "projecthero.guide.thor.flight");
			para(lines, "projecthero.guide.thor.flight.body");
			para(lines, "projecthero.guide.thor.flight.storm"); // v0.18.5: the limited weapon-less storm flight
			para(lines, "projecthero.guide.thor.flight.landing"); // v0.17.1: hammer-first landing
			blank(lines);
			head(lines, "projecthero.guide.thor.armour");
			para(lines, "projecthero.guide.thor.armour.body");
			// v0.14.19: Stormbreaker -- recipe, the Nether forging, its two right-click powers, and that it is Thor's weapon
			blank(lines);
			head(lines, "projecthero.guide.thor.stormbreaker");
			// v0.15.1: "recall" -- Stormbreaker binds on first worthy carry and R calls it interchangeably with Mjolnir
			// v0.15.3: "dropped" -- Stormbreaker on the ground is a resting entity like Mjolnir
			// v0.17.7: "recipe" = the Stormbreaker Head, "forge" = the Star Forge, "branch" = the Living Branch, "finish"
			for (String part : new String[]{"intro", "recipe", "forge", "channel", "branch", "finish", "throw", "bifrost", "recall", "dropped", "weapon"}) {
				para(lines, "projecthero.guide.thor.stormbreaker." + part);
			}
			// v0.14.20: the Mjolnir / Stormbreaker 3-hit melee combo
			blank(lines);
			head(lines, "projecthero.guide.thor.combo");
			para(lines, "projecthero.guide.thor.combo.body");
			para(lines, "projecthero.guide.thor.combo.finisher");
			// v0.16.1: Mjolnir + Stormbreaker together -- the 4-hit dual combo and its Twin Thunder Strike finisher
			blank(lines);
			head(lines, "projecthero.guide.thor.dual");
			para(lines, "projecthero.guide.thor.dual.body");
			// v0.17.7: R puts the called weapon in the off hand (dual wielding without the juggling); thrown weapons leave the hand
			para(lines, "projecthero.guide.thor.dual.call");
			para(lines, "projecthero.guide.thor.dual.thrown");
			para(lines, "projecthero.guide.thor.dual.twin_thunder");
			// v0.17.7 Thor x Super Soldier: lending Mjolnir / Stormbreaker to a Super Soldier squadmate, and calling it back
			blank(lines);
			head(lines, "projecthero.guide.thor.lend");
			para(lines, "projecthero.guide.thor.lend.body");
			para(lines, "projecthero.guide.thor.lend.recall");
			para(lines, "projecthero.guide.thor.lend.rules");
			// v0.16.1: the thunderstorm buff
			blank(lines);
			head(lines, "projecthero.guide.thor.storm");
			para(lines, "projecthero.guide.thor.storm.body");
		}));

		out.add(chapter("projecthero.guide.iron_man", lines -> {
			lines.add(Component.translatable("projecthero.guide.iron_man.tier").withStyle(ChatFormatting.DARK_AQUA));
			para(lines, "projecthero.guide.iron_man.body");
			blank(lines);
			head(lines, "projecthero.guide.iron_man.progression");
			// v0.16.1 comic rework: the nine-Mark linear progression
			// v0.16.7 (user): Era I (the Gantry Age) first, then the later suits
			for (String step : new String[]{"arc_reactor", "tony_stark", "mark_1", "fabricator", "mark_1_v2", "mark_iii",
					"mark_4", "mark_v", "mark_2", "mark_6", "mark_vii", "mark_9", "mark_8", "mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2", "mark_16", "mark_17", "mark_18", "mark_19", "mark_20"}) {
				if (com.projecthero.mod.ironman.suit.EraThree.hidden(step)) {
					continue; // v0.18.11: Era III is held back from public builds
				}
				lines.add(Component.literal("  ↓  ").withStyle(ChatFormatting.DARK_GRAY)
						.append(Component.translatable("projecthero.guide.iron_man.step." + step).withStyle(ChatFormatting.WHITE)));
			}
			blank(lines);
			para(lines, "projecthero.guide.iron_man.recipes");
			para(lines, "projecthero.guide.iron_man.controls");
			head(lines, "projecthero.guide.iron_man.h_key"); // v0.18.11 (user): helmet, getting in and out, calling
			para(lines, "projecthero.guide.iron_man.h_key.body");
			// v0.16.7 (user): Era I -- the Gantry Age, reactor energy, the emergency eject, the Stark Workbench
			for (String section : new String[]{"era1", "era1_sneak_c", "era1_energy", "era1_eject", "workbench"}) {
				head(lines, "projecthero.guide.iron_man." + section);
				para(lines, "projecthero.guide.iron_man." + section + ".body");
			}
			// v0.16.1 comic rework: integrity is the resource, every key is tap / Shift
			head(lines, "projecthero.guide.iron_man.comic");
			para(lines, "projecthero.guide.iron_man.comic.body");
			para(lines, "projecthero.guide.iron_man.comic.integrity");
			para(lines, "projecthero.guide.iron_man.comic.armoury"); // v0.17.7 (user): the unified kit of the Mk 2, 3, 6, 7, 8, 9
			// v0.14.21: the animated suit-up / platform / pod / suitcase
			head(lines, "projecthero.guide.iron_man.suit_up");
			para(lines, "projecthero.guide.iron_man.suit_up.body");
			// v0.15.11: C with a suit in the pack = putting it on by hand (Mark 1 cave build, Marks 2-7 workshop build)
			head(lines, "projecthero.guide.iron_man.hand_build");
			para(lines, "projecthero.guide.iron_man.hand_build.body");
			// v0.15.15: C to take a Mark 1-7 off (Mark 1 by hand; v0.15.19: Marks 2-7 by hand too, with the wrench)
			head(lines, "projecthero.guide.iron_man.suit_down");
			para(lines, "projecthero.guide.iron_man.suit_down.body");
			head(lines, "projecthero.guide.iron_man.screens"); // v0.14.21 UI redesign
			para(lines, "projecthero.guide.iron_man.screens.body");
			head(lines, "projecthero.guide.iron_man.part_damage"); // v0.18.12 (user): weaker, never off
			for (String part : new String[]{"body", "effects", "repair"}) {
				para(lines, "projecthero.guide.iron_man.part_damage." + part);
			}
			// v0.14.26: scanner, Mark III targeting, I-key spec sheet, auto-feed, the Stark cookers
			for (String section : new String[]{"scanner", "targeting", "target_filter", "spec_sheet", "auto_feed", "furnaces",
					"mark_1", "mark_1_v2", "mark_2", "mark_iii", "mark_4", "mark_v", "mark_6", "mark_vii", "mark_9", "mark_8", "era3", "mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2", "era4", "extremis", "mark_16", "mark_17", "mark_18", "mark_19", "mark_20", "platform", "gantry", "combat", "jarvis",
					"sentry", "suit_orders", "suit_storage", "suit_jobs", "house_party_protocol", "armour_rules", "micro_repeaters"}) {
				if (com.projecthero.mod.ironman.suit.EraThree.hidden(section) || "era3".equals(section) && com.projecthero.mod.ironman.suit.EraThree.hidden()) {
					continue; // v0.18.11
				}
				// v0.17.7: Remote Pilot removed // v0.17.7: Protocol Phoenix removed // v0.17.7: Stark Glasses / Colantotte Bracelets removed // v0.17.7: + Subdermal Micro-Repeaters // v0.15.9: + Mark 8, Sentry Mode; // v0.14.29: + Mark 4 / 5 / 6 / 7, combat, JARVIS, remote pilot; v0.15.1: + armour rules; v0.15.2: + Stark Glasses, Protocol Phoenix; v0.15.4: + Stark Gantry, Colantotte Bracelets
				head(lines, "projecthero.guide.iron_man." + section);
				// v0.17.7 (user): a suit's section is the same page the I key shows in that suit -- era, intro, stats, every key with its
				// numbers and description, passives, getting / wearing it, the HUD and tips (IronManSuitPage, built from the suit's data)
				com.projecthero.mod.ironman.suit.IronManSuit suitPage = com.projecthero.mod.ironman.suit.IronManSuits.byId(section);
				if (suitPage != null && com.projecthero.mod.ironman.ability.IronManComicKit.kit(section) != null) {
					lines.addAll(com.projecthero.mod.ironman.ui.IronManSuitPage.guide(suitPage));
					blank(lines);
					continue;
				}
				para(lines, "projecthero.guide.iron_man." + section + ".body");
				if ("target_filter".equals(section)) { // v0.18.12
					para(lines, "projecthero.guide.iron_man.target_filter.how");
				}
			}
			head(lines, "projecthero.guide.iron_man.upgrade"); // v0.18.11: Ben 10's Upgrade in your suit
			para(lines, "projecthero.guide.iron_man.upgrade.body");
			para(lines, "projecthero.guide.iron_man.upgrade.standing");
			para(lines, "projecthero.guide.iron_man.upgrade.limits");
		}));

		// Spider-Man. Sits with the other Hero Classes rather than with the 27 mutations, because that
		// is what it is -- but its progression starts inside the mutation system, so the entry spells
		// out the whole path from serum to Hero Class in one place.
		out.add(chapter("projecthero.guide.spider_man", lines -> {
			lines.add(Component.translatable("projecthero.guide.spider_man.tier").withStyle(ChatFormatting.DARK_RED));
			para(lines, "projecthero.guide.spider_man.body");
			blank(lines);
			head(lines, "projecthero.guide.spider_man.progression");
			for (String step : new String[]{"adhesion", "mutagen", "evolve"}) {
				lines.add(Component.literal("  ↓  ").withStyle(ChatFormatting.DARK_GRAY)
						.append(Component.translatable("projecthero.guide.spider_man.step." + step).withStyle(ChatFormatting.WHITE)));
			}
			blank(lines);
			spiderControls(lines); // v0.16.1: the 18-move kit, traversal and the web structures
			spiderSuitV2(lines); // v0.16.2: the Suit v2 -- recipe, Web Wings, Trip Mine
			head(lines, "projecthero.guide.spider_man.passives");
			for (String p : new String[]{"sense", "dodge", "arrows", "crawl", "ceiling", "wall_leap",
					"double_jump", "super_jump", "strength", "agility", "fall", "reserve"}) {
				lines.add(Component.literal(" • ").append(
						Component.translatable("projecthero.guide.spider_man.passive." + p)).withStyle(ChatFormatting.GRAY));
			}
			blank(lines);
			para(lines, "projecthero.guide.spider_man.swinging");
			para(lines, "projecthero.guide.spider_man.reserve");
		}));
		// Max Steel -- Hero Tier. Max McGrath bonded with the Ultralink Steel: T.U.R.B.O. Energy, a
		// nanotech suit, and (v0.17.7 revamp) eight Turbo Modes picked on the hold-V wheel.
		out.add(chapter("projecthero.guide.max_steel", lines -> {
			lines.add(Component.translatable("projecthero.guide.max_steel.tier").withStyle(ChatFormatting.DARK_AQUA));
			para(lines, "projecthero.guide.max_steel.body");
			blank(lines);
			head(lines, "projecthero.guide.max_steel.progression");
			para(lines, "projecthero.guide.max_steel.step.find");
			para(lines, "projecthero.guide.max_steel.step.bond");
			blank(lines);
			head(lines, "projecthero.guide.max_steel.energy");
			para(lines, "projecthero.guide.max_steel.energy.body");
			blank(lines);
			head(lines, "projecthero.guide.max_steel.suit");
			para(lines, "projecthero.guide.max_steel.suit.body");
			blank(lines);
			head(lines, "projecthero.guide.max_steel.controls");
			para(lines, "projecthero.guide.max_steel.wheel"); // v0.17.7 revamp: hold V = the Turbo Mode wheel
			lines.add(Component.literal(" R  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.max_steel.ability.turbo_blast").withStyle(ChatFormatting.WHITE)));
			para(lines, "projecthero.guide.max_steel.ability.turbo_blast");
			String[] keys = { "G", "X", "Z", "C", "V" };
			for (com.projecthero.mod.maxsteel.MaxSteelMode mode : com.projecthero.mod.maxsteel.MaxSteelMode.WHEEL) {
				blank(lines);
				lines.add(Component.translatable("hud.projecthero.max_steel.mode_row." + mode.lower()).withStyle(ChatFormatting.AQUA));
				para(lines, "screen.projecthero.max_steel.mode_wheel.desc." + mode.lower());
				String[] moves = com.projecthero.mod.maxsteel.MaxSteelKit.moves(mode);
				for (int i = 0; i < moves.length; i++) {
					lines.add(Component.literal(" " + (i == 4 ? "tap V" : keys[i]) + "  ").withStyle(ChatFormatting.GOLD)
							.append(Component.translatable("projecthero.max_steel.ability." + moves[i]).withStyle(ChatFormatting.WHITE)));
					para(lines, "projecthero.guide.max_steel.move." + moves[i]);
				}
			}
			blank(lines);
			head(lines, "projecthero.guide.max_steel.hud");
			para(lines, "projecthero.guide.max_steel.hud.body");
			blank(lines);
			head(lines, "projecthero.guide.max_steel.passives");
			para(lines, "projecthero.guide.max_steel.passives.body");
			blank(lines);
			head(lines, "projecthero.guide.max_steel.emergency");
			para(lines, "projecthero.guide.max_steel.emergency.body");
		}));

		// Punisher -- Hero Tier. A trained human: firearms, explosives, tactical gear. Earned through
		// Vigilante Training, not an accident.
		out.add(chapter("projecthero.guide.punisher", lines -> {
			lines.add(Component.translatable("projecthero.guide.punisher.tier").withStyle(ChatFormatting.DARK_GRAY));
			para(lines, "projecthero.guide.punisher.body");
			blank(lines);
			head(lines, "projecthero.guide.punisher.progression");
			para(lines, "projecthero.guide.punisher.step.safehouse");
			para(lines, "projecthero.guide.punisher.step.training");
			blank(lines);
			head(lines, "projecthero.guide.punisher.weapons");
			for (String w : new String[]{"punisher_pistol", "punisher_assault_rifle",
					"punisher_shotgun", "punisher_sniper"}) {
				lines.add(Component.translatable("item.projecthero." + w).withStyle(ChatFormatting.WHITE));
			}
			para(lines, "projecthero.guide.punisher.ammo");
			blank(lines);
			head(lines, "projecthero.guide.punisher.controls");
			// v0.15.18: the new kit -- every key has a Shift move with its own cooldown; N opens the satchel
			para(lines, "projecthero.guide.punisher.controls.note");
			for (String[] row : new String[][] {
					{ "R", "mark" }, { "Shift+R", "threat" }, { "G", "strike" }, { "Shift+G", "kick" },
					{ "Z", "grenade" }, { "Shift+Z", "warzone" }, { "X", "roll" }, { "Shift+X", "advance" },
					{ "C", "smoke" }, { "Shift+C", "flashbang" }, { "V", "weapon" }, { "N", "satchel" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.guide.punisher.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
			}
			blank(lines);
			// v0.15.18: V = Weapon Ability, one move (and a Shift move) per gun
			head(lines, "projecthero.guide.punisher.weapon_ability");
			para(lines, "projecthero.guide.punisher.weapon_ability.body");
			for (String w : new String[]{"pistol", "shotgun", "rifle", "sniper"}) {
				para(lines, "projecthero.guide.punisher.weapon_ability." + w);
			}
			blank(lines);
			head(lines, "projecthero.guide.punisher.passives");
			para(lines, "projecthero.guide.punisher.passives.body");
			blank(lines);
			// v0.13.11: Punisher + Symbiote = Agent Venom
			head(lines, "projecthero.guide.agent_venom");
			para(lines, "projecthero.guide.agent_venom.body");
			for (String[] row : new String[][] { { "H", "suit" }, { "Sneak+X", "agent_venom_tendril_swing" },
					{ "Sneak+Z", "agent_venom_tendril_snatch" }, { "Sneak+V", "agent_venom_unleashed" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.agent_venom.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.agent_venom.ability." + row[1] + ".desc");
			}
			head(lines, "projecthero.guide.agent_venom.passives");
			para(lines, "projecthero.guide.agent_venom.passives.body");
			blank(lines);
			para(lines, "projecthero.guide.punisher.crafting");
		}));

		// Green Lantern -- Hero Tier. The "toolbox" hero: a bonded Power Ring, a 10,000-point Ring
		// Charge resource, controlled flight, hard-light constructs, ranged attacks and shielding.
		out.add(chapter("projecthero.guide.green_lantern", lines -> {
			lines.add(Component.translatable("projecthero.guide.green_lantern.tier").withStyle(ChatFormatting.GREEN));
			para(lines, "projecthero.guide.green_lantern.body");
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.progression");
			para(lines, "projecthero.guide.green_lantern.step.find");
			para(lines, "projecthero.guide.green_lantern.step.trial");
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.charge");
			para(lines, "projecthero.guide.green_lantern.charge.body");
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.flight");
			para(lines, "projecthero.guide.green_lantern.flight.body");
			para(lines, "projecthero.guide.green_lantern.flight.landing"); // v0.17.1: the ring-fist superhero landing
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.air_tank");
			para(lines, "projecthero.guide.green_lantern.air_tank.body");
			head(lines, "projecthero.guide.green_lantern.dome_model"); // v0.15.1
			para(lines, "projecthero.guide.green_lantern.dome_model.body");
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.suits"); // v0.15.15: N suit screen
			para(lines, "projecthero.guide.green_lantern.suits.body");
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.controls");
			// v0.14.3: H (Giant Hand) and N (dismiss / take off the ring) joined the kit
			for (String slot : new String[]{"R", "G", "X", "Z", "V", "C", "H", "N"}) {
				String key = switch (slot) {
					case "R" -> "ring_bolt"; case "G" -> "construct_fist"; case "X" -> "oath";
					case "Z" -> "shield"; case "V" -> "giant_hand"; case "H" -> "suit"; // v0.15.15 swap
					case "N" -> "dismiss"; // v0.15.15 gl2: was swallowed by the comment above (N showed the construct text)
					default -> "construct";
				};
				lines.add(Component.literal(" " + slot + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.guide.green_lantern.ability." + key).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.guide.green_lantern.ability." + key + ".desc");
			}
			blank(lines);
			// v0.17.1 revamp: the Construct Menu, Lantern Ranks and every construct the ring can make
			head(lines, "projecthero.guide.green_lantern.menu");
			para(lines, "projecthero.guide.green_lantern.menu.body");
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.ranks");
			para(lines, "projecthero.guide.green_lantern.ranks.body");
			for (int r = 1; r <= com.projecthero.mod.greenlantern.GreenLanternRanks.MAX_RANK; r++) {
				lines.add(Component.literal(" " + r + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable(com.projecthero.mod.greenlantern.GreenLanternRanks.nameKey(r)).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.guide.green_lantern.ranks." + r);
			}
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.constructs");
			para(lines, "projecthero.guide.green_lantern.constructs.body");
			for (com.projecthero.mod.greenlantern.bind.GreenLanternBinding.Section sec
					: com.projecthero.mod.greenlantern.bind.GreenLanternBinding.Section.values()) {
				lines.add(Component.translatable(sec.translationKey()).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
				for (com.projecthero.mod.greenlantern.bind.GreenLanternBinding.Entry e
						: com.projecthero.mod.greenlantern.bind.GreenLanternBinding.all()) {
					if (e.section() != sec) {
						continue;
					}
					lines.add(Component.literal(" ").append(Component.translatable(e.nameKey()).withStyle(ChatFormatting.WHITE))
							.append(Component.translatable(e.hold() ? "projecthero.guide.green_lantern.entry_hold" : "projecthero.guide.green_lantern.entry_tap")
									.withStyle(ChatFormatting.DARK_GRAY)));
					para(lines, e.descKey());
					if (e.type() != null) {
						lines.add(greenLanternNumbers(e.type())); // v0.18.11: points, cost, upkeep and cooldown, straight from the code
					}
				}
			}
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.survival"); // v0.17.1: chest, scaffold tower, item net, tunneller
			para(lines, "projecthero.guide.green_lantern.survival.body");
			head(lines, "projecthero.guide.green_lantern.mech"); // v0.17.1: the Hard-Light Mech
			para(lines, "projecthero.guide.green_lantern.mech.body");
			head(lines, "projecthero.guide.green_lantern.mech_combos"); // v0.17.1: Giga Drill + Hard-Light Katana
			para(lines, "projecthero.guide.green_lantern.mech_combos.body");
			head(lines, "projecthero.guide.green_lantern.drone"); // v0.17.1: the Hard-Light Drone
			para(lines, "projecthero.guide.green_lantern.drone.body");
			head(lines, "projecthero.guide.green_lantern.gateway"); // v0.17.1: the Hard-Light Gateway + ring waypoints
			para(lines, "projecthero.guide.green_lantern.gateway.body");
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.sniper"); // v0.16.1
			para(lines, "projecthero.guide.green_lantern.sniper.body");
			head(lines, "projecthero.guide.green_lantern.vehicles"); // v0.17.1: Carry Platform -> Car -> Jet
			para(lines, "projecthero.guide.green_lantern.vehicles.body");
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.battery");
			para(lines, "projecthero.guide.green_lantern.battery.body");
			// v0.17.1: Construct Combos, construct durability, the ring's voice
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.combos");
			para(lines, "projecthero.guide.green_lantern.combos.body");
			for (com.projecthero.mod.greenlantern.GreenLanternCombos.Combo c : com.projecthero.mod.greenlantern.GreenLanternCombos.Combo.values()) {
				Component opener = Component.translatable("projecthero.guide.green_lantern.combos.move." + c.opener.name().toLowerCase(java.util.Locale.ROOT));
				Component finisher = c.finisher == null ? Component.translatable("projecthero.guide.green_lantern.combos.pin_wall")
						: Component.translatable("projecthero.guide.green_lantern.combos.move." + c.finisher.name().toLowerCase(java.util.Locale.ROOT));
				lines.add(Component.literal(" ").append(Component.translatable(c.nameKey()).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
						.append(Component.literal("  "))
						.append(Component.translatable("projecthero.guide.green_lantern.combos.entry", opener, finisher)
								.withStyle(ChatFormatting.WHITE)));
				para(lines, c.descKey());
			}
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.durability");
			para(lines, "projecthero.guide.green_lantern.durability.body");
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.ring_voice");
			para(lines, "projecthero.guide.green_lantern.ring_voice.body");
			// v0.17.1 Ring Auto-Protection
			blank(lines);
			head(lines, "projecthero.guide.green_lantern.auto_protect");
			para(lines, "projecthero.guide.green_lantern.auto_protect.body");
			for (String id : new String[] { "death_save", "fall_cushion", "air_bubble", "heat_shell", "blind_side" }) {
				bullet(lines, "projecthero.guide.green_lantern.auto_protect." + id);
			}
		}));

		// The Symbiote -- not a Hero Class of its own like the other four: any player can bond with it,
		// and which host variant they get is derived live from whether they also hold Spider-Man or the
		// Punisher. Sits with the other Hero-Tier chapters because that is what pressing I shows.
		// v0.15.15: restructured into the same short sections as the I-key pages (see symbioteNormalHostChapter).
		out.add(chapter("projecthero.guide.symbiote", lines -> {
			lines.add(Component.translatable("projecthero.guide.symbiote.tier").withStyle(ChatFormatting.LIGHT_PURPLE));
			para(lines, "projecthero.guide.symbiote.overview");
			blank(lines);
			symbioteHowToGet(lines);
			head(lines, "projecthero.guide.symbiote.hosts");
			para(lines, "projecthero.guide.symbiote.host.normal");
			para(lines, "projecthero.guide.symbiote.host.spider_man");
			para(lines, "projecthero.guide.symbiote.host.agent_venom");
			blank(lines);
			symbioteSuit(lines);
			symbioteBiomass(lines);
			para(lines, "projecthero.guide.symbiote.controls.body");
			symbioteMoves(lines);
			symbioteBlackSuitExtras(lines);
			symbiotePassives(lines, true);
			symbioteWeaknesses(lines);
			// v0.14.4: infested animals and Symbiote Pets
			head(lines, "projecthero.guide.symbiote.creatures");
			para(lines, "projecthero.guide.symbiote.creatures.wild");
			para(lines, "projecthero.guide.symbiote.creatures.pet");
			para(lines, "projecthero.guide.symbiote.creatures.form"); // v0.14.4 pet hosts
			para(lines, "projecthero.guide.symbiote.creatures.powers");
			para(lines, "projecthero.guide.symbiote.creatures.release");
			blank(lines);
			symbioteTips(lines);
		}));

		// World events. Written here rather than in a separate book so there is exactly one in-game
		// reference for the whole mod (spec section 38/58: integrate, do not build a second encyclopedia).
		out.add(chapter("projecthero.guide.zombie_raid", lines -> {
			para(lines, "projecthero.guide.zombie_raid.body");
			blank(lines);
			for (String section : new String[]{"curse", "sources", "waves", "bosses", "rewards", "trophies", "crafting", "repeat"}) { // v0.14.4: + trophies
				head(lines, "projecthero.guide.zombie_raid." + section);
				para(lines, "projecthero.guide.zombie_raid." + section + ".body");
				blank(lines);
			}
		}));

		out.add(chapter("projecthero.guide.supervillain_raid", lines -> {
			para(lines, "projecthero.guide.supervillain_raid.body");
			blank(lines);
			for (String section : new String[]{"spy", "mark", "prepare", "waves", "villain", "rewards"}) {
				head(lines, "projecthero.guide.supervillain_raid." + section);
				para(lines, "projecthero.guide.supervillain_raid." + section + ".body");
				blank(lines);
			}
		}));

		// The Titan (v0.10.18) -- a rare wilderness encounter, not part of the scripted raid events
		// above, so it gets its own short entry rather than a subsection of Zombie Raid.
		out.add(chapter("projecthero.guide.titan", lines -> {
			para(lines, "projecthero.guide.titan.body");
			blank(lines);
			// v0.14.4: "moves" (every attack and its tell, incl. Leaping Slam / Grave Roar) and "threat" (aggro).
			for (String section : new String[]{"tell", "fight", "moves", "threat", "rewards"}) {
				head(lines, "projecthero.guide.titan." + section);
				para(lines, "projecthero.guide.titan." + section + ".body");
				blank(lines);
			}
		}));

		// Squads (v0.10.10). Sits between the world events and the powers because it is the thing that
		// makes the rest of the mod playable together: almost every ability in here is an area attack.
		out.add(chapter("projecthero.guide.squads", lines -> {
			para(lines, "projecthero.guide.squads.body");
			blank(lines);
			para(lines, "projecthero.guide.squads.pets"); // v0.15.11: squadmates' pets are safe too
			blank(lines);
			// v0.17.5: knockdowns and reviving
			head(lines, "projecthero.guide.squads.knockdown");
			para(lines, "projecthero.guide.squads.knockdown.body");
			blank(lines);
			para(lines, "projecthero.guide.squads.knockdown.revive");
			blank(lines);
			para(lines, "projecthero.guide.squads.knockdown.rules");
			blank(lines);
			head(lines, "projecthero.guide.squads.commands");
			para(lines, "projecthero.guide.squads.commands.body");
			blank(lines);
			head(lines, "projecthero.guide.squads.menu");
			para(lines, "projecthero.guide.squads.menu.body");
		}));

		// Wolverine (v0.12.1; v0.18.2 revamp: the X-Gene, then the Adamantium Chamber) -- Hero Tier. Appended after Squads so the
		// fixed framing-chapter indices above stay put; the index links it under Heroes.
		out.add(chapter("projecthero.guide.wolverine", lines -> {
			lines.add(Component.translatable("projecthero.guide.wolverine.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.wolverine.body");
			blank(lines);
			head(lines, "projecthero.guide.wolverine.progression");
			para(lines, "projecthero.guide.wolverine.step.prereq");
			para(lines, "projecthero.guide.wolverine.step.serum");
			blank(lines);
			head(lines, "projecthero.guide.wolverine.chamber");
			para(lines, "projecthero.guide.wolverine.chamber.recipe");
			para(lines, "projecthero.guide.wolverine.chamber.body");
			blank(lines);
			head(lines, "projecthero.guide.wolverine.tiers");
			para(lines, "projecthero.guide.wolverine.tiers.body");
			blank(lines);
			head(lines, "projecthero.guide.wolverine.claws");
			para(lines, "projecthero.guide.wolverine.claws.body");
			blank(lines);
			head(lines, "projecthero.guide.wolverine.suit");
			para(lines, "projecthero.guide.wolverine.suit.body");
			blank(lines);
			head(lines, "projecthero.guide.wolverine.death");
			para(lines, "projecthero.guide.wolverine.death.body");
			blank(lines);
			head(lines, "projecthero.guide.wolverine.controls");
			for (String slot : new String[]{"R", "G", "X", "Z", "V", "C"}) {
				String key = switch (slot) {
					case "R" -> "claw_rush"; case "G" -> "impale"; case "X" -> "claw_dash";
					case "Z" -> "berserker_barrage"; case "V" -> "frenzy"; default -> "berserker_rage";
				};
				// v0.16.1: every key has a Shift move (Sneak + the key), with its own cooldown
				String shift = switch (slot) {
					case "R" -> "rising_uppercut"; case "G" -> "whirlwind"; case "X" -> "pounce";
					case "Z" -> "adamantium_execution"; case "V" -> "bleed_flurry"; default -> "feral_roar";
				};
				lines.add(Component.literal(" " + slot + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.wolverine.ability." + key).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.guide.wolverine.ability." + key);
				lines.add(Component.literal(" Shift+" + slot + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.wolverine.ability." + shift).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.guide.wolverine.ability." + shift);
			}
			lines.add(Component.literal(" H  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.guide.wolverine.toggle").withStyle(ChatFormatting.WHITE)));
			lines.add(Component.literal(" N  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.guide.wolverine.sniff").withStyle(ChatFormatting.WHITE)));
			lines.add(Component.literal(" N  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.guide.wolverine.focus").withStyle(ChatFormatting.WHITE)));
			lines.add(Component.literal(" Shift+N  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.guide.wolverine.track").withStyle(ChatFormatting.WHITE)));
			// v0.13.9: the mouse buttons with the claws out
			lines.add(Component.literal(" LMB  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.guide.wolverine.lmb").withStyle(ChatFormatting.WHITE)));
			lines.add(Component.literal(" RMB  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.guide.wolverine.rmb").withStyle(ChatFormatting.WHITE)));
			blank(lines);
			head(lines, "projecthero.guide.wolverine.passives");
			para(lines, "projecthero.guide.wolverine.passives.body");
			blank(lines);
			head(lines, "projecthero.guide.wolverine.emergency");
			para(lines, "projecthero.guide.wolverine.emergency.body");
		}));

		// Titan Shifter (v0.12.31) -- Hero Tier. Appended after Wolverine so every earlier index stays put.
		out.add(chapter("projecthero.guide.titan_shifter", lines -> {
			lines.add(Component.translatable("projecthero.guide.titan_shifter.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.titan_shifter.body");
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.progression");
			para(lines, "projecthero.guide.titan_shifter.step.serum");
			para(lines, "projecthero.guide.titan_shifter.step.command"); // v0.18.7: the operator grant's Titan menu
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.transform");
			para(lines, "projecthero.guide.titan_shifter.transform.body");
			blank(lines);
			// v0.17.5 (user): Titan charges
			head(lines, "projecthero.guide.titan_shifter.charges");
			para(lines, "projecthero.guide.titan_shifter.charges.body");
			para(lines, "projecthero.guide.titan_shifter.charges.counts");
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.energy");
			para(lines, "projecthero.guide.titan_shifter.energy.body");
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.emergency");
			para(lines, "projecthero.guide.titan_shifter.emergency.body");
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.controls");
			lines.add(Component.literal(" H  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.guide.titan_shifter.shift_key").withStyle(ChatFormatting.WHITE)));
			// v0.16.7 (user, Titan revamp): the keys every Titan shares; each Titan's own moves follow
			for (String slot : new String[]{"R", "G", "X", "Z", "V", "Shift+V", "C", "Shift+C"}) {
				String key = switch (slot) {
					case "R" -> "punch"; case "G" -> "heavy_smash"; case "X" -> "leap"; case "Z" -> "stomp";
					case "V" -> "roar"; case "Shift+V" -> "nape_guard"; case "C" -> "regeneration"; default -> "hardening";
				};
				lines.add(Component.literal(" " + slot + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.titan_shifter.ability." + key).withStyle(ChatFormatting.WHITE)));
				if (!"nape_guard".equals(key)) {
					para(lines, "projecthero.guide.titan_shifter.ability." + key);
				}
			}
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.stats");
			para(lines, "projecthero.guide.titan_shifter.stats.body");
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.kits");
			for (com.projecthero.mod.titanshifter.TitanType t : com.projecthero.mod.titanshifter.TitanType.values()) {
				para(lines, "projecthero.guide.titan_shifter.kit." + t.id);
			}
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.nape");
			para(lines, "projecthero.guide.titan_shifter.nape.body");
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.limbs");
			para(lines, "projecthero.guide.titan_shifter.limbs.body");
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.human");
			para(lines, "projecthero.guide.titan_shifter.human.body");
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.defeat");
			para(lines, "projecthero.guide.titan_shifter.defeat.body");
			blank(lines);
			head(lines, "projecthero.guide.titan_shifter.commands");
			para(lines, "projecthero.guide.titan_shifter.commands.body");
		}));

		// All Might (v0.12.33) -- Hero Tier. Appended after the Titan Shifter so every earlier index stays put.
		out.add(chapter("projecthero.guide.all_might", lines -> {
			lines.add(Component.translatable("projecthero.guide.all_might.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.all_might.body");
			blank(lines);
			head(lines, "projecthero.guide.all_might.progression");
			para(lines, "projecthero.guide.all_might.step.vestige");
			blank(lines);
			head(lines, "projecthero.guide.all_might.timer"); // v0.16.7: the timer is back (20 minutes), and the only limit
			para(lines, "projecthero.guide.all_might.timer.body");
			blank(lines);
			head(lines, "projecthero.guide.all_might.forms");
			para(lines, "projecthero.guide.all_might.forms.body");
			head(lines, "projecthero.guide.all_might.costume");
			para(lines, "projecthero.guide.all_might.costume.body");
			blank(lines);
			head(lines, "projecthero.guide.all_might.controls");
			for (String[] row : new String[][] {
					{ "H", "transform" }, { "R", "detroit_smash" }, { "Shift+R", "new_hampshire_smash" }, { "G", "texas_smash" },
					{ "Shift+G", "delaware_smash" }, { "X", "all_might_leap" }, { "Shift+X", "manchester_smash" },
					{ "Z", "united_states_of_smash" }, { "Shift+Z", "oklahoma_smash" }, { "V", "carolina_smash" },
					{ "Shift+V", "missouri_smash" }, { "C", "plus_ultra" }, { "Shift+C", "st_louis_smash" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.all_might.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.guide.all_might.ability." + row[1]);
			}
			blank(lines);
			// v0.16.6: passing on / lending One For All
			head(lines, "projecthero.guide.all_might.pass_on");
			para(lines, "projecthero.guide.all_might.pass_on.body");
			blank(lines);
			head(lines, "projecthero.guide.all_might.passives");
			para(lines, "projecthero.guide.all_might.passives.body");
			blank(lines);
			head(lines, "projecthero.guide.all_might.commands");
			para(lines, "projecthero.guide.all_might.commands.body");
		}));

		// The Abyssal Behemoth (v0.13.1) -- a very rare, endgame Nether world boss, on the same footing
		// as the Titan: not part of the scripted raid events, so it gets its own short entry.
		out.add(chapter("projecthero.guide.abyssal_behemoth", lines -> {
			para(lines, "projecthero.guide.abyssal_behemoth.body");
			blank(lines);
			for (String section : new String[]{"tell", "fight", "rewards"}) {
				head(lines, "projecthero.guide.abyssal_behemoth." + section);
				para(lines, "projecthero.guide.abyssal_behemoth." + section + ".body");
				blank(lines);
			}
		}));

		// The Oathbreaker (v0.14.0 rework) -- summoned, three-phase duel boss.
		out.add(chapter("projecthero.guide.oathbreaker", lines -> {
			para(lines, "projecthero.guide.oathbreaker.body");
			blank(lines);
			for (String section : new String[]{"summon", "poise", "phase1", "phase2", "phase3", "tells", "rewards"}) {
				head(lines, "projecthero.guide.oathbreaker." + section);
				para(lines, "projecthero.guide.oathbreaker." + section + ".body");
				blank(lines);
			}
		}));

		// The Hulk (v0.13.11) -- Hero Tier, built in phases. Appended last so every earlier index stays put.
		out.add(chapter("projecthero.guide.hulk", lines -> {
			lines.add(Component.translatable("projecthero.guide.hulk.tier").withStyle(ChatFormatting.GREEN));
			para(lines, "projecthero.guide.hulk.body");
			blank(lines);
			// v0.16.4: the new rules (hold H / death changes, the 3-minute lock, rage -> size and damage, the Hulk's death)
			for (String section : new String[]{"origin_v0164", "change_v0164", "rage_v0164", "world_breaker_v0164", "stats_v0164", "fists",
					"death_save_v0164", "anti_gamma"}) { // v0.16.4 (user): World Breaker
				head(lines, "projecthero.guide.hulk." + section);
				para(lines, "projecthero.guide.hulk." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.hulk.controls");
			for (String[] row : new String[][] { { "H", "transform_v0164" },
					// v0.16.4 (user): the rebuilt kit + the N roar (calming is gone)
					{ "R", "super_punch" }, { "Shift+R", "ground_smash" }, { "G", "thunderclap" }, { "Shift+G", "fault_stomp" },
					{ "Z", "bulldoze" }, { "Shift+Z", "uppercut" }, { "X", "super_leap" }, { "C", "gamma_burst" }, { "Shift+C", "earth_wall" },
					{ "V", "grab" }, { "Shift+V", "loki_slam" }, { "Shift+V", "debris_throw" }, { "N", "roar" },
					{ "H (100 rage)", "world_breaker" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.hulk.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.hulk.ability." + row[1] + ".desc");
			}
			blank(lines);
			// v0.15.3: the Gladiator Hulk's twelve weapon moves (full gladiator gear on)
			head(lines, "projecthero.guide.hulk.gladiator_moves");
			para(lines, "projecthero.guide.hulk.gladiator_moves_v0164.body");
			for (String[] row : new String[][] { { "R", "axe_cleave" }, { "Shift+R", "hammer_uppercut" }, { "G", "hammer_quake" },
					{ "Shift+G", "earthsplitter" }, { "Z", "champions_roar" }, { "Shift+Z", "weapon_clash" }, { "X", "arena_leap" },
					{ "Shift+X", "meteor_dive" }, { "C", "axe_throw" }, { "Shift+C", "hammer_hurl" }, { "V", "whirlwind" },
					{ "Shift+V", "arena_grapple" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.hulk.gladiator.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.hulk.gladiator.ability." + row[1] + ".desc");
			}
			blank(lines);
			for (String section : new String[]{"sprint_smash", "rampage_v0164", "riding", "looks_v0164", "limits_v0164", "commands"}) {
				head(lines, "projecthero.guide.hulk." + section);
				para(lines, "projecthero.guide.hulk." + section + ".body");
				blank(lines);
			}
			// v0.15.3: Gladiator Hulk -- the gear, the N screen, the full-kit rule
			head(lines, "projecthero.guide.hulk.gladiator");
			para(lines, "projecthero.guide.hulk.gladiator.body");
			blank(lines);
		}));

		// The Apokolips Invasion (v0.13.18) -- the Darkseid Raid. Appended after Hulk so every earlier index stays put.
		out.add(chapter("projecthero.guide.darkseid_raid", lines -> {
			para(lines, "projecthero.guide.darkseid_raid.body");
			blank(lines);
			for (String section : new String[]{"start", "waves", "mother_boxes", "phase1", "phase2", "phase3", "death", "rewards"}) {
				head(lines, "projecthero.guide.darkseid_raid." + section);
				para(lines, "projecthero.guide.darkseid_raid." + section + ".body");
				blank(lines);
			}
		}));

		// Moon Knight (v0.13.20). Appended after the Darkseid Raid so every earlier index stays put.
		out.add(chapter("projecthero.guide.moon_knight", lines -> {
			lines.add(Component.translatable("projecthero.guide.moon_knight.tier").withStyle(ChatFormatting.WHITE));
			para(lines, "projecthero.guide.moon_knight.body");
			blank(lines);
			for (String section : new String[]{"origin", "suit", "lunar", "vengeance", "alters", "resurrection"}) {
				head(lines, "projecthero.guide.moon_knight." + section);
				para(lines, "projecthero.guide.moon_knight." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.moon_knight.controls");
			para(lines, "projecthero.guide.moon_knight.controls.body");
			// v0.13.21 key layout
			for (String[] row : new String[][] {
					{ "R", "darts" }, { "Hold R", "dart_fan" }, { "Sneak+R", "moon_mark" },
					{ "G", "dive_kick" }, { "Sneak+G", "shadow_step" },
					{ "X", "dash" }, { "Sneak+X", "grapple" },
					{ "Z", "moonbeam" }, { "Hold Z", "eye" }, { "Sneak+Z", "judgement" },
					{ "C", "truncheon" }, { "Truncheon hits", "truncheon_combo" }, { "Hold C", "staff_spin" }, { "Sneak+C", "slam" },
					{ "V", "alter" }, { "Hold V", "alter_pick" }, { "Sneak+V", "alter_special" },
					{ "Jump, hold Sneak", "glide" }, { "Hold right click", "shroud" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.moon_knight.move." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.moon_knight.move." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.moon_knight.commands");
			para(lines, "projecthero.guide.moon_knight.commands.body");
		}));

		// Super Soldier (v0.14.8). Appended after Moon Knight so every earlier index stays put.
		out.add(chapter("projecthero.guide.super_soldier", lines -> {
			lines.add(Component.translatable("projecthero.guide.super_soldier.tier").withStyle(ChatFormatting.BLUE));
			para(lines, "projecthero.guide.super_soldier.body");
			blank(lines);
			for (String section : new String[]{"serum", "refine", "transform", "passives", "shield", "suit", "battle_suit"}) { // v0.14.9: + shield, suit; v0.17.5: + battle_suit; v0.17.7: + transform (the serum minute)
				head(lines, "projecthero.guide.super_soldier." + section);
				para(lines, "projecthero.guide.super_soldier." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.super_soldier.controls");
			for (String[] row : com.projecthero.mod.supersoldier.SuperSoldierAbilities.GUIDE_ROWS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.super_soldier.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.super_soldier.ability." + row[1] + ".desc");
			}
			// v0.17.7 Thor x Super Soldier: a lent Mjolnir / Stormbreaker -- the two movesets and flight
			blank(lines);
			head(lines, "projecthero.guide.super_soldier.worthy");
			para(lines, "projecthero.guide.super_soldier.worthy.body");
			para(lines, "projecthero.guide.super_soldier.worthy.call"); // v0.17.7: R calls the lent weapon to your hand
			para(lines, "projecthero.guide.super_soldier.worthy.flight");
			para(lines, "projecthero.guide.super_soldier.worthy.power"); // v0.17.7: Shazam-scale damage
			for (com.projecthero.mod.worthy.WorthyKit.Kit kit : new com.projecthero.mod.worthy.WorthyKit.Kit[] {
					com.projecthero.mod.worthy.WorthyKit.Kit.MJOLNIR, com.projecthero.mod.worthy.WorthyKit.Kit.STORMBREAKER,
					com.projecthero.mod.worthy.WorthyKit.Kit.SHIELD_MJOLNIR }) {
				blank(lines);
				head(lines, "projecthero.guide.super_soldier.worthy." + kit.id);
				for (String[] row : com.projecthero.mod.worthy.WorthyKit.guideRows(kit)) {
					String key = row[1].equals(com.projecthero.mod.worthy.WorthyKit.SHIELD_THROW)
							? "projecthero.super_soldier.ability." + row[1] : "projecthero.worthy.ability." + row[1];
					lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
							.append(Component.translatable(key).withStyle(ChatFormatting.WHITE)));
					para(lines, key + ".desc");
				}
			}
			blank(lines);
			head(lines, "projecthero.guide.super_soldier.commands");
			para(lines, "projecthero.guide.super_soldier.commands.body");
		}));

		// The Kryptonian (v0.14.8). Appended after Moon Knight so every earlier index stays put.
		out.add(chapter("projecthero.guide.kryptonian", lines -> {
			lines.add(Component.translatable("projecthero.guide.kryptonian.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.kryptonian.body");
			blank(lines);
			for (String section : new String[]{"origin", "body_stats", "solar", "flight", "kryptonite", "suit", "black_suit"}) {
				head(lines, "projecthero.guide.kryptonian." + section);
				para(lines, "projecthero.guide.kryptonian." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.kryptonian.controls");
			// v0.14.16: the new layout, plus C / Shift+C
			for (String[] row : new String[][] { { "R", "punch" }, { "Hold R", "charged_punch" }, { "Shift+R", "thunderclap" }, { "G", "heat_vision" },
					{ "R (Heat Vision)", "heat_sweep" }, { "Shift+G", "ground_slam" }, { "Z", "gust" }, { "Hold Z", "freeze_breath" },
					{ "Shift+Z", "solar_flare" }, { "X", "super_dash" },
					{ "Shift+X", "sonic_uppercut" }, { "C", "barrage" }, { "Shift+C", "meteor_strike" }, { "V", "xray_vision" },
					{ "Shift+V", "super_grab" }, { "Shift+V (ground)", "ground_chunk" }, { "R (flying)", "flying_punch" }, { "C (flying)", "air_passes" }, { "R (holding)", "pummel" },
					{ "G (holding)", "face_blast" }, { "X (holding)", "carry_slam" } }) { // v0.18.11: the revamp's moves
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.kryptonian.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.kryptonian.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.kryptonian.meteor");
			para(lines, "projecthero.guide.kryptonian.meteor.body");
			blank(lines);
			head(lines, "projecthero.guide.kryptonian.commands");
			para(lines, "projecthero.guide.kryptonian.commands.body");
		}));
		// v0.14.12: the Horde blocks
		out.add(chapter("projecthero.guide.hordes", lines -> {
			para(lines, "projecthero.guide.hordes.body");
			for (String section : new String[]{"rules", "zombie", "skeleton", "spider", "rewards", "commands"}) {
				blank(lines);
				head(lines, "projecthero.guide.hordes." + section);
				para(lines, "projecthero.guide.hordes." + section + ".body");
			}
		}));
		// v0.14.16: the Stark Sorting Station (v0.14.21: + supplies)
		out.add(chapter("projecthero.guide.stark_sorter", lines -> {
			para(lines, "projecthero.guide.stark_sorter.body");
			// v0.18.7: + search / fetch
			for (String section : new String[]{"recipe", "use", "plan", "tidy", "search", "supply", "safety"}) {
				blank(lines);
				head(lines, "projecthero.guide.stark_sorter." + section);
				para(lines, "projecthero.guide.stark_sorter." + section + ".body");
			}
		}));
		// v0.14.25: the Syndicate Bust
		out.add(chapter("projecthero.guide.syndicate", lines -> {
			para(lines, "projecthero.guide.syndicate.body");
			for (String section : new String[]{"start", "waves", "crew", "kingpin", "rewards", "commands"}) {
				blank(lines);
				head(lines, "projecthero.guide.syndicate." + section);
				para(lines, "projecthero.guide.syndicate." + section + ".body");
			}
		}));
		// v0.14.25: Carnage
		out.add(chapter("projecthero.guide.carnage", lines -> {
			para(lines, "projecthero.guide.carnage.body");
			for (String section : new String[]{"arrival", "moves", "new_moves", "split", "weakness", "rewards", "commands"}) { // v0.15.15: new_moves
				blank(lines);
				head(lines, "projecthero.guide.carnage." + section);
				para(lines, "projecthero.guide.carnage." + section + ".body");
			}
		}));
		// v0.15.1: the Sentinel Purge
		out.add(chapter("projecthero.guide.sentinel_purge", lines -> {
			para(lines, "projecthero.guide.sentinel_purge.body");
			for (String section : new String[]{"trigger", "waves", "drone", "sentinel", "master_mold", "rewards", "commands"}) {
				blank(lines);
				head(lines, "projecthero.guide.sentinel_purge." + section);
				para(lines, "projecthero.guide.sentinel_purge." + section + ".body");
			}
		}));
		// v0.15.12: the Ultron Uprising
		out.add(chapter("projecthero.guide.ultron", lines -> {
			para(lines, "projecthero.guide.ultron.body");
			for (String section : new String[]{"trigger", "arena", "pylons", "waves", "lancer", "hijacker", "prime", "sentry", "weakness",
					"rewards", "commands"}) { // v0.16.1: + the Lancer and the Hijacker
				blank(lines);
				head(lines, "projecthero.guide.ultron." + section);
				para(lines, "projecthero.guide.ultron." + section + ".body");
			}
		}));
		// v0.15.13: Nova (Richard Rider)
		out.add(chapter("projecthero.guide.nova", lines -> {
			lines.add(Component.translatable("projecthero.guide.nova.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.nova.body");
			blank(lines);
			for (String section : new String[]{"origin", "suit", "force", "flight", "passives"}) {
				head(lines, "projecthero.guide.nova." + section);
				para(lines, "projecthero.guide.nova." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.nova.controls");
			for (String[] row : new String[][] { { "R", "nova_blast" }, { "Shift+R", "bolt_volley" }, { "G", "gravimetric_pulse" },
					{ "Shift+G", "gravity_slam" }, { "Z", "force_shield" }, { "Shift+Z", "nova_overload" }, { "X", "comet_dash" },
					{ "Shift+X", "orbital_launch" }, { "C", "gravity_well" }, { "Shift+C", "gravity_lock" }, { "V", "worldmind_scan" },
					{ "Shift+V", "force_transfer" }, { "Shift+hold N", "remove_helmet" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.nova.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.nova.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.nova.commands");
			para(lines, "projecthero.guide.nova.commands.body");
		}));
		// v0.16.1: the Frost Giant Assault
		out.add(frostGiantsChapter());
		// v0.16.1: the Ultron Contagion
		out.add(chapter("projecthero.guide.ultron_contagion", lines -> {
			para(lines, "projecthero.guide.ultron_contagion.body");
			for (String section : new String[]{"start", "saturation", "nexus", "guards", "tracker", "corruption", "hijack", "capture", "items", "finale", "omega",
					"vision", "rewards", "resurgence", "commands"}) {
				blank(lines);
				head(lines, "projecthero.guide.ultron_contagion." + section);
				para(lines, "projecthero.guide.ultron_contagion." + section + ".body");
			}
		}));
		// v0.16.1: Galactus: The Devourer (CH_GALACTUS); v0.17.4: rewritten for the raid v2 flow (orbit, three stages)
		out.add(chapter("projecthero.guide.galactus", lines -> {
			para(lines, "projecthero.guide.galactus.body");
			for (String section : new String[]{"ladder", "start", "herald", "orbit", "stage1", "stage2", "stage3", "punishers", "nullifier",
					"death", "rewards", "commands"}) {
				blank(lines);
				head(lines, "projecthero.guide.galactus." + section);
				para(lines, "projecthero.guide.galactus." + section + ".body");
			}
		}));
		// v0.16.2: street crime (CH_CRIME)
		out.add(chapter("projecthero.guide.crime", lines -> {
			para(lines, "projecthero.guide.crime.body");
			for (String section : new String[]{"when", "alerts", "mugging", "break_in", "getaway", "arson", "city", "bank_robbery", "kidnapping", "car_chase", "gang_fight", "sabotage", "train_heist", "rewards", "watch_post", "commands"}) { // v0.18.2: watch_post
				blank(lines);
				head(lines, "projecthero.guide.crime." + section);
				para(lines, "projecthero.guide.crime." + section + ".body");
			}
		}));
		// Cities (CH_CITY): v0.18.11 the 600-block City, and a word on the older ones
		out.add(chapter("projecthero.guide.city", lines -> {
			para(lines, "projecthero.guide.city.body");
			for (String section : new String[]{"finding", "districts", "towers", "below", "metro", "cars", "villagers", "bases", "base_clues", "base_inside", "base_bosses", "base_after", "attacks", "attack_plan", "attack_villains", "attack_after", "older"}) {
				blank(lines);
				head(lines, "projecthero.guide.city." + section);
				para(lines, "projecthero.guide.city." + section + ".body");
			}
		}));
		// v0.16.2 City part B: the City's services (CH_CITY_SERVICES)
		out.add(chapter("projecthero.guide.city_services", lines -> {
			para(lines, "projecthero.guide.city_services.body");
			for (String section : new String[]{"city_table", "projects", "crime_board", "reputation", "jobs", "job_list", "job_ranks", "trades", "friends", "repair", "repair_rules", "builders", "food_bank", "cops", "doctor", "firefighter", "bank", "bulletin", "commands"}) {
				blank(lines);
				head(lines, "projecthero.guide.city_services." + section);
				para(lines, "projecthero.guide.city_services." + section + ".body");
			}
		}));
		// v0.16.5: Ghost Rider (CH_GHOST_RIDER)
		out.add(chapter("projecthero.guide.ghost_rider", lines -> {
			lines.add(Component.translatable("projecthero.guide.ghost_rider.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.ghost_rider.body");
			blank(lines);
			for (String section : new String[]{"origin", "change", "hellfire", "vengeance", "cycle", "passives", "rules"}) {
				head(lines, "projecthero.guide.ghost_rider." + section);
				para(lines, "projecthero.guide.ghost_rider." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.ghost_rider.controls");
			for (String[] row : new String[][] { { "R", "chain_combo" }, { "Hold R", "hellfire_breath" }, { "Shift+R", "hellfire_shotgun" },
					{ "G", "chain_hook" }, { "Shift+G", "chain_cyclone" }, { "X", "hell_cycle" }, { "Shift+X", "hellfire_rush" }, { "X (riding)", "cycle_jump" },
					{ "Z", "penance_stare" }, { "Shift+Z", "judgement_day" }, { "V", "possess_ride" }, { "Shift+V", "fire_walk" },
					{ "Hold C", "chain_guard" }, { "C (riding)", "hell_drift" }, { "Shift+C", "judgement_mark" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.ghost_rider.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.ghost_rider.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.ghost_rider.commands");
			para(lines, "projecthero.guide.ghost_rider.commands.body");
		}));
		// v0.16.5: Cyborg (CH_CYBORG)
		out.add(chapter("projecthero.guide.cyborg", lines -> {
			lines.add(Component.translatable("projecthero.guide.cyborg.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.cyborg.body");
			blank(lines);
			for (String section : new String[]{"origin", "forms", "core", "passives", "tools", "ultimate", "titans"}) { // v0.17.7: tools, ultimate
				head(lines, "projecthero.guide.cyborg." + section);
				para(lines, "projecthero.guide.cyborg." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.cyborg.controls");
			// v0.17.7 revamp: the new moveset, the seven arm tools under V, the passive Self-Repair
			for (String[] row : new String[][] { { "R", "sonic_cannon" }, { "Shift+R", "sonic_burst" }, { "G", "hydraulic_punch" },
					{ "Shift+G", "piston_slam" }, { "Z", "arm_laser" }, { "Shift+Z", "missile_barrage" }, { "X", "jet_dash" },
					{ "Shift+X", "grapple_claw" }, { "Space x2", "hover" }, { "V", "tool_wheel" }, { "V: 1", "arm_drill" }, { "V: 2", "arm_saw" },
					{ "V: 3", "welding_torch" }, { "V: 4", "medical_arm" }, { "V: 5", "scan" }, { "V: 6", "circuit_link" }, { "V: 7", "boom_tube" },
					{ "C", "defense_matrix" }, { "Shift+C", "full_arsenal" }, { "Passive", "self_repair" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.cyborg.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.cyborg.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.cyborg.commands");
			para(lines, "projecthero.guide.cyborg.commands.body");
		}));
		// v0.16.5: Blue Beetle (CH_BLUE_BEETLE)
		out.add(chapter("projecthero.guide.blue_beetle", lines -> {
			lines.add(Component.translatable("projecthero.guide.blue_beetle.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.blue_beetle.body");
			blank(lines);
			for (String section : new String[]{"origin", "suit", "energy", "adaptation", "khaji_da", "passives"}) {
				head(lines, "projecthero.guide.blue_beetle." + section);
				para(lines, "projecthero.guide.blue_beetle." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.blue_beetle.controls");
			for (String[] row : new String[][] { { "R", "plasma_blaster" }, { "Shift+R", "mega_cannon" }, { "G", "scarab_hammer" },
					{ "Shift+G", "scarab_grab" }, { "X", "scarab_swarm" }, { "Shift+X", "bubble_prison" }, { "Z", "plasma_spikes" },
					{ "Shift+Z", "shield_pulse" }, { "V", "energy_shield" }, { "Shift+V", "camouflage" }, { "C", "energy_blade" },
					{ "Shift+C", "khaji_da_unleashed" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.blue_beetle.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.blue_beetle.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.blue_beetle.commands");
			para(lines, "projecthero.guide.blue_beetle.commands.body");
		}));
		// v0.16.6: the Miraculous -- Ladybug, Cat Noir, Rena Rouge (CH_LADYBUG, CH_CAT_NOIR, CH_RENA_ROUGE)
		out.add(miraculous(com.projecthero.mod.miraculous.Kwami.TIKKI));
		out.add(miraculous(com.projecthero.mod.miraculous.Kwami.PLAGG));
		out.add(miraculous(com.projecthero.mod.miraculous.Kwami.TRIXX));
		out.add(miraculous(com.projecthero.mod.miraculous.Kwami.NOOROO)); // CH_HAWK_MOTH
		out.add(miraculous(com.projecthero.mod.miraculous.Kwami.WAYZZ)); // CH_CARAPACE
		out.add(miraculous(com.projecthero.mod.miraculous.Kwami.KAALKI)); // CH_PEGASUS
		// v0.16.7: the Quirks -- the overview (CH_QUIRKS), then one chapter per Quirk (CH_QUIRK_BASE + ordinal)
		out.add(quirksOverview());
		for (com.projecthero.mod.quirk.Quirk q : com.projecthero.mod.quirk.Quirk.kitQuirks()) {
			out.add(quirk(q));
		}
		out.add(miraculous(com.projecthero.mod.miraculous.Kwami.SASS)); // CH_VIPERION (v0.16.7)
		out.add(falcon()); // CH_FALCON (v0.17.1)
		// v0.17.1: the Silver Surfer (CH_SILVER_SURFER)
		out.add(chapter("projecthero.guide.silver_surfer", lines -> {
			lines.add(Component.translatable("projecthero.guide.silver_surfer.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.silver_surfer.body");
			blank(lines);
			for (String section : new String[]{"origin", "cosmic", "board", "passives"}) {
				head(lines, "projecthero.guide.silver_surfer." + section);
				para(lines, "projecthero.guide.silver_surfer." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.silver_surfer.controls");
			// v0.18.8 revamp: hold G Board Orbit, Z / hold Z / Shift+Z the strong moves, C / Shift+C defence (swapped)
			para(lines, "projecthero.guide.silver_surfer.controls.swap");
			for (String[] row : new String[][] { { "Space x2", "surf" }, { "R", "cosmic_blast" }, { "Shift+R", "cosmic_barrage" },
					{ "G", "board_strike" }, { "Hold G", "board_orbit" }, { "Shift+G", "transmutation" }, { "X", "cosmic_dash" },
					{ "Shift+X", "light_speed" }, { "Z", "cosmic_nova" }, { "Hold Z", "gravity_well" }, { "Shift+Z", "meteor_storm" },
					{ "V", "cosmic_awareness" }, { "Shift+V", "healing_touch" }, { "C", "cosmic_barrier" }, { "Shift+C", "molecular_phase" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.silver_surfer.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.silver_surfer.ability." + row[1] + ".desc");
			}
		}));
		// v0.17.1: the Speed Force Speedster (CH_SPEED_FORCE)
		out.add(chapter("projecthero.guide.speed_force_speedster", lines -> {
			lines.add(Component.translatable("projecthero.guide.speed_force_speedster.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.speed_force_speedster.body");
			blank(lines);
			// v0.17.1: + the Speed Force (the dimension) and the drain after it
			for (String section : new String[]{"awakening", "tachyon", "momentum", "suit", "meter", "passives", "assists", "works", "realm", "drain", "blackflash", "lure", "races"}) { // v0.17.1: + the Black Flash, the run assists, speed work, the lure, race ghosts
				head(lines, "projecthero.guide.speed_force_speedster." + section);
				para(lines, "projecthero.guide.speed_force_speedster." + section + ".body");
				blank(lines);
			}
			// v0.17.1 (user): every key is tap / Shift / HOLD -- the plain Speedster's moves on tap and Shift, the Speed Force's held
			head(lines, "projecthero.guide.speed_force_speedster.controls");
			para(lines, "projecthero.guide.speed_force_speedster.controls.body");
			for (String[] row : new String[][] { { "R", "rapid_assault" }, { "Shift+R", "mach_punch" }, { "Hold R", "infinite_mass_punch" },
					{ "G", "blitz" }, { "Shift+G", "speed_tornado" }, { "Hold G", "lightning_throw" },
					{ "X", "momentum_dash" }, { "Shift+X", "speed_sweep" }, { "Hold X", "tornado_arms" },
					{ "Hold Z", "flash_time" }, { "Hold Z at max", "speed_force_portal" }, { "Shift+Z", "time_remnant" },
					{ "V", "afterimage_decoys" }, { "Shift+V", "speed_heal" }, { "Hold V", "rewind" },
					{ "C", "speed_mode" }, { "Hold Shift+C", "phase" }, { "Hold C", "speed_launch" },
					{ "N", "rescue_run" }, { "Shift+N", "speed_force_menu" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.speed_force_speedster.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.speed_force_speedster.ability." + row[1] + ".desc");
			}
		}));

		out.add(miraculous(com.projecthero.mod.miraculous.Kwami.MULLO)); // CH_MULTIMOUSE (v0.17.1)
		out.add(omnitrix()); // CH_OMNITRIX (v0.17.1)
		// v0.17.2: Stands (CH_STANDS); v0.18.2: only what all Stands share, each Stand has its own chapter (standChapterIndex)
		out.add(chapter("projecthero.guide.stand", lines -> {
			lines.add(Component.translatable("projecthero.guide.stand.tier").withStyle(ChatFormatting.LIGHT_PURPLE));
			para(lines, "projecthero.guide.stand.body");
			for (com.projecthero.mod.stand.StandType st : STANDS) {
				lines.add(Component.literal("  \u2022 ").withStyle(ChatFormatting.GOLD).append(Component.translatable("projecthero.guide.stand." + st.id())
						.withStyle(ChatFormatting.WHITE)).withStyle(s -> s.withInsertion(LINK + standChapterIndex(st))));
			}
			blank(lines);
			for (String section : new String[]{"arrow", "rule", "stamina", "commands"}) {
				head(lines, "projecthero.guide.stand." + section);
				para(lines, "projecthero.guide.stand." + section + ".body");
				blank(lines);
			}
		}));
		out.add(miraculous(com.projecthero.mod.miraculous.Kwami.POLLEN)); // CH_QUEEN_BEE (v0.17.2)
		// v0.17.3: Black Panther (CH_BLACK_PANTHER)
		out.add(chapter("projecthero.guide.black_panther", lines -> {
			lines.add(Component.translatable("projecthero.guide.black_panther.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.black_panther.body");
			blank(lines);
			// v0.17.7: the crafted necklace (the suit), the two movesets and the passives
			// v0.17.7: "plane" -- the Ancestral Plane, Bast's test (the shades, the spirit path)
			for (String section : new String[]{"origin", "plane", "suit", "movesets", "kinetic", "passives"}) {
				head(lines, "projecthero.guide.black_panther." + section);
				para(lines, "projecthero.guide.black_panther." + section + ".body");
				if (section.equals("plane")) {
					para(lines, "projecthero.guide.black_panther.plane.trial");
					para(lines, "projecthero.guide.black_panther.plane.path");
					para(lines, "projecthero.guide.black_panther.plane.leave");
				}
				if (section.equals("passives")) {
					for (String passive : new String[] { "herb_strength", "regeneration", "resistance", "cat_landing", "night_eyes", "instinct", "claws", "kinetic",
							"weave", "silent" }) {
						para(lines, "projecthero.guide.black_panther.passive." + passive);
					}
				}
				blank(lines);
			}
			head(lines, "projecthero.guide.black_panther.unsuited_controls");
			for (String[] row : new String[][] { { "H", "suit" }, { "R", "warriors_combo" }, { "Shift+R", "leg_sweep" }, { "G", "takedown" }, { "Shift+G", "ground_pound" },
					{ "X", "vault" }, { "Shift+X", "flying_kick" }, { "Z", "throwing_knife" }, { "Shift+Z", "kimoyo_scan" }, { "V", "rising_uppercut" },
					{ "Shift+V", "hunters_tracking" }, { "C", "block" }, { "Shift+C", "ancestral_resolve" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.black_panther.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.black_panther.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.black_panther.suited_controls");
			// v0.17.7 suited kit: plain keys fill a little Kinetic when they land, Shift keys spend it
			for (String[] row : new String[][] { { "H", "suit" }, { "R", "vibranium_combo" }, { "Shift+R", "kinetic_combo" }, { "G", "pounce" },
					{ "Shift+G", "kinetic_pounce" }, { "X", "panther_leap" }, { "Shift+X", "kinetic_dash" }, { "Z", "vibranium_dagger" },
					{ "Shift+Z", "kinetic_overload" }, { "V", "stalk" }, { "Shift+V", "wakanda_forever_suit" }, { "C", "absorb_stance" },
					{ "Shift+C", "kinetic_return" }, { "Shift+N", "mask" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.black_panther.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.black_panther.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.black_panther.commands");
			para(lines, "projecthero.guide.black_panther.commands.body");
		}));

		// v0.17.3: beam clashing (CH_BEAM_CLASH)
		out.add(chapter("projecthero.guide.beam_clash", lines -> {
			para(lines, "projecthero.guide.beam_clash.body");
			blank(lines);
			for (String section : new String[]{"lock", "push", "end", "forfeit", "beams"} /* v0.17.5: lock + forfeit */) {
				head(lines, "projecthero.guide.beam_clash." + section);
				para(lines, "projecthero.guide.beam_clash." + section + ".body");
				blank(lines);
			}
		}));

		out.add(miraculous(com.projecthero.mod.miraculous.Kwami.LONGG)); // CH_RYUKO (v0.17.3)

		// v0.17.3: Undead (CH_UNDEAD)
		out.add(chapter("projecthero.guide.undead", lines -> {
			lines.add(Component.translatable("projecthero.guide.undead.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.undead.body");
			blank(lines);
			boolean victorOn = com.projecthero.mod.undead.UndeadConfig.VICTOR_ENABLED; // v0.17.3: Victor is off for now
			for (String section : victorOn ? new String[]{"card", "parts", "missing", "regen", "headonly", "flight", "undead", "passives", "bone_sword", "meteor", "shoulder_sword", "suit", "victor"}
					: new String[]{"card", "parts", "missing", "regen", "headonly", "flight", "undead", "passives", "bone_sword", "meteor", "shoulder_sword", "suit"}) {
				head(lines, "projecthero.guide.undead." + section);
				para(lines, "projecthero.guide.undead." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.undead.controls");
			for (String[] row : new String[][] { { "R", "parts_bullet" }, { "Shift+R", "parts_bullet_hand" }, { "Hold R", "parts_bullet_arm" }, { "Hold G", "blood_spray" },
					{ "Shift+G", "blood_whirlwind" }, { "X", "eject_feet" }, { "Shift+X", "combustion_punch" }, { "Hold X", "head_throw" }, { "Double-tap jump", "flight" },
					{ "Z", "vortex_bullet" },
					{ "Shift + hold Z", "unluck_meteor" }, { "V", "rib_shotgun" }, { "Shift+V", "spine_whip" }, { "Hold V", "bone_sword" }, { "Shift + hold V", "reform" },
					{ "Shift + right click", "shoulder_sword" },
					{ "Hold C", "deadline" },
					{ "Shift+C", "division_bullet" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.undead.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.undead.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.undead.sword_controls"); // v0.17.3: the keys while the katana is out
			for (String[] row : new String[][] { { "R", "katana_crescent_moon" }, { "G", "katana_great_crescent_moon" }, { "Z", "crimson_flash" },
					{ "C", "blood_whirl" }, { "V / Shift+V", "bone_sword_away" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.undead.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.undead.ability." + row[1] + ".desc");
			}
			blank(lines);
			if (victorOn) {
				head(lines, "projecthero.guide.undead.victor_controls");
				for (String[] row : new String[][] { { "R", "dead_vulcan" }, { "Shift+R", "division_bullet" }, { "G", "dead_blade" }, { "C", "dead_road" } }) {
					lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.DARK_RED)
							.append(Component.translatable("projecthero.undead.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
					para(lines, "projecthero.undead.ability." + row[1] + ".desc");
				}
				blank(lines);
			}
			head(lines, "projecthero.guide.undead.commands");
			para(lines, "projecthero.guide.undead.commands.body");
		}));

		// v0.17.3: the Saiyan (CH_SAIYAN)
		out.add(chapter("projecthero.guide.saiyan", lines -> {
			lines.add(Component.translatable("projecthero.guide.saiyan.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.saiyan.body");
			blank(lines);
			// v0.18.2: the core, every form, then every key (v0.18.7: "trial" -- Vegeta's trial after the new Saiyan Blood recipe)
			for (String section : new String[]{"getting", "trial", "path", "traits", "ki", "power", "hunger", "zenkai", "flight", "landing", "transmission", "beacon", "ritual_beacon", "outfits", "potara", "tail", "changing", "signature", "kaioken", "ssj", "ssj2", "ssj3", "flicker",
					"ssg", "ssb", "ssb_kaioken", "calm", "ultra", "ssb_evolved", "ultra_ego", "moon", "ape", "ssj4"}) {
				head(lines, "projecthero.guide.saiyan." + section);
				para(lines, "projecthero.guide.saiyan." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.saiyan.controls");
			for (String[] row : SAIYAN_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.saiyan.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.saiyan.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.saiyan.commands");
			para(lines, "projecthero.guide.saiyan.commands.body");
		}));

		// v0.17.3: the Spin, the Spin (CH_SPIN)
		out.add(chapter("projecthero.guide.spin", lines -> {
			lines.add(Component.translatable("projecthero.guide.spin.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.spin.body");
			blank(lines);
			for (String section : new String[]{"getting", "quests", "race", "traits", "spin", "balls", "golden", "streak", "riding", "valkyrie"}) { // v0.18.2: the Steel Ball Run
				head(lines, "projecthero.guide.spin." + section);
				para(lines, "projecthero.guide.spin." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.spin.controls");
			for (String[] row : SPIN_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.spin.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.spin.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.spin.commands");
			para(lines, "projecthero.guide.spin.commands.body");
		}));

		// v0.17.3: Starfire (CH_STARFIRE)
		out.add(chapter("projecthero.guide.starfire", lines -> {
			lines.add(Component.translatable("projecthero.guide.starfire.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.starfire.body");
			blank(lines);
			for (String section : new String[]{"getting", "traits", "starbolt", "mood", "flight", "titans"}) {
				head(lines, "projecthero.guide.starfire." + section);
				para(lines, "projecthero.guide.starfire." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.starfire.controls");
			for (String[] row : STARFIRE_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.starfire.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.starfire.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.starfire.commands");
			para(lines, "projecthero.guide.starfire.commands.body");
		}));

		// v0.17.3: Raven (CH_RAVEN)
		out.add(chapter("projecthero.guide.raven", lines -> {
			lines.add(Component.translatable("projecthero.guide.raven.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.raven.body");
			blank(lines);
			for (String section : new String[]{"getting", "traits", "passives", "energy", "composure", "look", "titans"}) {
				head(lines, "projecthero.guide.raven." + section);
				para(lines, "projecthero.guide.raven." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.raven.controls");
			for (String[] row : RAVEN_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.raven.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.raven.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.raven.wheel");
			para(lines, "projecthero.guide.raven.wheel.body");
			for (com.projecthero.mod.raven.RavenSpell spell : com.projecthero.mod.raven.RavenSpell.values()) {
				lines.add(Component.literal(" " + (spell.combat ? "⚔" : "✦") + "  ").withStyle(ChatFormatting.LIGHT_PURPLE)
						.append(Component.translatable(spell.langKey()).withStyle(ChatFormatting.WHITE)));
				para(lines, spell.langKey() + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.raven.commands");
			para(lines, "projecthero.guide.raven.commands.body");
		}));

		// v0.17.3: Beast Boy (CH_BEAST_BOY)
		out.add(chapter("projecthero.guide.beast_boy", lines -> {
			lines.add(Component.translatable("projecthero.guide.beast_boy.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.beast_boy.body");
			blank(lines);
			for (String section : new String[]{"getting", "forms", "swimming", "health", "stamina", "chain", "instincts", "diet", "titans"}) {
				head(lines, "projecthero.guide.beast_boy." + section);
				para(lines, "projecthero.guide.beast_boy." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.beast_boy.controls");
			for (String[] row : BEAST_BOY_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.beast_boy.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.beast_boy.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.beast_boy.wheel");
			for (String form : BEAST_BOY_FORMS) {
				lines.add(Component.literal(" ").append(Component.translatable("projecthero.beast_boy.form." + form).withStyle(ChatFormatting.GREEN)));
				para(lines, "projecthero.guide.beast_boy.form." + form);
			}
			blank(lines);
			head(lines, "projecthero.guide.beast_boy.commands");
			para(lines, "projecthero.guide.beast_boy.commands.body");
		}));

		// v0.17.3: Shazam (CH_SHAZAM)
		out.add(chapter("projecthero.guide.shazam", lines -> {
			lines.add(Component.translatable("projecthero.guide.shazam.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.shazam.body");
			blank(lines);
			for (String section : new String[]{"getting", "word", "size", "hood", "traits", "lightning", "family", "landing"}) {
				head(lines, "projecthero.guide.shazam." + section);
				para(lines, "projecthero.guide.shazam." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.shazam.controls");
			for (String[] row : SHAZAM_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.shazam.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.shazam.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.shazam.commands");
			para(lines, "projecthero.guide.shazam.commands.body");
		}));

		// v0.17.3: Doctor Fate (CH_DOCTOR_FATE)
		out.add(chapter("projecthero.guide.doctor_fate", lines -> {
			lines.add(Component.translatable("projecthero.guide.doctor_fate.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.doctor_fate.body");
			blank(lines);
			// v0.17.4: "summon" -- the Helmet of Fate as an item and H calling it from anywhere
			// v0.17.4 round 2: "library" -- the trial in Nabu's library that ends a Possession
			for (String section : new String[]{"getting", "helmet", "summon", "dominion", "tiers", "possession", "library", "bargains", "mindscape", "landing", "fair"}) {
				head(lines, "projecthero.guide.doctor_fate." + section);
				para(lines, "projecthero.guide.doctor_fate." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.doctor_fate.controls");
			for (String[] row : DOCTOR_FATE_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.doctor_fate.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.doctor_fate.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.doctor_fate.commands");
			para(lines, "projecthero.guide.doctor_fate.commands.body");
		}));

		// v0.17.3: Vision (CH_VISION)
		out.add(chapter("projecthero.guide.vision", lines -> {
			lines.add(Component.translatable("projecthero.guide.vision.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.vision.body");
			blank(lines);
			for (String section : new String[]{"getting", "body", "energy", "hologram", "phasing"}) {
				head(lines, "projecthero.guide.vision." + section + "_head");
				para(lines, "projecthero.guide.vision." + section + "_text");
				blank(lines);
			}
			head(lines, "projecthero.guide.vision.controls");
			for (String[] row : VISION_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.vision.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.vision.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.vision.commands");
			para(lines, "projecthero.guide.vision.commands.body");
		}));

		// v0.17.4: the hidden Master Control page (CH_MASTER_CONTROL) -- a cryptic note, written as if found inside the watch;
		// v0.17.5: about the watch's function mode and the code, with the reader's own found digits (masterControlLive)
		out.add(masterControlChapter());

		// v0.17.5: Loot & Progression (CH_LOOT) -- the four place tiers, rarity, Hero Vaults, materials, supplies, Locators
		out.add(chapter("projecthero.guide.loot", lines -> {
			para(lines, "projecthero.guide.loot.body");
			blank(lines);
			head(lines, "projecthero.guide.loot.tiers");
			for (int t = 1; t <= 4; t++) {
				int trim = com.projecthero.mod.loot.HeroVault.trimColour(t); // the tier's vault trim colour
				lines.add(Component.literal(" • ").withStyle(s -> s.withColor(trim))
						.append(Component.translatable("projecthero.guide.loot.tier" + t).withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			// v0.17.5 Tier 1 Finds: the common small places (and the Supply Drop event)
			head(lines, "projecthero.guide.loot.finds");
			para(lines, "projecthero.guide.loot.finds.body");
			for (String f : new String[] { "crashed_drone", "hidden_cache", "hero_outpost", "supply_drop" }) {
				lines.add(Component.literal(" • ").withStyle(s -> s.withColor(com.projecthero.mod.loot.HeroVault.trimColour(1)))
						.append(Component.translatable("projecthero.guide.loot.find." + f).withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			// v0.17.7 small world places (com.projecthero.mod.loot.finds, docs/WORLD_PLACES_REFERENCE.md)
			head(lines, "projecthero.guide.loot.places");
			para(lines, "projecthero.guide.loot.places.body");
			for (String f : new String[] { "ruined_hero_base", "crashed_parademon_pod", "abandoned_workshop", "smugglers_den", "rooftop_stash",
					"tech_meteor" }) {
				lines.add(Component.literal(" • ").withStyle(s -> s.withColor(com.projecthero.mod.loot.HeroVault.trimColour(1)))
						.append(Component.translatable("projecthero.guide.loot.place." + f).withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			// v0.17.5 Tier 2 Sites: the 19 old sites' annexes, guard squads and Site Vaults (com.projecthero.mod.loot.sites)
			head(lines, "projecthero.guide.loot.sites");
			para(lines, "projecthero.guide.loot.sites.body");
			for (com.projecthero.mod.loot.sites.SiteTheme site : com.projecthero.mod.loot.sites.SiteTheme.values()) {
				lines.add(Component.literal(" • ").withStyle(s -> s.withColor(com.projecthero.mod.loot.HeroVault.trimColour(2)))
						.append(Component.translatable("projecthero.guide.loot.site." + site.id).withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			// v0.18.7: annex layouts (undercroft / tower / side wing) and each site's set piece
			head(lines, "projecthero.guide.loot.sites.layouts");
			para(lines, "projecthero.guide.loot.sites.layouts.body");
			blank(lines);
			head(lines, "projecthero.guide.loot.setpieces");
			for (com.projecthero.mod.loot.sites.SiteTheme site : com.projecthero.mod.loot.sites.SiteTheme.values()) {
				lines.add(Component.literal(" • ").withStyle(s -> s.withColor(com.projecthero.mod.loot.HeroVault.trimColour(2)))
						.append(Component.translatable("projecthero.guide.loot.setpiece." + site.id).withStyle(ChatFormatting.GRAY)));
			}
			if (!com.projecthero.mod.hero.ReleaseGate.hidesHero("asta")) { // v0.18.11: no tower while Asta is held back
				lines.add(Component.literal(" • ").withStyle(s -> s.withColor(com.projecthero.mod.loot.HeroVault.trimColour(2)))
						.append(Component.translatable("projecthero.guide.loot.setpiece.grimoire_tower").withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			// v0.17.7: the Sky Fortress, a Tier 4 dungeon (com.projecthero.mod.skyfortress)
			lines.add(Component.literal(" • ").withStyle(s -> s.withColor(com.projecthero.mod.loot.HeroVault.trimColour(4)))
					.append(Component.translatable("projecthero.guide.loot.dungeon.sky_fortress").withStyle(ChatFormatting.GRAY)));
			// v0.18.7: the Kree Warship, a Tier 4 dungeon in the End (com.projecthero.mod.kree)
			lines.add(Component.literal(" • ").withStyle(s -> s.withColor(com.projecthero.mod.loot.HeroVault.trimColour(4)))
					.append(Component.translatable("projecthero.guide.loot.dungeon.kree_warship").withStyle(ChatFormatting.GRAY)));
			blank(lines);
			head(lines, "projecthero.guide.loot.rarity");
			para(lines, "projecthero.guide.loot.rarity.body");
			for (com.projecthero.mod.loot.HeroRarity r : com.projecthero.mod.loot.HeroRarity.values()) {
				lines.add(Component.literal("  ").append(r.label()));
			}
			blank(lines);
			head(lines, "projecthero.guide.loot.vaults");
			para(lines, "projecthero.guide.loot.vaults.body");
			// v0.18.7: underwater dungeons roll a bonus on top (com.projecthero.mod.loot.UnderwaterVaults)
			blank(lines);
			head(lines, "projecthero.guide.loot.deep");
			para(lines, "projecthero.guide.loot.deep.body");
			// v0.18.7: dungeon resets (com.projecthero.mod.dungeon, docs/DUNGEON_RESET_REFERENCE.md)
			blank(lines);
			head(lines, "projecthero.guide.loot.resets");
			para(lines, "projecthero.guide.loot.resets.body");
			for (String k : new String[] { "when", "back", "loot", "never", "rule" }) {
				lines.add(Component.literal(" • ").withStyle(s -> s.withColor(0xC9A0FF))
						.append(Component.translatable("projecthero.guide.loot.resets." + k).withStyle(ChatFormatting.GRAY)));
			}
			// v0.17.7 guard roles + keycards (v0.18.7: the alarm & stealth system and the Ghost bonus were removed)
			blank(lines);
			head(lines, "projecthero.guide.loot.roles");
			para(lines, "projecthero.guide.loot.roles.body");
			for (com.projecthero.mod.alarm.GuardRole r : com.projecthero.mod.alarm.GuardRole.values()) {
				lines.add(Component.literal(" • ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.guide.loot.role." + r.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			head(lines, "projecthero.guide.loot.keycards");
			para(lines, "projecthero.guide.loot.keycards.body");
			// v0.18.7: hideout puzzles, secret rooms and traps (com.projecthero.mod.hideout.puzzle)
			blank(lines);
			head(lines, "projecthero.guide.loot.puzzles");
			para(lines, "projecthero.guide.loot.puzzles.body");
			for (String pz : new String[] { "levers", "lights", "plates", "target", "hidden" }) {
				lines.add(Component.literal(" • ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.guide.loot.puzzle." + pz).withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			head(lines, "projecthero.guide.loot.traps");
			para(lines, "projecthero.guide.loot.traps.body");
			blank(lines);
			head(lines, "projecthero.guide.loot.materials");
			para(lines, "projecthero.guide.loot.materials.body");
			blank(lines);
			head(lines, "projecthero.guide.loot.supplies");
			para(lines, "projecthero.guide.loot.supplies.body");
			for (String s : new String[] { "energy_cell", "cooldown_stim", "suit_repair_kit", "med_kit" }) {
				lines.add(Component.literal(" • ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.guide.loot.supply." + s).withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			head(lines, "projecthero.guide.loot.locators");
			para(lines, "projecthero.guide.loot.locators.body");
			// v0.17.5: gear tiers I-IV (com.projecthero.mod.gear)
			blank(lines);
			head(lines, "projecthero.guide.loot.gear");
			para(lines, "projecthero.guide.loot.gear.body");
			for (int t = 1; t <= 4; t++) {
				int trim = com.projecthero.mod.loot.HeroVault.trimColour(t);
				lines.add(Component.literal(" • ").withStyle(s -> s.withColor(trim))
						.append(Component.translatable("projecthero.guide.loot.gear.tier" + t).withStyle(ChatFormatting.GRAY)));
			}
			// v0.17.7: the Ancient Temple, the second Tier 4 dungeon (com.projecthero.mod.temple)
			blank(lines);
			head(lines, "projecthero.guide.loot.temple");
			para(lines, "projecthero.guide.loot.temple.body");
			// v0.18.7: the Abyssal Research Rig (com.projecthero.mod.abyssalrig)
			blank(lines);
			head(lines, "projecthero.guide.loot.abyssal_rig");
			para(lines, "projecthero.guide.loot.abyssal_rig.body");
			// v0.18.7: Leviathan's Graveyard (underwater Tier 4)
			blank(lines);
			head(lines, "projecthero.guide.loot.leviathan");
			para(lines, "projecthero.guide.loot.leviathan.body");
			// v0.18.7: the Sunken Atlantean City (com.projecthero.mod.atlantis)
			blank(lines);
			head(lines, "projecthero.guide.loot.sunken_city");
			para(lines, "projecthero.guide.loot.sunken_city.body");
			// v0.18.7: Mephisto's Hell Gate, the Nether's Tier 4 dungeon (com.projecthero.mod.hellgate)
			blank(lines);
			head(lines, "projecthero.guide.loot.hell_gate");
			para(lines, "projecthero.guide.loot.hell_gate.body");
		}));

		// v0.17.5: Villain Hideouts (CH_HIDEOUTS) -- the five Tier 3 lairs, clearing, the raid calm, traps, bosses, artifacts
		out.add(chapter("projecthero.guide.hideouts", lines -> {
			para(lines, "projecthero.guide.hideouts.body");
			for (com.projecthero.mod.hideout.HideoutFaction f : com.projecthero.mod.hideout.HideoutFaction.values()) {
				blank(lines);
				lines.add(Component.translatable("projecthero.guide.hideouts.h." + f.getSerializedName())
						.withStyle(s -> s.withColor(f.colour()).withBold(true)));
				para(lines, "projecthero.guide.hideouts.h." + f.getSerializedName() + ".body");
			}
			// v0.17.7: the 10-15 minute crawl every hideout became
			blank(lines);
			head(lines, "projecthero.guide.hideouts.crawl");
			para(lines, "projecthero.guide.hideouts.crawl.body");
			blank(lines);
			head(lines, "projecthero.guide.hideouts.clearing");
			para(lines, "projecthero.guide.hideouts.clearing.body");
			blank(lines);
			head(lines, "projecthero.guide.hideouts.calm");
			para(lines, "projecthero.guide.hideouts.calm.body");
			blank(lines);
			head(lines, "projecthero.guide.hideouts.traps");
			para(lines, "projecthero.guide.hideouts.traps.body");
			blank(lines);
			head(lines, "projecthero.guide.hideouts.mini_bosses");
			para(lines, "projecthero.guide.hideouts.mini_bosses.body");
			blank(lines);
			head(lines, "projecthero.guide.hideouts.artifacts");
			para(lines, "projecthero.guide.hideouts.artifacts.body");
			for (com.projecthero.mod.hideout.HideoutFaction f : com.projecthero.mod.hideout.HideoutFaction.values()) {
				lines.add(Component.literal(" • ").withStyle(s -> s.withColor(f.colour()))
						.append(Component.translatable("projecthero.guide.hideouts.a." + f.getSerializedName()).withStyle(ChatFormatting.GRAY)));
			}
			// v0.17.5: The Vault (Tier 4) -- a sub-section here, not a chapter of its own (chapter counts unchanged)
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.hideouts.vault").withStyle(s -> s.withColor(0x5FE8E8).withBold(true)));
			para(lines, "projecthero.guide.hideouts.vault.body");
			// v0.17.7: two new floors (Maximum Security + the Riot Captain, the Warden's Control Room), Kross's phase 2, the alarm
			for (String part : new String[] { "floors", "maxsec", "control", "kross", "lockdown", "phase2", "clearing" }) {
				blank(lines);
				head(lines, "projecthero.guide.hideouts.vault." + part);
				para(lines, "projecthero.guide.hideouts.vault." + part + ".body");
			}
			blank(lines);
			head(lines, "projecthero.guide.hideouts.vault.artifacts");
			for (String a : new String[] { "wardens_keyring", "cracked_mjolnir_shard", "riot_capacitor" }) {
				lines.add(Component.literal(" • ").withStyle(s -> s.withColor(0x5FE8E8))
						.append(Component.translatable("projecthero.guide.hideouts.vault.a." + a).withStyle(ChatFormatting.GRAY)));
			}
			// v0.17.7: the Sky Fortress (Tier 4) -- a sub-section too (chapter counts unchanged)
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.hideouts.sky").withStyle(s -> s.withColor(com.projecthero.mod.skyfortress.SkyFortressMod.COLOUR).withBold(true)));
			para(lines, "projecthero.guide.hideouts.sky.body");
			for (String part : new String[] { "launch", "wings", "turbines", "cells", "officer", "kestrel", "hazards", "clearing" }) {
				blank(lines);
				head(lines, "projecthero.guide.hideouts.sky." + part);
				para(lines, "projecthero.guide.hideouts.sky." + part + ".body");
			}
			lines.add(Component.literal(" • ").withStyle(s -> s.withColor(com.projecthero.mod.skyfortress.SkyFortressMod.COLOUR))
					.append(Component.translatable("projecthero.guide.hideouts.sky.a.kestrel_thruster").withStyle(ChatFormatting.GRAY)));
			// v0.17.7: the Ancient Temple (Tier 4) -- a sub-section like The Vault (chapter counts unchanged)
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.hideouts.temple").withStyle(s -> s.withColor(0xE8C060).withBold(true)));
			para(lines, "projecthero.guide.hideouts.temple.body");
			for (String part : new String[] { "wings", "wards", "trials", "foes", "ankhatep", "clearing" }) {
				blank(lines);
				head(lines, "projecthero.guide.hideouts.temple." + part);
				para(lines, "projecthero.guide.hideouts.temple." + part + ".body");
			}
			blank(lines);
			para(lines, "projecthero.guide.hideouts.temple.artifact");
			// v0.18.7: the Sunken Submarine Pen (underwater Tier 3) -- a sub-section too (chapter counts unchanged)
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.hideouts.sub_pen").withStyle(s -> s.withColor(com.projecthero.mod.subpen.SubPenClearing.COLOUR).withBold(true)));
			para(lines, "projecthero.guide.hideouts.sub_pen.body");
			for (String part : new String[] { "route", "puzzle", "traps", "crew", "varga", "clearing" }) {
				blank(lines);
				head(lines, "projecthero.guide.hideouts.sub_pen." + part);
				para(lines, "projecthero.guide.hideouts.sub_pen." + part + ".body");
			}
			blank(lines);
			para(lines, "projecthero.guide.hideouts.sub_pen.artifact");
			// v0.18.7: the Coral Temple of the Tide (underwater Tier 3; com.projecthero.mod.coraltemple) -- a sub-section too
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.hideouts.coral_temple").withStyle(s -> s.withColor(com.projecthero.mod.coraltemple.CoralTempleMod.COLOUR).withBold(true)));
			para(lines, "projecthero.guide.hideouts.coral_temple.body");
			for (String part : new String[] { "tide", "traps", "boss", "reward" }) {
				blank(lines);
				head(lines, "projecthero.guide.hideouts.coral_temple." + part);
				para(lines, "projecthero.guide.hideouts.coral_temple." + part + ".body");
			}
			// v0.18.7: the Kree Warship (Tier 4, the End) -- a sub-section like the temple's (chapter counts unchanged)
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.hideouts.kree").withStyle(s -> s.withColor(com.projecthero.mod.kree.KreeWarshipMod.COLOUR).withBold(true)));
			para(lines, "projecthero.guide.hideouts.kree.body");
			for (String part : new String[] { "decks", "shields", "traps", "crew", "commander", "secret", "clearing" }) {
				blank(lines);
				head(lines, "projecthero.guide.hideouts.kree." + part);
				para(lines, "projecthero.guide.hideouts.kree." + part + ".body");
			}
			// v0.18.7: the Abyssal Research Rig (Tier 4, underwater) -- a sub-section like the Temple
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.hideouts.abyssal_rig").withStyle(s -> s.withColor(com.projecthero.mod.abyssalrig.RigPressure.COLOUR).withBold(true)));
			para(lines, "projecthero.guide.hideouts.abyssal_rig.body");
			for (String part : new String[] { "layout", "doors", "traps", "foes", "benthos", "clearing" }) {
				blank(lines);
				head(lines, "projecthero.guide.hideouts.abyssal_rig." + part);
				para(lines, "projecthero.guide.hideouts.abyssal_rig." + part + ".body");
			}
			blank(lines);
			para(lines, "projecthero.guide.hideouts.abyssal_rig.artifact");
			com.projecthero.mod.prison.PrisonGuide.addSection(lines); // v0.18.7: the Supervillain Prison
			// v0.18.7: Leviathan's Graveyard (underwater Tier 4) -- a sub-section like the Ancient Temple
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.hideouts.leviathan").withStyle(s -> s.withColor(com.projecthero.mod.leviathan.LeviathanMod.COLOUR).withBold(true)));
			para(lines, "projecthero.guide.hideouts.leviathan.body");
			for (String part : new String[] { "layout", "litany", "currents", "foes", "boss", "clearing" }) {
				blank(lines);
				head(lines, "projecthero.guide.hideouts.leviathan." + part);
				para(lines, "projecthero.guide.hideouts.leviathan." + part + ".body");
			}
			blank(lines);
			para(lines, "projecthero.guide.hideouts.leviathan.relic");
			// v0.18.7: the Ghost Galleon Wreck (rare Tier 3 underwater dungeon) -- a sub-section too (chapter counts unchanged)
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.galleon").withStyle(s -> s.withColor(com.projecthero.mod.ghostgalleon.GhostGalleonMod.COLOUR).withBold(true)));
			para(lines, "projecthero.guide.galleon.body");
			for (String part : new String[] { "decks", "air", "puzzle", "traps", "secret", "captain", "reward", "doubloon" }) {
				blank(lines);
				para(lines, "projecthero.guide.galleon." + part);
			}
			// v0.18.7: the Sunken Atlantean City (Tier 4) -- a sub-section like the temple
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.hideouts.sunken_city").withStyle(s -> s.withColor(com.projecthero.mod.atlantis.AtlantisMod.COLOUR).withBold(true)));
			para(lines, "projecthero.guide.hideouts.sunken_city.body");
			for (String part : new String[] { "air", "puzzle", "traps", "foes", "ritual", "charybdis", "clearing" }) {
				blank(lines);
				head(lines, "projecthero.guide.hideouts.sunken_city." + part);
				para(lines, "projecthero.guide.hideouts.sunken_city." + part + ".body");
			}
			blank(lines);
			para(lines, "projecthero.guide.hideouts.sunken_city.crown");
			// v0.18.7: Mephisto's Hell Gate (Tier 4, Nether) -- a sub-section like the temple (chapter counts unchanged)
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.hideouts.hell_gate").withStyle(s -> s.withColor(com.projecthero.mod.hellgate.HellGateClearing.COLOUR).withBold(true)));
			para(lines, "projecthero.guide.hideouts.hell_gate.body");
			for (String part : new String[] { "wings", "traps", "contracts", "foes", "mephisto", "rider", "clearing" }) {
				blank(lines);
				head(lines, "projecthero.guide.hideouts.hell_gate." + part);
				para(lines, "projecthero.guide.hideouts.hell_gate." + part + ".body");
			}
			blank(lines);
			para(lines, "projecthero.guide.hideouts.hell_gate.artifact");
		}));

		// v0.17.5: Sentry & the Void (CH_SENTRY) -- the two meters, both kits, the takeover and how to come back
		out.add(chapter("projecthero.guide.sentry", lines -> {
			lines.add(Component.translatable("projecthero.guide.sentry.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.sentry.body");
			blank(lines);
			for (String section : new String[] { "getting", "sun_trial", "meters", "thresholds", "body_stats", "suit", "reform", "cloc", "trial" }) { // v0.17.5 rework: + the suit, the trial; v0.18.11: Reform, CLOC
				head(lines, "projecthero.guide.sentry." + section);
				para(lines, "projecthero.guide.sentry." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.sentry.controls");
			for (String[] row : SENTRY_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.sentry.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.sentry.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.sentry.void_controls");
			for (String[] row : VOID_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.DARK_PURPLE)
						.append(Component.translatable("projecthero.sentry.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.sentry.ability." + row[1] + ".desc");
			}
			blank(lines);
			for (String section : new String[] { "takeover", "control", "world", "rooms", "help", "ending" }) {
				head(lines, "projecthero.guide.sentry." + section);
				para(lines, "projecthero.guide.sentry." + section + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.sentry.commands");
			para(lines, "projecthero.guide.sentry.commands.body");
		}));

		// v0.17.5: Power Armour (CH_POWER_ARMOUR) -- a Secondary power: frames, cores, tiers, the editor, the kit, the modules
		out.add(chapter("projecthero.guide.power_armour", lines -> {
			lines.add(Component.translatable("projecthero.guide.power_armour.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.power_armour.body");
			blank(lines);
			for (String section : new String[] { "getting", "entering", "cores" }) {
				head(lines, "projecthero.guide.power_armour." + section + "_head");
				para(lines, "projecthero.guide.power_armour." + section + "_text");
				blank(lines);
			}
			head(lines, "projecthero.guide.power_armour.tiers_head");
			para(lines, "projecthero.guide.power_armour.tiers_text");
			for (com.projecthero.mod.powerarmour.ArmourTier tier : com.projecthero.mod.powerarmour.ArmourTier.values()) {
				lines.add(Component.literal(" • ").withStyle(s -> s.withColor(tier.primary))
						.append(Component.translatable("projecthero.guide.power_armour.tier_line", Component.translatable(tier.translationKey()),
								Component.translatable("item.projecthero.power_armour_frame.tier_hint." + tier.id())).withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			for (String section : new String[] { "integrity", "editor" }) {
				head(lines, "projecthero.guide.power_armour." + section + "_head");
				para(lines, "projecthero.guide.power_armour." + section + "_text");
				blank(lines);
			}
			head(lines, "projecthero.guide.power_armour.controls");
			for (String[] row : new String[][] { { "R", "r" }, { "Shift+R", "sr" }, { "G", "g" }, { "Shift+G", "sg" }, { "Z", "z" },
					{ "Shift+Z", "sz" }, { "X", "x" }, { "C", "c" }, { "V", "v" }, { "Shift+V", "sv" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.guide.power_armour.k." + row[1]).withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			head(lines, "projecthero.guide.power_armour.modules_head");
			para(lines, "projecthero.guide.power_armour.modules_text");
			for (com.projecthero.mod.powerarmour.ModuleType m : com.projecthero.mod.powerarmour.ModuleType.values()) {
				lines.add(Component.literal(" • ").withStyle(ChatFormatting.AQUA)
						.append(Component.translatable(m.translationKey()).withStyle(ChatFormatting.WHITE))
						.append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
						.append(Component.translatable(m.translationKey() + ".desc").withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			head(lines, "projecthero.guide.power_armour.passives_head");
			para(lines, "projecthero.guide.power_armour.passives_text");
		}));

		// one chapter per ENABLED power (v0.14.8), in registration order (CHAPTER_POWER_BASE + i)
		for (Power power : Powers.enabled()) {
			out.add(powerChapter(power));
		}
		// v0.17.7: the Rebalance chapter (rebalanceChapterIndex), last so no index moves; it is filed second on the home page
		int rebalanceAt = out.size(); // v0.18.2: built last (below), once every power chapter it lists exists
		out.add(null);
		// v0.17.7: Space travel (spaceChapterIndex), after Rebalance so no index moves; filed under World. Phases 2/3 add to it.
		out.add(spaceChapter());
		// v0.18.2: Adam Warlock (adamWarlockChapterIndex), after Space so no index moves; filed under Marvel
		out.add(adamWarlockChapter(out));
		// v0.18.2: Arthur Pendragon (arthurChapterIndex), after Adam Warlock so no index moves; filed under Other Heroes
		out.add(arthurChapter(out));
		// v0.18.2: Power Rangers Dino Charge (dinoChargeChapterIndex), after Arthur so no index moves
		out.add(dinoChargeChapter());
		// v0.18.2: one chapter per Stand (standChapterIndex), after Dino Charge so no index moves
		for (com.projecthero.mod.stand.StandType st : STANDS) {
			out.add(standOwnChapter(st));
		}
		// v0.18.2: the X-Gene (xGeneChapterIndex), after the Stands so no index moves; filed under Mutants. Mutant powers go after it.
		out.add(xGeneChapter());
		// v0.18.2: Gambit (gambitChapterIndex), right after the X-Gene; filed under Mutants
		out.add(buildGambitChapter());
		out.add(buildRogueChapter()); // rogueChapterIndex
		// v0.18.7: the Viltrumite invasion (viltrumInvasionChapterIndex), after Rogue so no index moves; filed under Events
		out.add(chapter("projecthero.guide.viltrum_invasion", lines -> {
			para(lines, "projecthero.guide.viltrum_invasion.body");
			for (String section : new String[]{"trigger", "scout", "invasion", "outposts", "pylons", "pressure", "soldiers", "fighting", "bosses", "finale", "endings", // v0.18.8: pylons, fighting
					"viltrum", "rewards", "gear", "commands"}) { // v0.18.11: gear
				blank(lines);
				head(lines, "projecthero.guide.viltrum_invasion." + section);
				para(lines, "projecthero.guide.viltrum_invasion." + section + ".body");
			}
		}));
		// v0.18.7: Doctor Doom and his castle (doctorDoomChapterIndex), after the invasion so no index moves; filed under Events
		out.add(chapter("projecthero.guide.doctor_doom", lines -> {
			para(lines, "projecthero.guide.doctor_doom.body");
			// v0.18.11: his castle, the end of The Incursion; the Doomsday Clock is gone
			for (String section : new String[] { "trigger", "bridge", "emerald", "amethyst", "sisters", "throne", "phase1", "phase2", "phase3", "phase4", "fair", "losing", "reward", "commands" }) {
				blank(lines);
				head(lines, "projecthero.guide.doctor_doom." + section);
				para(lines, "projecthero.guide.doctor_doom." + section + ".body");
			}
		}));
		// v0.18.7: Luffy (luffyChapterIndex), after Doctor Doom so no index moves; filed under Other Heroes
		out.add(buildLuffyChapter());
		// v0.18.7: Asta (astaChapterIndex), after Luffy so no index moves; filed under Other Heroes
		out.add(AstaGuide.chapter());
		// v0.18.11: Ant-Man (antManChapterIndex), after Asta so no index moves; filed under Marvel
		out.add(AntManGuide.chapter());
		// v0.18.11: Doom's Armour (doomArmourChapterIndex), after Ant-Man so no index moves; filed under Marvel
		out.add(DoomArmourGuide.chapter());
		// v0.18.11: Shang-Chi (shangChiChapterIndex), after Doom's Armour so no index moves; filed under Marvel
		out.add(ShangChiGuide.chapter());
		// v0.18.11: Power Dampeners and Power Cuffs (dampenerChapterIndex), after Shang-Chi so no index moves; filed under Gear
		out.add(chapter("projecthero.guide.dampener", lines -> {
			para(lines, "projecthero.guide.dampener.body");
			for (String section : new String[] { "machine", "fuel", "inside", "suits", "villains", "breaking", "cuffs", "cuffed", "off", "criminals", "cells", "settings" }) {
				blank(lines);
				head(lines, "projecthero.guide.dampener." + section);
				para(lines, "projecthero.guide.dampener." + section + ".body");
			}
		}));
		// v0.18.11: the Viltrumite power (viltrumiteChapterIndex), after the Power Dampener so no index moves; filed under Marvel
		out.add(ViltrumiteGuide.chapter());
		out.add(IncursionGuide.chapter()); // v0.18.11: filed under Events
		out.set(rebalanceAt, rebalanceChapter(out));
		return out;
	}

	// ---- v0.16.7: the remade guidebook -- categories, icons and search ----

	/**
	 * v0.16.7 (user: "more sub menus like marvel, dc, quirks, miraculous"): the home page's tiles. Every chapter sits in
	 * exactly one category ({@link #categoryEntries}); {@link #index()} is all of them in this order.
	 *
	 * @param colour the tile's accent colour (ARGB)
	 * @param icons  item ids for the tile's icon, the first one that exists is used (client side)
	 */
	public enum Category {
		GETTING_STARTED("getting_started", 0xFFE8C66A, "projecthero:guidebook"),
		/** v0.17.7 (user: "in the guidebook at a rebalance section"): the Rebalance chapter, second on the home page (was Power Tiers). */
		REBALANCE("rebalance", 0xFF5FD068, "minecraft:anvil"),
		MARVEL("marvel", 0xFFE23A3A, "projecthero:iron_man_mark_3_helmet", "projecthero:vibranium_shield"),
		/** v0.18.2 (user: "call the powers mutants"): the X-Gene, Rogue, Gambit and Wolverine. */
		MUTANTS("mutants", 0xFFFFC43A, "projecthero:awakened_x_gene"),
		DC("dc", 0xFF3A8CFF, "projecthero:power_ring", "projecthero:kryptonian_crystal"),
		QUIRKS("quirks", 0xFF4FD08A, "projecthero:quirk_serum_random", "projecthero:one_for_all_vestige"),
		MIRACULOUS("miraculous", 0xFFFF5A8C, "projecthero:miraculous_box", "projecthero:ladybug_earrings"),
		OTHER("other", 0xFFB07AFF, "projecthero:mutagenic_serum", "projecthero:prismatic_serum"),
		/** v0.17.7 remake: lab devices, the Wardrobe / backpacks / Target Dummy and the Stark Sorting Station. */
		GEAR("gear", 0xFFB8C4D0, "projecthero:stark_fabricator", "minecraft:crafting_table"),
		WORLD("world", 0xFF8FD3C7, "projecthero:hideout_core", "minecraft:compass"),
		EVENTS("events", 0xFFFF9A3A, "projecthero:boss_trophy", "projecthero:supervillain_token"),
		/** v0.17.7 remake: squads, beam clashing, loot / alarms / progression. */
		SYSTEMS("systems", 0xFF7FD0FF, "projecthero:hero_vault", "minecraft:comparator");

		public final String id;
		public final int colour;
		public final String[] icons;

		Category(String id, int colour, String... icons) {
			this.id = id;
			this.colour = colour;
			this.icons = icons;
		}

		public String nameKey() {
			return "projecthero.guide.category." + id;
		}

		public String descKey() {
			return "projecthero.guide.category." + id + ".desc";
		}

		/** v0.17.7: whether this category files powers (the Rebalance chapter and the Balanced pill cover its list). */
		public boolean holdsPowers() {
			return this == MARVEL || this == MUTANTS || this == DC || this == QUIRKS || this == MIRACULOUS || this == OTHER;
		}
	}

	/** v0.17.7 remake: the home page's shelves, top to bottom. */
	public static final Category[][] HOME_SHELVES = {
			{ Category.GETTING_STARTED, Category.REBALANCE },
			{ Category.MARVEL, Category.MUTANTS, Category.DC, Category.QUIRKS, Category.MIRACULOUS, Category.OTHER },
			{ Category.GEAR, Category.WORLD, Category.EVENTS, Category.SYSTEMS } };

	/** v0.17.7: the lang key of each home shelf's label. */
	public static final String[] HOME_SHELF_KEYS = { "projecthero.guide.shelf.start", "projecthero.guide.shelf.powers",
			"projecthero.guide.shelf.world" };

	private static java.util.Map<Category, List<IndexEntry>> categoryEntries;
	private static int[] categoryOfChapter;

	/** One category's page: sub-headings (depth 1, not clickable) and chapter links (depth 1, or 2 under a sub-heading). */
	public static List<IndexEntry> categoryEntries(Category category) {
		buildCategories();
		List<IndexEntry> all = categoryEntries.get(category);
		if (all == null) {
			return List.of();
		}
		boolean hideMaster = hidden(CH_MASTER_CONTROL);
		int n = chapters().size();
		List<IndexEntry> shown = new ArrayList<>(all.size());
		for (IndexEntry e : all) {
			// v0.17.5: a link to a chapter that doesn't exist is dropped instead of crashing the list when drawn or clicked
			if (e.isHeading() || (e.chapterIndex() < n && !(hideMaster && hidden(e.chapterIndex())) && !heldBack(e.chapterIndex()))) {
				shown.add(e);
			}
		}
		return shown; // v0.17.4: the hidden Master Control page left out until the reader has woken it
	}

	/** v0.17.4: one category's full outline, hidden pages included (the index, tests). */
	public static List<IndexEntry> allCategoryEntries(Category category) {
		buildCategories();
		return categoryEntries.get(category);
	}

	/** How many chapters a category links. */
	public static int chapterCount(Category category) {
		int n = 0;
		for (IndexEntry e : categoryEntries(category)) {
			if (!e.isHeading()) {
				n++;
			}
		}
		return n;
	}

	/** The category a chapter is filed under (breadcrumbs, colours, the search results' dot). */
	public static Category categoryOf(int chapterIndex) {
		buildCategories();
		if (chapterIndex < 0 || chapterIndex >= categoryOfChapter.length || categoryOfChapter[chapterIndex] < 0) {
			return Category.GETTING_STARTED;
		}
		return Category.values()[categoryOfChapter[chapterIndex]];
	}

	/** The chapters of the category {@code chapterIndex} is in, in page order (the chapter page's "Next" link). */
	public static List<Integer> chaptersIn(Category category) {
		List<Integer> out = new ArrayList<>();
		for (IndexEntry e : categoryEntries(category)) {
			if (!e.isHeading()) {
				out.add(e.chapterIndex());
			}
		}
		return out;
	}

	/** v0.16.7: the chapter's list / header icon (an item id; the client falls back to the category's icon). */
	public static String iconOf(int chapterIndex) {
		buildCategories();
		String id = CHAPTER_ICONS.get(chapterIndex);
		if (id != null) {
			return id;
		}
		if (chapterIndex == rebalanceChapterIndex()) {
			return "minecraft:anvil"; // v0.17.7
		}
		if (chapterIndex == gambitChapterIndex()) {
			return "projecthero:gambit_suit_helmet"; // v0.18.2
		}
		if (chapterIndex == arthurChapterIndex()) {
			return "projecthero:excalibur"; // v0.18.2
		}
		if (chapterIndex == luffyChapterIndex()) {
			return "projecthero:gum_gum_fruit"; // v0.18.7
		}
		if (chapterIndex == astaChapterIndex()) {
			return "projecthero:five_leaf_grimoire"; // v0.18.7
		}
		if (chapterIndex == incursionChapterIndex()) {
			return "projecthero:latverian_shard"; // v0.18.11
		}
		if (chapterIndex == viltrumiteChapterIndex()) {
			return "projecthero:viltrumite_blood"; // v0.18.11
		}
		if (chapterIndex == dampenerChapterIndex()) {
			return "projecthero:power_dampener"; // v0.18.11
		}
		if (chapterIndex == shangChiChapterIndex()) {
			return "projecthero:ten_rings"; // v0.18.11
		}
		if (chapterIndex == doomArmourChapterIndex()) {
			return "projecthero:mask_of_doom"; // v0.18.11
		}
		if (chapterIndex == antManChapterIndex()) {
			return "projecthero:scott_lang_ant_man_suit"; // v0.18.11
		}
		if (chapterIndex == doctorDoomChapterIndex()) {
			return "projecthero:shard_of_dooms_mask"; // v0.18.7
		}
		if (chapterIndex == viltrumInvasionChapterIndex()) {
			return "projecthero:viltrumite_core"; // v0.18.7
		}
		if (chapterIndex == rogueChapterIndex()) {
			return "projecthero:rogue_suit_chestplate";
		}
		if (chapterIndex == xGeneChapterIndex()) {
			return "projecthero:awakened_x_gene"; // v0.18.2
		}
		if (chapterIndex == spaceChapterIndex()) {
			return "projecthero:space_helmet"; // v0.17.7
		}
		if (chapterIndex == dinoChargeChapterIndex()) {
			return "projecthero:red_energem"; // v0.18.2
		}
		for (com.projecthero.mod.stand.StandType st : STANDS) {
			if (chapterIndex == standChapterIndex(st)) {
				return "projecthero:stand_arrow"; // v0.18.2
			}
		}
		if (chapterIndex >= CH_QUIRK_BASE && chapterIndex < CH_VIPERION) { // only the Quirk chapters (v0.17.3: chapters added after them, like Shazam, crashed here)
		if (chapterIndex == adamWarlockChapterIndex()) {
			return "projecthero:sovereign_birthing_pod"; // v0.18.2
		}
			return "projecthero:quirk_serum_" + com.projecthero.mod.quirk.Quirk.values()[chapterIndex - CH_QUIRK_BASE].id;
		}
		return null;
	}

	/** The Quirk's own chapter (v0.16.7; the "Your Power" screen can show it). */
	public static Chapter quirkChapter(com.projecthero.mod.quirk.Quirk quirk) {
		if (quirk.standalone) {
			return chapters().get(CH_ALL_MIGHT); // v0.16.7: One For All's chapter is the All Might one
		}
		return chapters().get(CH_QUIRK_BASE + quirk.ordinal());
	}

	/** The Quirks overview chapter (v0.16.7). */
	public static Chapter quirksOverviewChapter() {
		return chapters().get(CH_QUIRKS);
	}

	private static final java.util.Map<Integer, String> CHAPTER_ICONS = new java.util.HashMap<>();

	static {
		icon(CH_OVERVIEW, "guidebook");
		icon(CH_SQUADS, "minecraft:shield");
		icon(CH_MUTATION, "mutagenic_serum");
		icon(CH_COMBOS, "prismatic_serum");
		icon(CH_STRUCTURES, "research_note");
		icon(CH_LOOT, "hero_vault"); // v0.17.5
		icon(CH_HIDEOUTS, "hideout_core"); // v0.17.5
		icon(CH_DEVICES, "overloaded_redstone_coil");
		icon(CH_STARK_SORTER, "stark_sorting_station");
		icon(CH_CITY, "daily_bulletin");
		icon(CH_CITY_SERVICES, "food_bank");
		icon(CH_THOR, "thor_armor_chestplate"); // the Mjolnir item renders tiny in a GUI slot
		icon(CH_IRON_MAN, "iron_man_mark_3_helmet");
		icon(CH_SPIDER_MAN, "spider_man_suit_helmet");
		icon(CH_PUNISHER, "punisher_pistol");
		icon(CH_SYMBIOTE, "symbiote_vial_filled");
		icon(CH_WOLVERINE, "adamantium_serum");
		icon(CH_HULK, "gamma_serum");
		icon(CH_MOON_KNIGHT, "moon_knight_helmet");
		icon(CH_SUPER_SOLDIER, "vibranium_shield");
		icon(CH_NOVA, "nova_corps_helmet");
		icon(CH_GHOST_RIDER, "mephisto_contract");
		icon(CH_GREEN_LANTERN, "power_ring");
		icon(CH_KRYPTONIAN, "kryptonian_crystal");
		icon(CH_CYBORG, "basic_circuit");
		icon(CH_FALCON, "falcon_wing_pack"); // v0.17.1
		icon(CH_BLUE_BEETLE, "scarab");
		icon(CH_ALL_MIGHT, "one_for_all_vestige");
		icon(CH_QUIRKS, "quirk_serum_random");
		icon(CH_LADYBUG, "ladybug_earrings");
		icon(CH_CAT_NOIR, "cat_ring");
		icon(CH_RENA_ROUGE, "fox_necklace");
		icon(CH_HAWK_MOTH, "butterfly_brooch");
		icon(CH_CARAPACE, "turtle_bracelet");
		icon(CH_PEGASUS, "horseshoe_glasses");
		icon(CH_VIPERION, "snake_bracelet");
		icon(CH_MULTIMOUSE, "mouse_pendant"); // v0.17.1
		icon(CH_QUEEN_BEE, "bee_comb"); // v0.17.2
		icon(CH_RYUKO, "dragon_choker"); // v0.17.3
		icon(CH_BLACK_PANTHER, "black_panther_necklace"); // v0.17.3 (v0.17.7: the crafted necklace, the whole suit)
		icon(CH_UNDEAD, "undead_card"); // v0.17.3
		icon(CH_SAIYAN, "saiyan_blood"); // v0.17.3
		icon(CH_POWER_ARMOUR, "power_armour_frame_diamond"); // v0.17.5
		icon(CH_OMNITRIX, "omnitrix"); // v0.17.1
		icon(CH_MASTER_CONTROL, "omnitrix"); // v0.17.4
		icon(CH_STANDS, "stand_arrow"); // v0.17.2
		icon(CH_SPIN, "zeppeli_steel_balls"); // v0.17.3
		icon(CH_STARFIRE, "tamaranean_starstone"); // v0.17.3
		icon(CH_RAVEN, "book_of_azarath"); // v0.17.3
		icon(CH_BEAST_BOY, "sakutia_serum"); // v0.17.3
		icon(CH_SHAZAM, "minecraft:lightning_rod"); // v0.17.3 (no Shazam item)
		icon(CH_DOCTOR_FATE, "helmet_pedestal"); // v0.17.3 (the helmet is no item any more)
		icon(CH_VISION, "mind_stone"); // v0.17.3
		icon(CH_SENTRY, "sentry_serum"); // v0.17.5
		icon(CH_SILVER_SURFER, "silver_surfer_board"); // v0.17.1
		icon(CH_SPEED_FORCE, "tachyon_device"); // v0.17.1
		icon(CH_MAX_STEEL, "max_steel_suit_helmet");
		icon(CH_TITAN_SHIFTER, "titan_serum");
		icon(CH_ZOMBIE_RAID, "zombie_horde");
		icon(CH_SUPERVILLAIN_RAID, "supervillain_token");
		icon(CH_TITAN, "boss_trophy");
		icon(CH_ABYSSAL_BEHEMOTH, "abyssal_core");
		icon(CH_OATHBREAKER, "broken_oath");
		icon(CH_DARKSEID_RAID, "mother_box");
		icon(CH_HORDES, "skeleton_horde");
		icon(CH_SYNDICATE, "kingpin_cane_icon");
		icon(CH_CARNAGE, "crimson_biomass");
		icon(CH_SENTINEL_PURGE, "trask_signal");
		icon(CH_ULTRON, "ultron_core");
		icon(CH_FROST_GIANTS, "casket_of_ancient_winters");
		icon(CH_ULTRON_CONTAGION, "override_spike");
		icon(CH_GALACTUS, "ultimate_nullifier_icon");
		icon(CH_CRIME, "police_scanner");
	}

	private static void icon(int chapter, String item) {
		CHAPTER_ICONS.put(chapter, item.contains(":") ? item : "projecthero:" + item);
	}

	private static synchronized void buildCategories() {
		if (categoryEntries != null) {
			return;
		}
		List<Chapter> all = chapters(); // make sure the flat list exists
		java.util.Map<Category, List<IndexEntry>> map = categoryMap(all);
		int[] of = new int[all.size()];
		java.util.Arrays.fill(of, -1);
		for (Category c : Category.values()) {
			for (IndexEntry e : map.get(c)) {
				if (!e.isHeading() && e.chapterIndex() < of.length) {
					of[e.chapterIndex()] = c.ordinal();
				}
			}
		}
		categoryOfChapter = of;
		categoryEntries = map;
	}

	/**
	 * Every category's outline, built from the chapter list {@code all} (pure: {@link #build} uses it for the Rebalance chapter
	 * before the list is published).
	 */
	private static java.util.Map<Category, List<IndexEntry>> categoryMap(List<Chapter> all) {
		java.util.Map<Category, List<IndexEntry>> map = new java.util.EnumMap<>(Category.class);
		for (Category c : Category.values()) {
			map.put(c, new ArrayList<>());
		}

		List<IndexEntry> start = map.get(Category.GETTING_STARTED);
		link(start, "projecthero.guide.overview", CH_OVERVIEW);

		// v0.17.7 (user: "in the guidebook at a rebalance section"): its own category, second on the home page
		link(map.get(Category.REBALANCE), "projecthero.guide.rebalance", rebalanceChapterIndex());

		List<IndexEntry> mutants = map.get(Category.MUTANTS); // v0.18.2
		link(mutants, "projecthero.guide.x_gene", xGeneChapterIndex());
		link(mutants, "projecthero.guide.gambit", gambitChapterIndex());
		link(mutants, "projecthero.guide.rogue", rogueChapterIndex());
		link(mutants, "projecthero.guide.wolverine", CH_WOLVERINE);

		List<IndexEntry> marvel = map.get(Category.MARVEL);
		link(marvel, "projecthero.guide.thor", CH_THOR);
		link(marvel, "projecthero.guide.iron_man", CH_IRON_MAN);
		link(marvel, "projecthero.guide.spider_man", CH_SPIDER_MAN);
		link(marvel, "projecthero.guide.hulk", CH_HULK);
		link(marvel, "projecthero.guide.super_soldier", CH_SUPER_SOLDIER);
		link(marvel, "projecthero.guide.punisher", CH_PUNISHER);
		link(marvel, "projecthero.guide.symbiote", CH_SYMBIOTE);
		link(marvel, "projecthero.guide.moon_knight", CH_MOON_KNIGHT);
		link(marvel, "projecthero.guide.ghost_rider", CH_GHOST_RIDER);
		link(marvel, "projecthero.guide.nova", CH_NOVA);
		link(marvel, "projecthero.guide.falcon", CH_FALCON); // v0.17.1
		link(marvel, "projecthero.guide.ant_man", antManChapterIndex()); // v0.18.11 (a Secondary power)
		link(marvel, "projecthero.guide.black_panther", CH_BLACK_PANTHER); // v0.17.3
		link(marvel, "projecthero.guide.doom_armour", doomArmourChapterIndex()); // v0.18.11
		link(marvel, "projecthero.guide.shang_chi", shangChiChapterIndex()); // v0.18.11
		link(marvel, "projecthero.guide.viltrumite", viltrumiteChapterIndex()); // v0.18.11
		link(marvel, "projecthero.guide.vision", CH_VISION); // v0.17.3
		link(marvel, "projecthero.guide.sentry", CH_SENTRY); // v0.17.5
		link(marvel, "projecthero.guide.adam_warlock", adamWarlockChapterIndex()); // v0.18.2
		link(marvel, "projecthero.guide.silver_surfer", CH_SILVER_SURFER); // v0.17.1

		List<IndexEntry> dc = map.get(Category.DC);
		link(dc, "projecthero.guide.green_lantern", CH_GREEN_LANTERN);
		link(dc, "projecthero.guide.kryptonian", CH_KRYPTONIAN);
		link(dc, "projecthero.guide.cyborg", CH_CYBORG);
		link(dc, "projecthero.guide.blue_beetle", CH_BLUE_BEETLE);
		link(dc, "projecthero.guide.speed_force_speedster", CH_SPEED_FORCE); // v0.17.1
		link(dc, "projecthero.guide.starfire", CH_STARFIRE); // v0.17.3: Teen Titans
		link(dc, "projecthero.guide.raven", CH_RAVEN); // v0.17.3: Teen Titans
		link(dc, "projecthero.guide.beast_boy", CH_BEAST_BOY); // v0.17.3
		link(dc, "projecthero.guide.shazam", CH_SHAZAM); // v0.17.3
		link(dc, "projecthero.guide.doctor_fate", CH_DOCTOR_FATE); // v0.17.3
		// Hero-Tier powers that are still generated power chapters (Super Speed / the Flash, v0.14.13)
		for (int i = 0; i < Powers.enabled().size(); i++) {
			if (Powers.isHeroTier(Powers.enabled().get(i))) {
				dc.add(new IndexEntry(Component.translatable(Powers.enabled().get(i).nameKey()), 1, CHAPTER_POWER_BASE + i));
			}
		}

		List<IndexEntry> quirks = map.get(Category.QUIRKS);
		link(quirks, "projecthero.guide.quirks", CH_QUIRKS);
		sub(quirks, "projecthero.guide.sub.quirks");
		// v0.16.7: One For All is listed with the other Quirks (its chapter is the All Might one)
		for (com.projecthero.mod.quirk.Quirk q : com.projecthero.mod.quirk.Quirk.values()) {
			quirks.add(new IndexEntry(Component.translatable("projecthero.guide.quirk." + q.id), 2,
					q.standalone ? CH_ALL_MIGHT : CH_QUIRK_BASE + q.ordinal()));
		}

		List<IndexEntry> miraculous = map.get(Category.MIRACULOUS);
		link(miraculous, "projecthero.guide.ladybug", CH_LADYBUG);
		link(miraculous, "projecthero.guide.cat_noir", CH_CAT_NOIR);
		link(miraculous, "projecthero.guide.rena_rouge", CH_RENA_ROUGE);
		link(miraculous, "projecthero.guide.hawk_moth", CH_HAWK_MOTH);
		link(miraculous, "projecthero.guide.carapace", CH_CARAPACE);
		link(miraculous, "projecthero.guide.pegasus", CH_PEGASUS);
		link(miraculous, "projecthero.guide.viperion", CH_VIPERION);
		link(miraculous, "projecthero.guide.multimouse", CH_MULTIMOUSE); // v0.17.1
		link(miraculous, "projecthero.guide.queen_bee", CH_QUEEN_BEE); // v0.17.2
		link(miraculous, "projecthero.guide.ryuko", CH_RYUKO); // v0.17.3

		List<IndexEntry> other = map.get(Category.OTHER);
		sub(other, "projecthero.guide.sub.other_heroes");
		other.add(new IndexEntry(Component.translatable("projecthero.guide.max_steel"), 2, CH_MAX_STEEL));
		other.add(new IndexEntry(Component.translatable("projecthero.guide.titan_shifter"), 2, CH_TITAN_SHIFTER));
		if (com.projecthero.mod.omnitrix.OmnitrixFeature.enabled()) {
			other.add(new IndexEntry(Component.translatable("projecthero.guide.omnitrix"), 2, CH_OMNITRIX)); // v0.17.1
			other.add(new IndexEntry(Component.translatable("projecthero.guide.omnitrix.master"), 2, CH_MASTER_CONTROL)); // v0.17.4: hidden until woken
		}
		other.add(new IndexEntry(Component.translatable("projecthero.guide.stand"), 2, CH_STANDS)); // v0.17.2
		for (com.projecthero.mod.stand.StandType st : STANDS) {
			other.add(new IndexEntry(Component.translatable("projecthero.guide.stand." + st.id()), 2, standChapterIndex(st))); // v0.18.2
		}
		other.add(new IndexEntry(Component.translatable("projecthero.guide.spin"), 2, CH_SPIN)); // v0.17.3: next to Stands
		other.add(new IndexEntry(Component.translatable("projecthero.guide.undead"), 2, CH_UNDEAD)); // v0.17.3
		other.add(new IndexEntry(Component.translatable("projecthero.guide.saiyan"), 2, CH_SAIYAN)); // v0.17.3
		other.add(new IndexEntry(Component.translatable("projecthero.guide.asta"), 2, astaChapterIndex())); // v0.18.7: Asta (Black Clover)
		other.add(new IndexEntry(Component.translatable("projecthero.guide.arthur"), 2, arthurChapterIndex())); // v0.18.2: Arthur Pendragon (Fate)
		other.add(new IndexEntry(Component.translatable("projecthero.guide.luffy"), 2, luffyChapterIndex())); // v0.18.7: Luffy (the Gum-Gum Fruit)
		other.add(new IndexEntry(Component.translatable("projecthero.guide.dino_charge"), 2, dinoChargeChapterIndex())); // v0.18.2: Power Rangers Dino Charge
		other.add(new IndexEntry(Component.translatable("projecthero.guide.power_armour"), 2, CH_POWER_ARMOUR)); // v0.17.5: a Secondary power
		sub(other, "projecthero.guide.sub.mutations");
		other.add(new IndexEntry(Component.translatable("projecthero.guide.mutation"), 2, CH_MUTATION));
		other.add(new IndexEntry(Component.translatable("projecthero.guide.combos"), 2, CH_COMBOS));
		List<Power> powers = new ArrayList<>(Powers.enabled());
		for (PowerCategory category : PowerCategory.values()) {
			boolean started = false;
			for (int i = 0; i < powers.size(); i++) {
				if (powers.get(i).category() != category || Powers.isHeroTier(powers.get(i))) {
					continue;
				}
				if (!started) {
					other.add(new IndexEntry(Component.translatable(category.translationKey()), 1, -1));
					started = true;
				}
				other.add(new IndexEntry(Component.translatable(powers.get(i).nameKey()), 2, CHAPTER_POWER_BASE + i));
			}
		}

		List<IndexEntry> events = map.get(Category.EVENTS);
		sub(events, "projecthero.guide.sub.raids");
		for (int[] row : new int[][] { { CH_ZOMBIE_RAID }, { CH_SUPERVILLAIN_RAID }, { CH_DARKSEID_RAID }, { CH_HORDES }, { CH_SYNDICATE },
				{ CH_SENTINEL_PURGE }, { CH_ULTRON }, { CH_ULTRON_CONTAGION }, { CH_FROST_GIANTS }, { CH_GALACTUS }, { CH_CRIME } }) {
			events.add(new IndexEntry(all.get(row[0]).title(), 2, row[0]));
		}
		events.add(new IndexEntry(all.get(viltrumInvasionChapterIndex()).title(), 2, viltrumInvasionChapterIndex())); // v0.18.7
		events.add(new IndexEntry(all.get(doctorDoomChapterIndex()).title(), 2, doctorDoomChapterIndex())); // Doctor Doom's castle
		events.add(new IndexEntry(all.get(incursionChapterIndex()).title(), 2, incursionChapterIndex())); // v0.18.11
		sub(events, "projecthero.guide.sub.bosses");
		for (int ch : new int[] { CH_TITAN, CH_ABYSSAL_BEHEMOTH, CH_OATHBREAKER, CH_CARNAGE }) {
			events.add(new IndexEntry(all.get(ch).title(), 2, ch));
		}

		// v0.17.7 remake: Gear & Suits / World / Systems split out of "Items, Places & Crafting" and "Getting Started"
		List<IndexEntry> gear = map.get(Category.GEAR);
		link(gear, "projecthero.guide.devices", CH_DEVICES);
		link(gear, "projecthero.guide.stark_sorter", CH_STARK_SORTER);
		link(gear, "projecthero.guide.dampener", dampenerChapterIndex()); // v0.18.11

		List<IndexEntry> world = map.get(Category.WORLD);
		link(world, "projecthero.guide.structures", CH_STRUCTURES);
		link(world, "projecthero.guide.hideouts", CH_HIDEOUTS); // v0.17.5
		link(world, "projecthero.guide.city", CH_CITY);
		link(world, "projecthero.guide.city_services", CH_CITY_SERVICES);
		link(world, "projecthero.guide.space", spaceChapterIndex()); // v0.17.7

		List<IndexEntry> systems = map.get(Category.SYSTEMS);
		link(systems, "projecthero.guide.squads", CH_SQUADS);
		link(systems, "projecthero.guide.beam_clash", CH_BEAM_CLASH); // v0.17.3
		link(systems, "projecthero.guide.loot", CH_LOOT); // v0.17.5: loot, alarms and progression
		return map;
	}

	// ---- v0.17.7: links and the Rebalance chapter (the power tiers were removed on 2026-11-27) ----

	/** The style insertion that marks a chapter line as a link: {@code LINK + chapterIndex}. */
	public static final String LINK = "projecthero:goto:";

	/** The Rebalance chapter (after every power chapter, so no earlier index moves; filed second on the home page). */
	/** v0.17.7: the Space chapter (right after Rebalance). */
	public static int spaceChapterIndex() {
		return rebalanceChapterIndex() + 1;
	}

	/**
	 * v0.18.2: everything about one Stand and nothing about the others -- what it is, its rules, the Stamina bar, then its keys. The I
	 * screen shows this page to its user.
	 */
	private static Chapter standOwnChapter(com.projecthero.mod.stand.StandType st) {
		String g = "projecthero.guide.stand." + st.id();
		return chapter(g, lines -> {
			lines.add(Component.translatable("projecthero.guide.stand.tier").withStyle(ChatFormatting.LIGHT_PURPLE));
			para(lines, g + ".body");
			blank(lines);
			String[] own = switch (st.id()) {
				case "star_platinum" -> new String[] { "stats", "summon", "time_stop", "menu" };
				case "the_world" -> new String[] { "time_stop" };
				case "tusk" -> new String[] { "acts", "crippled", "spin", "finale", "travel" };
				default -> new String[] { "rewind" };
			};
			for (String e : own) {
				head(lines, g + "." + e);
				para(lines, g + "." + e + ".body");
				blank(lines);
			}
			for (String e : new String[] { "stamina", "rule" }) {
				head(lines, "projecthero.guide.stand." + e);
				para(lines, "projecthero.guide.stand." + e + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.stand.controls");
			if (st == com.projecthero.mod.stand.StandType.STAR_PLATINUM) {
				for (String[] row : new String[][] { { "H", "summon" }, { "N", "pose" }, { "Shift+N", "menu" }, { "LMB", "punch" },
						{ "LMB", "mining" }, { "R", "platinum_smash" }, { "Hold R", "ora_barrage" }, { "Shift+R", "star_finger" },
						{ "G", "ora_chase" }, { "Shift+G", "bearing_flick" }, { "X", "stand_jump" }, { "Shift+X", "ora_rush" },
						{ "Z", "star_breaker" }, { "Shift+Z", "the_world" }, { "V", "stand_guard" }, { "Shift+V", "stand_grab" },
						{ "C", "super_inhale" }, { "Shift+C", "ora_uppercut" } }) {
					lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
							.append(Component.translatable("projecthero.stand.move." + row[1]).withStyle(ChatFormatting.WHITE)));
					para(lines, "projecthero.stand.move." + row[1] + ".desc");
				}
				return;
			}
			for (String[] row : new String[][] { { "H", "summon_any" }, { "N", "pose_any" }, { "Shift+N", "menu" } }) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.stand.move." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.stand.move." + row[1] + ".desc");
			}
			// Tusk has a moveset per Act: each Act under its own heading, with only what is new in it
			java.util.List<com.projecthero.mod.stand.StandMove> rows = new java.util.ArrayList<>();
			java.util.Map<Integer, Integer> acts = new java.util.HashMap<>();
			if (st == com.projecthero.mod.stand.StandType.TUSK) {
				java.util.Set<String> seen = new java.util.HashSet<>();
				for (int a = 1; a <= 4; a++) {
					acts.put(rows.size(), a);
					for (com.projecthero.mod.stand.StandMove m : com.projecthero.mod.stand.StandType.tuskAct(a).moves()) {
						if (seen.add(m.nameKey())) {
							rows.add(m);
						}
					}
				}
			} else {
				rows.addAll(st.moves());
			}
			for (int i = 0; i < rows.size(); i++) {
				com.projecthero.mod.stand.StandMove m = rows.get(i);
				if (acts.containsKey(i)) {
					lines.add(Component.translatable(g + ".act", acts.get(i), com.projecthero.mod.stand.Tusk.xpFor(acts.get(i))).withStyle(ChatFormatting.YELLOW));
					if (acts.get(i) == 4) {
						lines.add(Component.literal(" LMB  ").withStyle(ChatFormatting.GOLD)
								.append(Component.translatable("projecthero.stand.move.tusk_fists").withStyle(ChatFormatting.WHITE)));
						para(lines, "projecthero.stand.move.tusk_fists.desc");
					}
				}
				String k = switch (m.slot()) {
					case 1 -> "R";
					case 2 -> "G";
					case 3 -> "X";
					case 4 -> "Z";
					case 5 -> "V";
					default -> "C";
				};
				k = m.shift() ? (m.held() ? "Shift+hold " : "Shift+") + k : m.held() && (m.slot() == 1 || m.slot() == 3) ? "Hold " + k : k;
				lines.add(Component.literal(" " + k + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable(m.nameKey()).withStyle(ChatFormatting.WHITE)));
				para(lines, m.descKey());
			}
		});
	}

	/** v0.18.7: the Dino Charge chapter (the I menu). */
	public static Chapter dinoChargeChapterPage() {
		return chapters().get(dinoChargeChapterIndex());
	}

	/** v0.18.2: the Power Rangers Dino Charge chapter (right after Arthur Pendragon). */
	public static int dinoChargeChapterIndex() {
		return arthurChapterIndex() + 1;
	}

	/** v0.18.2: the Dino Charge chapter's shared sections, in order (heading key + {@code .body}). */
	public static final java.util.List<String> DINO_CHARGE_SECTIONS = java.util.List.of("team", "temple", "trial_resonance", "trial_quest",
			"morph", "no_timer", "super_charge", "zord_strike", "zord_summon", "zord_ride", "megazord", "team_bond", "passives");

	/**
	 * v0.18.2: Power Rangers Dino Charge (docs/DINO_CHARGE_DESIGN.md) -- the temple, the Energem Trial, morphing, the Charger, Super
	 * Charge, Team Bond, then each Ranger's controls from the kit's {@code idsOf}.
	 */
	private static Chapter dinoChargeChapter() {
		return chapter("projecthero.guide.dino_charge", lines -> {
			lines.add(Component.translatable("projecthero.guide.dino_charge.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.dino_charge.body");
			blank(lines);
			for (String section : DINO_CHARGE_SECTIONS) {
				head(lines, "projecthero.guide.dino_charge." + section);
				para(lines, "projecthero.guide.dino_charge." + section + ".body");
				blank(lines);
			}
			com.projecthero.mod.hero.AbilitySlot[] slots = { com.projecthero.mod.hero.AbilitySlot.SLOT_1, com.projecthero.mod.hero.AbilitySlot.SLOT_2,
					com.projecthero.mod.hero.AbilitySlot.SLOT_3, com.projecthero.mod.hero.AbilitySlot.SLOT_4,
					com.projecthero.mod.hero.AbilitySlot.SLOT_5, com.projecthero.mod.hero.AbilitySlot.SLOT_6 };
			for (com.projecthero.mod.dinocharge.Energem k : com.projecthero.mod.dinocharge.Energem.values()) {
				head(lines, "projecthero.guide.dino_charge.controls." + k.heroKey);
				com.projecthero.mod.dinocharge.RangerKitApi kit = com.projecthero.mod.dinocharge.RangerKits.of(k);
				for (int i = 0; i < slots.length; i++) {
					String[] ids = kit.idsOf(slots[i]);
					for (int j = 0; j < Math.min(2, ids.length); j++) {
						lines.add(Component.literal(" " + SLOT_LABELS[i][j] + "  ").withStyle(ChatFormatting.GOLD)
								.append(Component.translatable("projecthero.miraculous.ability." + ids[j]).withStyle(ChatFormatting.WHITE)));
						para(lines, "projecthero.miraculous.ability." + ids[j] + ".desc");
					}
				}
				// v0.18.7: riding this Ranger's Zord
				lines.add(Component.translatable("projecthero.guide.dino_charge.zord_keys." + k.heroKey).withStyle(ChatFormatting.AQUA));
				for (String move : com.projecthero.mod.dinocharge.zord.ZordMoves.guideIds(k.zord)) {
					lines.add(Component.literal(" " + com.projecthero.mod.dinocharge.zord.ZordMoves.keyLabel(move) + "  ").withStyle(ChatFormatting.GOLD)
							.append(Component.translatable("projecthero.dinocharge.zord_move." + move).withStyle(ChatFormatting.WHITE)));
					para(lines, "projecthero.dinocharge.zord_move." + move + ".desc");
				}
				blank(lines);
			}
			// v0.18.8: the four three-Zord formations
			head(lines, "projecthero.guide.dino_charge.formations");
			para(lines, "projecthero.guide.dino_charge.formations.body");
			blank(lines);
			for (com.projecthero.mod.dinocharge.zord.MegazordFormation f : com.projecthero.mod.dinocharge.zord.MegazordFormation.values()) {
				head(lines, "projecthero.guide.dino_charge.formation." + f.id);
				para(lines, "projecthero.guide.dino_charge.formation." + f.id + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.dino_charge.arm_forms");
			para(lines, "projecthero.guide.dino_charge.arm_forms.body");
			blank(lines);
			// v0.18.7: the Megazord's keys
			head(lines, "projecthero.guide.dino_charge.megazord_keys");
			for (String move : com.projecthero.mod.dinocharge.zord.ZordMoves.megazordGuideIds()) {
				lines.add(Component.literal(" " + com.projecthero.mod.dinocharge.zord.ZordMoves.keyLabel(move) + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.dinocharge.zord_move." + move).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.dinocharge.zord_move." + move + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.dino_charge.commands");
			para(lines, "projecthero.guide.dino_charge.commands.body");
		});
	}


	/** v0.18.2: Adam Warlock's chapter (right after Space). */
	public static int adamWarlockChapterIndex() {
		return spaceChapterIndex() + 1;
	}

	/** v0.18.2 Adam Warlock (docs/ADAM_WARLOCK_DESIGN.md): the story ("Him"), the bars, the cocoon, the controls. */
	private static Chapter adamWarlockChapter(List<Chapter> built) {
		return chapter("projecthero.guide.adam_warlock", lines -> {
			lines.add(Component.translatable("projecthero.guide.adam_warlock.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.adam_warlock.body");
			blank(lines);
			for (String section : ADAM_WARLOCK_SECTIONS) {
				head(lines, "projecthero.guide.adam_warlock." + section + "_head");
				para(lines, "projecthero.guide.adam_warlock." + section + "_text");
				blank(lines);
			}
			head(lines, "projecthero.guide.adam_warlock.controls");
			for (String[] row : ADAM_WARLOCK_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.adam_warlock.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.adam_warlock.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.adam_warlock.commands");
			para(lines, "projecthero.guide.adam_warlock.commands.body");
		});
	}

	/** v0.18.2: Adam Warlock's sections, in order (each a {@code _head} and a {@code _text} key). */
	public static final java.util.List<String> ADAM_WARLOCK_SECTIONS = java.util.List.of("him", "getting", "body", "energy", "strain", "cocoon", "suit"); // v0.18.7: + the armour
	/**
	 * v0.17.7 space travel (docs/SPACE_DESIGN.md): how to get there, air and life support, gravity, the places and the new
	 * items. Phase 2 (terrain, structures) and phase 3 (mobs, the Ares Colossus) add sections to {@link #SPACE_SECTIONS}.
	 */
	private static Chapter spaceChapter() {
		return chapter("projecthero.guide.space", lines -> {
			para(lines, "projecthero.guide.space.body");
			blank(lines);
			for (String section : SPACE_SECTIONS) {
				if (VILTRUM_SPACE_SECTIONS.contains(section) && com.projecthero.mod.viltrumite.ViltrumiteMod.held()) {
					continue; // v0.18.7: Planet Viltrum is held back from the public release (ReleaseGate)
				}
				head(lines, "projecthero.guide.space." + section);
				para(lines, "projecthero.guide.space." + section + ".body");
				blank(lines);
			}
		});
	}

	/** v0.18.2 Arthur Pendragon's chapter (docs/ARTHUR_PENDRAGON_DESIGN.md): the sword, the 13 Seals, the passives, the moves. */
	private static Chapter arthurChapter(List<Chapter> sofar) {
		return chapter("projecthero.guide.arthur", lines -> {
			lines.add(Component.translatable("projecthero.guide.arthur.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.arthur.body");
			blank(lines);
			for (String section : new String[] { "getting", "caliburn", "lady", "form", "skin", "excalibur", "seals", "milestones", "weakness", "passives", "mana" }) {
				head(lines, "projecthero.guide.arthur." + section + "_head");
				para(lines, "projecthero.guide.arthur." + section + "_text");
				blank(lines);
			}
			// v0.18.7: Avalon, the endgame unlock, marked
			head(lines, "projecthero.guide.arthur.avalon_head");
			para(lines, "projecthero.guide.arthur.avalon_text");
			blank(lines);
			head(lines, "projecthero.guide.arthur.knights_head");
			for (int i = 0; i < com.projecthero.mod.arthur.ArthurSeals.KNIGHTS.length; i++) {
				String k = com.projecthero.mod.arthur.ArthurSeals.KNIGHTS[i];
				lines.add(Component.literal(" " + com.projecthero.mod.arthur.ArthurSeals.roman(i + 1) + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.arthur.knight." + k).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.arthur.seal." + k);
			}
			blank(lines);
			head(lines, "projecthero.guide.arthur.controls");
			for (String[] row : ARTHUR_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.arthur.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.arthur.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.arthur.commands");
			para(lines, "projecthero.guide.arthur.commands.body");
		});
	}

	/** v0.18.7: the Space chapter's Planet Viltrum sections (left out while the Viltrumites are held back). */
	public static final java.util.Set<String> VILTRUM_SPACE_SECTIONS = java.util.Set.of("viltrum", "viltrum_star_chart", "viltrum_cities", "imperial_arena");

	/** v0.17.7: the Space chapter's sections, in order (each has a heading key and a {@code .body} key). */
	public static final java.util.List<String> SPACE_SECTIONS = java.util.List.of("getting_there", "rocket", "rocket_flight", "rocket_home", "air", "life_support", "beds", "no_powers", "items", "space_suit", "jetpack", "oxygen_filler",
			"gravity", "moon", "moon_terrain", "moon_dunes", "moon_shadow", "moon_maw", "moon_village", "moonfolk", "moon_quest", "lunar_base", "mars", "mars_terrain", "mars_dunes", "mars_olympus", "mars_crystal", "crimsonite", "mars_finds", "dust_storms", "martian_ruins", "martian_city", "martians", "mars_rover", "sandworm", "worm_blade", "mars_trials", "mars_prison", "mars_surrender", "mars_matches", "kharak", "gladiator_gear", "giant", "icy_moon",
			"icy_terrain", "crashed_ship", "belt", "belt_mining", "voidmaw", "pirate_outpost",
			"viltrum", "viltrum_star_chart", "viltrum_cities", "imperial_arena", // v0.18.7: Planet Viltrum
			"hud", "every_team", // v0.18.5: space replayable for every team
			// v0.17.7 phase 3: the space mobs, the Ares Colossus and the new gear
			"lunar_sentinel", "lost_astronaut", "dust_lurker", "hollow", "martian_raider", "cryo_stalker", "space_pirate", "ares_colossus", "eclipse_toad", "moonbite", "star_alloy", "ares_items", "reactor_cell");

	public static int rebalanceChapterIndex() {
		return CHAPTER_POWER_BASE + Powers.enabled().size();
	}

	/** The chapter a link line opens, or -1 when {@code line} is not a link. */
	public static int linkTarget(Component line) {
		String ins = line == null ? null : line.getStyle().getInsertion();
		if (ins == null || !ins.startsWith(LINK)) {
			return -1;
		}
		try {
			return Integer.parseInt(ins.substring(LINK.length()));
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	/** The translation key of a chapter's title ("projecthero.guide.thor"), or "" for a literal title / bad index. */
	public static String titleKey(int chapterIndex) {
		if (!validChapter(chapterIndex)) {
			return "";
		}
		return titleKey(chapters().get(chapterIndex));
	}

	private static String titleKey(Chapter ch) {
		return ch != null && ch.title().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "";
	}

	/** Whether this chapter's power is signed off as balanced ({@link Rebalance#BALANCED}). */
	public static boolean isBalanced(int chapterIndex) {
		return Rebalance.isBalanced(titleKey(chapterIndex));
	}

	/** Whether a chapter is a power's page (filed under a power category; not an overview like Quirks or Mutations). */
	public static boolean isPowerChapter(int chapterIndex) {
		buildCategories();
		return powerChapters(categoryEntries).containsKey(chapterIndex);
	}

	/** The power chapters in book order (Marvel, DC, Quirks, Miraculous, Other), each once, with the category it is filed under. */
	private static java.util.Map<Integer, Category> powerChapters(java.util.Map<Category, List<IndexEntry>> map) {
		java.util.Map<Integer, Category> out = new java.util.LinkedHashMap<>();
		for (Category c : Category.values()) {
			if (!c.holdsPowers()) {
				continue;
			}
			for (IndexEntry e : map.get(c)) {
				int ch = e.chapterIndex();
				if (e.isHeading() || ch == CH_QUIRKS || ch == CH_STANDS || ch == CH_MUTATION || ch == CH_COMBOS || ch == CH_MASTER_CONTROL
						|| ch == xGeneChapterIndex() || heldBack(ch)) { // v0.18.2: held-back powers aren't listed
					continue;
				}
				out.putIfAbsent(ch, c);
			}
		}
		return out;
	}

	/** How many power chapters there are, and how many of them are balanced: {balanced, total}. */
	public static int[] balancedCount() {
		buildCategories();
		int balanced = 0, total = 0;
		for (int ch : powerChapters(categoryEntries).keySet()) {
			total++;
			if (isBalanced(ch)) {
				balanced++;
			}
		}
		return new int[] { balanced, total };
	}

	/**
	 * v0.17.7 (user: "have it say how many are being worked on aswell and then also have a percentage bar for completion that
	 * includes powers being worked on"): {balanced, in progress, total} over the power chapters.
	 */
	public static int[] rebalanceProgress() {
		buildCategories();
		int balanced = 0, inProgress = 0, total = 0;
		for (int ch : powerChapters(categoryEntries).keySet()) {
			total++;
			if (isBalanced(ch)) {
				balanced++;
			} else if (Rebalance.isInProgress(titleKey(ch))) {
				inProgress++;
			}
		}
		return new int[] { balanced, inProgress, total };
	}

	/** The Rebalance completion: balanced powers count in full, powers in progress count half. Rounded down, 0-100. */
	public static int rebalancePercent(int balanced, int inProgress, int total) {
		if (total <= 0) {
			return 0;
		}
		return Math.max(0, Math.min(100, (int) Math.floor((balanced + 0.5 * inProgress) * 100.0 / total)));
	}

	/** "2 balanced · 7 in progress · 56 to go", each count in its group's colour. */
	public static Component rebalanceSummary(int balanced, int inProgress, int total) {
		Component dot = Component.literal(" \u00B7 ").withStyle(ChatFormatting.DARK_GRAY);
		return Component.empty()
				.append(Component.translatable("projecthero.guide.rebalance.n_balanced", balanced).withStyle(s -> s.withColor(BALANCED_GREEN)))
				.append(dot)
				.append(Component.translatable("projecthero.guide.rebalance.n_in_progress", inProgress).withStyle(s -> s.withColor(IN_PROGRESS_AMBER)))
				.append(dot)
				.append(Component.translatable("projecthero.guide.rebalance.n_to_go", Math.max(0, total - balanced - inProgress))
						.withStyle(s -> s.withColor(REBALANCE_GREY)));
	}

	/** The not-yet-rebalanced grey (text; the bar's empty part is a darker grey). */
	public static final int REBALANCE_GREY = 0xA0A0AC;

	/** v0.17.7: a chapter line drawn as the segmented Rebalance bar (its text, "8% complete", is the bar's label). */
	public static final String REBALANCE_BAR = "projecthero:rebalance_bar";

	public static boolean isRebalanceBar(Component line) {
		return line != null && REBALANCE_BAR.equals(line.getStyle().getInsertion());
	}

	/**
	 * v0.17.7 (user: "remove the power tiers from the mod please, in the guidebook at a rebalance section; for now I'd say black
	 * panther and captain america is balanced, put that in the guidebook as a way for me to keep track of things"): every power
	 * chapter, each a link, under "Balanced" (from {@link Rebalance#BALANCED}) or "Not yet rebalanced" (grouped by franchise).
	 * Built from the chapter list, so a new power shows up here by itself.
	 */
	private static Chapter rebalanceChapter(List<Chapter> all) {
		java.util.Map<Integer, Category> powers = powerChapters(categoryMap(all));
		return chapter("projecthero.guide.rebalance", lines -> {
			para(lines, "projecthero.guide.rebalance.intro");
			// v0.17.7 (user): the counts and the segmented bar at the top, the same as the home page's card
			int b0 = 0, i0 = 0;
			for (int ch : powers.keySet()) {
				String k = titleKey(all.get(ch));
				b0 += Rebalance.isBalanced(k) ? 1 : 0;
				i0 += !Rebalance.isBalanced(k) && Rebalance.isInProgress(k) ? 1 : 0;
			}
			blank(lines);
			lines.add(rebalanceSummary(b0, i0, powers.size()));
			lines.add(Component.translatable("projecthero.guide.rebalance.percent", rebalancePercent(b0, i0, powers.size()))
					.withStyle(s -> s.withColor(0xFFFFFF).withBold(true).withInsertion(REBALANCE_BAR)));
			lines.add(Component.translatable("projecthero.guide.rebalance.formula").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
			blank(lines);
			para(lines, "projecthero.guide.rebalance.hint");
			blank(lines);
			int balanced = 0;
			for (int ch : powers.keySet()) {
				balanced += Rebalance.isBalanced(titleKey(all.get(ch))) ? 1 : 0;
			}
			lines.add(Component.translatable("projecthero.guide.rebalance.balanced").withStyle(s -> s.withColor(BALANCED_GREEN).withBold(true))
					.append(Component.literal("  (" + balanced + ")").withStyle(ChatFormatting.DARK_GRAY)));
			if (balanced == 0) {
				lines.add(Component.literal("  ").append(Component.translatable("projecthero.guide.rebalance.none"))
						.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
			}
			for (int ch : powers.keySet()) {
				if (Rebalance.isBalanced(titleKey(all.get(ch)))) {
					lines.add(rebalanceLink(all, ch, "\u2714 ", BALANCED_GREEN, ChatFormatting.WHITE));
				}
			}
			blank(lines);
			int inProgress = 0;
			for (int ch : powers.keySet()) {
				inProgress += Rebalance.isInProgress(titleKey(all.get(ch))) ? 1 : 0;
			}
			if (inProgress > 0) {
				lines.add(Component.translatable("projecthero.guide.rebalance.in_progress").withStyle(s -> s.withColor(IN_PROGRESS_AMBER).withBold(true))
						.append(Component.literal("  (" + inProgress + ")").withStyle(ChatFormatting.DARK_GRAY)));
				for (int ch : powers.keySet()) {
					if (Rebalance.isInProgress(titleKey(all.get(ch)))) {
						lines.add(rebalanceLink(all, ch, "▶ ", IN_PROGRESS_AMBER, ChatFormatting.WHITE));
					}
				}
				blank(lines);
			}
			lines.add(Component.translatable("projecthero.guide.rebalance.pending").withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD)
					.append(Component.literal("  (" + (powers.size() - balanced - inProgress) + ")").withStyle(ChatFormatting.DARK_GRAY)));
			Category group = null;
			for (var e : powers.entrySet()) {
				if (Rebalance.isBalanced(titleKey(all.get(e.getKey()))) || Rebalance.isInProgress(titleKey(all.get(e.getKey())))) {
					continue;
				}
				if (e.getValue() != group) {
					group = e.getValue();
					lines.add(Component.literal(" ").append(Component.translatable(group.nameKey())).withStyle(s -> s.withColor(0x8FA3B8).withItalic(true)));
				}
				lines.add(rebalanceLink(all, e.getKey(), "\u2022 ", 0x8A8A96, ChatFormatting.GRAY));
			}
		});
	}

	/** The Balanced group's colour (its heading, ticks and the list pill). */
	public static final int BALANCED_GREEN = 0x5FD068;
	/** The In progress group's colour. */
	public static final int IN_PROGRESS_AMBER = 0xF0B040;

	/** One clickable Rebalance line: "  ✔ Super Soldier (Captain America)" -- the marker, the chapter's title, any second name. */
	private static Component rebalanceLink(List<Chapter> all, int ch, String marker, int markerColour, ChatFormatting titleColour) {
		net.minecraft.network.chat.MutableComponent line = Component.literal("  " + marker).withStyle(s -> s.withColor(markerColour))
				.append(all.get(ch).title().copy().withStyle(titleColour));
		String aka = Rebalance.ALSO_KNOWN_AS.get(titleKey(all.get(ch)));
		if (aka != null) {
			line.append(Component.literal(" (").append(Component.translatable(aka)).append(")").withStyle(ChatFormatting.DARK_GRAY));
		}
		return line.withStyle(s -> s.withInsertion(LINK + ch));
	}

	private static List<IndexEntry> buildIndex() {
		List<IndexEntry> idx = new ArrayList<>();
		boolean first = true;
		for (Category c : Category.values()) {
			section(idx, c.nameKey(), !first);
			first = false;
			idx.addAll(allCategoryEntries(c)); // v0.17.4: the full outline (hidden pages included; the pages filter them)
		}
		return idx;
	}

	private static void section(List<IndexEntry> idx, String key, boolean spacerBefore) {
		if (spacerBefore) {
			idx.add(new IndexEntry(Component.empty(), 0, -1));
		}
		idx.add(new IndexEntry(Component.translatable(key).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), 0, -1));
	}

	private static void sub(List<IndexEntry> idx, String key) {
		idx.add(new IndexEntry(Component.translatable(key), 1, -1));
	}

	private static void link(List<IndexEntry> idx, String titleKey, int chapterIndex) {
		idx.add(new IndexEntry(Component.translatable(titleKey), 1, chapterIndex));
	}

	// ---- v0.16.7: search ----

	/**
	 * One search result.
	 *
	 * @param chapter    the chapter it is in
	 * @param line       the line of {@link Chapter#lines()} that matched, or -1 for a match in the chapter's title
	 * @param section    the section heading the line sits under (or the chapter title), for the result's second label
	 * @param text       the matched text: the whole line (the screen cuts a window around the match)
	 * @param matchStart where the match starts in {@code text}
	 * @param matchLength the query's length
	 */
	public record SearchHit(int chapter, int line, String section, String text, int matchStart, int matchLength) {
	}

	/** At most this many results (the list is sorted best first). */
	public static final int MAX_HITS = 200;
	/** At most this many body-text hits from one chapter, so one huge chapter doesn't bury the rest. */
	private static final int MAX_HITS_PER_CHAPTER = 6;

	private static Object searchLanguage;
	private static List<String[]> searchText;

	/**
	 * v0.16.7 (user: "add a search bar"): case-insensitive search across every chapter's title, section headings and
	 * body text. Title matches come first, then section headings, then body text, each in book order.
	 */
	public static List<SearchHit> search(String query) {
		List<SearchHit> titles = new ArrayList<>();
		List<SearchHit> heads = new ArrayList<>();
		List<SearchHit> body = new ArrayList<>();
		String q = query == null ? "" : query.trim().toLowerCase(java.util.Locale.ROOT);
		if (q.isEmpty()) {
			return titles;
		}
		List<Chapter> all = chapters();
		List<String[]> text = searchText();
		for (int c = 0; c < all.size() && c < text.size(); c++) {
			if (c == CH_OMNITRIX && !com.projecthero.mod.omnitrix.OmnitrixFeature.enabled()) {
				continue; // v0.17.1: not public yet
			}
			if (hidden(c)) {
				continue; // v0.17.4: the Master Control page stays a secret until woken
			}
			Chapter ch = all.get(c);
			String title = ch.title().getString();
			int t = title.toLowerCase(java.util.Locale.ROOT).indexOf(q);
			if (t >= 0) {
				titles.add(new SearchHit(c, -1, title, title, t, q.length()));
			}
			String[] lines = text.get(c);
			String section = title;
			int bodyHits = 0;
			// v0.17.5 crash fix: never read past either list (the cached text and a rebuilt page can differ in length)
			int count = Math.min(lines.length, ch.lines().size());
			for (int i = 0; i < count; i++) {
				boolean isHead = isSectionLine(ch.lines().get(i));
				String plain = ch.lines().get(i).getString();
				if (isHead && !plain.isBlank()) {
					section = plain;
				}
				int at = lines[i].indexOf(q);
				if (at < 0) {
					continue;
				}
				if (isHead) {
					heads.add(new SearchHit(c, i, section, plain, at, q.length()));
				} else if (bodyHits < MAX_HITS_PER_CHAPTER) {
					body.add(new SearchHit(c, i, section, plain, at, q.length()));
					bodyHits++;
				}
			}
		}
		titles.addAll(heads);
		titles.addAll(body);
		return titles.size() > MAX_HITS ? new ArrayList<>(titles.subList(0, MAX_HITS)) : titles;
	}

	/** A section heading line: drawn bold by {@link #head} (and the bold unit / traversal titles). */
	public static boolean isSectionLine(Component line) {
		if (line.getStyle().isBold()) {
			return true;
		}
		for (Component sib : line.getSiblings()) {
			if (sib.getStyle().isBold()) {
				return true;
			}
		}
		return false;
	}

	/** Every chapter's lines, lower-cased, cached until the language changes. */
	private static List<String[]> searchText() {
		Object lang = net.minecraft.locale.Language.getInstance();
		if (searchText == null || searchLanguage != lang) {
			List<String[]> out = new ArrayList<>();
			for (Chapter ch : chapters()) {
				String[] lines = new String[ch.lines().size()];
				for (int i = 0; i < lines.length; i++) {
					lines[i] = ch.lines().get(i).getString().toLowerCase(java.util.Locale.ROOT);
				}
				out.add(lines);
			}
			searchText = out;
			searchLanguage = lang;
		}
		return searchText;
	}

	// ---- v0.16.7: the Quirk chapters ----

	/** The Quirks overview: how a Quirk is gained, the serums, the meter, the moves, the craftable suit and the Erasure rule. */
	private static Chapter quirksOverview() {
		return chapter("projecthero.guide.quirks", lines -> {
			lines.add(Component.translatable("projecthero.guide.quirks.tier").withStyle(ChatFormatting.GREEN));
			para(lines, "projecthero.guide.quirks.body");
			blank(lines);
			// v0.17.1 framework: the meter bands, Plus Ultra and combo routes
			for (String s : new String[] { "get", "serums", "meter", "bands", "plus_ultra", "combos", "controls", "suit", "erasure" }) {
				head(lines, "projecthero.guide.quirks." + s);
				para(lines, "projecthero.guide.quirks." + s + ".body");
				blank(lines);
			}
			head(lines, "projecthero.guide.quirks.list");
			for (com.projecthero.mod.quirk.Quirk q : com.projecthero.mod.quirk.Quirk.values()) {
				lines.add(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY)
						.append(Component.translatable("projecthero.quirk." + q.id).withStyle(s -> s.withColor(q.meterColour & 0xFFFFFF)))
						.append(Component.literal("  "))
						.append(Component.translatable("projecthero.quirk." + q.id + ".hero").withStyle(ChatFormatting.GRAY)));
			}
			blank(lines);
			para(lines, "projecthero.guide.quirks.one_for_all");
		});
	}

	/**
	 * v0.16.7: one Quirk's chapter. v0.17.1 (user: "make them have more information ... include the quirk combos"): built
	 * from {@link com.projecthero.mod.quirk.QuirkInfo} -- the same live kit data and lang as the "Your Power" screen -- and
	 * laid out on its own pages ({@link #pageBreak}): the Quirk and how to get it; the meter (every band's range, damage and
	 * effect, push past 100, pacing, the overload); Plus Ultra and the ultimate; every key's tap / Shift / hold move with its
	 * cooldown; the COMBOS page; then passives, survival, the costume set perk, the suit's pieces and the Erased rule.
	 */
	private static Chapter quirk(com.projecthero.mod.quirk.Quirk q) {
		String k = "projecthero.guide.quirk." + q.id;
		return chapter(k, lines -> {
			com.projecthero.mod.quirk.QuirkInfo.header(lines, q);
			para(lines, k + ".body");
			blank(lines);
			head(lines, "projecthero.guide.quirks.get");
			para(lines, "projecthero.guide.quirks.get.short");
			lines.add(Component.translatable("projecthero.guide.quirks.serum",
					Component.translatableWithFallback("item.projecthero.quirk_serum_" + q.id, "Quirk Serum (" + q.quirkName + ")"))
					.withStyle(ChatFormatting.LIGHT_PURPLE));
			lines.add(pageBreak());
			com.projecthero.mod.quirk.QuirkInfo.meter(lines, q, null);
			lines.add(pageBreak());
			com.projecthero.mod.quirk.QuirkInfo.plusUltra(lines, q, null, com.projecthero.mod.quirk.QuirkInfo.LETTERS);
			lines.add(pageBreak());
			com.projecthero.mod.quirk.QuirkInfo.controls(lines, q, com.projecthero.mod.quirk.QuirkInfo.LETTERS, Component.literal("N"));
			lines.add(pageBreak());
			com.projecthero.mod.quirk.QuirkInfo.combos(lines, q, com.projecthero.mod.quirk.QuirkInfo.LETTERS);
			lines.add(pageBreak());
			com.projecthero.mod.quirk.QuirkInfo.passives(lines, q);
			blank(lines);
			com.projecthero.mod.quirk.QuirkInfo.survival(lines, q);
			blank(lines);
			com.projecthero.mod.quirk.QuirkInfo.suitPerk(lines, q, null);
			blank(lines);
			// v0.16.7 (user): the hero suit is craftable armour now (a Quirk never changes your look)
			head(lines, "projecthero.guide.quirks.suit");
			para(lines, "projecthero.guide.quirks.suit.short");
			com.projecthero.mod.quirk.item.QuirkSuits.Suit suit = com.projecthero.mod.quirk.item.QuirkSuits.Suit.of(q);
			for (net.minecraft.world.item.ArmorItem.Type t : suit.pieces()) { // v0.16.7: Ingenium has no helmet
				lines.add(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY)
						.append(com.projecthero.mod.quirk.item.QuirkSuits.piece(q, t).getDescription().copy().withStyle(ChatFormatting.WHITE)));
			}
			lines.add(Component.translatable("projecthero.guide.quirks.suit.recipe", net.minecraft.world.item.Items.IRON_INGOT.getDescription(),
					suit.main.getDescription(), suit.accent.getDescription()).withStyle(ChatFormatting.LIGHT_PURPLE));
			if (q == com.projecthero.mod.quirk.Quirk.DARK_SHADOW) {
				para(lines, "projecthero.guide.quirk.dark_shadow.bird");
			}
			if (q == com.projecthero.mod.quirk.Quirk.ENGINE) {
				para(lines, "projecthero.guide.quirk.engine.suit");
			}
			blank(lines);
			head(lines, "projecthero.guide.quirks.erased");
			para(lines, q == com.projecthero.mod.quirk.Quirk.ERASURE ? "projecthero.guide.quirks.erased.self" : "projecthero.guide.quirks.erased.body");
		});
	}

	/** v0.17.1: the style marker of a forced page break (an empty line; the book starts a new page after it). */
	public static final String PAGE_BREAK = "projecthero:page_break";

	/** v0.17.1: a forced page break in a chapter (the Quirk chapters' Meter / Plus Ultra / Moves / Combos pages). */
	public static Component pageBreak() {
		return Component.empty().withStyle(s -> s.withInsertion(PAGE_BREAK));
	}

	public static boolean isPageBreak(Component line) {
		return PAGE_BREAK.equals(line.getStyle().getInsertion());
	}

	/**
	 * The single power's guide entry: category, flavour, all six abilities with descriptions, passive
	 * traits and (if any) the serum recipe / mutation trigger. Reused verbatim by the in-game
	 * "current power" info screen (opened with I) so the two never drift.
	 */
	public static Chapter powerChapter(Power power) {
		return powerChapter(power, -1);
	}

	/**
	 * Same entry. The second argument is vestigial (it used to carry Empowered-Zombie research
	 * progress, removed in v0.10.3); any value is ignored.
	 */
	public static Chapter powerChapter(Power power, int ignored) {
		return chapter(power.nameKey(), lines -> {
			lines.add(Component.translatable(power.category().translationKey()).withStyle(ChatFormatting.DARK_AQUA));
			para(lines, power.descKey());
			blank(lines);
			head(lines, "projecthero.guide.power.abilities");
			if (power.abilities().isEmpty()) {
				// v0.14.5: a passive-only power (Super Regeneration) has no keys at all
				lines.add(Component.translatable("projecthero.guide.power.no_abilities",
						Component.translatable(power.nameKey())).withStyle(ChatFormatting.GRAY));
			}
			for (AbilitySlot slot : AbilitySlot.values()) {
				Ability a = power.ability(slot);
				if (a == null) {
					continue;
				}
				lines.add(Component.literal(" " + slot.defaultKey() + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable(a.nameKey()).withStyle(ChatFormatting.WHITE)));
				para(lines, a.descKey());
			}
			if (com.projecthero.mod.hero.power.p22.PlantManipulationHandlers.KEY.equals(power.key())) {
				// v0.17.1 Chlorokinesis revamp: the hold move, the meter, the survival kit
				blank(lines);
				head(lines, "projecthero.guide.chlorokinesis.holds");
				Ability g = power.ability(AbilitySlot.SLOT_2);
				lines.add(Component.literal(" Hold G  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable(g.nameKey() + ".hold").withStyle(ChatFormatting.WHITE)));
				para(lines, g.nameKey() + ".hold.desc");
				blank(lines);
				head(lines, "projecthero.guide.chlorokinesis.meter");
				para(lines, "projecthero.guide.chlorokinesis.meter.body");
				blank(lines);
				head(lines, "projecthero.guide.chlorokinesis.survival");
				para(lines, "projecthero.guide.chlorokinesis.survival.body");
			}
			blank(lines);
			head(lines, "projecthero.guide.power.passives");
			for (String pk : power.passiveKeys()) {
				lines.add(Component.literal(" • ").append(Component.translatable(pk)).withStyle(ChatFormatting.GRAY));
			}
			blank(lines);
			boolean heroTier = Powers.isHeroTier(power);
			if (heroTier) {
				// v0.14.13: no serum -- the Speed Force
				head(lines, "projecthero.guide.super_speed.origin");
				para(lines, "projecthero.guide.super_speed.origin.body");
			}
			if (power.serum() != null && !heroTier) {
				lines.add(Component.translatable("projecthero.guide.power.serum",
						Component.translatable(power.serum().resultName())).withStyle(ChatFormatting.LIGHT_PURPLE));
				lines.add(Component.translatable("projecthero.guide.power.base",
						Component.literal(power.serum().basePotion())).withStyle(ChatFormatting.GRAY));
				lines.add(Component.translatable("projecthero.guide.power.additives",
						Component.literal(String.join(", ", power.serum().additives()))).withStyle(ChatFormatting.GRAY));
				if (power.serum().fuel() != null) {
					lines.add(Component.translatable("projecthero.guide.power.fuel",
							Component.literal(power.serum().fuel())).withStyle(ChatFormatting.GRAY));
				}
			}
			if (com.projecthero.mod.hero.power.p04.SuperSpeedHandlers.KEY.equals(power.key())) {
				// v0.14.11: the Flash Suit and its ring
				blank(lines);
				head(lines, "projecthero.guide.flash_suit");
				para(lines, "projecthero.guide.flash_suit.body");
			}
			if (power.trigger() != null && !heroTier) {
				lines.add(Component.translatable("projecthero.guide.power.trigger",
						Component.translatable(power.trigger().descKey())).withStyle(ChatFormatting.YELLOW));
				if (power.trigger().labDeviceKey() != null) {
					lines.add(Component.translatable("projecthero.guide.power.device",
							Component.translatable(power.trigger().labDeviceKey())).withStyle(ChatFormatting.GRAY));
				}
			}
			if (!heroTier && com.projecthero.mod.hero.power.p04.SuperSpeedHandlers.KEY.equals(power.key())) {
				// v0.14.21: Super Speed is a mutation again; the Speed Force stays as a second, serum-free way in
				blank(lines);
				head(lines, "projecthero.guide.super_speed.origin");
				para(lines, "projecthero.guide.super_speed.origin.body");
			}
		});
	}

	/** Power Combos chapter rows: lang key suffix, then the two mutations the pair needs. */
	private static final String[][] COMBOS = {
			{"strength_flight", PowerCombos.STRENGTH, PowerCombos.FLIGHT},
			{"speed_electrokinesis", PowerCombos.SPEED, PowerCombos.ELECTRO},
			{"water_electrokinesis", PowerCombos.WATER, PowerCombos.ELECTRO},
			{"geokinesis_strength", PowerCombos.GEO, PowerCombos.STRENGTH},
			{"cryokinesis_water", PowerCombos.CRYO, PowerCombos.WATER},
			{"pyrokinesis_flight", PowerCombos.PYRO, PowerCombos.FLIGHT},
			{"energy_absorption_laser", PowerCombos.ENERGY, PowerCombos.LASER},
			{"wind_fire", "power_24_wind_manipulation", PowerCombos.PYRO},
			{"shadow_teleportation", "power_19_shadow_manipulation", "power_11_teleportation"},
	};

	/** v0.16.1: the Frost Giant Assault chapter, every enemy described up front. */
	public static Chapter frostGiantsChapter() {
		return chapter("projecthero.guide.frost_giants", lines -> {
			para(lines, "projecthero.guide.frost_giants.body");
			for (String section : new String[] { "ladder", "trigger", "arena", "cold", "braziers", "waves", "laufey", "ymir", "casket",
					"weakness", "rewards", "gear", "thor", "commands" }) {
				blank(lines);
				head(lines, "projecthero.guide.frost_giants." + section);
				para(lines, "projecthero.guide.frost_giants." + section + ".body");
			}
			blank(lines);
			head(lines, "projecthero.guide.frost_giants.enemies");
			for (String id : new String[] { "rime_hound", "jotun_raider", "frost_shaman", "ice_brute", "frost_giant_warlord", "king_laufey" }) {
				blank(lines);
				lines.add(Component.translatable("entity.projecthero." + id).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
				para(lines, "projecthero.guide.frost_giants.unit." + id);
			}
		});
	}

	private interface Body {
		void fill(List<Component> lines);
	}

	/**
	 * v0.17.1: the Omnitrix -- what it is, getting it (the meteor, the Meteor Scanner), the controls (the watch raised, the scroll
	 * dial, the slap), the timer and recharge, the lock, every alien on the dial (playable ones with their moves, the rest
	 * "coming soon"), and the Containment Pod with its damage warning. Built from the alien registry, so a kit added later shows up.
	 */
	private static Chapter omnitrix() {
		return chapter("projecthero.guide.omnitrix", lines -> {
			lines.add(Component.translatable("projecthero.guide.omnitrix.tier").withStyle(ChatFormatting.GREEN));
			para(lines, "projecthero.guide.omnitrix.body");
			blank(lines);
			for (String section : new String[] { "getting", "scanner", "controls", "timer", "lock" }) {
				head(lines, "projecthero.guide.omnitrix." + section);
				para(lines, "projecthero.guide.omnitrix." + section + ".body");
				blank(lines);
			}
			// v0.17.1: the keys, the rules, the roster and every alien's full page (body, passives, weaknesses, each move with its
			// cooldown and description) come from OmnitrixInfo -- the same builder as the "Your Power" (I) screen
			com.projecthero.mod.omnitrix.OmnitrixInfo.controls(lines, com.projecthero.mod.omnitrix.OmnitrixInfo.LETTERS);
			blank(lines);
			com.projecthero.mod.omnitrix.OmnitrixInfo.rules(lines, com.projecthero.mod.omnitrix.OmnitrixInfo.LETTERS);
			blank(lines);
			com.projecthero.mod.omnitrix.OmnitrixInfo.roster(lines, com.projecthero.mod.omnitrix.OmnitrixInfo.LETTERS, null);
			blank(lines);
			head(lines, "projecthero.guide.omnitrix.aliens");
			para(lines, "projecthero.guide.omnitrix.aliens.body");
			for (com.projecthero.mod.omnitrix.alien.Aliens.Alien a : com.projecthero.mod.omnitrix.alien.Aliens.all()) {
				blank(lines);
				com.projecthero.mod.omnitrix.OmnitrixInfo.alienPage(lines, a, com.projecthero.mod.omnitrix.OmnitrixInfo.LETTERS, null);
			}
			// v0.17.2: the Recalibrated Omnitrix -- how to recalibrate, its dial and its ten aliens
			blank(lines);
			head(lines, "projecthero.guide.omnitrix.recal");
			para(lines, "projecthero.guide.omnitrix.recal.body");
			para(lines, "projecthero.guide.omnitrix.recal.os"); // v0.18.3: Master Control brings the prototype aliens to its dial
			para(lines, "projecthero.guide.omnitrix.recal.how");
			para(lines, "projecthero.guide.omnitrix.recal.recipe");
			blank(lines);
			com.projecthero.mod.omnitrix.OmnitrixInfo.roster(lines, com.projecthero.mod.omnitrix.OmnitrixInfo.LETTERS, null,
					com.projecthero.mod.omnitrix.alien.Aliens.recalibrated());
			for (com.projecthero.mod.omnitrix.alien.Aliens.Alien a : com.projecthero.mod.omnitrix.alien.Aliens.recalibrated()) {
				blank(lines);
				com.projecthero.mod.omnitrix.OmnitrixInfo.alienPage(lines, a, com.projecthero.mod.omnitrix.OmnitrixInfo.LETTERS, null);
			}
			blank(lines);
			lines.add(Component.translatable("projecthero.guide.omnitrix.pod").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
			lines.add(Component.translatable("projecthero.guide.omnitrix.pod.warning").withStyle(ChatFormatting.RED));
			para(lines, "projecthero.guide.omnitrix.pod.body");
			para(lines, "projecthero.guide.omnitrix.pod.recipe");
		});
	}

	private static Chapter chapter(String titleKey, Body body) {
		List<Component> lines = new ArrayList<>();
		try {
			body.fill(lines);
		} catch (RuntimeException e) {
			// v0.17.5: a chapter whose builder throws shows a placeholder line -- it used to take the whole book (and the game) down
			report("Building chapter " + titleKey, e);
			lines.add(pageError());
		}
		addArmourLine(titleKey, lines);
		return new Chapter(Component.translatable(titleKey), lines);
	}

	/**
	 * v0.18.2: the transformation armour rule, one line under the page's first line ({@code TransformArmourLockSources}); nothing on the
	 * pages of powers it leaves alone. v0.18.11: a page can have its own wording ({@code TransformArmourLockSources.guideLine}).
	 */
	static void addArmourLine(String titleKey, List<Component> lines) {
		String key = com.projecthero.mod.armor.TransformArmourLockSources.guideLine(titleKey);
		if (key == null && kwamiChapter(titleKey)) {
			key = "projecthero.guide.armour_lock";
		}
		if (key != null) {
			lines.add(Math.min(1, lines.size()), Component.translatable(key).withStyle(ChatFormatting.RED));
		}
	}

	/** The page of a Miraculous hero. */
	private static boolean kwamiChapter(String titleKey) {
		for (com.projecthero.mod.miraculous.Kwami k : com.projecthero.mod.miraculous.Kwami.values()) {
			if (titleKey.equals("projecthero.guide." + k.heroKey)) {
				return true;
			}
		}
		return false;
	}

	/** v0.18.11: "2 points, 60 charge + 3 a second, 20 s cooldown after it ends" for a Green Lantern construct. */
	private static Component greenLanternNumbers(com.projecthero.mod.greenlantern.construct.ConstructType t) {
		String k = "projecthero.guide.green_lantern.numbers.";
		net.minecraft.network.chat.MutableComponent out = Component.literal("  ").append(t.points() == 0 ? Component.translatable(k + "free")
				: Component.translatable(t.points() == 1 ? k + "point" : k + "points", t.points()));
		String cost = net.minecraft.util.Mth.ceil(t.initialCost()) + "";
		if (t == com.projecthero.mod.greenlantern.construct.ConstructType.EMERALD_CANNON) {
			cost += "-" + net.minecraft.util.Mth.ceil(com.projecthero.mod.greenlantern.GreenLanternConfig.CANNON_COST_MAX);
		}
		out.append(", ").append(Component.translatable(k + "cost", cost));
		if (t.upkeepPerSec() > 0f) {
			float u = t.upkeepPerSec();
			out.append(Component.translatable(k + "upkeep", u == Math.round(u) ? String.valueOf(Math.round(u)) : String.valueOf(u)));
		}
		int cd = com.projecthero.mod.greenlantern.construct.GreenLanternConstructs.fullCooldown(t);
		if (cd > 0) {
			out.append(", ").append(Component.translatable(com.projecthero.mod.greenlantern.construct.GreenLanternConstructs.coolsAfterItEnds(t)
					? k + "cooldown_after" : k + "cooldown", cd / 20));
		}
		return out.withStyle(ChatFormatting.DARK_GREEN);
	}

	private static void para(List<Component> lines, String key) {
		lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
	}

	private static void head(List<Component> lines, String key) {
		lines.add(Component.translatable(key).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
	}

	private static void blank(List<Component> lines) {
		lines.add(Component.empty());
	}
}
