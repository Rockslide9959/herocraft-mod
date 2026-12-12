package com.projecthero.mod.client.saiyan.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.cinematic.SceneDraw;
import com.projecthero.mod.client.saiyan.aura.SaiyanAuraRenderType;
import com.projecthero.mod.saiyan.ape.PowerBallEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: the thrown Power Ball ({@link PowerBallEntity}) -- a white-hot core in a pale blue glow. The glow grows as it climbs (it
 * ends 40 blocks up, so it has to read from the ground), and it is drawn for everyone in range, not only the thrower.
 */
public class PowerBallRenderer extends EntityRenderer<PowerBallEntity> {
	public PowerBallRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public ResourceLocation getTextureLocation(PowerBallEntity entity) {
		return ResourceLocation.withDefaultNamespace("textures/misc/white.png");
	}

	@Override
	public void render(PowerBallEntity ball, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		float time = ball.tickCount + partial;
		// in the pose's own frame the ball's centre is 0.75 up from its feet: draw around that, with the camera at the feet
		Vec3 c = new Vec3(0, 0.75, 0);
		SceneDraw g = new SceneDraw(buffers.getBuffer(SaiyanAuraRenderType.GLOW), pose.last().pose(), Vec3.ZERO);
		float grow = Mth.clamp(time / 70f, 0f, 1f);
		double core = Mth.lerp(grow, 0.35, 0.8);
		float pulse = 0.85f + 0.15f * Mth.sin(time * 0.6f);
		g.sphere(c, core * 4.0, 1.0, 0x9FC0FF, 0.10f * pulse, 14, 0f, time);
		g.sphere(c, core * 2.2, 1.0, 0xBCD4FF, 0.22f * pulse, 14, 0.1f, time);
		g.sphere(c, core * 1.4, 1.0, 0xDCE8FF, 0.45f, 14, 0.05f, time);
		g.sphere(c, core, 1.0, 0xF8FBFF, 0.95f, 14, 0f, time);
		super.render(ball, yaw, partial, pose, buffers, light);
	}
}
