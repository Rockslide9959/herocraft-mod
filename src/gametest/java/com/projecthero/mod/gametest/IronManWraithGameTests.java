package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.heal;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.lost;
import static com.projecthero.mod.gametest.EraThreeTestKit.mob;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tap;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicState;
import com.projecthero.mod.ironman.ability.IronManHKey;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak;
import com.projecthero.mod.ironman.ability.era1.EraThreeCommon;
import com.projecthero.mod.ironman.ability.era1.EraThreeMarks;
import com.projecthero.mod.ironman.ability.era1.EraThreeWraith;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Era III: the Mk XII Wraith -- the stab, the EMP, the dash, the cloak, the squad's marks and its hidden sentry. */
public class IronManWraithGameTests implements FabricGameTest {
	private static final String SUIT = EraThree.WRAITH;

	@GameTest(template = EMPTY_STRUCTURE)
	public void backstabLandsBehindAndHitsHarderUnnoticed(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		h.assertTrue(IronManSuits.byId(SUIT).stealth() && IronManSuits.byId(SUIT).maxIntegrity() == 1300f, "silent, and the lightest");
		Mob m = mob(h, p.position().add(0, 0, 4));
		tap(p, AbilitySlot.SLOT_2, false);
		h.assertTrue(near(lost(m), 36), "24 x1.5, it had not noticed: " + lost(m));
		h.assertTrue(p.getZ() > m.getZ() && p.distanceTo(m) < 3, "behind it");
		leave(h, p);
		ServerPlayer q = suited(h, SUIT);
		heal(m);
		m.setTarget(q);
		h.assertTrue(m.getTarget() == q, "on him");
		tap(q, AbilitySlot.SLOT_2, false);
		h.assertTrue(near(lost(m), 24), "24 when it is on him: " + lost(m));
		leave(h, q);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "wraith_blackout") // alone: the EMP reaches 14 blocks, with PvP on
	public void blackoutFreezesMobsAndShutsEnemySuitsDown(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		Mob m = mob(h, p.position().add(2, 0, 3));
		m.setNoAi(false);
		ServerPlayer rival = suited(h, EraThree.SENTINEL);
		rival.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100.0); // its plates only count from the next tick
		rival.setHealth(100f);
		rival.moveTo(p.getX() - 2, p.getY(), p.getZ() + 3);
		h.assertFalse(IronManEnergy.brownedOut(rival, EraThree.SENTINEL), "the rival's suit runs");
		boolean pvp = p.server.isPvpAllowed();
		p.server.setPvpAllowed(true);
		tap(p, AbilitySlot.SLOT_2, true);
		p.server.setPvpAllowed(pvp);
		h.assertTrue(near(lost(m), 20), "20: " + lost(m));
		h.assertTrue(com.projecthero.mod.ironman.ability.era1.EraOneMk5Stealth.frozen(m), "frozen");
		h.assertTrue(EraThreeWraith.jammed(rival) && IronManEnergy.brownedOut(rival, EraThree.SENTINEL), "an enemy suit is down");
		h.assertFalse(EraThreeWraith.jammed(p) || IronManEnergy.brownedOut(p, SUIT), "his own is not");
		float e = IronManEnergy.energy(rival, EraThree.SENTINEL);
		tap(rival, AbilitySlot.SLOT_2, false);
		h.assertTrue(IronManEnergy.energy(rival, EraThree.SENTINEL) == e, "and none of its moves go off");
		leave(h, p);
		leave(h, rival);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void ghostStepLeavesAnImageTheyAttack(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		Mob m = mob(h, p.position().add(0, 0, 2));
		m.setTarget(p);
		Vec3 from = p.position();
		tap(p, AbilitySlot.SLOT_3, false);
		var images = h.getLevel().getEntitiesOfClass(IronManHoloDecoyEntity.class, p.getBoundingBox().inflate(6));
		h.assertTrue(images.size() == 1 && images.get(0).position().distanceTo(from) < 1.0, "an image where he stood");
		h.assertTrue(m.getTarget() == images.get(0), "it goes for the image: " + m.getTarget());
		h.assertTrue(lost(m) == 0f, "the dash does no damage");
		h.assertTrue(p.getDeltaMovement().z > 1.0, "straight on, through the mob: " + p.getDeltaMovement());
		h.runAfterDelay(EraThreeWraith.STEP_IMAGE_TICKS - 20, () -> {
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "wraith_cloak") // alone: other tests clear every suit state mid-way
	public void cloakHidesAndTheFirstHitOutOfItCounts(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		Mob m = mob(h, p.position().add(0, 0, 5));
		m.setTarget(p);
		tap(p, AbilitySlot.SLOT_3, true);
		h.assertTrue(p.isInvisible() || p.hasEffect(MobEffects.INVISIBILITY), "gone from sight");
		h.assertTrue(EraThreeWraith.cloakHidden(p) && m.getTarget() == null, "and it forgot him");
		m.setTarget(p);
		h.assertTrue(m.getTarget() == null, "it can't find him 5 blocks off");
		float e = IronManEnergy.energy(p, SUIT);
		for (int i = 0; i < 20; i++) {
			EraThreeWraith.tickForTests(p);
		}
		h.assertTrue(near(e - IronManEnergy.energy(p, SUIT), 4), "4 a second: " + (e - IronManEnergy.energy(p, SUIT)));
		h.assertTrue(near(m.getHealth(), EraThreeTestKit.HP), "untouched");
		m.hurt(p.damageSources().playerAttack(p), 10f);
		h.assertTrue(near(lost(m), 16), "10 x1.6 out of the cloak: " + lost(m));
		h.assertFalse(EraThreeWraith.cloakHidden(p) || p.hasEffect(MobEffects.INVISIBILITY), "and it shows him");
		h.runAfterDelay(EraThreeWraith.CLOAK_BREAK_TICKS + 5, () -> {
			EraThreeWraith.tickForTests(p);
			h.assertTrue(EraThreeWraith.cloakHidden(p) && p.hasEffect(MobEffects.INVISIBILITY), "3 s later it is back by itself");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ghostNetMarksForTheWholeSquad(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		ServerPlayer mate = tony(h), stranger = tony(h);
		SquadManager squads = SquadManager.get(h.getLevel().getServer());
		var squad = squads.create("wraith-" + p.getId(), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		Mob m = mob(h, p.position().add(1, 0, 4));
		h.assertTrue(EraThreeCommon.cKeyForTests(p, 3), "tap C");
		h.assertTrue(EraThreeMarks.live(p).contains(m), "marked");
		h.assertTrue(EraThreeMarks.factor(p, m) == 1.15f && EraThreeMarks.factor(mate, m) == 1.15f, "15% more from him and his squad");
		h.assertTrue(EraThreeMarks.factor(stranger, m) == 1f, "not from anyone else");
		m.hurt(p.damageSources().playerAttack(mate), 20f);
		h.assertTrue(near(lost(m), 23), "a squad mate's 20 is 23: " + lost(m));
		h.assertFalse(EraThreeCommon.cKeyForTests(p, 3), "14 s cooldown");
		squads.disband(squad);
		leave(h, p);
		leave(h, mate);
		leave(h, stranger);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theParkedWraithScoutsUnseenAndHoldsItsFire(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = park(h, p);
		Mob m = mob(h, s.position().add(0, 0, 5));
		s.setMode(IronManSentryEntity.REGULAR);
		s.idleTicksForTests(45);
		h.assertTrue(s.isInvisible(), "it can't be seen");
		h.assertTrue(lost(m) == 0f, "Stay: it holds its fire");
		h.assertTrue(EraThreeWraith.sentryScout(s, p) >= 1, "but it sees the enemy");
		s.setMode(IronManSentryEntity.DEFENSIVE);
		s.idleTicksForTests(40);
		h.assertTrue(lost(m) >= 14f && lost(m) % 15f < 0.6f, "Defense: shots of 15: " + lost(m));
		s.setEnergy(0f);
		s.idleTicksForTests(2);
		h.assertFalse(s.isInvisible(), "out of charge it shows");
		h.assertTrue(IronManComicState.outgoingMultiplier(p, m) >= 1f, "owner's own multipliers still there");
		s.discard();
		wear(p, SUIT);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void holdHCloaksJustTheArmour(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK) && EraOneMk5Cloak.cloaked(p), "the Mk V's cloak on the Mk XII");
		h.assertFalse(p.isInvisible() || EraThreeWraith.cloakHidden(p), "he himself is still seen");
		h.assertTrue(IronManArmor.wearingFullSuit(p, SUIT), "and the suit is still on");
		h.assertFalse(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.SUITCASE), "it has no suitcase");
		tap(p, AbilitySlot.SLOT_3, true);
		h.assertTrue(EraThreeWraith.cloakHidden(p) && !EraOneMk5Cloak.cloaked(p), "Full Cloak takes over");
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK) && !EraThreeWraith.cloakHidden(p), "and back: one at a time");
		h.assertFalse(p.isInvisible() || p.hasEffect(MobEffects.INVISIBILITY), "seen again");
		EraOneMk5Cloak.damagedForTests(p, 20f);
		h.assertFalse(EraOneMk5Cloak.cloaked(p), "20 damage breaks it");
		h.assertFalse(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "and it has to recharge");
		h.assertTrue(TonyStark.abilityCooldownRemaining(p, SUIT, EraOneMk5Cloak.CLOAK_ID) > 0
				&& TonyStark.abilityReady(p, "mark_v", EraOneMk5Cloak.CLOAK_ID), "its own cooldown, not the Mk V's");
		h.assertTrue(IronManHKey.chooseSentry(p), "the other choice: Sentry Mode");
		h.getLevel().getEntitiesOfClass(IronManSentryEntity.class, p.getBoundingBox().inflate(6), s -> p.getUUID().equals(s.ownerId())).forEach(IronManSentryEntity::discard);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hisOwnReactorShowsWithJustTheArmourCloaked(GameTestHelper h) {
		for (String suit : new String[] { "mark_v", SUIT }) {
			ServerPlayer p = suited(h, suit);
			h.assertFalse(EraOneMk5Cloak.ownReactorShows(p), suit + ": under the chest plate");
			h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK) && EraOneMk5Cloak.ownReactorShows(p), suit + " cloaked: his own reactor shows");
			p.setInvisible(true);
			h.assertFalse(EraOneMk5Cloak.ownReactorShows(p), suit + ": nothing on somebody invisible");
			p.setInvisible(false);
			EraOneMk5Cloak.choose(p, EraOneMk5Cloak.DECLOAK);
			h.assertFalse(EraOneMk5Cloak.ownReactorShows(p), suit + ": and gone again with the armour back");
			leave(h, p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void xSwitchesTheStandingSuitsCloak(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = park(h, p);
		s.idleTicksForTests(2);
		h.assertTrue(s.isInvisible() && s.cloakOn(), "it starts cloaked");
		tap(p, AbilitySlot.SLOT_3, false);
		h.assertFalse(s.isInvisible() || s.cloakOn(), "X: uncloaked");
		s.idleTicksForTests(5);
		h.assertFalse(s.isInvisible(), "and it stays so");
		tap(p, AbilitySlot.SLOT_3, true);
		h.assertFalse(s.cloakOn(), "not Sneak + X");
		tap(p, AbilitySlot.SLOT_3, false);
		h.assertTrue(s.isInvisible(), "X again: cloaked");
		var tag = s.saveWithoutId(new net.minecraft.nbt.CompoundTag());
		h.assertFalse(tag.getBoolean("Uncloaked"), "saved as cloaked");
		ServerPlayer other = tony(h);
		other.moveTo(p.getX(), p.getY(), p.getZ());
		tap(other, AbilitySlot.SLOT_3, false);
		h.assertTrue(s.isInvisible(), "nobody else's X");
		s.setEnergy(0f);
		s.idleTicksForTests(2);
		tap(p, AbilitySlot.SLOT_3, false);
		h.assertTrue(!s.isInvisible() && s.cloakOn(), "without power X changes nothing");
		s.discard();
		leave(h, other);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theCloakedSuitHidesWhoStandsBehindIt(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = park(h, p);
		s.idleTicksForTests(2);
		Vec3 at = s.position(), eye = at.add(0, 1.62, 5);
		p.moveTo(at.x, at.y, at.z - 1.5);
		h.assertTrue(EraThreeWraith.shades(s, eye, p), "straight behind it");
		h.assertFalse(EraThreeWraith.shades(s, at.add(5, 1.62, -1.5), p), "not from the side");
		h.assertFalse(EraThreeWraith.shades(s, at.add(0, 1.62, -6), p), "not from behind him");
		Mob m = mob(h, at.add(0, 0, 4));
		m.setTarget(p);
		h.assertTrue(m.getTarget() == null, "a mob in front doesn't notice him");
		p.moveTo(at.x + 1.5, at.y, at.z - 1.5);
		h.assertFalse(EraThreeWraith.shades(s, eye, p), "a step to the side and he shows");
		m.setTarget(p);
		h.assertTrue(m.getTarget() == p, "and it goes for him");
		p.moveTo(at.x, at.y, at.z - 1.5);
		m.setTarget(p);
		h.assertTrue(m.getTarget() == p, "one already after him doesn't forget him");
		m.setTarget(null);
		s.toggleCloak(p);
		h.assertFalse(EraThreeWraith.shades(s, eye, p), "uncloaked it is only a suit");
		s.discard();
		leave(h, p);
		h.succeed();
	}
}
