package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.ironman.extremis.PlatePieces;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * v0.18.11 (user): the Mk XVI Extremis on its way. The standing suit comes apart into all its 77 plates where it stands, one after another; they
 * hang there for a moment, stream to its wearer behind each other along the way the server flies the twelve parts, and shut on the moving body.
 * Every plate is one thing from the suit to the body: it is drawn once, in the world, and each stretch starts from where the last one left it. The
 * same the other way round when the suit goes back. No sparks, no light, no glint (user).
 */
public final class PlateFlight {
	private static final float PX = 1f / 16f;
	/** The plates of a part follow each other over this many ticks. */
	private static final float TRAIN = 3.2f;
	/** A plate comes off its place over this many ticks, and this far (blocks). */
	private static final float LIFT = 5f, OFF = 0.34f;
	/** Ticks from when it shuts to when it lies flat on the body. */
	private static final float SNAP = 1.8f;
	private static final int COUNT = MicroRepeaterSchedule.COUNT;

	private PlateFlight() {
	}

	static void initialize() {
		WorldRenderEvents.BEFORE_ENTITIES.register(c -> inWorld = true);
	}

	/** Is this suit drawn plate by plate? */
	static boolean is(String suitId) {
		return MicroRepeaterSchedule.plates(suitId) && PlatePieces.of(suitId) != null;
	}

	// ------------------------------------------------------------------ which plate goes with which part

	private static List<PlatePieces.Piece> sorted;
	private static int[] partOf;
	/** 0 = the first of its part to shut (and the last to leave), 1 = the last. */
	private static float[] order;
	private static Vector3f[] loose;
	/** The plate over the arc reactor. */
	private static int core;

	private static void sort() {
		List<PlatePieces.Piece> all = PlatePieces.all;
		if (sorted == all) {
			return;
		}
		int n = all.size();
		partOf = new int[n];
		order = new float[n];
		loose = new Vector3f[n];
		int[] have = new int[COUNT], seen = new int[COUNT];
		float nearest = Float.MAX_VALUE;
		for (int k = 0; k < n; k++) {
			partOf[k] = part(all.get(k)).ordinal();
			have[partOf[k]]++;
			PlatePieces.Piece piece = all.get(k);
			float d = Math.abs(piece.at[0]) + Math.abs(piece.at[1] - 3.25f);
			if (partOf[k] == Part.CHEST.ordinal() && piece.at[2] < -1f && d < nearest) {
				nearest = d;
				core = k;
			}
		}
		for (int k = 0; k < n; k++) {
			int i = partOf[k];
			order[k] = have[i] < 2 ? 1f : seen[i]++ / (have[i] - 1f);
			// where it flies beside its part: scattered evenly, close enough to fit through a one-block gap
			double a = k * 2.39996, h = ((k * 0.61803) % 1 - 0.5) * 0.44, r = 0.12 + 0.14 * ((k * 0.7548) % 1);
			loose[k] = new Vector3f((float) (Math.cos(a) * r), (float) h, (float) (Math.sin(a) * r));
		}
		sorted = all;
	}

	private static Part part(PlatePieces.Piece k) {
		float up = 24 - (k.at[1] + PlatePieces.PIVOT[k.part][1]); // (from the feet)
		boolean right = k.part == PlatePieces.RARM || k.part == PlatePieces.RLEG;
		return switch (k.part) {
			case PlatePieces.HEAD -> k.at[2] < -3f ? Part.FACEPLATE : Part.HELMET;
			case PlatePieces.BODY -> k.at[2] > 0.5f ? Part.BACK : Part.CHEST;
			case PlatePieces.RARM, PlatePieces.LARM -> up > 19f ? right ? Part.RIGHT_SHOULDER : Part.LEFT_SHOULDER : right ? Part.RIGHT_GAUNTLET : Part.LEFT_GAUNTLET;
			default -> up > 7f ? right ? Part.RIGHT_HIP : Part.LEFT_HIP : right ? Part.RIGHT_BOOT : Part.LEFT_BOOT;
		};
	}

	// ------------------------------------------------------------------ the bodies they sit on

	/** A body as it was last drawn: where its model is in the world, and how its limbs are held. */
	private static final class Body {
		Vec3 at = Vec3.ZERO;
		Quaternionf rot = new Quaternionf();
		float scale = 0.9375f;
		final Quaternionf[] limb = new Quaternionf[6], joint = new Quaternionf[6];
		final float[][] pivot = new float[6][];
		boolean slim;
		long time;

