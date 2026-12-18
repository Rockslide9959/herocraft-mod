package com.projecthero.mod.client.viltrumite;

import com.projecthero.mod.viltrumite.ViltrumiteEntity;

import net.minecraft.util.Mth;

/**
 * v0.18.8: the Viltrumite poses as limb angles, shared by the soldiers' player model ({@link ViltrumiteRenderer}) and the named ones'
 * GeckoLib rigs ({@link ViltrumiteBossRenderer}). Angles are in the vanilla {@code ModelPart} convention (radians; a negative arm xRot
 * raises it forward); the GeckoLib side flips x and y.
 */
public final class ViltrumitePoses {
	private ViltrumitePoses() {
	}

	/** {rightX, rightY, rightZ, leftX, leftY, leftZ} per pose id. */
	static final float[][] ARMS = {
			{ 0.10f, 0f, 0.12f, 0.10f, 0f, -0.12f }, // hover: hands loose
			{ -3.0f, 0f, 0.05f, 0.15f, 0f, -0.15f }, // fly: one fist forward
			{ -1.55f, 0.15f, 0f, 0.3f, 0f, -0.1f }, // punch right
			{ 0.3f, 0f, 0.1f, -1.55f, -0.15f, 0f }, // punch left
			{ -1.45f, -0.25f, 0f, -1.45f, 0.25f, 0f }, // grab: both hands out
			{ -2.2f, 0.4f, 0f, 0.4f, 0f, -0.3f }, // throw: arm swung up
			{ -3.0f, 0.12f, 0f, -3.0f, -0.12f, 0f }, // dive: both fists ahead
			{ -1.5f, 1.25f, 0f, -1.5f, -1.25f, 0f }, // clap wind: arms wide
			{ -1.5f, -0.12f, 0f, -1.5f, 0.12f, 0f }, // clap: palms together
			{ -0.4f, 0f, 0.6f, -0.4f, 0f, -0.6f }, // slam: braced
			{ -1.15f, -0.78f, 0.10f, -1.15f, 0.78f, -0.10f }, // arms crossed
			{ -3.0f, 0f, 0.05f, 0.2f, 0f, -0.2f }, // rise: fist up
			{ 0.9f, 0.3f, 0.25f, -1.25f, 0.2f, -0.1f }, // dash wind-up: right fist drawn back, left arm out front
			{ -2.95f, 0.15f, 0f, -2.95f, -0.15f, 0f }, // v0.18.8 hammer: both fists overhead
			{ -0.7f, 0f, 0.15f, 0.25f, 0f, -0.25f }, // v0.18.8 kneel: one hand on the knee
			{ -1.95f, -0.65f, 0f, -1.95f, 0.65f, 0f }, // v0.18.8 guard: forearms crossed before the face
			{ 0.35f, 0f, 0.95f, 0.35f, 0f, -0.95f }, // v0.18.8 staggered: arms flung out
	};

	/** The arms for {@code pose}, with the idle sway. */
	static float[] arms(int pose, float age) {
		float[] a = ARMS[Mth.clamp(pose, 0, ARMS.length - 1)].clone();
		float sway = Mth.sin(age * 0.09f) * 0.04f;
		a[0] += sway;
		a[3] -= sway;
		return a;
	}

	/** {rightX, leftX, rightZ, leftZ} for the legs. */
	static float[] legs(int pose, float age) {
		float sway = Mth.sin(age * 0.09f) * 0.04f;
		boolean flying = pose == ViltrumiteEntity.POSE_FLY || pose == ViltrumiteEntity.POSE_DIVE || pose == ViltrumiteEntity.POSE_RISE
				|| pose == ViltrumiteEntity.POSE_HAMMER;
		if (pose == ViltrumiteEntity.POSE_SLAM) {
			return new float[] { -0.6f, 0.3f, 0.03f, -0.03f };
		}
		if (pose == ViltrumiteEntity.POSE_KNEEL) {
			return new float[] { -1.45f, 1.35f, 0.05f, -0.05f };
		}
		if (pose == ViltrumiteEntity.POSE_STAGGER) {
			return new float[] { 0.35f, -0.25f, 0.12f, -0.12f };
		}
		return new float[] { flying ? 0.05f : 0.12f + sway, flying ? 0.0f : -0.08f - sway, 0.03f, -0.03f };
	}

	/** How far the whole body tips forward (degrees) for {@code pose} at {@code speed} blocks a tick. */
	static float lean(int pose, double speed) {
		if (pose == ViltrumiteEntity.POSE_DIVE) {
			return 150f; // head first, straight down
		}
		if (pose == ViltrumiteEntity.POSE_FLY && speed > 0.25) {
			return (float) Mth.clamp(speed * 60, 0, 80);
		}
		return switch (pose) {
			case ViltrumiteEntity.POSE_RISE -> -8f;
			case ViltrumiteEntity.POSE_DASH_WIND -> -14f; // reared back before the burst
			case ViltrumiteEntity.POSE_HAMMER -> -10f;
			case ViltrumiteEntity.POSE_STAGGER -> -18f;
			case ViltrumiteEntity.POSE_KNEEL -> 12f;
			default -> 0f;
		};
	}
}
