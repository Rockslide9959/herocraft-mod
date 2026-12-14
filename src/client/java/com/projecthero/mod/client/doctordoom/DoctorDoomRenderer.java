package com.projecthero.mod.client.doctordoom;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.eyebeam.EyeBeamFx;
import com.projecthero.mod.doctordoom.entity.DoctorDoomEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Doctor Doom -- the player rig (wide arms) in the user's PlanetMinecraft skin ("Doctor Doom (Avengers: Doomsday)" by
 * M_X, planetminecraft.com/skin/doctor-doom-avengers-doomsday-7075602; the painted cape removed from the back, the real cape is
 * {@link DoomCapeLayer}), posed from his synced action. On top: green eyes at full brightness; the cracked mask from Fury (phase 4,
 * a second texture); the force-field dome; the gauntlet beam (the shared eye-beam look, from his right gauntlet); a gold aura as
 * God Emperor; time clones flicker.
 */
public final class DoctorDoomRenderer extends HumanoidMobRenderer<DoctorDoomEntity, DoctorDoomRenderer.Model> {
	static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom.png");
	static final ResourceLocation CRACKED = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom_cracked.png");
	static final ResourceLocation GLOW = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom_glow.png");
	static final ResourceLocation CRACKED_GLOW = ProjectHeroMod.id("textures/entity/doctor_doom/doctor_doom_cracked_glow.png");
	static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/doctor_doom/white.png");
	/** His gauntlet beam: green. */
	public static final EyeBeamFx.Style BEAM = new EyeBeamFx.Style(0x1EC83A, 0x3CFF6A, 0xA8FFB8, 0xF0FFF0, 0.12f, 0.04f,
			new DustParticleOptions(new Vector3f(0.3f, 1f, 0.45f), 0.8f), ParticleTypes.GLOW, 3f, 4f);

