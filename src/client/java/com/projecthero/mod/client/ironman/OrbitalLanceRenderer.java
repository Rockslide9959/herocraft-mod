package com.projecthero.mod.client.ironman;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.ironman.ability.era1.EraThreeStarbound;
import com.projecthero.mod.ironman.entity.OrbitalLanceEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** v0.18.11: the Mk XIII Starbound's Orbital Lance: a white core in two blue shells, falling out of the sky, with a burning disc at its foot. */
public class OrbitalLanceRenderer extends EntityRenderer<OrbitalLanceEntity> {
	private static final int SIDES = 16;

	public OrbitalLanceRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		this.shadowRadius = 0f;
	}

	@Override
	public void render(OrbitalLanceEntity lance, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		Entity owner = lance.level().getEntity(lance.ownerEntityId());
		if (owner != null && BeamClashClient.hides(owner)) {
			return; // locked in a clash: the clash draws it
		}
		float age = lance.tickCount + partialTick;
		float in = Mth.clamp(age / 6f, 0f, 1f), out = Mth.clamp((EraThreeStarbound.LANCE_TICKS - age) / 8f, 0f, 1f);
		float width = in * out;
		if (width <= 0f) {
			return;
		}
		float r = (float) EraThreeStarbound.LANCE_RADIUS, h = (float) OrbitalLanceEntity.HEIGHT;
		float pulse = 1f + 0.05f * Mth.sin(age * 1.3f);
		VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
		Matrix4f m = pose.last().pose();
		tube(vc, m, r * 0.95f * width * pulse, h, 0x4A7CFF, 0.16f, age * 0.05f);
		tube(vc, m, r * 0.62f * width, h, 0x8FC0FF, 0.30f, -age * 0.08f);
		tube(vc, m, r * 0.30f * width * pulse, h, 0xFFFFFF, 0.75f, age * 0.12f);
		// the disc it burns on the ground
		for (int i = 0; i < SIDES; i++) {
			float a = i * Mth.TWO_PI / SIDES, b = (i + 1) * Mth.TWO_PI / SIDES, d = r * width;
			for (int side = 0; side < 2; side++) {
				float p = side == 0 ? a : b, q = side == 0 ? b : a;
				put(vc, m, 0, 0.08f, 0, 0xFFFFFF, 0.6f);
				put(vc, m, 0, 0.08f, 0, 0xFFFFFF, 0.6f);
				put(vc, m, Mth.cos(p) * d, 0.08f, Mth.sin(p) * d, 0x4A7CFF, 0.15f);
				put(vc, m, Mth.cos(q) * d, 0.08f, Mth.sin(q) * d, 0x4A7CFF, 0.15f);
			}
		}
	}

	private static void tube(VertexConsumer vc, Matrix4f m, float r, float h, int rgb, float alpha, float turn) {
		for (int i = 0; i < SIDES; i++) {
			float a = turn + i * Mth.TWO_PI / SIDES, b = turn + (i + 1) * Mth.TWO_PI / SIDES;
			float x0 = Mth.cos(a) * r, z0 = Mth.sin(a) * r, x1 = Mth.cos(b) * r, z1 = Mth.sin(b) * r;
			put(vc, m, x0, 0, z0, rgb, alpha);
			put(vc, m, x1, 0, z1, rgb, alpha);
			put(vc, m, x1, h, z1, rgb, 0f);
			put(vc, m, x0, h, z0, rgb, 0f);
		}
	}

	private static void put(VertexConsumer vc, Matrix4f m, float x, float y, float z, int rgb, float alpha) {
		vc.addVertex(m, x, y, z).setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
	}

	@Override
	public ResourceLocation getTextureLocation(OrbitalLanceEntity lance) {
		return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
	}
}
