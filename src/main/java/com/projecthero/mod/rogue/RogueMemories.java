package com.projecthero.mod.rogue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * v0.18.5 Rogue's memory absorption, the simple version of the Discord idea: every player keeps a short log of notable moments
 * (advancements, structures entered, bosses and players defeated, deaths, other dimensions), and a filled meter or a Total Drain shows her
 * the last {@link RogueConfig#MEMORIES_KEPT} of the past ten minutes. No coordinates, no chat. A mob gives a glimpse instead: the others of
 * its kind glow for her; a boss glows and shows whom it is after.
 *
 * <p>Static maps (cleared by {@code ServerStateReset} through {@code RogueMod.clearSessionState}): the logs by player UUID, the last
 * structure each player was in.
 */
public final class RogueMemories {
	private record Moment(Component text, long at) {
	}

	private static final int LOG_SIZE = 12, STRUCTURE_EVERY = 40;
	private static final Map<UUID, Deque<Moment>> LOG = new ConcurrentHashMap<>();
	private static final Map<UUID, ResourceLocation> IN_STRUCTURE = new ConcurrentHashMap<>();

	private RogueMemories() {
	}

	static void clearSessionState() {
		LOG.clear();
		IN_STRUCTURE.clear();
	}

	static void forget(UUID id) {
		LOG.remove(id);
		IN_STRUCTURE.remove(id);
	}

	static void initialize() {
		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (e instanceof ServerPlayer v) {
				Entity killer = source.getEntity();
				record(v, killer == null ? Component.translatable("memory.projecthero.rogue.died")
						: Component.translatable("memory.projecthero.rogue.died_to", killer.getDisplayName()));
			}
			if (source.getEntity() instanceof ServerPlayer k && k != e && (e instanceof ServerPlayer || Rogue.isBoss(e))) {
				record(k, Component.translatable("memory.projecthero.rogue.defeated", e.getDisplayName()));
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> record(p,
				Component.translatable("memory.projecthero.rogue.travelled", Component.literal(pretty(to.dimension().location())))));
		ServerTickEvents.END_SERVER_TICK.register(RogueMemories::structures);
	}

	/** From {@code RogueMemoryAdvancementMixin}: an advancement with a title, just completed. */
	public static void advancement(ServerPlayer p, AdvancementHolder a) {
		a.value().display().ifPresent(d -> {
			if (!d.isHidden() || d.shouldAnnounceChat()) {
				record(p, Component.translatable("memory.projecthero.rogue.advancement", d.getTitle()));
			}
		});
	}

	public static void record(ServerPlayer p, Component text) {
		Deque<Moment> log = LOG.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
		synchronized (log) {
			log.addFirst(new Moment(text, p.level().getGameTime()));
			while (log.size() > LOG_SIZE) {
				log.removeLast();
			}
		}
	}

	/** Every two seconds, while a Rogue is on the server: which structure each other player is standing in. */
	private static void structures(MinecraftServer server) {
		if (server.getTickCount() % STRUCTURE_EVERY != 0 || server.getPlayerList().getPlayers().stream().noneMatch(Rogue::hasPower)) {
			return;
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p.isSpectator()) {
				continue;
			}
			ResourceLocation in = structureAt(p.serverLevel(), p.blockPosition());
			ResourceLocation was = in == null ? IN_STRUCTURE.remove(p.getUUID()) : IN_STRUCTURE.put(p.getUUID(), in);
			if (in != null && !in.equals(was)) {
				record(p, Component.translatable("memory.projecthero.rogue.entered", Component.literal(pretty(in))));
			}
		}
	}

	private static ResourceLocation structureAt(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return null;
		}
		for (Structure s : level.structureManager().getAllStructuresAt(pos).keySet()) {
			StructureStart start = level.structureManager().getStructureAt(pos, s);
			if (start.isValid()) {
				return level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(s);
			}
		}
		return null;
	}

	/** "minecraft:village_plains" -> "Village Plains". */
	static String pretty(ResourceLocation id) {
		StringBuilder b = new StringBuilder();
		for (String w : id.getPath().replace('/', '_').split("_")) {
			if (!w.isEmpty()) {
				b.append(b.length() == 0 ? "" : " ").append(w.substring(0, 1).toUpperCase(Locale.ROOT)).append(w.substring(1));
			}
		}
		return b.toString();
	}

	// ---------------------------------------------------------------- taking them

	/** A filled meter or a Total Drain on {@code e}. */
	public static void absorb(ServerPlayer p, LivingEntity e) {
		long now = Rogue.now(p);
		List<RogueState.Memory> got = new ArrayList<>();
		if (e instanceof ServerPlayer v) {
			Deque<Moment> log = LOG.get(v.getUUID());
			if (log != null) {
				synchronized (log) {
					for (Moment m : log) {
						if (now - m.at > RogueConfig.MEMORY_WINDOW || got.size() >= RogueConfig.MEMORIES_KEPT) {
							break;
						}
						got.add(new RogueState.Memory(Component.translatable("memory.projecthero.rogue.line", v.getDisplayName(), m.text), m.at));
					}
				}
			}
			if (got.isEmpty()) {
				got.add(new RogueState.Memory(Component.translatable("memory.projecthero.rogue.quiet", v.getDisplayName()), now));
			}
		} else if (Rogue.isBoss(e)) {
			RogueNet.glimpse(p, List.of(e.getId()), RogueConfig.GLIMPSE_BOSS);
			LivingEntity after = e instanceof Mob m ? m.getTarget() : null;
			got.add(new RogueState.Memory(after == null ? Component.translatable("memory.projecthero.rogue.boss_idle", e.getDisplayName())
					: Component.translatable("memory.projecthero.rogue.boss_after", e.getDisplayName(), after.getDisplayName()), now));
		} else {
			List<Integer> kin = new ArrayList<>();
			for (LivingEntity o : p.serverLevel().getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(RogueConfig.GLIMPSE_RADIUS),
					o -> o != e && o.isAlive() && o.getType() == e.getType())) {
				kin.add(o.getId());
			}
			RogueNet.glimpse(p, kin, RogueConfig.GLIMPSE_MOB);
			got.add(new RogueState.Memory(Component.translatable("memory.projecthero.rogue.glimpse", e.getType().getDescription(), kin.size()), now));
		}
		Rogue.edit(p, s -> {
			s.memories.addAll(0, got);
			while (s.memories.size() > RogueConfig.MEMORIES_KEPT * 2) {
				s.memories.remove(s.memories.size() - 1);
			}
		});
		p.displayClientMessage(Component.translatable("message.projecthero.rogue.memories", e.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE), false);
		for (RogueState.Memory m : got) {
			p.displayClientMessage(Component.literal(" - ").append(m.text()).append(ago(now - m.at())).withStyle(ChatFormatting.GRAY), false);
		}
	}

	/** " (3 min ago)", nothing under a minute. */
	public static Component ago(long ticks) {
		long min = ticks / 1200;
		return min <= 0 ? Component.empty() : Component.translatable("memory.projecthero.rogue.ago", min);
	}
}
