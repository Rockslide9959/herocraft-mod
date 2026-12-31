package com.projecthero.mod.client.city;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.cars.CarKind;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11: the City's cars, all from the same parts: a hull with real wheel arches, a cabin one can sit in and look out of, lights,
 * seats and a steering wheel. +z is the nose, the ground is y = 0; one block is a metre.
 */
public final class CarModel {
	public static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/city/city_car.png");
	private static final int SIZE = 256;
	private static final double W = 1.02;
	private static final double WHEEL = 0.4;

	/** How it looks now. {@code wheel} in radians, {@code steer} and {@code lean} in degrees, {@code wear} 0 to 1, {@code shake} 0 to 1 while the engine runs. */
	public record State(CarKind kind, int colour, float wheel, float steer, float lean, float wear, boolean lights, boolean siren, float time, float shake) {
	}

	private CarModel() {
	}

	/** Where the parts of each kind are along the car: windscreen foot and top, back window top and foot, height of the bonnet, the belt line and the roof. */
	private record Shape(double half, double axle, double foot, double top, double backTop, double backFoot, double bonnet, double belt, double roof) {
	}

	private static Shape shape(CarKind k) {
		return switch (k) {
			case SPORTS -> new Shape(2.2, 1.38, 0.72, 0.12, -0.92, -1.75, 0.84, 0.92, 1.66);
			case PICKUP -> new Shape(2.35, 1.45, 1.05, 0.66, -0.52, -0.6, 1.02, 1.08, 1.92);
			case VAN, AMBULANCE -> new Shape(2.35, 1.5, 1.72, 1.2, -2.3, -2.3, 1.08, 1.12, 2.12);
			case FIRE_ENGINE -> new Shape(3.2, 1.95, 2.95, 2.75, -3.15, -3.15, 1.1, 1.2, 2.4);
			default -> new Shape(2.2, 1.36, 1.0, 0.5, -1.15, -1.62, 0.9, 0.98, 1.78);
		};
	}

