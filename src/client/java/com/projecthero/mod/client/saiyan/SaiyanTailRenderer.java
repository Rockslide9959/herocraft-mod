package com.projecthero.mod.client.saiyan;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.render.SpringTail;
import com.projecthero.mod.client.render.TubeMesh;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanLook;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.3 (user: "Give Saiyans a brown monkey tail that changes colour when they transform"): a furry monkey tail on every
 * Saiyan, for every viewer.
 *
 * <p>v0.17.3 rework (user: "For the Saiyan tail please make it smooth and round like Spider-Monkey's tail and give it the same
 * reaction rules please"): the tail is now Spidermonkey's spring chain ({@link SpringTail}, shared code) -- 7 links in world space,
 * ticked on the client for every Saiyan in view, the same idle / walk rest shapes (low out behind, curling up into a hook; trailing
 * and swaying with the walk cycle when he moves, a slow idle sway standing), the same lag and swing when he turns or moves, loose and
 * streaming behind him when he falls fast, glides or flies, kept behind his back and legs and out of blocks. Crouching leans the root
 * with the body (Spidermonkey's rule; the old waist wrap is gone). Drawn as a smooth round tube ({@link TubeMesh}: a curve through
 * the links, 10-sided rings with real normals, a rounded tip) that tapers from the lower back to a slightly fuller fluffy tip,
 * with a soft fur mottle in its colours.
 *
 * <p>The colour follows the form, eased over about a second ({@link SaiyanLook#tailColor}): brown in Base, then each form's own (Kaioken leaves it
 * alone, v0.18.2); a transformed tail glows (light 13+). Drawn from {@code SaiyanLayer} (never in first person), in the model's space,
 * for the wide and slim models alike (their bodies are the same). The per-player state is client-only vectors and floats keyed by
 * UUID (no world or entity is held), pruned each tick and dropped on disconnect.
 *
 * <p>v0.18.3 (user: "if u want the saiyan tail to wrap around your waist"): the Saiyan Look menu (N) can wrap it -- the same round,
 * furry, form-coloured tube coiled once round the waist like a belt, on the torso bone ({@link #wrapPoints}). Wrapping and unwrapping
 * blend over about 0.4 s; the spring chain keeps ticking underneath, so it comes loose from wherever it would be. A Great Ape always
 * has it loose.
 */
public final class SaiyanTailRenderer {
	private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath("projecthero", "textures/entity/saiyan/white.png");
	public static final int SEGMENTS = 7;
	/** Link lengths in model pixels, base to tip: Spidermonkey's, x0.9 (about 17 px of tail). */
	private static final float[] LEN = { 2.97f, 2.88f, 2.7f, 2.52f, 2.25f, 1.98f, 1.71f };
	/** The root on the body bone (pixels): the lower back, belt height, on the back face. */
	private static final float ROOT_Y = 10.6f, ROOT_Z = 2.0f;
	/** v0.17.5: under a worn backpack the tail roots just below the bag's bottom edge (y 10) instead. */
	private static final float ROOT_Y_UNDER_BAG = 11.6f;
	/** No link nearer his front than this (pixels, model z): the back face (z 2) plus the tube's radius. */
	private static final float BEHIND = 3.1f;
	/** Tube radius (pixels): at the root, the thinnest point (just before the tip) and the fluffy tip. */
	private static final float R_ROOT = 1.1f, R_NECK = 0.6f, R_TIP = 0.82f;
	private static final class State {
		final SpringTail tail = new SpringTail(LEN);
		/** The eased colour (r, g, b) and the age it was last eased at. */
		final float[] col = new float[4];
		boolean colInit;
		/** v0.18.3: 0 = loose .. 1 = wrapped round the waist, eased each tick (and last tick's, for the partial tick). */
		float wrap, wrapO;
		boolean wrapInit;
		/** v0.18.7: the idle-pose cycle and the airborne wind ({@link SaiyanTailPoses}). */
		SaiyanTailPoses.Cycle cycle;
	}

	private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();
	/** Only for the rest shape (its link lengths), never ticked. */
	private static final SpringTail SHAPE = new SpringTail(LEN);

	private SaiyanTailRenderer() {
	}

	public static void reset() {
		STATES.clear();
	}

	/** The colour the tail is heading for. */
	public static int targetColour(Player p) {
		// v0.18.2 (user): "kaioken shouldnt make the players tail red" -- only the aura and the body glow go red; the tail keeps the form's colour
		Integer scene = com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.tailColour(p); // v0.18.5: the crystal shell, the flashes of blue
		return scene != null ? scene : SaiyanFx.look(p).tailColor;
	}

	public static boolean shows(Player p) {
		return Saiyan.hasTail(p) && !p.isInvisible() && !p.isSpectator();
	}

	// ---------------------------------------------------------------- the tick

	/** Every client tick: each Saiyan's tail in view steps, everyone else's state is dropped. */
	public static void tick(Minecraft mc) {
		if (mc.level == null) {
			if (!STATES.isEmpty()) {
				STATES.clear();
			}
			return;
		}
		for (AbstractClientPlayer p : mc.level.players()) {
			if (shows(p)) {
				tick(p);
			}
		}
		if (!STATES.isEmpty()) {
			STATES.keySet().removeIf(id -> {
				Player p = mc.level.getPlayerByUUID(id);
				return p == null || !shows(p);
			});
		}
	}

	private static void tick(AbstractClientPlayer p) {
		State st = STATES.computeIfAbsent(p.getUUID(), id -> new State());
		// v0.18.3: wrapping and unwrapping take about 0.4 s; one seen for the first time is drawn as chosen at once
		float wrapTarget = wrapWanted(p) ? 1f : 0f;
		if (!st.wrapInit) {
			st.wrap = st.wrapO = wrapTarget;
			st.wrapInit = true;
		}
		st.wrapO = st.wrap;
		st.wrap = wrapTarget > st.wrap ? Math.min(wrapTarget, st.wrap + WRAP_STEP) : Math.max(wrapTarget, st.wrap - WRAP_STEP);
		float yaw = p.yBodyRot;
		Vec3 base = SpringTail.base(p, 1f);
		Vec3 rm = SpringTail.rootModel(p, rootY(p), ROOT_Z);
		float walk = SpringTail.walk(p);
		float phase = SpringTail.phase(p);
		float age = p.tickCount;
		if (st.cycle == null) {
			st.cycle = new SaiyanTailPoses.Cycle(p.getUUID());
		}
		SaiyanTailPoses.Cycle cy = st.cycle;
		boolean riding = p.isPassenger();
		cy.tick(riding);
		if (filmPose >= 0) {
			cy.pin(filmPose);
		}
		// v0.18.7: the chain runs in the body's own frame: leaned into a flight, laid out swimming (vanilla's swim rotation and shift),
		// so the keep rules hold it clear of the legs and back in those poses too
		boolean flying = Saiyan.isFlying(p) && !riding;
		float pitch = flying ? com.projecthero.mod.client.FlightPoseHelper.lean(p, 1f) : 0f;
		float swim = p.getSwimAmount(1f);
		st.tail.offY = 0f;
		st.tail.offZ = 0f;
		if (swim > 0f && !p.isFallFlying()) {
			pitch += swim * (p.isInWater() ? 90f + p.getXRot() : 90f);
			if (p.isVisuallySwimming()) {
				st.tail.offY = -1f;
				st.tail.offZ = 0.3f;
			}
		}
		st.tail.pitch = pitch;
		// the wind: travel this tick (from the position, so other players' tails work too), smoothed; airborne only
		Vec3 v = new Vec3(p.getX() - p.xo, p.getY() - p.yo, p.getZ() - p.zo);
		if (v.lengthSqr() > 25.0) {
			v = Vec3.ZERO; // a teleport
		}
		cy.vel = cy.vel.lerp(v, 0.35);
		double speed = cy.vel.length();
		float windTarget;
		if (riding || p.onGround() && !flying) {
			windTarget = 0f;
		} else if (flying || p.isFallFlying()) {
			windTarget = smooth((float) (speed - 0.12) / 0.5f); // hovering = the idle set; slow flight part-trailing; fast = trailing
		} else if (p.isInWater()) {
			windTarget = smooth((float) (speed - 0.06) / 0.22f);
		} else {
			windTarget = smooth((float) (speed - 0.45) / 0.6f); // falling fast streams it out
		}
		cy.wind += (windTarget - cy.wind) * 0.2f;
		float windW = cy.wind;
		float fast = smooth((float) (speed - 0.4) / 1.2f);
		Vec3 wind = null;
		if (windW > 0.001f && speed > 1e-4) {
			Vec3 m0 = st.tail.model(p, base, yaw, base), m1 = st.tail.model(p, base, yaw, base.subtract(cy.vel.normalize()));
			wind = m1.subtract(m0).normalize();
		}
		final Vec3 fw = wind;
		float sprint = p.isSprinting() && !flying ? 1f : 0f;
		float hurt = p.hurtTime > 0 ? p.hurtTime / 10f : 0f;
		float spring = Mth.lerp(windW, 0.32f, 0.24f);
		spring = Mth.lerp(hurt, spring, 0.5f);
		boolean airborneLegs = flying || swim > 0f;
		st.tail.tick(p, yaw, base, rm, SaiyanTailPoses.POSES[cy.cur].dirs(), flying, false, spring,
				(i, parentModel) -> SaiyanTailPoses.dir(cy, i, SEGMENTS, age, walk, phase, sprint, hurt, fw, windW, fast),
				(i, m) -> {
					Vec3 k = airborneLegs ? keepOffLegs(m) : SpringTail.keepBehind(m, BEHIND);
					Vec3 off = keepOffBag(p, k == null ? m : k);
					return off != null ? off : k;
				});
	}

	/** v0.18.7 film harness: blend to and hold idle pose i (0..4), or -1 for the normal cycle. Client-only, never set in play. */
	public static int filmPose = -1;

	/**
	 * v0.18.7: flying or swimming the legs swing a little in the flight feel, so the tail keeps a wider margin behind them, growing
	 * toward the feet (the back stays {@link #BEHIND}).
	 */
	private static Vec3 keepOffLegs(Vec3 m) {
		float behind = BEHIND + Math.max(0f, (float) m.y - 12f) * 0.22f;
		if (m.z < behind && m.y > -4 && m.y < 26 && Math.abs(m.x) < 6.5) {
			return new Vec3(m.x, m.y, behind);
		}
		return null;
	}

	/** v0.17.5: the root's height on the back (px): lower under a worn backpack. */
	private static float rootY(Player p) {
		return com.projecthero.mod.client.backpack.BackpackLayer.worn(p) != null ? ROOT_Y_UNDER_BAG : ROOT_Y;
	}

	/**
	 * v0.17.5: keeps a link out of a worn backpack: any link level with the bag (above its bottom edge, plus the tube's radius) is held
	 * outside the bag's outer face ({@code BackpackLayer.outerZ}). {@code m} is in model space; the bag is on the body bone, which
	 * leans 0.5 rad about the neck (y 3.2 when crouching), so the test runs in the body's frame. Null = no change.
	 */
	private static Vec3 keepOffBag(Player p, Vec3 m) {
		float outer = com.projecthero.mod.client.backpack.BackpackLayer.outerZ(p);
		if (outer <= 0f || Math.abs(m.x) > 6.5) {
			return null;
		}
		boolean crouch = p.isCrouching();
		double c = crouch ? Mth.cos(0.5f) : 1.0, s = crouch ? Mth.sin(0.5f) : 0.0, pivot = crouch ? 3.2 : 0.0;
		double yy = m.y - pivot;
		double y = yy * c + m.z * s;
		double z = -yy * s + m.z * c;
		double front = outer + R_ROOT;
		if (y < -3.0 || y > 10.0 + R_ROOT + 0.3 || z >= front) {
			return null;
		}
		z = front;
		return new Vec3(m.x, pivot + y * c - z * s, y * s + z * c);
	}

	// ---------------------------------------------------------------- drawing

	/** Tube radius (pixels) at {@code t} (0 = root .. 1 = tip): tapering, then filling out into the fluffy tip. */
	static float radius(float t) {
		if (t < 0.78f) {
			float k = t / 0.78f;
			k = k * k * (3f - 2f * k);
			return Mth.lerp(k, R_ROOT, R_NECK);
		}
		float k = (t - 0.78f) / 0.22f;
		return Mth.lerp(Mth.sin(k * Mth.HALF_PI), R_NECK, R_TIP);
	}

	/** From SaiyanLayer. */
	public static void render(PoseStack pose, MultiBufferSource buffers, int light, Player player, PlayerModel<?> model, float partial,
			float age) {
		if (!shows(player) || !model.body.visible) {
			return;
		}
		State st = STATES.computeIfAbsent(player.getUUID(), k -> new State());
		int target = targetColour(player);
		float[] e = st.col;
		float tr = ((target >> 16) & 255) / 255f, tg = ((target >> 8) & 255) / 255f, tb = (target & 255) / 255f;
		if (!st.colInit) {
			e[0] = tr;
			e[1] = tg;
			e[2] = tb;
			e[3] = age;
			st.colInit = true;
		}
		float dt = Mth.clamp(age - e[3], 0f, 10f);
		e[3] = age;
		float kc = 1f - (float) Math.pow(0.9, dt); // ~1 s to settle
		e[0] += (tr - e[0]) * kc;
		e[1] += (tg - e[1]) * kc;
		e[2] += (tb - e[2]) * kc;
		boolean glows = target != SaiyanLook.BASE.tailColor;
		int lit = glows ? LightTexture.pack(Math.max(LightTexture.block(light), 13), Math.max(LightTexture.sky(light), 13)) : light;

		// the root on the body bone (it leans and drops with the crouch), then the simulated links in this render's model space;
		// a pose the chain does not know (a leaning flight, a spin) keeps the links, moved onto the drawn root
		ModelPart body = model.body;
		Matrix4f bone = new Matrix4f().translate(body.x / 16f, body.y / 16f, body.z / 16f).rotateZYX(body.zRot, body.yRot, body.xRot);
		Vector3f root = bone.transformPosition(new Vector3f(0, rootY(player) / 16f, ROOT_Z / 16f));
		Vector3f[] pts = new Vector3f[SEGMENTS + 1];
		if (!st.tail.modelPoints(pose, root, partial, pts, 1.5f, true)) {
			// not in the level (the inventory screen) or not ticked yet: the idle curl
			SHAPE.restPoints(root, SpringTail.MONKEY_IDLE, pts);
		}
		float cr = e[0], cg = e[1], cb = e[2];
		PoseStack.Pose last = pose.last();
		// v0.18.3: wrapped round the waist (or on the way there): the belt path on the body bone, blended from the loose chain
		float w = Mth.lerp(partial, st.wrapO, st.wrap);
		w = w * w * (3f - 2f * w);
		int sub = 4;
		if (w > 0.001f) {
			Vector3f[] belt = wrapPoints(player, bone);
			if (w < 0.999f) {
				Vector3f[] loose = resample(TubeMesh.curve(pts, 6), belt.length);
				for (int i = 0; i < belt.length; i++) {
					belt[i] = loose[i].lerp(belt[i], w);
				}
			}
			pts = belt;
			sub = 2;
		}
		final float wf = w;
		// smooth and round; the fur is a soft mottle in the vertex colours (fixed per spot, so it never flickers), the tip tuft lighter.
		// (A translucent fur shell was tried: against the sky it read as a grey outline, not fur.)
		TubeMesh.draw(last, buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), pts, sub, 10, 0.6f / 16f,
				t -> Mth.lerp(wf, radius(t), wrapRadius(t)) / 16f,
				(t, side) -> argb(255, cr, cg, cb, 0.92f + 0.16f * tuft(t) + fur(t, side)), lit);
	}

	// ---------------------------------------------------------------- v0.18.3: wrapped round the waist

	/** Wrapping or unwrapping fully takes 1 / this many ticks. */
	private static final float WRAP_STEP = 0.125f;
	/** The torso box (pixels): half its width and half its depth. */
	private static final float HALF_X = 4f, HALF_Z = 2f;
	/** The belt's height on the torso (pixels, down from the neck): the first turn, and how far lower the overlapping second pass runs. */
	private static final float BELT_Y = 10.0f, BELT_Y_UNDER_BAG = 10.9f, BELT_DROP = 1.15f; // v0.18.7: = SECOND_DROP (was 0.7)
	/** Where the surface the belt rests on is, out from the torso (pixels): the skin's outer layer (outfits); worn leggings; a worn chestplate. */
	private static final float GAP_SKIN = 0.25f, GAP_LEGS = 0.5f, GAP_CHEST = 1.0f;
	/**
	 * v0.18.7 (user: "make the saiyan tail wrap closer to the players body please, theres like gaps between the tail and the body"): how
	 * much of the tube's radius stands proud of that surface. The rest sinks into the torso box, where it can't be seen, so the belt
	 * reads as pulled tight against the body (it used to float its whole radius plus 0.1 px out, and the second pass 1.3 px further).
	 */
	private static final float PROUD = 0.7f;
	/** The second pass: this much further out than the first (pixels) and this much lower, so it lies beside it, not stacked on it. */
	private static final float SECOND_OUT = 0.35f, SECOND_DROP = 1.15f;
	/** Tube radius when wrapped (pixels): even like a belt, thinning a little to the tucked tip. */
	private static final float RW_ROOT = 0.85f, RW_NECK = 0.68f, RW_TIP = 0.76f; // v0.18.7: thinner (was 1.0, 0.74, 0.8)
	/** Points on the belt path, the root included, and how far (pixels) the second pass runs on past the root before the tip tucks. */
	private static final int WRAP_POINTS = 30;
	private static final float WRAP_EXTRA = 3.5f;

	/** Drawn wrapped: the player's choice, but never as a Great Ape (a different body; the tail comes loose and rewraps after). */
	private static boolean wrapWanted(Player p) {
		return SaiyanLookScreen.tailWrapped(p) && !SaiyanFx.form(p).ape();
	}

	/** Even like a belt, a little thinner to the tucked tip, which fills out into its tuft. */
	static float wrapRadius(float t) {
		if (t < 0.85f) {
			float k = t / 0.85f;
			k = k * k * (3f - 2f * k);
			return Mth.lerp(k, RW_ROOT, RW_NECK);
		}
		return Mth.lerp(Mth.sin((t - 0.85f) / 0.15f * Mth.HALF_PI), RW_NECK, RW_TIP);
	}

	/**
	 * The wrapped tail in this render's model space (blocks): out of the lower back at the root, once round the torso on a belt path
	 * ({@link #loop}) a gap clear of its front and back, the second pass over the root a tube's width further out and a little lower,
	 * then the tip tucked in under the first turn. Built on the body bone, so it leans, twists and drops with the torso in every pose
	 * (crouch, flight, the Kamehameha). The same for wide and slim skins (their torsos match). Clearance grows over worn leggings and a
	 * chestplate.
	 */
	static Vector3f[] wrapPoints(Player p, Matrix4f bone) {
		float gap = GAP_SKIN;
		if (!p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty()) {
			gap += GAP_CHEST;
		} else if (!p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS).isEmpty()) {
			gap += GAP_LEGS;
		}
		float d0 = PROUD * RW_ROOT + gap;
		float[][] first = loop(d0), second = loop(d0 + SECOND_OUT), tucked = loop(d0 - 0.4f);
		float perimeter0 = first[2][first[2].length - 1];
		float total = perimeter0 + WRAP_EXTRA;
		Vector3f[] out = new Vector3f[WRAP_POINTS];
		float rootY = rootY(p);
		// under a worn backpack (its bottom edge at y 10) the belt sits a little lower, below the bag
		float beltY = rootY > ROOT_Y ? BELT_Y_UNDER_BAG : BELT_Y;
		out[0] = bone.transformPosition(new Vector3f(0f, rootY / 16f, (HALF_Z - 0.2f) / 16f));
		float[] a = new float[2], b = new float[2];
		for (int i = 1; i < WRAP_POINTS; i++) {
			float s = total * (i - 1) / (WRAP_POINTS - 2);
			float f = s / perimeter0; // by fraction of the way round, so the second pass lines up over the first
			// out to the side of the root, then round; from 70% of the way the path eases outward onto the second pass
			float out2 = smooth((f - 0.7f) / 0.25f);
			at(first, f, a);
			at(second, f, b);
			float x = Mth.lerp(out2, a[0], b[0]), z = Mth.lerp(out2, a[1], b[1]);
			float y = Mth.lerp(Math.min(1f, f), beltY, beltY + BELT_DROP);
			if (i == 1) {
				y = Mth.lerp(0.5f, rootY, beltY); // the first point leaves the root gently
			}
			// the tip: over the last 2.5 px it slips back in, under the first turn
			float tip = smooth((s - (total - 2.5f)) / 2.5f);
			at(tucked, f, a);
			x = Mth.lerp(tip, x, a[0]);
			z = Mth.lerp(tip, z, a[1]);
			y = Mth.lerp(tip, y, beltY - 0.15f);
			out[i] = bone.transformPosition(new Vector3f(x / 16f, y / 16f, z / 16f));
		}
		return out;
	}

	private static float smooth(float k) {
		k = Mth.clamp(k, 0f, 1f);
		return k * k * (3f - 2f * k);
	}

	/** Belt side offset (pixels): along the sides the tube runs just outside the torso, inside the arms, which hide it. */
	private static final float SIDE = 0.25f;

	/**
	 * The belt's outline {x[], z[], arc length so far[]}, starting at the middle of the back (+z) and going round towards +x: {@code d}
	 * clear of the back and front faces, {@link #SIDE} clear of the sides, with quarter-ellipse corners that turn in before the arms
	 * (centred 0.6 d in from each edge), so no corner bulges out in front of or behind an arm.
	 */
	private static float[][] loop(float d) {
		float cx = 0.6f * d, rx = cx + SIDE, ex = HALF_X - cx;
		int arc = 8;
		int n = 4 * (arc + 1) + 2; // the back middle, four corners, the back middle again
		float[] xs = new float[n], zs = new float[n], acc = new float[n];
		int k = 0;
		// four corners in order (back right, front right, front left, back left), the straight runs joining them
		float[][] corners = { { ex, HALF_Z, Mth.HALF_PI, 0f }, { ex, -HALF_Z, 0f, -Mth.HALF_PI }, { -ex, -HALF_Z, -Mth.HALF_PI, -Mth.PI },
				{ -ex, HALF_Z, Mth.PI, Mth.HALF_PI } };
		xs[k] = 0f;
		zs[k++] = HALF_Z + d;
		for (float[] c : corners) {
			for (int j = 0; j <= arc; j++) {
				float t = Mth.lerp(j / (float) arc, c[2], c[3]);
				xs[k] = c[0] + rx * Mth.cos(t);
				zs[k++] = c[1] + d * Mth.sin(t);
			}
		}
		xs[k] = 0f;
		zs[k] = HALF_Z + d;
		for (int i = 1; i < n; i++) {
			acc[i] = acc[i - 1] + (float) Math.hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1]);
		}
		return new float[][] { xs, zs, acc };
	}

	/** The point {@code f} of the way round {@code loop} (wrapping past 1): {x, z}. */
	private static void at(float[][] loop, float f, float[] xz) {
		float[] acc = loop[2];
		float per = acc[acc.length - 1];
		float s = ((f * per) % per + per) % per;
		int j = 1;
		while (j < acc.length - 1 && acc[j] < s) {
			j++;
		}
		float seg = acc[j] - acc[j - 1];
		float k = seg <= 1e-6f ? 0f : (s - acc[j - 1]) / seg;
		xz[0] = Mth.lerp(k, loop[0][j - 1], loop[0][j]);
		xz[1] = Mth.lerp(k, loop[1][j - 1], loop[1][j]);
	}

	/** {@code n} points spaced evenly along the polyline {@code line}. */
	private static Vector3f[] resample(Vector3f[] line, int n) {
		float[] acc = new float[line.length];
		for (int i = 1; i < line.length; i++) {
			acc[i] = acc[i - 1] + line[i].distance(line[i - 1]);
		}
		float total = acc[line.length - 1];
		Vector3f[] out = new Vector3f[n];
		int j = 1;
		for (int i = 0; i < n; i++) {
			float s = total * i / (n - 1);
			while (j < line.length - 1 && acc[j] < s) {
				j++;
			}
			float seg = acc[j] - acc[j - 1];
			float k = seg <= 1e-6f ? 0f : (s - acc[j - 1]) / seg;
			out[i] = new Vector3f(line[j - 1]).lerp(line[j], Mth.clamp(k, 0f, 1f));
		}
		return out;
	}

	/** 0 along the tail, rising to 1 over the tip. */
	private static float tuft(float t) {
		return Mth.clamp((t - 0.78f) / 0.22f, 0f, 1f);
	}

	/** A gentle fixed mottle (+-0.06) for a vertex at {@code t} along the tail, {@code side} round it. */
	private static float fur(float t, float side) {
		int h = Math.round(t * 64f) * 73856093 ^ Math.round(side * 10f) % 10 * 19349663;
		h ^= h >>> 13;
		h *= 0x5bd1e995;
		h ^= h >>> 15;
		return ((h & 1023) / 1023f - 0.5f) * 0.12f;
	}

	private static int argb(int a, float r, float g, float b, float shade) {
		int ri = Mth.clamp((int) (r * shade * 255f), 0, 255);
		int gi = Mth.clamp((int) (g * shade * 255f), 0, 255);
		int bi = Mth.clamp((int) (b * shade * 255f), 0, 255);
		return a << 24 | ri << 16 | gi << 8 | bi;
	}
}
