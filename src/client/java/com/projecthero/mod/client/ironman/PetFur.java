package com.projecthero.mod.client.ironman;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.projecthero.mod.ironman.entity.PetBody;
import com.projecthero.mod.ironman.entity.PetPlates;

/** v0.18.11 the fur under each part of a pet's armour, and how the animal stands: the vanilla models' main boxes, px in their bones ({@code scratchpad/v01811/petarmor/models.js}). For {@link PetAboveRig}. */
final class PetFur {
	private static final float[][] WOLF = { { -2, -3, -2, 4, 3, 2 }, { -3, -2, -3, 3, 7, 3 }, { 0, 0, -1, 2, 8, 1 } }, MANE = { { -3, -3, -3, 5, 3, 4 } };
	private static final float[][] CAT = { { -2.5f, -2, -3, 2.5f, 2, 2 }, { -2, 3, -8, 2, 19, -2 }, { -1, 0, 0, 1, 10, 2 }, { -1, 0, 1, 1, 6, 3 } };
	private static final float[][] PARROT = { { -1, -1.5f, -1, 1, 1.5f, 1 }, { -1.5f, 0, -1.5f, 1.5f, 6, 1.5f }, { -0.5f, 0, -1.5f, 0.5f, 5, 1.5f }, { -0.5f, 0, -0.5f, 0.5f, 2, 0.5f } };
	private static final float[][] HORSE = { { -3, -11, -2, 3, -6, 5 }, { -5.05f, -8.05f, -17.05f, 5.05f, 2.05f, 5.05f }, { -1, -1, -1.9f, 3, 10, 2.1f }, { -1, -1, -1, 3, 10, 3 } }, HORSE_NECK = { { -2.05f, -6, -2, 1.95f, 6, 5 } };
	private static final float[][] FOX = { { -3, -2, -5, 5, 4, 1 }, { -3, 4, -3.5f, 3, 15, 2.5f }, { 2, 0.5f, -1, 4, 6.5f, 1 } };
	private static final float[][] LLAMA = { { -4, -16, -6, 4, 2, 0 }, { -6, -10, -7, 6, 8, 3 }, { -2, 0, -2, 2, 14, 2 } };
	private static final float[][] CAMEL = { { -3.5f, -21, -15, 3.5f, -7, -8 }, { -7.5f, -12, -23.5f, 7.5f, 0, 3.5f }, { -2.5f, 2, -2.5f, 2.5f, 23, 2.5f } }, CAMEL_NECK = { { -3.5f, -7, -15, 3.5f, 1, 4 } };
	private static final float[][] ALLAY = { { -2.5f, -5, -2.5f, 2.5f, 0, 2.5f }, { -1.5f, 0, -1, 1.5f, 4.8f, 1 }, { -0.75f, -0.5f, -1, 0.25f, 3.5f, 1 }, { -1.5f, 0, -1, 1.5f, 4.8f, 1 } };
	private static final float[][] AXOLOTL = { { -4, -3, -5, 4, 2, 0 }, { -4, -2, -9, 4, 2, 1 }, { -1, 0, 0, 2, 5, 0 } };

	/** Its size, then where its head, mane, body, tail and legs are (px in the model) and how they are turned (a quaternion). */
	private static final Map<PetBody, float[][]> REST = new EnumMap<>(PetBody.class);

