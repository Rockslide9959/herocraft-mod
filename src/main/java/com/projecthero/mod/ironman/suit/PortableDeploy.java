package com.projecthero.mod.ironman.suit;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.TonyStark;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * v0.16.7 (user) Iron Man Era II stage 2: the <b>server</b> half of the portable forms ({@link PortableForm}).
 *
 * <p><b>v0.17.7 (user): the item forms are gone</b> -- the Mk VI briefcase, the Mk VII backpack, the Mk VIII thruster pack
 * and the Mk IX heat case no longer exist (old packed items load as {@code item.RetiredSuitFormItem} and turn back into their
 * armour). What is left here:
 * <ul>
 *   <li>the Hulkbuster I drop crate ({@link PortableForms#HULKBUSTER_CRATE}, a BLOCK form run by
 *       {@link com.projecthero.mod.ironman.crate.HulkbusterCrate}): plain C calls it down, holding Shift+C folds it;</li>
 *   <li>the shared Shift+C hold ({@value #FOLD_HOLD_TICKS} ticks) that the Hulkbuster fold and the Mk III / Mk V / Mk VI attache
 *       fold use;</li>
 *   <li>{@link #running}: is any fold / unfold that locks the wearer running.</li>
 * </ul>
 */
public final class PortableDeploy {
	/** Hold Shift+C this long (1.5 s; v0.17.7 user: "Make it 1.5 s", was 0.5 s) to start a fold -- the Hulkbuster crate and the attache. */
	public static final int FOLD_HOLD_TICKS = 30;

	private static final Map<UUID, Long> FOLD_HOLD = new ConcurrentHashMap<>();
	private static boolean hooked;

	private PortableDeploy() {
	}

	/** The death / logout safety hooks (the fold hold is the only per-player state). Idempotent. */
	public static void initialize() {
		if (hooked) {
			return;
		}
		hooked = true;
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				forget(p.getUUID());
			}
		});
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				forget(handler.getPlayer().getUUID()));
	}

	public static void clearSessionState() {
		FOLD_HOLD.clear();
	}

	public static void forget(UUID player) {
		FOLD_HOLD.remove(player);
	}

	/** Is a fold / unfold that holds the wearer still running for {@code player} (the Hulkbuster crate, the attache)? */
	public static boolean running(ServerPlayer player) {
		return com.projecthero.mod.ironman.crate.HulkbusterCrate.folding(player) // v0.16.7 (user): the Hulkbuster crate fold
				|| com.projecthero.mod.ironman.ability.era1.EraOneAttache.unfolding(player) // v0.17.7 (user): the attache unfold
				|| com.projecthero.mod.ironman.ability.era1.EraOneAttache.foldAnimating(player) // and its fold (round 2)
				|| com.projecthero.mod.ironman.fabricator.PlatformStow.stowing(player); // v0.17.7 (user): a Suit Platform stowing the suit
	}

	/** Is {@code player} holding Shift+C toward a fold right now? */
	public static boolean holdingFold(ServerPlayer player) {
		return FOLD_HOLD.containsKey(player.getUUID());
	}

	/** Does Shift+C (held) fold this worn suit into its portable form? Since v0.17.7 only the Hulkbuster I (its drop crate). */
	public static boolean foldsOnShiftC(String suitId) {
		return suitId != null && PortableForms.byId(suitId) != null;
	}

	// ======================================================================== deploy

	/**
	 * Plain C with no suit on: the Hulkbuster's drop crate -- recall one that is down, else call it with the Uplink the player
	 * carries. False (and nothing happens) if neither applies; the caller then tries its other C actions.
	 */
	public static boolean deployFromC(ServerPlayer player) {
		if (!TonyStark.hasPower(player) || IronManArmor.wearingAnyIronMan(player) || IronManSuitUpManager.inTransition(player)) {
			return false;
		}
		if (com.projecthero.mod.ironman.crate.HulkbusterCrate.recall(player)) {
			return true;
		}
		var inv = player.getInventory();
		PortableForm form = PortableForms.byStack(inv.getSelected());
		for (int i = 0; form == null && i < inv.items.size(); i++) {
			form = PortableForms.byStack(inv.items.get(i));
		}
		return form != null && deploy(player, form.suitId());
	}

	/** Deploy {@code suitId} out of its portable form (the Hulkbuster's drop crate). False if it cannot start. */
	public static boolean deploy(ServerPlayer player, String suitId) {
		PortableForm form = PortableForms.byId(suitId);
		if (form == null || form.rest() != PortableForm.Place.BLOCK || !TonyStark.hasPower(player)
				|| IronManSuitUpManager.inTransition(player)) {
			return false;
		}
		return com.projecthero.mod.ironman.crate.HulkbusterCrate.call(player);
	}

	// ======================================================================== fold

	/** A Shift+C edge while wearing a suit with a portable form ({@code IronManAbilityManager}). */
	public static void foldKey(ServerPlayer player, IronManSuit suit, boolean pressed) {
		if (!pressed) {
			FOLD_HOLD.remove(player.getUUID());
			return;
		}
		if (suit == null || !foldsOnShiftC(suit.id()) || IronManSuitUpManager.inTransition(player)
				|| FOLD_HOLD.containsKey(player.getUUID())) {
			return;
		}
		FOLD_HOLD.put(player.getUUID(), player.level().getGameTime());
	}

	/** 0..1 of the Shift+C hold done (server). */
	public static float holdProgress(ServerPlayer player) {
		Long start = FOLD_HOLD.get(player.getUUID());
		return start == null ? 0f : Math.min(1f, (player.level().getGameTime() - start) / (float) FOLD_HOLD_TICKS);
	}

	/** Per player tick ({@code IronManSuitTicker}): start the fold once the Shift+C hold has lasted, or drop the hold. */
	public static void holdTick(ServerPlayer player) {
		holdTick(player, player.level().getGameTime());
	}

	/** As {@link #holdTick(ServerPlayer)} at game time {@code now} (the gametests step the hold with it). */
	public static void holdTick(ServerPlayer player, long now) {
		Long start = FOLD_HOLD.get(player.getUUID());
		if (start == null) {
			return;
		}
		String worn = IronManArmor.wornSuitId(player);
		if (!player.isAlive() || !player.isShiftKeyDown() || !foldsOnShiftC(worn)
				|| IronManSuitUpManager.inTransition(player)) {
			FOLD_HOLD.remove(player.getUUID());
			return;
		}
		if (now - start >= FOLD_HOLD_TICKS) {
			FOLD_HOLD.remove(player.getUUID());
			fold(player, worn);
		}
	}

	/** Fold the worn {@code suitId} back into its portable form now (the Hulkbuster: the crate comes down round you). */
	public static boolean fold(ServerPlayer player, String suitId) {
		PortableForm form = PortableForms.byId(suitId);
		if (form == null || form.rest() != PortableForm.Place.BLOCK || IronManSuitUpManager.inTransition(player)) {
			return false;
		}
		return com.projecthero.mod.ironman.crate.HulkbusterCrate.fold(player);
	}

	/** Is {@code stack} the packed item of a portable form (the Hulkbuster Uplink)? */
	public static boolean isPacked(ItemStack stack) {
		return PortableForms.byStack(stack) != null;
	}
}
