package com.projecthero.mod.client.shangchi;

import com.projecthero.mod.shangchi.ShangTable;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi's Great Protector: the line the dragon swims along. {@code s} is blocks behind its nose. */
final class DragonBody {
	static final double LENGTH = 17, OVERHEAD = 2.3;

	private DragonBody() {
	}

	/** Its nose, blocks along the way, {@code t} ticks after it left his hands. */
	static double nose(double t) {
		return ShangTable.DRAGON_RANGE * t / ShangTable.DRAGON_FLY + 1.5;
	}

	static Vec3 point(RingShape sh, double t, double s, float partial) {
		double d = nose(t) - s;
		Vec3 dir = sh.b(), side = RingPaths.side(dir), up = side.cross(dir);
		// it swims: the wave stays in the air and the body follows it; near his hands it starts as a tight coil
		double open = Mth.clamp(d / 6, 0, 1), w = d * 0.42;
		double sx = Math.sin(w) * 1.25 * open, sy = Math.sin(w * 0.8 + 1.1) * 0.8 * open + 0.35 * open;
		// it leaves over his head and comes down to where he aimed
		double over = 1 - Mth.clamp(d / 10, 0, 1);
		double rise = OVERHEAD * over * over * (3 - 2 * over);
		if (d < 0) {
			double a = d * 1.1; // still coming out of the rings at his palms
			sx = Math.sin(a) * 0.5 * Math.min(1, -d / 3);
			sy = (Math.cos(a) - 1) * 0.4 * Math.min(1, -d / 3);
			d *= 0.12;
		}
		return sh.a().add(dir.scale(d)).add(side.scale(sx)).add(up.scale(sy)).add(0, rise, 0);
	}

	/** Half its thickness there. */
	static float girth(double s) {
		double k = s < 1.2 ? 0.55 + s * 0.12 : s < 5 ? 0.7 : 0.7 * (1 - (s - 5) / (LENGTH - 4.5));
		return (float) Math.max(0.05, k);
	}
}
