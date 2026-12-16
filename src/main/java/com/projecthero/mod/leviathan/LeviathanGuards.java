package com.projecthero.mod.leviathan;

import com.projecthero.mod.leviathan.entity.DrownedCultist;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7: Leviathan's Graveyard's guards -- drowned cultists (three kinds) and the deep's own guardians. A guard is
 * persistent, tagged {@link #TAG} and kept near its post. {@link #spawn} works on a {@code WorldGenLevel} and a
 * {@code ServerLevel} (worldgen saves an added mob straight into the chunk). No alarm: the graveyard has none.
 */
public final class LeviathanGuards {
	public static final String TAG = "projecthero.leviathan_guard";

	public enum Role {
		/** A kelp-robed cultist with a trident. */
		CULTIST,
		/** A bone-masked cultist (heavier). */
		BONEMASK,
		/** A coral-crowned tide priest (heals the others, throws tridents' worth of hurt). */
		PRIEST,
		/** A vanilla guardian: the sea creatures that nest in the bones. */
		GUARDIAN
	}

	private LeviathanGuards() {
	}

	public static boolean isGuard(Mob mob) {
		return mob.getTags().contains(TAG);
	}

	private static EntityType<? extends Mob> typeOf(Role role) {
		return role == Role.GUARDIAN ? EntityType.GUARDIAN : LeviathanEntityTypes.CULTIST;
	}

	/** A guard of {@code role} at {@code pos} (feet), facing {@code yaw}, leashed {@code leash} (0 = free). */
	public static Mob spawn(ServerLevelAccessor level, Role role, BlockPos pos, float yaw, int leash) {
		Mob mob = typeOf(role).create(level.getLevel());
		if (mob == null) {
			return null;
		}
		mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		if (mob instanceof DrownedCultist c) {
			c.setKind(switch (role) {
				case BONEMASK -> DrownedCultist.Kind.BONEMASK;
				case PRIEST -> DrownedCultist.Kind.PRIEST;
				default -> DrownedCultist.Kind.CULTIST;
			});
		}
		mob.setPersistenceRequired();
		mob.addTag(TAG);
		if (leash > 0) {
			mob.restrictTo(pos, leash);
		}
		level.addFreshEntityWithPassengers(mob);
		return mob;
	}

	/** The swirl of something rising out of the heart pool or the silt. */
	public static void rise(ServerLevel level, BlockPos spot) {
		level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, spot.getX() + 0.5, spot.getY() + 0.3, spot.getZ() + 0.5, 30, 0.4, 0.6, 0.4, 0.1);
		level.sendParticles(ParticleTypes.GLOW, spot.getX() + 0.5, spot.getY() + 1.0, spot.getZ() + 0.5, 8, 0.3, 0.5, 0.3, 0.03);
		level.playSound(null, spot, SoundEvents.DROWNED_AMBIENT_WATER, SoundSource.HOSTILE, 1.5f, 0.6f);
	}

	/** A free spot (solid floor, two blocks it can stand in: air or water) {@code min}..{@code max} from {@code around}. */
	public static BlockPos findSpot(ServerLevel level, BlockPos around, int min, int max, RandomSource random) {
		for (int i = 0; i < 40; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = min + random.nextDouble() * (max - min);
			int x = around.getX() + (int) Math.round(Math.cos(a) * r);
			int z = around.getZ() + (int) Math.round(Math.sin(a) * r);
			for (int dy = 3; dy >= -3; dy--) {
				BlockPos feet = new BlockPos(x, around.getY() + dy, z);
				BlockState floor = level.getBlockState(feet.below());
				if (floor.isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
						&& level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
						&& level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) {
					return feet;
				}
			}
		}
		return null;
	}
}
