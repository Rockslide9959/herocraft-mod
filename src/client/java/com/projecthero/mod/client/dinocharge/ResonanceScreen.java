package com.projecthero.mod.client.dinocharge;

import java.util.List;
import java.util.Random;

import org.lwjgl.glfw.GLFW;

import com.projecthero.mod.dinocharge.trial.ResonancePayloads;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;

/**
 * v0.18.2: Energem Resonance, the Trial's hard minigame. A needle sweeps round a ring; an arc in the Energem's colour sits
 * somewhere on it. Press Space while the needle is inside the arc: eight hits in a row win. Each hit narrows the arc (40
 * degrees down to 10) and speeds the needle up; from the fifth hit the needle reverses at random. A miss ends the run; three
 * lost runs and the Energem goes dark (the server decides that). Esc gives up (the runs already lost still count).
 */
public class ResonanceScreen extends Screen {
	public static final int HITS_TO_WIN = 8;
	public static final int RUNS = 3;

	private final BlockPos altar;
	private final int color;
	private final Random random = new Random();

	private int hits;
	private int failedRuns;
	private float needle; // degrees, 0 = up, clockwise
	private int dir = 1;
	private float arcCentre;
	private long last;
	private float nextFlip;
	private float missFlash;
	private float hitFlash;
	private float pause = 0.8f;
	private boolean sent;

	public ResonanceScreen(BlockPos altar, int color) {
		super(Component.translatable("screen.projecthero.resonance.title"));
		this.altar = altar;
		this.color = color & 0xFFFFFF;
		newArc();
	}

	public static void open(ResonancePayloads.Open payload) {
		Minecraft.getInstance().setScreen(new ResonanceScreen(payload.pos(), payload.color()));
	}

	// ---------------------------------------------------------------- rules

	public static float arcWidth(int hits) {
		return Mth.lerp(Math.min(1f, hits / (float) (HITS_TO_WIN - 1)), 40f, 10f);
	}

	public static float speed(int hits) {
		return 150f + 28f * hits;
	}

	private void newArc() {
		// somewhere at least 90 degrees away from the needle, so every hit takes a real sweep
		arcCentre = Mth.wrapDegrees(needle + dir * (90f + random.nextFloat() * 180f));
		nextFlip = 0.5f + random.nextFloat() * 0.9f;
	}

	private boolean inArc() {
		return Math.abs(Mth.wrapDegrees(needle - arcCentre)) <= arcWidth(hits) / 2f;
	}

