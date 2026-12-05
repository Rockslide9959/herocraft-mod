package com.projecthero.mod.client.adamwarlock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.adamwarlock.AdamWarlockConfig;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Adam Warlock's look on every player with the power (the state is synced, so every viewer sees it): the user's PlanetMinecraft
 * skin (planetminecraft.com/skin/adam-warlock-marvel-comics-6291996, made into textures by {@code scratchpad/adam_warlock/make_adam_warlock_pmc.js})
 * drawn as a second skin a hair over the wearer's, wide or slim to match their model: the black suit with red shoulders, gloves and
 * boots. Its painted cape is the cloth {@link AdamWarlockCapeLayer} instead. The head is the wearer's own, hair included, tinted gold
 * ({@link AdamWarlockGoldTintLayer}), with the Soul Gem on his brow glowing ({@code suit_glow.png}); it burns brighter while a Soul Gem move runs. As the Soul Strain
 * nears the Magus (85+) the whole suit darkens toward violet. The wearer's outer layer is hidden while it shows
 * ({@link #hidesSkinOverlay}); the cape is {@link AdamWarlockCapeLayer}, the cocoon {@link AdamWarlockCocoonLayer}.
 */
public class AdamWarlockSuitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public static final ResourceLocation SUIT = tex("suit");
	public static final ResourceLocation SUIT_SLIM = tex("suit_slim");
	public static final ResourceLocation GLOW = tex("suit_glow");
	public static final ResourceLocation GLOW_SLIM = tex("suit_glow_slim");

	private static PlayerModel<AbstractClientPlayer> wide;
	private static PlayerModel<AbstractClientPlayer> slim;

	public AdamWarlockSuitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	private static ResourceLocation tex(String name) {
		return ProjectHeroMod.id("textures/entity/adam_warlock/" + name + ".png");
	}

	static PlayerModel<AbstractClientPlayer> suitModel(boolean slimArms) {
		if (wide == null) {
			wide = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.06f), false), 64, 64).bakeRoot(), false);
			slim = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.06f), true), 64, 64).bakeRoot(), true);
		}
		return slimArms ? slim : wide;
	}

	/** The suit is being drawn on {@code player}. */
	public static boolean suitShows(Player player) {
		return AdamWarlock.hasPower(player) && !player.isInvisible();
	}

	/** The suit's tint: white, darkening toward violet as the strain climbs past 50 (the Magus at 85). */
	static int tint(Player player) {
		float strain = AdamWarlock.strain(player);
		float t = Mth.clamp((strain - AdamWarlockConfig.STRAINED_AT) / (AdamWarlockConfig.STRAIN_MAX - AdamWarlockConfig.STRAINED_AT), 0f, 1f);
		int r = Math.round(255 - 110 * t), g = Math.round(255 - 150 * t), b = Math.round(255 - 40 * t);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (!suitShows(player)) {
			return;
		}
		boolean slimArms = player.getSkin().model() == PlayerSkin.Model.SLIM;
		boolean gemHot = AdamWarlock.beaming(player) || AdamWarlock.judging(player);
		renderOn(pose, buffers, light, getParentModel(), slimArms, tint(player), gemHot, ageInTicks + partialTick);
	}

	/** Draws the suit posed like {@code parent}, then the glowing gem and eyes. */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	public static void renderOn(PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> parent, boolean slimArms, int colour,
			boolean gemHot, float time) {
		PlayerModel<AbstractClientPlayer> m = suitModel(slimArms);
		((HumanoidModel) parent).copyPropertiesTo(m);
		copyLayers(m);
		m.setAllVisible(true);
		m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(slimArms ? SUIT_SLIM : SUIT)), light, OverlayTexture.NO_OVERLAY, colour);
		float pulse = gemHot ? 1f : 0.7f + 0.3f * Mth.sin(time * 0.12f);
		int glow = (Math.round(255 * pulse) << 24) | 0xFFFFFF;
		m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(slimArms ? GLOW_SLIM : GLOW)), LightTexture.FULL_BRIGHT,
				OverlayTexture.NO_OVERLAY, glow);
	}

	private static void copyLayers(PlayerModel<AbstractClientPlayer> m) {
		m.hat.copyFrom(m.head);
		m.jacket.copyFrom(m.body);
		m.leftSleeve.copyFrom(m.leftArm);
		m.rightSleeve.copyFrom(m.rightArm);
		m.leftPants.copyFrom(m.leftLeg);
		m.rightPants.copyFrom(m.rightLeg);
	}

	/** First person: the suited arm over the vanilla one. */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, Player player, ModelPart arm, boolean right) {
		boolean slimArms = player instanceof AbstractClientPlayer acp && acp.getSkin().model() == PlayerSkin.Model.SLIM;
		PlayerModel<AbstractClientPlayer> m = suitModel(slimArms);
		ModelPart a = right ? m.rightArm : m.leftArm;
		a.copyFrom(arm);
		a.visible = true;
		a.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(slimArms ? SUIT_SLIM : SUIT)), light, OverlayTexture.NO_OVERLAY, tint(player));
	}

	/** From {@code PlayerModelMixin}: while the suit shows, the wearer's jacket, sleeves and trousers are hidden (his hair is kept: {@link #showsWearerHat}). */
	public static boolean hidesSkinOverlay(Player player) {
		return suitShows(player);
	}

	/** The suit has no head of its own (only the Soul Gem), so the wearer's hat layer -- his hair -- stays. */
	public static boolean showsWearerHat(Player player) {
		return suitShows(player);
	}
}
