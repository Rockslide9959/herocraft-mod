package com.projecthero.mod.viltrumitepower.data;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;

/** v0.18.11 the Viltrumite power of one player (synced to everyone). Only {@code ViltrumitePower} changes it. Times are game times (0 = none). */
public final class VpState {
	public boolean hasPower, flying, relentless;
	/** The awakening runs since (0 = no). */
	public long awakenAt;
	public float momentum;
	public int anim;
	public long animAt;
	/** Who he carries, or -1. */
	public int heldId = -1;
	/** C held since. */
	public long braceAt;
	public long foughtAt, lastStandUntil;
	public Map<String, Long> readyAt = new HashMap<>();

	public VpState copy() {
		return fromTag(toTag());
	}

	public CompoundTag toTag() {
		CompoundTag t = new CompoundTag();
		t.putBoolean("has_power", hasPower);
		t.putBoolean("flying", flying);
		t.putBoolean("relentless", relentless);
		t.putLong("awaken_at", awakenAt);
		t.putFloat("momentum", momentum);
		t.putInt("anim", anim);
		t.putLong("anim_at", animAt);
		t.putInt("held_id", heldId);
		t.putLong("brace_at", braceAt);
		t.putLong("fought_at", foughtAt);
		t.putLong("last_stand_until", lastStandUntil);
		CompoundTag cds = new CompoundTag();
		readyAt.forEach(cds::putLong);
		t.put("ready_at", cds);
		return t;
	}

	public static VpState fromTag(CompoundTag t) {
		VpState s = new VpState();
		s.hasPower = t.getBoolean("has_power");
		s.flying = t.getBoolean("flying");
		s.relentless = t.getBoolean("relentless");
		s.awakenAt = t.getLong("awaken_at");
		s.momentum = t.getFloat("momentum");
		s.anim = t.getInt("anim");
		s.animAt = t.getLong("anim_at");
		s.heldId = t.contains("held_id") ? t.getInt("held_id") : -1;
		s.braceAt = t.getLong("brace_at");
		s.foughtAt = t.getLong("fought_at");
		s.lastStandUntil = t.getLong("last_stand_until");
		CompoundTag cds = t.getCompound("ready_at");
		for (String k : cds.getAllKeys()) {
			s.readyAt.put(k, cds.getLong(k));
		}
		return s;
	}

	public static final Codec<VpState> CODEC = CompoundTag.CODEC.xmap(VpState::fromTag, VpState::toTag);
}
