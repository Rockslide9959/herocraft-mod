package com.projecthero.mod.client.render;

import java.util.function.Function;

import com.projecthero.mod.client.backpack.BackpackLayer;
import com.projecthero.mod.cloth.ClothFabric;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The cape layer every caped hero shares (v0.14.16 for Superman and Thor). A subclass says <em>who</em> wears it, with which texture
 * and of which cloth ({@link CapeFabrics}). v0.18.11: how it moves is a cloth simulation, {@link CapeCloth}, which reads the posed
 * body itself: flight, move clips and crouching need nothing here. Over a worn backpack it hangs from the bag's top outer edge.
 *
 * <p>Like every player render layer it is not drawn in first person, so it can never block the view.
 */
public abstract class FlowingCapeLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private final CapeCloth cloth = new CapeCloth();

	/** This hero's cloth ({@link CapeFabrics}). */
	protected abstract ClothFabric fabric(AbstractClientPlayer player);

	/** 0..1: a wind out of nowhere lifts and tosses the cape (a power gathering). */
	protected float billow(AbstractClientPlayer player, float partialTick) {
		return 0.0F;
	}

	protected FlowingCapeLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	/** Whether {@code player} is wearing this cape right now. */
	protected abstract boolean wearsCape(AbstractClientPlayer player);

	protected abstract ResourceLocation texture(AbstractClientPlayer player);

	/**
	 * How much of the cape is showing (0..1): it unrolls down from the collar as this rises, so a suit that forms
	 * piece by piece can grow its cape with it. Fully shown by default.
	 */
	protected float unfurl(AbstractClientPlayer player, float partialTick) {
		return 1.0F;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float pt, float ageInTicks, float netHeadYaw, float headPitch) {
		if (player.isInvisible() || !wearsCape(player)
				|| com.projecthero.mod.client.space.suit.SpaceSuitRenderer.chestShows(player)) { // v0.18.11: the air pack takes the cape's place
			return;
		}
		float shown = Mth.clamp(unfurl(player, pt), 0.0F, 1.0F);
		if (shown <= 0.01F) {
			return;
		}
		CapeCloth.Look look = cloth.look.reset();
		look.shown = shown;
		look.billow = billow(player, pt);
		float bagZ = BackpackLayer.capePivotZ(player);
		if (bagZ > 0f) {
			look.bag = true;
			look.back = BackpackLayer.outerZ(player) / 16f;
			look.pinY = -1.7f / 16f;
			look.pinZ = bagZ / 16f;
		}
		cloth.render(player, getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture(player))), light, pt, fabric(player));
	}

	/**
	 * v0.14.21: adds a cape layer made by {@code factory} to both player renderers (wide + slim).
	 * Call once per cape from client init.
	 */
	public static void register(Function<PlayerRenderer, ? extends FlowingCapeLayer> factory) {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(factory.apply(playerRenderer));
			}
		});
	}
}
