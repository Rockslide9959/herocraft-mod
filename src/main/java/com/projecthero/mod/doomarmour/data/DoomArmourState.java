package com.projecthero.mod.doomarmour.data;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * v0.18.11: Doom's Armour for one player ({@code projecthero:doom_armour_state}): persistent, copied on death, synced to every client.
 * Only {@code DoomArmour} and its moves change it, always through a {@link #copy()}. {@link #rank} and {@link #look} outlive the power:
 * a player who changes Primary and forges a new mask is as far along as before.
 */
public final class DoomArmourState {
	public static final int LOOK_WAR = 0, LOOK_2099 = 1, LOOK_SORCERER = 2, LOOK_GOD = 3;
	/** What the body is doing (the clients pose and draw by it). */
	public static final int ANIM_NONE = 0, ANIM_BEAM = 1, ANIM_FIELD = 2, ANIM_MISSILES = 3, ANIM_GRAB = 4, ANIM_ORBITAL = 5, ANIM_REPULSE = 6,
			ANIM_BOLTS = 7, ANIM_BIND = 8, ANIM_CLONES = 9, ANIM_DEMONS = 10, ANIM_TELEPORT = 11, ANIM_BANDS = 12, ANIM_HEX = 13, ANIM_LEGION = 14,
			ANIM_MODE = 15;

	public boolean hasPower;
	/** The armour is on (from the first tick it comes on to the first tick it goes). {@link #changeAt}: when that last changed. */
	public boolean worn;
	public long changeAt;
	/** The change is the quick one. */
	public boolean quick;
	public boolean sorcery;
	public long modeAt;
	public boolean flying;
	public float reactor = 100f, sorceryBar = 100f;
	/** That half is burnt out until this game time. */
	public long reactorOut, sorceryOut;
	/** 0 = never forged one; 1-4. */
	public int rank;
	public int look;
	public int animId;
	public long animStart;
	public Map<String, Long> readyAt = new HashMap<>();
	/** The Force Field: what it can still soak (0 = down) and when it runs out. */
	public float field;
	public long fieldUntil;

	public DoomArmourState() {
	}

	private DoomArmourState(int flags, long changeAt, long modeAt, float reactor, float sorceryBar, long reactorOut, long sorceryOut, int rank, int look,
			int animId, long animStart, Map<String, Long> readyAt, float field, long fieldUntil) {
		this.hasPower = (flags & 1) != 0;
		this.worn = (flags & 2) != 0;
		this.quick = (flags & 4) != 0;
		this.sorcery = (flags & 8) != 0;
		this.flying = (flags & 16) != 0;
		this.changeAt = changeAt;
		this.modeAt = modeAt;
		this.reactor = reactor;
		this.sorceryBar = sorceryBar;
		this.reactorOut = reactorOut;
		this.sorceryOut = sorceryOut;
		this.rank = rank;
		this.look = look;
		this.animId = animId;
		this.animStart = animStart;
		this.readyAt = new HashMap<>(readyAt);
		this.field = field;
		this.fieldUntil = fieldUntil;
	}

	private int flags() {
		return (hasPower ? 1 : 0) | (worn ? 2 : 0) | (quick ? 4 : 0) | (sorcery ? 8 : 0) | (flying ? 16 : 0);
	}

	public DoomArmourState copy() {
		return new DoomArmourState(flags(), changeAt, modeAt, reactor, sorceryBar, reactorOut, sorceryOut, rank, look, animId, animStart, readyAt, field,
				fieldUntil);
	}

	public static final Codec<DoomArmourState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("flags", 0).forGetter(DoomArmourState::flags),
			Codec.LONG.optionalFieldOf("change_at", 0L).forGetter(s -> s.changeAt),
			Codec.LONG.optionalFieldOf("mode_at", 0L).forGetter(s -> s.modeAt),
			Codec.FLOAT.optionalFieldOf("reactor", 100f).forGetter(s -> s.reactor),
			Codec.FLOAT.optionalFieldOf("sorcery", 100f).forGetter(s -> s.sorceryBar),
			Codec.LONG.optionalFieldOf("reactor_out", 0L).forGetter(s -> s.reactorOut),
			Codec.LONG.optionalFieldOf("sorcery_out", 0L).forGetter(s -> s.sorceryOut),
			Codec.INT.optionalFieldOf("rank", 0).forGetter(s -> s.rank),
			Codec.INT.optionalFieldOf("look", 0).forGetter(s -> s.look),
			Codec.INT.optionalFieldOf("anim", 0).forGetter(s -> s.animId),
			Codec.LONG.optionalFieldOf("anim_start", 0L).forGetter(s -> s.animStart),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ready_at", Map.of()).forGetter(s -> new HashMap<>(s.readyAt)),
			Codec.FLOAT.optionalFieldOf("field", 0f).forGetter(s -> s.field),
			Codec.LONG.optionalFieldOf("field_until", 0L).forGetter(s -> s.fieldUntil)
	).apply(i, DoomArmourState::new));
}
