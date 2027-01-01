package com.projecthero.mod.client.hulk;

import java.util.Arrays;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.hulk.Hulk;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.12 (user), what being the Hulk does to his own screen: a soft green edge, veins that grow in from the sides with his rage and
 * beat like a heart (drawn under the HUD, {@code HulkScreenMixin}), and one Meter health bar in the place of his hearts.
 *
 * <p>The veins are made from a fixed seed in {@value #CELL}-pixel cells of the GUI, once per window size, so they fit every window and
 * GUI scale and are the same for everybody. Each cell knows the rage it shows at; the middle of the screen always stays clear.
 */
public final class HulkScreen {
	private static final int CELL = 2;
	private static final int SEED = 77713;
	/** side (0 left, 1 right, 2 top, 3 bottom), place along it, lean, length, thickness, the rage it is first seen at. */
	private static final float[][] TRUNKS = { { 0, .08f, .5f, 46, 1.7f, 14 }, { 0, .3f, .1f, 40, 1.5f, 30 }, { 0, .52f, -.15f, 44, 1.9f, 20 },
			{ 0, .74f, -.1f, 36, 1.4f, 42 }, { 0, .95f, -.55f, 46, 1.8f, 26 }, { 1, .05f, -.5f, 46, 1.8f, 18 }, { 1, .27f, -.1f, 42, 1.6f, 26 },
			{ 1, .47f, .15f, 40, 1.5f, 36 }, { 1, .66f, .05f, 34, 1.3f, 50 }, { 1, .97f, .6f, 40, 1.6f, 22 }, { 2, .14f, .3f, 26, 1.4f, 24 },
			{ 2, .3f, .15f, 20, 1.1f, 48 }, { 2, .44f, 0, 14, .9f, 66 }, { 2, .58f, -.1f, 15, .9f, 58 }, { 2, .72f, -.2f, 21, 1.2f, 40 },
			{ 2, .88f, -.3f, 28, 1.5f, 16 }, { 3, .1f, .4f, 26, 1.4f, 34 }, { 3, .22f, .2f, 20, 1.1f, 54 }, { 3, .8f, -.2f, 18, 1.1f, 60 },
			{ 3, .92f, -.4f, 26, 1.4f, 32 } };

	/** The veins of the window size they were last made for: cell x, cell y, birth rage and brightness of each. */
	private static int madeWidth, madeHeight, count;
	private static short[] cellX = new short[0], cellY = new short[0];
	private static float[] birth = new float[0], core = new float[0];

	/** What is on screen now, following his real rage smoothly. */
	private static float shownRage, shown, beatPhase;
	private static long lastFrame;

	private HulkScreen() {
	}

	// ---------------------------------------------------------------- the edge and the veins

	public static void renderEdges(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		Player player = mc.player;
		long now = Util.getMillis();
		float dt = Mth.clamp((now - lastFrame) / 1000.0f, 0.0f, 0.1f);
		lastFrame = now;
		boolean on = player != null && player == mc.getCameraEntity() && !player.isSpectator() && Hulk.isHulk(player)
				&& !HulkRampageClient.viewTaken();
		shown = Mth.clamp(shown + (on ? dt : -dt) * 2.0f, 0.0f, 1.0f);
		if (shown <= 0.0f) {
			shownRage = 0.0f;
			return;
		}
		if (on) {
			shownRage += (Hulk.rage(player) - shownRage) * Math.min(1.0f, dt * 4.0f);
		}
		float f = Mth.clamp(shownRage / 100.0f, 0.0f, 1.0f);
		beatPhase = (beatPhase + dt * (0.8f + f)) % 1.0f;
		float beat = beat(beatPhase) * Mth.clamp((shownRage - 35.0f) / 65.0f, 0.0f, 1.0f);
		int width = g.guiWidth(), height = g.guiHeight();
		if (width != madeWidth || height != madeHeight) {
			grow(width, height);
		}
		VertexConsumer buffer = g.bufferSource().getBuffer(RenderType.gui());
		Matrix4f pose = g.pose().last().pose();
		edge(buffer, pose, width, height, 20.0f + 26.0f * f, (0.25f + 0.3f * f + 0.05f * beat) * shown, Math.round(170 + 30 * f));
		for (int i = 0; i < count; i++) {
			float b = birth[i] - beat * 2.5f;
			if (b >= shownRage) {
				continue;
			}
			float light = core[i] * (0.62f + 0.38f * beat) * (0.55f + 0.45f * f);
			float alpha = (0.42f + 0.4f * core[i]) * Math.min(1.0f, (shownRage - b) / 9.0f) * (0.72f + 0.28f * f) * shown;
			int x = cellX[i] * CELL, y = cellY[i] * CELL;
			quad(buffer, pose, x, y, x + CELL, y + CELL, argb(alpha, Math.round(16 + 92 * light), Math.round(74 + 176 * light), Math.round(22 + 44 * light)));
		}
		g.flush();
	}

	/** Ten soft steps of green, each a frame inside the last: strongest at the sides of the screen. */
	private static void edge(VertexConsumer buffer, Matrix4f pose, int width, int height, float deep, float strength, int green) {
		int outerX = 0, outerY = 0;
		for (int step = 10; step >= 1; step--) {
			float in = deep * (1.0f - Mth.sqrt((step - 0.5f) / 10.0f));
			int x = Math.round(in / CELL) * CELL, y = Math.round(in / 1.15f / CELL) * CELL;
			if (x <= outerX && y <= outerY) {
				continue;
			}
			int colour = argb(strength * step / 10.0f, 40, green, 36);
			quad(buffer, pose, outerX, outerY, width - outerX, y, colour);
			quad(buffer, pose, outerX, height - y, width - outerX, height - outerY, colour);
			quad(buffer, pose, outerX, y, x, height - y, colour);
			quad(buffer, pose, width - x, y, width - outerX, height - y, colour);
			outerX = x;
			outerY = y;
		}
	}

	private static void quad(VertexConsumer buffer, Matrix4f pose, int x0, int y0, int x1, int y1, int colour) {
		if (x1 <= x0 || y1 <= y0) {
			return;
		}
		buffer.addVertex(pose, x0, y0, 0.0f).setColor(colour);
		buffer.addVertex(pose, x0, y1, 0.0f).setColor(colour);
		buffer.addVertex(pose, x1, y1, 0.0f).setColor(colour);
		buffer.addVertex(pose, x1, y0, 0.0f).setColor(colour);
	}

	private static int argb(float alpha, int r, int g, int b) {
		return Math.round(255.0f * Mth.clamp(alpha, 0.0f, 1.0f)) << 24 | r << 16 | g << 8 | b;
	}

	/** A heartbeat: two soft bumps, 0..1. */
	private static float beat(float p) {
		double one = (p - 0.16) / 0.075, two = (p - 0.4) / 0.085;
		return (float) Math.min(1.0, Math.exp(-one * one) + 0.6 * Math.exp(-two * two));
	}

	// ---------------------------------------------------------------- growing them (once per window size)

	private static void grow(int width, int height) {
		madeWidth = width;
		madeHeight = height;
		Grower grower = new Grower(Mth.positiveCeilDiv(width, CELL), Mth.positiveCeilDiv(height, CELL));
		for (float[] t : TRUNKS) {
			float length = t[3] * grower.unit;
			double lean = t[2];
			switch ((int) t[0]) {
				case 0 -> grower.vein(0, t[1] * grower.rows, lean, length, t[4], t[5], 100, 0);
				case 1 -> grower.vein(grower.columns - 1, t[1] * grower.rows, Math.PI + lean, length, t[4], t[5], 100, 0);
				case 2 -> grower.vein(t[1] * grower.columns, 0, Math.PI / 2 - lean, length, t[4], t[5], 100, 0);
				default -> grower.vein(t[1] * grower.columns, grower.rows - 1, -Math.PI / 2 + lean, length, t[4], t[5], 100, 0);
			}
		}
		int n = 0;
		for (float b : grower.birth) {
			n += b < 200.0f ? 1 : 0;
		}
		cellX = new short[n];
		cellY = new short[n];
		birth = new float[n];
		core = new float[n];
		count = 0;
		for (int i = 0; i < grower.birth.length; i++) {
			if (grower.birth[i] < 200.0f) {
				cellX[count] = (short) (i % grower.columns);
				cellY[count] = (short) (i / grower.columns);
				birth[count] = grower.birth[i];
				core[count++] = grower.core[i];
			}
		}
	}

	private static final class Grower {
		final int columns, rows;
		final float unit;
		final float[] birth, core;
		private int seed = SEED;

		Grower(int columns, int rows) {
			this.columns = columns;
			this.rows = rows;
			this.unit = Math.min(columns, rows * 1.78f) / 240.0f; // the same share of every screen
			this.birth = new float[columns * rows];
			this.core = new float[columns * rows];
			Arrays.fill(this.birth, 255.0f);
		}

		private double random() {
			this.seed = this.seed * 1103515245 + 12345;
			return ((this.seed >>> 8) & 0xFFFF) / 65536.0;
		}

		private void put(double x, double y, double born, double bright) {
			int cx = (int) x, cy = (int) y;
			if (cx < 0 || cy < 0 || cx >= this.columns || cy >= this.rows) {
				return;
			}
			int o = cy * this.columns + cx;
			this.birth[o] = Math.min(this.birth[o], (float) born);
			this.core[o] = Math.max(this.core[o], (float) bright);
		}

		void vein(double x, double y, double aim, double length, double wide, double from, double to, int depth) {
			double dir = aim;
			for (int i = 0; i < length; i++) {
				double t = i / length, born = from + (to - from) * t, w = wide * (1 - t * 0.8);
				double u = (x / this.columns - 0.5) / 0.5, v = (y / this.rows - 0.5) / 0.5;
				if (Math.sqrt(u * u * 1.15 + v * v * 0.95) < 0.6) {
					return; // the middle of the screen stays clear
				}
				int r = (int) Math.ceil(w);
				for (int a = -r; a <= r; a++) {
					for (int c = -r; c <= r; c++) {
						double q = Math.sqrt(a * a + c * c);
						if (q <= w + 0.15) {
							put(x + a, y + c, born + q * 9 * (1 - t * 0.5), 1 - q / (w + 0.8));
						}
					}
				}
				dir += (random() - 0.5) * 0.95;
				dir += (aim - dir) * 0.16;
				x += Math.cos(dir);
				y += Math.sin(dir);
				if (depth < 3 && i > 3 && random() < (depth == 0 ? 0.085 : 0.07)) {
					int side = random() < 0.5 ? -1 : 1;
					double turn = dir + side * (0.55 + random() * 0.6);
					vein(x, y, turn, (length - i) * (0.45 + random() * 0.35), Math.max(0.3, w * 0.62), born + 3, Math.min(104, to + 4), depth + 1);
				}
			}
		}
	}

	// ---------------------------------------------------------------- his health, where the hearts were

	/** The hearts give way to the bar: while he is the Hulk, and for the moment his big health stays after the change back. */
	public static boolean ownsHearts(Player player) {
		return player != null && Hulk.hasPower(player) && (Hulk.isHulk(player) || player.getMaxHealth() >= 80.0f);
	}

	/** The Meter bar and its number in the 81 pixels the hearts had; {@code x}, {@code y} the first heart's corner. */
	public static void renderHealth(GuiGraphics g, Player player, int x, int y, boolean hurt) {
		var font = Minecraft.getInstance().font;
		float frac = player.getHealth() / Math.max(1.0f, player.getMaxHealth());
		int extra = Mth.ceil(player.getAbsorptionAmount());
		// what the hearts' colours said: poisoned, withered, frozen; white for a blink when he is hit
		int colour = hurt ? 0xFFFFFF : player.hasEffect(MobEffects.POISON) ? 0xC8B432 : player.hasEffect(MobEffects.WITHER) ? 0x9040C0
				: player.isFullyFrozen() ? 0x50A0FF : 0xE02020;
		int wide = 60;
		if (extra > 0) {
			// golden hearts: a thin gold bar under it
			VanillaHud.bar(g, x, y, wide, frac, colour);
			VanillaHud.bar(g, x, y + 5, wide, extra / Math.max(1.0f, player.getMaxHealth()), 0xFFD030, com.projecthero.mod.hero.visual.MutationMeters.Style.HAIRLINE);
		} else {
			VanillaHud.bar(g, x, y + 2, wide, frac, colour);
		}
		String number = String.valueOf(Mth.ceil(player.getHealth()));
		g.drawString(font, number, x + 81 - font.width(number), y + 1, 0xFFFFFFFF, true);
	}
}
