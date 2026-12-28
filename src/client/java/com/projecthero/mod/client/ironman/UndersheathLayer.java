package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.extremis.Undersheath;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11 the inner suit on his body ({@link Undersheath}): drawn on the clothes layer of his own model, no model of its own. How it looks at any
 * moment is one {@link Look}; the one here is a stand-in, a flat gold layer that fades in, until the user has picked the real one.
 */
public final class UndersheathLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	/** The whole look of the inner suit. */
	@FunctionalInterface
	public interface Look {
		/** Draw {@code part} (posed already), {@code progress} 0..1 of the way out of his skin. */
		void draw(PoseStack pose, MultiBufferSource buffers, int light, ModelPart part, float progress);
	}

	private static final ResourceLocation GOLD = ProjectHeroMod.id("textures/entity/iron_man/undersheath.png");
	private static final Look STAND_IN = (pose, buffers, light, part, progress) -> part.render(pose,
			buffers.getBuffer(progress >= 1f ? RenderType.entityCutoutNoCull(GOLD) : RenderType.entityTranslucent(GOLD)), light, OverlayTexture.NO_OVERLAY,
			(int) (255 * Mth.clamp(progress, 0f, 1f)) << 24 | 0xFFFFFF);
	/** Put the approved one here. */
	private static final Look LOOK = STAND_IN;

	private UndersheathLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer players) {
				helper.register(new UndersheathLayer(players));
			}
		});
	}

	/** 0 = nothing to draw. */
	private static float shown(AbstractClientPlayer p, float partial) {
		return p.isInvisible() || p.isSpectator() || IronManArmor.wearingFullSuit(p, IronManArmor.wornSuitId(p)) ? 0f : Undersheath.progress(p, partial);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float amount, float partial, float age, float yaw, float pitch) {
		float k = shown(player, partial);
		if (k <= 0.01f) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		draw(pose, buffers, light, m.hat, m.head, k);
		draw(pose, buffers, light, m.jacket, m.body, k);
		draw(pose, buffers, light, m.rightSleeve, m.rightArm, k);
		draw(pose, buffers, light, m.leftSleeve, m.leftArm, k);
		draw(pose, buffers, light, m.rightPants, m.rightLeg, k);
		draw(pose, buffers, light, m.leftPants, m.leftLeg, k);
	}

	/** The clothes part, wherever the limb under it is now. */
	private static void draw(PoseStack pose, MultiBufferSource buffers, int light, ModelPart cloth, ModelPart limb, float k) {
		if (!limb.visible) {
			return;
		}
		boolean was = cloth.visible;
		cloth.visible = true;
		cloth.copyFrom(limb);
		LOOK.draw(pose, buffers, light, cloth, k);
		cloth.visible = was;
	}

	/** His own arm in first person, just drawn ({@code PlayerRendererHandMixin}). */
	public static void renderFirstPersonArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> m, boolean right,
			float partial) {
		float k = shown(player, partial);
		if (k > 0.01f) {
			draw(pose, buffers, light, right ? m.rightSleeve : m.leftSleeve, right ? m.rightArm : m.leftArm, k);
		}
	}
}
