package com.projecthero.mod.client.sentinel;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.client.eyebeam.EyeBeamFx;
import com.projecthero.mod.sentinel.entity.MasterMoldEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Master Mold: the body ({@link MasterMoldModel}), and its Purge Beam: threads of light from every burning pair of eyes run together
 * in a growing knot before its face, and from there the shared solid eye beam goes out.
 */
final class MasterMoldRenderer extends GeoEntityRenderer<MasterMoldEntity> {
	private static final int GOLD = 0xFFC23C, HOT = 0xFFF2C0, MAGENTA = 0xE82CC4;
	/** The bones with light on them (gen.js prints the list): the glow pass draws only these, not the whole body a second time. */
	private static final Set<String> GLOWING = Set.of("a3_thigh", "b3_thigh", "l_leg", "b2_shin", "b2_guts", "maw", "grin0", "grin1", "grin2",
			"b3_jaw", "unit", "light_r", "a2_light", "b2_light", "b3_chest", "b3_back", "a2_shoulder", "b2_shoulder", "e0", "e1", "e2", "e3", "e4", "e5",
			"e6", "e7", "e8", "e9", "e10", "e11", "e12", "e13", "e14", "e15", "e16", "c1", "c1_hand", "c2", "c2_hand", "b3_stub", "b3_fore");
	private static final int ORB_SIDES = 20;
	private static final Vector3f UP = new Vector3f(0f, 1f, 0f);
	private boolean glowPass;

	MasterMoldRenderer(EntityRendererProvider.Context context) {
		super(context, new MasterMoldModel());
		this.shadowRadius = 2.6f;
		addRenderLayer(new AutoGlowingGeoLayer<>(this) {
			@Override
			public void render(PoseStack poseStack, MasterMoldEntity e, BakedGeoModel model, RenderType type, MultiBufferSource buffers, VertexConsumer buffer,
					float partialTick, int light, int overlay) {
				glowPass = true;
				try {
					super.render(poseStack, e, model, type, buffers, buffer, partialTick, light, overlay);
				} finally {
					glowPass = false;
				}
			}
		});
	}

