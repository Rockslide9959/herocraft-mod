package com.projecthero.mod.client.stand;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.stand.StandConfig;
import com.projecthero.mod.stand.StandType;
import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.data.StandState;
import com.projecthero.mod.stand.data.TuskLook;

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
 *   <li><b>Act 2</b> the little machine beside his head: it looks about, tilts its head, blinks, hops and clicks its pincers; they snap open when it fires.</li>
 *   <li><b>Act 3</b> the crested walker treading the air beside him: it turns to look and works its claws; they rake forward when it fires.</li>
 *   <li><b>Act 4</b> is {@link Act4Render}.</li>
 * </ul>
 * Mandom is not drawn here ({@link MandomLayer}). Not entities: each frame placed from the user's interpolated position and the
 * synced state, like {@code StandRender}.
 */
public final class SmallStandRender {
	/** Blocks per model px. The user's sizes: 6, 9 and 12 pixels (0.375, 0.5625, 0.75 blocks). */
	private static final float[] SCALE = { 0.375f / 45.44f, 0.5625f / 44.09f, 0.75f / 55.83f };
	/** The figure's middle (model px): what is placed and what it spins about. */
	private static final float[] MIDDLE = { 16f, 16f, 27f };
	private static final float[] LINE = { 0.17f, 0.17f, 0.2f };
	private static final float FIRE_TICKS = 14f;

	private SmallStandRender() {
	}

