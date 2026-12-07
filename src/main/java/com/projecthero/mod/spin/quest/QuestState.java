package com.projecthero.mod.spin.quest;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * v0.18.2: one player's Steel Ball Run progress ({@code projecthero:spin_quest}): saved and kept on death, never synced. The owner's
 * client gets what it draws through {@link QuestNet}. It belongs to the player, not the ticket.
 */
public final class QuestState {
	public int stage;
	public double distance;
	public List<String> biomes;
	public int fences;
	/** The last few fences that counted (packed block positions). */
	public List<Long> lastFences;
	public int kills;
	public int perfects;
	public int wins;

	public QuestState() {
		this(0, 0, List.of(), 0, List.of(), 0, 0, 0);
	}

	public QuestState(int stage, double distance, List<String> biomes, int fences, List<Long> lastFences, int kills, int perfects, int wins) {
		this.stage = stage;
		this.distance = distance;
		this.biomes = new ArrayList<>(biomes);
		this.fences = fences;
		this.lastFences = new ArrayList<>(lastFences);
		this.kills = kills;
		this.perfects = perfects;
		this.wins = wins;
	}

	public static final Codec<QuestState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("stage", 0).forGetter(s -> s.stage),
			Codec.DOUBLE.optionalFieldOf("distance", 0.0).forGetter(s -> s.distance),
			Codec.STRING.listOf().optionalFieldOf("biomes", List.of()).forGetter(s -> s.biomes),
			Codec.INT.optionalFieldOf("fences", 0).forGetter(s -> s.fences),
			Codec.LONG.listOf().optionalFieldOf("last_fences", List.of()).forGetter(s -> s.lastFences),
			Codec.INT.optionalFieldOf("kills", 0).forGetter(s -> s.kills),
			Codec.INT.optionalFieldOf("perfects", 0).forGetter(s -> s.perfects),
			Codec.INT.optionalFieldOf("wins", 0).forGetter(s -> s.wins)
	).apply(i, QuestState::new));
}
