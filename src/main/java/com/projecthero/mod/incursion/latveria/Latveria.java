package com.projecthero.mod.incursion.latveria;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 <b>The Incursion</b>, part 2: Latveria, Doom's country. One per world: snowy mountains and dark woods about 1100 blocks across,
 * the town of Doomstadt, and his castle on a peak above it. This class is the land: where it is ({@link LatveriaSite}), what it looks like
 * ({@link LatveriaPlan}, {@link LatveriaPainter}), where in it everything happens ({@link LatveriaPlaces}) and that it stays whole ({@link LatveriaGuard}). Who defends it: {@link LatveriaDefence}.
 */
public final class Latveria {
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, ProjectHeroMod.id("latveria"));
	/** Used only where the Overworld has no room for it. */
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, ProjectHeroMod.id("latveria"));
	private static final ResourceLocation LATE = ProjectHeroMod.id("latveria");

	private Latveria() {
	}

	/** After the big Cities have chosen their places. */
	public static void initialize() {
		ServerWorldEvents.LOAD.addPhaseOrdering(Event.DEFAULT_PHASE, LATE);
		ServerWorldEvents.LOAD.register(LATE, (server, level) -> LatveriaSite.bind(level));
		ServerWorldEvents.UNLOAD.register((server, level) -> LatveriaSite.unbind(level));
		ServerChunkEvents.CHUNK_LOAD.register(LatveriaGuard::loaded);
		ServerTickEvents.END_WORLD_TICK.register(LatveriaGuard::tick);
		ServerTickEvents.END_SERVER_TICK.register(LatveriaSite::tick);
		LatveriaGuard.initialize();
		LatveriaDefence.initialize();
		LatveriaCastle.initialize();
	}

	public static void clearStatics() {
		LatveriaSite.clear();
		LatveriaGuard.clear();
		LatveriaDefence.clear();
		LatveriaCastle.clear();
		LatveriaLab.clear();
	}

	// ================================================================ making the land

	/** No village, mine or temple of the generator's this close. */
	public static boolean keepsOut(RandomState random, ChunkPos pos) {
		for (LatveriaSite.Place p : LatveriaSite.all(random)) {
			if (p.near(pos.x, pos.z, 8)) {
				return true;
			}
		}
		return false;
	}

	public static boolean paint(WorldGenLevel level, ChunkAccess chunk) {
		for (LatveriaSite.Place p : LatveriaSite.all(level.getLevel())) {
			if (p.near(chunk.getPos().x, chunk.getPos().z, 0)) {
				return LatveriaPainter.paint(level, chunk, p);
			}
		}
		return false;
	}

	// ================================================================ finding one's way

	/** Is this in Latveria, not only near it? */
	public static boolean in(Level level, double x, double z) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		if (p == null) {
			return false;
		}
		int u = (int) Math.floor(x) - p.x(), v = (int) Math.floor(z) - p.z();
		return p.holds(u + p.x(), v + p.z()) && p.plan().blend(u, v) < LatveriaPlan.OURS;
	}

	public static boolean in(Entity e) {
		return in(e.level(), e.getX(), e.getZ());
	}

	/** The named places of the Latveria the story happens in. */
	public static LatveriaPlaces places(ServerLevel level) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		return (p == null ? LatveriaPlan.get() : p.plan()).places;
	}

	/** A place of the land in the world; a y of 0 means: on the ground there. */
	public static Vec3 at(ServerLevel level, Vec3 c) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		return new Vec3(p.x() + c.x, c.y == 0 ? p.plan().height((int) Math.floor(c.x), (int) Math.floor(c.z)) + 1 : c.y, p.z() + c.z);
	}

	/** A place of the world in the land's coordinates. */
	public static Vec3 local(ServerLevel level, Vec3 at) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		return at.subtract(p.x(), 0, p.z());
	}
}
