package com.projecthero.mod.client.stand;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.stand.StandConfig;
import com.projecthero.mod.stand.StandType;
import com.projecthero.mod.stand.data.StandState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: Tusk (Stand users only, like every Stand), round 2 ("create better models for tusk act 1-4 ... we need final models"):
 * each Act its own modelled, textured, boned figure ({@link StandMesh}), animated here.
 * <ul>
 *   <li><b>Act 1</b> the sad larva floating at his shoulder: ears and antennae drooping and flicking, hearts swinging.</li>
 *   <li><b>Act 2</b> the little machine beside his head: pods bobbing, spine swaying, pincers that snap when it fires.</li>
 *   <li><b>Act 3</b> the crested walker hanging in the air beside him: claws rake forward when it fires.</li>
 *   <li><b>Act 4</b> the giant behind him: the skirt of plates sways in waves; it steps up and drives its fist forward.</li>
 * </ul>
 * Mandom is not drawn here ({@link MandomLayer}). Not entities: each frame placed from the user's interpolated position and the
 * synced state, like {@code StandRender}.
 */
public final class SmallStandRender {
	/** Blocks per model px: about 0.75, 1.0, 1.5 and 2.9 blocks tall. */
	private static final float[] SCALE = { 0.0166f, 0.0228f, 0.0268f, 0.0440f };
	/** The figure's middle (model px): what is placed and what it spins about. */
	private static final float[] MIDDLE = { 16f, 16f, 27f, 33f };
	private static final float[] LINE = { 0.15f, 0.15f, 0.19f, 0.22f };
	private static final float FIRE_TICKS = 14f;

	private SmallStandRender() {
	}

	static void render(PoseStack pose, MultiBufferSource buffers, Player p, StandState s, StandType type, float partial, Vec3 cam) {
		if (type != StandType.TUSK) {
			return; // Mandom: MandomLayer
		}
		Minecraft mc = Minecraft.getInstance();
		float age = p.level().getGameTime() - s.animStart + partial;
		float appear = 1f;
		if (s.animId == StandState.ANIM_SUMMON && age >= 0f && age < StandConfig.SUMMON_ANIM_TICKS) {
			appear = Mth.clamp(age / StandConfig.SUMMON_ANIM_TICKS, 0.05f, 1f);
		} else if (!s.summoned) {
			if (s.animId != StandState.ANIM_DISMISS || age < 0f || age >= StandConfig.SUMMON_ANIM_TICKS) {
				return;
			}
			appear = 1f - Mth.clamp(age / StandConfig.SUMMON_ANIM_TICKS, 0f, 0.95f);
		}
		int act = Mth.clamp(s.tuskAct, 1, 4);
		StandMesh mesh = StandMesh.get("tusk_act" + act);
		if (mesh == null) {
			return;
		}
		boolean firstPerson = p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
		float t = (p.level().getGameTime() % 72000L) + partial;
		float fire = s.animId == StandState.ANIM_FLICK && age >= 0f && age < FIRE_TICKS ? strike(age / FIRE_TICKS) : 0f;

		// ---- where it is
		Vec3 at = p.getPosition(partial);
		float bodyYaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
		float headYaw = p.getViewYRot(partial);
		boolean low = p.getPose() == Pose.SWIMMING && !p.isInWater();
		double saddle = p.isPassenger() ? 0.35 : 0.0;
		float bob = Mth.sin(t * 0.10f);
		Vec3 fwd = dir(firstPerson ? headYaw : bodyYaw);
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
		double ahead, side, up;
		switch (act) {
			case 1 -> {
				ahead = firstPerson ? 1.5 : low ? -0.15 : -0.1;
				side = firstPerson ? 1.0 : low ? 0.55 : 0.68;
				up = (firstPerson ? p.getEyeHeight() + 0.12 : low ? 1.15 : 1.62 + saddle) + bob * 0.05;
			}
			case 2 -> {
				ahead = firstPerson ? 2.0 : low ? -0.25 : -0.2;
				side = firstPerson ? 1.35 : 0.85;
				up = (firstPerson ? p.getEyeHeight() + 0.15 : low ? 1.2 : 1.6 + saddle) + bob * 0.04;
			}
			case 3 -> {
				ahead = firstPerson ? 3.0 : -0.35;
				side = firstPerson ? 2.0 : 1.05;
				up = (firstPerson ? p.getEyeHeight() + 0.05 : low ? 0.98 : 1.15 + saddle * 2.2) + bob * 0.05;
			}
			default -> {
				ahead = Mth.lerp(fire, -1.25f, firstPerson ? 3.4f : 0.25f);
				side = Mth.lerp(fire, 1.25f, firstPerson ? 2.3f : 1.6f);
				up = MIDDLE[3] * SCALE[3] + (p.isPassenger() ? 0.75 : 0.06) + bob * 0.03;
			}
		}
		if (act < 4) {
			ahead += fire * 0.22;
		}
		Vec3 pos = at.add(fwd.scale(ahead)).add(right.scale(side)).add(0, up, 0);
		float yaw = headYaw + (act <= 2 ? Mth.sin(t * 0.045f) * 16f * (1f - fire) : 0f);
		if (firstPerson && act < 4) {
			yaw -= 85f * (1f - fire); // idle it looks across the view, its face in profile; it turns ahead to fire
		}

		draw(pose, buffers, p, mesh, act, pos, yaw, t, fire, appear, cam);
	}

