package com.projecthero.mod.ironman.ability;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ironman.IronManAbilityFx;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "when shooting with the repulsors make it a 50% chance for which arm the player shoots with please"): the
 * firing hand of every single-hand repulsor shot, picked on the server 50/50 per shot. The pick decides the beam origin
 * ({@link #palm}), the muzzle particles at it, and the arm pose sent to every viewer ({@link #pose} / {@link #mk3Pose} --
 * the left-hand variants are their own pose ids, so the existing pose payload carries the hand and everyone sees the same arm).
 *
 * <p>Used by the shared palm repulsor ({@code IronManComicFx.repulsor}: Mk II, Mk VII Centurion, Mk VIII Space and the legacy
 * kit), the Mk VI's tap repulsor ({@code IronManAbilities.fireRepulsor}), the Mk III's Repulsor Ray, and the Centurion's
 * Pulse Bolts / Ricochet and the old Stealth silenced repulsor. Two-handed moves (Unibeam, Charged Repulsor, Palm Cannon) and
 * barrages that already alternate keep their own hands.
 *
 * <p>The last pick per player is kept (UUID -> Boolean, no worlds or entities) for gametests; cleared on server stop.
 */
public final class RepulsorArm {
	private static final Map<UUID, Boolean> LAST_LEFT = new ConcurrentHashMap<>();
	/** Gametests: a seeded random for deterministic picks (null = the player's own random). */
	private static volatile RandomSource testRandom;

	private RepulsorArm() {
	}

	/** Picks the hand for one shot: true = the LEFT hand. 50/50. */
	public static boolean pick(ServerPlayer p) {
		RandomSource r = testRandom;
		boolean left = (r != null ? r : p.getRandom()).nextBoolean();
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

	/** Gametests: seed the picks (null restores the player's own random). */
	public static void seedForTests(RandomSource random) {
		testRandom = random;
	}

	/** Server stop ({@code ServerStateReset}). */
	public static void clear() {
		LAST_LEFT.clear();
		testRandom = null;
	}
}
