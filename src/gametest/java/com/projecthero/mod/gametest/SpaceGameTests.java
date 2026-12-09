package com.projecthero.mod.gametest;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceGravity;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.SpaceMath;
import com.projecthero.mod.space.item.OxygenTankItem;
import com.projecthero.mod.space.oxygen.SpaceLifeSupport;
import com.projecthero.mod.space.oxygen.SpaceOxygen;
import com.projecthero.mod.space.worldgen.PlanetTerrain;
import com.projecthero.mod.space.worldgen.SpaceRocks;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space travel, phase 1. GameTestServer has no datapack dimensions, so the transitions, the air, the life-support rules,
 * the gravity and the nav maths are tested as the pure functions they are built on (SpaceMath, SpaceBodies, SpaceOxygen.step,
 * SpaceGravity, PlanetTerrain, SpaceRocks), plus the registrations.
 */
public class SpaceGameTests implements FabricGameTest {
	private static boolean near(double a, double b, double eps) {
		return Math.abs(a - b) <= eps;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceEarthWrapIsOneToOne(GameTestHelper helper) {
		for (double x : new double[] { 0, 500, -500, 1023, -1024, 2048, 5000, -123456.5, 29_000_000 }) {
			double w = SpaceMath.wrap(x);
			helper.assertTrue(w >= -SpaceMath.WRAP_HALF && w < SpaceMath.WRAP_HALF, "wrap(" + x + ") = " + w + " stays in the window");
			helper.assertTrue(near(SpaceMath.unwrap(w, x), x, 1e-6), "back down where you went up: " + x);
			// fly 3000 blocks in space and come down 3000 blocks away (1:1, never folded)
			helper.assertTrue(near(SpaceMath.unwrap(w + 3000, x), x + 3000, 1e-6), "3000 blocks in space = 3000 on Earth from " + x);
		}
		helper.assertTrue(SpaceMath.wrap(100) == 100 && near(SpaceMath.wrap(2148), 100, 1e-9), "wrap period is 2048");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceHandOffLinesAndPositions(GameTestHelper helper) {
		helper.assertTrue(!SpaceMath.earthToSpace(2_999.9) && SpaceMath.earthToSpace(3_000) && !SpaceMath.earthToSpace(2_000), "Earth -> space at Y 3,000 (v0.18.2)");
		helper.assertTrue(SpaceMath.spaceToEarth(-0.1) && !SpaceMath.spaceToEarth(0), "space -> Earth below Y 0");
		Vec3 s = SpaceMath.earthToSpacePos(new Vec3(5000, 3_000, -300));
		helper.assertTrue(near(s.y, SpaceMath.SPACE_ARRIVAL_Y, 1e-9) && !SpaceMath.spaceToEarth(s.y), "arrive above the floor (no bounce)");
		Vec3 e = SpaceMath.spaceToEarthPos(new Vec3(s.x, -1, s.z), 5000, -300);
		helper.assertTrue(near(e.x, 5000, 1e-6) && near(e.z, -300, 1e-6), "same column back down");
		helper.assertTrue(!SpaceMath.earthToSpace(e.y), "arrive below the hand-off line (no bounce)");
		// altitude is continuous across the hand-off (within the arrival offsets)
		double before = SpaceMath.earthAltitude(true, false, 3_000), after = SpaceMath.earthAltitude(false, true, s.y);
		helper.assertTrue(Math.abs(after - before) <= 10, "altitude jumps at most 10 blocks: " + before + " -> " + after);
		helper.succeed();
	}

	/** v0.18.2 (user): beds don't explode in space. The dimension types (GameTestServer has no datapack dimensions, so read the files). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceBedsWorkAndSetSpawn(GameTestHelper helper) {
		for (String d : new String[] { "moon", "mars", "icy_moon", "space", "galactus_orbit", "trials" }) {
			com.google.gson.JsonObject j = dimType(d);
			helper.assertTrue(j.get("bed_works").getAsBoolean(), "a bed doesn't explode in " + d);
			boolean settle = !d.equals("galactus_orbit") && !d.equals("trials");
			helper.assertTrue(j.get("respawn_anchor_works").getAsBoolean() == settle, "anchors work in " + d + ": " + settle);
		}
		for (var k : java.util.List.of(SpaceDimensions.MOON, SpaceDimensions.MARS, SpaceDimensions.ICY_MOON, SpaceDimensions.SPACE)) {
			helper.assertTrue(com.projecthero.mod.space.SpaceBeds.settles(k) && !com.projecthero.mod.space.SpaceBeds.arena(k), "a bed sets spawn in " + k.location());
		}
		helper.assertTrue(com.projecthero.mod.space.SpaceBeds.arena(com.projecthero.mod.galactus.orbit.GalactusOrbit.DIMENSION)
				&& com.projecthero.mod.space.SpaceBeds.arena(com.projecthero.mod.space.mars.trials.place.TrialsPlan.TRIALS), "arenas are inert");
		helper.assertTrue(!com.projecthero.mod.space.SpaceBeds.settles(Level.OVERWORLD) && !com.projecthero.mod.space.SpaceBeds.settles(Level.NETHER)
				&& !com.projecthero.mod.space.SpaceBeds.arena(Level.OVERWORLD), "vanilla rules elsewhere");
		// on Earth a bed still sets spawn the normal way (the mixin leaves natural dimensions alone)
		net.minecraft.server.level.ServerPlayer p = helper.makeMockServerPlayerInLevel();
		net.minecraft.core.BlockPos bed = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
		helper.getLevel().setBlockAndUpdate(bed, net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState());
		p.moveTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 1.5);
		p.startSleepInBed(bed);
		helper.assertTrue(bed.equals(p.getRespawnPosition()) && p.getRespawnDimension() == helper.getLevel().dimension(), "bed set spawn: " + p.getRespawnPosition());
		helper.succeed();
	}

	private static com.google.gson.JsonObject dimType(String name) {
		try (var in = SpaceGameTests.class.getResourceAsStream("/data/projecthero/dimension_type/" + name + ".json")) {
			return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (java.io.IOException e) {
			throw new RuntimeException(e);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceOverworldSkyIsVanillaUpToTheBuildLimit(GameTestHelper helper) {
		for (double y : new double[] { -64, 64, 200, 319, 320 }) {
			helper.assertTrue(SpaceMath.navyFade(y) == 0 && SpaceMath.blackFade(y) == 0 && SpaceMath.starFade(y) == 0 && SpaceMath.earthFade(y) == 0
					&& SpaceMath.planetFade(y) == 0 && SpaceMath.fogThin(y) == 0 && !SpaceMath.fullSpaceSky(y), "vanilla sky at Y " + y);
		}
		helper.assertTrue(SpaceMath.navyFade(600) == 1 && SpaceMath.blackFade(1800) == 1 && SpaceMath.earthFade(1350) == 1
				&& SpaceMath.planetFade(2250) == 1, "fades complete");
		helper.assertTrue(SpaceMath.fullSpaceSky(2_999), "the full space sky well before the hand-off");
		float last = -1;
		for (int y = 320; y <= 7000; y += 50) {
			float b = SpaceMath.blackFade(y);
			helper.assertTrue(b >= last, "the sky only darkens going up (Y " + y + ")");
			last = b;
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceAirThinsAndOxygenSteps(GameTestHelper helper) {
		helper.assertTrue(SpaceDimensions.airThinness(Level.OVERWORLD, 900) == 0f, "breathable to Y 900");
		helper.assertTrue(near(SpaceDimensions.airThinness(Level.OVERWORLD, 1950), 0.5, 1e-6), "half way at Y 1950");
		helper.assertTrue(SpaceDimensions.airThinness(Level.OVERWORLD, 3_000) == 1f, "none at Y 3,000");
		for (var d : new java.util.List[] { java.util.List.of(SpaceDimensions.SPACE, SpaceDimensions.MOON, SpaceDimensions.MARS, SpaceDimensions.ICY_MOON) }) {
			for (Object k : d) {
				@SuppressWarnings("unchecked")
				var key = (net.minecraft.resources.ResourceKey<Level>) k;
				helper.assertTrue(SpaceDimensions.airThinness(key, 64) == 1f, "no air in " + key.location());
			}
		}
		helper.assertTrue(SpaceDimensions.airThinness(Level.NETHER, 5000) == 0f, "the Nether is not space");

		// one tick of no air without life support takes exactly 1/LUNG_TICKS of breath (step size, not totals)
		SpaceOxygen.Step s = SpaceOxygen.step(1f, SpaceLifeSupport.ERA_ONE_RESERVE, 1f, SpaceLifeSupport.Kind.NONE, false, 0);
		helper.assertTrue(near(1f - s.lungs(), 1f / SpaceOxygen.LUNG_TICKS, 1e-6) && s.supply() == SpaceOxygen.Supply.LUNGS, "lungs drain per tick");
		SpaceOxygen.Step half = SpaceOxygen.step(1f, 0, 0.5f, SpaceLifeSupport.Kind.NONE, false, 0);
		helper.assertTrue(near(1f - half.lungs(), 0.5f / SpaceOxygen.LUNG_TICKS, 1e-6), "thin air drains at its thinness");
		SpaceOxygen.Step empty = SpaceOxygen.step(0f, 0, 1f, SpaceLifeSupport.Kind.NONE, false, 0);
		helper.assertTrue(empty.lungs() == 0f, "never below zero");
		SpaceOxygen.Step back = SpaceOxygen.step(0.5f, 0, 0f, SpaceLifeSupport.Kind.NONE, false, 0);
		helper.assertTrue(near(back.lungs() - 0.5f, SpaceOxygen.REFILL_PER_TICK, 1e-6) && back.supply() == SpaceOxygen.Supply.AIR, "refills in air");
		SpaceOxygen.Step sealed = SpaceOxygen.step(0.5f, 0, 1f, SpaceLifeSupport.Kind.IMMUNE, false, 0);
		helper.assertTrue(sealed.lungs() > 0.5f && sealed.supply() == SpaceOxygen.Supply.SEALED, "life support never uses air");
		SpaceOxygen.Step suit = SpaceOxygen.step(1f, 100, 1f, SpaceLifeSupport.Kind.SUIT_RESERVE, false, 0);
		helper.assertTrue(near(suit.reserve(), 99, 1e-6) && suit.lungs() == 1f && suit.supply() == SpaceOxygen.Supply.SUIT_RESERVE, "Era I reserve first");
		SpaceOxygen.Step suitOut = SpaceOxygen.step(1f, 0, 1f, SpaceLifeSupport.Kind.SUIT_RESERVE, false, 0);
		helper.assertTrue(suitOut.supply() == SpaceOxygen.Supply.LUNGS, "an empty reserve falls back to your breath");
		SpaceOxygen.Step tank = SpaceOxygen.step(1f, 0, 1f, SpaceLifeSupport.Kind.NONE, true, 50);
		helper.assertTrue(tank.tankUse() == 1 && tank.lungs() == 1f && tank.supply() == SpaceOxygen.Supply.TANK, "helmet + tank: 1 tick per tick");
		SpaceOxygen.Step tankThin = SpaceOxygen.step(1f, 0, 0.1f, SpaceLifeSupport.Kind.NONE, true, 50);
		helper.assertTrue(tankThin.tankUse() == 0, "the tank is saved in barely thin air");
		helper.assertTrue(SpaceLifeSupport.ERA_ONE_RESERVE == 1200, "Era I reserve is 60 s");
		helper.assertTrue(SpaceOxygen.secondsLeft(1f, 1f) == SpaceOxygen.LUNG_TICKS / 20, "a full breath lasts 20 s in vacuum");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceLifeSupportRules(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(SpaceLifeSupport.of(p) == SpaceLifeSupport.Kind.NONE, "a plain player needs air");
		helper.assertTrue(SpaceLifeSupport.ironMan(p) == SpaceLifeSupport.Kind.NONE, "no suit, no seal");
		helper.assertTrue(SpaceLifeSupport.SPACE_ALIENS.contains("way_big") && !SpaceLifeSupport.SPACE_ALIENS.contains("heatblast"),
				"the vacuum aliens list");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceGravityFactorsAndFalls(GameTestHelper helper) {
		helper.assertTrue(SpaceDimensions.gravityFactor(Level.OVERWORLD) == 1.0 && SpaceDimensions.gravityFactor(SpaceDimensions.SPACE) == 0.0
				&& SpaceDimensions.gravityFactor(SpaceDimensions.MOON) == 0.17 && SpaceDimensions.gravityFactor(SpaceDimensions.MARS) == 0.38
				&& SpaceDimensions.gravityFactor(SpaceDimensions.ICY_MOON) == 0.13, "gravity per dimension");
		helper.assertTrue(near(SpaceMath.terminalSpeed(1), 3.92, 1e-6), "Earth terminal speed is vanilla's");
		// at the Moon's terminal speed a landing doesn't hurt (equivalent fall under 3 blocks)
		helper.assertTrue(SpaceMath.equivalentFallDistance(SpaceMath.terminalSpeed(0.17)) < 3f, "Moon terminal landing is safe");
		helper.assertTrue(SpaceMath.cappedFallDistance(300f, 0.6, 0.17) < 3f, "a 300-block drop on the Moon hurts like its speed");
		helper.assertTrue(SpaceMath.cappedFallDistance(50f, 3.0, 1.0) == 50f, "Earth falls unchanged");
		helper.assertTrue(SpaceMath.equivalentFallDistance(SpaceMath.terminalSpeed(0.38)) > 3f, "Mars terminal landings still sting");
		// push-off direction: forward follows the look
		Vec3 f = SpaceGravity.pushDirection(0, 0, new Vec3(0, 0, 1), false);
		helper.assertTrue(near(f.z, 1, 1e-6) && near(f.x, 0, 1e-6), "yaw 0 forward is +Z");
		Vec3 up = SpaceGravity.pushDirection(0, -90, new Vec3(0, 0, 1), false);
		helper.assertTrue(near(up.y, 1, 1e-6), "looking up pushes up");
		Vec3 left = SpaceGravity.pushDirection(0, 0, new Vec3(1, 0, 0), false);
		helper.assertTrue(near(left.x, 1, 1e-6), "A (strafe left) at yaw 0 is +X");
		helper.assertTrue(SpaceBodies.inRingZone(SpaceBodies.GIANT_CENTRE.x + 800, SpaceBodies.GIANT_CENTRE.y, SpaceBodies.GIANT_CENTRE.z)
				&& !SpaceBodies.inRingZone(SpaceBodies.GIANT_CENTRE.x + 800, SpaceBodies.GIANT_CENTRE.y + 60, SpaceBodies.GIANT_CENTRE.z),
				"the ring band's pull is only in the band");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceBodiesLandingStormAndDistances(GameTestHelper helper) {
		long t = 0;
		Vec3 moon = SpaceBodies.MOON.centre(t);
		helper.assertTrue(SpaceBodies.landingAt(moon, t) == SpaceBodies.MOON, "inside the Moon's air you land");
		helper.assertTrue(SpaceBodies.landingAt(moon.add(0, SpaceBodies.MOON.atmosphere() + 1, 0), t) == null, "just outside you don't");
		helper.assertTrue(SpaceBodies.landingAt(SpaceBodies.GIANT_CENTRE, t) == null, "the giant can't be landed on");
		helper.assertTrue(SpaceBodies.inStorm(SpaceBodies.GIANT_CENTRE.add(400, 0, 0), t) && !SpaceBodies.inStorm(SpaceBodies.GIANT_CENTRE.add(600, 0, 0), t),
				"storm cube 480");
		// v0.17.7 cubes: the air and the storm are cubes turning with the planet
		Vec3 corner = moon.add(120, 120, 120);
		helper.assertTrue(SpaceBodies.landingAt(corner, t) == SpaceBodies.MOON, "a corner of the Moon's air cube still lands you (no sphere cut-off)");
		helper.assertTrue(SpaceBodies.landingAt(moon.add(SpaceBodies.MOON.atmosphere() + 1, 0, 0), t) == null, "just off a face you don't");
		long eighth = SpaceBodies.SPIN_PERIOD / 8; // a 45 degree turn: the cube's corner now points along +X
		helper.assertTrue(near(SpaceBodies.spin(SpaceBodies.Kind.MOON, eighth), Math.PI / 4, 1e-9), "an eighth of a turn is 45 degrees");
		Vec3 moonLater = SpaceBodies.MOON.centre(eighth);
		helper.assertTrue(SpaceBodies.landingAt(moonLater.add(SpaceBodies.MOON.atmosphere() + 20, 0, 0), eighth) == SpaceBodies.MOON,
				"turned 45 degrees, the air cube's corner reaches past the face distance");
		// the visible cube always sits inside its air cube, whatever the spin
		for (SpaceBodies.Body b : SpaceBodies.ALL) {
			helper.assertTrue(b.atmosphere() > b.radius() + 30, b.id() + " air (or storm) sits off every face");
		}
		// the spinning storm cube never reaches the ring band's pull: its corners sweep r = 480 * sqrt 2 in the ring plane
		helper.assertTrue(SpaceBodies.GIANT.atmosphere() * Math.sqrt(2) < SpaceBodies.RING_INNER - 12, "storm corners clear the ring band");
		for (int i = 0; i < 16; i++) {
			long ti = SpaceBodies.GIANT_SPIN_PERIOD * i / 16;
			for (double a = 0; a < Math.PI * 2; a += Math.PI / 32) {
				double r = SpaceBodies.RING_INNER - 12 + 0.01;
				Vec3 p = SpaceBodies.GIANT_CENTRE.add(Math.cos(a) * r, 0, Math.sin(a) * r);
				helper.assertTrue(!SpaceBodies.inStorm(p, ti), "the ring band's inner edge is never in the storm");
			}
		}
		helper.assertTrue(near(SpaceBodies.cubeDistance(SpaceBodies.MARS, SpaceBodies.MARS_CENTRE.add(0, 200, 0), 0, SpaceBodies.MARS.radius()), 90, 1e-9),
				"distance to a cube's face");
		helper.assertTrue(SpaceBodies.forSurface(SpaceDimensions.MARS) == SpaceBodies.MARS, "Mars' surface is Mars");
		// the Moon moves a little along its orbit, never far
		Vec3 m2 = SpaceBodies.MOON.centre(SpaceBodies.MOON_ORBIT_PERIOD / 4);
		helper.assertTrue(near(m2.distanceTo(new Vec3(0, SpaceBodies.MOON_ORBIT_Y, 0)), SpaceBodies.MOON_ORBIT_RADIUS, 1e-6), "Moon orbit radius");
		// distances: from the middle of the Earth window a 15 b/s flier reaches the Moon in about a minute, Mars in a few
		Vec3 start = new Vec3(0, SpaceMath.SPACE_ARRIVAL_Y, 0);
		double moonSec = SpaceMath.travelSeconds(start.distanceTo(moon) - SpaceBodies.MOON.atmosphere(), 15);
		double marsSec = SpaceMath.travelSeconds(start.distanceTo(SpaceBodies.MARS_CENTRE) - SpaceBodies.MARS.atmosphere(), 15);
		helper.assertTrue(moonSec > 20 && moonSec < 90, "Moon in ~1 min at 15 b/s: " + moonSec);
		helper.assertTrue(marsSec > 120 && marsSec < 300, "Mars in a few minutes at 15 b/s: " + marsSec);
		helper.assertTrue(SpaceBodies.nearest(start, t) == SpaceBodies.MOON, "the Moon is nearest Earth");
		// the planets sit outside the belt's blocks and the giant outside it
		helper.assertTrue(!SpaceBodies.inBelt(SpaceBodies.MARS_CENTRE.x, SpaceBodies.MARS_CENTRE.y, SpaceBodies.MARS_CENTRE.z), "Mars inside the belt");
		double giantR = Math.hypot(SpaceBodies.GIANT_CENTRE.x, SpaceBodies.GIANT_CENTRE.z);
		helper.assertTrue(giantR - SpaceBodies.RING_OUTER > SpaceBodies.BELT_OUTER, "the giant and its ring are past the belt");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spacePlanetArrivalAndDepartureMatch(GameTestHelper helper) {
		double[] spot = SpaceMath.arrivalSpot(10, -20);
		helper.assertTrue(near(spot[0], 80, 1e-9) && near(spot[1], -160, 1e-9), "arrival spot x8");
		Vec3 c = new Vec3(100, 500, 100);
		Vec3 out = SpaceMath.departurePos(c, 130, spot[0], spot[1]);
		helper.assertTrue(out.distanceTo(c) > 130, "leaving puts you outside the air (no instant re-landing)");
		// v0.17.7 cubes: outside the air cube at every spin, from anywhere on the surface
		for (double[] sp : new double[][] { spot, { 600, 500 }, { -900, 0 }, { 100_000, 0 }, { 0, 0 }, { 700, -700 } }) {
			Vec3 o = SpaceMath.departurePos(c, 130, sp[0], sp[1]);
			for (double a = 0; a < Math.PI * 2; a += Math.PI / 36) {
				helper.assertTrue(SpaceBodies.cubeNorm(SpaceBodies.local(o.subtract(c), a)) >= 130 + 16 - 1e-6,
						"departure clears the air cube at any spin: " + sp[0] + ", " + sp[1]);
			}
		}
		Vec3 dir = SpaceMath.departureDir(130, spot[0], spot[1]);
		helper.assertTrue(dir.y > 0 && near(dir.length(), 1, 1e-9), "heading away, upward");
		// the spot you left from maps back near itself
		double back = Math.hypot(out.x - c.x - 10, out.z - c.z + 20);
		helper.assertTrue(back < 30, "departure side matches the surface spot: " + back);
		Vec3 far = SpaceMath.departurePos(c, 130, 100_000, 0);
		helper.assertTrue(far.distanceTo(c) > 130 && far.y > c.y, "a far-off surface spot still leaves from the top half");
		Vec3 v = SpaceMath.arrivalVelocity(new Vec3(3, 4, 0));
		helper.assertTrue(v.y < 0 && v.length() <= 2.0 + 1e-9, "arrive falling, speed capped");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceNavBearings(GameTestHelper helper) {
		Vec3 o = Vec3.ZERO;
		helper.assertTrue(near(SpaceMath.relativeBearing(o, new Vec3(0, 0, 10), 0), 0, 1e-6), "ahead at yaw 0 (+Z)");
		helper.assertTrue(near(SpaceMath.relativeBearing(o, new Vec3(-10, 0, 0), 0), 90, 1e-6), "-X is to the right at yaw 0");
		helper.assertTrue(near(Math.abs(SpaceMath.relativeBearing(o, new Vec3(0, 0, -10), 0)), 180, 1e-6), "behind");
		helper.assertTrue(near(SpaceMath.relativeBearing(o, new Vec3(-10, 0, 0), 90), 0, 1e-6), "yaw 90 looks at -X");
		helper.assertTrue(near(SpaceMath.elevation(o, new Vec3(0, 10, 0)), 90, 1e-6), "straight up");
		helper.assertTrue(near(SpaceMath.distanceToSurface(o, new Vec3(100, 0, 0), 30), 70, 1e-9), "distance to the surface");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceTerrainIsDeterministicAndSane(GameTestHelper helper) {
		for (PlanetTerrain.Planet planet : PlanetTerrain.Planet.values()) {
			PlanetTerrain a = new PlanetTerrain(planet, 1234L), b = new PlanetTerrain(planet, 1234L);
			int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
			for (int x = -2000; x <= 2000; x += 37) {
				for (int z = -2000; z <= 2000; z += 41) {
					int h = a.surfaceHeight(x, z);
					helper.assertTrue(h == b.surfaceHeight(x, z), planet + " same seed, same ground");
					min = Math.min(min, h);
					max = Math.max(max, h);
				}
			}
			helper.assertTrue(min > -40 && max < 300, planet + " surface stays in the world: " + min + ".." + max);
			helper.assertTrue(max - min >= 8, planet + " isn't flat: " + min + ".." + max);
			helper.assertTrue(a.blockAt(0, -64, 0, 70, -64).is(net.minecraft.world.level.block.Blocks.BEDROCK), planet + " bedrock floor");
		}
		PlanetTerrain moon = new PlanetTerrain(PlanetTerrain.Planet.MOON, 99L);
		helper.assertTrue(moon.blockAt(5, 70, 5, 71, -64).is(SpaceBlocks.REGOLITH) || moon.blockAt(5, 70, 5, 71, -64).is(SpaceBlocks.MOON_ROCK)
				|| moon.blockAt(5, 70, 5, 71, -64).is(net.minecraft.world.level.block.Blocks.ANDESITE)
				|| moon.blockAt(5, 70, 5, 71, -64).is(SpaceBlocks.MOON_POWDER) || moon.blockAt(5, 70, 5, 71, -64).is(SpaceBlocks.SHADOW_ROCK), // v0.18.2 regions; phase 2: bare crater walls
				"the Moon's surface is regolith or moon rock");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceAsteroidsAndRingHaveOre(GameTestHelper helper) {
		SpaceRocks r = new SpaceRocks(42L);
		helper.assertTrue(SpaceRocks.beltDensity(0, 600) == 0 && SpaceRocks.beltDensity(3700, 600) > 0.3, "asteroids only in the belt");
		int asteroids = 0, ores = 0, rock = 0;
		for (long i = 3500 / SpaceRocks.ASTEROID_CELL; i < 3900 / SpaceRocks.ASTEROID_CELL; i++) {
			for (long j = 450 / SpaceRocks.ASTEROID_CELL; j < 750 / SpaceRocks.ASTEROID_CELL; j++) {
				SpaceRocks.Asteroid a = r.asteroidAt(i, j, 0);
				if (a == null) {
					continue;
				}
				asteroids++;
				helper.assertTrue(a.r() >= SpaceRocks.ASTEROID_MIN_R && a.r() <= SpaceRocks.ASTEROID_MAX_R, "asteroid size");
				for (int dx = -(int) a.r(); dx <= a.r(); dx++) {
					for (int dy = -(int) a.r(); dy <= a.r(); dy++) {
						var s = r.asteroidBlock(a, (int) a.x() + dx, (int) a.y() + dy, (int) a.z());
						if (s == null) {
							continue;
						}
						if (s.is(SpaceBlocks.METEORIC_IRON_ORE) || s.is(SpaceBlocks.STARDUST_ORE)) {
							ores++;
						} else if (s.is(SpaceBlocks.ASTEROID_ROCK)) {
							rock++;
						}
					}
				}
			}
		}
		helper.assertTrue(asteroids > 3, "the belt has asteroids: " + asteroids);
		helper.assertTrue(rock > 0 && ores > 0, "asteroids are rock with ore inside: " + rock + " / " + ores);
		int[] chunks = { 0 };
		r.ringChunksNear((int) SpaceBodies.GIANT_CENTRE.x + 780, (int) SpaceBodies.GIANT_CENTRE.x + 830, (int) SpaceBodies.GIANT_CENTRE.z - 25,
				(int) SpaceBodies.GIANT_CENTRE.z + 25, c -> chunks[0]++);
		helper.assertTrue(chunks[0] > 3, "the ring band has chunks to hop between: " + chunks[0]);
		int[] none = { 0 };
		r.ringChunksNear(0, 15, 0, 15, c -> none[0]++);
		helper.assertTrue(none[0] == 0, "no ring chunks near the origin");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceRegistrationsLootAndRecipes(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		for (Block b : SpaceBlocks.ALL) {
			helper.assertTrue(b.asItem() != Items.AIR, BuiltInRegistries.BLOCK.getKey(b) + " has an item");
			LootTable table = server.reloadableRegistries().getLootTable(b.getLootTable());
			helper.assertTrue(table != LootTable.EMPTY, BuiltInRegistries.BLOCK.getKey(b) + " has a loot table");
		}
		helper.assertTrue(OxygenTankItem.charge(new ItemStack(SpaceItems.OXYGEN_TANK)) == OxygenTankItem.CAPACITY, "a new tank is full");
		for (String id : new String[] { "space_helmet", "oxygen_tank", "star_alloy_ingot", "helium3_canister", "oxygen_tank_refill_cryo_ice",
				"martian_iron_ingot_from_smelting", "moon_rock_slab" }) {
			helper.assertTrue(server.getRecipeManager().byKey(ProjectHeroMod.id(id)).isPresent(), "recipe " + id);
		}
		helper.assertTrue(SpaceBlocks.ARES_CRYSTAL_ORE.defaultBlockState().is(net.minecraft.tags.BlockTags.NEEDS_DIAMOND_TOOL), "Ares needs diamond");
		helper.assertTrue(SpaceBlocks.HELIUM3_ORE.defaultBlockState().is(net.minecraft.tags.BlockTags.NEEDS_IRON_TOOL), "Helium-3 needs iron");
		helper.assertTrue(SpaceBlocks.MOON_ROCK.defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE), "moon rock by pickaxe");
		helper.assertTrue(SpaceBlocks.REGOLITH.defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_SHOVEL), "regolith by shovel");
		helper.succeed();
	}
}
