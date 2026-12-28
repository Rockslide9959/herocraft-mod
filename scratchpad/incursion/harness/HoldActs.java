package com.projecthero.mod.client;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.incursion.HoldBot;
import com.projecthero.mod.hulk.data.HulkState;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.hold.HoldRules;
import com.projecthero.mod.incursion.hold.Holding;
import com.projecthero.mod.kryptonian.KryptonianFlight;
import com.projecthero.mod.kryptonian.data.KryptonianState;

import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.GameType;

/** TEMP-HARNESS (not shipped): flying up, the option, every step of the rhythm game, being thrown down, the Hulk. */
final class HoldActs {
	private static BlockPos base;

	private static void log(String s) {
		IncursionFilm.server(p -> {
			IncursionState st = IncursionState.get(p.server);
			System.out.println("[HARNESS] " + s + ": y " + (int) p.getY() + " hp " + p.getHealth() + " holds " + Holding.holds(p) + " pace " + st.pace + " left " + st.remaining + " lift " + st.lift + " rest " + Holding.rest(p)
					+ (Holding.of(p) == null ? "" : " hits " + Holding.of(p).hits() + " misses " + Holding.of(p).misses() + " strength " + Holding.of(p).strength()) + " | " + HoldBot.state() + " fps " + IncursionFilm.mc.getFps());
		});
	}

	private static void clip(String name, int len) {
		IncursionFilm.at(5, () -> IncursionFilm.film(name, 1, 10));
		IncursionFilm.at(len, IncursionFilm::stop);
	}

	static void plan() {
		boolean quick = IncursionFilm.what.contains("quick");
		IncursionFilm.at(20, () -> {
			for (String c : new String[] { "gamerule doMobSpawning false", "gamerule projectheroSpawnCallings false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "time set 3500", "kill @e[type=!player]" }) {
				IncursionFilm.cmd(c);
			}
			IncursionFilm.server(p -> {
				base = p.blockPosition();
				p.setGameMode(GameType.SURVIVAL);
				Incursion.start(p.serverLevel(), base.offset(0, 0, 30), Direction.SOUTH);
			});
		});
		IncursionFilm.at(20, () -> IncursionFilm.cmd("projecthero raid advancetimer incursion"));
		IncursionFilm.at(30, () -> IncursionFilm.server(p -> {
			com.projecthero.mod.cinematic.Cinematics.stop(p);
			IncursionState st = IncursionState.get(p.server);
			st.witchBeaten = true;
			st.remaining = Incursion.DAY - 2000;
			Incursion.sync(p.server);
			p.serverLevel().getAllEntities().forEach(e -> {
				if (e instanceof com.projecthero.mod.incursion.entity.HeliodorEntity h) {
					h.slipAway();
				}
			});
			KryptonianState k = new KryptonianState();
			k.hasPower = true;
			k.solar = 100;
			p.setAttached(ModAttachments.KRYPTONIAN_STATE, k);
		}));
		IncursionFilm.at(260, () -> {
			IncursionFilm.mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			IncursionFilm.server(p -> {
				IncursionState st = IncursionState.get(p.server);
				p.connection.teleport(base.getX(), HoldRules.halfWay(st.remaining, st.total) - 60, base.getZ(), 60, -62);
				KryptonianFlight.start(p);
			});
		});
		IncursionFilm.at(10, () -> {
			IncursionFilm.film("a_up_to_it", 1, 12);
			IncursionFilm.mc.options.keyUp.setDown(true);
		});
		IncursionFilm.at(90, () -> IncursionFilm.mc.options.keyUp.setDown(false));
		IncursionFilm.at(30, () -> log("the option"));
		IncursionFilm.at(1, () -> IncursionFilm.shot("a_option"));
		IncursionFilm.at(5, HoldBot::use);
		IncursionFilm.at(8, HoldBot::useUp);
		IncursionFilm.at(200, IncursionFilm::stop);
		IncursionFilm.at(2, () -> log("begun"));
		if (!quick) {
			for (int step = 2; step <= 5; step++) {
				int s = step;
				IncursionFilm.at(step == 2 ? 2300 : 2150, () -> log("step " + s));
				clip("b_step" + s, 120);
				IncursionFilm.at(2, () -> IncursionFilm.shot("b_step" + s));
			}
			IncursionFilm.at(600, () -> log("later"));
		}
		IncursionFilm.at(20, () -> {
			HoldBot.on = false;
			IncursionFilm.film("c_thrown_down", 1, 12);
		});
		IncursionFilm.at(quick ? 420 : 330, () -> log("after"));
		IncursionFilm.at(2, IncursionFilm::stop);
		IncursionFilm.at(60, () -> {
			log("on the way down");
			IncursionFilm.server(p -> KryptonianFlight.stop(p, true));
		});
		IncursionFilm.at(400, () -> log("landed"));
		IncursionFilm.at(5, () -> {
			HoldBot.on = true;
			IncursionFilm.server(p -> {
				p.removeAttached(ModAttachments.KRYPTONIAN_STATE);
				p.setAttached(ModAttachments.HULK_STATE, new HulkState(true, true, 60, 0, 0, -100000));
				p.connection.teleport(base.getX() + .5, base.getY(), base.getZ() + .5, 60, -40);
				IncursionState.get(p.server).remaining = 7000;
				Incursion.sync(p.server);
			});
		});
		IncursionFilm.at(60, () -> IncursionFilm.server(p -> p.connection.teleport(base.getX() + .5, base.getY() + 20, base.getZ() + .5, 60, -40)));
		IncursionFilm.at(8, () -> IncursionFilm.shot("d_hulk_too_far"));
		IncursionFilm.at(60, () -> IncursionFilm.server(p -> {
			IncursionState.get(p.server).remaining = 3000;
			Incursion.sync(p.server);
			log("hulk rests"); // of the hold before
			for (var t : new Object[] { 0 }) {
				com.projecthero.mod.incursion.hold.HoldTest.fresh(p);
			}
			try { // and what the client counts
				var f = Class.forName("com.projecthero.mod.client.incursion.HoldClient").getDeclaredField("rest");
				f.setAccessible(true);
				f.setInt(null, 0);
			} catch (ReflectiveOperationException x) {
				x.printStackTrace(System.out);
			}
		}));
		IncursionFilm.at(30, () -> {
			IncursionFilm.film("d_hulk", 1, 12);
			IncursionFilm.server(p -> {
				p.setDeltaMovement(0, 2.4, 0);
				p.hurtMarked = true;
			});
		});
		IncursionFilm.at(14, HoldBot::use);
		IncursionFilm.at(6, HoldBot::useUp);
		IncursionFilm.at(4, () -> log("hulk"));
		IncursionFilm.at(160, HoldBot::use);
		IncursionFilm.at(4, HoldBot::useUp);
		IncursionFilm.at(70, IncursionFilm::stop);
		IncursionFilm.at(5, () -> log("hulk let go"));
		IncursionFilm.at(20, () -> {
			System.out.println("[HARNESS] done");
			IncursionFilm.mc.stop();
		});
	}
}