		Body() {
			for (int i = 0; i < 6; i++) {
				limb[i] = new Quaternionf();
				pivot[i] = PlatePieces.PIVOT[i].clone();
			}
		}
	}

	private static final Map<Integer, Body> PLAYERS = new HashMap<>();
	/** Suits that come apart in plates, drawn on nobody (a parked one, one on a platform) in the last moments. */
	private static final List<Body> STANDS = new ArrayList<>();
	/** How one stands when nothing else is known. */
	private static Body usual;
	private static boolean inWorld;

	private static Body record(Matrix4f m, HumanoidModel<?> model) {
		Minecraft mc = Minecraft.getInstance();
		Body b = new Body();
		b.at = mc.gameRenderer.getMainCamera().getPosition().add(m.m30(), m.m31(), m.m32());
		b.scale = (float) Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
		m.getNormalizedRotation(b.rot);
		ModelPart[] limbs = { model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg };
		for (int i = 0; i < 6; i++) {
			b.limb[i].rotationZYX(limbs[i].zRot, limbs[i].yRot, limbs[i].xRot);
			b.pivot[i] = new float[] { limbs[i].x, limbs[i].y, limbs[i].z };
		}
		b.time = mc.level == null ? 0 : mc.level.getGameTime();
		return b;
	}

	/** From the armour's renderer: one of those drawn on something that isn't a player. */
	public static void stands(PoseStack pose, Entity on, HumanoidModel<?> model) {
		if (!inWorld || on instanceof Player || model == null) {
			return;
		}
		Body b = record(pose.last().pose(), model);
		STANDS.removeIf(o -> b.time - o.time > 60 || o.at.distanceToSqr(b.at) < 0.6 * 0.6);
		STANDS.add(b);
		usual = b;
	}

	/** From the player's own layer. */
	static void worn(PoseStack pose, Player p, HumanoidModel<?> model, boolean slim) {
		if (!inWorld) {
			return;
		}
		Body b = record(pose.last().pose(), model);
		b.slim = slim;
		int[] limbs = { -1, -1, JointedLimbs.RIGHT_ARM, JointedLimbs.LEFT_ARM, JointedLimbs.RIGHT_LEG, JointedLimbs.LEFT_LEG };
		for (int i = 2; i < 6; i++) {
			Quaternionf q = JointedLimbs.joint(limbs[i]);
			b.joint[i] = q == null ? null : new Quaternionf(q);
		}
		PLAYERS.put(p.getId(), b);
	}

	private static Body upright(Vec3 feet, float yaw, float scale) {
		Body b = new Body();
		b.scale = scale;
		b.at = feet.add(0, 1.501 * scale, 0);
		b.rot = MicroRepeaterClient.frameRot(yaw, new Quaternionf());
		return b;
	}

