package com.projecthero.mod.antman;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.antman.data.AntManState;
import com.projecthero.mod.antman.item.AntManSuitItem;
import com.projecthero.mod.antman.item.MiniatureSuitItem;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * v0.18.11 round 10: the suit going on and coming off (user: "make them suitup like this in the video specifically at 1:49";
 * "H shrinks the suit into a miniature version of the suit model that the player can right click and it gets equipped onto the
 * players body with the suitup animation").
 *
 * <h2>On (the film, Quantumania 1:51-1:53)</h2>
 * A hand taps the chest, and a tiny suit appears there and grows out over him: chest plate, shoulders and collar, waist, upper
 * arms, legs, forearms, gloves last, his own clothes showing wherever it hasn't reached yet; no particles, no helmet (N puts it
 * on). It plays whenever a full set goes on: from a miniature ({@link #unpack}) or put on piece by piece. The power comes on when it
 * ends ({@link AntMan#tick}). Every viewer draws it from {@link AntManState#anim} ({@code AntManRender}).
 *
 * <h2>Off (H)</h2>
 * Back to full size first if he is tiny or giant, the same growth backwards, then the four worn pieces become one miniature (in the
 * hand if it is free, else the inventory, else dropped at his feet).
 *
 * <h2>Nothing is ever deleted</h2>
 * The pieces only move when an animation commits: on unpack at the start (so a death or logout mid-animation leaves them worn,
 * and they drop or stay like any armour), on pack at the end (until then they are still worn). Armour already worn goes to the
 * inventory or is dropped at his feet. Curse of Binding is respected outside creative: a bound piece never comes off, so that
 * suit can't be packed and a miniature can't go on over it.
 */
public final class AntManSuitUp {
	private AntManSuitUp() {
	}

	/** An animation of {@code kind} (ANIM_*) is running at {@code time}. Client-safe. */
	public static boolean running(AntManState s, int kind, double time) {
		return s != null && s.anim == kind && time - s.animStart >= 0 && time - s.animStart < length(kind);
	}

	public static int length(int kind) {
		return switch (kind) {
			case AntManState.ANIM_SUIT_ON -> AntManConfig.SUIT_ON_TICKS;
			case AntManState.ANIM_SUIT_OFF -> AntManConfig.SUIT_OFF_TICKS;
			case AntManState.ANIM_FIST -> AntManConfig.FIST_TICKS;
			default -> 0;
		};
	}

	static void start(ServerPlayer p, int kind) {
		AntManState n = AntMan.state(p).copy();
		n.anim = kind;
		n.animStart = p.level().getGameTime();
		AntMan.save(p, n);
	}

	static void stop(ServerPlayer p) {
		AntManState s = AntMan.state(p);
		if (s.anim == AntManState.ANIM_NONE) {
			return;
		}
		AntManState n = s.copy();
		n.anim = AntManState.ANIM_NONE;
		AntMan.save(p, n);
	}

	private static boolean bound(ServerPlayer p, ItemStack stack) {
		return !p.getAbilities().instabuild && !stack.isEmpty() && EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
	}

	// ---------------------------------------------------------------- off (H)

	/** H with the full set on: start packing it away. False (and a message) if it can't. */
	public static boolean pack(ServerPlayer p) {
		int suit = AntManItems.suitWorn(p);
		if (suit == AntManState.SUIT_NONE) {
			return false;
		}
		AntManState s = AntMan.state(p);
		long now = p.level().getGameTime();
		if (running(s, AntManState.ANIM_SUIT_ON, now) || s.anim == AntManState.ANIM_SUIT_OFF) {
			return false; // already going (or waiting for the helmet to open)
		}
		if (AntManLock.active(p)) {
			// user: "dont let the player take off the suit while shrunken"
			AntMan.say(p, "message.projecthero.antman.grow_back_first", ChatFormatting.GRAY);
			return false;
		}
		for (EquipmentSlot slot : AntManItems.ARMOUR_SLOTS) {
			if (bound(p, p.getItemBySlot(slot))) {
				AntMan.say(p, "message.projecthero.antman.bound", ChatFormatting.GRAY);
				return false;
			}
		}
		if (p.isPassenger() && p.getVehicle() instanceof com.projecthero.mod.antman.entity.AntEntity) {
			p.stopRiding();
		}
		AntManAbilities.clear(p);
		if (s.hasPower && s.size != AntManState.SIZE_NORMAL) {
			AntMan.setSize(p, AntManState.SIZE_NORMAL);
		}
		// the reverse of the suit-up: the helmet opens first, then the suit shrinks away (the pack starts when the helmet is open)
		long delay = 0;
		if (s.hasPower && s.helmetOn) {
			if (!AntMan.setHelmet(p, false, false)) {
				return false; // the helmet is still closing: press again in a moment
			}
			delay = AntMan.helmetTicks(AntMan.state(p));
		} else if (s.hasPower) {
			delay = Math.max(0, s.helmetStart + AntMan.helmetTicks(s) - now); // still opening: wait for it
		}
		AntManState n = AntMan.state(p).copy();
		n.anim = AntManState.ANIM_SUIT_OFF;
		n.animStart = now + delay;
		AntMan.save(p, n);
		if (delay == 0) {
			packSounds(p);
		}
		return true;
	}

	/** The suit starts shrinking away. */
	static void packSounds(ServerPlayer p) {
		AntManSounds.play(p, false, false);
		p.level().playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 0.7f, 1.4f);
	}

	/** The pack animation ended: the worn pieces become the miniature. */
	static void commitPack(ServerPlayer p) {
		stop(p);
		List<ItemStack> pieces = new ArrayList<>();
		int suit = AntManState.SUIT_NONE;
		for (EquipmentSlot slot : AntManItems.ARMOUR_SLOTS) {
			ItemStack worn = p.getItemBySlot(slot);
			if (worn.getItem() instanceof AntManSuitItem piece && !bound(p, worn) && (suit == AntManState.SUIT_NONE || piece.suit() == suit)) {
				suit = piece.suit();
				pieces.add(worn.copy());
				p.setItemSlot(slot, ItemStack.EMPTY);
			}
		}
		if (pieces.isEmpty()) {
			return; // he took them off himself meanwhile
		}
		ItemStack mini = new ItemStack(AntManItems.miniature(suit));
		mini.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
		give(p, mini, true);
		p.level().playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1.6f);
	}

	// ---------------------------------------------------------------- on (right-click the miniature)

	/** Right-click: the pieces inside go on (or a fresh set), with the suit-up. */
	public static void unpack(ServerPlayer p, InteractionHand hand) {
		ItemStack held = p.getItemInHand(hand);
		if (!(held.getItem() instanceof MiniatureSuitItem mini)) {
			return;
		}
		AntManState s = AntMan.state(p);
		long now = p.level().getGameTime();
		if (running(s, AntManState.ANIM_SUIT_ON, now) || running(s, AntManState.ANIM_SUIT_OFF, now)) {
			return;
		}
		// what goes in each slot
		ItemStack[] put = new ItemStack[4];
		List<ItemStack> inside = MiniatureSuitItem.contents(held);
		List<ItemStack> source = inside.isEmpty() ? AntManItems.freshSet(mini.suit()) : inside;
		List<ItemStack> extra = new ArrayList<>();
		for (ItemStack piece : source) {
			int i = piece.getItem() instanceof AntManSuitItem si ? slotIndex(si.getEquipmentSlot()) : -1;
			if (i >= 0 && put[i] == null) {
				put[i] = piece.copy();
			} else {
				extra.add(piece.copy()); // anything odd inside comes back out, never lost
			}
		}
		for (int i = 0; i < 4; i++) {
			if (put[i] != null && bound(p, p.getItemBySlot(AntManItems.ARMOUR_SLOTS[i]))) {
				AntMan.say(p, "message.projecthero.antman.bound_worn", ChatFormatting.GRAY);
				return;
			}
		}
		// commit: the miniature goes, the old armour comes off into the inventory, the suit goes on
		held.shrink(1);
		if (held.isEmpty()) {
			p.setItemInHand(hand, ItemStack.EMPTY);
		}
		ItemStack[] off = new ItemStack[4];
		for (int i = 0; i < 4; i++) {
			if (put[i] == null) {
				continue;
			}
			EquipmentSlot slot = AntManItems.ARMOUR_SLOTS[i];
			ItemStack old = p.getItemBySlot(slot);
			off[i] = old.copy();
			p.setItemSlot(slot, put[i]);
		}
		for (int i = 0; i < 4; i++) {
			if (off[i] != null) {
				com.projecthero.mod.armor.TransformArmourLock.stowInto(p, AntManItems.ARMOUR_SLOTS[i], off[i]); // v0.18.11: goes back on when he packs the suit
			}
		}
		for (ItemStack o : extra) {
			give(p, o, false);
		}
		AntManSounds.play(p, true, false);
		p.level().playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 0.8f, 1.2f);
		startSuitUp(p);
	}

	/** A full set is on (from a miniature, or piece by piece): play the suit-up; {@link AntMan#tick} grants the power when it ends. */
	static void startSuitUp(ServerPlayer p) {
		start(p, AntManState.ANIM_SUIT_ON);
	}

	private static int slotIndex(EquipmentSlot slot) {
		for (int i = 0; i < 4; i++) {
			if (AntManItems.ARMOUR_SLOTS[i] == slot) {
				return i;
			}
		}
		return -1;
	}

	/** Into the hand (if asked and it is free), else the inventory, else dropped at his feet: never deleted. */
	static void give(ServerPlayer p, ItemStack stack, boolean hand) {
		if (stack.isEmpty()) {
			return;
		}
		if (hand && p.getMainHandItem().isEmpty()) {
			p.setItemInHand(InteractionHand.MAIN_HAND, stack);
			return;
		}
		if (!p.getInventory().add(stack) || !stack.isEmpty()) {
			if (!stack.isEmpty()) {
				p.drop(stack, false);
			}
		}
	}
}
