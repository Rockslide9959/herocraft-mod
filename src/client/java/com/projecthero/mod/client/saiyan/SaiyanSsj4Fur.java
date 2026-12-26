package com.projecthero.mod.client.saiyan;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.saiyan.SaiyanForm;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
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
 * v0.18.5 SSJ4 fur: in Super Saiyan 4 red fur grows over the player's torso and both arms, with Goku's blue waist sash and
 * wristbands. Only those are drawn: they are an
 * overlay on top of his own skin (his chest, arms and outer layer all still show wherever there is no fur). The fur model is the
 * player model puffed out a little ({@link #FUR}) so it sits just over his own outer layer; its outer layer sits over that.
 * {@code SaiyanSsj4FurModelMixin} notes which parts are showing (setupAnim TAIL, after every other hider), this layer draws the
 * fur on those, and {@code SaiyanSsj4FurHandMixin} draws it over the first-person arm. The chestplate isn't drawn meanwhile
 * ({@code SaiyanSsj4ChestplateMixin}, and the costume-skin chest pieces in {@code QuirkCostume}); armour still protects.
 *
 * <p>Texture: the red-fur, sash/belt and wristband texels only of "Super Saiyan 4 Goku (GT Baby/Tuffle Saga)" by its PlanetMinecraft author,
 * https://www.planetminecraft.com/skin/super-saiyan-4-goku-gt-baby-tuffle-saga/ -- Goku's bare chest, abs, skin tones and
 * outlines cleared by {@code scratchpad/ssj4_fur_mask_v0185.js} from the unmasked torso/arm
 * bake in {@code scratchpad/ssj4_fur_src/}. Drawn on the wide (4 px) arm model; {@code ssj4_fur_slim.png} is the same with the
 * third column of every 4-wide arm face dropped (the sides keep their depth).
 *
 * <p>v0.18.5 (user: "make the ss4 red fur and wastband and armband toggleable in the N menu"): the overlay is split into the red fur,
 * the waist sash (and yellow belt line) and the wristbands ({@code scratchpad/ssj4_fur_split_v0185.js}); each is drawn only while
 * its N-menu switch is on ({@link SaiyanLookScreen#ssj4Fur} and the rest, synced for every player). With the fur off the chestplate
 * shows again.
 */
public class SaiyanSsj4Fur extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public static final ResourceLocation WIDE = ProjectHeroMod.id("textures/entity/saiyan/ssj4_fur.png");
	public static final ResourceLocation SLIM = ProjectHeroMod.id("textures/entity/saiyan/ssj4_fur_slim.png");
	/** v0.18.5: the three parts, wide and slim. */
	private static final ResourceLocation FUR_W = ProjectHeroMod.id("textures/entity/saiyan/ssj4_fur_red.png"),
			FUR_S = ProjectHeroMod.id("textures/entity/saiyan/ssj4_fur_red_slim.png"),
			SASH_W = ProjectHeroMod.id("textures/entity/saiyan/ssj4_sash.png"), SASH_S = ProjectHeroMod.id("textures/entity/saiyan/ssj4_sash_slim.png"),
			BANDS_W = ProjectHeroMod.id("textures/entity/saiyan/ssj4_bands.png"),
			BANDS_S = ProjectHeroMod.id("textures/entity/saiyan/ssj4_bands_slim.png");
	/** How far the fur stands off the skin, in pixels: just over the vanilla outer layer (0.25). */
	private static final float FUR = 0.32f;

	/** Set by the model mixin for the player whose model was just posed (render thread only): which parts were showing. */
	private static Player posed;
	private static boolean body, leftArm, rightArm;
	private static PlayerModel<AbstractClientPlayer> wideFur, slimFur;

	public SaiyanSsj4Fur(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	/** In Super Saiyan 4 and drawn normally (not invisible, not a spectator; v0.18.11: not under a Space Suit's chestpiece). */
	public static boolean active(LivingEntity entity) {
		return entity instanceof AbstractClientPlayer p && !p.isInvisible() && !p.isSpectator() && SaiyanFx.form(p) == SaiyanForm.SSJ4
				&& !com.projecthero.mod.client.space.suit.SpaceSuitRenderer.chestShows(p);
	}

	/** The chest armour piece isn't drawn (visual only) -- only while the fur itself is on (v0.18.5). */
	public static boolean hidesChest(LivingEntity entity) {
		return active(entity) && SaiyanLookScreen.ssj4Fur((Player) entity);
	}

	/** From the model mixin (setupAnim TAIL): note which of the torso / arms show. Nothing of his own is hidden. */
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
	}

	private static boolean slim(AbstractClientPlayer player) {
		return player.getSkin().model() == PlayerSkin.Model.SLIM;
	}

	private static ResourceLocation texture(AbstractClientPlayer player, ResourceLocation wide, ResourceLocation slim) {
		return slim(player) ? slim : wide;
	}

	/** The puffed-out fur model for this arm width, built once. */
	private static PlayerModel<AbstractClientPlayer> fur(AbstractClientPlayer player) {
		boolean slim = slim(player);
		PlayerModel<AbstractClientPlayer> m = slim ? slimFur : wideFur;
		if (m == null) {
			m = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(FUR), slim), 64, 64).bakeRoot(), slim);
			if (slim) {
				slimFur = m;
			} else {
				wideFur = m;
			}
		}
		return m;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (posed != player || !active(player)) {
			return;
		}
		posed = null; // read once: no player held between frames
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		PlayerModel<AbstractClientPlayer> fur = fur(player);
		int overlay = LivingEntityRenderer.getOverlayCoords(player, 0f);
		boolean red = SaiyanLookScreen.ssj4Fur(player), sash = SaiyanLookScreen.ssj4Sash(player), bands = SaiyanLookScreen.ssj4Bands(player);
		if (red) {
			drawAll(fur, model, pose, buffers.getBuffer(RenderType.entityTranslucent(texture(player, FUR_W, FUR_S))), light, overlay, true, true);
		}
		if (sash && body) {
			drawAll(fur, model, pose, buffers.getBuffer(RenderType.entityTranslucent(texture(player, SASH_W, SASH_S))), light, overlay, true, false);
		}
		if (bands) {
			drawAll(fur, model, pose, buffers.getBuffer(RenderType.entityTranslucent(texture(player, BANDS_W, BANDS_S))), light, overlay, false, true);
		}
	}

	/** The torso and/or arms (as they show) of the fur model, in one texture. */
	private static void drawAll(PlayerModel<AbstractClientPlayer> fur, PlayerModel<AbstractClientPlayer> model, PoseStack pose, VertexConsumer vc,
			int light, int overlay, boolean torso, boolean arms) {
		if (torso && body) {
			draw(fur.body, model.body, pose, vc, light, overlay);
			draw(fur.jacket, model.body, pose, vc, light, overlay);
		}
		if (arms && leftArm) {
			draw(fur.leftArm, model.leftArm, pose, vc, light, overlay);
			draw(fur.leftSleeve, model.leftArm, pose, vc, light, overlay);
		}
		if (arms && rightArm) {
			draw(fur.rightArm, model.rightArm, pose, vc, light, overlay);
			draw(fur.rightSleeve, model.rightArm, pose, vc, light, overlay);
		}
	}

	/** First person ({@code renderHand} TAIL, vanilla has drawn his own arm): the fur over it. */
	public static void hand(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve,
			boolean right) {
		if (posed != player || !active(player) || !(right ? rightArm : leftArm)) {
			return;
		}
		posed = null;
		PlayerModel<AbstractClientPlayer> fur = fur(player);
		// v0.18.5: the same parts as in third person (the sash never reaches the arm)
		for (int part = 0; part < 2; part++) {
			if (part == 0 ? !SaiyanLookScreen.ssj4Fur(player) : !SaiyanLookScreen.ssj4Bands(player)) {
				continue;
			}
			VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(part == 0 ? texture(player, FUR_W, FUR_S) : texture(player, BANDS_W, BANDS_S)));
			draw(right ? fur.rightArm : fur.leftArm, arm, pose, vc, light, OverlayTexture.NO_OVERLAY);
			draw(right ? fur.rightSleeve : fur.leftSleeve, arm, pose, vc, light, OverlayTexture.NO_OVERLAY);
		}
	}

	/** One fur part, posed like the player's own part. */
	private static void draw(ModelPart part, ModelPart like, PoseStack pose, VertexConsumer vc, int light, int overlay) {
		part.copyFrom(like);
		part.visible = true;
		part.render(pose, vc, light, overlay);
	}
}
