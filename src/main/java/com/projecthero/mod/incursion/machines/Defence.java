package com.projecthero.mod.incursion.machines;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.incursion.Incursion;
import com.projecthero.mod.incursion.IncursionConfig;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.IncursionState;
import com.projecthero.mod.incursion.entity.HaazarethEntity;
import com.projecthero.mod.incursion.entity.HeliodorEntity;
import com.projecthero.mod.incursion.entity.HexEntity;
import com.projecthero.mod.incursion.entity.IncursionDoomEntity;
import com.projecthero.mod.incursion.latveria.LatveriaCastle;
import com.projecthero.mod.incursion.latveria.LatveriaScenes.Cut;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.incursion.other.SuperiorEntity;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: thirty minutes with both machines running. Doombots come from the start ({@link Bots}). After one minute Doom feels it: he comes to one
 * machine and the three witches to the other, for {@link #VISIT} ticks at a time, and draws back for {@link #PAUSE} (nobody has to beat them: what
 * counts is that both machines still run at the end). A gate joins the two. They hunt whoever is within {@link #REACH} of a machine; where nobody
 * stands guard the machine goes in {@link #BREAKS} ticks, and with one of them both. Whoever falls is back after ten seconds, later fifteen.
 * Beaten attackers stay on their knees until the end.
 */
public final class Defence {
	public static final int LENGTH = 36000, SENSED = 1200, BREAKS = 400, GATE_WAIT = 300, BACK = 200, BACK_MORE = 50, BACK_MOST = 300, AT_LEAST = 12000;
	public static final double REACH = 300;
	/** How long Doom and the witches stay, and how long they are gone. */
	public static final int VISIT = 3000, PAUSE = 2400;
	/** How long the Superior Spider-Man holds his side alone, and how long he then needs to get up. */
	public static final int HOLDS = 9600, GASPS = 1200;
	/** What they were before they fell: only as long as they wait to come back. */
	private static final AttachmentType<Integer> WAS = AttachmentRegistry.createPersistent(ProjectHeroMod.id("machines_fallen"), Codec.INT);
	/** The Superior Spider-Man's signal: once per player. */
	private static final AttachmentType<Boolean> FRIEND = AttachmentRegistry.create(ProjectHeroMod.id("superior_friend"), b -> b.persistent(Codec.BOOL).copyOnDeath());
	private static final TicketType<ChunkPos> TICKET = TicketType.create("projecthero_machines", java.util.Comparator.comparingLong(ChunkPos::toLong), 100);

	/** Doom, Heliodor, Emerald, Amethyst. */
	private static final UUID[] FOES = new UUID[4];
	private static final HexEntity[] GATES = new HexEntity[2];
	private static final Map<UUID, Integer> FALLEN = new HashMap<>(), TIMES = new HashMap<>(), CROSSED = new HashMap<>(), SIDE = new HashMap<>();
	private static final int[] UNSEEN = new int[4];
	private static final Set<UUID> PART = new HashSet<>();
	private static int alone, gasps, ending, coming;
	private static boolean shown, visiting, guarded;

	private Defence() {
	}

	static void initialize() {
		Bots.initialize();
		ResourceLocation first = ProjectHeroMod.id("machines_fall");
		ServerLivingEntityEvents.ALLOW_DEATH.addPhaseOrdering(first, ProjectHeroMod.id("other_earth_fall"));
		ServerLivingEntityEvents.ALLOW_DEATH.register(first, (e, source, amount) -> !(e instanceof ServerPlayer p && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && falls(p)));
	}

	static void clear() {
		java.util.Arrays.fill(FOES, null);
		GATES[0] = GATES[1] = null;
		FALLEN.clear();
		TIMES.clear();
		CROSSED.clear();
		SIDE.clear();
		PART.clear();
		java.util.Arrays.fill(UNSEEN, 0);
		alone = gasps = ending = coming = 0;
		shown = visiting = guarded = false;
		Bots.clear();
	}

	/** Both are running. */
	public static boolean running(MinecraftServer server) {
		return IncursionState.get(server).machines.running();
	}

	private static Vec3 foot(MachineState m, int side) {
		int i = m.on(side);
		return i < 0 ? Vec3.ZERO : Vec3.atBottomCenterOf(m.at[i]);
	}

	/** Alive and near that machine; those in a scene count too. */
	private static List<ServerPlayer> near(MinecraftServer server, MachineState m, int side, double range) {
		Vec3 at = foot(m, side);
		return new ArrayList<>(Thief.sorted(Machines.level(server, side).players().stream().filter(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(at) < range * range).toList(), at));
	}

	// ================================================================ the start

	static void begin(MinecraftServer server, MachineState m) {
		clear();
		m.left = LENGTH;
		m.ran = 0;
		m.doom = -1;
		for (int i = 0; i < 2; i++) {
			m.beaten[i] = false;
			m.breaking[i] = 0;
		}
		java.util.Arrays.fill(m.health, 1);
		Machines.dirty(server);
		Machines.tell(server, "running", ChatFormatting.AQUA);
		IncursionState st = IncursionState.get(server);
		if (st.answer == OtherEarth.YES) {
			OtherEarth.comes(OtherEarth.level(server), foot(m, 1), 1);
		}
		scene(server, m, 0, MachineScenes.LINK_HOME, 64, null);
		scene(server, m, 1, MachineScenes.LINK_THERE, 64, null);
	}

	/** For whoever is near that machine: round it, looking north. {@code after} runs once, when the first of them is done with it. */
	private static void scene(MinecraftServer server, MachineState m, int side, Cut cut, double range, Runnable after) {
		ServerLevel level = Machines.level(server, side);
		Vec3 o = foot(m, side);
		boolean[] done = { false };
		int n = 0;
		for (ServerPlayer p : near(server, m, side, range)) {
			if (Cinematics.playing(p)) {
				continue;
			}
			double[] r = MachineScenes.ROUND[n % MachineScenes.ROUND.length];
			Vec3 at = stand(level, o.add(r[0], 0, r[1]), o);
			p.stopRiding();
			p.teleportTo(level, at.x, at.y, at.z, 180, 0);
			p.resetFallDistance();
			Cinematics.play(p, cut, at, 180, o, n++, null, new Cinematics.Director() {
				@Override
				public void finish(ServerPlayer who) {
					once();
				}

				@Override
				public void abort(ServerPlayer who, Cinematics.Reason why) {
					once();
				}

				private void once() {
					if (!done[0] && after != null) {
						after.run();
					}
					done[0] = true;
				}
			});
		}
		if (n == 0 && after != null) {
			after.run();
		}
	}

	/** Somewhere to stand near {@code at}, else beside the machine itself. */
	private static Vec3 stand(ServerLevel level, Vec3 at, Vec3 o) {
		for (Vec3 v : new Vec3[] { at, o.lerp(at, 0.6), o.add(1.2, 0, 1.2), o.add(-1.2, 0, 1.2), o.add(1.2, 0, -1.2), o.add(-1.2, 0, -1.2) }) {
			double y = DoombotEntity.groundAt(level, v.x, v.z, o.y);
			if (Math.abs(y - o.y) < 5 && level.noCollision(new AABB(v.x - 0.3, y + 0.05, v.z - 0.3, v.x + 0.3, y + 1.8, v.z + 0.3))) {
				return new Vec3(v.x, y, v.z);
			}
		}
		return o.add(0, 2, 0);
	}

	// ================================================================ every tick

	/** Whoever still waits though nobody counts any more: the game stopped meanwhile. */
	public static void strays(MinecraftServer server) {
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (p.hasAttached(WAS) && !FALLEN.containsKey(p.getUUID())) {
				up(p, Machines.state(server));
			}
		}
	}

	static void tick(MinecraftServer server, IncursionState st, MachineState m) {
		if (!m.running() || server.getPlayerList().getPlayers().isEmpty()) { // nobody online: it waits for them
			return;
		}
		if (ending > 0) {
			if (--ending == 0 || ending < 560 && server.getPlayerList().getPlayers().stream().noneMatch(p -> MachineScenes.SAVED.id.equals(Cinematics.scene(p)))) {
				Incursion.end(server, "message.projecthero.machines.saved");
			}
			return;
		}
		m.ran++;
		if (--m.left <= 0) {
			m.left = 1; // over in a moment
			saved(server, st, m);
			return;
		}
		if (m.left % 100 == 0) {
			Machines.dirty(server);
		}
		for (int side = 0; side < 2; side++) {
			ServerLevel level = Machines.level(server, side);
			ChunkPos c = new ChunkPos(BlockPos.containing(foot(m, side)));
			if (server.getTickCount() % 40 == 0) {
				level.getChunkSource().addRegionTicket(TICKET, c, 3, c);
			}
			if (Machines.out(m.on(side)) instanceof MachineEntity e) {
				e.work(MachineEntity.RUNS);
				e.breaks(m.breaking[side] * 100 / BREAKS);
			}
			gate(level, m, side);
		}
		fallen(server, m);
		if (server.getTickCount() % 20 == 0) {
			hud(server, m);
		}
		if (m.ran == SENSED) {
			senses(server, m);
		}
		bots(server, m);
		if (!m.running() || m.doom < 0) {
			return;
		}
		if (coming > 0) {
			coming--;
			return;
		}
		boolean was = visiting;
		visiting = visit(m);
		if (was && !visiting) {
			draws(server, m);
		} else if (!was && visiting && m.ran > SENSED + VISIT) {
			Machines.tell(server, "again", ChatFormatting.RED);
		}
		boolean guard = guarded = guard(server, st, m);
		for (int side = 0; side < 2; side++) {
			side(server, m, side, side == 1 && guard);
			if (!m.running()) {
				return;
			}
		}
	}

	/** Are Doom and the witches there just now? */
	static boolean visit(MachineState m) {
		return m.doom >= 0 && (m.ran - SENSED) % (VISIT + PAUSE) < VISIT;
	}

	/** They draw back for a while; what they have lost stays lost. */
	private static void draws(MinecraftServer server, MachineState m) {
		if (m.beaten[0] && m.beaten[1]) {
			return;
		}
		for (int k = 0; k < 4; k++) {
			if (m.health[k] > 0) {
				leaves(server, k);
			}
		}
		Machines.tell(server, "draw_back", ChatFormatting.GREEN);
	}

	private static void bots(MinecraftServer server, MachineState m) {
		for (int side = 0; side < 2; side++) {
			List<ServerPlayer> here = near(server, m, side, REACH).stream().filter(p -> !Cinematics.playing(p)).toList();
			Vec3 at = foot(m, side);
			ServerLevel level = Machines.level(server, side);
			if (level.isPositionEntityTicking(BlockPos.containing(at))) {
				Bots.tick(level, side, at, here, 1 - m.left / (float) LENGTH, side == 1 && guarded);
			}
			m.breaking[side] = Math.max(0, m.breaking[side]) + (m.beaten[side] ? 0 : Bots.harm(side));
			if (m.breaking[side] >= BREAKS) {
				lost(server, m, side);
				return;
			}
		}
	}

	/** Somebody fell on this side and will be back. */
	private static boolean awaited(MinecraftServer server, int side) {
		return FALLEN.keySet().stream().anyMatch(id -> SIDE.getOrDefault(id, -1) == side && server.getPlayerList().getPlayer(id) != null);
	}

	/** Doom has felt it. */
	private static void senses(MinecraftServer server, MachineState m) {
		m.doom = server.overworld().random.nextInt(2);
		Machines.dirty(server);
		Machines.tell(server, m.doom == 0 ? "senses_home" : "senses_there", ChatFormatting.RED);
		coming = 220; // whoever sees no scene has as long to get ready
		for (int side = 0; side < 2; side++) {
			scene(server, m, side, m.doom == side ? MachineScenes.SENSES_DOOM : MachineScenes.SENSES_WITCHES, 64, null);
		}
	}

	private static void side(MinecraftServer server, MachineState m, int side, boolean guard) {
		ServerLevel level = Machines.level(server, side);
		Vec3 at = foot(m, side);
		List<ServerPlayer> here = near(server, m, side, REACH);
		boolean loaded = level.isPositionEntityTicking(BlockPos.containing(at));
		if (here.isEmpty() && m.beaten[side]) {
			return;
		}
		if (here.isEmpty() && !guard) {
			if (awaited(server, side) && server.getTickCount() % 2 == 0) {
				return; // whoever fell is on the way back: half as fast
			}
			if (m.breaking[side]++ % 100 == 0) {
				Machines.tell(server, side == 0 ? "breaks_home" : "breaks_there", ChatFormatting.RED, (BREAKS - m.breaking[side]) / 20 + 1);
			}
			if (loaded && m.breaking[side] % 12 == 0) {
				DoomFx.sound(level, at, SoundEvents.ANVIL_LAND, 1.2f, 0.6f);
				DoomFx.forced(level, net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, at.add(0, 1, 0), 14, 0.5, 0.2);
			}
			if (m.breaking[side] >= BREAKS) {
				lost(server, m, side);
			}
			return;
		}
		if (m.breaking[side] > 0 && !Bots.at(side) && --m.breaking[side] == 0) { // it mends itself while nobody is at it
			if (loaded) {
				DoomFx.sound(level, at, SoundEvents.BEACON_ACTIVATE, 1, 1.5f);
			}
		}
		List<ServerPlayer> fighters = here.stream().filter(p -> !Cinematics.playing(p)).toList();
		if (fighters.isEmpty() || !visiting || m.beaten[side]) {
			return;
		}
		if (m.doom == side) {
			foe(level, m, 0, side, at, fighters);
			if (m.health[0] <= 0) {
				beaten(server, m, side);
			}
		} else {
			for (int k = 1; k < 4; k++) {
				foe(level, m, k, side, at, fighters);
			}
			if (m.health[1] <= 0 && m.health[2] <= 0 && m.health[3] <= 0) {
				beaten(server, m, side);
			}
		}
	}

	private static void beaten(MinecraftServer server, MachineState m, int side) {
		m.beaten[side] = true;
		Machines.dirty(server);
		Machines.tell(server, side == m.doom ? "doom_down" : "witches_down", ChatFormatting.GREEN);
		hud(server, m);
	}

	// ================================================================ the attackers

	/** Number {@code k} of them: there, near whoever they hunt, and remembered. */
	private static void foe(ServerLevel level, MachineState m, int k, int side, Vec3 at, List<ServerPlayer> fighters) {
		Mob e = FOES[k] != null && level.getEntity(FOES[k]) instanceof Mob x && x.isAlive() ? x : null;
		if (m.health[k] <= 0) {
			return;
		}
		if (e == null) {
			ServerPlayer near = fighters.get(level.random.nextInt(fighters.size()));
			Vec3 c = near.distanceToSqr(at) < 60 * 60 ? at : near.position();
			e = spawn(level, m, k, beside(level, c, 9 + 2 * k), fighters.size());
			FOES[k] = e == null ? null : e.getUUID();
			UNSEEN[k] = 0;
			return;
		}
		if (e instanceof HaazarethEntity w && w.down()) {
			m.health[k] = 0;
			return;
		}
		if (level.getGameTime() % 20 != 0) {
			return;
		}
		m.health[k] = Math.max(0.01f, e.getHealth() / e.getMaxHealth());
		ServerPlayer p = null;
		for (ServerPlayer q : fighters) {
			if (p == null || q.distanceToSqr(e) < p.distanceToSqr(e)) {
				p = q;
			}
		}
		boolean sees = p.distanceToSqr(e) < 40 * 40 && e.hasLineOfSight(p);
		UNSEEN[k] = sees ? 0 : UNSEEN[k] + 1;
		if (p.distanceToSqr(e) > 52 * 52 && UNSEEN[k] >= 3 || UNSEEN[k] >= 10) { // behind a wall, or run off: he is there too
			Vec3 to = beside(level, p.position(), 3.5);
			HexEntity.open(level, HexEntity.DOOR, e.position(), e.getYRot(), 1.4f, 24, null);
			HexEntity.open(level, HexEntity.DOOR, to, e.getYRot(), 1.4f, 24, null);
			e.teleportTo(to.x, to.y, to.z);
			if (e instanceof HeliodorEntity h) {
				h.setHome(to, h.getYRot());
			}
			e.setTarget(p);
			UNSEEN[k] = 0;
		} else if (e.getTarget() == null && p.distanceToSqr(e) < 48 * 48) {
			e.setTarget(p);
		}
	}

	private static Mob spawn(ServerLevel level, MachineState m, int k, Vec3 at, int fighters) {
		Mob e = switch (k) {
			case 0 -> IncursionDoomEntity.spawn(level, at, 0, fighters, (l, d) -> {
				MachineState now = Machines.state(l.getServer());
				now.health[0] = 0;
				Machines.dirty(l.getServer());
				d.kneels();
			});
			case 1 -> {
				HeliodorEntity h = IncursionItems.HELIODOR.create(level);
				if (h != null) {
					h.guard = true;
					h.setHome(at, 0);
					level.addFreshEntity(h);
				}
				yield h;
			}
			default -> {
				HaazarethEntity w = (k == 2 ? IncursionItems.EMERALD : IncursionItems.AMETHYST).create(level);
				if (w != null) {
					w.setHome(at, 0, fighters);
					level.addFreshEntity(w);
				}
				yield w;
			}
		};
		if (e != null) {
			e.setHealth(Math.max(1, e.getMaxHealth() * m.health[k]));
			HexEntity.open(level, HexEntity.DOOR, at, 0, 1.5f, 36, null);
		}
		return e;
	}

	/** Heliodor flees when she is beaten. True: she was one of these. */
	public static boolean fled(ServerLevel level, HeliodorEntity h) {
		if (!h.getUUID().equals(FOES[1])) {
			return false;
		}
		Machines.state(level.getServer()).health[1] = 0;
		Machines.dirty(level.getServer());
		return true;
	}

	private static Vec3 beside(ServerLevel level, Vec3 from, double away) {
		for (int i = 0; i < 16; i++) {
			double a = level.random.nextDouble() * Math.PI * 2, r = away * (1 - i / 20.0), x = from.x + Math.cos(a) * r, z = from.z + Math.sin(a) * r;
			if (!level.isLoaded(BlockPos.containing(x, from.y, z))) {
				continue;
			}
			double y = DoombotEntity.groundAt(level, x, z, from.y);
			if (Math.abs(y - from.y) < 3 + i / 4 && level.noCollision(new AABB(x - 0.35, y + 0.05, z - 0.35, x + 0.35, y + 2, z + 0.35))) {
				return new Vec3(x, y, z);
			}
		}
		return from;
	}

	// ================================================================ the Superior Spider-Man

	/** True while he stands on his side. Alone he can hold it for some minutes, then he needs help. */
	private static boolean guard(MinecraftServer server, IncursionState st, MachineState m) {
		if (st.answer == OtherEarth.NO) {
			if (st.superiorDown <= 0) {
				rises(server, st, m);
			}
			return false;
		}
		if (st.answer != OtherEarth.YES || m.beaten[1]) {
			return st.answer == OtherEarth.YES;
		}
		ServerLevel level = OtherEarth.level(server);
		Vec3 at = foot(m, 1);
		List<ServerPlayer> here = near(server, m, 1, REACH);
		if (!here.isEmpty()) {
			alone = Math.max(0, alone - 8);
			gasps = Math.min(gasps, 200);
			SuperiorEntity s = Machines.him(server);
			if (s == null && server.getTickCount() % 20 == 0 || s != null && s.distanceToSqr(at) > 120 * 120) {
				s = OtherEarth.comes(level, at, 1);
			}
			if (s != null) {
				s.post(at);
				return s.mood() == SuperiorEntity.ALLY;
			}
			return false;
		}
		if (gasps > 0) {
			if (--gasps == 0) {
				alone = 0;
				Machines.tell(server, "he_stands", ChatFormatting.GREEN);
			}
			return false;
		}
		alone++;
		if (alone == HOLDS - 1800) {
			Machines.tell(server, "he_tires", ChatFormatting.GOLD);
		} else if (alone >= HOLDS) {
			gasps = GASPS;
			Machines.tell(server, "he_falls", ChatFormatting.RED);
			return false;
		}
		return true;
	}

	/** He was beaten, wakes, and sees what comes: from here on he helps. */
	private static void rises(MinecraftServer server, IncursionState st, MachineState m) {
		st.answer = OtherEarth.YES;
		st.setDirty();
		Machines.tell(server, "he_joins", ChatFormatting.GREEN);
		SuperiorEntity old = Machines.him(server);
		if (old != null) {
			old.discard();
		}
		Vec3 at = foot(m, 1);
		scene(server, m, 1, MachineScenes.GETS_UP, 64, () -> OtherEarth.comes(OtherEarth.level(server), at, 1));
	}

	// ================================================================ the gate between them

	private static void gate(ServerLevel level, MachineState m, int side) {
		Vec3 o = foot(m, side);
		if (!level.isPositionEntityTicking(BlockPos.containing(o))) {
			return;
		}
		if (GATES[side] == null || GATES[side].isRemoved() || GATES[side].tickCount > 11900) {
			if (GATES[side] != null) {
				GATES[side].discard();
			}
			Vec3 at = stand(level, o.add(side == 0 ? 5 : -5, 0, 0), o);
			GATES[side] = HexEntity.open(level, HexEntity.GATE, at, 90, 1.6f, 12000, null);
			return;
		}
		HexEntity g = GATES[side];
		if (g.tickCount < HexEntity.OPENS) {
			return;
		}
		Vec3 c = g.position().add(0, g.size(), 0);
		for (ServerPlayer p : List.copyOf(level.players())) {
			Vec3 d = p.getBoundingBox().getCenter().subtract(c);
			if (!p.isAlive() || p.isSpectator() || Cinematics.playing(p) || Math.abs(d.x) > 0.8 || Math.hypot(d.y, d.z) > g.size() || Machines.carried(p) >= 0) {
				continue;
			}
			int now = p.server.getTickCount(), wait = CROSSED.getOrDefault(p.getUUID(), -GATE_WAIT) + GATE_WAIT - now;
			if (wait > 0) {
				Machines.say(p, "gate_wait", ChatFormatting.RED, (wait + 19) / 20);
				continue;
			}
			CROSSED.put(p.getUUID(), now);
			to(p, m, 1 - side);
			DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.PORTAL_TRAVEL, 0.3f, 1.5f);
		}
	}

	/** Beside the machine of that side. */
	private static void to(ServerPlayer p, MachineState m, int side) {
		ServerLevel level = Machines.level(p.server, side);
		Vec3 o = foot(m, side);
		level.getChunk(BlockPos.containing(o));
		if (side == 1 && !OtherEarth.here(p)) {
			OtherEarth.leaves(p);
		}
		Vec3 at = stand(level, o.add(0, 0, 3), o);
		p.stopRiding();
		p.teleportTo(level, at.x, at.y, at.z, 180, 0);
		p.resetFallDistance();
	}

	// ================================================================ falling

	private static boolean falls(ServerPlayer p) {
		MachineState m = Machines.state(p.server);
		if (!m.running() || ending > 0 || m.doom < 0 || Cinematics.playing(p) || p.isSpectator()) {
			return false;
		}
		int side = p.level() == p.server.overworld() ? 0 : OtherEarth.here(p) ? 1 : -1;
		if (side < 0 || p.position().distanceToSqr(foot(m, side)) > REACH * REACH) {
			return false;
		}
		int times = TIMES.merge(p.getUUID(), 1, Integer::sum), wait = Math.min(BACK_MOST, BACK + (times - 1) * BACK_MORE);
		com.projecthero.mod.incursion.other.WebTrap.free(p);
		p.stopRiding();
		p.setHealth(p.getMaxHealth());
		p.clearFire();
		p.setAttached(WAS, p.gameMode.getGameModeForPlayer().getId());
		FALLEN.put(p.getUUID(), wait);
		SIDE.put(p.getUUID(), side);
		p.setGameMode(GameType.SPECTATOR);
		Machines.tell(p.server, "fell_there", ChatFormatting.RED, p.getDisplayName(), wait / 20);
		p.playNotifySound(SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 0.8f, 0.6f);
		return true;
	}

	private static void fallen(MinecraftServer server, MachineState m) {
		for (UUID id : List.copyOf(FALLEN.keySet())) {
			int left = FALLEN.merge(id, -1, Integer::sum);
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null) {
				FALLEN.remove(id); // their attachment remembers
				continue;
			}
			Vec3 o = foot(m, SIDE.getOrDefault(id, 0));
			if (p.distanceToSqr(o) > 64 * 64 && p.level() == Machines.level(server, SIDE.getOrDefault(id, 0))) {
				p.teleportTo(o.x, o.y + 6, o.z);
			}
			if (left <= 0) {
				up(p, m);
			}
		}
	}

	/** On their feet again, beside the machine if it still runs. */
	private static void up(ServerPlayer p, MachineState m) {
		GameType was = GameType.byId(p.getAttachedOrElse(WAS, 0));
		Integer side = SIDE.remove(p.getUUID());
		FALLEN.remove(p.getUUID());
		p.removeAttached(WAS);
		p.setGameMode(was == GameType.SPECTATOR ? GameType.SURVIVAL : was);
		p.setHealth(p.getMaxHealth());
		p.getFoodData().eat(6, 0.6f);
		p.resetFallDistance();
		if (m.running()) {
			to(p, m, side != null ? side : OtherEarth.here(p) ? 1 : 0);
			p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4, true, false, true));
		} else if (OtherEarth.here(p)) {
			OtherEarth.home(p);
		} else {
			double y = DoombotEntity.groundAt(p.serverLevel(), p.getX(), p.getZ(), p.getY());
			p.teleportTo(p.getX(), y, p.getZ());
		}
	}

	// ================================================================ how it ends

	private static void lost(MinecraftServer server, MachineState m, int side) {
		ServerLevel level = Machines.level(server, side);
		DoomFx.sound(level, foot(m, side), SoundEvents.GENERIC_EXPLODE.value(), 3, 0.7f);
		for (int s = 0; s < 2; s++) {
			scene(server, m, s, MachineScenes.FALL, 64, null);
		}
		away(server);
		m.left = 0;
		m.lost = true;
		m.doom = -1;
		m.where[0] = m.where[1] = MachineState.BROKEN;
		m.wait[0] = m.wait[1] = Integer.MAX_VALUE;
		m.breaking[0] = m.breaking[1] = 0;
		IncursionState st = IncursionState.get(server);
		st.remaining = Math.max(st.remaining, AT_LEAST);
		st.setDirty();
		Machines.tell(server, "lost", ChatFormatting.RED);
		hud(server, m);
	}

	private static void saved(MinecraftServer server, IncursionState st, MachineState m) {
		boolean doom = m.health[0] <= 0;
		ending = 600;
		for (UUID id : List.copyOf(FALLEN.keySet())) {
			if (server.getPlayerList().getPlayer(id) instanceof ServerPlayer p) {
				up(p, m);
			}
		}
		for (int side = 0; side < 2; side++) {
			PART.addAll(near(server, m, side, REACH).stream().map(Entity::getUUID).toList());
		}
		for (UUID id : PART) {
			if (server.getPlayerList().getPlayer(id) instanceof ServerPlayer p) {
				reward(p, doom);
			}
		}
		away(server);
		OtherEarth.saved(server);
		for (int side = 0; side < 2; side++) {
			scene(server, m, side, MachineScenes.SAVED, REACH, null);
		}
		hud(server, m);
		Machines.dirty(server);
	}

	/** His signal and some experience; whoever also beat Doom gets everything that gives. */
	static void reward(ServerPlayer p, boolean doom) {
		if (!p.getAttachedOrElse(FRIEND, false)) {
			p.setAttached(FRIEND, true);
			ItemStack s = new ItemStack(MachineItems.SIGNAL);
			if (!p.getInventory().add(s)) {
				p.drop(s, false);
			}
			p.sendSystemMessage(SuperiorEntity.words("friend"));
		}
		ExperienceOrb.award(p.serverLevel(), p.position(), 900);
		if (doom) {
			LatveriaCastle.reward(p);
		}
	}

	private static void leaves(MinecraftServer server, int k) {
		for (int side = 0; side < 2 && FOES[k] != null; side++) {
			ServerLevel l = Machines.level(server, side);
			Entity e = l == null ? null : l.getEntity(FOES[k]);
			if (e instanceof IncursionDoomEntity d) {
				d.vanish();
			} else if (e instanceof HeliodorEntity h) {
				h.slipAway();
			} else if (e instanceof HaazarethEntity w) {
				w.slipAway();
			}
		}
		FOES[k] = null;
	}

	/** Doom, the witches and the gates go. */
	private static void away(MinecraftServer server) {
		for (int k = 0; k < 4; k++) {
			leaves(server, k);
		}
		Bots.away(server);
		for (int i = 0; i < 2; i++) {
			if (GATES[i] != null) {
				GATES[i].discard();
				GATES[i] = null;
			}
		}
		if (Machines.him(server) instanceof SuperiorEntity s) {
			s.post(null);
		}
	}

	/** The Incursion is over, however it went. */
	static void over(MinecraftServer server) {
		away(server);
		MachineState m = Machines.state(server);
		boolean was = m.running();
		m.left = 0;
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (p.hasAttached(WAS)) {
				up(p, m);
			}
		}
		if (was) {
			hud(server, m);
		}
		clear();
	}

	// ================================================================ what they see

	private static void hud(MinecraftServer server, MachineState m) {
		boolean on = m.running() && ending == 0;
		if (!on && !shown) {
			return;
		}
		shown = on;
		int beaten = (m.beaten[0] ? 1 : 0) | (m.beaten[1] ? 2 : 0) | (m.doom + 1) << 2 | (visiting ? 16 : 0);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (ServerPlayNetworking.canSend(p, MachinePayload.TYPE)) {
				int side = p.level() == server.overworld() ? 0 : OtherEarth.here(p) ? 1 : -1;
				ServerPlayNetworking.send(p, new MachinePayload(on ? m.left : 0, side, m.breaking[0] * 100 / BREAKS, m.breaking[1] * 100 / BREAKS, beaten | (side < 0 ? 0 : Math.min(31, Bots.alive(side)) << 5), (FALLEN.getOrDefault(p.getUUID(), 0) + 19) / 20));
			}
		}
	}

	/** For operators, films and tests: jumps ahead. */
	static void ahead(MinecraftServer server, int left) {
		MachineState m = Machines.state(server);
		if (m.running()) {
			m.left = Math.max(2, left);
			Machines.dirty(server);
		}
	}

	static void sense(MinecraftServer server, int doom) {
		MachineState m = Machines.state(server);
		if (m.running() && m.doom < 0) {
			m.ran = Math.max(m.ran, SENSED);
			senses(server, m);
			if (doom >= 0) {
				m.doom = doom;
			}
		}
	}

	static LivingEntity foe(ServerLevel level, int k) {
		return FOES[k] != null && level.getEntity(FOES[k]) instanceof LivingEntity e ? e : null;
	}

	static Component time(int ticks) {
		return Component.literal("%d:%02d".formatted(ticks / 1200, ticks / 20 % 60));
	}
}
