package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.TYPES;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.extremis.EveryMark;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.extremis.SuitCarrierEntity;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.nanite.EraFourUnit;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.SuitMenuOrders;
import com.projecthero.mod.ironman.suit.SuitStatus;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.entity.EntityTypeTest;

/** v0.18.11 (user): with Extremis every suit there is comes when it is called, and goes back to a Suit Platform. */
public class IronManEveryMarkGameTests implements FabricGameTest {
	private static final BlockPos RACK = new BlockPos(6, 2, 6);

	private static ServerPlayer virus(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		Extremis.give(p);
		return p;
	}

	private static IronManSuitPlatformBlockEntity platform(GameTestHelper h, ServerPlayer p, BlockPos at, String suit) {
		h.setBlock(at, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		IronManSuitPlatformBlockEntity be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(at);
		be.bindTo(p.getUUID());
		if (suit != null) {
			for (ItemStack s : four(suit)) {
				h.assertTrue(be.store(s), suit + " is racked");
			}
		}
		return be;
	}

	private static List<ItemStack> four(String suit) {
		List<ItemStack> out = new ArrayList<>();
		for (var t : TYPES) {
			ItemStack s = new ItemStack(IronManItems.armor(suit, t));
			IronManEnergy.stampStack(s, IronManEnergy.capacity(suit), IronManEnergy.maxIntegrity(suit));
			out.add(s);
		}
		return out;
	}

	/** Pieces on him, in his pack, on the platform, standing or in flight: a finished trip leaves exactly four. */
	private static int pieces(ServerPlayer p, IronManSuitPlatformBlockEntity be) {
		int n = Integer.bitCount(be.pieceMask()) + (EraFourUnit.has(p) ? 4 : 0);
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			n += p.getInventory().getItem(i).getItem() instanceof IronManArmorItem ? 1 : 0;
		}
		for (Entity e : mine(p)) {
			n += e instanceof IronManSentryEntity s ? s.pieceCount() : 4;
		}
		return n;
	}

	private static List<Entity> mine(ServerPlayer p) {
		return new ArrayList<>(p.serverLevel().getEntities(EntityTypeTest.forClass(Entity.class), e -> !e.isRemoved()
				&& (e instanceof IronManSentryEntity s && s.isOwner(p) || e instanceof SuitCarrierEntity c && c.phase() != SuitCarrierEntity.DONE && c.isOwner(p)
						|| e instanceof StandingSuitEntity t && p.getUUID().equals(t.ownerId()))));
	}