	public static void draw(PoseStack ps, MultiBufferSource buffers, State s, int light, int overlay) {
		CarKind k = s.kind;
		Shape q = shape(k);
		boolean wreck = s.wear >= 1;
		int body = wreck ? 0xFF5B5552 : 0xFF000000 | (k == CarKind.TAXI ? 0xF5C022 : k == CarKind.POLICE ? 0x23262E : k == CarKind.AMBULANCE ? 0xF4F5F6 : k == CarKind.FIRE_ENGINE ? 0xC0201E : s.colour);
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN));
		for (int i = 0; i < 4; i++) {
			boolean front = i < 2;
			double x = i % 2 == 0 ? W - 0.14 : -W + 0.14;
			ps.pushPose();
			ps.translate(x, WHEEL - (wreck && (i == 0 || i == 3) ? 0.14 : 0), front ? q.axle : -q.axle);
			if (front) {
				ps.mulPose(Axis.YP.rotationDegrees(-s.steer + (wreck ? 22 : 0)));
			}
			if (wreck && i == 3) {
				ps.mulPose(Axis.ZP.rotationDegrees(16));
			}
			ps.mulPose(Axis.XP.rotation(s.wheel));
			wheel(ps, vc, light, overlay);
			ps.popPose();
		}
		ps.pushPose();
		ps.translate(0, Mth.sin(s.time * 2.1f) * 0.008f * s.shake, 0);
		ps.mulPose(Axis.ZP.rotationDegrees(wreck ? -4.5f : s.lean));
		ps.mulPose(Axis.XP.rotationDegrees(wreck ? 3 : 0));
		Boxes b = new Boxes(ps, vc, light, overlay, SIZE);
		Boxes p = new Boxes(ps, vc, light, overlay, SIZE).tint(body);
		hull(b, p, k, q, s);
		cabin(b, p, k, q, body);
		extras(ps, vc, b, p, k, q, s, light, overlay, body);
		lights(ps, vc, k, q, s, wreck ? light : LightTexture.FULL_BRIGHT, light, overlay);
		glass(ps, buffers.getBuffer(RenderType.entityTranslucent(SKIN)), k, q, s.wear, light, overlay);
		ps.popPose();
	}

	/** The wall behind the cab of a van. */
	private static double wall(CarKind k) {
		return k == CarKind.FIRE_ENGINE ? 1.2 : 0.05;
	}

	private static void hull(Boxes b, Boxes p, CarKind k, Shape q, State s) {
		double r = 0.5; // half a wheel arch
		double h = q.half;
		double low = 0.3;
		b.tiles(-W + 0.06, low - 0.02, -h + 0.1, W - 0.06, low + 0.1, h - 0.1, 84, 26, 40, 32);
		double[][] parts = {{-h, -q.axle - r}, {-q.axle + r, q.axle - r}, {q.axle + r, h}};
		for (int side = -1; side <= 1; side += 2) {
			double x0 = side > 0 ? W - 0.12 : -W;
			double x1 = x0 + 0.12;
			for (double[] z : parts) {
				p.box(x0, low, z[0], x1, 0.84, z[1], 0, 0);
			}
			for (double a : new double[] {-q.axle, q.axle}) { // over the arch, and its lip
				p.box(x0, 0.76, a - r, x1, 0.84, a + r, 0, 0);
				p.box(x0, 0.68, a - r, x1, 0.76, a - r + 0.12, 0, 4).box(x0, 0.68, a + r - 0.12, x1, 0.76, a + r, 0, 4);
				b.box(side > 0 ? W - 0.5 : -W + 0.12, 0.8, a - r, side > 0 ? W - 0.12 : -W + 0.5, 0.84, a + r, 84, 0);
				b.box(side > 0 ? W - 0.02 : -W - 0.02, 0.8, a - r - 0.02, side > 0 ? W + 0.02 : -W + 0.02, 0.85, a + r + 0.02, 84, 0);
			}
			double d0 = -q.axle + r;
			b.tiles(side > 0 ? W - 0.01 : -W - 0.03, low - 0.02, d0, side > 0 ? W + 0.03 : -W + 0.01, low + 0.08, q.axle - r, 84, 0, 40, 16); // sill
		}
		// up to the belt line: bonnet, sides, boot
		p.box(-W, Math.min(0.84, q.bonnet - 0.06), q.foot, W, q.bonnet, h - 0.04, 0, 18);
		p.box(-W + 0.1, q.bonnet, q.foot + 0.05, W - 0.1, q.bonnet + 0.05, h - 0.35, 0, 18);
		double bootTop = k == CarKind.SPORTS ? 0.94 : 0.96;
		if (k != CarKind.PICKUP && !k.van()) {
			p.box(-W, 0.84, -h + 0.04, W, bootTop, q.backFoot, 0, 18);
		}
		double back = k == CarKind.PICKUP ? q.backFoot : k.van() ? -h : q.backFoot;
		double wall = wall(k);
		for (int side = -1; side <= 1; side += 2) {
			double x0 = side > 0 ? W - 0.1 : -W;
			boolean police = k == CarKind.POLICE;
			if (k.van()) {
				p.area(x0, 0.84, wall, x0 + 0.1, q.belt, q.foot, 0, 60, 32, 6);
				p.area(x0, 0.84, back, x0 + 0.1, q.roof - 0.06, wall, 34, 60, 48, 24);
			} else {
				p.area(x0, 0.84, back, x0 + 0.1, q.belt, q.foot, 0, 60, 32, 6);
			}
			// the doors: a panel over the hull, with a handle
			double front = q.foot - 0.12;
			int doors = k.seats() > 2 && !k.van() ? 2 : 1;
			double len = k.van() ? front - wall - 0.12 : (front - (back + (doors == 2 ? 0.45 : 0.2))) / doors;
			for (int i = 0; i < doors; i++) {
				double z1 = front - i * len;
				double z0 = z1 - len + 0.03;
				double o0 = side > 0 ? W - 0.01 : -W - 0.018;
				(police ? b : p).area(o0, 0.42, z0, o0 + 0.028, q.belt - 0.03, z1, police ? 164 : 0, police ? 48 : 60, 32, 16);
				b.area(side > 0 ? W + 0.01 : -W - 0.045, q.belt - 0.16, z0 + 0.08, side > 0 ? W + 0.045 : -W - 0.01, q.belt - 0.11, z0 + 0.28, 84, 18, 8, 3);
			}
			if (k == CarKind.TAXI) {
				b.area(side > 0 ? W + 0.018 : -W - 0.024, 0.6, -q.axle + r + 0.02, side > 0 ? W + 0.024 : -W - 0.018, 0.72, q.axle - r - 0.02, 142, 10, 48, 4);
			}
		}
		if (k == CarKind.AMBULANCE || k == CarKind.FIRE_ENGINE) { // a stripe all the way round, over everything on the sides
			boolean fire = k == CarKind.FIRE_ENGINE;
			for (int side = -1; side <= 1; side += 2) {
				double x = side * (W + 0.022);
				b.area(x - 0.004, 0.9, -h + 0.02, x + 0.004, fire ? 1.02 : 1.08, q.foot - 0.1, fire ? 128 : 164, fire ? 48 : 18, 8, 6);
				if (!fire) { // a red cross
					double y = 1.62;
					b.area(x - 0.004, y - 0.1, -1.4, x + 0.004, y + 0.1, -0.8, 164, 18, 8, 6).area(x - 0.004, y - 0.3, -1.2, x + 0.004, y + 0.3, -1, 164, 18, 8, 6);
				} else { // lockers with roller shutters
					for (double z = -2.95; z < 0.8; z += 1.3) {
						b.area(x - 0.004, 1.1, z, x + 0.004, 2.1, z + 1.1, 84, 18, 40, 6);
					}
				}
			}
		}
		// ends
		p.box(-W, 0.46, h - 0.12, W, q.bonnet, h, 0, 0);
		p.box(-W, 0.46, -h, W, k == CarKind.PICKUP ? q.belt : bootTop, -h + 0.12, 0, 0);
		b.box(-W - 0.03, 0.28, h - 0.12, W + 0.03, 0.48, h + 0.08, 84, 0).box(-W - 0.03, 0.28, -h - 0.08, W + 0.03, 0.48, -h + 0.12, 84, 0);
		b.area(-0.5, 0.52, h, 0.5, q.bonnet - 0.1, h + 0.025, 128, 0, 24, 8);
		b.area(-0.24, 0.33, h + 0.08, 0.24, 0.45, h + 0.095, 128, 10, 12, 4).area(-0.24, 0.54, -h - 0.015, 0.24, 0.68, -h, 128, 10, 12, 4);
		b.box(-0.72, 0.2, -h - 0.1, -0.58, 0.3, -h + 0.3, 84, 18);
	}

	private static void cabin(Boxes b, Boxes p, CarKind k, Shape q, int body) {
		double top = q.roof;
		double in = W - 0.12;
		double end = k.van() ? q.backTop : q.backTop - 0.04;
		p.tiles(-in, top - 0.07, end, in, top, q.top + 0.06, 0, 18, 80, 40);
		b.tiles(-in + 0.02, top - 0.085, end + 0.02, in - 0.02, top - 0.07, q.top + 0.02, 84, 26, 40, 32);
		for (int side = -1; side <= 1; side += 2) {
			double x0 = side > 0 ? in - 0.08 : -in;
			double x1 = x0 + 0.08;
			// posts: slanted ones are stacks of small steps
			for (int i = 0; i < 6; i++) {
				double t = i / 6.0;
				double y0 = Mth.lerp(t, q.belt, top - 0.07);
				double y1 = Mth.lerp(t + 1 / 6.0, q.belt, top - 0.07) + 0.005;
				double zf = Mth.lerp(t + 1 / 12.0, q.foot, q.top);
				p.box(x0, y0, zf - 0.08, x1, y1, zf + 0.06, 0, 0);
				if (!k.van()) {
					double zb = Mth.lerp(t + 1 / 12.0, q.backFoot, q.backTop);
					p.box(x0, y0, zb - 0.06, x1, y1, zb + 0.12, 0, 0);
				}
			}
			if (k.van()) {
				p.box(x0, q.belt, wall(k) - 0.03, x1, top - 0.07, wall(k) + 0.07, 0, 0);
			} else if (k.seats() > 2) {
				p.box(x0, q.belt, -0.32, x1, top - 0.07, -0.22, 0, 0);
			}
			b.box(side > 0 ? W - 0.02 : -W - 0.2, q.belt + 0.02, q.foot - 0.3, side > 0 ? W + 0.2 : -W + 0.02, q.belt + 0.18, q.foot - 0.2, 84, 0); // mirror
		}
		if (k.van()) {
			p.area(-W, 0.84, -q.half, W, top - 0.06, -q.half + 0.1, 34, 60, 48, 24);
			b.box(-0.02, 0.5, -q.half - 0.02, 0.02, top - 0.12, -q.half, 84, 0);
			p.box(-in, 0.84, wall(k) - 0.07, in, top - 0.07, wall(k) - 0.01, 34, 60);
		}
		// inside
		b.box(-in, 0.7, q.foot - 0.22, in, q.belt + 0.03, q.foot, 102, 60);
		int rows = k.seats() > 2 ? 2 : 1;
		for (int row = 0; row < rows; row++) {
			double z = k.seat(row * 2).z;
			if (k.van() && row == 1) {
				continue;
			}
			for (int side = -1; side <= 1; side += 2) {
				double x = side * 0.45;
				b.box(x - 0.3, 0.36, z - 0.28, x + 0.3, 0.52, z + 0.3, 84, 60).box(x - 0.3, 0.5, z - 0.38, x + 0.3, 1.12, z - 0.24, 84, 60).box(x - 0.16, 1.14, z - 0.36, x + 0.16, 1.34, z - 0.26, 84, 60);
			}
		}
	}

	private static void extras(PoseStack ps, VertexConsumer vc, Boxes b, Boxes p, CarKind k, Shape q, State s, int light, int overlay, int body) {
		// the steering wheel, on the left (+x is the left side of somebody who looks along +z)
		ps.pushPose();
		ps.translate(0.45, q.belt + 0.02, q.foot - 0.36);
		ps.mulPose(Axis.XP.rotationDegrees(-28));
		ps.mulPose(Axis.ZP.rotationDegrees(s.steer * 3));
		new Boxes(ps, vc, light, overlay, SIZE).box(-0.17, -0.17, 0, 0.17, -0.12, 0.05, 102, 70).box(-0.17, 0.12, 0, 0.17, 0.17, 0.05, 102, 70).box(-0.17, -0.17, 0, -0.12, 0.17, 0.05, 102, 70)
				.box(0.12, -0.17, 0, 0.17, 0.17, 0.05, 102, 70).box(-0.17, -0.025, 0, 0.17, 0.025, 0.04, 102, 70);
		ps.popPose();
		switch (k) {
			case SPORTS -> {
				for (int side = -1; side <= 1; side += 2) {
					b.box(side * 0.3 - 0.13, q.bonnet + 0.05, q.foot + 0.06, side * 0.3 + 0.13, q.bonnet + 0.056, q.half - 0.36, 128, 48);
					b.box(side * 0.3 - 0.13, q.roof, q.backTop, side * 0.3 + 0.13, q.roof + 0.006, q.top + 0.04, 128, 48);
					b.box(side * 0.72 - 0.05, 0.94, -2.12, side * 0.72 + 0.05, 1.16, -1.98, 84, 0);
				}
				p.box(-W - 0.02, 1.14, -2.24, W + 0.02, 1.2, -1.9, 0, 18);
				p.box(-0.22, q.bonnet + 0.05, 1.0, 0.22, q.bonnet + 0.14, 1.5, 0, 18);
				b.box(-0.18, q.bonnet + 0.07, 1.5, 0.18, q.bonnet + 0.13, 1.51, 84, 0);
			}
			case PICKUP -> {
				double z0 = -q.half + 0.12;
				double z1 = q.backFoot;
				b.tiles(-W + 0.1, 0.84, z0, W - 0.1, 0.88, z1, 164, 28, 32, 16);
				p.box(-W + 0.1, 0.84, z1 - 0.06, W - 0.1, q.belt, z1, 0, 0);
				b.box(-W - 0.01, q.belt, z0 - 0.12, -W + 0.11, q.belt + 0.04, z1, 84, 0).box(W - 0.11, q.belt, z0 - 0.12, W + 0.01, q.belt + 0.04, z1, 84, 0);
				b.box(-W + 0.12, q.belt, z1 - 0.2, -W + 0.2, 1.75, z1 - 0.12, 84, 18).box(W - 0.2, q.belt, z1 - 0.2, W - 0.12, 1.75, z1 - 0.12, 84, 18).box(-W + 0.12, 1.75, z1 - 0.2, W - 0.12, 1.83, z1 - 0.12, 84, 18);
				b.box(0.2, 0.88, -1.9, 0.75, 1.2, -1.45, 164, 28);
			}
			case AMBULANCE, FIRE_ENGINE -> {
				if (k == CarKind.FIRE_ENGINE) { // the ladder
					for (double x : new double[] {-0.4, 0.32}) {
						b.tiles(x, q.roof + 0.12, -3.3, x + 0.08, q.roof + 0.24, 2, 84, 18, 40, 6);
					}
					for (double z = -3.1; z < 2; z += 0.42) {
						b.box(-0.34, q.roof + 0.15, z, 0.34, q.roof + 0.2, z + 0.06, 84, 18);
					}
					b.box(-0.45, q.roof, -2.9, 0.45, q.roof + 0.12, -2.7, 84, 0).box(-0.45, q.roof, 1.5, 0.45, q.roof + 0.12, 1.7, 84, 0);
				}
			}
			case VAN -> {
				for (double z = -2; z < 1; z += 0.7) {
					b.box(-0.8, q.roof + 0.05, z, 0.8, q.roof + 0.09, z + 0.05, 84, 18);
				}
				b.box(-0.82, q.roof, -2.1, -0.76, q.roof + 0.09, 0.9, 84, 18).box(0.76, q.roof, -2.1, 0.82, q.roof + 0.09, 0.9, 84, 18);
			}
			case POLICE -> {
				b.box(-W + 0.02, q.bonnet + 0.05, 1.05, W - 0.02, q.bonnet + 0.056, 1.2, 128, 48);
				b.box(-0.62, q.roof, -0.35, 0.62, q.roof + 0.04, -0.05, 84, 0);
				b.box(-0.6, 0.4, q.half + 0.08, -0.52, 0.86, q.half + 0.16, 84, 0).box(0.52, 0.4, q.half + 0.08, 0.6, 0.86, q.half + 0.16, 84, 0).box(-0.6, 0.72, q.half + 0.08, 0.6, 0.78, q.half + 0.16, 84, 0);
			}
			default -> {
			}
		}
	}

	private static void lights(PoseStack ps, VertexConsumer vc, CarKind k, Shape q, State s, int bright, int light, int overlay) {
		Boxes l = new Boxes(ps, vc, s.lights ? bright : light, overlay, SIZE);
		Boxes t = new Boxes(ps, vc, s.lights ? bright : light, overlay, SIZE);
		double y1 = q.bonnet - 0.06;
		double y0 = y1 - (k == CarKind.SPORTS ? 0.14 : 0.22);
		double h = q.half;
		boolean gone = s.wear >= 1;
		for (int side = -1; side <= 1; side += 2) {
			if (!(gone && side < 0)) {
				l.area(side > 0 ? 0.6 : -0.96, y0, h, side > 0 ? 0.96 : -0.6, y1, h + 0.03, 128, 18, 8, 6);
			}
			l.area(side > 0 ? 0.96 : -1.03, y0, h - 0.1, side > 0 ? 1.03 : -0.96, y1, h + 0.02, 148, 18, 4, 6);
			t.area(side > 0 ? 0.66 : -0.98, 0.62, -h - 0.025, side > 0 ? 0.98 : -0.66, 0.84, -h, 138, 18, 8, 6);
		}
		if (k == CarKind.TAXI) {
			new Boxes(ps, vc, bright, overlay, SIZE).area(-0.32, q.roof, -0.32, 0.32, q.roof + 0.2, -0.1, 174, 18, 20, 6);
		}
		if (k.siren()) {
			double z = k == CarKind.POLICE ? -0.32 : q.top - 0.35;
			boolean flash = s.siren && ((int) (s.time / 3) & 1) == 0;
			new Boxes(ps, vc, s.siren && flash ? LightTexture.FULL_BRIGHT : light, overlay, SIZE).area(0.06, q.roof + 0.04, z, 0.6, q.roof + 0.2, z + 0.24, 154, 18, 8, 6);
			new Boxes(ps, vc, s.siren && !flash ? LightTexture.FULL_BRIGHT : light, overlay, SIZE).area(-0.6, q.roof + 0.04, z, -0.06, q.roof + 0.2, z + 0.24, 164, 18, 8, 6);
		}
	}

	private static void glass(PoseStack ps, VertexConsumer vc, CarKind k, Shape q, float wear, int light, int overlay) {
		int u = wear > 0.45f ? 50 : 0;
		double top = q.roof - 0.07;
		double in = W - 0.2;
		if (wear < 1) {
			pane(ps, vc, -in, in, q.belt, q.foot, top, q.top, u, light, overlay);
			if (!k.van()) {
				pane(ps, vc, -in, in, q.belt, q.backFoot, top, q.backTop, u, light, overlay);
			}
		}
		Boxes g = new Boxes(ps, vc, light, overlay, SIZE);
		for (int side = -1; side <= 1; side += 2) {
			if (wear >= 1 && side > 0) {
				continue;
			}
			double x = side * (W - 0.16);
			if (k.van()) {
				g.area(x - 0.01, q.belt, wall(k) + 0.07, x + 0.01, top, q.top - 0.05, u, 88, 24, 20);
			} else if (k.seats() > 2) {
				g.area(x - 0.01, q.belt, -0.22, x + 0.01, top, q.top - 0.05, u, 88, 24, 20).area(x - 0.01, q.belt, q.backTop + 0.1, x + 0.01, top, -0.32, u + 24, 88, 24, 20);
			} else {
				g.area(x - 0.01, q.belt, q.backTop + 0.1, x + 0.01, top, q.top - 0.05, u, 88, 24, 20);
			}
		}
	}

	/** A slanted window between two heights. */
	private static void pane(PoseStack ps, VertexConsumer vc, double x0, double x1, double y0, double z0, double y1, double z1, int u, int light, int overlay) {
		double len = Math.hypot(y1 - y0, z1 - z0);
		ps.pushPose();
		ps.translate(0, y0, z0);
		ps.mulPose(Axis.XP.rotation((float) Mth.atan2(z1 - z0, y1 - y0)));
		new Boxes(ps, vc, light, overlay, SIZE).area(x0, 0, -0.01, x1, len, 0.01, u, 88, 48, 20);
		ps.popPose();
	}

	/** Two square blocks, one turned by 45 degrees, with the round wheel painted on both sides. */
	private static void wheel(PoseStack ps, VertexConsumer vc, int light, int overlay) {
		double r = WHEEL * 0.924;
		for (int i = 0; i < 2; i++) {
			ps.pushPose();
			ps.mulPose(Axis.XP.rotationDegrees(i * 45));
			double in = r * 0.92;
			double w = 0.13 - i * 0.004;
			new Boxes(ps, vc, light, overlay, SIZE).box(-w, -in, -in, w, in, in, 146, 28);
			if (i == 0) {
				new Boxes(ps, vc, light, overlay, SIZE).area(-w - 0.015, -r, -r, w + 0.015, r, r, 128, 28, 16, 16);
			}
			ps.popPose();
		}
	}
}
