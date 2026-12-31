package com.projecthero.mod.gametest;

import java.util.List;
import java.util.function.Consumer;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hulk.data.HulkState;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.hold.Hold;
import com.projecthero.mod.incursion.hold.HoldChart;
import com.projecthero.mod.incursion.hold.HoldChart.Note;
import com.projecthero.mod.incursion.hold.HoldRules;
import com.projecthero.mod.incursion.hold.Holding;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.kryptonian.data.KryptonianState;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.shangchi.RingSky;
import com.projecthero.mod.shangchi.ShangAbilityManager;
import com.projecthero.mod.shangchi.ShangAnim;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.rings.Ring;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** v0.18.11: holding up the other Earth: who, where, how fast the days pass, every step of difficulty and every way it ends. */
public class IncursionHoldGameTests implements FabricGameTest {
	/** Runs {@code test} on the last day of an Incursion, all within one tick, and puts everything back. */
	private static void lastDay(GameTestHelper h, Consumer<IncursionState> test) {
		IncursionState st = IncursionState.get(h.getLevel().getServer());
		if (st.running()) {
			h.succeed();
			return;
		}
		int remaining = st.remaining, total = st.total;
		try {
			st.phase = IncursionState.Phase.COUNTDOWN;
			st.total = 4 * Incursion.DAY;
			st.remaining = Incursion.DAY / 2;
			st.pace = 1;
			test.accept(st);
		} finally {
			st.phase = IncursionState.Phase.NONE;
			Holding.serverTick(h.getLevel().getServer());
			st.remaining = remaining;
			st.total = total;
		}
		h.assertTrue(st.pace == 1 && Holding.count() == 0, "and nothing is left of it");
		h.succeed();
	}

