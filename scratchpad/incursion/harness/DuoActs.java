package com.projecthero.mod.client;

import static com.projecthero.mod.client.IncursionFilm.*;

import java.util.List;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.battleworld.BattleworldState;
import com.projecthero.mod.incursion.machines.MachineItems;
import com.projecthero.mod.incursion.machines.MachineState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS: two real players: "duohost" plays and opens its world to the network, "duoguest" joins it and only takes pictures. */
final class DuoActs {
	private static final int PORT = 25599;
	private static int wait, shots;
	private static boolean joined, was;
	private static int view;

	static void guest(Minecraft m) {
		wait++;
		if (m.level != null) {
			was = true;
			m.options.pauseOnLostFocus = false;
			if (m.player != null && m.player.isDeadOrDying()) {
				m.player.respawn();
			}
			if (what.equals("duoguest") && m.player != null) { // Shang-Chi's rings from far away (RingActs.duo)
				boolean far = Math.abs(m.player.getXRot() + 14) < .01f, near = Math.abs(m.player.getXRot() + 34) < .01f;
				if (view != (far ? 2 : near ? 1 : 0)) {
					view = far ? 2 : near ? 1 : 0;
					record(far ? "g_guest_far" : near ? "f_guest_near" : null);
				}
			}
			if (wait % 100 == 0) {
				shot(String.format("guest_%03d", shots++));
				System.out.println("[HARNESS] guest picture " + shots + " in " + m.level.dimension().location() + " " + BlockPos.containing(m.player.position()) + " " + m.gameMode.getPlayerMode());
			}
			return;
		}
		if (was) {
			System.out.println("[HARNESS] guest left: " + (m.screen == null ? "" : m.screen.getTitle().getString()));
			m.stop();
			return;
		}
		if (wait > 400 && wait % 200 == 0 && !(m.screen instanceof ConnectScreen)) { // the host may still be building its world
			TitleScreen t = new TitleScreen();
			ConnectScreen.startConnecting(t, m, new ServerAddress("127.0.0.1", PORT), new ServerData("duo", "127.0.0.1:" + PORT, ServerData.Type.OTHER), false, null);
		}
	}

	private static List<ServerPlayer> all(ServerPlayer p) {
		return p.server.getPlayerList().getPlayers();
	}

	private static void told(String what) {
		server(p -> {
			IncursionState st = IncursionState.get(p.server);
			MachineState m = st.machines;
			System.out.println("[HARNESS] " + what + ": phase " + st.phase + " closed " + BattleworldState.get(p.server).closed + " left " + m.left + " doom " + m.doom + " breaking " + m.breaking[0] + "/" + m.breaking[1] + " beaten " + m.beaten[0] + "/" + m.beaten[1]);
			for (ServerPlayer q : all(p)) {
				System.out.println("[HARNESS]    " + (q == p ? "host" : "guest") + " " + q.level().dimension().location() + " " + BlockPos.containing(q.position()) + " " + q.gameMode.getGameModeForPlayer() + " hp " + q.getHealth() + " scene " + Cinematics.scene(q) + " signals " + q.getInventory().countItem(MachineItems.SIGNAL));
			}
		});
		shot("host_" + what.replaceAll("[^a-z0-9]+", "_"));
	}

	private static void as(boolean host, String c) {
		server(p -> all(p).stream().filter(q -> q == p == host).forEach(q -> q.server.getCommands().performPrefixedCommand(q.createCommandSourceStack().withPermission(4), c)));
	}

	private static void fell(boolean host) {
		server(p -> all(p).stream().filter(q -> q == p == host).forEach(q -> {
			q.invulnerableTime = 0;
			q.removeAllEffects();
			q.hurt(q.damageSources().generic(), 4000);
		}));
	}

