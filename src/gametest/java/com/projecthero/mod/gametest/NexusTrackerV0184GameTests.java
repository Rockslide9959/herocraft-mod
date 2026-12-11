package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ultron.contagion.ContagionState;
import com.projecthero.mod.ultron.contagion.NaniteCorruption;
import com.projecthero.mod.ultron.contagion.tracker.NexusTargetLock;
import com.projecthero.mod.ultron.contagion.tracker.NexusTracker;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.4 Nexus Tracker: the lock never flips between towers, moves on only when its target falls, and the server's
 * position list (ContagionState) holds Nexus in unloaded chunks without loading them.
 */
public class NexusTrackerV0184GameTests implements FabricGameTest {

	@GameTest(template = EMPTY_STRUCTURE)
	public void trackerIsRegisteredWithItsRecipe(GameTestHelper helper) {
		helper.assertTrue(NexusTracker.NEXUS_TRACKER != null, "item registered");
		helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ProjectHeroMod.id("nexus_tracker")).isPresent(), "recipe");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void targetsNearestAndKeepsItWhileWalking(GameTestHelper helper) {
		BlockPos a = new BlockPos(100, 64, 0), b = new BlockPos(-300, 64, 0), c = new BlockPos(0, 64, 500);
		List<BlockPos> list = new ArrayList<>(List.of(b, a, c));
		NexusTargetLock lock = new NexusTargetLock();
		helper.assertTrue(lock.update(list, Vec3.ZERO) == NexusTargetLock.Event.NONE, "first lock-on is silent");
		helper.assertTrue(a.equals(lock.target()), "nearest picked first");
		helper.assertTrue(lock.number(list) == 2, "number is the list place (spawn order)");
		// walk right next to b: still a
		lock.update(list, new Vec3(-290, 64, 0));
		helper.assertTrue(a.equals(lock.target()), "never flips while walking");
		// right-click cycles by distance from here (order from x -290: b, a, c)
		helper.assertTrue(c.equals(lock.cycle(list, new Vec3(-290, 64, 0))), "cycle goes to the next by distance");
		helper.assertTrue(b.equals(lock.cycle(list, new Vec3(-290, 64, 0))), "cycle wraps to the nearest");
		helper.assertTrue(c.equals(lock.resetNearest(list, new Vec3(0, 64, 400))), "Sneak = nearest from where you stand");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void switchesToNextNearestWhenTargetFalls(GameTestHelper helper) {
		BlockPos a = new BlockPos(50, 64, 0), b = new BlockPos(0, 64, 240), c = new BlockPos(-600, 64, 0);
		List<BlockPos> list = new ArrayList<>(List.of(a, b, c));
		NexusTargetLock lock = new NexusTargetLock();
		lock.update(list, Vec3.ZERO);
		helper.assertTrue(a.equals(lock.target()), "a first");
		list.remove(a);
		helper.assertTrue(lock.update(list, Vec3.ZERO) == NexusTargetLock.Event.NEXT, "fell -> NEXT");
		helper.assertTrue(b.equals(lock.target()), "next-nearest is b");
		helper.assertTrue(lock.update(list, Vec3.ZERO) == NexusTargetLock.Event.NONE, "stays put afterwards");
		list.remove(b);
		lock.update(list, Vec3.ZERO);
		helper.assertTrue(c.equals(lock.target()), "then c");
		list.remove(c);
		helper.assertTrue(lock.update(list, Vec3.ZERO) == NexusTargetLock.Event.NONE_LEFT, "none left");
		helper.assertTrue(lock.target() == null, "no target");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "nexus_tracker_state")
	public void positionsPersistForUnloadedNexusUntilTheyFall(GameTestHelper helper) {
		ContagionState st = ContagionState.get(helper.getLevel());
		BlockPos far = new BlockPos(2_000_000, 70, -2_000_000);
		UUID id = UUID.randomUUID();
		try {
			helper.assertFalse(helper.getLevel().hasChunk(far.getX() >> 4, far.getZ() >> 4), "chunk is not loaded");
			st.addNexus(id, far, helper.getLevel().getGameTime());
			long[] ps = NexusTracker.positions(st);
			boolean found = false;
			for (long l : ps) {
				found |= l == far.asLong();
			}
			helper.assertTrue(found, "an unloaded Nexus is in the tracker list");
			helper.assertFalse(helper.getLevel().hasChunk(far.getX() >> 4, far.getZ() >> 4), "listing never loads the chunk");
			// the same call onNexusDestroyed / stop makes
			NaniteCorruption.queueRevertWave(st, id);
			for (long l : NexusTracker.positions(st)) {
				helper.assertFalse(l == far.asLong(), "a fallen Nexus leaves the list");
			}
		} finally {
			st.nexus.remove(id);
		}
		helper.succeed();
	}
}
