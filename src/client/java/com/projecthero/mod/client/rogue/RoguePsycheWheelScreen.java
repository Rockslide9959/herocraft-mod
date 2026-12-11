package com.projecthero.mod.client.rogue;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.gui.PowerWheelScreen;
import com.projecthero.mod.rogue.Rogue;
import com.projecthero.mod.rogue.RogueConfig;
import com.projecthero.mod.rogue.RogueMemories;
import com.projecthero.mod.rogue.RogueNet;
import com.projecthero.mod.rogue.RogueState;
import com.projecthero.mod.rogue.RogueSteal;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * v0.18.5 Rogue's <b>psyche wheel</b> (Shift+V), in the Green Lantern / Beast Boy wheel's ring geometry: every borrowed move (with the
 * time it has left) and every permanent psyche round the ring; click one to put it on C, Shift-click a psyche to let it go. The memories
 * she took are listed beside it. After a Total Drain it opens by itself on the moves she may keep for good: click one to keep it.
 * Escape (or V) closes.
 */
public final class RoguePsycheWheelScreen extends Screen {
	private static final int DIM_TOP = 0x88000000, DIM_BOTTOM = 0xC0000000;
	private static final int SEG_FILL = 0xF0101410, SEG_FILL_ALT = 0xF0151A14, TRACK = 0xD0050605, CENTRE_FILL = 0xF0070907;
	private static final int GREEN = 0xFF8FE070, GREEN_DIM = 0xFF2E5E22, GOLD = 0xFFF2C230, TEXT_DIM = 0xFF8FA090;
	private static final int DEAD_ZONE = 24;

	/** One segment: a stolen move, and what kind. */
	private record Seg(String id, boolean psyche, boolean offer, String from, long until) {
	}

	private int hovered = -1;
	private int ticksOpen;
	/** Set only by the client film harness: hover this segment (-1 = the mouse decides). */
	public static volatile int forceHover = -1;

	public RoguePsycheWheelScreen() {
		super(Component.translatable("screen.projecthero.rogue.wheel"));
	}

	private static List<Seg> segments() {
		List<Seg> out = new ArrayList<>();
		Minecraft mc = Minecraft.getInstance();
		RogueState s = mc.player == null ? null : Rogue.peek(mc.player);
		if (s == null) {
			return out;
		}
		if (!s.offer.isEmpty()) {
			for (String id : s.offer) {
				out.add(new Seg(id, true, true, s.offerFrom, s.offerUntil));
			}
			return out;
		}
		long now = mc.level.getGameTime();
		for (RogueState.Borrowed b : s.borrowed) {
			if (b.until() > now) {
				out.add(new Seg(b.id(), false, false, b.from(), b.until()));
			}
		}
		for (RogueState.Psyche p : s.psyches) {
			out.add(new Seg(p.id(), true, false, p.from(), 0L));
		}
		return out;
	}

	private boolean offering() {
		Minecraft mc = Minecraft.getInstance();
		RogueState s = mc.player == null ? null : Rogue.peek(mc.player);
		return s != null && !s.offer.isEmpty();
	}

