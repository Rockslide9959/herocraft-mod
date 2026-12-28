package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.client.ironman.nano.NanoRig.Part;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** v0.18.11 Era IV nanotech: a copy of the wearer's skin without its outer layer, for as long as a clip runs: the clip draws the clothes itself. */
final class NanoSkin {
	private final ResourceLocation id;
	private DynamicTexture texture;
	private NativeImage to;
	private NanoView.Picture own;
	private long clip;
	private int parts;

	NanoSkin(ResourceLocation id) {
		this.id = id;
	}

	/** The wearer's skin without the clothes over it, on the parts the clip draws: it draws those itself. The same for the whole clip. */
	ResourceLocation bare(long of, int built, NanoView.Picture skin) {
		if (texture != null && own == skin && clip == of && parts == built) {
			return id;
		}
		if (texture != null && own != null && Math.max(128, own.width()) != Math.max(128, skin.width())) {
			release();
		}
		int w = Math.max(128, skin.width()), k = w / 64;
		if (texture == null) {
			texture = new DynamicTexture(w, w, false);
			Minecraft.getInstance().getTextureManager().register(id, texture);
			to = texture.getPixels();
		}
		own = skin;
		clip = of;
		parts = built;
		for (int y = 0; y < w; y++) {
			for (int x = 0; x < w; x++) {
				to.setPixelRGBA(x, y, skin.abgr(x * skin.width() / w, y * skin.width() / w));
			}
		}
		for (Part p : NanoRig.PARTS) {
			if ((built & 1 << p.id()) != 0) {
				to.fillRect(p.ou() * k, p.ov() * k, 2 * (p.w() + p.d()) * k, (p.h() + p.d()) * k, 0);
			}
		}
		texture.upload();
		return id;
	}

	void release() {
		if (texture != null) {
			Minecraft.getInstance().getTextureManager().release(id);
			texture = null;
			to = null;
			own = null;
		}
	}
}
