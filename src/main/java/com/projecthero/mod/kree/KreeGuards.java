package com.projecthero.mod.kree;

import com.projecthero.mod.kree.entity.KreeSoldier;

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
 * v0.18.7: the Kree Warship's crew. {@link #spawn} works on a {@code WorldGenLevel} (worldgen saves an added mob straight into
 * the chunk) and a {@code ServerLevel}: a persistent soldier of the given role, kept near its post. No alarm framework.
 */
public final class KreeGuards {
	private KreeGuards() {
	}

	/** A soldier of {@code role} at {@code pos} (feet), facing {@code yaw}, leashed {@code leash} (0 = free). */
	public static KreeSoldier spawn(ServerLevelAccessor level, KreeSoldier.Role role, BlockPos pos, float yaw, int leash) {
		KreeSoldier mob = KreeEntityTypes.SOLDIER.create(level.getLevel());
		if (mob == null) {
			return null;
		}
		mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		mob.setRole(role);
		mob.setPersistenceRequired();
		if (leash > 0) {
			mob.restrictTo(pos, leash);
		}
		level.addFreshEntityWithPassengers(mob);
		return mob;
	}

	/** The flash of a soldier teleporting in (or out). */
	public static void beamIn(ServerLevel level, BlockPos spot) {
		level.sendParticles(ParticleTypes.END_ROD, spot.getX() + 0.5, spot.getY() + 1.0, spot.getZ() + 0.5, 24, 0.3, 0.9, 0.3, 0.05);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, spot.getX() + 0.5, spot.getY() + 0.2, spot.getZ() + 0.5, 12, 0.5, 0.1, 0.5, 0.1);
		level.playSound(null, spot, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0f, 1.4f);
	}

	/** A free standing spot (solid floor, two air) {@code min}..{@code max} from {@code around}. */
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
						&& level.getFluidState(feet).isEmpty()) {
					return feet;
				}
			}
		}
		return null;
	}
}
