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

	/** Looks at all of it once and keeps it: the recorder leaves the game little time to build what comes into view. */
	private static void warm() {
		at(5, () -> {
			mc.options.hideGui = true;
			mc.options.renderDistance().set(24);
			mc.options.broadcastOptions();
		});
		double[][] spots = { { 560, 200, 660, 560, 170, 440 }, { 560, 200, 660, 450, 90, 700 }, { 560, 200, 660, 660, 130, 640 }, { 620.5, 172, 600, 620.5, 175, 400 }, { 620.5, 172, 480, 620.5, 180, 390 }, { 620.5, 175, 392, 620.5, 182, 306 }, { 470, 150, 640, 560, 190, 430 }, { 700, 210, 520, 580, 180, 420 }, { 560, 260, 540, 560, 190, 410 } };
		for (double[] c : spots) {
			at(10, () -> server(p -> {
				ServerLevel l = LatveriaSite.home(p.server);
				Vec3 a = Latveria.at(l, new Vec3(c[0], c[1], c[2])), d = Latveria.at(l, new Vec3(c[3], c[4], c[5])).subtract(a);
				p.teleportTo(l, a.x, a.y - 1.62, a.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
			}));
			at(c == spots[0] ? 900 : 120, () -> {
			});
		}
	}

	/** From the market through the east gate, round the hill, over the bridge and up to the throne, at a walker's height, faster on the long road. */
	private static void toTheThrone() {
		// the streets' and the road's own middle line (path.js), then straight over the bridge
		String line = "436,682 440,680 444,677 448,675 452,672 456,670 460,667 465,667 470,668 474,671 478,674 482,676 486,678 491,679 495,680 500,681 504,683 509,685 513,688 517,690 522,691 526,693 531,694 536,694 540,693 545,693 549,693 552,696 556,699 559,702 563,705 567,708 571,710 575,712 579,714 583,716 587,717 592,719 596,720 601,720 605,721 609,721 614,721 618,721 622,720 626,720 631,719 635,718 639,716 643,715 646,713 650,711 654,709 657,707 660,704 663,702 667,698 670,695 673,691 676,687 679,683 681,679 683,674 684,670 686,665 686,661 687,656 687,652 688,647 687,643 687,638 686,634 685,629 683,625 682,621 680,618 678,614 675,610 673,607 670,604 667,601 664,599 660,596 657,594 654,592 650,590 646,589 643,588 639,587 635,587 631,586 626,586 621,587 616,587 612,589 607,590 603,592 599,595 596,597 592,600 589,603 586,607 584,610 582,614 580,618 579,622 578,626 578,630 578,634 578,638 578,641 579,645 580,649 582,652 583,655 585,658 588,661 590,663 593,666 595,667 600,670 604,672 609,673 613,673 618,673 622,673 626,671 630,670 634,667 637,665 639,662 642,659 643,656 645,652 646,649 646,647 641,646 636,646 632,644 628,641 624,638 621,636 621,625 620,612 620,505 620,440 620,400 620,350 620,325";
		String[] of = line.split(" ");
		java.util.List<double[]> p = new java.util.ArrayList<>();
		for (int i = 0; i < of.length - 1; i++) {
			double u = Integer.parseInt(of[i].split(",")[0]) + .5, v = Integer.parseInt(of[i].split(",")[1]) + .5, x = Integer.parseInt(of[i + 1].split(",")[0]) + .5 - u, z = Integer.parseInt(of[i + 1].split(",")[1]) + .5 - v, d = Math.hypot(x, z);
			boolean road = u > 540 && v > 650 || u > 575 && v > 575 && Math.abs(u - 620.5) > 28;
			for (double q = 0; q < d; q += road ? 1.7 : u < 540 ? .5 : v > 440 ? .8 : .5) {
				p.add(new double[] { u + x * q / d, v + z * q / d });
			}
		}
		for (int k = 0; k < 3; k++) { // round corners
			for (int i = 2; i < p.size() - 2; i++) {
				p.set(i, new double[] { (p.get(i - 2)[0] + p.get(i)[0] + p.get(i + 2)[0]) / 3, (p.get(i - 2)[1] + p.get(i)[1] + p.get(i + 2)[1]) / 3 });
			}
		}
		at(10, () -> server(q -> {
			ServerLevel l = LatveriaSite.home(q.server);
			Vec3 e = eye(l, 436.5, 0, 682.5);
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
				double[] a = p.get(now), b = p.get(Math.min(p.size() - 1, now + 7));
				Vec3 e = a[1] < 632 && Math.abs(a[0] - 620.5) < 3 && now > p.size() / 2 ? Latveria.at(l, new Vec3(a[0], a[1] < 404 ? 172.7 : 169.7, a[1])) : eye(l, a[0], 0, a[1]), f = now + 7 < p.size() ? new Vec3(b[0] - a[0], 0, b[1] - a[1]) : new Vec3(0, 0, -1);
				float yaw = (float) Math.toDegrees(Math.atan2(-f.x, f.z)), pitch = a[1] < 400 && a[0] > 600 ? -6 : -4;
				if (Double.isNaN(c[0])) {
					c[0] = e.y;
					c[1] = yaw;
				}
				c[0] += (e.y - c[0]) * .16;
				c[1] += net.minecraft.util.Mth.wrapDegrees(yaw - c[1]) * .16;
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
			warm();
			fly("a_flying_in", 400, new double[][] { { 0, 640, 215, 1010, 560, 140, 640 }, { 110, 570, 185, 860, 530, 135, 600 }, { 200, 500, 165, 760, 530, 165, 480 }, { 290, 465, 185, 640, 550, 195, 420 }, { 400, 520, 245, 545, 560, 205, 400 }, { 500, 660, 230, 560, 580, 195, 410 }, { 600, 740, 200, 470, 590, 190, 400 } });
			if (what.endsWith("fly")) {
				at(40, () -> mc.stop());
				return;
			}
			if (!what.endsWith("two")) { // two: only the flight, the balcony, the hall and the way up
				fly("c_walk_through_doomstadt", 300, new double[][] { { 0, 412, 0, 802, 416, 98, 780 }, { 60, 416, 0, 784, 421, 99, 762 }, { 130, 421, 0, 764, 432, 106, 730 }, { 200, 427, 0, 746, 442, 114, 690 }, { 270, 433, 0, 726, 450, 118, 670 }, { 330, 438, 0, 707, 452, 120, 640 }, { 380, 440, 0, 692, 470, 140, 580 }, { 440, 436, 0, 688, 500, 170, 500 }, { 520, 432, 0, 687, 515, 190, 470 } });
			}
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
			fly("d_from_dooms_balcony", 300, new double[][] { { 0, 492, 190.4, 503, 489, 188, 512 }, { 100, 491, 190.2, 506, 484, 176, 540 }, { 200, 490.5, 190.2, 509.5, 464, 128, 620 }, { 290, 486, 193, 517, 452, 112, 640 }, { 380, 476, 192, 530, 436, 95, 660 } });
			if (!what.endsWith("two")) {
			at(5, () -> {
				cmd("time set 18000");
				cmd("weather thunder 100000");
			});
			fly("b_castle_at_night_in_the_rain", 300, new double[][] { { 0, 500, 128, 660, 552, 205, 420 }, { 130, 548, 150, 625, 556, 208, 420 }, { 260, 610, 172, 600, 560, 212, 410 } });
			at(5, () -> cmd("weather clear 100000"));
			}
		}
		at(5, () -> cmd("kill @e[type=projecthero:incursion_doom]"));
		at(5, () -> cmd("time set 1800"));
		at(5, () -> server(p -> p.setGameMode(GameType.SURVIVAL)));
		at(1, () -> heal = true);
		LatveriaActs.sit();
		at(80, () -> server(p -> {
			System.out.println("[HARNESS] he sits " + (com.projecthero.mod.incursion.latveria.LatveriaCastle.doom(p.serverLevel()) != null));
			p.setGameMode(GameType.SPECTATOR);
		}));
		if (!what.endsWith("throne")) {
			toTheThrone();
		}
		fly("e_throne_hall", 100, new double[][] { { 0, 620.5, 174, 392, 620.5, 184, 306 }, { 100, 616, 174.5, 366, 620.5, 183, 306 }, { 200, 620.5, 174, 340, 620.5, 179, 306 }, { 280, 620.5, 174.2, 324, 620.5, 176.5, 306 } });
		at(40, () -> mc.stop());
	}
}
