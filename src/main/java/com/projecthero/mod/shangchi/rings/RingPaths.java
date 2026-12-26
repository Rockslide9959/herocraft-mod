package com.projecthero.mod.shangchi.rings;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi: the ring paths both sides work out the same way (the server hits along them, clients draw them). */
public final class RingPaths {
	private RingPaths() {
	}

	/** Where a shot ring is, {@code t} 0..1 of the way out: fast off the arm, slowing at the far end, bowed to one side. */
	public static Vec3 shot(Vec3 a, Vec3 b, float bend, double t) {
		t = Mth.clamp(t, 0, 1);
		double e = 1 - Math.pow(1 - t, 1.6);
		Vec3 d = b.subtract(a);
		Vec3 side = side(d);
		return a.add(d.scale(e)).add(side.scale(bend * Math.sin(Math.PI * e) * d.length() * 0.22));
	}

	/** Level, to the right of {@code d}. */
	public static Vec3 side(Vec3 d) {
		Vec3 s = new Vec3(-d.z, 0, d.x);
		return s.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : s.normalize();
	}

	/** Roughly where his hand is on that side (the server doesn't know the pose). */
	public static Vec3 hand(Player p, boolean right) {
		Vec3 look = p.getLookAngle();
		return p.getEyePosition().add(0, -0.45, 0).add(look.scale(0.7)).add(side(look).scale(right ? 0.32 : -0.32));
	}

	/** The ground ahead: the way he faces, level. */
	public static Vec3 flat(Player p) {
		return Vec3.directionFromRotation(0f, p.getYRot());
	}

	/** How long a ring takes to fly home from {@code dist} blocks away. */
	public static int homeTicks(double dist) {
		return Mth.clamp((int) Math.round(8 + dist * 0.5), 9, 24);
	}
}
