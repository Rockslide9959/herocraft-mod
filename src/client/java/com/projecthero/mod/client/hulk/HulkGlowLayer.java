package com.projecthero.mod.client.hulk;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hulk.Hulk;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * v0.18.12 (user: "once the player starts getting above 60 rage he should start glowing in some areas like his chest, eyes, fists ...
 * a very faint glow and then as his rage gets closer to 100 the glow gets more and more"): two see-through, full-bright sheets mixed
 * over his own skin, made by {@code scratchpad/hulk_revamp_v01812/gen_glow.js}. The first (eyes, chest, fists, forearms) fades in from
 * 60 rage, the second (shoulders, back, veins) from 72. Everybody sees it: his rage is synced. First person draws them on his arms.
 */
public class HulkGlowLayer extends GeoRenderLayer<HulkAnimatable> {
	/** How strong the whole glow is: 1 as the user approved it, 0 none. */
	public static final float STRENGTH = 1.0f;
	/** The glow starts above this rage. */
	public static final float FROM = 60.0f;
	private static final float FROM_SECOND = 72.0f;
	private static final ResourceLocation FIRST = ProjectHeroMod.id("textures/entity/hulk_glow_a.png");
	private static final ResourceLocation SECOND = ProjectHeroMod.id("textures/entity/hulk_glow_b.png");

	private final HulkRenderer hulk;

	public HulkGlowLayer(HulkRenderer renderer) {
		super(renderer);
		this.hulk = renderer;
	}

	/** 0..1: how see-through each sheet is at this player's rage now. */
	private static float alpha(Player player, float partialTick, boolean second) {
		float rage = Hulk.rage(player);
		float heat = Mth.clamp((rage - FROM) / (100.0f - FROM), 0.0f, 1.0f);
		float pulse = 1.0f + 0.08f * heat * Mth.sin((player.tickCount + partialTick) * 0.25f);
		float a = second ? Mth.clamp((rage - FROM_SECOND) / (100.0f - FROM_SECOND), 0.0f, 1.0f) * 0.8f : heat * 0.86f;
		return Mth.clamp(a * pulse * STRENGTH, 0.0f, 1.0f);
	}

	@Override
	public void render(PoseStack poseStack, HulkAnimatable animatable, BakedGeoModel bakedModel, @Nullable RenderType renderType,
			MultiBufferSource bufferSource, @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
		AbstractClientPlayer player = this.hulk.getCurrentEntity();
		if (player == null || this.hulk.ghost() || !Hulk.isHulk(player)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (player.isInvisible() && (mc.player == null || player.isInvisibleTo(mc.player))) {
			return;
		}
		for (boolean second : new boolean[] { true, false }) {
			int a = Math.round(255.0f * alpha(player, partialTick, second));
			if (a > 2) {
				RenderType type = RenderType.entityTranslucentEmissive(second ? SECOND : FIRST);
				getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, type, bufferSource.getBuffer(type), partialTick,
						LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, a << 24 | 0xFFFFFF);
			}
		}
	}

	/** First person: the same glow on the arm {@link HulkRenderer#renderArm} has just drawn. */
	public static void renderArm(HulkRenderer hulk, PoseStack pose, MultiBufferSource buffers, Player player, float partialTick,
			net.minecraft.client.model.geom.ModelPart arm, boolean right) {
		for (boolean second : new boolean[] { true, false }) {
			int a = Math.round(255.0f * alpha(player, partialTick, second));
			if (a > 2) {
				hulk.renderArm(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(second ? SECOND : FIRST)), LightTexture.FULL_BRIGHT,
						a << 24 | 0xFFFFFF, arm, right);
			}
		}
	}
}
