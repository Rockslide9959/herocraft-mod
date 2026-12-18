package com.projecthero.mod.client.gambit;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.gambit.Gambit;
import com.projecthero.mod.gambit.GambitConfig;
import com.projecthero.mod.gambit.entity.ChargedBlockEntity;
import com.projecthero.mod.gambit.entity.ChargedItemEntity;
import com.projecthero.mod.gambit.entity.GambitCardEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Gambit's things in the world: a flying card with its trail, a charged item, the glow on a charged block. */
final class GambitRenderers {
	private static final ResourceLocation GLOW = ProjectHeroMod.id("textures/entity/gambit/glow.png");

	private GambitRenderers() {
	}

	static final class Card extends EntityRenderer<GambitCardEntity> {
		Card(EntityRendererProvider.Context c) {
			super(c);
		}

		@Override
		public void render(GambitCardEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			float t = e.tickCount + partial;
			int mode = e.mode();
			boolean gold = e.ace();
			// v0.18.7: the Ace of Spades is the biggest card he throws, the Piercing Card a size up from a plain one
			float size = mode == GambitCardEntity.BIG ? 3.2f : mode == GambitCardEntity.ROYAL ? (gold ? 2.3f : 1.8f) : mode == GambitCardEntity.MINE ? 1.3f
					: mode == GambitCardEntity.HOMING ? 1.15f : mode == GambitCardEntity.PIERCE ? 1.7f : 1.35f;
			if (gold && mode != GambitCardEntity.ROYAL && mode != GambitCardEntity.BIG && mode != GambitCardEntity.FLARE) {
				size *= 1.3f;
			}
			if (mode == GambitCardEntity.FLARE) {
				size *= Mth.clamp((e.life() - t) / 8f, 0f, 1f);
			}
			// a card leaving his own hand in first person would fill the screen
			size *= Mth.clamp((float) entityRenderDispatcher.camera.getPosition().distanceTo(e.getPosition(partial)) / 2.6f, 0.12f, 1f);
			pose.pushPose();
			pose.translate(0f, 0.12f, 0f);
			Vec3 v = e.getDeltaMovement();
			if (mode != GambitCardEntity.MINE && v.lengthSqr() > 0.01) {
				trail(pose, buffers, v, Math.min(t, 4f), size * 0.12f, gold ? GambitDraw.GOLD : Gambit.PINK);
			}
			// always half turned to the viewer, so the face reads, and spinning flat like a dealt card
			pose.mulPose(entityRenderDispatcher.cameraOrientation());
			if (mode == GambitCardEntity.MINE) {
				float left = e.life() - t;
				pose.mulPose(Axis.YP.rotationDegrees(Mth.sin(t * 0.35f + e.getId()) * 50f));
				GambitDraw.card(pose, buffers, e.face(), size, 0.5f + 0.5f * Mth.abs(Mth.sin(t * (left < 12f ? 1.1f : 0.35f))), gold);
			} else {
				boolean slow = mode == GambitCardEntity.ROYAL || mode == GambitCardEntity.BIG;
				pose.mulPose(Axis.XP.rotationDegrees(slow ? -20f : -48f));
				pose.mulPose(Axis.ZP.rotationDegrees((slow ? 24f : 47f) * t + e.getId() * 40f));
				GambitDraw.card(pose, buffers, e.face(), size, 1f, gold);
			}
			pose.popPose();
		}

		/** A streak behind the card, turned to the camera. */
		private void trail(PoseStack pose, MultiBufferSource buffers, Vec3 v, float ticks, float width, int rgb) {
			Vector3f back = v.toVector3f().mul(-Math.min(ticks, 3.5f));
			Vector3f look = entityRenderDispatcher.camera.getLookVector();
			Vector3f side = new Vector3f(back).cross(look);
			if (side.lengthSquared() < 1.0e-4f) {
				return;
			}
			side.normalize(width);
			VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
			PoseStack.Pose p = pose.last();
			int head = 0xC0000000 | rgb;
			for (float k : new float[] { 1f, 0.4f }) {
				int c = k < 1f ? 0xE0FFE8FA : head, end = c & 0xFFFFFF;
				// the middle column of the glow: soft edges across, the colour fades along
				GambitDraw.vertex(vc, p.pose(), p, -side.x * k, -side.y * k, -side.z * k, 0.5f, 0.05f, c, LightTexture.FULL_BRIGHT);
				GambitDraw.vertex(vc, p.pose(), p, side.x * k, side.y * k, side.z * k, 0.5f, 0.95f, c, LightTexture.FULL_BRIGHT);
				GambitDraw.vertex(vc, p.pose(), p, back.x + side.x * 0.2f, back.y + side.y * 0.2f, back.z + side.z * 0.2f, 0.5f, 0.95f, end, LightTexture.FULL_BRIGHT);
				GambitDraw.vertex(vc, p.pose(), p, back.x - side.x * 0.2f, back.y - side.y * 0.2f, back.z - side.z * 0.2f, 0.5f, 0.05f, end, LightTexture.FULL_BRIGHT);
			}
		}

		@Override
		public ResourceLocation getTextureLocation(GambitCardEntity e) {
			return GLOW;
		}
	}

	static final class Item extends EntityRenderer<ChargedItemEntity> {
		Item(EntityRendererProvider.Context c) {
			super(c);
		}

		@Override
		public void render(ChargedItemEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			float t = e.tickCount + partial;
			pose.pushPose();
			pose.translate(0f, 0.18f, 0f);
			pose.pushPose();
			pose.mulPose(Axis.YP.rotationDegrees(t * 23f));
			pose.mulPose(Axis.XP.rotationDegrees(t * 31f));
			pose.scale(0.75f, 0.75f, 0.75f);
			Minecraft.getInstance().getItemRenderer().renderStatic(e.stack(), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose,
					buffers, e.level(), e.getId());
			pose.popPose();
			pose.mulPose(entityRenderDispatcher.cameraOrientation());
			GambitDraw.glow(pose, buffers, 0.62f + 0.08f * Mth.sin(t * 1.3f), Gambit.PINK, 0.8f);
			pose.popPose();
		}

		@Override
		public ResourceLocation getTextureLocation(ChargedItemEntity e) {
			return GLOW;
		}
	}

	static final class Block extends EntityRenderer<ChargedBlockEntity> {
		Block(EntityRendererProvider.Context c) {
			super(c);
		}

		@Override
		public void render(ChargedBlockEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			float t = (e.tickCount + partial) / GambitConfig.BLOCK_FUSE;
			float pulse = 0.5f + 0.5f * Mth.sin(t * t * 40f);
			float grow = 0.01f + 0.05f * t * pulse;
			pose.pushPose();
			pose.translate(-0.5f - grow, -grow, -0.5f - grow);
			GambitDraw.chargedBox(pose, buffers, 1f + 2f * grow, 1f + 2f * grow, 1f + 2f * grow, Math.min(1f, t * 8f) * (0.55f + 0.45f * pulse));
			pose.popPose();
			pose.pushPose();
			pose.translate(0f, 0.5f, 0f);
			pose.mulPose(entityRenderDispatcher.cameraOrientation());
			pose.translate(0f, 0f, 0.95f);
			GambitDraw.glow(pose, buffers, 1.1f + 0.5f * t, Gambit.PINK, 0.25f + 0.45f * t * pulse);
			pose.popPose();
		}

		@Override
		public ResourceLocation getTextureLocation(ChargedBlockEntity e) {
			return GLOW;
		}
	}
}
