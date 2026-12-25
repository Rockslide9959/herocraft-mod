package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.lost;
import static com.projecthero.mod.gametest.EraThreeTestKit.mob;
import static com.projecthero.mod.gametest.EraThreeTestKit.near;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tap;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era3.sneakc.EraThreeSneakC;
import com.projecthero.mod.ironman.ability.era3.sneakc.Mk11FortressFall;
import com.projecthero.mod.ironman.ability.era3.sneakc.Mk12ThousandCuts;
import com.projecthero.mod.ironman.ability.era3.sneakc.Mk14WarpPunch;
import com.projecthero.mod.ironman.ability.era3.sneakc.Mk15HulkbusterHurl;
import com.projecthero.mod.ironman.ability.era3.sneakc.Mk15TwinBeam;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;

/** v0.18.11: the Sentry Age suits' Sneak + tap C attacks -- damage, cooldown, energy, squad mates left alone, and a log-out ends them. */
public class IronManEraThreeSneakCGameTests implements FabricGameTest {
	private static final float BOSS_HP = 400f;

	/** Sneak + tap C went off: running, this much energy gone, and on cooldown. */
	private static void fire(GameTestHelper h, ServerPlayer p, String suit, String id, float energy) {
		float before = IronManEnergy.energy(p, suit);
		tap(p, AbilitySlot.SLOT_6, true);
		h.assertTrue(EraThreeSneakC.running(p), id + " goes off");
		h.assertTrue(near(before - IronManEnergy.energy(p, suit), energy), energy + " energy, took " + (before - IronManEnergy.energy(p, suit)));
		h.assertFalse(TonyStark.abilityReady(p, suit, id), "and it is on cooldown");
	}

	/** A press that finds nobody: nothing runs and nothing is spent. */
	private static void nothing(GameTestHelper h, ServerPlayer p, String suit, String id) {
		float before = IronManEnergy.energy(p, suit);
		tap(p, AbilitySlot.SLOT_6, true);
		h.assertTrue(!EraThreeSneakC.running(p) && TonyStark.abilityReady(p, suit, id) && near(IronManEnergy.energy(p, suit), before),
				id + " has no target: free, no cooldown");
	}

	private static ServerPlayer mate(GameTestHelper h, ServerPlayer p, double right, double ahead) {
		ServerPlayer mate = h.makeMockServerPlayerInLevel();
		mate.setGameMode(GameType.SURVIVAL);
		BlackPantherGameTests.noSpawnProtection(mate);
		mate.moveTo(p.getX() - right, p.getY(), p.getZ() + ahead, 0f, 0f);
		SquadManager squads = SquadManager.get(h.getLevel().getServer());
		Squad squad = squads.create("e3c" + p.getUUID().toString().substring(0, 7), p.getUUID());
		squads.addMember(squad, mate.getUUID());
		return mate;
	}

	private static void done(GameTestHelper h, ServerPlayer p, ServerPlayer mate) {
		if (mate != null) {
			h.assertTrue(mate.getHealth() == mate.getMaxHealth(), "the squad mate is unhurt: " + mate.getHealth());
			SquadManager squads = SquadManager.get(h.getLevel().getServer());
			squads.disband(squads.squadOf(p.getUUID()));
			leave(h, mate);
		}
		leave(h, p);
		h.succeed();
	}

	private static Mob boss(GameTestHelper h, ServerPlayer p, double ahead) {
		Mob m = mob(h, p.position().add(0, 0, ahead));
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(BOSS_HP);
		m.setHealth(BOSS_HP);
		return m;
	}

	// ------------------------------------------------------------------ Mk XI

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void fortressFallHitsTheSpotAndSparesTheSquad(GameTestHelper h) {
		ServerPlayer p = suited(h, Mk11FortressFall.SUIT);
		Mob under = mob(h, p.position().add(0, 0, 4)), edge = mob(h, p.position().add(-2.9, 0, 4));
		ServerPlayer mate = mate(h, p, -1.2, 4);
		fire(h, p, Mk11FortressFall.SUIT, Mk11FortressFall.ID, Mk11FortressFall.ENERGY);
		h.runAfterDelay(8, () -> h.assertTrue(lost(under) == 0, "it is still up there"));
		h.runAfterDelay(Mk11FortressFall.FORM_TICKS + Mk11FortressFall.FALL_TICKS + 5, () -> {
			h.assertTrue(near(lost(under), Mk11FortressFall.DAMAGE), "right under it: " + lost(under) + ", edge " + lost(edge) + " at " + under.position().subtract(p.position()));
			h.assertTrue(near(lost(edge), Mk11FortressFall.EDGE_DAMAGE), "at the edge: " + lost(edge));
			h.assertFalse(EraThreeSneakC.running(p), "over");
			done(h, p, mate);
		});
	}

