package com.projecthero.mod.ironman.ability;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.IronManAbilityFx;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "when shooting with the repulsors make it a 50% chance for which arm the player shoots with please", then
 * "instead of making a 50% chance for which hand shoots a repulsor just make it alternating hands please"): the firing hand of
 * every single-hand repulsor shot ALTERNATES per player on the server -- right, left, right, left... (the first shot after
 * joining or a server start is the right hand). The pick decides the beam origin ({@link #palm}), the muzzle particles at it,
 * and the arm pose sent to every viewer ({@link #pose} / {@link #mk3Pose} -- the left-hand variants are their own pose ids, so
 * the existing pose payload carries the hand and every client, the shooter's included, draws the same arm and palm glow).
 *
 * <p>Used by the shared palm repulsor ({@code IronManComicFx.repulsor}: Mk II, Mk VII Centurion, Mk VIII Space and the legacy
 * kit), the Mk VI's tap repulsor ({@code IronManAbilities.fireRepulsor}), the Mk III's Repulsor Ray, the Mk IV / Mk V / Mk VII /
 * Mk VIII single-hand shots, and the Centurion's Pulse Bolts / Ricochet. Two-handed moves (Unibeam, Charged Repulsor, Palm
 * Cannon) and barrages that already alternate keep their own hands.
 *
 * <p>The last hand per player is kept (UUID -> Boolean, no worlds or entities); the next shot uses the other one. Cleared on
 * server stop ({@code ServerStateReset}).
 */
public final class RepulsorArm {
	private static final Map<UUID, Boolean> LAST_LEFT = new ConcurrentHashMap<>();

	private RepulsorArm() {
	}

	/** Picks the hand for one shot: true = the LEFT hand. Alternates per player, starting with the right hand. */
	public static boolean pick(ServerPlayer p) {
		Boolean last = LAST_LEFT.get(p.getUUID());
		boolean left = last != null && !last;
		if (!com.projecthero.mod.ironman.suit.MicroRepeaterCall.palmOn(p, !left)) {
			left = !left; // v0.18.11: that gauntlet is still on its way
		}
		LAST_LEFT.put(p.getUUID(), left);
		return left;
	}

	/** The palm of the chosen hand, a little in front of the shoulder (the right one is {@code IronManComicFx.palm}). */
	public static Vec3 palm(ServerPlayer p, boolean left) {
		Vec3 look = p.getLookAngle();
		Vec3 right = IronManAbilities.rightOf(p, look);
		double s = p.getScale();
		return p.getEyePosition().add(look.scale(0.6 * s)).add(right.scale((left ? -0.35 : 0.35) * s)).add(0, -0.35 * s, 0);
	}

	/** The shared repulsor pose for the chosen hand. */
	public static int pose(boolean left) {
		return left ? IronManAbilityFx.REPULSOR_LEFT : IronManAbilityFx.REPULSOR;
	}

	/** The Mk III Repulsor Ray pose for the chosen hand. */
	public static int mk3Pose(boolean left) {
		return left ? IronManAbilityFx.MK3_REPULSOR_LEFT : IronManAbilityFx.MK3_REPULSOR;
	}

	/** The hand of {@code p}'s last single-hand repulsor shot: TRUE left, FALSE right, null none yet. */
	public static Boolean lastLeft(ServerPlayer p) {
		return LAST_LEFT.get(p.getUUID());
	}

	/** Forgets {@code p}'s last hand, so the next shot is the right hand again (gametests). */
	public static void reset(ServerPlayer p) {
		LAST_LEFT.remove(p.getUUID());
	}

	/** Server stop ({@code ServerStateReset}). */
	public static void clear() {
		LAST_LEFT.clear();
	}
}
