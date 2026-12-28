package com.projecthero.mod.ironman.suit;

import java.util.LinkedHashMap;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.flight.FlightSpeeds;
import com.projecthero.mod.ironman.ability.IronManAbilities;
import com.projecthero.mod.ironman.item.IronManItems;

/**
 * The registry of Iron Man suits. The first content pack ships Mark III, V, VII, XLII (42) and L (50)
 * -- the same reusable {@link IronManSuit} shape, so Mark I / II / IV / VI / VIII / Hulkbuster /
 * Silver Centurion / Stealth / War Machine / Iron Patriot / Superior / Rescue are each just a new
 * entry plus a recipe set later, never a new code path.
 *
 * <p>All five share the same six ability ids (spec section 30: "Do not duplicate entire systems") --
 * only the tuning numbers on each definition differ.
 */
public final class IronManSuits {
	private static final Map<String, IronManSuit> BY_ID = new LinkedHashMap<>();
	private static final Map<Integer, IronManSuit> BY_MARK = new LinkedHashMap<>();

	// =====================================================================================================================
	// v0.16.1 COMIC-ACCURATE REWORK (explicit user design). Nine marks in one linear progression:
	//   Mark 1 (grey iron) -> Mark 1 V2 (gold) -> Mark 2 (classic red and gold) -> Mark 3 (upgraded classic)
	//   -> Mark 4 HYDRO -> Mark 5 STEALTH -> Mark 6 SILVER CENTURION -> Mark 7 SPACE -> Mark 8 HULKBUSTER.
	// No suit energy any more: every move runs on its own cooldown, flight is unlimited (the Mark 1 hops and glides).
	// Integrity is the resource. v0.17.7 (user): one armour system for every suit -- no absorb share; you take each hit after
	// the suit's armour + Resistance and integrity drops by exactly what you took (the Hulkbuster's shield soaks every hit
	// itself instead); at 0 it is disabled.
	// Slots R/G/X/Z/V are the comic kit (IronManComicKit: tap / Shift per key); C store (Mark 8: Sentry Mode).
	// The models are placeholders: each suit still points at its existing geo / texture (Mark 1 V2 = mark_1's model with
	// a gold copy of its texture). Armour points / toughness live in IronManArmorMaterials.
	// =====================================================================================================================

	// v0.16.7 (user) ERA I -- THE GANTRY AGE (docs/IRONMAN_ERA1_PLAN.md): the first five suits below (Mk I Cave-Forged,
	// Mk II Golden Avenger, Mk III Classic, Mk IV Hydro, Mk V Stealth) have the plan's integrity / absorb / melee, a real
	// reactor again (energy(cap) + energyRegen(per s), IronManEnergy) and suit up / come off only in a Stark Gantry. The
	// Mk III, Mk IV and Mk V fly (v0.16.7 (user): the Hydro and the Stealth got real flight too, same 2/s, sprint 4/s drain);
	// the Mk I hops and the Mk II's X hover is a move. The later suits keep their mechanics.
	public static final IronManSuit MARK_1 = register(comicKit(IronManSuit.Builder.of("mark_1"), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C)
			.tech(0, 1)
			.maxIntegrity(600f) // v0.17.7 (user, one armour system): 600 (was 700; 4000 for a while in 0.17.7 testing)
			.resistance(1) // v0.17.7 (user): Resistance I with the full suit; no absorb -- integrity drops by exactly the damage you take
			.energy(600f, 0f)
			.energyRegen(1.0f)
			.noAutoFeed()
			.flamethrowerTuning(100f, 5f, 5f, 60, 0f, 8f) // G: 8 dmg/s + burning, overheats at 100
			.flightCruise(8.0) // the Shift+X glide's forward speed
			.noSprintFlight()
			.flight(0.75f, 0.055f)
			.repulsorTap(10.0f, 0f, 20)
			.unibeam(0f)
			.missiles(0, 0f, 0f)
			.strength(6.0f) // v0.17.7 (user): Mk I melee 6 -- bare punch 6, a weapon / tool its damage + 6 (MeleeBonus)
			.walkSpeed(-0.10)
			.fireImmune() // v0.17.7 (user): fire and lava do not hurt the Mk I (full suit), like the old Mark 1
			.noFlightLean()
			.noManualFlight() // no sustained flight: rocket-boot hops + glide only
			.scale(1.0f) // v0.16.7 (user): normal size (was 1.25) -- the Era I armour is thin
			.noHelmetNightVision()
			.waterMoveMultiplier(0.5) // heavy: sinks and wades slowly
			.targetScanRange(25.0)
			.suitUp(SuitUpType.MECHANICAL_REMOTE)
			.summon(SummonType.FLYING_SET)
			.build());

