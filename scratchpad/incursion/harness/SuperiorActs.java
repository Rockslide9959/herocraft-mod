package com.projecthero.mod.client;

import static com.projecthero.mod.client.IncursionFilm.*;

import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.incursion.other.OtherPlan;
import com.projecthero.mod.incursion.other.SpiderBotEntity;
import com.projecthero.mod.incursion.other.SuperiorEntity;
import com.projecthero.mod.incursion.other.WebTrap;
import com.projecthero.mod.network.AbilityInputPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** TEMP-HARNESS (not shipped): the Superior Spider-Man's new fight: spglow, spmoves, spfight:<power>[:fly][:film] (fights him by itself and writes how long it took). */
final class SuperiorActs {
	private static volatile Vec3 roof;
	private static OtherPlan plan;

	private static SuperiorEntity him(ServerPlayer p) {
		for (Entity e : p.serverLevel().getAllEntities()) {
			if (e instanceof SuperiorEntity s && s.isAlive()) {
				return s;
			}
		}
		return null;
	}

	private static void me(String c) {
		server(p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c));
	}

	private static void go(int rd) {
		at(20, () -> {
			own();
			mc.options.renderDistance().set(rd);
			mc.options.broadcastOptions();
			cmd("gamerule doMobSpawning false");
			cmd("gamerule projectheroSpawnCallings false");
			server(p -> {
				IncursionState st = IncursionState.get(p.server);
				st.phase = IncursionState.Phase.COUNTDOWN;
				st.total = st.remaining = 4 * 24000;
				st.setDirty();
				p.setGameMode(GameType.SURVIVAL);
				plan = OtherEarth.plan(p.server);
				roof = plan.onRoof(0, 0, 0);
			});
		});
		at(40, () -> me("otherearth go"));
	}

	private static void look(Vec3 from, Vec3 to) {
		mc.options.hideGui = true;
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		camPos = from;
		camLook = to;
	}

	private static void face(Vec3 to) {
		Vec3 d = to.subtract(mc.player.getEyePosition());
		mc.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
		mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
	}

	static void glow() {
		go(8);
		at(105, () -> shot("r1_arrival_text"));
		at(20, () -> shot("r1b_arrival_text"));
		at(20, () -> shot("r1c_arrival_text"));
		at(60, () -> {
			System.out.println("[HARNESS] square " + plan.square + " roof " + plan.roof + " away " + Math.sqrt(plan.square.distSqr(plan.roof)));
			face(roof.add(0, 25, 0));
		});
		at(20, () -> shot("r2_from_the_square"));
		at(2, () -> film("r3_square_and_up", 1.5, 14));
		at(50, () -> {
			server(p -> p.setGameMode(GameType.SPECTATOR));
			mc.options.hideGui = true;
		});
		for (int i = 0; i < 150; i++) { // up over the houses and once round
			int n = i;
			at(1, () -> {
				if (n == 20) {
					server(p -> p.teleportTo(p.serverLevel(), (roof.x + plan.square.getX()) / 2, roof.y + 40, (roof.z + plan.square.getZ()) / 2, 0, 0));
				}
				float u = Mth.clamp(n / 60f, 0, 1), w = u * u * (3 - 2 * u), a = Math.max(0, n - 40) * .02f;
				Vec3 sq = Vec3.atBottomCenterOf(plan.square).add(0, 1.6, 0), off = sq.subtract(roof).multiply(1, 0, 1).yRot(a);
				look(roof.add(off).add(0, sq.y - roof.y + (roof.y + 26 - sq.y) * w, 0), roof.add(0, 14, 0));
			});
		}
		at(1, IncursionFilm::stop);
		at(5, () -> look(roof.add(26, 9, 34), roof.add(0, 3, 0)));
		at(60, () -> shot("r4_close"));
		at(2, () -> look(roof.add(3, 1.7, 14), roof.add(-2, 5, -6)));
		at(40, () -> shot("r5_on_the_roof"));
		at(2, () -> {
			server(p -> p.teleportTo(p.serverLevel(), roof.x + 230, roof.y + 5, roof.z + 230, 135, 0));
			look(roof.add(230, 8, 230), roof.add(0, 25, 0));
		});
		at(160, () -> shot("r6_from_far"));
		at(4, () -> {
			own();
			server(p -> {
				p.teleportTo(p.serverLevel(), plan.square.getX() + .5, plan.square.getY(), plan.square.getZ() + .5, 0, 0);
				p.setGameMode(GameType.SURVIVAL);
			});
			me("otherearth yes");
		});
		at(140, () -> face(roof.add(0, 25, 0)));
		at(10, () -> shot("r7_after_his_answer"));
		at(20, () -> mc.stop());
	}

	// ================================================================ the moves, one by one

	private static void move(String name, int move, int stage, int len, double away, double up, double cx, double cy, double cz) {
		at(4, () -> server(p -> {
			ServerLevel l = p.serverLevel();
			cmd("kill @e[type=projecthero:superior_web]");
			cmd("kill @e[type=projecthero:spider_bot]");
			WebTrap.free(p);
			p.stopRiding();
			p.setHealth(p.getMaxHealth());
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = up > 0;
			p.onUpdateAbilities();
			p.teleportTo(l, roof.x, roof.y + up, roof.z + 1, 180, 0);
			SuperiorEntity s = him(p);
			if (s == null) {
				s = SuperiorEntity.spawn(l, roof.add(0, 0, 1 - away), 0, 1, SuperiorEntity.FOE);
			}
			s.setHealth(s.getMaxHealth() * (stage == 1 ? 1 : stage == 2 ? .6f : .33f));
			s.teleportTo(roof.x, roof.y, roof.z + 1 - away);
			s.setDeltaMovement(Vec3.ZERO);
			s.setTarget(p);
			s.begin(l, move, p);
		}));
		at(1, () -> {
			look(roof.add(cx, cy, cz), roof.add(0, 1.1 + up * .55, 1 - away * .5));
			film(name, 1, 14);
		});
		at(len, IncursionFilm::stop);
	}

	static void moves() {
		go(10);
		at(200, () -> {
			me("otherearth no");
			heal = true;
			server(p -> p.teleportTo(p.serverLevel(), roof.x, roof.y, roof.z + 6, 180, 0));
		});
		at(160, () -> server(p -> System.out.println("[HARNESS] him " + him(p))));
		move("m01_swoop", SuperiorEntity.SWOOP, 1, 40, 11, 0, 9, 4, -4);
		move("m02_flurry", SuperiorEntity.FLURRY, 2, 80, 3.4, 0, 5.4, 2.4, -1);
		move("m03_guard", SuperiorEntity.GUARD, 1, 50, 3.4, 0, 5.4, 2.4, -1);
		move("m04_whip", SuperiorEntity.WHIP, 1, 34, 4, 0, 7, 3, 1);
		move("m05_tie", SuperiorEntity.TIE, 2, 80, 8, 0, 9, 4, 2);
		move("m06_slash", SuperiorEntity.SLASH, 1, 40, 3, 0, 5, 2, -1);
		move("m07_grab", SuperiorEntity.GRAB, 1, 84, 2.6, 0, 5, 2, -1);
		move("m08_zip_air_slam", SuperiorEntity.ZIP, 1, 110, 9, 9, 11, 8, 2);
		move("m09_shots", SuperiorEntity.SHOTS, 2, 60, 9, 0, 9, 4, 2);
		move("m10_bots", SuperiorEntity.BOTS, 3, 120, 7, 0, 7, 4, 3);
		move("m11_kick", SuperiorEntity.KICK, 1, 40, 10, 0, 9, 4, -4);
		at(10, () -> mc.stop());
	}

	// ================================================================ a fight

	private record Key(int slot, boolean shift, int hold) {
	}

	private static Key k(int slot, boolean shift, int hold) {
		return new Key(slot, shift, hold);
	}

	private static final Key[] SUPERMAN = { k(1, false, 2), k(1, false, 2), k(1, false, 2), k(1, false, 2), k(2, false, 50), k(3, true, 2), k(1, false, 2), k(1, false, 2),
			k(1, false, 2), k(1, false, 2), k(6, false, 2), k(2, true, 2), k(1, true, 2), k(2, false, 50), k(6, true, 2), k(4, false, 30) };
	private static final Key[] SENTRY = { k(1, false, 2), k(1, false, 2), k(1, false, 2), k(1, false, 2), k(2, false, 40), k(1, true, 2), k(1, false, 2), k(1, false, 2), k(4, false, 2),
			k(1, false, 2), k(1, false, 2), k(2, true, 40), k(6, false, 2), k(1, false, 2), k(1, false, 2), k(4, true, 30) };
	private static final Key[] THOR = { k(2, false, 2), k(6, false, 2), k(4, false, 2), k(1, true, 2), k(2, true, 2), k(2, false, 2), k(6, false, 30), k(5, false, 2) };
	private static volatile boolean on, film;
	private static boolean fly;
	private static Key[] keys = SUPERMAN;
	private static int next, held, gap;
	private static volatile int st, began, lives, over;
	private static volatile float lost, was, lowest = 999;
	private static final int[] doing = new int[64], byStage = new int[4];
	private static int airborne, mostBots, lastKey = -1;
	private static Vec3 cam, aimAt;

	private static void robot() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null || !on) {
				return;
			}
			SuperiorEntity him = null;
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof SuperiorEntity s && s.isAlive() && s.hostile()) {
					him = s;
				}
			}
			boolean far = him != null && mc.player.distanceTo(him) > 2.8;
			mc.options.keyUp.setDown(far);
			mc.options.keySprint.setDown(far);
			boolean up = him != null && him.getY() > mc.player.getY() + (fly ? -3 : 1.5);
			if (mc.player.getAbilities().mayfly && !mc.player.getAbilities().flying && !mc.player.onGround() && (fly || up)) {
				mc.player.getAbilities().flying = true;
				mc.player.onUpdateAbilities();
			}
			mc.options.keyJump.setDown(him != null && (mc.player.horizontalCollision || up || mc.player.onGround() && fly));
			mc.options.keyShift.setDown(him != null && mc.player.getAbilities().flying && him.getY() < mc.player.getY() - (fly ? 6 : 1));
			if (him == null) {
				return;
			}
			Vec3 d = him.position().add(0, 1.1, 0).subtract(mc.player.getEyePosition());
			float y = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-d.x, d.z)) - mc.player.getYRot()), x = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())) - mc.player.getXRot();
			mc.player.setYRot(mc.player.getYRot() + Mth.clamp(y, -24, 24));
			mc.player.setXRot(Mth.clamp(mc.player.getXRot() + Mth.clamp(x, -16, 16), -89, 89));
			if (mc.player.getAttackStrengthScale(.5f) >= 1 && mc.player.canInteractWithEntity(him, 0) && Math.abs(y) < 30) {
				mc.gameMode.attack(mc.player, him);
				mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			}
			if (gap > 0) {
				gap--;
				return;
			}
			Key key = keys[next % keys.length];
			if (held == 0) {
				ClientPlayNetworking.send(new AbilityInputPayload(key.slot, true, key.shift, 0));
			}
			if (++held > key.hold) {
				ClientPlayNetworking.send(new AbilityInputPayload(key.slot, false, key.shift, 0));
				held = 0;
				next++;
				gap = 4;
			}
		});
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(net.minecraft.resources.ResourceLocation.parse("harness:first"), net.minecraft.resources.ResourceLocation.parse("projecthero:other_earth_fall"));
		ServerLivingEntityEvents.ALLOW_DEATH.register(net.minecraft.resources.ResourceLocation.parse("harness:first"), (e, src, amount) -> {
			if (!(e instanceof ServerPlayer p) || !on) {
				return true;
			}
			lost += was;
			p.setHealth(p.getMaxHealth());
			was = p.getHealth();
			lives++;
			return false;
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			st++;
			if (!on || s.getPlayerList().getPlayers().isEmpty()) {
				return;
			}
			ServerPlayer p = s.getPlayerList().getPlayers().get(0);
			p.getFoodData().setFoodLevel(18);
			float h = p.getHealth() + p.getAbsorptionAmount();
			if (h < was) {
				lost += was - h;
				lowest = Math.min(lowest, h);
			}
			was = h;
			SuperiorEntity b = him(p);
			if (b == null || b.mood() == SuperiorEntity.BEATEN) {
				if (over == 0) {
					over = st;
				}
				return;
			}
			byStage[b.stage()]++;
			airborne += b.onGround() ? 0 : 1;
			if (b.actionKey() != lastKey) {
				lastKey = b.actionKey();
				doing[b.action()]++;
			}
			mostBots = Math.max(mostBots, p.serverLevel().getEntitiesOfClass(SpiderBotEntity.class, b.getBoundingBox().inflate(80)).size());
			if ((st - began) % 600 == 0) {
				System.out.printf(java.util.Locale.ROOT, "[HARNESS] %d s: %.0f of %.0f, stage %d, lost %.0f, died %d%n", (st - began) / 20, b.getHealth(), b.getMaxHealth(), b.stage(), lost, lives);
			}
			if (p.getY() < roof.y - 70) {
				p.teleportTo(p.serverLevel(), roof.x, roof.y, roof.z + 6, 180, 0);
			}
		});
	}

	/** Behind the player, so both are in the picture. */
	static void view(float partial) {
		if (!film || mc.player == null) {
			return;
		}
		SuperiorEntity him = null;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof SuperiorEntity s) {
				him = s;
			}
		}
		Vec3 a = mc.player.getPosition(partial).add(0, 1.2, 0), b = him == null ? a.add(0, 0, -4) : him.getPosition(partial).add(0, 1.2, 0), d = b.subtract(a).multiply(1, 0, 1);
		double far = Math.min(24, b.distanceTo(a));
		d = d.lengthSqr() < 1 ? new Vec3(0, 0, -1) : d.normalize();
		Vec3 want = a.lerp(b, .5).add(new Vec3(-d.z, 0, d.x).scale(4.5 + far * .55)).add(d.scale(-1.5 - far * .25)).add(0, 1.6 + far * .16, 0), to = a.lerp(b, .5);
		if (cam == null || cam.distanceTo(want) > 60) {
			cam = want;
			aimAt = to;
		}
		cam = cam.lerp(want, .05);
		aimAt = aimAt.lerp(to, .12);
		var wall = mc.level.clip(new net.minecraft.world.level.ClipContext(aimAt, cam, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player)); // not inside a wall
		camPos = wall.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? cam : wall.getLocation().lerp(aimAt, .12);
		camLook = aimAt;
	}

	static void fight(String what) {
		String[] w = what.split(":");
		String hero = w[1];
		fly = what.contains(":fly");
		boolean films = what.contains(":film");
		keys = hero.equals("kryptonian") ? SUPERMAN : hero.equals("thor") ? THOR : SENTRY;
		go(films ? 10 : 6);
		at(5, SuperiorActs::robot);
		at(200, () -> {
			me("otherearth no");
			server(p -> p.teleportTo(p.serverLevel(), roof.x, roof.y, roof.z + 6, 180, 0));
			me("projecthero power grant " + hero);
			heal = true; // until the count begins
			if (hero.equals("thor")) {
				server(p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.projecthero.mod.item.ModItems.MJOLNIR)));
			}
		});
		at(160, () -> {
			heal = false;
			server(p -> {
				p.setHealth(p.getMaxHealth());
				was = p.getHealth();
				SuperiorEntity s = him(p);
				System.out.println("[HARNESS] hero " + hero + " max " + p.getMaxHealth() + " mayfly " + p.getAbilities().mayfly + " him " + (s == null ? "none" : s.getHealth() + "/" + s.getMaxHealth()));
				p.server.tickRateManager().setTickRate(films ? 14 : 20);
				began = st;
				on = true;
			});
			if (films) {
				mc.options.hideGui = true;
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				film = true;
			}
		});
		if (films) {
			at(5, () -> IncursionFilm.film("fight_" + hero + (fly ? "_air" : ""), 1, 14));
			at(1300, IncursionFilm::stop);
			at(5, () -> server(p -> p.server.tickRateManager().setTickRate(20))); // and on to the end, to see how long it takes
		}
		for (int i = 0; i < 150; i++) {
			at(50, () -> {
				if (over > 0) {
					report();
					mc.stop();
				}
			});
		}
		at(10, SuperiorActs::report);
		at(10, () -> mc.stop());
	}

	private static boolean told;

	private static void report() {
		if (told) {
			return;
		}
		told = true;
		int t = (over > 0 ? over : st) - began;
		System.out.printf(java.util.Locale.ROOT, "[HARNESS] TABLE %s: %s after %.0f s, stages %d/%d/%d s, lost %.0f health (%.1f per 10 s), died %d, off the ground %d%%, most robots %d%n", what, over > 0 ? "beaten" : "NOT beaten", t / 20.0, byStage[1] / 20,
				byStage[2] / 20, byStage[3] / 20, lost, lost / t * 200, lives, airborne * 100 / Math.max(1, t), mostBots);
		String[] n = { "idle", "strike", "kick", "upper", "whip", "counter", "shots", "bomb", "yank", "hurl", "mines", "net", "blossom", "hide", "swing", "dodge", "open", "stage", "slash", "skewer", "grab", "hold", "guard", "bots", "jam", "kneel", "rise", "perch", "swoop",
				"zip", "air", "slam", "flurry", "tie" };
		StringBuilder b = new StringBuilder("[HARNESS] moves");
		for (int i = 0; i < n.length; i++) {
			if (doing[i] > 0) {
				b.append(' ').append(n[i]).append(' ').append(doing[i]);
			}
		}
		System.out.println(b);
	}
}
