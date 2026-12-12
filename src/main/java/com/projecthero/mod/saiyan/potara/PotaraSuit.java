package com.projecthero.mod.saiyan.potara;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.PowerEquipmentLock;
import com.projecthero.mod.armor.TransformArmourLock;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * v0.18.5 the fused body wears the Vegito suit ({@link PotaraSuitItem}) for the whole fusion, and the controller's own armour is kept
 * safe (user: "dont delete player armour, fusions cant remove this armour, diamond level armour").
 *
 * <ul>
 * <li><b>Fusing</b> ({@link #suitUp}): the controller's chestplate, leggings and boots are written into {@link #STASH} (a persistent
 * player attachment, saved in the same player file as the slots) <i>first</i>, and only then replaced by the suit. The Potara Earring
 * stays in the head slot. The partner is a hidden spectator and their inventory is never touched.</li>
 * <li><b>Diamond protection:</b> each piece has diamond armour points and toughness; since the head slot holds the earring, the fused
 * body also gets a diamond helmet's worth ({@link #HEAD_ARMOUR_ID}, transient), so the whole body is a full diamond set (20 armour,
 * 8 toughness).</li>
 * <li><b>Can't come off:</b> the pieces are unbreakable, Curse of Binding locked (no clicking, shift-clicking, swapping or dropping
 * them out of the slot) and Curse of Vanishing (they never drop on a death). Every tick the fused body is audited ({@link #audit}): an
 * emptied slot ({@code /clear}, Creative) is refilled, and any copy that turns up anywhere else -- the inventory, the cursor, a dropped
 * item -- is deleted. Anyone not fused who has a piece loses it the same way. {@code TransformArmourLock} (source "potara") refuses
 * other armour on the fused body, and never takes the suit off ({@code TransformArmourLock.lockable}).</li>
 * <li><b>Splitting</b> ({@link #suitDown}): the suit comes off and the stash goes back exactly as it was (the same stacks: enchantments,
 * durability, names) into the slots it came from; anything that can't go back in a slot goes to the inventory, or drops at the
 * player's feet with no despawn timer. The stash is emptied before the items are handed out, so nothing exists twice.</li>
 * <li><b>Death:</b> the fused body normally can't die (it splits at {@link PotaraConfig#BEATEN_HEALTH} instead, and the armour goes
 * straight back on). If a fused player does die (a death the split can't stop), the suit vanishes with them and the stash is
 * <i>not</i> dropped: it is copied to the respawned player ({@code copyOnDeath}) and put back on them when they respawn, so the
 * armour is neither lost on the ground nor duplicated.</li>
 * <li><b>Logout, crash, server stop:</b> the split runs on logout and server stop. If the server goes down without it, the player file
 * holds the suit in the slots and the armour in {@link #STASH}; on the next join the audit strips the suit and hands the stash back.</li>
 * </ul>
 *
 * <p>No static state: everything lives on the player.
 */
public final class PotaraSuit {
	private PotaraSuit() {
	}

	/** The controller's own chest, legs and boots while fused ({@link PotaraSuitItem#SLOTS} order; extras after). */
	public static final AttachmentType<ItemContainerContents> STASH = AttachmentRegistry.create(ProjectHeroMod.id("potara_armour_stash"),
			builder -> builder.persistent(ItemContainerContents.CODEC).copyOnDeath().initializer(() -> ItemContainerContents.EMPTY));

	static final ResourceLocation HEAD_ARMOUR_ID = ProjectHeroMod.id("potara_suit_head_armour");
	static final ResourceLocation HEAD_TOUGHNESS_ID = ProjectHeroMod.id("potara_suit_head_toughness");

	static void initialize() {
		PotaraSuitItem.register();
		// a suit piece can never exist as a loose item in the world
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof ItemEntity item && PotaraSuitItem.isPiece(item.getItem())) {
				item.discard();
			}
		});
	}

	// ---------------------------------------------------------------- reading

	public static ItemContainerContents stash(Player p) {
		ItemContainerContents s = p.getAttached(STASH);
		return s == null ? ItemContainerContents.EMPTY : s;
	}

	public static boolean hasStash(Player p) {
		return stash(p).nonEmptyStream().findAny().isPresent();
	}

	/** All three suit pieces are in their slots. */
	public static boolean fullyWorn(Player p) {
		for (EquipmentSlot slot : PotaraSuitItem.SLOTS) {
			if (!PotaraSuitItem.wornIn(p, slot)) {
				return false;
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- on and off

	/** Fusing: keep the controller's armour, then put the suit on. Public for the gametests (a crash mid-fusion). */
	public static void suitUp(ServerPlayer p) {
		List<ItemStack> list = new ArrayList<>(stash(p).stream().toList()); // never throw away an older stash
		while (list.size() < PotaraSuitItem.SLOTS.length) {
			list.add(ItemStack.EMPTY);
		}
		for (int i = 0; i < PotaraSuitItem.SLOTS.length; i++) {
			ItemStack worn = p.getItemBySlot(PotaraSuitItem.SLOTS[i]);
			if (worn.isEmpty() || PotaraSuitItem.isPiece(worn)) {
				continue;
			}
			if (list.get(i).isEmpty()) {
				list.set(i, worn.copy());
			} else {
				list.add(worn.copy());
			}
		}
		p.setAttached(STASH, ItemContainerContents.fromItems(list)); // recorded first ...
		for (EquipmentSlot slot : PotaraSuitItem.SLOTS) {
			p.setItemSlot(slot, freshPiece(p, slot)); // ... swapped second
		}
		headArmour(p, true);
		p.inventoryMenu.broadcastChanges();
	}

	/** Splitting: the suit comes off and the armour goes back. A dead body keeps the stash for its respawn. */
	static void suitDown(ServerPlayer p) {
		headArmour(p, false);
		strip(p);
		deleteLoose(p);
		if (p.isAlive() && !p.isRemoved()) {
			restore(p);
		}
		p.inventoryMenu.broadcastChanges();
	}

	/** Hands the stash back: its own slot if empty, else the inventory, else dropped (no despawn). The stash is emptied first. */
	static int restore(ServerPlayer p) {
		List<ItemStack> list = stash(p).stream().toList();
		p.setAttached(STASH, ItemContainerContents.EMPTY);
		int back = 0;
		for (int i = 0; i < list.size(); i++) {
			ItemStack item = list.get(i).copy();
			if (item.isEmpty()) {
				continue;
			}
			back++;
			if (i < PotaraSuitItem.SLOTS.length && p.getItemBySlot(PotaraSuitItem.SLOTS[i]).isEmpty()) {
				p.setItemSlot(PotaraSuitItem.SLOTS[i], item);
			} else if (!p.getInventory().add(item) || !item.isEmpty()) {
				ItemEntity dropped = p.drop(item, false, true);
				if (dropped != null) {
					dropped.setUnlimitedLifetime();
					dropped.setNoPickUpDelay();
				}
			}
		}
		return back;
	}

	/** Every tick. Fused: a full, honest suit. Not fused: no suit at all, and any kept armour goes back. */
	static void audit(ServerPlayer p, boolean fused) {
		if (fused) {
			boolean changed = deleteLoose(p);
			for (EquipmentSlot slot : PotaraSuitItem.SLOTS) {
				if (PotaraSuitItem.wornIn(p, slot)) {
					continue;
				}
				ItemStack other = p.getItemBySlot(slot);
				if (!other.isEmpty()) { // something sneaked in (Creative, a command): keep it, the suit goes back on
					p.setItemSlot(slot, ItemStack.EMPTY);
					TransformArmourLock.stowInto(p, slot, other);
				}
				p.setItemSlot(slot, freshPiece(p, slot));
				changed = true;
			}
			headArmour(p, true);
			if (changed) {
				p.inventoryMenu.broadcastChanges();
			}
			return;
		}
		boolean changed = strip(p) | deleteLoose(p);
		headArmour(p, false);
		if (p.isAlive() && !p.isSpectator() && hasStash(p)) {
			restore(p);
			changed = true;
		}
		if (changed) {
			p.inventoryMenu.broadcastChanges();
		}
	}

	static boolean strip(Player p) {
		boolean any = false;
		for (EquipmentSlot slot : PotaraSuitItem.SLOTS) {
			if (PotaraSuitItem.isPiece(p.getItemBySlot(slot))) {
				p.setItemSlot(slot, ItemStack.EMPTY);
				any = true;
			}
		}
		if (PotaraSuitItem.isPiece(p.getItemBySlot(EquipmentSlot.HEAD))) {
			p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			any = true;
		}
		return any;
	}

	/** Deletes any suit piece that isn't in an armour slot (inventory, offhand, cursor). */
	static boolean deleteLoose(Player p) {
		boolean removed = false;
		var inv = p.getInventory();
		for (int i = 0; i < inv.items.size(); i++) {
			if (PotaraSuitItem.isPiece(inv.items.get(i))) {
				inv.items.set(i, ItemStack.EMPTY);
				removed = true;
			}
		}
		for (int i = 0; i < inv.offhand.size(); i++) {
			if (PotaraSuitItem.isPiece(inv.offhand.get(i))) {
				inv.offhand.set(i, ItemStack.EMPTY);
				removed = true;
			}
		}
		if (PotaraSuitItem.isPiece(p.containerMenu.getCarried())) {
			p.containerMenu.setCarried(ItemStack.EMPTY);
			removed = true;
		}
		if (PotaraSuitItem.isPiece(p.inventoryMenu.getCarried())) {
			p.inventoryMenu.setCarried(ItemStack.EMPTY);
			removed = true;
		}
		return removed;
	}

	/** The diamond helmet's armour and toughness on the fused body (the head slot holds the earring). */
	private static void headArmour(ServerPlayer p, boolean on) {
		AttributeInstance armour = p.getAttribute(Attributes.ARMOR), toughness = p.getAttribute(Attributes.ARMOR_TOUGHNESS);
		if (armour == null || toughness == null) {
			return;
		}
		if (!on) {
			armour.removeModifier(HEAD_ARMOUR_ID);
			toughness.removeModifier(HEAD_TOUGHNESS_ID);
			return;
		}
		if (!armour.hasModifier(HEAD_ARMOUR_ID)) {
			armour.addTransientModifier(new AttributeModifier(HEAD_ARMOUR_ID,
					ArmorMaterials.DIAMOND.value().getDefense(ArmorItem.Type.HELMET), AttributeModifier.Operation.ADD_VALUE));
		}
		if (!toughness.hasModifier(HEAD_TOUGHNESS_ID)) {
			toughness.addTransientModifier(new AttributeModifier(HEAD_TOUGHNESS_ID, ArmorMaterials.DIAMOND.value().toughness(),
					AttributeModifier.Operation.ADD_VALUE));
		}
	}

	private static ItemStack freshPiece(ServerPlayer p, EquipmentSlot slot) {
		ItemStack piece = new ItemStack(PotaraSuitItem.forSlot(slot));
		piece.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
		PowerEquipmentLock.bind(p, piece); // Curse of Binding: can't be taken out of the slot
		piece.enchant(p.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.VANISHING_CURSE), 1);
		return piece;
	}
}
