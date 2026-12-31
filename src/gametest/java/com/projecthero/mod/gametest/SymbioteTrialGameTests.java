package com.projecthero.mod.gametest;

import com.projecthero.mod.dampener.PowersOff;
import com.projecthero.mod.symbiote.Symbiote;
import com.projecthero.mod.symbiote.entity.SymbioteEntity;
import com.projecthero.mod.symbiote.item.SymbioteHostItems;
import com.projecthero.mod.symbiote.trial.GripEntity;
import com.projecthero.mod.symbiote.trial.ShadowSelfEntity;
import com.projecthero.mod.symbiote.trial.SymbioteTrial;
import com.projecthero.mod.symbiote.trial.TrialBodyEntity;
import com.projecthero.mod.symbiote.trial.TrialCourse;
import com.projecthero.mod.symbiote.trial.TrialState;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Symbiote's mind trial ({@link SymbioteTrial}): touching one, the three parts, every way will-power is lost, winning and
 * losing. The test server has no mind dimension, so the rules run in the test world, high up and without the place itself; the player is
 * put where each rule looks. The course's own numbers are checked against what a player can jump.
 */
public class SymbioteTrialGameTests implements FabricGameTest {
	private static int slots;

	static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.getAbilities().invulnerable = false;
		Vec3 at = helper.absoluteVec(new Vec3(3.5, 2.0, 3.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	/** In a trial, over the test's own ground. */
	private static BlockPos enter(GameTestHelper helper, ServerPlayer p, SymbioteEntity blob) {
		BlockPos origin = helper.absolutePos(new BlockPos(3, 60, 3));
		helper.assertTrue(SymbioteTrial.start(p, blob, helper.getLevel(), 500 + slots++, origin, false), "the trial starts");
		return origin;
	}

	private static SymbioteEntity blob(GameTestHelper helper, ServerPlayer p) {
		SymbioteEntity b = SymbioteEntity.spawn(helper.getLevel(), p.getX() + 1, p.getY(), p.getZ());
		helper.assertTrue(b != null, "a free Symbiote");
		return b;
	}

	private static void put(ServerPlayer p, BlockPos origin, double y, double z) {
		Vec3 at = TrialCourse.at(origin, 0, y, z);
		p.teleportTo(at.x, at.y, at.z);
		p.setDeltaMovement(Vec3.ZERO);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aRunAndAJumpClearTheWholeWay(GameTestHelper helper) {
		TrialCourse.Pad[] pads = TrialCourse.PADS;
		for (int i = 1; i < pads.length; i++) {
			TrialCourse.Pad a = pads[i - 1], b = pads[i];
			int hole = b.z0() - a.z1() - 1;
			helper.assertTrue(hole >= 0 && hole <= 2, "no hole wider than two blocks before pad " + i + ": " + hole);
			helper.assertTrue(Math.abs(b.y() - a.y()) <= 1 && (hole == 0 || b.y() == a.y()), "a step of one at most, never over a hole, pad " + i);
			helper.assertTrue(Math.min(a.x1(), b.x1()) - Math.max(a.x0(), b.x0()) >= 1, "straight across from the one before, pad " + i);
		}
		// walking alone (0.216 a tick) outruns the tide, so nobody has to sprint
		helper.assertTrue(SymbioteTrial.TIDE_SPEED < 0.2f, "the tide is slower than a walk");
		helper.assertTrue(100f / SymbioteTrial.TIDE_COST > 5 && 100f / SymbioteTrial.FALL_COST >= 10, "one mishap never ends it");
		helper.succeed();
	}

	/** All three parts, one after the other, the way a player goes through them; then the bond. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void allThreePartsWonBonds(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		SymbioteEntity b = blob(helper, p);
		Vec3 home = p.position();
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		BlockPos o = enter(helper, p, b);
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(TrialBodyEntity.class, new net.minecraft.world.phys.AABB(home, home).inflate(1.5)).size() == 1,
				"the body stays behind");
		p.setNoGravity(true);
		int[] seen = new int[6];
		helper.onEachTick(() -> {
			TrialState s = SymbioteTrial.state(p);
			if (s == null) {
				return;
			}
			seen[s.part()]++;
			if (seen[s.part()] % 5 != 0) {
				return;
			}
			switch (s.part()) {
				case TrialState.RUN -> {
					helper.assertTrue((PowersOff.why(p) & PowersOff.MIND) != 0 || seen[1] < 10, "powers rest in the mind");
					put(p, o, TrialCourse.PADS[TrialCourse.PADS.length - 1].y(), TrialCourse.GOAL_Z);
				}
				case TrialState.FACE -> {
					for (ShadowSelfEntity e : helper.getLevel().getEntitiesOfClass(ShadowSelfEntity.class, p.getBoundingBox().inflate(30))) {
						e.hurt(p.damageSources().playerAttack(p), 1f);
					}
				}
				case TrialState.HOLD -> {
					put(p, o, 0, TrialCourse.LIGHT_Z);
					for (GripEntity g : helper.getLevel().getEntitiesOfClass(GripEntity.class, p.getBoundingBox().inflate(12))) {
						g.hurt(p.damageSources().playerAttack(p), 1f);
					}
				}
				default -> {
				}
			}
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(Symbiote.hasSymbiote(p), "bonded");
			helper.assertTrue(seen[1] > 0 && seen[2] > 0 && seen[3] > 0 && seen[4] > 0 && seen[5] == 0, "through every part");
			helper.assertFalse(SymbioteTrial.inTrial(p), "and out of the trial");
			helper.assertTrue(p.position().distanceTo(home) < 2.5, "back in the body (it dropped to the floor, two blocks down)");
			helper.assertTrue(b.isRemoved(), "the Symbiote is in them");
			p.discard();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void fallingAndTheTideCostWill(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		BlockPos o = enter(helper, p, null);
		p.setNoGravity(true);
		SymbioteTrial.skipTo(p, TrialState.RUN);
		put(p, o, -TrialCourse.FALL - 3, 9.5);
		helper.runAfterDelay(4, () -> {
			TrialState s = SymbioteTrial.state(p);
			helper.assertTrue(s != null && s.part() == TrialState.RUN, "still running");
			helper.assertTrue(Math.abs(s.will() - (100 - SymbioteTrial.FALL_COST)) < 0.01, "a fall costs will: " + s.will());
			helper.assertTrue(p.getY() >= o.getY(), "and sets them back on the way");
			put(p, o, 0, TrialCourse.START_Z + 1);
			// the tide reaches the start by itself in time: stand and wait for it
			helper.succeedWhen(() -> {
				TrialState t = SymbioteTrial.state(p);
				helper.assertTrue(t != null && t.will() <= 100 - SymbioteTrial.FALL_COST - SymbioteTrial.TIDE_COST + 0.01, "the tide costs will");
				SymbioteTrial.finish(p, true);
				p.discard();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void theDarkCopyWearsDownWhoeverStandsStill(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		SymbioteEntity b = blob(helper, p);
		enter(helper, p, b);
		p.setNoGravity(true);
		SymbioteTrial.skipTo(p, TrialState.FACE);
		helper.succeedWhen(() -> {
			TrialState s = SymbioteTrial.state(p);
			helper.assertTrue(s != null && s.will() <= 100 - 2 * SymbioteTrial.SWIPE_COST, "its blows cost will");
			SymbioteTrial.finish(p, true);
			p.discard();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void outOfTheLightTheyLoseAndMayTryAgainFromThere(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		SymbioteEntity b = blob(helper, p);
		BlockPos o = enter(helper, p, b);
		p.setNoGravity(true);
		SymbioteTrial.skipTo(p, TrialState.HOLD);
		helper.onEachTick(() -> {
			if (SymbioteTrial.state(p) != null && SymbioteTrial.state(p).part() == TrialState.HOLD) {
				put(p, o, 0, TrialCourse.LIGHT_Z + TrialCourse.LIGHT_R + 2);
			}
		});
		helper.succeedWhen(() -> {
			helper.assertFalse(SymbioteTrial.inTrial(p), "the trial is over");
			helper.assertFalse(Symbiote.hasSymbiote(p), "no bond");
			helper.assertTrue(b.isAlive(), "the Symbiote is still there");
			helper.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION), "dizzy");
			int wait = SymbioteTrial.waitSeconds(p);
			helper.assertTrue(wait > 0 && wait <= 8, "a short rest: " + wait);
			SymbioteTrial.touch(p, b);
			helper.assertFalse(SymbioteTrial.inTrial(p) || Symbiote.hasSymbiote(p), "not before it is over");
			b.discard();
			p.discard();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theNextTryGoesOnFromTheLastPart(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		enter(helper, p, null);
		p.setNoGravity(true);
		SymbioteTrial.skipTo(p, TrialState.RUN);
		SymbioteTrial.skipTo(p, TrialState.FACE);
		SymbioteTrial.finish(p, false);
		enter(helper, p, null);
		helper.assertTrue(SymbioteTrial.state(p).part() == TrialState.SINK && SymbioteTrial.state(p).will() == 100f, "in again, with a full will");
		helper.succeedWhen(() -> {
			TrialState s = SymbioteTrial.state(p);
			helper.assertTrue(s != null && s.part() == TrialState.FACE, "straight to the dark copy");
			SymbioteTrial.finish(p, true);
			enter(helper, p, null);
			SymbioteTrial.finish(p, false);
			p.discard();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aSparkGivesWillAndDrivesTheTideBack(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		BlockPos o = enter(helper, p, null);
		p.setNoGravity(true);
		SymbioteTrial.skipTo(p, TrialState.RUN);
		put(p, o, -TrialCourse.FALL - 3, 9.5);
		helper.runAfterDelay(4, () -> {
			float will = SymbioteTrial.state(p).will();
			Vec3 at = TrialCourse.spark(o, 2);
			p.teleportTo(at.x, at.y - 1, at.z);
			helper.runAfterDelay(6, () -> {
				TrialState s = SymbioteTrial.state(p);
				helper.assertTrue((s.sparks() & 4) != 0 && Integer.bitCount(s.sparks()) == 1, "taken, that one only");
				helper.assertTrue(s.will() == will + SymbioteTrial.SPARK_WILL, "will back: " + will + " -> " + s.will());
				SymbioteTrial.finish(p, false);
				p.discard();
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everySparkFloatsOverGround(GameTestHelper helper) {
		for (double[] s : TrialCourse.SPARKS) {
			helper.assertTrue(TrialCourse.padAt(s[0] + 0.5, s[2]) >= 0, "a spark over a hole at " + s[2]);
		}
		helper.succeed();
	}

	/** Saved away in the mind (a log-out, a crash, a server stop): the way home is saved with them. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void aRelogForgetsTheTrialAndKeepsTheirFood(GameTestHelper helper) {
		helper.assertTrue(SymbioteTrial.RETURN.isPersistent() && !SymbioteTrial.STATE.isPersistent(), "the way home is saved, the trial is not");
		ServerPlayer p = player(helper);
		p.getFoodData().setFoodLevel(11);
		enter(helper, p, null);
		net.minecraft.nbt.CompoundTag tag = p.saveWithoutId(new net.minecraft.nbt.CompoundTag());
		SymbioteTrial.finish(p, false);
		helper.assertTrue(p.getFoodData().getFoodLevel() == 11, "their own hunger again");
		ServerPlayer back = player(helper);
		back.load(tag);
		helper.assertTrue(back.hasAttached(SymbioteTrial.RETURN) && !SymbioteTrial.inTrial(back), "back in the game, in no trial");
		helper.succeedWhen(() -> {
			helper.assertFalse(back.hasAttached(SymbioteTrial.RETURN), "settled within a second");
			helper.assertTrue(back.getFoodData().getFoodLevel() <= 11, "with their own hunger");
			back.discard();
			p.discard();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aVialIsUsedUpOnlyByWinning(GameTestHelper helper) {
		for (boolean won : new boolean[] { true, false }) {
			ServerPlayer p = player(helper);
			p.getInventory().add(new ItemStack(SymbioteHostItems.SYMBIOTE_VIAL_FILLED));
			enter(helper, p, null);
			SymbioteTrial.finish(p, won);
			helper.assertTrue(p.getInventory().countItem(SymbioteHostItems.SYMBIOTE_VIAL_FILLED) == (won ? 0 : 1), "the full vial, won " + won);
			helper.assertTrue(p.getInventory().countItem(SymbioteHostItems.SYMBIOTE_VIAL) == (won ? 1 : 0), "the empty vial, won " + won);
			helper.assertTrue(Symbiote.hasSymbiote(p) == won, "bonded, won " + won);
			p.discard();
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void withoutAVialThereIsNothingToWin(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		enter(helper, p, null);
		SymbioteTrial.finish(p, true);
		helper.assertFalse(Symbiote.hasSymbiote(p) || SymbioteTrial.inTrial(p), "thrown away the vial: nothing");
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void nothingHurtsThemInTheirMind(GameTestHelper helper) {
		ServerPlayer p = player(helper);
		enter(helper, p, null);
		float hp = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().generic(), 10f);
		helper.assertTrue(p.getHealth() == hp, "not hurt");
		SymbioteTrial.finish(p, true);
		p.discard();
		helper.succeed();
	}
}
