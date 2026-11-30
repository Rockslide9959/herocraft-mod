package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Mk V Stealth moveset, the drawn FX on top of the poses (called from {@link IronManAbilityVisuals} in its two passes
 * -- the translucent pass, then the bright additive core). Most of the Mk V is QUIET, so most of it is drawn in the translucent pass
 * only (no glow): the Air Repulsor's clear ripple rings rolling out from the palm, the Shadow Dash's faint streak rings, the camo's
 * refracting sweep down the body, the decoy's shimmer at the feet, the jammer's flickering static rings. Only the Repulsor Blast gets
 * a real glowing muzzle ring. A camouflaged wearer's FX are drawn at a third for everyone but himself; the Scan's sweep is drawn for
 * the wearer alone.
 */
final class IronManMk5Visuals {
	private static final int AIR = 0xE6F2FF;
	private static final int ARC = 0x9FE8FF;
	private static final int STATIC = 0x9AF2C4;
	/** v0.17.7 (user): the Mk V's Repulsor Blast is red -- its muzzle ring and palm flare. */
	private static final int RED = 0xFF2A1E;

	private IronManMk5Visuals() {
	}

	static void draw(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, int anim, float pt, float age, float now, Vec3 cam) {
		Vec3 base = p.getPosition(pt);
		Vec3 look = p.getViewVector(pt);
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 eye = p.getEyePosition(pt);
		boolean self = p == Minecraft.getInstance().player;
		float seen = p.isInvisible() && !self ? 0.33f : 1f;
		switch (anim) {
			case IronManAbilityFx.MK5_AIR_REPULSOR, IronManAbilityFx.MK5_AIR_REPULSOR_LEFT -> {
				if (!glow) {
					return; // clear air: no additive glow at all
				}
				boolean left = anim == IronManAbilityFx.MK5_AIR_REPULSOR_LEFT;
				Vec3 hand = eye.add(look.scale(0.9)).add(right.scale(left ? -0.3 : 0.3)).add(0, -0.35, 0);
				// three ripple rings rolling out along the aim, widening and thinning to nothing
				for (int i = 0; i < 3; i++) {
					float k = Mth.clamp((age - i * 1.2f) / 7f, 0f, 1f);
					if (k > 0f && k < 1f) {
						Vec3 c = hand.add(look.scale(0.2 + k * Math.min(EraOneMk5Moves.AIR_RANGE * 0.4, 5.0)));
						ring(vc, pose, c, look, 0.12f + k * 0.55f, AIR, (1f - k) * 0.35f * seen, cam, 20, 0.02f);
					}
				}
			}
			case IronManAbilityFx.MK5_BLAST, IronManAbilityFx.MK5_BLAST_LEFT -> {
				boolean left = anim == IronManAbilityFx.MK5_BLAST_LEFT;
				if (age <= 5f) {
					float k = Mth.clamp(age / 5f, 0f, 1f);
					Vec3 hand = eye.add(look.scale(0.9)).add(right.scale(left ? -0.3 : 0.3)).add(0, -0.35, 0);
					ring(vc, pose, hand.add(look.scale(k * 0.6)), look, 0.15f + k * 0.6f, glow ? RED : 0xFFB0A8, (1f - k) * 0.85f, cam, 18,
							glow ? 0.05f : 0.018f);
					// the red palm flare: a small bright red disc of rings at the hand, fading out
					if (glow) {
						for (int i = 1; i <= 3; i++) {
							ring(vc, pose, hand, look, 0.05f * i, RED, (1f - k) * 0.9f, cam, 12, 0.05f);
						}
					}
				}
			}
			case IronManAbilityFx.MK5_DASH -> {
				if (!glow || age > 7f) {
					return;
				}
				float k = age / 7f;
				Vec3 back = base.add(0, p.getBbHeight() * 0.5, 0).subtract(look.scale(0.5 + k * 1.5));
				ring(vc, pose, back, look, 0.35f + k * 0.6f, AIR, (1f - k) * 0.3f * seen, cam, 18, 0.02f);
			}
			case IronManAbilityFx.MK5_CAMO -> {
				if (!glow) {
					return;
				}
				// a refracting band sweeping down the body as the suit bends the light round itself
				float k = Mth.clamp(age / 10f, 0f, 1f);
				Vec3 c = base.add(0, p.getBbHeight() * (1.05 - k), 0);
				ring(vc, pose, c, new Vec3(0, 1, 0), 0.45f, ARC, (1f - k) * 0.45f * seen, cam, 22, 0.03f);
				ring(vc, pose, c.add(0, 0.12, 0), new Vec3(0, 1, 0), 0.5f, AIR, (1f - k) * 0.25f * seen, cam, 22, 0.02f);
			}
			case IronManAbilityFx.MK5_DECOY -> {
				if (!glow) {
					return;
				}
				float k = Mth.clamp(age / 12f, 0f, 1f);
				Vec3 c = base.add(look.x * 0.8, 0.05, look.z * 0.8);
				ring(vc, pose, c, new Vec3(0, 1, 0), 0.3f + k * 0.5f, ARC, (1f - k) * 0.4f * seen, cam, 20, 0.025f);
			}
			case IronManAbilityFx.MK5_SCAN -> {
				if (!self || !glow) {
					return; // the sweep would give him away: his own view only
				}
				for (int i = 0; i < 2; i++) {
					float k = Mth.clamp((age - i * 3f) / 12f, 0f, 1f);
					if (k > 0f && k < 1f) {
						ring(vc, pose, base.add(0, 0.1, 0), new Vec3(0, 1, 0), 0.5f + k * 12f, ARC, (1f - k) * 0.5f, cam, 64, 0.06f);
					}
				}
			}
			case IronManAbilityFx.MK5_JAMMER -> {
				if (!glow) {
					return;
				}
				// static rings flickering out to the field's edge
				int seed = (int) (now * 3f);
				for (int i = 0; i < 3; i++) {
					float k = Mth.clamp((age - i * 2f) / 12f, 0f, 1f);
					if (k > 0f && k < 1f && (seed + i) % 3 != 0) {
						float r = 0.5f + k * (float) EraOneMk5Moves.JAMMER_RADIUS;
						ring(vc, pose, base.add(0, 0.3 + i * 0.6, 0), new Vec3(0, 1, 0), r, STATIC, (1f - k) * 0.45f * seen, cam, 48, 0.05f);
					}
				}
			}
			default -> {
			}
		}
	}

	/** A ring of camera-facing segments round {@code centre}, in the plane normal to {@code normal}. */
	private static void ring(VertexConsumer vc, PoseStack.Pose pose, Vec3 centre, Vec3 normal, float radius, int colour, float alpha, Vec3 cam,
			int n, float width) {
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
