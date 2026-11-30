package com.projecthero.mod.space.gear;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 space phase 3: the Helium-3 Reactor Cell's permanent energy-cap boosts, per player per Iron Man suit id: each cell adds
 * {@link #PER_CELL} to that suit's reactor capacity, up to {@link #MAX_CELLS} cells per suit (+300). Only suits with a real reactor
 * (Era I and II, {@code IronManEnergy.real}) take cells. Stored in a persistent attachment that survives death and is synced to its
 * owner (the HUD reads it); {@code IronManEnergy.capacity(player, suit)} adds it on top of the suit's own capacity.
 */
public final class Helium3Boost {
	public static final float PER_CELL = 100f;
	public static final int MAX_CELLS = 3;

	private static final StreamCodec<RegistryFriendlyByteBuf, Map<String, Integer>> STREAM = ByteBufCodecs.<RegistryFriendlyByteBuf, String, Integer, Map<String, Integer>>map(
			HashMap::new, ByteBufCodecs.STRING_UTF8.cast(), ByteBufCodecs.VAR_INT.cast());

	public static final AttachmentType<Map<String, Integer>> CELLS = AttachmentRegistry.create(ProjectHeroMod.id("helium3_cells"),
			b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)).initializer(HashMap::new).copyOnDeath()
					.syncWith(STREAM, AttachmentSyncPredicate.targetOnly()));

	private Helium3Boost() {
	}

	static void initialize() {
	}

	/** Cells used on {@code suitId} by {@code player}. */
	public static int cells(Player player, String suitId) {
		if (player == null || suitId == null) {
			return 0;
		}
		Map<String, Integer> m = player.getAttached(CELLS);
		return m == null ? 0 : Math.max(0, Math.min(MAX_CELLS, m.getOrDefault(suitId, 0)));
	}

	/** The extra capacity {@code player}'s cells give {@code suitId}. */
	public static float bonus(Player player, String suitId) {
		return cells(player, suitId) * PER_CELL;
	}

	/** Uses one cell on {@code suitId}; false when the suit already has {@link #MAX_CELLS}. */
	public static boolean add(Player player, String suitId) {
		int n = cells(player, suitId);
		if (n >= MAX_CELLS) {
			return false;
		}
		Map<String, Integer> m = new HashMap<>(player.getAttachedOrElse(CELLS, Map.of()));
		m.put(suitId, n + 1);
		player.setAttached(CELLS, m);
		return true;
	}
}
