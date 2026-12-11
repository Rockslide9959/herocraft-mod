package com.projecthero.mod.saiyan;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2: the seam between the form rules (this package: the moon, the timers, the tail) and the Great Ape itself
 * ({@code saiyan.ape}: its body, size and moves). The ape registers itself at init; with nothing registered, or {@link Impl#enabled}
 * false, the moon does nothing.
 */
public final class SaiyanApeBridge {
	public interface Impl {
		boolean enabled();

		/** There is room to grow here; tells the player if not. */
		boolean canEnter(ServerPlayer player);

		void enter(ServerPlayer player, boolean golden);

		/** Safe to call twice. */
		void exit(ServerPlayer player, boolean instant);

		/** Every tick while he is an ape. */
		void tick(ServerPlayer player);

		/** Both sides. */
		boolean isApe(Player player);

		/** Growing, or in the middle of a move. */
		boolean busy(ServerPlayer player);

		// the ape's keys: true = it started
		boolean stomp(ServerPlayer player);

		boolean groundPound(ServerPlayer player);

		boolean mouthBlastStart(ServerPlayer player);

		boolean mouthBlastRelease(ServerPlayer player);

		boolean leap(ServerPlayer player);

		boolean chestBeat(ServerPlayer player);

		/** v0.18.5 Shift+Z: the Ape Stomp, a both-feet stomp whose shockwave ring rolls out. */
		default boolean apeStomp(ServerPlayer player) {
			return false;
		}

		/** v0.18.5: a Great Ape's fur turns gold where it stands (the Power Ball cutscene, the Golden charge). */
		default void makeGolden(ServerPlayer player) {
		}
	}

	private static Impl impl;

	private SaiyanApeBridge() {
	}

	public static void register(Impl ape) {
		impl = ape;
	}

	/** Null until the ape is registered. */
	public static Impl get() {
		return impl;
	}

	public static boolean enabled() {
		return impl != null && impl.enabled();
	}
}
