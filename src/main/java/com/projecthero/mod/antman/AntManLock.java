package com.projecthero.mod.antman;

import com.projecthero.mod.antman.data.AntManState;
import com.projecthero.mod.antman.item.AntManSuitItem;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11 (user: "dont let the player take off the suit while shrunken or take off the helmet"): while he is tiny his worn Ant-Man
 * pieces can't be taken off by hand -- the armour slot refuses the click, shift-click, number key and drop key
 * ({@code AntManArmourSlotMixin}), right-click swapping ({@code TransformArmourUseMixin}) and the creative inventory
 * ({@code AntManCreativeSlotMixin}). All server-side, so nothing can be duplicated or lost. Death, /clear and the like still work;
 * if the suit goes that way he is put back to full size ({@link AntMan#tick}).
 */
public final class AntManLock {
	private AntManLock() {
	}

	/** He is tiny with the power on: his suit stays on. */
	public static boolean active(Player p) {
		if (AntManItems.HANK_SUIT == null || p == null) {
			return false;
		}
		AntManState s = AntMan.peek(p);
		return s != null && s.hasPower && s.size == AntManState.SIZE_TINY && !AntManAbilities.momentaryShrink(p);
	}

	/** {@code worn} (in an armour slot) can't come off right now. */
	public static boolean locks(Player p, ItemStack worn) {
		return worn != null && worn.getItem() instanceof AntManSuitItem && active(p);
	}

	/** Right-clicking armour on would swap off a locked piece. */
	public static boolean locksSwap(Player p, ItemStack held) {
		if (!active(p) || !(held.getItem() instanceof net.minecraft.world.item.Equipable eq)) {
			return false;
		}
		EquipmentSlot slot = eq.getEquipmentSlot();
		return slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && p.getItemBySlot(slot).getItem() instanceof AntManSuitItem;
	}

	public static void refused(Player p) {
		if (p instanceof ServerPlayer sp) {
			AntMan.say(sp, "message.projecthero.antman.grow_back_first", ChatFormatting.GRAY);
		}
	}
}
