package com.projecthero.mod.client.vision;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.moonknight.MoonKnightCapeLayer;
import com.projecthero.mod.client.space.suit.SpaceSuitRenderer;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the collar the cape hangs from: a stiff wall round the back and sides of the neck in flat panels, highest in a peak behind
 * each shoulder with a dip between them, open at the front. It rides the torso, turns a little with the head and tips back when he looks
 * up; its inside stays outside the circle the head's corners sweep, so no look cuts through it. The hologram sinks it with the cape.
 */
public class VisionCollarLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/vision/collar.png");
	/** Degrees round from straight behind, and the height there (px). */
	private static final float[] ANGLE = { -105f, -80f, -58f, -36f, -14f, 14f, 36f, 58f, 80f, 105f };
	private static final float[] HEIGHT = { 1.4f, 2.6f, 4.2f, 5.0f, 3.4f, 3.4f, 5.0f, 4.2f, 2.6f, 1.4f };
	/** The head's corners sweep 5.7 px (plus the suit); flat panels cut a little inside their radius. */
	private static final float RADIUS = 6.6f, THICK = 0.5f, INNER = 2.8f, BASE_Y = -0.75f, FLARE = 15f * Mth.DEG_TO_RAD;

	public VisionCollarLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (!VisionSuitLayer.suitShows(player) || SpaceSuitRenderer.chestShows(player)) {
			return;
		}
		float[] holo = VisionSuitLayer.hologramLine(player, partialTick);
		float rise = holo == null ? 1f : 1f - holo[0];
		if (rise <= 0.02f) {
			return;
		}
		pose.pushPose();
		getParentModel().body.translateAndRotate(pose);
		pose.mulPose(Axis.YP.rotationDegrees(Mth.clamp(netHeadYaw * 0.25f, -18f, 18f)));
		pose.mulPose(Axis.XP.rotationDegrees(headPitch < 0f ? Math.max(headPitch * 0.6f, -38f) : headPitch * 0.1f));
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		PoseStack.Pose at = pose.last();
		float sin = Mth.sin(FLARE), cos = Mth.cos(FLARE);
		int n = ANGLE.length - 1;
		for (int i = 0; i < n; i++) {
			float a = ANGLE[i], b = ANGLE[i + 1], u0 = (float) i / n, u1 = (i + 1f) / n;
			float ha = HEIGHT[i] * rise, hb = HEIGHT[i + 1] * rise;
			Vec3 ta = at(a, RADIUS + ha * sin, BASE_Y - ha * cos), tb = at(b, RADIUS + hb * sin, BASE_Y - hb * cos);
			Vec3 ia = at(a, RADIUS + ha * sin - THICK, BASE_Y - ha * cos), ib = at(b, RADIUS + hb * sin - THICK, BASE_Y - hb * cos);
			Vec3 da = at(a, RADIUS, BASE_Y), db = at(b, RADIUS, BASE_Y), ja = at(a, RADIUS - THICK, BASE_Y), jb = at(b, RADIUS - THICK, BASE_Y);
			MoonKnightCapeLayer.quad(vc, at, light, ta, tb, db, da, u0, 0f, u1, 0.375f);
			MoonKnightCapeLayer.quad(vc, at, light, ib, ia, ja, jb, u1, 0.375f, u0, 0.75f);
			MoonKnightCapeLayer.quad(vc, at, light, ia, ib, tb, ta, u0, 0.77f, u1, 0.86f);
			// the yoke on the shoulders, and behind the back a skirt over the cape's top edge
			MoonKnightCapeLayer.quad(vc, at, light, at(b, INNER, BASE_Y + 0.02f), at(a, INNER, BASE_Y + 0.02f), da, db, u1, 0.9f, u0, 1f);
			float sa = skirt(a), sb = skirt(b);
			MoonKnightCapeLayer.quad(vc, at, light, da, db, at(b, RADIUS - sb * 1.4f, BASE_Y + sb), at(a, RADIUS - sa * 1.4f, BASE_Y + sa), u0, 0.9f, u1, 1f);
		}
		for (int e = 0; e <= n; e += n) { // the two open ends
			float h = HEIGHT[e] * rise, top = RADIUS + h * sin, y = BASE_Y - h * cos;
			MoonKnightCapeLayer.quad(vc, at, light, at(ANGLE[e], top, y), at(ANGLE[e], top - THICK, y), at(ANGLE[e], RADIUS - THICK, BASE_Y),
					at(ANGLE[e], RADIUS, BASE_Y), 0f, 0.77f, 0.05f, 0.86f);
		}
		pose.popPose();
	}

	private static float skirt(float a) {
		return 1.9f * (float) Math.pow(Math.max(0f, Mth.cos(a * Mth.DEG_TO_RAD)), 1.5);
	}

	private static Vec3 at(float a, float r, float y) {
		float rad = a * Mth.DEG_TO_RAD;
		return new Vec3(r * Mth.sin(rad) / 16.0, y / 16.0, r * Mth.cos(rad) / 16.0);
	}
}
