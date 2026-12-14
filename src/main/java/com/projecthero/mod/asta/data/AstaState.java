package com.projecthero.mod.asta.data;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;

/**
 * v0.18.7 Asta (Black Clover): the whole power for one player in one attachment ({@code projecthero:asta_state}). Persistent,
 * {@code copyOnDeath}, synced to every client (the HUD, the forms' looks, the grimoire at his hip and the I page read it). Only
 * {@code Asta} and its helpers change it, always through {@link #copy()} then a save. Times are game times (0 = never / none).
 */
public final class AstaState {
	public boolean hasPower;
	/** {@code AstaForm} ordinal: 0 Base, 1 Black Form (one wing), 2 evolved Black Form (two wings), 3 Devil Union. */
	public int form;
	/** When the form last changed (the change's burst of black). */
	public long formChangeAt;
	/** {@code AstaSword} ordinal: the sword drawn from the grimoire. */
	public int sword;
	/** 0..100: no mana, so every move runs on stamina. */
	public float stamina = 100f;
	/** Training: sword hits and parries raise it. It unlocks the forms and the katana. */
	public int mastery;
	/** The Demon-Slayer Katana came out of the grimoire (at {@code AstaConfig.KATANA_MASTERY}). */
	public boolean katana;
	/** The Devil inside his heart was beaten: Devil Union is his. */
	public boolean devilUnion;
	/** Devil Union ends at this time (0 = not in it). */
	public long unionUntil;
	/** Devil Union can't be entered again until this time. */
	public long unionReadyAt;
	/** The Inner Devil fight can't be tried again until this time (a loss). */
	public long heartReadyAt;
	/** Demon-Dweller: magic soaked up, waiting to be fired back (0..{@code AstaConfig.STORED_MAX}). */
	public float stored;
	/** C: the parry window lasts until this time. */
	public long parryUntil;
	/** X (Black / Union): anti-magic flight is on. */
	public boolean flying;
	/** R: the combo step (1..3) of the last swing and when. */
	public int comboStep;
	public long comboAt;
	/** The last successful parry (the HUD flash). */
	public long parriedAt;
	/** The highest training milestone already announced (0 none, 1 partial, 2 katana, 3 full, 4 devil). */
	public int milestone;
	/** v0.18.7 rework: the body clip playing ({@code AstaAnim}) and when it started (every client draws it from these). */
	public int anim;
	public long animAt;
	/** Move id -> game time it is ready again. */
	public Map<String, Long> readyAt = new HashMap<>();

	public AstaState() {
	}

	public AstaState copy() {
		return fromTag(toTag());
	}

	public CompoundTag toTag() {
		CompoundTag t = new CompoundTag();
		t.putBoolean("has_power", hasPower);
		t.putInt("form", form);
		t.putLong("form_change_at", formChangeAt);
		t.putInt("sword", sword);
		t.putFloat("stamina", stamina);
		t.putInt("mastery", mastery);
		t.putBoolean("katana", katana);
		t.putBoolean("devil_union", devilUnion);
		t.putLong("union_until", unionUntil);
		t.putLong("union_ready_at", unionReadyAt);
		t.putLong("heart_ready_at", heartReadyAt);
		t.putFloat("stored", stored);
		t.putLong("parry_until", parryUntil);
		t.putBoolean("flying", flying);
		t.putInt("combo_step", comboStep);
		t.putLong("combo_at", comboAt);
		t.putLong("parried_at", parriedAt);
		t.putInt("milestone", milestone);
		t.putInt("anim", anim);
		t.putLong("anim_at", animAt);
		CompoundTag cds = new CompoundTag();
		readyAt.forEach(cds::putLong);
		t.put("ready_at", cds);
		return t;
	}

	public static AstaState fromTag(CompoundTag t) {
		AstaState s = new AstaState();
		s.hasPower = t.getBoolean("has_power");
		s.form = Math.max(0, Math.min(3, t.getInt("form")));
		s.formChangeAt = t.getLong("form_change_at");
		s.sword = Math.max(0, Math.min(3, t.getInt("sword")));
		s.stamina = t.contains("stamina") ? t.getFloat("stamina") : 100f;
		s.mastery = t.getInt("mastery");
		s.katana = t.getBoolean("katana");
		s.devilUnion = t.getBoolean("devil_union");
		s.unionUntil = t.getLong("union_until");
		s.unionReadyAt = t.getLong("union_ready_at");
		s.heartReadyAt = t.getLong("heart_ready_at");
		s.stored = t.getFloat("stored");
		s.parryUntil = t.getLong("parry_until");
		s.flying = t.getBoolean("flying");
		s.comboStep = t.getInt("combo_step");
		s.comboAt = t.getLong("combo_at");
		s.parriedAt = t.getLong("parried_at");
		s.milestone = t.getInt("milestone");
		s.anim = t.getInt("anim");
		s.animAt = t.getLong("anim_at");
		CompoundTag cds = t.getCompound("ready_at");
		for (String k : cds.getAllKeys()) {
			s.readyAt.put(k, cds.getLong(k));
		}
		return s;
	}

	public static final Codec<AstaState> CODEC = CompoundTag.CODEC.xmap(AstaState::fromTag, AstaState::toTag);
}
