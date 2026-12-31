package com.projecthero.mod.flight;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.beastboy.BeastForm;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.saiyan.SaiyanForm;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 (user: "every flight to work the same which is cruise flight, sprint flight and boosted flight"): the speed of every
 * flight in the mod, in blocks a second: cruise / sprint / boost, and the colour of its boost trail. The only place these numbers
 * live. The boost is a double press of the sprint key while sprint-flying ({@link FlightBoost}).
 *
 * <p>Kept out on purpose: held thrusts (Buzzshock, Feedback, Explosion Propulsion), glides, rides, the Repulsor Boots, the magnetic
 * hover, the Mk I, the Mk IV's underwater Hydro flight and Jetray's Supersonic Flight. They have no boost.
 */
public enum FlightSpeeds {
	SILVER_SURFER(20, 110, 150, 0xDCE6F0),

	KRYPTONIAN(20, 65, 100, 0xE23B3B),
	SENTRY(20, 65, 100, 0xFFD84A),
	NOVA(20, 65, 100, 0xF2C230),
	SHAZAM(20, 65, 100, 0xFFE566),
	JETRAY(20, 65, 100, 0x4CFF6A),

	/** v0.18.11: with an empty Momentum bar; a full one adds 30%. Superman stays the faster. */
	VILTRUMITE(20, 55, 75, 0xE6E0DA),

	THOR(18, 55, 80, 0x9FD8FF),
	GREEN_LANTERN(18, 55, 80, 0x35F075),
	ADAM_WARLOCK(18, 55, 80, 0xFFC040),
	FLIGHT_POWER(18, 55, 80, 0xF4F8FC),
	/** Ryuko's 8-second dragon form (it flew 29 / 58 before: this is the closest group). */
	RYUKO_DRAGON(18, 55, 80, 0xE04040),

	VISION(17, 45, 65, 0xFFD24A),
	STARFIRE(17, 45, 65, 0x5CFF5C),
	DOCTOR_FATE(17, 45, 65, 0xFFD860),
	/** v0.18.11: Doom's Armour. */
	DOOM_ARMOUR(17, 45, 65, 0x3CFF6A),
	MAX_STEEL(17, 45, 65, 0x2F8CFF),
	BLUE_BEETLE(17, 45, 65, 0x3FA0FF),
	ROGUE(17, 45, 65, 0xF2C230),
	/** v0.18.7 Asta: Black Asta (both wings) and Devil Union. */
	ASTA_BLACK(17, 42, 60, 0x2A2530),
	ASTA_UNION(17, 50, 74, 0xD01E2E),

	FALCON(16, 36, 50, 0xFF6A3C),
	CYBORG(16, 36, 50, 0x66D0FF),
	RAVEN(16, 36, 50, 0x7A5CD0),
	HAWK_MOTH(16, 36, 50, 0xB060FF),
	HEATBLAST(16, 36, 50, 0xFF8A20),
	STINKFLY(16, 36, 50, 0x9ACB3A),
	BIG_CHILL(16, 36, 50, 0xA8E8FF),
	GHOSTFREAK(16, 36, 50, 0xB9B0D0),
	BEAST_BOY_WINGS(16, 36, 50, 0x5CD65C),
	/** Anyone but Thor wielding Mjolnir or Stormbreaker. */
	WORTHY(16, 36, 50, 0x9FD8FF),
	/** Wind, Telekinesis, Magnetism, and the short rock, fire, ice and water flights. */
	MUTATION(16, 36, 50, 0xE0ECF4),
	HELLFLAME(16, 36, 50, 0x50A8FF),
	QUEEN_BEE(16, 36, 50, 0xFFD23C),

	UNDEAD(15, 25, 35, 0xA01414),
	/** Undead as just a head: no body left to burn. */
	UNDEAD_HEAD(15, 25, 25, 0xA01414),

	BEAST_BOY_SMALL(15, 20, 25, 0x5CD65C),

