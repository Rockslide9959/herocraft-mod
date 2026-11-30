package com.projecthero.mod.ironman;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 round 4 (user: "make the oil spray power better, when player sprint flies and sprays oil the trail it makes isn't
 * connected, please fix that"): the Mk III Oil Slick's spray geometry, shared by the server (where the oil lands, the
 * trail between squirts -- {@code EraOneMk3Moves}) and the client (the drawn spray stream from the palm to the same spot --
 * {@code client.ironman.IronManOilRenderer}), so the stream always ends where the oil really goes.
 *
 * <ul>
 *   <li><b>Reach:</b> the stream lands where the look meets the ground, measured from the wearer's real height above it (so
 *   spraying while flying low still lands where you look), kept {@link #AHEAD_MIN} .. {@link #AHEAD_MAX} ahead; the
 *   ground is looked for up to {@link #MAX_DROP} below.</li>
 *   <li><b>Trail:</b> {@link #trail} fills the path between the last squirt's landing and this one at a fixed spacing, so
 *   fast movement lays one unbroken strip instead of beads every few blocks.</li>
 * </ul>
 */
public final class Mk3OilSpray {
	private Mk3OilSpray() {
	}

	/** The stream lands 1.5 to 7 blocks ahead (round 4: was 5). */
	public static final double AHEAD_MIN = 1.5;
	public static final double AHEAD_MAX = 7.0;
	/** The ground under the landing spot is looked for this far down (round 4: was 8, so low flight still reaches it). */
	public static final double MAX_DROP = 12.0;

	/** The flat look (yaw direction when looking straight up / down). */
	public static Vec3 flatLook(Vec3 look, float yRot) {
		Vec3 flat = new Vec3(look.x, 0, look.z);
		return flat.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, yRot) : flat.normalize();
	}

	/** How far ahead the stream lands for a look and an eye height above the ground (clamped to the reach). */
	public static double ahead(Vec3 look, double eyeAboveGround) {
		double flat = Math.sqrt(look.x * look.x + look.z * look.z);
		double ahead = look.y < -0.05 ? Math.max(0.5, eyeAboveGround) / -look.y * flat : AHEAD_MAX;
		return Math.max(AHEAD_MIN, Math.min(AHEAD_MAX, ahead));
	}

	/**
	 * Where the stream from {@code who} (feet at {@code feet}, eyes {@code eyeHeight} above them, looking along {@code look})
	 * lands, or null over a drop with no floor within reach.
	 */
	public static Vec3 landing(Level level, Entity who, Vec3 feet, Vec3 look, float yRot, double eyeHeight) {
		Vec3 under = groundBelow(level, who, feet);
		double eyeAbove = eyeHeight + (under == null ? 0.0 : Math.max(0.0, feet.y - under.y));
		return groundBelow(level, who, feet.add(flatLook(look, yRot).scale(ahead(look, eyeAbove))));
	}

	/** The ground at or under {@code at} (from 1.5 above it, up to {@link #MAX_DROP} down); null if there is none. */
	public static Vec3 groundBelow(Level level, Entity who, Vec3 at) {
		BlockHitResult hit = level.clip(new ClipContext(at.add(0, 1.5, 0), at.subtract(0, MAX_DROP, 0), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, who));
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}

	/**
	 * The points to oil between the last landing {@code from} (already oiled, not included) and this one {@code to} (always
	 * the last point): every {@code spacing} blocks along the segment. A short hop gives just {@code to}.
	 */
	public static List<Vec3> trail(Vec3 from, Vec3 to, double spacing) {
		List<Vec3> out = new ArrayList<>();
		double len = from == null ? 0.0 : from.distanceTo(to);
		int steps = Math.max(1, (int) Math.ceil(len / spacing - 1.0e-6));
		for (int i = 1; i < steps; i++) {
			out.add(from.lerp(to, (double) i / steps));
		}
		out.add(to);
		return out;
	}
}
