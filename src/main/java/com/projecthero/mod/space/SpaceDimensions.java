package com.projecthero.mod.space;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * v0.17.7 space travel (docs/SPACE_DESIGN.md, docs/SPACE_REFERENCE.md): the four new dimensions and the per-dimension numbers
 * every other space class reads -- gravity, air, day length and the surface ceiling. Pure lookups, no state.
 *
 * <pre>
 *   dimension              gravity  air     day length         ceiling (leave to space)
 *   projecthero:space      0 (*)    none    = the overworld's  -
 *   projecthero:moon       0.17     none    4 overworld days   Y 1000
 *   projecthero:mars       0.38     none    1 overworld day    Y 1000
 *   projecthero:icy_moon   0.13     none    2 overworld days   Y 1000
 *   projecthero:viltrum    1.4      yes     1 overworld day    Y 1000   (v0.18.7, unlocked by the Viltrum Star Chart)
 *   (*) non-fliers drift; the ringed giant's ring band pulls at 0.15 so it can be walked (SpaceBodies#inRingZone)
 * </pre>
 */
public final class SpaceDimensions {
	public static final ResourceKey<Level> SPACE = key("space");
	public static final ResourceKey<Level> MOON = key("moon");
	public static final ResourceKey<Level> MARS = key("mars");
	public static final ResourceKey<Level> ICY_MOON = key("icy_moon");
	/** v0.18.7: Planet Viltrum (docs/VILTRUM_PLANET_REFERENCE.md): heavy, breathable, unlocked by the Viltrum Star Chart. */
	public static final ResourceKey<Level> VILTRUM = key("viltrum");

	/** The dimension-effects ids (the client registers a sky renderer per id). Same paths as the dimensions. */
	public static final ResourceLocation SPACE_EFFECTS = ProjectHeroMod.id("space");
	public static final ResourceLocation MOON_EFFECTS = ProjectHeroMod.id("moon");
	public static final ResourceLocation MARS_EFFECTS = ProjectHeroMod.id("mars");
	public static final ResourceLocation ICY_MOON_EFFECTS = ProjectHeroMod.id("icy_moon");
	public static final ResourceLocation VILTRUM_EFFECTS = ProjectHeroMod.id("viltrum");

	public static final double MOON_GRAVITY = 0.17;
	public static final double MARS_GRAVITY = 0.38;
	/** v0.18.2: the Trials of Ares: lighter than Earth, heavy enough to fight in. */
	public static final double TRIALS_GRAVITY = 0.7;
	public static final double ICY_MOON_GRAVITY = 0.13;
	/**
	 * v0.18.7: Viltrum is heavy (1.4 x Earth): lower jumps, faster falls, heavier arrows. Flight powers that use vanilla flight are
	 * untouched (flying ignores gravity); see {@code SpaceGravityMixin} for the rest.
	 */
	public static final double VILTRUM_GRAVITY = 1.4;
	/** The pull inside the ringed giant's ring band, so the ice chunks can be walked on. */
	public static final double RING_GRAVITY = 0.15;

	/** Overworld days per planet day (the planet's sun angle, light level and mob burning follow it). */
	public static final double MOON_DAY_FACTOR = 4.0;
	public static final double MARS_DAY_FACTOR = 1.0;
	public static final double ICY_MOON_DAY_FACTOR = 2.0;

	/** Fly above this Y on a planet's surface and you are back in space just outside it. */
	public static final int PLANET_CEILING = 1000;
	/** Where you arrive in a planet's sky (above its 320 build top), falling or flying down. */
	public static final int PLANET_ARRIVAL_Y = 420;

	private SpaceDimensions() {
	}

	private static ResourceKey<Level> key(String path) {
		return ResourceKey.create(Registries.DIMENSION, ProjectHeroMod.id(path));
	}

	public static boolean isSpace(ResourceKey<Level> dim) {
		return dim == SPACE;
	}

	/** A landable surface dimension (Moon, Mars, the icy moon, Viltrum). */
	public static boolean isPlanet(ResourceKey<Level> dim) {
		return dim == MOON || dim == MARS || dim == ICY_MOON || dim == VILTRUM;
	}

	/** Any of the four new dimensions. */
	public static boolean isSpaceRelated(ResourceKey<Level> dim) {
		return dim == SPACE || isPlanet(dim);
	}

	/**
	 * The gravity scale of a dimension, applied to every entity's {@code getGravity()} (players, mobs, items, projectiles). Space
	 * is 0; the zero-g movement for non-fliers is {@link SpaceGravity}. 1 everywhere else.
	 */
	public static double gravityFactor(ResourceKey<Level> dim) {
		if (dim == Level.OVERWORLD || dim == null) {
			return 1.0;
		}
		if (dim == SPACE) {
			return 0.0;
		}
		if (dim == MOON) {
			return MOON_GRAVITY;
		}
		if (dim == com.projecthero.mod.space.mars.trials.place.TrialsPlan.TRIALS) {
			return TRIALS_GRAVITY;
		}
		if (dim == MARS) {
			return MARS_GRAVITY;
		}
		if (dim == ICY_MOON) {
			return ICY_MOON_GRAVITY;
		}
		if (dim == VILTRUM) {
			return VILTRUM_GRAVITY;
		}
		return 1.0;
	}

	/** Overworld days per local day, by the dimension-effects id (the client and {@code DimensionType} only know that id). */
	public static double dayFactor(ResourceLocation effects) {
		if (MOON_EFFECTS.equals(effects)) {
			return MOON_DAY_FACTOR;
		}
		if (MARS_EFFECTS.equals(effects)) {
			return MARS_DAY_FACTOR;
		}
		if (ICY_MOON_EFFECTS.equals(effects)) {
			return ICY_MOON_DAY_FACTOR;
		}
		return 1.0;
	}

	/**
	 * How unbreathable the air is at {@code y} in {@code dim}: 0 = normal air, 1 = none. Thin above Y 1800 on Earth (linear to
	 * none at Y 3,000), none in space and on every planet (Mars' air is too thin to breathe).
	 */
	public static float airThinness(ResourceKey<Level> dim, double y) {
		if (dim == VILTRUM) {
			return 0f; // v0.18.7: Viltrum's air is thick and breathable
		}
		if (isSpaceRelated(dim)) {
			return 1f;
		}
		if (dim == Level.OVERWORLD) {
			return SpaceMath.earthAirThinness(y);
		}
		return 0f;
	}
}
