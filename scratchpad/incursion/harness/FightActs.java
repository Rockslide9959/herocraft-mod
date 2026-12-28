package com.projecthero.mod.client;

import static com.projecthero.mod.client.IncursionFilm.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.entity.HaazarethEntity;
import com.projecthero.mod.incursion.entity.HexEntity;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.machines.Machines;
import com.projecthero.mod.incursion.machines.MachineState;
import com.projecthero.mod.incursion.other.OtherEarth;

import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * TEMP-HARNESS: scripted heroes, real players on the server without a game of their own, against the witches and Doom. The real player only looks on.
 * "fights": measures (log lines "[HARNESS] bout"). "fightfilm": pictures. "defsolo", "defduo": the whole half hour at the machines.
 */
final class FightActs {
	private static final int R = 1, G = 2, X = 3, Z = 4, V = 5, C = 6;

	/** A scripted hero: walks up to whoever they fight, swings, and presses one key after the other. */
	private static final class Bot {
		final String hero;
		final ServerPlayer p;
		int at, held, gap, falls, out;
		boolean away;
		float dealt, lost, last, least = 99;
		Mob foe;

		Bot(String hero, ServerPlayer p) {
			this.hero = hero;
			this.p = p;
		}
	}

	private record Bout(String name, int kind, int secs, String... heroes) {
	}

	private static final int HELIODOR = 0, EMERALD = 1, DOOM = 2, THREE = 3;
	private static final List<Bot> BOTS = new ArrayList<>();
	private static final List<Mob> FOES = new ArrayList<>();
	private static final List<Bout> TODO = new ArrayList<>();
	private static Bout now;
	private static int t, serial;
	private static volatile boolean done, defence;
	private static volatile UUID watched;
	private static volatile double back = 7, up = 3, side = 2;

	/** {slot, held ticks}: what each of them does over and over. */
	private static int[][] keys(String hero) {
		return switch (hero) {
			case "kryptonian" -> new int[][] { { R, 2 }, { R, 2 }, { R, 2 }, { R, 2 }, { G, 50 }, { R, 2 }, { R, 2 }, { C, 2 }, { Z, 30 } };
			case "sentry" -> new int[][] { { R, 2 }, { R, 2 }, { R, 2 }, { G, 30 }, { R, 2 }, { R, 2 }, { C, 2 }, { Z, 30 } };
			case "thor" -> new int[][] { { R, 2 }, { R, 2 }, { G, 2 }, { R, 2 }, { C, 2 }, { R, 2 }, { Z, 30 } };
			default -> new int[][] { { R, 2 }, { R, 2 }, { G, 20 }, { R, 2 }, { C, 2 }, { R, 2 }, { Z, 30 } };
		};
	}

	static ServerPlayer more(ServerPlayer p, String hero) {
		return join(p.server, p.serverLevel(), p.position(), hero).p;
	}

