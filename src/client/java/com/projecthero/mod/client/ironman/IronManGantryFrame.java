package com.projecthero.mod.client.ironman;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.ironman.gantry.GantryFilm;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity;
import com.projecthero.mod.ironman.gantry.SuitFilm;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;

/**
 * v0.18.11 (user: "i wanted to still see some underarmour"): the inner frame the Stark Gantry's arms put on him before the coloured
 * plates ({@link GantryFilm.Part#frame}), on its trays, in the jaws and on his body, until the plates have closed over it. It has
 * {@link IronManInnerFrame}'s texture and follows his real limbs, slim arms too.
 */
final class IronManGantryFrame {
	private IronManGantryFrame() {
	}

	/** How far it stands proud of the body (pixels), and under a shut plate. */
	private static final float PROUD = 0.42f, SUNK = 0.035f, NEST = 0.09f;
	/** Plain steel in the texture, for the cut edges and the insides. */
	private static final float PLAIN_U0 = 57f / 64f, PLAIN_U1 = 63f / 64f, PLAIN_V0 = 17f / 64f, PLAIN_V1 = 18.9f / 64f;

	private static final SuitFilm.Place AT = new SuitFilm.Place();
	private static final Matrix4f M = new Matrix4f();
	private static final Vector3f OFF = new Vector3f(), V = new Vector3f(), N = new Vector3f();
	private static int colour, light;
	private static VertexConsumer vc;

	/** The metal under each suit: bare silver, but forged iron, old brass and gunmetal where the armour is made of that. */
	private static int metal(String suit) {
		return switch (suit) {
			case "mark_1" -> 0xFFA79C90;
			case "mark_1_v2" -> 0xFFE6CF9C;
			case "mark_v" -> 0xFF8C95A4;
			default -> 0xFFFFFFFF;
		};
	}

	static void render(PoseStack pose, MultiBufferSource buffers, int lit, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> model, float partialTick) {
		StarkGantryFloorBlockEntity be = IronManGantryBuild.sequence(player);
		if (be == null) {
			return;
		}
		GantryFilm.Moment film = IronManGantryPlates.moment(be, partialTick, IronManGantryPlates.armsRound(player));
		if (GantryFilm.trays(film.t, film.plan) <= 0f) {
			return;
		}
		boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
		Matrix4f root = pose.last().pose(), base = wearer(new Matrix4f(root));
		Matrix4f[] limbs = new Matrix4f[6];
		light = lit;
		colour = metal(be.suit());
		vc = IronManInnerFrame.steel(buffers);
		for (GantryFilm.Part p : GantryFilm.FRAME) {
			if (!GantryFilm.in(p, film.plan)) {
				continue;
			}
			float[][] strips = p.strips();
			if (film.t >= strips[0][3] && film.t >= strips[strips.length - 1][3]) {
				continue; // all of it under the plates
			}
			film.place(p, AT);
			if (limbs[p.part] == null) {
				limbs[p.part] = limb(root, model, p.part);
			}
			M.set(AT.loose ? base : limbs[p.part]).mul(AT.m);
			base.transformDirection(OFF.set(AT.off));
			for (int i = 0; i < strips.length; i++) {
				float[] s = strips[i];
				if (film.t < s[3]) {
					strip(p, s[0], s[1], SuitFilm.mix(PROUD - NEST * p.nested(film.t), SUNK, SuitFilm.clamp((film.t - s[2] + 0.3f) / 0.3f)), slim, i == 0, i == strips.length - 1);
				}
			}
		}
	}

	/** The wearer's frame (blocks, x to his right, y up from the floor, z back) in the space of the player's model. */
	private static Matrix4f wearer(Matrix4f m) {
		return m.translate(0f, 1.5f, 0f).rotateZ((float) Math.PI);
	}

	/** The same, moving with a limb of the model. */
	private static Matrix4f limb(Matrix4f root, PlayerModel<?> model, int part) {
		ModelPart p = switch (part) {
			case SuitFilm.R_ARM -> model.rightArm;
			case SuitFilm.L_ARM -> model.leftArm;
			case SuitFilm.R_LEG -> model.rightLeg;
			case SuitFilm.L_LEG -> model.leftLeg;
			default -> model.body;
		};
		float x = switch (part) {
			case SuitFilm.R_ARM -> -5f;
			case SuitFilm.L_ARM -> 5f;
			case SuitFilm.R_LEG -> -1.9f;
			case SuitFilm.L_LEG -> 1.9f;
			default -> 0f;
		}, y = part == SuitFilm.BODY ? 0f : part == SuitFilm.R_ARM || part == SuitFilm.L_ARM ? 2f : 12f;
		PoseStack turned = new PoseStack();
		p.translateAndRotate(turned);
		return wearer(new Matrix4f(root).mul(turned.last().pose()).translate(-x / 16f, -y / 16f, 0f));
	}

