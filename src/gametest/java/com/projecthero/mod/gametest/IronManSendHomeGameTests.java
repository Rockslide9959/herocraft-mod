package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tapH;

import java.util.Comparator;

import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.era1.LegionCalls;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentrySendHome;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManPlatformReturn;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.network.IronManSuitListPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user): right-click on a suit in Sentry Mode in the Call Armour menu: it flies home to a Suit Platform and racks itself. */
public class IronManSendHomeGameTests implements FabricGameTest {
	private static final TicketType<Integer> HOLD = TicketType.create("projecthero_test_pad", Comparator.<Integer>naturalOrder());

	/** A Suit Platform of theirs on a small floor, in land that is loaded. */
	record Pad(ServerLevel level, BlockPos pos, ChunkPos chunk) {
		static Pad of(GameTestHelper h, ServerPlayer p, int x, int z) {
			ServerLevel level = h.getLevel();
			ChunkPos cp = new ChunkPos(h.absolutePos(new BlockPos(3, 2, 3)).offset(x, 0, z));
			level.getChunkSource().addRegionTicket(HOLD, cp, 0, 9);
			level.getChunk(cp.x, cp.z);
			BlockPos pos = new BlockPos(cp.getMiddleBlockX(), h.absolutePos(new BlockPos(3, 2, 3)).getY() + 8, cp.getMiddleBlockZ());
			for (BlockPos b : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, -1, 4))) {
				level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
			}
			level.setBlockAndUpdate(pos, IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
			Pad pad = new Pad(level, pos, cp);
			pad.be().bindTo(p.getUUID());
			return pad;
		}

		IronManSuitPlatformBlockEntity be() {
			return level.getBlockEntity(pos) instanceof IronManSuitPlatformBlockEntity b ? b : null;
		}

		void rack(String suit) {
			for (ArmorItem.Type t : EraThreeTestKit.TYPES) {
				be().store(new ItemStack(IronManItems.armor(suit, t)));
			}
		}

