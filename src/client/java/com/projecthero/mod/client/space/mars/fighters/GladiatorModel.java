package com.projecthero.mod.client.space.mars.fighters;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

import com.projecthero.mod.space.mars.fighters.FighterClips;
import com.projecthero.mod.space.mars.fighters.Gladiator;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.18.2 Mars: the player model playing the gladiators' {@link FighterClips}. A clip eases in over {@link #EASE} ticks, and out again
 * into the fighter's own stance. {@code scratchpad/mars_fighters/people_look.js} draws the same poses offline.
 */
final class GladiatorModel<T extends Gladiator> extends PlayerModel<T> {
	private static final float EASE = 3;

	private static final class Anim {
		int key;
		float since, left = -100;
		FighterClips.Clip last;
		float lastAt;
	}

	private final String name;
	private final ModelPart[] parts;
	private final Map<String, ModelPart> extra = new HashMap<>();
	private final Map<T, Anim> anims = new WeakHashMap<>();
	private float lean, twist, drop;

	GladiatorModel(ModelPart root, String name) {
		super(root, false);
		this.name = name;
		parts = new ModelPart[] { head, body, rightArm, leftArm, rightLeg, leftLeg };
		for (String s : new String[] { "weapon", "weapon_l", "shield" }) {
			for (ModelPart arm : new ModelPart[] { rightArm, leftArm }) {
				if (arm.hasChild(s)) {
					extra.put(s, arm.getChild(s));
				}
			}
		}
	}

	private ModelPart limb(String n) {
		return switch (n) {
			case "head" -> head;
			case "arm_r" -> rightArm;
			case "arm_l" -> leftArm;
			case "leg_r" -> rightLeg;
			case "leg_l" -> leftLeg;
			default -> null;
		};
	}

	/** {@code k}: how much of it; limbs go to the pose, weapons turn on from how they are modelled. */
	private void set(String n, float x, float y, float z, float k) {
		switch (n) {
			case "lean" -> lean = Mth.lerp(k, lean, x);
			case "twist" -> twist = Mth.lerp(k, twist, y);
			case "drop" -> drop = Mth.lerp(k, drop, x);
			default -> {
				ModelPart p = limb(n);
				if (p == null && (p = extra.get(n)) != null) {
					x += p.getInitialPose().xRot;
					y += p.getInitialPose().yRot;
					z += p.getInitialPose().zRot;
				}
				if (p != null) {
					p.xRot = Mth.lerp(k, p.xRot, x);
					p.yRot = Mth.lerp(k, p.yRot, y);
					p.zRot = Mth.lerp(k, p.zRot, z);
				}
			}
		}
	}

	private void clip(FighterClips.Clip c, float t, float k) {
		float at = c.loop() ? t % c.length() : Math.min(t, c.length());
		c.tracks().forEach((n, v) -> {
			int i = 0;
			while (i + 4 < v.length && v[i + 4] <= at) {
				i += 4;
			}
			float f = i + 4 < v.length ? Mth.clamp((at - v[i]) / (v[i + 4] - v[i]), 0, 1) : 0;
			f = f * f * (3 - 2 * f);
			int j = Math.min(i + 4, v.length - 4);
			set(n, Mth.lerp(f, v[i + 1], v[j + 1]), Mth.lerp(f, v[i + 2], v[j + 2]), Mth.lerp(f, v[i + 3], v[j + 3]), k);
		});
	}

	@Override
	public void setupAnim(T e, float limb, float amount, float age, float headYaw, float headPitch) {
		for (ModelPart p : parts) {
			p.resetPose();
		}
		extra.values().forEach(ModelPart::resetPose);
		riding = false; // they stand in their chariots
		attackTime = 0;
		super.setupAnim(e, limb, amount, age, headYaw, headPitch);
		lean = twist = drop = 0;
		float swing = Mth.cos(limb * 0.6662f) * 0.35f * Math.min(1, amount), breath = 0.03f * Mth.sin(age * 0.08f);
		FighterClips.hold(name).forEach((n, v) -> set(n, v[0] + (n.equals("arm_r") ? swing + breath : n.equals("arm_l") ? -swing - breath : 0), v[1], v[2], 1));

		Anim a = anims.computeIfAbsent(e, x -> new Anim());
		FighterClips.Clip c = e.clip();
		if (e.clipKey() != a.key || age < a.since) {
			a.key = e.clipKey();
			a.since = age;
		}
		if (c != null) {
			a.last = c;
			a.left = age;
			a.lastAt = age - a.since;
			clip(c, a.lastAt, Mth.clamp((age - a.since + 0.5f) / EASE, 0, 1));
		} else if (a.last != null && age - a.left < EASE && age >= a.left) {
			clip(a.last, a.lastAt, 1 - (age - a.left) / EASE);
		}

		body.yRot += twist;
		for (int k = -1; k < 2; k += 2) {
			ModelPart arm = k < 0 ? rightArm : leftArm;
			arm.x = k * 5 * Mth.cos(twist);
			arm.z = -k * 5 * Mth.sin(twist);
			arm.yRot += twist;
		}
		float s = Mth.sin(lean), k = 1 - Mth.cos(lean);
		body.xRot += lean;
		for (ModelPart p : new ModelPart[] { body, head }) {
			p.z -= s * 12;
			p.y += k * 12;
		}
		for (ModelPart p : new ModelPart[] { rightArm, leftArm }) {
			p.z -= s * 10;
			p.y += k * 10;
		}
		if (drop > 0.01f) {
			for (ModelPart p : parts) {
				p.y += drop;
			}
			if (c == null || !c.tracks().containsKey("leg_r")) { // a crouch: the feet go apart
				float spread = (float) Math.acos(Mth.clamp(1 - drop / 12, 0, 1));
				rightLeg.xRot = -spread;
				leftLeg.xRot = spread;
			}
		}
		hat.copyFrom(head);
		jacket.copyFrom(body);
		rightSleeve.copyFrom(rightArm);
		leftSleeve.copyFrom(leftArm);
		rightPants.copyFrom(rightLeg);
		leftPants.copyFrom(leftLeg);
	}
}