	/** One strip of a piece: its outer faces wear the frame's texture and stand {@code g} proud, the rest is plain steel. */
	private static void strip(GantryFilm.Part p, float y0, float y1, float g, boolean slim, boolean lowest, boolean highest) {
		boolean arm = p.part == SuitFilm.R_ARM || p.part == SuitFilm.L_ARM, body = p.part == SuitFilm.BODY;
		float side = p.c.x < -0.05f ? -1f : 1f;
		// from the middle of him outwards
		float in = body ? -4f : arm ? 4f : 0f, out = body ? 4f : arm ? slim ? 7f : 8f : 3.9f, w = body ? 8f : 4f;
		float gi = body ? g : arm ? Math.min(g, 0.2f) : 0f, gz = g - (arm ? 0.03f : side < 0f && !body ? 0.01f : 0f); // (never level with its neighbour)
		float a = side * (in - gi), b = side * (out + g), x0 = Math.min(a, b), x1 = Math.max(a, b);
		float z0 = p.lo[2] < -1f ? -2f - gz : 0f, z1 = p.hi[2] > 1f ? 2f + gz : 0f;
		// the texture lies as on a skin, whose right half is his right
		float u = (body ? 16f : arm ? 40f : 0f) / 64f, k = 1f / 64f, top = arm || body ? 24f : 12f;
		float v0 = (20f + top - y1) * k, v1 = (20f + top - y0) * k, front = u + 4f * k, near = u + (4f + w) * k, back = u + (8f + w) * k, end = u + (8f + 2f * w) * k;
		boolean left = side < 0f && !body;
		// seen from in front his right is on the left
		if (z0 < 0f) {
			face(0, 0, -1, x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0, left ? near : front, left ? front : near, v0, v1);
		} else {
			face(0, 0, -1, x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0, PLAIN_U0, PLAIN_U1, PLAIN_V0, PLAIN_V1);
		}
		if (z1 > 0f) {
			face(0, 0, 1, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1, left ? end : back, left ? back : end, v0, v1);
		} else {
			face(0, 0, 1, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1, PLAIN_U0, PLAIN_U1, PLAIN_V0, PLAIN_V1);
		}
		// the sides: four texels from the back to the front of him, as much of them as this half has
		float zb = Math.min(2f, z1), zf = Math.max(-2f, z0);
		float r = left ? near : u, r0 = r + (left ? zb + 2f : 2f - zb) * k, r1 = r + (left ? zf + 2f : 2f - zf) * k;
		float l = left ? u : near, l0 = l + (left ? 2f - zf : zf + 2f) * k, l1 = l + (left ? 2f - zb : zb + 2f) * k;
		face(1, 0, 0, x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1, r0, r1, v0, v1);
		face(-1, 0, 0, x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0, l0, l1, v0, v1);
		// its ends, a hair off the skin's own
		float up = y1 + (highest ? 0.05f : 0f), low = y0 - (lowest ? 0.05f : 0f);
		face(0, 1, 0, x0, up, z0, x1, up, z0, x1, up, z1, x0, up, z1, PLAIN_U0, PLAIN_U1, PLAIN_V0, PLAIN_V1);
		face(0, -1, 0, x0, low, z1, x1, low, z1, x1, low, z0, x0, low, z0, PLAIN_U0, PLAIN_U1, PLAIN_V0, PLAIN_V1);
	}

	/** Top-left, top-right, bottom-right, bottom-left as seen from outside. */
	private static void face(float nx, float ny, float nz, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
			float u0, float u1, float v0, float v1) {
		M.transformDirection(N.set(nx, ny, nz)).normalize();
		vertex(ax, ay, az, u0, v0);
		vertex(bx, by, bz, u1, v0);
		vertex(cx, cy, cz, u1, v1);
		vertex(dx, dy, dz, u0, v1);
	}

	private static void vertex(float x, float y, float z, float u, float v) {
		M.transformPosition(V.set(x, y, z).div(16f)).add(OFF);
		vc.addVertex(V.x, V.y, V.z, colour, u, v, OverlayTexture.NO_OVERLAY, light, N.x, N.y, N.z);
	}
}
