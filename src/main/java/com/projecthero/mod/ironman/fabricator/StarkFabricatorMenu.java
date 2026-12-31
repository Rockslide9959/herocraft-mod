package com.projecthero.mod.ironman.fabricator;

import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.item.BlueprintItem;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The Stark Workbench (ex-Fabricator) container menu: the material tray (21), 1 blueprint slot, 4 output slots and the
 * shelf of made parts (21, take only), plus the player inventory. The shelf lies in the same place as the tray: the screen
 * shows one of the two ({@link #showShelf}). {@link ContainerData} ints (progress, maxProgress, the selected piece, the
 * whole job's done / total ticks) sync the progress bars to the client. v0.17.2 (user): no energy; nothing fabricates until the Fabricate button
 * ({@link StarkWorkbench#FABRICATE_BUTTON} / {@link StarkWorkbench#BUILD_BASE}), and Cancel stops it.
 *
 * <p>{@link #stillValid} re-checks the Tony Stark power server-side every tick the menu is open, so
 * closing the loophole is not just "don't open the screen" -- the container itself refuses a
 * non-Tony-Stark player.
 */
public class StarkFabricatorMenu extends AbstractContainerMenu {
	/** The machine's slots in menu order: nine tray slots, the blueprint, the first output, the rest of the tray / outputs, the shelf. */
	private static final int[] MACHINE = menuOrder();
	public static final int MACHINE_SLOTS = StarkFabricatorBlockEntity.SIZE;
	/** Menu indexes. */
	public static final int BLUEPRINT = 9;
	public static final int OUTPUT = 10;

	private static int[] menuOrder() {
		int[] out = java.util.stream.IntStream.range(0, StarkFabricatorBlockEntity.SIZE).toArray();
		out[BLUEPRINT] = StarkFabricatorBlockEntity.BLUEPRINT_SLOT;
		out[OUTPUT] = StarkFabricatorBlockEntity.OUTPUT_SLOT;
		return out;
	}

	private static boolean contains(int[] slots, int slot) {
		return java.util.Arrays.stream(slots).anyMatch(s -> s == slot);
	}

	private final Container container;
	private final ContainerData data;
	/** Client only: is the shelf of made parts showing where the tray is? */
	private boolean shelfShown;
	private final ContainerLevelAccess access;

	/** Server-side. */
	public StarkFabricatorMenu(int syncId, Inventory playerInv, StarkFabricatorBlockEntity be, ContainerData data) {
		this(syncId, playerInv, be, data,
				ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()));
	}

	/** Client-side (from the extended screen handler type, given the block pos). */
	public StarkFabricatorMenu(int syncId, Inventory playerInv, BlockPos pos) {
		this(syncId, playerInv, resolve(playerInv, pos), new net.minecraft.world.inventory.SimpleContainerData(5),
				ContainerLevelAccess.create(playerInv.player.level(), pos));
	}

	private StarkFabricatorMenu(int syncId, Inventory playerInv, Container container, ContainerData data,
			ContainerLevelAccess access) {
		super(IronManBlocks.STARK_FABRICATOR_MENU, syncId);
		this.container = container;
		this.data = data;
		this.access = access;
		checkContainerSize(container, StarkFabricatorBlockEntity.SIZE);

		// v0.18.11 (user): the assembly line screen -- the machine slots sit bottom-left beside the player inventory
		// (IronManUiLayout.FAB_SLOTS); the line of parts, the suit and the materials are above them
		int[][] at = com.projecthero.mod.ironman.ui.IronManUiLayout.FAB_SLOTS;
		for (int i = 0; i < MACHINE_SLOTS; i++) {
			int slot = MACHINE[i];
			boolean shelf = slot >= StarkFabricatorBlockEntity.SHELF[0];
			boolean tray = contains(StarkFabricatorBlockEntity.TRAY, slot);
			boolean blueprint = slot == StarkFabricatorBlockEntity.BLUEPRINT_SLOT;
			boolean output = contains(StarkFabricatorBlockEntity.OUTPUTS, slot);
			addSlot(new Slot(container, slot, at[i][0], at[i][1]) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return blueprint ? stack.getItem() instanceof BlueprintItem : tray;
				}

				@Override
				public boolean isActive() {
					return shelf ? shelfShown : !tray || !shelfShown;
				}

				@Override
				public void onTake(Player player, ItemStack stack) {
					if (output && StarkFabricatorMenu.this.container instanceof StarkFabricatorBlockEntity be) {
						be.takenOut(player, stack);
					}
					super.onTake(player, stack);
				}
			});
		}

		// player inventory (bottom-right; v0.18.11: FAB_INV_Y / FAB_HOTBAR_Y are the Workbench layout)
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(playerInv, col + row * 9 + 9, com.projecthero.mod.ironman.ui.IronManUiLayout.FAB_INV_X + col * 18,
						com.projecthero.mod.ironman.ui.IronManUiLayout.FAB_INV_Y + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(playerInv, col, com.projecthero.mod.ironman.ui.IronManUiLayout.FAB_INV_X + col * 18, com.projecthero.mod.ironman.ui.IronManUiLayout.FAB_HOTBAR_Y));
		}

		addDataSlots(data);
	}

	private static Container resolve(Inventory playerInv, BlockPos pos) {
		BlockEntity be = playerInv.player.level().getBlockEntity(pos);
		return be instanceof StarkFabricatorBlockEntity fab ? fab : new SimpleContainer(StarkFabricatorBlockEntity.SIZE);
	}

	public int progress() {
		return data.get(0);
	}

	/** The running step's length in ticks; 0 = none running (idle, or waiting for something). */
	public int maxProgress() {
		return data.get(1);
	}

	/** Is a fabrication job on (Fabricate pressed, not finished or cancelled)? It may be waiting for a material. */
	public boolean running() {
		return data.get(4) > 0;
	}

	/** How far the whole job is, 0..1. */
	public float jobFraction() {
		return running() ? Math.max(0f, Math.min(1f, (data.get(3) + progress()) / (float) data.get(4))) : 0f;
	}

	/** What is left of the whole job, in ticks. */
	public int ticksLeft() {
		return running() ? Math.max(0, data.get(4) - data.get(3) - progress()) : 0;
	}

	private String wantedSuit;
	private int wantedPiece;

	/** Client: something else (JEI's "+") asks the screen to show this piece. */
	public void want(String suit, int piece) {
		wantedSuit = suit;
		wantedPiece = piece;
	}

	/** Client: the suit asked for by {@link #want}, once; null = none. */
	public String takeWantedSuit() {
		String suit = wantedSuit;
		wantedSuit = null;
		return suit;
	}

	public int wantedPiece() {
		return wantedPiece;
	}

	/** Client: show the shelf of made parts in the tray's place. */
	public void showShelf(boolean on) {
		shelfShown = on;
	}

	public boolean shelfShown() {
		return shelfShown;
	}

	/** The machine this menu is for (either side), or null (a client without its block entity). */
	public StarkFabricatorBlockEntity machine() {
		return container instanceof StarkFabricatorBlockEntity be ? be : null;
	}

	/** "changes 18": 0 = none, 1 = helmet, 2 = chestplate, 3 = leggings, 4 = boots, 5 = the whole suit. */
	public int selectedPiece() {
		return data.get(2);
	}

	/** The stack in the blueprint slot (menu slot 9 -> container slot {@link StarkFabricatorBlockEntity#BLUEPRINT_SLOT}). */
	public ItemStack blueprintStack() {
		return slots.get(BLUEPRINT).getItem();
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		// ids 1..5 pick a suit piece (or the whole suit) to fabricate; the same id again clears the pick.
		if (id >= 1 && id <= StarkWorkbench.WHOLE_SUIT && container instanceof StarkFabricatorBlockEntity fab) {
			fab.setSelectedPiece(fab.selectedPiece() == id ? 0 : id);
			return true;
		}
		// v0.17.2 (user): Fabricate what the slots hold as they are / Cancel the running job
		if (id == StarkWorkbench.FABRICATE_BUTTON && container instanceof StarkFabricatorBlockEntity fab
				&& player instanceof net.minecraft.server.level.ServerPlayer sp) {
			StarkWorkbench.start(sp, fab);
			return true;
		}
		if (id == StarkWorkbench.CANCEL_BUTTON && container instanceof StarkFabricatorBlockEntity fab) {
			fab.cancel();
			return true;
		}
		// the Workbench Fabricate button for a browsed piece -- BUILD_BASE + suitIndex * 10 + piece (index into MARK_ORDER):
		// load its blueprint + materials from the inventory, then start; FILL_BASE + ... = only put the materials in
		if (id >= StarkWorkbench.BUILD_BASE && container instanceof StarkFabricatorBlockEntity fab
				&& player instanceof net.minecraft.server.level.ServerPlayer sp) {
			boolean fill = id >= StarkWorkbench.FILL_BASE;
			int code = id - (fill ? StarkWorkbench.FILL_BASE : StarkWorkbench.BUILD_BASE);
			int suitIndex = code / 10;
			int piece = code % 10;
			java.util.List<String> order = com.projecthero.mod.ironman.item.IronManItems.MARK_ORDER;
			if (suitIndex >= 0 && suitIndex < order.size() && !com.projecthero.mod.ironman.suit.EraThree.hidden(order.get(suitIndex))) {
				if (fill) {
					StarkWorkbench.fillButton(sp, fab, order.get(suitIndex), piece);
				} else {
					StarkWorkbench.fabricate(sp, fab, order.get(suitIndex), piece);
				}
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, IronManBlocks.STARK_FABRICATOR)
				&& com.projecthero.mod.ironman.TonyStark.hasPower(player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		ItemStack result = ItemStack.EMPTY;
		Slot slot = slots.get(index);
		if (slot == null || !slot.hasItem()) {
			return result;
		}
		ItemStack stack = slot.getItem();
		result = stack.copy();

		int fabSlots = MACHINE_SLOTS;
		int invStart = fabSlots;
		int invEnd = fabSlots + 36;

		if (index < fabSlots) {
			// fabricator -> player inventory
			if (!moveItemStackTo(stack, invStart, invEnd, true)) {
				return ItemStack.EMPTY;
			}
			slot.onTake(player, result.copy());
		} else {
			// player inventory -> fabricator (blueprint to blueprint slot, else inputs)
			if (stack.getItem() instanceof BlueprintItem) {
				if (!moveItemStackTo(stack, BLUEPRINT, BLUEPRINT + 1, false)) {
					return ItemStack.EMPTY;
				}
			} else {
				int before = stack.getCount();
				if (container instanceof StarkFabricatorBlockEntity fab) {
					fab.insert(stack, StarkFabricatorBlockEntity.TRAY);
				}
				if (stack.getCount() == before) {
					return ItemStack.EMPTY;
				}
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
