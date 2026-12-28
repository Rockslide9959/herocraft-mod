package com.projecthero.mod.client;

import static com.projecthero.mod.client.IncursionFilm.*;

import com.projecthero.mod.incursion.latveria.Latveria;
import com.projecthero.mod.incursion.latveria.LatveriaGuard;
import com.projecthero.mod.incursion.latveria.LatveriaPlan;
import com.projecthero.mod.incursion.latveria.LatveriaSite;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS: pictures of Latveria's land. Places are the land's own coordinates. */
final class LatveriaFilm {
	static void look(String name, int wait, double x, double y, double z, double lx, double ly, double lz) {
		at(10, () -> server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			Vec3 a = Latveria.at(l, new Vec3(x, y, z)).add(0, y == 0 ? 0 : -1.62, 0), d = Latveria.at(l, new Vec3(lx, ly, lz)).subtract(a.add(0, 1.62, 0));
			p.teleportTo(l, a.x, a.y, a.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
		}));
		at(wait, () -> shot(name));
	}

	static void land() {
		at(20, () -> {
			own();
			mc.options.hideGui = true;
			mc.options.renderDistance().set(16);
			mc.options.broadcastOptions();
			mc.options.simulationDistance().set(5);
			cmd("gamerule doMobSpawning false");
			cmd("gamerule doDaylightCycle false");
			cmd("gamerule doWeatherCycle false");
			cmd("time set 2500");
			server(p -> {
				p.setGameMode(GameType.SPECTATOR);
				ServerLevel l = LatveriaSite.home(p.server);
				System.out.println("[HARNESS] land in " + l.dimension().location() + " at " + LatveriaSite.of(l) + " plan complete " + LatveriaPlan.get().complete());
			});
		});
		look("1_over", 1100, 512, 180, 640, 566, 206, 440);
		look("2_hill", 200, 640, 182, 672, 608, 190, 500);
		look("3_court", 200, 632, 170, 478, 600, 196, 400);
		look("4_hall", 120, 620.5, 176, 372, 620.5, 183, 304);
		look("5_great_hall", 100, 512, 175, 470, 560, 174, 450);
		look("6_library", 100, 571, 187, 358, 545, 174, 330);
		look("7_balcony", 300, 495, 197, 500, 462, 138, 600);
		look("8_market", 300, 432.5, 93.6, 687, 452, 112, 600);
		look("9_street", 100, 425.5, 0, 752, 446, 114, 680);
		look("10_town_air", 200, 330, 190, 830, 440, 90, 660);
		look("11_road", 300, 540.5, 0, 960, 520, 100, 900);
		look("12_edge", 400, 560, 170, 1090, 540, 110, 960);
		look("13_lab_door", 300, 620.5, 88, 536, 620.5, 84, 515);
		at(5, () -> cmd("time set 18000"));
		look("14_night", 200, 548, 150, 625, 556, 212, 420);
		look("15_street_night", 200, 425.5, 0, 752, 446, 114, 680);
		look("16_hall_night", 150, 620.5, 174, 394, 620.5, 186, 306);
		at(5, () -> {
			cmd("time set 2500");
			cmd("weather rain 100000");
		});
		look("17_snowfall_market", 200, 441, 0, 672, 405, 97, 650);
		look("18_snowfall_bridge", 200, 620.5, 169.7, 585, 620.5, 180, 500);
		at(5, () -> cmd("weather clear 100000"));
		look("19_road", 200, 541, 0, 972, 520, 100, 900);
		look("20_gate", 200, 414, 0, 806, 414, 97, 780);
		look("21_lane", 100, 398, 0, 737, 414, 93, 726);
		look("22_wall", 100, 480, 0, 640, 520, 98, 600);
		look("23_hill", 200, 620.5, 0, 640, 620.5, 176, 600);
		look("24_castle_gate", 100, 620.5, 169.7, 520, 620.5, 176, 460);
		look("25_court", 100, 655, 169.7, 420, 600, 176, 470);
		look("26_hall_front", 100, 620.5, 169.7, 434, 620.5, 182, 398);
		look("27_chapel", 100, 475, 171, 448, 475, 178, 400);
		look("28_armoury", 60, 574, 172, 433, 560, 170, 408);
		look("29_treasury", 60, 563, 171, 398, 563, 169, 378);
		look("30_study", 60, 511, 172, 344, 494, 171, 318);
		look("31_dungeon", 60, 534, 153, 457, 550, 152, 456);
		for (int w = 0; w < 2; w++) { // the picture's speed at a render distance of 12, by day and in snowfall
			String when = w == 0 ? "clear" : "snowfall";
			at(5, () -> {
				mc.options.renderDistance().set(12);
				mc.options.framerateLimit().set(260);
				mc.options.enableVsync().set(false);
				cmd(when.equals("clear") ? "weather clear 100000" : "weather rain 100000");
			});
			rate(when + " ordinary country", 520, 140, 2400, 520, 100, 2300);
			rate(when + " market", 441, 0, 672, 405, 97, 650);
			rate(when + " over the town", 330, 190, 830, 440, 90, 660);
			rate(when + " castle from the air", 512, 180, 640, 566, 206, 440);
			rate(when + " court", 632, 170, 478, 600, 196, 400);
			rate(when + " throne hall", 620.5, 174, 394, 620.5, 186, 306);
		}
		at(5, () -> server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			BlockPos hall = BlockPos.containing(Latveria.at(l, Latveria.places(l).hall())).below(), road = BlockPos.containing(Latveria.at(l, new Vec3(425.5, 0, 752))).below();
			boolean stays = !l.setBlock(hall, Blocks.DIRT.defaultBlockState(), 3);
			System.out.println("[HARNESS] street " + l.getBlockState(road) + ", castle keeps " + stays + " " + l.getBlockState(hall) + ", wrong before anything happened " + LatveriaGuard.healNow(l));
			l.explode(null, road.getX(), road.getY() + 1, road.getZ(), 6, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
			System.out.println("[HARNESS] after blast " + l.getBlockState(road) + ", mended " + LatveriaGuard.healNow(l) + " " + l.getBlockState(road));
			System.out.println("[HARNESS] people " + l.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, p.getBoundingBox().inflate(200)).size());
		}));
		at(30, () -> mc.stop());
	}

	private static void rate(String name, double x, double y, double z, double lx, double ly, double lz) {
		look("fps_" + name.replace(' ', '_'), 300, x, y, z, lx, ly, lz);
		at(1, () -> frames = 0);
		for (int i = 0; i < 80; i++) {
			at(1, () -> frames += mc.getFps());
		}
		at(1, () -> System.out.println("[HARNESS] picture at 12: " + name + " " + frames / 80 + " a second"));
	}

	/** From the market through the east gate, round the hill, over the bridge and up to the throne, at a walker's height, faster on the long road. */
	private static void toTheThrone() {
		double[][] way = { { 432, 690, .45 }, { 440, 676, .45 }, { 448, 665, .5 }, { 463, 666, .5 }, { 477, 673, .5 }, { 498, 680, .55 }, { 519, 691, .7 }, { 534, 694, 1 }, { 550, 693, 1.6 }, { 579, 714, 2 }, { 613, 721, 2.2 }, { 645, 714, 2.2 }, { 671, 693, 2.2 }, { 687, 660, 2.2 }, { 683, 625, 2.2 }, { 664, 599, 2.2 }, { 637, 587, 2.2 },
				{ 602, 593, 2.2 }, { 580, 619, 2.2 }, { 580, 649, 2.2 }, { 599, 669, 2.2 }, { 632, 668, 2 }, { 647, 652, 1.4 }, { 636, 642, .8 }, { 621, 634, .8 }, { 620.5, 610, .9 }, { 620.5, 505, .9 }, { 620.5, 470, .6 }, { 620.5, 440, .5 }, { 620.5, 400, .5 }, { 620.5, 350, .5 }, { 620.5, 325, .3 } };
		java.util.List<double[]> p = new java.util.ArrayList<>();
		for (int i = 0; i < way.length - 1; i++) {
			double d = Math.hypot(way[i + 1][0] - way[i][0], way[i + 1][1] - way[i][1]);
			for (double q = 0; q < d; q += way[i][2]) {
				p.add(new double[] { way[i][0] + (way[i + 1][0] - way[i][0]) * q / d, way[i][1] + (way[i + 1][1] - way[i][1]) * q / d });
			}
		}
		for (int k = 0; k < 6; k++) { // round corners
			for (int i = 5; i < p.size() - 5; i++) {
				p.set(i, new double[] { (p.get(i - 5)[0] + p.get(i)[0] + p.get(i + 5)[0]) / 3, (p.get(i - 5)[1] + p.get(i)[1] + p.get(i + 5)[1]) / 3 });
			}
		}
		at(10, () -> server(q -> {
			ServerLevel l = LatveriaSite.home(q.server);
			Vec3 e = eye(l, 432, 0, 690);
			q.teleportTo(l, e.x, e.y - 1.62, e.z, 180, 0);
		}));
		at(300, () -> {
			own();
			film("f_walk_up_to_the_throne", 1.5, 10);
		});
		double[] c = { Double.NaN, 0, 0 };
		for (int t = 0; t < p.size(); t++) {
			int now = t;
			at(1, () -> {
				ServerLevel l = LatveriaSite.home(mc.getSingleplayerServer());
				double[] a = p.get(now), b = p.get(Math.min(p.size() - 1, now + 22));
				Vec3 e = a[1] < 439 && a[0] > 600 ? Latveria.at(l, new Vec3(a[0], 172.7, a[1])) : eye(l, a[0], 0, a[1]), f = now + 22 < p.size() ? new Vec3(b[0] - a[0], 0, b[1] - a[1]) : new Vec3(0, 0, -1);
				float yaw = (float) Math.toDegrees(Math.atan2(-f.x, f.z)), pitch = a[1] < 400 && a[0] > 600 ? -6 : -4;
				if (Double.isNaN(c[0])) {
					c[0] = e.y;
					c[1] = yaw;
				}
				c[0] += (e.y - c[0]) * .16;
				c[1] += net.minecraft.util.Mth.wrapDegrees(yaw - c[1]) * .12;
				mc.player.setDeltaMovement(Vec3.ZERO);
				mc.player.setPos(e.x, c[0] - 1.62, e.z);
				mc.player.setYRot(mc.player.getYRot() + net.minecraft.util.Mth.wrapDegrees((float) c[1] - mc.player.getYRot()));
				mc.player.setXRot(pitch);
			});
		}
		at(4, IncursionFilm::stop);
	}

	private static long worst, sum, frames, lastFrame, slow;
	private static int ticks;

	/** Flying in at a good speed, over today's land and over the first one, both new to the world. */
	static void speed() {
		int far = Integer.getInteger("latveria.view", 12);
		at(20, () -> {
			own();
			mc.options.renderDistance().set(far);
			mc.options.broadcastOptions();
			cmd("gamerule doDaylightCycle false");
			cmd("time set 2500");
			server(p -> {
				p.setGameMode(GameType.SPECTATOR);
				ServerLevel l = LatveriaSite.home(p.server);
				try { // a first land beside it, as an older world has
					var get = LatveriaSite.class.getDeclaredMethod("get", ServerLevel.class);
					var publish = LatveriaSite.class.getDeclaredMethod("publish", ServerLevel.class);
					var old = LatveriaSite.class.getDeclaredField("old");
					get.setAccessible(true);
					publish.setAccessible(true);
					old.setAccessible(true);
					Object site = get.invoke(null, l);
					old.set(site, new LatveriaSite.Place(LatveriaSite.of(l).x(), LatveriaSite.of(l).z() + 3008, true));
					publish.invoke(site, l);
				} catch (ReflectiveOperationException e) {
					System.out.println("[HARNESS] " + e);
				}
			});
		});
		for (int k = 0; k < 3; k++) {
			int run = k; // 0: ordinary country south of it, 1: the first land, 2: today's
			String name = new String[] { "ordinary country", "first land", "today's land" }[k];
			int u = k == 2 ? 520 : 400, from = k == 0 ? 5800 : k == 1 ? 4100 : 1300;
			at(20, () -> server(p -> p.teleportTo(LatveriaSite.home(p.server), LatveriaSite.of(LatveriaSite.home(p.server)).x() + u, 230, LatveriaSite.of(LatveriaSite.home(p.server)).z() + from, 180, 25)));
			at(400, () -> {
				worst = sum = frames = slow = 0;
				ticks = 0;
				lastFrame = System.nanoTime();
			});
			for (int i = 0; i < 700; i++) {
				int n = i;
				at(1, () -> {
					long now = System.nanoTime();
					mc.player.setDeltaMovement(0, 0, 0);
					mc.player.setPos(mc.player.getX(), 230, mc.player.getZ() - 1.4);
					mc.player.setYRot(180);
					var srv = mc.getSingleplayerServer();
					long t = srv.getTickTimesNanos()[srv.getTickCount() % 100];
					sum += t;
					worst = Math.max(worst, t);
					slow += t > 50_000_000L ? 1 : 0;
					frames += mc.getFps();
					ticks++;
					if (n == 699) {
						System.out.println("[HARNESS] " + name + ": server tick " + sum / ticks / 1000 + " us, worst " + worst / 1000 + " us, over 50 ms " + slow + " of " + ticks + "; picture " + frames / ticks + " a second; chunk waiting " + mc.level.getChunkSource().getLoadedChunksCount());
						System.out.println("[HARNESS]   painter first: " + System.getProperty("latveria.time0") + "; today's: " + System.getProperty("latveria.time1"));
					}
				});
			}
			if (run == 2) {
				at(200, () -> shot("speed_end"));
			}
		}
		at(40, () -> mc.stop());
	}

	/** One film: the camera glides through these points (tick, eye, look; the land's coordinates, eye y 0 = walking on the street). */
	private static void fly(String name, int load, double[][] k) {
		double[] a = k[0];
		at(10, () -> server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			Vec3 e = eye(l, a[1], a[2], a[3]);
			p.teleportTo(l, e.x, e.y - 1.62, e.z, 180, 0);
		}));
		at(load, () -> {
			own();
			film(name, 1.5, 10);
		});
		int len = (int) k[k.length - 1][0];
		double[] walk = { Double.NaN };
		for (int t = 0; t <= len; t++) {
			int now = t;
			at(1, () -> {
				int i = 0;
				while (i < k.length - 2 && k[i + 1][0] <= now) {
					i++;
				}
				double q = (now - k[i][0]) / (k[i + 1][0] - k[i][0]);
				double[] c = new double[7];
				for (int d = 1; d < 7; d++) { // Catmull-Rom
					double p0 = k[Math.max(0, i - 1)][d], p1 = k[i][d], p2 = k[i + 1][d], p3 = k[Math.min(k.length - 1, i + 2)][d];
					c[d] = .5 * (2 * p1 + (p2 - p0) * q + (2 * p0 - 5 * p1 + 4 * p2 - p3) * q * q + (3 * p1 - p0 - 3 * p2 + p3) * q * q * q);
				}
				ServerLevel l = LatveriaSite.home(mc.getSingleplayerServer());
				Vec3 e = eye(l, c[1], k[i][2] == 0 ? 0 : c[2], c[3]), look = Latveria.at(l, new Vec3(c[4], c[5], c[6]));
				if (k[i][2] == 0) { // steps in the street come softly
					walk[0] = Double.isNaN(walk[0]) ? e.y : walk[0] + (e.y - walk[0]) * .18;
					e = new Vec3(e.x, walk[0], e.z);
				}
				Vec3 d = look.subtract(e);
				mc.player.setDeltaMovement(Vec3.ZERO);
				mc.player.setPos(e.x, e.y - 1.62, e.z);
				float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
				mc.player.setYRot(mc.player.getYRot() + net.minecraft.util.Mth.wrapDegrees(yaw - mc.player.getYRot()));
				mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
			});
		}
		at(4, IncursionFilm::stop);
	}

	private static Vec3 eye(ServerLevel l, double x, double y, double z) {
		return Latveria.at(l, new Vec3(x, y, z)).add(0, y == 0 ? 1.7 : 0, 0);
	}

	/** The five films the user gets. */
	static void films() {
		at(20, () -> {
			own();
			mc.options.hideGui = true;
			mc.options.renderDistance().set(16);
			mc.options.simulationDistance().set(8);
			mc.options.fov().set(75);
			mc.options.broadcastOptions();
			for (String c : new String[] { "gamerule doMobSpawning false", "gamerule projectheroSpawnCallings false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "time set 1800" }) {
				cmd(c);
			}
			server(p -> p.setGameMode(GameType.SPECTATOR));
		});
		if (!what.endsWith("throne")) {
			fly("a_flying_in", 900, new double[][] { { 0, 640, 215, 1010, 560, 140, 640 }, { 110, 560, 185, 850, 540, 150, 560 }, { 210, 440, 165, 720, 545, 185, 440 }, { 310, 425, 200, 560, 556, 205, 420 }, { 420, 520, 245, 545, 560, 205, 400 }, { 520, 660, 230, 560, 580, 195, 410 } });
			fly("c_walk_through_doomstadt", 300, new double[][] { { 0, 412, 0, 802, 416, 98, 780 }, { 60, 416, 0, 784, 421, 99, 762 }, { 130, 421, 0, 764, 432, 106, 730 }, { 200, 427, 0, 746, 442, 114, 690 }, { 270, 433, 0, 726, 450, 118, 670 }, { 330, 438, 0, 707, 452, 120, 640 }, { 380, 440, 0, 692, 470, 140, 580 }, { 440, 436, 0, 688, 500, 170, 500 }, { 520, 432, 0, 687, 515, 190, 470 } });
			at(5, () -> server(p -> {
				ServerLevel l = LatveriaSite.home(p.server);
				Vec3 b = Latveria.at(l, Latveria.places(l).balcony());
				p.teleportTo(l, b.x, b.y + 6, b.z, 180, 0);
			}));
			at(200, () -> server(p -> {
				ServerLevel l = (ServerLevel) p.level();
				Vec3 b = Latveria.at(l, new Vec3(488.5, 187, 512.5));
				var doom = com.projecthero.mod.incursion.IncursionItems.DOOM.create(l);
				doom.setNoAi(true);
				doom.moveTo(b.x, b.y, b.z, 25, 5);
				doom.yBodyRot = doom.yHeadRot = 25;
				l.addFreshEntity(doom);
			}));
			fly("d_from_dooms_balcony", 300, new double[][] { { 0, 499.5, 190, 495, 484, 184, 530 }, { 90, 497, 192.5, 498.5, 466, 150, 600 }, { 200, 494, 196, 502, 458, 128, 620 }, { 300, 484, 196, 520, 436, 95, 660 } });
			at(5, () -> {
				cmd("time set 18000");
				cmd("weather thunder 100000");
			});
			fly("b_castle_at_night_in_the_rain", 300, new double[][] { { 0, 500, 128, 660, 552, 205, 420 }, { 130, 548, 150, 625, 556, 208, 420 }, { 260, 610, 172, 600, 560, 212, 410 } });
			at(5, () -> cmd("weather clear 100000"));
		}
		at(5, () -> cmd("kill @e[type=projecthero:incursion_doom]"));
		LatveriaActs.sit();
		if (!what.endsWith("throne")) {
			toTheThrone();
		}
		fly("e_throne_hall", 100, new double[][] { { 0, 620.5, 174, 392, 620.5, 184, 306 }, { 100, 616, 174.5, 366, 620.5, 183, 306 }, { 200, 620.5, 174, 340, 620.5, 179, 306 }, { 280, 620.5, 174.2, 324, 620.5, 176.5, 306 } });
		at(40, () -> mc.stop());
	}
}
