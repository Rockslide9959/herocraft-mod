package com.projecthero.mod.client.asta;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaForm;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 Asta's skins, painted for the mod ({@code scratchpad/asta_assets.js}): Base in the Black Bull robe; Black Form (one wing) with
 * the black right arm; evolved Black Form (two wings) with both arms black and his hair streaked dark; the Devil Union skin is only seen as the
 * first-person arm (the body is the GeckoLib form, {@link AstaUnionRenderer}).
 *
 * <p>v0.18.10 (user: "make astas black form look like this"): the Black Form is the PlanetMinecraft skin "Asta Devil Contract (Black
 * Clover)" (https://www.planetminecraft.com/skin/asta-devil-contract-black-clover/, file 14104252): the devil's marks, black hair and
 * red-black arm on his right, the wing's side. The evolved form is the same skin with his right side mirrored onto his left. The PMC skin
 * is slim-armed, so each comes as the original (slim players) and a 4-px-arm copy (wide players); {@code scratchpad/asta_black_form_skins_v0189.js}.
 */
public final class AstaSkins {
	public static final ResourceLocation BASE = ProjectHeroMod.id("textures/entity/asta/asta_base.png");
	public static final ResourceLocation PARTIAL = ProjectHeroMod.id("textures/entity/asta/asta_black_partial.png");
	public static final ResourceLocation FULL = ProjectHeroMod.id("textures/entity/asta/asta_black_full.png");
	public static final ResourceLocation PARTIAL_SLIM = ProjectHeroMod.id("textures/entity/asta/asta_black_partial_slim.png");
	public static final ResourceLocation FULL_SLIM = ProjectHeroMod.id("textures/entity/asta/asta_black_full_slim.png");
	public static final ResourceLocation UNION = ProjectHeroMod.id("textures/entity/asta/asta_union_skin.png");

	private AstaSkins() {
	}

	/** His skin now, or null if he isn't Asta. */
	public static ResourceLocation skin(Player p) {
		if (p == null || !Asta.hasPower(p)) {
			return null;
		}
		return switch (Asta.form(p)) {
			case BASE -> BASE;
			case BLACK_PARTIAL -> slim(p) ? PARTIAL_SLIM : PARTIAL;
			case BLACK_FULL -> slim(p) ? FULL_SLIM : FULL;
			case DEVIL_UNION -> UNION;
		};
	}

	private static boolean slim(Player p) {
		return p instanceof net.minecraft.client.player.AbstractClientPlayer c && c.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
	}

	public static boolean union(Player p) {
		return p != null && Asta.hasPower(p) && Asta.form(p) == AstaForm.DEVIL_UNION;
	}
}
