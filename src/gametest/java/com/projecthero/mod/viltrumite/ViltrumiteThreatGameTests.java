package com.projecthero.mod.viltrumite;

import com.projecthero.mod.event.boss.BossThreat;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: regular Viltrumites (and every named one) run the shared threat table. They open on the strongest-powered player (a
 * power floor on the table), switch to whoever clearly out-damages the current target, and never drop a grab halfway; an unbroken
 * hold lapses after {@link BossThreat#MAX_HOLD_TICKS} so a boss chaining moves still switches. No-AI mobs and
 * {@code makeMockPlayer} players (not in the level, so nothing else finds them); everything asserts on threat values, never time.
 */
public class ViltrumiteThreatGameTests implements FabricGameTest {

	private static <T extends ViltrumiteEntity> T place(GameTestHelper helper, EntityType<T> type) {
		helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		T v = type.create(helper.getLevel());
		v.moveTo(helper.absoluteVec(new Vec3(4, 2, 4)), 0f, 0f);
		v.setNoAi(true);
		helper.getLevel().addFreshEntity(v);
		return v;
	}

	private static Player player(GameTestHelper helper, ViltrumiteEntity v, double dx) {
		Player p = helper.makeMockPlayer(GameType.SURVIVAL);
		p.moveTo(v.position().add(dx, 0, 0));
		return p;
	}

	private static boolean hit(GameTestHelper helper, ViltrumiteEntity v, Player who, float amount) {
		v.invulnerableTime = 0;
		return v.hurt(helper.getLevel().damageSources().playerAttack(who), amount);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void regularSwitchesToWhoeverOutDamagesItsTarget(GameTestHelper helper) {
		ViltrumiteEntity v = place(helper, ViltrumiteMod.VILTRUMITE);
		BossThreat t = v.threat();
		Player a = player(helper, v, 2.5);
		Player b = player(helper, v, -2.5);

		v.notice(a);
		t.rethink();
		helper.assertTrue(v.getTarget() == a, "the power floor makes it open on A, got " + v.getTarget());
		float floor = t.threatOf(a);
		helper.assertTrue(Math.abs(floor - ViltrumiteEntity.powerThreat(a)) < 0.01f, "A's threat is their power floor, got " + floor);

		t.ageForTest(BossThreat.SWITCH_LOCKOUT_TICKS);
		float aNow = t.threatOf(a);
		helper.assertTrue(hit(helper, v, b, aNow * 1.1f), "B's hit lands");
		t.rethink();
		helper.assertTrue(v.getTarget() == a, "B at 110% of A stays inside the margin (A " + t.threatOf(a) + ", B " + t.threatOf(b) + ")");

		hit(helper, v, b, aNow * 0.5f);
		t.rethink();
		helper.assertTrue(v.getTarget() == b, "B well past A takes it, got " + v.getTarget() + " (A " + t.threatOf(a) + ", B " + t.threatOf(b) + ")");

		v.notice(a); // the floor never drops B's lead: it only raises A back to the floor
		t.ageForTest(BossThreat.SWITCH_LOCKOUT_TICKS);
		t.rethink();
		helper.assertTrue(v.getTarget() == b, "refreshing A's floor alone does not pull it back");

		hit(helper, v, a, t.threatOf(b) * 1.5f);
		t.rethink();
		helper.assertTrue(v.getTarget() == a, "A out-damaging B takes it back (A " + t.threatOf(a) + ", B " + t.threatOf(b) + ")");
		v.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void regularNeverSwitchesMidGrab(GameTestHelper helper) {
		ViltrumiteEntity v = place(helper, ViltrumiteMod.VILTRUMITE);
		BossThreat t = v.threat();
		Player a = player(helper, v, 1.5);
		Player b = player(helper, v, -2.5);
		hit(helper, v, a, 10f);
		t.rethink();
		helper.assertTrue(v.getTarget() == a, "A is the target");

		v.grabForTest(a);
		t.ageForTest(BossThreat.SWITCH_LOCKOUT_TICKS);
		hit(helper, v, b, t.threatOf(a) * 3f);
		helper.assertTrue(t.threatOf(b) > t.threatOf(a) * BossThreat.SWITCH_MARGIN, "B clearly out-threatens A");
		t.rethink();
		helper.assertTrue(v.getTarget() == a && v.busyForTest() && v.grabbedForTest() == a, "the grab keeps A, got " + v.getTarget());

		v.endActForTest();
		t.rethink();
		helper.assertTrue(v.getTarget() == b, "the grab over, B takes it, got " + v.getTarget());
		v.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void bossChainingMovesStillSwitches(GameTestHelper helper) {
		ViltrumiteBossEntity boss = place(helper, ViltrumiteMod.boss(ViltrumKind.ANISSA));
		BossThreat t = boss.threat();
		Player a = player(helper, boss, 1.5);
		Player b = player(helper, boss, -2.5);
		hit(helper, boss, a, 10f);
		t.rethink();
		helper.assertTrue(boss.getTarget() == a, "A is the target");

		boss.grabForTest(a); // stands in for a boss that is always in some move
		t.ageForTest(BossThreat.SWITCH_LOCKOUT_TICKS);
		hit(helper, boss, b, t.threatOf(a) * 3f);
		t.rethink();
		helper.assertTrue(boss.getTarget() == a, "held while the move starts");
		t.ageForTest(BossThreat.MAX_HOLD_TICKS - 1);
		t.rethink();
		helper.assertTrue(boss.getTarget() == a, "still held just under the cap");
		t.ageForTest(1);
		t.rethink();
		helper.assertTrue(boss.getTarget() == b, "an unbroken hold lapses at the cap, got " + boss.getTarget());
		boss.discard();
		helper.succeed();
	}
}
