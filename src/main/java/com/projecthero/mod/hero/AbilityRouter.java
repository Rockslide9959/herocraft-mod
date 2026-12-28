package com.projecthero.mod.hero;

import com.projecthero.mod.power.ThorPassives;
import com.projecthero.mod.power.ThorPowers;
import com.projecthero.mod.worthiness.Worthiness;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-authoritative dispatch for the six universal ability slots. Resolves the player's current
 * control context and hands the input to the right place. The client only ever <em>requests</em> an
 * activation (see {@link com.projecthero.mod.network.AbilityInputPayload}); everything is validated
 * here and downstream.
 *
 * <h2>Context priority (spec 0.2 / 0.3)</h2>
 * <ol>
 *   <li><b>Thor</b> -- if the player currently has Thor's control context (worthy, and either holding
 *       Mjolnir or the bound owner). The experimental system never steals the slots from Thor while
 *       Thor should have them.</li>
 *   <li><b>Active experimental power</b> -- otherwise, whichever mutation the player has selected.</li>
 *   <li><b>Nothing</b> -- input is ignored.</li>
 * </ol>
 */
public final class AbilityRouter {
	private AbilityRouter() {
	}

	public static boolean hasThorContext(ServerPlayer player) {
		return Worthiness.isWorthy(player)
				&& (ThorPowers.isHoldingThorWeapon(player) || ThorPassives.hasPowerOfThor(player));
	}

	/** No power, suit or machine of any system takes a key press right now. */
	public static boolean keysLocked(ServerPlayer player) {
		return com.projecthero.mod.spin.quest.SpinRace.blocksKeys(player) // v0.18.2: racing Gyro
				|| com.projecthero.mod.mutant.MutantAwakening.active(player) // v0.18.2: the X-Gene is waking up
				|| com.projecthero.mod.omnitrix.alien.cannonbolt.CannonboltStow.stowed(player) // v0.17.2: along for the ride in Cannonbolt's ball
				|| com.projecthero.mod.cyborg.CyborgOrigin.helpless(player) // v0.17.7: blown apart by the crude Mother Box
				|| com.projecthero.mod.stand.TimeStop.actionsLocked(player); // v0.17.2: frozen in stopped time (v0.17.4: or speeding through it)
	}

