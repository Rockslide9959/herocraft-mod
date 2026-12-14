package com.projecthero.mod.client.space.rocket;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.rocket.RocketEntity;
import com.projecthero.mod.space.rocket.RocketMath;
import com.projecthero.mod.space.rocket.RocketMath.Phase;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.18.2: draws the rocket (model: {@code scratchpad/rocket_v0182_model.js}). Everything moves in code: the parts dropping into place,
 * the folding feet and ladder, the cape, the flame, and the crew's faces in the four portholes (so a Hulk fits too).
 */
public class RocketRenderer extends GeoEntityRenderer<RocketEntity> {
	private static final ResourceLocation GEO = ProjectHeroMod.id("geo/rocket.geo.json"), TEXTURE = ProjectHeroMod.id("textures/entity/rocket.png"),
			ANIMATION = ProjectHeroMod.id("animations/rocket.animation.json"), WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
	private static final String[] STAGES = { "engine", "fins", "hull", "head" };
	/** Which porthole each seat looks out of, in degrees from the front. */
	private static final float[] PORTS = { -45, 45, -90, 90 };
	private static final int CAPE = 8;

	public RocketRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model());
		shadowRadius = 1.6f;
		addRenderLayer(new AutoGlowingGeoLayer<>(this));
	}

	/** 0 = standing on its feet with the ladder down, 1 = all folded away. */
	static float folded(RocketEntity e, float pt) {
		float t = e.phaseTick() + pt;
		return switch (e.phase()) {
			case PARKED -> 0;
			case COUNTDOWN -> 0;
			case ASCENT -> Mth.clamp((t - 45) / 40, 0, 1); // v0.18.7: the slower minute-long climb is clear of the pad later
			case CRUISE -> 1;
			case DESCENT -> 1 - Mth.clamp((t - (RocketMath.DESCENT - 70)) / 30, 0, 1);
		};
	}

	private static final class Model extends GeoModel<RocketEntity> {
		@Override
		public ResourceLocation getModelResource(RocketEntity e) {
			return GEO;
		}

		@Override
		public ResourceLocation getTextureResource(RocketEntity e) {
			return TEXTURE;
		}

		@Override
		public ResourceLocation getAnimationResource(RocketEntity e) {
			return ANIMATION;
		}

		private void bone(String name, float y, float rx, float rz) {
			getBone(name).ifPresent(b -> {
				b.setPosY(y);
				b.setRotX(rx);
				b.setRotZ(rz);
			});
		}

		@Override
		public void setCustomAnimations(RocketEntity e, long id, AnimationState<RocketEntity> s) {
			float pt = s.getPartialTick(), age = e.tickCount + pt, thrust = e.thrust(pt), fold = folded(e, pt);
			int stage = e.stage();
			float drop = Mth.clamp((age - e.builtAt) / 10, 0, 1), off = e.builtAt > 1 ? (1 - drop * drop) * 36 : 0;
			for (int i = 0; i < STAGES.length; i++) {
				int at = i + 1;
				getBone(STAGES[i]).ifPresent(b -> {
					b.setHidden(stage < at);
					b.setPosY(stage == at ? off : 0);
				});
			}
			bone("root", stage == 1 ? -8.5f : 0, 0, 0); // the engine alone sits on the pad
			float lad = e.phase() == Phase.COUNTDOWN ? Mth.clamp((e.phaseTick() + pt - 20) / 40, 0, 1) : e.phase() == Phase.PARKED ? 0 : Math.max(fold, e.phase() == Phase.ASCENT ? 1 : 0);
			bone("ladder_low", lad * 34, 0, 0);
			bone("gimbal", 0, thrust * 0.03f * Mth.sin(age * 0.9f), thrust * 0.03f * Mth.cos(age * 1.1f));
			for (int k = 0; k < 4; k++) {
				bone("leg" + k, fold * 9, 0, 0);
				for (int q = 0; q < 4; q++) {
					bone("pad" + k + q + "f", 0, fold * 1.5f, 0);
				}
			}
			// the cape hangs and stirs; the climb presses it flat and makes it snap; coming down, the air lifts it
			Phase p = e.phase();
			float t = e.phaseTick() + pt, lift = 0, wave = 0.035f, speed = 0.07f;
			if (p == Phase.ASCENT) {
				wave = 0.16f;
				speed = 0.9f;
				lift = 0.12f;
			} else if (p == Phase.CRUISE) {
				wave = 0.1f;
				speed = 0.16f;
				lift = 0.22f;
			} else if (p == Phase.DESCENT) {
				float k = 1 - Mth.clamp((t - (RocketMath.DESCENT - 45)) / 45, 0, 1);
				lift = 0.06f + 1.5f * k;
				wave = 0.05f + 0.14f * k;
				speed = 0.07f + 0.7f * k;
			} else if (thrust > 0) {
				wave = 0.12f;
				speed = 0.8f;
				lift = 0.35f * thrust;
			}
			for (int i = 0; i < CAPE; i++) {
				float out = lift * (i == 0 ? 0.75f : 0.06f) + wave * (i == 0 ? 0.35f : 1) * Mth.sin(age * speed - i * 0.95f) + (i == 0 ? wave * 0.4f : 0);
				bone("cape" + i, 0, -out, wave * 0.22f * Mth.sin(age * speed * 0.63f - i * 0.6f));
			}
		}
	}

	@Override
	public void render(RocketEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.player.getVehicle() == e && !RocketCamera.outside()) {
			return; // not from inside the cockpit (vanilla always draws what you ride, whatever shouldRender says)
		}
		pose.pushPose();
		float thrust = e.thrust(pt);
		if (e.flying() && e.getY() - e.ground().y > 30) {
			light = LightTexture.pack(5, 15); // far above the world there is no light to read
		}
		if (e.phase() == Phase.CRUISE) {
			Vec3 h = e.heading();
			pose.translate(0, 6.5, 0);
			pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), h.toVector3f()));
			pose.translate(0, -6.5, 0);
			light = LightTexture.pack(6, 13);
		} else if (e.phase() == Phase.COUNTDOWN && thrust > 0 || e.phase() == Phase.ASCENT && e.phaseTick() < 100) {
			float a = e.tickCount + pt;
			pose.translate(0.025 * thrust * Mth.sin(a * 5.1f), 0, 0.025 * thrust * Mth.cos(a * 4.3f)); // it rattles
		}
		pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot())); // from here the front is +Z
		super.render(e, yaw, pt, pose, buffers, light);
		if (e.stage() >= RocketEntity.COMPLETE) {
			int seat = 0;
			for (Entity p : e.getPassengers()) {
				if (p instanceof AbstractClientPlayer c && seat < PORTS.length) {
					face(c, PORTS[seat++], pose, buffers);
				}
			}
		}
		if (thrust > 0) {
			flame(e, thrust, e.tickCount + pt, pose, buffers);
		}
		pose.popPose();
	}

	/** A crew member's face (and hat layer) against the glass. */
	private static void face(AbstractClientPlayer p, float angle, PoseStack pose, MultiBufferSource buffers) {
		ResourceLocation skin = p.getSkin().texture();
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(angle));
		for (int layer = 0; layer < 2; layer++) {
			VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
			float z = (24.05f + layer * 0.12f) / 16, u = layer == 0 ? 8 / 64f : 40 / 64f, h = 4 / 16f;
			float[][] q = { { -h, 113 / 16f, 0, 1 }, { h, 113 / 16f, 1, 1 }, { h, 121 / 16f, 1, 0 }, { -h, 121 / 16f, 0, 0 } };
			for (float[] c : q) {
				v.addVertex(pose.last(), c[0], c[1], z).setColor(255, 255, 255, 255).setUv(u + c[2] * 8 / 64f, (8 + c[3] * 8) / 64f).setOverlay(OverlayTexture.NO_OVERLAY)
						.setLight(LightTexture.pack(13, 10)).setNormal(pose.last(), 0, 1, 0);
			}
		}
		pose.popPose();
	}

	/** A blocky flame: white core, yellow, orange, red, each shell a stack of boxes that change size every tick. */
	private static void flame(RocketEntity e, float thrust, float age, PoseStack pose, MultiBufferSource buffers) {
		float length = (e.phase() == Phase.ASCENT ? 10 : e.phase() == Phase.CRUISE ? 4 : 6.5f) * thrust;
		int tick = (int) age;
		int[] colours = { 0xFFFFFFF0, 0xF0FFE070, 0xC0FF9A2A, 0x80E8431C };
		float[] widths = { 0.28f, 0.46f, 0.62f, 0.78f }, lengths = { 0.45f, 0.7f, 0.88f, 1 };
		VertexConsumer v = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
		int n = 9;
		for (int s = 0; s < 4; s++) {
			for (int i = 0; i < n; i++) {
				float k = i / (float) n, len = length * lengths[s] / n, wob = 0.85f + 0.3f * hash(tick, i, s);
				float w = widths[s] * (0.75f + 0.75f * Mth.sin((0.22f + 0.78f * k) * Mth.PI)) * (1 - 0.55f * k) * wob * (0.55f + 0.45f * thrust);
				float y1 = 0.75f - i * len, y0 = y1 - len;
				box(v, pose, w, y0, y1, colours[s]);
			}
		}
	}

	private static float hash(int a, int b, int c) {
		int h = a * 73856093 ^ b * 19349663 ^ c * 83492791;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 1023) / 1023f;
	}

	private static void box(VertexConsumer v, PoseStack pose, float w, float y0, float y1, int argb) {
		float[][] c = { { -w, -w }, { w, -w }, { w, w }, { -w, w } };
		for (int i = 0; i < 4; i++) {
			float[] a = c[i], b = c[(i + 1) % 4];
			vert(v, pose, a[0], y0, a[1], argb);
			vert(v, pose, b[0], y0, b[1], argb);
			vert(v, pose, b[0], y1, b[1], argb);
			vert(v, pose, a[0], y1, a[1], argb);
		}
		for (float[] a : c) {
			vert(v, pose, a[0], y0, a[1], argb);
		}
	}

	private static void vert(VertexConsumer v, PoseStack pose, float x, float y, float z, int argb) {
		v.addVertex(pose.last(), x, y, z).setColor(argb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
	}
}
