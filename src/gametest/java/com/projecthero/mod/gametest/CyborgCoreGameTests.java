package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.cyborg.Cyborg;
import com.projecthero.mod.cyborg.CyborgAbilities;
import com.projecthero.mod.cyborg.CyborgAbilityManager;
import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.data.CyborgState;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 Cyborg: Jet Flight costs no Power Core (take-off at 0 included) and the core charges 4 a second. Mock players are
 * not ticked by the server, so the tests drive {@link Cyborg#tick} themselves; the core charges in steps every 5 ticks,
 * so the tests check the step size, not a long total.
 */
public class CyborgCoreGameTests implements FabricGameTest {

	private static ServerPlayer cyborg(GameTestHelper helper, double x, double y, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		Cyborg.grant(p);
		CyborgState n = Cyborg.state(p).copy();
		n.formChangeAt = helper.getLevel().getGameTime() - 400L;
		n.animId = CyborgState.ANIM_NONE;
		p.setAttached(ModAttachments.CYBORG_STATE, n);
		p.removeAllEffects();
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void jetFlightIsFreeAtZeroCore(GameTestHelper helper) {
		helper.assertTrue(CyborgAbilityManager.cost(CyborgAbilities.HOVER) == 0f, "Jet Flight costs nothing");
		ServerPlayer p = cyborg(helper, 3.5, 5.0, 3.5);
		Cyborg.setCore(p, 0f);
		CyborgAbilities.toggleHover(p);
		helper.assertTrue(Cyborg.state(p).hovering && p.getAbilities().flying, "takes off with an empty core");
		helper.onEachTick(() -> {
			p.tickCount++;
			Cyborg.tick(p);
		});
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(Cyborg.state(p).hovering && p.getAbilities().mayfly, "still flying after a second at (near) 0 core");
			helper.assertTrue(Cyborg.core(p) > 0f, "the core charged while flying, nothing drained it: " + Cyborg.core(p));
			CyborgAbilities.toggleHover(p);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void coreChargesFourASecond(GameTestHelper helper) {
		helper.assertTrue(CyborgConfig.CORE_REGEN == 4f, "4 Power Core a second");
		ServerPlayer p = cyborg(helper, 3.5, 2.0, 3.5);
		Cyborg.setCore(p, 0f);
		float[] last = { 0f };
		int[] steps = { 0 };
		helper.onEachTick(() -> {
			p.tickCount++;
			Cyborg.tick(p);
			float now = Cyborg.core(p);
			if (now != last[0]) {
				float step = now - last[0];
				// every 5 ticks: a quarter of the per-second rate
				helper.assertTrue(Math.abs(step - CyborgConfig.CORE_REGEN / 4f) < 1.0e-3f, "each charge step is 1, got " + step);
				steps[0]++;
				last[0] = now;
			}
		});
		helper.runAfterDelay(21, () -> {
			// 20 ticks hold 4 steps; allow one either side for where the window starts
			helper.assertTrue(steps[0] >= 3 && steps[0] <= 5, "about 4 steps (4 core) in 20 ticks, got " + steps[0]);
			helper.succeed();
		});
	}
	/** v0.18.5 (user): every Cyborg move costs 20% less (old cost x 0.8). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void movesCostTwentyPercentLess(GameTestHelper helper) {
		float[][] oldNew = { { 10f, CyborgConfig.BURST_COST }, { 5f, CyborgConfig.PUNCH_COST }, { 10f, CyborgConfig.MISSILE_COST },
				{ 3f, CyborgConfig.CANNON_QUICK_COST }, { 6f, CyborgConfig.LASER_COST_PER_SECOND }, { 5f, CyborgConfig.MEDICAL_COST_PER_SECOND } };
		for (float[] c : oldNew) {
			helper.assertTrue(Math.abs(c[1] - c[0] * 0.8f) < 1.0e-3f, "old " + c[0] + " -> " + c[0] * 0.8f + ", got " + c[1]);
		}
		ServerPlayer p = cyborg(helper, 3.5, 2.0, 3.5);
		Cyborg.setCore(p, 50f);
		CyborgAbilities.burst(p);
		helper.assertTrue(Math.abs(Cyborg.core(p) - (50f - 8f)) < 1.0e-3f, "Sonic Burst spends 8 (was 10), core " + Cyborg.core(p));
		Cyborg.setCore(p, 50f);
		CyborgAbilities.missiles(p);
		helper.assertTrue(Math.abs(Cyborg.core(p) - (50f - 8f)) < 1.0e-3f, "Missile Barrage spends 8 (was 10), core " + Cyborg.core(p));
		helper.succeed();
	}
}
