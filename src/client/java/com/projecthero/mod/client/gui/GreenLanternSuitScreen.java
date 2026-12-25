package com.projecthero.mod.client.gui;

import java.util.List;
import java.util.function.BooleanSupplier;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.greenlantern.GreenLanternRingVoiceClient;
import com.projecthero.mod.client.greenlantern.GreenLanternSuitReveal;
import com.projecthero.mod.client.greenlantern.GreenLanternSuitTextures;
import com.projecthero.mod.greenlantern.GreenLantern;
import com.projecthero.mod.greenlantern.GreenLanternAutoProtect;
import com.projecthero.mod.greenlantern.GreenLanternLook;
import com.projecthero.mod.greenlantern.GreenLanternMask;
import com.projecthero.mod.greenlantern.GreenLanternShade;
import com.projecthero.mod.greenlantern.GreenLanternSuitStyle;
import com.projecthero.mod.greenlantern.data.GreenLanternState;
import com.projecthero.mod.greenlantern.item.GreenLanternItems;
import com.projecthero.mod.network.GreenLanternActionPayload;
import com.projecthero.mod.network.GreenLanternLookPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * The Green Lantern's suit screen (Shift + N), v0.15.15.
 *
 * <p>v0.18.11, explicit user request ("create a customization tab in the N menu ... 5 different shades of green ... choose to have a
 * mask on or not ... change the suit part separate from the mask"): two tabs.
 * <ul>
 *   <li><b>Customize</b> (opens first): the player themself on the left, turned by dragging, wearing exactly what is picked; on the
 *   right three rows that combine freely -- the suit (body only), the mask (any of them on any suit, off, nudged up or down a pixel)
 *   and the green (the suit's own or one of five shades; the mask can have its own). Nothing is sent until Apply, so the suit
 *   re-forms out of the ring once. Reset goes back to the suit as it came.</li>
 *   <li><b>Ring settings</b>: everything else that was here -- Auto-Protection, Body Glow, Flight Trail, Ring Voice, Remove Ring.</li>
 * </ul>
 * Laid out for the smallest GUI Minecraft makes (320 x 240) and growing from there. Every choice is a focusable button (Tab / arrow
 * keys and Enter work); N or Esc closes.
 */
public final class GreenLanternSuitScreen extends Screen {
	private static final int GREEN = 0xFF5CFF8E;
	private static final int GREEN_DIM = 0xFF1F7A3E;
	private static final int TEXT = 0xFFE8F8EC;
	private static final int MUTED = 0xFF8DAD98;
	private static final int PANEL_TOP = 0xF20E1F15;
	private static final int PANEL_BOTTOM = 0xF2060D09;
	private static final int CARD = 0x50183A24;
	private static final int CARD_HOVER = 0x80245A36;
	private static final int CARD_ON = 0x90307A48;
	private static final int PAD = 8;
	private static final int GAP = 2;
	private static final int TAB_H = 18;
	private static final String KEY = "screen.projecthero.green_lantern_suit.";

	private static boolean settingsTab;

	private int left, top, panelW, panelH;
	// Customize
	private GreenLanternLook look;
	private float yaw = 200f;
	private boolean turning;
	private int viewX, viewY, viewW, viewH;
	private int colX, suitY, maskY, greenY;
	private int dollScale;
	private boolean twoShades;
	private Button applyButton, resetButton, maskSwitch, maskGreenSwitch, upButton, downButton;
	// Ring settings
	private long removeArmedUntil;
	private Button removeButton, glowButton, trailButton, voiceButton;
	private final Button[] autoButtons = new Button[GreenLanternAutoProtect.SWITCHES.length];
	private int autoY;

	public GreenLanternSuitScreen() {
		super(Component.translatable(KEY + "title"));
	}

	private static GreenLanternState state() {
		AbstractClientPlayer p = Minecraft.getInstance().player;
		return p == null ? null : p.getAttachedOrElse(ModAttachments.GREEN_LANTERN_STATE, null);
	}

	private static GreenLanternLook worn() {
		GreenLanternState s = state();
		return s == null ? GreenLanternLook.own(0) : s.look();
	}

	// ---------------------------------------------------------------- layout

	@Override
	protected void init() {
		if (look == null) {
			look = worn();
		}
		panelW = Math.min(this.width - 8, 420);
		panelH = Math.min(this.height - 8, 262);
		left = (this.width - panelW) / 2;
		top = (this.height - panelH) / 2;
		int tw = (panelW - 2 * PAD - GAP) / 2;
		addRenderableWidget(new Cell(left + PAD, top + 5, tw, TAB_H, Component.translatable(KEY + "tab.customize"), () -> !settingsTab,
				() -> tab(false), null));
		addRenderableWidget(new Cell(left + PAD + tw + GAP, top + 5, tw, TAB_H, Component.translatable(KEY + "tab.settings"), () -> settingsTab,
				() -> tab(true), null));
		java.util.Arrays.fill(autoButtons, null);
		if (settingsTab) {
			initSettings();
		} else {
			initCustomize();
		}
	}

	private void tab(boolean settings) {
		if (settingsTab != settings) {
			settingsTab = settings;
			rebuildWidgets();
		}
	}

	private void initCustomize() {
		int bodyTop = top + 5 + TAB_H + 5, bottom = top + panelH - PAD;
		int colW = 7 * 26 + 6 * GAP; // the narrowest the right side can be
		viewW = Math.min(150, panelW - 2 * PAD - 8 - colW);
		colX = left + PAD + viewW + 8;
		colW = left + panelW - PAD - colX;
		viewX = left + PAD;
		viewY = bodyTop;
		viewH = bottom - bodyTop;
		twoShades = look.maskShade() >= 0;

		int footerY = bottom - 18;
		int cellW = (colW - 6 * GAP) / 7;
		// heights below the suit dolls: mask 12+22, green 12+18, the mask's own green 18 (+18), gaps
		int rest = 12 + 12 + 24 + 6 + 12 + 18 + 4 + 16 + (twoShades ? 20 : 0) + 6;
		dollScale = Math.max(1, Math.min((footerY - bodyTop - rest - 6) / 32, (cellW - 4) / 16));
		int dollH = 32 * dollScale + 6;
		int spare = Math.max(0, Math.min(18, footerY - bodyTop - rest - dollH));
		suitY = bodyTop;
		GreenLanternSuitStyle[] suits = GreenLanternSuitStyle.values();
		for (int i = 0; i < suits.length; i++) {
			final int id = i;
			addRenderableWidget(new Cell(colX + i * (cellW + GAP), suitY + 12, cellW, dollH, Component.translatable(suits[i].nameKey()),
					() -> look.suit() == id, () -> pick(look.withSuit(id)), (g, x, y, w, h) -> doll(g,
							GreenLanternSuitTextures.texture(new GreenLanternLook(id, 0, false, 0, look.shade(), GreenLanternLook.SAME_AS_SUIT)),
							x + (w - 16 * dollScale) / 2, y + 3, dollScale)))
					.setTooltip(Tooltip.create(Component.translatable(suits[i].nameKey()).append("\n")
							.append(Component.translatable(suits[i].descKey()).withStyle(ChatFormatting.GRAY))));
		}

		maskY = suitY + 12 + dollH + 4 + spare / 3;
		maskSwitch = small(colX + colW - 34, maskY - 1, 34, Component.empty(), b -> pick(look.withMask(look.mask(), !look.maskOn())), "mask.switch.tip");
		int mw = Math.min(30, (colW - 5 * GAP - 34) / 5);
		addRenderableWidget(new Cell(colX, maskY + 12, mw, 24, Component.translatable(KEY + "mask.none"), () -> !look.maskOn(),
				() -> pick(look.withMask(look.mask(), false)), (g, x, y, w, h) -> face(g, null, x + (w - 16) / 2, y + 4))).setTooltip(
						Tooltip.create(Component.translatable(KEY + "mask.none")));
		for (GreenLanternMask m : GreenLanternMask.values()) {
			final int id = m.ordinal();
			addRenderableWidget(new Cell(colX + (id + 1) * (mw + GAP), maskY + 12, mw, 24, Component.translatable(m.nameKey()),
					() -> look.maskOn() && look.mask() == id, () -> pick(look.withMask(id, true)),
					(g, x, y, w, h) -> face(g, look.withMask(id, true), x + (w - 16) / 2, y + 4)))
					.setTooltip(Tooltip.create(Component.translatable(m.nameKey())));
		}
		int ax = colX + colW - 16;
		upButton = small(ax, maskY + 12, 16, Component.literal("\u25B2"), b -> pick(look.withMaskHeight(look.maskHeight() + 1)), "mask.up.tip");
		downButton = small(ax, maskY + 24, 16, Component.literal("\u25BC"), b -> pick(look.withMaskHeight(look.maskHeight() - 1)), "mask.down.tip");

		greenY = maskY + 12 + 24 + 4 + spare / 3;
		shades(greenY + 12, colW, false);
		int sy = greenY + 12 + 18 + 3;
		maskGreenSwitch = addRenderableWidget(Button.builder(Component.empty(), b -> {
			pick(look.withMaskShade(look.maskShade() < 0 ? look.shade() : GreenLanternLook.SAME_AS_SUIT));
			rebuildWidgets();
		}).bounds(colX, sy, colW, 16).tooltip(Tooltip.create(Component.translatable(KEY + "mask_green.tip"))).build());
		if (twoShades) {
			shades(sy + 18, colW, true);
		}

		int bw = (colW - GAP) / 2;
		resetButton = addRenderableWidget(Button.builder(Component.translatable(KEY + "reset"), b -> {
			pick(GreenLanternLook.own(look.suit()));
			rebuildWidgets();
		}).bounds(colX, footerY, bw, 18).tooltip(Tooltip.create(Component.translatable(KEY + "reset.tip"))).build());
		applyButton = addRenderableWidget(Button.builder(Component.translatable(KEY + "apply"), b -> apply())
				.bounds(colX + colW - bw, footerY, bw, 18).tooltip(Tooltip.create(Component.translatable(KEY + "apply.tip"))).build());
		refreshCustomize();
	}

	/** The six greens, for the suit or for the mask. */
	private void shades(int y, int colW, boolean mask) {
		GreenLanternShade[] all = GreenLanternShade.values();
		int w = (colW - (all.length - 1) * GAP) / all.length;
		for (GreenLanternShade s : all) {
			final int id = s.ordinal();
			addRenderableWidget(new Cell(colX + id * (w + GAP), y, w, 18, Component.translatable(s.nameKey()),
					() -> (mask ? look.maskShade() : look.shade()) == id, () -> pick(mask ? look.withMaskShade(id) : look.withShade(id)),
					(g, cx, cy, cw, ch) -> swatch(g, s, mask, cx + 3, cy + 3, cw - 6, ch - 6)))
					.setTooltip(Tooltip.create(Component.translatable(s.nameKey())));
		}
	}

	private Button small(int x, int y, int w, Component label, Button.OnPress press, String tip) {
		return addRenderableWidget(Button.builder(label, press).bounds(x, y, w, 12).tooltip(Tooltip.create(Component.translatable(KEY + tip))).build());
	}

	private void pick(GreenLanternLook next) {
		look = next.sane();
		refreshCustomize();
	}

	private void refreshCustomize() {
		if (applyButton == null || settingsTab) {
			return;
		}
		applyButton.active = !look.equals(worn());
		resetButton.active = !look.equals(GreenLanternLook.own(look.suit()));
		maskSwitch.setMessage(onOff(look.maskOn()));
		upButton.active = look.maskOn() && look.maskHeight() < GreenLanternLook.MAX_MASK_SHIFT;
		downButton.active = look.maskOn() && look.maskHeight() > -GreenLanternLook.MAX_MASK_SHIFT;
		maskGreenSwitch.setMessage(Component.translatable(KEY + "mask_green",
				Component.translatable(KEY + (look.maskShade() < 0 ? "mask_green.same" : "mask_green.own")).withStyle(ChatFormatting.GREEN)));
	}

	private void apply() {
		if (!look.equals(worn())) {
			ClientPlayNetworking.send(new GreenLanternLookPayload(look));
		}
		onClose();
	}

	private void initSettings() {
		int w = Math.min(panelW - 2 * PAD, 330), x = left + (panelW - w) / 2, half = (w - 4) / 2;
		int bodyTop = top + 5 + TAB_H + 6, bottom = top + panelH - PAD;
		int step = Math.max(19, Math.min(24, (bottom - bodyTop - 24) / 6));
		autoY = bodyTop;
		for (int i = 0; i < autoButtons.length; i++) {
			final int index = i;
			autoButtons[i] = addRenderableWidget(Button.builder(Component.empty(), b -> ClientPlayNetworking.send(
					new GreenLanternActionPayload(GreenLanternActionPayload.Action.forAutoProtectSwitch(index))))
					.bounds(x + i % 2 * (half + 4), bodyTop + 12 + i / 2 * step, half, 18)
					.tooltip(Tooltip.create(Component.translatable(KEY + "auto." + GreenLanternAutoProtect.SWITCH_IDS[i] + ".tip"))).build());
		}
		int y = bodyTop + 12 + 3 * step + 6;
		glowButton = action(x, y, half, "body_glow.tip", GreenLanternActionPayload.Action.TOGGLE_BODY_GLOW);
		trailButton = action(x + half + 4, y, half, "flight_trail.tip", GreenLanternActionPayload.Action.TOGGLE_FLIGHT_TRAIL);
		y += step;
		voiceButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			GreenLanternRingVoiceClient.setEnabled(!GreenLanternRingVoiceClient.enabled());
			refreshSettings();
		}).bounds(x, y, half, 18).tooltip(Tooltip.create(Component.translatable(KEY + "ring_voice.tip"))).build());
		removeArmedUntil = 0;
		removeButton = addRenderableWidget(Button.builder(Component.empty(), b -> removeRing()).bounds(x + half + 4, y, half, 18)
				.tooltip(Tooltip.create(Component.translatable(KEY + "remove_ring.tip"))).build());
		refreshSettings();
	}

	private Button action(int x, int y, int w, String tip, GreenLanternActionPayload.Action action) {
		return addRenderableWidget(Button.builder(Component.empty(), b -> ClientPlayNetworking.send(new GreenLanternActionPayload(action)))
				.bounds(x, y, w, 18).tooltip(Tooltip.create(Component.translatable(KEY + tip))).build());
	}

	private static Component onOff(boolean on) {
		return Component.translatable(on ? "options.on" : "options.off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY);
	}

	/** The long label, or the short one where it would not fit the button. */
	private Component label(Button b, String key, boolean on) {
		Component full = Component.translatable(KEY + key, onOff(on));
		return this.font.width(full) + 8 <= b.getWidth() ? full : Component.translatable(KEY + key + ".short", onOff(on));
	}

	/** The switches follow the synced state; with the master off the five saves grey out (they keep their own setting). */
	private void refreshSettings() {
		GreenLanternState s = state();
		if (s == null || removeButton == null || !settingsTab) {
			return;
		}
		for (int i = 0; i < autoButtons.length; i++) {
			autoButtons[i].setMessage(label(autoButtons[i], "auto." + GreenLanternAutoProtect.SWITCH_IDS[i],
					(s.autoProtectOff & GreenLanternAutoProtect.SWITCHES[i]) == 0));
			autoButtons[i].active = i == 0 || (s.autoProtectOff & GreenLanternAutoProtect.SWITCHES[0]) == 0;
		}
		glowButton.setMessage(label(glowButton, "body_glow", s.bodyGlow));
		trailButton.setMessage(label(trailButton, "flight_trail", s.flightTrail));
		voiceButton.setMessage(label(voiceButton, "ring_voice", GreenLanternRingVoiceClient.enabled()));
		removeButton.setMessage(System.currentTimeMillis() < removeArmedUntil
				? Component.translatable(KEY + "remove_ring.confirm").withStyle(ChatFormatting.RED)
				: Component.translatable(KEY + "remove_ring").withStyle(ChatFormatting.GOLD));
	}

	/** First click arms it (the label asks for a second click), the second within 3 s takes the ring off. */
	private void removeRing() {
		long now = System.currentTimeMillis();
		if (now < removeArmedUntil) {
			ClientPlayNetworking.send(new GreenLanternActionPayload(GreenLanternActionPayload.Action.REMOVE_RING));
			onClose();
			return;
		}
		removeArmedUntil = now + 3000L;
		refreshSettings();
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public void tick() {
		super.tick();
		GreenLanternState s = state();
		if (s == null || !s.hasPower) {
			onClose();
			return;
		}
		refreshSettings();
		refreshCustomize();
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.renderBackground(g, mouseX, mouseY, partialTick);
		g.fill(left - 1, top - 1, left + panelW + 1, top + panelH + 1, GREEN_DIM);
		g.fillGradient(left, top, left + panelW, top + panelH, PANEL_TOP, PANEL_BOTTOM);
		if (!settingsTab) {
			g.fill(viewX, viewY, viewX + viewW, viewY + viewH, GREEN_DIM);
			g.fillGradient(viewX + 1, viewY + 1, viewX + viewW - 1, viewY + viewH - 1, 0xFF2B4636, 0xFF14251B);
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		if (settingsTab) {
			int x = left + (panelW - Math.min(panelW - 2 * PAD, 330)) / 2, w = Math.min(panelW - 2 * PAD, 330);
			Component head = Component.translatable(KEY + "auto.title");
			g.drawString(this.font, head, x, autoY + 1, GREEN, false);
			LocalPlayer p = Minecraft.getInstance().player;
			int cd = p == null ? 0 : GreenLantern.cooldownRemaining(p, GreenLanternAutoProtect.DEATH_SAVE_COOLDOWN);
			Component status = cd > 0 ? Component.translatable(KEY + "auto.cooldown", (cd + 19) / 20) : Component.translatable(KEY + "auto.ready");
			if (this.font.width(head) + 8 + this.font.width(status) <= w) {
				g.drawString(this.font, status, x + w - this.font.width(status), autoY + 1, cd > 0 ? 0xFFFF8A6A : MUTED, false);
			}
			return;
		}
		int colW = left + panelW - PAD - colX;
		heading(g, "row.suit", Component.translatable(look.suitStyle().nameKey()), suitY, colW);
		heading(g, "row.mask", Component.translatable(look.maskOn() ? look.maskStyle().nameKey() : KEY + "mask.none"), maskY, colW - 38);
		heading(g, "row.green", Component.translatable(look.suitShade().nameKey()), greenY, colW);
		if (look.maskOn() && look.maskHeight() != 0) {
			Component n = Component.literal(look.maskHeight() > 0 ? "+1" : "-1");
			g.drawString(this.font, n, upButton.getX() - 3 - this.font.width(n), maskY + 20, MUTED, false);
		}
		List<net.minecraft.util.FormattedCharSequence> hint = this.font.split(Component.translatable(KEY + "drag"), viewW - 6);
		int hy = viewY + viewH - 3 - hint.size() * 9;
		preview(g, hy - 9);
		for (var line : hint) {
			g.drawCenteredString(this.font, line, viewX + viewW / 2, hy, MUTED);
			hy += 9;
		}
	}

	/** "SUIT  Hal Jordan", the name cut short if it cannot fit. */
	private void heading(GuiGraphics g, String key, Component value, int y, int w) {
		Component head = Component.translatable(KEY + key);
		g.drawString(this.font, head, colX, y + 1, GREEN, false);
		int hw = this.font.width(head) + 6;
		String v = value.getString();
		g.drawString(this.font, this.font.width(v) <= w - hw ? v : this.font.plainSubstrByWidth(v, w - hw - 8) + "...", colX + hw, y + 1, TEXT, false);
	}

	/** The player, wearing the look being put together (whether or not the suit is on right now), turned by dragging. */
	private void preview(GuiGraphics g, int floorY) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) {
			return;
		}
		float bodyRot = p.yBodyRot, bodyRotO = p.yBodyRotO, yRot = p.getYRot(), yRotO = p.yRotO, xRot = p.getXRot(), xRotO = p.xRotO;
		float head = p.yHeadRot, headO = p.yHeadRotO;
		EquipmentSlot[] slots = { EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD };
		ItemStack[] pieces = { new ItemStack(GreenLanternItems.SUIT_BOOTS), new ItemStack(GreenLanternItems.SUIT_LEGGINGS),
				new ItemStack(GreenLanternItems.SUIT_CHESTPLATE), new ItemStack(GreenLanternItems.SUIT_HELMET) };
		ItemStack[] own = new ItemStack[slots.length];
		p.yBodyRot = p.yBodyRotO = p.yRotO = p.yHeadRot = p.yHeadRotO = yaw;
		p.setYRot(yaw);
		p.setXRot(0f);
		p.xRotO = 0f;
		for (int i = 0; i < slots.length; i++) { // only for this draw, straight in the list (no equip sound, nothing sent)
			own[i] = p.getInventory().armor.get(slots[i].getIndex());
			p.getInventory().armor.set(slots[i].getIndex(), pieces[i]);
		}
		Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI), cam = new Quaternionf().rotateX((float) Math.toRadians(-6));
		pose.mul(cam);
		float scale = Math.min((floorY - viewY - 8) / 2.05f, (viewW - 6) / 1.25f);
		g.enableScissor(viewX + 1, viewY + 1, viewX + viewW - 1, viewY + viewH - 1);
		GreenLanternSuitReveal.preview = look;
		try {
			InventoryScreen.renderEntityInInventory(g, viewX + viewW / 2f, floorY, scale / Math.max(0.1f, p.getScale()), new Vector3f(), pose, cam, p);
		} catch (RuntimeException ignored) {
			// a third-party renderer misbehaving must never take the screen down
		} finally {
			GreenLanternSuitReveal.preview = null;
			g.disableScissor();
			for (int i = 0; i < slots.length; i++) {
				p.getInventory().armor.set(slots[i].getIndex(), own[i]);
			}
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

	/** The colour button's middle: the shade from its light to its dark, or (Original) a patch of the suit's own chest. */
	private void swatch(GuiGraphics g, GreenLanternShade s, boolean mask, int x, int y, int w, int h) {
		if (s == GreenLanternShade.ORIGINAL) {
			int src = mask ? look.maskStyle().source().ordinal() : look.suit();
			ResourceLocation tex = GreenLanternSuitTextures.texture(GreenLanternLook.own(src));
			for (int i = 0; i < w; i += 16) { // two texels a tile, front of the chest (or the mask)
				int cut = Math.min(16, w - i);
				g.blit(tex, x + i, y, cut, h, 20, mask ? 11 : 20, cut / 2, h / 2, 64, 64);
			}
			g.renderOutline(x, y, w, h, 0x60FFFFFF);
			return;
		}
		g.fillGradient(x, y, x + w, y + h, 0xFF000000 | GreenLanternShade.rgb(s.hue, s.saturation, Math.min(0.85f, s.lightness * 1.35f)),
				0xFF000000 | GreenLanternShade.rgb(s.hue, s.saturation, s.lightness * 0.8f));
	}

	/** The front of the player's own head at two GUI pixels a texel, wearing {@code l}'s mask (null: bare). */
	private static void face(GuiGraphics g, GreenLanternLook l, int x, int y) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) {
			return;
		}
		RenderSystem.enableBlend();
		ResourceLocation skin = p.getSkin().texture();
		g.blit(skin, x, y, 16, 16, 8, 8, 8, 8, 64, 64);
		g.blit(skin, x, y, 16, 16, 40, 8, 8, 8, 64, 64);
		if (l != null) {
			ResourceLocation mask = GreenLanternSuitTextures.texture(l);
			g.blit(mask, x, y, 16, 16, 8, 8, 8, 8, 64, 64);
			g.blit(mask, x, y, 16, 16, 40, 8, 8, 8, 64, 64);
		}
		RenderSystem.disableBlend();
	}

	/** A front-view paper doll, {@code s} GUI pixels per skin pixel: the player's own skin with the suit's two layers over it. */
	private static void doll(GuiGraphics g, ResourceLocation suit, int x, int y, int s) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) {
			return;
		}
		RenderSystem.enableBlend();
		PlayerSkin skin = p.getSkin();
		boolean slim = skin.model() == PlayerSkin.Model.SLIM;
		layer(g, skin.texture(), x, y, s, slim, false);
		layer(g, skin.texture(), x, y, s, slim, true);
		// the suit is always the wide-armed rig
		layer(g, suit, x, y, s, false, false);
		layer(g, suit, x, y, s, false, true);
		RenderSystem.disableBlend();
	}

	/** One layer of the front faces: head, body, both arms, both legs. {@code outer} picks the overlay UVs. */
	private static void layer(GuiGraphics g, ResourceLocation tex, int x, int y, int s, boolean slim, boolean outer) {
		int aw = slim ? 3 : 4;
		// {dollX, dollY, w, h, u(base), v(base), u(outer), v(outer)}
		int[][] parts = {
				{ 4, 0, 8, 8, 8, 8, 40, 8 },                    // head
				{ 4, 8, 8, 12, 20, 20, 20, 36 },                // body
				{ 4 - aw, 8, aw, 12, 44, 20, 44, 36 },          // right arm (viewer's left)
				{ 12, 8, aw, 12, 36, 52, 52, 52 },              // left arm (viewer's right)
				{ 4, 20, 4, 12, 4, 20, 4, 36 },                 // right leg
				{ 8, 20, 4, 12, 20, 52, 4, 52 } };              // left leg
		for (int[] p : parts) {
			g.blit(tex, x + p[0] * s, y + p[1] * s, p[2] * s, p[3] * s, outer ? p[6] : p[4], outer ? p[7] : p[5], p[2], p[3], 64, 64);
		}
	}

	// ---------------------------------------------------------------- input

	private boolean overView(double x, double y) {
		return !settingsTab && x >= viewX && x < viewX + viewW && y >= viewY && y < viewY + viewH;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && overView(mouseX, mouseY)) {
			turning = true;
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		turning = false;
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
		if (turning) {
			yaw -= (float) dx * 2.2f;
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, dx, dy);
	}

	/** N (Shift + N) again closes, like the inventory key closes the inventory. */
	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (com.projecthero.mod.client.ModKeyBindings.MAX_STEEL_TRANSFORM.matches(keyCode, scanCode)) {
			onClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@FunctionalInterface
	private interface Picture {
		void draw(GuiGraphics g, int x, int y, int w, int h);
	}

	/** One choice: a card with a picture (or its name), lit while it is the one picked. */
	private final class Cell extends AbstractButton {
		private final BooleanSupplier on;
		private final Runnable press;
		private final Picture picture;

		Cell(int x, int y, int w, int h, Component name, BooleanSupplier on, Runnable press, Picture picture) {
			super(x, y, w, h, name);
			this.on = on;
			this.press = press;
			this.picture = picture;
		}

		@Override
		public void onPress() {
			press.run();
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			boolean lit = on.getAsBoolean(), hot = isHoveredOrFocused();
			g.fill(getX(), getY(), getX() + width, getY() + height, lit ? CARD_ON : hot ? CARD_HOVER : CARD);
			if (picture != null) {
				picture.draw(g, getX(), getY(), width, height);
			} else {
				String s = getMessage().getString();
				g.drawCenteredString(font, font.width(s) <= width - 4 ? s : font.plainSubstrByWidth(s, width - 10) + "...", getX() + width / 2,
						getY() + (height - 8) / 2, lit ? GREEN : TEXT);
			}
			g.renderOutline(getX(), getY(), width, height, isFocused() ? 0xFFFFFFFF : lit ? GREEN : hot ? 0xFF3FA862 : GREEN_DIM);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput out) {
			defaultButtonNarrationText(out);
		}
	}
}
