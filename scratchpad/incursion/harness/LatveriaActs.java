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
			mc.options.broadcastOptions();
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
			hill = Latveria.at(l, Latveria.places(l).hill());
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
			hill = Latveria.at(l, Latveria.places(l).hill());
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
			hill = Latveria.at(l, Latveria.places(l).hill());
			p.teleportTo(l, hill.x, hill.y, hill.z, 180, 0);
		}));
		at(900, () -> {
			heal = true;
			server(p -> {
				com.projecthero.mod.incursion.IncursionConfig.get().latveriaDefends = false;
				p.setGameMode(GameType.SURVIVAL);
				hill = Latveria.at((ServerLevel) p.level(), Latveria.places((ServerLevel) p.level()).hill());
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
	// ================================================================ the castle

	private static Vec3 inCastle(ServerLevel l, double x, double y, double z) {
		return Latveria.at(l, Latveria.places(l).hallFrame().add(x, y, z));
	}

	private static com.projecthero.mod.incursion.IncursionState countdown(ServerPlayer p) {
		com.projecthero.mod.incursion.IncursionState st = com.projecthero.mod.incursion.IncursionState.get(p.server);
		st.phase = com.projecthero.mod.incursion.IncursionState.Phase.COUNTDOWN;
		st.total = st.remaining = 96000;
		st.gate = p.server.overworld().getSharedSpawnPos();
		st.setDirty();
		return st;
	}

	private static void watch(double x, double y, double z, double lx, double ly, double lz) {
		mc.options.hideGui = true;
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		camPos = base.add(x, y, z);
		camLook = base.add(lx, ly, lz);
	}

	private static Vec3 base = Vec3.ZERO, court = Vec3.ZERO;

	private static void witch(String name, boolean green, int trick, int len, double away) {
		at(6, () -> server(p -> {
			ServerLevel l = p.serverLevel();
			p.stopRiding();
			for (Entity e : l.getEntities(p, p.getBoundingBox().inflate(80), x -> x instanceof com.projecthero.mod.incursion.entity.WitchHexEntity || x instanceof com.projecthero.mod.incursion.entity.DamnedSoulEntity || x instanceof com.projecthero.mod.incursion.entity.HaazarethEntity)) {
				e.discard();
			}
			Vec3 at = court = Latveria.at(l, Latveria.places(l).court());
			p.teleportTo(l, at.x, at.y, at.z, 180, 0);
			com.projecthero.mod.incursion.entity.HaazarethEntity w = (green ? IncursionItems.EMERALD : IncursionItems.AMETHYST).create(l);
			w.setHome(at.add(0, 0, -away), 0, 1);
			l.addFreshEntity(w);
		}));
		at(10, () -> {
			own();
		});
		at(40, () -> {
			watch(0, 0, 0, 0, 0, 0);
			camPos = court.add(6, 4, 4);
			camLook = court.add(0, 1, -4);
			film(name, 1, 14);
		});
		at(4, () -> server(p -> {
			com.projecthero.mod.incursion.entity.HaazarethEntity w = find(p.serverLevel(), com.projecthero.mod.incursion.entity.HaazarethEntity.class);
			if (w != null) {
				w.setTarget(p);
				w.begin(p.serverLevel(), trick, p);
			}
		}));
		at(len, IncursionFilm::stop);
	}

	private static void stolen(String name, int move, int len, double away, float share, double[] c) {
		at(6, () -> server(p -> {
			ServerLevel l = p.serverLevel();
			p.stopRiding();
			Vec3 at = inCastle(l, 120.5, 70, 112);
			p.teleportTo(l, at.x, at.y, at.z, 180, 0);
			IncursionDoomEntity d = com.projecthero.mod.incursion.latveria.LatveriaCastle.doom(l);
			if (d != null) {
				d.setHealth(d.getMaxHealth() * share);
				d.begin(l, IncursionDoomEntity.CATCH, p);
				d.teleportTo(at.x, at.y, at.z - away);
			}
		}));
		at(8, () -> {
			watch(c[0], c[1], c[2], c[3], c[4], c[5]);
			film(name, 1, 14);
		});
		at(3, () -> server(p -> {
			IncursionDoomEntity d = com.projecthero.mod.incursion.latveria.LatveriaCastle.doom(p.serverLevel());
			if (d != null) {
				d.setTarget(p);
				d.begin(p.serverLevel(), move, p);
			}
		}));
		at(len, IncursionFilm::stop);
	}

	/** The witches' tricks, the throne, scene 13 and what Doom stole. */
	/** Doom on his throne, nobody to fight yet. */
	static void sit() {
		at(5, () -> server(p -> {
			p.setAttached(LatveriaDefence.SEEN, true);
			ServerLevel l = LatveriaSite.home(p.server);
			Vec3 at = inCastle(l, 120.5, 71, 171);
			p.teleportTo(l, at.x, at.y, at.z, 180, 0);
		}));
		at(300, () -> server(p -> {
			countdown(p);
			com.projecthero.mod.incursion.latveria.LatveriaCastle.force(p.serverLevel(), 2);
		}));
	}

	/** Scene 13 with one hero, with four, and with the Hulk before them. */
	static void throneView() {
		prepare();
		at(10, () -> server(p -> {
			p.setAttached(LatveriaDefence.SEEN, true);
			ServerLevel l = LatveriaSite.home(p.server);
			p.setGameMode(GameType.CREATIVE);
			Vec3 at = inCastle(l, 120.5, 71, 112);
			p.teleportTo(l, at.x, at.y, at.z, 180, 0);
		}));
		at(900, () -> server(p -> System.out.println("[HARNESS] in the hall " + p.position())));
		java.util.List<ServerPlayer> all = new java.util.ArrayList<>();
		for (String take : new String[] { "one", "four", "hulk" }) {
			at(10, () -> server(p -> {
				if (take.equals("four")) {
					for (String h : new String[] { "thor", "sentry", "viltrumite" }) {
						all.add(FightActs.more(p, h));
					}
				}
				if (take.equals("hulk")) {
					p.setAttached(com.projecthero.mod.attachment.ModAttachments.HULK_STATE, new com.projecthero.mod.hulk.data.HulkState(true, true, 60, 0, 0, -100000));
				}
			}));
			at(60, () -> film("s13_" + take, 1.5, 10));
			at(4, () -> server(p -> {
				java.util.List<ServerPlayer> who = new java.util.ArrayList<>(all);
				who.add(0, p);
				ServerLevel l = p.serverLevel();
				LatveriaScenes.Cut cut = LatveriaScenes.THRONE;
				for (int i = 0; i < who.size(); i++) {
					double[] r = LatveriaScenes.row(i);
					Vec3 at = Latveria.at(l, Latveria.places(l).hall()).add(r[0], 0, r[1]), body = at.add(cut.body(0, i));
					ServerPlayer w = who.get(i);
					w.teleportTo(l, body.x, body.y, body.z, 180, 0);
					Cinematics.play(w, cut, at, 180, Latveria.at(l, Latveria.places(l).hallFrame()), i, null, null);
				}
			}));
			at(330, IncursionFilm::stop);
			at(10, () -> server(p -> {
				Cinematics.stop(p);
				all.forEach(Cinematics::stop);
			}));
		}
		at(20, () -> mc.stop());
	}

	/** One blow of his that would kill whoever stands there. */
	private static void deadly(String what) {
		server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			var d = com.projecthero.mod.incursion.latveria.LatveriaCastle.doom(l);
			System.out.println("[HARNESS] " + what + ": before " + p.position() + " doom " + (d != null) + " step " + LatveriaDefence.step() + " spared " + p.getAttached(LatveriaDefence.SPARED));
			p.invulnerableTime = 0;
			p.hurt(d != null ? l.damageSources().mobAttack(d) : l.damageSources().generic(), 5000);
			System.out.println("[HARNESS] " + what + ": alive " + p.isAlive() + " scene " + Cinematics.scene(p) + " spared " + p.getAttached(LatveriaDefence.SPARED) + " machine " + com.projecthero.mod.incursion.machines.Machines.carried(p));
		});
	}

	private static void stands(String what) {
		server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			Vec3 at = inCastle(l, 120.5, 71, 100);
			var m = com.projecthero.mod.incursion.IncursionState.get(p.server).machines;
			System.out.println("[HARNESS] " + what + ": alive " + p.isAlive() + " at " + p.position() + " in the land " + Latveria.in(p) + " hp " + p.getHealth() + " diamonds " + p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) + " lying in the hall " + l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(40)).size() + " machine " + m.where[0] + " " + m.at[0] + " scene " + Cinematics.scene(p) + " screen " + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()) + " his health " + com.projecthero.mod.incursion.IncursionState.get(p.server).doomLeft);
		});
	}

	private static void intoTheHall() {
		server(p -> {
			Cinematics.stop(p);
			ServerLevel l = LatveriaSite.home(p.server);
			p.setGameMode(GameType.SURVIVAL);
			Vec3 at = inCastle(l, 120.5, 71, 112);
			p.teleportTo(l, at.x, at.y, at.z, 180, 0);
		});
	}

	/** Thrown out once, killed the second time, thrown out again after ten minutes. */
	static void twice() {
		prepare();
		at(10, () -> server(p -> {
			p.setAttached(LatveriaDefence.SEEN, true);
			p.setAttached(com.projecthero.mod.incursion.latveria.LatveriaCastle.SEEN, true);
			ServerLevel l = LatveriaSite.home(p.server);
			com.projecthero.mod.incursion.latveria.LatveriaCastle.force(l, com.projecthero.mod.incursion.latveria.LatveriaCastle.THRONE);
			p.setGameMode(GameType.CREATIVE);
			p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
			Vec3 at = inCastle(l, 120.5, 71, 112);
			p.teleportTo(l, at.x, at.y, at.z, 180, 0);
		}));
		at(900, () -> intoTheHall());
		at(300, () -> server(p -> Cinematics.stop(p)));
		at(60, () -> deadly("first blow"));
		at(40, () -> film("k1_thrown_out", 1.5, 10));
		at(260, IncursionFilm::stop);
		at(60, () -> stands("after the first"));
		at(20, () -> intoTheHall());
		at(300, () -> server(p -> {
			Cinematics.stop(p);
			try {
				var c = com.projecthero.mod.incursion.machines.Machines.class.getDeclaredField("CARRIER");
				c.setAccessible(true);
				((java.util.UUID[]) c.get(null))[0] = p.getUUID();
				com.projecthero.mod.incursion.IncursionState.get(p.server).machines.where[0] = (byte) com.projecthero.mod.incursion.machines.MachineState.CARRIED;
				p.setAttached(com.projecthero.mod.incursion.machines.Machines.CARRIES, 1);
			} catch (Throwable x) {
				x.printStackTrace(System.out);
			}
		}));
		at(60, () -> deadly("second blow"));
		at(30, () -> {
			shot("k2_killed");
			stands("dead");
		});
		at(60, () -> mc.player.respawn());
		at(80, () -> {
			mc.setScreen(null);
			stands("after the second");
		});
		at(260, () -> stands("a while later"));
		at(5, () -> intoTheHall());
		at(300, () -> server(p -> {
			Cinematics.stop(p);
			p.setAttached(LatveriaDefence.SPARED, p.server.overworld().getGameTime() - LatveriaDefence.SPARES);
		}));
		at(60, () -> deadly("ten minutes later"));
		at(300, () -> stands("after the third"));
		at(20, () -> mc.stop());
	}

	static void castle() {
		prepare();
		at(10, () -> server(p -> {
			p.setAttached(LatveriaDefence.SEEN, true);
			ServerLevel l = LatveriaSite.home(p.server);
			p.setGameMode(GameType.CREATIVE);
			base = inCastle(l, 0, 0, 0);
			Vec3 at = inCastle(l, 120.5, 70, 156);
			p.teleportTo(l, at.x, at.y, at.z, 180, 0);
		}));
		at(900, () -> {
			heal = true;
			server(p -> p.setGameMode(GameType.SURVIVAL));
		});
		int[][] em = { { com.projecthero.mod.incursion.entity.EmeraldEntity.STASIS, 110, 8 }, { com.projecthero.mod.incursion.entity.EmeraldEntity.CHAINS, 110, 8 }, { com.projecthero.mod.incursion.entity.EmeraldEntity.TURNED, 110, 7 }, { com.projecthero.mod.incursion.entity.EmeraldEntity.VAULT, 110, 5 } },
				am = { { com.projecthero.mod.incursion.entity.AmethystEntity.DEAD, 120, 8 }, { com.projecthero.mod.incursion.entity.AmethystEntity.HANDS, 100, 7 }, { com.projecthero.mod.incursion.entity.AmethystEntity.MIST, 100, 7 }, { com.projecthero.mod.incursion.entity.AmethystEntity.HEADLESS, 120, 6 } };
		String[] en = { "stasis", "chains", "turned", "vault" }, an = { "dead", "hands", "mist", "headless" };
		for (int i = what.matches("castle(hall|look)") ? 4 : 0; i < 4; i++) {
			witch("f" + (i + 1) + "_emerald_" + en[i], true, em[i][0], em[i][1], em[i][2]);
		}
		for (int i = what.matches("castle(hall|look)") ? 4 : 0; i < 4; i++) {
			witch("g" + (i + 1) + "_amethyst_" + an[i], false, am[i][0], am[i][1], am[i][2]);
		}
		at(6, () -> server(p -> {
			for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(80), x -> !(x instanceof net.minecraft.world.entity.player.Player))) {
				e.discard();
			}
			countdown(p);
			com.projecthero.mod.incursion.latveria.LatveriaCastle.force(p.serverLevel(), 2);
		}));
		at(60, () -> server(p -> {
			p.setGameMode(GameType.SPECTATOR);
			Vec3 at = inCastle(p.serverLevel(), 120.5, 72, 125);
			p.teleportTo(p.serverLevel(), at.x, at.y, at.z, 180, 0);
			System.out.println("[HARNESS] on his throne " + (com.projecthero.mod.incursion.latveria.LatveriaCastle.doom(p.serverLevel()) != null));
		}));
		at(30, () -> watch(120.5, 71.3, 110.5, 120.5, 74.7, 88));
		at(20, () -> shot("t1_hall"));
		at(5, () -> watch(122.25, 73.12, 93.05, 120.38, 73.7, 88.85));
		at(20, () -> shot("t2_poster"));
		at(5, () -> {
			own();
			film("s13_the_throne", 1.5, 10);
		});
		at(4, () -> server(p -> p.setGameMode(GameType.SURVIVAL)));
		at(330, IncursionFilm::stop);
		if (what.endsWith("look")) { // how well is he seen by whoever fights him?
			for (int away : new int[] { 15, 5 }) {
				at(6, () -> {
					own();
					server(p -> {
						Vec3 me = inCastle(p.serverLevel(), 120.5, 70, 121), him = inCastle(p.serverLevel(), 120.5, 70, 121 - away);
						p.teleportTo(p.serverLevel(), me.x, me.y, me.z, 180, 0);
						if (com.projecthero.mod.incursion.latveria.LatveriaCastle.doom(p.serverLevel()) instanceof IncursionDoomEntity d) {
							d.teleportTo(him.x, him.y, him.z);
							d.setNoAi(true);
						}
					});
				});
				at(6, () -> film("look_" + away + "_blocks", 1, 10));
				at(8, () -> server(p -> {
					if (com.projecthero.mod.incursion.latveria.LatveriaCastle.doom(p.serverLevel()) instanceof IncursionDoomEntity d) {
						d.setNoAi(false);
					}
				}));
				at(70, IncursionFilm::stop);
			}
			at(20, () -> mc.stop());
			return;
		}
		double[] hallCam = { 129, 76, 118, 120.5, 71.2, 106 }, near = { 126.5, 72.6, 111, 120.5, 71.3, 108.5 };
		stolen("h1_stolen_hexes", IncursionDoomEntity.HEXES, 80, 8, .45f, hallCam);
		stolen("h2_stolen_smash", IncursionDoomEntity.SMASH, 70, 8, .45f, hallCam);
		stolen("h3_stolen_beam", IncursionDoomEntity.BEAM, 100, 9, .45f, hallCam);
		stolen("h4_stolen_shield", IncursionDoomEntity.SHIELD, 110, 5, .45f, near);
		stolen("h5_cellar", IncursionDoomEntity.CELLAR, 130, 6, .45f, hallCam);
		stolen("h6_sentinel", IncursionDoomEntity.SENTINEL, 240, 7, .45f, new double[] { 131, 79, 126, 120.5, 72, 104 });
		stolen("h7_unmasked", IncursionDoomEntity.STAGE, 70, 4, .2f, near);
		stolen("h8_two_moves", IncursionDoomEntity.HEXES, 200, 6, .2f, hallCam);
		at(20, () -> mc.stop());
	}

	private static int stand = -1;

	/** The whole castle, played by somebody who hits hard: hill, courtyard, hall. */
	static void siege() {
		prepare();
		at(10, () -> server(p -> {
			ServerLevel l = LatveriaSite.home(p.server);
			p.setGameMode(GameType.CREATIVE);
			base = inCastle(l, 0, 0, 0);
			hill = Latveria.at(l, Latveria.places(l).hill());
			p.teleportTo(l, hill.x, hill.y, hill.z, 180, 0);
			countdown(p).castle = 0;
			p.setAttached(LatveriaDefence.SEEN, true);
		}));
		at(700, () -> server(p -> {
			heal = true;
			p.setGameMode(GameType.SURVIVAL);
		}));
		for (int i = 0; i < 400; i++) {
			int n = i;
			at(10, () -> server(p -> besiege(p, n)));
		}
		at(20, () -> mc.stop());
	}

	private static void besiege(ServerPlayer p, int n) {
		ServerLevel l = p.serverLevel();
		com.projecthero.mod.incursion.IncursionState st = com.projecthero.mod.incursion.IncursionState.get(p.server);
		if (Cinematics.playing(p)) {
			return;
		}
		int now = st.phase == com.projecthero.mod.incursion.IncursionState.Phase.NONE ? 9 : st.castle;
		if (now != stand) {
			stand = now;
			from = n;
			System.out.println("[HARNESS] " + n * .5 + " s: castle " + now + " at " + p.position().subtract(base) + " shards " + p.getInventory().countItem(com.projecthero.mod.doctordoom.DoomItems.SHARD) + " rest " + st.rest);
			if (now == 1 || now == 2) { // straight into the hall: with witches in the court he must be put out again
				Vec3 to = inCastle(l, 120.5, 70, now == 1 ? 125 : 121);
				p.teleportTo(l, to.x, to.y, to.z, 180, 0);
			}
		}
		if (n % 6 == 0) {
			System.out.println("[HARNESS]   at " + p.position().subtract(base) + " doom " + st.doomLeft);
			mc.execute(() -> shot("c_" + n));
		}
		if (n - from < 16) {
			return;
		}
		for (Entity e : l.getEntities(p, p.getBoundingBox().inflate(60), x -> x instanceof HeliodorEntity || x instanceof IncursionDoomEntity || x instanceof com.projecthero.mod.incursion.entity.HaazarethEntity)) {
			if (now == 1 && e instanceof com.projecthero.mod.incursion.entity.EmeraldEntity w && w.restored() == 0 && w.down()) {
				continue;
			}
			if (now == 1 && e instanceof com.projecthero.mod.incursion.entity.AmethystEntity && com.projecthero.mod.incursion.latveria.LatveriaCastle.witch(l, true) instanceof com.projecthero.mod.incursion.entity.HaazarethEntity g && g.restored() == 0) {
				continue; // wait for Doom to raise the other one
			}
			e.invulnerableTime = 0;
			boolean hit = ((LivingEntity) e).hurt(p.damageSources().playerAttack(p), 60);
			if (n % 10 == 0) {
				System.out.println("[HARNESS]   " + e.getType().toShortString() + " " + ((LivingEntity) e).getHealth() + " hit " + hit + (e instanceof IncursionDoomEntity d ? " stage " + d.stage() + " does " + d.action() : ""));
			}
		}
	}
}
