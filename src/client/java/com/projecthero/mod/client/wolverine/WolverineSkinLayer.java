package com.projecthero.mod.client.wolverine;

import com.mojang.blaze3d.vertex.PoseStack;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.wolverine.chamber.AdamantiumChamber;
import com.projecthero.mod.wolverine.chamber.ChamberTrial;
import com.projecthero.mod.wolverine.data.WolverineState;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.2: what shows on Wolverine's skin, on the body and on the first-person arm: an open wound (a ragged window onto the flesh, closing
 * over its last two seconds) and, in the Adamantium Chamber, the metal running up his arms, over the body and over the skull; once he has
 * lasted it covers him, then sinks into the bone after the burst. All of it from the synced state.
 */
public class WolverineSkinLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final int METAL_FRAMES = 12;
	private static final float METAL_FADE_TICKS = 40.0f;
	private static final ResourceLocation[] WOUNDS = new ResourceLocation[4];
	private static final ResourceLocation[] METAL = new ResourceLocation[METAL_FRAMES];
	static {
		for (int i = 0; i < WOUNDS.length; i++) {
			WOUNDS[i] = ProjectHeroMod.id("textures/entity/wolverine_wound_" + i + ".png");
		}
		for (int i = 0; i < METAL_FRAMES; i++) {
			METAL[i] = ProjectHeroMod.id("textures/entity/wolverine_metal_" + i + ".png");
		}
	}

	private record Skin(ResourceLocation texture, float alpha) {
		int argb() {
			return (Math.round(alpha * 255.0f) << 24) | 0xFFFFFF;
		}
	}

	public WolverineSkinLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	private static Skin wound(AbstractClientPlayer player, WolverineState s, float partial) {
		if (s.revamp.woundTicks() <= 0 || WolverineFlesh.skinAlpha(player, partial) < 0.5f) {
			return null; // (barely any skin to be torn)
		}
		return new Skin(WOUNDS[s.revamp.woundSpot() & 3], Math.min(1.0f, s.revamp.woundTicks() / 40.0f));
	}

	private static Skin metal(AbstractClientPlayer player, WolverineState s, float partial) {
		if (s.revamp.chamber().active()) {
			int frame = (int) ((float) s.revamp.chamber().ms() / ChamberTrial.END_MS * METAL_FRAMES) - 1;
			return frame < 0 ? null : new Skin(METAL[Math.min(METAL_FRAMES - 1, frame)], 1.0f);
		}
		float age = player.level().getGameTime() + partial - s.revamp.metalAt();
		if (s.revamp.metalAt() <= 0L || age < 0.0f || age > AdamantiumChamber.SETTING_TICKS + METAL_FADE_TICKS) {
			return null;
		}
		float gone = Math.max(0.0f, (age - AdamantiumChamber.SETTING_TICKS) / METAL_FADE_TICKS);
		return gone > 0.97f ? null : new Skin(METAL[METAL_FRAMES - 1], 1.0f - gone);
	}

	private static WolverineState state(AbstractClientPlayer player) {
		WolverineState s = player.getAttachedOrElse(ModAttachments.WOLVERINE_STATE, null);
		return s == null || !s.hasPower ? null : s;
	}

	/** True while the metal is on him: worn armour is left out so the scene shows. */
	public static boolean hidesArmour(AbstractClientPlayer player) {
		WolverineState s = state(player);
		return s != null && WolverineClawPose.strapped(s, player.level().getGameTime());
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partial, float ageInTicks, float netHeadYaw, float headPitch) {
		WolverineState s = state(player);
		if (s == null || player.isInvisible()) {
			return;
		}
		for (Skin k : new Skin[] {wound(player, s, partial), metal(player, s, partial)}) {
			if (k != null) {
				getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(k.texture())), light, OverlayTexture.NO_OVERLAY, k.argb());
			}
		}
	}

	/** The same on the bare first-person arm. */
	public static void hand(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve) {
		WolverineState s = state(player);
		if (s == null) {
			return;
		}
		for (Skin k : new Skin[] {wound(player, s, 1.0f), metal(player, s, 1.0f)}) {
			if (k != null) {
				var vc = buffers.getBuffer(RenderType.entityTranslucent(k.texture()));
				arm.render(pose, vc, light, OverlayTexture.NO_OVERLAY, k.argb());
				sleeve.render(pose, vc, light, OverlayTexture.NO_OVERLAY, k.argb());
			}
		}
	}
}
