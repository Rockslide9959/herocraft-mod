package com.projecthero.mod.client.shangchi;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;

/** v0.18.11 Shang-Chi: the rings on his forearms, on the player model; it also notes where the arms and feet are for the ones in the air. */
final class RingLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	/** Set between the start of the world and the end of its entities: only then is the pose a place in the world. */
	static boolean inWorld;
	static net.minecraft.world.phys.Vec3 camera = net.minecraft.world.phys.Vec3.ZERO;

	RingLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float swing, float amount, float partial, float age, float yaw,
			float pitch) {
		if (!ShangChi.hasRings(p)) {
			return;
		}
		RingFlight.Track t = RingFlight.track(p);
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
		if (t.seen == null) {
			RingFlight.update(p, t, partial);
		}
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		for (int a = 0; a < 2; a++) {
			boolean right = a == 0;
			pose.pushPose();
			limb(pose, right ? m.rightArm : m.leftArm, right ? JointedLimbs.RIGHT_ARM : JointedLimbs.LEFT_ARM);
			if (inWorld) {
				t.arm[a].set(pose.last().pose());
				t.cam[a] = camera;
				t.armAt[a] = ShangClock.now();
				t.slim = slim;
				t.zoom = 1;
			}
			if (!p.isInvisible()) {
				onArm(pose, buffers, light, t, right, RingFit.take(getTextureLocation(p), m, right, slim), p.distanceToSqr(camera) > 24 * 24 && inWorld);
			}
			pose.popPose();
			if (inWorld) {
				pose.pushPose();
				limb(pose, right ? m.rightLeg : m.leftLeg, right ? JointedLimbs.RIGHT_LEG : JointedLimbs.LEFT_LEG);
				t.foot[a].set(pose.last().pose());
				t.footCam = camera;
				t.footAt = ShangClock.now();
				pose.popPose();
			}
		}
	}

	/** Into the lower half of a limb. */
	static void limb(PoseStack pose, ModelPart part, int limb) {
		part.translateAndRotate(pose);
		Quaternionf j = JointedLimbs.joint(limb);
		if (j != null) {
			float y = JointedLimbs.jointY(limb) / 16f;
			pose.translate(0, y, 0);
			pose.mulPose(j);
			pose.translate(0, -y, 0);
		}
	}

	/** The rings of one arm that are on it (or sliding along it), in the arm's own space. */
	static void onArm(PoseStack pose, MultiBufferSource buffers, int light, RingFlight.Track t, boolean right, RingFit.Arm arm, boolean far) {
		float time = (float) ShangClock.now();
		for (int i = 0; i < RingsState.COUNT; i++) {
			int k = i % RingsState.PER_ARM;
			RingFlight.View v = t.views[i];
			if (!v.onArm || v.right != right) { // (the Dragon Palm has all ten on one arm)
				continue;
			}
			// close round whatever is on the arm there; past the hand they round out
			float y = v.y, slot = RingFlight.SLOT[k], open = Mth.clamp((v.grow - 1) / 0.35f, 0, 1);
			RingFit.Box b = arm.at(y, BAND);
			if (y < slot && y > slot - 1) { // slipping a little past its place it stops at the edge of a sleeve
				RingFit.Box own = arm.at(slot, BAND);
				if (b.hx() + b.hz() > own.hx() + own.hz() + 0.2f) {
					y = slot;
					b = own;
				}
			}
			float round = (Math.max(b.hx(), b.hz()) + 0.4f) * v.grow, lean = 0.5f * Math.abs(v.tilt);
			float rx = Mth.lerp(open, snug(b.hx()) + lean, round), rz = Mth.lerp(open, snug(b.hz()) + lean, round);
			RingWorld.widest = Math.max(RingWorld.widest, 2 * (Math.max(rx, rz) + 0.35f) / 16f);
			pose.pushPose();
			pose.translate(b.x() / 16f, y / 16f, b.z() / 16f);
			if (v.tilt != 0) {
				pose.mulPose(Axis.XP.rotation(v.tilt));
				pose.mulPose(Axis.ZP.rotation(v.tilt * 0.6f));
			}
			RingMesh.draw(pose.last(), buffers, light, t.ink, rx / 16f, rz / 16f, 0.30f / 16f, Mth.lerp(open, 0.41f, 0.6f) / 16f, 1 - open, v.heat, i, time, v.spin, far);
			pose.popPose();
		}
		if (!far) {
			float hot = 0;
			for (RingFlight.View v : t.views) {
				hot = Math.max(hot, v.onArm && v.right == right ? v.heat : 0);
			}
			arcs(pose, buffers, t.ink, right, arm, (hot - 0.45f) / 0.55f, time);
		}
	}

	/** Half a ring's height, and what its hole needs round an arm that thick (its corners are a little round). */
	static final float BAND = 0.42f;

	static float snug(float half) {
		return half + RingFit.CLEAR + 0.03f * Math.max(0, half - 2);
	}

	/** While they glow, small arcs jump along the forearm from ring to ring and on to the hand. */
	static void arcs(PoseStack pose, MultiBufferSource buffers, RingInk ink, boolean right, RingFit.Arm arm, float on, float time) {
		if (on <= 0.05f) {
			return;
		}
		com.mojang.blaze3d.vertex.VertexConsumer vc = buffers.getBuffer(com.projecthero.mod.client.eyebeam.EyeBeamRenderType.GLOW);
		org.joml.Matrix4f m = pose.last().pose();
		RingFit.Box b = arm.at(6.65f, 2.4f);
		float mid = b.x(), hx = b.hx(), hz = b.hz();
		for (int j = 0; j < 5; j++) {
			double beatAt = time / (ink.cool ? 2.2 : 3.6) + j * 0.37;
			int beat = Mth.floor(beatAt), s = beat * 13 + j * 101 + (right ? 0 : 50);
			float in = (float) (beatAt - beat), a = on * (1 - in * in) * (RingFire.hash(1, s) > 0.25f ? 1 : 0);
			if (a < 0.05f) {
				continue;
			}
			float angle = Mth.TWO_PI * RingFire.hash(2, s), y = 4.2f + 4.5f * RingFire.hash(3, s), to = y + 1.6f + 2.6f * RingFire.hash(4, s);
			float px = 0, py = 0, pz = 0, tx = 0, tz = 0;
			for (int k = 0; k <= 5; k++) {
				float f = k / 5f, w = angle + (RingFire.hash(k, s + 7) - 0.5f) * 0.55f + f * (RingFire.hash(5, s) - 0.5f) * 1.4f, c = Mth.cos(w), z = Mth.sin(w);
				float box = 1 / Math.max(Math.abs(c), Math.abs(z)), hop = 0.62f + 0.5f * Mth.sin(f * Mth.PI);
				float x1 = (mid + c * (box * hx + hop)) / 16f, y1 = Mth.lerp(f, y, to) / 16f, z1 = (b.z() + z * (box * hz + hop)) / 16f;
				if (k > 0) {
					for (int q = 0; q < 2; q++) { // the glow, and the thread in it
						float half = (q == 0 ? 0.17f : 0.055f) * (1 - 0.5f * f) / 16f;
						int col = ink.at(q == 0 ? 0.45f : 0.95f, (q == 0 ? 0.45f : 0.95f) * a);
						flat(vc, m, px, py, pz, x1, y1, z1, tx * half, tz * half, -z * half, c * half, q * 0.002f, c, z, col);
					}
				}
				px = x1;
				py = y1;
				pz = z1;
				tx = -z;
				tz = c;
			}
		}
	}

	private static void flat(com.mojang.blaze3d.vertex.VertexConsumer vc, org.joml.Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float ux, float uz, float vx, float vz,
			float lift, float nx, float nz, int col) {
		float x = nx * lift, z = nz * lift;
		vc.addVertex(m, ax + ux + x, ay, az + uz + z).setColor(col);
		vc.addVertex(m, bx + vx + x, by, bz + vz + z).setColor(col);
		vc.addVertex(m, bx - vx + x, by, bz - vz + z).setColor(col);
		vc.addVertex(m, ax - ux + x, ay, az - uz + z).setColor(col);
	}
}