	/** Both before God Emperor Doom, and their lives. */
	static void god() {
		at(20, () -> {
			own();
			cmd("gamerule doMobSpawning false");
			cmd("gamerule projectheroSpawnCallings false");
			var s = mc.getSingleplayerServer();
			s.execute(() -> {
				s.setUsesAuthentication(false);
				System.out.println("[HARNESS] open to the network: " + s.publishServer(GameType.SURVIVAL, true, PORT));
			});
		});
		at(2700, () -> told("both here"));
		at(10, () -> server(p -> {
			IncursionState st = IncursionState.get(p.server);
			st.phase = IncursionState.Phase.COUNTDOWN;
			st.total = st.remaining = 4 * 24000;
			st.setDirty();
			all(p).forEach(q -> q.setGameMode(GameType.SURVIVAL));
		}));
		at(20, () -> as(true, "battleworld crash"));
		at(900, () -> told("in the camp"));
		at(20, () -> server(p -> all(p).forEach(q -> q.teleportTo(q.serverLevel(), com.projecthero.mod.incursion.battleworld.Lands.originX(BattleworldState.get(p.server).epoch) + (q == p ? .5 : 2.5), 122, 129.5, 180, 0))));
		at(200, () -> as(true, "battleworld sources"));
		at(60, () -> server(StoryActs::door));
		at(40, () -> server(StoryActs::door));
		at(1000, () -> told("before the god"));
		at(20, () -> fell(false));
		at(20, () -> told("the guest fell"));
		at(160, () -> told("the guest is back"));
		at(20, () -> fell(false));
		at(160, () -> told("back again"));
		at(20, () -> fell(false));
		at(200, () -> told("the guest is out"));
		at(20, () -> fell(true));
		at(20, () -> told("nobody stands"));
		at(160, () -> told("the host is back"));
		at(20, () -> fell(true));
		at(160, () -> told("the host is back again"));
		at(20, () -> fell(true));
		at(200, () -> told("lost"));
		at(20, () -> server(p -> com.projecthero.mod.incursion.battleworld.Battleworld.finish(p.server)));
		at(200, () -> told("home again"));
		at(100, () -> mc.stop());
	}

	static void host() {
		at(20, () -> {
			own();
			cmd("gamerule doMobSpawning false");
			cmd("gamerule projectheroSpawnCallings false");
			var s = mc.getSingleplayerServer();
			s.execute(() -> {
				s.setUsesAuthentication(false);
				System.out.println("[HARNESS] open to the network: " + s.publishServer(GameType.SURVIVAL, true, PORT));
			});
		});
		at(2700, () -> told("both here"));
		// ---- the first day
		at(10, () -> server(p -> {
			IncursionState st = IncursionState.get(p.server);
			st.phase = IncursionState.Phase.COUNTDOWN;
			st.total = st.remaining = 4 * 24000;
			st.answer = com.projecthero.mod.incursion.other.OtherEarth.NO;
			st.setDirty();
			all(p).forEach(q -> q.setGameMode(GameType.SURVIVAL));
		}));
		// ---- the machines, one player each
		at(20, () -> as(true, "incursionmachines set"));
		at(20, () -> as(false, "otherearth go"));
		at(200, () -> server(p -> all(p).forEach(q -> {
			BlockPos b = IncursionState.get(p.server).machines.at[q == p ? 0 : 1];
			q.teleportTo(q.serverLevel(), b.getX() + .5, b.getY(), b.getZ() + 4.5, 180, 0);
		})));
		at(40, () -> told("one at each machine"));
		at(10, () -> as(true, "incursionmachines start"));
		at(100, () -> told("the machines link"));
		at(200, () -> as(true, "incursionmachines sense"));
		at(120, () -> told("doom senses"));
		at(260, () -> told("the attack"));
		at(20, () -> server(p -> all(p).stream().filter(q -> q != p).forEach(q -> {
			q.invulnerableTime = 0;
			q.hurt(q.damageSources().generic(), 4000);
		})));
		at(60, () -> told("the guest has fallen"));
		at(300, () -> told("the guest is back"));
		at(200, () -> as(true, "incursionmachines soon"));
		at(800, () -> told("both earths are saved"));
		at(700, () -> told("after the win"));
		// ---- Battleworld for two
		at(100, () -> server(p -> {
			IncursionState st = IncursionState.get(p.server);
			st.rest = 0;
			st.phase = IncursionState.Phase.COUNTDOWN;
			st.total = st.remaining = 4 * 24000;
			st.setDirty();
		}));
		at(20, () -> as(true, "battleworld crash"));
		at(260, () -> told("the crash"));
		at(500, () -> told("in the camp"));
		at(20, () -> server(p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "battleworld war banners " + com.projecthero.mod.incursion.battleworld.Lands.NAMES[(BattleworldState.get(p.server).faction + 1) % 4])));
		at(20, () -> {
			as(true, "battleworld front");
			as(false, "battleworld front");
		});
		at(300, () -> told("in the war"));
		at(20, () -> server(p -> all(p).stream().filter(q -> q != p).forEach(ServerPlayer::kill)));
		at(160, () -> told("the guest died there"));
		at(20, () -> server(p -> com.projecthero.mod.incursion.battleworld.Battleworld.finish(p.server)));
		at(200, () -> told("home again"));
		at(100, () -> mc.stop());
	}
}