	private static Body bodyOf(Entity e, float partial) {
		Vec3 feet = e.getPosition(partial);
		if (e instanceof Player p) {
			Body b = PLAYERS.get(p.getId());
			if (b != null && p.level().getGameTime() - b.time <= 2) {
				return b;
			}
			b = upright(feet, Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot), 0.9375f * p.getScale());
			b.slim = IronManSkinSuits.slim(p);
			return b;
		}
		return standing(feet, e.getYRot());
	}

	private static Body standing(Vec3 feet, float yaw) {
		Body b = upright(feet, yaw, 0.9375f);
		if (usual != null) {
			for (int i = 0; i < 6; i++) {
				b.limb[i].set(usual.limb[i]);
				b.pivot[i] = usual.pivot[i];
			}
		}
		return b;
	}

	/** Ticks after its part has reached the body that plate {@code k} starts to snap on. */
	private static float shutAt(MicroRepeaterSchedule.Timing t, Part p, int k) {
		return Math.max(1f, t.latch(p) + t.unfold(p) * (0.1f + 0.9f * order[k]) - SNAP);
	}

	/** Lies the chest plate over {@code p}'s own arc reactor? */
	public static boolean coversReactor(Player p, float partial) {
		MicroRepeaterClient.Live off = LentPartsClient.leaving(p);
		if (off != null && is(off.suit().id())) {
			sort();
			return LentPartsClient.on(p, Part.CHEST, TRAIN * (1f - order[core]), partial);
		}
		MicroRepeaterCall.State st = MicroRepeaterCall.shown(p);
		if (st == null || !is(st.suitId()) || !st.on(Part.CHEST)) {
			return false;
		}
		sort();
		MicroRepeaterSchedule.Timing t = st.timing();
		return p.level().getGameTime() - st.start() + partial - t.arrive(Part.CHEST) >= shutAt(t, Part.CHEST, core) + SNAP * 0.7f;
	}

	/** Are plates of part {@code part} still in place on {@code p}, who gives the suit back? (They leave one behind the other.) */
	static boolean inPlace(Player p, Part part) {
		return LentPartsClient.on(p, part, TRAIN, 0f);
	}

	/** Where a plate is, and how it is turned. */
	private record At(Vec3 pos, Quaternionf rot) {
	}

	/** Its place on {@code b}, {@code out} of the way off it that it hangs at before it shuts. */
	private static At on(Body b, PlatePieces.Piece k, float out) {
		int l = k.part;
		boolean arm = l == PlatePieces.RARM || l == PlatePieces.LARM;
		float side = l == PlatePieces.RARM ? 1f : -1f, x = k.at[0] + k.hover[0] * out;
		Vector3f v = new Vector3f(b.slim && arm ? side + (x - side) * .75f : x, k.at[1] + k.hover[1] * out, k.at[2] + k.hover[2] * out);
		Quaternionf q = new Quaternionf(b.limb[l]);
		if (b.joint[l] != null) {
			int id = switch (l) {
				case PlatePieces.RARM -> JointedLimbs.RIGHT_ARM;
				case PlatePieces.LARM -> JointedLimbs.LEFT_ARM;
				case PlatePieces.RLEG -> JointedLimbs.RIGHT_LEG;
				default -> JointedLimbs.LEFT_LEG;
			};
			float jy = JointedLimbs.jointY(id);
			if (k.at[1] > jy) {
				Vector3f pivot = new Vector3f(!arm ? 0 : -side * (b.slim ? .5f : 1f), jy, 0);
				b.joint[l].transform(v.sub(pivot)).add(pivot);
				q.mul(b.joint[l]);
			}
		}
		b.limb[l].transform(v).add(b.pivot[l][0], b.pivot[l][1], b.pivot[l][2]).mul(PX * b.scale);
		b.rot.transform(v);
		return new At(b.at.add(v.x, v.y, v.z), new Quaternionf(b.rot).mul(q));
	}

	// ------------------------------------------------------------------ one suit in the air

	private static final class Swarm {
		final long start;
		Body stand;
		/** From its part to it, and how it was turned, when it was last on the suit it came off. */
		final Vec3[] gap;
		final Quaternionf[] turned;
		/** Where it was drawn last; and, once its part is on the body, how far that was from its place there. */
		final Vec3[] last, left;
		final Quaternionf[] lastRot, leftRot;
		final float[] docked = new float[COUNT];
		float opened = -1f, began = -1f;
		int seen;

		Swarm(long start, int n) {
			this.start = start;
			gap = new Vec3[n];
			turned = new Quaternionf[n];
			last = new Vec3[n];
			left = new Vec3[n];
			lastRot = new Quaternionf[n];
			leftRot = new Quaternionf[n];
			java.util.Arrays.fill(docked, -1f);
		}
	}

	private static final Map<Integer, Swarm> SWARMS = new HashMap<>();
	private static int clock;

	static void clear() {
		SWARMS.clear();
		PLAYERS.clear();
		STANDS.clear();
		usual = null;
		inWorld = false;
	}

	static void tick() {
		clock++;
		SWARMS.values().removeIf(s -> clock - s.seen > 20);
		if (clock % 40 == 0) {
			PLAYERS.values().removeIf(b -> Minecraft.getInstance().level == null || Math.abs(Minecraft.getInstance().level.getGameTime() - b.time) > 40);
		}
	}

	/** After everything of this frame is drawn. */
	static void done() {
		inWorld = false;
	}

	private static float sm(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3 - 2 * x);
	}

	/**
	 * Everything of one suit that is not (yet) worn. {@code who}: whom it flies to, null when they aren't here; {@code l}: their call, null
	 * likewise; {@code giver}: whom it comes off, or null; {@code feet} (null = nothing is left standing), {@code yaw}: where it stood.
	 */
	static void draw(PoseStack pose, MultiBufferSource buffers, ClientLevel level, Vec3 cam, int id, Entity who, MicroRepeaterClient.Live l, SuitFlightClient.Flight f,
			Entity giver, boolean stood, Vec3 feet, float yaw, Predicate<Part> worn, float partial) {
		sort();
		PlatePieces.Paint paint = PlatePieces.of(l != null ? l.suit().id() : f.newest().suitId());
		if (paint == null) {
			return;
		}
		List<PlatePieces.Piece> all = PlatePieces.all;
		MicroRepeaterCall.State st = l == null ? null : l.state();
		long start = st == null ? 0L : st.start();
		Swarm s = SWARMS.get(id);
		if (s == null || st != null && s.start != 0L && s.start != start) {
			s = new Swarm(start, all.size());
			SWARMS.put(id, s);
		}
		s.seen = clock;
		if (giver == null && s.stand == null && feet != null) {
			Vec3 middle = feet.add(0, 1.4, 0);
			for (Body b : STANDS) {
				if (b.at.distanceToSqr(middle) < 1.3 * 1.3 && (s.stand == null || b.at.distanceToSqr(middle) < s.stand.at.distanceToSqr(middle))) {
					s.stand = b;
				}
			}
			if (s.stand == null) {
				s.stand = standing(feet, yaw);
			}
		}
		Body from = giver != null ? bodyOf(giver, partial) : s.stand, to = who == null ? null : bodyOf(who, partial);
		float now = clock + partial;
		if (s.opened < 0f && f != null && f.gone(partial) > 0) {
			s.opened = now;
		}
		Minecraft mc = Minecraft.getInstance();
		boolean own = mc.options.getCameraType().isFirstPerson() && (who == mc.getCameraEntity() || giver != null && giver == mc.getCameraEntity());
		boolean unseen = who instanceof Player p && p.isInvisible(), unseenFrom = giver != null && giver.isInvisible();
		int[] glow = new int[all.size()];
		Quaternionf[] lie = new Quaternionf[COUNT];
		int[] light = new int[COUNT];
		At[] at = new At[all.size()];
		float[] size = new float[all.size()], wide = new float[all.size()];
		boolean[] shutOn = new boolean[all.size()]; // drawn as its share of the worn armour: no seams, and no jump when the real piece takes over
		for (int k = 0; k < all.size(); k++) {
			PlatePieces.Piece piece = all.get(k);
			int i = partOf[k];
			Part p = MicroRepeaterSchedule.PARTS[i];
			boolean arm = piece.part == PlatePieces.RARM || piece.part == PlatePieces.LARM, head = piece.part == PlatePieces.HEAD;
			float lag = TRAIN * (1f - order[k]), q = partial - lag;
			if (st != null && to != null && st.on(p)) {
				if (worn.test(p)) {
					continue;
				}
				// on the body: from wherever it is onto its place, then shut
				float age = Math.max(0f, l.age() - l.timing().arrive(p)), shut = shutAt(l.timing(), p, k);
				float snap = Mth.clamp((age - shut) / SNAP, 0f, 1f), in = sm(age / shut);
				snap *= snap;
				shutOn[k] = snap >= 1f;
				At end = on(to, piece, 1f - snap);
				if (s.last[k] != null && s.left[k] == null) {
					s.left[k] = s.last[k].subtract(end.pos());
					s.leftRot[k] = s.lastRot[k];
				}
				if (unseen || own && head && (snap > .4f || end.pos().distanceToSqr(cam) < 0.5)) {
					continue; // (the view is never shut)
				}
				at[k] = s.left[k] == null ? end : new At(end.pos().add(s.left[k].scale(1f - in)), new Quaternionf(s.leftRot[k]).slerp(end.rot(), in));
				size[k] = to.scale;
				wide[k] = arm && to.slim ? .75f : 1f;
				glow[k] = Math.round(255 * sm((l.age() - l.timing().equipAt(p.slot)) / 3f + 1f));
				light[i] = light[i] != 0 ? light[i] : LevelRenderer.getLightColor(level, BlockPos.containing(who.getPosition(partial).add(0, 1, 0)));
				continue;
			}
			float since = f == null ? 0f : f.since(i, partial) - lag;
			if (since <= 0f) { // still in its place on the suit
				if (from == null || !stood && giver == null) {
					continue;
				}
				at[k] = on(from, piece, 0f);
				shutOn[k] = true;
				if (f != null) {
					s.gap[k] = at[k].pos().subtract(f.flown(i, q));
					s.turned[k] = at[k].rot();
				}
				size[k] = from.scale;
				wide[k] = arm && from.slim ? .75f : 1f;
				glow[k] = Math.round(255 * (s.opened < 0f ? 1f : 1f - sm((now - s.opened) / 6f)));
				light[i] = light[i] != 0 ? light[i] : LevelRenderer.getLightColor(level, BlockPos.containing(from.at.subtract(0, 0.4, 0)));
				s.last[k] = at[k].pos();
				s.lastRot[k] = at[k].rot();
				if (unseenFrom || own && head && giver == mc.getCameraEntity()) {
					at[k] = null;
				}
				continue;
			}
			if (f == null || f.landed(i) && st == null) {
				continue;
			}
			Vec3 lane = f.flown(i, q);
			if (lie[i] == null) {
				lie[i] = SuitFlightClient.lie(f, i, partial, f.newest().yaw());
				light[i] = LevelRenderer.getLightColor(level, BlockPos.containing(f.flown(i, partial)));
			}
			float away = s.gap[k] == null ? 1f : sm((since - LIFT + 1f) / 13f);
			Vector3f c = loose[k];
			Vec3 pos = lane.add(c.x, c.y + 0.03 * Mth.sin((now + k * 5) * 0.3f), c.z);
			Quaternionf rot = new Quaternionf(lie[i]).rotateAxis((k % 2 == 0 ? 0.11f : -0.09f) * (now + k * 7), axis(piece));
			if (away < 1f) {
				Vector3f n = s.turned[k].transform(new Vector3f(piece.hover[0], piece.hover[1], piece.hover[2]).normalize(OFF * sm(since / LIFT)));
				pos = lane.add(s.gap[k]).add(n.x, n.y, n.z).lerp(pos, away);
				rot = new Quaternionf(s.turned[k]).slerp(rot, away);
			}
			size[k] = 0.9375f;
			wide[k] = 1f;
			if (to != null && (f.docking(i) || f.landed(i))) {
				if (s.docked[i] < 0f) {
					s.docked[i] = now;
				}
				// it comes after somebody who has moved on since: what it still had to go stays, from where they are drawn now
				float ease = sm((now - s.docked[i]) / 4f);
				At end = on(to, piece, 1f);
				Vec3 there = who.getPosition(partial).add(pos.subtract(f.wearer(q)));
				double d = there.distanceTo(end.pos());
				float carry = ease * (1f - sm((float) (d - 2) / 4f)), near = ease * (1f - sm((float) d / 3f)), home = ease * (1f - sm((float) (d - 0.4) / 1.6f));
				pos = pos.lerp(there, carry).lerp(end.pos(), home);
				rot.slerp(end.rot(), near);
				size[k] = Mth.lerp(near, size[k], to.scale);
				wide[k] = arm && to.slim ? Mth.lerp(near, 1f, .75f) : 1f;
			}
			s.last[k] = pos;
			s.lastRot[k] = rot;
			double d = pos.distanceToSqr(cam);
			if (d > 160 * 160 || own && d < (head ? 0.8 * 0.8 : 0.35 * 0.35)) {
				continue;
			}
			at[k] = new At(pos, rot);
		}
		boolean hollow = giver == null && s.opened >= 0f; // (an empty suit standing open: the insides of its plates are to be seen)
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(paint.texture));
		for (int k = 0; k < all.size(); k++) {
			PlatePieces.Piece piece = all.get(k);
			if (at[k] != null && !shutOn[k]) {
				boolean edges = at[k].pos().distanceToSqr(cam) < 20 * 20;
				mesh(out, pose.last(), cam, piece.mesh, 0, 1, edges ? piece.quads : piece.faces, at[k], size[k], wide[k], light[partOf[k]], 255, false);
			} else if (at[k] != null && hollow) {
				mesh(out, pose.last(), cam, piece.mesh, 1, 2, piece.faces, at[k], size[k], wide[k], light[partOf[k]], 255, false);
			}
		}
		out = buffers.getBuffer(RenderType.armorCutoutNoCull(paint.whole));
		boolean lamps = false;
		for (int k = 0; k < all.size(); k++) {
			if (at[k] != null && shutOn[k]) {
				mesh(out, pose.last(), cam, all.get(k).shut, 0, 1, all.get(k).shutQuads, at[k], size[k], wide[k], light[partOf[k]], 255, false);
				lamps |= paint.lit && glow[k] > 2;
			}
		}
		if (lamps) { // its lights go out as it opens, and come on once a piece of armour is whole
			out = buffers.getBuffer(com.projecthero.mod.client.symbiote.SymbioteFxTypes.glow(paint.wholeLights));
			for (int k = 0; k < all.size(); k++) {
				if (at[k] != null && shutOn[k] && glow[k] > 2) {
					mesh(out, pose.last(), cam, all.get(k).shut, 0, 1, all.get(k).shutQuads, at[k], size[k], wide[k], LightTexture.FULL_BRIGHT, glow[k], true);
				}
			}
		}
		int top = PlatePieces.crown;
		if (paint.dome && at[top] != null) {
			boolean lay = giver == null && st != null && (st.kind() == MicroRepeaterSchedule.KIND_SENTRY || st.kind() == MicroRepeaterSchedule.KIND_LENT);
			glass(buffers, pose.last(), cam, paint, s, at[top], size[top], wide[top], light[partOf[top]], lay, yaw, now);
		}
	}

	/** The Mk IV's glass goes with the top of its helmet. One that stood about had it lying in front: it lifts on before anything leaves. */
	private static void glass(MultiBufferSource buffers, PoseStack.Pose ps, Vec3 cam, PlatePieces.Paint paint, Swarm s, At at, float size, float wide, int light, boolean lay, float yaw, float now) {
		if (s.began < 0f) {
			s.began = now;
		}
		float off = lay ? 1f - sm((now - s.began) / 9f) : 0f;
		At here = off <= 0f ? at : new At(at.pos().add(Vec3.directionFromRotation(0f, yaw).scale(0.9 * off)).subtract(0, 1.45 * off, 0), at.rot());
		mesh(buffers.getBuffer(RenderType.entityTranslucent(paint.whole)), ps, cam, PlatePieces.glass, 0, 1, PlatePieces.GLASS, here, size, wide, light, 255, false);
	}

	private static Vector3f axis(PlatePieces.Piece k) {
		return new Vector3f(k.axis[0], k.axis[1], k.axis[2]).normalize();
	}

	private static final Vector3f V = new Vector3f();
	private static final float[] X = new float[4], Y = new float[4], Z = new float[4];

	/** Every {@code step}th quad of {@code m}, from {@code first} to before {@code n}. {@code both}: either way round, for a pass that leaves out the far sides. */
	private static void mesh(VertexConsumer out, PoseStack.Pose ps, Vec3 cam, float[] m, int first, int step, int n, At at, float size, float wide, int light, int shade, boolean both) {
		float x = (float) (at.pos().x - cam.x), y = (float) (at.pos().y - cam.y), z = (float) (at.pos().z - cam.z), s = size * PX;
		int col = 0xFF000000 | shade * 0x010101;
		for (int q = first; q < n; q += step) {
			int o = q * PlatePieces.QUAD;
			for (int i = 0; i < 4; i++) {
				at.rot().transform(V.set(-m[o + i * 3] * wide, -m[o + i * 3 + 1], m[o + i * 3 + 2]));
				X[i] = x + V.x * s;
				Y[i] = y + V.y * s;
				Z[i] = z + V.z * s;
			}
			at.rot().transform(V.set(-m[o + 12], -m[o + 13], m[o + 14]));
			for (int j = 0; j < (both ? 8 : 4); j++) {
				int i = j < 4 ? j : 7 - j;
				out.addVertex(ps, X[i], Y[i], Z[i]).setColor(col).setUv(i == 1 || i == 2 ? m[o + 17] : m[o + 15], i >= 2 ? m[o + 18] : m[o + 16])
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps, V.x, V.y, V.z);
			}
		}
	}

	/** Is a plate of the Mk XVI on {@code p}, coming or going? (Then their clothes lie flat under it.) */
	public static boolean touches(Player p) {
		MicroRepeaterCall.State st = MicroRepeaterCall.shown(p);
		if (st != null && MicroRepeaterSchedule.plates(st.suitId())) {
			for (Part part : MicroRepeaterSchedule.PARTS) {
				if (st.on(part)) {
					return true;
				}
			}
		}
		MicroRepeaterClient.Live off = LentPartsClient.leaving(p);
		return off != null && MicroRepeaterSchedule.plates(off.suit().id()) && LentPartsClient.heldAny(p);
	}

}
