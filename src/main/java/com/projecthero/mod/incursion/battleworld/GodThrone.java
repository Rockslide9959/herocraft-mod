package com.projecthero.mod.incursion.battleworld;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.ThroneWorld;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.HexEntity;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.entity.LoadEntity;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the end of Battleworld. The castle's giant door opens for the three sources and leads to a throne among the stars, where God Emperor
 * Doom sits. He is a god: blows hardly scratch him. Again and again the three sources light up. Somebody has to stand at each of them until it is
 * full, and a full one doesn't stay full for long, while somebody else keeps Doom busy: he goes for whoever charges one. With all three full he
 * is mortal for fifteen seconds. Made for four (user, 2026-12-28); after each third of his health he is a god again. Winning gives everybody their world back; losing sends them to the camp and the sources
 * to their vaults.
 */
public final class GodThrone {
	private static final int NONE = 0, OPENING = 1, ENTER = 2, FIGHT = 3, WON = 4, FALLING = 5;
	public static final int MORTAL = 300, FIRST_LIGHT = 300, NEXT_LIGHT = 300;
	/** Ticks somebody has to stand at a source, how long it stays full, and how long it then takes to run out. */
	public static final int CHARGE = 120, STAYS = 160, RUNS_OUT = 120;
	/** So long nobody has hit him: he looks round for whoever is at a source. */
	private static final int BORED = 50;
	/** Everybody may get up again twice, this long after waking in the camp. */
	static final int LIVES = 3, GET_UP = 60;
	private static final int R = GodArena.R;
	private static final BlockPos O = GodArena.O;
	private static final Set<UUID> IN = new HashSet<>();
	private static final Map<UUID, Long> ASKED = new HashMap<>();
	/** How often who fell in this fight, and who lies or waits in the camp now, with the ticks since they woke. */
	private static final Map<UUID, Integer> FELL = new HashMap<>(), DOWN = new HashMap<>();
	/** What was changed on the arena, and what stood there. */
	private static final Map<BlockPos, BlockState> CHANGED = new LinkedHashMap<>(), GONE = new LinkedHashMap<>(), WALLS = new LinkedHashMap<>();
	/** Beat him: the trophy comes once per player. */
	public static final AttachmentType<Boolean> BEAT = AttachmentRegistry.create(ProjectHeroMod.id("god_doom_beaten"), b -> b.persistent(com.mojang.serialization.Codec.BOOL).copyOnDeath().initializer(() -> false));
	/** Keeps his arena, and him, while everybody lies in the camp. */
	private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> TICKET = net.minecraft.server.level.TicketType.create("projecthero_god_throne", java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 100);
	private static int phase, step, wait, mortal, floorBack, goneBack, empty, floorKind = -1, since;
	private static UUID god;
	private static final LoadEntity[] LIGHTS = new LoadEntity[3];
	/** 0 to 1, and for how long each has been full. */
	private static final float[] CHARGED = new float[3];
	private static final int[] FULL = new int[3];
	private static final boolean[] GUARDED = new boolean[3];
	private static int hunted;

	private GodThrone() {
	}

	static void clear() {
		dark();
		hunted = 0;
		phase = step = wait = mortal = floorBack = goneBack = empty = since = 0;
		floorKind = -1;
		god = null;
		IN.clear();
		FELL.clear();
		DOWN.clear();
		ASKED.clear();
		CHANGED.clear();
		GONE.clear();
		WALLS.clear();
	}

	/** No source shines. */
	private static void dark() {
		for (int i = 0; i < 3; i++) {
			if (LIGHTS[i] != null) {
				LIGHTS[i].discard();
			}
			LIGHTS[i] = null;
			CHARGED[i] = 0;
			FULL[i] = 0;
			GUARDED[i] = false;
		}
	}

	/** How full the {@code i}th source is, or -1 while it doesn't shine. */
	public static float charged(int i) {
		return LIGHTS[i] == null ? -1 : CHARGED[i];
	}

	public static Vec3 spot(int i) {
		return Vec3.atBottomCenterOf(O).add(GodArena.SPOTS[i][0], 0, GodArena.SPOTS[i][1]);
	}

