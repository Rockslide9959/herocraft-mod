package com.projecthero.mod.client.ironman.nano;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.endosym.EndoSymClip;
import com.projecthero.mod.ironman.endosym.EndoSymEntity;
import com.projecthero.mod.ironman.endosym.EndoSymPath;
import com.projecthero.mod.ironman.endosym.EndoSymSuit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XVIII: the living suit out in the world, as in the approved films. Standing guard it is the armour, breathing, with a few small tendrils; on its
 * way it is that armour pulled out into a mass of 34 slices and tendrils along the way it came, thin wherever there is a block round
 * it; forming up it rises out of a puddle, feet first. Its pictures (a few steps each) are painted once and shared by every one of them.
 */
public final class EndoSymRenderer extends EntityRenderer<EndoSymEntity> {
	private static final double PX = .9375 / 16;
	/** The pictures: running metal; rising out of a puddle; done, and the double's; and running metal clearing up into the suit, from the feet. */
	private static final int LIVE = 8, FORM = 24, WIDE = 128, CLEAR = 12, CLEARS = LIVE + FORM + 2;
	static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");
	private static final DynamicTexture[] PAINTED = new DynamicTexture[CLEARS + CLEAR];
	private static final int TENDRILS = 14, KNOTS = 8;

	/** Two pixels of the armour: which part, which rows, and how far behind the head it flies (0..1). */
	private record Slice(NanoRig.Part part, int row, double y, double behind, int id) {
	}

	private static final List<Slice> SLICES = new ArrayList<>();
	private static final EndoFlow.Whip[] IDLE = new EndoFlow.Whip[7];

	static {
		for (NanoRig.Part p : NanoRig.PARTS) {
			for (int i = 0; i < p.h() / 2; i++) {
				double behind = p.id() == NanoRig.HEAD ? i * .03 : p.id() == NanoRig.BODY ? .14 + i * .055 : p.id() <= NanoRig.LARM ? .2 + i * .085 : .5 + i * .085;
				SLICES.add(new Slice(p, i * 2, p.cy() + p.h() / 2.0 - 1 - i * 2, behind, SLICES.size()));
			}
		}
		for (int i = 0; i < IDLE.length; i++) {
			int s = i % 2 == 0 ? 1 : -1;
			IDLE[i] = new EndoFlow.Whip(NanoRig.BODY, s * (i < 4 ? 7.6 : 3.9), i < 4 ? 22 - i * 2.4 : 6 - (i - 4) * 1.5, i % 3 - 1, new double[] { s, .3, i % 3 - 1 },
					new double[] { -s * .4, 1, .5 }, 0, 0, 4 + i % 3 * 1.6, 3.2, .26, i, i % 5 == 0);
		}
	}

	static final double[][] line = new double[17][3];

