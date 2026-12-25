package com.projecthero.mod.client.ironman;

import java.util.Random;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.ability.era1.sneakc.EraOneSneakC;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk1IronCharge;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk2GoldenSpin;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk3ShockBurst;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) the drawn light of the Mk I to Mk V Sneak+C attacks: hot streaks off the Mk I's shoulders, the Mk II's gold ribbons,
 * the Mk III's blue-white lightning, the Mk V trap's red arcs and the Mk IV's burst rings. Two passes, like everything in
 * {@link IronManAbilityVisuals}: soft glow, then bright core.
 */
final class SneakCEraOneVisuals {
	private static final int GOLD = 0xFFC83C, GOLD_CORE = 0xFFF0B0;
	private static final int SHOCK = 0x4FA8FF, SHOCK_CORE = 0xDFF4FF;
	private static final int TRAP = 0xFF2A3A, TRAP_CORE = 0xFFC0B0;
	private static final int WATER = 0x3F9FE8, WATER_CORE = 0xBFE8FF;
	private static final int HEAT = 0xFF7A20, HEAT_CORE = 0xFFD080;

	private SneakCEraOneVisuals() {
	}

	static int life(int kind) {
		return kind == EraOneSneakC.BEAM_WATER_BURST ? 11 : kind == EraOneSneakC.BEAM_TRAP ? 9 : 7;
	}

	// ---------------------------------------------------------------- sent once, drawn for a few ticks

	static void beam(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 a, Vec3 b, int kind, float age, long born, Vec3 cam) {
		float fade = Mth.clamp(1f - age / life(kind), 0f, 1f);
		if (kind == EraOneSneakC.BEAM_WATER_BURST) {
			waterBurst(vc, glow, pose, a, (float) a.distanceTo(b), age, fade, cam);
			return;
		}
		boolean trap = kind == EraOneSneakC.BEAM_TRAP;
		// a new crooked path every other tick, the same for both passes
		long seed = born * 31 + (int) (age / 2f) * 7919L + Double.hashCode(b.x * 13 + b.y * 7 + b.z) + Double.hashCode(a.x + a.z * 3);
		arc(vc, glow, pose, a, b, new Random(seed), trap ? 0.1f : 0.15f, trap ? TRAP : SHOCK, trap ? TRAP_CORE : SHOCK_CORE, fade, cam, true);
	}

	/** One crooked bolt from {@code a} to {@code b}, with a stray fork or two. */
	private static void arc(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 a, Vec3 b, Random r, float width, int colour, int core,
			float alpha, Vec3 cam, boolean forks) {
		double len = a.distanceTo(b);
		int n = Mth.clamp((int) (len * 1.6), 3, 14);
		double jag = Math.min(0.45, 0.1 + len * 0.05);
		Vec3 prev = a;
		for (int i = 1; i <= n; i++) {
			Vec3 at = a.lerp(b, i / (double) n);
			Vec3 stray = new Vec3(r.nextDouble() - 0.5, r.nextDouble() - 0.5, r.nextDouble() - 0.5).scale(2 * jag);
			if (i < n) {
				at = at.add(stray);
			}
			line(vc, glow, pose, prev, at, cam, width, colour, core, alpha);
			if (forks && r.nextInt(4) == 0) {
				line(vc, glow, pose, at, at.add(stray.scale(2.2)), cam, width * 0.5f, colour, core, alpha * 0.8f);
			}
			prev = at;
		}
	}

	private static void line(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 a, Vec3 b, Vec3 cam, float width, int colour, int core,
			float alpha) {
		// thinner right up against the eye, or one arc fills the screen
		width *= Mth.clamp((float) a.add(b).scale(0.5).distanceTo(cam) / 4f, 0.15f, 1f);
		if (glow) {
			BeamDraw.segment(vc, pose, a, b, cam, width, width, colour, alpha * 0.5f, alpha * 0.5f);
		} else {
			BeamDraw.segment(vc, pose, a, b, cam, width * 0.35f, width * 0.35f, core, alpha, alpha);
		}
	}

	/** Rings of pressure running out to the blast's true edge. */
	private static void waterBurst(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 c, float radius, float age, float fade, Vec3 cam) {
		float k = Mth.clamp(age / 7f, 0f, 1f);
		float r = radius * (1f - (1f - k) * (1f - k));
		Vec3 up = new Vec3(0, 1, 0), x = new Vec3(1, 0, 0), z = new Vec3(0, 0, 1);
		ring(vc, glow, pose, c, x, z, r, 0.22f, WATER, WATER_CORE, fade, cam);
		ring(vc, glow, pose, c, x.add(up.scale(0.7)).normalize(), z, r * 0.85f, 0.12f, WATER, WATER_CORE, fade * 0.7f, cam);
		ring(vc, glow, pose, c, x, z.add(up.scale(-0.7)).normalize(), r * 0.85f, 0.12f, WATER, WATER_CORE, fade * 0.7f, cam);
	}

	private static void ring(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 c, Vec3 u, Vec3 v, float r, float width, int colour, int core,
			float alpha, Vec3 cam) {
		int n = 36;
		Vec3 prev = c.add(u.scale(r));
		for (int i = 1; i <= n; i++) {
			double a = Math.PI * 2 * i / n;
			Vec3 at = c.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
			line(vc, glow, pose, prev, at, cam, width, colour, core, alpha);
			prev = at;
		}
	}

	// ---------------------------------------------------------------- drawn off the pose while the move plays

