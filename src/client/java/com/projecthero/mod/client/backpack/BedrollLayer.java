package com.projecthero.mod.client.backpack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.backpack.BackpackMod;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

/**
 * v0.18.3: the backpack's bedroll under anyone asleep on one ({@link BackpackMod#onBedroll}): a quilted mat in the bed's colour
 * (a shade darker), a white pillow under the head and a blanket in the bed's colour tucked over the legs. Drawn in the body's own
 * space (lying on the back, the body's +z faces the ground), so it lies with the sleeper; every viewer sees it (the sleeping
 * pose and {@link BackpackMod#BEDROLL} are synced).
 */
public class BedrollLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/backpack/bedroll.png");
	private static ModelPart mat;
	private static ModelPart pillow;
	private static ModelPart blanket;

	public BedrollLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	private static void build() {
		if (mat != null) {
			return;
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// the mat: head end to past the feet, under the back
		root.addOrReplaceChild("mat", CubeListBuilder.create().texOffs(0, 0).addBox(-10.0f, -11.0f, 2.1f, 20, 38, 2, new CubeDeformation(0f)),
				PartPose.ZERO);
		// the pillow: under the head (the back of the head sinks into it)
		root.addOrReplaceChild("pillow", CubeListBuilder.create().texOffs(0, 40).addBox(-6.0f, -10.0f, 1.0f, 12, 8, 3, new CubeDeformation(0.2f)),
				PartPose.ZERO);
		// the blanket: over the legs and belly, its sides tucked down to the mat
		root.addOrReplaceChild("blanket", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-8.8f, 5.0f, -3.0f, 17.6f, 21, 1, new CubeDeformation(0f))
				.texOffs(0, 0).addBox(-9.8f, 5.0f, -3.0f, 1, 21, 5.1f, new CubeDeformation(0f))
				.texOffs(0, 0).addBox(8.8f, 5.0f, -3.0f, 1, 21, 5.1f, new CubeDeformation(0f))
				.texOffs(0, 0).addBox(-8.8f, 25.0f, -2.0f, 17.6f, 1, 4.1f, new CubeDeformation(0f)), PartPose.ZERO);
		ModelPart baked = LayerDefinition.create(mesh, 64, 64).bakeRoot();
		mat = baked.getChild("mat");
		pillow = baked.getChild("pillow");
		blanket = baked.getChild("blanket");
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (player.isInvisible() || !BackpackMod.onBedroll(player)) {
			return;
		}
		Integer id = player.getAttached(BackpackMod.BEDROLL);
		int rgb = DyeColor.byId(id == null ? DyeColor.RED.getId() : id).getTextureDiffuseColor() & 0xFFFFFF;
		build();
		int overlay = LivingEntityRenderer.getOverlayCoords(player, 0f);
		var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		pose.pushPose();
		getParentModel().body.translateAndRotate(pose);
		mat.render(pose, buffer, light, overlay, 0xFF000000 | shade(rgb, 0.72f));
		pillow.render(pose, buffer, light, overlay, 0xFFFFFFFF);
		blanket.render(pose, buffer, light, overlay, 0xFF000000 | rgb);
		pose.popPose();
	}

	private static int shade(int rgb, float f) {
		int r = (int) (((rgb >> 16) & 0xFF) * f);
		int g = (int) (((rgb >> 8) & 0xFF) * f);
		int b = (int) ((rgb & 0xFF) * f);
		return r << 16 | g << 8 | b;
	}
}
