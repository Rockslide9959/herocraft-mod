package com.projecthero.mod.client.saiyan;

import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;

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
 * the saiyan tail to wrap around your waist, please do this well"): the Saiyan Look menu. v0.18.5 (user: "make the ss4 red fur and
 * wastband and armband toggleable in the N menu"; the idle poses were removed again: "they look bad and i dont like it"): five choices, each a sliding two-way
 * switch on one row: <b>Saiyan Hair</b> On / Off, <b>Tail</b> Loose / Wrapped, <b>SSJ4 Fur</b>, <b>SSJ4 Sash</b>, <b>SSJ4
 * Wristbands</b> On / Off. The row under the mouse (or the last one changed) has its description wrapped in the
 * box below the switches (the TooltipWrap rule). A click (or 1-5) takes effect at once: the server saves it for good and syncs it to
 * every client ({@link Saiyan#lookBits}), and until that echo arrives the local player is drawn with the new choice, so the preview
 * and the world never lag. The left well is a live 3D preview of the player that turns slowly (drag it to turn it yourself). Saiyan
 * gold on the form wheel's dark panel. N, Esc or Done closes it. Doesn't pause. v0.18.7: a <b>Hair Style</b> row (Goku / Vegeta): Vegeta's
 * upswept hair, one shape in every form, coloured by the form like the Goku hair ({@link Saiyan#LOOK_HAIR_VEGETA}).
 */
public final class SaiyanLookScreen extends Screen {
	private static final int GOLD = 0xFFFFD84A, GOLD_DIM = 0xFF7A6220, TEXT = 0xFFF4ECD8, TEXT_DIM = 0xFFB8AC90, WARN = 0xFFFFA866;
	private static final int PANEL_TOP = 0xF4141009, PANEL_BOTTOM = 0xF4080604, EDGE = 0xFF4A3C1E, WELL = 0x50000000;
	private static final int TRACK = 0xFF0C0A07, TRACK_EDGE = 0xFF3A3020, KNOB_TOP = 0xFFFFE27A, KNOB_BOTTOM = 0xFFD9A62A;
	private static final int SWITCH_H = 14, ROW_H = 21;
	/** A choice the server hasn't echoed yet is drawn for at most this long (ms). */
	private static final long PENDING_MS = 3000L;
	/** The N press that opened the menu can repeat while still held: ignored for this long (ms). */
	private static final long OPEN_GRACE_MS = 300L;

	/** One switch: its lang id, its look bit (set = the second side), and its two side label suffixes. */
	private record Choice(String id, int bit, String first, String second) {
	}

	private static final Choice[] CHOICES = { new Choice("hair", Saiyan.LOOK_HAIR_OFF, "on", "off"),
			new Choice("tail", Saiyan.LOOK_TAIL_WRAP, "loose", "wrapped"), new Choice("ssj4_fur", Saiyan.LOOK_FUR_OFF, "on", "off"),
			new Choice("ssj4_sash", Saiyan.LOOK_SASH_OFF, "on", "off"), new Choice("ssj4_bands", Saiyan.LOOK_BANDS_OFF, "on", "off"),
			new Choice("aura", Saiyan.LOOK_AURA_OFF, "on", "off"), // v0.18.7
			new Choice("hair_style", Saiyan.LOOK_HAIR_VEGETA, "goku", "vegeta") }; // v0.18.7: Vegeta's hair, every form

	/** The local player's look bits not yet echoed by the server: which bits are pending, their values, and when each was set. */
	private static int pendingMask, pendingBits;
	private static final long[] pendingAt = new long[CHOICES.length];

	private int panelW, panelH, left, top, wellW, rightX, rightW, switchW;
	private int rowsY, descY, footerY, wellBottom;
	private List<FormattedCharSequence> footer = List.of();
	private final float[] knob = new float[CHOICES.length];
	private final float[] hover = new float[CHOICES.length];
	/** The row whose description shows (hovered, else the last changed). */
	private int focus;
	private float spin = 20f;
	private boolean dragging;
	private double dragLastX;
	private long lastFrame, openedAt;

	public SaiyanLookScreen() {
		super(Component.translatable("screen.projecthero.saiyan_look"));
		java.util.Arrays.fill(knob, -1f);
	}

	// ------------------------------------------------------------------ what the renderers read

	/** The look bits for {@code p}: the server's, with the local player's own unechoed choices over them. */
	public static int lookBits(Player p) {
		int server = Saiyan.lookBits(p);
		if (pendingMask == 0 || !isLocal(p)) {
			return server;
		}
		long now = net.minecraft.Util.getMillis();
		for (int i = 0; i < CHOICES.length; i++) {
			int bit = CHOICES[i].bit;
			if ((pendingMask & bit) != 0 && ((server & bit) == (pendingBits & bit) || now - pendingAt[i] > PENDING_MS)) {
				pendingMask &= ~bit;
			}
		}
		return (server & ~pendingMask) | (pendingBits & pendingMask);
	}

	/** One look bit for {@code p} (see {@link #lookBits}). */
	public static boolean look(Player p, int bit) {
		return (lookBits(p) & bit) != 0;
	}

	/** v0.18.7: the body aura (form and Ki charge) shown for {@code p}. */
	public static boolean aura(Player p) {
		return !look(p, Saiyan.LOOK_AURA_OFF);
	}

	/** Hair off for {@code p}: the server's choice, or the local player's own unechoed one. */
	public static boolean hairOff(Player p) {
		return look(p, Saiyan.LOOK_HAIR_OFF);
	}

	/** The tail coiled round the waist for {@code p} (the server's choice, or the local player's unechoed one). */
	public static boolean tailWrapped(Player p) {
		return look(p, Saiyan.LOOK_TAIL_WRAP);
	}

	/** v0.18.5: Super Saiyan 4's red fur / waist sash / wristbands drawn for {@code p}. */
	public static boolean ssj4Fur(Player p) {
		return !look(p, Saiyan.LOOK_FUR_OFF);
	}

	public static boolean ssj4Sash(Player p) {
		return !look(p, Saiyan.LOOK_SASH_OFF);
	}

	public static boolean ssj4Bands(Player p) {
		return !look(p, Saiyan.LOOK_BANDS_OFF);
	}

	private static boolean isLocal(Player p) {
		LocalPlayer me = Minecraft.getInstance().player;
		return me != null && p.getUUID().equals(me.getUUID());
	}

	/** On disconnect. */
	public static void reset() {
		pendingMask = 0;
		pendingBits = 0;
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void init() {
		openedAt = net.minecraft.Util.getMillis();
		panelW = Math.min(this.width - 16, 360);
		panelH = Math.min(this.height - 36, 258); // v0.18.7: room for the 7th row (Hair Style) and its description
		left = (this.width - panelW) / 2;
		top = Math.max(6, (this.height - 30 - panelH) / 2);
		wellW = Mth.clamp(panelW / 3, 76, 112);
		rightX = left + 10 + wellW + 12;
		rightW = left + panelW - 12 - rightX;
		switchW = Mth.clamp(rightW / 2, 70, 110);
		footer = this.font.split(Component.translatable("screen.projecthero.saiyan_look.footer"), panelW - 20);
		footerY = top + panelH - 7 - 10 * Math.min(2, footer.size());
		wellBottom = footerY - 7;
		rowsY = top + 27;
		descY = rowsY + CHOICES.length * ROW_H + 4;
		int bw = Math.min(120, panelW - 20);
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(this.width / 2 - bw / 2, Math.min(this.height - 24, top + panelH + 6), bw, 20).build());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------------ the choices

	private static boolean current(int which) {
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null && look(p, CHOICES[which].bit);
	}

	/** Switch {@code which} to its {@code second} side (Off / Wrapped) or its first (On / Loose). */
	private void choose(int which, boolean second) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) {
			return;
		}
		focus = which;
		int bit = CHOICES[which].bit;
		int bits = lookBits(p);
		if (((bits & bit) != 0) == second) {
			return;
		}
		bits = second ? bits | bit : bits & ~bit;
		pendingMask |= bit;
		pendingBits = second ? pendingBits | bit : pendingBits & ~bit;
		pendingAt[which] = net.minecraft.Util.getMillis();
		SaiyanClient.sendLook(bits);
		Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
				net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, second ? 1.1f : 0.95f));
	}

	private int switchX() {
		return rightX + rightW - switchW;
	}

	/** The row under the mouse (-1: none). */
	private int rowAt(double mx, double my) {
		if (mx < rightX || mx >= rightX + rightW || my < rowsY - 3) {
			return -1;
		}
		int row = (int) ((my - (rowsY - 3)) / ROW_H);
		return row < CHOICES.length ? row : -1;
	}

	/** {row, side 0/1} of the switch under the mouse, or null. */
	private int[] switchAt(double mx, double my) {
		int row = rowAt(mx, my);
		if (row < 0) {
			return null;
		}
		int sy = rowsY + row * ROW_H;
		int sx = switchX();
		if (my < sy - 1 || my >= sy + SWITCH_H + 1 || mx < sx) {
			return null;
		}
		return new int[] { row, mx >= sx + switchW / 2.0 ? 1 : 0 };
	}

	private boolean inWell(double mx, double my) {
		return mx >= left + 10 && mx < left + 10 + wellW && my >= top + 24 && my < wellBottom;
	}

	// ------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0) {
			int[] hit = switchAt(mx, my);
			int row = rowAt(mx, my);
			if (hit != null) {
				// clicking the side already chosen flips it too, so the switch also works as a toggle
				boolean now = current(hit[0]);
				choose(hit[0], (hit[1] == 1) == now ? !now : hit[1] == 1);
				return true;
			}
			if (row >= 0) { // the label flips it too
				choose(row, !current(row));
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
		for (int i = 0; i < CHOICES.length; i++) {
			if (key == GLFW.GLFW_KEY_1 + i || key == GLFW.GLFW_KEY_KP_1 + i) {
				choose(i, !current(i));
				return true;
			}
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

		int[] hit = switchAt(mouseX, mouseY);
		int row = rowAt(mouseX, mouseY);
		if (row >= 0) {
			focus = row;
		}
		for (int i = 0; i < CHOICES.length; i++) {
			drawChoice(g, i, rowsY + i * ROW_H, current(i), hit, row == i, dt);
		}
		drawDescription(g);
		// the key line along the bottom of the panel
		int fy = footerY;
		g.fill(left + 10, fy - 4, left + panelW - 10, fy - 3, 0x40FFD84A);
		for (int i = 0; i < Math.min(2, footer.size()); i++) {
			FormattedCharSequence line = footer.get(i);
			g.drawString(this.font, line, left + (panelW - this.font.width(line)) / 2, fy + i * 10, TEXT_DIM, false);
		}
	}

	/** The focused row's description, then any note about why it can't show right now, wrapped to the column. */
	private void drawDescription(GuiGraphics g) {
		Choice c = CHOICES[focus];
		g.fill(rightX, descY - 3, rightX + rightW, descY - 2, 0x30FFD84A);
		int y = descY + 1;
		for (FormattedCharSequence line : this.font.split(Component.translatable("screen.projecthero.saiyan_look." + c.id + ".desc"), rightW)) {
			if (y + 9 > wellBottom) {
				return;
			}
			g.drawString(this.font, line, rightX, y, TEXT_DIM, false);
			y += 10;
		}
		String note = note(c);
		if (note == null) {
			return;
		}
		y += 2;
		for (FormattedCharSequence line : this.font.split(Component.translatable(note), rightW)) {
			if (y + 9 > wellBottom) {
				return;
			}
			g.drawString(this.font, line, rightX, y, WARN, false);
			y += 10;
		}
	}

	/** Why the focused choice doesn't show on the player right now (null: it does). */
	private static String note(Choice c) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) {
			return null;
		}
		SaiyanForm form = SaiyanFx.form(p);
		if (c.bit == Saiyan.LOOK_TAIL_WRAP) {
			return !Saiyan.hasTail(p) ? "screen.projecthero.saiyan_look.tail.lost" : form.ape() ? "screen.projecthero.saiyan_look.tail.ape" : null;
		}
		if (c.bit == Saiyan.LOOK_HAIR_VEGETA && hairOff(p)) {
			return "screen.projecthero.saiyan_look.hair_style.hair_off";
		}
		if ((c.bit == Saiyan.LOOK_FUR_OFF || c.bit == Saiyan.LOOK_SASH_OFF || c.bit == Saiyan.LOOK_BANDS_OFF) && form != SaiyanForm.SSJ4) {
			return "screen.projecthero.saiyan_look.ssj4_only";
		}
		return null;
	}

	/** One row: the label with its key chip, and a compact two-way switch on the right. */
	private void drawChoice(GuiGraphics g, int which, int y, boolean second, int[] hit, boolean rowHovered, float dt) {
		Choice c = CHOICES[which];
		int sx = switchX();
		// the key chip, then the label (cut to the room left of the switch)
		String keyLabel = Integer.toString(which + 1);
		g.fill(rightX - 1, y + 1, rightX + 11, y + 13, rowHovered || focus == which ? GOLD : GOLD_DIM);
		g.fill(rightX, y + 2, rightX + 10, y + 12, 0xFF1A150D);
		g.drawString(this.font, keyLabel, rightX + 5 - this.font.width(keyLabel) / 2, y + 3, TEXT, false);
		String label = this.font.plainSubstrByWidth(Component.translatable("screen.projecthero.saiyan_look." + c.id).getString(), sx - rightX - 18);
		g.drawString(this.font, label, rightX + 15, y + 3, GOLD, false);

		int half = switchW / 2;
		// the track
		g.fill(sx - 1, y - 1, sx + switchW + 1, y + SWITCH_H + 1, TRACK_EDGE);
		g.fill(sx, y, sx + switchW, y + SWITCH_H, TRACK);
		// hover glow on the side under the mouse
		boolean on = hit != null && hit[0] == which;
		hover[which] += ((on ? 1f : 0f) - hover[which]) * Math.min(1f, dt * 14f);
		if (hover[which] > 0.02f && hit != null && hit[0] == which) {
			int a = Math.round(hover[which] * 0x30);
			g.fill(sx + hit[1] * half, y, sx + (hit[1] == 0 ? half : switchW), y + SWITCH_H, a << 24 | 0xFFE9A0);
		}
		// the gold knob slides to the chosen side
		float target = second ? 1f : 0f;
		if (knob[which] < 0f) {
			knob[which] = target;
		}
		knob[which] += (target - knob[which]) * Math.min(1f, dt * 16f);
		int kx0 = sx + 1 + Math.round(knob[which] * (switchW - half));
		int kw = half - 1;
		g.fillGradient(kx0, y + 1, kx0 + kw, y + SWITCH_H - 1, KNOB_TOP, KNOB_BOTTOM);
		g.fill(kx0, y + 1, kx0 + kw, y + 2, 0x80FFFFFF);
		// the two side labels: dark on the knob, dim off it
		String[] sides = { c.first, c.second };
		for (int side = 0; side < 2; side++) {
			Component sideLabel = Component.translatable("screen.projecthero.saiyan_look." + c.id + "." + sides[side]);
			int cx = sx + side * half + (side == 0 ? half : switchW - half) / 2;
			boolean chosen = (side == 1) == second;
			String text = this.font.plainSubstrByWidth(sideLabel.getString(), half - 4);
			g.drawString(this.font, text, cx - this.font.width(text) / 2, y + (SWITCH_H - 8) / 2, chosen ? 0xFF2A1E06 : TEXT_DIM, false);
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
