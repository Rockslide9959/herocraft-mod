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
 * v0.18.5 Arthur Pendragon's form (H). v0.18.7 (user: "remove the normal skin parts of the model so that the player can just toggle the
 * Arthur armour by pressing N"): the form is drawn as a <b>uniform</b> -- the knight's armour only -- over the player's OWN skin; N
 * switches it on and off ({@code Arthur#uniformOn}).
 *
 * <p>The uniform comes from "[Kari] F/GO - Arthur Pendragon" from PlanetMinecraft (borrowed, ships publicly; the user picked it):
 * https://www.planetminecraft.com/skin/kari-f-go-arthur-pendragon/ (file 12789176, an Alex / slim-arm 64x64 skin), with the head
 * (face and hair, both layers) cleared so the player's own head shows: {@link #UNIFORM_SLIM} as downloaded and {@link #UNIFORM}
 * remapped to 4-pixel arms for wide players ({@code scratchpad/arthur/make_arthur_form.js}). The long navy waist cloth is
 * {@link ArthurWaistClothLayer}.
 *
 * <ul>
 *   <li><b>Settled in the form, uniform on</b> ({@link #uniformShows}): both layers of the uniform on the body, arms and legs, a hair
 *   over the player's own base layer; the player's jacket, sleeves and trousers are hidden under it ({@code PlayerModelMixin}), their
 *   hat layer (hair) stays. The first-person arm is drawn over the vanilla one in it ({@link #renderArm}).</li>
 *   <li><b>The transform</b> ({@code Arthur#formChange}, 1.5 s): the armour forms texel by texel from the soles up with a glowing gold
 *   line ({@link #render}) while the player's own second layer goes texel by texel under it ({@link OverlayStrips}); changing back,
 *   it dissolves from the head down. The server adds the wind, the motes and the clanks. Not drawn with the uniform off.</li>
 *   <li>Worn armour: with the uniform on it can't be worn in the form at all ({@code TransformArmourLock}); still hidden here through a
 *   change so nothing flickers. With the uniform off it shows as usual.</li>
 * </ul>
 * Replaces the v0.18.2 painted suit + cape ({@code ArthurSuitLayer}, {@code ArthurCapeLayer}) and the v0.18.5 full-skin swap.
 */
public class ArthurFormRender extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public static final ResourceLocation UNIFORM = ProjectHeroMod.id("textures/entity/arthur/form.png");
	public static final ResourceLocation UNIFORM_SLIM = ProjectHeroMod.id("textures/entity/arthur/form_slim.png");
	/** The uniform has no head of its own. */
	private static final int PARTS = OverlayStrips.ALL & ~OverlayStrips.HEAD;
	/** How far (model pixels) the uniform's base layer sits over the player's own. */
	private static final float LIFT = 0.03f;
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

	public static ResourceLocation uniform(Player player) {
		return slim(player) ? UNIFORM_SLIM : UNIFORM;
	}

	/** v0.18.7: N switched the uniform off -- the form keeps the player's own look (no armour, waist cloth, transform or seal glow). */
	public static boolean uniformOff(Player player) {
		return !Arthur.uniformOn(player);
	}

	/** The uniform is drawn outright: in the form, the change finished, the uniform on. Client-safe. */
	public static boolean uniformShows(Player player) {
		return Arthur.uniformShows(player) && Arthur.formChange(player, 0f) >= 1f;
	}

	/** A change into or out of the form is playing (and drawn: not with the uniform off). */
	public static boolean changing(Player player) {
		return Arthur.hasPower(player) && Arthur.formChange(player, 0f) < 1f && !uniformOff(player);
	}

	/** From {@code PlayerModelMixin}: the wearer's jacket, sleeves and trousers are hidden under the uniform (drawn here while it forms). */
	public static boolean hidesSkinOverlay(Player player) {
		return (uniformShows(player) || changing(player)) && !player.isInvisible();
	}

	/** From {@code PlayerModelMixin}: the uniform has no head, so the wearer's hat layer (their hair) always stays. */
	public static boolean showsWearerHat(Player player) {
		return hidesSkinOverlay(player);
	}

	/** From {@code HumanoidArmorLayerMixin}: worn armour would cover the knight's (it can't be put on then anyway). */
	public static boolean hidesArmour(Player player) {
		return uniformShows(player) || changing(player);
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
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		boolean slim = slim(player);
		ResourceLocation tex = uniform(player);
		if (!changing(player)) {
			if (uniformShows(player)) {
				OverlayStrips.renderTexture(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, model, slim, (u, v) -> 0xFFFFFFFF,
						PARTS, true, true, LIFT);
				sealGlow(pose, buffers, player, ageInTicks);
			}
			return;
		}
		float line = line(player, partialTick);
		// the wearer's own second layer above the line (their hat layer is vanilla's: the uniform has no head)
		OverlayStrips.render(pose, buffers, light, player, model, (u, v) -> OverlayStrips.height(u, v) < line - 0.01f, false);
		// the uniform at and below it
		OverlayStrips.Tint arthur = (u, v) -> OverlayStrips.height(u, v) >= line ? 0xFFFFFFFF : 0;
		OverlayStrips.renderTexture(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, model, slim, arthur, PARTS, true, true, LIFT);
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
				PARTS, true, true, 0.06f);
	}

	/**
	 * v0.18.5 seal milestones: from 7 open seals the armour (everything below the neck) glows faintly; with all 13 (Full Release) it
	 * glows gold. A full-bright translucent pass of the uniform, tinted, pulsing.
	 */
	private void sealGlow(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, float ageInTicks) {
		int seals = Arthur.seals(player);
		if (seals < com.projecthero.mod.arthur.ArthurConfig.EXCALIBUR_SEALS) {
			return;
		}
		boolean full = seals >= com.projecthero.mod.arthur.ArthurConfig.SEALS;
		float pulse = Mth.sin(ageInTicks * (full ? 0.25f : 0.15f));
		int alpha = full ? Math.round(110 + 40 * pulse) : Math.round(38 + 18 * pulse);
		int rgb = full ? 0xFFC83C : 0xFFF2CC;
		OverlayStrips.Tint glow = (u, v) -> OverlayStrips.height(u, v) >= 8.2f ? (alpha << 24) | rgb : 0;
		OverlayStrips.renderTexture(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(uniform(player))), LightTexture.FULL_BRIGHT,
				getParentModel(), slim(player), glow, PARTS, true, true, 0.05f);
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
		ResourceLocation tex = uniform(player);
		a.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		sleeve.render(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
	}
}
