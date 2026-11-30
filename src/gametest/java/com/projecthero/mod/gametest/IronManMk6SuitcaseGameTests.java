package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.flight.DirectionalFlightModel;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.ability.era1.EraOneMk12State;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.entity.IronManMissileEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) the Mk VI Suitcase moveset ({@code EraTwoMk6Moves}) -- an upgraded Mk III: no cooldowns on the main weapons
 * (energy instead), faster flight with a double-tap-sprint Flight Boost. One test per move, checking what it does on the server and its
 * number from the user's table.
 *
 * <p>Layout: a stone floor at relative y 1, the wearer standing on it at (3, 2, 1) facing +Z, targets in front (NoAI husks with no armour
 * and 200 HP, so every point of damage shows). Mock players never move themselves, so a launch is checked on the velocity it sets.
 */
public class IronManMk6SuitcaseGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final float HP = 200f;
	private static final String MK6 = EraTwoMk6Moves.SUIT;

	// ------------------------------------------------------------------ helpers

	private static ServerPlayer tony(GameTestHelper h) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 1));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setYRot(0f); // facing +Z
		p.setXRot(0f);
		p.setYHeadRot(0f);
		p.setOnGround(true);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(MK6, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, MK6);
		IronManEnergy.setIntegrity(p, MK6, IronManEnergy.maxIntegrity(MK6));
		IronManEnergy.setEnergy(p, MK6, IronManEnergy.capacity(MK6));
		return p;
	}

	private static LivingEntity husk(GameTestHelper h, ServerPlayer p, double dx, double dz) {
		Mob m = EntityType.HUSK.create(h.getLevel());
		m.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 180f, 0f);
		m.setNoAi(true);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		m.setHealth(HP);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static float lost(LivingEntity e) {
		return HP - e.getHealth();
	}

	private static void near(GameTestHelper h, float got, float want, String what) {
		h.assertTrue(Math.abs(got - want) < 0.6f, what + ": want " + want + ", got " + got);
	}

	/** {@code got} is {@code want}, or up to {@code slack} above it (the reactor regens while a move runs). */
	private static void nearPlus(GameTestHelper h, float got, float want, float slack, String what) {
		h.assertTrue(got >= want - 0.6f && got <= want + slack, what + ": want " + want + " (+" + slack + "), got " + got);
	}

	private static IronManSuit mk6() {
		return IronManSuits.byId(MK6);
	}

	/** Fire a move by id straight through the registry (no cooldown / energy check -- for a HOLD edge). */
	private static boolean edge(ServerPlayer p, String id, boolean pressed) {
		return IronManEraOne.fire(p, mk6(), IronManComicKit.byId(id), pressed);
	}

	private static float energy(ServerPlayer p) {
		return IronManEnergy.energy(p, MK6);
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		}
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	// ------------------------------------------------------------------ the kit

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_1")
	public void mk6KitIsTheApprovedTable(GameTestHelper h) {
		IronManComicKit.Kit kit = IronManComicKit.kit(MK6);
		String[][] ids = { { EraTwoMk6Moves.REPULSOR_ID, EraTwoMk6Moves.CHARGED_ID }, { EraTwoMk6Moves.LASERS_ID, EraTwoMk6Moves.SLICE_ID },
				{ EraTwoMk6Moves.JET_BOOST_ID, EraTwoMk6Moves.ROLL_ID }, { EraTwoMk6Moves.UNIBEAM_ID, EraTwoMk6Moves.OVERCHARGE_ID },
				{ EraTwoMk6Moves.ROCKETS_ID, EraTwoMk6Moves.TARGETING_ID } };
		for (int slot = 1; slot <= 5; slot++) {
			h.assertTrue(kit.key(slot).tap().id().equals(ids[slot - 1][0]) && kit.key(slot).shift().id().equals(ids[slot - 1][1]),
					"key " + slot + " is " + ids[slot - 1][0] + " / " + ids[slot - 1][1]);
		}
		h.assertTrue(kit.key(6).tap().id().equals(EraTwoMk6Moves.RAM_ID) && kit.key(6).shift() == null, "C = Turbo Ram (Shift+C = the fold)");
		for (String old : new String[] { "mk2_repulsor", "mk2_dash", "mk2_tractor_beam", "mk2_pressor_blast", "mk2_flares", "mk2_supersonic",
				"mk2_unibeam", "mk2_unibeam_flash", "mk2_wrist_laser", "mk2_jarvis_scan", "mk2_highlight" }) {
			h.assertTrue(IronManComicKit.byId(old) == null, "old move gone: " + old);
		}
		// the main weapons: NO cooldown, energy instead
		for (String id : new String[] { EraTwoMk6Moves.REPULSOR_ID, EraTwoMk6Moves.LASERS_ID, EraTwoMk6Moves.UNIBEAM_ID, EraTwoMk6Moves.ROCKETS_ID }) {
			h.assertTrue(IronManComicKit.byId(id).cooldownTicks() == 0, id + " has no cooldown");
		}
		h.assertTrue(IronManComicKit.energyCost(EraTwoMk6Moves.REPULSOR_ID) == 6f && IronManComicKit.energyPerSecond(EraTwoMk6Moves.LASERS_ID) == 4f
				&& IronManComicKit.energyPerSecond(EraTwoMk6Moves.UNIBEAM_ID) == 10f && IronManComicKit.energyCost(EraTwoMk6Moves.ROCKETS_ID) == 12f,
				"Repulsor 6 a shot, Lasers 4/s, Unibeam 10/s, Rockets 12 a volley");
		h.assertTrue(EraTwoMk6Moves.REPULSOR_DAMAGE == 14f && EraTwoMk6Moves.REPULSOR_MIN_INTERVAL_TICKS == 3, "Repulsor 14, 3-tick floor");
		h.assertTrue(EraTwoMk6Moves.CHARGED_DAMAGE == 28f && EraTwoMk6Moves.CHARGED_PIERCE == 2 && EraTwoMk6Moves.CHARGE_TICKS == 20
				&& IronManComicKit.byId(EraTwoMk6Moves.CHARGED_ID).cooldownTicks() == 60, "Charged 28 after 1 s, pierces 2, cd 3 s");
		h.assertTrue(EraTwoMk6Moves.LASER_DAMAGE == 6f && EraTwoMk6Moves.LASER_PULSE_TICKS == 5, "Wrist Lasers 6 every 0.25 s");
		h.assertTrue(EraTwoMk6Moves.SLICE_DAMAGE == 18f && EraTwoMk6Moves.SLICE_RADIUS == 6.0 && EraTwoMk6Moves.SLICE_ARC_DEG == 120.0
				&& IronManComicKit.byId(EraTwoMk6Moves.SLICE_ID).cooldownTicks() == 120, "Laser Slice 18, 120 degrees within 6, cd 6 s");
		h.assertTrue(EraTwoMk6Moves.UNIBEAM_DAMAGE == 14f && EraTwoMk6Moves.UNIBEAM_PULSE_TICKS == 5, "Unibeam 14 every 0.25 s");
		h.assertTrue(EraTwoMk6Moves.OVERCHARGE_DAMAGE == 40f && EraTwoMk6Moves.OVERCHARGE_RADIUS == 8.0 && EraTwoMk6Moves.OVERCHARGE_TICKS == 120
				&& EraTwoMk6Moves.OVERCHARGE_MULTIPLIER == 2f && IronManComicKit.byId(EraTwoMk6Moves.OVERCHARGE_ID).cooldownTicks() == 1800,
				"Overcharge 40 within 8, then 6 s of x2, cd 90 s");
		h.assertTrue(IronManComicKit.byId(EraTwoMk6Moves.JET_BOOST_ID).cooldownTicks() == 40
				&& IronManComicKit.byId(EraTwoMk6Moves.ROLL_ID).cooldownTicks() == 60 && EraTwoMk6Moves.ROLL_IFRAME_TICKS == 6,
				"Jet Boost cd 2 s, Barrel Roll cd 3 s with 0.3 s i-frames");
		h.assertTrue(EraTwoMk6Moves.ROCKET_COUNT == 4 && EraTwoMk6Moves.ROCKET_DAMAGE == 8f && EraTwoMk6Moves.ROCKETS_MIN_INTERVAL_TICKS == 10,
				"Mini Rockets 4 x 8, 10-tick floor");
		h.assertTrue(EraTwoMk6Moves.TARGETING_RANGE == 32.0 && EraTwoMk6Moves.TARGETING_MARK_TICKS == 160
				&& IronManComicKit.byId(EraTwoMk6Moves.TARGETING_ID).cooldownTicks() == 240, "Targeting 32 blocks, 8 s, cd 12 s");
		h.assertTrue(EraTwoMk6Moves.TURBO_RAM_DAMAGE == 18f && EraTwoMk6Moves.TURBO_RAM_COOLDOWN_TICKS == 100
				&& EraTwoMk6Moves.OVERLOAD_COOLDOWN_TICKS == 400, "Turbo Ram 18 cd 5 s, Overload cd 20 s");
		h.assertTrue(mk6().strengthBonus() == 8f, "melee 8");
		h.succeed();
	}

	// ================================================================== no cooldowns: energy

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_2", timeoutTicks = 60)
	public void repulsorHasNoCooldownFiresRepeatedlyAndDrainsEnergy(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity t = husk(h, p, 0, 4);
		float e0 = energy(p);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk6(), 1, false), "the first shot");
		near(h, lost(t), 14f, "Repulsor Blast 14");
		h.assertFalse(IronManComicRouter.fireForTests(p, mk6(), 1, false), "the fire-rate floor (3 ticks) holds the same-tick macro shot");
		h.assertTrue(TonyStark.abilityReady(p, MK6, EraTwoMk6Moves.REPULSOR_ID), "no cooldown is set");
		h.runAfterDelay(EraTwoMk6Moves.REPULSOR_MIN_INTERVAL_TICKS, () -> {
			h.assertTrue(IronManComicRouter.fireForTests(p, mk6(), 1, false), "fires again 3 ticks later");
			h.runAfterDelay(EraTwoMk6Moves.REPULSOR_MIN_INTERVAL_TICKS, () -> {
				h.assertTrue(IronManComicRouter.fireForTests(p, mk6(), 1, false), "and again");
				nearPlus(h, energy(p), e0 - 3 * EraTwoMk6Moves.REPULSOR_ENERGY, 7f, "three shots paid 6 each (+ regen)");
				leave(h, p);
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_3")
	public void noCooldownMovesRefuseOnAnEmptyReactor(GameTestHelper h) {
		ServerPlayer p = tony(h);
		IronManEnergy.setEnergy(p, MK6, 0f);
		h.assertTrue(IronManEnergy.brownedOut(p, MK6), "browned out at 0");
		h.assertFalse(IronManComicRouter.fireForTests(p, mk6(), 1, false), "Repulsor refused");
		h.assertFalse(IronManComicRouter.fireForTests(p, mk6(), 2, false), "Wrist Lasers refused");
		h.assertFalse(IronManComicRouter.fireForTests(p, mk6(), 4, false), "Unibeam refused");
		h.assertFalse(IronManComicRouter.fireForTests(p, mk6(), 5, false), "Mini Rockets refused");
		// 5 energy left is not enough for a 6-energy shot either
		IronManEnergy.setEnergy(p, MK6, IronManEnergy.capacity(MK6) * 0.5f);
		IronManEnergy.setEnergy(p, MK6, 5f);
		h.assertFalse(IronManComicRouter.fireForTests(p, mk6(), 1, false), "5 left: a 6-energy shot is refused");
		leave(h, p);
		h.succeed();
	}

	// ================================================================== R / Shift+R

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_4", timeoutTicks = 80)
	public void chargedRepulsorIsTwentyEightAndPiercesTwo(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity a = husk(h, p, 0, 2.5);
		LivingEntity b = husk(h, p, 0, 4.5);
		LivingEntity c = husk(h, p, 0, 6.2); // clear of the structure's barrier wall (it suffocates)
		// the HOLD edges (fireForTests would release at once): the press (the router pays it and starts the 3 s cooldown in play)
		// spins it up, the release after 1 s fires
		h.assertTrue(edge(p, EraTwoMk6Moves.CHARGED_ID, true), "the press starts the charge");
		near(h, lost(a), 0f, "nothing fires on the press");
		h.runAfterDelay(EraTwoMk6Moves.CHARGE_TICKS + 1, () -> {
			edge(p, EraTwoMk6Moves.CHARGED_ID, false);
			near(h, lost(a), 28f, "the first takes 28");
			near(h, lost(b), 28f, "it pierces into the second");
			near(h, lost(c), 0f, "only 2 are hit");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== G / Shift+G

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_5", timeoutTicks = 80)
	public void wristLasersHitSixEveryQuarterSecondDrainAndReportToBeamClash(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity a = husk(h, p, 0, 3);
		LivingEntity b = husk(h, p, 0, 5.5);
		float e0 = energy(p);
		h.assertTrue(edge(p, EraTwoMk6Moves.LASERS_ID, true), "the press starts the lasers");
		h.assertTrue(EraTwoMk6Moves.lasering(p), "firing");
		near(h, lost(a), 6f, "the first pulse with the press");
		near(h, lost(b), 6f, "the line cuts through to the second");
		h.assertTrue(com.projecthero.mod.beamclash.BeamClash.reportedWithin(p, 1), "the live lasers report to BeamClash");
		h.runAfterDelay(22, () -> {
			edge(p, EraTwoMk6Moves.LASERS_ID, false);
			h.assertFalse(EraTwoMk6Moves.lasering(p), "the release stops them");
			near(h, lost(a), 5 * EraTwoMk6Moves.LASER_DAMAGE, "6 every 0.25 s: 5 pulses in ~1 s");
			nearPlus(h, energy(p), e0 - EraTwoMk6Moves.LASER_ENERGY_PER_SECOND * 21 / 20f, 7f, "4 energy a second (+ regen)");
			h.assertTrue(energy(p) < e0 + 6.5f, "it drained");
			h.assertTrue(TonyStark.abilityReady(p, MK6, EraTwoMk6Moves.LASERS_ID), "no cooldown");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_6")
	public void laserSliceHitsEighteenInTheFrontArc(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity front = husk(h, p, 0, 4);
		LivingEntity diag = husk(h, p, 3, 3); // 45 degrees off: inside the 120-degree arc
		LivingEntity side = husk(h, p, 3.5, -0.2); // ~93 degrees off: outside
		LivingEntity far = husk(h, p, 0, 7.5); // beyond 6
		h.assertTrue(IronManComicRouter.fireForTests(p, mk6(), 2, true), "Shift+G slices");
		near(h, lost(front), 18f, "in front");
		near(h, lost(diag), 18f, "45 degrees off");
		near(h, lost(side), 0f, "beside you is outside the arc");
		near(h, lost(far), 0f, "beyond 6 blocks");
		h.assertFalse(TonyStark.abilityReady(p, MK6, EraTwoMk6Moves.SLICE_ID), "its 6 s cooldown runs");
		leave(h, p);
		h.succeed();
	}

	// ================================================================== Z / Shift+Z

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_7", timeoutTicks = 80)
	public void unibeamPiercesFourteenEveryQuarterSecondAndReportsToBeamClash(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity a = husk(h, p, 0, 3);
		LivingEntity b = husk(h, p, 0, 6);
		LivingEntity aside = husk(h, p, 3.5, 3);
		float e0 = energy(p);
		h.assertTrue(edge(p, EraTwoMk6Moves.UNIBEAM_ID, true), "the press starts the beam");
		near(h, lost(a), 14f, "the first pulse with the press");
		near(h, lost(b), 14f, "it pierces");
		h.assertTrue(com.projecthero.mod.beamclash.BeamClash.reportedWithin(p, 1), "the live beam reports to BeamClash");
		h.runAfterDelay(22, () -> {
			h.assertTrue(EraTwoMk6Moves.unibeaming(p), "still firing while held (no time limit)");
			edge(p, EraTwoMk6Moves.UNIBEAM_ID, false);
			h.assertFalse(EraTwoMk6Moves.unibeaming(p), "the release stops it");
			near(h, lost(a), 5 * EraTwoMk6Moves.UNIBEAM_DAMAGE, "14 every 0.25 s");
			near(h, lost(aside), 0f, "nothing off to the side");
			nearPlus(h, energy(p), e0 - EraTwoMk6Moves.UNIBEAM_ENERGY_PER_SECOND * 21 / 20f, 7f, "10 energy a second (+ regen)");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_8", timeoutTicks = 200)
	public void overchargeBlastsFortyThenDoublesEveryHitWithoutStackingTheOverload(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity close = husk(h, p, 2, 2);
		LivingEntity edgeOf = husk(h, p, 0, 6.5);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk6(), 4, true), "Shift+Z fires the Overcharge");
		near(h, lost(close), 40f, "40 close in");
		near(h, lost(edgeOf), 40f, "40 within 8");
		h.assertTrue(EraTwoMk6Moves.overcharged(p), "the x2 window runs");
		h.assertTrue(EraTwoMk6Moves.overchargeUntil(TonyStark.state(p)) > p.level().getGameTime(), "synced for the HUD / glow");
		h.assertFalse(TonyStark.abilityReady(p, MK6, EraTwoMk6Moves.OVERCHARGE_ID), "its 90 s cooldown runs");
		// arm a Reactor Overload too: x2 is the cap, and the overload is not spent while overcharged
		h.assertTrue(EraTwoMk6Moves.cKeyForTests(p, EraTwoMk6Moves.OVERLOAD_HOLD_TICKS), "hold C arms the overload");
		LivingEntity t = husk(h, p, 0, 4);
		h.runAfterDelay(25, () -> {
			h.assertTrue(IronManComicRouter.fireForTests(p, mk6(), 1, false), "a repulsor while overcharged");
			near(h, lost(t), 2 * EraTwoMk6Moves.REPULSOR_DAMAGE, "x2 (28), not x4");
			h.assertTrue(EraOneMk12State.overloadArmed(p), "the overload is still armed (not spent)");
			h.runAfterDelay(EraTwoMk6Moves.OVERCHARGE_TICKS, () -> {
				h.assertFalse(EraTwoMk6Moves.overcharged(p), "the window closed after 6 s");
				leave(h, p);
				h.succeed();
			});
		});
	}

	// ================================================================== X / Shift+X

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_9", timeoutTicks = 60)
	public void jetBoostFollowsTheAimAndKicksTheFlight(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk6(), 3, false), "the boost fires");
		Vec3 want = EraTwoMk6Moves.jetBoostVelocity(p.getLookAngle(), true);
		h.assertTrue(p.getDeltaMovement().distanceTo(want) < 0.05 && want.z > 1.0, "launched along the aim, got " + p.getDeltaMovement());
		h.assertTrue(EraTwoMk6Moves.jetBoostVelocity(Vec3.directionFromRotation(45f, 0f), true).y >= 0.0, "never into the ground");
		h.assertFalse(TonyStark.abilityReady(p, MK6, EraTwoMk6Moves.JET_BOOST_ID), "its 2 s cooldown runs");
		TonyStark.triggerCooldown(p, MK6, EraTwoMk6Moves.JET_BOOST_ID, 1);
		p.setOnGround(false);
		IronManFlight.setFlying(p, true);
		h.runAfterDelay(2, () -> {
			h.assertTrue(IronManComicRouter.fireForTests(p, mk6(), 3, false), "flying: the kick");
			h.assertTrue(EraTwoMk6Moves.flightSpeedMultiplier(p, TonyStark.state(p), MK6, false) == EraTwoMk6Moves.JET_BOOST_FLY_MULTIPLIER,
					"x1.5 flight speed for 1 s");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_10", timeoutTicks = 40)
	public void barrelRollDodgesSidewaysWithIframes(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk6(), 3, true), "Shift+X rolls");
		Vec3 v = p.getDeltaMovement();
		h.assertTrue(Math.abs(v.x) >= EraTwoMk6Moves.ROLL_GROUND_SPEED - 0.05 && Math.abs(v.z) < 0.1, "a sidestep across the look, got " + v);
		h.assertTrue(EraTwoMk6Moves.invulnerable(p), "i-frames up");
		h.assertTrue(EraTwoMk6Moves.dodges(p, p.damageSources().generic()), "a hit is dodged");
		h.assertFalse(EraTwoMk6Moves.dodges(p, p.damageSources().fellOutOfWorld()), "but not the void");
		h.assertFalse(TonyStark.abilityReady(p, MK6, EraTwoMk6Moves.ROLL_ID), "its 3 s cooldown runs");
		h.runAfterDelay(EraTwoMk6Moves.ROLL_IFRAME_TICKS + 1, () -> {
			h.assertFalse(EraTwoMk6Moves.invulnerable(p), "0.3 s later the i-frames are gone");
			h.assertFalse(EraTwoMk6Moves.dodges(p, p.damageSources().generic()), "hits land again");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== V / Shift+V

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_11", timeoutTicks = 80)
	public void targetingMarksEveryEnemyAndRocketsHomeOnTheMarks(GameTestHelper h) {
		ServerPlayer p = tony(h);
		// two off to the sides (outside the rockets' crosshair cone) -- the marks make the rockets find them
		LivingEntity left = husk(h, p, 2.2, 3.5); // ~32 degrees off the crosshair, clear of the barrier walls
		LivingEntity right = husk(h, p, -2.2, 3.5);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk6(), 5, true), "Shift+V marks");
		h.assertTrue(EraTwoMk6Moves.liveMarkCount(p) == 2, "both enemies within 32 are marked (own batch), got " + EraTwoMk6Moves.liveMarkCount(p));
		h.assertTrue(EraTwoMk6Moves.marksSynced(TonyStark.state(p)) == 2, "the HUD count is synced");
		h.assertFalse(TonyStark.abilityReady(p, MK6, EraTwoMk6Moves.TARGETING_ID), "its 12 s cooldown runs");
		List<LivingEntity> targets = EraTwoMk6Moves.rocketTargets(p);
		h.assertTrue(targets.contains(left) && targets.contains(right), "the marks come first for the rockets");
		float e0 = energy(p);
		h.assertTrue(IronManComicRouter.fireForTests(p, mk6(), 5, false), "V fires a volley");
		h.assertFalse(IronManComicRouter.fireForTests(p, mk6(), 5, false), "the 10-tick volley floor");
		near(h, energy(p), e0 - EraTwoMk6Moves.ROCKETS_ENERGY, "12 a volley");
		List<IronManMissileEntity> rockets = h.getLevel().getEntitiesOfClass(IronManMissileEntity.class, p.getBoundingBox().inflate(6.0));
		h.assertTrue(rockets.size() == EraTwoMk6Moves.ROCKET_COUNT, "4 rockets, got " + rockets.size());
		for (IronManMissileEntity m : rockets) {
			h.assertTrue(m.lockedTarget() == left || m.lockedTarget() == right, "each rocket is locked to a mark");
			h.assertTrue(m.directDamage() == EraTwoMk6Moves.ROCKET_DAMAGE, "8 each");
		}
		h.runAfterDelay(60, () -> {
			near(h, lost(left), 2 * EraTwoMk6Moves.ROCKET_DAMAGE, "two rockets x 8 on one mark");
			near(h, lost(right), 2 * EraTwoMk6Moves.ROCKET_DAMAGE, "two rockets x 8 on the other");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== C

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_12", timeoutTicks = 60)
	public void turboRamHitsEighteenAlongThePath(GameTestHelper h) {
		ServerPlayer p = tony(h);
		LivingEntity a = husk(h, p, 0, 2.5);
		LivingEntity b = husk(h, p, 0.5, 5.0);
		float e0 = energy(p);
		h.assertTrue(EraTwoMk6Moves.cKeyForTests(p, 0), "tap C = the Turbo Ram");
		h.assertTrue(EraTwoMk6Moves.ramBlocks(true) == 8.0 && EraTwoMk6Moves.ramBlocks(false) == 12.0, "8 on the ground, 12 in the air");
		h.runAfterDelay(10, () -> {
			near(h, lost(a), 18f, "the first in the path");
			near(h, lost(b), 18f, "the second (each hit once)");
			nearPlus(h, energy(p), e0 - EraTwoMk6Moves.TURBO_RAM_ENERGY, 7f, "paid its 15 (+ regen)");
			h.assertFalse(TonyStark.abilityReady(p, MK6, EraTwoMk6Moves.RAM_ID), "its 5 s cooldown runs");
			h.assertTrue(TonyStark.abilityReady(p, MK6, EraTwoMk6Moves.OVERLOAD_ID), "the overload's own cooldown is untouched");
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_13", timeoutTicks = 80)
	public void holdingCArmsTheReactorOverload(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertFalse(edge(p, EraTwoMk6Moves.RAM_ID, true), "the press only marks the time");
		h.assertTrue(EraTwoMk6Moves.cHeld(p), "C is down");
		h.runAfterDelay(EraTwoMk6Moves.OVERLOAD_HOLD_TICKS - 6, () -> h.assertFalse(EraOneMk12State.overloadArmed(p), "not yet"));
		h.runAfterDelay(EraTwoMk6Moves.OVERLOAD_HOLD_TICKS + 3, () -> {
			h.assertTrue(EraOneMk12State.overloadArmed(p), "held 1 s: the shared Reactor Overload is armed");
			edge(p, EraTwoMk6Moves.RAM_ID, false);
			h.assertTrue(TonyStark.abilityReady(p, MK6, EraTwoMk6Moves.RAM_ID), "letting go after the hold is not a ram");
			h.assertFalse(TonyStark.abilityReady(p, MK6, EraTwoMk6Moves.OVERLOAD_ID), "the overload's 20 s cooldown runs");
			LivingEntity t = husk(h, p, 0, 4);
			IronManComicRouter.fireForTests(p, mk6(), 1, false);
			near(h, lost(t), 2 * EraTwoMk6Moves.REPULSOR_DAMAGE, "the next hit (a repulsor) lands x2");
			leave(h, p);
			h.succeed();
		});
	}

	// ================================================================== flight + the Flight Boost

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_14")
	public void mk6FliesFasterThanTheMk3(GameTestHelper h) {
		IronManSuit m3 = IronManSuits.byId("mark_iii");
		IronManSuit m6 = mk6();
		h.assertTrue(m6.flightNormalBps() >= m3.flightNormalBps() * 1.25 - 1e-6 && m6.flightSprintBps() >= m3.flightSprintBps() * 1.25 - 1e-6,
				"~25% faster: " + m6.flightNormalBps() + " / " + m6.flightSprintBps() + " vs " + m3.flightNormalBps() + " / " + m3.flightSprintBps());
		DirectionalFlightModel.Tune c3 = DirectionalFlightModel.ironManSuit(m3.flightSpeed(), m3.flightAcceleration(), m3.maxFlightSpeedMps(),
				m3.flightCruiseFor(false), false, false, 1.0);
		DirectionalFlightModel.Tune c6 = DirectionalFlightModel.ironManSuit(m6.flightSpeed(), m6.flightAcceleration(), m6.maxFlightSpeedMps(),
				m6.flightCruiseFor(false), false, false, 1.0);
		DirectionalFlightModel.Tune s3 = DirectionalFlightModel.ironManSuit(m3.flightSpeed(), m3.flightAcceleration(), m3.maxFlightSpeedMps(),
				m3.flightCruiseFor(true), true, false, 1.0);
		DirectionalFlightModel.Tune s6 = DirectionalFlightModel.ironManSuit(m6.flightSpeed(), m6.flightAcceleration(), m6.maxFlightSpeedMps(),
				m6.flightCruiseFor(true), true, false, 1.0);
		h.assertTrue(c6.speed() > c3.speed() && s6.speed() > s3.speed(), "faster cruise and sprint in the flight model");
		h.assertTrue(c6.acceleration() > c3.acceleration(), "quicker take-off / tighter turns (higher acceleration)");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "im_mk6_15", timeoutTicks = 40)
	public void flightBoostDoubleTapRunsAboveSprintAndEndsWithTheSprintFlight(GameTestHelper h) {
		ServerPlayer p = tony(h);
		EraTwoMk6Moves.requestBoost(p);
		h.assertFalse(EraTwoMk6Moves.boostOn(p), "not while standing on the ground");
		p.setOnGround(false);
		IronManFlight.setFlying(p, true);
		p.setSprinting(true);
		EraTwoMk6Moves.requestBoost(p);
		h.assertTrue(EraTwoMk6Moves.boostOn(p), "double tap while sprint-flying: on");
		h.assertTrue(EraTwoMk6Moves.boosting(p), "boosting");
		double mult = EraTwoMk6Moves.flightSpeedMultiplier(p, TonyStark.state(p), MK6, true);
		h.assertTrue(mult == EraTwoMk6Moves.BOOST_MULTIPLIER && EraTwoMk6Moves.boostTopSpeedBps() > EraTwoMk6Moves.FLIGHT_SPRINT_BPS * 1.5,
				"x" + mult + " = " + EraTwoMk6Moves.boostTopSpeedBps() + " b/s, clearly above the sprint's " + EraTwoMk6Moves.FLIGHT_SPRINT_BPS);
		IronManSuit m6 = mk6();
		DirectionalFlightModel.Tune sprint = DirectionalFlightModel.ironManSuit(m6.flightSpeed(), m6.flightAcceleration(), m6.maxFlightSpeedMps(),
				m6.flightCruiseFor(true), true, false, 1.0);
		DirectionalFlightModel.Tune boosted = DirectionalFlightModel.ironManSuit(m6.flightSpeed(), m6.flightAcceleration(), m6.maxFlightSpeedMps(),
				m6.flightCruiseFor(true), true, false, mult);
		h.assertTrue(Math.abs(boosted.speed() * 20.0 - EraTwoMk6Moves.boostTopSpeedBps()) < 0.01 && boosted.speed() > sprint.speed(),
				"the flight model flies it at " + boosted.speed() * 20.0 + " b/s");
		// it drains its own rate instead of the sprint flight's
		float e0 = energy(p);
		IronManEnergy.flightDrainTick(p, m6);
		near(h, e0 - energy(p), EraTwoMk6Moves.BOOST_ENERGY_PER_SECOND / 20f, "10 energy a second while boosting");
		// no time limit: still on a second later
		h.runAfterDelay(20, () -> {
			h.assertTrue(EraTwoMk6Moves.boostOn(p), "no time limit");
			p.setSprinting(false);
			EraTwoMk6Moves.tickForTests(p);
			h.assertFalse(EraTwoMk6Moves.boostOn(p), "sprint flight stopped: the boost ends");
			h.assertTrue(EraTwoMk6Moves.flightSpeedMultiplier(p, TonyStark.state(p), MK6, false) == 1.0, "back to normal speed");
			leave(h, p);
			h.succeed();
		});
	}
}
