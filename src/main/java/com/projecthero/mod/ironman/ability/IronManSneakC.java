package com.projecthero.mod.ironman.ability;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk6FlareBurst;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk7MagneticCrush;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk8AsteroidThrow;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk9LavaGeyser;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * v0.18.11 (user: "change the sentry mode and suit unequip to H instead of C ... you must put more moves on the c key"): one
 * <b>Sneak+C</b> move per suit. Tap C and hold C (Reactor Overload) are untouched and stay in {@link IronManComicKit}.
 *
 * <p><b>Adding a move</b>: in the suit's own class write {@code public static void registerSneakC()} calling
 * {@link #register} with a {@link #tap} or {@link #hold} move, and add one line to {@link #initialize}. The lang keys are the kit's:
 * {@code hud.projecthero.ironman.comic.<id>} (name) and {@code projecthero.guide.iron_man.comic.<id>} (description). The HUD's C
 * cell while sneaking, the I page, the held-Alt move list, the suit card and the compare screen then show it by themselves.
 *
 * <p><b>Who checks and pays what</b>
 * <ul>
 *   <li>Checked HERE before a press reaches the move (with the usual messages): a disabled (0 integrity) suit, a broken Hulkbuster
 *       part ({@code HulkbusterParts.blockedBy(id, ..)}), the move's cooldown, and that its energy cost can be paid.</li>
 *   <li>Paid BY THE MOVE: call {@link #wentOff} once, at the moment it really goes off (on the press of a TAP, usually on the release
 *       of a charged HOLD). That starts the registered cooldown and takes the registered energy. A press that hits nothing or is
 *       refused simply doesn't call it. A move that keeps its own books (the Hulkbuster's Palm Shockwave) need not call it.</li>
 * </ul>
 *
 * <p><b>Edges</b>: {@code onKey} gets {@code true} on the press and exactly one {@code false} for every {@code true} -- also when
 * Shift was let go first, the suit came off or shut down, or another power would take the key by then. A TAP move gets it too and
 * can ignore it. The one exception is a log-out or death: the press is forgotten ({@link #forget}), so a move with state of its own
 * clears that itself, as every kit move does.
 */
public final class IronManSneakC {
	private record Entry(IronManComicKit.Move move, BiConsumer<ServerPlayer, Boolean> onKey) {
	}

	private static final Map<String, Entry> MOVES = new LinkedHashMap<>();
	/** player -> the suit whose Sneak+C they are holding. */
	private static final Map<UUID, String> HELD = new ConcurrentHashMap<>();
	private static boolean initialized;

	private IronManSneakC() {
	}

	/** Every suit's Sneak+C move, one line each (both sides: the client reads {@link #move}). */
	public static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		// ---- Era I (Mk I-V): mark_1, mark_1_v2, mark_iii, mark_4, mark_v
		com.projecthero.mod.ironman.ability.era1.sneakc.EraOneSneakC.registerAll();

		// ---- Era II (Mk VI-IX): mark_2, mark_6, mark_vii, mark_9
		Mk6FlareBurst.registerSneakC();
		Mk7MagneticCrush.registerSneakC();
		Mk8AsteroidThrow.registerSneakC();
		Mk9LavaGeyser.registerSneakC();

		// ---- the Hulkbuster I
		register(EraTwoHulkbusterMoves.SUIT, tap(EraTwoHulkbusterMoves.CLAP_ID, EraTwoHulkbusterMoves.CLAP_COOLDOWN_TICKS,
				EraTwoHulkbusterMoves.CLAP_DAMAGE, Items.BELL, EraTwoHulkbusterMoves.CLAP_ENERGY), (p, pressed) -> {
					if (pressed) {
						EraTwoHulkbusterMoves.palmShockwave(p); // pays for itself
					}
				});

		// ---- Era III (Mk XI-XV): mark_11, mark_12, mark_14, mark_15, hulkbuster_2
		com.projecthero.mod.ironman.ability.era3.sneakc.EraThreeSneakC.registerSneakC();

		// ---- Era IV (Mk XVI-XX)
		com.projecthero.mod.ironman.ability.era1.EraFourExtremis.registerSneakC();
		com.projecthero.mod.ironman.ability.era1.EraFourBleedingEdge.registerSneakC();
		com.projecthero.mod.ironman.ability.era1.EraFourEndoSym.registerSneakC();
		com.projecthero.mod.ironman.ability.era1.EraFourModelPrime.registerSneakC();
		com.projecthero.mod.ironman.ability.era1.EraFourGodkiller.registerSneakC();

	}

	// ------------------------------------------------------------------ registering

	/** A move that goes off on the press. {@code energy} 0 = free. */
	public static IronManComicKit.Move tap(String id, int cooldownTicks, float damage, Item icon, float energy) {
		return IronManComicKit.extra(new IronManComicKit.Move(id, IronManComicKit.Input.TAP, cooldownTicks, damage, icon, id), energy, 0f);
	}

	/** A move with a hold (charge, stream): {@code energy} when it goes off, {@code energyPerSecond} is what the pages show while it runs. */
	public static IronManComicKit.Move hold(String id, int cooldownTicks, float damage, Item icon, float energy, float energyPerSecond) {
		return IronManComicKit.extra(new IronManComicKit.Move(id, IronManComicKit.Input.HOLD, cooldownTicks, damage, icon, id), energy,
				energyPerSecond);
	}

	/** Bind {@code move} to Sneak+C of {@code suitId}. {@code onKey}: true = pressed, false = released (see the class notes). */
	public static void register(String suitId, IronManComicKit.Move move, BiConsumer<ServerPlayer, Boolean> onKey) {
		if (MOVES.putIfAbsent(suitId, new Entry(move, onKey)) != null) {
			throw new IllegalStateException("Sneak+C is already taken on " + suitId);
		}
	}

	/** The suit's Sneak+C move, or null when it has none (either side). */
	public static IronManComicKit.Move move(String suitId) {
		Entry e = suitId == null ? null : MOVES.get(suitId);
		return e == null ? null : e.move();
	}

	// ------------------------------------------------------------------ the key

	/** A Sneak+C edge on the worn {@code suitId}. A press on a suit without a move does nothing. */
	public static void handle(ServerPlayer player, String suitId, boolean pressed) {
		if (!pressed) {
			release(player);
			return;
		}
		Entry e = MOVES.get(suitId);
		IronManSuit suit = e == null ? null : IronManSuits.byId(suitId);
		if (suit == null) {
			return;
		}
		release(player); // a press whose release never came
		IronManComicKit.Move m = e.move();
		if (IronManIntegrity.disabled(player, suitId)) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_disabled").withStyle(ChatFormatting.RED), true);
			return;
		}
		if (com.projecthero.mod.ironman.nanite.Nanites.empty(player, suitId)) {
			com.projecthero.mod.ironman.nanite.Nanites.say(player, "empty"); // v0.18.11 Era IV
			return;
		}
		String part = IronManComicRouter.partBlock(player, suit, m);
		if (part != null) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_part.offline_" + part)
					.withStyle(ChatFormatting.RED), true);
			return;
		}
		if (m.cooldownTicks() > 0 && !TonyStark.abilityReady(player, suitId, m.cooldownKey())) {
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown", String.format(java.util.Locale.ROOT,
					"%.1f", TonyStark.abilityCooldownRemaining(player, suitId, m.cooldownKey()) / 20.0f)), true);
			return;
		}
		if (suit.hasReactor() && !IronManEraOne.canPay(player, suit, m)) {
			return; // canPay said LOW POWER
		}
		HELD.put(player.getUUID(), suitId);
		e.onKey().accept(player, true);
	}

	/** Let go of a held Sneak+C, whatever is worn by now. False when none was held. */
	public static boolean release(ServerPlayer player) {
		String suitId = HELD.remove(player.getUUID());
		Entry e = suitId == null ? null : MOVES.get(suitId);
		if (e == null) {
			return false;
		}
		e.onKey().accept(player, false);
		return true;
	}

	/** Is this player's Sneak+C down (its press reached the move)? */
	public static boolean holding(ServerPlayer player) {
		return HELD.containsKey(player.getUUID());
	}

	/** The worn suit's Sneak+C move just went off: start its cooldown and take its energy. Call it once per use. */
	public static void wentOff(ServerPlayer player, String suitId) {
		IronManComicKit.Move m = move(suitId);
		IronManSuit suit = IronManSuits.byId(suitId);
		if (m == null || suit == null) {
			return;
		}
		if (m.cooldownTicks() > 0) {
			TonyStark.triggerCooldown(player, suitId, m.cooldownKey(), m.cooldownTicks());
		}
		if (suit.hasReactor()) {
			IronManEraOne.pay(player, suit, m);
		}
	}

	/** Gametests: press and let go. True when the press reached the move. */
	public static boolean tapForTests(ServerPlayer player) {
		handle(player, IronManArmor.wornSuitId(player), true);
		return release(player);
	}

	public static void forget(UUID player) {
		HELD.remove(player);
	}

	public static void clearSessionState() {
		HELD.clear();
	}
}
