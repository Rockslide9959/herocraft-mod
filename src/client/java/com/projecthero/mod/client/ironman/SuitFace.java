package com.projecthero.mod.client.ironman;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.gui.HudDoll;
import com.projecthero.mod.client.gui.IronManGui;
import com.projecthero.mod.ironman.crate.HulkbusterCrate;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11: a suit's face for the {@link SentryPanel}, {@value #SIZE} gui pixels square: the real helmet from the front, drawn once into a
 * picture of its own ({@link HudDoll#picture}), cut to its outline, averaged down to exactly the screen pixels it gets, and kept. Drawing it is
 * then one small texture.
 */
public final class SuitFace {
	public static final int SIZE = 10;
	/** The picture the helmet is drawn into, before it is averaged down. */
	private static final int FROM = 240;
	private static final long AGAIN_MS = 5000L;

	private record Face(ResourceLocation id, int px, long again) {
	}

	private static final Map<String, Face> FACES = new HashMap<>();

	private SuitFace() {
	}

	/** {@code suitId} null or "" = no one suit in particular: a plain helmet in the panel's cyan. */
	public static void draw(GuiGraphics g, String suitId, int x, int y) {
		Face f = suitId == null || suitId.isEmpty() ? null : face(suitId);
		if (f == null || f.id == null) {
			plain(g, x, y);
		} else {
			g.blit(f.id, x, y, SIZE, SIZE, 0f, 0f, f.px, f.px, f.px, f.px);
		}
	}

	private static Face face(String suitId) {
		int px = SIZE * Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));
		Face f = FACES.get(suitId);
		if (f != null && f.px == px && (f.id != null || Util.getMillis() < f.again)) {
			return f;
		}
		if (f != null && f.id != null) {
			Minecraft.getInstance().getTextureManager().release(f.id);
		}
		ResourceLocation id = null;
		try (NativeImage big = HudDoll.picture(FROM, own -> helmet(own, suitId)); NativeImage small = big == null ? null : shrink(big, px)) {
			if (small != null) {
				NativeImage keep = new NativeImage(px, px, false);
				keep.copyFrom(small);
				id = ProjectHeroMod.id("dynamic/suit_face/" + suitId);
				Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(keep));
			}
		}
		f = new Face(id, px, Util.getMillis() + AGAIN_MS);
		FACES.put(suitId, f);
		return f;
	}

	/** The helmet from straight ahead, filling most of the {@link #FROM} square. */
	private static void helmet(GuiGraphics own, String suitId) {
		if (HulkbusterCrate.SUIT_ID.equals(suitId)) {
			HulkbusterDisplay.face(own, FROM);
			return;
		}
		ArmorStand s = new ArmorStand(Minecraft.getInstance().level, 0, 0, 0);
		s.setInvisible(true);
		s.setNoBasePlate(true);
		s.setNoGravity(true);
		s.setItemSlot(EquipmentSlot.HEAD, IronManGui.suitPieces(suitId)[0]);
		s.setYRot(180f);
		s.yRotO = s.yBodyRot = s.yBodyRotO = s.yHeadRot = s.yHeadRotO = 180f;
		InventoryScreen.renderEntityInInventory(own, FROM / 2f, FROM / 2f, FROM / 1.2f, new Vector3f(0f, 1.7f, 0f),
				new Quaternionf().rotateZ((float) Math.PI), null, s);
	}

	/** The square round what was drawn, averaged down to {@code px}; null if nothing was. */
	private static NativeImage shrink(NativeImage big, int px) {
		int n = big.getWidth(), x0 = n, y0 = n, x1 = -1, y1 = -1;
		for (int y = 0; y < n; y++) {
			for (int x = 0; x < n; x++) {
				if ((big.getPixelRGBA(x, y) >>> 24) > 100) {
					x0 = Math.min(x0, x);
					x1 = Math.max(x1, x);
					y0 = Math.min(y0, y);
					y1 = Math.max(y1, y);
				}
			}
		}
		if (x1 < 0) {
			return null;
		}
		float side = Math.max(x1 - x0, y1 - y0) + 1f, left = (x0 + x1 + 1 - side) / 2f, top = (y0 + y1 + 1 - side) / 2f, step = side / px;
		NativeImage out = new NativeImage(px, px, true);
		float[] sum = new float[4];
		for (int y = 0; y < px; y++) {
			for (int x = 0; x < px; x++) {
				Arrays.fill(sum, 0f);
				int fx = Math.round(left + x * step), tx = Math.max(fx + 1, Math.round(left + (x + 1) * step));
				int fy = Math.round(top + y * step), ty = Math.max(fy + 1, Math.round(top + (y + 1) * step));
				for (int v = Math.max(0, fy); v < Math.min(n, ty); v++) {
					for (int u = Math.max(0, fx); u < Math.min(n, tx); u++) {
						int c = big.getPixelRGBA(u, v);
						if ((c >>> 24) > 100) {
							sum[0]++;
							sum[1] += c & 255;
							sum[2] += c >> 8 & 255;
							sum[3] += c >> 16 & 255;
						}
					}
				}
				if (sum[0] > 0f) {
					int a = Math.round(255f * Math.min(1f, sum[0] / ((tx - fx) * (ty - fy))));
					out.setPixelRGBA(x, y, a << 24 | Math.round(sum[3] / sum[0]) << 16 | Math.round(sum[2] / sum[0]) << 8 | Math.round(sum[1] / sum[0]));
				}
			}
		}
		return out;
	}

	private static void plain(GuiGraphics g, int x, int y) {
		int c = 0xFF2A8FB0;
		g.fill(x + 2, y, x + 8, y + 1, c);
		g.fill(x + 1, y + 1, x + 9, y + 7, c);
		g.fill(x + 2, y + 7, x + 8, y + 9, c);
		g.fill(x + 3, y + 9, x + 7, y + 10, c);
		g.fill(x + 2, y + 4, x + 4, y + 5, 0xFFFFFFFF);
		g.fill(x + 6, y + 4, x + 8, y + 5, 0xFFFFFFFF);
		g.fill(x + 4, y + 7, x + 6, y + 8, 0xFF0A2A38);
	}
}
