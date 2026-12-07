package com.projecthero.mod.stand;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Wormhole Travel (user: "player aims where they want to end up and then the player shoots themselves, this opens a hollow void
 * in their body which they start spinning into as the hollow moves lower down their body and transfers from their feet to the ground, the
 * wormhole then slide across the ground to the desired location"): where he would come out, and the way the hole takes there. Pure
 * functions of the world, so the server, the aiming marker and every client's drawing agree. {@link TuskMoves} runs the move.
 */
public final class TuskTravel {
	/** He fires into himself, then is spun into the hole; hidden from {@link #IN} on. */
	public static final int SHOT = 6;
	public static final int IN = 28;
	/** Coming up again at the far end. */
	public static final int OUT = 9;
	/** The hole's pace (blocks a tick), and the longest it may take. */
	private static final double PACE = 0.85;
	private static final int LONGEST = 36;
	private static final double STEP = 0.2;

	private TuskTravel() {
	}

	/** Where he would come out, aiming where he looks now; null: nowhere he fits. */
	public static Vec3 spot(Player p, double range) {
		Level level = p.level();
		Vec3 eye = p.getEyePosition(), look = p.getViewVector(1f);
		ClipContext.Fluid fluid = p.isEyeInFluid(FluidTags.WATER) ? ClipContext.Fluid.NONE : ClipContext.Fluid.ANY;
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, fluid, p));
		Vec3 at = hit.getLocation();
		Vec3 out = null;
		if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP) {
			out = fit(p, at);
		} else {
			if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection() != Direction.DOWN) {
				// the side of a block: up on the ledge if this is its top block, else the ground in front of it
				Vec3 in = at.subtract(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.4));
				Vec3 top = ground(p, in.add(0, 1.05, 0), 1.1, fluid);
				out = top == null ? null : fit(p, top);
			}
			if (out == null) {
				Vec3 air = at.add(Vec3.atLowerCornerOf(hit.getType() == HitResult.Type.MISS ? net.minecraft.core.Vec3i.ZERO : hit.getDirection().getNormal()).scale(0.35));
				Vec3 floor = ground(p, air, range + 4, fluid);
				out = floor == null ? null : fit(p, floor);
			}
		}
		return out == null || out.distanceToSqr(p.position()) < 1.5 * 1.5 ? null : out;
	}

	/** The first floor (or water) below {@code from}; null if it starts in a block or there is none. */
	private static Vec3 ground(Player p, Vec3 from, double down, ClipContext.Fluid fluid) {
		BlockHitResult hit = p.level().clip(new ClipContext(from, from.subtract(0, down, 0), ClipContext.Block.COLLIDER, fluid, p));
		return hit.getType() == HitResult.Type.MISS || hit.isInside() ? null : hit.getLocation();
	}

	/** The lying body fits here, or a little to the side (standing up is the game's own business: it crouches or crawls where it must). */
	static Vec3 fit(Player p, Vec3 at) {
		if (p.level().getFluidState(BlockPos.containing(at.x, at.y - 0.05, at.z)).is(FluidTags.LAVA) || p.level().getFluidState(BlockPos.containing(at)).is(FluidTags.LAVA)
				|| at.y <= p.level().getMinBuildHeight()) {
			return null;
		}
		for (double r = 0; r <= 0.61; r += 0.3) {
			for (int k = 0; k < (r == 0 ? 1 : 8); k++) {
				Vec3 c = at.add(Math.cos(k * Math.PI / 4) * r, 0.01, Math.sin(k * Math.PI / 4) * r);
				AABB box = new AABB(c.x - 0.3, c.y, c.z - 0.3, c.x + 0.3, c.y + 0.6, c.z + 0.3);
				if (p.level().noCollision(p, box) && p.level().getWorldBorder().isWithinBounds(box)) {
					return c;
				}
			}
		}
		return null;
	}

	/** The hole's way over the ground: up walls, down drops, straight across a gap with no floor, over water. */
	public static List<Vec3> path(Level level, Vec3 from, Vec3 to) {
		List<Vec3> out = new ArrayList<>();
		out.add(from);
		Vec3 flat = new Vec3(to.x - from.x, 0, to.z - from.z);
		int n = Math.max(1, Mth.ceil(flat.length() / STEP));
		double y = from.y;
		for (int i = 0; i <= n; i++) {
			double x = from.x + flat.x * i / n, z = from.z + flat.z * i / n;
			double next = i == n ? to.y : surface(level, x, y, z);
			if (Double.isNaN(next)) {
				next = Mth.lerp(1.0 / (n - i + 1), y, to.y);
			}
			if (Math.abs(next - y) > 0.6) { // straight up or down the face of it
				Vec3 last = out.get(out.size() - 1);
				out.add(next > y ? new Vec3(last.x, next, last.z) : new Vec3(x, y, z));
			}
			y = next;
			out.add(new Vec3(x, y, z));
		}
		return out;
	}

	/** The surface at (x, z) nearest to {@code y}: up to 12 up if that is inside a block, up to 8 down; NaN: none. */
	private static double surface(Level level, double x, double y, double z) {
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		int from = Mth.floor(y + 0.05);
		double top = top(level, at.set(Mth.floor(x), from, Mth.floor(z)), x, z);
		if (!Double.isNaN(top)) {
			for (int up = 1; up <= 12; up++) {
				double above = top(level, at.set(Mth.floor(x), from + up, Mth.floor(z)), x, z);
				if (Double.isNaN(above) || top < from + up - 0.3) {
					return top;
				}
				top = above;
			}
			return Double.NaN;
		}
		for (int down = 1; down <= 8; down++) {
			top = top(level, at.set(Mth.floor(x), from - down, Mth.floor(z)), x, z);
			if (!Double.isNaN(top)) {
				return top;
			}
		}
		return Double.NaN;
	}

	/** The height of this block's top under (x, z); NaN: nothing there. */
	private static double top(Level level, BlockPos pos, double x, double z) {
		var state = level.getBlockState(pos);
		double h = state.getCollisionShape(level, pos).max(Direction.Axis.Y, x - pos.getX(), z - pos.getZ());
		double f = state.getFluidState().isEmpty() ? Double.NEGATIVE_INFINITY : state.getFluidState().getHeight(level, pos);
		double t = Math.max(h, f);
		return t > 0 ? pos.getY() + t : Double.NaN;
	}

	public static double length(List<Vec3> path) {
		double d = 0;
		for (int i = 1; i < path.size(); i++) {
			d += path.get(i).distanceTo(path.get(i - 1));
		}
		return d;
	}

	/** How long the hole slides. */
	public static int ticks(List<Vec3> path) {
		return Mth.clamp(Mth.ceil(length(path) / PACE), 5, LONGEST);
	}

	/** The point {@code x} (0-1) of the way along. */
	public static Vec3 along(List<Vec3> path, double x) {
		double d = length(path) * Mth.clamp(x, 0, 1);
		for (int i = 1; i < path.size(); i++) {
			double s = path.get(i).distanceTo(path.get(i - 1));
			if (d <= s && s > 0) {
				return path.get(i - 1).lerp(path.get(i), d / s);
			}
			d -= s;
		}
		return path.get(path.size() - 1);
	}
}
