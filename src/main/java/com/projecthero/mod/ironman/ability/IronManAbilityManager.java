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
 *   <li><b>not wearing, but has developed a suit</b> -- only slot 6 ({@code C}) is live, and it
 *       <b>calls the armour to you</b> (spec "changes 8" -- the Tony Stark power's summon ability).
 *       Slots 1-5 just remind you to suit up first.</li>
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
		String suitId = IronManArmor.wornSuitId(player);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);

		if (suit != null && IronManArmor.wearingAnyIronMan(player)) {
			// v0.14.27: nothing fires until the suit-up has finished building every piece on
			if (com.projecthero.mod.ironman.suit.IronManSuitUpManager.blockedWhileAssembling(player, pressed)) {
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
			// v0.17.7 Mk VI / Mk VII round (user): no portable fold on these two any more -- the Mk VI's Shift + hold C is the client's
			// Sentry Mode / Suitcase picker (its choice comes as an IronManActionPayload), the Mk VII's is Sentry Mode (held 0.5 s)
			if (slot == AbilitySlot.SLOT_6 && com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.ownsShiftC(suit.id())
					&& player.isShiftKeyDown()) {
				return;
			}
			if (slot == AbilitySlot.SLOT_6 && com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.ownsShiftC(suit.id())
					&& (player.isShiftKeyDown() || com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.holdingShiftC(player))) {
				com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.shiftCKey(player, pressed);
				return;
			}
			// v0.16.7 (user) Era II: on a suit with a portable form (v0.17.7: only the Hulkbuster's crate), HOLD Shift+C folds it back in
			if (slot == AbilitySlot.SLOT_6 && com.projecthero.mod.ironman.suit.PortableDeploy.foldsOnShiftC(suit.id())
					&& (player.isShiftKeyDown() || com.projecthero.mod.ironman.suit.PortableDeploy.holdingFold(player))) {
				com.projecthero.mod.ironman.suit.PortableDeploy.foldKey(player, suit, pressed);
				return;
			}
			// v0.16.7 (user) Era I: Shift+C is the emergency eject (hold 3 s) -- straight to it, past the overload / ceiling
			// locks (it is how you get out of a wrecked or locked suit); its release always reaches it too
			if (slot == AbilitySlot.SLOT_6 && suit.eraOne()
					&& (player.isShiftKeyDown() || com.projecthero.mod.ironman.ability.era1.EraOneEject.holding(player))) {
				com.projecthero.mod.ironman.ability.era1.IronManEraOne.ejectKey(player, suit, pressed);
				return;
			}
			// v0.15.3, explicit user request: using any suit ability seals an open faceplate (C -- store the suit -- doesn't)
			if (pressed && !IronManAbilities.SUIT_TOGGLE.equals(suit.abilityInSlot(slot.number()))) {
				com.projecthero.mod.ironman.IronManFaceplate.autoClose(player);
			}
			// v0.14.29 (agent D): Sneak+C while suited opens the Call Armour picker with "send home" for the worn suit
			// (it flies itself back to its platform for repair). Plain C is still suit-down; a suitcase mark (Mark 5)
			// keeps its own Sneak+C fold.
			// v0.15.15, explicit user request: Sneak+C (the picker / send home) is the Mark 8's alone -- on Marks 1-7 it does
			// nothing at all (plain C still takes the suit off)
			if (slot == AbilitySlot.SLOT_6 && player.isShiftKeyDown() && suit.markNumber() < 8) {
				return;
			}
			IronManAbilities.trigger(player, suit, slot.number(), pressed);
			return;
		}

		// Not wearing a valid suit -> slot 6 opens the call-armour picker, everything else nudges you to suit up.
		if (!pressed) {
			if (slot == AbilitySlot.SLOT_6) {
				com.projecthero.mod.ironman.suit.EraThreeCall.key(player, false); // v0.18.11: a tap calls the last suit, a hold opened the list
			}
			return;
		}
		if (slot == AbilitySlot.SLOT_6 && com.projecthero.mod.ironman.suit.IronManSuitCall.repeaterKey(player)) {
			return; // v0.17.7 (user): Micro-Repeaters worn -- C calls your sentry back / opens the picker, Shift+C always the picker
		}
		if (slot == AbilitySlot.SLOT_6 && com.projecthero.mod.ironman.suit.EraThreeCall.key(player, true)) {
			return; // v0.18.11 Era III (user): a parked Sentry Age suit comes to you with no Stark Gear at all
		}
		if (slot == AbilitySlot.SLOT_6 && com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.unsuitedC(player)) {
			return; // v0.17.7 (user): your Silver Centurion sentry nearby -- C cycles Stay / Defense / Follow, Sneak+C calls it back in
		}
		if (slot == AbilitySlot.SLOT_6) {
			// "changes 19": plain C auto-equips a full inventory suit; sneak + C opens the picker.
			// v0.15.7: with the Colantotte Bracelets on, plain C calls the Mark 7
			// v0.15.15, explicit user request: the call picker only opens with the Stark Glasses on -- otherwise plain C is
			// the bracelet call / putting on a carried suit, and anything else (or Sneak+C) quietly does nothing
			com.projecthero.mod.ironman.suit.IronManSuitCall.unsuitedC(player);
		} else {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.call_armor_first",
					Component.keybind("key.projecthero.ability_6")), true);
		}
	}
}
