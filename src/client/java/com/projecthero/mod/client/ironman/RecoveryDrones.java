package com.projecthero.mod.client.ironman;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryFall;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "drones will fly in and fetch the broken suits"): three small Stark drones that come down to a fallen suit, take it on their
 * cables, carry it and fly off again. Drawn with the suit they fetch; there is nothing of them on the server, so nothing to shoot, catch or farm.
 */
final class RecoveryDrones {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/recovery_drone.png");
	private static final int COUNT = 3;
	private static final float SIZE = 0.058f;
	/** Ticks they take to come down; then the cables go out. */
	private static final float DOWN = 40f, CABLES = 12f;
	/** Where the three cables hold it, from its middle: both shoulders and the small of its back. */
	private static final double[][] HOLD = { { 0.3, 0.42, 0 }, { -0.3, 0.42, 0 }, { 0, 0.16, -0.17 } };
	private static ModelPart hull, light, blades;

	private RecoveryDrones() {
	}

	private static void bake() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		CubeListBuilder b = CubeListBuilder.create();
		b.texOffs(0, 0).addBox(-3.5f, -2, -5, 7, 4, 10);
		b.texOffs(48, 0).addBox(-2.5f, -3, -3.5f, 5, 1, 7).texOffs(48, 0).addBox(-2, -1.5f, -6, 4, 3, 1).texOffs(48, 0).addBox(-1, -3.5f, 2, 2, 2, 4);
		for (int x = -1; x <= 1; x += 2) {
			for (int z = -1; z <= 1; z += 2) {
				float cx = x * 7.5f, cz = z * 6.5f;
				b.texOffs(0, 20).addBox(Math.min(x * 3f, x * 6f), -0.5f, cz - 0.75f, 3, 1, 1.5f);
				b.texOffs(48, 20).addBox(cx - 3.5f, -1, cz - 3.5f, 7, 2, 1).texOffs(48, 20).addBox(cx - 3.5f, -1, cz + 2.5f, 7, 2, 1);
				b.texOffs(48, 20).addBox(cx - 3.5f, -1, cz - 2.5f, 1, 2, 5).texOffs(48, 20).addBox(cx + 2.5f, -1, cz - 2.5f, 1, 2, 5);
				b.texOffs(0, 20).addBox(cx - 0.75f, -0.75f, cz - 0.75f, 1.5f, 1.5f, 1.5f);
			}
		}
		b.texOffs(0, 20).addBox(-1.5f, 2, -1.5f, 3, 1.5f, 3); // the winch
		root.addOrReplaceChild("hull", b, PartPose.ZERO);
		root.addOrReplaceChild("light", CubeListBuilder.create().texOffs(0, 40).addBox(-1.2f, -0.8f, -6.4f, 2.4f, 1.6f, 1)
				.texOffs(0, 40).addBox(-3.7f, -0.4f, -2, 0.5f, 0.8f, 4).texOffs(0, 40).addBox(3.2f, -0.4f, -2, 0.5f, 0.8f, 4), PartPose.ZERO);
		root.addOrReplaceChild("blades", CubeListBuilder.create().texOffs(48, 40).addBox(-2.4f, -0.2f, -0.4f, 4.8f, 0.3f, 0.8f), PartPose.ZERO);
		ModelPart all = LayerDefinition.create(mesh, 128, 64).bakeRoot();
		hull = all.getChild("hull");
		light = all.getChild("light");
		blades = all.getChild("blades");
	}

	/** {@code pose} is at the suit entity's own place. */
	static void render(IronManSentryEntity s, FallenSuits.View v, FallenSuits.Frame f, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight) {
		boolean come = v.stage == SentryFall.COME, away = v.stage == SentryFall.AWAY;
		if (!come && !away && v.stage != SentryFall.LIFT && v.stage != SentryFall.PLACE || s.isPassenger()) {
			return;
		}
		if (hull == null) {
			bake();
		}
		float age = v.age + partialTick, time = s.tickCount + partialTick;
		float out = 0f, cable = 1f;
		if (come) {
			float k = Mth.clamp(age / DOWN, 0f, 1f);
			out = (1 - k) * (1 - k) * (1 - k);
			cable = Mth.clamp((age - DOWN) / CABLES, 0f, 1f);
		} else if (away) {
			float k = Mth.clamp(age / SentryFall.AWAY_TICKS, 0f, 1f);
			out = k * k;
			cable = Mth.clamp(1f - age / 5f, 0f, 1f);
		}
		Vec3 me = s.getPosition(partialTick), going = new Vec3(s.getX() - s.xo, 0, s.getZ() - s.zo);
		double fast = Math.min(1, going.length());
		float yaw = s.getViewYRot(partialTick);
		for (int i = 0; i < COUNT; i++) {
			double a = Math.toRadians(yaw + (i == 0 ? 0 : i == 1 ? 180 : 270)), r = 1.0 + out * 1.4; // (a drone is 1.3 wide)
			Vec3 at = f.middle().add(Math.cos(a) * r, 1.55 + Math.sin(time * 0.13 + i * 2.1) * 0.05, Math.sin(a) * r)
					.add(v.way.scale(out * v.far)).subtract(going.scale(0.12)).subtract(me);
			Vec3 to = f.point(HOLD[i][0], HOLD[i][1], HOLD[i][2]).subtract(me);
			if (cable > 0.01f) {
				Vec3 winch = at.add(0, -0.2, 0), end = winch.lerp(to, cable);
				cable(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), winch, end, 0.018f, packedLight); // (asked for anew each time: another kind ends it)
			}
			pose.pushPose();
			pose.translate(at.x, at.y, at.z);
			pose.mulPose(Axis.YP.rotationDegrees(180f - yaw));
			pose.mulPose(Axis.XP.rotationDegrees((float) (-fast * 16 - (come ? out * 25 : 0))));
			pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.17f + i) * 3f));
			pose.scale(SIZE, -SIZE, SIZE);
			pose.scale(16f, 16f, 16f); // (model parts count in sixteenths)
			hull.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), packedLight, OverlayTexture.NO_OVERLAY);
			for (int m = 0; m < 4; m++) {
				pose.pushPose();
				pose.translate((m % 2 == 0 ? -7.5 : 7.5) / 16, 0, (m < 2 ? -6.5 : 6.5) / 16);
				pose.mulPose(Axis.YP.rotationDegrees(time * 67f * (m == 0 || m == 3 ? 1 : -1)));
				blades.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), packedLight, OverlayTexture.NO_OVERLAY);
				pose.mulPose(Axis.YP.rotationDegrees(90));
				blades.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), packedLight, OverlayTexture.NO_OVERLAY);
				pose.popPose();
			}
			light.render(pose, buffers.getBuffer(RenderType.eyes(TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
	}

	private static void cable(PoseStack pose, VertexConsumer out, Vec3 a, Vec3 b, float w, int light) {
		PoseStack.Pose p = pose.last();
		Matrix4f m = p.pose();
		for (int i = 0; i < 2; i++) {
			float x = i == 0 ? w : 0, z = i == 0 ? 0 : w;
			corner(out, p, m, a, -x, -z, 0.55f, light);
			corner(out, p, m, b, -x, -z, 0.55f, light);
			corner(out, p, m, b, x, z, 0.56f, light);
			corner(out, p, m, a, x, z, 0.56f, light);
		}
	}

	private static void corner(VertexConsumer out, PoseStack.Pose p, Matrix4f m, Vec3 at, float x, float z, float u, int light) {
		out.addVertex(m, (float) at.x + x, (float) at.y, (float) at.z + z).setColor(0xFFB8BCC4).setUv(u, 0.72f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(p, 0, 1, 0);
	}
}
