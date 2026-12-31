package com.projecthero.mod.client.city;

import java.util.HashMap;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.CityOfficePayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.MapColor;

/** v0.18.11 City v2 part 4: the maps the server has sent, each a texture until the player leaves the world. */
public final class CityMapTexture {
	public record Sheet(ResourceLocation id, int size) {
	}

	private static final Map<Long, Sheet> SHEETS = new HashMap<>();

	private CityMapTexture() {
	}

	public static Sheet of(long city) {
		return SHEETS.get(city);
	}

	static void accept(CityOfficePayload.Map m) {
		int n = m.size();
		if (n <= 0 || n > 1024) {
			return;
		}
		byte[] raw = new byte[n * n * 2];
		Inflater z = new Inflater();
		try {
			z.setInput(m.data());
			int at = 0;
			while (at < raw.length && !z.finished()) {
				int got = z.inflate(raw, at, raw.length - at);
				if (got == 0) {
					break;
				}
				at += got;
			}
		} catch (DataFormatException e) {
			ProjectHeroMod.LOGGER.warn("[City] the map can't be read", e);
			return;
		} finally {
			z.end();
		}
		NativeImage img = new NativeImage(n, n, false);
		for (int i = 0; i < n * n; i++) {
			int c = MapColor.byId(raw[i] & 63).col;
			int shade = raw[n * n + i] & 255;
			int r = Math.min(255, (c >> 16 & 255) * shade / 190);
			int g = Math.min(255, (c >> 8 & 255) * shade / 190);
			int b = Math.min(255, (c & 255) * shade / 190);
			img.setPixelRGBA(i % n, i / n, 0xFF000000 | b << 16 | g << 8 | r);
		}
		DynamicTexture t = new DynamicTexture(img);
		t.setFilter(true, false);
		ResourceLocation id = ProjectHeroMod.id("dynamic/city_map_" + Long.toHexString(m.city()));
		Minecraft.getInstance().getTextureManager().register(id, t);
		SHEETS.put(m.city(), new Sheet(id, n));
	}

	static void clear() {
		SHEETS.values().forEach(s -> Minecraft.getInstance().getTextureManager().release(s.id));
		SHEETS.clear();
	}
}
