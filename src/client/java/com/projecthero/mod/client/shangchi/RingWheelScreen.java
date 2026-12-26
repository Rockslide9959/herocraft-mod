package com.projecthero.mod.client.shangchi;

import org.joml.Matrix4f;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.gui.PowerWheelScreen;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.shangchi.RingConstructs;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.network.ShangActionPayload;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** v0.18.11 Shang-Chi's Ring Wheel (hold V): which of the things the ten rings can make V makes from now on. Point and let go of V, or click. He can keep moving under it. */
public final class RingWheelScreen extends Screen {
	private static final int TRACK = 0xD0080809, FILL = 0xE8101012, FILL_ALT = 0xE8161619, TEXT = 0xFFF2F0EC, DIM = 0xFFA9A8A6;
	private static final int DEAD_ZONE = 22;
	/** The shape each entry makes (for "it's out now"). */
	static final int[] KIND = { RingShape.STILTS, RingShape.PLATFORM, RingShape.CAGE, RingShape.GIANT, RingShape.SAW, RingShape.GAUNTLETS, RingShape.BRIDGE, RingShape.LAUNCHER, RingShape.DRILL,
			RingShape.CANNON, RingShape.HAMMER, RingShape.SENTRIES, RingShape.STORM };
	private int hovered = -1, ticks;
	private boolean held, picked;
	/** Only the film harness sets these. */
	public static volatile int forceHover = -1;

	public RingWheelScreen() {
		super(Component.translatable("screen.projecthero.shang_chi.wheel"));
	}

	private static KeyMapping key() {
		return ModKeyBindings.ABILITY_SLOTS[AbilitySlot.SLOT_5.ordinal()];
	}

