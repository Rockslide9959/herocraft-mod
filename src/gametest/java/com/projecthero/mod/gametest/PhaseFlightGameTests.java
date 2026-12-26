package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.flight.FlightSpeeds;
import com.projecthero.mod.flight.PhaseFlight;
import com.projecthero.mod.omnitrix.Omnitrix;
import com.projecthero.mod.omnitrix.alien.Aliens;
import com.projecthero.mod.omnitrix.alien.bigchill.BigChillKit;
import com.projecthero.mod.omnitrix.alien.ghostfreak.GhostfreakKit;
import com.projecthero.mod.silversurfer.SilverSurfer;
import com.projecthero.mod.silversurfer.SilverSurferAbilities;
import com.projecthero.mod.vision.Vision;
import com.projecthero.mod.vision.VisionConfig;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 {@link PhaseFlight}: every hero who flies and phases moves through solid blocks exactly as Ghostfreak does. The same moves are
 * made by him and by each of them in the same block of stone and must end in the same places; plus the two things only they need (the
 * Shift that starts the phase does not sink them, and nobody sinks out of the world). Mock players are not ticked by the server.
 */
public class PhaseFlightGameTests implements FabricGameTest {
	private static final String DENSITY = "power_18_density_manipulation";

	/** A phaser: made ready, phase on, phase off (his own way of ending it). */
	private record Hero(String name, Consumer<ServerPlayer> ready, Consumer<ServerPlayer> on, Consumer<ServerPlayer> off) {
	}

	private static final Hero GHOSTFREAK = new Hero("Ghostfreak", p -> alien(p, false, GhostfreakKit.ID), p -> ghost().phase(p), p -> ghost().endPhase(p, true));
	private static final Hero VISION = new Hero("Vision", Vision::grant, Vision::toggleIntangible, Vision::toggleIntangible);
	private static final Hero SURFER = new Hero("Silver Surfer", SilverSurfer::grant, SilverSurferAbilities::phase, p -> {
		SilverSurferAbilities.endPhase(p);
		p.tickCount++;
		SilverSurfer.tick(p);
	});
	private static final Hero BIG_CHILL = new Hero("Big Chill", p -> alien(p, true, BigChillKit.ID), p -> chill().phase(p), p -> chill().endPhase(p));
	private static final List<Hero> FLIERS = List.of(VISION, SURFER, BIG_CHILL);

	private static GhostfreakKit ghost() {
		return (GhostfreakKit) Aliens.kit(GhostfreakKit.ID);
	}

	private static BigChillKit chill() {
		return (BigChillKit) Aliens.kit(BigChillKit.ID);
	}

	private static void alien(ServerPlayer p, boolean recalibrated, String id) {
		Omnitrix.grant(p, recalibrated);
		Omnitrix.select(p, id);
		p.setOnGround(true);
		Omnitrix.transform(p);
	}

