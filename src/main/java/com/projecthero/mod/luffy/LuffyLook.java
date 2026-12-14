package com.projecthero.mod.luffy;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.hero.power.p17.ElasticityHandlers;
import com.projecthero.mod.hero.visual.MutationVisuals;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 rework (user: "his arms dont stretch to where hes actually aiming, weve already got a power that does it right and its the
 * elasticity power"): Luffy's limbs are drawn by the Elasticity renderer ({@code ElasticityClient}). His moves feed the same synced
 * {@code p17.*} visual channels the Elasticity mutation uses (the length, the start tick, the draw mode, the aim vector from the
 * shoulder to the exact point the blow lands, the giant fist), so the limb reaches the target, in third person and in the first-person
 * body, with the Elasticity extend / hold / wobbling snap-back. {@code ElasticityHandlers.registerVisuals} reads these when the player
 * is not an Elasticity user.
 *
 * <p>One entry per player (UUID): cleared on logout and by {@code ServerStateReset} through {@link LuffyMod#clearSessionState}.
 */
public final class LuffyLook {
	/** One stretched limb: what the {@code p17.arm*} values say while {@code until} has not passed. */
	public record Limb(float len, float t, int mode, long until, Vec3 aim, float girth, float hammer) {
	}

	/** A leg, not an arm (Elasticity draws it from the hip). Shared with {@code ElasticityClient}. */
	public static final int LEG = ElasticityHandlers.ARM_LEG;
	/** A leg held out (a slam's raised leg). */
	public static final int LEG_HOLD = ElasticityHandlers.ARM_LEG_HOLD;

	private static final Map<UUID, Limb> LIMBS = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> BALLOON = new ConcurrentHashMap<>();

	private LuffyLook() {
	}

	static void clearSessionState() {
		LIMBS.clear();
		BALLOON.clear();
	}

	static void forget(UUID id) {
		LIMBS.remove(id);
		BALLOON.remove(id);
	}

	/** The right shoulder (where a stretched arm starts), in the world. */
	public static Vec3 shoulder(Player p, boolean right) {
		float s = p.getScale();
		float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
		Vec3 side = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)).scale((right ? 1 : -1) * 5.0 / 16.0 * s);
		return p.position().add(0, 22.0 / 16.0 * s, 0).add(side);
	}

	/** The right hip (where a stretched leg starts). */
	public static Vec3 hip(Player p) {
		float s = p.getScale();
		float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
		Vec3 side = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)).scale(1.9 / 16.0 * s);
		return p.position().add(0, 12.0 / 16.0 * s, 0).add(side);
	}

	/**
	 * Stretch a limb so it ends exactly at {@code at}: {@code mode} is an {@code ElasticityHandlers.ARM_*} draw mode (or {@link #LEG}),
	 * kept for {@code ticks} (the snap-back plays inside them). {@code girth} thickens it (Gear 3's giant limbs), {@code hammer} &gt; 0
	 * puts the giant fist on the end.
	 */
	public static void stretch(ServerPlayer p, Vec3 at, int mode, int ticks, float girth, float hammer) {
		Vec3 from = ElasticityHandlers.legMode(mode) ? hip(p) : shoulder(p, true);
		Vec3 d = at.subtract(from);
		// a held mode renewed with the same reach keeps its start tick (no restart of the extend)
		Limb old = LIMBS.get(p.getUUID());
		long now = p.level().getGameTime();
		boolean held = ElasticityHandlers.heldMode(mode);
		float t = held && old != null && old.mode() == mode && old.until() >= now ? old.t() : (float) (now % 8192L) + 1.0f;
		float len = (float) Math.max(0.5, d.length() / Math.max(0.3f, p.getScale()));
		LIMBS.put(p.getUUID(), new Limb(len, t, mode, now + Math.max(ticks, held ? 2 : 16), d, girth, hammer));
		MutationVisuals.sync(p);
	}

	/** Turn the limb that is out to a new end point (a sweep, a swing): same start tick, so it stays stretched instead of re-extending. */
	public static void steer(ServerPlayer p, Vec3 at) {
		Limb old = limb(p);
		if (old == null) {
			return;
		}
		Vec3 d = at.subtract(ElasticityHandlers.legMode(old.mode()) ? hip(p) : shoulder(p, true));
		float len = (float) Math.max(0.5, d.length() / Math.max(0.3f, p.getScale()));
		LIMBS.put(p.getUUID(), new Limb(len, old.t(), old.mode(), old.until(), d, old.girth(), old.hammer()));
		MutationVisuals.sync(p);
	}

	/** Pull the limb in at once. */
	public static void retract(ServerPlayer p) {
		if (LIMBS.remove(p.getUUID()) != null) {
			MutationVisuals.sync(p);
		}
	}

	/** The rubber balloon body (the Elasticity Rubber Shield's), for {@code ticks}. */
	public static void balloon(ServerPlayer p, int ticks) {
		BALLOON.put(p.getUUID(), p.level().getGameTime() + ticks);
		MutationVisuals.sync(p);
	}

	/** The live limb, or null. */
	public static Limb limb(Player p) {
		Limb l = LIMBS.get(p.getUUID());
		if (l == null) {
			return null;
		}
		if (l.until() < p.level().getGameTime() || (!Luffy.hasPower(p) && !(p instanceof ServerPlayer sp && LuffyScenes.playing(sp)))) {
			LIMBS.remove(p.getUUID());
			return null;
		}
		return l;
	}

	public static boolean ballooned(Player p) {
		Long until = BALLOON.get(p.getUUID());
		if (until == null) {
			return false;
		}
		if (until < p.level().getGameTime()) {
			BALLOON.remove(p.getUUID());
			return false;
		}
		return true;
	}
}
