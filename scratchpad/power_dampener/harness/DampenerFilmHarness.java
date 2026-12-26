// TEMP-HARNESS (v0.18.11 Power Dampener + Power Cuffs films). Run with scratchpad/power_dampener/play.sh; run/dampener.flag = "<out dir>\n<clip regex>".
// Closes itself; a watchdog halts the JVM after 9 minutes.
package com.projecthero.mod.client;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.projecthero.mod.dampener.Cuffs;
import com.projecthero.mod.dampener.DampenerBlock;
import com.projecthero.mod.dampener.DampenerBlockEntity;
import com.projecthero.mod.dampener.DampenerFields;
import com.projecthero.mod.dampener.Dampeners;
import com.projecthero.mod.hulk.Hulk;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;

import org.lwjgl.glfw.GLFW;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArmorItem;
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

public final class DampenerFilmHarness implements ClientModInitializer {
	public static volatile Vec3 camPos, camLook;
	public static volatile boolean follow;
	private static final Map<Integer, List<Runnable>> AT = new HashMap<>();
	private static final int LEN_GAP = 25;
	private static File out, rec;
	private static String want = ".*";
	private static int recN, waitTicks, inWorld;
	private static boolean created;
	private static BlockPos base;
	private static ServerPlayer other;
	private static boolean otherWalks;
	private static Mob thug;

	@Override
	public void onInitializeClient() {
		Path flag = Path.of("dampener.flag");
		if (!Files.exists(flag)) {
			return;
		}
		try {
			String[] l = Files.readString(flag).trim().split("\\R");
			out = new File(l[0].trim());
			want = l.length > 1 ? l[1].trim() : want;
			Files.delete(flag);
		} catch (Exception e) {
			return;
		}
		out.mkdirs();
		ClientTickEvents.END_CLIENT_TICK.register(DampenerFilmHarness::tick);
		HudRenderCallback.EVENT.register((g, delta) -> { // last of all: the picture with the whole HUD
			if (rec != null && recN < 900) {
				g.flush();
				Screenshot.grab(rec, String.format("f%04d.png", recN++), Minecraft.getInstance().getMainRenderTarget(), m -> {
				});
			}
		});
		Thread dog = new Thread(() -> {
			try {
				Thread.sleep(540_000L);
			} catch (InterruptedException e) {
				return;
			}
			Runtime.getRuntime().halt(3);
		}, "dampener-watchdog");
		dog.setDaemon(true);
		dog.start();
	}

	private static void server(Consumer<ServerPlayer> fn) {
		MinecraftServer srv = Minecraft.getInstance().getSingleplayerServer();
		if (srv != null) {
			srv.execute(() -> {
				try {
					fn.accept(srv.getPlayerList().getPlayers().get(0));
				} catch (Throwable e) {
					System.out.println("[HARNESS] error " + e);
					e.printStackTrace();
				}
			});
		}
	}

	private static void at(int t, Runnable r) {
		AT.computeIfAbsent(t, k -> new ArrayList<>()).add(r);
	}

	private static void on(int t, Consumer<ServerPlayer> fn) {
		at(t, () -> server(fn));
	}

	private static void shot(String name) {
		Screenshot.grab(out, name + ".png", Minecraft.getInstance().getMainRenderTarget(), m -> {
		});
	}

	private static Vec3 b(double x, double y, double z) {
		return new Vec3(base.getX() + 0.5 + x, base.getY() + y, base.getZ() + 0.5 + z);
	}