	/** The door is open or the fight goes on: no wars, and the sources are where they are needed. */
	public static boolean running() {
		return phase != NONE;
	}

	// ================================================================ the door

	static void door(ServerPlayer p, BattleworldState st) {
		ServerLevel level = p.serverLevel();
		if (phase == FIGHT) { // late, but welcome
			ServerLevel throne = ThroneWorld.level(p.server);
			if (throne != null && IN.add(p.getUUID())) {
				ClosedWorld.moving(() -> GodArena.sendIn(throne, p, 0, 1));
			}
			return;
		}
		if (phase != NONE) {
			return;
		}
		if (War.running()) {
			WarSoldiers.say(p, "door_war", ChatFormatting.RED);
			return;
		}
		int n = Sources.near(level, p.position(), 40);
		if (n < 3) {
			p.displayClientMessage(Component.translatable("message.projecthero.battleworld.door_needs", n).withStyle(ChatFormatting.GOLD), true);
			DoomFx.sound(level, p.position(), SoundEvents.NETHERITE_BLOCK_HIT, 1, 0.5f);
			return;
		}
		long now = level.getGameTime();
		Long asked = ASKED.get(p.getUUID());
		if (asked == null || now - asked > 400 || now - asked < 12) {
			if (asked == null || now - asked > 400) {
				p.sendSystemMessage(Component.translatable("message.projecthero.battleworld.door_warning").withStyle(ChatFormatting.RED));
				p.sendSystemMessage(Component.translatable("message.projecthero.battleworld.door_warning2").withStyle(ChatFormatting.GOLD));
				ASKED.put(p.getUUID(), now);
			}
			return;
		}
		ASKED.clear();
		IN.clear();
		Vec3 focus = new Vec3(Lands.originX(st.epoch), 0, 0);
		int i = 0;
		for (ServerPlayer q : List.copyOf(level.players())) {
			if (q.isAlive() && !q.isSpectator() && q.distanceToSqr(p) < 48 * 48) {
				q.stopRiding();
				Vec3 at = focus.add(0.5 + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 1.6, 122, 139.5 + i / 5);
				q.teleportTo(level, at.x, at.y, at.z, 180, 0);
				Cinematics.play(q, BattleworldScenes.DOOR, at, 180, focus, i++, null, null);
				IN.add(q.getUUID());
			}
		}
		phase = OPENING;
		since = 0;
	}

	// ================================================================ every tick

	static void tick(MinecraftServer server, BattleworldState st) {
		ServerLevel throne = ThroneWorld.level(server);
		if (throne == null) {
			return;
		}
		if (phase == NONE) {
			for (ServerPlayer p : List.copyOf(throne.players())) { // a restart, or a door that closed behind them
				if (p.isAlive() && !Cinematics.playing(p)) {
					back(p, st);
				}
			}
			return;
		}
		since++;
		if (phase == OPENING) {
			if (!watching(server, BattleworldScenes.DOOR)) {
				enter(server, throne);
			}
			return;
		}
		if (phase == ENTER) {
			if (!watching(server, BattleworldScenes.GOD)) {
				start(throne);
			}
			return;
		}
		if (phase == WON) {
			if (!watching(server, BattleworldScenes.RETURN)) {
				fall(server, st);
			}
			return;
		}
		if (phase == FALLING) {
			if (!watching(server, BattleworldScenes.FALLS)) {
				Battleworld.finish(server);
			}
			return;
		}
		fight(throne, st);
	}

	private static boolean watching(MinecraftServer server, com.projecthero.mod.incursion.latveria.LatveriaScenes.Cut c) {
		return server.getPlayerList().getPlayers().stream().anyMatch(p -> c.id.equals(Cinematics.scene(p)));
	}