	public DoctorDoomRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.6f);
		addLayer(new DoomCapeLayer(this));
		addLayer(new Glow(this));
		addLayer(new Aura(this));
	}

	@Override
	public ResourceLocation getTextureLocation(DoctorDoomEntity e) {
		return e.cracked() ? CRACKED : SKIN;
	}

	@Override
	protected RenderType getRenderType(DoctorDoomEntity e, boolean visible, boolean translucent, boolean glowing) {
		if (e.isClone()) {
			return RenderType.entityTranslucent(getTextureLocation(e));
		}
		return super.getRenderType(e, visible, translucent, glowing);
	}

	@Override
	public void render(DoctorDoomEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		// a time clone flickers: gone for a frame or two now and then
		if (e.isClone() && ((e.tickCount + e.getId() * 7) % 23) < 2) {
			return;
		}
		super.render(e, yaw, pt, pose, buffers, light);
		if (e.shieldUp()) {
			dome(e, pt, pose, buffers);
		}
		beam(e, pt);
	}

	private void dome(DoctorDoomEntity e, float pt, PoseStack pose, MultiBufferSource buffers) {
		float t = e.tickCount + pt;
		float r = 1.55f * e.getScale();
		pose.pushPose();
		pose.translate(0, 1.0 * e.getScale(), 0);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
		int a = (int) (70 + 30 * Mth.sin(t * 0.25f));
		int lat = 10, lon = 16;
		PoseStack.Pose p = pose.last();
		for (int i = 0; i < lat; i++) {
			double th0 = Math.PI * i / lat, th1 = Math.PI * (i + 1) / lat;
			for (int j = 0; j < lon; j++) {
				double ph0 = Math.PI * 2 * j / lon + t * 0.01, ph1 = Math.PI * 2 * (j + 1) / lon + t * 0.01;
				int alpha = (i + j) % 2 == 0 ? a : (int) (a * 0.7);
				sv(vc, p, r, th0, ph0, alpha);
				sv(vc, p, r, th0, ph1, alpha);
				sv(vc, p, r, th1, ph1, alpha);
				sv(vc, p, r, th1, ph0, alpha);
			}
		}
		pose.popPose();
	}

	private static void sv(VertexConsumer vc, PoseStack.Pose p, float r, double th, double ph, int alpha) {
		float x = (float) (Math.sin(th) * Math.cos(ph)), y = (float) Math.cos(th), z = (float) (Math.sin(th) * Math.sin(ph));
		vc.addVertex(p, x * r, y * r, z * r).setColor(70, 255, 120, alpha).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
				.setNormal(p, x, y, z);
	}

	private void beam(DoctorDoomEntity e, float pt) {
		byte a = e.action();
		int el = e.tickCount - e.actionStartTick();
		boolean on = a == DoctorDoomEntity.BEAM && el >= DoctorDoomEntity.BEAM_CHARGE && el <= DoctorDoomEntity.BEAM_END
				|| a == DoctorDoomEntity.COMBO && el >= DoctorDoomEntity.COMBO_T && el <= DoctorDoomEntity.COMBO_END - 6;
		Vec3 aim = e.aim();
		if (!on || aim.lengthSqr() < 1.0e-4 || BeamClashClient.hides(e)) {
			return;
		}
		Vec3 hand = e.gauntlet(true);
		Vec3 lerp = new Vec3(Mth.lerp(pt, e.xo, e.getX()) - e.getX(), Mth.lerp(pt, e.yo, e.getY()) - e.getY(), Mth.lerp(pt, e.zo, e.getZ()) - e.getZ());
		hand = hand.add(lerp);
		Vec3 dir = aim.subtract(hand);
		if (dir.lengthSqr() < 1.0e-4) {
			return;
		}
		Vec3 side = dir.normalize().cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-4 ? new Vec3(0.05, 0, 0) : side.normalize().scale(0.05);
		EyeBeamFx.twinFrom(e.position(), hand.add(side), hand.subtract(side), EyeBeamFx.Hit.at(aim), BEAM, 3.2f, 1f);
	}

	/** The player rig, posed from his action. */
	public static final class Model extends PlayerModel<DoctorDoomEntity> {
		public Model(ModelPart root) {
			super(root, false);
		}

		@Override
		public void setupAnim(DoctorDoomEntity e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, limbSwing * 0.3f, limbSwingAmount * 0.3f, age, headYaw, headPitch);
			byte a = e.action();
			float el = e.tickCount - e.actionStartTick();
			float pitch = headPitch * Mth.DEG_TO_RAD;
			// hovering: legs together, toes down, a slow drift
			rightLeg.xRot = 0.12f + Mth.sin(age * 0.07f) * 0.04f;
			leftLeg.xRot = 0.05f + Mth.sin(age * 0.07f + 1f) * 0.04f;
			rightLeg.zRot = 0.03f;
			leftLeg.zRot = -0.03f;
			float forward = -Mth.HALF_PI + pitch;
			switch (a) {
				case DoctorDoomEntity.BEAM, DoctorDoomEntity.GRAB, DoctorDoomEntity.GRAB_HOLD, DoctorDoomEntity.STEAL -> {
					rightArm.xRot = forward;
					rightArm.yRot = -0.1f + head.yRot;
					leftArm.xRot = 0.1f;
					leftArm.zRot = -0.25f;
				}
				case DoctorDoomEntity.BOLTS, DoctorDoomEntity.COMBO, DoctorDoomEntity.STOLEN -> {
					rightArm.xRot = forward;
					leftArm.xRot = forward;
					rightArm.yRot = -0.25f + head.yRot;
					leftArm.yRot = 0.25f + head.yRot;
				}
				case DoctorDoomEntity.BIND, DoctorDoomEntity.DEMONS, DoctorDoomEntity.CLONES -> {
					float wave = Mth.sin(el * 0.4f) * 0.25f;
					rightArm.xRot = -1.2f + wave;
					leftArm.xRot = -1.2f - wave;
					rightArm.zRot = 0.5f;
					leftArm.zRot = -0.5f;
				}
				case DoctorDoomEntity.MISSILES, DoctorDoomEntity.BOTS, DoctorDoomEntity.SHIELD -> {
					rightArm.xRot = -0.3f;
					leftArm.xRot = -0.3f;
					rightArm.zRot = 0.9f;
					leftArm.zRot = -0.9f;
				}
				case DoctorDoomEntity.TRANSITION, DoctorDoomEntity.KNEEL, DoctorDoomEntity.STARFALL, DoctorDoomEntity.UNMAKE, DoctorDoomEntity.ARRIVE -> {
					// arms raised wide: "Doom wills it"
					rightArm.xRot = -2.6f + Mth.sin(age * 0.2f) * 0.05f;
					leftArm.xRot = -2.6f - Mth.sin(age * 0.2f) * 0.05f;
					rightArm.zRot = 0.45f;
					leftArm.zRot = -0.45f;
					head.xRot = -0.35f;
				}
				case DoctorDoomEntity.TELEPORT -> {
					rightArm.xRot = -1.9f;
					leftArm.xRot = 0.3f;
				}
				case DoctorDoomEntity.STAGGER -> {
					rightArm.xRot = 0.5f;
					leftArm.xRot = 0.5f;
					rightArm.zRot = 0.4f;
					leftArm.zRot = -0.4f;
					head.xRot = 0.5f;
				}
				case DoctorDoomEntity.DEFEATED -> {
					rightArm.xRot = 0.2f;
					leftArm.xRot = -0.6f;
					head.xRot = 0.7f;
					rightLeg.xRot = -1.2f;
					leftLeg.xRot = 0.3f;
				}
				default -> {
					// idle: one hand at the hip, cape arm loose
					rightArm.xRot = 0.05f + Mth.sin(age * 0.06f) * 0.04f;
					leftArm.xRot = -0.15f;
					leftArm.zRot = -0.35f;
				}
			}
			hat.copyFrom(head);
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
			rightPants.copyFrom(rightLeg);
			leftPants.copyFrom(leftLeg);
			jacket.copyFrom(body);
		}
	}

	/** His eyes at full brightness (and the crack's red glow in Fury). */
	static final class Glow extends RenderLayer<DoctorDoomEntity, Model> {
		Glow(RenderLayerParent<DoctorDoomEntity, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, DoctorDoomEntity e, float limbSwing, float limbSwingAmount, float pt,
				float age, float headYaw, float headPitch) {
			if (e.action() == DoctorDoomEntity.DEFEATED) {
				return;
			}
			VertexConsumer vc = buffers.getBuffer(RenderType.eyes(e.cracked() ? CRACKED_GLOW : GLOW));
			getParentModel().renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		}
	}

	/** God Emperor: a gold shell of light. A clone: a faint green one. */
	static final class Aura extends RenderLayer<DoctorDoomEntity, Model> {
		Aura(RenderLayerParent<DoctorDoomEntity, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, DoctorDoomEntity e, float limbSwing, float limbSwingAmount, float pt,
				float age, float headYaw, float headPitch) {
			boolean god = e.god();
			if (!god && !e.isClone()) {
				return;
			}
			float pulse = 0.5f + 0.5f * Mth.sin((age + pt) * 0.2f);
			int alpha = (int) ((god ? 70 : 50) + pulse * 40);
			int color = god ? (alpha << 24) | 0xFFD040 : (alpha << 24) | 0x40FF70;
			pose.pushPose();
			pose.scale(1.08f, 1.04f, 1.08f);
			pose.translate(0, -0.03f, 0);
			VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
			getParentModel().renderToBuffer(pose, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, color);
			pose.popPose();
		}
	}
}
