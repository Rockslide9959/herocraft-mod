package com.projecthero.mod.ironman.suit.flight;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

/** v0.18.11 suit flight: the doors, trapdoors and gates a called suit opened on its way, shut again behind it. */
public final class FlightDoors {
	private record Opened(ServerLevel level, BlockPos at, Block block, BooleanSupplier through, long since, int[] clear) {
	}

	/** Left open at the longest. */
	private static final int MOST = 1200;
	/** Nobody and nothing in the doorway for this long: whoever opened it has stopped beside it. */
	private static final int CLEAR = 60;
	private static final List<Opened> OPEN = new ArrayList<>();

	private FlightDoors() {
	}

	/** Server shutdown (ServerStateReset): holds levels. */
	public static void clearSessionState() {
		OPEN.clear();
	}

	/**
	 * Something of {@code owner}'s that walks: is there a shut door, trapdoor or gate right ahead of it ({@code way}: the direction)? Then that is opened, and shut
	 * again once it is through. True when one was.
	 */
	public static boolean ahead(ServerLevel level, ServerPlayer owner, net.minecraft.world.entity.Entity who, net.minecraft.world.phys.Vec3 way) {
		if (way.horizontalDistanceSqr() < 1.0e-6) {
			return false;
		}
		net.minecraft.world.phys.Vec3 n = way.multiply(1, 0, 1).normalize().scale(0.45);
		AABB box = who.getBoundingBox().deflate(0.05, 0.1, 0.05).expandTowards(n);
		boolean any = false;
		for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
			BlockState s = level.getBlockState(p);
			if (SoftBlocks.opens(s) && !s.getCollisionShape(level, p).isEmpty() && SoftBlocks.mayOpen(level, owner, p, s)) {
				BlockPos at = p.immutable();
				open(level, at, s, () -> who.isRemoved() || who.getBoundingBox().inflate(0.35).getCenter().distanceToSqr(at.getX() + 0.5, who.getBoundingBox().getCenter().y, at.getZ() + 0.5) > 1.4 * 1.4);
				any = true;
			}
		}
		return any;
	}

	static void open(ServerLevel level, BlockPos at, BlockState s, BooleanSupplier through) {
		swing(level, at, s, true);
		OPEN.add(new Opened(level, at, s.getBlock(), through, level.getGameTime(), new int[1]));
	}

	private static void swing(ServerLevel level, BlockPos at, BlockState s, boolean open) {
		if (s.getBlock() instanceof DoorBlock d) {
			d.setOpen(null, level, s, at, open);
			return;
		}
		level.setBlock(at, s.setValue(BlockStateProperties.OPEN, open), 10);
		SoundEvent e = s.is(net.minecraft.world.level.block.Blocks.IRON_TRAPDOOR) ? open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE
				: s.getBlock() instanceof FenceGateBlock ? open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE
				: open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE;
		level.playSound(null, at, e, SoundSource.BLOCKS, 1f, 0.9f + level.random.nextFloat() * 0.1f);
	}

	/** Every server tick. */
	public static void tick() {
		if (OPEN.isEmpty()) {
			return;
		}
		OPEN.removeIf(o -> {
			if (!o.level.isLoaded(o.at)) {
				return o.level.getGameTime() - o.since > MOST;
			}
			BlockState s = o.level.getBlockState(o.at);
			if (!s.is(o.block) || !s.getValue(BlockStateProperties.OPEN)) {
				return true; // somebody shut it, or it is gone
			}
			o.clear[0] = o.level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(o.at).inflate(0.1, 1, 0.1)).isEmpty() ? o.clear[0] + 1 : 0;
			if (!o.through.getAsBoolean() && o.clear[0] < CLEAR && o.level.getGameTime() - o.since < MOST) {
				return false;
			}
			if (!o.level.getEntitiesOfClass(LivingEntity.class, new AABB(o.at).inflate(0.05, 1, 0.05)).isEmpty()) {
				return false; // not on anybody
			}
			swing(o.level, o.at, s, false);
			return true;
		});
	}
}