	/** Through the door, to where he sits. */
	private static void enter(MinecraftServer server, ServerLevel throne) {
		GodArena.build(server);
		List<ServerPlayer> in = IN.stream().map(u -> server.getPlayerList().getPlayer(u)).filter(p -> p != null && p.isAlive()).toList();
		if (in.isEmpty()) {
			lose(throne, BattleworldState.get(server));
			return;
		}
		phase = ENTER;
		int[] i = { 0 };
		for (ServerPlayer p : in) {
			ClosedWorld.moving(() -> GodArena.sendIn(throne, p, i[0]++, in.size()));
			Cinematics.play(p, BattleworldScenes.GOD, p.position(), 180, Vec3.atLowerCornerOf(O), i[0], null, null);
		}
	}

	private static void start(ServerLevel throne) {
		int n = (int) throne.players().stream().filter(p -> p.isAlive() && !p.isSpectator()).count();
		IncursionDoomEntity d = IncursionDoomEntity.god(throne, Vec3.atBottomCenterOf(O).add(0, 0, -10), n, GodThrone::beaten, GodThrone::move);
		god = d == null ? null : d.getUUID();
		phase = FIGHT;
		step = 0;
		mortal = 0;
		wait = FIRST_LIGHT;
		since = 0;
		ProjectHeroMod.LOGGER.info("[ProjectHero] God Emperor Doom against {}", n);
	}

