package com.projecthero.mod.cinematic;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: the shared cinematic camera system, server half. {@link #play} takes a player's camera for a {@link CinematicScript}:
 * their client shows the letterbox, hides the HUD, locks their keys and flies the camera ({@code CinematicClient}); here they are
 * <b>held</b> on the script's body path, can't be hurt, and fly (no fall, no "flying is not enabled" kick). Players near by get the
 * same payload and see the scene's effects in the world without losing their own camera.
 *
 * <p>A scene ends by itself at its length ({@link Director#finish}), or early ({@link Director#abort}) on death, logging out, a
 * dimension change, {@link #stop} or the server stopping: the hold, the borrowed flight and the client's camera are all given back
 * every way out. The running scenes are static scratch state, cleared by {@code ServerStateReset} ({@link #clearStatics}).
 */
public final class Cinematics {
	/** Players this far away see the scene's effects. */
	public static final double WATCH_RANGE = 160.0;
	/** Drift past this from the body path and the server puts them back (the client keeps them on it itself). */
	private static final double DRIFT = 1.5;

	public enum Reason {
		DEATH, LOGOUT, DIMENSION, STOPPED, SERVER_STOP
	}

	/** The scene's server-side script. */
	public interface Director {
		/** Every tick while it plays, {@code t} from 0. */
		default void tick(ServerPlayer p, int t) {
		}

		/** It reached its end. */
		default void finish(ServerPlayer p) {
		}

		/** It ended early; {@code p} may be logging out or dead. */
		default void abort(ServerPlayer p, Reason why) {
		}
	}

	private static final class Running {
		final UUID player;
		final CinematicScript script;
		final ResourceKey<Level> level;
		final Vec3 anchor;
		final float yaw;
		final Vec3 focus;
		final float extra;
		final int[] ids;
		final Director director;
		final long start;
		final boolean mayfly, flying;
		final Set<UUID> told = new HashSet<>();
		/** v0.18.11: they want to skip it. */
		boolean skip;

		Running(ServerPlayer p, CinematicScript script, Vec3 anchor, float yaw, Vec3 focus, float extra, int[] ids, Director director) {
			this.player = p.getUUID();
			this.script = script;
			this.level = p.level().dimension();
			this.anchor = anchor;
			this.yaw = yaw;
			this.focus = focus;
			this.extra = extra;
			this.ids = ids;
			this.director = director;
			this.start = p.serverLevel().getGameTime();
			this.mayfly = p.getAbilities().mayfly;
			this.flying = p.getAbilities().flying;
		}

		int elapsed(ServerPlayer p) {
			return (int) (p.serverLevel().getGameTime() - start);
		}

		CinematicPayload payload(int owner, int elapsed) {
			return new CinematicPayload(script.id, owner, anchor.x, anchor.y, anchor.z, yaw, elapsed, focus.x, focus.y, focus.z, extra, ids);
		}
	}

	private static final Map<UUID, Running> RUNNING = new LinkedHashMap<>();

	private Cinematics() {
	}

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(CinematicPayload.TYPE, CinematicPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(CinematicSkipPayload.TYPE, CinematicSkipPayload.CODEC); // v0.18.11
		PayloadTypeRegistry.playS2C().register(CinematicSkipPayload.TYPE, CinematicSkipPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(CinematicSkipPayload.TYPE, (payload, context) -> skip(context.player()));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer p && playing(p)));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				end(p, Reason.DEATH, false);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> logout(handler.getPlayer()));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> end(player, Reason.DIMENSION, false));
		ServerTickEvents.END_SERVER_TICK.register(Cinematics::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (UUID id : new ArrayList<>(RUNNING.keySet())) {
				ServerPlayer p = server.getPlayerList().getPlayer(id);
				if (p != null) {
					end(p, Reason.SERVER_STOP, false);
				}
			}
			RUNNING.clear();
		});
	}

	/**
	 * Plays {@code script} for {@code p}, anchored at {@code anchor} (the ground under them) facing {@code yaw}. False if they are
	 * already in one, dead or a spectator.
	 */
	public static boolean play(ServerPlayer p, CinematicScript script, Vec3 anchor, float yaw, Vec3 focus, float extra, int[] ids, Director director) {
		if (playing(p) || !p.isAlive() || p.isSpectator()) {
			return false;
		}
		Running r = new Running(p, script, anchor, yaw, focus, extra, ids == null ? new int[0] : ids, director == null ? new Director() {
		} : director);
		RUNNING.put(p.getUUID(), r);
		if (!p.getAbilities().mayfly || !p.getAbilities().flying) {
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		}
		p.stopRiding();
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		p.resetFallDistance();
		tell(p, r);
		return true;
	}

	public static boolean playing(ServerPlayer p) {
		return RUNNING.containsKey(p.getUUID());
	}

	/** {@code p}'s scene id, or null. */
	public static String scene(ServerPlayer p) {
		Running r = RUNNING.get(p.getUUID());
		return r == null ? null : r.script.id;
	}

	/** Ticks into {@code p}'s scene, or -1. */
	public static int elapsed(ServerPlayer p) {
		Running r = RUNNING.get(p.getUUID());
		return r == null ? -1 : r.elapsed(p);
	}

	/**
	 * v0.18.11: {@code p} wants to skip a scene that allows it ({@link CinematicScript#skippable}). It ends for everybody who is in the same
	 * one once all of them want to, as if it had reached its end.
	 */
	public static void skip(ServerPlayer p) {
		Running mine = RUNNING.get(p.getUUID());
		if (mine == null || mine.skip || !mine.script.skippable()) {
			return;
		}
		mine.skip = true;
		int votes = 0;
		List<ServerPlayer> all = new ArrayList<>();
		for (Running r : RUNNING.values()) {
			ServerPlayer o = p.server.getPlayerList().getPlayer(r.player);
			if (o == null && r == mine) {
				o = p; // a test's mock player
			}
			if (o != null && r.script == mine.script && r.level == mine.level && r.focus.equals(mine.focus)) {
				all.add(o);
				votes += r.skip ? 1 : 0;
			}
		}
		for (ServerPlayer o : all) {
			if (ServerPlayNetworking.canSend(o, CinematicSkipPayload.TYPE)) {
				ServerPlayNetworking.send(o, new CinematicSkipPayload(votes, all.size()));
			}
			if (votes >= all.size()) {
				end(o, null, true);
			}
		}
	}

	/** Ends {@code p}'s scene early (the director's {@code abort} runs with {@link Reason#STOPPED}). */
	public static void stop(ServerPlayer p) {
		end(p, Reason.STOPPED, false);
	}

	/** {@code p} is logging out: the scene ends as {@link Reason#LOGOUT} (also how the tests log a mock player out). */
	public static void logout(ServerPlayer p) {
		end(p, Reason.LOGOUT, false);
	}

	public static int count() {
		return RUNNING.size();
	}

	/** Sends the scene to the owner and to everyone near who hasn't had it. */
	private static void tell(ServerPlayer owner, Running r) {
		int elapsed = r.elapsed(owner);
		for (ServerPlayer o : owner.serverLevel().players()) {
			if (r.told.contains(o.getUUID()) || o != owner && o.distanceToSqr(r.anchor) > WATCH_RANGE * WATCH_RANGE) {
				continue;
			}
			if (ServerPlayNetworking.canSend(o, CinematicPayload.TYPE)) {
				ServerPlayNetworking.send(o, r.payload(owner.getId(), elapsed));
			}
			r.told.add(o.getUUID());
		}
	}

	static void tick(MinecraftServer server) {
		if (RUNNING.isEmpty()) {
			return;
		}
		for (Running r : new ArrayList<>(RUNNING.values())) {
			ServerPlayer p = server.getPlayerList().getPlayer(r.player);
			if (p == null) {
				RUNNING.remove(r.player); // gone without the disconnect hook (a test's mock player): nothing to give back
				r.director.abort(null, Reason.LOGOUT);
				continue;
			}
			if (!p.isAlive()) {
				end(p, Reason.DEATH, false);
				continue;
			}
			if (p.level().dimension() != r.level) {
				end(p, Reason.DIMENSION, false);
				continue;
			}
			int t = r.elapsed(p);
			if (t >= r.script.length) {
				end(p, null, true);
				continue;
			}
			hold(p, r, t);
			if (t % 20 == 0) {
				tell(p, r);
			}
			r.director.tick(p, t);
		}
	}

	private static void hold(ServerPlayer p, Running r, int t) {
		Vec3 want = r.anchor.add(r.script.body(t, r.extra, r.yaw));
		if (p.position().distanceToSqr(want) > DRIFT * DRIFT) {
			p.connection.teleport(want.x, want.y, want.z, p.getYRot(), p.getXRot());
		}
		if (!p.getAbilities().flying || !p.getAbilities().mayfly) {
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		}
		p.resetFallDistance();
		p.setRemainingFireTicks(0);
	}

	/** Takes {@code p} out of their scene: the flight back as it was, the client told, then the director. */
	private static void end(ServerPlayer p, Reason why, boolean finished) {
		Running r = RUNNING.remove(p.getUUID());
		if (r == null) {
			return;
		}
		if (!p.getAbilities().instabuild && !p.isSpectator()) {
			p.getAbilities().mayfly = r.mayfly;
			p.getAbilities().flying = r.flying && r.mayfly;
			p.onUpdateAbilities();
		}
		p.resetFallDistance();
		CinematicPayload stop = CinematicPayload.stop(p.getId());
		if (p.server != null) {
			for (UUID id : r.told) {
				ServerPlayer o = p.server.getPlayerList().getPlayer(id);
				if (o != null && ServerPlayNetworking.canSend(o, CinematicPayload.TYPE)) {
					ServerPlayNetworking.send(o, stop);
				}
			}
		}
		if (finished) {
			r.director.finish(p);
		} else {
			r.director.abort(p, why);
		}
	}

	/** Who is in a scene right now (the tests). */
	public static List<UUID> players() {
		return new ArrayList<>(RUNNING.keySet());
	}

	public static void clearStatics() {
		RUNNING.clear();
	}
}
