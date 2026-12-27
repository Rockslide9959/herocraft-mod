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
		if (Boolean.getBoolean("shfilm.shipped")) { // beside the shipped jar: no camera mixin, his own eyes only (prod.sh)
			net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.START.register(c -> frame(c.tickCounter().getGameTimeDeltaPartialTick(true)));
		}
		Thread wd = new Thread(() -> {
			try {
				Thread.sleep(540_000L);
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
			if (!ShangChi.hasPower(p)) {
				ShangChi.grant(p);
			}
			if (!ShangChi.hasRings(p)) {
				ShangChi.giveRings(p);
			}
			if (!ShangChi.ringed(p)) {
				ShangChi.toggle(p);
			}
			com.projecthero.mod.shangchi.rings.Rings.reset(p);
			p.getInventory().clearContent();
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

	/** The master begins that act. */
	private static Object[] act(int t, String what) {
		return srv(t, p -> {
			try {
				p.teleportTo(MASTER[0].getX(), MASTER[0].getY(), MASTER[0].getZ() + 4);
				Class<?> k = Class.forName("com.projecthero.mod.shangchi.temple.TempleMaster$Act");
				var b = com.projecthero.mod.shangchi.temple.TempleMaster.class.getDeclaredMethod("begin", k);
				b.setAccessible(true);
				b.invoke(MASTER[0], java.util.Arrays.stream(k.getEnumConstants()).filter(e -> e.toString().equals(what)).findFirst().get());
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
		});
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
			nearest = 9;
			touching = looked = 0;
			who = "";
			server(p -> p.getInventory().items.clear());
			System.out.println("[HARNESS] widest ring so far " + com.projecthero.mod.client.shangchi.RingWorld.widest);
			System.out.println("[HARNESS] clip " + name);
		});
		Object[] a = all(steps);
		for (int i = 0; i + 1 < a.length; i += 2) {
			at(s + 26 + (Integer) a[i], (Runnable) a[i + 1]);
		}
		at(s + 26 + len, () -> {
			System.out.println(String.format("[HARNESS] %s: nearest %.3f (%s), frames touching %d of %d", name, nearest, who, touching, looked));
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
			System.out.println(com.projecthero.mod.client.shangchi.RingWorld.widest > com.projecthero.mod.shangchi.rings.RingPaths.WIDEST ? "[HARNESS] FAILED: a ring wider than a block" : "[HARNESS] every ring within a block");
			System.out.println("[HARNESS] widest ring " + com.projecthero.mod.client.shangchi.RingWorld.widest);
			System.out.println("[HARNESS] done");
			Runtime.getRuntime().halt(0);
		});
	}

	private static com.projecthero.mod.client.shangchi.RingColourScreen menu() {
		return (com.projecthero.mod.client.shangchi.RingColourScreen) mc.screen;
	}

	/** Only the martial artist, no rings; {@code learn}: not even that. */
	private static void bare(boolean learn) {
		server(p -> {
			ShangChi.revoke(p);
			p.removeAttached(com.projecthero.mod.shangchi.data.ShangAttachments.LESSONS);
			if (!learn) {
				ShangChi.grant(p);
			}
		});
	}

	private static void wear(ServerPlayer p) {
		var o = new net.minecraft.world.item.Item[] { com.projecthero.mod.shangchi.item.ShangOutfitItem.HEADBAND, com.projecthero.mod.shangchi.item.ShangOutfitItem.JACKET, com.projecthero.mod.shangchi.item.ShangOutfitItem.TROUSERS, com.projecthero.mod.shangchi.item.ShangOutfitItem.SHOES };
		var s = new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(s[i], new ItemStack(o[i]));
		}
	}

	private static final com.projecthero.mod.shangchi.dojo.MartialArtist[] ARTIST = new com.projecthero.mod.shangchi.dojo.MartialArtist[1];

	/** The dojo ahead of him: its yard's middle is 30 ahead, its gate looks at him. */
	private static void dojo() {
		server(p -> {
			if (ARTIST[0] != null) {
				ARTIST[0].discard();
			}
			new com.projecthero.mod.shangchi.dojo.DojoPiece(base.offset(0, -1, -30), net.minecraft.world.level.block.Rotation.CLOCKWISE_180).buildAll(p.serverLevel());
			ARTIST[0] = p.serverLevel().getEntitiesOfClass(com.projecthero.mod.shangchi.dojo.MartialArtist.class, new net.minecraft.world.phys.AABB(base).inflate(90)).get(0);
			p.connection.teleport(base.getX() + 0.5, base.getY(), base.getZ() - 27.5, 180f, 0);
		});
	}

	private static void look(Vec3 at) {
		Vec3 d = at.subtract(mc.player.getEyePosition());
		mc.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
		mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
	}

	/** Hits the posts as they were shown. */
	private static void focus() {
		if (ticks % 12 != 0) {
			return;
		}
		server(p -> {
			if (com.projecthero.mod.shangchi.dojo.Lesson.of(p) instanceof com.projecthero.mod.shangchi.dojo.FocusLesson l && l.wanted() != null) {
				BlockPos b = l.wanted();
				Vec3 c = Vec3.atCenterOf(b), mid = Vec3.atBottomCenterOf(base.offset(0, 0, -28)), to = c.add(mid.subtract(c).multiply(1, 0, 1).normalize().scale(2.2));
				p.teleportTo(p.serverLevel(), to.x, base.getY(), to.z, p.getYRot(), 0);
				mc.execute(() -> { look(c); });
				at(ticks - 60 + 4, () -> { look(c); mc.gameMode.startDestroyBlock(b, net.minecraft.core.Direction.NORTH); mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND); mc.gameMode.stopDestroyBlock(); });
			}
		});
	}

	private static volatile int pole = -2;

	/** Jumps from pole to pole with the real keys. */
	private static void balance() {
		server(p -> pole = com.projecthero.mod.shangchi.dojo.Lesson.of(p) instanceof com.projecthero.mod.shangchi.dojo.BalanceLesson l ? l.pole() : -2);
		if (pole == -2) {
			up();
			return;
		}
		var B = com.projecthero.mod.shangchi.dojo.DojoBuilder.POLES;
		BlockPos n = pole < 0 ? com.projecthero.mod.shangchi.dojo.DojoBuilder.START : pole >= B.length ? com.projecthero.mod.shangchi.dojo.DojoBuilder.GOAL : B[pole];
		Vec3 to = Vec3.atBottomCenterOf(base.offset(-n.getX(), -1 + n.getY(), -30 - n.getZ())).add(0, 1, 0), d = to.subtract(mc.player.position());
		double far = d.horizontalDistance();
		BlockPos o = pole <= 0 ? com.projecthero.mod.shangchi.dojo.DojoBuilder.START : B[pole - 1];
		Vec3 on = Vec3.atBottomCenterOf(base.offset(-o.getX(), 0, -30 - o.getZ())), way = to.subtract(on).multiply(1, 0, 1).normalize(), v = mc.player.getDeltaMovement();
		look(to.add(0, 0.2, 0));
		boolean ground = mc.player.onGround(), step = pole < 0;
		double along = mc.player.position().subtract(on).multiply(1, 0, 1).dot(way), off = mc.player.position().subtract(on).multiply(1, 0, 1).subtract(way.scale(along)).length();
		if (step) {
			runUp = true;
		} else if (ground && (was != pole || flew)) {
			was = pole;
			runUp = true;
		}
		flew = !ground;
		if (ground && along < -0.45) {
			runUp = false;
		}
		boolean back = !step && ground && runUp;
		double y = mc.player.getY(), vy = v.y, left = far, speed = v.multiply(1, 0, 1).dot(d.multiply(1, 0, 1).normalize());
		for (int i = 0; i < 30 && !(vy < 0 && y + vy < to.y); i++) { y += vy; vy = (vy - 0.08) * 0.98; left -= speed; speed *= 0.91; }
		double short_ = left;
		if (!ground && short_ < 0.05) { back = true; }
		mc.options.keyDown.setDown(back);
		mc.options.keySprint.setDown(!back && !step);
		mc.options.keyUp.setDown(!back && (ground ? far > 0.2 + v.horizontalDistance() * 0.5 : short_ > 0.2));
		if (ground && !step && pole > 0 && off > 0.2) {
			look(on.add(0, mc.player.getY() + 1 - on.y, 0));
			mc.options.keyUp.setDown(mc.player.position().subtract(on).horizontalDistance() > 0.12);
			mc.options.keyDown.setDown(false);
			mc.options.keyJump.setDown(false);
			mc.options.keyShift.setDown(true);
			runUp = true;
			return;
		}
		mc.options.keyShift.setDown(back);
		mc.options.keyJump.setDown(!step && !back && ground && along > 0.38 || step && far < 1.6 && far > 0.6 && ground);
	}

	private static boolean runUp, flew;
	private static int was = -2;

	private static void clips() {
		java.util.function.IntFunction<Object[]> back = t -> srv(t, p -> { ShangChi.clearCooldowns(p); LivingEntity d = DUMMIES.get(0); d.setDeltaMovement(Vec3.ZERO); d.setHealth(140); d.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() - 1.7); });
		Runnable kit = () -> { field(0f); bare(false); };
		clip("kit_combo", 200, () -> { kit.run(); mobs(0, 2.2); with(3.2, 0.5, 1.4, 1); }, press(R, false, 4, 6), press(R, false, 14, 16), press(R, false, 24, 26), press(R, false, 34, 36), back.apply(58), press(R, true, 62, 64), back.apply(96), press(G, false, 100, 102), back.apply(138), press(G, true, 142, 144));
		clip("kit_power", 170, () -> { kit.run(); mobs(0, 2.2); with(3.2, 0.5, 1.4, 1); }, press(R, false, 4, 50), back.apply(78), press(Z, false, 60, 88), back.apply(116), press(Z, true, 120, 122));
		clip("kit_move", 170, () -> { kit.run(); mobs(0, 7); with(4.2, 0.9, 1.4, 1); }, press(X, true, 6, 8), press(C, true, 50, 90), press(X, false, 110, 112), press(C, false, 146, 148));
		clip("kit_fp", 200, () -> { kit.run(); server(ShangFilmHarness::wear); mobs(0, 2.4); eyes(); }, press(R, false, 4, 6), press(R, false, 14, 16), press(R, false, 24, 26), press(R, false, 34, 36), back.apply(58), press(R, true, 62, 64), back.apply(96), press(G, false, 100, 102), back.apply(126), press(Z, true, 130, 132));
		clip("outfit_rings", 120, () -> { field(0); server(ShangFilmHarness::wear); with(0.6, 0.5, 2.6, 1); }, turn(20, 100, 0, 0));
		clip("outfit_none", 100, () -> { field(0); with(0.6, 0.5, 2.6, 1); }, turn(10, 90, 0, 0));
		clip("dojo_over", 6, () -> { mc.options.renderDistance().set(6); field(0); dojo(); fixed(-13, 14, 8, 1, 0, 30); });
		clip("dojo_front", 6, () -> { mc.options.renderDistance().set(6); field(0); dojo(); fixed(5, 3.4, 8, 0, 3, 24); });
		clip("dojo_yard", 40, () -> { mc.options.renderDistance().set(6); field(0); dojo(); fixed(0.5, 3.4, 20, 0, 2, 34); });
		clip("dojo_posts", 6, () -> { mc.options.renderDistance().set(6); field(0); dojo(); fixed(-1, 2.4, 26, 9, 1.5, 28); });
		clip("dojo_poles", 6, () -> { mc.options.renderDistance().set(6); field(0); dojo(); fixed(-1, 5, 26, -9, 1.5, 30); });
		clip("dojo_artist", 60, () -> { mc.options.renderDistance().set(6); field(0); bare(true); dojo(); server(p -> p.connection.teleport(base.getX() + 0.5, base.getY(), base.getZ() - 29.4, 180f, 0)); eyes(); }, srv(6, p -> ARTIST[0].talk(p)));
		clip("dojo_focus", 460, () -> { mc.options.renderDistance().set(6); field(0); bare(true); dojo(); server(p -> p.connection.teleport(base.getX() + 5.5, base.getY(), base.getZ() - 28.5, 270f, 0)); eyes(); }, srv(4, p -> ARTIST[0].begin(p, 0)), when(5, () -> every = ShangFilmHarness::focus));
		clip("dojo_balance", 300, () -> { mc.options.renderDistance().set(6); field(0); bare(true); dojo(); server(p -> p.connection.teleport(base.getX() - 7.5, base.getY(), base.getZ() - 20, 180f, 0)); fixed(-1, 7, 21, -9, 2, 28.5); }, srv(4, p -> ARTIST[0].begin(p, 1)), when(5, () -> every = ShangFilmHarness::balance));
		clip("dojo_spar", 420, () -> { mc.options.renderDistance().set(6); field(0); bare(true); dojo(); server(p -> p.connection.teleport(base.getX() + 0.5, base.getY(), base.getZ() - 24.5, 180f, 0)); fixed(6, 3.2, 21, 0, 0.8, 28); }, srv(4, p -> { armed(p); ARTIST[0].begin(p, 2); }), when(5, () -> every = ShangFilmHarness::fight), srv(310, p -> { p.setHealth(20); ARTIST[0].setHealth(6); }));
		clip("menu", 90, () -> { field(0f); eyes(); }, when(1, () -> ModKeyBindings.MAX_STEEL_TRANSFORM.setDown(true)), when(3, () -> ModKeyBindings.MAX_STEEL_TRANSFORM.setDown(false)), when(4, () -> { if (mc.screen == null) { System.out.println("[HARNESS] N did not open it"); mc.setScreen(new com.projecthero.mod.client.shangchi.RingColourScreen()); } }),
				when(20, () -> menu().pick(com.projecthero.mod.shangchi.RingColour.BLUE)), when(36, () -> menu().pick(0x35E04A)), when(50, () -> menu().pick(0xFF5CC8)), when(62, () -> menu().pick(0xF2F6FF)), when(74, () -> menu().pick(0x9A46FF)));
		Runnable none = () -> {
		};
		KeyMapping w = mc.options.keyUp, jump = mc.options.keyJump, sneak = mc.options.keyShift, run = mc.options.keySprint;
		// ---- step 1: the rings on his arms, leaving, coming back
		clip("arms_close", 40, () -> { field(0f); fixed(1.5, 1.3, 1.6, 0.1, 0.95, 0); });
		clip("arms_close_back", 30, () -> { field(0f); fixed(-1.7, 1.5, -1.5, 0, 1.0, 0); });
		for (String slow : new String[] { "", "_slow" }) { // ten rings from one place, back to him: from the side, from before him, his own eyes
			clip("back_side" + slow, 62, () -> { field(2f); fixed(5.2, 2.2, 5.5, 0, 1.4, 4.6); }, cluster(-20, 0, 1.6, 11), call(4));
			clip("back_front" + slow, 62, () -> { field(2f); fixed(1.9, 1.9, 3.4, 0, 1.3, 0.8); }, cluster(-20, 0, 1.6, 11), call(4));
			clip("back_fp" + slow, 62, () -> { field(0f); eyes(); }, cluster(-20, 0.4, 1.7, 11), call(4));
		}
		clip("back_behind", 80, () -> { field(0f); fixed(4.6, 2.6, 3.5, 0, 1.2, -1.5); }, cluster(-20, 0.6, 1.4, -8), call(4));
		clip("back_far", 80, () -> { field(0f); fixed(4.6, 2.2, 4.5, 0, 1.3, 2.5); }, cluster(-20, 2, 3, 30), call(4));
		clip("back_run", 90, () -> { field(0f); with(4.2, 1.6, 3.2, 1.1); }, cluster(-20, 0, 1.6, 9), hold(mc.options.keyLeft, 2, 60), turn(10, 60, 90, 0), call(6));
		clip("ring_leaves_slow", 40, () -> { field(2f); mobs(0, 9); fixed(1.35, 1.5, 1.5, 0.25, 1.2, 0.35); }, press(R, false, 4, 16));
		clip("ring_home_slow", 44, () -> { field(2f); mobs(0, 6); fixed(1.35, 1.5, 1.5, 0.25, 1.2, 0.35); }, press(G, false, 0, 2));
		clip("walk", 60, () -> { field(0f); with(3, 0.6, 1.5, 1); }, hold(w, 2, 58));
		both("shots", 70, 2f, () -> mobs(0, 9), () -> fixed(2.7, 1.8, -0.9, 0.1, 1.2, 1.5), press(R, false, 4, 40));
		both("shots_night", 70, 2f, () -> mobs(0, 9), () -> fixed(2.7, 1.8, -0.9, 0.1, 1.2, 1.5), press(R, false, 4, 40));
		both("throw", 74, 2f, () -> mobs(0, 7, 2, 10, -2, 10), () -> fixed(2.9, 2.5, -2.2, 0, 1.1, 2.4), press(G, false, 4, 6));
		clip("throw_face", 74, () -> { field(2f); mobs(0, 9); fixed(1.6, 1.5, 6.4, 0, 1.2, 0); }, press(G, false, 4, 6));
		// ---- kit v2, step 1: the way home
		Runnable wall = () -> blocks(-6, 0, 8, 6, 5, 9, Blocks.STONE_BRICKS);
		both("home_wall", 90, 4f, wall, () -> fixed(9, 7.5, -3, 0, 1.6, 6), lay(-20, 0, 0.6, 15, 0), call(8));
		both("home_open", 90, 4f, () -> { }, () -> fixed(3.6, 2.2, -2.6, 0, 1.2, 3), lay(-20, 0, 0.6, 26, 0), call(8));
		both("home_far", 110, 0f, () -> { }, () -> fixed(3.6, 2.2, -2.6, 0, 1.2, 3), lay(-20, 0, 0.6, 62, 0), call(8));
		both("home_behind", 80, 4f, () -> { }, () -> fixed(2.4, 1.9, 2.9, 0, 1.1, -0.6), lay(-20, 1, 0.6, -7, 0), call(8));
		Runnable house = () -> { blocks(-4, 0, -4, 4, 4, 5, Blocks.SPRUCE_PLANKS); blocks(-3, 0, -3, 3, 3, 4, Blocks.AIR); blocks(4, 0, 0, 4, 1, 0, Blocks.AIR); };
		both("home_house", 100, 4f, house, () -> fixed(13, 9, 3, 1, 1, 1), lay(-20, 0, 0.6, 14, 0), call(8));
		clip("home_house_in", 100, () -> { field(4f); house.run(); fixed(-2.6, 2.6, -2.4, 0.4, 1.1, 0.6); }, lay(-20, 0, 0.6, 14, 0), call(8));
		clip("home_shut", 70, () -> { field(4f); house.run(); blocks(4, 0, 0, 4, 1, 0, Blocks.SPRUCE_PLANKS); fixed(-2.6, 2.6, -2.4, 0.4, 1.1, 0.6); }, lay(-20, 0, 0.6, 14, 0), call(8));
		clip("home_arm_slow", 60, () -> { field(4f); fixed(1.5, 1.6, 1.7, 0.2, 1.25, 0.5); }, lay(-20, 0, 0.6, 9, 0), call(4));
		clip("home_arm_back", 60, () -> { field(4f); fixed(1.9, 1.7, -0.9, 0.2, 1.25, 0.6); }, lay(-20, -5, 0.6, 5, 0), call(4));
		both("home_run", 120, 4f, () -> { blocks(-3, 0, 4, 3, 5, 14, Blocks.STONE_BRICKS); }, () -> fixed(12, 11, 2, 1, 0, 8), lay(-20, -5, 0.6, 24, 0), call(4), turn(0, 1, 270f, 4f), hold(w, 2, 118), hold(run, 2, 118), turn(18, 24, 180f, 4f), turn(56, 62, 90f, 4f));
		// ---- step 2: the moves
		Object[] taps = all(press(R, false, 4, 6), press(R, false, 13, 15), press(R, false, 22, 24), press(R, false, 31, 33));
		both("combo_fist", 84, 6f, () -> mobs(0, 2.3), () -> fixed(4.2, 1.7, 0.4, 0, 1.1, 1.2), taps);
		clip("combo_fist_front", 70, () -> { field(6f); fixed(1.4, 1.6, 4.2, 0, 1.0, 0); }, taps);
		both("whip", 60, 4f, () -> mobs(0, 4, 3, 4, -3, 4), () -> fixed(4.6, 3.6, -3.6, 0, 1.0, 2.6), press(R, true, 4, 6));
		both("grab", 80, 2f, () -> mobs(0, 11), () -> fixed(6, 2.2, 1, 0, 1.2, 4), press(G, true, 4, 6));
		both("palm", 100, 2f, () -> mobs(0, 5, 2, 6, -2, 6), () -> fixed(5.2, 2.2, -1.2, 0, 1.1, 2.6), press(Z, false, 4, 50));
		both("dragon", 110, 0f, () -> mobs(0, 10, 2, 14, -2, 14), () -> fixed(9, 4, -4, 0, 2.4, 6), press(Z, true, 4, 6));
		both("v2_launch", 80, -22f, () -> mobs(1.6, 1.4), () -> fixed(9, 3, 3, 0, 2.4, 5), press(X, false, 4, 6), press(X, false, 34, 36));
		both("v2_ringkick", 70, 4f, () -> mobs(0, 2.6, 1.8, 1.4, -1.8, 1.4), () -> fixed(4.4, 2.0, 0.6, 0, 1.0, 1), press(Z, false, 4, 6));
		both("v2_spin", 100, 4f, () -> mobs(0, 3.4, 3, 1, -3, 1), () -> fixed(6, 4.2, -4, 0, 1.0, 1), press(R, true, 4, 74));
		both("v2_volley", 90, 2f, () -> mobs(0, 11, 3, 10, -3, 12), () -> fixed(3.6, 2.6, -4.2, 0, 1.4, 4), press(G, false, 4, 64));
		both("v2_beams", 100, 0f, () -> mobs(0, 13), () -> fixed(4.4, 2.2, -2.4, 0, 1.3, 4), press(Z, true, 4, 80));
		both("v2_slam", 70, 12f, () -> mobs(0, 2.6, 2.4, 1.4, -2.4, 1.4), () -> fixed(4.6, 2.2, 1.4, 0, 0.9, 1), press(C, true, 4, 6));
		both("v2_burst", 80, 2f, () -> mobs(0, 7), () -> fixed(4.8, 2.0, 1.6, 0, 1.2, 4), press(C, true, 4, 16));
		both("v2_off", 90, 6f, none, () -> fixed(2.0, 1.7, 2.6, 0, 1.0, 0.2), srv(6, ShangChi::toggle), srv(50, ShangChi::toggle));
		both("v2_heap", 130, 24f, none, () -> fixed(3.0, 1.6, 2.4, 0, 0.6, 2.4), srv(6, ShangChi::drop), srv(76, ShangChi::toggle));
		clip("v2_heap_close", 70, () -> { field(24f); fixed(1.2, 1.0, 2.6, 0, 0.1, 3.4); }, srv(6, ShangChi::drop));
		both("v2_ease", 110, 4f, none, () -> fixed(2.4, 1.7, 2.4, 0, 1.0, 0.2), press(R, false, 4, 6));
		clip("v2_punch_fp", 50, () -> { field(4f); eyes(); }, when(6, () -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND)), when(24, () -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND)));
		both("v2_drill", 90, -6f, () -> mobs(0, 8), () -> with(4.4, 1.2, 0.5, 1), pick(8, 0));
		both("v2_cannon", 110, 0f, () -> mobs(0, 14), () -> fixed(4.6, 2.2, -1.6, 0, 1.3, 3), pick(9, 0), press(V, false, 50, 52));
		both("v2_hammer", 70, 6f, () -> mobs(0, 3.4, 1.6, 4), () -> fixed(7, 3.0, 1.4, 0, 2.2, 1.6), pick(10, 0));
		both("v2_sentries", 110, 4f, () -> mobs(0, 8, 3, 9), () -> fixed(4.2, 3.0, -3.4, 0, 1.5, 2.6), srv(2, p -> DUMMIES.forEach(p::setLastHurtMob)), pick(11, 0));
		both("v2_storm", 130, 6f, () -> mobs(0, 8, 3, 9, -2, 6), () -> fixed(8, 4.4, 0, 0, 1.4, 7), pick(12, 0));
		both("v2_fetch", 90, 9.5f, none, () -> fixed(4, 2.4, -1.6, 0, 1.0, 4), srv(-10, ShangFilmHarness::drops), when(10, () -> com.projecthero.mod.client.shangchi.ShangMoveClient.rightClick()), srv(84, p -> System.out.println("[HARNESS] has " + p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) + " diamonds " + p.getInventory().countItem(net.minecraft.world.item.Items.BREAD) + " bread")));
		// for scale: the biggest rings beside one single block
		clip("size_hook", 50, () -> { field(-25.7f); blocks(0, 4, 6, 0, 4, 6, Blocks.GOLD_BLOCK); fixed(3.2, 4.9, 3.6, 0, 4.4, 6.2); }, press(X, true, 4, 40));
		clip("size_platform", 60, () -> { field(6f); blocks(2, 0, 1, 2, 0, 1, Blocks.GOLD_BLOCK); fixed(2.6, 2.4, -3.0, 0.6, 0.3, 0.8); }, pick(1, 0));
		clip("v2_hud", 60, () -> { field(0f); eyes(); mc.options.hideGui = false; }, pick(8, 20), when(40, () -> com.projecthero.mod.client.gui.MoveListOverlay.forceHeld = true), when(58, () -> { com.projecthero.mod.client.gui.MoveListOverlay.forceHeld = false; mc.options.hideGui = true; }));
		both("steps", 100, 4f, () -> mobs(0, 22), () -> with(5, 1.0, -1.0, 1), press(X, true, 4, 6), hold(w, 8, 90));
		both("counter", 60, 4f, () -> mobs(0, 1.6), () -> fixed(4.2, 1.7, 0.4, 0, 1.1, 0.6), press(C, false, 4, 6), srv(8, p -> DUMMIES.forEach(m -> p.hurt(p.damageSources().mobAttack(m), 4f))));
		both("shield", 90, 2f, () -> mobs(0, 12), () -> fixed(3.1, 1.8, -0.7, 0, 1.2, 1.1), press(C, false, 4, 62), srv(20, ShangFilmHarness::arrows), srv(30, ShangFilmHarness::arrows), srv(40, ShangFilmHarness::arrows));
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
		both("grapple", 80, -32f, tower, () -> fixed(12, 9, 8, 0, 9, 13), press(X, true, 4, 50));
		for (int k = 0; k < 4; k++) { // let go early, from the side, further off
			final int q = k;
			clip("ledge" + k, 80, () -> { field(-32f); blocks(-3, 0, 14 + 2 * q, 3, 10 + q, 24, Blocks.STONE_BRICKS); fixed(12, 9, 8 + q, 0, 9, 13 + 2 * q); }, turn(-4, 0, 180f + 6 * q, -26f - 3 * q), press(X, true, 4, 14 + 4 * q), srv(78, p -> System.out.println("[HARNESS] ledge" + q + " feet " + (p.getY() - base.getY()) + " top " + (11 + q))));
		}
		Runnable bumps = () -> { blocks(-5, 0, 7, 5, 1, 9, Blocks.STONE_BRICKS); blocks(-5, 0, 13, 5, 3, 15, Blocks.OAK_PLANKS); };
		both("stilts", 190, 10f, () -> { bumps.run(); mobs(0, 11); }, () -> fixed(9, 4.6, 5, 0, 2.8, 6), pick(0, 0), hold(w, 40, 118), press(R, false, 124, 126), hold(jump, 140, 160), hold(sneak, 162, 186));
		// down through every step, blows and a throw while low, and up again
		Object[][] low = { pick(0, 0), hold(sneak, 30, 34), hold(sneak, 58, 64), hold(sneak, 88, 94), press(R, false, 122, 124), press(R, false, 130, 132), press(R, false, 138, 140), press(R, false, 160, 186),
				press(G, false, 214, 216), hold(jump, 258, 264), hold(jump, 284, 290), hold(jump, 312, 320), press(R, false, 346, 348), srv(56, ShangFilmHarness::told), srv(86, ShangFilmHarness::told), srv(118, ShangFilmHarness::told), srv(224, ShangFilmHarness::told), srv(256, ShangFilmHarness::told), srv(283, ShangFilmHarness::told), srv(311, ShangFilmHarness::told), srv(344, ShangFilmHarness::told) };
		clip("stilts_low", 380, () -> { field(24f); mobs(0, 4); fixed(5.6, 2.6, 2.2, 0, 2.9, 1.2); }, low);
		clip("stilts_low_fp", 380, () -> { field(38f); bare(false); mobs(0, 4); eyes(); }, low);
		clip("stilts_low_wheel", 30, () -> { field(0f); eyes(); }, when(2, () -> { com.projecthero.mod.client.shangchi.RingWheelScreen.forceHover = 0; mc.setScreen(new com.projecthero.mod.client.shangchi.RingWheelScreen()); }), when(28, () -> { com.projecthero.mod.client.shangchi.RingWheelScreen.forceHover = -1; mc.setScreen(null); }));
		clip("stilts_with", 120, () -> { field(10f); bumps.run(); with(3.6, 0.2, 2, -0.8); }, pick(0, 0), hold(w, 40, 118));
		both("platform", 120, 6f, none, () -> with(3.2, 1.2, 2, 0.7), pick(1, 0), hold(jump, 24, 44), hold(w, 40, 112));
		both("cage", 100, 4f, () -> mobs(0, 7), () -> fixed(3.4, 2.2, 4.4, 0, 1.2, 6.8), pick(2, 0));
		both("giant", 100, 4f, () -> mobs(0, 7, 0.6, 11, -0.6, 15), () -> fixed(5, 2.8, -0.5, 0, 1.3, 5), pick(3, 0));
		both("saw", 90, 4f, () -> mobs(0, 6), () -> fixed(5, 2.4, 0.4, 0, 1.2, 3.2), pick(4, 0));
		both("gauntlets", 90, 6f, () -> mobs(0, 2.3), () -> fixed(3.4, 1.7, 1.2, 0, 1.1, 0.6), pick(5, 0), press(R, false, 34, 36), press(R, false, 44, 46), press(R, false, 54, 56), press(R, false, 63, 65));
		both("bridge", 130, 6.4f, () -> blocks(-14, -6, 3, 14, -1, 14, Blocks.AIR), () -> fixed(6.5, 3, 0, 0, 0.6, 5.5), pick(6, 0), hold(w, 40, 128));
		both("ladder", 120, -30f, () -> blocks(-3, 0, 4, 3, 9, 6, Blocks.STONE_BRICKS), () -> with(3.4, 0.6, 3, 1), pick(6, 0), hold(w, 36, 118));
		both("launcher", 110, -28f, none, () -> with(4.5, 0.4, 3, 1.2), pick(7, 0), hold(w, 40, 60), hold(jump, 42, 56));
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
		for (int ph = 1; ph <= 6; ph++) { // 6 = his end
			final int phase = Math.min(5, ph), end = ph;
			for (int view = 0; view < 2; view++) {
				final boolean fp = view == 1;
				final int len = ph == 6 ? 330 : 470;
				List<Object[]> l = new ArrayList<>(List.of(srv(2, p -> { MASTER[0].enter(p); if (phase > 1) { MASTER[0].skipTo(phase); } }), when(3, () -> every = () -> { fight(); if (!fp && phase > 2) { watch(phase); } })));
				for (int q = 60; q < len; q += 20) {
					final int at = q;
					l.add(srv(q, p -> { p.setHealth(p.getMaxHealth()); var m = MASTER[0].fighting(); if (m.mode() == 1 && !m.scene()) { m.setHealth(end == 6 ? 1 : m.getMaxHealth() * ((6 - phase) / 5f - (phase == 4 ? 0.2f * at / 520 : 0)) - 2); } }));
				}
				clip("master_" + ph + (fp ? "_fp" : ""), len, () -> { mc.options.renderDistance().set(ph0(phase)); field(0); bare(false); raise.run(); server(ShangFilmHarness::wear); if (fp) { eyes(); } else { fixed(-10, 8, 36, 0, 0.4, 47.5); } }, l.toArray(new Object[0][]));
			}
		}
		// one whole fight without rings, not filmed: how long each phase takes (game time), and what he takes off the fighter
		clip("long_fight", 60000, () -> { mc.options.renderDistance().set(4); field(0); raise.run(); eyes(); },
				when(0, () -> rec = null), srv(2, p -> { armed(p); p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, ItemStack.EMPTY); p.server.tickRateManager().setTickRate(60);
					for (int i = 1; i <= 5; i++) { ShangChi.sawScene(p, i); } MASTER[0].enter(p); System.out.println("[HARNESS] he has " + MASTER[0].getMaxHealth()); }),
				when(3, () -> every = () -> { fight(); server(ShangFilmHarness::kungFu); }));
		for (int ph = 1; ph <= 5; ph++) { // the last 45 health of every phase, by real blows
			final int phase = ph;
			clip("strong_" + ph, ph == 5 ? 420 : 300, () -> { mc.options.renderDistance().set(ph0(phase)); field(0); bare(false); raise.run(); if (phase % 2 == 1) { eyes(); } else { fixed(-10, 8, 36, 0, 0.4, 47.5); } },
					srv(2, p -> { armed(p); for (int i = 1; i <= 5; i++) { ShangChi.sawScene(p, i); } MASTER[0].enter(p); if (phase > 1) { MASTER[0].skipTo(phase); } }),
					when(3, () -> every = () -> { fight(); if (phase % 2 == 0) { watch(phase); } server(ShangFilmHarness::kungFu); }),
					srv(60, p -> { var m = MASTER[0].fighting(); m.setHealth(m.getMaxHealth() * (5 - phase) / 5f + 45); }));
		}
		final int[] lens = { 0, 208, 252, 348, 490, 268, 410 };
		for (int k = 1; k <= 6; k++) { // the cutscenes, and the first moments after them
			final int sc = k, from = k == 6 ? 70 : 2;
			clip("scene_" + k, lens[k] + from + 60, () -> { mc.options.renderDistance().set(12); field(0); bare(false); raise.run(); server(ShangFilmHarness::wear); eyes(); },
					srv(2, p -> { MASTER[0].enter(p); if (sc > 1) { MASTER[0].skipTo(Math.min(5, sc)); } }),
					srv(12, p -> { if (sc == 6) { ShangChi.sawScene(p, 5); com.projecthero.mod.shangchi.temple.MasterScenes.skip(p, new com.projecthero.mod.shangchi.network.MasterSkipPayload(MASTER[0].fighting().getId())); } }),
					srv(64, p -> { if (sc == 6) { var f = MASTER[0].fighting(); f.setHealth(1); f.invulnerableTime = 0; System.out.println("[HARNESS] last " + f.hurt(p.damageSources().playerAttack(p), 20) + " mode " + f.mode()); } }),
					srv(lens[k] + from + 40, p -> System.out.println("[HARNESS] after scene " + sc + ": " + p.level().dimension().location().getPath() + " " + p.position() + " hp " + p.getHealth() + " rings " + ShangChi.hasRings(p) + " phase " + MASTER[0].fighting().phase() + " scene " + MASTER[0].fighting().scene())));
		}
		for (int v = 0; v < 2; v++) { // close to him: the palm, two rings shot and home again, the whip
			final double side = v == 0 ? 1.9 : -1.9;
			clip("master_arms_" + v, 250, () -> { mc.options.renderDistance().set(6); field(0); bare(false); raise.run(); server(ShangFilmHarness::wear); fixed(-4, 2, 42, 0, 1.2, 46); },
					srv(2, p -> { ShangChi.sawScene(p, 1); MASTER[0].enter(p); }), srv(14, p -> com.projecthero.mod.shangchi.temple.MasterScenes.skip(p, new com.projecthero.mod.shangchi.network.MasterSkipPayload(MASTER[0].getId()))),
					when(3, () -> every = () -> {
						for (var m : com.projecthero.mod.shangchi.temple.TempleMaster.courts()) {
							if (m.level() == mc.level) {
								float part = mc.getTimer().getGameTimeDeltaPartialTick(true);
								Vec3 at = m.getPosition(part), look = Vec3.directionFromRotation(0, m.getPreciseBodyRotation(part)), right = new Vec3(-look.z, 0, look.x);
								camPos = at.add(look.scale(1.7)).add(right.scale(side)).add(0, 1.75, 0);
								camLook = at.add(look.scale(0.35)).add(0, 1.15, 0);
							}
						}
					}), act(70, "PALM"), act(125, "SHOTS"), act(190, "WHIP"), srv(120, p -> p.setHealth(p.getMaxHealth())), srv(185, p -> p.setHealth(p.getMaxHealth())));
		}
		clip("skip_3", 150, () -> { mc.options.renderDistance().set(12); field(0); bare(false); raise.run(); server(ShangFilmHarness::wear); mc.options.hideLightningFlash().set(true); eyes(); },
				srv(2, p -> { ShangChi.sawScene(p, 3); MASTER[0].enter(p); MASTER[0].skipTo(3); }),
				srv(70, p -> com.projecthero.mod.shangchi.temple.MasterScenes.skip(p, new com.projecthero.mod.shangchi.network.MasterSkipPayload(MASTER[0].getId()))),
				srv(140, p -> System.out.println("[HARNESS] after skip: " + p.level().dimension().location().getPath() + " " + p.position() + " hp " + p.getHealth() + " phase " + MASTER[0].fighting().phase() + " scene " + MASTER[0].fighting().scene())), when(148, () -> mc.options.hideLightningFlash().set(false)));
		clip("skip_4", 160, () -> { mc.options.renderDistance().set(12); field(0); bare(false); raise.run(); server(ShangFilmHarness::wear); eyes(); },
				srv(2, p -> { ShangChi.sawScene(p, 4); MASTER[0].enter(p); MASTER[0].skipTo(4); }),
				srv(90, p -> com.projecthero.mod.shangchi.temple.MasterScenes.skip(p, new com.projecthero.mod.shangchi.network.MasterSkipPayload(MASTER[0].fighting().getId()))),
				srv(150, p -> System.out.println("[HARNESS] after skip 4: " + p.level().dimension().location().getPath() + " " + p.position() + " hp " + p.getHealth() + " phase " + MASTER[0].fighting().phase() + " scene " + MASTER[0].fighting().scene())));
		clip("arena_mountain", 100, () -> { mc.options.renderDistance().set(8); field(0); raise.run(); }, srv(2, p -> { MASTER[0].enter(p); MASTER[0].skipTo(3); }), when(3, () -> every = () -> look(-19, 15, 19, 0, 6, -20)));
		clip("arena_sky", 200, () -> { mc.options.renderDistance().set(8); field(0); raise.run(); }, srv(2, p -> { MASTER[0].enter(p); MASTER[0].skipTo(4); }), when(3, () -> every = () -> { look(-34, 15, 34, 0, -4, 0); if (ticks % 4 == 0) { server(p -> { var f = MASTER[0].fighting(); System.out.println("[HARNESS] me " + p.position() + " " + p.level().dimension().location().getPath() + " he " + f.position() + " mode " + f.mode() + " phase " + f.phase() + " mid " + f.middle() + " in " + f.inCourt(p.position()) + " hp " + p.getHealth()); }); } }));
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
		for (String[] wild : new String[][] { { "wild_temple", "ten_rings_temple" }, { "wild_dojo", "martial_dojo" }, { "wild_village", "village_dojo" } }) clip(wild[0], 30, () -> { eyes(); mc.options.renderDistance().set(7); mc.options.hideGui = true; busy = true; server(p -> { try {
			var set = p.serverLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE, com.projecthero.mod.ProjectHeroMod.id(wild[1])));
			long t0 = System.currentTimeMillis();
			var found = p.serverLevel().getChunkSource().getGenerator().findNearestMapStructure(p.serverLevel(), net.minecraft.core.HolderSet.direct(set), near(p), 60, false);
			System.out.println("[HARNESS] " + wild[1] + " at " + (found == null ? null : found.getFirst()) + " after " + (System.currentTimeMillis() - t0) + " ms");
			if (found == null) { return; }
			BlockPos f = found.getFirst();
			var start = p.serverLevel().getChunk(f.getX() >> 4, f.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getStartForStructure(set.value());
			if (start != null && start.isValid()) { f = start.getBoundingBox().getCenter(); System.out.println("[HARNESS] built at " + f); }
			for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) p.serverLevel().getChunk((f.getX() >> 4) + x, (f.getZ() >> 4) + z);
			var m = p.serverLevel().getEntitiesOfClass(com.projecthero.mod.shangchi.temple.KungFuFoe.class, new net.minecraft.world.phys.AABB(f).inflate(40, 300, 40));
			System.out.println("[HARNESS] masters " + m.size() + (m.isEmpty() ? "" : " " + m.get(0).position()));
			p.setGameMode(GameType.SPECTATOR);
			if (!m.isEmpty()) { base = m.get(0).blockPosition(); }
			WILD[0] = true;
			p.teleportTo(base.getX() + 0.5, base.getY() + 12, base.getZ() + 0.5);
			mc.execute(() -> wildCam(0));
		} finally { new Thread(() -> { try { Thread.sleep(25000); } catch (InterruptedException e) { } busy = false; }).start(); } }); }, all(when(0, () -> wildCam(0)), when(10, () -> wildCam(1)), when(20, () -> wildCam(2))));
	}

	private static void drops(ServerPlayer p) {
		for (var x : new Object[][] { { net.minecraft.world.item.Items.DIAMOND, 0.0 }, { net.minecraft.world.item.Items.BREAD, 0.6 } }) {
			var e = new net.minecraft.world.entity.item.ItemEntity(p.serverLevel(), base.getX() + 0.5 + (Double) x[1], base.getY() + 0.1, base.getZ() - 8.5, new ItemStack((net.minecraft.world.item.Item) x[0], 5));
			e.setDeltaMovement(Vec3.ZERO);
			p.serverLevel().addFreshEntity(e);
		}
	}

	private static Object[] pick(int what, int t) {
		return srv(t + 2, p -> System.out.println("[HARNESS] pick " + what + " " + com.projecthero.mod.shangchi.RingConstructs.pick(p, what)));
	}

	/** All ten lie in the world, {@code x} right, {@code y} up, {@code z} ahead. */
	private static Object[] lay(int t, double x, double y, double z, double dx) {
		return srv(t, p -> {
			var r = com.projecthero.mod.shangchi.rings.Rings.take(p, 10, 0);
			for (int k = 0; k < r.size(); k++) {
				com.projecthero.mod.shangchi.rings.Rings.place(p, r.get(k), 0, 4000, rel(x + (k % 5 - 2) * 0.7, y + k / 5 * 0.7, z), new Vec3(0, 0, 1), 0.3f);
			}
		});
	}

	private static long called;

	private static Object[] call(int t) {
		return all(srv(t, p -> { called = p.level().getGameTime(); long n = System.nanoTime(); com.projecthero.mod.shangchi.rings.Rings.recall(p, 1); System.out.println("[HARNESS] recall us " + (System.nanoTime() - n) / 1000); }), srv(t + 6, p -> { var s = com.projecthero.mod.shangchi.rings.Rings.peek(p); System.out.println("[HARNESS] ways " + java.util.stream.IntStream.range(0, 10).mapToObj(i -> s.ring(i).how() + ":" + s.ring(i).way().size()).toList()); }), when(t, () -> homeAt = 0), when(t + 1, () -> every = ShangFilmHarness::home));
	}

	private static volatile int homeAt;

	// How near the rings that fly home come to each other (the user: never look like one). Works with any build: reads the drawn places by reflection.
	private static double nearest;
	private static int touching, looked;
	private static String who = "";

	private static Object get(Object o, String name) throws Exception {
		var f = o.getClass().getDeclaredField(name);
		f.setAccessible(true);
		return f.get(o);
	}

	private static double across(org.joml.Quaternionf q, float r, float half, Vec3 d) {
		var n = q.transform(new org.joml.Vector3f(0, 1, 0));
		double c = Math.abs(n.x * d.x + n.y * d.y + n.z * d.z);
		return (r + 1.14 * com.projecthero.mod.shangchi.rings.RingPaths.thick(r)) * Math.sqrt(Math.max(0, 1 - c * c)) + half * 0.5 * c;
	}

	private static void measure() {
		try {
			var tf = Class.forName("com.projecthero.mod.client.shangchi.RingFlight").getDeclaredField("TRACKS");
			tf.setAccessible(true);
			masters();
			Object track = ((Map<?, ?>) tf.get(null)).get(mc.player.getUUID());
			if (track == null) {
				return;
			}
			Object[] v = (Object[]) get(track, "views");
			boolean touch = false, any = false;
			StringBuilder pairs = new StringBuilder();
			for (int i = 0; i < 10; i++) {
				for (int j = i + 1; j < 10; j++) {
					if ((Integer) get(v[i], "phase") != 2 || (Integer) get(v[j], "phase") != 2 || (Boolean) get(v[i], "onArm") || (Boolean) get(v[j], "onArm")) {
						continue;
					}
					Object a = get(v[i], "at"), b = get(v[j], "at");
					Vec3 d = ((Vec3) get(a, "pos")).subtract((Vec3) get(b, "pos"));
					float ra = (Float) get(a, "r"), rb = (Float) get(b, "r");
					if (ra < 0.15f || rb < 0.15f) {
						continue;
					}
					any = true;
					double l = d.length();
					Vec3 u = l < 1.0e-6 ? new Vec3(1, 0, 0) : d.scale(1 / l);
					double air = l - across((org.joml.Quaternionf) get(a, "rot"), ra, (Float) get(a, "half"), u) - across((org.joml.Quaternionf) get(b, "rot"), rb, (Float) get(b, "half"), u);
					touch |= air < 0;
					if (air < 0) {
						pairs.append(String.format(java.util.Locale.ROOT, " %d/%d %.2f(%.2f)", i, j, air, l));
					}
					if (air < nearest) {
						nearest = air;
						who = i + "/" + j + " frame " + recN + " middles " + String.format("%.2f", l);
					}
				}
			}
			if (Boolean.getBoolean("shfilm.log")) {
				StringBuilder sb = new StringBuilder("[HARNESS] air " + recN + " TOUCH" + pairs + " |");
				double low = 9;
				for (int i = 0; i < 10; i++) {
					Object a = get(v[i], "at");
					Vec3 p = ((Vec3) get(a, "pos")).subtract(mc.player.position());
					sb.append(String.format(java.util.Locale.ROOT, " %d%s%.2f,%.2f,%.2f", (Integer) get(v[i], "phase"), (Boolean) get(v[i], "onArm") ? "a" : ":", p.x, p.y, p.z));
				}
				System.out.println(sb.append(String.format(java.util.Locale.ROOT, " t=%.2f", ticks + mc.getTimer().getGameTimeDeltaPartialTick(false))));
			}
			looked += any ? 1 : 0;
			touching += touch ? 1 : 0;
		} catch (Exception e) {
			System.out.println("[HARNESS] error: " + e);
		}
	}

	/** The Temple Master's, of any build: whoever keeps a MasterCourt.Rings. */
	private static void masters() throws Exception {
		for (var e : mc.level.entitiesForRendering()) {
			if (!(e instanceof com.projecthero.mod.shangchi.temple.TempleMaster m)) {
				continue;
			}
			Object k = m.rings;
			if (k == null) {
				continue;
			}
			Object[] home = (Object[]) get(k, "home");
			Vec3[] at = (Vec3[]) get(k, "at"), axis = (Vec3[]) get(k, "axis");
			float[] r = (float[]) get(k, "r");
			boolean[] arm = (boolean[]) get(k, "arm");
			boolean any = false, touch = false;
			for (int i = 0; i < 10; i++) {
				for (int j = i + 1; j < 10; j++) {
					if (home[i] == null || home[j] == null || arm[i] || arm[j] || r[i] < 0.15f || r[j] < 0.15f) {
						continue;
					}
					any = true;
					Vec3 d = at[i].subtract(at[j]);
					double l = d.length();
					Vec3 u = l < 1.0e-6 ? new Vec3(1, 0, 0) : d.scale(1 / l);
					double air = l - flat(axis[i], r[i], u) - flat(axis[j], r[j], u);
					touch |= air < 0;
					if (air < nearest) {
						nearest = air;
						who = "master " + i + "/" + j + " frame " + recN + " middles " + String.format("%.2f", l);
					}
				}
			}
			looked += any ? 1 : 0;
			touching += touch ? 1 : 0;
		}
	}

	private static double flat(Vec3 axis, float r, Vec3 u) {
		double c = Math.abs(axis.normalize().dot(u));
		return (r + 1.14 * com.projecthero.mod.shangchi.rings.RingPaths.thick(r)) * Math.sqrt(Math.max(0, 1 - c * c)) + r * 0.1 * c;
	}

	private static Object[] cluster(int t, double x, double y, double z) {
		return srv(t, p -> {
			var r = com.projecthero.mod.shangchi.rings.Rings.take(p, 10, 0);
			for (int k = 0; k < r.size(); k++) {
				double a = k * 2.4, w = 0.09 * k;
				com.projecthero.mod.shangchi.rings.Rings.place(p, r.get(k), 0, 4000, rel(x + Math.cos(a) * w, y + Math.sin(a) * w, z), new Vec3(0, 0, 1), 0.3f);
			}
		});
	}

	private static void home() {
		server(p -> { if (homeAt == 0 && com.projecthero.mod.shangchi.rings.Rings.onArms(p) == 10) { homeAt = (int) (p.level().getGameTime() - called); System.out.println("[HARNESS] all home after " + homeAt); } });
	}

	private static void style(ServerPlayer p, boolean wind) {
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
		if (ARTIST[0] != null) {
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		}
	}

	private static int ph0(int phase) {
		return phase > 2 ? 8 : 6;
	}

	/** A camera that stands still in the arena he is in now. */
	private static void look(double x, double y, double z, double lx, double ly, double lz) {
		mc.level.getEntitiesOfClass(com.projecthero.mod.shangchi.temple.TempleMaster.class, mc.player.getBoundingBox().inflate(90)).stream().filter(q -> q.mode() == 1).findFirst().ifPresent(m -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			mc.options.hideGui = true;
			camRel = null;
			camPos = m.middle().add(x, y, z);
			camLook = m.middle().add(lx, ly, lz);
		});
	}

	private static void watch(int phase) {
		if (phase == 3) {
			look(-13, 8, 13, 0, 0.5, 0);
		} else if (phase == 4) {
			look(-24, 15, 28, 0, -2, 0);
		} else {
			look(-15, 9, 15, 0, 0, 0);
		}
	}

	/** Goes up to the master and hits him, like somebody would. */
	private static void told(ServerPlayer p) {
		var s = com.projecthero.mod.shangchi.rings.Rings.peek(p);
		var c = s.shape(com.projecthero.mod.shangchi.rings.RingShape.STILTS);
		System.out.println(String.format("[HARNESS] stilts: %s rings, on the arms %d, %.2f above the ground", c == null ? "no" : "" + c.n(), s.onArms(), p.getY() - base.getY()));
	}

	private static long began, last;
	private static int was, hits;
	private static float lost;
	private static boolean skipped;

	/** On the server, every tick: what somebody without the rings does to him, key by key; and the times. */
	private static void kungFu(ServerPlayer p) {
		var m = MASTER[0].fighting();
		long now = p.server.overworld().getGameTime();
		if (now == last) {
			return;
		}
		last = now;
		lost += Math.max(0, p.getMaxHealth() - p.getHealth());
		p.setHealth(p.getMaxHealth());
		if (m.mode() != 1) {
			if (was == 5) {
				System.out.println(String.format("[HARNESS] phase 5: %.1f s, he took %.0f off the fighter", (now - began) / 20.0, lost));
				was = 0;
				if (only.equals("long_fight")) { System.out.println("[HARNESS] done"); Runtime.getRuntime().halt(0); }
			}
			return;
		}
		if (m.scene()) {
			if (was == m.phase() && was > 0 && began > 0) {
				System.out.println(String.format("[HARNESS] phase %d: %.1f s, he took %.0f off the fighter, health now %.0f of %.0f, pieces %d", was, (now - began) / 20.0, lost, m.getHealth(), m.getMaxHealth(), Integer.bitCount(m.alive())));
			}
			began = 0;
			com.projecthero.mod.shangchi.temple.MasterScenes.skip(p, new com.projecthero.mod.shangchi.network.MasterSkipPayload(m.getId()));
			return;
		}
		if (began == 0) {
			began = now;
			was = m.phase();
			lost = 0;
		}
		if ((now - began) % 200 == 199) {
			System.out.println(String.format("[HARNESS]   phase %d +%d s: health %.0f, pieces %d, %.1f blocks apart", m.phase(), (now - began + 1) / 20, m.getHealth(), Integer.bitCount(m.alive()), p.distanceTo(m)));
		}
		boolean near = p.distanceTo(m) < 3.6;
		long t = now % 2000;
		try {
			var key = Class.forName("com.projecthero.mod.shangchi.ShangMoves").getDeclaredMethod("key", ServerPlayer.class, com.projecthero.mod.hero.AbilitySlot.class, boolean.class, boolean.class);
			key.setAccessible(true);
			var S = com.projecthero.mod.hero.AbilitySlot.values();
			if (holdUntil > 0) { // the Iron Palm
				if (now >= holdUntil && near || now >= holdUntil + 30) { key.invoke(null, p, S[3], false, false); holdUntil = 0; }
			} else if (near && t < 3 ) {
				key.invoke(null, p, S[3], true, true);
			} else if (near && now >= palmAt) {
				key.invoke(null, p, S[3], true, false); holdUntil = now + 27; palmAt = now + 27 + 245;
			} else if (near && now >= kickAt) {
				key.invoke(null, p, S[1], true, false); key.invoke(null, p, S[1], false, false); kickAt = now + 105;
			} else if (near && now >= tossAt) {
				key.invoke(null, p, S[1], true, true); key.invoke(null, p, S[1], false, true); tossAt = now + 165;
			} else if (near && now % 7 == 0) {
				key.invoke(null, p, S[0], true, false); key.invoke(null, p, S[0], false, false);
			}
		} catch (ReflectiveOperationException e) {
			System.out.println("[HARNESS] FAILED " + e.getCause());
		}
	}

	private static long holdUntil, palmAt, kickAt, tossAt;

	private static void fight() {
		com.projecthero.mod.shangchi.temple.KungFuFoe m = mc.level.getEntitiesOfClass(com.projecthero.mod.shangchi.temple.KungFuFoe.class, mc.player.getBoundingBox().inflate(40)).stream().filter(q -> q.mode() == 1).findFirst().orElse(null);
		if (m == null || m.mode() != 1) {
			mc.options.keyUp.setDown(false);
			return;
		}
		Vec3 d = m.getEyePosition().subtract(mc.player.getEyePosition());
		mc.options.keyJump.setDown(false);
		if (m instanceof com.projecthero.mod.shangchi.temple.TempleMaster tm) {
			for (net.minecraft.nbt.Tag q : tm.court().getList("Waves", 10)) { // over the rings of light
				var c = (net.minecraft.nbt.CompoundTag) q;
				double r = (mc.level.getGameTime() - c.getInt("T") + 3) * com.projecthero.mod.shangchi.temple.TempleMaster.WAVE_SPEED;
				if (Math.abs(com.projecthero.mod.shangchi.temple.TempleMaster.at(c).subtract(mc.player.position()).horizontalDistance() - r) < 0.7) {
					mc.options.keyJump.setDown(true);
				}
			}
			if (tm.phase() == 4) {
				Vec3 mid = tm.middle(), me = mc.player.position();
				int on = com.projecthero.mod.shangchi.temple.MasterArena.pieceAt(mid, tm.alive(), me, 0.3), his = com.projecthero.mod.shangchi.temple.MasterArena.nearest(mid, tm.alive(), m.position(), -1);
				if (on != his) {
					var pad = com.projecthero.mod.shangchi.temple.MasterArena.pads(mid, tm.alive()).stream().filter(a -> a.from() == on)
							.min(java.util.Comparator.comparingDouble(a -> a.land().distanceToSqr(m.position()))).orElse(null);
					if (pad == null || !mc.player.onGround()) {
						mc.options.keyUp.setDown(false);
						return;
					}
					Vec3 w = pad.at().subtract(me);
					mc.player.setYRot((float) Math.toDegrees(Math.atan2(-w.x, w.z)));
					mc.player.setXRot(20);
					mc.options.keyUp.setDown(w.horizontalDistance() > 0.5);
					return;
				}
			}
		}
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
			GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), Integer.getInteger("shfilm.w", 854), Integer.getInteger("shfilm.h", 480));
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
		measure();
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
