package com.projecthero.mod.saiyan.kit;

import static com.projecthero.mod.saiyan.kit.SaiyanKit.*;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.kit.SaiyanKit.Run;
import com.projecthero.mod.saiyan.kit.SaiyanKitSignature.Beam;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Vegeta path (user-approved, {@code SaiyanPath}): the Prince's moves where Kakarot's are his own. Everything not listed here is
 * the same move on both paths (Instant Transmission included: "vegeta eventually learns instant transmission").
 * <pre>
 *   Kakarot's                         the Prince's                         numbers
 *   hold G  Kamehameha (Base, SSJ3)   Galick Gun (purple; same numbers)    SaiyanKit.GALICK, the Kamehameha's code
 *   hold G  Super Kamehameha          Super Galick Gun                     45-90, 25 s (as the Super Kamehameha)
 *   hold G  Lightning Kamehameha      Lightning Galick Gun                 48-96 + lightning, 25 s
 *   hold G  10x Kamehameha (SSJ4)     Final Shine Attack (green)           45-90, 25 s
 *   hold G  God Kamehameha            God Galick Gun (through walls)       50-100, 25 s
 *   hold G  Blue Kamehameha Surge     Blue Galick Gun Surge                60-120, 30 s
 *   hold G  -                         Evolved Galick Cannon (Blue Evolved) 70-140, 30 s, no health cost
 *   hold G  -                         Destruction Galick Gun (Ultra Ego)   65-130, 25 s
 *   hold Z  Spirit Bomb (Base)        Final Flash: 3 s charge at least     150-300 a tap (3.5x full), 3 min (the Spirit Bomb's)
 *   tap Z   Power Pole Strike (Base)  Dirty Fireworks                      22-44, 10 s, a target within 20: it bursts round them
 *   tap Z   Dragon Fist (SSJ3)        Big Bang Attack                      45-90 at the heart, r 6 (half at the edge), 20 s, reach 50
 *   tap Z   Dragon Fist Expl. (SSJ4)  Primal Big Bang                      30-60, r 7, 15 s, reach 50
 *   Z keys  Blue Evolved              Blue's three (Meteor Crash, Blue Ki Nova, Blue Blink Barrage)
 *   Z keys  Ultra Ego                 Destruction Strike / Ultra Ego Burst / Ego Blitz (SaiyanKitSupers)
 * </pre>
 * The renamed beams are their own {@link Beam}s (own ids, names and colours) with the numbers of the ones they stand in for, so they share
 * every beam rule: the timing, the 30% slowdown, {@code BeamClash.report} every live tick and the clash renderer's hide.
 */
public final class VegetaKit {
	private VegetaKit() {
	}

	// ---------------------------------------------------------------- ids
	public static final String FINAL_FLASH = "final_flash", BIG_BANG = "big_bang_attack", PRIMAL_BIG_BANG = "primal_big_bang",
			DIRTY_FIREWORKS = "dirty_fireworks", SUPER_GALICK = "super_galick_gun", LIGHTNING_GALICK = "lightning_galick_gun",
			FINAL_SHINE = "final_shine_attack", GOD_GALICK = "god_galick_gun", BLUE_GALICK = "blue_galick_surge",
			EVOLVED_CANNON = "evolved_galick_cannon", EGO_GALICK = "destruction_galick_gun";
	/** The Instant Kamehameha's name on the Prince's path (the same move: X while a beam charges). */
	public static final String INSTANT_GALICK = "instant_galick_gun";
	public static final String[] IDS = { FINAL_FLASH, BIG_BANG, PRIMAL_BIG_BANG, DIRTY_FIREWORKS, SUPER_GALICK, LIGHTNING_GALICK, FINAL_SHINE,
			GOD_GALICK, BLUE_GALICK, EVOLVED_CANNON, EGO_GALICK };

	// ---------------------------------------------------------------- colours
	/** The Galick Gun: a violet core and a deep purple edge. */
	public static final int GALICK_RGB = 0xB25CFF, GALICK_EDGE = 0x6A1CE0;
	public static final int FLASH_RGB = 0xFFE84A, FLASH_EDGE = 0xFFFFD2, BANG_RGB = 0x8FD8FF, SHINE_RGB = 0x5AFF6A;

	// ---------------------------------------------------------------- the beams (numbers as the ones they stand in for)
	public static final Beam SUPER_GALICK_BEAM = new Beam(SUPER_GALICK, new float[] { 45f, 90f }, 30, 1.8, 40, GALICK_RGB, 0xFFD84A, 0f, true, 0, false);
	public static final Beam LIGHTNING_GALICK_BEAM = new Beam(LIGHTNING_GALICK, new float[] { 48f, 96f }, 30, 1.6, 40, GALICK_RGB, 0xE8F6FF, 0f, true, 4, false);
	public static final Beam FINAL_SHINE_BEAM = new Beam(FINAL_SHINE, new float[] { 45f, 90f }, 30, 1.76, 40, SHINE_RGB, 0xD2FFB4, 0f, true, 0, false);
	public static final Beam GOD_GALICK_BEAM = new Beam(GOD_GALICK, new float[] { 50f, 100f }, 30, 1.6, 45, 0xFF3C78, GALICK_RGB, 0f, false, 0, false);
	public static final Beam BLUE_GALICK_BEAM = new Beam(BLUE_GALICK, new float[] { 60f, 120f }, 20, 1.5, 40, 0x8A6CFF, 0x3AB4FF, 0f, true, 0, false);
	public static final Beam EVOLVED_CANNON_BEAM = new Beam(EVOLVED_CANNON, new float[] { 70f, 140f }, 30, 2.0, 45, 0x2A4CE6, 0xB4C8FF, 0f, true, 0, false);
	public static final Beam EGO_GALICK_BEAM = new Beam(EGO_GALICK, new float[] { 65f, 130f }, 30, 1.8, 45, 0x9A3CFF, 0xFF5AE0, 0f, true, 0, false);
	/** Final Flash: huge (3 half-width), 64 long, and at least 3 s of charge ({@link #FINAL_FLASH_CAST}). */
	public static final int FINAL_FLASH_CAST = 60;
	public static final Beam FINAL_FLASH_BEAM = new Beam(FINAL_FLASH, new float[] { 150f, 300f }, FINAL_FLASH_CAST, 3.0, 64, FLASH_RGB, FLASH_EDGE, 0f,
			true, 0, false, FINAL_FLASH_CAST);
	private static final Beam[] BEAMS = { SUPER_GALICK_BEAM, LIGHTNING_GALICK_BEAM, FINAL_SHINE_BEAM, GOD_GALICK_BEAM, BLUE_GALICK_BEAM,
			EVOLVED_CANNON_BEAM, EGO_GALICK_BEAM, FINAL_FLASH_BEAM };

	// ---------------------------------------------------------------- the other numbers (damage at 0% / 100% Power; cooldowns in ticks)
	public static final float[] DIRTY_FIREWORKS_DMG = { 22f, 44f }, BIG_BANG_DMG = { 45f, 90f }, PRIMAL_BIG_BANG_DMG = { 30f, 60f };
	public static final int DIRTY_FIREWORKS_CD = 200, BIG_BANG_CD = 400, PRIMAL_BIG_BANG_CD = 300, SUPER_GALICK_CD = 500, LIGHTNING_GALICK_CD = 500,
			FINAL_SHINE_CD = 500, GOD_GALICK_CD = 500, BLUE_GALICK_CD = 600, EVOLVED_CANNON_CD = 600, EGO_GALICK_CD = 500;
	public static final double DIRTY_FIREWORKS_REACH = 20.0, DIRTY_FIREWORKS_RADIUS = 2.5, BIG_BANG_REACH = 50.0, BIG_BANG_RADIUS = 6.0,
			PRIMAL_BIG_BANG_RADIUS = 7.0;
	/** Big Bang Attack: the ball's speed (blocks a tick) and size. */
	public static final double BIG_BANG_SPEED = 2.6;
	public static final float BIG_BANG_SIZE = 0.6f;
	/** Splash damage at the edge of the burst (a share of the full). */
	public static final float BURST_EDGE = 0.5f;

	public static boolean is(String id) {
		for (String s : IDS) {
			if (s.equals(id)) {
				return true;
			}
		}
		return false;
	}

	static Beam beamOf(String id) {
		for (Beam b : BEAMS) {
			if (b.id().equals(id)) {
				return b;
			}
		}
		return null;
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case FINAL_FLASH -> SaiyanSpiritBomb.COOLDOWN; // user: "It keeps Spirit Bomb's cooldown (3 min)"
			case BIG_BANG -> BIG_BANG_CD;
			case PRIMAL_BIG_BANG -> PRIMAL_BIG_BANG_CD;
			case DIRTY_FIREWORKS -> DIRTY_FIREWORKS_CD;
			case SUPER_GALICK -> SUPER_GALICK_CD;
			case LIGHTNING_GALICK -> LIGHTNING_GALICK_CD;
			case FINAL_SHINE -> FINAL_SHINE_CD;
			case GOD_GALICK -> GOD_GALICK_CD;
			case BLUE_GALICK -> BLUE_GALICK_CD;
			case EVOLVED_CANNON -> EVOLVED_CANNON_CD;
			case EGO_GALICK -> EGO_GALICK_CD;
			default -> 1;
		};
	}

	// ---------------------------------------------------------------- which move a key gives on the Prince's path

	/** Hold G. */
	public static String beamFor(SaiyanForm f) {
		return switch (f) {
			case SSJ, SSJ_FULL -> SUPER_GALICK;
			case SSJ2 -> LIGHTNING_GALICK;
			case SSJ4 -> FINAL_SHINE;
			case SSG -> GOD_GALICK;
			case SSB -> BLUE_GALICK;
			case SSB_EVOLVED -> EVOLVED_CANNON;
			case ULTRA_EGO -> EGO_GALICK;
			default -> SaiyanKit.GALICK; // Base and SSJ3, where Kakarot has the plain Kamehameha
		};
	}

	/** Tap Z, or null for Kakarot's move. */
	public static String tapFor(SaiyanForm f) {
		return switch (f) {
			case BASE -> DIRTY_FIREWORKS;
			case SSJ3 -> BIG_BANG;
			case SSJ4 -> PRIMAL_BIG_BANG;
			case SSB_EVOLVED -> SaiyanKitSignature.METEOR_CRASH;
			case ULTRA_EGO -> SaiyanKitSupers.EGO_STRIKE;
			default -> null;
		};
	}

	/** Hold Z, or null for Kakarot's move. */
	public static String aoeFor(SaiyanForm f) {
		return switch (f) {
			case BASE -> FINAL_FLASH;
			case SSB_EVOLVED -> SaiyanKitSupers.BLUE_NOVA;
			case ULTRA_EGO -> SaiyanKitSupers.EGO_BURST;
			default -> null;
		};
	}

	/** Shift+Z, or null for Kakarot's move. */
	public static String teleportFor(SaiyanForm f) {
		return switch (f) {
			case SSB_EVOLVED -> SaiyanKitSupers.BLUE_BARRAGE;
			case ULTRA_EGO -> SaiyanKitSupers.EGO_BLITZ;
			default -> null;
		};
	}

	/**
	 * The lang id a move shows under on this path ({@code projecthero.saiyan.ability.<id>}): the Kamehameha's X follow-up is the Instant
	 * Galick Gun for the Prince. Every other id is its own name.
	 */
	public static String nameId(boolean vegeta, String id) {
		return vegeta && SaiyanKit.INSTANT_KAME.equals(id) ? INSTANT_GALICK : id;
	}

	/** v0.18.7: the pose a charging beam takes on every client: 0 the Kamehameha's, 1 the Galick Gun's (both hands drawn back at the side), 2 Final Flash's (arms spread). */
	public static int style(String id) {
		if (FINAL_FLASH.equals(id)) {
			return 2;
		}
		return SaiyanKit.GALICK.equals(id) || SUPER_GALICK.equals(id) || LIGHTNING_GALICK.equals(id) || GOD_GALICK.equals(id) || BLUE_GALICK.equals(id)
				|| EVOLVED_CANNON.equals(id) || EGO_GALICK.equals(id) ? 1 : 0;
	}

	/** The Galick Gun's colour in this form (purple, paler once golden). */
	static int galickColor(SaiyanForm f) {
		return f.line == SaiyanForm.Line.SUPER ? 0xC27CFF : GALICK_RGB;
	}

	// ---------------------------------------------------------------- dispatch

	/** A key went down for one of the non-beam moves (cooldown and busy already checked). */
	static void press(ServerPlayer p, String id) {
		switch (id) {
			case DIRTY_FIREWORKS -> dirtyFireworks(p);
			case BIG_BANG -> bigBang(p, BIG_BANG, BIG_BANG_DMG, BIG_BANG_RADIUS, BANG_RGB);
			case PRIMAL_BIG_BANG -> bigBang(p, PRIMAL_BIG_BANG, PRIMAL_BIG_BANG_DMG, PRIMAL_BIG_BANG_RADIUS, SaiyanKitSignature.DRAGON_RED);
			default -> {
			}
		}
	}

	/** Every tick of a running move of this class; false if it isn't one (the instant ones end on the kit's short hold). */
	static boolean tick(ServerPlayer p, Run r, long age) {
		return false;
	}

	// ---------------------------------------------------------------- Base tap Z: Dirty Fireworks

	/** One hand raised at a creature within 20 blocks: it bursts where it stands (the full hit), splashing half round it. */
	private static void dirtyFireworks(ServerPlayer p) {
		LivingEntity t = SaiyanKitMelee.crosshairTarget(p, DIRTY_FIREWORKS_REACH);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, DIRTY_FIREWORKS);
		begin(p, DIRTY_FIREWORKS, true);
		SaiyanKitSignature.face(p, t);
		anim(p, ANIM_BLAST_R);
		int rgb = hitColor(Saiyan.form(p));
		Vec3 c = centre(t);
		float dmg = damage(p, DIRTY_FIREWORKS_DMG);
		if (strike(p, t, p.position(), dmg, 0.6, 0.4, false)) {
			impact(p, t, 1.6f);
		}
		for (LivingEntity e : around(p, c, DIRTY_FIREWORKS_RADIUS)) {
			if (e != t && HeroTargets.isHostile(p, e) && strike(p, e, c, dmg * BURST_EDGE, 0.8, 0.3, false)) {
				impact(p, e, 0.9f);
			}
		}
		fxAt(level(p), c, SaiyanKitFxPayload.SHOT_END, p.getId(), c, Vec3.ZERO, 2.2f, rgb, -1);
		fxAt(level(p), c, SaiyanKitFxPayload.DOME, p.getId(), c, Vec3.ZERO, (float) DIRTY_FIREWORKS_RADIUS, rgb, 0);
		soundAt(level(p), c, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.3f);
		sound(p, SaiyanKitSounds.KI_SHOT, 0.6f, 0.8f);
	}

	// ---------------------------------------------------------------- SSJ3 / SSJ4 tap Z: Big Bang Attack

	/**
	 * One open palm thrust out: a fast Ki ball flies at the creature under the crosshair (within 50, steering after it) and bursts into a
	 * big sphere on the first one it meets, a wall, or at the end of its flight: the full hit on the one it met, and everyone in the sphere
	 * takes from full at the heart to half at the edge. No target: nothing fires and no cooldown starts (as the Dragon Fist).
	 */
	private static void bigBang(ServerPlayer p, String id, float[] range, double radius, int rgb) {
		LivingEntity t = SaiyanKitMelee.crosshairTarget(p, BIG_BANG_REACH);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, id);
		begin(p, id, true);
		SaiyanKitSignature.face(p, t);
		anim(p, ANIM_BLAST_R);
		SaiyanKitKi.bigBang(p, t, damage(p, range), radius, BIG_BANG_SIZE * (PRIMAL_BIG_BANG.equals(id) ? 1.15f : 1f), rgb, BIG_BANG_SPEED, BIG_BANG_REACH);
		sound(p, SaiyanKitSounds.BEAM_FIRE, 0.7f, 1.35f);
		fallSafe(p);
	}
}
