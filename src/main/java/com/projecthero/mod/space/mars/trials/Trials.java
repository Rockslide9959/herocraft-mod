package com.projecthero.mod.space.mars.trials;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceSeamlessPayload;
import com.projecthero.mod.space.mars.api.MarsFreedom;
import com.projecthero.mod.space.mars.api.MarsTrials;
import com.projecthero.mod.space.mars.api.MarsUnderground;
import com.projecthero.mod.space.mars.api.TrialArena;
import com.projecthero.mod.space.mars.api.TrialCast;
import com.projecthero.mod.space.mars.api.TrialMatch;
import com.projecthero.mod.space.mars.api.TrialMatches;
import com.projecthero.mod.space.mars.api.TrialRewards;
import com.projecthero.mod.space.mars.trials.TrialTeam.Member;
import com.projecthero.mod.space.mars.trials.TrialTeam.Phase;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;
import com.projecthero.mod.space.mob.SpaceMobs;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadKnockdown;
import com.projecthero.mod.squad.SquadManager;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Trials of Ares: the rules. Who gets taken, the team's way through cell, lift, match and back, surrender, winning. Every
 * player named in {@link TrialsData} is checked every tick ({@link #place} / {@link #contain}), so whatever happened to them (a crash,
 * a relog, another mod's teleport) ends with them in their cell, in the arena or free.
 */
public final class Trials {
	/** How near a squadmate must be to be taken too. Strangers must also stand in a forbidden place. */
	static final double GROUP_RADIUS = 50;
	/** Half seconds you get in a forbidden place before they come. */
	private static final int GRACE = 12;
	public static final int LIFT_TICKS = 220;
	public static final int COUNTDOWN = 100;
	/** Half a team waits this long on the lift, then the guards fetch the others: nobody can hold the rest up. */
	private static final int FETCH = 1_200;
	private static final int AFTER_TICKS = 110;
	private static final int WIN_TICKS = 240;
	/** Free air on the surface after getting out. */
	private static final int AIR_TICKS = 5 * 60 * 20;

	private static boolean moving;
	private static Map<UUID, TrialTeam> index;
	private static TrialTeam[] slots;
	private static MinecraftServer indexed;
	/** Half seconds in a forbidden place / last warning / end of the free air, per player. */
	private static final Map<UUID, Integer> GRACE_USED = new HashMap<>();
	private static final Map<UUID, Long> WARNED = new HashMap<>();
	private static final Map<UUID, Long> AIR_UNTIL = new HashMap<>();
	/** Late arrivals (team id to player): ticks since their own pulse. Their team is inside already. */
	private static final Map<Integer, Map<UUID, Integer>> LATE = new HashMap<>();

	private Trials() {
	}

	static void clearSessionState() {
		moving = false;
		index = null;
		slots = null;
		indexed = null;
		GRACE_USED.clear();
		WARNED.clear();
		AIR_UNTIL.clear();
		LATE.clear();
		TrialsBars.clearSessionState();
	}

	// ---------------------------------------------------------------- lookups

	private static void reindex(MinecraftServer server) {
		Map<UUID, TrialTeam> map = new HashMap<>();
		TrialTeam[] bySlot = new TrialTeam[TrialsPlan.MAX_SLOTS];
		for (TrialTeam t : TrialsData.get(server).teams()) {
			if (t.slot >= 0 && t.slot < bySlot.length) {
				bySlot[t.slot] = t;
			}
			t.members.keySet().forEach(id -> map.put(id, t));
		}
		slots = bySlot;
		indexed = server;
		index = map;
	}

	static void changed(MinecraftServer server) {
		TrialsData.get(server).setDirty();
		index = null;
	}

	@Nullable
	public static TrialTeam teamOf(MinecraftServer server, UUID player) {
		if (index == null || indexed != server) {
			reindex(server);
		}
		return index.get(player);
	}

	@Nullable
	public static TrialTeam teamOf(ServerPlayer p) {
		return teamOf(p.server, p.getUUID());
	}

	@Nullable
	static TrialTeam teamInSlot(MinecraftServer server, int slot) {
		if (server == null) {
			return null;
		}
		if (index == null || indexed != server) {
			reindex(server);
		}
		return slot < 0 || slot >= slots.length ? null : slots[slot];
	}

	/** {@code SquadManager.sameSquad}: two people in one Trials team are squadmates while it lasts. */
	public static boolean sameTeam(UUID a, UUID b) {
		TrialTeam t = index == null ? null : index.get(a);
		return t != null && t.members.containsKey(b);
	}

	/** The others of {@code p}'s team who are online. */
	public static List<ServerPlayer> teammates(ServerPlayer p) {
		TrialTeam t = teamOf(p);
		return t == null ? List.of() : t.online(p.server).stream().filter(o -> o != p).toList();
	}

	static boolean moving() {
		return moving;
	}

	@Nullable
	static Mob cast(TrialCast.Role role, ServerLevel level, int variant) {
		Mob m = TrialCast.create(role, level, variant);
		return m != null ? m : SpaceMobs.MARTIAN_RAIDER.create(level);
	}

	/** In another scene: not now. */
	static boolean busy(ServerPlayer p) {
		return com.projecthero.mod.space.rocket.Rockets.inFlight(p) || com.projecthero.mod.shazam.journey.ShazamJourney.inJourney(p)
				|| com.projecthero.mod.symbiote.trial.SymbioteTrial.inTrial(p) // v0.18.11
				|| com.projecthero.mod.hulk.HulkMind.inSession(p) || com.projecthero.mod.blackpanther.plane.AncestralPlane.inPlane(p);
	}

	private static boolean late(TrialTeam t, UUID id) {
		Map<UUID, Integer> late = LATE.get(t.id);
		return late != null && late.containsKey(id);
	}

	// ---------------------------------------------------------------- getting taken

	/** Every half second, for a player on Mars. */
	private static void watch(ServerPlayer p) {
		UUID id = p.getUUID();
		if (!MarsTrialsMod.kidnapping(p.server) || !takeable(p)) {
			GRACE_USED.remove(id);
			return;
		}
		TrialTeam beside = beside(p);
		if (beside != null) {
			GRACE_USED.remove(id);
			ProjectHeroMod.LOGGER.info("[trials] team {} (slot {}) taken too: {}", beside.id, beside.slot, p.getGameProfile().getName());
			arrive(p, beside);
			return;
		}
		ServerLevel level = p.serverLevel();
		BlockPos pos = p.blockPosition();
		long now = level.getGameTime();
		if (MarsUnderground.forbidden(level, pos)) {
			int used = GRACE_USED.merge(id, 1, Integer::sum);
			if (used % 2 == 1) {
				Abduction.drum(p, 0.5f + used * 0.04f, 0.55f);
			}
			if (used == 1 || used == GRACE / 2) {
				p.displayClientMessage(Component.translatable("projecthero.trials.warn.last").withStyle(ChatFormatting.RED), true);
			}
			if (used >= GRACE) {
				GRACE_USED.remove(id);
				capture(p);
			}
			return;
		}
		// stepping out gives the time back slowly, so nobody dances on the line
		if (p.tickCount % 40 < 10) {
			GRACE_USED.computeIfPresent(id, (k, v) -> v <= 1 ? null : v - 1);
		}
		if (MarsUnderground.warned(level, pos)) {
			if (p.tickCount % 60 < 10) {
				Abduction.drum(p, 0.35f, 0.5f);
			}
			if (now - WARNED.getOrDefault(id, -10_000L) > 1_200) {
				WARNED.put(id, now);
				p.displayClientMessage(Component.translatable("projecthero.trials.warn.first").withStyle(ChatFormatting.GOLD), true);
			}
		}
	}

	/** The team being taken right now that {@code p} walked in on (the same rule as {@link #group}), so friends a few steps behind aren't split off. */
	@Nullable
	private static TrialTeam beside(ServerPlayer p) {
		for (TrialTeam t : TrialsData.get(p.server).teams()) {
			if (t.abduction == null || t.abduction.moved()) {
				continue;
			}
			for (ServerPlayer o : t.online(p.server)) {
				if (o.level() == p.level() && o.distanceToSqr(p) <= GROUP_RADIUS * GROUP_RADIUS
						&& (SquadManager.get(p.server).sameSquad(o.getUUID(), p.getUUID()) || MarsUnderground.forbidden(p.serverLevel(), p.blockPosition()))) {
					return t;
				}
			}
		}
		return null;
	}

	private static boolean takeable(ServerPlayer o) {
		return o.isAlive() && !o.isCreative() && !o.isSpectator() && !MarsFreedom.isFree(o) && teamOf(o) == null && !busy(o);
	}

	/** {@code p} and everybody who belongs with them: squadmates within 50 blocks, strangers caught underground beside them. */
	static Set<ServerPlayer> group(ServerPlayer p) {
		Set<ServerPlayer> group = new LinkedHashSet<>();
		group.add(p);
		SquadManager squads = SquadManager.get(p.server);
		List<ServerPlayer> queue = new ArrayList<>(List.of(p));
		while (!queue.isEmpty()) {
			ServerPlayer g = queue.remove(0);
			for (ServerPlayer o : g.serverLevel().players()) {
				if (!group.contains(o) && takeable(o) && o.distanceToSqr(g) <= GROUP_RADIUS * GROUP_RADIUS
						&& (squads.sameSquad(o.getUUID(), g.getUUID())
								|| o.level().dimension() == SpaceDimensions.MARS && MarsUnderground.forbidden(o.serverLevel(), o.blockPosition()))) {
					group.add(o);
					queue.add(o);
				}
			}
		}
		return group;
	}

	/** Takes {@code p} and their group, now. Null if it can't be done. */
	@Nullable
	public static TrialTeam capture(ServerPlayer p) {
		MinecraftServer server = p.server;
		if (TrialsWorld.level(server) == null || teamOf(p) != null || !p.isAlive()) {
			return null;
		}
		Set<ServerPlayer> group = group(p);
		TrialTeam team = null;
		for (ServerPlayer o : group) {
			TrialTeam t = squadTeam(o);
			if (t != null) {
				team = t; // their friends are already in there
			}
		}
		if (team != null) {
			for (ServerPlayer o : group) {
				arrive(o, team);
			}
			return team;
		}
		team = TrialsData.get(server).create(false);
		if (team == null) {
			return null;
		}
		team.phase(Phase.ABDUCTION);
		team.abduction = new Abduction(team, Abduction.Stage.OMEN);
		for (ServerPlayer o : group) {
			team.add(o);
		}
		changed(server);
		for (ServerPlayer o : group) {
			refresh(o, team);
			invite(o, team);
		}
		ProjectHeroMod.LOGGER.info("[trials] team {} (slot {}) taken: {}", team.id, team.slot, team.members.values().stream().map(m -> m.name).toList());
		return team;
	}

	/** The team a squadmate of {@code p} is held in, or null. */
	@Nullable
	private static TrialTeam squadTeam(ServerPlayer p) {
		Squad squad = SquadManager.get(p.server).squadOf(p.getUUID());
		if (squad != null) {
			for (UUID id : squad.members()) {
				TrialTeam t = teamOf(p.server, id);
				if (t != null && !t.champion) {
					return t;
				}
			}
		}
		return null;
	}

	/** Joins a team that has been taken already: into the scene if it is still going on, else a short one of their own. */
	private static void arrive(ServerPlayer p, TrialTeam t) {
		t.add(p);
		changed(p.server);
		if (t.abduction == null || t.abduction.moved()) {
			LATE.computeIfAbsent(t.id, k -> new HashMap<>()).put(p.getUUID(), 0);
			p.closeContainer();
			TrialsGuard.toBase(p);
			TrialsNet.send(p, new TrialsNet.Scene(Abduction.Stage.PULSE.ordinal(), 0, t.slot, List.of(p.getUUID()), 0, 1));
			p.playNotifySound(SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 0.8f, 0.6f);
		}
		refresh(p, t);
	}

	/** Squadmates elsewhere on Mars may come too. */
	private static void invite(ServerPlayer from, TrialTeam team) {
		Squad squad = SquadManager.get(from.server).squadOf(from.getUUID());
		if (squad == null) {
			return;
		}
		for (UUID id : squad.members()) {
			ServerPlayer o = from.server.getPlayerList().getPlayer(id);
			if (o == null || o == from || teamOf(o) != null || o.level().dimension() != SpaceDimensions.MARS || !o.isAlive()) {
				continue;
			}
			o.sendSystemMessage(Component.translatable("projecthero.trials.invite", from.getGameProfile().getName()).withStyle(ChatFormatting.RED).append(" ")
					.append(Component.translatable("projecthero.trials.invite.button").withStyle(s -> s.withColor(ChatFormatting.GOLD).withBold(true)
							.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/trials join"))
							.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("projecthero.trials.invite.hover"))))));
		}
	}

	/** {@code /trials join}: gives themself up to be with their squad. */
	static boolean joinSquad(ServerPlayer p) {
		if (teamOf(p) != null || p.level().dimension() != SpaceDimensions.MARS || !p.isAlive() || p.isSpectator() || p.isCreative() || busy(p)) {
			return false;
		}
		TrialTeam t = squadTeam(p);
		if (t == null) {
			return false;
		}
		arrive(p, t);
		return true;
	}

	/** A free player walks in for the harder version, with any free squadmates standing next to them. */
	static boolean enterAsChampion(ServerPlayer p) {
		TrialTeam team = !MarsFreedom.isFree(p) || teamOf(p) != null || TrialsWorld.level(p.server) == null || !TrialMatches.complete() || busy(p) ? null
				: TrialsData.get(p.server).create(true);
		if (team == null) {
			p.displayClientMessage(Component.translatable("projecthero.trials.champion.no").withStyle(ChatFormatting.RED), true);
			return false;
		}
		List<ServerPlayer> group = new ArrayList<>(List.of(p));
		for (ServerPlayer o : p.serverLevel().players()) {
			if (o != p && o.distanceToSqr(p) < 12 * 12 && MarsFreedom.isFree(o) && teamOf(o) == null && o.isAlive() && !o.isSpectator()
					&& SquadManager.get(p.server).sameSquad(o.getUUID(), p.getUUID())) {
				group.add(o);
			}
		}
		group.forEach(team::add);
		changed(p.server);
		for (ServerPlayer o : group) {
			TrialsNet.send(o, new TrialsNet.Fade(0, 30, 20));
			place(o, team);
			greet(o, team);
		}
		return true;
	}

	// ---------------------------------------------------------------- moving people

	/** The only way a captive changes place: slot-local feet position. */
	static void move(ServerPlayer p, int slot, Vec3 local, float yaw) {
		ServerLevel to = TrialsWorld.level(p.server);
		if (to != null) {
			send(p, to, TrialsPlan.world(slot, local.x, local.y, local.z), yaw);
		}
	}

	private static void send(ServerPlayer p, ServerLevel to, Vec3 at, float yaw) {
		boolean was = moving;
		moving = true;
		try {
			com.projecthero.mod.space.mars.rover.Rovers.release(p); // or it would claim its driver back
			p.stopRiding();
			p.ejectPassengers();
			p.stopFallFlying();
			to.getChunkSource().getChunk(((int) Math.floor(at.x)) >> 4, ((int) Math.floor(at.z)) >> 4, ChunkStatus.FULL, true);
			if (p.level() == to) {
				p.teleportTo(to, at.x, at.y, at.z, yaw, 0);
			} else {
				TrialsNet.send(p, new SpaceSeamlessPayload(to.dimension().location()));
				p.changeDimension(new DimensionTransition(to, at, Vec3.ZERO, yaw, 0, e -> {
				}));
			}
			p.setDeltaMovement(Vec3.ZERO);
			p.hurtMarked = true;
			p.fallDistance = 0;
		} finally {
			moving = was;
		}
	}

	/** Puts a member where they belong right now. Used after a login, a respawn, a crash, a stray teleport. */
	static void place(ServerPlayer p, TrialTeam team) {
		Member m = team.members.get(p.getUUID());
		if (m == null) {
			return;
		}
		if (m.wonAway) {
			win(p, team);
			return;
		}
		Vec3 cell = TrialsPlan.cell(m.cell);
		switch (team.phase) {
			case ABDUCTION -> {
				if (team.abduction != null && team.abduction.moved()) {
					move(p, team.slot, cell, TrialsPlan.cellYaw(m.cell));
				}
			}
			case FIGHT, AFTER -> {
				if (m.inMatch && !m.fallen && team.run != null) {
					move(p, team.slot, team.run.entry(m.cell), 180);
				} else {
					m.fallen = true;
					move(p, team.slot, TrialsPlan.balcony(m.cell), 180);
				}
			}
			case LIFT -> move(p, team.slot, new Vec3(0.5, liftY(team.phaseTicks), TrialsPlan.LIFT_Z + 0.5), 180);
			default -> {
				if (team.champion) {
					move(p, team.slot, new Vec3(-0.5 + m.cell % 3, TrialsPlan.PRISON, 84.5), 180);
				} else {
					move(p, team.slot, cell, TrialsPlan.cellYaw(m.cell));
				}
			}
		}
		refresh(p, team);
	}

	/** What they are, for the rules and everybody's clients. */
	static void refresh(ServerPlayer p, TrialTeam team) {
		Member m = team.members.get(p.getUUID());
		TrialsGuard.state(p, late(team, p.getUUID()) ? TrialsGuard.OUT_COLD : switch (team.phase) {
			case ABDUCTION -> team.abduction != null && !team.abduction.outCold() ? TrialsGuard.HUNTED : TrialsGuard.OUT_COLD;
			case FIGHT, AFTER -> m.inMatch && !m.fallen ? TrialsGuard.FIGHTER : TrialsGuard.FALLEN;
			default -> TrialsGuard.PRISONER;
		});
	}

	/** Outside the rooms they belong in? Back they go. */
	private static void contain(ServerPlayer p, TrialTeam team) {
		Member m = team.members.get(p.getUUID());
		Vec3 l = TrialsPlan.local(p.position());
		boolean ok = p.level().dimension() == TrialsPlan.TRIALS && TrialsPlan.slotOf(p.getX()) == team.slot && switch (team.phase) {
			case FIGHT, AFTER -> m.inMatch && !m.fallen ? TrialsPlan.inArena(l, team.run != null && team.run.collapsed()) : TrialsPlan.inBalcony(l);
			case LIFT -> Math.abs(l.y - liftY(team.phaseTicks)) < 3.5 && Math.hypot(l.x - 0.5, l.z - TrialsPlan.LIFT_Z - 0.5) < 7;
			default -> TrialsPlan.inPrison(l);
		};
		if (!ok) {
			place(p, team);
		}
	}

	/** Feet height of the lift {@code t} ticks into its ride. Shared with the client. */
	public static double liftY(double t) {
		double k = net.minecraft.util.Mth.clamp((t - 24) / (LIFT_TICKS - 34.0), 0, 1);
		k = k * k * (3 - 2 * k);
		return TrialsPlan.PRISON + (TrialsPlan.FLOOR - TrialsPlan.PRISON) * k;
	}

	// ---------------------------------------------------------------- the tick

	static void tick(MinecraftServer server) {
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (teamOf(p) != null) {
				continue;
			}
			if (TrialsGuard.state(p) != TrialsGuard.NONE) {
				TrialsGuard.state(p, TrialsGuard.NONE);
			}
			if (p.level().dimension() == TrialsPlan.TRIALS) {
				if (!p.isCreative() && !p.isSpectator() && p.isAlive()) {
					home(p, null); // a save from before a crash: nobody's prisoner, so free
				}
			} else if (p.level().dimension() == SpaceDimensions.MARS && p.tickCount % 10 == 0) {
				watch(p);
			}
		}
		for (TrialTeam t : List.copyOf(TrialsData.get(server).teams())) {
			try {
				tickTeam(server, t);
			} catch (RuntimeException e) {
				ProjectHeroMod.LOGGER.error("[trials] team {} failed in {}", t.id, t.phase, e);
				abort(server, t);
			}
		}
	}

	private static void tickTeam(MinecraftServer server, TrialTeam t) {
		ServerLevel level = TrialsWorld.level(server);
		if (level == null) {
			// the dimension is gone (a datapack problem): nobody stays locked up in a place that doesn't exist
			t.online(server).forEach(p -> leave(p, "projecthero.trials.free.lost"));
			return;
		}
		for (ServerPlayer p : t.online(server)) {
			if ((p.isCreative() || p.isSpectator()) && p.level().dimension() != TrialsPlan.TRIALS && t.abduction == null) {
				leave(p, null); // an operator walked out in creative: they're free
			}
		}
		List<ServerPlayer> online = t.online(server);
		if (online.isEmpty()) {
			if (t.phase != Phase.PRISON) {
				abort(server, t);
			}
			return;
		}
		t.phaseTicks++;
		tickLate(server, t);
		if (t.abduction != null) {
			t.abduction.tick(server);
		} else {
			if (t.phaseTicks % 40 == 1) {
				TrialsWorld.keepLoaded(level, t.slot, new Vec3(0, 0, 20), 12);
				TrialsStaff.check(level, t);
			}
			switch (t.phase) {
				case ABDUCTION -> t.phase(Phase.PRISON);
				case PRISON -> tickPrison(t, online);
				case LIFT -> tickLift(level, t, online);
				case FIGHT -> {
					if (t.run == null) {
						abort(server, t);
					} else {
						t.run.tick();
						if (t.run.over() != null) {
							over(level, t, t.run.over());
						}
					}
				}
				case AFTER -> tickAfter(level, t);
			}
		}
		for (ServerPlayer p : t.online(server)) {
			refresh(p, t);
			if (!late(t, p.getUUID()) && t.abduction == null && p.isAlive() && !p.isCreative() && !p.isSpectator()) {
				contain(p, t);
			}
			if (TrialsGuard.collared(p)) {
				TrialsGuard.collar(p);
			}
			if (teamOf(p) == t && p.tickCount % 10 == 0) {
				TrialsNet.send(p, hud(p, t));
			}
		}
		if (server.getTickCount() % 4 == 0) {
			TrialsBars.update(t, t.online(server).stream().filter(p -> t.abduction == null && !late(t, p.getUUID()) && p.level().dimension() == TrialsPlan.TRIALS).toList(),
					matchTitle(t.match), crowd(t));
		}
	}

	private static void tickLate(MinecraftServer server, TrialTeam t) {
		Map<UUID, Integer> late = LATE.get(t.id);
		if (late == null) {
			return;
		}
		int black = Abduction.Stage.PULSE.length, wake = black + 50, done = wake + Abduction.Stage.WAKE.length;
		for (UUID id : List.copyOf(late.keySet())) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			Member m = t.members.get(id);
			if (p == null || m == null) {
				late.remove(id);
				continue;
			}
			int n = late.merge(id, 1, Integer::sum);
			if (n == black) {
				move(p, t.slot, TrialsPlan.cell(m.cell), TrialsPlan.cellYaw(m.cell));
				Abduction.restoreBody(p);
				TrialsNet.send(p, new TrialsNet.Scene(Abduction.Stage.LOAD.ordinal(), 0, t.slot, List.of(id), 0, 1));
			} else if (n == wake) {
				TrialsNet.send(p, new TrialsNet.Scene(Abduction.Stage.WAKE.ordinal(), 0, t.slot, List.of(id), 0, 1));
			} else if (n >= done) {
				late.remove(id);
				TrialsNet.send(p, new TrialsNet.Scene(-1, 0, t.slot, List.of(), 0, 0));
				place(p, t);
				greet(p, t);
			}
		}
		if (late.isEmpty()) {
			LATE.remove(t.id);
		}
	}

	private static boolean onLift(ServerPlayer p) {
		Vec3 l = TrialsPlan.local(p.position());
		return p.level().dimension() == TrialsPlan.TRIALS && Math.hypot(l.x - 0.5, l.z - TrialsPlan.LIFT_Z - 0.5) < TrialsPlan.LIFT_R
				&& l.y < TrialsPlan.PRISON + 2;
	}

	private static void tickPrison(TrialTeam t, List<ServerPlayer> online) {
		for (ServerPlayer p : online) {
			if (t.members.get(p.getUUID()).leaving && !late(t, p.getUUID())) {
				leave(p, t.champion ? "projecthero.trials.free.left" : "projecthero.trials.free.surrender");
				return;
			}
		}
		// late arrivals still lying in their cell are waited for; spectators and the dead are not
		List<ServerPlayer> riders = online.stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
		long there = riders.stream().filter(Trials::onLift).count();
		if (there < riders.size() || riders.isEmpty()) {
			t.countdown = 0;
			t.waiting = there * 2 < riders.size() || there == 0 || online.stream().anyMatch(p -> late(t, p.getUUID())) ? 0 : t.waiting + 1;
			if (t.waiting == 40 || t.waiting == FETCH - 200) {
				int left = (FETCH - t.waiting) / 20;
				riders.forEach(p -> p.displayClientMessage(Component.translatable("projecthero.trials.fetch", left).withStyle(ChatFormatting.GOLD), true));
			}
			if (t.waiting >= FETCH) {
				for (ServerPlayer p : riders) {
					if (!onLift(p)) {
						move(p, t.slot, new Vec3(0.5, TrialsPlan.PRISON, TrialsPlan.LIFT_Z + 0.5), 180);
					}
				}
				startLift(t, riders);
			}
			return;
		}
		t.waiting = 0;
		if (t.countdown++ % 20 == 0) {
			riders.forEach(p -> p.playNotifySound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.AMBIENT, 1f, 0.6f));
		}
		if (t.countdown >= COUNTDOWN) {
			startLift(t, riders);
		}
	}

	/** {@code /marstrials start}: everybody onto the lift, up they go. */
	static void startNow(MinecraftServer server, TrialTeam t) {
		List<ServerPlayer> riders = t.online(server).stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
		for (ServerPlayer p : riders) {
			move(p, t.slot, new Vec3(0.5, TrialsPlan.PRISON, TrialsPlan.LIFT_Z + 0.5), 180);
		}
		if (!riders.isEmpty()) {
			startLift(t, riders);
		}
	}

	static void startLift(TrialTeam t, List<ServerPlayer> riders) {
		t.countdown = 0;
		t.waiting = 0;
		t.skipVotes.clear();
		t.members.values().forEach(m -> {
			m.inMatch = false;
			m.fallen = false;
		});
		t.phase(Phase.LIFT);
		for (ServerPlayer p : riders) {
			t.members.get(p.getUUID()).inMatch = true;
			p.closeContainer();
			p.playNotifySound(SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.2f, 0.5f);
			p.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.2f, 0.5f);
			TrialsNet.send(p, hud(p, t));
		}
	}

	private static void tickLift(ServerLevel level, TrialTeam t, List<ServerPlayer> online) {
		for (ServerPlayer p : online) {
			p.fallDistance = 0;
			if (t.phaseTicks % 14 == 0) {
				p.playNotifySound(SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.9f, 0.5f);
			}
			if (t.phaseTicks == LIFT_TICKS - 70) {
				p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.AMBIENT, 12f, 0.8f);
			}
			if (t.phaseTicks > 90 && t.phaseTicks % 24 == 0) {
				p.playNotifySound(SoundEvents.RAVAGER_ROAR, SoundSource.AMBIENT, 0.1f + t.phaseTicks / 700f, 0.5f);
			}
		}
		if (t.phaseTicks < LIFT_TICKS) {
			return;
		}
		ArenaRun.hatch(level, t.slot, true);
		TrialMatch match = TrialMatches.create(t.match);
		List<ServerPlayer> fighters = online.stream().filter(p -> t.members.get(p.getUUID()).inMatch && !t.members.get(p.getUUID()).fallen).toList();
		if (match == null || fighters.isEmpty()) {
			fighters.forEach(p -> p.sendSystemMessage(Component.literal("Match " + t.match + " isn't built yet.").withStyle(ChatFormatting.RED)));
			abort(level.getServer(), t);
			return;
		}
		t.run = new ArenaRun(level, t, match, fighters.size());
		t.phase(Phase.FIGHT);
		for (ServerPlayer p : fighters) {
			refresh(p, t);
			TrialsGuard.toBase(p); // everybody starts a match as themselves
			TrialsFit.ready(p, t.members.get(p.getUUID()));
			Vec3 l = TrialsPlan.local(p.position());
			if (Math.abs(l.y - TrialsPlan.FLOOR) > 0.6) {
				move(p, t.slot, new Vec3(l.x, TrialsPlan.FLOOR, l.z), 180);
			}
		}
	}

	private static void over(ServerLevel level, TrialTeam t, boolean won) {
		t.phase(Phase.AFTER);
		t.wonLast = won;
		List<ServerPlayer> online = t.online(level.getServer());
		if (won) {
			t.losses = 0;
			int pay = 10 + t.match * 3;
			for (Member m : t.members.values()) {
				if (m.inMatch) {
					m.marks += pay;
					m.wins++;
				}
			}
			t.crowd = Math.min(100, t.crowd + t.run.bonus());
			t.run.roar();
			boolean last = t.match >= TrialMatches.COUNT;
			t.run.announce(Component.translatable(last ? "projecthero.trials.champion" : "projecthero.trials.won").withStyle(ChatFormatting.GOLD),
					last ? Component.translatable("projecthero.trials.champion.sub") : Component.translatable("projecthero.trials.won.sub", pay));
			online.forEach(p -> p.playNotifySound(last ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 0.8f));
		} else {
			t.losses++;
			t.run.announce(Component.translatable("projecthero.trials.lost").withStyle(ChatFormatting.DARK_RED),
					Component.translatable("projecthero.trials.lost.sub", Math.min(50, t.losses * 10)));
			online.forEach(p -> p.playNotifySound(SoundEvents.RAVAGER_ROAR, SoundSource.AMBIENT, 0.6f, 0.5f));
		}
		t.run.finish(won);
		changed(level.getServer());
	}

	private static void tickAfter(ServerLevel level, TrialTeam t) {
		boolean title = t.wonLast && t.match >= TrialMatches.COUNT;
		int length = title ? WIN_TICKS : AFTER_TICKS;
		if (t.run != null && t.wonLast && t.phaseTicks % 8 == 0) {
			t.run.celebrate();
		}
		if (t.phaseTicks == length - 24) {
			t.online(level.getServer()).forEach(p -> TrialsNet.send(p, new TrialsNet.Fade(20, 24, 30)));
		}
		if (t.phaseTicks < length) {
			return;
		}
		if (title) {
			// whoever fought at least half the way is free too, the next time they're here
			t.members.values().forEach(m -> m.wonAway = m.inMatch || m.wins >= TrialMatches.COUNT / 2);
			changed(level.getServer());
		} else if (t.wonLast) {
			t.match++;
			changed(level.getServer());
		}
		backToPrison(level, t); // frees the winners on the way
		if (t.wonLast && !title) {
			t.online(level.getServer()).forEach(p -> greet(p, t));
		}
	}

	/** Ends whatever runs and puts everybody back in their cells, with everything they dropped. */
	private static void backToPrison(ServerLevel level, TrialTeam t) {
		if (t.run != null) {
			t.run.close();
			t.run = null;
		}
		ArenaRun.hatch(level, t.slot, false);
		TrialsWorld.reset(level, t.slot);
		collect(level, t);
		t.members.values().forEach(m -> {
			m.inMatch = false;
			m.fallen = false;
		});
		t.phase(Phase.PRISON);
		for (ServerPlayer p : t.online(level.getServer())) {
			SquadKnockdown.clear(p);
			TrialsFit.strip(p);
			TrialsGuard.toBase(p); // a Saiyan powers down, a Stand goes away, between every match
			Abduction.restoreBody(p);
			place(p, t);
			if (teamOf(p) == t) {
				TrialsNet.send(p, hud(p, t));
			}
		}
	}

	/** Something went wrong, or nobody is left: no loss, back to the cells. */
	static void abort(MinecraftServer server, TrialTeam t) {
		if (t.abduction != null) {
			t.abduction.leaveCaptors();
			t.abduction = null;
			t.online(server).forEach(p -> TrialsNet.send(p, new TrialsNet.Scene(-1, 0, t.slot, List.of(), 0, 0)));
		}
		ServerLevel level = TrialsWorld.level(server);
		if (level != null) {
			backToPrison(level, t);
		}
		t.phase(Phase.PRISON);
	}

	/** Items and tridents lying about in the arena go back to whoever threw them (or the first member here). */
	private static void collect(ServerLevel level, TrialTeam t) {
		List<ServerPlayer> online = t.online(level.getServer());
		if (online.isEmpty()) {
			return;
		}
		for (Entity e : level.getEntities((Entity) null, box(t.slot), e -> e instanceof ItemEntity || e instanceof ThrownTrident)) {
			if (e instanceof ItemEntity && TrialsPlan.inPrison(TrialsPlan.local(e.position()))) {
				continue;
			}
			Entity owner = e instanceof ItemEntity i ? i.getOwner() : ((AbstractArrow) e).getOwner();
			ServerPlayer to = owner instanceof ServerPlayer o && online.contains(o) ? o : online.get(0);
			if (e instanceof ItemEntity i) {
				give(to, i.getItem().copy());
			} else if (((AbstractArrow) e).pickup == AbstractArrow.Pickup.ALLOWED) {
				give(to, ((ThrownTrident) e).getWeaponItem().copy());
			}
			e.discard();
		}
	}

	private static AABB box(int slot) {
		double x = TrialsPlan.originX(slot);
		return new AABB(x - 180, 0, -180, x + 180, 256, 180);
	}

	static void give(ServerPlayer p, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		p.getInventory().add(stack);
		if (!stack.isEmpty()) {
			ItemEntity drop = new ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(), stack);
			drop.setUnlimitedLifetime();
			drop.setTarget(p.getUUID());
			p.level().addFreshEntity(drop);
		}
	}

	// ---------------------------------------------------------------- death

	/** {@code TrialsDeathMixin}, for every death of a player: true when the Trials take it over. */
	public static boolean beaten(ServerPlayer p, DamageSource source) {
		TrialTeam t = teamOf(p);
		if (t == null) {
			return false;
		}
		Member m = t.members.get(p.getUUID());
		SquadKnockdown.clear(p);
		p.removeAllEffects();
		Abduction.restoreBody(p);
		if (t.phase == Phase.ABDUCTION) {
			if (t.abduction != null && !t.abduction.outCold()) {
				p.setHealth(1f);
				TrialsGuard.net(p, 600); // beaten down: pinned until the pulse
			}
			return true;
		}
		if (t.phase == Phase.FIGHT && m.inMatch && !m.fallen) {
			m.fallen = true;
			for (ServerPlayer o : t.online(p.server)) {
				o.sendSystemMessage(Component.translatable("projecthero.trials.fell", p.getGameProfile().getName()).withStyle(ChatFormatting.RED));
			}
			TrialsFit.strip(p);
			TrialsNet.send(p, new TrialsNet.Fade(0, 6, 16));
		}
		refresh(p, t);
		// moved once the hit that did it has been dealt with (and the tick checks it anyway)
		later(p.server, () -> {
			if (teamOf(p) == t && !p.hasDisconnected()) {
				place(p, t);
			}
		});
		return true;
	}

	/** On the server thread, but not in the middle of what it is doing now ({@code execute} would run it at once). */
	static void later(MinecraftServer server, Runnable r) {
		server.tell(new TickTask(server.getTickCount(), r));
	}

	// ---------------------------------------------------------------- getting out

	private static void win(ServerPlayer p, TrialTeam t) {
		com.projecthero.mod.viltrumite.ViltrumClears.safeRecord(p, com.projecthero.mod.viltrumite.ViltrumClears.Planet.MARS); // v0.18.7: the Viltrumite invasion trigger
		boolean first = !MarsFreedom.isFree(p);
		p.setAttached(MarsFreedom.WINS, MarsFreedom.wins(p) + 1);
		List<ItemStack> prize = TrialRewards.roll(p, first, t.champion);
		leave(p, first ? "projecthero.trials.free.champion" : "projecthero.trials.free.again");
		prize.forEach(s -> give(p, s));
		TrialsMilestones.won(p, t.champion);
		if (first) {
			p.server.getPlayerList().broadcastSystemMessage(Component.translatable("projecthero.trials.broadcast", p.getDisplayName()).withStyle(ChatFormatting.GOLD), false);
		}
	}

	/**
	 * v0.18.3 (user: "make it so that i can tp in battle or trials"): a power carried them out (the Saiyan's Instant Transmission). It counts as
	 * leaving: "left" for a champion, a surrender otherwise, at once even mid-match; the rest of the team carries on. False if they weren't in it.
	 */
	public static boolean leaveByPower(ServerPlayer p) {
		TrialTeam t = teamOf(p);
		if (t == null) {
			return false;
		}
		leave(p, t.champion ? "projecthero.trials.free.left" : "projecthero.trials.free.surrender");
		return true;
	}

	/** Out of the team and back to the world. Nothing of theirs stays behind. */
	public static void leave(ServerPlayer p, @Nullable String message) {
		TrialTeam t = teamOf(p);
		if (t == null) {
			return;
		}
		Member m = t.members.remove(p.getUUID());
		ServerLevel trials = TrialsWorld.level(p.server);
		List<ItemStack> theirs = new ArrayList<>();
		if (trials != null) {
			for (ItemEntity e : trials.getEntitiesOfClass(ItemEntity.class, box(t.slot), e -> e.getOwner() == p || t.members.isEmpty())) {
				theirs.add(e.getItem().copy());
				e.discard();
			}
		}
		Map<UUID, Integer> late = LATE.get(t.id);
		if (late != null) {
			late.remove(p.getUUID());
		}
		TrialsFit.strip(p);
		TrialsGuard.toBase(p);
		SquadKnockdown.clear(p);
		TrialsNet.send(p, new TrialsNet.Scene(-1, 0, t.slot, List.of(), 0, 0));
		TrialsNet.send(p, TrialsNet.Hud.none());
		TrialsBars.drop(t, p);
		if (t.members.isEmpty()) {
			TrialsBars.remove(t);
			if (t.abduction != null) {
				t.abduction.leaveCaptors();
			}
			if (t.run != null) {
				t.run.close();
				t.run = null;
			}
			if (trials != null) {
				ArenaRun.hatch(trials, t.slot, false);
				TrialsWorld.reset(trials, t.slot);
				TrialsStaff.dismiss(t.slot);
			}
			LATE.remove(t.id);
			TrialsData.get(p.server).remove(t);
		}
		changed(p.server);
		TrialsGuard.state(p, TrialsGuard.NONE);
		home(p, m);
		theirs.forEach(s -> give(p, s));
		if (message != null) {
			p.sendSystemMessage(Component.translatable(message).withStyle(ChatFormatting.GOLD));
		}
	}

	/** The surface over where they were taken (the free: the very spot), or the world's spawn when that place is gone. */
	private static void home(ServerPlayer p, @Nullable Member m) {
		if (p.level().dimension() != TrialsPlan.TRIALS) {
			return; // never got as far as the prison, or walked out in creative
		}
		ResourceLocation id = m == null ? null : ResourceLocation.tryParse(m.dim);
		ServerLevel to = id == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
		Vec3 at;
		if (to == null || to.dimension() == TrialsPlan.TRIALS) {
			to = p.server.overworld();
			at = Vec3.atBottomCenterOf(to.getSharedSpawnPos());
		} else {
			at = new Vec3(m.x, m.y, m.z);
		}
		TrialsNet.send(p, new TrialsNet.Fade(0, 24, 30));
		BlockPos b = BlockPos.containing(at);
		to.getChunk(b);
		boolean mars = to.dimension() == SpaceDimensions.MARS;
		if (mars && !MarsFreedom.isFree(p) || !to.noCollision(p.getDimensions(Pose.STANDING).makeBoundingBox(at))) {
			at = new Vec3(b.getX() + 0.5, to.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX(), b.getZ()) + 0.1, b.getZ() + 0.5);
		}
		if (mars) {
			AIR_UNTIL.put(p.getUUID(), p.server.overworld().getGameTime() + AIR_TICKS);
		}
		send(p, to, at, p.getYRot());
	}

	/** {@code SpaceOxygen}: the air they were sent off with. Nobody suffocates while the Martians have them. */
	static boolean hasAir(ServerPlayer p) {
		if (TrialsGuard.state(p) != TrialsGuard.NONE) {
			return true;
		}
		Long until = AIR_UNTIL.get(p.getUUID());
		return until != null && until > p.server.overworld().getGameTime();
	}

	/** Five seconds to find their feet (a friend's Hulk may come out right beside them). */
	static boolean justFreed(ServerPlayer p) {
		Long until = AIR_UNTIL.get(p.getUUID());
		return until != null && until - AIR_TICKS + 100 > p.server.overworld().getGameTime();
	}

	// ---------------------------------------------------------------- what players do

	static void greet(ServerPlayer p, TrialTeam t) {
		p.sendSystemMessage(Component.translatable("projecthero.trials.greet", t.match, matchTitle(t.match)).withStyle(ChatFormatting.GOLD));
		p.sendSystemMessage(Component.translatable(t.champion ? "projecthero.trials.greet.champion" : "projecthero.trials.greet.how").withStyle(ChatFormatting.GRAY));
	}

	static Component matchTitle(int n) {
		TrialMatch m = TrialMatches.create(n);
		return m == null ? Component.literal("?") : m.title();
	}

	static boolean canSkip(TrialTeam t) {
		TrialMatch m = t.phase == Phase.PRISON && t.crowd >= 100 && t.match < TrialMatches.COUNT ? TrialMatches.create(t.match) : null;
		return m != null && m.skippable();
	}

	static void act(ServerPlayer p, TrialsNet.Action action, int arg) {
		TrialTeam t = teamOf(p);
		if (t == null) {
			return;
		}
		Member m = t.members.get(p.getUUID());
		switch (action) {
			case READY -> {
				if (t.abduction != null && t.abduction.moved()) {
					t.abduction.ready.add(p.getUUID());
				}
			}
			case SKIP_SCENE -> {
				if (t.abduction != null && t.abduction.stage == Abduction.Stage.DRAG && t.abduction.skips.add(p.getUUID())) {
					List<ServerPlayer> online = t.online(p.server);
					online.forEach(o -> t.abduction.syncTo(o, online));
				}
			}
			case BUY -> {
				if (t.phase == Phase.PRISON) {
					TrialsShop.buy(p, t, m, arg);
				}
			}
			case SURRENDER -> surrender(p, t, m);
			case KEEP_FIGHTING -> {
				m.leaving = false;
				TrialsData.get(p.server).setDirty();
			}
			case SKIP_MATCH -> skipVote(p, t);
		}
	}

	private static void skipVote(ServerPlayer p, TrialTeam t) {
		if (!canSkip(t)) {
			return;
		}
		List<ServerPlayer> online = t.online(p.server);
		t.skipVotes.add(p.getUUID());
		t.skipVotes.removeIf(id -> online.stream().noneMatch(o -> o.getUUID().equals(id)));
		if (t.skipVotes.size() >= online.size()) {
			t.skipVotes.clear();
			t.crowd = 0;
			t.match++;
			t.losses = 0;
			changed(p.server);
			online.forEach(o -> {
				o.sendSystemMessage(Component.translatable("projecthero.trials.skipped").withStyle(ChatFormatting.GOLD));
				o.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.AMBIENT, 4f, 1f);
				greet(o, t);
			});
		} else {
			online.forEach(o -> o.sendSystemMessage(Component.translatable("projecthero.trials.skip_vote", p.getGameProfile().getName(), t.skipVotes.size(),
					online.size()).withStyle(ChatFormatting.YELLOW)));
		}
		TrialsShop.open(p, t, false);
	}

	static void surrender(ServerPlayer p, TrialTeam t, Member m) {
		if (t.phase == Phase.PRISON && !late(t, p.getUUID())) {
			leave(p, t.champion ? "projecthero.trials.free.left" : "projecthero.trials.free.surrender");
		} else {
			m.leaving = true; // it counts when the match (or the kidnapping) is over
			TrialsData.get(p.server).setDirty();
			p.sendSystemMessage(Component.translatable("projecthero.trials.leaving").withStyle(ChatFormatting.YELLOW));
		}
	}

	private static float crowd(TrialTeam t) {
		return Math.min(100, t.crowd + (t.phase == Phase.FIGHT && t.run != null ? t.run.bonus() : 0));
	}

	private static TrialsNet.Hud hud(ServerPlayer p, TrialTeam t) {
		Member m = t.members.get(p.getUUID());
		ArenaRun run = t.run;
		List<ServerPlayer> online = t.online(p.server);
		return new TrialsNet.Hud(t.phase.ordinal(), t.phaseTicks, t.slot, crowd(t), m == null ? 0 : m.marks,
				online.size(), (int) online.stream().filter(Trials::onLift).count(), t.countdown, m != null && m.fallen,
				run == null ? 0 : run.stormTarget(), run == null ? 0 : run.lavaHeight(), run != null && run.collapsed(), run == null ? 0.15f : run.excitement());
	}

	static void syncAll(MinecraftServer server, TrialTeam t) {
		t.online(server).forEach(p -> TrialsNet.send(p, hud(p, t)));
	}

	// ---------------------------------------------------------------- coming and going

	static void joined(ServerPlayer p) {
		TrialTeam t = teamOf(p);
		if (t == null) {
			return;
		}
		t.members.get(p.getUUID()).name = p.getGameProfile().getName();
		refresh(p, t);
		later(p.server, () -> { // the login has to finish first
			if (teamOf(p) != t || p.hasDisconnected()) {
				return;
			}
			place(p, t);
			if (teamOf(p) == t) {
				TrialsNet.send(p, hud(p, t));
				if (t.abduction != null) {
					t.abduction.syncTo(p, t.online(p.server));
				}
			}
		});
	}

	static void left(ServerPlayer p) {
		GRACE_USED.remove(p.getUUID());
		TrialTeam t = teamOf(p);
		if (t == null) {
			return;
		}
		if (t.phase == Phase.FIGHT || t.phase == Phase.LIFT) {
			t.members.get(p.getUUID()).fallen = true; // the others fight on; back on the balcony if they return in time
		}
		TrialsFit.strip(p);
		TrialsBars.drop(t, p);
	}

	// ---------------------------------------------------------------- the API

	static final class Backend implements MarsTrials.Backend {
		@Override
		public boolean captive(Player player) {
			return TrialsGuard.state(player) != TrialsGuard.NONE;
		}

		@Override
		public TrialArena arenaOf(Entity entity) {
			if (!(entity.level() instanceof ServerLevel level) || level.dimension() != TrialsPlan.TRIALS) {
				return null;
			}
			TrialTeam t = teamInSlot(level.getServer(), TrialsPlan.slotOf(entity.getX()));
			return t == null ? null : t.run;
		}

		@Override
		public boolean enterAsChampion(ServerPlayer player) {
			return Trials.enterAsChampion(player);
		}
	}
}
