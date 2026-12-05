package com.projecthero.mod.client.arthur;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.arthur.Arthur;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Arthur Pendragon's look on every player with the power (the state is synced): the Prototype Saber's knight armour drawn as
 * a second skin a hair over the wearer's, wide or slim to match their model, head and all (his blond hair and face). Painted by
 * {@code scratchpad/arthur/make_arthur_suit.js}: silver plate with blue enamel and gold edging over a deep blue tunic. The cape is
 * {@link ArthurCapeLayer}. The wearer's outer layer is hidden while it shows ({@link #hidesSkinOverlay}).
 */
public class ArthurSuitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public static final ResourceLocation SUIT = ProjectHeroMod.id("textures/entity/arthur/suit.png");
	public static final ResourceLocation SUIT_SLIM = ProjectHeroMod.id("textures/entity/arthur/suit_slim.png");

	private static PlayerModel<AbstractClientPlayer> wide;
	private static PlayerModel<AbstractClientPlayer> slim;

	public ArthurSuitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	static PlayerModel<AbstractClientPlayer> suitModel(boolean slimArms) {
		if (wide == null) {
			wide = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.06f), false), 64, 64).bakeRoot(), false);
			slim = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.06f), true), 64, 64).bakeRoot(), true);
		}
		return slimArms ? slim : wide;
	}

	/** The suit is being drawn on {@code player}. Client-safe. */
	public static boolean suitShows(Player player) {
		return Arthur.hasPower(player) && !player.isInvisible();
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (!suitShows(player)) {
			return;
		}
		boolean slimArms = player.getSkin().model() == PlayerSkin.Model.SLIM;
		renderOn(pose, buffers, light, getParentModel(), slimArms);
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	public static void renderOn(PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> parent, boolean slimArms) {
		PlayerModel<AbstractClientPlayer> m = suitModel(slimArms);
		((HumanoidModel) parent).copyPropertiesTo(m);
		m.hat.copyFrom(m.head);
		m.jacket.copyFrom(m.body);
		m.leftSleeve.copyFrom(m.leftArm);
		m.rightSleeve.copyFrom(m.rightArm);
		m.leftPants.copyFrom(m.leftLeg);
		m.rightPants.copyFrom(m.rightLeg);
		m.setAllVisible(true);
		m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(slimArms ? SUIT_SLIM : SUIT)), light, OverlayTexture.NO_OVERLAY,
				0xFFFFFFFF);
	}

	/** First person: the gauntleted arm (base + sleeve) over the vanilla one. */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, Player player, ModelPart arm, boolean right) {
		boolean slimArms = player instanceof AbstractClientPlayer acp && acp.getSkin().model() == PlayerSkin.Model.SLIM;
		PlayerModel<AbstractClientPlayer> m = suitModel(slimArms);
		ModelPart a = right ? m.rightArm : m.leftArm;
		ModelPart sleeve = right ? m.rightSleeve : m.leftSleeve;
		a.copyFrom(arm);
		sleeve.copyFrom(arm);
		a.visible = true;
		sleeve.visible = true;
		ResourceLocation tex = slimArms ? SUIT_SLIM : SUIT;
		a.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		sleeve.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
	}

	/** From {@code PlayerModelMixin}: while the suit shows, the wearer's own outer layer is hidden (it would poke through). */
	public static boolean hidesSkinOverlay(Player player) {
		return suitShows(player);
	}
}
