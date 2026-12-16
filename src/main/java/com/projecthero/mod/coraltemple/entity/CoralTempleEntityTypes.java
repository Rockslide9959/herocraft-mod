package com.projecthero.mod.coraltemple.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;

/** v0.18.7: the Coral Temple's mobs -- Tide Cultists, Coral Guardians, the Tide Priestess and her Water Jets. */
public final class CoralTempleEntityTypes {
	public static final EntityType<TideCultist> TIDE_CULTIST = register("tide_cultist",
			EntityType.Builder.<TideCultist>of(TideCultist::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.74f)
					.clientTrackingRange(8).build("tide_cultist"));

	public static final EntityType<CoralGuardian> CORAL_GUARDIAN = register("coral_guardian",
			EntityType.Builder.<CoralGuardian>of(CoralGuardian::new, MobCategory.MONSTER).sized(0.85f, 0.85f).eyeHeight(0.425f)
					.clientTrackingRange(8).build("coral_guardian"));

	/** Player-sized, scaled x1.25 by her SCALE attribute. */
	public static final EntityType<TidePriestess> TIDE_PRIESTESS = register("tide_priestess",
			EntityType.Builder.<TidePriestess>of(TidePriestess::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f)
					.clientTrackingRange(10).build("tide_priestess"));

	public static final EntityType<TideJet> TIDE_JET = register("tide_jet",
			EntityType.Builder.<TideJet>of(TideJet::new, MobCategory.MISC).sized(0.4f, 0.4f).clientTrackingRange(6).updateInterval(1)
					.build("tide_jet"));

	private CoralTempleEntityTypes() {
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(TIDE_CULTIST, TideCultist.createAttributes());
		FabricDefaultAttributeRegistry.register(CORAL_GUARDIAN, CoralGuardian.createAttributes());
		FabricDefaultAttributeRegistry.register(TIDE_PRIESTESS, TidePriestess.createAttributes());
	}

	/** A persistent cultist of {@code kind} at {@code pos} (feet), kept within {@code leash} of {@code home}. */
	public static TideCultist spawnCultist(ServerLevelAccessor level, TideCultist.Kind kind, BlockPos pos, float yaw, BlockPos home, int leash) {
		TideCultist c = TIDE_CULTIST.create(level.getLevel());
		if (c == null) {
			return null;
		}
		c.setKind(kind);
		place(level, c, pos, yaw, home, leash);
		return c;
	}

	/** A persistent Coral Guardian at {@code pos}, kept within {@code leash} of {@code home}. */
	public static CoralGuardian spawnGuardian(ServerLevelAccessor level, BlockPos pos, float yaw, BlockPos home, int leash) {
		CoralGuardian g = CORAL_GUARDIAN.create(level.getLevel());
		if (g == null) {
			return null;
		}
		place(level, g, pos, yaw, home, leash);
		return g;
	}

	private static void place(ServerLevelAccessor level, Mob mob, BlockPos pos, float yaw, BlockPos home, int leash) {
		mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
		mob.setPersistenceRequired();
		mob.restrictTo(home, leash);
		level.addFreshEntityWithPassengers(mob);
	}

	private static <T extends Entity> EntityType<T> register(String path, EntityType<T> type) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path)), type);
	}
}
