package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.system.MemoryUtil;

import java.nio.IntBuffer;

/**
 * v0.18.11: one moment of a Mk XVI to XX going on or coming off. It has a picture of its own, laid out like a skin at four pixels to one:
 * what is seen on the left, the light on it on the right (added on top, as the finished suit's glow is). Under it lies one that stays the
 * same for the whole clip: the finished suit, for the pieces that fly. The picture is filled off the render thread and handed over whole.
 */
final class EraMesh extends NanoMesh {
	/** The changing picture is the upper half. */
	static final int WIDE = EraSurface.WIDE, HIGH = 256;
	/** In the lower half, where no body part has a pixel. */
	static final float WHITE = 240f / WIDE, WHITE_DOWN = (HIGH + 128f) / WIDE;

	/** Whole numbers to work in, and the same ready for the graphics card (both ABGR). */
	int[] cells;
	IntBuffer ready;
	/** The unchanging half; {@code suit}: which one it is. */
	IntBuffer suit;

	int[] cells() {
		if (cells == null) {
			cells = new int[WIDE * HIGH];
			ready = BufferUtils.createIntBuffer(WIDE * HIGH);
		}
		java.util.Arrays.fill(cells, 0);
		return cells;
	}

	/** The picture is finished. */
	void done(IntBuffer under) {
		ready.clear();
		ready.put(cells).flip();
		suit = under;
		painted = true;
	}

	@Override
	void clear() {
		super.clear();
		suit = null;
	}


	/** The two pictures of one view of one player: the graphics card may still be drawing with the one while the other is filled. */
	static final class Pictures {
		private final ResourceLocation[] id = new ResourceLocation[2];
		private final Sheet[] sheet = new Sheet[2];
		private EraMesh shown;
		private int turn;

		Pictures(ResourceLocation name) {
			id[0] = name.withSuffix("0");
			id[1] = name.withSuffix("1");
		}

		boolean filled() {
			return shown != null;
		}

		/** The picture last put up. */
		ResourceLocation id() {
			return id[turn];
		}

		/** Puts this moment's picture up; {@code fresh}: it has not been yet. */
		ResourceLocation show(EraMesh m, boolean fresh) {
			if (fresh || shown == null) {
				shown = m;
				turn ^= 1;
				if (sheet[turn] == null) {
					sheet[turn] = new Sheet();
					Minecraft.getInstance().getTextureManager().register(id[turn], sheet[turn]);
				}
				Sheet s = sheet[turn];
				s.bind();
				if (s.under != m.suit) {
					s.under = m.suit;
					s.put(HIGH, m.suit);
				}
				s.put(0, m.ready);
			}
			return id[turn];
		}

		void release() {
			for (int i = 0; i < 2; i++) {
				if (sheet[i] != null) {
					Minecraft.getInstance().getTextureManager().release(id[i]);
					sheet[i] = null;
				}
			}
			shown = null;
		}
	}

	private static final class Sheet extends AbstractTexture {
		private IntBuffer under;

		Sheet() {
			TextureUtil.prepareImage(getId(), WIDE, HIGH * 2);
			setFilter(false, false);
		}

		void put(int y, IntBuffer pixels) {
			RenderSystem.assertOnRenderThread();
			com.mojang.blaze3d.platform.GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
			com.mojang.blaze3d.platform.GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
			com.mojang.blaze3d.platform.GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
			com.mojang.blaze3d.platform.GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
			com.mojang.blaze3d.platform.GlStateManager._texSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, y, WIDE, HIGH, GL12.GL_RGBA, GL11.GL_UNSIGNED_BYTE, MemoryUtil.memAddress(pixels));
		}

		@Override
		public void load(ResourceManager from) {
		}
	}
}
