package com.projecthero.mod.client.city;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.crime.TimeBombEntity;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** City v2 part 6: a bundle of sticks with a clock on it that shows the time left; green once the wires are cut. */
public class TimeBombRenderer extends EntityRenderer<TimeBombEntity> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/city/time_bomb.png");

	public TimeBombRenderer(EntityRendererProvider.Context c) {
		super(c);
		shadowRadius = 0.35f;
	}

	@Override
	public ResourceLocation getTextureLocation(TimeBombEntity e) {
		return TEXTURE;
	}

	@Override
	public void render(TimeBombEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
		ps.pushPose();
		ps.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
		var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		Boxes b = new Boxes(ps, vc, light, 32);
		b.area(-0.36, 0, -0.24, 0.36, 0.36, 0.2, 0, 0, 24, 16); // the sticks
		b.area(-0.38, 0.06, -0.26, 0.38, 0.12, 0.22, 24, 24, 8, 8).area(-0.38, 0.25, -0.26, 0.38, 0.31, 0.22, 24, 24, 8, 8); // tape
		b.area(-0.22, 0.34, -0.16, 0.22, 0.42, 0.12, 0, 22, 16, 10); // case
		b.area(-0.2, 0.42, -0.1, 0.2, 0.62, 0.02, 0, 24, 16, 8);
		boolean cut = e.safe() || e.cut() > 0.5f;
		b.area(0.24, 0.3, 0.0, 0.29, 0.52, 0.05, 16, 16, 8, 8).area(0.18, 0.5, 0.0, 0.29, 0.54, 0.05, 16, 16, 8, 8);
		b.area(-0.29, 0.3, 0.02, -0.24, cut ? 0.4 : 0.56, 0.07, 24, 16, 8, 8);
		if (!cut) {
			b.area(-0.29, 0.52, 0.02, -0.18, 0.56, 0.07, 24, 16, 8, 8);
		}
		int s = Math.max(0, e.left()) / 20;
		String time = e.safe() ? "--:--" : "%d:%02d".formatted(s / 60, s % 60);
		Font font = getFont();
		ps.translate(0, 0.585, 0.025);
		ps.scale(0.0145f, -0.0145f, 0.0145f);
		font.drawInBatch(time, -font.width(time) / 2f, 0, e.safe() ? 0xFF55FF6A : e.left() < 200 && e.left() / 5 % 2 == 0 ? 0xFFFFC0B0 : 0xFFFF4A3A, false, ps.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
		ps.popPose();
		super.render(e, yaw, pt, ps, buffers, light);
	}
}
