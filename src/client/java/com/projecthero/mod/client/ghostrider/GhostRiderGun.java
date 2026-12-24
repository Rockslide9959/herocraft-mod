package com.projecthero.mod.client.ghostrider;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.data.GhostRiderState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the gun Shift+R pulls out of the fire -- the mod's own design: a squat black-iron block with three short barrels in a
 * triangle, a cage of ribs round a glowing ember core and a hooked iron grip. Drawn in arm space (the fist is at y 0.62, the arm
 * points along +y), so it stays in the hand through every pose, in first and third person. It grows out of the hand and burns away.
 */
public final class GhostRiderGun {
	private static final ResourceLocation IRON = ResourceLocation.withDefaultNamespace("block/netherite_block");
	private static final ResourceLocation EMBER = ResourceLocation.withDefaultNamespace("block/magma");

	private GhostRiderGun() {
	}

	private static float size(Player p, float partial) {
		GhostRiderState s = GhostRiderMotion.state(p);
		if (s == null || s.animId != GhostRiderState.ANIM_SHOTGUN) {
			return 0f;
		}
		float age = GhostRiderMotion.age(p, s, partial), len = GhostRiderMotion.length(s.animId);
		return age < 0f || age >= len ? 0f : GhostRiderMotion.smooth(age / 2.5f) * GhostRiderMotion.smooth((len - age) / 4f);
	}

	/** The blast at the barrels: 1 on the shot's own tick, gone four ticks later. */
	private static float flash(Player p, float partial) {
		float age = GhostRiderMotion.age(p, GhostRiderMotion.state(p), partial) - GhostRiderConfig.SHOTGUN_FIRE_TICK;
		return age < 0f || age > 4f ? 0f : 1f - age / 4f;
	}

	static void renderHeld(PoseStack pose, MultiBufferSource buffers, Player p, HumanoidModel<?> model, float partial) {
		float k = size(p, partial);
		if (k > 0.02f) {
			boolean right = p.getMainArm() == HumanoidArm.RIGHT;
			draw(pose, buffers, right ? model.rightArm : model.leftArm, right, k, flash(p, partial), com.projecthero.mod.ghostrider.GhostRider.blue(p));
		}
	}

	/** From the first-person arm hook: the gun in the drawn fist, and that fist's place for the chain. */
	public static void renderFirstPerson(PoseStack pose, MultiBufferSource buffers, Player p, ModelPart arm, boolean right, float partial) {
		if (GhostRiderMotion.state(p) == null) {
			return;
		}
		GhostRiderChainRenderer.captureFirstPersonHand(pose, p, arm, right);
		float k = size(p, partial);
		if (k > 0.02f && right == (p.getMainArm() == HumanoidArm.RIGHT)) {
			draw(pose, buffers, arm, right, k, flash(p, partial), com.projecthero.mod.ghostrider.GhostRider.blue(p));
		}
	}

	private static void draw(PoseStack pose, MultiBufferSource buffers, ModelPart arm, boolean right, float k, float flash, boolean blue) {
		TextureAtlas atlas = Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
		TextureAtlasSprite iron = atlas.getSprite(IRON), ember = atlas.getSprite(EMBER);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
		pose.pushPose();
		arm.translateAndRotate(pose);
		// the gun's own space: +y along the barrels, -z up, in pixels
		pose.translate(right ? -0.0625f : 0.0625f, 0.62f, -0.03f);
		float s = k / 16f;
		pose.scale(s, s, s);
		PoseStack.Pose last = pose.last();
		box(vc, last, iron, 0, -1.5, 1.5, 1.0, 1.0, 2.4, 105);     // grip through the fist
		box(vc, last, iron, 0, -2.4, 3.9, 0.9, 0.7, 0.9, 85);     // its hooked end
		box(vc, last, iron, 0, 1.6, -1.2, 1.7, 3.0, 1.5, 125);    // the block
		box(vc, last, ember, 0, 5.6, -1.2, 1.1, 1.5, 1.1, 255);   // the core
		for (int i = 0; i < 4; i++) {
			double x = (i & 1) == 0 ? -1.4 : 1.4, z = i < 2 ? -2.6 : 0.2;
			box(vc, last, iron, x, 5.6, z, 0.35, 1.6, 0.35, 110);  // the ribs round it
		}
		box(vc, last, iron, 0, 7.4, -1.2, 1.9, 0.5, 1.8, 130);    // the collar
		double[][] barrels = { { -1.0, -0.4 }, { 1.0, -0.4 }, { 0, -2.1 } };
		for (double[] b : barrels) {
			box(vc, last, iron, b[0], 10.4, b[1], 0.8, 2.6, 0.8, 115);
			box(vc, last, ember, b[0], 13.05, b[1], 0.45, 0.08, 0.45, 255);
		}
		if (flash > 0f) {
			TextureAtlasSprite fire = GhostRiderRender.fire(1, blue);
			double w = 3.0 + 4.0 * flash, len = 5.0 + 11.0 * flash;
			for (int i = 0; i < 4; i++) { // four blades of fire crossed along the barrels
				double a = Math.PI * i / 4;
				double cx = Math.cos(a) * w, cz = Math.sin(a) * w;
				corner(vc, last, -cx, 13, -1 - cz, fire.getU0(), fire.getV1());
				corner(vc, last, cx, 13, -1 + cz, fire.getU1(), fire.getV1());
				corner(vc, last, cx * 0.5, 13 + len, -1 + cz * 0.5, fire.getU1(), fire.getV0());
				corner(vc, last, -cx * 0.5, 13 + len, -1 - cz * 0.5, fire.getU0(), fire.getV0());
			}
		}
		pose.popPose();
	}

	private static void corner(VertexConsumer vc, PoseStack.Pose last, double x, double y, double z, float u, float v) {
		vc.addVertex(last.pose(), (float) x, (float) y, (float) z).setColor(255, 255, 255, 255).setUv(u, v)
				.setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
				.setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(last, 0f, 1f, 0f);
	}

	private static void box(VertexConsumer vc, PoseStack.Pose last, TextureAtlasSprite sp, double x, double y, double z, double hx, double hy,
			double hz, int shade) {
		int warm = Mth.clamp(shade + 12, 0, 255);
		ChainMesh.bar(vc, last, sp, new Vec3(x, y, z), new Vec3(hx, 0, 0), new Vec3(0, hy, 0), new Vec3(0, 0, hz), warm, shade, shade);
	}
}
