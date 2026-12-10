package com.projecthero.mod.client.backpack;

import java.util.List;

import com.projecthero.mod.backpack.BackpackMenu;
import com.projecthero.mod.client.ModKeyBindings;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * v0.17.5 backpacks: the open backpack -- vanilla's chest screen, as many rows as the tier has, the player's inventory below.
 * The backpack's own slot is shaded (it cannot be moved while open), the top right reads how many slots are in use, and the
 * Open Backpack key closes it again.
 *
 * <p>v0.18.3: a side panel to the right of the chest holds the <b>Equip on back</b> button (opened from the inventory) or
 * <b>Take off</b> (opened from the back), the bed slot, and <b>Lay out bedroll</b> once a bed is in it. The panel is as wide as
 * its longest button label needs (so a longer translation never spills), and the hint under the bed slot wraps to the panel.
 */
public class BackpackScreen extends AbstractContainerScreen<BackpackMenu> {
	private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
	/** The side panel's left edge, relative to the chest's (2 px gap). */
	private static final int PANEL_X = 178;
	private static final int PANEL_PAD = 7;
	private static final int MIN_PANEL_W = 92;
	private static final int BUTTON_H = 20;
	private static final int EQUIP_Y = 7;
	private static final int BED_LABEL_Y = BackpackMenu.BED_SLOT_Y - 11;
	private static final int BEDROLL_Y = BackpackMenu.BED_SLOT_Y + 22;
	private static final int HINT_Y = BEDROLL_Y + BUTTON_H + 5;

	private final int rows;
	private int panelW = MIN_PANEL_W;
	private Button equipButton;
	private Button bedrollButton;

	public BackpackScreen(BackpackMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		rows = menu.rows();
		imageHeight = 114 + rows * 18;
		inventoryLabelY = imageHeight - 94;
	}

	private Component equipLabel() {
		return Component.translatable(menu.fromBack() ? "container.projecthero.backpack.take_off" : "container.projecthero.backpack.equip");
	}

	private static Component bedrollLabel() {
		return Component.translatable("container.projecthero.backpack.bedroll");
	}

	@Override
	protected void init() {
		Component equip = equipLabel();
		Component bedroll = bedrollLabel();
		int widest = Math.max(font.width(equip), font.width(bedroll));
		panelW = Math.max(MIN_PANEL_W, widest + 12 + PANEL_PAD * 2);
		super.init();
		// centre chest + panel together
		leftPos = (width - (PANEL_X + panelW)) / 2;
		int bw = panelW - PANEL_PAD * 2;
		int px = leftPos + PANEL_X + PANEL_PAD;
		equipButton = addRenderableWidget(Button.builder(equip, b -> press(menu.fromBack() ? BackpackMenu.BUTTON_TAKE_OFF : BackpackMenu.BUTTON_EQUIP))
				.bounds(px, topPos + EQUIP_Y, bw, BUTTON_H)
				.tooltip(Tooltip.create(Component.translatable(menu.fromBack() ? "container.projecthero.backpack.take_off.tip"
						: "container.projecthero.backpack.equip.tip")))
				.build());
		bedrollButton = addRenderableWidget(Button.builder(bedroll, b -> press(BackpackMenu.BUTTON_BEDROLL))
				.bounds(px, topPos + BEDROLL_Y, bw, BUTTON_H)
				.tooltip(Tooltip.create(Component.translatable("container.projecthero.backpack.bedroll.tip")))
				.build());
		bedrollButton.visible = !menu.bed().isEmpty();
	}

