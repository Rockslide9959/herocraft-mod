package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.IronManAbilityFx;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Mk VII Silver Centurion moveset, the drawn FX (called from {@link IronManAbilityVisuals} in its two passes): the
 * Tri-Beam Unibeam (beam kind 30) -- three ice-white beams on the corners of a slowly turning triangle round a bright core, out of the
 * triangular chest reactor -- and the arm-mounted Energy Shield while it is raised: a hexagonal pane of light over the left forearm,
 * its rim and spokes bright, a faint fill.
 */
final class IronManMk7Visuals {
	private static final int ICE = 0xC8EEFF;
	private static final int SHIELD = 0x8FD8FF;

	private IronManMk7Visuals() {
	}

	/** Beam kind 30: the Tri-Beam. */
	static void triBeam(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 a, Vec3 b, float now, Vec3 cam) {
		Vec3 dir = b.subtract(a);
		if (dir.lengthSqr() < 1.0e-6) {
			return;
		}
		Vec3 f = dir.normalize();
		Vec3 r = f.cross(new Vec3(0, 1, 0));
		r = r.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : r.normalize();
		Vec3 u = r.cross(f).normalize();
		float flicker = 0.92f + 0.08f * Mth.sin(now * 2.1f);
		// the core
		BeamDraw.beam(vc, glow, pose, a, b, cam, 0.42f * flicker, glow ? ICE : 0xFFFFFF, 1f);
		// three beams on a turning triangle, opening a little with distance
		double turn = now * 0.12;
		for (int i = 0; i < 3; i++) {
			double ang = turn + i * Math.PI * 2 / 3;
			Vec3 off = r.scale(Math.cos(ang)).add(u.scale(Math.sin(ang)));
			Vec3 a1 = a.add(off.scale(0.16));
			Vec3 b1 = b.add(off.scale(0.36));
			BeamDraw.beam(vc, glow, pose, a1, b1, cam, 0.2f * flicker, glow ? ICE : 0xF2FBFF, 0.85f);
		}
		// the triangle's rim at the chest
		if (glow) {
			for (int i = 0; i < 3; i++) {
				double a0 = turn + i * Math.PI * 2 / 3;
				double a2 = turn + (i + 1) * Math.PI * 2 / 3;
				Vec3 p0 = a.add(r.scale(Math.cos(a0) * 0.22)).add(u.scale(Math.sin(a0) * 0.22));
				Vec3 p1 = a.add(r.scale(Math.cos(a2) * 0.22)).add(u.scale(Math.sin(a2) * 0.22));
				BeamDraw.segment(vc, pose, p0, p1, cam, 0.05f, 0.05f, ICE, 0.9f, 0.9f);
			}
		}
	}

	/** The poses' FX (only the raised Energy Shield draws anything). */
	static void draw(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, int anim, float pt, float age, float now, Vec3 cam) {
		if (anim != IronManAbilityFx.MK7_SHIELD_BLOCK && anim != IronManAbilityFx.MK7_SHIELD_BASH) {
			return;
		}
		Vec3 look = p.getViewVector(pt);
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : flat.normalize();
		Vec3 right = flat.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = right.cross(flat).normalize();
		float reach = anim == IronManAbilityFx.MK7_SHIELD_BASH ? 0.75f + 0.35f * Mth.clamp(1f - age / 6f, 0f, 1f) : 0.75f;
		Vec3 c = p.getPosition(pt).add(0, p.getBbHeight() * 0.62, 0).add(flat.scale(reach)).add(right.scale(-0.2));
		float pulse = 0.85f + 0.15f * Mth.sin(now * 0.6f);
		double rad = 0.62;
		Vec3[] hex = new Vec3[6];
		for (int i = 0; i < 6; i++) {
			double a = Math.PI / 6 + i * Math.PI / 3;
			hex[i] = c.add(right.scale(Math.cos(a) * rad)).add(up.scale(Math.sin(a) * rad));
		}
		for (int i = 0; i < 6; i++) {
			BeamDraw.segment(vc, pose, hex[i], hex[(i + 1) % 6], cam, 0.05f, 0.05f, glow ? SHIELD : 0xE8F8FF, 0.85f * pulse, 0.85f * pulse);
			BeamDraw.segment(vc, pose, c, hex[i], cam, 0.02f, 0.02f, glow ? SHIELD : 0xE8F8FF, 0.5f * pulse, 0.5f * pulse);
		}
		if (glow) {
			for (int i = 0; i < 6; i++) {
				BeamDraw.segment(vc, pose, c, hex[i].add(hex[(i + 1) % 6]).scale(0.5), cam, 0.3f, 0.3f, 0x50C8FF, 0.18f * pulse, 0.05f);
			}
		}
	}
}
