package com.projecthero.mod.ironman.ability.era1.sneakc;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.network.EraTwoSneakCPayload;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "you must put more moves on the c key"): what the Sneak + tap C attacks of the Mk VI to IX share -- {@link Mk6FlareBurst},
 * {@link Mk7MagneticCrush}, {@link Mk8AsteroidThrow}, {@link Mk9LavaGeyser}. Each is a short {@link Run} on the server clock, one per
 * player; it ends when the wearer dies, logs out, changes dimension or takes the suit off. Cooldown and energy are
 * {@code IronManSneakC.wentOff}'s.
 */
public final class EraTwoSneakC {
	/** Pose ids (the server pose clock, {@code IronManAbilityFx.play}); drawn by {@code client.ironman.EraTwoSneakCPose} / {@code Hands}. */
	public static final int POSE_FLARES = 480, POSE_MAGNET = 481, POSE_ASTEROID = 482, POSE_GEYSER = 483;

	/** One move in progress. {@code age} is 1 on its first tick. */
	abstract static class Run {
		final String suit;
		final ResourceKey<Level> dim;
		int age;

		Run(ServerPlayer p, String suit) {
			this.suit = suit;
			this.dim = p.level().dimension();
		}

		/** False = over. */
		abstract boolean tick(ServerPlayer p, ServerLevel level);

		/** Does it stop when the suit comes off? */
		boolean needsSuit() {
			return true;
		}
	}

	private static final Map<UUID, Run> RUNS = new HashMap<>();
	private static boolean initialized;

	private EraTwoSneakC() {
	}

	/** Mod init. */
	public static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		EraTwoSneakCPayload.register();
		ServerTickEvents.END_SERVER_TICK.register(EraTwoSneakC::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> RUNS.remove(handler.getPlayer().getUUID()));
	}

	public static boolean isPose(int anim) {
		return anim >= POSE_FLARES && anim <= POSE_GEYSER;
	}

	static void start(ServerPlayer p, Run run) {
		RUNS.put(p.getUUID(), run);
	}

	/** Is one of these moves still going for this player (server)? */
	public static boolean running(Player p) {
		return RUNS.containsKey(p.getUUID());
	}

	private static void serverTick(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, Run>> it = RUNS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Run> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (!step(p, e.getValue())) {
				it.remove();
			}
		}
	}

	private static boolean step(ServerPlayer p, Run run) {
		if (p == null) {
			return false;
		}
		boolean worn = run.suit.equals(IronManArmor.wornSuitId(p)) && IronManArmor.hasChestplate(p, run.suit);
		if (!p.isAlive() || p.level().dimension() != run.dim || run.needsSuit() && !worn) {
			fx(p, EraTwoSneakCPayload.STOP, p.position(), Vec3.ZERO, 0);
			return false;
		}
		run.age++;
		return run.tick(p, p.serverLevel());
	}

	/** Draw something for the wearer and everyone who sees them. */
	static void fx(ServerPlayer p, int kind, Vec3 a, Vec3 b, int data) {
		EraTwoSneakCPayload payload = new EraTwoSneakCPayload(kind, p.getId(), a, b, data);
		ServerPlayNetworking.send(p, payload);
		for (ServerPlayer other : PlayerLookup.tracking(p)) {
			if (other != p) {
				ServerPlayNetworking.send(other, payload);
			}
		}
	}

	static void say(ServerPlayer p, String key) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.sneak_c." + key), true);
	}

	/** The way the wearer faces, level. */
	static Vec3 flat(Player p) {
		return Vec3.directionFromRotation(0f, p.getYRot());
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		RUNS.clear();
	}

	/** Gametests: run this player's move {@code ticks} ticks now. */
	public static void tickForTests(ServerPlayer p, int ticks) {
		for (int i = 0; i < ticks; i++) {
			Run r = RUNS.get(p.getUUID());
			if (r == null) {
				return;
			}
			if (!step(p, r)) {
				RUNS.remove(p.getUUID());
			}
		}
	}
}
