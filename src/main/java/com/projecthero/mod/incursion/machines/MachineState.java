package com.projecthero.mod.incursion.machines;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** v0.18.11: the two machines of one Incursion, as saved in {@code IncursionState}: where each is, and how the defence stands. */
public final class MachineState {
	/** Where a machine is: in the laboratory, on somebody's back, lying about, set up at home or on the other Earth, in his hands, broken. */
	public static final int LAB = 0, CARRIED = 1, LIES = 2, HOME = 3, THERE = 4, STOLEN = 5, BROKEN = 6;
	public final int[] where = { LAB, LAB}, wait = new int[2];
	public final BlockPos[] at = { BlockPos.ZERO, BlockPos.ZERO };
	/** Does a lying one lie on the other Earth? */
	public final boolean[] there = new boolean[2];
	/** The alarm has gone off once. */
	public boolean alarmed;
	/** Both machines are gone for this Incursion. */
	public boolean lost;
	/** Ticks the two still have to run; 0 = they don't. And how long they have. */
	public int left, ran;
	/** On which side Doom is (0 at home, 1 on the other Earth), -1 = he hasn't noticed. */
	public int doom = -1;
	/** Are the attackers of a side beaten, how near a side's machine is to breaking, and how much is left of Doom and the three (0..1). */
	public final boolean[] beaten = new boolean[2];
	public final int[] breaking = new int[2];
	public final float[] health = { 1, 1, 1, 1 };

	public boolean running() {
		return left > 0;
	}

	/** The machine set up on {@code side}, or -1. */
	public int on(int side) {
		for (int i = 0; i < 2; i++) {
			if (where[i] == HOME + side) {
				return i;
			}
		}
		return -1;
	}

	public void reset() {
		for (int i = 0; i < 2; i++) {
			where[i] = LAB;
			wait[i] = breaking[i] = 0;
			at[i] = BlockPos.ZERO;
			there[i] = beaten[i] = false;
		}
		java.util.Arrays.fill(health, 1);
		alarmed = lost = false;
		left = ran = 0;
		doom = -1;
	}

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putIntArray("Where", where);
		t.putIntArray("Wait", wait);
		t.putLongArray("At", new long[] { at[0].asLong(), at[1].asLong() });
		t.putIntArray("There", new int[] { there[0] ? 1 : 0, there[1] ? 1 : 0 });
		t.putBoolean("Alarmed", alarmed);
		t.putBoolean("Lost", lost);
		t.putInt("Left", left);
		t.putInt("Ran", ran);
		t.putInt("Doom", doom);
		t.putIntArray("Beaten", new int[] { beaten[0] ? 1 : 0, beaten[1] ? 1 : 0 });
		t.putIntArray("Breaking", breaking);
		t.putIntArray("Health", new int[] { (int) (health[0] * 1000), (int) (health[1] * 1000), (int) (health[2] * 1000), (int) (health[3] * 1000) });
		return t;
	}

	public void load(CompoundTag t) {
		reset();
		int[] w = t.getIntArray("Where"), n = t.getIntArray("Wait"), e = t.getIntArray("There"), b = t.getIntArray("Beaten"), k = t.getIntArray("Breaking"), h = t.getIntArray("Health");
		long[] p = t.getLongArray("At");
		if (w.length < 2 || n.length < 2 || e.length < 2 || b.length < 2 || k.length < 2 || h.length < 4 || p.length < 2) {
			return;
		}
		for (int i = 0; i < 2; i++) {
			// nobody carries anything after a restart: back to where it was stolen
			where[i] = w[i] == CARRIED || w[i] == STOLEN || w[i] < 0 || w[i] > BROKEN ? LAB : w[i];
			wait[i] = n[i];
			at[i] = BlockPos.of(p[i]);
			there[i] = e[i] == 1;
			beaten[i] = b[i] == 1;
			breaking[i] = k[i];
		}
		for (int i = 0; i < 4; i++) {
			health[i] = h[i] / 1000f;
		}
		alarmed = t.getBoolean("Alarmed");
		lost = t.getBoolean("Lost");
		left = t.getInt("Left");
		ran = t.getInt("Ran");
		doom = Math.max(-1, Math.min(1, t.getInt("Doom")));
		if (left > 0 && (on(0) < 0 || on(1) < 0)) {
			left = 0;
		}
	}
}
