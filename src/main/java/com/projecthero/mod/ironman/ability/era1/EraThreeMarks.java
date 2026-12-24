package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.squad.SquadManager;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.11 Era III: marked enemies (the Wraith's Ghost Net, the Starbound's Star Mark). A mark is an outline through walls on the owner's
 * screen -- and, for a squad mark, every squad mate's -- and more damage from the owner (and the squad). Ids only.
 */
public final class EraThreeMarks {
	private record Mark(long until, float factor, boolean squad) {
	}

	/** Owner -> marked entity -> mark. */
	private static final Map<UUID, Map<UUID, Mark>> MARKS = new HashMap<>();

	private EraThreeMarks() {
	}

	static void mark(ServerPlayer owner, List<LivingEntity> targets, int ticks, float factor, boolean squad) {
		Map<UUID, Mark> mine = MARKS.computeIfAbsent(owner.getUUID(), k -> new HashMap<>());
		long now = owner.level().getGameTime();
		mine.values().removeIf(m -> m.until <= now);
		for (LivingEntity e : targets) {
			mine.put(e.getUUID(), new Mark(now + ticks, factor, squad));
		}
		show(owner, targets, ticks, squad);
	}

	/** The outline alone. */
	static void show(ServerPlayer owner, List<? extends Entity> targets, int ticks, boolean squad) {
		for (ServerPlayer p : squad ? squadOf(owner) : List.of(owner)) {
			if (p.level() == owner.level()) {
				EraOneMk34Access.privateMark(p, targets, ticks);
			}
		}
	}

	/** The owner and their online squad mates. */
	static List<ServerPlayer> squadOf(ServerPlayer owner) {
		List<ServerPlayer> out = new ArrayList<>();
		out.add(owner);
		MinecraftServer server = owner.getServer();
		if (server != null) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (p != owner && SquadManager.get(server).sameSquad(owner.getUUID(), p.getUUID())) {
					out.add(p);
				}
			}
		}
		return out;
	}

	/** {@code IronManDamage}: how much more {@code target} takes from {@code attacker} (1 = not marked for them). */
	public static float factor(ServerPlayer attacker, LivingEntity target) {
		if (MARKS.isEmpty()) {
			return 1f;
		}
		float best = 1f;
		long now = attacker.level().getGameTime();
		for (Map.Entry<UUID, Map<UUID, Mark>> e : MARKS.entrySet()) {
			Mark m = e.getValue().get(target.getUUID());
			if (m != null && m.until > now && m.factor > best && (e.getKey().equals(attacker.getUUID())
					|| m.squad && attacker.getServer() != null && SquadManager.get(attacker.getServer()).sameSquad(e.getKey(), attacker.getUUID()))) {
				best = m.factor;
			}
		}
		return best;
	}

	/** The owner's live marks, in their level. */
	public static List<LivingEntity> live(ServerPlayer owner) {
		List<LivingEntity> out = new ArrayList<>();
		Map<UUID, Mark> mine = MARKS.get(owner.getUUID());
		if (mine != null) {
			long now = owner.level().getGameTime();
			mine.forEach((id, m) -> {
				if (m.until > now && owner.serverLevel().getEntity(id) instanceof LivingEntity e && e.isAlive()) {
					out.add(e);
				}
			});
		}
		return out;
	}

	static void forget(UUID owner) {
		MARKS.remove(owner);
	}

	static void clear() {
		MARKS.clear();
	}
}
