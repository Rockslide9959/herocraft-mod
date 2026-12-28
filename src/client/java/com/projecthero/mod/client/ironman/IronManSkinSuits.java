package com.projecthero.mod.client.ironman;

import java.util.Set;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.7 (user: "Use these skins for the iron man suits"): the Iron Man suits drawn as a PlanetMinecraft skin worn skin-tight --
 * Mk I ({@code mark_1}), Mk III ({@code mark_iii}), Mk IV Hydro ({@code mark_4}, + its glass dome), Mk V Stealth ({@code mark_v},
 * PMC "Iron Man - Model 6 || Stealth Suit", an Alex skin widened to Steve arms), Mk VI ({@code mark_2}, PMC "Iron Man Model 16 -
 * Renaissance/Heroes Return Armor"), Mk VII Silver Centurion ({@code mark_6}), Mk VIII Space ({@code mark_vii}, PMC "Iron Man Model 45 - Deep Space
 * Armor", https://www.planetminecraft.com/skin/iron-man-model-45-deep-space-armor/) and Mk IX Inferno ({@code mark_9}, PMC "Iron Man
 * Model 42", https://www.planetminecraft.com/skin/iron-man-model-42-6824167/, its lights glowing lava-orange); the Mk II Golden Avenger ({@code mark_1_v2}) shares the Mk I's rig
 * and is the Mk I skin recoloured in the Mk III's golds. Textures, glowmasks and the thin rigs ({@code geo/<set>.geo.json}: base layer 0.05 px over the body, outer layer
 * at vanilla's overlay inflation) come from {@code scratchpad/v0177/make_im_suits.js}; the sources are listed there.
 * v0.18.11 Era III: Mk XI Sentinel = PMC "Giant Man (Armored Avengers)", Mk XII Wraith = "Iron Man - Stealth", Mk XIV Legion Command
 * = "Iron Man | Model 37", Mk XIII Starbound = the Mk VIII's skin in white, silver and gold.
 *
 * <p>One wide texture per suit serves every wearer: on a slim (3 px arm) wearer {@code SuperheroArmorRenderer} narrows the arm
 * cubes by a pixel (the 4-texel faces squeezed, not cropped), so the build reveal, the gantry part textures, battle damage and the
 * glowmask -- all made from that one texture -- stay aligned. The first-person arm does the same ({@link IronManFirstPersonGauntlets}).
 */
public final class IronManSkinSuits {
	/** The suits on the skin-tight PMC skins. */
	public static final Set<String> SETS = Set.of("mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v", "mark_2", "mark_6", "mark_vii", "mark_9",
			"mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2", "mark_16", "mark_17", "mark_18", "mark_19", "mark_20"); // v0.18.11: + Era III and IV
	/** The suit drawn translucent: the Mk IV Hydro's glass dome. */
	public static final String GLASS_HELMET = "mark_4";

	private IronManSkinSuits() {
	}

	public static boolean skinTight(String setId) {
		return SETS.contains(setId);
	}

	/**
	 * v0.17.7 round 2 (user: "use the head model exactly as how it is on the skin, only make it a thin strip like this when the
	 * player lifts up the mask"): is the thin faceplate drawn this frame? Only while the H lift is under way or up (any lift above
	 * 0); for exactly that time the helmet's own front faces -- the skin's face and its hat layer, i.e. the closed face -- are left
	 * out ({@code SuperheroArmorRenderer}), so the two never show together and closing ends on the exact skin head.
	 */
	public static boolean plateLifted(Player wearer, float partialTick) {
		return IronManAssemblyClient.lift(wearer, partialTick) > 0f;
	}

	/** Does this wearer have slim (3 px) arms? */
	public static boolean slim(Entity wearer) {
		return wearer instanceof AbstractClientPlayer cp && cp.getSkin().model() == PlayerSkin.Model.SLIM;
	}
}
