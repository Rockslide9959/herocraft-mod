package com.projecthero.mod.stand;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.resources.ResourceLocation;

/**
 * v0.17.2: one Stand (the framework's registry). A Stand has a name, the six canon stat grades (Power, Speed, Range,
 * Stamina, Precision, Potential), a player-shaped skin and a move list. Star Platinum is the first; the Stand Arrow
 * awakens a random one from {@link #pool()}.
 */
public record StandType(String id, String power, String speed, String range, String stamina, String precision, String potential,
		ResourceLocation texture, int colour, List<StandMove> moves) {
	private static final Map<String, StandType> REGISTRY = new LinkedHashMap<>();

	public static final StandType STAR_PLATINUM = register(new StandType("star_platinum", "A", "A", "C", "A", "A", "A",
			ProjectHeroMod.id("textures/entity/stand/star_platinum.png"), 0x9A5CFF, StandMove.STAR_PLATINUM));
	/** v0.18.2: DIO's Stand (jojowiki: A/A/C/A/B/B), a gold player-model body. */
	// The World's skin: "Dio's The World" from planetminecraft.com/skin/dio-s-the-world-jojo-s-bizarre-adventure/ (user's pick, v0.18.2)
	public static final StandType THE_WORLD = register(new StandType("the_world", "A", "A", "C", "A", "B", "B",
			ProjectHeroMod.id("textures/entity/stand/the_world.png"), 0xE8B923, StandMove.THE_WORLD_MOVES));
	/** v0.18.2: Johnny's Stand, Acts 1-4 (the card shows the current Act's grades, {@link Tusk#stats}); the skin is per Act. */
	public static final StandType TUSK = register(new StandType("tusk", "E", "E", "E", "B", "E", "A",
			ProjectHeroMod.id("textures/entity/stand/tusk_act1.png"), 0xFF7FC8, StandMove.TUSK));
	/** v0.18.2: Ringo's Stand (jojowiki: None/A/None/E/None/C) -- no fighting body, a bracelet on the wrist. */
	public static final StandType MANDOM = register(new StandType("mandom", "None", "A", "None", "E", "None", "C",
			ProjectHeroMod.id("textures/entity/stand/mandom.png"), 0x7FD8E6, StandMove.MANDOM));

	public static StandType register(StandType type) {
		REGISTRY.put(type.id(), type);
		return type;
	}

	/** The Stand with that id, or null. */
	public static StandType byId(String id) {
		return id == null ? null : REGISTRY.get(id);
	}

	/** Every Stand the Arrow can awaken. */
	public static List<StandType> pool() {
		return List.copyOf(REGISTRY.values());
	}

	/** v0.18.2: a fighting, player-shaped Stand (punches with an empty hand, mines, copies its user from behind). */
	public boolean humanoid() {
		return this == STAR_PLATINUM || this == THE_WORLD;
	}

	/** v0.18.2: the move with this cooldown key and slot / shift ({@link #move(int, boolean)} returns the first, the tap). */
	public StandMove holdMove(int slot) {
		for (StandMove m : moves) {
			if (m.slot() == slot && !m.shift() && m.held() && slot == 1) {
				return m;
			}
		}
		return null;
	}

	public String nameKey() {
		return "projecthero.stand." + id;
	}

	/** The six grades in card order. */
	public String[] stats() {
		return new String[] { power, speed, range, stamina, precision, potential };
	}

	/** The move bound to a slot (1..6, or 8 for N) and Shift state, or null. */
	public StandMove move(int slot, boolean shift) {
		for (StandMove m : moves) {
			if (m.slot() == slot && m.shift() == shift) {
				return m;
			}
		}
		return null;
	}

	public StandMove move(String moveId) {
		for (StandMove m : moves) {
			if (m.id().equals(moveId)) {
				return m;
			}
		}
		return null;
	}
}
