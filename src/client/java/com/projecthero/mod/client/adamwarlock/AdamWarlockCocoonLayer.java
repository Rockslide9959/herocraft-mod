package com.projecthero.mod.client.adamwarlock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.adamwarlock.AdamWarlock;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.2 Adam Warlock's golden cocoon (Shift+V, the death save, the Birthing Pod), drawn around any player sealed in it: an egg of
 * stacked slices a little bigger than the body, so it hides him. It grows up from the feet as it closes, pulses gold while he's
 * inside, and swells and fades as it bursts open. Driven by the synced cocoon times, so everyone sees it. Like every player layer it
 * isn't drawn in first person (the HUD tints the screen gold instead).
 */
public class AdamWarlockCocoonLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/adam_warlock/cocoon.png");
	/** The egg's slices {top y, height, half-width} in model pixels (head top at -8, feet at 24). */
	private static final int[][] SLICES = { { -11, 3, 4 }, { -8, 4, 6 }, { -4, 6, 8 }, { 2, 8, 9 }, { 10, 8, 8 }, { 18, 4, 7 }, { 22, 3, 5 } };
	/** Ticks it takes to close, and to burst open. */
	private static final float CLOSE = 8f, OPEN = 6f;

	private static ModelPart egg;

	public AdamWarlockCocoonLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	static ModelPart egg() {
		if (egg == null) {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			for (int i = 0; i < SLICES.length; i++) {
				int[] s = SLICES[i];
				root.addOrReplaceChild("slice" + i, CubeListBuilder.create().texOffs((i % 2) * 40, (i * 14) % 96)
						.addBox(-s[2], s[0], -s[2], s[2] * 2, s[1], s[2] * 2), PartPose.ZERO);
			}
			egg = LayerDefinition.create(mesh, 128, 128).bakeRoot();
		}
		return egg;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		float p = AdamWarlock.cocoonProgress(player, partialTick);
		if (p < 0f) {
			return;
		}
		var s = AdamWarlock.peek(player);
		float len = s == null ? 100f : Math.max(1f, s.cocoonUntil - s.cocoonStart);
		float age = p * len;
		float left = len - age;
		float grow = Mth.clamp(age / CLOSE, 0f, 1f);
		float burst = left < OPEN ? 1f - left / OPEN : 0f;
		float scaleY = 0.25f + 0.75f * (1f - (1f - grow) * (1f - grow));
		float scale = 1f + 0.18f * burst;
		float alpha = 1f - burst * 0.9f;
		pose.pushPose();
		// grow up from the feet (model y 24)
		pose.translate(0, 24 / 16f, 0);
		pose.scale(scale, scaleY * scale, scale);
		pose.translate(0, -24 / 16f, 0);
		float breathe = 1f + 0.02f * Mth.sin((ageInTicks + partialTick) * 0.25f);
		pose.scale(breathe, 1f, breathe);
		int a = Mth.clamp(Math.round(255 * alpha), 0, 255);
		egg().render(pose, buffers.getBuffer(RenderType.entityTranslucentCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY, (a << 24) | 0xFFFFFF);
		// the inner glow, pulsing (additive)
		float pulse = 0.35f + 0.25f * Mth.sin((ageInTicks + partialTick) * 0.3f) + 0.4f * burst;
		int c = Mth.clamp(Math.round(255 * pulse * alpha), 0, 255);
		egg().render(pose, buffers.getBuffer(RenderType.eyes(TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
				0xFF000000 | (c << 16) | (Math.round(c * 0.8f) << 8) | Math.round(c * 0.35f));
		pose.popPose();
	}
}
