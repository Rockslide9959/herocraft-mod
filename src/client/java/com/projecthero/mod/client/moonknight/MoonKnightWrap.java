package com.projecthero.mod.client.moonknight;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.fpbody.FirstPersonBody;
import com.projecthero.mod.moonknight.MoonKnightAlter;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11, the user's own direction ("start from the back, bandages need to fold around the players body from the back and then the second
 * layer materialises over the body"): the strips of cloth of Moon Knight's suit-up. They come out of his back and fold round each part of
 * him from both sides at once, cross in front and pull tight; then the plates of the outer layer land on them; last a crescent moon
 * rises behind him and his eyes light.
 *
 * <p>Every strip is a path on the box of the body part it belongs to, so it stays on him whatever he does. It is laid down from its start:
 * what has been laid follows the box, the rest is still a loose end, curling and fluttering ahead of it. {@link MoonKnightWeave}
 * times it, the suit's own texels ({@link MoonKnightSuitForm}) follow the same clock underneath. No particles: it looks the same at every setting.
 */
public final class MoonKnightWrap extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation CLOTH = ProjectHeroMod.id("textures/entity/moon_knight_bandage.png");
	private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

	/** How an alter's strips are: how far apart and wide (px), how loose before they pull tight, their free length, their colours. */
	private record Style(float gap, float width, float loose, float free, int[] colours, float lift) {
	}

	private static final Style MARC = new Style(0.74f, 1.3f, 0.95f, 6f, new int[] { 0xFFFFFFFF, 0xFFF0ECE2, 0xFFDDD8CB }, 2.6f);
	private static final Style STEVEN = new Style(0.8f, 0.6f, 0.6f, 8.5f, new int[] { 0xFFFFFFFF, 0xFFF6F6FA }, 0.9f);
	private static final Style JAKE = new Style(1.05f, 1.8f, 1.7f, 8.5f, new int[] { 0xFF55555C, 0xFF3C3C42, 0xFFB9B9BE }, 4.2f);

	/** Further than this (blocks) from the camera: half the strips, twice as wide. */
	private static final float FAR = 18f;
	private static final int MOST = 26;
	private final Vector3f[] at = points(), out = points();
	private final float[] way = new float[MOST];
	private final Vector3f p = new Vector3f(), n = new Vector3f(), t = new Vector3f(), w = new Vector3f(), q = new Vector3f();
	private final PoseStack stack = new PoseStack();
	private final Matrix4f part = new Matrix4f();

	private static Vector3f[] points() {
		Vector3f[] v = new Vector3f[MOST];
		for (int i = 0; i < MOST; i++) {
			v[i] = new Vector3f();
		}
		return v;
	}

	public MoonKnightWrap(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	private static Style style(MoonKnightAlter a) {
		return a == MoonKnightAlter.STEVEN ? STEVEN : a == MoonKnightAlter.JAKE ? JAKE : MARC;
	}

	private static ModelPart partOf(HumanoidModel<?> m, int i) {
		return switch (i) {
			case MoonKnightWeave.HEAD -> m.head;
			case MoonKnightWeave.BODY -> m.body;
			case MoonKnightWeave.RIGHT_ARM -> m.rightArm;
			case MoonKnightWeave.LEFT_ARM -> m.leftArm;
			case MoonKnightWeave.RIGHT_LEG -> m.rightLeg;
			default -> m.leftLeg;
		};
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float pt, float ageInTicks, float netHeadYaw, float headPitch) {
		if (player.isInvisible() || !MoonKnightReveal.forming(player)) {
			return;
		}
		MoonKnightAlter alter = MoonKnightReveal.wearing(player);
		float scene = MoonKnightReveal.scene(player, pt);
		Style style = style(alter), strip = style;
		if (pose.last().pose().transformPosition(p.set(0f, 0f, 0f)).lengthSquared() > FAR * FAR) {
			strip = new Style(style.gap * 2f, style.width * 1.9f, style.loose, style.free, style.colours, style.lift);
		}
		boolean over = MoonKnightReveal.swapFrom(player) != null; // over another suit, and that has an outer layer
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(CLOTH));
		boolean own = FirstPersonBody.renderingSelf(player); // his own eyes: nothing of the head's, MoonKnightWrapHud draws that
		for (int i = own ? 1 : 0; i < 6; i++) {
			stack.setIdentity();
			partOf(getParentModel(), i).translateAndRotate(stack);
			part.set(pose.last().pose()).mul(stack.last().pose());
			if (scene < MoonKnightWeave.sinks(alter, i, 1f) + 4f) {
				strips(vc, light, alter, strip, i, scene, ageInTicks, over);
			}
		}
		plates(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pose, light, alter, style, scene, own);
		if (!own && !MoonKnightReveal.leaving(player)) {
			eyes(buffers, pose, alter, scene);
			if (scene > 45f && !over) {
				moon(buffers.getBuffer(RenderType.eyes(WHITE)), pose, alter, scene);
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ the strips

	private static float ease(float v) {
		v = Mth.clamp(v, 0f, 1f);
		return v * v * (3f - 2f * v);
	}

	private void strips(VertexConsumer vc, int light, MoonKnightAlter alter, Style s, int i, float scene, float age, boolean over) {
		float[] b = MoonKnightWeave.BOX[i];
		float hw = (b[3] - b[0]) / 2f, d = b[5] - b[2], round = 2f * hw + d, takes = MoonKnightWeave.takes(alter, i);
		int k = 0;
		for (float y = b[1] + 0.25f; y < b[4] + 0.2f; y += s.gap, k++) {
			float t0 = MoonKnightWeave.leaves(alter, i, y);
			if (scene <= t0) {
				continue;
			}
			// they cross in front: one a little low, the next a little high
			float slant = alter == MoonKnightAlter.STEVEN ? 0f : (k % 2 == 0 ? 1.2f : -0.9f) * (i == MoonKnightWeave.BODY ? 1.3f : 0.8f);
			for (int side = -1; side <= 1; side += 2) {
				ring(vc, light, alter, s, i, y, slant * (side < 0 && i == MoonKnightWeave.BODY ? -1f : 1f), side, k, scene, t0 + (side < 0 ? 0f : 0.7f), takes, round, age, over);
			}
		}
		// and one that runs ahead of them, along the back of the part
		if (alter != MoonKnightAlter.STEVEN) {
			rail(vc, light, alter, s, i, scene, age, over);
		}
	}

	/** How far off the box a strip lies, px, {@code since} ticks after it was laid there: it goes on loose, overshoots and pulls tight. */
	private static float off(MoonKnightAlter alter, Style s, int i, int layer, float since, float scene, boolean over, float a) {
		// as close as it goes: over his skin's second layer (0.25 px, the hat 0.5) and the suit's first (0.3), under its outer one (0.55)
		float hat = i == MoonKnightWeave.HEAD ? 0.24f * (1f - ease((scene - MoonKnightWeave.done(alter, i) + 0.5f) / 1.5f)) : 0f;
		float lies = (over ? 0.9f : 0.35f + hat) + 0.035f * layer;
		float loose = s.loose * (float) Math.exp(-since * 0.55f) * (0.75f + 0.45f * Mth.cos(since * 1.5f));
		float tight = ease((scene - MoonKnightWeave.sinks(alter, i, a)) / 4f); // drawn into the suit
		return Mth.lerp(tight, lies + Math.max(loose, -0.02f), 0.12f);
	}

	/** Half way round a part from the middle of its back, and a bit on past the middle of the front. */
	private void ring(VertexConsumer vc, int light, MoonKnightAlter alter, Style s, int i, float y, float slant, int side, int k, float scene, float t0, float takes,
			float round, float age, boolean over) {
		float gone = scene - t0, laidPart = ease(gone / takes), length = round * 1.16f, laid = length * laidPart;
		float loose = s.free * Math.min(1f, gone / 2.5f) * (1f - laidPart);
		if (k % 5 == side + 1) { // some ends stay loose until everything is drawn tight
			loose = Math.max(loose, 1.9f * Math.min(1f, gone / 2.5f) * (1f - ease((scene - MoonKnightWeave.done(alter, i) + 3f) / 3f)));
		}
		int count = 0;
		boolean lies = gone > takes + 7f && scene < MoonKnightWeave.sinks(alter, i, 0f); // flat on him: a point at each corner will do
		int steps = lies ? 3 : Math.max(1, Math.min(14, (int) Math.ceil(laid / 1.3f)));
		for (int j = 0; j <= steps; j++) {
			float way0 = laid * j / steps, hw = (MoonKnightWeave.BOX[i][3] - MoonKnightWeave.BOX[i][0]) / 2f, far = round - hw;
			if (lies) {
				way0 = j == 0 ? 0f : j == 1 ? hw : j == 2 ? far : laid;
			} else if (j > 0 && j < steps) { // a point on every corner it turns, or it would cut through him there
				float half = laid / steps * 0.5f;
				way0 = Math.abs(way0 - hw) <= half ? hw : Math.abs(way0 - far) <= half ? far : way0;
			}
			float a = Math.min(1f, way0 / round);
			float laidAt = t0 + takes * inverse(way0 / length);
			float off = off(alter, s, i, k & 1, scene - laidAt, scene, over, a);
			on(i, side, way0, Math.min(y + slant * a, MoonKnightWeave.BOX[i][4] + 0.3f - s.width * 0.5f), off, at[count], out[count]);
			way[count++] = way0;
		}
		int end = count - 1;
		if (loose > 0.3f) {
			count = tail(count, loose, side, k + i * 5, age, gone);
		}
		lay(vc, light, count, end, s.width, s.colours[Math.floorMod(k + (side > 0 ? 1 : 0), s.colours.length)], k * 3.7f, (k & 1) * 0.5f);
	}

	/** Undoes {@link #ease}, near enough. */
	private static float inverse(float v) {
		v = Mth.clamp(v, 0f, 1f);
		return 0.5f - Mth.sin((float) Math.asin(1f - 2f * v) / 3f);
	}

	/** The point {@code way} px round from the middle of the back, {@code off} px off the box, corners rounded. */
	private void on(int i, int side, float way, float y, float off, Vector3f point, Vector3f normal) {
		float[] b = MoonKnightWeave.BOX[i];
		float hw = (b[3] - b[0]) / 2f, d = b[5] - b[2], cx = (b[0] + b[3]) / 2f, x, z, nx, nz, corner;
		if (way <= hw) {
			x = way;
			z = b[5];
			nx = 0f;
			nz = 1f;
			corner = hw - way;
		} else if (way <= hw + d) {
			x = hw;
			z = b[5] - (way - hw);
			nx = 1f;
			nz = 0f;
			corner = Math.min(way - hw, hw + d - way);
		} else {
			x = hw - (way - hw - d);
			z = b[2];
			nx = 0f;
			nz = -1f;
			corner = way - hw - d;
		}
		if (corner < 0.7f) { // turn the corner: out along the diagonal, a little further so it clears the edge
			float f = 0.5f * (1f - Math.max(0f, corner) / 0.7f), ox, oz;
			if (way <= hw || way > hw && way < hw + d / 2f) {
				ox = way <= hw ? 1f : 0f;
				oz = way <= hw ? 0f : 1f;
			} else {
				ox = way <= hw + d ? 0f : 1f;
				oz = way <= hw + d ? -1f : 0f;
			}
			nx = Mth.lerp(f, nx, ox);
			nz = Mth.lerp(f, nz, oz);
			off *= 1f + 0.42f * 2f * f; // to the corner of the box this far out
			float l = Mth.sqrt(nx * nx + nz * nz);
			nx /= l;
			nz /= l;
		}
		point.set(cx + side * (x + nx * off), y, z + nz * off);
		normal.set(side * nx, 0f, nz);
	}

	/** The loose end, from the last point laid: on along the strip, lifting off him, curling and beating. */
	private int tail(int count, float length, int side, int seed, float age, float gone) {
		Vector3f from = at[count - 1], up = new Vector3f(out[count - 1]);
		if (count > 1) {
			t.set(from).sub(at[count - 2]);
		} else {
			t.set(side, 0f, 0f);
		}
		if (t.lengthSquared() < 1.0e-6f) {
			t.set(side, 0f, 0f);
		}
		t.normalize();
		int steps = Math.max(2, Math.min(MOST - count, (int) (length / 1.1f) + 1));
		float step = length / steps, turn = 0.75f + 0.25f * Mth.sin(seed * 2.3f), wave = age * 1.25f + seed * 1.9f;
		Vector3f along = new Vector3f(t);
		for (int j = 1; j <= steps && count < MOST; j++) {
			float f = j / (float) steps, angle = turn * (1f - f * 0.55f) + 0.75f * f * Mth.sin(wave - f * 4.2f);
			along.set(t).mul(Mth.cos(angle)).add(q.set(up).mul(Mth.sin(angle)));
			along.y += 0.35f * f * Mth.sin(wave * 0.7f - f * 3f) + 0.12f * f;
			at[count].set(at[count - 1]).add(q.set(along).mul(step));
			out[count].set(up).mul(Mth.cos(angle)).sub(q.set(t).mul(Mth.sin(angle))).normalize();
			way[count] = way[count - 1] + step;
			count++;
		}
		return count;
	}

	/** The strips along a part: down the back of the arms and legs, up and down the spine, over the crown of the head. */
	private void rail(VertexConsumer vc, int light, MoonKnightAlter alter, Style s, int i, float scene, float age, boolean over) {
		float[] b = MoonKnightWeave.BOX[i];
		boolean arm = i == MoonKnightWeave.RIGHT_ARM || i == MoonKnightWeave.LEFT_ARM;
		int lanes = i == MoonKnightWeave.HEAD ? 8 : arm ? 5 : i == MoonKnightWeave.BODY ? 6 : 3;
		float wide = s.width / style(alter).width; // far off the strips are wider, and fewer
		for (int lane = 0; lane < lanes; lane++) {
			if (wide > 1f && (lane & 1) == 1) {
				continue;
			}
			boolean head = i == MoonKnightWeave.HEAD, body = i == MoonKnightWeave.BODY, up = body && lane < 4 || arm && lane > 0;
			float x = head ? (lane - 3.5f) * 1.03f : arm && up ? (b[0] + b[3]) / 2f + (lane - 2.5f) * 1.02f : body ? up ? (lane - 1.5f) * 1.1f : (lane * 2 - 9) * 0.9f
					: (b[0] + b[3]) / 2f + (arm ? 0f : (lane - 1) * 1.15f);
			float y0 = head ? 0f : body ? 5f : up ? 1.5f : b[1] - 0.2f, h = b[4] - b[1], d = b[5] - b[2];
			// head: up the back, over, and down to the brow. up the spine and over the shoulders. down a limb and in under it
			float length = head ? h + d + 2.5f : up ? y0 - b[1] + d + 1.5f : body ? 7f : h + d * 0.7f;
			float t0 = MoonKnightWeave.leaves(alter, i, head ? 0f : body ? 2.5f : b[1]) - (head ? 1f : 0f), takes = body || up ? 5f : head ? 7f : 11f;
			float gone = scene - t0;
			if (gone <= 0f) {
				continue;
			}
			float laidPart = ease(gone / takes), laid = length * laidPart, loose = s.free * Math.min(1f, gone / 2.5f) * (1f - laidPart);
			int count = 0, steps = Math.max(1, Math.min(14, (int) Math.ceil(laid / 1.4f)));
			for (int j = 0; j <= steps; j++) {
				float way0 = laid * j / steps, off = off(alter, s, i, lane & 1, scene - t0 - takes * inverse(way0 / length), scene, over, head || arm && up ? 0.5f : 0f);
				float flat = head ? h : up ? y0 - b[1] : body ? 99f : h + 0.2f, past = way0 - flat;
				Vector3f o = at[count], m = out[count];
				if (past <= 0f) {
					o.set(x, head || up ? y0 - way0 : y0 + way0, b[5] + off);
					m.set(0f, 0f, 1f);
				} else {
					float edge = head || up ? b[1] : b[4], dir = head || up ? -1f : 1f;
					if ((head || up) && past > d) {
						o.set(x, edge + (past - d), b[2] - off);
						m.set(0f, 0f, -1f);
					} else {
						o.set(x, edge + dir * off, b[5] - past);
						m.set(0f, dir, 0f);
					}
				}
				way[count++] = way0;
			}
			int end = count - 1;
			if (loose > 0.3f) {
				if (count == 1 || laid < 0.05f) {
					t.set(0f, head || up ? -1f : 1f, 0f);
				}
				count = tail(count, loose, 1, lane * 7 + i, age, gone);
			}
			lay(vc, light, count, end, s.width * 1.05f, s.colours[(lane + 1) % s.colours.length], lane * 5.1f, 0.5f);
		}
	}

	/** Draws the points gathered as a ribbon: both faces, darker underneath and where it lifts off him. */
	private void lay(VertexConsumer vc, int light, int count, int end, float width, int colour, float u0, float v0) {
		if (count < 2) {
			return;
		}
		for (int j = 0; j < count - 1; j++) {
			for (int e = 0; e < 4; e++) {
				int c = e == 1 || e == 2 ? j + 1 : j;
				float edge = e < 2 ? -1f : 1f;
				t.set(at[Math.min(count - 1, c + 1)]).sub(at[Math.max(0, c - 1)]);
				out[c].cross(t, w);
				if (w.lengthSquared() < 1.0e-8f) {
					w.set(0f, 1f, 0f);
				}
				w.normalize();
				float half = width * 0.5f * (c <= end ? 1f : 1f - 0.85f * (c - end) / (count - 1f - end)) * Math.min(1f, 0.45f + way[c] * 0.3f);
				p.set(at[c]).add(w.mul(edge * half)).div(16f);
				part.transformPosition(p);
				part.transformDirection(n.set(out[c])).normalize();
				vc.addVertex(p.x, p.y, p.z, colour, (u0 + way[c]) / 10f, v0 + (edge < 0f ? 0f : 0.5f), OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ the outer layer

	/** Each piece of the outer layer flies the last bit in to its place, bright, and is the suit's own from then on. */
	private void plates(VertexConsumer vc, PoseStack pose, int light, MoonKnightAlter alter, Style s, float scene, boolean own) {
		if (scene < 24f) {
			return;
		}
		int last = -1;
		for (MoonKnightSuitForm.Texel x : MoonKnightSuitForm.texels(alter)) {
			float left = x.formed() - scene; // the texture shows it from the next whole tick
			if (left > 4f || left < -1f || Mth.floor(scene) >= x.formed() || own && x.part() == MoonKnightWeave.HEAD) {
				continue;
			}
			if (x.part() != last) {
				last = x.part();
				stack.setIdentity();
				partOf(getParentModel(), last).translateAndRotate(stack);
				part.set(pose.last().pose()).mul(stack.last().pose());
			}
			float f = Mth.clamp(left / 4f, 0f, 1f), off = 0.58f + s.lift * f * f, size = 1f - 0.75f * f, glow = 0.55f + 0.45f * f;
			if (x.part() == MoonKnightWeave.HEAD) {
				off = 0.83f + 1.1f * f * f; // the hood creeps over him, close
			}
			float[] c = x.corners();
			float mx = (c[0] + c[6]) / 2f, my = (c[1] + c[7]) / 2f, mz = (c[2] + c[8]) / 2f;
			int k = x.colour(), r = (int) Mth.lerp(glow, k & 255, 232f), g = (int) Mth.lerp(glow, k >> 8 & 255, 242f), b = (int) Mth.lerp(glow, k >> 16 & 255, 255f);
			part.transformDirection(n.set(x.nx(), x.ny(), x.nz())).normalize();
			for (int e = 0; e < 12; e += 3) {
				p.set(mx + (c[e] - mx) * size + x.nx() * off, my + (c[e + 1] - my) * size + x.ny() * off, mz + (c[e + 2] - mz) * size + x.nz() * off).div(16f);
				part.transformPosition(p);
				vc.addVertex(p.x, p.y, p.z, 0xFF000000 | r << 16 | g << 8 | b, 0.5f, 0.5f, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ the end

	/** His eyes light as the hood settles, flare, and are the mask's own again. */
	private void eyes(MultiBufferSource buffers, PoseStack pose, MoonKnightAlter alter, float scene) {
		float on = Mth.clamp((scene - 51f) / 2f, 0f, 1f) * Mth.clamp((60f - scene) / 4f, 0f, 1f);
		if (on <= 0.01f) {
			return;
		}
		stack.setIdentity();
		getParentModel().head.translateAndRotate(stack);
		part.set(pose.last().pose()).mul(stack.last().pose());
		VertexConsumer vc = buffers.getBuffer(RenderType.eyes(WHITE));
		float z = -4.86f;
		for (int side = -1; side <= 1; side += 2) {
			for (int k = 0; k < 3; k++) { // a bright middle and a soft bloom
				float grow = k * 0.3f * on, x0 = side < 0 ? -3f : 1f, a = (k == 0 ? 0.75f : 0.2f / k) * on;
				glow(vc, x0 - grow, -4f - grow * 0.7f, x0 + 2f + grow, -3f + grow * 0.7f, z - k * 0.02f, a);
			}
		}
	}

	private void glow(VertexConsumer vc, float x0, float y0, float x1, float y1, float z, float a) {
		for (int e = 0; e < 4; e++) {
			part.transformPosition(p.set(e == 0 || e == 1 ? x0 : x1, e == 0 || e == 3 ? y0 : y1, z).div(16f));
			light(vc, 0.9f * a, 0.96f * a, a);
		}
	}

	/** The point in {@code p}, as light: added to what is behind it. */
	private void light(VertexConsumer vc, float r, float g, float b) {
		vc.addVertex(p.x, p.y, p.z).setColor(r, g, b, 1f).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0f, 1f, 0f);
	}

	/** A thin crescent rises behind his head and shoulders and fades. */
	private void moon(VertexConsumer vc, PoseStack pose, MoonKnightAlter alter, float scene) {
		float rise = ease((scene - 45f) / 9f), a = Mth.clamp((scene - 45f) / 5f, 0f, 1f) * Mth.clamp((60f - scene) / 3.5f, 0f, 1f);
		part.set(pose.last().pose());
		float cy = Mth.lerp(rise, 9f, -4f), z = 7.5f;
		float body = part.transformPosition(p.set(0f, -4f / 16f, 0f)).length(), moon = part.transformPosition(p.set(0f, -4f / 16f, z / 16f)).length();
		a *= Mth.clamp((moon - body) / 0.2f, 0f, 1f);
		if (a <= 0.01f) {
			return;
		}
		int seg = 28;
		for (int k = 0; k < 3; k++) {
			float r = 12.5f + k * 0.7f, thick = 2f + k * 0.9f, alpha = (k == 0 ? 0.7f : 0.16f / k) * a;
			for (int j = 0; j < seg; j++) {
				float a0 = (j / (float) seg - 0.5f) * 4.1f, a1 = ((j + 1f) / seg - 0.5f) * 4.1f;
				for (int face = 0; face < 2; face++) {
					for (int e = 0; e < 4; e++) {
						boolean far = e == 1 || e == 2, outer = face == 0 ? e < 2 : e >= 2;
						float b = far ? a1 : a0;
						float in = outer ? k * 0.7f : -thick * (float) Math.pow(Math.max(0f, Mth.cos(b / 4.1f * Mth.PI)), 0.8);
						// open to the upper right, like the one on his chest
						float angle = b + 2.5f, rr = r + in;
						part.transformPosition(p.set(Mth.sin(angle) * rr, cy + Mth.cos(angle) * rr, z + k * 0.05f).div(16f));
						float lit = outer && k > 0 ? 0f : alpha;
						light(vc, 0.82f * lit, 0.9f * lit, lit);
					}
				}
			}
		}
	}
}