	private static Bot join(MinecraftServer server, ServerLevel level, Vec3 at, String hero) {
		GameProfile gp = new GameProfile(UUID.nameUUIDFromBytes(("bot" + serial).getBytes()), hero + "_" + serial++);
		ServerPlayer p = new ServerPlayer(server, level, gp, ClientInformation.createDefault());
		Connection c = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(c);
		server.getPlayerList().placeNewPlayer(c, p, CommonListenerCookie.createInitial(gp, false));
		p.teleportTo(level, at.x, at.y, at.z, 180, 0);
		p.setGameMode(GameType.SURVIVAL);
		System.out.println("[HARNESS] " + hero + ": " + PowerGrants.grantHero(p, hero));
		switch (hero) {
			case "thor" -> {
				com.projecthero.mod.worthiness.Worthiness.setScore(p, com.projecthero.mod.worthiness.Worthiness.TEST_WORTHY_SCORE);
				p.setAttached(ModAttachments.BOUND_HAMMER_ID, UUID.randomUUID());
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.projecthero.mod.item.ModItems.MJOLNIR));
			}
			case "hulk" -> {
				com.projecthero.mod.hulk.Hulk.setRage(p, 100);
				com.projecthero.mod.hulk.Hulk.transform(p, false);
			}
			case "kryptonian" -> com.projecthero.mod.kryptonian.Kryptonian.setSolar(p, 100);
			default -> { }
		}
		Bot b = new Bot(hero, p);
		b.last = p.getHealth();
		BOTS.add(b);
		if (watched == null) {
			watched = p.getUUID();
		}
		return b;
	}

	private static void leave(MinecraftServer server) {
		for (Bot b : BOTS) {
			server.getPlayerList().remove(b.p);
		}
		BOTS.clear();
		FOES.forEach(Entity::discard);
		FOES.clear();
		watched = null;
	}

	private static void begin(MinecraftServer server) {
		ServerLevel level = server.overworld();
		ServerPlayer me = server.getPlayerList().getPlayers().get(0);
		Vec3 o = Vec3.atBottomCenterOf(new BlockPos(0, me.getBlockY(), 0));
		o = new Vec3(o.x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0), o.z);
		for (int i = 0; i < now.heroes.length; i++) {
			join(server, level, o.add(i * 3 - 1, 0, 8), now.heroes[i]);
		}
		if (now.kind == DOOM) {
			IncursionDoomEntity d = IncursionDoomEntity.spawn(level, o, 0, now.heroes.length, (l, x) -> x.kneels());
			FOES.add(d);
		} else {
			for (int k = 0; k < (now.kind == THREE ? 3 : 1); k++) {
				if (now.kind == HELIODOR || now.kind == THREE && k == 0) {
					HeliodorEntity h = IncursionItems.HELIODOR.create(level);
					h.guard = true;
					h.setHome(o, 0);
					level.addFreshEntity(h);
					FOES.add(h);
				} else {
					HaazarethEntity w = (k < 2 ? IncursionItems.EMERALD : IncursionItems.AMETHYST).create(level);
					w.setHome(o.add(k * 3, 0, 0), 0, now.heroes.length);
					level.addFreshEntity(w);
					FOES.add(w);
				}
			}
		}
		for (Mob f : FOES) {
			f.setTarget(BOTS.get(0).p);
		}
		t = 0;
	}

	private static int empty, rests;

	private static boolean beaten(Mob m) {
		return !m.isAlive() || m.isRemoved() || m instanceof HaazarethEntity w && w.down() || m.getHealth() <= 1.01f;
	}

	private static void report(String when) {
		StringBuilder s = new StringBuilder();
		for (Mob f : FOES) {
			s.append(String.format(" %s %.0f/%.0f", f.getType().toShortString(), beaten(f) ? 0 : f.getHealth(), f.getMaxHealth()));
		}
		for (Bot b : BOTS) {
			s.append(String.format(" | %s hp %.0f/%.0f took %.0f (%.1f/s) fell %d", b.hero, b.p.getHealth(), b.p.getMaxHealth(), b.lost, b.lost * 20 / Math.max(1, t), b.falls));
		}
		System.out.println("[HARNESS] bout " + (now == null ? "defence" : now.name) + " " + when + " " + t / 20 + " s:" + s);
	}

	private static void tick(MinecraftServer server) {
		if (throne) {
			for (Bot b : List.copyOf(BOTS)) {
				b.p.hasChangedDimension(); // a real game answers after every change of worlds; until then nothing hurts them
				b.p.doTick();
				act(server, b);
			}
			t++;
			ServerLevel l = com.projecthero.mod.doctordoom.ThroneWorld.level(server);
			if (FOES.isEmpty() || FOES.get(0).isRemoved()) {
				FOES.clear();
				FOES.addAll(l.getEntitiesOfClass(IncursionDoomEntity.class, new net.minecraft.world.phys.AABB(com.projecthero.mod.incursion.battleworld.GodArena.O).inflate(60)));
				if (!FOES.isEmpty()) {
					t = 0;
				}
			}
			if (t % 20 == 0 && t < 1600 && !FOES.isEmpty() && FOES.get(0) instanceof IncursionDoomEntity g) {
				ServerPlayer q = BOTS.isEmpty() ? null : BOTS.get(BOTS.size() - 1).p;
				System.out.println("[HARNESS] god " + t / 20 + " s: move " + g.action() + " age " + g.actionAge() + " godhood " + g.godhood() + " target " + (g.getTarget() == null ? "none" : g.getTarget().getScoreboardName() + " " + String.format("%.1f", g.distanceTo(g.getTarget()))) + " lit " + com.projecthero.mod.incursion.battleworld.GodThrone.charged(0) + " " + com.projecthero.mod.incursion.battleworld.GodThrone.charged(1) + " " + com.projecthero.mod.incursion.battleworld.GodThrone.charged(2) + (q == null ? "" : " last: safe " + q.getAbilities().invulnerable + " " + q.isInvulnerable() + " mode " + q.gameMode.getGameModeForPlayer() + " effects " + q.getActiveEffects().size()));
			}
			if (t % 400 == 0) {
				report("in the throne world");
			}
			if (seen && FOES.isEmpty()) {
				System.out.println("[HARNESS] took by move " + BY + " health " + IncursionConfig.get().godHealth + " damage " + IncursionConfig.get().godDamage);
				report("OVER, back at " + BOTS.get(0).p.level().dimension().location() + " scene " + Cinematics.scene(BOTS.get(0).p));
				done = true;
				seen = false;
			}
			seen |= !FOES.isEmpty();
			return;
		}
		for (Bot b : List.copyOf(BOTS)) {
			if (defence) {
				b.p.hasChangedDimension(); // see above: without it whoever joined on the other Earth can't be hurt
			}
			b.p.doTick();
			act(server, b);
		}
		if (defence) {
			MachineState m = IncursionState.get(server).machines;
			ran |= m.running();
			if (ran && !m.running()) {
				report("DEFENCE OVER, lost " + m.lost);
				done = true;
				defence = ran = false;
				return;
			}
			if (m.running() && t % 100 == 0) {
				StringBuilder s = new StringBuilder("[HARNESS] guard " + t / 20 + " s breaking " + m.breaking[0] + "/" + m.breaking[1]);
				for (Bot b : BOTS) {
					int i = b.p.level() == server.overworld() ? 0 : 1;
					Mob f = foe(b);
					s.append(" | ").append(b.hero).append(" side ").append(i).append(" ").append(b.p.level().dimension().location().getPath()).append(b.p.isAlive() ? "" : " dead").append(b.p.isSpectator() ? " spectator" : "").append(Cinematics.playing(b.p) ? " scene" : "").append(" from it ").append(m.at[i] == null ? -1 : (int) Math.sqrt(b.p.distanceToSqr(Vec3.atBottomCenterOf(m.at[i])))).append(" foe ").append(f == null ? "none" : f.getName().getString() + " " + (int) f.distanceTo(b.p));
				}
				System.out.println(s);
			}
			if (++t % 600 == 0) {
				report("left " + m.left / 20 + " breaking " + m.breaking[0] + "/" + m.breaking[1] + " beaten " + m.beaten[0] + "/" + m.beaten[1] + " doom " + m.doom + " health " + java.util.Arrays.toString(m.health) + " running " + m.running() + " phase " + IncursionState.get(server).phase);
			}
			return;
		}
		if (now == null) {
			if (TODO.isEmpty()) {
				done = true;
				return;
			}
			now = TODO.remove(0);
			begin(server);
			return;
		}
		t++;
		if (now.kind == DOOM) {
			for (Bot b : BOTS) {
				if (b.out > 0 && --b.out == 0) {
					Entity f = FOES.get(0);
					b.p.teleportTo((ServerLevel) f.level(), f.getX() + 8, f.getY() + 1, f.getZ() + 8, 180, 0);
					b.p.setGameMode(GameType.SURVIVAL);
				}
			}
			if (t % 40 == 0 && t < 3000 && FOES.get(0) instanceof IncursionDoomEntity g) {
				Bot q = BOTS.get(0);
				System.out.println(String.format("[HARNESS] look %d s: move %d age %d stage %d hp %.0f at %s target %s | %s away %s hp %.0f at %s dist %.1f sees %s safe %d", t / 20, g.action(), g.actionAge(), g.stage(), g.getHealth(), g.blockPosition().toShortString(), g.getTarget() == null ? "none" : g.getTarget().getScoreboardName(), q.hero, q.away, q.p.getHealth(), q.p.blockPosition().toShortString(), g.distanceTo(q.p), g.hasLineOfSight(q.p), q.p.invulnerableTime));
			}
			empty = BOTS.stream().allMatch(b -> b.out > 0) ? empty + 1 : 0;
			if (empty == 220) { // all gone: he sits down
				Mob f = FOES.get(0);
				f.setHealth(Math.min(f.getMaxHealth(), f.getHealth() + f.getMaxHealth() * .1f));
				rests++;
			}
		}
		boolean over = FOES.stream().allMatch(FightActs::beaten);
		if (t % 400 == 0 || over) {
			report(over ? "BEATEN after" : "at");
		}
		if (over || t >= now.secs * 20) {
			System.out.println("[HARNESS] he sat down " + rests + " times, damage " + IncursionConfig.get().doomDamage);
			rests = empty = 0;
			report("END");
			leave(server);
			now = null;
		}
	}

	private static Mob foe(Bot b) {
		if (!defence) {
			return FOES.stream().filter(m -> !beaten(m)).min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(b.p))).orElse(null);
		}
		ServerLevel l = b.p.serverLevel();
		MachineState m = IncursionState.get(l.getServer()).machines;
		int s = l == l.getServer().overworld() ? 0 : 1;
		BlockPos at = m.at[s];
		Vec3 c = at == null || m.breaking[s] == 0 ? b.p.position() : Vec3.atBottomCenterOf(at);
		Mob best = null;
		for (Mob x : l.getEntitiesOfClass(Mob.class, b.p.getBoundingBox().inflate(70), x -> !beaten(x) && (x instanceof DoombotEntity || x instanceof HeliodorEntity || x instanceof HaazarethEntity || x instanceof IncursionDoomEntity))) {
			if (best == null || x.distanceToSqr(c) < best.distanceToSqr(c)) {
				best = x;
			}
		}
		return best;
	}

	private static int crossed;
	private static boolean ran;
	private static boolean throne;

	/** What somebody who plays well does about his moves, three times of four. True: busy with that. */
	private static boolean dodges(Bot b) {
		ServerPlayer p = b.p;
		ServerLevel l = p.serverLevel();
		if (Math.floorMod((l.getGameTime() / 90) * 31 + b.p.getId() * 7L, 4) == 0) {
			return false;
		}
		for (HexEntity h : l.getEntitiesOfClass(HexEntity.class, p.getBoundingBox().inflate(7), h -> h.kind() == HexEntity.MARK || h.kind() == HexEntity.ROT || h.kind() == HexEntity.CLOUD)) {
			Vec3 d = p.position().subtract(h.position()).multiply(1, 0, 1);
			if (d.length() < h.size() + .6) {
				Vec3 to = p.position().add((d.lengthSqr() < .01 ? new Vec3(1, 0, 0) : d.normalize()).scale(.32));
				p.setPos(to.x, to.y, to.z);
				return true;
			}
		}
		if (!throne) {
			return false;
		}
		for (IncursionDoomEntity g : l.getEntitiesOfClass(IncursionDoomEntity.class, p.getBoundingBox().inflate(80))) {
			double y = com.projecthero.mod.incursion.battleworld.GodArena.O.getY();
			int a = g.actionAge();
			if (g.action() == IncursionDoomEntity.KNEEL) {
				int beat = Math.floorMod(a - IncursionDoomEntity.BEAT_1, IncursionDoomEntity.BEATS);
				boolean air = beat > 14 || beat < 3;
				p.setPos(p.getX(), air ? y + 1.1 : y, p.getZ());
				p.setOnGround(!air);
			} else if (g.action() == IncursionDoomEntity.SUN && a > 45 && a < IncursionDoomEntity.SUN_AT + 2) {
				Vec3 sun = com.projecthero.mod.incursion.battleworld.GodThrone.sun(), mid = Vec3.atBottomCenterOf(com.projecthero.mod.incursion.battleworld.GodArena.O);
				for (int i = 0; i < 72; i++) {
					double w = i * Math.PI / 36;
					Vec3 at = mid.add(Math.cos(w) * 16, 0, Math.sin(w) * 16);
					if (l.clip(new net.minecraft.world.level.ClipContext(sun, at.add(0, 1.6, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
						Vec3 go = at.subtract(p.position());
						double d = go.length();
						Vec3 to = p.position().add(go.scale(Math.min(1, .5 / Math.max(.01, d))));
						p.setPos(to.x, to.y, to.z);
						return true;
					}
				}
			}
		}
		return false;
	}

	/** The source this one looks after just now, or null: everybody but the last one, as long as they shine. */
	private static Vec3 source(Bot b) {
		if (!throne) {
			return null;
		}
		int me = BOTS.indexOf(b), n = BOTS.size();
		Vec3 best = null;
		for (int i = 0; i < 3; i++) {
			float c = com.projecthero.mod.incursion.battleworld.GodThrone.charged(i);
			if (c < 0) {
				return null;
			}
			if (n >= 4 ? me == i : i % n == me && (best == null || c < 1)) {
				best = com.projecthero.mod.incursion.battleworld.GodThrone.spot(i);
			}
		}
		return best;
	}

	/** What each of his moves took off them, by its number. */
	private static final java.util.TreeMap<Integer, Float> BY = new java.util.TreeMap<>();

	private static void act(MinecraftServer server, Bot b) {
		ServerPlayer p = b.p;
		p.serverLevel().getChunkSource().move(p); // the land round them runs only if the game knows where they are
		if (!p.isAlive() || p.isSpectator() || Cinematics.playing(p)) {
			b.last = p.getHealth();
			return;
		}
		p.getFoodData().setFoodLevel(18);
		float h = p.getHealth() + p.getAbsorptionAmount();
		if (h < b.last) {
			b.lost += b.last - h;
			if (throne && !FOES.isEmpty() && FOES.get(0) instanceof IncursionDoomEntity g) {
				BY.merge(g.action(), b.last - h, Float::sum);
			}
			b.least = Math.min(b.least, h);
		}
		b.last = h;
		if (defence && crossed-- <= 0 && BOTS.size() == 1) { // one alone goes where the machine is breaking
			MachineState m = IncursionState.get(server).machines;
			int s = p.level() == server.overworld() ? 0 : 1;
			if (m.breaking[1 - s] > 60 && m.breaking[s] < 60 && gate(s) instanceof HexEntity g) {
				p.setPos(g.position());
				crossed = 200;
				System.out.println("[HARNESS] goes to side " + (1 - s) + " at " + t / 20);
				return;
			}
		}
		if (defence && gate(p.level() == server.overworld() ? 0 : 1) instanceof Entity g && g.distanceTo(p) < 5) { // nobody walks through it by mistake
			Vec3 off = p.position().subtract(g.position()).multiply(1, 0, 1);
			off = g.position().add((off.lengthSqr() < .01 ? new Vec3(1, 0, 0) : off.normalize()).scale(5.1));
			p.setPos(off.x, p.getY(), off.z);
		}
		boolean dodge = dodges(b);
		Vec3 stay = dodge ? null : source(b);
		if (!throne && now != null && now.kind == DOOM && !FOES.isEmpty()) { // nearly down: away until it is better
			b.away = b.away ? p.getHealth() < p.getMaxHealth() * .8f : p.getHealth() < p.getMaxHealth() * .4f;
			if (b.away && !dodge) {
				Vec3 off = p.position().subtract(FOES.get(0).position()).multiply(1, 0, 1);
				if (off.length() < 22) {
					Vec3 q = p.position().add((off.lengthSqr() < .01 ? new Vec3(1, 0, 0) : off.normalize()).scale(.45));
					p.setPos(q.x, q.y, q.z);
				}
				return;
			}
		}
		if (throne && !FOES.isEmpty()) { // nearly down: away from him until it is better, as anybody would
			b.away = b.away ? p.getHealth() < p.getMaxHealth() * .8f : p.getHealth() < p.getMaxHealth() * .4f;
			Vec3 mid = Vec3.atBottomCenterOf(com.projecthero.mod.incursion.battleworld.GodArena.O), off = p.position().subtract(FOES.get(0).position()).multiply(1, 0, 1);
			if (b.away && stay == null && !dodge) {
				if (off.length() < 18) {
					Vec3 to = p.position().add((off.lengthSqr() < .01 ? new Vec3(1, 0, 0) : off.normalize()).scale(.45)), r = to.subtract(mid).multiply(1, 0, 1);
					if (r.length() > 19) { // along the edge
						double w = Math.atan2(r.z, r.x) + .025 * (b.p.getId() % 2 == 0 ? 1 : -1);
						to = mid.add(Math.cos(w) * 19, to.y - mid.y, Math.sin(w) * 19);
					}
					p.setPos(to.x, to.y, to.z);
				}
				return;
			}
		}
		if (stay != null && p.distanceToSqr(stay) > 1.2) {
			Vec3 go = stay.subtract(p.position()), to = p.position().add(go.normalize().scale(Math.min(.5, go.length())));
			p.setPos(to.x, to.y, to.z);
		}
		Mob f = foe(b);
		if (f == null) {
			if (p.isShiftKeyDown()) {
				p.setShiftKeyDown(false);
			}
			return;
		}
		Vec3 to = f.position().subtract(p.position());
		double d = to.length();
		if (d > 2.4 && !dodge && stay == null) {
			Vec3 step = to.normalize().scale(Math.min(.5, d - 2.2));
			p.setPos(p.getX() + step.x, p.getY() + step.y, p.getZ() + step.z);
		}
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		Vec3 look = f.getBoundingBox().getCenter().subtract(p.getEyePosition());
		p.setYRot((float) Math.toDegrees(Math.atan2(-look.x, look.z)));
		p.setYHeadRot(p.getYRot());
		p.setXRot((float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z))));
		if (d < 3.6 && p.getAttackStrengthScale(0) >= 1) {
			p.swing(InteractionHand.MAIN_HAND, true);
			p.attack(f);
		}
		int[][] ks = keys(b.hero);
		int[] k = ks[b.at % ks.length];
		if (b.gap > 0) {
			b.gap--;
			return;
		}
		if (b.held == 0) {
			AbilityRouter.handleInput(p, k[0], true);
		}
		if (++b.held > k[1]) {
			AbilityRouter.handleInput(p, k[0], false);
			b.held = 0;
			b.at++;
			b.gap = 4;
		}
	}

	private static HexEntity gate(int side) {
		try {
			var f = Class.forName("com.projecthero.mod.incursion.machines.Defence").getDeclaredField("GATES");
			f.setAccessible(true);
			return ((HexEntity[]) f.get(null))[side];
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static boolean seen;

	/** The god against {@code heroes}, through the door and all. */
	static void god(String... heroes) {
		prepare(20);
		at(60, () -> server(p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "battleworld begin")));
		at(40, () -> server(p -> {
			Cinematics.stop(p);
			p.setGameMode(GameType.SPECTATOR);
		}));
		at(100, () -> server(p -> {
			now = new Bout("God Emperor Doom against " + String.join(", ", heroes), DOOM, 0);
			ServerLevel l = p.serverLevel();
			double x = com.projecthero.mod.incursion.battleworld.Lands.originX(com.projecthero.mod.incursion.battleworld.BattleworldState.get(p.server).epoch);
			p.teleportTo(l, x, 130, 140, 180, 20);
			for (int i = 0; i < heroes.length; i++) {
				join(p.server, l, new Vec3(x + .5 + i * 1.5, 122, 129.5), heroes[i]);
			}
			throne = true;
		}));
		at(160, () -> server(p -> { // whoever joins wakes in the camp first
			double x = com.projecthero.mod.incursion.battleworld.Lands.originX(com.projecthero.mod.incursion.battleworld.BattleworldState.get(p.server).epoch);
			for (int i = 0; i < BOTS.size(); i++) {
				ServerPlayer q = BOTS.get(i).p;
				Cinematics.stop(q);
				q.setGameMode(GameType.SURVIVAL);
				q.teleportTo(p.serverLevel(), x + .5 + i * 1.5, 122, 129.5, 180, 0);
			}
		}));
		at(100, () -> server(p -> p.server.getCommands().performPrefixedCommand(BOTS.get(0).p.createCommandSourceStack().withPermission(4), "battleworld sources")));
		at(60, () -> server(p -> StoryActs.door(BOTS.get(0).p)));
		at(40, () -> server(p -> StoryActs.door(BOTS.get(0).p)));
		for (int i = 0; i < 3; i++) { // they don't watch the scenes
			at(150, () -> server(p -> {
				for (Bot b : BOTS) {
					System.out.println("[HARNESS] " + b.p.level().dimension().location() + " " + b.p.blockPosition() + " scene " + Cinematics.scene(b.p));
					Cinematics.stop(b.p);
				}
			}));
		}
		at(60, () -> server(p -> {
			done = false;
			try { // the way there is closed for whoever flies about
				var m = Class.forName("com.projecthero.mod.incursion.battleworld.ClosedWorld").getDeclaredMethod("moving", Runnable.class);
				m.setAccessible(true);
				m.invoke(null, (Runnable) () -> p.teleportTo(com.projecthero.mod.doctordoom.ThroneWorld.level(p.server), com.projecthero.mod.incursion.battleworld.GodArena.O.getX(), 112, 24, 180, 35));
			} catch (ReflectiveOperationException x) {
				x.printStackTrace(System.out);
			}
			System.out.println("[HARNESS] camera in " + p.level().dimension().location());
			report("begins");
			watched = BOTS.get(BOTS.size() - 1).p.getUUID();
		}));
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(m -> {
			if (recording) {
				Vec3 o = Vec3.atBottomCenterOf(com.projecthero.mod.incursion.battleworld.GodArena.O);
				mc.options.hideGui = true;
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				camPos = o.add(3, 13, 17);
				camLook = o.add(0, 1, -1);
			}
		});
		at(40, () -> {
			recording = true;
			film("g1_four_against_the_god", .75, 14);
		});
		at(900, () -> {
			stop();
			server(p -> p.server.tickRateManager().setTickRate(100));
		});
		until(900);
	}

	private static boolean recording;

	private static void prepare(int rate) {
		at(20, () -> {
			own();
			cmd("gamerule doMobSpawning false");
			cmd("gamerule projectheroSpawnCallings false");
			cmd("time set 1000");
			server(p -> {
				p.setGameMode(GameType.SPECTATOR);
				p.server.tickRateManager().setTickRate(rate);
			});
			ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(net.minecraft.resources.ResourceLocation.parse("a:first"), net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
			ServerLivingEntityEvents.ALLOW_DEATH.register(net.minecraft.resources.ResourceLocation.parse("a:first"), (e, source, amount) -> {
				for (Bot b : BOTS) {
					if (b.p == e) {
						b.falls++;
						if (!defence && !throne && now != null && now.kind == DOOM) { // the road, or the way back from their bed
							b.lost += b.last;
							b.out = 20 * (b.falls == 1 ? 45 : 100);
							b.p.setHealth(b.p.getMaxHealth());
							b.p.setGameMode(GameType.SPECTATOR);
							b.last = b.p.getHealth();
							return false;
						}
						if (!defence && !throne) { // stands up at once, counted
							b.lost += b.last;
							b.p.setHealth(b.p.getMaxHealth());
							b.last = b.p.getHealth();
							return false;
						}
					}
				}
				return true;
			});
			ServerTickEvents.END_SERVER_TICK.register(s -> {
				try {
					tick(s);
				} catch (Throwable x) {
					System.out.println("[HARNESS] ERROR " + x);
					x.printStackTrace(System.out);
					done = true;
				}
			});
		});
	}

	/** Every half second: is it over? */
	private static void until(int secs) {
		for (int i = 0; i < secs * 2; i++) {
			at(10, () -> {
				if (done) {
					server(p -> leave(p.server));
					mc.stop();
				}
			});
		}
		at(10, () -> {
			report("the time is up");
			mc.stop();
		});
	}

	static void measure() {
		for (String h : new String[] { "sentry", "kryptonian", "thor", "hulk", "viltrumite" }) {
			TODO.add(new Bout(h + " against Heliodor", HELIODOR, 90, h));
			TODO.add(new Bout(h + " against Doom", DOOM, 180, h));
		}
		TODO.add(new Bout("Sentry against Emerald", EMERALD, 90, "sentry"));
		TODO.add(new Bout("Superman against all three", THREE, 90, "kryptonian"));
		TODO.add(new Bout("Superman and Thor against Doom", DOOM, 900, "kryptonian", "thor"));
		TODO.add(new Bout("Sentry and Hulk against Doom", DOOM, 900, "sentry", "hulk"));
		TODO.add(new Bout("Viltrumite and Superman against Doom", DOOM, 900, "viltrumite", "kryptonian"));
		TODO.add(new Bout("three against Doom", DOOM, 900, "viltrumite", "kryptonian", "thor"));
		prepare(100);
		until(850);
	}

	static void doomLook() {
		TODO.add(new Bout("Superman alone against Doom", DOOM, 150, "kryptonian"));
		TODO.add(new Bout("Thor alone against Doom", DOOM, 150, "thor"));
		prepare(60);
		until(200);
	}

	/** Two and three against Doom, who come back after a fall as slowly as people do. */
	static void doom() {
		TODO.add(new Bout("Superman alone against Doom", DOOM, 600, "kryptonian"));
		TODO.add(new Bout("Superman and Thor against Doom", DOOM, 1200, "kryptonian", "thor"));
		TODO.add(new Bout("Sentry and Hulk against Doom", DOOM, 1200, "sentry", "hulk"));
		TODO.add(new Bout("Viltrumite and Superman against Doom", DOOM, 1200, "viltrumite", "kryptonian"));
		prepare(100);
		until(900);
	}

	/** Behind the watched hero, towards what they fight. */
	private static void follow() {
		if (mc.level == null || watched == null) {
			return;
		}
		var p = mc.level.getPlayerByUUID(watched);
		if (p == null) {
			return;
		}
		LivingEntity f = null;
		for (Entity e : mc.level.entitiesForRendering()) {
			if ((e instanceof HeliodorEntity || e instanceof HaazarethEntity || e instanceof IncursionDoomEntity || e instanceof DoombotEntity) && e.isAlive() && (f == null || e.distanceToSqr(p) < f.distanceToSqr(p))) {
				f = (LivingEntity) e;
			}
		}
		Vec3 a = p.position(), b = f == null ? a.add(0, 0, -4) : f.position(), d = b.subtract(a).multiply(1, 0, 1);
		d = d.lengthSqr() < .01 ? new Vec3(0, 0, -1) : d.normalize();
		Vec3 m = a.lerp(b, .5).add(0, 1.2, 0), want = m.add(d.scale(-back)).add(-d.z * side, up, d.x * side);
		camPos = camPos == null ? want : camPos.lerp(want, .12);
		camLook = camLook == null ? m : camLook.lerp(m, .2);
		mc.options.hideGui = true;
		mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
	}

	private static void clip(String name, Bout b, int secs) {
		at(20, () -> {
			own();
			server(p -> {
				if (now != null) {
					leave(p.server);
					now = null;
				}
				p.teleportTo(p.serverLevel(), 0, p.getY(), 14, 180, 0);
				TODO.add(b);
			});
		});
		at(30, () -> film(name, .75, 14));
		at(secs * 20, () -> {
			stop();
			server(p -> report("filmed"));
		});
	}

	static void pictures() {
		prepare(20);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(m -> follow());
		clip("w1_witch_and_superman", new Bout("film", HELIODOR, 300, "kryptonian"), 22);
		clip("w2_three_witches_and_sentry", new Bout("film", THREE, 300, "sentry"), 18);
		clip("d1_doom_against_two", new Bout("film", DOOM, 300, "kryptonian", "thor"), 26);
		at(20, () -> mc.stop());
	}

	static void defence(String... heroes) {
		prepare(20);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(m -> follow());
		at(10, () -> server(p -> {
			defence = true;
			done = false;
			IncursionState st = IncursionState.get(p.server);
			st.phase = IncursionState.Phase.COUNTDOWN;
			st.total = st.remaining = 4 * 24000;
			st.answer = OtherEarth.YES;
			st.setDirty();
			p.setGameMode(GameType.CREATIVE);
		}));
		at(60, () -> server(p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "incursionmachines set")));
		at(60, () -> server(p -> {
			p.setGameMode(GameType.SPECTATOR);
			MachineState m = IncursionState.get(p.server).machines;
			for (int i = 0; i < heroes.length; i++) {
				ServerLevel l = i == 0 ? p.server.overworld() : OtherEarth.level(p.server);
				Vec3 o = Vec3.atBottomCenterOf(m.at[i]);
				join(p.server, l, o.add(0, 0, 4), heroes[i]);
			}
			p.teleportTo(p.server.overworld(), m.at[0].getX(), m.at[0].getY() + 8, m.at[0].getZ() + 10, 180, 30);
		}));
		at(60, () -> server(p -> p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), "incursionmachines start")));
		at(420, () -> film("b1_wave_at_the_machine", .75, 14));
		at(480, () -> {
			stop();
			server(p -> report("the first wave"));
		});
		at(10, () -> server(p -> p.server.tickRateManager().setTickRate(100)));
		until(800);
	}
}
