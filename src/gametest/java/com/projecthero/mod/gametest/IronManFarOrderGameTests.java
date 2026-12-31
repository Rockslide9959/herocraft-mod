package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.pump;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tapH;

import java.util.Comparator;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.ability.era1.EraThreeLegion;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.ironman.suit.flight.SuitFlight;
import com.projecthero.mod.network.IronManSuitListPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: past the simulation distance a suit's land is loaded but nothing in it moves. A Mk XI called from there was "coming" and never
 * set off. Every way a parked suit gets an order, from such a place: it wakes up and goes.
 */
public class IronManFarOrderGameTests implements FabricGameTest {
	private static final TicketType<Integer> STILL = TicketType.create("projecthero_test_still", Comparator.<Integer>naturalOrder());

	/** A stone floor in land that is loaded and stands still. */
	private record Far(ServerLevel level, ChunkPos chunk, Vec3 at, GameTestHelper h) {
		static Far of(GameTestHelper h, int x, int z) {
			ServerLevel level = h.getLevel();
			ChunkPos cp = new ChunkPos(h.absolutePos(new BlockPos(3, 2, 3)).offset(x, 0, z));
			level.getChunkSource().addRegionTicket(STILL, cp, 0, 7);
			level.getChunk(cp.x, cp.z);
			BlockPos mid = new BlockPos(cp.getMiddleBlockX(), h.absolutePos(new BlockPos(3, 2, 3)).getY() + 6, cp.getMiddleBlockZ());
			for (BlockPos b : BlockPos.betweenClosed(mid.offset(-4, -1, -4), mid.offset(4, -1, 4))) {
				level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
			}
			return new Far(level, cp, Vec3.atBottomCenterOf(mid), h);
		}

		boolean still() {
			return !level.isPositionEntityTicking(BlockPos.containing(at));
		}

		void put(IronManSentryEntity s) {
			s.moveTo(at.x, at.y, at.z);
			s.setDeltaMovement(Vec3.ZERO);
		}

		void there(IronManSentryEntity s) {
			h.assertTrue(still() && level.getEntity(s.getUUID()) == s && s.position().distanceTo(at) < 0.5, "it stands there, and nothing there moves");
		}

		void left(IronManSentryEntity s) {
			h.assertTrue(s.position().distanceTo(at) > 8, "it sets off: " + s.position().distanceTo(at) + ", phase " + s.phase());
		}

		void end() {
			level.getChunkSource().removeRegionTicket(STILL, chunk, 0, 7);
		}
	}

	private static void eachTick(GameTestHelper h) {
		h.onEachTick(() -> pump(h));
	}

