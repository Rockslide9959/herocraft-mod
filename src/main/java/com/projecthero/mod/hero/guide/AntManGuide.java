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
	static final String[] SECTIONS = { "anthills", "feeding", "particles", "workbench", "suits", "suitup", "tanks", "stacking", "tiny", "giant",
			"helmet", "wheel", "afterimages" };
	/** {key label, move id} per size. v0.18.11 round 10: the user's layout. */
	static final String[][] NORMAL = { { "H", "suit" }, { "N", "helmet" }, { "V", "shrink" }, { "Shift+V", "giant_man" }, { "C", "ant_command" },
			{ "Shift+C", "call_ants" }, { "X", "pym_leap" }, { "Shift+X", "call_antony" }, { "R", "shrink_strike" }, { "Shift+R", "pym_disc" },
			{ "G", "grow_uppercut" }, { "Shift+G", "tank_toss" }, { "Z", "giant_fist" }, { "Shift+Z", "pym_barrage" } };
	static final String[][] TINY = { { "V", "full_size" }, { "X", "zip" }, { "R", "bullet_punch" }, { "Shift+R", "ricochet" }, { "G", "pop_up" },
			{ "Z", "trip" } };
	static final String[][] GIANT = { { "V", "full_size" }, { "Shift+V", "size_surge" }, { "X", "giant_stride" }, { "Shift+X", "titan_drop" },
			{ "R", "giant_swat" }, { "Shift+R", "hammer_fist" }, { "G", "stomp" }, { "Shift+G", "fault_line" }, { "Z", "grab_throw" },
			{ "Shift+Z", "thunder_clap" } };
	/** Hold C. */
	static final String[][] WHEEL = { { "C", "ant_command" }, { "", "ant_swarm" }, { "", "bullet_ant_sting" }, { "", "crazy_ant_distraction" },
			{ "", "ant_guard" }, { "", "ant_gather" }, { "", "ant_recall" } };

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
		controls(lines, "projecthero.guide.ant_man.controls_wheel", WHEEL);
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
