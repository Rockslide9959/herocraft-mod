package com.projecthero.mod.client.stand;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.mutation.MutationRender;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.entity.SpinHoleEntity;
import com.projecthero.mod.stand.entity.ThrowingKnifeEntity;
import com.projecthero.mod.stand.entity.TuskNailEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the renderers for The World's knives, Tusk's nails (everyone sees both) and Tusk's holes (Stand users only). */
public final class StandProjectileRenderers {
	private StandProjectileRenderers() {
	}

	/** Turns the pose so +Z points along {@code v}. */
	private static void face(PoseStack pose, Vec3 v) {
		if (v.lengthSqr() < 1.0e-6) {
			return;
		}
		float yaw = (float) (Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG);
		float pitch = (float) (Mth.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z)) * Mth.RAD_TO_DEG);
		pose.mulPose(Axis.YP.rotationDegrees(yaw));
		pose.mulPose(Axis.XP.rotationDegrees(-pitch));
	}

	/** DIO's knife: an iron sword item shrunk to a knife, point first along its flight. */
	public static final class Knife extends EntityRenderer<ThrowingKnifeEntity> {
		private static final ItemStack KNIFE = new ItemStack(Items.IRON_SWORD);

		public Knife(EntityRendererProvider.Context ctx) {
			super(ctx);
		}

		@Override
		public void render(ThrowingKnifeEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			pose.pushPose();
			pose.translate(0f, e.getBbHeight() * 0.5f, 0f);
			face(pose, e.getDeltaMovement());
			// the item's blade runs corner to corner: lay it along +Z, point forward
			pose.mulPose(Axis.YP.rotationDegrees(90f));
			pose.mulPose(Axis.ZP.rotationDegrees(-45f));
			pose.scale(0.55f, 0.55f, 0.55f);
			Minecraft.getInstance().getItemRenderer().renderStatic(KNIFE, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
					e.level(), e.getId());
			pose.popPose();
			super.render(e, yaw, partial, pose, buffers, light);
		}

		@Override
		public ResourceLocation getTextureLocation(ThrowingKnifeEntity e) {
			return MutationRender.WHITE;
		}
	}

	/** Johnny's nail: a small spinning shard -- pale pink (Act 1), gold (Golden Rectangle / Golden Spin), violet (wormhole). */
	public static final class Nail extends EntityRenderer<TuskNailEntity> {
		private static ModelPart shard;

		public Nail(EntityRendererProvider.Context ctx) {
			super(ctx);
		}

		@Override
		public void render(TuskNailEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			if (shard == null) {
				shard = MutationRender.bake(CubeListBuilder.create()
						.texOffs(0, 0).addBox(-1.0f, -0.4f, -1.6f, 2.0f, 0.8f, 3.2f)
						.texOffs(0, 0).addBox(-0.6f, -0.3f, 1.6f, 1.2f, 0.6f, 0.8f), 4, 4);
			}
			int lit = Math.max(light, LightTexture.pack(13, 15));
			int colour = switch (e.kind()) {
				case 2, 4 -> MutationRender.argb(255, 242, 194, 48);
				case 3 -> MutationRender.argb(255, 176, 124, 255);
				default -> MutationRender.argb(255, 255, 196, 214);
			};
			pose.pushPose();
			pose.translate(0f, e.getBbHeight() * 0.5f, 0f);
			face(pose, e.getDeltaMovement());
			pose.mulPose(Axis.ZP.rotationDegrees((e.tickCount + partial) * 60f));
			shard.render(pose, buffers.getBuffer(RenderType.entitySolid(MutationRender.WHITE)), lit, OverlayTexture.NO_OVERLAY, colour);
			pose.popPose();
			super.render(e, yaw, partial, pose, buffers, light);
		}

		@Override
		public ResourceLocation getTextureLocation(TuskNailEntity e) {
			return MutationRender.WHITE;
		}
	}

	/** Tusk Act 2's hole: a dark spinning disc with a gold rim, flat on the ground. Only Stand (and Spin) users see it. */
	public static final class Hole extends EntityRenderer<SpinHoleEntity> {
		private static ModelPart disc, rim;

		public Hole(EntityRendererProvider.Context ctx) {
			super(ctx);
		}

		@Override
		public void render(SpinHoleEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || !Stands.seesStands(mc.player)) {
				return;
			}
			if (disc == null) {
				disc = MutationRender.bake(CubeListBuilder.create()
						.texOffs(0, 0).addBox(-4f, 0f, -2f, 8f, 0.2f, 4f)
						.texOffs(0, 0).addBox(-2f, 0f, -4f, 4f, 0.2f, 8f)
						.texOffs(0, 0).addBox(-3f, 0f, -3f, 6f, 0.2f, 6f), 4, 4);
				rim = MutationRender.bake(CubeListBuilder.create()
						.texOffs(0, 0).addBox(-5f, 0f, -1f, 1f, 0.4f, 2f)
						.texOffs(0, 0).addBox(4f, 0f, -1f, 1f, 0.4f, 2f)
						.texOffs(0, 0).addBox(-1f, 0f, -5f, 2f, 0.4f, 1f)
						.texOffs(0, 0).addBox(-1f, 0f, 4f, 2f, 0.4f, 1f)
						.texOffs(0, 0).addBox(-4f, 0f, -4f, 1f, 0.4f, 1f)
						.texOffs(0, 0).addBox(3f, 0f, -4f, 1f, 0.4f, 1f)
						.texOffs(0, 0).addBox(-4f, 0f, 3f, 1f, 0.4f, 1f)
						.texOffs(0, 0).addBox(3f, 0f, 3f, 1f, 0.4f, 1f), 4, 4);
			}
			float t = e.tickCount + partial;
			float grow = Mth.clamp(t / 6f, 0.1f, 1f);
			var vc = buffers.getBuffer(RenderType.entitySolid(MutationRender.WHITE));
			pose.pushPose();
			pose.translate(0f, 0.02f, 0f);
			pose.mulPose(Axis.YP.rotationDegrees(t * 24f));
			pose.scale(grow * 1.5f, 1f, grow * 1.5f);
			disc.render(pose, vc, LightTexture.pack(4, 4), OverlayTexture.NO_OVERLAY, MutationRender.argb(255, 14, 8, 22));
			rim.render(pose, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, MutationRender.argb(255, 242, 194, 48));
			pose.popPose();
			super.render(e, yaw, partial, pose, buffers, light);
		}

		@Override
		public ResourceLocation getTextureLocation(SpinHoleEntity e) {
			return MutationRender.WHITE;
		}
	}
}
