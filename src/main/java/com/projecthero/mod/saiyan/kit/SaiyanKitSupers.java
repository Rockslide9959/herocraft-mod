package com.projecthero.mod.saiyan.kit;

import static com.projecthero.mod.saiyan.kit.SaiyanKit.*;

import java.util.Set;
import java.util.function.Consumer;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanUltraInstinct;
import com.projecthero.mod.saiyan.kit.SaiyanKit.Run;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 (user-approved): every form has three supers on Z -- <b>Z tap</b> a single-target strike, <b>Z held</b> an area blast, <b>Shift+Z</b>
 * a teleport strike ({@link SaiyanKitSignature#tapFor}, {@link SaiyanKitSignature#aoeFor}, {@link SaiyanKitSignature#teleportFor}); the form's
 * beam is on hold G ({@link SaiyanKitSignature#beamFor}). This class holds the new ones; the kept ones live in {@link SaiyanKitSignature}.
 * <pre>
 *   form          Z tap (single)                   hold Z (area)                        Shift+Z (teleport)
 *   Base          Power Pole Strike 13-26   10 s   Spirit Bomb (hold, throw)            Afterimage Strike 13-26          10 s
 *   Kaioken       Raise Kaioken + Attack 13-26 1 s Kaioken Burst 22.5-45 r6       12 s    Kaioken Blink Rush 3 x 4.5-9     12 s
 *                                                  (+15% and +0.5 r a step past x2, 1 heart a step, 4 at most)
 *   SSJ / Full    Meteor Smash 13-26        12 s   Explosive Wave 22.5-45 r7      12 s    Instant Transmission Smash 13.5-27 12 s
 *   SSJ2          Thunder Knee 14-28, 1 s stun 10 s Lightning Strike 23-46 +chain 12 s  Lightning Blink 14-28 +trail 7-14 12 s
 *   SSJ3          Dragon Fist 24-48         20 s   Super Ki Storm 24-48 r8      15 s    Meteor Combination (blinks round) 12 s
 *   SSJ4          Dragon Fist Explosion 25-50 15 s Red Ki Eruption 25-50 r8     15 s    Primal Blitz 4 x 3.5-7           12 s
 *   God           Divine Palm 26-52, no armour 12 s God Ki Pulse 26-52 +heal    15 s    God Speed Strike 26-52           12 s
 *   Blue          Meteor Crash 15-30        12 s   Blue Ki Nova 27.5-55 r8        15 s    Blue Blink Barrage 5 x 3-6       12 s
 *   Blue Kaioken  Blue Kaioken Rush 3 x 5-10  12 s Kaioken x20 Burst 30-60  r9  20 s    x20 Flash Strike 29-58           15 s
 *                                                  (4 hearts)                           (crit, 2 hearts)
 *   UI -Sign-     Silver Palm 40-80, launches 10 s Silver Shockwave 40-80 r7    15 s    Blitz 35-70                      12 s
 *   Mastered UI   Silver Impact 50-100      12 s   Blitz (Mastered) 40-80        8 s    Silver Dragon Flash 50-100       20 s
 *                 (x1.5 on a foe under 40% health)
 * </pre>
 * v0.18.7 (user: "keep it matching thor"): at 100% Power the strikes sit near Thor's abilities (26-30) and the areas and big hitters near his
 * ultimates (45-60), the lower forms below the higher; Ultra Instinct and Ultra Ego 70-100. No hit goes over {@code SaiyanKitConfig.MAX_HIT} 60
 * (100 in those three forms). Damage is at 0% / 100% Power ({@code Saiyan.powered}); every hit goes through {@link SaiyanKit#strike} (the normal hurt path, so boss
 * threat tables see it). Health costs never take the Saiyan below a heart. A teleport never lands in a block or on lava or fire (it falls
 * back to a free spot beside the target, else stays put), and with no target nothing happens and no cooldown starts.
 */
public final class SaiyanKitSupers {
	private SaiyanKitSupers() {
	}

	// ---------------------------------------------------------------- ids
	public static final String AFTERIMAGE_STRIKE = "afterimage_strike", KAIOKEN_BURST = "kaioken_burst", KAIOKEN_BLINK = "kaioken_blink_rush",
			EXPLOSIVE_WAVE = "explosive_wave", IT_SMASH = "instant_transmission_smash", THUNDER_KNEE = "thunder_knee", LIGHTNING_BLINK = "lightning_blink",
			KI_STORM = "super_ki_storm", RED_ERUPTION = "red_ki_eruption", PRIMAL_BLITZ = "primal_blitz", DIVINE_PALM = "divine_palm",
			GOD_SPEED = "god_speed_strike", BLUE_NOVA = "blue_ki_nova", BLUE_BARRAGE = "blue_blink_barrage", X20_BURST = "kaioken_x20_burst",
			X20_FLASH = "x20_flash_strike", SILVER_PALM = "silver_palm", SILVER_SHOCKWAVE = "silver_shockwave", SILVER_IMPACT = "silver_impact";
	/** v0.18.7 Vegeta path, Ultra Ego's three: tap Z, hold Z, Shift+Z. */
	public static final String EGO_STRIKE = "destruction_strike", EGO_BURST = "ultra_ego_burst", EGO_BLITZ = "ego_blitz";
	public static final String[] IDS = { AFTERIMAGE_STRIKE, KAIOKEN_BURST, KAIOKEN_BLINK, EXPLOSIVE_WAVE, IT_SMASH, THUNDER_KNEE, LIGHTNING_BLINK, KI_STORM,
			RED_ERUPTION, PRIMAL_BLITZ, DIVINE_PALM, GOD_SPEED, BLUE_NOVA, BLUE_BARRAGE, X20_BURST, X20_FLASH, SILVER_PALM, SILVER_SHOCKWAVE, SILVER_IMPACT,
			EGO_STRIKE, EGO_BURST, EGO_BLITZ };
	/**
	 * v0.18.7 Ultra Ego: Destruction Strike 50-100 (ignores all armour) 12 s; Ultra Ego Burst 45-90 r 8, costs 2 hearts and gives
	 * {@code SaiyanUltraEgo.BURST_STACKS} stacks, 15 s; Ego Blitz 4 x 10-20 round the target, 12 s.
	 */
	public static final float[] EGO_STRIKE_DMG = { 50f, 100f }, EGO_BURST_DMG = { 45f, 90f }, EGO_BLITZ_HIT = { 10f, 20f };
	public static final int EGO_STRIKE_CD = 240, EGO_BURST_CD = 300, EGO_BLITZ_CD = 240, EGO_BLITZ_HITS = 4;
	public static final double EGO_BURST_RADIUS = 8.0, EGO_STRIKE_REACH = 10.0, EGO_BLITZ_REACH = 20.0;
	public static final float EGO_BURST_HP = 4f;
	public static final int EGO_COLOR = 0x9A3CFF;

	// ---------------------------------------------------------------- numbers (damage at 0% and 100% Power; cooldowns in ticks; radii in blocks)
	public static final float[] AFTERIMAGE_STRIKE_DMG = { 13f, 26f }, KAIOKEN_BURST_DMG = { 22.5f, 45f }, KAIOKEN_BLINK_HIT = { 4.5f, 9f },
			EXPLOSIVE_WAVE_DMG = { 22.5f, 45f }, IT_SMASH_DMG = { 13.5f, 27f }, THUNDER_KNEE_DMG = { 14f, 28f }, LIGHTNING_BLINK_DMG = { 14f, 28f },
			LIGHTNING_BLINK_TRAIL = { 7f, 14f }, KI_STORM_DMG = { 24f, 48f }, RED_ERUPTION_DMG = { 25f, 50f }, PRIMAL_BLITZ_HIT = { 3.5f, 7f },
			DIVINE_PALM_DMG = { 26f, 52f }, GOD_SPEED_DMG = { 26f, 52f }, BLUE_NOVA_DMG = { 27.5f, 55f }, BLUE_BARRAGE_HIT = { 3f, 6f },
			X20_BURST_DMG = { 30f, 60f }, X20_FLASH_DMG = { 29f, 58f }, SILVER_PALM_DMG = { 40f, 80f }, SILVER_SHOCKWAVE_DMG = { 40f, 80f },
			SILVER_IMPACT_DMG = { 50f, 100f };
	public static final int AFTERIMAGE_STRIKE_CD = 200, KAIOKEN_BURST_CD = 240, KAIOKEN_BLINK_CD = 240, EXPLOSIVE_WAVE_CD = 240, IT_SMASH_CD = 240,
			THUNDER_KNEE_CD = 200, LIGHTNING_BLINK_CD = 240, KI_STORM_CD = 300, RED_ERUPTION_CD = 300, PRIMAL_BLITZ_CD = 240, DIVINE_PALM_CD = 240,
			GOD_SPEED_CD = 240, BLUE_NOVA_CD = 300, BLUE_BARRAGE_CD = 240, X20_BURST_CD = 400, X20_FLASH_CD = 300, SILVER_PALM_CD = 200,
			SILVER_SHOCKWAVE_CD = 300, SILVER_IMPACT_CD = 240;
	public static final double KAIOKEN_BURST_RADIUS = 6.0, KAIOKEN_BURST_GROW = 0.5, EXPLOSIVE_WAVE_RADIUS = 7.0, KI_STORM_RADIUS = 8.0,
			RED_ERUPTION_RADIUS = 8.0, BLUE_NOVA_RADIUS = 8.0, X20_BURST_RADIUS = 9.0, SILVER_SHOCKWAVE_RADIUS = 7.0;
	/** How far each teleport or strike reaches for its target. */
	public static final double STRIKE_REACH = 8.0, BLINK_REACH = 16.0, IT_SMASH_REACH = 30.0, LIGHTNING_BLINK_REACH = 20.0, GOD_SPEED_REACH = 20.0,
			X20_FLASH_REACH = 20.0, SILVER_IMPACT_REACH = 10.0;
	/** Kaioken Burst: +15% damage a step past x2; 1 heart (2 health) a step, 4 hearts at most. */
	public static final float KAIOKEN_BURST_STEP = 0.15f, KAIOKEN_BURST_HP = 2f, KAIOKEN_BURST_HP_MAX = 8f;
	public static final float X20_BURST_HP = 8f, X20_FLASH_HP = 4f;
	/** Silver Impact: this many times against a foe under {@link #SILVER_IMPACT_LOW} of its health. */
	public static final float SILVER_IMPACT_MULT = 1.5f, SILVER_IMPACT_LOW = 0.4f;
	/** Thunder Knee's stun and Silver Shockwave's slow, in ticks. */
	public static final int THUNDER_KNEE_STUN = 20, SILVER_SHOCKWAVE_SLOW = 40;
	/** Divine Palm: the palm is drawn back this long, then lands. */
	public static final int DIVINE_PALM_WINDUP = 6;
	public static final int KAIOKEN_BLINK_HITS = 3, PRIMAL_BLITZ_HITS = 4, BLUE_BARRAGE_HITS = 5, BLINK_GAP = 3;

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
			case AFTERIMAGE_STRIKE -> AFTERIMAGE_STRIKE_CD;
			case KAIOKEN_BURST -> KAIOKEN_BURST_CD;
			case KAIOKEN_BLINK -> KAIOKEN_BLINK_CD;
			case EXPLOSIVE_WAVE -> EXPLOSIVE_WAVE_CD;
			case IT_SMASH -> IT_SMASH_CD;
			case THUNDER_KNEE -> THUNDER_KNEE_CD;
			case LIGHTNING_BLINK -> LIGHTNING_BLINK_CD;
			case KI_STORM -> KI_STORM_CD;
			case RED_ERUPTION -> RED_ERUPTION_CD;
			case PRIMAL_BLITZ -> PRIMAL_BLITZ_CD;
			case DIVINE_PALM -> DIVINE_PALM_CD;
			case GOD_SPEED -> GOD_SPEED_CD;
			case BLUE_NOVA -> BLUE_NOVA_CD;
			case BLUE_BARRAGE -> BLUE_BARRAGE_CD;
			case X20_BURST -> X20_BURST_CD;
			case X20_FLASH -> X20_FLASH_CD;
			case SILVER_PALM -> SILVER_PALM_CD;
			case SILVER_SHOCKWAVE -> SILVER_SHOCKWAVE_CD;
			case SILVER_IMPACT -> SILVER_IMPACT_CD;
			case EGO_STRIKE -> EGO_STRIKE_CD;
			case EGO_BURST -> EGO_BURST_CD;
			case EGO_BLITZ -> EGO_BLITZ_CD;
			default -> 1;
		};
	}

	// ---------------------------------------------------------------- dispatch

	/** A key went down for one of these (cooldown and busy already checked). */
	static void press(ServerPlayer p, String id) {
		SaiyanForm f = Saiyan.form(p);
		switch (id) {
			case KAIOKEN_BURST -> {
				int step = Math.max(1, f.kaiokenLevel());
				float dmg = damage(p, KAIOKEN_BURST_DMG) * (1f + KAIOKEN_BURST_STEP * (step - 1));
				double r = KAIOKEN_BURST_RADIUS + KAIOKEN_BURST_GROW * (step - 1);
				pay(p, Math.min(KAIOKEN_BURST_HP_MAX, KAIOKEN_BURST_HP * step));
				area(p, id, r, dmg, SaiyanKitSignature.KAIOKEN_COLOR, 1.4, 0.4, null);
			}
			case EXPLOSIVE_WAVE -> area(p, id, EXPLOSIVE_WAVE_RADIUS, damage(p, EXPLOSIVE_WAVE_DMG), hitColor(f), 1.8, 0.7, null);
			case KI_STORM -> {
				shockwave(p, (float) (KI_STORM_RADIUS * 0.5), kiColor(f)); // a ring inside the ring: the storm spins out
				area(p, id, KI_STORM_RADIUS, damage(p, KI_STORM_DMG), kiColor(f), 1.3, 0.5, null);
			}
			case RED_ERUPTION -> {
				Vec3 at = p.position();
				fxAt(level(p), at, SaiyanKitFxPayload.CRATER, p.getId(), at, Vec3.ZERO, (float) RED_ERUPTION_RADIUS * 0.6f, SaiyanKitSignature.DRAGON_RED, 1);
				area(p, id, RED_ERUPTION_RADIUS, damage(p, RED_ERUPTION_DMG), SaiyanKitSignature.DRAGON_RED, 0.6, 1.0, null);
			}
			case BLUE_NOVA -> area(p, id, BLUE_NOVA_RADIUS, damage(p, BLUE_NOVA_DMG), 0x3AB4FF, 1.5, 0.4, null);
			case X20_BURST -> {
				pay(p, X20_BURST_HP);
				area(p, id, X20_BURST_RADIUS, damage(p, X20_BURST_DMG), 0xFF2A2A, 1.8, 0.5, null);
				fxAt(level(p), p.position().add(0, 1, 0), SaiyanKitFxPayload.DOME, p.getId(), p.position().add(0, 1, 0), Vec3.ZERO,
						(float) X20_BURST_RADIUS * 0.7f, 0x3AB4FF, 0);
			}
			case SILVER_SHOCKWAVE -> area(p, id, SILVER_SHOCKWAVE_RADIUS, damage(p, SILVER_SHOCKWAVE_DMG), SaiyanUltraInstinct.SILVER, 0.8, 0.2,
					e -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SILVER_SHOCKWAVE_SLOW, 2), p));
			case EGO_BURST -> { // v0.18.7 Ultra Ego: pain into power
				pay(p, EGO_BURST_HP);
				area(p, id, EGO_BURST_RADIUS, damage(p, EGO_BURST_DMG), EGO_COLOR, 1.6, 0.5, null);
				com.projecthero.mod.saiyan.SaiyanUltraEgo.add(p, com.projecthero.mod.saiyan.SaiyanUltraEgo.BURST_STACKS);
			}
			case THUNDER_KNEE, DIVINE_PALM, SILVER_PALM, SILVER_IMPACT, EGO_STRIKE -> single(p, id);
			case AFTERIMAGE_STRIKE, KAIOKEN_BLINK, IT_SMASH, LIGHTNING_BLINK, PRIMAL_BLITZ, GOD_SPEED, BLUE_BARRAGE, X20_FLASH, EGO_BLITZ -> blinkStart(p, id);
			default -> {
			}
		}
	}

	/** Every tick of a running move of this class; false if it isn't one (the instant ones end on the kit's short hold). */
	static boolean tick(ServerPlayer p, Run r, long age) {
		switch (r.id) {
			case DIVINE_PALM -> tickDivinePalm(p, r, age);
			case AFTERIMAGE_STRIKE, KAIOKEN_BLINK, IT_SMASH, LIGHTNING_BLINK, PRIMAL_BLITZ, GOD_SPEED, BLUE_BARRAGE, X20_FLASH, EGO_BLITZ -> tickBlink(p, r, age);
			default -> {
				return false;
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- hold Z: the area blasts

	/** One blast round the Saiyan: everyone hostile within {@code radius}, once. */
	private static void area(ServerPlayer p, String id, double radius, float dmg, int rgb, double knock, double lift, Consumer<LivingEntity> extra) {
		cooldown(p, id);
		begin(p, id, true);
		anim(p, ANIM_KIAI);
		Vec3 at = p.position();
		shockwave(p, (float) radius, rgb);
		fxAt(level(p), at.add(0, 1, 0), SaiyanKitFxPayload.DOME, p.getId(), at.add(0, 1, 0), Vec3.ZERO, (float) radius, rgb, 0);
		for (LivingEntity e : around(p, at.add(0, 1, 0), radius)) {
			if (HeroTargets.isHostile(p, e) && strike(p, e, at, dmg, knock, lift, false)) {
				impact(p, e, 1.1f);
				if (extra != null) {
					extra.accept(e);
				}
			}
		}
		sound(p, SaiyanKitSounds.BLAST, 0.9f, 0.75f);
		soundAt(level(p), at, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.1f);
		fallSafe(p);
	}

	/** Health a super costs as it fires: never below a heart, never a kill, nothing in creative. */
	private static void pay(ServerPlayer p, float hp) {
		if (hp > 0f && !p.getAbilities().instabuild) {
			p.setHealth(Math.max(2f, p.getHealth() - hp));
		}
	}

	// ---------------------------------------------------------------- Z tap: the single-target strikes

	private static void single(ServerPlayer p, String id) {
		double reach = SILVER_IMPACT.equals(id) ? SILVER_IMPACT_REACH : EGO_STRIKE.equals(id) ? EGO_STRIKE_REACH : STRIKE_REACH;
		LivingEntity t = SaiyanKitSignature.target(p, reach);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, id);
		Run r = begin(p, id, true);
		r.target = t;
		SaiyanForm f = Saiyan.form(p);
		int rgb = SILVER_PALM.equals(id) || SILVER_IMPACT.equals(id) ? SaiyanUltraInstinct.SILVER : DIVINE_PALM.equals(id) ? SaiyanKitSignature.GOD_COLOR
				: EGO_STRIKE.equals(id) ? EGO_COLOR : 0xBFE6FF;
		if (t.distanceTo(p) > 2.6 + t.getBbWidth() * 0.5) {
			hop(p, t, p.position().subtract(t.position()), rgb);
		}
		SaiyanKitSignature.face(p, t);
		fallSafe(p);
		switch (id) {
			case THUNDER_KNEE -> {
				anim(p, ANIM_KICK);
				Vec3 c = centre(t);
				fx(p, SaiyanKitFxPayload.LIGHTNING, t.getId(), c.add(0, 10, 0), c, 1.3f, 0xBFE6FF, 0);
				if (strike(p, t, p.position(), damage(p, THUNDER_KNEE_DMG), 0.4, 0.3, true, true)) {
					impact(p, t, 1.4f);
					stun(p, t, THUNDER_KNEE_STUN);
				}
				soundAt(level(p), c, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.5f, 1.5f);
				sound(p, SaiyanKitSounds.PUNCH_HEAVY, 0.9f, 0.9f);
			}
			case DIVINE_PALM -> {
				anim(p, ANIM_EXPLOSION); // the palm drawn back; it lands in tickDivinePalm
				fx(p, SaiyanKitFxPayload.TRAIL, p.getId(), Vec3.ZERO, Vec3.ZERO, 1f, SaiyanKitSignature.GOD_COLOR, DIVINE_PALM_WINDUP + 4);
				sound(p, SaiyanKitSounds.BEAM_CHARGE, 0.5f, 1.3f);
			}
			case SILVER_PALM -> {
				anim(p, ANIM_COUNTER);
				if (strike(p, t, p.position(), damage(p, SILVER_PALM_DMG), 1.0, 1.2, true, true)) {
					impact(p, t, 1.5f);
				}
				sound(p, SaiyanKitSounds.FINISHER, 0.8f, 1.25f);
			}
			case SILVER_IMPACT -> {
				anim(p, ANIM_RUSH_FINISH);
				float dmg = damage(p, SILVER_IMPACT_DMG);
				if (t.getHealth() < t.getMaxHealth() * SILVER_IMPACT_LOW) {
					dmg *= SILVER_IMPACT_MULT; // the finisher
				}
				if (strike(p, t, p.position(), dmg, 1.6, 0.6, true, true)) {
					impact(p, t, 1.9f);
				}
				Vec3 c = centre(t);
				fxAt(level(p), c, SaiyanKitFxPayload.DOME, p.getId(), c, Vec3.ZERO, 3.5f, SaiyanUltraInstinct.SILVER, 1);
				sound(p, SaiyanKitSounds.FINISHER, 0.9f, 1.1f);
			}
			case EGO_STRIKE -> { // v0.18.7 Ultra Ego: one blow of destruction that ignores all armour
				anim(p, ANIM_RUSH_FINISH);
				ignoreArmour = true;
				try {
					if (strike(p, t, p.position(), damage(p, EGO_STRIKE_DMG), 1.5, 0.5, true, true)) {
						impact(p, t, 1.9f);
					}
				} finally {
					ignoreArmour = false;
				}
				Vec3 c = centre(t);
				fxAt(level(p), c, SaiyanKitFxPayload.SHOT_END, p.getId(), c, Vec3.ZERO, 2.6f, EGO_COLOR, -1);
				sound(p, SaiyanKitSounds.FINISHER, 1.0f, 0.8f);
			}
			default -> {
			}
		}
	}

	private static void tickDivinePalm(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		LivingEntity t = r.target;
		if (age == DIVINE_PALM_WINDUP && t != null && t.isAlive() && t.level() == p.level()) {
			SaiyanKitSignature.face(p, t);
			anim(p, ANIM_COUNTER);
			ignoreArmour = true; // v0.18.7: the palm ignores all armour
			try {
				if (t.distanceTo(p) <= 4.0 + t.getBbWidth() && strike(p, t, p.position(), damage(p, DIVINE_PALM_DMG), 1.4, 0.3, true, true)) {
					impact(p, t, 1.8f);
				}
			} finally {
				ignoreArmour = false;
			}
			Vec3 c = centre(t);
			fxAt(level(p), c, SaiyanKitFxPayload.SHOT_END, p.getId(), c, Vec3.ZERO, 2.6f, SaiyanKitSignature.GOD_COLOR, -1);
			sound(p, SaiyanKitSounds.PUNCH_HEAVY, 1.0f, 0.7f);
		}
		if (age >= DIVINE_PALM_WINDUP + 6) {
			end(p, r);
		}
	}

	/** A short stun: rooted (slowness X) and weakened for {@code ticks}. */
	private static void stun(ServerPlayer p, LivingEntity t, int ticks) {
		t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 9), p);
		t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 1), p);
		if (!isBoss(t)) {
			t.setDeltaMovement(0, Math.min(0, t.getDeltaMovement().y), 0);
			t.hurtMarked = true;
		}
	}

	// ---------------------------------------------------------------- Shift+Z: the teleport strikes

	private static double blinkReach(String id) {
		return switch (id) {
			case IT_SMASH -> IT_SMASH_REACH;
			case LIGHTNING_BLINK -> LIGHTNING_BLINK_REACH;
			case GOD_SPEED -> GOD_SPEED_REACH;
			case X20_FLASH -> X20_FLASH_REACH;
			case EGO_BLITZ -> EGO_BLITZ_REACH;
			default -> BLINK_REACH;
		};
	}

	private static int blinkHits(String id) {
		return switch (id) {
			case KAIOKEN_BLINK -> KAIOKEN_BLINK_HITS;
			case PRIMAL_BLITZ -> PRIMAL_BLITZ_HITS;
			case BLUE_BARRAGE -> BLUE_BARRAGE_HITS;
			case EGO_BLITZ -> EGO_BLITZ_HITS;
			default -> 1;
		};
	}

	private static int blinkColor(ServerPlayer p, String id) {
		return switch (id) {
			case KAIOKEN_BLINK -> SaiyanKitSignature.KAIOKEN_COLOR;
			case LIGHTNING_BLINK -> 0xBFE6FF;
			case PRIMAL_BLITZ -> SaiyanKitSignature.DRAGON_RED;
			case GOD_SPEED -> SaiyanKitSignature.GOD_COLOR;
			case BLUE_BARRAGE -> 0x5AB0FF;
			case X20_FLASH -> 0xFF2A2A;
			case EGO_BLITZ -> EGO_COLOR;
			default -> hitColor(Saiyan.form(p));
		};
	}

	private static void blinkStart(ServerPlayer p, String id) {
		LivingEntity t = SaiyanKitSignature.target(p, blinkReach(id));
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, id);
		Run r = begin(p, id, true);
		r.target = t;
		r.origin = p.position();
		if (X20_FLASH.equals(id)) {
			pay(p, X20_FLASH_HP);
		}
		if (AFTERIMAGE_STRIKE.equals(id)) {
			fx(p, SaiyanKitFxPayload.GHOST, p.getId(), p.position(), p.position(), p.getYRot(), hitColor(Saiyan.form(p)), 0); // the afterimage left behind
		}
		sound(p, SaiyanKitSounds.VANISH, 0.7f, 1.1f);
		fallSafe(p);
	}

	private static void tickBlink(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		LivingEntity t = r.target;
		int hits = blinkHits(r.id);
		if (t == null || !t.isAlive() || t.level() != p.level()) {
			end(p, r);
			fallSafe(p);
			return;
		}
		if (age % BLINK_GAP == 1 && r.stage < hits) {
			int n = r.stage++;
			boolean last = n == hits - 1;
			int rgb = blinkColor(p, r.id);
			Vec3 from = p.position();
			Vec3 back = t.getLookAngle().multiply(1, 0, 1).scale(-1);
			Vec3 away = switch (r.id) {
				case AFTERIMAGE_STRIKE, GOD_SPEED, X20_FLASH -> back; // behind them
				case KAIOKEN_BLINK, PRIMAL_BLITZ, BLUE_BARRAGE, EGO_BLITZ -> Vec3.directionFromRotation(0f, p.getYRot() + 180f + n * (360f / hits));
				default -> p.position().subtract(t.position());
			};
			Vec3 spot;
			if (IT_SMASH.equals(r.id)) {
				spot = t.position().add(0, t.getBbHeight() + 0.4, 0); // over their head, then the hammer down
				if (!SaiyanKitMelee.clear(p, spot) || !harmless(level(p), spot, true)) {
					spot = hop(p, t, away, rgb);
				} else {
					ghost(p, from, spot, rgb);
					p.teleportTo(spot.x, spot.y, spot.z);
					SaiyanKitSignature.face(p, t);
				}
				soundAt(level(p), spot, SaiyanKitSounds.APPEAR, 0.6f, 1.0f);
			} else {
				spot = hop(p, t, away, rgb);
			}
			if (LIGHTNING_BLINK.equals(r.id)) {
				// the flash's trail shocks everyone on the way
				Set<LivingEntity> path = along(p, from.add(0, 1, 0), spot.add(0, 1, 0), 1.2);
				path.remove(t);
				float trail = damage(p, LIGHTNING_BLINK_TRAIL);
				for (LivingEntity e : path) {
					if (HeroTargets.isHostile(p, e) && strike(p, e, from, trail, 0.3, 0.1, false)) {
						fx(p, SaiyanKitFxPayload.LIGHTNING, e.getId(), from.add(0, 1, 0), centre(e), 0.8f, 0x9FD8FF, 0);
					}
				}
				fx(p, SaiyanKitFxPayload.LIGHTNING, t.getId(), from.add(0, 1, 0), centre(t), 1.2f, 0xBFE6FF, 0);
			}
			anim(p, switch (r.id) {
				case IT_SMASH -> ANIM_SMASH;
				case AFTERIMAGE_STRIKE -> ANIM_KICK;
				case PRIMAL_BLITZ -> last ? ANIM_CLAW_FINISH : n % 2 == 0 ? ANIM_CLAW_R : ANIM_CLAW_L;
				case GOD_SPEED, X20_FLASH -> ANIM_RUSH_FINISH;
				default -> last ? ANIM_HOOK : n % 2 == 0 ? ANIM_JAB_R : ANIM_JAB_L;
			});
			float dmg = damage(p, switch (r.id) {
				case AFTERIMAGE_STRIKE -> AFTERIMAGE_STRIKE_DMG;
				case KAIOKEN_BLINK -> KAIOKEN_BLINK_HIT;
				case IT_SMASH -> IT_SMASH_DMG;
				case LIGHTNING_BLINK -> LIGHTNING_BLINK_DMG;
				case PRIMAL_BLITZ -> PRIMAL_BLITZ_HIT;
				case GOD_SPEED -> GOD_SPEED_DMG;
				case BLUE_BARRAGE -> BLUE_BARRAGE_HIT;
				case EGO_BLITZ -> EGO_BLITZ_HIT;
				default -> X20_FLASH_DMG;
			});
			double knock = IT_SMASH.equals(r.id) ? 0.0 : last ? 1.4 : 0.2;
			double lift = IT_SMASH.equals(r.id) ? -0.8 : last ? 0.3 : 0.05;
			t.invulnerableTime = 0;
			if (strike(p, t, spot, dmg, knock, lift, true, last)) {
				impact(p, t, last ? 1.6f : 1.0f);
				if (X20_FLASH.equals(r.id)) {
					p.crit(t);
				}
			}
			if (IT_SMASH.equals(r.id)) {
				Vec3 g = SaiyanKitMelee.groundBelow(level(p), t.position());
				fxAt(level(p), g, SaiyanKitFxPayload.CRATER, p.getId(), g, Vec3.ZERO, 2.5f, rgb, 1);
			}
			sound(p, last ? SaiyanKitSounds.FINISHER : SaiyanKitSounds.PUNCH_HEAVY, 0.7f, 1.0f + n * 0.07f);
		}
		if (age >= (long) BLINK_GAP * hits + 4) {
			end(p, r);
			fallSafe(p);
		}
	}

	/**
	 * Blinks beside {@code t} on the {@code away} side, facing them, only onto a spot with room and no lava or fire; failing that the
	 * first free spot round them ({@link SaiyanKitMelee#besideFor}), failing that he stays put. Returns where he stands.
	 */
	static Vec3 hop(ServerPlayer p, LivingEntity t, Vec3 away, int rgb) {
		Vec3 from = p.position();
		Vec3 flat = new Vec3(away.x, 0, away.z);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : flat.normalize();
		Vec3 spot = t.position().add(flat.scale(t.getBbWidth() * 0.5 + 0.9));
		if (!SaiyanKitMelee.clear(p, spot) || !harmless(level(p), spot, true)) {
			Vec3 alt = SaiyanKitMelee.besideFor(p, t);
			spot = alt != null ? alt : from;
		}
		if (spot != from) {
			ghost(p, from, spot, rgb);
			p.teleportTo(spot.x, spot.y, spot.z);
		}
		SaiyanKitSignature.face(p, t);
		return spot;
	}
}
