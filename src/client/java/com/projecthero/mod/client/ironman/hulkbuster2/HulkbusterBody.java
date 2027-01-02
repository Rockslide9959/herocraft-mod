package com.projecthero.mod.client.ironman.hulkbuster2;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.client.ironman.IronManFlightPose;
import com.projecthero.mod.client.ironman.IronManFoldingHelmetClient;
import com.projecthero.mod.client.ironman.IronManSentryClient;
import com.projecthero.mod.client.ironman.SentryFrontPlates;
import com.projecthero.mod.client.omnitrix.alien.UpgradeSuitClient;
import com.projecthero.mod.client.omnitrix.alien.UpgradeSuitSkin;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.client.render.workbench.WorkbenchBuildFx;
import com.projecthero.mod.client.symbiote.SymbioteFxTypes;
import com.projecthero.mod.ironman.IronManFoldingHelmet;
import com.projecthero.mod.ironman.entity.SentryPlates;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterMesh;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterPlates;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.12 Hulkbuster V2, the new body: {@link HulkbusterMesh} on the joints of whoever wears it -- a player, a standing suit, a rack, the figure in a
 * menu. It takes the place of the ordinary armour model ({@code SuperheroArmorRenderer#renderToBuffer}), one armour slot at a time.
 *
 * <p>The suit's joints are not a player's: its shoulders are wider, its hips higher, and it has knees, elbows and ankles of its own. Every pose made for
 * a player's model moves it all the same: a joint turns as the limb does, about the suit's own joint.
 */
public final class HulkbusterBody {
	private static final float PX = 1f / 16f;
	/** The preview's units (sixteenths of a block) to the mesh's. */
	private static final float K = 8f / 15f;
	/** How much of its arm's turn a shoulder plate takes, and how much of the torso's the hips do. */
	private static final float SHOULDER_SHARE = 0.35f, HIP_SHARE = 0.4f;
	/** The pilot's head sits this much higher (pixels of the suit) than a player's, clear of the collar. */
	private static final float HEAD_UP = 1.8f;

	private static boolean[][] slots;
	private static boolean[][] parts;
	private static boolean[] helmet, core;

	private HulkbusterBody() {
	}

	private static void prepare() {
		if (slots != null) {
			return;
		}
		HulkbusterMesh m = HulkbusterMesh.get();
		parts = new boolean[HulkbusterPlates.COUNT][];
		for (int i = 0; i < parts.length; i++) {
			int part = i;
			parts[i] = m.which(p -> HulkbusterMesh.plate(p) && p.part() == part);
		}
		helmet = parts[HulkbusterPlates.HEAD];
		core = m.which(p -> p.name().startsWith("core_"));
		String legs = "(thigh|knee|belt|hipcap).*", feet = "(shin|foot|sole|toe|heel).*";
		slots = new boolean[][] { helmet, m.which(p -> HulkbusterMesh.plate(p) && p.part() != HulkbusterPlates.HEAD && !p.name().matches(legs) && !p.name().matches(feet)),
				m.which(p -> p.name().matches(legs)), m.which(p -> p.name().matches(feet)) };
	}

	static boolean[] part(int part) {
		prepare();
		return parts[part];
	}

	static boolean[] helmet() {
		prepare();
		return helmet;
	}

	private static boolean[] slot(EquipmentSlot slot) {
		prepare();
		return slots[switch (slot) {
			case HEAD -> 0;
			case LEGS -> 2;
			case FEET -> 3;
			default -> 1;
		}];
	}

	// ------------------------------------------------------------------ joints

	/** From a player model's space (pixels, y down from the neck) to the suit's (y up from the soles) and back: the same turn both ways. */
	private static Matrix4f flip(Matrix4f m) {
		return m.translate(0f, 24f, 0f).scale(1f, -1f, 1f);
	}

	/** The suit's own space on a model drawn with {@code pose}. */
	static Matrix4f base(PoseStack pose) {
		return flip(new Matrix4f(pose.last().pose()).scale(PX));
	}

	private static Vector3f down(HulkbusterMesh m, int bone) {
		float[] v = m.bones.get(bone).pivot();
		return new Vector3f(v[0], 24f - v[1], v[2]);
	}

	private static Quaternionf turn(ModelPart p) {
		return new Quaternionf().rotationZYX(p.zRot, p.yRot, p.xRot);
	}

	/** Everything turns by {@code q} about {@code pivot} (where it is at rest), which is now at {@code at}; model space. */
	private static Matrix4f about(Vector3f at, Quaternionf q, Vector3f pivot) {
		return new Matrix4f().translation(at).rotate(q).translate(-pivot.x, -pivot.y, -pivot.z);
	}

	/** How far the game lowers somebody who sneaks (pixels of the model). */
	private static final float SNEAK_SINK = 2.2f;

	/**
	 * Where every joint of the suit is when {@code m} is posed as it is now, in the suit's space. {@code walk} = how much its feet are planted:
	 * the knees give and the whole suit comes down on the lower foot.
	 */
	static Matrix4f[] joints(HumanoidModel<?> m, boolean stand, float walk, boolean flying) {
		HulkbusterMesh s = HulkbusterMesh.get();
		Matrix4f[] out = new Matrix4f[s.bones.size()];
		Vector3f body = new Vector3f(m.body.x, m.body.y, m.body.z);
		Quaternionf qb = turn(m.body);
		out[s.root] = new Matrix4f();
		out[s.torso] = new Matrix4f().translation(body).rotate(qb);
		Vector3f hip = down(s, s.hips);
		Quaternionf qh = new Quaternionf().rotationY(m.body.yRot).slerp(qb, HIP_SHARE);
		out[s.hips] = about(qb.transform(new Vector3f(hip)).add(body), qh, hip);
		// (a stand's head joint is a pixel lower than a player's; a sentry's is put right before it gets here)
		Vector3f head = down(s, s.head), neck = qb.transform(new Vector3f(head)).add(m.head.x, stand ? 0f : m.head.y, m.head.z);
		out[s.head] = about(neck, turn(m.head), head);
		float[] low = new float[2];
		for (int i = 0; i < 2; i++) {
			boolean right = i == 0;
			ModelPart arm = right ? m.rightArm : m.leftArm, leg = right ? m.rightLeg : m.leftLeg;
			int bArm = right ? s.armR : s.armL, bFore = right ? s.foreR : s.foreL, bThigh = right ? s.thighR : s.thighL, bShin = right ? s.shinR : s.shinL,
					bFoot = right ? s.footR : s.footL;
			Vector3f shoulder = down(s, bArm), atShoulder = qb.transform(new Vector3f(shoulder).sub(right ? -5f : 5f, 2f, 0f)).add(arm.x, arm.y, arm.z);
			Quaternionf qa = turn(arm);
			out[bArm] = about(atShoulder, qa, shoulder);
			out[right ? s.paulR : s.paulL] = about(atShoulder, new Quaternionf(qb).slerp(qa, SHOULDER_SHARE), shoulder);
			Quaternionf bend = JointedLimbs.joint(right ? JointedLimbs.RIGHT_ARM : JointedLimbs.LEFT_ARM);
			if (bend == null) { // never quite straight, until it reaches out for something
				bend = new Quaternionf().rotationX(-0.22f * (1f - Mth.clamp((-arm.xRot - 0.5f) / 0.6f, 0f, 1f)));
			}
			Vector3f elbow = down(s, bFore);
			out[bFore] = new Matrix4f(out[bArm]).translate(elbow).rotate(bend).translate(-elbow.x, -elbow.y, -elbow.z);
			out[right ? s.fistR : s.fistL] = out[bFore];

			Vector3f pivot = down(s, bThigh), atHip = qh.transform(new Vector3f(pivot).sub(right ? -1.9f : 1.9f, 12f, 0f)).add(leg.x, stand ? 12f : leg.y, leg.z);
			Vector3f kneeAt = down(s, bShin), ankle = down(s, bFoot);
			// the game sinks whoever sneaks by two pixels: a player's feet go into the ground, this suit bends its knees
			float squat = stand || flying || !m.crouching ? 0f : (float) Math.acos(1f - SNEAK_SINK / (ankle.y - pivot.y));
			out[bThigh] = about(atHip, turn(leg).rotateX(-squat), pivot);
			Quaternionf knee = JointedLimbs.joint(right ? JointedLimbs.RIGHT_LEG : JointedLimbs.LEFT_LEG);
			float pitch = leg.xRot, k;
			if (knee == null) { // the leg that reaches ahead hangs from its knee, the one behind pushes off
				k = (0.06f + 0.75f * Math.max(0f, -pitch) + 0.3f * Math.max(0f, pitch)) * Math.max(walk, flying ? 0.25f : 0f);
				k += 2f * squat;
				knee = new Quaternionf().rotationX(k);
			} else {
				knee = new Quaternionf(knee).rotateX(2f * squat);
				k = 2f * (float) Math.atan2(knee.x, knee.w);
			}
			out[bShin] = new Matrix4f(out[bThigh]).translate(kneeAt).rotate(knee).translate(-kneeAt.x, -kneeAt.y, -kneeAt.z);
			float sole = flying ? 0.4f : squat > 0f ? -(pitch - squat + k) : Mth.clamp(-(pitch + k), -0.6f, 0.6f) * walk; // flat on the ground; pointed in the air
			out[bFoot] = new Matrix4f(out[bShin]).translate(ankle).rotateX(sole).translate(-ankle.x, -ankle.y, -ankle.z);
			low[i] = ankle.y - out[bFoot].transformPosition(new Vector3f(ankle)).y;
		}
		float sink = m.crouching && !stand ? 0f : Math.max(0f, Math.min(low[0], low[1])) * walk;
		for (int i = 0; i < out.length; i++) {
			if (out[i] != null) {
				// model space on both sides -> the suit's on both sides
				Matrix4f o = flip(new Matrix4f()).translate(0f, sink, 0f).mul(out[i]);
				out[i] = flip(o);
			}
		}
		return out;
	}

	/** The joints of {@code wearer} (drawn with {@code m} right now). */
	static Matrix4f[] joints(HumanoidModel<?> m, @Nullable Entity wearer, float partial) {
		if (wearer instanceof Player p) {
			boolean flying = IronManFlightPose.kindOf(p) != IronManFlightPose.Kind.NONE;
			return joints(m, false, flying ? 0f : HulkbusterSteps.weight(p, partial), flying);
		}
		return joints(m, true, 0f, false);
	}

	// ------------------------------------------------------------------ plates on hinges

	/** A turn about an edge of the standing suit, in the preview's own numbers (sixteenths of a block, its right at +x; {@code scratchpad/v01812/hb2/tune.js}). */
	private static Matrix4f hinge(float x, float y, float z, char axis, float degrees, float dy, float dz) {
		float a = degrees * Mth.DEG_TO_RAD;
		Matrix4f m = new Matrix4f().translation(-x * K, (y + dy) * K, (z + dz) * K);
		switch (axis) {
			case 'x' -> m.rotateX(a);
			case 'y' -> m.rotateY(-a); // (x is mirrored here)
			default -> m.rotateZ(-a);
		}
		return m.translate(x * K, -y * K, -z * K);
	}

	private static Matrix4f hinge(float x, float y, float z, char axis, float degrees) {
		return hinge(x, y, z, axis, degrees, 0f, 0f);
	}

	private static void move(Matrix4f[] at, HulkbusterMesh m, String piece, Matrix4f how) {
		int i = m.piece(piece);
		if (at[i] != null) {
			at[i].mul(how);
		}
	}

	private static float beat(float f, float from, float to) {
		return HulkbusterPose.smooth((f - from) / (to - from));
	}

	/** Tap H: the faceplate goes up, then the whole helmet tips back behind the collar and shuts again there. */
	private static void fold(Matrix4f[] at, Matrix4f[] joints, HulkbusterMesh m, float f) {
		float lift = beat(f, 0.05f, 0.38f) * (1f - beat(f, 0.72f, 1f)), back = beat(f, 0.33f, 0.92f);
		Matrix4f neck = new Matrix4f(joints[m.head]).lerp(joints[m.torso], back); // packed, it stays with the shoulders when he looks about
		Matrix4f all = new Matrix4f(neck).translate(0f, -2.2f * K * back, 3.4f * K * back).mul(hinge(0f, 49.6f, 4.8f, 'x', 112f * back));
		for (int i = 0; i < at.length; i++) {
			if (at[i] != null && helmet[i]) {
				at[i].set(all);
			}
		}
		move(at, m, "face", hinge(0f, 54.4f, -5f, 'x', 88f * lift));
	}

	/** A standing suit opens round somebody: at the front, or ({@code back}) at the back. */
	private static void open(Matrix4f[] at, HulkbusterMesh m, boolean back) {
		float chest = SentryFrontPlates.openness(SentryPlates.CHEST), belly = SentryFrontPlates.openness(SentryPlates.BELLY), thigh = SentryFrontPlates.openness(SentryPlates.THIGH),
				shin = SentryFrontPlates.openness(SentryPlates.SHIN), fore = SentryFrontPlates.openness(SentryPlates.FOREARM);
		if (back) {
			Matrix4f hatch = hinge(0f, 49.5f, 5.5f, 'x', -100f * chest), waist = hinge(0f, 27.5f, 7f, 'x', 112f * belly);
			for (String n : new String[] { "back", "pack", "jet_r", "jet_l", "lid_r", "lid_l", "tower_r", "tower_l" }) {
				move(at, m, n, hatch);
			}
			move(at, m, "waist", waist);
			move(at, m, "beltB", waist);
		} else {
			move(at, m, "face", hinge(0f, 54.4f, -5f, 'x', 88f * SentryFrontPlates.openness(SentryPlates.FACE)));
			move(at, m, "collar", hinge(0f, 49f, -5f, 'x', 70f * SentryFrontPlates.openness(SentryPlates.CHEST_INNER)));
			move(at, m, "reactor", hinge(9.9f, 0f, -4.9f, 'y', -112f * chest));
			Matrix4f door = hinge(0f, 27.5f, -7f, 'x', -112f * belly);
			for (String n : new String[] { "belly1", "belly2", "belly3", "beltF" }) {
				move(at, m, n, door);
			}
		}
		for (int i = 0; i < 2; i++) {
			String q = i == 0 ? "_r" : "_l";
			float s = i == 0 ? 1f : -1f;
			if (back) {
				move(at, m, "thighB" + q, hinge(s * 10.6f, 0f, 3f, 'y', s * 100f * thigh));
				move(at, m, "shinB" + q, hinge(s * 11f, 0f, 3f, 'y', s * 100f * shin));
				continue;
			}
			move(at, m, "chest" + q, hinge(s * 9.9f, 0f, -4.9f, 'y', -s * 112f * chest));
			move(at, m, "thighF" + q, hinge(s * 10.6f, 0f, -3f, 'y', -s * 100f * thigh));
			Matrix4f leg = hinge(s * 11f, 0f, -2f, 'y', -s * 100f * shin);
			move(at, m, "shinF" + q, leg);
			move(at, m, "knee" + q, leg);
			move(at, m, "foreI" + q, hinge(s * 13.9f, 26.7f, 0f, 'z', s * 24f * fore));
			move(at, m, "foreF" + q, hinge(0f, 26.7f, -4.9f, 'x', -44f * fore));
			move(at, m, "foreO" + q, hinge(s * 22.5f, 26.7f, 0f, 'z', -s * 50f * fore));
		}
	}

	// ------------------------------------------------------------------ drawing

	/** Every piece on its joint. */
	static Matrix4f[] on(Matrix4f[] joints) {
		HulkbusterMesh m = HulkbusterMesh.get();
		Matrix4f[] at = new Matrix4f[m.pieces.size()];
		for (int i = 0; i < at.length; i++) {
			if (!HulkbusterMesh.tool(m.pieces.get(i))) {
				at[i] = new Matrix4f(joints[m.pieces.get(i).bone()]);
			}
		}
		return at;
	}

	/** The pieces that are {@code show}n and there. {@code lamp} null = the plates; else only what shines, each piece as brightly as it says. */
	static void pass(Matrix4f base, Matrix4f[] at, boolean[] show, VertexConsumer vc, int light, int overlay, int argb, float @Nullable [] lamp) {
		HulkbusterMesh m = HulkbusterMesh.get();
		int was = -1;
		Matrix4f here = new Matrix4f();
		Matrix3f turn = new Matrix3f();
		Vector3f v = new Vector3f(), n = new Vector3f();
		int a = argb >>> 24, r = argb >> 16 & 0xFF, g = argb >> 8 & 0xFF, b = argb & 0xFF;
		for (HulkbusterMesh.Quad q : m.quads) {
			int i = q.piece();
			if (at[i] == null || !show[i] || lamp != null && (!q.lamp() || lamp[i] <= 0.01f)) {
				continue;
			}
			if (i != was) {
				was = i;
				base.mul(at[i], here);
				turn.set(here).invert().transpose();
			}
			float k = lamp == null ? 1f : Math.min(1f, lamp[i]);
			turn.transform(q.normal()[0], q.normal()[1], q.normal()[2], n).normalize();
			float[] p = q.pos(), uv = q.uv();
			for (int j = 0; j < 4; j++) {
				here.transformPosition(p[j * 3], p[j * 3 + 1], p[j * 3 + 2], v);
				vc.addVertex(v.x, v.y, v.z).setColor((int) (r * k), (int) (g * k), (int) (b * k), a).setUv(uv[j * 2], uv[j * 2 + 1]).setOverlay(overlay).setLight(light)
						.setNormal(n.x, n.y, n.z);
			}
		}
	}

	/** Plates and lights of {@code show}, each of the six parts as worn as {@code levels} says ({@link HulkbusterPlateSkin}); {@code lamps} null = all dark. */
	static void draw(Matrix4f base, Matrix4f[] at, boolean[] show, int[] levels, float @Nullable [] lamps, MultiBufferSource buffers, int light, int overlay) {
		HulkbusterMesh m = HulkbusterMesh.get();
		for (int level = 0; level < HulkbusterPlateSkin.LEVELS; level++) {
			boolean[] these = new boolean[show.length];
			boolean any = false;
			for (int i = 0; i < these.length; i++) {
				these[i] = show[i] && at[i] != null && levels[m.pieces.get(i).part()] == level;
				any |= these[i];
			}
			if (!any) {
				continue;
			}
			pass(base, at, these, buffers.getBuffer(RenderType.armorCutoutNoCull(HulkbusterPlateSkin.plates(level))), light, overlay, 0xFFFFFFFF, null);
			if (lamps != null) {
				pass(base, at, these, buffers.getBuffer(SymbioteFxTypes.glowBothSides(HulkbusterPlateSkin.lights(level))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
						0xFFFFFFFF, lamps);
			}
		}
	}

	static float[] lamps(float k) {
		float[] out = new float[HulkbusterMesh.get().pieces.size()];
		java.util.Arrays.fill(out, k);
		return out;
	}

	/** One armour slot of the suit on {@code wearer}, whose model {@code m} is posed; {@code pose} is the model's. */
	public static void armour(PoseStack pose, MultiBufferSource buffers, HumanoidModel<?> m, @Nullable Entity wearer, @Nullable ItemStack stack, EquipmentSlot slot,
			float partial, int light, int overlay) {
		HulkbusterMesh s = HulkbusterMesh.get();
		boolean[] show = slot(slot);
		if (WorkbenchBuildFx.active() && !(wearer instanceof Player)) {
			workbench(base(pose), slot, buffers, light, overlay);
			return;
		}
		Matrix4f[] joints = joints(m, wearer, partial), at = on(joints);
		Matrix4f base = base(pose);
		Player p = wearer instanceof Player q ? q : null;
		float eyes = 1f;
		if (p != null) {
			if (slot == EquipmentSlot.HEAD) {
				float f = IronManFoldingHelmetClient.fold(p, partial);
				eyes = IronManFoldingHelmet.eyes(f);
				if (f > IronManFoldingHelmet.STILL) {
					fold(at, joints, s, f);
				}
			}
			int off = HulkbusterSwapView.mending(p);
			if (off >= 0) { // the clip draws what is being changed; behind it the suit is shut and dark
				show = HulkbusterSwapView.left(p, show);
				if (slot == EquipmentSlot.CHEST) {
					for (int i = 0; i < show.length; i++) {
						show[i] |= core[i] && (s.pieces.get(i).part() != HulkbusterPlates.HEAD || off == HulkbusterPlates.HEAD);
					}
				}
			}
		} else if (SentryFrontPlates.active()) {
			if (slot == EquipmentSlot.HEAD && SentryFrontPlates.headHidden()) {
				return;
			}
			open(at, s, SentryFrontPlates.fromBehind());
		}
		float whole = IronManBattleDamage.integrity(wearer, stack, HulkbusterPlates.SUIT);
		int[] levels = HulkbusterPlateSkin.levels(wearer, stack, whole);
		if (IronManSentryClient.ghost) { // a cloaked one: only a shimmer of its shape
			pass(base, at, show, buffers.getBuffer(RenderType.entityTranslucent(HulkbusterPlateSkin.plates(0))), light, overlay, 0x5FBEAAFF, null);
			return;
		}
		boolean seen = wearer == null || p == null || !p.isInvisible() || Minecraft.getInstance().player != null && !p.isInvisibleTo(Minecraft.getInstance().player);
		boolean dark = p == null && (IronManSentryClient.dead || IronManSentryClient.dark || IronManSentryClient.eyesOut && slot == EquipmentSlot.HEAD)
				|| wearer != null && HulkbusterPlateSkin.out(wearer, whole);
		draw(base, at, show, levels, seen && !dark ? lamps(eyes) : null, buffers, light, overlay);
		if (p == null && IronManSentryClient.dead) { // its lamps' own bright pixels go out as well
			pass(base, at, show, buffers.getBuffer(RenderType.armorCutoutNoCull(HulkbusterPlateSkin.lights(0))), light, overlay, 0xFF1C242A, lamps(1f));
		} else if (p == null && !dark && IronManSentryClient.flash > 0.05f) {
			pass(base, at, show, buffers.getBuffer(SymbioteFxTypes.glowBothSides(HulkbusterPlateSkin.lights(0))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF,
					lamps(IronManSentryClient.flash));
		}
		upgrade(base, at, show, wearer, partial, buffers, light, overlay);
	}

	/** On the Stark Workbench: one armour piece, fitted into the bench's own frame for it, coming together plate by plate. */
	private static void workbench(Matrix4f base, EquipmentSlot slot, MultiBufferSource buffers, int light, int overlay) {
		HulkbusterMesh m = HulkbusterMesh.get();
		boolean[] show = slot(slot);
		Vector3f lo = new Vector3f(99f), hi = new Vector3f(-99f), v = new Vector3f();
		for (HulkbusterMesh.Quad q : m.quads) {
			for (int j = 0; show[q.piece()] && j < 4; j++) {
				v.set(q.pos()[j * 3], q.pos()[j * 3 + 1], q.pos()[j * 3 + 2]);
				lo.min(v);
				hi.max(v);
			}
		}
		float[] b = WorkbenchBuildFx.bounds(WorkbenchBuildFx.pieceIndex());
		float fit = Math.min((b[3] - b[0]) * 16f / (hi.x - lo.x), (b[4] - b[1]) * 16f / (hi.y - lo.y)) * 1.1f;
		Vector3f mid = new Vector3f(lo).add(hi).mul(0.5f);
		base.translate(0f, (b[1] + b[4]) * 8f, 0f).scale(fit).translate(-mid.x, -mid.y, -mid.z);
		float[] lamps = WorkbenchBuildFx.lit() ? lamps(1f) : null;
		for (int i = 0; i < show.length; i++) {
			if (!show[i]) {
				continue;
			}
			float[] c = m.pieces.get(i).mid();
			float off = WorkbenchBuildFx.plate(0.7f * (c[1] - lo.y) / (hi.y - lo.y) + 0.3f * (hi.z - c[2]) / (hi.z - lo.z));
			if (Float.isNaN(off)) {
				continue;
			}
			Vector3f out = new Vector3f(c[0] - mid.x, c[1] - mid.y, c[2] - mid.z).add(0f, 0.5f, 0f).normalize(off * 6f);
			Matrix4f[] at = new Matrix4f[show.length];
			at[i] = new Matrix4f().translation(out);
			pass(base, at, show, buffers.getBuffer(RenderType.armorCutoutNoCull(HulkbusterPlateSkin.plates(0))), light, overlay, WorkbenchBuildFx.colour, null);
			if (lamps != null) {
				pass(base, at, show, buffers.getBuffer(SymbioteFxTypes.glowBothSides(HulkbusterPlateSkin.lights(0))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, lamps);
			}
		}
	}

	/** Ben 10's Upgrade in the suit: his black and green runs over it from the reactor outwards, plate by plate. */
	private static void upgrade(Matrix4f base, Matrix4f[] at, boolean[] show, @Nullable Entity wearer, float partial, MultiBufferSource buffers, int light, int overlay) {
		float over = UpgradeSuitClient.over(wearer, partial);
		UpgradeSuitSkin.Look look = over <= 0f ? null : UpgradeSuitSkin.plates(HulkbusterPlateSkin.plates(0), HulkbusterPlateSkin.lights(0));
		if (look == null) {
			return;
		}
		HulkbusterMesh m = HulkbusterMesh.get();
		boolean[] his = new boolean[show.length];
		for (int i = 0; i < his.length; i++) {
			float[] c = m.pieces.get(i).mid();
			his[i] = show[i] && Mth.sqrt(c[0] * c[0] + (c[1] - 22f) * (c[1] - 22f)) < over * 24f;
		}
		pass(base, at, his, buffers.getBuffer(RenderType.armorCutoutNoCull(look.body())), light, overlay, 0xFFFFFFFF, null);
		pass(base, at, his, buffers.getBuffer(SymbioteFxTypes.glowBothSides(look.glow())), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, null);
	}

	// ------------------------------------------------------------------ first person

	/** A player's arm in front of the lens is this much of the suit's. */
	private static final float HAND = 0.8f;

	/** The forearm and fist as the wearer sees them; {@code pose} is already in the vanilla arm's own animated space. */
	public static void hand(PoseStack pose, MultiBufferSource buffers, int light, boolean right, AbstractClientPlayer p) {
		HulkbusterMesh m = HulkbusterMesh.get();
		float[] fist = m.pieces.get(m.piece(right ? "fist_r" : "fist_l")).mid();
		// the middle of the fist goes where a player's hand is: 8 pixels down the arm
		Matrix4f at = new Matrix4f().translate(right ? -1f : 1f, 8.2f, 0f).scale(HAND, -HAND, HAND).translate(-fist[0], -fist[1], -fist[2]);
		Matrix4f[] all = new Matrix4f[m.pieces.size()];
		java.util.Arrays.fill(all, at);
		int bone = right ? m.foreR : m.foreL, hand = right ? m.fistR : m.fistL;
		boolean[] show = m.which(q -> HulkbusterMesh.plate(q) && (q.bone() == bone || q.bone() == hand));
		float whole = IronManBattleDamage.integrity(p, HulkbusterPlates.SUIT);
		draw(new Matrix4f(pose.last().pose()).scale(PX), all, show, HulkbusterPlateSkin.levels(p, null, whole), HulkbusterPlateSkin.out(p, whole) ? null : lamps(1f), buffers, light,
				OverlayTexture.NO_OVERLAY);
	}

	/** The pilot's own head, out of the open helmet: raised clear of the collar (pixels of the model). */
	public static float headUp(Player p, float partial) {
		return -HEAD_UP * beat(IronManFoldingHelmetClient.fold(p, partial), 0f, 0.3f);
	}
}
