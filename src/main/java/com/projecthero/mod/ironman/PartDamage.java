package com.projecthero.mod.ironman;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.RepulsorArm;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.item.ModDataComponents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.12 (user: "Weaker, never off: a broken part lowers its damage or speed, but still works"): the six parts of every Iron Man suit but
 * the two Hulkbusters, which have rules of their own ({@link HulkbusterHealth}).
 *
 * <p>The suit's integrity stays the one real number. The parts only split it up: each holds a {@link #SHARE} of it, so the shares times what
 * the parts have left always add up to the integrity. A hit lands on ONE random part (what it can't take goes to another), a repair goes to the
 * worst part first. Nothing else decides when a suit shuts down: that is still 0 integrity.
 *
 * <p>Kept on the CHESTPLATE ({@link ModDataComponents#SUIT_PARTS}: what each part has left, 0..1), so the parts go wherever the suit goes, and
 * every client sees them. The integrity is changed in many places; whoever changes it calls {@link #follow}, and {@link #read} makes up any
 * difference the same way on both sides, so a small change needn't be written (and sent) every tick.
 *
 * <p>All the numbers are at the top, to be easy to change.
 */
public final class PartDamage {
	public static final int HEAD = HulkbusterHealth.HEAD, CHEST = HulkbusterHealth.TORSO, LARM = HulkbusterHealth.LARM, RARM = HulkbusterHealth.RARM,
			LLEG = HulkbusterHealth.LLEG, RLEG = HulkbusterHealth.RLEG, COUNT = 6;

	/** How much of the integrity each part holds: helmet, chest, left / right arm, left / right leg. Adds up to 1. */
	private static final float[] SHARE = { 0.10f, 0.30f, 0.15f, 0.15f, 0.15f, 0.15f };
	/** Under this the part shows yellow: only a sign. */
	public static final float WORN = 0.85f;
	/** Under this it shows orange and is {@link #ORANGE_LOSS} weaker. */
	public static final float ORANGE = 0.60f;
	/** Under this it shows red and is {@link #RED_LOSS} weaker. It never gets worse than that. */
	public static final float RED = 0.34f;
	public static final float ORANGE_LOSS = 0.15f, RED_LOSS = 0.30f;

	/** A change smaller than this (of the whole suit) isn't written to the chestplate: a loss, a repair. */
	private static final float WRITE_LOSS = 0.002f, WRITE_GAIN = 0.01f;
	private static final float EPS = 1.0e-4f;

	private PartDamage() {
	}

	// ======================================================================== the numbers

	/** What a part with {@code left} (0..1) still does: 1, 0.85 or 0.7. */
	public static float works(float left) {
		return left < RED ? 1f - RED_LOSS : left < ORANGE ? 1f - ORANGE_LOSS : 1f;
	}

	public static float share(int part) {
		return SHARE[part];
	}

	private static float sum(float[] f) {
		float all = 0f;
		for (int i = 0; i < COUNT; i++) {
			all += f[i] * SHARE[i];
		}
		return all;
	}

	public static float[] whole() {
		float[] f = new float[COUNT];
		Arrays.fill(f, 1f);
		return f;
	}

	/** {@code f} once the whole suit has {@code to} (0..1) left: a hit, or a repair. Changes {@code f} and returns it. */
	static float[] settle(float[] f, float to, RandomSource rnd) {
		to = Mth.clamp(to, 0f, 1f);
		if (to <= 0f) {
			Arrays.fill(f, 0f);
			return f;
		}
		if (to >= 1f - EPS) {
			Arrays.fill(f, 1f);
			return f;
		}
		float by = to - sum(f);
		for (int n = 0; by < -EPS && n < COUNT; n++) { // a hit: one part, and another only for what the first hasn't got
			int alive = 0;
			for (float v : f) {
				alive += v > 0f ? 1 : 0;
			}
			int at = alive == 0 ? -1 : rnd.nextInt(alive);
			for (int i = 0; i < COUNT && at >= 0; i++) {
				if (f[i] > 0f && at-- == 0) {
					float take = Math.min(f[i] * SHARE[i], -by);
					f[i] = Math.max(0f, f[i] - take / SHARE[i]);
					if (f[i] < EPS) {
						f[i] = 0f;
					}
					by += take;
				}
			}
		}
		for (int n = 0; by > EPS && n < COUNT; n++) { // a repair: the worst up to the next worst, then those two...
			float low = 1f, next = 1f;
			for (float v : f) {
				low = Math.min(low, v);
			}
			float held = 0f;
			for (int i = 0; i < COUNT; i++) {
				if (f[i] <= low + EPS) {
					held += SHARE[i];
				} else {
					next = Math.min(next, f[i]);
				}
			}
			float up = Math.min(next - low, by / held);
			for (int i = 0; i < COUNT; i++) {
				if (f[i] <= low + EPS) {
					f[i] = Math.min(1f, low + up);
				}
			}
			by -= up * held;
		}
		return f;
	}

	// ======================================================================== on the chestplate

	/** The suit whose chestplate this is, if its parts are counted here; else null. */
	public static String suitOf(ItemStack chest) {
		return chest != null && chest.getItem() instanceof IronManArmorItem a && a.getType() == ArmorItem.Type.CHESTPLATE
				&& !HulkbusterHealth.has(a.suitId()) ? a.suitId() : null;
	}

	private static float[] saved(ItemStack chest) {
		List<Float> v = chest.get(ModDataComponents.SUIT_PARTS);
		float[] f = whole();
		for (int i = 0; v != null && i < COUNT && i < v.size(); i++) {
			f[i] = Mth.clamp(v.get(i), 0f, 1f);
		}
		return f;
	}

	/** What each part of the suit with this chestplate and this much integrity (0..1) has left. The same answer on both sides. */
	public static float[] read(ItemStack chest, float integrity) {
		float[] f = saved(chest);
		if (sum(f) - integrity > 0.1f) { // a suit damaged before its parts were counted: in several hits, not all on one part
			RandomSource rnd = RandomSource.create(31L);
			for (float at = sum(f) - 0.06f; at > integrity; at -= 0.06f) {
				settle(f, at, rnd);
			}
		}
		return settle(f, integrity, RandomSource.create(Arrays.hashCode(f)));
	}

	/** Somebody has just given the suit with this chestplate {@code integrity}. True if the chestplate changed. */
	public static boolean follow(ItemStack chest, float integrity) {
		String suit = suitOf(chest);
		return suit != null && follow(chest, integrity / Math.max(1f, IronManEnergy.maxIntegrity(suit)), RandomSource.create());
	}

	/** The suit itself used up some of it (nanites that became a weapon): no hit, so every part gives the same share. Called before {@link #follow}. */
	public static void used(ItemStack chest, float from, float to) {
		if (suitOf(chest) == null || from <= 0f || to >= from) {
			return;
		}
		float[] f = read(chest, Mth.clamp(from, 0f, 1f));
		List<Float> now = new ArrayList<>(COUNT);
		for (float v : f) {
			now.add(v * Math.max(0f, to) / from);
		}
		chest.set(ModDataComponents.SUIT_PARTS, List.copyOf(now));
	}

	static boolean follow(ItemStack chest, float to, RandomSource rnd) {
		to = Mth.clamp(to, 0f, 1f);
		List<Float> old = chest.get(ModDataComponents.SUIT_PARTS);
		if (to >= 1f - EPS) {
			if (old == null) {
				return false;
			}
			chest.remove(ModDataComponents.SUIT_PARTS);
			return true;
		}
		float[] f = saved(chest);
		float by = to - sum(f);
		if (to > 0f && by > -WRITE_LOSS && by < WRITE_GAIN) {
			return false;
		}
		f = old == null && by < -0.5f ? read(chest, to) : settle(f, to, rnd); // (half a suit gone at once: an old, damaged one)
		List<Float> now = new ArrayList<>(COUNT);
		for (float v : f) {
			now.add(v);
		}
		if (now.equals(old)) {
			return false;
		}
		chest.set(ModDataComponents.SUIT_PARTS, List.copyOf(now));
		return true;
	}

	// ======================================================================== worn

	/** Does the chestplate {@code p} wears say itself which parts are hurt, or is {@link #read} making up the difference just now? */
	public static boolean written(Player p) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		String suit = suitOf(chest);
		TonyStarkState s = suit == null ? null : p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		if (s == null) {
			return true;
		}
		float max = Math.max(1f, IronManEnergy.maxIntegrity(suit)), by = s.suitIntegrity.getOrDefault(suit, max) / max - sum(saved(chest));
		return by > -WRITE_LOSS * 1.5f && by < WRITE_GAIN * 1.5f;
	}

	/** What each part of the suit {@code p} wears has left, or null: no chestplate on, or a Hulkbuster's (both sides). */
	public static float[] of(Player p) {
		ItemStack chest = p == null ? ItemStack.EMPTY : p.getItemBySlot(EquipmentSlot.CHEST);
		String suit = suitOf(chest);
		TonyStarkState s = suit == null ? null : p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		if (s == null || !s.hasPower) {
			return null;
		}
		float max = Math.max(1f, IronManEnergy.maxIntegrity(suit));
		return read(chest, Mth.clamp(s.suitIntegrity.getOrDefault(suit, max) / max, 0f, 1f));
	}

	/** How well this part of the worn suit works: 1, 0.85 or 0.7 (both sides). */
	public static float factor(Player p, int part) {
		float[] f = of(p);
		return f == null ? 1f : works(f[part]);
	}

	/** Running and flying: each leg counts for half (both sides). */
	public static float legs(Player p) {
		float[] f = of(p);
		return f == null ? 1f : (works(f[LLEG]) + works(f[RLEG])) / 2f;
	}

	/** How far the helmet locks on. */
	public static float sight(Player p) {
		return factor(p, HEAD);
	}

	/** What a punch or a swing of the main hand still does. */
	public static float punch(Player p) {
		return factor(p, p.getMainArm() == HumanoidArm.LEFT ? LARM : RARM);
	}

	// ======================================================================== which part a weapon fires from

	/** The factor of the next hit, rocket or beam of {@link #user}: set just before it, used up by it ({@link #take}). Server thread only. */
	private static float next = 1f;
	private static java.util.UUID user;

	private static ServerPlayer with(ServerPlayer p, float factor) {
		next = factor;
		user = p.getUUID();
		return p;
	}

	/** The next hit comes from both arms, or from either: the average of the two. */
	public static ServerPlayer arms(ServerPlayer p) {
		float[] f = of(p);
		return with(p, f == null ? 1f : (works(f[LARM]) + works(f[RARM])) / 2f);
	}

	/** The next hit is the single shot {@link RepulsorArm} has just picked the hand for. */
	public static ServerPlayer shot(ServerPlayer p) {
		return with(p, factor(p, Boolean.TRUE.equals(RepulsorArm.lastLeft(p)) ? LARM : RARM));
	}

	/** The next hit is the Unibeam's, or another from the chest. */
	public static ServerPlayer chest(ServerPlayer p) {
		return with(p, factor(p, CHEST));
	}

	/** The next hit comes from there: a palm, the chest, or (not near any) nothing that can be damaged. */
	public static ServerPlayer from(ServerPlayer p, Vec3 at) {
		double near = 0.3 * p.getScale();
		near *= near;
		return with(p, at.distanceToSqr(RepulsorArm.palm(p, true)) < near ? factor(p, LARM) : at.distanceToSqr(RepulsorArm.palm(p, false)) < near ? factor(p, RARM)
				: at.distanceToSqr(EraOneMk34Access.chest(p)) < near ? factor(p, CHEST) : 1f);
	}

	/** The factor set for {@code p}'s next hit, once; 1 when none was: a shoulder rocket, a drone, a landing... */
	public static float take(ServerPlayer p) {
		float f = p.getUUID().equals(user) ? next : 1f;
		user = null;
		next = 1f;
		return f;
	}
}
