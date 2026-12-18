package com.projecthero.mod.gametest;

import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomTuning;
import com.projecthero.mod.doctordoom.entity.DoctorDoomEntity;
import com.projecthero.mod.doctordoom.entity.DoomEntityTypes;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.event.boss.BigBossKills;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.8: the Doctor Doom revamp ({@code docs/DOCTOR_DOOM_DESIGN.md}): the two damage caps, the Incursion clock maths (step sizes),
 * the early Doom's strength, the set pieces' safe-spot geometry, the Doombot roles, Exposed, and the Council's no-credit rule.
 */
public class DoctorDoomRevampGameTests implements FabricGameTest {

	private static DoctorDoomEntity spawnDoom(GameTestHelper helper) {
		helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		DoctorDoomEntity d = DoomEntityTypes.DOCTOR_DOOM.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
		d.moveTo(at.x, at.y, at.z, 0f, 0f);
		d.setNoAi(true);
		d.configure(null, 1, false, false);
		helper.getLevel().addFreshEntity(d);
		return d;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void twoHitCaps(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		float max = p.getMaxHealth();
		float small = DoomCombat.capped(p, 1.0e4f, false), big = DoomCombat.capped(p, 1.0e4f, true);
		helper.assertTrue(small <= max * 0.45f + 1.0e-3f, "an ordinary hit takes at most 45% (" + small + ")");
		helper.assertTrue(big <= max * 0.65f + 1.0e-3f, "a set piece takes at most 65% (" + big + ")");
		helper.assertTrue(big > small, "set pieces may hit harder than ordinary moves");
		helper.assertTrue(DoomCombat.capped(p, 2f, true) == 2f, "small hits pass through untouched");
		helper.assertTrue(DoomTuning.BIG_HIT_CAP < 1f, "no move one-shots from full");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void incursionMovesTheClockBySteps(GameTestHelper helper) {
		double total = DoomTuning.CLOCK_TICKS;
		// sealed with room to spare: back by exactly SEAL_BACK
		double left = total * 0.40;
		double sealed = DoomTuning.afterIncursion(left, true, 0.50);
		helper.assertTrue(Math.abs(sealed - left - DoomTuning.SEAL_BACK) < 1.0e-6, "sealing pushes the clock back one step");
		// sealed right at the cap: never above the strike fraction + 10%
		double nearCap = total * 0.59;
		double capped = DoomTuning.afterIncursion(nearCap, true, 0.50);
		helper.assertTrue(capped <= total * 0.60 + 1.0e-6, "sealing can't lift the clock past strike + 10%");
		helper.assertTrue(capped >= nearCap, "sealing never takes time away");
		// missed: forward by exactly MISS_FORWARD, never below zero
		double missed = DoomTuning.afterIncursion(left, false, 0.50);
		helper.assertTrue(Math.abs(left - missed - DoomTuning.MISS_FORWARD) < 1.0e-6, "a missed incursion jumps the clock one step");
		helper.assertTrue(DoomTuning.afterIncursion(100, false, 0.10) == 0.0, "never below zero");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void earlyDoomIsWeakerTheSoonerYouGo(GameTestHelper helper) {
		helper.assertTrue(Math.abs(DoomTuning.earlyScale(1.0) - DoomTuning.EARLY_MIN) < 1.0e-9, "whole clock left: the weakest Doom");
		helper.assertTrue(Math.abs(DoomTuning.earlyScale(0.0) - (DoomTuning.EARLY_MIN + DoomTuning.EARLY_SPAN)) < 1.0e-9, "midnight: the strongest");
		double step = DoomTuning.earlyScale(0.5) - DoomTuning.earlyScale(0.6);
		double step2 = DoomTuning.earlyScale(0.2) - DoomTuning.earlyScale(0.3);
		helper.assertTrue(step > 0 && Math.abs(step - step2) < 1.0e-9, "rises in even steps as the clock runs down");
		helper.assertTrue(DoomTuning.health(1, DoomTuning.earlyScale(1.0)) < DoomTuning.health(1, 1.0), "early health below full");
		helper.assertTrue(DoomTuning.health(3, 1.0) > DoomTuning.health(2, 1.0), "health grows with fighters");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void setPieceSafeSpots(GameTestHelper helper) {
		Vec3 doom = Vec3.ZERO, shard = new Vec3(6, 0, 0);
		helper.assertTrue(DoctorDoomEntity.shadowed(doom, shard, new Vec3(8, 0, 0.5)), "right behind a shard is safe");
		helper.assertFalse(DoctorDoomEntity.shadowed(doom, shard, new Vec3(3, 0, 0)), "between Doom and the shard is not");
		helper.assertFalse(DoctorDoomEntity.shadowed(doom, shard, new Vec3(8, 0, 3)), "off to the side is not");
		helper.assertFalse(DoctorDoomEntity.shadowed(doom, shard, new Vec3(14, 0, 0)), "too far behind is not");
		Vec3 dir = new Vec3(1, 0, 0);
		helper.assertTrue(DoctorDoomEntity.inLane(Vec3.ZERO, dir, 0, new Vec3(5, 0, 1)), "inside the centre lane");
		helper.assertFalse(DoctorDoomEntity.inLane(Vec3.ZERO, dir, 0, new Vec3(5, 0, 4)), "outside the centre lane");
		helper.assertTrue(DoctorDoomEntity.inLane(Vec3.ZERO, dir, 6, new Vec3(5, 0, 6)), "inside a side lane");
		// Doom's Wrath turns at a constant step from its start to its end
		float a = DoctorDoomEntity.wrathTurn(DoctorDoomEntity.WRATH_T + 10) - DoctorDoomEntity.wrathTurn(DoctorDoomEntity.WRATH_T);
		float b = DoctorDoomEntity.wrathTurn(DoctorDoomEntity.WRATH_T + 40) - DoctorDoomEntity.wrathTurn(DoctorDoomEntity.WRATH_T + 30);
		helper.assertTrue(a > 0 && Math.abs(a - b) < 1.0e-5f, "the Wrath spokes turn at an even rate");
		helper.assertTrue(DoctorDoomEntity.wrathTurn(0) == 0f, "no turn during the wind-up");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void doombotRolesArriveInOrder(GameTestHelper helper) {
		for (int i = 0; i < 4; i++) {
			helper.assertTrue(DoombotEntity.roleFor(i, 0.0) == DoombotEntity.BLASTER, "the opening teams are all Blasters");
		}
		helper.assertTrue(DoombotEntity.roleFor(1, 0.2) == DoombotEntity.BRUISER, "Bruisers join after a sixth of the clock");
		helper.assertTrue(DoombotEntity.roleFor(0, 0.2) != DoombotEntity.SENTINEL, "no Sentinels before halfway");
		helper.assertTrue(DoombotEntity.roleFor(0, 0.6) == DoombotEntity.SENTINEL, "a Sentinel leads the team after halfway");
		helper.assertTrue(DoombotEntity.roleFor(3, 0.9) == DoombotEntity.BLASTER, "the rest stay Blasters");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void exposedTakesMoreDamage(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		DoctorDoomEntity d = spawnDoom(helper);
		float before = d.getHealth();
		d.invulnerableTime = 0;
		d.hurt(level.damageSources().magic(), 100f);
		float normal = before - d.getHealth();
		d.expose(level);
		helper.assertTrue(d.exposed(), "exposed after a set piece");
		float mid = d.getHealth();
		d.invulnerableTime = 0;
		d.hurt(level.damageSources().magic(), 100f);
		float exposed = mid - d.getHealth();
		helper.assertTrue(normal > 0f, "the first hit did damage");
		helper.assertTrue(exposed > normal * 1.2f, "exposed hits land harder (" + normal + " -> " + exposed + ")");
		d.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void councilDoomsGiveNoCredit(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		DoctorDoomEntity d = spawnDoom(helper);
		DoctorDoomEntity c = d.spawnCouncil(level, DoctorDoomEntity.V_2099, d.position().add(2, 0, 0));
		helper.assertTrue(c != null, "the Council spawns");
		helper.assertTrue(c.isVariant() && !c.isMain(), "a Council Doom is a variant, not the main Doom");
		helper.assertTrue(c.getTags().contains(BigBossKills.NO_CREDIT_TAG), "and counts for no boss credit");
		helper.assertTrue(c.getMaxHealth() < d.getMaxHealth() * 0.2f, "a small share of Doom's health");
		c.discard();
		d.discard();
		helper.succeed();
	}
}
