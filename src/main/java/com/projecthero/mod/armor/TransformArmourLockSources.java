package com.projecthero.mod.armor;

import java.util.Set;

import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2: which transformations take armour off ({@link TransformArmourLock}), and the Guidebook pages that say so.
 *
 * <p>In: every power whose transformation gives a costume or a new body that isn't an armour item -- Nova's uniform, the Helmet of Fate,
 * every Miraculous, the Dino Charge Rangers (own entry since v0.18.7), Max Steel, Shazam, the Green Lantern ring suit, the bonded Symbiote,
 * Omnitrix aliens, Moon Knight, the Black Panther suit, the Titan Shifter's Titan, the Great Ape, the Hulk, Ghost Rider, Blue Beetle,
 * All Might's Power Form, Beast Boy's animals and the Power Armour. Suits that ARE armour items (their own pieces stay on).
 *
 * <p>Out: suits that are armour items worn as armour (Iron Man, Thor's Armour, the Flash Suit, the Goku / Vegeta outfits, the Captain
 * America suit, Quirk costumes) and powers without a transformation (Super Saiyan forms are a power-up, not a costume).
 */
public final class TransformArmourLockSources {
	/** Guidebook chapter title keys that get the armour line (the Miraculous heroes' pages are added by Kwami in HeroPackGuide). */
	public static final Set<String> GUIDE_PAGES = Set.of(
			"projecthero.guide.nova", "projecthero.guide.doctor_fate", "projecthero.guide.doom_armour", "projecthero.guide.shang_chi", "projecthero.guide.dino_charge", "projecthero.guide.max_steel",
			"projecthero.guide.shazam", "projecthero.guide.green_lantern", "projecthero.guide.symbiote", "projecthero.guide.omnitrix",
			"projecthero.guide.moon_knight", "projecthero.guide.black_panther", "projecthero.guide.titan_shifter", "projecthero.guide.saiyan",
			"projecthero.guide.hulk", "projecthero.guide.ghost_rider", "projecthero.guide.blue_beetle", "projecthero.guide.all_might",
			"projecthero.guide.beast_boy", "projecthero.guide.power_armour");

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
	}
}
