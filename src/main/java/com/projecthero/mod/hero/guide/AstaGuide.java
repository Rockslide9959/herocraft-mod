package com.projecthero.mod.hero.guide;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaConfig;
import com.projecthero.mod.asta.AstaForm;
import com.projecthero.mod.asta.AstaUnlocks;
import com.projecthero.mod.asta.data.AstaState;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 Asta's Guidebook chapter ({@link HeroPackGuide#astaChapterIndex}) and the I menu's two tabs (Moves, Forms), built here so the
 * shared guide file only gains a few lines. Text lives in {@code assets/projecthero_asta/lang/en_us.json}.
 */
public final class AstaGuide {
	/** {key label, move id} in the HUD's order; each shows the move's name in the three tiers and {@code projecthero.asta.move.<id>.desc}. */
	public static final String[][] CONTROLS = { { "R", "combo" }, { "Shift+R", "thrust" }, { "G", "slash" }, { "Hold G", "return" },
			{ "Shift+G", "toss" }, { "Z", "cleave" }, { "Hold Z", "rush" }, { "Shift+Z", "blink" }, { "X", "leap" }, { "Shift+X", "dodge" },
			{ "C", "parry" }, { "Shift+C", "smash" }, { "V", "switch" }, { "Shift+V", "cleanse" } };
	static final String[] TOWER = { "tower", "floors", "guards", "archivist", "grimoire", "devil" };
	static final String[] KIT = { "tough", "anti_magic", "parry", "stamina", "swords", "slayer", "dweller", "destroyer", "katana" };
	static final String[] FORMS = { "base", "partial", "full", "union", "inner" };

	private AstaGuide() {
	}

