package com.projecthero.mod.incursion.battleworld;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.incursion.entity.HexEntity;
import com.projecthero.mod.incursion.entity.LoadEntity;
import com.projecthero.mod.incursion.entity.WarSoldierEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: Battleworld's wars. One every three days (an hour with somebody online): the horn sounds five minutes before, the players say where
 * and whether they come, and then it goes on for ten minutes at most. Four kinds, never the same twice in a row: {@link #BANNERS}, {@link #DEFEND},
 * {@link #RAID}, {@link #DUEL}. Winning brings food and Doom Tokens and halves the watch at that land's vault; nobody showing up loses it.
 * Only the calendar is saved: a war that a restart interrupts is called again five minutes later.
 */
public final class War {
	public static final int BANNERS = 0, DEFEND = 1, RAID = 2, DUEL = 3;
	public static final String[] KINDS = { "banners", "defend", "raid", "duel" };
	public static final int HORN = 6000, LENGTH = 12000, SHOW_UP = 1200, BACK = 300;
	/** How many of a side stand on the field at once, and how many a side has. */
	private static final int AT_ONCE = 15, ARMY = 30;
	private static final int CRATES = 5, LIVES = 3, HALL = 100;
	/** From the middle of a battlefield: where our side starts (south), and theirs. */
	private static final int START = 46;

	/** What somebody has done in this war, and when they fell (-1: they stand). */
	private static final class Fighter {
		float points;
		int fell = -1;
		int catapult;
	}

	private static final Map<UUID, Fighter> FIGHTERS = new HashMap<>();
	/** Who said they would come. */
	private static final Set<UUID> COMING = new HashSet<>();
	private static final ServerBossEvent BAR = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
	private static boolean on;
	/** How long the war lasts, and how long somebody has been on the field: who comes late still finds the armies. */
	private static int age, met, kind, target, ours, theirs, wave, lives, hall, twist, delivered;
	/** Banners: -100 theirs to 100 ours. */
	private static final int[] HELD = new int[3];
	private static final LoadEntity[] LOADS = new LoadEntity[CRATES];
	private static UUID champion, duellist;
	private static boolean commander;

	private War() {
	}

	static void clear() {
		stop();
		COMING.clear();
	}

	/** The field empties. */
	static void stop() {
		on = false;
		age = met = 0;
		FIGHTERS.clear();
		BAR.removeAllPlayers();
		champion = duellist = null;
		for (int i = 0; i < CRATES; i++) {
			if (LOADS[i] != null) {
				LOADS[i].discard();
			}
			LOADS[i] = null;
		}
	}

	public static boolean running() {
		return on;
	}

	static int kind() {
		return on ? kind : -1;
	}

	static int target() {
		return on ? target : -1;
	}

	static boolean coming(ServerPlayer p) {
		return COMING.contains(p.getUUID());
	}

	/** {@code p} is in a war now: no patrols. */
	static boolean busy(ServerPlayer p) {
		return on && FIGHTERS.containsKey(p.getUUID());
	}

	static void left(ServerPlayer p) {
		FIGHTERS.remove(p.getUUID());
		BAR.removePlayer(p);
		drop(p);
	}

	// ================================================================ the calendar

	static void tick(ServerLevel level, BattleworldState st) {
		if (on) {
			fight(level, st);
			return;
		}
		if (GodThrone.running()) {
			return;
		}
		int was = st.nextWar--;
		if (was % 100 == 0) {
			st.setDirty();
		}
		if (was == HORN) {
			horn(level, st);
		} else if (was == 1200) {
			call(level, "soon");
		} else if (st.nextWar <= 0) {
			begin(level, st, -1, -1);
		}
	}

	private static void horn(ServerLevel level, BattleworldState st) {
		COMING.clear();
		Battleworld.sound(level.getServer(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(1).value(), 2, 0.8f);
		for (ServerPlayer p : level.players()) {
			Battleworld.title(p, Component.translatable("title.projecthero.battleworld.horn").withStyle(ChatFormatting.GOLD), Component.translatable("title.projecthero.battleworld.horn.sub"));
		}
		call(level, "horn");
	}

	/** The news, with the buttons that answer it. */
	private static void call(ServerLevel level, String key) {
		BattleworldState st = BattleworldState.get(level.getServer());
		MutableComponent t = Component.translatable("message.projecthero.war." + key).withStyle(ChatFormatting.GOLD).append(" ").append(button("front", "/battleworld front", ChatFormatting.GREEN));
		for (int l = 0; l < 4; l++) {
			if (l != st.faction) {
				t.append(" ").append(vote(l));
			}
		}
		Battleworld.tell(level.getServer(), t);
	}

	private static Component vote(int land) {
		return Component.literal("[").append(Battleworld.land(land)).append("]").withStyle(s -> s.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/battleworld vote " + Lands.NAMES[land])));
	}

	private static Component button(String key, String run, ChatFormatting ink) {
		return Component.translatable("message.projecthero.war.button." + key).withStyle(s -> s.withColor(ink).withBold(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, run)));
	}

	/** Somebody wants to fight {@code land} next. */
	static void vote(ServerPlayer p, BattleworldState st, int land) {
		if (land < 0 || land > 3 || land == st.faction || on) {
			return;
		}
		st.votes.put(p.getUUID(), land);
		p.displayClientMessage(Component.translatable("message.projecthero.war.voted", Battleworld.land(land)).withStyle(ChatFormatting.AQUA), true);
	}

	/** "I'm coming" before the war, or "take me there" while it goes on. */
	static void front(ServerPlayer p, BattleworldState st) {
		if (!st.closed || p.level().dimension() != ClosedWorld.BATTLEWORLD) {
			return;
		}
		if (on) {
			enter(p.serverLevel(), st, p);
		} else if (st.nextWar > HORN) {
			WarSoldiers.say(p, "no_war", ChatFormatting.GRAY);
		} else {
			COMING.add(p.getUUID());
			WarSoldiers.say(p, "coming", ChatFormatting.GREEN);
		}
	}

	// ================================================================ it begins

	/** Starts a war at once; {@code k}, {@code t} below 0: chosen by the rules. */
	static void begin(ServerLevel level, BattleworldState st, int k, int t) {
		stop();
		on = true;
		var r = level.random;
		if (k < 0) {
			do {
				k = r.nextInt(4);
			} while (k == st.lastKind);
		}
		if (t < 0) {
			int[] n = new int[4];
			st.votes.values().forEach(v -> n[v]++);
			List<Integer> best = new ArrayList<>();
			for (int l = 0; l < 4; l++) {
				if (l != st.faction && (best.isEmpty() || n[l] >= n[best.get(0)])) {
					if (!best.isEmpty() && n[l] > n[best.get(0)]) {
						best.clear();
					}
					best.add(l);
				}
			}
			t = best.get(r.nextInt(best.size())); // no votes: all three alike, so Doom picks
		}
		kind = k;
		target = t;
		st.lastKind = k;
		st.votes.clear();
		st.wars++;
		st.weakened = -1;
		st.nextWar = HORN; // what a restart would find: called again soon
		st.setDirty();
		twist = st.wars % 3 == 0 ? 1 + r.nextInt(2) : 0;
		int extra = Math.max(0, COMING.size() - 1);
		ours = ARMY + (st.lostInRow >= 2 ? 15 : 0);
		theirs = ARMY + extra * 10;
		wave = delivered = 0;
		lives = LIVES;
		hall = HALL + st.upgrades[0] * 40;
		commander = false;
		java.util.Arrays.fill(HELD, 0);
		Battleworld.sound(level.getServer(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(), 2, 1);
		Battleworld.tell(level.getServer(), Component.translatable("message.projecthero.war.begins." + KINDS[kind], Battleworld.land(target)).withStyle(ChatFormatting.GOLD).append(" ").append(button("front", "/battleworld front", ChatFormatting.GREEN)));
		if (twist > 0) {
			Battleworld.tell(level.getServer(), Component.translatable("message.projecthero.war.twist." + twist).withStyle(ChatFormatting.GREEN));
		}
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (COMING.contains(p.getUUID())) {
				enter(level, st, p);
			}
		}
		COMING.clear();
		if (kind == RAID) {
			for (int i = 0; i < CRATES; i++) {
				LOADS[i] = LoadEntity.create(level, spot(st, (i - 2) * 9, -START + 6).add(0, 0.6, 0), LoadEntity.CRATE, null, 0);
			}
		}
		ProjectHeroMod.LOGGER.info("[ProjectHero] war {}: {} against {} (twist {})", st.wars, KINDS[kind], Lands.NAMES[target], twist);
	}

	private static Lands.Site place(BattleworldState st) {
		return kind == DEFEND ? Lands.CAMPS[st.faction] : Lands.FIELDS[target];
	}

	private static Vec3 spot(BattleworldState st, double x, double z) {
		return Vec3.atBottomCenterOf(Lands.feet(st.epoch, place(st), x, z));
	}

	private static void enter(ServerLevel level, BattleworldState st, ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator() || Cinematics.playing(p)) {
			return;
		}
		if (Sources.carries(p)) {
			WarSoldiers.say(p, "source_first", ChatFormatting.RED);
			return;
		}
		Fighter f = FIGHTERS.computeIfAbsent(p.getUUID(), u -> new Fighter());
		f.fell = -1;
		p.stopRiding();
		Vec3 at = kind == DEFEND ? spot(st, level.random.nextInt(9) - 4, 12) : spot(st, level.random.nextInt(17) - 8, START - 4);
		p.teleportTo(level, at.x, at.y, at.z, 180, 0);
		p.resetFallDistance();
		Battleworld.title(p, Component.translatable("title.projecthero.war." + KINDS[kind]).withStyle(ChatFormatting.GOLD), Component.translatable("title.projecthero.war." + KINDS[kind] + ".sub"));
	}

	/** They did something for the war. */
	static void worked(ServerPlayer p, float points) {
		Fighter f = on ? FIGHTERS.get(p.getUUID()) : null;
		if (f != null) {
			f.points += points;
		}
	}

	// ================================================================ and goes on

	private static void fight(ServerLevel level, BattleworldState st) {
		age++;
		Vec3 mid = spot(st, 0, 0);
		List<ServerPlayer> here = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			Fighter f = FIGHTERS.get(p.getUUID());
			if (f == null) {
				if (age % 20 == 0 && p.isAlive() && !p.isSpectator() && p.position().subtract(mid).horizontalDistance() < 54) { // came on foot
					FIGHTERS.put(p.getUUID(), new Fighter());
				}
				continue;
			}
			if (!p.isAlive()) {
				if (f.fell < 0) {
					f.fell = 0;
					ours = Math.max(0, ours - 5);
					drop(p);
					if (p.getUUID().equals(duellist)) {
						lost(level, p);
					}
				}
				continue;
			}
			if (f.fell >= 0) { // awake in the camp: fifteen seconds, then back
				if (++f.fell > BACK) {
					enter(level, st, p);
				} else if (f.fell % 20 == 0) {
					p.displayClientMessage(Component.translatable("message.projecthero.war.back", (BACK - f.fell) / 20 + 1).withStyle(ChatFormatting.GOLD), true);
				}
				continue;
			}
			if (p.position().subtract(mid).horizontalDistance() < 90) {
				here.add(p);
			}
		}
		if (age % 20 == 0) {
			bar(level, st);
		}
		if (FIGHTERS.isEmpty() && age > SHOW_UP) {
			end(level, st, false);
			return;
		}
		if (here.isEmpty()) {
			if (age > LENGTH) {
				end(level, st, false);
			}
			return;
		}
		if (met == 0 && !level.isPositionEntityTicking(BlockPos.containing(mid))) { // somebody comes, but the field isn't awake yet
			return;
		}
		met++;
		switch (kind) {
			case BANNERS -> banners(level, st, here, mid);
			case DEFEND -> defend(level, st, here, mid);
			case RAID -> raid(level, st, here, mid);
			default -> duel(level, st, here, mid);
		}
		if (on && twist > 0) {
			twist(level, st, here, mid);
		}
	}

	private static int count(ServerLevel level, Vec3 mid, boolean mine) {
		int n = 0;
		for (WarSoldierEntity s : WarSoldiers.group(level, "war", mid, 76)) {
			n += s.ours() == mine ? 1 : 0;
		}
		return n;
	}

	/** Keeps both sides at {@link #AT_ONCE} while they have somebody left. Endless: banners are held until the end. */
	private static void reinforce(ServerLevel level, BattleworldState st, Vec3 mid, boolean endless, int most) {
		if (age % 60 != 1) {
			return;
		}
		for (int side = 0; side < 2; side++) {
			boolean mine = side == 0;
			int army = mine ? st.faction : target, full = army == Lands.DEAD ? most * 3 / 2 : army == Lands.COLONY ? most * 2 / 3 : most;
			int n = Math.min(met < 5 ? full : 5, full - count(level, mid, mine));
			for (int i = 0; i < n; i++) {
				if (mine ? ours <= 0 : theirs <= 0) {
					break;
				}
				if (!endless) {
					if (mine) {
						ours--;
					} else {
						theirs--;
					}
				}
				boolean shoots = i % 5 == 4 && army != Lands.DEAD;
				double x = level.random.nextInt(61) - 30, z = (mine ? 1 : -1) * (START - level.random.nextInt(8));
				WarSoldierEntity s = WarSoldiers.send(level, mid.x + x, mid.z + z, army, shoots ? WarSoldierEntity.SHOOTER : WarSoldierEntity.FIGHTER, mine, "war");
				if (s != null) {
					if (mine && st.upgrades[2] > 0) {
						s.tougher(1 + st.upgrades[2] * 0.35);
					}
					s.goal = shoots ? s.position().add(0, 0, mine ? -16 : 16) : mid;
				}
			}
		}
		if (met < 5) {
			for (int i = 0; i < st.heroes; i++) {
				WarSoldierEntity h = WarSoldiers.send(level, mid.x + i * 3 - 6, mid.z + START - 8, st.faction, WarSoldierEntity.HERO, true, "war");
				if (h != null) {
					h.goal = mid;
				}
			}
			st.heroes = 0;
			st.setDirty();
		}
	}

	/** Halfway their champion comes, and goes for whoever does the most (if that is far more than anybody else). */
	private static void leader(ServerLevel level, BattleworldState st, Vec3 mid, int when) {
		if (!commander && age > when) {
			commander = true;
			WarSoldierEntity c = WarSoldiers.send(level, mid.x, mid.z - START + 4, target, WarSoldierEntity.COMMANDER, false, "war");
			if (c != null) {
				c.goal = mid;
				c.tougher(1 + 0.4 * Math.max(0, FIGHTERS.size() - 1));
				champion = c.getUUID();
				Battleworld.tell(level.getServer(), Component.translatable("message.projecthero.war.champion", c.getDisplayName()).withStyle(ChatFormatting.RED));
			}
		}
		if (age % 100 == 0 && champion != null && level.getEntity(champion) instanceof WarSoldierEntity c) {
			List<Map.Entry<UUID, Fighter>> l = FIGHTERS.entrySet().stream().sorted(Comparator.comparingDouble(e -> -e.getValue().points)).toList();
			c.hunts = !l.isEmpty() && l.get(0).getValue().points > 15 && (l.size() < 2 || l.get(0).getValue().points > l.get(1).getValue().points * 2) ? l.get(0).getKey() : null;
		}
	}

	// ---------------------------------------------------------------- three banners

	private static void banners(ServerLevel level, BattleworldState st, List<ServerPlayer> here, Vec3 mid) {
		reinforce(level, st, mid, true, AT_ONCE);
		leader(level, st, mid, LENGTH / 2);
		if (age % 10 == 0) {
			int us = 0, them = 0;
			for (int i = 0; i < 3; i++) {
				Vec3 b = mid.add((i - 1) * 28, 0, 0);
				int pull = 0;
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(b, b).inflate(5, 4, 5), LivingEntity::isAlive)) {
					if (e instanceof WarSoldierEntity s) {
						pull += s.ours() ? 1 : -1;
					} else if (e instanceof ServerPlayer p && here.contains(p)) {
						pull += 3;
						if (HELD[i] < 100) {
							worked(p, 0.15f);
						}
					}
				}
				int before = Integer.signum(HELD[i] / 100);
				HELD[i] = Mth.clamp(HELD[i] + Mth.clamp(pull, -4, 4) * 3, -100, 100);
				int now = HELD[i] / 100;
				if (now != 0 && now != before || met == 10) {
					flag(level, st, i, now);
					if (now != 0) {
						DoomFx.sound(level, b, now > 0 ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 2, 1);
					}
				}
				us += HELD[i] > 0 ? 1 : 0;
				them += HELD[i] < 0 ? 1 : 0;
			}
			// goals: the nearest banner that isn't theirs yet
			if (age % 100 == 0) {
				for (WarSoldierEntity s : WarSoldiers.group(level, "war", mid, 76)) {
					if (s.role() != WarSoldierEntity.SHOOTER) {
						int best = Math.floorMod(s.getId(), 3);
						for (int i = 0; i < 3; i++) {
							int j = (best + i) % 3;
							if (s.ours() ? HELD[j] < 100 : HELD[j] > -100) {
								best = j;
								break;
							}
						}
						s.goal = mid.add((best - 1) * 28, 0, 0);
					}
				}
			}
			if (age >= LENGTH) {
				end(level, st, us > them);
			}
		}
	}

	/** Hoists our colour (1), theirs (-1) or none. */
	private static void flag(ServerLevel level, BattleworldState st, int i, int whose) {
		Block[] cloth = { Blocks.BLUE_WOOL, Blocks.LIGHT_BLUE_WOOL, Blocks.RED_WOOL, Blocks.PURPLE_WOOL };
		Block b = whose == 0 ? Blocks.AIR : cloth[whose > 0 ? st.faction : target];
		Battleworld.allowed(() -> {
			for (int x = 1; x <= 4; x++) {
				for (int y = 4; y <= 6; y++) {
					level.setBlock(Lands.feet(st.epoch, Lands.FIELDS[target], (i - 1) * 28 + x, 0).above(y), b.defaultBlockState(), 3);
				}
			}
		});
	}

	// ---------------------------------------------------------------- the camp

	private static void defend(ServerLevel level, BattleworldState st, List<ServerPlayer> here, Vec3 mid) {
		List<WarSoldierEntity> foes = WarSoldiers.group(level, "war", mid, 90).stream().filter(s -> !s.ours()).toList();
		if (met == 1) {
			for (int i = 0; i < 10; i++) {
				WarSoldierEntity s = WarSoldiers.send(level, mid.x + i * 3 - 14, mid.z + 6, st.faction, i % 4 == 3 ? WarSoldierEntity.SHOOTER : WarSoldierEntity.FIGHTER, true, "war");
				if (s != null && st.upgrades[2] > 0) {
					s.tougher(1 + st.upgrades[2] * 0.35);
				}
			}
			for (int i = 0; i < st.heroes; i++) {
				WarSoldiers.send(level, mid.x + i * 3 - 6, mid.z + 10, st.faction, WarSoldierEntity.HERO, true, "war");
			}
			st.heroes = 0;
		}
		if (foes.isEmpty() && age % 100 == 60) {
			if (wave == 3) {
				end(level, st, true);
				return;
			}
			wave++;
			int n = 8 + wave * 2 + 3 * Math.max(0, FIGHTERS.size() - 1);
			n = target == Lands.DEAD ? n * 3 / 2 : target == Lands.COLONY ? n * 2 / 3 : n;
			Vec3 stock = spot(st, -20, -13);
			int side = level.random.nextInt(4);
			for (int i = 0; i < n; i++) {
				double a = side * Math.PI / 2 + (i - n / 2.0) * 0.05;
				boolean boss = wave == 3 && i == 0;
				WarSoldierEntity s = WarSoldiers.send(level, mid.x + Math.cos(a) * 58, mid.z + Math.sin(a) * 58, target, boss ? WarSoldierEntity.COMMANDER : i % 5 == 4 ? WarSoldierEntity.SHOOTER : WarSoldierEntity.FIGHTER, false, "war");
				if (s != null) {
					s.goal = stock;
					if (boss) {
						s.tougher(1 + 0.4 * Math.max(0, FIGHTERS.size() - 1));
					}
				}
			}
			for (ServerPlayer p : here) {
				Battleworld.title(p, Component.translatable("title.projecthero.war.wave", wave, 3).withStyle(ChatFormatting.RED), Component.translatable("title.projecthero.war.defend.sub"));
			}
		}
		if (age % 20 == 0) {
			Vec3 stock = spot(st, -20, -13);
			int at = 0;
			for (WarSoldierEntity s : foes) {
				at += s.position().distanceToSqr(stock) < 7 * 7 ? 1 : 0;
			}
			if (at > 0) {
				hall -= Math.min(5, at);
				DoomFx.forced(level, net.minecraft.core.particles.ParticleTypes.LAVA, stock.add(0, 2, 0), 6, 3, 0.1);
				DoomFx.forced(level, net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, stock.add(0, 5, 0), 16, 3, 0.05);
			}
			if (hall <= 0 || age > LENGTH) {
				end(level, st, hall > 0);
			}
		}
	}

	// ---------------------------------------------------------------- five crates

	private static void raid(ServerLevel level, BattleworldState st, List<ServerPlayer> here, Vec3 mid) {
		reinforce(level, st, mid, true, AT_ONCE - 3);
		leader(level, st, mid, LENGTH / 3);
		for (int i = 0; i < CRATES; i++) {
			LoadEntity c = LOADS[i];
			if (c == null) {
				continue;
			}
			if (c.isRemoved()) {
				LOADS[i] = LoadEntity.create(level, spot(st, (i - 2) * 9, -START + 6).add(0, 0.6, 0), LoadEntity.CRATE, null, 0);
				continue;
			}
			if (c.carrier == null) {
				ServerPlayer p = c.lies < 20 ? null : here.stream().filter(q -> q.distanceToSqr(c) < 6 && !holds(q)).findFirst().orElse(null);
				if (p != null) {
					c.take(p);
					WarSoldiers.say(p, "crate", ChatFormatting.GOLD);
				}
				continue;
			}
			ServerPlayer p = level.getPlayerByUUID(c.carrier) instanceof ServerPlayer q && q.isAlive() ? q : null;
			if (p == null) {
				c.drop();
			} else {
				p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 10, 0, true, false, false));
				if (p.position().z > mid.z + START - 10 && p.position().subtract(mid).horizontalDistance() < 70) {
					c.discard();
					LOADS[i] = null;
					delivered++;
					worked(p, 7);
					DoomFx.sound(level, p.position(), SoundEvents.NOTE_BLOCK_BELL.value(), 2, 1 + delivered * 0.1f);
					if (delivered == CRATES) {
						end(level, st, true);
						return;
					}
				}
			}
		}
		if (age >= LENGTH) {
			end(level, st, false);
		}
	}

	private static boolean holds(ServerPlayer p) {
		for (LoadEntity c : LOADS) {
			if (c != null && p.getUUID().equals(c.carrier)) {
				return true;
			}
		}
		return false;
	}

	private static void drop(ServerPlayer p) {
		for (LoadEntity c : LOADS) {
			if (c != null && p.getUUID().equals(c.carrier)) {
				c.drop();
				BlockPos g = Battleworld.ground(p.serverLevel(), c.getX(), c.getZ());
				c.setPos(c.getX(), g.getY() + 0.6, c.getZ());
			}
		}
	}

	// ---------------------------------------------------------------- one against one

	private static void challenge(ServerLevel level, Vec3 mid) {
		WarSoldierEntity c = WarSoldiers.send(level, mid.x, mid.z - 8, target, WarSoldierEntity.COMMANDER, false, "war");
		if (c != null) {
			c.duel = new UUID(0, 1);
			c.tougher(1.2);
			champion = c.getUUID();
		}
	}

	private static void duel(ServerLevel level, BattleworldState st, List<ServerPlayer> here, Vec3 mid) {
		if (met == 1) {
			for (int i = 0; i < 20; i++) { // they watch
				double a = i * Math.PI / 10;
				boolean mine = Math.sin(a) > 0;
				WarSoldierEntity s = WarSoldiers.send(level, mid.x + Math.cos(a) * 20, mid.z + Math.sin(a) * 20, mine ? st.faction : target, WarSoldierEntity.FIGHTER, mine, "war");
				if (s != null) {
					s.duel = new UUID(0, 1);
					s.goal = s.position();
				}
			}
			challenge(level, mid);
		}
		WarSoldierEntity c = champion != null && level.getEntity(champion) instanceof WarSoldierEntity w && w.isAlive() ? w : null;
		if (c == null) { // fell() has said who won
			if (on && met % 40 == 0) { // gone without a fight: they send another
				challenge(level, mid);
			}
			return;
		}
		ServerPlayer who = duellist != null && level.getPlayerByUUID(duellist) instanceof ServerPlayer p && p.isAlive() ? p : null;
		if (who == null) {
			if (duellist != null) {
				duellist = null;
				c.duel = new UUID(0, 1);
			}
			ServerPlayer next = here.stream().filter(p -> p.position().subtract(mid).horizontalDistance() < 12).findFirst().orElse(null);
			if (next != null && lives > 0) {
				duellist = c.duel = next.getUUID();
				c.setTarget(next);
				Battleworld.tell(level.getServer(), Component.translatable("message.projecthero.war.duel", next.getDisplayName(), c.getDisplayName()).withStyle(ChatFormatting.GOLD));
			}
		} else {
			if (age % 5 == 0) {
				for (ServerPlayer p : here) { // nobody else in the ring
					Vec3 d = p.position().subtract(mid).multiply(1, 0, 1);
					if (p != who && d.length() < 15) {
						Vec3 out = d.lengthSqr() < 0.1 ? new Vec3(0, 0, 1) : d.normalize();
						p.setDeltaMovement(out.x * 0.8, 0.25, out.z * 0.8);
						p.hurtMarked = true;
						WarSoldiers.say(p, "ring", ChatFormatting.RED);
					}
				}
				DoomFx.ring(level, DoomFx.GOLD, mid.add(0, 0.3, 0), 15, 40);
			}
			worked(who, 0.01f);
			if (who.position().subtract(mid).horizontalDistance() > 34) { // ran away
				lost(level, who);
			}
		}
		if (lives <= 0 || age >= LENGTH) {
			end(level, st, false);
		}
	}

	private static void lost(ServerLevel level, ServerPlayer p) {
		if (kind == DUEL && p.getUUID().equals(duellist)) {
			lives--;
			duellist = null;
			if (champion != null && level.getEntity(champion) instanceof WarSoldierEntity c) {
				c.duel = new UUID(0, 1);
				c.setTarget(null);
			}
			Battleworld.tell(level.getServer(), Component.translatable("message.projecthero.war.duel_lost", p.getDisplayName(), lives).withStyle(ChatFormatting.RED));
		}
	}

	// ---------------------------------------------------------------- Doom's idea of fun

	private static UUID robot;

	private static void twist(ServerLevel level, BattleworldState st, List<ServerPlayer> here, Vec3 mid) {
		if (twist == 1 && age % 160 == 80) { // green fire from the sky
			for (int i = 0; i < 2; i++) {
				Vec3 at = Vec3.atBottomCenterOf(Battleworld.ground(level, mid.x + level.random.nextInt(70) - 35, mid.z + level.random.nextInt(70) - 35));
				HexEntity.open(level, HexEntity.CLOUD, at, 0, (float) HexEntity.CLOUD_RADIUS, 140, null);
			}
		} else if (twist == 2 && age == 1800) {
			ServerPlayer p = here.get(level.random.nextInt(here.size()));
			var s = com.projecthero.mod.sentinel.entity.SentinelEntityTypes.SENTINEL.create(level);
			if (s != null) {
				s.moveTo(mid.x, mid.y + 14, mid.z, 0, 0);
				s.setPersistenceRequired();
				s.startArrival();
				s.setTarget(p);
				level.addFreshEntity(s);
				robot = s.getUUID();
			}
		}
	}

	// ================================================================ who fell

	/** {@code WarSoldiers.fell}: true if {@code s} belonged to this war. */
	static boolean fell(ServerLevel level, WarSoldierEntity s, ServerPlayer by) {
		if (!on || !s.group.equals("war")) {
			return false;
		}
		if (by != null && !s.ours()) {
			worked(by, s.role() == WarSoldierEntity.COMMANDER ? 12 : 1);
		}
		if (s.getUUID().equals(champion)) {
			champion = null;
			BattleworldState st = BattleworldState.get(level.getServer());
			if (kind == DUEL) {
				end(level, st, true);
			} else if (target == Lands.DEAD) { // the dead rise until their necromancer falls
				for (WarSoldierEntity d : WarSoldiers.group(level, "war", s.position(), 90)) {
					if (!d.ours()) {
						d.leave();
					}
				}
				theirs = 0;
			}
		} else if (!s.ours() && s.army() == Lands.DEAD && champion != null && level.random.nextBoolean()) {
			WarSoldierEntity again = WarSoldierEntity.create(level, s.position(), Lands.DEAD, WarSoldierEntity.FIGHTER, false, "war");
			if (again != null) {
				again.goal = s.goal;
			}
		}
		return true;
	}

	/** Fires the catapult at whoever stands closest together over there. */
	static void catapult(ServerPlayer p, BattleworldState st, BlockPos pos) {
		Fighter f = on ? FIGHTERS.get(p.getUUID()) : null;
		if (f == null) {
			WarSoldiers.say(p, "no_war", ChatFormatting.GRAY);
			return;
		}
		ServerLevel level = p.serverLevel();
		int wait = 200 - st.upgrades[1] * 50;
		if (age - f.catapult < wait && f.catapult > 0) {
			p.displayClientMessage(Component.translatable("message.projecthero.war.loading", (wait - age + f.catapult) / 20 + 1).withStyle(ChatFormatting.GRAY), true);
			return;
		}
		Vec3 from = Vec3.atCenterOf(pos);
		List<WarSoldierEntity> foes = level.getEntitiesOfClass(WarSoldierEntity.class, new AABB(pos).inflate(90, 40, 90), s -> !s.ours() && s.isAlive() && s.duel == null);
		WarSoldierEntity best = foes.stream().max(Comparator.comparingInt(s -> (int) foes.stream().filter(o -> o.distanceToSqr(s) < 25).count())).orElse(null);
		if (best == null) {
			WarSoldiers.say(p, "no_target", ChatFormatting.GRAY);
			return;
		}
		f.catapult = age;
		Vec3 to = best.position();
		for (int i = 0; i <= 30; i++) { // its way through the air
			double u = i / 30.0;
			Vec3 at = from.lerp(to, u).add(0, 60 * u * (1 - u), 0);
			DoomFx.forced(level, net.minecraft.core.particles.ParticleTypes.FLAME, at, 2, 0.1, 0);
		}
		DoomFx.sound(level, from, SoundEvents.CROSSBOW_SHOOT, 2, 0.5f);
		DoomFx.blast(level, to.add(0, 1, 0), 2.5);
		DoomFx.sound(level, to, SoundEvents.GENERIC_EXPLODE.value(), 2, 0.8f);
		for (WarSoldierEntity s : foes) {
			if (s.position().distanceToSqr(to) < 5 * 5) {
				s.hurt(p.damageSources().playerAttack(p), 22);
			}
		}
		worked(p, 1);
	}

	// ================================================================ the bar and the end

	private static void bar(ServerLevel level, BattleworldState st) {
		int left = Math.max(0, LENGTH - age) / 20;
		String time = String.format("%d:%02d", left / 60, left % 60);
		float share;
		Component text;
		switch (kind) {
			case BANNERS -> {
				int us = 0;
				for (int h : HELD) {
					us += h > 0 ? 1 : 0;
				}
				share = us / 3f;
				text = Component.translatable("bar.projecthero.war.banners", us, time);
			}
			case DEFEND -> {
				share = Mth.clamp(hall / (float) (HALL + st.upgrades[0] * 40), 0, 1);
				text = Component.translatable("bar.projecthero.war.defend", wave, Math.max(0, hall));
			}
			case RAID -> {
				share = delivered / (float) CRATES;
				text = Component.translatable("bar.projecthero.war.raid", delivered, CRATES, time);
			}
			default -> {
				share = lives / (float) LIVES;
				text = Component.translatable("bar.projecthero.war.duel", lives, time);
			}
		}
		BAR.setName(text);
		BAR.setProgress(share);
		for (ServerPlayer p : level.players()) {
			if (FIGHTERS.containsKey(p.getUUID())) {
				BAR.addPlayer(p);
			}
		}
	}

	static void end(ServerLevel level, BattleworldState st, boolean won) {
		if (!on) {
			return;
		}
		int land = target;
		Vec3 mid = spot(st, 0, 0);
		if (won) {
			st.won++;
			st.lostInRow = 0;
			st.supplies = Math.min(3, st.supplies + 1);
			st.weakened = land;
		} else {
			st.lostInRow++;
			st.supplies = Math.max(0, st.supplies - 1);
		}
		for (Map.Entry<UUID, Fighter> e : FIGHTERS.entrySet()) {
			if (level.getServer().getPlayerList().getPlayer(e.getKey()) instanceof ServerPlayer p) {
				int pay = won && e.getValue().points > 0.5f ? 8 + Math.min(32, Math.round(e.getValue().points)) : 0;
				Battleworld.title(p, Component.translatable(won ? "title.projecthero.war.won" : "title.projecthero.war.lost").withStyle(won ? ChatFormatting.GREEN : ChatFormatting.RED),
						pay > 0 ? Component.translatable("title.projecthero.war.pay", pay) : Component.empty());
				if (pay > 0) {
					WarSoldiers.pay(p, pay);
				}
			}
		}
		Battleworld.tell(level.getServer(), Component.translatable(won ? "message.projecthero.war.won" : "message.projecthero.war.lost", Battleworld.land(land), st.supplies).withStyle(won ? ChatFormatting.GREEN : ChatFormatting.RED));
		Battleworld.sound(level.getServer(), won ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.WITHER_SPAWN, 1, won ? 1 : 0.7f);
		for (WarSoldierEntity s : WarSoldiers.group(level, "war", mid, 110)) {
			s.leave();
		}
		if (robot != null && level.getEntity(robot) != null) {
			DoomFx.blast(level, level.getEntity(robot).position().add(0, 2, 0), 2);
			level.getEntity(robot).discard();
		}
		robot = null;
		if (kind == BANNERS) {
			for (int i = 0; i < 3; i++) {
				flag(level, st, i, 0);
			}
		}
		st.nextWar = Battleworld.WAR_EVERY;
		st.cages = 0;
		st.pit.clear();
		st.sold.clear();
		st.setDirty();
		stop();
	}
}
