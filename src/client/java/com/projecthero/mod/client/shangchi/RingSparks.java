package com.projecthero.mod.client.shangchi;

import java.util.ArrayDeque;
import java.util.Random;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi: the embers the rings shed: small glowing flecks, never more than {@link #MAX}. This client only. */
final class RingSparks {
	private static final int MAX = 500;
	private static final Random RND = new Random();

	private static final class Spark {
		Vec3 pos, vel;
		double born, life;
		float size;
		boolean near;
		RingInk ink;
	}

	private static final ArrayDeque<Spark> ALL = new ArrayDeque<>();
	private static double last;

	private RingSparks() {
	}

	static void clear() {
		ALL.clear();
		RingFire.clear();
	}

	static void add(Vec3 pos, Vec3 vel, double life, float size, boolean near, RingInk ink) {
		Spark s = new Spark();
		s.pos = pos;
		s.vel = vel;
		s.born = ShangClock.now();
		s.life = life;
		s.size = size;
		s.near = near;
		s.ink = ink;
		ALL.addLast(s);
		if (ALL.size() > MAX) {
			ALL.removeFirst();
		}
	}

	private static double g() {
		return RND.nextGaussian();
	}

	/** A ring snaps onto the arm. */
	static void clink(Vec3 at, Vec3 axis, boolean near, RingInk ink) {
		for (int k = 0; k < (near ? 5 : 9); k++) {
			Vec3 r = new Vec3(g(), g(), g());
			r = r.subtract(axis.scale(r.dot(axis))).normalize();
			add(at.add(r.scale(near ? 0.1 : 0.17)), r.scale(0.05 + RND.nextDouble() * 0.07).add(0, 0.02, 0), 5 + RND.nextInt(6), near ? 0.007f : 0.016f, near, ink);
		}
	}

	/** A flying ring sheds a few. */
	static void shed(RingShapes.Place at, Vec3 vel, RingInk ink) {
		Vector3f rim = at.rot.transform(new Vector3f((float) Math.cos(RND.nextDouble() * 6.28) * at.r, 0, (float) Math.sin(RND.nextDouble() * 6.28) * at.r));
		add(at.pos.add(rim.x, rim.y, rim.z), vel.scale(0.18).add(g() * 0.012, g() * 0.012, g() * 0.012), 7 + RND.nextInt(9), 0.014f + RND.nextFloat() * 0.01f, false, ink);
	}

	/** A ring that burns out or forms again. */
	static void burn(RingShapes.Place at, double now, int i, RingInk ink) {
		if (RND.nextInt(3) == 0) {
			shed(at, Vec3.ZERO, ink);
		}
	}

	static void render(RingFire.Brush g) {
		Matrix4f m = g.m();
		VertexConsumer vc = g.vc();
		Camera cam = g.cam();
		double now = ShangClock.now(), dt = Math.min(2, Math.max(0, now - last));
		last = now;
		Vec3 c = cam.getPosition();
		Vector3f l = cam.getLeftVector(), u = cam.getUpVector();
		ALL.removeIf(s -> now - s.born > s.life || now < s.born - 1);
		for (Spark s : ALL) {
			s.vel = s.vel.scale(Math.pow(0.90, dt)).add(0, -0.0035 * dt, 0);
			s.pos = s.pos.add(s.vel.scale(dt));
			float k = 1 - (float) ((now - s.born) / s.life), z = s.size * (0.4f + 0.6f * k);
			float hot = s.ink.cool ? 0.45f + 0.55f * RingFire.noise(now * 1.3, s.hashCode()) : k;
			int col = s.ink.at(hot, Math.min(1, k * 1.6f));
			if (!s.near && s.vel.lengthSqr() > 0.0012) { // fast ones are streaks
				RingFire.line(g, s.pos, s.pos.subtract(s.vel.scale(1.5)), z * 0.8f, 0, col, s.ink.at(hot * 0.5f, k * 0.5f));
				continue;
			}
			float x = (float) (s.pos.x - c.x), y = (float) (s.pos.y - c.y), w = (float) (s.pos.z - c.z);
			quad(vc, m, x, y, w, l, u, z, col);
		}
	}

	private static void quad(VertexConsumer vc, Matrix4f m, float x, float y, float z, Vector3f l, Vector3f u, float s, int col) {
		vc.addVertex(m, x + (l.x + u.x) * s, y + (l.y + u.y) * s, z + (l.z + u.z) * s).setColor(col);
		vc.addVertex(m, x + (l.x - u.x) * s, y + (l.y - u.y) * s, z + (l.z - u.z) * s).setColor(col);
		vc.addVertex(m, x + (-l.x - u.x) * s, y + (-l.y - u.y) * s, z + (-l.z - u.z) * s).setColor(col);
		vc.addVertex(m, x + (-l.x + u.x) * s, y + (-l.y + u.y) * s, z + (-l.z + u.z) * s).setColor(col);
	}
}
