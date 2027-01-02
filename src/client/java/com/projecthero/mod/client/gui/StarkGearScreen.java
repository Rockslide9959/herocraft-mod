package com.projecthero.mod.client.gui;

import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.gear.StarkGearLayout;
import com.projecthero.mod.ironman.gear.StarkGearMenu;
import com.projecthero.mod.ironman.item.IronManItems;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * v0.15.1, redesigned v0.17.7 (user: "make the stark gear screen better"): the Stark Gear screen (Sneak + N). A holographic
 * Stark-blue console in three panels over your inventory:
 * <ul>
 *   <li><b>body</b> (middle): a slowly turning model of you under a blue grid and moving scanlines; every gear slot sits on the body
 *       where it is worn, with a leader line to that point (today only the IMPLANT, at the right forearm);</li>
 *   <li><b>info</b> (left): the hovered gear item, else the worn one -- what it does, what it calls, its range;</li>
 *   <li><b>status</b> (right): live -- suit calling, bound platforms and suits ready (sent by the server,
 *       {@link com.projecthero.mod.client.ironman.StarkGearClient}), the Hulkbuster Uplink.</li>
 * </ul>
 * The side panels slide in when it opens. Every text line is wrapped or fitted to its panel. Layout: {@link StarkGearLayout}.
 */
public class StarkGearScreen extends AbstractContainerScreen<StarkGearMenu> {
	private static final int HOLO_BG = 0xD0061624;
	private static final int GRID = 0x1A5FD3FF;
	private final long openedAt = Util.getMillis();

	public StarkGearScreen(StarkGearMenu menu, Inventory inv, Component title) {
		super(menu, inv, title);
		this.imageWidth = StarkGearLayout.W;
		this.imageHeight = StarkGearLayout.H;
		this.titleLabelX = 8;
		this.titleLabelY = StarkGearLayout.TITLE_Y;
		this.inventoryLabelY = 10000; // the inventory needs no label here
	}

	// ---------------------------------------------------------------- v0.18.11 (user): the Extremis page

	private ExtremisTab tab;
	private static boolean lastExtremis;

	@Override
	protected void init() {
		super.init();
		tab = null;
		if (minecraft != null && minecraft.player != null && com.projecthero.mod.ironman.extremis.Extremis.has(minecraft.player)) {
			tab = new ExtremisTab(font, leftPos, topPos, minecraft.player, this::onClose);
			addRenderableWidget(tab.gold);
			addRenderableWidget(tab.party);
			addRenderableWidget(tab.hex);
		}
		targeting = TargetingButton.block(this, at(StarkGearLayout.TARGETING), at(StarkGearLayout.TARGETING_ALL), this::addRenderableWidget);
		targetingBar = TargetingButton.line(this, at(StarkGearLayout.TARGETING_BAR), this::addRenderableWidget);
		page(lastExtremis);
	}

	/** v0.18.12 (user): the targeting choice, on either page. */
	private net.minecraft.client.gui.components.AbstractButton[] targeting, targetingBar;

	private com.projecthero.mod.ironman.ui.IronManUiLayout.Rect at(com.projecthero.mod.ironman.ui.IronManUiLayout.Rect r) {
		return new com.projecthero.mod.ironman.ui.IronManUiLayout.Rect(leftPos + r.x(), topPos + r.y(), r.w(), r.h());
	}

	private void page(boolean extremis) {
		menu.hidden = extremis && tab != null;
		for (int i = 0; i < 2; i++) {
			targeting[i].visible = !menu.hidden;
			targetingBar[i].visible = menu.hidden;
		}
		if (tab != null) {
			lastExtremis = extremis;
			tab.show(extremis);
			setFocused(null);
		}
	}

	private boolean extremis() {
		return tab != null && menu.hidden;
	}

	/** The page names in the title bar: x and width of the second one; the first begins at {@code titleLabelX}. */
	private int pageAt(double mx, double my) {
		if (tab == null || my < topPos + 2 || my >= topPos + 14) {
			return -1;
		}
		int a = leftPos + titleLabelX - 3, b = a + font.width(title) + 8;
		return mx >= a && mx < b - 1 ? 0 : mx >= b && mx < b + font.width(EXTREMIS) + 6 ? 1 : -1;
	}

