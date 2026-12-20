package com.projecthero.mod.client.asta;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * v0.18.10 wings round 5 (user: "make them smooth"): a big smooth alpha texture (Asta's wings and wisps, {@link AstaWingArt}) loaded
 * with mipmaps and linear filtering, so the edges stay smooth close up and the thin tatters fade out evenly far away instead of
 * shimmering or dropping out. Plain entity textures get neither (nearest, no mip levels).
 */
final class AstaHdTexture extends AbstractTexture {
	private static final int LEVELS = 4;
	private final ResourceLocation location;

	private AstaHdTexture(ResourceLocation location) {
		this.location = location;
	}

	/** Registers {@code location} as one of these the first time it is drawn (and again after the texture manager is rebuilt). */
	static ResourceLocation ensure(ResourceLocation location) {
		TextureManager tm = Minecraft.getInstance().getTextureManager();
		if (!(tm.getTexture(location, null) instanceof AstaHdTexture)) {
			tm.register(location, new AstaHdTexture(location));
		}
		return location;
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
			NativeImage m = mips[level];
			m.upload(level, 0, 0, 0, 0, m.getWidth(), m.getHeight(), true, true, true, true);
		}
	}
}
