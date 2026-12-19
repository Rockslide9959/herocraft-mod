package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.Rangers;
import com.projecthero.mod.dinocharge.zord.MegazordEntity;
import com.projecthero.mod.dinocharge.zord.ZordCombat;
import com.projecthero.mod.dinocharge.zord.ZordEntity;
import com.projecthero.mod.dinocharge.zord.ZordMoves;
import com.projecthero.mod.dinocharge.zord.Zords;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;

/**
 * v0.18.7: the rideable Zords and the Megazord -- Shift + hold Z summons and mounts, a dismiss costs 2 minutes and a wreck 5, the
 * Megazord forms only from three or more Zords and splits back into them. Step sizes, not elapsed totals.
 * v0.18.7 review: a formation drafts every Zord within 30 blocks, so each Megazord test runs in a batch of its own -- side by
 * side they took the other tests' Zords (shiftHoldZSummonsAndMounts lost its T-Rex).
 */
public class DinoZordGameTests implements FabricGameTest {
	private static ZordEntity summoned(GameTestHelper helper, ServerPlayer p) {
		ZordEntity z = Zords.summon(p);
		helper.assertTrue(z != null, "the Zord comes");
		helper.assertTrue(Zords.zordOf(p) == z, "it is theirs");
		return z;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void shiftHoldZSummonsAndMounts(GameTestHelper helper) {
		ServerPlayer p = DinoChargeGameTests.ranger(helper, Energem.RED_ENERGEM);
		long t0 = helper.getLevel().getGameTime();
		// Shift + Z pressed: the hold starts, nothing comes yet
		helper.assertTrue(Zords.handleKey(p, AbilitySlot.SLOT_4, true, true), "Shift+Z is taken by the hold");
		helper.assertTrue(Rangers.state(p).val(Zords.V_ZHOLD) == t0, "the hold starts now");
		helper.assertTrue(Zords.zordOf(p) == null, "not before the hold fills");
		// fill the hold
		Rangers.setVal(p, Zords.V_ZHOLD, t0 - Zords.HOLD_TICKS);
		Zords.tick(p);
		ZordEntity z = Zords.zordOf(p);
		helper.assertTrue(z != null && z.kind() == Energem.RED_ENERGEM.zord, "the T-Rex Zord arrives");
		helper.assertTrue(Rangers.state(p).val(Zords.V_ZHOLD) == -1L, "the hold is spent until Z is let go");
		Zords.tick(p);
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(ZordEntity.class, p.getBoundingBox().inflate(20)).size() == 1, "only one");
		helper.assertTrue(z.state() == ZordEntity.STATE_ARRIVING, "it is arriving");
		helper.runAfterDelay(ZordEntity.MOUNT_AT + 4, () -> {
			helper.assertTrue(p.getVehicle() == z, "the Ranger climbs on");
			helper.assertTrue(ZordEntity.ridden(p) == z, "riding it");
			helper.assertTrue(z.getMaxHealth() == (float) ZordEntity.maxHealthOf(z.kind()), "its own health");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aDismissCostsTwoMinutesAWreckFive(GameTestHelper helper) {
		ServerPlayer p = DinoChargeGameTests.ranger(helper, Energem.BLUE_ENERGEM);
		ZordEntity z = summoned(helper, p);
		z.setState(ZordEntity.STATE_ACTIVE);
		long now = helper.getLevel().getGameTime();
		Zords.dismiss(z, true, false);
		helper.assertTrue(z.state() == ZordEntity.STATE_DISMISSING, "it goes home");
		helper.assertTrue(Zords.zordOf(p) == null, "no Zord out");
		long readyAt = Rangers.state(p).val(Zords.V_READY);
		helper.assertTrue(readyAt - now == Zords.DISMISS_COOLDOWN, "2 minutes: " + (readyAt - now));
		helper.assertTrue(Zords.summon(p) == null, "not while it cools down");
		// cooled down: a second Zord, wrecked this time
		Rangers.edit(p, s -> s.vals.remove(Zords.V_READY));
		ZordEntity z2 = summoned(helper, p);
		z2.setState(ZordEntity.STATE_ACTIVE);
		long now2 = helper.getLevel().getGameTime();
		Zombie zombie = helper.spawn(EntityType.ZOMBIE, new net.minecraft.core.BlockPos(2, 2, 2));
		z2.hurt(helper.getLevel().damageSources().mobAttack(zombie), 10000f);
		helper.assertTrue(z2.state() == ZordEntity.STATE_WRECKED, "it is wrecked");
		helper.assertTrue(Rangers.state(p).val(Zords.V_READY) - now2 == Zords.WRECK_COOLDOWN, "5 minutes");
		helper.assertTrue(Zords.WRECK_COOLDOWN == 6000 && Zords.DISMISS_COOLDOWN == 2400, "the user's numbers");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ridersAreNeverHurtTheZordIs(GameTestHelper helper) {
		ServerPlayer p = DinoChargeGameTests.ranger(helper, Energem.GREEN_ENERGEM);
		ZordEntity z = summoned(helper, p);
		z.setState(ZordEntity.STATE_ACTIVE);
		helper.assertTrue(Zords.mount(p, z), "climbs on");
		Zombie zombie = helper.spawn(EntityType.ZOMBIE, new net.minecraft.core.BlockPos(2, 2, 2));
		float hp = p.getHealth(), zhp = z.getHealth();
		p.hurt(helper.getLevel().damageSources().mobAttack(zombie), 8f);
		helper.assertTrue(p.getHealth() == hp, "the Ranger is not hurt");
		helper.assertTrue(z.getHealth() < zhp, "the Zord takes it");
		float before = z.getHealth();
		z.hurt(helper.getLevel().damageSources().playerAttack(p), 50f);
		helper.assertTrue(z.getHealth() == before, "its own Ranger cannot hurt it");
		// Shift+V climbs off, a right-click (mount) back on
		helper.assertTrue(Zords.handleKey(p, AbilitySlot.SLOT_5, true, true), "Shift+V is taken");
		helper.assertTrue(p.getVehicle() == null, "climbed off");
		helper.assertTrue(Zords.zordOf(p) == z && z.isActive(), "the Zord waits");
		helper.assertTrue(Zords.mount(p, z), "and back on");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void zordHitsFollowThorsBands(GameTestHelper helper) {
		// v0.18.7 A tier (user: "put zords up to A tier like shazam and cyborg instead"): 50, the Final Strike 60
		helper.assertTrue(ZordMoves.MAX_HIT == 50f && ZordMoves.MAX_HIT_FINAL == 60f, "50, the Final Strike 60");
		for (float[] row : new float[][] { ZordMoves.DAMAGE[0], ZordMoves.DAMAGE[1], ZordMoves.DAMAGE[2], ZordMoves.DAMAGE[3], ZordMoves.DAMAGE[4] }) {
			for (float d : row) {
				helper.assertTrue(d <= 40f, "every Zord move within 40 (Shazam's ultimate)");
			}
		}
		helper.assertTrue(ZordMoves.MZ_DAMAGE[ZordMoves.MZ_FINAL] > 40f && ZordMoves.MZ_DAMAGE[ZordMoves.MZ_FINAL] <= 60f, "only the Final Strike passes 40");
		ServerPlayer p = DinoChargeGameTests.ranger(helper, Energem.RED_ENERGEM);
		Zombie zombie = helper.spawn(EntityType.ZOMBIE, new net.minecraft.core.BlockPos(2, 2, 2));
		helper.assertTrue(ZordCombat.scaled(p, zombie, 500f, ZordCombat.TIER_MOVE) == 50f, "capped at 50");
		helper.assertTrue(ZordCombat.scaled(p, zombie, 500f, ZordCombat.TIER_FINAL) == ZordMoves.MAX_HIT_FINAL, "the Final Strike's cap");
		helper.succeed();
	}

	/** Three Rangers in a squad, each with their Zord out: one call forms the Megazord; two are not enough; a split gives them back. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "dino_megazord_1", timeoutTicks = 300)
	public void theMegazordNeedsThreeAndSplits(GameTestHelper helper) {
		ServerPlayer a = DinoChargeGameTests.ranger(helper, Energem.RED_ENERGEM);
		ServerPlayer b = DinoChargeGameTests.ranger(helper, Energem.BLUE_ENERGEM);
		ServerPlayer c = DinoChargeGameTests.ranger(helper, Energem.PINK_ENERGEM);
		SquadManager squads = SquadManager.get(helper.getLevel().getServer());
		Squad squad = squads.create("dz" + a.getUUID().toString().substring(0, 8), a.getUUID());
		squads.addMember(squad, b.getUUID());
		squads.addMember(squad, c.getUUID());
		try {
			ZordEntity za = summoned(helper, a);
			ZordEntity zb = summoned(helper, b);
			za.setState(ZordEntity.STATE_ACTIVE);
			zb.setState(ZordEntity.STATE_ACTIVE);
			Zords.callFormation(a);
			helper.assertTrue(Zords.megazordOf(a) == null, "two Zords are not enough");
			ZordEntity zc = summoned(helper, c);
			zc.setState(ZordEntity.STATE_ACTIVE);
			helper.assertTrue(Zords.formationCandidates(a, za).size() == 3, "three in range");
			Zords.callFormation(a);
			MegazordEntity mz = Zords.megazordOf(a);
			helper.assertTrue(mz != null, "the Megazord forms");
			helper.assertTrue(mz.isPilot(a), "the caller pilots");
			helper.assertTrue(Zords.megazordOf(b) == mz && Zords.megazordOf(c) == mz, "the others are in it");
			helper.assertTrue(Zords.zordOf(a) == null && za.state() == ZordEntity.STATE_MERGING, "the Zords merge into it");
			helper.assertTrue(mz.members().size() == 3, "three members");
			helper.assertTrue(mz.formation() == com.projecthero.mod.dinocharge.zord.MegazordFormation.TRI_STEGO, "Red, Blue and Pink make Tri-Stego");
			helper.runAfterDelay(MegazordEntity.FORM_TICKS + 4, () -> {
				helper.assertTrue(mz.isActive(), "formed");
				helper.assertTrue(a.getVehicle() == mz, "the pilot is aboard");
				Zords.split(mz, true);
				helper.assertTrue(mz.state() == MegazordEntity.STATE_SPLITTING, "it splits");
				List<ServerPlayer> all = List.of(a, b, c);
				for (ServerPlayer p : all) {
					helper.assertTrue(Zords.zordOf(p) != null && Zords.megazordOf(p) == null, "each Ranger has their Zord back");
				}
				helper.assertTrue(Rangers.state(a).val(Zords.V_READY) <= helper.getLevel().getGameTime(), "no cooldown for a split");
				squads.disband(squad);
				helper.succeed();
			});
		} catch (RuntimeException e) {
			squads.disband(squad);
			throw e;
		}
	}

	/** v0.18.8: the four formations -- which can form from which Zords, and the V-tap cycle (your own Zord always in it). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theFormationsAreThreeZordsWithYoursInIt(GameTestHelper helper) {
		java.util.EnumSet<com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind> all = java.util.EnumSet.allOf(com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind.class);
		var TREX = com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind.TREX;
		var PARA = com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind.PARA;
		var TRICERA = com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind.TRICERA;
		var STEGO = com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind.STEGO;
		var RAPTOR = com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind.RAPTOR;
		for (com.projecthero.mod.dinocharge.zord.MegazordFormation f : com.projecthero.mod.dinocharge.zord.MegazordFormation.values()) {
			helper.assertTrue(f.left != f.right && f.left != TREX && f.right != TREX, f.id + ": the T-Rex body and two different arms");
		}
		helper.assertTrue(com.projecthero.mod.dinocharge.zord.MegazordFormation.pick(all, TREX, 0) == com.projecthero.mod.dinocharge.zord.MegazordFormation.TRI_STEGO, "Tri-Stego is the default");
		helper.assertTrue(com.projecthero.mod.dinocharge.zord.MegazordFormation.next(all, TREX, 0) == com.projecthero.mod.dinocharge.zord.MegazordFormation.STEGO_RAPTOR, "a tap cycles on");
		helper.assertTrue(com.projecthero.mod.dinocharge.zord.MegazordFormation.pick(all, PARA, 0) == com.projecthero.mod.dinocharge.zord.MegazordFormation.PARA_RAPTOR, "the Para Ranger's Zord is always in it");
		helper.assertTrue(com.projecthero.mod.dinocharge.zord.MegazordFormation.next(all, PARA, 2) == com.projecthero.mod.dinocharge.zord.MegazordFormation.PARA_STEGO
				&& com.projecthero.mod.dinocharge.zord.MegazordFormation.next(all, PARA, 3) == com.projecthero.mod.dinocharge.zord.MegazordFormation.PARA_RAPTOR, "and cycles only through its own");
		helper.assertTrue(com.projecthero.mod.dinocharge.zord.MegazordFormation.possibleFrom(all, TRICERA).size() == 1, "only Tri-Stego uses the Tricera");
		helper.assertTrue(com.projecthero.mod.dinocharge.zord.MegazordFormation.pick(java.util.EnumSet.of(STEGO, RAPTOR, PARA), STEGO, 0) == null, "no T-Rex, no Megazord");
		helper.assertTrue(com.projecthero.mod.dinocharge.zord.MegazordFormation.pick(java.util.EnumSet.of(TREX, TRICERA, RAPTOR), TREX, 0) == null, "Tricera + Raptor is no formation");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "dino_megazord_2", timeoutTicks = 300)
	public void aDestroyedMegazordCostsEveryoneFiveMinutes(GameTestHelper helper) {
		ServerPlayer a = DinoChargeGameTests.ranger(helper, Energem.BLACK_ENERGEM);
		ZordEntity mine = summoned(helper, a);
		mine.setState(ZordEntity.STATE_ACTIVE);
		helper.assertTrue(Zords.spawnDemoZords(a) == 4, "the four demo Zords");
		for (ZordEntity z : helper.getLevel().getEntitiesOfClass(ZordEntity.class, a.getBoundingBox().inflate(40))) {
			z.setState(ZordEntity.STATE_ACTIVE);
		}
		Zords.callFormation(a);
		MegazordEntity mz = Zords.megazordOf(a);
		// v0.18.8 (user: "all 5 Zords never combine at once"): Black's Para Zord with the T-Rex and the nearest other arm -- three
		helper.assertTrue(mz != null && mz.members().size() == 3, "three, never five");
		helper.assertTrue(mz.formation() == com.projecthero.mod.dinocharge.zord.MegazordFormation.PARA_RAPTOR, "the first formation with the Para Zord in it");
		helper.runAfterDelay(MegazordEntity.FORM_TICKS + 4, () -> {
			long now = helper.getLevel().getGameTime();
			Zombie zombie = helper.spawn(EntityType.ZOMBIE, new net.minecraft.core.BlockPos(2, 2, 2));
			mz.hurt(helper.getLevel().damageSources().mobAttack(zombie), 100000f);
			helper.assertTrue(mz.state() == MegazordEntity.STATE_DESTROYED, "destroyed");
			helper.assertTrue(Rangers.state(a).val(Zords.V_READY) - now == Zords.WRECK_COOLDOWN, "5 minutes");
			helper.assertTrue(Zords.megazordOf(a) == null && Zords.zordOf(a) == null, "nothing left out");
			helper.succeed();
		});
	}

	/** Forms a demo Megazord for {@code a} (their Zord + two of the four demo Zords, v0.18.8); call after their Zord is out and active. */
	private static MegazordEntity demoMegazord(GameTestHelper helper, ServerPlayer a) {
		helper.assertTrue(Zords.spawnDemoZords(a) == 4, "the four demo Zords");
		for (ZordEntity z : helper.getLevel().getEntitiesOfClass(ZordEntity.class, a.getBoundingBox().inflate(40))) {
			if (z.state() == ZordEntity.STATE_ARRIVING) {
				z.setState(ZordEntity.STATE_ACTIVE);
			}
		}
		Zords.callFormation(a);
		MegazordEntity mz = Zords.megazordOf(a);
		helper.assertTrue(mz != null, "the Megazord forms");
		return mz;
	}

	/**
	 * v0.18.7 review: a split and a new formation must not bring the moves back. The cooldowns used to live only on the entities,
	 * so splitting and forming again (about 13 s) reset the Final Strike and every Zord finisher.
	 */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "dino_megazord_3", timeoutTicks = 400)
	public void aSplitKeepsTheCooldowns(GameTestHelper helper) {
		ServerPlayer a = DinoChargeGameTests.ranger(helper, Energem.RED_ENERGEM);
		ZordEntity mine = summoned(helper, a);
		mine.setState(ZordEntity.STATE_ACTIVE);
		mine.setCooldown(ZordMoves.FINISHER, 600);
		long finisherAt = mine.readyAt(ZordMoves.FINISHER);
		MegazordEntity mz = demoMegazord(helper, a);
		helper.runAfterDelay(MegazordEntity.FORM_TICKS + 4, () -> {
			helper.assertTrue(mz.isActive(), "formed");
			mz.setCooldown(ZordMoves.MZ_FINAL, ZordMoves.MZ_COOLDOWN[ZordMoves.MZ_FINAL]);
			long finalAt = mz.readyAt(ZordMoves.MZ_FINAL);
			Zords.split(mz, true);
			ZordEntity back = Zords.zordOf(a);
			helper.assertTrue(back != null && back != mine, "a new T-Rex Zord after the split");
			helper.assertTrue(back.readyAt(ZordMoves.FINISHER) == finisherAt, "the finisher is still cooling down");
			back.setState(ZordEntity.STATE_ACTIVE);
			MegazordEntity again = demoMegazord(helper, a);
			helper.assertTrue(again != mz, "a second Megazord");
			helper.assertTrue(again.readyAt(ZordMoves.MZ_FINAL) == finalAt, "the Final Strike is still cooling down");
			helper.assertTrue(again.cooldownLeft(ZordMoves.MZ_FINAL) > 0, "not ready");
			helper.succeed();
		});
	}

	/** v0.18.8: a V tap aboard switches an arm between weapon and hand; alone with demo Zords the pilot switches both. One second per switch. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "dino_megazord_6", timeoutTicks = 300)
	public void aVTapSwitchesTheArms(GameTestHelper helper) {
		ServerPlayer a = DinoChargeGameTests.ranger(helper, Energem.RED_ENERGEM);
		ZordEntity mine = summoned(helper, a);
		mine.setState(ZordEntity.STATE_ACTIVE);
		MegazordEntity mz = demoMegazord(helper, a);
		helper.runAfterDelay(MegazordEntity.FORM_TICKS + 4, () -> {
			helper.assertTrue(!mz.armHand(true) && !mz.armHand(false), "it forms with both weapons out");
			if (a.getVehicle() != mz) {
				a.startRiding(mz, true);
			}
			helper.assertTrue(Zords.handleKey(a, AbilitySlot.SLOT_5, true, false), "V is the Megazord's");
			helper.assertTrue(mz.armHand(true) && mz.armHand(false), "no arm Rangers aboard: the pilot switches both to hands");
			Zords.handleKey(a, AbilitySlot.SLOT_5, false, false);
			Zords.handleKey(a, AbilitySlot.SLOT_5, true, false);
			helper.assertTrue(mz.armHand(true) && mz.armHand(false), "not again mid-fold");
			Zords.handleKey(a, AbilitySlot.SLOT_5, false, false);
		});
		helper.runAfterDelay(MegazordEntity.FORM_TICKS + 4 + MegazordEntity.ARM_SWITCH_TICKS + 2, () -> {
			Zords.handleKey(a, AbilitySlot.SLOT_5, true, false);
			helper.assertTrue(!mz.armHand(true) && !mz.armHand(false), "back to weapons after the fold");
			helper.succeed();
		});
	}

	/** v0.18.7 review: a split hands back Zords as hurt as the Megazord was (it used to heal them, and dodge the 5-minute wreck). */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "dino_megazord_4", timeoutTicks = 300)
	public void aSplitBringsTheDamageBack(GameTestHelper helper) {
		ServerPlayer a = DinoChargeGameTests.ranger(helper, Energem.PINK_ENERGEM);
		ZordEntity mine = summoned(helper, a);
		mine.setState(ZordEntity.STATE_ACTIVE);
		MegazordEntity mz = demoMegazord(helper, a);
		helper.runAfterDelay(MegazordEntity.FORM_TICKS + 4, () -> {
			mz.setHealth(mz.getMaxHealth() * 0.2f);
			Zords.split(mz, true);
			ZordEntity back = Zords.zordOf(a);
			helper.assertTrue(back != null, "the Zord comes back");
			float frac = back.getHealth() / back.getMaxHealth();
			helper.assertTrue(frac <= 0.21f && frac >= 0.19f, "with the Megazord's damage: " + frac);
			helper.succeed();
		});
	}
	/** v0.18.7 review: the Roar Beam (G) runs from the Megazord's head along the pilot's look and hurts what it crosses. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "dino_megazord_5", timeoutTicks = 300)
	public void theRoarBeamHitsAlongTheLook(GameTestHelper helper) {
		ServerPlayer a = DinoChargeGameTests.ranger(helper, Energem.RED_ENERGEM);
		ZordEntity mine = summoned(helper, a);
		mine.setState(ZordEntity.STATE_ACTIVE);
		MegazordEntity mz = demoMegazord(helper, a);
		net.minecraft.world.entity.animal.IronGolem[] target = new net.minecraft.world.entity.animal.IronGolem[1];
		helper.runAfterDelay(MegazordEntity.FORM_TICKS + 4, () -> {
			helper.assertTrue(mz.isActive() && mz.isPilot(a), "formed, piloted");
			a.setXRot(35f);
			helper.assertTrue(Zords.handleKey(a, AbilitySlot.SLOT_2, true, false), "G is the Megazord's");
		});
		helper.runAfterDelay(MegazordEntity.FORM_TICKS + 12, () -> {
			net.minecraft.world.phys.Vec3 at = mz.beamOrigin().add(a.getLookAngle().scale(14));
			net.minecraft.world.entity.animal.IronGolem g = EntityType.IRON_GOLEM.create(helper.getLevel());
			g.setNoAi(true);
			g.moveTo(at.x, at.y - 1.3, at.z, 0f, 0f);
			helper.getLevel().addFreshEntity(g);
			target[0] = g;
		});
		helper.runAfterDelay(MegazordEntity.FORM_TICKS + 44, () -> {
			helper.assertTrue(target[0].getHealth() < target[0].getMaxHealth(), "the beam hurts what it crosses: " + target[0].getHealth());
			target[0].discard();
			helper.succeed();
		});
	}
}
