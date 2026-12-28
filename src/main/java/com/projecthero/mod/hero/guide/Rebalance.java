package com.projecthero.mod.hero.guide;

import java.util.Map;
import java.util.Set;

/**
 * v0.17.7 (user: "remove the power tiers from the mod please, in the guidebook at a rebalance section; for now I'd say black
 * panther and captain america is balanced"): which powers the user has signed off as balanced. The Guidebook's Rebalance chapter
 * ({@link HeroPackGuide#rebalanceChapterIndex()}) lists every power chapter under "Balanced" or "Not yet rebalanced" from this.
 */
public final class Rebalance {
	private Rebalance() {
	}

	/** Add a chapter key here when the user signs a power off as balanced. */
	public static final Set<String> BALANCED = Set.of(
			"projecthero.guide.super_soldier");
			// v0.17.7 (user): "Add Iron Man and Cyborg to the completed balanced section please aswell as thor, shazam and spin" (Spin is back in progress since v0.18.2)
			// v0.18.7: Iron Man is back in progress (the pricier Arc Reactor Mk1 recipe, user)
			// v0.18.3: Cyborg is back in progress (new skin, user)
			// v0.18.5: Thor is back in progress (the weapon-less storm flight, user)

	/**
	 * Powers being worked on right now. v0.18.2 (user: "if i make a change to a power it should go to in progress"): a change the
	 * user asks for to a power's moves, numbers or mechanics moves its chapter here, out of {@link #BALANCED}, until they sign it off.
	 */
	public static final Set<String> IN_PROGRESS = Set.of(
			"projecthero.guide.iron_man", // v0.18.7 (user): the Arc Reactor Mk1 costs iron blocks, a diamond, amethyst, lapis and copper
			"projecthero.guide.sentry", // v0.18.11 (user): the new moveset
			"projecthero.guide.shang_chi", // v0.18.11: new
			"projecthero.guide.viltrumite", // v0.18.11: new
			"projecthero.guide.thor", // v0.18.5 (user): limited flight without the hammer
			"projecthero.guide.max_steel",
			"projecthero.guide.ghost_rider", // v0.18.11 (user): the Ghost Rider revamp (2026-12-24)
			"projecthero.guide.kryptonian", // v0.18.11 (user): the Superman revamp (Heat Vision look, Shazam's flight, new moves to come)
			"projecthero.guide.hulk", // v0.17.7 (user): Hulk revamp in progress
			// v0.18.2 (user): Saiyan, Wolverine, the new Stands, the Miraculous, Power Rangers, Arthur and the others being worked on
			"projecthero.guide.saiyan",
			"projecthero.guide.wolverine",
			"projecthero.guide.rogue",
			"projecthero.guide.spin",
			"projecthero.guide.shazam", // v0.18.2 (user): hood, no armour while transformed, Resistance I
			"projecthero.guide.adam_warlock",
			"projecthero.guide.gambit",
			"projecthero.guide.arthur",
			"projecthero.guide.asta", // v0.18.7: new
			"projecthero.guide.dino_charge",
			"projecthero.guide.stand.the_world",
			"projecthero.guide.stand.tusk",
			"projecthero.guide.stand.mandom",
			"projecthero.guide.ladybug",
			"projecthero.guide.cat_noir",
			"projecthero.guide.rena_rouge",
			"projecthero.guide.hawk_moth",
			"projecthero.guide.carapace",
			"projecthero.guide.pegasus",
			"projecthero.guide.viperion",
			"projecthero.guide.multimouse",
			"projecthero.guide.queen_bee",
			"projecthero.guide.ryuko",
			"projecthero.guide.undead", // v0.18.2 (user): "please remove the cap"
			"projecthero.guide.titan_shifter", // v0.18.2 (user): its damage cap removed
			// v0.18.2 (user): "make those powers unable to wear armour while transformed" -- the ones that could still wear armour before
			"projecthero.guide.doom_armour", // v0.18.11: new
			"projecthero.guide.nova",
			"projecthero.guide.black_panther",
			"projecthero.guide.blue_beetle",
			"projecthero.guide.beast_boy",
			"projecthero.guide.doctor_fate", // v0.18.3 (user): helmet 60% damage cut + diamond-level suit armour
			// v0.18.11 (user): the hits v0.17.7 had weakened are back to their old strength
			"projecthero.guide.punisher",
			"projecthero.guide.power_armour",
			"projecthero.guide.spider_man",
			"projecthero.guide.symbiote",
			"projecthero.guide.falcon",
			"projecthero.guide.quirk.dark_shadow",
			"projecthero.guide.quirk.engine",
			"projecthero.guide.quirk.explosion",
			"projecthero.guide.quirk.overhaul",
			"projecthero.guide.quirk.zero_gravity",
			"projecthero.guide.omnitrix", // v0.18.5 (user): Way Big's hitbox as big as his player model
			"projecthero.guide.quirk.hellflame", // v0.18.5 (user): more move Heat, no flight Heat, slower vent after a 3 s wait
			"projecthero.guide.green_lantern", // v0.18.11 (user): construct cooldowns, the 6-point construct limit, attack constructs x3 cost
			"projecthero.guide.cyborg"); // v0.18.3 (user): new skin (Cyborg DC Comics); v0.18.5 (user): free flight, 4/s core, -20% costs

	/** Whether the power whose Guidebook chapter has this title key is being reworked right now (and not yet balanced). */
	public static boolean isInProgress(String chapterKey) {
		return chapterKey != null && IN_PROGRESS.contains(chapterKey) && !isBalanced(chapterKey);
	}

	/** A second name shown after a chapter's title in the Rebalance lists (lang keys), e.g. Super Soldier is Captain America. */
	public static final Map<String, String> ALSO_KNOWN_AS = Map.of(
			"projecthero.guide.super_soldier", "projecthero.guide.rebalance.aka.captain_america");

	/** Whether the power whose Guidebook chapter has this title key is balanced. */
	public static boolean isBalanced(String chapterKey) {
		return chapterKey != null && BALANCED.contains(chapterKey);
	}
}
