package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;

/**
 * v0.17.7 (user) Mk IV round 3: the Hydro's glass dome coming off for the eject and going back on after the climb in
 * ({@link EraOneEject#startDomeEject} / {@link EraOneEject#startDomeOn}). The dome is the {@code glass_dome} cube on the
 * {@code helmet} bone of {@code geo/mark_4.geo.json} (the model and texture the suit already has); {@code SuperheroArmorRenderer}
 * draws the helmet's other cubes as usual and this cube moved: first straight up {@link EraOneEject#domeLiftPx}, then swung back
 * {@link EraOneEject#domeHingeDeg} on a hinge along the back of its rim, so it ends up hanging open behind the head like a
 * canopy. On a player the amount comes from the move pose clock ({@code MK4_DOME_OFF} / {@code MK4_DOME_ON}); on the standing
 * suit ({@code StandingSuitRenderer}) it is {@link #standOpen} -- open the whole time it stands.
 */
public final class IronManMk4DomeClient {
	/** Set while a standing suit's armour is drawn: how far its dome is open (render thread; 0 everywhere else). */
	public static float standOpen;

	/** The dome cube's rim (bedrock y) and back edge (z, +z = the back of the head in GeckoLib's armour space), px. */
	private static final float RIM_Y = 23.4f;
	private static final float BACK_Z = 5f;

	private IronManMk4DomeClient() {
	}

	/** How far the dome is open on {@code entity}'s Mk IV right now: 0 sealed .. 1 swung open behind the head. */
	public static float open(Entity entity) {
		if (!(entity instanceof Player p)) {
			return standOpen;
		}
		IronManAbilityPose.Play play = IronManAbilityPose.current(p);
		if (play == null) {
			return 0f;
		}
		float t = IronManAbilityPose.age(play);
		if (play.anim() == IronManAbilityFx.MK4_DOME_OFF) {
			return EraOneEject.domeOpenAt(true, t, EraOneEject.DOME_OFF_TICKS);
		}
		if (play.anim() == IronManAbilityFx.MK4_DOME_ON) {
			return EraOneEject.domeOpenAt(false, t, EraOneEject.DOME_ON_TICKS);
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

	/** Move the pose for the dome cube at open fraction {@code open} (vertex space: blocks, +y up, +z back). */
	public static void apply(PoseStack pose, float open) {
		float lift = EraOneEject.domeLiftPx(open) / 16f;
		float deg = EraOneEject.domeHingeDeg(open);
		pose.translate(0f, lift, 0f);
		if (deg > 0.01f) {
			float hy = RIM_Y / 16f, hz = BACK_Z / 16f;
			pose.translate(0f, hy, hz);
			pose.mulPose(Axis.XP.rotationDegrees(deg)); // the crown tips over backwards (+z)
			pose.translate(0f, -hy, -hz);
		}
	}
}
