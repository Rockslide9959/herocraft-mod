package com.projecthero.mod.client;

import com.projecthero.mod.client.incursion.HoldBot;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.hold.HoldTest;
import com.projecthero.mod.incursion.hold.Holding;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.rings.Rings;

import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS (not shipped): Shang-Chi holds up the other Earth with his rings: his own eyes, next to him, far away, his strength gone. */
final class RingActs {
	private static BlockPos base;

	private static void log(String s) {
		IncursionFilm.server(p -> {
			IncursionState st = IncursionState.get(p.server);
			System.out.println("[HARNESS] " + s + ": holds " + Holding.holds(p) + " pace " + st.pace + " left " + st.remaining + " rest " + Holding.rest(p) + " on arms " + Rings.onArms(p)
					+ (Holding.of(p) == null ? "" : " strength " + Holding.of(p).strength()) + " | " + HoldBot.state() + " fps " + IncursionFilm.mc.getFps());
		});
	}

	private static void cam(double x, double y, double z, double lx, double ly, double lz) {
		Vec3 b = Vec3.atBottomCenterOf(base);
		IncursionFilm.mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		IncursionFilm.mc.options.hideGui = true;
		IncursionFilm.camPos = b.add(x, y, z);
		IncursionFilm.camLook = b.add(lx, ly, lz);
	}

