package com.projecthero.mod.gametest;

import com.projecthero.mod.crime.CrimeEvent;
import com.projecthero.mod.crime.CrimeScheduler;
import com.projecthero.mod.crime.WatchPosts;
import com.projecthero.mod.event.EventSavedData;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the Village Watch Post stops natural street crime in a village whose bell is within 64 blocks. */
public class WatchPostGameTests implements FabricGameTest {

	private static void end(ServerLevel level, CrimeEvent crime) {
		if (crime.state().active()) {
			crime.abort(level);
		}
		EventSavedData.get(level).remove(crime.id());
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "crime_watch_post")
	public void watchPostStopsNaturalCrimeWithin64Blocks(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		p.moveTo(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
		level.getServer().setDifficulty(Difficulty.NORMAL, true);

		BlockPos bellRel = new BlockPos(4, 2, 4);
		BlockPos postRel = new BlockPos(2, 2, 5);
		helper.setBlock(bellRel, Blocks.BELL);
		BlockPos bell = helper.absolutePos(bellRel);

		// a post right next to the bell: watched, no crime
		helper.setBlock(postRel, WatchPosts.WATCH_POST);
		helper.assertTrue(WatchPosts.watched(level, bell), "a post 3 blocks from the bell watches the village");
		helper.assertTrue(CrimeScheduler.tryStartNear(level, p, true) == null, "watched village -> no crime, even ignoring cooldowns");

		// post removed: crimes come back
		helper.setBlock(postRel, Blocks.AIR);
		helper.assertFalse(WatchPosts.watched(level, bell), "no post -> not watched");
		CrimeEvent crime = CrimeScheduler.tryStartNear(level, p, true);
		helper.assertTrue(crime != null, "post removed -> a crime starts");
		end(level, crime);

		// a post more than 64 blocks away (straight up, so the chunk is already loaded) does nothing
		BlockPos far = bell.above(WatchPosts.RADIUS + 6);
		helper.assertFalse(level.isOutsideBuildHeight(far), "far spot inside the build height");
		level.setBlockAndUpdate(far, WatchPosts.WATCH_POST.defaultBlockState());
		helper.assertFalse(WatchPosts.watched(level, bell), "a post 70 blocks away does not watch the village");
		CrimeEvent crime2 = CrimeScheduler.tryStartNear(level, p, true);
		helper.assertTrue(crime2 != null, "post out of range -> a crime starts");
		end(level, crime2);
		level.setBlockAndUpdate(far, Blocks.AIR.defaultBlockState());

		// and one just inside the range (60 blocks up) does
		BlockPos near = bell.above(WatchPosts.RADIUS - 4);
		level.setBlockAndUpdate(near, WatchPosts.WATCH_POST.defaultBlockState());
		helper.assertTrue(WatchPosts.watched(level, bell), "a post 60 blocks away watches the village");
		helper.assertTrue(CrimeScheduler.tryStartNear(level, p, true) == null, "post 60 blocks up -> no crime");
		level.setBlockAndUpdate(near, Blocks.AIR.defaultBlockState());

		p.discard();
		helper.succeed();
	}
}