	/** One Act, posed for time {@code t} and strike {@code fire}, its middle at {@code pos}. */
	public static void draw(PoseStack pose, MultiBufferSource buffers, Player p, StandMesh mesh, int act, Vec3 pos, float yaw, float t, float fire,
			float appear, Vec3 cam) {
		mesh.reset();
		switch (act) {
			case 1 -> act1(mesh, t, fire);
			case 2 -> act2(mesh, t, fire);
			case 3 -> act3(mesh, t, fire);
			default -> act4(mesh, t, fire);
		}
		int packed = LevelRenderer.getLightColor(p.level(), BlockPos.containing(pos));
		int light = LightTexture.pack(Math.max(LightTexture.block(packed), 8), LightTexture.sky(packed));
		float scale = SCALE[act - 1] * appear;
		pose.pushPose();
		pose.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
		pose.mulPose(Axis.YP.rotationDegrees(-yaw - (1f - appear) * 360f)); // it spins out of nothing, like everything Tusk does
		pose.mulPose(Axis.XP.rotation(fire * (act == 4 ? 0.16f : 0.10f)));
		pose.scale(scale, scale, scale);
		pose.translate(0f, -MIDDLE[act - 1], 0f);
		mesh.render(pose, buffers, light, pos.distanceToSqr(cam) < 28 * 28 ? LINE[act - 1] : 0f);
		pose.popPose();
	}

	/** 0 .. 1 .. 0: a quick throw, a short hold, an easy return. */
	private static float strike(float x) {
		float in = Mth.clamp(x / 0.18f, 0f, 1f);
		float out = Mth.clamp((x - 0.5f) / 0.5f, 0f, 1f);
		return in * (2f - in) * (1f - out * out * (3f - 2f * out));
	}

	private static float wave(float t, float speed, float phase) {
		return Mth.sin(t * speed + phase);
	}

