package com.projecthero.mod.saiyan;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.titanshifter.TitanCombat;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2: stepping between the Saiyan forms -- H (next in the line), the wheel (any unlocked form), Shift+H (Base) -- and what
 * each costs.
 * <ul>
 *   <li>From Base, H starts the line last picked on the wheel; before any pick that is Kaioken, then Super once it is unlocked.</li>
 *   <li>v0.18.5: every price below is 0 (transforming is free; forms only drain). A form's price is the entry Ki of every form climbed to reach it, plus {@link SaiyanConfig#SKIP_KI} for each one the
 *   wheel skips that isn't mastered, so a skip is never cheaper than climbing. Another line is priced as if from Base. Stepping
 *   back down a line is free, with no shockwave and no invulnerability.</li>
 *   <li>Ultra Instinct can't be skipped to: -Sign- from Blue (or Blue Kaioken) under 30% health, Mastered from -Sign-.</li>
 * </ul>
 * The reads are client-safe: the wheel shows the prices the server charges.
 */
public final class SaiyanForms {
	// progress keys: unlocked forms (K3: Kaioken III has been used)
	public static final String SSJ = "ssj", FULL = "full", SSJ2 = "ssj2", SSJ3 = "ssj3", SSJ4 = "ssj4", SSG = "ssg", SSB = "ssb", K3 = "k3",
			UI = SaiyanState.UI, MUI = "mui", BK = "bk", K10 = "k10", K20 = "k20";
	/** Ticks spent in a form, auto-dodges in -Sign-, the line H starts (ordinal + 1), exhausted until. */
	public static final String T_SSJ = "t1", T_SSJ2 = "t2", T_SSG = "tg", DODGES = "dodge", LINE = "line", EXHAUSTED = "exh",
			LOCKOUT = "uilock", // no transforming until this game time (v0.18.2 Ultra Instinct ran dry; v0.18.3 any form)
			RECOVERY = "uistage"; // v0.18.7: the game time a top form (-Sign-, Mastered, Ultra Ego) ended; forms come back a stage a minute
	/**
	 * v0.18.5: time as a Saiyan (toward Super Saiyan), kills in Super Saiyan (toward Full Power), time in Blue (toward Blue Kaioken); the
	 * flicker (until, form ordinal + 1, cooldown until); M185: old saves' Blue Kaioken carried over once.
	 */
	public static final String T_K4 = "tk4", T_K10 = "tk10"; // v0.18.5 Kaioken rework: time at x4 (toward x10) and at x10 (toward x20)
	public static final String T_SAIYAN = "ts", KILLS = "kssj", T_SSB = "tb", FLICKER = "flk", FLICKER_FORM = "flkf", FLICKER_CD = "flkcd", M185 = "m185";
	/** v0.18.5: Great Apes so far, Golden ones so far (both kept for good), and the Great Ape on the wheel (after the first). */
	public static final String APE_N = "apen", GOLD_N = "goldn", APE_WHEEL = "apew";
	private static final String[] UNLOCKS = { SSJ, FULL, SSJ2, SSJ3, SSJ4, SSG, SSB, K3, UI, MUI, BK, APE_WHEEL, K10, K20 };
	private static final String[] CLOCKS = { T_SSJ, T_SSJ2, T_SSG, DODGES, LINE, T_SAIYAN, KILLS, T_SSB, FLICKER, FLICKER_FORM, FLICKER_CD, APE_N, GOLD_N, T_K4, T_K10 };

	/** v0.18.5: when this player began charging at full Ki, for the flicker (no worlds or entities held). */
	private static final Map<UUID, Long> AT_MAX = new ConcurrentHashMap<>();

	/** When the last transformation's invulnerable second began. */
	private static final Map<UUID, Long> SHIELDED = new ConcurrentHashMap<>();

	private SaiyanForms() {
	}

	static void clearSessionState() {
		SHIELDED.clear();
		AT_MAX.clear();
		com.projecthero.mod.saiyan.kit.SaiyanKaioken.clearSessionState();
	}

	static void forget(UUID id) {
		SHIELDED.remove(id);
		AT_MAX.remove(id);
		com.projecthero.mod.saiyan.kit.SaiyanKaioken.forget(id);
	}

	// ---------------------------------------------------------------- what is unlocked (client-safe)

	public static boolean has(Player p, String key) {
		SaiyanState s = Saiyan.peek(p);
		return s != null && s.has(key);
	}

	/** This player has {@code f} (the tail, health and Ki are checked on entering). Full Power replaces Super Saiyan. */
	public static boolean unlocked(Player p, SaiyanForm f) {
		if (!SaiyanPath.allows(p, f)) {
			return false; // v0.18.7: the other path's form (Kaioken / Blue Kaioken / UI for the Prince; Blue Evolved / Ultra Ego for Kakarot)
		}
		return switch (f) {
			case BASE, KAIOKEN_1, KAIOKEN_2, KAIOKEN_3 -> true;
			case KAIOKEN_10 -> has(p, K10); // v0.18.5: time at x4 (v0.18.7: 1:30)
			case KAIOKEN_20 -> has(p, K10) && has(p, K20); // v0.18.5: time at x10 (v0.18.7: 1:30)
			case SSJ -> has(p, SSJ) && !has(p, FULL);
			case SSJ_FULL -> has(p, FULL);
			case SSJ2 -> has(p, SSJ2);
			case SSJ3 -> has(p, SSJ3);
			case SSJ4 -> has(p, SSJ4);
			case SSG -> has(p, SSG);
			case SSB -> has(p, SSB);
			case SSB_KAIOKEN -> has(p, SSB) && has(p, BK); // v0.18.5: 15 min in Blue (was Kaioken III once)
			case UI_SIGN -> has(p, UI) && has(p, SSB);
			case MASTERED_UI -> has(p, MUI) && has(p, UI) && has(p, SSB);
			case GREAT_APE -> has(p, APE_WHEEL); // v0.18.5: picking it plays the Power Ball minigame
			case GOLDEN_GREAT_APE -> false;
			case SSB_EVOLVED -> has(p, SSB) && has(p, BK); // v0.18.7 Vegeta path: where Blue Kaioken opens (15 min in Blue)
			case ULTRA_EGO -> has(p, UI) && has(p, SSB); // v0.18.7 Vegeta path: where Ultra Instinct opens (the secret trial)
		};
	}

	/** v0.18.5: Golden Great Ape is open (5 Great Apes, Full Power and Super Saiyan 3). Client-safe. */
	public static boolean goldenReady(Player p) {
		return clockOf(p, APE_N) >= SaiyanConfig.GOLDEN_APES && has(p, FULL) && has(p, SSJ3);
	}