	static {
		// <rest> (written by scratchpad/v01811/petabove/rest.js)
		REST.put(PetBody.WOLF, new float[][] { { 1 }, { -1, 13.5f, -7, 0, 0, 0, 1 }, { -1, 14, -3, 0.7071f, 0, 0, 0.7071f }, { 0, 14, 2, 0.7071f, 0, 0, 0.7071f }, { -1, 12, 8, 0.435f, 0, 0, 0.9004f }, { -2.5f, 16, -4, 0, 0, 0, 1 }, { 0.5f, 16, -4, 0, 0, 0, 1 }, { -2.5f, 16, 7, 0, 0, 0, 1 }, { 0.5f, 16, 7, 0, 0, 0, 1 } });
		REST.put(PetBody.CAT, new float[][] { { 0.8f }, { 0, 15, -9, 0, 0, 0, 1 }, { 0, 12, -10, 0.7071f, 0, 0, 0.7071f }, { 0, 12, -10, 0.7071f, 0, 0, 0.7071f }, { 0, 15, 8, 0.7611f, 0, 0, 0.6486f }, { -1.2f, 14.1f, -5, 0, 0, 0, 1 }, { 1.2f, 14.1f, -5, 0, 0, 0, 1 }, { -1.1f, 18, 5, 0, 0, 0, 1 }, { 1.1f, 18, 5, 0, 0, 0, 1 } });
		REST.put(PetBody.PARROT, new float[][] { { 1 }, { 0, 15.69f, -2.76f, 0, 0, 0, 1 }, { 0, 16.5f, -3, 0.2444f, 0, 0, 0.9697f }, { 0, 16.5f, -3, 0.2444f, 0, 0, 0.9697f }, { 0, 21.07f, 1.16f, 0.486f, 0, 0, 0.874f }, { -1.5f, 16.94f, -2.76f, 0, -0.9397f, -0.342f, 0 }, { 1.5f, 16.94f, -2.76f, 0, -0.9397f, -0.342f, 0 }, { -1, 22, -1.05f, -0.015f, 0, 0, 0.9999f }, { 1, 22, -1.05f, -0.015f, 0, 0, 0.9999f } });
		REST.put(PetBody.HORSE, new float[][] { { 1.1f }, { 0, 4, -12, 0.2588f, 0, 0, 0.9659f }, { 0, 11, 5, 0, 0, 0, 1 }, { 0, 11, 5, 0, 0, 0, 1 }, { 0, 6, 7, 0.2588f, 0, 0, 0.9659f }, { -4, 14, -12, 0, 0, 0, 1 }, { 4, 14, -12, 0, 0, 0, 1 }, { -4, 14, 7, 0, 0, 0, 1 }, { 4, 14, 7, 0, 0, 0, 1 } });
		REST.put(PetBody.FOX, new float[][] { { 1 }, { -1, 16.5f, -3, 0, 0, 0, 1 }, { 0, 16, -6, 0.7071f, 0, 0, 0.7071f }, { 0, 16, -6, 0.7071f, 0, 0, 0.7071f }, { -4, 17, 9, 0.6892f, 0, 0, 0.7246f }, { -5, 17.5f, 0, 0, 0, 0, 1 }, { -1, 17.5f, 0, 0, 0, 0, 1 }, { -5, 17.5f, 7, 0, 0, 0, 1 }, { -1, 17.5f, 7, 0, 0, 0, 1 } });
		REST.put(PetBody.LLAMA, new float[][] { { 1 }, { 0, 7, -6, 0, 0, 0, 1 }, { 0, 5, 2, 0.7071f, 0, 0, 0.7071f }, { 0, 5, 2, 0.7071f, 0, 0, 0.7071f }, { 0, 5, 2, 0.7071f, 0, 0, 0.7071f }, { -3.5f, 10, -5, 0, 0, 0, 1 }, { 3.5f, 10, -5, 0, 0, 0, 1 }, { -3.5f, 10, 6, 0, 0, 0, 1 }, { 3.5f, 10, 6, 0, 0, 0, 1 } });
		REST.put(PetBody.CAMEL, new float[][] { { 1 }, { 0, 1, -10, 0, 0, 0, 1 }, { 0, 4, 9.5f, 0, 0, 0, 1 }, { 0, 4, 9.5f, 0, 0, 0, 1 }, { 0, -5, 13, 0, 0, 0, 1 }, { -4.9f, 1, -10.5f, 0, 0, 0, 1 }, { 4.9f, 1, -10.5f, 0, 0, 0, 1 }, { -4.9f, 1, 9.5f, 0, 0, 0, 1 }, { 4.9f, 1, 9.5f, 0, 0, 0, 1 } });
		REST.put(PetBody.ALLAY, new float[][] { { 1 }, { 0, 19.51f, 0, 0, 0, 0, 1 }, { 0, 19.5f, 0, 0, 0, 0, 1 }, { 0, 19.5f, 0, 0, 0, 0, 1 }, { 0, 19.5f, 0, 0, 0, 0, 1 }, { -1.75f, 20, 0, 0, 0, 0, 1 }, { 1.75f, 20, 0, 0, 0, 0, 1 }, { 0, 19.5f, 0, 0, 0, 0, 1 }, { 0, 19.5f, 0, 0, 0, 0, 1 } });
		REST.put(PetBody.AXOLOTL, new float[][] { { 1 }, { 0, 20, -4, 0, 0, 0, 1 }, { 0, 20, 5, 0, 0, 0, 1 }, { 0, 20, 5, 0, 0, 0, 1 }, { 0, 20, 6, 0, 0, 0, 1 }, { -3.5f, 21, -3, 0.0706f, 0.4555f, 0.5408f, 0.7036f }, { 3.5f, 21, -3, 0.0706f, -0.4555f, -0.5408f, 0.7036f }, { -3.5f, 21, 4, -0.0706f, -0.4555f, 0.5408f, 0.7036f }, { 3.5f, 21, 4, -0.0706f, 0.4555f, -0.5408f, 0.7036f } });
		// </rest>
	}

