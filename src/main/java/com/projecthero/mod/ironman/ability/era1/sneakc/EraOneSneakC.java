package com.projecthero.mod.ironman.ability.era1.sneakc;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.ability.IronManComicAccess;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "you must put more moves on the c key"): the Sneak + tap C attacks of the five Era I suits, one class each --
 * {@link Mk1IronCharge}, {@link Mk2GoldenSpin}, {@link Mk3ShockBurst}, {@link Mk4DepthCharge}, {@link Mk5ShockTrap}. This class
 * registers them, holds the ids their client side draws by, and runs the ones that last longer than a tick: at most one
 * {@link Run} per player, dropped the moment the wearer dies, logs out, changes suit or the suit breaks.
 */
public final class EraOneSneakC {
	/** Pose ids ({@code IronManPosePayload}): 600-609 belong to the Era I Sneak+C moves. */
	public static final int POSE_IRON_CHARGE = 600;
	public static final int POSE_GOLDEN_SPIN = 601;
	public static final int POSE_SHOCK_BURST = 602;
	public static final int POSE_DEPTH_CHARGE = 603;
	public static final int POSE_SHOCK_TRAP = 604;
	/** Beam kinds ({@code IronManBeamPayload}): 60-64 belong to them too. */
	public static final int BEAM_SHOCK = 60;
	public static final int BEAM_TRAP = 61;
	/** Not a beam: the Depth Charge's burst, drawn round the start with the start-to-end distance as its radius. */
	public static final int BEAM_WATER_BURST = 62;

	/** Something a move leaves running. {@link #tick} once per server tick; false = finished. */
	interface Run {
		boolean tick(ServerPlayer p);

		/** Ended early (suit off, broken, dead): put back anything the move changed. */
		default void cancel(ServerPlayer p) {
		}
	}

	private record Active(String suitId, Run run) {
	}

	private static final Map<UUID, Active> RUNS = new HashMap<>();
	private static boolean registered;

	private EraOneSneakC() {
	}

	public static boolean isPose(int anim) {
		return anim >= POSE_IRON_CHARGE && anim <= POSE_SHOCK_TRAP;
	}

	public static boolean isBeam(int kind) {
		return kind >= BEAM_SHOCK && kind <= BEAM_WATER_BURST;
	}

	/** Called once from {@code IronManSneakC.initialize} (both sides). */
	public static void registerAll() {
		if (registered) {
			return;
		}
		registered = true;
		Mk1IronCharge.register();
		Mk2GoldenSpin.register();
		Mk3ShockBurst.register();
		Mk4DepthCharge.register();
		Mk5ShockTrap.register();
		ServerTickEvents.END_SERVER_TICK.register(EraOneSneakC::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> RUNS.remove(handler.getPlayer().getUUID()));
	}

	public static void clearSessionState() {
		RUNS.clear();
	}

	/** Start {@code run} on the worn {@code suitId}, ending whatever this player still had going. */
	static void start(ServerPlayer p, String suitId, Run run) {
		Active old = RUNS.put(p.getUUID(), new Active(suitId, run));
		if (old != null) {
			old.run().cancel(p);
		}
	}

	/** Is one of these moves still going on {@code p}? */
	public static boolean running(ServerPlayer p) {
		return RUNS.containsKey(p.getUUID());
	}

	private static void serverTick(MinecraftServer server) {
		if (RUNS.isEmpty()) {
			return;
		}
		for (Iterator<Map.Entry<UUID, Active>> it = RUNS.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Active> en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null) {
				it.remove();
				continue;
			}
			Active a = en.getValue();
			if (!p.isAlive() || !a.suitId().equals(IronManArmor.wornSuitId(p)) || IronManIntegrity.disabled(p, a.suitId())) {
				a.run().cancel(p);
				it.remove();
			} else if (!a.run().tick(p)) {
				it.remove();
			}
		}
	}

	// ------------------------------------------------------------------ shared bits

	static Vec3 flatLook(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		return flat.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : flat.normalize();
	}

	/** How far ahead of the feet something can be put down without ending up inside a wall. */
	static double clearAhead(ServerPlayer p, Vec3 dir, double want) {
		return Math.max(0.0, Math.min(want, IronManComicAccess.wallDistance(p, p.position().add(0, 0.5, 0), dir, want + 0.4) - 0.4));
	}

	/** The solid ground at or below {@code at} (within 4 blocks), else {@code at}. */
	static Vec3 groundAt(ServerPlayer p, Vec3 at) {
		HitResult hit = p.level().clip(new ClipContext(at.add(0, 0.6, 0), at.subtract(0, 4.0, 0), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, p));
		return hit.getType() == HitResult.Type.MISS ? at : hit.getLocation();
	}
}
