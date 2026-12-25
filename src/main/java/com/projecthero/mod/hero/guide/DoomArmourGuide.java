package com.projecthero.mod.hero.guide;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.doomarmour.DoomArmourKeys;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * v0.18.11: the Guidebook chapter of Doom's Armour ({@link HeroPackGuide#doomArmourChapterIndex}): the mask, the two modes, the ranks and every
 * move. Text lives in {@code assets/projecthero_doom/lang/en_us.json}.
 */
public final class DoomArmourGuide {
	static final String[][] TECH = { { "Hold R", DoomArmourKeys.BEAM }, { "Shift+R", DoomArmourKeys.ORBITAL }, { "G", DoomArmourKeys.FIELD },
			{ "X", DoomArmourKeys.FLIGHT }, { "Z", DoomArmourKeys.MISSILES }, { "C", DoomArmourKeys.GRAB }, { "Shift+C", DoomArmourKeys.REPULSE } };
	static final String[][] SORCERY = { { "R", DoomArmourKeys.BOLTS }, { "Shift+R", DoomArmourKeys.BANDS }, { "G", DoomArmourKeys.BIND },
			{ "X", DoomArmourKeys.TELEPORT }, { "Z", DoomArmourKeys.CLONES }, { "C", DoomArmourKeys.DEMONS }, { "Shift+C", DoomArmourKeys.HEX } };
	static final String[][] BOTH = { { "V", DoomArmourKeys.MODE }, { "Hold V", DoomArmourKeys.ARMOUR }, { "Shift+V", DoomArmourKeys.LOOK },
			{ "Shift+Z", DoomArmourKeys.LEGION } };

	private DoomArmourGuide() {
	}

	public static HeroPackGuide.Chapter chapter() {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("projecthero.guide.doom_armour.tier").withStyle(ChatFormatting.GOLD));
		para(lines, "projecthero.guide.doom_armour.body");
		for (String s : new String[] { "origin", "modes", "ranks", "passives", "weak" }) {
			lines.add(Component.empty());
			head(lines, "projecthero.guide.doom_armour." + s);
			para(lines, "projecthero.guide.doom_armour." + s + ".body");
		}
		controls(lines, Component.translatable("projecthero.guide.doom_armour.controls"), BOTH);
		controls(lines, Component.translatable("message.projecthero.doom_armour.mode_tech"), TECH);
		controls(lines, Component.translatable("message.projecthero.doom_armour.mode_sorcery"), SORCERY);
		lines.add(Component.empty());
		head(lines, "projecthero.guide.doom_armour.commands");
		para(lines, "projecthero.guide.doom_armour.commands.body");
		return new HeroPackGuide.Chapter(Component.translatable("projecthero.guide.doom_armour"), lines);
	}

	private static void controls(List<Component> lines, net.minecraft.network.chat.MutableComponent title, String[][] rows) {
		lines.add(Component.empty());
		lines.add(title.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		for (String[] row : rows) {
			lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.doom_armour.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
			para(lines, "projecthero.doom_armour.ability." + row[1] + ".desc");
		}
	}

	private static void para(List<Component> lines, String key) {
		lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
	}

	private static void head(List<Component> lines, String key) {
		lines.add(Component.translatable(key).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
	}
}
