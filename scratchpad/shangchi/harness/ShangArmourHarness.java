package com.projecthero.mod.client;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.lwjgl.glfw.GLFW;

import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.item.ShangOutfitItem;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS (not shipped, never in src): stills of Shang-Chi's two outfits. scratchpad/shangchi/armour.sh. Closes itself. */
public final class ShangArmourHarness implements ClientModInitializer {
	public static volatile Vec3 camPos, camLook;
	public static volatile PlayerSkin.Model model;
	public static volatile boolean ownLayer;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final List<Runnable> STEPS = new ArrayList<>();
	private static Minecraft mc;
	private static BlockPos base;
	private static File out;
	private static boolean created;
	private static int wait, ticks;
	/** Second line of the flag file: nothing = the outfits, fit = the rings on every kind of sleeve, host / join = the same on two real clients. */
	private static String mode = "";
	private static int film;

	@Override
	public void onInitializeClient() {
		try {
			String[] l = Files.readString(Path.of("sharmour.flag")).trim().split("\\R");
			out = new File(l[0].trim());
			mode = l.length > 1 ? l[1].trim() : "";
			out.mkdirs();
			if (mode.equals("host") || mode.equals("join")) {
				net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((m, over) -> cue(m.getString()));
			}
		} catch (Exception e) {
			return;
		}
		ClientTickEvents.END_CLIENT_TICK.register(ShangArmourHarness::tick);
		Thread wd = new Thread(() -> {
			try {
				Thread.sleep(420_000L);
			} catch (InterruptedException e) {
				return;
			}
			System.out.println("[HARNESS] watchdog");
			Runtime.getRuntime().halt(3);
		}, "sharmour-watchdog");
		wd.setDaemon(true);
		wd.start();
	}

	public static PlayerSkin skin(PlayerSkin s, String name) {
		if (mode.equals("host") || mode.equals("join")) { // the host wide, his friend thin
			model = name.equals("Pilot") ? PlayerSkin.Model.WIDE : PlayerSkin.Model.SLIM;
		}
		if (model == null) {
			return s;
		}
		String at = model == PlayerSkin.Model.SLIM ? "textures/entity/player/slim/alex.png" : "textures/entity/player/wide/steve.png";
		return new PlayerSkin(ownLayer ? ResourceLocation.fromNamespaceAndPath("projecthero", "textures/harness_" + (model == PlayerSkin.Model.SLIM ? "slim" : "wide") + ".png")
				: ResourceLocation.withDefaultNamespace(at), null, s.capeTexture(), s.elytraTexture(), model, true);
	}

	private static void server(Consumer<ServerPlayer> fn) {
		var s = mc.getSingleplayerServer();
		s.execute(() -> {
			try {
				fn.accept(s.getPlayerList().getPlayers().get(0));
			} catch (Throwable e) {
				e.printStackTrace(System.out);
			}
		});
	}

	private static void wear(net.minecraft.world.entity.LivingEntity e, Item... four) {
		for (int i = 0; i < 4; i++) {
			e.setItemSlot(SLOTS[i], four[i] == null ? ItemStack.EMPTY : new ItemStack(four[i]));
		}
	}

	private static final Item[] SET = { ShangOutfitItem.HEADBAND, ShangOutfitItem.JACKET, ShangOutfitItem.TROUSERS, ShangOutfitItem.SHOES },
			FILM = { null, ShangOutfitItem.FILM_TOP, ShangOutfitItem.FILM_TROUSERS, null };

	/** x to his right, z ahead of him; he looks north. */
	private static void cam(double x, double y, double z, double ly) {
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		camPos = new Vec3(base.getX() + 0.5 + x, base.getY() + y, base.getZ() + 0.5 - z);
		camLook = new Vec3(base.getX() + 0.5, base.getY() + ly, base.getZ() + 0.5);
	}

	private static void shot(String name) {
		STEPS.add(() -> {
			mc.getToasts().clear();
			mc.gui.getChat().clearMessages(false);
			Screenshot.grab(out, name + ".png", mc.getMainRenderTarget(), m -> {
			});
		});
	}

	private static void step(int then, Runnable r) {
		STEPS.add(r);
		for (int i = 0; i < then; i++) {
			STEPS.add(() -> {
			});
		}
	}

