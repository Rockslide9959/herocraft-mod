package com.projecthero.mod.wolverine;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.network.WolverineSensePayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;

import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * The Wolverine's enhanced senses: every mob hunting him glows orange (always on), and the N-key Sniff
 * highlights every living thing within 40 blocks for 20 seconds. Both are pure "tell this one client"
 * packets -- the outline is drawn by the Wolverine's own client, so nobody else can see it.
 */
public final class WolverineSense {
	private static final String SNIFF_GUARD = "sniff";

	private WolverineSense() {
	}

	/** Mobs currently targeting {@code player} within the hunter radius. */
	public static int[] hunters(ServerPlayer player) {
		double r = WolverineConfig.HUNTER_RADIUS;
		List<Mob> mobs = player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(r),
				m -> m.isAlive() && m.getTarget() == player && m.distanceToSqr(player) <= r * r);
		int[] ids = new int[mobs.size()];
		for (int i = 0; i < ids.length; i++) {
			ids[i] = mobs.get(i).getId();
		}
		return ids;
	}

	/** Called every server tick for a Wolverine: refresh the hunter list on the scan interval. */
	public static void tick(ServerPlayer player) {
		if (player.tickCount % WolverineConfig.HUNTER_SCAN_TICKS != 0) {
			return;
		}
		int[] ids = hunters(player);
		// an empty list is only worth a packet now and then (the client set expires by itself anyway)
		if (ids.length > 0 || player.tickCount % (WolverineConfig.HUNTER_SCAN_TICKS * 4) == 0) {
			ServerPlayNetworking.send(player, new WolverineSensePayload(ids, new int[0], 0));
		}
	}

	/** N key: sniff the air. Highlights every living entity within range for {@link WolverineConfig#SNIFF_TICKS}. */
	public static void sniff(ServerPlayer player) {
		if (!Wolverine.hasPower(player) || Wolverine.inChamber(player)) {
			return;
		}
		if (!Wolverine.abilityReady(player, SNIFF_GUARD)) {
			return; // anti-spam only -- the sniff itself has no cooldown
		}
		Wolverine.triggerCooldown(player, SNIFF_GUARD, WolverineConfig.SNIFF_SPAM_GUARD);
		double r = WolverineConfig.SNIFF_RADIUS;
		List<LivingEntity> found = player.serverLevel().getEntitiesOfClass(LivingEntity.class,
				player.getBoundingBox().inflate(r),
				e -> e != player && e.isAlive() && !(e instanceof ArmorStand) && e.distanceToSqr(player) <= r * r);
		List<Integer> ids = new ArrayList<>(found.size());
		WolverineTrack.remember(player, found);
		for (LivingEntity e : found) {
			ids.add(e.getId());
		}
		ServerPlayNetworking.send(player, new WolverineSensePayload(hunters(player),
				ids.stream().mapToInt(Integer::intValue).toArray(), WolverineConfig.SNIFF_TICKS));
		// v0.16.1: his own sniff (a few quick inhales through the nose) instead of the Sniffer mob's noises
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				WolverineSounds.SNIFF, SoundSource.PLAYERS, 1.0f, 0.95f + player.getRandom().nextFloat() * 0.1f);
	}
}