	@Override
	public void tick() {
		ticks++;
		InputConstants.Key k = KeyBindingHelper.getBoundKeyOf(key());
		if (forceHover < 0 && k.getType() == InputConstants.Type.KEYSYM) {
			if (InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), k.getValue())) {
				held = true;
			} else if (held || ticks > 2) {
				pick();
			}
		}
		var p = Minecraft.getInstance().player;
		if (p == null || !p.isAlive() || !ShangChi.ringed(p)) {
			onClose();
		}
	}

	@Override
	public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
		if (forceHover < 0 && key().matches(keyCode, scanCode)) {
			pick();
			return true;
		}
		return super.keyReleased(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		pick();
		return true;
	}

	private void pick() {
		if (!picked) {
			picked = true;
			if (hovered >= 0) {
				ClientPlayNetworking.send(new ShangActionPayload(hovered));
			}
			onClose();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		g.fillGradient(0, 0, width, height, 0x50000000, 0x90000000);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		var p = Minecraft.getInstance().player;
		if (p == null) {
			return;
		}
		int n = RingConstructs.COUNT;
		float outer = Math.max(66f, Math.min(116f, Math.min(width * 0.36f, (height - 56) / 2f))), inner = outer * 0.52f, cx = width / 2f,
				cy = outer + Math.max(6f, (height - 50f - outer * 2f) / 2f);
		hovered = -1;
		if (Math.hypot(mouseX - cx, mouseY - cy) > DEAD_ZONE) {
			double a = (Math.atan2(mouseY - cy, mouseX - cx) + Math.PI / 2 + Math.PI / n + Math.PI * 2) % (Math.PI * 2);
			hovered = (int) (a / (Math.PI * 2) * n) % n;
		}
		if (forceHover >= 0) {
			hovered = forceHover % n;
		}
		RingInk ink = RingInk.of(p);
		int lit = ink.solid(0.15f), dim = ink.solid(-0.55f);
		int chosen = RingConstructs.index(ShangChi.peek(p).chosen);
		VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
		Matrix4f m = g.pose().last().pose();
		PowerWheelScreen.sector(vc, m, cx, cy, inner - 6, outer + 3f, 0, Math.PI * 2, TRACK);
		PowerWheelScreen.sector(vc, m, cx, cy, outer + 2f, outer + 3f, 0, Math.PI * 2, dim);
		double seg = Math.PI * 2 / n;
		for (int j = 0; j < n; j++) {
			double mid = -Math.PI / 2 + j * seg, e0 = mid - seg / 2, e1 = mid + seg / 2;
			boolean hv = j == hovered, on = j == chosen;
			float r1 = outer + (hv ? 5f : 0f);
			PowerWheelScreen.band(vc, m, cx, cy, inner, r1, e0, e1, 1.6f, hv ? 0xC0000000 | ink.solid(-0.6f) & 0xFFFFFF : j % 2 == 0 ? FILL : FILL_ALT);
			PowerWheelScreen.band(vc, m, cx, cy, r1 - (on ? 3f : 1f), r1, e0, e1, 1.6f, on || hv ? lit : dim);
			PowerWheelScreen.band(vc, m, cx, cy, inner, inner + 1f, e0, e1, 1.6f, hv ? lit : dim);
			icon(vc, m, j, cx + (float) Math.cos(mid) * (inner + outer) / 2, cy + (float) Math.sin(mid) * (inner + outer) / 2 - 5, hv ? ink.solid(0.75f) : lit);
		}
		PowerWheelScreen.sector(vc, m, cx, cy, 0f, inner - 7f, 0, Math.PI * 2, 0xE80A0A0B);
		g.flush();
		for (int j = 0; j < n; j++) {
			double mid = -Math.PI / 2 + j * seg;
			float r = (inner + outer) / 2f;
			Component name = Component.translatable("projecthero.shang_chi.construct." + RingConstructs.IDS[j]);
			float x = cx + (float) Math.cos(mid) * r, y = cy + (float) Math.sin(mid) * r + 7;
			// as wide as its slice is there; two words that don't fit stand on two lines
			float room = (float) Math.min((outer - inner) * 0.98, (r + 7 * Math.sin(mid)) * seg * 0.92 / Math.max(0.2, Math.abs(Math.sin(mid))));
			String[] words = name.getString().split(" ", 2);
			if (words.length == 2 && font.width(name) * 0.72f > room) {
				text(g, Component.literal(words[0]), x, y - 1, room, 0.8f, TEXT);
				text(g, Component.literal(words[1]), x, y + 6, room, 0.8f, TEXT);
			} else {
				text(g, name, x, y, room, 0.8f, TEXT);
			}
		}
		text(g, hovered < 0 ? getTitle() : Component.translatable("projecthero.shang_chi.construct." + RingConstructs.IDS[hovered]), cx, cy - 8, (inner - 8) * 1.75f, 1f, lit);
		text(g, Component.translatable("screen.projecthero.shang_chi.wheel.hint"), cx, cy + 5, (inner - 8) * 1.75f, 0.75f, DIM);
		if (hovered >= 0) {
			int y = Math.round(cy + outer + 9);
			g.fill(0, y - 3, width, height, 0xC0070708);
			for (FormattedCharSequence row : font.split(Component.translatable("projecthero.shang_chi.construct." + RingConstructs.IDS[hovered] + ".desc"), Math.min(330, width - 24))) {
				if (y > height - 10) {
					break;
				}
				g.drawString(font, row, Math.round(cx - font.width(row) / 2f), y, TEXT, false);
				y += 10;
			}
		}
	}

	/** Each construct drawn out of little rings. */
	private static void icon(VertexConsumer vc, Matrix4f m, int j, float x, float y, int c) {
		switch (j) {
			case RingConstructs.STILTS -> {
				for (int k = 0; k < 3; k++) {
					o(vc, m, x - 4, y - 5 + k * 4, 2.2f, 1.1f, c);
					o(vc, m, x + 4, y - 5 + k * 4, 2.2f, 1.1f, c);
				}
			}
			case RingConstructs.DRILL -> {
				for (int k = 0; k < 4; k++) {
					o(vc, m, x - 5 + k * 3.6f, y, 5.2f - k * 1.4f, 1, c);
				}
			}
			case RingConstructs.CANNON -> {
				for (int k = 0; k < 4; k++) {
					o(vc, m, x - 6 + k * 2.4f, y, 3.2f, 0.9f, c);
				}
				PowerWheelScreen.sector(vc, m, x + 6, y, 0, 2, 0, Math.PI * 2, c);
			}
			case RingConstructs.HAMMER -> {
				o(vc, m, x, y - 3, 4.4f, 1.2f, c);
				o(vc, m, x, y - 3, 2, 0.9f, c);
				PowerWheelScreen.sector(vc, m, x, y + 3, 0, 1, 0, Math.PI * 2, c);
				PowerWheelScreen.sector(vc, m, x, y + 5.4f, 0, 1, 0, Math.PI * 2, c);
			}
			case RingConstructs.SENTRIES -> {
				for (int k = 0; k < 6; k++) {
					o(vc, m, x + (float) Math.cos(k * Math.PI / 3) * 6, y + (float) Math.sin(k * Math.PI / 3) * 5, 1.9f, 0.9f, c);
				}
				PowerWheelScreen.sector(vc, m, x, y, 0, 1.4f, 0, Math.PI * 2, c);
			}
			case RingConstructs.STORM -> {
				for (int k = 0; k < 4; k++) {
					o(vc, m, x + (k % 2 == 0 ? -0.8f : 0.8f), y + 5 - k * 3.2f, 1.4f + k * 1.3f, 0.9f, c);
				}
			}
			case RingConstructs.PLATFORM -> {
				for (int k = 0; k < 5; k++) {
					o(vc, m, x - 6 + (k < 3 ? k * 6 : k * 6 - 15), y + (k < 3 ? 1.5f : -2.5f), 3, 1, c);
				}
			}
			case RingConstructs.CAGE -> {
				o(vc, m, x, y, 7, 1.1f, c);
				o(vc, m, x, y, 3.2f, 1, c);
				PowerWheelScreen.sector(vc, m, x, y, 0, 1.2f, 0, Math.PI * 2, c);
			}
			case RingConstructs.GIANT -> {
				o(vc, m, x, y, 7, 2.2f, c);
				o(vc, m, x, y, 4, 0.7f, c);
			}
			case RingConstructs.SAW -> {
				for (int k = 0; k < 6; k++) {
					o(vc, m, x + (float) Math.cos(k * Math.PI / 3) * 4.4f, y + (float) Math.sin(k * Math.PI / 3) * 4.4f, 2.6f, 0.9f, c);
				}
			}
			case RingConstructs.GAUNTLETS -> {
				for (int k = 0; k < 3; k++) {
					o(vc, m, x - 4, y - 3 + k * 2.6f, 3.4f, 1, c);
					o(vc, m, x + 4, y - 3 + k * 2.6f, 3.4f, 1, c);
				}
			}
			case RingConstructs.BRIDGE -> {
				for (int k = 0; k < 5; k++) {
					o(vc, m, x - 8 + k * 4, y + 2 - (float) Math.sin(k * Math.PI / 4) * 4, 2.4f, 1, c);
				}
			}
			default -> {
				for (int k = 0; k < 3; k++) {
					o(vc, m, x - 4 + k * 4, y + 3 - k * 3, 5 - k, 1, c);
				}
			}
		}
	}

	private static void o(VertexConsumer vc, Matrix4f m, float x, float y, float r, float w, int c) {
		PowerWheelScreen.sector(vc, m, x, y, r - w, r, 0, Math.PI * 2, c);
	}

	private void text(GuiGraphics g, Component c, float x, float y, float room, float scale, int colour) {
		float fit = Math.min(scale, room / Math.max(1, font.width(c)));
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(fit, fit, 1f);
		g.drawString(font, c, Math.round(-font.width(c) / 2f), 0, colour, true);
		g.pose().popPose();
	}
}
