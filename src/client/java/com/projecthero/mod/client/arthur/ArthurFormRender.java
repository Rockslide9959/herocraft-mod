package com.projecthero.mod.client.arthur;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.client.render.OverlayStrips;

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
 * v0.18.5 Arthur Pendragon's form (H): the player is drawn in Arthur's skin, on the regular player model.
 *
 * <p>The skin is "[Kari] F/GO - Arthur Pendragon" from PlanetMinecraft (borrowed, ships publicly; the user picked it):
 * https://www.planetminecraft.com/skin/kari-f-go-arthur-pendragon/ (file 12789176, an Alex / slim-arm 64x64 skin). It ships as
 * {@link #SKIN_SLIM} as downloaded and as {@link #SKIN}, remapped to 4-pixel arms for wide players
 * ({@code scratchpad/arthur/make_arthur_form.js}). The long navy waist cloth is {@link ArthurWaistClothLayer}.
 *
 * <ul>
 *   <li><b>Settled in the form</b>: {@code getTextureLocation} returns his skin ({@code ArthurFirstPersonArmMixin}), so vanilla draws
 *   both layers of it; the first-person arm is drawn over the vanilla one in it ({@link #renderArm}).</li>
 *   <li><b>The transform</b> ({@code Arthur#formChange}, 1.5 s): the knight's armour forms texel by texel from the soles up with a
 *   glowing gold line ({@link #render}) while the player's own second layer goes texel by texel under it ({@link OverlayStrips});
 *   changing back, it dissolves from the head down. The server adds the wind, the motes and the clanks.</li>
 *   <li>Worn armour is hidden in the form and through the change (HumanoidArmorLayerMixin).</li>
 * </ul>
 * Replaces the v0.18.2 painted suit + cape ({@code ArthurSuitLayer}, {@code ArthurCapeLayer}).
 */
public class ArthurFormRender extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/arthur/form.png");
	public static final ResourceLocation SKIN_SLIM = ProjectHeroMod.id("textures/entity/arthur/form_slim.png");
	/** The gold of the forming line. */
	private static final int LINE = 0xFFFFE6A0;
	/** How many model pixels of the line glow. */
	private static final float LINE_WIDTH = 1.6f;

	private static PlayerModel<AbstractClientPlayer> armWide;
	private static PlayerModel<AbstractClientPlayer> armSlim;

	public ArthurFormRender(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	public static boolean slim(Player player) {
		return player instanceof AbstractClientPlayer p && p.getSkin().model() == PlayerSkin.Model.SLIM;
	}

	public static ResourceLocation skin(Player player) {
		return slim(player) ? SKIN_SLIM : SKIN;
	}

	/**
	 * v0.18.7: the I page's "Arthur Skin: Hidden" -- the player keeps their own skin, arm and worn armour in the form; the knight's skin,
	 * the transform, the seal glow and the waist cloth are not drawn. Excalibur, the beams and the HUD don't read this.
	 */
	public static boolean hidden(Player player) {
		return Arthur.skinHidden(player);
	}

	/** He is drawn in Arthur's skin outright: in the form, the change finished. Client-safe. */
	public static boolean skinShows(Player player) {
		return Arthur.inForm(player) && Arthur.formChange(player, 0f) >= 1f && !hidden(player);
	}

	/** A change into or out of the form is playing (and drawn: not with the skin hidden). */
	public static boolean changing(Player player) {
		return Arthur.hasPower(player) && Arthur.formChange(player, 0f) < 1f && !hidden(player);
	}

	/** From {@code PlayerModelMixin}: the wearer's own second layer is drawn texel by texel here while a change plays. */
	public static boolean hidesSkinOverlay(Player player) {
		return changing(player) && !player.isInvisible();
	}

	/** From {@code HumanoidArmorLayerMixin}: worn armour would cover the knight's. */
	public static boolean hidesArmour(Player player) {
		return (Arthur.inForm(player) && !hidden(player)) || changing(player);
	}

	/**
	 * Where the armour line is, in model pixels from the top of the head (0) to the soles (32): texels at or below it are Arthur's.
	 * Forming it climbs from 32 to 0; dissolving it falls from 0 to 32.
	 */
	static float line(Player player, float partial) {
		float t = Arthur.formChange(player, partial);
		t = t * t * (3f - 2f * t); // eased
		return Arthur.inForm(player) ? 32f * (1f - t) : 32f * t;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (player.isInvisible()) {
			return;
		}
		if (!changing(player)) {
			sealGlow(pose, buffers, player, ageInTicks);
			return;
		}
		float line = line(player, partialTick);
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		boolean slim = slim(player);
		// the wearer's own second layer above the line
		OverlayStrips.render(pose, buffers, light, player, model, (u, v) -> OverlayStrips.height(u, v) < line - 0.01f);
		// Arthur's skin at and below it (a hair over the wearer's own base layer)
		ResourceLocation tex = skin(player);
		OverlayStrips.Tint arthur = (u, v) -> {
			float h = OverlayStrips.height(u, v);
			return h >= line ? 0xFFFFFFFF : 0;
		};
		OverlayStrips.renderTexture(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, model, slim, arthur, OverlayStrips.ALL,
				true, true, 0.03f);
		// the glowing gold line
		int a = Math.round(255 * (0.75f + 0.25f * Mth.sin(ageInTicks * 0.9f)));
		OverlayStrips.Tint glow = (u, v) -> {
			float h = OverlayStrips.height(u, v);
			if (h < line || h > line + LINE_WIDTH) {
				return 0;
			}
			float k = 1f - (h - line) / LINE_WIDTH;
			return (Math.round(a * k) << 24) | (LINE & 0xFFFFFF);
		};
		OverlayStrips.renderTexture(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(tex)), LightTexture.FULL_BRIGHT, model, slim, glow,
				OverlayStrips.ALL, true, true, 0.06f);
	}

	/**
	 * v0.18.5 seal milestones: from 7 open seals the armour (everything below the neck) glows faintly; with all 13 (Full Release) it
	 * glows gold. A full-bright translucent pass of his skin, tinted, pulsing.
	 */
	private void sealGlow(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, float ageInTicks) {
		if (!skinShows(player)) {
			return;
		}
		int seals = Arthur.seals(player);
		if (seals < com.projecthero.mod.arthur.ArthurConfig.EXCALIBUR_SEALS) {
			return;
		}
		boolean full = seals >= com.projecthero.mod.arthur.ArthurConfig.SEALS;
		float pulse = Mth.sin(ageInTicks * (full ? 0.25f : 0.15f));
		int alpha = full ? Math.round(110 + 40 * pulse) : Math.round(38 + 18 * pulse);
		int rgb = full ? 0xFFC83C : 0xFFF2CC;
		OverlayStrips.Tint glow = (u, v) -> OverlayStrips.height(u, v) >= 8.2f ? (alpha << 24) | rgb : 0;
		OverlayStrips.renderTexture(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(skin(player))), LightTexture.FULL_BRIGHT,
				getParentModel(), slim(player), glow, OverlayStrips.ALL, true, true, 0.05f);
	}

	// ---------------------------------------------------------------- first person

	private static PlayerModel<AbstractClientPlayer> armModel(boolean slimArms) {
		if (armWide == null) {
			armWide = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.04f), false), 64, 64).bakeRoot(), false);
			armSlim = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.04f), true), 64, 64).bakeRoot(), true);
		}
		return slimArms ? armSlim : armWide;
	}

	/** First person (vanilla's {@code renderHand} reads the real skin): the gauntleted arm and its sleeve over the vanilla one. */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, Player player, ModelPart arm, boolean right) {
		boolean slimArms = slim(player);
		PlayerModel<AbstractClientPlayer> m = armModel(slimArms);
		ModelPart a = right ? m.rightArm : m.leftArm;
		ModelPart sleeve = right ? m.rightSleeve : m.leftSleeve;
		a.copyFrom(arm);
		sleeve.copyFrom(arm);
		a.visible = true;
		sleeve.visible = true;
		ResourceLocation tex = skin(player);
		a.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		sleeve.render(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
	}
}
