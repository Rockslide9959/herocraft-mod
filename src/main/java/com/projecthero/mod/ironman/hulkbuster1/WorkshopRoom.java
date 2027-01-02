package com.projecthero.mod.ironman.hulkbuster1;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11 Hulkbuster I: where the pod can stand. It needs a free side behind the pilot: their own way round first, then the nearest one
 * that is free. Uneven ground: it hovers. No side at all: the suit builds itself on without the pod.
 */
public final class WorkshopRoom {
	/** Which clip, facing which way, from where. {@code hovering} = the pilot hangs in the air meanwhile. */
	public record Spot(int variant, float yaw, Vec3 at, boolean hovering) {
	}

	private static final double PX = 1.0 / 16.0;
	private static final int TURNS = 24;

	private WorkshopRoom() {
	}

	public static Spot find(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		double ground = groundUnder(level, at);
		boolean standing = !p.isInWater() && (p.onGround() || at.y - ground < 0.6 && at.y >= ground - 0.01);
		if (standing && !p.onGround()) {
			at = new Vec3(at.x, ground, at.z);
		}
		float best = Float.NaN;
		int bestScore = 0;
		for (int i = 0; i < TURNS; i++) {
			float yaw = p.getYRot() + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * (360f / TURNS);
			if (!podFits(level, at, yaw)) {
				continue;
			}
			// level ground counts most, then a clear way out behind the pod
			int score = 1 + (standing && level(level, at, yaw) ? 2 : 0) + (clear(level, at, yaw, -26, 26, 24, 89, 44, 66) ? 1 : 0);
			if (score > bestScore) {
				bestScore = score;
				best = yaw;
			}
			if (score == (standing ? 4 : 2)) {
				break;
			}
		}
		if (bestScore == 0) {
			return new Spot(WorkshopClip.BARE, p.getYRot(), at, !standing);
		}
		if (standing && bestScore >= 3) {
			return new Spot(WorkshopClip.GROUND, best, at, false);
		}
		return new Spot(standing || p.isInWater() ? WorkshopClip.HOVER : WorkshopClip.AIR, best, at, !standing);
	}

	/** Room for the pod itself and for its two pairs of doors swinging open. */
	static boolean podFits(ServerLevel level, Vec3 at, float yaw) {
		return clear(level, at, yaw, -26, 26, 3, 89, 18, 44) && clear(level, at, yaw, -26, 26, 72, 89, 10, 18) && clear(level, at, yaw, -42, 42, 5, 70, -3, 58);
	}

	/** Do the pod's four feet stand on the pilot's own level? */
	private static boolean level(ServerLevel level, Vec3 at, float yaw) {
		for (int x = -22; x <= 22; x += 44) {
			for (int z = 23; z <= 38; z += 15) {
				if (!(Math.abs(groundUnder(level, world(at, yaw, x, 0, z)) - at.y) < 0.13)) { // a drop (NaN) fails too
					return false;
				}
			}
		}
		return true;
	}

	/** A point of the clip (pixels, z = behind the pilot) in the world. */
	public static Vec3 world(Vec3 feet, float yaw, double x, double y, double z) {
		double r = Math.toRadians(yaw), s = Math.sin(r), c = Math.cos(r);
		// the clip faces -z with its right hand at -x: forward is (-sin, cos), right is (-cos, -sin)
		return new Vec3(feet.x + (s * z + c * x) * PX, feet.y + y * PX, feet.z + (-c * z + s * x) * PX);
	}

	private static boolean clear(ServerLevel level, Vec3 at, float yaw, int x0, int x1, int y0, int y1, int z0, int z1) {
		int nx = steps(x0, x1), ny = steps(y0, y1), nz = steps(z0, z1);
		for (int j = 0; j <= ny; j++) {
			for (int k = 0; k <= nz; k++) {
				for (int i = 0; i <= nx; i++) {
					if (solid(level, world(at, yaw, x0 + (x1 - x0) * i / (double) nx, y0 + (y1 - y0) * j / (double) ny, z0 + (z1 - z0) * k / (double) nz))) {
						return false;
					}
				}
			}
		}
		return true;
	}

	private static int steps(int a, int b) {
		return Math.max(1, (b - a + 7) / 8); // every half block
	}

	private static boolean solid(ServerLevel level, Vec3 q) {
		BlockPos b = BlockPos.containing(q);
		VoxelShape shape = level.getBlockState(b).getCollisionShape(level, b);
		return !shape.isEmpty() && shape.toAabbs().stream().anyMatch(box -> box.contains(q.x - b.getX(), q.y - b.getY(), q.z - b.getZ()));
	}

	/** The ground's height at a spot, near the feet; NaN = a drop. */
	static double groundUnder(ServerLevel level, Vec3 at) {
		for (int dy = 1; dy >= -1; dy--) {
			BlockPos b = BlockPos.containing(at.x, at.y + dy - 0.01, at.z);
			VoxelShape shape = level.getBlockState(b).getCollisionShape(level, b);
			if (!shape.isEmpty()) {
				return b.getY() + shape.max(Direction.Axis.Y);
			}
		}
		return Double.NaN;
	}
}
