package com.projecthero.mod.client.luffy;

import org.joml.Matrix4f;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.gui.PowerWheelScreen;
import com.projecthero.mod.luffy.Luffy;
import com.projecthero.mod.luffy.LuffyConfig;
import com.projecthero.mod.luffy.LuffyGear;
import com.projecthero.mod.luffy.data.LuffyState;
import com.projecthero.mod.luffy.network.LuffyActionPayload;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * v0.18.7 Luffy's Gear wheel (hold H), the Saiyan form wheel's pattern: all seven Gears round a ring in their colours; a locked one is
 * dark with its unlock progress in the middle. Point and let go of H (or click). Base sits at the top. The server re-checks. Doesn't
 * pause.
 */
public final class LuffyGearWheelScreen extends Screen {
	private static final int DIM_TOP = 0x88000000, DIM_BOTTOM = 0xC0000000;
	private static final int TRACK = 0xD0080604, CENTRE = 0xF00A0806, GOLD = 0xFFFFD84A;
	private static final int DEAD_ZONE = 22;
	private int hovered = -1;
	private int ticksOpen;
	private boolean held, picked;
	/** Harness only: stay open, hover this slice. */
	public static volatile boolean stayOpen;
	public static volatile int forceHover = -1;

	public LuffyGearWheelScreen() {
		super(Component.translatable("screen.projecthero.luffy.gear_wheel"));
	}

