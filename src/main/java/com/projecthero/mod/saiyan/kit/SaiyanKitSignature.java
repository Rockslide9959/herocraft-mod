package com.projecthero.mod.saiyan.kit;

import static com.projecthero.mod.saiyan.kit.SaiyanKit.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanUltraInstinct;
import com.projecthero.mod.saiyan.kit.SaiyanKit.Run;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 (user-approved): every form but the apes has <b>three supers on Z</b> and <b>its own beam on hold G</b>. Z tapped is a
 * single-target strike ({@link #tapFor}), Z held an area blast ({@link #aoeFor}), Shift+Z a teleport strike ({@link #teleportFor});
 * hold G fires {@link #beamFor}. The new supers live in {@link SaiyanKitSupers} (its table has their numbers); these are the kept ones.
 * <pre>
 *   form          tap Z                          hold Z                    Shift+Z                     hold G (beam: dmg, cd)
 *   Base          Power Pole Strike 22-44 10 s   Spirit Bomb               Afterimage Strike*          Kamehameha
 *   Kaioken       Raise Kaioken + Attack 22-44 1 s Kaioken Burst*          Kaioken Blink Rush*         Kaioken Kamehameha 36-72** 20 s
 *   SSJ / Full    Meteor Smash 26-52 12 s        Explosive Wave*           Instant Transmission Smash* Super Kamehameha 45-90** 25 s
 *   SSJ2          Thunder Knee*                  Lightning Strike 28-56 12 s Lightning Blink*          Lightning Kamehameha 48-96 25 s
 *   SSJ3          Dragon Fist 45-90 20 s         Super Ki Storm*           Meteor Combination 27-54 12 s (blinks round)  Kamehameha
 *   SSJ4          Dragon Fist Explosion 30-60 15 s Red Ki Eruption*        Primal Blitz*               10x Kamehameha 45-90 25 s
 *   God           Divine Palm*                   God Ki Pulse 20-40 15 s   God Speed Strike*           God Kamehameha 50-100 25 s
 *   Blue          Meteor Crash 28-56 12 s        Blue Ki Nova*             Blue Blink Barrage*         Blue Kamehameha Surge 60-120 30 s
 *   Blue Kaioken  Blue Kaioken Rush 14-28 x3 12 s Kaioken x20 Burst*       x20 Flash Strike*           Kaioken x20 Kamehameha 70-140** 30 s
 *   UI -Sign-     Silver Palm*                   Silver Shockwave*         Blitz 18-36 12 s            Silver Kamehameha 50-100 25 s
 *   Mastered UI   Silver Impact*                 Blitz (Mastered) 24-48 8 s Silver Dragon Flash 50-100 20 s  Kamehameha
 *   * new in v0.18.7 (SaiyanKitSupers). ** Kaioken: +15% a step past x2 and costs 2 HP a step (at most 8); Full Power +15%;
 *     Kaioken x20 costs 8 HP (never below 1 heart). Kaioken steps down on the form wheel (hold H) now, not hold Z.
 * </pre>
 * A beam's damage is its total on someone who stays in it for a tap's 4 s, in pulses every 0.5 s.
 * v0.18.7 (user: "make all the beam attacks function similarly"): every beam times like the Kamehameha. Hold the key: it charges
 * 1.5 s at the least (let go sooner and it keeps charging), fires on its own at 10 s, and fires 4 s (held 1.5 s) to 7 s (held 10 s):
 * 8 to 14 pulses. Held past 1.5 s each pulse climbs smoothly to 2x at 10 s and the beam grows 30% wider, so a full 10 s charge deals
 * 3.5x the listed damage. {@link #beamFor} picks the beam hold G fires in each form; X while it charges is the Instant Kamehameha with any of them.
 * Every beam runs through the Kamehameha's code ({@link SaiyanKitKi#tickBeam}) with its own {@link Beam}, so they all clash
 * ({@code BeamClash.report} every live tick). Ultra Instinct's counter is automatic now ({@link SaiyanUltraInstinct}).
 */
public final class SaiyanKitSignature {
	private SaiyanKitSignature() {
	}

	// ---------------------------------------------------------------- ids
	public static final String KAIOKEN_KAME = "kaioken_kamehameha", SUPER_KAME = "super_kamehameha", LIGHTNING_KAME = "lightning_kamehameha",
			DRAGON_FIST = "dragon_fist", TEN_X = "ten_x_kamehameha", GOD_KAME = "god_kamehameha", BLUE_SURGE = "blue_kamehameha_surge",
			KAIOKEN_X20 = "kaioken_x20_kamehameha", SILVER_KAME = "silver_kamehameha", SILVER_DRAGON = "silver_dragon_flash";
	public static final String POWER_POLE = "power_pole", KAIOKEN_ATTACK = "kaioken_attack", METEOR_SMASH = "meteor_smash",
			LIGHTNING = "lightning_strike", METEOR_COMBO = "meteor_combination", DRAGON_EXPLOSION = "dragon_fist_explosion", GOD_PULSE = "god_pulse",
			METEOR_CRASH = "meteor_crash", BLUE_RUSH = "blue_kaioken_rush", BLITZ = "blitz", BLITZ_MASTERED = "blitz_mastered";
	/** v0.18.5 Kaioken rework: Z in Kaioken (SaiyanKaioken). */
	public static final String KAIOKEN_RAISE = "kaioken_raise";
	public static final int KAIOKEN_RAISE_CD = 20;
	public static final String[] ULTIMATES = { KAIOKEN_RAISE, KAIOKEN_KAME, SUPER_KAME, LIGHTNING_KAME, DRAGON_FIST, TEN_X, GOD_KAME, BLUE_SURGE, KAIOKEN_X20,
			SILVER_KAME, SILVER_DRAGON };
	public static final String[] STRONG = { POWER_POLE, KAIOKEN_ATTACK, METEOR_SMASH, LIGHTNING, METEOR_COMBO, DRAGON_EXPLOSION, GOD_PULSE,
			METEOR_CRASH, BLUE_RUSH, BLITZ, BLITZ_MASTERED };
	public static final String[] IDS = concat(concat(concat(ULTIMATES, STRONG), SaiyanKitSupers.IDS), VegetaKit.IDS); // v0.18.7: + the Prince's path

	private static String[] concat(String[] a, String[] b) {
		String[] out = java.util.Arrays.copyOf(a, a.length + b.length);
		System.arraycopy(b, 0, out, a.length, b.length);
		return out;
	}

	// ---------------------------------------------------------------- the beams
	/**
	 * A form beam. Hold the key: the glow is full in {@code charge} ticks (1.5 s or less, so a tap is always at full), and the timing is
	 * the Kamehameha's (v0.18.7, {@link SaiyanKitConfig#BEAM_MIN_CAST}). {@code width} is the half-width at full charge; {@code edge} the
	 * outer colour; {@code hp} health it costs as it fires; {@code walls} false = it goes through blocks; {@code chain} lightning jumps a
	 * pulse; {@code homing} it turns after its target. v0.18.7: the fixed fire time is gone (every beam fires 4-7 s by how long it was held).
	 */
	public record Beam(String id, float[] damage, int charge, double width, double range, int rgb, int edge, float hp, boolean walls,
			int chain, boolean homing, int minCast) {
		/** v0.18.7: {@code minCast} 0 = the shared {@link SaiyanKitConfig#BEAM_MIN_CAST}; Final Flash charges longer. */
		public Beam(String id, float[] damage, int charge, double width, double range, int rgb, int edge, float hp, boolean walls, int chain,
				boolean homing) {
			this(id, damage, charge, width, range, rgb, edge, hp, walls, chain, homing, 0);
		}

		/** Ticks from the key going down before it can fire. */
		public int cast() {
			return minCast > 0 ? minCast : SaiyanKitConfig.BEAM_MIN_CAST;
		}
	}

	// v0.18.7: charge 40 -> 30 (full by the 1.5 s minimum), the 10x Kamehameha 0 (instant) -> 30, the fixed fire times (2-6 s) gone
	public static final Beam KAIOKEN_KAME_BEAM = new Beam(KAIOKEN_KAME, new float[] { 36f, 72f }, 30, 1.2, 40, 0x6FC4FF, 0xFF3030, 2f, true, 0, false);
	public static final Beam SUPER_KAME_BEAM = new Beam(SUPER_KAME, new float[] { 45f, 90f }, 30, 1.8, 40, 0x8FE0FF, 0xFFD84A, 0f, true, 0, false);
	public static final Beam LIGHTNING_KAME_BEAM = new Beam(LIGHTNING_KAME, new float[] { 48f, 96f }, 30, 1.6, 40, 0x8FE0FF, 0xE8F6FF, 0f, true, 4, false);
	public static final Beam TEN_X_BEAM = new Beam(TEN_X, new float[] { 45f, 90f }, 30, 1.76, 40, 0xFF4A32, 0xFF9A3C, 0f, true, 0, false);
	public static final Beam GOD_KAME_BEAM = new Beam(GOD_KAME, new float[] { 50f, 100f }, 30, 1.6, 45, 0xFF3C50, 0xFFD84A, 0f, false, 0, false);
	public static final Beam BLUE_SURGE_BEAM = new Beam(BLUE_SURGE, new float[] { 60f, 120f }, 20, 1.5, 40, 0x3AB4FF, 0xC8F0FF, 0f, true, 0, false);
	public static final Beam KAIOKEN_X20_BEAM = new Beam(KAIOKEN_X20, new float[] { 70f, 140f }, 30, 2.0, 45, 0x3AB4FF, 0xFF2A2A, 8f, true, 0, false);
	public static final Beam SILVER_KAME_BEAM = new Beam(SILVER_KAME, new float[] { 50f, 100f }, 30, 1.4, 40, 0xDCE6F5, 0xFFFFFF, 0f, true, 0, true);
	private static final Beam[] BEAMS = { KAIOKEN_KAME_BEAM, SUPER_KAME_BEAM, LIGHTNING_KAME_BEAM, TEN_X_BEAM, GOD_KAME_BEAM, BLUE_SURGE_BEAM,
			KAIOKEN_X20_BEAM, SILVER_KAME_BEAM };
	/** Kaioken Kamehameha: +15% damage and +0.2 half-width a Kaioken level past I. Full Power's Super Kamehameha: +15%. */
	public static final float KAIOKEN_KAME_LEVEL = 0.15f, FULL_POWER_KAME = 1.15f;
	public static final double KAIOKEN_KAME_WIDEN = 0.2;
	/**
	 * Silver Kamehameha: the most its tip swings a tick toward the locked target, degrees (v0.18.5: 4 -> 9, so a target that sidesteps is
	 * visibly followed). The beam leaves the hands along the look and bends round to the tip ({@link #silverPath}).
	 */
	public static final double SILVER_TURN = 9.0;
	/** Silver Kamehameha: with nobody under the crosshair, it locks onto the nearest enemy within this many degrees of the look. */
	public static final double SILVER_LOCK_CONE = 70.0;
	/** Silver Kamehameha: the bent beam is this many straight pieces (server damage and client drawing alike). */
	public static final int SILVER_SEGMENTS = 12;

	/**
	 * v0.18.5 the Silver Kamehameha's bent path: a curve that leaves {@code from} along {@code look} and ends at {@code tip}, as
	 * {@code n + 1} points. The pull along the look is half the distance, so the bend is gentle for a target ahead and sweeping for one
	 * off to the side or round a corner.
	 */
	public static Vec3[] silverPath(Vec3 from, Vec3 look, Vec3 tip, int n) {
		double dist = tip.distanceTo(from);
		Vec3 ctrl = from.add(look.normalize().scale(dist * 0.5));
		Vec3[] pts = new Vec3[n + 1];
		for (int i = 0; i <= n; i++) {
			double s = i / (double) n, a = (1 - s) * (1 - s), b = 2 * (1 - s) * s, c = s * s;
			pts[i] = from.scale(a).add(ctrl.scale(b)).add(tip.scale(c));
		}
		return pts;
	}
	/** Lightning Kamehameha: each pulse jumps to enemies this close to the beam, for this share of the pulse. */
	public static final double LIGHTNING_KAME_JUMP = 6.0;
	public static final float LIGHTNING_KAME_SHARE = 0.5f;

	/** The Beam for {@code id}, or null if it isn't one. */
	public static Beam beamOf(String id) {
		for (Beam b : BEAMS) {
			if (b.id().equals(id)) {
				return b;
			}
		}
		return VegetaKit.beamOf(id); // v0.18.7: the Prince's beams
	}

	public static boolean beam(String id) {
		return beamOf(id) != null;
	}

	/** v0.18.7: the form's own beam (fired by hold G), or null for a form without one (Base, SSJ3, Mastered UI and the apes). */
	public static Beam formBeam(SaiyanForm f) {
		return beamOf(beamFor(f));
	}

	/**
	 * v0.18.7 (user-approved): hold G fires the form's own beam in place of the regular Kamehameha, with the shared timing (1.5 s at the
	 * least, 10 s auto-fire, 4-7 s of beam), slow walk, hover, clash report and block breaking. Base, SSJ3 and Mastered UI keep the
	 * regular Kamehameha ({@link SaiyanKit#BEAM}).
	 */
	public static String beamFor(SaiyanForm f) {
		return beamFor(f, false);
	}

	/** v0.18.7: the beam hold G fires in {@code f} on this path (the Prince's: {@link VegetaKit#beamFor}). */
	public static String beamFor(SaiyanForm f, boolean vegeta) {
		if (vegeta) {
			return VegetaKit.beamFor(f);
		}
		return switch (f) {
			case KAIOKEN_1, KAIOKEN_2, KAIOKEN_3, KAIOKEN_10, KAIOKEN_20 -> KAIOKEN_KAME;
			case SSJ, SSJ_FULL -> SUPER_KAME;
			case SSJ2 -> LIGHTNING_KAME;
			case SSJ4 -> TEN_X;
			case SSG -> GOD_KAME;
			case SSB -> BLUE_SURGE;
			case SSB_KAIOKEN -> KAIOKEN_X20;
			case UI_SIGN -> SILVER_KAME;
			default -> SaiyanKit.BEAM;
		};
	}

	// ---------------------------------------------------------------- the other numbers (damage at 0% and 100% Power, cooldowns in ticks)
	public static final float[] POWER_POLE_DMG = { 22f, 44f }, KAIOKEN_ATTACK_DMG = { 22f, 44f }, METEOR_SMASH_DMG = { 26f, 52f },
			LIGHTNING_DMG = { 28f, 56f }, METEOR_COMBO_HIT = { 2.5f, 5f }, METEOR_COMBO_BLAST = { 12f, 24f }, DRAGON_FIST_DMG = { 45f, 90f },
			DRAGON_EXPLOSION_DMG = { 30f, 60f }, DRAGON_EXPLOSION_SPLASH = { 15f, 30f }, GOD_PULSE_DMG = { 20f, 40f }, METEOR_CRASH_DMG = { 28f, 56f },
			BLUE_RUSH_DMG = { 14f, 28f }, SILVER_DRAGON_DMG = { 50f, 100f }, BLITZ_DMG = { 18f, 36f }, BLITZ_MASTERED_DMG = { 24f, 48f },
			COUNTER_DMG = { 16f, 32f };
	public static final int KAIOKEN_KAME_CD = 400, SUPER_KAME_CD = 500, LIGHTNING_KAME_CD = 500, DRAGON_FIST_CD = 400, TEN_X_CD = 500,
			GOD_KAME_CD = 500, BLUE_SURGE_CD = 600, KAIOKEN_X20_CD = 600, SILVER_KAME_CD = 500, SILVER_DRAGON_CD = 400;
	public static final int POWER_POLE_CD = 200, KAIOKEN_ATTACK_CD = 200, METEOR_SMASH_CD = 240, LIGHTNING_CD = 240, METEOR_COMBO_CD = 240,
			DRAGON_EXPLOSION_CD = 300, GOD_PULSE_CD = 300, METEOR_CRASH_CD = 240, BLUE_RUSH_CD = 240, BLITZ_CD = 240, BLITZ_MASTERED_CD = 160;
	public static final double POWER_POLE_REACH = 15.0, POWER_POLE_WIDTH = 1.0, POWER_POLE_SPLASH = 2.5, KAIOKEN_ATTACK_REACH = 10.0,
			KAIOKEN_ATTACK_WIDTH = 1.0, METEOR_SMASH_REACH = 12.0, METEOR_SMASH_SPLASH = 3.0, LIGHTNING_REACH = 24.0, LIGHTNING_JUMP = 5.0,
			METEOR_COMBO_REACH = 12.0, DRAGON_FIST_REACH = 50.0, DRAGON_EXPLOSION_REACH = 50.0, // v0.18.7 (user: "make the range 50 blocks"; were 16 / 12)
			 DRAGON_EXPLOSION_RADIUS = 4.0,
			GOD_PULSE_RADIUS = 8.0, METEOR_CRASH_REACH = 6.0, BLUE_RUSH_REACH = 12.0, SILVER_DRAGON_REACH = 20.0;
	public static final int LIGHTNING_JUMPS = 3, BLUE_RUSH_STRIKES = 3, BLUE_RUSH_GAP = 4, METEOR_COMBO_HITS = 6, SILVER_DRAGON_HITS = 8;
	public static final float GOD_PULSE_HEAL = 4f;
	/** Power Pole: the staff grows over these ticks, the slam lands on {@link #POWER_POLE_SLAM}, it is back by {@link #POWER_POLE_END}. */
	public static final int POWER_POLE_SLAM = 9, POWER_POLE_END = 20;
	/** Meteor Crash: the kick's share, each of the 3 air hits', and the slam's (20 + 3 x 15 + 35 = 100%). */
	public static final float METEOR_CRASH_KICK = 0.2f, METEOR_CRASH_AIR = 0.15f, METEOR_CRASH_SLAM = 0.35f;
	/** The Blitz: up to 25 blocks ahead; everyone in an 8-wide, 8-tall corridor along the path is struck once, this many ticks later. */
	public static final double BLITZ_RANGE = 25.0, BLITZ_WIDTH = 8.0, BLITZ_HEIGHT = 8.0;
	public static final int BLITZ_DELAY = 8;
	/** Ultra Instinct's automatic counter (v0.18.5; was the Shift+Z stance): within this, once every so many ticks (Mastered counters more). */
	public static final double COUNTER_REACH = 8.0;
	public static final int COUNTER_GAP = 12, COUNTER_MASTERED_GAP = 10;
	public static final int KAIOKEN_COLOR = 0xFF3030, GOD_COLOR = 0xFF3C50, POLE_COLOR = 0xC8102E, DRAGON_GOLD = 0xFFC832, DRAGON_RED = 0xFF3A22;

	/** v0.18.7 (user-approved): Z tapped in this form: its single-target super (Kaioken: Raise Kaioken + the Kaioken Attack). */
	public static String tapFor(SaiyanForm f) {
		return tapFor(f, false);
	}

	/** v0.18.7: Z tapped in {@code f} on this path (the Prince's swaps the Goku-only moves, {@link VegetaKit#tapFor}). */
	public static String tapFor(SaiyanForm f, boolean vegeta) {
		if (vegeta) {
			String v = VegetaKit.tapFor(f);
			if (v != null) {
				return v;
			}
		}
		return switch (f) {
			case KAIOKEN_1, KAIOKEN_2, KAIOKEN_3, KAIOKEN_10, KAIOKEN_20 -> KAIOKEN_RAISE;
			case SSJ, SSJ_FULL -> METEOR_SMASH;
			case SSJ2 -> SaiyanKitSupers.THUNDER_KNEE;
			case SSJ3 -> DRAGON_FIST;
			case SSJ4 -> DRAGON_EXPLOSION;
			case SSG -> SaiyanKitSupers.DIVINE_PALM;
			case SSB -> METEOR_CRASH;
			case SSB_KAIOKEN -> BLUE_RUSH;
			case UI_SIGN -> SaiyanKitSupers.SILVER_PALM;
			case MASTERED_UI -> SaiyanKitSupers.SILVER_IMPACT;
			default -> POWER_POLE;
		};
	}

	/** v0.18.7: Z held in this form: its area super (Base: the Spirit Bomb, still held to gather and let go to throw). */
	public static String aoeFor(SaiyanForm f) {
		return aoeFor(f, false);
	}

	/** v0.18.7: Z held in {@code f} on this path (the Prince's Base: Final Flash, {@link VegetaKit#aoeFor}). */
	public static String aoeFor(SaiyanForm f, boolean vegeta) {
		if (vegeta) {
			String v = VegetaKit.aoeFor(f);
			if (v != null) {
				return v;
			}
		}
		return switch (f) {
			case KAIOKEN_1, KAIOKEN_2, KAIOKEN_3, KAIOKEN_10, KAIOKEN_20 -> SaiyanKitSupers.KAIOKEN_BURST;
			case SSJ, SSJ_FULL -> SaiyanKitSupers.EXPLOSIVE_WAVE;
			case SSJ2 -> LIGHTNING;
			case SSJ3 -> SaiyanKitSupers.KI_STORM;
			case SSJ4 -> SaiyanKitSupers.RED_ERUPTION;
			case SSG -> GOD_PULSE;
			case SSB -> SaiyanKitSupers.BLUE_NOVA;
			case SSB_KAIOKEN -> SaiyanKitSupers.X20_BURST;
			case UI_SIGN -> SaiyanKitSupers.SILVER_SHOCKWAVE;
			case MASTERED_UI -> BLITZ_MASTERED;
			default -> SPIRIT_BOMB;
		};
	}

	/** v0.18.7: Shift+Z in this form: its teleport super. */
	public static String teleportFor(SaiyanForm f) {
		return teleportFor(f, false);
	}

	/** v0.18.7: Shift+Z in {@code f} on this path ({@link VegetaKit#teleportFor}). */
	public static String teleportFor(SaiyanForm f, boolean vegeta) {
		if (vegeta) {
			String v = VegetaKit.teleportFor(f);
			if (v != null) {
				return v;
			}
		}
		return switch (f) {
			case KAIOKEN_1, KAIOKEN_2, KAIOKEN_3, KAIOKEN_10, KAIOKEN_20 -> SaiyanKitSupers.KAIOKEN_BLINK;
			case SSJ, SSJ_FULL -> SaiyanKitSupers.IT_SMASH;
			case SSJ2 -> SaiyanKitSupers.LIGHTNING_BLINK;
			case SSJ3 -> METEOR_COMBO;
			case SSJ4 -> SaiyanKitSupers.PRIMAL_BLITZ;
			case SSG -> SaiyanKitSupers.GOD_SPEED;
			case SSB -> SaiyanKitSupers.BLUE_BARRAGE;
			case SSB_KAIOKEN -> SaiyanKitSupers.X20_FLASH;
			case UI_SIGN -> BLITZ;
			case MASTERED_UI -> SILVER_DRAGON;
			default -> SaiyanKitSupers.AFTERIMAGE_STRIKE;
		};
	}

	public static boolean is(String id) {
		for (String s : IDS) {
			if (s.equals(id)) {
				return true;
			}
		}
		return false;
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case KAIOKEN_KAME -> KAIOKEN_KAME_CD;
			case KAIOKEN_RAISE -> KAIOKEN_RAISE_CD;
			case SUPER_KAME -> SUPER_KAME_CD;
			case LIGHTNING_KAME -> LIGHTNING_KAME_CD;
			case DRAGON_FIST -> DRAGON_FIST_CD;
			case TEN_X -> TEN_X_CD;
			case GOD_KAME -> GOD_KAME_CD;
			case BLUE_SURGE -> BLUE_SURGE_CD;
			case KAIOKEN_X20 -> KAIOKEN_X20_CD;
			case SILVER_KAME -> SILVER_KAME_CD;
			case SILVER_DRAGON -> SILVER_DRAGON_CD;
			case POWER_POLE -> POWER_POLE_CD;
			case KAIOKEN_ATTACK -> KAIOKEN_ATTACK_CD;
			case METEOR_SMASH -> METEOR_SMASH_CD;
			case LIGHTNING -> LIGHTNING_CD;
			case METEOR_COMBO -> METEOR_COMBO_CD;
			case DRAGON_EXPLOSION -> DRAGON_EXPLOSION_CD;
			case GOD_PULSE -> GOD_PULSE_CD;
			case METEOR_CRASH -> METEOR_CRASH_CD;
			case BLUE_RUSH -> BLUE_RUSH_CD;
			case BLITZ -> BLITZ_CD;
			case BLITZ_MASTERED -> BLITZ_MASTERED_CD;
			default -> VegetaKit.is(id) ? VegetaKit.maxCooldown(id) : SaiyanKitSupers.maxCooldown(id); // v0.18.7
		};
	}

	// ---------------------------------------------------------------- state outside a Run (cleared with the kit)

	/** A Blitz's delayed strikes: everyone passed, struck at {@code at}. Holds creatures and a level: dropped by {@link #clearSessionState}. */
	private record Burst(UUID owner, ServerLevel level, List<LivingEntity> targets, long at, float damage) {
	}

	private static final List<Burst> BURSTS = new ArrayList<>();
	/** The last counter's game time per Saiyan. */
	private static final java.util.Map<UUID, Long> LAST_COUNTER = new java.util.concurrent.ConcurrentHashMap<>();

	static void clearSessionState() {
		BURSTS.clear();
		LAST_COUNTER.clear();
	}

	static void forget(UUID id) {
		BURSTS.removeIf(b -> b.owner().equals(id));
		LAST_COUNTER.remove(id);
	}

	static void serverTick(MinecraftServer server) {
		if (BURSTS.isEmpty()) {
			return;
		}
		for (Burst b : new ArrayList<>(BURSTS)) {
			if (b.level().getGameTime() < b.at()) {
				continue;
			}
			BURSTS.remove(b);
			ServerPlayer p = server.getPlayerList().getPlayer(b.owner());
			if (p == null || p.level() != b.level()) {
				continue;
			}
			for (LivingEntity e : b.targets()) {
				if (e.isAlive() && e.level() == b.level()) {
					e.invulnerableTime = 0;
					if (strike(p, e, e.position().add(p.getLookAngle().scale(-1)), b.damage(), 0.5, 0.2, true)) {
						fx(p, SaiyanKitFxPayload.IMPACT, e.getId(), centre(e), p.getLookAngle(), 1.5f, SaiyanUltraInstinct.SILVER, 0);
					}
				}
			}
			if (!b.targets().isEmpty()) {
				sound(p, SaiyanKitSounds.PUNCH_HEAVY, 0.9f, 1.25f);
			}
		}
	}

	// ---------------------------------------------------------------- dispatch

	/** A key went down for one of these moves (cooldown and busy already checked). */
	static void press(ServerPlayer p, String id) {
		Beam b = beamOf(id);
		if (b != null) {
			// v0.18.7: Final Flash starts from a held Z, whose ticks count toward its charge
			SaiyanKitKi.beamStart(p, id, VegetaKit.FINAL_FLASH.equals(id) ? com.projecthero.mod.saiyan.SaiyanAbilityManager.Z_HOLD_TICKS : 0);
			return;
		}
		if (VegetaKit.is(id)) {
			VegetaKit.press(p, id); // v0.18.7: the Prince's own moves
			return;
		}
		switch (id) {
			case POWER_POLE -> powerPole(p);
			case KAIOKEN_ATTACK -> kaiokenAttack(p, KAIOKEN_ATTACK);
			case METEOR_SMASH -> meteorSmash(p);
			case LIGHTNING -> lightning(p);
			case METEOR_COMBO -> meteorCombo(p);
			case DRAGON_FIST -> dragonFist(p, DRAGON_FIST);
			case DRAGON_EXPLOSION -> dragonFist(p, DRAGON_EXPLOSION);
			case GOD_PULSE -> godPulse(p);
			case METEOR_CRASH -> meteorCrash(p);
			case BLUE_RUSH -> blueRush(p);
			case SILVER_DRAGON -> silverDragon(p);
			case BLITZ, BLITZ_MASTERED -> blitz(p, id);
			default -> SaiyanKitSupers.press(p, id); // v0.18.7: the new supers
		}
	}

	/** Every tick of a running move of this class; false if it isn't one. */
	static boolean tick(ServerPlayer p, Run r, long age) {
		if (beam(r.id)) {
			SaiyanKitKi.tickBeam(p, r, p.level().getGameTime());
			return true;
		}
		switch (r.id) {
			case POWER_POLE -> tickPowerPole(p, r, age);
			case METEOR_SMASH -> tickMeteorSmash(p, r, age);
			case METEOR_COMBO -> tickMeteorCombo(p, r, age);
			case DRAGON_FIST, DRAGON_EXPLOSION -> tickDragonFist(p, r, age);
			case METEOR_CRASH -> tickMeteorCrash(p, r, age);
			case BLUE_RUSH -> tickBlueRush(p, r, age);
			case SILVER_DRAGON -> tickSilverDragon(p, r, age);
			default -> {
				return SaiyanKitSupers.tick(p, r, age) || VegetaKit.tick(p, r, age);
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- Base, Shift+Z: Power Pole Strike

	/** The staff shoots up, grows to 15 blocks (less if a wall is nearer) and slams down along the look: everyone on the line, and a splash at the tip. */
	private static void powerPole(ServerPlayer p) {
		cooldown(p, POWER_POLE);
		Run r = begin(p, POWER_POLE, true);
		Vec3 flat = SaiyanKitKi.explosionForward(p);
		Vec3 from = p.position().add(0, 0.6, 0);
		double reach = POWER_POLE_REACH;
		var wall = p.level().clip(new ClipContext(from, from.add(flat.scale(POWER_POLE_REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (wall.getType() != HitResult.Type.MISS) {
			reach = Math.max(2.0, wall.getLocation().distanceTo(from));
		}
		r.dir = flat;
		r.origin = p.position();
		r.charge = (float) reach;
		anim(p, ANIM_POLE);
		fx(p, SaiyanKitFxPayload.POLE, p.getId(), p.position(), flat, (float) reach, POLE_COLOR, POWER_POLE_END);
		sound(p, SaiyanKitSounds.WHOOSH, 0.7f, 0.7f);
	}

	private static void tickPowerPole(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		if (age == POWER_POLE_SLAM) {
			Vec3 from = r.origin.add(0, 0.6, 0);
			Vec3 tip = from.add(r.dir.scale(r.charge));
			float dmg = damage(p, POWER_POLE_DMG);
			var hit = along(p, from, tip, POWER_POLE_WIDTH);
			for (LivingEntity e : hit) {
				if (strike(p, e, r.origin, dmg, 0.4, 0.5, true, true)) {
					impact(p, e, 1.3f);
				}
			}
			Vec3 ground = SaiyanKitMelee.groundBelow(level(p), tip.add(0, 0.4, 0));
			for (LivingEntity e : around(p, ground.add(0, 0.5, 0), POWER_POLE_SPLASH)) {
				if (!hit.contains(e) && HeroTargets.isHostile(p, e) && strike(p, e, ground, dmg * 0.5f, 0.8, 0.4, false)) {
					impact(p, e, 0.9f);
				}
			}
			fxAt(level(p), ground, SaiyanKitFxPayload.CRATER, p.getId(), ground, Vec3.ZERO, 2.5f, POLE_COLOR, 1);
			soundAt(level(p), ground, SaiyanKitSounds.BOOM, 0.7f, 1.1f);
			sound(p, SaiyanKitSounds.PUNCH_HEAVY, 0.8f, 0.8f);
		}
		if (age >= POWER_POLE_END) {
			end(p, r);
		}
	}

	// ---------------------------------------------------------------- Kaioken, Shift+Z: Kaioken Attack

	/** A red streak 10 blocks straight ahead, through everyone in the line, each hit once (at the current step's Power). */
	static void kaiokenAttack(ServerPlayer p, String id) {
		cooldown(p, id);
		Vec3 from = p.position();
		Vec3 look = p.getLookAngle();
		Vec3 dir = new Vec3(look.x, Math.max(-0.4, Math.min(0.4, look.y)), look.z).normalize();
		Vec3 to = from;
		for (double d = 0.5; d <= KAIOKEN_ATTACK_REACH; d += 0.5) {
			Vec3 at = from.add(dir.scale(d));
			if (!SaiyanKitMelee.clear(p, at)) {
				break;
			}
			to = at;
		}
		Vec3 mid = new Vec3(0, p.getBbHeight() * 0.5, 0);
		float dmg = damage(p, KAIOKEN_ATTACK_DMG);
		for (LivingEntity e : along(p, from.add(mid), to.add(mid), KAIOKEN_ATTACK_WIDTH)) {
			if (strike(p, e, from, dmg, 0.8, 0.25, true, true)) {
				impact(p, e, 1.2f);
			}
		}
		begin(p, id, true);
		anim(p, ANIM_DASH);
		ghost(p, from, to, KAIOKEN_COLOR);
		p.teleportTo(to.x, to.y, to.z);
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		fallSafe(p);
		sound(p, SaiyanKitSounds.VANISH, 0.6f, 0.8f);
		sound(p, SaiyanKitSounds.FINISHER, 0.7f, 1.1f);
	}

	// ---------------------------------------------------------------- SSJ, Shift+Z: Meteor Smash

	private static void meteorSmash(ServerPlayer p) {
		LivingEntity t = target(p, METEOR_SMASH_REACH);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, METEOR_SMASH);
		Run r = begin(p, METEOR_SMASH, true);
		r.target = t;
		Vec3 from = p.position();
		Vec3 above = t.position().add(0, t.getBbHeight() + 1.6, 0);
		anim(p, ANIM_LEAP);
		ghost(p, from, above, hitColor(Saiyan.form(p)));
		p.teleportTo(above.x, above.y, above.z);
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		fallSafe(p);
		sound(p, SaiyanKitSounds.WHOOSH, 0.7f, 0.9f);
	}

	private static void tickMeteorSmash(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		if (age == 2) {
			anim(p, ANIM_SMASH);
		}
		if (age == 5) {
			LivingEntity t = r.target;
			Vec3 at = t != null && t.isAlive() ? t.position() : p.position();
			float dmg = damage(p, METEOR_SMASH_DMG);
			if (t != null && strike(p, t, p.position(), dmg, 0.6, -0.6, true, true)) {
				impact(p, t, 1.6f);
			}
			for (LivingEntity e : around(p, at, METEOR_SMASH_SPLASH)) {
				if (e != t && HeroTargets.isHostile(p, e) && strike(p, e, at, dmg * 0.5f, 0.9, 0.3, false)) {
					impact(p, e, 0.8f);
				}
			}
			fxAt(level(p), at, SaiyanKitFxPayload.SHOCKWAVE, p.getId(), at, Vec3.ZERO, (float) METEOR_SMASH_SPLASH, hitColor(Saiyan.form(p)), 0);
			p.teleportTo(at.x, at.y, at.z);
			sound(p, SaiyanKitSounds.PUNCH_HEAVY, 0.9f, 0.8f);
		}
		if (age >= 9) {
			end(p, r);
			fallSafe(p);
		}
	}

	// ---------------------------------------------------------------- SSJ2, Shift+Z: Lightning Strike

	private static void lightning(ServerPlayer p) {
		LivingEntity t = target(p, LIGHTNING_REACH);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, LIGHTNING);
		begin(p, LIGHTNING, true);
		anim(p, ANIM_FLARE);
		float dmg = damage(p, LIGHTNING_DMG);
		Vec3 c = centre(t);
		fx(p, SaiyanKitFxPayload.LIGHTNING, t.getId(), c.add(0, 14, 0), c, 1.6f, 0xBFE6FF, 0);
		strike(p, t, c, dmg, 0.3, 0.0, false);
		impact(p, t, 1.4f);
		List<LivingEntity> near = around(p, c, LIGHTNING_JUMP);
		near.removeIf(e -> e == t || !HeroTargets.isHostile(p, e));
		near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(t)));
		for (LivingEntity e : near.subList(0, Math.min(LIGHTNING_JUMPS, near.size()))) {
			fx(p, SaiyanKitFxPayload.LIGHTNING, e.getId(), c, centre(e), 1f, 0x9FD8FF, 0);
			strike(p, e, c, dmg * 0.5f, 0.2, 0.0, false);
		}
		soundAt(level(p), c, net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, 0.7f, 1.3f);
	}

	// ---------------------------------------------------------------- SSJ3, Shift+Z: Meteor Combination

	/** In front of the target in a blink, six blows two ticks apart, then a Ki blast point-blank that throws them away. */
	private static void meteorCombo(ServerPlayer p) {
		LivingEntity t = target(p, METEOR_COMBO_REACH);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, METEOR_COMBO);
		Run r = begin(p, METEOR_COMBO, true);
		r.target = t;
		blinkBeside(p, t, p.position().subtract(t.position()), hitColor(Saiyan.form(p)));
		fallSafe(p);
	}

	private static void tickMeteorCombo(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		LivingEntity t = r.target;
		if (t == null || !t.isAlive() || t.level() != p.level()) {
			end(p, r);
			fallSafe(p);
			return;
		}
		face(p, t);
		if (!isBoss(t)) {
			t.setDeltaMovement(0, Math.min(0.0, t.getDeltaMovement().y), 0);
			t.hurtMarked = true;
		}
		if (age >= 2 && age % 2 == 0 && r.stage < METEOR_COMBO_HITS) {
			int n = r.stage++;
			if (n > 0) { // v0.18.7: a teleport combo, each blow from a new side (blinks round the target, never into a block or lava)
				SaiyanKitSupers.hop(p, t, Vec3.directionFromRotation(0f, p.getYRot() + 180f + n * 137f), hitColor(Saiyan.form(p)));
			}
			anim(p, new int[] { ANIM_JAB_R, ANIM_JAB_L, ANIM_KICK, ANIM_HOOK, ANIM_JAB_R, ANIM_CLAW_FINISH }[n % 6]);
			t.invulnerableTime = 0;
			if (strike(p, t, p.position(), damage(p, METEOR_COMBO_HIT), 0.0, 0.0, true)) {
				impact(p, t, 0.7f);
			}
			sound(p, SaiyanKitSounds.PUNCH_LIGHT, 0.55f, 1.0f + n * 0.06f);
		}
		if (age == 2 + METEOR_COMBO_HITS * 2L) {
			anim(p, ANIM_EXPLOSION);
		}
		if (age == 4 + METEOR_COMBO_HITS * 2L) {
			t.invulnerableTime = 0;
			Vec3 c = centre(t);
			if (strike(p, t, p.position(), damage(p, METEOR_COMBO_BLAST), 1.6, 0.35, false, true)) {
				impact(p, t, 1.8f);
			}
			fxAt(level(p), c, SaiyanKitFxPayload.SHOT_END, p.getId(), c, Vec3.ZERO, 2.4f, kiColor(Saiyan.form(p)), -1);
			sound(p, SaiyanKitSounds.BLAST, 1.0f, 0.8f);
		}
		if (age >= 10 + METEOR_COMBO_HITS * 2L) {
			end(p, r);
			fallSafe(p);
		}
	}

	// ---------------------------------------------------------------- SSJ3 Z: Dragon Fist; SSJ4 Shift+Z: Dragon Fist Explosion

	/**
	 * v0.18.7 (user: "increase the range for the dragon fist moves, make the range 50 blocks"): both Dragon Fists lock on to the creature
	 * under the crosshair (or the nearest one close to the look) up to {@link #DRAGON_FIST_REACH} away, through no wall; with none there
	 * is nothing to fire at, so no cooldown. The dragon then flies at that target from wherever the dash ends.
	 */
	private static void dragonFist(ServerPlayer p, String id) {
		LivingEntity t = SaiyanKitMelee.crosshairTarget(p, DRAGON_EXPLOSION.equals(id) ? DRAGON_EXPLOSION_REACH : DRAGON_FIST_REACH);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, id);
		Run r = begin(p, id, true);
		r.target = t;
		r.dir = p.getLookAngle();
		anim(p, ANIM_DRAGON_FIST);
		fx(p, SaiyanKitFxPayload.TRAIL, p.getId(), Vec3.ZERO, Vec3.ZERO, 1f, DRAGON_EXPLOSION.equals(id) ? DRAGON_RED : DRAGON_GOLD, 10);
		sound(p, SaiyanKitSounds.WHOOSH, 0.7f, 0.85f);
		fallSafe(p);
	}

	private static void tickDragonFist(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		if (age < 4) {
			AbilityHelpers.launchSelf(p, r.dir.scale(0.9));
			return;
		}
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		if (age == 5) {
			if (DRAGON_FIST.equals(r.id)) {
				SaiyanKitMelee.dragonFist(p, null, damage(p, DRAGON_FIST_DMG), 0f, DRAGON_FIST_REACH, DRAGON_GOLD, aimAt(p, r.target));
			} else {
				dragonExplosion(p, aimAt(p, r.target));
			}
		}
		if (age >= 10) {
			end(p, r);
			fallSafe(p);
		}
	}

	/** The way from the fist to the locked target (the look if it is gone). */
	private static Vec3 aimAt(ServerPlayer p, LivingEntity t) {
		if (t == null || !t.isAlive() || t.level() != p.level()) {
			return p.getLookAngle();
		}
		Vec3 d = centre(t).subtract(p.getEyePosition().add(0, -0.3, 0));
		return d.lengthSqr() < 1.0e-4 ? p.getLookAngle() : d.normalize();
	}

	/** Super Saiyan 4: a red dragon punches out to the first enemy (or 50 blocks) and bursts there, hurting everyone round it. */
	private static void dragonExplosion(ServerPlayer p, Vec3 look) {
		Vec3 from = p.getEyePosition().add(0, -0.3, 0);
		Vec3 far = from.add(look.scale(DRAGON_EXPLOSION_REACH));
		var wall = p.level().clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = wall.getType() == HitResult.Type.MISS ? far : wall.getLocation();
		LivingEntity first = null;
		double best = Double.MAX_VALUE;
		for (LivingEntity e : along(p, from, end, SaiyanKitConfig.DRAGON_WIDTH)) {
			double d = e.distanceToSqr(from);
			if (d < best) {
				best = d;
				first = e;
			}
		}
		Vec3 at = first != null ? centre(first) : end;
		fx(p, SaiyanKitFxPayload.DRAGON, p.getId(), from, at, (float) SaiyanKitConfig.DRAGON_WIDTH, DRAGON_RED, 16);
		sound(p, SaiyanKitSounds.BEAM_FIRE, 0.6f, 1.1f);
		if (first != null && strike(p, first, p.position(), damage(p, DRAGON_EXPLOSION_DMG), SaiyanKitConfig.RUSH_KNOCKBACK * 1.2, SaiyanKitConfig.RUSH_LIFT, true, true)) {
			impact(p, first, 1.8f);
		}
		float splash = damage(p, DRAGON_EXPLOSION_SPLASH);
		for (LivingEntity e : around(p, at, DRAGON_EXPLOSION_RADIUS)) {
			if (e != first && HeroTargets.isHostile(p, e) && strike(p, e, at, splash, 1.0, 0.35, false)) {
				impact(p, e, 1.0f);
			}
		}
		fxAt(level(p), at, SaiyanKitFxPayload.SHOT_END, p.getId(), at, Vec3.ZERO, 3.0f, DRAGON_RED, -1);
		fxAt(level(p), at, SaiyanKitFxPayload.DOME, p.getId(), at, Vec3.ZERO, (float) DRAGON_EXPLOSION_RADIUS, DRAGON_RED, 0);
		soundAt(level(p), at, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 1.0f);
	}

	// ---------------------------------------------------------------- God, Shift+Z: God Ki Pulse

	private static void godPulse(ServerPlayer p) {
		cooldown(p, GOD_PULSE);
		begin(p, GOD_PULSE, true);
		anim(p, ANIM_KIAI);
		Vec3 at = p.position();
		shockwave(p, (float) GOD_PULSE_RADIUS, GOD_COLOR);
		float dmg = damage(p, GOD_PULSE_DMG);
		for (LivingEntity e : around(p, at.add(0, 1, 0), GOD_PULSE_RADIUS)) {
			if (HeroTargets.isHostile(p, e)) {
				if (strike(p, e, at, dmg, 1.0, 0.25, false)) {
					impact(p, e, 1f);
				}
			}
		}
		p.heal(GOD_PULSE_HEAL);
		for (Player ally : p.level().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(GOD_PULSE_RADIUS))) {
			if (ally != p && ally.isAlive() && !ally.isSpectator() && !HeroTargets.isHostile(p, ally)) {
				ally.heal(GOD_PULSE_HEAL);
			}
		}
		sound(p, SaiyanKitSounds.BLAST, 0.8f, 0.7f);
	}

	// ---------------------------------------------------------------- Blue, Shift+Z: Meteor Crash

	/** Kick them up, blink after them for three hits from three sides as they rise, then from above slam them into the ground. */
	private static void meteorCrash(ServerPlayer p) {
		LivingEntity t = SaiyanKitMelee.crosshairTarget(p, METEOR_CRASH_REACH);
		t = t != null ? t : nearestInFront(p, METEOR_CRASH_REACH);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, METEOR_CRASH);
		Run r = begin(p, METEOR_CRASH, true);
		r.target = t;
		anim(p, ANIM_FLIP_KICK);
		if (strike(p, t, p.position(), damage(p, METEOR_CRASH_DMG) * METEOR_CRASH_KICK, 0.0, 0.0, true)) {
			impact(p, t, 1.1f);
			sound(p, SaiyanKitSounds.PUNCH_HEAVY, 0.65f, 1.05f);
		}
		fallSafe(p);
	}

	private static void tickMeteorCrash(ServerPlayer p, Run r, long age) {
		LivingEntity t = r.target;
		p.resetFallDistance();
		if (t == null || !t.isAlive() || t.level() != p.level() || age > 50 || t.distanceTo(p) > 24.0) {
			end(p, r);
			fallSafe(p);
			return;
		}
		boolean boss = isBoss(t);
		t.resetFallDistance();
		if (age < 16 && !boss) {
			t.setDeltaMovement(0, age <= 9 ? 0.9 : 0.04, 0);
			t.hurtMarked = true;
		}
		float total = damage(p, METEOR_CRASH_DMG);
		int rgb = hitColor(Saiyan.form(p));
		if (age == 4 || age == 7 || age == 10) {
			// a blink to one side of them and a blow, each from a new side
			int n = (int) (age - 4) / 3;
			Vec3 side = Vec3.directionFromRotation(0f, p.getYRot() + 90f + n * 120f).scale(t.getBbWidth() * 0.5 + 0.9);
			Vec3 spot = t.position().add(side).add(0, t.getBbHeight() * 0.2, 0);
			if (SaiyanKitMelee.clear(p, spot)) {
				ghost(p, p.position(), spot, rgb);
				p.teleportTo(spot.x, spot.y, spot.z);
			}
			face(p, t);
			anim(p, n == 1 ? ANIM_KICK : n == 0 ? ANIM_JAB_R : ANIM_HOOK);
			t.invulnerableTime = 0;
			if (strike(p, t, p.position(), total * METEOR_CRASH_AIR, 0.0, 0.0, true)) {
				impact(p, t, 1.0f);
			}
			sound(p, SaiyanKitSounds.PUNCH_HEAVY, 0.6f, 1.0f + n * 0.1f);
		}
		if (age >= 4 && age < 16) {
			AbilityHelpers.launchSelf(p, Vec3.ZERO);
		}
		if (age == 13) {
			Vec3 spot = t.position().add(0, t.getBbHeight() + 0.35, 0);
			if (SaiyanKitMelee.clear(p, spot)) {
				ghost(p, p.position(), spot, rgb);
				p.teleportTo(level(p), spot.x, spot.y, spot.z, p.getYRot(), 60f);
			}
			anim(p, ANIM_SMASH);
		}
		if (age == 16) {
			t.invulnerableTime = 0;
			if (strike(p, t, p.position(), total * METEOR_CRASH_SLAM, 0.0, 0.0, true, true)) {
				impact(p, t, 1.8f);
				sound(p, SaiyanKitSounds.FINISHER, 0.75f, 0.9f);
			}
			if (!boss) {
				t.setDeltaMovement(0, -2.2, 0);
				t.hurtMarked = true;
			}
			AbilityHelpers.launchSelf(p, p.getLookAngle().multiply(1, 0, 1).normalize().scale(-0.28).add(0, -0.1, 0));
		}
		if (age > 16 && (boss || t.onGround() || t.isInWater() || age >= 50)) {
			Vec3 at = SaiyanKitMelee.groundBelow(level(p), t.position());
			fxAt(level(p), at, SaiyanKitFxPayload.CRATER, p.getId(), at, Vec3.ZERO, 3.0f, rgb, 1);
			soundAt(level(p), at, SaiyanKitSounds.BOOM, 0.6f, 1.0f);
			end(p, r);
			fallSafe(p);
		}
	}

	// ---------------------------------------------------------------- Blue Kaioken, Shift+Z: Blue Kaioken Rush

	private static void blueRush(ServerPlayer p) {
		List<LivingEntity> foes = around(p, p.position(), BLUE_RUSH_REACH);
		foes.removeIf(e -> !HeroTargets.isHostile(p, e));
		if (foes.isEmpty()) {
			LivingEntity t = target(p, BLUE_RUSH_REACH);
			if (t != null) {
				foes.add(t);
			}
		}
		if (foes.isEmpty()) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		foes.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		cooldown(p, BLUE_RUSH);
		Run r = begin(p, BLUE_RUSH, true);
		r.targets = new ArrayList<>(foes.subList(0, Math.min(BLUE_RUSH_STRIKES, foes.size())));
		fallSafe(p);
	}

	private static void tickBlueRush(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		if (age % BLUE_RUSH_GAP == 0 && r.stage < BLUE_RUSH_STRIKES) {
			int n = r.stage++;
			LivingEntity t = null;
			for (int k = 0; k < r.targets.size() && t == null; k++) {
				LivingEntity c = r.targets.get((n + k) % r.targets.size());
				if (c.isAlive() && c.level() == p.level()) {
					t = c;
				}
			}
			if (t != null) {
				Vec3 spot = blinkBeside(p, t, p.position().subtract(t.position()), 0x5AB0FF);
				anim(p, n % 2 == 0 ? ANIM_JAB_R : ANIM_HOOK);
				t.invulnerableTime = 0;
				if (strike(p, t, spot, damage(p, BLUE_RUSH_DMG), n == BLUE_RUSH_STRIKES - 1 ? 1.4 : 0.3, 0.1, true, n == BLUE_RUSH_STRIKES - 1)) {
					impact(p, t, 1.2f);
				}
				sound(p, SaiyanKitSounds.PUNCH_HEAVY, 0.6f, 1.0f + n * 0.08f);
			}
		}
		if (age >= BLUE_RUSH_GAP * BLUE_RUSH_STRIKES + 2) {
			end(p, r);
			fallSafe(p);
		}
	}

	// ---------------------------------------------------------------- Mastered UI, Z: Silver Dragon Flash

	/** Eight blinks round the target, two ticks apart, a blow from each side; the last launches them in a silver dragon's coil. */
	private static void silverDragon(ServerPlayer p) {
		LivingEntity t = target(p, SILVER_DRAGON_REACH);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, SILVER_DRAGON);
		Run r = begin(p, SILVER_DRAGON, true);
		r.target = t;
		shockwave(p, 2.5f, SaiyanUltraInstinct.SILVER);
		fallSafe(p);
	}

	private static void tickSilverDragon(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		LivingEntity t = r.target;
		if (t == null || !t.isAlive() || t.level() != p.level()) {
			end(p, r);
			fallSafe(p);
			return;
		}
		if (!isBoss(t) && r.stage < SILVER_DRAGON_HITS) {
			t.setDeltaMovement(0, Math.min(0.0, t.getDeltaMovement().y), 0);
			t.hurtMarked = true;
		}
		if (age >= 1 && age % 2 == 1 && r.stage < SILVER_DRAGON_HITS) {
			int n = r.stage++;
			boolean last = n == SILVER_DRAGON_HITS - 1;
			Vec3 side = Vec3.directionFromRotation(0f, t.getYRot() + n * 135f);
			blinkBeside(p, t, side, SaiyanUltraInstinct.SILVER);
			anim(p, last ? ANIM_RUSH_FINISH : n % 2 == 0 ? ANIM_COUNTER : ANIM_KICK);
			t.invulnerableTime = 0;
			float each = damage(p, SILVER_DRAGON_DMG) / SILVER_DRAGON_HITS;
			if (strike(p, t, p.position(), each, last ? 1.2 : 0.0, last ? 0.9 : 0.0, true, last)) {
				impact(p, t, last ? 1.8f : 0.9f);
			}
			sound(p, last ? SaiyanKitSounds.FINISHER : SaiyanKitSounds.PUNCH_HEAVY, 0.6f, 1.05f + n * 0.04f);
			if (last) {
				Vec3 c = centre(t);
				fxAt(level(p), c, SaiyanKitFxPayload.DOME, p.getId(), c, Vec3.ZERO, 4f, SaiyanUltraInstinct.SILVER, 1);
			}
		}
		if (age >= SILVER_DRAGON_HITS * 2L + 6) {
			end(p, r);
			fallSafe(p);
		}
	}

	// ---------------------------------------------------------------- Ultra Instinct, Shift+Z: the Blitz

	/**
	 * A silver streak up to {@link #BLITZ_RANGE} blocks along the look (stopped by solid blocks; never ending in lava or fire). Everyone in
	 * the {@link #BLITZ_WIDTH} x {@link #BLITZ_HEIGHT} corridor along the path is struck once, {@link #BLITZ_DELAY} ticks later.
	 */
	private static void blitz(ServerPlayer p, String id) {
		Vec3 look = p.getLookAngle();
		Vec3 dir = new Vec3(look.x, Math.max(-0.5, Math.min(0.5, look.y)), look.z).normalize();
		if (p.onGround() && dir.y < 0) {
			dir = new Vec3(dir.x, 0, dir.z).normalize();
		}
		Vec3 from = p.position();
		Vec3 to = blitzEnd(p, from, dir);
		if (to.distanceToSqr(from) < 1.0) {
			say(p, "message.projecthero.saiyan.kit.no_room");
			return;
		}
		cooldown(p, id);
		List<LivingEntity> hit = inCorridor(p, from, to);
		float dmg = damage(p, BLITZ_MASTERED.equals(id) ? BLITZ_MASTERED_DMG : BLITZ_DMG);
		BURSTS.add(new Burst(p.getUUID(), level(p), hit, p.level().getGameTime() + BLITZ_DELAY, dmg));
		begin(p, id, true);
		anim(p, ANIM_BLITZ);
		fx(p, SaiyanKitFxPayload.BLITZ, p.getId(), from, to, p.getYRot(), SaiyanUltraInstinct.SILVER, BLITZ_DELAY);
		sound(p, SaiyanKitSounds.VANISH, 0.7f, 1.3f);
		p.teleportTo(to.x, to.y, to.z);
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		soundAt(level(p), to, SaiyanKitSounds.APPEAR, 0.6f, 1.2f);
		SaiyanKit.fallSafeLong(p);
		if (!p.isInWater() && !floor(level(p), to)) {
			com.projecthero.mod.saiyan.SaiyanFlight.start(p);
		}
	}

	/** Where a Blitz from {@code from} along {@code dir} ends: the last free spot before a block, stepped back off anything harmful. */
	public static Vec3 blitzEnd(ServerPlayer p, Vec3 from, Vec3 dir) {
		Vec3 to = from;
		for (double d = 0.5; d <= BLITZ_RANGE + 1.0e-3; d += 0.5) {
			Vec3 at = from.add(dir.scale(d));
			if (!SaiyanKitMelee.clear(p, at)) {
				break;
			}
			to = at;
		}
		while (to.distanceToSqr(from) > 0.01 && !SaiyanKitMelee.harmless(level(p), to, true)) {
			to = to.subtract(dir.scale(0.5));
		}
		return to;
	}

	/** Everyone the Blitz from {@code from} to {@code to} passes: in the corridor and harmable, never the Saiyan. */
	public static List<LivingEntity> inCorridor(ServerPlayer p, Vec3 from, Vec3 to) {
		List<LivingEntity> out = new ArrayList<>();
		AABB area = new AABB(from, to).inflate(BLITZ_WIDTH / 2 + 1, BLITZ_HEIGHT / 2 + 1, BLITZ_WIDTH / 2 + 1);
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, area)) {
			if (e != p && e.isAlive() && inBlitzCorridor(from, to, e.getBoundingBox())) {
				out.add(e);
			}
		}
		return out;
	}

	/**
	 * Whether body {@code b} is in the corridor from feet {@code from} to {@code to}: within half of {@link #BLITZ_WIDTH} of the path
	 * sideways (flat), between its ends, and overlapping the {@link #BLITZ_HEIGHT}-tall band centred a block above the path. Public for
	 * the tests.
	 */
	public static boolean inBlitzCorridor(Vec3 from, Vec3 to, AABB b) {
		Vec3 flat = new Vec3(to.x - from.x, 0, to.z - from.z);
		double len = flat.length();
		Vec3 fwd = len < 1.0e-4 ? new Vec3(0, 0, 1) : flat.scale(1.0 / len);
		Vec3 side = new Vec3(-fwd.z, 0, fwd.x);
		double cx = (b.minX + b.maxX) / 2, cz = (b.minZ + b.maxZ) / 2, r = (b.maxX - b.minX) / 2;
		Vec3 d = new Vec3(cx - from.x, 0, cz - from.z);
		double along = d.dot(fwd), across = Math.abs(d.dot(side));
		if (along < -r || along > len + r || across > BLITZ_WIDTH / 2 + r) {
			return false;
		}
		double k = len < 1.0e-4 ? 0 : Math.max(0, Math.min(1, along / len));
		double midY = from.y + (to.y - from.y) * k + 1.0;
		return b.maxY >= midY - BLITZ_HEIGHT / 2 && b.minY <= midY + BLITZ_HEIGHT / 2;
	}

	// ---------------------------------------------------------------- Ultra Instinct's automatic counter (v0.18.5)

	/**
	 * After a dodge (both Ultra Instincts, no key): strike back at whoever aimed it, blinking behind them if they are 2.5 to
	 * {@link #COUNTER_REACH} blocks off. At most once every {@link #COUNTER_GAP} ticks in -Sign-, {@link #COUNTER_MASTERED_GAP} in Mastered.
	 * True if a counter landed.
	 */
	public static boolean autoCounter(ServerPlayer p, LivingEntity foe) {
		if (foe == null || !foe.isAlive() || foe == p || foe.level() != p.level() || foe.distanceTo(p) > COUNTER_REACH + foe.getBbWidth()) {
			return false;
		}
		long now = p.level().getGameTime();
		Long last = LAST_COUNTER.get(p.getUUID());
		int gap = Saiyan.form(p) == SaiyanForm.MASTERED_UI ? COUNTER_MASTERED_GAP : COUNTER_GAP;
		if (last != null && now >= last && now - last < gap) {
			return false;
		}
		LAST_COUNTER.put(p.getUUID(), now);
		Vec3 spot = p.position();
		if (!busy(p) && foe.distanceTo(p) > 2.5 + foe.getBbWidth() * 0.5) {
			Vec3 back = foe.position().subtract(foe.getLookAngle().multiply(1, 0, 1).normalize().scale(foe.getBbWidth() * 0.5 + 0.9));
			if (SaiyanKitMelee.clear(p, back) && SaiyanKitMelee.harmless(level(p), back, true)) {
				ghost(p, spot, back, SaiyanUltraInstinct.SILVER);
				spot = back;
				p.teleportTo(back.x, back.y, back.z);
				face(p, foe);
			}
		}
		return SaiyanKit.counter(p, foe, spot, damage(p, COUNTER_DMG));
	}

	// ---------------------------------------------------------------- helpers

	/** Blinks to {@code t}'s side along {@code away} (flat; it falls back to staying put), facing them. Returns where he stands. */
	static Vec3 blinkBeside(ServerPlayer p, LivingEntity t, Vec3 away, int rgb) {
		Vec3 from = p.position();
		away = new Vec3(away.x, 0, away.z);
		away = away.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : away.normalize();
		Vec3 spot = t.position().add(away.scale(t.getBbWidth() * 0.5 + 0.9));
		if (!SaiyanKitMelee.clear(p, spot)) {
			spot = from;
		}
		ghost(p, from, spot, rgb);
		p.teleportTo(spot.x, spot.y, spot.z);
		face(p, t);
		return spot;
	}

	static void face(ServerPlayer p, LivingEntity t) {
		Vec3 d = centre(t).subtract(p.getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		p.setYRot(yaw);
		p.setYHeadRot(yaw);
	}

	/** The creature the Saiyan aims at within {@code range}: a narrow cone first, then a wide one. */
	static LivingEntity target(ServerPlayer p, double range) {
		for (double dot : new double[] { 0.95, 0.75 }) {
			for (LivingEntity e : inFront(p, range, dot)) {
				Vec3 c = centre(e);
				if (p.level().clip(new ClipContext(p.getEyePosition(), c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) {
					return e;
				}
			}
		}
		return null;
	}
}
