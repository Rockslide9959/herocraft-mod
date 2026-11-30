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
 *     Doctor Fate, and the Omnitrix aliens Alien X, Way Big, Chromastone, Diamondhead, Ghostfreak, Upgrade, Big Chill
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

	/** The audited powers that survive vacuum. */
	public static boolean immunePower(Player p) {
		try {
			if (com.projecthero.mod.kryptonian.Kryptonian.hasPower(p) || com.projecthero.mod.nova.Nova.hasPower(p)
					|| com.projecthero.mod.greenlantern.GreenLantern.hasPower(p) || com.projecthero.mod.silversurfer.SilverSurfer.hasPower(p)
					|| com.projecthero.mod.symbiote.Symbiote.hasSymbiote(p) || com.projecthero.mod.power.ThorPassives.hasPowerOfThor(p)
					|| com.projecthero.mod.cyborg.Cyborg.hasPower(p) || com.projecthero.mod.bluebeetle.BlueBeetle.suited(p)
					|| com.projecthero.mod.ghostrider.GhostRider.transformed(p) || com.projecthero.mod.vision.Vision.hasPower(p)
					|| com.projecthero.mod.starfire.Starfire.hasPower(p) || com.projecthero.mod.sentry.Sentry.hasPower(p)
					|| com.projecthero.mod.shazam.Shazam.transformed(p) || com.projecthero.mod.doctorfate.DoctorFate.hasPower(p)) {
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
