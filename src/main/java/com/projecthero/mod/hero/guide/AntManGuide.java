package com.projecthero.mod.hero.guide;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * v0.18.11 Ant-Man's Guidebook chapter ({@link HeroPackGuide#antManChapterIndex}): the anthills and feeding, the mushrooms, Pym
 * Particles, the workbench and the two suits, the tanks, the three sizes and every move. Text lives in
 * {@code assets/projecthero_antman/lang/en_us.json}. Held back with the rest of Ant-Man ({@code ReleaseGate.ANT_MAN}).
 */
public final class AntManGuide {
	static final String[] SECTIONS = { "anthills", "feeding", "particles", "workbench", "suits", "tanks", "stacking", "tiny", "giant", "helmet",
			"afterimages" };
	/** {key label, move id} per size. */
	static final String[][] NORMAL = { { "H", "shrink" }, { "Shift+H", "giant_man" }, { "N", "helmet" }, { "R", "shrink_strike" },
			{ "Shift+R", "pym_disc" }, { "G", "ant_swarm" }, { "Shift+G", "bullet_ant_sting" }, { "Z", "crazy_ant_distraction" },
			{ "Shift+Z", "pym_barrage" }, { "X", "pym_leap" }, { "Shift+X", "call_antony" }, { "C", "grow_uppercut" }, { "V", "ant_command" },
			{ "Shift+V", "ant_recall" } };
	static final String[][] TINY = { { "R", "bullet_punch" }, { "X", "zip" }, { "C", "pop_up" } };
	static final String[][] GIANT = { { "R", "giant_swat" }, { "Shift+R", "hammer_fist" }, { "G", "stomp" }, { "Shift+G", "fault_line" },
			{ "Z", "grab_throw" }, { "Shift+Z", "thunder_clap" }, { "X", "giant_stride" }, { "Shift+X", "titan_drop" }, { "C", "rip_hurl" },
			{ "Shift+C", "punt" }, { "V", "size_surge" }, { "Shift+V", "shrink_dodge" } };

	private AntManGuide() {
	}

	public static HeroPackGuide.Chapter chapter() {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("projecthero.guide.ant_man.tier").withStyle(ChatFormatting.GOLD));
		para(lines, "projecthero.guide.ant_man.body");
		blank(lines);
		for (String s : SECTIONS) {
			head(lines, "projecthero.guide.ant_man." + s);
			para(lines, "projecthero.guide.ant_man." + s + ".body");
			blank(lines);
		}
		controls(lines, "projecthero.guide.ant_man.controls", NORMAL);
		controls(lines, "projecthero.guide.ant_man.controls_tiny", TINY);
		controls(lines, "projecthero.guide.ant_man.controls_giant", GIANT);
		head(lines, "projecthero.guide.ant_man.later");
		para(lines, "projecthero.guide.ant_man.later.body");
		return new HeroPackGuide.Chapter(Component.translatable("projecthero.guide.ant_man"), lines);
	}

	private static void controls(List<Component> lines, String title, String[][] rows) {
		head(lines, title);
		for (String[] row : rows) {
			lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.antman.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
			para(lines, "projecthero.antman.ability." + row[1] + ".desc");
		}
		blank(lines);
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
