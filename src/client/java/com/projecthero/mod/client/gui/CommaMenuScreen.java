package com.projecthero.mod.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.cosmetic.ArmourLookClient;
import com.projecthero.mod.client.flight.FlightSettings;
import com.projecthero.mod.cosmetic.ArmourLook;
import com.projecthero.mod.cosmetic.CosmeticsMod;
import com.projecthero.mod.cosmetic.HeroTitles;
import com.projecthero.mod.cosmetic.HeroTitles.HeroTitle;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

/**
 * The {@code ,} menu. v0.16.2 it was the Flight Mode menu; v0.18.8 (user) it has tabs:
 *
 * <ul>
 *   <li><b>Flight</b> -- unchanged: Regular or Physics flight and the Physics options ({@link FlightSettings}, saved on this
 *       computer).</li>
 *   <li><b>Armour</b> -- how your worn armour looks to everyone: a master visibility slider + Off, and the same per piece, with a live
 *       model preview. Cosmetic only ({@link ArmourLook}; the draft shows at once through {@link ArmourLookClient#preview} and is sent
 *       to the server a few times a second while dragging).</li>
 *   <li><b>Title</b> -- the title in front of your name ({@link HeroTitles}): None or any unlocked title; locked ones greyed with
 *       how to earn them. {@code /champion} toggles the same setting.</li>
 *   <li><b>Waypoints</b> -- v0.18.11: {@link WaypointsPage}.</li>
 *   <li><b>City Map</b> -- v0.18.11, only while in a City: {@link CityMapPage}.</li>
 * </ul>
 * Gold on night blue like the Bifrost and Thor menus; every line of prose is word-wrapped to the panel. Sized for the smallest GUI
 * Minecraft allows at any scale (320 x 240).
 */
public final class CommaMenuScreen extends Screen {
	private static final int MAX_PANEL_W = 312;
	private static final int BUTTON_W = 62;
	private static final int TAB_H = 16;
	/** Content starts this far under the panel top (under the tab strip). */
	private static final int CONTENT = 24;
	private static final int FOOTER = 22;

	private static final int PANEL_TOP = 0xF2141A2E;
	private static final int PANEL_BOTTOM = 0xF20A0D18;
	private static final int GOLD = 0xFFE8C766;
	private static final int GOLD_DIM = 0xFF8C7536;
	private static final int TEXT = 0xFFE8ECF8;
	private static final int MUTED = 0xFF8D94AD;
	private static final int ACTIVE = 0xFF7FD8FF;
	private static final int LOCKED = 0xFF5C6070;
	private static final int ROW_ON = 0x60283A60;
	private static final int ROW_OFF = 0x40181C2C;
	private static final int ROW_HOVER = 0x50303C5C;

	public enum Tab {
		FLIGHT("flight"), ARMOUR("armour"), TITLE("title"), WAYPOINTS("waypoints"), MAP("map");

		final String key;

		Tab(String key) {
			this.key = "screen.projecthero.comma_menu.tab." + key;
		}
	}

	/** The tab the menu opens on: the one you last had open (this session). */
	private static Tab lastTab = Tab.FLIGHT;

	private Tab tab = lastTab;
	/** v0.18.11 (user): waypoints, and the map of the City you are in. */
	private final WaypointsPage waypoints = new WaypointsPage();
	private final CityMapPage map = new CityMapPage();
	private int panelW;
	private int panelH;
	private int textW;

	// ---- Flight
	private List<FormattedCharSequence> intro = List.of();
	private List<FormattedCharSequence> regularText = List.of();
	private List<FormattedCharSequence> physicsText = List.of();
	private Button regularButton;
	private Button physicsButton;
	private Button mouseButton;
	private Button invertButton;
	private Button levelButton;
	private Button cameraButton;
	private int regularH;
	private int physicsH;

	// ---- Armour
	private static final int PREVIEW_W = 92;
	private static final int OFF_W = 40;
	private static final EquipmentSlot[] PIECES = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final ResourceLocation[] EMPTY_SLOT = {InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
			InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};
	private static final String[] PIECE_KEYS = {"helmet", "chestplate", "leggings", "boots"};
	private ArmourLook draft = ArmourLook.DEFAULT;
	private ArmourLook sent = ArmourLook.DEFAULT;
	private int sinceSend;
	private boolean armourOpened;
	private final List<PercentSlider> sliders = new ArrayList<>();
	private Button masterOff;
	private final Button[] pieceOff = new Button[4];
	private List<FormattedCharSequence> armourNote = List.of();
	/** Piece rows spread to fill the panel (which is as tall as the tallest tab). */
	private int pieceGap = 21;

