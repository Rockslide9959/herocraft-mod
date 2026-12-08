package com.projecthero.mod.client.space.mars.city;

import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.mars.city.CityLife;
import com.projecthero.mod.space.mars.city.MarsCityBlocks;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** v0.18.2 Mars: the client side of {@code space/mars/city}: the Martians, and the warm haze and firelight of the deep. */
public final class MarsCitiesClient {
	/** The deep's haze. */
	public static final float R = 0.30f, G = 0.105f, B = 0.06f;
	/** How bright a cavern is where no lamp reaches. */
	private static final float GLOW = 0.28f;

	private MarsCitiesClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(CityLife.MARTIAN, MartianRenderer::new);
		CityCrowdRenderer.initialize();
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), MarsCityBlocks.ARES_BANNER, MarsCityBlocks.BLOODROOT, MarsCityBlocks.SCARLET_FERN);
	}

	/** 0 above the deep of Mars, 1 in it. */
	public static float deep() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.level.dimension() != SpaceDimensions.MARS) {
			return 0;
		}
		double y = mc.gameRenderer.getMainCamera().getPosition().y;
		return (float) Mth.clamp((-58 - y) / 24, 0, 1);
	}

	/** The light of a thousand lamps, everywhere. */
	public static float brightness(float now) {
		float k = deep();
		return k <= 0 ? now : Mth.lerp(GLOW * k, now, 1f);
	}

	public static void fog(float[] rgb) {
		float k = deep();
		rgb[0] = Mth.lerp(k, rgb[0], R);
		rgb[1] = Mth.lerp(k, rgb[1], G);
		rgb[2] = Mth.lerp(k, rgb[2], B);
	}
}
