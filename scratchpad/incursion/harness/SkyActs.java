package com.projecthero.mod.client;

import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.server.DimensionLocks;
import com.projecthero.mod.space.SpaceDimensions;

import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS (not shipped): looking up on every day, the orb that becomes the ground, both Earths, the way over, the crash. */
final class SkyActs {
	private static BlockPos base;

	private static void day(int day, int in, int time) {
		IncursionFilm.server(p -> {
			IncursionState st = IncursionState.get(p.server);
			st.remaining = Math.max(20, st.total - (day - 1) * Incursion.DAY - in);
			Incursion.sync(p.server);
		});
		IncursionFilm.cmd("time set " + time);
	}

	/** Behind the player, low, looking up past them. */
	private static void behind(double back, double up, double lookUp, double yaw) {
		IncursionFilm.mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		IncursionFilm.server(p -> p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, (float) yaw, -40));
		Vec3 f = Vec3.directionFromRotation(0, (float) yaw), b = Vec3.atBottomCenterOf(base);
		IncursionFilm.camPos = b.add(f.scale(-back)).add(0, up, 0);
		IncursionFilm.camLook = b.add(f.scale(4)).add(0, lookUp, 0);
	}

	private static void where(String s) {
		IncursionFilm.server(p -> System.out.println("[HARNESS] " + s + ": " + p.level().dimension().location() + " " + p.position() + " hp " + p.getHealth() + " space " + (DimensionLocks.refusal(p, SpaceDimensions.SPACE) == null ? "open" : "closed")));
	}

	private static void rate(String s) {
		System.out.println("[HARNESS] fps " + s + ": " + IncursionFilm.mc.getFps());
	}

	static void plan() {
		IncursionFilm.at(20, () -> {
			for (String c : new String[] { "gamerule doMobSpawning false", "gamerule projectheroSpawnCallings false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "time set 2500", "kill @e[type=!player]" }) {
				IncursionFilm.cmd(c);
			}
			IncursionFilm.server(p -> {
				base = p.blockPosition();
				p.setGameMode(GameType.SURVIVAL);
				Incursion.start(p.serverLevel(), base.offset(0, 0, 30), Direction.SOUTH);
			});
		});
		IncursionFilm.at(20, () -> IncursionFilm.cmd("projecthero raid advancetimer incursion"));
		IncursionFilm.at(30, () -> IncursionFilm.server(p -> {
			com.projecthero.mod.cinematic.Cinematics.stop(p);
			IncursionState.get(p.server).witchBeaten = true;
			p.serverLevel().getAllEntities().forEach(e -> {
				if (e instanceof com.projecthero.mod.incursion.entity.HeliodorEntity h) {
					h.slipAway();
				}
			});
		}));
		IncursionFilm.at(20, () -> IncursionFilm.mc.options.hideGui = true);
		for (int d : new int[] { 1, 2, 3 }) {
			IncursionFilm.at(10, () -> {
				day(d, d == 3 ? 23000 : 12000, 3000);
				behind(5, .6, 5.2, 60);
			});
			IncursionFilm.at(340, () -> IncursionFilm.shot("a_day" + d));
		}
		IncursionFilm.at(5, () -> day(3, 23990, 3000));
		IncursionFilm.at(60, () -> rate("orb"));
		IncursionFilm.at(5, () -> {
			day(3, 23980, 3000);
			IncursionFilm.film("b_the_change", 2, 16);
		});
		IncursionFilm.at(980, IncursionFilm::stop);
		IncursionFilm.at(10, () -> behind(5, .5, 11, 60));
		IncursionFilm.at(60, () -> rate("ground"));
		int n = 0;
		for (int in : new int[] { 1300, 9000, 16000, 23500 }) {
			int k = ++n;
			for (int time : new int[] { 5000, 12800, 18000 }) {
				IncursionFilm.at(5, () -> day(4, in, time));
				IncursionFilm.at(45, () -> IncursionFilm.shot("c_last_" + k + "_" + time));
			}
		}
		IncursionFilm.at(5, () -> {
			day(4, 12000, 5000);
			IncursionFilm.cmd("weather rain");
		});
		IncursionFilm.at(160, () -> IncursionFilm.shot("d_rain"));
		IncursionFilm.at(5, () -> IncursionFilm.cmd("weather clear"));
		for (int rd : new int[] { 6, 32, 12 }) {
			IncursionFilm.at(140, () -> IncursionFilm.mc.options.renderDistance().set(rd));
			IncursionFilm.at(200, () -> {
				IncursionFilm.shot("e_distance_" + rd);
				rate("distance " + rd);
			});
		}
		IncursionFilm.at(5, () -> {
			IncursionFilm.own();
			IncursionFilm.server(p -> p.setXRot(-90));
			IncursionFilm.server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), 60, -90));
		});
		IncursionFilm.at(30, () -> IncursionFilm.shot("f_straight_up"));
		IncursionFilm.at(5, () -> IncursionFilm.server(p -> {
			p.getAbilities().mayfly = p.getAbilities().flying = false;
			p.connection.teleport(p.getX(), 2989.5, p.getZ(), 60, -60);
		}));
		IncursionFilm.at(4, () -> where("just after the top of the sky"));
		IncursionFilm.at(60, () -> IncursionFilm.shot("g_falling_there"));
		IncursionFilm.at(500, () -> where("landed there"));
		IncursionFilm.at(5, () -> IncursionFilm.server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, -70)));
		IncursionFilm.at(40, () -> IncursionFilm.shot("h_ours_from_there"));
		IncursionFilm.at(5, () -> IncursionFilm.server(p -> p.connection.teleport(p.getX(), OtherEarth.CEILING + 2, p.getZ(), 0, 10)));
		IncursionFilm.at(4, () -> where("just after the top of theirs"));
		IncursionFilm.at(700, () -> where("landed at home"));
		IncursionFilm.at(5, () -> IncursionFilm.server(p -> p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 60, -40)));
		IncursionFilm.at(20, () -> {
			day(4, 20000, 5000);
			behind(5, .5, 9, 60);
		});
		IncursionFilm.at(60, () -> IncursionFilm.film("i_won_it_leaves", 1.5, 16));
		IncursionFilm.at(6, () -> IncursionFilm.cmd("projecthero raid end incursion"));
		IncursionFilm.at(430, IncursionFilm::stop);
		IncursionFilm.at(10, () -> where("over"));
		IncursionFilm.at(10, () -> IncursionFilm.server(p -> {
			IncursionState st = IncursionState.get(p.server);
			st.rest = 0;
			Incursion.start(p.serverLevel(), base.offset(0, 0, 30), Direction.SOUTH);
		}));
		IncursionFilm.at(20, () -> IncursionFilm.cmd("projecthero raid advancetimer incursion"));
		IncursionFilm.at(30, () -> {
			IncursionFilm.server(p -> com.projecthero.mod.cinematic.Cinematics.stop(p));
			day(4, 23900, 5000);
			IncursionFilm.own();
		});
		IncursionFilm.at(60, () -> IncursionFilm.film("j_the_crash", 1, 14));
		IncursionFilm.at(230, IncursionFilm::stop);
		IncursionFilm.at(20, () -> {
			System.out.println("[HARNESS] done");
			IncursionFilm.mc.stop();
		});
	}
}
