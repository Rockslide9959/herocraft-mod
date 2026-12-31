package com.projecthero.mod.client.city;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.city.cars.CarKind;
import com.projecthero.mod.city.cars.CityCarEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.11: the City's cars; they turn over in the air when thrown. */
public class CityCarRenderer extends EntityRenderer<CityCarEntity> {
	public CityCarRenderer(EntityRendererProvider.Context c) {
		super(c);
		shadowRadius = 1.5f;
	}

	@Override
	public ResourceLocation getTextureLocation(CityCarEntity e) {
		return CarModel.SKIN;
	}

	@Override
	public void render(CityCarEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
		ps.pushPose();
		ps.translate(0, -e.lag(pt), 0);
		ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		float t = Mth.rotLerp(pt, e.tumbleO, e.tumble);
		if (Math.abs(t) > 0.1f) {
			ps.translate(0, 0.8, 0);
			ps.mulPose(Axis.XP.rotationDegrees(t));
			ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * Mth.DEG_TO_RAD * 0.5f) * 25));
			ps.translate(0, -0.8, 0);
		}
		boolean on = e.isVehicle();
		CarModel.draw(ps, buffers, new CarModel.State(e.kind(), CarKind.PAINTS[Math.floorMod(e.paint(), CarKind.PAINTS.length)], Mth.lerp(pt, e.wheelO, e.wheel), Mth.lerp(pt, e.steerO, e.steer),
				Mth.lerp(pt, e.leanO, e.lean), e.wear(), on, e.siren(), e.tickCount + pt, on ? 1 : 0), light, OverlayTexture.pack(0, e.hurtTime > 0 ? 3 : 10));
		ps.popPose();
		super.render(e, yaw, pt, ps, buffers, light);
	}
}
