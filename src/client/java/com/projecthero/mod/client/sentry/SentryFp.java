package com.projecthero.mod.client.sentry;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.sentry.Sentry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;

/** v0.18.11 Sentry, moveset 3 in first person: his own two arms (his skin, or the suit) do what the body's clip does, while one plays. */
public final class SentryFp {
	private static boolean drawing;

	private SentryFp() {
	}

	/** {@code SentryFpArmPoseMixin}: is this hand draw one of ours (the part's own pose is zeroed)? */
	public static boolean drawing() {
		return drawing;
	}

	public static boolean active(AbstractClientPlayer p) {
		if (!Sentry.hasPower(p) || Sentry.inTakeover(p) || p.isInvisible() || p.isScoping()) {
			return false;
		}
		SentryClipPose.pose(p);
		return SentryClipPose.weight(p) > 0.02f;
	}

	private static Vector3f palm(float[] v, int at, float side) {
		return new Vector3f(side * 0.2f - v[at] / 16f * 0.75f, -0.3f - (v[at + 1] - 3.5f) / 16f * 0.7f, Mth.clamp(-0.5f + v[at + 2] / 16f * 1.05f, -1.3f, -0.36f));
	}

	public static void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p) {
		if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer pr)) {
			return;
		}
		float[] v = SentryClipPose.pose(p);
		float w = SentryClipPose.weight(p);
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
		JointedLimbs.resetForHands();
		for (int a = 0; a < 2; a++) {
			boolean right = a == 0;
			float s = right ? 1 : -1;
			// up from under the view, and back down after
			Vector3f palm = new Vector3f(s * 0.42f, -1f, -0.6f).lerp(palm(v, right ? SentryClips.RH : SentryClips.LH, s), w);
			Vector3f elbow = new Vector3f(palm).add(s * 0.22f, -0.4f, 0.48f);
			Vector3f y = new Vector3f(palm).sub(elbow).normalize(), n = new Vector3f(s * 0.45f, 0.9f, 0.1f);
			Vector3f z = new Vector3f(n).sub(new Vector3f(y).mul(n.dot(y))).normalize(), x = new Vector3f(y).cross(z).normalize();
			pose.pushPose();
			pose.translate(palm.x, palm.y, palm.z);
			pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(x, y, z)));
			pose.translate(s * (slim ? 0.5f : 1f) / 16f, -9 / 16f, 0);
			drawing = true;
			try {
				if (right) {
					pr.renderRightHand(pose, buffers, light, p);
				} else {
					pr.renderLeftHand(pose, buffers, light, p);
				}
			} finally {
				drawing = false;
			}
			pose.popPose();
		}
	}
}
