package com.projecthero.mod.ironman;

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
 * The damage of both Hulkbusters, I ({@code mark_8}) and V2 ({@code hulkbuster_2}): ONE pool, the suit's integrity, and which of its six
 * parts are broken. The parts have no health of their own: for every {@link #STEP} (15%) of the pool a hit takes, one more breaks.
 *
 * <p>v0.18.11: for a while each part had its own health and the hits landed where they struck; the user tried it ("it still seems like the
 * head and kinda the chest get mainly targetted") and chose the old system again. What is different from before: WHICH part breaks is random
 * ({@link #RANDOM_PART}), not where the hit landed.
 *
 * <p>The broken parts are kept on the CHESTPLATE ({@link ModDataComponents#HULKBUSTER_PIECES}), so they go wherever the suit goes; the
 * integrity is kept where every suit's is. A broken part works again when Veronica brings a new one, or once the suit is repaired in full.
 * Suits from the days of the part health ({@link ModDataComponents#HULKBUSTER_PARTS}) are read by {@link #fromPartHealth}.
 */
public final class HulkbusterHealth {
	public static final int HEAD = 0, TORSO = 1, LARM = 2, RARM = 3, LLEG = 4, RLEG = 5, COUNT = 6;
	/** One more part breaks for every this share of the suit's integrity lost: the sixth at 10% left. */
	public static final float STEP = 0.15f;
	/** Which part breaks: any that still works (true), or the one the hit struck (false, as it was up to v0.18.10). */
	public static final boolean RANDOM_PART = true;
	/** A new part from Veronica gives the suit this share of its integrity back, but never past {@link #POD_HEAL_CAP}. */
	public static final float POD_HEAL = 0.10f, POD_HEAL_CAP = 0.55f;
	/** This close to the full integrity a suit is whole, and so is every part. */
	private static final float WHOLE = 0.5f;

	private HulkbusterHealth() {
	}

	/** Is this one of the two suits with parts? */
	public static boolean has(String suitId) {
		return HulkbusterParts.SUIT_ID.equals(suitId) || HulkbusterPlates.SUIT.equals(suitId);
	}

	/**
	 * v0.18.11 (user: "make it so that you cant use suit repairs when in the hulkbuster armour"): no kit and no iron while any piece of either
	 * Hulkbuster is on you. Says so and returns true. Veronica's parts are the field repair.
	 */
	public static boolean refusesRepairs(ServerPlayer p) {
		if (!HulkbusterInnerSuit.wearingOuter(p)) {
			return false;
		}
		p.displayClientMessage(noRepairs(), true);
		return true;
	}

	public static net.minecraft.network.chat.Component noRepairs() {
		return net.minecraft.network.chat.Component.translatable("message.projecthero.ironman.hulkbuster_no_repairs").withStyle(net.minecraft.ChatFormatting.RED);
	}

	// ======================================================================== one reading

	/** One suit: what it has left, and which of its parts are broken. */
	public record State(String suit, float integrity, int broken) {
		public float max() {
			return IronManEnergy.maxIntegrity(suit);
		}

		/** The suit's integrity, 0..1. */
		public float fraction() {
			return Mth.clamp(integrity / Math.max(1f, max()), 0f, 1f);
		}

		public boolean gone(int part) {
			return (broken & 1 << part) != 0;
		}

		public int arms() {
			return (gone(LARM) ? 0 : 1) + (gone(RARM) ? 0 : 1);
		}

		public int legs() {
			return (gone(LLEG) ? 0 : 1) + (gone(RLEG) ? 0 : 1);
		}
	}

	public static State whole(String suit) {
		return new State(suit, IronManEnergy.maxIntegrity(suit), 0);
	}

	/** How many parts break on the way from full down to this integrity: one per {@link #STEP} lost (0..6). */
	public static int dueAt(float integrity, float max) {
		return max <= 0f ? 0 : Math.min(COUNT, (int) Math.floor(Math.max(0f, max - integrity) / max / STEP + 1.0e-4f));
	}

	/** The integrity after a new part: +{@link #POD_HEAL} of the max, capped at {@link #POD_HEAL_CAP} (never lowered). */
	public static float afterPod(float now, float max) {
		return Math.max(now, Math.min(now + POD_HEAL * max, POD_HEAL_CAP * max));
	}

	// ======================================================================== on the chestplate

	/** Is {@code chest} the chestplate of a suit with parts? Its suit, or null. */
	public static String suitOf(ItemStack chest) {
		return chest != null && chest.getItem() instanceof IronManArmorItem a && a.getType() == net.minecraft.world.item.ArmorItem.Type.CHESTPLATE
				&& has(a.suitId()) ? a.suitId() : null;
	}

	/** The suit whose chestplate is {@code chest} and which has {@code integrity} left (worn, parked or racked; both sides). */
	public static State read(String suit, ItemStack chest, float integrity) {
		float max = IronManEnergy.maxIntegrity(suit);
		return new State(suit, Mth.clamp(integrity, 0f, max), HulkbusterParts.brokenPieces(chest));
	}

	/** Somebody has just given the suit {@code integrity}: a whole suit has no broken parts. True if the chestplate changed. */
	public static boolean follow(ItemStack chest, float integrity) {
		String suit = suitOf(chest);
		if (suit == null) {
			return false;
		}
		boolean old = chest.has(ModDataComponents.HULKBUSTER_PARTS) || chest.has(ModDataComponents.HULKBUSTER_CORE);
		boolean healed = integrity >= IronManEnergy.maxIntegrity(suit) - WHOLE && chest.has(ModDataComponents.HULKBUSTER_PIECES);
		if (!old && !healed) {
			return false;
		}
		HulkbusterParts.setPieces(chest, healed ? 0 : HulkbusterParts.brokenPieces(chest), healed ? 0 : HulkbusterParts.missingPieces(chest));
		return true;
	}

	/**
	 * A hit took the suit from {@code before} to {@code after}: one part breaks for every {@link #STEP} crossed. (Crossed, not "as many as the
	 * integrity calls for": a new part heals only 10%, and the next scratch would break one again.) A hit that empties it breaks no more: it is
	 * thrown off as it is. {@code where} = the share each part takes ({@link HulkbusterAim}). Returns the parts broken now, a bit each.
	 */
	public static int struck(ItemStack chest, float before, float after, float[] where, RandomSource rnd) {
		String suit = suitOf(chest);
		if (suit == null || after <= 0f || after >= before) {
			return 0;
		}
		float max = IronManEnergy.maxIntegrity(suit);
		int broken = HulkbusterParts.brokenPieces(chest), now = 0;
		for (int n = dueAt(after, max) - dueAt(Math.min(before, max), max); n > 0; n--) {
			int part = pick(broken | now, RANDOM_PART || now != 0 ? null : where, rnd);
			if (part < 0) {
				break;
			}
			now |= 1 << part;
		}
		if (now != 0) {
			HulkbusterParts.setPieces(chest, broken | now, HulkbusterParts.missingPieces(chest));
		}
		return now;
	}

	/** One of the working parts: any, or by the shares in {@code where}. -1 = none left. */
	private static int pick(int broken, float[] where, RandomSource rnd) {
		float[] w = new float[COUNT];
		float all = 0f;
		for (int i = 0; i < COUNT; i++) {
			w[i] = (broken & 1 << i) != 0 ? 0f : where == null ? 1f : where[i];
			all += w[i];
		}
		if (all <= 0f) {
			return where == null ? -1 : pick(broken, null, rnd);
		}
		float r = rnd.nextFloat() * all;
		int last = -1;
		for (int i = 0; i < COUNT; i++) {
			if (w[i] > 0f) {
				last = i;
				r -= w[i];
				if (r < 0f) {
					break;
				}
			}
		}
		return last;
	}

	// ======================================================================== worn

	/** The Hulkbuster {@code p} wears whole, or null (both sides). */
	public static String worn(Player p) {
		return p == null ? null : IronManArmor.wearingFullSuit(p, HulkbusterParts.SUIT_ID) ? HulkbusterParts.SUIT_ID
				: IronManArmor.wearingFullSuit(p, HulkbusterPlates.SUIT) ? HulkbusterPlates.SUIT : null;
	}

	/** Its state, or null when {@code p} wears neither (both sides). */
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

	/** Veronica's new {@code part} is on: it works again, and the suit has some of its integrity back ({@link #afterPod}). */
	public static void fitted(ServerPlayer p, String suit, int part) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		HulkbusterParts.setPieces(chest, HulkbusterParts.brokenPieces(chest) & ~(1 << part), HulkbusterParts.missingPieces(chest) & ~(1 << part));
		IronManEnergy.setIntegrity(p, suit, afterPod(IronManEnergy.integrity(p, suit), IronManEnergy.maxIntegrity(suit)));
	}

	// ======================================================================== suits from the days of the part health

	/** What each part could take then: head, chest, left / right arm, left / right leg. */
	private static final float[] POOL_1 = { 180f, 480f, 210f, 210f, 210f, 210f }, POOL_2 = { 250f, 750f, 400f, 400f, 400f, 400f };

	/**
	 * The broken parts of a suit that still carries {@link ModDataComponents#HULKBUSTER_PARTS} (what each part had lost, and the mask of the
	 * broken ones), or -1 if it doesn't. Its integrity was the parts' sum and stays what it is. No more stay broken than that integrity allows:
	 * those that had lost most, the limbs before the chest and the helmet. Always the same answer, so it doesn't matter when it is written.
	 */
	static int fromPartHealth(ItemStack chest) {
		List<Float> v = chest.get(ModDataComponents.HULKBUSTER_PARTS);
		String suit = v == null || v.size() <= COUNT ? null : suitOf(chest);
		if (suit == null) {
			return -1;
		}
		float[] pool = HulkbusterParts.SUIT_ID.equals(suit) ? POOL_1 : POOL_2, worn = new float[COUNT];
		float max = 0f, lost = 0f;
		for (int i = 0; i < COUNT; i++) {
			float d = Mth.clamp(v.get(i), 0f, pool[i]);
			worn[i] = d / pool[i];
			max += pool[i];
			lost += d;
		}
		int was = Math.round(v.get(COUNT)) & 0x3F, stay = 0;
		for (int n = dueAt(max - lost, max); n > 0; n--) {
			int most = -1;
			for (int i = 0; i < COUNT; i++) {
				if ((was & ~stay & 1 << i) != 0 && (most < 0 || worn[i] >= worn[most] - 1.0e-3f)) {
					most = i;
				}
			}
			if (most < 0) {
				break;
			}
			stay |= 1 << most;
		}
		return stay;
	}
}