	/** Off its platform onto him, and off him onto its platform. */
	private static void thereAndBack(GameTestHelper h, String suit) {
		ServerPlayer p = virus(h);
		IronManSuitPlatformBlockEntity be = platform(h, p, RACK, suit);
		h.assertTrue(SuitMenuOrders.one(p, suit, true), "it sets off: " + SuitStatus.row(p, suit));
		int[] step = { 0 };
		h.onEachTick(() -> {
			if (p.isRemoved()) {
				return;
			}
			p.setOnGround(true);
			Extremis.tick(p);
			HulkbusterAssembly.tickForTests(p);
			if (step[0] == 0 && IronManArmor.wearingFullSuit(p, suit) && !IronManSuitUpManager.inTransition(p) && !HulkbusterAssembly.running(p) && !EraFourUnit.running(p)
					&& IronManSentryEntity.canLeave(p)) {
				h.assertTrue(be.isEmptyPlatform() && pieces(p, be) == 4, "on him and nowhere else: " + pieces(p, be));
				step[0] = SuitMenuOrders.one(p, suit, false) ? 1 : 0;
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(step[0] == 1, suit + " not on him yet: wears " + IronManArmor.wornSuitId(p) + ", " + SuitStatus.row(p, suit) + ", out " + mine(p));
			h.assertTrue(be.isFull() && !IronManArmor.wearingAnyIronMan(p) && pieces(p, be) == 4, suit + " not home yet: " + pieces(p, be) + ", " + SuitStatus.row(p, suit) + ", out " + mine(p));
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void markOne(GameTestHelper h) {
		thereAndBack(h, "mark_1");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void markOneV2(GameTestHelper h) {
		thereAndBack(h, "mark_1_v2");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void markThree(GameTestHelper h) {
		thereAndBack(h, "mark_iii");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void markFour(GameTestHelper h) {
		thereAndBack(h, "mark_4");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void markFive(GameTestHelper h) {
		thereAndBack(h, "mark_v");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void hulkbusterV2(GameTestHelper h) {
		thereAndBack(h, "hulkbuster_2");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void markSixteen(GameTestHelper h) {
		thereAndBack(h, "mark_16");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void markSeventeen(GameTestHelper h) {
		thereAndBack(h, "mark_17");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void markEighteen(GameTestHelper h) {
		thereAndBack(h, "mark_18");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void markNineteen(GameTestHelper h) {
		thereAndBack(h, "mark_19");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void markTwenty(GameTestHelper h) {
		thereAndBack(h, "mark_20");
	}

	/** The menu offers all of them, both ways; without the virus the old ones stay where they are. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theMenuOffersEveryMark(GameTestHelper h) {
		ServerPlayer p = virus(h);
		for (IronManSuit suit : IronManSuits.all()) {
			IronManSuitPlatformBlockEntity be = platform(h, p, RACK, suit.id());
			String why = SuitStatus.row(p, suit.id()).why();
			h.assertTrue(why.isEmpty(), suit.id() + " can't be called: " + why);
			h.assertTrue(EveryMark.byVirus(p, suit.id()), suit.id() + " obeys the virus");
			be.clearContent();
		}
		platform(h, p, RACK, "mark_iii");
		Extremis.emp(p);
		h.assertFalse(SuitMenuOrders.one(p, "mark_iii", true), "not while the link is cut");
		leave(h, p);
		h.succeed();
	}

	/** No platform: it is said, and the suit stays on. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void withoutAPlatformItStaysOn(GameTestHelper h) {
		ServerPlayer p = virus(h);
		for (String suit : new String[] { "mark_iii", "hulkbuster_2", "mark_17", "mark_8" }) {
			for (ItemStack s : four(suit)) {
				p.setItemSlot(((IronManArmorItem) s.getItem()).getEquipmentSlot(), s);
			}
			h.assertFalse(SuitMenuOrders.one(p, suit, false), suit + " has nowhere to go");
			h.assertTrue(IronManArmor.wearingFullSuit(p, suit), suit + " stays on");
		}
		leave(h, p);
		h.succeed();
	}

	/** One that stands there goes home by itself, and comes from there too. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void aStandingMarkThreeGoesHome(GameTestHelper h) {
		ServerPlayer p = virus(h);
		IronManSuitPlatformBlockEntity be = platform(h, p, RACK, null);
		BlockPos at = h.absolutePos(new BlockPos(2, 2, 6));
		EveryMark.stand(p, four("mark_iii"), net.minecraft.world.phys.Vec3.atBottomCenterOf(at).add(0, 0.9, 0), 0f);
		h.assertTrue(mine(p).size() == 1 && mine(p).get(0) instanceof StandingSuitEntity, "it stands: " + mine(p));
		boolean[] sent = new boolean[1];
		h.onEachTick(() -> {
			if (p.isRemoved()) {
				return;
			}
			if (!sent[0] && h.getTick() > 25) {
				sent[0] = true;
				h.assertTrue(SuitMenuOrders.one(p, "mark_iii", false), "off it goes: " + SuitStatus.row(p, "mark_iii"));
			}
			Extremis.tick(p);
		});
		h.succeedWhen(() -> {
			h.assertTrue(sent[0] && be.isFull() && pieces(p, be) == 4, "not home yet: " + pieces(p, be) + " " + mine(p));
			leave(h, p);
		});
	}
}
