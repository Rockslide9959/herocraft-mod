package com.projecthero.mod.client.luffy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.luffy.Luffy;
import com.projecthero.mod.luffy.LuffyGear;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * v0.18.7 Luffy: the Gear's colour over the player's own skin (no character skin is drawn or shipped). Gear 2 flushes pink, Gear 5 goes
 * white, the Gear 4 forms take their own colour; Armament Haki (and Snakeman) blackens the arms. A translucent copy of the model a hair
 * bigger, so it never z-fights.
 */
public final class LuffyTintLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public LuffyTintLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	/** The whole body's tint (ARGB, 0 = none). */
	static int bodyTint(AbstractClientPlayer p) {
		return switch (Luffy.gear(p)) {
			case GEAR2 -> 0x70FF5C8C;
			case BOUNDMAN -> 0x40C8402A;
			case SNAKEMAN -> 0x309A2E5E;
			case TANKMAN -> 0x40E07A2A;
			case GEAR5 -> 0xA0FFFFFF;
			default -> 0;
		};
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount,
			float partial, float age, float headYaw, float headPitch) {
		if (!Luffy.hasPower(p) || p.isInvisible()) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		var tex = p.getSkin().texture();
		int tint = bodyTint(p);
		if (tint != 0) {
			pose.pushPose();
			pose.scale(1.01f, 1.01f, 1.01f);
			m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), Luffy.gear(p) == LuffyGear.GEAR5 ? 0xF000F0 : light,
					OverlayTexture.NO_OVERLAY, tint);
			pose.popPose();
		}
		if (Luffy.armament(p) || Luffy.gear(p) == LuffyGear.SNAKEMAN) {
			boolean[] was = { m.head.visible, m.hat.visible, m.body.visible, m.jacket.visible, m.rightLeg.visible, m.leftLeg.visible,
					m.rightPants.visible, m.leftPants.visible };
			m.head.visible = m.hat.visible = m.body.visible = m.jacket.visible = false;
			m.rightLeg.visible = m.leftLeg.visible = m.rightPants.visible = m.leftPants.visible = false;
			pose.pushPose();
			pose.scale(1.02f, 1.02f, 1.02f);
			m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY, 0xD8101014);
			pose.popPose();
			m.head.visible = was[0];
			m.hat.visible = was[1];
			m.body.visible = was[2];
			m.jacket.visible = was[3];
			m.rightLeg.visible = was[4];
			m.leftLeg.visible = was[5];
			m.rightPants.visible = was[6];
			m.leftPants.visible = was[7];
		}
	}
}
