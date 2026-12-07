package com.projecthero.mod.client.spin.quest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.spin.GyroCapeLayer;
import com.projecthero.mod.spin.quest.entity.GyroEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * v0.18.2: Gyro Zeppeli in the Steel Ball Run: the player model in his own skin ({@code scratchpad/spin/gen_quest_art.js}: the costume art
 * with a face and long hair) plus the suit's hat brim and split cape, which streams out behind him at a gallop.
 */
public class GyroRenderer extends HumanoidMobRenderer<GyroEntity, PlayerModel<GyroEntity>> {
	private static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/spin/gyro_npc.png");

	public GyroRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		addLayer(new RenderLayer<>(this) {
			@Override
			public void render(PoseStack pose, MultiBufferSource buffers, int light, GyroEntity gyro, float limbSwing, float limbSwingAmount, float partial,
					float age, float headYaw, float headPitch) {
				Entity horse = gyro.getVehicle();
				double speed = horse == null ? 0 : Math.hypot(horse.getX() - horse.xo, horse.getZ() - horse.zo);
				float move = (float) Mth.clamp(speed * 2.2, 0, 1);
				GyroCapeLayer.renderNpc(pose, buffers, light, getParentModel(), 14f + 46f * move + Mth.sin(age * 0.5f) * 5f * move, age);
			}
		});
	}

	@Override
	protected void scale(GyroEntity gyro, PoseStack pose, float partial) {
		pose.scale(0.9375f, 0.9375f, 0.9375f); // a player's size
	}

	@Override
	public ResourceLocation getTextureLocation(GyroEntity entity) {
		return SKIN;
	}
}
