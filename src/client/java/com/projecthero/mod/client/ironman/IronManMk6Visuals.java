package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Mk VI Suitcase moveset, the drawn FX on top of the poses (called from {@link IronManAbilityVisuals} in its two passes
 * -- the soft glow, then the bright additive core): repulsor muzzle rings, both palms glowing while the charge spins up and a big
 * double ring on the release, the wrists' laser glints, the Laser Slice's two red laser arcs sweeping the 120-degree arc, the Unibeam's
 * chest ring, the Overcharge's shock rings rolling out to 8 blocks, the Jet Boost's thrust cones, the Barrel Roll's spiral, the rocket
 * pods' flashes, the Targeting sweep (the wearer's own view) and the Turbo Ram's shock cone.
 */
final class IronManMk6Visuals {
	private static final int ARC = 0x9FE8FF;
	private static final int LASER = 0xFF3020;
	private static final int FLAME = 0xFF9A3C;
	private static final int GOLD = 0xFFC83C;

	private IronManMk6Visuals() {
	}

	static void draw(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, int anim, float pt, float age, float now, Vec3 cam) {
		Vec3 base = p.getPosition(pt);
		Vec3 look = p.getViewVector(pt);
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 eye = p.getEyePosition(pt);
		Vec3 chest = base.add(0, p.getBbHeight() * 0.72, 0).add(look.x * 0.3, 0, look.z * 0.3);
		// v0.17.7 (user): the Mk IX wears these shared moves in its repulsors' pink-red
		boolean pk = com.projecthero.mod.ironman.ability.era1.IronManArmoury.pink(com.projecthero.mod.ironman.IronManArmor.wornSuitId(p));
		int arc = pk ? 0xFF5A6A : ARC;
		int laser = pk ? 0xFF4A62 : LASER;
		switch (anim) {
			case IronManAbilityFx.MK6_REPULSOR, IronManAbilityFx.MK6_REPULSOR_LEFT -> {
				boolean left = anim == IronManAbilityFx.MK6_REPULSOR_LEFT;
				if (age <= 5f) {
					float k = Mth.clamp(age / 5f, 0f, 1f);
					Vec3 hand = eye.add(look.scale(0.9)).add(right.scale(left ? -0.3 : 0.3)).add(0, -0.35, 0);
					ring(vc, pose, hand.add(look.scale(k * 0.6)), look, 0.14f + k * 0.55f, glow ? arc : 0xFFFFFF, (1f - k) * 0.85f, cam, 16,
							glow ? 0.05f : 0.018f);
				}
			}
			case IronManAbilityFx.MK6_CHARGING -> {
				// both palms glowing harder as the charge builds, a ring spinning in front of each
				float k = Mth.clamp(age / (float) EraTwoMk6Moves.CHARGE_TICKS, 0.2f, 1f);
				for (int side = -1; side <= 1; side += 2) {
					Vec3 hand = eye.add(look.scale(0.85)).add(right.scale(side * 0.35)).add(0, -0.35, 0);
					float spin = now * 0.6f;
					ring(vc, pose, hand.add(look.scale(0.1)), look, 0.08f + 0.12f * k + 0.02f * Mth.sin(spin), glow ? arc : 0xFFFFFF, 0.5f + 0.4f * k,
							cam, 12, glow ? 0.06f : 0.02f);
				}
			}
			case IronManAbilityFx.MK6_CHARGED_BLAST -> {
				if (age <= 8f) {
					float k = Mth.clamp(age / 8f, 0f, 1f);
					Vec3 mid = eye.add(look.scale(1.0)).add(0, -0.35, 0);
					ring(vc, pose, mid.add(look.scale(k * 1.2)), look, 0.3f + k * 1.2f, glow ? arc : 0xFFFFFF, (1f - k) * 0.9f, cam, 24,
							glow ? 0.09f : 0.03f);
					ring(vc, pose, mid.add(look.scale(k * 0.6)), look, 0.2f + k * 0.7f, glow ? GOLD : 0xFFFFFF, (1f - k) * 0.6f, cam, 20,
							glow ? 0.05f : 0.02f);
				}
			}
			case IronManAbilityFx.MK6_WRIST_LASERS -> {
				// a hot red glint on each wrist emitter
				for (int side = -1; side <= 1; side += 2) {
					Vec3 wrist = eye.add(look.scale(0.65)).add(right.scale(side * 0.4)).add(0, -0.42, 0);
					float flick = 0.06f + 0.02f * Mth.sin(now * 3.3f + side);
					ring(vc, pose, wrist, look, flick, glow ? laser : 0xFFE0D0, 0.85f, cam, 10, glow ? 0.05f : 0.02f);
				}
			}
			case IronManAbilityFx.MK6_LASER_SLICE -> {
				// two thin red laser lines sweeping round the 120-degree arc in front, fading after the spin
				float k = Mth.clamp(age / 8f, 0f, 1f);
				float fade = 1f - Mth.clamp((age - 8f) / 4f, 0f, 1f);
				Vec3 flat = new Vec3(look.x, 0, look.z);
				flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : flat.normalize();
				Vec3 r2 = new Vec3(-flat.z, 0, flat.x);
				double half = Math.toRadians(EraTwoMk6Moves.SLICE_ARC_DEG / 2.0);
				double sweep = -half + 2.0 * half * k;
				Vec3 c = base.add(0, 1.05, 0);
				for (int side = -1; side <= 1; side += 2) {
					double a = side < 0 ? sweep : -sweep;
					Vec3 d = flat.scale(Math.cos(a)).add(r2.scale(Math.sin(a)));
					Vec3 from = c.add(d.scale(0.5)).add(0, side * 0.08, 0);
					Vec3 to = c.add(d.scale(EraTwoMk6Moves.SLICE_RADIUS)).add(0, side * 0.08, 0);
					BeamDraw.beam(vc, glow, pose, from, to, cam, glow ? 0.16f : 0.12f, glow ? laser : 0xFFD8C8, 0.9f * fade);
				}
				// the swept arc left glowing on the air
				Vec3 prev = null;
				int n = 20;
				for (int i = 0; i <= n; i++) {
					double a = -half + 2.0 * half * Math.min(k, i / (double) n);
					Vec3 d = flat.scale(Math.cos(a)).add(r2.scale(Math.sin(a)));
					Vec3 pt2 = c.add(d.scale(EraTwoMk6Moves.SLICE_RADIUS * 0.85));
					if (prev != null) {
						BeamDraw.segment(vc, pose, prev, pt2, cam, glow ? 0.1f : 0.03f, glow ? 0.1f : 0.03f, glow ? laser : 0xFFC0B0, 0.6f * fade,
								0.6f * fade);
					}
					prev = pt2;
				}
			}
			case IronManAbilityFx.MK6_UNIBEAM -> {
				float pulse = 0.25f + 0.04f * Mth.sin(now * 1.7f);
				ring(vc, pose, chest.add(look.scale(0.2)), look, pulse, glow ? arc : 0xFFFFFF, 0.8f, cam, 20, glow ? 0.07f : 0.025f);
			}
			case IronManAbilityFx.MK6_OVERCHARGE -> {
				// shock rings rolling out flat along the ground to the blast's edge, a flash ring off the chest
				for (int i = 0; i < 3; i++) {
					float k = Mth.clamp((age - i * 2f) / 12f, 0f, 1f);
					if (k > 0f && k < 1f) {
						ring(vc, pose, base.add(0, 0.15 + i * 0.5, 0), new Vec3(0, 1, 0), 0.5f + k * (float) EraTwoMk6Moves.OVERCHARGE_RADIUS,
								glow ? arc : 0xFFFFFF, (1f - k) * 0.8f, cam, 48, glow ? 0.12f : 0.04f);
					}
				}
				if (age < 6f) {
					float k = age / 6f;
					ring(vc, pose, chest, look, 0.3f + k * 1.6f, glow ? arc : 0xFFFFFF, (1f - k), cam, 24, glow ? 0.12f : 0.04f);
				}
			}
			case IronManAbilityFx.MK6_JET_BOOST -> {
				if (age > 9f) {
					return;
				}
				float k = age / 9f;
				Vec3 back = look.scale(-1);
				for (int side = -1; side <= 1; side += 2) {
					Vec3 foot = base.add(right.scale(side * 0.15)).add(0, 0.1, 0);
					BeamDraw.segment(vc, pose, foot, foot.add(back.scale(1.6 * (1f - k * 0.5f))).add(0, -0.2, 0), cam, glow ? 0.18f : 0.07f, 0.01f,
							glow ? FLAME : 0xFFF0D0, 0.85f * (1f - k), 0f);
				}
			}
			case IronManAbilityFx.MK6_BARREL_ROLL, IronManAbilityFx.MK6_BARREL_ROLL_LEFT -> {
				if (!glow || age > 8f) {
					return;
				}
				// a spiral of light round the line of the roll
				boolean left = anim == IronManAbilityFx.MK6_BARREL_ROLL_LEFT;
				Vec3 axis = left ? right.scale(-1) : right;
				Vec3 c = base.add(0, p.getBbHeight() * 0.5, 0);
				float k = age / 8f;
				Vec3 up = new Vec3(0, 1, 0);
				Vec3 prev = null;
				for (int i = 0; i <= 16; i++) {
					double a = i / 16.0 * Math.PI * 2 + age * 0.8;
					Vec3 pt2 = c.add(axis.scale(-0.6 + i / 16.0 * 1.2)).add(up.scale(Math.cos(a) * 0.7)).add(look.scale(Math.sin(a) * 0.7));
					if (prev != null) {
						BeamDraw.segment(vc, pose, prev, pt2, cam, 0.03f, 0.03f, ARC, 0.5f * (1f - k), 0.5f * (1f - k));
					}
					prev = pt2;
				}
			}
			case IronManAbilityFx.MK6_MINI_ROCKETS -> {
				if (age > 5f) {
					return;
				}
				float k = age / 5f;
				for (int side = -1; side <= 1; side += 2) {
					Vec3 pod = eye.add(0, 0.1, 0).add(right.scale(side * 0.45));
					ring(vc, pose, pod.add(look.scale(0.3 + k * 0.4)), look, 0.08f + k * 0.3f, glow ? FLAME : 0xFFFFFF, (1f - k) * 0.8f, cam, 12,
							glow ? 0.05f : 0.02f);
				}
			}
			case IronManAbilityFx.MK6_TARGETING -> {
				if (p != Minecraft.getInstance().player || !glow) {
					return;
				}
				for (int i = 0; i < 2; i++) {
					float k = Mth.clamp((age - i * 3f) / 12f, 0f, 1f);
					if (k > 0f && k < 1f) {
						ring(vc, pose, base.add(0, 0.1, 0), new Vec3(0, 1, 0), 0.5f + k * (float) EraTwoMk6Moves.TARGETING_RANGE * 0.5f, 0xFF6050,
								(1f - k) * 0.5f, cam, 64, 0.06f);
					}
				}
			}
			case IronManAbilityFx.MK6_TURBO_RAM -> {
				if (age > 10f) {
					return;
				}
				float k = age / 10f;
				Vec3 front = base.add(0, p.getBbHeight() * 0.55, 0).add(look.scale(0.7 + k * 0.3));
				ring(vc, pose, front, look, 0.5f + 0.15f * Mth.sin(now), glow ? GOLD : 0xFFFFFF, 0.7f * (1f - k), cam, 20, glow ? 0.08f : 0.03f);
				ring(vc, pose, front.subtract(look.scale(0.6)), look, 0.75f, glow ? FLAME : 0xFFFFFF, 0.45f * (1f - k), cam, 20, glow ? 0.06f : 0.02f);
			}
			default -> {
			}
		}
	}

	/** A ring of camera-facing segments round {@code centre}, in the plane normal to {@code normal}. */
	static void ring(VertexConsumer vc, PoseStack.Pose pose, Vec3 centre, Vec3 normal, float radius, int colour, float alpha, Vec3 cam, int n,
			float width) {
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
		Vec3 prev = null;
		for (int i = 0; i <= n; i++) {
			double t = i * Math.PI * 2 / n;
			Vec3 pt = centre.add(a.scale(Math.cos(t) * radius)).add(b.scale(Math.sin(t) * radius));
			if (prev != null) {
				BeamDraw.segment(vc, pose, prev, pt, cam, width, width, colour, alpha, alpha);
			}
			prev = pt;
		}
	}
}