	private void press(int id) {
		if (minecraft != null && minecraft.gameMode != null) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
		}
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (bedrollButton != null) {
			bedrollButton.visible = !menu.bed().isEmpty();
		}
	}

	private List<FormattedCharSequence> hintLines() {
		Component hint = Component.translatable(menu.bed().isEmpty() ? "container.projecthero.backpack.bed_empty"
				: "container.projecthero.backpack.bed_ready");
		return font.split(hint, panelW - PANEL_PAD * 2);
	}

	private int panelH() {
		int h = HINT_Y + hintLines().size() * 9 + PANEL_PAD;
		return Math.max(h, rows * 18 + 17);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		if (bedrollButton != null) {
			bedrollButton.visible = !menu.bed().isEmpty();
		}
		super.render(g, mouseX, mouseY, partial);
		// the backpack itself: shaded, it stays put while it is open
		for (Slot s : menu.slots) {
			if (s.container instanceof Inventory && s.getContainerSlot() == menu.invSlot()) {
				g.fill(leftPos + s.x, topPos + s.y, leftPos + s.x + 16, topPos + s.y + 16, 400, 0xA0101010);
			}
		}
		renderTooltip(g, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
		int x = leftPos;
		int y = topPos;
		g.blit(CHEST, x, y, 0, 0, imageWidth, rows * 18 + 17);
		g.blit(CHEST, x, y + rows * 18 + 17, 0, 126, imageWidth, 96);
		drawPanel(g, x + PANEL_X, y, panelW, panelH());
		int sx = x + BackpackMenu.BED_SLOT_X;
		int sy = y + BackpackMenu.BED_SLOT_Y;
		// a vanilla slot frame
		g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF373737);
		g.fill(sx, sy, sx + 17, sy + 17, 0xFFFFFFFF);
		g.fill(sx, sy, sx + 16, sy + 16, 0xFF8B8B8B);
		if (menu.bed().isEmpty()) {
			// a faded bed shows what goes here
			g.renderFakeItem(new ItemStack(Items.WHITE_BED), sx, sy);
			g.fill(sx, sy, sx + 16, sy + 16, 200, 0xB08B8B8B);
		}
	}

	/** A vanilla-looking raised panel: black outline, white top-left bevel, dark bottom-right bevel. */
	private static void drawPanel(GuiGraphics g, int x, int y, int w, int h) {
		g.fill(x + 1, y, x + w - 1, y + h, 0xFF000000);
		g.fill(x, y + 1, x + w, y + h - 1, 0xFF000000);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C6C6);
		g.fill(x + 1, y + 1, x + w - 3, y + 3, 0xFFFFFFFF);
		g.fill(x + 1, y + 1, x + 3, y + h - 3, 0xFFFFFFFF);
		g.fill(x + 3, y + h - 3, x + w - 1, y + h - 1, 0xFF555555);
		g.fill(x + w - 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		super.renderLabels(g, mouseX, mouseY);
		int used = 0;
		int size = menu.container().getContainerSize();
		for (int i = 0; i < size; i++) {
			if (!menu.container().getItem(i).isEmpty()) {
				used++;
			}
		}
		Component fill = Component.translatable("container.projecthero.backpack.fill", used, size).withStyle(used >= size ? ChatFormatting.RED : ChatFormatting.DARK_GRAY);
		g.drawString(font, fill, imageWidth - 8 - font.width(fill), titleLabelY, 0x404040, false);
		// the side panel: "Bed" beside the slot, the hint wrapped under the bedroll button
		int px = PANEL_X + PANEL_PAD;
		g.drawString(font, Component.translatable("container.projecthero.backpack.bed"), px, BED_LABEL_Y, 0x404040, false);
		int hy = menu.bed().isEmpty() ? BEDROLL_Y : HINT_Y;
		for (FormattedCharSequence line : hintLines()) {
			g.drawString(font, line, px, hy, 0x555555, false);
			hy += 9;
		}
	}

	@Override
	protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
		boolean inPanel = mouseX >= left + PANEL_X && mouseX < left + PANEL_X + panelW && mouseY >= top && mouseY < top + panelH();
		return !inPanel && super.hasClickedOutside(mouseX, mouseY, left, top, button);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (ModKeyBindings.OPEN_BACKPACK.matches(keyCode, scanCode)) {
			onClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}
}
