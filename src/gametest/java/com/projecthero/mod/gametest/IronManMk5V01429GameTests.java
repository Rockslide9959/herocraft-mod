package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManAbilities;
import com.projecthero.mod.ironman.ability.IronManAbilityManager;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.item.SuitcaseContents;
import com.projecthero.mod.ironman.suit.IronManMk5Suitcase;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;

/** v0.14.29: the Mark 5 rework -- stats, kit, instant repulsor, the suitcase fold / build, C never deploys it. */
public class IronManMk5V01429GameTests implements FabricGameTest {
	/** v0.16.1: the suit the briefcase (the old Mark V Suitcase item) carries -- the Mark 2. */
	private static final String BRIEFCASE = IronManSuitUpManager.BRIEFCASE_SUIT;
	private static final ArmorItem.Type[] TYPES = {
			ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };

	private static ServerPlayer player(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		return p;
	}

	private static void wear(ServerPlayer p, String suitId) {
		for (ArmorItem.Type t : TYPES) {
			p.setItemSlot(IronManSuitUpManager.slotFor(t), new ItemStack(IronManItems.armor(suitId, t)));
		}
		TonyStark.setActiveSuit(p, suitId);
	}

	/** Ticks the staged sequence to its end; returns how many ticks it took. */
	private static int runSequence(ServerPlayer p) {
		int n = 0;
		for (; n < 400 && IronManSuitUpManager.inTransition(p); n++) {
			IronManSuitUpManager.tick(p);
		}
		return n;
	}

	private static int caseSlot(ServerPlayer p) {
		var items = p.getInventory().items;
		for (int i = 0; i < items.size(); i++) {
			if (items.get(i).is(IronManItems.MARK_V_SUITCASE)) {
				return i;
			}
		}
		return -1;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk5StoreFoldsIntoACaseInTheMainHand(GameTestHelper h) {
		ServerPlayer p = player(h);
		wear(p, BRIEFCASE); // v0.16.1: the briefcase carries the Mark 2
		IronManEnergy.setIntegrity(p, BRIEFCASE, 456f);
		p.getInventory().selected = 2;
		// v0.16.7 (user) Era II: plain C no longer folds the Mk VI -- HOLD Shift+C does (PortableDeploy)
		IronManAbilityManager.handle(p, AbilitySlot.SLOT_6, true); // plain C
		IronManAbilityManager.handle(p, AbilitySlot.SLOT_6, false);
		h.assertFalse(IronManSuitUpManager.inTransition(p), "plain C only says to hold Shift+C");
		p.setShiftKeyDown(true);
		IronManAbilityManager.handle(p, AbilitySlot.SLOT_6, true); // Shift+C, held
		long t0 = p.level().getGameTime();
		com.projecthero.mod.ironman.suit.PortableDeploy.holdTick(p, t0 + com.projecthero.mod.ironman.suit.PortableDeploy.FOLD_HOLD_TICKS);
		p.setShiftKeyDown(false);
		// v0.17.7 Mk VI round (user): the worn Mk VI no longer folds into the briefcase on Shift+C (its picker's Suitcase is the attache);
		// the briefcase fold itself still exists for an existing briefcase
		h.assertFalse(IronManSuitUpManager.inTransition(p), "Shift+C held: no briefcase fold any more");
		h.assertTrue(com.projecthero.mod.ironman.suit.PortableDeploy.fold(p, BRIEFCASE), "the briefcase fold still runs when called");
		h.assertTrue(IronManSuitUpManager.inTransition(p), "the fold runs");
		h.assertTrue(TonyStark.state(p).transitionTotal == com.projecthero.mod.ironman.suit.PortableForms.MK6_BRIEFCASE.beats().total(),
				"v0.16.7: the fold is the briefcase deploy backwards");
		h.assertTrue(IronManArmor.wearingFullSuit(p, BRIEFCASE), "the pieces stay on until the fold ends");
		runSequence(p);
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), "folded away");
		h.assertTrue(p.getInventory().items.get(2).is(IronManItems.MARK_V_SUITCASE), "the case lands in the empty main hand");
		for (int i = 0; i < p.getInventory().items.size(); i++) {
			h.assertFalse(p.getInventory().items.get(i).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem,
					"no loose pieces in the inventory");
		}
		ItemStack c = p.getInventory().items.get(2);
		h.assertTrue(SuitcaseContents.nonEmpty(c).size() == 4, "the case holds all four pieces");
		h.assertTrue(Math.abs(IronManEnergy.stackIntegrity(c, BRIEFCASE) - 456f) < 1f, "and the suit's integrity");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk5CaseGoesToHotbarThenInventoryThenFeet(GameTestHelper h) {
		ServerPlayer p = player(h);
		var items = p.getInventory().items;
		p.getInventory().selected = 0;
		items.set(0, new ItemStack(Items.STONE));
		items.set(1, new ItemStack(Items.STONE));
		h.assertTrue(IronManSuitUpManager.placeSuitcase(p, new ItemStack(IronManItems.MARK_V_SUITCASE)) == 2,
				"busy hand -> the first free hotbar slot");
		for (int i = 0; i < 9; i++) {
			items.set(i, new ItemStack(Items.STONE));
		}
		h.assertTrue(IronManSuitUpManager.placeSuitcase(p, new ItemStack(IronManItems.MARK_V_SUITCASE)) == 9,
				"full hotbar -> the first free inventory slot");
		for (int i = 0; i < 36; i++) {
			items.set(i, new ItemStack(Items.STONE));
		}
		h.assertTrue(IronManSuitUpManager.placeSuitcase(p, new ItemStack(IronManItems.MARK_V_SUITCASE)) == -1,
				"full inventory -> dropped");
		h.assertTrue(!h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(p.blockPosition()).inflate(3),
				e -> e.getItem().is(IronManItems.MARK_V_SUITCASE)).isEmpty(), "at the player's feet, never lost");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cNeverDeploysTheMk5(GameTestHelper h) {
		// v0.16.1: the briefcase suit is the Mark 2 now -- C never deploys it from loose pieces or its case
		ServerPlayer p = player(h);
		for (ArmorItem.Type t : TYPES) {
			p.getInventory().add(new ItemStack(IronManItems.armor(BRIEFCASE, t)));
		}
		ItemStack packed = new ItemStack(IronManItems.MARK_V_SUITCASE); // a legacy case = a whole briefcase suit
		p.getInventory().add(packed);
		h.assertFalse(IronManSuitCall.autoEquipInventorySuit(p), "plain C ignores the Mark 2 pieces and its case");
		h.assertFalse(IronManSuitUpManager.inTransition(p), "nothing started");
		h.assertTrue(IronManSuitCall.assemblableSuits(p).stream().noneMatch(o -> o.suitId().equals(BRIEFCASE)),
				"the Sneak+C picker never lists the Mark 2");
		h.assertFalse(IronManSuitUpManager.beginSuitUp(p, BRIEFCASE), "no inventory suit-up path for the Mark 2");
		h.succeed();
	}

