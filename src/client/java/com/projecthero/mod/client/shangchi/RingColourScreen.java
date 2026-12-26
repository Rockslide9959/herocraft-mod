package com.projecthero.mod.client.shangchi;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.shangchi.RingColour;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.network.ShangActionPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * v0.18.11 Shang-Chi's N (user: "change the colour of your rings in an N menu"): one colour for the ten rings, twelve ready-made ones or his
 * own. He stands on the left in what is picked (drag turns him), beside him a ring at rest and one in use. Nothing is sent until Keep.
 * Laid out for the smallest GUI (320 x 240).
 */
public final class RingColourScreen extends Screen {
	private static final String KEY = "screen.projecthero.shang_chi.colour";
	private static final int TEXT = 0xFFF2F0EC, MUTED = 0xFFA9A8A6, PAD = 8, GAP = 3;
	private int left, top, w, h, viewW, colX, colW, ringsY, ringsH, headY, wordsY;
	private float yaw = 205;
	private boolean turning, typing;
	private float hue, sat, val;
	private boolean read;
	private EditBox hex;

	public RingColourScreen() {
		super(Component.translatable(KEY));
	}

	/** N is his while his keys are. */
	public static boolean ownsN(LocalPlayer p) {
		return ShangWheelClient.ownsKeys(p);
	}

	private int colour() {
		return RingColour.sane(RingColour.rgb(hue, sat, val));
	}

	/** Also for the film harness. */
	public void pick(int rgb) {
		float[] c = RingColour.hsv(RingColour.sane(rgb));
		if (c[1] > 0.01f) {
			hue = c[0];
		}
		sat = c[1];
		val = c[2];
		changed();
	}

	private void changed() {
		RingInk.preview = colour();
		if (hex != null && !typing) {
			hex.setValue(String.format("%06X", colour()));
		}
	}

	@Override
	protected void init() {
		if (!read) {
			read = true;
			pick(RingColour.of(Minecraft.getInstance().player));
		}
		w = Math.min(width - 8, 400);
		h = Math.min(height - 8, 240);
		left = (width - w) / 2;
		top = (height - h) / 2;
		viewW = Math.min(130, w * 34 / 100);
		colX = left + PAD + viewW + PAD;
		colW = left + w - PAD - colX;
		int y = top + PAD + 13, foot = top + h - PAD - 18;
		int cell = Math.min(22, (colW - 5 * GAP) / 6), ch = Math.min(18, Math.max(13, (foot - y) / 12));
		headY = top + PAD;
		int bars = 3 * 14, words = 12, room = foot - y - (2 * ch + GAP + 6) - bars - 6 - words;
		ringsY = y;
		ringsH = Mth.clamp(room, 30, 78);
		y += ringsH + 2;
		wordsY = y;
		y += words;
		int gw = (colW - 5 * GAP) / 6;
		for (int i = 0; i < RingColour.PRESETS.length; i++) {
			addRenderableWidget(new Swatch(colX + i % 6 * (gw + GAP), y + i / 6 * (ch + GAP), Math.max(cell, gw), ch, i));
		}
		y += 2 * ch + GAP + 6;
		for (int i = 0; i < 3; i++) {
			addRenderableWidget(new Bar(colX, y + i * 14, colW, 12, i));
		}
		int bw = Math.min(64, (colW - 58 - 2 * GAP) / 2);
		hex = new EditBox(font, colX, foot, 54, 18, Component.translatable(KEY + ".hex"));
		hex.setMaxLength(7);
		hex.setValue(String.format("%06X", colour()));
		hex.setFilter(s -> s.matches("#?[0-9a-fA-F]{0,6}"));
		hex.setResponder(s -> {
			String c = s.startsWith("#") ? s.substring(1) : s;
			if (hex.isFocused() && c.length() == 6) {
				typing = true;
				pick(Integer.parseInt(c, 16));
				typing = false;
			}
		});
		hex.setTooltip(Tooltip.create(Component.translatable(KEY + ".hex")));
		addRenderableWidget(hex);
		addRenderableWidget(Button.builder(Component.translatable(KEY + ".keep"), b -> keep()).bounds(colX + colW - 2 * bw - GAP, foot, bw, 18).build());
		addRenderableWidget(Button.builder(Component.translatable(KEY + ".cancel"), b -> onClose()).bounds(colX + colW - bw, foot, bw, 18).build());
	}

	private void keep() {
		if (colour() != RingColour.of(Minecraft.getInstance().player)) {
			ClientPlayNetworking.send(new ShangActionPayload(ShangActionPayload.COLOUR | colour()));
		}
		onClose();
	}

