package com.projecthero.mod.client.dampener;

import com.projecthero.mod.client.powerarmour.GuiBits;
import com.projecthero.mod.dampener.DampenerBlockEntity;
import com.projecthero.mod.dampener.DampenerMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** v0.18.11: the Power Dampener: fuel, how long it lasts, its health, and the switch. */
public class DampenerScreen extends AbstractContainerScreen<DampenerMenu> {
	private static final String KEY = "projecthero.dampener.menu.";
	private static final int VIOLET = 0xFFA35CFF, X = 44, W = 124;
	private Button flip;

	public DampenerScreen(DampenerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 176;
		imageHeight = DampenerMenu.HEIGHT;
		inventoryLabelY = imageHeight - 94;
	}

	@Override
	protected void init() {
		super.init();
		flip = addRenderableWidget(Button.builder(Component.empty(), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0))
				.bounds(leftPos + X, topPos + 66, W, 20).build());
		containerTick();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		flip.setMessage(Component.translatable(KEY + (menu.status() == DampenerBlockEntity.OFF ? "switch_on" : "switch_off")));
	}

	@Override
	protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
		int x = leftPos, y = topPos;
		GuiBits.panel(g, x, y, imageWidth, imageHeight);
		GuiBits.slot(g, x + DampenerMenu.FUEL_X, y + DampenerMenu.FUEL_Y);
		boolean on = menu.status() == DampenerBlockEntity.RUNNING;
		// a lamp under the fuel
		GuiBits.inset(g, x + DampenerMenu.FUEL_X + 4, y + 52, 8, 8, on ? VIOLET : 0xFF2B2B33);
		if (on && minecraft.level != null && minecraft.level.getGameTime() / 10 % 2 == 0) {
			g.fill(x + DampenerMenu.FUEL_X + 6, y + 54, x + DampenerMenu.FUEL_X + 10, y + 58, 0xFFE6D2FF);
		}
		GuiBits.bar(g, x + X, y + 54, W, 6, menu.health() / menu.maxHealth(), menu.health() < menu.maxHealth() * 0.35f ? 0xFFD0453A : 0xFF5BD66A);
		for (int r = 0; r < 4; r++) {
			for (int c = 0; c < 9; c++) {
				GuiBits.slot(g, x + 8 + c * 18, y + DampenerMenu.INVENTORY_Y + (r == 3 ? 58 : r * 18));
			}
		}
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		super.renderLabels(g, mouseX, mouseY);
		int s = menu.secondsLeft();
		Component status = switch (menu.status()) {
			case DampenerBlockEntity.RUNNING -> Component.translatable(KEY + "running", menu.size());
			case DampenerBlockEntity.NO_FUEL -> Component.translatable(KEY + "no_fuel");
			default -> Component.translatable(KEY + "off", menu.size());
		};
		GuiBits.wrapped(g, font, status, X, 19, W, menu.status() == DampenerBlockEntity.NO_FUEL ? 0xFF9A3324 : GuiBits.TEXT, false);
		String time = s >= 3600 ? s / 3600 + " h " + s % 3600 / 60 + " min" : s >= 60 ? s / 60 + " min " + s % 60 + " s" : s + " s";
		g.drawString(font, font.plainSubstrByWidth(Component.translatable(KEY + "fuel", time).getString(), W), X, 41, GuiBits.TEXT, false);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		renderTooltip(g, mouseX, mouseY);
		int mx = mouseX - leftPos, my = mouseY - topPos;
		Component tip = null;
		if (mx >= X && mx < X + W && my >= 53 && my < 61) {
			tip = Component.translatable(KEY + "health", Math.round(menu.health()), Math.round(menu.maxHealth()));
		} else if (mx >= DampenerMenu.FUEL_X && mx < DampenerMenu.FUEL_X + 16 && my >= DampenerMenu.FUEL_Y && my < DampenerMenu.FUEL_Y + 16 && !menu.getSlot(0).hasItem()) {
			tip = Component.translatable(KEY + "fuel_slot");
		}
		if (tip != null && menu.getCarried().isEmpty()) {
			g.renderTooltip(font, font.split(tip, 170), mouseX, mouseY);
		}
	}
}
