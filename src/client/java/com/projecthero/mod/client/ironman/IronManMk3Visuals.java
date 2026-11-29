package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Mk III Classic moveset, the drawn FX on top of the poses (called from {@link IronManAbilityVisuals} in its two
 * passes -- a soft glow, then the bright core): repulsor muzzle rings off the palm(s), the Servo Punch's shock ring, the Dive
 * Strike's falling streak and the slam's ground shock rings, the Jet Boost's thruster cone, the Hover Strike's stabiliser rings
 * and lock ring, the Unibeam's flaring chest rings, the Magnetic Pull's in-rolling field rings, the Power Tap's crackling arcs
 * and the Turbo Ram's shoulder shock cone.
 */
final class IronManMk3Visuals {
	private static final int RED = 0xE0281E;
	private static final int GOLD = 0xFFC83C;
	private static final int ARC = 0x9FE8FF;

	private IronManMk3Visuals() {
	}

	static void draw(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, int anim, float pt, float age, float now, Vec3 cam) {
		Vec3 base = p.getPosition(pt);
		Vec3 look = p.getViewVector(pt);
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 eye = p.getEyePosition(pt);
		switch (anim) {
			case IronManAbilityFx.MK3_REPULSOR -> muzzle(vc, glow, pose, eye.add(look.scale(0.9)).add(right.scale(0.3)).add(0, -0.35, 0), look, age,
					0.8f, cam);
			// v0.17.7 (user): the shot from the left palm
			case IronManAbilityFx.MK3_REPULSOR_LEFT -> muzzle(vc, glow, pose, eye.add(look.scale(0.9)).add(right.scale(-0.3)).add(0, -0.35, 0), look,
					age, 0.8f, cam);
			case IronManAbilityFx.MK3_BARRAGE -> {
				float k = (age % 4f) / 4f;
				boolean rightHand = ((int) (age / 4f)) % 2 == 0;
				Vec3 hand = eye.add(look.scale(0.9)).add(right.scale(rightHand ? 0.3 : -0.3)).add(0, -0.35, 0);
				ring(vc, glow, pose, hand.add(look.scale(k * 0.5)), look, 0.12f + k * 0.45f, glow ? ARC : 0xFFFFFF, (1f - k) * 0.8f, cam, 14);
			}
			case IronManAbilityFx.MK3_SERVO_PUNCH, IronManAbilityFx.MK3_FLYING_PUNCH -> {
				if (age > 3f && age < 9f) {
					float k = (age - 3f) / 6f;
					Vec3 fist = eye.add(look.scale(1.2 + k * 0.6)).add(right.scale(0.15)).add(0, -0.25, 0);
					ring(vc, glow, pose, fist, look, 0.2f + k * 0.8f, glow ? GOLD : 0xFFFFFF, (1f - k) * 0.85f, cam, 18);
				}
			}
			case IronManAbilityFx.MK3_DIVE -> {
				Vec3 top = base.add(0, p.getBbHeight() + 1.5, 0);
				BeamDraw.segment(vc, pose, base.add(0, p.getBbHeight(), 0), top, cam, glow ? 0.35f : 0.1f, glow ? 0.05f : 0.02f,
						glow ? 0xFF7A1E : 0xFFE0A0, 0.7f, 0f);
			}
			case IronManAbilityFx.MK3_DIVE_SLAM -> {
				for (int i = 0; i < 2; i++) {
					float k = Mth.clamp((age - i * 1.5f) / 8f, 0f, 1f);
					if (k > 0f && k < 1f) {
						ring(vc, glow, pose, base.add(0, 0.1, 0), new Vec3(0, 1, 0), 0.3f + (float) EraOneMk3Moves.DIVE_RADIUS * k,
								glow ? (i == 0 ? GOLD : RED) : 0xFFFFFF, (1f - k) * 0.9f, cam, 44);
					}
				}
			}
			case IronManAbilityFx.MK3_JET_BOOST -> {
				if (age < 8f) {
					float k = age / 8f;
					Vec3 back = base.add(0, p.getBbHeight() * 0.4, 0).subtract(look.scale(0.4 + k * 1.2));
					ring(vc, glow, pose, back, look, 0.25f + k * 0.9f, glow ? 0xFF8A2A : 0xFFFFFF, (1f - k) * 0.8f, cam, 18);
				}
			}
			case IronManAbilityFx.MK3_HOVER_STRIKE -> {
				// round 3: the hover's stabiliser rings under the boots + a red lock ring out on the aim
				float pulse = 0.5f + 0.5f * Mth.sin(now * 0.4f);
				ring(vc, glow, pose, base.add(0, -0.1, 0), new Vec3(0, 1, 0), 0.45f + 0.05f * pulse, glow ? ARC : 0xFFFFFF, 0.35f + 0.3f * pulse, cam,
						20);
				ring(vc, glow, pose, base.add(0, -0.45, 0), new Vec3(0, 1, 0), 0.3f, glow ? GOLD : 0xFFFFFF, 0.25f + 0.2f * pulse, cam, 16);
				float lock = Mth.clamp(age / 8f, 0f, 1f);
				ring(vc, glow, pose, eye.add(look.scale(3.0)), look, 0.9f - 0.5f * lock, glow ? RED : 0xFFFFFF, 0.3f + 0.5f * lock, cam, 24);
			}
			case IronManAbilityFx.MK3_UNIBEAM -> {
				// round 3: the chest reactor flaring -- a bright pulsing disc of rings in front of the chest
				Vec3 chest = base.add(0, p.getBbHeight() * 0.68, 0).add(look.scale(0.3));
				float pulse = 0.5f + 0.5f * Mth.sin(now * 1.3f);
				ring(vc, glow, pose, chest, look, 0.22f + 0.05f * pulse, glow ? ARC : 0xFFFFFF, 0.9f, cam, 18);
				ring(vc, glow, pose, chest.add(look.scale(0.15)), look, 0.4f + 0.1f * pulse, glow ? ARC : 0xFFFFFF, 0.5f, cam, 22);
				ring(vc, glow, pose, chest.add(look.scale(0.4)), look, 0.6f + 0.15f * pulse, glow ? 0xFFFFFF : 0xFFFFFF, 0.25f, cam, 24);
			}
			case IronManAbilityFx.MK3_MAGNETIC_PULL -> {
				// round 3: field rings rolling in from the aim to the palms
				for (int i = 0; i < 3; i++) {
					float k = Mth.clamp((age - i * 2f) / 10f, 0f, 1f);
					if (k > 0f && k < 1f) {
						Vec3 c = eye.add(look.scale(6.0 * (1f - k) + 0.8)).add(0, -0.3, 0);
						ring(vc, glow, pose, c, look, 0.3f + 1.8f * (1f - k), glow ? ARC : 0xFFFFFF, k * 0.75f, cam, 28);
					}
				}
			}
			case IronManAbilityFx.MK3_POWER_TAP -> {
				// short jagged arcs flickering round the body, drawn toward the chest
				Vec3 chest = base.add(0, p.getBbHeight() * 0.65, 0);
				int seed = (int) (now * 2f);
				for (int i = 0; i < 3; i++) {
					double a = (seed * 2.3 + i * 2.1) % (Math.PI * 2);
					Vec3 out = chest.add(Math.cos(a) * 1.2, -0.6 + ((seed + i) % 3) * 0.5, Math.sin(a) * 1.2);
					Vec3 mid = out.add(chest).scale(0.5).add(0.2 * Math.sin(seed + i), 0.2 * Math.cos(seed * 1.3 + i), 0);
					BeamDraw.segment(vc, pose, out, mid, cam, glow ? 0.06f : 0.02f, glow ? 0.06f : 0.02f, glow ? ARC : 0xFFFFFF, 0.9f, 0.9f);
					BeamDraw.segment(vc, pose, mid, chest, cam, glow ? 0.06f : 0.02f, glow ? 0.04f : 0.015f, glow ? ARC : 0xFFFFFF, 0.9f, 0.6f);
				}
			}
			case IronManAbilityFx.MK3_TURBO_RAM -> {
				if (age < 10f) {
					float k = age / 10f;
					Vec3 front = base.add(0, p.getBbHeight() * 0.6, 0).add(look.scale(0.7 + k * 0.4));
					ring(vc, glow, pose, front, look, 0.6f + k * 0.5f, glow ? RED : 0xFFFFFF, (1f - k) * 0.85f, cam, 20);
					ring(vc, glow, pose, front.subtract(look.scale(0.5)), look, 0.9f + k * 0.4f, glow ? GOLD : 0xFFFFFF, (1f - k) * 0.6f, cam, 20);
				}
			}
			default -> {
			}
		}
	}

	private static void muzzle(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 hand, Vec3 look, float age, float size, Vec3 cam) {
		if (age > 5f) {
			return;
		}
		float k = Mth.clamp(age / 5f, 0f, 1f);
		ring(vc, glow, pose, hand.add(look.scale(k * 0.7)), look, (0.15f + k * 0.7f) * size, glow ? ARC : 0xFFFFFF, (1f - k) * 0.85f, cam, 18);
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
		float w = glow ? Math.max(0.04f, radius * 0.08f) : Math.max(0.015f, radius * 0.025f);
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