	/** Mastered forms are skipped without the surcharge. */
	private static boolean mastered(Player p, SaiyanForm f) {
		return switch (f) {
			case KAIOKEN_1, KAIOKEN_2 -> has(p, K3);
			case SSJ_FULL -> true;
			case SSJ2 -> has(p, SSJ3);
			case SSG -> has(p, SSB);
			default -> false;
		};
	}

	/** A line's forms, bottom to top, as this player climbs it (Ultra Instinct apart). */
	private static List<SaiyanForm> ladder(Player p, SaiyanForm.Line line) {
		return switch (line) {
			case KAIOKEN -> List.of(SaiyanForm.KAIOKEN_1); // v0.18.5: one form, entered at x2; Z raises the step (SaiyanKaioken)
			case SUPER -> List.of(has(p, FULL) ? SaiyanForm.SSJ_FULL : SaiyanForm.SSJ, SaiyanForm.SSJ2, SaiyanForm.SSJ3);
			case PRIMAL -> List.of(SaiyanForm.SSJ4);
			case DIVINE -> SaiyanPath.vegeta(p) ? List.of(SaiyanForm.SSG, SaiyanForm.SSB, SaiyanForm.SSB_EVOLVED, SaiyanForm.ULTRA_EGO)
					: List.of(SaiyanForm.SSG, SaiyanForm.SSB, SaiyanForm.SSB_KAIOKEN);
			default -> List.of();
		};
	}

	/** Every form on the wheel right now, Base first. */
	public static List<SaiyanForm> wheel(Player p) {
		List<SaiyanForm> out = new ArrayList<>();
		for (SaiyanForm f : SaiyanForm.values()) {
			// v0.18.5: one Kaioken on the wheel. v0.18.7 (user-approved): in Kaioken every lower step is on it too, to step down
			SaiyanForm cur = Saiyan.form(p);
			boolean lower = cur.line == SaiyanForm.Line.KAIOKEN && f.line == SaiyanForm.Line.KAIOKEN && f.kaiokenLevel() < cur.kaiokenLevel();
			if (unlocked(p, f) && (f.line != SaiyanForm.Line.KAIOKEN || f == SaiyanForm.KAIOKEN_1 || lower)) {
				out.add(f);
			}
		}
		return out;
	}

	/** Going back down the same line (the enum's order: -Sign- hits softer than Blue but comes after it). -Sign- to Blue Kaioken is paid for. */
	/** v0.18.5 Kaioken rework: Kaioken is always entered at x2, whichever step was asked for; only Z moves between the steps. */
	private static SaiyanForm kaiokenEntry(SaiyanForm from, SaiyanForm to) {
		return to.line == SaiyanForm.Line.KAIOKEN && from.line != SaiyanForm.Line.KAIOKEN ? SaiyanForm.KAIOKEN_1 : to;
	}

	private static boolean stepDown(SaiyanForm from, SaiyanForm to) {
		return from != SaiyanForm.BASE && from.line == to.line && to.ordinal() < from.ordinal() && !(from == SaiyanForm.UI_SIGN && to == SaiyanForm.SSB_KAIOKEN);
	}

	/**
	 * The Ki it takes to go from the current form to {@code to}. v0.18.5 (user: "Drain only, moves free too"): always 0, since every
	 * {@link SaiyanForm#entryKi} and {@link SaiyanConfig#SKIP_KI} is 0; the pricing is kept so a cost could come back as a number.
	 */
	public static float cost(Player p, SaiyanForm to) {
		SaiyanForm from = Saiyan.form(p);
		to = kaiokenEntry(from, to);
		if (to == SaiyanForm.BASE || to == from || stepDown(from, to)) {
			return 0f;
		}
		if (to.ultra() || from.ultra() && to == SaiyanForm.SSB_KAIOKEN) { // (v0.18.5: both ultra forms enter for 0)
			return to.entryKi;
		}
		List<SaiyanForm> steps = ladder(p, to.line);
		int target = steps.indexOf(to);
		float sum = 0f;
		for (int i = steps.indexOf(from) + 1; i <= target; i++) {
			SaiyanForm f = steps.get(i);
			sum += f.entryKi + (i < target && !mastered(p, f) ? SaiyanConfig.SKIP_KI : 0f);
		}
		return sum;
	}

	public static int exhaustedTicks(Player p) {
		SaiyanState s = Saiyan.peek(p);
		return s == null || !s.hasPower ? 0 : (int) Math.max(0L, Math.min(SaiyanConfig.EXHAUSTED, s.get(EXHAUSTED) - p.level().getGameTime()));
	}

	/** m:ss for a number of ticks, rounded up (the lockout messages, the HUD and the wheel). */
	public static String clock(int ticks) {
		int s = (ticks + 19) / 20;
		return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
	}

	/**
	 * Ticks left of the no-transforming lockout after running out of Ki in a form (0: none). Client-safe. v0.18.3: every form. v0.18.7: only
	 * the 30 s one after an ordinary form; the top forms have the staged {@link #recoveryTicks} instead.
	 */
	public static int lockoutTicks(Player p) {
		SaiyanState s = Saiyan.peek(p);
		return s == null || !s.hasPower ? 0
				: (int) Math.max(0L, Math.min(SaiyanConfig.KI_OUT_LOCKOUT, s.get(LOCKOUT) - p.level().getGameTime()));
	}

	// ---------------------------------------------------------------- v0.18.7 the staged recovery after a top form

	/**
	 * v0.18.7 (user: "you should basically be put on a 5 minute cooldown after using them and as the timer goes on you should gain access to
	 * more and more forms"): -Sign-, Mastered UI and Ultra Ego are the top forms. However one ends (Ki out, Ultra Ego's meter, Shift+H, a forced
	 * reset), the Saiyan is Exhausted for 15 s and then forms come back a stage a minute ({@link #stageMinute}). Death and losing the power clear it.
	 */
	public static boolean topForm(SaiyanForm f) {
		return f.ultra() || f == SaiyanForm.ULTRA_EGO;
	}

	/**
	 * The minute of the recovery a form opens at: SSJ / Full Power 1, SSJ2 / SSJ3 2, SSJ4 / God 3, Blue / Blue Evolved / Blue Kaioken /
	 * Kaioken 4, the top forms 5. The apes: the Great Ape with SSJ2 / SSJ3, the Golden one with SSJ4 / God (its strength sits there).
	 */
	public static int stageMinute(SaiyanForm f) {
		return switch (f) {
			case BASE -> 0;
			case SSJ, SSJ_FULL -> 1;
			case SSJ2, SSJ3, GREAT_APE -> 2;
			case SSJ4, SSG, GOLDEN_GREAT_APE -> 3;
			case SSB, SSB_EVOLVED, SSB_KAIOKEN, KAIOKEN_1, KAIOKEN_2, KAIOKEN_3, KAIOKEN_10, KAIOKEN_20 -> 4;
			case UI_SIGN, MASTERED_UI, ULTRA_EGO -> SaiyanConfig.RECOVERY_STAGES;
		};
	}

