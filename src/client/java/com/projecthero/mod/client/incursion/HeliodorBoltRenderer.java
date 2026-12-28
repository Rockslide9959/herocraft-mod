package com.projecthero.mod.client.incursion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.incursion.entity.HeliodorBoltEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: Heliodor's bolt: a scarlet heart with threads that wind behind it. */
public final class HeliodorBoltRenderer extends EntityRenderer<HeliodorBoltEntity> {
	private final Hex hex = new Hex();

	public HeliodorBoltRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
	}

	@Override
	public ResourceLocation getTextureLocation(HeliodorBoltEntity e) {
		return HeliodorRenderer.SKIN;
	}

	@Override
	public void render(HeliodorBoltEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		Vec3 at = e.getPosition(partial), v = e.getDeltaMovement(), back = v.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : v.normalize().scale(-1);
		Hex.Ink ink = e.colour() == HeliodorBoltEntity.GREEN_BOLT ? Hex.GREEN : e.colour() == HeliodorBoltEntity.BLUE_BOLT ? Hex.BLUE : Hex.SCARLET;
		float t = (e.tickCount + partial) / 20f, len = Math.min(1.6f, .3f + e.tickCount * .15f);
		hex.begin(at, entityRenderDispatcher.camera.getPosition(), entityRenderDispatcher.camera.getLeftVector(), entityRenderDispatcher.camera.getUpVector(), t);
		hex.glow(at, .62f, ink.mid(), .8f, .9f);
		hex.glow(at, .24f, ink.hot(), 2, 1);
		Vec3 x = back.cross(new Vec3(0, 1, 0)).normalize(), y = x.cross(back);
		for (int k = 0; k < 3; k++) {
			Vec3[] p = new Vec3[13];
			for (int i = 0; i <= 12; i++) {
				float u = i / 12f, a = k * 2.094f + t * 16 - u * 5, r = .16f * Mth.sin(Mth.PI * Math.min(1, u * 1.4f + .1f));
				p[i] = at.add(back.scale(u * len)).add(x.scale(Mth.cos(a) * r)).add(y.scale(Mth.sin(a) * r));
			}
			hex.ribbon(p, 13, u -> .09f * (1 - u), ink.mid(), .6f, u -> 1 - u);
			hex.ribbon(p, 13, u -> .028f * (1 - u), ink.hot(), 1.8f, u -> 1 - u);
		}
		hex.flush(stack, buffers);
	}
}
