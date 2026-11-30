package com.projecthero.mod.space.ares;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.17.7 space phase 3: the Ares Colossus's dust storm (its phase 2). A local storm round the arena while the Colossus keeps
 * calling {@link #keep} (it lapses {@link #LAPSE_TICKS} after the last call, or at once on {@link #stop}): thick red-brown dust
 * blowing round every player inside it (server particles, so it reads on any client), and {@link #active} answers "is a storm
 * here?" for the Martian Raiders' ambush rule ({@code SpaceMobSpawns.stormAt}).
 *
 * <p>When phase 2's Mars weather lands, its storm state is merged in through {@code SpaceMobSpawns.MARS_STORM}; this one stays the
 * boss's own, local effect. The map holds UUIDs, dimension keys and positions only (no worlds or entities) and is cleared in
 * {@code ServerStateReset}.
 */
public final class AresStorm {
	public static final int LAPSE_TICKS = 40;

	private record Zone(ResourceKey<Level> dim, Vec3 centre, double radius, long lastKeep) {
	}

	private static final Map<UUID, Zone> ZONES = new ConcurrentHashMap<>();

	private AresStorm() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(AresStorm::tick);
	}

	public static void clearSessionState() {
		ZONES.clear();
	}

	/** The storm round {@code owner} is on (call every tick or so while it should be). */
	public static void keep(ServerLevel level, Entity owner, double radius) {
		ZONES.put(owner.getUUID(), new Zone(level.dimension(), owner.position(), radius, level.getGameTime()));
	}

	public static void stop(Entity owner) {
		ZONES.remove(owner.getUUID());
	}

	/** Is a Colossus storm blowing at {@code pos}? */
	public static boolean active(ServerLevel level, BlockPos pos) {
		for (Zone z : ZONES.values()) {
			if (z.dim == level.dimension() && level.getGameTime() - z.lastKeep <= LAPSE_TICKS
					&& z.centre.distanceToSqr(pos.getX() + 0.5, z.centre.y, pos.getZ() + 0.5) <= z.radius * z.radius) {
				return true;
			}
		}
		return false;
	}

	public static boolean activeFor(Entity owner) {
		return ZONES.containsKey(owner.getUUID());
	}

	private static void tick(MinecraftServer server) {
		if (ZONES.isEmpty()) {
			return;
		}
		for (var it = ZONES.entrySet().iterator(); it.hasNext();) {
			Zone z = it.next().getValue();
			ServerLevel level = server.getLevel(z.dim);
			if (level == null || level.getGameTime() - z.lastKeep > LAPSE_TICKS) {
				it.remove();
				continue;
			}
			if (level.getGameTime() % 3 != 0) {
				continue;
			}
			DustParticleOptions dust = new DustParticleOptions(new Vector3f(0.72f, 0.36f, 0.2f), 3.5f);
			DustParticleOptions fine = new DustParticleOptions(new Vector3f(0.85f, 0.55f, 0.35f), 1.5f);
			for (ServerPlayer p : level.players()) {
				if (z.centre.distanceToSqr(p.getX(), z.centre.y, p.getZ()) > z.radius * z.radius) {
					continue;
				}
				// a wall of blowing dust round the player: thick a few blocks off, finer close in
				level.sendParticles(p, dust, true, p.getX(), p.getY() + 1.5, p.getZ(), 14, 6.0, 2.5, 6.0, 0.05);
				level.sendParticles(p, fine, true, p.getX(), p.getY() + 1.2, p.getZ(), 8, 3.0, 1.5, 3.0, 0.1);
			}
		}
	}
}
