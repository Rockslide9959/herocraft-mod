package com.projecthero.mod.client.stand;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.Tusk;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.2 Tusk's stars (user: "the stars on the players arm is slightly on top of the arm and not on the actual arm", "non stand users
 * can see the stars"): painted onto the arm itself. The arm and the skin's sleeve layer are drawn once more with a texture that is
 * nothing but stars, and only where a pixel of the arm already is (depth EQUAL, as the enchantment glint does it): no gap at any angle,
 * on the sleeve where the skin has one and on the bare arm where it does not. Armour over the arm covers them. Stand users only.
 */
public final class TuskStars extends RenderType {
	private static final RenderType WIDE = type("wide"), SLIM = type("slim");

	private TuskStars(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
		super(name, format, mode, size, crumbling, sort, setup, clear);
	}

	private static RenderType type(String arm) {
		ResourceLocation texture = ProjectHeroMod.id("textures/entity/stand/tusk_stars_" + arm + ".png");
		return create("projecthero_tusk_stars_" + arm, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false,
				CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER).setTextureState(new TextureStateShard(texture, false, false))
						.setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(EQUAL_DEPTH_TEST).setCullState(NO_CULL).setLightmapState(LIGHTMAP)
						.setOverlayState(OVERLAY).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
	}

	/** {@code pose} exactly as the arm itself was drawn with. */
	static void draw(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, ModelPart arm, ModelPart sleeve, boolean slim) {
		Minecraft mc = Minecraft.getInstance();
		if (!Tusk.look(p).out() || p.isInvisible() || mc.player == null || !Stands.seesStands(mc.player)) {
			return;
		}
		float scene = Tusk.awakenAge(p, mc.getTimer().getGameTimeDeltaPartialTick(false));
		int alpha = scene < 0f ? 255 : (int) (Math.clamp((scene - 528f) / 14f, 0f, 1f) * 255f); // the awakening: they come up out of the words
		if (alpha < 8) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(slim ? SLIM : WIDE);
		arm.render(pose, vc, light, OverlayTexture.NO_OVERLAY, alpha << 24 | 0xFFFFFF);
		sleeve.render(pose, vc, light, OverlayTexture.NO_OVERLAY, alpha << 24 | 0xFFFFFF);
	}
}