	// ------------------------------------------------------------------ Mk XII

	private static final int CUTS_OVER = Mk12ThousandCuts.FIRST_TICKS + Mk12ThousandCuts.CUTS * Mk12ThousandCuts.EVERY_TICKS + 4;

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void thousandCutsGoesRoundEveryoneButTheSquad(GameTestHelper h) {
		ServerPlayer p = suited(h, Mk12ThousandCuts.SUIT);
		Mob a = mob(h, p.position().add(-2, 0, 3)), b = mob(h, p.position().add(0, 0, 4)), c = mob(h, p.position().add(2, 0, 3));
		ServerPlayer mate = mate(h, p, 1.5, 0.5);
		fire(h, p, Mk12ThousandCuts.SUIT, Mk12ThousandCuts.ID, Mk12ThousandCuts.ENERGY);
		h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "gone at once");
		h.runAfterDelay(CUTS_OVER, () -> {
			for (Mob m : new Mob[] { a, b, c }) {
				h.assertTrue(lost(m) >= Mk12ThousandCuts.DAMAGE - 0.6, "everyone is cut: " + lost(m));
			}
			h.assertTrue(near(lost(a) + lost(b) + lost(c), 3 * Mk12ThousandCuts.DAMAGE + 2 * Mk12ThousandCuts.REPEAT_DAMAGE),
					"five cuts in all: " + lost(a) + " " + lost(b) + " " + lost(c));
			h.assertTrue(!EraThreeSneakC.running(p) && !p.isInvisible(), "over, and seen again");
			double d = Math.min(p.distanceTo(a), Math.min(p.distanceTo(b), p.distanceTo(c)));
			h.assertTrue(d < 2.2 && h.getLevel().noCollision(p), "by the last one, not inside a block: " + d);
			done(h, p, mate);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void thousandCutsCutsABossFiveTimesAndEndsBehindIt(GameTestHelper h) {
		ServerPlayer p = suited(h, Mk12ThousandCuts.SUIT);
		nothing(h, p, Mk12ThousandCuts.SUIT, Mk12ThousandCuts.ID);
		Mob m = boss(h, p, 3);
		fire(h, p, Mk12ThousandCuts.SUIT, Mk12ThousandCuts.ID, Mk12ThousandCuts.ENERGY);
		h.runAfterDelay(CUTS_OVER, () -> {
			h.assertTrue(near(BOSS_HP - m.getHealth(), Mk12ThousandCuts.DAMAGE + 4 * Mk12ThousandCuts.REPEAT_DAMAGE), "26 and four times 6: " + (BOSS_HP - m.getHealth()));
			h.assertTrue(p.getZ() > m.getZ() + 0.5, "behind it: " + p.position().subtract(m.position()));
			done(h, p, null);
		});
	}

	// ------------------------------------------------------------------ Mk XIII

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void warpPunchLandsFarOffAndNeverOnTheSquad(GameTestHelper h) {
		ServerPlayer p = suited(h, Mk14WarpPunch.SUIT);
		ServerPlayer mate = mate(h, p, 0, 3);
		nothing(h, p, Mk14WarpPunch.SUIT, Mk14WarpPunch.ID);
		mate.moveTo(p.getX() + 2, p.getY(), p.getZ() + 5);
		Mob m = mob(h, p.position().add(0, 0, 5)), beside = mob(h, p.position().add(-2, 0, 5));
		fire(h, p, Mk14WarpPunch.SUIT, Mk14WarpPunch.ID, Mk14WarpPunch.ENERGY);
		h.runAfterDelay(3, () -> h.assertTrue(lost(m) == 0, "the portals open first"));
		h.runAfterDelay(Mk14WarpPunch.HIT_TICK + 4, () -> {
			h.assertTrue(near(lost(m), Mk14WarpPunch.DAMAGE) && lost(beside) == 0, "one punch, one enemy: " + lost(m) + " " + lost(beside));
			done(h, p, mate);
		});
	}

	// ------------------------------------------------------------------ Mk XIV

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void twinBeamHitsWithBothBeamsPastASquadMate(GameTestHelper h) {
		ServerPlayer p = suited(h, Mk15TwinBeam.SUIT);
		Mob m = mob(h, p.position().add(0, 0, 5));
		ServerPlayer mate = mate(h, p, 0.3, 3);
		fire(h, p, Mk15TwinBeam.SUIT, Mk15TwinBeam.ID, Mk15TwinBeam.ENERGY);
		h.runAfterDelay(Mk15TwinBeam.STEP_OUT_TICKS + 4, () -> {
			h.assertTrue(near(lost(m), 2 * Mk15TwinBeam.DAMAGE), "both beams, once: " + lost(m));
			h.assertTrue(com.projecthero.mod.beamclash.BeamClash.reportedWithin(p, 3), "it can lock in a beam clash");
		});
		h.runAfterDelay(Mk15TwinBeam.STEP_OUT_TICKS + Mk15TwinBeam.FIRE_TICKS + 6, () -> {
			h.assertTrue(near(lost(m), 8 * Mk15TwinBeam.DAMAGE), "four hits from two beams: " + lost(m));
			h.assertFalse(EraThreeSneakC.running(p), "over");
			done(h, p, mate);
		});
	}

	// ------------------------------------------------------------------ Mk XV

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void grabAndHurlThrowsOneIntoAnother(GameTestHelper h) {
		ServerPlayer p = suited(h, Mk15HulkbusterHurl.SUIT);
		ServerPlayer mate = mate(h, p, 0, 5);
		nothing(h, p, Mk15HulkbusterHurl.SUIT, Mk15HulkbusterHurl.ID);
		p.setXRot(15f);
		Mob m = mob(h, p.position().add(0, 0, 2.5)), other = mob(h, p.position().add(1.2, 0, 5.2));
		fire(h, p, Mk15HulkbusterHurl.SUIT, Mk15HulkbusterHurl.ID, Mk15HulkbusterHurl.ENERGY);
		h.runAfterDelay(Mk15HulkbusterHurl.UP_TICK + 3, () -> h.assertTrue(near(lost(m), Mk15HulkbusterHurl.GRAB_DAMAGE) && m.getY() > p.getY() + 0.8,
				"held up: " + lost(m) + " at " + (m.getY() - p.getY())));
		h.runAfterDelay(Mk15HulkbusterHurl.THROW_TICK + Mk15HulkbusterHurl.FLY_TICKS + 6, () -> {
			float land = lost(m) - Mk15HulkbusterHurl.GRAB_DAMAGE;
			h.assertTrue(near(land, Mk15HulkbusterHurl.DAMAGE) || near(land, Mk15HulkbusterHurl.DAMAGE + Mk15HulkbusterHurl.WALL_DAMAGE), "the landing: " + land);
			h.assertTrue(near(lost(other), Mk15HulkbusterHurl.BOWL_DAMAGE), "whoever is there: " + lost(other));
			h.assertFalse(EraThreeSneakC.running(p), "over");
			done(h, p, mate);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void aBossIsSqueezedNotLifted(GameTestHelper h) {
		ServerPlayer p = suited(h, Mk15HulkbusterHurl.SUIT);
		Mob m = boss(h, p, 3);
		double y = m.getY();
		fire(h, p, Mk15HulkbusterHurl.SUIT, Mk15HulkbusterHurl.ID, Mk15HulkbusterHurl.ENERGY);
		h.runAfterDelay(Mk15HulkbusterHurl.SQUEEZE_FIRST + Mk15HulkbusterHurl.SQUEEZES * Mk15HulkbusterHurl.SQUEEZE_EVERY + 4, () -> {
			h.assertTrue(near(BOSS_HP - m.getHealth(), Mk15HulkbusterHurl.SQUEEZES * Mk15HulkbusterHurl.SQUEEZE_DAMAGE), "three times 22: " + (BOSS_HP - m.getHealth()));
			h.assertTrue(near(m.getY(), y) && !EraThreeSneakC.running(p), "it stayed on the ground");
			done(h, p, null);
		});
	}

	// ------------------------------------------------------------------ all of them

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aLogOutOrTakingTheSuitOffEndsIt(GameTestHelper h) {
		ServerPlayer gone = suited(h, Mk11FortressFall.SUIT), bare = suited(h, Mk15TwinBeam.SUIT);
		Mob m = mob(h, gone.position().add(0, 0, 4));
		fire(h, gone, Mk11FortressFall.SUIT, Mk11FortressFall.ID, Mk11FortressFall.ENERGY);
		fire(h, bare, Mk15TwinBeam.SUIT, Mk15TwinBeam.ID, Mk15TwinBeam.ENERGY);
		leave(h, gone);
		for (var slot : EraThreeTestKit.SLOTS) {
			bare.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
		}
		h.runAfterDelay(3, () -> h.assertTrue(!EraThreeSneakC.running(gone) && !EraThreeSneakC.running(bare), "both stopped"));
		h.runAfterDelay(30, () -> {
			h.assertTrue(lost(m) == 0, "and nothing comes down any more: " + lost(m));
			leave(h, bare);
			h.succeed();
		});
	}
}
