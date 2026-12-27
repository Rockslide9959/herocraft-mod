package com.projecthero.mod.client.city;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.crime.GetawayCarEntity;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** City v2 part 6: the getaway car, an open one with its crew in it. Wheels turn and steer; it leans into bends and sags when wrecked. */
public class GetawayCarRenderer extends EntityRenderer<GetawayCarEntity> {
	private static final ResourceLocation[] SKINS = new ResourceLocation[4];

	static {
		for (int i = 0; i < 4; i++) {
			SKINS[i] = ProjectHeroMod.id("textures/entity/city/getaway_car_" + i + ".png");
		}
	}

	public GetawayCarRenderer(EntityRendererProvider.Context c) {
		super(c);
		shadowRadius = 1.6f;
	}

	@Override
	public ResourceLocation getTextureLocation(GetawayCarEntity e) {
		return SKINS[Math.floorMod(e.paint(), 4)];
	}

	@Override
	public void render(GetawayCarEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
		boolean stopped = e.state() == GetawayCarEntity.State.STOPPED;
		ps.pushPose();
		ps.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(e)));
		int overlay = OverlayTexture.pack(0, e.hurtTime > 0 ? 3 : 10);
		// wheels, on the road whatever the body does
		for (int i = 0; i < 4; i++) {
			boolean front = i < 2;
			double x = i % 2 == 0 ? 0.92 : -0.92;
			ps.pushPose();
			ps.translate(x, 0.42 - (stopped && i == 0 ? 0.12 : 0), front ? 1.42 : -1.35);
			if (front) {
				ps.mulPose(Axis.YP.rotationDegrees(-e.steer + (stopped ? 18 : 0)));
			}
			ps.mulPose(Axis.XP.rotation(Mth.lerp(pt, e.wheelO, e.wheel)));
			wheel(ps, vc, light, overlay);
			ps.popPose();
		}
		float shake = e.state() == GetawayCarEntity.State.WAITING ? Mth.sin((e.tickCount + pt) * 2.4f) * 0.012f : stopped ? 0 : Mth.sin((e.tickCount + pt) * 0.9f) * 0.02f;
		ps.translate(0, shake, 0);
		ps.mulPose(Axis.ZP.rotationDegrees(stopped ? -3.5f : e.steer * 0.12f));
		ps.mulPose(Axis.XP.rotationDegrees(stopped ? 2.5f : -0.8f));
		Boxes b = new Boxes(ps, vc, light, overlay, 128);
		// hull
		b.box(-1.0, 0.32, -0.92, 1.0, 0.42, 0.95, 64, 116); // floor
		b.box(-1.02, 0.36, -0.88, -0.86, 0.98, 0.92, 0, 20).box(0.86, 0.36, -0.88, 1.02, 0.98, 0.92, 0, 20); // doors
		b.area(-1.04, 0.62, -0.86, -1.02, 0.66, 0.9, 76, 108, 24, 3).area(1.02, 0.62, -0.86, 1.04, 0.66, 0.9, 76, 108, 24, 3); // chrome strips
		b.area(-1.05, 0.78, 0.3, -1.02, 0.83, 0.5, 76, 108, 8, 3).area(1.02, 0.78, 0.3, 1.05, 0.83, 0.5, 76, 108, 8, 3); // handles
		// bonnet, with arches over the wheels
		b.box(-0.76, 0.32, 0.92, 0.76, 0.86, 2.1, 0, 0).box(-1.02, 0.86, 0.92, 1.02, 0.98, 2.12, 0, 40);
		b.box(-1.02, 0.45, 1.92, 1.02, 0.86, 2.12, 0, 60).box(-1.02, 0.5, 0.88, -0.76, 0.86, 0.98, 0, 70).box(0.76, 0.5, 0.88, 1.02, 0.86, 0.98, 0, 70);
		b.box(-0.3, 0.98, 1.1, 0.3, 1.06, 1.8, 64, 116); // air scoop
		b.box(-0.55, 0.98, 0.95, -0.42, 0.985, 2.1, 0, 118).box(0.42, 0.98, 0.95, 0.55, 0.985, 2.1, 0, 118); // racing stripes
		// boot
		b.box(-0.76, 0.32, -2.05, 0.76, 0.9, -0.9, 0, 0).box(-1.02, 0.86, -2.1, 1.02, 1.0, -0.9, 0, 40);
		b.box(-1.02, 0.45, -2.1, 1.02, 0.86, -1.88, 0, 60);
		b.box(-0.95, 1.0, -2.1, -0.82, 1.2, -1.95, 64, 116).box(0.82, 1.0, -2.1, 0.95, 1.2, -1.95, 64, 116).box(-1.08, 1.2, -2.2, 1.08, 1.26, -1.86, 0, 20); // spoiler
		// bumpers, grille, plates
		b.area(-1.06, 0.34, 2.08, 1.06, 0.5, 2.2, 76, 108, 24, 6).area(-1.06, 0.34, -2.18, 1.06, 0.5, -2.06, 76, 108, 24, 6);
		b.area(-0.55, 0.54, 2.12, 0.55, 0.8, 2.14, 76, 96, 24, 8);
		b.area(-0.28, 0.36, -2.2, 0.28, 0.5, -2.18, 104, 96, 12, 6).area(-0.28, 0.36, 2.2, 0.28, 0.5, 2.22, 104, 96, 12, 6);
		b.box(-0.7, 0.24, -2.2, -0.56, 0.34, -1.8, 24, 116).box(0.56, 0.24, -2.2, 0.7, 0.34, -1.8, 24, 116); // exhausts
		// seats and dashboard
		for (double z : new double[] {-0.05, -0.86}) {
			b.box(-0.8, 0.42, z - 0.1, -0.1, 0.6, z + 0.45, 0, 118).box(0.1, 0.42, z - 0.1, 0.8, 0.6, z + 0.45, 0, 118);
			b.box(-0.8, 0.6, z - 0.12, -0.1, 1.16, z, 24, 112).box(0.1, 0.6, z - 0.12, 0.8, 1.16, z, 24, 112);
		}
		b.box(-0.86, 0.7, 0.78, 0.86, 1.02, 0.98, 32, 118);
		ps.pushPose();
		ps.translate(0.46, 0.98, 0.7);
		ps.mulPose(Axis.XP.rotationDegrees(-25));
		ps.mulPose(Axis.ZP.rotationDegrees(e.steer * 3));
		new Boxes(ps, vc, light, overlay, 128).box(-0.2, -0.2, 0, 0.2, -0.14, 0.05, 64, 116).box(-0.2, 0.14, 0, 0.2, 0.2, 0.05, 64, 116).box(-0.2, -0.2, 0, -0.14, 0.2, 0.05, 64, 116).box(0.14, -0.2, 0, 0.2, 0.2, 0.05, 64, 116)
				.box(-0.2, -0.03, 0, 0.2, 0.03, 0.04, 64, 116);
		ps.popPose();
		// windscreen
		ps.pushPose();
		ps.translate(0, 1.0, 0.95);
		ps.mulPose(Axis.XP.rotationDegrees(-28));
		Boxes w = new Boxes(ps, vc, light, overlay, 128);
		w.area(-0.92, 0, 0, -0.86, 0.55, 0.05, 76, 108, 4, 6).area(0.86, 0, 0, 0.92, 0.55, 0.05, 76, 108, 4, 6).area(-0.92, 0.52, 0, 0.92, 0.58, 0.05, 76, 108, 24, 6);
		ps.popPose();
		// loot on the back
		new Boxes(ps, vc, light, overlay, 128).box(-0.45, 1.0, -1.75, 0.05, 1.32, -1.3, 104, 40).box(0.1, 1.0, -1.7, 0.5, 1.26, -1.25, 104, 40);
		// lights
		int bright = stopped ? light : LightTexture.FULL_BRIGHT;
		new Boxes(ps, vc, bright, overlay, 128).area(-0.98, 0.58, 2.11, -0.6, 0.82, 2.15, 52, 96, 8, 6).area(0.6, 0.58, 2.11, 0.98, 0.82, 2.15, 52, 96, 8, 6)
				.area(-0.98, 0.62, -2.13, -0.55, 0.8, -2.09, 64, 96, 8, 6).area(0.55, 0.62, -2.13, 0.98, 0.8, -2.09, 64, 96, 8, 6);
		// the glass last: another buffer, and only one may be open at a time
		ps.pushPose();
		ps.translate(0, 1.0, 0.95);
		ps.mulPose(Axis.XP.rotationDegrees(-28));
		if (e.wear() < 0.75f) {
			new Boxes(ps, buffers.getBuffer(RenderType.entityTranslucent(getTextureLocation(e))), light, overlay, 128).area(-0.86, 0.02, 0.02, 0.86, 0.52, 0.03, 24, 96, 24, 14);
		}
		ps.popPose();
		ps.popPose();
		super.render(e, yaw, pt, ps, buffers, light);
	}

	/** Two square blocks, one turned by 45 degrees, with the round wheel painted on both sides. */
	private static void wheel(PoseStack ps, com.mojang.blaze3d.vertex.VertexConsumer vc, int light, int overlay) {
		for (int i = 0; i < 2; i++) {
			double r = 0.42 * 0.924;
			ps.pushPose();
			ps.mulPose(Axis.XP.rotationDegrees(i * 45));
			double in = r * 0.93;
			double w = 0.13 - i * 0.004;
			new Boxes(ps, vc, light, overlay, 128).box(-w, -in, -in, w, in, in, 24, 116);
			if (i == 0) {
				new Boxes(ps, vc, light, overlay, 128).area(-w - 0.02, -r * 0.78, -r * 0.78, w + 0.02, r * 0.78, r * 0.78, 2, 98, 16, 16);
			}
			ps.popPose();
		}
	}
}