	IRON_MAN_MK2(15, 25, 35, 0x9FE8FF),
	IRON_MAN_MK3(16, 36, 50, 0x9FE8FF),
	IRON_MAN_MK4(15, 25, 35, 0x9FE8FF),
	IRON_MAN_MK5(16, 36, 50, 0x9FE8FF),
	IRON_MAN_MK6(17, 45, 65, 0x9FE8FF),
	IRON_MAN_MK7(17, 40, 58, 0xFFB060),
	IRON_MAN_MK8(20, 60, 120, 0xBFE8FF),
	IRON_MAN_MK9(17, 45, 65, 0xFF8A3C),
	IRON_MAN_HULKBUSTER(15, 25, 35, 0x9FE8FF),
	IRON_MAN_MK11(17, 36, 52, 0x9FE8FF), // v0.18.11 Sentinel: the slowest of Era III
	IRON_MAN_MK12(20, 52, 75, 0xB59CFF), // Wraith
	IRON_MAN_MK14(20, 58, 90, 0x9FC4FF), // Starbound: the fastest of Era III
	IRON_MAN_MK15(20, 52, 75, 0xFFD24A), // Legion Command
	IRON_MAN_MK16(20, 54, 78, 0xFF8C2E), // Extremis
	IRON_MAN_MK17(20, 56, 80, 0x7FE4FF), // Bleeding Edge (the Booster Pack doubles it)
	IRON_MAN_MK18(20, 57, 81, 0xE4F4FF), // Endo-Sym
	IRON_MAN_MK19(20, 58, 83, 0x35E8FF), // Model Prime (a quarter more in the Space form)
	IRON_MAN_MK20(20, 60, 86, 0xFFD020), // Godkiller
	IRON_MAN_HULKBUSTER_2(15, 27, 38, 0x9FE8FF), // Hulkbuster V2: heavy, a little quicker than Hulkbuster I

	SAIYAN_BASE(15, 45, 65, 0xEFF4FF),
	SAIYAN_KAIOKEN_1(15, 47, 68, 0xFF5A4A),
	SAIYAN_KAIOKEN_2(15, 49, 71, 0xFF3A2E),
	SAIYAN_KAIOKEN_3(15, 51, 74, 0xFF1E1E),
	SAIYAN_SSJ(15, 49, 71, 0xFFE066),
	SAIYAN_SSJ_FULL(15, 50, 74, 0xFFEE9A),
	SAIYAN_SSJ2(15, 53, 78, 0xFFE566),
	SAIYAN_SSJ3(15, 56, 84, 0xFFD84A),
	SAIYAN_SSJ4(15, 59, 89, 0xFF4A32),
	SAIYAN_SSG(15, 62, 94, 0xFF5A46),
	SAIYAN_UI_SIGN(15, 63, 96, 0xC8DCFF),
	SAIYAN_SSB(15, 65, 100, 0x5AD2FF),
	SAIYAN_SSB_KAIOKEN(15, 68, 105, 0xFF3A3A),
	SAIYAN_MASTERED_UI(15, 70, 110, 0xE8F0FF);

	public final double cruise, sprint, boost;
	/** RGB of the boost trail. */
	public final int color;

	FlightSpeeds(double cruise, double sprint, double boost, int color) {
		this.cruise = cruise;
		this.sprint = sprint;
		this.boost = boost;
		this.color = color;
	}

	/** Blocks a second. */
	public double bps(boolean sprinting, boolean boosting) {
		return !sprinting ? cruise : boosting ? boost : sprint;
	}

	/**
	 * Blocks a second with a short burst (Mercury Burst, Afterburner, Streamline) running: a burst lifts cruise and sprint and never
	 * stacks on the boost. The faster of the two wins.
	 */
	public double bps(boolean sprinting, boolean boosting, double burst) {
		double plain = (sprinting ? sprint : cruise) * burst;
		return sprinting && boosting ? Math.max(boost, plain) : plain;
	}

	public static FlightSpeeds saiyan(SaiyanForm form) {
		return switch (form) {
			case KAIOKEN_1 -> SAIYAN_KAIOKEN_1;
			case KAIOKEN_2 -> SAIYAN_KAIOKEN_2;
			case KAIOKEN_3, KAIOKEN_10, KAIOKEN_20 -> SAIYAN_KAIOKEN_3; // v0.18.5: the higher steps fly like x4
			case SSJ -> SAIYAN_SSJ;
			case SSJ_FULL -> SAIYAN_SSJ_FULL;
			case SSJ2 -> SAIYAN_SSJ2;
			case SSJ3 -> SAIYAN_SSJ3;
			case SSJ4 -> SAIYAN_SSJ4;
			case SSG -> SAIYAN_SSG;
			case SSB -> SAIYAN_SSB;
			case SSB_KAIOKEN -> SAIYAN_SSB_KAIOKEN;
			case UI_SIGN -> SAIYAN_UI_SIGN;
			case MASTERED_UI -> SAIYAN_MASTERED_UI;
			case SSB_EVOLVED -> SAIYAN_SSB_KAIOKEN; // v0.18.7 Vegeta path: flies like Blue Kaioken
			case ULTRA_EGO -> SAIYAN_MASTERED_UI;
			default -> SAIYAN_BASE; // the Great Apes don't fly
		};
	}