	private PetFur() {
	}

	/** One of these animals for {@link PetAboveRig}. */
	static PetAboveRig.Animal animal(PetBody kind) {
		boolean dog = kind == PetBody.WOLF;
		return new PetAboveRig.Animal() {
			@Override
			public List<WolfArmorPlates.Plate> plates(String part, int limb) {
				return dog ? WolfArmorPlates.ALL.stream().filter(p -> p.part().equals(part)).toList()
						: PetArmorPlates.of(kind).of(PetPlates.PARTS.stream().filter(p -> p.name().equals(part) && (limb < 0 || PetArmorLayer.limb(p) == limb)).findFirst().orElseThrow());
			}

			@Override
			public Matrix4f rest(WolfArmorPlates.Bone bone, int limb) {
				return PetFur.rest(kind, bone, limb);
			}

			@Override
			public float[] fur(String part, WolfArmorPlates.Bone bone, int limb) {
				return of(kind, part, bone, limb);
			}

			@Override
			public boolean turned() {
				return dog || PetArmorPlates.of(kind).turned();
			}

			@Override
			public boolean upright() {
				return kind == PetBody.PARROT || kind == PetBody.ALLAY; // sits or hangs upright, head on top
			}
		};
	}

	private static Matrix4f rest(PetBody kind, WolfArmorPlates.Bone bone, int limb) {
		float[][] all = REST.get(kind);
		float s = all[0][0];
		boolean dog = kind == PetBody.WOLF, emitter = bone == WolfArmorPlates.Bone.EMITTER;
		float[] b = all[1 + switch (bone) {
			case HEAD -> 0;
			case MANE -> 1;
			case BODY -> 2;
			case TAIL -> 3;
			case LEG -> 4 + limb;
			case EMITTER -> dog ? 1 : 2;
		}];
		Matrix4f m = new Matrix4f().scale(-s, -s, s).translate(b[0] / 16f, b[1] / 16f - 1.501f, b[2] / 16f).rotate(new Quaternionf(b[3], b[4], b[5], b[6]));
		if (!emitter) {
			return m;
		}
		float[] e = dog ? new float[] { limb == 0 ? -2.7f : 4.7f, 0.4f, 5.5f, 1f } : PetArmorPlates.of(kind).emitter(); // as the layers place them, folded
		return m.translate((dog || limb == 0 ? e[0] : -e[0]) / 16f, e[1] / 16f, e[2] / 16f).rotateX(dog || PetArmorPlates.of(kind).turned() ? -1.5707963f : 0f)
				.translate(0f, 1.15f * e[3] / 16f, 0f).rotateY(limb == 0 ? -1.5707963f : 1.5707963f);
	}

	private static float[] of(PetBody kind, String part, WolfArmorPlates.Bone bone, int limb) {
		if (bone == WolfArmorPlates.Bone.MANE) {
			return MANE[0];
		}
		boolean neck = bone == WolfArmorPlates.Bone.HEAD && !part.equals("HELMET");
		float[][] all = switch (kind) {
			case WOLF -> WOLF;
			case CAT -> CAT;
			case FOX -> FOX;
			case PARROT -> PARROT;
			case ALLAY -> ALLAY;
			case AXOLOTL -> AXOLOTL;
			case HORSE -> neck ? HORSE_NECK : HORSE;
			case LLAMA -> LLAMA;
			case CAMEL -> neck ? CAMEL_NECK : CAMEL;
		};
		int i = bone == WolfArmorPlates.Bone.HEAD ? 0 : bone == WolfArmorPlates.Bone.LEG ? limb < 2 || all.length < 4 ? 2 : 3 : 1;
		float[] b = all[i];
		boolean lefty = bone == WolfArmorPlates.Bone.LEG && (limb & 1) == 1 && (kind == PetBody.HORSE || kind == PetBody.AXOLOTL || kind == PetBody.ALLAY && limb == 1);
		return lefty ? new float[] { -b[3], b[1], b[2], -b[0], b[4], b[5] } : b;
	}
}
