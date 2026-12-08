package com.projecthero.mod.space.mars.fighters;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** v0.18.2 Mars: one big fighter's pose on the server, played along with the clients' clips, and the hit-boxes round it. */
final class BodyPose {
	/** Blocks added around every box. */
	private static final double PAD = 0.08;

	private final Entity body;
	private final BodyRig rig;
	private final Matrix4f[] world;
	/** Bones that aren't drawn right now (a broken weapon, torn-off armour). */
	private final Set<Integer> hidden = new HashSet<>();
	private String clip, next;
	private float t;
	private float[][] now, before;

	BodyPose(Entity body, BodyRig rig) {
		this.body = body;
		this.rig = rig;
		world = new Matrix4f[rig.bones().size()];
		set("idle", 0);
	}

	/** Starts a clip the way GeckoLib does: {@link TrialBeast#BLEND} ticks from the pose it is in, then the clip, then {@code then} in a loop (null: hold the end). */
	void play(String name, @Nullable String then) {
		clip = name;
		next = then;
		before = now;
		t = -TrialBeast.BLEND;
	}

	/** What it loops when no clip is playing. */
	void rest(String name) {
		if (next != null) {
			if (clip.equals(next)) {
				play(name, name);
			} else {
				next = name;
			}
		}
	}

	void set(String name, float tick) {
		clip = name;
		next = name;
		before = null;
		t = tick;
		solve();
	}

	void hide(Set<String> bones) {
		hidden.clear();
		bones.forEach(b -> hidden.add(rig.bone(b)));
	}

	void tick() {
		t++;
		float length = rig.clips().get(clip).length();
		if (t >= length && next != null) {
			if (next.equals(clip)) {
				t -= length;
			} else {
				play(next, next);
			}
		}
		solve();
	}

	private void solve() {
		float[][] v = rig.clips().get(clip).at(Math.max(0, t));
		if (t < 0 && before != null) {
			float k = 1 + t / TrialBeast.BLEND;
			for (int b = 0; b < v.length; b++) {
				for (int i = 0; i < 9; i++) {
					v[b][i] = Mth.lerp(k, before[b][i], v[b][i]);
				}
			}
		}
		now = v;
		for (int i = 0; i < world.length; i++) {
			BodyRig.Bone b = rig.bones().get(i);
			Matrix4f m = BodyRig.matrix(b.pivot(), new Vector3f(v[i][0], v[i][1], v[i][2]).add(b.rot()), new Vector3f(v[i][3], v[i][4], v[i][5]), new Vector3f(v[i][6], v[i][7], v[i][8]));
			world[i] = b.parent() < 0 ? m : new Matrix4f(world[b.parent()]).mul(m);
		}
	}

	/** A spot of the model as an offset from the body in the world. */
	private Vec3 turned(Vector3f p) {
		return new Vec3(p.x * rig.px, p.y * rig.px, p.z * rig.px).yRot((180 - body.getYRot()) * Mth.DEG_TO_RAD);
	}

	/** Where a bone's middle is in the world. */
	Vec3 spot(String bone) {
		int i = rig.bone(bone);
		Vector3f lo = new Vector3f(Float.MAX_VALUE), hi = new Vector3f(-Float.MAX_VALUE);
		for (BodyRig.Cube c : rig.bones().get(i).cubes()) {
			Vector3f mid = c.turn().transformPosition(c.from().x + c.size().x / 2, c.from().y + c.size().y / 2, c.from().z + c.size().z / 2, new Vector3f());
			lo.min(mid);
			hi.max(mid);
		}
		return body.position().add(turned(world[i].transformPosition(lo.add(hi).mul(0.5f))));
	}

	/** Box {@code i} in the world right now, or null while none of it is drawn. */
	@Nullable
	AABB box(int i) {
		double[] b = { 1e9, 1e9, 1e9, -1e9, -1e9, -1e9 };
		Vector3f q = new Vector3f();
		boolean any = false;
		for (BodyRig.Point p : rig.cells().get(i).points()) {
			if (hidden.contains(p.bone())) {
				continue;
			}
			any = true;
			Vec3 v = turned(world[p.bone()].transformPosition(p.at(), q));
			b[0] = Math.min(b[0], v.x);
			b[1] = Math.min(b[1], v.y);
			b[2] = Math.min(b[2], v.z);
			b[3] = Math.max(b[3], v.x);
			b[4] = Math.max(b[4], v.y);
			b[5] = Math.max(b[5], v.z);
		}
		return any ? new AABB(b[0], b[1], b[2], b[3], b[4], b[5]).inflate(PAD).move(body.position()) : null;
	}

	/** The model's skin in the world with the bone each point is on (tests). */
	Map<String, List<Vec3>> skin() {
		Map<String, List<Vec3>> out = new HashMap<>();
		for (int i = 0; i < world.length; i++) {
			BodyRig.Bone b = rig.bones().get(i);
			for (BodyRig.Cube c : b.cubes()) {
				if (!hidden.contains(i)) {
					for (Vector3f p : BodyRig.surface(c, 4)) {
						out.computeIfAbsent(b.name(), k -> new ArrayList<>()).add(body.position().add(turned(world[i].transformPosition(p))));
					}
				}
			}
		}
		return out;
	}
}
