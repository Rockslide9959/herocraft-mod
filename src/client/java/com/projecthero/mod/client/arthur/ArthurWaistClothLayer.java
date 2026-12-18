package com.projecthero.mod.client.arthur;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.client.moonknight.MoonKnightCapeLayer;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Arthur Pendragon's waist cloth. v0.18.7 (user: "it should be on both sides ... make it look like the reference image"): a long
 * royal-blue tabard skirt split at the front, like the Saber figure the user sent, hanging from under the belt to the ankles in three
 * panels, all with gold edges and silver armoured faulds (hip plates) along the top:
 * <ul>
 *   <li><b>the front panel</b>, 5 px wide down the middle, with the white sigil near its hem;</li>
 *   <li><b>the left and right panels</b>, one per side, each from the front of the hip round the side to the middle of the back
 *   (white piping inside the gold), meeting at a narrow back split.</li>
 * </ul>
 * The legs (the uniform's silver greaves) show through the two front splits between the front panel and the side panels.
 * Texture {@code waist_cloth.png} ({@code scratchpad/arthur/make_arthur_form.js}), two texels per model pixel.
 *
 * <p><b>How it moves.</b> Each panel is a short cloth simulation per player (real frame time, fixed 1/120 s steps): two damped
 * pendulums in the body's frame, the upper half and a looser lower half pulled after it (so the hem lags, overshoots and
 * ripples), driven toward where the wind of his movement pushes it (walking it trails a little, sprinting it streams back),
 * kicked sideways when he turns, lifted outward while he falls, plus a breath of ambient wind and a flutter that grows with speed.
 * The legs push it: a leg swinging forward kicks the front panel out (and a leg swinging back its own side's back half), and
 * every row of the cloth is then clamped clear of the posed legs (the rows under a clamped row hang from it), so it never cuts
 * through them -- walking, sprinting, crouching or in the saddle. Each panel is drawn as a smooth curved strip, both sides.
 *
 * <p>The side panels run as close to the hip as the trouser layer allows (x 4.36), so they tuck under the hanging arms rather than
 * passing outside them, and start at the side of the hip, clear of a leg swinging forward.
 *
 * <p>Shown only in the form with the uniform on (it unrolls from the belt with the forming armour); not with an elytra on (the side
 * panels would cut the wings; the front one stays) and not while gliding on one. Like every player layer it isn't drawn in first person.
 */
public class ArthurWaistClothLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/arthur/waist_cloth.png");
	private static final float TEX_W = 64f, TEX_H = 32f;

	/** Body-local height of the cloth's top edge (under the belt), model pixels from the neck. */
	private static final float ANCHOR_Y = 9.0f;
	private static final int ROWS = 14;

	/** The front panel: top edge from x0 to x1 at z (model pixels; +x is his left, -z his front), its length and texture rect. */
	private static final float FRONT_X0 = -2.5f, FRONT_X1 = 2.5f, FRONT_Z = -2.55f, FRONT_LEN = 13.5f;
	private static final float[] FRONT_UV = { 0f, 0f, 10f, 27f };
	/**
	 * The left panel's top edge, (x, z) pairs from the side of his left hip round to the middle of the back (the polyline runs
	 * clockwise seen from above). The right panel is its mirror image, run back to front ({@link #mirror}).
	 */
	private static final float[][] LEFT = { { 4.36f, -1.9f }, { 4.42f, -0.6f }, { 4.42f, 0.7f }, { 4.3f, 1.65f }, { 3.6f, 2.5f },
			{ 2.2f, 2.66f }, { 0.3f, 2.7f } };
	private static final float[][] RIGHT = mirror(LEFT);
	private static final float SIDE_LEN = 14.0f;
	private static final float[] LEFT_UV = { 12f, 0f, 28f, 28f };
	private static final float[] RIGHT_UV = { 30f, 0f, 46f, 28f };

	/** Leg half-depth incl. the trouser layer and a margin, and how far the cloth keeps off it (model pixels). */
	private static final float LEG_HALF = 2.3f, LEG_GAP = 0.18f;

	private static final float STEP = 1f / 120f;

	/** Per player: the two panels' simulations. Client-only (cleared on disconnect, {@link #clearAll}). */
	private static final Map<UUID, Sim> SIMS = new ConcurrentHashMap<>();

	public ArthurWaistClothLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	public static void clearAll() {
		SIMS.clear();
	}

	/** {@code pts} mirrored across the body's middle (x -> -x) and reversed, so it still runs clockwise seen from above. */
	private static float[][] mirror(float[][] pts) {
		float[][] out = new float[pts.length][];
		for (int i = 0; i < pts.length; i++) {
			float[] p = pts[pts.length - 1 - i];
			out[i] = new float[] { -p[0], p[1] };
		}
		return out;
	}

	/** One panel's state: the upper and lower pendulum angles (x = toward his left, z = toward his back, radians) and their speeds. */
	private static final class Panel {
		final float[] up = new float[2], upV = new float[2], lo = new float[2], loV = new float[2];
	}

	private static final class Sim {
		final Panel front = new Panel();
		final Panel left = new Panel();
		final Panel right = new Panel();
		float lift, liftV;
		long lastNanos = System.nanoTime();
		float lastYaw = Float.NaN;
		float yawRate;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float pt, float ageInTicks, float netHeadYaw, float headPitch) {
		if (player.isInvisible() || !Arthur.hasPower(player)) {
			return;
		}
		float shown = shown(player, pt);
		if (shown <= 0.01f || player.isFallFlying()) {
			return;
		}
		boolean elytra = player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		Sim sim = SIMS.computeIfAbsent(player.getUUID(), k -> new Sim());
		simulate(sim, player, model, pt, ageInTicks + pt);

		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		float time = ageInTicks + pt;
		float speed = (float) Math.min(1.0, new Vec3(player.getX() - player.xo, 0, player.getZ() - player.zo).length() * 3.5);
		// the front panel
		int fc = 5;
		Vector3f[] tops = new Vector3f[fc];
		Vector3f[] normals = new Vector3f[fc];
		for (int i = 0; i < fc; i++) {
			tops[i] = new Vector3f(Mth.lerp(i / (fc - 1f), FRONT_X0, FRONT_X1), ANCHOR_Y, FRONT_Z);
			normals[i] = new Vector3f(0f, 0f, -1f);
		}
		drawPanel(vc, pose, light, model, tops, normals, sim.front, sim.lift, FRONT_LEN * shown, FRONT_UV, shown, time, speed, true, 0f);
		if (!elytra) {
			drawSide(vc, pose, light, model, LEFT, sim.left, sim.lift, SIDE_LEN * shown, LEFT_UV, shown, time, speed, 1.7f);
			drawSide(vc, pose, light, model, RIGHT, sim.right, sim.lift, SIDE_LEN * shown, RIGHT_UV, shown, time, speed, 3.1f);
		}
	}

	/** A side panel hanging from the polyline {@code edge} (body-local (x, z) pairs, clockwise seen from above). */
	private static void drawSide(VertexConsumer vc, PoseStack pose, int light, PlayerModel<?> model, float[][] edge, Panel p, float lift,
			float length, float[] uv, float shown, float time, float speed, float phase) {
		int n = edge.length;
		Vector3f[] tops = new Vector3f[n];
		Vector3f[] normals = new Vector3f[n];
		for (int i = 0; i < n; i++) {
			tops[i] = new Vector3f(edge[i][0], ANCHOR_Y, edge[i][1]);
			float[] a = edge[Math.max(0, i - 1)], b = edge[Math.min(n - 1, i + 1)];
			// outward: the edge direction turned a quarter (the polyline runs clockwise seen from above, so outward is to its left)
			float dx = b[0] - a[0], dz = b[1] - a[1];
			normals[i] = new Vector3f(dz, 0f, -dx).normalize();
		}
		drawPanel(vc, pose, light, model, tops, normals, p, lift, length, uv, shown, time, speed, false, phase);
	}

	/** The cloth unrolls down from the belt as the armour line passes the waist (and rolls back up changing back). */
	private static float shown(AbstractClientPlayer player, float pt) {
		if (!Arthur.hasPower(player) || ArthurFormRender.uniformOff(player)) { // v0.18.7: the uniform off (N)
			return 0f;
		}
		boolean in = Arthur.inForm(player);
		if (Arthur.formChange(player, pt) >= 1f) {
			return in ? 1f : 0f;
		}
		// the armour line, 0 (head) .. 32 (soles): the cloth covers 9 .. 22.5 from the top of the body (ANCHOR_Y + 8 for the head)
		float line = ArthurFormRender.line(player, pt);
		float top = ANCHOR_Y + 8f, bottom = top + FRONT_LEN;
		if (in) {
			return Mth.clamp((bottom - line) / (bottom - top), 0f, 1f);
		}
		// changing back it rolls up quickly as the line reaches the belt, and is gone once short (a stub read as a pale sash)
		float s = Mth.clamp(1f - (line - top) / 5f, 0f, 1f);
		return s < 0.2f ? 0f : s;
	}

	// ---------------------------------------------------------------- the simulation

	private static void simulate(Sim sim, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> model, float pt, float time) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - sim.lastNanos) / 1.0e9f);
		sim.lastNanos = now;
		if (dt <= 0f) {
			return;
		}
		// his movement in the body's frame, blocks/second (model +x = his left, model +z = his back)
		double vx = (player.getX() - player.xo) * 20.0, vy = (player.getY() - player.yo) * 20.0, vz = (player.getZ() - player.zo) * 20.0;
		if (player.isPassenger() && player.getVehicle() != null) {
			var v = player.getVehicle();
			vx = (v.getX() - v.xo) * 20.0;
			vy = (v.getY() - v.yo) * 20.0;
			vz = (v.getZ() - v.zo) * 20.0;
		}
		float yawDeg = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
		float yaw = yawDeg * Mth.DEG_TO_RAD;
		float left = (float) (vx * Mth.cos(yaw) + vz * Mth.sin(yaw));
		float forward = (float) (-vx * Mth.sin(yaw) + vz * Mth.cos(yaw));
		float mx = left, mz = -forward;
		if (!Float.isNaN(sim.lastYaw)) {
			float d = Mth.wrapDegrees(yawDeg - sim.lastYaw) * Mth.DEG_TO_RAD / dt;
			sim.yawRate += (Mth.clamp(d, -12f, 12f) - sim.yawRate) * Math.min(1f, dt * 10f);
		}
		sim.lastYaw = yawDeg;

		// where the wind pushes the cloth: against his movement, plus a breath of ambient wind (from the world's west, gusting)
		float windGain = 0.15f;
		float tx = -mx * windGain, tz = -mz * windGain;
		float gust = 0.05f + 0.035f * Mth.sin(time * 0.045f) + 0.02f * Mth.sin(time * 0.13f + 1.7f);
		// the world wind along +x in world space, into the body's frame
		tx += gust * Mth.cos(yaw);
		tz += gust * Mth.sin(yaw);
		float len = Mth.sqrt(tx * tx + tz * tz);
		if (len > 1.25f) {
			tx *= 1.25f / len;
			tz *= 1.25f / len;
		}
		// turning swings the front panel toward the side he turns away from, the back the other way
		float turn = sim.yawRate * 0.06f;
		float liftTarget = vy < -1.6 ? (float) Math.min(1.15, (-vy - 1.6) * 0.12) : 0f;

		// the legs' kicks: forward swing pushes the front panel out, backward swing the back of that leg's own side panel
		float rKick = model.rightLeg.xRot, lKick = model.leftLeg.xRot;
		float frontReq = Math.max(0f, -Math.min(rKick, lKick)) + 0.08f; // forward is negative xRot
		float leftReq = Math.max(0f, lKick) * 0.85f, rightReq = Math.max(0f, rKick) * 0.85f;

		for (float acc = dt; acc > 1e-5f; acc -= STEP) {
			float h = Math.min(STEP, acc);
			step(sim.front, tx + turn, tz, h);
			step(sim.left, tx - turn, tz, h);
			step(sim.right, tx - turn, tz, h);
			sim.liftV += (40f * (liftTarget - sim.lift) - 6f * sim.liftV) * h;
			sim.lift += sim.liftV * h;
			// the front panel's outward angle is -z: never less than the forward leg asks for
			push(sim.front, 1, -1f, frontReq);
			push(sim.left, 1, 1f, leftReq);
			push(sim.right, 1, 1f, rightReq);
		}
	}

	/** One time step of a panel's two pendulums toward the wind's angle ({@code tx}, {@code tz}). */
	private static void step(Panel p, float tx, float tz, float h) {
		float[] t = { tx, tz };
		for (int k = 0; k < 2; k++) {
			float aU = 55f * (t[k] - p.up[k]) - 7.5f * p.upV[k];
			p.upV[k] += aU * h;
			p.up[k] += p.upV[k] * h;
			float aL = 22f * (t[k] - p.lo[k]) + 26f * (p.up[k] - p.lo[k]) - 3.6f * p.loV[k];
			p.loV[k] += aL * h;
			p.lo[k] += p.loV[k] * h;
			p.up[k] = Mth.clamp(p.up[k], -1.4f, 1.4f);
			p.lo[k] = Mth.clamp(p.lo[k], -1.5f, 1.5f);
		}
	}

	/** Keeps a panel's angle along axis {@code k} (times {@code sign}) at least {@code req}: a leg shoving the cloth carries it out. */
	private static void push(Panel p, int k, float sign, float req) {
		if (p.up[k] * sign < req) {
			p.up[k] = req * sign;
			if (p.upV[k] * sign < 0f) {
				p.upV[k] = 0f;
			}
		}
		float lreq = req * 0.7f;
		if (p.lo[k] * sign < lreq) {
			p.lo[k] = lreq * sign;
			if (p.loV[k] * sign < 0f) {
				p.loV[k] *= -0.3f; // a little bounce off the shin
			}
		}
	}

	// ---------------------------------------------------------------- the strip

	/**
	 * One panel as a strip of columns hanging from {@code tops} (body-local model pixels) along their outward {@code normals}.
	 * @param front the front panel (clamped in front of the legs); otherwise back-facing columns are clamped behind them
	 * @param phase the flutter's phase offset
	 */
	private static void drawPanel(VertexConsumer vc, PoseStack pose, int light, PlayerModel<?> model, Vector3f[] tops, Vector3f[] normals,
			Panel p, float lift, float length, float[] uv, float shown, float time, float speed, boolean front, float phase) {
		int cols = tops.length;
		ModelPart body = model.body;
		Quaternionf q = new Quaternionf().rotationZYX(body.zRot, body.yRot, body.xRot);
		Vector3f[][] pts = new Vector3f[cols][ROWS + 1];
		float ds = length / ROWS;
		float flutter = 0.035f + 0.2f * speed + 0.12f * lift;
		for (int c = 0; c < cols; c++) {
			Vector3f top = new Vector3f(tops[c]).rotate(q).add(body.x, body.y, body.z);
			Vector3f n = new Vector3f(normals[c]).rotate(q);
			n.y = 0f;
			if (n.lengthSquared() < 1e-4f) {
				n.set(0f, 0f, front ? -1f : 1f);
			}
			n.normalize();
			Vector3f side = new Vector3f(-n.z, 0f, n.x); // along the strip, horizontal
			float outU = p.up[0] * n.x + p.up[1] * n.z, outL = p.lo[0] * n.x + p.lo[1] * n.z;
			float sideU = p.up[0] * side.x + p.up[1] * side.z, sideL = p.lo[0] * side.x + p.lo[1] * side.z;
			Vector3f cur = new Vector3f(top);
			pts[c][0] = new Vector3f(cur);
			for (int r = 1; r <= ROWS; r++) {
				float t = (r - 0.5f) / ROWS;
				float s = (float) Math.pow(t, 1.3);
				float out = Mth.lerp(s, outU, outL) + 0.05f + lift * (0.55f + 0.45f * s)
						+ s * flutter * (Mth.sin(time * 0.38f + c * 0.55f + t * 3.2f + phase) * 0.7f
								+ Mth.sin(time * 0.71f + c * 0.31f + t * 5.1f + phase * 2f) * 0.3f);
				out = Mth.clamp(out, 0f, 1.45f);
				float sd = Mth.lerp(s, sideU, sideL) * 0.8f;
				// a unit step: outward by sin(out), sideways by sin(side), the rest straight down (model +y)
				float hx = n.x * Mth.sin(out) + side.x * Mth.sin(sd);
				float hz = n.z * Mth.sin(out) + side.z * Mth.sin(sd);
				float hl = Mth.sqrt(hx * hx + hz * hz);
				if (hl > 0.985f) {
					hx *= 0.985f / hl;
					hz *= 0.985f / hl;
					hl = 0.985f;
				}
				float hy = Mth.sqrt(Math.max(0f, 1f - hl * hl));
				cur.add(hx * ds, hy * ds, hz * ds);
				pts[c][r] = new Vector3f(cur);
			}
		}
		// keep every row clear of the posed legs; the rows under a pushed row hang from it
		if (front) {
			float acc = 0f;
			for (int r = 1; r <= ROWS; r++) {
				float worst = 0f;
				for (int c = 0; c < cols; c++) {
					Vector3f pt = pts[c][r];
					pt.z += acc;
					worst = Math.min(worst, clearance(model.rightLeg, pt, -1f));
					worst = Math.min(worst, clearance(model.leftLeg, pt, -1f));
				}
				// worst < 0: the row is that far behind a leg's front face; move the whole row (and the rows under it) out
				if (worst < 0f) {
					for (int c = 0; c < cols; c++) {
						pts[c][r].z += worst;
					}
					acc += worst;
				}
			}
		} else {
			for (int c = 0; c < cols; c++) {
				Vector3f n = new Vector3f(normals[c]).rotate(q);
				if (n.z < 0.3f) {
					continue; // the side and front-hip columns are clear of the legs
				}
				float acc = 0f;
				for (int r = 1; r <= ROWS; r++) {
					Vector3f pt = pts[c][r];
					pt.z += acc;
					float need = 0f;
					for (ModelPart leg : new ModelPart[] { model.rightLeg, model.leftLeg }) {
						if (Math.abs(pt.x - leg.x) <= LEG_HALF + 0.3f) {
							need = Math.max(need, -clearance(leg, pt, 1f));
						}
					}
					if (need > 0f) {
						pt.z += need;
						acc += need;
					}
				}
			}
			// soften the step between the pushed back columns and the free side ones
			for (int r = 1; r <= ROWS; r++) {
				for (int c = 1; c < cols - 1; c++) {
					Vector3f n = new Vector3f(normals[c]).rotate(q);
					if (n.z >= 0.3f && n.z < 0.8f) {
						pts[c][r].z = pts[c][r].z * 0.5f + (pts[c - 1][r].z + pts[c + 1][r].z) * 0.25f;
					}
				}
			}
		}
		// the strip, its texture spread by real width along the top edge
		float[] arc = new float[cols];
		for (int c = 1; c < cols; c++) {
			arc[c] = arc[c - 1] + tops[c].distance(tops[c - 1]);
		}
		float total = Math.max(1e-3f, arc[cols - 1]);
		float vSpan = (uv[3] - uv[1]) * shown;
		pose.pushPose();
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		PoseStack.Pose last = pose.last();
		for (int c = 0; c < cols - 1; c++) {
			float u0 = (uv[0] + (uv[2] - uv[0]) * arc[c] / total) / TEX_W;
			float u1 = (uv[0] + (uv[2] - uv[0]) * arc[c + 1] / total) / TEX_W;
			for (int r = 0; r < ROWS; r++) {
				float v0 = (uv[1] + vSpan * r / ROWS) / TEX_H;
				float v1 = (uv[1] + vSpan * (r + 1) / ROWS) / TEX_H;
				MoonKnightCapeLayer.quad(vc, last, light, vec(pts[c][r]), vec(pts[c + 1][r]), vec(pts[c + 1][r + 1]), vec(pts[c][r + 1]), u0, v0, u1, v1);
			}
		}
		pose.popPose();
	}

	private static Vec3 vec(Vector3f v) {
		return new Vec3(v.x, v.y, v.z);
	}

	/**
	 * How far {@code pt} (model pixels) is clear of {@code leg}'s front ({@code face} -1) or back (+1) face at its height, along z:
	 * negative = that far on the wrong side (inside the leg's reach). 0 when the leg isn't at that height or there.
	 */
	private static float clearance(ModelPart leg, Vector3f pt, float face) {
		if (Math.abs(pt.x - leg.x) > LEG_HALF + 0.3f) {
			return 0f;
		}
		float a = leg.xRot;
		float ca = Mth.cos(a), sa = Mth.sin(a);
		if (ca < 0.12f) {
			return 0f;
		}
		float zl = face * LEG_HALF;
		// leg-local (0, L, zl) rotated about x: y = L cos a - zl sin a, z = L sin a + zl cos a
		float l = (pt.y - leg.y + zl * sa) / ca;
		if (l < -0.5f || l > 12.6f) {
			return 0f;
		}
		float faceZ = leg.z + l * sa + zl * ca;
		// front: the cloth must be at faceZ - gap or less (more negative); back: faceZ + gap or more
		return face < 0f ? (faceZ - LEG_GAP) - pt.z : pt.z - (faceZ + LEG_GAP);
	}
}