	public static HeroPackGuide.Chapter chapter() {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("projecthero.guide.asta.tier").withStyle(ChatFormatting.GOLD));
		para(lines, "projecthero.guide.asta.body");
		blank(lines);
		// v0.18.8 revamp: the Unlocks page -- every requirement, toughness and damage per form, the parry cooldown, Union's duration
		lines.add(HeroPackGuide.pageBreak());
		unlocksPage(lines);
		lines.add(HeroPackGuide.pageBreak());
		sections(lines, TOWER);
		sections(lines, KIT);
		sections(lines, FORMS);
		// v0.18.7 rework: what every move hits for, per form
		head(lines, "projecthero.guide.asta.damage");
		para(lines, "projecthero.guide.asta.damage.body");
		for (AstaForm f : AstaForm.values()) {
			lines.add(Component.translatable(f.nameKey()).withStyle(f == AstaForm.DEVIL_UNION ? ChatFormatting.RED : ChatFormatting.GOLD));
			damage(lines, f);
		}
		blank(lines);
		controls(lines, null);
		head(lines, "projecthero.guide.asta.commands");
		para(lines, "projecthero.guide.asta.commands.body");
		HeroPackGuide.addArmourLine("projecthero.guide.asta", lines); // v0.18.11: no armour in Devil Union
		return new HeroPackGuide.Chapter(Component.translatable("projecthero.guide.asta"), lines);
	}

	/**
	 * v0.18.8 the Unlocks page (user: "make the forms obtainable via certain stuff and requirements similar to saiyan"): what earns each
	 * form and sword, then per form what it takes off a hit and what its moves deal, the parry's cooldown and how long Devil Union lasts.
	 */
	static void unlocksPage(List<Component> lines) {
		head(lines, "projecthero.guide.asta.unlocks");
		para(lines, "projecthero.guide.asta.unlocks.body");
		blank(lines);
		for (AstaUnlocks.Unlock u : AstaUnlocks.Unlock.values()) {
			lines.add(Component.translatable(u.nameKey()).withStyle(u == AstaUnlocks.Unlock.UNION ? ChatFormatting.RED : ChatFormatting.GOLD));
			para(lines, u.needKey());
		}
		blank(lines);
		head(lines, "projecthero.guide.asta.per_form");
		para(lines, "projecthero.guide.asta.per_form.body");
		for (AstaForm f : AstaForm.values()) {
			lines.add(Component.translatable(f.nameKey()).withStyle(f == AstaForm.DEVIL_UNION ? ChatFormatting.RED : ChatFormatting.GOLD));
			tough(lines, f);
			damage(lines, f);
		}
		blank(lines);
		head(lines, "projecthero.guide.asta.timers");
		lines.add(Component.translatable("projecthero.guide.asta.timers.parry", AstaConfig.CD_PARRY / 20, AstaConfig.CD_DODGE / 20f).withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("projecthero.guide.asta.timers.union", Math.round(AstaConfig.UNION_DRAIN),
				Math.round(AstaConfig.STAMINA_MAX / AstaConfig.UNION_DRAIN), AstaConfig.UNION_COOLDOWN / 20).withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("projecthero.guide.asta.timers.orb", AstaConfig.ORB_TICKS / 20).withStyle(ChatFormatting.GRAY)); // v0.18.10
		blank(lines);
	}

	/** The form's damage cut: all hits and magic hits. */
	private static void tough(List<Component> lines, AstaForm f) {
		float all = com.projecthero.mod.asta.AstaDamage.tierFactor(f), magic = Math.min(all, com.projecthero.mod.asta.AstaDamage.magicTaken(f));
		lines.add(Component.translatable("projecthero.guide.asta.form_tough", Math.round((1f - all) * 100f), Math.round((1f - magic) * 100f))
				.withStyle(ChatFormatting.AQUA));
	}

	/** The I menu's Moves tab: the kit, the swords, his unlock progress and every key. */
	public static HeroPackGuide.Chapter movesTab(Player p) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("projecthero.guide.asta.tier").withStyle(ChatFormatting.GOLD));
		para(lines, "projecthero.guide.asta.body");
		blank(lines);
		progress(lines, p);
		sections(lines, KIT);
		controls(lines, p == null ? null : Asta.form(p));
		head(lines, "projecthero.guide.asta.commands");
		para(lines, "projecthero.guide.asta.commands.body");
		return new HeroPackGuide.Chapter(Component.translatable("projecthero.guide.asta.tab.moves"), lines);
	}

	/** The I menu's Forms tab: each form, how it unlocks (his own progress) and what its moves become. */
	public static HeroPackGuide.Chapter formsTab(Player p) {
		List<Component> lines = new ArrayList<>();
		para(lines, "projecthero.guide.asta.tab.forms.intro");
		blank(lines);
		progress(lines, p);
		for (AstaForm f : AstaForm.values()) {
			boolean open = p == null || Asta.unlocked(p, f);
			lines.add(Component.translatable(f.nameKey()).withStyle(f == AstaForm.DEVIL_UNION ? ChatFormatting.RED : ChatFormatting.GOLD, ChatFormatting.BOLD)
					.append(Component.literal("  ")).append(Component.translatable(open ? "projecthero.guide.asta.unlocked" : "projecthero.guide.asta.locked")
							.withStyle(open ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)));
			String key = switch (f) {
				case BASE -> "base";
				case BLACK_PARTIAL -> "partial";
				case BLACK_FULL -> "full";
				case DEVIL_UNION -> "union";
			};
			para(lines, "projecthero.guide.asta." + key + ".body");
			// v0.18.8: the form's damage cut (all hits, magic hits) and what its moves deal
			tough(lines, f);
			damage(lines, f);
			if (f == AstaForm.DEVIL_UNION) {
				para(lines, "projecthero.guide.asta.inner.body");
			}
			List<Component> moves = new ArrayList<>();
			for (String[] row : CONTROLS) {
				moves.add(Component.literal(row[0] + ": ").withStyle(ChatFormatting.YELLOW).append(moveName(row[1], f).copy().withStyle(ChatFormatting.WHITE)));
			}
			Component joined = Component.empty();
			for (int i = 0; i < moves.size(); i++) {
				if (i > 0) {
					((net.minecraft.network.chat.MutableComponent) joined).append(Component.literal("  ").withStyle(ChatFormatting.DARK_GRAY));
				}
				((net.minecraft.network.chat.MutableComponent) joined).append(moves.get(i));
			}
			lines.add(joined);
			blank(lines);
		}
		return new HeroPackGuide.Chapter(Component.translatable("projecthero.guide.asta.tab.forms"), lines);
	}

	/**
	 * v0.18.8 (user: Base like a Super Soldier, Devil Union the A tier; every form has its own bands, AstaDamageTable): one line per band, each move of {@code f} with what one use hits one target for ({@link com.projecthero.mod.asta.AstaDamageTable}).
	 */
	public static void damage(List<Component> lines, AstaForm f) {
		for (com.projecthero.mod.asta.AstaDamageTable.Band b : com.projecthero.mod.asta.AstaDamageTable.Band.values()) {
			float[] r = com.projecthero.mod.asta.AstaDamageTable.range(f, b);
			if (r == null) {
				continue;
			}
			net.minecraft.network.chat.MutableComponent line = Component.translatable(b.key(), Math.round(r[0]), Math.round(r[1]))
					.withStyle(ChatFormatting.YELLOW).append(Component.literal(": "));
			boolean any = false;
			StringBuilder combo = new StringBuilder();
			for (com.projecthero.mod.asta.AstaDamageTable.Row row : com.projecthero.mod.asta.AstaDamageTable.Row.values()) {
				if (row.band != b || !row.has(f)) {
					continue;
				}
				String n = Integer.toString(Math.round(row.total(f)));
				if (row.move.equals("combo")) { // the three cuts as one entry, 15/16/18
					combo.append(combo.length() == 0 ? "" : "/").append(n);
					if (row != com.projecthero.mod.asta.AstaDamageTable.Row.COMBO_3) {
						continue;
					}
					n = combo.toString();
				}
				if (any) {
					line.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
				}
				line.append(moveName(row.move, f).copy().withStyle(ChatFormatting.WHITE)).append(Component.literal(" " + n).withStyle(ChatFormatting.AQUA));
				any = true;
			}
			if (any) {
				lines.add(line);
			}
		}
	}

	public static Component moveName(String id, AstaForm f) {
		if ("leap".equals(id) && f == AstaForm.BLACK_FULL) {
			return Component.translatable("projecthero.asta.move.leap.fly");
		}
		return Component.translatable("projecthero.asta.move." + id + "." + f.tier());
	}

	/** v0.18.8: every unlock, ticked when his, else its live progress (the Saiyan's Forms-tab pattern). */
	private static void progress(List<Component> lines, Player p) {
		AstaState s = p == null ? null : Asta.peek(p);
		if (s == null || !s.hasPower) {
			return;
		}
		long now = p.level().getGameTime();
		head(lines, "projecthero.guide.asta.progress");
		AstaUnlocks.Unlock next = AstaUnlocks.nextForm(s);
		if (next != null) {
			lines.add(Component.translatable("hud.projecthero.asta.next", Component.translatable(next.nameKey()), AstaUnlocks.progress(s, next, now))
					.withStyle(ChatFormatting.WHITE));
		}
		for (AstaUnlocks.Unlock u : AstaUnlocks.Unlock.values()) {
			boolean done = AstaUnlocks.has(s, u);
			lines.add(Component.literal(done ? " \u2714 " : " \u2022 ").withStyle(done ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)
					.append(Component.translatable(u.nameKey()).withStyle(done ? ChatFormatting.GREEN : ChatFormatting.GRAY))
					.append(Component.literal(": ").withStyle(ChatFormatting.DARK_GRAY))
					.append(AstaUnlocks.progress(s, u, now).withStyle(done ? ChatFormatting.DARK_GREEN : ChatFormatting.WHITE)));
		}
		blank(lines);
	}

	private static void controls(List<Component> lines, AstaForm form) {
		head(lines, "projecthero.guide.asta.controls");
		for (String[] row : CONTROLS) {
			Component names = form != null ? moveName(row[1], form)
					: moveName(row[1], AstaForm.BASE).copy().append(Component.literal(" / ").withStyle(ChatFormatting.DARK_GRAY))
							.append(moveName(row[1], AstaForm.BLACK_PARTIAL)).append(Component.literal(" / ").withStyle(ChatFormatting.DARK_GRAY))
							.append(moveName(row[1], AstaForm.DEVIL_UNION));
			lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD).append(names.copy().withStyle(ChatFormatting.WHITE)));
			para(lines, "projecthero.asta.move." + row[1] + ".desc");
		}
		lines.add(Component.literal(" H  ").withStyle(ChatFormatting.GOLD).append(Component.translatable("projecthero.guide.asta.h").withStyle(ChatFormatting.WHITE)));
		blank(lines);
	}

	private static void sections(List<Component> lines, String[] keys) {
		for (String k : keys) {
			head(lines, "projecthero.guide.asta." + k);
			para(lines, "projecthero.guide.asta." + k + ".body");
			blank(lines);
		}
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
