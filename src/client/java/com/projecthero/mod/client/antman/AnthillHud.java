package com.projecthero.mod.client.antman;

import com.projecthero.mod.antman.AntManConfig;
import com.projecthero.mod.antman.AntManItems;
import com.projecthero.mod.antman.block.AnthillBlockEntity;
import com.projecthero.mod.client.gui.VanillaBars;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * v0.18.11 round 10: look at an anthill up close ({@link AntManConfig#ANTHILL_BAR_RANGE} blocks) and its saturation bar shows under the
 * crosshair as a small Meter: how much food the colony has to go before it grows the next mushroom.
 */
public final class AnthillHud {
	private static final int W = 60;
	private static final int COLOUR = 0xFFC88A3A;

	private AnthillHud() {
	}

	public static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui || mc.screen != null || AntManItems.ANTHILL == null) {
			return;
		}
		HitResult hit = mc.hitResult;
		if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK
				|| !mc.level.getBlockState(bh.getBlockPos()).is(AntManItems.ANTHILL)
				|| bh.getLocation().distanceTo(mc.player.getEyePosition()) > AntManConfig.ANTHILL_BAR_RANGE
				|| !(mc.level.getBlockEntity(bh.getBlockPos()) instanceof AnthillBlockEntity be)) {
			return;
		}
		int x = g.guiWidth() / 2 - W / 2, y = g.guiHeight() / 2 + 14;
		float frac = Math.min(1f, be.saturation() / (float) AntManConfig.ANTHILL_SATURATION_MAX);
		Component label = Component.translatable("hud.projecthero.antman.anthill", be.saturation(), AntManConfig.ANTHILL_SATURATION_MAX);
		g.drawCenteredString(mc.font, label, g.guiWidth() / 2, y, 0xFFE8D2B0);
		VanillaBars.bar(g, x, y + 11, W, frac, COLOUR);
	}
}
