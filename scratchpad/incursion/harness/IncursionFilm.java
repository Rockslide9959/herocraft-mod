package com.projecthero.mod.client;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.entity.HeliodorEntity;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS (not shipped, never in src): films The Incursion's opening. scratchpad/incursion/play.sh. Closes itself. */
public final class IncursionFilm implements ClientModInitializer {
	public static volatile Vec3 camPos, camLook, camRel;
	public static volatile double camY = 1.2;
	public static Minecraft mc;
	private static File out, rec;
	private static int recN, ticks, wait;
	private static long last;
	private static double sub = 1.5;
	private static boolean created;
	static boolean heal;
	static String what = "";
	private static BlockPos base;

	private record Step(int at, Runnable run) {
	}

	private static final List<Step> STEPS = new ArrayList<>();
	private static int cursor, clock, start = -1, held;
	private static Object scene;

	@Override
	public void onInitializeClient() {
		try {
			String[] l = Files.readString(Path.of("incfilm.flag")).trim().split("\\R");
			out = new File(l[0].trim());
			what = l[1].trim();
			out.mkdirs();
		} catch (Exception e) {
			return;
		}
		ClientTickEvents.END_CLIENT_TICK.register(IncursionFilm::tick);
		Thread wd = new Thread(() -> {
			try {
				Thread.sleep(what.equals("storydoom") ? 1_100_000L : (what.startsWith("story") || what.equals("hold") || what.startsWith("def") || what.equals("fights") || what.startsWith("god")) ? 3_000_000L : 900_000L);
			} catch (InterruptedException e) {
				return;
			}
			System.out.println("[HARNESS] watchdog");
			Runtime.getRuntime().halt(3);
		}, "incfilm-watchdog");
		wd.setDaemon(true);
		wd.start();
	}

	/** {@code then} ticks after the step before. */
	public static void at(int then, Runnable r) {
		cursor += then;
		STEPS.add(new Step(cursor, r));
	}

	static void server(Consumer<ServerPlayer> fn) {
		var s = mc.getSingleplayerServer();
		s.execute(() -> {
			try {
				fn.accept(s.getPlayerList().getPlayers().get(0));
			} catch (Throwable e) {
				System.out.println("[HARNESS] ERROR " + e);
				e.printStackTrace(System.out);
			}
		});
	}

	static void film(String name, double perTick, int rate) {
		server(p -> p.server.tickRateManager().setTickRate(rate));
		rec = new File(out, name);
		rec.mkdirs();
		recN = 0;
		sub = perTick;
		last = -1;
		System.out.println("[HARNESS] film " + name);
	}

	/** The same without a server of its own (the guest); null: enough. */
	static void record(String name) {
		rec = name == null ? null : new File(out, name);
		if (rec != null) {
			rec.mkdirs();
			recN = 0;
			sub = 1;
			last = -1;
		}
	}

	static void stop() {
		rec = null;
		server(p -> p.server.tickRateManager().setTickRate(20));
	}

	public static void shot(String name) {
		Screenshot.grab(out, name + ".png", mc.getMainRenderTarget(), m -> {
		});
	}

