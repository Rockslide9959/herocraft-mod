package com.projecthero.mod.client.gui;

import java.util.Arrays;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.platform.NativeImage;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.PartDamage;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.Rotations;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.12 (user picked "Hologram"): the worn suit from the front, drawn as light in the top-left frame, each of its six parts in the colour of
 * what it has left ({@link PartDamage}). It replaced the paper doll.
 *
 * <p>The real armour is drawn once into pictures of its own ({@link HudDoll#picture}): the whole suit, and each piece alone. Comparing them says
 * which piece every pixel belongs to; left and right of the body's edge are the arms. What is kept is how bright each pixel is and its part, and
 * from that one small texture is coloured, only when a colour changes.
 */
public final class SuitHologram {
	/** In gui pixels. It fills the frame but for a line. */
	public static final int W = 34, H = 48;
	public static final int YELLOW = 0xFFFFDC50, ORANGE = 0xFFFF9838, RED = 0xFFFF5548, GREY = 0xFFD6D2C6;
	private static final int DARK = 0xFF020A12, DEEP = 0xFF06202E;
	/** How tall the picture is, and how high its middle lies, in pixels of the player's model (it is 32 tall). */
	private static final float TALL = 35.5f, MIDDLE = 15.6f;
	private static final int FLASH_MS = 350;
	private static final long AGAIN_MS = 5000L;
	private static final ResourceLocation ID = ProjectHeroMod.id("dynamic/suit_hologram");
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	// ---- the suit's shape
	private static String suit;
	private static int px, w, h;
	private static byte[] part; // -1 = nothing there
	private static float[] bright;
	private static long again;
	// ---- its colours
	private static DynamicTexture texture;
	private static int[] painted;
	// ---- what its parts have left, as shown
	private static String of;
	private static float[] left;
	private static final long[] hit = new long[PartDamage.COUNT];
	private static long waits;

	private SuitHologram() {
	}

	/** The colour of a part that has {@code left} (0..1). */
	public static int colour(float left, int whole) {
		return left < PartDamage.RED ? RED : left < PartDamage.ORANGE ? ORANGE : left < PartDamage.WORN ? YELLOW : whole;
	}

	/**
	 * What the parts of {@code p}'s suit have left, to be shown. The integrity can arrive a moment before the chestplate says which part was
	 * hit; that moment is waited for, or the wrong part would light up first.
	 */
	public static float[] parts(Player p, String suitId) {
		float[] now = PartDamage.of(p);
		long ms = Util.getMillis();
		if (now == null) {
			left = null;
			return PartDamage.whole();
		}
		if (left == null || !suitId.equals(of)) {
			of = suitId;
			left = now;
			Arrays.fill(hit, 0L);
			return left;
		}
		if (Arrays.equals(now, left)) {
			waits = 0L;
			return left;
		}
		if (!PartDamage.written(p)) {
			if (waits == 0L) {
				waits = ms;
			}
			if (ms - waits < 250L) {
				return left;
			}
		}
		waits = 0L;
		for (int i = 0; i < hit.length; i++) {
			if (now[i] < left[i] - 0.004f) {
				hit[i] = ms;
			}
		}
		left = now;
		return left;
	}

	/** Draws it with its top left corner there. False if the suit's picture could not be made. */
	public static boolean draw(GuiGraphics g, String suitId, float[] parts, boolean retro, int x, int y) {
		shape(suitId);
		if (part == null) {
			return false;
		}
		long ms = Util.getMillis();
		int fine = retro ? GREY : IronManGui.CYAN;
		int[] want = new int[PartDamage.COUNT * 2 + 1];
		for (int i = 0; i < PartDamage.COUNT; i++) {
			want[i * 2] = colour(parts[i], fine);
			want[i * 2 + 1] = Mth.clamp(Math.round(8f * (1f - (ms - hit[i]) / (float) FLASH_MS)), 0, 8); // white where it was just hit, fading
		}
		want[want.length - 1] = fine;
		if (texture == null || !Arrays.equals(want, painted)) {
			paint(want);
		}
		HudFlyIn.blend();
		com.mojang.blaze3d.systems.RenderSystem.enableBlend();
		g.blit(ID, x, y, W, H, 0f, 0f, w, h, w, h);
		return true;
	}

	// ------------------------------------------------------------------ the shape

	private static void shape(String suitId) {
		int scale = Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));
		if (suitId.equals(suit) && scale == px && (part != null || Util.getMillis() < again)) {
			return;
		}
		suit = suitId;
		px = scale;
		w = W * scale;
		h = H * scale;
		part = null;
		painted = null;
		again = Util.getMillis() + AGAIN_MS;
		ItemStack[] pieces = IronManGui.suitPieces(suitId);
		if (pieces == null) {
			return;
		}
		int[][] shots = new int[5][];
		for (int i = 0; i < 5; i++) { // the whole suit, then each piece alone
			ItemStack[] on = new ItemStack[4];
			for (int k = 0; k < 4; k++) {
				on[k] = i == 0 || i == k + 1 ? pieces[k] : ItemStack.EMPTY;
			}
			try (NativeImage im = HudDoll.picture(h, own -> stand(own, on))) {
				if (im == null) {
					return;
				}
				shots[i] = im.getPixelsRGBA();
			}
		}
		byte[] at = new byte[w * h];
		float[] lum = new float[w * h];
		int[] many = new int[101];
		int seen = 0, side = (h - w) / 2;
		float edge = 4f * h / TALL;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int i = y * w + x, from = y * h + x + side, c = shots[0][from];
				at[i] = -1;
				if ((c >>> 24) < 100) {
					continue;
				}
				int piece = -1, off = Integer.MAX_VALUE;
				for (int k = 0; k < 4; k++) {
					int d = shots[k + 1][from];
					if ((d >>> 24) >= 100) {
						int diff = Math.abs((d & 255) - (c & 255)) + Math.abs((d >> 8 & 255) - (c >> 8 & 255)) + Math.abs((d >> 16 & 255) - (c >> 16 & 255));
						if (diff < off) {
							off = diff;
							piece = k;
						}
					}
				}
				if (piece < 0) {
					continue;
				}
				float across = x + 0.5f - w / 2f; // its left is on the right, as it faces you
				at[i] = (byte) (piece == 0 ? PartDamage.HEAD : piece == 1 ? across > edge ? PartDamage.LARM : across < -edge ? PartDamage.RARM : PartDamage.CHEST
						: across >= 0f ? PartDamage.LLEG : PartDamage.RLEG);
				lum[i] = (0.4f * (c & 255) + 0.45f * (c >> 8 & 255) + 0.15f * (c >> 16 & 255)) / 255f; // (red is the low byte)
				many[Math.round(Mth.clamp(lum[i], 0f, 1f) * 100f)]++;
				seen++;
			}
		}
		if (seen == 0) {
			return;
		}
		int high = 100; // a black suit is light here too: its brightest tenth sets the scale
		for (int n = 0; high > 1 && (n += many[high]) < seen / 10;) {
			high--;
		}
		float gain = Mth.clamp(0.7f / (high / 100f), 0.9f, 3.5f);
		for (int i = 0; i < lum.length; i++) {
			lum[i] = Math.min(1f, lum[i] * gain);
		}
		part = at;
		bright = lum;
	}

	private static void stand(GuiGraphics own, ItemStack[] pieces) {
		ArmorStand s = new ArmorStand(Minecraft.getInstance().level, 0, 0, 0);
		s.setInvisible(true);
		s.setNoBasePlate(true);
		s.setNoGravity(true);
		Rotations none = new Rotations(0f, 0f, 0f);
		s.setHeadPose(none);
		s.setBodyPose(none);
		s.setLeftArmPose(none);
		s.setRightArmPose(none);
		s.setLeftLegPose(none);
		s.setRightLegPose(none);
		for (int i = 0; i < 4; i++) {
			s.setItemSlot(SLOTS[i], pieces[i]);
		}
		s.setYRot(180f);
		s.yRotO = s.yBodyRot = s.yBodyRotO = s.yHeadRot = s.yHeadRotO = 180f;
		InventoryScreen.renderEntityInInventory(own, h / 2f, h / 2f, 16f * h / TALL, new Vector3f(0f, MIDDLE / 16f, 0f),
				new Quaternionf().rotateZ((float) Math.PI), null, s);
	}

	// ------------------------------------------------------------------ the light

	private static int partAt(int x, int y) {
		return x < 0 || y < 0 || x >= w || y >= h ? -1 : part[y * w + x];
	}

	private static void paint(int[] want) {
		painted = want;
		int fine = want[want.length - 1];
		if (texture == null || texture.getPixels() == null || texture.getPixels().getWidth() != w || texture.getPixels().getHeight() != h) {
			texture = new DynamicTexture(w, h, true);
			Minecraft.getInstance().getTextureManager().register(ID, texture); // (closes the one before it)
		}
		NativeImage im = texture.getPixels();
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int p = partAt(x, y), c;
				if (p < 0) { // a thin glow round it
					int n = Math.max(Math.max(partAt(x - 1, y), partAt(x + 1, y)), Math.max(partAt(x, y - 1), partAt(x, y + 1)));
					c = n < 0 ? 0 : IronManGui.alpha(want[n * 2], 0.55f);
				} else {
					int col = want[p * 2], below = partAt(x, y + 1), right = partAt(x + 1, y);
					float l = bright[y * w + x];
					c = IronManGui.lerp(DEEP, col, Math.min(1f, (col == fine ? 0.26f : 0.42f) + l));
					if (l > 0.8f) {
						c = IronManGui.lerp(c, 0xFFFFFFFF, 0.7f);
					}
					if (below != p && below >= 0 || right != p && right >= 0) {
						c = IronManGui.lerp(c, DARK, 0.65f);
					}
					if (y / px % 2 == 1) {
						c = IronManGui.lerp(c, DARK, 0.09f);
					}
					c = IronManGui.lerp(c, 0xFFFFFFFF, want[p * 2 + 1] / 8f);
				}
				im.setPixelRGBA(x, y, c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255);
			}
		}
		texture.upload();
	}
}
