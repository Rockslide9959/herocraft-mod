package com.projecthero.mod.city.big;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.CityArea;
import com.projecthero.mod.city.CityConfig;
import com.projecthero.mod.city.CityLocator;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * v0.18.11 City v2: the 600 x 600 City. Registers the worldgen and tells the City systems ({@link CityLocator}) about it.
 * See {@code docs/CITY_REFERENCE.md}, part C.
 */
public final class BigCities {
	/** Off until the City is good enough to play in; {@code -Dprojecthero.bigcity=true} turns it on for testing. */
	private static final boolean READY = true;
	static final boolean FORCED = Boolean.getBoolean("projecthero.bigcity");

	public static final StructureType<BigCityStructure> STRUCTURE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ProjectHeroMod.id("big_city"),
			() -> BigCityStructure.CODEC);
	public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ProjectHeroMod.id("big_city_chunk"), BigCityPiece::new);
	public static final StructurePlacementType<BigCityPlacement> PLACEMENT = Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, ProjectHeroMod.id("big_city"),
			() -> BigCityPlacement.CODEC);
	public static final StructurePlacementType<OldCityPlacement> OLD_PLACEMENT = Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, ProjectHeroMod.id("old_city"),
			() -> OldCityPlacement.CODEC);

	private static final Map<CityPlan, CityArea> AREAS = new ConcurrentHashMap<>();

	private BigCities() {
	}

	/** Do new worlds and unexplored land get big Cities (instead of v0.16.2's)? */
	public static boolean enabled() {
		return (READY || FORCED) && CityConfig.get().bigCity.enabled;
	}

	static int size() {
		return Math.max(300, Math.min(1200, CityConfig.get().bigCity.sizeBlocks)) / 2 * 2;
	}

	static int spacing() {
		return Math.max(1200, CityConfig.get().bigCity.spacingBlocks) >> 4 << 4;
	}

	static int villagers() {
		return Math.max(0, Math.min(1000, CityConfig.get().bigCity.villagers));
	}

	/**
	 * Is the City around here full? A City has far more beds than people, and without this its villagers would have
	 * children until every bed is taken.
	 */
	public static boolean crowded(ServerLevel level, BlockPos pos) {
		CityPlan p = at(level, pos);
		if (p == null) {
			return false;
		}
		if (Citizens.active() && Citizens.get(level).town(p.id()) != null) {
			return Citizens.isFull(level, p);
		}
		long now = level.getGameTime();
		if (p.countedAt == Long.MIN_VALUE || now - p.countedAt > 400 || now < p.countedAt) {
			p.countedAt = now;
			p.counted = level.getEntities(net.minecraft.world.entity.EntityType.VILLAGER, net.minecraft.world.phys.AABB.of(area(p).bounds()), v -> v.isAlive()).size();
		}
		// (only the loaded part can be counted, so a part of the City fills up to its own share)
		return p.counted >= villagers() * 1.2 * (p.size / 600.0) * (p.size / 600.0) || level.getEntities(net.minecraft.world.entity.EntityType.VILLAGER,
				new net.minecraft.world.phys.AABB(pos).inflate(48), v -> v.isAlive()).size() >= 40;
	}

	public static void initialize() {
		ServerWorldEvents.LOAD.register((server, level) -> {
			CityPlan.people = villagers();
			CitySites.bind(level);
		});
		ServerWorldEvents.UNLOAD.register((server, level) -> CitySites.unbind(level));
		CityLocator.addSource(new Source());
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
			CitySites sites = CitySites.of(level);
			CityPlan p = sites == null ? null : sites.cityNear(chunk.getPos().x, chunk.getPos().z, 0);
			if (p != null) {
				BigCityLayout.chunkLoaded(p, level, chunk);
				CityRenewal.chunkLoaded(p, level, chunk);
			}
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
			CitySites sites = CitySites.of(level);
			CityPlan p = sites == null ? null : sites.cityNear(chunk.getPos().x, chunk.getPos().z, 0);
			if (p != null) {
				Drawings.unloaded(p, chunk.getPos().x, chunk.getPos().z);
			}
		});
		BigCityPlacer.initialize();
		CityRenewal.initialize();
		Citizens.initialize();
		CityOffice.initialize();
		com.projecthero.mod.city.jobs.CityJobs.initialize();
		com.projecthero.mod.city.lair.Lairs.initialize();
		com.projecthero.mod.city.attack.CityAttacks.initialize(); // part 7
	}

	/** Is this chunk a big City's, so that other places, trees and ponds stay out? */
	public static boolean keepsOut(CitySites sites, int chunkX, int chunkZ, int margin) {
		return sites != null && sites.cityNear(chunkX, chunkZ, margin) != null;
	}

	/** The City at a position, or null. */
	public static CityPlan at(ServerLevel level, BlockPos pos) {
		CitySites s = CitySites.of(level);
		return s == null ? null : s.cityNear(pos.getX() >> 4, pos.getZ() >> 4, 0);
	}

	/** What the City systems know a big City as. */
	public static CityArea area(CityPlan p) {
		return AREAS.computeIfAbsent(p, k -> new CityArea(p.id(), new BoundingBox(p.cx - p.half, Underground.lowest(p) - 2, p.cz - p.half, p.cx + p.half - 1,
				p.maxLevel() + 147, p.cz + p.half - 1), List.of(), new BigCityLayout(p)));
	}

	private static final class Source implements CityLocator.Source {
		@Override
		public boolean claims(ServerLevel level, ChunkPos chunk) {
			CitySites s = CitySites.of(level);
			return s != null && s.cityNear(chunk.x, chunk.z, 0) != null;
		}

		@Override
		public CityArea around(ServerLevel level, BlockPos pos) {
			CityPlan p = at(level, pos);
			if (p == null) {
				return null;
			}
			CityArea a = area(p);
			return a.contains(pos) ? a : null;
		}

		@Override
		public List<CityArea> inChunk(ServerLevel level, ChunkPos chunk) {
			CitySites s = CitySites.of(level);
			CityPlan p = s == null ? null : s.cityNear(chunk.x, chunk.z, 0);
			return p == null ? List.of() : List.of(area(p));
		}

		@Override
		public CityArea byId(ServerLevel level, long id) {
			CitySites s = CitySites.of(level);
			CityPlan p = s == null ? null : s.byId(id);
			return p == null ? null : area(p);
		}
	}

	public static void clearSessionState() {
		CitySites.clearAll();
		AREAS.clear();
		Drawings.clear();
		CityRenewal.clear();
		Models.clear();
		BigCityPlacer.clear();
		Citizens.clear();
		CityOffice.clear();
		com.projecthero.mod.city.jobs.CityJobs.clearSessionState();
	}
}