	/** v0.16.1: the Mark 1 rebuilt in gold -- made by upgrading a full Mark 1 at the Fabricator. */
	public static final IronManSuit MARK_1_V2 = register(comicKit(IronManSuit.Builder.of("mark_1_v2"), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C)
			.tech(0, 1)
			.maxIntegrity(700f) // v0.17.7 (user, one armour system): Era I Mk II Golden Avenger, 700 (was 850)
			.resistance(1) // v0.17.7 (user): Resistance I with the full suit
			.energy(800f, 0f)
			.energyRegen(1.5f)
			// v0.16.7 (user): auto-feeds you -- every suit but the Mk I does
			.flight(1.0f, 0.07f)
			.flightSpeeds(FlightSpeeds.IRON_MAN_MK2)
			.noManualFlight() // v0.16.7 (user): no sustained flight -- its X move is the 5 s boot-jet hover
			.repulsorTap(10.0f, 0f, 20)
			.unibeam(0f)
			.missiles(0, 0f, 0f)
			.strength(6.0f) // v0.17.7 (user): Mk II melee 6 -- bare punch 6, a weapon / tool its damage + 6 (MeleeBonus)
			.noHelmetNightVision()
			.altitudeCeiling(320.0)
			.ceilingFreeze() // the gold suit ices up in thin air
			.targetScanRange(30.0)
			.suitUp(SuitUpType.MECHANICAL_REMOTE)
			.summon(SummonType.FLYING_SET)
			.blueprint(IronManItems.MARK_1_V2_BLUEPRINT)
			.build());

	/** v0.16.1: the classic red and gold -- the Briefcase armour (the old Mark 5 suitcase system is its delivery now). */
	public static final IronManSuit MARK_2 = register(comicKit(IronManSuit.Builder.of("mark_2"), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C) // v0.16.7 (user): C = a kit key (Highlight); hold Shift+C folds
			.tech(0, 2)
			.maxIntegrity(1100f) // v0.17.7 (user, one armour system): Mk VI 1100 (was 1000, absorbed 30%)
			.resistance(1) // v0.17.7 (user): Resistance I with the full suit
			.energy(com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.ENERGY_CAPACITY, 0f) // v0.16.7 (user) Era II: an Arc Reactor Mk2
			// v0.17.7 (user) Mk VI moveset: faster regen (was 2.5) to feed the no-cooldown weapons
			.energyRegen(com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.ENERGY_REGEN_PER_SECOND)
			// v0.16.7 (user): auto-feeds you -- every suit but the Mk I does
			.targeting()
			.waterBreathing()
			// v0.17.7 (user) Mk VI moveset: ~25% faster than the Mk III (20 / 32 -> 25 / 40), quicker take-off and tighter turns
			// (acceleration 0.08 -> 0.11); the double-tap-sprint Flight Boost is x1.6 on top (EraTwoMk6Moves)
			.flight(1.0f, com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.FLIGHT_ACCELERATION)
			.flightSpeeds(FlightSpeeds.IRON_MAN_MK6)
			// R: tap = quick repulsor, hold 1 s = charged (the shared repulsor slot code), Shift = dash
			.repulsorTap(11.0f, 0f, 16)
			.repulsorCharged(20.0f, 0f, 50, 20)
			.dash(16.0f, 0f, 160)
			.unibeam(20.0f)
			.missiles(0, 0f, 0f)
			.strength(com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.MELEE) // v0.17.7 (user): Mk VI melee 8 -- bare punch 8, a weapon / tool its damage + 8 (MeleeBonus)
			.altitudeCeiling(320.0)
			.ceilingFreeze()
			.targetScanRange(40.0)
			// v0.17.7 (user): the old briefcase is gone (the Mk VI's Suitcase is the attache fold now) -- called and put on like the
			// other Era II suits
			.suitUp(SuitUpType.MECHANICAL_REMOTE)
			.summon(SummonType.FLYING_SET)
			.blueprint(IronManItems.MARK_2_BLUEPRINT)
			.build());

