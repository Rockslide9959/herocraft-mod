package com.projecthero.mod.ironman.ability.era1;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.projecthero.mod.ironman.ability.EraOneMk34Access;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era III: a straight dash along the look (flat while standing), stopped by walls -- the X moves of the Wraith, Leviathan and
 * Legion Command. Each tick hands the suit's own {@link Step} the stretch covered. One a player; ids only.
 */
final class EraThreeDash {
	/** One tick of the dash: the stretch from {@code a} to {@code b} (feet), {@code hit} = entity ids already touched. */
	interface Step {
		void tick(ServerPlayer p, Vec3 a, Vec3 b, Vec3 dir, Set<Integer> hit);
	}

	private static final class D {
		String suit;
		Vec3 from;
		Vec3 dir;
		double len;
		double speed;
		int tick;
		int pose;
		Step step;
		Consumer<ServerPlayer> end;
		final Set<Integer> hit = new HashSet<>();
	}

	private static final Map<UUID, D> RUNNING = new HashMap<>();

	private EraThreeDash() {
	}

	static void start(ServerPlayer p, String suit, double blocks, double speed, int pose, Step step, Consumer<ServerPlayer> end) {
		D d = new D();
		d.suit = suit;
		d.dir = p.onGround() && p.getLookAngle().y < 0.35 ? EraOneMk1Moves.flatLook(p) : p.getLookAngle().normalize();
		d.from = p.position();
		double wall = Math.min(EraOneMk34Access.wallDistance(p, d.from.add(0, 0.6, 0), d.dir, blocks + 0.6),
				EraOneMk34Access.wallDistance(p, d.from.add(0, 1.4, 0), d.dir, blocks + 0.6));
		d.len = Math.max(0.0, Math.min(blocks, wall - 0.6));
		d.speed = speed;
		d.pose = pose;
		d.step = step;
		d.end = end;
		RUNNING.put(p.getUUID(), d);
		tick(p, d);
	}

	static boolean running(ServerPlayer p) {
		return RUNNING.containsKey(p.getUUID());
	}

	/** False when it is over. */
	private static boolean tick(ServerPlayer p, D d) {
		if (!p.isAlive() || !EraThreeCommon.wearing(p, d.suit)) {
			RUNNING.remove(p.getUUID());
			return false;
		}
		double a = Math.min(d.len, d.tick * d.speed);
		double b = Math.min(d.len, ++d.tick * d.speed);
		EraOneMk34Access.launch(p, d.dir.scale(d.speed));
		p.resetFallDistance();
		if (d.pose != 0) {
			EraOneMk34Access.pose(p, d.pose, 4);
		}
		d.step.tick(p, d.from.add(d.dir.scale(a)), d.from.add(d.dir.scale(b)), d.dir, d.hit);
		if (b >= d.len) {
			RUNNING.remove(p.getUUID());
			EraOneMk34Access.launch(p, d.dir.scale(0.2));
			if (d.end != null) {
				d.end.accept(p);
			}
			return false;
		}
		return true;
	}

	static void serverTick(MinecraftServer server) {
		for (UUID id : Set.copyOf(RUNNING.keySet())) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null) {
				RUNNING.remove(id);
			} else {
				tick(p, RUNNING.get(id));
			}
		}
	}

	static void tickForTests(ServerPlayer p) {
		D d = RUNNING.get(p.getUUID());
		if (d != null) {
			tick(p, d);
		}
	}

	static void clear() {
		RUNNING.clear();
	}
}
