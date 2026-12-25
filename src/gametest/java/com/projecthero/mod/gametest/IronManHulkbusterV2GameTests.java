package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.TYPES;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterBuild;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** v0.18.11 Hulkbuster V2: its suit-up and suit-down never lose or double a piece, and it goes nowhere it doesn't fit. */
public class IronManHulkbusterV2GameTests implements FabricGameTest {
	private static final String ID = EraThree.HULKBUSTER;

	private static ServerPlayer carrying(GameTestHelper h) {
		ServerPlayer p = tony(h);
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 4));
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		for (int i = 0; i < 4; i++) {
			p.getInventory().add(new ItemStack(IronManItems.armor(ID, TYPES[i])));
		}
		return p;
	}

	/** Every piece of the suit this player has, worn or carried. */
	private static int pieces(ServerPlayer p) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack s = p.getInventory().getItem(i);
			n += s.getItem() instanceof IronManArmorItem a && a.suitId().equals(ID) ? s.getCount() : 0;
		}
		return n;
	}

	private static void each(GameTestHelper h, ServerPlayer p, Runnable then) {
		h.onEachTick(() -> {
			if (!p.isRemoved()) {
				HulkbusterAssembly.tickForTests(p);
				then.run();
			}
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void goesOnAndComesOffWithAllFourPieces(GameTestHelper h) {
		ServerPlayer p = carrying(h);
		h.assertTrue(IronManSuitUpManager.beginSuitUp(p, ID), "the suit-up starts");
		h.assertTrue(HulkbusterAssembly.running(p) && IronManArmor.wearingFullSuit(p, ID) && pieces(p) == 4, "all four pieces are worn from the first tick");
		h.assertFalse(IronManSuitUpManager.beginSuitDown(p, ID) && !HulkbusterBuild.of(p).up(), "it can't be taken off half-way");
		each(h, p, () -> h.assertTrue(pieces(p) == 4, "four pieces at every moment, not " + pieces(p)));
		boolean[] off = { false };
		h.succeedWhen(() -> {
			h.assertFalse(HulkbusterAssembly.running(p), "still busy");
			if (!off[0]) {
				h.assertTrue(IronManArmor.wearingFullSuit(p, ID), "shut and worn");
				h.assertTrue(IronManSuitUpManager.beginSuitDown(p, ID), "the suit-down starts");
				off[0] = true;
				h.fail("coming off");
			}
			h.assertFalse(IronManArmor.wearingAnyIronMan(p), "nothing is worn any more");
			h.assertTrue(pieces(p) == 4, "all four are carried");
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void refusesWhereItDoesNotFit(GameTestHelper h) {
		ServerPlayer p = carrying(h);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
			}
		}
		IronManSuitUpManager.beginSuitUp(p, ID);
		h.assertFalse(HulkbusterAssembly.running(p) || IronManArmor.wearingAnyIronMan(p), "three blocks of room: it stays in the inventory");
		h.assertTrue(pieces(p) == 4, "and nothing is lost");
		leave(h, p);
		h.succeed();
	}

	/** Leaving in the middle (a log-out, a trip) leaves the armour worn, once. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void beingCarriedOffHalfWayLeavesItWorn(GameTestHelper h) {
		ServerPlayer p = carrying(h);
		IronManSuitUpManager.beginSuitUp(p, ID);
		each(h, p, () -> {
		});
		h.runAfterDelay(30, () -> {
			h.assertTrue(HulkbusterAssembly.running(p), "half-way");
			p.moveTo(p.getX() + 30, p.getY(), p.getZ());
		});
		h.runAfterDelay(40, () -> {
			h.assertFalse(HulkbusterAssembly.running(p), "the suit-up is over");
			h.assertFalse(p.hasAttached(ModAttachments.HULKBUSTER_2_BUILD), "and nobody draws it any more");
			h.assertTrue(IronManArmor.wearingFullSuit(p, ID) && pieces(p) == 4, "the suit is worn, once");
			leave(h, p);
			h.succeed();
		});
	}

	/** Danger makes it hurry: from there on two and a half times as fast, without a jump. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void dangerMakesItHurry(GameTestHelper h) {
		ServerPlayer p = carrying(h);
		IronManSuitUpManager.beginSuitUp(p, ID);
		HulkbusterBuild calm = HulkbusterBuild.of(p);
		h.assertTrue(calm.up() && calm.rush() == 0L, "calm at first");
		HulkbusterAssembly.hurry(p);
		HulkbusterBuild fast = HulkbusterBuild.of(p);
		long now = fast.rush();
		h.assertTrue(now != 0L && Math.abs(fast.clipTime(now) - calm.clipTime(now)) < 1.0e-3, "no jump when it starts to hurry");
		h.assertTrue(Math.abs(fast.clipTime(now + 10) - fast.clipTime(now) - 10 * HulkbusterClip.get().rate * HulkbusterBuild.RUSH) < 0.01, "then 2.5 times as fast");
		leave(h, p);
		h.succeed();
	}

	/** The last picture of the clip is the worn suit standing still: every shown skin piece is where the body part it covers is. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theClipEndsAsTheWornSuit(GameTestHelper h) {
		HulkbusterClip c = HulkbusterClip.get();
		for (boolean air : new boolean[] { false, true }) {
			HulkbusterClip.Frame f = c.play(c.track(true, air), c.length, null);
			h.assertTrue(f.closed, "the pilot is out of sight");
			float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
			for (HulkbusterClip.Quad q : c.quads) {
				if (q.skin() && f.bones[q.bone()] != null) {
					for (int i = 0; i < 4; i++) {
						float y = HulkbusterClip.apply(f.bones[q.bone()], q.pos()[i * 3], q.pos()[i * 3 + 1], q.pos()[i * 3 + 2])[1];
						low = Math.min(low, y);
						high = Math.max(high, y);
					}
				}
			}
			h.assertTrue(Math.abs(low) < 0.3f && high > 31.9f && high < 32.6f, "stands on the floor, 32 units tall: " + low + " .. " + high);
		}
		h.succeed();
	}
}
