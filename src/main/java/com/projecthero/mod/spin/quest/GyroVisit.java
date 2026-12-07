package com.projecthero.mod.spin.quest;

import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.spin.quest.entity.GyroHorseEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2, quest 5: Gyro rides in, lends the practice ball and watches. He rides off when the lesson is over, when the player wanders
 * away or after five minutes (the ball and the count stay; the ticket calls him back). One visit per player. {@link #VISITS} holds
 * players and entities; {@code ServerStateReset} clears it through {@code SpinMod.clearSessionState}.
 */
public final class GyroVisit {
	private static final class Visit {
		final ServerPlayer player;
		final GyroHorseEntity horse;
		int age;
		int leaving;
		boolean arrived;

		Visit(ServerPlayer player, GyroHorseEntity horse) {
			this.player = player;
			this.horse = horse;
		}
	}

	private static final Map<UUID, Visit> VISITS = new ConcurrentHashMap<>();

	private GyroVisit() {
	}

	static void clearSessionState() {
		VISITS.clear();
	}

	static void stopAll() {
		List.copyOf(VISITS.keySet()).forEach(GyroVisit::end);
	}

	/** Gyro's horse while he is visiting {@code player} (null: he isn't). */
	public static GyroHorseEntity horse(ServerPlayer player) {
		Visit v = VISITS.get(player.getUUID());
		return v == null ? null : v.horse;
	}

	/** Open ground to ride over, near the player's own height, in front of him first. Null underground or on a cliff. */
	private static Vec3 openSpot(ServerPlayer p, double distance) {
		ServerLevel level = p.serverLevel();
		for (int i = 0; i < 12; i++) {
			double a = Math.toRadians(p.getYRot() + 90) + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 6;
			BlockPos at = BlockPos.containing(p.getX() + Math.cos(a) * distance, p.getY(), p.getZ() + Math.sin(a) * distance);
			if (!level.hasChunkAt(at)) {
				continue;
			}
			BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
			if (Math.abs(top.getY() - p.getY()) <= 6 && level.getFluidState(top.below()).isEmpty()) {
				return Vec3.atBottomCenterOf(top);
			}
		}
		return null;
	}

	/** He comes (or, already here, hands over another ball if it was lost). False: no open ground near the player. */
	static boolean call(ServerPlayer p) {
		Visit old = VISITS.get(p.getUUID());
		if (old != null && old.leaving == 0 && !old.horse.isRemoved() && old.horse.level() == p.level()) {
			if (old.arrived) {
				SpinQuest.lendBall(p);
			}
			return true;
		}
		end(p.getUUID());
		Vec3 at = openSpot(p, 22);
		at = at == null ? openSpot(p, 8) : at;
		if (at == null) {
			return false;
		}
		Vec3 d = p.position().subtract(at);
		GyroHorseEntity h = GyroHorseEntity.spawn(p.serverLevel(), at, (float) Math.toDegrees(Math.atan2(-d.x, d.z)));
		if (h == null) {
			return false;
		}
		VISITS.put(p.getUUID(), new Visit(p, h));
		p.level().playSound(null, at.x, at.y, at.z, SoundEvents.HORSE_GALLOP, SoundSource.NEUTRAL, 1f, 1f);
		return true;
	}

	/** Gone at once. */
	static void end(UUID id) {
		Visit v = VISITS.remove(id);
		if (v != null) {
			v.horse.vanish();
		}
	}

	/** He rides off. */
	static void leave(UUID id) {
		Visit v = VISITS.get(id);
		if (v != null && v.leaving == 0) {
			v.leaving = 80;
		}
	}

	static void tickAll() {
		for (Map.Entry<UUID, Visit> e : VISITS.entrySet()) {
			if (!tick(e.getValue())) {
				end(e.getKey());
			}
		}
	}

	private static boolean tick(Visit v) {
		ServerPlayer p = v.player;
		GyroHorseEntity h = v.horse;
		if (h.isRemoved() || p.isRemoved() || p.hasDisconnected() || !p.isAlive() || p.level() != h.level()) {
			return false;
		}
		v.age++;
		double d = h.position().subtract(p.position()).horizontalDistance();
		if (v.leaving > 0) {
			Vec3 away = h.position().subtract(p.position()).multiply(1, 0, 1);
			away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
			h.drive(h.position().add(away.scale(20)), 0.45);
			return --v.leaving > 0;
		}
		if (!v.arrived) {
			h.drive(p.position(), 0.45);
			if (d > 5 && v.age < QuestConfig.VISIT_RIDE_IN) {
				return true;
			}
			if (d > 12) { // something was in the way
				Vec3 near = openSpot(p, 5);
				if (near == null) {
					return false;
				}
				h.teleportTo(near.x, near.y, near.z);
			}
			v.arrived = true;
			h.drive(null, 0);
			h.standIfPossible();
			SpinQuest.say(p, "lesson");
			SpinQuest.lendBall(p);
			return true;
		}
		h.drive(null, 0);
		if (d > QuestConfig.VISIT_LEAVE_DISTANCE || v.age > QuestConfig.VISIT_STAY || SpinQuest.stage(p) != QuestConfig.RECTANGLE) {
			v.leaving = 80;
		}
		return true;
	}
}
