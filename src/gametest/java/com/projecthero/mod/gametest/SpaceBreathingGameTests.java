package com.projecthero.mod.gametest;

import java.util.ArrayList;

import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.zord.MegazordEntity;
import com.projecthero.mod.dinocharge.zord.ZordEntity;
import com.projecthero.mod.dinocharge.zord.Zords;
import com.projecthero.mod.rogue.Rogue;
import com.projecthero.mod.rogue.RogueState;
import com.projecthero.mod.rogue.RogueSteal;
import com.projecthero.mod.space.oxygen.SpaceLifeSupport;
import com.projecthero.mod.space.oxygen.SpaceOxygen;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * v0.18.8: more powers breathe in space. Adam Warlock is immune ("Sealed"); Rogue is immune only while she holds a vacuum-proof stolen
 * power ("Absorbed"), and loses it when the borrowed power runs out; a Ranger on their Zord, or aboard the Megazord, is in a sealed
 * cabin ("Zord cabin"). GameTestServer has no space dimension, so this asks the rules and the HUD label directly.
 */
public class SpaceBreathingGameTests implements FabricGameTest {
	private static ServerPlayer player(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void adamWarlockNeverNeedsAir(GameTestHelper h) {
		ServerPlayer p = player(h);
		h.assertTrue(SpaceLifeSupport.of(p) == SpaceLifeSupport.Kind.NONE, "a plain player needs air");
		h.assertTrue(AdamWarlock.grant(p), "the grant works");
		h.assertTrue(SpaceLifeSupport.ownImmunePower(p) && SpaceLifeSupport.of(p) == SpaceLifeSupport.Kind.IMMUNE, "Adam Warlock is immune");
		SpaceOxygen.Step s = SpaceOxygen.step(0.5f, 0, 1f, SpaceLifeSupport.of(p), false, 0);
		h.assertTrue(s.lungs() >= 0.5f && s.supply() == SpaceOxygen.Supply.SEALED, "no air used in vacuum");
		h.assertTrue(SpaceOxygen.label(p, s.supply(), null) == SpaceOxygen.Supply.SEALED, "the HUD says Sealed");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void rogueBreathesOnlyWhileSheHoldsAVacuumProofPower(GameTestHelper h) {
		ServerPlayer p = player(h);
		h.assertTrue(Rogue.grant(p), "she becomes Rogue");
		h.assertTrue(SpaceLifeSupport.of(p) == SpaceLifeSupport.Kind.NONE, "Rogue on her own needs air");
		RogueSteal.give(p, "mob/strength", "");
		h.assertTrue(!SpaceLifeSupport.rogueAbsorbed(p), "a mob's strength is no help in vacuum");

		RogueSteal.give(p, "hero/kryptonian", "Clark");
		h.assertTrue(SpaceLifeSupport.rogueAbsorbed(p) && SpaceLifeSupport.of(p) == SpaceLifeSupport.Kind.IMMUNE, "a Kryptonian's power seals her");
		h.assertTrue(!SpaceLifeSupport.ownImmunePower(p), "but not on her own");
		SpaceOxygen.Step s = SpaceOxygen.step(0.5f, 0, 1f, SpaceLifeSupport.of(p), false, 0);
		h.assertTrue(s.lungs() >= 0.5f, "no air used while she holds it");
		h.assertTrue(SpaceOxygen.label(p, s.supply(), null) == SpaceOxygen.Supply.ABSORBED, "the HUD says Absorbed");

		// the borrowed power runs out: back on her own lungs
		RogueState st = Rogue.peek(p).copy();
		long now = h.getLevel().getGameTime();
		ArrayList<RogueState.Borrowed> out = new ArrayList<>();
		for (RogueState.Borrowed b : st.borrowed) {
			out.add(new RogueState.Borrowed(b.id(), b.from(), now - 1, b.uses()));
		}
		st.borrowed = out;
		p.setAttached(RogueState.STATE, st);
		h.assertTrue(!SpaceLifeSupport.rogueAbsorbed(p) && SpaceLifeSupport.of(p) == SpaceLifeSupport.Kind.NONE, "lost when the power ends");

		// a vacuum-proof psyche, kept for good, keeps her breathing
		h.assertTrue(RogueSteal.keep(p, "hero/nova", "Nova"), "she keeps Nova's power");
		h.assertTrue(SpaceLifeSupport.rogueAbsorbed(p), "a kept Nova psyche seals her");

		// every listed steal exists (a renamed id would silently stop working)
		for (String id : SpaceLifeSupport.ROGUE_SPACE_STEALS) {
			h.assertTrue(RogueSteal.byId(id) != null, "stealable: " + id);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ridingYourZordIsASealedCabin(GameTestHelper h) {
		ServerPlayer p = DinoChargeGameTests.ranger(h, Energem.RED_ENERGEM);
		h.assertTrue(!Zords.sealedCabin(p) && SpaceOxygen.shelter(p) == null, "on foot: no cabin");
		ZordEntity z = Zords.summon(p);
		h.assertTrue(z != null, "the Zord comes");
		z.setState(ZordEntity.STATE_ACTIVE);
		if (p.getVehicle() != z) {
			h.assertTrue(Zords.mount(p, z), "climbs on");
		}
		h.assertTrue(Zords.sealedCabin(p), "riding: sealed");
		h.assertTrue(SpaceOxygen.shelter(p) == SpaceOxygen.Supply.ZORD_CABIN, "the HUD says Zord cabin");
		h.assertTrue(SpaceOxygen.label(p, SpaceOxygen.Supply.AIR, SpaceOxygen.shelter(p)) == SpaceOxygen.Supply.ZORD_CABIN, "the cabin's label wins");
		Zords.dismount(p);
		h.assertTrue(p.getVehicle() == null && !Zords.sealedCabin(p) && SpaceOxygen.shelter(p) == null, "climbed off: air again");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "space_breathing_megazord", timeoutTicks = 300)
	public void aboardTheMegazordIsASealedCabin(GameTestHelper h) {
		ServerPlayer a = DinoChargeGameTests.ranger(h, Energem.BLUE_ENERGEM);
		ZordEntity mine = Zords.summon(a);
		h.assertTrue(mine != null, "the Zord comes");
		mine.setState(ZordEntity.STATE_ACTIVE);
		h.assertTrue(Zords.spawnDemoZords(a) == 4, "the four demo Zords");
		for (ZordEntity z : h.getLevel().getEntitiesOfClass(ZordEntity.class, a.getBoundingBox().inflate(40))) {
			z.setState(ZordEntity.STATE_ACTIVE);
		}
		Zords.callFormation(a);
		MegazordEntity mz = Zords.megazordOf(a);
		h.assertTrue(mz != null, "the Megazord forms");
		h.runAfterDelay(MegazordEntity.FORM_TICKS + 4, () -> {
			if (a.getVehicle() != mz) {
				a.startRiding(mz, true);
			}
			h.assertTrue(a.getVehicle() == mz, "the pilot is aboard");
			h.assertTrue(Zords.sealedCabin(a) && SpaceOxygen.shelter(a) == SpaceOxygen.Supply.ZORD_CABIN, "the Megazord's cockpit is sealed");
			a.stopRiding();
			h.assertTrue(!Zords.sealedCabin(a), "off it: air again");
			h.succeed();
		});
	}
}
