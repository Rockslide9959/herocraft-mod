package com.projecthero.mod.ironman.ability;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Bridges the six universal ability slots to the Iron Man ability set (spec sections 30, 36).
 *
 * <p>{@link com.projecthero.mod.hero.AbilityRouter} gives Iron Man the slots (ahead of any experimental
 * power) whenever {@link #hasContext} is true. Two states:
 * <ul>
 *   <li><b>wearing a suit</b> -- all six slots route to that suit's ability layout;</li>
 *   <li><b>not wearing, but has developed a suit</b> -- no key does anything but say that {@code H} calls or puts on a suit
 *       ({@link IronManHKey}).</li>
 * </ul>
 */
public final class IronManAbilityManager {
	private IronManAbilityManager() {
	}

	/**
	 * True when the six slots should route to Iron Man: the player has the Tony Stark power AND is
	 * either wearing a suit, has developed one, or is carrying any Iron Man armour piece. (A Tony
	 * Stark player with no armour at all keeps their experimental-power slots.)
	 */
	public static boolean hasContext(ServerPlayer player) {
		if (!TonyStark.hasPower(player)) {
			return false;
		}
		if (IronManArmor.wearingAnyIronMan(player) || !TonyStark.builtSuitIds(player).isEmpty()) {
			return true;
		}
		net.minecraft.world.entity.player.Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (inv.getItem(i).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem) {
				return true;
			}
		}
		return false;
	}

	public static void handle(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		// v0.16.1: Ultron in the suit -- a hijack attempt eats the presses (6 break it), a locked suit does nothing
		if (com.projecthero.mod.ultron.contagion.SuitHijack.blocksAbilities(player, pressed)) {
			return;
		}
		// v0.17.7 (user): a Micro-Repeaters call with both gauntlets built on -- R fires Repulsor Blasts before the rest of the suit
		if (slot == AbilitySlot.SLOT_1 && com.projecthero.mod.ironman.suit.MicroRepeaterCall.repulsorKey(player, pressed)) {
			return;
		}
		String suitId = com.projecthero.mod.ironman.suit.SuitParts.suitId(player);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);

		if (suit != null) {
			// v0.18.11 (user): a suit still arriving in parts does what the parts that are on can do (the moves themselves ask SuitParts)
			boolean arriving = com.projecthero.mod.ironman.suit.MicroRepeaterCall.active(player);
			// v0.14.27: nothing fires until the suit-up has finished building every piece on
			if (!arriving && com.projecthero.mod.ironman.suit.IronManSuitUpManager.blockedWhileAssembling(player, pressed)) {
				return;
			}
			// v0.16.7 (user) Era II: nothing fires while a suit folds back into its portable form
			if (com.projecthero.mod.ironman.suit.PortableDeploy.running(player)) {
				return;
			}
			// v0.17.7 (user) Mk IV round 3: nor while its glass dome lifts off for the eject / seals on again after the climb in
			if (com.projecthero.mod.ironman.ability.era1.EraOneEject.domeBusy(player)) {
				return;
			}
			// v0.18.11 (user): Shift+C = the suit's own Sneak+C move and nothing else (stepping out, folding and ejecting are on H now,
			// IronManHKey); its release is taken at the top of AbilityRouter.handleInput
			if (slot == AbilitySlot.SLOT_6 && pressed && player.isShiftKeyDown()) {
				if (com.projecthero.mod.ironman.suit.SuitParts.covers(suit.id()) && IronManComicMoves.missing(player, suit.id(), com.projecthero.mod.ironman.suit.SuitParts.Need.WHOLE)) {
					return;
				}
				if (IronManSneakC.move(suit.id()) != null) {
					com.projecthero.mod.ironman.IronManFaceplate.autoClose(player);
					IronManSneakC.handle(player, suit.id(), true);
				}
				return;
			}
			// v0.15.3, explicit user request: using any suit ability seals an open faceplate (C -- store the suit -- doesn't)
			if (pressed && !IronManAbilities.SUIT_TOGGLE.equals(suit.abilityInSlot(slot.number()))) {
				com.projecthero.mod.ironman.IronManFaceplate.autoClose(player);
			}
			IronManAbilities.trigger(player, suit, slot.number(), pressed);
			return;
		}

		// No suit on: H calls one or puts one on (v0.18.11, user: it was C); every key says so
		if (pressed) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.call_armor_first",
					Component.keybind("key.projecthero.power_select")), true);
		}
	}
}
