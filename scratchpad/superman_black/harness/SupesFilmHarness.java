package com.projecthero.mod.client;

import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.lwjgl.glfw.GLFW;

import com.mojang.authlib.GameProfile;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.kryptonian.Kryptonian;
import com.projecthero.mod.kryptonian.SupermanSuit;
import com.projecthero.mod.kryptonian.data.KryptonianState;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;

/**
 * TEMP-HARNESS (not shipped), v0.18.11: both Superman suits side by side on wide and slim actors, then in first person.
 * scratchpad/superman_black/harness.js install, run/supesfilm.flag = the out dir, runClient (closes by itself), harness.js remove.
 */
public final class SupesFilmHarness implements ClientModInitializer {
	public static volatile Vec3 cam;
	public static volatile double camY = 1.0;
	public static volatile PlayerSkin skin;

	private static File out, rec;
	private static FileWriter times;
	private static int recN, waited, ticks, cursor = 100;
	private static String shot;
	private static boolean made, tips;
	private static final java.util.Map<Integer, List<Runnable>> AT = new java.util.HashMap<>();
	private static final List<Actor> ACTORS = new ArrayList<>();
	private static Vec3 base;

	/** Where the actors are in their scene: how far north, how high, and how they get there. */
	private static double far, high;
	private static boolean flying, sprinting, crouching;
	private static double speed, climb;

	@Override
	public void onInitializeClient() {
		Path flag = Path.of("supesfilm.flag");
		if (!Files.exists(flag)) {
			return;
		}
		try {
			out = new File(Files.readString(flag).trim());
		} catch (java.io.IOException e) {
			return;
		}
		out.mkdirs();
		ClientTickEvents.END_CLIENT_TICK.register(SupesFilmHarness::tick);
		WorldRenderEvents.END.register(ctx -> {
			if (Minecraft.getInstance().options.hideGui) {
				grab(ctx.tickCounter().getGameTimeDeltaPartialTick(false));
			}
		});
		HudRenderCallback.EVENT.register((g, delta) -> {
			if (tips) {
				var mc = Minecraft.getInstance();
				int y = 24;
				for (Item i : new Item[] { SupermanSuit.CHESTPLATE, SupermanSuit.BLACK_CHESTPLATE, SupermanSuit.LEGGINGS, SupermanSuit.BLACK_LEGGINGS }) {
					g.renderItem(new ItemStack(i), 8, y);
					g.renderTooltip(mc.font, new ItemStack(i), 26, y);
					y += 62;
				}
			}
			g.flush();
			grab(delta.getGameTimeDeltaPartialTick(false));
		});
		Thread wd = new Thread(() -> {
			try {
				Thread.sleep(300_000L);
			} catch (InterruptedException e) {
				return;
			}
			System.out.println("[HARNESS] watchdog");
			Runtime.getRuntime().halt(3);
		}, "supesfilm-watchdog");
		wd.setDaemon(true);
		wd.start();
	}

	private static void grab(float partial) {
		var target = Minecraft.getInstance().getMainRenderTarget();
		if (shot != null) {
			Screenshot.grab(out, shot + ".png", target, m -> { });
			shot = null;
		}
		if (rec != null) {
			try {
				times.write(String.format(java.util.Locale.ROOT, "%.4f%n", ticks + (double) partial));
			} catch (java.io.IOException e) {
				e.printStackTrace();
			}
			Screenshot.grab(rec, String.format("f%05d.png", recN++), target, m -> { });
		}
	}

	/** The middle of the actors, for the camera. */
	public static Vec3 look(float partial) {
		return ACTORS.isEmpty() ? Vec3.ZERO : new Vec3(base.x, 0, ACTORS.get(0).getPosition(partial).z).add(0, ACTORS.get(0).getPosition(partial).y + camY, 0);
	}

	private static final class Actor extends RemotePlayer {
		final double side;

		Actor(ClientLevel level, GameProfile profile, double side) {
			super(level, profile);
			this.side = side;
		}

		@Override
		public void tick() {
			setPos(base.x + side, base.y + high, base.z - far);
			setYRot(180f);
			setXRot(0f);
			setYHeadRot(180f);
			yBodyRot = 180f;
			setOnGround(!flying);
			setSprinting(sprinting);
			setShiftKeyDown(crouching);
			setPose(crouching ? net.minecraft.world.entity.Pose.CROUCHING : net.minecraft.world.entity.Pose.STANDING);
			KryptonianState s = new KryptonianState();
			s.hasPower = true;
			s.solar = 100f;
			s.flying = flying;
			setAttached(ModAttachments.KRYPTONIAN_STATE, s);
			super.tick();
			yBodyRot = 180f;
		}
	}

