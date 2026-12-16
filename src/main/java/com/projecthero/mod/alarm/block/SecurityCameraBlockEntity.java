package com.projecthero.mod.alarm.block;


import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The camera prop's block entity (only so the renderer can draw the head). v0.18.7: inert, the head stays still.
 */
public class SecurityCameraBlockEntity extends SensorBlockEntity {
	public static final float SWEEP = 50f;
	public static final int PERIOD = 160;
	public static final float PITCH = 25f;
	public static final int LOCK_TICKS = 20;

	public SecurityCameraBlockEntity(BlockPos pos, BlockState state) {
		super(AlarmBlocks.CAMERA_BE, pos, state);
	}

	/** Head yaw (Minecraft degrees) at {@code time} for a camera facing {@code facing} at {@code pos}. */
	public static float yaw(Direction facing, BlockPos pos, float time) {
		int phase = Math.floorMod((int) (pos.asLong() ^ (pos.asLong() >>> 21)), PERIOD);
		return facing.toYRot() + SWEEP * Mth.sin((time + phase) * Mth.TWO_PI / PERIOD);
	}

	/** The lens position. */
	public static Vec3 eye(Direction facing, BlockPos pos) {
		return Vec3.atCenterOf(pos).add(facing.getStepX() * 0.45, 0.05, facing.getStepZ() * 0.45);
	}

	public static Vec3 forward(Direction facing, BlockPos pos, float time) {
		return Vec3.directionFromRotation(PITCH, yaw(facing, pos, time));
	}

}