	public static void cmd(String c) {
		server(p -> p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack(), c));
	}

	/** From here: x to the right, z ahead (north) of the base. */
	private static void fixed(double x, double y, double z, double lx, double ly, double lz) {
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		Vec3 b = Vec3.atBottomCenterOf(base);
		camPos = b.add(x, y, -z);
		camLook = b.add(lx, ly, -lz);
	}

	public static void own() {
		camPos = camLook = null;
		mc.options.setCameraType(CameraType.FIRST_PERSON);
	}

	private static HeliodorEntity witch(ServerLevel l) {
		for (var e : l.getAllEntities()) {
			if (e instanceof HeliodorEntity h && !h.copy() && h.isAlive()) {
				return h;
			}
		}
		return null;
	}

	private static void plan() {
		switch (what) {
			case "story", "storygod", "storydoom", "storycastle" -> { StoryActs.plan(); return; }
			case "twice" -> { LatveriaActs.twice(); return; }
			case "throneview" -> { LatveriaActs.throneView(); return; }
			case "hold", "holdquick" -> { HoldActs.plan(); return; }
			case "duorings" -> { RingActs.duo(); return; }
			case "rings", "ringsquick" -> { RingActs.plan(); return; }
			case "skies" -> { SkyActs.plan(); return; }
			case "trip" -> { SkyActs.trip(); return; }
			case "beam" -> { BeamActs.plan(); return; }
			case "doomlook" -> { FightActs.doomLook(); return; }
			case "doomtwo" -> { FightActs.doom(); return; }
			case "fights" -> { FightActs.measure(); return; }
			case "god4" -> { FightActs.god("kryptonian", "thor", "sentry", "viltrumite"); return; }
			case "god3" -> { FightActs.god("kryptonian", "thor", "sentry"); return; }
			case "godlook" -> { com.projecthero.mod.client.incursion.GodLook.plan(); return; }
			case "fightfilm" -> { FightActs.pictures(); return; }
			case "defsolo" -> { FightActs.defence("kryptonian"); return; }
			case "defduo" -> { FightActs.defence("kryptonian", "thor"); return; }
			case "duogod" -> { DuoActs.god(); return; }
			case "duohost" -> { DuoActs.host(); return; }
			case "otscenes" -> { OtherActs.scenes(); return; }
			case "otmoves" -> { OtherActs.moves(); return; }
			case "otgear" -> { OtherActs.gear(); return; }
			case "spglow" -> { SuperiorActs.glow(); return; }
			case "spmoves" -> { SuperiorActs.moves(); return; }
			case "mclab" -> { MachineActs.lab(); return; }
			case "mchome" -> { MachineActs.home(); return; }
			case "mcthere" -> { MachineActs.there(); return; }
			default -> { }
		}
		if (what.startsWith("spfight")) {
			SuperiorActs.fight(what);
			return;
		}
		if (what.startsWith("bw")) {
			switch (what) {
				case "bwwar", "bwduel" -> BattleworldActs.wars();
				case "bwgod", "bwend" -> BattleworldActs.god();
				case "bwsave" -> BattleworldActs.save();
				default -> BattleworldActs.scenes();
			}
			return;
		}
		if (what.contains("acts")) {
			LatveriaActs.scenes();
			return;
		}
		if (what.contains("moves")) {
			LatveriaActs.fights();
			return;
		}
		if (what.contains("castle")) {
			LatveriaActs.castle();
			return;
		}
		if (what.contains("siege")) {
			LatveriaActs.siege();
			return;
		}
		if (what.contains("waves")) {
			LatveriaActs.waves();
			return;
		}
		if (what.startsWith("landfilm")) {
			LatveriaFilm.films();
			return;
		}
		if (what.equals("landspeed")) {
			LatveriaFilm.speed();
			return;
		}
		if (what.contains("land")) {
			LatveriaFilm.land();
			return;
		}
		at(20, () -> {
			cmd("gamerule doMobSpawning false");
			cmd("gamerule projectheroSpawnCallings false");
			cmd("gamerule doDaylightCycle false");
			cmd("gamerule doWeatherCycle false");
			cmd("time set 2500");
			cmd("kill @e[type=!player]");
			server(p -> {
				base = p.blockPosition();
				p.setGameMode(GameType.SURVIVAL);
				p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
				p.serverLevel().setBlock(base, IncursionItems.GATE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), 3);
				p.connection.teleport(base.getX() + 2.2, base.getY(), base.getZ() + 1.4, 105, 18);
			});
		});
		if (what.contains("scene") || what.contains("quick")) {
			at(50, () -> film("1_the_gate", what.contains("quick") ? .1 : 1.5, what.contains("quick") ? 20 : 9));
			at(16, () -> press());
			at(26, () -> press());
			at(960, IncursionFilm::stop);
		} else if (what.contains("short")) {
			at(30, () -> server(p -> p.setAttached(Incursion.SEEN, true)));
			at(10, () -> film("1_the_gate_short", .5, 14));
			at(6, () -> press());
			at(16, () -> press());
			at(560, IncursionFilm::stop);
		} else {
			at(30, () -> server(p -> Incursion.start(p.serverLevel(), base, Direction.NORTH)));
			at(20, () -> cmd("projecthero raid advancetimer incursion"));
		}
		if (what.contains("fight")) {
			at(50, () -> {
				cmd("time set 6000");
				heal = true;
				server(p -> {
					p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() - 1.5, 180, 4);
				});
				fixed(4.6, 2.3, -.2, -.3, 1.2, 5);
			});
			move("2_scarlet_bolts", HeliodorEntity.BOLTS, 60, false);
			move("3_borrowed_face", HeliodorEntity.FACE, 90, false);
			move("4_golden_dagger", HeliodorEntity.DAGGER, 60, false);
			move("5_broken_mind", HeliodorEntity.MIND, 90, true);
			move("6_hall_of_faces", HeliodorEntity.HALL, 90, false);
			at(10, () -> {
				server(p -> {
					HeliodorEntity h = witch(p.serverLevel());
					p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() - 1.5, 180, 0);
					if (h != null) {
						h.teleportTo(base.getX() + .5, base.getY(), base.getZ() - 5.5);
					}
				});
				fixed(2.6, 1.7, 3, .1, 1, 4.9);
			});
			at(6, () -> film("7_she_flees", 1.5, 12));
			at(4, () -> server(p -> {
				HeliodorEntity h = witch(p.serverLevel());
				if (h != null) {
					h.setHealth(1);
					h.invulnerableTime = 0;
					h.hurt(p.damageSources().playerAttack(p), 20);
				}
			}));
			at(80, IncursionFilm::stop);
		}
		if (what.contains("sky")) {
			at(10, () -> mc.options.hideGui = false);
			at(1, () -> server(p -> {
				IncursionState.get(p.server).witchBeaten = true;
				HeliodorEntity h = witch(p.serverLevel());
				if (h != null) {
					h.slipAway();
				}
				p.setHealth(p.getMaxHealth());
			}));
			for (int d = 1; d <= 4; d++) {
				int day = d;
				at(20, () -> {
					own();
					cmd("time set " + (day % 2 == 1 ? 3000 : 14500));
					server(p -> {
						IncursionState st = IncursionState.get(p.server);
						st.remaining = Math.max(400, st.total - (day - 1) * 24000 - (day == 4 ? 23000 : 200));
						p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + 6.5, 60, -26); // it hangs at yaw 60
					});
				});
				at(330, () -> shot("sky_day" + day));
			}
			at(10, () -> film("8_it_drifts_past", 1, 16));
			at(6, () -> cmd("projecthero raid end incursion"));
			at(250, IncursionFilm::stop);
			at(10, () -> {
				server(p -> p.getInventory().add(IncursionItems.SHARD.getDefaultInstance()));
				server(p -> p.getInventory().add(IncursionItems.GATE_ITEM.getDefaultInstance()));
			});
			at(10, () -> {
				server(p -> p.serverLevel().setBlock(base, IncursionItems.GATE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH), 3));
				fixed(1.7, 1.5, 1.9, 0, .55, 0);
			});
			at(20, () -> shot("machine"));
			at(2, () -> mc.setScreen(new InventoryScreen(mc.player)));
			at(10, () -> shot("inventory"));
		}
		at(20, () -> {
			System.out.println("[HARNESS] done");
			mc.stop();
		});
	}

	private static void press() {
		server(p -> Incursion.press(p, base, p.serverLevel().getBlockState(base)));
	}

	/** One of her moves; {@code eyes} = seen by the player themself. */
	private static void move(String name, int move, int len, boolean eyes) {
		at(30, () -> {
			mc.options.hideGui = false;
			if (eyes) {
				own();
			} else {
				mc.options.hideGui = true;
				if (move == HeliodorEntity.FACE || move == HeliodorEntity.HALL) {
					fixed(5, 4.6, -4.2, -.2, .7, 1.8);
				} else {
					fixed(3.9, 1.9, 3.1, 0, 1.15, 3.3);
				}
			}
			server(p -> {
				HeliodorEntity h = witch(p.serverLevel());
				p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() - 1.5, 180, 0);
				if (h != null) {
					h.setHealth(h.getMaxHealth());
					h.teleportTo(base.getX() + .5, base.getY(), base.getZ() - 7.5);
				} else {
					System.out.println("[HARNESS] ERROR no witch for " + name);
				}
			});
		});
		at(4, () -> film(name, 1.5, 12));
		at(3, () -> server(p -> {
			HeliodorEntity h = witch(p.serverLevel());
			if (h != null) {
				h.setTarget(p);
				h.begin(p.serverLevel(), move, p);
			}
		}));
		at(len, IncursionFilm::stop);
		if (move == HeliodorEntity.FACE || move == HeliodorEntity.HALL) {
			at(4, () -> server(p -> {
				HeliodorEntity h = witch(p.serverLevel());
				if (h != null) {
					h.hurt(p.damageSources().playerAttack(p), 10);
				}
			}));
			at(110, () -> {
			});
		}
	}

	/** Called as each frame's camera is set: what is on the screen now is the finished frame before it. */
	public static void frame(float partial) {
		SuperiorActs.view(partial);
		com.projecthero.mod.client.incursion.HoldBot.frame(partial);
		if (rec == null || mc == null) {
			return;
		}
		long k = (long) ((ticks + (double) partial) * sub);
		if (k == last) {
			return;
		}
		last = k;
		Screenshot.grab(rec, String.format("f%04d.png", recN++), mc.getMainRenderTarget(), m -> {
		});
	}

	private static void tick(Minecraft m) {
		mc = m;
		ticks++;
		if (what.equals("duoguest")) {
			DuoActs.guest(m);
			return;
		}
		if (!created) {
			if (m.screen instanceof TitleScreen && ++wait > 10) {
				created = true;
				GameRules rules = new GameRules();
				rules.getRule(com.projecthero.mod.calling.SpawnCallings.RULE).set(false, null);
				LevelSettings s = new LevelSettings("incfilm" + System.currentTimeMillis() % 100000, GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT);
				m.createWorldOpenFlows().createFreshLevel(s.levelName(), s, new WorldOptions(424242L, false, false),
						reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(what.matches(".*(land|acts|moves|waves|bwsave).*") ? WorldPresets.NORMAL : WorldPresets.FLAT).value().createWorldDimensions(), m.screen);
			}
			return;
		}
		if (m.player == null || m.level == null || m.getSingleplayerServer() == null) {
			return;
		}
		if (start < 0) {
			start = 0;
			m.options.pauseOnLostFocus = false;
			plan();
		}
		if (rec == null) {
			scene = null;
			held = 0;
		} else {
			Object now = com.projecthero.mod.client.cinematic.CinematicClient.mine();
			if (scene == null) {
				scene = now;
			}
			if (now != null && now == scene && !STEPS.isEmpty() && STEPS.get(0).at <= clock + 1 && held++ < 900) {
				return; // a slow computer: the filmed scene is played to its end first
			}
		}
		clock++;
		if (clock > 60) {
			m.gui.getChat().clearMessages(false);
		}
		if (heal && clock % 4 == 0) {
			server(p -> p.setHealth(p.getMaxHealth()));
		}
		while (!STEPS.isEmpty() && STEPS.get(0).at <= clock) {
			m.getToasts().clear();
			STEPS.remove(0).run.run();
		}
	}
}
