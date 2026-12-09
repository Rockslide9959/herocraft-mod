package com.projecthero.mod.gametest;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import com.projecthero.mod.space.mars.city.MarsCities;
import com.projecthero.mod.space.mars.trials.MarsTrialsMod;
import com.projecthero.mod.space.mars.trials.Trials;
import com.projecthero.mod.space.worldgen.PlanetTerrain;
import com.projecthero.mod.space.mars.trials.TrialsStaff;
import com.projecthero.mod.space.mars.trials.place.TrialsDetail;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Trials of Ares. The gametest server has no datapack dimensions, so these check the place itself as the generator makes it:
 * everybody the rules put somewhere can stand there, the prison is one connected, closed set of rooms, and so is the arena.
 */
public class MarsTrialsGameTests implements FabricGameTest {
	private static boolean open(int x, int y, int z) {
		BlockState s = TrialsDetail.original(x, y, z);
		return s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
	}

	private static void canStand(GameTestHelper h, String who, Vec3 at) {
		BlockPos p = BlockPos.containing(at);
		h.assertTrue(open(p.getX(), p.getY(), p.getZ()) && open(p.getX(), p.getY() + 1, p.getZ()), who + " is stuck in a block at " + p.toShortString());
		h.assertFalse(open(p.getX(), p.getY() - 1, p.getZ()), who + " has no ground at " + p.toShortString());
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void trialsEverySpotIsFree(GameTestHelper h) {
		for (int i = 0; i < TrialsPlan.CELLS; i++) {
			canStand(h, "cell " + i, TrialsPlan.cell(i));
			h.assertTrue(TrialsPlan.inPrison(TrialsPlan.cell(i)), "cell " + i + " is in the prison");
		}
		for (int i = 0; i < 24; i++) {
			canStand(h, "balcony " + i, TrialsPlan.balcony(i));
			h.assertTrue(TrialsPlan.inBalcony(TrialsPlan.balcony(i)), "balcony " + i + " is on the balcony");
		}
		canStand(h, "the lift", new Vec3(0.5, TrialsPlan.PRISON, TrialsPlan.LIFT_Z + 0.5));
		for (Vec3 at : TrialsStaff.spots()) {
			canStand(h, "staff", at);
		}
		for (int y = TrialsPlan.PRISON; y < TrialsPlan.FLOOR + 10; y++) {
			h.assertTrue(open(4, y, TrialsPlan.LIFT_Z) && open(-4, y, TrialsPlan.LIFT_Z) && open(0, y, TrialsPlan.LIFT_Z + 4), "the shaft is open at " + y);
		}
		for (int i = 0; i <= 100; i++) {
			BlockPos p = BlockPos.containing(TrialsPlan.drag(i / 100.0));
			h.assertTrue(open(p.getX(), p.getY(), p.getZ()) && open(p.getX(), p.getY() + 1, p.getZ()), "the drag's tunnel is blocked at " + i);
		}
		h.succeed();
	}

	/** Every air block reachable from {@code from}, kept below {@code top}; fails if it gets outside {@code r}. */
	private static Set<BlockPos> flood(GameTestHelper h, BlockPos from, int low, int top, int r) {
		Set<BlockPos> seen = new HashSet<>();
		ArrayDeque<BlockPos> todo = new ArrayDeque<>();
		seen.add(from);
		todo.add(from);
		while (!todo.isEmpty()) {
			BlockPos p = todo.poll();
			h.assertTrue(p.getX() * p.getX() + p.getZ() * p.getZ() < r * r && p.getY() >= low, "there is a hole to the outside near " + p.toShortString());
			for (Direction d : Direction.values()) {
				BlockPos q = p.relative(d);
				if (q.getY() < top && !seen.contains(q) && open(q.getX(), q.getY(), q.getZ())) {
					seen.add(q);
					todo.add(q);
				}
			}
		}
		return seen;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void trialsPrisonIsOneClosedPlace(GameTestHelper h) {
		// up to just over the cells' ceilings: the only way higher is the lift's shaft
		Set<BlockPos> rooms = flood(h, BlockPos.containing(TrialsPlan.cell(0)), TrialsPlan.PRISON, TrialsPlan.PRISON + 18, 166);
		for (int i = 1; i < TrialsPlan.CELLS; i++) {
			h.assertTrue(rooms.contains(BlockPos.containing(TrialsPlan.cell(i))), "cell " + i + " can be left");
		}
		h.assertTrue(rooms.contains(new BlockPos(0, TrialsPlan.PRISON, TrialsPlan.LIFT_Z)), "the lift can be reached");
		for (BlockPos p : rooms) {
			boolean shaft = Math.hypot(p.getX(), p.getZ() - TrialsPlan.LIFT_Z) <= TrialsPlan.LIFT_R;
			h.assertTrue(shaft || TrialsPlan.inPrison(Vec3.atBottomCenterOf(p)), "a prisoner may stand wherever they can walk, also at " + p.toShortString());
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void trialsFloorIsFlatAndWhole(GameTestHelper h) {
		for (int x = -79; x <= 79; x++) {
			for (int z = -79; z <= 79; z++) {
				if (Math.hypot(x, z) < 79 && Math.hypot(x, z - TrialsPlan.LIFT_Z) > 7) {
					h.assertTrue(!open(x, TrialsPlan.FLOOR - 1, z) && open(x, TrialsPlan.FLOOR, z) && open(x, TrialsPlan.FLOOR + 1, z), "the floor at " + x + " " + z);
				}
			}
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void trialsLiftRises(GameTestHelper h) {
		h.assertTrue(Trials.liftY(0) == TrialsPlan.PRISON && Trials.liftY(Trials.LIFT_TICKS) == TrialsPlan.FLOOR, "from the prison to the floor");
		for (int t = 1; t <= Trials.LIFT_TICKS; t++) {
			double step = Trials.liftY(t) - Trials.liftY(t - 1);
			h.assertTrue(step >= 0 && step < 0.4, "smoothly, at " + t);
		}
		h.succeed();
	}

	/** The ground over a city counts as theirs: near the ground and inside its footprint, not high in the sky and not far off; the drums reach further. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void trialsTheGroundOverACityIsForbidden(GameTestHelper h) {
		PlanetTerrain t = new PlanetTerrain(PlanetTerrain.Planet.MARS, 7_771L);
		for (long cell = -1; cell <= 1; cell++) {
			int[] c = MarsCities.centre(t, cell, 0);
			int r = MarsTrialsMod.CITY_R;
			for (int[] at : new int[][] { { 0, 0 }, { r - 2, 0 }, { 0, -(r - 2) }, { r * 7 / 10, r * 7 / 10 } }) {
				int x = c[0] + at[0], z = c[1] + at[1], y = t.surfaceHeight(x, z) + 1;
				h.assertTrue(MarsTrialsMod.overCity(t, x, y, z, r), "walking over the city at " + at[0] + " " + at[1] + " is forbidden");
				h.assertTrue(MarsTrialsMod.overCity(t, x, y + MarsTrialsMod.CITY_HIGH - 2, z, r), "low flight over it too");
				h.assertFalse(MarsTrialsMod.overCity(t, x, y + MarsTrialsMod.CITY_HIGH + 5, z, r), "flying high over it is fine");
			}
			int x = c[0] + r + 20, z = c[1], y = t.surfaceHeight(x, z) + 1;
			h.assertFalse(MarsTrialsMod.overCity(t, x, y, z, r), "just outside the footprint is fine");
			h.assertTrue(MarsTrialsMod.overCity(t, x, y, z, r + MarsTrialsMod.CITY_WARN), "but the drums are heard there");
			x = c[0] + r + MarsTrialsMod.CITY_WARN + 20;
			h.assertFalse(MarsTrialsMod.overCity(t, x, t.surfaceHeight(x, z) + 1, z, r + MarsTrialsMod.CITY_WARN), "and nothing further off");
		}
		h.succeed();
	}

	private static net.minecraft.server.level.ServerPlayer mock(GameTestHelper h, int x) {
		net.minecraft.server.level.ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.moveTo(h.absoluteVec(new Vec3(1.5 + x % 6, 2, 1.5 + x / 6)));
		return p;
	}

	/** Taken: everybody wakes up in their base form (the PULSE and a late squadmate both call {@code TrialsGuard.toBase}). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void trialsTakenPlayersGoBackToTheirBaseForm(GameTestHelper h) {
		var ssb = mock(h, 0);
		h.assertTrue(com.projecthero.mod.saiyan.Saiyan.grant(ssb), "a Saiyan");
		com.projecthero.mod.saiyan.SaiyanForms.set(ssb, com.projecthero.mod.saiyan.SaiyanForm.SSB);
		var ape = mock(h, 1);
		h.assertTrue(com.projecthero.mod.saiyan.Saiyan.grant(ape) && com.projecthero.mod.saiyan.SaiyanMoon.transform(ape, com.projecthero.mod.saiyan.SaiyanForm.GREAT_APE), "a Great Ape");
		var shazam = mock(h, 2);
		h.assertTrue(com.projecthero.mod.shazam.Shazam.grant(shazam), "Shazam");
		com.projecthero.mod.shazam.Shazam.speak(shazam);
		var hulk = mock(h, 3);
		h.assertTrue(com.projecthero.mod.hulk.Hulk.grant(hulk), "a Hulk");
		com.projecthero.mod.hulk.Hulk.setRage(hulk, 100f);
		com.projecthero.mod.hulk.Hulk.tryTransform(hulk);
		var stand = mock(h, 4);
		com.projecthero.mod.stand.Stands.grant(stand, com.projecthero.mod.stand.StandType.STAR_PLATINUM);
		com.projecthero.mod.stand.Stands.summon(stand);
		var kwami = mock(h, 5);
		h.assertTrue(com.projecthero.mod.miraculous.Miraculous.grant(kwami, com.projecthero.mod.miraculous.Kwami.WAYZZ), "a Miraculous");
		com.projecthero.mod.miraculous.Miraculous.transform(kwami);
		h.assertTrue(com.projecthero.mod.saiyan.Saiyan.transformed(ssb) && com.projecthero.mod.saiyan.Saiyan.form(ape).ape() && com.projecthero.mod.shazam.Shazam.transformed(shazam)
				&& com.projecthero.mod.hulk.Hulk.isHulk(hulk) && com.projecthero.mod.stand.Stands.summoned(stand) && com.projecthero.mod.miraculous.Miraculous.transformed(kwami), "everybody is changed to begin with");
		for (var p : java.util.List.of(ssb, ape, shazam, hulk, stand, kwami)) {
			com.projecthero.mod.space.mars.trials.TrialsGuard.toBase(p);
		}
		h.assertTrue(com.projecthero.mod.saiyan.Saiyan.form(ssb) == com.projecthero.mod.saiyan.SaiyanForm.BASE, "Super Saiyan Blue is back to base");
		h.assertTrue(com.projecthero.mod.saiyan.Saiyan.form(ape) == com.projecthero.mod.saiyan.SaiyanForm.BASE, "the Great Ape is back to base");
		h.assertFalse(com.projecthero.mod.shazam.Shazam.transformed(shazam), "Shazam is his mortal self");
		h.assertFalse(com.projecthero.mod.hulk.Hulk.isHulk(hulk), "no Hulk");
		h.assertFalse(com.projecthero.mod.stand.Stands.summoned(stand), "the Stand is gone");
		h.assertFalse(com.projecthero.mod.miraculous.Miraculous.transformed(kwami), "the hero is out of the Miraculous");
		h.succeed();
	}

	/** Between matches the same reset runs again: a Saiyan who powered up in one match and a summoned Stand start the next one plain. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void trialsBetweenMatchesEverybodyGoesBackToBase(GameTestHelper h) {
		var saiyan = mock(h, 0);
		var stand = mock(h, 1);
		h.assertTrue(com.projecthero.mod.saiyan.Saiyan.grant(saiyan), "a Saiyan");
		com.projecthero.mod.stand.Stands.grant(stand, com.projecthero.mod.stand.StandType.STAR_PLATINUM);
		for (int match = 1; match <= 2; match++) {
			com.projecthero.mod.saiyan.SaiyanForms.set(saiyan, match == 1 ? com.projecthero.mod.saiyan.SaiyanForm.SSB : com.projecthero.mod.saiyan.SaiyanForm.UI_SIGN);
			com.projecthero.mod.stand.Stands.summon(stand);
			h.assertTrue(com.projecthero.mod.saiyan.Saiyan.transformed(saiyan) && com.projecthero.mod.stand.Stands.summoned(stand), "powered up in match " + match);
			com.projecthero.mod.space.mars.trials.TrialsGuard.toBase(saiyan);
			com.projecthero.mod.space.mars.trials.TrialsGuard.toBase(stand);
			h.assertTrue(com.projecthero.mod.saiyan.Saiyan.form(saiyan) == com.projecthero.mod.saiyan.SaiyanForm.BASE, "base form after match " + match);
			h.assertFalse(com.projecthero.mod.stand.Stands.summoned(stand), "the Stand is put away after match " + match);
		}
		h.succeed();
	}

	/** A Cinderguard shrugs off fire, but a second in lava burns it up, and the kill goes to whoever knocked it in. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void trialsCinderguardsBurnUpInLava(GameTestHelper h) {
		var p = mock(h, 0);
		var c = h.spawn(com.projecthero.mod.space.mars.fighters.MarsFighters.CINDERGUARD, new net.minecraft.core.BlockPos(4, 2, 4));
		float full = c.getHealth();
		c.hurt(h.getLevel().damageSources().lava(), 10);
		h.assertTrue(c.getHealth() == full, "lava's fire doesn't hurt it");
		c.hurt(h.getLevel().damageSources().playerAttack(p), 1);
		for (int i = 1; i < com.projecthero.mod.space.mars.fighters.CinderguardEntity.MELT; i++) {
			c.soak(true);
		}
		c.soak(false);
		c.soak(true);
		h.assertTrue(c.isAlive(), "climbing out in time saves it");
		for (int i = 1; i < com.projecthero.mod.space.mars.fighters.CinderguardEntity.MELT; i++) {
			c.soak(true);
		}
		h.assertTrue(c.isAlive(), "not quite a second yet");
		c.soak(true);
		h.assertFalse(c.isAlive(), "a second in lava burns it up");
		h.assertTrue(c.getLastDamageSource() != null && c.getLastDamageSource().getEntity() == p, "the kill is the player's");
		h.succeed();
	}
}
