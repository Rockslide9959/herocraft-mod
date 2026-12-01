package com.projecthero.mod.ironman;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.item.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The Hulkbuster I's ({@code mark_8}) six parts -- {@link #HEAD}, {@link #TORSO} (the chest), {@link #LARM}, {@link #RARM},
 * {@link #LLEG}, {@link #RLEG}.
 *
 * <h2>v0.17.7 (user-approved moveset): each part has its own integrity</h2>
 * The parts' pools ({@link #HEAD_INTEGRITY} 300, {@link #CHEST_INTEGRITY} 800, {@link #ARM_INTEGRITY} 350 x2,
 * {@link #LEG_INTEGRITY} 350 x2) add up to the suit's 2500. A hit the suit soaks ({@link HulkbusterShield}) comes off the
 * suit's integrity and off the part it struck ({@link #route}: by the hit's height and direction -- overhead = the helmet,
 * the front at chest height = the chest and arms, falls / stomps / low hits = the legs, behind = the chest). The damage is
 * kept as a 0 (whole) .. 1 (gone) fraction of the part's pool on the CHESTPLATE ({@link ModDataComponents#HULKBUSTER_PARTS},
 * saved + synced), so the sum of what the parts lost is the integrity lost. A hit bigger than what is left of its part runs on
 * into the chest; a hit on a part that is already gone lands on the chest. Repairs that only raise integrity (the Suit Platform)
 * scale the parts back ({@link #effective}).
 *
 * <h2>At 0 a part EJECTS ({@link #eject})</h2>
 * It blows off with a clank and smoke as a debris entity ({@code HulkbusterDebrisEntity}, never an item) and stays gone until
 * it is replaced:
 * <ul>
 *   <li><b>Arm</b>: that side's attacks are dead (the moves fire from the other side, two-fisted moves at {@link #ONE_ARM_FACTOR},
 *   nothing with both gone); the pilot's own arm shows in the gap (client).</li>
 *   <li><b>Leg</b>: -{@link #LEG_SLOW} walking speed per leg, flight x{@link #LEG_FLIGHT_FACTOR} per leg.</li>
 *   <li><b>Helmet</b>: no lock-on (the targeting / HUD reticle are off, the beam and missiles wander), the head is exposed.</li>
 *   <li><b>Chest</b>: the whole suit shuts down and the pilot is thrown out ({@code IronManSentryEntity#wreck}).</li>
 * </ul>
 *
 * <h2>Replacement</h2>
 * V (the Veronica Uplink: eject the most damaged part, chest included -- a deliberate swap never shuts the suit down) or,
 * automatically, a part breaking calls a Veronica pod ({@code HulkbusterPodEntity#callPart}); the new part flies in and
 * builds on plate by plate. Each call costs one of {@link #POD_CHARGES_MAX} charges; one regenerates every
 * {@link #POD_REGEN_TICKS} ({@link #podCharges}). With none left you fight without the part until a charge returns or a
 * Suit Platform repairs the suit.
 */
public final class HulkbusterParts {
	public static final String SUIT_ID = "mark_8";
	public static final int HEAD = 0, TORSO = 1, LARM = 2, RARM = 3, LLEG = 4, RLEG = 5, COUNT = 6;

	/** v0.17.7: each part's own integrity (placeholders for the user to tune; they add up to the suit's 2500). */
	public static final float HEAD_INTEGRITY = 120f; // v0.17.7 (user-approved balance: on par with a 50%-rage Hulk), the split kept: 12 / 32 / 14 x4 %
	public static final float CHEST_INTEGRITY = 320f;
	public static final float ARM_INTEGRITY = 140f;
	public static final float LEG_INTEGRITY = 140f;
	/** The pools in part order. */
	public static final float[] POOL = { HEAD_INTEGRITY, CHEST_INTEGRITY, ARM_INTEGRITY, ARM_INTEGRITY, LEG_INTEGRITY, LEG_INTEGRITY };
	/** Each part's share of the suit's integrity (sums to 1; the pools over their sum, so a retuned max scales them). */
	public static final float[] SHARE = new float[COUNT];
	/** Kept for older callers: a part is gone once it has lost its whole pool. */
	public static final float BREAK_SHARE = 1f;
	/** At or over this a part counts as gone (ejected). */
	public static final float BROKEN = 0.999f;
	/** Walking speed lost per missing leg (multiplied total). */
	public static final float LEG_SLOW = 0.35f; // v0.17.7 (user: "missing parts should negatively affect the player more")
	/** Flight thrust per missing leg (multiplied: one leg x0.7, both x0.49). */
	public static final double LEG_FLIGHT_FACTOR = 0.6;
	/** v0.17.7 (user): everything the suit deals is multiplied by these per missing part (arm / leg / helmet). */
	public static final float ARM_DAMAGE_FACTOR = 0.75f, LEG_DAMAGE_FACTOR = 0.9f, HEAD_DAMAGE_FACTOR = 0.85f;
	/** v0.17.7 (user): the reactor regen (2.5/s) lost in proportion to the chest damage; past this the Mega-Beam is offline. */
	public static final float CHEST_REGEN_PER_SECOND = 2.5f, CHEST_BEAM_LIMIT = 0.5f;
	/** A two-fisted move (Hammer, Ground Pound, Palm Cannon) with one arm left hits this hard. */
	public static final float ONE_ARM_FACTOR = 0.6f;
	/** Veronica pod charges, and how long one takes to come back (2 minutes). */
	public static final int POD_CHARGES_MAX = 3;
	public static final int POD_REGEN_TICKS = 2 * 60 * 20;
	/** A part counts as damaged (V will swap it) above this. */
	public static final float SWAP_MIN_DAMAGE = 0.05f;
	/** v0.17.7 (user): a replacement part only adds integrity (its whole pool) while the suit is below this share of its max. */
	public static final float LOW_INTEGRITY_HEAL = 0.15f;
	public static final ResourceLocation LEG_SLOW_ID = ResourceLocation.fromNamespaceAndPath("projecthero", "hulkbuster_broken_leg");
	public static final String[] NAMES = { "head", "torso", "left_arm", "right_arm", "left_leg", "right_leg" };

	static {
		float sum = 0f;
		for (float v : POOL) {
			sum += v;
		}
		for (int i = 0; i < COUNT; i++) {
			SHARE[i] = POOL[i] / sum;
		}
	}

	private HulkbusterParts() {
	}

	// ======================================================================== the component

	/** The raw stored damage on a chestplate (6 values, all 0 when absent). Never null. */
	public static float[] raw(ItemStack chest) {
		float[] d = new float[COUNT];
		List<Float> v = chest == null ? null : chest.get(ModDataComponents.HULKBUSTER_PARTS);
		if (v != null) {
			for (int i = 0; i < COUNT && i < v.size(); i++) {
				Float f = v.get(i);
				d[i] = f == null ? 0f : Mth.clamp(f, 0f, 1f);
			}
		}
		return d;
	}

	/** Store {@code d} on the chestplate (the component is removed when every part is whole). */
	public static void write(ItemStack chest, float[] d) {
		if (chest == null || chest.isEmpty()) {
			return;
		}
		boolean any = false;
		List<Float> out = new ArrayList<>(COUNT);
		for (int i = 0; i < COUNT; i++) {
			float v = Mth.clamp(d[i], 0f, 1f);
			// quantised to 1/1000 so tiny float noise does not resend the stack; a gone part stays exactly 1
			v = v >= BROKEN ? 1f : Math.round(v * 1000f) / 1000f;
			out.add(v);
			any |= v > 0f;
		}
		if (any) {
			chest.set(ModDataComponents.HULKBUSTER_PARTS, out);
		} else {
			chest.remove(ModDataComponents.HULKBUSTER_PARTS);
		}
	}

	/** Damage (in integrity fractions of the whole suit) the raw parts stand for. */
	public static float weighted(float[] raw) {
		float s = 0f;
		for (int i = 0; i < COUNT; i++) {
			s += SHARE[i] * raw[i];
		}
		return BREAK_SHARE * s;
	}

	/**
	 * The damage to show / play by: the raw parts, scaled back so they never stand for more than the integrity actually
	 * missing ({@code 1 - integrityFraction}). A full suit is always whole; a platform repair brings an ejected part back.
	 */
	public static float[] effective(float[] raw, float integrityFraction) {
		float lost = 1f - Mth.clamp(integrityFraction, 0f, 1f);
		float w = weighted(raw);
		float k = w <= lost + 1.0e-4f || w <= 0f ? 1f : Math.max(0f, lost / w);
		float[] out = new float[COUNT];
		for (int i = 0; i < COUNT; i++) {
			out[i] = raw[i] * k;
		}
		return out;
	}

	public static boolean broken(float v) {
		return v >= BROKEN;
	}

	/** Bit {@code 1 << part} for every gone (ejected) part. */
	public static int brokenMask(float[] eff) {
		int m = 0;
		for (int i = 0; i < COUNT; i++) {
			if (broken(eff[i])) {
				m |= 1 << i;
			}
		}
		return m;
	}

	/** A part's own max integrity on this suit. */
	public static float pool(int part) {
		return SHARE[part] * IronManEnergy.maxIntegrity(SUIT_ID);
	}

	/** A part's integrity left from its effective damage. */
	public static float partIntegrity(float[] eff, int part) {
		return pool(part) * (1f - Mth.clamp(eff[part], 0f, 1f));
	}

	// ======================================================================== reading a wearer (both sides)

	/** Is {@code e} wearing the whole Hulkbuster? */
	public static boolean wearing(LivingEntity e) {
		return e instanceof Player p && IronManArmor.wearingFullSuit(p, SUIT_ID);
	}

	/** The worn Hulkbuster's integrity fraction from the synced suit state (1 if unknown). */
	public static float integrityFraction(Player p) {
		TonyStarkState s = p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		if (s == null) {
			return 1f;
		}
		Float v = s.suitIntegrity.get(SUIT_ID);
		float max = IronManEnergy.maxIntegrity(SUIT_ID);
		return v == null || max <= 0f ? 1f : Mth.clamp(v / max, 0f, 1f);
	}

	/** A worn Hulkbuster's effective part damage (all 0 when not worn). */
	public static float[] of(Player p) {
		if (!wearing(p)) {
			return new float[COUNT];
		}
		return effective(raw(p.getItemBySlot(EquipmentSlot.CHEST)), integrityFraction(p));
	}

	/** A loose / racked / Sentry chestplate's effective damage at {@code integrityFraction}. */
	public static float[] of(ItemStack chest, float integrityFraction) {
		return effective(raw(chest), integrityFraction);
	}

	/** Is that arm (right = true) of the worn suit still there? */
	public static boolean armWorks(Player p, boolean right) {
		return !broken(of(p)[right ? RARM : LARM]);
	}

	/** How many arms the worn suit still has (0..2). */
	public static int arms(Player p) {
		float[] eff = of(p);
		return (broken(eff[LARM]) ? 0 : 1) + (broken(eff[RARM]) ? 0 : 1);
	}

	/** A two-fisted move's damage factor: 1 with both arms, {@link #ONE_ARM_FACTOR} with one, 0 with none. */
	public static float twoFistFactor(Player p) {
		return switch (arms(p)) {
			case 2 -> 1f;
			case 1 -> ONE_ARM_FACTOR;
			default -> 0f;
		};
	}

	/** Is the worn suit's helmet there (lock-on works)? */
	public static boolean helmetWorks(Player p) {
		return !wearing(p) || !broken(of(p)[HEAD]);
	}

	public static int brokenLegs(float[] eff) {
		return (broken(eff[LLEG]) ? 1 : 0) + (broken(eff[RLEG]) ? 1 : 0);
	}

	/** Flight thrust factor from the legs (the boot jets): x{@link #LEG_FLIGHT_FACTOR} per missing leg. */
	public static double flightFactor(Player p) {
		if (!wearing(p)) {
			return 1.0;
		}
		return Math.pow(LEG_FLIGHT_FACTOR, brokenLegs(of(p)));
	}

	/**
	 * Why {@code moveId} can't fire with these parts (a lang key tail under {@code message.projecthero.ironman.hb_part.offline_}),
	 * or null when it can. Shared by the router and the HUD (greyed key with a cross). One arm gone only takes that side's
	 * blows away (the move code picks the other side); both gone stops every fist / palm move.
	 */
	public static String blockedBy(String moveId, float[] eff) {
		if (moveId == null || eff == null) {
			return null;
		}
		int armsGone = (broken(eff[LARM]) ? 1 : 0) + (broken(eff[RARM]) ? 1 : 0);
		int legsGone = brokenLegs(eff);
		return switch (moveId) {
			case "hbm_palm_repulsor", "hbm_hammer_combo", "hbm_grab" -> armsGone == 2 ? "arms" : null;
			// v0.17.7 (user): the two-fisted moves need both arms
			case "hbm_palm_cannon", "hbm_ground_pound" -> armsGone == 2 ? "arms" : armsGone == 1 ? "arm" : null;
			// the slam needs both boot jets to land; the charge one
			case "hbm_thruster_slam" -> legsGone > 0 ? "leg" : null;
			case "hbm_thruster_charge" -> legsGone == 2 ? "legs" : null;
			case "hbm_missile_swarm" -> broken(eff[HEAD]) ? "head" : null; // no targeting: the swarm can't find anything
			case "hbm_c" -> eff[TORSO] >= CHEST_BEAM_LIMIT ? "torso" : null; // the cracked chest emitter
			default -> null;
		};
	}

	/**
	 * v0.17.7 (user: "less damage"): what everything the worn suit deals is multiplied by -- x{@link #ARM_DAMAGE_FACTOR} per missing
	 * arm, x{@link #LEG_DAMAGE_FACTOR} per missing leg, x{@link #HEAD_DAMAGE_FACTOR} without the helmet ({@code IronManDamage}).
	 */
	public static float damageFactor(Player p) {
		if (!wearing(p)) {
			return 1f;
		}
		float[] eff = of(p);
		float k = 1f;
		for (int arm : new int[] { LARM, RARM }) {
			if (broken(eff[arm])) {
				k *= ARM_DAMAGE_FACTOR;
			}
		}
		for (int i = 0; i < brokenLegs(eff); i++) {
			k *= LEG_DAMAGE_FACTOR;
		}
		if (broken(eff[HEAD])) {
			k *= HEAD_DAMAGE_FACTOR;
		}
		return k;
	}

	// ======================================================================== taking hits (server)

	/**
	 * Which part {@code source} lands on, for a hit on {@code p}: overhead (the top fifth of the body, or straight down from
	 * above) = the helmet; falls, stomps and low hits = the legs (the side it came from picks which); the chest band from the
	 * front = the chest or the arm on that side; from behind = the chest. No position = weighted by the pools.
	 */
	public static int route(Player p, DamageSource source, RandomSource rnd) {
		if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_FIRE) && source.getEntity() == null) {
			return rnd.nextBoolean() ? LLEG : RLEG;
		}
		Vec3 from = null;
		Entity direct = source.getDirectEntity();
		Entity att = source.getEntity();
		if (direct instanceof Projectile || direct != null && direct != att) {
			from = direct.position().add(0, direct.getBbHeight() * 0.5, 0);
		} else if (att instanceof LivingEntity le) {
			from = le.getEyePosition().add(0, -0.35, 0); // a blow lands a little under the attacker's eyes
		} else if (source.getSourcePosition() != null) {
			from = source.getSourcePosition();
		}
		if (from == null) {
			float r = rnd.nextFloat();
			for (int i = 0; i < COUNT; i++) {
				r -= SHARE[i];
				if (r <= 0f) {
					return i;
				}
			}
			return TORSO;
		}
		return routeFrom(p, from, rnd);
	}

	/** v0.17.7 (user: "the head ... is the only thing that ends up being destroyed"): the suit's real height (its body, ~3 blocks). */
	public static final double SUIT_HEIGHT = 2.9;
	/** Height bands as a share of {@link #SUIT_HEIGHT}: the helmet starts here, the legs end here. */
	public static final double HEAD_BAND = 0.68, LEG_BAND = 0.40;
	/** A hit in the helmet band still lands on the helmet only this often (the rest on the shoulders / chest top). */
	public static final float HEAD_IN_BAND = 0.5f;

	/**
	 * {@link #route} for a hit coming from {@code from} (public for the gametests). v0.17.7 (user): measured against the suit's
	 * own 3-block body, never the pilot's eyes, and weighted so the helmet is the minority: clearly overhead (the source above the
	 * suit's top) = the helmet; the helmet band = helmet {@link #HEAD_IN_BAND}, else the arms / chest; the chest band from the front =
	 * chest or the arm on that side, from behind = the chest; low = the legs (the side it came from), with a little hip / chest.
	 */
	public static int routeFrom(Player p, Vec3 from, RandomSource rnd) {
		double height = Math.max(1.0, Math.max(SUIT_HEIGHT * p.getScale() / 1.45, p.getBbHeight()));
		double h = (from.y - p.getY()) / height;
		Vec3 flat = from.subtract(p.position()).multiply(1, 0, 1);
		double yaw = Math.toRadians(p.getYRot());
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
		double side = flat.lengthSqr() < 1.0e-4 ? 0.0 : Mth.clamp(flat.normalize().dot(right), -1.0, 1.0);
		double front = flat.lengthSqr() < 1.0e-4 ? 1.0 : flat.normalize().dot(forward);
		int arm = rnd.nextFloat() < 0.5 + 0.4 * side ? RARM : LARM;
		int leg = rnd.nextFloat() < 0.5 + 0.4 * side ? RLEG : LLEG;
		if (h > 1.02) {
			return HEAD; // from above the suit's top: onto the helmet
		}
		float r = rnd.nextFloat();
		if (h > HEAD_BAND) {
			if (r < HEAD_IN_BAND) {
				return HEAD;
			}
			return r < HEAD_IN_BAND + 0.3f ? arm : TORSO; // the big shoulders and the chest top
		}
		if (h > LEG_BAND) {
			if (front < -0.35) {
				return TORSO; // the back plate
			}
			float rArm = (float) (0.25 + 0.25 * side), lArm = (float) (0.25 - 0.25 * side);
			return r < rArm ? RARM : r < rArm + lArm ? LARM : TORSO;
		}
		if (h > LEG_BAND * 0.6 && r < 0.25f) {
			return front < -0.35 ? TORSO : (r < 0.12f ? TORSO : arm); // the hips / hanging fists
		}
		return leg;
	}

	/**
	 * A hit of {@code take} integrity landed on the worn suit (after the brace / i-frames, {@link HulkbusterShield}): the
	 * part it struck takes it. Returns true when the CHEST is gone (the suit must shut down).
	 */
	public static boolean onHit(ServerPlayer p, DamageSource source, float take) {
		if (take <= 0f || !wearing(p)) {
			return false;
		}
		return hit(p, route(p, source, p.getRandom()), take);
	}

	/**
	 * {@code take} integrity's worth of damage onto {@code part} of the worn suit (public for the gametests). A part already
	 * gone passes the hit to the chest; what is more than the part has left runs on into the chest. Parts reaching 0 eject.
	 * Returns true when the chest is gone.
	 */
	public static boolean hit(ServerPlayer p, int part, float take) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		if (!(chest.getItem() instanceof IronManArmorItem a) || !SUIT_ID.equals(a.suitId()) || take <= 0f) {
			return false;
		}
		float[] d = effective(raw(chest), integrityFraction(p) + take / Math.max(1f, IronManEnergy.maxIntegrity(SUIT_ID)));
		boolean[] was = new boolean[COUNT];
		for (int i = 0; i < COUNT; i++) {
			was[i] = broken(d[i]);
		}
		int at = broken(d[part]) ? TORSO : part;
		float left = take;
		for (int pass = 0; pass < 2 && left > 0f; pass++) {
			float pool = Math.max(1f, pool(at));
			float has = pool * (1f - d[at]);
			if (left >= has - 1.0e-3f) {
				d[at] = 1f;
				left -= has;
			} else {
				d[at] += left / pool;
				left = 0f;
			}
			at = TORSO;
		}
		write(chest, d);
		boolean chestGone = false;
		for (int i = 0; i < COUNT; i++) {
			if (!was[i] && broken(d[i])) {
				if (i == TORSO) {
					chestGone = true;
				} else {
					destroyed(p, i); // v0.17.7 (user): it stays on, at its worst damage state -- V replaces it
				}
			}
		}
		return chestGone;
	}

	/**
	 * Part {@code part} of the worn suit blows off: a debris entity, a clank, smoke and sparks, the jolt clip, and (unless this
	 * was the Veronica Uplink's own swap, {@code bySwap}) an automatic replacement call. The chest only ejects as a swap (a
	 * destroyed chest shuts the whole suit down instead -- {@link HulkbusterShield}).
	 */
	public static void eject(ServerPlayer p, int part, boolean bySwap) {
		ServerLevel level = p.serverLevel();
		Vec3 at = partPos(p, part);
		com.projecthero.mod.ironman.entity.HulkbusterDebrisEntity.spawn(p, part, at);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 30, 0.3, 0.3, 0.3, 0.25);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 16, 0.3, 0.3, 0.3, 0.04);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.9f, 0.55f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.PLAYERS, 1.0f, 0.5f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5f, 1.3f);
		IronManAbilityFx.play(p, IronManAbilityFx.HBM_EJECT, IronManAbilityFx.HBM_EJECT_TICKS);
		if (!bySwap) {
			IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.7f, 1.2f);
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_part.broke",
					Component.translatable("hud.projecthero.ironman.hb_part." + NAMES[part])).withStyle(ChatFormatting.RED), true);
			// v0.17.7 (user: "dont make veronica automatically replace broken parts"): V calls the pod
		}
	}

	/**
	 * v0.17.7 (user: "if a part gets destroyed it stays on the player and doesnt get ejected automatically, it just stays there with the
	 * max damage state on"): a part at 0 -- sparks, smoke and a clank where it is, the message; it stays on (tier 9) and its penalties apply.
	 */
	static void destroyed(ServerPlayer p, int part) {
		ServerLevel level = p.serverLevel();
		Vec3 at = partPos(p, part);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 30, 0.3, 0.3, 0.3, 0.25);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 14, 0.3, 0.3, 0.3, 0.04);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8f, 0.55f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.0f, 0.5f);
		IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.7f, 1.2f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_part.broke",
				Component.translatable("hud.projecthero.ironman.hb_part." + NAMES[part])).withStyle(ChatFormatting.RED), true);
	}

	/** Call a pod for the first gone part if a charge is ready and no part pod is busy. True when one was called. */
	public static boolean autoReplace(ServerPlayer p) {
		if (!wearing(p) || com.projecthero.mod.ironman.entity.HulkbusterPodEntity.activePart(p) != null) {
			return false;
		}
		float[] eff = of(p);
		for (int i : new int[] { HEAD, LARM, RARM, LLEG, RLEG, TORSO }) {
			if (broken(eff[i]) && podCharges(p) > 0) {
				return com.projecthero.mod.ironman.entity.HulkbusterPodEntity.callPart(p, i) != null;
			}
		}
		return false;
	}

	/** The replacement for {@code part} has docked: whole again, and its integrity back in the suit's pool. */
	public static void restore(ServerPlayer p, int part) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		if (!wearing(p)) {
			return;
		}
		float[] d = of(p);
		d[part] = 0f;
		write(chest, d);
		// v0.17.7 (user: "The suits integrity shouldnt get healed when replacing a part ... only gets healed from replacement parts if the
		// suits integrity is below 15%"): under 15% the new part brings its whole pool back (helmet 300, chest 800, arm / leg 350)
		float max = IronManEnergy.maxIntegrity(SUIT_ID);
		float now = IronManEnergy.integrity(p, SUIT_ID);
		if (now < max * LOW_INTEGRITY_HEAL) {
			IronManEnergy.setIntegrity(p, SUIT_ID, Math.min(max, now + pool(part)));
		}
	}

	/** A rough world position of {@code part} on a worn suit (server-side effects). */
	public static Vec3 partPos(Player p, int part) {
		double h = p.getBbHeight();
		double yaw = Math.toRadians(p.getYRot());
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		return switch (part) {
			case HEAD -> p.position().add(0, h * 0.9, 0);
			case LARM -> p.position().add(right.scale(-0.7)).add(0, h * 0.6, 0);
			case RARM -> p.position().add(right.scale(0.7)).add(0, h * 0.6, 0);
			case LLEG -> p.position().add(right.scale(-0.3)).add(0, h * 0.2, 0);
			case RLEG -> p.position().add(right.scale(0.3)).add(0, h * 0.2, 0);
			default -> p.position().add(0, h * 0.62, 0);
		};
	}

	// ======================================================================== pod charges (both sides read, server writes)

	/** Charges ready on this chestplate at game time {@code now} (stored + regenerated, capped). */
	public static int podCharges(ItemStack chest, long now) {
		List<Long> v = chest == null ? null : chest.get(ModDataComponents.HULKBUSTER_PODS);
		if (v == null || v.size() < 2) {
			return POD_CHARGES_MAX;
		}
		long stored = Mth.clamp(v.get(0), 0L, POD_CHARGES_MAX);
		long regen = Math.max(0L, now - v.get(1)) / POD_REGEN_TICKS;
		return (int) Math.min(POD_CHARGES_MAX, stored + regen);
	}

	public static int podCharges(Player p) {
		return podCharges(p.getItemBySlot(EquipmentSlot.CHEST), p.level().getGameTime());
	}

	/** Ticks until the next charge comes back (0 when full). */
	public static int nextChargeIn(ItemStack chest, long now) {
		List<Long> v = chest == null ? null : chest.get(ModDataComponents.HULKBUSTER_PODS);
		if (v == null || v.size() < 2 || podCharges(chest, now) >= POD_CHARGES_MAX) {
			return 0;
		}
		long into = Math.max(0L, now - v.get(1)) % POD_REGEN_TICKS;
		return (int) (POD_REGEN_TICKS - into);
	}

	/** Spend one charge (false when none). The regen clock keeps its progress; from full it starts now. */
	public static boolean spendPodCharge(ItemStack chest, long now) {
		int c = podCharges(chest, now);
		if (c <= 0) {
			return false;
		}
		List<Long> v = chest.get(ModDataComponents.HULKBUSTER_PODS);
		long since;
		if (c >= POD_CHARGES_MAX || v == null || v.size() < 2) {
			since = now;
		} else {
			long elapsed = Math.max(0L, now - v.get(1));
			since = v.get(1) + (elapsed / POD_REGEN_TICKS) * POD_REGEN_TICKS;
		}
		setPods(chest, c - 1, since);
		return true;
	}

	/** Set the stored charges and the regen start (gametests / repairs). Full = the component removed. */
	public static void setPods(ItemStack chest, int charges, long since) {
		if (charges >= POD_CHARGES_MAX) {
			chest.remove(ModDataComponents.HULKBUSTER_PODS);
		} else {
			chest.set(ModDataComponents.HULKBUSTER_PODS, List.of((long) Math.max(0, charges), since));
		}
	}

	// ======================================================================== per tick (server)

	/**
	 * Every player tick: the missing-leg slow (added / removed), a charge coming back (a ping, and the waiting part's pod
	 * is called), and the chest component tidied once full.
	 */
	public static void tick(ServerPlayer p) {
		float[] eff = of(p);
		int legs = brokenLegs(eff);
		AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			AttributeModifier cur = speed.getModifier(LEG_SLOW_ID);
			double want = -LEG_SLOW * legs;
			if (legs == 0) {
				if (cur != null) {
					speed.removeModifier(LEG_SLOW_ID);
				}
			} else if (cur == null || Math.abs(cur.amount() - want) > 1.0e-6) {
				speed.removeModifier(LEG_SLOW_ID);
				speed.addTransientModifier(new AttributeModifier(LEG_SLOW_ID, want, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
		}
		if (!wearing(p) || p.tickCount % 20 != 0) {
			return;
		}
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		long now = p.level().getGameTime();
		List<Long> v = chest.get(ModDataComponents.HULKBUSTER_PODS);
		if (v != null && podCharges(chest, now) >= POD_CHARGES_MAX) {
			chest.remove(ModDataComponents.HULKBUSTER_PODS);
		}
		// v0.17.7 (user): a damaged chest bleeds the reactor regen in proportion (2.5/s at a wrecked chest)
		if (eff[TORSO] > 0.02f) {
			IronManEnergy.addEnergy(p, SUIT_ID, -CHEST_REGEN_PER_SECOND * eff[TORSO]);
		}
	}

	/** Helmet gone: the beam's / missiles' aim wanders (a slow wobble of up to ~6 degrees). */
	public static Vec3 beamWobble(Player p, Vec3 dir) {
		if (helmetWorks(p)) {
			return dir;
		}
		float t = p.tickCount;
		double yaw = Math.sin(t * 0.31) * 0.07 + Math.sin(t * 0.83) * 0.035;
		double pitch = Math.cos(t * 0.27) * 0.05 + Math.sin(t * 0.67) * 0.03;
		Vec3 r = dir.yRot((float) yaw);
		return r.xRot((float) pitch).normalize();
	}

	// ======================================================================== repair

	/** Every damaged part (worst first) -- the Replacement Pod's work list. */
	public static int[] damagedOrder(float[] eff) {
		List<Integer> list = new ArrayList<>();
		for (int i = 0; i < COUNT; i++) {
			if (eff[i] > 0.02f) {
				list.add(i);
			}
		}
		list.sort((a, b) -> Float.compare(eff[b], eff[a]));
		int[] out = new int[list.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = list.get(i);
		}
		return out;
	}

	/** The part the Veronica Uplink swaps: the most damaged (gone parts first), or -1 when nothing is worth swapping. */
	public static int mostDamaged(float[] eff) {
		int best = -1;
		for (int i = 0; i < COUNT; i++) {
			if (eff[i] > SWAP_MIN_DAMAGE && (best < 0 || eff[i] > eff[best])) {
				best = i;
			}
		}
		return best;
	}
}