	/** Ticks since the recovery began, or -1 with none running. Client-safe. */
	public static int recoveryAge(Player p) {
		SaiyanState s = Saiyan.peek(p);
		if (s == null || !s.hasPower || !s.progress.containsKey(RECOVERY)) {
			return -1;
		}
		long age = p.level().getGameTime() - s.get(RECOVERY);
		if (age < 0L) {
			age = 0L; // the clock went back (a new world): count from now
		}
		return age >= SaiyanConfig.RECOVERY ? -1 : (int) age;
	}

	/** Ticks left of the whole recovery (0: none). Client-safe. */
	public static int recoveryTicks(Player p) {
		int age = recoveryAge(p);
		return age < 0 ? 0 : SaiyanConfig.RECOVERY - age;
	}

	/** The stages open now, 0 (Base only) to {@link SaiyanConfig#RECOVERY_STAGES} (all); all of them with no recovery running. Client-safe. */
	public static int recoveryStage(Player p) {
		int age = recoveryAge(p);
		return age < 0 ? SaiyanConfig.RECOVERY_STAGES : Math.min(SaiyanConfig.RECOVERY_STAGES, age / SaiyanConfig.RECOVERY_STAGE);
	}

	/** Ticks until {@code f} opens again (0: open now). Client-safe. */
	public static int recoveryTicks(Player p, SaiyanForm f) {
		int age = recoveryAge(p);
		return age < 0 ? 0 : Math.max(0, stageMinute(f) * SaiyanConfig.RECOVERY_STAGE - age);
	}

	/** Ticks until the next stage opens (0: none running). Client-safe. */
	public static int nextStageTicks(Player p) {
		int age = recoveryAge(p);
		return age < 0 ? 0 : SaiyanConfig.RECOVERY_STAGE - age % SaiyanConfig.RECOVERY_STAGE;
	}

