package com.projecthero.mod.client.city;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import com.projecthero.mod.city.CityBlocks;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11 City v2 (user: "like the video"): a Repair Worker has two loose arms instead of the villager's folded ones. They
 * swing at its sides, swing its tool, carry the next block in front of it, or wave when it is stuck. The arms are two more
 * parts of the villager model ({@code CityVillagerArmsMixin}) that use the folded arms' spots on the texture, so every
 * biome's sleeves and any resource pack fit.
 */
public final class CityBuilderArms extends RenderLayer<Villager, VillagerModel<Villager>> {
	public static final String RIGHT = "projecthero_right_arm", LEFT = "projecthero_left_arm";

	private final ItemInHandRenderer items;

	private CityBuilderArms(RenderLayerParent<Villager, VillagerModel<Villager>> parent, ItemInHandRenderer items) {
		super(parent);
		this.items = items;
	}

	@SuppressWarnings("unchecked")
	static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof VillagerRenderer villagers) {
				helper.register(new CityBuilderArms(villagers, context.getItemInHandRenderer()));
			}
		});
	}

	public static boolean looseArms(Entity e) {
		return e instanceof Villager v && !v.isBaby() && v.getVillagerData().getProfession() == CityBlocks.REPAIR_WORKER;
	}

	/** The block it brings to its next spot; empty while it swings its tool. */
	private static ItemStack carried(Villager v, float attackTime) {
		ItemStack s = v.getOffhandItem();
		return attackTime > 0f || CityBuilderMarks.stuck(v.getId()) || !(s.getItem() instanceof BlockItem) ? ItemStack.EMPTY : s;
	}

	/** Poses the arms (the concept video's angles). */
	public static void pose(Villager v, ModelPart right, ModelPart left, float limbSwing, float limbSwingAmount, float age, float attackTime) {
		float walk = Mth.cos(limbSwing * 0.6662f) * Math.min(1f, limbSwingAmount) * 0.7f;
		right.setRotation(-walk, 0f, 0f);
		left.setRotation(walk, 0f, 0f);
		if (CityBuilderMarks.stuck(v.getId())) {
			float wave = Mth.sin(age * 0.4f) * 0.2f;
			right.setRotation(-2.7f + wave, 0f, -0.2f);
			left.setRotation(-2.7f - wave, 0f, 0.2f);
		} else if (!carried(v, attackTime).isEmpty()) {
			right.setRotation(-1.15f, -0.1f, 0f);
			left.setRotation(-1.15f, 0.1f, 0f);
		} else if (!v.getMainHandItem().isEmpty() && (attackTime > 0f || v.isNoAi())) { // (no AI: standing at its work spot)
			right.setRotation(-1.75f + Mth.sin(attackTime * Mth.PI) * 1.15f, -0.12f, 0f);
		}
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, Villager v, float limbSwing, float limbSwingAmount, float partialTick,
			float age, float headYaw, float headPitch) {
		if (!looseArms(v) || v.isInvisible()) {
			return;
		}
		ItemStack block = carried(v, getParentModel().attackTime);
		if (!block.isEmpty()) {
			pose.pushPose();
			pose.translate(0, 7 / 16f, -10 / 16f);
			pose.mulPose(Axis.XP.rotationDegrees(180));
			pose.scale(0.5625f, 0.5625f, 0.5625f);
			items.renderItem(v, block, ItemDisplayContext.NONE, false, pose, buffers, light);
			pose.popPose();
			return;
		}
		ItemStack tool = v.getMainHandItem();
		ModelPart arm = getParentModel().getAnyDescendantWithName(RIGHT).orElse(null);
		if (tool.isEmpty() || arm == null) {
			return;
		}
		pose.pushPose();
		arm.translateAndRotate(pose);
		pose.mulPose(Axis.XP.rotationDegrees(-90));
		pose.mulPose(Axis.YP.rotationDegrees(180));
		pose.translate(0, 0.125f, -0.625f);
		items.renderItem(v, tool, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light);
		pose.popPose();
	}
}