		void end() {
			if (be() != null) {
				be().takeAllPieces();
			}
			level.removeBlock(pos, false);
			StarkPlatformRegistry.get(level).remove(level, pos);
			level.getChunkSource().removeRegionTicket(HOLD, chunk, 0, 9);
		}
	}

	/** Parked, with the test plot's barrier roof open above it: else it is shut in there. */
	private static IronManSentryEntity parkOpen(GameTestHelper h, ServerPlayer p) {
		IronManSentryEntity s = park(h, p);
		IronManSentinelGameTests.openAbove(h.getLevel(), s.blockPosition());
		return s;
	}

	private static void rightClick(ServerPlayer p, String suit) {
		SentrySendHome.takeLastSaid(p);
		IronManSuitCall.execute(p, suit, IronManSuitListPayload.SOURCE_SEND_HOME);
	}

	/** It really flies there, and everything on it arrives. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void itFliesHomeAndRacksItself(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
				net.minecraft.network.chat.Component.literal("Mine"));
		IronManEnergy.setEnergy(p, EraThree.SENTINEL, 1000f);
		IronManEnergy.setIntegrity(p, EraThree.SENTINEL, 700f);
		IronManSentryEntity s = parkOpen(h, p);
		float charge = s.reactorCharge(), integrity = s.integrity();
		Pad pad = Pad.of(h, p, 0, 260);
		rightClick(p, EraThree.SENTINEL);
		h.assertTrue(s.homebound() && pad.pos.equals(s.homeDock()), "off home, said " + SentrySendHome.takeLastSaid(p));
		h.assertTrue(StarkSentryRegistry.get(p.getServer()).get(s.getUUID()).flatMap(StarkSentryRegistry.Entry::dock).isPresent(), "on record");
		double[] far = { 0 };
		h.onEachTick(() -> far[0] = s.isRemoved() ? far[0] : Math.max(far[0], s.position().distanceTo(p.position())));
		h.succeedWhen(() -> {
			h.assertTrue(pad.be().isFull(), "racked; it is " + s.position() + " " + s.tripForTests());
			h.assertTrue(s.isRemoved() && far[0] > 230, "it flew there itself: " + far[0]);
			h.assertTrue(Math.abs(pad.be().suitEnergy() - charge) < 60 && Math.abs(pad.be().suitIntegrity() - integrity) < 25,
					"its charge and integrity: " + pad.be().suitEnergy() + " " + pad.be().suitIntegrity());
			h.assertTrue(pad.be().pieces().stream().anyMatch(i -> i.getHoverName().getString().equals("Mine")), "the very same pieces");
			h.assertTrue(StarkSentryRegistry.get(p.getServer()).get(s.getUUID()).isEmpty(), "off the record");
			pad.end();
			leave(h, p);
		});
	}

	/** A steep hill on the way: over the top in one go (it used to cut into the hillside and hang there). */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void overAHillWithoutHanging(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		Pad pad = Pad.of(h, p, 96, 620);
		for (BlockPos b : BlockPos.betweenClosed(pad.pos.offset(-20, -1, 14), pad.pos.offset(20, -1, 46))) {
			pad.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
		}
		for (BlockPos b : BlockPos.betweenClosed(pad.pos.offset(-16, 0, 20), pad.pos.offset(16, 11, 25))) {
			if (b.getY() - pad.pos.getY() < 12 - Math.abs(b.getX() - pad.pos.getX()) / 2) {
				pad.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
			}
		}
		Vec3 at = Vec3.atBottomCenterOf(pad.pos.offset(-3, 0, 40));
		s.moveTo(at.x, at.y, at.z);
		s.setDeltaMovement(Vec3.ZERO);
		LegionCalls.ticket(pad.level, BlockPos.containing(at)); // (this land is there and ticks)
		boolean[] off = { false };
		int[] still = { 0 };
		String[] where = { "" };
		Vec3[] was = { at };
		h.onEachTick(() -> {
			if (off[0] && !s.isRemoved() && s.position().distanceTo(pad.pos.getCenter()) > 8 && s.position().distanceTo(at) > 3) { // (not the look for a way at the start)
				if (s.position().distanceTo(was[0]) < 0.12) {
					still[0]++;
					where[0] = s.position().subtract(Vec3.atLowerCornerOf(pad.pos)) + " " + s.tripForTests();
				}
			}
			was[0] = s.position();
		});
		h.runAfterDelay(30, () -> {
			rightClick(p, EraThree.SENTINEL);
			h.assertTrue(pad.pos.equals(s.homeDock()), "off home, said " + SentrySendHome.takeLastSaid(p) + " from " + s.position());
			off[0] = true;
			h.succeedWhen(() -> {
				h.assertTrue(pad.be().isFull(), "racked; it is " + s.position().subtract(Vec3.atLowerCornerOf(pad.pos)) + " " + s.tripForTests());
				h.assertTrue(still[0] < 10, "it hung in the air for " + still[0] + " at " + where[0]);
				pad.end();
				leave(h, p);
			});
		});
	}

	/** Its own old platform first, though another is nearer; and when that is taken, the nearer one. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void itsOwnPlatformComesFirst(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.WRAITH);
		Pad own = Pad.of(h, p, 0, 320), near = Pad.of(h, p, 0, 288);
		for (var slot : EraThreeTestKit.SLOTS) {
			IronManPlatformReturn.tagHome(p.getItemBySlot(slot), h.getLevel(), own.pos);
		}
		IronManSentryEntity s = park(h, p);
		rightClick(p, EraThree.WRAITH);
		h.assertTrue(own.pos.equals(s.homeDock()), "its own");
		tapH(p, false);
		h.assertTrue(s.calledIn() && s.homeDock() == null, "a call turns it round");
		s.finishArriveForTests();
		own.rack(EraThree.STARBOUND);
		rightClick(p, EraThree.WRAITH);
		h.assertTrue(near.pos.equals(s.homeDock()), "the nearest that fits: " + SentrySendHome.takeLastSaid(p));
		own.end();
		near.end();
		s.discard();
		leave(h, p);
		h.succeed();
	}

	/** Every "no" says why, and nothing happens to the suit. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void refusalsSayWhy(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		says(h, p, "no_platform", s);
		Pad pad = Pad.of(h, p, 0, 352);
		pad.rack("mark_2");
		says(h, p, "no_platform", s);
		pad.be().takeAllPieces();
		s.setIntegrity(0f);
		says(h, p, "wrecked", s);
		s.setIntegrity(100f);
		tapH(p, false);
		h.assertTrue(s.calledIn(), "called");
		rightClick(p, EraThree.SENTINEL);
		h.assertTrue("coming".equals(SentrySendHome.takeLastSaid(p)) && s.calledIn(), "on its way to them: it goes on");
		s.finishArriveForTests();
		rightClick(p, EraThree.SENTINEL);
		h.assertTrue(s.homebound(), "now it goes");
		rightClick(p, EraThree.SENTINEL);
		h.assertTrue("already".equals(SentrySendHome.takeLastSaid(p)), "already on its way");
		rightClick(p, EraThree.WRAITH);
		h.assertTrue("lost".equals(SentrySendHome.takeLastSaid(p)), "none like that");
		pad.end();
		s.discard();
		leave(h, p);
		h.succeed();
	}

	private static void says(GameTestHelper h, ServerPlayer p, String key, IronManSentryEntity s) {
		rightClick(p, EraThree.SENTINEL);
		String said = SentrySendHome.takeLastSaid(p);
		h.assertTrue(key.equals(said) && s.phase() == IronManSentryEntity.PHASE_IDLE && s.pieceCount() == 4, key + ", not " + said);
	}

	/** Two suits, one free platform: only one of them goes. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void onePlatformTakesOneSuit(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity a = park(h, p);
		a.moveTo(a.getX() + 2, a.getY(), a.getZ() + 3);
		EraThreeTestKit.wear(p, "mark_2");
		IronManSentryEntity b = park(h, p);
		Pad pad = Pad.of(h, p, 0, 384);
		rightClick(p, EraThree.SENTINEL);
		h.assertTrue(a.homebound(), "the first");
		rightClick(p, "mark_2");
		h.assertTrue("no_platform".equals(SentrySendHome.takeLastSaid(p)) && !b.homebound(), "it is spoken for");
		a.discard();
		rightClick(p, "mark_2");
		h.assertTrue(b.homebound(), "free again");
		b.discard();
		pad.end();
		leave(h, p);
		h.succeed();
	}

	/** The platform is taken or broken while it is in the air: another one, and with none it stands guard there, all four pieces on it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1500)
	public void aPlatformGoneOnTheWay(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = parkOpen(h, p);
		Pad one = Pad.of(h, p, 0, 200), two = Pad.of(h, p, 48, 200);
		rightClick(p, EraThree.SENTINEL);
		h.assertTrue(s.homebound(), "off");
		Pad[] first = { one.pos.equals(s.homeDock()) ? one : two };
		Pad other = first[0] == one ? two : one;
		int[] step = { 0 };
		h.succeedWhen(() -> {
			if (step[0] == 0) {
				h.assertTrue(s.distanceTo(p) > 40, "in the air");
				first[0].rack("mark_2");
				step[0] = 1;
			}
			if (step[0] == 1) {
				h.assertTrue(other.pos.equals(s.homeDock()), "to the other one");
				other.level.removeBlock(other.pos, false);
				step[0] = 2;
			}
			h.assertTrue(!s.isRemoved() && s.phase() == IronManSentryEntity.PHASE_IDLE && s.pieceCount() == 4 && s.homeDock() == null,
					"it stands there: " + s.phase() + " " + s.position() + " " + s.tripForTests());
			h.assertTrue(s.position().distanceTo(other.pos.getCenter()) < 12, "beside it");
			h.assertTrue(StarkSentryRegistry.get(p.getServer()).get(s.getUUID()).filter(e -> e.dock().isEmpty()).isPresent(), "and listed");
			s.discard();
			one.end();
			two.end();
			leave(h, p);
		});
	}

	/** Saved in the air: it flies on afterwards. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void itFliesOnAfterALoad(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = park(h, p);
		Pad pad = Pad.of(h, p, 0, 416);
		rightClick(p, EraThree.SENTINEL);
		CompoundTag tag = new CompoundTag();
		h.assertTrue(s.save(tag), "saved");
		s.discard();
		h.assertTrue(EntityType.loadEntityRecursive(tag, h.getLevel(), e -> e) instanceof IronManSentryEntity again && again.homebound()
				&& pad.pos.equals(again.homeDock()) && again.pieceCount() == 4, "still on its way home");
		pad.end();
		leave(h, p);
		h.succeed();
	}
}