	public static final IronManSuit MARK_III = register(comicKit(IronManSuit.Builder.of("mark_iii"), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C)
			.tech(1, 3)
			.maxIntegrity(900f) // v0.17.7 (user, one armour system): 900 (was 1400)
			.resistance(1) // v0.17.7 (user): Resistance I with the full suit
			.energy(1200f, 0f)
			.energyRegen(2.0f)
			.waterBreathing()
			.targeting()
			.flight(1.0f, 0.08f)
			.flightSpeeds(FlightSpeeds.IRON_MAN_MK3)
			.repulsorTap(14.0f, 0f, 10)
			.repulsorCharged(22.0f, 0f, 50, 20)
			.dash(19.0f, 0f, 160)
			.unibeam(20.0f)
			.missiles(4, 20.0f, 0f)
			.strength(7.0f) // v0.17.7 (user): Mk III melee 7 -- bare punch 7, a weapon / tool its damage + 7 (MeleeBonus)
			.altitudeCeiling(320.0)
			.targetScanRange(70.0)
			.suitUp(SuitUpType.MECHANICAL_REMOTE)
			.summon(SummonType.FLYING_SET)
			.blueprint(IronManItems.MARK_III_BLUEPRINT)
			.build());

	/** v0.16.1: the HYDRO armour -- slow in the air, three times as fast underwater, and its kit hits harder there. */
	public static final IronManSuit MARK_4 = register(comicKit(IronManSuit.Builder.of("mark_4"), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C)
			.tech(0, 4)
			.maxIntegrity(1000f) // v0.17.7 (user, one armour system): Era I Mk IV Hydro 1000 (was 1600, absorbed 40%)
			.resistance(1) // v0.17.7 (user): Resistance I with the full suit
			.energy(1200f, 0f)
			.energyRegen(2.0f)
			.waterBreathing()
			.targeting()
			.hydro()
			.flight(1.0f, 0.08f)
			.flightSpeeds(FlightSpeeds.IRON_MAN_MK4)
			// v0.16.7 (user): real flight now (was .noManualFlight()) -- water-jet propulsors in water (IronManFlightFxClient)
			.repulsorTap(14.0f, 0f, 10)
			.unibeam(20.0f)
			.missiles(0, 0f, 0f)
			.strength(6.0f) // v0.17.7 (user): Mk IV melee 6 -- bare punch 6, a weapon / tool its damage + 6 (MeleeBonus)
			.altitudeCeiling(320.0)
			.targetScanRange(70.0)
			.suitUp(SuitUpType.MECHANICAL_REMOTE)
			.summon(SummonType.FLYING_SET)
			.blueprint(IronManItems.MARK_4_BLUEPRINT)
			.build());

	/** v0.16.1: the STEALTH armour -- silent, sculk-proof, built for the unaware target. No briefcase any more. */
	public static final IronManSuit MARK_V = register(comicKit(IronManSuit.Builder.of("mark_v"), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C)
			.tech(2, 5)
			.maxIntegrity(800f) // v0.17.7 (user, one armour system): Era I Mk V Stealth 800 (was 500, absorbed 15%)
			.resistance(1) // v0.17.7 (user): Resistance I with the full suit
			.energy(1000f, 0f)
			.energyRegen(2.5f)
			.waterBreathing()
			.targeting()
			.stealth()
			.flight(1.0f, 0.08f)
			.flightSpeeds(FlightSpeeds.IRON_MAN_MK5)
			// v0.16.7 (user): real flight now (was .noManualFlight() + the Shift+X Silent Glide) -- near-silent clear air jets
			.repulsorTap(14.0f, 0f, 10)
			.unibeam(18.0f)
			.missiles(0, 0f, 0f)
			.strength(6.0f) // v0.17.7 (user): Mk V melee 6 -- bare punch 6, a weapon / tool its damage + 6 (MeleeBonus)
			.altitudeCeiling(320.0)
			.targetScanRange(60.0)
			.suitUp(SuitUpType.MECHANICAL_REMOTE)
			.summon(SummonType.FLYING_SET)
			.blueprint(IronManItems.MARK_V_BLUEPRINT)
			.build());

