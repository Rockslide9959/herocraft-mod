package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.shield.ForceBubbleRenderer;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.entity.AegisDomeEntity;
import com.projecthero.mod.shield.ForceBubble;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the Mk XI Sentinel's Aegis Dome, the Iron Man energy shield at dome size (thinner faces seen from inside). */
public class AegisDomeRenderer extends EntityRenderer<AegisDomeEntity> {
	private static final float FADE_TICKS = 8f;

	public AegisDomeRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		this.shadowRadius = 0f;
	}

	@Override
	public void render(AegisDomeEntity dome, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		float age = dome.tickCount + partialTick;
		float in = Mth.clamp(age / FADE_TICKS, 0f, 1f);
		float out = Mth.clamp((dome.life() - age) / FADE_TICKS, 0f, 1f);
		float size = 1f - (1f - in) * (1f - in); // it swells up out of the ground
		ForceBubble.Style base = IronManArmoury.SHIELD_STYLE;
		ForceBubble.Style style = new ForceBubble.Style(base.rgb(), base.hotRgb(), base.accentRgb(), base.dust(), base.dustBig(),
				Math.max(0.1, dome.radius() * size));
		Vec3 at = dome.getPosition(partialTick);
		Vec3 cam = entityRenderDispatcher.camera.getPosition();
		pose.pushPose();
		pose.translate(cam.x - at.x, cam.y - at.y, cam.z - at.z); // the bubble is drawn in world coordinates
		ForceBubbleRenderer.draw(pose, buffers, cam, at, style, age, Math.min(in, out), cam.distanceTo(at) < dome.radius(), dome.health());
		pose.popPose();
	}

	@Override
	public ResourceLocation getTextureLocation(AegisDomeEntity dome) {
		return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
	}
}
