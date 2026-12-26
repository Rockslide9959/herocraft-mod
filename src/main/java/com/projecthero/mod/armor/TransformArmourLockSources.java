package com.projecthero.mod.armor;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2: which transformations take armour off ({@link TransformArmourLock}), and the Guidebook pages that say so.
 *
 * <p>In: every power whose transformation gives a costume or a new body that isn't an armour item -- Nova's uniform, the Helmet of Fate,
 * every Miraculous, the Dino Charge Rangers (own entry since v0.18.7), Max Steel, Shazam, the Green Lantern ring suit, the bonded Symbiote,
 * Omnitrix aliens, Moon Knight, the Black Panther suit, the Titan Shifter's Titan, the Great Ape, the Hulk, Ghost Rider, Blue Beetle,
 * All Might's Power Form, Beast Boy's animals and the Power Armour. Suits that ARE armour items (their own pieces stay on).
 *
 * <p>v0.18.11 (user, about the Sentry: "Every power that transforms and wears armour shouldnt be able to put armour on"), also in: the
 * Sentry's suit of light and the Void, Cyborg and Vision (unless their hologram is up), Asta's Devil Union, Raven during Trigon's
 * Wrath, Dark Shadow's Black Ankh, and the suits a power itself puts on in the armour slots: Thor's Armour, the Flash Suit out of
 * its ring, the Ant-Man suit and a full Iron Man suit on Tony Stark.
 *
 * <p>Out: {@link #NOT_LOCKED}, each with its reason. A new power has to be put in {@link #LOCKED_BY} or there: a gametest goes over
 * every hero in {@code HeroTiers} and {@code HeroNames} and fails for one that is in neither.
 */
public final class TransformArmourLockSources {
	/** Guidebook chapter title keys that get the armour line (the Miraculous heroes' pages are added by Kwami in HeroPackGuide). */
	public static final Set<String> GUIDE_PAGES = Set.of(
			"projecthero.guide.nova", "projecthero.guide.doctor_fate", "projecthero.guide.doom_armour", "projecthero.guide.shang_chi", "projecthero.guide.dino_charge", "projecthero.guide.max_steel",
			"projecthero.guide.shazam", "projecthero.guide.green_lantern", "projecthero.guide.symbiote", "projecthero.guide.omnitrix",
			"projecthero.guide.moon_knight", "projecthero.guide.black_panther", "projecthero.guide.titan_shifter", "projecthero.guide.saiyan",
			"projecthero.guide.hulk", "projecthero.guide.ghost_rider", "projecthero.guide.blue_beetle", "projecthero.guide.all_might",
			"projecthero.guide.beast_boy", "projecthero.guide.power_armour", "projecthero.guide.sentry");

	/** v0.18.11: pages with a line of their own (locked in one form only, or a suit that is itself worn in the slots): page -> lang key. */
	private static final Map<String, String> GUIDE_LINES = Map.ofEntries(
			Map.entry("projecthero.guide.green_lantern", "projecthero.guide.armour_lock.own_suit"),
			Map.entry("projecthero.guide.symbiote", "projecthero.guide.armour_lock.own_suit"),
			Map.entry("projecthero.guide.cyborg", "projecthero.guide.armour_lock.hologram"),
			Map.entry("projecthero.guide.vision", "projecthero.guide.armour_lock.hologram"),
			Map.entry("projecthero.guide.asta", "projecthero.guide.armour_lock.devil_union"),
			Map.entry("projecthero.guide.raven", "projecthero.guide.armour_lock.wrath"),
			Map.entry("projecthero.guide.quirk.dark_shadow", "projecthero.guide.armour_lock.black_ankh"),
			Map.entry("projecthero.guide.thor", "projecthero.guide.armour_lock.worn_suit"),
			Map.entry("projecthero.guide.speed_force_speedster", "projecthero.guide.armour_lock.flash"),
			Map.entry("projecthero.guide.ant_man", "projecthero.guide.armour_lock.worn_suit"),
			Map.entry("projecthero.guide.iron_man", "projecthero.guide.armour_lock.iron_man"));

	/** The armour line of the Guidebook page {@code page}, or null if the page's power takes no armour off. */
	public static String guideLine(String page) {
		String own = GUIDE_LINES.get(page);
		return own != null ? own : GUIDE_PAGES.contains(page) ? "projecthero.guide.armour_lock" : null;
	}

	/** Every hero the rule covers, by its key in {@code HeroTiers.HERO_KEYS} and its id in {@code HeroNames}: hero -> source id. */
	public static final Map<String, String> LOCKED_BY = lockedBy();
	/** Every hero the rule leaves alone (the same keys), and why. */
	public static final Map<String, String> NOT_LOCKED = notLocked();

	private static Map<String, String> lockedBy() {
		Map<String, String> m = new HashMap<>();
		for (String same : new String[] { "nova", "doctor_fate", "max_steel", "shazam", "green_lantern", "omnitrix", "moon_knight", "doctor_doom",
				"black_panther", "titan_shifter", "hulk", "ghost_rider", "blue_beetle", "all_might", "beast_boy", "arthur", "sentry", "the_void",
				"cyborg", "vision", "asta", "raven", "thor", "flash", "ant_man", "iron_man", "shang_chi" }) {
			m.put(same, same);
		}
		for (com.projecthero.mod.miraculous.Kwami k : com.projecthero.mod.miraculous.Kwami.values()) {
			m.put(k.heroKey, "miraculous");
		}
		for (String ranger : new String[] { "ranger", "red_ranger", "black_ranger", "blue_ranger", "green_ranger", "pink_ranger" }) {
			m.put(ranger, "dino_charge");
		}
		m.put("titan", "titan_shifter");
		m.put("venom", "symbiote");
		m.put("agent_venom", "symbiote");
		m.put("saiyan", "great_ape"); // only the ape: a Super Saiyan form is a power-up without a costume
		m.put("speed_force_speedster", "flash");
		m.put("quirk_dark_shadow", "dark_shadow");
		return Map.copyOf(m);
	}

	private static Map<String, String> notLocked() {
		Map<String, String> m = new HashMap<>();
		String crafted = "its suit is crafted armour put on by hand, the power itself puts nothing on";
		for (String k : new String[] { "viltrumite", "spider_man", "punisher", "wolverine", "super_soldier", "captain_america", "kryptonian", "superman",
				"falcon", "gambit", "rogue", "adam_warlock", "undead", "spin", "gyro", "quirk", "quirk_hellflame", "quirk_overhaul",
				"quirk_engine", "quirk_erasure", "quirk_explosion", "quirk_zero_gravity" }) {
			m.put(k, crafted);
		}
		m.put("silver_surfer", "has its own older rule: the silver body never wears armour (SilverSurfer.stripArmour)");
		m.put("starfire", "Radiance is a glow, a power-up without a costume");
		m.put("luffy", "the gears colour his own body, a power-up without a costume");
		for (String k : new String[] { "stand_star_platinum", "stand_the_world", "stand_tusk", "stand_mandom" }) {
			m.put(k, "a Stand stands beside the player, the player's own body doesn't change");
		}
		return Map.copyOf(m);
	}

	private TransformArmourLockSources() {
	}

	private static boolean is(ItemStack s, Class<?> c) {
		return c.isInstance(s.getItem());
	}

	static void registerAll() {
		TransformArmourLock.register("nova", com.projecthero.mod.nova.Nova::suited);
		TransformArmourLock.register("doctor_fate", com.projecthero.mod.doctorfate.DoctorFate::wearsHelmet);
		TransformArmourLock.register("miraculous", com.projecthero.mod.miraculous.Miraculous::transformed);
		TransformArmourLock.register("max_steel", com.projecthero.mod.maxsteel.MaxSteel::isTransformed,
				s -> is(s, com.projecthero.mod.maxsteel.item.MaxSteelArmorItem.class));
		TransformArmourLock.register("shazam", com.projecthero.mod.shazam.Shazam::transformed);
		TransformArmourLock.register("green_lantern", com.projecthero.mod.greenlantern.GreenLantern::isSuited,
				s -> is(s, com.projecthero.mod.greenlantern.item.GreenLanternArmorItem.class));
		TransformArmourLock.register("symbiote", com.projecthero.mod.symbiote.Symbiote::isActive,
				s -> com.projecthero.mod.symbiote.SymbioteSuit.isPiece(s.getItem()));
		TransformArmourLock.register("omnitrix", com.projecthero.mod.omnitrix.Omnitrix::transformed);
		TransformArmourLock.register("moon_knight", com.projecthero.mod.moonknight.MoonKnight::isTransformed,
				s -> com.projecthero.mod.moonknight.MoonKnightSuit.isPiece(s.getItem()));
		TransformArmourLock.register("doctor_doom", com.projecthero.mod.doomarmour.DoomArmour::worn); // v0.18.11
		TransformArmourLock.register("black_panther", com.projecthero.mod.blackpanther.BlackPanther::suited);
		TransformArmourLock.register("titan_shifter", p -> com.projecthero.mod.titanshifter.TitanShifter.phase(p).insideForm());
		TransformArmourLock.register("great_ape", p -> com.projecthero.mod.saiyan.Saiyan.form(p).ape(),
				s -> is(s, com.projecthero.mod.saiyan.item.SaiyanOutfitItem.class));
		TransformArmourLock.register("hulk", com.projecthero.mod.hulk.Hulk::isHulk);
		TransformArmourLock.register("ghost_rider", com.projecthero.mod.ghostrider.GhostRider::transformed);
		TransformArmourLock.register("blue_beetle", com.projecthero.mod.bluebeetle.BlueBeetle::suited);
		TransformArmourLock.register("all_might", com.projecthero.mod.allmight.AllMight::isFullPower,
				s -> is(s, com.projecthero.mod.allmight.item.AllMightArmorItem.class));
		TransformArmourLock.register("beast_boy", com.projecthero.mod.beastboy.BeastBoy::morphed);
		TransformArmourLock.register("power_armour", com.projecthero.mod.powerarmour.PowerArmour::wearing);
		// v0.18.5: the Potara fused body wears its suit and nothing else (the earring stays, the suit is never lockable)
		TransformArmourLock.register("potara", p -> com.projecthero.mod.saiyan.potara.Potara.controlling(p) != null);
		// v0.18.7 (user: "When in the Arthur form players shouldnt be able to equip armour if the Arthur uniform is turned on"): only
		// with the uniform on (N); with it off the form wears armour as usual. Its Guidebook line is the form section's own text.
		TransformArmourLock.register("arthur", com.projecthero.mod.arthur.Arthur::uniformShows);
		// v0.18.11: Shang-Chi's jacket is drawn on his body and the Ten Rings sit on his bare forearms
		TransformArmourLock.register("shang_chi", com.projecthero.mod.shangchi.ShangChi::hasPower);
		// v0.18.7 (user: "Power Rangers should have resistance 1 and diamond level Armour when transformed and be unable to equip other
		// armour"): the Rangers have been their own power since the rework (no longer Miraculous::transformed), so they need their own
		// entry. Morphed covers riding a Zord and the Megazord (both need the morph). The suit is a render layer, not armour items.
		TransformArmourLock.register("dino_charge", com.projecthero.mod.dinocharge.Rangers::transformed);

		// ---- v0.18.11 (user: "Every power that transforms and wears armour shouldnt be able to put armour on")
		Predicate<ItemStack> oldSentrySuit = s -> is(s, com.projecthero.mod.sentry.item.SentrySuitItem.class); // the wearable one from before H
		TransformArmourLock.register("the_void", com.projecthero.mod.sentry.Sentry::voidForm, oldSentrySuit);
		TransformArmourLock.register("sentry", com.projecthero.mod.sentry.SentrySuit::shown, oldSentrySuit);
		// always in their own body, except while the hologram (H / V) shows the player's old self: armour goes on again then
		TransformArmourLock.register("cyborg", p -> com.projecthero.mod.cyborg.Cyborg.hasPower(p) && !com.projecthero.mod.cyborg.Cyborg.hologram(p));
		TransformArmourLock.register("vision", p -> com.projecthero.mod.vision.Vision.hasPower(p) && !com.projecthero.mod.vision.Vision.hologram(p));
		// only Devil Union's black armour: the Black Forms grow a wing and an arm on the player's own look
		TransformArmourLock.register("asta", p -> com.projecthero.mod.asta.Asta.hasPower(p)
				&& com.projecthero.mod.asta.Asta.form(p) == com.projecthero.mod.asta.AstaForm.DEVIL_UNION);
		TransformArmourLock.register("raven", com.projecthero.mod.raven.Raven::inWrath);
		TransformArmourLock.register("dark_shadow", p -> com.projecthero.mod.quirk.darkshadow.DarkShadow.is(p)
				&& com.projecthero.mod.quirk.darkshadow.DarkShadow.ankh(p));
		// suits made of real armour stacks, last: a whole other body above comes first. Their own pieces stay, nothing goes on instead of them.
		TransformArmourLock.register("thor", com.projecthero.mod.thorarmor.ThorArmor::isWearing, com.projecthero.mod.thorarmor.ThorArmor::isPiece);
		// out of the ring (it stays on the finger, empty); pieces put on by hand without the ring are ordinary armour
		TransformArmourLock.register("flash", p -> com.projecthero.mod.flash.FlashSuit.wearsAny(p) && !com.projecthero.mod.flash.FlashRing.worn(p).isEmpty()
				&& com.projecthero.mod.flash.item.FlashRingItem.pieces(com.projecthero.mod.flash.FlashRing.worn(p)) == 0,
				com.projecthero.mod.flash.FlashSuit::isSuit);
		// a full set only (that is what switches the kit on): putting the pieces on one at a time is never in the way
		TransformArmourLock.register("ant_man", p -> com.projecthero.mod.antman.AntManItems.suitWorn(p) != com.projecthero.mod.antman.data.AntManState.SUIT_NONE,
				s -> is(s, com.projecthero.mod.antman.item.AntManSuitItem.class));
		TransformArmourLock.register("iron_man", TransformArmourLockSources::fullIronManSuit, com.projecthero.mod.ironman.IronManArmor::isIronMan);
	}

	/** Tony Stark in a whole suit: suits going on or coming off part by part are never touched. */
	private static boolean fullIronManSuit(net.minecraft.world.entity.player.Player p) {
		String suit = com.projecthero.mod.ironman.IronManArmor.wornSuitId(p);
		return suit != null && com.projecthero.mod.ironman.TonyStark.hasPower(p) && com.projecthero.mod.ironman.IronManArmor.wearingFullSuit(p, suit);
	}
}
