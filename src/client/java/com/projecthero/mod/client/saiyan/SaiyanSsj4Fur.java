package com.projecthero.mod.client.saiyan;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.saiyan.SaiyanForm;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.5 SSJ4 fur: in Super Saiyan 4 the player's torso and both arms (base and outer layer) are drawn from the red-fur skin
 * instead of his own; his head, hair and legs stay his. {@code SaiyanSsj4FurModelMixin} hides those parts of the model (setupAnim
 * TAIL, after every other hider, recording which of them were still showing), this layer draws them again from the fur texture,
 * and {@code SaiyanSsj4FurHandMixin} does the same for the first-person arm. The chestplate isn't drawn meanwhile
 * ({@code SaiyanSsj4ChestplateMixin}, and the costume-skin chest pieces in {@code QuirkCostume}); armour still protects.
 *
 * <p>Texture: the torso and arm texels only of "Super Saiyan 4 Goku (GT Baby/Tuffle Saga)" by its PlanetMinecraft author,
 * https://www.planetminecraft.com/skin/super-saiyan-4-goku-gt-baby-tuffle-saga/ -- drawn on the wide (4 px) arm model;
 * {@code ssj4_fur_slim.png} is the same with the third column of every 4-wide arm face dropped (the sides keep their depth).
 * Built by a one-off script from the downloaded skin.
 */
public class SaiyanSsj4Fur extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public static final ResourceLocation WIDE = ProjectHeroMod.id("textures/entity/saiyan/ssj4_fur.png");
	public static final ResourceLocation SLIM = ProjectHeroMod.id("textures/entity/saiyan/ssj4_fur_slim.png");

	/** Set by the model mixin for the player whose model was just posed (render thread only): which parts were showing. */
	private static Player posed;
	private static boolean body, leftArm, rightArm;

	public SaiyanSsj4Fur(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	/** In Super Saiyan 4 and drawn normally (not invisible, not a spectator). */
	public static boolean active(LivingEntity entity) {
		return entity instanceof AbstractClientPlayer p && !p.isInvisible() && !p.isSpectator() && SaiyanFx.form(p) == SaiyanForm.SSJ4;
	}

	/** The chest armour piece isn't drawn (visual only). */
	public static boolean hidesChest(LivingEntity entity) {
		return active(entity);
	}

	/** From the model mixin (setupAnim TAIL): note which of the torso / arms show, then hide them and his own outer layer on them. */
	public static void hide(Player player, PlayerModel<?> model) {
		if (!active(player)) {
			if (posed == player) {
				posed = null;
			}
			return;
		}
		posed = player;
		body = model.body.visible;
		leftArm = model.leftArm.visible;
		rightArm = model.rightArm.visible;
		model.body.visible = false;
		model.leftArm.visible = false;
		model.rightArm.visible = false;
		model.jacket.visible = false;
		model.leftSleeve.visible = false;
		model.rightSleeve.visible = false;
	}

	private static ResourceLocation texture(AbstractClientPlayer player) {
		return player.getSkin().model() == PlayerSkin.Model.SLIM ? SLIM : WIDE;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (posed != player || !active(player)) {
			return;
		}
		posed = null; // read once: no player held between frames
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(texture(player)));
		int overlay = LivingEntityRenderer.getOverlayCoords(player, 0f);
		if (body) {
			draw(model.body, pose, vc, light, overlay);
			draw(model.jacket, pose, vc, light, overlay);
		}
		if (leftArm) {
			draw(model.leftArm, pose, vc, light, overlay);
			draw(model.leftSleeve, pose, vc, light, overlay);
		}
		if (rightArm) {
			draw(model.rightArm, pose, vc, light, overlay);
			draw(model.rightSleeve, pose, vc, light, overlay);
		}
	}

	/** First person ({@code renderHand} TAIL, vanilla drew nothing for the hidden arm): the fur arm and sleeve. */
	public static void hand(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve,
			boolean right) {
		if (posed != player || !active(player) || !(right ? rightArm : leftArm)) {
			return;
		}
		posed = null;
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(texture(player)));
		arm.xRot = 0f;
		sleeve.xRot = 0f;
		draw(arm, pose, vc, light, OverlayTexture.NO_OVERLAY);
		draw(sleeve, pose, vc, light, OverlayTexture.NO_OVERLAY);
	}

	private static void draw(ModelPart part, PoseStack pose, VertexConsumer vc, int light, int overlay) {
		boolean was = part.visible;
		part.visible = true;
		part.render(pose, vc, light, overlay);
		part.visible = was;
	}
}
