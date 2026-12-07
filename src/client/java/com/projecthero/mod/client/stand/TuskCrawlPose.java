package com.projecthero.mod.client.stand;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.stand.Tusk;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 round 2 (user: "players torso is detatched, players chest and head should still be upright kinda ... he uses his arms to
 * crawl while his legs trail behind"): the crippled Tusk user's crawl, after Johnny in All-Star Battle R.
 * <p>
 * One chain from the hips, so nothing can come apart: the hips lie on the ground, the torso rises from them at {@link #PROP}, and the
 * neck and both shoulders are points <em>of the torso</em> (whatever it is doing); the legs lie flat behind with their tops inside
 * the waist. The head is upright on the neck, looking where the player looks. The arms bend at the elbow
 * ({@link JointedLimbs}) and are solved from shoulder to ground: each reaches ahead (lifted), plants, and drags back, half a stroke
 * apart. Standing still he rests on both forearms.
 * <p>
 * The renderer lays the model face down ({@link #ground}): in model space -z is the ground (the plane z = -2), +z up, -y ahead. Everything scales in
 * with {@code swimAmount}: at 0 the chain is exactly the standing skeleton.
 * <p>
 * Also the Herbal Tea's arm ({@link #tea}): out of the coat, up to the mouth, down again, crawling or in the saddle.
 */
public final class TuskCrawlPose {
	/** How far the torso is propped up from the hips (radians). */
	private static final float PROP = 36f * Mth.DEG_TO_RAD;
	private static final float TORSO = 12f;
	/** How far the leg tops sit inside the waist, which closes the fold under the belly. */
	private static final float TUCK = 1.3f;
	private static final float GROUND = -2f;
	/** Shoulder to elbow and elbow to fingertips (the bendable arm, {@link JointedLimbs}). */
	private static final float UPPER = 4f, FORE = 6f;
	private static final float CADENCE = 0.85f;

	private TuskCrawlPose() {
	}

	/** Crawling, or still getting up from it (the Act 4 scene). */
	public static boolean lying(Player p) {
		return Tusk.crippled(p) && (Tusk.crawls(p) || Tusk.evolveAge(p, 0f) >= 0f && !p.isPassenger());
	}

	/**
	 * From the end of {@code PlayerRenderer.setupRotations} (user: "tusk players arent on the ground, theyre floating above"). Vanilla
	 * draws every crawler 0.18 blocks above the ground (it lays him down and lifts him 0.3; his front is 2 px = 0.12 below that), and
	 * while he lies down or gets up it puts him up to half a block into it. This replaces vanilla's shift: the body tips over on its
	 * toes and its front ends exactly on the floor, clothes and armour included.
	 */
	public static void ground(Player p, com.mojang.blaze3d.vertex.PoseStack pose, float partial) {
		float w = p.getSwimAmount(partial);
		if (w <= 0f || !lying(p) || p.isInWater() || p.isFallFlying()) {
			return;
		}
		if (p.isVisuallySwimming()) {
			pose.translate(0f, 1f, -0.3f);
		}
		float a = w * Mth.HALF_PI, sin = Mth.sin(a), cos = Mth.cos(a);
		float up = (-GROUND + clothes(p)) * 0.9375f / 16f * sin; // straight up; w is how far back, so he ends centred on his feet
		pose.translate(0f, up * cos - w * sin, up * sin + w * cos);
	}

	/** How far (px) what he wears stands out from his front: the skin's own overlay, or the armour lying on the ground. */
	private static float clothes(Player p) {
		return armour(p, net.minecraft.world.entity.EquipmentSlot.FEET) ? 1f : armour(p, net.minecraft.world.entity.EquipmentSlot.LEGS) ? 0.5f : 0.25f;
	}

	private static boolean armour(Player p, net.minecraft.world.entity.EquipmentSlot slot) {
		return p.getItemBySlot(slot).getItem() instanceof net.minecraft.world.item.ArmorItem;
	}

	public static void apply(HumanoidModel<?> m, Player player, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
			float headPitch) {
		float w = Mth.clamp(m.swimAmount, 0f, 1f);
		if (w <= 0f) {
			return;
		}
		float partial = partial();
		float slide = TuskHand.gliding(player, partial); // Nail Glide: nothing hauls, he lies on his spinning nails
		float amt = Mth.clamp(limbSwingAmount * 3.2f, 0f, 1f) * (1f - slide);
		float rise = rise(player, partial);
		float scene = Tusk.awakenAge(player, partial);
		if (scene >= 0f) { // the awakening: he looks where it goes
			float[] gaze = TuskAwakening.gaze(scene);
			netHeadYaw = gaze[0];
			headPitch = gaze[1];
		}
		float p = limbSwing * CADENCE;
		float sin = Mth.sin(p) * amt;

		// ---- the torso, from the hips
		float prop = (PROP + rise * 0.55f - slide * 0.14f + (Mth.cos(p * 2f) * 0.05f - 0.02f) * amt + Mth.sin(ageInTicks * 0.08f) * 0.012f) * w;
		float yaw = sin * 0.13f * w; // the chest swings towards the hauling arm...
		float roll = sin * 0.12f * w; // ...and leans on the planted one
		float shift = Math.abs(Mth.sin(p)) * 0.5f * amt; // a small surge on every haul
		Vector3f hips = new Vector3f(0f, TORSO - (1f + shift) * w, 0f);
		Quaternionf torso = new Quaternionf().rotateZ(yaw).rotateX(-prop).rotateY(roll);
		Vector3f neck = torso.transform(new Vector3f(0f, -TORSO, 0f)).add(hips);
		place(m.body, neck, torso);

		// ---- the head: upright on the neck, set into it a little so chin and collar meet
		float look = Mth.clamp(headPitch, -55f, 45f) * Mth.DEG_TO_RAD;
		float turn = Mth.clamp(netHeadYaw, -70f, 70f) * Mth.DEG_TO_RAD;
		Quaternionf head = new Quaternionf().rotateZ(-turn).rotateX(-Mth.HALF_PI + look + 0.05f);
		Vector3f headAt = new Vector3f(neck).add(torso.transform(new Vector3f(0f, 0.9f * w, 0f)));
		place(m.head, headAt, rotation(m.head).slerp(head, w));
		m.hat.copyFrom(m.head);

		// ---- the arms: shoulders are part of the torso
		float hum = Mth.sin(ageInTicks * 2.1f) * 0.12f * slide;
		arm(m.rightArm, -1f, p, amt, torso, neck, w, slide, rise, hum);
		arm(m.leftArm, 1f, p + Mth.PI, amt, torso, neck, w, slide, rise, -hum);

		// ---- the legs: dead weight, dragged
		float drag = Mth.sin(p - 0.9f) * 0.07f * amt;
		leg(m.rightLeg, -1.9f, hips, 0.07f + drag, scene < 0f ? 0f : TuskAwakening.leg(scene, 0), w);
		leg(m.leftLeg, 1.9f, hips, -0.07f + drag, scene < 0f ? 0f : TuskAwakening.leg(scene, 1), w);
	}

	/**
	 * One arm on its elbow: at rest the upper arm stands under the shoulder and the forearm lies ahead on the ground. Crawling, the
	 * hand reaches ahead (lifted), plants, and drags straight back past the shoulder.
	 */
	private static void arm(ModelPart arm, float side, float p, float amt, Quaternionf torso, Vector3f neck, float w,
			float slide, float rise, float hum) {
		float u = (1f - Mth.cos(p)) * 0.5f; // 0 reaching ahead .. 1 hauled back
		float lift = Math.max(0f, -Mth.sin(p));
		Vector3f root = shoulder(arm, side, torso, neck, w);
		Vector3f hand = new Vector3f(root.x + side * Mth.lerp(amt, -0.9f, Mth.lerp(u, -0.6f, 2.4f) + lift * 2.6f),
				root.y + Mth.lerp(amt, -5.2f, Mth.lerp(u, -7.6f, 3.2f)), GROUND + 1.75f + lift * 2.8f * amt);
		if (slide > 0f) {
			hand.lerp(new Vector3f(root.x + side * 1.9f, root.y - 7.4f + hum, GROUND + 1.5f), slide);
		}
		if (rise > 0f) {
			hand.lerp(new Vector3f(root.x + side * 0.6f, root.y - 1.2f, GROUND + 0.6f), rise); // both hands under him, pushing
		}
		Vector3f pole = new Vector3f(side * Mth.lerp(amt, 0.25f, 0.55f), 1f, -0.6f);
		solve(arm, side, root, hand, pole, w);
	}

	/** The middle of the shoulder cap as a point of the torso, set a little into the chest while crawling. */
	private static Vector3f shoulder(ModelPart arm, float side, Quaternionf torso, Vector3f neck, float w) {
		return torso.transform(new Vector3f(side * (5f + centre(arm) - 0.8f * w), arm.getInitialPose().y, 0f)).add(neck);
	}

	/** How far the arm box's middle is outside its pivot: 1 (wide) or 0.5 (slim: those pivots rest at 2.5). */
	private static float centre(ModelPart arm) {
		return arm.getInitialPose().y > 2.2f ? 0.5f : 1f;
	}

	/** Two-bone solve: shoulder at {@code root}, fingertips at {@code hand}, the elbow on the {@code pole} side; blended in by {@code w}. */
	private static void solve(ModelPart arm, float side, Vector3f root, Vector3f hand, Vector3f pole, float w) {
		Vector3f to = new Vector3f(hand).sub(root);
		// never folded past about 105 degrees: a bendable limb's mitre collapses beyond that
		float d = Mth.clamp(to.length(), 6.3f, UPPER + FORE - 0.06f);
		to.normalize();
		Vector3f out = new Vector3f(pole).sub(new Vector3f(to).mul(pole.dot(to))).normalize();
		float cos = Mth.clamp((UPPER * UPPER + d * d - FORE * FORE) / (2f * UPPER * d), -1f, 1f);
		Vector3f upper = new Vector3f(to).mul(cos).add(new Vector3f(out).mul(Mth.sqrt(1f - cos * cos)));
		Vector3f fore = new Vector3f(to).mul(d).sub(new Vector3f(upper).mul(UPPER)).normalize();
		float bend = (float) Math.acos(Mth.clamp(upper.dot(fore), -1f, 1f));
		// the elbow folds towards local -z
		Vector3f z = new Vector3f(upper).mul(upper.dot(fore)).sub(fore).normalize();
		Vector3f x = new Vector3f(upper).cross(z);
		Quaternionf aim = new Quaternionf().setFromNormalized(new org.joml.Matrix3f(x, upper, z));
		Quaternionf q = rotation(arm).slerp(aim, w);
		place(arm, q.transform(new Vector3f(-side * centre(arm), 0f, 0f)).add(root), q);
		JointedLimbs.setJoint(side < 0f ? JointedLimbs.RIGHT_ARM : JointedLimbs.LEFT_ARM, new Quaternionf().rotationX(-bend * w));
	}

	private static void leg(ModelPart leg, float x, Vector3f hips, float splay, float lift, float w) {
		Quaternionf flat = new Quaternionf().rotateZ(splay).rotateX(lift);
		place(leg, new Vector3f(x, hips.y - TUCK * w, 0f), rotation(leg).slerp(flat, w));
	}

	// ================================================================ round 3: the shooting hand, the glide, getting up

	private static float partial() {
		return net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	/** The Act 4 scene, still on the ground: 0-1, how far he has pushed himself up off his hands. */
	private static float rise(Player p, float partial) {
		float age = Tusk.look(p).act() >= 4 && Tusk.look(p).evolveFrom() < 4 ? Tusk.evolveAge(p, partial) : -1f;
		return age < 0f ? 0f : smooth((age - 22f) / 22f) + (age > 24f && age < 48f ? Mth.sin(age * 1.7f) * 0.03f : 0f);
	}

	/** Everything that is not the crawl itself (after {@link #apply}; any pose). */
	public static void extras(HumanoidModel<?> m, Player p) {
		float partial = partial();
		if (!Tusk.crawls(p) && !p.isPassenger()) {
			float age = Tusk.look(p).act() >= 4 && Tusk.look(p).evolveFrom() < 4 ? Tusk.evolveAge(p, partial) : -1f;
			if (age >= Tusk.STAND_AT) {
				kneel(m, (1f - smooth((age - 66f) / 22f)) * (1f - Mth.clamp(m.swimAmount, 0f, 1f)));
			}
			skate(m, TuskHand.gliding(p, partial));
		}
		awakening(m, p, Tusk.awakenAge(p, partial));
		float up = TuskHand.up(p, partial);
		int shot = Tusk.look(p).shot();
		if (up > 0f && shot == com.projecthero.mod.stand.data.TuskLook.SHOT_SELF) {
			// Wormhole Travel: the one shot that bends his arm, into his own chest
			Vector3f root = rotation(m.rightArm).transform(new Vector3f(-centre(m.rightArm), 0f, 0f)).add(m.rightArm.x, m.rightArm.y, m.rightArm.z);
			Quaternionf torso = rotation(m.body);
			solve(m.rightArm, -1f, root, torso.transform(new Vector3f(0.6f, 5.2f, -3.4f)).add(m.body.x, m.body.y, m.body.z), torso.transform(new Vector3f(-1f, 0.6f, -0.2f)), up);
		} else if (up > 0f) {
			aim(m, p, up, TuskHand.recoil(p, partial), TuskHand.slash(p, partial));
		}
	}

	/** The awakening: the hand he holds up and stares at, both hands as the nails start, the arm laid out to be cut. */
	private static void awakening(HumanoidModel<?> m, Player p, float t) {
		if (t < 0f || !Tusk.crawls(p)) {
			return;
		}
		float flinch = TuskAwakening.flinch(t);
		for (int i = 0; i < 2; i++) {
			float side = i == 0 ? -1f : 1f; // (model space: the right arm is at -x)
			ModelPart arm = i == 0 ? m.rightArm : m.leftArm;
			Vector3f root = rotation(arm).transform(new Vector3f(side * centre(arm), 0f, 0f)).add(arm.x, arm.y, arm.z);
			float up = TuskAwakening.raised(p, t, -side), spread = TuskAwakening.spread(t), laid = i == 0 ? TuskAwakening.laid(t) : 0f;
			if (spread > 0f) {
				solve(arm, side, root, new Vector3f(root.x + side * 0.7f, root.y - 7.6f, GROUND + 3.4f + Mth.sin(t * 1.9f + i) * 0.15f), new Vector3f(side * 0.6f, 1f, -0.5f), spread);
			}
			if (laid > 0f) {
				solve(arm, side, root, new Vector3f(root.x - 6.4f + flinch * 0.5f, root.y - 7.2f + flinch * 0.35f, GROUND + 2.0f + Math.abs(flinch) * 0.6f), new Vector3f(side * -0.1f, 0.55f, -1f), laid);
			}
			if (up > 0f) {
				Vector3f hand = rotation(m.head).transform(new Vector3f(side * 1.6f + flinch * 0.5f, 0.4f + flinch * 0.6f, -8.2f)).add(m.head.x, m.head.y, m.head.z);
				solve(arm, side, root, hand, rotation(m.body).transform(new Vector3f(side * 0.9f, 1f, 0.1f)), up);
			}
		}
	}

	/** The right arm stretched out where he looks; each nail kicks it back and up. A slash swings it across instead. */
	private static void aim(HumanoidModel<?> m, Player p, float up, float kick, float slash) {
		Quaternionf look = rotation(m.head);
		Vector3f root = rotation(m.rightArm).transform(new Vector3f(-centre(m.rightArm), 0f, 0f)).add(m.rightArm.x, m.rightArm.y, m.rightArm.z);
		if (!Tusk.crawls(p)) { // the idle arm hangs at his side: swing it up from the shoulder itself
			root = rotation(m.body).transform(new Vector3f(-5f - centre(m.rightArm), m.rightArm.getInitialPose().y, 0f)).add(m.body.x, m.body.y, m.body.z);
		}
		Vector3f dir = new Vector3f(0.02f, 0f, -1f);
		if (slash >= 0f) {
			float a = Mth.lerp(smooth(slash), -1.35f, 1.0f); // from out on the right to across the chest
			dir.set(Mth.sin(a), 0.08f, -Mth.cos(a));
		}
		dir.y -= kick * 0.22f;
		look.transform(dir.normalize());
		boolean crawls = Tusk.crawls(p);
		if (Tusk.look(p).shot() == com.projecthero.mod.stand.data.TuskLook.SHOT_GROUND) { // Ground Slash: down on the ground ahead of him
			if (crawls) {
				dir.set(0.12f, -0.6f, -1f).normalize();
			} else {
				dir.set(-0.3f, 0.95f, -0.45f).normalize(); // from the saddle
			}
		}
		if (crawls) {
			float low = Mth.clamp((GROUND + 1.6f - root.z) / (UPPER + FORE), -0.95f, 0.95f); // never into the floor
			if (dir.z < low) {
				float flat = Math.max(1.0e-3f, Mth.sqrt(dir.x * dir.x + dir.y * dir.y)), k = Mth.sqrt(1f - low * low) / flat;
				dir.set(dir.x * k, dir.y * k, low);
			}
		}
		straight(m.rightArm, root.sub(new Vector3f(dir).mul(kick * 0.8f * up)), dir, look.transform(new Vector3f(0f, 1f, 0f)), up);
	}

	/** (user: "the arm should be straight stretched out"): the whole arm in one line from the shoulder along {@code dir}, no elbow. */
	private static void straight(ModelPart arm, Vector3f root, Vector3f dir, Vector3f back, float w) {
		Vector3f z = new Vector3f(back).sub(new Vector3f(dir).mul(back.dot(dir)));
		if (z.lengthSquared() < 1.0e-4f) {
			z.set(0.3f, 0.2f, 1f).sub(new Vector3f(dir).mul(dir.x * 0.3f + dir.y * 0.2f + dir.z));
		}
		z.normalize();
		Quaternionf aim = new Quaternionf().setFromNormalized(new org.joml.Matrix3f(new Vector3f(dir).cross(z), dir, z));
		Quaternionf q = rotation(arm).slerp(aim, w);
		place(arm, q.transform(new Vector3f(centre(arm), 0f, 0f)).add(root), q);
		Quaternionf bend = JointedLimbs.joint(JointedLimbs.RIGHT_ARM);
		if (bend != null) {
			JointedLimbs.setJoint(JointedLimbs.RIGHT_ARM, new Quaternionf(bend).slerp(new Quaternionf(), w));
		}
	}

	/** Down on one knee ({@code k} 1) to upright (0): the end of the Act 4 scene. */
	private static void kneel(HumanoidModel<?> m, float k) {
		if (k <= 0.001f || !JointedLimbs.inRender()) {
			return;
		}
		float drop = 5f * k;
		Quaternionf torso = new Quaternionf().rotateX(0.42f * k);
		Vector3f hips = new Vector3f(0f, TORSO + drop, 1.2f * k), neck = torso.transform(new Vector3f(0f, -TORSO, 0f)).add(hips);
		place(m.body, neck, torso);
		place(m.head, neck, rotation(m.head).rotateX(0.35f * k));
		m.hat.copyFrom(m.head);
		place(m.rightLeg, new Vector3f(-1.9f, hips.y, hips.z), new Quaternionf().rotateX(-1.45f * k));
		JointedLimbs.setJoint(JointedLimbs.RIGHT_LEG, new Quaternionf().rotationX(1.45f * k));
		place(m.leftLeg, new Vector3f(1.9f, hips.y, hips.z), new Quaternionf().rotateX(0.12f * k));
		JointedLimbs.setJoint(JointedLimbs.LEFT_LEG, new Quaternionf().rotationX(1.4f * k));
		// the right hand pushes off the knee, the left off the ground
		Vector3f knee = new Vector3f(-2.6f, hips.y - 1.6f, hips.z - 5.2f);
		solve(m.rightArm, -1f, shoulder(m.rightArm, -1f, torso, neck, 0f), knee, new Vector3f(-1f, 0.6f, 0.4f), k);
		solve(m.leftArm, 1f, shoulder(m.leftArm, 1f, torso, neck, 0f), new Vector3f(6.4f, 22.5f, neck.z - 2f), new Vector3f(0.6f, 0f, 1f), k);
	}

	/** Act 4's glide: low on bent knees, one foot ahead, arms back. */
	private static void skate(HumanoidModel<?> m, float k) {
		if (k <= 0.001f || !JointedLimbs.inRender()) {
			return;
		}
		Quaternionf torso = new Quaternionf().rotateX(0.5f * k);
		Vector3f hips = new Vector3f(0f, TORSO + 2.2f * k, 1.5f * k), neck = torso.transform(new Vector3f(0f, -TORSO, 0f)).add(hips);
		place(m.body, neck, torso);
		place(m.head, neck, rotation(m.head));
		m.hat.copyFrom(m.head);
		place(m.rightLeg, new Vector3f(-1.9f, hips.y, hips.z), rotation(m.rightLeg).slerp(new Quaternionf().rotateX(-0.95f), k));
		JointedLimbs.setJoint(JointedLimbs.RIGHT_LEG, new Quaternionf().rotationX(0.95f * k));
		place(m.leftLeg, new Vector3f(1.9f, hips.y, hips.z), rotation(m.leftLeg).slerp(new Quaternionf().rotateX(-0.05f), k));
		JointedLimbs.setJoint(JointedLimbs.LEFT_LEG, new Quaternionf().rotationX(1.05f * k));
		Vector3f r = shoulder(m.rightArm, -1f, torso, neck, 0f), l = shoulder(m.leftArm, 1f, torso, neck, 0f);
		solve(m.rightArm, -1f, r, new Vector3f(-3.5f, 5.5f, 7f).add(r), new Vector3f(-1f, 0.4f, 0f), k);
		solve(m.leftArm, 1f, l, new Vector3f(3.5f, 5.5f, 7f).add(l), new Vector3f(1f, 0.4f, 0f), k);
	}

	/** The right upper arm's frame (px): the middle of the arm at the shoulder pivot's height, y down the arm. */
	static org.joml.Matrix4f upperArm(ModelPart arm) {
		return upperArm(arm, true);
	}

	private static org.joml.Matrix4f upperArm(ModelPart arm, boolean right) {
		return new org.joml.Matrix4f().translation(arm.x, arm.y, arm.z).rotate(rotation(arm)).translate(right ? -centre(arm) : centre(arm), 0f, 0f);
	}

	/** The forearm's frame: the middle of the elbow, y to the fingertips ({@link #FORE} px on), bent as the arm is bent. */
	static org.joml.Matrix4f forearm(ModelPart arm) {
		return forearm(arm, true);
	}

	static org.joml.Matrix4f forearm(ModelPart arm, boolean right) {
		Quaternionf bend = JointedLimbs.joint(right ? JointedLimbs.RIGHT_ARM : JointedLimbs.LEFT_ARM);
		org.joml.Matrix4f m = upperArm(arm, right).translate(0f, UPPER, 0f);
		return bend == null ? m : m.rotate(bend);
	}

	// ================================================================ Herbal Tea

	/** 0..1: the cup is in his hand. */
	public static float cupOut(float age) {
		return age < 0f ? 0f : smooth((age - 5f) / 3f) * (1f - smooth((age - 38f) / 2f));
	}

	/** 0..1: the cup is at his mouth. */
	public static float cupUp(float age) {
		return age < 0f ? 0f : smooth((age - 8f) / 8f) * (1f - smooth((age - 35f) / 5f));
	}

	/** 0..1: how far the cup (and his head) is tipped back. */
	public static float cupTip(float age) {
		return age < 0f ? 0f : smooth((age - 15f) / 17f) * (1f - smooth((age - 34f) / 4f));
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	/** The right arm of someone drinking (after {@link #apply}; works standing, riding and crawling). */
	public static void tea(HumanoidModel<?> m, float age) {
		float in = smooth(age / 4f) * (1f - smooth((age - 37f) / 3f));
		float up = cupUp(age);
		float tip = cupTip(age);
		Quaternionf head = rotation(m.head).rotateX(-0.38f * tip + (up > 0.9f ? Mth.sin(age * 1.05f) * 0.025f : 0f));
		place(m.head, new Vector3f(m.head.x, m.head.y, m.head.z), head);
		m.hat.copyFrom(m.head);
		Quaternionf torso = rotation(m.body);
		Vector3f root = rotation(m.rightArm).transform(new Vector3f(-centre(m.rightArm), 0f, 0f)).add(m.rightArm.x, m.rightArm.y, m.rightArm.z);
		// into the coat at the left side of the chest, then up in front of the mouth
		Vector3f coat = torso.transform(new Vector3f(0.5f, 6.0f, -4.0f)).add(m.body.x, m.body.y, m.body.z);
		Vector3f mouth = head.transform(new Vector3f(-2.7f, 0.5f, -6.6f)).add(m.head.x, m.head.y, m.head.z);
		Vector3f pole = torso.transform(new Vector3f(-0.9f, 1f, 0.1f));
		solve(m.rightArm, -1f, root, coat.lerp(mouth, up), pole, in);
	}

	/** The right palm in model space while {@link #tea} poses it. */
	public static Vector3f palm(ModelPart arm) {
		Quaternionf bend = JointedLimbs.joint(JointedLimbs.RIGHT_ARM);
		Vector3f v = new Vector3f(0f, FORE - 1f, 0f);
		if (bend != null) {
			bend.transform(v);
		}
		return rotation(arm).transform(v.add(-centre(arm), UPPER, 0f)).add(arm.x, arm.y, arm.z);
	}

	// ================================================================ parts

	static Quaternionf rotation(ModelPart part) {
		return new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
	}

	private static void place(ModelPart part, Vector3f at, Quaternionf q) {
		// from the matrix: this JOML's Quaternionf.getEulerAnglesZYX is wrong once two axes turn (it rolled the turned head)
		org.joml.Matrix3f r = new org.joml.Matrix3f().set(q.normalize(new Quaternionf()));
		part.setPos(at.x, at.y, at.z);
		part.setRotation((float) Math.atan2(r.m12, r.m22), (float) Math.asin(Mth.clamp(-r.m02, -1f, 1f)), (float) Math.atan2(r.m01, r.m00));
	}

	/** Drinking right now (any pose). */
	public static float teaAge(Player p) {
		return Tusk.teaAge(p, net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
	}
}