	// ---- Title
	private List<FormattedCharSequence> titleIntro = List.of();
	private static final int TITLE_ROW_H = 30;

	public CommaMenuScreen() {
		super(Component.translatable("screen.projecthero.comma_menu.title"));
		if (tab == Tab.MAP && !CityMapPage.inCity()) {
			tab = lastTab = Tab.WAYPOINTS;
		}
	}

	/** Opens on {@code tab}. */
	public CommaMenuScreen(Tab tab) {
		this();
		this.tab = tab;
		lastTab = tab;
	}

	// ================================================================ layout

	private int left() {
		return (this.width - panelW) / 2;
	}

	private int top() {
		return Math.max(4, (this.height - panelH) / 2);
	}

	private int contentTop() {
		return top() + CONTENT;
	}

	private int regularTop() {
		return contentTop() + intro.size() * 10 + 2;
	}

	private int physicsTop() {
		return regularTop() + regularH + 3;
	}

	private int optionsTop() {
		return physicsTop() + physicsH + 4;
	}

	private int armourRowsTop() {
		return contentTop() + 2;
	}

	private int pieceRowTop(int i) {
		return armourRowsTop() + 26 + i * pieceGap;
	}

	private int armourBlockBottom() {
		return pieceRowTop(3) + 18;
	}

	private int titleRowsTop() {
		return contentTop() + titleIntro.size() * 10 + 4;
	}

	private int titleRowTop(int i) {
		return titleRowsTop() + i * (TITLE_ROW_H + 3);
	}

	private int titleRowCount() {
		return 1 + HeroTitles.ALL.size();
	}

