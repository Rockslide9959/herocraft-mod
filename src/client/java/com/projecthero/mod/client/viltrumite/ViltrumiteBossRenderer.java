package com.projecthero.mod.client.viltrumite;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.viltrumite.ViltrumKind;
import com.projecthero.mod.viltrumite.ViltrumiteBossEntity;
import com.projecthero.mod.viltrumite.ViltrumiteEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * v0.18.8: the Scout and Thula on GeckoLib (the other six named ones moved to the player model with PlanetMinecraft skins,
 * {@link ViltrumiteRenderer#PLAYER_MODEL_BOSSES}; their rigs are gone, so the loops below skip them). Each has its own rig ({@code geo/viltrumite/<id>.geo.json}, made by
 * {@code scratchpad/viltrumite_v0188/gen_viltrumite_boss_models.js}): the player shape with the v0.18.7 skin's UVs plus capes, hair,
 * beards, pauldrons, Conquest's armour and Thragg's Grand Regent cape. No keyframed clips: the bones are posed every frame from the
 * entity's synced pose id ({@link ViltrumitePoses}, the same table the soldiers use), the head follows the look, the cape streams
 * back with speed. Conquest's {@code armour_*} bones hide once his armour comes off; Thragg is drawn 1.55x, Kregg 1.15x, Conquest
 * 1.12x ({@link ViltrumKind#scale}).
 */
public class ViltrumiteBossRenderer extends GeoEntityRenderer<ViltrumiteBossEntity> {
	public ViltrumiteBossRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model());
		this.shadowRadius = 0.5f;
	}

	/** The file name for {@code k} ({@code scout} for the scout, else the kind id). */
	static String file(ViltrumKind k) {
		return k == ViltrumKind.SCOUT ? "scout" : k.id;
	}

	static final class Model extends GeoModel<ViltrumiteBossEntity> {
		private static final Map<ViltrumKind, ResourceLocation> GEO = new EnumMap<>(ViltrumKind.class), TEX = new EnumMap<>(ViltrumKind.class);
		private static final ResourceLocation ANIM = ProjectHeroMod.id("animations/viltrumite_boss.animation.json");
		static {
			for (ViltrumKind k : ViltrumKind.values()) {
				if (k != ViltrumKind.REGULAR && !ViltrumiteRenderer.PLAYER_MODEL_BOSSES.contains(k)) {
					GEO.put(k, ProjectHeroMod.id("geo/viltrumite/" + file(k) + ".geo.json"));
					TEX.put(k, ProjectHeroMod.id("textures/entity/viltrumite/boss/" + file(k) + ".png"));
				}
			}
		}

		@Override
		public ResourceLocation getModelResource(ViltrumiteBossEntity v) {
			return GEO.get(v.kind());
		}

		@Override
		public ResourceLocation getTextureResource(ViltrumiteBossEntity v) {
			return TEX.get(v.kind());
		}

		@Override
		public ResourceLocation getAnimationResource(ViltrumiteBossEntity v) {
			return ANIM;
		}

		@Override
		public void setCustomAnimations(ViltrumiteBossEntity v, long instanceId, AnimationState<ViltrumiteBossEntity> state) {
			float age = v.tickCount + state.getPartialTick();
			int pose = v.pose();
			float[] a = ViltrumitePoses.arms(pose, age);
			float[] l = ViltrumitePoses.legs(pose, age);
			// GeckoLib bones turn the other way round x and y from a vanilla ModelPart
			rot("right_arm", -a[0], -a[1], a[2]);
			rot("left_arm", -a[3], -a[4], a[5]);
			rot("right_leg", -l[0], 0, l[2]);
			rot("left_leg", -l[1], 0, l[3]);
			EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
			float yaw = data == null ? 0f : Mth.clamp(data.netHeadYaw(), -60f, 60f), pitch = data == null ? 0f : Mth.clamp(data.headPitch(), -45f, 45f);
			if (pose == ViltrumiteEntity.POSE_DIVE) {
				pitch = -50f; // looking where he is going
			} else if (pose == ViltrumiteEntity.POSE_KNEEL) {
				pitch = 30f;
			}
			rot("head", -pitch * Mth.DEG_TO_RAD, -yaw * Mth.DEG_TO_RAD, 0);
			// the cape: hangs a little back, streams out with speed, ripples
			Vec3 motion = new Vec3(v.getX() - v.xo, v.getY() - v.yo, v.getZ() - v.zo);
			float speed = (float) motion.length();
			float back = 0.08f + Mth.clamp(speed * 2.4f, 0f, 1.25f) + Mth.sin(age * 0.21f) * (0.03f + speed * 0.12f);
			if (pose == ViltrumiteEntity.POSE_DIVE || pose == ViltrumiteEntity.POSE_RISE) {
				back = Math.max(back, 0.6f);
			}
			rot("cape", -back, 0, Mth.sin(age * 0.13f) * 0.03f);
			boolean off = v.armourOff();
			for (String b : new String[] { "armour_body", "armour_r", "armour_l", "armour_legs" }) {
				getAnimationProcessor().getBone(b);
				GeoBone bone = getAnimationProcessor().getBone(b);
				if (bone != null) {
					bone.setHidden(off);
				}
			}
		}

		private void rot(String name, float x, float y, float z) {
			GeoBone b = getAnimationProcessor().getBone(name);
			if (b != null) {
				b.setRotX(x);
				b.setRotY(y);
				b.setRotZ(z);
			}
		}
	}

	@Override
	public void preRender(PoseStack poseStack, ViltrumiteBossEntity v, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer, boolean isReRender,
			float partialTick, int packedLight, int packedOverlay, int colour) {
		super.preRender(poseStack, v, model, buffers, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
		if (!isReRender) {
			float s = v.kind().scale() * 0.9375f;
			poseStack.scale(s, s, s);
		}
	}

	@Override
	protected void applyRotations(ViltrumiteBossEntity v, PoseStack pose, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
		super.applyRotations(v, pose, ageInTicks, rotationYaw, partialTick, nativeScale);
		int p = v.pose();
		Vec3 motion = new Vec3(v.getX() - v.xo, v.getY() - v.yo, v.getZ() - v.zo);
		float lean = ViltrumitePoses.lean(p, motion.length());
		if (p == ViltrumiteEntity.POSE_KNEEL) {
			pose.translate(0, -0.45, 0);
		}
		if (lean != 0f) {
			// after the yaw turn the front faces +z (as in the vanilla renderer): a positive x turn tips him forward round the waist
			pose.translate(0, 0.9, 0);
			pose.mulPose(Axis.XP.rotationDegrees(lean));
			pose.translate(0, -0.9, 0);
		}
		if (p != ViltrumiteEntity.POSE_DIVE && p != ViltrumiteEntity.POSE_KNEEL && v.tickCount > 0) {
			pose.translate(0, Mth.sin((v.tickCount + partialTick) * 0.08f) * 0.04f, 0); // the hover bob
		}
	}
}