	private static void look(String name, Item[] what, PlayerSkin.Model m, boolean own) {
		step(12, () -> {
			model = m;
			ownLayer = own;
			mc.options.hideGui = true;
			server(p -> wear(p, what));
			mc.player.yBodyRot = mc.player.yBodyRotO = 180f;
			mc.player.setYRot(180f);
			cam(0, 1.15, 2.9, 0.98);
		});
		shot(name + "_front");
		step(3, () -> cam(2.9, 1.15, 0, 0.98));
		shot(name + "_side");
		step(3, () -> cam(0, 1.15, -2.9, 0.98));
		shot(name + "_back");
		step(3, () -> cam(1.7, 1.9, 1.9, 0.98));
		shot(name + "_angle");
		step(12, () -> {
			camPos = null;
			mc.options.hideGui = false; // (it hides the hands too)
			mc.options.setCameraType(CameraType.FIRST_PERSON);
		});
		shot(name + "_first_person");
	}

	private record Kit(String name, Item... four) {
	}

	private static List<Kit> kits() {
		return List.of(new Kit("none", null, null, null, null), new Kit("leather", null, Items.LEATHER_CHESTPLATE, null, null), new Kit("chain", null, Items.CHAINMAIL_CHESTPLATE, null, null),
				new Kit("iron", null, Items.IRON_CHESTPLATE, null, null), new Kit("gold", null, Items.GOLDEN_CHESTPLATE, null, null), new Kit("diamond", null, Items.DIAMOND_CHESTPLATE, null, null),
				new Kit("netherite", null, Items.NETHERITE_CHESTPLATE, null, null), new Kit("elytra", null, Items.ELYTRA, null, null), new Kit("set", SET), new Kit("film", FILM),
				new Kit("space", null, item("space_suit_chestplate"), null, null)); // (Viltrumite and Crimsonite can't be worn with a power)
	}

