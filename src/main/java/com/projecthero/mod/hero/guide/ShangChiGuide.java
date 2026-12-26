package com.projecthero.mod.hero.guide;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.shangchi.RingConstructs;
import com.projecthero.mod.shangchi.ShangAbilityManager;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** v0.18.11: Shang-Chi's Guidebook chapter ({@link HeroPackGuide#shangChiChapterIndex}): the rings, the two styles, every move and the Ring Wheel. */
public final class ShangChiGuide {
	static final String[][] MOVES = { { "R", ShangAbilityManager.COMBO }, { "Shift+R", ShangAbilityManager.WHIP }, { "G", ShangAbilityManager.THROW },
			{ "Shift+G", ShangAbilityManager.GRAB }, { "Hold Z", ShangAbilityManager.PALM }, { "Shift+Z", ShangAbilityManager.DRAGON }, { "X", ShangAbilityManager.DASH },
			{ "Shift+X", ShangAbilityManager.STEPS }, { "C", ShangAbilityManager.COUNTER }, { "Shift+C", ShangAbilityManager.SHIELD }, { "V", ShangAbilityManager.STYLE }, { "N", "colour" } };

	private static final String[][] BASE_MOVES = { { "R", ShangAbilityManager.BASE_COMBO }, { "Shift+R", ShangAbilityManager.SWEEP }, { "G", ShangAbilityManager.CRESCENT },
			{ "Shift+G", ShangAbilityManager.TOSS }, { "Hold Z", ShangAbilityManager.IRON }, { "Shift+Z", ShangAbilityManager.HUNDRED }, { "X", ShangAbilityManager.LEAP },
			{ "Shift+X", ShangAbilityManager.FLYING }, { "C", ShangAbilityManager.PARRY }, { "Shift+C", ShangAbilityManager.GUARD }, { "V", "style.base" } };

	private ShangChiGuide() {
	}

	public static HeroPackGuide.Chapter chapter() {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("projecthero.guide.shang_chi.tier").withStyle(ChatFormatting.GOLD));
		para(lines, "projecthero.guide.shang_chi.body");
		for (String s : new String[] { "getting", "lessons", "passive", "style", "outfit" }) {
			lines.add(Component.empty());
			head(lines, "projecthero.guide.shang_chi." + s + "_head");
			para(lines, "projecthero.guide.shang_chi." + s + "_text");
		}
		lines.add(Component.empty());
		head(lines, "projecthero.guide.shang_chi.base_controls");
		for (String[] row : BASE_MOVES) {
			row(lines, row[0], "projecthero.shang_chi.ability." + row[1]);
		}
		for (String s : new String[] { "rings", "trial", "master", "scene" }) {
			lines.add(Component.empty());
			head(lines, "projecthero.guide.shang_chi." + s + "_head");
			para(lines, "projecthero.guide.shang_chi." + s + "_text");
		}
		lines.add(Component.empty());
		head(lines, "projecthero.guide.shang_chi.controls");
		for (String[] row : MOVES) {
			row(lines, row[0], "projecthero.shang_chi.ability." + row[1]);
		}
		lines.add(Component.empty());
		head(lines, "projecthero.guide.shang_chi.wheel_head");
		para(lines, "projecthero.guide.shang_chi.wheel_text");
		for (String id : RingConstructs.IDS) {
			row(lines, "-", "projecthero.shang_chi.construct." + id);
		}
		return new HeroPackGuide.Chapter(Component.translatable("projecthero.guide.shang_chi"), lines);
	}

	private static void row(List<Component> lines, String key, String name) {
		lines.add(Component.literal(" " + key + "  ").withStyle(ChatFormatting.GOLD).append(Component.translatable(name).withStyle(ChatFormatting.WHITE)));
		para(lines, name + ".desc");
	}

	private static void para(List<Component> lines, String key) {
		lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
	}

	private static void head(List<Component> lines, String key) {
		lines.add(Component.translatable(key).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
	}
}
