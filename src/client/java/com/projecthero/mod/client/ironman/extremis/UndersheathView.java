package com.projecthero.mod.client.ironman.extremis;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.extremis.Undersheath;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.11 the inner suit on his body ({@link Undersheath}), as the user approved it: one more of his own model, a hair larger, with one of
 * {@link SheathPictures}. Also draws the Mk XVI's flying pieces ({@link ExtremisSuitUp}). No glint of any kind (user).
 */
public final class UndersheathView extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final float LARGER = 0.025f;
	private static final ModelPart[] ROOT = new ModelPart[2];
	/** The colour tab: the local player is being drawn in this colour, bare of any armour. */
	private static @Nullable Integer preview;

	private UndersheathView(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer players) {
				helper.register(new UndersheathView(players));
			}
		});
		ExtremisSuitUp.initialize();
	}

	/** Run {@code draw} with the local player in the finished inner suit in {@code colour}. */
	public static void preview(int colour, Runnable draw) {
		preview = colour;
		try {
			draw.run();
		} finally {
			preview = null;
		}
	}

	public static boolean previewing() {
		return preview != null;
	}

	private static boolean previewed(AbstractClientPlayer p) {
		return preview != null && p == Minecraft.getInstance().player;
	}

	/** 0 = nothing to draw. */
	static float shown(AbstractClientPlayer p, float partial) {
		return previewed(p) ? 1f : p.isInvisible() || p.isSpectator() || !ExtremisSuitUp.active(p) && IronManArmor.wearingFullSuit(p, IronManArmor.wornSuitId(p)) ? 0f
				: Undersheath.progress(p, partial);
	}

	private static ModelPart root(boolean slim) {
		int i = slim ? 1 : 0;
		if (ROOT[i] == null) {
			ROOT[i] = LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(LARGER), slim), 64, 64).bakeRoot();
		}
		return ROOT[i];
	}

	private static boolean slim(AbstractClientPlayer p) {
		return p.getSkin().model() == PlayerSkin.Model.SLIM;
	}

	private static @Nullable RenderType picture(AbstractClientPlayer p, float k) {
		int frame = Math.round(k * (SheathPictures.FRAMES - 1));
		ResourceLocation id = frame <= 0 ? null : previewed(p) ? SheathPictures.preview(preview, slim(p)) : SheathPictures.get(Undersheath.colour(p), slim(p), frame);
		// (finished, it lies a little nearer than the skin, as armour does: far away the two would flicker)
		return id == null ? null : frame == SheathPictures.FRAMES - 1 ? RenderType.entityCutoutNoCullZOffset(id) : RenderType.entityTranslucent(id);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float amount, float partial, float age, float yaw, float pitch) {
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		RenderType type = picture(player, shown(player, partial));
		if (type != null) {
			ModelPart root = root(slim(player));
			var out = buffers.getBuffer(type);
			ModelPart[] limbs = { m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg };
			for (int i = 0; i < limbs.length; i++) {
				if (limbs[i].visible) {
					ModelPart mine = root.getChild(NAMES[i]);
					mine.copyFrom(limbs[i]);
					mine.render(pose, out, light, OverlayTexture.NO_OVERLAY);
				}
			}
		}
		if (!previewed(player)) {
			ExtremisSuitUp.drawPieces(pose, buffers, light, player, m, partial);
		}
	}

	private static final String[] NAMES = { "head", "body", "right_arm", "left_arm", "right_leg", "left_leg" };

	/** His own arm in first person, just drawn ({@code PlayerRendererHandMixin}). */
	public static void renderFirstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> m, boolean right,
			float partial) {
		float k = shown(player, partial);
		RenderType type = picture(player, k);
		if (type == null) {
			return;
		}
		ModelPart mine = root(slim(player)).getChild(NAMES[right ? 2 : 3]);
		mine.copyFrom(right ? m.rightArm : m.leftArm);
		if (k < 1f) { // the sleeve flat on the arm, under the gold
			PressedSkins.Pressed skin = PressedSkins.of(player.getSkin().texture());
			if (skin != null) {
				mine.render(pose, buffers.getBuffer(RenderType.entitySolid(skin.id())), light, OverlayTexture.NO_OVERLAY);
			}
		}
		mine.render(pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY);
	}
}
