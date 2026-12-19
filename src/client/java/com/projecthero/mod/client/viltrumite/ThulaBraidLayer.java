package com.projecthero.mod.client.viltrumite;

import java.util.Map;
import java.util.WeakHashMap;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.viltrumite.ViltrumKind;
import com.projecthero.mod.viltrumite.ViltrumiteBossEntity;
import com.projecthero.mod.viltrumite.ViltrumiteEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.8: Thula's braid, a real 3D plait on the player model (her skin's painted braid was removed), ending in a <b>blade</b>. It is a
 * chain of short tapering links ({@link #N} braid points, each link a lumpy six-sided tube in {@code thula_braid.png}: grey plait, a dark
 * wrap where the blade is tied on), then the blade: a silver, double-edged dagger about a forearm long ({@link #BLADE}), two more points
 * on the chain held straight, so it hinges at the tie and swings with the braid.
 * <ul>
 * <li><b>At rest</b> (hovering still, standing, cutscenes) it lies on its <b>wrap path</b> ({@link #PATH}): from the back of her head forward
 * over her left shoulder, a loose coil across the front of her neck and upper chest, back over the right shoulder, then hanging down her back
 * to the knee, the blade hanging point-down to her ankle. Each link springs to its place on the path (heavily damped, so it lags a turn a
 * little and never bounces).</li>
 * <li><b>Fighting and moving</b> (flying, dashing, any attack pose, getting hit; and for 1.5 s after) the spring lets go from the tip back to
 * the root and it is a free <b>Verlet rope</b> in the world: gravity, air drag that grows with speed (so it hangs, trails, then streams
 * straight out behind at flying speed, the blade trailing point-back), a ripple in the wind, swing and lag on turns. Going back to rest it
 * wraps up again root first. The blend is eased both ways, so it never snaps.</li>
 * <li><b>Braid Lash</b> ({@link ViltrumiteBossEntity#lashTarget}): through the wind-up the braid whirls round over her head, then on the
 * strike it is flung at the target so the blade snaps out at it (the server deals the hit).</li>
 * </ul>
 * The rope keeps out of her head, body, arms and legs (each a box in that part's own posed frame, pushed out along the shallowest side) and
 * off the ground below her. The points live in world space (so her motion is what moves them) and are brought into the model's frame each
 * frame through the layer's pose matrix, so her size, lean and hover bob all come along. State is per entity, client only, weak-keyed: no
 * clean-up needed on a world change.
 */
public final class ThulaBraidLayer extends RenderLayer<ViltrumiteEntity, ViltrumiteRenderer.Model> {
	static final ResourceLocation TEX = ProjectHeroMod.id("textures/entity/viltrumite/thula_braid.png");

	/**
	 * The wrap path, in model units (blocks before her scale; y down, -z is her front, +x her left). Point 0 is the nape, in the head's own
	 * frame (it turns with her head); the rest are in the body's frame. Clear of the head (hat layer +-0.281), the shoulders (arm tops at y 0)
	 * and the chest (z -0.141) for a plait 0.053 thick at the root.
	 */
	private static final float[][] PATH = {
			{ 0f, -0.14f, 0.335f }, // nape (head frame)
			{ 0.17f, -0.085f, 0.34f }, //
			{ 0.34f, -0.075f, 0.155f }, // over her left shoulder
			{ 0.36f, -0.072f, -0.05f }, //
			{ 0.31f, 0.02f, -0.21f }, // round the front
			{ 0.145f, 0.105f, -0.215f }, //
			{ -0.03f, 0.13f, -0.215f }, // the low point of the coil on her chest
			{ -0.195f, 0.09f, -0.212f }, //
			{ -0.32f, 0.0f, -0.135f }, //
			{ -0.36f, -0.072f, 0.03f }, // over her right shoulder
			{ -0.3f, -0.03f, 0.205f }, //
			{ -0.145f, 0.12f, 0.205f }, // down her back
			{ -0.05f, 0.36f, 0.2f }, //
			{ 0f, 0.62f, 0.195f }, //
			{ 0f, 0.82f, 0.2f }, //
			{ 0f, 0.98f, 0.205f }, // the knee: the blade hangs on from here
	};
	/** Braid points (the last one is where the blade is tied on), all points (the blade adds its middle and its tip), and the resting places. */
	static final int N, M;
	static final float SEG;
	/** The blade's length (model units), and each of its two links. */
	static final float BLADE = 0.44f, HALF = BLADE / 2f;
	private static final float[][] REST;
	/** Where the hanging part (behind her) starts. */
	private static final int HANG;

	static {
		// a Catmull-Rom curve through the path, then evenly spaced by arc length (links of about 0.075)
		int dense = 600;
		float[][] d = new float[dense + 1][];
		for (int i = 0; i <= dense; i++) {
			d[i] = catmull((float) i / dense * (PATH.length - 1));
		}
		float[] acc = new float[dense + 1];
		for (int i = 1; i <= dense; i++) {
			acc[i] = acc[i - 1] + dist(d[i], d[i - 1]);
		}
		float len = acc[dense];
		N = Math.round(len / 0.075f) + 1;
		M = N + 2;
		SEG = len / (N - 1);
		REST = new float[M][];
		int j = 0;
		for (int i = 0; i < N; i++) {
			float want = i * SEG;
			while (j < dense - 1 && acc[j + 1] < want) {
				j++;
			}
			float t = acc[j + 1] - acc[j] < 1e-6f ? 0 : (want - acc[j]) / (acc[j + 1] - acc[j]);
			REST[i] = lerp(d[j], d[j + 1], Mth.clamp(t, 0, 1));
		}
		REST[0] = PATH[0].clone();
		// the blade hangs point-down from the tie, a touch out from her calves
		float[] tie = REST[N - 1];
		float by = 1f, bz = 0.06f, bl = (float) Math.sqrt(by * by + bz * bz);
		REST[N] = new float[] { tie[0], tie[1] + by * HALF / bl, tie[2] + bz * HALF / bl };
		REST[N + 1] = new float[] { tie[0], tie[1] + by * BLADE / bl, tie[2] + bz * BLADE / bl };
		int h = N - 1;
		for (int i = 0; i < N; i++) {
			if (REST[i][1] > 0.15f && REST[i][2] > 0.15f) {
				h = i;
				break;
			}
		}
		HANG = h;
	}

	private static final float GRAVITY = 14f, STEP = 1f / 120f;
	/** The Braid Lash on the client: the whirl while she winds up, then the fling at the target (seconds, from the server's tick counts). */
	private static final float LASH_WIND = 14 / 20f, LASH_FLING = 6 / 20f;

	/** Per Thula: the chain in world space and its easing. Weak keys, render thread only. */
	private static final Map<ViltrumiteEntity, Braid> STATES = new WeakHashMap<>();

	static final class Braid {
		final double[] x = new double[M], y = new double[M], z = new double[M], ox = new double[M], oy = new double[M], oz = new double[M];
		float wrap = 1f;
		/** When it was last moving or fighting (real time, so it counts down off screen too); when the current lash began, and at whom. */
		long nanos, activeNanos, lashNanos;
		int lashId = -1;
		boolean live;
	}

	public ThulaBraidLayer(RenderLayerParent<ViltrumiteEntity, ViltrumiteRenderer.Model> parent) {
		super(parent);
	}

	/** Moving or fighting: the braid unwraps and flows. */
	static boolean active(ViltrumiteEntity e) {
		double vx = e.getX() - e.xo, vy = e.getY() - e.yo, vz = e.getZ() - e.zo;
		int p = e.pose();
		return vx * vx + vy * vy + vz * vz > 0.09 * 0.09 || e.hurtTime > 0 || lashing(e) >= 0
				|| !(p == ViltrumiteEntity.POSE_HOVER || p == ViltrumiteEntity.POSE_CROSSED || p == ViltrumiteEntity.POSE_KNEEL);
	}

	private static int lashing(ViltrumiteEntity e) {
		return e instanceof ViltrumiteBossEntity b ? b.lashTarget() : -1;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, ViltrumiteEntity e, float limbSwing, float limbSwingAmount, float pt,
			float age, float headYaw, float headPitch) {
		if (e.kind() != ViltrumKind.THULA || e.isInvisible()) {
			return;
		}
		ViltrumiteRenderer.Model m = getParentModel();
		Matrix4f head = local(m.head);
		Parts parts = new Parts(m, e.slim());
		float time = age + pt;
		float[] mx = new float[M], my = new float[M], mz = new float[M];

		Matrix4f toCam = new Matrix4f(pose.last().pose());
		Matrix4f toModel = new Matrix4f(toCam).invert();
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		Vector3f anchor = head.transformPosition(new Vector3f(PATH[0][0], PATH[0][1], PATH[0][2]));
		Vector3f anchorCam = toCam.transformPosition(new Vector3f(anchor));
		Vec3 anchorWorld = cam.add(anchorCam.x, anchorCam.y, anchorCam.z);
		// drawn away from the world (an inventory or menu preview): no physics, just the wrap
		boolean inWorld = e.level() == Minecraft.getInstance().level && anchorWorld.distanceToSqr(e.position()) < 64;

		Braid b = STATES.computeIfAbsent(e, k -> new Braid());
		long now = System.nanoTime();
		float dt = b.nanos == 0 ? 0 : Math.min(0.1f, (now - b.nanos) / 1.0e9f);
		boolean stale = b.nanos == 0 || (now - b.nanos) > 500_000_000L;
		b.nanos = now;

		if (!inWorld) {
			for (int i = 0; i < M; i++) {
				Vector3f r = rest(i, anchor, time);
				mx[i] = r.x;
				my[i] = r.y;
				mz[i] = r.z;
			}
			draw(pose, buffers, light, e, mx, my, mz);
			return;
		}
		// the lash: when it began (client side, from the moment the server names a target)
		int lash = lashing(e);
		if (lash >= 0 && b.lashId < 0) {
			b.lashNanos = now;
		}
		b.lashId = lash;
		float lashT = lash >= 0 ? (now - b.lashNanos) / 1.0e9f : -1f;
		Entity lashAt = lash >= 0 ? e.level().getEntity(lash) : null;
		// ease the wrap: unwrapping is quick, wrapping back up is slower
		if (active(e)) {
			b.activeNanos = now;
		}
		float target = b.activeNanos != 0 && now - b.activeNanos < 1_500_000_000L ? 0f : 1f;
		b.wrap += (target - b.wrap) * (1f - (float) Math.exp(-dt * (target < b.wrap ? 3.2f : 1.4f)));

		if (stale || !b.live || far(b, anchorWorld)) {
			// (re)start: on the wrap path if wrapped, else hanging straight back from the nape
			b.wrap = target;
			for (int i = 0; i < M; i++) {
				float along = i < N ? i * SEG : (N - 1) * SEG + (i - N + 1) * HALF;
				Vector3f r = target > 0.5f ? rest(i, anchor, time) : new Vector3f(anchor.x, anchor.y + along * 0.8f, anchor.z + along * 0.6f);
				Vector3f w = toCam.transformPosition(r);
				b.x[i] = b.ox[i] = cam.x + w.x;
				b.y[i] = b.oy[i] = cam.y + w.y;
				b.z[i] = b.oz[i] = cam.z + w.z;
			}
			b.live = true;
		}

		// into the model's frame (her motion since last frame is now the links' lag)
		float[] px = new float[M], py = new float[M], pz = new float[M];
		Vector3f t = new Vector3f();
		for (int i = 0; i < M; i++) {
			toModel.transformPosition(t.set((float) (b.x[i] - cam.x), (float) (b.y[i] - cam.y), (float) (b.z[i] - cam.z)));
			mx[i] = t.x;
			my[i] = t.y;
			mz[i] = t.z;
			toModel.transformPosition(t.set((float) (b.ox[i] - cam.x), (float) (b.oy[i] - cam.y), (float) (b.oz[i] - cam.z)));
			px[i] = t.x;
			py[i] = t.y;
			pz[i] = t.z;
		}
		Vector3f g = toModel.transformDirection(new Vector3f(0, -GRAVITY, 0));
		Vector3f side = toModel.transformDirection(new Vector3f(1, 0, 0)).normalize();
		double vx = e.getX() - e.xo, vy = e.getY() - e.yo, vz = e.getZ() - e.zo;
		float speed = (float) Math.sqrt(vx * vx + vy * vy + vz * vz) * 20f; // blocks a second
		// the ground below her, as a plane in the model's frame: up . p + c >= floor
		Vector3f up = new Vector3f(toCam.m01(), toCam.m11(), toCam.m21());
		float upLen2 = up.lengthSquared();
		double groundY = ground(e);
		float floorC = (float) (toCam.m31() + cam.y - groundY);
		float scale = (float) Math.sqrt(upLen2);
		// the lash target in the model's frame
		Vector3f lashAim = null;
		if (lashAt != null) {
			Vec3 at = lashAt.getPosition(pt).add(0, lashAt.getBbHeight() * 0.6, 0);
			lashAim = toModel.transformPosition(new Vector3f((float) (at.x - cam.x), (float) (at.y - cam.y), (float) (at.z - cam.z)));
		}

		float[] w = new float[M];
		for (int i = 0; i < M; i++) {
			// the spring lets go from the tip first and takes hold from the root first
			float s = (float) Math.min(i, N - 1) / (N - 1);
			w[i] = smooth(Mth.clamp(b.wrap * 1.7f - s * 0.7f, 0f, 1f));
		}
		Vector3f[] rest = new Vector3f[M];
		for (int i = 0; i < M; i++) {
			rest[i] = rest(i, anchor, time);
		}

		int steps = Math.max(1, Math.min(12, (int) Math.ceil(dt / STEP)));
		float h = dt / steps;
		Vector3f extra = new Vector3f();
		for (int st = 0; st < steps && dt > 0; st++) {
			for (int i = 1; i < M; i++) {
				float vxm = mx[i] - px[i], vym = my[i] - py[i], vzm = mz[i] - pz[i];
				float v = (float) Math.sqrt(vxm * vxm + vym * vym + vzm * vzm) / Math.max(h, 1e-4f) * scale; // world blocks a second
				float drag = 1.4f + Math.min(v, 30f) * 0.17f + w[i] * 30f;
				float keep = (float) Math.exp(-drag * h);
				float s = (float) i / (M - 1);
				float ripple = Mth.sin(time * 0.45f - i * 0.55f) * Math.min(speed, 20f) * 0.6f * (1 - w[i]) * s;
				lashForce(extra.zero(), s, lashT, lashAim, anchor, mx[i], my[i], mz[i]);
				px[i] = mx[i];
				py[i] = my[i];
				pz[i] = mz[i];
				mx[i] += vxm * keep + (g.x + side.x * ripple + extra.x) * h * h;
				my[i] += vym * keep + (g.y + side.y * ripple + extra.y) * h * h;
				mz[i] += vzm * keep + (g.z + side.z * ripple + extra.z) * h * h;
				if (w[i] > 0) {
					float k = (1f - (float) Math.exp(-h * 40f)) * w[i];
					mx[i] += (rest[i].x - mx[i]) * k;
					my[i] += (rest[i].y - my[i]) * k;
					mz[i] += (rest[i].z - mz[i]) * k;
				}
			}
			mx[0] = px[0] = anchor.x;
			my[0] = py[0] = anchor.y;
			mz[0] = pz[0] = anchor.z;
			for (int it = 0; it < 6; it++) {
				for (int i = 1; i < M; i++) {
					float dx = mx[i] - mx[i - 1], dy = my[i] - my[i - 1], dz = mz[i] - mz[i - 1];
					float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
					if (l < 1e-6f) {
						continue;
					}
					float f = (l - (i < N ? SEG : HALF)) / l;
					if (i == 1) {
						mx[i] -= dx * f;
						my[i] -= dy * f;
						mz[i] -= dz * f;
					} else {
						mx[i] -= dx * f * 0.5f;
						my[i] -= dy * f * 0.5f;
						mz[i] -= dz * f * 0.5f;
						mx[i - 1] += dx * f * 0.5f;
						my[i - 1] += dy * f * 0.5f;
						mz[i - 1] += dz * f * 0.5f;
					}
				}
				// the blade is steel: its tip stays in line with the tie and its middle (it only hinges at the tie)
				int a = N - 1, c = N;
				float ex = mx[c] - mx[a], ey = my[c] - my[a], ez = mz[c] - mz[a];
				float el = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
				if (el > 1e-6f) {
					float k = 0.85f;
					mx[c + 1] += (mx[a] + ex / el * BLADE - mx[c + 1]) * k;
					my[c + 1] += (my[a] + ey / el * BLADE - my[c + 1]) * k;
					mz[c + 1] += (mz[a] + ez / el * BLADE - mz[c + 1]) * k;
				}
				for (int i = 1; i < M; i++) {
					t.set(mx[i], my[i], mz[i]);
					float r = i < N ? radius(i) : 0.03f;
					parts.push(t, r, i >= 3);
					// the ground
					if (upLen2 > 1e-8f && !Double.isNaN(groundY)) {
						float above = up.x * t.x + up.y * t.y + up.z * t.z + floorC; // world height above the ground
						float min = r * scale + 0.01f;
						if (above < min) {
							t.add(new Vector3f(up).mul((min - above) / upLen2));
						}
					}
					mx[i] = t.x;
					my[i] = t.y;
					mz[i] = t.z;
				}
				mx[0] = anchor.x;
				my[0] = anchor.y;
				mz[0] = anchor.z;
			}
		}

		// back to the world
		for (int i = 0; i < M; i++) {
			toCam.transformPosition(t.set(mx[i], my[i], mz[i]));
			b.x[i] = cam.x + t.x;
			b.y[i] = cam.y + t.y;
			b.z[i] = cam.z + t.z;
			toCam.transformPosition(t.set(px[i], py[i], pz[i]));
			b.ox[i] = cam.x + t.x;
			b.oy[i] = cam.y + t.y;
			b.oz[i] = cam.z + t.z;
		}
		draw(pose, buffers, light, e, mx, my, mz);
	}

	/**
	 * The Braid Lash's push on a point {@code s} of the way down the chain (model units a second squared): while she winds up, the outer two
	 * thirds whirl round in a wide ring over her head; on the strike, they are flung hard at the target so the blade snaps out at it.
	 */
	private static void lashForce(Vector3f out, float s, float lashT, Vector3f aim, Vector3f anchor, float x, float y, float z) {
		if (lashT < 0 || s < 0.3f) {
			return;
		}
		float k = (s - 0.3f) / 0.7f;
		if (lashT < LASH_WIND) {
			float theta = lashT * 13f - k * 1.6f, ring = 0.35f + 1.7f * k;
			float tx = anchor.x + Mth.cos(theta) * ring, ty = anchor.y - 0.45f - k * 0.3f, tz = anchor.z + Mth.sin(theta) * ring;
			float grow = Math.min(1f, lashT / 0.25f);
			out.set(tx - x, ty - y, tz - z).mul(70f * k * grow);
		} else if (lashT < LASH_WIND + LASH_FLING && aim != null) {
			out.set(aim.x - x, aim.y - y, aim.z - z);
			float l = out.length();
			if (l > 1e-4f) {
				out.mul(380f * k * k / l);
			}
		}
	}

	private static boolean far(Braid b, Vec3 anchor) {
		double dx = b.x[0] - anchor.x, dy = b.y[0] - anchor.y, dz = b.z[0] - anchor.z;
		return dx * dx + dy * dy + dz * dz > 36 || Double.isNaN(b.x[M - 1]);
	}

	/** The top of the first solid block below her feet (within 6), or NaN. */
	private static double ground(ViltrumiteEntity e) {
		BlockPos.MutableBlockPos p = BlockPos.containing(e.getX(), e.getY() + 0.5, e.getZ()).mutable();
		for (int i = 0; i < 7; i++) {
			VoxelShape s = e.level().getBlockState(p).getCollisionShape(e.level(), p);
			if (!s.isEmpty()) {
				return p.getY() + s.max(net.minecraft.core.Direction.Axis.Y);
			}
			p.move(0, -1, 0);
		}
		return Double.NaN;
	}

	/** Point {@code i}'s place on the wrap path (model frame): the first links pulled along with the nape, the hanging part swaying a little. */
	private static Vector3f rest(int i, Vector3f anchor, float time) {
		float[] r = REST[i];
		Vector3f v = new Vector3f(r[0], r[1], r[2]);
		if (i < 4) {
			float k = 1f - i / 4f;
			v.add((anchor.x - PATH[0][0]) * k, (anchor.y - PATH[0][1]) * k, (anchor.z - PATH[0][2]) * k);
		}
		if (i == 0) {
			v.set(anchor);
		}
		if (i > HANG) {
			float s = (float) (i - HANG) / Math.max(1, M - 1 - HANG);
			v.x += Mth.sin(time * 0.07f + Math.min(i, N - 1) * 0.15f) * 0.035f * s;
			v.z += (Mth.sin(time * 0.05f + 1.3f) * 0.5f + 0.5f) * 0.025f * s;
		}
		return v;
	}

	/** The plait's thickness (braid points only): thick at the root, tapering to the tie, where the dark wrap is a little fuller. */
	static float radius(int i) {
		float s = (float) i / (N - 1);
		if (i >= N - 2) {
			return 0.04f; // the wrap that ties the blade on
		}
		return 0.053f - s * 0.017f;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	private static final int SIDES = 6;

	private static void draw(PoseStack pose, MultiBufferSource buffers, int light, ViltrumiteEntity e, float[] x, float[] y, float[] z) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
		int overlay = LivingEntityRenderer.getOverlayCoords(e, 0f);
		PoseStack.Pose p = pose.last();
		// a frame carried down the chain (parallel transport) so the tube never twists or flips
		Vector3f[] pos = new Vector3f[N], nrm = new Vector3f[N], bin = new Vector3f[N];
		for (int i = 0; i < N; i++) {
			pos[i] = new Vector3f(x[i], y[i], z[i]);
		}
		Vector3f n = null;
		for (int i = 0; i < N; i++) {
			Vector3f tan = new Vector3f(pos[Math.min(N - 1, i + 1)]).sub(pos[Math.max(0, i - 1)]);
			if (tan.lengthSquared() < 1e-10f) {
				tan.set(0, 1, 0);
			}
			tan.normalize();
			if (n == null) {
				n = Math.abs(tan.x) < 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1);
			}
			n = new Vector3f(n).sub(new Vector3f(tan).mul(n.dot(tan)));
			if (n.lengthSquared() < 1e-10f) {
				n = Math.abs(tan.x) < 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1);
				n.sub(new Vector3f(tan).mul(n.dot(tan)));
			}
			n.normalize();
			nrm[i] = n;
			bin[i] = new Vector3f(tan).cross(n).normalize();
		}
		for (int i = 0; i < N - 1; i++) {
			float r0 = radius(i), r1 = radius(i + 1);
			// each link: narrow where it meets the next, full in the middle (the plait's lumps), turned half a side so the lumps alternate
			Vector3f mid = new Vector3f(pos[i]).add(pos[i + 1]).mul(0.5f);
			Vector3f mn = new Vector3f(nrm[i]).add(nrm[i + 1]).normalize(), mb = new Vector3f(bin[i]).add(bin[i + 1]).normalize();
			boolean wrap = i >= N - 2;
			float rm = (r0 + r1) * 0.5f * (wrap ? 1.0f : 1.16f);
			float u0 = wrap ? 0.5f : 0f, u1 = wrap ? 0.75f : 0.5f;
			float twist = (i % 2) * (Mth.PI / SIDES);
			ring(vc, p, light, overlay, pos[i], nrm[i], bin[i], r0, twist, 0f, mid, mn, mb, rm, twist, 0.5f, u0, u1);
			ring(vc, p, light, overlay, mid, mn, mb, rm, twist, 0.5f, pos[i + 1], nrm[i + 1], bin[i + 1], r1, twist, 1f, u0, u1);
		}
		// the end cap of the wrap, then the blade
		Vector3f tie = pos[N - 1];
		Vector3f tip = new Vector3f(x[M - 1], y[M - 1], z[M - 1]);
		Vector3f axis = new Vector3f(tip).sub(tie);
		if (axis.lengthSquared() < 1e-8f) {
			axis.set(0, 1, 0);
		}
		axis.normalize();
		Vector3f wide = new Vector3f(nrm[N - 1]).sub(new Vector3f(axis).mul(nrm[N - 1].dot(axis)));
		if (wide.lengthSquared() < 1e-8f) {
			wide = Math.abs(axis.x) < 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1);
			wide.sub(new Vector3f(axis).mul(wide.dot(axis)));
		}
		wide.normalize();
		Vector3f thick = new Vector3f(axis).cross(wide).normalize();
		cap(vc, p, light, overlay, tie, axis, nrm[N - 1], bin[N - 1], radius(N - 1));
		blade(vc, p, light, overlay, tie, axis, wide, thick, BLADE);
	}

	/** One band of the tube between two rings. */
	private static void ring(VertexConsumer vc, PoseStack.Pose p, int light, int overlay, Vector3f c0, Vector3f n0, Vector3f b0, float r0, float a0, float v0,
			Vector3f c1, Vector3f n1, Vector3f b1, float r1, float a1, float v1, float u0, float u1) {
		for (int k = 0; k < SIDES; k++) {
			float t0 = k * Mth.TWO_PI / SIDES, t1 = (k + 1) * Mth.TWO_PI / SIDES;
			float ua = u0 + (u1 - u0) * k / SIDES, ub = u0 + (u1 - u0) * (k + 1) / SIDES;
			Vector3f d00 = dir(n0, b0, t0 + a0), d01 = dir(n0, b0, t1 + a0), d10 = dir(n1, b1, t0 + a1), d11 = dir(n1, b1, t1 + a1);
			vert(vc, p, light, overlay, new Vector3f(d00).mul(r0).add(c0), d00, ua, v0);
			vert(vc, p, light, overlay, new Vector3f(d10).mul(r1).add(c1), d10, ua, v1);
			vert(vc, p, light, overlay, new Vector3f(d11).mul(r1).add(c1), d11, ub, v1);
			vert(vc, p, light, overlay, new Vector3f(d01).mul(r0).add(c0), d01, ub, v0);
		}
	}

	/** The flat end of the dark wrap, where the blade comes out. */
	private static void cap(VertexConsumer vc, PoseStack.Pose p, int light, int overlay, Vector3f c, Vector3f axis, Vector3f n, Vector3f b, float r) {
		for (int k = 0; k < SIDES; k += 2) {
			Vector3f d0 = dir(n, b, k * Mth.TWO_PI / SIDES), d1 = dir(n, b, (k + 1) * Mth.TWO_PI / SIDES), d2 = dir(n, b, (k + 2) * Mth.TWO_PI / SIDES);
			vert(vc, p, light, overlay, new Vector3f(c), axis, 0.62f, 0.5f);
			vert(vc, p, light, overlay, new Vector3f(d0).mul(r).add(c), axis, 0.55f, 0.2f);
			vert(vc, p, light, overlay, new Vector3f(d1).mul(r).add(c), axis, 0.62f, 0.2f);
			vert(vc, p, light, overlay, new Vector3f(d2).mul(r).add(c), axis, 0.7f, 0.2f);
		}
	}

	/**
	 * The blade: double-edged, diamond in section (two edges along {@code wide}, a raised ridge along {@code thick}), narrow at the tie,
	 * widest a fifth of the way down, then tapering to the point. Steel from the right quarter of the texture.
	 */
	private static void blade(VertexConsumer vc, PoseStack.Pose p, int light, int overlay, Vector3f base, Vector3f axis, Vector3f wide, Vector3f thick,
			float len) {
		float[] at = { 0f, 0.06f, 0.22f, 0.7f, 1f };
		float[] hw = { 0.022f, 0.03f, 0.05f, 0.032f, 0f };
		float ridge = 0.013f;
		for (int k = 0; k < at.length - 1; k++) {
			Vector3f c0 = new Vector3f(axis).mul(at[k] * len).add(base), c1 = new Vector3f(axis).mul(at[k + 1] * len).add(base);
			float w0 = hw[k], w1 = hw[k + 1], v0 = at[k], v1 = at[k + 1];
			for (int sx = -1; sx <= 1; sx += 2) {
				for (int sy = -1; sy <= 1; sy += 2) {
					// one facet: from the edge (sx) to the ridge (sy)
					Vector3f e0 = new Vector3f(wide).mul(sx * w0).add(c0), e1 = new Vector3f(wide).mul(sx * w1).add(c1);
					Vector3f r0 = new Vector3f(thick).mul(sy * ridge * Math.min(1f, w0 / 0.03f)).add(c0),
							r1 = new Vector3f(thick).mul(sy * ridge * Math.min(1f, w1 / 0.03f)).add(c1);
					Vector3f fn = new Vector3f(wide).mul(sx * ridge).add(new Vector3f(thick).mul(sy * 0.05f)).normalize();
					float ue = 0.75f, ur = 0.875f + 0.06f * sy;
					vert(vc, p, light, overlay, e0, fn, ue, v0);
					vert(vc, p, light, overlay, e1, fn, ue, v1);
					vert(vc, p, light, overlay, r1, fn, ur, v1);
					vert(vc, p, light, overlay, r0, fn, ur, v0);
				}
			}
		}
	}

	private static Vector3f dir(Vector3f n, Vector3f b, float a) {
		return new Vector3f(n).mul(Mth.cos(a)).add(new Vector3f(b).mul(Mth.sin(a)));
	}

	private static void vert(VertexConsumer vc, PoseStack.Pose p, int light, int overlay, Vector3f v, Vector3f nrm, float u, float vv) {
		vc.addVertex(p, v.x, v.y, v.z).setColor(255, 255, 255, 255).setUv(u, vv).setOverlay(overlay).setLight(light).setNormal(p, nrm.x, nrm.y, nrm.z);
	}

	// ------------------------------------------------------------------------------------------------ her body, for collisions

	/** The posed part's frame (model units), as {@link ModelPart#translateAndRotate} gives it. */
	private static Matrix4f local(ModelPart part) {
		PoseStack s = new PoseStack();
		part.translateAndRotate(s);
		return new Matrix4f(s.last().pose());
	}

	/** Her head, body, arms and legs as boxes in their own posed frames. */
	static final class Parts {
		private final Matrix4f[] to = new Matrix4f[6], from = new Matrix4f[6];
		private final float[][] box;

		Parts(ViltrumiteRenderer.Model m, boolean slim) {
			ModelPart[] ps = { m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg };
			for (int i = 0; i < 6; i++) {
				to[i] = local(ps[i]);
				from[i] = new Matrix4f(to[i]).invert();
			}
			float a = slim ? 3 : 4;
			// {minX, minY, minZ, maxX, maxY, maxZ, outer layer} in pixels
			box = new float[][] { { -4, -8, -4, 4, 0, 4, 0.5f }, { -4, 0, -2, 4, 12, 2, 0.25f }, { 1 - a, -2, -2, 1, 10, 2, 0.25f },
					{ -1, -2, -2, a - 1, 10, 2, 0.25f }, { -2, 0, -2, 2, 12, 2, 0.25f }, { -2, 0, -2, 2, 12, 2, 0.25f } };
		}

		/** Push {@code p} (model frame) out of every part, by {@code r} plus the skin's outer layer. */
		void push(Vector3f p, float r, boolean withHead) {
			Vector3f l = new Vector3f();
			for (int i = withHead ? 0 : 1; i < 6; i++) {
				from[i].transformPosition(l.set(p));
				float[] bx = box[i];
				float pad = r + bx[6] / 16f;
				float x0 = bx[0] / 16f - pad, y0 = bx[1] / 16f - pad, z0 = bx[2] / 16f - pad, x1 = bx[3] / 16f + pad, y1 = bx[4] / 16f + pad,
						z1 = bx[5] / 16f + pad;
				if (l.x <= x0 || l.x >= x1 || l.y <= y0 || l.y >= y1 || l.z <= z0 || l.z >= z1) {
					continue;
				}
				float[] d = { l.x - x0, x1 - l.x, l.y - y0, y1 - l.y, l.z - z0, z1 - l.z };
				int best = 0;
				for (int k = 1; k < 6; k++) {
					if (d[k] < d[best]) {
						best = k;
					}
				}
				switch (best) {
					case 0 -> l.x = x0;
					case 1 -> l.x = x1;
					case 2 -> l.y = y0;
					case 3 -> l.y = y1;
					case 4 -> l.z = z0;
					default -> l.z = z1;
				}
				to[i].transformPosition(p.set(l));
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ maths

	private static float smooth(float t) {
		return t * t * (3 - 2 * t);
	}

	private static float dist(float[] a, float[] b) {
		float dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
		return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private static float[] lerp(float[] a, float[] b, float t) {
		return new float[] { a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t };
	}

	private static float[] catmull(float f) {
		int n = PATH.length;
		int i = Math.min(n - 2, (int) Math.floor(f));
		float t = f - i;
		float[] p0 = PATH[Math.max(0, i - 1)], p1 = PATH[i], p2 = PATH[i + 1], p3 = PATH[Math.min(n - 1, i + 2)];
		float[] o = new float[3];
		for (int k = 0; k < 3; k++) {
			o[k] = 0.5f * (2 * p1[k] + (-p0[k] + p2[k]) * t + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * t * t
					+ (-p0[k] + 3 * p1[k] - 3 * p2[k] + p3[k]) * t * t * t);
		}
		return o;
	}
}
