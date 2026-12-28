package com.projecthero.mod.client.incursion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.incursion.entity.WitchHexEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the crystal somebody is frozen in, the chain between two, the walls of the Vault and the hands out of the ground. */
public final class WitchHexRenderer extends EntityRenderer<WitchHexEntity> {
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final float[] GLASS = { .03f, .34f, .12f }, EDGE = { .5f, 1.2f, .62f }, BONE = { .3f, .42f, .62f };
	private final Hex hex = new Hex();

	public WitchHexRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
	}

	@Override
	public ResourceLocation getTextureLocation(WitchHexEntity e) {
		return GateScene.DOOM;
	}

	@Override
	public void render(WitchHexEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		var cam = entityRenderDispatcher.camera;
		float t = e.tickCount + partial, secs = t / 20;
		Vec3 at = e.getPosition(partial);
		hex.begin(at, cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), secs);
		switch (e.kind()) {
			case WitchHexEntity.CRYSTAL -> {
				float g = Hex.out(Hex.clamp(t / 6)), left = 1 - Hex.clamp((t - e.life() + 40) / 40);
				crystal(at, 0, .78f, 2.35f * g, 6, e.getId(), .34f, .8f + .2f * Mth.sin(secs * (left < 1 ? 22 : 3)));
				for (int i = 0; i < 4; i++) { // smaller ones at its foot
					double a = i * 1.571 + .5;
					crystal(at.add(Math.cos(a) * .72, 0, Math.sin(a) * .72), .25f, .2f, (.7f + .3f * Hex.hash(i, 2, 8)) * g, 5, i + 3, .5f, .8f);
				}
				cracks(at, .8f, 2.2f, e.cracks(), e.getId());
			}
			case WitchHexEntity.WALL -> {
				float g = Hex.out(Hex.clamp(t / 9));
				double a = (e.getYRot() + 90) * Mth.DEG_TO_RAD;
				Vec3 side = new Vec3(-Math.sin(a), 0, Math.cos(a));
				for (int i = -1; i <= 1; i++) {
					crystal(at.add(side.scale(i * .68)), .04f * i, .5f, (i == 0 ? 3.3f : 2.7f) * g, 6, e.getId() * 3 + i, .42f, .8f);
				}
				if (e.lit()) { // her light walks up and down in this one
					Vec3 l = at.add(0, 1.4 + .6 * Mth.sin(secs * 1.8f), 0);
					hex.glow(l, .5f, Hex.GREEN.hot(), 1.8f, g);
					hex.glow(l, 1.5f, Hex.GREEN.mid(), .8f, g);
				}
				cracks(at, 1, 2.8f, e.cracks(), e.getId());
			}
			case WitchHexEntity.CHAIN -> chain(e, at, partial, t);
			default -> grave(at, t, secs);
		}
		hex.flush(stack, buffers);
	}

	/** A six-sided splinter with bright edges and a point. */
	private void crystal(Vec3 at, float lean, float r, float h, int n, int seed, float body, float edge) {
		if (h < .05f) {
			return;
		}
		Vec3 tip = at.add(lean, h, lean * .6);
		Vec3 pl = null, ph = null;
		double turn = Hex.hash(seed, 4, 4) * 6.28;
		for (int i = 0; i <= n; i++) {
			double a = turn + i * Math.PI * 2 / n;
			float rr = r * (.88f + .2f * Hex.hash(i % n, seed, 7)), hh = h * (.7f + .14f * Hex.hash(i % n, seed, 9));
			Vec3 l = at.add(Math.cos(a) * rr, 0, Math.sin(a) * rr), u = at.add(Math.cos(a) * rr * .86 + lean * .7, hh, Math.sin(a) * rr * .86);
			if (pl != null) {
				hex.paint(pl, l, u, ph, GLASS, body, body, body * .8f, body * .8f);
				hex.paint(ph, u, tip, tip, GLASS, body, body, body, body);
				float shine = i % 2 == 0 ? .22f : .08f;
				hex.light(pl, l, u, ph, Hex.GREEN.mid(), 1, shine * .4f, shine * .4f, shine, shine);
			}
			line(l, u, .02f, edge);
			line(u, tip, .018f, edge);
			if (pl != null) {
				line(ph, u, .012f, edge * .7f);
			}
			pl = l;
			ph = u;
		}
	}

	private void line(Vec3 a, Vec3 b, float w, float k) {
		hex.ribbon(new Vec3[] { a, b }, 2, u -> w, EDGE, .8f, u -> k * .7f);
	}

	private void cracks(Vec3 at, float r, float h, int n, int seed) {
		for (int i = 0; i < n; i++) {
			double a = Hex.hash(i, seed, 1) * 6.28;
			Vec3 p = at.add(Math.cos(a) * r, h * (.15 + .7 * Hex.hash(i, seed, 2)), Math.sin(a) * r);
			double b = a + .5 * (Hex.hash(i, seed, 3) - .5);
			hex.bolt(p, at.add(Math.cos(b) * r, p.y - at.y + (Hex.hash(i, seed, 4) - .5) * 1.2, Math.sin(b) * r), .02f, .25f, Hex.GREEN, 1, i + seed, 6);
		}
	}

	private void chain(WitchHexEntity e, Vec3 at, float partial, float t) {
		Entity a = e.level().getEntity(e.a()), b = e.b() < 0 ? null : e.level().getEntity(e.b());
		if (a == null || e.b() >= 0 && b == null) {
			return;
		}
		float g = Hex.out(Hex.clamp(t / 8)) * (1 - Hex.smooth(e.life() - 6, e.life(), t));
		Vec3 p = a.getPosition(partial).add(0, a.getBbHeight() * .5, 0), q = b == null ? at.add(0, .5, 0) : b.getPosition(partial).add(0, b.getBbHeight() * .5, 0);
		if (b == null) {
			crystal(at, .05f, .42f, .85f * g, 6, 5, .6f, 1);
			cracks(at, .4f, .8f, e.cracks(), 3);
		}
		double d = p.distanceTo(q);
		float tight = Hex.smooth((float) WitchHexEntity.LEASH - 2, (float) WitchHexEntity.LEASH, (float) d);
		int n = Math.max(4, (int) (d / .34));
		Vec3 way = q.subtract(p).normalize(), side = way.cross(UP).normalize(), up = side.cross(way);
		for (int i = 0; i < n * g; i++) { // links, one flat, one upright
			double u = (i + .5) / n, sag = (1 - tight) * .9 * 4 * u * (1 - u);
			Vec3 c = p.lerp(q, u).add(0, -sag, 0), s = (i % 2 == 0 ? side : up).scale(.085), l = way.scale(.2);
			Vec3[] k = { c.subtract(l), c.subtract(l.scale(.5)).add(s), c.add(l.scale(.5)).add(s), c.add(l), c.add(l.scale(.5)).subtract(s), c.subtract(l.scale(.5)).subtract(s), c.subtract(l) };
			hex.ribbon(k, 7, x -> .035f, Hex.mix(Hex.GREEN.mid(), new float[] { 1.2f, .25f, .15f }, tight), 1, x -> 1);
		}
		for (Entity o : new Entity[] { a, b }) {
			if (o != null) {
				hex.shock(o.getPosition(partial).add(0, o.getBbHeight() * .5, 0), UP, .42f, .08f, Hex.GREEN.hot(), g);
			}
		}
	}

	/** Fingers of the dead round the circle: they reach up, shut over the middle, and sink again. */
	private void grave(Vec3 at, float t, float secs) {
		float c = WitchHexEntity.CLOSES, r = (float) WitchHexEntity.GRAVE_RADIUS, up = Hex.smooth(0, 10, t) * (1 - Hex.smooth(WitchHexEntity.GRAVE_LIFE - 14, WitchHexEntity.GRAVE_LIFE - 1, t)), shut = Hex.smooth(c - 4, c, t);
		Vec3 g = at.add(0, .06, 0);
		float sign = 1 - Hex.smooth(c, c + 6, t);
		hex.sign(g, r, .14f, Hex.BLUE, up * (.4f + .6f * sign));
		hex.sign(g, r * Hex.clamp(t / c), .07f, Hex.BLUE, sign);
		hex.groundFog(at, r, 22, .5f * up, .4f, .8f, new float[] { .03f, .06f, .16f });
		int hands = 9;
		for (int i = 0; i < hands; i++) {
			double a = i * Math.PI * 2 / hands + .3 * Hex.hash(i, 1, 2), d = r * (i % 3 == 0 ? .45 : .85);
			Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), side = new Vec3(-out.z, 0, out.x), foot = at.add(out.scale(d)).add(0, -1.1 * (1 - up), 0);
			double h = 1 + .25 * Hex.hash(i, 5, 2);
			Vec3 wrist = foot.add(0, h * (1 - .3 * shut), 0).subtract(out.scale(.55 * shut * d)).add(side.scale(.08 * Mth.sin(secs * 4 + i)));
			limb(foot, wrist, .1f);
			for (int f = -2; f <= 2; f++) {
				Vec3 k = wrist.add(side.scale(f * .09)).add(0, .2 * (1 - shut) + .04, 0).subtract(out.scale(.14 * shut)), tip = k.add(side.scale(f * .03)).add(0, .2 * (1 - shut) - .16 * shut, 0).subtract(out.scale(.05 + .16 * shut));
				limb(wrist, k, .035f);
				limb(k, tip, .028f);
			}
		}
		hex.flakesUp((i, x, y, z) -> g.add(Math.cos(x * 6.28) * r * z, 0, Math.sin(x * 6.28) * r * z), Math.round(30 * up), 1.2f, .05f, new Vec3(0, 1, 0), 0, 99, Hex.BLUE);
	}

	/** Bone: covered from two sides, with a little light on it. */
	private void limb(Vec3 a, Vec3 b, float w) {
		Vec3 d = b.subtract(a), s = d.cross(UP);
		s = s.lengthSqr() < 1e-5 ? new Vec3(1, 0, 0) : s.normalize();
		Vec3 q = d.normalize().cross(s).scale(w);
		s = s.scale(w);
		for (Vec3 o : new Vec3[] { s, q }) {
			hex.paint(a.subtract(o), a.add(o), b.add(o), b.subtract(o), BONE, .95f, .95f, .95f, .95f);
		}
		hex.ribbon(new Vec3[] { a, b }, 2, u -> w * 1.8f, Hex.BLUE.mid(), .35f, u -> .5f);
	}
}
