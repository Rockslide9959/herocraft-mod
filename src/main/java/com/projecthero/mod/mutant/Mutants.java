package com.projecthero.mod.mutant;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.hero.UniquePowers;
import com.projecthero.mod.omnitrix.Omnitrix;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 the Mutants (Rogue, Gambit, Wolverine): the pool the X-Gene draws from. A power joins by calling {@link #register} once
 * from its own initializer, and only when it is playable. See {@code docs/MUTANTS_DESIGN.md}.
 *
 * <pre>
 * Mutants.register(new Mutants.Mutant("gambit", Gambit::hasPower, Gambit::grant, (level, player) -> { cards flare }, 0xFF4FC8));
 * </pre>
 *
 * The awakening scene ({@link MutantAwakening}) plays the shared part (eyes glow in {@code colour}, the player doubles over); at
 * {@link MutantAwakening#BURST_AT} it calls {@code grant}, then {@code burst}. A client-drawn burst hooks in with
 * {@code client.mutant.MutantAwakeningClient.register(key, burst)}.
 */
public final class Mutants {
	/** What bursts out of the player, on the server (sounds, particles). Runs right after the power was granted. */
	@FunctionalInterface
	public interface Burst {
		void play(ServerLevel level, ServerPlayer player);
	}

	/**
	 * @param key    the Hero-Tier key ({@code HeroTiers.HERO_KEYS})
	 * @param holds  whether a player is this Mutant, at any tier (client-safe)
	 * @param grant  the power's own grant, as the X-Gene gives it; false = refused, nothing changed
	 * @param burst  the moment the mutation bursts out
	 * @param colour the eyes' glow, 0xRRGGBB
	 */
	public record Mutant(String key, Predicate<Player> holds, Predicate<ServerPlayer> grant, Burst burst, int colour) {
	}

	private static final Map<String, Mutant> POOL = new LinkedHashMap<>();

	private Mutants() {
	}

	public static void register(Mutant mutant) {
		if (POOL.putIfAbsent(mutant.key(), mutant) != null) {
			throw new IllegalStateException("Mutant registered twice: " + mutant.key());
		}
	}

	public static List<Mutant> all() {
		return List.copyOf(POOL.values());
	}

	@Nullable
	public static Mutant byKey(String key) {
		return POOL.get(key);
	}

	/** Rogue, Gambit or Wolverine. Client-safe. */
	public static boolean isMutant(Player player) {
		for (Mutant m : POOL.values()) {
			if (m.holds().test(player)) {
				return true;
			}
		}
		return false;
	}

	/** What the X-Gene can give this player: every Mutant they aren't already, minus any that unique powers or the Omnitrix refuse. */
	public static List<Mutant> candidates(ServerPlayer player) {
		List<Mutant> out = new ArrayList<>();
		for (Mutant m : POOL.values()) {
			if (!m.holds().test(player) && !com.projecthero.mod.hero.ReleaseGate.hidesHero(m.key()) // v0.18.2: Rogue and Gambit held back
					&& UniquePowers.blockingHolder(player, m.key()) == null && !Omnitrix.rejects(player, m.key())) {
				out.add(m);
			}
		}
		return out;
	}

	/** An even draw from {@link #candidates}, or null when there is nothing to give. */
	@Nullable
	public static Mutant roll(ServerPlayer player, RandomSource random) {
		List<Mutant> pool = candidates(player);
		return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
	}
}