	private static Item item(String id) {
		Item i = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("projecthero", id));
		if (i == Items.AIR) {
			System.out.println("[HARNESS] no item " + id);
		}
		return i;
	}

	/** The forearms from close by. */
	private static void near(String name) {
		step(3, () -> cam(0, 1.0, 1.75, 0.95));
		shot(name + "_front");
		step(2, () -> cam(1.75, 1.0, 0.1, 0.95));
		shot(name + "_side");
		step(2, () -> cam(0, 1.0, -1.75, 0.95));
		shot(name + "_back");
	}

	private static void fit() {
		for (int s = 0; s < 4; s++) {
			var m = s % 2 == 0 ? PlayerSkin.Model.WIDE : PlayerSkin.Model.SLIM;
			boolean own = s >= 2;
			for (Kit k : kits()) {
				String name = (s % 2 == 0 ? "wide" : "slim") + (own ? "_layer_" : "_") + k.name;
				step(9, () -> {
					model = m;
					ownLayer = own;
					mc.options.hideGui = true;
					server(p -> {
						p.getInventory().clearContent();
						wear(p, k.four);
					});
					mc.player.yBodyRot = mc.player.yBodyRotO = 180f;
					mc.player.setYRot(180f);
				});
				near(name);
				if (k.name.matches("none|iron|set|film|space")) {
					step(4, () -> {
						camPos = null;
						mc.options.hideGui = false;
						mc.options.setCameraType(CameraType.FIRST_PERSON);
						com.projecthero.mod.client.ModKeyBindings.ABILITY_SLOTS[5].setDown(true); // the shield: both arms up in sight
					});
					step(5, () -> com.projecthero.mod.client.ModKeyBindings.ABILITY_SLOTS[5].setDown(false));
					step(16, () -> {
					});
					shot(name + "_first_person");
				}
			}
		}
		step(12, () -> {
			mc.options.hideGui = false;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.setScreen(new InventoryScreen(mc.player));
		});
		shot("inventory");
		STEPS.add(() -> {
			System.out.println("[HARNESS] done");
			mc.stop();
		});
	}

	/** Two clients: the host says what is next in the chat, both look at it with their own eyes. */
	private static void cue(String m) {
		if (!m.startsWith("FIT ")) {
			return;
		}
		String name = m.substring(4);
		if (name.equals("done")) {
			STEPS.add(() -> {
				System.out.println("[HARNESS] done");
				mc.stop();
			});
			return;
		}
		if (base == null) {
			base = BlockPos.containing(mc.level.players().stream().filter(p -> p.getGameProfile().getName().equals("Pilot")).findFirst().orElseThrow().position().add(0.6, 0, 0));
		}
		mc.options.hideGui = true;
		if (name.startsWith("fight")) {
			cam(0, 1.3, 3.4, 0.95);
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			for (int i = 0; i < 70; i++) {
				int k = i;
				STEPS.add(() -> {
					com.projecthero.mod.client.ModKeyBindings.ABILITY_SLOTS[1].setDown(k >= 4 && k < 6);
					Screenshot.grab(out, String.format("%s_%03d.png", name, k), mc.getMainRenderTarget(), q -> {
					});
				});
			}
			return;
		}
		step(10, () -> {
			ownLayer = false;
			mc.player.setYRot(180f);
		});
		step(3, () -> cam(0, 1.15, 2.2, 0.95));
		shot(name + "_front");
		step(3, () -> cam(0, 1.15, -2.2, 0.95));
		shot(name + "_back");
		step(3, () -> cam(2.4, 1.3, 1.2, 0.95));
		shot(name + "_side");
	}

	private static void host() {
		STEPS.add(() -> {
			var s = mc.getSingleplayerServer();
			s.setUsesAuthentication(false);
			s.setPvpAllowed(false); // (or their rings knock each other out of the picture)
			System.out.println("[HARNESS] open=" + s.publishServer(GameType.SURVIVAL, false, 25634));
		});
	}

	/** Once the friend is in: every kit on both of them, one after the other. */
	private static void both(int t) {
		var s = mc.getSingleplayerServer();
		if (s == null || film < 0 || s.getPlayerList().getPlayerCount() < 2) {
			return;
		}
		int k = film++;
		if (k == 60) {
			server(p -> {
				for (ServerPlayer q : s.getPlayerList().getPlayers()) {
					ShangChi.grant(q);
					ShangChi.giveRings(q);
					q.getInventory().clearContent();
					q.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 99999, 0, false, false));
					q.connection.teleport(base.getX() + 0.5 + (q == p ? -0.6 : 0.6), base.getY(), base.getZ() + 0.5, 180f, 0f);
				}
			});
		}
		List<Kit> all = Boolean.getBoolean("fit.fights") ? List.of() : kits();
		if (k >= 200 && (k - 200) % 45 == 0 && (k - 200) / 45 < all.size()) {
			Kit now = all.get((k - 200) / 45);
			server(p -> s.getPlayerList().getPlayers().forEach(q -> wear(q, now.four)));
			say(now.name);
		}
		int end = 200 + 45 * all.size();
		if (k == end || k == end + 110) {
			server(p -> s.getPlayerList().getPlayers().forEach(q -> {
				wear(q, null, k == end ? null : Items.IRON_CHESTPLATE, null, null);
				q.connection.teleport(base.getX() + 0.5 + (q == p ? -0.6 : 0.6), base.getY(), base.getZ() + 0.5, 180f, 0f);
			}));
			say(k == end ? "fight" : "fight_iron");
		}
		if (k == end + 220) {
			say("done");
			film = -1;
		}
	}

	private static void say(String what) {
		server(p -> p.getServer().getPlayerList().broadcastSystemMessage(net.minecraft.network.chat.Component.literal("FIT " + what), false));
	}

	private static void plan() {
		if (mode.equals("fit")) {
			fit();
			return;
		}
		if (mode.equals("host")) {
			host();
			return;
		}
		var wide = PlayerSkin.Model.WIDE;
		var slim = PlayerSkin.Model.SLIM;
		look("set_wide", SET, wide, false);
		look("film_wide", FILM, wide, false);
		look("set_slim", SET, slim, false);
		look("film_slim", FILM, slim, false);
		look("film_wide_own_layer", FILM, wide, true);
		look("film_slim_own_layer", FILM, slim, true);
		look("set_wide_own_layer", SET, wide, true);
		look("mix_film_top_set_rest", new Item[] { ShangOutfitItem.HEADBAND, ShangOutfitItem.FILM_TOP, ShangOutfitItem.FILM_TROUSERS, ShangOutfitItem.SHOES }, wide, false);
		look("film_iron_boots", new Item[] { null, ShangOutfitItem.FILM_TOP, ShangOutfitItem.FILM_TROUSERS, Items.IRON_BOOTS }, wide, false);
		// without the rings, sneaking
		step(12, () -> {
			model = wide;
			ownLayer = false;
			server(p -> wear(p, SET));
			mc.options.hideGui = true;
			mc.options.keyShift.setDown(true);
			cam(1.7, 1.7, 1.9, 0.8);
		});
		shot("set_sneaking");
		// armour stands
		step(15, () -> {
			mc.options.keyShift.setDown(false);
			server(p -> {
				for (int i = 0; i < 2; i++) {
					var a = EntityType.ARMOR_STAND.create(p.serverLevel());
					a.moveTo(base.getX() + 0.5 + (i == 0 ? -0.8 : 0.8), base.getY(), base.getZ() - 3.5, 0, 0);
					wear(a, i == 0 ? SET : FILM);
					p.serverLevel().addFreshEntity(a);
				}
			});
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			camPos = new Vec3(base.getX() + 0.5, base.getY() + 1.3, base.getZ() - 0.4);
			camLook = new Vec3(base.getX() + 0.5, base.getY() + 1.0, base.getZ() - 3.5);
			server(p -> p.connection.teleport(base.getX() + 0.5, base.getY(), base.getZ() + 6.5, 180f, 0f));
		});
		shot("armour_stands");
		// items and tooltips
		step(10, () -> {
			camPos = null;
			mc.options.hideGui = false;
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			server(p -> {
				p.getInventory().clearContent();
				for (Item i : SET) {
					p.getInventory().add(new ItemStack(i));
				}
				p.getInventory().add(new ItemStack(FILM[1]));
				p.getInventory().add(new ItemStack(FILM[2]));
				System.out.println("[HARNESS] names " + java.util.Arrays.stream(SET).map(i -> i.getDescription().getString()).toList());
			});
			mc.setScreen(new InventoryScreen(mc.player));
		});
		for (int k : new int[] { 1, 4 }) {
			step(4, () -> {
				double sc = mc.getWindow().getGuiScale();
				try { // the window has no focus: straight into the mouse
					for (String f : new String[] { "xpos", "ypos" }) {
						var q = net.minecraft.client.MouseHandler.class.getDeclaredField(f);
						q.setAccessible(true);
						q.setDouble(mc.mouseHandler, f.equals("xpos") ? ((mc.getWindow().getGuiScaledWidth() - 176) / 2 + 16 + k * 18) * sc : ((mc.getWindow().getGuiScaledHeight() - 166) / 2 + 150) * sc);
					}
				} catch (ReflectiveOperationException e) {
					e.printStackTrace(System.out);
				}
			});
			shot("tooltip_" + k);
		}
		STEPS.add(() -> {
			System.out.println("[HARNESS] done");
			mc.stop();
		});
	}

	private static void tick(Minecraft client) {
		mc = client;
		mc.options.pauseOnLostFocus = false;
		if (mc.level == null || mc.player == null) {
			if (!created && !mode.equals("join") && mc.getOverlay() == null && mc.screen instanceof TitleScreen && ++wait > 20) {
				created = true;
				GameRules rules = new GameRules();
				rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
				rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
				rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
				LevelSettings ls = new LevelSettings("SHARMOUR_" + System.currentTimeMillis() % 100000, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
				mc.createWorldOpenFlows().createFreshLevel(ls.levelName(), ls, new WorldOptions(4242L, false, false),
						reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
			}
			return;
		}
		int t = ++ticks;
		mc.particleEngine.setLevel(mc.level); // no particles in the pictures
		if (t == 10) {
			GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 720, 720);
		}
		if (t == 20) {
			mc.options.fov().set(50);
			mc.options.gamma().set(1.0);
			mc.options.fovEffectScale().set(0.0);
			mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
			mc.options.guiScale().set(2);
			mc.resizeDisplay();
			if (mode.equals("join")) {
				return;
			}
			server(p -> {
				p.serverLevel().setDayTime(5000L);
				base = p.blockPosition();
				for (BlockPos q : BlockPos.betweenClosed(base.offset(-7, -1, -7), base.offset(7, 9, 7))) {
					boolean wall = Math.abs(q.getX() - base.getX()) == 7 || Math.abs(q.getZ() - base.getZ()) == 7;
					p.serverLevel().setBlock(q, (q.getY() < base.getY() || wall ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.AIR).defaultBlockState(), 2 | 16);
				}
				ShangChi.grant(p);
				ShangChi.giveRings(p);
				p.getInventory().clearContent();
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 99999, 0, false, false));
				p.connection.teleport(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 180f, 0f);
			});
			plan();
		}
		if (mode.equals("host") && t > 220) {
			both(t);
		}
		if (t >= (mode.equals("join") ? 40 : 200) && !STEPS.isEmpty()) {
			STEPS.removeFirst().run();
		}
	}
}
