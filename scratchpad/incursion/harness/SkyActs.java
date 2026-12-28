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

	private static void fly(double x, double y, double z, float yaw, float pitch) {
		IncursionFilm.server(p -> {
			p.connection.teleport(x, y, z, yaw, pitch);
			com.projecthero.mod.kryptonian.KryptonianFlight.start(p);
		});
		IncursionFilm.mc.options.keyUp.setDown(true);
	}

	/** Up to space during an Incursion, over to the other Earth, out again and home; then the Earths meet while they are in space. */
	static void trip() {
		IncursionFilm.at(20, () -> {
			for (String c : new String[] { "gamerule doMobSpawning false", "gamerule projectheroSpawnCallings false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "time set 5000", "kill @e[type=!player]" }) {
				IncursionFilm.cmd(c);
			}
			IncursionFilm.server(p -> {
				base = p.blockPosition();
				p.setGameMode(GameType.SURVIVAL);
				Incursion.start(p.serverLevel(), base.offset(0, 0, 30), Direction.SOUTH);
			});
		});
		IncursionFilm.at(20, () -> IncursionFilm.cmd("projecthero raid advancetimer incursion"));
		IncursionFilm.at(30, () -> {
			IncursionFilm.server(p -> {
				com.projecthero.mod.cinematic.Cinematics.stop(p);
				IncursionState.get(p.server).witchBeaten = true;
				var k = new com.projecthero.mod.kryptonian.data.KryptonianState();
				k.hasPower = true;
				k.solar = 100;
				p.setAttached(com.projecthero.mod.attachment.ModAttachments.KRYPTONIAN_STATE, k);
			});
			day(4, 9000, 5000);
		});
		IncursionFilm.at(200, () -> {
			IncursionFilm.mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			IncursionFilm.server(p -> {
				IncursionState st = IncursionState.get(p.server);
				for (double y : new double[] { 200, com.projecthero.mod.incursion.hold.HoldRules.halfWay(st.remaining, st.total) + 5, 2500, 2980 }) {
					p.setPos(p.getX(), y, p.getZ());
					System.out.println("[HARNESS] holding at " + Math.round(y) + ": " + com.projecthero.mod.incursion.hold.HoldRules.offer(p, st.remaining, st.total));
				}
			});
			fly(base.getX() + .5, 2900, base.getZ() + .5, 0, -88);
		});
		IncursionFilm.at(10, () -> IncursionFilm.film("t1_up_to_space", 1.5, 12));
		IncursionFilm.at(160, () -> where("flew up"));
		IncursionFilm.at(2, IncursionFilm::stop);
		IncursionFilm.at(5, () -> fly(OtherEarth.IN_SPACE.x, OtherEarth.IN_SPACE.y, OtherEarth.IN_SPACE.z + OtherEarth.RADIUS + 160, 180, 0));
		IncursionFilm.at(8, () -> IncursionFilm.film("t2_into_it", 1.5, 12));
		IncursionFilm.at(180, () -> {
			where("flew into it");
			IncursionFilm.mc.options.keyUp.setDown(false);
			IncursionFilm.server(p -> com.projecthero.mod.kryptonian.KryptonianFlight.stop(p, true));
		});
		IncursionFilm.at(60, IncursionFilm::stop);
		IncursionFilm.at(700, () -> where("landed there"));
		IncursionFilm.at(5, () -> IncursionFilm.server(p -> IncursionFilm.mc.execute(() -> fly(p.getX(), OtherEarth.CEILING - 60, p.getZ(), 0, -88))));
		IncursionFilm.at(160, () -> where("flew out of its sky"));
		IncursionFilm.at(5, () -> fly(300, 60, 300, 0, 88));
		IncursionFilm.at(160, () -> {
			where("flew home");
			IncursionFilm.mc.options.keyUp.setDown(false);
		});
		IncursionFilm.at(10, () -> IncursionFilm.server(p -> p.teleportTo(p.server.getLevel(SpaceDimensions.SPACE), 300, 500, 300, 0, 0)));
		IncursionFilm.at(60, () -> {
			where("before the crash");
			IncursionFilm.server(p -> {
				IncursionState.get(p.server).remaining = 40;
				Incursion.sync(p.server);
			});
			IncursionFilm.film("t3_crash_from_space", 1, 10);
		});
		IncursionFilm.at(420, IncursionFilm::stop);
		IncursionFilm.at(600, () -> where("after the crash"));
		IncursionFilm.at(5, () -> IncursionFilm.server(p -> {
			com.projecthero.mod.cinematic.Cinematics.stop(p);
			com.projecthero.mod.incursion.battleworld.Battleworld.finish(p.server);
		}));
		IncursionFilm.at(300, () -> {
			IncursionFilm.server(p -> com.projecthero.mod.cinematic.Cinematics.stop(p));
			where("the old world is back");
		});
		IncursionFilm.at(60, () -> where("and a little later"));
		IncursionFilm.at(20, () -> {
			System.out.println("[HARNESS] done");
			IncursionFilm.mc.stop();
		});
	}
}
