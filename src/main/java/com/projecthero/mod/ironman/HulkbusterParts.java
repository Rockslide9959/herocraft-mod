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
 * The Hulkbuster I ({@code mark_8}): v0.17.7 (user: "every 5% damage that the armour takes a different armour piece breaks") -- ONE integrity
 * pool (the suit's max, 1500 since the user's "increase armour integrity to 1.5k") and 6 armour pieces (was 12), the same 12 the suit is built from ({@link HulkbusterCallSchedule#PARTS}: chest, back,
 * the shoulders, gauntlets, hips and boots, the helmet and the faceplate). Pieces have no health of their own: every {@link #STEP} (15%) of
 * the max lost, one more working piece breaks ({@link #onHit}: the piece is picked by where the hit landed -- {@link #route} picks the body
 * part, then a working piece of it -- else any working one). With 6 pieces the last one goes at 90% lost (10% left).
 *
 * <p>A broken piece stays on the suit (drawn wrecked) and takes its body part down: the six parts ({@link #HEAD} = helmet or faceplate,
 * {@link #TORSO} = chest or back, an arm = its shoulder or gauntlet, a leg = its hip or boot) count as broken while any of their pieces is.
 * The penalties are the part's (an arm's blows gone, slower legs and flight, no targeting and NO HUD without the head, the chest bleeding
 * the reactor). The broken / ejected pieces are kept on the CHESTPLATE ({@link ModDataComponents#HULKBUSTER_PIECES}, saved + synced).
 *
 * <p>Repairs: a Veronica pod (V) replaces ONE destroyed piece (random if several): the old piece is ejected 2.5 s after the call whatever
 * happens to the pod, the new one launches at 5 s, and a docked replacement heals {@link #POD_HEAL} (10%) up to {@link #POD_HEAL_CAP} (55%).
 * At 0 integrity the pilot is thrown out and the suit stands unpowered; Shift + right-click it spends all 3 pod charges to restore
 * {@link #FIELD_REPAIR} (15%) and up to {@link #FIELD_REPAIR_PIECES} destroyed pieces ({@link #fieldRepair}). A full Suit Platform repair
 * clears every piece.
 */
public final class HulkbusterParts {
	public static final String SUIT_ID = "mark_8";
	public static final int HEAD = 0, TORSO = 1, LARM = 2, RARM = 3, LLEG = 4, RLEG = 5, COUNT = 6;
	/** The 12 pieces (indices into {@link HulkbusterCallSchedule#PARTS}). */
	public static final int PIECES = COUNT; // v0.17.7 (user): "make it simple, head, torso, right arm, right leg, left arm, left leg"
	/** One more working piece breaks for every this share of the max integrity lost. */
	public static final float STEP = 0.15f; // v0.17.7 (user): "an armour piece breaks only every 15% of the armour integrity thats lost" (was 5%)
	/** A docked replacement heals this share of the max, but never past {@link #POD_HEAL_CAP}. */
	public static final float POD_HEAL = 0.10f, POD_HEAL_CAP = 0.55f;
	/** The Shift + right-click field repair of an emptied suit: all 3 pod charges -> this much integrity and up to this many pieces. */
	public static final float FIELD_REPAIR = 0.15f;
	public static final int FIELD_REPAIR_PIECES = 3;
	/** Hit routing weights per part when a hit has no position (head, torso, arms, legs). */
	public static final float[] SHARE = { 0.12f, 0.32f, 0.14f, 0.14f, 0.14f, 0.14f };
	/** Kept for older callers: a part value at or over this is broken. */
	public static final float BROKEN = 0.999f;
	/** Walking speed lost per broken leg (multiplied total). */
	public static final float LEG_SLOW = 0.35f;
	/** Flight thrust per broken leg (multiplied: one leg x0.6, both x0.36). */
	public static final double LEG_FLIGHT_FACTOR = 0.6;
	/** Everything the suit deals is multiplied by these per broken part (arm / leg / head). */
	public static final float ARM_DAMAGE_FACTOR = 0.75f, LEG_DAMAGE_FACTOR = 0.9f, HEAD_DAMAGE_FACTOR = 0.85f;
	/** A broken chest bleeds this much reactor a second. */
	public static final float CHEST_REGEN_PER_SECOND = 2.5f;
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

	/** Bit mask of the destroyed pieces on this chestplate (bit {@code 1 << part}). */
	public static int brokenPieces(ItemStack chest) {
		Integer v = chest == null ? null : chest.get(ModDataComponents.HULKBUSTER_PIECES);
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
		return (v & SIX) != 0 ? (v >>> 12) & 0x3F : legacy((v >>> 12) & 0xFFF);
	}

	/** Store the masks (missing implies destroyed). */
	public static void setPieces(ItemStack chest, int broken, int missing) {
		if (chest == null || chest.isEmpty()) {
			return;
		}
		missing &= 0x3F;
		broken = (broken | missing) & 0x3F;
		if (broken == 0) {
			chest.remove(ModDataComponents.HULKBUSTER_PIECES);
		} else {
			chest.set(ModDataComponents.HULKBUSTER_PIECES, SIX | broken | (missing << 12));
		}
		chest.remove(ModDataComponents.HULKBUSTER_PARTS); // the old per-part damage (before v0.17.7) is retired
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

	/** How many pieces should be broken at this integrity: one per {@link #STEP} of the max lost (0..6; the sixth at 10% left). */
	public static int piecesDueAt(float integrity, float max) {
		if (max <= 0f) {
			return 0;
		}
		float lost = Math.max(0f, max - integrity) / max;
		return Math.min(PIECES, (int) Math.floor(lost / STEP + 1.0e-4f));
	}

	/**
	 * The part values the rest of the mod reads: 1 for a part with a destroyed piece (broken), else the suit's overall damage
	 * ({@code 1 - integrity fraction}, which also picks every part's battle-damage tier, like the other suits).
	 */
	public static float[] partValues(ItemStack chest, float integrityFraction) {
		int parts = partMask(brokenPieces(chest));
		float d = 1f - Mth.clamp(integrityFraction, 0f, 1f);
		float[] out = new float[COUNT];
		for (int i = 0; i < COUNT; i++) {
			out[i] = (parts & (1 << i)) != 0 ? 1f : Math.min(d, 0.98f);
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
		return partValues(p.getItemBySlot(EquipmentSlot.CHEST), integrityFraction(p));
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
	 * A hit took the worn suit from {@code before} to {@code after} integrity ({@link HulkbusterShield}): for every 15% step crossed ON THIS HIT, one more
	 * working piece breaks -- one of the part the hit struck if it has any left, else a random working one. Returns the pieces broken now.
	 */
	public static int onHit(ServerPlayer p, DamageSource source, float before, float after) {
		if (!wearing(p) || after >= before) {
			return 0;
		}
		int part = route(p, source, p.getRandom());
		// v0.17.7: by thresholds CROSSED, not by "as many as the integrity calls for" -- a pod heal (+10%, one piece back) can leave fewer
		// pieces broken than the integrity alone would say, and the old rule then re-broke a piece on the very next scratch
		return breakCrossed(p, part, before, after);
	}

	/** Break one piece per {@link #STEP} threshold the drop from {@code before} to {@code after} crossed, preferring {@code part}. Public for the gametests. */
	public static int breakCrossed(ServerPlayer p, int part, float before, float after) {
		float max = IronManEnergy.maxIntegrity(SUIT_ID);
		int crossed = piecesDueAt(after, max) - piecesDueAt(Math.min(before, max), max);
		return crossed <= 0 ? 0 : breakPieces(p, part, crossed);
	}

	/** Break pieces until as many are broken as {@code integrity} calls for, preferring {@code part}. Public for the gametests. */
	public static int breakDue(ServerPlayer p, int part, float integrity) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		if (!(chest.getItem() instanceof IronManArmorItem a) || !SUIT_ID.equals(a.suitId())) {
			return 0;
		}
		int broken = brokenPieces(chest), missing = missingPieces(chest);
		int due = piecesDueAt(integrity, IronManEnergy.maxIntegrity(SUIT_ID));
		return due > Integer.bitCount(broken) ? breakPieces(p, part, due - Integer.bitCount(broken)) : 0;
	}

	/** Break {@code n} more working pieces, the first of {@code part} if it has one. */
	private static int breakPieces(ServerPlayer p, int part, int n) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		if (!(chest.getItem() instanceof IronManArmorItem a) || !SUIT_ID.equals(a.suitId())) {
			return 0;
		}
		int broken = brokenPieces(chest), missing = missingPieces(chest);
		int made = 0;
		while (made < n) {
			int k = pickWorking(broken, part, p.getRandom());
			if (k < 0) {
				break;
			}
			broken |= 1 << k;
			made++;
			destroyed(p, k);
			part = -1; // a big hit that crosses several steps spreads beyond the part it struck
		}
		if (made > 0) {
			setPieces(chest, broken, missing);
		}
		return made;
	}

	/** A working piece of {@code part} (random), else any working piece (random), else -1. */
	public static int pickWorking(int broken, int part, RandomSource rnd) {
		List<Integer> own = new ArrayList<>(), any = new ArrayList<>();
		for (int k = 0; k < PIECES; k++) {
			if ((broken & (1 << k)) == 0) {
				any.add(k);
				if (partOf(k) == part) {
					own.add(k);
				}
			}
		}
		List<Integer> from = own.isEmpty() ? any : own;
		return from.isEmpty() ? -1 : from.get(rnd.nextInt(from.size()));
	}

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

	/** A destroyed piece blown off (2.5 s into a replacement): debris, smoke, a clank; it is gone from the suit until the new one docks. */
	public static void ejectPiece(ServerPlayer p, int k) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		if (!wearing(p)) {
			return;
		}
		int broken = brokenPieces(chest), missing = missingPieces(chest);
		if ((broken & (1 << k)) == 0 || (missing & (1 << k)) != 0) {
			return;
		}
		setPieces(chest, broken, missing | (1 << k));
		ServerLevel level = p.serverLevel();
		Vec3 at = partPos(p, partOf(k));
		com.projecthero.mod.ironman.entity.HulkbusterDebrisEntity.spawn(p, partOf(k), at);
		boolean drops = HulkbusterCallSchedule.limb(partOf(k)); // v0.18.11: a limb lets go and falls; the head / torso shell is still blown off
		level.sendParticles(drops ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.EXPLOSION, at.x, at.y, at.z, drops ? 16 : 1, 0, 0, 0, drops ? 0.2 : 0);
		level.sendParticles(drops ? ParticleTypes.SMOKE : ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, drops ? 5 : 16, 0.3, 0.3, 0.3, 0.04);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.PLAYERS, 1.0f, 0.5f);
		if (drops) {
			level.playSound(null, at.x, at.y, at.z, IronManSounds.RELEASE, SoundSource.PLAYERS, 1.0f, 0.7f);
		} else {
			level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5f, 1.3f);
		}
		IronManAbilityFx.play(p, IronManAbilityFx.HBM_EJECT, IronManAbilityFx.HBM_EJECT_TICKS);
	}

	/**
	 * The replacement for piece {@code k} has docked: whole again, and the suit heals {@link #POD_HEAL} of its max -- never past
	 * {@link #POD_HEAL_CAP} (a suit already there gains nothing).
	 */
	public static void restore(ServerPlayer p, int k) {
		if (!wearing(p)) {
			return;
		}
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		setPieces(chest, brokenPieces(chest) & ~(1 << k), missingPieces(chest) & ~(1 << k));
		float max = IronManEnergy.maxIntegrity(SUIT_ID);
		float now = IronManEnergy.integrity(p, SUIT_ID);
		float healed = healAfterPod(now, max);
		if (healed > now) {
			IronManEnergy.setIntegrity(p, SUIT_ID, healed);
		}
	}

	/** The integrity after a docked replacement: +{@link #POD_HEAL} of the max, capped at {@link #POD_HEAL_CAP} (never lowered). */
	public static float healAfterPod(float now, float max) {
		return Math.max(now, Math.min(now + POD_HEAL * max, POD_HEAL_CAP * max));
	}

	/** A random destroyed piece of the worn suit (an ejected one first), or -1. */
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
	 * up to {@link #FIELD_REPAIR_PIECES} destroyed pieces (random). Works on the suit's chestplate; returns the new integrity, or -1 with
	 * fewer than 3 charges.
	 */
	public static float fieldRepair(ItemStack chest, float integrity, long now, RandomSource rnd) {
		if (podCharges(chest, now) < POD_CHARGES_MAX) {
			return -1f;
		}
		setPods(chest, 0, now);
		int broken = brokenPieces(chest);
		for (int i = 0; i < FIELD_REPAIR_PIECES && broken != 0; i++) {
			List<Integer> ks = new ArrayList<>();
			for (int k = 0; k < PIECES; k++) {
				if ((broken & (1 << k)) != 0) {
					ks.add(k);
				}
			}
			broken &= ~(1 << ks.get(rnd.nextInt(ks.size())));
		}
		setPieces(chest, broken, missingPieces(chest) & broken);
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
			IronManEnergy.addEnergy(p, SUIT_ID, -CHEST_REGEN_PER_SECOND);
		}
		// a full repair (the Suit Platform) brings every piece back
		if (brokenPieces(chest) != 0 && IronManEnergy.integrity(p, SUIT_ID) >= IronManEnergy.maxIntegrity(SUIT_ID) - 0.5f) {
			setPieces(chest, 0, 0);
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


	// ======================================================================== older callers (the whole-suit Replacement Pod of a wreck)

	/** 1 for every part with a destroyed piece, else 0. */
	public static float[] raw(ItemStack chest) {
		return partValues(chest, 1f);
	}

	/** Parts at 0 in {@code d} get their pieces back. */
	public static void write(ItemStack chest, float[] d) {
		int broken = brokenPieces(chest);
		for (int k = 0; k < PIECES; k++) {
			if (d[partOf(k)] < 0.5f) {
				broken &= ~(1 << k);
			}
		}
		setPieces(chest, broken, missingPieces(chest) & broken);
	}

	public static float[] effective(float[] raw, float integrityFraction) {
		return raw.clone();
	}

	/** Every broken part (the old whole-suit pod's work list). */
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
