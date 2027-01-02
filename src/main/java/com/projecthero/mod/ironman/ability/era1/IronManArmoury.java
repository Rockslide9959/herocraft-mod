package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.RepulsorArm;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.entity.IronManMissileEntity;
import com.projecthero.mod.ironman.nanite.Nanites;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.shield.ForceBubble;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) THE UNIFIED IRON MAN KIT -- the shared moves of the Mk 2, 3, 6, 7, 8 and 9 ({@link ArmourySpec} holds each suit's
 * numbers). One class so every suit's Repulsor, Barrage, Charged Repulsor, Arm Rocket, Unibeam, heat vent, weapon wheel and wheel
 * weapons behave the same way.
 *
 * <ul>
 *   <li><b>R</b> (HOLD): a press shorter than {@link ArmourySpec#CHARGE_THRESHOLD_TICKS} fires the Repulsor Blast from the next palm
 *       (alternating). Held past it (with the charge ready) both palms charge; the release fires BOTH at once, the per-arm damage
 *       each, great knockback ({@link ArmourySpec#CHARGE_FULL_TICKS} to full power, auto-fires after {@link ArmourySpec#CHARGE_MAX_HOLD_TICKS}).</li>
 *   <li><b>Shift+R</b>: the Barrage -- 10 shots on their own, alternating palms (the Mk 2: the Repulsor Flash).</li>
 *   <li><b>Z</b>: the Arm Rocket (the Mk I rocket's exact blast; it breaks blocks with mobGriefing + the mod's terrain switch, never
 *       inside spawn protection). <b>Shift+Z</b>: the Unibeam -- charge 1 s, then a cone (Mk 2), an 8 s beam (Mk 3) or a held beam
 *       that fills the heat vent (Mk 6 and up).</li>
 *   <li><b>V</b> (HOLD): use the equipped weapon. <b>Shift+V</b> (HOLD): held {@link ArmourySpec#WHEEL_HOLD_TICKS} opens the weapon
 *       wheel; a shorter tap is the weapon's alt action (Magnetism pull, the Pressure Burst barrage, the Blade Whirl).</li>
 * </ul>
 * The R, Shift+Z, V and Shift+V keys check and pay their own cooldowns / energy ({@link #selfManaged}); the rest go through the router.
 * Running state is this class's own UUID map (numbers and ids only), cleared by {@code ServerStateReset} and on logout.
 */
public final class IronManArmoury {
	// synced flags ({@code TonyStarkState.abilityReadyAt}, {@code <suit>/<key>})
	public static final String PICK_KEY = "ua_pick";
	public static final String VENT_KEY = "ua_vent";
	public static final String VENT_LOCK_KEY = "ua_vent_lock";
	public static final String CHARGE_KEY = "ua_charge";
	public static final String UNIBEAM_KEY = "ua_unibeam";
	public static final String UNIBEAM_FIRE_KEY = "ua_unibeam_fire";
	public static final String SHIELD_KEY = "ua_shield";
	public static final String SHIELD_UP_KEY = "ua_shield_up";
	public static final String SHIELD_BROKEN_KEY = "ua_shield_broken";
	public static final String LASERS_KEY = "ua_lasers";
	public static final String TAP_KEY = "ua_power_tap";
	/** The tick the shoulder miniguns started spinning (absent = idle): the client spins the barrels off it. */
	public static final String MINIGUN_KEY = "ua_minigun";
	/** The S2C wheel payload prefix ({@code "armoury:<suit>"}). */
	public static final String OPEN_WHEEL = "armoury";

	/**
	 * v0.17.7 (user: "Make the mark 9s repulsor and energy stuff the same pink red as his repulsors"): the Mk IX's energy colour -- its
	 * Repulsor Blast bolt's pink-red (beam kind 36). Its Charged Repulsor, Unibeam, Wrist Lasers, shield, charge sparks and HUD accents
	 * use it; its fire moves (Heat, White-Hot, the Nova) stay fire-coloured.
	 */
	public static final int MK9_PINK = 0xFF5A6A;
	/** Mk IX-only beam kinds (drawn pink-red by the client): the Charged Repulsor bolt, the held Unibeam, the held Wrist Lasers. */
	public static final int BEAM_MK9_CHARGED = 38, BEAM_MK9_UNIBEAM = 39, BEAM_MK9_LASER = 40;
	private static final DustParticleOptions PINK = new DustParticleOptions(new org.joml.Vector3f(1f, 0.35f, 0.42f), 1.2f);
	private static final DustParticleOptions PINK_HOT = new DustParticleOptions(new org.joml.Vector3f(1f, 0.75f, 0.8f), 1.0f);

	/** Is this the Mk IX (whose energy effects are pink-red)? */
	public static boolean pink(String suitId) {
		return EraTwoMk9Moves.SUIT.equals(suitId);
	}

	/** The Mk IX's energy shield: its pink-red with a pale-pink lattice. */
	public static final ForceBubble.Style SHIELD_STYLE_MK9 = new ForceBubble.Style(MK9_PINK, 0xFFD0D8, 0xFFB050,
			new DustParticleOptions(new org.joml.Vector3f(1f, 0.35f, 0.42f), 1.3f),
			new DustParticleOptions(new org.joml.Vector3f(1f, 0.5f, 0.56f), 2.2f), ArmourySpec.SHIELD_RADIUS);

	/** The shield style for this suit (either side). */
	public static ForceBubble.Style shieldStyle(String suitId) {
		if (EraFour.is(suitId)) {
			return switch (suitId) {
				case EraFour.EXTREMIS -> SHIELD_STYLE_EXTREMIS;
				case EraFour.BLEEDING_EDGE -> SHIELD_STYLE_BLEEDING_EDGE;
				case EraFour.ENDO_SYM -> SHIELD_STYLE_ENDO_SYM;
				case EraFour.GODKILLER -> SHIELD_STYLE_GODKILLER;
				default -> SHIELD_STYLE;
			};
		}
		return pink(suitId) ? SHIELD_STYLE_MK9 : com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER.equals(suitId) ? SHIELD_STYLE_HULKBUSTER : SHIELD_STYLE;
	}

	/** The Iron Man energy shield: arc-reactor cyan with a white lattice. */
	public static final ForceBubble.Style SHIELD_STYLE = new ForceBubble.Style(0x5FD8FF, 0xE0FAFF, 0xFFD27A,
			new DustParticleOptions(new org.joml.Vector3f(0.4f, 0.85f, 1f), 1.3f),
			new DustParticleOptions(new org.joml.Vector3f(0.6f, 0.92f, 1f), 2.2f), ArmourySpec.SHIELD_RADIUS);

	/** The same round the Hulkbuster V2, 3.75 blocks tall: all of it inside. */
	public static final ForceBubble.Style SHIELD_STYLE_HULKBUSTER = new ForceBubble.Style(SHIELD_STYLE.rgb(), SHIELD_STYLE.hotRgb(), SHIELD_STYLE.accentRgb(),
			SHIELD_STYLE.dust(), SHIELD_STYLE.dustBig(), 2.7);

	/** v0.18.11 Era IV: energy an energy shield loses per point it stops. */
	static final float SHIELD_ENERGY_PER_DAMAGE = 0.8f;
	/** v0.18.11: the Extremis Repulsor Shield, a hot orange. */
	public static final ForceBubble.Style SHIELD_STYLE_EXTREMIS = new ForceBubble.Style(0x9A5A2A, 0xFFB050, 0xFFE0A0,
			new DustParticleOptions(new org.joml.Vector3f(1f, 0.55f, 0.16f), 1.3f),
			new DustParticleOptions(new org.joml.Vector3f(0.8f, 0.4f, 0.12f), 2.2f), ArmourySpec.SHIELD_RADIUS);

	public static final ForceBubble.Style SHIELD_STYLE_BLEEDING_EDGE = new ForceBubble.Style(0x9F1B13, 0x89CFFF, 0xDFF6FF,
			new DustParticleOptions(new org.joml.Vector3f(0.6f, 0.15f, 0.12f), 1.3f),
			new DustParticleOptions(new org.joml.Vector3f(0.45f, 0.85f, 1f), 2.2f), ArmourySpec.SHIELD_RADIUS);
	public static final ForceBubble.Style SHIELD_STYLE_ENDO_SYM = new ForceBubble.Style(0xB8C8D8, 0xF4FBFF, 0x9FE8FF,
			new DustParticleOptions(new org.joml.Vector3f(0.78f, 0.84f, 0.9f), 1.3f),
			new DustParticleOptions(new org.joml.Vector3f(0.9f, 0.96f, 1f), 2.2f), ArmourySpec.SHIELD_RADIUS);
	public static final ForceBubble.Style SHIELD_STYLE_GODKILLER = new ForceBubble.Style(0xFAD058, 0xFFF4E4, 0xEA2F34,
			new DustParticleOptions(new org.joml.Vector3f(1f, 0.78f, 0.2f), 1.3f),
			new DustParticleOptions(new org.joml.Vector3f(1f, 0.6f, 0.1f), 2.2f), ArmourySpec.SHIELD_RADIUS);

	private static final DustParticleOptions BLUE = new DustParticleOptions(new org.joml.Vector3f(0.6f, 0.9f, 1f), 1.2f);
	private static final DustParticleOptions RED = new DustParticleOptions(new org.joml.Vector3f(1f, 0.15f, 0.1f), 1.0f);

	/** Per-player runtime (numbers and entity ids only). */
	static final class S {
		String suit;
		// R
		boolean rDown;
		long rDownAt;
		boolean charging;
		long chargeStart;
		// Shift+R barrage
		int barrageLeft;
		long barrageNext;
		// Shift+Z unibeam: 0 off, 1 charging, 2 firing
		int ubPhase;
		long ubStart;
		long ubFireStart;
		// the vent (shared by the vented Unibeam and the Wrist Lasers)
		float vent;
		boolean ventLocked;
		// V / Shift+V
		String vWeapon;
		long wheelDownAt = -1L;
		boolean wheelOpened;
		boolean lasers;
		boolean blades; // v0.18.11: the Mk XII's and Mk XIV's (the Mk VII keeps its own module)
		long lasersStart;
		// the shoulder miniguns (Mk 7)
		boolean minigun;
		long minigunStart;
		boolean minigunLeft;
		// the energy shield
		boolean shieldUp;
		float shieldHp = -1f;
		long shieldHitAt;
		long shieldBrokenUntil;
		// power tap
		long tapStart;
		Vec3 tapPos;
		int tapMode; // 0 ambient, 1 redstone, 2 mob
		int tapTarget = -1;
		float tapGained;
	}

	private static final Map<UUID, S> STATE = new HashMap<>();
	private static boolean initialized;

	private IronManArmoury() {
	}

	// ================================================================== lifecycle

	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(IronManArmoury::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATE.remove(handler.getPlayer().getUUID()));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer p && shieldAbsorbs(p, source, amount)));
	}

	/** Registers every armoury suit's shared handlers ({@code IronManEraOne.bootstrap}). */
	static void init() {
		for (ArmourySpec.Spec spec : ArmourySpec.all()) {
			IronManEraOne.register(spec.repulsorId(), (p, suit, m, pressed) -> repulsorKey(p, spec, pressed));
			if (spec.hasBarrage()) {
				EraOneMk3Moves.tap(spec.barrageId(), (p, suit, m) -> barrage(p, spec));
			} else {
				EraOneMk3Moves.tap(spec.flashId(), (p, suit, m) -> repulsorFlash(p));
			}
			if (EraFourExtremis.SUIT.equals(spec.suit())) {
				IronManEraOne.register(spec.rocketId(), (p, suit, m, pressed) -> EraFourExtremis.zKey(p, suit, pressed)); // tap Arm Rocket, hold Smart Bombs
			} else if (EraFour.nano(spec.suit())) {
				continueNano(spec); // tap Arm Rocket, hold the suit's own
			} else {
				EraOneMk3Moves.tap(spec.rocketId(), (p, suit, m) -> armRocket(p, spec) != null);
			}
			IronManEraOne.register(spec.unibeamId(), (p, suit, m, pressed) -> unibeamKey(p, spec, pressed));
			IronManEraOne.register(spec.weaponId(), (p, suit, m, pressed) -> weaponKey(p, spec, pressed));
			IronManEraOne.register(spec.wheelId(), (p, suit, m, pressed) -> wheelKey(p, spec, pressed));
		}
	}

	/** v0.18.11 Era IV: Z of the Mk XVII to XX. */
	private static void continueNano(ArmourySpec.Spec spec) {
		java.util.function.Predicate<ServerPlayer> rocket = p -> armRocket(p, spec) != null;
		switch (spec.suit()) {
			case EraFour.BLEEDING_EDGE -> EraFourHold.key(spec.suit(), 4, spec.rocketId(), rocket, BleedingEdgeArsenal.RACK_ID, BleedingEdgeArsenal::rack);
			case EraFour.ENDO_SYM -> {
				// its own Z: EndoSymMoves
			}
			case EraFour.MODEL_PRIME -> EraFourHold.key(spec.suit(), 4, spec.rocketId(), rocket, ModelPrimeArsenal.GUN_ID, ModelPrimeArsenal::gun);
			case EraFour.GODKILLER -> EraFourHold.key(spec.suit(), 4, spec.rocketId(), rocket, GodkillerArsenal.REACTORS_ID, GodkillerArsenal::reactors);
			default -> EraOneMk3Moves.tap(spec.rocketId(), (p, suit, m) -> rocket.test(p));
		}
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		STATE.clear();
	}

	/** Does this move check and pay its own cooldown / energy (the router skips both and the handler always reports false)? */
	public static boolean selfManaged(String moveId) {
		if (EraFourHold.owns(moveId)) {
			return true;
		}
		for (ArmourySpec.Spec spec : ArmourySpec.all()) {
			if (moveId.equals(spec.repulsorId()) || moveId.equals(spec.unibeamId()) || moveId.equals(spec.weaponId())
					|| moveId.equals(spec.wheelId()) || EraFourExtremis.SUIT.equals(spec.suit()) && moveId.equals(spec.rocketId())) {
				return true;
			}
		}
		return false;
	}

	static S state(ServerPlayer p) {
		S s = STATE.computeIfAbsent(p.getUUID(), k -> new S());
		String worn = com.projecthero.mod.ironman.suit.SuitParts.suitId(p);
		if (worn != null && !worn.equals(s.suit) && ArmourySpec.isArmoury(worn)) {
			if (s.suit != null) {
				// a different armoury suit: nothing carries over but the oil reserve (Mk III's own state)
				STATE.put(p.getUUID(), s = new S());
			}
			s.suit = worn;
		}
		return s;
	}

	static S peek(ServerPlayer p) {
		return STATE.get(p.getUUID());
	}

	private static IronManSuit suit(ArmourySpec.Spec spec) {
		return IronManSuits.byId(spec.suit());
	}

	/** Wearing this spec's suit, whole and working. */
	static boolean working(ServerPlayer p, ArmourySpec.Spec spec) {
		return p.isAlive() && spec.suit().equals(com.projecthero.mod.ironman.suit.SuitParts.suitId(p)) && (com.projecthero.mod.ironman.suit.SuitParts.covers(spec.suit()) || IronManArmor.hasChestplate(p, spec.suit()))
				&& !IronManIntegrity.disabled(p, spec.suit()) && !IronManEnergy.brownedOut(p, spec.suit());
	}

	private static boolean ready(ServerPlayer p, ArmourySpec.Spec spec, String key) {
		if (TonyStark.abilityReady(p, spec.suit(), key)) {
			return true;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown",
				String.format(Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, spec.suit(), key) / 20.0f)), true);
		return false;
	}

	private static void cooldown(ServerPlayer p, ArmourySpec.Spec spec, String key, int ticks) {
		if (ticks > 0) {
			TonyStark.triggerCooldown(p, spec.suit(), key, ticks);
		}
	}

	private static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.armoury." + key, args), true);
	}

	static void syncKey(ServerPlayer p, String suit, String key, Long want) {
		String k = suit + "/" + key;
		TonyStarkState st = TonyStark.state(p);
		if (java.util.Objects.equals(st.abilityReadyAt.get(k), want)) {
			return;
		}
		TonyStarkState c = st.copy();
		if (want == null) {
			c.abilityReadyAt.remove(k);
		} else {
			c.abilityReadyAt.put(k, want);
		}
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
	}

	private static long flag(TonyStarkState state, String suit, String key) {
		return state == null || suit == null ? 0L : state.abilityReadyAt.getOrDefault(suit + "/" + key, 0L);
	}

	// ================================================================== synced reads (either side: HUD, wheel, renderers)

	/** The weapon V uses on this suit (default: the wheel's first). */
	public static String selectedWeapon(TonyStarkState state, String suitId) {
		ArmourySpec.Spec spec = ArmourySpec.of(suitId);
		if (spec == null) {
			return null;
		}
		long idx = flag(state, suitId, PICK_KEY);
		return idx >= 0 && idx < spec.weapons().size() ? spec.weapons().get((int) idx) : spec.weapons().get(0);
	}

	/** The heat vent, 0..100. */
	public static float ventSynced(TonyStarkState state, String suitId) {
		return flag(state, suitId, VENT_KEY);
	}

	public static boolean ventLockedSynced(TonyStarkState state, String suitId) {
		return flag(state, suitId, VENT_LOCK_KEY) != 0L;
	}

	/** The tick both palms started charging, or 0. */
	public static long chargeSynced(TonyStarkState state, String suitId) {
		return flag(state, suitId, CHARGE_KEY);
	}

	/** The tick the Unibeam started charging, or 0. */
	public static long unibeamChargeSynced(TonyStarkState state, String suitId) {
		return flag(state, suitId, UNIBEAM_KEY);
	}

	/** The tick the Unibeam started firing, or 0. */
	public static long unibeamFireSynced(TonyStarkState state, String suitId) {
		return flag(state, suitId, UNIBEAM_FIRE_KEY);
	}

	/** The shield's hit points (its max when never hit). */
	public static float shieldSynced(TonyStarkState state, String suitId) {
		ArmourySpec.Spec spec = ArmourySpec.of(suitId);
		if (spec == null || state == null) {
			return 0f;
		}
		Long v = state.abilityReadyAt.get(suitId + "/" + SHIELD_KEY);
		return v == null ? spec.shieldMax() : v;
	}

	public static boolean shieldUpSynced(TonyStarkState state, String suitId) {
		return flag(state, suitId, SHIELD_UP_KEY) != 0L;
	}

	/** The tick the broken shield comes back, or 0. */
	public static long shieldBrokenSynced(TonyStarkState state, String suitId) {
		return flag(state, suitId, SHIELD_BROKEN_KEY);
	}

	public static boolean lasersSynced(TonyStarkState state, String suitId) {
		return flag(state, suitId, LASERS_KEY) != 0L;
	}

	/** The tick the shoulder miniguns started spinning, or 0. */
	public static long minigunSynced(TonyStarkState state, String suitId) {
		return flag(state, suitId, MINIGUN_KEY);
	}

	public static long tapSynced(TonyStarkState state, String suitId) {
		return flag(state, suitId, TAP_KEY);
	}

	// ================================================================== R: Repulsor Blast (tap) / Charged Repulsor Blast (hold)

	private static boolean repulsorKey(ServerPlayer p, ArmourySpec.Spec spec, boolean pressed) {
		S s = state(p);
		long now = p.level().getGameTime();
		if (pressed) {
			s.rDown = true;
			s.rDownAt = now;
			s.charging = false;
			return false;
		}
		if (!s.rDown) {
			return false;
		}
		s.rDown = false;
		if (!working(p, spec)) {
			stopCharge(p, spec, s);
			return false;
		}
		if (s.charging) {
			float k = Math.min(1f, (now - s.chargeStart) / (float) ArmourySpec.CHARGE_FULL_TICKS);
			fireCharged(p, spec, s, ArmourySpec.CHARGE_MIN_SCALE + (1f - ArmourySpec.CHARGE_MIN_SCALE) * k);
			return false;
		}
		if (ready(p, spec, spec.repulsorId()) && IronManEraOne.canPayAmount(p, suit(spec), spec.repulsorEnergy())) {
			repulsorBlast(p, spec);
			cooldown(p, spec, spec.repulsorId(), spec.repulsorCooldown());
			IronManEraOne.payAmount(p, suit(spec), spec.repulsorEnergy());
		}
		return false;
	}

	/** One Repulsor Blast from the next palm: the spec's damage to the first thing on the aim, shoved. Public for the tests. */
	public static LivingEntity repulsorBlast(ServerPlayer p, ArmourySpec.Spec spec) {
		return bolt(p, spec, spec.repulsor(), RepulsorArm.pick(p), 0.0, 10);
	}

	/** v0.18.11: the same blast from somebody in a suit that was sent to them: none of a Tony Stark's own heat, combo or lock comes into it. */
	public static LivingEntity lentBlast(ServerPlayer p, ArmourySpec.Spec spec) {
		return bolt(p, spec, spec.repulsor(), RepulsorArm.pick(p), 0.0, 10, true);
	}

	private static LivingEntity bolt(ServerPlayer p, ArmourySpec.Spec spec, float damage, boolean left, double spreadDeg, int poseTicks) {
		return bolt(p, spec, damage, left, spreadDeg, poseTicks, false);
	}

	private static LivingEntity bolt(ServerPlayer p, ArmourySpec.Spec spec, float damage, boolean left, double spreadDeg, int poseTicks, boolean lent) {
		Vec3 from = RepulsorArm.palm(p, left);
		Vec3 dir = lent ? lentAim(p, from) : IronManTargeting.aim(p, from, p.getLookAngle(), ArmourySpec.REPULSOR_RANGE).normalize();
		if (spreadDeg > 0) {
			double r = Math.toRadians(spreadDeg);
			dir = dir.add((p.getRandom().nextDouble() - 0.5) * r, (p.getRandom().nextDouble() - 0.5) * r, (p.getRandom().nextDouble() - 0.5) * r)
					.normalize();
		}
		boolean inferno = EraTwoMk9Moves.SUIT.equals(spec.suit());
		int kind = inferno ? EraTwoMk9Moves.BEAM_BLAST : EraOneMk34Access.BEAM_REPULSOR;
		float dmg = inferno && !lent ? damage * EraTwoMk9Moves.fireMultiplier(p) : damage;
		List<LivingEntity> hits = EraOneMk34Access.beam(com.projecthero.mod.ironman.PartDamage.shot(p), from, dir, ArmourySpec.REPULSOR_RANGE, 0.6, false, kind, dmg, ArmourySpec.REPULSOR_KNOCK);
		LivingEntity e = hits.isEmpty() ? null : hits.get(0);
		if (inferno) {
			// the Mk IX's palms burn: the hit catches fire and the Heat bar climbs
			if (e != null && HeroTargets.canHarm(p, e)) {
				e.setRemainingFireTicks(Math.max(e.getRemainingFireTicks(), 80));
			}
			if (!lent) {
				EraTwoMk9Moves.addHeat(p, 4f);
			}
		}
		if (e != null && !lent) {
			com.projecthero.mod.ironman.IronManCombo.onRepulsorHit(p, e);
		}
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.FLASH, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		IronManAbilityFx.play(p, RepulsorArm.pose(left), poseTicks);
		IronManSounds.move(p, IronManSounds.REPULSOR_BLAST, 0.9f, 1.0f + p.getRandom().nextFloat() * 0.1f);
		return e;
	}

	/** From the palm to what the crosshair is on. */
	private static Vec3 lentAim(ServerPlayer p, Vec3 from) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), end = eye.add(look.scale(ArmourySpec.REPULSOR_RANGE));
		net.minecraft.world.phys.HitResult wall = p.level().clip(new net.minecraft.world.level.ClipContext(eye, end, net.minecraft.world.level.ClipContext.Block.COLLIDER,
				net.minecraft.world.level.ClipContext.Fluid.NONE, p));
		end = wall.getLocation();
		net.minecraft.world.phys.EntityHitResult hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p.level(), p, eye, end,
				new net.minecraft.world.phys.AABB(eye, end).inflate(1), x -> x.isPickable() && HeroTargets.canHarm(p, x), 0.3f);
		Vec3 to = (hit == null ? end : hit.getLocation()).subtract(from);
		return to.dot(look) < 0.5 ? look : to.normalize();
	}

	private static void tickRepulsor(ServerPlayer p, ArmourySpec.Spec spec, S s, long now) {
		if (s.rDown && !s.charging && now - s.rDownAt >= ArmourySpec.CHARGE_THRESHOLD_TICKS
				&& TonyStark.abilityReady(p, spec.suit(), spec.chargedId())
				&& IronManEnergy.energy(p, spec.suit()) >= spec.chargedEnergy()
				&& (!com.projecthero.mod.ironman.suit.SuitParts.covers(spec.suit()) || com.projecthero.mod.ironman.suit.SuitParts.has(p, spec.suit(), com.projecthero.mod.ironman.suit.SuitParts.Need.HANDS))) {
			s.charging = true;
			s.chargeStart = now;
			syncKey(p, spec.suit(), CHARGE_KEY, now);
			EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 1.0f, 0.9f);
		}
		if (!s.charging) {
			return;
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK6_CHARGING);
		long age = now - s.chargeStart;
		if (age % 2 == 0) {
			ServerLevel level = EraOneMk34Access.level(p);
			for (boolean left : new boolean[] { false, true }) {
				Vec3 palm = RepulsorArm.palm(p, left);
				if (pink(spec.suit())) {
					level.sendParticles(age >= ArmourySpec.CHARGE_FULL_TICKS ? PINK_HOT : PINK, palm.x, palm.y, palm.z, 2, 0.08, 0.08, 0.08, 0.0);
				} else {
					level.sendParticles(age >= ArmourySpec.CHARGE_FULL_TICKS ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK,
							palm.x, palm.y, palm.z, 2, 0.08, 0.08, 0.08, 0.01);
				}
			}
		}
		if (age == ArmourySpec.CHARGE_FULL_TICKS) {
			IronManSounds.play(p, SoundEvents.BEACON_POWER_SELECT, 0.7f, 1.8f);
		}
		if (age >= ArmourySpec.CHARGE_MAX_HOLD_TICKS) {
			s.rDown = false;
			fireCharged(p, spec, s, 1f);
		}
	}

	private static void stopCharge(ServerPlayer p, ArmourySpec.Spec spec, S s) {
		s.charging = false;
		syncKey(p, spec.suit(), CHARGE_KEY, null);
	}

	/**
	 * The Charged Repulsor Blast: both palms at once, {@code chargedPerArm x scale} each (each bolt pierces the first
	 * {@link ArmourySpec#CHARGED_PIERCE}), great knockback. Public for the tests.
	 */
	public static void fireCharged(ServerPlayer p, ArmourySpec.Spec spec, S s, float scale) {
		if (s != null) {
			stopCharge(p, spec, s);
		}
		float dmg = spec.chargedPerArm() * scale;
		if (EraTwoMk9Moves.SUIT.equals(spec.suit())) {
			dmg *= EraTwoMk9Moves.fireMultiplier(p);
			EraTwoMk9Moves.addHeat(p, 8f);
		}
		ServerLevel level = EraOneMk34Access.level(p);
		for (boolean left : new boolean[] { false, true }) {
			Vec3 from = RepulsorArm.palm(p, left);
			Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), ArmourySpec.CHARGED_RANGE).normalize();
			double len = EraOneMk34Access.wallDistance(p, from, dir, ArmourySpec.CHARGED_RANGE);
			Vec3 end = from.add(dir.scale(len));
			List<LivingEntity> hits = EraOneMk34Access.along(p, from, end, 0.8);
			if (hits.size() > ArmourySpec.CHARGED_PIERCE) {
				hits = hits.subList(0, ArmourySpec.CHARGED_PIERCE);
				end = EraOneMk34Access.centre(hits.get(hits.size() - 1));
			}
			EraOneMk34Access.broadcastBeam(p, from, end, pink(spec.suit()) ? BEAM_MK9_CHARGED : EraOneMk34Access.BEAM_CHARGED);
			EraOneMk3Moves.igniteOil(level, p, from, end, hits.isEmpty() ? null : hits.get(0)); // v0.17.7 (user): oil catches
			for (LivingEntity e : hits) {
				if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, dmg)) {
					double k = scale >= 0.999f ? ArmourySpec.CHARGED_KNOCK : ArmourySpec.CHARGED_KNOCK * scale;
					EraOneMk34Access.shove(e, p.position(), k, ArmourySpec.CHARGED_LIFT);
				}
			}
			level.sendParticles(ParticleTypes.FLASH, from.x, from.y, from.z, 1, 0, 0, 0, 0);
			level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 1, 0, 0, 0, 0);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_CHARGED_BLAST, 12);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.2f, 0.65f);
		EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.6f);
		cooldown(p, spec, spec.chargedId(), spec.chargedCooldown());
		IronManEraOne.payAmount(p, suit(spec), spec.chargedEnergy());
	}

	// ================================================================== Shift+R: Barrage / (Mk 2) Repulsor Flash

	/** 10 shots, fired by themselves (the key is not held), alternating palms. */
	static boolean barrage(ServerPlayer p, ArmourySpec.Spec spec) {
		S s = state(p);
		if (s.barrageLeft > 0) {
			return false;
		}
		s.barrageLeft = ArmourySpec.BARRAGE_SHOTS;
		s.barrageNext = p.level().getGameTime();
		tickBarrage(p, spec, s, s.barrageNext);
		return true;
	}

	private static void tickBarrage(ServerPlayer p, ArmourySpec.Spec spec, S s, long now) {
		if (s.barrageLeft <= 0 || now < s.barrageNext) {
			return;
		}
		s.barrageLeft--;
		s.barrageNext = now + ArmourySpec.BARRAGE_EVERY_TICKS;
		bolt(p, spec, spec.barrageShot(), RepulsorArm.pick(p), ArmourySpec.BARRAGE_SPREAD_DEG, 4);
	}

	/** Gametests: shots still to come. */
	public static int barrageLeft(ServerPlayer p) {
		S s = peek(p);
		return s == null ? 0 : s.barrageLeft;
	}

	/** Mk 2 Shift+R: both palms flash -- a short cone, a little damage, Blindness and Slowness, a shove. */
	static boolean repulsorFlash(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		ServerLevel level = EraOneMk34Access.level(p);
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, ArmourySpec.FLASH_RANGE, ArmourySpec.FLASH_HALF_DEG)) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, ArmourySpec.FLASH_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), 0.7, 0.2);
			}
			e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ArmourySpec.FLASH_BLIND_TICKS, 0), p);
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ArmourySpec.FLASH_BLIND_TICKS, 2), p);
			if (e instanceof Mob m && m.getTarget() == p) {
				m.setTarget(null);
			}
		}
		for (boolean left : new boolean[] { false, true }) {
			Vec3 palm = RepulsorArm.palm(p, left);
			level.sendParticles(ParticleTypes.FLASH, palm.x, palm.y, palm.z, 1, 0, 0, 0, 0);
		}
		for (double d = 1.0; d <= ArmourySpec.FLASH_RANGE; d += 1.5) {
			EraOneMk34Access.ring(level, eye.add(look.scale(d)), 0.2 + d * 0.3, ParticleTypes.END_ROD, 8);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_CHARGED_BLAST, 8);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.0f, 1.5f);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 2.0f);
		return true;
	}

	// ================================================================== Z: Arm Rocket

	/** The forearm rocket: the spec's damage to what it strikes, half that round the blast; breaks blocks under the terrain rules. */
	public static IronManMissileEntity armRocket(ServerPlayer p, ArmourySpec.Spec spec) {
		boolean left = RepulsorArm.pick(p);
		Vec3 from = RepulsorArm.palm(p, left);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), 64.0).normalize();
		float arm = com.projecthero.mod.ironman.PartDamage.factor(p, left ? com.projecthero.mod.ironman.PartDamage.LARM : com.projecthero.mod.ironman.PartDamage.RARM); // v0.18.12 (user)
		IronManMissileEntity rocket = new IronManMissileEntity(p.level(), p, dir.scale(ArmourySpec.ROCKET_SPEED))
				.withDamage(spec.rocket() * arm, spec.rocket() * arm * ArmourySpec.ROCKET_SPLASH_SHARE).withBlastRadius(ArmourySpec.ROCKET_RADIUS)
				.withExactBlast();
		rocket.setPos(from.x, from.y, from.z);
		rocket.setDeltaMovement(dir.scale(ArmourySpec.ROCKET_SPEED));
		p.level().addFreshEntity(rocket);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 back = from.subtract(dir.scale(0.6));
		level.sendParticles(ParticleTypes.LARGE_SMOKE, back.x, back.y, back.z, 8, 0.12, 0.12, 0.12, 0.04);
		level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 10, 0.06, 0.06, 0.06, 0.06);
		IronManAbilityFx.play(p, IronManAbilityFx.MK1_ARM_ROCKET, IronManAbilityFx.MK1_ROCKET_TICKS);
		IronManSounds.move(p, IronManSounds.ROCKET_LAUNCH, 1.1f, 1.0f);
		IronManSounds.play(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0f, 0.8f);
		return rocket;
	}

	// ================================================================== Shift+Z: Unibeam

	private static boolean unibeamKey(ServerPlayer p, ArmourySpec.Spec spec, boolean pressed) {
		S s = state(p);
		if (!pressed) {
			if (spec.unibeam() == ArmourySpec.UnibeamKind.VENTED) {
				if (s.ubPhase == 1) {
					stopUnibeam(p, spec, s); // let go while charging: nothing fired, no cooldown
				} else if (s.ubPhase == 2) {
					stopUnibeam(p, spec, s);
					cooldown(p, spec, spec.unibeamId(), spec.unibeamCooldown());
					IronManSounds.play(p, IronManSounds.UNIBEAM_END, 0.9f, 1.1f);
				}
			}
			return false;
		}
		if (s.ubPhase != 0 || !working(p, spec)) {
			return false;
		}
		if (spec.unibeam() == ArmourySpec.UnibeamKind.VENTED && s.ventLocked) {
			say(p, "vent_locked", Math.round(s.vent));
			IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.6f, 1.3f);
			return false;
		}
		if (!ready(p, spec, spec.unibeamId()) || !IronManEraOne.canPayAmount(p, suit(spec), spec.unibeamEnergy())) {
			return false;
		}
		startUnibeam(p, spec, s);
		return false;
	}

	/** Gametests: start the Unibeam's 1 s charge as if Shift+Z was pressed (no checks). */
	public static void startUnibeam(ServerPlayer p, ArmourySpec.Spec spec, S s) {
		s.ubPhase = 1;
		s.ubStart = p.level().getGameTime();
		syncKey(p, spec.suit(), UNIBEAM_KEY, s.ubStart);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_UNIBEAM, 6);
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 1.0f, 1.0f);
	}

	private static void stopUnibeam(ServerPlayer p, ArmourySpec.Spec spec, S s) {
		s.ubPhase = 0;
		syncKey(p, spec.suit(), UNIBEAM_KEY, null);
		syncKey(p, spec.suit(), UNIBEAM_FIRE_KEY, null);
	}

	private static void tickUnibeam(ServerPlayer p, ArmourySpec.Spec spec, S s, long now) {
		if (s.ubPhase == 0) {
			return;
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK6_UNIBEAM);
		Vec3 chest = EraOneMk34Access.chest(p).add(p.getLookAngle().scale(0.35));
		ServerLevel level = EraOneMk34Access.level(p);
		if (s.ubPhase == 1) {
			long age = now - s.ubStart;
			if (age % 2 == 0) {
				boolean pk = pink(spec.suit());
				level.sendParticles(pk ? PINK_HOT : ParticleTypes.END_ROD, chest.x, chest.y, chest.z, 3, 0.15, 0.15, 0.15, pk ? 0.0 : 0.02);
				EraOneMk34Access.ring(level, chest, 0.6 - age * 0.02, pk ? PINK : BLUE, 8);
			}
			if (age < ArmourySpec.UNIBEAM_CHARGE_TICKS) {
				return;
			}
			IronManEraOne.payAmount(p, suit(spec), spec.unibeamEnergy());
			if (spec.unibeam() == ArmourySpec.UnibeamKind.CONE) {
				coneBlast(p, spec);
				stopUnibeam(p, spec, s);
				cooldown(p, spec, spec.unibeamId(), spec.unibeamCooldown());
				return;
			}
			s.ubPhase = 2;
			s.ubFireStart = now;
			syncKey(p, spec.suit(), UNIBEAM_FIRE_KEY, now);
			level.sendParticles(ParticleTypes.FLASH, chest.x, chest.y, chest.z, 1, 0, 0, 0, 0);
			EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 1.0f, 1.4f);
		}
		long age = now - s.ubFireStart;
		if (spec.unibeam() == ArmourySpec.UnibeamKind.TIMED) {
			if (age >= spec.unibeamTicks()) {
				stopUnibeam(p, spec, s);
				cooldown(p, spec, spec.unibeamId(), spec.unibeamCooldown());
				IronManSounds.play(p, IronManSounds.UNIBEAM_END, 0.9f, 1.0f);
				return;
			}
		} else {
			if (age > 0 && !IronManEraOne.drainTick(p, suit(spec), spec.unibeamId())) {
				stopUnibeam(p, spec, s);
				cooldown(p, spec, spec.unibeamId(), spec.unibeamCooldown());
				return;
			}
			setVent(p, spec, s, s.vent + ArmourySpec.VENT_FILL_PER_SECOND / 20f);
			if (s.vent >= ArmourySpec.VENT_MAX - 1.0e-3f) {
				overheat(p, spec, s);
				return;
			}
		}
		Vec3 dir = IronManTargeting.aim(p, chest, p.getLookAngle(), ArmourySpec.UNIBEAM_RANGE).normalize();
		com.projecthero.mod.beamclash.BeamClash.report(p, chest, dir, ArmourySpec.UNIBEAM_RANGE, ArmourySpec.UNIBEAM_CLASH_POWER, pink(spec.suit()) ? MK9_PINK : 0xBFEFFF);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return;
		}
		if (age % ArmourySpec.UNIBEAM_DAMAGE_EVERY_TICKS == 0) {
			EraOneMk34Access.beam(com.projecthero.mod.ironman.PartDamage.chest(p), chest, dir, ArmourySpec.UNIBEAM_RANGE, ArmourySpec.UNIBEAM_WIDTH, true, pink(spec.suit()) ? BEAM_MK9_UNIBEAM : EraOneMk34Access.BEAM_MK3_UNIBEAM,
					spec.unibeamDamage(), 0.25);
			IronManSounds.play(p, IronManSounds.BEAM_CRACKLE, 0.8f, 1.1f);
		} else if (age % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, chest, chest.add(dir.scale(EraOneMk34Access.wallDistance(p, chest, dir, ArmourySpec.UNIBEAM_RANGE))),
					pink(spec.suit()) ? BEAM_MK9_UNIBEAM : EraOneMk34Access.BEAM_MK3_UNIBEAM);
		}
		if (age % 10 == 0) {
			IronManSounds.play(p, SoundEvents.BEACON_AMBIENT, 0.7f, 1.8f);
		}
	}

	/** Mk 2: the Unibeam as one cone blast -- the spec's damage to everything in it, thrown back. Public for the tests. */
	public static int coneBlast(ServerPlayer p, ArmourySpec.Spec spec) {
		Vec3 chest = EraOneMk34Access.chest(p);
		Vec3 look = p.getLookAngle().normalize();
		ServerLevel level = EraOneMk34Access.level(p);
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.cone(p, chest, look, ArmourySpec.CONE_RANGE, ArmourySpec.CONE_HALF_DEG)) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.chest(p), e, spec.unibeamDamage())) {
				EraOneMk34Access.shove(e, p.position(), ArmourySpec.CONE_KNOCK, 0.4);
				n++;
			}
		}
		Vec3 right = EraOneMk34Access.rightOf(p, look);
		Vec3 up = right.cross(look).normalize();
		double t = Math.tan(Math.toRadians(ArmourySpec.CONE_HALF_DEG * 0.8));
		EraOneMk34Access.broadcastBeam(p, chest, chest.add(look.scale(ArmourySpec.CONE_RANGE)), EraOneMk34Access.BEAM_UNIBEAM);
		for (int i = 0; i < 6; i++) {
			double a = Math.PI * 2 * i / 6;
			Vec3 d = look.add(right.scale(Math.cos(a) * t)).add(up.scale(Math.sin(a) * t)).normalize();
			double len = EraOneMk34Access.wallDistance(p, chest, d, ArmourySpec.CONE_RANGE);
			EraOneMk34Access.broadcastBeam(p, chest, chest.add(d.scale(len)), EraOneMk34Access.BEAM_UNIBEAM);
		}
		for (double d = 1.0; d <= ArmourySpec.CONE_RANGE; d += 1.5) {
			EraOneMk34Access.ring(level, chest.add(look.scale(d)), d * t, ParticleTypes.END_ROD, 10);
		}
		level.sendParticles(ParticleTypes.FLASH, chest.x, chest.y, chest.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_UNIBEAM, 14);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.2f, 0.5f);
		EraOneMk34Access.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.4f);
		return n;
	}

	// ================================================================== the heat vent

	static void setVent(ServerPlayer p, ArmourySpec.Spec spec, S s, float value) {
		s.vent = Math.max(0f, Math.min(ArmourySpec.VENT_MAX, value));
		long shown = (long) Math.ceil(s.vent - 1.0e-3f);
		syncKey(p, spec.suit(), VENT_KEY, shown <= 0 ? null : shown);
	}

	/** Full vent: everything on the bar stops and the bar is locked until it is all expelled (4 a second). */
	private static void overheat(ServerPlayer p, ArmourySpec.Spec spec, S s) {
		if (s.ubPhase != 0) {
			stopUnibeam(p, spec, s);
			cooldown(p, spec, spec.unibeamId(), spec.unibeamCooldown());
		}
		stopLasers(p, spec, s);
		stopMinigun(p, spec, s);
		s.ventLocked = true;
		syncKey(p, spec.suit(), VENT_LOCK_KEY, Long.MAX_VALUE);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = EraOneMk34Access.chest(p);
		level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 18, 0.25, 0.25, 0.25, 0.08);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 10, 0.2, 0.3, 0.2, 0.04);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 16, 0.3, 0.3, 0.3, 0.12);
		EraOneMk34Access.sound(p, SoundEvents.FIRE_EXTINGUISH, 1.0f, 0.7f);
		IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.7f, 1.2f);
		say(p, "vent_overheat", Math.round(ArmourySpec.VENT_MAX / ArmourySpec.VENT_COOL_PER_SECOND));
	}

	private static void tickVent(ServerPlayer p, ArmourySpec.Spec spec, S s, long now) {
		boolean filling = s.ubPhase == 2 && spec.unibeam() == ArmourySpec.UnibeamKind.VENTED || s.lasers || s.minigun;
		if (filling || s.vent <= 0f && !s.ventLocked) {
			return;
		}
		setVent(p, spec, s, s.vent - ArmourySpec.VENT_COOL_PER_SECOND / 20f);
		if (now % 6 == 0 && s.vent > 0f) {
			Vec3 c = EraOneMk34Access.chest(p);
			EraOneMk34Access.level(p).sendParticles(ParticleTypes.CLOUD, c.x, c.y + 0.2, c.z, 1, 0.2, 0.1, 0.2, 0.02);
		}
		if (s.ventLocked && s.vent <= 0f) {
			s.ventLocked = false;
			syncKey(p, spec.suit(), VENT_LOCK_KEY, null);
			IronManSounds.play(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.6f);
			say(p, "vent_clear");
		}
	}

	/** Gametests. */
	public static float vent(ServerPlayer p) {
		S s = peek(p);
		return s == null ? 0f : s.vent;
	}

	public static boolean ventLocked(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.ventLocked;
	}

	public static int unibeamPhase(ServerPlayer p) {
		S s = peek(p);
		return s == null ? 0 : s.ubPhase;
	}

	public static void setVentForTests(ServerPlayer p, float vent) {
		S s = state(p);
		ArmourySpec.Spec spec = ArmourySpec.of(s.suit);
		if (spec != null) {
			setVent(p, spec, s, vent);
		}
	}

	// ================================================================== Shift+V: the weapon wheel / alt actions

	private static boolean wheelKey(ServerPlayer p, ArmourySpec.Spec spec, boolean pressed) {
		S s = state(p);
		long now = p.level().getGameTime();
		if (pressed) {
			s.wheelDownAt = now;
			s.wheelOpened = false;
			return false;
		}
		if (s.wheelDownAt < 0L) {
			return false;
		}
		boolean opened = s.wheelOpened;
		s.wheelDownAt = -1L;
		s.wheelOpened = false;
		if (!opened && working(p, spec) && !(com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.SUIT.equals(spec.suit())
				&& com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates.callSpare(p))) { // v0.18.11: a destroyed part comes first
			altAction(p, spec, selectedWeapon(TonyStark.state(p), spec.suit()));
		}
		return false;
	}

	private static void tickWheel(ServerPlayer p, ArmourySpec.Spec spec, S s, long now) {
		if (s.wheelDownAt >= 0L && !s.wheelOpened && now - s.wheelDownAt >= ArmourySpec.WHEEL_HOLD_TICKS) {
			s.wheelOpened = true;
			s.wheelDownAt = -1L; // the wheel screen takes the release
			openWheel(p, spec);
		}
	}

	/** Open the weapon wheel screen with this suit's weapons (free, no cooldown). */
	public static void openWheel(ServerPlayer p, ArmourySpec.Spec spec) {
		try {
			ServerPlayNetworking.send(p, new com.projecthero.mod.network.IronManWeaponWheelPayload(OPEN_WHEEL + ":" + spec.suit()));
		} catch (RuntimeException ignored) {
			// a mock (gametest) player has no connection
		}
	}

	/** Is this wheel-open payload an armoury one? Returns the suit id, or null. */
	public static String wheelSuit(String payload) {
		return payload != null && payload.startsWith(OPEN_WHEEL + ":") ? payload.substring(OPEN_WHEEL.length() + 1) : null;
	}

	/** A wheel pick (C2S, or the tests): equip {@code weapon} on V. False if not one of the worn suit's weapons. */
	public static boolean selectWeapon(ServerPlayer p, String weapon) {
		String worn = com.projecthero.mod.ironman.suit.SuitParts.suitId(p);
		ArmourySpec.Spec spec = ArmourySpec.of(worn);
		if (spec == null || !spec.has(weapon)) {
			return false;
		}
		String was = selectedWeapon(TonyStark.state(p), worn);
		if (!weapon.equals(was)) {
			S s = state(p);
			unequip(p, spec, s, was);
			int i = spec.weapons().indexOf(weapon);
			syncKey(p, worn, PICK_KEY, i == 0 ? null : (long) i);
			IronManSounds.play(p, IronManSounds.WEAPON_SELECT, 0.7f, 1.0f + i * 0.05f);
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.armoury.weapon_pick",
					Component.translatable("hud.projecthero.ironman.comic." + weapon)).withStyle(ChatFormatting.GOLD), true);
		}
		return true;
	}

	/** Stop whatever the outgoing weapon left running (toggles and holds). */
	private static void unequip(ServerPlayer p, ArmourySpec.Spec spec, S s, String w) {
		ExtremisArsenal.unequip(p);
		if (w == null) {
			return;
		}
		switch (w) {
			case ArmourySpec.W_SEARCHLIGHT -> {
				EraOneMk2State.Rt r = EraOneMk2State.peek(p);
				if (r != null && r.light) {
					EraOneMk2State.lightOff(p, r, true);
				}
			}
			case ArmourySpec.W_LASERS -> stopLasers(p, spec, s);
			case ArmourySpec.W_SHIELD -> {
				if (EraFour.EXTREMIS.equals(spec.suit())) {
					dropShield(p, spec, s, true);
				}
			}
			case ArmourySpec.W_MINIGUNS -> stopMinigun(p, spec, s);
			case ArmourySpec.W_OIL -> EraOneMk3Moves.oilKey(p, false);
			case ArmourySpec.W_TRACTOR -> EraOneMk4Moves.tractorThrow(p, 0.0);
			case ArmourySpec.W_BLADES -> {
				if (!EraOneMk7Moves.SUIT.equals(spec.suit())) {
					bladesIn(p, s, true);
				} else if (EraOneMk7Moves.moduleOut(p)) {
					EraOneMk7Moves.moduleKey(p, suit(spec));
				}
			}
			default -> {
			}
		}
		s.vWeapon = null;
	}

	// ================================================================== V: use the weapon

	private static boolean weaponKey(ServerPlayer p, ArmourySpec.Spec spec, boolean pressed) {
		S s = state(p);
		if (pressed) {
			s.vWeapon = selectedWeapon(TonyStark.state(p), spec.suit());
			if (working(p, spec) || ArmourySpec.W_POWER_TAP.equals(s.vWeapon)) {
				use(p, spec, s, s.vWeapon, true);
			}
		} else if (s.vWeapon != null) {
			use(p, spec, s, s.vWeapon, false);
			s.vWeapon = null;
		}
		return false;
	}

	/** One edge of V on {@code w} (public for the tests: {@code pressed} true then false). */
	public static void use(ServerPlayer p, ArmourySpec.Spec spec, String w, boolean pressed) {
		use(p, spec, state(p), w, pressed);
	}

	private static void use(ServerPlayer p, ArmourySpec.Spec spec, S s, String w, boolean pressed) {
		if (ExtremisArsenal.owns(w)) { // v0.18.11: the Mk XVI's own
			ExtremisArsenal.key(p, w, pressed);
			return;
		}
		if (EraFourHold.heldWeapon(w)) { // the Mk XVII to XX: held or charged
			EraFourHold.weaponKey(p, w, pressed);
			return;
		}
		IronManSuit suit = suit(spec);
		switch (w) {
			case ArmourySpec.W_MAGNETISM -> {
				if (pressed && ready(p, spec, w) && IronManEraOne.canPayAmount(p, suit, ArmourySpec.MAGNET_PUSH_ENERGY)) {
					EraOneMk2Moves.reverseMagnetism(p, suit, IronManComicKit.byId(w));
					cooldown(p, spec, w, ArmourySpec.MAGNET_PUSH_COOLDOWN_TICKS);
					IronManEraOne.payAmount(p, suit, ArmourySpec.MAGNET_PUSH_ENERGY);
				}
			}
			case ArmourySpec.W_SEARCHLIGHT -> {
				if (pressed && IronManEraOne.canPayAmount(p, suit, 0f)) {
					EraOneMk2Moves.searchlight(p, suit, null);
				}
			}
			case ArmourySpec.W_IMAGE -> {
				if (pressed && ready(p, spec, w) && IronManEraOne.canPayAmount(p, suit, ArmourySpec.IMAGE_ENERGY)) {
					imageReproducer(p, suit);
					cooldown(p, spec, w, ArmourySpec.IMAGE_COOLDOWN_TICKS);
					IronManEraOne.payAmount(p, suit, ArmourySpec.IMAGE_ENERGY);
				}
			}
			case ArmourySpec.W_OIL -> EraOneMk3Moves.oilKey(p, pressed);
			case ArmourySpec.W_TRACTOR -> {
				if (pressed) {
					EraOneMk4Moves.tractorKey(p, suit, w);
				}
			}
			case ArmourySpec.W_POWER_TAP -> {
				if (pressed && s.tapStart == 0L && ready(p, spec, w)) {
					startTap(p, spec, s);
				}
			}
			case ArmourySpec.W_SHIELD -> {
				if (pressed || s.shieldUp && EraFour.EXTREMIS.equals(spec.suit())) { // the Mk XVI holds it: letting go throws part of it back
					shieldKey(p, spec, s);
				}
			}
			case ArmourySpec.W_LASERS -> {
				if (!pressed) {
					stopLasers(p, spec, s);
				} else if (s.ventLocked) {
					say(p, "vent_locked", Math.round(s.vent));
				} else if (IronManEraOne.canPayAmount(p, suit, 0f)) {
					s.lasers = true;
					s.lasersStart = p.level().getGameTime();
					syncKey(p, spec.suit(), LASERS_KEY, Long.MAX_VALUE);
					IronManSounds.play(p, IronManSounds.LASER_START, 0.8f, 1.3f);
				}
			}
			case ArmourySpec.W_MINIGUNS -> {
				if (!pressed) {
					stopMinigun(p, spec, s);
				} else if (s.ventLocked) {
					say(p, "vent_locked", Math.round(s.vent));
				} else if (IronManEraOne.canPayAmount(p, suit, 0f)) {
					s.minigun = true;
					s.minigunStart = p.level().getGameTime();
					syncKey(p, spec.suit(), MINIGUN_KEY, s.minigunStart);
					EraOneMk34Access.sound(p, IronManSounds.MINIGUN_SPIN, 0.9f, 1.0f);
				}
			}
			case ArmourySpec.W_ROCKETS -> {
				if (pressed && ready(p, spec, w) && IronManEraOne.canPayAmount(p, suit, ArmourySpec.ROCKETLET_ENERGY)) {
					shoulderRockets(p, spec);
					cooldown(p, spec, w, ArmourySpec.ROCKETLET_COOLDOWN_TICKS);
					IronManEraOne.payAmount(p, suit, ArmourySpec.ROCKETLET_ENERGY);
				}
			}
			case ArmourySpec.W_PRESSOR -> {
				if (pressed && ready(p, spec, w) && IronManEraOne.canPayAmount(p, suit, ArmourySpec.PRESSOR_ENERGY)) {
					pressureBurst(p, spec);
					cooldown(p, spec, w, ArmourySpec.PRESSOR_COOLDOWN_TICKS);
					IronManEraOne.payAmount(p, suit, ArmourySpec.PRESSOR_ENERGY);
				}
			}
			case ArmourySpec.W_BLADES -> {
				if (pressed && !EraOneMk7Moves.SUIT.equals(spec.suit())) { // v0.18.11: the Mk XII and Mk XIV, without the Mk VII's module
					if (s.blades) {
						bladesIn(p, s, true);
					} else if (IronManEraOne.canPayAmount(p, suit, ArmourySpec.BLADES_DEPLOY_ENERGY)) {
						s.blades = true;
						com.projecthero.mod.ironman.ability.IronManCenturionBlades.deploy(p);
						IronManEraOne.payAmount(p, suit, ArmourySpec.BLADES_DEPLOY_ENERGY);
					}
				} else if (pressed) {
					boolean wasOut = EraOneMk7Moves.moduleOut(p);
					if (wasOut || IronManEraOne.canPayAmount(p, suit, ArmourySpec.BLADES_DEPLOY_ENERGY)) {
						EraOneMk7Moves.state(p).module = EraOneMk7Moves.MODULE_BLADES;
						if (EraOneMk7Moves.moduleKey(p, suit) && !wasOut) {
							IronManEraOne.payAmount(p, suit, ArmourySpec.BLADES_DEPLOY_ENERGY);
						}
					}
				}
			}
			default -> {
				EraThreeArsenal.Weapon own = EraThreeArsenal.of(w); // v0.18.11: the Sentry Age suits' own weapons
				if (own != null && pressed && ready(p, spec, w) && IronManEraOne.canPayAmount(p, suit, own.energy()) && own.fire().test(p)) {
					cooldown(p, spec, w, own.cooldown());
					IronManEraOne.payAmount(p, suit, own.energy());
				}
			}
		}
	}

	private static void bladesIn(ServerPlayer p, S s, boolean announce) {
		if (s.blades) {
			s.blades = false;
			com.projecthero.mod.ironman.ability.IronManCenturionBlades.retract(p, announce);
		}
	}

	/** v0.18.11: are the blades of a suit other than the Mk VII out ({@code IronManBlade} keeps them out while they are)? */
	public static boolean bladesOut(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.blades;
	}

	/** Shift + tap V: the equipped weapon's second use (Magnetism pull, the Pressure Burst barrage, the Blade Whirl); else a hint. */
	public static void altAction(ServerPlayer p, ArmourySpec.Spec spec, String w) {
		IronManSuit suit = suit(spec);
		switch (w) {
			case ArmourySpec.W_MAGNETISM -> {
				String key = w + "_pull";
				if (ready(p, spec, key) && IronManEraOne.canPayAmount(p, suit, ArmourySpec.MAGNET_PULL_ENERGY)) {
					EraOneMk2Moves.magneticPull(p, suit, IronManComicKit.byId(w));
					cooldown(p, spec, key, ArmourySpec.MAGNET_PULL_COOLDOWN_TICKS);
					IronManEraOne.payAmount(p, suit, ArmourySpec.MAGNET_PULL_ENERGY);
				}
			}
			case ArmourySpec.W_PRESSOR -> {
				String key = w + "_barrage";
				if (ready(p, spec, key) && IronManEraOne.canPayAmount(p, suit, ArmourySpec.PRESSOR_BARRAGE_ENERGY)) {
					EraOneMk7Moves.pulseBarrage(p);
					cooldown(p, spec, key, ArmourySpec.PRESSOR_BARRAGE_COOLDOWN_TICKS);
					IronManEraOne.payAmount(p, suit, ArmourySpec.PRESSOR_BARRAGE_ENERGY);
				}
			}
			case ArmourySpec.W_BLADES -> {
				if (ready(p, spec, EraOneMk7Moves.WHIRL_ID) && IronManEraOne.canPayAmount(p, suit, EraOneMk7Moves.WHIRL_ENERGY)) {
					com.projecthero.mod.ironman.ability.IronManCenturionBlades.whirl(p, EraOneMk7Moves.WHIRL_DAMAGE);
					cooldown(p, spec, EraOneMk7Moves.WHIRL_ID, EraOneMk7Moves.WHIRL_COOLDOWN_TICKS);
					IronManEraOne.payAmount(p, suit, EraOneMk7Moves.WHIRL_ENERGY);
				}
			}
			default -> say(p, "hold_for_wheel");
		}
	}

	// ---- Image Reproducer (Mk 2)

	/** Clones in the Mk 2 armour round you (a hologram decoy each): the hostiles after you go for them; they fizzle after a while. */
	static int imageReproducer(ServerPlayer p, IronManSuit suit) {
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk2State.Rt r = EraOneMk2State.rt(p, suit);
		EraOneMk2State.clearDecoys(p, r);
		Vec3 look = EraOneMk1Moves.flatLook(p);
		Vec3 side = new Vec3(-look.z, 0, look.x);
		int n = 0;
		for (int i = 0; i < ArmourySpec.IMAGE_COUNT; i++) {
			Vec3 off = i == 0 ? look.scale(2.0) : side.scale(i == 1 ? 2.0 : -2.0).add(look.scale(0.5));
			Vec3 at = p.position().add(off);
			IronManHoloDecoyEntity d = IronManHoloDecoyEntity.spawnWalking(level, p, at, ArmourySpec.IMAGE_TICKS, IronManHoloDecoyEntity.STYLE_MK2,
					Vec3.ZERO, 0.0);
			if (d != null) {
				r.decoys.add(d.getUUID());
				n++;
				level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1.0, at.z, 10, 0.25, 0.5, 0.25, 0.02);
			}
		}
		Vec3 chest = EraOneMk34Access.chest(p);
		level.sendParticles(ParticleTypes.FLASH, chest.x, chest.y, chest.z, 1, 0, 0, 0, 0);
		IronManAbilityFx.play(p, IronManAbilityFx.MK2_IMAGE_REPRODUCER, IronManAbilityFx.MK2_IMAGE_TICKS);
		EraOneMk34Access.soundAt(level, chest, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0f, 1.3f);
		return n;
	}

	// ---- Wrist Lasers (on the vent)

	private static void stopLasers(ServerPlayer p, ArmourySpec.Spec spec, S s) {
		if (s.lasers) {
			s.lasers = false;
			syncKey(p, spec.suit(), LASERS_KEY, null);
			IronManSounds.play(p, IronManSounds.LASER_END, 0.7f, 1.3f);
		}
	}

	private static void tickLasers(ServerPlayer p, ArmourySpec.Spec spec, S s, long now) {
		if (!s.lasers) {
			return;
		}
		if (now != s.lasersStart && !IronManEraOne.drainTick(p, suit(spec), ArmourySpec.W_LASERS)) {
			stopLasers(p, spec, s);
			return;
		}
		setVent(p, spec, s, s.vent + ArmourySpec.VENT_LASER_FILL_PER_SECOND / 20f);
		if (s.vent >= ArmourySpec.VENT_MAX - 1.0e-3f) {
			overheat(p, spec, s);
			return;
		}
		Vec3[] w = EraTwoMk6Moves.wrists(p);
		Vec3 from = w[0].add(w[1]).scale(0.5);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), ArmourySpec.LASER_RANGE).normalize();
		com.projecthero.mod.beamclash.BeamClash.report(p, from, dir, ArmourySpec.LASER_RANGE, ArmourySpec.LASER_CLASH_POWER, pink(spec.suit()) ? MK9_PINK : EraTwoMk6Moves.LASER_COLOUR);
		IronManAbilityFx.hold(p, IronManAbilityFx.MK6_WRIST_LASERS);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return;
		}
		long age = now - s.lasersStart;
		Vec3 end = from.add(dir.scale(EraOneMk34Access.wallDistance(p, from, dir, ArmourySpec.LASER_RANGE)));
		if (age % ArmourySpec.LASER_PULSE_TICKS == 0) {
			ServerLevel level = EraOneMk34Access.level(p);
			EraOneMk3Moves.igniteOil(level, p, from, end, null); // v0.17.7 (user): the lasers light oil too
			for (LivingEntity e : EraOneMk34Access.along(p, from, end, EraTwoMk6Moves.LASER_WIDTH)) {
				EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, spec.laserDamage());
				Vec3 c = EraOneMk34Access.centre(e);
				level.sendParticles(pink(spec.suit()) ? PINK : RED, c.x, c.y, c.z, 4, 0.15, 0.15, 0.15, 0.0);
			}
		}
		if (age % 2 == 0) {
			for (Vec3 wrist : w) {
				EraOneMk34Access.broadcastBeam(p, wrist, end, pink(spec.suit()) ? BEAM_MK9_LASER : EraTwoMk6Moves.BEAM_LASER);
			}
		}
		if (age % 10 == 0) {
			IronManSounds.play(p, IronManSounds.LASER, 0.5f, 1.4f);
		}
	}

	public static boolean lasering(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.lasers;
	}

	// ---- Shoulder Miniguns (Mk 7)

	private static void stopMinigun(ServerPlayer p, ArmourySpec.Spec spec, S s) {
		if (s.minigun) {
			s.minigun = false;
			syncKey(p, spec.suit(), MINIGUN_KEY, null);
			EraOneMk34Access.sound(p, IronManSounds.MINIGUN_STOP, 0.8f, 1.0f);
		}
	}

	/** Where a shoulder minigun's muzzle is (left or right shoulder, forward along the look). */
	public static Vec3 minigunMuzzle(ServerPlayer p, boolean left) {
		Vec3 look = p.getLookAngle();
		double sc = p.getScale();
		boolean big = com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER.equals(IronManArmor.wornSuitId(p)); // (its guns stand on the shoulder towers)
		double out = big ? 0.29 : 0.42;
		Vec3 side = EraOneMk34Access.rightOf(p, look).scale((left ? -out : out) * sc);
		return p.position().add(0, p.getBbHeight() * (big ? 0.97 : 0.84), 0).add(side).add(look.scale(0.55 * sc));
	}

	private static void tickMinigun(ServerPlayer p, ArmourySpec.Spec spec, S s, long now) {
		if (!s.minigun) {
			return;
		}
		long age = now - s.minigunStart;
		if (age > 0 && !IronManEraOne.drainTick(p, suit(spec), ArmourySpec.W_MINIGUNS)) {
			stopMinigun(p, spec, s);
			return;
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK6_MINI_ROCKETS);
		if (age < ArmourySpec.MINIGUN_SPINUP_TICKS) {
			return; // the barrels spin up first
		}
		setVent(p, spec, s, s.vent + ArmourySpec.VENT_MINIGUN_FILL_PER_SECOND / 20f);
		if (s.vent >= ArmourySpec.VENT_MAX - 1.0e-3f) {
			overheat(p, spec, s);
			return;
		}
		if ((age - ArmourySpec.MINIGUN_SPINUP_TICKS) % ArmourySpec.MINIGUN_EVERY_TICKS == 0) {
			s.minigunLeft = !s.minigunLeft;
			minigunRound(p, s.minigunLeft);
		}
		if (age % 8 == 0) {
			EraOneMk34Access.sound(p, IronManSounds.MINIGUN_FIRE, 0.8f, 0.95f + p.getRandom().nextFloat() * 0.1f);
		}
	}

	/** One round from a shoulder: a hitscan tracer with spread, {@link ArmourySpec#MINIGUN_DAMAGE} to the first thing on it. Public for the tests. */
	public static LivingEntity minigunRound(ServerPlayer p, boolean left) {
		ArmourySpec.Spec worn = ArmourySpec.of(com.projecthero.mod.ironman.suit.SuitParts.suitId(p));
		Vec3 from = minigunMuzzle(p, left);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), ArmourySpec.MINIGUN_RANGE).normalize();
		double r = Math.toRadians(ArmourySpec.MINIGUN_SPREAD_DEG);
		dir = dir.add((p.getRandom().nextDouble() - 0.5) * 2 * r, (p.getRandom().nextDouble() - 0.5) * 2 * r,
				(p.getRandom().nextDouble() - 0.5) * 2 * r).normalize();
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 end = from.add(dir.scale(EraOneMk34Access.wallDistance(p, from, dir, ArmourySpec.MINIGUN_RANGE)));
		List<LivingEntity> hits = EraOneMk34Access.along(p, from, end, 0.3);
		LivingEntity e = hits.isEmpty() ? null : hits.get(0);
		if (e != null) {
			end = EraOneMk34Access.centre(e);
			EraOneMk34Access.hit(p, e, worn == null ? ArmourySpec.MINIGUN_DAMAGE : worn.minigunDamage());
			level.sendParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 3, 0.1, 0.1, 0.1, 0.05);
		} else {
			level.sendParticles(ParticleTypes.SMOKE, end.x, end.y, end.z, 1, 0.05, 0.05, 0.05, 0.0);
		}
		// the tracer: a thin yellow streak, a flash at the muzzle
		double len = from.distanceTo(end);
		for (double d = 0.6; d < len; d += 1.4) {
			Vec3 q = from.add(dir.scale(d));
			level.sendParticles(TRACER, q.x, q.y, q.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.SMALL_FLAME, from.x, from.y, from.z, 1, 0.02, 0.02, 0.02, 0.01);
		return e;
	}

	private static final DustParticleOptions TRACER = new DustParticleOptions(new org.joml.Vector3f(1f, 0.85f, 0.35f), 0.6f);

	public static boolean minigunning(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.minigun;
	}

	// ---- Shoulder Rockets

	/** A homing volley from the shoulder pods; each rocket breaks blocks like the Arm Rocket (a smaller blast). Returns the rockets. */
	public static List<IronManMissileEntity> shoulderRockets(ServerPlayer p, ArmourySpec.Spec spec) {
		List<LivingEntity> targets = new ArrayList<>();
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle().normalize();
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, ArmourySpec.ROCKETLET_RANGE, ArmourySpec.ROCKETLET_CONE_DEG)) {
			if (!(e instanceof IronManHoloDecoyEntity) && com.projecthero.mod.ironman.IronManTargetFilter.picks(p, e)) {
				targets.add(e);
			}
		}
		Vec3 right = EraOneMk34Access.rightOf(p, look);
		List<IronManMissileEntity> out = new ArrayList<>();
		ServerLevel level = EraOneMk34Access.level(p);
		for (int i = 0; i < ArmourySpec.ROCKETLET_COUNT; i++) {
			Vec3 from = EraOneMk34Access.shoulder(p, i).add(look.scale(0.4));
			LivingEntity t = targets.isEmpty() ? null : targets.get(i % targets.size());
			Vec3 at = t == null ? look : EraOneMk34Access.centre(t).subtract(from).normalize();
			Vec3 dir = at.add(right.scale((i % 2 == 0 ? 0.08 : -0.08) * (1 + i / 2))).add(0, 0.08, 0).normalize();
			IronManMissileEntity m = EraOneMk34Access.missile(p, from, dir, ArmourySpec.ROCKETLET_SPEED, spec.rocketletDamage(),
					spec.rocketletDamage() * 0.5f, ArmourySpec.ROCKETLET_RADIUS).withExactBlast().ignoringIframes();
			m.setDeltaMovement(dir.scale(ArmourySpec.ROCKETLET_SPEED));
			if (t != null) {
				m.withTarget(t).withFilter();
			}
			EraOneMk34Access.spawn(p, m);
			out.add(m);
			level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 4, 0.05, 0.05, 0.05, 0.02);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_MINI_ROCKETS, IronManAbilityFx.MK6_ROCKETS_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.MISSILE_LAUNCH, 1.0f, 1.3f);
		IronManSounds.play(p, IronManSounds.MISSILE_POD, 0.6f, 1.4f);
		return out;
	}

	// ---- Pressure Burst

	/** A short cone shove: the spec's damage and a hard knock. Public for the tests. */
	public static int pressureBurst(ServerPlayer p, ArmourySpec.Spec spec) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		ServerLevel level = EraOneMk34Access.level(p);
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, ArmourySpec.PRESSOR_RANGE, ArmourySpec.PRESSOR_HALF_DEG)) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), e, spec.pressorDamage())) {
				EraOneMk34Access.shove(e, p.position(), ArmourySpec.PRESSOR_KNOCK, ArmourySpec.PRESSOR_LIFT);
				n++;
			}
		}
		for (double d = 1.0; d <= ArmourySpec.PRESSOR_RANGE; d += 1.5) {
			EraOneMk34Access.ring(level, eye.add(look.scale(d)).subtract(0, 0.3, 0), 0.3 + d * 0.35, ParticleTypes.CLOUD, 10);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK7_PRESSOR, IronManAbilityFx.MK7_PRESSOR_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.6f);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 0.9f, 0.7f);
		return n;
	}

	// ---- Power Tap

	/** Is a redstone source (redstone block, lit torch, lightning rod, a powered block) within {@link ArmourySpec#TAP_RADIUS}? */
	public static BlockPos powerNear(ServerPlayer p) {
		ServerLevel level = EraOneMk34Access.level(p);
		BlockPos base = p.blockPosition();
		int r = ArmourySpec.TAP_RADIUS;
		for (BlockPos bp : BlockPos.betweenClosed(base.offset(-r, -r, -r), base.offset(r, r + 1, r))) {
			BlockState st = level.getBlockState(bp);
			if (st.isAir()) {
				continue;
			}
			boolean torch = (st.is(Blocks.REDSTONE_TORCH) || st.is(Blocks.REDSTONE_WALL_TORCH)) && st.getValue(RedstoneTorchBlock.LIT);
			if (st.is(Blocks.REDSTONE_BLOCK) || torch || st.is(Blocks.LIGHTNING_ROD) || level.hasNeighborSignal(bp)) {
				return bp.immutable();
			}
		}
		return null;
	}

	/**
	 * Power Tap (my design): channel {@link ArmourySpec#TAP_TICKS} -- next to redstone power it pulls {@link ArmourySpec#TAP_REDSTONE_SHARE}
	 * of the reactor; else, with a mob on the aim within {@link ArmourySpec#TAP_MOB_RANGE}, it drains that mob (damage and
	 * {@link ArmourySpec#TAP_MOB_SHARE_PER_PULSE} a pulse, it is slowed); else {@link ArmourySpec#TAP_AMBIENT_SHARE} from the air.
	 * Works on a browned-out reactor (it is the recharge). Cooldown from the end.
	 */
	public static void startTap(ServerPlayer p, ArmourySpec.Spec spec, S s) {
		s.tapStart = p.level().getGameTime();
		s.tapPos = p.position();
		s.tapGained = 0f;
		s.tapTarget = -1;
		if (powerNear(p) != null) {
			s.tapMode = 1;
		} else {
			LivingEntity t = EraOneMk34Access.target(p, ArmourySpec.TAP_MOB_RANGE);
			if (t != null && !(t instanceof IronManHoloDecoyEntity) && HeroTargets.canHarm(p, t)) {
				s.tapMode = 2;
				s.tapTarget = t.getId();
			} else {
				s.tapMode = 0;
			}
		}
		syncKey(p, spec.suit(), TAP_KEY, s.tapStart);
		IronManAbilityFx.play(p, IronManAbilityFx.MK3_POWER_TAP, 8);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 0.8f, 0.6f);
		say(p, "tap_" + (s.tapMode == 1 ? "redstone" : s.tapMode == 2 ? "mob" : "air"));
	}

	private static void tickTap(ServerPlayer p, ArmourySpec.Spec spec, S s, long now) {
		if (s.tapStart == 0L) {
			return;
		}
		long age = now - s.tapStart;
		if (s.tapPos != null && p.position().distanceTo(s.tapPos) > 0.6) {
			endTap(p, spec, s, false);
			say(p, "tap_cancelled");
			return;
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK3_POWER_TAP);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 chest = EraOneMk34Access.chest(p);
		if (s.tapMode == 2) {
			net.minecraft.world.entity.Entity t = level.getEntity(s.tapTarget);
			if (!(t instanceof LivingEntity le) || !le.isAlive() || le.distanceTo(p) > ArmourySpec.TAP_MOB_RANGE + 2) {
				endTap(p, spec, s, true);
				return;
			}
			if (age % 2 == 0) {
				EraOneMk34Access.line(level, EraOneMk34Access.centre(le), chest, ParticleTypes.ELECTRIC_SPARK, 3.0);
			}
			if (age > 0 && age % ArmourySpec.TAP_PULSE_TICKS == 0) {
				EraOneMk34Access.hit(p, le, ArmourySpec.TAP_MOB_DAMAGE);
				le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2), p);
				float add = IronManEnergy.capacity(spec.suit()) * ArmourySpec.TAP_MOB_SHARE_PER_PULSE;
				IronManEnergy.addEnergy(p, spec.suit(), add);
				s.tapGained += ArmourySpec.TAP_MOB_SHARE_PER_PULSE;
			}
		} else if (age % 3 == 0) {
			BlockPos src = s.tapMode == 1 ? powerNear(p) : null;
			if (src != null) {
				EraOneMk34Access.line(level, Vec3.atCenterOf(src), chest, ParticleTypes.ELECTRIC_SPARK, 3.0);
			} else {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, chest.x, chest.y, chest.z, 4, 0.5, 0.6, 0.5, 0.08);
			}
		}
		if (age % 20 == 0) {
			IronManSounds.play(p, IronManSounds.SURGE_CRACKLE, 0.6f, 1.2f);
		}
		if (age >= ArmourySpec.TAP_TICKS) {
			endTap(p, spec, s, true);
		}
	}

	private static void endTap(ServerPlayer p, ArmourySpec.Spec spec, S s, boolean finished) {
		if (finished && s.tapMode != 2) {
			float share = s.tapMode == 1 && powerNear(p) != null ? ArmourySpec.TAP_REDSTONE_SHARE : ArmourySpec.TAP_AMBIENT_SHARE;
			IronManEnergy.addEnergy(p, spec.suit(), IronManEnergy.capacity(spec.suit()) * share);
			s.tapGained = share;
		}
		if (finished) {
			Vec3 chest = EraOneMk34Access.chest(p);
			EraOneMk34Access.level(p).sendParticles(ParticleTypes.FLASH, chest.x, chest.y, chest.z, 1, 0, 0, 0, 0);
			EraOneMk34Access.sound(p, IronManSounds.POWER_UP, 1.0f, 1.2f);
			say(p, "tap_done", Math.round(s.tapGained * 100f));
			cooldown(p, spec, ArmourySpec.W_POWER_TAP, ArmourySpec.TAP_COOLDOWN_TICKS);
		}
		s.tapStart = 0L;
		syncKey(p, spec.suit(), TAP_KEY, null);
	}

	public static boolean tapping(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.tapStart != 0L;
	}

	// ---- Energy Shield (a Nova-style bubble with its own durability)

	private static float shieldHp(ArmourySpec.Spec spec, S s) {
		if (s.shieldHp < 0f) {
			s.shieldHp = spec.shieldMax();
		}
		return s.shieldHp;
	}

	private static void setShieldHp(ServerPlayer p, ArmourySpec.Spec spec, S s, float hp) {
		s.shieldHp = Math.max(0f, Math.min(spec.shieldMax(), hp));
		long shown = (long) Math.ceil(s.shieldHp - 1.0e-3f);
		syncKey(p, spec.suit(), SHIELD_KEY, shown >= (long) spec.shieldMax() ? null : shown);
	}

	/** v0.18.11 Era IV: the {@link Nanites} part the shield is made of. */
	private static final String SHIELD_PART = "shield";

	/** The share of what the shield stops that its own nanites pay (0 = it is all energy). */
	private static float naniteShare(ArmourySpec.Spec spec) {
		EraFour.Def d = EraFour.def(spec.suit());
		return d == null ? 0f : d.shield().nanites;
	}

	/** v0.18.11 Era IV: the suit ran out of nanites under a raised shield. */
	static void collapseShield(ServerPlayer p) {
		S s = peek(p);
		ArmourySpec.Spec spec = s == null ? null : ArmourySpec.of(s.suit);
		if (spec != null) {
			dropShield(p, spec, s, true);
		}
	}

	/** v0.18.11: an EMP breaks a raised energy shield, as if it had run out. */
	static void breakShield(ServerPlayer p) {
		S s = peek(p);
		ArmourySpec.Spec spec = s == null || !s.shieldUp ? null : ArmourySpec.of(s.suit);
		if (spec != null) {
			setShieldHp(p, spec, s, 0f);
			dropShield(p, spec, s, true);
			s.shieldBrokenUntil = p.level().getGameTime() + ArmourySpec.SHIELD_BROKEN_TICKS;
			syncKey(p, spec.suit(), SHIELD_BROKEN_KEY, s.shieldBrokenUntil);
		}
	}

	/** V with the shield equipped: raise it (refused while broken) or drop it. */
	static void shieldKey(ServerPlayer p, ArmourySpec.Spec spec, S s) {
		long now = p.level().getGameTime();
		if (s.shieldUp) {
			dropShield(p, spec, s, true);
			return;
		}
		if (s.shieldBrokenUntil > now) {
			say(p, "shield_broken", String.format(Locale.ROOT, "%.1f", (s.shieldBrokenUntil - now) / 20f));
			return;
		}
		if (!IronManEraOne.canPayAmount(p, suit(spec), ArmourySpec.shieldRaiseEnergy(spec.suit()))) {
			return;
		}
		if (naniteShare(spec) > 0f) {
			if (!Nanites.can(p, spec.shieldMax() * naniteShare(spec), false)) {
				return;
			}
			Nanites.borrow(p, SHIELD_PART, spec.shieldMax() * naniteShare(spec));
			setShieldHp(p, spec, s, spec.shieldMax()); // new nanites, a whole shield
		}
		IronManEraOne.payAmount(p, suit(spec), ArmourySpec.shieldRaiseEnergy(spec.suit()));
		shieldHp(spec, s);
		s.shieldUp = true;
		syncKey(p, spec.suit(), SHIELD_UP_KEY, Long.MAX_VALUE);
		ForceBubble.raise(p, shieldStyle(spec.suit()));
		IronManSounds.play(p, IronManSounds.SHIELD_UP, 0.9f, 1.2f);
	}

	static void dropShield(ServerPlayer p, ArmourySpec.Spec spec, S s, boolean sound) {
		if (!s.shieldUp) {
			return;
		}
		s.shieldUp = false;
		if (EraFour.EXTREMIS.equals(spec.suit())) {
			ExtremisArsenal.shieldDown(p);
		}
		syncKey(p, spec.suit(), SHIELD_UP_KEY, null);
		Nanites.giveBack(p, SHIELD_PART);
		if (sound) {
			ForceBubble.drop(p, shieldStyle(spec.suit()));
		}
	}

	/** Damage hook: a raised shield takes every projectile / blow struck in person off its own durability. Public for the tests. */
	public static boolean shieldAbsorbs(ServerPlayer p, DamageSource source, float amount) {
		S s = peek(p);
		if (s == null || !s.shieldUp || !ForceBubble.blocks(source)) {
			return false;
		}
		ArmourySpec.Spec spec = ArmourySpec.of(s.suit);
		if (spec == null) {
			return false;
		}
		long now = p.level().getGameTime();
		s.shieldHitAt = now;
		if (EraThreeSentinel.SUIT.equals(spec.suit())) { // v0.18.11 (user): what its barrier stops costs power too
			float stopped = Math.min(amount, shieldHp(spec, s));
			IronManEnergy.setEnergy(p, spec.suit(), Math.max(0f, IronManEnergy.energy(p, spec.suit()) - stopped * EraThreeBarriers.SHIELD_ENERGY_PER_DAMAGE));
		}
		EraFour.Def nano = EraFour.def(spec.suit());
		if (nano != null) { // v0.18.11 Era IV: what it stops costs nanites, energy or both
			float stopped = Math.min(amount, shieldHp(spec, s));
			Nanites.loseFrom(p, SHIELD_PART, stopped * nano.shield().perPoint);
			if (EraFour.ENDO_SYM.equals(spec.suit())) {
				EraFourEndoSym.spilled(p, stopped * nano.shield().perPoint);
			} else if (EraFour.GODKILLER.equals(spec.suit())) {
				EraFourGodkiller.stopped(p, stopped);
			}
			IronManEnergy.setEnergy(p, spec.suit(), Math.max(0f, IronManEnergy.energy(p, spec.suit()) - stopped * (1f - nano.shield().nanites) * SHIELD_ENERGY_PER_DAMAGE));
			IronManIntegrity.markCombat(p);
		}
		if (EraFour.EXTREMIS.equals(spec.suit())) {
			ExtremisArsenal.shieldStopped(p, Math.min(amount, shieldHp(spec, s)));
		}
		setShieldHp(p, spec, s, shieldHp(spec, s) - amount);
		ForceBubble.absorb(p, source, shieldStyle(spec.suit()), e -> false);
		if (s.shieldHp <= 0f) {
			dropShield(p, spec, s, false);
			s.shieldBrokenUntil = now + ArmourySpec.SHIELD_BROKEN_TICKS;
			syncKey(p, spec.suit(), SHIELD_BROKEN_KEY, s.shieldBrokenUntil);
			Vec3 c = ForceBubble.center(p);
			EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 40, 1.0, 1.0, 1.0, 0.2);
			EraOneMk34Access.sound(p, SoundEvents.GLASS_BREAK, 1.0f, 0.8f);
			say(p, "shield_down", ArmourySpec.SHIELD_BROKEN_TICKS / 20);
		}
		return true;
	}

	private static void tickShield(ServerPlayer p, ArmourySpec.Spec spec, S s, long now) {
		if (s.shieldBrokenUntil != 0L && now >= s.shieldBrokenUntil) {
			s.shieldBrokenUntil = 0L;
			syncKey(p, spec.suit(), SHIELD_BROKEN_KEY, null);
			setShieldHp(p, spec, s, spec.shieldMax());
			IronManSounds.play(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.5f);
			say(p, "shield_ready");
		}
		if (naniteShare(spec) <= 0f && s.shieldBrokenUntil == 0L && s.shieldHp >= 0f && s.shieldHp < spec.shieldMax()
				&& now - s.shieldHitAt >= ArmourySpec.SHIELD_REGEN_DELAY_TICKS) {
			setShieldHp(p, spec, s, s.shieldHp + spec.shieldMax() * ArmourySpec.SHIELD_REGEN_SHARE_PER_SECOND / 20f);
		}
		if (!s.shieldUp) {
			return;
		}
		float extra = ArmourySpec.shieldEnergyPerSecond(spec.suit()) - ArmourySpec.SHIELD_ENERGY_PER_SECOND;
		if (!IronManEraOne.drainTick(p, suit(spec), ArmourySpec.W_SHIELD) || extra > 0f && !IronManEnergy.drainRunning(p, spec.suit(), extra / 20f)) {
			dropShield(p, spec, s, true);
			return;
		}
		ForceBubble.tick(p, shieldStyle(spec.suit()));
	}

	/** Gametests. */
	public static float shieldHp(ServerPlayer p) {
		S s = peek(p);
		ArmourySpec.Spec spec = s == null ? null : ArmourySpec.of(s.suit);
		return spec == null ? 0f : shieldHp(spec, s);
	}

	public static boolean shieldUp(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.shieldUp;
	}

	public static boolean shieldBroken(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.shieldBrokenUntil > p.level().getGameTime();
	}

	// ================================================================== tick

	private static void serverTick(MinecraftServer server) {
		if (STATE.isEmpty()) {
			return;
		}
		for (Iterator<Map.Entry<UUID, S>> it = STATE.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, S> en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null) {
				it.remove();
				continue;
			}
			tickPlayer(p, en.getValue());
		}
	}

	/** Gametests: forget everything running for this player and clear its synced flags. */
	public static void resetForTests(ServerPlayer p) {
		STATE.remove(p.getUUID());
		for (ArmourySpec.Spec spec : ArmourySpec.all()) {
			for (String k : new String[] { PICK_KEY, VENT_KEY, VENT_LOCK_KEY, CHARGE_KEY, UNIBEAM_KEY, UNIBEAM_FIRE_KEY, SHIELD_KEY, SHIELD_UP_KEY,
					SHIELD_BROKEN_KEY, LASERS_KEY, TAP_KEY, MINIGUN_KEY }) {
				syncKey(p, spec.suit(), k, null);
			}
			// and every cooldown of the shared kit (TonyStark.triggerCooldown(..., 0) is a no-op)
			for (String k : new String[] { spec.repulsorId(), spec.chargedId(), spec.barrageId(), spec.flashId(), spec.rocketId(), spec.unibeamId(),
					ArmourySpec.W_MAGNETISM + "_pull", ArmourySpec.W_PRESSOR + "_barrage" }) {
				syncKey(p, spec.suit(), k, null);
			}
			for (String w : ArmourySpec.ALL_WEAPONS) {
				syncKey(p, spec.suit(), w, null);
			}
		}
	}

	/**
	 * Gametests: game time does not move inside one test body, so this shifts every running timer {@code ticks} into the past (as if
	 * that much time went by); call it before each {@link #tickForTests}.
	 */
	public static void ageForTests(ServerPlayer p, int ticks) {
		S s = peek(p);
		if (s == null) {
			return;
		}
		s.rDownAt -= ticks;
		s.chargeStart -= ticks;
		s.barrageNext -= ticks;
		s.ubStart -= ticks;
		s.ubFireStart -= ticks;
		s.lasersStart -= ticks;
		s.minigunStart -= ticks;
		s.shieldHitAt -= ticks;
		if (s.wheelDownAt >= 0L) {
			s.wheelDownAt -= ticks;
		}
		if (s.tapStart != 0L) {
			s.tapStart -= ticks;
		}
		if (s.shieldBrokenUntil != 0L) {
			s.shieldBrokenUntil -= ticks;
		}
	}

	/** Gametests: did the last Shift + V hold open the wheel (true until the next Shift + V press)? */
	public static boolean wheelOpened(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.wheelOpened;
	}

	/** Gametests: is R charging both palms? */
	public static boolean charging(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.charging;
	}

	/** Gametests: is there running state for this player (cleared by {@code ServerStateReset})? */
	public static boolean hasState(ServerPlayer p) {
		return peek(p) != null;
	}

	/** Gametests: one server tick for this player. */
	public static void tickForTests(ServerPlayer p) {
		S s = peek(p);
		if (s != null) {
			tickPlayer(p, s);
		}
	}

	private static void tickPlayer(ServerPlayer p, S s) {
		ArmourySpec.Spec spec = ArmourySpec.of(s.suit);
		if (spec == null) {
			return;
		}
		long now = p.level().getGameTime();
		if (!working(p, spec)) {
			shutDown(p, spec, s);
			// the reserves still recover while the suit sits idle
			tickVent(p, spec, s, now);
			tickShieldRecovery(p, spec, s, now);
			return;
		}
		tickRepulsor(p, spec, s, now);
		tickBarrage(p, spec, s, now);
		tickUnibeam(p, spec, s, now);
		tickLasers(p, spec, s, now);
		tickMinigun(p, spec, s, now);
		tickVent(p, spec, s, now);
		tickWheel(p, spec, s, now);
		tickShield(p, spec, s, now);
		if (s.blades && (!IronManEraOne.drainTick(p, suit(spec), ArmourySpec.W_BLADES) || !com.projecthero.mod.ironman.IronManBlade.active(p))) {
			bladesIn(p, s, true);
		}
		tickTap(p, spec, s, now);
		if (spec.has(ArmourySpec.W_OIL) && !EraOneMk3Moves.SUIT.equals(spec.suit())) {
			// the Mk III ticks its own reserve; every other suit with the Oil Slick ticks the same one here
			EraOneMk3Moves.tickOilFor(p);
		}
		if (spec.has(ArmourySpec.W_TRACTOR) && !EraOneMk3Moves.SUIT.equals(spec.suit()) && !EraOneMk7Moves.SUIT.equals(spec.suit())
				&& !EraTwoMk8Moves.SUIT.equals(spec.suit())) {
			EraOneMk4Moves.tickTractorForSuit(p, spec.suit(), true);
		}
	}

	private static void tickShieldRecovery(ServerPlayer p, ArmourySpec.Spec spec, S s, long now) {
		if (s.shieldBrokenUntil != 0L && now >= s.shieldBrokenUntil) {
			s.shieldBrokenUntil = 0L;
			syncKey(p, spec.suit(), SHIELD_BROKEN_KEY, null);
			setShieldHp(p, spec, s, spec.shieldMax());
		}
	}

	private static void shutDown(ServerPlayer p, ArmourySpec.Spec spec, S s) {
		s.rDown = false;
		if (s.charging) {
			stopCharge(p, spec, s);
		}
		s.barrageLeft = 0;
		if (s.ubPhase != 0) {
			stopUnibeam(p, spec, s);
		}
		stopLasers(p, spec, s);
		stopMinigun(p, spec, s);
		dropShield(p, spec, s, false);
		bladesIn(p, s, false);
		if (s.tapStart != 0L && !p.isAlive()) {
			endTap(p, spec, s, false);
		}
		s.wheelDownAt = -1L;
		if (!spec.suit().equals(com.projecthero.mod.ironman.suit.SuitParts.suitId(p)) && s.tapStart != 0L) {
			endTap(p, spec, s, false);
		}
		if (!spec.suit().equals(com.projecthero.mod.ironman.suit.SuitParts.suitId(p)) || !p.isAlive()) {
			EraOneMk4Moves.tickTractorForSuit(p, spec.suit(), false);
		}
	}
}