	@Override
	public void tick() {
		ticksOpen++;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !Rogue.hasPower(mc.player)) {
			onClose();
		}
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (com.projecthero.mod.client.ModKeyBindings.ABILITY_SLOTS[com.projecthero.mod.hero.AbilitySlot.SLOT_5.ordinal()].matches(keyCode, scanCode)
				&& ticksOpen > 4) {
			onClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		List<Seg> segs = segments();
		if (hovered < 0 || hovered >= segs.size()) {
			return true;
		}
		Seg s = segs.get(hovered);
		if (s.offer) {
			ClientPlayNetworking.send(new RogueNet.PsychePayload(RogueNet.PsychePayload.KEEP, s.id));
			onClose();
		} else if (s.psyche && hasShiftDown()) {
			ClientPlayNetworking.send(new RogueNet.PsychePayload(RogueNet.PsychePayload.LET_GO, s.id));
		} else {
			ClientPlayNetworking.send(new RogueNet.PsychePayload(RogueNet.PsychePayload.SELECT, s.id));
			onClose();
		}
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		g.fillGradient(0, 0, this.width, this.height, DIM_TOP, DIM_BOTTOM);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			return;
		}
		List<Seg> segs = segments();
		boolean offer = offering();
		int n = segs.size();
		float outer = Math.max(70f, Math.min(118f, Math.min(this.width * 0.26f, (this.height - 60) / 2f)));
		float inner = outer * 0.48f;
		float cx = this.width * (this.width > 520 ? 0.38f : 0.5f), cy = this.height / 2f - 4f;
		String selected = Rogue.held(mc.player);
		long now = mc.level.getGameTime();

		hovered = -1;
		if (n > 0 && Math.hypot(mouseX - cx, mouseY - cy) > DEAD_ZONE && Math.hypot(mouseX - cx, mouseY - cy) < outer + 30) {
			double ang = Math.atan2(mouseY - cy, mouseX - cx);
			double norm = (ang + Math.PI / 2 + Math.PI / n + Math.PI * 2) % (Math.PI * 2);
			hovered = (int) (norm / (Math.PI * 2) * n) % n;
		}
		if (forceHover >= 0 && forceHover < n) {
			hovered = forceHover;
		}
		double seg = n == 0 ? Math.PI * 2 : Math.PI * 2 / n;
		float disc = inner - 6f;
		VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
		Matrix4f m = g.pose().last().pose();
		PowerWheelScreen.sector(vc, m, cx, cy, disc - 1f, outer + 3f, 0, Math.PI * 2, TRACK);
		PowerWheelScreen.sector(vc, m, cx, cy, outer + 2f, outer + 3f, 0, Math.PI * 2, offer ? GOLD : GREEN_DIM);
		for (int j = 0; j < n; j++) {
			Seg s = segs.get(j);
			boolean hov = j == hovered;
			double mid = -Math.PI / 2 + j * seg, e0 = mid - seg / 2, e1 = mid + seg / 2;
			float r0 = inner + (hov ? 3f : 0f), r1 = outer + (hov ? 6f : 0f);
			int colour = 0xFF000000 | RogueSteal.colour(s.id);
			int fill = hov ? (s.psyche && hasShiftDown() && !s.offer ? 0xF85A2020 : 0xF8304A22) : j % 2 == 0 ? SEG_FILL : SEG_FILL_ALT;
			int edge = s.id.equals(selected) && !offer ? GREEN : hov ? 0xFFFFFFFF : s.psyche ? GOLD & 0x99FFFFFF | 0x99000000 : GREEN_DIM;
			PowerWheelScreen.band(vc, m, cx, cy, r0, r1, e0, e1, 2f, fill);
			PowerWheelScreen.band(vc, m, cx, cy, r1 - 3f, r1, e0, e1, 2f, colour);
			PowerWheelScreen.band(vc, m, cx, cy, r0, r0 + 1f, e0, e1, 2f, edge);
			PowerWheelScreen.side(vc, m, cx, cy, r0, r1, e0, 2f, 1f, edge);
			PowerWheelScreen.side(vc, m, cx, cy, r0, r1, e1, 2f, -1f, edge);
		}
		PowerWheelScreen.sector(vc, m, cx, cy, 0f, disc, 0, Math.PI * 2, CENTRE_FILL);
		PowerWheelScreen.sector(vc, m, cx, cy, disc - 2f, disc, 0, Math.PI * 2, offer ? GOLD : GREEN_DIM);
		g.flush();

