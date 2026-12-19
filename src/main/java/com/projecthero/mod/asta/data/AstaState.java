package com.projecthero.mod.asta.data;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;

/**
 * v0.18.7 Asta (Black Clover): the whole power for one player in one attachment ({@code projecthero:asta_state}). Persistent,
 * {@code copyOnDeath}, synced to every client (the HUD, the forms' looks, the grimoire at his hip and the I page read it). Only
 * {@code Asta} and its helpers change it, always through {@link #copy()} then a save. Times are game times (0 = never / none).
 *
 * <p>v0.18.8 revamp: the training counter is gone; each form and sword has its own unlock flag and progress counter
 * ({@code AstaUnlocks}). A save from before ({@code rev} 0) is migrated as it loads: every sword he could already draw stays, and old
 * training at or past a v0.18.7 milestone grants that milestone's unlock.
 */
public final class AstaState {
	/** The save layout: 2 since the v0.18.8 unlock revamp. */
	public static final int REV = 2;

	public boolean hasPower;
	/** {@code AstaForm} ordinal: 0 Base, 1 Black Form (one wing), 2 evolved Black Form (two wings), 3 Devil Union. */
	public int form;
	/** When the form last changed (the change's burst of black). */
	public long formChangeAt;
	/**
	 * v0.18.10 transformation orb: the form he is turning into ({@code AstaForm} ordinal, -1 = none) and when the black sphere closed
	 * round him; it bursts {@code AstaConfig.ORB_TICKS} later and the form is his. {@link #orbAt} stays after the burst (the shockwave).
	 */
	public int orbForm = -1;
	public long orbAt;
	/** {@code AstaSword} ordinal: the sword drawn from the grimoire. */
	public int sword;
	/** 0..100: no mana, so every move runs on stamina. */
	public float stamina = 100f;
	/** v0.18.8 unlocks: the swords and the two Black forms (Devil Union is {@link #devilUnion}). */
	public boolean dweller, destroyer, katana, black, evolved;
	/** The Devil inside his heart was beaten: Devil Union is his. */
	public boolean devilUnion;
	/** v0.18.8 progress counters: magic cancelled with Demon-Slayer, kills, anti-magic hits, parries. */
	public int cancels, kills, antiMagic, parries;
	/** v0.18.8 progress clocks (ticks): time in the Black Form, time in the evolved Black Form. */
	public int blackTicks, evolvedTicks;
	/** v0.18.8: the parry window already counted toward the katana (its end time). */
	public long parryCounted;
	/** Unused since v0.18.8 (Devil Union lasts as long as his stamina); kept so an old save reads cleanly. */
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
		t.putInt("rev", REV);
		t.putBoolean("has_power", hasPower);
		t.putInt("form", form);
		t.putLong("form_change_at", formChangeAt);
		t.putInt("orb_form", orbForm);
		t.putLong("orb_at", orbAt);
		t.putInt("sword", sword);
		t.putFloat("stamina", stamina);
		t.putBoolean("dweller", dweller);
		t.putBoolean("destroyer", destroyer);
		t.putBoolean("katana", katana);
		t.putBoolean("black", black);
		t.putBoolean("evolved", evolved);
		t.putBoolean("devil_union", devilUnion);
		t.putInt("cancels", cancels);
		t.putInt("kills", kills);
		t.putInt("anti_magic", antiMagic);
		t.putInt("parries", parries);
		t.putInt("black_ticks", blackTicks);
		t.putInt("evolved_ticks", evolvedTicks);
		t.putLong("parry_counted", parryCounted);
		t.putLong("union_until", unionUntil);
		t.putLong("union_ready_at", unionReadyAt);
		t.putLong("heart_ready_at", heartReadyAt);
		t.putFloat("stored", stored);
		t.putLong("parry_until", parryUntil);
		t.putBoolean("flying", flying);
		t.putInt("combo_step", comboStep);
		t.putLong("combo_at", comboAt);
		t.putLong("parried_at", parriedAt);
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
		s.orbForm = t.contains("orb_form") ? Math.max(-1, Math.min(3, t.getInt("orb_form"))) : -1;
		s.orbAt = t.getLong("orb_at");
		s.sword = Math.max(0, Math.min(3, t.getInt("sword")));
		s.stamina = t.contains("stamina") ? t.getFloat("stamina") : 100f;
		s.dweller = t.getBoolean("dweller");
		s.destroyer = t.getBoolean("destroyer");
		s.katana = t.getBoolean("katana");
		s.black = t.getBoolean("black");
		s.evolved = t.getBoolean("evolved");
		s.devilUnion = t.getBoolean("devil_union");
		s.cancels = t.getInt("cancels");
		s.kills = t.getInt("kills");
		s.antiMagic = t.getInt("anti_magic");
		s.parries = t.getInt("parries");
		s.blackTicks = t.getInt("black_ticks");
		s.evolvedTicks = t.getInt("evolved_ticks");
		s.parryCounted = t.getLong("parry_counted");
		s.unionUntil = t.getLong("union_until");
		s.unionReadyAt = t.getLong("union_ready_at");
		s.heartReadyAt = t.getLong("heart_ready_at");
		s.stored = t.getFloat("stored");
		s.parryUntil = t.getLong("parry_until");
		s.flying = t.getBoolean("flying");
		s.comboStep = t.getInt("combo_step");
		s.comboAt = t.getLong("combo_at");
		s.parriedAt = t.getLong("parried_at");
		s.anim = t.getInt("anim");
		s.animAt = t.getLong("anim_at");
		CompoundTag cds = t.getCompound("ready_at");
		for (String k : cds.getAllKeys()) {
			s.readyAt.put(k, cds.getLong(k));
		}
		if (t.getInt("rev") < REV) {
			migrate(s, t);
		}
		return s;
	}

	/**
	 * A v0.18.7 save: he keeps everything. Every v0.18.7 Asta could draw Demon-Dweller and Demon-Destroyer; training at or past 150 had
	 * the Black Form, 300 the katana, 450 the evolved form and 700 the Inner Devil fight (its clock counts as done). Devil Union won brings
	 * everything before it. Public for the tests.
	 */
	public static void migrate(AstaState s, CompoundTag old) {
		if (!s.hasPower) {
			return;
		}
		int mastery = old.getInt("mastery");
		s.dweller = true;
		s.destroyer = true;
		s.black |= mastery >= 150 || s.devilUnion;
		s.katana |= mastery >= 300;
		s.evolved |= mastery >= 450 || s.devilUnion;
		if (mastery >= 700 || s.devilUnion) {
			s.evolvedTicks = Math.max(s.evolvedTicks, 30 * 60 * 20);
		}
		if (s.form == 3 && !s.devilUnion || s.form == 2 && !s.evolved || s.form == 1 && !s.black) {
			s.form = 0;
		}
		s.unionUntil = 0L;
	}

	public static final Codec<AstaState> CODEC = CompoundTag.CODEC.xmap(AstaState::fromTag, AstaState::toTag);
}
