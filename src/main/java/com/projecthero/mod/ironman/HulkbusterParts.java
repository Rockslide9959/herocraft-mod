package com.projecthero.mod.ironman;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.item.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The Hulkbuster I ({@code mark_8}): six parts ({@link #HEAD}, {@link #TORSO}, the arms and the legs) on ONE integrity pool (1500). v0.17.7
 * (user): for every 15% of it lost one more part breaks; which one is random since v0.18.11. That rule is {@link HulkbusterHealth}, shared
 * with the V2. Here is what is the Hulkbuster I's own: what a broken part costs, the pieces that come off, Veronica's pod charges and the
 * field repair.
 *
 * <p>A broken part stays on the suit, drawn wrecked. The penalties are the part's (an arm's blows gone, slower legs and flight, no targeting
 * without the head, the chest bleeding the reactor). The broken / ejected parts are kept on the CHESTPLATE
 * ({@link ModDataComponents#HULKBUSTER_PIECES}, saved + synced; the V2's too).
 *
 * <p>Repairs: a Veronica pod (V) replaces ONE broken part (random if several): the old one is ejected 2.5 s after the call whatever happens to
 * the pod, the new one launches at 5 s, and once it is on the suit has {@link HulkbusterHealth#POD_HEAL} (10%) back, up to
 * {@link HulkbusterHealth#POD_HEAL_CAP} (55%). At 0 integrity the pilot is thrown out and the suit stands unpowered; Shift + right-click it
 * spends all 3 pod charges to restore {@link #FIELD_REPAIR} (15%) and up to {@link #FIELD_REPAIR_PIECES} broken parts ({@link #fieldRepair}).
 * A full Suit Platform repair brings every part back.
 */
public final class HulkbusterParts {
	public static final String SUIT_ID = "mark_8";
	public static final int HEAD = 0, TORSO = 1, LARM = 2, RARM = 3, LLEG = 4, RLEG = 5, COUNT = 6;
	public static final int PIECES = COUNT; // v0.17.7 (user): "make it simple, head, torso, right arm, right leg, left arm, left leg"
	/** The Shift + right-click field repair of an emptied suit: all 3 pod charges -> this much integrity and up to this many parts. */
	public static final float FIELD_REPAIR = 0.15f;
	public static final int FIELD_REPAIR_PIECES = 3;
	/** Kept for older callers: a part value at or over this is broken. */
	public static final float BROKEN = 0.999f;
	/** Walking speed lost per broken leg (multiplied total). */
	public static final float LEG_SLOW = 0.35f;
	/** Flight thrust per broken leg (multiplied: one leg x0.6, both x0.36). */
	public static final double LEG_FLIGHT_FACTOR = 0.6;
	/** Everything the suit deals is multiplied by these per broken part (arm / leg / head). */
	public static final float ARM_DAMAGE_FACTOR = 0.75f, LEG_DAMAGE_FACTOR = 0.9f, HEAD_DAMAGE_FACTOR = 0.85f;
	/** A two-fisted move with one arm left hits this hard. */
	public static final float ONE_ARM_FACTOR = 0.6f;
	public static final int POD_CHARGES_MAX = 3;
	public static final int POD_REGEN_TICKS = 60 * 20; // v0.17.7 (user): "lower the hulkbuster pod recharge to 1 minute instead of 2 minutes"
	public static final ResourceLocation LEG_SLOW_ID = ResourceLocation.fromNamespaceAndPath("projecthero", "hulkbuster_broken_leg");
	public static final String[] NAMES = { "head", "torso", "left_arm", "right_arm", "left_leg", "right_leg" };

	private HulkbusterParts() {
	}

	// ======================================================================== the pieces

	/** The body part piece {@code k} is (one piece per part since the user's six-piece round). */
	public static int partOf(int k) {
		return k;
	}

	/** Piece {@code k}'s name (lang: {@code hud.projecthero.ironman.hb_piece.<name>}). */
	public static String pieceName(int k) {
		return NAMES[k];
	}

	/** Marks the six-piece layout in {@code HULKBUSTER_PIECES}; a value without it is the old 12-piece mask (converted on read). */
	static final int SIX = 1 << 30;
	/** The old 12 pieces' parts: chest, back, R/L shoulder, R/L gauntlet, R/L hip, R/L boot, helmet, faceplate. */
	private static final int[] LEGACY_PART = { TORSO, TORSO, RARM, LARM, RARM, LARM, RLEG, LLEG, RLEG, LLEG, HEAD, HEAD };

	private static int legacy(int mask12) {
		int m = 0;
		for (int k = 0; k < LEGACY_PART.length; k++) {
			if ((mask12 & (1 << k)) != 0) {
				m |= 1 << LEGACY_PART[k];
			}
		}
		return m;
	}

	/** Bit mask of the destroyed pieces on this chestplate (bit {@code 1 << part}); both Hulkbusters. */
	public static int brokenPieces(ItemStack chest) {
		if (chest == null) {
			return 0;
		}
		int old = HulkbusterHealth.fromPartHealth(chest); // a suit from the days of the part health
		if (old >= 0) {
			return old;
		}
		Integer v = chest.get(ModDataComponents.HULKBUSTER_PIECES);
		if (v == null) {
			return 0;
		}
		return (v & SIX) != 0 ? v & 0x3F : legacy(v & 0xFFF);
	}

	/** Bit mask of the destroyed pieces already ejected (gone from the suit, a replacement on its way). */
	public static int missingPieces(ItemStack chest) {
		Integer v = chest == null ? null : chest.get(ModDataComponents.HULKBUSTER_PIECES);
		if (v == null) {
			return 0;
		}
		return ((v & SIX) != 0 ? (v >>> 12) & 0x3F : legacy((v >>> 12) & 0xFFF)) & LIMBS & brokenPieces(chest);
	}

	/** v0.18.11 (user): only arms and legs ever come off; the chest and the helmet are repaired where they are. */
	private static final int LIMBS = 1 << LARM | 1 << RARM | 1 << LLEG | 1 << RLEG;

	/** Store the masks (missing implies destroyed). */
	public static void setPieces(ItemStack chest, int broken, int missing) {
		if (chest == null || chest.isEmpty()) {
			return;
		}
		broken = (broken | missing) & 0x3F;
		missing &= LIMBS;
		Integer now = broken == 0 ? null : SIX | broken | missing << 12;
		if (!java.util.Objects.equals(now, chest.get(ModDataComponents.HULKBUSTER_PIECES))) {
			chest.set(ModDataComponents.HULKBUSTER_PIECES, now);
		}
		chest.remove(ModDataComponents.HULKBUSTER_PARTS); // the part health is retired; what it said is in the mask now
		chest.remove(ModDataComponents.HULKBUSTER_CORE);
	}

	/** Bit {@code 1 << part} for every body part with a destroyed piece. */
	public static int partMask(int brokenPieces) {
		int m = 0;
		for (int k = 0; k < PIECES; k++) {
			if ((brokenPieces & (1 << k)) != 0) {
				m |= 1 << partOf(k);
			}
		}
		return m;
	}

	/**
	 * The part values the rest of the mod reads: 1 for a broken part, else the suit's overall damage ({@code 1 - integrity fraction}, which
	 * also picks every part's battle-damage tier, like the other suits).
	 */
	public static float[] partValues(ItemStack chest, float integrityFraction) {
		return values(HulkbusterHealth.read(SUIT_ID, chest, Mth.clamp(integrityFraction, 0f, 1f) * IronManEnergy.maxIntegrity(SUIT_ID)));
	}

	private static float[] values(HulkbusterHealth.State s) {
		float[] out = new float[COUNT];
		for (int i = 0; i < COUNT; i++) {
			out[i] = s.gone(i) ? 1f : Math.min(1f - s.fraction(), 0.98f);
		}
		return out;
	}

	public static boolean broken(float v) {
		return v >= BROKEN;
	}

	/** Bit {@code 1 << part} for every broken part. */
	public static int brokenMask(float[] eff) {
		int m = 0;
		for (int i = 0; i < COUNT; i++) {
			if (broken(eff[i])) {
				m |= 1 << i;
			}
		}
		return m;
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

	/** A worn Hulkbuster's part values ({@link #partValues}; all 0 when not worn). */
	public static float[] of(Player p) {
		if (!wearing(p)) {
			return new float[COUNT];
		}
		return values(HulkbusterHealth.of(p, SUIT_ID));
	}

	/** A loose / racked / Sentry chestplate's part values at {@code integrityFraction}. */
	public static float[] of(ItemStack chest, float integrityFraction) {
		return partValues(chest, integrityFraction);
	}

	/** The worn suit's destroyed pieces (0 when not worn). */
	public static int brokenPieces(Player p) {
		return wearing(p) ? brokenPieces(p.getItemBySlot(EquipmentSlot.CHEST)) : 0;
	}

	/** Is that arm (right = true) of the worn suit working? */
	public static boolean armWorks(Player p, boolean right) {
		return !broken(of(p)[right ? RARM : LARM]);
	}

	/** How many arms the worn suit has working (0..2). */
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

	/** Is the worn suit's head (helmet and faceplate) working -- lock-on, targeting, the HUD? */
	public static boolean helmetWorks(Player p) {
		return !wearing(p) || !broken(of(p)[HEAD]);
	}

	public static int brokenLegs(float[] eff) {
		return (broken(eff[LLEG]) ? 1 : 0) + (broken(eff[RLEG]) ? 1 : 0);
	}

	/** Flight thrust factor from the legs (the boot jets): x{@link #LEG_FLIGHT_FACTOR} per broken leg. */
	public static double flightFactor(Player p) {
		if (!wearing(p)) {
			return 1.0;
		}
		return Math.pow(LEG_FLIGHT_FACTOR, brokenLegs(of(p)));
	}

	/** Why {@code moveId} can't fire with these parts (a lang key tail under {@code message.projecthero.ironman.hb_part.offline_}), or null. */
	public static String blockedBy(String moveId, float[] eff) {
		if (moveId == null || eff == null) {
			return null;
		}
		int armsGone = (broken(eff[LARM]) ? 1 : 0) + (broken(eff[RARM]) ? 1 : 0);
		int legsGone = brokenLegs(eff);
		return switch (moveId) {
			case "hbm_palm_repulsor", "hbm_hammer_combo", "hbm_grab" -> armsGone == 2 ? "arms" : null;
			case "hbm_palm_cannon", "hbm_ground_pound" -> armsGone == 2 ? "arms" : armsGone == 1 ? "arm" : null;
			case "hbm_thruster_slam" -> legsGone > 0 ? "leg" : null;
			case "hbm_thruster_charge" -> legsGone == 2 ? "legs" : null;
			case "hbm_missile_swarm" -> broken(eff[HEAD]) ? "head" : null;
			case "hbm_c" -> broken(eff[TORSO]) ? "torso" : null;
			default -> null;
		};
	}

	/** What everything the worn suit deals is multiplied by ({@code IronManDamage}): per broken arm / leg / the head. */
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

	// ======================================================================== breaking and mending (server)

	/** The suit's real height (its body, ~3 blocks). */
	public static final double SUIT_HEIGHT = 3.05;

	/** A piece destroyed: sparks, smoke and a clank where it is, the message. It stays on, wrecked. */
	static void destroyed(ServerPlayer p, int k) {
		ServerLevel level = p.serverLevel();
		Vec3 at = partPos(p, partOf(k));
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 24, 0.3, 0.3, 0.3, 0.25);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.04);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8f, 0.55f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.0f, 0.5f);
		IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.6f, 1.2f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.hb_part.broke",
				Component.translatable("hud.projecthero.ironman.hb_piece." + pieceName(k))).withStyle(ChatFormatting.RED), true);
	}

	/** A destroyed arm or leg lets go (2.5 s into a replacement) and falls; it is gone from the suit until the new one docks. */
	public static void ejectPiece(ServerPlayer p, int k) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		if (!wearing(p)) {
			return;
		}
		int broken = brokenPieces(chest), missing = missingPieces(chest);
		if ((LIMBS & (1 << k)) == 0 || (broken & (1 << k)) == 0 || (missing & (1 << k)) != 0) {
			return;
		}
		setPieces(chest, broken, missing | (1 << k));
		ServerLevel level = p.serverLevel();
		Vec3 at = partPos(p, partOf(k));
		com.projecthero.mod.ironman.entity.HulkbusterPodEntity pod = com.projecthero.mod.ironman.entity.HulkbusterPodEntity.activePart(p);
		if (pod == null || pod.part() != k) { // v0.18.12: else its claws have it
			com.projecthero.mod.ironman.entity.HulkbusterDebrisEntity.spawn(p, partOf(k), at);
			IronManAbilityFx.play(p, IronManAbilityFx.HBM_EJECT, IronManAbilityFx.HBM_EJECT_TICKS); // it staggers; under the claws it stands still
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 16, 0, 0, 0, 0.2);
		level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 5, 0.3, 0.3, 0.3, 0.04);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.PLAYERS, 1.0f, 0.5f);
		level.playSound(null, at.x, at.y, at.z, IronManSounds.RELEASE, SoundSource.PLAYERS, 1.0f, 0.7f);
	}

	/** The replacement for part {@code k} has docked ({@link HulkbusterHealth#fitted}). */
	public static void restore(ServerPlayer p, int k) {
		if (wearing(p)) {
			HulkbusterHealth.fitted(p, SUIT_ID, k);
		}
	}

	/** The part the next pod brings: an ejected limb first, then a random broken one; -1 = none. */
	public static int randomDestroyed(ServerPlayer p) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		// an ejected piece (its pod was shot down) comes first -- it is not on the suit at all; it used to wait behind every other destroyed
		// piece, so a head ejected that way could stay gone (and the HUD with it) through several pods
		int broken = missingPieces(chest);
		if (broken == 0) {
			broken = brokenPieces(chest);
		}
		List<Integer> ks = new ArrayList<>();
		for (int k = 0; k < PIECES; k++) {
			if ((broken & (1 << k)) != 0) {
				ks.add(k);
			}
		}
		return ks.isEmpty() ? -1 : ks.get(p.getRandom().nextInt(ks.size()));
	}

	/**
	 * v0.17.7 (user): Shift + right-click an emptied (0 integrity) Hulkbuster -- all 3 pod charges for {@link #FIELD_REPAIR} of its max and
	 * up to {@link #FIELD_REPAIR_PIECES} broken parts (random). Works on the suit's chestplate; returns the new integrity, or -1 with
	 * fewer than 3 charges.
	 */
	public static float fieldRepair(ItemStack chest, float integrity, long now, RandomSource rnd) {
		if (podCharges(chest, now) < POD_CHARGES_MAX) {
			return -1f;
		}
		setPods(chest, 0, now);
		int broken = brokenPieces(chest), missing = missingPieces(chest);
		for (int i = 0; i < FIELD_REPAIR_PIECES && broken != 0; i++) {
			List<Integer> ks = new ArrayList<>();
			for (int k = 0; k < PIECES; k++) {
				if ((broken & (1 << k)) != 0) {
					ks.add(k);
				}
			}
			broken &= ~(1 << ks.get(rnd.nextInt(ks.size())));
		}
		setPieces(chest, broken, missing & broken);
		return Math.max(integrity, FIELD_REPAIR * IronManEnergy.maxIntegrity(SUIT_ID));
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

	/** Every player tick: the broken-leg slow, the cracked chest bleeding the reactor, a fully repaired suit clearing its pieces. */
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
		if (chest.get(ModDataComponents.HULKBUSTER_PODS) != null && podCharges(chest, now) >= POD_CHARGES_MAX) {
			chest.remove(ModDataComponents.HULKBUSTER_PODS);
		}
		if (broken(eff[TORSO])) {
			IronManEnergy.addEnergy(p, SUIT_ID, -IronManEnergy.wornEnergyPerSecond(p, SUIT_ID)); // a broken chest: the reactor no longer recharges
		}
		HulkbusterHealth.follow(chest, IronManEnergy.integrity(p, SUIT_ID)); // repaired in full: every part is back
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


	// ======================================================================== the whole-suit Replacement Pod of a wreck

	/** Every damaged part (the whole-suit pod's work list). */
	public static int[] damagedOrder(float[] eff) {
		List<Integer> list = new ArrayList<>();
		for (int i = 0; i < COUNT; i++) {
			if (eff[i] > 0.02f) {
				list.add(i);
			}
		}
		int[] out = new int[list.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = list.get(i);
		}
		return out;
	}
}
