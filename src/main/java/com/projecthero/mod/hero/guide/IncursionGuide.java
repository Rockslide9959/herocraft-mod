package com.projecthero.mod.hero.guide;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** v0.18.11: The Incursion's Guidebook chapter ({@link HeroPackGuide#incursionChapterIndex}). */
public final class IncursionGuide {
	private IncursionGuide() {
	}

	public static HeroPackGuide.Chapter chapter() {
		String k = "projecthero.guide.incursion.";
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable(k + "tier").withStyle(ChatFormatting.GOLD));
		lines.add(Component.translatable(k + "body").withStyle(ChatFormatting.GRAY));
		for (String s : new String[] { "gate", "scene", "countdown", "no_space", "hold", "hold_game", "heliodor" }) {
			section(lines, k + s);
		}
		for (String s : new String[] { "face", "dagger", "mind", "hall" }) {
			lines.add(Component.translatable(k + s).withStyle(ChatFormatting.WHITE));
			lines.add(Component.translatable(k + s + ".desc").withStyle(ChatFormatting.GRAY));
		}
		section(lines, k + "shard");
		section(lines, k + "latveria");
		section(lines, k + "places");
		section(lines, k + "waves");
		section(lines, k + "doom");
		for (String s : new String[] { "fists", "catch", "grab", "pulse", "cloud", "rot", "away", "souls" }) {
			lines.add(Component.translatable(k + s).withStyle(ChatFormatting.WHITE));
			lines.add(Component.translatable(k + s + ".desc").withStyle(ChatFormatting.GRAY));
		}
		section(lines, k + "thrown");
		section(lines, k + "patrol");
		for (String s : new String[] { "other", "ally", "superior" }) {
			section(lines, k + s);
		}
		for (String s : new String[] { "swing", "air", "shots", "web", "slash", "flurry", "skewer", "hold", "guard", "bots", "scan", "jam", "spoils" }) {
			lines.add(Component.translatable(k + "sup." + s).withStyle(ChatFormatting.WHITE));
			lines.add(Component.translatable(k + "sup." + s + ".desc").withStyle(ChatFormatting.GRAY));
		}
		for (String s : new String[] { "machines", "thief", "defend", "won", "visits" }) {
			section(lines, k + s);
		}
		for (String s : new String[] { "battleworld", "camp", "war" }) {
			section(lines, k + s);
		}
		for (String s : new String[] { "banners", "defend", "raid", "duel" }) {
			lines.add(Component.translatable("title.projecthero.war." + s).withStyle(ChatFormatting.WHITE));
			lines.add(Component.translatable(k + "war." + s).withStyle(ChatFormatting.GRAY));
		}
		for (String s : new String[] { "marks", "runes", "sources", "god" }) {
			section(lines, k + s);
		}
		for (String s : new String[] { "rewrite", "erase", "kneel", "sun" }) {
			lines.add(Component.translatable(k + "god." + s).withStyle(ChatFormatting.WHITE));
			lines.add(Component.translatable(k + "god." + s + ".desc").withStyle(ChatFormatting.GRAY));
		}
		section(lines, k + "home");
		section(lines, k + "rules");
		return new HeroPackGuide.Chapter(Component.translatable("projecthero.guide.incursion"), lines);
	}

	private static void section(List<Component> lines, String key) {
		lines.add(Component.empty());
		lines.add(Component.translatable(key + "_head").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		lines.add(Component.translatable(key + "_text").withStyle(ChatFormatting.GRAY));
	}
}