	@Override
	public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int light, int overlay, int colour) {
		if (!glowPass || GLOWING.contains(bone.getName())) {
			super.renderCubesOfBone(poseStack, bone, buffer, light, overlay, colour);
		}
	}

	/** Light has no shaded side: the glow is drawn as if every face looked up. */
	@Override
	public void createVerticesOfQuad(GeoQuad quad, Matrix4f pose, Vector3f normal, VertexConsumer buffer, int light, int overlay, int colour) {
		super.createVerticesOfQuad(quad, pose, glowPass ? UP : normal, buffer, light, overlay, colour);
	}

	/** No red tint while it dies: it would hide the heads going dark. */
	@Override
	public int getPackedOverlay(MasterMoldEntity e, float u, float partialTick) {
		return e.isDeadOrDying() ? OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(false)) : super.getPackedOverlay(e, u, partialTick);
	}

	@Override
	protected float getDeathMaxRotation(MasterMoldEntity animatable) {
		return 0.0f;
	}

	@Override
	public void render(MasterMoldEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
		super.render(entity, yaw, partialTick, poseStack, buffers, light);
		byte beam = entity.beamState();
		if (beam != 0 && !entity.isDeadOrDying()) {
			renderBeam(entity, beam, partialTick, poseStack, buffers);
		}
	}

	private void renderBeam(MasterMoldEntity entity, byte beam, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
		Vec3 base = new Vec3(Mth.lerp(partialTick, entity.xo, entity.getX()), Mth.lerp(partialTick, entity.yo, entity.getY()),
				Mth.lerp(partialTick, entity.zo, entity.getZ()));
		Vec3 cam = entityRenderDispatcher.camera.getPosition().subtract(base);
		PoseStack.Pose pose = poseStack.last();
		Vec3 knot = entity.beamOrigin().subtract(entity.position());
		Vec3 end = entity.beamTarget().subtract(base);
		if (beam == 2) {
			// v0.18.11: the shared eye-beam look; the first state stays a thin aiming line
			Vec3 eye = knot.add(base), to = end.add(base);
			EyeBeamFx.from(entity, 0, entity, EyeBeamFx.PURGE, new Vec3[] { eye }, null, EyeBeamFx.faceAt(to, to.subtract(eye).normalize()), 6f, 1f);
		}
		float t = entity.beamTicks + partialTick;
		float gather = Mth.clamp(t / 26f, 0f, 1f), flicker = 0.85f + 0.15f * Mth.sin((entity.tickCount + partialTick) * 1.9f);
		List<Vec3> eyes = eyes(entity);
		// all glow first, then all core -- interleaving the two buffers crashes (see BeamDraw#beam)
		VertexConsumer glow = buffers.getBuffer(RenderType.debugQuads());
		if (beam == 1) {
			BeamDraw.beam(glow, true, pose, knot, end, cam, 0.05f, 0xFF3060, flicker * 0.6f);
		}
		for (int i = 0; i < eyes.size(); i++) { // one pair of eyes after another joins in
			float on = Mth.clamp(gather * 2.2f - i * 1.2f / eyes.size(), 0f, 1f);
			if (on > 0f) {
				Vec3 a = eyes.get(i), tip = a.lerp(knot, on);
				BeamDraw.segment(glow, pose, a, tip, cam, 0.05f, 0.11f * on, GOLD, 0.3f * flicker, 0.55f * flicker);
			}
		}
		float r = (0.1f + 0.5f * gather * gather) * (beam == 2 ? 1.2f : 1f) * (0.94f + 0.06f * Mth.sin(t * 2.3f));
		VertexConsumer hot = buffers.getBuffer(RenderType.lightning());
		if (beam == 1) {
			BeamDraw.beam(hot, false, pose, knot, end, cam, 0.05f, 0xFF8090, flicker);
		}
		for (int i = 0; i < eyes.size(); i++) {
			float on = Mth.clamp(gather * 2.2f - i * 1.2f / eyes.size(), 0f, 1f);
			if (on > 0f) {
				Vec3 a = eyes.get(i);
				BeamDraw.segment(hot, pose, a, a.lerp(knot, on), cam, 0.018f, 0.045f * on, HOT, 0.5f, 0.9f);
				// a bright bead running down the thread
				float u = ((t * 0.09f + i * 0.37f) % 1f) * on;
				orb(hot, pose, a.lerp(knot, u), cam, 0.12f, HOT, 1f);
			}
		}
		// last, and each a little nearer than the one before: they write depth
		orb(hot, pose, knot, cam, r * 2.1f, MAGENTA, 0.75f * gather);
		Vec3 near = cam.subtract(knot).normalize().scale(0.03);
		orb(hot, pose, knot.add(near), cam, r * 1.35f, GOLD, gather);
		orb(hot, pose, knot.add(near.scale(2)), cam, r * 0.75f, 0xFFFFFF, gather);
	}

	/** A round, soft light facing the camera: full in the middle, nothing at the rim. */
	private static void orb(VertexConsumer vc, PoseStack.Pose pose, Vec3 at, Vec3 cam, float r, int rgb, float alpha) {
		Vec3 view = cam.subtract(at);
		Vec3 side = view.cross(new Vec3(0, 1, 0));
		if (r <= 0f || side.lengthSqr() < 1.0e-6) {
			return;
		}
		Vec3 right = side.normalize(), up = right.cross(view).normalize();
		int red = rgb >> 16 & 0xFF, green = rgb >> 8 & 0xFF, blue = rgb & 0xFF;
		float[][] rings = { { 0f, 1f }, { 0.35f, 0.8f }, { 0.68f, 0.28f }, { 1f, 0f } }; // how far out, how bright
		for (int k = 0; k < ORB_SIDES; k++) {
			float a = k * Mth.TWO_PI / ORB_SIDES, b = (k + 1) * Mth.TWO_PI / ORB_SIDES;
			Vec3 da = right.scale(Mth.cos(a) * r).add(up.scale(Mth.sin(a) * r)), db = right.scale(Mth.cos(b) * r).add(up.scale(Mth.sin(b) * r));
			for (int i = 0; i + 1 < rings.length; i++) {
				Vec3[] p = { at.add(da.scale(rings[i][0])), at.add(da.scale(rings[i + 1][0])), at.add(db.scale(rings[i + 1][0])), at.add(db.scale(rings[i][0])) };
				int in = (int) (alpha * rings[i][1] * 255), out = (int) (alpha * rings[i + 1][1] * 255);
				for (int v = 0; v < 8; v++) { // both windings: the lightning type hides back faces
					int c = v < 4 ? v : 7 - v;
					vc.addVertex(pose.pose(), (float) p[c].x, (float) p[c].y, (float) p[c].z).setColor(red, green, blue, c == 0 || c == 3 ? in : out);
				}
			}
		}
	}

	/** Every pair of eyes that burns and looks forward, as the body was just drawn (relative to its feet). */
	private List<Vec3> eyes(MasterMoldEntity entity) {
		List<Vec3> out = new ArrayList<>();
		Vec3 look = Vec3.directionFromRotation(0, entity.yBodyRot);
		for (int i = 0; i < MasterMoldEntity.HEADS; i++) {
			GeoBone b = getGeoModel().getAnimationProcessor().getBone(MasterMoldModel.EYE_BONE[i]);
			if (b == null || b.isHidden() || !b.isTrackingMatrices()) {
				continue;
			}
			// the matrix ends at the bone's joint, which sits between the eyes
			Vector4f v = b.getLocalSpaceMatrix().transform(new Vector4f(0f, 0f, 0f, 1f));
			Vec3 at = new Vec3(v.x, v.y, v.z);
			if (at.dot(look) > 0.0) {
				out.add(at);
			}
		}
		return out;
	}

	/** Don't cull the beam (or the parts that reach out of the hit-box) just because the box is off-screen. */
	@Override
	public boolean shouldRender(MasterMoldEntity entity, Frustum frustum, double camX, double camY, double camZ) {
		if (super.shouldRender(entity, frustum, camX, camY, camZ)) {
			return true;
		}
		if (!entity.shouldRender(camX, camY, camZ)) {
			return false;
		}
		AABB box = entity.getBoundingBox().inflate(3.0, 1.0, 3.0);
		if (entity.beamState() != 0) {
			Vec3 tip = entity.beamTarget();
			box = box.minmax(new AABB(tip, tip));
		}
		return frustum.isVisible(box);
	}
}