	private void press() {
		if (pause > 0f || sent) {
			return;
		}
		if (inArc()) {
			hits++;
			hitFlash = 1f;
			sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f + hits * 0.08f);
			if (hits >= HITS_TO_WIN) {
				sound(SoundEvents.PLAYER_LEVELUP, 1.4f);
				finish(true);
				return;
			}
			newArc();
		} else {
			failedRuns++;
			missFlash = 1f;
			sound(SoundEvents.AMETHYST_BLOCK_BREAK, 0.6f);
			if (failedRuns >= RUNS) {
				finish(false);
				return;
			}
			hits = 0;
			dir = 1;
			pause = 1.0f;
			newArc();
		}
	}

	private void sound(net.minecraft.sounds.SoundEvent s, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
	}

	private void sound(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> s, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
	}

	private void finish(boolean won) {
		if (sent) {
			return;
		}
		sent = true;
		ClientPlayNetworking.send(new ResonancePayloads.Result(altar, won, won ? 0 : failedRuns));
		onClose();
	}

	@Override
	public void onClose() {
		if (!sent) {
			sent = true;
			ClientPlayNetworking.send(new ResonancePayloads.Result(altar, false, failedRuns));
		}
		super.onClose();
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (key == GLFW.GLFW_KEY_SPACE) {
			press();
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		long now = System.nanoTime();
		float dt = last == 0L ? 0f : Math.min(0.1f, (now - last) / 1.0e9f);
		last = now;
		if (pause > 0f) {
			pause -= dt;
		} else if (!sent) {
			needle = Mth.wrapDegrees(needle + dir * speed(hits) * dt);
			if (hits >= 4) {
				nextFlip -= dt;
				if (nextFlip <= 0f) {
					dir = -dir;
					nextFlip = 0.5f + random.nextFloat() * 0.9f;
				}
			}
		}
		hitFlash = Math.max(0f, hitFlash - dt * 3f);
		missFlash = Math.max(0f, missFlash - dt * 2f);

		int cx = width / 2;
		int cy = height / 2 - 6;
		int radius = Math.min(70, Math.min(width, height) / 4);
		// the ring
		for (int i = 0; i < 180; i++) {
			float a = i * 2f;
			plot(g, cx, cy, radius, a, 2, 0xFF3A3A44);
		}
		// the arc
		float w = arcWidth(hits);
		int arcColour = 0xFF000000 | color;
		for (float a = -w / 2f; a <= w / 2f; a += 1f) {
			plot(g, cx, cy, radius, arcCentre + a, 4, arcColour);
		}
		// the needle
		int needleColour = missFlash > 0f ? 0xFFFF4040 : (inArc() ? 0xFFFFFFFF : 0xFFC8C8D0);
		for (int r = 6; r <= radius + 4; r += 2) {
			plot(g, cx, cy, r, needle, 2, needleColour);
		}
		// the Energem, pulsing
		float pulse = 0.5f + 0.5f * Mth.sin(now / 1.0e9f * 4f);
		int gem = mix(color, 0xFFFFFF, 0.25f * pulse + 0.6f * hitFlash);
		int s = 8 + (int) (2 * pulse);
		for (int y = -s; y <= s; y++) {
			int half = s - Math.abs(y);
			g.fill(cx - half, cy + y, cx + half + 1, cy + y + 1, 0xFF000000 | gem);
		}
		// hit pips
		for (int i = 0; i < HITS_TO_WIN; i++) {
			int px = cx - HITS_TO_WIN * 6 + i * 12 + 3;
			int py = cy + radius + 14;
			g.fill(px, py, px + 7, py + 7, i < hits ? arcColour : 0xFF2A2A30);
		}
		// text (wrapped to a column)
		int col = Math.min(width - 20, 260);
		int y = cy - radius - 34;
		y = wrapped(g, title, cx, y, col, 0xFFFFE070);
		wrapped(g, Component.translatable("screen.projecthero.resonance.how"), cx, y + 2, col, 0xFFB8B8C0);
		int by = cy + radius + 28;
		Component status = pause > 0f && failedRuns > 0 ? Component.translatable("screen.projecthero.resonance.missed")
				: Component.translatable("screen.projecthero.resonance.status", hits, HITS_TO_WIN, RUNS - failedRuns);
		wrapped(g, status, cx, by, col, missFlash > 0f ? 0xFFFF7070 : 0xFFE0E0E8);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		g.fill(0, 0, width, height, 0xC0080810);
	}

	private int wrapped(GuiGraphics g, Component text, int cx, int y, int width, int colour) {
		List<FormattedCharSequence> lines = font.split(text, width);
		for (FormattedCharSequence line : lines) {
			g.drawString(font, line, cx - font.width(line) / 2, y, colour, false);
			y += font.lineHeight + 1;
		}
		return y;
	}

	private static void plot(GuiGraphics g, int cx, int cy, int r, float deg, int size, int colour) {
		double a = Math.toRadians(deg);
		int x = cx + (int) Math.round(Math.sin(a) * r);
		int y = cy - (int) Math.round(Math.cos(a) * r);
		g.fill(x - size / 2, y - size / 2, x - size / 2 + size, y - size / 2 + size, colour);
	}

	private static int mix(int a, int b, float t) {
		t = Mth.clamp(t, 0f, 1f);
		int r = (int) Mth.lerp(t, (a >> 16) & 0xFF, (b >> 16) & 0xFF);
		int gg = (int) Mth.lerp(t, (a >> 8) & 0xFF, (b >> 8) & 0xFF);
		int bl = (int) Mth.lerp(t, a & 0xFF, b & 0xFF);
		return (r << 16) | (gg << 8) | bl;
	}
}
