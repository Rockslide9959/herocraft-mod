package com.projecthero.mod.client.space.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.space.mob.SpaceBoltEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space phase 3: an energy bolt in flight -- a short camera-facing streak trailing back along its velocity, a soft glow in
 * the bolt's colour round a white-hot core (the glow alpha-blended so it keeps its colour against bright sky, the core additive).
 */
public class SpaceBoltRenderer extends EntityRenderer<SpaceBoltEntity> {
	public SpaceBoltRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		this.shadowRadius = 0f;
	}

	@Override
	public void render(SpaceBoltEntity e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		Vec3 v = e.getDeltaMovement();
		double speed = v.length();
		if (speed > 1.0e-4) {
			Vec3 dir = v.scale(1.0 / speed);
			double flown = (e.tickCount + partialTick) * speed;
			double streak = Math.min(Math.min(speed * 1.2, 1.8), flown);
			Vec3 head = new Vec3(0, e.getBbHeight() * 0.5, 0);
			Vec3 tail = head.subtract(dir.scale(streak));
			Vec3 at = new Vec3(Mth.lerp(partialTick, e.xo, e.getX()), Mth.lerp(partialTick, e.yo, e.getY()), Mth.lerp(partialTick, e.zo, e.getZ()));
			Vec3 cam = entityRenderDispatcher.camera.getPosition().subtract(at);
			PoseStack.Pose last = pose.last();
			int c = e.color();
			VertexConsumer glow = buffers.getBuffer(RenderType.debugQuads());
			BeamDraw.segment(glow, last, tail, head, cam, 0.05f, 0.12f, c, 0.0f, 0.55f);
			VertexConsumer core = buffers.getBuffer(RenderType.lightning());
			BeamDraw.segment(core, last, tail, head, cam, 0.02f, 0.05f, 0xFFFFFF, 0.0f, 0.95f);
			BeamDraw.segment(core, last, tail, head, cam, 0.03f, 0.08f, c, 0.0f, 0.8f);
		}
		super.render(e, yaw, partialTick, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(SpaceBoltEntity entity) {
		return TextureAtlas.LOCATION_BLOCKS;
	}
}
