package com.projecthero.mod.event.boss;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * v0.18.7: the shared <b>big-boss tracker</b> -- which of the mod's top-tier bosses each player has helped beat. Doctor Doom's
 * Doomsday Clock starts once a player (or their squad, {@link #squadDistinct}) has beaten {@link #DOOM_THRESHOLD} different
 * ones; see {@code docs/DOCTOR_DOOM_REFERENCE.md} for the list.
 *
 * <p>Credit comes two ways: the death of a {@link #HOOKED} entity credits every non-spectator player within
 * {@link #CREDIT_RADIUS} blocks; events that end without a kill (Galactus driven off, Doomsday banished, the Apokolips
 * Invasion won) call {@link #record} for their winners. Other packages call {@link #record} too (Thragg). The same id for the
 * same player inside {@link #DEDUPE_TICKS} counts once, so a death plus an event win never double up.
 *
 * <p>Saved in the overworld's data storage ({@code projecthero_big_boss_kills}); nothing static holds a world.
 */
public final class BigBossKills extends SavedData {
	public static final String FILE_ID = "projecthero_big_boss_kills";
	/** Different big bosses a player or squad needs before Doctor Doom notices them. */
	public static final int DOOM_THRESHOLD = 3;
	public static final double CREDIT_RADIUS = 128.0;
	public static final long DEDUPE_TICKS = 60L * 20L;
	/** Entities carrying this tag never count (Doom's multiverse variants). */
	public static final String NO_CREDIT_TAG = "projecthero.no_big_boss_credit";

	/** Entity id -> big-boss id, for bosses whose death is the win. */
	public static final Map<ResourceLocation, String> HOOKED = new LinkedHashMap<>();

	static {
		hook("titan", "titan");
		hook("oathbreaker", "oathbreaker");
		hook("ultron_prime", "ultron_prime");
		hook("ultron_omega", "ultron_omega");
		hook("ares_colossus", "ares_colossus");
		hook("voidmaw", "rulk"); // the belt worm shows as Rulk since v0.18.2
		hook("king_laufey", "king_laufey");
		hook("abyssal_behemoth", "abyssal_behemoth");
		hook("darkseid", "darkseid");
		hook("doctor_doom", "doctor_doom");
	}

	/** Every big-boss id this tracker knows (for the Guidebook / command listing); events add {@code galactus}, {@code doomsday}, {@code thragg}. */
	public static final List<String> KNOWN = List.of("galactus", "darkseid", "doomsday", "titan", "oathbreaker", "ultron_prime", "ultron_omega",
			"ares_colossus", "rulk", "king_laufey", "abyssal_behemoth", "thragg", "conquest", "doctor_doom");

	private static void hook(String entityPath, String bossId) {
		HOOKED.put(ProjectHeroMod.id(entityPath), bossId);
	}

	/** Fired after a credit lands (not for an ignored duplicate). */
	@FunctionalInterface
	public interface Recorded {
		void onRecorded(ServerPlayer player, String bossId);
	}

	public static final Event<Recorded> RECORDED = EventFactory.createArrayBacked(Recorded.class, listeners -> (player, id) -> {
		for (Recorded l : listeners) {
			try {
				l.onRecorded(player, id);
			} catch (RuntimeException e) {
				ProjectHeroMod.LOGGER.error("A big-boss listener failed", e);
			}
		}
	});

	private static final SavedData.Factory<BigBossKills> FACTORY = new SavedData.Factory<>(BigBossKills::new, BigBossKills::load,
			DataFixTypes.SAVED_DATA_RANDOM_SEQUENCES);

	/** player -> boss id -> game time of the last credit. */
	private final Map<UUID, Map<String, Long>> credits = new HashMap<>();
	/** player -> total credits (every victory, repeats included). */
	private final Map<UUID, Integer> totals = new HashMap<>();
	private static boolean initialized;

	public static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity.level() instanceof ServerLevel level) {
				onDeath(level, entity);
			}
		});
	}

	public static BigBossKills get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
	}

	/** A hooked boss died: everyone near gets the credit. */
	static void onDeath(ServerLevel level, LivingEntity entity) {
		if (entity.getTags().contains(NO_CREDIT_TAG)) {
			return;
		}
		String id = HOOKED.get(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
		if (id == null) {
			return;
		}
		double r2 = CREDIT_RADIUS * CREDIT_RADIUS;
		for (ServerPlayer p : List.copyOf(level.players())) {
			if (!p.isSpectator() && p.distanceToSqr(entity) <= r2) {
				record(p, id);
			}
		}
	}

	/**
	 * Credits {@code player} with beating big boss {@code bossId}. Public on purpose: any boss package calls this when its fight
	 * is won (e.g. {@code BigBossKills.record(player, "thragg")}). Returns true when it counted (false: a duplicate within a
	 * minute, or a spectator).
	 */
	public static boolean record(ServerPlayer player, String bossId) {
		if (player == null || bossId == null || bossId.isEmpty() || player.isSpectator()) {
			return false;
		}
		BigBossKills data = get(player.server);
		long now = player.server.overworld().getGameTime();
		Map<String, Long> mine = data.credits.computeIfAbsent(player.getUUID(), u -> new LinkedHashMap<>());
		Long last = mine.get(bossId);
		if (last != null && now - last < DEDUPE_TICKS && now >= last) {
			return false;
		}
		mine.put(bossId, now);
		data.totals.merge(player.getUUID(), 1, Integer::sum);
		data.setDirty();
		ProjectHeroMod.LOGGER.info("[ProjectHero] Big boss {} credited to {} ({} different)", bossId, player.getGameProfile().getName(), mine.size());
		RECORDED.invoker().onRecorded(player, bossId);
		return true;
	}

	/** The different big bosses this player has helped beat. */
	public static Set<String> distinct(MinecraftServer server, UUID player) {
		Map<String, Long> mine = get(server).credits.get(player);
		return mine == null ? Set.of() : new LinkedHashSet<>(mine.keySet());
	}

	public static int total(MinecraftServer server, UUID player) {
		return get(server).totals.getOrDefault(player, 0);
	}

	/** The different big bosses this player <em>or anyone in their squad</em> has beaten (the squad shares the count). */
	public static Set<String> squadDistinct(MinecraftServer server, UUID player) {
		Set<String> out = new LinkedHashSet<>(distinct(server, player));
		Squad squad = SquadManager.get(server).squadOf(player);
		if (squad != null) {
			for (UUID m : squad.members()) {
				out.addAll(distinct(server, m));
			}
		}
		return out;
	}

	/** Has this player (with their squad) reached Doctor Doom's notice? */
	public static boolean reachedDoom(MinecraftServer server, UUID player) {
		return squadDistinct(server, player).size() >= DOOM_THRESHOLD;
	}

	/** Test / command hook: forgets one player's credits. */
	public static void clear(MinecraftServer server, UUID player) {
		BigBossKills data = get(server);
		data.credits.remove(player);
		data.totals.remove(player);
		data.setDirty();
	}

	// ---------------------------------------------------------------- save / load

	private static BigBossKills load(CompoundTag tag, HolderLookup.Provider registries) {
		BigBossKills data = new BigBossKills();
		CompoundTag players = tag.getCompound("Players");
		for (String key : players.getAllKeys()) {
			UUID id;
			try {
				id = UUID.fromString(key);
			} catch (IllegalArgumentException e) {
				continue;
			}
			CompoundTag p = players.getCompound(key);
			Map<String, Long> mine = new LinkedHashMap<>();
			CompoundTag when = p.getCompound("When");
			ListTag ids = p.getList("Ids", Tag.TAG_STRING);
			for (int i = 0; i < ids.size(); i++) {
				String b = ids.getString(i);
				mine.put(b, when.contains(b) ? when.getLong(b) : 0L);
			}
			data.credits.put(id, mine);
			data.totals.put(id, p.getInt("Total"));
		}
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		CompoundTag players = new CompoundTag();
		credits.forEach((id, mine) -> {
			CompoundTag p = new CompoundTag();
			ListTag ids = new ListTag();
			CompoundTag when = new CompoundTag();
			mine.forEach((b, t) -> {
				ids.add(StringTag.valueOf(b));
				when.putLong(b, t);
			});
			p.put("Ids", ids);
			p.put("When", when);
			p.putInt("Total", totals.getOrDefault(id, mine.size()));
			players.put(id.toString(), p);
		});
		tag.put("Players", players);
		return tag;
	}
}
