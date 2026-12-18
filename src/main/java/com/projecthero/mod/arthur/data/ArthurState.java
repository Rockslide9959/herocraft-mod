package com.projecthero.mod.arthur.data;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;

/**
 * v0.18.2 Arthur Pendragon: the whole power for one player in one attachment ({@code projecthero:arthur_state}): persistent,
 * {@code copyOnDeath} and synced to every client (the HUD, the suit, Excalibur's Invisible Air look and the beams read it). Only
 * {@code Arthur} and its helpers change it. Mana and Resolve tick in place on the server and are re-sent every few ticks; the rest is
 * saved through a {@link #copy()} at once. Times are game times (0 = never / none). Stored as a compound tag (more fields than a
 * record codec group takes).
 */
public final class ArthurState {
	public boolean hasPower;
	/** v0.18.5: H -- he is in the Arthur Pendragon form (the knight's skin and waist cloth; the moves need it). */
	public boolean form;
	/** v0.18.5: when the form last changed (the armour-forming / dissolving transform plays from here; 0 = never). */
	public long formChangeAt;
	/**
	 * v0.18.7 (user: "the player can just toggle the Arthur armour by pressing N"): the Arthur uniform (the knight's armour and waist
	 * cloth drawn over the player's own skin) is switched off. Off, the form keeps the player's own look and they may wear armour; on,
	 * armour can't be worn in the form ({@code TransformArmourLock}). The uniform gives no armour or resistance either way: the form does.
	 * A preference, so it survives revoking and re-granting the power. Saved under the earlier "skin_hidden" key (hidden = off).
	 */
	public boolean uniformOff;
	/**
	 * v0.18.7 Fate unlock order (user's pick): {@link #CALIBURN} (the Sword in the Stone's sword, a limited kit) -> {@link #BROKEN} (it
	 * shattered at 5 Seals; he carries the fragments) -> {@link #EXCALIBUR} (the Lady of the Lake's gift, the full kit) -> {@link #AVALON}
	 * (the first Full Release: the scabbard). Saves from before v0.18.7 have no stage: they load as Excalibur, so nothing breaks.
	 */
	public int swordStage = EXCALIBUR;
	/** v0.18.7: the Lady of the Lake's hand gives Excalibur at this time (0 = none due; the sword isn't handed over before it). */
	public long swordDueAt;
	/** v0.18.7 Avalon: the next killing blow it can turn aside is ready at this time (0 = ready). */
	public long avalonReadyAt;
	/** v0.18.7 Avalon: untouchable until this time, after it turned a killing blow aside. */
	public long untouchableUntil;
	/** 0..100. */
	public float mana;
	/** 0..13 open seals. */
	public int seals;
	/** Resolve toward the next seal. */
	public float resolve;
	/** The big fight lasts until this time (0 / past = no big fight). */
	public long fightUntil;
	/** When the seal count last changed (the HUD's flash). */
	public long sealChangeAt;
	/** V: Invisible Air is on. */
	public boolean air;
	/** Strike Air released the wind: it can't be raised until this time. */
	public long airReleasedUntil;
	/** Shift+C: Mana Burst lasts until this time. */
	public long burstUntil;
	/** G: the counter stance lasts until this time. */
	public long counterUntil;
	/** Z: Rhongomyniad charging since (0 = no). */
	public long lanceStart;
	/** Z: Rhongomyniad firing since (0 = no). */
	public long lanceFireStart;
	/** Shift+Z: Excalibur charging since (0 = no). */
	public long excaliburStart;
	/** Shift+Z: Excalibur firing since (0 = no). */
	public long excaliburFireStart;
	/** The open seals when Excalibur was fired (its width / Full Release). */
	public int excaliburSeals;
	/** C: the Red Dragon charging since (0 = no). */
	public long dragonStart;
	/** Shift+X: Dazzling Journey's glide until this time. */
	public long journeyUntil;
	/** Shift+G: the smash is waiting to land. */
	public boolean smashing;
	/** Instinct: the next free sidestep is ready at this time. */
	public long dodgeReadyAt;
	/** Instinct: last warning time (the HUD flash). */
	public long warnAt;
	/** R: the step of the combo the last slash was (1..3) and when. */
	public int comboStep;
	public long comboAt;
	/** v0.18.5 right click: raw damage the held guard has taken (it breaks at 30), and until when it is broken. */
	public float guardDamage;
	public long guardBrokenUntil;
	/** v0.18.5 Shift+R: Wind Blade charges, and when the next one comes back (0 = full). */
	public int windCharges = 2;
	public long windChargeAt;
	/** v0.18.5 Shift+G: Giant-Slayer winding up since (0 = no). */
	public long giantStart;
	/** v0.18.5: the highest seal milestone already announced (3 / 5 / 7 / 10 / 13; 0 = none). */
	public int milestone;
	/** Move id -> game time it is ready again. */
	public Map<String, Long> abilityReadyAt = new HashMap<>();

