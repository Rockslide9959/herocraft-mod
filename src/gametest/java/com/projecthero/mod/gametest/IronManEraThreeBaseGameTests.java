package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.SLOTS;
import static com.projecthero.mod.gametest.EraThreeTestKit.TYPES;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tap;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import java.util.List;

import com.projecthero.mod.armor.SuperheroArmorVisuals;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.ReleaseGate;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.SentryShiftC;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.fabricator.FabricationRecipe;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.fabricator.StarkFabricatorBlockEntity;
import com.projecthero.mod.ironman.fabricator.StarkFabricatorMenu;
import com.projecthero.mod.ironman.fabricator.StarkWorkbench;
import com.projecthero.mod.ironman.fabricator.SuitBuildTimes;
import com.projecthero.mod.ironman.gantry.StarkGantry;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.ui.IronManSuitPage;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/** v0.18.11 Era III: what every Sentry Age suit has in common -- the body, the gate, real materials, the Gantry, the calls. */
public class IronManEraThreeBaseGameTests implements FabricGameTest {
	@GameTest(template = EMPTY_STRUCTURE)
	public void everySuitHasItsOwnLookAndIsHeldBack(GameTestHelper h) {
		String before = "mark_8";
		for (String id : EraThree.SUITS) {
			EraThree.Def d = EraThree.def(id);
			var suit = IronManSuits.byId(id);
			IronManArmorItem chest = (IronManArmorItem) IronManItems.armor(id, ArmorItem.Type.CHESTPLATE);
			h.assertTrue(chest.suitId().equals(id) && id.equals(EraThree.look(id))
					&& SuperheroArmorVisuals.get(id).texture().getPath().equals("textures/armor/" + id + ".png"), id + ": its own id and look");
			h.assertTrue(suit.markNumber() == d.mark() && suit.maxIntegrity() == d.integrity() && suit.energyCapacity() == d.energy(), id + ": its numbers");
			h.assertTrue(before.equals(IronManItems.prerequisiteSuit(id)) && IronManItems.blueprintFor(id) != null, id + ": a blueprint after " + before);
			h.assertTrue(SentryShiftC.owns(id) && ArmourySpec.of(id) != null, id + ": Sentry Mode and the Armoury");
			for (int slot = 1; slot <= 6; slot++) {
				h.assertTrue(IronManComicKit.move(id, slot, false) != null, id + ": key " + slot);
			}
			h.assertTrue(!IronManSuitPage.moves(suit, IronManSuitPage.DEFAULT_KEYS).isEmpty(), id + ": its page");
			before = id;
		}
		ReleaseGate.forceForTests(false);
		try {
			for (String id : EraThree.SUITS) {
				// 2026-12-25 (user: "make sure nothing is held back"): the Sentry Age is public
				h.assertTrue(!EraThree.hidden(id) && IronManItems.visibleMarks().contains(id), id + ": a public install offers it");
				h.assertTrue(ReleaseGate.hiddenFeatureItems().stream().noneMatch(s -> s.is(IronManItems.blueprintFor(id))), id + ": JEI shows it there");
			}
		} finally {
			ReleaseGate.forceForTests(null);
		}
		h.succeed();
	}