	/** He is gone, and his world comes apart before their eyes. */
	private static void fall(MinecraftServer server, BattleworldState st) {
		phase = FALLING;
		ServerLevel to = ClosedWorld.level(server);
		if (to == null) {
			return;
		}
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (p.isAlive() && ClosedWorld.open(p.level().dimension())) {
				Vec3 at = Battleworld.wake(to, st, p);
				ClosedWorld.cross(p, to, at, 180);
				Cinematics.play(p, BattleworldScenes.FALLS, at, 180, new Vec3(Lands.originX(st.epoch), 0, 0), 0, null, null);
			}
		}
	}

	private static float least() {
		return (2 - step) / 3f;
	}

	static void register() {
		var first = ProjectHeroMod.id("god_doom_fall");
		var event = net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH;
		event.addPhaseOrdering(first, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE); // before powers that refuse to die: they fall too
		event.register(first, (e, source, amount) -> !(e instanceof ServerPlayer p && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && falls(p)));
	}

	/** He would die before God Emperor Doom: he wakes in the camp instead, see {@link #fallen}. */
	private static boolean falls(ServerPlayer p) {
		if (phase != FIGHT || p.level() != ThroneWorld.level(p.server) || !IN.contains(p.getUUID()) || Cinematics.playing(p)) {
			return false;
		}
		p.stopRiding();
		p.setHealth(p.getMaxHealth());
		p.clearFire();
		if (DOWN.putIfAbsent(p.getUUID(), 0) == null) {
			FELL.merge(p.getUUID(), 1, Integer::sum);
			p.playNotifySound(SoundEvents.WITHER_HURT, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 0.6f);
		}
		return true;
	}

	/** Counts who falls, and brings them back while they have lives. True while somebody can still come back. */
	private static boolean fallen(ServerLevel level) {
		boolean more = false;
		for (UUID u : List.copyOf(IN)) {
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
			if (p == null) {
				continue;
			}
			if (p.isDeadOrDying()) {
				if (p.level() == level && !DOWN.containsKey(u)) {
					DOWN.put(u, 0);
					FELL.merge(u, 1, Integer::sum);
				}
			} else if (DOWN.containsKey(u)) {
				if (p.level() == level) {
					back(p, BattleworldState.get(p.server));
				}
				int left = LIVES - FELL.getOrDefault(u, 0), t = DOWN.merge(u, 1, Integer::sum);
				if (left <= 0) {
					if (t == 1) {
						p.sendSystemMessage(Component.translatable("message.projecthero.battleworld.god_out").withStyle(ChatFormatting.RED));
					}
				} else if (t > GET_UP) {
					DOWN.remove(u);
					ClosedWorld.moving(() -> GodArena.sendIn(level, p, 0, 1));
					p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4));
					p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0));
					p.sendSystemMessage(Component.translatable(left == 1 ? "message.projecthero.battleworld.god_last" : "message.projecthero.battleworld.god_lives", left).withStyle(ChatFormatting.GOLD));
				}
			}
			more |= DOWN.containsKey(u) && FELL.getOrDefault(u, 0) < LIVES;
		}
		return more;
	}

	/** Nobody stands before him: he is a god again, whole as at the last source, and his arena too. */
	private static void rests(ServerLevel level) {
		restore(level, CHANGED);
		restore(level, GONE);
		dark();
		wait = Math.max(wait, NEXT_LIGHT / 2);
		floorBack = goneBack = 0;
		floorKind = -1;
		if (god != null && level.getEntity(god) instanceof IncursionDoomEntity d && d.isAlive()) {
			if (mortal > 0) {
				mortal = 0;
				d.mortal(false, least());
				wait = NEXT_LIGHT;
			}
			d.setHealth(Math.max(d.getHealth(), d.getMaxHealth() * (least() + 1 / 3f)));
		}
	}

	private static void fight(ServerLevel level, BattleworldState st) {
		if (since % 20 == 0) {
			var c = new net.minecraft.world.level.ChunkPos(O);
			level.getChunkSource().addRegionTicket(TICKET, c, 5, c);
		}
		boolean more = fallen(level);
		List<ServerPlayer> here = level.players().stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
		if (here.isEmpty()) {
			if (++empty == 1) {
				rests(level);
			}
			if (empty > (more ? 1200 : 60)) {
				lose(level, st);
			}
			return;
		}
		empty = 0;
		if (!(god != null && level.getEntity(god) instanceof IncursionDoomEntity d) || !d.isAlive()) {
			if (since > 40) {
				lose(level, st);
			}
			return;
		}
		if (d.getY() < O.getY() - 4 || d.position().subtract(Vec3.atCenterOf(O)).horizontalDistance() > R - 1) {
			d.teleportTo(O.getX() + 0.5, O.getY(), O.getZ() + 0.5);
		}
		for (ServerPlayer p : here) {
			IN.add(p.getUUID());
			if (p.getY() < O.getY() - 14) { // nobody is lost for a wrong step
				p.stopRiding();
				p.teleportTo(level, O.getX() + 0.5, O.getY() + 2, O.getZ() + 0.5, p.getYRot(), 0);
				p.resetFallDistance();
				p.setHealth(Math.max(1, p.getHealth() - p.getMaxHealth() * 0.3f));
				p.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, net.minecraft.sounds.SoundSource.PLAYERS, 1, 0.5f);
			}
		}
		floors(level, here);
		if (mortal > 0) {
			float left = d.getHealth() / d.getMaxHealth();
			if (step < 2 && left <= least() + 0.004f) {
				mortal = 0;
				step++;
				d.mortal(false, least());
				d.say("god" + step);
				DoomFx.shake(level, d.position(), 1, 24, 60);
				wait = NEXT_LIGHT;
			} else if (--mortal == 0) {
				d.mortal(false, least());
				wait = NEXT_LIGHT;
				hint(here, "god_again");
			} else if (mortal % 20 == 0 && mortal <= 100) {
				for (ServerPlayer p : here) {
					p.displayClientMessage(Component.translatable("message.projecthero.battleworld.mortal", mortal / 20).withStyle(ChatFormatting.GOLD), true);
				}
			}
			return;
		}
		if (LIGHTS[0] == null) {
			if (--wait <= 0) {
				for (int i = 0; i < 3; i++) {
					LIGHTS[i] = LoadEntity.create(level, spot(i).add(0, 0.1, 0), Sources.landOf(st, i), null, 0);
					if (LIGHTS[i] != null) {
						LIGHTS[i].setGlowingTag(true);
					}
					DoomFx.sound(level, spot(i), SoundEvents.BEACON_ACTIVATE, 3, 1.2f);
				}
				if (LIGHTS[0] == null || LIGHTS[1] == null || LIGHTS[2] == null) {
					dark();
					wait = 20;
					return;
				}
				hint(here, "source_lit");
			}
			return;
		}
		if (charge(level, d, here)) {
			for (int i = 0; i < 3; i++) {
				DoomFx.line(level, DoomFx.GOLD_BIG, spot(i).add(0, 1, 0), d.position().add(0, 1.4, 0), 0.5);
				DoomFx.sound(level, spot(i), SoundEvents.WARDEN_SONIC_BOOM, 2, 1.4f);
			}
			dark();
			mortal = MORTAL;
			d.mortal(true, least());
			d.setHealth(Math.max(d.getMaxHealth() * least() + 1, d.getHealth() - d.getMaxHealth() * 0.01f)); // it hurts him by itself
			for (ServerPlayer q : here) {
				Battleworld.title(q, Component.translatable("title.projecthero.battleworld.mortal").withStyle(ChatFormatting.GOLD), Component.translatable("title.projecthero.battleworld.mortal.sub"));
			}
		}
	}

	/** How many full sources it takes: three, and one fewer for everybody who has no lives left, so those who still stand can go on. */
	public static int sources(int out) {
		return Math.max(1, 3 - out);
	}

	/** Whoever stands at a source fills it. True: enough of them are full. */
	private static boolean charge(ServerLevel level, IncursionDoomEntity d, List<ServerPlayer> here) {
		int full = 0, need = sources((int) FELL.values().stream().filter(n -> n >= LIVES).count());
		ServerPlayer at = null;
		ServerPlayer[] by = new ServerPlayer[3];
		for (int i = 0; i < 3; i++) {
			Vec3 s = spot(i);
			by[i] = here.stream().filter(q -> q.position().subtract(s).horizontalDistance() < 2.8 && Math.abs(q.getY() - s.y) < 4 && !(q.getVehicle() instanceof com.projecthero.mod.incursion.entity.WitchHexEntity) && q.getVehicle() != d).findFirst().orElse(null);
			if (CHARGED[i] >= 1) {
				if (by[i] != null) {
					FULL[i] = 0; // as long as somebody stays, it stays
				} else if (++FULL[i] > STAYS) {
					CHARGED[i] = 0.999f;
					DoomFx.sound(level, s, SoundEvents.BEACON_DEACTIVATE, 2, 1);
				}
			} else if (by[i] != null) {
				CHARGED[i] = Math.min(1, CHARGED[i] + 1f / CHARGE);
				at = at == null || level.random.nextBoolean() ? by[i] : at;
				if (CHARGED[i] >= 1) {
					FULL[i] = 0;
					DoomFx.sound(level, s, SoundEvents.BEACON_POWER_SELECT, 3, 1.3f);
				} else if (level.getGameTime() % 10 == 0) {
					DoomFx.sound(level, s, SoundEvents.NOTE_BLOCK_CHIME.value(), 1, 0.6f + CHARGED[i] * 1.2f);
				}
				if (!GUARDED[i] && CHARGED[i] > 0.25f) { // his dead come for whoever stands there
					GUARDED[i] = true;
					for (int k = 0; k < 2 + step; k++) {
						double a = level.random.nextDouble() * Math.PI * 2;
						Vec3 p = s.add(Math.cos(a) * 5, 0, Math.sin(a) * 5);
						if (p.subtract(Vec3.atBottomCenterOf(O)).horizontalDistance() < R - 2 && !level.getBlockState(BlockPos.containing(p).below()).isAir()) {
							d.dead(level, p);
						}
					}
				}
			} else {
				CHARGED[i] = Math.max(0, CHARGED[i] - 1f / RUNS_OUT);
				GUARDED[i] &= CHARGED[i] > 0;
			}
			full += CHARGED[i] >= 1 ? 1 : 0;
			if (level.getGameTime() % 5 == 0) {
				DoomFx.column(level, CHARGED[i] >= 1 ? DoomFx.GOLD_BIG : DoomFx.GOLD, s, 3 + (int) (CHARGED[i] * 12), 0.8);
				DoomFx.ring(level, DoomFx.GOLD, s.add(0, 0.15, 0), 2.8, (int) (28 * CHARGED[i]) + 1);
			}
		}
		if (full >= need) {
			return true;
		}
		if (--hunted < 0 && at != null && d.quiet() > BORED && d.hunts(level, at)) {
			hunted = 90;
		}
		if (level.getGameTime() % 5 == 0) {
			for (ServerPlayer p : here) {
				int mine = p == by[0] ? 0 : p == by[1] ? 1 : p == by[2] ? 2 : -1;
				p.displayClientMessage(mine < 0 || CHARGED[mine] >= 1 ? Component.translatable("message.projecthero.battleworld.sources", full, need).withStyle(ChatFormatting.GOLD)
						: Component.translatable("message.projecthero.battleworld.charging", Math.round(CHARGED[mine] * 100), full, need).withStyle(ChatFormatting.YELLOW), true);
			}
		}
		return false;
	}

	private static void hint(List<ServerPlayer> here, String key) {
		for (ServerPlayer p : here) {
			p.displayClientMessage(Component.translatable("message.projecthero.battleworld." + key).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
		}
	}

	// ================================================================ what a god does to his arena

	private static boolean stays(BlockPos pos) {
		return GodArena.stays(pos.getX() - O.getX(), pos.getZ() - O.getZ());
	}

	private static void change(ServerLevel level, Map<BlockPos, BlockState> log, BlockPos pos, BlockState to) {
		BlockState is = level.getBlockState(pos);
		if (is == to || log.containsKey(pos) || CHANGED.containsKey(pos) || GONE.containsKey(pos)) {
			return;
		}
		log.put(pos.immutable(), is);
		level.setBlock(pos, to, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	private static void restore(ServerLevel level, Map<BlockPos, BlockState> log) {
		log.forEach((pos, s) -> level.setBlock(pos, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
		log.clear();
	}

	/** What he made does it, so it hurts as he does. */
	private static void god(ServerLevel level, ServerPlayer p, float damage) {
		if (god != null && level.getEntity(god) instanceof IncursionDoomEntity d) {
			HeliodorEntity.strike(p, level.damageSources().indirectMagic(d, d), damage);
		}
	}

	private static void floors(ServerLevel level, List<ServerPlayer> here) {
		if (floorBack > 0) {
			if (floorKind == 0 && floorBack % 10 == 0) {
				for (ServerPlayer p : here) {
					if (p.onGround() && level.getBlockState(p.getOnPos()).is(Blocks.MAGMA_BLOCK)) {
						god(level, p, 3);
						p.igniteForSeconds(2);
					}
				}
			}
			if (--floorBack == 0) {
				restore(level, CHANGED);
				floorKind = -1;
			}
		}
		if (goneBack > 0 && --goneBack == 0) {
			restore(level, GONE);
		}
	}

	private static void move(ServerLevel level, IncursionDoomEntity d, int move, int age, Vec3 mark) {
		Vec3 mid = Vec3.atBottomCenterOf(O);
		List<ServerPlayer> here = level.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && !p.isCreative()).toList();
		switch (move) {
			case IncursionDoomEntity.REWRITE -> {
				if (age == 1) {
					floorKind = floorBack > 0 ? floorKind : level.random.nextInt(3);
				}
				if (age % 4 == 0 && age < IncursionDoomEntity.REWRITE_AT) {
					var dust = floorKind == 0 ? ParticleTypes.LAVA : floorKind == 1 ? ParticleTypes.SNOWFLAKE : DoomFx.GOLD_BIG;
					for (int i = 0; i < 40; i++) {
						double a = level.random.nextDouble() * Math.PI * 2, r = Math.sqrt(level.random.nextDouble()) * R;
						BlockPos at = BlockPos.containing(mid.add(Math.cos(a) * r, -0.5, Math.sin(a) * r));
						if (!stays(at)) {
							DoomFx.forced(level, dust, Vec3.atCenterOf(at).add(0, 0.7, 0), 1, 0.2, 0);
						}
					}
				}
				if (age == IncursionDoomEntity.REWRITE_AT && floorBack == 0) {
					BlockState to = (floorKind == 0 ? Blocks.MAGMA_BLOCK : floorKind == 1 ? Blocks.BLUE_ICE : Blocks.AIR).defaultBlockState();
					GodArena.plan().forEach((pos, s) -> {
						if (pos.getY() < O.getY() && pos.getY() > O.getY() - 5 && pos.distToCenterSqr(O.getX(), pos.getY(), O.getZ()) < (R + 1) * (R + 1) && !stays(pos) && (floorKind == 2 || pos.getY() == O.getY() - 1)) {
							change(level, CHANGED, pos, to);
						}
					});
					floorBack = floorKind == 1 ? 320 : 240;
					DoomFx.shake(level, mid, 0.8f, 20, 60);
					DoomFx.sound(level, mid, SoundEvents.END_PORTAL_SPAWN, 2, 0.7f);
				}
			}
			case IncursionDoomEntity.ERASE -> {
				if (age == 1) {
					HexEntity h = HexEntity.open(level, HexEntity.MARK, mark, 0, 6, IncursionDoomEntity.ERASE_AT, d);
					if (h != null) {
						h.tint(0xFFC03A);
					}
				}
				if (age == IncursionDoomEntity.ERASE_AT) {
					for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(mark).offset(-6, -3, -6), BlockPos.containing(mark).offset(6, 0, 6))) {
						if (Vec3.atCenterOf(pos).subtract(mark).horizontalDistance() < 6 && pos.getY() < O.getY() && Vec3.atCenterOf(pos).subtract(mid).horizontalDistance() > 7 && !level.getBlockState(pos).isAir()) {
							change(level, GONE, pos, Blocks.AIR.defaultBlockState());
						}
					}
					goneBack = 200;
					DoomFx.sound(level, mark, SoundEvents.GLASS_BREAK, 3, 0.4f);
					DoomFx.forced(level, ParticleTypes.END_ROD, mark, 60, 3, 0.1);
				}
			}
			case IncursionDoomEntity.KNEEL -> {
				int b = age - IncursionDoomEntity.BEAT_1;
				if (b >= -20 && Math.floorMod(b, IncursionDoomEntity.BEATS) == 10 && b < 40) {
					for (ServerPlayer p : here) {
						p.playNotifySound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), net.minecraft.sounds.SoundSource.HOSTILE, 2, 1);
					}
				}
				if (b >= 0 && b % IncursionDoomEntity.BEATS == 0 && b <= 2 * IncursionDoomEntity.BEATS) {
					DoomFx.shake(level, mid, 0.5f, 8, 60);
					for (double r = 4; r < R; r += 5) {
						DoomFx.ring(level, DoomFx.GOLD, mid.add(0, 0.2, 0), r, (int) (r * 5));
					}
					for (ServerPlayer p : here) {
						p.playNotifySound(SoundEvents.MACE_SMASH_GROUND, net.minecraft.sounds.SoundSource.HOSTILE, 1.5f, 0.6f);
						if (p.onGround() || p.getY() - Math.floor(p.getY()) < 0.05 && !level.getBlockState(p.blockPosition().below()).isAir()) {
							HeliodorEntity.strike(p, level.damageSources().indirectMagic(d, d), 8);
							p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
						}
					}
				}
			}
			default -> sun(level, d, age, mid, here);
		}
	}

	/** Where Doom's sun stands. */
	public static Vec3 sun() {
		return Vec3.atBottomCenterOf(O).add(0, 15, 0);
	}

	private static void sun(ServerLevel level, IncursionDoomEntity d, int age, Vec3 mid, List<ServerPlayer> here) {
		if (age == IncursionDoomEntity.WALLS_AT) {
			double turn = level.random.nextDouble() * Math.PI;
			for (int i = 0; i < 5; i++) { // pieces of worlds that he throws about: stand behind one
				double a = turn + i * Math.PI * 2 / 5, r = 13;
				Vec3 c = mid.add(Math.cos(a) * r, 0, Math.sin(a) * r);
				for (int w = -2; w <= 2; w++) {
					for (int t = 0; t < 2; t++) {
						BlockPos at = BlockPos.containing(c.add(-Math.sin(a) * w + Math.cos(a) * t, 0, Math.cos(a) * w + Math.sin(a) * t));
						for (int y = 0; y < 5 - Math.abs(w) / 2; y++) {
							BlockPos p = at.above(y);
							if (level.getBlockState(p).isAir() && !WALLS.containsKey(p)) {
								WALLS.put(p, Blocks.AIR.defaultBlockState());
								level.setBlock(p, (y % 2 == 0 ? Blocks.DEEPSLATE_BRICKS : Blocks.CRACKED_DEEPSLATE_BRICKS).defaultBlockState(), 3);
							}
						}
					}
				}
				DoomFx.sound(level, c, SoundEvents.DEEPSLATE_PLACE, 2, 0.5f);
				for (ServerPlayer p : here) { // nobody is walled in
					if (WALLS.containsKey(p.blockPosition()) || WALLS.containsKey(p.blockPosition().above())) {
						Vec3 out = p.position().subtract(mid).multiply(1, 0, 1).normalize();
						p.teleportTo(level, p.getX() + out.x * 2.4, p.getY() + 0.1, p.getZ() + out.z * 2.4, p.getYRot(), p.getXRot());
					}
				}
			}
		}
		Vec3 sun = sun();
		if (age < IncursionDoomEntity.SUN_AT && age % 3 == 0) {
			DoomFx.forced(level, DoomFx.GOLD_BIG, sun, 12, 0.6 + age * 0.02, 0.02);
		}
		if (age == IncursionDoomEntity.SUN_AT) {
			DoomFx.shake(level, mid, 1.4f, 26, 80);
			DoomFx.sound(level, sun, SoundEvents.GENERIC_EXPLODE.value(), 4, 0.5f);
			DoomFx.forced(level, ParticleTypes.EXPLOSION_EMITTER, sun, 4, 3, 0);
			for (ServerPlayer p : here) {
				if (level.clip(new ClipContext(sun, p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) {
					HeliodorEntity.strike(p, level.damageSources().indirectMagic(d, d), 24);
					p.igniteForSeconds(5);
				}
			}
		}
		if (age == IncursionDoomEntity.SUN_END - 2) {
			restore(level, WALLS);
		}
	}

	// ================================================================ how it ends

	private static void beaten(ServerLevel level, IncursionDoomEntity d) {
		restore(level, CHANGED);
		restore(level, GONE);
		restore(level, WALLS);
		MinecraftServer server = level.getServer();
		for (UUID u : IN) {
			ServerPlayer p = server.getPlayerList().getPlayer(u);
			if (p == null) {
				continue;
			}
			p.giveExperiencePoints(3000);
			WarSoldiers.pay(p, 40);
			if (!Boolean.TRUE.equals(p.getAttached(BEAT))) {
				p.setAttached(BEAT, true);
				ItemStack t = new ItemStack(IncursionItems.TROPHY_ITEM);
				if (!p.getInventory().add(t)) {
					p.drop(t, false);
				}
			}
		}
		phase = WON;
		d.discard();
		int i = 0;
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (p.isAlive()) {
				p.stopRiding();
				p.teleportTo(level, O.getX() + .5 + (i % 2 == 0 ? -1 : 1) * (1.5 + i / 2 * 1.8), O.getY(), O.getZ() - .8, 180, 0);
				Cinematics.play(p, BattleworldScenes.RETURN, p.position(), 180, Vec3.atLowerCornerOf(O), i++, null, null);
			}
		}
	}

	private static void lose(ServerLevel level, BattleworldState st) {
		restore(level, CHANGED);
		restore(level, GONE);
		restore(level, WALLS);
		if (god != null && level.getEntity(god) instanceof IncursionDoomEntity d) {
			d.vanish();
		}
		level.getEntitiesOfClass(HexEntity.class, new net.minecraft.world.phys.AABB(O).inflate(60)).forEach(Entity::discard);
		clear();
		for (int l = 0; l < 4; l++) {
			st.sources[l] = BattleworldState.VAULT;
			st.witches[l] = false;
		}
		st.setDirty();
		Battleworld.tell(level.getServer(), Component.translatable("message.projecthero.battleworld.god_won").withStyle(ChatFormatting.RED));
	}

	private static void back(ServerPlayer p, BattleworldState st) {
		ServerLevel to = ClosedWorld.level(p.server);
		if (to != null) {
			ClosedWorld.cross(p, to, Battleworld.camp(to, st, p), 180);
		}
	}
}