	public static final int CALIBURN = 0, BROKEN = 1, EXCALIBUR = 2, AVALON = 3;

	public ArthurState() {
	}

	public ArthurState copy() {
		return fromTag(toTag());
	}

	public CompoundTag toTag() {
		CompoundTag t = new CompoundTag();
		t.putBoolean("has_power", hasPower);
		t.putBoolean("form", form);
		t.putLong("form_change_at", formChangeAt);
		t.putBoolean("skin_hidden", uniformOff); // the v0.18.7 "skin hidden" key: hidden then = the uniform off now
		t.putInt("sword_stage", swordStage);
		t.putLong("sword_due_at", swordDueAt);
		t.putLong("avalon_ready_at", avalonReadyAt);
		t.putLong("untouchable_until", untouchableUntil);
		t.putFloat("mana", mana);
		t.putInt("seals", seals);
		t.putFloat("resolve", resolve);
		t.putLong("fight_until", fightUntil);
		t.putLong("seal_change_at", sealChangeAt);
		t.putBoolean("air", air);
		t.putLong("air_released_until", airReleasedUntil);
		t.putLong("burst_until", burstUntil);
		t.putLong("counter_until", counterUntil);
		t.putLong("lance_start", lanceStart);
		t.putLong("lance_fire_start", lanceFireStart);
		t.putLong("excalibur_start", excaliburStart);
		t.putLong("excalibur_fire_start", excaliburFireStart);
		t.putInt("excalibur_seals", excaliburSeals);
		t.putLong("dragon_start", dragonStart);
		t.putLong("journey_until", journeyUntil);
		t.putBoolean("smashing", smashing);
		t.putLong("dodge_ready_at", dodgeReadyAt);
		t.putLong("warn_at", warnAt);
		t.putInt("combo_step", comboStep);
		t.putLong("combo_at", comboAt);
		t.putFloat("guard_damage", guardDamage);
		t.putLong("guard_broken_until", guardBrokenUntil);
		t.putInt("wind_charges", windCharges);
		t.putLong("wind_charge_at", windChargeAt);
		t.putLong("giant_start", giantStart);
		t.putInt("milestone", milestone);
		CompoundTag cds = new CompoundTag();
		abilityReadyAt.forEach(cds::putLong);
		t.put("ability_ready_at", cds);
		return t;
	}

	public static ArthurState fromTag(CompoundTag t) {
		ArthurState s = new ArthurState();
		s.hasPower = t.getBoolean("has_power");
		s.form = t.getBoolean("form");
		s.formChangeAt = t.getLong("form_change_at");
		s.uniformOff = t.getBoolean("skin_hidden");
		s.swordStage = t.contains("sword_stage") ? Math.max(CALIBURN, Math.min(AVALON, t.getInt("sword_stage"))) : EXCALIBUR; // v0.18.7: old saves keep Excalibur
		s.swordDueAt = t.getLong("sword_due_at");
		s.avalonReadyAt = t.getLong("avalon_ready_at");
		s.untouchableUntil = t.getLong("untouchable_until");
		s.mana = t.getFloat("mana");
		s.seals = t.getInt("seals");
		s.resolve = t.getFloat("resolve");
		s.fightUntil = t.getLong("fight_until");
		s.sealChangeAt = t.getLong("seal_change_at");
		s.air = t.getBoolean("air");
		s.airReleasedUntil = t.getLong("air_released_until");
		s.burstUntil = t.getLong("burst_until");
		s.counterUntil = t.getLong("counter_until");
		s.lanceStart = t.getLong("lance_start");
		s.lanceFireStart = t.getLong("lance_fire_start");
		s.excaliburStart = t.getLong("excalibur_start");
		s.excaliburFireStart = t.getLong("excalibur_fire_start");
		s.excaliburSeals = t.getInt("excalibur_seals");
		s.dragonStart = t.getLong("dragon_start");
		s.journeyUntil = t.getLong("journey_until");
		s.smashing = t.getBoolean("smashing");
		s.dodgeReadyAt = t.getLong("dodge_ready_at");
		s.warnAt = t.getLong("warn_at");
		s.comboStep = t.getInt("combo_step");
		s.comboAt = t.getLong("combo_at");
		s.guardDamage = t.getFloat("guard_damage");
		s.guardBrokenUntil = t.getLong("guard_broken_until");
		s.windCharges = t.contains("wind_charges") ? t.getInt("wind_charges") : 2;
		s.windChargeAt = t.getLong("wind_charge_at");
		s.giantStart = t.getLong("giant_start");
		s.milestone = t.getInt("milestone");
		CompoundTag cds = t.getCompound("ability_ready_at");
		for (String k : cds.getAllKeys()) {
			s.abilityReadyAt.put(k, cds.getLong(k));
		}
		return s;
	}

	public static final Codec<ArthurState> CODEC = CompoundTag.CODEC.xmap(ArthurState::fromTag, ArthurState::toTag);
}