	/** A top form ended: Base, Exhausted for 15 s, and the staged recovery from now. */
	static void recover(ServerPlayer p, SaiyanForm was) {
		set(p, SaiyanForm.BASE);
		long now = p.level().getGameTime();
		SaiyanState n = Saiyan.state(p).copy();
		n.progress.put(EXHAUSTED, now + SaiyanConfig.EXHAUSTED);
		n.progress.put(RECOVERY, now);
		n.progress.remove(LOCKOUT);
		Saiyan.save(p, n);
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SaiyanConfig.EXHAUSTED, 0, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, SaiyanConfig.EXHAUSTED, 0, false, true));
		sound(p, SaiyanSounds.POWER_DOWN, 0.8f, 0.9f);
		sound(p, SaiyanSounds.EXHAUSTED, 0.7f, 1.0f);
		p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1.0, p.getZ(), 10, 0.4, 0.6, 0.4, 0.02);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.recovery_start", Component.translatable(was.nameKey()),
				clock(SaiyanConfig.RECOVERY)).withStyle(ChatFormatting.RED), true);
	}

	/** Death, a new body, losing the power: no recovery left running. */
	public static void clearRecovery(SaiyanState n) {
		n.progress.remove(RECOVERY);
	}

	/**
	 * v0.18.2 (user): "once you activate a UI you cant detransform, you can only go from ui sign to mui". -Sign- and Mastered end only when Ki
	 * runs out (or on death, or a forced reset such as the Trials); by hand the one way out is -Sign- up to Mastered.
	 */
	public static boolean uiLocked(Player p) {
		return Saiyan.form(p).ultra();
	}

	/** Why this player can't enter {@code to} now (null = allowed). Client-safe. */
	public static Component refusal(Player p, SaiyanForm to) {
		SaiyanForm from = Saiyan.form(p);
		if (!Saiyan.hasPower(p) || !p.isAlive() || p.isSpectator() || from.ape()) {
			return Component.translatable("message.projecthero.saiyan.cant");
		}
		// v0.18.5: Z raises the step; v0.18.7: a lower step may be picked on the wheel (stepping down), never a higher one
		if (to == from || to.line == SaiyanForm.Line.KAIOKEN && from.line == SaiyanForm.Line.KAIOKEN && to.kaiokenLevel() >= from.kaiokenLevel()) {
			return Component.translatable("message.projecthero.saiyan.already_form", Component.translatable(to.nameKey()));
		}
		if (!unlocked(p, to)) {
			return Component.translatable("message.projecthero.saiyan.locked." + to.key);
		}
		if (from.ultra() && !(from == SaiyanForm.UI_SIGN && to == SaiyanForm.MASTERED_UI)) {
			return Component.translatable("message.projecthero.saiyan.ui_locked");
		}
		int waitFor = recoveryTicks(p, to); // v0.18.7: the staged recovery after a top form (the apes too)
		if (waitFor > 0) {
			return Component.translatable("message.projecthero.saiyan.recovery_locked", Component.translatable(to.nameKey()), clock(waitFor));
		}
		if (to == SaiyanForm.GREAT_APE) {
			// v0.18.5 (user): an ape needs no Ki, so the Ki-out lockout and exhaustion don't apply; the Power Ball has its own rules
			String why = SaiyanApeControl.blocked(p);
			return why == null ? null : Component.translatable(why);
		}
		int lockout = lockoutTicks(p);
		if (lockout > 0) {
			return Component.translatable("message.projecthero.saiyan.lockout", clock(lockout));
		}
		int exhausted = exhaustedTicks(p);
		if (exhausted > 0) {
			return Component.translatable("message.projecthero.saiyan.exhausted", (exhausted + 19) / 20);
		}
		if (to == SaiyanForm.SSJ4 && !Saiyan.hasTail(p)) {
			return Component.translatable("message.projecthero.saiyan.need_tail");
		}
		if (to == SaiyanForm.MASTERED_UI && from != SaiyanForm.UI_SIGN) {
			return Component.translatable("message.projecthero.saiyan.mui_from_sign");
		}
		// v0.18.2 (user): -Sign- no longer needs Blue first, from any form (or Base). v0.18.5 (user): -Sign- and Mastered both need you at
		// or under 38% health and at least 30% of your Ki bar (not spent). Only to get in: healing up later doesn't end it.
		if (to.ultra()) {
			Component why = uiEntryRefusal(p);
			if (why != null) {
				return why;
			}
		}
		if (kiFloor(to) > 0f) {
			return null; // the floor fills the bar back up
		}
		// v0.18.5 (user: "Drain only, moves free too"): transforming costs no Ki. Only an empty bar refuses a draining form, or it would
		// end the moment it began and lock them out
		if (to.drain > 0f && !p.getAbilities().instabuild && Saiyan.ki(p) < 1f) {
			return Component.translatable("message.projecthero.saiyan.form_empty");
		}
		return null;
	}

	/** v0.18.5 (user): why Ultra Instinct can't be entered right now (health over 38% or under 30% Ki), or null. Client-safe. */
	public static Component uiEntryRefusal(Player p) {
		if (p.getHealth() > p.getMaxHealth() * SaiyanConfig.UI_HEALTH + 1.0e-4f) {
			return Component.translatable("message.projecthero.saiyan.ui_health");
		}
		if (!p.getAbilities().instabuild && Saiyan.ki(p) < Saiyan.kiMax(p) * SaiyanConfig.UI_KI - 1.0e-4f) {
			return Component.translatable("message.projecthero.saiyan.ui_ki");
		}
		return null;
	}

	// ---------------------------------------------------------------- H

	/** The form a tap of H goes for (null at the top of the line). Client-safe. */
	public static SaiyanForm next(Player p) {
		SaiyanForm f = Saiyan.form(p);
		// v0.18.2 (user): when low, H goes for -Sign- from Base or any form, once it is unlocked (v0.18.5: at or under 38% health, 30% Ki)
		if (f != SaiyanForm.UI_SIGN && f != SaiyanForm.MASTERED_UI && !f.ape() && unlocked(p, SaiyanForm.UI_SIGN) && uiEntryRefusal(p) == null) {
			return SaiyanForm.UI_SIGN;
		}
		if (f == SaiyanForm.BASE) {
			SaiyanState s = Saiyan.peek(p);
			int pick = s == null ? -1 : (int) s.get(LINE) - 1;
			SaiyanForm.Line line = pick >= 0 && pick < SaiyanForm.Line.values().length ? SaiyanForm.Line.values()[pick]
					: has(p, SSJ) ? SaiyanForm.Line.SUPER : SaiyanForm.Line.KAIOKEN;
			boolean vegeta = SaiyanPath.vegeta(p);
			if (vegeta && line == SaiyanForm.Line.KAIOKEN) {
				line = SaiyanForm.Line.SUPER; // v0.18.7: no Kaioken on the Prince's path
			}
			List<SaiyanForm> steps = ladder(p, line);
			// v0.18.7: with nothing open, the Prince's H asks for Super Saiyan (and says what it still needs)
			return steps.isEmpty() || !unlocked(p, steps.get(0)) ? (vegeta ? SaiyanForm.SSJ : SaiyanForm.KAIOKEN_1) : steps.get(0);
		}
		if (f == SaiyanForm.UI_SIGN) {
			return SaiyanForm.MASTERED_UI;
		}
		List<SaiyanForm> steps = ladder(p, f.line);
		int i = steps.indexOf(f);
		return i < 0 || i + 1 >= steps.size() ? null : steps.get(i + 1);
	}

	public static boolean pressNext(ServerPlayer p) {
		if (Saiyan.form(p).ape()) {
			return false;
		}
		SaiyanForm to = next(p);
		if (to == null) {
			Saiyan.say(p, "message.projecthero.saiyan.top_form", ChatFormatting.GRAY);
			return false;
		}
		return enter(p, to);
	}

	/** A pick on the wheel. It also sets the line H starts from Base. */
	public static boolean pick(ServerPlayer p, SaiyanForm to) {
		if (to.ape()) {
			return false; // v0.18.5: the Great Ape on the wheel is the Power Ball minigame (SaiyanApeControl.powerBall)
		}
		if (to == SaiyanForm.BASE) {
			return powerDownByHand(p);
		}
		if (!enter(p, to)) {
			return false;
		}
		SaiyanState n = Saiyan.state(p).copy();
		n.progress.put(LINE, to.line.ordinal() + 1L);
		Saiyan.save(p, n);
		return true;
	}

	/** v0.18.2 (user): the share of the Ki bar entering {@code to} leaves at the least (0: none). */
	public static float kiFloor(SaiyanForm to) {
		return to == SaiyanForm.UI_SIGN ? SaiyanConfig.UI_SIGN_KI_FLOOR : to == SaiyanForm.MASTERED_UI ? SaiyanConfig.MASTERED_UI_KI_FLOOR : 0f;
	}

	/** Pays for and enters {@code to}, or says why not. */
	public static boolean enter(ServerPlayer p, SaiyanForm asked) {
		SaiyanForm to = kaiokenEntry(Saiyan.form(p), asked);
		Component why = refusal(p, to);
		if (why != null) {
			Saiyan.say(p, why.copy().withStyle(ChatFormatting.GRAY));
			return false;
		}
		boolean down = stepDown(Saiyan.form(p), to);
		float floor = kiFloor(to) * Saiyan.kiMax(p);
		if (floor > 0f) {
			Saiyan.setKi(p, Math.max(floor, Saiyan.ki(p))); // Mastered fills the bar; nothing else touches Ki on entry (v0.18.5)
		}
		set(p, to);
		if (to == SaiyanForm.KAIOKEN_3 && !has(p, K3)) {
			unlock(p, K3, null); // v0.18.5: Kaioken III no longer opens Blue Kaioken (15 min in Blue does)
		}
		if (down) {
			sound(p, SaiyanSounds.POWER_DOWN, 0.5f, 1.15f);
		} else {
			burst(p, to);
		}
		p.displayClientMessage(Component.translatable(to.nameKey()).withStyle(s -> s.withColor(to.auraColor & 0xFFFFFF).withBold(true)), true);
		return true;
	}

	/** The form changes: state and stats only. Also how the commands and the tests set one. */
	public static void set(ServerPlayer p, SaiyanForm to) {
		SaiyanState s = Saiyan.state(p);
		if (s.form == to) {
			return;
		}
		SaiyanUltraInstinct.formChanged(p, to); // v0.18.5: a new transformation may take an Energy Cell again
		SaiyanState n = s.copy();
		n.form = to;
		n.formSince = p.level().getGameTime();
		Saiyan.save(p, n);
		Saiyan.reconcile(p);
	}

	/** Entering a form: its sound, the 4-block shockwave, and a second without harm (at most once every 10 s). */
	public static void burst(ServerPlayer p, SaiyanForm to) {
		burst(p, to, true);
	}

	/** v0.18.5: the same, without its sound when {@code loud} is false (the cutscenes bring their own score). */
	public static void burst(ServerPlayer p, SaiyanForm to, boolean loud) {
		long now = p.level().getGameTime();
		Long last = SHIELDED.get(p.getUUID());
		if (last == null || now < last || now - last >= SaiyanConfig.ENTRY_INVULNERABLE_GAP) {
			SHIELDED.put(p.getUUID(), now);
		}
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, p.getBoundingBox().inflate(SaiyanConfig.ENTRY_SHOCK_RADIUS))) {
			if (e != p && e.isAlive() && !TitanCombat.isBoss(e) && e.distanceTo(p) <= SaiyanConfig.ENTRY_SHOCK_RADIUS + e.getBbWidth() * 0.5) {
				AbilityHelpers.knockbackFrom(e, p.position(), 1.2);
			}
		}
		SaiyanKit.shockwave(p, (float) SaiyanConfig.ENTRY_SHOCK_RADIUS, to.auraColor & 0xFFFFFF);
		// weak forms crack higher, strong ones deeper; Ultra Instinct rings
		if (loud) {
			sound(p, SaiyanSounds.TRANSFORM_BURST, 0.95f, to.ultra() ? 1.2f : to.kaiokenLevel() > 0 ? 1.12f : 1.08f - 0.16f * to.power);
		}
		p.serverLevel().sendParticles(Saiyan.dust(to.auraColor, 2.0f), p.getX(), p.getY() + 1.0, p.getZ(), 30, 0.6, 1.0, 0.6, 0.0);
	}

	/** The second after transforming. */
	public static boolean invulnerable(Player p) {
		Long since = SHIELDED.get(p.getUUID());
		long d = since == null ? -1L : p.level().getGameTime() - since;
		return d >= 0L && d < SaiyanConfig.ENTRY_INVULNERABLE;
	}

	private static void sound(ServerPlayer p, SoundEvent e, float vol, float pitch) {
		p.level().playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), e, SoundSource.PLAYERS, vol, pitch);
	}

	/** Shift+H or the wheel's Base: {@link #powerDown}, except Ultra Instinct can't be left by hand (v0.18.2). */
	public static boolean powerDownByHand(ServerPlayer p) {
		if (uiLocked(p)) {
			Saiyan.say(p, "message.projecthero.saiyan.ui_locked", ChatFormatting.GRAY);
			return false;
		}
		return powerDown(p);
	}

	/** Back to Base, free (also the forced resets such as the moon; the Trials use {@link #freshStart}). A Great Ape can't until its time is up; a Golden one can. */
	public static boolean powerDown(ServerPlayer p) {
		SaiyanForm f = Saiyan.form(p);
		if (f == SaiyanForm.BASE) {
			return false;
		}
		if (f == SaiyanForm.GREAT_APE) {
			Saiyan.say(p, "message.projecthero.saiyan.ape_wild", ChatFormatting.GRAY);
			return false;
		}
		if (f == SaiyanForm.GOLDEN_GREAT_APE) {
			SaiyanMoon.end(p, false, false);
			return true;
		}
		if (topForm(f)) {
			recover(p, f); // v0.18.7: Shift+H out of Ultra Ego, or a forced reset out of any top form: Exhausted and the staged recovery
			return true;
		}
		set(p, SaiyanForm.BASE);
		sound(p, SaiyanSounds.POWER_DOWN, 0.8f, 1.0f);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.power_down").withStyle(ChatFormatting.GRAY), true);
		return true;
	}

	/**
	 * v0.18.7 (user: "No, clear it in Trials"): the Trials reset between matches and on the way in or out. Back to Base like {@link #powerDown}, but a top form
	 * starts no recovery, and any Exhausted state, staged recovery or Ki-out lockout left over is cleared, so every match starts fresh. The other forced
	 * resets (the moon) keep going through {@link #powerDown}.
	 */
	public static void freshStart(ServerPlayer p) {
		SaiyanForm f = Saiyan.form(p);
		if (topForm(f)) {
			set(p, SaiyanForm.BASE);
			sound(p, SaiyanSounds.POWER_DOWN, 0.8f, 1.0f);
		} else if (f != SaiyanForm.BASE) {
			powerDown(p);
		}
		SaiyanState s = Saiyan.state(p);
		if (s == null || !s.hasPower) {
			return;
		}
		if (s.progress.containsKey(EXHAUSTED) || s.progress.containsKey(RECOVERY) || s.progress.containsKey(LOCKOUT)) {
			boolean wasExhausted = exhaustedTicks(p) > 0;
			SaiyanState n = s.copy();
			n.progress.remove(EXHAUSTED);
			n.progress.remove(RECOVERY);
			n.progress.remove(LOCKOUT);
			Saiyan.save(p, n);
			if (wasExhausted) {
				p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
				p.removeEffect(MobEffects.WEAKNESS);
			}
		}
	}

	/** v0.18.3: how long no form can be entered after running out of Ki in {@code form}. v0.18.7: the top forms have the staged recovery instead. */
	public static int lockoutAfter(SaiyanForm form) {
		return topForm(form) ? SaiyanConfig.RECOVERY : SaiyanConfig.KI_OUT_LOCKOUT;
	}

	/** Out of Ki while transformed: Exhausted for 15 s, and no transforming for {@link #lockoutAfter} (v0.18.3: after every form). */
	static void exhaust(ServerPlayer p) {
		SaiyanForm was = Saiyan.form(p);
		if (was.ape()) {
			return; // v0.18.5: an ape drains no Ki and stays until its time is up
		}
		if (topForm(was)) {
			recover(p, was); // v0.18.7
			return;
		}
		set(p, SaiyanForm.BASE);
		SaiyanState n = Saiyan.state(p).copy();
		n.progress.put(EXHAUSTED, p.level().getGameTime() + SaiyanConfig.EXHAUSTED);
		n.progress.put(LOCKOUT, p.level().getGameTime() + lockoutAfter(was));
		Saiyan.save(p, n);
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SaiyanConfig.EXHAUSTED, 0, false, true));
		p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, SaiyanConfig.EXHAUSTED, 0, false, true));
		sound(p, SaiyanSounds.POWER_DOWN, 0.8f, 0.9f);
		sound(p, SaiyanSounds.EXHAUSTED, 0.7f, 1.0f);
		p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1.0, p.getZ(), 10, 0.4, 0.6, 0.4, 0.02);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.out_of_ki", clock(lockoutAfter(was))).withStyle(ChatFormatting.RED), true);
	}

	public static void clearExhaustion(ServerPlayer p) {
		if (exhaustedTicks(p) <= 0) {
			return;
		}
		SaiyanState n = Saiyan.state(p).copy();
		n.progress.remove(EXHAUSTED);
		Saiyan.save(p, n);
		p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
		p.removeEffect(MobEffects.WEAKNESS);
	}

	// ---------------------------------------------------------------- unlocking

	/** Saves {@code key} and tells the player about {@code f} (null: quietly). */
	public static void unlock(ServerPlayer p, String key, SaiyanForm f) {
		SaiyanState n = Saiyan.state(p).copy();
		if (n.has(key)) {
			return;
		}
		n.progress.put(key, 1L);
		Saiyan.save(p, n);
		f = f == null ? null : SaiyanPath.counterpart(SaiyanPath.vegeta(p), f); // v0.18.7: the Prince hears of Blue Evolved / Ultra Ego, never Kaioken
		if (f == null) {
			return;
		}
		SaiyanForm shown = f;
		sound(p, SaiyanSounds.KI_CHARGE_START, 0.8f, 1.2f);
		p.serverLevel().sendParticles(Saiyan.dust(f.auraColor, 1.6f), p.getX(), p.getY() + 1.0, p.getZ(), 30, 0.5, 0.9, 0.5, 0.0);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.unlocked", Component.translatable(f.nameKey()))
				.withStyle(s -> s.withColor(shown.auraColor & 0xFFFFFF).withBold(true)), false);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.unlocked." + f.key).withStyle(ChatFormatting.GRAY), false);
	}

	/** v0.18.5: Super Saiyan can awaken once they've been a Saiyan for {@link SaiyanConfig#SSJ_SAIYAN_TICKS}. */
	public static boolean ssjReady(Player p) {
		return clockOf(p, T_SAIYAN) >= SaiyanConfig.SSJ_SAIYAN_TICKS;
	}

	/** A progress number (a clock, a count). Client-safe. */
	public static long clockOf(Player p, String key) {
		SaiyanState s = Saiyan.peek(p);
		return s == null ? 0L : s.get(key);
	}

	/** v0.18.5: the Wither's fall unlocks Super Saiyan 2 once they've spent {@link SaiyanConfig#SSJ2_TICKS} in Super Saiyan. */
	public static boolean ssj2Ready(Player p) {
		return clockOf(p, T_SSJ) >= SaiyanConfig.SSJ2_TICKS;
	}

	/**
	 * v0.18.5: a kill. In Super Saiyan, with {@link SaiyanConfig#FULL_POWER_TICKS} in it behind them, every enemy (a monster or a
	 * player) counts toward Full Power: {@link SaiyanConfig#FULL_KILLS} of them unlock it.
	 */
	public static void onKill(ServerPlayer p, LivingEntity dead) {
		SaiyanState s = Saiyan.state(p);
		if (s.has(FULL) || !s.form.firstSuper() || flickering(p) || s.get(T_SSJ) < SaiyanConfig.FULL_POWER_TICKS
				|| !(dead instanceof net.minecraft.world.entity.monster.Enemy || dead instanceof Player) || dead == p) {
			return;
		}
		SaiyanState n = s.copy();
		long kills = n.progress.merge(KILLS, 1L, Long::sum);
		Saiyan.save(p, n);
		if (kills >= SaiyanConfig.FULL_KILLS) {
			unlock(p, FULL, SaiyanForm.SSJ_FULL);
			if (Saiyan.form(p) == SaiyanForm.SSJ) {
				set(p, SaiyanForm.SSJ_FULL);
			}
		} else if (kills % 10 == 0) {
			p.displayClientMessage(Component.translatable("message.projecthero.saiyan.full_kills", kills, SaiyanConfig.FULL_KILLS).withStyle(ChatFormatting.GOLD), true);
		}
	}

	// ---------------------------------------------------------------- v0.18.5 what is left to unlock (the wheel's panel; client-safe)

	/** The locked forms worth showing next, in climbing order: each line's next step, then Ultra Instinct. Apes and SSJ4 apart. */
	public static List<SaiyanForm> nextLocked(Player p) {
		List<SaiyanForm> out = new ArrayList<>();
		boolean vegeta = SaiyanPath.vegeta(p); // v0.18.7: the Prince's path has no Kaioken, and Blue Evolved / Ultra Ego for BK / UI
		if (vegeta) {
			// no Kaioken steps
		} else if (!has(p, K10)) { // v0.18.5 Kaioken rework: the next step's progress
			out.add(SaiyanForm.KAIOKEN_10);
		} else if (!has(p, K20)) {
			out.add(SaiyanForm.KAIOKEN_20);
		}
		if (!has(p, SSJ)) {
			out.add(SaiyanForm.SSJ);
			apes(p, out);
			return out;
		}
		if (!has(p, FULL)) {
			out.add(SaiyanForm.SSJ_FULL);
		}
		if (!has(p, SSJ2)) {
			out.add(SaiyanForm.SSJ2);
		} else if (!has(p, SSJ3)) {
			out.add(SaiyanForm.SSJ3);
		}
		if (!has(p, SSG)) {
			out.add(SaiyanForm.SSG);
		} else if (!has(p, SSB)) {
			out.add(SaiyanForm.SSB);
		} else {
			if (!has(p, BK)) {
				out.add(vegeta ? SaiyanForm.SSB_EVOLVED : SaiyanForm.SSB_KAIOKEN);
			}
			if (!has(p, UI)) {
				out.add(vegeta ? SaiyanForm.ULTRA_EGO : SaiyanForm.UI_SIGN);
			} else if (!has(p, MUI) && !vegeta) {
				out.add(SaiyanForm.MASTERED_UI);
			}
		}
		apes(p, out);
		return out;
	}

	/** v0.18.5: the ape line's next step. */
	private static void apes(Player p, List<SaiyanForm> out) {
		if (!has(p, APE_WHEEL)) {
			out.add(SaiyanForm.GREAT_APE);
		} else if (!goldenReady(p)) {
			out.add(SaiyanForm.GOLDEN_GREAT_APE);
		} else if (!has(p, SSJ4)) {
			out.add(SaiyanForm.SSJ4);
		}
	}

	private static Component left(Player p, String clockKey, long goal) {
		long left = Math.max(0L, goal - clockOf(p, clockKey));
		return left <= 0L ? Component.translatable("screen.projecthero.saiyan.req.done") : Component.translatable("screen.projecthero.saiyan.req.left", clock((int) Math.min(Integer.MAX_VALUE, left)));
	}

	/** v0.18.7: time spent so far toward {@code goal}, rounded down (m:ss). */
	private static String spent(Player p, String clockKey, long goal) {
		int s = (int) (Math.min(goal, clockOf(p, clockKey)) / 20L);
		return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
	}

	/** What {@code f} still needs, with the progress so far (time left, kills 37/100...). */
	public static Component requirement(Player p, SaiyanForm f) {
		String k = "screen.projecthero.saiyan.req." + f.key;
		return switch (f) {
			case SSJ -> Component.translatable(k, left(p, T_SAIYAN, SaiyanConfig.SSJ_SAIYAN_TICKS));
			case SSJ_FULL -> Component.translatable(k, left(p, T_SSJ, SaiyanConfig.FULL_POWER_TICKS), clockOf(p, KILLS), SaiyanConfig.FULL_KILLS);
			case SSJ2 -> Component.translatable(k, left(p, T_SSJ, SaiyanConfig.SSJ2_TICKS));
			case SSJ3 -> Component.translatable(k, left(p, T_SSJ2, SaiyanConfig.SSJ3_TICKS));
			case SSG -> Component.translatable(has(p, SSJ3) ? k + ".ready" : k);
			case SSB -> Component.translatable(k, left(p, T_SSG, SaiyanConfig.SSB_TICKS));
			case SSB_KAIOKEN, SSB_EVOLVED -> Component.translatable(k, left(p, T_SSB, SaiyanConfig.SSB_KAIOKEN_TICKS));
			// v0.18.7: "0:42 / 1:30 in Kaioken x4"
			case KAIOKEN_10 -> Component.translatable(k, spent(p, T_K4, SaiyanConfig.KAIOKEN_X10_TICKS), clock((int) SaiyanConfig.KAIOKEN_X10_TICKS));
			case KAIOKEN_20 -> Component.translatable(has(p, K10) ? k : k + ".locked", spent(p, T_K10, SaiyanConfig.KAIOKEN_X20_TICKS),
					clock((int) SaiyanConfig.KAIOKEN_X20_TICKS));
			case MASTERED_UI -> Component.translatable(k, clockOf(p, DODGES), SaiyanConfig.MASTERED_DODGES);
			case GOLDEN_GREAT_APE -> Component.translatable(k, Math.min(clockOf(p, APE_N), SaiyanConfig.GOLDEN_APES), SaiyanConfig.GOLDEN_APES);
			case SSJ4 -> Component.translatable(goldenReady(p) ? k : k + ".locked", Math.min(clockOf(p, GOLD_N), SaiyanConfig.SSJ4_GOLDENS), SaiyanConfig.SSJ4_GOLDENS);
			default -> Component.translatable(k);
		};
	}

	/** The flicker line for the current form (null: none here). */
	public static Component flickerLine(Player p) {
		SaiyanForm to = flickerTarget(p);
		if (to == null && !flickering(p)) {
			return null;
		}
		if (flickering(p)) {
			return Component.translatable("screen.projecthero.saiyan.flicker.on", clock(flickerTicks(p)));
		}
		int cd = flickerCooldown(p);
		return cd > 0 ? Component.translatable("screen.projecthero.saiyan.flicker.cooldown", Component.translatable(to.nameKey()), clock(cd))
				: Component.translatable("screen.projecthero.saiyan.flicker.ready", Component.translatable(to.nameKey()));
	}

	// ---------------------------------------------------------------- v0.18.5 flickers

	/** The form a flicker would reach from the current one (null: none -- the next is unlocked, or there is no flicker here). Client-safe. */
	public static SaiyanForm flickerTarget(Player p) {
		SaiyanForm f = Saiyan.form(p);
		if (f.firstSuper() && !has(p, SSJ2)) {
			return SaiyanForm.SSJ2;
		}
		// once 30 min in 2 are done the charge belongs to Super Saiyan 3's own unlock (a minute's charge), not a flicker
		if (f == SaiyanForm.SSJ2 && !has(p, SSJ3) && clockOf(p, T_SSJ2) < SaiyanConfig.SSJ3_TICKS) {
			return SaiyanForm.SSJ3;
		}
		if (f == SaiyanForm.SSG && !has(p, SSB)) {
			return SaiyanForm.SSB;
		}
		return null;
	}

	/** Ticks left of a flicker (0: not flickering). Client-safe. */
	public static int flickerTicks(Player p) {
		long until = clockOf(p, FLICKER);
		return until <= 0L ? 0 : (int) Math.max(0L, Math.min(SaiyanConfig.FLICKER_TICKS, until - p.level().getGameTime()));
	}

	public static boolean flickering(Player p) {
		return flickerTicks(p) > 0;
	}

	/** Ticks until the next flicker may start (0: ready). Client-safe. */
	public static int flickerCooldown(Player p) {
		return (int) Math.max(0L, Math.min(SaiyanConfig.FLICKER_COOLDOWN, clockOf(p, FLICKER_CD) - p.level().getGameTime()));
	}

	/** Ticks of the current full-Ki charge toward a flicker (the HUD shows it filling). Server only. */
	public static int flickerCharge(Player p) {
		Long since = AT_MAX.get(p.getUUID());
		return since == null ? 0 : (int) Math.max(0L, p.level().getGameTime() - since);
	}

	/** Tests: as if {@code ticks} more had passed on the flicker's clocks (the full-Ki charge and the flicker itself), then one tick of it. */
	public static void flickerStep(ServerPlayer p, int ticks) {
		AT_MAX.computeIfPresent(p.getUUID(), (k, v) -> v - ticks);
		SaiyanState s = Saiyan.state(p);
		if (s.get(FLICKER) > 0L) {
			SaiyanState n = s.copy();
			n.progress.put(FLICKER, s.get(FLICKER) - ticks);
			n.progress.put(FLICKER_CD, s.get(FLICKER_CD) - ticks);
			Saiyan.save(p, n);
		}
		tickFlicker(p);
	}

	/** Once a tick: a flicker ending, or one charging up. */
	static void tickFlicker(ServerPlayer p) {
		SaiyanState s = Saiyan.state(p);
		long now = p.level().getGameTime();
		if (s.get(FLICKER) > 0L) {
			int ord = (int) s.get(FLICKER_FORM) - 1;
			SaiyanForm in = ord >= 0 && ord < SaiyanForm.values().length ? SaiyanForm.values()[ord] : null;
			if (s.form != in || now >= s.get(FLICKER)) {
				boolean timeUp = s.form == in;
				SaiyanState n = s.copy();
				n.progress.remove(FLICKER);
				n.progress.remove(FLICKER_FORM);
				n.progress.put(FLICKER_CD, now + SaiyanConfig.FLICKER_COOLDOWN);
				Saiyan.save(p, n);
				if (timeUp) { // all the way back to Base (v0.18.5 user), not the form it began in
					set(p, SaiyanForm.BASE);
					sound(p, SaiyanSounds.POWER_DOWN, 0.9f, 0.85f);
					p.displayClientMessage(Component.translatable("message.projecthero.saiyan.flicker_end", clock(SaiyanConfig.FLICKER_COOLDOWN))
							.withStyle(ChatFormatting.GRAY), true);
				}
			}
			AT_MAX.remove(p.getUUID());
			return;
		}
		SaiyanForm to = flickerTarget(p);
		boolean full = s.charging && now >= s.chargeSince && s.ki >= Saiyan.kiMax(p) - 0.5f;
		if (to == null || !full || now < s.get(FLICKER_CD) || lockoutTicks(p) > 0 || exhaustedTicks(p) > 0 || recoveryTicks(p, to) > 0) {
			AT_MAX.remove(p.getUUID());
			return;
		}
		long since = AT_MAX.computeIfAbsent(p.getUUID(), k -> now);
		if (now - since < SaiyanConfig.FLICKER_CHARGE) {
			return;
		}
		AT_MAX.remove(p.getUUID());
		Saiyan.setCharging(p, false);
		set(p, to);
		burst(p, to);
		SaiyanState n = Saiyan.state(p).copy();
		n.progress.put(FLICKER, now + SaiyanConfig.FLICKER_TICKS);
		n.progress.put(FLICKER_FORM, to.ordinal() + 1L);
		Saiyan.save(p, n);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.flicker_start", Component.translatable(to.nameKey()))
				.withStyle(s2 -> s2.withColor(to.auraColor & 0xFFFFFF).withBold(true)), true);
	}

	/** The first Super Saiyan awakening: free, with enough Ki to use it. v0.18.5: only after {@link #ssjReady}. */
	public static void awaken(ServerPlayer p) {
		if (has(p, SSJ) || !p.isAlive() || !ssjReady(p)) {
			return;
		}
		unlock(p, SSJ, SaiyanForm.SSJ);
		if (Saiyan.form(p).ape()) {
			return;
		}
		clearExhaustion(p);
		Saiyan.setKi(p, Math.max(Saiyan.ki(p), SaiyanConfig.AWAKEN_KI));
		if (Saiyan.form(p).power < SaiyanForm.SSJ.power || Saiyan.form(p).kaiokenLevel() > 0) {
			set(p, SaiyanForm.SSJ);
			burst(p, SaiyanForm.SSJ);
		}
	}

	/** Counts {@code key} up by a tick, in place, stopping at {@code cap} (the clocks never need to run past their goal). */
	private static long count(SaiyanState s, String key, long cap) {
		long v = s.get(key);
		if (v < cap) {
			s.progress.put(key, ++v);
		}
		return v;
	}

	/**
	 * Time in a form, once a tick (v0.18.5 rules, the time is the first half of each unlock): as a Saiyan toward Super Saiyan; in Super
	 * Saiyan toward Full Power's kills and Super Saiyan 2; in 2 toward 3 (then a minute's charge); in God toward Blue (saiyan.scene); in
	 * Blue toward Blue Kaioken. A flicker counts toward nothing. Counts in place, like the Ki bar.
	 */
	static void master(ServerPlayer p) {
		SaiyanState s = Saiyan.state(p);
		if (!s.has(M185)) { // v0.18.5: a save that had Blue Kaioken under the old rule (Blue + Kaioken III) keeps it
			SaiyanState n = s.copy();
			if (n.has(SSB) && n.has(K3)) {
				n.progress.put(BK, 1L);
			}
			n.progress.put(M185, 1L);
			Saiyan.save(p, n);
			s = Saiyan.state(p);
		}
		tickFlicker(p);
		s = Saiyan.state(p);
		if (flickering(p)) {
			return;
		}
		if (!s.has(SSJ)) {
			count(s, T_SAIYAN, SaiyanConfig.SSJ_SAIYAN_TICKS);
		}
		switch (s.form) {
			case SSJ, SSJ_FULL -> {
				if (!s.has(FULL) || !s.has(SSJ2)) {
					count(s, T_SSJ, Math.max(SaiyanConfig.FULL_POWER_TICKS, SaiyanConfig.SSJ2_TICKS));
				}
			}
			case SSJ2 -> {
				if (!s.has(SSJ3) && count(s, T_SSJ2, SaiyanConfig.SSJ3_TICKS) >= SaiyanConfig.SSJ3_TICKS && s.charging
						&& p.level().getGameTime() - s.chargeSince >= SaiyanConfig.SSJ3_CHARGE) {
					unlock(p, SSJ3, SaiyanForm.SSJ3);
				}
			}
			case KAIOKEN_3 -> { // v0.18.5 Kaioken rework: time at x4 opens x10 (v0.18.7: 1:30)
				if (!s.has(K10) && count(s, T_K4, SaiyanConfig.KAIOKEN_X10_TICKS) >= SaiyanConfig.KAIOKEN_X10_TICKS) {
					unlock(p, K10, SaiyanForm.KAIOKEN_10);
				}
			}
			case KAIOKEN_10 -> { // ...and time at x10 opens x20
				if (!s.has(K20) && count(s, T_K10, SaiyanConfig.KAIOKEN_X20_TICKS) >= SaiyanConfig.KAIOKEN_X20_TICKS) {
					unlock(p, K20, SaiyanForm.KAIOKEN_20);
				}
			}
			case SSB -> {
				if (!s.has(BK) && count(s, T_SSB, SaiyanConfig.SSB_KAIOKEN_TICKS) >= SaiyanConfig.SSB_KAIOKEN_TICKS) {
					unlock(p, BK, SaiyanForm.SSB_KAIOKEN);
				}
			}
			case SSG -> {
				// v0.18.5: 30 min here, then a stronger foe knocks them to half health: the awakening (saiyan.scene.BlueAwakening)
				if (!s.has(SSB)) {
					s.progress.merge(T_SSG, 1L, Long::sum);
				}
			}
			default -> {
			}
		}
	}

	/** v0.18.5 test command: the progress key of {@code f}'s unlock (null: always open, or not unlockable this way). */
	public static String keyOf(SaiyanForm f) {
		return switch (f) {
			case SSJ -> SSJ;
			case SSJ_FULL -> FULL;
			case SSJ2 -> SSJ2;
			case SSJ3 -> SSJ3;
			case SSJ4 -> SSJ4;
			case SSG -> SSG;
			case SSB -> SSB;
			case SSB_KAIOKEN, SSB_EVOLVED -> BK; // v0.18.7: Blue Evolved shares Blue Kaioken's unlock
			case UI_SIGN, ULTRA_EGO -> UI; // ...and Ultra Ego Ultra Instinct's
			case MASTERED_UI -> MUI;
			case GREAT_APE -> APE_WHEEL;
			case KAIOKEN_10 -> K10;
			case KAIOKEN_20 -> K20;
			default -> null;
		};
	}

	/** v0.18.5 test command: takes one unlock away (back to Base if they're in that form). */
	public static boolean lock(ServerPlayer p, SaiyanForm f) {
		String key = keyOf(f);
		if (key == null || !has(p, key)) {
			return false;
		}
		if (Saiyan.form(p) == f || f == SaiyanForm.SSJ_FULL && Saiyan.form(p) == SaiyanForm.SSJ_FULL) {
			set(p, SaiyanForm.BASE);
		}
		SaiyanState n = Saiyan.state(p).copy();
		n.progress.remove(key);
		Saiyan.save(p, n);
		return true;
	}

	/** Operators: every form, or none (the mastery clocks too). */
	public static void unlockAll(ServerPlayer p, boolean on) {
		if (!on && Saiyan.form(p).ape()) {
			SaiyanMoon.end(p, true, false);
		}
		SaiyanState n = Saiyan.state(p).copy();
		for (String k : UNLOCKS) {
			if (on) {
				n.progress.put(k, 1L);
			} else {
				n.progress.remove(k);
			}
		}
		if (!on) {
			for (String k : CLOCKS) {
				n.progress.remove(k);
			}
		}
		Saiyan.save(p, n);
		if (!on) {
			set(p, SaiyanForm.BASE);
		} else if (Saiyan.form(p) == SaiyanForm.SSJ) {
			set(p, SaiyanForm.SSJ_FULL);
		}
	}
}
