package com.projecthero.mod.client.viltrumite;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.viltrumite.gear.ViltrumiteArmorItem;

import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11: the Viltrumite Battle Armour on a body: the normal armour shape with raised plates on it (pauldrons, gorget, chest emblem, back
 * plate, bracers, shin guards, hip plates, a low crest), and Thragg's crimson cape on the Regent's Cuirass. Double-resolution sheets on a
 * 64x96 layout, painted by {@code scratchpad/viltrum_gear_v01811/gen_assets.js}.
 */
public final class ViltrumiteArmorRenderer implements ArmorRenderer {
	private static final ResourceLocation OUTER = ProjectHeroMod.id("textures/models/armor/viltrumite_outer.png");
	private static final ResourceLocation INNER = ProjectHeroMod.id("textures/models/armor/viltrumite_inner.png");
	private static final ResourceLocation REGENT = ProjectHeroMod.id("textures/models/armor/regent_outer.png");

	private HumanoidModel<LivingEntity> outer, inner;
	private ModelPart cape;

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, ItemStack stack, LivingEntity entity, EquipmentSlot slot, int light,
			HumanoidModel<LivingEntity> context) {
		if (outer == null) {
			ModelPart root = outerLayer().bakeRoot();
			outer = new HumanoidModel<>(root);
			cape = root.getChild("body").getChild("cape");
			inner = new HumanoidModel<>(innerLayer().bakeRoot());
		}
		boolean regent = stack.getItem() instanceof ViltrumiteArmorItem a && a.regent();
		HumanoidModel<LivingEntity> m = slot == EquipmentSlot.LEGS ? inner : outer;
		context.copyPropertiesTo(m);
		m.setAllVisible(false);
		switch (slot) {
			case HEAD -> m.head.visible = true;
			case CHEST -> {
				m.body.visible = true;
				m.rightArm.visible = true;
				m.leftArm.visible = true;
				cape.visible = regent;
				float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
				float speed = entity.isPassenger() ? 0 : Math.min(1f, entity.walkAnimation.speed(partial) + (float) entity.getDeltaMovement().horizontalDistance());
				cape.xRot = 0.09f + speed * 0.75f + Mth.sin((entity.tickCount + partial) * 0.09f) * 0.025f;
			}
			case LEGS -> {
				m.body.visible = true;
				m.rightLeg.visible = true;
				m.leftLeg.visible = true;
			}
			case FEET -> {
				m.rightLeg.visible = true;
				m.leftLeg.visible = true;
			}
			default -> {
				return;
			}
		}
		ArmorRenderer.renderPart(pose, buffers, light, stack, m, slot == EquipmentSlot.LEGS ? INNER : regent ? REGENT : OUTER);
		com.projecthero.mod.client.shangchi.RingFit.note(slot == EquipmentSlot.LEGS ? INNER : regent ? REGENT : OUTER, m);
	}

	private static CubeListBuilder box(int u, int v, boolean mirror, float x, float y, float z, float w, float h, float d, float grow) {
		return CubeListBuilder.create().texOffs(u, v).mirror(mirror).addBox(x, y, z, w, h, d, new CubeDeformation(grow));
	}

	private static LayerDefinition outerLayer() {
		MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(1.0f));
		PartDefinition r = mesh.getRoot();
		r.getChild("head").addOrReplaceChild("crest", box(44, 50, false, -0.5f, -10.2f, -4.5f, 1, 2, 8, 0.2f), PartPose.ZERO);
		PartDefinition body = r.getChild("body");
		body.addOrReplaceChild("gorget", box(22, 32, false, -5, -1.2f, -3, 10, 2, 6, 0.25f), PartPose.ZERO);
		body.addOrReplaceChild("emblem", box(22, 40, false, -3, 1.6f, -3.7f, 6, 5, 1, 0.1f), PartPose.ZERO);
		body.addOrReplaceChild("back", box(36, 40, false, -3, 1.4f, 2.7f, 6, 8, 1, 0.1f), PartPose.ZERO);
		body.addOrReplaceChild("cape", box(0, 64, false, -5, 0, 0, 10, 16, 1, 0f), PartPose.offset(0, 0.3f, 3.6f));
		for (boolean left : new boolean[] { false, true }) {
			PartDefinition arm = r.getChild(left ? "left_arm" : "right_arm"), leg = r.getChild(left ? "left_leg" : "right_leg");
			float x = left ? -1 : -4;
			arm.addOrReplaceChild("pauldron", box(0, 32, left, x, -3.4f, -3, 5, 4, 6, 0.45f), PartPose.rotation(0, 0, left ? -0.12f : 0.12f));
			arm.addOrReplaceChild("lame", box(0, 42, left, left ? -0.2f : -3.8f, 0.8f, -3, 4, 2, 6, 0.4f), PartPose.ZERO);
			arm.addOrReplaceChild("bracer", box(0, 50, left, left ? -1.5f : -3.5f, 5.6f, -2.5f, 5, 3, 5, 0.75f), PartPose.ZERO);
			leg.addOrReplaceChild("shin", box(22, 46, left, -2, 6.2f, -3.6f, 4, 5, 1, 0.15f), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 64, 96);
	}

	private static LayerDefinition innerLayer() {
		MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(0.5f));
		for (String leg : new String[] { "right_leg", "left_leg" }) {
			mesh.getRoot().getChild(leg).addOrReplaceChild("tasset", box(0, 32, leg.startsWith("l"), -2, -0.4f, -3.1f, 4, 5, 1, 0.1f), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 64, 96);
	}
}
