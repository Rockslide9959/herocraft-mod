package com.projecthero.mod.client.shangchi;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** v0.18.11 Shang-Chi's headband: a strip of red cloth over his own hair, knotted at the back, the two ends blowing behind him when he moves. */
public final class ShangHeadband {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/shangchi/headband.png");
	private static ModelPart root;

	private ShangHeadband() {
	}

	private static ModelPart root() {
		if (root == null) {
			MeshDefinition mesh = new MeshDefinition();
			var band = mesh.getRoot().addOrReplaceChild("band", CubeListBuilder.create()
					.texOffs(0, 0).addBox(-4, -6.9f, -4, 8, 1.5f, 8, new CubeDeformation(0.62f, 0.12f, 0.62f))
					.texOffs(0, 12).addBox(-1, -7.2f, 4.4f, 2, 2, 1), PartPose.ZERO);
			for (int i = 0; i < 2; i++) {
				band.addOrReplaceChild("end" + i, CubeListBuilder.create().texOffs(8 + i * 6, 12).addBox(-1, 0, 0, 2, 6, 0.01f),
						PartPose.offset(i == 0 ? -0.5f : 0.5f, -5.9f, 5.1f));
			}
			root = LayerDefinition.create(mesh, 64, 32).bakeRoot();
		}
		return root;
	}

	public static void render(PoseStack pose, MultiBufferSource buffers, int light, int overlay, LivingEntity e, ModelPart head) {
		if (!head.visible) {
			return;
		}
		ModelPart band = root().getChild("band");
		band.copyFrom(head);
		float t = (float) ShangClock.now() + e.getId() * 7, go = (float) Mth.clamp(Math.hypot(e.getX() - e.xo, e.getZ() - e.zo) * 5, 0, 1);
		for (int i = 0; i < 2; i++) {
			ModelPart end = band.getChild("end" + i);
			end.xRot = 0.16f + 1.05f * go + Mth.sin(t * (0.09f + 0.35f * go) + i * 1.7f) * (0.05f + 0.13f * go) - Math.min(0, head.xRot) * 0.6f;
			end.zRot = (i == 0 ? 0.26f : -0.26f) + Mth.sin(t * 0.13f + i * 2.1f) * (0.04f + 0.08f * go);
		}
		band.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay);
	}
}