	/** v0.16.1: the SILVER CENTURION -- Resistance I and a slow out-of-combat self-repair. */
	public static final IronManSuit MARK_6 = register(comicKit(IronManSuit.Builder.of("mark_6"), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C) // v0.16.7 (user): C = Energy Shield
			.tech(0, 6)
			.maxIntegrity(1300f) // v0.17.7 (user, one armour system): Mk VII Centurion 1300 (was 2200, absorbed 45%); Energy Absorption still halves energy hits first
			.energy(1800f, 0f) // v0.16.7 (user) Era II reactor
			.energyRegen(2.5f)
			.selfRepair(8.0f)
			.waterBreathing()
			.resistance(1) // Resistance I with the full suit (v0.17.7: was the chestplate alone)
			.targeting()
			.coloredGlow()
			.flight(1.7f, 0.14f)
			.flightSpeeds(FlightSpeeds.IRON_MAN_MK7)
			.repulsorTap(17.0f, 0f, 10)
			.unibeam(24.0f)
			.missiles(0, 0f, 0f)
			.strength(9.0f) // v0.17.7 (user): Mk VII melee 9 -- bare punch 9, a weapon / tool its damage + 9 (MeleeBonus)
			.fullBodyShield()
			.altitudeCeiling(320.0)
			.targetScanRange(70.0)
			.suitUp(SuitUpType.MECHANICAL_REMOTE)
			.summon(SummonType.FLYING_SET)
			.blueprint(IronManItems.MARK_6_BLUEPRINT)
			.build());

	/** v0.16.1: the SPACE armour -- the fastest flier, no altitude ceiling, fire / lava / freeze proof; keeps the orbital
	 *  pod and the Colantotte Bracelets. Self-repairs faster than the Centurion. */
	public static final IronManSuit MARK_VII = register(comicKit(IronManSuit.Builder.of("mark_vii"), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C) // v0.16.7 (user): C = Zero-G Field
			.tech(3, 7)
			.maxIntegrity(1400f) // v0.17.7 (user, one armour system): Mk VIII Space 1400 (was 2600, absorbed 50%)
			.resistance(1) // v0.17.7 (user): Resistance I with the full suit
			.energy(1600f, 0f) // v0.16.7 (user) Era II reactor
			.energyRegen(2.5f)
			.selfRepair(15.0f)
			.waterBreathing()
			.targeting()
			.coloredGlow()
			.hazardImmune()
			.flight(1.7f, 0.14f)
			.flightSpeeds(FlightSpeeds.IRON_MAN_MK8)
			.repulsorTap(20.0f, 0f, 10)
			.unibeam(28.0f)
			.missiles(0, 0f, 0f)
			.strength(7.0f) // v0.17.7 (user): Mk VIII melee 7 -- bare punch 7, a weapon / tool its damage + 7 (MeleeBonus)
			.fullBodyShield()
			.targetScanRange(80.0)
			.suitUp(SuitUpType.REMOTE_AUTOMATED)
			.summon(SummonType.TRACKING_POD)
			.blueprint(IronManItems.MARK_VII_BLUEPRINT)
			.build());

