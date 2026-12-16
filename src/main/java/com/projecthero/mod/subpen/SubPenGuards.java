package com.projecthero.mod.subpen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7: the Sub Pen's crew -- drowned sailors (in the flooded sections), salvage mercenaries and salvage gunners
 * (in the dry ones). A guard is persistent, tagged {@link #TAG} and kept near its post until it has someone to chase.
 * {@link #spawn} works on a {@code WorldGenLevel} (the structure piece) and a {@code ServerLevel} (the boss's crew call,
 * tests).
 */
public final class SubPenGuards {
	public static final String TAG = "projecthero.sub_pen_guard";

	public enum Role {
		SAILOR, MERC, GUNNER
	}

	private SubPenGuards() {
	}

	public static boolean isGuard(Mob mob) {
		return mob.getTags().contains(TAG);
	}

	private static EntityType<? extends Mob> typeOf(Role role) {
		return switch (role) {
			case SAILOR -> SubPenEntityTypes.DROWNED_SAILOR;
			case MERC -> SubPenEntityTypes.SALVAGE_MERC;
			case GUNNER -> SubPenEntityTypes.SALVAGE_GUNNER;
		};
	}

	/** A guard of {@code role} at {@code pos} (feet), facing {@code yaw}, kept within {@code leash} of its post. */
	public static Mob spawn(ServerLevelAccessor level, Role role, BlockPos pos, float yaw, int leash) {
		Mob mob = typeOf(role).create(level.getLevel());
		if (mob == null) {
			return null;
		}
		mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		mob.setPersistenceRequired();
		mob.addTag(TAG);
		if (leash > 0) {
			mob.restrictTo(pos, leash);
		}
		level.addFreshEntityWithPassengers(mob);
		return mob;
	}

	/**
	 * A free spot (sturdy floor, two blocks with no collision) between {@code min} and {@code max} blocks from
	 * {@code around}, at roughly its height. Water is allowed when {@code wet}. Null after 32 misses.
	 */
	public static BlockPos findSpot(ServerLevel level, BlockPos around, int min, int max, RandomSource random, boolean wet) {
		for (int i = 0; i < 32; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = min + random.nextDouble() * (max - min);
			int x = around.getX() + (int) Math.round(Math.cos(a) * r);
			int z = around.getZ() + (int) Math.round(Math.sin(a) * r);
			for (int dy = 2; dy >= -3; dy--) {
				BlockPos feet = new BlockPos(x, around.getY() + dy, z);
				BlockState floor = level.getBlockState(feet.below());
				if (floor.isFaceSturdy(level, feet.below(), Direction.UP)
						&& level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
						&& level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
						&& (wet || level.getFluidState(feet).isEmpty())) {
					return feet;
				}
			}
		}
		return null;
	}
}
