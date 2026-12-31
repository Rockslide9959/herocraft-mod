package com.projecthero.mod.ironman.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11 (user: "just have it go back to being in sentry mode near wherever it was just then"): where a suit that has ended a job stands guard:
 * right there, on the nearest safe open ground. Not in water, lava or fire, not in a doorway or a gap one block wide, not at the edge of a drop
 * and not where it would touch a wall; the last three only if there is anything better near.
 */
public final class SentryRest {
	private static final double[] RINGS = { 0, 1.5, 2.5, 3.5, 5, 7 };
	/** Up a step or two, and down this far when it is in the air. */
	private static final int UP = 2, DOWN = 24;
	/** Clear of whoever just had it on. */
	private static final double CLEAR = 1.2;

	private SentryRest() {
	}

	/** The nearest good place round {@code from} that is in sight of it, {@code who} (may be null) not in the way; null = none. */
	public static Vec3 near(ServerLevel level, IronManSentryEntity suit, Vec3 from, Entity who) {
		for (boolean strict : new boolean[] { true, false }) {
			for (double ring : RINGS) {
				for (int i = 0; i < (ring == 0 ? 1 : 8); i++) {
					Vec3 off = Vec3.directionFromRotation(0f, suit.getYRot() + 180f + i * 45f).scale(ring);
					Vec3 at = column(level, suit, from, from.add(off), who, strict);
					if (at != null) {
						return at;
					}
				}
			}
		}
		return null;
	}

	private static Vec3 column(ServerLevel level, IronManSentryEntity suit, Vec3 from, Vec3 c, Entity who, boolean strict) {
		if (!level.isLoaded(BlockPos.containing(c))) {
			return null;
		}
		for (int y = (int) Math.floor(c.y) + UP; y >= Math.floor(c.y) - DOWN; y--) {
			Vec3 at = stand(level, suit, BlockPos.containing(c.x, y, c.z), strict);
			if (at == null) {
				continue;
			}
			if (who != null && who.position().distanceTo(at) < CLEAR) {
				return null;
			}
			return at.distanceTo(from) < 0.8 || level.clip(new ClipContext(from.add(0, 1, 0), at.add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, suit))
					.getType() == HitResult.Type.MISS ? at : null; // (never through a wall or a floor)
		}
		return null;
	}

	/** On its feet in {@code pos}, or null. */
	static Vec3 stand(ServerLevel level, IronManSentryEntity suit, BlockPos pos, boolean strict) {
		double top = floor(level, pos);
		if (Double.isNaN(top)) {
			return null;
		}
		Vec3 at = new Vec3(pos.getX() + 0.5, top, pos.getZ() + 0.5);
		AABB box = suit.getDimensions(Pose.STANDING).makeBoundingBox(at);
		if (!level.noCollision(suit, strict ? box.inflate(0.25, 0, 0.25).move(0, 0.02, 0) : box.move(0, 0.02, 0))) {
			return null;
		}
		for (BlockPos q : new BlockPos[] { pos.below(), pos, pos.above() }) {
			BlockState s = level.getBlockState(q);
			if (!s.getFluidState().isEmpty() || s.is(BlockTags.FIRE) || s.is(BlockTags.CAMPFIRES) || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.CACTUS)
					|| s.is(Blocks.POWDER_SNOW) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.COBWEB) || s.is(Blocks.NETHER_PORTAL) || s.is(Blocks.END_PORTAL)
					|| s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock
					|| s.getBlock() instanceof BasePressurePlateBlock) {
				return null;
			}
		}
		if (!strict) {
			return at;
		}
		int ground = 0;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos by = pos.relative(d);
			ground += wall(level, by) || !Double.isNaN(floor(level, by)) || !Double.isNaN(floor(level, by.below())) ? 1 : 0;
		}
		boolean gap = wall(level, pos.north()) && wall(level, pos.south()) || wall(level, pos.west()) && wall(level, pos.east());
		return ground < 4 || gap ? null : at;
	}

	/** How high the ground in {@code pos} is (a slab or a carpet in it counts), NaN = none to stand on. */
	private static double floor(ServerLevel level, BlockPos pos) {
		VoxelShape in = level.getBlockState(pos).getCollisionShape(level, pos);
		if (!in.isEmpty()) {
			double h = in.max(Direction.Axis.Y);
			return h <= 0.6 ? pos.getY() + h : Double.NaN;
		}
		VoxelShape under = level.getBlockState(pos.below()).getCollisionShape(level, pos.below());
		return !under.isEmpty() && under.max(Direction.Axis.Y) == 1.0 ? pos.getY() : Double.NaN;
	}

	private static boolean wall(ServerLevel level, BlockPos pos) {
		return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
	}
}