	private static void place(float yaw, float pitch) {
		IncursionFilm.server(p -> {
			p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, yaw, pitch);
			HoldTest.fresh(p);
		});
		try {
			var f = Class.forName("com.projecthero.mod.client.incursion.HoldClient").getDeclaredField("rest");
			f.setAccessible(true);
			f.setInt(null, 0);
		} catch (ReflectiveOperationException x) {
			x.printStackTrace(System.out);
		}
	}

	private static void press() {
		IncursionFilm.at(2, HoldBot::use);
		IncursionFilm.at(4, HoldBot::useUp);
	}

	static void setup() {
		IncursionFilm.at(20, () -> {
			for (String c : new String[] { "gamerule doMobSpawning false", "gamerule projectheroSpawnCallings false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "time set 3500", "kill @e[type=!player]" }) {
				IncursionFilm.cmd(c);
			}
			IncursionFilm.server(p -> {
				base = p.blockPosition();
				p.setGameMode(GameType.SURVIVAL);
				for (int[] h : new int[][] { { 14, 16, 5, 4 }, { -18, 12, 7, 5 }, { 24, -8, 5, 9 }, { -9, -22, 6, 4 }, { 40, 30, 8, 14 }, { -44, 26, 7, 11 }, { 6, 44, 9, 7 } }) {
					IncursionFilm.cmd("fill " + (base.getX() + h[0]) + " " + base.getY() + " " + (base.getZ() + h[1]) + " " + (base.getX() + h[0] + h[2]) + " " + (base.getY() + h[3]) + " " + (base.getZ() + h[1] + h[2]) + " minecraft:stone_bricks");
				}
				Incursion.start(p.serverLevel(), base.offset(0, 0, 30), Direction.SOUTH);
			});
		});
		IncursionFilm.at(20, () -> IncursionFilm.cmd("projecthero raid advancetimer incursion"));
		IncursionFilm.at(30, () -> IncursionFilm.server(p -> {
			com.projecthero.mod.cinematic.Cinematics.stop(p);
			IncursionState st = IncursionState.get(p.server);
			st.witchBeaten = true;
			st.remaining = 9000;
			Incursion.sync(p.server);
			p.serverLevel().getAllEntities().forEach(e -> {
				if (e instanceof com.projecthero.mod.incursion.entity.HeliodorEntity h) {
					h.slipAway();
				}
			});
			ShangChi.grant(p);
			ShangChi.giveRings(p);
		}));
	}

	/** Two real players: the host holds, the guest ("duoguest", it takes a picture every 5 seconds) stands next to him, then 220 blocks away, where it doesn't know him. */
	static void duo() {
		IncursionFilm.at(20, () -> {
			var s = IncursionFilm.mc.getSingleplayerServer();
			s.execute(() -> {
				s.setUsesAuthentication(false);
				System.out.println("[HARNESS] open to the network: " + s.publishServer(GameType.SURVIVAL, true, 25599));
			});
		});
		IncursionFilm.at(2300, () -> {
		});
		setup();
		IncursionFilm.at(260, () -> {
			IncursionFilm.own();
			place(60, -62);
			guest(5, 4);
		});
		IncursionFilm.at(20, () -> {
		});
		press();
		IncursionFilm.at(260, () -> {
			log("the guest is near");
			guest(180, 130);
		});
		IncursionFilm.at(260, () -> log("the guest is far"));
		press();
		IncursionFilm.at(60, () -> log("let go"));
		IncursionFilm.at(60, () -> IncursionFilm.mc.stop());
	}

	private static void guest(int x, int z) {
		IncursionFilm.server(p -> p.server.getPlayerList().getPlayers().stream().filter(q -> q != p).forEach(q -> {
			q.setGameMode(GameType.SURVIVAL);
			double dx = -x, dz = -z;
			float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)), pitch = x > 20 ? -14 : -34;
			q.connection.teleport(base.getX() + x + .5, base.getY(), base.getZ() + z + .5, yaw, pitch);
			System.out.println("[HARNESS] guest at " + q.position());
		}));
	}

	static void plan() {
		boolean quick = IncursionFilm.what.contains("quick");
		setup();
		IncursionFilm.at(260, () -> {
			IncursionFilm.own();
			place(60, -62);
		});
		IncursionFilm.at(20, () -> {
			log("the option");
			IncursionFilm.shot("a_option");
		});
		// ---- his own eyes
		IncursionFilm.at(4, () -> IncursionFilm.film("a_own_eyes", 1.5, 10));
		press();
		IncursionFilm.at(4, () -> {
			IncursionFilm.mc.options.setCameraType(CameraType.FIRST_PERSON);
			IncursionFilm.mc.player.setXRot(-58);
		});
		IncursionFilm.at(quick ? 90 : 190, () -> log("own eyes"));
		press();
		IncursionFilm.at(56, IncursionFilm::stop);
		IncursionFilm.at(2, () -> log("home"));
		// ---- next to him
		IncursionFilm.at(10, () -> {
			place(20, -50);
			cam(5.2, .7, 3.4, -.6, 3.5, -.6);
		});
		IncursionFilm.at(10, () -> IncursionFilm.film("b_next_to_him", 1.5, 10));
		press();
		IncursionFilm.at(quick ? 90 : 150, () -> log("next to him"));
		IncursionFilm.at(2, () -> cam(2.6, 1.3, -3.6, 0, 1.9, 0));
		IncursionFilm.at(quick ? 20 : 50, () -> cam(9, 1.2, 9, -1, 12, -1));
		IncursionFilm.at(30, () -> {
		});
		press();
		IncursionFilm.at(56, IncursionFilm::stop);
		// ---- far away
		IncursionFilm.at(10, () -> {
			place(20, -50);
			cam(150, 9, 120, 0, 22, 0);
		});
		IncursionFilm.at(10, () -> IncursionFilm.film("c_far_away", 1.5, 10));
		press();
		IncursionFilm.at(quick ? 90 : 150, () -> log("far"));
		press();
		IncursionFilm.at(30, IncursionFilm::stop);
		// ---- the behind-the-back view with the game on the screen, then his strength runs out
		IncursionFilm.at(30, () -> {
			IncursionFilm.own();
			IncursionFilm.mc.options.hideGui = false;
			place(60, -50);
		});
		IncursionFilm.at(10, () -> IncursionFilm.film("d_strength_gone", 1.5, 10));
		press();
		IncursionFilm.at(100, () -> {
			IncursionFilm.shot("d_game");
			log("the game");
			HoldBot.on = false;
		});
		IncursionFilm.at(60, () -> IncursionFilm.server(p -> {
			while (Holding.of(p) != null && Holding.of(p).strength() > 12) {
				Holding.answer(p, 0, com.projecthero.mod.incursion.hold.Hold.STRAY);
			}
		}));
		IncursionFilm.at(50, () -> {
			log("nearly gone");
			IncursionFilm.server(p -> {
				for (int i = 0; i < 12; i++) {
					Holding.answer(p, 0, com.projecthero.mod.incursion.hold.Hold.STRAY);
				}
			});
		});
		IncursionFilm.at(75, IncursionFilm::stop);
		IncursionFilm.at(2, () -> {
			log("after");
			HoldBot.on = true;
			IncursionFilm.cmd("time set 18000");
			place(20, -50);
			cam(60, 3, 48, 0, 26, 0);
		});
		IncursionFilm.at(20, () -> {
		});
		press();
		IncursionFilm.at(110, () -> IncursionFilm.shot("e_night"));
		IncursionFilm.at(6, () -> {
			IncursionFilm.mc.options.hideGui = false;
			IncursionFilm.own();
		});
		IncursionFilm.at(8, HoldBot::use);
		IncursionFilm.at(4, HoldBot::useUp);
		IncursionFilm.at(40, () -> {
			System.out.println("[HARNESS] done");
			IncursionFilm.mc.stop();
		});
	}
}
