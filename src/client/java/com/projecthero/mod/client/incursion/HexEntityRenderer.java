package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.Hex.clamp;
import static com.projecthero.mod.client.incursion.Hex.inOut;
import static com.projecthero.mod.client.incursion.Hex.out;
import static com.projecthero.mod.client.incursion.Hex.smooth;
import static com.projecthero.mod.incursion.entity.HexEntity.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.incursion.entity.HexEntity;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: Doom's magic where it stands by itself: portals, the Dark Cloud, the Rot. */
public final class HexEntityRenderer extends EntityRenderer<HexEntity> {
	private static final Vec3 UP = new Vec3(0, 1, 0), SOUTH = new Vec3(0, 0, 1), EAST = new Vec3(1, 0, 0);
	private static final float[] INK = { .02f, .035f, .028f }, CLOUD_FOG = { .05f, .08f, .065f };
	private final Hex hex = new Hex();

	public HexEntityRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
	}

	@Override
	public ResourceLocation getTextureLocation(HexEntity e) {
		return GateScene.DOOM;
	}

	@Override
	public void render(HexEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		Camera cam = entityRenderDispatcher.camera;
		float t = e.tickCount + partial, secs = t / 20, end = e.life(), r = e.size(), shut = 1 - smooth(end - 10, end - 1, t);
		Vec3 at = e.getPosition(partial);
		Hex h = hex;
		h.begin(at, cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), secs);
		switch (e.kind()) {
			case GATE, DOOR -> {
				float g = out(clamp(t / OPENS)) * shut;
				Vec3 n = Vec3.directionFromRotation(0, e.getYRot()), right = new Vec3(-n.z, 0, n.x), c = at.add(0, r, 0);
				h.portal(c, n, right, r * g, true, secs * 1.7f, .05f + .12f * (1 - g), 0, 0);
				h.spiral(c, n, right, r * g, inOut(t, 0, 4, OPENS, OPENS + 10) * .4f, secs * 4, Hex.GREEN);
				h.flakesUp((i, a, b, z) -> c.add(right.scale(Mth.cos(a * 6.28f) * r * g)).add(0, Mth.sin(a * 6.28f) * r * g, 0).add(n.scale(z * .3)), e.kind() == GATE ? 30 : 14, 1.6f, .05f, new Vec3(.1, .8, .1), 0, 99, Hex.GREEN);
			}
			case HOLE, FLOOR -> {
				float wait = e.kind() == HOLE ? HOLE_OPENS : 6, g = smooth(wait - 4, wait, t) * shut;
				Vec3 c = at.add(0, .06, 0);
				if (e.kind() == HOLE && t < wait + 4) { // step off it
					float k = smooth(0, 4, t);
					h.sign(c, r, .12f, Hex.GREEN, k);
					h.sign(c, r * (1 - clamp(t / wait)) + .05f, .08f, Hex.GREEN, k);
					h.flakesUp((i, a, b, z) -> c.add(Mth.cos(a * 6.28f) * r, b * .1, Mth.sin(a * 6.28f) * r), 30, .9f, .05f, new Vec3(0, 1.4, 0), 0, 99, Hex.GREEN);
				}
				h.portal(c, UP, EAST, SOUTH, r * g, true, secs * 2.2f, .06f, 0, 0);
			}
			case MARK -> { // full when the second ring reaches the first
				Hex.Ink ink = switch (e.tint()) {
					case 0x9A30FF -> Hex.VIOLET;
					case 0xFFC03A, 0xFFB020 -> Hex.GOLD;
					case 0xFF3A2A -> Hex.SCARLET;
					default -> Hex.GREEN;
				};
				float k = smooth(0, 4, t) * (1 - smooth(end - 3, end, t));
				Vec3 c = at.add(0, .07, 0);
				h.sign(c, r, .16f, ink, k);
				h.sign(c, r * clamp(t / end), .09f, ink, k);
				h.flakesUp((i, a, b, z) -> c.add(Mth.cos(a * 6.28f) * r, b * .1, Mth.sin(a * 6.28f) * r), Math.round(12 * r), .9f, .06f, new Vec3(0, 1.6, 0), 0, 99, ink);
			}
			case CLOUD -> cloud(h, at, t, secs, r, shut);
			default -> rot(h, e, at, t, secs, r, shut);
		}
		h.flush(stack, buffers);
	}

	private static void cloud(Hex h, Vec3 at, float t, float secs, float r, float shut) {
		float in = smooth(0, CLOUD_CLOSES, t), k = in * shut;
		h.sign(at.add(0, .08, 0), r, .16f, Hex.GREEN, (.5f + .5f * (1 - in)) * shut);
		int n = 110;
		for (int i = 0; i < n; i++) { // it closes in from the edge
			float a = i * 2.399f + secs * (.25f + .2f * Hex.hash(i, 1, 9)), d = r * Mth.sqrt(Hex.hash(i, 2, 9)), from = r * 1.5f, q = Mth.lerp(in, from, d), y = .2f + 3.2f * Hex.hash(i, 3, 9) * (1 - .4f * d / r) + .15f * Mth.sin(secs * 1.3f + i);
			h.puff(at.add(Mth.cos(a) * q, y, Mth.sin(a) * q), .9f + .8f * Hex.hash(i, 4, 9), i % 3 == 0 ? CLOUD_FOG : INK, .5f * k);
		}
		h.groundFog(at, r * 1.1f, 40, .35f * k, .5f, 1.4f, CLOUD_FOG);
		float beat = .8f + .2f * Mth.sin(secs * 9);
		Vec3 c = at.add(0, .75, 0);
		h.glow(c, 1.9f * beat * k, Hex.GREEN.mid(), 1, k);
		h.glow(c, .8f * beat * k, Hex.GREEN.hot(), 1.6f, k);
		h.flame(c, .35f, k, .8f, 20, 5, 16, 5, Hex.GREEN);
		for (int i = 0; i < 4; i++) {
			if (Hex.hash(i, (int) (secs * 8), 7) < .3f * k) {
				float a = Hex.hash(i, (int) (secs * 8), 8) * 6.28f;
				h.bolt(c, at.add(Mth.cos(a) * r * .8, 1 + 2 * Hex.hash(i, (int) (secs * 8), 6), Mth.sin(a) * r * .8), .02f, .5f, Hex.GREEN, .8f, i, 9);
			}
		}
	}

	private static void rot(Hex h, HexEntity e, Vec3 at, float t, float secs, float r, float shut) {
		float grow = smooth(0, ROT_EATS - 4, t), eaten = smooth(ROT_EATS - 2, ROT_EATS + 4, t);
		Vec3 g = at.add(0, .05, 0);
		h.sign(g, r, .14f, Hex.GREEN, shut * (1 - .6f * eaten));
		for (int i = 0; i < 16; i++) { // it spreads through the floor before the floor goes
			double a = i * .3927 + .2, d = r * (.7 + .3 * Hex.hash(i, 1, 3));
			h.vein(g, g.add(Math.cos(a) * d, 0, Math.sin(a) * d), grow, i, .05f * (1 - eaten) + .005f, .25f, UP, Hex.GREEN);
		}
		int fires = 10;
		for (int i = 0; i < fires; i++) {
			double a = i * Math.PI * 2 / fires + .3 * Math.sin(secs + i);
			h.flame(at.add(Math.cos(a) * r * .95 * grow, .05, Math.sin(a) * r * .95 * grow), .28f, grow * shut, .8f, 14, 2, 6, i, Hex.GREEN);
		}
		if (eaten > 0) {
			h.groundFog(at.add(0, -1.6, 0), r * .8f, 26, .5f * eaten * shut, .5f, 1.1f, CLOUD_FOG);
			h.glow(at.add(0, -1.8, 0), r, Hex.GREEN.mid(), .3f, eaten * shut);
		}
		h.flakesUp((i, a, b, z) -> at.add(Math.cos(a * 6.28) * r * Math.sqrt(z), eaten > .5f ? -1 : 0, Math.sin(a * 6.28) * r * Math.sqrt(z)), Math.round(20 + 80 * inOut(t, ROT_EATS - 6, ROT_EATS, ROT_EATS + 14, ROT_EATS + 40)), 2, .1f,
				new Vec3(.2, 1.3, .1), 0, 99, Hex.GREEN);
	}
}