	private static void cast(Object[]... who) {
		var mc = Minecraft.getInstance();
		ACTORS.forEach(a -> mc.level.removeEntity(a.getId(), Entity.RemovalReason.DISCARDED));
		ACTORS.clear();
		far = high = speed = climb = 0;
		flying = sprinting = crouching = false;
		for (int i = 0; i < who.length; i++) {
			int look = (Boolean) who[i][0] ? 4 : 13; // 0-8 the slim default skins, 9-17 the wide ones
			UUID id = new UUID(0L, 0L);
			for (long n = 1; Math.floorMod(id.hashCode(), 18) != look; n++) {
				id = new UUID(7L + i, n);
			}
			Actor a = new Actor(mc.level, new GameProfile(id, "S" + i), (i - (who.length - 1) / 2.0) * 1.5);
			a.setId(900000 + cursorId++);
			a.setPos(base.x + a.side, base.y, base.z);
			a.setOldPosAndRot();
			a.setItemSlot(EquipmentSlot.CHEST, new ItemStack((Item) who[i][1]));
			a.setItemSlot(EquipmentSlot.LEGS, new ItemStack((Item) who[i][2]));
			mc.level.addEntity(a);
			ACTORS.add(a);
		}
	}

	private static int cursorId;

	private static void at(int t, Runnable r) {
		AT.computeIfAbsent(t, k -> new ArrayList<>()).add(r);
	}

	private static void then(int wait, Runnable r) {
		at(cursor, r);
		cursor += wait;
	}

	private static void picture(String name, Vec3 from, double y) {
		then(4, () -> {
			cam = from;
			camY = y;
		});
		then(3, () -> shot = name);
	}

	private static void server(Consumer<ServerPlayer> fn) {
		MinecraftServer srv = Minecraft.getInstance().getSingleplayerServer();
		srv.execute(() -> fn.accept(srv.getPlayerList().getPlayers().get(0)));
	}

