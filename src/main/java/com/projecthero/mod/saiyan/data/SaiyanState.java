package com.projecthero.mod.saiyan.data;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.saiyan.SaiyanForm;

/**
 * The whole Saiyan core for one player in one attachment ({@code projecthero:saiyan_state}): persistent, {@code copyOnDeath} and
 * synced to every client (the aura, the tail and the HUD read it). Only {@code saiyan.*} changes it. Ki and the mastery clocks
 * tick in place on the server and are re-sent every few ticks; everything else is saved through a {@link #copy()} at once. All
 * times are game times (0 = never / none).
 *
 * <p>v0.18.2: everything a player earns for good (unlocks, time in a form, dodges, Zenkai, the tail) is in {@link #progress}, so
 * a new one needs no new field. Its keys are short because the map is re-sent with the bar. Old saves load in Base; their Ultra
 * Instinct unlock moves over.
 */
public final class SaiyanState {
	/** The old save's Ultra Instinct unlock, in {@link #abilityReadyAt}. */
	private static final String OLD_UI = "ui_unlocked";
	public static final String UI = "ui";
	public static final String HAIR_OFF = "hair_off";
	/** v0.18.3: the N menu -- the tail coiled round the waist like a belt (looks only; it still counts as a tail). */
	public static final String TAIL_WRAP = "tail_wrap";
	/** v0.18.5 N menu: Super Saiyan 4's red fur, waist sash and wristbands each switched off (on when absent), and (unused since the idle poses were removed; kept so old saves load) the idle poses off. */
	public static final String SSJ4_FUR_OFF = "ssj4_fur_off", SSJ4_SASH_OFF = "ssj4_sash_off", SSJ4_BANDS_OFF = "ssj4_bands_off",
			POSES_OFF = "idle_poses_off";
	/** v0.18.7 N menu (user: "add the ability to turn off auras in the N menu for saiyans"): the body aura switched off (on when absent). */
	public static final String AURA_OFF = "aura_off";
	/** v0.18.7 N menu: the hair style -- Vegeta's upswept flame instead of the Goku-style hairs (absent = Goku). */
	public static final String HAIR_VEGETA = "hair_veg";

	public boolean hasPower;
	public float ki;
	/** V: charging Ki, since {@link #chargeSince}. */
	public boolean charging;
	public long chargeSince;
	public boolean flying;
	public SaiyanForm form;
	/** When the current form began (the transformation burst plays from here). */
	public long formSince;
	/** Trading blows with a much stronger enemy until this time. */
	public long strongFoeUntil;
	/** Every cooldown, the moves' included. */
	public Map<String, Long> abilityReadyAt;
	/** Kept for good, even through losing the power. */
	public Map<String, Long> progress;

	public SaiyanState() {
		this(false, 0f, false, 0L, false, SaiyanForm.BASE, 0L, 0L, new HashMap<>(), new HashMap<>());
	}

	private SaiyanState(boolean hasPower, float ki, boolean charging, long chargeSince, boolean flying, SaiyanForm form, long formSince,
			long strongFoeUntil, Map<String, Long> abilityReadyAt, Map<String, Long> progress) {
		this.hasPower = hasPower;
		this.ki = ki;
		this.charging = charging;
		this.chargeSince = chargeSince;
		this.flying = flying;
		this.form = form;
		this.formSince = formSince;
		this.strongFoeUntil = strongFoeUntil;
		this.abilityReadyAt = new HashMap<>(abilityReadyAt);
		this.progress = new HashMap<>(progress);
		if (this.abilityReadyAt.remove(OLD_UI) != null) {
			this.progress.put(UI, 1L);
		}
	}

	public SaiyanState copy() {
		return new SaiyanState(hasPower, ki, charging, chargeSince, flying, form, formSince, strongFoeUntil, abilityReadyAt, progress);
	}

	public long get(String key) {
		return progress.getOrDefault(key, 0L);
	}

	public boolean has(String key) {
		return get(key) > 0L;
	}

	public static final Codec<SaiyanState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("has_power", false).forGetter(s -> s.hasPower),
			Codec.FLOAT.optionalFieldOf("ki", 0f).forGetter(s -> s.ki),
			Codec.BOOL.optionalFieldOf("charging", false).forGetter(s -> s.charging),
			Codec.LONG.optionalFieldOf("charge_since", 0L).forGetter(s -> s.chargeSince),
			Codec.BOOL.optionalFieldOf("flying", false).forGetter(s -> s.flying),
			Codec.STRING.xmap(SaiyanForm::byKey, f -> f.key).optionalFieldOf("form", SaiyanForm.BASE).forGetter(s -> s.form),
			Codec.LONG.optionalFieldOf("form_since", 0L).forGetter(s -> s.formSince),
			Codec.LONG.optionalFieldOf("strong_foe_until", 0L).forGetter(s -> s.strongFoeUntil),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ability_ready_at", Map.of()).forGetter(s -> new HashMap<>(s.abilityReadyAt)),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("progress", Map.of()).forGetter(s -> new HashMap<>(s.progress))
	).apply(i, SaiyanState::new));
}
