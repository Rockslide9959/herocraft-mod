package com.projecthero.mod.client.ironman.extremis;

import java.util.HashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.11: a player's skin with jacket, sleeves and trousers painted flat onto the body, so that nothing sticks out through the Extremis inner
 * suit. Made once for a skin. Reading a skin back makes the graphics card wait, so it is asked for long before it is needed.
 */
final class PressedSkins {
	/** Blocks of the second layer (x, y, width) and how far away the same block of the first layer is. */
	private static final int[][] CLOTHES = { { 16, 32, 24, 0, -16 }, { 40, 32, 16, 0, -16 }, { 0, 32, 16, 0, -16 }, { 48, 48, 16, -16, 0 }, { 0, 48, 16, 16, 0 } };

	record Pressed(ResourceLocation id, NativeImage image) {
	}

	private static final Map<ResourceLocation, Pressed> MADE = new HashMap<>();
	private static final Map<ResourceLocation, Long> LATER = new HashMap<>();

	private PressedSkins() {
	}

	/** Null while the skin is still being loaded. */
	static @Nullable Pressed of(ResourceLocation skin) {
		Pressed p = MADE.get(skin);
		if (p != null) {
			return p;
		}
		long now = net.minecraft.Util.getMillis();
		if (now < LATER.getOrDefault(skin, 0L)) {
			return null;
		}
		LATER.put(skin, now + 500L);
		if (MADE.size() > 64) { // players long gone
			clear();
		}
		NativeImage image = read(skin);
		if (image == null) {
			return null;
		}
		int k = image.getWidth() / 64;
		for (int[] c : CLOTHES) {
			for (int y = c[1] * k; y < (c[1] + 16) * k; y++) {
				for (int x = c[0] * k; x < (c[0] + c[2]) * k; x++) {
					int px = image.getPixelRGBA(x, y);
					if (px >>> 24 > 128) {
						image.setPixelRGBA(x + c[3] * k, y + c[4] * k, px | 0xFF000000);
					}
				}
			}
		}
		ResourceLocation id = ProjectHeroMod.id("dynamic/extremis_skin/" + Integer.toHexString(skin.hashCode()));
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
		p = new Pressed(id, image);
		MADE.put(skin, p);
		LATER.remove(skin);
		return p;
	}

	private static @Nullable NativeImage read(ResourceLocation id) {
		GlStateManager._bindTexture(Minecraft.getInstance().getTextureManager().getTexture(id).getId());
		int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
		if (w < 64 || w != h || w % 64 != 0 || w > 1024) {
			return null;
		}
		NativeImage image = new NativeImage(NativeImage.Format.RGBA, w, h, false);
		image.downloadTexture(0, false);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				if (image.getPixelRGBA(x, y) != 0) {
					return image;
				}
			}
		}
		image.close();
		return null;
	}

	static void clear() {
		MADE.values().forEach(p -> Minecraft.getInstance().getTextureManager().release(p.id()));
		MADE.clear();
		LATER.clear();
	}
}
