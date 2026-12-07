package com.projecthero.mod.space.village;

import java.util.Collection;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.moonfolk.MoonfolkQuest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * v0.18.2: the Moon villages (docs/MOON_VILLAGE_REFERENCE.md): the structure, and the questions the rest of the mod asks about one.
 *
 * <pre>
 *   MoonVillages.hasAir(level, x, y, z)   under the Air Veil of a village: breathe, and spawn nothing hostile
 *   MoonVillages.bossBeaten(players)      the Moon Eater is dead: their villages celebrate and lower their prices for good
 * </pre>
 */
public final class MoonVillages {
	public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, ProjectHeroMod.id("moon_village"));
	public static StructureType<MoonVillageStructure> TYPE;
	public static StructurePieceType PIECE;

	private MoonVillages() {
	}

	public static void initialize() {
		TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ProjectHeroMod.id("moon_village"), () -> MoonVillageStructure.CODEC);
		PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ProjectHeroMod.id("moon_village"), (StructurePieceType) MoonVillagePiece::new);
	}

	/** The village whose grounds (the cave, the rock round it and the crack above) hold this spot, or null. Loads nothing. */
	public static MoonVillagePiece at(ServerLevel level, double x, double y, double z) {
		if (level.dimension() != SpaceDimensions.MOON || y > 200) {
			return null;
		}
		BlockPos pos = BlockPos.containing(x, y, z);
		Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(KEY);
		if (s == null || !level.hasChunkAt(pos)) {
			return null;
		}
		StructureStart start = level.structureManager().getStructureWithPieceAt(pos, s);
		for (StructurePiece p : start.getPieces()) {
			if (p instanceof MoonVillagePiece v && v.getBoundingBox().isInside(pos)) {
				return v;
			}
		}
		return null;
	}

	/** Is this spot in a village's air (under its veil)? Nothing hostile may spawn there either. */
	public static boolean hasAir(ServerLevel level, double x, double y, double z) {
		MoonVillagePiece v = at(level, x, y, z);
		return v != null && v.air(x, y, z);
	}

	/**
	 * The boss's hook: call once with every player who beat the Moon Eater. Each gets lower prices in every village for good, and a
	 * party the next time they walk into one (at once if they are in one).
	 */
	public static void bossBeaten(Collection<ServerPlayer> players) {
		players.forEach(MoonfolkQuest::bossBeaten);
	}
}
