package com.projecthero.mod.sentry;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.sentry.data.SentryState;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.5 Sentry: bridges the universal ability slots to the Sentry (or, merged, the Void). Shift is read server-side. During the takeover
 * every key is dead ({@link #handle} ignores them: the Void has the body). Round 3 (2026-11-18, user: "Make Solar Gaze his G move ... Make
 * let it out his H ability ... Make V his shield ability. Make shift+G his disassemble ability. Make shift+R an aoe ability ... if sonic
 * boom is used while flying ... makes player fly 50% faster ... Remove the players calm ability and replace it with a different ability"):
 *
 * <pre>
 *   Sentry (v0.18.11: moveset 3, a tap and a hold)       The Void (merged)
 *   H        the suit of light on / off                   H        the Void suit on / off
 *   Hold H   Let It Out (the trial)                       Hold H   Return to the Sentry (below 90 Void)
 *   R        Golden Fury (five hits, last = Haymaker)     R        Tendril Lash (combo, 3rd = Impale)
 *            after a Haymaker that launched: Chase
 *   Hold R   Sun Breaker (let go: the punch)
 *   Shift+R  Solar Flare (AoE burst)                      Shift+R  Erase
 *   G        Photon Blasts                                G        Shadow Pool
 *   Hold G   Solar Gaze (eye beams)
 *   Shift+G  Light Lances                                 Shift+G  Swallow (the void sphere)
 *   Hold Shift+G  Light and Shadow
 *   Z        Sunfall (leap / dive slam)                   Z        Nightmare
 *   Hold Z   Solar Storm
 *   Shift+Z  A Million Suns (4 s wind-up)                 Shift+Z  Shadow Eclipse
 *   C        Sky Drag                                     C        Blot Out
 *   Hold C   Golden Cyclone (let go: the throw)
 *   Shift+C  Skyward Hurl                                 Shift+C  Shadow Clones
 *   X        Sonic Boom (ground) / Comet (flying)         X        Shadow Step (blink)
 *   Shift+X  Light Step
 *   V        Molecular Shield                             V        Umbral Shroud
 *   Hold V   Golden Guardian (the heal)
 *   Shift+V  Golden Sense                                 Shift+V  Shadow Meld
 *   2x Space  Flight (both forms)
 * </pre>
 * H reaches the server through {@code SentryActionPayload.LET_IT_OUT} ({@link #pressH}); Shift+H still opens the power wheel. Above 75
 * Void a Sentry attack key sometimes misfires into a Void move ({@link SentryConfig#MISFIRE_CHANCE}).
 */
public final class SentryAbilityManager {
	// the Sentry
	public static final String GOLDEN_FURY = "golden_fury";
	public static final String SOLAR_FLARE = "solar_flare";
	public static final String SOLAR_GAZE = "solar_gaze";
	public static final String SKYWARD_HURL = "skyward_hurl";
	public static final String SUNFALL = "sunfall";
	public static final String MILLION_SUNS = "million_suns";
	public static final String GOLDEN_GUARDIAN = "golden_guardian";
	public static final String MOLECULAR_SHIELD = "molecular_shield";
	public static final String GOLDEN_SENSE = "golden_sense";
	public static final String FLIGHT = "flight";
	public static final String DASH = "sonic_dash";
	public static final String LIGHT_STEP = "light_step";
	public static final String LET_IT_OUT = "let_it_out";
	// moveset 3 (v0.18.11): SentryStrikes
	public static final String CHASE = "chase";
	public static final String SUN_BREAKER = "sun_breaker";
	public static final String SKY_DRAG = "sky_drag";
	public static final String COMET = "comet";
	public static final String PHOTON_BLASTS = "photon_blasts";
	public static final String LIGHT_LANCES = "light_lances";
	public static final String SOLAR_STORM = "solar_storm";
	public static final String GOLDEN_CYCLONE = "golden_cyclone";
	public static final String LIGHT_AND_SHADOW = "light_and_shadow";
	/** Not a key: the cooldown of {@link SentryReform}. */
	public static final String REFORM = "reform";

	// the Void
	public static final String TENDRIL_LASH = "tendril_lash";
	public static final String ERASE = "erase";
	public static final String SHADOW_POOL = "shadow_pool";
	public static final String SWALLOW = "void_sphere";
	public static final String NIGHTMARE = "nightmare";
	public static final String SHADOW_ECLIPSE = "shadow_eclipse";
	public static final String BLOT_OUT = "blot_out";
	public static final String SHADOW_CLONES = "shadow_clones";
	public static final String SHADOW_STEP = "shadow_step";
	public static final String UMBRAL_SHROUD = "umbral_shroud";
	public static final String SHADOW_MELD = "shadow_meld";
	public static final String RETURN = "return";
	/** The takeover's own (v0.18.11): no key sends it. */
	public static final String TENDRIL_FIELD = "tendril_field";

	/** Every Void attack (the takeover picks from these). */
	public static final String[] VOID_ATTACKS = { TENDRIL_LASH, ERASE, SHADOW_POOL, SWALLOW, NIGHTMARE, SHADOW_ECLIPSE, BLOT_OUT, SHADOW_CLONES };

	private SentryAbilityManager() {
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!Sentry.hasPower(player)) {
			return false;
		}
		if (Sentry.inTakeover(player)) {
			return true; // the keys are the Void's (dead) while it has the body
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	public static void handle(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		if (slot.ordinal() >= AbilitySlot.CORE_COUNT || !player.isAlive() || player.isSpectator()) {
			return;
		}
		SentryState s = Sentry.state(player);
		if (s.inTakeover() || SunTrial.running(s) || SentryReform.reforming(player)) {
			return;
		}
		boolean shift = player.isShiftKeyDown();
		if (!pressed) {
			SentryStrikes.release(player, slot);
			SentryMoves.release(player, slot);
			return;
		}
		if (s.voidForm) {
			String id = voidMoveFor(slot, shift);
			if (id != null) {
				VoidMoves.use(player, id);
			}
			return;
		}
		if (!SentryStrikes.press(player, slot, shift)) {
			perform(player, sentryMoveFor(slot, shift), slot);
		}
	}

	/** A Sentry key has been decided (a tap, a hold, or a key with only one move): {@code id} goes off, or misfires. */
	static void perform(ServerPlayer player, String id, AbilitySlot slot) {
		SentryState s = Sentry.state(player);
		if (id == null || s.voidForm || s.inTakeover()) {
			return;
		}
		if (GOLDEN_FURY.equals(id) && SentryStrikes.chased(player) != null) {
			id = CHASE;
		}
		// above 75 Void the hand isn't always his: an attack key misfires into a Void move
		if (s.voidLevel >= SentryConfig.VOID_MISFIRE && isAttack(id) && player.getRandom().nextFloat() < SentryConfig.MISFIRE_CHANCE) {
			String dark = misfireOf(id);
			Sentry.say(player, "message.projecthero.sentry.misfire", ChatFormatting.DARK_GRAY);
			VoidMoves.misfire(player, dark);
			return;
		}
		SentryMoves.use(player, id, slot);
	}

	/**
	 * H held for a second (v0.18.11: a tap is the suit, {@link SentrySuit#toggle}; round 3, user: "Make let it out his H ability"): as the Sentry, Let It Out (the trial); merged with the Void, back to the Sentry
	 * (only below 90 Void). Nothing in the takeover, or while A Million Suns charges. From {@code SentryActionPayload.LET_IT_OUT}.
	 */
	public static void pressH(ServerPlayer player) {
		if (!Sentry.hasPower(player) || !player.isAlive() || player.isSpectator()) {
			return;
		}
		SentryState s = Sentry.state(player);
		if (s.inTakeover() || SunTrial.running(s) || s.sunsStart != 0L || SentryReform.reforming(player)) {
			return;
		}
		if (s.voidForm) {
			VoidMoves.returnToSentry(player);
		} else {
			LetItOut.begin(player);
		}
	}

	/** The Sentry move a key sends (tapped). */
	public static String sentryMoveFor(AbilitySlot slot, boolean shift) {
		return switch (slot) {
			case SLOT_1 -> shift ? SOLAR_FLARE : GOLDEN_FURY;
			case SLOT_2 -> shift ? LIGHT_LANCES : PHOTON_BLASTS;
			case SLOT_3 -> shift ? LIGHT_STEP : DASH; // X: the dash on the ground, Comet in the air; flight is double-tap Space
			case SLOT_4 -> shift ? MILLION_SUNS : SUNFALL;
			case SLOT_5 -> shift ? GOLDEN_SENSE : MOLECULAR_SHIELD;
			case SLOT_6 -> shift ? SKYWARD_HURL : SKY_DRAG;
			default -> null;
		};
	}

	/** What the key does held (v0.18.11), or null: such a key acts at once, the others on the release. */
	public static String holdMoveFor(AbilitySlot slot, boolean shift) {
		return switch (slot) {
			case SLOT_1 -> shift ? null : SUN_BREAKER;
			case SLOT_2 -> shift ? LIGHT_AND_SHADOW : SOLAR_GAZE;
			case SLOT_4 -> shift ? null : SOLAR_STORM;
			case SLOT_5 -> shift ? null : GOLDEN_GUARDIAN;
			case SLOT_6 -> shift ? null : GOLDEN_CYCLONE;
			default -> null;
		};
	}

	/** The Void move a key sends. */
	public static String voidMoveFor(AbilitySlot slot, boolean shift) {
		return switch (slot) {
			case SLOT_1 -> shift ? ERASE : TENDRIL_LASH;
			case SLOT_2 -> shift ? SWALLOW : SHADOW_POOL;
			case SLOT_3 -> SHADOW_STEP;
			case SLOT_4 -> shift ? SHADOW_ECLIPSE : NIGHTMARE;
			case SLOT_5 -> shift ? SHADOW_MELD : UMBRAL_SHROUD;
			case SLOT_6 -> shift ? SHADOW_CLONES : BLOT_OUT;
			default -> null;
		};
	}

	static boolean isAttack(String id) {
		return GOLDEN_FURY.equals(id) || SOLAR_FLARE.equals(id) || SOLAR_GAZE.equals(id) || LIGHT_AND_SHADOW.equals(id) || SKYWARD_HURL.equals(id)
				|| SUNFALL.equals(id) || MILLION_SUNS.equals(id) || CHASE.equals(id) || SUN_BREAKER.equals(id) || SKY_DRAG.equals(id)
				|| PHOTON_BLASTS.equals(id) || LIGHT_LANCES.equals(id) || SOLAR_STORM.equals(id) || GOLDEN_CYCLONE.equals(id);
	}

	/** What a misfiring Sentry key does instead. */
	static String misfireOf(String id) {
		return switch (id) {
			case SOLAR_GAZE, LIGHT_AND_SHADOW, SKYWARD_HURL, LIGHT_LANCES, SKY_DRAG, GOLDEN_CYCLONE -> SHADOW_POOL;
			case SUNFALL, MILLION_SUNS, SOLAR_STORM -> NIGHTMARE;
			default -> TENDRIL_LASH;
		};
	}

	/** The HUD's ids per slot: plain, then Shift (one id when Shift does the same). */
	public static String[] idsOf(AbilitySlot slot, boolean voidForm) {
		String a = voidForm ? voidMoveFor(slot, false) : sentryMoveFor(slot, false);
		String b = voidForm ? voidMoveFor(slot, true) : sentryMoveFor(slot, true);
		if (a == null) {
			return new String[0];
		}
		return a.equals(b) ? new String[] { a } : new String[] { a, b };
	}

	/** Sun a move costs (the HUD greys a move he can't pay for). Void moves cost no Sun. */
	public static float cost(String id) {
		return switch (id) {
			case GOLDEN_FURY -> SentryConfig.FURY_COST;
			case SOLAR_FLARE -> SentryConfig.FLARE_COST;
			case SOLAR_GAZE -> SentryConfig.GAZE_COST_PER_SECOND / 4f;
			case LIGHT_AND_SHADOW -> SentryConfig.TWIN_COST;
			case SKYWARD_HURL -> SentryConfig.HURL_COST;
			case SUNFALL -> SentryConfig.SUNFALL_COST;
			case MILLION_SUNS -> SentryConfig.SUNS_COST;
			case GOLDEN_GUARDIAN -> SentryConfig.GUARDIAN_COST;
			case MOLECULAR_SHIELD -> SentryConfig.MSHIELD_COST;
			case GOLDEN_SENSE -> SentryConfig.SENSE_COST;
			case DASH -> SentryConfig.DASH_COST;
			case LIGHT_STEP -> SentryConfig.LIGHT_STEP_COST;
			case CHASE -> SentryConfig.CHASE_COST;
			case SUN_BREAKER -> SentryConfig.BREAKER_COST;
			case SKY_DRAG -> SentryConfig.DRAG_COST;
			case COMET -> SentryConfig.COMET_COST;
			case PHOTON_BLASTS -> SentryConfig.BLAST_COST;
			case LIGHT_LANCES -> SentryConfig.LANCE_COST;
			case SOLAR_STORM -> SentryConfig.STORM_COST;
			case GOLDEN_CYCLONE -> SentryConfig.CYCLONE_COST;
			default -> 0f;
		};
	}

	/** Usable as far as the meters go (the HUD's grey-out). Client-safe. */
	public static boolean allowed(Player player, String id) {
		SentryState s = Sentry.peek(player);
		if (s == null) {
			return false;
		}
		if (LET_IT_OUT.equals(id)) {
			return s.letOutLockedUntil <= player.level().getGameTime() && s.letOutTrialStart == 0L;
		}
		if (RETURN.equals(id)) {
			return s.voidLevel < SentryConfig.RETURN_MAX_VOID;
		}
		return player.getAbilities().instabuild || s.sun + 1.0e-3f >= cost(id);
	}

	public static int cooldownRemaining(Player player, String id) {
		return Sentry.cooldownRemaining(player, id);
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case GOLDEN_FURY -> SentryConfig.FURY_COOLDOWN;
			case SOLAR_FLARE -> SentryConfig.FLARE_COOLDOWN;
			case SOLAR_GAZE -> SentryConfig.GAZE_COOLDOWN;
			case LIGHT_AND_SHADOW -> SentryConfig.TWIN_COOLDOWN;
			case SKYWARD_HURL -> SentryConfig.HURL_COOLDOWN;
			case SUNFALL -> SentryConfig.SUNFALL_COOLDOWN;
			case MILLION_SUNS -> SentryConfig.SUNS_COOLDOWN;
			case GOLDEN_GUARDIAN -> SentryConfig.GUARDIAN_COOLDOWN;
			case MOLECULAR_SHIELD -> SentryConfig.MSHIELD_COOLDOWN;
			case GOLDEN_SENSE -> SentryConfig.SENSE_COOLDOWN;
			case DASH -> SentryConfig.DASH_COOLDOWN;
			case LIGHT_STEP -> SentryConfig.LIGHT_STEP_COOLDOWN;
			case SUN_BREAKER -> SentryConfig.BREAKER_COOLDOWN;
			case SKY_DRAG -> SentryConfig.DRAG_COOLDOWN;
			case COMET -> SentryConfig.COMET_COOLDOWN;
			case PHOTON_BLASTS -> SentryConfig.BLAST_COOLDOWN;
			case LIGHT_LANCES -> SentryConfig.LANCE_COOLDOWN;
			case SOLAR_STORM -> SentryConfig.STORM_COOLDOWN;
			case GOLDEN_CYCLONE -> SentryConfig.CYCLONE_COOLDOWN;
			case REFORM -> SentryConfig.REFORM_COOLDOWN;
			case TENDRIL_LASH -> SentryConfig.LASH_COOLDOWN;
			case ERASE -> SentryConfig.ERASE_COOLDOWN;
			case SHADOW_POOL -> SentryConfig.POOL_COOLDOWN;
			case SWALLOW -> SentryConfig.SPHERE_COOLDOWN;
			case NIGHTMARE -> SentryConfig.NIGHTMARE_COOLDOWN;
			case SHADOW_ECLIPSE -> SentryConfig.ECLIPSE_COOLDOWN;
			case BLOT_OUT -> SentryConfig.BLOT_COOLDOWN;
			case SHADOW_CLONES -> SentryConfig.CLONE_COOLDOWN;
			case SHADOW_STEP -> SentryConfig.STEP_COOLDOWN;
			case UMBRAL_SHROUD -> SentryConfig.SHROUD_COOLDOWN;
			case SHADOW_MELD -> SentryConfig.MELD_COOLDOWN;
			default -> 1;
		};
	}
}
