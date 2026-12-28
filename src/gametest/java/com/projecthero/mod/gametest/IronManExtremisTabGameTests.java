package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.extremis.ExtremisPlates;
import com.projecthero.mod.ironman.extremis.Undersheath;
import com.projecthero.mod.ironman.gear.StarkGear;
import com.projecthero.mod.ironman.gear.StarkGearLayout;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.HouseParty;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.ui.IronManUiLayout;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user): the inner suit's double jump, dash and colour, the Extremis page, the House Party without its gear, and the plates going on. */
public class IronManExtremisTabGameTests implements FabricGameTest {
	private static ServerPlayer tony(GameTestHelper h, boolean virus) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		if (virus) {
			Extremis.give(p);
		}
		return p;
	}

	private static void done(GameTestHelper h, ServerPlayer p) {
		h.getLevel().getServer().getPlayerList().remove(p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void onceMoreInTheAirAndOnlyOnce(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		p.setOnGround(false);
		h.assertFalse(Undersheath.airJump(p), "not without the inner suit");
		Undersheath.set(p, true);
		h.runAfterDelay(Undersheath.OUT_TICKS + 4, () -> {
			p.setOnGround(true);
			h.assertFalse(Undersheath.airJump(p), "not from the ground");
			p.setOnGround(false);
			p.fallDistance = 20f;
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
			h.assertFalse(Undersheath.airJump(p), "not with wings on");
			p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			h.assertTrue(Undersheath.airJump(p) && p.fallDistance == 0f, "once, and nothing from before it counts");
			p.fallDistance = 5f;
			h.assertTrue(!Undersheath.airJump(p) && p.fallDistance == 5f, "not twice");
			Extremis.tick(p);
			h.assertFalse(Undersheath.airJump(p), "nor later in the same air");
			p.setOnGround(true);
			Extremis.tick(p);
			p.setOnGround(false);
			h.assertTrue(Undersheath.airJump(p), "again once he has stood");
			Vec3 up = Undersheath.airJump(new Vec3(0.2, -1.5, 0));
			h.assertTrue(up.y == Undersheath.AIR_JUMP && up.x > 0.2, "up, however fast he fell");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void theDashGoesAheadNotUp(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		Undersheath.set(p, true);
		h.runAfterDelay(Undersheath.OUT_TICKS + 4, () -> {
			p.setXRot(-80f); // looking up
			p.setOnGround(true);
			AbilityRouter.handleInput(p, AbilitySlot.SLOT_3.number(), true);
			Vec3 v = p.getDeltaMovement();
			h.assertTrue(v.horizontalDistance() > 1.5 && v.y < 0.9, "ahead: " + v);
			h.assertTrue(TonyStark.abilityCooldownRemaining(p, EraFour.EXTREMIS, Undersheath.DASH_KEY) > 0, "with its own cooldown");
			p.setDeltaMovement(Vec3.ZERO);
			AbilityRouter.handleInput(p, AbilitySlot.SLOT_3.number(), true);
			h.assertTrue(p.getDeltaMovement().horizontalDistance() < 0.1, "not at once again");
			done(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theColourIsKeptAndSeenByEveryone(GameTestHelper h) {
		ServerPlayer p = tony(h, false);
		Undersheath.paint(p, 0x2F62B8);
		h.assertTrue(Undersheath.colour(p) == Undersheath.GOLD, "nothing to paint without the virus");
		Extremis.give(p);
		h.assertTrue(Undersheath.colour(p) == Undersheath.GOLD, "gold to begin with");
		Undersheath.paint(p, 0x2F62B8);
		h.assertTrue(Undersheath.colour(p) == 0x2F62B8, "blue");
		h.assertTrue(Undersheath.COLOUR.isPersistent() && Undersheath.COLOUR.copyOnDeath() && Undersheath.COLOUR.isSynced(), "saved, through death, and told to everyone");
		Undersheath.paint(p, 0x7F000000);
		h.assertTrue(Undersheath.colour(p) == Undersheath.GOLD, "no colour at all is gold");
		Undersheath.paint(p, 0x000000);
		h.assertTrue(Undersheath.colour(p) == 0, "black is a colour");
		Undersheath.paint(p, Undersheath.GOLD);
		h.assertFalse(p.hasAttached(Undersheath.COLOUR), "back to gold");
		done(h, p);
	}

	private static String t(GameTestHelper h, String key) {
		h.assertTrue(Language.getInstance().has(key), "no text for " + key);
		return Language.getInstance().getOrDefault(key);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theExtremisPageFits(GameTestHelper h) {
		String k = "screen.projecthero.stark_gear.extremis";
		int room = StarkGearLayout.TAB_RIGHT_W - 2 * StarkGearLayout.PAD;
		h.assertTrue(8 + IronManUiLayout.approxWidth(t(h, "screen.projecthero.stark_gear.title")) + 20 + IronManUiLayout.approxWidth(t(h, k)) < StarkGearLayout.W - 116, "both names in the title bar");
		h.assertTrue(StarkGearLayout.COLOURS.length * StarkGearLayout.SWATCH_STEP <= room && StarkGearLayout.BAR_W > 80, "the colours and the bars");
		h.assertTrue(StarkGearLayout.TAB_LIST_Y + 6 * 9 < StarkGearLayout.H - 6, "room for the list");
		h.assertTrue(IronManUiLayout.approxWidth(t(h, k + ".colour")) <= room, "the heading");
		h.assertTrue(IronManUiLayout.approxWidth(t(h, k + ".gold")) <= StarkGearLayout.TAB_LEFT_W - 14, "back to gold");
		for (String s : List.of("party", "party_wait", "party_end")) {
			h.assertTrue(IronManUiLayout.approxWidth(t(h, "screen.projecthero.suit_call." + s).replace("%s", "15")) <= StarkGearLayout.TAB_LEFT_W - 14, "its button: " + s);
		}
		for (StarkGearLayout.Colour c : StarkGearLayout.COLOURS) {
			h.assertTrue(StarkGearLayout.colourName(c.rgb()).equals(c.id()) && IronManUiLayout.approxWidth(t(h, k + ".colour." + c.id())) <= room - 92, "colour " + c.id());
		}
		h.assertTrue(IronManUiLayout.approxWidth(t(h, k + ".colour." + StarkGearLayout.colourName(0x123456))) <= room - 92, "one of his own");
		for (String[] ids : new String[][] { StarkGearLayout.PASSIVES, StarkGearLayout.ABILITIES }) {
			for (String id : ids) {
				t(h, k + "." + id + ".name");
				h.assertTrue(IronManUiLayout.wrapLines(t(h, k + "." + id), room - 6, IronManUiLayout::approxWidth) <= 6, "short: " + id);
			}
		}
		h.succeed();
	}

	/** Started with the virus alone; a cut link stops the start, not the party. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theVirusStartsAHousePartyWithoutTheGear(GameTestHelper h) {
		ServerPlayer p = EraThreeTestKit.suited(h, EraThree.SENTINEL);
		IronManSentryEntity s = EraThreeTestKit.park(h, p);
		h.assertTrue(!HouseParty.mayHold(p) && HouseParty.start(p) == 0 && !HouseParty.running(p), "nothing without the gear or the virus");
		Extremis.give(p);
		Extremis.emp(p);
		h.assertTrue(HouseParty.mayHold(p) && !HouseParty.mayStart(p) && HouseParty.start(p) == 0, "not while the link is cut");
		TonyStark.triggerCooldown(p, EraFour.EXTREMIS, "extremis_cut", 1); // (over in a moment)
		h.runAfterDelay(4, () -> {
			h.assertTrue(StarkGear.gear(p).isEmpty() && HouseParty.start(p) == 1 && HouseParty.running(p), "it is on, with no gear");
			Extremis.emp(p);
		});
		h.runAfterDelay(14, () -> {
			h.assertTrue(HouseParty.running(p), "it goes on while the link is cut");
			HouseParty.press(p);
			h.assertTrue(!HouseParty.running(p) && HouseParty.wait(p) > HouseParty.COOLDOWN - 100, "ended by him, with the usual wait");
			s.discard();
			EraThreeTestKit.leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void anExtremisThatStandsSomewhereComesToThePartyToo(GameTestHelper h) {
		h.assertTrue(com.projecthero.mod.ironman.entity.SentrySend.kind(EraFour.EXTREMIS), "a suit like the others when nobody wears it");
		h.succeed();
	}

	/** The four pieces are on him while the plates are still coming, and there are never more than four. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void theArmourIsWornWhileItsPlatesFly(GameTestHelper h) {
		ServerPlayer p = tony(h, true);
		for (ArmorItem.Type type : new ArmorItem.Type[] { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS }) {
			p.getInventory().add(new ItemStack(IronManItems.armor(EraFour.EXTREMIS, type)));
		}
		IronManSuitUpManager.beginSuitUp(p, EraFour.EXTREMIS);
		h.assertTrue(IronManArmor.wearingFullSuit(p, EraFour.EXTREMIS) && ExtremisPlates.running(p) && IronManSuitUpManager.inTransition(p), "worn, and still coming");
		h.assertTrue(p.getInventory().items.stream().allMatch(ItemStack::isEmpty), "none left in his pack");
		int[] step = { 0 };
		h.onEachTick(() -> {
			if (step[0] == 0 && !ExtremisPlates.running(p)) {
				step[0] = 1;
				h.assertFalse(IronManSuitUpManager.inTransition(p), "all shut");
				IronManSuitUpManager.beginSuitDown(p, EraFour.EXTREMIS);
				h.assertTrue(IronManArmor.wearingFullSuit(p, EraFour.EXTREMIS) && ExtremisPlates.running(p), "worn until the last one is off");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(step[0] == 1 && !IronManArmor.wearingAnyIronMan(p) && !p.hasAttached(ExtremisPlates.CLIP), "off him");
			h.assertTrue(p.getInventory().items.stream().filter(i -> !i.isEmpty()).count() == 4, "four in his pack");
			h.getLevel().getServer().getPlayerList().remove(p);
		});
	}
}
