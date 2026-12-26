package com.projecthero.mod.ironman.ability;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.ability.era1.EraOneGantry;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.ability.era1.SentryShiftC;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.PortableDeploy;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 (user: "change the sentry mode and suit unequip to H instead of C for the Iron man"; "Tapping H stays the helmet toggle but
 * holding H makes you step out"): Tony Stark's H key, server half. The client sends the edges ({@code IronManActionPayload.H_*}); every
 * rule is decided here.
 *
 * <table>
 *   <tr><th>Situation</th><th>tap H</th><th>hold H</th><th>Sneak + hold H</th></tr>
 *   <tr><td>Mk VII-IX, Era III, Hulkbuster V2</td><td>helmet open / closed</td><td>0.5 s: step out, Sentry Mode</td><td>0.5 s: suit into the inventory</td></tr>
 *   <tr><td>Hulkbuster I</td><td>helmet</td><td>0.9 s: climb out</td><td>suit into the inventory</td></tr>
 *   <tr><td>Mk VI</td><td>helmet</td><td>0.5 s: Suitcase / Sentry Mode choice</td><td>suit into the inventory</td></tr>
 *   <tr><td>Mk XII</td><td>helmet</td><td>0.5 s: Sentry Mode / Cloak / Nanotech choice</td><td>suit into the inventory</td></tr>
 *   <tr><td>Mk V</td><td>helmet</td><td>0.5 s: Suitcase / Cloak choice</td><td>the same</td></tr>
 *   <tr><td>Mk III</td><td>helmet</td><td>1.5 s: folds into its case</td><td>the same</td></tr>
 *   <tr><td>Mk I, II</td><td>helmet</td><td>3 s: emergency eject</td><td>the same</td></tr>
 *   <tr><td>Mk IV (sealed helmet)</td><td>power selector</td><td>3 s: emergency eject</td><td>the same</td></tr>
 *   <tr><td>No suit on, a Mk XII in the chest unit</td><td>it grows out of the unit ({@link com.projecthero.mod.ironman.nano.NanoUnit})</td><td>as the next row</td><td>as the next row</td></tr>
 *   <tr><td>No suit on, something to call or put on</td><td>call the suit parked last / put a carried one on</td><td>0.5 s: list of parked suits</td><td><b>tap</b>: power selector; hold: as below</td></tr>
 *   <tr><td>One of your suits is on a squad mate or your dog</td><td>no suit on: off them and onto you</td><td>no suit on: the list</td><td><b>tap</b>, in a suit or not:
 *       off them, back to Sentry Mode; hold: as above</td></tr>
 *   <tr><td>A squad mate or a pet of yours within 100 blocks</td><td></td><td></td><td>0.8 s: a suit flies to them ({@link SentrySend}). No suit on:
 *       the closest in Sentry Mode, to whoever is nearest the crosshair, else nearest you. In one: that one, only to somebody at the crosshair</td></tr>
 *   <tr><td>No suit on, nothing to call</td><td colspan="3">power selector</td></tr>
 * </table>
 *
 * <p><b>Who gets H when several things want it</b> (first match): Power Armour / the Symbiote suit over a Primary / Falcon gear / the Ant-Man
 * suit while they own the keys; a mutation's Alt + H; the Stark Gantry floor (plain H); the worn Iron Man suit; a suit to call or put on
 * (plain H, not while wielding Thor's hammer); everything else as before. With a dormant Symbiote stacked on Tony Stark, the Symbiote is on
 * Sneak + tap H whenever plain H is Iron Man's, except while a suit is lent out (it gets the key back once that is home). While either has
 * Sneak + tap H, a second tap straight after it opens the power selector.
 */
public final class IronManHKey {
	/** A release before this is a tap; the step-out, take-off and list holds go off at it. */
	public static final int HOLD_TICKS = SentryShiftC.HOLD_TICKS;
	/** v0.18.11: Shift + H sends a suit once held this long; let go after {@link #SEND_TAP} and before that, it was called off. */
	public static final int SEND_TICKS = 16;
	public static final int SEND_TAP = 7;
	/** How often "H has something to call" is worked out again for the client. */
	private static final int READY_EVERY = 5;

	private static final String WRAITH = com.projecthero.mod.ironman.ability.era1.EraThreeWraith.SUIT;

	/** v0.18.11: the Mk XII's choice, Sentry Mode (its Cloak goes to {@link EraOneMk5Cloak#choose}, Nanotech to {@code NanoUnit.fold}). */
	public static boolean chooseSentry(ServerPlayer p) {
		return p.isAlive() && WRAITH.equals(IronManArmor.wornSuitId(p)) && !IronManSuitUpManager.inTransition(p)
				&& com.projecthero.mod.ironman.entity.IronManSentryEntity.deploy(p) != null;
	}

	private static final class Press {
		final long at;
		final boolean sneak;
		final boolean worn;
		boolean done;
		/** Sneak + H: pointed at somebody at some time during this press. */
		boolean aimed;

		Press(long at, boolean sneak, boolean worn) {
			this.at = at;
			this.sneak = sneak;
			this.worn = worn;
		}
	}

	private static final Map<UUID, Press> DOWN = new ConcurrentHashMap<>();
	private static boolean hooked;

	private IronManHKey() {
	}

	public static void initialize() {
		if (hooked) {
			return;
		}
		hooked = true;
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer()));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				forget(p);
			}
		});
	}

	public static void clearSessionState() {
		DOWN.clear();
	}

	/** Log-out or death in the middle of a hold: nothing goes off. */
	public static void forget(ServerPlayer p) {
		DOWN.remove(p.getUUID());
		SentrySend.show(p, null);
		endHolds(p);
	}

	public static boolean holding(ServerPlayer p) {
		return DOWN.containsKey(p.getUUID());
	}

	// ------------------------------------------------------------------ shared with the client

	/** Does holding H on this suit open a choice (Mk V, Mk VI, Mk XII)? The client runs it and sends the pick. */
	public static boolean picks(String suitId, boolean sneak) {
		return EraOneMk5Cloak.ownsShiftC(suitId) || !sneak && (EraTwoMk6Moves.ownsShiftC(suitId) || WRAITH.equals(suitId));
	}

	/** Does Sneak + hold H put this suit into the inventory (every suit but Era I's; mixed pieces, null, too)? */
	public static boolean storesOnSneak(String suitId) {
		return !IronManEraOne.isEraOne(suitId);
	}

	/** The lang key of the suit's one-line H summary ("helmet / hold: Sentry Mode"): the Alt list, the workbench and the compare page. */
	public static String moveKey(String suitId) {
		return "hud.projecthero.ironman.h.move." + (com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.SUIT.equals(suitId) ? "mk4"
				: HulkbusterParts.SUIT_ID.equals(suitId) ? "climb" : EraOneMk5Cloak.ownsShiftC(suitId) ? "mk5" : WRAITH.equals(suitId) ? "mk12"
				: EraTwoMk6Moves.ownsShiftC(suitId) ? "mk6" : com.projecthero.mod.ironman.ability.era1.EraOneAttache.folds(suitId) ? "fold"
				: IronManEraOne.isEraOne(suitId) ? "eject" : "sentry");
	}

	/** Ticks H has to be held on the worn {@code suitId}. */
	public static int holdTicks(String suitId, boolean sneak) {
		if (sneak && storesOnSneak(suitId) || picks(suitId, sneak)) {
			return HOLD_TICKS;
		}
		if (IronManEraOne.isEraOne(suitId)) {
			return EraOneEject.holdTicks(suitId);
		}
		return HulkbusterParts.SUIT_ID.equals(suitId) ? SentryShiftC.HB_CLIMB_HOLD_TICKS : HOLD_TICKS;
	}

	// ------------------------------------------------------------------ the key

	public static void press(ServerPlayer p, boolean sneak) {
		release(p, true); // a press whose release never came
		if (sneak) {
			com.projecthero.mod.hero.SaddleShift.markUsed(p); // this Shift is not for getting off the mount
		}
		if (!TonyStark.hasPower(p) || !p.isAlive() || p.isSpectator() || AbilityRouter.keysLocked(p) || takenOver(p)) {
			return;
		}
		boolean worn = IronManArmor.wearingAnyIronMan(p);
		if (worn && (com.projecthero.mod.ultron.contagion.SuitHijack.blocksAbilities(p, true)
				|| IronManSuitUpManager.blockedWhileAssembling(p, true) || PortableDeploy.running(p) || EraOneEject.domeBusy(p))) {
			return;
		}
		Press press = new Press(p.level().getGameTime(), sneak, worn);
		DOWN.put(p.getUUID(), press);
		if (!worn) {
			if (!sneak && (EraThreeCall.catchable(p) || p.fallDistance > 3f && com.projecthero.mod.ironman.nano.NanoUnit.ready(p))) { // falling: no time to wait for the release
				press.done = true;
				IronManSuitCall.tapH(p);
			}
			return;
		}
		String suitId = IronManArmor.wornSuitId(p);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		if (suit == null || sneak && storesOnSneak(suitId) || picks(suitId, sneak)) {
			return; // timed in tick(), or by the client's choice
		}
		if (suit.eraOne()) {
			EraOneEject.key(p, suit, true);
		} else if (EraOneMk7Moves.ownsShiftC(suitId)) {
			EraOneMk7Moves.shiftCKey(p, true);
		}
	}

	/** H let go. {@code cancelled}: a screen opened or the choice took it over, so it is no tap either. */
	public static void release(ServerPlayer p, boolean cancelled) {
		release(p, cancelled, p.level().getGameTime());
	}

	/** As {@link #release(ServerPlayer, boolean)} at game time {@code now} (gametests). */
	public static void release(ServerPlayer p, boolean cancelled, long now) {
		Press press = DOWN.remove(p.getUUID());
		SentrySend.show(p, null);
		endHolds(p);
		if (press == null || press.done || cancelled || now - press.at >= HOLD_TICKS || !p.isAlive()
				|| press.worn != IronManArmor.wearingAnyIronMan(p)) {
			return;
		}
		if (press.sneak && SentryLend.sendHome(p)) {
			return; // v0.18.11 (user)
		}
		if (press.worn) {
			IronManFaceplate.toggle(p);
		} else if (!press.sneak) {
			IronManSuitCall.tapH(p);
		}
	}

	/** Does Sneak + hold H send a suit: with none on, or in one whose hold is timed here (not Era I's eject, not the Mk V's choice). */
	private static boolean sends(ServerPlayer p, boolean worn) {
		String suitId = worn ? IronManArmor.wornSuitId(p) : null;
		return !worn || suitId != null && storesOnSneak(suitId) && !picks(suitId, true);
	}

	private static void endHolds(ServerPlayer p) {
		EraOneMk7Moves.shiftCKey(p, false);
		EraOneEject.key(p, null, false);
	}

	/** Per player tick (from {@code IronManSuitTicker}). */
	public static void tick(ServerPlayer p) {
		tick(p, p.level().getGameTime());
		if (p.tickCount % READY_EVERY == 0) {
			boolean ready = IronManSuitCall.hasSomethingForH(p);
			if (ready != p.getAttachedOrElse(ModAttachments.IRON_MAN_H_READY, false)) {
				p.setAttached(ModAttachments.IRON_MAN_H_READY, ready);
			}
			boolean out = TonyStark.hasPower(p) && SentryLend.out(p) != null;
			if (out != p.getAttachedOrElse(ModAttachments.IRON_MAN_LENT_OUT, false)) {
				p.setAttached(ModAttachments.IRON_MAN_LENT_OUT, out);
			}
		}
	}

	/** The holds this class times itself, at game time {@code now}: take-off, the list, and an unfinished set of armour. */
	public static void tick(ServerPlayer p, long now) {
		Press press = DOWN.get(p.getUUID());
		if (press == null || press.done) {
			return;
		}
		if (press.worn != IronManArmor.wearingAnyIronMan(p) || takenOver(p)) {
			press.done = true; // stepped out, or the suit went on or off some other way: this press is used up
			SentrySend.show(p, null);
			endHolds(p);
			return;
		}
		if (press.sneak && sends(p, press.worn)) {
			net.minecraft.world.entity.LivingEntity to = SentrySend.aim(p, !press.worn);
			press.aimed |= to != null;
			if (!press.worn || press.aimed) {
				if (now - press.at >= SEND_TICKS) {
					press.done = true;
					SentrySend.show(p, null);
					if (to != null || !press.worn) { // (looked away at the last moment: nothing happens)
						SentrySend.send(p, to);
					}
				}
				return;
			}
		}
		if (now - press.at < HOLD_TICKS) {
			return;
		}
		if (!press.worn) {
			press.done = true;
			IronManSuitCall.openHList(p);
			return;
		}
		String suitId = IronManArmor.wornSuitId(p);
		if (press.sneak && storesOnSneak(suitId)) {
			press.done = true;
			takeOff(p);
		} else if (suitId == null) {
			press.done = true;
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.need_full").withStyle(ChatFormatting.RED), true);
		}
	}

	/** Sneak + hold H: what is worn goes into the inventory with its charge and integrity. False (with a line) when it can't. */
	public static boolean takeOff(ServerPlayer p) {
		if (!IronManArmor.wearingAnyIronMan(p) || IronManSuitUpManager.inTransition(p)) {
			return false;
		}
		if (IronManFlight.isFlying(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.sentry.land_first").withStyle(ChatFormatting.RED), true);
			return false;
		}
		if (IronManSuitUpManager.wearsEraOne(p)) {
			EraOneGantry.refuse(p);
			return false;
		}
		return IronManSuitUpManager.quickStore(p);
	}

	/** Another kit has the keys right now (the client doesn't send H then; checked here too). */
	private static boolean takenOver(ServerPlayer p) {
		return com.projecthero.mod.powerarmour.PowerArmour.ownsKeys(p)
				|| com.projecthero.mod.symbiote.Symbiote.ownsKeysOverPrimary(p)
				|| com.projecthero.mod.falcon.FalconAbilityManager.hasContext(p)
				|| com.projecthero.mod.antman.AntManAbilityManager.hasContext(p)
				|| com.projecthero.mod.titanshifter.TitanShifter.phase(p).insideForm();
	}
}