	@Override
	public void tick() {
		ticksOpen++;
		Minecraft mc = Minecraft.getInstance();
		InputConstants.Key key = KeyBindingHelper.getBoundKeyOf(ModKeyBindings.POWER_SELECT);
		if (!stayOpen && key.getType() == InputConstants.Type.KEYSYM) {
			if (InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue())) {
				held = true;
			} else if (held || ticksOpen > 2) {
				pickAndClose();
			}
		}
		if (mc.player == null || !Luffy.hasPower(mc.player) || !mc.player.isAlive()) {
			onClose();
		}
	}

	@Override
	public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
		if (!stayOpen && ModKeyBindings.POWER_SELECT.matches(keyCode, scanCode)) {
			pickAndClose();
			return true;
		}
		return super.keyReleased(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		pickAndClose();
		return true;
	}

	private void pickAndClose() {
		if (picked) {
			return;
		}
		picked = true;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && hovered >= 0) {
			LuffyGear g = LuffyGear.values()[hovered];
			if (g != Luffy.gear(mc.player)) {
				LuffyClient.send(LuffyActionPayload.Action.PICK_GEAR, g.ordinal());
			}
		}
		onClose();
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
		if (mc.player == null) {
			return;
		}
		LuffyGear[] gears = LuffyGear.values();
		LuffyGear cur = Luffy.gear(mc.player);
		int n = gears.length;
		float outer = Math.max(64f, Math.min(120f, Math.min(this.width * 0.36f, (this.height - 60) / 2f)));
		float inner = outer * 0.56f;
		float cx = this.width / 2f;
		float cy = this.height / 2f - 10f;
		double seg = Math.PI * 2 / n;
		hovered = -1;
		if (Math.hypot(mouseX - cx, mouseY - cy) > DEAD_ZONE) {
			double norm = (Math.atan2(mouseY - cy, mouseX - cx) + Math.PI / 2 + Math.PI / n + Math.PI * 2) % (Math.PI * 2);
			hovered = (int) (norm / (Math.PI * 2) * n) % n;
		}
		if (forceHover >= 0 && forceHover < n) {
			hovered = forceHover;
		}
		VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
		Matrix4f m = g.pose().last().pose();
		PowerWheelScreen.sector(vc, m, cx, cy, inner - 6f, outer + 3f, 0, Math.PI * 2, TRACK);
		for (int j = 0; j < n; j++) {
			LuffyGear gear = gears[j];
			boolean open = Luffy.unlocked(mc.player, gear);
			boolean no = gear != cur && Luffy.refusal(mc.player, gear) != null;
			double mid = -Math.PI / 2 + j * seg, e0 = mid - seg / 2, e1 = mid + seg / 2;
			boolean hov = j == hovered;
			float r1 = outer + (hov ? 6f : 0f);
			int col = 0xFF000000 | gear.colour;
			int fill = !open ? 0xF0201C1A : lerp(0xF0181410, col, no ? 0.18f : hov ? 0.6f : 0.38f) | 0xF0000000;
			PowerWheelScreen.band(vc, m, cx, cy, inner, r1, e0, e1, 1.6f, fill);
			PowerWheelScreen.band(vc, m, cx, cy, r1 - 1.5f, r1, e0, e1, 1.6f, gear == cur ? GOLD : hov ? 0xFFFFFFFF : lerp(0xFF2A241C, col, 0.5f));
		}
		PowerWheelScreen.sector(vc, m, cx, cy, 0f, inner - 6f, 0, Math.PI * 2, CENTRE);
		g.flush();
		for (int j = 0; j < n; j++) {
			LuffyGear gear = gears[j];
			double mid = -Math.PI / 2 + j * seg;
			float r = (inner + outer) / 2f + (j == hovered ? 3f : 0f);
			int x = (int) (cx + Math.cos(mid) * r), y = (int) (cy + Math.sin(mid) * r);
			boolean open = Luffy.unlocked(mc.player, gear);
			String label = Component.translatable(gear.nameKey() + ".short").getString();
			int w = this.font.width(label);
			g.drawString(this.font, label, x - w / 2, y - 4, open ? 0xFFFFFFFF : 0xFF6A6058, true);
		}
		// the middle: the hovered (or current) Gear
		LuffyGear show = hovered >= 0 ? gears[hovered] : cur;
		int y = (int) cy - 28;
		int maxW = (int) (inner * 1.7f);
		Component name = Component.translatable(show.nameKey());
		g.drawCenteredString(this.font, name, (int) cx, y, 0xFF000000 | show.colour);
		y += 12;
		String why = show == cur ? null : Luffy.refusal(mc.player, show);
		Component body = why != null && Luffy.unlocked(mc.player, show) ? Component.translatable(why, name) : !Luffy.unlocked(mc.player, show)
				? progress(mc.player, show) : Component.translatable(show.descKey());
		for (FormattedCharSequence line : this.font.split(body, maxW)) {
			g.drawCenteredString(this.font, line, (int) cx, y, why != null || !Luffy.unlocked(mc.player, show) ? 0xFFE08070 : 0xFFD0C8B8);
			y += 10;
			if (y > cy + inner - 16) {
				break;
			}
		}
		g.drawCenteredString(this.font, Component.translatable("screen.projecthero.luffy.gear_wheel.hint"), (int) cx, (int) (cy + outer + 14), 0xFFB8AC90);
	}

	/** How far the next unlock is. */
	static Component progress(net.minecraft.world.entity.player.Player p, LuffyGear g) {
		LuffyState s = Luffy.peek(p);
		if (s == null) {
			return Component.empty();
		}
		return switch (g) {
			case GEAR3 -> Component.translatable("screen.projecthero.luffy.progress.gear3", Math.min(s.gear2Uses, LuffyConfig.GEAR3_USES), LuffyConfig.GEAR3_USES);
			case BOUNDMAN, SNAKEMAN, TANKMAN -> s.gear3 ? Component.translatable("screen.projecthero.luffy.progress.gear4", Math.min(s.gear3Uses, LuffyConfig.GEAR4_USES), LuffyConfig.GEAR4_USES)
					: Component.translatable("screen.projecthero.luffy.progress.need_gear3");
			case GEAR5 -> s.gear4 ? Component.translatable("screen.projecthero.luffy.progress.gear5") : Component.translatable("screen.projecthero.luffy.progress.need_gear4");
			default -> Component.empty();
		};
	}

	private static int lerp(int a, int b, float t) {
		int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
		int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
		return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
	}
}