	/**
	 * v0.16.7 (user) Era II stage 1: the Mk IX INFERNO -- the Nether suit. Charcoal plate, bronze trim, heat-sink fins;
	 * fire and lava immunity while the full suit is worn and an orange jet. Flies like the Mk VIII Space; integrity /
	 * absorb sit between the Mk VIII and the Hulkbuster. v0.16.7 (user): a real reactor now (1700, the Era I rules) on top of its heat sink. v0.16.7 (user) Era II stage 3: its kit
	 * v0.17.7 (user-approved): its own moveset ({@code EraTwoMk9Moves}): Fire Blast / Inferno Stream, Magma Fist / Molten Lash, Magma
	 * Bomb / Hellfire Nova, Afterburner / Eruption Leap, Thermal Siphon / Heat Dump, hold C Reactor Overload; the Heat bar / White-Hot,
	 * Lava Diving and the Heat Shield.
	 */
	public static final IronManSuit MARK_9 = register(comicKit(IronManSuit.Builder.of("mark_9"), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C) // v0.17.7 (user): C = hold Reactor Overload
			.tech(4, 9)
			.maxIntegrity(1500f) // v0.17.7 (user, one armour system): Mk IX Inferno 1500 (was 3200, absorbed 55%); keeps its fire immunity
			.resistance(2) // v0.17.7 (user): Resistance II with the full suit -- the only suit with II
			.energy(1700f, 0f) // v0.16.7 (user) Era II reactor
			.energyRegen(2.5f)
			.selfRepair(12.0f)
			.waterBreathing()
			.targeting()
			.coloredGlow()
			.fireImmune()
			.flight(1.7f, 0.14f)
			.flightSpeeds(FlightSpeeds.IRON_MAN_MK9)
			.repulsorTap(21.0f, 0f, 10)
			.unibeam(30.0f)
			.missiles(0, 0f, 0f)
			.strength(7.0f) // v0.17.7 (user): Mk IX melee 7 -- bare punch 7, a weapon / tool its damage + 7 (MeleeBonus)
			.fullBodyShield()
			.altitudeCeiling(320.0)
			.targetScanRange(80.0)
			.suitUp(SuitUpType.MECHANICAL_REMOTE)
			.summon(SummonType.FLYING_SET)
			.blueprint(IronManItems.MARK_9_BLUEPRINT)
			.build());

	/** v0.16.1: the HULKBUSTER -- about 3 blocks tall (x1.45), heavy jet flight (v0.17.7: 15 / 25 b/s), knockback immune, never self-repairs (its
	 *  Replacement Pod is the field fix). v0.16.7 (user): C is a kit key -- tap = Hydraulic Brace, hold 1 s = Sentry Mode. */
	public static final IronManSuit MARK_8 = register(comicKit(IronManSuit.Builder.of("mark_8"), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C)
			.tech(3, 8)
			.maxIntegrity(1500f) // v0.17.7 (user: "increase armour integrity to 1.5k"): 1500; before that (user-approved balance: on par with a 50%-rage Hulk): 1000 (was 2500, 4500 before that); no Resistance
			// v0.16.7 (user): the suit takes every hit, not its pilot (HulkbusterShield) -- the one exception to "you take the hit"
			.energy(1200f, 0f) // v0.17.7 (user-approved balance: on par with a 50%-rage Hulk): 1200 (was 2500)
			.energyRegen(2.5f)
			.waterBreathing()
			.targeting()
			.coloredGlow()
			.hulkbuster()
			.flight(1.0f, 0.06f)
			.flightSpeeds(FlightSpeeds.IRON_MAN_HULKBUSTER)
			.noFlightLean()
			.repulsorTap(24.0f, 0f, 10)
			.unibeam(30.0f)
			.missiles(0, 0f, 0f)
			.strength(24.0f) // v0.17.7 (user): S tier melee (21-28) -- bare punch 24, a weapon / tool its damage + 24 (MeleeBonus); was 15
			.scale(1.45f)
			.altitudeCeiling(320.0)
			.targetScanRange(80.0)
			.suitUp(SuitUpType.MECHANICAL_REMOTE)
			.summon(SummonType.FLYING_SET)
			.blueprint(IronManItems.MARK_8_BLUEPRINT)
			.build());

