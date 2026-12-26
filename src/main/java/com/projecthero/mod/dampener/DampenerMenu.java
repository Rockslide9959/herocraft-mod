package com.projecthero.mod.dampener;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** v0.18.11: the Power Dampener's menu: a fuel slot and the switch (button 0). */
public class DampenerMenu extends AbstractContainerMenu {
	public static final int FUEL_X = 17, FUEL_Y = 30, INVENTORY_Y = 104, HEIGHT = 186;

	private final Container container;
	private final ContainerData data;

	public DampenerMenu(int id, Inventory inventory) {
		this(id, inventory, new SimpleContainer(1), new SimpleContainerData(5));
	}

	public DampenerMenu(int id, Inventory inventory, Container container, ContainerData data) {
		super(Dampeners.MENU, id);
		this.container = container;
		this.data = data;
		addSlot(new Slot(container, 0, FUEL_X, FUEL_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return DampenerBlockEntity.fuelOf(stack) > 0;
			}
		});
		for (int r = 0; r < 3; r++) {
			for (int c = 0; c < 9; c++) {
				addSlot(new Slot(inventory, c + r * 9 + 9, 8 + c * 18, INVENTORY_Y + r * 18));
			}
		}
		for (int c = 0; c < 9; c++) {
			addSlot(new Slot(inventory, c, 8 + c * 18, INVENTORY_Y + 58));
		}
		addDataSlots(data);
	}

	public int status() {
		return data.get(0);
	}

	public int secondsLeft() {
		return data.get(1);
	}

	public float health() {
		return data.get(2) / 10f;
	}

	public float maxHealth() {
		return Math.max(1f, data.get(3) / 10f);
	}

	/** Blocks across. */
	public int size() {
		return data.get(4);
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (id == 0 && container instanceof DampenerBlockEntity be && !PowersOff.cuffed(player)) {
			be.flip(!be.isOn());
			return true;
		}
		return false;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem(), copy = stack.copy();
		if (!(index == 0 ? moveItemStackTo(stack, 1, slots.size(), true) : DampenerBlockEntity.fuelOf(stack) > 0 && moveItemStackTo(stack, 0, 1, false))) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return copy;
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}
}
