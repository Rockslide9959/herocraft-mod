package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tapH;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManChunkTickets;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** v0.18.11 (user: "make the mark 6 to 9 come from any distance too please"): the older sentry suits by the same call as the Sentry Age ones. */
public class IronManFarCallGameTests implements FabricGameTest {
	/** Parked {@code far} blocks off in land that then unloads; one tap brings it, whole, and there is only ever one. */
	private static void fromUnloadedLand(GameTestHelper h, String suit, int far) {
		ServerPlayer p = suited(h, suit);
		ServerLevel level = h.getLevel();
		IronManSentryEntity s = park(h, p);
		IronManSentinelGameTests.openAbove(level, p.blockPosition());
		BlockPos at = p.blockPosition().offset(0, 0, far);
		IronManChunkTickets.hold(level, at);
		level.getChunk(at);
		level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
		s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		s.recordPosition(level);
		ChunkPos cp = new ChunkPos(at);
		h.startSequence()
				.thenWaitUntil(() -> h.assertTrue(level.getChunkSource().getChunkNow(cp.x, cp.z) == null && s.isRemoved(), "its land unloads"))
				.thenExecute(() -> {
					h.assertTrue(IronManSuitCall.hasSomethingForH(p), "H is the call");
					var list = IronManSuitCall.hOptions(p);
					h.assertTrue(list.size() == 1 && list.get(0).suitId().equals(suit) && Math.abs(list.get(0).distance() - far) < 3, "listed with its distance");
					tapH(p, false);
					h.assertTrue(EraThreeCall.onItsWay(p), "on its way");
					tapH(p, false);
				})
				.thenWaitUntil(() -> h.assertTrue(IronManArmor.wearingFullSuit(p, suit) && !IronManSuitUpManager.inTransition(p), "it is on"))
				.thenWaitUntil(() -> h.assertTrue(StarkSentryRegistry.get(level.getServer()).ownedBy(p.getUUID()).isEmpty(), "and none is left behind"))
				.thenExecute(() -> leave(h, p))
				.thenSucceed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void theMark6FromUnloadedLand(GameTestHelper h) {
		fromUnloadedLand(h, com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SUIT, 560);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void theMark7FromUnloadedLand(GameTestHelper h) {
		fromUnloadedLand(h, com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SUIT, 640);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void theMark8FromUnloadedLand(GameTestHelper h) {
		fromUnloadedLand(h, com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT, 720);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void theMark9FromUnloadedLand(GameTestHelper h) {
		fromUnloadedLand(h, "mark_9", 800);
	}

	/** Loaded land past the old 64 blocks: each of the four sets off at one tap. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void pastSixtyFourBlocksTheySetOff(GameTestHelper h) {
		for (String suit : com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.MODE_SENTRY_SUITS) {
			if (EraThree.is(suit)) {
				continue;
			}
			ServerPlayer p = suited(h, suit);
			IronManSentryEntity s = park(h, p);
			s.moveTo(s.getX(), s.getY() + 40, s.getZ() + 80);
			tapH(p, false);
			h.assertTrue(s.calledIn() || EraThreeCall.onItsWay(p), suit + " sets off");
			h.assertTrue(s.pieceCount() == 4, "whole");
			s.discard();
			leave(h, p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void fromAnotherDimensionItSaysSo(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		park(h, p).discard(); // out of it, nothing parked
		StarkSentryRegistry reg = StarkSentryRegistry.get(h.getLevel().getServer());
		UUID there = UUID.randomUUID();
		reg.put(there, p.getUUID(), "mark_9", Level.NETHER, BlockPos.ZERO, 0L);
		tapH(p, false);
		h.assertTrue("other_dimension".equals(EraThreeCall.takeLastSaid(p)) && !EraThreeCall.onItsWay(p), "refused, with the reason");
		h.assertTrue(reg.get(there).isPresent(), "and it stays where it is");
		reg.remove(there);
		leave(h, p);
		h.succeed();
	}

	/** Old and new Marks mixed: always the one parked last. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theOneParkedLastComesWhateverItsMark(GameTestHelper h) {
		String seven = com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SUIT;
		ServerPlayer p = suited(h, seven);
		IronManSentryEntity a = park(h, p);
		h.runAfterDelay(5, () -> {
			wear(p, EraThree.SENTINEL);
			IronManSentryEntity b = park(h, p);
			h.assertTrue(IronManSuitCall.hOptions(p).get(0).suitId().equals(EraThree.SENTINEL), "the Mk XI heads the list");
			b.discard();
			wear(p, "mark_9");
			IronManSentryEntity c = park(h, p);
			h.assertTrue(IronManSuitCall.hOptions(p).size() == 2 && IronManSuitCall.hOptions(p).get(0).suitId().equals("mark_9"), "then the Mk IX");
			EraThreeCall.callSuit(p, seven);
			h.assertTrue(a.calledIn() && !c.calledIn(), "and the one picked off the list comes");
			a.discard();
			c.discard();
			leave(h, p);
			h.succeed();
		});
	}
}
