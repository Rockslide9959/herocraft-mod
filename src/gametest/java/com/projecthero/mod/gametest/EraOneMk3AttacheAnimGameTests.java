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
import com.projecthero.mod.ironman.gantry.SuitFilm;
import com.projecthero.mod.ironman.suit.AttacheFilm;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.PortableDeploy;
import com.projecthero.mod.ironman.suit.PortableForm;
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
 * v0.17.7 (user) Mk III attache animations: the Shift+C fold hold (the Era II one) starts the fold on a synced visual-only
 * portable clock, which then plays by itself; the unfold moves each piece out of the case at its frame, out from the chest
 * (chest 13, legs + boots 22, helmet 38 of 60), and a cancel puts the worn pieces back into the case -- never a piece in two
 * places or none. Checks use windows a few ticks wide either side of each frame (CI ticks mock players at its own rate).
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
				&& PortableForms.MK3_ATTACHE_FOLD.beats().total() == EraOneAttache.FOLD_TICKS, "the same length as the logic");
		// v0.18.11 (user: "Use all the new iron man preview suitup animations in game"): about 6.5 s; the case opens round his feet with
		// the boots, the chest and the gauntlets in it, then the arms, the legs, the helmet and the faceplate last
		h.assertTrue(AttacheFilm.UP_TOTAL >= 120 && AttacheFilm.UP_TOTAL <= 140, "6 to 7 s on");
		// (user: "have legs start like half a second after the arms"): both at work at once
		int arms = AttacheFilm.tick(true, AttacheFilm.ARMS_FROM), legs = AttacheFilm.tick(true, AttacheFilm.LEGS_FROM);
		int armsDone = AttacheFilm.tick(true, AttacheFilm.ARMS_FROM + 5f * AttacheFilm.ARM_STEP + AttacheFilm.ARM_TAKES);
		h.assertTrue(Math.abs(legs - arms - 10) <= 1 && armsDone - legs >= 6, "the legs start 10 ticks after the arms, " + (legs - arms) + ", and run beside them, " + (armsDone - legs));
		PortableForm u = PortableForms.MK3_ATTACHE_UNFOLD;
		h.assertTrue(u.pieceOnAt(3) == u.pieceOnAt(1) && u.pieceOnAt(1) < u.pieceOnAt(2) && u.pieceOnAt(2) < u.pieceOnAt(0),
				"boots and chest, legs, helmet last");
		SuitFilm.Place at = new SuitFilm.Place();
		for (int part = 0; part <= SuitFilm.FACE; part++) {
			if (AttacheFilm.parts(part) == null) {
				h.assertTrue(part == SuitFilm.DOME || part == SuitFilm.HEAD || part == SuitFilm.FACE, "only the helmet closes in plates of its own");
				continue;
			}
			for (SuitFilm.Piece piece : AttacheFilm.parts(part)) {
				for (boolean own : new boolean[] { false, true }) {
					org.joml.Vector3f was = null;
					for (int t = 0; t <= AttacheFilm.UP_TOTAL; t++) {
						new AttacheFilm.Moment(true, t, own).place(piece, at);
						h.assertTrue(at.hidden || t > u.pieceOnAt(piece.slot()), piece.name + " shows at " + t + " before its armour is worn");
						org.joml.Vector3f now = !at.loose ? null : at.m.transformPosition(new org.joml.Vector3f(piece.c).div(16f));
						h.assertTrue(was == null || now == null || was.distance(now) < 0.45f, piece.name + " jumps at " + t);
						was = now;
					}
					h.assertTrue(at.home, piece.name + " is home at the end");
				}
				new AttacheFilm.Moment(false, 0, false).place(piece, at);
				h.assertTrue(at.home, piece.name + " starts at home coming off");
				new AttacheFilm.Moment(false, AttacheFilm.DOWN_FILM, false).place(piece, at);
				h.assertTrue(at.hidden, piece.name + " is in the case before he picks it up");
			}
		}
		// the helmet: nothing of it before it is worn, the faceplate last on and first off
		h.assertTrue(AttacheFilm.helmet(true, u.pieceOnAt(0), 1, 0f) <= 0f && AttacheFilm.face(true, AttacheFilm.tick(true, AttacheFilm.FACE_SHUT) - 5) <= 0f,
				"the helmet waits for its armour, the faceplate for the helmet");
		h.assertTrue(AttacheFilm.helmet(true, AttacheFilm.UP_TOTAL, 0, 1.8f) >= 1f && AttacheFilm.face(true, AttacheFilm.UP_TOTAL) >= 1f, "shut at the end");
		h.assertTrue(AttacheFilm.face(false, 0) >= 1f && AttacheFilm.face(false, 5) <= 0f && AttacheFilm.helmet(false, 14, 1, 0f) <= 0f, "and off again first");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
	public void unfoldPutsThePiecesOnStageByStage(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setIntegrity(p, MK3, 834f);
		ItemStack c = folded(h, p);
		h.assertTrue(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND), "right-click unfolds");
		IronManSuitFx fx = IronManSuitFx.of(p);
		h.assertTrue(fx.style() == IronManSuitFx.STYLE_PORTABLE && fx.portable()
				&& fx.poseKind() == PortableForms.poseKind(PortableForms.MK3_ATTACHE_UNFOLD, true), "the synced unfold clock");
		h.assertTrue(PortableDeploy.running(p) && IronManSuitPlatformBlockEntity.isFrozen(p), "held still, abilities locked");
		h.runAfterDelay(8, () -> {
			h.assertTrue(worn(p) == 0 && SuitcaseContents.nonEmpty(c).size() == 4, "nothing on yet while the case drops and opens");
		});
		PortableForm u = PortableForms.MK3_ATTACHE_UNFOLD;
		h.runAfterDelay(u.pieceOnAt(1) + 3, () -> {
			h.assertTrue(worn(p) == 0b1010, "the boots and the chest first, got " + Integer.toBinaryString(worn(p)));
			h.assertTrue(SuitcaseContents.nonEmpty(p.getMainHandItem()).size() == 2, "the rest still in the case");
			h.assertTrue(IronManSuitPlatformBlockEntity.isFrozen(p), "the stray-freeze release leaves it alone");
		});
		h.runAfterDelay(u.pieceOnAt(2) + 3, () -> h.assertTrue(worn(p) == 0b1110, "+ the legs, got " + Integer.toBinaryString(worn(p))));
		h.runAfterDelay(u.pieceOnAt(0) + 3, () -> {
			h.assertTrue(worn(p) == 0b1111 && EraOneAttache.unfolding(p), "all four on, the faceplate still to seal");
		});
		h.runAfterDelay(EraOneAttache.UNFOLD_TICKS + 5, () -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, MK3) && !EraOneAttache.unfolding(p), "done");
			h.assertTrue(p.getMainHandItem().isEmpty() && cases(p) == 0 && looseArmour(p) == 0, "the case is used up, no spares");
			h.assertTrue(Math.abs(IronManEnergy.integrity(p, MK3) - 834f) < 1f, "with the case's integrity");
			h.assertFalse(IronManSuitPlatformBlockEntity.isFrozen(p) || PortableDeploy.running(p), "free again");
			h.assertFalse(IronManSuitFx.of(p).poseKind() == PortableForms.poseKind(PortableForms.MK3_ATTACHE_UNFOLD, true),
					"the clock ended");
			leave(h, p);
			h.succeed();
		});
	}

	/** Boots, chest and legs are on, the helmet is not. */
	private static final int MID = PortableForms.MK3_ATTACHE_UNFOLD.pieceOnAt(2) + 4;

	/** v0.18.11 (user): H, or the case clicked again, skips to the end; a button held down since the first click does not. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void pressingAgainSkipsToTheEnd(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setIntegrity(p, MK3, 640f);
		folded(h, p);
		h.assertFalse(EraOneAttache.skip(p), "nothing to skip yet");
		h.assertTrue(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND), "unfolding");
		for (int t = 4; t <= 32; t += 4) {
			h.runAfterDelay(t, () -> h.assertFalse(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND) || !EraOneAttache.unfolding(p),
					"holding the button down skips nothing"));
		}
		h.runAfterDelay(45, () -> {
			h.assertTrue(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND), "a second click does");
			h.assertTrue(IronManArmor.wearingFullSuit(p, MK3) && !EraOneAttache.unfolding(p), "all of it on at once");
			h.assertTrue(p.getMainHandItem().isEmpty() && cases(p) == 0 && looseArmour(p) == 0, "the case is used up, no spares");
			h.assertTrue(Math.abs(IronManEnergy.integrity(p, MK3) - 640f) < 1f, "with the case's integrity");
			h.assertFalse(IronManSuitPlatformBlockEntity.isFrozen(p) || PortableDeploy.running(p), "free again");
			folded(h, p);
			h.assertTrue(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND), "again");
		});
		h.runAfterDelay(55, () -> {
			com.projecthero.mod.ironman.ability.IronManHKey.press(p, false);
			com.projecthero.mod.ironman.ability.IronManHKey.release(p, false);
			h.assertTrue(IronManArmor.wearingFullSuit(p, MK3) && !EraOneAttache.unfolding(p), "H skips too");
			h.assertFalse(com.projecthero.mod.ironman.IronManFaceplate.isOpen(p), "and is not also the helmet key");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void sneakingMidUnfoldPutsEveryPieceBack(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setIntegrity(p, MK3, 777f);
		folded(h, p);
		h.assertTrue(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND), "unfolding");
		h.runAfterDelay(MID, () -> {
			h.assertTrue(worn(p) == 0b1110, "three pieces on by then, got " + Integer.toBinaryString(worn(p)));
			p.setShiftKeyDown(true);
		});
		h.runAfterDelay(MID + 4, () -> {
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

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void switchingItemMidUnfoldRestoresTheCase(GameTestHelper h) {
		ServerPlayer p = tony(h);
		p.getInventory().selected = 0;
		folded(h, p);
		h.assertTrue(EraOneAttache.beginUnfold(p, InteractionHand.MAIN_HAND), "unfolding");
		h.runAfterDelay(MID, () -> {
			h.assertTrue(worn(p) == 0b1110, "chest, legs + boots on");
			p.getInventory().selected = 4; // scrolled away
		});
		h.runAfterDelay(MID + 4, () -> {
			h.assertFalse(EraOneAttache.unfolding(p) || IronManArmor.wearingAnyIronMan(p), "cancelled, nothing worn");
			ItemStack c = p.getInventory().items.get(0);
			h.assertTrue(c.is(IronManItems.STARK_ATTACHE) && SuitcaseContents.nonEmpty(c).size() == 4, "back in the same case");
			h.assertTrue(cases(p) == 1 && looseArmour(p) == 0, "no dupe");
			leave(h, p);
			h.succeed();
		});
	}

	/**
	 * v0.17.7 (user) round 2: "make it work similar to the other suit folds where player shifts and holds C for like 1 or 2
	 * seconds and then the animation happens instead of the player having to hold c". Letting go before the fold hold is done
	 * does nothing; once it is done the fold plays by itself with the keys released, and packs the case at its end.
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
	public void foldHoldCompletesThenTheFoldPlaysByItself(GameTestHelper h) {
		ServerPlayer p = tony(h);
		int kind = PortableForms.poseKind(PortableForms.MK3_ATTACHE_FOLD, false);
		int hold = PortableDeploy.FOLD_HOLD_TICKS;
		h.assertTrue(EraOneEject.holdTicks(MK3) == hold && EraOneEject.holdTicks("mark_4") == EraOneEject.HOLD_TICKS,
				"the Mk III uses the Era II fold hold, the eject keeps its 3 s");
		p.setShiftKeyDown(true);
		IronManEraOne.ejectKey(p, IronManSuits.byId(MK3), true);
		h.runAfterDelay(hold / 2, () -> {
			h.assertTrue(EraOneEject.holding(p) && !EraOneAttache.foldAnimating(p), "holding, nothing playing yet");
			IronManEraOne.ejectKey(p, IronManSuits.byId(MK3), false); // let go before the hold is done
		});
		h.runAfterDelay(hold + 4, () -> {
			h.assertFalse(EraOneAttache.foldAnimating(p) || EraOneEject.holding(p), "released early = nothing happens");
			h.assertTrue(IronManSuitFx.of(p).poseKind() != kind && IronManArmor.wearingFullSuit(p, MK3), "the suit stays on");
			IronManEraOne.ejectKey(p, IronManSuits.byId(MK3), true); // hold again, all the way
		});
		final int t1 = hold + 4;
		h.runAfterDelay(t1 + hold + 3, () -> {
			IronManSuitFx fx = IronManSuitFx.of(p);
			h.assertTrue(EraOneAttache.foldAnimating(p) && fx.poseKind() == kind && fx.style() == IronManSuitFx.STYLE_PORTABLE,
					"the completed hold starts the fold clock");
			h.assertTrue(fx.poseTicks() == EraOneAttache.FOLD_TICKS + EraOneAttache.FOLD_END_HOLD, "the fold plus the end beat");
			h.assertTrue(IronManSuitPlatformBlockEntity.isFrozen(p) && PortableDeploy.running(p), "held still, abilities locked");
			// let go of everything: it keeps going
			IronManEraOne.ejectKey(p, IronManSuits.byId(MK3), false);
			p.setShiftKeyDown(false);
		});
		h.runAfterDelay(t1 + hold + 3 + 20, () -> {
			h.assertTrue(EraOneAttache.foldAnimating(p), "still folding with C and Shift released");
			h.assertTrue(IronManArmor.wearingFullSuit(p, MK3), "still worn part way (the texels fold, the pieces stay)");
			IronManEraOne.ejectKey(p, IronManSuits.byId(MK3), true); // a fresh press mid-fold changes nothing
			IronManEraOne.ejectKey(p, IronManSuits.byId(MK3), false);
		});
		final int t2 = t1 + hold + EraOneAttache.FOLD_TICKS + 6;
		h.runAfterDelay(t2, () -> {
			h.assertFalse(EraOneAttache.foldAnimating(p) || IronManArmor.wearingAnyIronMan(p), "folded at the end");
			ItemStack c = p.getMainHandItem();
			h.assertTrue(c.is(IronManItems.STARK_ATTACHE) && SuitcaseContents.nonEmpty(c).size() == 4, "the case in the hand");
			h.assertFalse(IronManSuitPlatformBlockEntity.isFrozen(p), "free to move");
		});
		h.runAfterDelay(t2 + EraOneAttache.FOLD_END_HOLD + 4, () -> {
			h.assertTrue(IronManSuitFx.of(p).poseAge(p.level().getGameTime(), 0f) < 0f, "and then the clock is over");
			h.assertTrue(cases(p) == 1 && looseArmour(p) == 0, "one case, no spare pieces");
			leave(h, p);
			h.succeed();
		});
	}

	/** v0.18.11: H skips the fold too, and a second tap does not call the next suit. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void pressingHSkipsTheFold(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraOneAttache.beginFold(p), "the fold starts");
		h.runAfterDelay(20, () -> {
			for (int i = 0; i < 2; i++) {
				com.projecthero.mod.ironman.ability.IronManHKey.press(p, false);
				com.projecthero.mod.ironman.ability.IronManHKey.release(p, false);
			}
			h.assertFalse(EraOneAttache.foldAnimating(p) || IronManArmor.wearingAnyIronMan(p) || IronManSuitPlatformBlockEntity.isFrozen(p), "folded, free");
			h.assertTrue(p.getMainHandItem().is(IronManItems.STARK_ATTACHE) && cases(p) == 1 && looseArmour(p) == 0, "one case in the hand");
			leave(h, p);
			h.succeed();
		});
	}

	/** A fold stopped part way (death / logout / dimension change) leaves the suit on: nothing packed, nothing lost. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void abortedFoldLeavesTheSuitOn(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraOneAttache.beginFold(p), "the fold starts");
		h.assertFalse(EraOneAttache.beginFold(p), "not twice");
		h.runAfterDelay(20, () -> {
			EraOneAttache.abortFold(p);
			h.assertFalse(EraOneAttache.foldAnimating(p) || IronManSuitPlatformBlockEntity.isFrozen(p), "stopped, free");
			h.assertTrue(IronManArmor.wearingFullSuit(p, MK3) && cases(p) == 0 && looseArmour(p) == 0, "the suit is still on, once");
			h.assertFalse(IronManSuitFx.of(p).poseKind() == PortableForms.poseKind(PortableForms.MK3_ATTACHE_FOLD, false),
					"the clock ended");
			leave(h, p);
			h.succeed();
		});
	}
}
