package com.projecthero.mod.ironman.fabricator;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.17.7 (user: "if player is wearing an armour they should be able to go to the suit platform and an option to stow the suit
 * away should pop up in the menu ... an arm should go onto a piece of the armour and stay on the center of it ... the armour should
 * fold to the center of the suit where the arm is grabbing ... a compact piece of that armour piece, the arm then takes it off the
 * players body and puts the armour piece onto the suit platform, since the suit platform has 2 arms it can do 2 pieces at once"):
 * the timetable of a worn suit being <b>stowed</b> onto an empty Suit Platform, plus who is being stowed where. Pure numbers, shared
 * by the block entity (the real moves, sounds, sparks), the renderer (arms, folding pieces) and the gametests.
 *
 * <p>The player is held still in front of the pad, facing it ({@link #PLAYER_DISTANCE}). Two arms rise out of the pad's front
 * corners ({@link #ARMS_UP}); each piece then runs the same {@link #WINDOW}-tick window, the two arms working in parallel -- the right
 * arm (+1) the chestplate, then the leggings; the left (-1) the helmet, then the boots, 3 ticks behind (so they never move in lock
 * step):
 * <ol>
 *   <li>{@link #REACH}: the arm reaches to the centre of the worn piece and grips it there ({@link #gripAt});</li>
 *   <li>{@link #FOLD}: the piece's plates fold in toward the grip until it is a compact folded block of that piece;</li>
 *   <li>{@link #takeAt}: the arm lifts it off -- the real stack leaves the armour slot for the rack in that tick (stamped with the
 *       suit's integrity and energy) -- and carries it over ({@link #CARRY});</li>
 *   <li>{@link #placeAt}: it is set on the rack and unfolds into its normal stored look ({@link #UNFOLD}).</li>
 * </ol>
 * Chest + helmet first (8..58), then legs + boots (58..111), the arms sink back into the pad; {@link #TOTAL} = 121 ticks (6 s).
 */
public final class PlatformStow {
	public static final int ARMS_UP = 8;
	public static final int REACH = 10, FOLD = 14, CARRY = 16, UNFOLD = 10;
	public static final int WINDOW = REACH + FOLD + CARRY + UNFOLD; // 50
	/** Each rack slot's window start (0 HEAD, 1 CHEST, 2 LEGS, 3 FEET). */
	private static final int[] START = { ARMS_UP + 3, ARMS_UP, ARMS_UP + WINDOW, ARMS_UP + WINDOW + 3 };
	public static final int TOTAL = START[3] + WINDOW + 10; // 121
	/** How far in front of the pad's centre the player is held (blocks, along the platform's FACING). */
	public static final double PLAYER_DISTANCE = 1.35;
	/** The player must start within this of the pad, and stay within {@link #DRIFT_ABORT} of the spot, else the stow ends. */
	public static final double START_RANGE = 4.5, DRIFT_ABORT = 2.5;

	/** Who is being stowed where (player -> platform), for the logout / freeze hooks. Cleared by {@code ServerStateReset}. */
	private static final Map<UUID, GlobalPos> STOWING = new ConcurrentHashMap<>();
	private static boolean hooked;

	private PlatformStow() {
	}

	public static int start(int slot) {
		return START[slot];
	}

	public static int gripAt(int slot) {
		return START[slot] + REACH;
	}

	public static int takeAt(int slot) {
		return gripAt(slot) + FOLD;
	}

	public static int placeAt(int slot) {
		return takeAt(slot) + CARRY;
	}

	public static int doneAt(int slot) {
		return placeAt(slot) + UNFOLD;
	}

	/** The right arm (+1) takes the chestplate and the leggings, the left (-1) the helmet and the boots. */
	public static int armOf(int slot) {
		return slot == 1 || slot == 2 ? 1 : -1;
	}

	/** 0..1 through phase [{@code from}, {@code from + len}) at {@code age}. */
	public static float phase(float age, int from, int len) {
		return Math.max(0f, Math.min(1f, (age - from) / len));
	}

	/** 0 (whole) .. 1 (a compact folded block) -- the piece folding on the body. */
	public static float fold(int slot, float age) {
		return phase(age, gripAt(slot), FOLD);
	}

	/** 0..1 of the carry from the body to the rack. */
	public static float carry(int slot, float age) {
		return phase(age, takeAt(slot), CARRY);
	}

	/** 0 (compact, just set down) .. 1 (its normal racked look). */
	public static float unfold(int slot, float age) {
		return phase(age, placeAt(slot), UNFOLD);
	}

	// ------------------------------------------------------------------ who is being stowed

	/** The logout hook (finish at once: nothing stays half on, nothing is copied). Idempotent. */
	public static void initialize() {
		if (hooked) {
			return;
		}
		hooked = true;
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer p = handler.getPlayer();
			IronManSuitPlatformBlockEntity be = platformOf(p);
			if (be != null) {
				be.finishStowNow(p);
			}
			STOWING.remove(p.getUUID());
		});
	}

	public static void clearSessionState() {
		STOWING.clear();
	}

	static void mark(UUID player, ServerLevel level, BlockPos pos) {
		STOWING.put(player, GlobalPos.of(level.dimension(), pos.immutable()));
	}

	static void unmark(UUID player) {
		if (player != null) {
			STOWING.remove(player);
		}
	}

	/** Is {@code player} being stowed right now (held still, abilities and armour slots locked)? */
	public static boolean stowing(ServerPlayer player) {
		return player != null && STOWING.containsKey(player.getUUID());
	}

	/** The loaded platform stowing {@code player}, or null. */
	public static IronManSuitPlatformBlockEntity platformOf(ServerPlayer player) {
		GlobalPos at = STOWING.get(player.getUUID());
		if (at == null || player.getServer() == null) {
			return null;
		}
		ServerLevel level = player.getServer().getLevel(at.dimension());
		return level != null && level.isLoaded(at.pos()) && level.getBlockEntity(at.pos()) instanceof IronManSuitPlatformBlockEntity be
				&& be.stowing() ? be : null;
	}
}
