package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Mk IV Hydro moveset, the drawn FX (called from {@link IronManAbilityVisuals} in its two passes -- the translucent
 * glow pass, then the additive core pass).
 *
 * <p><b>Compressed-air repulsors</b> (user: "a clear rippling shockwave ring/cone travelling to the target, distortion-like
 * translucent rings, no glowing beam"): beam kinds {@link EraOneMk4Moves#BEAM_AIR} / {@link EraOneMk4Moves#BEAM_CANNON} are drawn
 * ONLY in the translucent pass -- a train of pale, low-alpha rings that rolls from the palm to the hit point, each widening and
 * thinning as it goes, with a faint second ring wobbling inside it (the heat-haze look) -- and nothing in the additive pass, so
 * there is no glowing core. The Pressure Cannon's train is denser and wider, opening into a cone.
 *
 * <p>Also: the Eel arcs (jagged blue-white lightning, re-rolled every tick), the Tractor Beam (a steady aqua beam with a slow
 * spiral of rings), the Harpoon cable (a thin dark sagging line, no glow), and the pose FX -- the palm ripple, the cannon's
 * in-drawn rings, the discharge rings, the crush's shrinking / bursting water rings, the jets' wake, the sonar sweep and the
 * tractor palm ring.
 */
final class IronManMk4Visuals {
	private static final int AIR = 0xE6F4FF;
	private static final int ARC = 0x9FE8FF;
	private static final int WATER = 0x3A8CFF;
	private static final int AQUA = 0x7FFFE8;
	private static final int CABLE = 0x2E3236;

	private IronManMk4Visuals() {
	}

	/** Ticks a Mk IV beam kind stays drawn (re-sent ones refresh themselves). */
	static int life(int kind) {
		return switch (kind) {
			case EraOneMk4Moves.BEAM_AIR -> 7;
			case EraOneMk4Moves.BEAM_CANNON -> 10;
			case EraOneMk4Moves.BEAM_EEL -> 4;
			default -> 3; // the tractor beam / harpoon cable, re-sent every 2 ticks while they run
		};
	}

	static boolean owns(int kind) {
		return kind >= EraOneMk4Moves.BEAM_AIR && kind <= EraOneMk4Moves.BEAM_CANNON;
	}

	/** One Mk IV beam from {@code a} to {@code b}, {@code age} ticks old (born at {@code born}). */
	static void beam(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 a, Vec3 b, int kind, float age, long born, Vec3 cam) {
		Vec3 ab = b.subtract(a);
		double len = ab.length();
		if (len < 1.0e-3) {
			return;
		}
		Vec3 dir = ab.scale(1.0 / len);
		float life = life(kind);
		float fade = Mth.clamp(1f - age / life, 0f, 1f);
		switch (kind) {
			case EraOneMk4Moves.BEAM_AIR, EraOneMk4Moves.BEAM_CANNON -> {
				if (!glow) {
					return; // never a glowing core -- clear air only
				}
				boolean cannon = kind == EraOneMk4Moves.BEAM_CANNON;
				int rings = cannon ? 9 : 5;
				// the train runs from the palm to the hit point over the first ~60% of its life, then fades where it landed
				float travel = Mth.clamp(age / (life * 0.6f), 0f, 1f);
				for (int i = 0; i < rings; i++) {
					float k = travel - i * (cannon ? 0.07f : 0.1f);
					if (k < 0f) {
						continue;
					}
					k = Math.min(1f, k);
					Vec3 c = a.add(dir.scale(len * k));
					float r = cannon ? 0.35f + 0.9f * k : 0.18f + 0.3f * k;
					float alpha = (0.42f - i * 0.03f) * fade * (cannon ? 0.9f : 1f);
					ring(vc, true, pose, c, dir, r, AIR, alpha, cam, cannon ? 26 : 18);
					// the haze: a thinner ring wobbling just inside it
					float wob = 0.85f + 0.08f * Mth.sin((born + i) * 1.7f + age * 2.2f);
					ring(vc, true, pose, c.add(dir.scale(0.12)), dir, r * wob, 0xFFFFFF, alpha * 0.45f, cam, cannon ? 22 : 14);
				}
				// the landing pop: a wide flat ring opening where it hit
				if (travel >= 1f) {
					float k = Mth.clamp((age - life * 0.6f) / (life * 0.4f), 0f, 1f);
					ring(vc, true, pose, b, dir, (cannon ? 1.2f : 0.5f) + k * (cannon ? 1.4f : 0.7f), AIR, (1f - k) * 0.4f, cam, 24);
				}
			}
			case EraOneMk4Moves.BEAM_EEL -> {
				// jagged lightning: a polyline of short kinks re-rolled every tick
				int seg = Math.max(4, (int) (len * 2.5));
				Vec3 side = dir.cross(new Vec3(0, 1, 0));
				side = side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize();
				Vec3 up = dir.cross(side).normalize();
				long seed = born * 31 + (long) age;
				Vec3 prev = a;
				for (int i = 1; i <= seg; i++) {
					double k = (double) i / seg;
					Vec3 pt = a.add(ab.scale(k));
					if (i < seg) {
						double amp = 0.28 * Math.sin(k * Math.PI);
						pt = pt.add(side.scale(amp * noise(seed, i))).add(up.scale(amp * noise(seed + 7, i)));
					}
					BeamDraw.segment(vc, pose, prev, pt, cam, glow ? 0.14f : 0.035f, glow ? 0.14f : 0.035f, glow ? ARC : 0xFFFFFF, fade, fade);
					prev = pt;
				}
			}
			case EraOneMk4Moves.BEAM_TRACTOR -> {
				BeamDraw.beam(vc, glow, pose, a, b, cam, glow ? 0.2f : 0.07f, glow ? AQUA : 0xFFFFFF, 0.85f);
				// a slow spiral of rings sliding along it toward the palm
				for (int i = 0; i < 4; i++) {
					float k = 1f - (((age * 0.08f + born * 0.013f) + i * 0.25f) % 1f);
					ring(vc, glow, pose, a.add(ab.scale(k)), dir, 0.25f + 0.08f * Mth.sin(age + i), glow ? AQUA : 0xFFFFFF, 0.5f, cam, 14);
				}
			}
			case EraOneMk4Moves.BEAM_HARPOON -> {
				if (!glow) {
					return; // a steel cable never glows
				}
				// a gentle sag, a dark line in 8 pieces
				Vec3 prev = a;
				for (int i = 1; i <= 8; i++) {
					double k = i / 8.0;
					Vec3 pt = a.add(ab.scale(k)).add(0, -Math.sin(k * Math.PI) * Math.min(0.6, len * 0.03), 0);
					BeamDraw.segment(vc, pose, prev, pt, cam, 0.04f, 0.04f, CABLE, 0.95f, 0.95f);
					prev = pt;
				}
				// the harpoon head
				ring(vc, true, pose, b, dir, 0.1f, 0x9AA4AC, 0.95f, cam, 8);
			}
			default -> {
			}
		}
	}

	private static double noise(long seed, int i) {
		long h = seed * 6364136223846793005L + i * 1442695040888963407L;
		h ^= h >>> 29;
		return ((h & 0xFFFF) / 32768.0) - 1.0;
	}

	/** The pose FX for a Mk IV move playing on {@code p}. */
	static void draw(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, int anim, float pt, float age, float now, Vec3 cam) {
		Vec3 base = p.getPosition(pt);
		Vec3 look = p.getViewVector(pt);
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 eye = p.getEyePosition(pt);
		Vec3 up = new Vec3(0, 1, 0);
		switch (anim) {
			case IronManAbilityFx.MK4_AIR_BLAST, IronManAbilityFx.MK4_AIR_BLAST_LEFT -> {
				if (glow && age < 6f) {
					// the palm ripple: two clear rings shoved off the palm
					float side = anim == IronManAbilityFx.MK4_AIR_BLAST_LEFT ? -0.3f : 0.3f;
					Vec3 hand = eye.add(look.scale(0.9)).add(right.scale(side)).add(0, -0.35, 0);
					float k = age / 6f;
					ring(vc, true, pose, hand.add(look.scale(k * 0.6)), look, 0.12f + k * 0.45f, AIR, (1f - k) * 0.5f, cam, 16);
					ring(vc, true, pose, hand.add(look.scale(k * 0.3)), look, 0.08f + k * 0.3f, 0xFFFFFF, (1f - k) * 0.3f, cam, 12);
				}
			}
			case IronManAbilityFx.MK4_CANNON_CHARGE -> {
				if (glow) {
					// clear rings drawn in to the cupped palms
					Vec3 hand = base.add(0, p.getBbHeight() * 0.45, 0).add(right.scale(0.35)).add(look.scale(0.3));
					for (int i = 0; i < 3; i++) {
						float k = ((age * 0.1f + i / 3f) % 1f);
						ring(vc, true, pose, hand, look, 0.15f + (1f - k) * 0.8f, AIR, k * 0.45f, cam, 18);
					}
				}
			}
			case IronManAbilityFx.MK4_CANNON_BLAST -> {
				if (glow && age < 8f) {
					float k = age / 8f;
					Vec3 hands = eye.add(look.scale(1.0)).add(0, -0.35, 0);
					ring(vc, true, pose, hands.add(look.scale(k * 1.2)), look, 0.3f + k * 1.4f, AIR, (1f - k) * 0.5f, cam, 26);
				}
			}
			case IronManAbilityFx.MK4_MISSILE -> {
				// round 2: the launch ring shoved off the forearm launcher
				if (age < 6f) {
					Vec3 hand = eye.add(look.scale(0.9)).add(right.scale(0.3)).add(0, -0.35, 0);
					float k = age / 6f;
					ring(vc, glow, pose, hand.add(look.scale(k * 0.5)), look, 0.12f + k * 0.4f, glow ? WATER : 0xFFFFFF, (1f - k) * 0.7f, cam, 14);
				}
			}
			case IronManAbilityFx.MK4_WHIRLPOOL -> {
				// round 2: a small swirl of rings turning under the stirring palm
				Vec3 hand = eye.add(look.scale(0.9)).add(right.scale(0.3)).add(0, -0.5, 0);
				for (int i = 0; i < 2; i++) {
					float k = Mth.clamp((age - i * 3f) / 10f, 0f, 1f);
					if (k > 0f && k < 1f) {
						ring(vc, glow, pose, hand, up, 0.15f + 0.5f * k, glow ? WATER : 0xFFFFFF, (1f - k) * 0.7f, cam, 18);
					}
				}
			}
			case IronManAbilityFx.MK4_HARPOON -> {
				if (glow && age < 5f) {
					Vec3 hand = eye.add(look.scale(0.9)).add(right.scale(0.3)).add(0, -0.35, 0);
					ring(vc, true, pose, hand, look, 0.1f + age * 0.05f, 0xCFD8DE, (1f - age / 5f) * 0.6f, cam, 12);
				}
			}
			case IronManAbilityFx.MK4_CRUSH_CHARGE -> {
				// water rings closing in on you, and the reactor glowing harder
				for (int i = 0; i < 3; i++) {
					float k = ((age * 0.06f + i / 3f) % 1f);
					ring(vc, glow, pose, base.add(0, 0.15, 0), up, 0.4f + (1f - k) * 7f, glow ? WATER : 0xBFE0FF, k * 0.6f, cam, 44);
				}
				Vec3 chest = base.add(0, p.getBbHeight() * 0.68, 0).add(look.scale(0.3));
				ring(vc, glow, pose, chest, look, 0.18f + 0.04f * Mth.sin(now * 2f), glow ? ARC : 0xFFFFFF, 0.8f, cam, 14);
			}
			case IronManAbilityFx.MK4_CRUSH_SLAM -> {
				// the pressure dome: rings bursting out along the ground and a rising arc of them over you
				for (int i = 0; i < 3; i++) {
					float k = Mth.clamp((age - i * 1.5f) / 12f, 0f, 1f);
					if (k > 0f && k < 1f) {
						ring(vc, glow, pose, base.add(0, 0.12, 0), up, 0.5f + 11f * k, glow ? (i == 1 ? ARC : WATER) : 0xFFFFFF, (1f - k) * 0.9f, cam, 56);
					}
				}
				float k = Mth.clamp(age / 14f, 0f, 1f);
				if (k < 1f) {
					for (int j = 1; j <= 4; j++) {
						double h = j / 5.0;
						float r = (float) (Math.sqrt(1 - h * h) * 6.0 * k);
						ring(vc, glow, pose, base.add(0, h * 6.0 * k, 0), up, r, glow ? WATER : 0xFFFFFF, (1f - k) * 0.35f, cam, 40);
					}
				}
			}
			case IronManAbilityFx.MK4_HYDRO_JETS -> {
				if (age < 8f) {
					float k = age / 8f;
					Vec3 back = base.add(0, p.getBbHeight() * 0.4, 0).subtract(look.scale(0.4 + k * 1.2));
					ring(vc, glow, pose, back, look, 0.25f + k * 0.9f, glow ? WATER : 0xFFFFFF, (1f - k) * 0.7f, cam, 18);
				}
			}
			case IronManAbilityFx.MK4_DEPTH_DIVE -> {
				Vec3 front = base.add(0, p.getBbHeight() * 0.5, 0).add(look.scale(1.0));
				float pulse = 0.5f + 0.5f * Mth.sin(now * 1.5f);
				ring(vc, glow, pose, front, look, 0.4f + 0.1f * pulse, glow ? WATER : 0xFFFFFF, 0.5f, cam, 18);
			}
			case IronManAbilityFx.MK4_DIVE_SLAM -> {
				for (int i = 0; i < 2; i++) {
					float k = Mth.clamp((age - i * 1.5f) / 8f, 0f, 1f);
					if (k > 0f && k < 1f) {
						ring(vc, glow, pose, base.add(0, 0.1, 0), up, 0.3f + (float) EraOneMk4Moves.DIVE_RADIUS * k, glow ? WATER : 0xFFFFFF,
								(1f - k) * 0.9f, cam, 40);
					}
				}
			}
			case IronManAbilityFx.MK4_TRACTOR -> {
				Vec3 hand = eye.add(look.scale(0.9)).add(right.scale(0.3)).add(0, -0.35, 0);
				ring(vc, glow, pose, hand, look, 0.14f + 0.03f * Mth.sin(now * 1.8f), glow ? AQUA : 0xFFFFFF, 0.8f, cam, 14);
			}
			case IronManAbilityFx.MK4_SONAR -> {
				if (glow) {
					for (int i = 0; i < 2; i++) {
						float k = Mth.clamp((age - i * 3f) / 12f, 0f, 1f);
						if (k > 0f && k < 1f) {
							ring(vc, true, pose, base.add(0, 1.0, 0), up, 0.5f + 8f * k, AQUA, (1f - k) * 0.45f, cam, 48);
						}
					}
				}
			}
			default -> {
			}
		}
	}

	/** A camera-facing-segment ring of {@code n} pieces round {@code centre}, in the plane normal to {@code normal}. */
	private static void ring(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 centre, Vec3 normal, float radius, int colour,
			float alpha, Vec3 cam, int n) {
		if (alpha <= 0.01f || radius <= 0.01f) {
			return;
		}
		Vec3 nrm = normal.normalize();
		Vec3 a = nrm.cross(new Vec3(0, 1, 0));
		if (a.lengthSqr() < 1.0e-6) {
			a = nrm.cross(new Vec3(1, 0, 0));
		}
		a = a.normalize();
		Vec3 b = nrm.cross(a).normalize();
		float w = glow ? Math.max(0.035f, radius * 0.07f) : Math.max(0.015f, radius * 0.025f);
		Vec3 prev = null;
		for (int i = 0; i <= n; i++) {
			double t = i * Math.PI * 2 / n;
			Vec3 pt = centre.add(a.scale(Math.cos(t) * radius)).add(b.scale(Math.sin(t) * radius));
			if (prev != null) {
				BeamDraw.segment(vc, pose, prev, pt, cam, w, w, colour, alpha, alpha);
			}
			prev = pt;
		}
	}
}
