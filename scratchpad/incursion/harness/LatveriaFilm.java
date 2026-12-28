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

/** TEMP-HARNESS: pictures of Latveria's land. */
final class LatveriaFilm {
	static void look(String name, int wait, double x, double y, double z, double lx, double ly, double lz) {
		at(10, () -> server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			Vec3 a = Latveria.exact(l, x, y, z), d = Latveria.exact(l, lx, ly, lz).subtract(a);
			p.teleportTo(l, a.x, a.y, a.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
		}));
		at(wait, () -> shot(name));
	}

	static void land() {
		at(20, () -> {
			own();
			mc.options.hideGui = true;
			mc.options.renderDistance().set(24);
			mc.options.broadcastOptions();
			mc.options.simulationDistance().set(5);
			cmd("gamerule doMobSpawning false");
			cmd("gamerule doDaylightCycle false");
			cmd("gamerule doWeatherCycle false");
			cmd("time set 2500");
			server(p -> {
				p.setGameMode(GameType.SPECTATOR);
				ServerLevel l = LatveriaSite.home(p.server);
				System.out.println("[HARNESS] land in " + l.dimension().location() + " at " + Latveria.exact(l, 120, 70, 150) + " plan complete " + LatveriaPlan.get().complete());
			});
		});
		look("1_over", 1500, 124, 175, 420, 120, 60, 150);
		look("2_hill", 400, 126, 76, 268, 120, 82, 120);
		look("3_village", 200, 66, 78, 306, 66, 40, 240);
		look("4_road", 500, 118, 24, 500, 118, 14, 420);
		look("5_lab", 400, 20, 30, 116, 62, 22, 116);
		look("6_hall", 100, 120, 78, 130, 120, 76, 90);
		look("7_edge", 700, 118, 120, 640, 118, 30, 380);
		at(5, () -> server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			BlockPos hall = BlockPos.containing(Latveria.exact(l, 120, 69, 110)), hill = BlockPos.containing(Latveria.at(l, Latveria.HILL)).below();
			boolean stays = !l.setBlock(hall, Blocks.DIRT.defaultBlockState(), 3);
			System.out.println("[HARNESS] ground " + l.getBlockState(hill) + ", castle keeps " + stays + " " + l.getBlockState(hall));
			l.explode(null, hill.getX(), hill.getY() + 1, hill.getZ(), 6, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
			System.out.println("[HARNESS] after blast " + l.getBlockState(hill) + ", mended " + LatveriaGuard.healNow(l) + " " + l.getBlockState(hill));
		}));
		at(30, () -> mc.stop());
	}
}
