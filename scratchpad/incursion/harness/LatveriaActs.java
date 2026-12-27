package com.projecthero.mod.client;

import static com.projecthero.mod.client.IncursionFilm.*;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.entity.DoombotCaptainEntity;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.latveria.Latveria;
import com.projecthero.mod.incursion.latveria.LatveriaDefence;
import com.projecthero.mod.incursion.latveria.LatveriaScenes;
import com.projecthero.mod.incursion.latveria.LatveriaSite;

import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS: Latveria's scenes, fights and the whole defence played through. */
final class LatveriaActs {
	private static Vec3 hill = Vec3.ZERO;

	private static void prepare() {
		at(20, () -> {
			own();
			mc.options.renderDistance().set(16);
			mc.options.simulationDistance().set(8);
			cmd("gamerule doMobSpawning false");
			cmd("gamerule doDaylightCycle false");
			cmd("gamerule doWeatherCycle false");
			cmd("time set 2500");
		});
	}

	private static <T extends Entity> T find(ServerLevel l, Class<T> type) {
		for (Entity e : l.getAllEntities()) {
			if (type.isInstance(e) && e.isAlive()) {
				return type.cast(e);
			}
		}
		return null;
	}

	private static void toHill() {
		at(10, () -> server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			hill = Latveria.at(l, Latveria.HILL);
			p.teleportTo(l, hill.x, hill.y, hill.z, 180, 0);
		}));
	}

	static void scenes() {
		prepare();
		at(100, () -> film("s2_an_earth_in_the_sky", 1.5, 10));
		at(4, () -> server(p -> Cinematics.play(p, LatveriaScenes.SKY, p.position(), 60, p.position(), 0, null, null)));
		at(170, IncursionFilm::stop);
		at(10, () -> server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			hill = Latveria.at(l, Latveria.HILL);
			p.setGameMode(GameType.SPECTATOR);
			p.teleportTo(l, hill.x, hill.y + 12, hill.z, 180, 0);
		}));
		at(1200, () -> film("s3_first_step_into_latveria", 1.5, 10));
		at(4, () -> server(p -> {
			heal = true;
			p.teleportTo((ServerLevel) p.level(), hill.x, hill.y, hill.z, 180, 0);
			p.setGameMode(GameType.SURVIVAL);
		}));
		at(260, IncursionFilm::stop);
		at(5, () -> film("s4_doom_comes_himself", 1.5, 10));
		at(2, () -> server(p -> LatveriaDefence.force((ServerLevel) p.level(), LatveriaDefence.Step.DOOM)));
		at(350, IncursionFilm::stop);
		at(5, () -> film("s14_doom_falls", 1.5, 10));
		at(2, () -> server(p -> {
			IncursionDoomEntity d = find((ServerLevel) p.level(), IncursionDoomEntity.class);
			System.out.println("[HARNESS] doom there " + (d != null));
			if (d != null) {
				d.setHealth(1);
				d.begin((ServerLevel) p.level(), IncursionDoomEntity.OPEN, p);
				d.invulnerableTime = 0;
				d.hurt(p.damageSources().playerAttack(p), 50);
			}
		}));
		at(300, () -> {
			stop();
			server(p -> System.out.println("[HARNESS] trophy " + p.getInventory().contains(IncursionItems.TROPHY_ITEM.getDefaultInstance()) + " step " + LatveriaDefence.step()));
		});
		at(5, () -> film("s5_thrown_out", 1.5, 10));
		at(2, () -> server(p -> {
			System.out.println("[HARNESS] from " + p.position());
			LatveriaDefence.thrown(p);
		}));
		at(170, () -> {
			stop();
			server(p -> System.out.println("[HARNESS] thrown to " + p.position() + " health " + p.getHealth() + " hunted " + p.getAttachedOrElse(LatveriaDefence.HUNTED, 0)));
		});
		at(20, () -> mc.stop());
	}

	private static void camera(double x, double y, double z, double lx, double ly, double lz) {
		mc.options.hideGui = true;
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		camPos = hill.add(x, y, z);
		camLook = hill.add(lx, ly, lz);
	}

	private static void move(String name, int move, int len, double away, double[] c) {
		at(6, () -> server(p -> {
			ServerLevel l = (ServerLevel) p.level();
			IncursionDoomEntity d = find(l, IncursionDoomEntity.class);
			p.teleportTo(l, hill.x, hill.y, hill.z, 180, 0);
			if (d == null) {
				d = IncursionDoomEntity.spawn(l, hill.add(0, 0, -away), 0, 1, null);
			}
			d.setHealth(d.getMaxHealth());
			d.begin(l, IncursionDoomEntity.CATCH, p); // holds him still
			d.teleportTo(hill.x, hill.y, hill.z - away);
			d.setYRot(0);
		}));
		at(8, () -> {
			camera(c[0], c[1], c[2], c[3], c[4], c[5]);
			film(name, 1, 14);
		});
		at(3, () -> server(p -> {
			IncursionDoomEntity d = find((ServerLevel) p.level(), IncursionDoomEntity.class);
			if (d != null) {
				d.setTarget(p);
				d.begin((ServerLevel) p.level(), move, p);
			}
		}));
		at(len, IncursionFilm::stop);
	}

	static void fights() {
		prepare();
		at(10, () -> server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			p.setGameMode(GameType.CREATIVE);
			hill = Latveria.at(l, Latveria.HILL);
			p.teleportTo(l, hill.x, hill.y, hill.z, 180, 0);
		}));
		at(900, () -> {
			heal = true;
			server(p -> {
				com.projecthero.mod.incursion.IncursionConfig.get().latveriaDefends = false;
				p.setGameMode(GameType.SURVIVAL);
				hill = Latveria.at((ServerLevel) p.level(), Latveria.HILL);
			});
		});
		double[] side = { 5.2, 1.9, -.4, 0, 1.1, -1.8 }, wide = { 8, 5.5, 4.5, 0, .6, -1.5 }, high = { 9, 8, 6, 0, 0, -1 };
		move("d1_iron_fists", IncursionDoomEntity.FISTS, 95, 2.6, side);
		move("d2_two_finger_catch", IncursionDoomEntity.CATCH, 50, 2.6, side);
		move("d3_neck_grab", IncursionDoomEntity.GRAB, 110, 2.8, side);
		move("d4_ground_pulse", IncursionDoomEntity.PULSE, 90, 5, high);
		move("d5_sorcery", IncursionDoomEntity.STAGE, 60, 4, side);
		move("d6_dark_cloud", IncursionDoomEntity.CLOUD, 90, 7, wide);
		at(4, () -> cmd("kill @e[type=projecthero:doom_hex]"));
		move("d7_rot", IncursionDoomEntity.ROT, 90, 7, wide);
		at(4, () -> cmd("kill @e[type=projecthero:doom_hex]"));
		move("d8_sent_away", IncursionDoomEntity.AWAY, 100, 7, wide);
		move("d9_damned_souls", IncursionDoomEntity.SOULS, 130, 8, wide);
		at(4, () -> cmd("kill @e[type=projecthero:damned_soul]"));
		move("d10_pull", IncursionDoomEntity.PULL, 60, 9, wide);
		at(10, () -> {
			server(p -> {
				IncursionDoomEntity d = find((ServerLevel) p.level(), IncursionDoomEntity.class);
				if (d != null) {
					d.vanish();
				}
				DoombotCaptainEntity.spawn((ServerLevel) p.level(), hill.add(0, .5, -6), 1);
				for (int i = 0; i < 3; i++) {
					LatveriaDefence.arrive((ServerLevel) p.level(), hill, 7, (byte) i);
				}
			});
			camera(8, 4, 5, 0, 1.5, -3);
		});
		at(4, () -> film("e1_captain", 1, 14));
		at(260, IncursionFilm::stop);
		at(10, () -> {
			cmd("kill @e[type=!player]");
			server(p -> p.getInventory().add(IncursionItems.SHARD.getDefaultInstance()));
			server(p -> System.out.println("[HARNESS] way " + LatveriaDefence.openWay(p)));
			own();
		});
		at(30, () -> shot("e2_way_back"));
		at(5, () -> server(p -> p.serverLevel().setBlock(net.minecraft.core.BlockPos.containing(hill.add(0, 0, -2)), IncursionItems.TROPHY.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.SOUTH), 3)));
		at(30, () -> {
			cmd("kill @e[type=!player]");
			camera(.8, 1.3, -.4, 0, .5, -2);
		});
		at(20, () -> shot("e3_trophy"));
		at(20, () -> mc.stop());
	}

	private static LatveriaDefence.Step last;
	private static int from;

	/** The whole defence, with somebody who hits everything hard: which step follows which, and when. */
	static void waves() {
		prepare();
		at(10, () -> server(p -> {
			p.setGameMode(GameType.SURVIVAL);
			p.getInventory().add(IncursionItems.SHARD.getDefaultInstance());
			System.out.println("[HARNESS] shard opens " + LatveriaDefence.openWay(p));
		}));
		at(30, () -> server(p -> {
			Vec3 f = Vec3.directionFromRotation(0, p.getYRot()).scale(3);
			p.teleportTo(p.serverLevel(), p.getX() + f.x, p.getY(), p.getZ() + f.z, p.getYRot(), 0);
		}));
		at(40, () -> server(p -> System.out.println("[HARNESS] in Latveria " + Latveria.in(p) + " " + p.position())));
		for (int i = 0; i < 420; i++) {
			int n = i;
			at(10, () -> server(p -> hit(p, n)));
		}
		at(20, () -> mc.stop());
	}

	private static void hit(ServerPlayer p, int n) {
		heal = true;
		ServerLevel l = (ServerLevel) p.level();
		if (LatveriaDefence.step() != last) {
			last = LatveriaDefence.step();
			from = n;
			System.out.println("[HARNESS] " + n * .5 + " s: " + last + " at " + p.blockPosition());
			if (n > 2) {
				mc.execute(() -> shot("w_" + last));
			}
		}
		if (n - from < 20) {
			return;
		}
		for (Entity e : l.getEntities(p, p.getBoundingBox().inflate(60), x -> x instanceof DoombotEntity || x instanceof HeliodorEntity || x instanceof IncursionDoomEntity)) {
			e.invulnerableTime = 0;
			((LivingEntity) e).hurt(p.damageSources().playerAttack(p), 40);
			if (n % 20 == 0) {
				System.out.println("[HARNESS]   " + e.getType().toShortString() + " " + ((LivingEntity) e).getHealth() + " target " + (((Mob) e).getTarget() != null) + " " + Math.round(e.distanceTo(p)));
			}
		}
	}
}
