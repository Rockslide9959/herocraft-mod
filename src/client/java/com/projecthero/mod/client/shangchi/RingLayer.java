package com.projecthero.mod.client.shangchi;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;

/** v0.18.11 Shang-Chi: the rings on his forearms, on the player model; it also notes where the arms and feet are for the ones in the air. */
final class RingLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	/** Set between the start of the world and the end of its entities: only then is the pose a place in the world. */
	static boolean inWorld;
	static net.minecraft.world.phys.Vec3 camera = net.minecraft.world.phys.Vec3.ZERO;

	RingLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float swing, float amount, float partial, float age, float yaw,
			float pitch) {
		if (!ShangChi.hasPower(p)) {
			return;
		}
		RingFlight.Track t = RingFlight.track(p);
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
		if (t.seen == null) {
			RingFlight.update(p, t, partial);
		}
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		for (int a = 0; a < 2; a++) {
			boolean right = a == 0;
			pose.pushPose();
			limb(pose, right ? m.rightArm : m.leftArm, right ? JointedLimbs.RIGHT_ARM : JointedLimbs.LEFT_ARM);
			if (inWorld) {
				t.arm[a].set(pose.last().pose());
				t.cam[a] = camera;
				t.armAt[a] = ShangClock.now();
				t.slim = slim;
				t.zoom = 1;
			}
			if (!p.isInvisible()) {
				onArm(pose, buffers, light, t, right, slim, p.distanceToSqr(camera) > 24 * 24 && inWorld);
			}
			pose.popPose();
			if (inWorld) {
				pose.pushPose();
				limb(pose, right ? m.rightLeg : m.leftLeg, right ? JointedLimbs.RIGHT_LEG : JointedLimbs.LEFT_LEG);
				t.foot[a].set(pose.last().pose());
				t.footCam = camera;
				t.footAt = ShangClock.now();
				pose.popPose();
			}
		}
	}

	/** Into the lower half of a limb. */
	private static void limb(PoseStack pose, ModelPart part, int limb) {
		part.translateAndRotate(pose);
		Quaternionf j = JointedLimbs.joint(limb);
		if (j != null) {
			float y = JointedLimbs.jointY(limb) / 16f;
			pose.translate(0, y, 0);
			pose.mulPose(j);
			pose.translate(0, -y, 0);
		}
	}

	/** The rings of one arm that are on it (or sliding along it), in the arm's own space. */
	static void onArm(PoseStack pose, MultiBufferSource buffers, int light, RingFlight.Track t, boolean right, boolean slim, boolean far) {
		float time = (float) ShangClock.now();
		for (int k = 0; k < RingsState.PER_ARM; k++) {
			int i = right ? k : k + RingsState.PER_ARM;
			RingFlight.View v = t.views[i];
			if (!v.onArm) {
				continue;
			}
			// each a touch bigger than the last towards the elbow; past the hand they round out
			float size = 2.40f + 0.055f * k, open = Mth.clamp((v.grow - 1.02f) / 0.30f, 0, 1);
			float rx = (size - (slim ? 0.5f : 0)) * v.grow, rz = size * v.grow, round = Math.max(rx, rz);
			rx = Mth.lerp(open, rx, round);
			rz = Mth.lerp(open, rz, round);
			pose.pushPose();
			pose.translate((right ? -1 : 1) * (slim ? 0.5f : 1f) / 16f, v.y / 16f, 0);
			if (v.tilt != 0) {
				pose.mulPose(Axis.XP.rotation(v.tilt));
				pose.mulPose(Axis.ZP.rotation(v.tilt * 0.6f));
			}
			RingMesh.draw(pose.last(), buffers, light, rx / 16f, rz / 16f, 0.30f / 16f, Mth.lerp(open, 0.41f, 0.6f) / 16f, 1 - open, v.heat, i, time, v.spin, far);
			pose.popPose();
		}
	}
}
