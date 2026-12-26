package com.projecthero.mod.client;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.projecthero.mod.shangchi.ShangChi;

import org.lwjgl.glfw.GLFW;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS (not shipped, never in src): films Shang-Chi with real key presses. scratchpad/shangchi/play.sh "clip regex". Closes itself. */
public final class ShangFilmHarness implements ClientModInitializer {
	public static volatile Vec3 camRel, camPos, camLook;
	public static volatile double camY = 1.0;
	private static final int R = 0, G = 1, X = 2, Z = 3, V = 4, C = 5;
	private static final Map<Integer, List<Runnable>> AT = new HashMap<>();
	private static final List<LivingEntity> DUMMIES = new ArrayList<>();
	private static boolean created;
	private static int wait, ticks, cursor, recFrom, recN, night;
	private static BlockPos base;
	private static File out, rec;
	private static String only;
	private static Minecraft mc;
	private static Runnable every;
	private static final int SUB = 3;
	private static long recK;

	@Override
	public void onInitializeClient() {
		try {
			String[] l = Files.readString(Path.of("shfilm.flag")).trim().split("\\R");
			out = new File(l[0].trim());
			only = l.length > 1 && !l[1].isBlank() ? l[1].trim() : ".*";
		} catch (Exception e) {
			return;
		}
		out.mkdirs();
		ClientTickEvents.END_CLIENT_TICK.register(ShangFilmHarness::tick);
		Thread wd = new Thread(() -> {
			try {
				Thread.sleep(420_000L);
			} catch (InterruptedException e) {
				return;
			}
			System.out.println("[HARNESS] watchdog");
			Runtime.getRuntime().halt(3);
		}, "shfilm-watchdog");
		wd.setDaemon(true);
		wd.start();
	}

	private static void server(Consumer<ServerPlayer> fn) {
		MinecraftServer s = mc.getSingleplayerServer();
		if (s != null) {
			s.execute(() -> {
				if (!s.getPlayerList().getPlayers().isEmpty()) {
					try {
						fn.accept(s.getPlayerList().getPlayers().get(0));
					} catch (Throwable e) {
						System.out.println("[HARNESS] error: " + e);
						e.printStackTrace(System.out);
					}
				}
			});
		}
	}

	private static void at(int t, Runnable r) {
		AT.computeIfAbsent(t, k -> new ArrayList<>()).add(r);
	}

	private static void set(ServerPlayer p, int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
		for (BlockPos q : BlockPos.betweenClosed(base.offset(x0, y0, z0), base.offset(x1, y1, z1))) {
			p.serverLevel().setBlock(q, b.defaultBlockState(), 2 | 16);
		}
	}

