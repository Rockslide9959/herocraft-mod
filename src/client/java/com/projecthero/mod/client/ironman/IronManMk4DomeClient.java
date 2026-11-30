package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.crate.GlassDomeEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;

/**
 * v0.17.7 (user: "when ejecting from the suit make the bowl on the head fall off the player forwards instead and then it gets put
 * back on when going back inside the armour"): the Hydro's glass dome on the worn helmet. The dome is the {@code glass_dome} cube
 * on the {@code helmet} bone of {@code geo/mark_4.geo.json} (the model and texture the suit already has; unchanged).
 * {@code SuperheroArmorRenderer} draws the helmet's other cubes as usual and this cube:
 * <ul>
 *   <li>at the eject ({@code MK4_DOME_OFF}): tipped forward on its front rim ({@link EraOneEject#domeTipAt}) until it lets go;
 *       from then on it is a {@link GlassDomeEntity} (falling, lying in front of the standing suit -- {@link GlassDomeRenderer})
 *       and the helmet draws none ({@link #HIDDEN});</li>
 *   <li>on a standing suit ({@code StandingSuitRenderer} sets {@link #standOpen}): none -- the dome lies on the ground;</li>
 *   <li>after the climb in ({@code MK4_DOME_ON}): none while the dome entity rises back to the head; the frame it is seated the
 *       helmet draws it again ({@link GlassDomeEntity#carriedFor} is the one switch both sides read).</li>
 * </ul>
 */
public final class IronManMk4DomeClient {
	/** The dome is somewhere else (on the ground, in the air): the helmet draws it nowhere. */
	public static final float HIDDEN = -1f;
	/** Set while a standing suit's armour is drawn (render thread; 0 everywhere else): {@link #HIDDEN} for a Mk IV. */
	public static float standOpen;
	/** Set while {@link GlassDomeRenderer} draws a loose dome: only the dome cube is drawn, nothing else of the helmet. */
	public static boolean domeOnly;

	/** The dome cube's rim (bedrock y) and front edge (z; -z = the front of the face in GeckoLib's armour space), px. */
	private static final float RIM_Y = 23.4f;
	private static final float FRONT_Z = -5f;

	private IronManMk4DomeClient() {
	}

	/**
	 * The dome on {@code entity}'s worn Mk IV helmet right now: 0 sealed, 0..1 tipped forward toward the moment it lets go, or
	 * {@link #HIDDEN} when it is off the head.
	 */
	public static float open(Entity entity) {
		if (!(entity instanceof Player p)) {
			return standOpen;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		for (GlassDomeEntity d : p.level().getEntitiesOfClass(GlassDomeEntity.class, p.getBoundingBox().inflate(6))) {
			if (d.carriedFor(p, partial)) {
				return HIDDEN; // falling off / rising back on: the loose dome is drawn instead
			}
		}
		IronManAbilityPose.Play play = IronManAbilityPose.current(p);
		if (play == null) {
			return 0f;
		}
		float t = IronManAbilityPose.age(play);
		if (play.anim() == IronManAbilityFx.MK4_DOME_OFF) {
			return EraOneEject.domeTipAt(t); // held fully tipped until the falling dome takes over
		}
		if (play.anim() == IronManAbilityFx.MK4_DOME_ON && t < 3f) {
			return HIDDEN; // the rising dome's first update can land a tick after the pose: never two domes
		}
		return 0f;
	}

	/** The dome cube's index in the helmet bone (the 10-px-wide box over the head), or -1. */
	public static int domeIndex(GeoBone bone) {
		if (!"helmet".equals(bone.getName())) {
			return -1;
		}
		var cubes = bone.getCubes();
		for (int i = 0; i < cubes.size(); i++) {
			GeoCube c = cubes.get(i);
			if (c.size() != null && c.size().x > 9.5 && c.size().z > 9.5) {
				return i;
			}
		}
		return -1;
	}

	/** Move the pose for the dome cube tipped forward {@code tip} (0..1) on its front rim (vertex space: blocks, +y up, +z back). */
	public static void apply(PoseStack pose, float tip) {
		float deg = EraOneEject.DOME_TIP_DEG * tip;
		if (deg > 0.01f) {
			float hy = RIM_Y / 16f, hz = FRONT_Z / 16f;
			pose.translate(0f, hy, hz);
			pose.mulPose(Axis.XP.rotationDegrees(-deg)); // the crown tips over forwards (-z)
			pose.translate(0f, -hy, -hz);
		}
	}
}