	/** v0.16.1: the Mark 5 is the Stealth armour now -- a normal suit that plain C puts on from the pack. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void cPutsOnTheStealthMarkFive(GameTestHelper h) {
		ServerPlayer p = player(h);
		for (ArmorItem.Type t : TYPES) {
			p.getInventory().add(new ItemStack(IronManItems.armor("mark_v", t)));
		}
		// v0.16.7 (user): the Era I Mk V Stealth goes on only in a Stark Gantry -- plain C just says so
		h.assertTrue(IronManSuitCall.autoEquipInventorySuit(p), "plain C answers (the Gantry message)");
		h.assertFalse(IronManSuitUpManager.inTransition(p), "no suit-up starts off a Gantry");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rightClickTheCaseDeploysTheMkSix(GameTestHelper h) {
		ServerPlayer p = player(h);
		p.getInventory().selected = 0;
		p.getInventory().items.set(0, new ItemStack(IronManItems.MARK_V_SUITCASE));
		IronManItems.MARK_V_SUITCASE.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
		h.assertTrue(IronManSuitUpManager.inTransition(p) && IronManSuitUpManager.assembling(p), "right-click starts the build");
		// v0.16.7 (user) Era II: the Mk VI briefcase drops, flips open and the suit climbs on boots first (PortableDeploy)
		var form = com.projecthero.mod.ironman.suit.PortableForms.MK6_BRIEFCASE;
		h.assertTrue(TonyStark.state(p).transitionTotal == form.beats().total(), "the briefcase deploy clock");
		IronManSuitFx fx = IronManSuitFx.of(p);
		h.assertTrue(fx.poseKind() == com.projecthero.mod.ironman.suit.PortableForms.poseKind(form, true)
				&& fx.style() == IronManSuitFx.STYLE_PORTABLE, "the portable pose + style");
		for (int i = 0; i < form.pieceOnAt(3) - 1; i++) {
			IronManSuitUpManager.tick(p);
		}
		h.assertTrue(p.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "the case is still dropping / opening");
		IronManSuitUpManager.tick(p);
		h.assertTrue(IronManArmor.isPieceWorn(p, EquipmentSlot.FEET, BRIEFCASE) && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
				&& p.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "the boots go on first");
		h.assertTrue(IronManSuitUpManager.blockedWhileAssembling(p, true), "abilities stay locked while it builds");
		runSequence(p);
		h.assertTrue(IronManArmor.wearingFullSuit(p, BRIEFCASE), "the whole Mark 2 is on (v0.16.1: the briefcase suit)");
		h.assertTrue(caseSlot(p) < 0, "the case is used up");
		h.succeed();
	}

	/** v0.15.8, user request: chest top on, chest builds, arms down to the hands, legs down to the feet, helmet up from the back, faceplate last. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void mk5AssemblyOrderChestArmsLegsHeadFaceplate(GameTestHelper h) {
		int[] order = { IronManMk5Suitcase.S_CHEST_TOP, IronManMk5Suitcase.S_CHEST, IronManMk5Suitcase.S_ARMS,
				IronManMk5Suitcase.S_LEGS, IronManMk5Suitcase.S_HELMET, IronManMk5Suitcase.S_FACEPLATE };
		for (int i = 1; i < order.length; i++) {
			h.assertTrue(IronManMk5Suitcase.appear(order[i], 0f) >= IronManMk5Suitcase.appear(order[i - 1], 1f) - 0.01f,
					"stage " + order[i] + " starts once the one before is done");
			h.assertTrue(IronManMk5Suitcase.appear(order[i], 1f) > IronManMk5Suitcase.appear(order[i], 0f) || i == 0,
					"stage " + order[i] + " builds over a window");
		}
		h.assertTrue(IronManMk5Suitcase.appear(IronManMk5Suitcase.S_CHEST_TOP, 0f) >= IronManMk5Suitcase.HOLD_TICKS,
				"the case is held out before the chest goes on");
		h.assertTrue(IronManMk5Suitcase.appear(IronManMk5Suitcase.S_FACEPLATE, 1f) <= IronManMk5Suitcase.UP_TICKS,
				"the faceplate closes inside the 7 s");
		// every piece is in its slot before its first texel shows, and the head before the helmet starts
		h.assertTrue(IronManMk5Suitcase.upStart(1) <= IronManMk5Suitcase.appear(IronManMk5Suitcase.S_CHEST_TOP, 0f)
				&& IronManMk5Suitcase.upStart(2) <= IronManMk5Suitcase.appear(IronManMk5Suitcase.S_LEGS, 0f)
				&& IronManMk5Suitcase.upStart(3) <= IronManMk5Suitcase.appear(IronManMk5Suitcase.S_LEGS, 0f)
				&& IronManMk5Suitcase.upStart(0) <= IronManMk5Suitcase.appear(IronManMk5Suitcase.S_HELMET, 0f), "slot before texels");
		// the fold is the exact reverse
		h.assertTrue(IronManMk5Suitcase.frame(false, 10f) == IronManMk5Suitcase.UP_TICKS - 10f
				&& IronManMk5Suitcase.frame(true, 10f) == 10f, "suit-down frames run backwards");
		h.assertTrue(IronManMk5Suitcase.downStart(0) < IronManMk5Suitcase.downStart(2)
				&& IronManMk5Suitcase.downStart(2) == IronManMk5Suitcase.downStart(3)
				&& IronManMk5Suitcase.downStart(3) < IronManMk5Suitcase.downStart(1), "fold order: head, legs, chest");
		for (float age : new float[] { 5f, 25f, 60f, 90f, 115f, 130f }) {
			float[] up = IronManMk5Suitcase.pose(true, age);
			float[] down = IronManMk5Suitcase.pose(false, IronManMk5Suitcase.UP_TICKS - age);
			h.assertTrue(java.util.Arrays.equals(up, down), "the fold pose mirrors the build at " + age);
		}
		// pose: case held out (both arms forward), pressed to the chest, then arms out while the arms build
		float[] hold = IronManMk5Suitcase.pose(true, 10f);
		float[] chest = IronManMk5Suitcase.pose(true, 40f);
		float[] spread = IronManMk5Suitcase.pose(true, 65f);
		h.assertTrue(hold[1] < -0.5f && hold[4] < -0.5f, "both arms forward holding the case");
		h.assertTrue(chest[1] < -1.2f && chest[4] < -1.2f, "hands on the chest while the chest builds");
		h.assertTrue(spread[3] > 1.2f && spread[6] < -1.2f, "arms out to the side while they build");
		h.assertTrue(IronManMk5Suitcase.caseScale(true, 10f) == 1f && IronManMk5Suitcase.caseScale(true, 40f) == 0f
				&& IronManMk5Suitcase.caseScale(false, 139f) > 0.9f, "case drawn while held, gone once it is the chestplate");
		h.succeed();
	}
}