	private static final Component EXTREMIS = Component.translatable("screen.projecthero.stark_gear.extremis");

	private void pages(GuiGraphics g, int mx, int my) {
		int over = pageAt(mx, my), px = leftPos + titleLabelX - 3;
		for (int i = 0; i < 2; i++) {
			Component name = i == 0 ? title : EXTREMIS;
			int w = font.width(name) + 6;
			boolean on = i == 1 == extremis();
			g.fill(px, topPos + 2, px + w, topPos + 14, on ? 0xFF0F3A56 : 0xC0081420);
			g.renderOutline(px, topPos + 2, w, 12, IronManGui.alpha(IronManGui.CYAN, on ? 1f : i == over ? 0.8f : 0.35f));
			g.drawString(font, name, px + 3, topPos + 4, on ? IronManGui.CYAN : i == over ? 0xFFFFFFFF : IronManGui.TEXT_DIM, false);
			px += w + 2;
		}
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		targeting[1].active = targetingBar[1].active = menu.getCarried().isEmpty(); // (not away to another page with an item in hand)
		if (tab != null) {
			tab.tick();
		}
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (extremis() && tab.hex.isFocused() && key != org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
			tab.hex.keyPressed(key, scan, modifiers); // the inventory key is a letter here
			return true;
		}
		return super.keyPressed(key, scan, modifiers);
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		return extremis() && tab.dragged(mx) || super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (extremis()) {
			tab.released();
		}
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (extremis()) {
			tab.scrolled(sy);
			return true;
		}
		return super.mouseScrolled(mx, my, sx, sy);
	}

	private float seconds() {
		return (Util.getMillis() - openedAt) / 1000f;
	}

	/** 0 -> 1 over the first 0.3 s: the panels slide in. */
	private float slideIn() {
		float t = Mth.clamp(seconds() / 0.3f, 0f, 1f);
		return 1f - (1f - t) * (1f - t) * (1f - t);
	}

	private int infoOffset() {
		return Math.round(-14f * (1f - slideIn()));
	}

	private int statusOffset() {
		return Math.round(14f * (1f - slideIn()));
	}

	@Override
	protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
		int x = leftPos;
		int y = topPos;
		float s = seconds();
		IronManGui.panel(g, x, y, imageWidth, imageHeight, IronManGui.PANEL_BG, IronManGui.PANEL_BORDER, IronManGui.CYAN_DIM);
		g.fill(x + 6, y + 14, x + imageWidth - 6, y + 15, IronManGui.alpha(IronManGui.CYAN_DIM, 0.6f));
		if (tab != null) {
			pages(g, mouseX, mouseY);
		}
		if (extremis()) {
			tab.render(g, mouseX, mouseY, s, minecraft.player);
			return;
		}

		// side panels (sliding in) and the body panel (holographic)
		int a = Math.round(255 * slideIn());
		holoPanel(g, x + StarkGearLayout.INFO_X + infoOffset(), y + StarkGearLayout.PANEL_Y, StarkGearLayout.INFO_W, StarkGearLayout.PANEL_H, s, a);
		holoPanel(g, x + StarkGearLayout.STATUS_X + statusOffset(), y + StarkGearLayout.PANEL_Y, StarkGearLayout.STATUS_W, StarkGearLayout.PANEL_H,
				s + 0.4f, a);
		int bx = x + StarkGearLayout.BODY_X, by = y + StarkGearLayout.PANEL_Y, bw = StarkGearLayout.BODY_W, bh = StarkGearLayout.PANEL_H;
		holoPanel(g, bx, by, bw, bh, s + 0.8f, 255);
		for (int gx = bx + 6; gx < bx + bw - 2; gx += 8) {
			g.fill(gx, by + 2, gx + 1, by + bh - 2, GRID);
		}
		for (int gy = by + 6; gy < by + bh - 2; gy += 8) {
			g.fill(bx + 2, gy, bx + bw - 2, gy + 1, GRID);
		}
		// the floor ring the model stands on
		int floorY = by + bh - 12;
		g.fill(bx + 14, floorY, bx + bw - 14, floorY + 1, IronManGui.alpha(IronManGui.CYAN, 0.45f));
		g.fill(bx + 22, floorY + 2, bx + bw - 22, floorY + 3, IronManGui.alpha(IronManGui.CYAN, 0.25f));

