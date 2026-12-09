package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;

/**
 * v0.18.2 crash sweep: every Project Hero mob survives {@code finalizeSpawn} the way {@code /summon} and spawn eggs call it (Rena
 * Rouge's fox threw a NullPointerException there: Fox#finalizeSpawn re-adds wild fox goals its registerGoals never made). The mobs are
 * only created and finalized, never added to the world.
 */
public class SpawnSafetyGameTests implements FabricGameTest {
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyModMobSurvivesFinalizeSpawn(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos at = helper.absolutePos(new BlockPos(3, 2, 3));
		List<String> failed = new ArrayList<>();
		int checked = 0;
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			var id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
			if (!id.getNamespace().equals(ProjectHeroMod.MOD_ID)) {
				continue;
			}
			Entity e = null;
			try {
				e = type.create(level);
				if (e instanceof Mob mob) {
					mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
					mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.COMMAND, null);
					checked++;
				}
			} catch (Throwable t) {
				failed.add(id.getPath() + " (" + t + ")");
			} finally {
				if (e != null) {
					e.discard();
				}
			}
		}
		helper.assertTrue(checked > 50, "only " + checked + " mod mobs checked");
		helper.assertTrue(failed.isEmpty(), "finalizeSpawn threw for: " + failed);
		helper.succeed();
	}
}