	private static void rate(int r) {
		server(p -> p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack().withSuppressedOutput(), "tick rate " + r));
	}

	private static void plan() {
		Item rc = SupermanSuit.CHESTPLATE, rl = SupermanSuit.LEGGINGS, bc = SupermanSuit.BLACK_CHESTPLATE, bl = SupermanSuit.BLACK_LEGGINGS;
		Object[] red = { false, rc, rl }, black = { false, bc, bl }, redSlim = { true, rc, rl }, blackSlim = { true, bc, bl };
		Object[] mixA = { false, bc, rl }, mixB = { true, rc, bl };

		then(40, () -> cast(red, black, redSlim, blackSlim));
		picture("stand_front", new Vec3(0, 0.3, -5.2), 1.0);
		picture("stand_back", new Vec3(0, 0.4, 5.2), 1.0);
		picture("stand_quarter", new Vec3(-2.6, 0.9, -4.2), 1.0);
		then(40, () -> cast(red, black));
		picture("chest_close", new Vec3(0, 0.05, -2.3), 1.2);
		picture("cape_close", new Vec3(0, 0.05, 2.5), 1.2);
		then(20, () -> crouching = true);
		picture("crouch_back", new Vec3(1.6, 0.7, 3.2), 0.8);
		then(40, () -> cast(mixA, mixB));
		picture("mixed_back", new Vec3(1.6, 0.6, 3.2), 1.0);
		picture("mixed_front", new Vec3(-1.6, 0.6, -3.2), 1.0);

		// the film: stand, walk, run, take off, fly flat out, slow down, hover. From behind, then round to the side
		then(40, () -> {
			cast(red, black);
			rate(10);
			cam = new Vec3(1.1, 0.9, 3.9);
			camY = 1.0;
		});
		then(26, () -> {
			rec = new File(out, "film");
			rec.mkdirs();
			recN = 0;
			try {
				times = new FileWriter(new File(rec, "times.txt"));
			} catch (java.io.IOException e) {
				e.printStackTrace();
			}
		});
		then(36, () -> speed = 0.216);
		then(30, () -> {
			speed = 0.28;
			sprinting = true;
		});
		then(16, () -> {
			flying = true;
			sprinting = false;
			speed = 0.3;
			climb = 0.28;
		});
		then(50, () -> {
			climb = 0;
			speed = 0.95;
			sprinting = true;
		});
		at(cursor - 20, () -> shot = "fly_fast_back");
		then(26, () -> {
			speed = 0.45;
			sprinting = false;
		});
		at(cursor - 6, () -> shot = "fly_cruise_back");
		then(40, () -> speed = 0);
		then(5, () -> {
			rec = null;
			try {
				times.close();
			} catch (java.io.IOException e) {
				e.printStackTrace();
			}
			System.out.println("[HARNESS] film " + recN);
		});
		then(1, () -> rate(20));
		// four of them flying, seen from above and from the side
		then(40, () -> {
			cast(red, black, redSlim, blackSlim);
			high = 5;
			flying = sprinting = true;
			speed = 0.9;
		});
		picture("fly_above", new Vec3(0, 3.6, 3.8), 0.9);
		picture("fly_side", new Vec3(5.2, 1.4, 0.8), 0.9);

		// first person, wide and slim, both suits
		then(30, () -> {
			cast();
			cam = null;
			var mc = Minecraft.getInstance();
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.hideGui = false;
			server(p -> {
				p.setGameMode(GameType.SURVIVAL);
				Kryptonian.grant(p);
				Kryptonian.setSolar(p, 100f);
			});
		});
		for (boolean slim : new boolean[] { false, true }) {
			for (boolean dark : new boolean[] { false, true }) {
				then(25, () -> {
					UUID id = new UUID(0L, 0L);
					for (long n = 1; Math.floorMod(id.hashCode(), 18) != (slim ? 4 : 13); n++) {
						id = new UUID(3L, n);
					}
					skin = DefaultPlayerSkin.get(id);
					server(p -> {
						p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(dark ? bc : rc));
						p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(dark ? bl : rl));
					});
				});
				then(3, () -> shot = "first_person_" + (slim ? "slim_" : "wide_") + (dark ? "black" : "red"));
			}
		}
		then(5, () -> tips = true);
		then(3, () -> shot = "tooltips");
		at(cursor + 30, () -> {
			System.out.println("[HARNESS] done");
			new Thread(() -> {
				try {
					Thread.sleep(3000);
				} catch (InterruptedException e) {
					return;
				}
				Runtime.getRuntime().halt(0);
			}).start();
		});
	}

	private static void tick(Minecraft mc) {
		mc.options.pauseOnLostFocus = false;
		if (mc.level == null || mc.player == null) {
			if (!made && mc.getOverlay() == null && mc.screen instanceof TitleScreen && ++waited > 40) {
				made = true;
				mc.execute(SupesFilmHarness::world);
			}
			return;
		}
		int t = ++ticks;
		if (t == 20) {
			GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 960, 600);
			mc.options.framerateLimit().set(60);
			mc.options.renderDistance().set(6);
			mc.options.fov().set(50);
			mc.options.fovEffectScale().set(0.0);
			mc.options.bobView().set(false);
			mc.options.hideGui = true;
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
			server(p -> {
				p.serverLevel().setDayTime(4000L);
				p.setGameMode(GameType.SPECTATOR);
			});
		}
		if (t == 60) {
			mc.resizeDisplay();
			base = new Vec3(Math.floor(mc.player.getX()) + 0.5, mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, mc.player.blockPosition().getX(),
					mc.player.blockPosition().getZ()), Math.floor(mc.player.getZ()) + 0.5);
			plan();
		}
		if (base == null) {
			return;
		}
		far += speed;
		high += climb;
		if (cam != null && !ACTORS.isEmpty()) { // the unseen player keeps behind the camera, so the world is there
			Vec3 me = look(1f).add(cam.scale((cam.length() + 5) / cam.length()));
			mc.player.setPos(me.x, Math.max(me.y, base.y + 0.5), me.z);
			mc.player.setDeltaMovement(Vec3.ZERO);
		}
		List<Runnable> todo = AT.remove(t);
		if (todo != null) {
			todo.forEach(Runnable::run);
		}
	}

	private static void world() {
		Minecraft mc = Minecraft.getInstance();
		GameRules rules = new GameRules();
		rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
		rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
		rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
		LevelSettings settings = new LevelSettings("SUPESFILM_" + System.currentTimeMillis() % 100000, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules,
				WorldDataConfiguration.DEFAULT);
		mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(424242L, false, false),
				r -> r.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
	}
}
