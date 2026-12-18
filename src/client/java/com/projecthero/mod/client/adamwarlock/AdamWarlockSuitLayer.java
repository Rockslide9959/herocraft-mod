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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

import com.projecthero.mod.adamwarlock.item.AdamWarlockSuitItem;

/**
 * v0.18.2 Adam Warlock's look on every player with the power (the state is synced, so every viewer sees it): the user's PlanetMinecraft
 * skin (planetminecraft.com/skin/adam-warlock-marvel-comics-6291996, made into textures by {@code scratchpad/adam_warlock/make_adam_warlock_pmc.js})
 * drawn as a second skin a hair over the wearer's, wide or slim to match their model: the black suit with red shoulders, gloves and
 * boots. Its painted cape is the cloth {@link AdamWarlockCapeLayer} instead. The head is the wearer's own, hair included, tinted gold
 * ({@link AdamWarlockGoldTintLayer}), with the Soul Gem on his brow glowing ({@code suit_glow.png}); it burns brighter while a Soul Gem move runs. As the Soul Strain
 * nears the Magus (85+) the whole suit darkens toward violet. The wearer's outer layer is hidden while it shows
 * ({@link #hidesSkinOverlay}); the cape is {@link AdamWarlockCapeLayer}, the cocoon {@link AdamWarlockCocoonLayer}.
 *
 * <p>v0.18.7 (user: "The armour should be craftable"): the suit comes from the four {@code AdamWarlockSuitItem} pieces, each drawing its
 * own part -- the Circlet the gold head and the Soul Gem, the Tunic the body, arms and cape, the Leggings the legs down to the boot line
 * ({@code suit_legs.png}), the Boots the red boots ({@code suit_boots.png}). Without them Adam Warlock shows his <b>own skin</b>, with
 * the gold head tint and the Soul Gem (they are the power's). Anyone else can wear the pieces as a look.
 */
public class AdamWarlockSuitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public static final ResourceLocation SUIT = tex("suit");
	public static final ResourceLocation SUIT_SLIM = tex("suit_slim");
	public static final ResourceLocation GLOW = tex("suit_glow");
	public static final ResourceLocation GLOW_SLIM = tex("suit_glow_slim");
	public static final ResourceLocation LEGS = tex("suit_legs");
	public static final ResourceLocation LEGS_SLIM = tex("suit_legs_slim");
	public static final ResourceLocation BOOTS = tex("suit_boots");
	public static final ResourceLocation BOOTS_SLIM = tex("suit_boots_slim");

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

	/** v0.18.7: the gold head and the Soul Gem show on {@code player}: Adam Warlock himself, or anyone in the Circlet. */
	public static boolean suitShows(Player player) {
		return !player.isInvisible() && (AdamWarlock.hasPower(player) || AdamWarlockSuitItem.wornIn(player, EquipmentSlot.HEAD));
	}

	/** v0.18.7: the Tunic is on (the body, arms and cape). */
	public static boolean tunicShows(Player player) {
		return !player.isInvisible() && AdamWarlockSuitItem.wornIn(player, EquipmentSlot.CHEST);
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
		if (player.isInvisible()) {
			return;
		}
		boolean head = suitShows(player), chest = tunicShows(player), legs = AdamWarlockSuitItem.wornIn(player, EquipmentSlot.LEGS),
				feet = AdamWarlockSuitItem.wornIn(player, EquipmentSlot.FEET);
		if (!head && !chest && !legs && !feet) {
			return;
		}
		boolean slimArms = player.getSkin().model() == PlayerSkin.Model.SLIM;
		boolean gemHot = AdamWarlock.beaming(player) || AdamWarlock.judging(player);
		renderOn(pose, buffers, light, getParentModel(), slimArms, tint(player), gemHot, ageInTicks + partialTick, head, chest, legs, feet);
	}

	/** Draws the whole suit posed like {@code parent}, then the glowing gem (the Guidebook / I menu previews). */
	public static void renderOn(PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> parent, boolean slimArms, int colour,
			boolean gemHot, float time) {
		renderOn(pose, buffers, light, parent, slimArms, colour, gemHot, time, true, true, true, true);
	}

	/** v0.18.7: the parts that show -- the gem ({@code head}), the body and arms, the legs, the boots. */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	public static void renderOn(PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> parent, boolean slimArms, int colour,
			boolean gemHot, float time, boolean head, boolean chest, boolean legs, boolean feet) {
		PlayerModel<AbstractClientPlayer> m = suitModel(slimArms);
		((HumanoidModel) parent).copyPropertiesTo(m);
		copyLayers(m);
		if (head || chest) {
			m.setAllVisible(false);
			m.head.visible = m.hat.visible = head;
			m.body.visible = m.jacket.visible = chest;
			m.leftArm.visible = m.rightArm.visible = m.leftSleeve.visible = m.rightSleeve.visible = chest;
			m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(slimArms ? SUIT_SLIM : SUIT)), light, OverlayTexture.NO_OVERLAY, colour);
		}
		for (int i = 0; i < 2; i++) {
			if (i == 0 ? !legs : !feet) {
				continue;
			}
			m.setAllVisible(false);
			m.leftLeg.visible = m.rightLeg.visible = m.leftPants.visible = m.rightPants.visible = true;
			ResourceLocation tex = i == 0 ? (slimArms ? LEGS_SLIM : LEGS) : (slimArms ? BOOTS_SLIM : BOOTS);
			m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), light, OverlayTexture.NO_OVERLAY, colour);
		}
		if (head) {
			float pulse = gemHot ? 1f : 0.7f + 0.3f * Mth.sin(time * 0.12f);
			int glow = (Math.round(255 * pulse) << 24) | 0xFFFFFF;
			m.setAllVisible(false);
			m.head.visible = m.hat.visible = true;
			m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(slimArms ? GLOW_SLIM : GLOW)), LightTexture.FULL_BRIGHT,
					OverlayTexture.NO_OVERLAY, glow);
		}
		m.setAllVisible(true);
	}

	private static void copyLayers(PlayerModel<AbstractClientPlayer> m) {
		m.hat.copyFrom(m.head);
		m.jacket.copyFrom(m.body);
		m.leftSleeve.copyFrom(m.leftArm);
		m.rightSleeve.copyFrom(m.rightArm);
		m.leftPants.copyFrom(m.leftLeg);
		m.rightPants.copyFrom(m.rightLeg);
	}

	/** First person: the suited arm over the vanilla one (v0.18.7: the Tunic's). */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, Player player, ModelPart arm, boolean right) {
		boolean slimArms = player instanceof AbstractClientPlayer acp && acp.getSkin().model() == PlayerSkin.Model.SLIM;
		PlayerModel<AbstractClientPlayer> m = suitModel(slimArms);
		ModelPart a = right ? m.rightArm : m.leftArm;
		a.copyFrom(arm);
		a.visible = true;
		a.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(slimArms ? SUIT_SLIM : SUIT)), light, OverlayTexture.NO_OVERLAY, tint(player));
	}

	/** From {@code PlayerModelMixin}: while a body piece shows, the wearer's jacket, sleeves and trousers are hidden (his hair is kept: {@link #showsWearerHat}). */
	public static boolean hidesSkinOverlay(Player player) {
		return !player.isInvisible() && AdamWarlockSuitItem.bodyWorn(player);
	}

	/** The suit has no head of its own (only the Soul Gem), so the wearer's hat layer -- his hair -- stays. */
	public static boolean showsWearerHat(Player player) {
		return hidesSkinOverlay(player);
	}
}
