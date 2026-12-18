package com.projecthero.mod.atlantis;

import com.projecthero.mod.atlantis.block.AtlantisBlocks;
import com.projecthero.mod.atlantis.item.AtlantisItems;
import com.projecthero.mod.atlantis.item.CrownOfTheDeepItem;
import com.projecthero.mod.atlantis.worldgen.AtlantisWorldgen;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.7: the <b>Sunken Atlantean City</b>, a Tier 4 dungeon on the deep ocean floor: a walled, layered city of flooded
 * streets, collapsed watchtowers and coral-grown halls round a domed palace. Glass air domes (Breath Coral inside) let you
 * cross it; a flooding chamber guards the gate and Sentry Eyes burn intruders; three tide valves in the Hall of Tides must be
 * set to match the carvings at the watchtowers' feet to open the palace; a hidden conch opens the secret treasury; and in the
 * Maw, the abyss south of the city, four Abyssal Chanters are calling up <b>Charybdis, the Maelstrom</b> (the Ritual of the Maw);
 * her death opens the Tier 4 vault. Atlantean soldiers (tridents) and guardians patrol.
 * Prize: the Crown of the Deep. No alarm system. See {@code docs/SUNKEN_CITY_REFERENCE.md}.
 *
 * <p>No static per-world state: cleared cities live in {@link AtlantisState}.
 */
public final class AtlantisMod {
	/** The city's accent colour (sea-glass teal). */
	public static final int COLOUR = 0x4FD8C8;

	private AtlantisMod() {
	}

	public static void initialize() {
		AtlantisBlocks.initialize();
		AtlantisItems.initialize();
		AtlantisEntityTypes.initialize();
		AtlantisWorldgen.initialize();
		CharybdisNet.initialize();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % CrownOfTheDeepItem.REFRESH_TICKS != 0) {
				return;
			}
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				CrownOfTheDeepItem.tickWearer(p);
			}
		});
	}
}
