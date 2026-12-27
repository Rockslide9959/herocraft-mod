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
 * v0.18.11 <b>The Incursion</b>, part 2: Latveria, Doom's country. One per world: snowy mountains and dark woods about 800 blocks across,
 * a village, and his castle on a rock above it. This class is the land: where it is ({@link LatveriaSite}), what it looks like
 * ({@link LatveriaPlan}, {@link LatveriaPainter}) and that it stays whole ({@link LatveriaGuard}). Who defends it: {@link LatveriaDefence}.
 */
public final class Latveria {
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, ProjectHeroMod.id("latveria"));
	/** Used only where the Overworld has no room for it. */
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, ProjectHeroMod.id("latveria"));
	private static final ResourceLocation LATE = ProjectHeroMod.id("latveria");

	/** Places in the castle's coordinates: where the road enters the land, the round hill before the bridge, the bridge's ends, the court. */
	public static final Vec3 ROAD = new Vec3(118.5, 0, 474.5), HILL = new Vec3(124.5, 0, 251.5), GATE = new Vec3(120.5, 0, 185);

	private Latveria() {
	}

	/** After the big Cities have chosen their places. */
	public static void initialize() {
		ServerWorldEvents.LOAD.addPhaseOrdering(Event.DEFAULT_PHASE, LATE);
		ServerWorldEvents.LOAD.register(LATE, (server, level) -> LatveriaSite.bind(level));
		ServerWorldEvents.UNLOAD.register((server, level) -> LatveriaSite.unbind(level));
		ServerChunkEvents.CHUNK_LOAD.register(LatveriaGuard::look);
		ServerTickEvents.END_WORLD_TICK.register(LatveriaGuard::tick);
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
		LatveriaSite.Place p = LatveriaSite.of(random);
		return p != null && p.near(pos.x, pos.z, 8);
	}

	public static boolean paint(WorldGenLevel level, ChunkAccess chunk) {
		LatveriaSite.Place p = LatveriaSite.of(level.getLevel());
		return p != null && LatveriaPainter.paint(level, chunk, p);
	}

	// ================================================================ finding one's way

	/** Is this in Latveria, not only near it? */
	public static boolean in(Level level, double x, double z) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		if (p == null) {
			return false;
		}
		int u = (int) Math.floor(x) - p.x(), v = (int) Math.floor(z) - p.z();
		return LatveriaPlan.in(u, v) && LatveriaPlan.get().blend(u, v) < LatveriaPlan.OURS;
	}

	public static boolean in(Entity e) {
		return in(e.level(), e.getX(), e.getZ());
	}

	/** A place given in the castle's coordinates, on the ground there. {@code c.y} is added. */
	public static Vec3 at(ServerLevel level, Vec3 c) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		int u = (int) Math.floor(LatveriaPlan.u(c.x)), v = (int) Math.floor(LatveriaPlan.v(c.z));
		return new Vec3(p.x() + LatveriaPlan.u(c.x), LatveriaPlan.get().height(u, v) + 1 + c.y, p.z() + LatveriaPlan.v(c.z));
	}

	/** The same without asking the ground: {@code c.y} is the preview's, less nothing. */
	public static Vec3 exact(ServerLevel level, double x, double y, double z) {
		LatveriaSite.Place p = LatveriaSite.of(level);
		return new Vec3(p.x() + LatveriaPlan.u(x), y + LatveriaPlan.UP, p.z() + LatveriaPlan.v(z));
	}
}
