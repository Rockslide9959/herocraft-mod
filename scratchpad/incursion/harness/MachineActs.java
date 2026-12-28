package com.projecthero.mod.client;

import static com.projecthero.mod.client.IncursionFilm.*;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.latveria.LatveriaLab;
import com.projecthero.mod.incursion.latveria.LatveriaSite;
import com.projecthero.mod.incursion.machines.MachineEntity;
import com.projecthero.mod.incursion.machines.MachineState;
import com.projecthero.mod.incursion.other.OtherEarth;

import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS: the laboratory and the two machines (part 6). "mclab" the hall and its alarm, "mchome" and "mcthere" the half hour on each Earth. */
final class MachineActs {
	private static volatile Vec3 foot;

	private static void me(String c) {
		server(p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c));
	}

	private static void told(String what) {
		server(p -> {
			MachineState m = IncursionState.get(p.server).machines;
			System.out.println("[HARNESS] " + what + ": " + p.level().dimension().location() + " " + BlockPos.containing(p.position()) + " where " + m.where[0] + "/" + m.where[1] + " left " + m.left + " doom " + m.doom + " breaking " + m.breaking[0] + "/" + m.breaking[1] + " beaten " + m.beaten[0] + "/" + m.beaten[1] + " health " + java.util.Arrays.toString(m.health) + " lost " + m.lost + " scene " + Cinematics.scene(p) + " hp " + p.getHealth());
		});
	}

	private static void prepare(int answer) {
		at(20, () -> {
			own();
			mc.options.renderDistance().set(12);
			mc.options.broadcastOptions();
			cmd("gamerule doMobSpawning false");
			cmd("gamerule projectheroSpawnCallings false");
			cmd("time set 11200");
			server(p -> {
				IncursionState st = IncursionState.get(p.server);
				st.phase = IncursionState.Phase.COUNTDOWN;
				st.total = st.remaining = 4 * 24000;
				st.answer = answer;
				st.setDirty();
				p.setAttached(com.projecthero.mod.incursion.latveria.LatveriaDefence.SEEN, true); // the way in was filmed before
				p.setGameMode(GameType.SURVIVAL);
			});
			heal = true;
		});
	}

	private static void camera(Vec3 o, double x, double y, double z, double lx, double ly, double lz) {
		mc.options.hideGui = true;
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		camPos = o.add(x, y, z);
		camLook = o.add(lx, ly, lz);
	}

	private static void call(MinecraftServer server, String name, Object... args) {
		try {
			for (var m : Class.forName("com.projecthero.mod.incursion.machines.Defence").getDeclaredMethods()) {
				if (m.getName().equals(name) && m.getParameterCount() == args.length) {
					m.setAccessible(true);
					m.invoke(null, args);
					return;
				}
			}
			System.out.println("[HARNESS] ERROR no " + name);
		} catch (ReflectiveOperationException e) {
			e.printStackTrace(System.out);
		}
	}

	/** The hall, the machine on somebody's back, and what the alarm wakes. */
	static void lab() {
		prepare(OtherEarth.YES);
		at(10, () -> server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			p.setGameMode(GameType.CREATIVE);
			foot = LatveriaLab.place(l, Vec3.ZERO);
			Vec3 at = LatveriaLab.place(l, new Vec3(31, 10, 44));
			p.teleportTo(l, at.x, at.y, at.z, 180, 0);
		}));
		at(900, () -> {
			server(p -> p.setGameMode(GameType.SURVIVAL));
			mc.options.hideGui = true;
			shot("l1_hall");
		});
		at(5, () -> camera(foot, 32, 15, 34, 32, 12, 24));
		at(20, () -> shot("l2_machines"));
		at(5, () -> {
			own();
			server(p -> {
				for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(40), x -> x instanceof MachineEntity)) {
					if (((MachineEntity) e).index() == 0) {
						p.interactOn(e, InteractionHand.MAIN_HAND);
						break;
					}
				}
			});
			film("s8_lab_alarm", 1, 10);
		});
		at(136, () -> {
			stop();
			told("after the alarm");
			server(p -> p.server.tickRateManager().setTickRate(20));
		});
		at(20, () -> {
			mc.options.hideGui = false;
			shot("l3_carried_first_person");
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		at(20, () -> shot("l4_on_his_back"));
		at(200, () -> {
			shot("l5_robots");
			told("with the robots");
		});
		at(10, () -> mc.stop());
	}

	private static void look(String name, double... c) {
		at(4, () -> camera(foot, c[0], c[1], c[2], c[3], c[4], c[5]));
		at(16, () -> shot(name));
	}

	private static void scene(String name, double secs, Runnable go) {
		at(6, () -> {
			own();
			mc.options.hideGui = false;
			go.run();
			film(name, 1, 10);
		});
		at((int) (secs * 20) + 14, () -> {
			stop();
			told("after " + name);
			server(p -> p.server.tickRateManager().setTickRate(20));
		});
	}

	static void home() {
		prepare(OtherEarth.YES);
		at(60, () -> me("incursionmachines set"));
		at(40, () -> server(p -> foot = Vec3.atBottomCenterOf(IncursionState.get(p.server).machines.at[0])));
		at(4, () -> server(p -> p.teleportTo(p.serverLevel(), foot.x, foot.y, foot.z + 4, 180, 0)));
		look("h1_machine", 2.6, 1.7, 3.2, 0, 1, 0);
		scene("s9_link_home", 7.8, () -> me("incursionmachines start"));
		look("h2_running", 7, 2.5, 10, -1, 5, -3);
		at(4, () -> {
			own();
			mc.options.hideGui = false;
		});
		at(10, () -> shot("h3_timer"));
		scene("s10_doom_senses", 8.6, () -> me("incursionmachines sense"));
		at(30, () -> film("h4_doom_attacks", 1, 14));
		at(160, () -> {
			stop();
			told("Doom attacks");
		});
		look("h5_gate_and_doom", 9, 6, 12, 0, 1.5, -2);
		scene("s11_machines_fall", 8, () -> server(p -> call(p.server, "lost", p.server, IncursionState.get(p.server).machines, 0)));
		at(40, () -> {
			me("incursionmachines end");
		});
		at(20, () -> me("incursionmachines start"));
		at(200, () -> me("incursionmachines soon"));
		for (int i = 0; i < 59; i++) { // nobody is at home to guard that one
			at(10, () -> server(p -> IncursionState.get(p.server).machines.breaking[0] = 0));
		}
		at(1, () -> {
			own();
			mc.options.hideGui = false;
			film("s12_saved_home", 1, 10);
		});
		at(285, () -> {
			stop();
			told("saved");
			server(p -> {
				p.server.tickRateManager().setTickRate(20);
				System.out.println("[HARNESS] signals " + p.getInventory().countItem(com.projecthero.mod.incursion.machines.MachineItems.SIGNAL) + " visits " + IncursionState.get(p.server).visits + " phase " + IncursionState.get(p.server).phase);
			});
		});
		at(400, () -> server(p -> System.out.println("[HARNESS] later: visits " + IncursionState.get(p.server).visits + " phase " + IncursionState.get(p.server).phase + " visiting " + OtherEarth.visiting(p.server))));
		at(10, () -> mc.stop());
	}

	static void there() {
		prepare(OtherEarth.YES);
		at(60, () -> me("incursionmachines set"));
		at(20, () -> me("otherearth go"));
		at(200, () -> server(p -> {
			foot = Vec3.atBottomCenterOf(IncursionState.get(p.server).machines.at[1]);
			p.teleportTo(p.serverLevel(), foot.x, foot.y, foot.z + 4, 180, 0);
		}));
		at(60, () -> told("on the square"));
		look("t1_machine", 2.6, 1.7, 3.2, 0, 1, 0);
		scene("s9_link_there", 5.2, () -> me("incursionmachines start"));
		look("t2_running", 7, 2.5, 10, -1, 5, -3);
		scene("s10_witches_come", 6.2, () -> me("incursionmachines sense"));
		at(30, () -> film("t3_witches_attack", 1, 14));
		at(160, () -> {
			stop();
			told("witches attack");
		});
		look("t4_with_him", 9, 6, 12, 0, 1.5, -2);
		at(1, () -> server(p -> IncursionState.get(p.server).machines.breaking[0] = 0));
		scene("s10b_he_gets_up", 6.4, () -> server(p -> call(p.server, "rises", p.server, IncursionState.get(p.server), IncursionState.get(p.server).machines)));
		at(1, () -> server(p -> IncursionState.get(p.server).machines.breaking[0] = 0));
		at(40, () -> me("incursionmachines soon"));
		at(590, () -> {
			own();
			mc.options.hideGui = false;
			film("s12_saved_there", 1, 10);
		});
		at(285, () -> {
			stop();
			told("saved there");
		});
		at(10, () -> mc.stop());
	}
}
