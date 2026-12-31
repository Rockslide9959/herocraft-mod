package com.projecthero.mod.client.ironman;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.ModKeyBindings;
import com.projecthero.mod.client.ProjectHeroModClient;
import com.projecthero.mod.client.gui.IronManFoldHoldBar;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManHKey;
import com.projecthero.mod.ironman.ability.era1.EraOneAttache;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.entity.SentrySend;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.network.IronManActionPayload;
import com.projecthero.mod.network.SpiderActionPayload;
import com.projecthero.mod.power.ThorPowers;
import com.projecthero.mod.symbiote.Symbiote;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * v0.18.11 (user): Tony Stark's H key, client half. It decides whether an H press is Iron Man's, sends its edges, and draws the hold's fill
 * bar ({@link IronManFoldHoldBar}); what each press does is {@link IronManHKey}'s, whose notes hold the whole table and who gets H when.
 */
public final class IronManHClient {
	private enum Mode {
		IDLE,
		/** In a suit. */
		WORN,
		/** No suit on, but one to call or put on: a tap does; held, it is the power selector. */
		CALL,
		/**
		 * No suit on: Sneak + H. Held, a suit goes to a squad mate or a pet. A tap sends back the one somebody has, else it is the stacked
		 * Symbiote's, else the power selector; a second tap straight after one of the first two is the power selector.
		 */
		SEND
	}

	/** A second Shift + H within this many ticks of a tap opens the power selector as well. */
	private static final int DOUBLE_TICKS = 8;
	private static int sinceTap = 1000;

	/** The bar waits this long, so a quick tap never flashes it. */
	private static final int BAR_AFTER_TICKS = 3;

	private static Mode mode = Mode.IDLE;
	private static boolean sneak;
	private static boolean chose;
	private static String suitId;
	private static int held;

