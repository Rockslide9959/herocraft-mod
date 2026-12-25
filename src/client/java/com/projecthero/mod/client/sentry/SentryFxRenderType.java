package com.projecthero.mod.client.sentry;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.11: the soft light of the Sentry's suit-up ({@link SentrySuitUp}): one round, feathered dot (made in code, no file), drawn as quads
 * that never write depth, so they add up instead of cutting each other. {@link #LIGHT} adds (his gold, the Void's red), {@link #DARK} covers
 * (the Void's black shadow, which additive light can't be). Both use the beacon beam's shader: unlit, no alpha cut-off.
 */
public final class SentryFxRenderType extends RenderType {
	private static final ResourceLocation DOT = ProjectHeroMod.id("dynamic/sentry_soft_dot");
	private static final RenderStateShard.ShaderStateShard SHADER = new RenderStateShard.ShaderStateShard(GameRenderer::getRendertypeBeaconBeamShader);
	private static final RenderStateShard.TextureStateShard TEXTURE = new RenderStateShard.TextureStateShard(DOT, true, false);
	private static boolean made;

	public static final RenderType LIGHT = make("projecthero_sentry_light", LIGHTNING_TRANSPARENCY);
	public static final RenderType DARK = make("projecthero_sentry_dark", TRANSLUCENT_TRANSPARENCY);

	private static RenderType make(String name, RenderStateShard.TransparencyStateShard blend) {
		return new SentryFxRenderType(name, () -> {
			SHADER.setupRenderState();
			TEXTURE.setupRenderState();
			blend.setupRenderState();
			COLOR_WRITE.setupRenderState();
			NO_CULL.setupRenderState();
			LEQUAL_DEPTH_TEST.setupRenderState();
		}, () -> {
			LEQUAL_DEPTH_TEST.clearRenderState();
			NO_CULL.clearRenderState();
			COLOR_WRITE.clearRenderState();
			blend.clearRenderState();
			TEXTURE.clearRenderState();
			SHADER.clearRenderState();
		});
	}

	/** Makes the dot the first time (render thread). Call before using either type. */
	static void ready() {
		if (made) {
			return;
		}
		made = true;
		int n = 64;
		NativeImage img = new NativeImage(n, n, false);
		for (int y = 0; y < n; y++) {
			for (int x = 0; x < n; x++) {
				double dx = (x + 0.5) / n * 2.0 - 1.0, dy = (y + 0.5) / n * 2.0 - 1.0;
				double d = Math.min(1.0, Math.sqrt(dx * dx + dy * dy));
				double a = Math.exp(-d * d * 4.2) * (1.0 - d * d * d); // a bright heart, a long soft skirt, exactly 0 at the rim
				img.setPixelRGBA(x, y, ((int) Math.round(255 * a) << 24) | 0xFFFFFF);
			}
		}
		Minecraft.getInstance().getTextureManager().register(DOT, new DynamicTexture(img));
	}

	private SentryFxRenderType(String name, Runnable setup, Runnable clear) {
		super(name, DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 65536, false, false, setup, clear);
	}
}