		// you, turning slowly
		float yaw = 180f + s * 28f;
		float scale = 40f;
		Player p = minecraft == null ? null : minecraft.player;
		if (p != null) {
			renderTurning(g, bx, by, bw, bh, floorY, scale, yaw, p);
		}
		// hologram tint + scanlines over the model
		g.pose().pushPose();
		g.pose().translate(0, 0, 150);
		g.fill(bx + 2, by + 2, bx + bw - 2, by + bh - 2, 0x0E3FC8FF);
		for (int sy = by + 2; sy < by + bh - 2; sy += 3) {
			g.fill(bx + 2, sy, bx + bw - 2, sy + 1, 0x0C000000);
		}
		int band = by + 2 + (int) ((s * 30f) % (bh - 6));
		g.fill(bx + 2, band, bx + bw - 2, band + 2, 0x283FC8FF);

		// each body slot: its well, a gold rim, and the leader line to where it is worn
		float cx = bx + bw / 2f;
		for (int i = 0; i < StarkGearLayout.BODY_SLOTS.length; i++) {
			StarkGearLayout.BodySlot bs = StarkGearLayout.BODY_SLOTS[i];
			Slot slot = menu.slots.get(i);
			float side = bs.side() * (float) Math.cos(Math.toRadians(yaw - 180f));
			int wx = Math.round(cx + side * scale);
			int wy = Math.round(floorY - bs.height() * scale);
			int sx = x + slot.x + 8, sy = y + slot.y - 1;
			int lc = IronManGui.alpha(IronManGui.CYAN, 0.7f);
			g.fill(Math.min(sx, wx), wy, Math.max(sx, wx) + 1, wy + 1, lc); // across at the wrist's height
			g.fill(sx, Math.min(sy, wy), sx + 1, Math.max(sy, wy) + 1, lc); // down to the slot
			int pulse = Math.round(1 + (float) Math.sin(s * 5f));
			g.fill(wx - 1 - pulse, wy - 1 - pulse, wx + 2 + pulse, wy + 2 + pulse, IronManGui.alpha(IronManGui.CYAN, 0.35f));
			g.fill(wx - 1, wy - 1, wx + 2, wy + 2, IronManGui.CYAN);
		}
		g.pose().popPose();
		for (int i = 0; i < StarkGearLayout.BODY_SLOTS.length; i++) {
			Slot slot = menu.slots.get(i);
			IronManGui.well(g, x + slot.x - 1, y + slot.y - 1, 18, 18);
			g.renderOutline(x + slot.x - 2, y + slot.y - 2, 20, 20, IronManGui.alpha(IronManGui.GOLD, 0.6f + 0.25f * (float) Math.sin(s * 3f)));
			if (!slot.hasItem()) {
				// a ghost of the implant shows what goes here
				g.renderItem(new ItemStack(IronManItems.MICRO_REPEATERS), x + slot.x, y + slot.y);
				g.pose().pushPose();
				g.pose().translate(0, 0, 200);
				g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xB0070A10);
				g.pose().popPose();
			}
		}
		// the inventory wells
		for (int i = StarkGearLayout.BODY_SLOTS.length; i < menu.slots.size(); i++) {
			Slot slot = menu.slots.get(i);
			IronManGui.well(g, x + slot.x - 1, y + slot.y - 1, 18, 18);
		}
	}

	/** A dark-blue hologram panel with a cyan rim, a faint moving scan band, faded in by {@code alpha} (0..255). */
	private static void holoPanel(GuiGraphics g, int x, int y, int w, int h, float s, int alpha) {
		float k = alpha / 255f;
		IronManGui.panel(g, x, y, w, h, IronManGui.alpha(HOLO_BG, 0.82f * k), IronManGui.alpha(IronManGui.PANEL_BORDER, k),
				IronManGui.alpha(IronManGui.CYAN_DIM, k));
		int band = y + 2 + (int) ((s * 18f) % Math.max(1, h - 5));
		g.fill(x + 2, band, x + w - 2, band + 1, IronManGui.alpha(0xFF3FC8FF, 0.10f * k));
	}

	/** The player model turning at {@code yaw}, feet on {@code floorY} (the vanilla follow-mouse render, with our own angle). */
	static void renderTurning(GuiGraphics g, int bx, int by, int bw, int bh, int floorY, float scale, float yaw, Player p) {
		float bodyRot = p.yBodyRot, bodyRotO = p.yBodyRotO, yRot = p.getYRot(), yRotO = p.yRotO, xRot = p.getXRot(), xRotO = p.xRotO;
		float head = p.yHeadRot, headO = p.yHeadRotO;
		p.yBodyRot = yaw;
		p.yBodyRotO = yaw;
		p.setYRot(yaw);
		p.yRotO = yaw;
		p.setXRot(0f);
		p.xRotO = 0f;
		p.yHeadRot = yaw;
		p.yHeadRotO = yaw;
		Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
		Quaternionf cam = new Quaternionf().rotateX((float) Math.toRadians(-6));
		pose.mul(cam);
		g.enableScissor(bx + 2, by + 2, bx + bw - 2, by + bh - 2);
		try {
			InventoryScreen.renderEntityInInventory(g, bx + bw / 2f, floorY, scale, new Vector3f(0f, 0f, 0f), pose, cam, p);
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

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		// v0.18.7: the title leaves room for the limb-style toggle on the right of the bar
		if (extremis()) {
			return;
		}
		if (tab == null) {
			g.drawString(font, IronManGui.fit(font, title, imageWidth - 16 - LIMBS_MAX_W), titleLabelX, titleLabelY, IronManGui.CYAN, false);
		}
		int pad = StarkGearLayout.PAD;
		// body slot labels
		for (int i = 0; i < StarkGearLayout.BODY_SLOTS.length; i++) {
			StarkGearLayout.BodySlot bs = StarkGearLayout.BODY_SLOTS[i];
			Slot slot = menu.slots.get(i);
			String label = IronManGui.fit(font, Component.translatable(bs.labelKey()), StarkGearLayout.BODY_W - 6);
			g.drawString(font, label, Math.max(StarkGearLayout.BODY_X + 3, slot.x + 18 - font.width(label)), slot.y - 11, IronManGui.GOLD, false);
		}

		// INFO: the hovered gear item, else the worn one
		int ix = StarkGearLayout.INFO_X + pad + infoOffset();
		int iw = StarkGearLayout.INFO_W - 2 * pad;
		int iy = StarkGearLayout.PANEL_Y + pad;
		int bottom = StarkGearLayout.PANEL_Y + StarkGearLayout.PANEL_H - pad;
		g.drawString(font, IronManGui.fit(font, Component.translatable("screen.projecthero.stark_gear.info.title"), iw), ix, iy, IronManGui.GOLD,
				false);
		iy += 12;
		ItemStack focus = hoveredSlot != null && StarkGear.isGear(hoveredSlot.getItem()) ? hoveredSlot.getItem()
				: minecraft != null && minecraft.player != null ? StarkGear.gear(minecraft.player) : ItemStack.EMPTY;
		boolean house = focus.getItem() instanceof com.projecthero.mod.ironman.gear.HousePartyItem, repeaters = StarkGear.isGear(focus);
		if (repeaters) {
			iy = wrap(g, focus.getHoverName(), ix, iy, iw, bottom, IronManGui.CYAN) + 2;
		}
		for (String key : house ? StarkGearLayout.partyKeys() : StarkGearLayout.infoKeys(repeaters)) {
			iy = wrap(g, Component.translatable(key), ix, iy, iw, bottom, IronManGui.TEXT_DIM);
			if (iy < 0) {
				break;
			}
			iy += 3;
		}

		// STATUS: live lines
		int sx = StarkGearLayout.STATUS_X + pad + statusOffset();
		int sw = StarkGearLayout.STATUS_W - 2 * pad;
		int sy = StarkGearLayout.PANEL_Y + pad;
		g.drawString(font, IronManGui.fit(font, Component.translatable("screen.projecthero.stark_gear.status.title"), sw), sx, sy, IronManGui.GOLD,
				false);
		sy += 10;
		Player p = minecraft == null ? null : minecraft.player;
		TonyStarkState st = p == null ? null : p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		long now = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0L;
		boolean on = p != null && StarkGear.hasRepeaters(p);
		boolean uplink = p != null && p.getInventory().contains(s -> s.is(IronManItems.HULKBUSTER_UPLINK));
		boolean uplink2 = p != null && p.getInventory().contains(s -> s.is(IronManItems.HULKBUSTER_2_UPLINK)); // v0.18.11
		List<StarkGearLayout.Row> rows = StarkGearLayout.rows(on, com.projecthero.mod.client.ironman.StarkGearClient.platforms, com.projecthero.mod.client.ironman.StarkGearClient.callable, uplink, uplink2);
		for (StarkGearLayout.Row row : rows) {
			int colour = switch (row.tone()) {
				case GOOD -> IronManGui.GREEN;
				case BAD -> IronManGui.RED;
				case WARN -> IronManGui.GOLD;
				case OFF -> IronManGui.TEXT_MUTED;
			};
			g.drawString(font, IronManGui.fit(font, Component.translatable(row.labelKey()), sw), sx, sy, IronManGui.TEXT, false);
			String value = Component.translatable(row.valueKey(), row.valueArgs()).getString();
			IronManGui.chip(g, font, sx, sy + 10, sw, value, colour);
			sy += 21;
		}
	}

	/** Word-wrap {@code text} at {@code w} from {@code y}; returns the next line's y, or -1 once it ran out of room. */
	private int wrap(GuiGraphics g, Component text, int x, int y, int w, int bottom, int colour) {
		for (FormattedCharSequence line : font.split(text, w)) {
			if (y + 9 > bottom) {
				return -1;
			}
			g.drawString(font, line, x, y, colour, false);
			y += 9;
		}
		return y;
	}

	// ---------------------------------------------------------------- v0.18.7 (user): the suit-call limb style toggle

	/** Widest the header toggle may get (the title keeps the rest of the bar). */
	private static final int LIMBS_MAX_W = 110;

	private String limbsLabel() {
		Component c = Component.translatable(com.projecthero.mod.client.ironman.RepeaterPoseSettings.bent()
				? "screen.projecthero.stark_gear.limbs.bent" : "screen.projecthero.stark_gear.limbs.straight");
		return IronManGui.fit(font, c, LIMBS_MAX_W - 8);
	}

	/** The header toggle's box: x, y, w, h (screen coordinates), right-aligned in the title bar. */
	private int[] limbsBox() {
		int w = font.width(limbsLabel()) + 8;
		return new int[] { leftPos + imageWidth - 6 - w, topPos + 2, w, 11 };
	}

	private boolean overLimbs(double mx, double my) {
		int[] b = limbsBox();
		return mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		int page = button == 0 ? pageAt(mx, my) : -1;
		if (page >= 0) {
			if (page == 1 != extremis() && menu.getCarried().isEmpty()) {
				page(page == 1);
				minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
			}
			return true;
		}
		if (extremis()) {
			return button == 0 && tab.clicked(mx, my) || super.mouseClicked(mx, my, button);
		}
		if (button == 0 && overLimbs(mx, my)) {
			com.projecthero.mod.client.ironman.RepeaterPoseSettings.setBent(!com.projecthero.mod.client.ironman.RepeaterPoseSettings.bent());
			if (minecraft != null) {
				minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
						net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
			}
			return true;
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		if (extremis()) {
			return;
		}
		int[] lb = limbsBox();
		boolean hot = overLimbs(mouseX, mouseY);
		g.fill(lb[0], lb[1], lb[0] + lb[2], lb[1] + lb[3], IronManGui.alpha(0xFF0A2A40, hot ? 0.95f : 0.8f));
		g.renderOutline(lb[0], lb[1], lb[2], lb[3], IronManGui.alpha(IronManGui.CYAN, hot ? 1f : 0.6f));
		g.drawString(font, limbsLabel(), lb[0] + 4, lb[1] + 2, hot ? IronManGui.CYAN : IronManGui.TEXT, false);
		if (hot) {
			g.renderTooltip(font, font.split(Component.translatable("screen.projecthero.stark_gear.limbs.tip"), 180), mouseX, mouseY);
		}
		this.renderTooltip(g, mouseX, mouseY);
		Slot gear = menu.slots.get(StarkGearMenu.GEAR_SLOT);
		if (!gear.hasItem() && menu.getCarried().isEmpty() && isHovering(gear.x, gear.y, 16, 16, mouseX, mouseY)) {
			g.renderTooltip(font, font.split(Component.translatable("screen.projecthero.stark_gear.slot_tip"), 160), mouseX, mouseY);
		}
	}
}
