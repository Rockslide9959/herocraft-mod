package com.projecthero.mod.client.space.rocket;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.2: a puff of rocket smoke or dust: swells, slows, thins out, and clears away from the camera so it never hides the shot. */
final class RocketPuff extends TextureSheetParticle {
	private final float start, end, thick;

	private RocketPuff(ClientLevel level, int rgb, float size, int life, double x, double y, double z, double vx, double vy, double vz) {
		super(level, x, y, z);
		float shade = 0.82f + random.nextFloat() * 0.18f;
		setColor((rgb >> 16 & 255) / 255f * shade, (rgb >> 8 & 255) / 255f * shade, (rgb & 255) / 255f * shade);
		setSprite(((TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES)).getSprite(ResourceLocation.fromNamespaceAndPath("projecthero_rocket", "puff_" + random.nextInt(4))));
		xd = vx;
		yd = vy;
		zd = vz;
		friction = 0.93f;
		gravity = 0;
		hasPhysics = false;
		lifetime = life;
		start = size * 0.35f;
		end = size;
		thick = 0.5f + random.nextFloat() * 0.25f;
	}

	static void add(Minecraft mc, int rgb, float size, int life, double x, double y, double z, double vx, double vy, double vz) {
		mc.particleEngine.add(new RocketPuff(mc.level, rgb, size, life, x, y, z, vx, vy, vz));
	}

	@Override
	public float getQuadSize(float pt) {
		float k = Mth.clamp((age + pt) / lifetime, 0, 1);
		return Mth.lerp(1 - (1 - k) * (1 - k), start, end);
	}

	@Override
	public void render(VertexConsumer v, Camera cam, float pt) {
		float k = Mth.clamp((age + pt) / lifetime, 0, 1);
		double d = Math.sqrt(cam.getPosition().distanceToSqr(x, y, z));
		alpha = thick * Math.min(1, (1 - k) * 1.8f) * (float) Mth.clamp((d - 4) / 5, 0, 1);
		if (alpha > 0.02f) {
			super.render(v, cam, pt);
		}
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}
}
