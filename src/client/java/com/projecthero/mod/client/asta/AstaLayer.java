package com.projecthero.mod.client.asta;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaForm;
import com.projecthero.mod.asta.AstaItems;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.7 Asta's extras on the player model: the five-leaf grimoire floating at his left hip (every form but Devil Union, which has its
 * own body); in Black Form (one wing) one horn and one tattered black wing on his right; in the full form two horns and two wings that
 * spread and beat while he flies.
 */
public class AstaLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation PARTS = ProjectHeroMod.id("textures/entity/asta/asta_parts.png");
	private static final ResourceLocation WING = ProjectHeroMod.id("textures/entity/asta/asta_wing.png");
	private static ModelPart horn, wing;

	public AstaLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	private static void bake() {
		if (horn != null) {
			return;
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition h = root.addOrReplaceChild("horn", CubeListBuilder.create().texOffs(0, 0).addBox(-1f, -2f, -1f, 2, 2, 2), PartPose.ZERO);
		PartDefinition mid = h.addOrReplaceChild("mid", CubeListBuilder.create().texOffs(8, 0).addBox(-0.75f, -2f, -0.75f, 1.5f, 2, 1.5f),
				PartPose.offsetAndRotation(0f, -2f, 0f, -0.3f, 0f, 0f));
		mid.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(16, 0).addBox(-0.5f, -2.5f, -0.5f, 1, 3, 1),
				PartPose.offsetAndRotation(0f, -1.8f, 0f, -0.35f, 0f, 0f));
		ModelPart baked = LayerDefinition.create(mesh, 64, 64).bakeRoot();
		horn = baked.getChild("horn");
		// v0.18.7 rework (user: see-through forms looked bad): a solid wing -- a bar along the top, five 1-px feathers hanging from it,
		// longest towards the tip, each fanned a little further back; its own fully opaque texture
		MeshDefinition wm = new MeshDefinition();
		PartDefinition w = wm.getRoot().addOrReplaceChild("wing", CubeListBuilder.create().texOffs(0, 0).addBox(0f, -2f, -1f, 16, 2, 2), PartPose.ZERO);
		int[] len = { 9, 12, 14, 15, 13 };
		for (int k = 0; k < 5; k++) {
			w.addOrReplaceChild("feather" + k, CubeListBuilder.create().texOffs(k * 8, 8).addBox(-1.6f, 0f, -0.5f, 3.2f, len[k], 1f),
					PartPose.offsetAndRotation(1.8f + k * 3.2f, -0.5f, 0.3f * k, 0.06f * k, 0f, -0.08f + 0.05f * k));
		}
		wing = LayerDefinition.create(wm, 64, 32).bakeRoot().getChild("wing");
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial,
			float age, float netYaw, float pitch) {
		if (p.isInvisible()) {
			return;
		}
		if (AstaPose.holds(p)) {
			AstaPose.renderThirdPerson(p, getParentModel(), pose, buffers, light); // v0.18.7 rework: the sword along each cut
		}
		if (!Asta.hasPower(p)) {
			return;
		}
		AstaForm f = Asta.form(p);
		if (f == AstaForm.DEVIL_UNION) {
			return;
		}
		bake();
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		// the grimoire at his left hip, bobbing
		pose.pushPose();
		model.body.translateAndRotate(pose);
		pose.translate(0.33, 0.62 + Mth.sin(age * 0.08f) * 0.02, 0.02);
		pose.mulPose(Axis.YP.rotationDegrees(90f));
		pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 0.05f) * 4f));
		pose.scale(0.32f, 0.32f, 0.32f);
		Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(AstaItems.FIVE_LEAF_GRIMOIRE), ItemDisplayContext.FIXED, light,
				OverlayTexture.NO_OVERLAY, pose, buffers, p.level(), p.getId());
		pose.popPose();
		if (!f.black()) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS));
		boolean both = f == AstaForm.BLACK_FULL;
		// horns: his right (model -x) first; both in the full form
		for (int side = 0; side < (both ? 2 : 1); side++) {
			float sx = side == 0 ? -1f : 1f;
			pose.pushPose();
			model.head.translateAndRotate(pose);
			pose.translate(sx * 2.6f / 16f, -7.6f / 16f, -1.2f / 16f);
			pose.mulPose(Axis.ZP.rotation(sx * -0.45f));
			pose.mulPose(Axis.XP.rotation(0.25f));
			horn.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		// wings: one on his right (partial), two (full); they spread and beat in flight
		// the one-wing Black Form beats its wing through the dash and the hover too
		boolean flying = Asta.isFlying(p) || (f == AstaForm.BLACK_PARTIAL && !p.onGround());
		float beat = flying ? Mth.sin(age * 0.45f) : Mth.sin(age * 0.06f) * 0.25f;
		for (int side = 0; side < (both ? 2 : 1); side++) {
			float sx = side == 0 ? -1f : 1f;
			pose.pushPose();
			model.body.translateAndRotate(pose);
			pose.translate(sx * 1.2f / 16f, 1.5f / 16f, 2.2f / 16f);
			float spread = (flying ? 0.35f : 0.85f) + beat * (flying ? 0.45f : 0.08f);
			pose.mulPose(Axis.YP.rotation(sx > 0 ? -spread : Mth.PI + spread));
			pose.mulPose(Axis.ZP.rotation(sx * 0f + (flying ? 0.1f : 0.25f) * (sx > 0 ? 1f : -1f)));
			float s = both ? 1f : 0.9f;
			pose.scale(s, s, s);
			pose.mulPose(Axis.ZP.rotation(-0.35f)); // the bar rises from the shoulder, feathers hang below
			wing.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(WING)), light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
	}
}
