package com.projecthero.mod.client.space.mars.fighters;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.space.suit.SpaceGearMesh;
import com.projecthero.mod.space.mars.fighters.GladiatorGear;

import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** v0.18.2 Mars: the worn Crimsonite gladiator armour ({@code scratchpad/mars_fighters/gladiator.js}), hung on the posed limbs. */
public final class GladiatorArmorRenderer implements ArmorRenderer {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/mars/gladiator_armor.png"), GLOW = ProjectHeroMod.id("textures/entity/mars/gladiator_armor_glow.png");
	private static SpaceGearMesh mesh;

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, ItemStack stack, LivingEntity e, EquipmentSlot slot, int light, HumanoidModel<LivingEntity> m) {
		boolean foil = stack.hasFoil(), slim = slim(e);
		switch (slot) {
			case HEAD -> part(pose, buffers, m.head, "head", light, foil, 0);
			case CHEST -> {
				part(pose, buffers, m.body, "body", light, foil, 0);
				part(pose, buffers, m.rightArm, "right_arm", light, foil, slim ? -1 : 0);
				part(pose, buffers, m.leftArm, "left_arm", light, foil, slim ? 1 : 0);
			}
			case LEGS -> {
				part(pose, buffers, m.rightLeg, "right_leg", light, foil, 0);
				part(pose, buffers, m.leftLeg, "left_leg", light, foil, 0);
			}
			case FEET -> {
				part(pose, buffers, m.rightLeg, "right_boot", light, foil, 0);
				part(pose, buffers, m.leftLeg, "left_boot", light, foil, 0);
			}
			default -> {
			}
		}
	}

	private static boolean slim(LivingEntity e) {
		return e instanceof AbstractClientPlayer p && p.getSkin().model() == PlayerSkin.Model.SLIM;
	}

	/** {@code slim}: -1 or 1 on a slim right or left arm, which is a pixel narrower on the outside. */
	private static void part(PoseStack pose, MultiBufferSource buffers, ModelPart bone, String name, int light, boolean foil, int slim) {
		if (mesh == null) {
			mesh = new SpaceGearMesh("gladiator_armor");
		}
		pose.pushPose();
		bone.translateAndRotate(pose);
		if (slim != 0) {
			pose.translate(-slim * 0.2f / 16, 0, 0);
			pose.scale(0.8f, 1, 1);
		}
		mesh.render(name + "/solid", pose, ItemRenderer.getArmorFoilBuffer(buffers, RenderType.armorCutoutNoCull(TEXTURE), foil), light);
		mesh.render(name + "/glow", pose, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT);
		if (com.projecthero.mod.client.shangchi.RingFit.wants() && name.endsWith("_arm")) { // v0.18.11
			com.projecthero.mod.client.shangchi.RingFit.note(TEXTURE, slim == 0 ? mesh.faces(name + "/solid") : mesh.faces(name + "/solid", 0.8f, -slim * 0.2f / 16), SpaceGearMesh.STRIDE, name.startsWith("right"));
		}
		pose.popPose();
	}

	/** The wearer's second skin layer goes under the pieces that cover it. */
	public static void hideOverlays(Player p, PlayerModel<?> m) {
		if (p.getItemBySlot(EquipmentSlot.HEAD).is(GladiatorGear.HELMET)) {
			m.hat.visible = false;
		}
		if (p.getItemBySlot(EquipmentSlot.CHEST).is(GladiatorGear.CHESTPLATE)) {
			m.jacket.visible = false;
			m.leftSleeve.visible = false;
			m.rightSleeve.visible = false;
		}
		if (p.getItemBySlot(EquipmentSlot.LEGS).is(GladiatorGear.LEGGINGS)) {
			m.leftPants.visible = false;
			m.rightPants.visible = false;
		}
	}

	/** Your own armoured arm in first person. */
	public static void renderHand(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, ModelPart arm, boolean right) {
		if (p.getItemBySlot(EquipmentSlot.CHEST).is(GladiatorGear.CHESTPLATE)) {
			part(pose, buffers, arm, right ? "right_arm" : "left_arm", light, false, slim(p) ? right ? -1 : 1 : 0);
		}
	}
}
