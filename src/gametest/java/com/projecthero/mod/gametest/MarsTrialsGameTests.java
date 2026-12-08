package com.projecthero.mod.gametest;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import com.projecthero.mod.space.mars.trials.Trials;
import com.projecthero.mod.space.mars.trials.TrialsStaff;
import com.projecthero.mod.space.mars.trials.place.TrialsDetail;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Trials of Ares. The gametest server has no datapack dimensions, so these check the place itself as the generator makes it:
 * everybody the rules put somewhere can stand there, the prison is one connected, closed set of rooms, and so is the arena.
 */
public class MarsTrialsGameTests implements FabricGameTest {
	private static boolean open(int x, int y, int z) {
		BlockState s = TrialsDetail.original(x, y, z);
		return s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
	}

	private static void canStand(GameTestHelper h, String who, Vec3 at) {
		BlockPos p = BlockPos.containing(at);
		h.assertTrue(open(p.getX(), p.getY(), p.getZ()) && open(p.getX(), p.getY() + 1, p.getZ()), who + " is stuck in a block at " + p.toShortString());
		h.assertFalse(open(p.getX(), p.getY() - 1, p.getZ()), who + " has no ground at " + p.toShortString());
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void trialsEverySpotIsFree(GameTestHelper h) {
		for (int i = 0; i < TrialsPlan.CELLS; i++) {
			canStand(h, "cell " + i, TrialsPlan.cell(i));
			h.assertTrue(TrialsPlan.inPrison(TrialsPlan.cell(i)), "cell " + i + " is in the prison");
		}
		for (int i = 0; i < 24; i++) {
			canStand(h, "balcony " + i, TrialsPlan.balcony(i));
			h.assertTrue(TrialsPlan.inBalcony(TrialsPlan.balcony(i)), "balcony " + i + " is on the balcony");
		}
		canStand(h, "the lift", new Vec3(0.5, TrialsPlan.PRISON, TrialsPlan.LIFT_Z + 0.5));
		for (Vec3 at : TrialsStaff.spots()) {
			canStand(h, "staff", at);
		}
		for (int y = TrialsPlan.PRISON; y < TrialsPlan.FLOOR + 10; y++) {
			h.assertTrue(open(4, y, TrialsPlan.LIFT_Z) && open(-4, y, TrialsPlan.LIFT_Z) && open(0, y, TrialsPlan.LIFT_Z + 4), "the shaft is open at " + y);
		}
		for (int i = 0; i <= 100; i++) {
			BlockPos p = BlockPos.containing(TrialsPlan.drag(i / 100.0));
			h.assertTrue(open(p.getX(), p.getY(), p.getZ()) && open(p.getX(), p.getY() + 1, p.getZ()), "the drag's tunnel is blocked at " + i);
		}
		h.succeed();
	}

	/** Every air block reachable from {@code from}, kept below {@code top}; fails if it gets outside {@code r}. */
	private static Set<BlockPos> flood(GameTestHelper h, BlockPos from, int low, int top, int r) {
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> todo = new ArrayDeque<>();
		seen.add(from);
		todo.add(from);
		while (!todo.isEmpty()) {
			BlockPos p = todo.poll();
			h.assertTrue(p.getX() * p.getX() + p.getZ() * p.getZ() < r * r && p.getY() >= low, "there is a hole to the outside near " + p.toShortString());
			for (Direction d : Direction.values()) {
				BlockPos q = p.relative(d);
				if (q.getY() < top && !seen.contains(q) && open(q.getX(), q.getY(), q.getZ())) {
					seen.add(q);
					todo.add(q);
				}
			}
		}
		return seen;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void trialsPrisonIsOneClosedPlace(GameTestHelper h) {
		// up to just over the cells' ceilings: the only way higher is the lift's shaft
		Set<BlockPos> rooms = flood(h, BlockPos.containing(TrialsPlan.cell(0)), TrialsPlan.PRISON, TrialsPlan.PRISON + 18, 166);
		for (int i = 1; i < TrialsPlan.CELLS; i++) {
			h.assertTrue(rooms.contains(BlockPos.containing(TrialsPlan.cell(i))), "cell " + i + " can be left");
		}
		h.assertTrue(rooms.contains(new BlockPos(0, TrialsPlan.PRISON, TrialsPlan.LIFT_Z)), "the lift can be reached");
		for (BlockPos p : rooms) {
			boolean shaft = Math.hypot(p.getX(), p.getZ() - TrialsPlan.LIFT_Z) <= TrialsPlan.LIFT_R;
			h.assertTrue(shaft || TrialsPlan.inPrison(Vec3.atBottomCenterOf(p)), "a prisoner may stand wherever they can walk, also at " + p.toShortString());
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void trialsFloorIsFlatAndWhole(GameTestHelper h) {
		for (int x = -79; x <= 79; x++) {
			for (int z = -79; z <= 79; z++) {
				if (Math.hypot(x, z) < 79 && Math.hypot(x, z - TrialsPlan.LIFT_Z) > 7) {
					h.assertTrue(!open(x, TrialsPlan.FLOOR - 1, z) && open(x, TrialsPlan.FLOOR, z) && open(x, TrialsPlan.FLOOR + 1, z), "the floor at " + x + " " + z);
				}
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void trialsLiftRises(GameTestHelper h) {
		h.assertTrue(Trials.liftY(0) == TrialsPlan.PRISON && Trials.liftY(Trials.LIFT_TICKS) == TrialsPlan.FLOOR, "from the prison to the floor");
		for (int t = 1; t <= Trials.LIFT_TICKS; t++) {
			double step = Trials.liftY(t) - Trials.liftY(t - 1);
			h.assertTrue(step >= 0 && step < 0.4, "smoothly, at " + t);
		}
		h.succeed();
	}
}
