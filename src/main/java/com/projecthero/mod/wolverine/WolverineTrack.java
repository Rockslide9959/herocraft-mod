package com.projecthero.mod.wolverine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.network.WolverineTrackPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user: "make scent tracking shift+N"): lock on to one target -- the one he is looking at, else the nearest thing his last Sniff
 * picked up -- and follow its scent for 30 s, up to 100 blocks. The trail is a string of points on the ground: first the way from him to
 * the target, then wherever the target walks. Only his own client is told, so only he sees it.
 *
 * <p><b>Players:</b> the trail runs 3 s behind them (it shows where they went, never where they are), water washes it off, the target is
 * told somebody has their scent, and creative / spectator players leave none.
 */
public final class WolverineTrack {
	private static final double STEP = 1.5;
	private static final int MAX_POINTS = 160;
	private static final int SEND_EVERY = 10;

	private static final class Track {
		final UUID target;
		final boolean player;
		final long until;
		/** The trail so far, and (for players) the newest points still inside the 3 s lag. */
		final List<Vec3> points = new ArrayList<>();
		final List<Vec3> fresh = new ArrayList<>();
		final List<Long> freshAt = new ArrayList<>();
		Vec3 last;

		Track(LivingEntity target, long until) {
			this.target = target.getUUID();
			this.player = target instanceof Player;
			this.until = until;
			this.last = target.position();
		}
	}

	private record Sniffed(Set<UUID> ids, long until) {
	}

	private static final Map<UUID, Track> TRACKS = new HashMap<>();
	private static final Map<UUID, Sniffed> SNIFFED = new HashMap<>();
	private static final String GUARD = "scent_track";

	private WolverineTrack() {
	}

	public static void clearSessionState() {
		TRACKS.clear();
		SNIFFED.clear();
	}

	/** The last Sniff: what Scent Track falls back on when he isn't looking at anything. */
	static void remember(ServerPlayer player, List<LivingEntity> found) {
		Set<UUID> ids = new HashSet<>();
		for (LivingEntity e : found) {
			ids.add(e.getUUID());
		}
		SNIFFED.put(player.getUUID(), new Sniffed(ids, player.level().getGameTime() + WolverineConfig.SNIFF_TICKS));
	}

	private static boolean leavesScent(Player self, Entity e) {
		return e instanceof LivingEntity l && e != self && l.isAlive() && !(e instanceof ArmorStand) && !e.isSpectator()
				&& !(e instanceof Player p && p.isCreative());
	}

