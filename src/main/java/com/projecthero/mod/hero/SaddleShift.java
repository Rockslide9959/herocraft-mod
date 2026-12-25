package com.projecthero.mod.hero;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.5: the shared saddle Shift rule. For powers whose Shift+key moves are used on horseback (Tusk since v0.18.2, the Spin since
 * v0.18.5; user: "make shifting on the horse not hop off the horse immediately like how it works for tusk"), Shift is also the
 * modifier, so on a horse it only gets the rider down when it was not used for a move:
 * <ul>
 *   <li>a Shift press used for a Shift+key move ({@link #markUsed}) never dismounts;</li>
 *   <li>Shift held {@link #HOLD_TICKS} with no move dismounts then;</li>
 *   <li>a quick tap with no move dismounts on release.</li>
 * </ul>
 * v0.18.11: also on a mount in an Iron Man suit (Shift + H calls the suit; in the air Shift only sets the mount down).
 * Asked once a tick by {@code SaddleShiftMixin} (server) through {@link #dismounts}. A new power joins by adding itself to
 * {@link #applies} and calling {@link #markUsed} where its Shift+key moves fire. UUID-keyed, cleared in {@code ServerStateReset}.
 */
public final class SaddleShift {
	/** Shift held this long (with no move) gets the rider down. */
	public static final int HOLD_TICKS = 20;

	/** In the saddle with Shift down: {since game time, 1 if a Shift move was used}. */
	private static final Map<UUID, long[]> SADDLE = new ConcurrentHashMap<>();

	private SaddleShift() {
	}

	/** On a horse (any kind) with a power that uses this rule. */
	public static boolean applies(ServerPlayer p) {
		return p.getVehicle() instanceof AbstractHorse
				&& (com.projecthero.mod.stand.Tusk.crippled(p) || com.projecthero.mod.spin.Spin.hasPower(p)
						|| com.projecthero.mod.ironman.entity.PetFlight.saddle(p));
	}

	/** A key went down with Shift held: if he's riding, this Shift was for a move, not to get down. */
	public static void markUsed(Player p) {
		if (p.isPassenger() && !p.level().isClientSide) {
			long now = p.level().getGameTime();
			SADDLE.compute(p.getUUID(), (k, v) -> new long[] { v == null ? now : v[0], 1L });
		}
	}

	/** Whether vanilla's Shift-to-dismount should fire this tick. */
	public static boolean dismounts(ServerPlayer p) {
		long now = p.level().getGameTime();
		long[] s = SADDLE.get(p.getUUID());
		if (p.isShiftKeyDown()) {
			if (s == null) {
				SADDLE.put(p.getUUID(), new long[] { now, 0L });
				return false;
			}
			if (s[1] == 0L && now - s[0] >= HOLD_TICKS) {
				SADDLE.remove(p.getUUID());
				return true;
			}
			return false;
		}
		SADDLE.remove(p.getUUID());
		return s != null && s[1] == 0L && now - s[0] < HOLD_TICKS;
	}

	public static void forget(UUID id) {
		SADDLE.remove(id);
	}

	public static void clearSessionState() {
		SADDLE.clear();
	}
}
