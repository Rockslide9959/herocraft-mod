package com.projecthero.mod.client.stand;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.miraculous.viperion.ViperionRender;
import com.projecthero.mod.stand.Tusk;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;

/**
 * v0.18.2 round 2 (user: "player pulls out a cup of tea and drinks it"): the cup. Everyone sees it: it rides the drinker's right hand
 * ({@link TuskCrawlPose#tea} moves the arm), and in first person the bare arm brings it up to the camera.
 */
public final class TuskTea extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final float TIP = 1.0f;

	public TuskTea(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount,
			float partial, float ageInTicks, float netHeadYaw, float headPitch) {
		float age = Tusk.teaAge(p, partial);
		float out = TuskCrawlPose.cupOut(age);
		StandMesh cup = out > 0.02f ? StandMesh.get("tea_cup") : null;
		if (cup == null || p.isInvisible()) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		float flat = Tusk.crawls(p) ? Mth.clamp(m.swimAmount, 0f, 1f) : 0f;
		Vector3f up = new Vector3f(0f, -1f, 0f).lerp(new Vector3f(0f, 0f, 1f), flat).normalize();
		// the cup stands between his hand and his face: z towards the face, the handle in the right hand
		Vector3f face = TuskCrawlPose.rotation(m.head).transform(new Vector3f(0f, 0f, 1f));
		face.sub(new Vector3f(up).mul(face.dot(up))).normalize();
		Vector3f x = new Vector3f(up).cross(face).normalize();
		Vector3f palm = TuskCrawlPose.palm(m.rightArm).add(new Vector3f(up).mul(1.4f));
		Vector3f mouth = TuskCrawlPose.rotation(m.head).transform(new Vector3f(0f, -0.9f, -5.7f)).add(m.head.x, m.head.y, m.head.z);
		Vector3f at = palm.lerp(mouth, TuskCrawlPose.cupUp(age));
		pose.pushPose();
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		pose.translate(at.x, at.y, at.z);
		pose.mulPose(new Quaternionf().setFromNormalized(new org.joml.Matrix3f(x, up, face)));
		pose.mulPose(Axis.XP.rotation(TuskCrawlPose.cupTip(age) * TIP));
		pose.scale(out, out, out);
		cup.reset().render(pose, buffers, light, 0.07f);
		pose.popPose();
	}

	// ================================================================ first person

	/** The local player's main hand is busy with the cup. */
	public static boolean drinking(AbstractClientPlayer p, float partial) {
		return Tusk.teaAge(p, partial) >= 0f;
	}

	/** The right arm, up from below with the cup in its fist, to the mouth and away. In the hand renderer's view space. */
	public static void firstPerson(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float partial) {
		float age = Tusk.teaAge(p, partial);
		float shown = Mth.clamp(age / 8f, 0f, 1f) * Mth.clamp((Tusk.TEA_DRINK - age) / 5f, 0f, 1f);
		shown = shown * shown * (3f - 2f * shown);
		float up = TuskCrawlPose.cupUp(age);
		float tip = TuskCrawlPose.cupTip(age);
		float gulp = up > 0.95f ? Mth.sin(age * 1.05f) * 0.008f : 0f;
		// where the cup is: low on the right, then right under the eyes
		Vector3f cupAt = new Vector3f(0.40f, -0.36f, -0.80f).lerp(new Vector3f(0.02f, -0.22f + tip * 0.035f + gulp, -0.52f), up);
		cupAt.y -= (1f - shown) * 0.75f;

		// the arm: fingertips at the cup's side, elbow down and to the right
		ModelPart arm = ((PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p)).getModel().rightArm;
		Vector3f hand = new Vector3f(cupAt).add(0.085f, -0.05f, 0.0f);
		Vector3f elbow = new Vector3f(0.62f, -0.85f, -0.12f).lerp(new Vector3f(0.60f, -0.72f, -0.18f), up).sub(hand).normalize();
		Vector3f down = new Vector3f(elbow).negate(); // the arm's +y runs to the fingertips
		Vector3f side = new Vector3f(down).cross(new Vector3f(0f, 0f, 1f)).normalize();
		Vector3f z = new Vector3f(side).cross(down).normalize();
		float half = ViperionRender.slim(p) ? 0.5f : 1f;
		pose.pushPose();
		pose.translate(hand.x, hand.y, hand.z);
		pose.mulPose(new Matrix4f(new org.joml.Matrix3f(side, down, z)));
		pose.scale(0.62f, 0.62f, 0.62f);
		// renderRightHand draws the arm at its rest pivot (-5, 2 or 2.5): bring the fingertips to the origin
		pose.translate((5f + half) / 16f, -(arm.getInitialPose().y + 10f) / 16f, 0f);
		((PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p)).renderRightHand(pose, buffers, light, p);
		pose.popPose();

		float out = TuskCrawlPose.cupOut(age + 3f);
		StandMesh cup = StandMesh.get("tea_cup");
		if (cup == null || out < 0.02f) {
			return;
		}
		pose.pushPose();
		pose.translate(cupAt.x, cupAt.y, cupAt.z);
		pose.mulPose(Axis.XP.rotation(0.12f + tip * 0.85f));
		pose.scale(0.047f * out, 0.047f * out, 0.047f * out);
		cup.reset().render(pose, buffers, light, 0.06f);
		pose.popPose();
	}
}