	private static void act1(StandMesh m, float t, float fire) {
		m.bone("body").rot(wave(t, 0.10f, 0.6f) * 0.06f, 0f, wave(t, 0.07f, 0f) * 0.05f);
		m.bone("tail").rot(wave(t, 0.10f, -0.5f) * 0.14f + 0.06f - fire * 0.4f, 0f, wave(t, 0.085f, 1f) * 0.18f);
		m.bone("head").rot(0.05f + wave(t, 0.06f, 0f) * 0.05f - fire * 0.16f, wave(t, 0.04f, 2f) * 0.14f, wave(t, 0.05f, 1f) * 0.06f);
		float flick = Math.max(0f, wave(t, 0.031f, 0f) - 0.93f) * 5f * wave(t, 1.4f, 0f); // now and then an ear twitches
		for (int i = 0; i < 2; i++) {
			float s = i == 0 ? 1f : -1f;
			String l = i == 0 ? "L" : "R";
			m.bone("ear" + l).rot(0f, s * (wave(t, 0.10f, i) * 0.08f - fire * 0.35f), s * (-0.05f + wave(t, 0.10f, 0.8f + i * 0.4f) * 0.09f + fire * 0.4f + (i == 0 ? flick : 0f)));
			m.bone("ant" + l).rot(wave(t, 0.13f, i * 1.7f) * 0.16f - fire * 0.35f, 0f, wave(t, 0.11f, i * 2.1f) * 0.11f);
			m.bone("whisk" + l).rot(0f, s * wave(t, 0.16f, i * 1.3f) * 0.14f, wave(t, 0.14f, i * 2.2f) * 0.10f);
			m.bone("arm" + l).rot(wave(t, 0.10f, i * 0.9f) * 0.08f - fire * (i == 1 ? 1.15f : 0.5f), 0f, s * (0.04f + wave(t, 0.09f, i) * 0.04f));
		}
		for (int i = 0; i < 5; i++) {
			m.bone("heart" + i).rot(wave(t, 0.14f, i * 1.3f) * 0.20f - fire * 0.4f, 0f, wave(t, 0.12f, i * 2.0f) * 0.17f);
		}
	}

	private static void act2(StandMesh m, float t, float fire) {
		m.bone("body").rot(wave(t, 0.08f, 0f) * 0.03f, 0f, wave(t, 0.06f, 0f) * 0.04f);
		m.bone("base").rot(wave(t, 0.08f, -0.8f) * 0.07f + fire * 0.22f, 0f, wave(t, 0.06f, -0.9f) * -0.08f);
		m.bone("head").rot(wave(t, 0.07f, 1f) * 0.05f + fire * 0.08f, wave(t, 0.035f, 0f) * 0.22f * (1f - fire), wave(t, 0.05f, 2f) * 0.05f);
		float snap = Math.max(0f, wave(t, 0.05f, 0f) - 0.86f) * 4f * Math.abs(wave(t, 0.7f, 0f)); // an idle click of the pincers
		for (int i = 0; i < 2; i++) {
			float s = i == 0 ? 1f : -1f;
			String l = i == 0 ? "L" : "R";
			m.bone("pod" + l).rot(wave(t, 0.12f, i * 0.8f) * 0.07f, 0f, s * (wave(t, 0.12f, 0.5f + i * 0.5f) * 0.08f + fire * 0.14f));
			m.bone("arm" + l).rot(0f, s * (wave(t, 0.06f, i) * 0.05f - fire * 0.18f), s * (wave(t, 0.08f, i * 1.1f) * 0.06f + fire * 0.10f));
			m.bone("fore" + l).rot(wave(t, 0.09f, i * 1.6f) * 0.10f - fire * 0.48f, 0f, 0f);
			float open = 0.14f + (i == 0 ? snap * 0.5f : snap * 0.35f) + fire * 0.62f;
			m.bone("clawU" + l).rot(-open, 0f, 0f);
			m.bone("clawD" + l).rot(open * 0.85f, 0f, 0f);
		}
		for (int i = 0; i < 4; i++) {
			m.bone("leg" + i).rot(wave(t, 0.15f, i * 1.5f) * 0.12f, 0f, (i % 2 == 0 ? 1f : -1f) * (0.04f + wave(t, 0.13f, i * 2f) * 0.10f));
		}
	}