		for (int j = 0; j < n; j++) {
			Seg s = segs.get(j);
			double mid = -Math.PI / 2 + j * seg;
			float r = (inner + outer) / 2f + (j == hovered ? 4f : 0f);
			float fx = cx + (float) Math.cos(mid) * r, fy = cy + (float) Math.sin(mid) * r;
			float maxW = (float) Math.min(r * seg - 8f, outer - inner + 10f);
			Component name = RogueSteal.name(s.id);
			drawFit(g, name, fx, fy - 6f, maxW, s.id.equals(selected) && !offer ? 0xFFDFFFC8 : 0xFFE8E8E8, true);
			Component sub = s.offer ? Component.translatable("screen.projecthero.rogue.wheel.keep")
					: s.psyche ? Component.translatable("screen.projecthero.rogue.wheel.psyche")
					: Component.literal(time(s.until - now));
			drawFit(g, sub, fx, fy + 5f, maxW, s.psyche ? GOLD : TEXT_DIM, false);
		}
		// the centre
		Component title;
		Component line;
		if (hovered >= 0 && hovered < n) {
			Seg s = segs.get(hovered);
			title = RogueSteal.name(s.id);
			line = s.from.isEmpty() ? Component.empty() : Component.translatable("screen.projecthero.rogue.wheel.from", s.from);
		} else {
			title = Component.translatable(offer ? "screen.projecthero.rogue.wheel.choose" : "screen.projecthero.rogue.wheel");
			line = n == 0 ? Component.translatable("screen.projecthero.rogue.wheel.empty")
					: Component.translatable("screen.projecthero.rogue.wheel.psyches", Rogue.psycheCount(mc.player), RogueConfig.PSYCHE_SLOTS);
		}
		drawFit(g, title, cx, cy - 9f, disc * 2f - 12f, offer ? GOLD : GREEN, true);
		drawFit(g, line, cx, cy + 3f, disc * 2f - 10f, TEXT_DIM, false);

		memories(g, mc, cx + outer + 24f, now);

		Component hint = Component.translatable(offer ? "screen.projecthero.rogue.wheel.hint_keep" : "screen.projecthero.rogue.wheel.hint");
		String h = this.font.plainSubstrByWidth(hint.getString(), this.width - 16);
		int hy = Math.min(this.height - 12, Math.round(cy + outer + 16));
		g.drawString(this.font, h, Math.round(cx - this.font.width(h) / 2f), hy, TEXT_DIM, false);
	}

	/** The memories she took, newest first, wrapped beside the wheel (below it on a narrow screen). */
	private void memories(GuiGraphics g, Minecraft mc, float left, long now) {
		RogueState s = Rogue.peek(mc.player);
		if (s == null || s.memories.isEmpty()) {
			return;
		}
		int x = Math.round(left), width = this.width - x - 10;
		int y = this.height / 2 - 70;
		if (width < 110) {
			return;
		}
		g.drawString(this.font, Component.translatable("screen.projecthero.rogue.wheel.memories"), x, y, 0xFFD8A0FF, true);
		y += 12;
		for (RogueState.Memory mem : s.memories) {
			Component text = mem.text().copy().append(RogueMemories.ago(now - mem.at()));
			for (FormattedCharSequence l : this.font.split(text, width)) {
				if (y > this.height - 30) {
					return;
				}
				g.drawString(this.font, l, x, y, 0xFFCFC8D8, false);
				y += 10;
			}
			y += 3;
		}
	}

	private void drawFit(GuiGraphics g, Component text, float x, float y, float maxW, int colour, boolean shadow) {
		float fit = Math.min(1f, maxW / Math.max(1, this.font.width(text)));
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(fit, fit, 1f);
		g.drawString(this.font, text, Math.round(-this.font.width(text) / 2f), 0, colour, shadow);
		g.pose().popPose();
	}

	static String time(long ticks) {
		int secs = (int) Math.max(0, (ticks + 19) / 20);
		return secs / 60 + ":" + String.format("%02d", secs % 60);
	}

	static float clamp(float v) {
		return Mth.clamp(v, 0f, 1f);
	}
}
