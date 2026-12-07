package com.projecthero.mod.gametest;

import java.util.EnumMap;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.mob.DustGrip;
import com.projecthero.mod.space.mob.DustLurkerEntity;
import com.projecthero.mod.space.mob.HollowEntity;
import com.projecthero.mod.space.mob.LostAstronautEntity;
import com.projecthero.mod.space.mob.SpaceMobSpawns;
import com.projecthero.mod.space.mob.SpaceMobs;
import com.projecthero.mod.space.worldgen.MoonMaw;
import com.projecthero.mod.space.worldgen.MoonRegions;
import com.projecthero.mod.space.worldgen.PlanetTerrain;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Moon update: the four regions, the Maw, the powder, the three quest drops and the three mobs. */
public class MoonGameTests implements FabricGameTest {
	private static final long SEED = 20261207L;
	private static final int MIN_Y = -64, TOP = 200;

	private static BlockState[] fill(PlanetTerrain moon, int x, int z) {
		BlockState[] out = new BlockState[TOP - MIN_Y];
		PlanetTerrain.Column c = moon.column(x, z);
		moon.fillColumn(x, z, c, MIN_Y, c.top(), out);
		return out;
	}

	private static boolean open(BlockState s) {
		return s == null || s.isAir() || s.is(SpaceBlocks.SHADOW_VEIL) || s.is(SpaceBlocks.MOON_MAW_MARKER);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonHasFourRegionsAllEasyToFind(GameTestHelper h) {
		PlanetTerrain moon = new PlanetTerrain(PlanetTerrain.Planet.MOON, SEED);
		Map<PlanetTerrain.Variant, Integer> count = new EnumMap<>(PlanetTerrain.Variant.class);
		int n = 0;
		for (int x = -5000; x <= 5000; x += 50) {
			for (int z = -5000; z <= 5000; z += 50) {
				count.merge(moon.variant(x, z), 1, Integer::sum);
				n++;
			}
		}
		for (PlanetTerrain.Variant v : new PlanetTerrain.Variant[] { PlanetTerrain.Variant.MOON_HIGHLANDS, PlanetTerrain.Variant.MOON_DUNES,
				PlanetTerrain.Variant.MOON_MARIA, PlanetTerrain.Variant.MOON_SHADOW }) {
			h.assertTrue(count.getOrDefault(v, 0) > n * 0.06, v + " covers a fair share of the Moon: " + count + " of " + n);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonMawIsOpenAndDarkWithAMarker(GameTestHelper h) {
		PlanetTerrain moon = new PlanetTerrain(PlanetTerrain.Planet.MOON, SEED);
		int[] m = MoonRegions.nearestMaw(moon.seed(), 0, 0);
		h.assertTrue(Math.hypot(m[0], m[1]) < 5500, "a Maw is never further than a long walk: " + m[0] + ", " + m[1]);
		h.assertTrue(moon.variant(m[0], m[1]) == PlanetTerrain.Variant.MOON_SHADOW, "it is in the Shadow Craters");
		h.assertTrue(MoonMaw.CLEAR_RADIUS >= 35, "at least 70 blocks across");
		int floor = MoonRegions.MAW_FLOOR;
		for (int dx = -40; dx <= 40; dx += 5) {
			for (int dz = -40; dz <= 40; dz += 5) {
				if (dx * dx + dz * dz > 40 * 40) {
					continue;
				}
				BlockState[] col = fill(moon, m[0] + dx, m[1] + dz);
				h.assertTrue(!open(col[floor - MIN_Y]), "a floor at " + dx + ", " + dz);
				for (int y = floor + 1; y <= floor + 48; y++) {
					h.assertTrue(open(col[y - MIN_Y]), "open above the floor at " + dx + ", " + y + ", " + dz + ": " + col[y - MIN_Y]);
				}
				h.assertTrue(col[PlanetTerrain.VEIL_Y - MIN_Y] != null && col[PlanetTerrain.VEIL_Y - MIN_Y].is(SpaceBlocks.SHADOW_VEIL), "the veil keeps the sun out");
			}
		}
		h.assertTrue(MoonRegions.mawDistance(moon.seed(), m[0] + 30, m[1]) == 30, "distance to the Maw");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonQuestItemsRegistered(GameTestHelper h) {
		for (String id : new String[] { "lurker_claw", "astronaut_log", "hollow_mask", "blue_moon_shard" }) {
			h.assertTrue(BuiltInRegistries.ITEM.containsKey(ProjectHeroMod.id(id)), id);
		}
		h.assertFalse(SpaceBlocks.MOON_POWDER.defaultBlockState().isSuffocating(h.getLevel(), h.absolutePos(net.minecraft.core.BlockPos.ZERO)), "powder never suffocates");
		h.succeed();
	}

	private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, double x, double z, boolean ai) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		for (int i = 0; i < 64; i++) {
			h.setBlock(new BlockPos(i % 8, 1, i / 8), SpaceBlocks.MOON_POWDER);
		}
		T m = type.create(h.getLevel());
		Vec3 at = h.absoluteVec(new Vec3(x, 2, z));
		m.moveTo(at.x, at.y, at.z, 0f, 0f);
		m.setNoAi(!ai);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonMobsEachHaveTheirRegion(GameTestHelper h) {
		h.assertTrue(SpaceMobSpawns.moonMob("moon", false) == SpaceMobs.LOST_ASTRONAUT, "Highlands");
		h.assertTrue(SpaceMobSpawns.moonMob("moon_dunes", false) == SpaceMobs.DUST_LURKER, "Silver Dunes");
		h.assertTrue(SpaceMobSpawns.moonMob("moon_maria", false) == SpaceMobs.LUNAR_SENTINEL, "Dark Plains");
		h.assertTrue(SpaceMobSpawns.moonMob("moon_shadow", false) == SpaceMobs.HOLLOW, "Shadow Craters");
		h.assertTrue(SpaceMobSpawns.moonMob("moon_dunes", true) == SpaceMobs.LUNAR_SENTINEL, "Sentinels guard a Lunar Base anywhere");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonAstronautTankBurstsWithoutBreakingBlocks(GameTestHelper h) {
		h.assertTrue(LostAstronautEntity.behind(Vec3.ZERO, 0f, new Vec3(0, 0, -2)) && !LostAstronautEntity.behind(Vec3.ZERO, 0f, new Vec3(0, 0, 2)), "behind");
		h.assertTrue(LostAstronautEntity.blastDamage(0) == 9f && LostAstronautEntity.blastDamage(4) == 0f, "the burst falls off");
		LostAstronautEntity a = mob(h, SpaceMobs.LOST_ASTRONAUT, 3.5, 3.5, false), b = mob(h, SpaceMobs.LOST_ASTRONAUT, 5, 3.5, false);
		Husk husk = mob(h, EntityType.HUSK, 3.5, 5, false);
		float before = husk.getHealth();
		a.rupture(5);
		h.assertTrue(a.ruptured(), "hissing first");
		a.burst(h.getLevel());
		h.assertTrue(a.isDeadOrDying() && husk.getHealth() < before, "it bursts and hurts what's near");
		h.assertTrue(b.ruptured(), "and sets off the next tank");
		for (int i = 0; i < 64; i++) {
			h.assertBlockPresent(SpaceBlocks.MOON_POWDER, new BlockPos(i % 8, 1, i / 8));
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonLurkerTrapAndItsWayOut(GameTestHelper h) {
		h.assertTrue(DustLurkerEntity.triggers(2, 0, false, true) && !DustLurkerEntity.triggers(2, 0, true, true), "sneaking gets you closer");
		h.assertTrue(!DustLurkerEntity.triggers(1, 0, false, false), "hopping over it is safe");
		DustLurkerEntity l = mob(h, SpaceMobs.DUST_LURKER, 3.5, 3.5, false);
		Husk prey = mob(h, EntityType.HUSK, 3.5, 5, false);
		prey.setOnGround(true);
		l.bury();
		h.assertTrue(l.getBbHeight() < 1, "a buried Lurker is a low mound");
		l.setTarget(prey);
		for (int i = 0; i <= DustLurkerEntity.BURST_TICKS; i++) {
			l.digTick();
		}
		h.assertTrue(l.action() == DustLurkerEntity.ACTION_GRAB && DustGrip.sinking(prey), "it bursts out and grabs: " + l.action());
		l.invulnerableTime = 0;
		l.hurt(h.getLevel().damageSources().mobAttack(prey), 1f);
		h.assertTrue(!DustGrip.sinking(prey) && l.action() == DustLurkerEntity.ACTION_STUN, "a hit frees you at once");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void moonHollowHuntsBySound(GameTestHelper h) {
		h.assertTrue(HollowEntity.stepRange(0.28, true, false) == HollowEntity.LOUD && HollowEntity.stepRange(0.2, false, false) == HollowEntity.QUIET, "steps");
		h.assertTrue(HollowEntity.stepRange(0.06, false, true) == 0 && HollowEntity.stepRange(0, false, false) == 0, "sneaking and standing still are silent");
		HollowEntity a = mob(h, SpaceMobs.HOLLOW, 2.5, 2.5, false), b = mob(h, SpaceMobs.HOLLOW, 5.5, 5.5, false);
		h.assertTrue(a.heardAt() == null, "calm");
		Vec3 at = h.absoluteVec(new Vec3(6, 2, 2));
		a.hear(at, true);
		h.assertTrue(at.equals(a.heardAt()) && at.equals(b.heardAt()), "it goes for the sound and its screech calls the others");
		h.succeed();
	}
}
