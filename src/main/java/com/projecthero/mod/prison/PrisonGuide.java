package com.projecthero.mod.prison;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * v0.18.7: the Supervillain Prison's Guidebook text, added as a sub-section of the Villain Hideouts chapter (and one line
 * in Structures) so no chapter numbers move. Text lives in {@code assets/projecthero_prison/lang/en_us.json}.
 */
public final class PrisonGuide {
	static final String[] PARTS = { "layout", "keys", "power", "traps", "bosses", "final", "secret" };

	private PrisonGuide() {
	}

	/** The full sub-section (Villain Hideouts chapter). */
	public static void addSection(List<Component> lines) {
		lines.add(Component.empty());
		lines.add(Component.translatable("projecthero.guide.prison.title").withStyle(s -> s.withColor(0xFF8A2A).withBold(true)));
		lines.add(Component.translatable("projecthero.guide.prison.intro").withStyle(ChatFormatting.GRAY));
		for (String part : PARTS) {
			lines.add(Component.empty());
			lines.add(Component.translatable("projecthero.guide.prison." + part).withStyle(ChatFormatting.GRAY));
		}
	}

	/** One paragraph for the Structures chapter. */
	public static void addStructureLine(List<Component> lines) {
		lines.add(Component.empty());
		lines.add(Component.translatable("projecthero.guide.prison.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		lines.add(Component.translatable("projecthero.guide.prison.intro").withStyle(ChatFormatting.GRAY));
	}
}
