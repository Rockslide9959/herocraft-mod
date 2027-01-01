package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.client.ironman.endosym.EndoTint;
import com.projecthero.mod.ironman.ability.era1.EndoSymArsenal;
import com.projecthero.mod.ironman.entity.ArsenalEntity;
import com.projecthero.mod.ironman.entity.EraFourWorld;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.12 Mk XVIII, Living Jaws: a great head of living metal on a long neck out of the wearer's chest. It swells up and draws back, shoots out with its mouth
 * open, snaps shut, pulls, tears a piece off and runs back in. Worked out from the age alone ({@link EndoSymArsenal} has the moments), nothing is remembered.
 */
final class LivingJawsRenderer {
	private static final int FULL = LightTexture.FULL_BRIGHT, PLATE = 0xC4D2E0, MID = 0x8492A2, DARK = 0x343A44, TOOTH = 0xF2F5F8, MOUTH = 0x14171D, LINKS = 15;
	private static final float PX = 1 / 16f;
	private static final Vec3 UP = new Vec3(0, 1, 0);

	private LivingJawsRenderer() {
	}

	private static double sm(double t) {
		double k = Mth.clamp(t, 0, 1);
		return k * k * (3 - 2 * k);
	}

	static void render(ArsenalEntity a, PoseStack pose, MultiBufferSource buffers, Vec3 at, float age, float pt, int light) {
		if (!(a.level().getEntity(a.ownerEntityId()) instanceof LivingEntity who)) {
			return;
		}
		Entity prey = a.count() == EraFourWorld.JAWS_AIR ? null : a.level().getEntity(a.targetEntityId());
		int out = EndoSymArsenal.JAWS_OUT, bite = EndoSymArsenal.JAWS_BITE, rip = prey == null ? bite + 4 : EndoSymArsenal.JAWS_RIP;
		float yaw = Mth.rotLerp(pt, who.yBodyRotO, who.yBodyRot), size = who.getScale();
		boolean eyes = Minecraft.getInstance().player == who && Minecraft.getInstance().options.getCameraType().isFirstPerson();
		if (eyes) { // (his own body is not there to look at: it follows where he looks)
			yaw = who.getViewYRot(pt);
		}
		Vec3 front = Vec3.directionFromRotation(0, yaw), chest = who.getPosition(pt).add(0, who.getBbHeight() * (eyes ? .52 : .68), 0).add(front.scale((eyes ? .3 : .16) * size)).subtract(at);
		Vec3 goal = prey == null ? Vec3.ZERO : prey.getPosition(pt).add(0, prey.getBbHeight() * .58, 0).subtract(at), way = goal.subtract(chest);
		if (way.lengthSqr() < 1.0e-4) {
			way = front;
		}
		Vec3 f = way.normalize();
		if (prey != null) { // the teeth go round it, not into its middle
			goal = goal.subtract(f.scale(Math.min(way.length() * .5, prey.getBbWidth() * .5 + .42)));
		}
		// where the head is, how big it has swollen, how wide its mouth is open (degrees)
		double grown = .26 + .26 * sm(age / (out - 1.0)), reach, open;
		Vec3 rest = chest.add(front.scale(.42 + .1 * Math.sin(age * 1.4))).add(0, .1, 0);
		double back = sm((age - out + 3) / 3); // drawn back like a snake before it strikes
		rest = rest.subtract(front.scale(.2 * back)).add(0, .16 * back, 0);
		if (age < out) {
			reach = 0;
			open = 10 + 24 * sm((age - 2) / (out - 2.0));
		} else if (age < bite) {
			double k = (age - out) / (bite - out);
			reach = k * k * (1.6 - .6 * k);
			grown = Mth.lerp(Math.min(1, k * 1.5), .52, 1);
			open = Mth.lerp(sm(k * 1.5), 34, 84);
		} else {
			double home = sm((age - rip) / 9.0);
			reach = 1 - home;
			grown = Mth.lerp(home * home, 1, .2);
			double shut = (age - bite) / 1.3, chew = prey == null ? 0 : Math.max(0, Math.sin((age - bite) * 1.5)) * 13 * (1 - sm((age - rip + 2) / 2));
			open = shut < 1 ? Mth.lerp(shut * shut, 84, 4) : 4 + chew + (prey == null ? 16 * Math.max(0, Math.sin((age - bite - 1.3) * 1.5)) * (1 - home) : 0);
			if (prey != null) { // it tears: the head is flung round as the piece comes off
				double tug = Math.sin((age - bite) * 1.1) * .1 * (1 - home), fling = Math.exp(-Math.pow((age - rip - 1) / 1.6, 2));
				goal = goal.add(f.cross(UP).scale(tug + .35 * fling)).add(0, .45 * fling, 0).subtract(f.scale(.25 * fling));
			}
		}
		Vec3 head = rest.lerp(goal, reach);
		Vec3 look = front.lerp(f, sm(reach * 4)).normalize();
		double twist = age < bite ? 0 : 20 * Math.sin((age - bite) * 1.1) * (1 - sm((age - rip) / 5.0)) + 34 * Math.exp(-Math.pow((age - rip - 1) / 1.6, 2));
		if (eyes) { // (while it swells up it would stand in front of everything)
			grown *= Mth.lerp(Math.min(1, reach * 2), .6, 1);
		}
		grown *= size;

		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(SentryAgeDraw.WHITE));
		int lamp = who instanceof Player p ? EndoTint.mix(EndoTint.lights(p, pt), 0xFFFFFFFF, .35f) & 0xFFFFFF : 0xE8FBFF;
		neck(vc, pose, chest, head.subtract(look.scale(.3 * grown)), front, look, age, grown, size, lamp, light);
		pose.pushPose();
		pose.translate(head.x, head.y, head.z);
		pose.mulPose(Axis.YP.rotationDegrees((float) -Math.toDegrees(Math.atan2(-look.x, look.z))));
		pose.mulPose(Axis.XP.rotationDegrees((float) -Math.toDegrees(Math.asin(Mth.clamp(look.y, -1, 1)))));
		pose.mulPose(Axis.ZP.rotationDegrees((float) twist));
		pose.scale((float) grown, (float) grown, (float) grown);
		head(vc, pose, age, (float) open, prey != null && age >= rip, lamp, light);
		pose.popPose();
	}

	/** Link on link of running metal, thick at the chest and behind the jaws, never still. */
	private static void neck(VertexConsumer vc, PoseStack pose, Vec3 from, Vec3 to, Vec3 front, Vec3 look, float age, double grown, double size, int lamp, int light) {
		double far = from.distanceTo(to), bow = Math.min(1, far * .35);
		Vec3 a = from.add(front.scale(bow)), b = to.subtract(look.scale(bow)), side = look.cross(UP);
		side = side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 was = from;
		for (int i = 1; i <= LINKS; i++) {
			double t = i / (double) LINKS, u = 1 - t, w = Math.sin(t * Math.PI) * Math.min(1, far * .3);
			Vec3 now = from.scale(u * u * u).add(a.scale(3 * u * u * t)).add(b.scale(3 * u * t * t)).add(to.scale(t * t * t))
					.add(side.scale(w * .16 * Math.sin(t * 9 - age * .9))).add(0, w * .2 * Math.sin(t * 7 - age * .7), 0);
			Vec3 d = now.subtract(was);
			double len = d.length();
			if (len > 1.0e-4) {
				float r = (float) ((.13 + .12 * Math.pow(Math.abs(2 * t - 1), 1.6) + .02 * Math.sin(t * 20 - age * 1.3)) * Mth.lerp(t, size, grown)), l = (float) len;
				pose.pushPose();
				pose.translate(was.x, was.y, was.z);
				pose.mulPose(Axis.YP.rotationDegrees((float) -Math.toDegrees(Math.atan2(-d.x, d.z))));
				pose.mulPose(Axis.XP.rotationDegrees((float) -Math.toDegrees(Math.asin(Mth.clamp(d.y / len, -1, 1)))));
				pose.mulPose(Axis.ZP.rotationDegrees(i * 9 + age * 2));
				PoseStack.Pose p = pose.last();
				SentryAgeDraw.box(vc, p, -r, -r, -.03f, r, r, l + .03f, i % 2 == 0 ? PLATE : MID, light);
				SentryAgeDraw.box(vc, p, -r * 1.22f, -r * .5f, l * .2f, r * 1.22f, r * .5f, l * .75f, DARK, light);
				SentryAgeDraw.box(vc, p, -r * .5f, -r * 1.22f, l * .2f, r * .5f, r * 1.22f, l * .75f, i % 2 == 0 ? MID : DARK, light);
				if (i % 3 == 1) { // its light shows between the links
					SentryAgeDraw.box(vc, p, -r * .9f, -r * .9f, l * .9f, r * .9f, r * .9f, l + .05f, lamp, FULL);
				}
				pose.popPose();
			}
			was = now;
		}
	}

	private static void box(VertexConsumer vc, PoseStack pose, double x0, double y0, double z0, double x1, double y1, double z1, int rgb, int light) {
		SentryAgeDraw.box(vc, pose.last(), (float) x0 * PX, (float) y0 * PX, (float) z0 * PX, (float) x1 * PX, (float) y1 * PX, (float) z1 * PX, rgb, light);
	}

	/** Both sides of it. */
	private static void pair(VertexConsumer vc, PoseStack pose, double x0, double y0, double z0, double x1, double y1, double z1, int rgb, int light) {
		box(vc, pose, x0, y0, z0, x1, y1, z1, rgb, light);
		box(vc, pose, -x1, y0, z0, -x0, y1, z1, rgb, light);
	}

	/** A tooth in three steps, {@code long} px, from {@code y} down ({@code s} -1) or up (+1). */
	private static void tooth(VertexConsumer vc, PoseStack pose, double x, double y, double z, double wide, double tall, int s, int light) {
		for (int i = 0; i < 3; i++) {
			double w = wide * (1 - i * .31) / 2, a = y + s * tall * i / 3, b = y + s * tall * (i + 1) / 3;
			box(vc, pose, x - w, Math.min(a, b), z - w, x + w, Math.max(a, b), z + w, i == 0 ? 0xC9D2DB : TOOTH, light);
		}
	}

	/** Pixels, forward +z, the hinge of the jaws at 0. */
	private static void head(VertexConsumer vc, PoseStack pose, float age, float open, boolean fed, int lamp, int light) {
		float pulse = .5f + .5f * Mth.sin(age * .9f);
		box(vc, pose, -4.6, -3.4, -5.5, 4.6, 5, 1, DARK, light); // the back of the head, where the neck goes in
		box(vc, pose, -3.6, -2.4, .4, 3.6, 2.6, 1.6, lamp, FULL); // the light in its throat
		box(vc, pose, -2.2, -1.4, 1.2, 2.2, 1.6, 1.8 + pulse, 0xFFFFFF, FULL);
		pair(vc, pose, 4.4, -2.4, -2.4, 6, 2.4, 2, MID, light); // the joints of the jaw
		pair(vc, pose, 5.9, -1.1, -1.2, 6.5, 1.1, 1, lamp, FULL);

		pose.pushPose(); // ---- the upper jaw
		pose.mulPose(Axis.XP.rotationDegrees(-open * .52f));
		box(vc, pose, -6, 1.2, -4, 6, 7, 7, PLATE, light);
		box(vc, pose, -5.4, 6.6, -3, 5.4, 8, 5, MID, light);
		pair(vc, pose, 5.8, 1.6, -3, 6.7, 5.6, 4, MID, light);
		box(vc, pose, -5.2, .6, 6, 5.2, 5.6, 14, PLATE, light);
		box(vc, pose, -4.5, .6, 13.6, 4.5, 4.4, 17, MID, light);
		box(vc, pose, -3.2, 1.4, 16.8, 3.2, 3.6, 18, DARK, light);
		box(vc, pose, -2, 5.4, 6, 2, 6.6, 13, MID, light); // the ridge of the nose
		pair(vc, pose, 1.3, 3.1, 17.8, 2.3, 3.9, 18.2, MOUTH, light); // nostrils
		box(vc, pose, -4.7, .1, 1, 4.7, 1.3, 16.4, MOUTH, light); // the roof of the mouth
		for (int i = 0; i < 4; i++) {
			box(vc, pose, -3.6, -.15, 3 + i * 3.2, 3.6, .3, 4 + i * 3.2, 0x2B313B, light);
		}
		pair(vc, pose, 2.6, 6, 3.6, 6.6, 7.8, 9, DARK, light); // heavy brows, and under them the eyes
		pair(vc, pose, 5, 4, 5.2, 6.35, 6, 9.2, lamp, FULL);
		pair(vc, pose, 3, 5.2, 8.6, 5.3, 6.1, 9.3, lamp, FULL);
		for (int i = 0; i < 4; i++) { // the crest along its back, moving like something in water
			double h = 11.6 - i * 1.2 + .5 * Math.sin(age * .8 + i);
			box(vc, pose, -.9, 7.6, 2.4 - i * 2.7, .9, h, 4.4 - i * 2.7, i % 2 == 0 ? PLATE : DARK, light);
			pair(vc, pose, 3.6, 7.2, 1.2 - i * 2.4, 4.6, h - 1.6, 2.8 - i * 2.4, i % 2 == 0 ? MID : PLATE, light);
		}
		pair(vc, pose, 4.9, .2, 2, 5.7, 1.4, 14.5, DARK, light); // the gums
		for (int s = -1; s <= 1; s += 2) {
			for (int i = 0; i < 5; i++) {
				tooth(vc, pose, s * 4.9, .5, 3.6 + i * 2.3, 1.7, 2.5 + (i % 2) * .9, -1, light);
			}
			tooth(vc, pose, s * 3.9, .8, 15.6, 2.1, 5.2, -1, light); // the fangs
			tooth(vc, pose, s * 1.4, .8, 16.3, 1.5, 2.6, -1, light);
		}
		pose.popPose();

		pose.pushPose(); // ---- the lower jaw
		pose.mulPose(Axis.XP.rotationDegrees(open * .48f));
		box(vc, pose, -5, -4.6, -2, 5, -1.9, 12.6, PLATE, light);
		box(vc, pose, -4.2, -5.6, 1, 4.2, -4.2, 10, MID, light);
		box(vc, pose, -3.8, -4.2, 12.4, 3.8, -1.7, 15.2, MID, light);
		box(vc, pose, -1.6, -6.2, 11, 1.6, -3, 15.8, DARK, light); // the chin
		box(vc, pose, -4, -2.2, 1, 4, -1.5, 14.4, MOUTH, light);
		box(vc, pose, -1.9, -1.7, 1.5, 1.9, -1 + .3 * pulse, 10.5, 0x59636F, light); // the tongue
		pair(vc, pose, 4.1, -2.4, 1.5, 5.3, -1.2, 13, DARK, light);
		for (int s = -1; s <= 1; s += 2) {
			for (int i = 0; i < 5; i++) {
				tooth(vc, pose, s * 4.3, -1.6, 2.6 + i * 2.3, 1.5, 2.2 + ((i + 1) % 2) * .8, 1, light);
			}
			tooth(vc, pose, s * 2.6, -1.8, 14.4, 1.8, 3.9, 1, light);
		}
		tooth(vc, pose, 0, -1.8, 14.8, 1.3, 2.2, 1, light);
		if (fed) { // what it tore off
			box(vc, pose, -3.4, -1.4, 9.4, 3, 2.4, 15.4, DARK, light);
			box(vc, pose, -2.2, -.6, 12.4, 4.2, 1.6, 17.4, MID, light);
			box(vc, pose, -3.9, .2, 13, -1, 3, 16.6, 0x59636F, light);
		}
		pose.popPose();

		float gap = open / 84f; // threads of metal between the jaws
		for (int s = -1; s <= 1; s += 2) {
			double h = 2.6 + 7 * gap;
			box(vc, pose, s * 5 - .5, -h, 3.4, s * 5 + .5, h * .8, 4.4, MID, light);
			box(vc, pose, s * 4.6 - .3, -h * 1.3, 6.4, s * 4.6 + .3, h, 7, PLATE, light);
		}
	}
}
