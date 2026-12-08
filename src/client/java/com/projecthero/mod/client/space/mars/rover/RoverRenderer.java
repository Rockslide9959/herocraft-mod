package com.projecthero.mod.client.space.mars.rover;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.space.suit.SpaceGearMesh;
import com.projecthero.mod.space.mars.rover.RoverVehicle;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.2: draws anything that drives like the Mars Rover (mesh: {@code scratchpad/mars_v0182/rover.js}). For another look, pass another
 * mesh and texture with the same part names (body, frame, canopy, cargo, motor, battery, arm, wheel, dish, helm) or override {@link #parts}.
 */
public class RoverRenderer<T extends RoverVehicle> extends EntityRenderer<T> {
	private static final float WHEEL_X = 21.5f / 16, WHEEL_R = 9.6f / 16;
	private static final float[] AXLES = { -30 / 16f, 2 / 16f, 30 / 16f };

	protected final SpaceGearMesh mesh;
	private final ResourceLocation texture;

	public RoverRenderer(EntityRendererProvider.Context ctx) {
		this(ctx, "mars_rover", ProjectHeroMod.id("textures/entity/mars_rover.png"));
	}

	/** {@code mesh}: a name in assets/projecthero/space_gear. */
	public RoverRenderer(EntityRendererProvider.Context ctx, String mesh, ResourceLocation texture) {
		super(ctx);
		this.mesh = new SpaceGearMesh(mesh);
		this.texture = texture;
		shadowRadius = 1.7f;
	}

	@Override
	public ResourceLocation getTextureLocation(T e) {
		return texture;
	}

	protected boolean hasWheel(T e, int index) {
		return true;
	}

	protected boolean lampsOn(T e) {
		return e.isVehicle();
	}

	/** The fixed parts of the body. The glass is drawn last. */
	protected void parts(T e, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		for (String p : new String[] { "body", "frame", "cargo", "motor", "battery" }) {
			part(e, p, pose, buffers, light);
		}
	}

	protected String glass(T e) {
		return "canopy";
	}

	protected final void part(T e, String name, PoseStack pose, MultiBufferSource buffers, int light) {
		mesh.render(name + "/solid", pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light);
		boolean on = lampsOn(e);
		mesh.render(name + "/glow", pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), on ? LightTexture.FULL_BRIGHT : light, on ? -1 : 0xFF7A7A7A);
	}

	@Override
	public void render(T e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		super.render(e, yaw, pt, pose, buffers, light);
		pose.pushPose();
		pose.translate(0, e.bodyY(pt) - Mth.lerp(pt, e.yOld, e.getY()), 0);
		pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		pose.scale(-1, -1, 1); // like a living model: y down, front -z
		float pitch = e.pitch(pt), roll = e.roll(pt), spin = e.wheel(pt), turned = e.turned(pt);
		// the wheels keep to the ground's slope; the body leans the same way
		pose.mulPose(Axis.XP.rotationDegrees(-pitch));
		pose.mulPose(Axis.ZP.rotationDegrees(-roll));
		for (int side = -1; side <= 1; side += 2) {
			pose.pushPose();
			pose.translate(side * WHEEL_X * 0.83f, 0, 0);
			part(e, "arm", pose, buffers, light);
			pose.popPose();
			for (int i = 0; i < 3; i++) {
				if (!hasWheel(e, (side < 0 ? 0 : 3) + i)) {
					continue;
				}
				pose.pushPose();
				pose.translate(side * WHEEL_X, -WHEEL_R, AXLES[i]);
				pose.mulPose(Axis.YP.rotationDegrees(turned * (i == 0 ? 26 : i == 2 ? -14 : 0)));
				if (side < 0) {
					pose.mulPose(Axis.YP.rotationDegrees(180));
				}
				pose.mulPose(Axis.XP.rotation(spin * side));
				part(e, "wheel", pose, buffers, light);
				pose.popPose();
			}
		}
		parts(e, pt, pose, buffers, light);
		pose.pushPose();
		pose.translate(-7.6f / 16, -31 / 16f, -10 / 16f);
		pose.mulPose(Axis.ZP.rotationDegrees(turned * 110));
		part(e, "helm", pose, buffers, light);
		pose.popPose();
		pose.pushPose();
		pose.translate(-0.5f, -46.5f / 16, 9.5f / 16);
		pose.mulPose(Axis.YP.rotationDegrees(lampsOn(e) ? (e.tickCount + pt) * 1.5f : 140));
		part(e, "dish", pose, buffers, light);
		pose.popPose();
		String glass = glass(e);
		if (glass != null) {
			mesh.render(glass + "/glass", pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), light);
		}
		pose.popPose();
	}
}
