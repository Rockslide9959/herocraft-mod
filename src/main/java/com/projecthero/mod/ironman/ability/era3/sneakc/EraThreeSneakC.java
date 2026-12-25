package com.projecthero.mod.ironman.ability.era3.sneakc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.network.EraThreeSneakFxPayload;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "you must put more moves on the c key"): the Sentry Age suits' Sneak + tap C attacks, one class each -- Fortress Fall
 * ({@link Mk11FortressFall}), Thousand Cuts ({@link Mk12ThousandCuts}), Warp Punch ({@link Mk14WarpPunch}), Twin Beam ({@link Mk15TwinBeam})
 * and Grab and Hurl ({@link Mk15HulkbusterHurl}). This class runs whichever one a player has going: it stops when the suit comes off or
 * shuts down, and on death, a trip to another world or a log-out. Cooldown and energy go through {@link IronManSneakC}.
 */
public final class EraThreeSneakC {
	/** Body poses ({@code IronManPosePayload}), drawn by the client's {@code EraThreeSneakPose}. */
	public static final int POSE_FORTRESS = 460, POSE_CUTS_END = 461, POSE_WARP = 462, POSE_TWIN = 463, POSE_TWIN_LEFT = 464, POSE_HURL = 465,
			POSE_SQUEEZE = 466;

	/** a = the spot, b = (height it forms at, the way it faces in radians, 0). */
	public static final int FX_SHIELD = 1;
	/** A dark blur from feet {@code a} to feet {@code b}. */
	public static final int FX_BLUR = 2;
	/** A slash at {@code a}; b = (its tilt in radians, its size, 0). */
	public static final int FX_SLASH = 3;
	/** Two portals: at the owner's fist, and at target's centre + {@code b}. */
	public static final int FX_WARP = 4;
	/** Sent every tick: the hologram (target = 1 on the right, -1 on the left), and while ticks = 1 both beams, to {@code a} and {@code b}. */
	public static final int FX_TWIN = 5;

	/** One move under way. */
	interface Run {
		/** One server tick; false = over. */
		boolean tick(ServerPlayer p);

		/** Over, for whatever reason. */
		default void end(ServerPlayer p) {
		}
	}

	private record Active(String suit, ServerLevel level, Run run) {
	}

	private static final Map<UUID, Active> RUNNING = new HashMap<>();

	private EraThreeSneakC() {
	}

	/** From {@code IronManSneakC.initialize}: the five moves on their suits. */
	public static void registerSneakC() {
		Mk11FortressFall.register();
		Mk12ThousandCuts.register();
		Mk14WarpPunch.register();
		Mk15TwinBeam.register();
		Mk15HulkbusterHurl.register();
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (UUID id : List.copyOf(RUNNING.keySet())) {
				ServerPlayer p = server.getPlayerList().getPlayer(id);
				if (p != null) {
					tickPlayer(p);
				} else {
					RUNNING.remove(id);
				}
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> stop(handler.getPlayer()));
	}

	public static void clearSessionState() {
		RUNNING.clear();
	}

	/** A tap move: {@code press} runs on the press, unless this player's last one is still going. */
	static BiConsumer<ServerPlayer, Boolean> onPress(java.util.function.Consumer<ServerPlayer> press) {
		return (p, pressed) -> {
			if (pressed && !running(p)) {
				press.accept(p);
			}
		};
	}

	/** It goes off: cooldown and energy now, then {@code run} every tick. */
	static void start(ServerPlayer p, String suit, Run run) {
		RUNNING.put(p.getUUID(), new Active(suit, p.serverLevel(), run));
		IronManSneakC.wentOff(p, suit);
	}

	public static boolean running(ServerPlayer p) {
		return RUNNING.containsKey(p.getUUID());
	}

	/** Ends whatever this player has going. */
	public static void stop(ServerPlayer p) {
		Active a = RUNNING.remove(p.getUUID());
		if (a != null) {
			a.run().end(p);
		}
	}

	private static void tickPlayer(ServerPlayer p) {
		Active a = RUNNING.get(p.getUUID());
		if (a == null) {
			return;
		}
		boolean ok = p.isAlive() && p.serverLevel() == a.level() && a.suit().equals(IronManArmor.wornSuitId(p)) && IronManArmor.hasChestplate(p, a.suit())
				&& !IronManIntegrity.disabled(p, a.suit());
		if (!ok || !a.run().tick(p)) {
			stop(p);
		}
	}

	/** Gametests: mock players are not on the server's list, so the test ticks its own. */
	public static void tickForTests(ServerPlayer p) {
		tickPlayer(p);
	}

	// ------------------------------------------------------------------ what the moves share

	static void fx(ServerPlayer p, int kind, int target, Vec3 a, Vec3 b, int ticks) {
		EraThreeSneakFxPayload f = new EraThreeSneakFxPayload(kind, p.getId(), target, a, b, ticks);
		ServerPlayNetworking.send(p, f);
		for (ServerPlayer other : PlayerLookup.tracking(p)) {
			if (other != p) {
				ServerPlayNetworking.send(other, f);
			}
		}
	}

	static void say(ServerPlayer p, String key) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.era3_sneak." + key), true);
	}

	static Vec3 flat(Vec3 v) {
		Vec3 f = new Vec3(v.x, 0, v.z);
		return f.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : f.normalize();
	}

	/** The way the player faces, on the ground plane (also when looking straight up or down). */
	static Vec3 facing(ServerPlayer p) {
		return Vec3.directionFromRotation(0f, p.getYRot());
	}

	/** Nothing solid between the two. */
	static boolean clear(ServerPlayer p, Vec3 a, Vec3 b) {
		return p.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}
}
