package com.projecthero.mod.hellgate;

import com.projecthero.mod.hellgate.entity.HellDemon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7: spawns the Hell Gate's guards -- at worldgen (the builder), and Mephisto's summons. No alarm framework: the Gate's
 * people simply guard their rooms (leashed) and fight whoever comes in.
 */
public final class HellGateGuards {
	public static final String TAG = "projecthero.hellgate_guard";

	public enum Role {
		DEMON, BRUTE, DAMNED
	}

	private HellGateGuards() {
	}

	/** One guard at {@code pos} (feet), facing {@code yaw}, leashed to {@code leash} blocks (0 = free). */
	public static Mob spawn(ServerLevelAccessor level, Role role, BlockPos pos, float yaw, int leash) {
		Mob mob = switch (role) {
			case DEMON, BRUTE -> HellGateEntityTypes.DEMON.create(level.getLevel());
			case DAMNED -> HellGateEntityTypes.DAMNED.create(level.getLevel());
		};
		if (mob == null) {
			return null;
		}
		mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		if (role == Role.BRUTE && mob instanceof HellDemon d) {
			d.makeBrute();
		}
		mob.setPersistenceRequired();
		mob.addTag(TAG);
		if (leash > 0) {
			mob.restrictTo(pos, leash);
		}
		level.addFreshEntityWithPassengers(mob);
		return mob;
	}

	/** The burst of something clawing up out of the floor. */
	public static void hellRise(ServerLevel level, BlockPos spot) {
		level.sendParticles(ParticleTypes.FLAME, spot.getX() + 0.5, spot.getY() + 0.3, spot.getZ() + 0.5, 24, 0.4, 0.4, 0.4, 0.06);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, spot.getX() + 0.5, spot.getY() + 1.0, spot.getZ() + 0.5, 10, 0.3, 0.6, 0.3, 0.03);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5, 8, 0.4, 0.6, 0.4, 0.02);
		level.playSound(null, spot, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.4f, 0.5f);
	}

	/** A free standing spot (solid floor, two air, no fluid) {@code min}..{@code max} from {@code around}. */
	public static BlockPos findSpot(ServerLevel level, BlockPos around, int min, int max, RandomSource random) {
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
						&& level.getFluidState(feet).isEmpty() && level.getFluidState(feet.above()).isEmpty()) {
					return feet;
				}
			}
		}
		return null;
	}
}
