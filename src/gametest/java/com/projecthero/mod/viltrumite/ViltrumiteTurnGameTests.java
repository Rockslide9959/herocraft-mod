package com.projecthero.mod.viltrumite;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "when there are a few viltrumites they can overpower you easily"): two at most on one target and one big move among them,
 * a turn never gets lost, nobody is grabbed twice in a row, and they follow at the speeds they should. The groups fight on a stone floor
 * high over their own test, where the world ticks and nothing is in the way.
 */
public class ViltrumiteTurnGameTests implements FabricGameTest {
	private static final int UP = 40, HALF = 11;

	private static Vec3 floor(GameTestHelper helper) {
		ServerLevel l = helper.getLevel();
		l.getServer().setDifficulty(Difficulty.NORMAL, true);
		BlockPos c = helper.absolutePos(new BlockPos(4, UP, 4));
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-HALF, -1, -HALF), c.offset(HALF, -1, HALF))) {
			l.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
		}
		return Vec3.atBottomCenterOf(c);
	}

	private static void clear(GameTestHelper helper, List<? extends LivingEntity> all) {
		all.forEach(LivingEntity::discard);
		BlockPos c = helper.absolutePos(new BlockPos(4, UP, 4));
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-HALF, -1, -HALF), c.offset(HALF, -1, HALF))) {
			helper.getLevel().setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
		}
	}

	private static Husk target(GameTestHelper helper, Vec3 at) {
		Husk h = EntityType.HUSK.create(helper.getLevel());
		h.moveTo(at.x, at.y, at.z, 0, 0);
		h.setNoAi(true);
		h.setInvulnerable(true);
		h.setOnGround(true);
		h.setPersistenceRequired();
		helper.getLevel().addFreshEntity(h);
		return h;
	}

	private static ViltrumiteEntity make(GameTestHelper helper, ViltrumKind k, Vec3 at) {
		ViltrumiteEntity v = k == ViltrumKind.REGULAR ? ViltrumiteMod.VILTRUMITE.create(helper.getLevel()) : ViltrumiteMod.boss(k).create(helper.getLevel());
		v.moveTo(at.x, at.y, at.z, 0, 0);
		v.setPersistenceRequired();
		return v;
	}

	/** {@code n} soldiers around {@code h}, in the world. */
	private static List<ViltrumiteEntity> squad(GameTestHelper helper, Vec3 mid, int n) {
		List<ViltrumiteEntity> all = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			ViltrumiteEntity v = make(helper, ViltrumKind.REGULAR, mid.add(Math.cos(a) * 6, 0.3, Math.sin(a) * 6));
			helper.getLevel().addFreshEntity(v);
			all.add(v);
		}
		return all;
	}

	private static boolean held(List<ViltrumiteEntity> all, LivingEntity h) {
		return all.stream().anyMatch(v -> v.grabbedForTest() == h);
	}

	private static boolean busy(ViltrumiteEntity v) {
		String a = v.actForTest();
		return !a.equals("NONE") && !a.equals("SIDESTEP") && !a.equals("STAGGER");
	}

	/** Four on one: never more than two attack, never two big moves, everybody gets a turn, and the rest keep their distance. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1100)
	public void fourSoldiersTakeTurns(GameTestHelper helper) {
		Vec3 mid = floor(helper);
		Husk h = target(helper, mid);
		List<ViltrumiteEntity> all = squad(helper, mid, 4);
		Set<Integer> had = new HashSet<>();
		int[] n = new int[6];
		double[] far = { 0 };
		helper.onEachTick(() -> {
			if (n[0]++ >= 1000 || h.isRemoved()) {
				return;
			}
			int on = 0, big = 0;
			for (ViltrumiteEntity v : all) {
				v.setTarget(h);
				v.setHealth(v.getMaxHealth());
				if (busy(v)) {
					on++;
					big += v.inBigMove() ? 1 : 0;
					had.add(v.getId());
				} else if (v.waitingForTest() && n[0] > 60) {
					n[4]++;
					far[0] += Math.sqrt(v.distanceToSqr(h));
				}
			}
			n[1] = Math.max(n[1], on);
			n[2] = Math.max(n[2], big);
			n[3] += on > 0 ? 1 : 0;
			if (!held(all, h)) {
				h.setPos(mid.x, mid.y, mid.z);
				h.setOnGround(true);
			}
		});
		helper.runAfterDelay(1005, () -> {
			clear(helper, all);
			h.discard();
			helper.assertTrue(n[1] == 2, "two attack at once at most, and two do: " + n[1]);
			helper.assertTrue(n[2] == 1, "one big move at a time, got " + n[2]);
			helper.assertTrue(had.size() == 4, "everybody gets a turn, " + had.size() + " did");
			helper.assertTrue(n[3] > 300, "it is still a fight: attacked in " + n[3] + " of 1000 ticks");
			double ring = far[0] / Math.max(1, n[4]);
			helper.assertTrue(n[4] > 500 && ring > 5 && ring < 9, "the others wait 6 to 8 blocks off, on average " + ring + " over " + n[4]);
			helper.succeed();
		});
	}

	/** Whoever holds a turn and dies, reels, leaves or turns to somebody else gives it up: the ones waiting come in. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void aTurnIsNeverLost(GameTestHelper helper) {
		Vec3 mid = floor(helper);
		Husk h = target(helper, mid), other = target(helper, mid.add(9, 0, 9));
		List<ViltrumiteEntity> all = squad(helper, mid, 6);
		List<ViltrumiteEntity> gone = new ArrayList<>(), switched = new ArrayList<>();
		int[] n = new int[2];
		String[] how = { "died", "was sent away", "went for somebody else", "was staggered" };
		helper.onEachTick(() -> {
			if (h.isRemoved()) {
				return;
			}
			for (ViltrumiteEntity v : all) {
				if (!gone.contains(v)) {
					v.setTarget(switched.contains(v) ? other : h);
					v.setHealth(v.getMaxHealth());
				}
			}
			if (!held(all, h)) {
				h.setPos(mid.x, mid.y, mid.z);
				h.setOnGround(true);
			}
			n[1]++;
			List<ViltrumiteEntity> on = all.stream().filter(v -> v.isAlive() && !v.leaving() && v.attacksForTest(h)).toList();
			if (n[0] < 4 && on.size() == 2 && n[1] > 30) {
				ViltrumiteEntity v = on.get(0);
				switch (n[0]) {
					case 0 -> {
						gone.add(v);
						v.discard();
					}
					case 1 -> {
						gone.add(v);
						v.leave();
					}
					case 2 -> switched.add(v);
					default -> v.stagger();
				}
				n[0]++;
				n[1] = 0;
			}
			helper.assertTrue(n[1] < 140, "after one " + how[Math.max(0, Math.min(3, n[0] - 1))] + " its place was still empty after 7 s: " + on.size() + " attacking");
			if (n[0] == 4 && n[1] > 30 && on.size() == 2) {
				clear(helper, all);
				h.discard();
				other.discard();
				helper.succeed();
			}
		});
	}

	/** One grab and then four seconds without, whoever tries. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void nobodyIsGrabbedTwiceInARow(GameTestHelper helper) {
		Vec3 mid = floor(helper);
		Husk h = target(helper, mid);
		ViltrumiteEntity one = make(helper, ViltrumKind.REGULAR, mid.add(1.5, 0.1, 0)), two = make(helper, ViltrumKind.ANISSA, mid.add(-1.5, 0.1, 0));
		helper.assertTrue(ViltrumiteEntity.mayGrab(h), "nobody has grabbed them yet");
		one.grabForTest(h);
		ViltrumiteEntity.noteGrab(h);
		one.endActForTest();
		helper.assertFalse(ViltrumiteEntity.mayGrab(h), "just grabbed");
		grab(two, h);
		helper.assertTrue(two.grabbedForTest() == null && !two.busyForTest(), "a second one gets no hold of them");
		helper.runAfterDelay(ViltrumiteEntity.GRAB_REST - 10, () -> helper.assertFalse(ViltrumiteEntity.mayGrab(h), "not yet, 3.5 s later"));
		helper.runAfterDelay(ViltrumiteEntity.GRAB_REST + 2, () -> {
			helper.assertTrue(ViltrumiteEntity.mayGrab(h), "after four seconds they may");
			grab(two, h);
			helper.assertTrue(two.grabbedForTest() == h, "and do");
			two.endActForTest();
			clear(helper, List.of(one, two, h));
			helper.succeed();
		});
	}

	private static void grab(ViltrumiteEntity v, LivingEntity h) {
		v.setTarget(h);
		v.startGrab(false);
		v.actT = 1;
		v.tickAct(h);
	}

	/** Closing in and chasing at what the Guidebook says, whatever the phase; and half a second behind you when you step away. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theyFollowAtTheirSpeed(GameTestHelper helper) {
		Vec3 mid = new Vec3(9000.5, 200, 7000.5); // nothing there, nothing ticks there
		for (ViltrumKind k : ViltrumKind.values()) {
			for (float health : new float[] { 1f, 0.6f, 0.3f }) {
				double close = 0, chase = 0;
				for (int i = 0; i < 12; i++) { // a named one's own move may cut one short
					close = Math.max(close, follows(helper, k, mid, 11.5, 14, health));
					chase = Math.max(chase, follows(helper, k, mid, 45, 60, health));
				}
				double boost = health < 1 && (k == ViltrumKind.CONQUEST || k == ViltrumKind.THRAGG) ? ViltrumiteEntity.FOLLOW_BOOST : 1;
				com.projecthero.mod.ProjectHeroMod.LOGGER.info("[viltrum follow] {} at {}: closes in at {} b/s, chases at {} b/s", k, health,
						Math.round(close * 200) / 10.0, Math.round(chase * 200) / 10.0);
				helper.assertTrue((health < 1 || close > k.speed * 0.42) && close < k.speed * 0.485 * boost, k + " closes in at " + close * 20 + " blocks a second");
				helper.assertTrue((health < 1 || chase > k.speed * 0.78) && chase < k.speed * 0.83 * boost, k + " chases at " + chase * 20 + " blocks a second");
			}
		}
		ViltrumiteEntity v = make(helper, ViltrumKind.REGULAR, mid.add(1.6, 0, 0));
		Husk h = EntityType.HUSK.create(helper.getLevel());
		h.setNoAi(true);
		h.setInvulnerable(true);
		h.moveTo(mid.x, mid.y, mid.z, 0, 0);
		h.setNoGravity(true);
		step(v, h, 1);
		v.endActForTest();
		h.setPos(mid.x - 3, mid.y, mid.z);
		Vec3 from = v.position();
		for (int i = 0; i < ViltrumiteEntity.REACT_TICKS; i++) {
			step(v, h, 1);
			helper.assertFalse(v.busyForTest(), "it starts nothing while it reacts");
		}
		helper.assertTrue(v.position().distanceTo(from) < 0.6, "for half a second it stays about where it is, went " + v.position().distanceTo(from));
		step(v, h, 15);
		helper.assertTrue(v.position().distanceTo(from) > 1, "then it follows");
		v.discard();
		h.discard();
		helper.succeed();
	}

	private static void step(ViltrumiteEntity v, Husk h, int n) {
		for (int i = 0; i < n; i++) {
			v.setTarget(h);
			v.setOldPosAndRot();
			v.tickCount++;
			v.tick();
		}
	}

	/** The fastest step it takes on the way to somebody {@code gap} blocks off, between moves, in its first {@code n} ticks. */
	private static double follows(GameTestHelper helper, ViltrumKind k, Vec3 mid, double gap, int n, float health) {
		ViltrumiteEntity v = make(helper, k, mid.add(gap, 0, 0));
		Husk h = EntityType.HUSK.create(helper.getLevel());
		h.setNoAi(true);
		h.setInvulnerable(true);
		h.setNoGravity(true);
		h.moveTo(mid.x, mid.y, mid.z, 0, 0);
		v.setHealth(v.getMaxHealth() * health);
		if (health < 1) {
			v.tickCount = 19;
			step(v, h, 45); // the phase change and its roar
			v.endActForTest();
			v.moveTo(mid.x + gap, mid.y, mid.z);
			v.setDeltaMovement(Vec3.ZERO);
			v.updateChase(3);
			for (int i = 0; i < 12; i++) {
				v.updateChase(3);
			}
		}
		v.dashStrikeCd = v.flybyCd = v.diveCd = v.clapCd = 1000;
		double most = 0;
		for (int i = 0; i < n; i++) {
			Vec3 at = v.position();
			step(v, h, 1);
			if (v.busyForTest()) {
				break;
			}
			most = Math.max(most, v.position().distanceTo(at));
		}
		v.discard();
		h.discard();
		return most;
	}
}
