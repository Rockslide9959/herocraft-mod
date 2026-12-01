package com.projecthero.mod.spin.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * v0.17.3 the Spin: what the Spin is doing to one creature ({@code projecthero:spin_mark}), on any living entity. Not saved,
 * synced to every client (the twisting skin rings, the greyed and cracked skin, a spun player's view drift). Game times, 0 = none.
 *
 * @param spunUntil    a ball hit: the body spins (stumbles, can't aim)
 * @param lockedUntil  joints locked (can't move; no move sets it since the v0.17.7 revamp, kept for old saves and other callers)
 * @param agedUntil    Ball Breaker: withered (grey, cracked)
 * @param healUntil    Spin Heal: healing until this time...
 * @param healPerTick  ...this much a tick
 * @param wreckedUntil v0.17.7 Wrecking Ball: its left side is gone (mobs veer and stumble, players' screens blur and wobble)
 */
public record SpinMark(long spunUntil, long lockedUntil, long agedUntil, long healUntil, float healPerTick, long wreckedUntil) {
	public static final SpinMark NONE = new SpinMark(0L, 0L, 0L, 0L, 0f, 0L);

	public boolean spun(long now) {
		return spunUntil > now;
	}

	public boolean locked(long now) {
		return lockedUntil > now;
	}

	public boolean aged(long now) {
		return agedUntil > now;
	}

	public boolean healing(long now) {
		return healUntil > now;
	}

	public boolean wrecked(long now) {
		return wreckedUntil > now;
	}

	/** Nothing running any more at {@code now}. */
	public boolean idle(long now) {
		return !spun(now) && !locked(now) && !aged(now) && !healing(now) && !wrecked(now);
	}

	public SpinMark withSpun(long until) {
		return new SpinMark(Math.max(spunUntil, until), lockedUntil, agedUntil, healUntil, healPerTick, wreckedUntil);
	}

	public SpinMark withLocked(long until) {
		return new SpinMark(spunUntil, Math.max(lockedUntil, until), agedUntil, healUntil, healPerTick, wreckedUntil);
	}

	public SpinMark withAged(long until) {
		return new SpinMark(spunUntil, lockedUntil, Math.max(agedUntil, until), healUntil, healPerTick, wreckedUntil);
	}

	public SpinMark withHeal(long until, float perTick) {
		return new SpinMark(spunUntil, lockedUntil, agedUntil, until, perTick, wreckedUntil);
	}

	public SpinMark withWrecked(long until) {
		return new SpinMark(spunUntil, lockedUntil, agedUntil, healUntil, healPerTick, Math.max(wreckedUntil, until));
	}

	public static final Codec<SpinMark> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.optionalFieldOf("spun", 0L).forGetter(SpinMark::spunUntil),
			Codec.LONG.optionalFieldOf("locked", 0L).forGetter(SpinMark::lockedUntil),
			Codec.LONG.optionalFieldOf("aged", 0L).forGetter(SpinMark::agedUntil),
			Codec.LONG.optionalFieldOf("heal", 0L).forGetter(SpinMark::healUntil),
			Codec.FLOAT.optionalFieldOf("heal_per_tick", 0f).forGetter(SpinMark::healPerTick),
			Codec.LONG.optionalFieldOf("wrecked", 0L).forGetter(SpinMark::wreckedUntil)
	).apply(i, SpinMark::new));
}
