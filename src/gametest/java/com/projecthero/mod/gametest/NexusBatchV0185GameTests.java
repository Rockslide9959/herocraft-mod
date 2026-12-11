package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.ultron.contagion.Contagion;
import com.projecthero.mod.ultron.contagion.ContagionConfig;
import com.projecthero.mod.ultron.contagion.ContagionState;
import com.projecthero.mod.ultron.contagion.entity.ContagionEntityTypes;
import com.projecthero.mod.ultron.contagion.entity.UltronGruntEntity;
import com.projecthero.mod.ultron.contagion.entity.UltronNexusEntity;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: before it is Overridden a Nexus sends its Grunts 6 at a time (a new batch only once the last one is down);
 * once Overridden it goes back to the old one-at-a-time trickle. Old config files pick up the batch numbers (config v4).
 */
public class NexusBatchV0185GameTests implements FabricGameTest {

	@GameTest(template = EMPTY_STRUCTURE)
	public void oldConfigFilePicksUpTheBatchNumbers(GameTestHelper helper) {
		ContagionConfig fresh = new ContagionConfig();
		helper.assertTrue(fresh.minions.gruntBatchSize == 6 && fresh.minions.gruntBatchRefillAt == 0 && fresh.minions.gruntMaxAlive == 6,
				"defaults: batches of 6, a new one when all are down, cap 6");
		helper.assertTrue(ContagionConfig.SPEC.currentVersion() == 4, "config v4, got " + ContagionConfig.SPEC.currentVersion());
		// a v0.18.4 file (v3, no batch keys, a server that had lowered the cap)
		ContagionConfig old = ContagionConfig.SPEC.fromJson("{\"configVersion\":3,\"minions\":{\"gruntMaxAlive\":3,\"gruntIntervalTicks\":600,"
				+ "\"gruntHealth\":25.0}}");
		helper.assertTrue(old.minions.gruntBatchSize == 6, "an old file gets the batch size of 6, got " + old.minions.gruntBatchSize);
		helper.assertTrue(old.minions.gruntBatchRefillAt == 0, "an old file gets refill-at 0, got " + old.minions.gruntBatchRefillAt);
		helper.assertTrue(old.minions.gruntMaxAlive == 6, "an old file's cap goes up to 6 so a batch fits, got " + old.minions.gruntMaxAlive);
		helper.assertTrue(old.minions.gruntHealth == 25.0, "keys this step doesn't name are kept");
		helper.assertTrue(old.configVersion != null && old.configVersion == 4, "stamped v4");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "contagion_minion_batches", timeoutTicks = 300)
	public void nexusSpawnsSixInOneBatchBeforeTheOverride(GameTestHelper helper) {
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
		st.stage = ContagionState.Stage.ACTIVE;
		st.nextNexusAt = level.getGameTime() + 1_000_000L;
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
		Runnable cleanup = () -> {
			st.nexus.remove(nexus.getUUID());
			nexus.discard();
			Contagion.removeUnits(level);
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
		int batch = cfg.minions.gruntBatchSize;
		int[] last = { 0 };
		int[] maxStep = { 0 };
		int[] stepsSeen = { 0 };
		// every tick for the first 50: the count must jump 0 -> 6 in one tick
		for (int t = 1; t <= 50; t++) {
			helper.runAfterDelay(t, () -> {
				int n = nexus.countMinions(level, UltronGruntEntity.class);
				if (n != last[0]) {
					stepsSeen[0]++;
					maxStep[0] = Math.max(maxStep[0], n - last[0]);
				}
				last[0] = n;
			});
		}
		helper.runAfterDelay(52, () -> {
			try {
				helper.assertTrue(last[0] == batch, "a full batch of " + batch + " is out, got " + last[0]);
				helper.assertTrue(maxStep[0] == batch && stepsSeen[0] == 1, "all " + batch + " land in the same tick (biggest step "
						+ maxStep[0] + ", changes " + stepsSeen[0] + ")");
				// kill all but one: no new batch while one of the last is still up
				List<UltronGruntEntity> grunts = grunts(level, nexus);
				for (int i = 1; i < grunts.size(); i++) {
					grunts.get(i).discard();
				}
			} catch (RuntimeException e) {
				cleanup.run();
				throw e;
			}
		});
		helper.runAfterDelay(52 + 50, () -> {
			try {
				int n = nexus.countMinions(level, UltronGruntEntity.class);
				helper.assertTrue(n == 1, "no top-up while the last batch is still up, got " + n);
				grunts(level, nexus).forEach(g -> g.discard());
			} catch (RuntimeException e) {
				cleanup.run();
				throw e;
			}
		});
		helper.runAfterDelay(52 + 50 + 40, () -> {
			try {
				int n = nexus.countMinions(level, UltronGruntEntity.class);
				helper.assertTrue(n == batch, "the next batch of " + batch + " comes once the last is down, got " + n);
				// after the Override: the old trickle
				nexus.forceOverride();
				grunts(level, nexus).forEach(g -> g.discard());
				last[0] = 0;
				maxStep[0] = 0;
			} catch (RuntimeException e) {
				cleanup.run();
				throw e;
			}
		});
		for (int t = 143; t <= 200; t++) {
			helper.runAfterDelay(t, () -> {
				int n = nexus.countMinions(level, UltronGruntEntity.class);
				maxStep[0] = Math.max(maxStep[0], n - last[0]);
				last[0] = n;
			});
		}
		helper.runAfterDelay(202, () -> {
			try {
				helper.assertTrue(last[0] >= 2, "an Overridden Nexus still builds Grunts, got " + last[0]);
				helper.assertTrue(maxStep[0] == 1, "once Overridden they come one at a time, biggest step " + maxStep[0]);
			} finally {
				cleanup.run();
			}
			helper.succeed();
		});
	}

	private static List<UltronGruntEntity> grunts(ServerLevel level, UltronNexusEntity nexus) {
		return level.getEntitiesOfClass(UltronGruntEntity.class, nexus.getBoundingBox().inflate(96),
				g -> g.isAlive() && nexus.getUUID().equals(g.nexusId()));
	}
}
