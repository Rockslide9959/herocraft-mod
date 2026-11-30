package com.projecthero.mod.ironman.fabricator;

import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.item.IronManArmorItem;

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
 * The Iron Man Suit Platform menu: four armour slots (helmet / chest / legs / boots), an energy
 * readout, and two menu buttons -- DEPLOY (id 0) puts the stored suit on you + recharges + repairs
 * it, RETRIEVE (id 1) pulls your worn suit back onto the platform.
 */
public class IronManSuitPlatformMenu extends AbstractContainerMenu {
	private final Container container;
	private final ContainerData data;
	private final ContainerLevelAccess access;
	private final net.minecraft.world.inventory.DataSlot relink;

	public IronManSuitPlatformMenu(int syncId, Inventory playerInv, IronManSuitPlatformBlockEntity be, ContainerData data) {
		this(syncId, playerInv, be, data, ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()));
	}

	public IronManSuitPlatformMenu(int syncId, Inventory playerInv, BlockPos pos) {
		this(syncId, playerInv, resolve(playerInv, pos), new SimpleContainerData(3),
				ContainerLevelAccess.create(playerInv.player.level(), pos));
	}

	private IronManSuitPlatformMenu(int syncId, Inventory playerInv, Container container, ContainerData data,
			ContainerLevelAccess access) {
		super(IronManBlocks.SUIT_PLATFORM_MENU, syncId);
		this.container = container;
		this.data = data;
		this.access = access;
		checkContainerSize(container, IronManSuitPlatformBlockEntity.SIZE);

		for (int i = 0; i < 4; i++) {
			final int slotIdx = i;
			addSlot(new Slot(container, i, 53 + i * 20, 32) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return container.canPlaceItem(slotIdx, stack);
				}

				@Override
				public boolean mayPickup(Player player) {
					// v0.15.8: the rack is locked while the Mark 5 folds into its case (v0.15.9: or unfolds out of it)
					return !(container instanceof IronManSuitPlatformBlockEntity be && be.locked());
				}
			});
		}
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 124 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(playerInv, col, 8 + col * 18, 182));
		}
		addDataSlots(data);
		// v0.16.7 (user): 1 while this player has a Hulkbuster (in orbit or down) whose Uplink they don't carry -- the
		// "Re-link" tab. Worked out per player on the server; a plain synced slot on the client.
		this.relink = playerInv.player instanceof ServerPlayer sp ? new net.minecraft.world.inventory.DataSlot() {
			@Override
			public int get() {
				return sp.getServer() != null && com.projecthero.mod.ironman.crate.HulkbusterOrbit.get(sp.getServer()).keyless(sp) != null ? 1 : 0;
			}

			@Override
			public void set(int v) {
			}
		} : net.minecraft.world.inventory.DataSlot.standalone();
		addDataSlot(relink);
	}

	private static Container resolve(Inventory playerInv, BlockPos pos) {
		BlockEntity be = playerInv.player.level().getBlockEntity(pos);
		return be instanceof IronManSuitPlatformBlockEntity p ? p : new SimpleContainer(IronManSuitPlatformBlockEntity.SIZE);
	}

	/** The stored suit's carried charge (spec "changes 9" -- the platform shows the armour's real energy). */
	public int suitEnergy() {
		return data.get(0) * 8;
	}

	public int suitCapacity() {
		return data.get(1) * 8;
	}

	/** Stored suit integrity, 0..100. */
	public int suitIntegrity() {
		return data.get(2);
	}

	// ---- exact (un-quantised) readouts (v0.6.6) ----
	//
	// The four values above travel through a vanilla ContainerData, whose sync packet is 16-bit, so
	// they are stored pre-divided by 8 and multiplied back -- a fresh suit could read 99% charge purely
	// from that rounding, and integrity arrives already collapsed to a whole percent. When this menu was
	// opened from a real Suit Platform its BlockEntity is fully synced to the client (getUpdateTag), so
	// we read the exact float straight off it and only fall back to the quantised path when it isn't.

	private IronManSuitPlatformBlockEntity liveBE() {
		return container instanceof IronManSuitPlatformBlockEntity be ? be : null;
	}

	/** v0.16.7 (user) Era I: is a complete Stark Gantry in this rack's range (synced from the block entity)? */
	public boolean gantryInRange() {
		IronManSuitPlatformBlockEntity be = liveBE();
		return be != null && be.gantryInRange();
	}

	public boolean hasStoredSuit() {
		IronManSuitPlatformBlockEntity be = liveBE();
		if (be != null) {
			return be.storedSuitId() != null;
		}
		return getSlot(0).hasItem() || getSlot(1).hasItem() || getSlot(2).hasItem() || getSlot(3).hasItem();
	}

	/** Stored suit charge, exact energy units. */
	public float suitEnergyExact() {
		IronManSuitPlatformBlockEntity be = liveBE();
		return be != null ? be.suitEnergy() : suitEnergy();
	}

	/** Stored suit energy capacity for its mark, exact energy units. */
	public float suitCapacityExact() {
		IronManSuitPlatformBlockEntity be = liveBE();
		return be != null ? be.suitCapacity() : Math.max(1, suitCapacity());
	}

	/** Stored suit integrity as a percentage 0..100, full float precision. */
	public float suitIntegrityPercentExact() {
		IronManSuitPlatformBlockEntity be = liveBE();
		if (be != null) {
			String id = be.storedSuitId();
			float max = id == null
					? com.projecthero.mod.ironman.IronManEnergy.MAX_INTEGRITY
					: com.projecthero.mod.ironman.IronManEnergy.maxIntegrity(id);
			return 100f * be.suitIntegrity() / Math.max(1f, max);
		}
		return suitIntegrity();
	}


	// v0.15.4: no more DEPLOY / RETRIEVE buttons -- suiting up and down is done on a Stark Gantry Floor (StarkGantry).

	/**
	 * v0.15.4: menu button id of the old side "Bracelets" button. v0.16.7 (user): RETIRED -- the platform no longer hands
	 * out Colantotte Bracelets (the Era II Mk VII / Mk VIII pack into their backpacks instead); the id stays reserved so
	 * an old client's press is simply refused. The bracelets item itself stays registered for old saves.
	 */
	public static final int BRACELETS_BUTTON = 2;

	/** v0.16.7 (user): never -- the Bracelets tab is gone from the platform (see {@link #BRACELETS_BUTTON}). */
	public boolean offersBracelets() {
		return false;
	}

	// v0.17.7 (user): button 3 (the side pack tab: fold the racked suit into its briefcase / backpack / thruster pack / heat case)
	// is retired with the portable forms.

	/** v0.17.7 (user): menu button id of the side "Stow Suit" tab -- the arms take the worn suit off onto this rack. */
	public static final int STOW_BUTTON = 9;

	/**
	 * v0.17.7 (user: "if player is wearing an armour ... an option to stow the suit away should pop up in the menu"): offer the Stow
	 * Suit tab? While {@code player} wears an Iron Man piece (not the Hulkbuster) and this rack is empty and idle. The server re-checks
	 * everything ({@link IronManSuitPlatformBlockEntity#stowRefusal}) when it is clicked.
	 */
	public boolean offersStow(Player player) {
		String worn = com.projecthero.mod.ironman.IronManArmor.wornSuitId(player);
		if (worn == null || com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID.equals(worn)) {
			return false;
		}
		IronManSuitPlatformBlockEntity be = liveBE();
		if (be != null && be.locked()) {
			return false;
		}
		for (int i = 0; i < IronManSuitPlatformBlockEntity.SIZE; i++) {
			if (!getSlot(i).getItem().isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** v0.16.7 (user): the racked suit's id (the block entity's, else read off the synced slots), or null. */
	public String rackedSuitId() {
		IronManSuitPlatformBlockEntity be = liveBE();
		String id = be != null ? be.storedSuitId() : null;
		if (id == null) {
			for (int i = 0; i < 4 && id == null; i++) {
				if (getSlot(i).getItem().getItem() instanceof IronManArmorItem a) {
					id = a.suitId();
				}
			}
		}
		return id;
	}

	/** v0.16.7 (user): menu button id of the side "Uplink" tab (only while the whole Hulkbuster is racked). */
	public static final int UPLINK_BUTTON = 7;

	/** v0.16.7 (user): is the whole Hulkbuster racked here, so the Uplink tab is offered? */
	public boolean offersUplink() {
		IronManSuitPlatformBlockEntity be = liveBE();
		if (be != null) {
			return be.holdsHulkbuster();
		}
		for (int i = 0; i < 4; i++) {
			if (!(getSlot(i).getItem().getItem() instanceof IronManArmorItem a)
					|| !com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID.equals(a.suitId())) {
				return false;
			}
		}
		return true;
	}

	/** v0.16.7 (user): menu button id of the "Re-link" tab (a lost Uplink: cut a new key, the old one goes dead). */
	public static final int RELINK_BUTTON = 8;

	/** v0.16.7 (user): offer "Re-link" (same spot as the Uplink tab, never both)? */
	public boolean offersRelink() {
		return !offersUplink() && relink.get() == 1;
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (player instanceof ServerPlayer sp && id == RELINK_BUTTON) {
			ItemStack key = com.projecthero.mod.ironman.crate.HulkbusterCrate.relink(sp);
			sp.displayClientMessage(net.minecraft.network.chat.Component.translatable(key != null
					? "message.projecthero.suit_platform.uplink_relinked" : "message.projecthero.suit_platform.uplink_cant_relink")
					.withStyle(key != null ? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.GOLD), true);
			if (key != null) {
				com.projecthero.mod.ironman.IronManSounds.play(sp, com.projecthero.mod.ironman.IronManSounds.SERVO, 0.8f, 1.1f);
			}
			return key != null;
		}
		if (player instanceof ServerPlayer sp && id == UPLINK_BUTTON) {
			// v0.16.7 (user): the racked Hulkbuster goes into its Uplink, ready to call down in its drop crate
			boolean packed = access.evaluate((level, pos) -> level.getBlockEntity(pos) instanceof IronManSuitPlatformBlockEntity be
					&& be.packUplink(sp), false);
			if (packed) {
				com.projecthero.mod.ironman.IronManSounds.play(sp, com.projecthero.mod.ironman.IronManSounds.SERVO, 0.8f, 0.9f);
			} else {
				sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.suit_platform.uplink_cant")
						.withStyle(net.minecraft.ChatFormatting.GOLD), true);
			}
			return packed;
		}
		if (player instanceof ServerPlayer sp && id == STOW_BUTTON) {
			// v0.17.7 (user): the arms take the worn suit off, two pieces at a time, onto this rack (PlatformStow)
			String why = access.evaluate((level, pos) -> level.getBlockEntity(pos) instanceof IronManSuitPlatformBlockEntity be
					? be.beginStow(sp) : "message.projecthero.suit_platform.stow_busy", "message.projecthero.suit_platform.stow_busy");
			if (why != null) {
				sp.displayClientMessage(net.minecraft.network.chat.Component.translatable(why).withStyle(net.minecraft.ChatFormatting.RED), true);
				return false;
			}
			sp.closeContainer(); // step back and watch the arms work
			return true;
		}
		// v0.16.7 (user): BRACELETS_BUTTON (2) is retired -- the platform hands out no bracelets any more
		return false;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, IronManBlocks.IRON_MAN_SUIT_PLATFORM) && TonyStark.hasPower(player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (slot == null || !slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		int platformSlots = IronManSuitPlatformBlockEntity.SIZE;
		if (index < platformSlots) {
			if (!moveItemStackTo(stack, platformSlots, platformSlots + 36, true)) {
				return ItemStack.EMPTY;
			}
		} else if (stack.is(com.projecthero.mod.ironman.item.IronManItems.HULKBUSTER_UPLINK)) {
			// v0.16.7 (user): shift-clicking a loaded Uplink racks the Hulkbuster (the Uplink stays, emptied)
			if (container instanceof IronManSuitPlatformBlockEntity be && be.getLevel() != null && !be.getLevel().isClientSide()) {
				IronManSuitPlatformBlock.rackUplink(be.getLevel(), be.getBlockPos(), be, player, stack);
				slot.setChanged();
			}
			return ItemStack.EMPTY;
		} else if (stack.getItem() instanceof IronManArmorItem) {
			if (!moveItemStackTo(stack, 0, platformSlots, false)) {
				return ItemStack.EMPTY;
			}
		} else {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return copy;
	}
}
