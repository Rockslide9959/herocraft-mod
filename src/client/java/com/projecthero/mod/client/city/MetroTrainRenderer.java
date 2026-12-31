package com.projecthero.mod.client.city;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.city.metro.MetroSchedule;
import com.projecthero.mod.city.metro.MetroTrainEntity;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.11: the metro train, three cars with real doors, seats, poles and lit windows. Here z runs along it and +x is the platform's side. */
public class MetroTrainRenderer extends EntityRenderer<MetroTrainEntity> {
	private static final ResourceLocation[] SKINS = {ProjectHeroMod.id("textures/entity/city/metro_train_a.png"), ProjectHeroMod.id("textures/entity/city/metro_train_b.png")};
	private static final int SIZE = 256;
	private static final double W = MetroTrainEntity.HALF_WIDTH;
	private static final double IN = W - 0.1;
	/** Half the length of one car. */
	private static final double L = 4.3;

	public MetroTrainRenderer(EntityRendererProvider.Context c) {
		super(c);
	}

	@Override
	public ResourceLocation getTextureLocation(MetroTrainEntity e) {
		return SKINS[e.line() & 1];
	}

	@Override
	public void render(MetroTrainEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
		MetroSchedule.At at = e.where();
		if (at == null) {
			return;
		}
		ps.pushPose();
		// +x to the platform
		ps.mulPose(Axis.YP.rotationDegrees(e.alongX() ? e.side() > 0 ? -90 : 90 : e.side() > 0 ? 0 : 180));
		int way = (at.next() > at.stop() ? 1 : -1) * (e.alongX() ? -e.side() : e.side()); // which way it goes along z
		int inside = LightTexture.pack(Math.max(13, LightTexture.block(light)), LightTexture.sky(light));
		RenderType solid = RenderType.entityCutoutNoCull(getTextureLocation(e));
		VertexConsumer vc = buffers.getBuffer(solid);
		float open = e.doors(pt);
		float roll = (float) ((e.alongX() ? Mth.lerp(pt, e.xo, e.getX()) : Mth.lerp(pt, e.zo, e.getZ())) * (e.alongX() ? -e.side() : e.side()) / 0.3);
		float shake = (float) Math.min(1, Math.abs(e.speed()));
		for (int car = -1; car <= 1; car++) {
			ps.pushPose();
			float t = (e.tickCount + pt) * 0.55f + car * 2;
			ps.translate(0, Mth.sin(t) * 0.012f * shake, car * 9);
			ps.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.63f) * 0.25f * shake));
			body(new Boxes(ps, vc, light, SIZE), new Boxes(ps, vc, inside, SIZE), new Boxes(ps, vc, LightTexture.FULL_BRIGHT, SIZE), car, way, open);
			for (double z : new double[] {-3.4, -2.3, 2.3, 3.4}) {
				for (int s = -1; s <= 1; s += 2) {
					ps.pushPose();
					ps.translate(s * 0.72, -0.6, z);
					ps.mulPose(Axis.XP.rotation(roll));
					new Boxes(ps, vc, light, SIZE).area(-0.06, -0.3, -0.3, 0.06, 0.3, 0.3, 98, 80, 16, 16);
					ps.popPose();
				}
			}
			ps.popPose();
		}
		// the glass after everything solid
		VertexConsumer glass = buffers.getBuffer(RenderType.entityTranslucent(getTextureLocation(e)));
		for (int car = -1; car <= 1; car++) {
			Boxes g = new Boxes(ps, glass, inside, SIZE);
			double c = car * 9;
			for (int s = -1; s <= 1; s += 2) {
				g.area(s * (W - 0.05) - 0.01, 0.9, c - 1.4, s * (W - 0.05) + 0.01, 1.9, c + 1.4, 160, 0, 48, 18);
			}
		}
		if (e.distanceToSqr(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) < 48 * 48) {
			signs(e, at, way, ps, buffers);
		}
		ps.popPose();
		super.render(e, yaw, pt, ps, buffers, light);
	}

	private static void body(Boxes o, Boxes i, Boxes bright, int car, int way, float open) {
		// floor, underframe, bogies
		i.tiles(-W, -0.12, -L, W, 0, L, 52, 28, 32, 32);
		o.tiles(-W + 0.05, -0.32, -L + 0.05, W - 0.05, -0.12, L - 0.05, 0, 80, 32, 36);
		o.tiles(-0.9, -0.55, -1.3, 0.9, -0.32, 1.3, 86, 44, 32, 16);
		for (double z : new double[] {-2.85, 2.85}) {
			o.box(-0.62, -0.7, z - 0.9, 0.62, -0.32, z + 0.9, 86, 44).box(-0.85, -0.62, z - 0.95, -0.79, -0.42, z + 0.95, 86, 44).box(0.79, -0.62, z - 0.95, 0.85, -0.42, z + 0.95, 86, 44);
		}
		// roof
		o.tiles(-W, 2.3, -L, W, 2.5, L, 122, 28, 32, 32).tiles(-W + 0.25, 2.5, -L + 0.1, W - 0.25, 2.6, L - 0.1, 122, 28, 32, 32);
		o.box(-0.6, 2.6, -2.2, 0.6, 2.74, -0.6, 0, 28).box(-0.6, 2.6, 0.6, 0.6, 2.74, 2.2, 0, 28); // air conditioning
		i.tiles(-IN, 2.24, -L + 0.05, IN, 2.3, L - 0.05, 0, 66, 144, 11);
		for (double z = -3.4; z <= 3.5; z += 1.7) {
			bright.area(-0.35, 2.21, z - 0.55, 0.35, 2.245, z + 0.55, 86, 34, 16, 8);
		}
		for (int s = -1; s <= 1; s += 2) {
			double x0 = s > 0 ? IN : -W;
			double x1 = s > 0 ? W : -IN;
			double n0 = s > 0 ? IN - 0.02 : -IN;
			double n1 = s > 0 ? IN : -IN + 0.02;
			for (double[] z : new double[][] {{-L, -3.5}, {-1.5, 1.5}, {3.5, L}}) {
				o.box(x0, 0, z[0], x1, 0.9, z[1], 0, 0);
				o.box(x0, 1.9, z[0], x1, 2.3, z[1], 0, 16);
				i.box(n0, 0, z[0], n1, 0.9, z[1], 0, 66).box(n0, 1.9, z[0], n1, 2.24, z[1], 0, 66);
				if (z[1] - z[0] < 2) {
					o.box(x0, 0.9, z[0], x1, 1.9, z[1], 0, 28);
					i.box(n0, 0.9, z[0], n1, 1.9, z[1], 0, 66);
				} else {
					o.box(x0, 0.9, z[0], x1, 1.9, z[0] + 0.12, 0, 28).box(x0, 0.9, z[1] - 0.12, x1, 1.9, z[1], 0, 28);
					o.box(x0, 0.9, -0.05, x1, 1.9, 0.05, 0, 28);
				}
			}
			for (double d : new double[] {-2.5, 2.5}) {
				o.box(x0, 2.05, d - 1, x1, 2.3, d + 1, 0, 16);
				i.box(n0, 2.05, d - 1, n1, 2.24, d + 1, 0, 66);
				i.tiles(s > 0 ? IN - 0.12 : -W, 0, d - 1, s > 0 ? W : -IN + 0.12, 0.012, d + 1, 86, 28, 16, 4);
				double slide = s > 0 ? open * 0.94 : 0;
				double out = s > 0 && open > 0 ? 0.02 : 0; // they run along the outside
				double q0 = s > 0 ? W - 0.07 + out : -W;
				double q1 = s > 0 ? W + out : -W + 0.07;
				leaf(o, q0, q1, d - 1 - slide, d - slide);
				leaf(o, q0, q1, d + slide, d + 1 + slide);
			}
			// seats between the doors
			double a = s > 0 ? IN - 0.02 - MetroTrainEntity.SEAT_DEPTH : -IN + 0.02;
			double b = s > 0 ? IN - 0.02 : -IN + 0.02 + MetroTrainEntity.SEAT_DEPTH;
			for (int k = -1; k <= 1; k++) {
				double z = k * 0.95;
				i.area(a, 0.36, z - 0.42, b, 0.46, z + 0.42, 104, 28, 16, 12);
				i.area(s > 0 ? b - 0.1 : a, 0.46, z - 0.42, s > 0 ? b : a + 0.1, 0.9, z + 0.42, 104, 28, 16, 12);
			}
			i.tiles(a, 0, -1.4, b, 0.36, 1.4, 86, 44, 32, 16);
			for (double z : new double[] {-1.46, 1.42}) { // glass-high end panels and poles
				i.area(a, 0, z, b, 1.0, z + 0.04, 0, 66, 8, 11);
				double x = s > 0 ? a : b;
				i.box(x - 0.03, 0, z, x + 0.03, 2.24, z + 0.05, 160, 30);
			}
			double h = s * 0.62;
			i.box(h - 0.02, 1.95, -3.6, h + 0.02, 1.99, 3.6, 160, 30);
			for (double z = -3; z <= 3.1; z += 1) {
				i.box(h - 0.012, 1.8, z - 0.03, h + 0.012, 1.95, z + 0.03, 86, 44).box(h - 0.03, 1.7, z - 0.07, h + 0.03, 1.8, z + 0.07, 160, 30);
			}
		}
		// the ends: open passages between the cars, cabs at the outside
		for (int end = -1; end <= 1; end += 2) {
			if (end == car) {
				double z0 = end > 0 ? L : -L - 0.08;
				double z1 = end > 0 ? L + 0.08 : -L;
				o.area(-W, -0.32, z0, W, 2.4, z1, 34, 80, 46, 44);
				i.area(-IN, 0, end * (L - 0.06) - 0.02, IN, 2.24, end * (L - 0.06) + 0.02, 116, 80, 40, 40);
				boolean front = end == way;
				int u = front ? 82 : 90;
				double l0 = end > 0 ? L + 0.08 : -L - 0.12;
				bright.area(-1.25, 0.12, l0, -0.9, 0.38, l0 + 0.04, u, 80, 6, 6).area(0.9, 0.12, l0, 1.25, 0.38, l0 + 0.04, u, 80, 6, 6);
				o.box(-0.35, -0.5, end > 0 ? L : -L - 0.25, 0.35, -0.3, end > 0 ? L + 0.25 : -L, 86, 44);
			} else {
				double z = end * (L - 0.04);
				for (int s = -1; s <= 1; s += 2) {
					double x0 = s > 0 ? 0.62 : -W;
					o.box(x0, 0, z - 0.04, x0 + W - 0.62, 2.3, z + 0.04, 116, 80);
				}
				o.box(-0.62, 2.0, z - 0.04, 0.62, 2.3, z + 0.04, 116, 80);
				if (end > 0) { // the bellows, once for each joint
					double g0 = L;
					double g1 = L + 0.4;
					o.box(-0.8, -0.1, g0, 0.8, 0, g1, 0, 80).box(-0.8, 2.1, g0, 0.8, 2.25, g1, 0, 80).box(-0.8, 0, g0, -0.66, 2.1, g1, 0, 80).box(0.66, 0, g0, 0.8, 2.1, g1, 0, 80);
				}
			}
		}
	}

	private static void leaf(Boxes o, double x0, double x1, double z0, double z1) {
		// a frame round a hole, so that one can look through
		o.box(x0, 0.01, z0, x1, 0.95, z1, 34, 48).box(x0, 1.75, z0, x1, 2.06, z1, 34, 28);
		o.box(x0, 0.95, z0, x1, 1.75, z0 + 0.14, 34, 28).box(x0, 0.95, z1 - 0.14, x1, 1.75, z1, 34, 28);
	}

	private void signs(MetroTrainEntity e, MetroSchedule.At at, int way, PoseStack ps, MultiBufferSource buffers) {
		int last = at.next() > at.stop() ? e.stops() - 1 : 0;
		Component to = Component.literal(e.stopName(last));
		int amber = 0xFFFFC428;
		// over both cabs' windows
		for (int end = -1; end <= 1; end += 2) {
			text(ps, buffers, to, 0, 2.13, end * (9 + L + 0.095), end > 0 ? 0 : 180, 0.02f, 1.6f, amber);
		}
		// outside over the middle windows, on the platform's side
		for (int car = -1; car <= 1; car++) {
			text(ps, buffers, to, W + 0.012, 2.2, car * 9, 90, 0.02f, 2.6f, 0xFF1C2430);
			// inside: a strip on the end of each car says what comes next
			Component next = Component.translatable(at.docked() ? "city.projecthero.metro.this_is" : "city.projecthero.metro.next", e.stopName(at.docked() ? at.stop() : at.next()));
			for (int end = -1; end <= 1; end += 2) {
				double z = car * 9 + end * (L - 0.1);
				text(ps, buffers, next, 0, 2.2, z, end > 0 ? 180 : 0, 0.016f, 1.2f, amber);
			}
		}
	}

	private void text(PoseStack ps, MultiBufferSource buffers, Component c, double x, double y, double z, float turn, float scale, float wide, int colour) {
		Font f = getFont();
		float s = Math.min(scale, wide / Math.max(1, f.width(c)));
		ps.pushPose();
		ps.translate(x, y, z);
		ps.mulPose(Axis.YP.rotationDegrees(turn));
		ps.scale(s, -s, s);
		f.drawInBatch(c, -f.width(c) / 2f, 0, colour, false, ps.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
		ps.popPose();
	}
}
