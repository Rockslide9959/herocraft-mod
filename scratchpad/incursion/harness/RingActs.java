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
		IncursionFilm.mc.options.renderDistance().set(8);
		IncursionFilm.mc.options.broadcastOptions();
		int[] n = { 0 };
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (++n[0] % 20 == 0 && HoldBot.state().startsWith("holding true")) {
				System.out.println("[HARNESS] fps " + mc.getFps() + " free MB " + (Runtime.getRuntime().maxMemory() - Runtime.getRuntime().totalMemory() + Runtime.getRuntime().freeMemory()) / 1048576);
			}
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> s.getPlayerList().getPlayers().forEach(HoldTest::full));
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
			com.projecthero.mod.shangchi.RingColour.pick(p, com.projecthero.mod.shangchi.RingColour.ORANGE);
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

	private static void guide(String key) {
		var all = com.projecthero.mod.hero.guide.HeroPackGuide.chapters();
		for (int i = 0; i < all.size(); i++) {
			if (all.get(i).title().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals("projecthero.guide." + key)) {
				call("openChapter", i, -1);
			}
		}
	}

	private static void call(String name, Object... args) {
		try {
			for (var m : com.projecthero.mod.client.gui.HeroPackGuideScreen.class.getDeclaredMethods()) {
				if (m.getName().equals(name) && m.getParameterCount() == args.length) {
					m.setAccessible(true);
					m.invoke(IncursionFilm.mc.screen, args);
					return;
				}
			}
		} catch (ReflectiveOperationException | IllegalArgumentException x) {
			x.printStackTrace(System.out);
		}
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
		// ---- from outside, in the order of the user's clip: the launch, the flat circles, the flower, the pillar from the side and from below, letting go
		IncursionFilm.at(10, () -> {
			place(20, -50);
			cam(4.6, 1.2, 3.2, -.4, 1.9, .3);
			HoldTest.keep = true;
		});
		IncursionFilm.at(10, () -> IncursionFilm.film("a_outside", 1.5, 10));
		press();
		IncursionFilm.at(40, () -> cam(5, 1.0, -9, -3, 9, 8));
		IncursionFilm.at(66, () -> cam(66, 5, 50, -10, 26, 28));
		IncursionFilm.at(80, () -> IncursionFilm.server(p -> HoldTest.harder(p, 9700, 100)));
		IncursionFilm.at(75, () -> cam(84, 5, 62, -10, 30, 28));
		IncursionFilm.at(60, () -> cam(6, .8, -5, -8, 17, 24));
		IncursionFilm.at(60, () -> cam(3.0, 1.4, 4.2, 0, 1.6, 0));
		IncursionFilm.at(80, () -> {
			log("outside");
			cam(8, 1.0, -9, -4, 11, 10);
		});
		IncursionFilm.at(20, () -> {
		});
		press();
		IncursionFilm.at(60, IncursionFilm::stop);
		IncursionFilm.at(2, () -> log("home"));
		// ---- his own eyes
		IncursionFilm.at(10, () -> {
			IncursionFilm.own();
			IncursionFilm.mc.options.hideGui = true;
			place(20, -50);
		});
		IncursionFilm.at(10, () -> IncursionFilm.film("b_own_eyes", 1.5, 10));
		press();
		IncursionFilm.at(4, () -> {
			IncursionFilm.mc.options.setCameraType(CameraType.FIRST_PERSON);
			IncursionFilm.mc.options.hideGui = false;
		});
		IncursionFilm.at(140, () -> IncursionFilm.server(p -> HoldTest.harder(p, 9700, 100)));
		IncursionFilm.at(150, () -> log("own eyes"));
		press();
		IncursionFilm.at(56, IncursionFilm::stop);
		// ---- the behind-the-back view with the game on the screen, then his strength runs out
		IncursionFilm.at(30, () -> {
			IncursionFilm.own();
			IncursionFilm.mc.options.hideGui = false;
			place(60, -50);
			HoldTest.keep = false;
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
			cam(8, 1.0, -9, -4, 11, 10);
			IncursionFilm.server(p -> {
				for (int i = 0; i < 12; i++) {
					Holding.answer(p, 0, com.projecthero.mod.incursion.hold.Hold.STRAY);
				}
			});
		});
		IncursionFilm.at(85, IncursionFilm::stop);
		IncursionFilm.at(2, () -> {
			log("after");
			HoldBot.on = true;
			IncursionFilm.cmd("time set 18000");
			place(20, -50);
			cam(66, 5, 50, -10, 26, 28);
		});
		IncursionFilm.at(20, () -> {
		});
		press();
		IncursionFilm.at(110, () -> IncursionFilm.shot("e_night"));
		IncursionFilm.at(6, () -> {
			IncursionFilm.mc.options.hideGui = false;
			IncursionFilm.own();
		});
		press();
		IncursionFilm.at(60, () -> com.projecthero.mod.client.gui.MoveListOverlay.forceHeld = true);
		IncursionFilm.at(6, () -> IncursionFilm.shot("f_move_list"));
		IncursionFilm.at(4, () -> com.projecthero.mod.client.gui.MoveListOverlay.forceHeld = false);
		for (String c : new String[] { "shang_chi", "incursion" }) {
			IncursionFilm.at(6, () -> com.projecthero.mod.client.gui.HeroPackGuideScreen.open());
			IncursionFilm.at(6, () -> guide(c));
			for (int i = 0; i < 6; i++) {
				String name = "g_guide_" + c + "_" + i;
				IncursionFilm.at(10, () -> IncursionFilm.shot(name));
				IncursionFilm.at(4, () -> call("turn", 1));
			}
			IncursionFilm.at(4, () -> IncursionFilm.mc.setScreen(null));
		}
		IncursionFilm.at(10, () -> {
			System.out.println("[HARNESS] done");
			IncursionFilm.mc.stop();
		});
	}
}
