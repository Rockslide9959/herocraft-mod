package com.projecthero.mod.hero.guide;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.viltrumitepower.VpKeys;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** v0.18.11: the Viltrumite power's Guidebook chapter ({@link HeroPackGuide#viltrumiteChapterIndex}). */
public final class ViltrumiteGuide {
	static final String[][] MOVES = { { "R", VpKeys.COMBO }, { "Shift+R", VpKeys.RUSH }, { "G", VpKeys.GRAB }, { "R", VpKeys.PUMMEL }, { "G", VpKeys.THROW },
			{ "Shift+G", VpKeys.SLAM }, { "Shift+G", VpKeys.DRAG }, { "Z", VpKeys.HAMMER }, { "Shift+Z", VpKeys.CLAP }, { "X", VpKeys.DASH }, { "Shift+X", VpKeys.FLYBY },
			{ "Hold C", VpKeys.CLASH }, { "Shift+C", VpKeys.SKYFALL }, { "V", VpKeys.RELENTLESS }, { "Shift+V", VpKeys.CHALLENGE } };

	private ViltrumiteGuide() {
	}

	public static HeroPackGuide.Chapter chapter() {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("projecthero.guide.viltrumite.tier").withStyle(ChatFormatting.GOLD));
		lines.add(Component.translatable("projecthero.guide.viltrumite.body").withStyle(ChatFormatting.GRAY));
		for (String s : new String[] { "getting", "passive", "momentum", "last_stand" }) {
			lines.add(Component.empty());
			lines.add(Component.translatable("projecthero.guide.viltrumite." + s + "_head").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			lines.add(Component.translatable("projecthero.guide.viltrumite." + s + "_text").withStyle(ChatFormatting.GRAY));
		}
		lines.add(Component.empty());
		lines.add(Component.translatable("projecthero.guide.viltrumite.controls").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		for (String[] m : MOVES) {
			String key = "projecthero.viltrumite.ability." + m[1];
			lines.add(Component.literal(" " + m[0] + "  ").withStyle(ChatFormatting.GOLD).append(Component.translatable(key).withStyle(ChatFormatting.WHITE)));
			lines.add(Component.translatable(key + ".desc").withStyle(ChatFormatting.GRAY));
		}
		return new HeroPackGuide.Chapter(Component.translatable("projecthero.guide.viltrumite"), lines);
	}
}
