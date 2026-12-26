package com.projecthero.mod.shangchi.data;

import java.util.HashMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;

/** v0.18.11 Shang-Chi: the power for one player (synced to everyone). Only {@code ShangChi} changes it. Times are game times (0 = none). */
public final class ShangState {
	public boolean hasPower;
	/** The Ten Rings are his (the temple master's prize). Without them: the martial artist's kit. */
	public boolean rings;
	/** The rings hold still: he is in the temple master's court. */
	public boolean sealed;
	/** H: the rings are on (else they are away, and he fights with his hands). */
	public boolean on = true;
	/** The heap his rings lie in ("" = nowhere): the dimension, and the spot. */
	public String pileIn = "";
	public double pileX, pileY, pileZ;
	/** What V makes (chosen on the Ring Wheel). */
	public String chosen = "stilts";
	/** Which cutscenes of the Temple Master's fight they have seen (a bit each): those can be skipped. */
	public int scenes;
	/** The body clip playing ({@code ShangAnim}) and since when. */
	public int anim;
	public long animAt;
	/** R: the last hit of the combo (1..4) and when. */
	public int comboStep;
	public long comboAt;
	/** Z held since (0 = no). */
	public long palmStart;
	/** C: the counter's window ends. */
	public long counterUntil;
	/** Shift+X: running through the air until. */
	public long stepsUntil;
	/** The last time he fought (his stance stays up a while after). */
	public long foughtAt;
	/** The one colour of his rings (0xRRGGBB, {@code RingColour}); kept when the power is lost. */
	public int ringColour = com.projecthero.mod.shangchi.RingColour.ORANGE;
	/** Move id -> game time it is ready again. */
	public Map<String, Long> readyAt = new HashMap<>();

	public ShangState copy() {
		return fromTag(toTag());
	}

	public CompoundTag toTag() {
		CompoundTag t = new CompoundTag();
		t.putBoolean("has_power", hasPower);
		t.putBoolean("rings", rings);
		t.putBoolean("sealed", sealed);
		t.putBoolean("on", on);
		if (!pileIn.isEmpty()) {
			t.putString("pile_in", pileIn);
			t.putDouble("pile_x", pileX);
			t.putDouble("pile_y", pileY);
			t.putDouble("pile_z", pileZ);
		}
		t.putString("chosen", chosen);
		t.putInt("scenes", scenes);
		t.putInt("anim", anim);
		t.putLong("anim_at", animAt);
		t.putInt("combo_step", comboStep);
		t.putLong("combo_at", comboAt);
		t.putLong("palm_start", palmStart);
		t.putLong("counter_until", counterUntil);
		t.putLong("steps_until", stepsUntil);
		t.putLong("fought_at", foughtAt);
		t.putInt("ring_colour", ringColour);
		CompoundTag cds = new CompoundTag();
		readyAt.forEach(cds::putLong);
		t.put("ready_at", cds);
		return t;
	}

	public static ShangState fromTag(CompoundTag t) {
		ShangState s = new ShangState();
		s.hasPower = t.getBoolean("has_power");
		s.rings = t.contains("rings") ? t.getBoolean("rings") : s.hasPower; // (from before the rings had to be won: he keeps them)
		s.sealed = t.getBoolean("sealed");
		s.on = !t.contains("on") || t.getBoolean("on");
		s.pileIn = t.getString("pile_in");
		s.pileX = t.getDouble("pile_x");
		s.pileY = t.getDouble("pile_y");
		s.pileZ = t.getDouble("pile_z");
		if (t.contains("chosen")) {
			s.chosen = t.getString("chosen");
		}
		s.scenes = t.getInt("scenes");
		s.anim = t.getInt("anim");
		s.animAt = t.getLong("anim_at");
		s.comboStep = t.getInt("combo_step");
		s.comboAt = t.getLong("combo_at");
		s.palmStart = t.getLong("palm_start");
		s.counterUntil = t.getLong("counter_until");
		s.stepsUntil = t.getLong("steps_until");
		s.foughtAt = t.getLong("fought_at");
		if (t.contains("ring_colour")) {
			s.ringColour = t.getInt("ring_colour") & 0xFFFFFF;
		}
		CompoundTag cds = t.getCompound("ready_at");
		for (String k : cds.getAllKeys()) {
			s.readyAt.put(k, cds.getLong(k));
		}
		return s;
	}

	public static final Codec<ShangState> CODEC = CompoundTag.CODEC.xmap(ShangState::fromTag, ShangState::toTag);
}
