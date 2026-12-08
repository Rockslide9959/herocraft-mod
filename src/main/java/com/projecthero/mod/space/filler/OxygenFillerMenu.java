package com.projecthero.mod.space.filler;

import com.projecthero.mod.space.SpaceItems;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** v0.18.2: the Oxygen Filler's menu: the fuel on the left, the store's gauge in the middle, the four tanks on the right. */
public class OxygenFillerMenu extends AbstractContainerMenu {
	public static final int FUEL_X = 17, FUEL_Y = 30, TANK_X = 94, TANK_Y = 30, INVENTORY_Y = 104, HEIGHT = 186;

	private final Container container;
	private final ContainerData data;

	public OxygenFillerMenu(int id, Inventory inventory) {
		this(id, inventory, new SimpleContainer(5), new SimpleContainerData(3));
	}

	public OxygenFillerMenu(int id, Inventory inventory, Container container, ContainerData data) {
		super(OxygenFiller.MENU, id);
		this.container = container;
		this.data = data;
		for (int i = 0; i < OxygenFillerBlockEntity.TANKS; i++) {
			addSlot(new Slot(container, i, TANK_X + i * 18, TANK_Y) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return stack.is(SpaceItems.OXYGEN_TANK);
				}
			});
		}
		addSlot(new Slot(container, OxygenFillerBlockEntity.FUEL, FUEL_X, FUEL_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return OxygenFillerBlockEntity.isFuel(stack);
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

	/** Ticks of air in the store. */
	public int store() {
		return data.get(0);
	}

	/** Tenths of a tank the loaded fuel still pumps. */
	public int fuelTenths() {
		return data.get(1);
	}

	public int status() {
		return data.get(2);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem(), copy = stack.copy();
		boolean moved = index < 5 ? moveItemStackTo(stack, 5, slots.size(), true)
				: stack.is(SpaceItems.OXYGEN_TANK) ? moveItemStackTo(stack, 0, OxygenFillerBlockEntity.TANKS, false)
						: OxygenFillerBlockEntity.isFuel(stack) && moveItemStackTo(stack, OxygenFillerBlockEntity.FUEL, OxygenFillerBlockEntity.FUEL + 1, false);
		if (!moved) {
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