	private IronManHClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(IronManHClient::tick);
		HudRenderCallback.EVENT.register(IronManHClient::render);
	}

	private static boolean sneaking(LocalPlayer p) {
		return Screen.hasShiftDown() || p.isShiftKeyDown();
	}

	/** Is plain H Iron Man's right now? (A stacked Symbiote then sits on Sneak + H.) */
	public static boolean ownsH(LocalPlayer p) {
		return TonyStark.hasPower(p) && (IronManArmor.wearingAnyIronMan(p) || canCall(p));
	}

	private static boolean canCall(LocalPlayer p) {
		return p.getAttachedOrElse(ModAttachments.IRON_MAN_H_READY, false) && !IronManArmor.wearingAnyIronMan(p) && !ThorPowers.wieldsThorWeapon(p);
	}

	/** Would a tap of H bring a suit in this moment (the HUD's hint)? Not where something else has the key. */
	public static boolean wouldCall(LocalPlayer p) {
		return p.getAttachedOrElse(ModAttachments.IRON_MAN_H_CALLS, false) && canCall(p) && mode == Mode.IDLE
				&& p.level().dimension() != com.projecthero.mod.hulk.HulkMind.DIMENSION && !com.projecthero.mod.client.omnitrix.AlienWheelScreen.wants(p)
				&& !GantryClient.locked() && !GantryClient.wantsH(p);
	}

	/** Does a squad mate or the dog have one of our suits? */
	public static boolean lentOut(LocalPlayer p) {
		return p.getAttachedOrElse(ModAttachments.IRON_MAN_LENT_OUT, false);
	}

	/** An H press (from {@code ProjectHeroModClient.handlePowerSelect}); true when it is ours. */
	public static boolean press(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.screen != null || mode != Mode.IDLE || !TonyStark.hasPower(p)) {
			return mode != Mode.IDLE;
		}
		boolean shift = sneaking(p);
		if (shift && sinceTap <= DOUBLE_TICKS) {
			sinceTap = 1000;
			send(IronManActionPayload.Action.H_DOWN_SNEAK); // (in the saddle, this Shift is used too)
			send(IronManActionPayload.Action.H_CANCEL);
			ProjectHeroModClient.openPowerWheel(mc);
			return true;
		}
		if (mc.level.dimension() == com.projecthero.mod.hulk.HulkMind.DIMENSION
				|| com.projecthero.mod.client.omnitrix.AlienWheelScreen.wants(p)) {
			return false;
		}
		com.projecthero.mod.ironman.suit.PortableForm form = IronManPortableClient.form(p);
		if (form != null && AttachePlates.film(form)) {
			explain(); // v0.18.11: the suitcase is at work: a tap skips to the end of the suit-up
			return true;
		}
		if (GantryClient.locked() && !GantryClient.walking()) {
			explain(); // the Gantry is at work on him: a tap skips to the end
			return true;
		}
		if (GantryClient.locked() || !shift && GantryClient.wantsH(p)) {
			return false; // the Gantry's menu
		}
		if (IronManArmor.wearingAnyIronMan(p)) {
			start(Mode.WORN, shift, IronManArmor.wornSuitId(p));
			return true;
		}
		if (!canCall(p)) {
			return false;
		}
		if (!shift) {
			start(Mode.CALL, false, null);
			return true;
		}
		start(Mode.SEND, true, null);
		return true;
	}

	/** H would do nothing at all for a Tony Stark without a suit on: let the server say what is missing. */
	public static void explain() {
		send(IronManActionPayload.Action.H_DOWN);
		send(IronManActionPayload.Action.H_UP);
	}

	private static void start(Mode m, boolean shift, String suit) {
		mode = m;
		sneak = shift;
		suitId = suit;
		held = 0;
		chose = false;
		send(shift ? IronManActionPayload.Action.H_DOWN_SNEAK : IronManActionPayload.Action.H_DOWN);
	}

	private static void send(IronManActionPayload.Action action) {
		if (Minecraft.getInstance().getConnection() != null) {
			ClientPlayNetworking.send(new IronManActionPayload(action));
		}
	}

	/** Who the held Shift + H is about to send a suit to, or null; how far along the hold is (0..1). */
	static com.projecthero.mod.ironman.entity.SentrySend.To sendingTo(LocalPlayer p) {
		return mode != Mode.IDLE && sneak && !chose ? p.getAttached(ModAttachments.IRON_MAN_SEND_TO) : null;
	}

	static float sendProgress(float partial) {
		return Math.min(1f, (held + partial) / IronManHKey.SEND_TICKS);
	}

	private static void tick(Minecraft mc) {
		sinceTap++;
		if (mode == Mode.IDLE) {
			return;
		}
		LocalPlayer p = mc.player;
		if (p == null || mc.screen != null || !p.isAlive()) {
			end(IronManActionPayload.Action.H_CANCEL);
			return;
		}
		if (ModKeyBindings.POWER_SELECT.isDown()) {
			held++;
			if (mode == Mode.CALL && held >= IronManHKey.HOLD_TICKS && !chose) { // v0.18.11 (user): the suits are on N
				chose = true;
				send(IronManActionPayload.Action.H_CANCEL);
				ProjectHeroModClient.openPowerWheel(mc);
			}
			return;
		}
		boolean tap = !chose && held < (mode == Mode.SEND || sendingTo(p) != null ? IronManHKey.SEND_TAP : IronManHKey.HOLD_TICKS);
		if (tap && sneak && lentOut(p)) {
			sinceTap = 0;
			end(IronManActionPayload.Action.H_UP); // v0.18.11 (user): the suit somebody has goes back to Sentry Mode
			return;
		}
		if (tap && sneak && Symbiote.stacked(p)) {
			sinceTap = 0;
			end(IronManActionPayload.Action.H_CANCEL);
			ClientPlayNetworking.send(new SpiderActionPayload(SpiderActionPayload.Action.TOGGLE_SYMBIOTE));
			return;
		}
		if (mode == Mode.SEND) {
			end(IronManActionPayload.Action.H_CANCEL);
			if (tap) {
				ProjectHeroModClient.openPowerWheel(mc);
			}
			return; // let go early: called off
		}
		if (!tap && sendingTo(p) != null) {
			end(IronManActionPayload.Action.H_CANCEL);
			return;
		}
		if (tap && mode == Mode.WORN && IronManFaceplate.sealed(p) && ProjectHeroModClient.powerSelectorTap(mc)) {
			end(IronManActionPayload.Action.H_CANCEL); // the Mk IV's helmet never opens: a tap keeps the power selector
			return;
		}
		end(chose ? IronManActionPayload.Action.H_CANCEL : IronManActionPayload.Action.H_UP);
	}

	private static void end(IronManActionPayload.Action last) {
		send(last);
		mode = Mode.IDLE;
	}

	// ------------------------------------------------------------------ the Mk V / Mk VI choice

	/** Is H held toward the two-option choice ({@link IronManMk5CPicker}) of the suit it was pressed in? */
	public static boolean holdingForChoice() {
		return mode == Mode.WORN && IronManHKey.picks(suitId, sneak);
	}

	/** The choice opened: letting go of H is no tap any more. */
	public static void choiceOpened() {
		chose = true;
	}

	// ------------------------------------------------------------------ the bar

	private static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mode == Mode.IDLE || chose || held < BAR_AFTER_TICKS || mc.player == null || mc.screen != null || mc.options.hideGui
				|| mode == Mode.CALL && !ProjectHeroModClient.powerWheelAvailable(mc)) { // (nothing to select)
			return;
		}
		if ((mode == Mode.WORN) != IronManArmor.wearingAnyIronMan(mc.player) || IronManPortableClient.active(mc.player)) {
			return; // already out of it, or folding
		}
		var to = sendingTo(mc.player);
		if (to != null || mode == Mode.SEND || sneak && IronManHKey.sendsOnSneak(suitId)) {
			float done = (held + delta.getGameTimeDeltaPartialTick(false)) / IronManHKey.SEND_TICKS;
			if (done <= 1.25f && held >= IronManHKey.SEND_TAP - 2) {
				IronManFoldHoldBar.draw(g, mc.font, new ItemStack(Items.ARMOR_STAND), Math.min(1f, done),
						to == null ? Component.translatable("hud.projecthero.ironman.h." + (mode == Mode.SEND ? "send_nobody" : SentrySend.kind(suitId) ? "send_aim" : "send_never")) : Component.translatable("hud.projecthero.ironman.h.send", to.name()));
			}
			return;
		}
		float p = (held + delta.getGameTimeDeltaPartialTick(false)) / IronManHKey.holdTicks(suitId, sneak);
		if (p > 1.25f) {
			return; // it went off (or was refused with a line)
		}
		IronManFoldHoldBar.draw(g, mc.font, icon(), Math.min(1f, p), label());
	}

	private static ItemStack icon() {
		if (mode == Mode.CALL) {
			return new ItemStack(Items.NETHER_STAR);
		}
		if (HulkbusterParts.SUIT_ID.equals(suitId)) {
			return new ItemStack(IronManItems.HULKBUSTER_UPLINK);
		}
		if (EraOneAttache.folds(suitId)) {
			return com.projecthero.mod.ironman.item.StarkAttacheItem.display(suitId);
		}
		return new ItemStack(IronManEraOne.isEraOne(suitId) ? IronManItems.SUIT_CRATE.asItem() : Items.ARMOR_STAND);
	}

	private static Component label() {
		if (mode == Mode.CALL) {
			return Component.translatable("hud.projecthero.ironman.h.selector");
		}
		if (HulkbusterParts.SUIT_ID.equals(suitId)) {
			return Component.translatable("hud.projecthero.ironman.hb_climb_hold");
		}
		if (IronManHKey.picks(suitId, sneak)) {
			return Component.translatable("hud.projecthero.ironman.h.choice");
		}
		if (EraOneAttache.folds(suitId)) {
			return Component.translatable("hud.projecthero.ironman.fold_hold", new ItemStack(IronManItems.STARK_ATTACHE).getHoverName());
		}
		return Component.translatable(IronManEraOne.isEraOne(suitId) ? "hud.projecthero.ironman.h.eject" : "hud.projecthero.ironman.h.step_out");
	}

	/** What H does in this suit, for the Left Alt move list: plain (tap / hold) and with Shift. */
	public static Component moveLine(String suit) {
		return Component.translatable(IronManHKey.moveKey(suit));
	}

	/** Its Shift half: sending it to somebody, where that exists. */
	public static Component moveLineShift(String suit) {
		return SentrySend.kind(suit) ? Component.translatable("hud.projecthero.ironman.h.move.send") : null;
	}
}