	/** All four pieces of every suit, from the real recipe's materials, through the Workbench's own button. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void everySuitIsBuiltFromItsRealMaterials(GameTestHelper h) {
		BlockPos rel = new BlockPos(2, 1, 2);
		h.setBlock(rel, IronManBlocks.STARK_FABRICATOR.defaultBlockState());
		BlockPos abs = h.absolutePos(rel);
		ServerPlayer p = tony(h);
		h.setBlock(rel, IronManBlocks.STARK_FABRICATOR.defaultBlockState());
		p.moveTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() - 1.5);
		var be = (StarkFabricatorBlockEntity) h.getBlockEntity(rel);
		StarkFabricatorMenu menu = (StarkFabricatorMenu) be.createMenu(77, p.getInventory(), p);
		p.containerMenu = menu;
		TonyStark.markBuilt(p, IronManSuits.byId("mark_8"));
		for (String id : EraThree.SUITS) {
			h.assertTrue(StarkWorkbench.unlocked(StarkWorkbench.state(p), id), id + " unlocks once the suit before it is whole");
			p.getInventory().clearContent();
			p.getInventory().add(new ItemStack(IronManItems.BLANK_BLUEPRINT));
			for (int piece = 1; piece <= 4; piece++) {
				FabricationRecipe r = StarkWorkbench.recipe(id, piece);
				h.assertTrue(r != null, id + " piece " + piece + " has a recipe");
				for (FabricationRecipe.Input in : r.inputs()) {
					p.getInventory().add(new ItemStack(in.item(), in.count()));
				}
				menu.clickMenuButton(p, StarkWorkbench.buildButtonId(IronManItems.MARK_ORDER.indexOf(id), piece));
				h.assertTrue(be.running(), id + " piece " + piece + " starts");
				for (int t = 0; t < SuitBuildTimes.pieceTicks(r); t++) {
					StarkFabricatorBlockEntity.serverTick(h.getLevel(), abs, h.getLevel().getBlockState(abs), be);
				}
				ItemStack out = be.getItem(StarkFabricatorBlockEntity.OUTPUT_SLOT);
				h.assertTrue(out.is(IronManItems.armor(id, StarkWorkbench.pieceType(piece))), id + " piece " + piece + " made " + out);
				be.setItem(StarkFabricatorBlockEntity.OUTPUT_SLOT, ItemStack.EMPTY);
			}
			h.assertTrue(StarkWorkbench.owned(StarkWorkbench.state(p), id), id + " is whole");
		}
		leave(h, p);
		h.succeed();
	}

	/** The Stark Gantry fits an Era III suit from a rack, piece by piece, like any other. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void theGantryFitsAnEraThreeSuit(GameTestHelper h) {
		String id = EraThree.SENTINEL;
		BlockPos centre = new BlockPos(2, 1, 2), rack = new BlockPos(6, 2, 6);
		ServerPlayer p = tony(h);
		IronManGantryV0154GameTests.floor(h, centre);
		BlockPos c = h.absolutePos(centre);
		p.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 0f, 0f);
		h.setBlock(rack, IronManBlocks.IRON_MAN_SUIT_PLATFORM);
		var be = (IronManSuitPlatformBlockEntity) h.getBlockEntity(rack);
		be.bindTo(p.getUUID());
		for (ArmorItem.Type t : TYPES) {
			h.assertTrue(be.store(new ItemStack(IronManItems.armor(id, t))), "racked " + t.getName());
		}
		h.assertTrue(EraThree.SUITS.stream().allMatch(s -> StarkGantry.fits(s) != EraThree.HULKBUSTER.equals(s)), "the Gantry takes every Era III suit but the Hulkbuster V2");
		h.assertTrue(StarkGantry.beginEquip(p, h.absolutePos(rack)), "the Gantry starts");
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, id) && !IronManSuitUpManager.inTransition(p), "all four pieces on");
			leave(h, p);
		});
	}

	/** Two parked: H held lists both, and the one picked comes. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void holdCListsTheParkedSuitsAndThePickComes(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManSentryEntity a = park(h, p);
		wear(p, EraThree.WRAITH);
		IronManSentryEntity b = park(h, p);
		BlockPos away = h.absolutePos(new BlockPos(6, 2, 6));
		a.moveTo(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
		b.moveTo(away.getX() - 4.5, away.getY(), away.getZ() + 0.5);
		h.assertTrue(EraThreeCall.key(p, true) && !a.calledIn() && !b.calledIn(), "the press alone calls neither");
		h.assertTrue(com.projecthero.mod.ironman.suit.IronManSuitCall.hOptions(p).size() == 2, "both are on the list");
		EraThreeCall.callSuit(p, EraThree.SENTINEL);
		h.assertTrue(a.calledIn() && !b.calledIn(), "the one he picked");
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL) && !IronManSuitUpManager.inTransition(p), "worn");
			h.assertTrue(!b.isRemoved() && b.pieceCount() == 4, "the other still stands there");
			b.discard();
			leave(h, p);
		});
	}

	/** With Micro-Repeaters on, H still brings the parked suit in, whole, and nothing is left behind or doubled. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void cWithMicroRepeatersBringsTheParkedSuitToo(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.SENTINEL);
		IronManEnergy.setIntegrity(p, EraThree.SENTINEL, 1234f);
		IronManSentryEntity s = park(h, p);
		BlockPos away = h.absolutePos(new BlockPos(6, 2, 6));
		s.moveTo(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
		StarkGear.setGear(p, new ItemStack(IronManItems.MICRO_REPEATERS));
		EraThreeTestKit.tapH(p, false);
		h.succeedWhen(() -> {
			h.assertTrue(IronManArmor.wearingFullSuit(p, EraThree.SENTINEL) && !IronManSuitUpManager.inTransition(p), "worn");
			h.assertTrue(near(IronManEnergy.integrity(p, EraThree.SENTINEL), 1234), "with its integrity: " + IronManEnergy.integrity(p, EraThree.SENTINEL));
			h.assertTrue(s.isRemoved(), "none left standing");
			long loose = List.of(SLOTS).stream().filter(x -> p.getItemBySlot(x).getItem() instanceof IronManArmorItem).count();
			h.assertTrue(loose == 4 && p.getInventory().items.stream().noneMatch(i -> i.getItem() instanceof IronManArmorItem), "four pieces, no copies");
			leave(h, p);
		});
	}

	/** The Hulkbuster V2 is too big for the Micro-Repeaters: with them on, Veronica brings it all the same. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void withMicroRepeatersVeronicaStillBringsTheHulkbuster(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.HULKBUSTER);
		IronManSentryEntity s = park(h, p);
		StarkGear.setGear(p, new ItemStack(IronManItems.MICRO_REPEATERS));
		h.assertTrue(com.projecthero.mod.ironman.suit.IronManSuitCall.repeaterOptions(p).stream().anyMatch(o -> o.suitId().equals(EraThree.HULKBUSTER)), "on the hold-H list");
		EraThreeTestKit.tapH(p, false);
		h.assertTrue(com.projecthero.mod.ironman.suit.EraThreeCall.onItsWay(p) || s.isRemoved() || IronManArmor.wearingAnyIronMan(p), "H calls it");
		s.discard();
		leave(h, p);
		h.succeed();
	}
}
