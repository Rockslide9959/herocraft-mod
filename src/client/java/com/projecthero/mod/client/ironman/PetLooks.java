package com.projecthero.mod.client.ironman;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.12 (user: "the newer iron man armours dont seem to have models for the pets"): the textures of a suit on an animal, plates and lights.
 * The Mk XVI had none painted and nothing said so. Now a suit without a look of its own gets clean plates out of its own skin
 * ({@link PetPlainPaint}), once per suit and kind of animal, and {@code IronManPetLookGameTests} lists it.
 */
final class PetLooks {
	private static final Map<String, ResourceLocation[]> LOOKS = new HashMap<>();

	private PetLooks() {
	}

	/** {@code folder}: {@code ironman_wolf} or {@code ironman_pets/<body>}; {@code hurt}: the end of the name for battle damage, or "". */
	static ResourceLocation[] of(String folder, String suitId, String hurt) {
		String key = folder + "/" + suitId + hurt, path = "textures/entity/" + key;
		ResourceLocation[] look = LOOKS.get(key);
		if (look == null) {
			look = has(path) ? pair(path) : hurt.isEmpty() ? plain(folder, suitId) : of(folder, suitId, "");
			LOOKS.put(key, look);
		}
		return look;
	}

	private static boolean has(String path) {
		return Minecraft.getInstance().getResourceManager().getResource(ProjectHeroMod.id(path + ".png")).isPresent();
	}

	private static ResourceLocation[] pair(String path) {
		return new ResourceLocation[] { ProjectHeroMod.id(path + ".png"), ProjectHeroMod.id(path + "_glow.png") };
	}

	private static ResourceLocation[] plain(String folder, String suitId) {
		ProjectHeroMod.LOGGER.warn("[ProjectHero] {} has no look on {}: plain plates in its own colours", suitId, folder);
		int[][] plan = read("textures/entity/" + folder + "/plan.png"), skin = read("textures/armor/" + suitId + ".png"), lamps = read("textures/armor/" + suitId + "_glowmask.png");
		if (plan == null) {
			return pair("textures/entity/" + folder + "/mark_2");
		}
		boolean shaped = skin != null && skin[1][0] % 64 == 0 && skin[0].length == skin[1][0] * skin[1][0];
		boolean lit = shaped && lamps != null && lamps[0].length == skin[0].length;
		int[][] out = new PetPlainPaint(shaped ? skin[0] : null, lit ? lamps[0] : null, shaped ? skin[1][0] : 64).paint(plan[0]);
		String name = "pet_plain/" + folder + "/" + suitId;
		return new ResourceLocation[] { register(name, out[0], plan[1][0]), register(name + "_glow", out[1], plan[1][0]) };
	}

	/** {ARGB pixels}, {width}; null = there is no such picture. */
	private static int[][] read(String path) {
		var res = Minecraft.getInstance().getResourceManager().getResource(ProjectHeroMod.id(path));
		if (res.isEmpty()) {
			return null;
		}
		try (InputStream in = res.get().open(); NativeImage image = NativeImage.read(in)) {
			int w = image.getWidth(), h = image.getHeight();
			int[] px = new int[w * h];
			for (int i = 0; i < px.length; i++) {
				px[i] = swap(image.getPixelRGBA(i % w, i / w));
			}
			return new int[][] { px, { w } };
		} catch (Exception e) {
			ProjectHeroMod.LOGGER.warn("[ProjectHero] can't read {}: {}", path, e.toString());
			return null;
		}
	}

	private static ResourceLocation register(String name, int[] px, int w) {
		NativeImage image = new NativeImage(w, px.length / w, true);
		for (int i = 0; i < px.length; i++) {
			image.setPixelRGBA(i % w, i / w, swap(px[i]));
		}
		ResourceLocation id = ProjectHeroMod.id(name);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
		return id;
	}

	/** ARGB to NativeImage's ABGR, and back. */
	private static int swap(int c) {
		return c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
	}
}
