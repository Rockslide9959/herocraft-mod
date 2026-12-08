package com.projecthero.mod.client.saiyan;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.client.gui.VanillaMenu;
import com.projecthero.mod.saiyan.beacon.KiBeacons;
import com.projecthero.mod.saiyan.item.SaiyanItems;
import com.projecthero.mod.saiyan.network.KiBeaconNamePayload;
import com.projecthero.mod.saiyan.network.KiMenuPayload;
import com.projecthero.mod.saiyan.network.KiTravelPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import org.lwjgl.glfw.GLFW;

/**
 * X held: where Instant Transmission can go. One row for each squadmate and Ki Beacon, with its dimension and distance. A greyed row says
 * why when pointed at; one with no air has to be clicked twice. The server re-checks the pick.
 */
public final class KiTransmissionScreen extends Screen {
	private static final int W = 236, ROW = 26, PAD = 8;
	private static final ResourceLocation BUTTON = ResourceLocation.withDefaultNamespace("widget/button");
	private static final ResourceLocation BUTTON_OVER = ResourceLocation.withDefaultNamespace("widget/button_highlighted");
	private static final ResourceLocation BUTTON_OFF = ResourceLocation.withDefaultNamespace("widget/button_disabled");
	private static final int GREY = 0xFFA0A0A0, YELLOW = 0xFFFFE066;

	private final KiMenuPayload menu;
	private final long opened = System.currentTimeMillis();
	private final VanillaMenu.Scroll scroll = new VanillaMenu.Scroll(ROW, ROW);

	private int left, top, height0;
	/** The airless row clicked once. */
	private String warned = "";

	KiTransmissionScreen(KiMenuPayload menu) {
		super(Component.translatable("screen.projecthero.transmit.title"));
		this.menu = menu;
	}