	private static ServerPlayer hero(GameTestHelper h, boolean flying) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		KryptonianState s = new KryptonianState();
		s.hasPower = true;
		s.flying = flying;
		p.setAttached(ModAttachments.KRYPTONIAN_STATE, s);
		return p;
	}

	private static void up(ServerPlayer p, double y) {
		p.moveTo(p.getX(), y, p.getZ());
	}

	private static boolean thrown(ServerPlayer p) {
		for (int i = 0; i < 80; i++) {
			Holding.answer(p, 0, Hold.STRAY);
		}
		Holding.serverTick(p.server);
		return !Holding.holds(p);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "incursion_hold")
	public void whoMayHoldItUpAndWhere(GameTestHelper h) {
		lastDay(h, st -> {
			ServerPlayer p = hero(h, true);
			double half = HoldRules.halfWay(st.remaining, st.total);
			up(p, half - 2);
			h.assertFalse(Holding.begin(p), "not under half way");
			up(p, half + 2);
			h.assertTrue(HoldRules.offer(p, st.remaining, st.total) == HoldRules.Offer.YES, "from half way up");
			st.remaining = Incursion.DAY + 1;
			h.assertFalse(Holding.begin(p), "not before the last day");
			st.remaining = Incursion.DAY / 2;
			KryptonianState walks = new KryptonianState();
			walks.hasPower = true;
			p.setAttached(ModAttachments.KRYPTONIAN_STATE, walks);
			h.assertFalse(Holding.begin(p), "only in flight");
			p.removeAttached(ModAttachments.KRYPTONIAN_STATE);
			h.assertFalse(Holding.begin(p), "not without a power");

			p.setAttached(ModAttachments.HULK_STATE, new HulkState(true, true, 50, 0, 0, -100000));
			h.assertTrue(HoldRules.offer(p, st.remaining, st.total) == HoldRules.Offer.TOO_FAR, "the Hulk is told that it is too far away");
			h.assertFalse(Holding.begin(p), "and can't");
			st.remaining = HoldRules.HULK_TIME;
			h.assertTrue(Holding.begin(p), "in the last five minutes he can");
			Holding.end(p, Holding.End.LET_GO);
			p.server.getPlayerList().remove(p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void halfWayStaysUnderTheWayOver(GameTestHelper h) {
		int total = 4 * Incursion.DAY;
		double last = 1e9;
		for (int r = Incursion.DAY; r > 0; r -= 500) {
			double y = HoldRules.halfWay(r, total);
			h.assertTrue(y < last && y > 100, "it comes down with the planet: " + y);
			h.assertTrue(y < OtherEarth.top(false) - 200 && y < OtherEarth.top(true) - 200, "the option comes long before space begins, on both Earths");
			last = y;
		}
		h.assertTrue(HoldRules.highForm(SaiyanForm.SSJ3) && HoldRules.highForm(SaiyanForm.SSB) && HoldRules.highForm(SaiyanForm.ULTRA_EGO), "high forms");
		h.assertFalse(HoldRules.highForm(SaiyanForm.SSJ2) || HoldRules.highForm(SaiyanForm.KAIOKEN_20) || HoldRules.highForm(SaiyanForm.GOLDEN_GREAT_APE), "not the others");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "incursion_hold")
	public void theDaysPassSlowerNeverBackwards(GameTestHelper h) {
		lastDay(h, st -> {
			ServerPlayer a = hero(h, true), b = hero(h, true);
			double y = HoldRules.halfWay(st.remaining, st.total) + 5;
			up(a, y);
			up(b, y);
			h.assertTrue(Holding.begin(a) && st.pace == 0.5f, "one: half speed");
			h.assertTrue(Holding.begin(b) && st.pace == 0.25f, "two: a quarter");
			int from = st.remaining;
			for (int i = 0; i < 400; i++) {
				int was = st.remaining;
				st.pass();
				h.assertTrue(st.remaining <= was, "never backwards");
			}
			h.assertTrue(from - st.remaining == 100, "400 ticks take 100 off, not " + (from - st.remaining));
			h.assertTrue(Holding.pace(7) == 0.25f && Holding.pace(0) == 1, "never stopped");
			Holding.end(b, Holding.End.LET_GO);
			h.assertTrue(st.pace == 0.5f, "one lets go: half speed again");
			Holding.end(a, Holding.End.LET_GO);
			h.assertTrue(st.pace == 1, "nobody: as always");
			a.server.getPlayerList().remove(a);
			b.server.getPlayerList().remove(b);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "incursion_hold")
	public void everyWayItEnds(GameTestHelper h) {
		lastDay(h, st -> {
			ServerPlayer p = hero(h, true);
			double y = HoldRules.halfWay(st.remaining, st.total) + 5, weight = p.getAttributeValue(Attributes.GRAVITY);
			up(p, y);
			h.assertTrue(Holding.begin(p), "holds");
			h.assertTrue(p.getAttributeValue(Attributes.GRAVITY) == 0 && p.hasAttached(Holding.HOLDS), "hangs there, for everybody to see");
			h.assertFalse(BossTargets.isVictim(null, p), "nobody is sent after them");
			Holding.of(p).hurt();
			Holding.serverTick(p.server);
			h.assertTrue(Holding.holds(p), "a hit doesn't end it");
			h.assertTrue(thrown(p), "without strength they are thrown down");
			h.assertTrue(p.getAttributeValue(Attributes.GRAVITY) == weight && !p.hasAttached(Holding.HOLDS), "with their weight back");
			h.assertTrue(Boolean.TRUE.equals(p.getAttached(OtherEarth.FALLING)) && Holding.falls(p), "falls, and the landing doesn't hurt");
			h.assertTrue(Holding.rest(p) == Holding.RESTS, "three minutes of rest");
			h.assertFalse(Holding.begin(p), "not again before that");
			p.server.getPlayerList().remove(p);

			ServerPlayer q = hero(h, true);
			up(q, y);
			h.assertTrue(Holding.begin(q), "another one");
			Holding.end(q, Holding.End.LET_GO);
			h.assertTrue(Holding.rest(q) == 0 && Holding.begin(q), "let go at once: no rest");
			q.removeAttached(ModAttachments.KRYPTONIAN_STATE);
			Holding.serverTick(q.server);
			h.assertFalse(Holding.holds(q), "without the power it ends");
			q.server.getPlayerList().remove(q);

			ServerPlayer s = hero(h, true);
			up(s, y);
			h.assertTrue(Holding.begin(s), "a third");
			st.phase = IncursionState.Phase.NONE;
			Holding.serverTick(s.server);
			h.assertTrue(!Holding.holds(s) && Holding.rest(s) == 0, "the Incursion is over: so is this");
			st.phase = IncursionState.Phase.COUNTDOWN;
			up(s, y);
			h.assertTrue(Holding.begin(s), "again");
			up(s, y - 60);
			Holding.serverTick(s.server);
			h.assertFalse(Holding.holds(s), "somewhere else: it ends");
			s.server.getPlayerList().remove(s);

			ServerPlayer d = hero(h, true);
			up(d, y);
			h.assertTrue(Holding.begin(d), "a fourth");
			d.server.getPlayerList().remove(d);
			Holding.serverTick(h.getLevel().getServer());
			h.assertTrue(Holding.count() == 0 && st.pace == 1, "gone from the server: the days pass as always");
		});
	}

	/** Shang-Chi with his rings, on the ground under the open sky, looking up. */
	private static ServerPlayer rings(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		h.assertTrue(ShangChi.grant(p) && ShangChi.giveRings(p), "the rings are his");
		BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
		p.moveTo(at.getX() + .5, h.getLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()), at.getZ() + .5, 0, -60);
		p.setOnGround(true);
		return p;
	}

	private static int inTheSky(ServerPlayer p) {
		int n = 0;
		for (int i = 0; i < 10; i++) {
			Ring r = Rings.peek(p).ring(i);
			n += r.mode() == Ring.SHAPE && r.shape() == RingShape.SKY ? 1 : 0;
		}
		return n;
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "incursion_hold")
	public void theTenRingsHoldItUpFromTheGround(GameTestHelper h) {
		lastDay(h, st -> {
			ServerPlayer p = rings(h);
			p.setXRot(0);
			h.assertFalse(Holding.begin(p), "not without looking up");
			p.setXRot(-60);
			BlockPos roof = p.blockPosition().above(4);
			h.getLevel().setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
			h.assertFalse(Holding.begin(p), "not under a roof");
			h.getLevel().setBlockAndUpdate(roof, Blocks.AIR.defaultBlockState());
			p.setOnGround(false);
			h.assertFalse(Holding.begin(p), "not in the air");
			p.setOnGround(true);
			st.remaining = Incursion.DAY + 1;
			h.assertFalse(Holding.begin(p), "not before the last day");
			st.remaining = Incursion.DAY / 2;
			Rings.take(p, 1, 0).forEach(i -> Rings.shoot(p, i, 0, 40, 0, () -> p.getEyePosition().add(0, 9, 0), null));
			h.assertTrue(Rings.onArms(p) == 9 && !Holding.begin(p), "not while a ring is out");
			Rings.reset(p);

			h.assertTrue(Holding.begin(p) && st.pace == .5f, "he holds it, and the days pass half as fast");
			h.assertTrue(p.hasAttached(Holding.HOLDS) && inTheSky(p) == 10 && Rings.onArms(p) == 0, "all ten are up there: " + inTheSky(p));
			h.assertTrue(ShangChi.peek(p).anim == ShangAnim.SKY_HOLD, "with his arms up");
			for (AbilitySlot s : AbilitySlot.values()) {
				ShangAbilityManager.handle(p, s, true);
				ShangAbilityManager.handle(p, s, false);
			}
			for (int i = 0; i < 30; i++) {
				Holding.serverTick(p.server);
				ShangChi.tick(p);
			}
			h.assertTrue(Holding.holds(p) && inTheSky(p) == 10 && ShangChi.peek(p).anim == ShangAnim.SKY_HOLD, "no move of his works meanwhile");

			h.assertTrue(thrown(p), "without strength it is over");
			h.assertTrue(Holding.rest(p) == Holding.RESTS && ShangChi.peek(p).anim == ShangAnim.SKY_FALL, "he goes down on one knee and has to rest");
			h.assertTrue(inTheSky(p) == 0 && !RingSky.up(p), "nothing is left up there");
			for (int i = 0; i < 10; i++) {
				h.assertTrue(Rings.peek(p).ring(i).mode() == Ring.BACK, "ring " + i + " is on its way home");
			}
			p.server.getPlayerList().remove(p);

			ServerPlayer q = rings(h);
			h.assertTrue(Holding.begin(q), "another one");
			Rings.reset(q); // whatever took them
			Holding.serverTick(q.server);
			h.assertFalse(Holding.holds(q), "without rings up there nothing holds it");
			q.server.getPlayerList().remove(q);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theTenRingsComeHomeFromTheSky(GameTestHelper h) {
		ServerPlayer p = rings(h);
		h.assertTrue(RingSky.start(p), "up they go");
		h.onEachTick(() -> ShangChi.tick(p));
		h.runAfterDelay(40, () -> {
			h.assertTrue(inTheSky(p) == 10, "all ten stay up there");
			RingSky.end(p, false);
			h.assertTrue(Rings.onArms(p) == 0, "they don't jump home");
			h.succeedWhen(() -> {
				h.assertTrue(Rings.onArms(p) == 10 && Rings.peek(p).shapes().isEmpty(), "all ten are on his arms again: " + Rings.onArms(p));
				p.server.getPlayerList().remove(p);
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyStepIsHarder(GameTestHelper h) {
		HoldChart a = new HoldChart(42), b = new HoldChart(42);
		b.upTo(50_000);
		int end = HoldChart.LEAD + 8 * HoldChart.STEP;
		List<Note> all = a.upTo(end);
		h.assertTrue(all.subList(0, 500).equals(b.upTo(end).subList(0, 500)), "the same notes on both sides");
		int[] count = new int[8], doubles = new int[8], longs = new int[8];
		int[] free = new int[HoldChart.LANES];
		for (int i = 0; i < all.size(); i++) {
			Note n = all.get(i);
			int l = HoldChart.level(n.at());
			if (l >= 8) {
				continue;
			}
			h.assertTrue(n.index() == i && (i == 0 || n.at() >= all.get(i - 1).at()), "in order");
			h.assertTrue(n.at() > free[n.lane()], "no note while the same key is still held");
			free[n.lane()] = n.end();
			count[l]++;
			longs[l] += n.length() > 0 ? 1 : 0;
			doubles[l] += i > 0 && all.get(i - 1).at() == n.at() ? 1 : 0;
		}
		for (int l = 1; l < 8; l++) {
			h.assertTrue(count[l] > count[l - 1] * 0.98 && HoldChart.beatsPerMinute(l) > HoldChart.beatsPerMinute(l - 1), "step " + l + " is faster: " + count[l]);
			h.assertTrue(Hold.weight(l) > Hold.weight(l - 1) && Hold.gain(l) < Hold.gain(l - 1), "and heavier");
		}
		h.assertTrue(doubles[0] + doubles[1] == 0 && doubles[2] > 5, "double notes from the third step");
		h.assertTrue(longs[0] + longs[1] + longs[2] == 0 && longs[3] > 5, "long notes from the fourth");
		h.succeed();
	}

	/** Plays a whole hold; {@code skill}: how many of a hundred notes are hit. Returns the seconds it lasts. */
	private static int play(long seed, int skill) {
		Hold hold = new Hold(seed);
		HoldChart notes = new HoldChart(seed);
		java.util.Random luck = new java.util.Random(seed);
		int next = 0;
		for (int now = 0; now < 3_600_000; now += 50) {
			List<Note> all = notes.upTo(now);
			while (next < all.size() && all.get(next).at() <= now) {
				Note n = all.get(next++);
				boolean hit = luck.nextInt(100) < skill;
				hold.answer(n.index(), hit ? Hold.PERFECT : Hold.MISS, now);
				if (hit && n.length() > 0) {
					hold.answer(n.index(), Hold.KEPT, n.end());
				}
			}
			hold.tick(now);
			if (hold.strength() <= 0) {
				return now / 1000;
			}
		}
		return 3600;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void nobodyHoldsForEver(GameTestHelper h) {
		int best = play(7, 100), good = play(7, 92), poor = play(7, 55), none = play(7, 0);
		h.assertTrue(best > 8 * 60 && best < 20 * 60, "perfect play: " + best + " s");
		h.assertTrue(good > 4 * 60 && good <= best, "good play: " + good + " s");
		h.assertTrue(poor < 4 * 60 && none < 40 && none > 8, "poor play: " + poor + " s, none: " + none + " s");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void answersThatCantBeRightDontCount(GameTestHelper h) {
		Hold hold = new Hold(3);
		List<Note> all = new HoldChart(3).upTo(600_000);
		Note first = all.get(0);
		h.assertFalse(hold.answer(first.index() + 60, Hold.PERFECT, first.at()), "a note that hasn't come");
		h.assertFalse(hold.answer(-1, Hold.PERFECT, first.at()) || hold.answer(0, 99, first.at()), "nonsense");
		h.assertFalse(hold.answer(0, Hold.KEPT, first.at()), "a short note can't be kept");
		h.assertTrue(hold.answer(0, Hold.GOOD, first.at()), "the first note");
		h.assertFalse(hold.answer(0, Hold.GOOD, first.at()), "only once");
		h.assertTrue(hold.hits() == 1 && hold.misses() == 0, "one hit");
		Note second = all.get(1);
		hold.tick(second.at() + 2000);
		h.assertTrue(hold.misses() == 0, "a late answer still counts");
		hold.tick(second.at() + 9000);
		h.assertTrue(hold.misses() > 0 && !hold.answer(1, Hold.PERFECT, second.at() + 9000), "none at all is a miss");
		h.succeed();
	}
}
