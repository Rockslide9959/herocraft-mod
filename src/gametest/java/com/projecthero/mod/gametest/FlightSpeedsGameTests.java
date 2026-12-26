package com.projecthero.mod.gametest;

import com.projecthero.mod.flight.DirectionalFlightModel;
import com.projecthero.mod.flight.FlightBoost;
import com.projecthero.mod.flight.FlightSpeeds;
import com.projecthero.mod.flight.PhysicsFlightModel;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.kryptonian.KryptonianFlight;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanFlight;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the user's flight table, the one shared boost, and the easing-down at the edge of the loaded chunks. */
public class FlightSpeedsGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(3.5, 4, 3.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setOnGround(false);
		return p;
	}

	/** Fly level along +Z for 5 s from a standstill, holding W; the distance covered in the last second (blocks/s). */
	static double flown(DirectionalFlightModel.Tune tune) {
		Vec3 look = new Vec3(0, 0, 1);
		Vec3 v = Vec3.ZERO;
		Vec3 pos = Vec3.ZERO;
		Vec3 at80 = null;
		for (int tick = 1; tick <= 100; tick++) {
			Vec3 wanted = DirectionalFlightModel.wantedVelocity(look, 0f, 1f, 0f, 0, tune);
			v = DirectionalFlightModel.step(v, wanted, true, tune, false);
			pos = pos.add(v); // DirectionalFlight moves the player by exactly this velocity each tick
			if (tick == 80) {
				at80 = pos;
			}
		}
		return pos.subtract(at80).horizontalDistance();
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		h.getLevel().getServer().getPlayerList().remove(p);
	}

	private static void is(GameTestHelper h, double cruise, double sprint, double boost, FlightSpeeds... flights) {
		for (FlightSpeeds f : flights) {
			h.assertTrue(f.bps(false, false) == cruise && f.bps(true, false) == sprint && f.bps(true, true) == boost, f + " flies "
					+ f.cruise + " / " + f.sprint + " / " + f.boost + ", want " + cruise + " / " + sprint + " / " + boost);
			h.assertTrue(f.bps(false, true) == cruise, f + ": the boost only counts while sprinting");
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theUsersTable(GameTestHelper h) {
		is(h, 20, 110, 150, FlightSpeeds.SILVER_SURFER);
		is(h, 20, 65, 100, FlightSpeeds.KRYPTONIAN, FlightSpeeds.SENTRY, FlightSpeeds.NOVA, FlightSpeeds.SHAZAM, FlightSpeeds.JETRAY);
		is(h, 18, 55, 80, FlightSpeeds.THOR, FlightSpeeds.GREEN_LANTERN, FlightSpeeds.ADAM_WARLOCK, FlightSpeeds.FLIGHT_POWER);
		is(h, 20, 55, 75, FlightSpeeds.VILTRUMITE);
		is(h, 17, 45, 65, FlightSpeeds.VISION, FlightSpeeds.STARFIRE, FlightSpeeds.DOCTOR_FATE, FlightSpeeds.MAX_STEEL, FlightSpeeds.BLUE_BEETLE);
		is(h, 16, 36, 50, FlightSpeeds.FALCON, FlightSpeeds.CYBORG, FlightSpeeds.RAVEN, FlightSpeeds.HAWK_MOTH, FlightSpeeds.HEATBLAST, FlightSpeeds.STINKFLY,
				FlightSpeeds.BIG_CHILL, FlightSpeeds.GHOSTFREAK, FlightSpeeds.BEAST_BOY_WINGS, FlightSpeeds.WORTHY);
		is(h, 15, 25, 35, FlightSpeeds.UNDEAD);
		is(h, 15, 20, 25, FlightSpeeds.BEAST_BOY_SMALL);
		is(h, 15, 25, 35, FlightSpeeds.ironMan("mark_1_v2"), FlightSpeeds.ironMan("mark_4"), FlightSpeeds.ironMan("mark_8")); // Mk II, Mk IV, Hulkbuster
		is(h, 16, 36, 50, FlightSpeeds.ironMan("mark_iii"), FlightSpeeds.ironMan("mark_v"));
		is(h, 17, 40, 58, FlightSpeeds.ironMan("mark_6")); // Mk VII
		is(h, 17, 45, 65, FlightSpeeds.ironMan("mark_2"), FlightSpeeds.ironMan("mark_9")); // Mk VI, Mk IX
		is(h, 20, 60, 120, FlightSpeeds.ironMan("mark_vii")); // Mk VIII
		Object[][] saiyan = { { SaiyanForm.BASE, 45, 65 }, { SaiyanForm.KAIOKEN_1, 47, 68 }, { SaiyanForm.KAIOKEN_2, 49, 71 }, { SaiyanForm.KAIOKEN_3, 51, 74 },
				{ SaiyanForm.SSJ, 49, 71 }, { SaiyanForm.SSJ_FULL, 50, 74 }, { SaiyanForm.SSJ2, 53, 78 }, { SaiyanForm.SSJ3, 56, 84 }, { SaiyanForm.SSJ4, 59, 89 },
				{ SaiyanForm.SSG, 62, 94 }, { SaiyanForm.UI_SIGN, 63, 96 }, { SaiyanForm.SSB, 65, 100 }, { SaiyanForm.SSB_KAIOKEN, 68, 105 },
				{ SaiyanForm.MASTERED_UI, 70, 110 } };
		for (Object[] s : saiyan) {
			is(h, 15, (int) s[1], (int) s[2], FlightSpeeds.saiyan((SaiyanForm) s[0]));
		}
		for (FlightSpeeds f : FlightSpeeds.values()) {
			h.assertTrue(f.cruise >= 15 && f.cruise <= 20 && f.sprint >= f.cruise && f.boost >= f.sprint, f + ": cruise 15 to 20, then faster");
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void bothFlightModesSettleOnTheTable(GameTestHelper h) {
		Vec3 look = new Vec3(0, 0, 1);
		for (FlightSpeeds f : FlightSpeeds.values()) {
			for (double bps : new double[] { f.cruise, f.sprint, f.boost }) {
				DirectionalFlightModel.Tune tune = DirectionalFlightModel.kryptonian(bps);
				Vec3 v = Vec3.ZERO;
				Vec3 physics = Vec3.ZERO;
				for (int i = 0; i < 600; i++) {
					v = DirectionalFlightModel.step(v, DirectionalFlightModel.wantedVelocity(look, 0f, 1f, 0f, 0, tune), true, tune, false);
					physics = PhysicsFlightModel.step(physics, look, 1f, 0, tune, false);
				}
				h.assertTrue(Math.abs(v.length() * 20.0 - bps) < 0.1, f + ": directional flight settles at " + v.length() * 20.0 + ", want " + bps);
				h.assertTrue(Math.abs(physics.length() * 20.0 - bps) < 1.0, f + ": physics flight settles at " + physics.length() * 20.0 + ", want " + bps);
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void burstsNeverStackOnTheBoost(GameTestHelper h) {
		h.assertTrue(FlightSpeeds.SHAZAM.bps(false, false, 1.6) == 32.0, "a burst lifts cruise");
		h.assertTrue(FlightSpeeds.SHAZAM.bps(true, true, 1.6) == 104.0, "boosting, the faster of the two counts");
		h.assertTrue(FlightSpeeds.SHAZAM.bps(true, true, 1.2) == 100.0, "never both");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theBoostNeedsSprintFlightAndEndsWithIt(GameTestHelper h) {
		ServerPlayer p = mock(h);
		Kryptonian.grant(p);
		p.setSprinting(true);
		h.assertFalse(FlightBoost.request(p), "on foot: no boost");
		p.setSprinting(false);
		KryptonianFlight.start(p);
		h.assertTrue(FlightSpeeds.of(p) == FlightSpeeds.KRYPTONIAN, "flying, got " + FlightSpeeds.of(p));
		h.assertFalse(FlightBoost.request(p), "cruising: no boost");
		h.assertTrue(FlightBoost.cost(p) == 1f, "normal cost");
		p.setSprinting(true);
		h.assertTrue(FlightBoost.request(p) && FlightBoost.on(p), "sprint-flying: the boost is on");
		h.assertTrue(FlightBoost.cost(p) == 2f, "double cost");
		h.assertFalse(FlightBoost.request(p), "already on");
		FlightBoost.tick(p);
		h.assertTrue(FlightBoost.on(p), "no time limit");
		p.setSprinting(false);
		h.assertFalse(FlightBoost.on(p), "over the moment the sprint flight ends");
		FlightBoost.tick(p);
		p.setSprinting(true);
		h.assertFalse(FlightBoost.on(p), "and sprinting again needs a new double press");
		h.assertTrue(FlightBoost.request(p), "which works");
		KryptonianFlight.stop(p, false);
		FlightBoost.tick(p);
		h.assertFalse(FlightBoost.on(p), "landing ends it too");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSaiyanBoostsInEveryForm(GameTestHelper h) {
		ServerPlayer p = mock(h);
		Saiyan.grant(p);
		SaiyanFlight.start(p);
		h.assertTrue(FlightSpeeds.of(p) == FlightSpeeds.SAIYAN_BASE, "Base, got " + FlightSpeeds.of(p));
		p.setSprinting(true);
		h.assertTrue(FlightBoost.request(p), "boosting");
		SaiyanForms.set(p, SaiyanForm.SSB);
		h.assertTrue(FlightSpeeds.of(p) == FlightSpeeds.SAIYAN_SSB && Saiyan.boosting(p), "changing form keeps the boost, at the new form's speed");
		SaiyanFlight.stop(p);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void fastFliersEaseDownAtTheEdgeOfTheWorld(GameTestHelper h) {
		Vec3 v = new Vec3(0, 0, 7.5); // 150 b/s
		h.assertTrue(com.projecthero.mod.flight.FlightChunks.ahead(1.0) == 0 && com.projecthero.mod.flight.FlightChunks.ahead(5.0) == 13
				&& com.projecthero.mod.flight.FlightChunks.ahead(50.0) == 16, "only fast fliers load the world ahead, and never without end");
		h.assertTrue(DirectionalFlightModel.edgeLimit(v, DirectionalFlightModel.SUPERSONIC_LOOK).equals(v), "plenty of loaded world ahead: full speed");
		double last = v.length();
		for (double clear = DirectionalFlightModel.SUPERSONIC_LOOK; clear >= 0; clear -= 4) {
			double speed = DirectionalFlightModel.edgeLimit(v, clear).length();
			h.assertTrue(speed <= last + 1.0e-9, "slower as the edge comes closer");
			h.assertTrue(speed <= Math.max(clear, DirectionalFlightModel.EDGE_CREEP) + 1.0e-9, "never past the edge in one tick (" + speed + " with " + clear + " clear)");
			last = speed;
		}
		h.assertTrue(last == DirectionalFlightModel.EDGE_CREEP, "a creep at the very edge, never a dead stop");
		h.succeed();
	}
}