	@Override
	protected void init() {
		panelW = Math.min(MAX_PANEL_W, this.width - 8);
		textW = panelW - 24;
		int rowTextW = panelW - 32;

		// every tab's height is measured so the panel keeps one size when you switch tabs
		intro = this.font.split(Component.translatable("screen.projecthero.flight_mode.intro"), textW);
		regularText = this.font.split(Component.translatable("screen.projecthero.flight_mode.regular.desc"), rowTextW);
		physicsText = this.font.split(Component.translatable("screen.projecthero.flight_mode.physics.desc"), rowTextW);
		regularH = 18 + regularText.size() * 10 + 2;
		physicsH = 18 + physicsText.size() * 10 + 2;
		int flightH = CONTENT + intro.size() * 10 + 2 + regularH + 3 + physicsH + 4 + 12 + 3 * 19 + 2 + FOOTER;

		armourNote = this.font.split(Component.translatable("screen.projecthero.comma_menu.armour.note"), textW);
		int armourH = CONTENT + 2 + 26 + 3 * 21 + 18 + 6 + armourNote.size() * 10 + 2 + FOOTER;

		titleIntro = this.font.split(Component.translatable("screen.projecthero.comma_menu.title.intro"), textW);
		int titleH = CONTENT + titleIntro.size() * 10 + 4 + titleRowCount() * (TITLE_ROW_H + 3) + 4 + 30 + FOOTER;

		panelH = Math.max(flightH, Math.max(armourH, titleH));
		pieceGap = Math.min(30, 21 + (panelH - armourH) / 3);
		if (tab == Tab.MAP) { // the map gets all the room there is
			panelW = Math.min(520, this.width - 8);
			panelH = Math.min(400, this.height - 8);
		}

		sliders.clear();
		switch (tab) {
			case FLIGHT -> initFlight();
			case ARMOUR -> initArmour();
			case TITLE -> {
			}
			case WAYPOINTS -> waypoints.init(this::addRenderableWidget, this::setFocused, this.font, left() + 8, contentTop(), panelW - 16, panelH - CONTENT - FOOTER);
			case MAP -> map.init(this::addRenderableWidget, this.font, left() + 8, contentTop(), panelW - 16, panelH - CONTENT - FOOTER);
		}
		int r = left() + panelW;
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(r - 12 - 52, top() + panelH - 19, 52, 16).build());
	}

	private void switchTab(Tab to) {
		if (to == tab) {
			return;
		}
		if (to == Tab.MAP && !CityMapPage.inCity()) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1f, 0.6f));
			return;
		}
		if (tab == Tab.MAP) {
			map.closed();
		}
		tab = to;
		lastTab = to;
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
		rebuildWidgets();
	}

	private int tabW() {
		return (panelW - 16) / Tab.values().length;
	}

	private Tab tabAt(double mx, double my) {
		int t = top() + 3;
		if (my < t || my >= t + TAB_H) {
			return null;
		}
		int x = left() + 8;
		for (Tab tb : Tab.values()) {
			if (mx >= x && mx < x + tabW() - 2) {
				return tb;
			}
			x += tabW();
		}
		return null;
	}

	// ================================================================ Flight

	private void initFlight() {
		int l = left();
		int r = l + panelW;
		regularButton = addRenderableWidget(Button.builder(Component.empty(), b -> setPhysics(false))
				.bounds(r - 12 - BUTTON_W, regularTop() + 2, BUTTON_W, 14).build());
		physicsButton = addRenderableWidget(Button.builder(Component.empty(), b -> setPhysics(true))
				.bounds(r - 12 - BUTTON_W, physicsTop() + 2, BUTTON_W, 14).build());

		int half = (textW - 4) / 2;
		int y = optionsTop() + 12;
		mouseButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			FlightSettings.setMouseXRolls(!FlightSettings.mouseXRolls());
			refreshFlight();
		}).bounds(l + 12, y, half, 17).build());
		invertButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			FlightSettings.setInvertRoll(!FlightSettings.invertRoll());
			refreshFlight();
		}).bounds(l + 12 + half + 4, y, half, 17).build());
		y += 19;
		levelButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			FlightSettings.setAutoLevel(!FlightSettings.autoLevel());
			refreshFlight();
		}).bounds(l + 12, y, half, 17).build());
		cameraButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			FlightSettings.setCameraRoll(!FlightSettings.cameraRoll());
			refreshFlight();
		}).bounds(l + 12 + half + 4, y, half, 17).build());
		y += 19;
		SensitivitySlider slider = addRenderableWidget(new SensitivitySlider(l + 12, y, textW, 17));
		slider.setTooltip(Tooltip.create(Component.translatable("screen.projecthero.flight_mode.sensitivity.tip")));
		refreshFlight();
	}

	private void setPhysics(boolean on) {
		FlightSettings.setPhysics(on);
		refreshFlight();
	}

	private static Component onOff(String key, boolean on) {
		return Component.translatable(key, on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
	}

	private void refreshFlight() {
		boolean physics = FlightSettings.physics();
		regularButton.setMessage(modeLabel(!physics));
		physicsButton.setMessage(modeLabel(physics));
		regularButton.active = physics;
		physicsButton.active = !physics;
		mouseButton.setMessage(Component.translatable(FlightSettings.mouseXRolls()
				? "screen.projecthero.flight_mode.mouse_roll" : "screen.projecthero.flight_mode.mouse_yaw"));
		mouseButton.setTooltip(Tooltip.create(Component.translatable(FlightSettings.mouseXRolls()
				? "screen.projecthero.flight_mode.mouse_roll.tip" : "screen.projecthero.flight_mode.mouse_yaw.tip")));
		invertButton.setMessage(onOff("screen.projecthero.flight_mode.invert", FlightSettings.invertRoll()));
		invertButton.setTooltip(Tooltip.create(Component.translatable("screen.projecthero.flight_mode.invert.tip")));
		levelButton.setMessage(onOff("screen.projecthero.flight_mode.level", FlightSettings.autoLevel()));
		levelButton.setTooltip(Tooltip.create(Component.translatable("screen.projecthero.flight_mode.level.tip")));
		cameraButton.setMessage(onOff("screen.projecthero.flight_mode.camera", FlightSettings.cameraRoll()));
		cameraButton.setTooltip(Tooltip.create(Component.translatable("screen.projecthero.flight_mode.camera.tip")));
	}

	private static Component modeLabel(boolean selected) {
		return selected
				? Component.translatable("screen.projecthero.flight_mode.selected").withStyle(ChatFormatting.AQUA)
				: Component.translatable("screen.projecthero.flight_mode.use");
	}

	// ================================================================ Armour

	private int controlsLeft() {
		return left() + 10 + PREVIEW_W + 8;
	}

	private int controlsRight() {
		return left() + panelW - 12;
	}

	private void initArmour() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (!armourOpened) {
			draft = player != null ? CosmeticsMod.look(player) : ArmourLook.DEFAULT;
			sent = draft;
			armourOpened = true;
		}
		ArmourLookClient.preview(draft);
		int x0 = controlsLeft();
		int x1 = controlsRight();
		int offX = x1 - OFF_W;

		PercentSlider master = addRenderableWidget(new PercentSlider(x0, armourRowsTop(), offX - 4 - x0, 18,
				"screen.projecthero.comma_menu.armour.master", () -> draft.master(), v -> setDraft(draft.withMaster(v))));
		master.setTooltip(Tooltip.create(Component.translatable("screen.projecthero.comma_menu.armour.master.tip")));
		sliders.add(master);
		masterOff = addRenderableWidget(Button.builder(Component.empty(), b -> setDraft(draft.withOff(ArmourLook.MASTER_BIT, !draft.masterOff())))
				.bounds(offX, armourRowsTop(), OFF_W, 18).build());
		masterOff.setTooltip(Tooltip.create(Component.translatable("screen.projecthero.comma_menu.armour.master_off.tip")));

		for (int i = 0; i < 4; i++) {
			int idx = i;
			int y = pieceRowTop(i);
			PercentSlider s = addRenderableWidget(new PercentSlider(x0 + 20, y, offX - 4 - x0 - 20, 18,
					"screen.projecthero.comma_menu.armour." + PIECE_KEYS[i], () -> draft.piece(idx), v -> setDraft(draft.withPiece(idx, v))));
			s.setTooltip(Tooltip.create(Component.translatable("screen.projecthero.comma_menu.armour.piece.tip")));
			sliders.add(s);
			pieceOff[i] = addRenderableWidget(Button.builder(Component.empty(), b -> setDraft(draft.withOff(idx, !draft.off(idx))))
					.bounds(offX, y, OFF_W, 18).build());
			pieceOff[i].setTooltip(Tooltip.create(Component.translatable("screen.projecthero.comma_menu.armour.piece_off.tip")));
		}
		Button reset = addRenderableWidget(Button.builder(Component.translatable("screen.projecthero.comma_menu.armour.reset"), b -> {
			setDraft(ArmourLook.DEFAULT);
			for (PercentSlider s : sliders) {
				s.sync();
			}
		}).bounds(left() + 12, top() + panelH - 19, 56, 16).build());
		reset.setTooltip(Tooltip.create(Component.translatable("screen.projecthero.comma_menu.armour.reset.tip")));
		refreshArmour();
	}

	private void setDraft(ArmourLook look) {
		draft = look;
		ArmourLookClient.preview(look);
		refreshArmour();
	}

	private void refreshArmour() {
		if (masterOff == null) {
			return;
		}
		boolean allOff = draft.masterOff();
		masterOff.setMessage(offLabel(allOff));
		sliders.get(0).active = !allOff;
		for (int i = 0; i < 4; i++) {
			boolean off = draft.off(i);
			pieceOff[i].setMessage(offLabel(off));
			pieceOff[i].active = !allOff;
			sliders.get(i + 1).active = !allOff && !off;
		}
		for (PercentSlider s : sliders) {
			s.refresh();
		}
	}

	private static Component offLabel(boolean off) {
		return off ? Component.translatable("screen.projecthero.comma_menu.armour.off").withStyle(ChatFormatting.RED)
				: Component.translatable("screen.projecthero.comma_menu.armour.on");
	}

	private void sendLook() {
		if (!draft.equals(sent) && ClientPlayNetworking.canSend(CosmeticsMod.SetArmourLook.TYPE)) {
			ClientPlayNetworking.send(new CosmeticsMod.SetArmourLook(draft));
			sent = draft;
		}
		sinceSend = 0;
	}

	@Override
	public void tick() {
		super.tick();
		if (tab == Tab.WAYPOINTS) {
			waypoints.tick();
		} else if (tab == Tab.MAP && !CityMapPage.inCity()) { // (walked or flew out of it)
			switchTab(Tab.WAYPOINTS);
		}
		// while dragging, a few updates a second (other players see it fade as you drag)
		if (armourOpened && ++sinceSend >= 4 && !draft.equals(sent)) {
			sendLook();
		}
	}

	@Override
	public void removed() {
		if (armourOpened) {
			sendLook();
		}
		ArmourLookClient.preview(null);
		map.closed();
		super.removed();
	}

	// ================================================================ Title

	/** -1 = None, else the index in {@link HeroTitles#ALL}; -2 = no row. */
	private int titleRowAt(double mx, double my) {
		int l = left() + 8;
		int r = left() + panelW - 8;
		if (mx < l || mx >= r) {
			return -2;
		}
		for (int i = 0; i < titleRowCount(); i++) {
			int y = titleRowTop(i);
			if (my >= y && my < y + TITLE_ROW_H) {
				return i - 1;
			}
		}
		return -2;
	}

	private void pickTitle(int index) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) {
			return;
		}
		String id = index < 0 ? "" : HeroTitles.ALL.get(index).id();
		if (index >= 0 && !HeroTitles.ALL.get(index).unlocked().test(p)) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1f, 0.6f));
			return;
		}
		if (ClientPlayNetworking.canSend(CosmeticsMod.SelectTitle.TYPE)) {
			ClientPlayNetworking.send(new CosmeticsMod.SelectTitle(id));
		}
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
	}

	// ================================================================ input

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0) {
			Tab clicked = tabAt(mx, my);
			if (clicked != null) {
				switchTab(clicked);
				return true;
			}
			if (tab == Tab.TITLE) {
				int row = titleRowAt(mx, my);
				if (row > -2) {
					pickTitle(row);
					return true;
				}
			}
		}
		if (tab == Tab.WAYPOINTS && waypoints.clicked(mx, my, button)) {
			return true;
		}
		if (super.mouseClicked(mx, my, button)) {
			return true;
		}
		return tab == Tab.MAP && map.pressed(mx, my, button);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		boolean out = super.mouseReleased(mx, my, button);
		if (tab == Tab.MAP) {
			map.released(mx, my);
		}
		if (tab == Tab.ARMOUR) {
			sendLook();
		}
		return out;
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		return tab == Tab.MAP && map.dragged(dx, dy) || super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		return tab == Tab.MAP && map.scrolled(mx, my, sy) || tab == Tab.WAYPOINTS && waypoints.scrolled(sy) || super.mouseScrolled(mx, my, sx, sy);
	}

	/** {@code ,} again closes it, like the inventory key closes the inventory; Tab / Shift+Tab are left to vanilla focus. */
	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (getFocused() instanceof net.minecraft.client.gui.components.EditBox box && box.isFocused()) { // typing: a comma is a comma
			if (tab == Tab.WAYPOINTS && (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
				waypoints.enter();
				return true;
			}
			return super.keyPressed(keyCode, scanCode, modifiers);
		}
		if (ModKeyBindings.FLIGHT_MODE.matches(keyCode, scanCode)) {
			onClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ================================================================ drawing

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.renderBackground(g, mouseX, mouseY, partialTick);
		int l = left();
		int t = top();
		int r = l + panelW;
		int b = t + panelH;
		g.fill(l - 1, t - 1, r + 1, b + 1, GOLD_DIM);
		g.fillGradient(l, t, r, b, PANEL_TOP, PANEL_BOTTOM);
		g.fill(l + 2, t + 1, r - 2, t + 2, 0x40FFFFFF);
		drawTabs(g, mouseX, mouseY);
		g.fill(l + 8, t + 3 + TAB_H + 1, r - 8, t + 3 + TAB_H + 2, GOLD_DIM);
		g.fill(l + 8, b - FOOTER, r - 8, b - FOOTER + 1, 0x408C7536);
		switch (tab) {
			case FLIGHT -> {
				boolean physics = FlightSettings.physics();
				row(g, l, r, regularTop(), regularH, !physics);
				row(g, l, r, physicsTop(), physicsH, physics);
				int oy = optionsTop();
				g.fill(l + 12, oy + 9, r - 12, oy + 10, GOLD_DIM);
			}
			case ARMOUR -> {
				int px = l + 10;
				int py = armourRowsTop();
				g.fill(px - 1, py - 1, px + PREVIEW_W + 1, armourBlockBottom() + 1, GOLD_DIM);
				g.fillGradient(px, py, px + PREVIEW_W, armourBlockBottom(), 0xFF1C2440, 0xFF0B0F1C);
				g.fill(controlsLeft(), armourRowsTop() + 22, controlsRight(), armourRowsTop() + 23, GOLD_DIM);
				for (int i = 0; i < 4; i++) {
					int y = pieceRowTop(i);
					g.fill(controlsLeft(), y, controlsLeft() + 18, y + 18, 0x80000000);
				}
			}
			case WAYPOINTS -> waypoints.background(g, mouseX, mouseY);
			case MAP -> map.background(g);
			case TITLE -> {
				int hover = titleRowAt(mouseX, mouseY);
				LocalPlayer p = Minecraft.getInstance().player;
				int wearing = p == null ? -1 : HeroTitles.selected(p).map(HeroTitles.ALL::indexOf).orElse(-1);
				for (int i = 0; i < titleRowCount(); i++) {
					int idx = i - 1;
					boolean locked = idx >= 0 && (p == null || !HeroTitles.ALL.get(idx).unlocked().test(p));
					int y = titleRowTop(i);
					boolean on = idx == wearing;
					g.fill(l + 8, y, r - 8, y + TITLE_ROW_H, on ? ROW_ON : hover == idx && !locked ? ROW_HOVER : ROW_OFF);
					g.fill(l + 8, y, l + 10, y + TITLE_ROW_H, on ? ACTIVE : locked ? LOCKED : GOLD_DIM);
				}
			}
		}
	}

	private void drawTabs(GuiGraphics g, int mouseX, int mouseY) {
		int x = left() + 8;
		int y = top() + 3;
		Tab hover = tabAt(mouseX, mouseY);
		for (Tab tb : Tab.values()) {
			int w = tabW() - 2;
			boolean on = tb == tab;
			boolean locked = tb == Tab.MAP && !CityMapPage.inCity();
			g.fill(x, y, x + w, y + TAB_H, on ? ROW_ON : tb == hover ? ROW_HOVER : ROW_OFF);
			if (on) {
				g.fill(x, y + TAB_H - 2, x + w, y + TAB_H, ACTIVE);
			}
			g.drawCenteredString(this.font, Component.translatable(tb.key), x + w / 2, y + 4, locked ? LOCKED : on ? GOLD : tb == hover ? TEXT : MUTED);
			x += tabW();
		}
	}

	private static void row(GuiGraphics g, int l, int r, int y, int h, boolean on) {
		g.fill(l + 8, y, r - 8, y + h, on ? ROW_ON : ROW_OFF);
		g.fill(l + 8, y, l + 10, y + h, on ? ACTIVE : GOLD_DIM);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		int l = left();
		int t = top();
		switch (tab) {
			case FLIGHT -> renderFlight(g, l);
			case ARMOUR -> renderArmour(g, l, mouseX, mouseY);
			case TITLE -> renderTitle(g, l, mouseX, mouseY);
			case WAYPOINTS -> waypoints.render(g, mouseX, mouseY);
			case MAP -> map.render(g, mouseX, mouseY);
		}
		if (tabAt(mouseX, mouseY) == Tab.MAP && !CityMapPage.inCity()) {
			g.renderTooltip(this.font, this.font.split(Component.translatable("screen.projecthero.comma_menu.map.locked"), TooltipWrap.MAX_WIDTH), mouseX, mouseY);
		}
		Component footer = Component.translatable("screen.projecthero." + (tab == Tab.MAP ? "comma_menu.map" : "flight_mode") + ".footer");
		int footerX = tab == Tab.ARMOUR ? l + 12 + 56 + 8 : l + 12;
		int room = l + panelW - 12 - 52 - 6 - footerX;
		if (this.font.width(footer) <= room) {
			g.drawString(this.font, footer, footerX, t + panelH - 15, MUTED, false);
		}
	}

	private void renderFlight(GuiGraphics g, int l) {
		int y = contentTop();
		for (FormattedCharSequence line : intro) {
			g.drawString(this.font, line, l + 12, y, MUTED, false);
			y += 10;
		}
		boolean physics = FlightSettings.physics();
		modeText(g, l, regularTop(), "screen.projecthero.flight_mode.regular", regularText, !physics);
		modeText(g, l, physicsTop(), "screen.projecthero.flight_mode.physics", physicsText, physics);
		g.drawString(this.font, Component.translatable("screen.projecthero.flight_mode.options"), l + 12, optionsTop(),
				physics ? GOLD : GOLD_DIM, false);
	}

	private void modeText(GuiGraphics g, int l, int y, String key, List<FormattedCharSequence> desc, boolean on) {
		g.drawString(this.font, Component.translatable(key), l + 16, y + 5, on ? TEXT : MUTED, false);
		int dy = y + 18;
		for (FormattedCharSequence line : desc) {
			g.drawString(this.font, line, l + 16, dy, on ? 0xFFB8C2DC : 0xFF6A6F80, false);
			dy += 10;
		}
	}

	private void renderArmour(GuiGraphics g, int l, int mouseX, int mouseY) {
		LocalPlayer p = Minecraft.getInstance().player;
		int px = l + 10;
		int py = armourRowsTop();
		int bottom = armourBlockBottom();
		if (p != null) {
			// the model follows the mouse, like the inventory's; it draws with the draft (ArmourLookClient.preview)
			int size = Math.min(46, (bottom - py - 16) / 2);
			InventoryScreen.renderEntityInInventoryFollowsMouse(g, px + 2, py + 2, px + PREVIEW_W - 2, bottom - 12, size, 0.0625f, mouseX, mouseY, p);
		}
		g.drawCenteredString(this.font, Component.translatable("screen.projecthero.comma_menu.armour.preview"), px + PREVIEW_W / 2, bottom - 10, MUTED);

		TextureAtlasSprite[] empty = new TextureAtlasSprite[4];
		for (int i = 0; i < 4; i++) {
			int x = controlsLeft() + 1;
			int y = pieceRowTop(i) + 1;
			ItemStack worn = p == null ? ItemStack.EMPTY : p.getItemBySlot(PIECES[i]);
			if (!worn.isEmpty()) {
				g.renderItem(worn, x, y);
			} else {
				empty[i] = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(EMPTY_SLOT[i]);
				g.blit(x, y, 0, 16, 16, empty[i]);
			}
			if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
				g.renderTooltip(this.font, this.font.split(worn.isEmpty()
						? Component.translatable("screen.projecthero.comma_menu.armour.empty", Component.translatable("screen.projecthero.comma_menu.armour." + PIECE_KEYS[i] + ".name"))
						: worn.getHoverName(), TooltipWrap.MAX_WIDTH), mouseX, mouseY);
			}
		}
		int y = bottom + 6;
		for (FormattedCharSequence line : armourNote) {
			g.drawString(this.font, line, l + 12, y, MUTED, false);
			y += 10;
		}
	}

	private void renderTitle(GuiGraphics g, int l, int mouseX, int mouseY) {
		LocalPlayer p = Minecraft.getInstance().player;
		int y = contentTop();
		for (FormattedCharSequence line : titleIntro) {
			g.drawString(this.font, line, l + 12, y, MUTED, false);
			y += 10;
		}
		int r = l + panelW;
		int wearing = p == null ? -1 : HeroTitles.selected(p).map(HeroTitles.ALL::indexOf).orElse(-1);
		Component name = p == null ? Component.literal("Steve") : p.getName();
		int rowTextW = panelW - 32 - 56;
		for (int i = 0; i < titleRowCount(); i++) {
			int idx = i - 1;
			int ry = titleRowTop(i);
			HeroTitle title = idx >= 0 ? HeroTitles.ALL.get(idx) : null;
			boolean locked = title != null && (p == null || !title.unlocked().test(p));
			boolean on = idx == wearing;
			Component label = title == null ? Component.translatable("screen.projecthero.comma_menu.title.none") : title.label();
			g.drawString(this.font, label, l + 16, ry + 5, locked ? LOCKED : on ? TEXT : 0xFFC8CEE0, false);
			Component sub;
			int subColour;
			if (locked) {
				sub = Component.translatable("screen.projecthero.comma_menu.title.locked", Component.translatable(title.earnKey()));
				subColour = 0xFF6A6F80;
			} else {
				sub = title == null ? Component.translatable("screen.projecthero.comma_menu.title.none.desc", name)
						: Component.translatable(title.formatKey(), Component.empty().withStyle(ChatFormatting.WHITE).append(name)).withStyle(title.colour());
				subColour = 0xFFB8C2DC;
			}
			List<FormattedCharSequence> subLines = this.font.split(sub, rowTextW);
			if (!subLines.isEmpty()) {
				g.drawString(this.font, subLines.get(0), l + 16, ry + 17, subColour, false);
			}
			boolean hovered = mouseX >= l + 8 && mouseX < r - 8 && mouseY >= ry && mouseY < ry + TITLE_ROW_H;
			if (subLines.size() > 1 && hovered) {
				g.renderTooltip(this.font, this.font.split(sub, TooltipWrap.MAX_WIDTH), mouseX, mouseY);
			}
			Component tag = locked ? Component.translatable("screen.projecthero.comma_menu.title.tag_locked")
					: on ? Component.translatable("screen.projecthero.comma_menu.title.tag_wearing")
					: Component.translatable("screen.projecthero.comma_menu.title.tag_wear");
			int tw = this.font.width(tag);
			int tx = r - 14 - tw;
			int ty = ry + (TITLE_ROW_H - 12) / 2;
			g.fill(tx - 4, ty, tx + tw + 4, ty + 12, locked ? 0x60000000 : on ? 0x8040A0D0 : hovered ? 0x80405070 : 0x60303850);
			g.drawString(this.font, tag, tx, ty + 2, locked ? LOCKED : on ? ACTIVE : hovered ? GOLD : TEXT, false);
		}

		// how others see you: a name tag, drawn the way the game draws one (dark plate, white name)
		int py = titleRowTop(titleRowCount()) + 4;
		g.drawString(this.font, Component.translatable("screen.projecthero.comma_menu.title.preview"), l + 12, py, GOLD_DIM, false);
		Component shown = p == null ? name : HeroTitles.titled(p, name).orElse(name);
		int sw = this.font.width(shown);
		int cx = l + panelW / 2;
		int ny = py + 13;
		g.fill(cx - sw / 2 - 2, ny - 1, cx + sw / 2 + 2, ny + 9, 0x40000000);
		g.drawString(this.font, shown, cx - sw / 2, ny, 0xFFFFFFFF, false);
	}

	// ================================================================ widgets

	/** Roll sensitivity, 0.25x to 2x. */
	private static final class SensitivitySlider extends AbstractSliderButton {
		SensitivitySlider(int x, int y, int w, int h) {
			super(x, y, w, h, Component.empty(), toSlider(FlightSettings.rollSensitivity()));
			updateMessage();
		}

		private static double toSlider(float sensitivity) {
			return (sensitivity - FlightSettings.MIN_ROLL_SENSITIVITY)
					/ (FlightSettings.MAX_ROLL_SENSITIVITY - FlightSettings.MIN_ROLL_SENSITIVITY);
		}

		private float sensitivity() {
			float raw = (float) (FlightSettings.MIN_ROLL_SENSITIVITY
					+ this.value * (FlightSettings.MAX_ROLL_SENSITIVITY - FlightSettings.MIN_ROLL_SENSITIVITY));
			return Math.round(raw * 20f) / 20f;
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.translatable("screen.projecthero.flight_mode.sensitivity",
					String.format(Locale.ROOT, "%.2f", sensitivity())));
		}

		@Override
		protected void applyValue() {
			FlightSettings.setRollSensitivity(sensitivity());
		}
	}

	/** 0-100% visibility; shows "Off" while its piece (or all armour) is switched off. */
	private static final class PercentSlider extends AbstractSliderButton {
		private final String key;
		private final IntSupplier get;
		private final IntConsumer set;

		PercentSlider(int x, int y, int w, int h, String key, IntSupplier get, IntConsumer set) {
			super(x, y, w, h, Component.empty(), get.getAsInt() / 100.0);
			this.key = key;
			this.get = get;
			this.set = set;
			updateMessage();
		}

		private int percent() {
			return (int) Math.round(this.value * 100);
		}

		/** Back to the stored value (after Reset). */
		void sync() {
			this.value = get.getAsInt() / 100.0;
			updateMessage();
		}

		void refresh() {
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			Component amount = this.active ? Component.literal(percent() + "%")
					: Component.translatable("screen.projecthero.comma_menu.armour.off");
			setMessage(Component.translatable(key, amount));
		}

		@Override
		protected void applyValue() {
			set.accept(percent());
		}
	}
}
