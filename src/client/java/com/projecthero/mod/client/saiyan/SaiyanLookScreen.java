package com.projecthero.mod.client.saiyan;

import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.saiyan.Saiyan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.3 (user: "with Saiyan pressing N opens a menu to choose whether you want the saiyan hair to be on or off and also if u want
 * the saiyan tail to wrap around your waist, please do this well"): the Saiyan Look menu. Two choices, each a sliding two-way switch:
 * <b>Saiyan Hair</b> On / Off and <b>Tail</b> Loose / Wrapped (round the waist). A click (or 1 / 2) takes effect at once: the server
 * saves it for good and syncs it to every client, and until that echo arrives the local player is drawn with the new choice
 * ({@link #hairOff} / {@link #tailWrapped}), so the preview and the world never lag. The left well is a live 3D preview of the player
 * that turns slowly (drag it to turn it yourself), so the tail at the back can be seen. Saiyan gold on the form wheel's dark panel;
 * every line of prose is word-wrapped to its column (the TooltipWrap rule). N, Esc or Done closes it. Doesn't pause.
 */
public final class SaiyanLookScreen extends Screen {
	private static final int GOLD = 0xFFFFD84A, GOLD_DIM = 0xFF7A6220, TEXT = 0xFFF4ECD8, TEXT_DIM = 0xFFB8AC90, WARN = 0xFFFFA866;
	private static final int PANEL_TOP = 0xF4141009, PANEL_BOTTOM = 0xF4080604, EDGE = 0xFF4A3C1E, WELL = 0x50000000;
	private static final int TRACK = 0xFF0C0A07, TRACK_EDGE = 0xFF3A3020, KNOB_TOP = 0xFFFFE27A, KNOB_BOTTOM = 0xFFD9A62A;
	private static final int SWITCH_H = 18;
	/** A choice the server hasn't echoed yet is drawn for at most this long (ms). */
	private static final long PENDING_MS = 3000L;
	/** The N press that opened the menu can repeat while still held: ignored for this long (ms). */
	private static final long OPEN_GRACE_MS = 300L;

	/** The local player's choices not yet echoed by the server (null = none), and when each was made. */
	private static Boolean pendingHair, pendingTail;
	private static long pendingHairAt, pendingTailAt;

	private int panelW, panelH, left, top, wellW, rightX, rightW;
	private int hairY, tailY, footerY, wellBottom;
	/** Most description lines shown under a switch. */
	private static final int DESC_LINES = 4;
	private List<FormattedCharSequence> hairDesc = List.of(), tailDesc = List.of(), footer = List.of();
	private final float[] knob = { -1f, -1f };
	private final float[] hover = new float[4];
	private float spin = 20f;
	private boolean dragging;
	private double dragLastX;
	private long lastFrame, openedAt;

	public SaiyanLookScreen() {
		super(Component.translatable("screen.projecthero.saiyan_look"));
	}

	// ------------------------------------------------------------------ what the renderers read

	/** Hair off for {@code p}: the server's choice, or the local player's own unechoed one. */
	public static boolean hairOff(Player p) {
		boolean server = Saiyan.hairOff(p);
		if (pendingHair != null && isLocal(p)) {
			if (pendingHair == server || net.minecraft.Util.getMillis() - pendingHairAt > PENDING_MS) {
				pendingHair = null;
			} else {
				return pendingHair;
			}
		}
		return server;
	}

	/** The tail coiled round the waist for {@code p} (the server's choice, or the local player's unechoed one). */
	public static boolean tailWrapped(Player p) {
		boolean server = Saiyan.tailWrapped(p);
		if (pendingTail != null && isLocal(p)) {
			if (pendingTail == server || net.minecraft.Util.getMillis() - pendingTailAt > PENDING_MS) {
				pendingTail = null;
			} else {
				return pendingTail;
			}
		}
		return server;
	}

	private static boolean isLocal(Player p) {
		LocalPlayer me = Minecraft.getInstance().player;
		return me != null && p.getUUID().equals(me.getUUID());
	}

	/** On disconnect. */
	public static void reset() {
		pendingHair = null;
		pendingTail = null;
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void init() {
		openedAt = net.minecraft.Util.getMillis();
		panelW = Math.min(this.width - 16, 330);
		panelH = Math.min(this.height - 36, 214);
		left = (this.width - panelW) / 2;
		top = Math.max(6, (this.height - 30 - panelH) / 2);
		wellW = Mth.clamp(panelW / 3, 76, 112);
		rightX = left + 10 + wellW + 12;
		rightW = left + panelW - 12 - rightX;
		hairDesc = this.font.split(Component.translatable("screen.projecthero.saiyan_look.hair.desc"), rightW);
		tailDesc = this.font.split(Component.translatable("screen.projecthero.saiyan_look.tail.desc"), rightW);
		footer = this.font.split(Component.translatable("screen.projecthero.saiyan_look.footer"), panelW - 20);
		footerY = top + panelH - 7 - 10 * Math.min(2, footer.size());
		wellBottom = footerY - 7;
		hairY = top + 28;
		tailY = hairY + 12 + SWITCH_H + 4 + Math.min(DESC_LINES, hairDesc.size()) * 10 + 8;
		int bw = Math.min(120, panelW - 20);
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(this.width / 2 - bw / 2, Math.min(this.height - 24, top + panelH + 6), bw, 20).build());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------------ the two choices

	private static boolean currentHairOff() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null && hairOff(p);
	}

	private static boolean currentWrapped() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null && tailWrapped(p);
	}

	/** Switch {@code which} (0 = hair, 1 = tail) to its {@code second} side (Off / Wrapped) or its first (On / Loose). */
	private void choose(int which, boolean second) {
		boolean hairOff = currentHairOff(), wrapped = currentWrapped();
		if (which == 0) {
			if (hairOff == second) {
				return;
			}
			hairOff = second;
			pendingHair = second;
			pendingHairAt = net.minecraft.Util.getMillis();
		} else {
			if (wrapped == second) {
				return;
			}
			wrapped = second;
			pendingTail = second;
			pendingTailAt = net.minecraft.Util.getMillis();
		}
		SaiyanClient.sendLook(hairOff, wrapped);
		Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
				net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, second ? 1.1f : 0.95f));
	}

	/** {0 = hair, 1 = tail, side 0/1} under the mouse, or null. */
	private int[] switchAt(double mx, double my) {
		for (int which = 0; which < 2; which++) {
			int y = (which == 0 ? hairY : tailY) + 12;
			if (my >= y && my < y + SWITCH_H && mx >= rightX && mx < rightX + rightW) {
				return new int[] { which, mx >= rightX + rightW / 2.0 ? 1 : 0 };
			}
		}
		return null;
	}

	private boolean inWell(double mx, double my) {
		return mx >= left + 10 && mx < left + 10 + wellW && my >= top + 24 && my < wellBottom;
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0) {
			int[] hit = switchAt(mx, my);
			if (hit != null) {
				// clicking the side already chosen flips it too, so the switch also works as a toggle
				boolean now = hit[0] == 0 ? currentHairOff() : currentWrapped();
				choose(hit[0], (hit[1] == 1) == now ? !now : hit[1] == 1);
				return true;
			}
			if (inWell(mx, my)) {
				dragging = true;
				dragLastX = mx;
				return true;
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (dragging) {
			spin += (float) (mx - dragLastX) * 2.2f;
			dragLastX = mx;
			return true;
		}
		return super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		dragging = false;
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (ModKeyBindings.MAX_STEEL_TRANSFORM.matches(key, scan)) {
			if (net.minecraft.Util.getMillis() - openedAt > OPEN_GRACE_MS) {
				onClose();
			}
			return true;
		}
		if (key == GLFW.GLFW_KEY_1 || key == GLFW.GLFW_KEY_KP_1) {
			choose(0, !currentHairOff());
			return true;
		}
		if (key == GLFW.GLFW_KEY_2 || key == GLFW.GLFW_KEY_KP_2) {
			choose(1, !currentWrapped());
			return true;
		}
		return super.keyPressed(key, scan, modifiers);
	}

	// ------------------------------------------------------------------ drawing

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		g.fillGradient(0, 0, this.width, this.height, 0x70000000, 0xB0000000);
		g.fill(left - 1, top - 1, left + panelW + 1, top + panelH + 1, EDGE);
		g.fillGradient(left, top, left + panelW, top + panelH, PANEL_TOP, PANEL_BOTTOM);
		g.fill(left + 2, top + 2, left + panelW - 2, top + 3, 0x26FFE9A0);
		g.fill(left + 10, top + 19, left + panelW - 10, top + 20, GOLD_DIM);
		// the preview well, with a soft gold floor glow
		int wx0 = left + 10, wy0 = top + 24, wx1 = left + 10 + wellW, wy1 = wellBottom;
		g.fill(wx0, wy0, wx1, wy1, WELL);
		g.fillGradient(wx0, wy1 - 18, wx1, wy1, 0x00FFD84A, 0x22FFD84A);
		g.fill(wx0, wy1, wx1, wy1 + 1, GOLD_DIM);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		long now = net.minecraft.Util.getMillis();
		float dt = lastFrame == 0L ? 0f : Mth.clamp((now - lastFrame) / 1000f, 0f, 0.1f);
		lastFrame = now;
		if (!dragging) {
			spin += dt * 24f; // a slow turn, so the back (and the tail's root) comes round
		}
		g.drawCenteredString(this.font, this.title, left + panelW / 2, top + 6, GOLD);
		drawPreview(g);

		LocalPlayer p = Minecraft.getInstance().player;
		int[] hit = switchAt(mouseX, mouseY);
		drawChoice(g, 0, hairY, "hair", currentHairOff(), hairDesc, hit, dt);
		drawChoice(g, 1, tailY, "tail", currentWrapped(), tailDesc, hit, dt);
		// a note under the tail choice when it can't show the choice right now
		String note = null;
		if (p != null && !Saiyan.hasTail(p)) {
			note = "screen.projecthero.saiyan_look.tail.lost";
		} else if (p != null && SaiyanFx.form(p).ape()) {
			note = "screen.projecthero.saiyan_look.tail.ape";
		}
		int ny = tailY + 12 + SWITCH_H + 4 + Math.min(DESC_LINES, tailDesc.size()) * 10 + 2;
		if (note != null) {
			for (FormattedCharSequence line : this.font.split(Component.translatable(note), rightW)) {
				if (ny + 9 > wellBottom) {
					break;
				}
				g.drawString(this.font, line, rightX, ny, WARN, false);
				ny += 10;
			}
		}
		// the key line along the bottom of the panel
		int fy = footerY;
		g.fill(left + 10, fy - 4, left + panelW - 10, fy - 3, 0x40FFD84A);
		for (int i = 0; i < Math.min(2, footer.size()); i++) {
			FormattedCharSequence line = footer.get(i);
			g.drawString(this.font, line, left + (panelW - this.font.width(line)) / 2, fy + i * 10, TEXT_DIM, false);
		}
	}

	/** One labelled two-way switch with its key chip and wrapped description. */
	private void drawChoice(GuiGraphics g, int which, int y, String id, boolean second, List<FormattedCharSequence> desc, int[] hit, float dt) {
		// the label, and its key chip on the right
		g.drawString(this.font, Component.translatable("screen.projecthero.saiyan_look." + id), rightX, y, GOLD, false);
		String keyLabel = Integer.toString(which + 1);
		int kx = rightX + rightW - 11;
		g.fill(kx - 1, y - 2, kx + 11, y + 9, GOLD_DIM);
		g.fill(kx, y - 1, kx + 10, y + 8, 0xFF1A150D);
		g.drawString(this.font, keyLabel, kx + 5 - this.font.width(keyLabel) / 2, y, TEXT, false);

		int sy = y + 12, half = rightW / 2;
		// the track
		g.fill(rightX - 1, sy - 1, rightX + rightW + 1, sy + SWITCH_H + 1, TRACK_EDGE);
		g.fill(rightX, sy, rightX + rightW, sy + SWITCH_H, TRACK);
		// hover glow on either side
		for (int side = 0; side < 2; side++) {
			int h = which * 2 + side;
			boolean on = hit != null && hit[0] == which && hit[1] == side;
			hover[h] += ((on ? 1f : 0f) - hover[h]) * Math.min(1f, dt * 14f);
			if (hover[h] > 0.02f) {
				int a = Math.round(hover[h] * 0x30);
				g.fill(rightX + side * half, sy, rightX + (side == 0 ? half : rightW), sy + SWITCH_H, a << 24 | 0xFFE9A0);
			}
		}
		// the gold knob slides to the chosen side
		float target = second ? 1f : 0f;
		if (knob[which] < 0f) {
			knob[which] = target;
		}
		knob[which] += (target - knob[which]) * Math.min(1f, dt * 16f);
		int kx0 = rightX + 1 + Math.round(knob[which] * (rightW - half));
		int kw = half - 1;
		g.fillGradient(kx0, sy + 1, kx0 + kw, sy + SWITCH_H - 1, KNOB_TOP, KNOB_BOTTOM);
		g.fill(kx0, sy + 1, kx0 + kw, sy + 2, 0x80FFFFFF);
		// the two side labels: dark on the knob, dim off it
		String[] sides = which == 0 ? new String[] { "on", "off" } : new String[] { "loose", "wrapped" };
		for (int side = 0; side < 2; side++) {
			Component label = Component.translatable("screen.projecthero.saiyan_look." + id + "." + sides[side]);
			int cx = rightX + side * half + (side == 0 ? half : rightW - half) / 2;
			boolean chosen = (side == 1) == second;
			String text = this.font.plainSubstrByWidth(label.getString(), half - 6);
			g.drawString(this.font, text, cx - this.font.width(text) / 2, sy + (SWITCH_H - 8) / 2, chosen ? 0xFF2A1E06 : TEXT_DIM, false);
		}
		// the description, wrapped to the column
		int dy = sy + SWITCH_H + 4;
		for (int i = 0; i < Math.min(DESC_LINES, desc.size()); i++) {
			g.drawString(this.font, desc.get(i), rightX, dy + i * 10, TEXT_DIM, false);
		}
	}

	private void drawPreview(GuiGraphics g) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) {
			return;
		}
		int x0 = left + 10, y0 = top + 24, x1 = left + 10 + wellW, y1 = wellBottom;
		g.enableScissor(x0, y0, x1, y1);
		float bodyO = p.yBodyRot, yRotO = p.getYRot(), xRotO = p.getXRot(), headO = p.yHeadRot, headOO = p.yHeadRotO;
		try {
			float yaw = 180f + spin;
			p.yBodyRot = yaw;
			p.setYRot(yaw);
			p.setXRot(0f);
			p.yHeadRot = yaw;
			p.yHeadRotO = yaw;
			float scaleMul = Math.max(0.5f, p.getScale());
			float size = (y1 - y0 - 14) / (2.75f * scaleMul) * scaleMul; // room for the tallest hair, and the hint under the feet
			Quaternionf pose = new Quaternionf().rotateZ(Mth.PI);
			Quaternionf camera = new Quaternionf().rotateX(-8f * Mth.DEG_TO_RAD);
			pose.mul(camera);
			Vector3f offset = new Vector3f(0f, p.getBbHeight() / 2f + 0.06f * scaleMul, 0f);
			InventoryScreen.renderEntityInInventory(g, (x0 + x1) / 2f, (y0 + y1 - 12) / 2f + size * 0.12f, size / scaleMul, offset, pose, camera, p);
		} finally {
			p.yBodyRot = bodyO;
			p.setYRot(yRotO);
			p.setXRot(xRotO);
			p.yHeadRot = headO;
			p.yHeadRotO = headOO;
			g.disableScissor();
		}
		String hint = this.font.plainSubstrByWidth(Component.translatable("screen.projecthero.saiyan_look.drag").getString(), wellW - 4);
		g.drawString(this.font, hint, x0 + (wellW - this.font.width(hint)) / 2, y1 - 11, 0xA0B8AC90, false);
	}
}
