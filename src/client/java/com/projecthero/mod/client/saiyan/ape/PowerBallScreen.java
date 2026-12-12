package com.projecthero.mod.client.saiyan.ape;

import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.projecthero.mod.saiyan.SaiyanApeControl;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.network.SaiyanActionPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * v0.18.5 (user): the Great Ape on the form wheel opens this timing minigame. A small moon -- the Power Ball -- runs round a ring;
 * press Space (or click) while it crosses the glowing mark, {@link SaiyanConfig#POWER_BALL_HITS} times. Each hit moves the mark and
 * speeds the moon up; one miss and the Power Ball fizzles (no change, a short wait). A win sends the result and the server plays
 * the Power Ball cutscene. Esc backs out without a try.
 */
public final class PowerBallScreen extends Screen {
	private static final int RING = 56;
	private float angle = -90f, prevAngle = -90f, speed = 4.5f, mark, half = 20f;
	private int hits, flash, doneTicks = -1;
	private boolean won, sent;
	private final int stage;

	public PowerBallScreen(int stage) {
		super(Component.translatable("screen.projecthero.saiyan.power_ball"));
		this.stage = stage;
		this.mark = 60f + (float) (Math.random() * 180.0);
	}

	@Override
	public void tick() {
		prevAngle = angle;
		if (doneTicks < 0) {
			angle += speed;
		}
		if (flash > 0) {
			flash--;
		}
		if (doneTicks >= 0 && ++doneTicks >= 22) {
			finish();
		}
	}

	private void finish() {
		if (!sent) {
			sent = true;
			ClientPlayNetworking.send(new SaiyanActionPayload(SaiyanActionPayload.Action.POWER_BALL, won ? 1 : 0));
		}
		Minecraft.getInstance().setScreen(null);
	}

	private static float diff(float a, float b) {
		return Math.abs(Mth.wrapDegrees(a - b));
	}

	/** The moon is on the mark right now (and the game still running). */
	public boolean onMark() {
		return doneTicks < 0 && diff(angle, mark) <= half;
	}

	public void press() {
		if (doneTicks >= 0) {
			return;
		}
		if (diff(angle, mark) <= half) {
			hits++;
			flash = 8;
			play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f + hits * 0.15f);
			if (hits >= SaiyanConfig.POWER_BALL_HITS) {
				won = true;
				doneTicks = 0;
				play(SoundEvents.BEACON_ACTIVATE, 1.4f);
				return;
			}
			mark = Mth.wrapDegrees(angle + 120f + (float) (Math.random() * 120.0));
			speed *= 1.25f;
			half *= 0.88f;
		} else {
			won = false;
			doneTicks = 0;
			play(SoundEvents.FIRE_EXTINGUISH, 0.8f);
		}
	}

	private static void play(SoundEvent s, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (key == GLFW.GLFW_KEY_SPACE || Minecraft.getInstance().options.keyJump.matches(key, scan)) {
			press();
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		press();
		return true;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
		g.fill(0, 0, width, height, 0xB0060410);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float partial) {
		super.render(g, mx, my, partial);
		int cx = width / 2, cy = height / 2 + 6;
		int wrap = Math.min(280, width - 30);
		Component title = Component.translatable(stage == 2 ? "screen.projecthero.saiyan.power_ball.ssj4" : stage == 1 ? "screen.projecthero.saiyan.power_ball.gold"
				: "screen.projecthero.saiyan.power_ball").withStyle(ChatFormatting.BOLD);
		g.drawCenteredString(font, title, cx, cy - RING - 44, stage >= 1 ? 0xFFFFD24A : 0xFFE8ECFF);
		List<FormattedCharSequence> help = font.split(Component.translatable("screen.projecthero.saiyan.power_ball.help", SaiyanConfig.POWER_BALL_HITS), wrap);
		for (int i = 0; i < help.size(); i++) {
			g.drawString(font, help.get(i), cx - font.width(help.get(i)) / 2, cy - RING - 30 + i * 10, 0xFFB8C0D8, true);
		}
		// the ring
		for (int d = 0; d < 360; d += 3) {
			double a = Math.toRadians(d);
			int x = cx + (int) Math.round(Math.cos(a) * RING), y = cy + (int) Math.round(Math.sin(a) * RING);
			g.fill(x - 1, y - 1, x + 1, y + 1, 0x80A0A8C0);
		}
		// the mark: a glowing arc
		float pulse = 0.6f + 0.4f * Mth.sin((Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime() + partial) * 0.4f);
		for (float d = -half; d <= half; d += 1.5f) {
			double a = Math.toRadians(mark + d);
			int x = cx + (int) Math.round(Math.cos(a) * RING), y = cy + (int) Math.round(Math.sin(a) * RING);
			g.fill(x - 3, y - 3, x + 3, y + 3, ((int) (90 * pulse) << 24) | 0xFF6A2A);
			g.fill(x - 2, y - 2, x + 2, y + 2, 0xFFFFC85A);
		}
		// the moon (the Power Ball) running round it
		float at = doneTicks >= 0 ? angle : Mth.lerp(partial, prevAngle, angle);
		double a = Math.toRadians(at);
		int mxp = cx + (int) Math.round(Math.cos(a) * RING), myp = cy + (int) Math.round(Math.sin(a) * RING);
		boolean fizzled = doneTicks >= 0 && !won;
		ApeControlClient.disc(g, mxp, myp, 11, fizzled ? 0x30808080 : 0x50C8DCFF);
		ApeControlClient.disc(g, mxp, myp, 7, fizzled ? 0xFF606068 : 0xFFF2F6FF);
		ApeControlClient.disc(g, mxp - 2, myp - 1, 1, 0xFFC8D0E0);
		ApeControlClient.disc(g, mxp + 2, myp + 2, 2, 0xFFCCD4E4);
		// the hits so far: little Power Balls in the middle
		for (int i = 0; i < SaiyanConfig.POWER_BALL_HITS; i++) {
			int px = cx + (i - 1) * 18;
			ApeControlClient.disc(g, px, cy, 7, i < hits ? 0x60C8DCFF : 0xC08890B0);
			ApeControlClient.disc(g, px, cy, 6, i < hits ? 0xFFF2F6FF : 0xFF2A2E3A);
			if (i < hits && flash > 0 && i == hits - 1) {
				ApeControlClient.disc(g, px, cy, 6 + flash, (flash * 12 << 24) | 0xFFFFFF);
			}
		}
		if (doneTicks >= 0) {
			Component end = Component.translatable(won ? "screen.projecthero.saiyan.power_ball.won" : "screen.projecthero.saiyan.power_ball.lost")
					.withStyle(ChatFormatting.BOLD);
			g.drawCenteredString(font, end, cx, cy + RING + 18, won ? 0xFFFFE27A : 0xFFFF6A5A);
			if (won) {
				g.fill(0, 0, width, height, ((int) (Math.min(1f, doneTicks / 22f) * 200) << 24) | 0xF0F4FF);
			}
		} else {
			g.drawCenteredString(font, Component.translatable("screen.projecthero.saiyan.power_ball.count", hits, SaiyanConfig.POWER_BALL_HITS), cx, cy + RING + 18, 0xFFA0A8C0);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Opens it if the Power Ball can be thrown now, else says why. */
	public static void open() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		String why = SaiyanApeControl.blocked(mc.player);
		if (why != null) {
			mc.player.displayClientMessage(Component.translatable(why).withStyle(ChatFormatting.GRAY), true);
			mc.setScreen(null);
			return;
		}
		if (com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb.busy(mc.player)) {
			// v0.18.5 (user): picking the Great Ape ends a held Spirit Bomb (it fizzles) before the minigame
			ClientPlayNetworking.send(new SaiyanActionPayload(SaiyanActionPayload.Action.POWER_BALL, 2));
		}
		mc.setScreen(new PowerBallScreen(SaiyanApeControl.stage(mc.player)));
	}
}