	private static void act3(StandMesh m, float t, float fire) {
		m.bone("body").rot(wave(t, 0.08f, 0f) * 0.03f + 0.03f, -fire * 0.22f, wave(t, 0.05f, 0f) * 0.025f);
		for (int i = 0; i < 2; i++) {
			float s = i == 0 ? 1f : -1f;
			String l = i == 0 ? "L" : "R";
			boolean lead = i == 1;
			m.bone("ant" + l).rot(wave(t, 0.14f, i) * 0.10f, 0f, s * wave(t, 0.16f, i * 1.4f) * 0.12f);
			m.bone("arm" + l).rot(wave(t, 0.08f, i * 1.2f) * 0.07f - fire * (lead ? 1.25f : 0.30f), 0f, s * (0.05f + wave(t, 0.07f, i) * 0.04f + fire * (lead ? -0.12f : 0.18f)));
			m.bone("fore" + l).rot(-0.10f + wave(t, 0.08f, 0.8f + i) * 0.09f - fire * (lead ? 0.12f : 0.45f), 0f, 0f);
			m.bone("hand" + l).rot(wave(t, 0.10f, i * 2f) * 0.12f - fire * (lead ? 0.10f : 0.2f), wave(t, 0.06f, i) * 0.2f, 0f);
			m.bone("leg" + l).rot(0.10f + wave(t, 0.08f, i * 2.2f) * 0.08f + fire * 0.20f, 0f, s * 0.04f);
			m.bone("shin" + l).rot(0.22f + wave(t, 0.08f, -0.8f + i * 2.2f) * 0.10f + fire * 0.25f, 0f, 0f);
		}
	}

	private static void act4(StandMesh m, float t, float fire) {
		float breath = wave(t, 0.07f, 0f);
		m.bone("body").rot(breath * 0.012f, -fire * 0.30f, 0f);
		m.bone("face").rot(wave(t, 0.05f, 1f) * 0.03f, wave(t, 0.04f, 0f) * 0.04f, 0f);
		for (int i = 0; i < 2; i++) {
			float s = i == 0 ? 1f : -1f;
			String l = i == 0 ? "L" : "R";
			boolean lead = i == 1;
			m.bone("pad" + l).rot(0f, 0f, s * (breath * 0.025f + (lead ? fire * 0.22f : 0f)));
			m.bone("arm" + l).rot(wave(t, 0.06f, i * 0.8f) * 0.04f - fire * (lead ? 1.42f : -0.25f), 0f, s * (0.03f + breath * 0.02f - (lead ? fire * 0.16f : 0f)));
			m.bone("fore" + l).rot(-0.12f + wave(t, 0.06f, 0.7f + i) * 0.04f - fire * (lead ? -0.14f : 0.55f), 0f, 0f);
			m.bone("hand" + l).rot(wave(t, 0.08f, i * 1.5f) * 0.06f, 0f, 0f);
			m.bone("leg" + l).rot(fire * (lead ? 0.06f : -0.10f), 0f, 0f);
			m.bone("shin" + l).rot(fire * 0.10f, 0f, 0f);
		}
		// the strings of plates: a slow wave running round and down the skirt, thrown back when it strikes
		for (int i = 0; i < 20; i++) {
			float a = (i + 0.5f) / 20f * Mth.TWO_PI;
			for (int k = 0; k < 3; k++) {
				float out = wave(t, 0.09f, a * 2f - k * 0.9f) * (0.025f + k * 0.03f) + 0.015f;
				float back = -fire * (0.10f + k * 0.09f);
				// outward swing about the ring's tangent, plus a common push backwards
				m.bone("sk" + i + "_" + k).rot(-Mth.cos(a) * out - back, 0f, Mth.sin(a) * out + wave(t, 0.07f, k * 0.8f) * 0.015f);
			}
		}
	}

	private static Vec3 dir(float yawDeg) {
		float r = yawDeg * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(r), 0, Mth.cos(r));
	}
}
