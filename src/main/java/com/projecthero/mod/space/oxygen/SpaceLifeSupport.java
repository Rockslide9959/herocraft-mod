package com.projecthero.mod.space.oxygen;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;

import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 space travel (SPACE_DESIGN section 4): who can breathe without air. The audit of every power and suit (2026-11-30):
 *
 * <pre>
 *   immune (no oxygen use at all)
 *     Iron Man, any Era II suit sealed (full suit, faceplate shut): Mk VI, Mk VII, Mk VIII Space, Mk IX, Hulkbuster I
 *     Kryptonian, Nova, Green Lantern (the ring's aura), Silver Surfer, a Symbiote host, Thor (the Power of Thor),
 *     Cyborg, Blue Beetle (armour deployed), Ghost Rider (transformed), Vision, Starfire, Sentry, Shazam (transformed),
 *     Doctor Fate, Adam Warlock (v0.18.8), and the Omnitrix aliens Alien X, Way Big, Chromastone, Diamondhead, Ghostfreak, Upgrade,
 *     Big Chill
 *   immune while it lasts (v0.18.8; the HUD says "Absorbed")
 *     Rogue, holding (borrowed and not run out, or kept as a psyche) a stolen power that is itself vacuum-proof:
 *     {@link #ROGUE_SPACE_STEALS}. Tech powers (Cyborg, Blue Beetle, the Omnitrix) can't be stolen, so they are not on it.
 *   a sealed cabin (v0.18.8, SpaceOxygen.registerCabin; the HUD says "Zord cabin")
 *     a Dino Charge Ranger riding their own Zord, and anyone aboard the Megazord (pilot or crew)
 *   limited reserve (60 s, refills in breathable air, shown on the HUD)
 *     Iron Man Era I suits sealed: Mk I, Mk II, Mk III, Mk IV Hydro, Mk V
 *   not immune (need a Space Helmet + Oxygen Tank)
 *     Hulk, Wolverine, Spider-Man, Punisher, Super Soldier, All Might, Moon Knight, Titan Shifter, Black Panther, Undead, Spin,
 *     Raven, Beast Boy, Saiyan, the Speed Force speedster, Star Platinum, every Miraculous, every Quirk, Max Steel, Falcon, every
 *     mutation, Power Armour (no seal yet), and every other Omnitrix alien
 * </pre>
 * New powers (or phase 2/3 gear) add a rule with {@link #register}; the list is read on both sides (the HUD shows "Sealed").
 */
public final class SpaceLifeSupport {
	public enum Kind {
		/** Needs air. */
		NONE,
		/** Never uses air. */
		IMMUNE,
		/** An Era I Iron Man suit's limited reserve. */
		SUIT_RESERVE
	}

	/** The Era I suits' sealed reserve, ticks (60 s). */
	public static final int ERA_ONE_RESERVE = 20 * 60;

	/** The Omnitrix aliens that live in vacuum. */
	public static final Set<String> SPACE_ALIENS = Set.of("alien_x", "way_big", "chromastone", "diamondhead", "ghostfreak", "upgrade",
			"big_chill");

	/**
	 * v0.18.8: Rogue's stolen powers ({@code RogueStolenList} ids) that breathe in vacuum: the stealable powers of the immune list above.
	 * Ghost Rider and Shazam count whether or not their victim was transformed (she takes the power, not the form).
	 */
	public static final Set<String> ROGUE_SPACE_STEALS = Set.of("hero/kryptonian", "hero/nova", "hero/green_lantern", "hero/silver_surfer",
			"hero/symbiote", "hero/thor", "hero/ghost_rider", "hero/vision", "hero/starfire", "hero/sentry", "hero/shazam", "hero/doctor_fate",
			"hero/adam_warlock");

	/** Extra immunity rules (phase 2/3, new powers). */
	private static final List<Predicate<Player>> EXTRA = new CopyOnWriteArrayList<>();

	private SpaceLifeSupport() {
	}

	public static void register(Predicate<Player> rule) {
		EXTRA.add(rule);
	}

	/** What keeps {@code p} breathing, before any helmet or tank. */
	public static Kind of(Player p) {
		Kind suit = ironMan(p);
		if (suit != Kind.NONE) {
			return suit;
		}
		return immunePower(p) ? Kind.IMMUNE : Kind.NONE;
	}

	/** Iron Man: Era II sealed = immune, Era I sealed = reserve, otherwise none. */
	public static Kind ironMan(Player p) {
		String id = IronManArmor.wornSuitId(p);
		if (id == null || !TonyStark.hasPower(p) || !IronManArmor.wearingFullSuit(p, id) || IronManFaceplate.isOpen(p)) {
			return Kind.NONE;
		}
		return IronManEraOne.isEraOne(id) ? Kind.SUIT_RESERVE : Kind.IMMUNE;
	}

	/** The audited powers that survive vacuum, Rogue's borrowed ones included. */
	public static boolean immunePower(Player p) {
		return ownImmunePower(p) || rogueAbsorbed(p);
	}

	/**
	 * v0.18.8: Rogue holds a vacuum-proof stolen power ({@link #ROGUE_SPACE_STEALS}), borrowed and not run out or kept as a psyche. It
	 * ends with the borrowed power (the moment its time runs out, she is back on her own lungs).
	 */
	public static boolean rogueAbsorbed(Player p) {
		try {
			if (!com.projecthero.mod.rogue.Rogue.hasPower(p)) {
				return false;
			}
			for (String id : ROGUE_SPACE_STEALS) {
				if (com.projecthero.mod.rogue.Rogue.has(p, id)) {
					return true;
				}
			}
		} catch (RuntimeException e) {
			return false;
		}
		return false;
	}

	/** The powers that survive vacuum on their own (everything but Rogue's borrowed ones). */
	public static boolean ownImmunePower(Player p) {
		try {
			if (com.projecthero.mod.kryptonian.Kryptonian.hasPower(p) || com.projecthero.mod.nova.Nova.hasPower(p)
					|| com.projecthero.mod.greenlantern.GreenLantern.hasPower(p) || com.projecthero.mod.silversurfer.SilverSurfer.hasPower(p)
					|| com.projecthero.mod.symbiote.Symbiote.hasSymbiote(p) || com.projecthero.mod.power.ThorPassives.hasPowerOfThor(p)
					|| com.projecthero.mod.cyborg.Cyborg.hasPower(p) || com.projecthero.mod.bluebeetle.BlueBeetle.suited(p)
					|| com.projecthero.mod.ghostrider.GhostRider.transformed(p) || com.projecthero.mod.vision.Vision.hasPower(p)
					|| com.projecthero.mod.starfire.Starfire.hasPower(p) || com.projecthero.mod.sentry.Sentry.hasPower(p)
					|| com.projecthero.mod.shazam.Shazam.transformed(p) || com.projecthero.mod.doctorfate.DoctorFate.hasPower(p)
					|| com.projecthero.mod.adamwarlock.AdamWarlock.hasPower(p) || com.projecthero.mod.viltrumitepower.ViltrumitePower.hasPower(p)
					|| com.projecthero.mod.doomarmour.DoomArmour.worn(p)) { // v0.18.11: a sealed suit
				return true;
			}
			if (SPACE_ALIENS.contains(com.projecthero.mod.omnitrix.Omnitrix.active(p))) {
				return true;
			}
		} catch (RuntimeException e) {
			// a power's state that isn't ready yet (a client mid-join) never counts as protection, and never crashes the tick
			return false;
		}
		for (Predicate<Player> rule : EXTRA) {
			if (rule.test(p)) {
				return true;
			}
		}
		return false;
	}
}
