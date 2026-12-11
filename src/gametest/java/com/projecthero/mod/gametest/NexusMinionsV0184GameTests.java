package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.ultron.contagion.Contagion;
import com.projecthero.mod.ultron.contagion.ContagionConfig;
import com.projecthero.mod.ultron.contagion.ContagionState;
import com.projecthero.mod.ultron.contagion.entity.ContagionEntityTypes;
import com.projecthero.mod.ultron.contagion.entity.UltronEnforcerEntity;
import com.projecthero.mod.ultron.contagion.entity.UltronGruntEntity;
import com.projecthero.mod.ultron.contagion.entity.UltronNexusEntity;
import com.projecthero.mod.ultron.contagion.item.ContagionItems;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.4: the Nexus's own guards -- the fix for the Nanite Sample deadlock (the Override Spike needs a sample, and samples
 * used to drop only from a broken Nexus). Grunts come (v0.18.5: in one batch before the Override) up to the cap and collapse when their Nexus falls; an
 * Enforcer always drops a sample; a Grunt's drop table can give one.
 */
public class NexusMinionsV0184GameTests implements FabricGameTest {

	@GameTest(template = EMPTY_STRUCTURE)
	public void minionDefaultsMatchTheDesign(GameTestHelper helper) {
		ContagionConfig.Minions m = new ContagionConfig().minions;
		helper.assertTrue(m.gruntMaxAlive == 6 && m.gruntIntervalTicks == 600 && m.playerRange == 48.0, "6 Grunts, 30 s apart, within 48");
		helper.assertTrue(m.gruntHealth == 20.0 && m.gruntSampleChance == 0.05, "20 health, 5% sample");
		helper.assertTrue(m.enforcerMaxAlive == 1 && m.enforcerIntervalTicks == 9600 && m.enforcerHealth == 120.0 && m.enforcerSamples == 1,
				"one Enforcer every 8 min, 120 health, always a sample");
		helper.assertTrue(ContagionConfig.SPEC != null, "config spec builds with the v3 step");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void gruntDropTableCanGiveASample(GameTestHelper helper) {
		ContagionConfig.Minions cfg = ContagionConfig.minions();
		double chance = cfg.gruntSampleChance;
		RandomSource random = RandomSource.create(1844L);
		int rolls = 4000, samples = 0;
		for (int i = 0; i < rolls; i++) {
			int scrap = 0;
			for (ItemStack s : UltronGruntEntity.rollDrops(random)) {
				if (s.is(ContagionItems.NANITE_SAMPLE)) {
					samples += s.getCount();
				} else if (s.is(ContagionItems.ULTRON_SCRAP)) {
					scrap += s.getCount();
				}
			}
			helper.assertTrue(scrap >= cfg.gruntScrapMin && scrap <= cfg.gruntScrapMax, "always 1-2 scrap, got " + scrap);
		}
		double ratio = samples / (double) rolls;
		helper.assertTrue(ratio > chance * 0.6 && ratio < chance * 1.4, "about 5% samples, got " + ratio);
		try {
			cfg.gruntSampleChance = 1.0;
			boolean has = UltronGruntEntity.rollDrops(random).stream().anyMatch(s -> s.is(ContagionItems.NANITE_SAMPLE));
			helper.assertTrue(has, "at 100% a Grunt always drops a sample");
		} finally {
			cfg.gruntSampleChance = chance;
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void enforcerDeathDropsANaniteSample(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(Difficulty.HARD, true);
		Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 1, 4)));
		UltronEnforcerEntity enforcer = ContagionEntityTypes.ULTRON_ENFORCER.create(level);
		enforcer.moveTo(at.x, at.y, at.z, 0f, 0f);
		enforcer.setNoAi(true);
		level.addFreshEntity(enforcer);
		helper.assertTrue(enforcer.getScale() > 1.05f, "an Enforcer is bigger than a player");
		helper.runAfterDelay(2, () -> {
			enforcer.kill();
			helper.runAfterDelay(2, () -> {
				int samples = 0, scrap = 0;
				for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(4))) {
					if (e.getItem().is(ContagionItems.NANITE_SAMPLE)) {
						samples += e.getItem().getCount();
					} else if (e.getItem().is(ContagionItems.ULTRON_SCRAP)) {
						scrap += e.getItem().getCount();
					}
				}
				ContagionConfig.Minions cfg = ContagionConfig.minions();
				helper.assertTrue(samples == cfg.enforcerSamples, "always one Nanite Sample, got " + samples);
				helper.assertTrue(scrap >= cfg.enforcerScrapMin && scrap <= cfg.enforcerScrapMax, "2-4 scrap, got " + scrap);
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "contagion_minions", timeoutTicks = 260)
	public void nexusSpawnsGruntsUpToTheCapAndTheyFallWithIt(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(Difficulty.HARD, true);
		ContagionConfig cfg = ContagionConfig.get();
		boolean terrain = cfg.terrainCorruption;
		int gruntInterval = cfg.minions.gruntIntervalTicks;
		int enforcerInterval = cfg.minions.enforcerIntervalTicks;
		double min = cfg.minions.spawnMin, max = cfg.minions.spawnMax;
		ContagionState st = ContagionState.get(level);
		ContagionState.Stage stage = st.stage;
		long nextNexus = st.nextNexusAt;
		int traces = st.traces;
		double saturation = st.saturation;
		// the orphan guard removes Contagion units while it isn't running: run it, with no new spires due
		st.stage = ContagionState.Stage.ACTIVE;
		st.nextNexusAt = level.getGameTime() + 1_000_000L;
		Runnable restore = () -> {
			st.stage = stage;
			st.nextNexusAt = nextNexus;
			st.traces = traces;
			st.saturation = saturation;
			st.setDirty();
			cfg.terrainCorruption = terrain;
			cfg.minions.gruntIntervalTicks = gruntInterval;
			cfg.minions.enforcerIntervalTicks = enforcerInterval;
			cfg.minions.spawnMin = min;
			cfg.minions.spawnMax = max;
		};
		cfg.terrainCorruption = false;
		cfg.minions.gruntIntervalTicks = 4;
		cfg.minions.enforcerIntervalTicks = Integer.MAX_VALUE / 2;
		cfg.minions.spawnMin = 1.5;
		cfg.minions.spawnMax = 2.5;
		BlockPos at = helper.absolutePos(new BlockPos(4, 1, 4));
		UltronNexusEntity nexus = ContagionEntityTypes.ULTRON_NEXUS.create(level);
		nexus.moveTo(Vec3.atBottomCenterOf(at));
		nexus.configure(1);
		nexus.finishGrowing();
		st.addNexus(nexus.getUUID(), at, level.getGameTime());
		level.addFreshEntity(nexus);
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(nexus.getX() + 20, nexus.getY() + 30, nexus.getZ());
		p.getAbilities().flying = true;
		int cap = cfg.minions.gruntMaxAlive;
		int[] last = { 0 };
		int[] maxStep = { 0 };
		for (int t = 4; t <= 80; t += 4) {
			helper.runAfterDelay(t, () -> {
				int n = nexus.countMinions(level, UltronGruntEntity.class);
				maxStep[0] = Math.max(maxStep[0], n - last[0]);
				last[0] = n;
			});
		}
		helper.runAfterDelay(84, () -> {
			try {
				List<UltronGruntEntity> grunts = level.getEntitiesOfClass(UltronGruntEntity.class, nexus.getBoundingBox().inflate(96),
						g -> g.isAlive() && nexus.getUUID().equals(g.nexusId()));
				helper.assertTrue(grunts.size() == cap, "Grunts fill up to the cap of " + cap + ", got " + grunts.size());
				helper.assertTrue(maxStep[0] == cap, "v0.18.5: before the Override the Grunts land as one batch, biggest step " + maxStep[0]);
				for (UltronGruntEntity g : grunts) {
					helper.assertTrue(g.getTags().contains(Contagion.UNIT_TAG), "every Grunt carries the Contagion tag");
				}
				// a capture pauses the spawns: free two slots, start the Override, nothing new comes
				grunts.get(0).discard();
				grunts.get(1).discard();
				helper.assertTrue(nexus.startCapture(p), "the spike starts the capture");
			} catch (RuntimeException e) {
				st.nexus.remove(nexus.getUUID());
				nexus.discard();
				restore.run();
				throw e;
			}
		});
		helper.runAfterDelay(84 + 30, () -> {
			try {
				int during = nexus.countMinions(level, UltronGruntEntity.class);
				helper.assertTrue(during == cap - 2, "no Grunts while it is being Overridden, got " + during);
				nexus.abandonCaptureForTest(); // the capture is abandoned: the shield is red again
				// v0.18.5: a red-shield Nexus sends a new batch only once the last one is down
				level.getEntitiesOfClass(UltronGruntEntity.class, nexus.getBoundingBox().inflate(96), g -> nexus.getUUID().equals(g.nexusId()))
						.forEach(g -> g.discard());
			} catch (RuntimeException e) {
				st.nexus.remove(nexus.getUUID());
				nexus.discard();
				restore.run();
				throw e;
			}
		});
		helper.runAfterDelay(84 + 75, () -> {
			try {
				int after = nexus.countMinions(level, UltronGruntEntity.class);
				helper.assertTrue(after == cap, "spawning resumes once the shield is red again, got " + after);
				// the Nexus falls the real way: Overridden, then broken (its death runs Contagion.onNexusDestroyed)
				nexus.forceOverride();
				nexus.invulnerableTime = 0;
				nexus.kill();
				st.traces = traces;
				st.saturation = saturation;
				st.nexus.remove(nexus.getUUID());
			} catch (RuntimeException e) {
				st.nexus.remove(nexus.getUUID());
				nexus.discard();
				restore.run();
				throw e;
			}
		});
		helper.runAfterDelay(84 + 75 + 5, () -> {
			try {
				List<UltronGruntEntity> left = level.getEntitiesOfClass(UltronGruntEntity.class, new AABB(at).inflate(128),
						g -> g.isAlive() && !g.isDeadOrDying());
				helper.assertTrue(left.isEmpty(), "the Grunts collapse when their Nexus falls, " + left.size() + " left"
						+ (left.isEmpty() ? "" : " (first at " + left.get(0).blockPosition() + ")"));
			} finally {
				Contagion.removeUnits(level);
				restore.run();
			}
			helper.succeed();
		});
	}
}
