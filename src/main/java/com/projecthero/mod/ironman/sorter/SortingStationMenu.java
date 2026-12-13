package com.projecthero.mod.ironman.sorter;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * v0.14.16: the Stark Sorting Station menu -- the 6x9 store, the player inventory, and the Sort button (menu
 * button id {@value #BUTTON_SORT}, sent with vanilla's container-button packet) and, since v0.14.20, the Tidy
 * button ({@value #BUTTON_TIDY}). v0.14.21 adds the supply column (3 sign slots, 3 chest slots) to the right of
 * the store. Data slots sync the job (running, stacks filed, stacks in the job, containers in range, whether it
 * is a Tidy) and what the room needs (see {@link SortingStationBlockEntity#DATA_COUNT}).
 */
public class SortingStationMenu extends AbstractContainerMenu {
	public static final int BUTTON_SORT = 0;
	/** v0.14.20: re-sort the chests themselves (see {@link SortingStationBlockEntity#startTidy}). */
	public static final int BUTTON_TIDY = 1;
	public static final int ROWS = SortingStationLayout.ROWS;
	/** Y of the first player-inventory row (v0.14.29: 180 -> 140, the status band moved to the right column). */
	public static final int INV_Y = SortingStationLayout.INV_Y;
	/** v0.14.21: the supply column -- x of its first slot, and the y of the sign row and the chest row. */
	public static final int SUPPLY_X = SortingStationLayout.SUPPLY_X;
	public static final int SIGN_Y = SortingStationLayout.SIGN_Y;
	public static final int CHEST_Y = SortingStationLayout.CHEST_Y;
	/** Menu slot index of the first supply slot (after the store). */
	public static final int SUPPLY_START = SortingStationBlockEntity.SIZE;
	private static final int PLAYER_START = SUPPLY_START + SortingStationBlockEntity.SUPPLY_SLOTS;

	private final Container container;
	private final ContainerData data;
	private final ContainerLevelAccess access;

	/** Server side. */
	public SortingStationMenu(int syncId, Inventory playerInv, SortingStationBlockEntity be, ContainerData data) {
		this(syncId, playerInv, be, be.supply(), data, ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()));
		this.pos = be.getBlockPos().immutable();
	}

	/** v0.18.7: the station's position (the search packets name it). */
	private BlockPos pos = BlockPos.ZERO;

	public BlockPos pos() {
		return pos;
	}

	/** Client side (extended screen handler, given the block pos). */
	public SortingStationMenu(int syncId, Inventory playerInv, BlockPos pos) {
		this(syncId, playerInv, resolve(playerInv, pos), new SimpleContainer(SortingStationBlockEntity.SUPPLY_SLOTS),
				new SimpleContainerData(SortingStationBlockEntity.DATA_COUNT),
				ContainerLevelAccess.create(playerInv.player.level(), pos));
		this.pos = pos.immutable();
	}

	private SortingStationMenu(int syncId, Inventory playerInv, Container container, Container supply, ContainerData data,
			ContainerLevelAccess access) {
		super(StarkSorter.STATION_MENU, syncId);
		this.container = container;
		this.data = data;
		this.access = access;
		checkContainerSize(container, SortingStationBlockEntity.SIZE);
		container.startOpen(playerInv.player);

		// v0.14.29: every position comes from SortingStationLayout, the same numbers the screen draws with
		for (int i = 0; i < SortingStationBlockEntity.SIZE; i++) {
			int[] xy = SortingStationLayout.storeSlot(i);
			addSlot(new StoreSlot(this, container, i, xy[0], xy[1]));
		}
		for (int i = 0; i < SortingStationBlockEntity.SUPPLY_SLOTS; i++) {
			boolean sign = i < SortingStationBlockEntity.SIGN_SLOTS;
			int[] xy = SortingStationLayout.supplySlot(i);
			addSlot(new SupplySlot(supply, i, xy[0], xy[1], sign));
		}
		for (int i = 0; i < 36; i++) {
			int[] xy = SortingStationLayout.playerSlot(i);
			// the three rows are inventory 9..35, the hotbar inventory 0..8
			addSlot(new Slot(playerInv, i < 27 ? i + 9 : i - 27, xy[0], xy[1]));
		}
		addDataSlots(data);
	}

	private static Container resolve(Inventory playerInv, BlockPos pos) {
		BlockEntity be = playerInv.player.level().getBlockEntity(pos);
		return be instanceof SortingStationBlockEntity s ? s : new SimpleContainer(SortingStationBlockEntity.SIZE);
	}

	public boolean running() {
		return data.get(0) != 0;
	}

	public int done() {
		return data.get(1);
	}

	public int total() {
		return data.get(2);
	}

	public int containers() {
		return data.get(3);
	}

	/** The current (or last) job was a Tidy. */
	public boolean tidyMode() {
		return data.get(4) != 0;
	}

	/** v0.14.21: chests the player still has to add to the supply. */
	public int chestsShort() {
		return data.get(5);
	}

	/** v0.14.21: signs the player still has to add to the supply. */
	public int signsShort() {
		return data.get(6);
	}

	/** v0.14.21: unlabelled chests (plus chests still to be placed) that need a sign. */
	public int signsNeeded() {
		return data.get(7);
	}

	/** v0.14.21: new chests the room needs for overflow. */
	public int chestsNeeded() {
		return data.get(8);
	}

	/** v0.14.21: unlabelled chests with no free face for a sign. */
	public int noSignFace() {
		return data.get(9);
	}

	/** v0.18.7: the station this menu is bound to (server side; null for a stale client-side menu). */
	public SortingStationBlockEntity station() {
		return container instanceof SortingStationBlockEntity be ? be : null;
	}

	/** v0.18.7: the bot is on a fetch trip (or a fetch-only job is running). */
	public boolean fetching() {
		return data.get(10) != 0;
	}

	/** v0.18.7: fetch jobs waiting (including the one in progress). */
	public int fetchQueued() {
		return data.get(11);
	}

	/**
	 * v0.18.7, client only: while the Search view covers the store, its slots are inactive so they are neither drawn
	 * nor clickable. The server never sets this.
	 */
	private boolean storeHidden;

	public void setStoreHidden(boolean hidden) {
		this.storeHidden = hidden;
	}

	public boolean storeHidden() {
		return storeHidden;
	}

	/** v0.18.7: a store slot that hides while the Search view is open. */
	public static class StoreSlot extends Slot {
		private final SortingStationMenu menu;

		public StoreSlot(SortingStationMenu menu, Container container, int index, int x, int y) {
			super(container, index, x, y);
			this.menu = menu;
		}

		@Override
		public boolean isActive() {
			return !menu.storeHidden;
		}
	}

	/** v0.14.21: a supply slot -- signs only, or chests only. */
	public static class SupplySlot extends Slot {
		private final boolean sign;

		public SupplySlot(Container container, int index, int x, int y, boolean sign) {
			super(container, index, x, y);
			this.sign = sign;
		}

		public boolean isSignSlot() {
			return sign;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return sign ? SorterSupply.isSign(stack) : SorterSupply.isChest(stack);
		}
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if ((id == BUTTON_SORT || id == BUTTON_TIDY) && container instanceof SortingStationBlockEntity be
				&& player instanceof ServerPlayer sp) {
			var status = id == BUTTON_TIDY ? be.startTidy(sp) : be.startSort(sp);
			if (!status.getString().isEmpty()) {
				sp.sendSystemMessage(status);
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, StarkSorter.STATION);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		container.stopOpen(player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (slot == null || !slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack result = stack.copy();
		int store = SortingStationBlockEntity.SIZE;
		if (index < PLAYER_START) {
			// the store or the supply: into the player's inventory
			if (!moveItemStackTo(stack, PLAYER_START, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else {
			// signs and chests go to the supply first, then (whatever is left) into the store
			if (SorterSupply.isSign(stack)) {
				moveItemStackTo(stack, SUPPLY_START, SUPPLY_START + SortingStationBlockEntity.SIGN_SLOTS, false);
			} else if (SorterSupply.isChest(stack)) {
				moveItemStackTo(stack, SUPPLY_START + SortingStationBlockEntity.SIGN_SLOTS, PLAYER_START, false);
			}
			if (!stack.isEmpty() && !moveItemStackTo(stack, 0, store, false) && stack.getCount() == result.getCount()) {
				return ItemStack.EMPTY;
			}
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return result;
	}
}
