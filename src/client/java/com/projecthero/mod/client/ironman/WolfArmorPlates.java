package com.projecthero.mod.client.ironman;

import java.util.List;

/** v0.18.11 the plates of the dog's Iron Man armour. WRITTEN BY scratchpad/v01811/make_wolf_armor.js (as are its textures): change them there. */
final class WolfArmorPlates {
	static final int TEX = 128;

	/** The wolf model's bone a plate hangs on; LEG and EMITTER plates are drawn once for each leg / shoulder. */
	enum Bone {
		HEAD, MANE, BODY, LEG, TAIL, EMITTER
	}

	record Plate(Bone bone, String part, IronManBoxes.Box box) {
	}

	private static Plate p(Bone bone, String part, float x0, float y0, float z0, float x1, float y1, float z1, int u, int v, int w, int h, int d) {
		return new Plate(bone, part, IronManBoxes.Box.uv(x0, y0, z0, x1, y1, z1, 0f, u, v, w, h, d));
	}

	static final List<Plate> ALL = List.of(
			p(Bone.HEAD, "HELMET", -2.4f, -3.45f, -2.3f, 4.4f, 3.1f, 2.35f, 0, 0, 8, 8, 8),
			p(Bone.HEAD, "HELMET", 0.3f, -4.05f, -2.55f, 1.7f, -3.3f, 2f, 92, 26, 2, 1, 5),
			p(Bone.HEAD, "HELMET", -0.85f, 2f, -4.3f, 2.85f, 3.35f, -2.2f, 0, 40, 4, 2, 2),
			p(Bone.HEAD, "HELMET", -2.95f, -0.9f, -1.5f, -2.3f, 2.3f, 1.3f, 16, 26, 1, 4, 3),
			p(Bone.HEAD, "HELMET", -2.25f, -3.75f, -0.3f, 0.2f, -3f, 1.3f, 98, 40, 3, 1, 2),
			p(Bone.HEAD, "HELMET", 4.3f, -0.9f, -1.5f, 4.95f, 2.3f, 1.3f, 24, 26, 1, 4, 3),
			p(Bone.HEAD, "HELMET", 1.8f, -3.75f, -0.3f, 4.25f, -3f, 1.3f, 108, 40, 3, 1, 2),
			p(Bone.HEAD, "FACE", -2.05f, -3.15f, -2.95f, 4.05f, 0.75f, -2.25f, 106, 26, 8, 5, 1),
			p(Bone.HEAD, "FACE", -0.9f, -0.45f, -4.75f, 2.9f, 1.9f, -2.6f, 0, 34, 4, 3, 3),
			p(Bone.MANE, "COLLAR", -3.4f, -3.4f, -3.35f, 5.4f, -1.7f, 4.35f, 60, 0, 10, 2, 9),
			p(Bone.MANE, "CHEST", -1.9f, -4.15f, -5.7f, 3.9f, -3f, 0.4f, 0, 16, 8, 2, 8),
			p(Bone.MANE, "CHEST", -0.1f, -4.5f, -4.9f, 2.1f, -4f, -2.7f, 12, 40, 4, 1, 3),
			p(Bone.MANE, "BACK_1", -2.7f, -1.5f, 3.7f, 4.7f, 3.3f, 4.75f, 32, 26, 8, 6, 1),
			p(Bone.MANE, "BACK_1", 0.2f, -1.2f, 4.6f, 1.8f, 3.1f, 5.3f, 14, 34, 2, 5, 1),
			p(Bone.MANE, "BACK_1", -3.2f, -0.6f, -3.5f, 5.2f, 0.9f, -2.9f, 0, 44, 10, 2, 1),
			p(Bone.MANE, "BACK_1", -2.9f, 0.8f, -3.45f, 4.9f, 3.05f, -2.95f, 26, 40, 10, 3, 1),
			p(Bone.MANE, "SHOULDER_R", -4f, -2f, -0.6f, -2.9f, 2.9f, 4.3f, 32, 0, 1, 6, 6),
			p(Bone.MANE, "SHOULDER_L", 4.9f, -2f, -0.6f, 6f, 2.9f, 4.3f, 46, 0, 1, 6, 6),
			p(Bone.MANE, "SHOULDER_R", -3.7f, -1.5f, -2.9f, -2.9f, 2.5f, -0.8f, 50, 26, 1, 5, 2),
			p(Bone.MANE, "SHOULDER_L", 4.9f, -1.5f, -2.9f, 5.7f, 2.5f, -0.8f, 56, 26, 1, 5, 2),
			p(Bone.BODY, "BACK_2", -2.6f, -1.3f, 2.8f, 2.6f, 2.6f, 3.75f, 20, 34, 6, 5, 1),
			p(Bone.BODY, "BACK_2", -0.7f, 0.4f, 3.6f, 0.7f, 2.4f, 4.25f, 22, 44, 2, 2, 1),
			p(Bone.BODY, "BACK_2", -3.55f, 1.2f, -3.8f, 3.55f, 2.3f, -2.9f, 46, 44, 8, 1, 1),
			p(Bone.BODY, "BACK_2", -2.9f, -1.9f, -3.55f, 2.9f, 2f, -2.95f, 34, 34, 6, 5, 1),
			p(Bone.BODY, "BACK_3", -2.9f, 2.15f, -3.5f, 2.9f, 6.9f, -2.95f, 62, 26, 6, 6, 1),
			p(Bone.BODY, "BACK_3", -2.6f, 6.6f, -3.3f, 2.6f, 7.3f, -0.5f, 48, 40, 6, 1, 3),
			p(Bone.BODY, "BACK_3", -2.6f, 2.85f, 2.8f, 2.6f, 6.8f, 3.75f, 48, 34, 6, 5, 1),
			p(Bone.BODY, "BACK_3", -0.7f, 3.1f, 3.6f, 0.7f, 6.6f, 4.25f, 116, 34, 2, 4, 1),
			p(Bone.BODY, "BACK_3", -2.7f, 6.7f, -0.6f, 2.7f, 7.45f, 3.4f, 62, 34, 6, 1, 5),
			p(Bone.BODY, "FLANK_R", -3.65f, -1.2f, -1.9f, -2.8f, 2.6f, 2.75f, 56, 16, 1, 4, 5),
			p(Bone.BODY, "FLANK_L", 2.8f, -1.2f, -1.9f, 3.65f, 2.6f, 2.75f, 68, 16, 1, 4, 5),
			p(Bone.BODY, "FLANK_R", -3.75f, 2.85f, -1.5f, -2.8f, 7f, 2.75f, 32, 16, 1, 5, 5),
			p(Bone.BODY, "FLANK_L", 2.8f, 2.85f, -1.5f, 3.75f, 7f, 2.75f, 44, 16, 1, 5, 5),
			p(Bone.BODY, "FLANK_R", -3.4f, -2.7f, -3.2f, -2.75f, -0.9f, 2.95f, 80, 16, 1, 2, 7),
			p(Bone.BODY, "FLANK_L", 2.75f, -2.7f, -3.2f, 3.4f, -0.9f, 2.95f, 96, 16, 1, 2, 7),
			p(Bone.BODY, "FLANK_R", -3.45f, -1f, -3.3f, -2.9f, 6.95f, -1.7f, 98, 0, 1, 9, 2),
			p(Bone.BODY, "FLANK_L", 2.9f, -1f, -3.3f, 3.45f, 6.95f, -1.7f, 104, 0, 1, 9, 2),
			p(Bone.LEG, "GUARD", -0.42f, 0.3f, -1.5f, 2.42f, 3.7f, 1.5f, 112, 16, 4, 5, 4),
			p(Bone.LEG, "GUARD", -0.25f, 3.5f, -1.25f, 2.25f, 4.6f, 1.25f, 84, 34, 4, 2, 4),
			p(Bone.LEG, "GUARD", 0.3f, 3.2f, -1.95f, 1.7f, 4.9f, -1.2f, 28, 44, 2, 2, 1),
			p(Bone.LEG, "BOOT", -0.38f, 4.5f, -1.4f, 2.38f, 6.7f, 1.4f, 76, 26, 4, 3, 4),
			p(Bone.LEG, "BOOT", -0.46f, 6.55f, -1.95f, 2.46f, 7.97f, 1.5f, 100, 34, 4, 2, 4),
			p(Bone.TAIL, "TAIL", -0.35f, 0.8f, 0f, 2.35f, 2.7f, 1.45f, 66, 40, 4, 2, 2),
			p(Bone.TAIL, "TAIL", -0.3f, 3f, 0.1f, 2.3f, 4.8f, 1.4f, 78, 40, 4, 2, 2),
			p(Bone.TAIL, "TAIL", -0.25f, 5.1f, 0.2f, 2.25f, 6.6f, 1.35f, 34, 44, 2, 2, 1),
			p(Bone.EMITTER, "EMITTER", -0.55f, 0f, -0.55f, 0.55f, 0.9f, 0.55f, 90, 40, 2, 2, 2),
			p(Bone.EMITTER, "EMITTER", -0.7f, -1.15f, -1.35f, 0.7f, 0.15f, 0.95f, 0, 26, 3, 3, 5),
			p(Bone.EMITTER, "EMITTER", -0.45f, -0.95f, -1.65f, 0.45f, -0.05f, -1.25f, 40, 44, 2, 2, 1));

	private WolfArmorPlates() {
	}
}