	// v0.18.11 Era III (the Sentry Age): built from their EraThree rows, on the Mk IX's frame (remote suit-up, reactor, targeting)
	static {
		for (String id : EraThree.SUITS) {
			EraThree.Def d = EraThree.def(id);
			IronManSuit.Builder own = comicKit(IronManSuit.Builder.of(id), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C);
			if (EraThree.WRAITH.equals(id)) {
				own.stealth(); // silent steps, jets and landings; sculk hears nothing
			} else if (EraThree.STARBOUND.equals(id)) {
				own.hazardImmune(); // vacuum cold and re-entry heat
			} else if (EraThree.HULKBUSTER.equals(id)) {
				own.scale(EraThree.HULKBUSTER_SCALE).noFlightLean();
			}
			register(own
					.tech(d.tech(), d.mark())
					.maxIntegrity(d.integrity())
					.resistance(d.resistance())
					.energy(d.energy(), 0f)
					.energyRegen(d.regen())
					.selfRepair(EraThree.HULKBUSTER.equals(id) ? 0f : 12.0f) // a Hulkbuster never mends itself (user)
					.waterBreathing()
					.targeting()
					.coloredGlow()
					.flight(EraThree.HULKBUSTER.equals(id) ? 1.1f : 1.7f, EraThree.HULKBUSTER.equals(id) ? 0.07f : 0.14f)
					.flightSpeeds(FlightSpeeds.ironMan(id))
					.repulsorTap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(id).repulsor(), 0f, 10)
					.unibeam(30.0f)
					.missiles(0, 0f, 0f)
					.strength(d.melee())
					.fullBodyShield()
					.altitudeCeiling(EraThree.STARBOUND.equals(id) ? 0.0 : 320.0) // the Starbound has no height limit
					.targetScanRange(80.0)
					.suitUp(SuitUpType.MECHANICAL_REMOTE)
					.summon(SummonType.FLYING_SET)
					.blueprint(IronManItems.blueprintFor(id))
					.build());
		}
	}

	// v0.18.11 Era IV (nanotech): built from their EraFour rows; "integrity" is the suit's nanites (nanite.Nanites)
	static {
		for (String id : EraFour.SUITS) {
			EraFour.Def d = EraFour.def(id);
			register(comicKit(IronManSuit.Builder.of(id), com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_C)
					.tech(d.tech(), d.mark())
					.maxIntegrity(d.nanites())
					.resistance(EraFour.RESISTANCE)
					.energy(d.energy(), 0f)
					.energyRegen(d.regen())
					.waterBreathing()
					.targeting()
					.coloredGlow()
					.flight(1.7f, 0.14f)
					.flightSpeeds(FlightSpeeds.ironMan(id))
					.repulsorTap(com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(id).repulsor(), 0f, 10)
					.unibeam(30.0f)
					.missiles(0, 0f, 0f)
					.strength(d.melee())
					.fullBodyShield()
					.altitudeCeiling(320.0)
					.targetScanRange(80.0)
					.suitUp(SuitUpType.MECHANICAL_REMOTE)
					.summon(SummonType.FLYING_SET)
					.blueprint(IronManItems.blueprintFor(id))
					.build());
		}
	}

	/** v0.16.1: R / G / X / Z / V = the comic kit's five keys, C = {@code slotC}. */
	private static IronManSuit.Builder comicKit(IronManSuit.Builder b, String slotC) {
		return b.abilities(com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_R, com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_G,
				com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_X, com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_Z,
				com.projecthero.mod.ironman.ability.IronManComicKit.SLOT_V, slotC);
	}

	// "changes 17": Mark XLII (mark_42) and Mark L (mark_50) are removed from the game for now -- their
	// suit definitions, armour items, blueprints, recipes and creative-tab entries are all gone. The
	// technology tree tops out at Mark VII (tech 3).

	private IronManSuits() {
	}

	public static void initialize() {
		ProjectHeroMod.LOGGER.info("[ProjectHero] registered {} Iron Man suits", BY_ID.size());
	}

	public static IronManSuit byId(String id) {
		return BY_ID.get(id);
	}

	public static IronManSuit byMark(int markNumber) {
		return BY_MARK.get(markNumber);
	}

	public static java.util.Collection<IronManSuit> all() {
		return BY_ID.values();
	}

	private static IronManSuit register(IronManSuit suit) {
		BY_ID.put(suit.id(), suit);
		BY_MARK.putIfAbsent(suit.markNumber(), suit); // v0.16.1: the Mark 1 V2 shares mark number 1 with the Mark 1
		return suit;
	}
}
