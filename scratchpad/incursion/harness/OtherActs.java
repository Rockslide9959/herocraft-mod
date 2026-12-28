package com.projecthero.mod.client;

import static com.projecthero.mod.client.IncursionFilm.*;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.incursion.other.OtherItems;
import com.projecthero.mod.incursion.other.OtherPlan;
import com.projecthero.mod.incursion.other.SuperiorEntity;
import com.projecthero.mod.incursion.other.WebTrap;

import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS: the other Earth (part 5): the way there, both answers, every move, the help, and what players get. */
final class OtherActs {
	private static volatile Vec3 roof;

	private static void me(String c) {
		server(p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c));
	}

	private static void told(String what) {
		server(p -> {
			IncursionState st = IncursionState.get(p.server);
			SuperiorEntity s = him(p);
			System.out.println("[HARNESS] " + what + ": " + p.level().dimension().location() + " " + BlockPos.containing(p.position()) + " answer " + st.answer + " down " + st.superiorDown + " scene " + Cinematics.scene(p) + " hp " + p.getHealth() + " him " + (s == null ? "none" : s.mood() + "/" + s.stage() + "/" + s.getHealth()));
		});
	}

	private static SuperiorEntity him(ServerPlayer p) {
		for (Entity e : p.serverLevel().getAllEntities()) {
			if (e instanceof SuperiorEntity s && s.isAlive()) {
				return s;
			}
		}
		return null;
	}

	private static void prepare() {
		at(20, () -> {
			own();
			mc.options.renderDistance().set(12);
			mc.options.broadcastOptions();
			cmd("gamerule doMobSpawning false");
			cmd("gamerule projectheroSpawnCallings false");
			server(p -> {
				IncursionState st = IncursionState.get(p.server);
				st.phase = IncursionState.Phase.COUNTDOWN;
				st.total = st.remaining = 4 * 24000;
				st.setDirty();
				p.setGameMode(GameType.SURVIVAL);
				roof = OtherEarth.plan(p.server).onRoof(0, 0, 0);
			});
		});
		at(40, () -> me("otherearth go"));
		at(200, () -> {
			told("arrived");
			shot("a1_arrival");
		});
	}

	private static void camera(double x, double y, double z, double lx, double ly, double lz) {
		mc.options.hideGui = true;
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		camPos = roof.add(x, y, z);
		camLook = roof.add(lx, ly, lz);
	}

	private static void toRoof() {
		at(5, () -> server(p -> p.teleportTo(p.serverLevel(), roof.x, roof.y, roof.z + 6, 180, 0)));
	}

	static void scenes() {
		prepare();
		at(5, () -> server(p -> {
			OtherPlan o = OtherEarth.plan(p.server);
			System.out.println("[HARNESS] roof " + o.roof + " lift " + o.liftLow + " to " + o.liftHigh);
			p.teleportTo(p.serverLevel(), o.liftLow.getX() + .5, o.liftLow.getY(), o.liftLow.getZ() + 4.5, 180, -20);
			cmd("otherearth yes");
		}));
		at(60, () -> shot("a2_lift"));
		at(5, () -> {
			server(p -> p.setGameMode(GameType.SPECTATOR));
			camera(24, 16, 34, 0, 2, 0);
		});
		at(80, () -> shot("a3_the_tower"));
		at(2, () -> camera(-5, 7, 9, -3.5, 9.5, -4));
		at(60, () -> shot("a4_the_sign"));
		at(2, () -> camera(0, 2, 12, 1, 22, -20));
		at(60, () -> shot("a5_our_earth"));
		at(2, () -> {
			own();
			mc.options.hideGui = false;
			server(p -> p.setGameMode(GameType.SURVIVAL));
			answer("yes", "s6a_he_helps", 11.7);
		});
		at(420, () -> {
			stop();
			told("after the yes");
		});
		at(30, () -> shot("a6_after_yes"));
		at(5, () -> answer("no", "s6b_he_refuses", 12.6));
		at(420, () -> {
			stop();
			told("after the no");
		});
		at(20, () -> mc.stop());
	}

	private static void answer(String how, String name, double secs) {
		server(p -> {
			com.projecthero.mod.incursion.IncursionConfig.get().superiorHelpsChance = how.equals("yes") ? 1 : 0;
			p.teleportTo(p.serverLevel(), roof.x + 5, roof.y, roof.z + 11, 180, 0);
		});
		me("otherearth ask");
		film(name, 1.5, 10);
	}

	private static void move(String name, int move, int stage, int len, double away, double... c) {
		at(4, () -> server(p -> {
			ServerLevel l = p.serverLevel();
			cmd("kill @e[type=projecthero:superior_web]");
			cmd("kill @e[type=projecthero:spider_bot]");
			WebTrap.free(p);
			p.stopRiding();
			p.removeAllEffects();
			p.setHealth(20);
			p.teleportTo(l, roof.x, roof.y, roof.z + 1, 180, 0);
			SuperiorEntity s = him(p);
			if (s == null) {
				s = SuperiorEntity.spawn(l, roof.add(0, 0, 1 - away), 0, 1, SuperiorEntity.FOE);
			}
			if (stage > s.stage()) {
				s.setHealth(s.getMaxHealth() * (stage == 2 ? .6f : .3f));
				if (move != SuperiorEntity.STAGE) {
					return;
				}
			}
			s.teleportTo(roof.x, roof.y, roof.z + 1 - away);
			s.setDeltaMovement(Vec3.ZERO);
			s.setYRot(0);
			s.yBodyRot = s.yHeadRot = 0;
			s.begin(l, move, p);
		}));
		at(1, () -> {
			camera(c[0], c[1], c[2], c[3], c[4], c[5]);
			film(name, 1, 14);
		});
		at(len, IncursionFilm::stop);
	}

	static void moves() {
		prepare();
		at(5, () -> {
			me("otherearth no");
			toRoofNow();
			heal = true;
		});
		at(120, () -> told("on the roof"));
		double[] side = { 6, 2, -.5, 0, 1.1, -.8 }, wide = { 9, 5, 4, 0, .8, -2.5 }, high = { 8, 9, 7, 0, 0, -1 };
		move("m01_strike", SuperiorEntity.STRIKE, 1, 36, 2.2, side);
		move("m02_zip_kick", SuperiorEntity.KICK, 1, 34, 8, wide);
		move("m03_uppercut", SuperiorEntity.UPPER, 1, 36, 2, side);
		move("m04_whip", SuperiorEntity.WHIP, 1, 30, 4, wide);
		move("m05_counter", SuperiorEntity.COUNTER, 1, 46, 3, side);
		move("m06_shots", SuperiorEntity.SHOTS, 1, 40, 7, wide);
		move("m07_bomb", SuperiorEntity.BOMB, 1, 40, 8, wide);
		move("m08_yank", SuperiorEntity.YANK, 1, 34, 8, wide);
		move("m09_hurl", SuperiorEntity.HURL, 1, 60, 2.4, side);
		move("m10_mines", SuperiorEntity.MINES, 1, 50, 7, high);
		move("m11_net", SuperiorEntity.NET, 1, 70, 8, wide);
		move("m12_blossom", SuperiorEntity.BLOSSOM, 1, 60, 5, wide);
		move("m13_hide", SuperiorEntity.HIDE, 1, 100, 6, wide);
		move("m14_web_wall", SuperiorEntity.GUARD, 1, 56, 4, side);
		move("m20_arms_out", SuperiorEntity.STAGE, 2, 60, 5, -3, 1.6, .5, 0, 1.4, -4);
		move("m21_slash", SuperiorEntity.SLASH, 2, 40, 3, side);
		move("m22_skewer", SuperiorEntity.SKEWER, 2, 96, 6, wide);
		move("m23_grab", SuperiorEntity.GRAB, 2, 84, 3.6, side);
		move("m24_guard", SuperiorEntity.GUARD, 2, 56, 3.4, side);
		move("m25_bots", SuperiorEntity.BOTS, 2, 110, 7, wide);
		move("m26_jammer", SuperiorEntity.JAM, 2, 56, 5, high);
		at(5, () -> server(p -> {
			SuperiorEntity s = him(p);
			s.setHealth(s.getMaxHealth() * .3f);
		}));
		at(70, () -> {
			camera(6, 2.4, 3, 0, 1.2, -1);
			film("m30_dodges_and_arms_break", 1, 14);
		});
		for (int i = 0; i < 40; i++) {
			at(8, () -> server(p -> {
				SuperiorEntity s = him(p);
				if (s != null && s.mood() == SuperiorEntity.FOE) {
					if (s.distanceTo(p) > 4) {
						s.teleportTo(p.getX(), p.getY(), p.getZ() - 2.4);
					}
					s.hurt(p.damageSources().playerAttack(p), 60);
				}
			}));
		}
		at(4, () -> {
			stop();
			told("after 40 blows");
		});
		at(4, () -> film("m31_beaten", 1, 14));
		at(1, () -> server(p -> {
			for (int i = 0; i < 60; i++) {
				SuperiorEntity s = him(p);
				if (s != null && s.mood() == SuperiorEntity.FOE) {
					s.setHealth(2);
					s.invulnerableTime = 0;
					s.hurt(p.damageSources().source(net.minecraft.world.damagesource.DamageTypes.EXPLOSION, p), 90);
				}
			}
		}));
		at(60, () -> {
			stop();
			told("beaten");
			own();
			mc.options.hideGui = false;
		});
		at(20, () -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
		at(10, () -> shot("m32_reward"));
		at(4, () -> mc.setScreen(null));
		at(10, () -> mc.stop());
	}

	private static void toRoofNow() {
		server(p -> p.teleportTo(p.serverLevel(), roof.x, roof.y, roof.z + 6, 180, 0));
	}

	/** Suit and arms on a player, the arms at work, the web bar, the help, and thrown out for a deadly blow. */
	static void gear() {
		prepare();
		at(5, () -> {
			me("otherearth yes");
			toRoofNow();
			heal = true;
			server(p -> {
				p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(OtherItems.MASK));
				p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(OtherItems.TOP));
				p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(OtherItems.LEGS));
				p.setItemSlot(EquipmentSlot.FEET, new ItemStack(OtherItems.BOOTS));
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(OtherItems.ARMS));
			});
		});
		at(80, () -> {
			server(p -> p.getMainHandItem().use(p.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND));
			server(p -> p.getInventory().selected = 1);
			server(p -> p.teleportTo(p.serverLevel(), roof.x, roof.y, roof.z, 180, 0));
			camera(1.6, 1.7, -2.6, 0, 1.1, 0);
		});
		at(30, () -> shot("g1_suit_front"));
		at(2, () -> camera(1.6, 1.7, 2.6, 0, 1.1, 0));
		at(20, () -> shot("g2_folded_arms"));
		at(2, () -> {
			camera(4.5, 2.4, 3.5, 0, 1.1, -.6);
			film("g3_arms_stab", 1, 14);
			server(p -> {
				for (int i = 0; i < 3; i++) {
					var z = EntityType.HUSK.create(p.serverLevel());
					z.moveTo(roof.x - 2 + i * 2, roof.y, roof.z - 5, 0, 0);
					z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
					p.serverLevel().addFreshEntity(z);
				}
			});
		});
		at(160, IncursionFilm::stop);
		at(4, () -> {
			camera(9, 6, 9, 0, .8, -3);
			film("g4_he_helps", 1, 14);
			server(p -> {
				for (int i = 0; i < 6; i++) {
					var z = EntityType.VINDICATOR.create(p.serverLevel());
					z.moveTo(roof.x - 5 + i * 2, roof.y, roof.z - 8, 0, 0);
					p.serverLevel().addFreshEntity(z);
				}
			});
		});
		at(260, () -> {
			stop();
			told("with his help");
			cmd("kill @e[type=vindicator]");
		});
		at(4, () -> {
			own();
			mc.options.hideGui = false;
			server(p -> WebTrap.wrap(p, () -> System.out.println("[HARNESS] lost the bar")));
		});
		at(12, () -> shot("g5_web_bar"));
		at(4, () -> camera(1.8, 1.6, -3, 0, 1, 0));
		at(8, () -> shot("g6_caught"));
		at(4, () -> {
			own();
			mc.options.hideGui = false;
			heal = false;
			server(p -> WebTrap.free(p));
			me("otherearth no");
		});
		at(80, () -> server(p -> {
			SuperiorEntity s = him(p);
			System.out.println("[HARNESS] deadly blow, him " + (s != null));
			p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
			p.setHealth(1);
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().fellOutOfWorld(), 0);
			p.hurt(p.damageSources().mobAttack(s), 400);
		}));
		at(30, () -> {
			told("thrown out");
			server(p -> System.out.println("[HARNESS] diamonds " + p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND)));
			shot("g7_thrown_out");
		});
		at(10, () -> {
			server(p -> {
				ServerLevel sp = p.server.getLevel(com.projecthero.mod.space.SpaceDimensions.SPACE);
				p.setGameMode(GameType.CREATIVE);
				p.getAbilities().flying = true;
				p.onUpdateAbilities();
				Vec3 c = OtherEarth.IN_SPACE;
				p.teleportTo(sp, c.x, c.y, c.z + OtherEarth.RADIUS + 150, 180, 0);
			});
			mc.options.hideGui = true;
		});
		at(100, () -> shot("g8_in_space"));
		at(4, () -> server(p -> p.teleportTo(p.serverLevel(), OtherEarth.IN_SPACE.x, OtherEarth.IN_SPACE.y, OtherEarth.IN_SPACE.z + OtherEarth.RADIUS - 6, 180, 0)));
		at(80, () -> told("flown in"));
		at(5, () -> mc.stop());
	}
}
