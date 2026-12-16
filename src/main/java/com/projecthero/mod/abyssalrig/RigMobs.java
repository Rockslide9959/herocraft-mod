package com.projecthero.mod.abyssalrig;

import com.projecthero.mod.abyssalrig.entity.DoctorBenthosBoss;
import com.projecthero.mod.abyssalrig.entity.RigDiver;
import com.projecthero.mod.abyssalrig.entity.RigMutant;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * v0.18.7 Abyssal Research Rig: spawning its people (divers and specimens) and telling them apart from everyone else (the
 * rig's traps never hurt its own). Stateless.
 */
public final class RigMobs {
	public static final String TAG = "projecthero.abyssal_rig";

	private RigMobs() {
	}

	/** The rig's own: divers, specimens, Doctor Benthos and anything tagged by the rig. */
	public static boolean isRigMob(Entity e) {
		return e instanceof RigDiver || e instanceof RigMutant || e instanceof DoctorBenthosBoss || e.getTags().contains(TAG);
	}

	/** A diver standing guard at {@code pos} (feet), leashed {@code leash} blocks round it. */
	public static RigDiver diver(ServerLevelAccessor level, BlockPos pos, float yaw, RigDiver.Kind kind, int leash) {
		ServerLevel server = level.getLevel();
		RigDiver mob = RigEntityTypes.DIVER.create(server);
		if (mob == null) {
			return null;
		}
		place(level, mob, pos, yaw);
		mob.setKind(kind);
		mob.restrictTo(pos, leash);
		level.addFreshEntityWithPassengers(mob);
		return mob;
	}

	/** A specimen at {@code pos}; {@code dormant} ones float asleep in their tank until it breaks or they are hurt. */
	public static RigMutant mutant(ServerLevelAccessor level, BlockPos pos, float yaw, boolean eel, boolean dormant, int leash) {
		ServerLevel server = level.getLevel();
		RigMutant mob = RigEntityTypes.MUTANT.create(server);
		if (mob == null) {
			return null;
		}
		place(level, mob, pos, yaw);
		mob.setEel(eel);
		mob.setDormant(dormant);
		mob.restrictTo(pos, leash);
		level.addFreshEntityWithPassengers(mob);
		return mob;
	}

	private static void place(ServerLevelAccessor level, Mob mob, BlockPos pos, float yaw) {
		mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, new Zombie.ZombieGroupData(false, false));
		mob.setPersistenceRequired();
		mob.addTag(TAG);
	}
}
