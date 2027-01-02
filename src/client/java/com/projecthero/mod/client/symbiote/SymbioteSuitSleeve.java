package com.projecthero.mod.client.symbiote;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.5: the first-person sleeve of the new Symbiote suit -- the same two boxes as the suit's arm bone (base inflated 0.3,
 * raised shell 0.55, player-skin UVs, so the 128 px texture shows at full detail), in the wearer's colours
 * ({@link SymbioteSuitTint}), coming out of the goo with the suit ({@code SymbioteSuitUpView}, v0.18.12) (no sheen / vein overlay since the user asked for
 * the glint to go). Baked once from a code-built mesh; no model layer to register.
 */
public final class SymbioteSuitSleeve {
	private static ModelPart right;
	private static ModelPart left;

	private SymbioteSuitSleeve() {
	}

	private static void ensure() {
		if (right != null) {
			return;
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("right", CubeListBuilder.create()
				.texOffs(40, 16).addBox(-3f, -2f, -2f, 4f, 12f, 4f, new CubeDeformation(0.3f))
				.texOffs(40, 32).addBox(-3f, -2f, -2f, 4f, 12f, 4f, new CubeDeformation(0.55f)),
				PartPose.offset(-5f, 2f, 0f));
		root.addOrReplaceChild("left", CubeListBuilder.create()
				.texOffs(32, 48).addBox(-1f, -2f, -2f, 4f, 12f, 4f, new CubeDeformation(0.3f))
				.texOffs(48, 48).addBox(-1f, -2f, -2f, 4f, 12f, 4f, new CubeDeformation(0.55f)),
				PartPose.offset(5f, 2f, 0f));
		ModelPart baked = LayerDefinition.create(mesh, 64, 64).bakeRoot();
		right = baked.getChild("right");
		left = baked.getChild("left");
	}

	public static void render(PoseStack pose, MultiBufferSource buffers, int light, ModelPart vanillaArm, boolean rightSide, Player player) {
		ensure();
		if (com.projecthero.mod.client.symbiote.suitup.SymbioteSuitUpView.strippedButWorn(player)) {
			return;
		}
		ModelPart arm = rightSide ? right : left;
		arm.copyFrom(vanillaArm);
		arm.visible = true;
		// v0.17.5: slim (3 px) arms -- the same boxes squeezed one pixel narrower on the outer side, every texel kept (as the
		// third-person suit does in SuperheroArmorRenderer#renderCube)
		boolean slim = player instanceof net.minecraft.client.player.AbstractClientPlayer cp
				&& cp.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
		if (slim) {
			pose.pushPose();
			vanillaArm.translateAndRotate(pose);
			// the boxes run x -3..1 (right) / -1..3 (left) from the pivot; the base box's inflated inner edge (+-1.3 px) stays and its 4.6 px
			// inflated width becomes 3.6 (so the 0.3 px clearance over the slim skin and its sleeve layer is kept)
			float inner = (rightSide ? 1.3f : -1.3f) / 16f;
			pose.translate(inner, 0f, 0f);
			pose.scale(3.6f / 4.6f, 1f, 1f);
			pose.translate(-inner, 0f, 0f);
			arm.setPos(0f, 0f, 0f);
			arm.setRotation(0f, 0f, 0f);
			try {
				renderArm(pose, buffers, light, arm, rightSide, player);
			} finally {
				pose.popPose();
			}
			return;
		}
		renderArm(pose, buffers, light, arm, rightSide, player);
	}

	private static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, ModelPart arm, boolean rightSide, Player player) {
		ResourceLocation base = SymbioteSuitTint.suit(player);
		ResourceLocation texture = com.projecthero.mod.client.symbiote.suitup.SymbioteSuitUpView.handTexture(player, base);
		arm.render(pose, buffers.getBuffer(RenderType.armorCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY);
		// (v0.17.5: no sheen / vein passes any more -- they read as an enchantment glint)
	}
}
