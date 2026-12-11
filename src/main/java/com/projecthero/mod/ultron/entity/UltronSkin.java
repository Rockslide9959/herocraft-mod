package com.projecthero.mod.ultron.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.resources.ResourceLocation;

/**
 * The Ultron robots' faces: player skins, each with an {@code _eyes} companion texture (the red / orange glow texels alone,
 * drawn full-bright so they glow in the dark). {@code slim} skins have 3-pixel arms (the renderer swaps to the slim model);
 * {@code width} widens (or narrows) the drawn body around its middle, so every unit has its own build.
 *
 * <p>v0.18.5 rework: every texture is baked by {@code scratchpad/GenUltronSkinsV0185.java} from borrowed skins (kept in
 * {@code scratchpad/ultron_skins_v0185/}):
 * <ul>
 *   <li>thugs, base A: NameMC skin 547ca2c9e1e2f630 (https://namemc.com/skin/547ca2c9e1e2f630) -- white plating, red eyes;</li>
 *   <li>thugs, base B: The Skindex 24488754 "Ultron" (https://www.minecraftskins.com/skin/24488754/ultron/) -- dark plating,
 *       orange glow (pushed to red per unit);</li>
 *   <li>Ultron Prime: Novaskin post 6143780930453504 "Ultron Prime" (https://minecraft.novaskin.me/post/6143780930453504/ultron-prime);</li>
 *   <li>Ultron Sentry: PlanetMinecraft "Ultron Prime | MCU" (https://www.planetminecraft.com/skin/ultron-prime-mcu/);</li>
 *   <li>Ultron Omega: Novaskin post 1609993074 "Ultron" (https://minecraft.novaskin.me/post/1609993074/ultron).</li>
 * </ul>
 */
public enum UltronSkin {
	/** Novaskin 6143780930453504, as it is. */
	PRIME("prime", false, 1.0f),
	/** PlanetMinecraft "Ultron Prime | MCU", as it is. */
	SENTRY("sentry", false, 1.08f),
	/** v0.18.5: Novaskin 1609993074, as it is. */
	OMEGA("omega", false, 1.0f),
	/** Base A, untouched, slim arms (and small: the entity type is 1.45 blocks tall). */
	DRONE("drone", true, 0.92f),
	/** Base B, the glow pushed to red, a little stocky. */
	SENTINEL_DRONE("sentinel_drone", false, 1.15f),
	/** Base B, red-orange glow, bulky (2.5 blocks tall). */
	HEAVY("heavy", false, 1.3f),
	/** Base A cooled to a blue steel, lanky (it carries a long rifle). */
	SNIPER("sniper", false, 0.94f),
	/** Base A warmed to old silver, hotter red, broad (it carries an energy lance). */
	LANCER("lancer", false, 1.1f),
	/** Base B darkened, slim arms, thin. */
	HIJACKER("hijacker", true, 0.88f),
	/** v0.17.5: the Forge Overseer (Ultron Forge mini-boss) -- the old Heavy skin recoloured graphite and gold ({@code scratchpad/gen_hideouts_v0175.js}). */
	OVERSEER("overseer", false, 1.0f),
	/** Base A washed out to a dull grey, squat. */
	GRUNT("grunt", false, 1.1f),
	/** Base B bleached to bright steel, red glow, the broadest. */
	ENFORCER("enforcer", false, 1.25f);

	private final ResourceLocation texture;
	private final ResourceLocation eyes;
	private final boolean slim;
	private final float width;

	UltronSkin(String name, boolean slim, float width) {
		this.texture = ProjectHeroMod.id("textures/entity/ultron/" + name + ".png");
		this.eyes = ProjectHeroMod.id("textures/entity/ultron/" + name + "_eyes.png");
		this.slim = slim;
		this.width = width;
	}

	public ResourceLocation texture() {
		return texture;
	}

	public ResourceLocation eyes() {
		return eyes;
	}

	public boolean slim() {
		return slim;
	}

	/** How much wider than a player the body is drawn (x and z). */
	public float width() {
		return width;
	}
}
