package com.projecthero.mod.client;

import static com.projecthero.mod.client.IncursionFilm.*;

import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.other.OtherEarth;

import net.minecraft.client.CameraType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS "beam": the beams of the running machines from many places, at noon, at night, in rain, on every day of the countdown and on both Earths. */
final class BeamActs {
	private static volatile Vec3 foot;

	private static void me(String c) {
		server(p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c));
	}

	private static void view(String name, double x, double y, double z, double lx, double ly, double lz) {
		at(4, () -> {
			mc.options.hideGui = true;
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			camPos = foot.add(x, y, z);
			camLook = foot.add(lx, ly, lz);
		});
		at(14, () -> shot(name));
	}

	private static void views(String n) {
		view(n + "_beside", 6, 1.7, 9, -3, 9, -5);
		view(n + "_up", 2.5, 1.6, 2.5, -1, 12, -6);
		view(n + "_far", 60, 6, 85, 0, 32, 0);
		double y = Math.toRadians(150), u = Math.toRadians(38), c = Math.cos(y), s = Math.sin(y); // with the planet behind it
		view(n + "_planet", -c * 13 + s * 5, 2, -s * 13 - c * 5, c * 14, 14 * Math.tan(u) * .75, s * 14);
	}

	private static void left(int day, int in) {
		server(p -> {
			IncursionState st = IncursionState.get(p.server);
			st.remaining = st.total - (day - 1) * 24000 - in;
			st.setDirty();
		});
	}

	static void plan() {
		at(20, () -> {
			own();
			mc.options.renderDistance().set(12);
			mc.options.broadcastOptions();
			heal = true;
			cmd("gamerule doMobSpawning false");
			cmd("gamerule projectheroSpawnCallings false");
			cmd("gamerule doDaylightCycle false");
			cmd("weather clear");
			cmd("time set 5000");
			server(p -> {
				IncursionState st = IncursionState.get(p.server);
				st.phase = IncursionState.Phase.COUNTDOWN;
				st.total = 4 * 24000;
				st.remaining = st.total - 39950; // told to the players at the next full 200
				st.answer = OtherEarth.YES;
				st.setDirty();
				p.setGameMode(GameType.CREATIVE);
			});
		});
		at(160, () -> me("incursionmachines set"));
		at(40, () -> server(p -> {
			foot = Vec3.atBottomCenterOf(IncursionState.get(p.server).machines.at[0]);
			p.teleportTo(p.serverLevel(), foot.x, foot.y, foot.z + 5, 180, -20);
		}));
		at(40, () -> me("incursionmachines start"));
		at(230, () -> { });
		views("b1_noon");
		at(4, () -> film("b2_beam_day", 1, 14));
		at(120, IncursionFilm::stop);
		at(4, () -> cmd("time set 18000"));
		views("b3_night");
		at(4, () -> cmd("weather rain"));
		at(100, () -> { });
		views("b4_rain");
		at(4, () -> {
			cmd("weather clear");
			cmd("time set 5000");
			own();
			mc.options.hideGui = false;
		});
		at(100, () -> shot("b5_screen"));
		at(4, () -> me("incursionmachines end"));
		at(20, () -> left(4, 11950)); // the ground overhead
		at(1100, () -> me("incursionmachines set"));
		at(40, () -> server(p -> {
			foot = Vec3.atBottomCenterOf(IncursionState.get(p.server).machines.at[0]);
			p.teleportTo(p.serverLevel(), foot.x, foot.y, foot.z + 5, 180, -20);
		}));
		at(40, () -> me("incursionmachines start"));
		at(240, () -> { });
		views("b6_last_day");
		at(4, () -> me("incursionmachines end"));
		at(40, () -> left(2, 0));
		at(20, () -> me("incursionmachines set"));
		at(40, () -> me("otherearth go"));
		at(240, () -> server(p -> {
			foot = Vec3.atBottomCenterOf(IncursionState.get(p.server).machines.at[1]);
			p.teleportTo(p.serverLevel(), foot.x, foot.y, foot.z + 5, 180, -20);
		}));
		at(100, () -> me("incursionmachines start"));
		at(200, () -> { });
		views("b7_other_earth");
		at(20, () -> mc.stop());
	}
}