	/** By suit id (the ids are older than the Mark numbers), or null for a suit that never sprint-flies (the Mk I). */
	public static FlightSpeeds ironMan(String suitId) {
		return switch (suitId == null ? "" : suitId) {
			case "mark_1_v2" -> IRON_MAN_MK2;
			case "mark_iii" -> IRON_MAN_MK3;
			case "mark_4" -> IRON_MAN_MK4;
			case "mark_v" -> IRON_MAN_MK5;
			case "mark_2" -> IRON_MAN_MK6;
			case "mark_6" -> IRON_MAN_MK7;
			case "mark_vii" -> IRON_MAN_MK8;
			case "mark_9" -> IRON_MAN_MK9;
			case "mark_8" -> IRON_MAN_HULKBUSTER;
			case "mark_11" -> IRON_MAN_MK11; // v0.18.11 Era III
			case "mark_12" -> IRON_MAN_MK12;
			case "mark_14" -> IRON_MAN_MK14;
			case "mark_15" -> IRON_MAN_MK15;
			case "hulkbuster_2" -> IRON_MAN_HULKBUSTER_2;
			case "mark_16" -> IRON_MAN_MK16; // v0.18.11 Era IV
			case "mark_17" -> IRON_MAN_MK17;
			case "mark_18" -> IRON_MAN_MK18;
			case "mark_19" -> IRON_MAN_MK19;
			case "mark_20" -> IRON_MAN_MK20;
			default -> null;
		};
	}

	/** Null for a form without wings. */
	public static FlightSpeeds beastBoy(BeastForm form) {
		return switch (form) {
			case HAWK, PTERODACTYL -> BEAST_BOY_WINGS;
			case BAT, FLY -> BEAST_BOY_SMALL;
			default -> null;
		};
	}

	/**
	 * The flight this player is flying right now, or null (on foot, a creative flight, a glide, a held thrust). Works on both sides, in
	 * the order of {@code client.flight.DirectionalFlight#tune}.
	 */
	/** v0.18.7 Asta's flight by form. */
	public static FlightSpeeds asta(Player p) {
		return com.projecthero.mod.asta.Asta.inUnion(p) ? ASTA_UNION : ASTA_BLACK;
	}

	public static FlightSpeeds of(Player p) {
		// Density's Phase borrows the vanilla flight flags; on top of a real flight that flight goes on (v0.18.11, PhaseFlight)
		return p != null && com.projecthero.mod.hero.power.p18.DensityManipulationHandlers.phasing(p) && !PhaseFlight.active(p) ? null : own(p);
	}

