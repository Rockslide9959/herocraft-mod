package com.projecthero.mod.client.ironman;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * v0.16.1: the Hulkbuster body -- {@code geo/ironman/hulkbuster_body.geo.json}, {@code textures/armor/hulkbuster_body.png}
 * (+ {@code _glowmask}), {@code animations/ironman/hulkbuster_body.animation.json}, its clips.
 * v0.18.12 (user-approved): the first comic Hulkbuster (Iron Man #304) with a dome for a helmet, 537 boxes; body, skin, damage and clips all
 * come from {@code scratchpad/v01812/hb_classic} and it is drawn through {@code hulkbuster1.HulkbusterMesh}. The old bone names are kept. The never-keyed {@code head} follows the look; the never-keyed {@code flinch}
 * jolts back when the wearer is hit. Shared by the worn body, the Sentry and the Rocket Fist.
 */
public class IronManHulkbusterModel<T extends GeoAnimatable> extends GeoModel<T> {
	public static final ResourceLocation GEO = ProjectHeroMod.id("geo/ironman/hulkbuster_body.geo.json");
	public static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/armor/hulkbuster_body.png");
	public static final ResourceLocation ANIMATION = ProjectHeroMod.id("animations/ironman/hulkbuster_body.animation.json");
	/** v0.16.7 (user): how far the Hulkbuster's head turns / tips with the look (degrees). */
	static final float HEAD_YAW_LIMIT = 70f, HEAD_PITCH_LIMIT = 50f;
	/** v0.17.7: scratch for the flight limb offsets (render thread only). */
	private static final float[] FLIGHT_OFFSETS = new float[IronManMk3Flight.HB_OFFSETS];
	/**
	 * v0.17.7: the bones the flight offsets go on -- ones EVERY clip keys (so GeckoLib sets them afresh each frame). The arms go on
	 * {@code arm_*} (same pivot as {@code shoulder_*}), not the shoulders: no clip keys the shoulders in flight, and a bone a clip does not
	 * key keeps last frame's value once {@code setCustomAnimations} has touched it (GeckoLib clears the "changed" marks before calling
	 * it), so a relative offset there piled up every frame and spun the arms round (the "wrong arms" in flight).
	 */
	private static final String[] FLIGHT_BONES = { "arm_r", "arm_l", "thigh_r", "thigh_l" };
	private static final String[] FOREARM_BONES = { "forearm_r", "forearm_l" };
	/** The joints of each limb, in HulkbusterParts' order (left arm, right arm, left leg, right leg). */
	private static final String[][] LIMB_BONES = { { "shoulder_l", "arm_l", "forearm_l", "hand_l" }, { "shoulder_r", "arm_r", "forearm_r", "hand_r" },
			{ "thigh_l", "shin_l", "foot_l" }, { "thigh_r", "shin_r", "foot_r" } };
	@Override
	public ResourceLocation getModelResource(T animatable) {
		return GEO;
	}

	@Override
	public ResourceLocation getTextureResource(T animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(T animatable) {
		return ANIMATION;
	}

	@Override
	public void setCustomAnimations(T animatable, long instanceId, AnimationState<T> state) {
		EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
		// head and flinch are never keyed by any clip, so they are set absolutely each frame
		// v0.16.7 (user) "when the hulkbuster suit spawns in the head is upside down or at a weird angle": GeckoLib hands
		// over head - body yaw UNWRAPPED (a body that has just appeared, been teleported or turned round to step out of the
		// suit can be 180 or 360 degrees off its head), so the head spun round / flipped for a moment. Work it out here
		// from the living entity's own interpolated rotations, wrapped to -180..180 and clamped to what the big neck can
		// turn; anything that is not a living body (the Sentry, the crate) looks straight ahead.
		float yawDeg = 0f, pitchDeg = 0f;
		if (state.getData(DataTickets.ENTITY) instanceof LivingEntity le) {
			float pt = state.getPartialTick();
			float body = Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot);
			float headYaw = Mth.rotLerp(pt, le.yHeadRotO, le.yHeadRot);
			yawDeg = Mth.clamp(Mth.wrapDegrees(headYaw - body), -HEAD_YAW_LIMIT, HEAD_YAW_LIMIT);
			pitchDeg = Mth.clamp(Mth.wrapDegrees(Mth.lerp(pt, le.xRotO, le.getXRot())), -HEAD_PITCH_LIMIT, HEAD_PITCH_LIMIT);
		}
		if (yawDeg != 0f || pitchDeg != 0f) { // v0.18.11: held still while the repair pod works on the helmet
			float free = 1f - com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.holdsHead(
					com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.on(state.getData(DataTickets.ENTITY), state.getPartialTick()));
			yawDeg *= free;
			pitchDeg *= free;
		}
		final float yawRad = -yawDeg * Mth.DEG_TO_RAD, pitchRad = -pitchDeg * Mth.DEG_TO_RAD; // GeckoLib's sign (data is negated)
		getBone("head").ifPresent(head -> {
			head.setRotX(pitchRad); // same sign as the Hulk model
			head.setRotY(yawRad);
			head.setRotZ(0f);
		});
		getBone("flinch").ifPresent(flinch -> {
			float jolt = 0f;
			if (state.getData(DataTickets.ENTITY) instanceof net.minecraft.world.entity.player.Player pilot) { // v0.18.11: he is never hurt; the suit is
				jolt = com.projecthero.mod.client.gui.HulkbusterHealthHud.hit(pilot, state.getPartialTick());
			}
			flinch.setRotX(0.22f * jolt);
		});
		// v0.17.7 (user: "Give the mark 3s improved flight to every iron man armour please"): the shared flight pose's limbs on the
		// worn Hulkbuster -- what it does beyond a still hover (arms swept back cruising, the outer arm flaring into a bank, driven down
		// for the launch, the brake / landing flare), scaled down for its bulk, added over the hover clip. Vanilla model space ->
		// GeckoLib: x and y rotations flip sign, z stays. v0.17.7 (user: "fix the arms in the flying animations please"): on keyed bones
		// only (FLIGHT_BONES), plus the arms-down trim and the forearms straightening (IronManMk3Flight#hulkbusterOffsets).
		if (state.getData(DataTickets.ENTITY) instanceof net.minecraft.world.entity.player.Player flier
				&& IronManMk3Flight.hulkbusterOffsets(flier, state.getPartialTick(), FLIGHT_OFFSETS)) {
			for (int k = 0; k < 4; k++) {
				final int o = k * 3;
				getBone(FLIGHT_BONES[k]).ifPresent(b -> {
					b.setRotX(b.getRotX() - FLIGHT_OFFSETS[o]);
					b.setRotY(b.getRotY() - FLIGHT_OFFSETS[o + 1]);
					b.setRotZ(b.getRotZ() + FLIGHT_OFFSETS[o + 2]);
				});
			}
			for (int k = 0; k < 2; k++) {
				final float straighten = FLIGHT_OFFSETS[12 + k];
				getBone(FOREARM_BONES[k]).ifPresent(b -> b.setRotX(b.getRotX() - straighten));
			}
		}
		// v0.18.12: while the drone fits a limb the suit stands still and the new one hangs straight (the clip knows no other pose)
		com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.Job swap = com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.on(state.getData(DataTickets.ENTITY), state.getPartialTick());
		float still = com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.still(swap);
		if (still > 0f) {
			for (String name : BODY_BONES) {
				hold(name, 1f - still);
			}
		}
		if (swap != null && swap.pod().part() > com.projecthero.mod.ironman.HulkbusterParts.TORSO) {
			float free = 1f - com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.still(swap);
			for (String name : LIMB_BONES[swap.pod().part() - com.projecthero.mod.ironman.HulkbusterParts.LARM]) {
				hold(name, free);
			}
		}
	}

	private static final String[] BODY_BONES = { "root", "hips", "waist", "flinch", "chest" };

	/** Leaves the bone this much of its pose. */
	private void hold(String name, float free) {
		getBone(name).ifPresent(b -> {
			b.updateRotation(b.getRotX() * free, b.getRotY() * free, b.getRotZ() * free);
			b.updatePosition(b.getPosX() * free, b.getPosY() * free, b.getPosZ() * free);
		});
	}
}