	private static ServerPlayer mock(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static void put(GameTestHelper helper, ServerPlayer p, double x, double y, double z) {
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setDeltaMovement(Vec3.ZERO);
	}

	private static ServerPlayer hero(GameTestHelper helper, Hero h) {
		ServerPlayer p = mock(helper);
		put(helper, p, 1.5, 2, 3.5);
		h.ready.accept(p);
		put(helper, p, 1.5, 2, 3.5);
		return p;
	}

	/** A floor at y 1 and a solid block of stone x 3-6, y 1-6 across the whole width: a wall four blocks thick. */
	private static void rock(GameTestHelper helper) {
		for (int x = 0; x <= 7; x++) {
			for (int z = 0; z <= 7; z++) {
				for (int y = 1; y <= 6; y++) {
					helper.setBlock(new BlockPos(x, y, z), y == 1 || x >= 3 && x <= 6 ? Blocks.STONE : Blocks.AIR);
				}
			}
		}
	}

	private static void step(ServerPlayer p, double x, double y, double z) {
		PhaseFlight.track(p); // what every tick does
		p.move(MoverType.SELF, new Vec3(x, y, z));
	}

	private static boolean inRock(ServerPlayer p) {
		return !p.level().noCollision(p, p.getBoundingBox());
	}

	/** The same flight for everyone: in, up, down without and with Shift, along, and out the far side. Where he was after each move. */
	private static List<Vec3> flight(GameTestHelper helper, ServerPlayer p) {
		put(helper, p, 1.5, 2, 3.5);
		p.setShiftKeyDown(false);
		Vec3 from = p.position();
		List<Vec3> at = new ArrayList<>();
		double[][] moves = { { 2.7, 0, 0 }, { 0, 1.35, 0 }, { 0.4, 0.55, 0.8 }, { 0.3, -0.4, 0 }, { 0, -1.2, 0 } };
		for (double[] m : moves) {
			step(p, m[0], m[1], m[2]);
			at.add(p.position().subtract(from));
		}
		p.setShiftKeyDown(true);
		step(p, 0.5, -0.85, 0);
		at.add(p.position().subtract(from));
		step(p, 0, -1.3, 0);
		at.add(p.position().subtract(from));
		p.setShiftKeyDown(false);
		step(p, 0, 1.75, 0);
		at.add(p.position().subtract(from));
		step(p, 1.9, 0, -0.8);
		at.add(p.position().subtract(from));
		return at;
	}

	private static void same(GameTestHelper helper, Hero h, List<Vec3> got, List<Vec3> want) {
		for (int i = 0; i < want.size(); i++) {
			helper.assertTrue(got.get(i).distanceTo(want.get(i)) < 1.0e-6, h.name + " after move " + i + ": " + got.get(i) + ", Ghostfreak: " + want.get(i));
		}
	}

	// ---------------------------------------------------------------- the same movement

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyFlyingPhaserMovesThroughRockExactlyAsGhostfreak(GameTestHelper helper) {
		rock(helper);
		ServerPlayer gf = hero(helper, GHOSTFREAK);
		GHOSTFREAK.on.accept(gf);
		List<Vec3> want = flight(helper, gf);
		// Ghostfreak's own numbers, so that a change to the shared rule cannot quietly change him
		double[][] his = { { 2.7, 0, 0 }, { 2.7, 1.35, 0 }, { 3.1, 1.9, 0.8 }, { 3.4, 1.5, 0.8 }, { 3.4, 1, 0.8 }, { 3.9, 0.15, 0.8 }, { 3.9, -1.15, 0.8 },
				{ 3.9, 0.6, 0.8 }, { 5.8, 0.6, 0 } };
		for (int i = 0; i < his.length; i++) {
			helper.assertTrue(want.get(i).distanceTo(new Vec3(his[i][0], his[i][1], his[i][2])) < 1.0e-6, "Ghostfreak after move " + i + ": " + want.get(i));
		}
		gf.discard();
		for (Hero h : FLIERS) {
			ServerPlayer p = hero(helper, h);
			step(p, 2.7, 0, 0);
			helper.assertFalse(inRock(p), h.name + " solid: the wall stops him");
			h.on.accept(p);
			helper.assertTrue(PhaseFlight.active(p), h.name + " phased");
			same(helper, h, flight(helper, p), want);
			p.discard();
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void endingInsideRockPutsThemWhereGhostfreakEndsUp(GameTestHelper helper) {
		rock(helper);
		double[][] spots = { { 4.8, 2.4, 3.5 }, { 4.2, 4.3, 3.2 }, { 1.5, 0.4, 3.5 } };
		for (double[] s : spots) {
			ServerPlayer gf = hero(helper, GHOSTFREAK);
			GHOSTFREAK.on.accept(gf);
			put(helper, gf, s[0], s[1], s[2]);
			helper.assertTrue(inRock(gf), "the spot is inside blocks");
			GHOSTFREAK.off.accept(gf);
			helper.assertFalse(inRock(gf), "Ghostfreak comes out");
			Vec3 want = gf.position();
			gf.discard();
			for (Hero h : FLIERS) {
				ServerPlayer p = hero(helper, h);
				h.on.accept(p);
				put(helper, p, s[0], s[1], s[2]);
				float hp = p.getHealth();
				p.invulnerableTime = 0;
				p.hurt(p.damageSources().inWall(), 2f);
				helper.assertTrue(p.getHealth() == hp, h.name + " does not suffocate");
				h.off.accept(p);
				helper.assertFalse(PhaseFlight.active(p), h.name + " is solid again");
				helper.assertFalse(inRock(p), h.name + " is out of the rock: " + p.position());
				helper.assertTrue(p.position().distanceTo(want) < 1.0e-6, h.name + " comes out at " + p.position() + ", Ghostfreak at " + want);
				p.discard();
			}
		}
		helper.succeed();
	}

	/** Their keys are Shift + something: the Shift that starts the phase must not drop them through the floor they stand on. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theShiftThatStartsThePhaseDoesNotSinkThem(GameTestHelper helper) {
		rock(helper);
		for (Hero h : FLIERS) {
			ServerPlayer p = hero(helper, h);
			double y = p.getY();
			p.setShiftKeyDown(true);
			h.on.accept(p);
			for (int i = 0; i < 5; i++) {
				step(p, 0.1, -0.08, 0);
			}
			helper.assertTrue(Math.abs(p.getY() - y) < 1.0e-6, h.name + " stays on the floor: " + (p.getY() - y));
			p.setShiftKeyDown(false);
			step(p, 0, -0.08, 0);
			helper.assertTrue(Math.abs(p.getY() - y) < 1.0e-6, h.name + ": the floor holds without Shift");
			p.setShiftKeyDown(true);
			step(p, 0, -0.5, 0);
			helper.assertTrue(p.getY() < y - 0.4, h.name + ": Shift again sinks him: " + (p.getY() - y));
			p.refreshDimensions();
			p.tick();
			helper.assertTrue(p.getPose() == Pose.STANDING, h.name + " stays upright in the rock: " + p.getPose());
			h.off.accept(p);
			p.discard();
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void nobodySinksOutOfTheWorld(GameTestHelper helper) {
		rock(helper);
		int lowest = helper.getLevel().getMinBuildHeight();
		for (Hero h : FLIERS) {
			ServerPlayer p = hero(helper, h);
			h.on.accept(p);
			PhaseFlight.track(p);
			p.moveTo(p.getX(), lowest + 0.6, p.getZ());
			p.setShiftKeyDown(true);
			step(p, 0.2, -3, 0);
			helper.assertTrue(p.getY() == lowest, h.name + " stops at the bottom: " + p.getY());
			step(p, 0, -1, 0);
			p.setShiftKeyDown(false);
			step(p, 0, -1, 0);
			step(p, 0.2, -1, 0);
			helper.assertTrue(p.getY() == lowest, h.name + " stays there without Shift too: " + p.getY());
			h.off.accept(p);
			helper.assertTrue(p.getY() >= lowest && !inRock(p), h.name + " comes out above it: " + p.position());
			p.discard();
		}
		helper.succeed();
	}

	/** The time runs out deep in the rock (Vision's empty bar: VisionGameTests; the Surfer's bar refills faster than his phase drains it). */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void bigChillsFiveSecondsAndTheSurfersTimeLimitLetThemOut(GameTestHelper helper) {
		rock(helper);
		ServerPlayer ss = hero(helper, SURFER);
		SURFER.on.accept(ss);
		put(helper, ss, 4.8, 3.3, 3.5);
		var held = SilverSurfer.state(ss).copy();
		held.phaseUntil = helper.getLevel().getGameTime() + BigChillKit.PHASE_TICKS; // the end of his 15 s
		ss.setAttached(com.projecthero.mod.silversurfer.SilverSurferAttachments.STATE, held);
		ServerPlayer bc = hero(helper, BIG_CHILL);
		BIG_CHILL.on.accept(bc);
		put(helper, bc, 4.8, 3.3, 5.5);
		helper.onEachTick(() -> {
			bc.tickCount++;
			Omnitrix.tick(bc);
			ss.tickCount++;
			SilverSurfer.tick(ss);
		});
		helper.runAfterDelay(BigChillKit.PHASE_TICKS / 2, () -> helper.assertTrue(PhaseFlight.active(bc) && inRock(bc) && PhaseFlight.active(ss) && inRock(ss), "half way: still phased, still in there"));
		helper.runAfterDelay(BigChillKit.PHASE_TICKS + 20, () -> {
			helper.assertTrue(!PhaseFlight.active(ss) && !inRock(ss), "the Surfer's time is up and he is out: " + ss.position());
			helper.assertTrue(!PhaseFlight.active(bc) && !inRock(bc), "Big Chill's time is up and he is out: " + bc.position());
			ss.discard();
			bc.discard();
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- a phase from one power, the flight from another

	private static void experimental(ServerPlayer p, Consumer<ExperimentalState> change) {
		ExperimentalState s = p.getAttachedOrCreate(ModAttachments.EXPERIMENTAL_STATE).copy();
		change.accept(s);
		p.setAttached(ModAttachments.EXPERIMENTAL_STATE, s);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void densitysPhaseOnAnotherPowersFlightIsPhaseFlight(GameTestHelper helper) {
		rock(helper);
		ServerPlayer gf = hero(helper, GHOSTFREAK);
		GHOSTFREAK.on.accept(gf);
		List<Vec3> want = flight(helper, gf);
		gf.discard();
		ServerPlayer p = mock(helper);
		put(helper, p, 1.5, 2, 3.5);
		experimental(p, s -> {
			s.ownedPowers.add(DENSITY);
			s.ownedPowers.add("power_03_flight");
			s.activeToggles.add(DENSITY + "/phase");
		});
		helper.assertFalse(PhaseFlight.active(p), "Density on its own keeps its own Phase");
		p.getAbilities().flying = true;
		helper.assertFalse(PhaseFlight.active(p), "also with the vanilla flags it borrows");
		helper.assertTrue(FlightSpeeds.of(p) == null, "which are no flight");
		p.setAttached(ModAttachments.HERO_FLYING, true);
		helper.assertTrue(PhaseFlight.active(p), "flying with the Flight power: PhaseFlight");
		helper.assertTrue(FlightSpeeds.of(p) == FlightSpeeds.FLIGHT_POWER, "and the flight goes on at its own speed");
		same(helper, new Hero("Density + Flight", null, null, null), flight(helper, p), want);
		p.discard();
		helper.succeed();
	}

	/** Super Speed without a flight keeps to its own level: up through a ceiling is Ghostfreak's, not his. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aSpeedsterOnFootStillKeepsHisLevel(GameTestHelper helper) {
		rock(helper);
		ServerPlayer p = mock(helper);
		put(helper, p, 1.5, 2, 3.5);
		experimental(p, s -> {
			s.ownedPowers.add("power_04_super_speed");
			s.resources.put("power_04_super_speed/phasing", 1f);
		});
		p.setShiftKeyDown(true);
		helper.assertFalse(PhaseFlight.active(p), "on foot: not PhaseFlight");
		double y = p.getY();
		step(p, 2.7, -0.5, 0);
		helper.assertTrue(inRock(p) && Math.abs(p.getY() - y) < 1.0e-6, "through the wall, on his own level");
		p.discard();
		helper.succeed();
	}
}
