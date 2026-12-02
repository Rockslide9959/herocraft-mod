package com.projecthero.mod.cyborg.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * v0.17.7 Cyborg revamp: where a player is in the crude Mother Box sequence ({@code projecthero:cyborg_origin}): persistent,
 * {@code copyOnDeath} and synced to every client (everyone sees him maimed, crawling, then rebuilt). Only {@code CyborgOrigin}
 * changes it. Immutable: every change is a new record.
 *
 * @param phase      {@link #NONE}, {@link #MAIMED} (blown apart, the box whirring on the ground), {@link #PULL} (its tendrils
 *                   have latched on and it drags itself to him) or {@link #BUILD} (it is building the body onto him)
 * @param phaseStart game time the phase began
 * @param blastAt    game time the box blew up in his hands
 * @param box        the box entity's UUID ("" = none yet)
 */
public record CyborgOriginState(int phase, long phaseStart, long blastAt, String box) {
	public static final int NONE = 0, MAIMED = 1, PULL = 2, BUILD = 3;

	public static final CyborgOriginState EMPTY = new CyborgOriginState(NONE, 0L, 0L, "");

	public CyborgOriginState() {
		this(NONE, 0L, 0L, "");
	}

	public boolean active() {
		return phase != NONE;
	}

	/** Blown apart: no legs, half arms, crawling (until the legs re-form in the build). */
	public boolean maimed() {
		return phase == MAIMED || phase == PULL;
	}

	public CyborgOriginState withPhase(int p, long at) {
		return new CyborgOriginState(p, at, blastAt, box);
	}

	public CyborgOriginState withBox(String uuid) {
		return new CyborgOriginState(phase, phaseStart, blastAt, uuid);
	}

	public static final Codec<CyborgOriginState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("phase", NONE).forGetter(CyborgOriginState::phase),
			Codec.LONG.optionalFieldOf("phase_start", 0L).forGetter(CyborgOriginState::phaseStart),
			Codec.LONG.optionalFieldOf("blast_at", 0L).forGetter(CyborgOriginState::blastAt),
			Codec.STRING.optionalFieldOf("box", "").forGetter(CyborgOriginState::box)
	).apply(i, CyborgOriginState::new));
}
