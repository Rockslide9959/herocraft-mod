package com.projecthero.mod.ironman.ability;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoHulkbusterMoves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves;
import com.projecthero.mod.ironman.ability.era1.BleedingEdgeArsenal;
import com.projecthero.mod.ironman.ability.era1.EndoSymArsenal;
import com.projecthero.mod.ironman.ability.era1.EndoSymMoves;
import com.projecthero.mod.ironman.ability.era1.ModelPrimeArsenal;
import com.projecthero.mod.ironman.ability.era1.GodkillerArsenal;
import com.projecthero.mod.ironman.ability.era1.ExtremisPlateArsenal;
import com.projecthero.mod.ironman.ability.era1.EraFourBleedingEdge;
import com.projecthero.mod.ironman.ability.era1.EraFourEndoSym;
import com.projecthero.mod.ironman.ability.era1.EraFourExtremis;
import com.projecthero.mod.ironman.ability.era1.EraFourGodkiller;
import com.projecthero.mod.ironman.ability.era1.EraFourModelPrime;
import com.projecthero.mod.ironman.ability.era1.EraThreeCommon;
import com.projecthero.mod.ironman.ability.era1.EraThreeHulkbuster;
import com.projecthero.mod.ironman.ability.era1.EraThreeLegion;
import com.projecthero.mod.ironman.ability.era1.EraThreeSentinel;
import com.projecthero.mod.ironman.ability.era1.EraThreeStarbound;
import com.projecthero.mod.ironman.ability.era1.EraThreeWraith;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * v0.16.1 COMIC-ACCURATE IRON MAN REWORK (explicit user design): the per-Mark key layout. Every suit's R / G / X / Z / V
 * key has a <b>tap</b> move and a <b>Shift</b> move ({@code tap / Shift}), each with its own cooldown (stored under
 * {@code <suit>/<move id>} in the synced {@code TonyStarkState.abilityReadyAt}). v0.16.1 had no suit energy; v0.16.7
 * (user) brought the reactor back for Era I and then Era II -- every Era I / Era II move has an {@link #energyCost} or
 * {@link #energyPerSecond} ({@code IronManEraOne.canPay / pay / drainTick}). Pure data -- shared by the server
 * ({@link IronManComicRouter} / {@link IronManComicMoves}), the HUD, the spec sheet, the guide and the gametests.
 *
 * <p>Damage figures are the move's headline number (per hit / per bolt / per missile / per pulse) and are what the move
 * code actually deals; the Hulkbuster's deal x1.5 against bosses and the Hulk (applied once, centrally, in
 * {@code IronManDamage}). v0.17.7 (user): the Mk IV Hydro's old x1.5 underwater is gone -- its moves deal the user's numbers.
 */
public final class IronManComicKit {
	public static final String SLOT_R = "comic_r";
	public static final String SLOT_G = "comic_g";
	public static final String SLOT_X = "comic_x";
	public static final String SLOT_Z = "comic_z";
	public static final String SLOT_V = "comic_v";
	/**
	 * v0.16.7 Era I: C is a kit key too (slot 6) -- its Shift edge is the emergency eject, not a move. v0.16.7 (user) Era
	 * II: also a kit key (a utility moved off the suit's V key); its Shift edge is the hold-to-fold into the portable form.
	 */
	public static final String SLOT_C = "comic_c";
	/** Kit slot ids in key order R, G, X, Z, V, C (ability slots 1-6; the Era I and Era II suits bind C). */
	public static final List<String> SLOTS = List.of(SLOT_R, SLOT_G, SLOT_X, SLOT_Z, SLOT_V, SLOT_C);

	/** TAP moves fire on the key press; HOLD moves also get the release (charge, hold-and-throw, held stream). */
	public enum Input { TAP, HOLD }

	/**
	 * One move. {@code cooldownTicks} starts when the move goes off ({@link IronManComicMoves} decides when that is for
	 * a HOLD move); {@code cooldownKey} is what the cooldown is stored under (normally the id -- the Mark 2 repulsor
	 * reuses the shared repulsor slot code and its own keys).
	 */
	public record Move(String id, Input input, int cooldownTicks, float damage, Item icon, String cooldownKey) {
		public String nameKey() {
			return "hud.projecthero.ironman.comic." + id;
		}

		public String descKey() {
			return "projecthero.guide.iron_man.comic." + id;
		}
	}

	public record Key(Move tap, Move shift) {
		public Move get(boolean shifted) {
			return shifted ? shift : tap;
		}
	}

	public record Kit(String suitId, List<Key> keys) {
		/** {@code slot} 1..6 (R, G, X, Z, V, C); C only on the Era I kits. */
		public Key key(int slot) {
			return slot < 1 || slot > keys.size() ? null : keys.get(slot - 1);
		}
	}

	private static final Map<String, Kit> KITS = new LinkedHashMap<>();
	private static final Map<String, Move> BY_ID = new LinkedHashMap<>();

	private static Move tap(String id, int cdTicks, float damage, Item icon) {
		return reg(new Move(id, Input.TAP, cdTicks, damage, icon, id));
	}

	private static Move hold(String id, int cdTicks, float damage, Item icon) {
		return reg(new Move(id, Input.HOLD, cdTicks, damage, icon, id));
	}

	private static Move reg(Move m) {
		if (BY_ID.put(m.id(), m) != null) {
			throw new IllegalStateException("duplicate comic move " + m.id());
		}
		return m;
	}

	/** v0.18.11: a move bound outside the kits ({@link IronManSneakC}) -- known by id, with its energy. */
	static Move extra(Move m, float energy, float energyPerSecond) {
		reg(m);
		if (energy > 0f) {
			en(m, energy);
		}
		return energyPerSecond > 0f ? enPerSecond(m, energyPerSecond) : m;
	}

	private static Key key(Move tap, Move shift) {
		return new Key(tap, shift);
	}

	/**
	 * v0.16.7 Era I: a six-key kit (the C key's Shift is the eject, so its {@code shift} is null). v0.16.7 (user) Era II
	 * uses it too: there the C key's Shift is the hold-to-fold.
	 */
	private static void kit6(String suitId, Key r, Key g, Key x, Key z, Key v, Move c) {
		KITS.put(suitId, new Kit(suitId, List.of(r, g, x, z, v, new Key(c, null))));
	}

	/** v0.16.7 Era I energy: what a move costs when it goes off, and (held / toggled moves) per second while it runs. */
	private static final Map<String, Float> ENERGY = new LinkedHashMap<>();
	private static final Map<String, Float> ENERGY_PER_SECOND = new LinkedHashMap<>();

	private static Move en(Move m, float cost) {
		ENERGY.put(m.id(), cost);
		return m;
	}

	private static Move enPerSecond(Move m, float perSecond) {
		ENERGY_PER_SECOND.put(m.id(), perSecond);
		return m;
	}

	/** Energy a move costs when it goes off (0 for a suit without a reactor). */
	public static float energyCost(String moveId) {
		return ENERGY.getOrDefault(moveId, 0f);
	}

	/** Energy a held / toggled move drains per second while it runs (0 if none). */
	public static float energyPerSecond(String moveId) {
		return ENERGY_PER_SECOND.getOrDefault(moveId, 0f);
	}

	private static int s(double seconds) {
		return (int) Math.round(seconds * 20.0);
	}

	// ------------------------------------------------------------------ v0.17.7 (user) the unified kit's shared keys (ArmourySpec)

	private static com.projecthero.mod.ironman.ability.era1.ArmourySpec.Spec spec(String suitId) {
		return com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(suitId);
	}

	/** R: tap Repulsor Blast / hold Charged Repulsor Blast (one HOLD move), Shift+R the Barrage (the Mk 2: the Repulsor Flash). */
	private static Key armouryR(String suitId) {
		var sp = spec(suitId);
		Move r = en(reg(new Move(sp.repulsorId(), Input.HOLD, sp.repulsorCooldown(), sp.repulsor(), Items.GLOWSTONE_DUST, sp.repulsorId())),
				sp.repulsorEnergy());
		// the charge has no key of its own: registered for its name, numbers and cooldown cell
		en(reg(new Move(sp.chargedId(), Input.HOLD, sp.chargedCooldown(), sp.chargedPerArm(), Items.GLOWSTONE, sp.chargedId())), sp.chargedEnergy());
		Move shift = sp.hasBarrage()
				? en(tap(sp.barrageId(), sp.barrageCooldown(), sp.barrageShot(), Items.AMETHYST_CLUSTER), sp.barrageEnergy())
				: en(tap(sp.flashId(), com.projecthero.mod.ironman.ability.era1.ArmourySpec.FLASH_COOLDOWN_TICKS,
						com.projecthero.mod.ironman.ability.era1.ArmourySpec.FLASH_DAMAGE, Items.GLOWSTONE),
						com.projecthero.mod.ironman.ability.era1.ArmourySpec.FLASH_ENERGY);
		return key(r, shift);
	}

	/** Suits whose Z does something else when it is held. */
	private static final java.util.Set<String> HOLDS_Z = java.util.Set.of("mark_16", "mark_17", "mark_19", "mark_20");

	/** Z: the Arm Rocket / Shift+Z the Unibeam (a held, vented one from the Mk 6 up). */
	private static Key armouryZ(String suitId) {
		var sp = spec(suitId);
		Move rocket = HOLDS_Z.contains(suitId) ? en(hold(sp.rocketId(), sp.rocketCooldown(), sp.rocket(), Items.FIREWORK_ROCKET), sp.rocketEnergy()) // held: a move of its own (EraFourHold)
				: en(tap(sp.rocketId(), sp.rocketCooldown(), sp.rocket(), Items.FIREWORK_ROCKET), sp.rocketEnergy());
		Move uni = sp.unibeam() == com.projecthero.mod.ironman.ability.era1.ArmourySpec.UnibeamKind.VENTED
				? enPerSecond(en(hold(sp.unibeamId(), sp.unibeamCooldown(), sp.unibeamDamage(), Items.BEACON), sp.unibeamEnergy()), sp.unibeamPerSecond())
				: en(tap(sp.unibeamId(), sp.unibeamCooldown(), sp.unibeamDamage(), Items.BEACON), sp.unibeamEnergy());
		return key(rocket, uni);
	}

	/** V: use the wheel weapon (HOLD) / Shift + hold V the weapon wheel (a Shift tap = the weapon's alt action). */
	private static Key armouryV(String suitId) {
		var sp = spec(suitId);
		return key(hold(sp.weaponId(), 0, 0f, Items.COMPASS), hold(sp.wheelId(), 0, 0f, Items.CLOCK));
	}

	/** The wheel weapons, once each (names, icons, energy; each checks and pays its own). */
	private static void armouryWeapons() {
		en(tap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_MAGNETISM, com.projecthero.mod.ironman.ability.era1.ArmourySpec.MAGNET_PUSH_COOLDOWN_TICKS,
				com.projecthero.mod.ironman.ability.era1.ArmourySpec.MAGNET_PUSH_DAMAGE, Items.LODESTONE), com.projecthero.mod.ironman.ability.era1.ArmourySpec.MAGNET_PUSH_ENERGY);
		enPerSecond(tap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_SEARCHLIGHT, 0, 0f, Items.LANTERN),
				com.projecthero.mod.ironman.ability.era1.ArmourySpec.SEARCHLIGHT_ENERGY_PER_SECOND);
		en(tap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_IMAGE, com.projecthero.mod.ironman.ability.era1.ArmourySpec.IMAGE_COOLDOWN_TICKS, 0f,
				Items.ARMOR_STAND), com.projecthero.mod.ironman.ability.era1.ArmourySpec.IMAGE_ENERGY);
		hold(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_OIL, 0, com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.OIL_BURN_DAMAGE, Items.INK_SAC);
		enPerSecond(tap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_TRACTOR, com.projecthero.mod.ironman.ability.era1.ArmourySpec.TRACTOR_COOLDOWN_TICKS,
				0f, Items.LEAD), com.projecthero.mod.ironman.ability.era1.ArmourySpec.TRACTOR_ENERGY_PER_SECOND);
		tap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_POWER_TAP, com.projecthero.mod.ironman.ability.era1.ArmourySpec.TAP_COOLDOWN_TICKS, 0f,
				Items.LIGHTNING_ROD);
		enPerSecond(en(tap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_SHIELD, 0, 0f, Items.SHIELD),
				com.projecthero.mod.ironman.ability.era1.ArmourySpec.SHIELD_RAISE_ENERGY), com.projecthero.mod.ironman.ability.era1.ArmourySpec.SHIELD_ENERGY_PER_SECOND);
		enPerSecond(hold(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_LASERS, 0, 0f, Items.REDSTONE),
				com.projecthero.mod.ironman.ability.era1.ArmourySpec.LASER_ENERGY_PER_SECOND);
		en(tap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_ROCKETS, com.projecthero.mod.ironman.ability.era1.ArmourySpec.ROCKETLET_COOLDOWN_TICKS, 0f,
				Items.FIREWORK_STAR), com.projecthero.mod.ironman.ability.era1.ArmourySpec.ROCKETLET_ENERGY);
		en(tap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_PRESSOR, com.projecthero.mod.ironman.ability.era1.ArmourySpec.PRESSOR_COOLDOWN_TICKS, 0f,
				Items.PISTON), com.projecthero.mod.ironman.ability.era1.ArmourySpec.PRESSOR_ENERGY);
		// v0.17.7 (user): the Mk 7 Shoulder Miniguns (held; spin-up, then 10 rounds a second, on the heat vent)
		enPerSecond(hold(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_MINIGUNS, 0, com.projecthero.mod.ironman.ability.era1.ArmourySpec.MINIGUN_DAMAGE, Items.CROSSBOW), com.projecthero.mod.ironman.ability.era1.ArmourySpec.MINIGUN_ENERGY_PER_SECOND);
		enPerSecond(en(tap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_BLADES, 0, EraOneMk7Moves.WHIRL_DAMAGE, Items.IRON_SWORD),
				com.projecthero.mod.ironman.ability.era1.ArmourySpec.BLADES_DEPLOY_ENERGY), com.projecthero.mod.ironman.ability.era1.ArmourySpec.BLADES_ENERGY_PER_SECOND);
		// v0.18.11 (user): the Sentry Age suits' own weapons
		java.util.Map<String, net.minecraft.world.item.Item> icons = java.util.Map.ofEntries(java.util.Map.entry("imw_barrier_wall", Items.LIGHT_BLUE_STAINED_GLASS_PANE),
				java.util.Map.entry("imw_barrier_disc", Items.MUSIC_DISC_RELIC), java.util.Map.entry("imw_barrier_cage", Items.IRON_BARS),
				java.util.Map.entry("imw_guardian_link", Items.TOTEM_OF_UNDYING), java.util.Map.entry("imw_smoke_veil", Items.GUNPOWDER),
				java.util.Map.entry("imw_shock_darts", Items.SPECTRAL_ARROW), java.util.Map.entry("imw_decoy_drone", Items.PLAYER_HEAD),
				java.util.Map.entry("imw_gravity_well", Items.HEART_OF_THE_SEA), java.util.Map.entry("imw_solar_flare", Items.SUNFLOWER),
				java.util.Map.entry("imw_meteor_shot", Items.FIRE_CHARGE), java.util.Map.entry("imw_drone_swarm", Items.HONEYCOMB),
				java.util.Map.entry("imw_airstrike", Items.TNT), java.util.Map.entry("imw_jackhammer_arm", Items.IRON_PICKAXE),
				java.util.Map.entry("imw_containment_cage", Items.TRIAL_SPAWNER),
				java.util.Map.entry("imw_razor_darts", Items.ARROW), java.util.Map.entry("imw_chain_whip", Items.CHAIN),
				java.util.Map.entry("imw_form_water", Items.PRISMARINE_CRYSTALS), java.util.Map.entry("imw_form_space", Items.END_STONE), java.util.Map.entry("imw_form_fire", Items.MAGMA_CREAM),
				java.util.Map.entry("imw_form_stealth", Items.PHANTOM_MEMBRANE), java.util.Map.entry("imw_gravity_anchor", Items.ANVIL),
				java.util.Map.entry("imw_be_cannon", Items.DISPENSER), java.util.Map.entry("imw_be_gatling", Items.CROSSBOW), java.util.Map.entry("imw_be_sword", Items.DIAMOND_SWORD), java.util.Map.entry("imw_be_taser", Items.LIGHTNING_ROD), java.util.Map.entry("imw_be_saws", Items.STONECUTTER), java.util.Map.entry("imw_be_rail", Items.END_ROD), java.util.Map.entry("imw_be_sonic", Items.NOTE_BLOCK),
				java.util.Map.entry("imw_es_shell", Items.NAUTILUS_SHELL), java.util.Map.entry("imw_es_double", Items.ARMOR_STAND), java.util.Map.entry("imw_es_buster", Items.IRON_BLOCK), java.util.Map.entry("imw_es_cannons", Items.DISPENSER), java.util.Map.entry("imw_es_lash", Items.VINE),
				java.util.Map.entry("imw_es_grab", Items.LEAD), java.util.Map.entry("imw_es_blade", Items.IRON_SWORD), java.util.Map.entry("imw_es_smother", Items.SLIME_BLOCK), java.util.Map.entry("imw_es_hammer", Items.MACE),
				java.util.Map.entry("imw_mp_buster", Items.NETHERITE_CHESTPLATE), java.util.Map.entry("imw_mp_pulse", Items.GLOWSTONE_DUST), java.util.Map.entry("imw_mp_lance", Items.TRIDENT), java.util.Map.entry("imw_mp_bow", Items.BOW), java.util.Map.entry("imw_mp_tribeam", Items.BEACON),
				java.util.Map.entry("imw_gk_orbital", Items.END_CRYSTAL), java.util.Map.entry("imw_gk_hands", Items.GOLDEN_HELMET), java.util.Map.entry("imw_gk_lance", Items.GOLDEN_SWORD), java.util.Map.entry("imw_gk_crush", Items.ENDER_PEARL), java.util.Map.entry("imw_gk_lightning", Items.LIGHTNING_ROD), java.util.Map.entry("imw_gk_ring", Items.BELL), java.util.Map.entry("imw_gk_meteors", Items.MAGMA_BLOCK), java.util.Map.entry("imw_gk_overdrive", Items.NETHER_STAR),
				java.util.Map.entry("imw_ex_satellite", Items.END_CRYSTAL), java.util.Map.entry("imw_ex_dish", Items.RECOVERY_COMPASS),
				java.util.Map.entry("imw_ex_cloak", Items.GLASS), java.util.Map.entry("imw_ex_grips", Items.LEATHER_BOOTS), java.util.Map.entry("imw_ex_pulse", Items.LODESTONE),
				java.util.Map.entry("imw_ex_storm", Items.GOLDEN_CHESTPLATE), java.util.Map.entry("imw_ex_emp", Items.REDSTONE_TORCH), java.util.Map.entry("imw_ex_lasers", Items.REDSTONE), java.util.Map.entry("imw_ex_thought", Items.CLOCK), java.util.Map.entry("imw_ex_split", Items.ARMOR_STAND), java.util.Map.entry("imw_ex_mind", Items.ENDER_EYE), java.util.Map.entry("imw_veronica_drop", Items.CHEST));
		for (com.projecthero.mod.ironman.ability.era1.EraThreeArsenal.Weapon w : com.projecthero.mod.ironman.ability.era1.EraThreeArsenal.all()) {
			en(tap(w.id(), w.cooldown(), w.damage(), icons.get(w.id())), w.energy());
		}
		enPerSecond(byId(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_MP_TRI), ModelPrimeArsenal.TRI_ENERGY_PER_SECOND);
		enPerSecond(byId(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_MP_BUSTER), EraFourModelPrime.BUSTER_ENERGY_PER_SECOND);
		enPerSecond(byId(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_X_DISH), ExtremisPlateArsenal.DISH_ENERGY_PER_SECOND);
		enPerSecond(byId(com.projecthero.mod.ironman.ability.era1.ArmourySpec.W_BE_GATLING), com.projecthero.mod.ironman.ability.era1.BleedingEdgeArsenal.GATLING_ENERGY_PER_SECOND);
	}

	// ------------------------------------------------------------------ the nine kits

	static {
		armouryWeapons(); // v0.17.7 (user): the unified kit's wheel weapons
		// ================================================================ v0.16.7 ERA I -- THE GANTRY AGE (user design)
		// docs/IRONMAN_ERA1_PLAN.md. Every key has a tap + Shift move; C's Shift is the emergency eject. en = energy
		// (v0.16.7, user: lowered to about a third so a reactor lasts a long mission; the Mk I's numbers are the user's).

		// MK I CAVE-FORGED: grey scrap iron, slow, no flight -- rocket jumps, a wrist flamethrower, hits hard.
		// v0.17.7 (user) moveset: R Iron Fist / Gauntlet Smash, G Flamethrower / Arm Rocket, X Rocket Jump / Leap, Z Scrap
		// Shotgun / Fire Nova, V Iron Shell / Scrap Mine (was Scrap Repair; the standing suit takes iron now), C tap Smoke Screen / hold Reactor Overload. Every number is a named
		// constant in EraOneMk1Moves. C is a HOLD key with no kit cooldown or energy: the tap and the hold each check and pay
		// their own there (SMOKE_* / OVERLOAD_*), so one cooling down never blocks the other.
		kit6("mark_1",
				key(en(tap("e1mk1_iron_fist", s(1.5), com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves.IRON_FIST_DAMAGE, Items.PISTON), 10f),
						en(hold("e1mk1_gauntlet_smash", s(8), com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves.GAUNTLET_SMASH_DAMAGE, Items.ANVIL), 20f)),
				key(enPerSecond(hold("e1mk1_flamethrower", 0, 8f, Items.FIRE_CHARGE), 5f),
						en(tap("e1mk1_arm_rocket", s(6), com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves.ARM_ROCKET_DAMAGE, Items.TNT), 15f)),
				key(en(tap("e1mk1_rocket_jump", s(3), 0f, Items.FIREWORK_ROCKET), 5f), en(tap("e1mk1_rocket_leap", s(6), 0f, Items.FEATHER), 10f)),
				key(en(tap("e1mk1_scrap_shotgun", s(5), com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves.SCRAP_PELLET_DAMAGE, Items.IRON_NUGGET), 10f),
						en(tap("e1mk1_fire_nova", s(14), com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves.FIRE_NOVA_DAMAGE, Items.BLAZE_POWDER), 25f)),
				key(en(tap("e1mk1_iron_shell", s(16), 0f, Items.IRON_BLOCK), 25f), en(tap("e1mk1_scrap_mine", s(10), com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves.SCRAP_MINE_DAMAGE, Items.HEAVY_WEIGHTED_PRESSURE_PLATE), 20f)),
				hold("e1mk1_smoke_screen", 0, 0f, Items.CAMPFIRE));

		// MK II GOLDEN AVENGER: the Mk I rebuilt in gold -- lighter, the first repulsors, jet skates, no sustained flight.
		// v0.17.7 (user) moveset: R Repulsor / Charged Repulsor, G Golden Uppercut / Skate Charge, X Jet Skates (toggle) / Boot
		// Jets, Z Chest Searchlight (toggle) / Image Reproducer, V Magnetic Pull / Reverse Magnetism, C tap Ground Pound / hold
		// Reactor Overload. Every number is a named constant in EraOneMk2Moves; C is a HOLD key with no kit cooldown or energy
		// (the tap and the hold each check and pay their own there: POUND_* / OVERLOAD_*). The toggles cost 1 energy a second.
		// v0.17.7 round 2 (user): X tap = Boot Jets (its own cooldown / energy, so the one mid-air re-boost gets past the router),
		// Shift+X = a HOLD key -- tap Magnetic Swing, held 2 s the Jet Skates toggle (each checks and pays its own: SWING_* /
		// the skates' 1 a second, still registered under their own id below for the drain and an old binding).
		enPerSecond(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.SKATES_ID, 0, 0f, Items.GOLDEN_BOOTS), 1f);
		kit6("mark_1_v2", armouryR("mark_1_v2"),
				key(en(tap("e1mk2_gold_uppercut", s(5), com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.UPPERCUT_DAMAGE, Items.GOLDEN_SWORD), 12f),
						en(tap("e1mk2_skate_charge", s(7), com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.SKATE_CHARGE_DAMAGE, Items.GOLDEN_HORSE_ARMOR), 15f)),
				key(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.BOOT_JETS_ID, 0, 0f, Items.FIREWORK_ROCKET), hold(com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.SWING_ID, 0, 0f, Items.CHAIN)),
				armouryZ("mark_1_v2"), armouryV("mark_1_v2"),
				hold("e1mk2_ground_pound", 0, com.projecthero.mod.ironman.ability.era1.EraOneMk2Moves.POUND_AIR_DAMAGE, Items.ANVIL));

		// MK III CLASSIC: the comics' Model 02 era -- red and gold, light, true flight, repulsors, magnetic tricks, the briefcase
		// fold, recharging from electricity. v0.17.7 (user) moveset: R Repulsor Blast / hold Repulsor Blast Barrage, G Servo Punch /
		// Dive Strike, X Jet Boost / Hover Strike, Z hold Oil Slick / Unibeam, V Tractor Beam (v0.17.7; was Magnetic Pull) / Power Tap, C tap Turbo
		// Ram / hold Reactor Overload; Shift+C folds the suit into a Stark attache case. Every number is a named constant in
		// EraOneMk3Moves; C is a HOLD key with no kit cooldown or energy (the tap and the hold each check and pay their own).
		kit6("mark_iii", armouryR("mark_iii"),
				key(en(tap("e1mk3_servo_punch", com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.SERVO_PUNCH_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.SERVO_PUNCH_DAMAGE, Items.STICKY_PISTON), com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.SERVO_PUNCH_ENERGY),
						en(tap("e1mk3_dive_strike", com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.DIVE_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.DIVE_DAMAGE, Items.MACE), com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.DIVE_ENERGY)),
				key(en(tap("e1mk3_jet_boost", com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.JET_BOOST_COOLDOWN_TICKS, 0f, Items.FIREWORK_ROCKET), com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.JET_BOOST_ENERGY),
						en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.HOVER_STRIKE_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.HOVER_STRIKE_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.HOVER_STRIKE_DAMAGE, Items.PHANTOM_MEMBRANE), com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.HOVER_STRIKE_ENERGY)),
				armouryZ("mark_iii"), armouryV("mark_iii"),
				hold(com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.RAM_ID, 0, com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves.TURBO_RAM_DAMAGE, Items.IRON_CHESTPLATE));

		// MK IV HYDRO: the deep-sea suit. v0.17.7 (user) moveset: R Repulsor Blast (compressed air) / hold Pressure Cannon, G
		// Underwater Missile / Whirlpool (round 2), X Hydro Jets / Depth Dive, Z Harpoon / Abyssal Crush (ultimate), V Ink Screen / Tractor Beam (a toggle
		// with a scroll-wheel distance, 4 energy a second), C tap Sonar Ping / hold Reactor Overload. Every number is a named constant
		// in EraOneMk4Moves. C and the Tractor Beam keep their own cooldown / energy there (skipsEnergyGate): C so its two halves never
		// block each other, the beam so the press that lets go always gets through (its cooldown starts when it lets go).
		kit6("mark_4",
				key(en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.AIR_BLAST_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.AIR_BLAST_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.AIR_BLAST_DAMAGE, Items.WIND_CHARGE), com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.AIR_BLAST_ENERGY),
						en(hold(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.CANNON_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.CANNON_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.CANNON_DAMAGE, Items.BREEZE_ROD), com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.CANNON_ENERGY)),
				// round 2 (user): G Underwater Missile / Shift+G Whirlpool (the eel moves became the passive Eel Field)
				key(en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.MISSILE_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.MISSILE_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.MISSILE_DAMAGE, Items.FIREWORK_ROCKET), com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.MISSILE_ENERGY),
						en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.WHIRLPOOL_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.WHIRLPOOL_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.WHIRLPOOL_DAMAGE, Items.CONDUIT), com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.WHIRLPOOL_ENERGY)),
				key(en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.JETS_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.JETS_COOLDOWN_TICKS, 0f, Items.NAUTILUS_SHELL), com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.JETS_ENERGY),
						en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.DIVE_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.DIVE_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.DIVE_DAMAGE, Items.TRIDENT), com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.DIVE_ENERGY)),
				// round 2 (user): the Harpoon keeps its own cooldown (from when it is back; its second press reels in)
				key(en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.HARPOON_ID, 0, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.HARPOON_DAMAGE, Items.FISHING_ROD), com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.HARPOON_ENERGY),
						en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.CRUSH_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.CRUSH_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.CRUSH_DAMAGE, Items.HEART_OF_THE_SEA), com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.CRUSH_ENERGY)),
				key(en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.INK_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.INK_COOLDOWN_TICKS, 0f, Items.INK_SAC), com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.INK_ENERGY),
						enPerSecond(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.TRACTOR_ID, 0, 0f, Items.LEAD), com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.TRACTOR_ENERGY_PER_SECOND)),
				hold(com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.SONAR_ID, 0, 0f, Items.ECHO_SHARD));

		// MK V STEALTH: matte black and silent -- an infiltrator: weak repulsors, ambush power, quiet clear-air flight, Active Camo.
		// v0.17.7 (user) moveset: R Air Repulsor / Repulsor Blast, G Silent Takedown / Silenced Darts, X Shadow Dash / Active Camo
		// (toggle), Z Holo Decoy / Phantom Strike (ultimate), V Surveillance Scan / Signal Jammer, C tap Smoke Pellet / hold Reactor
		// Overload. Every number is a named constant in EraOneMk5Moves; C is a HOLD key with no kit cooldown or energy (the tap and the
		// hold each check and pay their own there: SMOKE_* / OVERLOAD_*). Old ids (silenced_dart, sleeper_dart, shadow_strike,
		// light_bend_blink, emp, radar, thermal_vision, silent_running) are gone: their cooldowns expire, a binding resolves by slot.
		kit6("mark_v",
				key(en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.AIR_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.AIR_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.AIR_DAMAGE, Items.FEATHER), com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.AIR_ENERGY),
						en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.BLAST_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.BLAST_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.BLAST_DAMAGE, Items.GLOWSTONE_DUST), com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.BLAST_ENERGY)),
				key(en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.TAKEDOWN_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.TAKEDOWN_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.TAKEDOWN_DAMAGE, Items.IRON_SWORD), com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.TAKEDOWN_ENERGY),
						en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.DARTS_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.DARTS_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.DART_DAMAGE, Items.ARROW), com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.DARTS_ENERGY)),
				key(en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.DASH_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.DASH_COOLDOWN_TICKS, 0f, Items.PHANTOM_MEMBRANE), com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.DASH_ENERGY),
						enPerSecond(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.CAMO_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.CAMO_COOLDOWN_TICKS, 0f, Items.TINTED_GLASS), com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.CAMO_ENERGY_PER_SECOND)),
				key(en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.DECOY_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.DECOY_COOLDOWN_TICKS, 0f, Items.ARMOR_STAND), com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.DECOY_ENERGY),
						en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.PHANTOM_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.PHANTOM_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.PHANTOM_DAMAGE, Items.ENDER_EYE), com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.PHANTOM_ENERGY)),
				key(en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SCAN_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SCAN_COOLDOWN_TICKS, 0f, Items.SPYGLASS), com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SCAN_ENERGY),
						en(tap(com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.JAMMER_ID, com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.JAMMER_COOLDOWN_TICKS, 0f, Items.REDSTONE_TORCH), com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.JAMMER_ENERGY)),
				hold(com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SMOKE_ID, 0, 0f, Items.GUNPOWDER));

		// ================================================================ v0.16.7 (user) ERA II (docs/IRONMAN_ERA2_KITS.md)
		// "all the armours should have energy levels": every Era II move costs energy on the Era I scale (en / en per s; an
		// Arc Reactor Mk2 per suit, IronManSuits). "Shift+C ... keep it that way but move one of the utility abilities of
		// the suit to C while giving the suits another attack ability": C (tap) = a utility moved off V, and the slot it
		// left holds a new attack. Shift+C (hold) is still the fold into the portable form (IronManAbilityManager).

		// MK VI SUITCASE (mark_2). v0.17.7 (user-approved) moveset -- an upgraded Mk III: R Repulsor Blast / hold Charged Repulsor
		// Blast, G hold Wrist Lasers / Laser Slice, Z hold Unibeam / Repulsor Overcharge (ultimate), X Jet Dash / Repulsor Vault
		// (v0.17.7 Mk VI round; was Jet Boost / Barrel Roll Dodge), V Mini Rockets / Targeting System, C tap Turbo Ram / hold Reactor
		// Overload; Shift + hold C = the Sentry Mode / Suitcase picker (the attache fold; the briefcase fold is gone). Wrist Lasers,
		// Unibeam (it overheats at 6 s) and Mini Rockets have NO cooldown -- energy instead; the Repulsor has a 0.3 s cooldown. Every number is a named constant in EraTwoMk6Moves. C is a HOLD key with no kit cooldown or energy (the tap
		// and the hold each check and pay their own there). The old ids (mk2_repulsor, mk2_dash, mk2_tractor_beam, mk2_pressor_blast,
		// mk2_flares, mk2_supersonic, mk2_unibeam, mk2_unibeam_flash, mk2_wrist_laser, mk2_jarvis_scan, mk2_highlight) are gone: their
		// cooldowns expire, a binding resolves by slot.
		kit6("mark_2", armouryR("mark_2"),
				key(en(tap(com.projecthero.mod.ironman.ability.era1.ArmouryMelee.HAYMAKER_ID, com.projecthero.mod.ironman.ability.era1.ArmouryMelee.HAYMAKER_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.ArmouryMelee.HAYMAKER_DAMAGE, Items.IRON_INGOT), com.projecthero.mod.ironman.ability.era1.ArmouryMelee.HAYMAKER_ENERGY),
						en(tap(com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SLICE_ID, com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SLICE_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SLICE_DAMAGE, Items.SHEARS), com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.SLICE_ENERGY)),
				key(en(tap(com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.JET_BOOST_ID, com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.JET_BOOST_COOLDOWN_TICKS, 0f, Items.FIREWORK_ROCKET), com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.JET_BOOST_ENERGY),
						en(tap(com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.ROLL_ID, com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.ROLL_COOLDOWN_TICKS, 0f, Items.FEATHER), com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.ROLL_ENERGY)),
				armouryZ("mark_2"), armouryV("mark_2"),
				hold(com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.RAM_ID, 0, com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.TURBO_RAM_DAMAGE, Items.IRON_CHESTPLATE));

		// MK VII SILVER CENTURION (mark_6): v0.17.7 (user-approved, from the comics) its own moveset -- EraOneMk7Moves (every number a
		// named constant there). Hits harder than the Mk VI and drains more (about 1.5x the Mk III / Mk VI costs). R Repulsor Blast /
		// Pulse Bolt, G hold Tri-Beam Unibeam / Energy Redirect, X Afterburner Dash / Chameleon Effect, Z Pressor Burst / Pulse Barrage,
		// V deploy / retract the weapon module / Shift+V cycle it (Blades, Energy Shield, Tractor Beam), C hold Reactor Overload (a
		// HOLD key with no kit cooldown or energy -- it checks and pays its own; v0.17.7 Mk VII round: a tap does nothing, Sentry Mode
		// moved to Shift + hold C and the backpack fold is gone -- EraOneMk7Moves.shiftCKey). The module's right-click
		// moves (Blade Whirl, shield block / Shield Bash, tractor grab / throw) and the overload are registered here too, outside the
		// kit, for their names, energy and drains.
		en(tap(EraOneMk7Moves.WHIRL_ID, EraOneMk7Moves.WHIRL_COOLDOWN_TICKS, EraOneMk7Moves.WHIRL_DAMAGE, Items.NETHERITE_SWORD), EraOneMk7Moves.WHIRL_ENERGY);
		en(tap(EraOneMk7Moves.OVERLOAD_ID, EraOneMk7Moves.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraOneMk7Moves.OVERLOAD_ENERGY);
		kit6("mark_6", armouryR("mark_6"),
				key(en(tap(com.projecthero.mod.ironman.ability.era1.ArmouryMelee.PULSE_FIST_ID, com.projecthero.mod.ironman.ability.era1.ArmouryMelee.PULSE_FIST_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.ArmouryMelee.PULSE_FIST_DAMAGE, Items.NETHERITE_INGOT), com.projecthero.mod.ironman.ability.era1.ArmouryMelee.PULSE_FIST_ENERGY),
						en(tap(com.projecthero.mod.ironman.ability.era1.ArmouryMelee.SHOCKWAVE_ID, com.projecthero.mod.ironman.ability.era1.ArmouryMelee.SHOCKWAVE_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.ArmouryMelee.SHOCKWAVE_DAMAGE, Items.HEAVY_CORE), com.projecthero.mod.ironman.ability.era1.ArmouryMelee.SHOCKWAVE_ENERGY)),
				key(en(tap(EraOneMk7Moves.DASH_ID, EraOneMk7Moves.DASH_COOLDOWN_TICKS, EraOneMk7Moves.DASH_DAMAGE, Items.FIREWORK_ROCKET), EraOneMk7Moves.DASH_ENERGY),
						en(tap(EraOneMk7Moves.CHAMELEON_ID, EraOneMk7Moves.CHAMELEON_COOLDOWN_TICKS, 0f, Items.GLASS_PANE), EraOneMk7Moves.CHAMELEON_ENERGY)),
				armouryZ("mark_6"), armouryV("mark_6"),
				// C: tap Energy Redirect (the combat ability), hold Reactor Overload; Shift + hold C Sentry Mode
				reg(new Move(EraOneMk7Moves.SENTRY_ID, Input.HOLD, 0, EraOneMk7Moves.ABSORB_MAX, Items.END_CRYSTAL, EraOneMk7Moves.REDIRECT_ID)));

		// MK VIII SPACE (mark_vii): v0.17.7 (user-approved, from the comics' Space Armour) its own moveset -- EraTwoMk8Moves (every number
		// a named constant there). R Repulsor Blast / hold Solar Lance, G hold Unibeam / Solar Flare, X Thruster Dash / Meteor Dive, Z fire
		// the weapon-wheel weapon (HOLD; each weapon checks and pays its own) / hold Solar Supernova (ULTIMATE, pays on the release), V
		// Gravity Tether (the shared tractor beam) / Shift+V the weapon wheel, C tap Zero-G Field / hold Reactor Overload. The seven wheel
		// weapons and the overload are registered here too, outside the kit, for their names, icons, energy and cooldowns. The old comic
		// ids (mk7_repulsor, mk7_dash, mk7_vacuum_missiles, mk7_orbital_strike, mk7_flight_boost, mk7_meteor_dive, mk7_solar_beam,
		// mk7_solar_flare, mk7_gravity_tether, mk7_singularity, mk7_zero_g_field) are gone: their cooldowns expire, a binding resolves by slot.
		en(tap(EraTwoMk8Moves.OVERLOAD_ID, EraTwoMk8Moves.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraTwoMk8Moves.OVERLOAD_ENERGY);
		kit6("mark_vii", armouryR("mark_vii"),
				key(en(tap(com.projecthero.mod.ironman.ability.era1.ArmouryMelee.GRAVITON_ID, com.projecthero.mod.ironman.ability.era1.ArmouryMelee.GRAVITON_COOLDOWN_TICKS, com.projecthero.mod.ironman.ability.era1.ArmouryMelee.GRAVITON_DAMAGE, Items.ENDER_PEARL), com.projecthero.mod.ironman.ability.era1.ArmouryMelee.GRAVITON_ENERGY),
						en(tap(EraTwoMk8Moves.FLARE_ID, EraTwoMk8Moves.FLARE_COOLDOWN_TICKS, EraTwoMk8Moves.FLARE_DAMAGE, Items.SUNFLOWER), EraTwoMk8Moves.FLARE_ENERGY)),
				key(en(tap(EraTwoMk8Moves.DASH_ID, EraTwoMk8Moves.DASH_COOLDOWN_TICKS, 0f, Items.FEATHER), EraTwoMk8Moves.DASH_ENERGY),
						en(tap(EraTwoMk8Moves.DIVE_ID, EraTwoMk8Moves.DIVE_COOLDOWN_TICKS, EraTwoMk8Moves.DIVE_BASE_DAMAGE, Items.FIRE_CHARGE), EraTwoMk8Moves.DIVE_ENERGY)),
				armouryZ("mark_vii"), armouryV("mark_vii"),
				hold(EraTwoMk8Moves.ZERO_G_ID, 0, 0f, Items.PHANTOM_MEMBRANE));

		// MK IX INFERNO (mark_9): v0.17.7 (user-approved) its own moveset -- EraTwoMk9Moves (every number a named constant there; the
		// damage numbers are placeholders for the user to tune). R Fire Blast / hold Inferno Stream, G Magma Fist / Molten Lash, Z Magma
		// Bomb / Hellfire Nova (ULTIMATE, needs half the Heat bar), X Afterburner / Eruption Leap, V Thermal Siphon / Heat Dump, C hold
		// Reactor Overload (a HOLD key with no kit cooldown or energy -- it checks and pays its own; Shift + hold C = Sentry Mode). The
		// Heat bar, White-Hot and the overheat live there too. The old comic ids (mk9_*) are gone: their cooldowns expire, a binding
		// resolves by slot.
		en(tap(EraTwoMk9Moves.OVERLOAD_ID, EraTwoMk9Moves.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraTwoMk9Moves.OVERLOAD_ENERGY);
		kit6("mark_9", armouryR("mark_9"),
				key(en(tap(EraTwoMk9Moves.FIST_ID, EraTwoMk9Moves.FIST_COOLDOWN_TICKS, EraTwoMk9Moves.FIST_DAMAGE, Items.MAGMA_BLOCK), EraTwoMk9Moves.FIST_ENERGY),
						en(tap(EraTwoMk9Moves.NOVA_ID, EraTwoMk9Moves.NOVA_COOLDOWN_TICKS, EraTwoMk9Moves.NOVA_BASE_DAMAGE, Items.NETHER_STAR), EraTwoMk9Moves.NOVA_ENERGY)),
				key(en(tap(EraTwoMk9Moves.BURNER_ID, EraTwoMk9Moves.BURNER_COOLDOWN_TICKS, EraTwoMk9Moves.TRAIL_DAMAGE, Items.FIREWORK_ROCKET), EraTwoMk9Moves.BURNER_ENERGY),
						en(tap(EraTwoMk9Moves.LEAP_ID, EraTwoMk9Moves.LEAP_COOLDOWN_TICKS, EraTwoMk9Moves.SLAM_DAMAGE, Items.LAVA_BUCKET), EraTwoMk9Moves.LEAP_ENERGY)),
				armouryZ("mark_9"), armouryV("mark_9"),
				// C: tap Heat Dump, hold Reactor Overload; Shift + hold C Sentry Mode
				reg(new Move(EraTwoMk9Moves.C_ID, Input.HOLD, 0, EraTwoMk9Moves.DUMP_BASE_DAMAGE, Items.BLAZE_ROD, EraTwoMk9Moves.DUMP_ID)));

		// MK XI SENTINEL (mark_11): v0.18.11 Era III, the Sentry Age (EraThreeSentinel). G Bulwark Bash / Guardian's Challenge, X Shield
		// Charge / Guardian Leap, C tap Aegis Dome / hold Reactor Overload (both pay their own), Shift + hold C Sentry Mode
		en(tap(EraThreeSentinel.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		kit6("mark_11", armouryR("mark_11"),
				key(en(tap(EraThreeSentinel.BASH_ID, EraThreeSentinel.BASH_COOLDOWN_TICKS, EraThreeSentinel.BASH_DAMAGE, Items.SHIELD), EraThreeSentinel.BASH_ENERGY),
						en(tap(EraThreeSentinel.CHALLENGE_ID, EraThreeSentinel.CHALLENGE_COOLDOWN_TICKS, EraThreeSentinel.CHALLENGE_DAMAGE, Items.BELL), EraThreeSentinel.CHALLENGE_ENERGY)),
				key(en(tap(EraThreeSentinel.CHARGE_ID, EraThreeSentinel.CHARGE_COOLDOWN_TICKS, EraThreeSentinel.CHARGE_DAMAGE, Items.IRON_BLOCK), EraThreeSentinel.CHARGE_ENERGY),
						en(tap(EraThreeSentinel.LEAP_ID, EraThreeSentinel.LEAP_COOLDOWN_TICKS, EraThreeSentinel.LEAP_DAMAGE, Items.GOLDEN_APPLE), EraThreeSentinel.LEAP_ENERGY)),
				armouryZ("mark_11"), armouryV("mark_11"),
				reg(new Move(EraThreeSentinel.C_ID, Input.HOLD, 0, 0f, Items.BEACON, EraThreeSentinel.C_ID)));

		// MK XII WRAITH (mark_12): G Backstab Blink / Blackout, X Ghost Step / Full Cloak, C tap Ghost Net / hold Reactor Overload
		en(tap(EraThreeWraith.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		kit6("mark_12", armouryR("mark_12"),
				key(en(tap(EraThreeWraith.BLINK_ID, EraThreeWraith.BLINK_COOLDOWN_TICKS, EraThreeWraith.BLINK_DAMAGE, Items.ENDER_PEARL), EraThreeWraith.BLINK_ENERGY),
						en(tap(EraThreeWraith.BLACKOUT_ID, EraThreeWraith.BLACKOUT_COOLDOWN_TICKS, EraThreeWraith.BLACKOUT_DAMAGE, Items.SCULK_SHRIEKER), EraThreeWraith.BLACKOUT_ENERGY)),
				key(en(tap(EraThreeWraith.STEP_ID, EraThreeWraith.STEP_COOLDOWN_TICKS, 0f, Items.PHANTOM_MEMBRANE), EraThreeWraith.STEP_ENERGY),
						enPerSecond(tap(EraThreeWraith.CLOAK_ID, EraThreeWraith.CLOAK_COOLDOWN_TICKS, 0f, Items.TINTED_GLASS), EraThreeWraith.CLOAK_ENERGY_PER_SECOND)),
				armouryZ("mark_12"), armouryV("mark_12"),
				reg(new Move(EraThreeWraith.C_ID, Input.HOLD, 0, 0f, Items.COBWEB, EraThreeWraith.C_ID)));

		// MK XIII STARBOUND (mark_14): G Star Cutter / Orbital Lance, X Blink (two charges, EraThreeStarbound times them) / Slingshot Point,
		// C tap Star Mark / hold Reactor Overload
		en(tap(EraThreeStarbound.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		kit6("mark_14", armouryR("mark_14"),
				key(en(tap(EraThreeStarbound.CUTTER_ID, EraThreeStarbound.CUTTER_COOLDOWN_TICKS, EraThreeStarbound.CUTTER_DAMAGE, Items.AMETHYST_SHARD), EraThreeStarbound.CUTTER_ENERGY),
						en(tap(EraThreeStarbound.LANCE_ID, EraThreeStarbound.LANCE_COOLDOWN_TICKS, EraThreeStarbound.LANCE_DAMAGE, Items.END_CRYSTAL), EraThreeStarbound.LANCE_ENERGY)),
				key(en(tap(EraThreeStarbound.BLINK_ID, 0, 0f, Items.ENDER_EYE), EraThreeStarbound.BLINK_ENERGY),
						en(tap(EraThreeStarbound.POINT_ID, EraThreeStarbound.POINT_COOLDOWN_TICKS, 0f, Items.LODESTONE), EraThreeStarbound.POINT_ENERGY)),
				armouryZ("mark_14"), armouryV("mark_14"),
				reg(new Move(EraThreeStarbound.C_ID, Input.HOLD, 0, 0f, Items.NETHER_STAR, EraThreeStarbound.C_ID)));

		// MK XIV LEGION COMMAND (mark_15): G Commander's Blow / Focus Fire (was House Party), X Vanguard Dash / Trade Places, C tap Order / hold Reactor Overload
		en(tap(EraThreeLegion.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		kit6("mark_15", armouryR("mark_15"),
				key(en(tap(EraThreeLegion.BLOW_ID, EraThreeLegion.BLOW_COOLDOWN_TICKS, EraThreeLegion.BLOW_DAMAGE, Items.MACE), EraThreeLegion.BLOW_ENERGY),
						en(tap(EraThreeLegion.PARTY_ID, EraThreeLegion.PARTY_COOLDOWN_TICKS, EraThreeLegion.PARTY_DAMAGE, Items.FIREWORK_STAR), EraThreeLegion.PARTY_ENERGY)),
				key(en(tap(EraThreeLegion.DASH_ID, EraThreeLegion.DASH_COOLDOWN_TICKS, EraThreeLegion.DASH_DAMAGE, Items.FEATHER), EraThreeLegion.DASH_ENERGY),
						en(tap(EraThreeLegion.TRADE_ID, EraThreeLegion.TRADE_COOLDOWN_TICKS, 0f, Items.ENDER_PEARL), EraThreeLegion.TRADE_ENERGY)),
				armouryZ("mark_15"), armouryV("mark_15"),
				reg(new Move(EraThreeLegion.C_ID, Input.HOLD, 0, 0f, Items.GOLDEN_HELMET, EraThreeLegion.C_ID)));

		// MK XV HULKBUSTER V2 (hulkbuster_2): G Piledriver / Wrecking Ball, X Freight Train / Fault Line, C tap Broadside / hold Reactor Overload
		en(tap(EraThreeHulkbuster.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		kit6("hulkbuster_2", armouryR("hulkbuster_2"),
				key(en(tap(EraThreeHulkbuster.PILE_ID, EraThreeHulkbuster.PILE_COOLDOWN_TICKS, EraThreeHulkbuster.PILE_DAMAGE, Items.PISTON), EraThreeHulkbuster.PILE_ENERGY),
						en(tap(EraThreeHulkbuster.BALL_ID, EraThreeHulkbuster.BALL_COOLDOWN_TICKS, EraThreeHulkbuster.BALL_DAMAGE, Items.CHAIN), EraThreeHulkbuster.BALL_ENERGY)),
				key(en(tap(EraThreeHulkbuster.TRAIN_ID, EraThreeHulkbuster.TRAIN_COOLDOWN_TICKS, EraThreeHulkbuster.TRAIN_DAMAGE, Items.MINECART), EraThreeHulkbuster.TRAIN_ENERGY),
						en(tap(EraThreeHulkbuster.FAULT_ID, EraThreeHulkbuster.FAULT_COOLDOWN_TICKS, EraThreeHulkbuster.FAULT_DAMAGE, Items.CRACKED_STONE_BRICKS), EraThreeHulkbuster.FAULT_ENERGY)),
				armouryZ("hulkbuster_2"), armouryV("hulkbuster_2"),
				reg(new Move(EraThreeHulkbuster.C_ID, Input.HOLD, 0, 0f, Items.NETHERITE_BLOCK, EraThreeHulkbuster.C_ID)));

		// ERA IV. MK XVI EXTREMIS (mark_16), real plates: G Interface Blade / Sonic Blast, Z tap Arm Rocket and hold Smart Bombs, X Hyper Burst /
		// Mach 3 Punch, C tap Nanosprites / hold Reactor Overload
		en(tap(EraFourExtremis.BOMBS_ID, EraFourExtremis.BOMBS_COOLDOWN_TICKS, EraFourExtremis.BOMB_DAMAGE, Items.FIREWORK_STAR), EraFourExtremis.BOMBS_ENERGY);
		en(tap(EraFourExtremis.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		en(tap(ExtremisPlateArsenal.RUSH_ID, ExtremisPlateArsenal.RUSH_COOLDOWN_TICKS, ExtremisPlateArsenal.RUSH_LAST, Items.NETHERITE_SWORD), ExtremisPlateArsenal.RUSH_ENERGY);
		kit6("mark_16", armouryR("mark_16"),
				key(en(hold(EraFourExtremis.BLADE_ID, EraFourExtremis.BLADE_COOLDOWN_TICKS, EraFourExtremis.BLADE_DAMAGE, Items.NETHERITE_SWORD), EraFourExtremis.BLADE_ENERGY),
						en(tap(EraFourExtremis.SONIC_ID, EraFourExtremis.SONIC_COOLDOWN_TICKS, EraFourExtremis.SONIC_DAMAGE, Items.GOAT_HORN), EraFourExtremis.SONIC_ENERGY)),
				key(en(tap(EraFourExtremis.BURST_ID, EraFourExtremis.BURST_COOLDOWN_TICKS, EraFourExtremis.BURST_DAMAGE, Items.FIREWORK_ROCKET), EraFourExtremis.BURST_ENERGY),
						en(tap(EraFourExtremis.PUNCH_ID, EraFourExtremis.PUNCH_COOLDOWN_TICKS, EraFourExtremis.PUNCH_DAMAGE, Items.MACE), EraFourExtremis.PUNCH_ENERGY)),
				armouryZ("mark_16"), armouryV("mark_16"),
				reg(new Move(EraFourExtremis.C_ID, Input.HOLD, 0, 0f, Items.GLOWSTONE_DUST, EraFourExtremis.C_ID)));

		// MK XVII BLEEDING EDGE: G Twin Hammers / Full Arsenal, X Wing Blades / Booster Pack, C tap Shoulder Cannons
		en(tap(EraFourBleedingEdge.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		en(tap(BleedingEdgeArsenal.GLOVES_ID, BleedingEdgeArsenal.GLOVES_COOLDOWN_TICKS, BleedingEdgeArsenal.GLOVE_LAST, Items.PISTON), BleedingEdgeArsenal.GLOVES_ENERGY);
		en(tap(BleedingEdgeArsenal.RACK_ID, BleedingEdgeArsenal.RACK_COOLDOWN_TICKS, BleedingEdgeArsenal.RACK_DAMAGE, Items.FIREWORK_STAR), BleedingEdgeArsenal.RACK_ENERGY);
		kit6("mark_17", armouryR("mark_17"),
				key(en(hold(EraFourBleedingEdge.HAMMERS_ID, EraFourBleedingEdge.HAMMERS_COOLDOWN_TICKS, EraFourBleedingEdge.HAMMERS_DAMAGE, Items.MACE), EraFourBleedingEdge.HAMMERS_ENERGY),
						en(tap(EraFourBleedingEdge.ARSENAL_ID, EraFourBleedingEdge.ARSENAL_COOLDOWN_TICKS, EraFourBleedingEdge.ARSENAL_DAMAGE, Items.CROSSBOW), EraFourBleedingEdge.ARSENAL_ENERGY)),
				key(en(tap(EraFourBleedingEdge.WINGS_ID, EraFourBleedingEdge.WINGS_COOLDOWN_TICKS, EraFourBleedingEdge.WINGS_DAMAGE, Items.ELYTRA), EraFourBleedingEdge.WINGS_ENERGY),
						en(tap(EraFourBleedingEdge.BOOSTER_ID, EraFourBleedingEdge.BOOSTER_COOLDOWN_TICKS, 0f, Items.FIREWORK_ROCKET), EraFourBleedingEdge.BOOSTER_ENERGY)),
				armouryZ("mark_17"), armouryV("mark_17"),
				reg(new Move(EraFourBleedingEdge.C_ID, Input.HOLD, 0, 0f, Items.FIRE_CHARGE, EraFourBleedingEdge.C_ID)));

		// MK XVIII ENDO-SYM: Shift+R Repulsor Threads, G Rocket Elbow / Inside Out, X Slipstream / Splash Step, Z Shoulder Rockets, C tap Tune In
		en(tap(EraFourEndoSym.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		en(tap(EndoSymArsenal.JAWS_ID, EndoSymArsenal.JAWS_COOLDOWN_TICKS, EndoSymArsenal.JAWS_BITE_DAMAGE + EndoSymArsenal.JAWS_RIP_DAMAGE, Items.DRAGON_HEAD), EndoSymArsenal.JAWS_ENERGY);
		enPerSecond(en(hold(EndoSymMoves.TASERS_ID, EndoSymMoves.TASERS_COOLDOWN_TICKS, EndoSymMoves.TASER_DAMAGE, Items.LIGHTNING_ROD), EndoSymMoves.TASERS_ENERGY), EndoSymMoves.TASERS_PER_SECOND);
		Key es = armouryR("mark_18"), esZ = armouryZ("mark_18");
		kit6("mark_18", key(es.tap(), en(tap(EndoSymMoves.THREADS_ID, EndoSymMoves.THREADS_COOLDOWN_TICKS, EndoSymMoves.THREADS_DAMAGE, Items.STRING), EndoSymMoves.THREADS_ENERGY)),
				key(en(hold(EndoSymMoves.ELBOW_ID, EndoSymMoves.ELBOW_COOLDOWN_TICKS, EndoSymMoves.ELBOW_DAMAGE, Items.PISTON), EndoSymMoves.ELBOW_ENERGY),
						en(tap(EndoSymMoves.INSIDE_ID, EndoSymMoves.INSIDE_COOLDOWN_TICKS, EndoSymMoves.INSIDE_DAMAGE, Items.POINTED_DRIPSTONE), EndoSymMoves.INSIDE_ENERGY)),
				key(en(tap(EraFourEndoSym.SLIP_ID, EraFourEndoSym.SLIP_COOLDOWN_TICKS, EraFourEndoSym.SLIP_DAMAGE, Items.ICE), EraFourEndoSym.SLIP_ENERGY),
						en(tap(EraFourEndoSym.SPLASH_ID, EraFourEndoSym.SPLASH_COOLDOWN_TICKS, EraFourEndoSym.SPLASH_DAMAGE, Items.SLIME_BALL), EraFourEndoSym.SPLASH_ENERGY)),
				key(en(hold(EndoSymMoves.ROCKETS_ID, EndoSymMoves.ROCKETS_COOLDOWN_TICKS, EndoSymMoves.ROCKET_DAMAGE, Items.FIREWORK_ROCKET), EndoSymMoves.ROCKETS_ENERGY), esZ.shift()), armouryV("mark_18"),
				en(reg(new Move(EndoSymMoves.TUNE_ID, Input.HOLD, EndoSymMoves.TUNE_COOLDOWN_TICKS, 0f, Items.SPONGE, EndoSymMoves.TUNE_ID)), EndoSymMoves.TUNE_ENERGY));

		// MK XIX MODEL PRIME: G Energy Blades / Prime Strike, X Phase Dash / Skyhook, C tap Shield Throw
		en(tap(EraFourModelPrime.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		en(tap(ModelPrimeArsenal.FISTS_ID, ModelPrimeArsenal.FISTS_COOLDOWN_TICKS, ModelPrimeArsenal.FISTS_LAST, Items.NETHERITE_BLOCK), ModelPrimeArsenal.FISTS_ENERGY);
		en(tap(ModelPrimeArsenal.GUN_ID, ModelPrimeArsenal.GUN_COOLDOWN_TICKS, ModelPrimeArsenal.GUN_DAMAGE, Items.DISPENSER), ModelPrimeArsenal.GUN_ENERGY);
		kit6("mark_19", armouryR("mark_19"),
				key(en(hold(EraFourModelPrime.BLADES_ID, EraFourModelPrime.BLADES_COOLDOWN_TICKS, EraFourModelPrime.BLADES_LAST, Items.DIAMOND_SWORD), EraFourModelPrime.BLADES_ENERGY),
						en(tap(EraFourModelPrime.STRIKE_ID, EraFourModelPrime.STRIKE_COOLDOWN_TICKS, EraFourModelPrime.STRIKE_DAMAGE, Items.NETHER_STAR), EraFourModelPrime.STRIKE_ENERGY)),
				key(en(tap(EraFourModelPrime.DASH_ID, EraFourModelPrime.DASH_COOLDOWN_TICKS, EraFourModelPrime.DASH_DAMAGE, Items.ENDER_PEARL), EraFourModelPrime.DASH_ENERGY),
						en(tap(EraFourModelPrime.HOOK_ID, EraFourModelPrime.HOOK_COOLDOWN_TICKS, EraFourModelPrime.HOOK_DAMAGE, Items.FEATHER), EraFourModelPrime.HOOK_ENERGY)),
				armouryZ("mark_19"), armouryV("mark_19"),
				reg(new Move(EraFourModelPrime.C_ID, Input.HOLD, 0, 0f, Items.SHIELD, EraFourModelPrime.C_ID)));

		// MK XX GODKILLER: G Titan Fist / Godkiller Beam, X Warp Step / Meteor Dive, C tap Energy Greatsword
		en(tap(EraFourGodkiller.OVERLOAD_ID, EraThreeCommon.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraThreeCommon.OVERLOAD_ENERGY);
		en(tap(GodkillerArsenal.STOMP_ID, GodkillerArsenal.STOMP_COOLDOWN_TICKS, GodkillerArsenal.STOMP_DAMAGE, Items.GOLDEN_BOOTS), GodkillerArsenal.STOMP_ENERGY);
		en(tap(GodkillerArsenal.REACTORS_ID, GodkillerArsenal.REACTORS_COOLDOWN_TICKS, GodkillerArsenal.REACTOR_DAMAGE, Items.SEA_LANTERN), GodkillerArsenal.REACTORS_ENERGY);
		kit6("mark_20", armouryR("mark_20"),
				key(en(hold(EraFourGodkiller.FIST_ID, EraFourGodkiller.FIST_COOLDOWN_TICKS, EraFourGodkiller.FIST_DAMAGE, Items.GOLD_BLOCK), EraFourGodkiller.FIST_ENERGY),
						en(tap(EraFourGodkiller.BEAM_ID, EraFourGodkiller.BEAM_COOLDOWN_TICKS, EraFourGodkiller.BEAM_MOST, Items.BEACON), EraFourGodkiller.BEAM_ENERGY)),
				key(en(tap(EraFourGodkiller.WARP_ID, EraFourGodkiller.WARP_COOLDOWN_TICKS, 0f, Items.ENDER_EYE), EraFourGodkiller.WARP_ENERGY),
						en(tap(EraFourGodkiller.DIVE_ID, EraFourGodkiller.DIVE_COOLDOWN_TICKS, EraFourGodkiller.DIVE_DAMAGE, Items.MAGMA_BLOCK), EraFourGodkiller.DIVE_ENERGY)),
				armouryZ("mark_20"), armouryV("mark_20"),
				reg(new Move(EraFourGodkiller.C_ID, Input.HOLD, 0, 0f, Items.GOLDEN_SWORD, EraFourGodkiller.C_ID)));

		// HULKBUSTER I (mark_8): v0.17.7 (user-approved) its own moveset -- EraTwoHulkbusterMoves (every number a named constant there; the
		// damage numbers are placeholders for the user to tune). R Palm Repulsor / hold Palm Cannon, G Hammer Combo (a HOLD key: holding a
		// grabbed mob its tap pounds and its release throws) / Grab, Z Ground Pound / Missile Swarm, X Thruster Charge / Thruster Slam, V
		// Veronica Uplink (a pod charge, no energy) / Hydraulic Brace, C tap Chest Mega-Beam / hold Reactor Overload (a HOLD key with no kit
		// cooldown or energy -- both halves check and pay their own; Shift + hold C = Sentry Mode). The old comic ids (mk8_*) are gone.
		en(tap(EraTwoHulkbusterMoves.BEAM_ID, EraTwoHulkbusterMoves.BEAM_COOLDOWN_TICKS, EraTwoHulkbusterMoves.BEAM_DAMAGE, Items.BEACON), EraTwoHulkbusterMoves.BEAM_ENERGY);
		en(tap(EraTwoHulkbusterMoves.OVERLOAD_ID, EraTwoHulkbusterMoves.OVERLOAD_COOLDOWN_TICKS, 0f, Items.REDSTONE_BLOCK), EraTwoHulkbusterMoves.OVERLOAD_ENERGY);
		kit6("mark_8",
				key(en(tap(EraTwoHulkbusterMoves.PALM_ID, EraTwoHulkbusterMoves.PALM_COOLDOWN_TICKS, EraTwoHulkbusterMoves.PALM_DAMAGE, Items.GLOWSTONE_DUST), EraTwoHulkbusterMoves.PALM_ENERGY),
						en(hold(EraTwoHulkbusterMoves.CANNON_ID, EraTwoHulkbusterMoves.CANNON_COOLDOWN_TICKS, EraTwoHulkbusterMoves.CANNON_DAMAGE, Items.GLOWSTONE), EraTwoHulkbusterMoves.CANNON_ENERGY)),
				key(en(hold(EraTwoHulkbusterMoves.COMBO_ID, 0, EraTwoHulkbusterMoves.JAB_DAMAGE, Items.IRON_BLOCK), EraTwoHulkbusterMoves.COMBO_ENERGY),
						en(hold(EraTwoHulkbusterMoves.GRAB_ID, 0, EraTwoHulkbusterMoves.POUND_DAMAGE, Items.CHAIN), EraTwoHulkbusterMoves.GRAB_ENERGY)),
				key(en(tap(EraTwoHulkbusterMoves.CHARGE_ID, EraTwoHulkbusterMoves.CHARGE_COOLDOWN_TICKS, EraTwoHulkbusterMoves.CHARGE_DAMAGE, Items.FIREWORK_ROCKET), EraTwoHulkbusterMoves.CHARGE_ENERGY),
						en(tap(EraTwoHulkbusterMoves.SLAM_ID, EraTwoHulkbusterMoves.SLAM_COOLDOWN_TICKS, EraTwoHulkbusterMoves.SLAM_DAMAGE, Items.ANVIL), EraTwoHulkbusterMoves.SLAM_ENERGY)),
				key(en(tap(EraTwoHulkbusterMoves.POUND_ID, EraTwoHulkbusterMoves.GROUND_POUND_COOLDOWN_TICKS, EraTwoHulkbusterMoves.GROUND_POUND_DAMAGE, Items.CRACKED_STONE_BRICKS), EraTwoHulkbusterMoves.GROUND_POUND_ENERGY),
						en(tap(EraTwoHulkbusterMoves.MISSILES_ID, EraTwoHulkbusterMoves.MISSILE_COOLDOWN_TICKS, EraTwoHulkbusterMoves.MISSILE_DAMAGE, Items.TARGET), EraTwoHulkbusterMoves.MISSILE_ENERGY)),
				key(tap(EraTwoHulkbusterMoves.UPLINK_ID, EraTwoHulkbusterMoves.UPLINK_COOLDOWN_TICKS, 0f, Items.CHEST),
						en(tap(EraTwoHulkbusterMoves.BRACE_ID, EraTwoHulkbusterMoves.BRACE_COOLDOWN_TICKS, 0f, Items.PISTON), EraTwoHulkbusterMoves.BRACE_ENERGY)),
				reg(new Move(EraTwoHulkbusterMoves.C_ID, Input.HOLD, 0, 0f, Items.BEACON, EraTwoHulkbusterMoves.BEAM_ID))); // the C cell shows the beam cooldown
	}

	private IronManComicKit() {
	}

	/** The kit for this suit id, or null (every shipped suit has one). */
	public static Kit kit(String suitId) {
		return suitId == null ? null : KITS.get(suitId);
	}

	/** Every kit, in progression order. */
	public static java.util.Collection<Kit> all() {
		return KITS.values();
	}

	/** The move bound to {@code slot} (1..5) of {@code suitId}'s kit, tap or Shift; null if none. */
	public static Move move(String suitId, int slot, boolean shift) {
		Kit k = kit(suitId);
		Key key = k == null ? null : k.key(slot);
		return key == null ? null : key.get(shift);
	}

	public static Move byId(String moveId) {
		return BY_ID.get(moveId);
	}

	public static java.util.Collection<Move> allMoves() {
		return BY_ID.values();
	}

	/** 1..5 for a kit slot ability id, else 0. */
	public static int slotOf(String abilityId) {
		int i = SLOTS.indexOf(abilityId);
		return i < 0 ? 0 : i + 1;
	}

	public static boolean isKitSlot(String abilityId) {
		return slotOf(abilityId) > 0;
	}
}
