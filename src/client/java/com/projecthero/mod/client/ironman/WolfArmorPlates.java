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
			p(Bone.HEAD, "HELMET", -2.4f, -3.45f, -2.3f, 4.4f, 3.1f, 2.35f, 0, 0, 14, 13, 9),
			p(Bone.HEAD, "HELMET", 0.3f, -4.05f, -2.55f, 1.7f, -3.3f, 2f, 58, 71, 3, 2, 9),
			p(Bone.HEAD, "HELMET", -0.85f, 2f, -4.3f, 2.85f, 3.35f, -2.2f, 0, 103, 7, 3, 4),
			p(Bone.HEAD, "HELMET", -2.95f, -0.9f, -1.5f, -2.3f, 2.3f, 1.3f, 72, 57, 1, 6, 6),
			p(Bone.HEAD, "HELMET", -2.25f, -3.75f, -0.3f, 0.2f, -3f, 1.3f, 34, 110, 5, 2, 3),
			p(Bone.HEAD, "HELMET", 4.3f, -0.9f, -1.5f, 4.95f, 2.3f, 1.3f, 86, 57, 1, 6, 6),
			p(Bone.HEAD, "HELMET", 1.8f, -3.75f, -0.3f, 4.25f, -3f, 1.3f, 50, 110, 5, 2, 3),
			p(Bone.HEAD, "FACE", -2.05f, -3.15f, -2.95f, 4.05f, 0.75f, -2.25f, 26, 93, 12, 8, 1),
			p(Bone.HEAD, "FACE", -0.9f, -0.45f, -4.75f, 2.9f, 1.9f, -2.6f, 52, 93, 8, 5, 4),
			p(Bone.MANE, "COLLAR", -3.4f, -3.4f, -3.35f, 5.4f, -1.7f, 4.35f, 0, 22, 18, 3, 15),
			p(Bone.MANE, "CHEST", -1.9f, -4.15f, -5.7f, 3.9f, -3f, 0.4f, 0, 57, 12, 2, 12),
			p(Bone.MANE, "CHEST", -0.1f, -4.5f, -4.9f, 2.1f, -4f, -2.7f, 66, 110, 4, 1, 4),
			p(Bone.MANE, "BACK_1", -2.7f, -1.5f, 3.7f, 4.7f, 3.3f, 4.75f, 0, 71, 15, 10, 2),
			p(Bone.MANE, "BACK_1", 0.2f, -1.2f, 4.6f, 1.8f, 3.1f, 5.3f, 108, 71, 3, 9, 1),
			p(Bone.MANE, "BACK_1", -3.2f, -0.6f, -3.5f, 5.2f, 0.9f, -2.9f, 0, 116, 17, 3, 1),
			p(Bone.MANE, "BACK_1", -2.9f, 0.8f, -3.45f, 4.9f, 3.05f, -2.95f, 0, 110, 16, 5, 1),
			p(Bone.MANE, "SHOULDER_R", -4f, -2f, -0.6f, -2.9f, 2.9f, 4.3f, 46, 0, 2, 10, 10),
			p(Bone.MANE, "SHOULDER_L", 4.9f, -2f, -0.6f, 6f, 2.9f, 4.3f, 70, 0, 2, 10, 10),
			p(Bone.MANE, "SHOULDER_R", -3.7f, -1.5f, -2.9f, -2.9f, 2.5f, -0.8f, 34, 71, 2, 8, 4),
			p(Bone.MANE, "SHOULDER_L", 4.9f, -1.5f, -2.9f, 5.7f, 2.5f, -0.8f, 46, 71, 2, 8, 4),
			p(Bone.BODY, "BACK_2", -2.6f, -1.3f, 2.8f, 2.6f, 2.6f, 3.75f, 0, 83, 10, 8, 2),
			p(Bone.BODY, "BACK_2", -0.7f, 0.4f, 3.6f, 0.7f, 2.4f, 4.25f, 82, 110, 3, 4, 1),
			p(Bone.BODY, "BACK_2", -3.55f, 1.2f, -3.8f, 3.55f, 2.3f, -2.9f, 36, 116, 14, 2, 2),
			p(Bone.BODY, "BACK_2", -2.9f, -1.9f, -3.55f, 2.9f, 2f, -2.95f, 76, 93, 12, 8, 1),
			p(Bone.BODY, "BACK_3", -2.9f, 2.15f, -3.5f, 2.9f, 6.9f, -2.95f, 82, 71, 12, 10, 1),
			p(Bone.BODY, "BACK_3", -2.6f, 6.6f, -3.3f, 2.6f, 7.3f, -0.5f, 22, 103, 10, 1, 6),
			p(Bone.BODY, "BACK_3", -2.6f, 2.85f, 2.8f, 2.6f, 6.8f, 3.75f, 24, 83, 10, 8, 2),
			p(Bone.BODY, "BACK_3", -0.7f, 3.1f, 3.6f, 0.7f, 6.6f, 4.25f, 102, 93, 3, 7, 1),
			p(Bone.BODY, "BACK_3", -2.7f, 6.7f, -0.6f, 2.7f, 7.45f, 3.4f, 48, 83, 11, 2, 8),
			p(Bone.BODY, "FLANK_R", -3.65f, -1.2f, -1.9f, -2.8f, 2.6f, 2.75f, 66, 22, 2, 8, 9),
			p(Bone.BODY, "FLANK_L", 2.8f, -1.2f, -1.9f, 3.65f, 2.6f, 2.75f, 88, 22, 2, 8, 9),
			p(Bone.BODY, "FLANK_R", -3.75f, 2.85f, -1.5f, -2.8f, 7f, 2.75f, 0, 40, 2, 8, 9),
			p(Bone.BODY, "FLANK_L", 2.8f, 2.85f, -1.5f, 3.75f, 7f, 2.75f, 22, 40, 2, 8, 9),
			p(Bone.BODY, "FLANK_R", -3.4f, -2.7f, -3.2f, -2.75f, -0.9f, 2.95f, 44, 40, 1, 4, 12),
			p(Bone.BODY, "FLANK_L", 2.75f, -2.7f, -3.2f, 3.4f, -0.9f, 2.95f, 70, 40, 1, 4, 12),
			p(Bone.BODY, "FLANK_R", -3.45f, -1f, -3.3f, -2.9f, 6.95f, -1.7f, 94, 0, 1, 16, 3),
			p(Bone.BODY, "FLANK_L", 2.9f, -1f, -3.3f, 3.45f, 6.95f, -1.7f, 102, 0, 1, 16, 3),
			p(Bone.LEG, "GUARD", -0.42f, 0.3f, -1.5f, 2.42f, 3.7f, 1.5f, 48, 57, 6, 7, 6),
			p(Bone.LEG, "GUARD", -0.25f, 3.5f, -1.25f, 2.25f, 4.6f, 1.25f, 54, 103, 5, 2, 5),
			p(Bone.LEG, "GUARD", 0.3f, 3.2f, -1.95f, 1.7f, 4.9f, -1.2f, 90, 110, 3, 3, 2),
			p(Bone.LEG, "BOOT", -0.38f, 4.5f, -1.4f, 2.38f, 6.7f, 1.4f, 86, 83, 6, 4, 6),
			p(Bone.LEG, "BOOT", -0.46f, 6.55f, -1.95f, 2.46f, 7.97f, 1.5f, 0, 93, 6, 3, 7),
			p(Bone.TAIL, "TAIL", -0.35f, 0.8f, 0f, 2.35f, 2.7f, 1.45f, 74, 103, 5, 4, 3),
			p(Bone.TAIL, "TAIL", -0.3f, 3f, 0.1f, 2.3f, 4.8f, 1.4f, 90, 103, 5, 4, 3),
			p(Bone.TAIL, "TAIL", -0.25f, 5.1f, 0.2f, 2.25f, 6.6f, 1.35f, 100, 110, 5, 3, 2),
			p(Bone.EMITTER, "EMITTER", -0.55f, 0f, -0.55f, 0.55f, 0.9f, 0.55f, 68, 116, 2, 2, 2),
			p(Bone.EMITTER, "EMITTER", -0.7f, -1.15f, -1.35f, 0.7f, 0.15f, 0.95f, 110, 93, 3, 3, 5),
			p(Bone.EMITTER, "EMITTER", -0.45f, -0.95f, -1.65f, 0.45f, -0.05f, -1.25f, 76, 116, 2, 2, 1));

	private WolfArmorPlates() {
	}
}
