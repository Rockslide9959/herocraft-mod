package com.projecthero.mod.gametest;

import java.util.HashSet;
import java.util.Set;

import com.projecthero.mod.gametest.mixin.DistanceManagerTicketsAccessor;
import com.projecthero.mod.item.ModItems;
import com.projecthero.mod.stormbreaker.Bifrost;
import com.projecthero.mod.stormbreaker.BifrostTravel;
import com.projecthero.mod.worthiness.Worthiness;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.Ticket;
import net.minecraft.util.SortedArraySet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user: "whenever we use Bifrost travel it seems to lag out servers"): a trip to an unloaded destination must not load
 * it on the main thread (that froze the whole server for 0.6-2.7 s per trip). The call returns with the destination still
 * unloaded and only a ticket asking for it; no rider is ever given a velocity across the jump (on the last tick of the rise it
 * pointed at the destination, and the rider's movement swept collisions over thousands of blocks: a 17-46 s freeze); the riders
 * still arrive on solid ground there; and when the trip is over the
 * Bifrost holds no chunk tickets any more.
 */
public class BifrostChunkLoadGameTests implements FabricGameTest {
	private static final String BATCH = "bifrost_chunks_v0185";
	/** Far enough from every test structure that nothing has loaded it. */
	private static final int FAR = 9000;

	private static boolean hasBifrostTicket(ServerLevel level, ChunkPos c) {
		SortedArraySet<Ticket<?>> set = ((DistanceManagerTicketsAccessor) level.getChunkSource().chunkMap.getDistanceManager())
				.projecthero$tickets().get(c.toLong());
		if (set == null) {
			return false;
		}
		for (Ticket<?> t : set) {
			if (t.getType() == BifrostTravel.ticketTypeForTests()) {
				return true;
			}
		}
		return false;
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 1400)
	public void unloadedDestinationLoadsOffTheMainThread(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (int x = 0; x <= 7; x++) {
			for (int z = 0; z <= 7; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(3.5, 2, 3.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		Worthiness.setScore(p, Worthiness.TEST_WORTHY_SCORE);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STORMBREAKER));
		Bifrost.resetCooldownForTests(p);

		BlockPos origin = helper.absolutePos(BlockPos.ZERO);
		int tx = origin.getX() + FAR;
		int tz = origin.getZ() + FAR;
		ChunkPos target = new ChunkPos(new BlockPos(tx, 0, tz));
		helper.assertTrue(level.getChunkSource().getChunkNow(target.x, target.z) == null,
				"the far destination should not be loaded before the trip");

		BifrostTravel.resetMaxStepForTests();
		Bifrost.Result r = Bifrost.travelTo(p, tx, 200, tz);
		helper.assertTrue(r == Bifrost.Result.OK, "a trip into unloaded land should start, got " + r);
		helper.assertTrue(level.getChunkSource().getChunkNow(target.x, target.z) == null,
				"the destination must not be loaded on the main thread during the travel call");
		helper.assertTrue(BifrostTravel.waitingForDestinationForTests(p), "the trip should wait for the destination to load");
		helper.assertTrue(hasBifrostTicket(level, target), "the destination should be asked for with a Bifrost ticket");

		Set<ChunkPos> held = new HashSet<>(BifrostTravel.heldChunksForTests(p));
		helper.onEachTick(() -> held.addAll(BifrostTravel.heldChunksForTests(p)));
		helper.succeedWhen(() -> {
			helper.assertFalse(BifrostTravel.busy(p), "still travelling");
			helper.assertTrue(Math.abs(p.getX() - (tx + 0.5)) < 1.0 && Math.abs(p.getZ() - (tz + 0.5)) < 1.0,
					"should have arrived at the far destination, is at " + p.position());
			helper.assertTrue(Bifrost.isStandable(level, p.blockPosition()), "should stand on solid ground at " + p.blockPosition());
			helper.assertFalse(p.isNoGravity(), "gravity should be back after landing");
			helper.assertTrue(BifrostTravel.maxStepForTests() <= BifrostTravel.MAX_STEP + 1e-6,
					"the beam must never push a rider across the jump in one tick (the 17-46 s freeze), biggest step " + BifrostTravel.maxStepForTests());
			helper.assertTrue(!held.isEmpty(), "the trip should have held its destination chunks");
			for (ChunkPos c : held) {
				helper.assertFalse(hasBifrostTicket(level, c), "the Bifrost ticket on " + c + " should be released when the trip ends");
			}
			helper.getLevel().getServer().getPlayerList().remove(p);
		});
	}
}
