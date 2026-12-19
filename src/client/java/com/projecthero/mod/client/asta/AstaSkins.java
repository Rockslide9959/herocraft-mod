package com.projecthero.mod.client.asta;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaForm;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 Asta's skins, painted for the mod ({@code scratchpad/asta_assets.js}): Base in the Black Bull robe; Black Form (one wing) with
 * the black right arm; evolved Black Form (two wings) with both arms black and his hair streaked dark; the Devil Union skin is only seen as the
 * first-person arm (until v0.18.10 the body was a GeckoLib form).
 *
 * <p>v0.18.10: only Base still swaps his skin. The Black Forms and Devil Union are now the player's own skin with Asta's devil parts
 * drawn over it ({@link AstaOverlay}); Devil Union is no longer the GeckoLib body.
 */
public final class AstaSkins {
	public static final ResourceLocation BASE = ProjectHeroMod.id("textures/entity/asta/asta_base.png");

	private AstaSkins() {
	}

	/** His skin now, or null if he isn't Asta. */
	public static ResourceLocation skin(Player p) {
		if (p == null || !Asta.hasPower(p)) {
			return null;
		}
		return Asta.form(p) == AstaForm.BASE ? BASE : null;
	}

	public static boolean union(Player p) {
		return p != null && Asta.hasPower(p) && Asta.form(p) == AstaForm.DEVIL_UNION;
	}
}