	/** x to his right, z ahead of him (he looks north). */
	private static void mobs(double... xz) {
		server(p -> {
			for (int i = 0; i + 1 < xz.length; i += 2) {
				Mob m = EntityType.ZOMBIE.create(p.serverLevel());
				m.moveTo(base.getX() + 0.5 + xz[i], base.getY(), base.getZ() + 0.5 - xz[i + 1], 0f, 0f);
				m.setPersistenceRequired();
				m.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0001);
				m.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
				m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(140);
				m.setHealth(140f);
				m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
				m.setSilent(true);
				p.serverLevel().addFreshEntity(m);
				DUMMIES.add(m);
			}
		});
	}

	private static void field(float pitch) {
		server(p -> {
			DUMMIES.forEach(net.minecraft.world.entity.Entity::discard);
			DUMMIES.clear();
			com.projecthero.mod.shangchi.rings.Rings.reset(p);
			ShangChi.clearCooldowns(p);
			p.serverLevel().setDayTime(night == 1 ? 18000L : 6000L);
			set(p, -14, 0, -64, 14, 24, 8, Blocks.AIR);
			set(p, -14, -3, -64, 14, -2, 8, Blocks.DIRT); set(p, -14, -1, -64, 14, -1, 8, Blocks.GRASS_BLOCK);
			p.setHealth(p.getMaxHealth());
			p.getFoodData().setFoodLevel(20);
			p.setDeltaMovement(Vec3.ZERO);
			p.connection.teleport(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 180f, pitch);
		});
	}

	private static void blocks(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
		server(p -> set(p, x0, y0, -z1, x1, y1, -z0, b));
	}

	private static KeyMapping key(int i) {
		return ModKeyBindings.ABILITY_SLOTS[i];
	}

	private static void up() {
		for (KeyMapping k : ModKeyBindings.ABILITY_SLOTS) {
			k.setDown(false);
		}
		for (KeyMapping k : new KeyMapping[] { mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight, mc.options.keyJump, mc.options.keyShift, mc.options.keySprint }) {
			k.setDown(false);
		}
	}

	private static Vec3 rel(double x, double y, double z) {
		return new Vec3(base.getX() + 0.5 + x, base.getY() + y, base.getZ() + 0.5 - z);
	}

	private static void eyes() {
		mc.options.setCameraType(CameraType.FIRST_PERSON);
		mc.options.hideGui = false;
		camPos = camLook = camRel = null;
	}

	/** A camera that stands still: x right, y up, z ahead. */
	private static void fixed(double x, double y, double z, double lx, double ly, double lz) {
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		mc.options.hideGui = true;
		camPos = rel(x, y, z);
		camLook = rel(lx, ly, lz);
	}

	/** A camera that goes with him. */
	private static void with(double x, double y, double z, double lookY) {
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		mc.options.hideGui = true;
		camPos = camLook = null;
		camRel = new Vec3(x, y, -z);
		camY = lookY;
	}

	private static Object[] press(int k, boolean shift, int from, int to) {
		return new Object[] { from, (Runnable) () -> {
			mc.options.keyShift.setDown(shift);
			key(k).setDown(true);
		}, to, (Runnable) () -> {
			key(k).setDown(false);
			if (shift) {
				mc.options.keyShift.setDown(false);
			}
		} };
	}

	private static Object[] all(Object[]... a) {
		List<Object> l = new ArrayList<>();
		for (Object[] o : a) {
			l.addAll(List.of(o));
		}
		return l.toArray();
	}

	private static Object[] when(int t, Runnable r) {
		return new Object[] { t, r };
	}

	private static Object[] hold(KeyMapping k, int from, int to) {
		return new Object[] { from, (Runnable) () -> k.setDown(true), to, (Runnable) () -> k.setDown(false) };
	}

	private static Object[] turn(int from, int to, float yaw, float pitch) {
		List<Object> l = new ArrayList<>();
		for (int t = from; t <= to; t++) {
			final int left = to - t + 1;
			l.add(t);
			l.add((Runnable) () -> {
				mc.player.setYRot(mc.player.getYRot() + net.minecraft.util.Mth.wrapDegrees(yaw - mc.player.getYRot()) / left);
				mc.player.setXRot(mc.player.getXRot() + (pitch - mc.player.getXRot()) / left);
			});
		}
		return l.toArray();
	}

	private static Object[] srv(int t, Consumer<ServerPlayer> fn) {
		return new Object[] { t, (Runnable) () -> server(fn) };
	}

	private static String pre = "";

	private static void clip(String what, int len, Runnable stage, Object[]... steps) {
		final String name = pre + what;
		final int ink = pre.startsWith("blue") ? 1 : pre.startsWith("purple") ? 7 : pre.startsWith("green") ? 4 : pre.startsWith("white") ? 10 : 0;
		if (!name.matches(only)) {
			return;
		}
		int s = cursor;
		at(s, () -> {
			up();
			mc.setScreen(null);
			every = null;
			night = name.contains("night_") || name.endsWith("_night") ? 1 : 0;
			server(p -> com.projecthero.mod.shangchi.RingColour.pick(p, com.projecthero.mod.shangchi.RingColour.COLOURS[ink]));
			stage.run();
		});
		at(s + 24, () -> {
			rec = new File(out, name);
			rec.mkdirs();
			recFrom = s + 24;
			recN = 0;
			recK = -1;
			server(p -> p.getInventory().clearContent());
		System.out.println("[HARNESS] clip " + name);
		});
		Object[] a = all(steps);
		for (int i = 0; i + 1 < a.length; i += 2) {
			at(s + 26 + (Integer) a[i], (Runnable) a[i + 1]);
		}
		at(s + 26 + len, () -> {
			rec = null;
			every = null;
			up();
		});
		cursor = s + 28 + len;
	}

	/** The same clip from outside and through his eyes. */
	private static void both(String name, int len, float pitch, Runnable stage, Runnable cam, Object[]... steps) {
		clip(name, len, () -> {
			field(pitch);
			stage.run();
			cam.run();
		}, steps);
		clip(name + "_fp", len, () -> {
			field(pitch);
			stage.run();
			eyes();
		}, steps);
	}

	private static void plan() {
		at(0, () -> server(p -> System.out.println("[HARNESS] grant=" + ShangChi.grant(p))));
		cursor = 60;
		for (String s : new String[] { "", "blue_", "purple_", "green_", "white_", "night_", "blue_night_", "purple_night_", "green_night_" }) {
			pre = s;
			clips();
		}
		at(cursor + 4, () -> {
			System.out.println("[HARNESS] done");
			Runtime.getRuntime().halt(0);
		});
	}

	private static com.projecthero.mod.client.shangchi.RingColourScreen menu() {
		return (com.projecthero.mod.client.shangchi.RingColourScreen) mc.screen;
	}

	private static void clips() {
		clip("menu", 90, () -> { field(0f); eyes(); }, when(1, () -> ModKeyBindings.MAX_STEEL_TRANSFORM.setDown(true)), when(3, () -> ModKeyBindings.MAX_STEEL_TRANSFORM.setDown(false)), when(4, () -> { if (mc.screen == null) { System.out.println("[HARNESS] N did not open it"); mc.setScreen(new com.projecthero.mod.client.shangchi.RingColourScreen()); } }),
				when(20, () -> menu().pick(com.projecthero.mod.shangchi.RingColour.BLUE)), when(36, () -> menu().pick(0x35E04A)), when(50, () -> menu().pick(0xFF5CC8)), when(62, () -> menu().pick(0xF2F6FF)), when(74, () -> menu().pick(0x9A46FF)));
		Runnable none = () -> {
		};
		KeyMapping w = mc.options.keyUp, jump = mc.options.keyJump, sneak = mc.options.keyShift, run = mc.options.keySprint;
		// ---- step 1: the rings on his arms, leaving, coming back
		clip("arms_close", 40, () -> { field(0f); fixed(1.5, 1.3, 1.6, 0.1, 0.95, 0); });
		clip("arms_close_back", 30, () -> { field(0f); fixed(-1.7, 1.5, -1.5, 0, 1.0, 0); });
		clip("ring_leaves_slow", 40, () -> { field(2f); mobs(0, 9); fixed(1.35, 1.5, 1.5, 0.25, 1.2, 0.35); }, press(R, false, 4, 16));
		clip("ring_home_slow", 44, () -> { field(2f); mobs(0, 6); fixed(1.35, 1.5, 1.5, 0.25, 1.2, 0.35); }, press(G, false, 0, 2));
		clip("walk", 60, () -> { field(0f); with(3, 0.6, 1.5, 1); }, hold(w, 2, 58));
		both("shots", 70, 2f, () -> mobs(0, 9), () -> fixed(2.7, 1.8, -0.9, 0.1, 1.2, 1.5), press(R, false, 4, 40));
		both("shots_night", 70, 2f, () -> mobs(0, 9), () -> fixed(2.7, 1.8, -0.9, 0.1, 1.2, 1.5), press(R, false, 4, 40));
		both("throw", 74, 2f, () -> mobs(0, 7, 2, 10, -2, 10), () -> fixed(2.9, 2.5, -2.2, 0, 1.1, 2.4), press(G, false, 4, 6));
		clip("throw_face", 74, () -> { field(2f); mobs(0, 9); fixed(1.6, 1.5, 6.4, 0, 1.2, 0); }, press(G, false, 4, 6));
		// ---- step 2: the moves
		Object[] taps = all(press(R, false, 4, 6), press(R, false, 13, 15), press(R, false, 22, 24), press(R, false, 31, 33));
		both("combo_fist", 84, 6f, () -> mobs(0, 2.3), () -> fixed(4.2, 1.7, 0.4, 0, 1.1, 1.2), taps);
		both("combo_wind", 90, 6f, () -> mobs(0, 2.3), () -> fixed(4.2, 1.7, 0.4, 0, 1.1, 1.2), srv(-20, p -> style(p, true)), taps, srv(88, p -> style(p, false)));
		clip("combo_fist_front", 70, () -> { field(6f); fixed(1.4, 1.6, 4.2, 0, 1.0, 0); }, taps);
		clip("combo_wind_front", 80, () -> { field(6f); fixed(1.4, 1.6, 4.2, 0, 1.0, 0); }, srv(-20, p -> style(p, true)), taps, srv(78, p -> style(p, false)));
		both("whip", 60, 4f, () -> mobs(0, 4, 3, 4, -3, 4), () -> fixed(4.6, 3.6, -3.6, 0, 1.0, 2.6), press(R, true, 4, 6));
		both("grab", 80, 2f, () -> mobs(0, 11), () -> fixed(6, 2.2, 1, 0, 1.2, 4), press(G, true, 4, 6));
		both("palm", 100, 2f, () -> mobs(0, 5, 2, 6, -2, 6), () -> fixed(5.2, 2.2, -1.2, 0, 1.1, 2.6), press(Z, false, 4, 50));
		both("dragon", 110, 0f, () -> mobs(0, 10, 2, 14, -2, 14), () -> fixed(9, 4, -4, 0, 2.4, 6), press(Z, true, 4, 6));
		both("dash", 60, 0f, () -> mobs(0, 7), () -> fixed(7, 2, 3, 0, 1.2, 3), press(X, false, 4, 6));
		both("steps", 100, 4f, () -> mobs(0, 22), () -> with(5, 1.0, -1.0, 1), press(X, true, 4, 6), hold(w, 8, 90));
		both("counter", 60, 4f, () -> mobs(0, 1.6), () -> fixed(4.2, 1.7, 0.4, 0, 1.1, 0.6), press(C, false, 4, 6), srv(8, p -> DUMMIES.forEach(m -> p.hurt(p.damageSources().mobAttack(m), 4f))));
		both("shield", 90, 2f, () -> mobs(0, 12), () -> fixed(3.1, 1.8, -0.7, 0, 1.2, 1.1), press(C, true, 4, 62), srv(20, ShangFilmHarness::arrows), srv(30, ShangFilmHarness::arrows), srv(40, ShangFilmHarness::arrows));
		// ---- step 3: swing, hook, stilts, wheel
		Runnable beams = () -> { blocks(-3, 14, 9, 3, 15, 10, Blocks.OAK_LOG); blocks(-3, 14, 26, 3, 15, 27, Blocks.OAK_LOG); };
		both("swing", 120, -40f, beams, () -> fixed(20, 7, 13, 0, 7, 13), hold(w, 0, 118), press(X, false, 4, 34), turn(40, 48, 180f, -40f), press(X, false, 50, 84), turn(84, 90, 180f, 0f));
		clip("swing_with", 120, () -> { field(-40f); beams.run(); with(3.4, 0.8, -2.2, 1); }, hold(w, 0, 118), press(X, false, 4, 34), turn(40, 48, 180f, -40f), press(X, false, 50, 84), turn(84, 90, 180f, 0f));
		// the awkward places: a low tunnel, between trees, out of water
		Object[] two = all(hold(w, 0, 118), press(X, false, 4, 30), press(X, false, 46, 76), press(X, false, 92, 114));
		both("swing_low", 120, -30f, () -> { blocks(-4, 5, 0, 4, 6, 60, Blocks.STONE); blocks(-4, 0, 0, -4, 5, 60, Blocks.STONE); }, () -> with(5, 0.4, 2.2, -1), two);
		both("swing_tree", 120, -36f, () -> { for (int z = 7, x = 1; z < 60; z += 8, x = -x) { blocks(x * 2, 0, z, x * 2, 9, z, Blocks.OAK_LOG); blocks(x * 2 - 2, 8, z - 2, x * 2 + 2, 10, z + 2, Blocks.OAK_LEAVES); } }, () -> with(5, 1.2, -2.5, 1), two);
		both("swing_water", 120, -40f, () -> { blocks(-8, -3, -3, 8, -1, 40, Blocks.WATER); beams.run(); }, () -> with(5, 1.2, -2.5, 1), two);
		Runnable tower = () -> blocks(-3, 0, 18, 3, 14, 22, Blocks.STONE_BRICKS);
		both("grapple", 80, -32f, tower, () -> fixed(12, 9, 8, 0, 9, 13), press(X, false, 4, 50));
		for (int k = 0; k < 4; k++) { // let go early, from the side, further off
			final int q = k;
			clip("ledge" + k, 80, () -> { field(-32f); blocks(-3, 0, 14 + 2 * q, 3, 10 + q, 24, Blocks.STONE_BRICKS); fixed(12, 9, 8 + q, 0, 9, 13 + 2 * q); }, turn(-4, 0, 180f + 6 * q, -26f - 3 * q), press(X, false, 4, 14 + 4 * q), srv(78, p -> System.out.println("[HARNESS] ledge" + q + " feet " + (p.getY() - base.getY()) + " top " + (11 + q))));
		}
		Runnable bumps = () -> { blocks(-5, 0, 7, 5, 1, 9, Blocks.STONE_BRICKS); blocks(-5, 0, 13, 5, 3, 15, Blocks.OAK_PLANKS); };
		both("stilts", 190, 10f, () -> { bumps.run(); mobs(0, 11); }, () -> fixed(9, 4.6, 5, 0, 2.8, 6), pick(0, 0), hold(w, 40, 118), press(R, false, 124, 126), hold(jump, 140, 160), hold(sneak, 162, 186));
		clip("stilts_with", 120, () -> { field(10f); bumps.run(); with(3.6, 0.2, 2, -0.8); }, pick(0, 0), hold(w, 40, 118));
		both("wheel_hook", 70, 3f, () -> mobs(0, 14), () -> fixed(7, 2.4, 5, 0, 1.2, 6), pick(1, 0));
		both("platform", 120, 6f, none, () -> with(3.2, 1.2, 2, 0.7), pick(2, 0), hold(jump, 24, 44), hold(w, 40, 112));
		both("cage", 100, 4f, () -> mobs(0, 7), () -> fixed(3.4, 2.2, 4.4, 0, 1.2, 6.8), pick(3, 0));
		both("giant", 100, 4f, () -> mobs(0, 7, 0.6, 11, -0.6, 15), () -> fixed(5, 2.8, -0.5, 0, 1.3, 5), pick(4, 0));
		both("saw", 90, 4f, () -> mobs(0, 6), () -> fixed(5, 2.4, 0.4, 0, 1.2, 3.2), pick(5, 0));
		both("gauntlets", 90, 6f, () -> mobs(0, 2.3), () -> fixed(3.4, 1.7, 1.2, 0, 1.1, 0.6), pick(6, 0), press(R, false, 34, 36), press(R, false, 44, 46), press(R, false, 54, 56), press(R, false, 63, 65));
		both("bridge", 130, 12f, () -> blocks(-14, -6, 3, 14, -1, 14, Blocks.AIR), () -> fixed(6.5, 3, 0, 0, 0.6, 5.5), pick(7, 0), hold(w, 40, 128));
		both("ladder", 120, -30f, () -> blocks(-3, 0, 4, 3, 9, 6, Blocks.STONE_BRICKS), () -> with(3.4, 0.6, 3, 1), pick(7, 0), hold(w, 36, 118));
		both("launcher", 110, -28f, none, () -> with(4.5, 0.4, 3, 1.2), pick(8, 0), hold(w, 40, 60), hold(jump, 42, 56));
		clip("wheel_open", 30, () -> { field(0f); eyes(); }, when(2, () -> { com.projecthero.mod.client.shangchi.RingWheelScreen.forceHover = 0; mc.setScreen(new com.projecthero.mod.client.shangchi.RingWheelScreen()); }),
				when(16, () -> com.projecthero.mod.client.shangchi.RingWheelScreen.forceHover = 7), when(28, () -> { com.projecthero.mod.client.shangchi.RingWheelScreen.forceHover = -1; mc.setScreen(null); }));
		// ---- step 4: the temple
		Runnable raise = () -> server(p -> {
			if (MASTER[0] != null) {
				MASTER[0].discard();
			}
			new com.projecthero.mod.shangchi.temple.RingTemplePiece(base.offset(0, -1, -50), net.minecraft.world.level.block.Rotation.CLOCKWISE_180).buildAll(p.serverLevel());
			MASTER[0] = p.serverLevel().getEntitiesOfClass(com.projecthero.mod.shangchi.temple.TempleMaster.class, new net.minecraft.world.phys.AABB(base).inflate(90)).get(0);
			p.connection.teleport(base.getX() + 0.5, base.getY(), base.getZ() - 40.5, 180f, 0);
		});
		clip("temple_gate", 6, () -> { field(0); raise.run(); fixed(9, 5, 14, 0, 4, 32); });
		clip("temple_over", 6, () -> { field(0); raise.run(); fixed(-17, 17, 24, 2, 0, 50); });
		clip("temple_court", 6, () -> { field(0); raise.run(); fixed(-11, 6, 34, 1, 3, 58); });
		clip("temple_hall", 60, () -> { mc.options.renderDistance().set(7); field(0); raise.run(); server(p -> p.connection.teleport(base.getX() + 0.5, base.getY() + 1, base.getZ() - 59, 180f, 0)); fixed(0, 3.2, 58, 0, 2.6, 66); });
		clip("temple_front", 40, () -> { field(0); raise.run(); server(p -> p.connection.teleport(base.getX() + 0.5, base.getY(), base.getZ() - 45, 180f, 0)); fixed(9, 5, 37, 0, 5, 58); });
		clip("temple_master", 40, () -> { field(0); raise.run(); fixed(1.6, 1.7, 44.2, 0, 1.2, 47); });
		clip("temple_talk_fp", 60, () -> { field(0); raise.run(); server(p -> p.connection.teleport(base.getX() + 0.5, base.getY(), base.getZ() - 44.2, 180f, 2)); eyes(); }, srv(6, p -> MASTER[0].talk(p)), srv(30, p -> MASTER[0].talk(p)));
		Object[] battle = all(srv(2, p -> { armed(p); MASTER[0].enter(p); }), when(3, () -> every = ShangFilmHarness::fight), srv(170, p -> { p.setHealth(p.getMaxHealth()); MASTER[0].setHealth(131); }), srv(290, p -> p.setHealth(p.getMaxHealth())),
				srv(400, p -> { p.setHealth(p.getMaxHealth()); MASTER[0].setHealth(3); }));
		clip("temple_fight", 460, () -> { field(0); raise.run(); with(4.2, 1.3, 1.2, 1); }, battle);
		clip("temple_fight_fp", 460, () -> { field(0); raise.run(); eyes(); }, battle);
		clip("wild_temple", 30, () -> { eyes(); mc.options.renderDistance().set(7); mc.options.hideGui = true; busy = true; server(p -> { try {
			var set = p.serverLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE, com.projecthero.mod.ProjectHeroMod.id("ten_rings_temple")));
			long t0 = System.currentTimeMillis();
			var found = p.serverLevel().getChunkSource().getGenerator().findNearestMapStructure(p.serverLevel(), net.minecraft.core.HolderSet.direct(set), near(p), 60, false);
			System.out.println("[HARNESS] temple at " + (found == null ? null : found.getFirst()) + " after " + (System.currentTimeMillis() - t0) + " ms");
			if (found == null) { return; }
			BlockPos f = found.getFirst();
			for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) p.serverLevel().getChunk((f.getX() >> 4) + x, (f.getZ() >> 4) + z);
			var m = p.serverLevel().getEntitiesOfClass(com.projecthero.mod.shangchi.temple.TempleMaster.class, new net.minecraft.world.phys.AABB(f).inflate(40, 300, 40));
			System.out.println("[HARNESS] masters " + m.size() + (m.isEmpty() ? "" : " " + m.get(0).position()));
			p.setGameMode(GameType.SPECTATOR);
			if (!m.isEmpty()) { base = m.get(0).blockPosition(); }
			WILD[0] = true;
			p.teleportTo(base.getX() + 0.5, base.getY() + 12, base.getZ() + 0.5);
			mc.execute(() -> wildCam(0));
		} finally { new Thread(() -> { try { Thread.sleep(25000); } catch (InterruptedException e) { } busy = false; }).start(); } }); }, all(when(0, () -> wildCam(0)), when(10, () -> wildCam(1)), when(20, () -> wildCam(2))));
	}

	private static Object[] pick(int what, int t) {
		return srv(t + 2, p -> System.out.println("[HARNESS] pick " + what + " " + com.projecthero.mod.shangchi.RingConstructs.pick(p, what)));
	}

	private static void style(ServerPlayer p, boolean wind) {
		if (ShangChi.wind(p) != wind) {
			for (boolean d : new boolean[] { true, false }) {
				com.projecthero.mod.hero.AbilityRouter.handleInput(p, 5, d);
			}
		}
	}

	private static void arrows(ServerPlayer p) {
		for (int i = -1; i <= 1; i++) {
			var a = EntityType.ARROW.create(p.serverLevel());
			a.setOwner(DUMMIES.isEmpty() ? null : DUMMIES.get(0));
			a.moveTo(base.getX() + 0.5 + i * 0.3, base.getY() + 1.4, base.getZ() - 9.5, 0f, 0f);
			a.setDeltaMovement(0, 0.1, 1.3);
			p.serverLevel().addFreshEntity(a);
		}
	}

	private static final com.projecthero.mod.shangchi.temple.TempleMaster[] MASTER = new com.projecthero.mod.shangchi.temple.TempleMaster[1];
	private static volatile boolean busy;
	private static final boolean[] WILD = new boolean[1];

	private static BlockPos near(ServerPlayer p) {
		var b = p.serverLevel().findClosestBiome3d(h -> h.is(net.minecraft.world.level.biome.Biomes.BAMBOO_JUNGLE), p.blockPosition(), 12000, 64, 64);
		System.out.println("[HARNESS] bamboo at " + (b == null ? null : b.getFirst()));
		return b == null ? p.blockPosition() : b.getFirst();
	}

	private static void wildCam(int k) {
		double a = Math.PI * 2 * k / 3 + 0.5;
		Vec3 from = new Vec3(base.getX() + Math.sin(a) * 30, base.getY() + 20, base.getZ() + Math.cos(a) * 30);
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		camPos = from;
		camLook = Vec3.atCenterOf(base);
	}

	private static void armed(ServerPlayer p) {
		p.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
	}

	/** Goes up to the master and hits him, like somebody would. */
	private static void fight() {
		com.projecthero.mod.shangchi.temple.TempleMaster m = mc.level.getEntitiesOfClass(com.projecthero.mod.shangchi.temple.TempleMaster.class, mc.player.getBoundingBox().inflate(40)).stream().findFirst().orElse(null);
		if (m == null || m.mode() != 1) {
			mc.options.keyUp.setDown(false);
			return;
		}
		Vec3 d = m.getEyePosition().subtract(mc.player.getEyePosition());
		mc.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
		mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y - 0.4, Math.hypot(d.x, d.z))));
		mc.options.keyUp.setDown(mc.player.distanceTo(m) > 2.7);
		if (mc.player.distanceTo(m) < 3 && mc.player.getAttackStrengthScale(0) >= 1) {
			mc.gameMode.attack(mc.player, m);
			mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		}
	}

	private static void tick(Minecraft client) {
		mc = client;
		mc.options.pauseOnLostFocus = false;
		if (mc.level == null || mc.player == null) {
			if (!created && mc.getOverlay() == null && mc.screen instanceof TitleScreen && ++wait > 20) {
				created = true;
				mc.execute(ShangFilmHarness::world);
			}
			return;
		}
		if (busy) {
			return; // the server is looking for something
		}
		int t = ++ticks;
		if (t == 10) {
			GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 854, 480);
		}
		if (t == 20) {
			mc.options.fov().set(70);
			mc.options.fovEffectScale().set(0.0);
			mc.options.damageTiltStrength().set(0.0);
			mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
			mc.options.guiScale().set(2);
			mc.options.gamma().set(0.5);
			mc.resizeDisplay();
			server(p -> {
				p.serverLevel().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, p.server);
				p.serverLevel().getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, p.server);
				p.server.setDifficulty(Difficulty.NORMAL, true);
				p.server.tickRateManager().setTickRate(8);
				p.setGameMode(GameType.SURVIVAL);
				p.getInventory().clearContent();
				base = p.blockPosition();
			});
		}
		if (t < 60 || base == null) {
			return;
		}
		int s = t - 60;
		if (s == 0) {
			plan();
		}
		if (s % 10 == 0) {
			mc.gui.getChat().clearMessages(false);
			mc.getToasts().clear();
		}
		List<Runnable> todo = AT.remove(s);
		if (todo != null) {
			todo.forEach(Runnable::run);
		}
		if (every != null) {
			every.run();
		}
	}

	/** From the camera, before a frame is drawn: three pictures a tick, the game itself running slower meanwhile (60 a second when played back). */
	public static void frame(float partial) {
		if (rec == null || !com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) {
			return;
		}
		long k = (long) ((ticks + (double) partial) * SUB);
		if (recK < 0) {
			recK = k - 1;
		}
		for (; recK < k; recK++) {
			Screenshot.grab(rec, String.format("f%04d.png", recN++), mc.getMainRenderTarget(), m -> {
			});
		}
	}

	private static void world() {
		GameRules rules = new GameRules();
		rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
		LevelSettings settings = new LevelSettings("SHFILM_" + System.currentTimeMillis() % 100000, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules,
				WorldDataConfiguration.DEFAULT);
		mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(424242L, only.startsWith("wild"), false),
				reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(only.startsWith("wild") ? WorldPresets.NORMAL : WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
	}
}