	static void draw(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, int anim, float pt, float age, float now, Vec3 cam) {
		if (p.isInvisible()) {
			return;
		}
		Vec3 feet = p.getPosition(pt);
		switch (anim) {
			case EraOneSneakC.POSE_IRON_CHARGE -> charge(vc, glow, pose, p, feet, age, now, cam);
			case EraOneSneakC.POSE_GOLDEN_SPIN -> spin(vc, glow, pose, p, feet, pt, age, cam);
			case EraOneSneakC.POSE_SHOCK_BURST -> burst(vc, glow, pose, p, feet, age, now, cam);
			default -> {
			}
		}
	}

	private static boolean own(Player p) {
		Minecraft mc = Minecraft.getInstance();
		return p == mc.player && mc.options.getCameraType().isFirstPerson();
	}

	private static void charge(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, Vec3 feet, float age, float now, Vec3 cam) {
		float run = age - Mk1IronCharge.WINDUP_TICKS;
		float a = Mth.clamp(Math.min(run / 2f, (Mk1IronCharge.BLOCKS_TICKS + 2 - run) / 3f), 0f, 1f);
		Vec3 v = new Vec3(p.getDeltaMovement().x, 0, p.getDeltaMovement().z);
		if (a <= 0f || v.lengthSqr() < 0.01) {
			return;
		}
		Vec3 dir = v.normalize();
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		Random r = new Random((long) (now / 2f) * 7919L + p.getId());
		float wide = own(p) ? 1.0f : 0.45f;
		for (int i = 0; i < 8; i++) {
			double s = (i % 2 == 0 ? 1 : -1) * (wide + r.nextDouble() * 0.35);
			Vec3 from = feet.add(side.scale(s)).add(dir.scale(0.5 - r.nextDouble() * 0.5)).add(0, 0.5 + r.nextDouble() * 1.1, 0);
			Vec3 to = from.subtract(dir.scale(0.7 + r.nextDouble() * 0.9));
			if (glow) {
				BeamDraw.segment(vc, pose, from, to, cam, 0.05f, 0.01f, HEAT, a * 0.6f, 0f);
			} else {
				BeamDraw.segment(vc, pose, from, to, cam, 0.018f, 0.004f, HEAT_CORE, a * 0.9f, 0f);
			}
		}
	}

	private static void spin(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, Vec3 feet, float pt, float age, Vec3 cam) {
		float fade = Mth.clamp(Math.min((age - Mk2GoldenSpin.LEAD_TICKS) / 2f, (Mk2GoldenSpin.POSE_TICKS - age) / 4f), 0f, 1f);
		if (fade <= 0f) {
			return;
		}
		float yaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
		boolean own = own(p);
		for (int hand = 0; hand < 2; hand++) {
			// the gauntlet's own ribbon, then two fainter ones sweeping out to the move's reach
			ribbon(vc, glow, pose, feet.add(0, own ? 1.15 : 1.32, 0), yaw + hand * 180, age, own ? 1.5 : 0.95, 0.09f, fade, cam);
			ribbon(vc, glow, pose, feet.add(0, 0.95, 0), yaw + hand * 180, age - 0.6f, 2.2, 0.07f, fade * 0.7f, cam);
			ribbon(vc, glow, pose, feet.add(0, 0.55, 0), yaw + hand * 180, age - 1.2f, Mk2GoldenSpin.RADIUS, 0.06f, fade * 0.5f, cam);
		}
	}

	private static void ribbon(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 c, float yaw, float age, double r, float width, float alpha,
			Vec3 cam) {
		int n = 16;
		float back = 3.2f; // ticks of trail
		Vec3 prev = onTurn(c, yaw, age, r);
		for (int i = 1; i <= n; i++) {
			Vec3 at = onTurn(c, yaw, age - back * i / n, r);
			float a0 = alpha * (1f - (i - 1) / (float) n), a1 = alpha * (1f - i / (float) n);
			if (glow) {
				BeamDraw.segment(vc, pose, prev, at, cam, width, width, GOLD, a0 * 0.6f, a1 * 0.6f);
			} else {
				BeamDraw.segment(vc, pose, prev, at, cam, width * 0.4f, width * 0.4f, GOLD_CORE, a0, a1);
			}
			prev = at;
		}
	}

	/** Where a hand held straight out to the side is, {@code age} ticks into the spin. */
	private static Vec3 onTurn(Vec3 c, float yaw, float age, double r) {
		double a = Math.toRadians(yaw + Mk2GoldenSpin.turn(age));
		return c.add(-Math.cos(a) * r, 0, -Math.sin(a) * r);
	}

	private static void burst(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, Vec3 feet, float age, float now, Vec3 cam) {
		float after = age - Mk3ShockBurst.GATHER_TICKS;
		if (after < 0f) {
			// little arcs crawling over the suit, more of them as it builds
			Random r = new Random((long) now * 6151L + p.getId());
			int n = 2 + (int) age;
			float out = own(p) ? 0.85f : 0.42f;
			for (int i = 0; i < n; i++) {
				double a = r.nextDouble() * Math.PI * 2;
				Vec3 from = feet.add(Math.cos(a) * out, 0.2 + r.nextDouble() * 1.3, Math.sin(a) * out);
				double b = a + (r.nextDouble() - 0.5) * 1.6;
				Vec3 to = feet.add(Math.cos(b) * out, 0.2 + r.nextDouble() * 1.3, Math.sin(b) * out);
				arc(vc, glow, pose, from, to, r, 0.035f, SHOCK, SHOCK_CORE, 0.9f, cam, false);
			}
			return;
		}
		float k = after / 6f;
		if (k < 1f) {
			ring(vc, glow, pose, feet.add(0, 0.12, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.6f + 3.4f * SneakCEraOnePose.ease(k), 0.12f, SHOCK, SHOCK_CORE,
					1f - k, cam);
		}
	}
}
