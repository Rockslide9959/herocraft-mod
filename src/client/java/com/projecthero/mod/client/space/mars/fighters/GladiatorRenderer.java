package com.projecthero.mod.client.space.mars.fighters;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.mars.fighters.DustWraithEntity;
import com.projecthero.mod.space.mars.fighters.Gladiator;
import com.projecthero.mod.space.mars.fighters.PrisonerEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** v0.18.2 Mars: a gladiator on the player model, in its own skin with a glow layer and its weapons as part of the model. */
final class GladiatorRenderer<T extends Gladiator> extends MobRenderer<T, GladiatorModel<T>> {
	private final ResourceLocation skin;
	private final float size;

	GladiatorRenderer(EntityRendererProvider.Context ctx, String name, float size) {
		super(ctx, new GladiatorModel<>(ctx.bakeLayer(MarsFighterMeshes.layer(name)), name), 0.5f);
		skin = ProjectHeroMod.id("textures/entity/mars/" + name + ".png");
		this.size = size * 0.9375f;
		ResourceLocation glow = ProjectHeroMod.id("textures/entity/mars/" + name + "_glow.png");
		addLayer(new RenderLayer<>(this) {
			@Override
			public void render(PoseStack pose, MultiBufferSource buffers, int light, T e, float limb, float amount, float partial, float age, float yaw, float pitch) {
				if (!hidden(e) && !e.isInvisible()) {
					getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(glow)), 0xF000F0, OverlayTexture.NO_OVERLAY);
				}
			}
		});
	}

	/** Skarr, gone from sight. */
	private static boolean hidden(Gladiator e) {
		return e instanceof PrisonerEntity && e.flag(PrisonerEntity.HIDDEN);
	}

	@Override
	protected RenderType getRenderType(T e, boolean visible, boolean translucent, boolean glowing) {
		return hidden(e) ? null : super.getRenderType(e, visible, translucent, glowing);
	}

	/** A wraith made of dust is hardly there but for its eyes. */
	@Override
	protected boolean isBodyVisible(T e) {
		return super.isBodyVisible(e) && !(e instanceof DustWraithEntity && !e.flag(DustWraithEntity.SOLID));
	}

	@Override
	protected void scale(T e, PoseStack pose, float partial) {
		pose.scale(size, size, size);
	}

	@Override
	public ResourceLocation getTextureLocation(T e) {
		return skin;
	}
}
