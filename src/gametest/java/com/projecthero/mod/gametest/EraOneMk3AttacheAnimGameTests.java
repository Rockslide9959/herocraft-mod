package com.projecthero.mod.gametest;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.EraOneAttache;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.item.SuitcaseContents;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.PortableDeploy;
import com.projecthero.mod.ironman.suit.PortableForms;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * v0.17.7 (user) Mk III attache animations: the fold rides the 3 s Shift+C hold on a synced visual-only portable clock, the
 * unfold moves each piece out of the case at its frame (boots 14, legs 18, chest 30, helmet 48 of 60), and a cancel puts the
 * worn pieces back into the case -- never a piece in two places or none. Checks use windows a few ticks wide either side of
 * each frame (CI ticks mock players at its own rate).
 */
public class EraOneMk3AttacheAnimGameTests implements FabricGameTest {
	private static final String MK3 = EraOneMk3Moves.SUIT;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };

	private static ServerPlayer tony(GameTestHelper h) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setOnGround(true);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(MK3, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, MK3);
		IronManEnergy.setIntegrity(p, MK3, IronManEnergy.maxIntegrity(MK3));
		IronManEnergy.setEnergy(p, MK3, IronManEnergy.capacity(MK3));
		return p;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		EraOneAttache.cancel(p, false);
		IronManSuitPlatformBlockEntity.setFrozen(p, false);
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		}
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	/** Mask of Mk III pieces worn (bit 0 helmet .. 3 boots). */
	private static int worn(ServerPlayer p) {
		int m = 0;
		for (int i = 0; i < 4; i++) {
			if (IronManArmor.isPieceWorn(p, SLOTS[i], MK3)) {
				m |= 1 << i;
			}
		}
		return m;
	}

	/** Loose armour pieces + cases anywhere in the inventory / hands (not the armour slots). */
	private static int looseArmour(ServerPlayer p) {
		int n = 0;
		for (ItemStack s : p.getInventory().items) {
			if (s.getItem() instanceof IronManArmorItem) {
				n += s.getCount();
			}
		}
		return n + (p.getOffhandItem().getItem() instanceof IronManArmorItem ? 1 : 0);
	}

	private static int cases(ServerPlayer p) {
		int n = 0;
		for (ItemStack s : p.getInventory().items) {
			if (s.is(IronManItems.STARK_ATTACHE)) {
				n++;
			}
		}
		return n;
	}

	/** Fold now (no hold) and hand back the case in the main hand. */
	private static ItemStack folded(GameTestHelper h, ServerPlayer p) {
		EraOneEject.ejectSuit(p);
		ItemStack c = p.getMainHandItem();
		h.assertTrue(c.is(IronManItems.STARK_ATTACHE) && SuitcaseContents.nonEmpty(c).size() == 4, "folded into a full case");
		return c;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void attacheFormsAreVisualOnly(GameTestHelper h) {
		h.assertTrue(PortableForms.byId(MK3) == null && PortableForms.byItem(IronManItems.STARK_ATTACHE) == null,
				"the Mk III has no real portable form (C / Shift+C / packing never see it)");
		h.assertFalse(PortableForms.all().contains(PortableForms.MK3_ATTACHE_UNFOLD)
				|| PortableForms.all().contains(PortableForms.MK3_ATTACHE_FOLD), "not listed as portable forms");
		int up = PortableForms.poseKind(PortableForms.MK3_ATTACHE_UNFOLD, true);
		int down = PortableForms.poseKind(PortableForms.MK3_ATTACHE_FOLD, false);
		h.assertTrue(PortableForms.byPoseKind(up) == PortableForms.MK3_ATTACHE_UNFOLD
				&& PortableForms.byPoseKind(down) == PortableForms.MK3_ATTACHE_FOLD, "their pose kinds carry them to every viewer");
		h.assertTrue(PortableForms.MK3_ATTACHE_UNFOLD.beats().total() == EraOneAttache.UNFOLD_TICKS
				&& PortableForms.MK3_ATTACHE_FOLD.beats().total() == EraOneEject.HOLD_TICKS, "3 s each, as the logic");
		h.assertTrue(PortableForms.MK3_ATTACHE_UNFOLD.pieceOnAt(3) < PortableForms.MK3_ATTACHE_UNFOLD.pieceOnAt(2)
				&& PortableForms.MK3_ATTACHE_UNFOLD.pieceOnAt(2) < PortableForms.MK3_ATTACHE_UNFOLD.pieceOnAt(1)
				&& PortableForms.MK3_ATTACHE_UNFOLD.pieceOnAt(1) < PortableForms.MK3_ATTACHE_UNFOLD.pieceOnAt(0),
				"boots, legs, chest, helmet last");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void unfoldPutsThePiecesOnStageByStage(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setIntegrity(p, MK3, 1234f);
		ItemStack c = folded(h, p);
		h.assertTrue(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND), "right-click unfolds");
		IronManSuitFx fx = IronManSuitFx.of(p);
		h.assertTrue(fx.style() == IronManSuitFx.STYLE_PORTABLE && fx.portable()
				&& fx.poseKind() == PortableForms.poseKind(PortableForms.MK3_ATTACHE_UNFOLD, true), "the synced unfold clock");
		h.assertTrue(PortableDeploy.running(p) && IronManSuitPlatformBlockEntity.isFrozen(p), "held still, abilities locked");
		h.runAfterDelay(9, () -> {
			h.assertTrue(worn(p) == 0 && SuitcaseContents.nonEmpty(c).size() == 4, "nothing on yet while the case is set down");
		});
		h.runAfterDelay(24, () -> {
			h.assertTrue(worn(p) == 0b1100, "boots + legs on, got " + Integer.toBinaryString(worn(p)));
			h.assertTrue(SuitcaseContents.nonEmpty(p.getMainHandItem()).size() == 2, "the rest still in the case");
			h.assertTrue(IronManSuitPlatformBlockEntity.isFrozen(p), "the stray-freeze release leaves it alone");
		});
		h.runAfterDelay(40, () -> h.assertTrue(worn(p) == 0b1110, "+ the chest, got " + Integer.toBinaryString(worn(p))));
		h.runAfterDelay(54, () -> {
			h.assertTrue(worn(p) == 0b1111 && EraOneAttache.unfolding(p), "all four on, the faceplate still to seal");
		});
		h.runAfterDelay(EraOneAttache.UNFOLD_TICKS + 5, () -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, MK3) && !EraOneAttache.unfolding(p), "done");
			h.assertTrue(p.getMainHandItem().isEmpty() && cases(p) == 0 && looseArmour(p) == 0, "the case is used up, no spares");
			h.assertTrue(Math.abs(IronManEnergy.integrity(p, MK3) - 1234f) < 1f, "with the case's integrity");
			h.assertFalse(IronManSuitPlatformBlockEntity.isFrozen(p) || PortableDeploy.running(p), "free again");
			h.assertFalse(IronManSuitFx.of(p).poseKind() == PortableForms.poseKind(PortableForms.MK3_ATTACHE_UNFOLD, true),
					"the clock ended");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void sneakingMidUnfoldPutsEveryPieceBack(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setIntegrity(p, MK3, 777f);
		folded(h, p);
		h.assertTrue(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND), "unfolding");
		h.runAfterDelay(36, () -> {
			h.assertTrue(worn(p) == 0b1110, "three pieces on at 1.8 s, got " + Integer.toBinaryString(worn(p)));
			p.setShiftKeyDown(true);
		});
		h.runAfterDelay(40, () -> {
			p.setShiftKeyDown(false);
			h.assertFalse(EraOneAttache.unfolding(p), "cancelled");
			h.assertTrue(worn(p) == 0 && !IronManArmor.wearingAnyIronMan(p), "every piece came back off");
			ItemStack c = p.getMainHandItem();
			h.assertTrue(c.is(IronManItems.STARK_ATTACHE) && SuitcaseContents.nonEmpty(c).size() == 4, "the case holds all four again");
			h.assertTrue(cases(p) == 1 && looseArmour(p) == 0, "one case, no loose pieces: no dupe, nothing lost");
			h.assertTrue(Math.abs(IronManEnergy.stackIntegrity(EraOneAttache.reference(c), MK3) - 777f) < 1f, "integrity kept");
			h.assertFalse(IronManSuitPlatformBlockEntity.isFrozen(p), "free to move");
			h.assertTrue(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND), "and it unfolds again");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void switchingItemMidUnfoldRestoresTheCase(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.getInventory().selected = 0;
		folded(h, p);
		h.assertTrue(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND), "unfolding");
		h.runAfterDelay(24, () -> {
			h.assertTrue(worn(p) == 0b1100, "boots + legs on");
			p.getInventory().selected = 4; // scrolled away
		});
		h.runAfterDelay(28, () -> {
			h.assertFalse(EraOneAttache.unfolding(p) || IronManArmor.wearingAnyIronMan(p), "cancelled, nothing worn");
			ItemStack c = p.getInventory().items.get(0);
			h.assertTrue(c.is(IronManItems.STARK_ATTACHE) && SuitcaseContents.nonEmpty(c).size() == 4, "back in the same case");
			h.assertTrue(cases(p) == 1 && looseArmour(p) == 0, "no dupe");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
	public void foldAnimationRidesTheShiftCHold(GameTestHelper h) {
		ServerPlayer p = tony(h);
		int kind = PortableForms.poseKind(PortableForms.MK3_ATTACHE_FOLD, false);
		p.setShiftKeyDown(true);
		IronManEraOne.ejectKey(p, IronManSuits.byId(MK3), true);
		h.runAfterDelay(3, () -> {
			IronManSuitFx fx = IronManSuitFx.of(p);
			h.assertTrue(EraOneAttache.foldAnimating(p) && fx.poseKind() == kind && fx.style() == IronManSuitFx.STYLE_PORTABLE,
					"the hold starts the fold clock");
			h.assertTrue(fx.poseTicks() == EraOneEject.HOLD_TICKS + EraOneAttache.FOLD_END_HOLD, "the hold plus the end beat");
		});
		h.runAfterDelay(30, () -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, MK3), "still worn half way (the texels fold, the pieces stay)");
			IronManEraOne.ejectKey(p, IronManSuits.byId(MK3), false); // let go early
		});
		h.runAfterDelay(33, () -> {
			h.assertFalse(EraOneAttache.foldAnimating(p), "let go = no fold");
			h.assertTrue(IronManSuitFx.of(p).poseKind() != kind && IronManArmor.wearingFullSuit(p, MK3), "the suit is whole again");
			IronManEraOne.ejectKey(p, IronManSuits.byId(MK3), true); // hold again, all the way
		});
		h.runAfterDelay(33 + EraOneEject.HOLD_TICKS + 4, () -> {
			h.assertFalse(IronManArmor.wearingAnyIronMan(p), "folded at the end of the hold");
			ItemStack c = p.getMainHandItem();
			h.assertTrue(c.is(IronManItems.STARK_ATTACHE) && SuitcaseContents.nonEmpty(c).size() == 4, "the case in the hand");
			IronManSuitFx fx = IronManSuitFx.of(p);
			h.assertTrue(fx.poseKind() == kind && fx.poseAge(p.level().getGameTime(), 0f) >= 0f,
					"the clock runs on a moment (the case drops into the hand for every viewer)");
		});
		h.runAfterDelay(33 + EraOneEject.HOLD_TICKS + 4 + EraOneAttache.FOLD_END_HOLD + 4, () -> {
			h.assertTrue(IronManSuitFx.of(p).poseAge(p.level().getGameTime(), 0f) < 0f, "and then it is over");
			h.assertTrue(cases(p) == 1 && looseArmour(p) == 0, "one case, no spare pieces");
			p.setShiftKeyDown(false);
			leave(h, p);
			h.succeed();
		});
	}
}
