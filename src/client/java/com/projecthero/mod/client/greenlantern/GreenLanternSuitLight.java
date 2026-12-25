package com.projecthero.mod.client.greenlantern;

import java.util.function.Function;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.client.symbiote.SymbioteEmerge;
import com.projecthero.mod.greenlantern.item.GreenLanternArmorItem;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

import org.jetbrains.annotations.Nullable;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * v0.18.11: the light of the Green Lantern suit-up ({@link GreenLanternSuitBuild#light}), the suit model drawn once more a little
 * proud of itself, so the pour lies on the body instead of being painted into it. Full bright. A no-op for every other suit and
 * whenever nothing is forming.
 */
public final class GreenLanternSuitLight extends GeoRenderLayer<SuperheroArmorItem> {
	/** How far above the suit the light lies (blocks; 0.2 px). */
	private static final float RAISE = 0.2f / 16f;

	public GreenLanternSuitLight(GeoRenderer<SuperheroArmorItem> renderer) {
		super(renderer);
	}

	@Override
	public void render(PoseStack poseStack, SuperheroArmorItem animatable, BakedGeoModel bakedModel, @Nullable RenderType renderType,
			MultiBufferSource bufferSource, @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
		if (!(animatable instanceof GreenLanternArmorItem) || !(getRenderer() instanceof GeoArmorRenderer<?> armor)
				|| !(armor.getCurrentEntity() instanceof Player wearer) || !GreenLanternSuitReveal.changing(wearer)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (wearer.isInvisible() && (mc.player == null || wearer.isInvisibleTo(mc.player))) {
			return;
		}
		float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
		ResourceLocation light = armor.getCurrentSlot() == EquipmentSlot.HEAD ? GreenLanternSuitReveal.maskLight(wearer, partial) : null;
		if (light == null) {
			light = GreenLanternSuitBuild.light(GreenLanternSuitReveal.clock(wearer, partial)); // on the head: the ring's light on the face
		}
		if (light == null) {
			return;
		}
		RenderType type = Types.LIGHT.apply(light);
		SymbioteEmerge.inflate = RAISE;
		try {
			getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, type, bufferSource.getBuffer(type), partialTick,
					LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		} finally {
			SymbioteEmerge.inflate = 0f;
		}
	}

	/** Extends {@link RenderType} only to reach the protected shards; never instantiated. */
	private static final class Types extends RenderType {
		/** Full bright, see-through, nudged toward the camera like armour (else it would sit a hair behind the suit). */
		static final Function<ResourceLocation, RenderType> LIGHT = Util.memoize(tex -> create("projecthero_lantern_suit_light",
				DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
				CompositeState.builder()
						.setShaderState(RENDERTYPE_EYES_SHADER)
						.setTextureState(new TextureStateShard(tex, false, false))
						.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
						.setLayeringState(VIEW_OFFSET_Z_LAYERING)
						.setWriteMaskState(COLOR_WRITE)
						.createCompositeState(false)));

		private Types(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup,
				Runnable clear) {
			super(name, format, mode, size, crumbling, sort, setup, clear);
		}
	}
}
