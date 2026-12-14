package com.projecthero.mod.dinocharge.data;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * v0.18.7: one Dino Charge Ranger ({@code projecthero:ranger_state}): persistent, {@code copyOnDeath}, synced to every client
 * (others see the suit, the weapon, the poses; the owner's HUD needs the cooldowns and the Zord timers). Only {@code Rangers}
 * and the kits change it, always through a {@link #copy()} (see {@code Rangers.edit}).
 *
 * <p>No countdown and no recharge (user, v0.18.7: "power rangers dont detransform unless they choose to"). Kit-owned synced
 * numbers live in {@link #vals} / {@link #vecs}; keys starting {@code core_} survive a power-down, a death and a logout (the
 * Super Charge and Zord cooldowns), every other key is dropped on power-down.
 */
public final class RangerState {
	public static final int ANIM_NONE = 0;
	public static final int ANIM_TRANSFORM = 1;
	public static final int ANIM_DETRANSFORM = 2;

	public boolean hasPower;
	/** {@code Energem.id} ({@code red_energem} ...); empty without the power. */
	public String energem;
	/** Morphed (the suit is on). */
	public boolean transformed;
	/** Game time the last morph / power-down started (the client plays the sequence from it). */
	public long formChangeAt;
	public int animId;
	public long animStart;
	/** {@code abilityId} -> absolute game time it is ready again. */
	public final Map<String, Long> abilityReadyAt;
	public final Map<String, Long> vals;
	public final Map<String, List<Double>> vecs;

	public RangerState() {
		this(false, "", false, 0L, 0, 0L, Map.of(), Map.of(), Map.of());
	}

	public RangerState(boolean hasPower, String energem, boolean transformed, long formChangeAt, int animId, long animStart,
			Map<String, Long> abilityReadyAt, Map<String, Long> vals, Map<String, List<Double>> vecs) {
		this.hasPower = hasPower;
		this.energem = energem;
		this.transformed = transformed;
		this.formChangeAt = formChangeAt;
		this.animId = animId;
		this.animStart = animStart;
		this.abilityReadyAt = new HashMap<>(abilityReadyAt);
		this.vals = new HashMap<>(vals);
		this.vecs = new HashMap<>();
		vecs.forEach((k, v) -> this.vecs.put(k, List.copyOf(v)));
	}

	public RangerState copy() {
		return new RangerState(hasPower, energem, transformed, formChangeAt, animId, animStart, abilityReadyAt, vals, vecs);
	}

	public long val(String key) {
		Long v = vals.get(key);
		return v == null ? 0L : v;
	}

	public List<Double> vec(String key) {
		List<Double> v = vecs.get(key);
		return v == null ? List.of() : v;
	}

	public static final Codec<RangerState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("has_power", false).forGetter(s -> s.hasPower),
			Codec.STRING.optionalFieldOf("energem", "").forGetter(s -> s.energem),
			Codec.BOOL.optionalFieldOf("transformed", false).forGetter(s -> s.transformed),
			Codec.LONG.optionalFieldOf("form_change_at", 0L).forGetter(s -> s.formChangeAt),
			Codec.INT.optionalFieldOf("anim_id", 0).forGetter(s -> s.animId),
			Codec.LONG.optionalFieldOf("anim_start", 0L).forGetter(s -> s.animStart),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ability_ready_at", Map.of()).forGetter(s -> new HashMap<>(s.abilityReadyAt)),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("vals", Map.of()).forGetter(s -> new HashMap<>(s.vals)),
			Codec.unboundedMap(Codec.STRING, Codec.DOUBLE.listOf()).optionalFieldOf("vecs", Map.of()).forGetter(s -> new HashMap<>(s.vecs))
	).apply(i, RangerState::new));
}