	/** The flight {@code p} is really on, Density's Phase or not. */
	static FlightSpeeds own(Player p) {
		if (p == null || p.isPassenger() || p.isSpectator() || p.isFallFlying()) {
			return null;
		}
		if (!p.getAbilities().flying) {
			return com.projecthero.mod.quirk.hellflame.Hellflame.flying(p) ? HELLFLAME : null; // the one flight without the flying flag
		}
		ExperimentalState st = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (com.projecthero.mod.hero.power.p05.GeokinesisHandlers.earthSwimming(p)
				|| st != null && st.resources.getOrDefault("power_15_invisibility_light_manipulation/sparkling", 0f) > 0.5f) {
			return null;
		}
		if (p.getAttachedOrElse(ModAttachments.GREEN_LANTERN_FLYING, false)) {
			return GREEN_LANTERN;
		}
		if (com.projecthero.mod.beastboy.BeastBoy.isFlying(p)) {
			return beastBoy(com.projecthero.mod.beastboy.BeastBoy.form(p));
		}
		if (com.projecthero.mod.kryptonian.Kryptonian.isFlying(p)) {
			return KRYPTONIAN;
		}
		if (com.projecthero.mod.viltrumitepower.ViltrumitePower.isFlying(p)) {
			return VILTRUMITE;
		}
		if (com.projecthero.mod.doomarmour.DoomArmour.flying(p)) {
			return DOOM_ARMOUR;
		}
		if (com.projecthero.mod.doctorfate.DoctorFate.isFlying(p)) {
			return DOCTOR_FATE;
		}
		if (com.projecthero.mod.vision.Vision.isFlying(p)) {
			return VISION;
		}
		if (com.projecthero.mod.rogue.Rogue.isFlying(p)) {
			return com.projecthero.mod.rogue.RogueMoves.carriesHerself(p) ? null : ROGUE; // her Meteor Slam and Power Dive steer themselves
		}
		if (com.projecthero.mod.adamwarlock.AdamWarlock.isFlying(p)) {
			return ADAM_WARLOCK;
		}
		if (com.projecthero.mod.asta.Asta.isFlying(p)) {
			return asta(p);
		}
		if (com.projecthero.mod.saiyan.Saiyan.isFlying(p)) {
			return saiyan(com.projecthero.mod.saiyan.Saiyan.form(p));
		}
		if (com.projecthero.mod.starfire.Starfire.isFlying(p)) {
			return STARFIRE;
		}
		if (com.projecthero.mod.raven.Raven.meditating(p)) {
			return null;
		}
		if (com.projecthero.mod.raven.Raven.isFlying(p)) {
			return RAVEN;
		}
		if (com.projecthero.mod.sentry.Sentry.selfFlying(p)) {
			return SENTRY;
		}
		if (com.projecthero.mod.shazam.Shazam.isFlying(p)) {
			return SHAZAM;
		}
		if (com.projecthero.mod.undead.UndeadFlight.isFlying(p)) {
			return com.projecthero.mod.undead.UndeadFlight.justHead(p) ? UNDEAD_HEAD : UNDEAD;
		}
		if (com.projecthero.mod.nova.Nova.isFlying(p)) {
			return NOVA;
		}
		if (com.projecthero.mod.falcon.Falcon.flying(p)) {
			return FALCON;
		}
		if (com.projecthero.mod.silversurfer.SilverSurfer.surfing(p)) {
			return SILVER_SURFER;
		}
		if (com.projecthero.mod.cyborg.Cyborg.flying(p)) {
			return CYBORG;
		}
		if (com.projecthero.mod.bluebeetle.BlueBeetle.flying(p)) {
			return BLUE_BEETLE;
		}
		if (com.projecthero.mod.omnitrix.alien.buzzshock.BuzzshockKit.holdFlying(p) || com.projecthero.mod.omnitrix.alien.feedback.FeedbackKit.holdFlying(p)
				|| com.projecthero.mod.omnitrix.alien.jetray.JetrayKit.supersonic(p) || com.projecthero.mod.omnitrix.alien.jetray.JetrayKit.supersonicCharging(p)) {
			return null;
		}
		if (!p.getAbilities().instabuild) {
			FlightSpeeds winged = winged(p);
			if (winged != null) {
				return winged;
			}
		}
		if (p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)) {
			return ironManFlight(p);
		}
		if (p.getAttachedOrElse(ModAttachments.REPULSOR_BOOTS_FLYING, false)) {
			return null;
		}
		if (com.projecthero.mod.worthy.WorthyFlight.isFlying(p)) {
			return WORTHY;
		}
		if (p.getAttachedOrElse(ModAttachments.FLYING, false)) {
			return THOR;
		}
		if (p.getAttachedOrElse(ModAttachments.MAX_STEEL_FLYING, false)) {
			return MAX_STEEL;
		}
		if (p.getAttachedOrElse(ModAttachments.HERO_FLYING, false)) {
			return st != null && st.ownedPowers.contains("power_03_flight") ? FLIGHT_POWER : MUTATION;
		}
		return null;
	}

	/** The winged flights that creative flight overrides: Hawk Moth, Ryuko, Queen Bee and the Omnitrix's fliers. */
	public static FlightSpeeds winged(Player p) {
		if (com.projecthero.mod.miraculous.hawkmoth.HawkMothKit.flying(p)) {
			return HAWK_MOTH;
		}
		if (com.projecthero.mod.miraculous.ryuko.Ryuko.inForm(p)) {
			return RYUKO_DRAGON;
		}
		if (com.projecthero.mod.miraculous.queenbee.QueenBee.copter(p)) {
			return QUEEN_BEE;
		}
		return switch (com.projecthero.mod.omnitrix.Omnitrix.active(p)) {
			case "heatblast" -> HEATBLAST;
			case "stinkfly" -> STINKFLY;
			case "jetray" -> JETRAY;
			case "big_chill" -> BIG_CHILL;
			case "ghostfreak" -> GHOSTFREAK;
			case "upgrade" -> com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits.pilotFlight(p); // v0.18.11: as an empty Iron Man suit
			default -> null;
		};
	}

	private static FlightSpeeds ironManFlight(Player p) {
		IronManSuit suit = p.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof IronManArmorItem piece ? IronManSuits.byId(piece.suitId()) : com.projecthero.mod.ironman.suit.SuitParts.jetSuit(p);
		if (suit == null || !suit.sprintFlight() || !(p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof IronManArmorItem)) {
			return null; // boots alone never sprint-fly
		}
		if ("mark_4".equals(suit.id()) && p.isInWater()) {
			return null; // the Hydro flight has its own speeds and its own boost
		}
		return ironMan(suit.id());
	}
}
