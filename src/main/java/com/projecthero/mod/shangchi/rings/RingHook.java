package com.projecthero.mod.shangchi.rings;

import com.projecthero.mod.shangchi.ShangTable;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: what holding X hooks the rings to. Real blocks only. The crosshair decides first: a ceiling, a branch from below or
 * an overhang is a swing; a wall or a ledge far off or high up pulls him there. With the crosshair on nothing it looks for something to
 * swing from ahead of him and above. The same code answers the HUD's hint (client) and the throw (server).
 */
public final class RingHook {
	public record Hook(Vec3 pos, boolean pull) {
	}

	private static final double[] YAWS = { 0, 0.28, -0.28, 0.6, -0.6, 0.95, -0.95 }, PITCHES = { 0.95, 0.7, 1.2, 0.48 };

	private RingHook() {
	}

	/** What is under the crosshair within reach, or null. */
	public static BlockHitResult aimed(Player p, double range) {
		Vec3 eye = p.getEyePosition();
		BlockHitResult h = clip(p.level(), p, eye, eye.add(p.getLookAngle().scale(range)));
		return h.getType() == HitResult.Type.BLOCK ? h : null;
	}

	private static BlockHitResult clip(Level level, Player p, Vec3 from, Vec3 to) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
	}

	/** The hook for a held X, or null when there is nothing to hold on to. */
	public static Hook find(Player p) {
		Vec3 eye = p.getEyePosition();
		BlockHitResult aim = aimed(p, ShangTable.HOOK_RANGE);
		boolean air = !p.onGround() && !p.isInWater();
		if (aim != null) {
			Vec3 at = aim.getLocation();
			double up = at.y - eye.y, dist = at.distanceTo(eye);
			if (aim.getDirection() == Direction.DOWN && up > 2.5) {
				return new Hook(at, false);
			}
			// moving through the air a wall far ahead is only scenery: swing on if there is anything to swing from
			boolean steep = up > dist * 0.42;
			if (dist > 4 && (steep || !air || p.getDeltaMovement().horizontalDistance() < 0.25)) {
				if (up > 5 || dist > 13) {
					return new Hook(at, true);
				}
			}
		}
		Vec3 swing = search(p, eye);
		if (swing != null) {
			return new Hook(swing, false);
		}
		return aim != null && aim.getLocation().distanceTo(eye) > 4 ? new Hook(aim.getLocation(), true) : null;
	}

	/** The best place to swing from in a fan ahead and above: high, ahead, on a chain of 9 to 20 blocks. */
	private static Vec3 search(Player p, Vec3 eye) {
		Vec3 flat = RingPaths.flat(p);
		Vec3 v = p.getDeltaMovement();
		Vec3 dir = new Vec3(flat.x + v.x * 0.5, 0, flat.z + v.z * 0.5).normalize();
		double yaw = Math.atan2(dir.z, dir.x), best = -1;
		Vec3 out = null;
		for (double pitch : PITCHES) {
			for (double dy : YAWS) {
				double h = Math.cos(pitch);
				Vec3 d = new Vec3(Math.cos(yaw + dy) * h, Math.sin(pitch), Math.sin(yaw + dy) * h);
				BlockHitResult hit = clip(p.level(), p, eye, eye.add(d.scale(30)));
				if (hit.getType() != HitResult.Type.BLOCK) {
					continue;
				}
				Vec3 at = hit.getLocation();
				double up = at.y - eye.y, len = at.distanceTo(eye);
				if (up < 3 || len < 4) {
					continue;
				}
				double ahead = (at.x - eye.x) * dir.x + (at.z - eye.z) * dir.z;
				double score = 10 + Math.min(up, 16) + Math.min(ahead, 12) * 0.8 - Math.abs(len - 14) * 0.6 - Math.abs(dy) * 4;
				if (score > best) {
					best = score;
					out = at;
				}
			}
		}
		return out;
	}

	/** The block the hook holds is still there. */
	public static boolean holds(Player p, Vec3 at) {
		Vec3 eye = p.getEyePosition();
		Vec3 d = at.subtract(eye).normalize().scale(0.7);
		return !p.level().getBlockState(net.minecraft.core.BlockPos.containing(at.add(d.scale(0.3)))).getCollisionShape(p.level(), net.minecraft.core.BlockPos.containing(at.add(d.scale(0.3)))).isEmpty()
				|| clip(p.level(), p, at.subtract(d), at.add(d)).getType() == HitResult.Type.BLOCK;
	}

	/** Ticks the hook flies for. */
	public static int flight(double dist) {
		return Math.max(2, (int) Math.ceil(dist / ShangTable.HOOK_SPEED));
	}
}
