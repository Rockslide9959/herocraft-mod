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
		look("9_street", 100, 453.5, 0, 741, 448, 98, 712);
		look("10_town_air", 200, 330, 190, 830, 440, 90, 660);
		look("11_road", 300, 540.5, 0, 960, 520, 100, 900);
		look("12_edge", 400, 560, 170, 1090, 540, 110, 960);
		look("13_lab_door", 300, 620.5, 88, 536, 620.5, 84, 515);
		at(5, () -> cmd("time set 18000"));
		look("14_night", 200, 548, 150, 625, 556, 212, 420);
		look("15_street_night", 200, 453.5, 0, 741, 448, 98, 712);
		at(5, () -> server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			BlockPos hall = BlockPos.containing(Latveria.at(l, Latveria.places(l).hall())).below(), road = BlockPos.containing(Latveria.at(l, new Vec3(453.5, 0, 741))).below();
			boolean stays = !l.setBlock(hall, Blocks.DIRT.defaultBlockState(), 3);
			System.out.println("[HARNESS] street " + l.getBlockState(road) + ", castle keeps " + stays + " " + l.getBlockState(hall) + ", wrong before anything happened " + LatveriaGuard.healNow(l));
			l.explode(null, road.getX(), road.getY() + 1, road.getZ(), 6, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
			System.out.println("[HARNESS] after blast " + l.getBlockState(road) + ", mended " + LatveriaGuard.healNow(l) + " " + l.getBlockState(road));
			System.out.println("[HARNESS] people " + l.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, p.getBoundingBox().inflate(200)).size());
		}));
		at(30, () -> mc.stop());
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
}
