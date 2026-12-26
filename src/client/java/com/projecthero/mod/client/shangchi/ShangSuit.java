package com.projecthero.mod.client.shangchi;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.shangchi.ShangChi;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 Shang-Chi's clothes over the player's own skin: the red dragon-scale jacket with sleeves to the elbow, dark trousers and shoes.
 * The head and the forearms (where the rings sit) are the player's own. Another skin is just another {@code textures/entity/shangchi/suit.png}
 * (4-pixel arms) and {@code suit_slim.png} (3-pixel arms).
 */
public final class ShangSuit extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation WIDE = ProjectHeroMod.id("textures/entity/shangchi/suit.png"), SLIM = ProjectHeroMod.id("textures/entity/shangchi/suit_slim.png");
	private static PlayerModel<AbstractClientPlayer> wide, slim;

	ShangSuit(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	/** From {@code PlayerModelMixin}: his own jacket, sleeves and trousers layer would stick out through the clothes. His hat layer stays. */
	public static boolean hidesSkinOverlay(Player p) {
		return ShangChi.hasPower(p) && !p.isInvisible();
	}

	private static boolean slim(AbstractClientPlayer p) {
		return p.getSkin().model() == PlayerSkin.Model.SLIM;
	}

	private static PlayerModel<AbstractClientPlayer> model(boolean slimArms) {
		if (wide == null) {
			wide = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.05f), false), 64, 64).bakeRoot(), false);
			slim = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.05f), true), 64, 64).bakeRoot(), true);
		}
		return slimArms ? slim : wide;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float swing, float amount, float partial, float age, float yaw,
			float pitch) {
		if (!hidesSkinOverlay(p)) {
			return;
		}
		PlayerModel<AbstractClientPlayer> from = getParentModel(), m = model(slim(p));
		ModelPart[] a = { from.body, from.rightArm, from.leftArm, from.rightLeg, from.leftLeg }, b = { m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg },
				o = { m.jacket, m.rightSleeve, m.leftSleeve, m.rightPants, m.leftPants };
		var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(slim(p) ? SLIM : WIDE));
		int overlay = LivingEntityRenderer.getOverlayCoords(p, 0f);
		for (int i = 0; i < a.length; i++) {
			if (!a[i].visible) {
				continue;
			}
			b[i].copyFrom(a[i]);
			o[i].copyFrom(a[i]);
			b[i].visible = o[i].visible = true;
			b[i].render(pose, vc, light, overlay);
			o[i].render(pose, vc, light, overlay);
		}
	}

	/** First person: a kicking leg, in his trousers. */
	static void renderLeg(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, boolean right) {
		PlayerModel<AbstractClientPlayer> m = model(slim(p));
		var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(slim(p) ? SLIM : WIDE));
		for (ModelPart part : right ? new ModelPart[] { m.rightLeg, m.rightPants } : new ModelPart[] { m.leftLeg, m.leftPants }) {
			part.loadPose(net.minecraft.client.model.geom.PartPose.ZERO);
			part.visible = true;
			part.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
		}
	}

	/** First person: the sleeve over the arm vanilla has just drawn. */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, ModelPart arm, boolean right) {
		if (!hidesSkinOverlay(p)) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = model(slim(p));
		ModelPart a = right ? m.rightArm : m.leftArm, s = right ? m.rightSleeve : m.leftSleeve;
		a.copyFrom(arm);
		s.copyFrom(arm);
		a.visible = s.visible = true;
		var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(slim(p) ? SLIM : WIDE));
		a.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
		s.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
	}
}
