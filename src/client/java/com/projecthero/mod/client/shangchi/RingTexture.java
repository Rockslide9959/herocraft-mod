package com.projecthero.mod.client.shangchi;

import java.io.IOException;
import java.io.InputStream;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** v0.18.11 Shang-Chi: a ring's texture with its smaller copies, so the fine engraving turns into calm metal from afar instead of glittering. */
final class RingTexture extends AbstractTexture {
	/** Two: 32 rows -> 8, where the band, its gold edge and its inside are still rows of their own. */
	private static final int LEVELS = 2;
	private final ResourceLocation location;

	private RingTexture(ResourceLocation location) {
		this.location = location;
	}

	static ResourceLocation ensure(ResourceLocation location) {
		TextureManager tm = Minecraft.getInstance().getTextureManager();
		if (!(tm.getTexture(location, null) instanceof RingTexture)) {
			tm.register(location, new RingTexture(location));
		}
		return location;
	}

	@Override
	public void setFilter(boolean blur, boolean mipmap) {
		super.setFilter(false, true); // whatever the render type asks for
	}

	@Override
	public void load(ResourceManager resources) throws IOException {
		NativeImage image;
		try (InputStream in = resources.open(location)) {
			image = NativeImage.read(in);
		}
		if (!RenderSystem.isOnRenderThreadOrInit()) {
			RenderSystem.recordRenderCall(() -> upload(image));
		} else {
			upload(image);
		}
	}

	private void upload(NativeImage base) {
		NativeImage[] mips = MipmapGenerator.generateMipLevels(new NativeImage[] { base }, LEVELS);
		TextureUtil.prepareImage(getId(), LEVELS, base.getWidth(), base.getHeight());
		for (int level = 0; level < mips.length; level++) {
			mips[level].upload(level, 0, 0, 0, 0, mips[level].getWidth(), mips[level].getHeight(), false, false, true, true);
		}
	}
}