	/** What Shift+N would lock on to now, or null. Public for the tests. */
	public static LivingEntity pick(ServerPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		double reach = WolverineConfig.TRACK_AIM_BLOCKS;
		LivingEntity best = null;
		double bestOff = Double.MAX_VALUE;
		for (LivingEntity e : player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().expandTowards(look.scale(reach)).inflate(2.0),
				x -> leavesScent(player, x))) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			double along = to.dot(look);
			if (along < 0.0 || along > reach) {
				continue;
			}
			double off = to.subtract(look.scale(along)).length() - Math.max(e.getBbWidth(), e.getBbHeight()) * 0.5;
			if (off < 0.4 + along * 0.02 && off < bestOff && player.hasLineOfSight(e)) {
				best = e;
				bestOff = off;
			}
		}
		if (best != null) {
			return best;
		}
		Sniffed s = SNIFFED.get(player.getUUID());
		if (s == null || player.level().getGameTime() > s.until()) {
			return null;
		}
		double dist = Double.MAX_VALUE;
		for (UUID id : s.ids()) {
			Entity e = player.serverLevel().getEntity(id);
			if (e != null && leavesScent(player, e) && e.distanceToSqr(player) < dist) {
				dist = e.distanceToSqr(player);
				best = (LivingEntity) e;
			}
		}
		return best;
	}

	public static boolean start(ServerPlayer player) {
		if (!Wolverine.hasPower(player) || Wolverine.inChamber(player) || !Wolverine.abilityReady(player, GUARD)) {
			return false;
		}
		LivingEntity target = pick(player);
		if (target == null) {
			player.displayClientMessage(Component.translatable("message.projecthero.wolverine.track_none").withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		Wolverine.triggerCooldown(player, GUARD, WolverineConfig.TRACK_COOLDOWN);
		Track t = new Track(target, player.level().getGameTime() + WolverineConfig.TRACK_TICKS);
		Vec3 from = player.position();
		Vec3 gap = target.position().subtract(from);
		int n = Math.max(1, (int) Math.ceil(gap.length() / STEP));
		for (int i = 1; i <= n; i++) {
			t.points.add(ground(player.serverLevel(), from.add(gap.scale(i / (double) n))));
		}
		TRACKS.put(player.getUUID(), t);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), WolverineSounds.SNIFF, SoundSource.PLAYERS, 0.8f, 0.8f);
		player.displayClientMessage(Component.translatable("message.projecthero.wolverine.track", target.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
		if (target instanceof ServerPlayer tp && !com.projecthero.mod.squad.Squads.sparesFromHarm(player, tp)) {
			tp.displayClientMessage(Component.translatable("message.projecthero.wolverine.tracked").withStyle(ChatFormatting.RED), true);
		}
		send(player, t, target);
		return true;
	}

	public static boolean tracking(ServerPlayer player) {
		return TRACKS.containsKey(player.getUUID());
	}

	/** The trail as it stands (for the tests). */
	public static List<Vec3> trail(ServerPlayer player) {
		Track t = TRACKS.get(player.getUUID());
		return t == null ? List.of() : List.copyOf(t.points);
	}

	static void stop(ServerPlayer player) {
		if (TRACKS.remove(player.getUUID()) != null && player.connection != null) {
			ServerPlayNetworking.send(player, WolverineTrackPayload.NONE);
		}
	}

	static void tick(ServerPlayer player) {
		Track t = TRACKS.get(player.getUUID());
		if (t == null) {
			return;
		}
		long now = player.level().getGameTime();
		Entity target = player.serverLevel().getEntity(t.target);
		double max = WolverineConfig.TRACK_MAX_BLOCKS;
		if (now >= t.until || target == null || !leavesScent(player, target) || target.distanceToSqr(player) > max * max) {
			stop(player);
			player.displayClientMessage(Component.translatable("message.projecthero.wolverine.track_lost").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		Vec3 pos = target.position();
		if (pos.distanceToSqr(t.last) >= STEP * STEP) {
			t.last = pos;
			if (!t.player) {
				t.points.add(ground(player.serverLevel(), pos));
			} else if (!target.isInWaterOrRain()) {
				t.fresh.add(ground(player.serverLevel(), pos));
				t.freshAt.add(now);
			}
		}
		while (!t.fresh.isEmpty() && now - t.freshAt.get(0) >= WolverineConfig.TRACK_PLAYER_LAG_TICKS) {
			t.points.add(t.fresh.remove(0));
			t.freshAt.remove(0);
		}
		while (t.points.size() > MAX_POINTS) {
			t.points.remove(0);
		}
		if (now % SEND_EVERY == 0) {
			send(player, t, target);
		}
	}

	private static void send(ServerPlayer player, Track t, Entity target) {
		ServerPlayNetworking.send(player, new WolverineTrackPayload((int) Math.max(1, t.until - player.level().getGameTime()),
				target.getDisplayName().getString(), List.copyOf(t.points)));
	}

	/** The floor under (or just above) a point, so the trail lies on the ground instead of cutting through hills; in the open air it stays put. */
	private static Vec3 ground(ServerLevel level, Vec3 p) {
		BlockPos.MutableBlockPos at = BlockPos.containing(p.x, p.y + 0.5, p.z).mutable();
		if (!level.isLoaded(at)) {
			return p;
		}
		for (int i = 0; i < 5 && !level.getBlockState(at).getCollisionShape(level, at).isEmpty(); i++) {
			at.move(0, 1, 0);
		}
		for (int i = 0; i < 6; i++) {
			var shape = level.getBlockState(at).getCollisionShape(level, at);
			if (!shape.isEmpty()) {
				return new Vec3(p.x, at.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), p.z);
			}
			at.move(0, -1, 0);
		}
		return p;
	}
}
