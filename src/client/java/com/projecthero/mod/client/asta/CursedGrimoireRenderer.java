package com.projecthero.mod.client.asta;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.entity.CursedGrimoire;

import net.minecraft.client.model.BookModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.7 a Cursed Grimoire: the enchanting table's open book, in burnt leather, pages flapping as it floats. */
public class CursedGrimoireRenderer extends EntityRenderer<CursedGrimoire> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/asta/cursed_grimoire.png");
	private final BookModel book;

	public CursedGrimoireRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		this.book = new BookModel(ctx.bakeLayer(ModelLayers.BOOK));
		this.shadowRadius = 0.3f;
	}

	@Override
	public void render(CursedGrimoire e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		float t = e.tickCount + partial;
		pose.pushPose();
		pose.translate(0.0, 0.35 + Mth.sin(t * 0.1f) * 0.06, 0.0);
		pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, e.yRotO, e.getYRot()) + 90f));
		pose.mulPose(Axis.ZP.rotationDegrees(80f));
		pose.scale(1.4f, 1.4f, 1.4f);
		float flip = t * 0.08f;
		float right = Mth.frac(flip + 0.25f) * 1.6f - 0.3f;
		float left = Mth.frac(flip + 0.75f) * 1.6f - 0.3f;
		book.setupAnim(t, Mth.clamp(right, 0f, 1f), Mth.clamp(left, 0f, 1f), 0.85f + Mth.sin(t * 0.3f) * 0.15f);
		book.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutout(TEXTURE)), light, OverlayTexture.NO_OVERLAY, -1);
		pose.popPose();
		super.render(e, yaw, partial, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(CursedGrimoire e) {
		return TEXTURE;
	}
}
