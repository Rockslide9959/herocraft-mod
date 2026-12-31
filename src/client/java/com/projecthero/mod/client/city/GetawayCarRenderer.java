package com.projecthero.mod.client.city;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.city.cars.CarKind;
import com.projecthero.mod.city.crime.GetawayCarEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** City v2 part 6, v0.18.11: the getaway car is one of the City's own cars, with its crew in it. */
public class GetawayCarRenderer extends EntityRenderer<GetawayCarEntity> {
	private static final int[] PAINTS = {0x2B2E33, 0xB3222A, 0, 0x1F4E9E};

	public GetawayCarRenderer(EntityRendererProvider.Context c) {
		super(c);
		shadowRadius = 1.5f;
	}

	@Override
	public ResourceLocation getTextureLocation(GetawayCarEntity e) {
		return CarModel.SKIN;
	}

	@Override
	public void render(GetawayCarEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
		boolean stopped = e.state() == GetawayCarEntity.State.STOPPED;
		int paint = Math.floorMod(e.paint(), 4);
		CarKind kind = e.kind();
		ps.pushPose();
		ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		CarModel.draw(ps, buffers, new CarModel.State(kind, PAINTS[paint], Mth.lerp(pt, e.wheelO, e.wheel), e.steer, e.steer * 0.12f,
				stopped ? 1 : Math.min(0.95f, e.wear()), !stopped, false, e.tickCount + pt, stopped ? 0 : e.state() == GetawayCarEntity.State.WAITING ? 1.4f : 2), light, OverlayTexture.pack(0, e.hurtTime > 0 ? 3 : 10));
		ps.popPose();
		super.render(e, yaw, pt, ps, buffers, light);
	}
}
