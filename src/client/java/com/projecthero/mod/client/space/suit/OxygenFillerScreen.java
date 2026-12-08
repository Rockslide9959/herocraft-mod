package com.projecthero.mod.client.space.suit;

import com.projecthero.mod.client.powerarmour.GuiBits;
import com.projecthero.mod.space.filler.OxygenFillerBlockEntity;
import com.projecthero.mod.space.filler.OxygenFillerMenu;
import com.projecthero.mod.space.item.OxygenTankItem;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** v0.18.2: the Oxygen Filler: fuel, the air store as a glass column, the four tanks with a level under each, one line of status. */
public class OxygenFillerScreen extends AbstractContainerScreen<OxygenFillerMenu> {
	private static final int STORE_X = 55, STORE_Y = 20, STORE_W = 16, STORE_H = 44, AIR = 0xFF4FC9D8;
	private static final String KEY = "block.projecthero.oxygen_filler.";

	public OxygenFillerScreen(OxygenFillerMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		this.imageWidth = 176;
		this.imageHeight = OxygenFillerMenu.HEIGHT;
		this.inventoryLabelY = imageHeight - 94;
	}

	@Override
	protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
		int x = leftPos, y = topPos;
		GuiBits.panel(g, x, y, imageWidth, imageHeight);
		GuiBits.slot(g, x + OxygenFillerMenu.FUEL_X, y + OxygenFillerMenu.FUEL_Y);
		boolean on = menu.status() == OxygenFillerBlockEntity.PUMPING;
		long t = minecraft.level == null ? 0 : minecraft.level.getGameTime();
		// pipes: fuel to store, store to tanks, with bubbles running along while the pump works
		pipe(g, x + 36, y + 37, STORE_X - 37, on, t);
		pipe(g, x + STORE_X + STORE_W + 1, y + 37, OxygenFillerMenu.TANK_X - STORE_X - STORE_W - 3, menu.store() > 0 && pouring(), t);
		// the store: a glass column with a mark at each tank's worth
		GuiBits.inset(g, x + STORE_X, y + STORE_Y, STORE_W, STORE_H, 0xFF20282C);
		int h = Math.round((STORE_H - 2) * menu.store() / (float) OxygenFillerBlockEntity.STORE), b = y + STORE_Y + STORE_H - 1;
		if (h > 0) {
			g.fill(x + STORE_X + 1, b - h, x + STORE_X + STORE_W - 1, b, AIR);
			g.fill(x + STORE_X + 1, b - h, x + STORE_X + STORE_W - 1, b - h + 1, 0xFFC8F6FA);
			g.fill(x + STORE_X + 3, b - h + 1, x + STORE_X + 5, b, 0x50FFFFFF);
			for (int i = 0; on && i < 3; i++) {
				int by = (int) ((t + i * 9) % 27) * h / 27, bx = x + STORE_X + 5 + i * 3;
				g.fill(bx, b - by - 1, bx + 1, b - by, 0xD0FFFFFF);
			}
		}
		for (int i = 1; i < 3; i++) {
			int my = b - (STORE_H - 2) * i / 3;
			g.fill(x + STORE_X + STORE_W - 6, my, x + STORE_X + STORE_W - 1, my + 1, 0xFFB9BDBE);
		}
		for (int i = 0; i < OxygenFillerBlockEntity.TANKS; i++) {
			int sx = x + OxygenFillerMenu.TANK_X + i * 18;
			GuiBits.slot(g, sx, y + OxygenFillerMenu.TANK_Y);
			ItemStack tank = menu.getSlot(i).getItem();
			float f = OxygenTankItem.charge(tank) / (float) OxygenTankItem.CAPACITY;
			GuiBits.bar(g, sx - 1, y + OxygenFillerMenu.TANK_Y + 19, 18, 5, tank.isEmpty() ? 0f : f, f >= 1f ? 0xFF5BD66A : AIR);
		}
		for (int r = 0; r < 4; r++) {
			for (int c = 0; c < 9; c++) {
				GuiBits.slot(g, x + 8 + c * 18, y + OxygenFillerMenu.INVENTORY_Y + (r == 3 ? 58 : r * 18));
			}
		}
	}

	private boolean pouring() {
		for (int i = 0; i < OxygenFillerBlockEntity.TANKS; i++) {
			ItemStack s = menu.getSlot(i).getItem();
			if (!s.isEmpty() && OxygenTankItem.charge(s) < OxygenTankItem.CAPACITY) {
				return true;
			}
		}
		return false;
	}

	private static void pipe(GuiGraphics g, int x, int y, int w, boolean flow, long t) {
		g.fill(x, y, x + w, y + 5, 0xFF373737);
		g.fill(x, y + 1, x + w, y + 4, 0xFFB5683F);
		g.fill(x, y + 1, x + w, y + 2, 0xFFE09A6C);
		for (int i = (int) (t / 2 % 6); flow && i < w; i += 6) {
			g.fill(x + i, y + 2, Math.min(x + i + 2, x + w), y + 3, 0xFFC8F6FA);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		super.renderLabels(g, mouseX, mouseY);
		Component status = Component.translatable(KEY + switch (menu.status()) {
			case OxygenFillerBlockEntity.FULL -> "status.full";
			case OxygenFillerBlockEntity.PUMPING -> "status.pumping";
			case OxygenFillerBlockEntity.NO_AIR -> "status.no_air";
			default -> "status.no_fuel";
		});
		int colour = menu.status() >= OxygenFillerBlockEntity.NO_FUEL ? 0xFF9A3324 : 0xFF2C6F3A;
		GuiBits.wrapped(g, font, status, 8, 69, imageWidth - 16, colour, false);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		super.render(g, mouseX, mouseY, partial);
		renderTooltip(g, mouseX, mouseY);
		int mx = mouseX - leftPos, my = mouseY - topPos;
		Component tip = null;
		if (mx >= STORE_X && mx < STORE_X + STORE_W && my >= STORE_Y && my < STORE_Y + STORE_H) {
			tip = Component.translatable(KEY + "store", tanks(menu.store() * 10 / OxygenTankItem.CAPACITY), OxygenFillerBlockEntity.STORE / OxygenTankItem.CAPACITY);
		} else if (mx >= OxygenFillerMenu.FUEL_X && mx < OxygenFillerMenu.FUEL_X + 16 && my >= OxygenFillerMenu.FUEL_Y && my < OxygenFillerMenu.FUEL_Y + 16
				&& !menu.getSlot(OxygenFillerBlockEntity.FUEL).hasItem()) {
			tip = Component.translatable(KEY + "fuel", tanks(menu.fuelTenths()));
		}
		if (tip != null && menu.getCarried().isEmpty()) {
			g.renderTooltip(font, font.split(tip, 170), mouseX, mouseY);
		}
	}

	private static String tanks(int tenths) {
		return tenths % 10 == 0 ? String.valueOf(tenths / 10) : tenths / 10 + "." + tenths % 10;
	}
}
