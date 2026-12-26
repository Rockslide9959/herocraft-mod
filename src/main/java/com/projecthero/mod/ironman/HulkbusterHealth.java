package com.projecthero.mod.ironman;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.item.ModDataComponents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11 (user: "each part of the armour have a health bar and the sum of the healthbars make up its entire integrity"): the six parts'
 * health of both Hulkbusters, I ({@code mark_8}) and V2 ({@code hulkbuster_2}).
 *
 * <p>What each part has lost is kept on the CHESTPLATE ({@link ModDataComponents#HULKBUSTER_PARTS}: six amounts and the mask of broken
 * parts), so it goes wherever the suit goes. The suit's integrity is always their sum: whoever writes an integrity
 * ({@link IronManEnergy#setIntegrity}, {@link IronManEnergy#stampStack}, a parked suit) has the parts follow it ({@link #follow}), and a hit
 * or a new part changes the parts and has the integrity follow them ({@link #commit}). {@link #read} settles any difference that is left
 * (an old save, a suit written on one side only): a loss is spread over what is left, a repair goes to the chest first and then to every
 * part alike.
 *
 * <p>A part is broken once it has nothing left, and works again when repairs have brought it back to {@link #WORKS_AT}. The Hulkbuster I
 * also keeps {@link ModDataComponents#HULKBUSTER_PIECES} in step (broken, and which limbs are off it in a swap).
 */
public final class HulkbusterHealth {
	public static final int HEAD = 0, TORSO = 1, LARM = 2, RARM = 3, LLEG = 4, RLEG = 5, COUNT = 6;
	/** A broken part works again once repairs have brought it back this far. */
	public static final float WORKS_AT = 0.25f;
	/** A new part from Veronica comes with this much of its own health (she flies the light spares). */
	public static final float SPARE = 0.5f;
	/** The Hulkbuster I's 1500 and the V2's 2600, shared out: head, chest, left / right arm, left / right leg. */
	private static final float[] POOL_1 = { 180f, 480f, 210f, 210f, 210f, 210f }, POOL_2 = { 250f, 750f, 400f, 400f, 400f, 400f };
	private static final float EPS = 0.02f;

	private HulkbusterHealth() {
	}

	/** Is this one of the two suits with parts? */
	public static boolean has(String suitId) {
		return HulkbusterParts.SUIT_ID.equals(suitId) || HulkbusterPlates.SUIT.equals(suitId);
	}

	/** What each part can take. Never changed by anybody. */
	public static float[] pool(String suitId) {
		return HulkbusterParts.SUIT_ID.equals(suitId) ? POOL_1 : POOL_2;
	}

	// ======================================================================== one reading

	/** The six parts of one suit: what each has lost, and which are broken. */
	public record State(String suit, float[] damage, int broken) {
		public float max(int part) {
			return pool(suit)[part];
		}

		/** Health left, in points. */
		public float left(int part) {
			return Math.max(0f, max(part) - damage[part]);
		}

		/** Health left, 0..1. A broken part under repair is above 0 and still {@link #gone}. */
		public float health(int part) {
			return Mth.clamp(left(part) / max(part), 0f, 1f);
		}

		public boolean gone(int part) {
			return (broken & 1 << part) != 0;
		}

		/** The suit's integrity. */
		public float sum() {
			float s = 0f;
			for (int i = 0; i < COUNT; i++) {
				s += left(i);
			}
			return s;
		}

		public float max() {
			return total(pool(suit));
		}

		public int arms() {
			return (gone(LARM) ? 0 : 1) + (gone(RARM) ? 0 : 1);
		}

		public int legs() {
			return (gone(LLEG) ? 0 : 1) + (gone(RLEG) ? 0 : 1);
		}
	}

	public static State whole(String suit) {
		return new State(suit, new float[COUNT], 0);
	}

	private static float total(float[] a) {
		float s = 0f;
		for (float f : a) {
			s += f;
		}
		return s;
	}

	// ======================================================================== wear and repair (each returns a new reading)

	/**
	 * A hit of {@code amount} on the parts by {@code weights}. What a part can't take goes to the chest, and what the chest can't take over the
	 * rest by what they have left.
	 */
	public static State strike(State s, float[] weights, float amount) {
		float[] d = s.damage.clone(), pool = pool(s.suit);
		float rest = Math.max(0f, amount);
		float all = total(weights);
		if (all > 0f) {
			float over = 0f;
			for (int i = 0; i < COUNT; i++) {
				float part = rest * weights[i] / all, take = Math.min(part, pool[i] - d[i]);
				d[i] += take;
				over += part - take;
			}
			rest = over;
			float chest = Math.min(rest, pool[TORSO] - d[TORSO]);
			d[TORSO] += chest;
			rest -= chest;
		}
		if (rest > 1.0e-4f) {
			spread(d, pool, rest);
		}
		return new State(s.suit, d, breaks(d, pool, s.broken));
	}

	/** All of it on one part. */
	public static State strike(State s, int part, float amount) {
		float[] w = new float[COUNT];
		w[part] = 1f;
		return strike(s, w, amount);
	}

	/** {@code amount} over all the parts, by what each has left. */
	private static void spread(float[] d, float[] pool, float amount) {
		float left = total(pool) - total(d);
		if (left <= 0f) {
			return;
		}
		float k = Math.min(1f, amount / left);
		for (int i = 0; i < COUNT; i++) {
			d[i] += (pool[i] - d[i]) * k;
		}
	}

	private static int breaks(float[] d, float[] pool, int broken) {
		for (int i = 0; i < COUNT; i++) {
			if (d[i] >= pool[i] - 0.05f) {
				broken |= 1 << i;
			}
		}
		return broken;
	}

	/**
	 * A repair of {@code amount} for no part in particular (a platform, the Gantry, iron): a broken chest first, until it works again, then
	 * every part by what it has lost. A limb that is off the suit ({@code missing}) waits until the rest is whole.
	 */
	public static State heal(State s, float amount, int missing) {
		float[] d = s.damage.clone(), pool = pool(s.suit);
		float rest = Math.max(0f, amount);
		if (s.gone(TORSO)) {
			float need = Math.min(rest, Math.max(0f, d[TORSO] - pool[TORSO] * (1f - WORKS_AT)));
			d[TORSO] -= need;
			rest -= need;
		}
		for (int pass = 0; pass < 2 && rest > 0f; pass++) {
			float lost = 0f;
			for (int i = 0; i < COUNT; i++) {
				lost += pass == 0 && (missing & 1 << i) != 0 ? 0f : d[i];
			}
			if (lost <= 0f) {
				continue;
			}
			float k = Math.min(1f, rest / lost);
			for (int i = 0; i < COUNT; i++) {
				if (pass == 1 || (missing & 1 << i) == 0) {
					rest -= d[i] * k;
					d[i] = k >= 1f ? 0f : d[i] * (1f - k);
				}
			}
		}
		return new State(s.suit, d, works(d, pool, s.broken));
	}

	/** {@code part} back to at least {@code fraction} of its health, and working. */
	public static State fit(State s, int part, float fraction) {
		float[] d = s.damage.clone();
		d[part] = Math.min(d[part], s.max(part) * (1f - fraction));
		return new State(s.suit, d, s.broken & ~(1 << part));
	}

	private static int works(float[] d, float[] pool, int broken) {
		for (int i = 0; i < COUNT; i++) {
			if (d[i] <= pool[i] * (1f - WORKS_AT) + 0.01f) {
				broken &= ~(1 << i);
			}
		}
		return broken;
	}

	// ======================================================================== on the chestplate

	/** The parts of the suit whose chestplate is {@code chest} and which has {@code integrity} left (worn, parked or racked; both sides). */
	public static State read(String suit, ItemStack chest, float integrity) {
		float[] pool = pool(suit);
		float max = total(pool), lost = Mth.clamp(max - integrity, 0f, max);
		if (chest == null || chest.isEmpty()) {
			return lost <= EPS ? whole(suit) : strike(whole(suit), new float[COUNT], lost);
		}
		List<Float> v = chest.get(ModDataComponents.HULKBUSTER_PARTS);
		if (v == null || v.size() <= COUNT) {
			return old(suit, chest, lost);
		}
		float[] d = new float[COUNT];
		for (int i = 0; i < COUNT; i++) {
			d[i] = Mth.clamp(v.get(i), 0f, pool[i]);
		}
		State s = new State(suit, d, breaks(d, pool, Math.round(v.get(COUNT)) & 0x3F));
		float had = total(d);
		if (lost > had + EPS) {
			return strike(s, new float[COUNT], lost - had);
		}
		return lost < had - EPS ? heal(s, had - lost, HulkbusterParts.missingPieces(chest)) : s;
	}

	/**
	 * A suit from before the parts had health: what it has lost is the broken parts' first (they stay broken until a repair), the rest is
	 * shared out by the parts' size.
	 */
	private static State old(String suit, ItemStack chest, float lost) {
		int broken = HulkbusterParts.SUIT_ID.equals(suit) ? HulkbusterParts.brokenPieces(chest) : 0;
		State s = whole(suit);
		if (broken != 0 && lost > EPS) {
			float[] w = new float[COUNT];
			float room = 0f;
			for (int i = 0; i < COUNT; i++) {
				w[i] = (broken & 1 << i) != 0 ? s.max(i) : 0f;
				room += w[i];
			}
			float now = Math.min(lost, room);
			s = strike(s, w, now);
			lost -= now;
		}
		if (lost > EPS) {
			s = strike(s, new float[COUNT], lost);
		}
		return new State(suit, s.damage, s.broken | broken);
	}

	/** Keep {@code s} on its chestplate. {@code missing} = the Hulkbuster I's limbs that are off it. */
	public static void write(ItemStack chest, State s, int missing) {
		if (chest == null || chest.isEmpty()) {
			return;
		}
		if (s.broken == 0 && total(s.damage) < EPS) {
			if (chest.has(ModDataComponents.HULKBUSTER_PARTS)) {
				chest.remove(ModDataComponents.HULKBUSTER_PARTS);
			}
		} else {
			List<Float> v = new ArrayList<>(COUNT + 1);
			for (float f : s.damage) {
				v.add(f);
			}
			v.add((float) s.broken);
			if (!v.equals(chest.get(ModDataComponents.HULKBUSTER_PARTS))) {
				chest.set(ModDataComponents.HULKBUSTER_PARTS, List.copyOf(v));
			}
		}
		if (HulkbusterParts.SUIT_ID.equals(s.suit)) {
			HulkbusterParts.setPieces(chest, s.broken, missing & s.broken);
		}
		if (!s.gone(TORSO) && chest.has(ModDataComponents.HULKBUSTER_CORE)) {
			chest.remove(ModDataComponents.HULKBUSTER_CORE); // the reactor has its housing again
		}
	}

	public static void write(ItemStack chest, State s) {
		write(chest, s, HulkbusterParts.missingPieces(chest));
	}

	/** Is {@code chest} the chestplate of a suit with parts? Its suit, or null. */
	public static String suitOf(ItemStack chest) {
		return chest != null && chest.getItem() instanceof IronManArmorItem a && a.getType() == net.minecraft.world.item.ArmorItem.Type.CHESTPLATE
				&& has(a.suitId()) ? a.suitId() : null;
	}

	/** Somebody has just given the suit {@code integrity}: its parts follow, wherever the chestplate is. True if they changed. */
	public static boolean follow(ItemStack chest, float integrity) {
		String suit = suitOf(chest);
		if (suit == null) {
			return false;
		}
		List<Float> was = chest.get(ModDataComponents.HULKBUSTER_PARTS);
		write(chest, read(suit, chest, integrity));
		return !java.util.Objects.equals(was, chest.get(ModDataComponents.HULKBUSTER_PARTS));
	}

	/** A parked suit is hit for {@code amount} on the parts by {@code weights}. False if {@code chest} is no Hulkbuster's. */
	public static boolean struck(ItemStack chest, float integrity, float amount, float[] weights) {
		String suit = suitOf(chest);
		if (suit == null) {
			return false;
		}
		write(chest, strike(read(suit, chest, integrity), weights, amount));
		return true;
	}

	// ======================================================================== worn

	/** The Hulkbuster {@code p} wears whole, or null (both sides). */
	public static String worn(Player p) {
		return p == null ? null : IronManArmor.wearingFullSuit(p, HulkbusterParts.SUIT_ID) ? HulkbusterParts.SUIT_ID
				: IronManArmor.wearingFullSuit(p, HulkbusterPlates.SUIT) ? HulkbusterPlates.SUIT : null;
	}

	/** Its parts, or null when {@code p} wears neither (both sides). */
	public static State of(Player p) {
		String suit = worn(p);
		return suit == null ? null : of(p, suit);
	}

	/** The same, already knowing which one it is. */
	public static State of(Player p, String suit) {
		TonyStarkState s = p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		Float v = s == null ? null : s.suitIntegrity.get(suit);
		return read(suit, p.getItemBySlot(EquipmentSlot.CHEST), v == null ? IronManEnergy.maxIntegrity(suit) : v);
	}

	/** The worn suit's parts are now {@code s}: onto the chestplate, and the integrity is their sum. */
	public static void commit(ServerPlayer p, State s, int missing) {
		write(p.getItemBySlot(EquipmentSlot.CHEST), s, missing);
		float sum = s.sum();
		IronManEnergy.putIntegrity(p, s.suit, sum < 0.05f ? 0f : sum);
	}

	public static void commit(ServerPlayer p, State s) {
		commit(p, s, HulkbusterParts.missingPieces(p.getItemBySlot(EquipmentSlot.CHEST)));
	}

	// ======================================================================== the emergency patch

	/** Three charges on an emptied Hulkbuster I: {@code amount} on its chest and two other broken parts, enough for each to work. */
	public static State patch(State s, float amount, RandomSource rnd) {
		float before = s.sum();
		List<Integer> broken = new ArrayList<>();
		for (int i = 0; i < COUNT; i++) {
			if (s.gone(i) && i != TORSO) {
				broken.add(i);
			}
		}
		int[] fix = new int[Math.min(2, broken.size()) + 1];
		fix[0] = TORSO;
		for (int i = 1; i < fix.length; i++) {
			fix[i] = broken.remove(rnd.nextInt(broken.size()));
		}
		for (int part : fix) {
			s = fit(s, part, WORKS_AT);
		}
		float rest = amount - (s.sum() - before);
		return rest > 0f ? raise(s, fix, rest) : s;
	}

	private static State raise(State s, int[] parts, float amount) {
		float[] d = s.damage.clone();
		float lost = 0f;
		for (int i : parts) {
			lost += d[i];
		}
		float k = lost <= 0f ? 0f : Math.min(1f, amount / lost);
		for (int i : parts) {
			d[i] *= 1f - k;
		}
		return new State(s.suit, d, s.broken);
	}
}
