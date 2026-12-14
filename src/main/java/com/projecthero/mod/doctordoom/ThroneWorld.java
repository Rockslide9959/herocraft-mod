package com.projecthero.mod.doctordoom;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Doom's <b>Throne World</b> -- a void pocket dimension ({@code projecthero:doom_throne}, datapack JSON) holding one arena,
 * a patchwork of the mod's worlds ({@link ThroneArena}). The early Time Platform fight and the God Emperor phase happen here.
 */
public final class ThroneWorld {
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("projecthero", "doom_throne"));
	public static final BlockPos ORIGIN = new BlockPos(0, 100, 0);

	private ThroneWorld() {
	}

	public static ServerLevel level(MinecraftServer server) {
		return server.getLevel(DIMENSION);
	}

	/** Makes sure the arena stands (loads its chunks, fills any gaps). Returns the level, or null if the dimension is missing. */
	public static ServerLevel build(MinecraftServer server) {
		ServerLevel level = level(server);
		if (level == null) {
			return null;
		}
		int r = ThroneArena.RADIUS + 2;
		for (int cx = (ORIGIN.getX() - r) >> 4; cx <= (ORIGIN.getX() + r) >> 4; cx++) {
			for (int cz = (ORIGIN.getZ() - r) >> 4; cz <= (ORIGIN.getZ() + r) >> 4; cz++) {
				level.getChunk(cx, cz);
			}
		}
		ThroneArena.restore(level, ORIGIN, ThroneArena.RADIUS);
		return level;
	}

	/** Where fighter {@code i} arrives: a ring on the arena floor facing the dais. */
	public static Vec3 arrival(int i, int of) {
		double a = Math.PI * 0.5 + (i - (of - 1) * 0.5) * 0.35; // the south side, facing the throne in the north
		double r = ThroneArena.RADIUS * 0.7;
		return Vec3.atBottomCenterOf(ORIGIN).add(Math.cos(a) * r, 0.1, Math.sin(a) * r);
	}

	public static void sendIn(ServerLevel throne, ServerPlayer p, int i, int of) {
		Vec3 at = arrival(i, of);
		p.teleportTo(throne, at.x, at.y, at.z, 180f, 0f);
		p.resetFallDistance();
	}

	/** Every player in the Throne World. */
	public static List<ServerPlayer> players(MinecraftServer server) {
		ServerLevel l = level(server);
		return l == null ? List.of() : List.copyOf(l.players());
	}
}
