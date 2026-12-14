package com.projecthero.mod.luffy.data;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;

/**
 * v0.18.7 Luffy: the whole power for one player ({@code projecthero:luffy_state}): persistent, kept on death and synced to every
 * client (the HUD, the gear look, the stretched limbs read it). Only {@code Luffy} and its helpers change it. Stamina ticks in place on
 * the server and is re-sent every few ticks; the rest is saved through a {@link #copy()} at once. Times are game times (0 = none).
 */
public final class LuffyState {
	public boolean hasPower;
	/** Ate a Devil Fruit (stays true after the power is taken by a command, so a second fruit still kills). */
	public boolean ateFruit;
	/** {@code LuffyGear} ordinal. */
	public int gear;
	public float stamina = 100f;
	/** Armament Haki (V) on. */
	public boolean armament;
	/** Observation Haki (Shift+V) on. */
	public boolean observation;
	/** Uses toward the next unlock. */
	public int gear2Uses;
	public int gear3Uses;
	public boolean gear3;
	public boolean gear4;
	public boolean gear5;
	/** No Gears (and, after Gear 4, no moves and shrunk) until this time. */
	public long lockoutUntil;
	/** The lockout came from Gear 4 (shrunk and powerless) or Gear 5 (exhausted). */
	public boolean lockoutShrunk;
	/** The last move at this time (resting regen waits). */
	public long lastMoveAt;
	/** The last Gear change at this time (the change burst and its cooldown). */
	public long gearChangeAt;
	/** Tankman: damage stored by Absorb. */
	public float absorbed;
	/** A guard / stance (Balloon, Absorb, Brace) lasts until this time, and which ({@code LuffyMoves} id). */
	public long guardUntil;
	public String guardId = "";
	/** Free flight (Bounce Flight, Cloud Step) on. */
	public boolean flying;
	/** Eating the fruit: the scene started at this time (the client stretches the body). */
	public long eatAt;
	/** Move id -> game time it is ready again. */
	public Map<String, Long> readyAt = new HashMap<>();

	public LuffyState() {
	}

	public LuffyState copy() {
		return fromTag(toTag());
	}

	public CompoundTag toTag() {
		CompoundTag t = new CompoundTag();
		t.putBoolean("has_power", hasPower);
		t.putBoolean("ate", ateFruit);
		t.putInt("gear", gear);
		t.putFloat("stamina", stamina);
		t.putBoolean("armament", armament);
		t.putBoolean("observation", observation);
		t.putInt("g2u", gear2Uses);
		t.putInt("g3u", gear3Uses);
		t.putBoolean("g3", gear3);
		t.putBoolean("g4", gear4);
		t.putBoolean("g5", gear5);
		t.putLong("lock", lockoutUntil);
		t.putBoolean("lock_shrunk", lockoutShrunk);
		t.putLong("last_move", lastMoveAt);
		t.putLong("gear_at", gearChangeAt);
		t.putFloat("absorbed", absorbed);
		t.putLong("guard_until", guardUntil);
		t.putString("guard_id", guardId);
		t.putBoolean("flying", flying);
		t.putLong("eat_at", eatAt);
		CompoundTag cds = new CompoundTag();
		readyAt.forEach(cds::putLong);
		t.put("ready", cds);
		return t;
	}

	public static LuffyState fromTag(CompoundTag t) {
		LuffyState s = new LuffyState();
		s.hasPower = t.getBoolean("has_power");
		s.ateFruit = t.getBoolean("ate");
		s.gear = t.getInt("gear");
		s.stamina = t.contains("stamina") ? t.getFloat("stamina") : 100f;
		s.armament = t.getBoolean("armament");
		s.observation = t.getBoolean("observation");
		s.gear2Uses = t.getInt("g2u");
		s.gear3Uses = t.getInt("g3u");
		s.gear3 = t.getBoolean("g3");
		s.gear4 = t.getBoolean("g4");
		s.gear5 = t.getBoolean("g5");
		s.lockoutUntil = t.getLong("lock");
		s.lockoutShrunk = t.getBoolean("lock_shrunk");
		s.lastMoveAt = t.getLong("last_move");
		s.gearChangeAt = t.getLong("gear_at");
		s.absorbed = t.getFloat("absorbed");
		s.guardUntil = t.getLong("guard_until");
		s.guardId = t.getString("guard_id");
		s.flying = t.getBoolean("flying");
		s.eatAt = t.getLong("eat_at");
		CompoundTag cds = t.getCompound("ready");
		for (String k : cds.getAllKeys()) {
			s.readyAt.put(k, cds.getLong(k));
		}
		return s;
	}

	public static final Codec<LuffyState> CODEC = CompoundTag.CODEC.xmap(LuffyState::fromTag, LuffyState::toTag);
}
