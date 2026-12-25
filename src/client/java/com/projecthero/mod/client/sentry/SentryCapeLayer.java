package com.projecthero.mod.client.sentry;

import com.projecthero.mod.client.render.FlowingCapeLayer;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.sentry.SentrySuit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.17.5 rework (user: "Add a blue cape to the regular suit and a black cape to the void suit"): the Sentry Suit top's cape, on the
 * shared {@link FlowingCapeLayer} cloth (the Superman / Vision cape: hangs walking, streams out in flight). Royal blue on the Sentry
 * suit, black on the Void suit, blending between them through the Let It Out fade ({@link SentrySuitLayer#voidFade}); in the takeover
 * it is flat black like the rest of the body. Only while the top is worn; the wearer's own Minecraft cape is hidden meanwhile
 * ({@code GyroCoatCapeMixin}). Textures {@code sentry_cape_blue.png} / {@code sentry_cape_black.png} (original, made by
 * {@code scratchpad/sentry/make_suit_textures.js}).
 */
public class SentryCapeLayer extends FlowingCapeLayer {
	public SentryCapeLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	/**
	 * The Sentry cape is drawn on this player: the top is on, or (round 3) merged with the Void without the suit -- the black cape comes
	 * with the Void suit and goes with it. Its texture must exist.
	 */
	public static boolean shown(AbstractClientPlayer player) {
		if (player.isInvisible() || SentrySuitTextures.cape(0f, false) == null) {
			return false;
		}
		return SentrySuit.top(player) || voidOverSkin(player);
	}

	/** Round 3: the Void suit is over his bare skin (merged without the suit, or fading back). */
	static boolean voidOverSkin(AbstractClientPlayer player) {
		float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		return Sentry.look(player, SentrySuitLayer.voidFade(player, pt)) == Sentry.Look.VOID_OVER_SKIN;
	}

	/** Round 3: without the suit the black cape unrolls from the collar as the Void suit fades in (and rolls back up as it fades out). */
	@Override
	protected float unfurl(AbstractClientPlayer player, float partialTick) {
		if (!SentrySuit.top(player) && voidOverSkin(player)) {
			return SentrySuitLayer.voidFade(player, partialTick);
		}
		return SentrySuitUp.cape(player, partialTick); // v0.18.11: unrolls at the end of the suit-up, rolls up first as it goes
	}

	/** v0.18.11: the rising light lifts it while it is being made; hovering, it drifts. */
	@Override
	protected float billow(AbstractClientPlayer player, float partialTick) {
		return Math.max(0.35f * SentrySuitUp.capeHeat(player, partialTick), SentryFlightPose.drift(player, partialTick));
	}

	/** v0.18.11: fresh out of the light it burns at full brightness, then the world's own light takes it. */
	@Override
	public void render(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light, AbstractClientPlayer player,
			float limbSwing, float limbSwingAmount, float pt, float ageInTicks, float netHeadYaw, float headPitch) {
		float heat = SentrySuitUp.capeHeat(player, pt);
		if (heat > 0f) {
			int block = Math.max(net.minecraft.client.renderer.LightTexture.block(light), Math.round(15 * heat));
			light = net.minecraft.client.renderer.LightTexture.pack(block, net.minecraft.client.renderer.LightTexture.sky(light));
		}
		super.render(pose, buffers, light, player, limbSwing, limbSwingAmount, pt, ageInTicks, netHeadYaw, headPitch);
		if (heat > 0.06f) {
			// the same cloth again, unlit and added: the light it is still made of
			ResourceLocation glow = SentrySuitTextures.capeGlow(heat, SentrySuitLayer.voidFade(player, pt) > 0.5f);
			super.render(pose, type -> buffers.getBuffer(net.minecraft.client.renderer.RenderType.eyes(glow)), light, player, limbSwing, limbSwingAmount, pt, ageInTicks,
					netHeadYaw, headPitch);
		}
	}

	@Override
	protected com.projecthero.mod.cloth.ClothFabric fabric(AbstractClientPlayer player) {
		return SentrySuitLayer.voidFade(player, 0f) > 0.5f ? com.projecthero.mod.client.render.CapeFabrics.SENTRY_VOID : com.projecthero.mod.client.render.CapeFabrics.SENTRY;
	}

	@Override
	protected boolean wearsCape(AbstractClientPlayer player) {
		return shown(player);
	}

	@Override
	protected ResourceLocation texture(AbstractClientPlayer player) {
		float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		float heat = SentrySuitUp.capeHeat(player, pt);
		if (heat > 0f) {
			return SentrySuitTextures.capeHot(heat, SentrySuitLayer.voidFade(player, pt) > 0.5f);
		}
		boolean bare = !SentrySuit.top(player);
		ResourceLocation id = SentrySuitTextures.cape(bare ? 1f : SentrySuitLayer.voidFade(player, pt), Sentry.inTakeover(player));
		return id != null ? id : SentrySuitTextures.cape(0f, false);
	}

}
