package com.projecthero.mod.gametest;

import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.stand.TuskFinale;
import com.projecthero.mod.stand.data.SpinCharge;
import com.projecthero.mod.ultron.contagion.ContagionConfig;
import com.projecthero.mod.ultron.contagion.ContagionRewards;
import com.projecthero.mod.ultron.contagion.ContagionState;
import com.projecthero.mod.ultron.contagion.SokoviaFinale;
import com.projecthero.mod.ultron.contagion.entity.ContagionEntityTypes;
import com.projecthero.mod.ultron.contagion.entity.UltronOmegaEntity;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: a live server's Ultron Omega knelt forever after being beaten and the Sokovia finale never ended. The cause:
 * Tusk's Spin Charge (8 every 5 s) sets a boss's health directly and calls {@code die()} when it reaches 0; Omega's
 * {@code die()} meant "kneel", so every curse restarted the 10 s self-destruct clock. These tests pin the fix (a second
 * death while kneeling changes nothing), the finale's watchdogs, the ENDING time limit and the win command's effects.
 * Every test that touches the shared {@link ContagionState} has its own batch and puts back what it changed.
 */
public class SokoviaWatchdogV0185GameTests implements FabricGameTest {

	private static UltronOmegaEntity omega(GameTestHelper helper, BlockPos rel) {
		ServerLevel level = helper.getLevel();
		UltronOmegaEntity o = ContagionEntityTypes.ULTRON_OMEGA.create(level);
		o.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(rel)));
		o.configure(1, 1);
		level.addFreshEntity(o);
		return o;
	}

	/** The bug itself: a Spin Charge curse on a kneeling Omega used to put him back to the start of the kneel. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "sokovia_v0185_spin", timeoutTicks = 260)
	public void spinChargeNeverRestartsTheKneel(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(Difficulty.HARD, true);
		UltronOmegaEntity o = omega(helper, new BlockPos(3, 2, 3));
		o.hurt(level.damageSources().genericKill(), 1_000_000f);
		helper.assertTrue(o.isAlive() && o.inVision(), "at 0 health he kneels");
		o.advanceVision(150);
		int before = o.visionTicks();
		// Tusk's curse, for real: due now, 8 damage that a boss can't refuse (health set directly, then die() at 0)
		o.setAttached(ModAttachments.SPIN_CHARGE, new SpinCharge(UUID.randomUUID(), level.getGameTime()));
		TuskFinale.tickCharge(o);
		helper.assertTrue(o.visionTicks() == before, "the curse must not restart the kneel: " + before + " -> " + o.visionTicks());
		helper.assertTrue(o.isAlive() && o.inVision() && o.getHealth() == 1f, "still kneeling on his last point, health " + o.getHealth());
		// and any other direct die() / setHealth(0) while kneeling
		o.die(level.damageSources().generic());
		o.setHealth(0f);
		helper.assertTrue(o.visionTicks() == before && o.getHealth() == 1f && !o.isDeadOrDying(), "a second death while kneeling changes nothing");
		o.removeAttached(ModAttachments.SPIN_CHARGE);
		// the clock moves one step a tick from there, and he self-destructs
		helper.runAfterDelay(1, () -> {
			int step = o.visionTicks() - before;
			helper.assertTrue(step >= 1 && step <= 2, "the kneel clock steps forward, step " + step);
			helper.succeedWhen(() -> helper.assertTrue(!o.isAlive() && !o.killedByMindStone(), "he self-destructs and dies"));
		});
	}

	/** The real kneel-to-win path, with a finale that names him: his self-destruct ends the fight as a WIN. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "sokovia_v0185_win", timeoutTicks = 260)
	public void kneelSelfDestructWinsTheFinale(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerLevel overworld = level.getServer().overworld();
		if (level != overworld) {
			helper.succeed(); // the finale lives in the Overworld's state only
			return;
		}
		level.getServer().setDifficulty(Difficulty.HARD, true);
		ContagionState st = ContagionState.get(level);
		Snapshot snap = new Snapshot(st);
		SokoviaFinale f = fightFinale(helper);
		st.finale = f;
		st.stage = ContagionState.Stage.FINALE;
		UltronOmegaEntity o = omega(helper, new BlockPos(3, 2, 3));
		f.omega = o.getUUID();
		o.hurt(level.damageSources().genericKill(), 1_000_000f);
		helper.assertTrue(o.inVision() && f.phase == SokoviaFinale.Phase.FIGHT, "he kneels, the fight is still on");
		o.advanceVision(ContagionConfig.omega().selfDestructTicks);
		helper.succeedWhen(() -> {
			helper.assertTrue(f.outcome == SokoviaFinale.Outcome.WIN, "the self-destruct is a win, got " + f.outcome);
			helper.assertTrue(!o.isAlive(), "and he is gone");
			snap.restore(st);
		});
	}

	/**
	 * The watchdog: kneeling past the longest real kneel forces the win (and is quiet one tick before). The kneel start is
	 * faked in the past, so on a fresh test server it first waits until that is a real (non-negative) game time.
	 */
	@GameTest(template = EMPTY_STRUCTURE, batch = "sokovia_v0185_watchdog", timeoutTicks = 700)
	public void watchdogEndsAKneelThatNeverFinishes(GameTestHelper helper) {
		long wait = Math.max(0L, SokoviaFinale.visionWatchdogTicks() + 5L - helper.getLevel().getGameTime());
		helper.runAfterDelay(wait, () -> watchdogRun(helper));
	}

	private static void watchdogRun(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		if (level != level.getServer().overworld()) {
			helper.succeed();
			return;
		}
		ContagionState st = ContagionState.get(level);
		Snapshot snap = new Snapshot(st);
		try {
			SokoviaFinale f = fightFinale(helper);
			st.finale = f;
			st.stage = ContagionState.Stage.FINALE;
			UltronOmegaEntity o = omega(helper, new BlockPos(3, 2, 3));
			f.omega = o.getUUID();
			o.enterVisionForTest();
			long now = level.getGameTime();
			SokoviaFinale.tick(level, st);
			helper.assertTrue(f.visionSince == now, "the watchdog notes when he knelt");
			f.visionSince = now - SokoviaFinale.visionWatchdogTicks();
			SokoviaFinale.tick(level, st);
			helper.assertTrue(f.phase == SokoviaFinale.Phase.FIGHT && o.isAlive(), "exactly at the limit: still waiting");
			f.visionSince -= 1;
			SokoviaFinale.tick(level, st);
			helper.assertTrue(f.outcome == SokoviaFinale.Outcome.WIN && f.phase == SokoviaFinale.Phase.ENDING, "one tick past: a forced win, got " + f.outcome);
			helper.assertTrue(!o.isAlive() || o.isRemoved(), "and he goes");
			o.discard();
		} finally {
			snap.restore(st);
		}
		helper.succeed();
	}

	/** The watchdog: an Omega at 0 health while the fight still runs is a win, not a hang. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "sokovia_v0185_dead")
	public void watchdogWinsWhenOmegaIsDeadButTheFightRuns(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		if (level != level.getServer().overworld()) {
			helper.succeed();
			return;
		}
		ContagionState st = ContagionState.get(level);
		Snapshot snap = new Snapshot(st);
		try {
			SokoviaFinale f = fightFinale(helper);
			st.finale = f;
			st.stage = ContagionState.Stage.FINALE;
			UltronOmegaEntity o = omega(helper, new BlockPos(3, 2, 3));
			f.omega = o.getUUID();
			o.setHealth(0f); // not kneeling, health gone without a death
			SokoviaFinale.tick(level, st);
			helper.assertTrue(f.outcome == SokoviaFinale.Outcome.WIN, "dead Omega + running fight = win, got " + f.outcome);
			o.discard();
		} finally {
			snap.restore(st);
		}
		helper.succeed();
	}

	/** ENDING always ends: past its time limit, blocks in unloaded chunks go to the load-time cleanup and the finale is over. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "sokovia_v0185_ending")
	public void endingHandsUnloadedBlocksOverAndFinishes(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		if (level != level.getServer().overworld()) {
			helper.succeed();
			return;
		}
		ContagionState st = ContagionState.get(level);
		Snapshot snap = new Snapshot(st);
		long far = new BlockPos(1_000_000, 200, 1_000_000).asLong();
		try {
			helper.assertFalse(level.isLoaded(BlockPos.of(far)), "the far block's chunk is unloaded");
			SokoviaFinale f = fightFinale(helper);
			f.phase = SokoviaFinale.Phase.ENDING;
			f.outcome = SokoviaFinale.Outcome.WIN;
			f.placed.add(far);
			long now = level.getGameTime();
			f.phaseStart = now - SokoviaFinale.ENDING_LIMIT_TICKS + 1;
			st.finale = f;
			SokoviaFinale.tick(level, st);
			helper.assertTrue(st.finale == f && f.placed.size() == 1, "inside the limit it waits for the chunk");
			f.phaseStart -= 1;
			SokoviaFinale.tick(level, st);
			helper.assertTrue(st.finale == null, "past the limit the finale ends");
			helper.assertTrue(st.citadelLeftovers.contains(far), "and the block waits for its chunk instead");
		} finally {
			st.citadelLeftovers.rem(far);
			snap.restore(st);
		}
		helper.succeed();
	}

	/** {@code /projecthero contagion finale win} with no finale: the win's effects where it is run. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "sokovia_v0185_command")
	public void winCommandWithoutAFinaleRewardsPlayersNearby(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		if (level != level.getServer().overworld()) {
			helper.succeed();
			return;
		}
		ContagionState st = ContagionState.get(level);
		Snapshot snap = new Snapshot(st);
		try {
			st.finale = null;
			st.stage = ContagionState.Stage.ACTIVE;
			st.saturation = 40;
			ServerPlayer p = helper.makeMockServerPlayerInLevel();
			int wins = ContagionRewards.wins(p);
			int n = SokoviaFinale.winByCommand(level, st, p.position(), p);
			helper.assertTrue(n >= 1, "the player standing there is a winner, got " + n);
			helper.assertTrue(ContagionRewards.wins(p) - wins == 1, "one win recorded");
			helper.assertTrue(st.omegaBeaten && st.stage == ContagionState.Stage.DORMANT && st.saturation == 0, "the infection is wiped, he is dormant");
		} finally {
			snap.restore(st);
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- helpers

	private static SokoviaFinale fightFinale(GameTestHelper helper) {
		SokoviaFinale f = new SokoviaFinale();
		f.setSiteForTest(helper.absolutePos(new BlockPos(4, 1, 4)).below(ContagionConfig.finale().height));
		f.phase = SokoviaFinale.Phase.FIGHT;
		f.omegaSpawned = true;
		f.phaseStart = helper.getLevel().getGameTime();
		return f;
	}

	/** What these tests change in the world-wide state, put back afterwards. */
	private static final class Snapshot {
		final SokoviaFinale finale;
		final ContagionState.Stage stage;
		final double saturation;
		final int traces;
		final boolean beaten;
		final long resurgence;

		Snapshot(ContagionState st) {
			finale = st.finale;
			stage = st.stage;
			saturation = st.saturation;
			traces = st.traces;
			beaten = st.omegaBeaten;
			resurgence = st.nextResurgenceRoll;
		}

		void restore(ContagionState st) {
			st.finale = finale;
			st.stage = stage;
			st.saturation = saturation;
			st.traces = traces;
			st.omegaBeaten = beaten;
			st.nextResurgenceRoll = resurgence;
			st.setDirty();
		}
	}

}
