package com.projecthero.mod.client.space.mob;

import com.projecthero.mod.space.mob.DustLurkerEntity;
import com.projecthero.mod.space.mob.HollowEntity;
import com.projecthero.mod.space.mob.LostAstronautEntity;
import com.projecthero.mod.space.mob.SpaceHostile;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * v0.18.2 Moon update: the player model with the three Moon mobs' own poses, driven by the synced action byte. Each action eases in
 * over {@link #EASE} ticks (the age it started at is kept per entity on {@link Anim}).
 */
public class MoonMobModel extends PlayerModel<SpaceHostile> {
	static final float EASE = 4f;

	/** How far into its current action an entity is. */
	static final class Anim {
		byte action;
		float since;

		float at(byte now, float age) {
			if (now != action || age < since) {
				action = now;
				since = age;
			}
			return age - since;
		}
	}

	private final java.util.WeakHashMap<SpaceHostile, Anim> anims = new java.util.WeakHashMap<>();

	/** The Lurker's and the Hollow's hanging jaw, or null. */
	private final ModelPart jaw;

	public MoonMobModel(ModelPart root) {
		super(root, false);
		jaw = head.hasChild("jaw") ? head.getChild("jaw") : null;
	}

	private static void turn(ModelPart p, float k, float x, float y, float z) {
		p.xRot = Mth.lerp(k, p.xRot, x);
		p.yRot = Mth.lerp(k, p.yRot, y);
		p.zRot = Mth.lerp(k, p.zRot, z);
	}

	/** Leans everything above the hips forward by {@code a} (the hips stay put). */
	private void lean(float a) {
		body.xRot += a;
		float s = Mth.sin(a) * 12f, c = (1 - Mth.cos(a)) * 12f;
		body.z -= s;
		body.y += c;
		head.z -= s;
		head.y += c;
		float as = Mth.sin(a) * 10f, ac = (1 - Mth.cos(a)) * 10f;
		rightArm.z -= as;
		leftArm.z -= as;
		rightArm.y += ac;
		leftArm.y += ac;
	}

	@Override
	public void setupAnim(SpaceHostile e, float limb, float amount, float age, float headYaw, float headPitch) {
		for (ModelPart p : new ModelPart[] { head, body, rightArm, leftArm, rightLeg, leftLeg }) {
			p.resetPose();
		}
		if (jaw != null) {
			jaw.resetPose();
		}
		super.setupAnim(e, limb, amount, age, headYaw, headPitch);
		float t = anims.computeIfAbsent(e, x -> new Anim()).at(e.action(), age), k = Mth.clamp(t / EASE, 0f, 1f);
		if (e instanceof LostAstronautEntity) {
			astronaut(e, limb, amount, age, k);
		} else if (e instanceof DustLurkerEntity) {
			lurker(e, age, t, k);
		} else if (e instanceof HollowEntity) {
			hollow(e, limb, amount, age, t, k);
		}
		if (jaw != null) {
			jaw.xRot += gape(e, k) + 0.03f * Mth.sin(age * 0.09f);
		}
		hat.copyFrom(head);
		jacket.copyFrom(body);
		rightSleeve.copyFrom(rightArm);
		leftSleeve.copyFrom(leftArm);
		rightPants.copyFrom(rightLeg);
		leftPants.copyFrom(leftLeg);
	}

	/** How far the jaw hangs open. */
	private float gape(SpaceHostile e, float k) {
		float bite = attackTime > 0 ? Mth.sin(attackTime * Mth.PI) : 0;
		if (e instanceof HollowEntity) {
			return e.action() == HollowEntity.ACTION_SCREECH ? 0.55f * k : 0.3f * bite;
		}
		return switch (e.action()) {
			case DustLurkerEntity.ACTION_BURIED -> 0f;
			case DustLurkerEntity.ACTION_BURST -> 0.5f * k;
			case DustLurkerEntity.ACTION_GRAB -> 0.3f * k;
			default -> 0.05f + 0.35f * bite;
		};
	}

	/** A stiff shamble with a lolling helmet; ruptured, the jet throws it about. */
	private void astronaut(SpaceHostile e, float limb, float amount, float age, float k) {
		float swing = attackTime > 0 ? Mth.sin(attackTime * Mth.PI) : 0;
		head.zRot += 0.22f + 0.05f * Mth.sin(age * 0.07f);
		body.zRot += 0.06f * Mth.sin(limb * 0.66f) * amount;
		boolean hunting = e.isAggressive() || e.getTarget() != null;
		rightArm.xRot = (hunting ? -1.35f : -0.45f) + 0.08f * Mth.sin(age * 0.08f) - swing * 1.1f + 0.25f * Mth.cos(limb * 0.66f) * amount;
		leftArm.xRot = (hunting ? -1.05f : -0.1f) + 0.08f * Mth.cos(age * 0.07f) - swing * 0.7f;
		rightArm.zRot = 0.08f;
		leftArm.zRot = -0.16f;
		rightLeg.xRot *= 0.7f;
		leftLeg.xRot *= 0.45f; // drags one leg
		if (e.action() == LostAstronautEntity.ACTION_RUPTURED) {
			float a = age * 0.9f;
			turn(rightArm, k, -2.3f + 0.8f * Mth.sin(a), 0, 0.9f + 0.6f * Mth.cos(a * 1.3f));
			turn(leftArm, k, -2.1f + 0.8f * Mth.cos(a * 1.1f), 0, -0.9f - 0.6f * Mth.sin(a * 0.8f));
			turn(head, k, -0.35f + 0.3f * Mth.sin(a * 1.2f), 0.5f * Mth.sin(a * 0.7f), 0.4f * Mth.cos(a));
			rightLeg.xRot = Mth.lerp(k, rightLeg.xRot, 0.5f * Mth.sin(a));
			leftLeg.xRot = Mth.lerp(k, leftLeg.xRot, -0.5f * Mth.sin(a * 0.9f));
			lean(k * (0.28f + 0.2f * Mth.sin(a * 0.6f)));
		}
	}

	/** Hunched, claws forward; bursting out with both arms up; dragging; digging itself in; dazed. */
	private void lurker(SpaceHostile e, float age, float t, float k) {
		float swing = attackTime > 0 ? Mth.sin(attackTime * Mth.PI) : 0;
		switch (e.action()) {
			case DustLurkerEntity.ACTION_BURIED -> {
				head.xRot = Mth.clamp(head.xRot, -0.4f, 0.1f);
				turn(rightArm, 1, 0, 0, 0.1f);
				turn(leftArm, 1, 0, 0, -0.1f);
			}
			case DustLurkerEntity.ACTION_BURST -> {
				float up = Mth.clamp(t / 3f, 0, 1);
				turn(rightArm, up, -2.9f, 0, -0.35f);
				turn(leftArm, up, -2.9f, 0, 0.35f);
				head.xRot = -0.5f;
			}
			case DustLurkerEntity.ACTION_GRAB -> {
				float pull = 0.14f * Mth.sin(age * 0.6f);
				turn(rightArm, k, -1.0f + pull, -0.35f, 0);
				turn(leftArm, k, -1.0f - pull, 0.35f, 0);
				lean(0.35f * k);
			}
			case DustLurkerEntity.ACTION_STUN -> {
				turn(head, k, 0.35f, 0.5f * Mth.sin(age * 0.35f), 0.35f * Mth.cos(age * 0.35f));
				turn(rightArm, k, 0.1f, 0, 0.15f + 0.1f * Mth.sin(age * 0.3f));
				turn(leftArm, k, -2.5f, -0.2f, 0.15f); // a claw to its head
				lean(0.3f * k);
			}
			case DustLurkerEntity.ACTION_DIG -> {
				turn(rightArm, k, -1.2f + 0.9f * Mth.sin(age * 1.1f), 0.05f, 0);
				turn(leftArm, k, -1.2f - 0.9f * Mth.sin(age * 1.1f), -0.05f, 0);
				lean(0.75f * k);
			}
			default -> {
				turn(rightArm, 0.75f, -0.75f - swing * 1.5f + 0.06f * Mth.sin(age * 0.1f), 0.12f, 0.12f);
				turn(leftArm, 0.75f, -0.75f - swing * 1.2f - 0.06f * Mth.sin(age * 0.1f), -0.12f, -0.12f);
				lean(0.42f);
			}
		}
	}

	/** Stooped and swaying; cocks its head to listen; arches back to screech; runs low with its arms swept behind it. */
	private void hollow(SpaceHostile e, float limb, float amount, float age, float t, float k) {
		switch (e.action()) {
			case HollowEntity.ACTION_LISTEN -> {
				// the head snaps from one side to the other
				float side = ((int) (t / 16f) & 1) == 0 ? 1 : -1, snap = Mth.clamp((t % 16f) / 3f, 0, 1);
				turn(head, k, 0.1f, side * 0.7f * (snap * 2 - 1), side * 0.45f * (snap * 2 - 1));
				turn(rightArm, k, -2.35f, 0.55f, -0.2f); // a hand to the side of the mask
				turn(leftArm, k, 0.15f, 0, -0.3f);
				lean(0.28f * k);
			}
			case HollowEntity.ACTION_SCREECH -> {
				float shake = 0.05f * Mth.sin(age * 2.6f);
				turn(head, k, -0.75f + shake, 0, shake * 2);
				turn(rightArm, k, 0.7f + shake, 0, 1.0f);
				turn(leftArm, k, 0.7f - shake, 0, -1.0f);
				lean(-0.25f * k);
			}
			case HollowEntity.ACTION_HUNT -> {
				float run = Mth.clamp(amount * 1.6f, 0, 1);
				turn(rightArm, run, 0.95f + 0.15f * Mth.sin(limb * 0.66f), 0, 0.3f);
				turn(leftArm, run, 0.95f - 0.15f * Mth.sin(limb * 0.66f), 0, -0.3f);
				head.xRot = Mth.lerp(run, head.xRot, -0.15f);
				if (attackTime > 0) { // rakes with both hands, one after the other
					float a = Mth.sin(attackTime * Mth.PI), b = Mth.sin(Mth.clamp(attackTime * 1.4f - 0.4f, 0, 1) * Mth.PI);
					turn(rightArm, a, -2.0f + attackTime * 1.6f, -0.5f, 0);
					turn(leftArm, b, -2.0f + attackTime * 1.6f, 0.5f, 0);
				}
				lean(0.18f + 0.35f * run);
			}
			default -> {
				head.zRot += 0.12f * Mth.sin(age * 0.045f);
				rightArm.xRot = rightArm.xRot * 0.4f - 0.2f + 0.05f * Mth.sin(age * 0.06f);
				leftArm.xRot = leftArm.xRot * 0.4f - 0.2f - 0.05f * Mth.sin(age * 0.06f);
				lean(0.2f);
			}
		}
	}
}