	@Override
	public void tick() {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null || !p.isAlive() || !ShangChi.hasRings(p)) {
			onClose();
		}
	}

	@Override
	public void removed() {
		RingInk.preview = -1;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.renderBackground(g, mouseX, mouseY, partial);
		RingInk ink = RingInk.of(colour());
		g.fill(left - 1, top - 1, left + w + 1, top + h + 1, ink.solid(-0.55f));
		g.fillGradient(left, top, left + w, top + h, 0xF2141416, 0xF20A0A0B);
		g.fill(left + PAD, top + PAD, left + PAD + viewW, top + h - PAD, ink.solid(-0.7f));
		g.fillGradient(left + PAD + 1, top + PAD + 1, left + PAD + viewW - 1, top + h - PAD - 1, 0xFF3A3C42, 0xFF1A1B1E);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		RingInk ink = RingInk.of(colour());
		g.drawString(font, getTitle(), colX, headY + 1, ink.solid(0.35f), false);
		Component name = Component.translatable(KEY + "." + name());
		g.drawString(font, name, colX + colW - font.width(name), headY + 1, TEXT, false);
		// a ring at rest and one in use
		int half = (colW - GAP) / 2;
		for (int i = 0; i < 2; i++) {
			int x = colX + i * (half + GAP);
			g.fillGradient(x, ringsY, x + half, ringsY + ringsH, 0xFF26272B, 0xFF121214);
			ring(g, ink, x + half / 2f, ringsY + (ringsH - 9) / 2f, Math.min(half * 0.36f, (ringsH - 12) * 0.62f), i);
			g.drawCenteredString(font, Component.translatable(KEY + (i == 0 ? ".rest" : ".active")), x + half / 2, ringsY + ringsH - 9, i == 0 ? MUTED : ink.solid(0.5f));
		}
		String how = Component.translatable(KEY + (ink.cool ? ".cool" : ".warm")).getString();
		g.drawString(font, font.plainSubstrByWidth(how, colW), colX, wordsY + 1, MUTED, false);
		int hy = top + h - PAD - 3;
		var hint = font.split(Component.translatable(KEY + ".drag"), viewW - 6);
		hy -= hint.size() * 9;
		him(g, hy - 7);
		for (FormattedCharSequence line : hint) {
			g.drawCenteredString(font, line, left + PAD + viewW / 2, hy, MUTED);
			hy += 9;
		}
	}

	private String name() {
		for (int i = 0; i < RingColour.COLOURS.length; i++) {
			if (near(RingColour.COLOURS[i], colour())) {
				return RingColour.PRESETS[i];
			}
		}
		return "own";
	}

	/** (The bars round a colour by a step or two.) */
	private static boolean near(int a, int b) {
		return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255)) <= 6;
	}

	private void ring(GuiGraphics g, RingInk ink, float x, float y, float size, int hot) {
		float time = (net.minecraft.Util.getMillis() % 1000000L) / 50f;
		PoseStack pose = g.pose();
		g.flush();
		pose.pushPose();
		pose.translate(x, y, 120);
		pose.scale(size, -size, size);
		pose.mulPose(new Quaternionf().rotateX(0.62f).rotateZ(0.16f).rotateY(time * (hot == 1 ? 0.05f : 0.012f)));
		Lighting.setupForEntityInInventory();
		RingMesh.draw(pose.last(), g.bufferSource(), LightTexture.FULL_BRIGHT, ink, 1, 1, 0.13f, 0.24f, 0, hot, 3 + hot, time, 0, false);
		g.flush();
		if (hot == 1) { // its energy, seen straight on
			RingFire.menu(g.bufferSource(), pose.last().pose(), ink, time);
			g.flush();
		}
		Lighting.setupFor3DItems();
		pose.popPose();
	}

	private void him(GuiGraphics g, int floor) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) {
			return;
		}
		float bodyRot = p.yBodyRot, bodyRotO = p.yBodyRotO, yRot = p.getYRot(), yRotO = p.yRotO, xRot = p.getXRot(), xRotO = p.xRotO, head = p.yHeadRot, headO = p.yHeadRotO;
		p.yBodyRot = p.yBodyRotO = p.yRotO = p.yHeadRot = p.yHeadRotO = yaw;
		p.setYRot(yaw);
		p.setXRot(0f);
		p.xRotO = 0f;
		Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI), cam = new Quaternionf().rotateX((float) Math.toRadians(-6));
		pose.mul(cam);
		float scale = Math.min((floor - top - PAD - 8) / 2.05f, (viewW - 6) / 1.25f);
		g.enableScissor(left + PAD + 1, top + PAD + 1, left + PAD + viewW - 1, top + h - PAD - 1);
		try {
			InventoryScreen.renderEntityInInventory(g, left + PAD + viewW / 2f, floor, scale / Math.max(0.1f, p.getScale()), new Vector3f(), pose, cam, p);
		} catch (RuntimeException ignored) {
			// a third-party renderer misbehaving must never take the screen down
		} finally {
			g.disableScissor();
			p.yBodyRot = bodyRot;
			p.yBodyRotO = bodyRotO;
			p.setYRot(yRot);
			p.yRotO = yRotO;
			p.setXRot(xRot);
			p.xRotO = xRotO;
			p.yHeadRot = head;
			p.yHeadRotO = headO;
		}
	}

	private boolean overHim(double x, double y) {
		return x >= left + PAD && x < left + PAD + viewW && y >= top + PAD && y < top + h - PAD;
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (button == 0 && overHim(x, y)) {
			turning = true;
			return true;
		}
		return super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		turning = false;
		return super.mouseReleased(x, y, button);
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		if (turning) {
			yaw -= (float) dx * 2.2f;
			return true;
		}
		return super.mouseDragged(x, y, button, dx, dy);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (!hex.isFocused() && ModKeyBindings.MAX_STEEL_TRANSFORM.matches(key, scan)) {
			onClose();
			return true;
		}
		return super.keyPressed(key, scan, modifiers);
	}

	/** One ready-made colour. */
	private final class Swatch extends AbstractWidget {
		private final int i;

		Swatch(int x, int y, int w, int h, int i) {
			super(x, y, w, h, Component.translatable(KEY + "." + RingColour.PRESETS[i]));
			this.i = i;
			setTooltip(Tooltip.create(getMessage()));
		}

		@Override
		public void onClick(double x, double y) {
			RingColourScreen.this.pick(RingColour.COLOURS[i]);
		}

		@Override
		public boolean keyPressed(int key, int scan, int modifiers) {
			if (isFocused() && net.minecraft.client.gui.navigation.CommonInputs.selected(key)) {
				playDownSound(Minecraft.getInstance().getSoundManager());
				RingColourScreen.this.pick(RingColour.COLOURS[i]);
				return true;
			}
			return false;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
			RingInk c = RingInk.of(RingColour.COLOURS[i]);
			boolean on = near(RingColour.COLOURS[i], colour());
			g.fill(getX(), getY(), getX() + width, getY() + height, on ? 0xFFF4F4F4 : isHoveredOrFocused() ? 0xFFB0B0B0 : 0xFF3A3A3E);
			g.fillGradient(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, c.solid(0.1f), c.solid(-0.35f));
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput out) {
			defaultButtonNarrationText(out);
		}
	}

	/** Hue, strength or brightness: a bar to drag along (arrow keys too). */
	private final class Bar extends AbstractWidget {
		private final int what;

		Bar(int x, int y, int w, int h, int what) {
			super(x, y, w, h, Component.translatable(KEY + (what == 0 ? ".hue" : what == 1 ? ".sat" : ".val")));
			this.what = what;
		}

		private int from() {
			return getX() + Math.min(60, width / 3);
		}

		private float value() {
			return what == 0 ? hue / 360f : what == 1 ? sat : (val - 0.4f) / 0.6f;
		}

		private void set(float v) {
			v = Mth.clamp(v, 0, 1);
			if (what == 0) {
				hue = Math.min(359.9f, v * 360);
				if (sat < 0.05f) {
					sat = 0.8f; // (white has no hue to turn)
				}
			} else if (what == 1) {
				sat = v;
			} else {
				val = 0.4f + 0.6f * v;
			}
			changed();
		}

		@Override
		public void onClick(double x, double y) {
			set((float) ((x - from()) / (getX() + width - from())));
		}

		@Override
		protected void onDrag(double x, double y, double dx, double dy) {
			onClick(x, y);
		}

		@Override
		public boolean keyPressed(int key, int scan, int modifiers) {
			if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT || key == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT) {
				set(value() + (key == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT ? -1 : 1) / 60f);
				return true;
			}
			return false;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
			int x0 = from(), x1 = getX() + width;
			String label = font.plainSubstrByWidth(getMessage().getString(), x0 - getX() - 4);
			g.drawString(font, label, getX(), getY() + 2, isHoveredOrFocused() ? TEXT : MUTED, false);
			for (int x = x0; x < x1; x += 2) {
				float v = (x - x0) / (float) (x1 - x0);
				int c = what == 0 ? RingColour.rgb(v * 360, Math.max(0.35f, sat), 1) : what == 1 ? RingColour.rgb(hue, v, val) : RingColour.rgb(hue, sat, 0.4f + 0.6f * v);
				g.fill(x, getY() + 2, Math.min(x1, x + 2), getY() + height - 2, 0xFF000000 | c);
			}
			int k = x0 + Math.round(value() * (x1 - x0 - 1));
			g.fill(k - 2, getY(), k + 3, getY() + height, 0xFF000000);
			g.fill(k - 1, getY() + 1, k + 2, getY() + height - 1, 0xFFFFFFFF);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput out) {
			defaultButtonNarrationText(out);
		}
	}
}
