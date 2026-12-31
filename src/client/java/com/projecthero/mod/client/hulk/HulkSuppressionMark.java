package com.projecthero.mod.client.hulk;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hulk.AntiGamma;
import com.projecthero.mod.hulk.data.HulkState;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user): what everyone else sees over a Hulk hit with anti-gamma: his suppression level and the seconds it still holds. */
public final class HulkSuppressionMark {
	private static final double SEEN_FROM = 64;

	private HulkSuppressionMark() {
	}

	public static void initialize() {
		WorldRenderEvents.AFTER_ENTITIES.register(HulkSuppressionMark::render);
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.options.hideGui || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		long now = mc.level.getGameTime();
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(true);
		Vec3 cam = ctx.camera().getPosition();
		for (AbstractClientPlayer p : mc.level.players()) {
			HulkState s = p.getAttachedOrElse(ModAttachments.HULK_STATE, null);
			if (s == null || !s.hasPower || !s.hulk || s.dying() || p.isInvisibleTo(mc.player)
					|| (s.rules.gammaLevel <= 0 && s.rules.gammaDose <= 0.0f) || (p == mc.player && mc.options.getCameraType().isFirstPerson())) {
				continue;
			}
			Vec3 at = p.getPosition(partial);
			if (at.distanceToSqr(cam) > SEEN_FROM * SEEN_FROM) {
				continue;
			}
			Component text = Component.translatable("hud.projecthero.hulk.suppression_mark", s.rules.gammaLevel, AntiGamma.MAX_LEVEL,
					Math.max(0L, (s.rules.gammaFadeAt - now + 19L) / 20L));
			PoseStack pose = ctx.matrixStack();
			pose.pushPose();
			pose.translate(at.x - cam.x, at.y + p.getBbHeight() + 1.0 - cam.y, at.z - cam.z);
			pose.mulPose(ctx.camera().rotation());
			float size = 0.045f;
			pose.scale(size, -size, size);
			float x = -mc.font.width(text) / 2f;
			mc.font.drawInBatch(text, x, 0, 0x20FFFFFF, false, pose.last().pose(), ctx.consumers(), Font.DisplayMode.SEE_THROUGH, 0xA0000000,
					LightTexture.FULL_BRIGHT);
			mc.font.drawInBatch(text, x, 0, s.rules.gammaLevel >= AntiGamma.MAX_LEVEL ? 0xFFFF6BFF : 0xFFCFA8FF, false, pose.last().pose(),
					ctx.consumers(), Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
			pose.popPose();
		}
	}
}
