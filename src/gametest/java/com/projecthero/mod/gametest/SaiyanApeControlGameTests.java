package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanApeControl;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanMoon;
import com.projecthero.mod.saiyan.ape.ApeConfig;
import com.projecthero.mod.saiyan.ape.SaiyanApe;
import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.scene.SaiyanScenes;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user, phase 3): the Great Ape's fight for control, the Power Ball, the counts toward Golden and Super Saiyan 4. Step
 * sizes, not elapsed totals (the CI ticks mock players at its own rate).
 */
public class SaiyanApeControlGameTests implements FabricGameTest {
	private static final int GROWN = ApeConfig.GROW_TICKS + 4;

	private static ServerPlayer saiyan(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(4.0, 2.0, 4.0));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setOnGround(true);
		helper.assertTrue(Saiyan.grant(p), "the Saiyan power");
		return p;
	}

	private static void put(ServerPlayer p, String key, long value) {
		SaiyanState n = Saiyan.state(p).copy();
		n.progress.put(key, value);
		p.setAttached(ModAttachments.SAIYAN_STATE, n);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApeControl", timeoutTicks = 260)
	public void theFirstApeCountsAndPutsTheApeOnTheWheel(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(!SaiyanForms.unlocked(p, SaiyanForm.GREAT_APE), "no ape on the wheel before the first moon");
		helper.assertTrue(SaiyanApeControl.blocked(p) != null, "and no Power Ball");
		helper.assertTrue(SaiyanMoon.transform(p, SaiyanForm.GREAT_APE), "the moon's change");
		helper.assertTrue(SaiyanForms.clockOf(p, SaiyanForms.APE_N) == 1L, "one Great Ape counted");
		helper.runAfterDelay(GROWN, () -> {
			SaiyanMoon.setTail(p, false); // ends it
			helper.assertTrue(!Saiyan.form(p).ape() && SaiyanForms.unlocked(p, SaiyanForm.GREAT_APE), "after the first, it's on the wheel");
			helper.assertTrue(!SaiyanForms.pick(p, SaiyanForm.GREAT_APE), "picking it never changes straight away (the minigame does)");
			SaiyanApe.INSTANCE.exit(p, true);
			helper.succeed();
		});
	}

	private static void endApe(ServerPlayer p) {
		SaiyanMoon.setTail(p, false);
		SaiyanApe.INSTANCE.exit(p, true);
	}

	/**
	 * v0.18.7 Chain Break, the win path: a steady player pulling A, D, A, D... four times a second, and waiting out every warning and
	 * red lock, breaks all three chains well inside the 12 s and keeps control.
	 */
	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApeControl", timeoutTicks = 480)
	public void pullingInTurnAndWaitingOutTheLockBreaksAllThreeChains(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(SaiyanMoon.transform(p, SaiyanForm.GREAT_APE), "the change");
		int[] side = { 0 }, pulls = { 0 };
		helper.runAfterDelay(GROWN, () -> {
			SaiyanApeControl.surgeNow(p);
			helper.assertTrue(SaiyanApeControl.surging(p) && SaiyanApeControl.chains(p) == 0 && SaiyanApeControl.strain(p) == 0f, "a surge starts with three whole chains");
		});
		for (int i = 1; i < SaiyanConfig.SURGE_TICKS; i++) {
			int at = i;
			helper.runAfterDelay(GROWN + at, () -> {
				if (at % 5 == 0 && SaiyanApeControl.surging(p) && SaiyanApeControl.lock(p) == 0) {
					SaiyanApeControl.pull(p, side[0]);
					side[0] ^= 1;
					pulls[0]++;
				}
			});
		}
		helper.runAfterDelay(GROWN + SaiyanConfig.SURGE_TICKS + 4, () -> {
			helper.assertTrue(!SaiyanApeControl.surging(p) && !SaiyanApeControl.lost(p), "all three chains broken: held on");
			helper.assertTrue(SaiyanApeControl.chains(p) == SaiyanConfig.CHAINS, "three chains: " + SaiyanApeControl.chains(p));
			int need = SaiyanConfig.CHAINS * (int) Math.ceil(100f / SaiyanConfig.CHAIN_PULL);
			helper.assertTrue(pulls[0] == need, "it took " + need + " pulls, no more: " + pulls[0]);
			endApe(p);
			helper.succeed();
		});
	}

	/** The lose path: no pulls, the 12 s run out, and the beast has the body (the old rampage); later pulls do nothing. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApeControl", timeoutTicks = 420)
	public void chainsLeftWhenTimeRunsOutLoseControl(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(SaiyanMoon.transform(p, SaiyanForm.GREAT_APE), "the change");
		helper.runAfterDelay(GROWN, () -> SaiyanApeControl.surgeNow(p));
		helper.runAfterDelay(GROWN + SaiyanConfig.SURGE_TICKS - 4, () -> helper.assertTrue(SaiyanApeControl.surging(p) && !SaiyanApeControl.lost(p),
				"still fighting just before the time is up"));
		helper.runAfterDelay(GROWN + SaiyanConfig.SURGE_TICKS + 4, () -> {
			helper.assertTrue(SaiyanApeControl.lost(p) && !SaiyanApeControl.surging(p), "time up with chains left: control lost");
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.GREAT_APE, "the ape stays (it rampages until its time is up)");
			SaiyanApeControl.pull(p, 0);
			helper.assertTrue(SaiyanApeControl.strain(p) == 0f, "pulls after it's lost do nothing");
			endApe(p);
			helper.succeed();
		});
	}

	/** Step sizes: the other arm adds CHAIN_PULL, the same arm nothing, a second press in the gap nothing, a full bar breaks a chain. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApeControl", timeoutTicks = 300)
	public void eachPullInTurnStrainsTheChainByOneStep(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(SaiyanMoon.transform(p, SaiyanForm.GREAT_APE), "the change");
		float step = SaiyanConfig.CHAIN_PULL;
		helper.runAfterDelay(GROWN, () -> {
			SaiyanApeControl.surgeNow(p);
			SaiyanApeControl.lockIn(p, 200); // no lock in the way
			SaiyanApeControl.pull(p, 0);
			helper.assertTrue(SaiyanApeControl.strain(p) == step, "the left arm: one step, " + SaiyanApeControl.strain(p));
			SaiyanApeControl.pull(p, 1);
			helper.assertTrue(SaiyanApeControl.strain(p) == step, "a second press in the same tick counts once");
		});
		helper.runAfterDelay(GROWN + 4, () -> {
			SaiyanApeControl.pull(p, 0);
			helper.assertTrue(SaiyanApeControl.strain(p) == step, "the same arm twice: nothing");
		});
		helper.runAfterDelay(GROWN + 8, () -> {
			SaiyanApeControl.pull(p, 1);
			helper.assertTrue(SaiyanApeControl.strain(p) == 2 * step, "the other arm: one more step, " + SaiyanApeControl.strain(p));
		});
		int steps = (int) Math.ceil(100f / step);
		for (int i = 2; i < steps; i++) {
			int n = i;
			helper.runAfterDelay(GROWN + 8 + 4 * (n - 1), () -> SaiyanApeControl.pull(p, n % 2));
		}
		helper.runAfterDelay(GROWN + 8 + 4 * steps, () -> {
			helper.assertTrue(SaiyanApeControl.chains(p) == 1 && SaiyanApeControl.strain(p) == 0f && SaiyanApeControl.surging(p),
					steps + " steps: the first chain shatters and the next starts slack (" + SaiyanApeControl.chains(p) + ", " + SaiyanApeControl.strain(p) + ")");
			endApe(p);
			helper.succeed();
		});
	}

	/**
	 * The red lock: a pull in the warning counts, a pull in the first LOCK_GRACE ticks of red still counts (lag), a pull after that snaps
	 * the chain back CHAIN_SNAP and keeps the lock red LOCK_EXTEND longer.
	 */
	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApeControl", timeoutTicks = 300)
	public void pullingWhileTheLockIsRedSnapsTheChainBack(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(SaiyanMoon.transform(p, SaiyanForm.GREAT_APE), "the change");
		float step = SaiyanConfig.CHAIN_PULL;
		int warn = SaiyanConfig.LOCK_WARN, grace = SaiyanConfig.LOCK_GRACE;
		helper.runAfterDelay(GROWN, () -> {
			SaiyanApeControl.surgeNow(p);
			SaiyanApeControl.lockIn(p, 200);
			SaiyanApeControl.pull(p, 0);
		});
		helper.runAfterDelay(GROWN + 4, () -> SaiyanApeControl.pull(p, 1));
		helper.runAfterDelay(GROWN + 8, () -> {
			helper.assertTrue(SaiyanApeControl.strain(p) == 2 * step, "two steps in");
			SaiyanApeControl.lockIn(p, 2);
		});
		helper.runAfterDelay(GROWN + 8 + 2 + 1, () -> {
			helper.assertTrue(SaiyanApeControl.lock(p) == 1, "the warning");
			SaiyanApeControl.pull(p, 0);
			helper.assertTrue(SaiyanApeControl.strain(p) == 3 * step, "a pull in the warning still counts");
		});
		int red = GROWN + 8 + 2 + warn;
		helper.runAfterDelay(red + grace - 1, () -> {
			helper.assertTrue(SaiyanApeControl.lock(p) == 2, "red");
			SaiyanApeControl.pull(p, 1);
			helper.assertTrue(SaiyanApeControl.strain(p) == 4 * step, "inside the lag grace it still counts");
		});
		helper.runAfterDelay(red + grace + 3, () -> {
			float before = SaiyanApeControl.strain(p);
			SaiyanApeControl.pull(p, 0);
			helper.assertTrue(Math.abs(before - SaiyanApeControl.strain(p) - SaiyanConfig.CHAIN_SNAP) < 0.01f,
					"pulling on the red lock snaps it back " + SaiyanConfig.CHAIN_SNAP + ": " + before + " -> " + SaiyanApeControl.strain(p));
			helper.assertTrue(SaiyanApeControl.chains(p) == 0, "it never undoes a broken chain");
		});
		// the red was due to end at red + LOCK_RED; the snap at red + grace + 3 keeps it red until then + LOCK_EXTEND
		helper.runAfterDelay(red + SaiyanConfig.LOCK_RED + 1, () -> helper.assertTrue(
				grace + 3 + SaiyanConfig.LOCK_EXTEND <= SaiyanConfig.LOCK_RED + 1 || SaiyanApeControl.lock(p) == 2, "the snap keeps the lock red a little longer"));
		helper.runAfterDelay(red + grace + 3 + SaiyanConfig.LOCK_EXTEND + 2, () -> {
			helper.assertTrue(SaiyanApeControl.lock(p) != 2, "then it calms");
			endApe(p);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApeControl")
	public void aLostPowerBallWaitsAndTheStageFollowsTheCounts(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanApeControl.powerBall(p, true);
		helper.assertTrue(!Cinematics.playing(p), "no Power Ball before the first full moon");
		SaiyanForms.unlock(p, SaiyanForms.APE_WHEEL, null);
		helper.assertTrue(SaiyanApeControl.blocked(p) == null, "on the wheel: it can be thrown");
		SaiyanApeControl.powerBall(p, false);
		helper.assertTrue(Saiyan.cooldownRemaining(p, SaiyanApeControl.TRY) > 0 && SaiyanApeControl.blocked(p) != null && !Cinematics.playing(p),
				"a loss: no change and a short wait");
		helper.assertTrue(SaiyanApeControl.stage(p) == 0, "from Base: a Great Ape");
		SaiyanForms.unlock(p, SaiyanForms.FULL, null);
		SaiyanForms.unlock(p, SaiyanForms.SSJ3, null);
		put(p, SaiyanForms.APE_N, SaiyanConfig.GOLDEN_APES - 1L);
		SaiyanForms.set(p, SaiyanForm.SSJ_FULL);
		helper.assertTrue(SaiyanApeControl.stage(p) == 0, "4 Great Apes: not Golden yet");
		put(p, SaiyanForms.APE_N, SaiyanConfig.GOLDEN_APES);
		helper.assertTrue(SaiyanForms.goldenReady(p) && SaiyanApeControl.stage(p) == 1, "5 Great Apes, Full Power, SSJ3, in Full Power: on to Golden");
		put(p, SaiyanForms.GOLD_N, SaiyanConfig.SSJ4_GOLDENS);
		helper.assertTrue(SaiyanApeControl.stage(p) == 2, "after 5 Golden changes: on to Super Saiyan 4");
		SaiyanForms.unlock(p, SaiyanForms.SSJ4, null);
		helper.assertTrue(SaiyanApeControl.stage(p) == 1, "with SSJ4 unlocked it stays Golden");
		SaiyanForms.set(p, SaiyanForm.BASE);
		helper.assertTrue(SaiyanApeControl.stage(p) == 0, "only from Full Power");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApeControl", timeoutTicks = 200)
	public void goldenTurnsTheApeGoldAndCountsIt(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(!SaiyanApeControl.goldNow(p), "nothing to turn gold in Base");
		helper.assertTrue(SaiyanMoon.transform(p, SaiyanForm.GREAT_APE), "the change");
		helper.assertTrue(!SaiyanApeControl.canGoldCharge(p), "the Shift+V charge only once Golden has been reached");
		helper.runAfterDelay(GROWN, () -> {
			helper.assertTrue(SaiyanApeControl.goldNow(p), "it turns");
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.GOLDEN_GREAT_APE && SaiyanApe.state(p).golden(), "a Golden Great Ape");
			helper.assertTrue(SaiyanForms.clockOf(p, SaiyanForms.GOLD_N) == 1L, "one Golden change counted");
			SaiyanMoon.setTail(p, false);
			SaiyanApe.INSTANCE.exit(p, true);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApeControl", timeoutTicks = 320)
	public void theSixthGoldenSceneCutShortStillGivesSuperSaiyan4(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(SaiyanApeControl.playScene(p, 2), "the long Power Ball scene");
		helper.assertTrue(SaiyanScenes.APE_SSJ4.id.equals(Cinematics.scene(p)), "the SSJ4 one");
		helper.runAfterDelay(SaiyanScenes.A_GROW + 4, () -> {
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.GREAT_APE, "the change happened");
			Cinematics.stop(p);
			helper.assertTrue(SaiyanForms.has(p, SaiyanForms.SSJ4) && Saiyan.form(p) == SaiyanForm.SSJ4, "cut short after the change: Super Saiyan 4 is kept");
			helper.assertTrue(SaiyanForms.clockOf(p, SaiyanForms.GOLD_N) == 1L, "and the Golden change counted");
			SaiyanApe.INSTANCE.exit(p, true);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApeControl", timeoutTicks = 100)
	public void aSceneStoppedBeforeTheChangeCostsNothing(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(SaiyanApeControl.playScene(p, 0), "the Power Ball");
		helper.runAfterDelay(20, () -> {
			Cinematics.stop(p);
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE && SaiyanForms.clockOf(p, SaiyanForms.APE_N) == 0L, "no change, nothing counted");
			helper.succeed();
		});
	}
	/** v0.18.5 (user: "make the power ball shootable"): the ball climbs as a real entity; its thrower can't hurt it, anyone else can. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApeControl", timeoutTicks = 320)
	public void shootingThePowerBallDownCallsOffTheChange(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		net.minecraft.world.entity.monster.Husk shooter = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK, new Vec3(1.5, 2.0, 1.5));
		helper.assertTrue(SaiyanApeControl.playScene(p, 0), "the Power Ball");
		helper.runAfterDelay(SaiyanScenes.A_THROW + 20, () -> {
			java.util.List<com.projecthero.mod.saiyan.ape.PowerBallEntity> balls = p.level().getEntitiesOfClass(
					com.projecthero.mod.saiyan.ape.PowerBallEntity.class, p.getBoundingBox().inflate(60), b -> p.getUUID().equals(b.ownerId())) /* its own: the batch runs side by side */;
			helper.assertTrue(balls.size() == 1, "one ball in the air: " + balls.size());
			com.projecthero.mod.saiyan.ape.PowerBallEntity ball = balls.get(0);
			helper.assertTrue(ball.getY() > p.getY() + 3, "it is climbing: " + (ball.getY() - p.getY()));
			helper.assertFalse(ball.hurt(p.damageSources().playerAttack(p), 100f), "its thrower can't hurt it");
			helper.assertTrue(ball.health() == SaiyanConfig.POWER_BALL_HP, "untouched: " + ball.health());
			helper.assertFalse(ball.hurt(p.damageSources().generic(), 100f), "nor can nobody (no attacker)");
			helper.assertTrue(ball.hurt(p.damageSources().mobAttack(shooter), 20f) && !ball.isRemoved(), "a hit wears it down");
			helper.assertTrue(ball.hurt(p.damageSources().mobAttack(shooter), SaiyanConfig.POWER_BALL_HP) && ball.isRemoved(), "shot down");
			helper.assertFalse(Cinematics.playing(p), "the cutscene is over");
			helper.assertTrue(Saiyan.cooldownRemaining(p, SaiyanApeControl.TRY) > 0, "the fizzle wait started");
		});
		helper.runAfterDelay(SaiyanScenes.A_GROW + 10, () -> {
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE && !SaiyanApe.INSTANCE.isApe(p), "no change");
			helper.assertTrue(SaiyanForms.clockOf(p, SaiyanForms.APE_N) == 0L, "nothing counted");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "saiyanApeControl", timeoutTicks = 320)
	public void theBallIsGoneOnceItBursts(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(SaiyanApeControl.playScene(p, 0), "the Power Ball");
		helper.runAfterDelay(SaiyanScenes.A_BURST - 4, () -> {
			java.util.List<com.projecthero.mod.saiyan.ape.PowerBallEntity> balls = p.level().getEntitiesOfClass(
					com.projecthero.mod.saiyan.ape.PowerBallEntity.class, p.getBoundingBox().inflate(80), b -> p.getUUID().equals(b.ownerId())) /* its own: the batch runs side by side */;
			helper.assertTrue(balls.size() == 1 && balls.get(0).getY() > p.getY() + 30, "about 40 blocks up just before the burst");
		});
		helper.runAfterDelay(SaiyanScenes.A_BURST + 4, () -> {
			helper.assertTrue(p.level().getEntitiesOfClass(com.projecthero.mod.saiyan.ape.PowerBallEntity.class, p.getBoundingBox().inflate(80), b -> p.getUUID().equals(b.ownerId())) /* its own: the batch runs side by side */.isEmpty(),
					"it burst: nothing left to shoot");
			Cinematics.stop(p);
			helper.succeed();
		});
	}
}