	static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(KiMenuPayload.TYPE, (payload, context) -> context.client().execute(() -> {
			if (context.client().screen == null) {
				context.client().setScreen(new KiTransmissionScreen(payload));
			}
		}));
		ClientPlayNetworking.registerGlobalReceiver(KiBeaconNamePayload.TYPE,
				(payload, context) -> context.client().execute(() -> context.client().setScreen(new Naming(payload))));
	}

	private int cooldown() {
		return (int) Math.max(0L, (menu.cooldown() * 50L - (System.currentTimeMillis() - opened) + 999L) / 1000L);
	}

	private Component status() {
		int wait = cooldown();
		return !menu.blocked().isEmpty() ? Component.translatable(menu.blocked())
				: wait > 0 ? Component.translatable("message.projecthero.saiyan.transmit.wait", wait)
						: Component.translatable(menu.entries().isEmpty() ? "screen.projecthero.transmit.none" : "screen.projecthero.transmit.hint");
	}

	@Override
	protected void init() {
		int rows = Math.max(2, Math.min(Math.max(2, menu.entries().size()), Math.max(2, (height - 90) / ROW)));
		height0 = 22 + rows * ROW + 30;
		left = (width - W) / 2;
		top = Math.max(2, (height - height0) / 2);
		scroll.layout(left + PAD, top + 20, left + W - PAD - VanillaMenu.TRACK_W - 4, top + 20 + rows * ROW, left + W - PAD - VanillaMenu.TRACK_W);
		scroll.content(menu.entries().size() * ROW);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
		super.renderBackground(g, mx, my, partial);
		VanillaMenu.panel(g, left, top, W, height0);
	}

	private int rowAt(double mx, double my) {
		int i = scroll.inView(mx, my) ? (int) ((my - scroll.viewY0() + scroll.offset()) / ROW) : -1;
		return i < menu.entries().size() ? i : -1;
	}

	private boolean usable(KiMenuPayload.Entry e) {
		return menu.blocked().isEmpty() && e.blocked().isEmpty() && cooldown() == 0;
	}

	static Component dimension(String id) {
		String path = id.substring(id.indexOf(':') + 1);
		StringBuilder nice = new StringBuilder();
		for (String word : path.split("[_/]")) {
			if (!word.isEmpty()) {
				nice.append(nice.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
			}
		}
		return Component.translatableWithFallback("screen.projecthero.transmit.dim." + path, nice.toString());
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float partial) {
		super.render(g, mx, my, partial);
		g.drawString(font, title, left + PAD, top + 7, VanillaMenu.LABEL, false);
		int over = rowAt(mx, my);
		scroll.beginClip(g);
		for (int i = 0; i < menu.entries().size(); i++) {
			int y = scroll.viewY0() + i * ROW - scroll.offset();
			if (y + ROW > scroll.viewY0() && y < scroll.viewY1()) {
				row(g, menu.entries().get(i), scroll.viewX0(), y, scroll.viewX1() - scroll.viewX0(), i == over);
			}
		}
		scroll.endClip(g);
		scroll.render(g);
		List<FormattedCharSequence> foot = font.split(status(), W - PAD * 2);
		for (int i = 0; i < Math.min(2, foot.size()); i++) {
			g.drawString(font, foot.get(i), left + PAD, scroll.viewY1() + 6 + i * 10, VanillaMenu.LABEL, false);
		}
		if (over >= 0) {
			KiMenuPayload.Entry e = menu.entries().get(over);
			List<Component> tip = new ArrayList<>();
			if (!e.blocked().isEmpty()) {
				tip.add(Component.translatable(e.blocked()));
			} else if (e.airless()) {
				tip.add(Component.translatable("message.projecthero.saiyan.transmit.no_air"));
			}
			if (!tip.isEmpty()) {
				g.renderTooltip(font, VanillaMenu.tooltip(font, tip), mx, my);
			}
		}
	}

	private void row(GuiGraphics g, KiMenuPayload.Entry e, int x, int y, int w, boolean over) {
		boolean on = usable(e);
		g.blitSprite(!on ? BUTTON_OFF : over ? BUTTON_OVER : BUTTON, x, y, w, ROW - 2);
		if (e.mate()) {
			PlayerInfo info = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(UUID.fromString(e.id().substring(2)));
			if (info != null) {
				PlayerFaceRenderer.draw(g, info.getSkin(), x + 5, y + 4, 16);
			}
		} else {
			g.renderItem(new ItemStack(SaiyanItems.KI_BEACON_ITEM), x + 5, y + 4);
		}
		int tx = x + 26, tw = w - 31;
		Component name = e.owner().isEmpty() ? Component.literal(e.name()) : Component.translatable("screen.projecthero.transmit.owned", e.name(), e.owner());
		line(g, name, tx, y + 3, tw, on ? 0xFFFFFFFF : GREY);
		if (warned.equals(e.id())) {
			line(g, Component.translatable("screen.projecthero.transmit.sure"), tx, y + 13, tw, YELLOW);
		} else {
			Component where = dimension(e.dim());
			line(g, e.distance() < 0 ? where : Component.translatable("screen.projecthero.transmit.where", where, e.distance()), tx, y + 13, tw,
					!on ? GREY : e.airless() ? YELLOW : 0xFFD8D8D8);
		}
	}

	private void line(GuiGraphics g, Component text, int x, int y, int w, int colour) {
		String s = text.getString();
		g.drawString(font, font.width(s) <= w ? s : font.plainSubstrByWidth(s, w - font.width("...")) + "...", x, y, colour, true);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (scroll.mouseClicked(mx, my, button)) {
			return true;
		}
		int i = button == 0 ? rowAt(mx, my) : -1;
		if (i < 0 || !usable(menu.entries().get(i))) {
			return super.mouseClicked(mx, my, button);
		}
		KiMenuPayload.Entry e = menu.entries().get(i);
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
		if (e.airless() && !warned.equals(e.id())) {
			warned = e.id();
			return true;
		}
		ClientPlayNetworking.send(new KiTravelPayload(e.id(), e.airless()));
		onClose();
		return true;
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		return scroll.mouseDragged(mx, my, button) || super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		return scroll.mouseReleased(button) || super.mouseReleased(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double dx, double dy) {
		return scroll.mouseScrolled(Math.signum(dy)) || super.mouseScrolled(mx, my, dx, dy);
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (scroll.keyPressed(key, ROW)) {
			return true;
		}
		if (minecraft.options.keyInventory.matches(key, scan)) {
			onClose();
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** A Ki Beacon's name: just placed, or right-clicked by its owner. */
	static final class Naming extends Screen {
		private final KiBeaconNamePayload beacon;
		private EditBox box;

		Naming(KiBeaconNamePayload beacon) {
			super(Component.translatable(beacon.fresh() ? "screen.projecthero.ki_beacon.new" : "screen.projecthero.ki_beacon.rename"));
			this.beacon = beacon;
		}

		@Override
		protected void init() {
			int x = width / 2 - 90, y = height / 2 - 34;
			String typed = box == null ? beacon.name() : box.getValue();
			box = new EditBox(font, x + 10, y + 22, 160, 18, title);
			box.setMaxLength(KiBeacons.MAX_NAME);
			box.setValue(typed);
			box.setHighlightPos(0);
			addRenderableWidget(box);
			setInitialFocus(box);
			addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> done()).bounds(x + 10, y + 46, 78, 18).build());
			addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(x + 92, y + 46, 78, 18).build());
		}

		private void done() {
			ClientPlayNetworking.send(new KiBeaconNamePayload(beacon.pos(), box.getValue(), false));
			onClose();
		}

		@Override
		public boolean keyPressed(int key, int scan, int mods) {
			if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
				done();
				return true;
			}
			return super.keyPressed(key, scan, mods);
		}

		@Override
		public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
			super.renderBackground(g, mx, my, partial);
			VanillaMenu.panel(g, width / 2 - 90, height / 2 - 34, 180, 72);
		}

		@Override
		public void render(GuiGraphics g, int mx, int my, float partial) {
			super.render(g, mx, my, partial);
			g.drawString(font, title, width / 2 - 80, height / 2 - 26, VanillaMenu.LABEL, false);
		}

		@Override
		public boolean isPauseScreen() {
			return false;
		}
	}
}