	private static void cam(Vec3 pos, Vec3 look, boolean with) {
		camPos = pos;
		camLook = look;
		follow = with;
		Minecraft.getInstance().options.setCameraType(pos == null ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
	}

	private static void put(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
		Vec3 v = b(x, y, z);
		p.connection.teleport(v.x, v.y, v.z, yaw, pitch);
		p.setYHeadRot(yaw);
	}

	/** Everything back to nothing: powers, items, machines, mobs. */
	private static void clear(ServerPlayer p) {
		Cuffs.off(p, false, null);
		com.projecthero.mod.hero.HeroTiers.wipeAll(p);
		p.getInventory().clearContent();
		p.setHealth(p.getMaxHealth());
		p.removeAllEffects();
		p.getAbilities().flying = false;
		p.onUpdateAbilities();
		for (BlockPos q : BlockPos.betweenClosed(base.offset(-6, 0, -34), base.offset(12, 5, 12))) {
			if (!p.level().getBlockState(q).isAir()) {
				p.level().setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
			}
		}
		p.serverLevel().getAllEntities().forEach(e -> {
			if (!(e instanceof ServerPlayer)) {
				e.discard();
			}
		});
		otherWalks = false;
		if (other != null) {
			Cuffs.off(other, false, null);
			other.moveTo(base.getX() + 200, base.getY(), base.getZ(), 0f, 0f);
		}
	}

	private static DampenerBlockEntity machine(ServerPlayer p, int x, int z, boolean large, boolean run) {
		BlockPos at = base.offset(x, 0, z);
		p.level().setBlockAndUpdate(at, (large ? Dampeners.LARGE : Dampeners.SMALL).defaultBlockState().setValue(DampenerBlock.FACING, Direction.SOUTH));
		DampenerBlockEntity be = (DampenerBlockEntity) p.level().getBlockEntity(at);
		be.setItem(0, new ItemStack(Items.REDSTONE_BLOCK, 16));
		be.flip(run);
		return be;
	}

	private static ServerPlayer friend(ServerPlayer p, double x, double z, float yaw) {
		if (other == null) {
			var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
					new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("other".getBytes()), "Other"), false);
			other = new ServerPlayer(p.server, p.serverLevel(), cookie.gameProfile(), cookie.clientInformation());
			var conn = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
			new io.netty.channel.embedded.EmbeddedChannel(conn);
			p.server.getPlayerList().placeNewPlayer(conn, other, cookie);
			other.setGameMode(GameType.SURVIVAL);
		}
		Vec3 v = b(x, 0, z);
		other.moveTo(v.x, v.y, v.z, yaw, 0f);
		other.setYHeadRot(yaw);
		other.setYBodyRot(yaw);
		other.setHealth(other.getMaxHealth());
		return other;
	}

	/** One clip: its set-up, then {@code body} on its own clock, {@code len} ticks recorded. Returns when the next may start. */
	private static int clip(int t, String name, int len, int settle, Runnable setup, Consumer<Integer> body) {
		if (!name.matches(want)) {
			return t;
		}
		on(t, DampenerFilmHarness::clear);
		at(t + 3, setup);
		body.accept(t + settle);
		at(t + settle, () -> {
			System.out.println("[HARNESS] clip " + name);
			Minecraft.getInstance().gui.getChat().clearMessages(false);
			recN = 0;
			rec = new File(out, name);
			rec.mkdirs();
		});
		at(t + settle + len, () -> {
			rec = null;
			Minecraft mc = Minecraft.getInstance();
			for (KeyMapping k : new KeyMapping[] { mc.options.keyUp, mc.options.keyDown, mc.options.keyUse, mc.options.keyJump, mc.options.keyShift }) {
				k.setDown(false);
			}
			if (mc.screen != null) {
				mc.player.closeContainer();
			}
		});
		return t + settle + len + LEN_GAP;
	}

	private static void plan() {
		Minecraft mc = Minecraft.getInstance();
		int t = 10;
		t = clip(t, "1_place_and_switch_on", 200, 25, () -> {
			cam(null, null, false);
			server(p -> {
				put(p, 0, 0, 0, 180f, 35f);
				p.getInventory().setItem(0, new ItemStack(Dampeners.SMALL_ITEM));
				p.getInventory().setItem(1, new ItemStack(Items.REDSTONE_BLOCK, 8));
				p.getInventory().selected = 0;
				p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
			});
		}, s -> {
			at(s + 15, () -> KeyMapping.click(((com.mojang.blaze3d.platform.InputConstants.Key) key(mc.options.keyUse))));
			on(s + 40, p -> { // the redstone goes in, as from his hand
				BlockPos at = near(p);
				((DampenerBlockEntity) p.level().getBlockEntity(at)).setItem(0, new ItemStack(Items.REDSTONE_BLOCK, 8));
				p.getInventory().setItem(1, ItemStack.EMPTY);
			});
			at(s + 45, () -> KeyMapping.click(key(mc.options.keyUse)));
			at(s + 70, () -> shot("menu_off"));
			at(s + 80, () -> mc.gameMode.handleInventoryButtonClick(mc.player.containerMenu.containerId, 0));
			at(s + 100, () -> shot("menu_on"));
			at(s + 115, () -> mc.player.closeContainer());
			at(s + 125, () -> cam(b(2.2, 2.0, 0.6), b(0, 0.6, -2), false));
		});
		t = clip(t, "2_the_edge", 190, 25, () -> {
			cam(null, null, false);
			server(p -> {
				machine(p, 0, -31, false, true);
				put(p, 0, 0, 5, 155f, 6f);
			});
		}, s -> {
			at(s + 10, () -> mc.options.keyUp.setDown(true));
			at(s + 75, () -> shot("edge_first_person"));
			at(s + 125, () -> mc.options.keyUp.setDown(false));
			at(s + 150, () -> shot("inside_hud"));
		});
		t = clip(t, "3_hulk_walks_in_and_out", 270, 45, () -> {
			cam(new Vec3(9, 2.6, 3.5), new Vec3(0, 1.5, -1), true);
			server(p -> {
				machine(p, 0, -31, false, true);
				put(p, 0, 0, 3, 180f, 0f);
				Hulk.grant(p);
				Hulk.transform(p, false);
			});
		}, s -> {
			at(s + 10, () -> mc.options.keyUp.setDown(true));
			at(s + 95, () -> mc.options.keyUp.setDown(false));
			at(s + 125, () -> mc.options.keyDown.setDown(true));
			at(s + 185, () -> mc.options.keyDown.setDown(false));
			on(s + 200, p -> Hulk.transform(p, false));
		});
		t = clip(t, "4_super_saiyan_floats_down", 170, 35, () -> {
			cam(new Vec3(9, 2.4, 3), new Vec3(0, 0.8, -1), true);
			server(p -> {
				machine(p, 0, -31, false, true);
				put(p, 0, 11, 6, 180f, 0f);
				Saiyan.grant(p);
				p.connection.send(new net.minecraft.network.protocol.game.ClientboundClearTitlesPacket(true));
				SaiyanForms.set(p, SaiyanForm.SSJ_FULL);
				com.projecthero.mod.saiyan.SaiyanFlight.start(p);
			});
		}, s -> {
			at(s + 8, () -> mc.options.keyUp.setDown(true));
			at(s + 60, () -> mc.options.keyUp.setDown(false));
			at(s + 60, () -> System.out.println("[HARNESS] saiyan at " + mc.player.position() + " base " + base));
		});
		t = clip(t, "5_iron_man_is_weakened", 190, 45, () -> {
			cam(new Vec3(8.5, 2.4, 3), new Vec3(0, 0.9, -1), true);
			server(p -> {
				machine(p, 0, -31, false, true);
				put(p, 0, 4, 6, 180f, 0f);
				TonyStark.grant(p);
				EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
				ArmorItem.Type[] types = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
				for (int i = 0; i < 4; i++) {
					p.setItemSlot(slots[i], new ItemStack(IronManItems.armor("mark_6", types[i])));
				}
				TonyStark.setActiveSuit(p, "mark_6");
				IronManEnergy.setIntegrity(p, "mark_6", IronManEnergy.maxIntegrity("mark_6"));
				IronManEnergy.setEnergy(p, "mark_6", IronManEnergy.capacity("mark_6"));
				IronManFlight.setFlying(p, true);
			});
		}, s -> {
			on(s, p -> IronManFlight.setFlying(p, true));
			at(s + 8, () -> mc.options.keyUp.setDown(true));
			at(s + 85, () -> mc.options.keyUp.setDown(false));
			on(s + 105, p -> com.projecthero.mod.hero.AbilityRouter.handleInput(p, 1, true));
			on(s + 112, p -> com.projecthero.mod.hero.AbilityRouter.handleInput(p, 1, false));
			on(s + 130, p -> IronManFlight.setFlying(p, true)); // tries to take off: nothing
		});
		t = clip(t, "6_broken_from_outside", 130, 60, () -> {
			cam(b(3.4, 2.4, 3.2), b(0, 0.9, -1), false);
			server(p -> {
				machine(p, 0, -1, false, true).hit(32, null);
				put(p, 6, 0, 8, 150f, 0f);
			});
		}, s -> {
			for (int i = 0; i < 7; i++) {
				on(s + 25 + i * 11, p -> {
					Vec3 f = b(-9, 3.2, 9);
					Arrow a = new Arrow(p.level(), f.x, f.y, f.z, new ItemStack(Items.ARROW), null);
					Vec3 to = b(0, 0.5, -1).subtract(f);
					a.shoot(to.x, to.y + 0.5, to.z, 2.9f, 0f);
					a.setCritArrow(true);
					p.level().addFreshEntity(a);
				});
			}
		});
		t = clip(t, "7_cuffing_and_leading", 260, 25, () -> {
			cam(b(5.5, 2.6, 2.2), b(0, 1.1, -2.2), false);
			server(p -> {
				put(p, 0, 0, 0, 180f, 8f);
				p.getInventory().setItem(0, new ItemStack(Dampeners.CUFFS));
				friend(p, 0, -2.2, 0f).setHealth(5f);
				otherWalks = true;
			});
		}, s -> {
			at(s + 12, () -> mc.options.keyUse.setDown(true));
			at(s + 14, () -> KeyMapping.click(key(mc.options.keyUse)));
			on(s + 11, p -> other.setHealth(5f)); // beaten right now: a full stomach would heal them while the scene settles
			at(s + 66, () -> mc.options.keyUse.setDown(false));
			at(s + 85, () -> KeyMapping.click(key(mc.options.keyUse)));
			on(s + 95, p -> System.out.println("[HARNESS] cuffed " + (Cuffs.worn(other) != null) + " led " + (Cuffs.leader(other) == p)));
			at(s + 100, () -> cam(new Vec3(5.5, 2.8, 3), new Vec3(0, 1, 1.4), true));
			at(s + 105, () -> mc.options.keyDown.setDown(true));
			at(s + 230, () -> mc.options.keyDown.setDown(false));
		});
		t = clip(t, "8_struggling_free", 170, 210, () -> {
			cam(new Vec3(1.4, 1.7, -3.0), new Vec3(0, 1.1, 0), true);
			server(p -> {
				put(p, 0, 0, 0, 180f, 0f);
				Cuffs.put(friend(p, 3, 2, 90f), p);
			});
		}, s -> {
			for (int i = 0; i < 95; i++) {
				at(s - 200 + i * 4, () -> KeyMapping.click(key(mc.options.keyJump)));
			}
			at(s + 40, () -> shot("struggle_hud"));
		});
		t = clip(t, "9_handing_in_a_criminal", 250, 25, () -> {
			cam(b(6.5, 3, 1), b(0, 1.1, -1), false);
			server(p -> {
				put(p, 0, 0, 0, 180f, 8f);
				p.getInventory().setItem(0, new ItemStack(Dampeners.CUFFS));
				p.level().setBlockAndUpdate(base.offset(0, 0, 9), com.projecthero.mod.city.CityBlocks.PRECINCT_DESK.defaultBlockState());
				thug = com.projecthero.mod.syndicate.SyndicateEntityTypes.THUG.create(p.serverLevel());
				Vec3 v = b(0, 0, -2.2);
				thug.moveTo(v.x, v.y, v.z, 0f, 0f);
				thug.setNoAi(true);
				thug.setHealth(thug.getMaxHealth() * 0.2f);
				p.serverLevel().addFreshEntity(thug);
			});
		}, s -> {
			at(s + 12, () -> mc.options.keyUse.setDown(true));
			at(s + 14, () -> KeyMapping.click(key(mc.options.keyUse)));
			at(s + 60, () -> mc.options.keyUse.setDown(false));
			on(s + 62, p -> thug.setNoAi(false));
			at(s + 80, () -> cam(new Vec3(6, 3, 1), new Vec3(0, 1.1, 0), true));
			at(s + 85, () -> mc.options.keyDown.setDown(true));
			at(s + 175, () -> mc.options.keyDown.setDown(false));
			on(s + 240, p -> System.out.println("[HARNESS] emeralds " + p.getInventory().countItem(Items.EMERALD) + " gone " + thug.isRemoved()));
		});
		if ("guide".matches(want)) { // the Guidebook's pages and the tooltips
			at(t, () -> {
				try {
					var s = new com.projecthero.mod.client.gui.HeroPackGuideScreen();
					Minecraft.getInstance().setScreen(s);
					var m = s.getClass().getDeclaredMethod("openChapter", int.class, int.class);
					m.setAccessible(true);
					m.invoke(s, com.projecthero.mod.hero.guide.HeroPackGuide.dampenerChapterIndex(), -1);
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
			});
			for (int i = 0; i < 9; i++) {
				int n = i;
				at(t + 15 + i * 8, () -> shot("guide_" + n));
				at(t + 18 + i * 8, () -> Minecraft.getInstance().screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT, 0, 0));
			}
			t += 100;
			int k = 0;
			for (var item : List.of(Dampeners.SMALL_ITEM, Dampeners.LARGE_ITEM, Dampeners.CUFFS, Dampeners.KEY)) {
				String name = "tooltip_" + k++;
				at(t, () -> Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.empty()) {
					@Override
					public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float d) {
						super.render(g, mx, my, d);
						g.renderItem(new ItemStack(item), 60, 60);
						g.renderTooltip(font, new ItemStack(item), 80, 70);
					}
				}));
				at(t + 6, () -> shot(name));
				t += 10;
			}
		}
		at(t + 5, () -> {
			System.out.println("[HARNESS] done");
			Runtime.getRuntime().halt(0);
		});
		System.out.println("[HARNESS] plan " + t + " ticks");
	}

	private static com.mojang.blaze3d.platform.InputConstants.Key key(KeyMapping k) {
		return com.mojang.blaze3d.platform.InputConstants.getKey(k.saveString());
	}

	private static BlockPos near(ServerPlayer p) {
		for (BlockPos q : BlockPos.betweenClosed(p.blockPosition().offset(-4, -1, -4), p.blockPosition().offset(4, 2, 4))) {
			if (p.level().getBlockState(q).getBlock() instanceof DampenerBlock) {
				return q.immutable();
			}
		}
		throw new IllegalStateException("no machine placed");
	}

	private static void tick(Minecraft mc) {
		mc.options.pauseOnLostFocus = false;
		if (mc.level == null || mc.player == null) {
			waitTicks++;
			if (!created && mc.getOverlay() == null && mc.screen instanceof TitleScreen && waitTicks > 40) {
				created = true;
				mc.execute(DampenerFilmHarness::world);
			}
			return;
		}
		int t = ++inWorld;
		if (t == 10) {
			GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 854, 480);
			mc.options.fovEffectScale().set(0.0);
			mc.options.bobView().set(false);
			mc.options.guiScale().set(2);
			mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
			mc.resizeDisplay();
			server(p -> {
				p.serverLevel().setDayTime(6000L);
				p.server.setDifficulty(Difficulty.NORMAL, true);
				p.setGameMode(GameType.SURVIVAL);
				base = p.blockPosition();
			});
		}
		if (t < 80 || base == null) {
			return;
		}
		int s = t - 80;
		if (s == 0) {
			plan();
		}
		mc.getToasts().clear();
		if (other != null) {
			server(p -> { // nobody else moves him: his client would
				other.doTick();
				if (otherWalks) {
					Vec3 v = other.getDeltaMovement();
					other.move(MoverType.SELF, new Vec3(v.x, v.y - 0.08, v.z));
					other.setDeltaMovement(v.x * 0.5, other.onGround() ? 0 : (v.y - 0.08) * 0.98, v.z * 0.5);
					if (Cuffs.leader(other) != null) {
						Vec3 d = p.position().subtract(other.position());
						float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
						other.setYRot(yaw);
						other.setYHeadRot(yaw);
					}
				}
			});
		}
		List<Runnable> todo = AT.remove(s);
		if (todo != null) {
			for (Runnable r : todo) {
				try {
					r.run();
				} catch (Throwable e) {
					System.out.println("[HARNESS] step failed " + e);
					e.printStackTrace();
				}
			}
		}
	}

	private static void world() {
		Minecraft mc = Minecraft.getInstance();
		GameRules rules = new GameRules();
		rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
		rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
		rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
		rules.getRule(com.projecthero.mod.calling.SpawnCallings.RULE).set(false, null);
		LevelSettings st = new LevelSettings("DAMPENER_" + System.currentTimeMillis() % 100000, GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules,
				WorldDataConfiguration.DEFAULT);
		mc.createWorldOpenFlows().createFreshLevel(st.levelName(), st, new WorldOptions(424242L, false, false),
				reg -> reg.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
	}
}
