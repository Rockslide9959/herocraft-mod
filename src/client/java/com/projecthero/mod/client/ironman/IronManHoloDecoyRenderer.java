package com.projecthero.mod.client.ironman;

import java.util.Optional;
import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.17.7 (user) Mk II Image Reproducer: a hologram -- its owner's own player model (wide or slim arms to match) in their skin,
 * washed gold and see-through, fullbright, with a faint outer shell a size up and thin scan bands running up it. It flickers
 * as it is projected (the first few ticks) and in its last second, then it is gone.
 */
public class IronManHoloDecoyRenderer extends HumanoidMobRenderer<IronManHoloDecoyEntity, PlayerModel<IronManHoloDecoyEntity>> {
	private final PlayerModel<IronManHoloDecoyEntity> wide;
	private final PlayerModel<IronManHoloDecoyEntity> slim;
	private int tint = 0x90FFD27A;

	public IronManHoloDecoyRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.0f);
		this.wide = this.model;
		this.slim = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
	}

	private static PlayerSkin skinOf(IronManHoloDecoyEntity e) {
		Optional<UUID> id = e.ownerId();
		var conn = Minecraft.getInstance().getConnection();
		if (id.isPresent() && conn != null) {
			PlayerInfo info = conn.getPlayerInfo(id.get());
			if (info != null) {
				return info.getSkin();
			}
		}
		return DefaultPlayerSkin.get(id.orElse(e.getUUID()));
	}

	/** 0..1 how visible the hologram is right now: flickering in, steady, flickering out over its last second. */
	static float presence(IronManHoloDecoyEntity e, float partial) {
		float age = e.tickCount + partial;
		float left = e.maxLife() - age;
		float flick = 0.55f + 0.45f * Mth.sin(age * 2.9f) * Mth.sin(age * 1.3f + 1f);
		if (age < 6f) {
			return Mth.clamp(age / 6f, 0f, 1f) * flick;
		}
		if (left < 20f) {
			return Mth.clamp(left / 20f, 0f, 1f) * (((int) age) % 3 == 0 ? 0.2f : flick);
		}
		return 0.85f + 0.15f * Mth.sin(age * 0.6f);
	}

	/** v0.17.7 (user) Mk V Holo Decoy: the Stealth suit's own skin texture (one wide texture for every wearer). */
	private static final ResourceLocation MK5_SUIT = ResourceLocation.fromNamespaceAndPath("projecthero", "textures/armor/mark_v.png");
	private boolean stealth;
	/** v0.17.7 (user) Mk VII Chameleon Effect decoy: the Silver Centurion's own skin texture, a silver-white cast. */
	/** v0.17.7 (user) Mk 2 Image Reproducer clones: the Mk 2 suit skin. */
	private static final ResourceLocation MK2_SUIT = ResourceLocation.fromNamespaceAndPath("projecthero", "textures/armor/mark_1_v2.png");
	private static final ResourceLocation ENDO_SYM_SUIT = ResourceLocation.fromNamespaceAndPath("projecthero", "textures/armor/"
			+ com.projecthero.mod.ironman.suit.EraFour.look(com.projecthero.mod.ironman.suit.EraFour.ENDO_SYM) + ".png");
	private static final ResourceLocation MK7_SUIT = ResourceLocation.fromNamespaceAndPath("projecthero", "textures/armor/mark_6.png");

	@Override
	public void render(IronManHoloDecoyEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		if (entity.style() == IronManHoloDecoyEntity.STYLE_MK2 || entity.style() == IronManHoloDecoyEntity.STYLE_ERA3
				|| entity.style() == IronManHoloDecoyEntity.STYLE_ENDO_SYM) {
			// v0.17.7 (user: "spawn clones that are wearing the mark 2 armour"): the Mk 2 suit itself, nearly solid, a faint flicker
			float vis2 = presence(entity, partialTick);
			if (vis2 <= 0.02f) {
				return;
			}
			this.model = wide;
			stealth = true;
			tint = argb(Math.min(1f, 0.25f + vis2), 0xFFFFFF);
			super.render(entity, yaw, partialTick, pose, tinted(buffers), light);
			return;
		}
		boolean centurion = entity.style() == IronManHoloDecoyEntity.STYLE_CENTURION;
		stealth = entity.style() == IronManHoloDecoyEntity.STYLE_STEALTH || centurion;
		float vis = presence(entity, partialTick);
		if (vis <= 0.02f) {
			return;
		}
		if (stealth) {
			// v0.17.7 (user) Mk V: the matte-black Stealth suit, barely there -- its own shading kept, a cold cyan cast, and a faint
			// shimmer shell a size up that ripples as it walks
			this.model = wide;
			float shimmer = 0.5f + 0.5f * Mth.sin((entity.tickCount + partialTick) * 0.45f);
			tint = argb((centurion ? 0.8f : 0.7f) * vis, centurion ? 0xE8F2FF : 0x9FDFFF);
			super.render(entity, yaw, partialTick, pose, tinted(buffers), LightTexture.FULL_BRIGHT);
			pose.pushPose();
			pose.translate(0, entity.getBbHeight() * 0.5, 0);
			pose.scale(1.05f, 1.02f, 1.05f);
			pose.translate(0, -entity.getBbHeight() * 0.5, 0);
			tint = argb((0.1f + 0.12f * shimmer) * vis, centurion ? 0xFFFFFF : 0xC8F4FF);
			super.render(entity, yaw, partialTick, pose, tinted(buffers), LightTexture.FULL_BRIGHT);
			pose.popPose();
			return;
		}
		this.model = skinOf(entity).model() == PlayerSkin.Model.SLIM ? slim : wide;
		// the body: the owner's skin washed gold, see-through
		tint = argb(0.62f * vis, 0xFFD27A);
		super.render(entity, yaw, partialTick, pose, tinted(buffers), LightTexture.FULL_BRIGHT);
		// a faint outer shell, a size up, a paler gold
		pose.pushPose();
		pose.translate(0, entity.getBbHeight() * 0.5, 0);
		pose.scale(1.06f, 1.03f, 1.06f);
		pose.translate(0, -entity.getBbHeight() * 0.5, 0);
		tint = argb(0.22f * vis, 0xFFF0C0);
		super.render(entity, yaw, partialTick, pose, tinted(buffers), LightTexture.FULL_BRIGHT);
		pose.popPose();
	}

	private static int argb(float alpha, int rgb) {
		return ((int) (Mth.clamp(alpha, 0f, 1f) * 255f) << 24) | (rgb & 0xFFFFFF);
	}

	private MultiBufferSource tinted(MultiBufferSource buffers) {
		int c = tint;
		boolean keep = stealth;
		return type -> new Tinted(buffers.getBuffer(type), c, keep);
	}

	@Override
	protected RenderType getRenderType(IronManHoloDecoyEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
		return RenderType.entityTranslucentEmissive(getTextureLocation(entity));
	}

	@Override
	public ResourceLocation getTextureLocation(IronManHoloDecoyEntity entity) {
		if (entity.style() == IronManHoloDecoyEntity.STYLE_STEALTH) {
			return MK5_SUIT;
		}
		if (entity.style() == IronManHoloDecoyEntity.STYLE_CENTURION) {
			return MK7_SUIT;
		}
		if (entity.style() == IronManHoloDecoyEntity.STYLE_ERA3) {
			return ResourceLocation.fromNamespaceAndPath("projecthero", "textures/armor/"
					+ com.projecthero.mod.ironman.suit.EraThree.look(com.projecthero.mod.ironman.suit.EraThree.WRAITH) + ".png"); // v0.18.11
		}
		if (entity.style() == IronManHoloDecoyEntity.STYLE_ENDO_SYM) {
			return ENDO_SYM_SUIT;
		}
		if (entity.style() == IronManHoloDecoyEntity.STYLE_MK2) {
			return MK2_SUIT;
		}
		return skinOf(entity).texture();
	}

	@Override
	protected boolean shouldShowName(IronManHoloDecoyEntity entity) {
		return false;
	}

	/** A vertex sink that washes every vertex toward a gold tint (keeping a little of the skin's own shading) and sets its alpha. */
	private static final class Tinted implements VertexConsumer {
		private final VertexConsumer to;
		private final int a, r, g, b;
		/** v0.17.7 (user) Mk V: keep the texture's own (dark) shading, only cast toward the tint, instead of the gold wash. */
		private final boolean keep;

		Tinted(VertexConsumer to, int argb, boolean keep) {
			this.to = to;
			this.keep = keep;
			this.a = (argb >>> 24) & 255;
			this.r = (argb >> 16) & 255;
			this.g = (argb >> 8) & 255;
			this.b = argb & 255;
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			to.addVertex(x, y, z);
			return this;
		}

		@Override
		public VertexConsumer setColor(int red, int green, int blue, int alpha) {
			if (keep) {
				to.setColor(Math.min(255, red * 150 / 255 + r * 105 / 255), Math.min(255, green * 150 / 255 + g * 105 / 255),
						Math.min(255, blue * 150 / 255 + b * 105 / 255), alpha * a / 255);
				return this;
			}
			// the skin's texels are multiplied by the vertex colour: push it gold, a little of the original shade kept
			int rr = (red * 60 / 255 + 195) * r / 255;
			int gg = (green * 60 / 255 + 195) * g / 255;
			int bb = (blue * 60 / 255 + 195) * b / 255;
			to.setColor(Math.min(255, rr), Math.min(255, gg), Math.min(255, bb), alpha * a / 255);
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			to.setUv(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			to.setUv1(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			to.setUv2(u, v);
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			to.setNormal(x, y, z);
			return this;
		}
	}
}
