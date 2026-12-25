package com.projecthero.mod.greenlantern.data;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.greenlantern.GreenLanternConfig;
import com.projecthero.mod.greenlantern.construct.ConstructType;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The entire Green Lantern Hero-Tier power for one player, in one isolated namespaced attachment
 * ({@code projecthero:green_lantern_state}). Isolated from every other Hero-Tier/experimental store,
 * exactly like {@code MaxSteelState} is.
 *
 * <p>Persistent and {@code copyOnDeath()} -- the power and its Ring Charge must survive death and relog.
 * Synced to everyone (other clients need {@link #suited} to render the suit).
 * The server stays authoritative: every gameplay check runs against the server-side copy.
 *
 * <p>Transient combat state (flight, active barrier, construct-wheel-hold gesture) deliberately lives
 * in separate, non-persisted attachments instead of here -- see {@code ModAttachments}' Green Lantern
 * section -- both to keep this codec well under the 16-field {@code RecordCodecBuilder} ceiling
 * (Symbiote's split precedent) and because that state should NOT survive a relog.
 *
 * <p>Codec field order is load-bearing -- do not reorder.
 */
public final class GreenLanternState {
	public static final int SUIT_IDLE = 0;
	public static final int SUIT_SUITING_UP = 1;
	public static final int SUIT_SUITING_DOWN = 2;

	/** Permanent Hero-Tier power flag -- set once the ring has bonded. */
	public boolean hasPower;
	/** Ring Charge, 0..{@link GreenLanternConfig#MAX_RING_CHARGE}. */
	public float ringCharge = GreenLanternConfig.MAX_RING_CHARGE;
	/** Whether the suit is on (or actively forming/retracting). */
	public boolean suited;
	/** {@link #SUIT_IDLE}/{@link #SUIT_SUITING_UP}/{@link #SUIT_SUITING_DOWN}. */
	public int suitAnimDir = SUIT_IDLE;
	/** Absolute game-time the current suit-up/suit-down animation started. */
	public long suitAnimStartTick;
	/** {@link ConstructType} ordinal currently selected for the C key. */
	public int selectedConstruct = ConstructType.HARD_LIGHT_WALL.ordinal();
	/** {@code abilityId} -> absolute game-time it is ready again (survives relog/death/dimension). */
	public final Map<String, Long> abilityReadyAt;
	/**
	 * v0.15.15: which suit the ring forms -- a {@link com.projecthero.mod.greenlantern.GreenLanternSuitStyle} ordinal,
	 * picked on N. Kept with the power (relog / death).
	 */
	public int suitStyle;
	/**
	 * v0.15.20, explicit user request: the Shift+N suit screen's two switches -- the Ring Flight body glow and the
	 * sprint-flight trail. On by default; synced, so every player sees (or doesn't see) them.
	 */
	public boolean bodyGlow = true;
	public boolean flightTrail = true;
	/**
	 * v0.17.1 Construct Menu: key id ({@code GreenLanternBinding.KEYS}, e.g. "G", "SG") -> entry id. A key missing from
	 * the map uses its default; an empty string means the player cleared it. Reset = clear the map.
	 */
	public final Map<String, String> bindings;
	/** v0.17.1 Lantern Ranks: lifetime Willpower XP (kept on death and ring removal). */
	public long willpowerXp;
	/**
	 * v0.17.1 Ring Auto-Protection: the suit screen's switches that are OFF, as bits ({@code GreenLanternAutoProtect.MASTER},
	 * {@code DEATH_SAVE}, ...). 0 = everything on (the default), so an old save loads with every save switched on.
	 */
	public int autoProtectOff;
	/**
	 * v0.18.11 Customize tab: the mask, its height and the greens. Null = never customised (every older save): the suit drawn just as
	 * it came. {@link #suitStyle} stays the suit; read both through {@link #look()}.
	 */
	public com.projecthero.mod.greenlantern.GreenLanternLook custom;
	/** v0.18.11: what the wearer had on when the ring started re-forming the suit (the new one flows over it); null otherwise. */
	public com.projecthero.mod.greenlantern.GreenLanternLook lookBefore;

	public GreenLanternState() {
		this(false, GreenLanternConfig.MAX_RING_CHARGE, false, SUIT_IDLE, 0L,
				ConstructType.HARD_LIGHT_WALL.ordinal(), new HashMap<>(), 0, true, true, new HashMap<>(), 0L, 0, null, null);
	}

	public GreenLanternState(boolean hasPower, float ringCharge, boolean suited, int suitAnimDir,
			long suitAnimStartTick, int selectedConstruct, Map<String, Long> abilityReadyAt, int suitStyle,
			boolean bodyGlow, boolean flightTrail, Map<String, String> bindings, long willpowerXp, int autoProtectOff,
			com.projecthero.mod.greenlantern.GreenLanternLook custom, com.projecthero.mod.greenlantern.GreenLanternLook lookBefore) {
		this.custom = custom;
		this.lookBefore = lookBefore;
		this.autoProtectOff = autoProtectOff;
		this.bindings = new HashMap<>(bindings);
		this.willpowerXp = willpowerXp;
		this.bodyGlow = bodyGlow;
		this.flightTrail = flightTrail;
		this.hasPower = hasPower;
		this.ringCharge = ringCharge;
		this.suited = suited;
		this.suitAnimDir = suitAnimDir;
		this.suitAnimStartTick = suitAnimStartTick;
		this.selectedConstruct = selectedConstruct;
		this.abilityReadyAt = new HashMap<>(abilityReadyAt);
		this.suitStyle = suitStyle;
	}

	public GreenLanternState copy() {
		return new GreenLanternState(hasPower, ringCharge, suited, suitAnimDir, suitAnimStartTick,
				selectedConstruct, abilityReadyAt, suitStyle, bodyGlow, flightTrail, bindings, willpowerXp, autoProtectOff, custom, lookBefore);
	}

	/** v0.18.11: the suit, mask and greens this Lantern wears (always valid choices). */
	public com.projecthero.mod.greenlantern.GreenLanternLook look() {
		return custom == null ? com.projecthero.mod.greenlantern.GreenLanternLook.own(suitStyle) : custom.withSuit(suitStyle).sane();
	}

	public ConstructType selectedConstructType() {
		return ConstructType.byOrdinal(selectedConstruct);
	}

	public static final Codec<GreenLanternState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.BOOL.optionalFieldOf("has_power", false).forGetter(s -> s.hasPower),
			Codec.FLOAT.optionalFieldOf("ring_charge", GreenLanternConfig.MAX_RING_CHARGE).forGetter(s -> s.ringCharge),
			Codec.BOOL.optionalFieldOf("suited", false).forGetter(s -> s.suited),
			Codec.INT.optionalFieldOf("suit_anim_dir", SUIT_IDLE).forGetter(s -> s.suitAnimDir),
			Codec.LONG.optionalFieldOf("suit_anim_start_tick", 0L).forGetter(s -> s.suitAnimStartTick),
			Codec.INT.optionalFieldOf("selected_construct", ConstructType.HARD_LIGHT_WALL.ordinal())
					.forGetter(s -> s.selectedConstruct),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ability_ready_at", new HashMap<>())
					.forGetter(s -> new HashMap<>(s.abilityReadyAt)),
			Codec.INT.optionalFieldOf("suit_style", 0).forGetter(s -> s.suitStyle),
			Codec.BOOL.optionalFieldOf("body_glow", true).forGetter(s -> s.bodyGlow),
			Codec.BOOL.optionalFieldOf("flight_trail", true).forGetter(s -> s.flightTrail),
			Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("bindings", new HashMap<>())
					.forGetter(s -> new HashMap<>(s.bindings)),
			Codec.LONG.optionalFieldOf("willpower_xp", 0L).forGetter(s -> s.willpowerXp),
			Codec.INT.optionalFieldOf("auto_protect_off", 0).forGetter(s -> s.autoProtectOff),
			com.projecthero.mod.greenlantern.GreenLanternLook.CODEC.optionalFieldOf("look").forGetter(s -> java.util.Optional.ofNullable(s.custom)),
			com.projecthero.mod.greenlantern.GreenLanternLook.CODEC.optionalFieldOf("look_before").forGetter(s -> java.util.Optional.ofNullable(s.lookBefore))
	).apply(instance, (hasPower, charge, suited, dir, start, construct, ready, style, glow, trail, binds, xp, auto, look, before) ->
			new GreenLanternState(hasPower, charge, suited, dir, start, construct, ready, style, glow, trail, binds, xp, auto,
					look.orElse(null), before.orElse(null))));
}
