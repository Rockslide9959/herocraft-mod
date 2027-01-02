package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.pump;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.IronManLendGameTests.pair;
import static com.projecthero.mod.gametest.IronManLendGameTests.whole;

import java.util.UUID;

import com.projecthero.mod.gametest.IronManLendGameTests.Pair;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryDuty;
import com.projecthero.mod.ironman.entity.SentryGuests;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.SuitErrands;
import com.projecthero.mod.ironman.suit.SuitSendTo;
import com.projecthero.mod.ironman.suit.SuitStatus;
import com.projecthero.mod.network.SuitMatesPayload;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.12 (user): squad mates get into a suit in Sentry Mode by themselves, wherever its owner is, and it goes back to where it stood; and the
 * Armour menu sends a suit straight to one of them. Whatever goes wrong on the way, there is always exactly one suit, with all it came with.
 */
public class IronManSquadSuitGameTests implements FabricGameTest {
	private static boolean click(ServerPlayer p, IronManSentryEntity s) {
		return s.interact(p, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS;
	}

	private static void refused(GameTestHelper h, Pair t, String why) {
		h.assertTrue(why.equals(SentryGuests.cant(t.friend(), t.suit())), why + ", not " + SentryGuests.cant(t.friend(), t.suit()));
		h.assertTrue(!click(t.friend(), t.suit()) && t.suit().phase() == IronManSentryEntity.PHASE_IDLE && !IronManSentryEntity.steppingIn(t.friend()), why + ": it stays shut");
	}

	/** The registry knows each suit once. */
	private static void once(GameTestHelper h, ServerPlayer owner, String suitId) {
		long n = StarkSentryRegistry.get(h.getLevel().getServer()).ownedBy(owner.getUUID()).stream().filter(e -> e.suitId().equals(suitId)).count();
		h.assertTrue(n == 1, "one suit, not " + n);
	}

	private static void inAndOut(GameTestHelper h, String suitId, boolean away) {
		Pair t = pair(h, suitId);
		Vec3 stood = t.suit().position();
		float yaw = t.suit().getYRot(), full = t.suit().reactorCharge();
		if (away) {
			ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
			t.owner().teleportTo(nether, 0.5, 90, 0.5, 0f, 0f);
		}
		h.assertTrue(click(t.friend(), t.suit()), "they step in: " + SentryGuests.cant(t.friend(), t.suit()));
		h.assertTrue(IronManSentryEntity.steppingIn(t.friend()) && t.suit().isOpen(), "it opens for them");
		int[] step = { 0 }, ticks = { 0 };
		h.succeedWhen(() -> {
			whole(h, t);
			ticks[0]++;
			if (step[0] == 0) {
				h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit(), "in it: phase " + t.suit().phase());
				h.assertTrue(t.suit().ownWill() && !IronManSentryEntity.steppingIn(t.friend()), "by themselves");
				t.friend().moveTo(t.friend().getX() + 1.5, t.friend().getY(), t.friend().getZ() + 1.5);
				ticks[0] = 0;
				step[0] = 1;
			}
			if (step[0] == 1) {
				h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit(), "and they stay in it" + (away ? ", with its owner in the Nether" : ""));
				h.assertTrue(ticks[0] > 30, "a while");
				t.friend().setShiftKeyDown(true);
				step[0] = 2;
			}
			h.assertTrue(SentryLend.sentTo(t.friend()) == null && !IronManSentryEntity.steppingIn(t.friend()), "let out");
			t.friend().setShiftKeyDown(false);
			h.assertTrue(t.suit().phase() == IronManSentryEntity.PHASE_IDLE && t.suit().duty() == null && t.suit().position().distanceTo(stood) < 0.8
					&& Math.abs(net.minecraft.util.Mth.wrapDegrees(t.suit().getYRot() - yaw)) < 5f, "back where it stood: " + t.suit().position().subtract(stood));
			h.assertTrue(t.suit().reactorCharge() <= full && !t.suit().isNoGravity(), "on its feet");
			once(h, t.owner(), suitId);
			t.end();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void aSquadMateGetsInAndOutAndItGoesBack(GameTestHelper h) {
		inAndOut(h, EraThree.SENTINEL, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void itWorksWithItsOwnerInAnotherDimension(GameTestHelper h) {
		inAndOut(h, "mark_vii", true);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everybodyAndEverythingElseIsRefused(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		ServerPlayer stranger = h.makeMockServerPlayerInLevel();
		stranger.moveTo(t.friend().position());
		stranger.getInventory().clearContent();
		h.assertFalse(click(stranger, t.suit()) || IronManSentryEntity.steppingIn(stranger), "a stranger");
		t.friend().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
		refused(h, t, "hand");
		t.friend().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		SuitOrders.change(t.owner(), o -> o.squadMayUse(EraThree.SENTINEL, false));
		refused(h, t, "kept");
		SuitOrders.change(t.owner(), o -> o.squadMayUse(EraThree.SENTINEL, true));
		float whole = t.suit().integrity();
		t.suit().setIntegrity(0f);
		refused(h, t, "broken");
		t.suit().setIntegrity(whole);
		t.suit().giveDuty(SentryDuty.place("x", t.suit().blockPosition().offset(0, 0, 200), 0f), 0f);
		refused(h, t, "job");
		leave(h, t.owner());
		h.assertTrue("owner_off".equals(SentryGuests.cant(t.friend(), t.suit())), "its owner is gone");
		leave(h, stranger);
		t.end();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aMateWhoLeavesWhileItShutsTakesNothing(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		UUID id = t.friend().getUUID();
		h.assertTrue(click(t.friend(), t.suit()), "stepping in");
		h.runAfterDelay(8, () -> {
			leave(h, t.friend());
			h.succeedWhen(() -> {
				h.assertTrue(t.suit().phase() == IronManSentryEntity.PHASE_IDLE && t.suit().pieceCount() == 4 && !t.suit().ownWill() && t.suit().stepperId() == -1, "it stands there whole");
				h.assertTrue(!t.suit().isOpen() && h.getLevel().getPlayerByUUID(id) == null, "and shut");
				once(h, t.owner(), EraThree.SENTINEL);
				t.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void theOwnerCallsItBackFromTheMenu(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		Vec3 stood = t.suit().position();
		h.assertTrue(click(t.friend(), t.suit()), "stepping in");
		boolean[] called = { false };
		h.succeedWhen(() -> {
			if (!called[0]) {
				h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit(), "in it");
				var row = SuitStatus.row(t.owner(), EraThree.SENTINEL);
				h.assertTrue(row.state() == SuitStatus.State.LENT.ordinal() && row.who().equals(t.friend().getGameProfile().getName()) && "lent".equals(row.send()), "the card says who: " + row);
				h.assertTrue(SuitSendTo.callBack(t.owner(), EraThree.SENTINEL), "called back");
				called[0] = true;
			}
			whole(h, t);
			h.assertTrue(SentryLend.sentTo(t.friend()) == null && t.suit().phase() == IronManSentryEntity.PHASE_IDLE && t.suit().position().distanceTo(stood) < 0.8, "back where it stood");
			t.end();
		});
	}

	// ------------------------------------------------------------------ from the menu

	private static SuitMatesPayload.Mate entry(Pair t, String suitId) {
		return SuitSendTo.mates(t.owner(), SuitStatus.row(t.owner(), suitId)).stream().filter(m -> m.id().equals(t.friend().getUUID())).findFirst().orElse(null);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void theMenuSendsAStandingSuit(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		h.onEachTick(() -> SuitErrands.tickPlayer(t.owner()));
		h.assertTrue(entry(t, EraThree.SENTINEL).why().isEmpty(), "they are on the list");
		h.assertFalse(SuitSendTo.send(t.owner(), EraThree.SENTINEL, UUID.randomUUID()), "nobody else");
		h.assertTrue(SuitSendTo.send(t.owner(), EraThree.SENTINEL, t.friend().getUUID()), "off it goes");
		h.succeedWhen(() -> {
			whole(h, t);
			h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit() && !t.suit().ownWill(), "round them");
			h.assertTrue("has_one".equals(entry(t, EraThree.SENTINEL).why()), "they have one now");
			once(h, t.owner(), EraThree.SENTINEL);
			t.end();
		});
	}

	private static IronManSuitPlatformBlockEntity rack(GameTestHelper h, ServerPlayer owner, String suitId, BlockPos at) {
		h.setBlock(at, com.projecthero.mod.ironman.IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
		IronManSuitPlatformBlockEntity rack = (IronManSuitPlatformBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
		rack.bindTo(owner.getUUID());
		for (ArmorItem.Type type : EraThreeTestKit.TYPES) {
			ItemStack piece = new ItemStack(IronManItems.armor(suitId, type));
			IronManEnergy.stampStack(piece, IronManEnergy.capacity(suitId), IronManEnergy.maxIntegrity(suitId));
			h.assertTrue(rack.store(piece), "racked");
		}
		return rack;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void theMenuSendsASuitOffItsPlatform(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		t.suit().discard();
		h.onEachTick(() -> SuitErrands.tickPlayer(t.owner()));
		IronManSuitPlatformBlockEntity rack = rack(h, t.owner(), "mark_6", new BlockPos(1, 2, 5));
		h.runAfterDelay(25, () -> {
			h.assertTrue("repeaters".equals(SuitStatus.row(t.owner(), "mark_6").send()), "as for a call it takes the Micro-Repeaters: " + SuitStatus.row(t.owner(), "mark_6"));
			h.assertFalse(SuitSendTo.send(t.owner(), "mark_6", t.friend().getUUID()) || !rack.isFull(), "without them it stays");
			StarkGearV0177GameTests.wearRealRepeaters(t.owner());
			h.assertTrue(SuitSendTo.send(t.owner(), "mark_6", t.friend().getUUID()), "off it goes: " + SuitStatus.row(t.owner(), "mark_6"));
			h.succeedWhen(() -> {
				IronManSentryEntity s = SentryLend.wornBy(t.friend());
				h.assertTrue(s != null && "mark_6".equals(s.suitId()) && s.pieceCount() == 4, "round them");
				h.assertTrue(!rack.isFull(), "and not on its platform any more");
				h.assertTrue(t.friend().getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE), "over their own armour");
				once(h, t.owner(), "mark_6");
				s.discard();
				t.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aMateWhoLeavesOnTheWayCostsNothing(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		h.onEachTick(() -> {
			SuitErrands.tickPlayer(t.owner());
			pump(h);
		});
		h.assertTrue(SuitSendTo.send(t.owner(), EraThree.SENTINEL, t.friend().getUUID()), "off it goes");
		h.runAfterDelay(6, () -> {
			h.assertTrue(t.suit().lending(), "on its way");
			h.assertTrue(SuitStatus.row(t.owner(), EraThree.SENTINEL).who().startsWith(">"), "and the card says so");
			leave(h, t.friend());
			h.succeedWhen(() -> {
				h.assertTrue(t.suit().phase() == IronManSentryEntity.PHASE_IDLE && t.suit().pieceCount() == 4 && !t.suit().isRemoved() && !t.suit().isNoGravity(), "it stands guard, whole");
				once(h, t.owner(), EraThree.SENTINEL);
				t.end();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theListSaysWhyNot(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		UUID friend = t.friend().getUUID();
		EraThreeTestKit.wear(t.friend(), "mark_6");
		h.assertTrue("in_suit".equals(entry(t, EraThree.SENTINEL).why()), "in a suit of their own");
		h.assertFalse(SuitSendTo.send(t.owner(), EraThree.SENTINEL, friend) || t.suit().lending(), "so it stays");
		for (EquipmentSlot slot : EraThreeTestKit.SLOTS) {
			t.friend().setItemSlot(slot, ItemStack.EMPTY);
		}
		t.friend().teleportTo(h.getLevel().getServer().getLevel(Level.NETHER), 0.5, 90, 0.5, 0f, 0f);
		h.assertTrue("elsewhere".equals(entry(t, EraThree.SENTINEL).why()) && entry(t, EraThree.SENTINEL).distance() < 0, "in another dimension");
		leave(h, t.friend());
		h.assertTrue("offline".equals(entry(t, EraThree.SENTINEL).why()), "not online");
		SquadManager.get(h.getLevel().getServer()).disband(t.squad());
		h.assertTrue(entry(t, EraThree.SENTINEL) == null, "not in the squad");
		t.suit().discard();
		leave(h, t.owner());
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSendButtonFitsItsCard(GameTestHelper h) {
		var card = com.projecthero.mod.ironman.ui.IronManSuitCompare.card(0, 320, 0);
		var send = com.projecthero.mod.ironman.ui.IronManUiLayout.cardSend(card);
		var home = com.projecthero.mod.ironman.ui.IronManUiLayout.cardHome(card);
		h.assertTrue(send.x() > card.x() && send.right() < card.x() + com.projecthero.mod.ironman.ui.IronManUiLayout.CARD_INFO_X && send.bottom() < home.y(), "over the picture only: " + send);
		h.succeed();
	}

	// ------------------------------------------------------------------ v0.18.12 (user): home straight off them

	private static IronManSuitPlatformBlockEntity platform(GameTestHelper h, ServerPlayer owner, BlockPos at) {
		h.setBlock(at, com.projecthero.mod.ironman.IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
		IronManSuitPlatformBlockEntity p = (IronManSuitPlatformBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
		p.bindTo(owner.getUUID());
		return p;
	}

	private static void none(GameTestHelper h, ServerPlayer owner, String suitId) {
		h.assertTrue(StarkSentryRegistry.get(h.getLevel().getServer()).ownedBy(owner.getUUID()).stream().noneMatch(e -> e.suitId().equals(suitId)), "and nowhere else");
	}

	private static void homeOffThem(GameTestHelper h, boolean air, boolean away) {
		Pair t = pair(h, EraThree.SENTINEL);
		IronManSuitPlatformBlockEntity rack = platform(h, t.owner(), new BlockPos(1, 2, 5));
		h.assertTrue(click(t.friend(), t.suit()), "stepping in");
		boolean[] sent = { false };
		float[] had = { 0f };
		h.succeedWhen(() -> {
			if (!sent[0]) {
				h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit(), "in it");
				t.suit().setIntegrity(t.suit().integrity() * 0.5f);
				had[0] = t.suit().integrity();
				if (away) {
					t.owner().teleportTo(h.getLevel().getServer().getLevel(Level.NETHER), 0.5, 90, 0.5, 0f, 0f);
				}
				if (air) {
					t.friend().moveTo(t.friend().getX(), t.friend().getY() + 4, t.friend().getZ());
					t.friend().setOnGround(false);
				}
				h.assertTrue("".equals(SuitStatus.row(t.owner(), EraThree.SENTINEL).home()), "the card has the button: " + SuitStatus.row(t.owner(), EraThree.SENTINEL));
				h.assertTrue(com.projecthero.mod.ironman.suit.SuitMenuOrders.one(t.owner(), EraThree.SENTINEL, false), "and it goes");
				if (air) {
					h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit(), "not dropped in the air");
					t.friend().moveTo(t.friend().getX(), t.friend().getY() - 4, t.friend().getZ());
					t.friend().setOnGround(true);
				}
				sent[0] = true;
			}
			h.assertTrue(t.friend().getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE), "their own armour stays");
			h.assertTrue(rack.isFull() && EraThree.SENTINEL.equals(rack.storedSuitId()), "on its platform: phase " + t.suit().phase());
			h.assertTrue(SentryLend.sentTo(t.friend()) == null && !IronManSentryEntity.steppingIn(t.friend()), "off them");
			h.assertTrue(rack.suitIntegrity() >= had[0] - 1f && rack.suitIntegrity() < had[0] * 1.5f, "with what it had: " + rack.suitIntegrity() + " of " + had[0]);
			none(h, t.owner(), EraThree.SENTINEL);
			t.end();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void itGoesHomeStraightOffThem(GameTestHelper h) {
		homeOffThem(h, false, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void inTheAirItSetsThemDownFirst(GameTestHelper h) {
		homeOffThem(h, true, false);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void itGoesHomeWithItsOwnerInAnotherDimension(GameTestHelper h) {
		homeOffThem(h, false, true);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void withoutAPlatformItStaysOnThem(GameTestHelper h) {
		Pair t = pair(h, EraThree.SENTINEL);
		h.assertTrue(click(t.friend(), t.suit()), "stepping in");
		h.succeedWhen(() -> {
			h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit(), "in it");
			h.assertTrue(com.projecthero.mod.ironman.suit.SuitSendTo.lent(t.owner(), EraThree.SENTINEL) == t.suit(), "its owner knows");
			String home = SuitStatus.row(t.owner(), EraThree.SENTINEL).home();
			h.assertTrue("no_platform".equals(home) && !com.projecthero.mod.ironman.suit.SuitMenuOrders.one(t.owner(), EraThree.SENTINEL, false), "refused: " + home);
			h.assertTrue(SentryLend.wornBy(t.friend()) == t.suit(), "still in it");
			t.end();
		});
	}

	/** A card that needs gear is only darker: nobody is told about Micro-Repeaters or Extremis. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void aSuitThatNeedsGearSaysNothing(GameTestHelper h) {
		ServerPlayer p = EraThreeTestKit.tony(h);
		rack(h, p, "mark_6", new BlockPos(1, 2, 5));
		h.runAfterDelay(25, () -> {
			var row = SuitStatus.row(p, "mark_6");
			h.assertTrue(com.projecthero.mod.ironman.suit.SuitSummon.unsaid(row.why()) && com.projecthero.mod.ironman.suit.SuitSummon.unsaid(row.send()), "dark, for a reason nobody reads: " + row);
			h.assertFalse(com.projecthero.mod.ironman.suit.SuitMenuOrders.one(p, "mark_6", true), "and it can't be called");
			h.assertFalse(com.projecthero.mod.ironman.suit.SuitSummon.unsaid("low_charge") || com.projecthero.mod.ironman.suit.SuitSummon.unsaid("wrecked"), "the other reasons are still given");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void suitsThatCantBeSentSayWhy(GameTestHelper h) {
		String[][] all = { { EraThree.HULKBUSTER, "send_big" }, { "mark_iii", "send_old" }, { "mark_19", "send_nano" } };
		for (String[] one : all) {
			ServerPlayer p = suited(h, one[0]);
			var row = SuitStatus.row(p, one[0]);
			h.assertTrue(row != null && one[1].equals(row.send()), one[0] + ": " + (row == null ? "no card" : row.send()));
			leave(h, p);
		}
		h.succeed();
	}
}
