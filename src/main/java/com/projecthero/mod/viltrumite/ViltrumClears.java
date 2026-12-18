package com.projecthero.mod.viltrumite;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.7: the planet-clear tracker, the invasion's trigger. A planet counts as <b>beaten</b> when one of its bosses dies or its arena
 * is won with the player among the fighters:
 * <ul>
 * <li>{@link Planet#MARS}: the Ares Colossus ({@code AresArena.reward}), the Trials of Ares ({@code Trials.win}) or the Sandworm
 * ({@code MarsWorm.reward});</li>
 * <li>{@link Planet#MOON}: the Eclipse Toad ({@code EclipseToads.reward});</li>
 * <li>{@link Planet#BELT}: Rulk ({@code BeltWorm.reward}).</li>
 * </ul>
 * The icy moon has no boss yet; {@link Planet#ICY_MOON} is kept for when it does. A clear is recorded for the player and everyone in
 * their squad (offline members too: it is stored by UUID). On the 2nd distinct planet the player is silently <b>informed</b>
 * ({@link ViltrumState#informed}): nothing happens until they next fly a rocket home ({@link ViltrumScout}).
 */
public final class ViltrumClears {
	public enum Planet {
		MOON, MARS, BELT, ICY_MOON;

		public int bit() {
			return 1 << ordinal();
		}
	}

	/** Distinct planets needed. */
	public static final int TO_INFORM = 2;

	private ViltrumClears() {
	}

	/** {@code p} beat {@code planet}: recorded for them and their squad; returns the players newly informed. */
	public static Set<UUID> record(ServerPlayer p, Planet planet) {
		return record(p.server, p.getUUID(), planet);
	}

	public static Set<UUID> record(MinecraftServer server, UUID player, Planet planet) {
		ViltrumState st = ViltrumState.get(server);
		Set<UUID> who = new LinkedHashSet<>();
		who.add(player);
		Squad squad = SquadManager.get(server).squadOf(player);
		if (squad != null) {
			who.addAll(squad.members());
		}
		Set<UUID> informed = new LinkedHashSet<>();
		for (UUID u : who) {
			int bits = st.planets.getOrDefault(u, 0) | planet.bit();
			st.planets.put(u, bits);
			if (Integer.bitCount(bits) >= TO_INFORM && st.informed.add(u)) {
				informed.add(u);
			}
		}
		st.setDirty();
		if (!informed.isEmpty()) {
			ProjectHeroMod.LOGGER.info("[ProjectHero] Viltrum has been informed about {} player(s)", informed.size());
		}
		return informed;
	}

	public static int count(MinecraftServer server, UUID player) {
		return Integer.bitCount(ViltrumState.get(server).planets.getOrDefault(player, 0));
	}

	public static boolean informed(MinecraftServer server, UUID player) {
		return ViltrumState.get(server).informed.contains(player);
	}

	/** Safe for any caller: never lets a tracker problem break a boss's reward. */
	public static void safeRecord(ServerPlayer p, Planet planet) {
		if (ViltrumiteMod.held()) {
			return; // v0.18.7: held back from the public release -- planet clears never inform Viltrum
		}
		try {
			record(p, planet);
		} catch (RuntimeException e) {
			ProjectHeroMod.LOGGER.warn("[ProjectHero] planet clear not recorded", e);
		}
	}
}