	/** H (and C): the whole suit. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void aCalledSuitSetsOff(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		Far far = Far.of(h, 0, 1600);
		far.put(s);
		h.runAfterDelay(20, () -> {
			far.there(s);
			tapH(p, false);
			h.assertTrue(s.calledIn(), "called");
			h.succeedWhen(() -> {
				far.left(s);
				far.end();
				s.discard();
				leave(h, p);
			});
		});
	}

	private static void offAPet(GameTestHelper h, int x, boolean home) {
		ServerPlayer p = suited(h, "mark_2");
		IronManSentryEntity s = park(h, p);
		Wolf w = EntityType.WOLF.create(h.getLevel());
		Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 5.5));
		w.moveTo(at.x, at.y, at.z, 0f, 0f);
		w.setNoAi(true);
		w.setPersistenceRequired();
		w.tame(p);
		h.getLevel().addFreshEntity(w);
		h.assertTrue(SentryLend.useOnPet(p, w), "sent");
		Far far = Far.of(h, x, 1600);
		int[] step = { 0 }, since = { 0 };
		h.succeedWhen(() -> {
			if (step[0] == 0) {
				h.assertTrue(s.stepKind() == IronManSentryEntity.STEP_PET, "on the dog");
				w.moveTo(far.at.x, far.at.y, far.at.z);
				far.put(s);
				step[0] = 1;
			}
			since[0]++;
			h.assertTrue(since[0] > 5, "a moment");
			if (step[0] == 1) {
				far.there(s);
				h.assertTrue(home ? SentryLend.sendHome(p) : SentryLend.takeBack(p), "ordered back");
				step[0] = 2;
			}
			if (home) { // v0.18.11 (user): it stands guard out there, near the pet
				h.assertTrue(SentryLend.onPet(w) == null && s.stepKind() == IronManSentryEntity.STEP_NONE, "off the dog");
				EraThreeTestKit.rested(h, s, w.position(), "on guard out there");
			} else {
				far.left(s);
			}
			far.end();
			w.discard();
			s.discard();
			leave(h, p);
		});
	}

	/** H while a dog out there has it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void hTakesItOffAPetOutThere(GameTestHelper h) {
		offAPet(h, 160, false);
	}

	/** Shift + H while a dog out there has it: off it, on guard there. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void shiftHTakesItOffAPetOutThere(GameTestHelper h) {
		offAPet(h, 320, true);
	}

	/** Sent to a squad mate. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void aSuitSentToAFriendSetsOff(GameTestHelper h) {
		IronManLendGameTests.Pair t = IronManLendGameTests.pair(h, EraThree.SENTINEL);
		Far far = Far.of(h, 480, 1600);
		far.put(t.suit());
		h.runAfterDelay(20, () -> {
			far.there(t.suit());
			h.assertTrue(SentryLend.use(t.owner(), t.friend()), "sent");
			h.succeedWhen(() -> {
				far.left(t.suit());
				far.end();
				t.end();
			});
		});
	}

	/** The Legion Command: a suit that was told to hold, left behind, then told to regroup. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void aSquadSuitLeftBehindRegroups(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		EraThreeTestKit.wear(p, EraThree.LEGION);
		Far far = Far.of(h, 1120, 1600);
		far.put(s);
		h.runAfterDelay(20, () -> {
			far.there(s);
			s.setCommand(new EraThreeLegion.Command(EraThreeLegion.Kind.REGROUP, p.getUUID(), null, null, 0, 0L, null));
			h.succeedWhen(() -> {
				far.left(s);
				far.end();
				s.discard();
				leave(h, p);
			});
		});
	}

	private static void partsLeave(GameTestHelper h, ServerPlayer p, Far far, Runnable end) {
		h.succeedWhen(() -> {
			SuitFlight f = MicroRepeaterCall.flight(p);
			h.assertTrue(f != null, "called");
			Vec3 chest = f.pos(MicroRepeaterSchedule.Part.CHEST);
			h.assertTrue(chest != null && chest.distanceTo(far.at) > 12, "its parts set off");
			MicroRepeaterCall.finishNow(p);
			far.end();
			end.run();
		});
	}

	/** Micro-Repeaters: a suit in Sentry Mode comes in parts. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
	public void microRepeatersCallASuitOutThere(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_6");
		StarkGearV0177GameTests.wearRealRepeaters(p);
		IronManSentryEntity s = park(h, p);
		Far far = Far.of(h, 640, 1600);
		far.put(s);
		h.runAfterDelay(20, () -> {
			far.there(s);
			h.assertTrue(MicroRepeaterCall.callSentry(p, s), "called");
			partsLeave(h, p, far, () -> leave(h, p));
		});
	}

	/** Micro-Repeaters: off a Suit Platform. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
	public void microRepeatersCallAPlatformOutThere(GameTestHelper h) {
		ServerPlayer p = EraThreeTestKit.tony(h);
		StarkGearV0177GameTests.wearRealRepeaters(p);
		Far far = Far.of(h, 800, 1600);
		BlockPos pad = BlockPos.containing(far.at);
		far.level.setBlockAndUpdate(pad, com.projecthero.mod.ironman.IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
		IronManSuitPlatformBlockEntity rack = (IronManSuitPlatformBlockEntity) far.level.getBlockEntity(pad);
		rack.bindTo(p.getUUID());
		for (ArmorItem.Type t : EraThreeTestKit.TYPES) {
			ItemStack piece = new ItemStack(IronManItems.armor("mark_6", t));
			IronManEnergy.stampStack(piece, IronManEnergy.capacity("mark_6"), IronManEnergy.maxIntegrity("mark_6"));
			h.assertTrue(rack.store(piece), "racked");
		}
		h.runAfterDelay(20, () -> {
			h.assertTrue(far.still(), "nothing there moves");
			IronManSuitCall.execute(p, "mark_6", IronManSuitListPayload.SOURCE_PLATFORM);
			partsLeave(h, p, far, () -> leave(h, p));
		});
	}

	/** The Hulkbuster V2 is brought by Veronica. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2400)
	public void theHulkbusterComesFromOutThere(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.HULKBUSTER);
		IronManSentryEntity s = park(h, p);
		Far far = Far.of(h, 960, 1600);
		far.put(s);
		h.runAfterDelay(20, () -> {
			far.there(s);
			tapH(p, false);
			h.assertTrue(EraThreeCall.onItsWay(p), "on its way");
			h.succeedWhen(() -> {
				h.assertTrue(IronManArmor.wearingAnyIronMan(p) || !s.isRemoved() && s.position().distanceTo(p.position()) < 40, "it is here");
				far.end();
				s.discard();
				leave(h, p);
			});
		});
	}
}
