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
 * nothing but stars, pulled a hair towards the camera by polygon offset (a decal) and writing depth where a star is, so it shows whether it is
 * drawn before or after the arm. (v0.18.3 fix, user: "we cant see the stars on the arm": it used to need depth EQUAL, as the enchantment glint
 * does, and Sodium / ImmediatelyFast batch the entity draws so the stars came before the arm and failed the test.) No gap at any angle,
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
				CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER).setTextureState(new TextureStateShard(texture, true, false))
						.setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(LEQUAL_DEPTH_TEST).setCullState(NO_CULL).setLightmapState(LIGHTMAP)
						.setOverlayState(OVERLAY).setLayeringState(POLYGON_OFFSET_LAYERING).setWriteMaskState(COLOR_DEPTH_WRITE).createCompositeState(false));
	}

	/** {@code pose} exactly as the arm itself was drawn with. */
	static void draw(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, ModelPart arm, ModelPart sleeve, boolean slim) {
		Minecraft mc = Minecraft.getInstance();
		if (!Tusk.look(p).out() || p.isInvisible() || mc.player == null || !Stands.seesStands(mc.player)) {
			return;
		}
		float scene = Tusk.awakenAge(p, mc.getTimer().getGameTimeDeltaPartialTick(false));
		VertexConsumer vc = buffers.getBuffer(slim ? SLIM : WIDE);
		if (scene >= 0f) { // the awakening: they come up out of the words, the hand first, then on up the arm
			if (scene < 689f) {
				return;
			}
			vc = new Spread(vc, Math.clamp((scene - 689f) / 14f, 0f, 1f), Math.clamp((scene - 703f) / 16f, 0f, 1f));
		}
		arm.render(pose, vc, light, OverlayTexture.NO_OVERLAY, -1);
		sleeve.render(pose, vc, light, OverlayTexture.NO_OVERLAY, -1);
	}

	/** Fades the arm from the shoulder's alpha to the hand's, by where each corner lies on the skin. */
	private record Spread(VertexConsumer to, float hand, float shoulder) implements VertexConsumer {
		private float at(float v) {
			float y = v * 64f; // 16-20, 20-32 the arm (its ends, its sides), 32-36, 36-48 its sleeve
			y = y >= 33.9f || y > 32.1f ? y - 16f : y;
			return y < 19.9f ? hand : net.minecraft.util.Mth.lerp(Math.clamp((y - 20f) / 12f, 0f, 1f), shoulder, hand);
		}

		@Override
		public void addVertex(float x, float y, float z, int colour, float u, float v, int overlay, int light, float nx, float ny, float nz) {
			to.addVertex(x, y, z, (int) (at(v) * 255f) << 24 | colour & 0xFFFFFF, u, v, overlay, light, nx, ny, nz);
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			return to.addVertex(x, y, z);
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			return to.setColor(r, g, b, a);
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			return to.setUv(u, v);
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			return to.setUv1(u, v);
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			return to.setUv2(u, v);
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			return to.setNormal(x, y, z);
		}
	}
}
