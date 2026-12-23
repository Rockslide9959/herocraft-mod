package com.projecthero.mod.client.antman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.antman.entity.AntEntity;
import com.projecthero.mod.antman.entity.AntKind;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;
import software.bernie.geckolib.util.RenderUtil;

/**
 * v0.18.11: the four ants (one GeckoLib model, {@code geo/ant.geo.json}: head with mandibles and elbowed antennae, thorax, petiole,
 * gaster, six three-jointed legs and, on the carpenter ant only, two pairs of see-through wings), a texture per kind, sized per
 * kind. The food a wild ant carries home rides the {@code carry} bone above its mandibles.
 */
public class AntRenderer extends GeoEntityRenderer<AntEntity> {
	public AntRenderer(EntityRendererProvider.Context ctx, AntKind kind) {
		super(ctx, new Model(kind));
		this.shadowRadius = 0.25f * kind.scale;
		withScale(kind.scale);
		addRenderLayer(new BlockAndItemGeoLayer<>(this) {
			@Override
			protected ItemStack getStackForBone(GeoBone bone, AntEntity ant) {
				if (!"carry".equals(bone.getName())) {
					return null;
				}
				ItemStack c = ant.carried();
				return c.isEmpty() ? null : c;
			}

			@Override
			public void renderForBone(PoseStack pose, AntEntity ant, GeoBone bone, RenderType renderType, MultiBufferSource buffers,
					VertexConsumer buffer, float partialTick, int light, int overlay) {
				ItemStack c = getStackForBone(bone, ant);
				if (c == null) {
					return;
				}
				pose.pushPose();
				RenderUtil.translateToPivotPoint(pose, bone);
				pose.scale(0.45f, 0.45f, 0.45f);
				Minecraft.getInstance().getItemRenderer().renderStatic(c, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
						ant.level(), ant.getId());
				pose.popPose();
			}
		});
	}

	@Override
	public RenderType getRenderType(AntEntity animatable, ResourceLocation texture, MultiBufferSource bufferSource, float partialTick) {
		return RenderType.entityTranslucent(texture); // the carpenter ant's wings are see-through
	}

	static final class Model extends GeoModel<AntEntity> {
		private static final ResourceLocation GEO = ProjectHeroMod.id("geo/ant.geo.json");
		private static final ResourceLocation ANIM = ProjectHeroMod.id("animations/ant.animation.json");
		private final AntKind kind;
		private final ResourceLocation tex;

		Model(AntKind kind) {
			this.kind = kind;
			this.tex = ProjectHeroMod.id("textures/entity/ant/" + kind.id + ".png");
		}

		@Override
		public ResourceLocation getModelResource(AntEntity e) {
			return GEO;
		}

		@Override
		public ResourceLocation getTextureResource(AntEntity e) {
			return tex;
		}

		@Override
		public ResourceLocation getAnimationResource(AntEntity e) {
			return ANIM;
		}

		@Override
		public void setCustomAnimations(AntEntity e, long id, AnimationState<AntEntity> state) {
			getBone("wings").ifPresent(w -> w.setHidden(kind != AntKind.CARPENTER));
			getBone("stinger").ifPresent(s -> s.setHidden(kind != AntKind.BULLET && kind != AntKind.FIRE));
			EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
			if (data == null) {
				return;
			}
			getBone("head").ifPresent(head -> {
				head.setRotX(data.headPitch() * Mth.DEG_TO_RAD * 0.5f);
				head.setRotY(Mth.clamp(data.netHeadYaw(), -40f, 40f) * Mth.DEG_TO_RAD);
			});
		}
	}
}
