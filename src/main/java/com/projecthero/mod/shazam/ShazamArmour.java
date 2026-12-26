package com.projecthero.mod.shazam;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2 (user: "make it so that shazam cant wear other armour while transformed please, if hes wearing armour while not transformed
 * and transforms his armour shouldn't get deleted and should be there when he detransforms again"). The word puts his four armour
 * slots (an Elytra too: it sits in the chest slot) away in {@link ModAttachments#SHAZAM_ARMOUR}, saved with the player (never a
 * static map), and turning back puts every stack back exactly, enchantments and all.
 *
 * <p>Nothing can be lost: the stash is in the player data from the same tick the slots empty, so a logout, a server stop or a crash
 * keeps it; it is copied through death; any way of turning back (the word, a death, the family's time, the power being taken, the
 * Trials kidnapping through {@code Shazam.forceUntransform}) gives it back, and {@link #giveBackIfStored} in the tick catches any
 * path that forgets. A slot already filled sends the stack to the inventory, a full inventory drops it at his feet.
 *
 * <p>While transformed, anything that lands in an armour slot (right-click, the inventory, a dispenser, a hotkey swap) is taken off
 * again on the next tick and goes to the inventory ({@link #enforce}).
 */
public final class ShazamArmour {
	/** Head, chest, legs, feet: the order of the stash. */
	public static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	private ShazamArmour() {
	}

	/** What is stored (four stacks, empty ones included), or an empty list. */
	public static List<ItemStack> stored(ServerPlayer player) {
		List<ItemStack> l = player.getAttachedOrElse(ModAttachments.SHAZAM_ARMOUR, null);
		return l == null ? List.of() : l;
	}

	public static boolean hasStored(ServerPlayer player) {
		return !stored(player).isEmpty();
	}

	/** Transforming: the worn armour goes into the stash (added to anything already there, so nothing is ever overwritten). */
	public static void store(ServerPlayer player) {
		List<ItemStack> stash = new ArrayList<>(stored(player));
		while (stash.size() < SLOTS.length) {
			stash.add(ItemStack.EMPTY);
		}
		boolean any = false;
		for (int i = 0; i < SLOTS.length; i++) {
			ItemStack worn = player.getItemBySlot(SLOTS[i]);
			if (worn.isEmpty() || com.projecthero.mod.space.suit.SpaceSuit.isPiece(worn)) { // v0.18.11: the Space Suit stays on
				continue;
			}
			if (stash.get(i).isEmpty()) {
				stash.set(i, worn.copy());
			} else {
				stash.add(worn.copy()); // (a leftover from before: kept as an extra, given back to the inventory)
			}
			player.setItemSlot(SLOTS[i], ItemStack.EMPTY);
			any = true;
		}
		if (any) {
			player.setAttached(ModAttachments.SHAZAM_ARMOUR, stash);
		}
	}

	/** Turning back (or dying, or the power going): every stored stack back in its slot; true if anything came back. */
	public static boolean giveBack(ServerPlayer player) {
		List<ItemStack> stash = stored(player);
		if (stash.isEmpty()) {
			return false;
		}
		player.removeAttached(ModAttachments.SHAZAM_ARMOUR);
		for (int i = 0; i < stash.size(); i++) {
			ItemStack st = stash.get(i).copy();
			if (st.isEmpty()) {
				continue;
			}
			if (i < SLOTS.length && player.getItemBySlot(SLOTS[i]).isEmpty()) {
				player.setItemSlot(SLOTS[i], st);
			} else {
				toInventory(player, st);
			}
		}
		player.inventoryMenu.broadcastChanges();
		return true;
	}

	/** The tick's safety net: not transformed but something is still stored -- give it back. */
	static void giveBackIfStored(ServerPlayer player) {
		if (hasStored(player) && player.isAlive()) {
			giveBack(player);
		}
	}

	/** While transformed: whatever was put in an armour slot comes off again. */
	static void enforce(ServerPlayer player) {
		boolean took = false;
		for (EquipmentSlot slot : SLOTS) {
			ItemStack worn = player.getItemBySlot(slot);
			if (!worn.isEmpty() && !com.projecthero.mod.space.suit.SpaceSuit.isPiece(worn)) {
				player.setItemSlot(slot, ItemStack.EMPTY);
				toInventory(player, worn);
				took = true;
			}
		}
		if (took) {
			player.inventoryMenu.broadcastChanges();
			player.displayClientMessage(Component.translatable("message.projecthero.shazam.no_armour").withStyle(ChatFormatting.GOLD), true);
		}
	}

	/** Dying while transformed: the stash goes back on first, so it drops (or is kept) like any other armour. */
	public static void onDeath(ServerPlayer player) {
		giveBack(player);
	}

	private static void toInventory(ServerPlayer player, ItemStack st) {
		if (!player.getInventory().add(st) && !st.isEmpty()) {
			player.drop(st, false);
		}
	}
}