	public EndoSymRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = .4f;
	}

	static void forget() {
		for (int i = 0; i < PAINTED.length; i++) {
			if (PAINTED[i] != null) {
				Minecraft.getInstance().getTextureManager().release(id(i));
				PAINTED[i] = null;
			}
		}
	}

	private static ResourceLocation id(int i) {
		return ProjectHeroMod.id("endo_sym/body_" + i);
	}

	@Override
	public ResourceLocation getTextureLocation(EndoSymEntity e) {
		return NanoLook.of(EndoSymSuit.SUIT).texture;
	}

	@Override
	public void render(EndoSymEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		double age = e.tickCount - e.began + partial;
		PoseStack.Pose at = pose.last();
		switch (e.state()) {
			case EndoSymEntity.FLY, EndoSymEntity.POUR -> flying(e, partial, age, at, buffers, light);
			case EndoSymEntity.FORM -> {
				double k = NanoRig.cl(age / Math.max(1, e.span()));
				standing(e, yaw, 1 + (int) Math.min(FORM - 1, k * FORM), at, buffers, light, partial, 1);
				puddle(at, buffers, light, (1 - NanoRig.sm((k - .5) / .5)) * NanoRig.sm(k / .15) * 11, e.tickCount + partial);
				stream(e, k, partial, at, buffers, light);
			}
			case EndoSymEntity.LEAVE -> leaving(e, partial, NanoRig.cl(age / Math.max(1, e.span())), at, buffers, light);
			case EndoSymEntity.CLIMB -> climbing(e, partial, age, at, buffers, light);
			case EndoSymEntity.LOOK -> standing(e, yaw, 0, at, buffers, light, partial, 0);
			case EndoSymEntity.PUDDLE -> puddle(at, buffers, light, 9 + Math.sin(age * .06), e.tickCount + partial);
			default -> standing(e, yaw, 0, at, buffers, light, partial, 0);
		}
		super.render(e, yaw, partial, pose, buffers, light);
	}

	// ---------------------------------------------------------------- standing

	private void standing(EndoSymEntity e, float yaw, int step, PoseStack.Pose at, MultiBufferSource buffers, int light, float partial, int forming) {
		boolean silver = e instanceof com.projecthero.mod.ironman.endosym.EndoSymDouble;
		int frame = step > 0 ? LIVE + step - 1 : silver ? LIVE + FORM + 1 : LIVE + FORM;
		double clear = step == 0 && !silver && e.settling ? (e.tickCount - e.began + partial) / CLEAR : 1;
		if (clear < 1) {
			frame = CLEARS + (int) (clear * CLEAR);
		}
		if (!ready(frame)) {
			return;
		}
		double a = Math.toRadians(yaw), t = (e.tickCount + partial) / 20.0;
		Vec3 right = new Vec3(-Math.cos(a), 0, -Math.sin(a)), up = new Vec3(0, 1, 0), back = new Vec3(Math.sin(a), 0, -Math.cos(a)), rightH = right, backH = back;
		if (e.state() == EndoSymEntity.LOOK && e.level().getEntity(e.ownerEntityId()) instanceof Player p) { // the head finds them first, the body follows
			double k = NanoRig.sm((e.tickCount - e.began + partial - 2) / 9), turn = Mth.clamp(Mth.wrapDegrees(e.towards(p.getPosition(partial)) - yaw), -80, 80) * k, h = Math.toRadians(yaw + turn);
			rightH = new Vec3(-Math.cos(h), 0, -Math.sin(h));
			backH = new Vec3(Math.sin(h), 0, -Math.cos(h));
		}
		VertexConsumer to = buffers.getBuffer(RenderType.entityCutoutNoCull(id(frame)));
		double breath = .03 + Math.sin(t * 1.9) * .03; // (both layers as far out as on a wearer, so it is the same suit on and off)
		for (int layer = 0; layer < 2; layer++) {
			for (NanoRig.Part p : NanoRig.PARTS) {
				boolean head = p.id() == NanoRig.HEAD;
				Vec3 rx = head ? rightH : right, bz = head ? backH : back;
				double out = (layer == 0 ? .05 : p.outer()) + (p.id() == NanoRig.BODY ? breath : 0);
				double lean = p.id() == NanoRig.RARM ? .9 : p.id() == NanoRig.LARM ? -.9 : 0;
				for (int f = 0; f < 6; f++) {
					Vec3 n = normal(f, rx, up, bz);
					for (int i = 0; i < 4; i++) {
						int u = i == 1 || i == 2 ? p.fw(f) : 0, v = i >= 2 ? p.fh(f) : 0;
						double[] q = NanoRig.pos(p, f, u, v, out);
						double swing = lean * (p.py() - q[1]) / 10;
						put(to, at, rx.scale((q[0] + swing) * PX).add(0, q[1] * PX, 0).add(bz.scale(q[2] * PX)), -1, (p.texU(f, layer == 1) + u) / 64f, (p.texV(f, layer == 1) + v) / 64f, light, n);
					}
				}
			}
		}
		double lit = NanoRig.sm((clear - .7) / .3);
		if (forming == 0 && lit > 0) {
			int lamps = com.projecthero.mod.client.ironman.endosym.EndoTint.mix(0xFF6E747C, silver || e.targetEntityId() >= 0 ? 0xFFFF2A20 : com.projecthero.mod.client.ironman.endosym.EndoTint.CALM, (float) lit);
			for (int pass = 0; pass < 2; pass++) // painted in their colour first, then the glow on top
			for (NanoRig.Part p : NanoRig.PARTS) {
				VertexConsumer glow = buffers.getBuffer(pass == 0 ? RenderType.entityCutoutNoCull(NanoLook.of(EndoSymSuit.SUIT).glow) : com.projecthero.mod.client.symbiote.SymbioteFxTypes.glowBothSides(NanoLook.of(EndoSymSuit.SUIT).glow));
				for (int layer = 0; layer < 2; layer++) {
					for (int f = 0; f < 4; f++) {
						for (int i = 0; i < 4; i++) {
							int u = i == 1 || i == 2 ? p.fw(f) : 0, v = i >= 2 ? p.fh(f) : 0;
							double[] q = NanoRig.pos(p, f, u, v, (layer == 0 ? .05 : p.outer()) + .08 + pass * .04);
							Vec3 rx = p.id() == NanoRig.HEAD ? rightH : right, bz = p.id() == NanoRig.HEAD ? backH : back;
							double swing = (p.id() == NanoRig.RARM ? .9 : p.id() == NanoRig.LARM ? -.9 : 0) * (p.py() - q[1]) / 10;
							put(glow, at, rx.scale((q[0] + swing) * PX).add(0, q[1] * PX, 0).add(bz.scale(q[2] * PX)), pass == 0 ? lamps : com.projecthero.mod.client.ironman.endosym.EndoTint.mix(0xFF000000, lamps, .34f * (float) lit),
									(p.texU(f, layer == 1) + u) / 64f, (p.texV(f, layer == 1) + v) / 64f, LightTexture.FULL_BRIGHT, up);
						}
					}
				}
			}
		}
		if (far(e)) {
			return;
		}
		VertexConsumer metal = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		if (forming == 0) {
			for (int i = 0; i < IDLE.length; i++) {
				double g = .55 + .45 * Math.sin(t * .9 + i * 2.3);
				if (g > .15) {
					double[] w = EndoFlow.bend(IDLE[i], g, t * .7, KNOTS, line);
					for (int n = 0; n <= KNOTS; n++) {
						Vec3 v = right.scale(line[n][0] * PX).add(0, line[n][1] * PX, 0).add(back.scale(line[n][2] * PX));
						line[n][0] = v.x;
						line[n][1] = v.y;
						line[n][2] = v.z;
					}
					tube(metal, at, KNOTS, .26 * PX, .3, i % 5 == 0, light);
				}
			}
		}
		Entity hit = e.targetEntityId() < 0 ? null : e.level().getEntity(e.targetEntityId());
		if (hit != null) {
			Vec3 goal = hit.getPosition(partial).add(0, hit.getBbHeight() * .55, 0).subtract(e.getPosition(partial));
			for (int i = 0; i < 3; i++) {
				Vec3 from = right.scale((i - 1) * 6 * PX).add(0, (17 + i * 2) * PX, 0);
				curve(from, from.lerp(goal, .5).add(right.scale((i - 1) * .9)).add(0, .5 + .2 * i, 0), goal, 1, t);
				tube(metal, at, 16, .55 * PX, .35, i == 1, light);
			}
		}
	}

	private static boolean far(EndoSymEntity e) {
		return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(e.position()) > 40 * 40;
	}

	static Vec3 normal(int f, Vec3 x, Vec3 y, Vec3 z) {
		return switch (f) {
			case NanoRig.R -> x;
			case NanoRig.L -> x.reverse();
			case NanoRig.F -> z.reverse();
			case NanoRig.B -> z;
			case NanoRig.T -> y;
			default -> y.reverse();
		};
	}

	// ---------------------------------------------------------------- on its way

	/** The way it came, seen from where it is: the point {@code far} blocks back. */
	private static final class Way {
		final List<Vec3> points = new ArrayList<>();
		final List<Double> along = new ArrayList<>();

		Way(EndoSymEntity e, float partial, int ticks) {
			Vec3 here = e.getPosition(partial);
			points.add(Vec3.ZERO);
			along.add(0.0);
			int n = 0;
			for (Vec3 q : e.trail) {
				Vec3 v = q.subtract(here);
				if (n++ > ticks) {
					break;
				}
				double d = v.distanceTo(points.get(points.size() - 1));
				if (d > .04) {
					points.add(v);
					along.add(along.get(along.size() - 1) + d);
				}
			}
		}

		double length() {
			return along.get(along.size() - 1);
		}

		Vec3 at(double far) {
			if (points.size() < 2) {
				return points.get(0).add(0, -far * .3, 0);
			}
			int i = 1;
			while (i < points.size() - 1 && along.get(i) < far) {
				i++;
			}
			double a = along.get(i - 1), b = along.get(i);
			return points.get(i - 1).lerp(points.get(i), NanoRig.cl((far - a) / (b - a)));
		}
	}

	private void flying(EndoSymEntity e, float partial, double age, PoseStack.Pose at, MultiBufferSource buffers, int light) {
		double t = (e.tickCount + partial) / 20.0;
		boolean pour = e.state() == EndoSymEntity.POUR;
		int live = (int) (e.tickCount / 2) % LIVE;
		if (!ready(live)) {
			return;
		}
		Way way = new Way(e, partial, pour ? 24 : (int) age + 1);
		double pace = way.length() / Math.max(1, Math.min(24, pour ? 24 : age)), span = Mth.clamp(1.7 + pace * 2.4, 1.7, 6.5);
		double gone = pour ? NanoRig.sm(age / EndoSymEntity.POUR_TICKS) * 1.15 : 0, out = pour ? 1 : NanoRig.sm(age / 9);
		if (!pour && e.settling && age < 7) { // the metal runs over it from the head down as it lets go of its shape
			int n = CLEARS + CLEAR - 1 - (int) (age / 7 * CLEAR);
			live = ready(n) ? n : live;
		}
		double yaw = Math.toRadians(e.getYRot());
		Vec3 here = e.getPosition(partial), right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)), back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
		VertexConsumer to = buffers.getBuffer(RenderType.entityCutoutNoCull(id(live)));
		for (Slice s : SLICES) {
			double u = s.behind - gone;
			if (u < -.02) {
				continue;
			}
			double d = Math.max(0, u) * span, small = pour ? Mth.lerp(NanoRig.sm(u / .2), .3, 1) : 1;
			Vec3 c = way.at(Math.min(d, Math.max(way.length(), .01))), y = way.at(Math.max(0, d - .25)).subtract(way.at(d + .25));
			y = y.lengthSqr() < 1.0e-5 ? new Vec3(0, 1, 0) : y.normalize();
			Vec3 z = Math.abs(y.y) > .9 ? back : new Vec3(0, 1, 0);
			Vec3 x = y.cross(z.subtract(y.scale(z.dot(y))).normalize());
			z = x.cross(y);
			double thin = thin(e, here.add(c)), sway = Math.sin(t * 9 + s.y * .5 + s.id) * 1.5 * (1 - thin * .7), sp = (1 - .78 * thin) * .85 * small;
			c = c.add(x.scale((s.part.cx() * sp + sway * .6) * PX)).add(z.scale(Math.cos(t * 8 + s.id * 1.3) * 1.3 * (1 - thin * .6) * PX));
			double n = EraSurface.noise(s.id + 20, t * 4 + 20, 21), m = EraSurface.noise(s.id + 20, t * 4 + 20, 27);
			double hx = (s.part.w() / 2.0 + .3) * (.62 + .5 * n) * (1 - .68 * thin) * small, hz = (s.part.d() / 2.0 + .3) * (.7 + .6 * m) * (1 - .6 * thin) * small,
					hy = Mth.clamp(span / PX * .036 * (1 + thin * .9), 1.5, 4.2) * small;
			if (out < 1) { // it lets go of the shape it stood in
				Vec3 stood = right.scale(s.part.cx() * PX).add(0, s.y * PX, 0).add(back.scale(s.part.cz() * PX)).add(way.at(way.length()));
				c = stood.lerp(c, out);
				x = blend(right, x, out);
				y = blend(new Vec3(0, 1, 0), y, out);
				z = blend(back, z, out);
				hx = Mth.lerp(out, s.part.w() / 2.0 + .3, hx);
				hy = Mth.lerp(out, 1.02, hy);
				hz = Mth.lerp(out, s.part.d() / 2.0 + .3, hz);
			}
			slice(to, at, s, c, x.scale(hx * PX), y.scale(hy * PX), z.scale(hz * PX), light);
		}
		if (far(e)) {
			return;
		}
		VertexConsumer metal = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		for (int q = 0; q < TENDRILS; q++) {
			double start = NanoRig.hash(q, 1, 7, 7) * .75 - gone, len = .35 + NanoRig.hash(q, 3, 3, 3) * .5, r0 = 2.5 + NanoRig.hash(q, 4, 3, 1) * 4.5, a0 = NanoRig.hash(q, 2, 3, 9) * 6.28;
			if (start + len < 0 || way.length() < .3) {
				continue;
			}
			for (int i = 0; i <= KNOTS; i++) {
				double v = i / (double) KNOTS, d = Math.max(0, start + v * len) * span;
				Vec3 c = way.at(Math.min(d, way.length()));
				double r = r0 * (.35 + v * 1.25) * (1 - .8 * thin(e, here.add(c))) * out * PX, a = a0 + v * 2.4 + Math.sin(t * 5 + q) * .5;
				line[i][0] = c.x + Math.sin(a) * r * .8;
				line[i][1] = c.y + Math.cos(a) * r;
				line[i][2] = c.z + Math.sin(a + 1.7) * r;
			}
			tube(metal, at, KNOTS, .62 * PX * out, .3, q % 4 == 0, light);
		}
		Entity owner = e.level().getEntity(e.ownerEntityId());
		if (owner instanceof Player p) { // the first of it reaches out and takes hold
			Vec3 goal = EndoSymClip.at(p, e.touch()).subtract(p.position()).add(p.getPosition(partial)).subtract(here);
			double g = pour ? 1 - NanoRig.sm(age / 12) : NanoRig.sm((3.2 - goal.length()) / 2.2);
			for (int q = 0; g > .03 && q < 9; q++) {
				double a = q / 9.0 * 6.28;
				Vec3 hold = goal.add(Math.sin(a) * .28, Math.cos(a) * .32, Math.sin(a + 2) * .2), mid = goal.scale(.5).add(Math.sin(a) * .5, Math.cos(a) * .5, Math.cos(a + 1) * .4);
				curve(Vec3.ZERO, mid, hold, g, t);
				tube(metal, at, 16, .45 * PX, .35, q % 4 == 0, light);
			}
		}
	}

	// ---------------------------------------------------------------- over from somewhere, and up

	/** A smooth line through points, by the share of its length. */
	private static final class Line {
		final List<Vec3> at = new ArrayList<>();
		final List<Double> along = new ArrayList<>();

		Line(Vec3... p) {
			for (int i = 0; i < p.length - 1; i++) {
				Vec3 a = p[Math.max(0, i - 1)], b = p[i], c = p[i + 1], d = p[Math.min(p.length - 1, i + 2)];
				for (int j = 0; j < 12; j++) {
					double u = j / 12.0, uu = u * u, u3 = uu * u;
					add(b.scale(2).add(c.subtract(a).scale(u)).add(a.scale(2).subtract(b.scale(5)).add(c.scale(4)).subtract(d).scale(uu))
							.add(b.scale(3).subtract(a).subtract(c.scale(3)).add(d).scale(u3)).scale(.5));
				}
			}
			add(p[p.length - 1]);
		}

		private void add(Vec3 v) {
			along.add(at.isEmpty() ? 0.0 : along.get(along.size() - 1) + v.distanceTo(at.get(at.size() - 1)));
			at.add(v);
		}

		double length() {
			return along.get(along.size() - 1);
		}

		Vec3 at(double share) {
			double w = NanoRig.cl(share) * length();
			int i = 1;
			while (i < at.size() - 1 && along.get(i) < w) {
				i++;
			}
			double a = along.get(i - 1), b = along.get(i);
			return at.get(i - 1).lerp(at.get(i), b - a < 1.0e-6 ? 0 : NanoRig.cl((w - a) / (b - a)));
		}
	}

	/** The approved film of Sentry Mode, in its seconds: it let go of the wearer at {@link #TOUCH} and is all standing at {@link #STOOD}, which lies before that: the film runs backwards. */
	private static final double TOUCH = 1.15, STOOD = .35, FREE = 1.95;

	/** How far slice or tendril {@code behind} still is from where it stands, at the film's second {@code s}: 0 there, 1 where it comes from. */
	private static double away(double behind, double s) {
		double u = (s - STOOD - behind * .32) / (TOUCH - STOOD + behind * .3);
		return u <= 0 ? 0 : Math.pow(u, 1.35);
	}

	/** Off its wearer's arm: strands pull out of it, the mass gathers on them, lets go, flies over and stands up, feet first. Nothing is on the ground before it. */
	private void leaving(EndoSymEntity e, float partial, double k, PoseStack.Pose at, MultiBufferSource buffers, int light) {
		if (!(e.level().getEntity(e.ownerEntityId()) instanceof Player p)) {
			return;
		}
		double s = Mth.lerp(k, FREE, STOOD);
		Vec3 from = EndoSymClip.at(p, e.touch()).subtract(p.position()).add(p.getPosition(partial)).subtract(e.getPosition(partial)), stand = new Vec3(0, 20 * PX, 0);
		Line way = new Line(stand, stand.lerp(from, .1).add(0, 3 * PX, 0), stand.lerp(from, .58).add(0, 4.6 * PX, 0), from);
		mass(e, way, s, partial, at, buffers, light);
		double g = NanoRig.sm((s - .87) / .26) * (1 - NanoRig.sm((s - 1.5) / .45));
		if (g > .02 && !far(e)) { // the last of it lets go of him
			VertexConsumer metal = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
			Vec3 back = way.at(.9).subtract(from), out = back.lengthSqr() < 1.0e-6 ? new Vec3(0, 1, 0) : back.normalize();
			double t = (e.tickCount + partial) / 20.0;
			for (int q = 0; q < 9; q++) {
				double a = q / 9.0 * 6.28;
				Vec3 hold = from.add(Math.sin(a) * .23, Math.cos(a) * .23, Math.sin(a + 2) * .18), first = away(.05, s) < .97 ? way.at(away(.05, s)) : from.add(out.scale((3 + NanoRig.hash(q, 1, 1, 1) * 7) * PX)),
						mid = first.lerp(hold, .5).add(Math.sin(a) * .4, Math.cos(a) * .4, 0);
				curve(hold, mid, first, g, t);
				tube(metal, at, 16, .45 * PX, .5, q % 4 == 0, light);
			}
		}
	}

	/** Out of the machine that made it: tendrils feel over the edge first, then it pulls itself out in heaves, and stands up. */
	private void climbing(EndoSymEntity e, float partial, double age, PoseStack.Pose at, MultiBufferSource buffers, int light) {
		var state = e.level().getBlockState(e.bench());
		Vec3 here = e.getPosition(partial), desk = (state.is(com.projecthero.mod.ironman.IronManBlocks.STARK_FABRICATOR)
				? com.projecthero.mod.ironman.fabricator.StarkFabricatorBlock.deskCentre(state, e.bench()) : Vec3.upFromBottomCenterOf(e.bench(), .9)).subtract(here);
		double t = (e.tickCount + partial) / 20.0, k = NanoRig.cl((age - 20) / (e.span() - 22.0)), heave = NanoRig.cl(k + .028 * Math.sin(k * Math.PI * 8));
		Vec3 flat = new Vec3(desk.x, 0, desk.z), dir = flat.lengthSqr() < .01 ? new Vec3(1, 0, 0) : flat.normalize(), rim = dir.scale(Math.max(.2, flat.length() - .58)).add(0, desk.y, 0), side = new Vec3(-dir.z, 0, dir.x);
		Vec3 stand = new Vec3(0, 20 * PX, 0);
		if (k > 0) {
			mass(e, new Line(stand, stand.lerp(rim, .45).add(0, -.12, 0), rim.add(0, .2, 0), desk.add(0, .22, 0), desk.add(0, -.12, 0)), Mth.lerp(heave, 1.5, STOOD), partial, at, buffers, light);
		}
		if (far(e)) {
			return;
		}
		VertexConsumer metal = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		for (int q = 0; q < 9; q++) { // seven take hold of the edge, two stand up and look about
			double r = NanoRig.hash(q, 5, 2, 7), g = NanoRig.sm((age - q * 1.6) / 11) * (1 - NanoRig.sm((age - e.span() * .72 - q) / 10)), w = (q - 3) * .15;
			if (g < .03) {
				continue;
			}
			Vec3 root = desk.add(side.scale(w * .35)).add(0, -.06, 0);
			if (q < 7) {
				Vec3 edge = rim.add(side.scale(w)).add(0, .1 + .1 * r, 0), tip = rim.add(side.scale(w * 1.25)).subtract(dir.scale(.1)).add(0, -.2 - .3 * r, 0);
				curve(root, edge.scale(2).subtract(root.lerp(tip, .5)), tip, g, t);
			} else {
				Vec3 tip = desk.add(side.scale((q - 7.5) * .9 + .15 * Math.sin(t * 3 + q))).add(0, .75 + .1 * Math.sin(t * 4 + q), 0).subtract(dir.scale(.25 * Math.sin(t * 2.2 + q)));
				curve(root, desk.add(side.scale((q - 7.5) * .3)).add(0, .6, 0), tip, g, t);
			}
			tube(metal, at, 16, (.75 + .3 * r) * PX, .4, q % 3 == 0, light);
		}
	}

	/** All its slices at the film's second {@code s} on the way from the end of {@code way} to where it stands, and the tendrils that go before it. */
	private void mass(EndoSymEntity e, Line way, double s, float partial, PoseStack.Pose at, MultiBufferSource buffers, int light) {
		int live = (int) (e.tickCount / 2) % LIVE;
		if (!ready(live)) {
			return;
		}
		double t = (e.tickCount + partial) / 20.0, yaw = Math.toRadians(e.getViewYRot(partial)), tall = Mth.clamp(way.length() / PX * .062, 1.5, 3.6);
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)), up = new Vec3(0, 1, 0), back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
		VertexConsumer to = buffers.getBuffer(RenderType.entityCutoutNoCull(id(live)));
		for (Slice c : SLICES) {
			double u = away(c.behind, s);
			if (u >= 1.02) {
				continue;
			}
			double b = NanoRig.sm(u / .16), pour = 1 - NanoRig.sm((u - .9) / .12), small = Mth.lerp(pour, .25, 1);
			Vec3 stood = right.scale(c.part.cx() * PX).add(0, c.y * PX, 0).add(back.scale(c.part.cz() * PX)), q = stood, x = right, y = up, z = back;
			double hx = c.part.w() / 2.0 + c.part.outer(), hy = 1.02, hz = c.part.d() / 2.0 + c.part.outer();
			if (b > 0) {
				Vec3 fy = way.at(Math.max(0, u - .012)).subtract(way.at(Math.min(1, u + .012)));
				fy = fy.lengthSqr() < 1.0e-7 ? up : fy.normalize();
				Vec3 fz = Math.abs(fy.y) > .9 ? back : up, fx = fy.cross(fz.subtract(fy.scale(fz.dot(fy))).normalize());
				fz = fx.cross(fy);
				double sway = Math.sin(t * 9 + c.y * .5 + c.id) * 1.5, spread = (c.part.id() == NanoRig.HEAD ? 1 : .85) * small;
				Vec3 fly = way.at(u).add(fx.scale((c.part.cx() * spread + sway * .6) * PX)).add(fz.scale(Math.cos(t * 8 + c.id * 1.3) * 1.3 * PX));
				q = stood.lerp(fly, b);
				x = blend(right, fx, b);
				y = blend(up, fy, b);
				z = blend(back, fz, b);
				hx = hx * Mth.lerp(b, 1, .62 + .5 * EraSurface.noise(c.id + 20, t * 4 + 20, 21)) * small;
				hz = hz * Mth.lerp(b, 1, .7 + .6 * EraSurface.noise(c.id + 20, t * 4 + 20, 27)) * small;
				hy = Mth.lerp(b, 1.02, tall) * small;
			}
			slice(to, at, c, q, x.scale(hx * PX), y.scale(hy * PX), z.scale(hz * PX), light);
		}
		if (far(e)) {
			return;
		}
		VertexConsumer metal = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		for (int q = 0; q < 18; q++) {
			double u = away(.05 + NanoRig.hash(q, 1, 3, 3) * .85, s), a0 = NanoRig.hash(q, 2, 3, 9) * 6.28, len = (9 + NanoRig.hash(q, 3, 3, 3) * 17) * PX / Math.max(.4, way.length()), r0 = 2.5 + NanoRig.hash(q, 4, 3, 1) * 4.5;
			if (u <= .02 || u >= 1.1) {
				continue;
			}
			double g = NanoRig.sm((u - .02) / .1) * (1 - NanoRig.sm((u - .95) / .15));
			for (int i = 0; i <= KNOTS; i++) {
				double v = i / (double) KNOTS, w = Math.max(0, u - v * len * g), r = r0 * (.35 + v * 1.25) * (1 - .8 * NanoRig.sm((w - .85) / .15)) * PX, a = a0 + v * 2.4 + Math.sin(t * 5 + q) * .5;
				Vec3 c = way.at(w);
				line[i][0] = c.x + Math.sin(a) * r * .8;
				line[i][1] = c.y + Math.cos(a) * r;
				line[i][2] = c.z + Math.sin(a + 1.7) * r;
			}
			tube(metal, at, KNOTS, .62 * PX * Mth.lerp(g, .3, 1), .3, q % 4 == 0, light);
		}
	}

	private static Vec3 blend(Vec3 a, Vec3 b, double k) {
		Vec3 v = a.lerp(b, k);
		return v.lengthSqr() < 1.0e-4 ? b : v.normalize();
	}

	/** 0..1: how much there is in its way here. */
	private static double thin(EndoSymEntity e, Vec3 at) {
		double k = 0;
		for (int i = -1; i <= 1; i++) {
			k += EndoSymPath.kind(e.level(), BlockPos.containing(at.x, at.y + i * .3, at.z)) == EndoSymPath.OPEN ? 0 : 1 / 3.0;
		}
		return k;
	}

	/** One slice of the armour: its own rows on the four sides, metal at the cuts. */
	private static void slice(VertexConsumer to, PoseStack.Pose at, Slice s, Vec3 c, Vec3 x, Vec3 y, Vec3 z, int light) {
		Vec3 nx = x.normalize(), ny = y.normalize(), nz = z.normalize();
		for (int f = 0; f < 6; f++) {
			Vec3 n = normal(f, nx, ny, nz);
			for (int i = 0; i < 4; i++) {
				boolean u = i == 1 || i == 2, v = i >= 2;
				double a = u ? -1 : 1, b = v ? -1 : 1;
				Vec3 q = switch (f) {
					case NanoRig.R -> x.add(y.scale(b)).add(z.scale(a));
					case NanoRig.L -> x.reverse().add(y.scale(b)).add(z.scale(-a));
					case NanoRig.F -> x.scale(a).add(y.scale(b)).subtract(z);
					case NanoRig.B -> x.scale(-a).add(y.scale(b)).add(z);
					case NanoRig.T -> x.scale(a).add(y).add(z.scale(b));
					default -> x.scale(a).subtract(y).add(z.scale(b));
				};
				int row = f >= NanoRig.T ? v ? s.part.d() : 0 : s.row + (v ? 2 : 0);
				put(to, at, c.add(q), -1, (s.part.texU(f, false) + (u ? s.part.fw(f) : 0)) / 64f, (s.part.texV(f, false) + row) / 64f, light, n);
			}
		}
	}

	// ---------------------------------------------------------------- forming up

	/** What runs over from its wearer while it forms beside them. */
	private void stream(EndoSymEntity e, double k, float partial, PoseStack.Pose at, MultiBufferSource buffers, int light) {
		if (!(e.level().getEntity(e.ownerEntityId()) instanceof Player p) || far(e)) {
			return;
		}
		EndoSymClip c = EndoSymClip.of(p);
		double g = NanoRig.sm(k / .15) * (1 - NanoRig.sm((k - .82) / .15));
		if (c.dir() >= 0 || g < .03) {
			return;
		}
		double t = (e.tickCount + partial) / 20.0;
		VertexConsumer metal = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		Vec3 from = EndoSymClip.at(p, c.touch()).subtract(p.position()).add(p.getPosition(partial)).subtract(e.getPosition(partial));
		for (int q = 0; q < 7; q++) {
			double a = q / 7.0 * 6.28;
			Vec3 to = new Vec3(Math.cos(a) * .22, k * 1.6, Math.sin(a) * .22);
			curve(from.add(Math.sin(a) * .1, Math.cos(a) * .15, 0), from.lerp(to, .5).add(Math.cos(a) * .25, .25 + .2 * Math.sin(t * 5 + q), Math.sin(a) * .25), to, g, t + q);
			tube(metal, at, 16, .75 * PX, .8, q % 4 == 0, light);
		}
	}

	/** Metal on the ground, {@code r} pixels wide each way. */
	static void puddle(PoseStack.Pose at, MultiBufferSource buffers, int light, double r, double t) {
		int live = (int) (t / 2) % LIVE;
		if (r < .6 || !ready(live)) {
			return;
		}
		VertexConsumer to = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
		int sides = 18;
		for (int i = 0; i < sides; i++) {
			double a = i * Math.PI * 2 / sides, b = (i + 1) * Math.PI * 2 / sides, ra = edge(r, i, t), rb = edge(r, (i + 1) % sides, t);
			for (int ring = 0; ring < 3; ring++) {
				double k0 = ring / 3.0, k1 = (ring + 1) / 3.0, y = .02 + .015 * (3 - ring);
				int grey = ring == 2 ? 0xFFD6E0EA : grey(EraSurface.noise(i * .8 + 20, ring * 2 + 20, t * .08 + 20));
				put(to, at, new Vec3(Math.cos(a) * ra * k0 * PX, y, Math.sin(a) * ra * k0 * PX), grey, .5f, .5f, light, new Vec3(0, 1, 0));
				put(to, at, new Vec3(Math.cos(b) * rb * k0 * PX, y, Math.sin(b) * rb * k0 * PX), grey, .5f, .5f, light, new Vec3(0, 1, 0));
				put(to, at, new Vec3(Math.cos(b) * rb * k1 * PX, y - .01, Math.sin(b) * rb * k1 * PX), grey, .5f, .5f, light, new Vec3(0, 1, 0));
				put(to, at, new Vec3(Math.cos(a) * ra * k1 * PX, y - .01, Math.sin(a) * ra * k1 * PX), grey, .5f, .5f, light, new Vec3(0, 1, 0));
			}
		}
	}

	private static int grey(double k) {
		int v = (int) (50 + 170 * NanoRig.cl(k * 1.5 - .25));
		return 0xFF000000 | v << 16 | (int) (v * 1.03) << 8 | Math.min(255, (int) (v * 1.09));
	}

	private static double edge(double r, int i, double t) {
		return r * (.78 + .34 * EraSurface.noise(Math.cos(i * .35) * 2 + 25, Math.sin(i * .35) * 2 + 25, t * .025 + 20));
	}

	// ---------------------------------------------------------------- tendrils

	private static void curve(Vec3 a, Vec3 mid, Vec3 b, double g, double t) {
		for (int i = 0; i <= 16; i++) {
			double k = i / 16.0 * g, w = Math.sin(k * Math.PI) * .06;
			Vec3 v = a.scale((1 - k) * (1 - k)).add(mid.scale(2 * k * (1 - k))).add(b.scale(k * k));
			line[i][0] = v.x + Math.sin(k * 9 + t * 6) * w;
			line[i][1] = v.y + Math.cos(k * 7 + t * 5) * w;
			line[i][2] = v.z + Math.sin(k * 8 + t * 7) * w;
		}
	}

	/** {@link #line} as a round-ish tube that gets thinner to {@code end} of its width. */
	static void tube(VertexConsumer to, PoseStack.Pose at, int steps, double wide, double end, boolean dark, int light) {
		Vec3 last = null, lx = null, lz = null;
		double lr = 0;
		for (int i = 0; i <= steps; i++) {
			Vec3 c = new Vec3(line[i][0], line[i][1], line[i][2]);
			Vec3 y = i < steps ? new Vec3(line[i + 1][0], line[i + 1][1], line[i + 1][2]).subtract(c) : c.subtract(last);
			y = y.lengthSqr() < 1.0e-9 ? new Vec3(0, 1, 0) : y.normalize();
			Vec3 x = (Math.abs(y.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(y.z, 0, -y.x)).normalize(), z = x.cross(y);
			double r = wide * Mth.lerp(i / (double) steps, 1, end);
			if (last != null) {
				int col = dark ? 0xFF22252C : 0xFFBAC6D6 + 0x0C0B09 * (i % 3);
				for (int n = 0; n < 4; n++) {
					Vec3 a0 = side(lx, lz, n), a1 = side(lx, lz, n + 1), b0 = side(x, z, n), b1 = side(x, z, n + 1), nn = a0.add(a1).normalize();
					put(to, at, last.add(a0.scale(lr)), col, .5f, .5f, light, nn);
					put(to, at, last.add(a1.scale(lr)), col, .5f, .5f, light, nn);
					put(to, at, c.add(b1.scale(r)), col, .5f, .5f, light, nn);
					put(to, at, c.add(b0.scale(r)), col, .5f, .5f, light, nn);
				}
			}
			last = c;
			lx = x;
			lz = z;
			lr = r;
		}
	}

	private static Vec3 side(Vec3 x, Vec3 z, int n) {
		return switch (n & 3) {
			case 0 -> x;
			case 1 -> z;
			case 2 -> x.reverse();
			default -> z.reverse();
		};
	}

	static void put(VertexConsumer to, PoseStack.Pose at, Vec3 v, int colour, float u, float w, int light, Vec3 n) {
		to.addVertex(at, (float) v.x, (float) v.y, (float) v.z).setColor(colour).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, (float) n.x, (float) n.y, (float) n.z);
	}

	// ---------------------------------------------------------------- its pictures

	/** Picture {@code n}: the first few are the armour with metal running over it, then forming up, step by step, and the last the armour as it is. */
	private static boolean ready(int n) {
		if (PAINTED[n] != null) {
			return true;
		}
		NanoView.Picture suit = NanoView.pixels(NanoLook.of(EndoSymSuit.SUIT).texture);
		if (suit == null) {
			return false;
		}
		EndoFlow.net();
		DynamicTexture out = new DynamicTexture(WIDE, WIDE, true);
		NativeImage to = out.getPixels();
		double t = 3 + n * .1, line = n < LIVE ? 0 : n >= CLEARS ? (n - CLEARS + .5) / CLEAR * 40 - 3 : (n - LIVE + 1) / (double) FORM * 38;
		for (NanoRig.Cell c : NanoRig.CELLS) {
			NanoRig.Part p = NanoRig.PARTS[c.part];
			int i = c.iu >> 1, j = c.iv >> 1, x = p.texU(c.f, false) * 2 + c.iu, y = p.texV(c.f, false) * 2 + c.iv, x2 = p.texU(c.f, true) * 2 + c.iu, y2 = p.texV(c.f, true) * 2 + c.iv;
			int low = suit.small[(p.texV(c.f, false) + j) * 64 + p.texU(c.f, false) + i], top = suit.small[(p.texV(c.f, true) + j) * 64 + p.texU(c.f, true) + i];
			boolean outer = top >>> 24 > 128;
			double[] at = NanoRig.at(c);
			if (n < LIVE) { // the slices are one box each: both layers in one
				int own = 0xFF000000 | NanoBody.abgr(outer ? top : low);
				double r = EraSurface.noise(at[0] * .5 + 40, at[1] * .5 + 40 + t * 9, at[2] * .5 + 40);
				to.setPixelRGBA(x, y, c.f >= NanoRig.T ? EndoFlow.wet(c.id, .1, own, t * 3) : r < .52 ? EndoFlow.wet(c.id, r < .2 ? .1 : .24, own, t * 3) : own);
				continue;
			}
			if (n >= CLEARS) {
				int own = 0xFF000000 | NanoBody.abgr(outer ? top : low);
				double done = (line - at[1] - (NanoRig.hash(c.id, 1, 1, 1) - .5) * 3 - 2 * Math.sin(at[0] * 1.3 + at[2])) * .16, r = EraSurface.noise(at[0] * .5 + 40, at[1] * .5 + 40 + t * 9, at[2] * .5 + 40);
				int cell = done > .9 ? own : EndoFlow.wet(c.id, Math.max(done, r < .2 || c.f >= NanoRig.T ? .1 : r < .52 ? .24 : .5), own, t * 3);
				to.setPixelRGBA(x, y, cell);
				if (outer) {
					to.setPixelRGBA(x2, y2, cell);
				}
				continue;
			}
			double age = n == LIVE + FORM ? 9 : n > LIVE + FORM ? .4 + (outer ? .3 : 0) : (line - at[1] - (NanoRig.hash(c.id, 1, 1, 1) - .5) * 1.6 - 1.5 * Math.sin(at[0] * 1.3 + at[2])) * .11;
			if (age <= 0) {
				continue;
			}
			to.setPixelRGBA(x, y, EndoFlow.wet(c.id, age, 0xFF000000 | NanoBody.abgr(low), t * 2));
			if (outer && age > .3) {
				to.setPixelRGBA(x2, y2, EndoFlow.wet(c.id, age - .3, 0xFF000000 | NanoBody.abgr(top), t * 2));
			}
		}
		out.upload();
		Minecraft.getInstance().getTextureManager().register(id(n), out);
		PAINTED[n] = out;
		return true;
	}

	/** One picture a tick while the suit is out, so nothing has to be painted when it is needed. */
	static void prepare() {
		for (int i = 0; i < PAINTED.length; i++) {
			if (PAINTED[i] == null) {
				ready(i);
				return;
			}
		}
	}

	@Override
	public boolean shouldRender(EndoSymEntity e, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
		return e.state() != EndoSymEntity.STAND && e.state() != EndoSymEntity.PUDDLE ? frustum.isVisible(e.getBoundingBox().inflate(5)) : super.shouldRender(e, frustum, x, y, z);
	}

	/** Client tick with one of them near: the pictures, and those its owner's suit-up will need. */
	public static void near(EndoSymEntity e) {
		prepare();
		if (e.level().getEntity(e.ownerEntityId()) instanceof AbstractClientPlayer p) {
			NanoView.expect(p);
		}
	}
}
