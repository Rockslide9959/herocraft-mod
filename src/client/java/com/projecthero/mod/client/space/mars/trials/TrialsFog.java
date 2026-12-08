package com.projecthero.mod.client.space.mars.trials;

import com.mojang.blaze3d.systems.RenderSystem;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;

/** v0.18.2 Trials of Ares: the numbers behind {@code TrialsFogMixin}. */
public final class TrialsFog {
	private TrialsFog() {
	}

	/** True if it changed the colour. */
	public static boolean colour(ClientLevel level, float[] rgb, float partial) {
		float dark = TrialsScene.dark(partial);
		if (dark > 0) {
			mix(rgb, 0.035f, 0.005f, 0.004f, dark);
			return true;
		}
		if (level.dimension() != TrialsPlan.TRIALS) {
			return false;
		}
		if (TrialsScene.dragged()) {
			mix(rgb, 0.02f, 0.006f, 0.004f, 1);
			return true;
		}
		mix(rgb, 0.17f, 0.065f, 0.04f, 1);
		mix(rgb, 0.46f, 0.25f, 0.13f, MarsTrialsClient.storm(partial));
		return true;
	}

	private static void mix(float[] rgb, float r, float g, float b, float k) {
		rgb[0] = Mth.lerp(k, rgb[0], r);
		rgb[1] = Mth.lerp(k, rgb[1], g);
		rgb[2] = Mth.lerp(k, rgb[2], b);
	}

	public static void distance(float far, float partial) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		float dark = TrialsScene.dark(partial);
		if (dark > 0) {
			RenderSystem.setShaderFogStart(Mth.lerp(dark, RenderSystem.getShaderFogStart(), 2));
			RenderSystem.setShaderFogEnd(Mth.lerp(dark, RenderSystem.getShaderFogEnd(), 19));
		} else if (TrialsScene.dragged()) {
			RenderSystem.setShaderFogStart(1.5f);
			RenderSystem.setShaderFogEnd(17);
		} else if (mc.level.dimension() == TrialsPlan.TRIALS) {
			// across the whole arena, whatever the render distance: the far side is drawn by TrialsArenaFx
			float k = (float) Math.sqrt(MarsTrialsClient.storm(partial));
			RenderSystem.setShaderFogStart(Mth.lerp(k, 150, 0));
			RenderSystem.setShaderFogEnd(Mth.lerp(k, 620, 12));
		}
	}
}