	static void render(PoseStack pose, MultiBufferSource buffers, Player p, StandState s, StandType type, float partial, Vec3 cam) {
		if (type != StandType.TUSK) {
			return; // Mandom: MandomLayer
		}
		Minecraft mc = Minecraft.getInstance();
		TuskLook look = Tusk.look(p);
		if (look.sunkAt() != 0L) {
			return; // under the ground with him (Wormhole Uppercut)
		}
		if (Tusk.fists(p)) {
			s = StandSwing.overlay(p, s, p.level().getGameTime());
		}
		float age = p.level().getGameTime() - s.animStart + partial;
		float appear = 1f, grow = TuskWormhole.whole(p, partial), scene = Tusk.awakenAge(p, partial); // (grow: Wormhole Travel, in and out with him)
		if (scene >= 0f) {
			appear = 1f; // the awakening (TuskAwakening) says where it is
		} else if (s.animId == StandState.ANIM_SUMMON && age >= 0f && age < StandConfig.SUMMON_ANIM_TICKS) {
			appear = Mth.clamp(age / StandConfig.SUMMON_ANIM_TICKS, 0.05f, 1f);
		} else if (!s.summoned) {
			if (s.animId != StandState.ANIM_DISMISS || age < 0f || age >= StandConfig.SUMMON_ANIM_TICKS) {
				return;
			}
			appear = 1f - Mth.clamp(age / StandConfig.SUMMON_ANIM_TICKS, 0f, 0.95f);
		}
		int act = Mth.clamp(s.tuskAct, 1, 4);
		float evolve = Tusk.evolveAge(p, partial);
		if (evolve >= 0f && look.evolveFrom() > 0) {
			// the old Act spins down to nothing, the new one bursts out bigger and settles
			float half = Tusk.evolveTicks(look.act()) * 0.5f;
			if (evolve < half) {
				act = Mth.clamp(look.evolveFrom(), 1, 4);
				float x = Mth.clamp((evolve - half + 22f) / 22f, 0f, 1f);
				grow = 1f - x * x * 0.97f;
			} else {
				float x = Mth.clamp((evolve - half) / 16f, 0f, 1f), o = x - 1f;
				grow = Math.max(0.03f, 1f + 2.7f * o * o * o + 1.7f * o * o);
			}
		}
		if (act == 4) {
			Act4Render.render(pose, buffers, p, s, partial, age, grow, cam);
			return;
		}
		appear *= grow;
		if (appear < 0.03f) {
			return;
		}
		StandMesh mesh = StandMesh.get("tusk_act" + act);
		if (mesh == null) {
			return;
		}
		boolean firstPerson = (scene < 0f || TuskAwakening.pov(scene)) && p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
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
				ahead = firstPerson ? 1.1 : low ? 0.15 : -0.05;
				side = firstPerson ? 0.75 : low ? 0.48 : 0.58;
				up = (firstPerson ? p.getEyeHeight() + 0.1 : low ? 0.82 : 1.6 + saddle) + bob * 0.05;
			}
			case 2 -> {
				ahead = firstPerson ? 1.4 : low ? 0.0 : -0.15;
				side = firstPerson ? 0.95 : 0.66;
				up = (firstPerson ? p.getEyeHeight() + 0.28 : low ? 0.85 : 1.55 + saddle) + bob * 0.04;
			}
			default -> {
				ahead = firstPerson ? 1.8 : -0.2;
				side = firstPerson ? 1.2 : 0.8;
				up = (firstPerson ? p.getEyeHeight() + 0.28 : low ? 0.75 : 1.3 + saddle * 1.5) + bob * 0.05;
			}
		}
		ahead += fire * 0.22;
		Vec3 pos = at.add(fwd.scale(ahead)).add(right.scale(side)).add(0, up, 0);
		float yaw = headYaw + (act <= 2 ? Mth.sin(t * 0.045f) * 16f * (1f - fire) : 0f);
		if (firstPerson) {
			yaw -= 85f * (1f - fire); // idle it looks across the view, its face in profile; it turns ahead to fire
		}

		if (scene >= 0f) {
			TuskAwakening.render(pose, buffers, p, scene, partial, pos, yaw, cam);
			return;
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
			default -> act3(mesh, t, fire);
		}
		int light = light(p, pos);
		float scale = SCALE[act - 1] * appear;
		pose.pushPose();
		pose.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
		pose.mulPose(Axis.YP.rotationDegrees(-yaw - (1f - appear) * 360f)); // it spins out of nothing, like everything Tusk does
		pose.mulPose(Axis.XP.rotation(fire * 0.10f));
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

	static void act1(StandMesh m, float t, float fire) {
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

	/** 0 .. 1 .. 0 for {@code len} ticks out of every {@code every}, from {@code at}: the small things it does now and then. */
	private static float now(float t, float every, float at, float len) {
		float x = (t % every - at) / len;
		return x <= 0f || x >= 1f ? 0f : 0.5f - 0.5f * Mth.cos(x * Mth.TWO_PI);
	}

	/** A held glance, 0 .. 1 .. 0 with a stop in the middle. */
	private static float glance(float t, float every, float at, float len) {
		return Mth.clamp(now(t, every, at, len) * 2.2f, 0f, 1f);
	}

	private static void act2(StandMesh m, float t, float fire) {
		float calm = 1f - fire;
		float look = (glance(t, 290f, 60f, 58f) - glance(t, 290f, 170f, 46f)) * calm; // looks left, later right, its eyes on arms a little behind
		float late = (glance(t - 5f, 290f, 60f, 58f) - glance(t - 5f, 290f, 170f, 46f)) * calm;
		float tilt = glance(t, 370f, 250f, 64f) * calm; // a puzzled tilt of the head
		float hop = now(t, 230f, 110f, 16f) * calm;
		m.bone("body").move(0f, hop * 1.4f, 0f).rot(wave(t, 0.10f, 0f) * 0.06f + fire * 0.10f, look * 0.16f, wave(t, 0.07f, 0f) * 0.07f);
		m.bone("base").rot(wave(t, 0.10f, -0.9f) * 0.12f + fire * 0.22f - hop * 0.12f, -look * 0.24f, wave(t, 0.07f, -0.9f) * -0.13f);
		m.bone("head").rot(wave(t, 0.10f, 1f) * 0.07f + fire * 0.08f, look * 0.38f + wave(t, 0.035f, 0f) * 0.10f * calm, wave(t, 0.05f, 2f) * 0.06f + tilt * 0.30f);
		float blink = Math.max(now(t, 97f, 40f, 7f), now(t, 290f, 112f, 7f));
		float snap = now(t, 160f, 20f, 8f) + now(t, 160f, 29f, 8f); // an idle double click of the pincers
		for (int i = 0; i < 2; i++) {
			float s = i == 0 ? 1f : -1f;
			String l = i == 0 ? "L" : "R";
			m.bone("lid" + l).rot(1.45f * blink, 0f, 0f);
			m.bone("pod" + l).rot(wave(t, 0.12f, i * 0.8f) * 0.10f, (look - late) * 0.5f, s * (wave(t, 0.10f, 0.5f + i * 0.5f) * 0.10f - hop * 0.16f + fire * 0.14f));
			m.bone("arm" + l).rot(wave(t, 0.10f, 0.4f + i) * 0.08f, s * (wave(t, 0.06f, i) * 0.07f - fire * 0.18f), s * (wave(t, 0.08f, i * 1.1f) * 0.09f + hop * 0.18f + fire * 0.10f));
			m.bone("fore" + l).rot(wave(t, 0.09f, i * 1.6f) * 0.16f - fire * 0.48f, 0f, 0f);
			float open = 0.14f + snap * (i == 0 ? 0.42f : 0.28f) + fire * 0.62f;
			m.bone("clawU" + l).rot(-open, 0f, 0f);
			m.bone("clawD" + l).rot(open * 0.85f, 0f, 0f);
		}
		for (int i = 0; i < 4; i++) {
			// it hangs in the air: the legs paddle, one pair after the other, and gather for a hop
			m.bone("leg" + i).rot(wave(t, 0.17f, (i == 0 || i == 3 ? 0f : Mth.PI)) * 0.22f, 0f, (i % 2 == 0 ? 1f : -1f) * (0.06f + wave(t, 0.13f, i * 2f) * 0.10f + hop * 0.22f));
		}
	}

	private static void act3(StandMesh m, float t, float fire) {
		float calm = 1f - fire, breath = wave(t, 0.09f, 0f);
		float look = (glance(t, 330f, 50f, 70f) - glance(t, 330f, 200f, 60f)) * calm; // turns to one side, then the other
		float flex = glance(t, 260f, 120f, 44f) * calm; // brings a hand up and works its claws
		m.bone("body").rot(breath * 0.04f + 0.05f + flex * 0.07f, look * 0.42f - fire * 0.22f, wave(t, 0.055f, 0f) * 0.06f);
		for (int i = 0; i < 2; i++) {
			float s = i == 0 ? 1f : -1f;
			String l = i == 0 ? "L" : "R";
			boolean lead = i == 1;
			float up = lead ? flex : 0f, work = up * wave(t, 0.55f, 0f);
			m.bone("ant" + l).rot(wave(t, 0.14f, i) * 0.14f, -look * 0.25f, s * wave(t, 0.16f, i * 1.4f) * 0.16f);
			m.bone("arm" + l).rot(wave(t, 0.08f, i * 1.2f) * 0.13f - look * s * 0.16f - up * 0.35f - fire * (lead ? 1.25f : 0.30f), 0f, s * (0.07f + breath * 0.05f + fire * (lead ? -0.12f : 0.18f)));
			m.bone("fore" + l).rot(-0.14f + wave(t, 0.08f, 0.8f + i) * 0.12f - up * 0.75f - fire * (lead ? 0.12f : 0.45f), 0f, 0f);
			m.bone("hand" + l).rot(wave(t, 0.10f, i * 2f) * 0.14f + up * 0.35f - fire * (lead ? 0.10f : 0.2f), wave(t, 0.06f, i) * 0.2f, 0f);
			float grip = 0.10f + wave(t, 0.10f, i * 1.7f) * 0.10f + work * 0.35f - fire * 0.45f;
			m.bone("dig" + l).rot(grip, 0f, 0f);
			m.bone("thumb" + l).rot(-grip, 0f, 0f);
			float tread = wave(t, 0.085f, i * Mth.PI); // it hangs in the air and treads it slowly
			m.bone("leg" + l).rot(0.08f + tread * 0.20f + fire * 0.20f, 0f, s * 0.04f);
			m.bone("shin" + l).rot(0.26f + wave(t, 0.085f, -0.9f + i * Mth.PI) * 0.20f + fire * 0.25f, 0f, 0f);
		}
	}

	/** Always a little lit: a Stand shows in the dark. */
	static int light(Player p, Vec3 at) {
		int packed = LevelRenderer.getLightColor(p.level(), BlockPos.containing(at));
		return LightTexture.pack(Math.max(LightTexture.block(packed), 8), LightTexture.sky(packed));
	}

	private static Vec3 dir(float yawDeg) {
		float r = yawDeg * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(r), 0, Mth.cos(r));
	}
}