	public static void handleInput(ServerPlayer player, int slotNumber, boolean pressed) {
		if (slotNumber < 1 || slotNumber > 8) {
			return;
		}
		// v0.18.11: a held Iron Man Sneak+C always gets its release, whatever is worn or takes the key by now
		if (!pressed && slotNumber == AbilitySlot.SLOT_6.number()) {
			com.projecthero.mod.ironman.ability.IronManSneakC.release(player);
		}
		// v0.16.1: an Ultron Hijacker's latch / Prime's Network Override jams ability keys (presses only; releases pass)
		if (com.projecthero.mod.ultron.UltronJam.blocks(player, slotNumber, pressed)) {
			return;
		}
		// presses only; releases pass so held moves end
		if (pressed && keysLocked(player)) {
			return;
		}
		// v0.18.11: in Power Cuffs no key does anything, a machine's (Iron Man suit, sent suit, Power Armour, the Punisher's kit) neither
		if (pressed && com.projecthero.mod.dampener.PowersOff.cuffed(player)) {
			PowerSuppression.refuse(player);
			return;
		}
		AbilitySlot slot = AbilitySlot.byNumber(slotNumber);
		// v0.18.11 (user): in a suit a squad mate sent, R is that suit's Repulsor Blast, whatever power they have (or none)
		if (slot == AbilitySlot.SLOT_1 && com.projecthero.mod.ironman.entity.LentRepulsor.key(player, pressed)) {
			return;
		}
		// v0.18.11 (user): X at your own standing Mk XII cloaks / uncloaks it, whatever other power has X
		if (pressed && slot == AbilitySlot.SLOT_3 && com.projecthero.mod.ironman.ability.era1.EraThreeWraith.sentryKey(player, true)) {
			return;
		}
		// v0.18.11 Shang-Chi: in the Temple Master's court and the martial artist's lessons all powers are off but the kung fu itself
		if (com.projecthero.mod.shangchi.temple.MasterTrial.kungFu(player)) {
			com.projecthero.mod.shangchi.ShangAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.16.7: Erased (Eraser Head) -- no power of any system takes a key press (releases pass so held moves end;
		// an Iron Man suit and the Punisher's kit are machines, not powers, and keep working)
		if (PowerSuppression.blocksAbility(player, slot, pressed)) {
			return;
		}
		// v0.17.5: Power Armour (a Secondary power) -- while in a suit (or stepping into / out of one) its kit owns R/G/Z/X/C/V
		// ahead of every Primary, whose keys are suppressed (its passives keep running); H / N presses are swallowed
		if (com.projecthero.mod.powerarmour.PowerArmour.ownsKeys(player)) {
			if (!slot.isUtility()) {
				com.projecthero.mod.powerarmour.kit.PowerArmourAbilityManager.handle(player, slot, pressed);
			}
			return;
		}
		// v0.17.5 (user: "make falcons powers a secondary power"): the Falcon gear, on Power Armour's terms -- while the full set is
		// on and live its kit owns R/G/Z/X/C/V ahead of every Primary (whose passives keep running); H / N presses are swallowed
		// v0.17.5 (user: "you only get symbiote moveset if player transforms into symbiote armour while having a primary power"): a
		// Normal Symbiote host with the suit on owns R/G/Z/X/C/V ahead of every Primary (whose passives keep running); H / N presses
		// are swallowed. With the suit off a stacked Primary keeps its keys (the Symbiote is dormant).
		if (com.projecthero.mod.symbiote.Symbiote.isNormalHost(player) && com.projecthero.mod.symbiote.Symbiote.isActive(player)
				&& !com.projecthero.mod.powerarmour.PowerArmour.ownsKeys(player)) {
			if (!slot.isUtility()) {
				com.projecthero.mod.symbiote.SymbioteAbilityManager.handle(player, slot, pressed);
			}
			return;
		}
		if (com.projecthero.mod.falcon.FalconAbilityManager.hasContext(player)) {
			if (!slot.isUtility()) {
				com.projecthero.mod.falcon.FalconAbilityManager.handle(player, slot, pressed);
			}
			return;
		}
		// v0.18.11: the Ant-Man suit, on the Falcon's terms (a Secondary power over any Primary); its H / Shift+H / N are its own payload
		if (com.projecthero.mod.antman.AntManAbilityManager.hasContext(player)) {
			if (!slot.isUtility()) {
				com.projecthero.mod.antman.AntManAbilityManager.handle(player, slot, pressed);
			}
			return;
		}
		if (slot.isUtility()) {
			// v0.13.22: H / N (slots 7-8) are mutation-only -- the client only sends them when no Hero-Tier power
			// owns the key (or with Alt held), so they skip the whole hero chain and go straight to the mutation.
			if (com.projecthero.mod.titanshifter.TitanShifter.phase(player).insideForm()
					|| com.projecthero.mod.hulk.Hulk.isHulk(player)) {
				return;
			}
			// v0.17.1 (user: "make the detransform keybind N"): an Omnitrix wearer's N is the watch's (an alien turns back)
			if (slot == AbilitySlot.SLOT_8 && com.projecthero.mod.omnitrix.OmnitrixAbilityManager.hasContext(player)) {
				com.projecthero.mod.omnitrix.OmnitrixAbilityManager.handle(player, slot, pressed);
				return;
			}
			// v0.17.2: a Stand user's N strikes the chosen pose (Shift+N is the Stand Menu, client-side)
			if (slot == AbilitySlot.SLOT_8 && com.projecthero.mod.stand.StandAbilityManager.hasContext(player)) {
				com.projecthero.mod.stand.StandAbilityManager.handle(player, slot, pressed);
				return;
			}
			// v0.17.3 (tester): Black Panther's N is the vibranium claws, Shift+N the mask
			if (slot == AbilitySlot.SLOT_8 && com.projecthero.mod.blackpanther.BlackPantherAbilityManager.hasContext(player)) {
				com.projecthero.mod.blackpanther.BlackPantherAbilityManager.handle(player, slot, pressed);
				return;
			}
			// v0.17.5 (user): a Super Soldier in the Captain America Battle Suit top -- N puts the shield in the suit's slot / takes it out
			if (slot == AbilitySlot.SLOT_8 && com.projecthero.mod.supersoldier.SuperSoldierAbilityManager.ownsN(player)) {
				com.projecthero.mod.supersoldier.SuperSoldierAbilityManager.handleN(player, pressed);
				return;
			}
			// v0.18.11 (user): N with the Extremis virus -- tap: the inner suit; hold: its armour to him or back (Shift+N is the Stark Gear, client-side)
			if (slot == AbilitySlot.SLOT_8 && com.projecthero.mod.ironman.extremis.Extremis.has(player) && ExperimentalPowers.getActive(player) == null) {
				com.projecthero.mod.ironman.extremis.ExtremisCall.key(player, pressed);
				return;
			}
			// Sneak + N fires a power combo when the player owns a matching pair of mutations (v0.13.22)
			if (slot == AbilitySlot.SLOT_8 && player.isShiftKeyDown()
					&& com.projecthero.mod.hero.power.ComboMoves.available(player) != null) {
				if (pressed) {
					com.projecthero.mod.hero.power.ComboMoves.tryFire(player);
				}
				return;
			}
			// v0.17.1 (user): N is the Speed Force Speedster's Rescue Run
			if (slot == AbilitySlot.SLOT_8 && com.projecthero.mod.speedforce.SpeedForceAbilityManager.hasContext(player)) {
				com.projecthero.mod.speedforce.SpeedForceAbilityManager.handle(player, slot, pressed);
				return;
			}
			// v0.18.2 (user): Shazam transformed (champion or family) -- N puts the hood up or down
			if (slot == AbilitySlot.SLOT_8 && com.projecthero.mod.shazam.ShazamHood.ownsN(player)) {
				if (pressed) {
					com.projecthero.mod.shazam.ShazamHood.toggle(player);
				}
				return;
			}
			// v0.18.2 (user): Shazam's champion in his base form -- N switches between regular and child size
			if (slot == AbilitySlot.SLOT_8 && com.projecthero.mod.shazam.ShazamSize.ownsN(player)) {
				if (pressed) {
					com.projecthero.mod.shazam.ShazamSize.toggle(player);
				}
				return;
			}
			dispatchExperimental(player, slot, pressed);
			return;
		}

		// Titan Shifter: nothing else (including Call Armour) may fire from inside a Titan.
		if (com.projecthero.mod.titanshifter.TitanShifter.phase(player).insideForm()) {
			if (com.projecthero.mod.titanshifter.TitanShifterAbilityManager.hasContext(player)) {
				com.projecthero.mod.titanshifter.TitanShifterAbilityManager.handle(player, slot, pressed);
			}
			return;
		}

		// v0.17.1: the Omnitrix -- the watch locks every other power out, so its wearer's keys are always its own
		if (com.projecthero.mod.omnitrix.OmnitrixAbilityManager.hasContext(player)) {
			com.projecthero.mod.omnitrix.OmnitrixAbilityManager.handle(player, slot, pressed);
			return;
		}

		// The Hulk (v0.13.12): while he is out, the six keys are his, whatever second power the player holds.
		if (com.projecthero.mod.hulk.Hulk.isHulk(player)) {
			com.projecthero.mod.hulk.HulkAbilityManager.handle(player, slot, pressed);
			return;
		}

		// v0.17.5: Sentry -- the golden kit (or Void Form); while the Void has the body every key is dead
		if (com.projecthero.mod.sentry.SentryAbilityManager.hasContext(player)) {
			com.projecthero.mod.sentry.SentryAbilityManager.handle(player, slot, pressed);
			return;
		}

		// Moon Knight (v0.13.19): while the suit is on, the six keys are his (TAP / HOLD / SNEAK+KEY).
		if (com.projecthero.mod.moonknight.ability.MoonKnightAbilityManager.hasContext(player)) {
			com.projecthero.mod.moonknight.ability.MoonKnightAbilityManager.handle(player, slot, pressed);
			return;
		}

		// v0.17.3: Shazam -- while transformed (the champion or a Shazam Family member) the six keys are his lightning
		if (com.projecthero.mod.shazam.ShazamAbilityManager.hasContext(player)) {
			com.projecthero.mod.shazam.ShazamAbilityManager.handle(player, slot, pressed);
			return;
		}

		if (hasThorContext(player)) {
			ThorAbilityAdapter.handle(player, slot, pressed);
			return;
		}

		// v0.18.11 (user): the Extremis inner suit with no armour over it: R and X
		if (ExperimentalPowers.getActive(player) == null && com.projecthero.mod.ironman.extremis.Undersheath.key(player, slot, pressed)) {
			return;
		}
		// Iron Man takes the slots ahead of any experimental power whenever the player has the Tony
		// Stark power AND is wearing an Iron Man suit -- so each Mark's ability set is (Tony Stark +
		// active suit). Server-authoritative: every downstream ability re-checks power + suit + energy.
		// v0.18.11 (user): without a suit on nothing of his has X, so it is his standing Mk XII's from anywhere near
		if (pressed && slot == AbilitySlot.SLOT_3 && (ExperimentalPowers.getActive(player) == null
				|| com.projecthero.mod.ironman.ability.IronManAbilityManager.hasContext(player))
				&& com.projecthero.mod.ironman.ability.era1.EraThreeWraith.sentryKey(player, false)) {
			return;
		}
		if (com.projecthero.mod.ironman.ability.IronManAbilityManager.hasContext(player)) {
			com.projecthero.mod.ironman.ability.IronManAbilityManager.handle(player, slot, pressed);
			return;
		}

		// Spider-Man takes the slots ahead of an experimental power, but only while the player has not
		// deliberately selected one of their mutations from the power wheel -- picking "none" there is
		// how a Spider-Man who also owns mutations comes back to the web kit. His passives (wall
		// crawling, Spider Sense, the double jump) never depend on this and stay on either way.
		if (com.projecthero.mod.spider.SpiderManAbilityManager.hasContext(player)) {
			com.projecthero.mod.spider.SpiderManAbilityManager.handle(player, slot, pressed);
			return;
		}

		// Max Steel takes the slots ahead of an experimental power on the same terms as Spider-Man:
		// the player has the Hero-Tier power and has not deliberately selected a mutation from the
		// wheel. Server-authoritative -- every ability re-checks power, transformed state and energy.
		if (com.projecthero.mod.maxsteel.MaxSteelAbilityManager.hasContext(player)) {
			com.projecthero.mod.maxsteel.MaxSteelAbilityManager.handle(player, slot, pressed);
			return;
		}

		// The Punisher takes the slots ahead of an experimental power on the same terms: has the
		// Hero-Tier power and has not selected a mutation from the wheel. Server-authoritative.
		if (com.projecthero.mod.punisher.PunisherAbilityManager.hasContext(player)) {
			com.projecthero.mod.punisher.PunisherAbilityManager.handle(player, slot, pressed);
			return;
		}

		// Green Lantern takes the slots ahead of an experimental power on the same terms as every other
		// Hero-Tier power: has the power and has not selected a mutation from the wheel.
		if (com.projecthero.mod.greenlantern.GreenLanternAbilityManager.hasContext(player)) {
			com.projecthero.mod.greenlantern.GreenLanternAbilityManager.handle(player, slot, pressed);
			return;
		}

		// Wolverine (v0.12.1) takes the slots on the same terms as every other Hero-Tier power: has the
		// power and has not selected a mutation from the wheel. R/G/Z/X/C/V stay Ability 1-6 for everyone.
		if (com.projecthero.mod.wolverine.WolverineAbilityManager.hasContext(player)) {
			com.projecthero.mod.wolverine.WolverineAbilityManager.handle(player, slot, pressed);
			return;
		}

		// All Might (v0.12.33) takes the slots on the same terms: has the power and has not selected a mutation. v0.16.7: One For All
		// is a Quirk -- at its old priority its keys go through the Quirk core (debounce, Erased) to its kit (OneForAllKit)
		if (com.projecthero.mod.allmight.AllMightAbilityManager.hasContext(player)) {
			com.projecthero.mod.quirk.QuirkAbilityManager.handle(player, slot, pressed);
			return;
		}

		// The Hulk (v0.13.12) takes the slots on the same terms: has the Gamma power and has not selected a mutation.
		if (com.projecthero.mod.hulk.HulkAbilityManager.hasContext(player)) {
			com.projecthero.mod.hulk.HulkAbilityManager.handle(player, slot, pressed);
			return;
		}

		// Super Soldier (v0.14.8) takes the slots on the same terms: has the serum power and has not selected a mutation.
		if (com.projecthero.mod.supersoldier.SuperSoldierAbilityManager.hasContext(player)) {
			com.projecthero.mod.supersoldier.SuperSoldierAbilityManager.handle(player, slot, pressed);
			return;
		}
		// The Kryptonian (v0.14.8) takes the slots on the same terms: has the power and has not selected a mutation.
		if (com.projecthero.mod.kryptonian.KryptonianAbilityManager.hasContext(player)) {
			com.projecthero.mod.kryptonian.KryptonianAbilityManager.handle(player, slot, pressed);
			return;
		}
		// Nova (v0.15.13) takes the slots on the same terms: has the power and has not selected a mutation.
		if (com.projecthero.mod.nova.NovaAbilityManager.hasContext(player)) {
			com.projecthero.mod.nova.NovaAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.17.3: Undead (Undead Unluck), on the same terms
		if (com.projecthero.mod.undead.UndeadAbilityManager.hasContext(player)) {
			com.projecthero.mod.undead.UndeadAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.17.3: the Saiyan, on the same terms
		if (com.projecthero.mod.saiyan.SaiyanAbilityManager.hasContext(player)) {
			com.projecthero.mod.saiyan.SaiyanAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.17.3: the Spin (the Spin), on the same terms
		if (com.projecthero.mod.spin.SpinAbilityManager.hasContext(player)) {
			com.projecthero.mod.spin.SpinAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.17.3: Starfire, on the same terms
		if (com.projecthero.mod.starfire.StarfireAbilityManager.hasContext(player)) {
			com.projecthero.mod.starfire.StarfireAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.17.3: Raven (Teen Titans), on the same terms
		if (com.projecthero.mod.raven.RavenAbilityManager.hasContext(player)) {
			com.projecthero.mod.raven.RavenAbilityManager.handle(player, slot, pressed);
			return;
		}

		// v0.17.3: Beast Boy, on the same terms
		if (com.projecthero.mod.beastboy.BeastBoyAbilityManager.hasContext(player)) {
			com.projecthero.mod.beastboy.BeastBoyAbilityManager.handle(player, slot, pressed);
			return;
		}

		// v0.17.3: Doctor Fate, on the same terms
		if (com.projecthero.mod.doctorfate.DoctorFateAbilityManager.hasContext(player)) {
			com.projecthero.mod.doctorfate.DoctorFateAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.18.7: Luffy, on the same terms
		if (com.projecthero.mod.luffy.LuffyAbilityManager.hasContext(player)) {
			com.projecthero.mod.luffy.LuffyAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.18.7: Asta, on the same terms
		if (com.projecthero.mod.asta.AstaAbilityManager.hasContext(player)) {
			com.projecthero.mod.asta.AstaAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.18.11: the Viltrumite power, on the same terms
		if (com.projecthero.mod.viltrumitepower.VpKeys.hasContext(player)) {
			com.projecthero.mod.viltrumitepower.VpKeys.handle(player, slot, pressed);
			return;
		}
		// v0.18.11: Shang-Chi, on the same terms
		if (com.projecthero.mod.shangchi.ShangAbilityManager.hasContext(player)) {
			com.projecthero.mod.shangchi.ShangAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.18.2: Arthur Pendragon, on the same terms
		if (com.projecthero.mod.arthur.ArthurAbilityManager.hasContext(player)) {
			com.projecthero.mod.arthur.ArthurAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.17.3: Vision, on the same terms
		if (com.projecthero.mod.vision.VisionAbilityManager.hasContext(player)) {
			com.projecthero.mod.vision.VisionAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.18.2: Gambit, on the same terms
		if (com.projecthero.mod.gambit.GambitAbilityManager.hasContext(player)) {
			com.projecthero.mod.gambit.GambitAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.18.2: Adam Warlock, on the same terms
		if (com.projecthero.mod.rogue.RogueMod.hasContext(player)) { // v0.18.2: Rogue
			com.projecthero.mod.rogue.RogueMod.handle(player, slot, pressed);
			return;
		}
		if (com.projecthero.mod.adamwarlock.AdamWarlockAbilityManager.hasContext(player)) {
			com.projecthero.mod.adamwarlock.AdamWarlockAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.17.3: Black Panther, on the same terms
		if (com.projecthero.mod.doomarmour.DoomArmourKeys.hasContext(player)) { // v0.18.11: Doom's Armour
			com.projecthero.mod.doomarmour.DoomArmourKeys.handle(player, slot, pressed);
			return;
		}
		if (com.projecthero.mod.blackpanther.BlackPantherAbilityManager.hasContext(player)) {
			com.projecthero.mod.blackpanther.BlackPantherAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.16.5: Blue Beetle, on the same terms
		if (com.projecthero.mod.bluebeetle.BlueBeetleAbilityManager.hasContext(player)) {
			com.projecthero.mod.bluebeetle.BlueBeetleAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.16.5: Cyborg, on the same terms
		if (com.projecthero.mod.cyborg.CyborgAbilityManager.hasContext(player)) {
			com.projecthero.mod.cyborg.CyborgAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.17.1: the Silver Surfer, on the same terms
		if (com.projecthero.mod.silversurfer.SilverSurferAbilityManager.hasContext(player)) {
			com.projecthero.mod.silversurfer.SilverSurferAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.17.1: the Speed Force Speedster, on the same terms
		if (com.projecthero.mod.speedforce.SpeedForceAbilityManager.hasContext(player)) {
			com.projecthero.mod.speedforce.SpeedForceAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.18.7: a Dino Charge Ranger (their own core), on the same terms
		if (com.projecthero.mod.dinocharge.RangerAbilityManager.hasContext(player)) {
			com.projecthero.mod.dinocharge.RangerAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.16.6: a Miraculous holder (Ladybug / Cat Noir / Rena Rouge), on the same terms
		if (com.projecthero.mod.miraculous.MiraculousAbilityManager.hasContext(player)) {
			com.projecthero.mod.miraculous.MiraculousAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.16.7: a Quirk holder, on the same terms
		if (com.projecthero.mod.quirk.QuirkAbilityManager.hasContext(player)) {
			com.projecthero.mod.quirk.QuirkAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.16.5: Ghost Rider, on the same terms
		if (com.projecthero.mod.ghostrider.GhostRiderAbilityManager.hasContext(player)) {
			com.projecthero.mod.ghostrider.GhostRiderAbilityManager.handle(player, slot, pressed);
			return;
		}
		// v0.17.2: a Stand user, on the same terms
		if (com.projecthero.mod.stand.StandAbilityManager.hasContext(player)) {
			com.projecthero.mod.stand.StandAbilityManager.handle(player, slot, pressed);
			return;
		}

		// v0.16.7 (user, Titan revamp): a Titan Shifter in human form -- Partial Shifting on R / G / X (tap and Shift)
		if (com.projecthero.mod.titanshifter.TitanShifterAbilityManager.hasHumanContext(player)) {
			com.projecthero.mod.titanshifter.TitanShifterAbilityManager.handleHuman(player, slot, pressed);
			return;
		}

		// A Normal Symbiote host (bonded, suit active, NOT also Spider-Man -- that combination is Black
		// Suit Spider-Man and stays on SpiderManAbilityManager above) gets its own six tendril/mobility/
		// defence abilities. v0.17.5: with the suit on it is routed near the top (ahead of every Primary); this
		// is the suit-off case for a host with NO Primary power (hasContext is false for a stacked, suit-off host).
		if (com.projecthero.mod.symbiote.SymbioteAbilityManager.hasContext(player)) {
			com.projecthero.mod.symbiote.SymbioteAbilityManager.handle(player, slot, pressed);
			return;
		}

		dispatchExperimental(player, slot, pressed);
	}

	/** Hands one slot edge to the selected experimental power's handler (cooldown / activation-mode aware). */
	public static void dispatchExperimental(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		Power active = ExperimentalPowers.getActive(player);
		if (active == null || !ExperimentalPowers.owns(player, active)) {
			return;
		}

		Ability ability = active.ability(slot);
		if (ability == null) {
			return;
		}
		AbilityHandler handler = AbilityHandlers.get(active, ability);
		AbilityContext ctx = new AbilityContext(player, active, ability, pressed);

		if (handler == null) {
			if (pressed) {
				player.displayClientMessage(Component.translatable("message.projecthero.ability.not_implemented",
						Component.translatable(ability.nameKey())), true);
			}
			return;
		}

		// v0.16.6: a key with a hold move (HoldTap) resolves tap vs hold itself; a tap replays the normal key-down below
		if (HoldTap.onEdge(player, active, ability, slot, pressed, () -> runActivation(player, ability, handler,
				new AbilityContext(player, active, ability, true), true))) {
			return;
		}
		runActivation(player, ability, handler, ctx, pressed);
	}

	/** The activation-mode switch for one slot edge (split out in v0.16.6 so HoldTap can replay a tap). */
	private static void runActivation(ServerPlayer player, Ability ability, AbilityHandler handler, AbilityContext ctx, boolean pressed) {
		switch (ability.activation()) {
			case INSTANT -> {
				if (pressed) {
					// v0.17.5: a Shift move with its own cooldown is not held up by the plain move's
					if (!(player.isShiftKeyDown() && handler.shiftHasOwnCooldown()) && !handler.bypassesRouterCooldown(ctx) && !ctx.cooldownReady()) {
						player.displayClientMessage(Component.translatable("message.projecthero.ability.on_cooldown",
								Component.translatable(ability.nameKey()),
								String.format(java.util.Locale.ROOT, "%.1f", ctx.cooldownRemaining() / 20.0f)), true);
						return;
					}
					handler.onActivate(ctx);
				}
			}
			case HOLD, CHARGE -> {
				if (pressed) {
					handler.onActivate(ctx);
				} else {
					handler.onRelease(ctx);
				}
			}
			case TOGGLE -> {
				if (pressed) {
					boolean now = !ctx.isToggled();
					ctx.setToggled(now);
					if (now) {
						handler.onToggleOn(ctx);
					} else {
						handler.onToggleOff(ctx);
					}
				}
			}
			case CYCLE -> {
				if (pressed) {
					handler.onCycle(ctx);
				}
			}
		}
	}

	/** Called once per player per server tick (from {@code ProjectHeroMod}). */
	public static void serverTick(ServerPlayer player) {
		ExperimentalPowers.serverTick(player);
		// v0.16.6: hold moves on mutation keys (a key held 0.6 s)
		HoldTap.tick(player);
		// v0.13.22: re-evaluate the mutation overlay flags everyone else sees (cheap: every 4th tick, syncs on change)
		com.projecthero.mod.hero.visual.MutationVisuals.tick(player);
		// Spider-Man's own upkeep runs regardless of which power holds the slots, because his
		// passives do too.
		com.projecthero.mod.spider.SpiderManAbilityManager.serverTick(player);
		// Spider Adhesion (the un-evolved power) still needs the adhesion engine's server half, and it
		// is not a Hero Class so nothing above covers it.
		if (!com.projecthero.mod.spider.SpiderMan.hasPower(player)) {
			com.projecthero.mod.spider.SpiderClimb.serverTick(player);
		}
		// Max Steel's energy / transform / mode upkeep runs regardless of which power holds the slots.
		com.projecthero.mod.maxsteel.MaxSteelAbilityManager.serverTick(player);
		com.projecthero.mod.punisher.PunisherAbilityManager.serverTick(player);
		com.projecthero.mod.greenlantern.GreenLanternAbilityManager.serverTick(player);
		com.projecthero.mod.wolverine.WolverineAbilityManager.serverTick(player);
		com.projecthero.mod.titanshifter.TitanShifterAbilityManager.serverTick(player);
		com.projecthero.mod.allmight.AllMightAbilityManager.serverTick(player);
		// v0.13.11: the Hulk -- rage, the change, the size easing, regeneration
		com.projecthero.mod.hulk.Hulk.tick(player);
		// v0.14.8: the Kryptonian -- Solar Energy, sun healing, kryptonite, flight, the running moves
		com.projecthero.mod.kryptonian.Kryptonian.tick(player);
		// v0.15.13: Nova -- the Nova Force, flight, the running moves
		com.projecthero.mod.nova.Nova.tick(player);
		// v0.16.5: Ghost Rider -- Hellfire, Vengeance, passives, the running moves
		com.projecthero.mod.ghostrider.GhostRider.tick(player);
		// v0.17.2: Stands -- Stamina, the pose, the running moves
		com.projecthero.mod.stand.Stands.tick(player);
		// v0.16.6: the Miraculous holders -- the countdown, the Kwami, the running moves
		com.projecthero.mod.miraculous.Miraculous.tick(player);
		com.projecthero.mod.dinocharge.Rangers.tick(player); // v0.18.7
		// v0.16.7: the Quirk holders -- the meter, overload, the running moves
		com.projecthero.mod.quirk.Quirks.tick(player);
		// v0.16.5: Cyborg -- the Power Core, passives, the running moves, hacked machines
		com.projecthero.mod.cyborg.Cyborg.tick(player);
		// v0.17.1: the Falcon -- the gear check (grants / removes the power), Thrust, the glide, the running moves, Redwing
		com.projecthero.mod.falcon.Falcon.tick(player);
		// v0.18.11: Ant-Man -- the suit check (grants / removes the power), size, the tanks, Giant-Man's footfalls, the running moves
		com.projecthero.mod.antman.AntMan.tick(player);
		// v0.17.1: the Silver Surfer -- the Power Cosmic, passives, the board, the running moves
		com.projecthero.mod.silversurfer.SilverSurfer.tick(player);
		// v0.17.1: the Speed Force Speedster -- momentum, the Speed Force, passives, the running moves (and the awakening watch)
		com.projecthero.mod.speedforce.SpeedForceSpeedster.tick(player);
		// v0.17.1: the Omnitrix -- the 3-minute timer, the recharge, the alien kit's running moves
		com.projecthero.mod.omnitrix.Omnitrix.tick(player);
		// v0.16.5: Blue Beetle -- Scarab Energy, the wings, Adaptation clock, the running moves
		com.projecthero.mod.bluebeetle.BlueBeetle.tick(player);
		com.projecthero.mod.blackpanther.BlackPanther.tick(player); // v0.17.3
		com.projecthero.mod.doomarmour.DoomArmour.tick(player); // v0.18.11
		com.projecthero.mod.undead.Undead.tick(player); // v0.17.3
		com.projecthero.mod.saiyan.potara.PotaraEarringItem.enforce(player); // v0.18.2: only a Saiyan wears a Potara Earring
		com.projecthero.mod.saiyan.item.SaiyanOutfitItem.enforce(player); // v0.18.2: only a Saiyan wears the Goku and Vegeta outfits -- checked for everyone
		com.projecthero.mod.saiyan.Saiyan.tick(player); // v0.17.3: Ki, the form, mastery, flight
		com.projecthero.mod.spin.Spin.tick(player); // v0.17.3: the Spin bar, the holds, Ball Breaker, Spin Shield, Valkyrie
		com.projecthero.mod.starfire.Starfire.tick(player); // v0.17.3: the Starbolt bar, Joy/Fury, flight, the running moves
		com.projecthero.mod.raven.Raven.tick(player); // v0.17.3: Raven -- Dark Energy, Composure, the leak, flight, the running moves
		com.projecthero.mod.beastboy.BeastBoy.tick(player); // v0.17.3: Beast Boy -- stamina, the form, the fever and the ocelot's bite
		com.projecthero.mod.shazam.Shazam.tick(player); // v0.17.3: Shazam -- passives, the Lightning bar, the moves, flight, family time
		com.projecthero.mod.doctorfate.DoctorFate.tick(player); // v0.17.3: Doctor Fate -- Dominion, the helmet, Possession, bargains, spells
		com.projecthero.mod.vision.Vision.tick(player); // v0.17.3: Vision -- the Mind Stone bar, the body, the toggles, flight, the moves
		com.projecthero.mod.gambit.Gambit.tick(player); // v0.18.2: Gambit -- the Kinetic Charge bar, the moves, the pair rule with Rogue (everyone)
		com.projecthero.mod.adamwarlock.AdamWarlock.tick(player); // v0.18.2: Adam Warlock -- both bars, the body, the cocoon, flight, the moves
		com.projecthero.mod.asta.Asta.tick(player); // v0.18.7: Asta -- stamina, forms, swords, training, the moves
		com.projecthero.mod.shangchi.ShangChi.tick(player); // v0.18.11: Shang-Chi -- the Ten Rings, his moves and what the rings make
		com.projecthero.mod.viltrumitepower.ViltrumitePower.tick(player); // v0.18.11
		com.projecthero.mod.arthur.Arthur.tick(player); // v0.18.2: Arthur Pendragon -- mana, the 13 Seals, Excalibur, the passives, the moves
		com.projecthero.mod.luffy.Luffy.tick(player); // v0.18.7: Luffy -- stamina, the Gears, Haki, the water, the moves
		com.projecthero.mod.rogue.Rogue.tick(player); // v0.18.2: Rogue -- the moves, flight, what she stole, her bare skin
		com.projecthero.mod.mutant.MutantMod.tick(player); // v0.18.2: the X-Gene awakening
		com.projecthero.mod.sentry.Sentry.tick(player); // v0.17.5: Sentry -- Sun and Void, the moves, flight, the Void's takeover
		// v0.13.19: Moon Knight -- Vengeance drain, the Fracture, Khonshu's Resurrection recharge, the suit
		com.projecthero.mod.moonknight.MoonKnight.tick(player);
		com.projecthero.mod.moonknight.ability.MoonKnightAbilityManager.serverTick(player);
		// v0.14.8: Super Soldier -- passive stat reconcile, move timers, ultimate
		com.projecthero.mod.supersoldier.SuperSoldierAbilityManager.serverTick(player);
		// v0.6.20: the Spider-Man costume mask (H key) is tied to the costume, not the power, so its
		// "mask can't stay off once the hood comes off" reconcile has to run for every player.
		com.projecthero.mod.spider.SpiderMask.reconcile(player);
		// v0.9.4: only the Punisher may wear the Punisher tactical armour -- eject it from anyone else.
		com.projecthero.mod.punisher.PunisherArmorGate.enforce(player);
		// v0.9.14: the Symbiote's own upkeep (transform clock, re-equip/deleteLoose backstop) now runs
		// for EVERY player unconditionally -- it used to piggyback on SpiderManAbilityManager's tick and
		// silently never ran for a non-Spider-Man (Normal) host.
		com.projecthero.mod.symbiote.Symbiote.tick(player);
		// The Symbiote suit is power equipment -- strip it from anyone who is not an active bonded
		// Symbiote host of either variant (traded away, chest-stored, ground pickup) so no duplicate
		// suit can exist.
		com.projecthero.mod.symbiote.Symbiote.enforce(player);
		// v0.13.11: Agent Venom's swing fall-guard, Unleashed timer and suit stats (cheap when idle)
		com.projecthero.mod.symbiote.SymbioteAgentVenomAbilities.serverTick(player);
		// v0.9.14: a Normal Symbiote host's own tendril/leap/slam/shield/Frenzy upkeep (cooldowns,
		// Frenzy/Shield timers, wall assistance) -- independent of whether it currently holds the
		// ability slots.
		com.projecthero.mod.symbiote.SymbioteAbilityManager.serverTick(player);
		com.projecthero.mod.symbiote.SymbiotePassives.tick(player);
		// v0.9.23: the Symbiote health bar, its warnings, arrow-catching, blade/spikes upkeep, and the
		// crouch-cloak + bare-hand mining passives.
		com.projecthero.mod.symbiote.SymbioteVitalsManager.tick(player);
		// v0.9.24: the Symbiote's context-aware voice -- watches the fight and says the most relevant thing.
		com.projecthero.mod.symbiote.SymbioteDialogue.tick(player);
		// Same discipline for Max Steel's suit.
		com.projecthero.mod.maxsteel.MaxSteel.enforce(player);
		// v0.16.7: Erased -- the client sync, the status effect, power flight held off (runs last so it wins)
		// v0.18.2: no armour while a transformation is active (after every power has ticked, so the states are this tick's)
		com.projecthero.mod.armor.TransformArmourLock.tick(player);
		// v0.18.8: the armour made for players without powers comes off anyone who has one
		com.projecthero.mod.armor.PowerlessArmour.tick(player);
		PowerSuppression.tickPlayer(player);
	}
}
