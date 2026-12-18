package com.projecthero.mod.client.gambit;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.moonknight.MoonKnightCapeLayer;
import com.projecthero.mod.gambit.item.GambitSuitItem;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 (suit v2) the parts of Gambit's suit that stand off the body. The flat suit is the user's PlanetMinecraft pick
 * ("Gambit | MCU" by outofspace2, https://www.planetminecraft.com/skin/gambit-mcu/), drawn by {@code QuirkCostume} as a layer over
 * the wearer's OWN skin; this layer adds:
 * <ul>
 *   <li><b>the cowl</b> (helmet): the skin's navy cowl as a shell just outside the hat layer, open over the face and the brow, so the
 *       wearer's face and hair show (the face, ears, eyes and the skin's own hair are gone);</li>
 *   <li><b>the collar and lapels</b> (chest): a turned stand collar round the neck and two wide lapels on the open front;</li>
 *   <li><b>the cuffs</b> (chest): a leather cuff above each glove, also on the first-person arm (the only thing drawn there);</li>
 *   <li><b>the skirt</b> (chest): two long cloth panels from the waist to just above the ankles, each wrapping from the open front
 *       round the hip to the back, where they part (the split tails).</li>
 * </ul>
 *
 * <p><b>How the skirt moves</b> (the cloth idea of Arthur's waist cloth, {@code ArthurWaistClothLayer}): each panel is a damped
 * double pendulum per player (real frame time, 1/120 s steps), the upper half and a looser hem pulled after it, driven by the wind of
 * his movement (walking it trails, sprinting it streams back), swung by turning, lifted while falling, with a breath of wind and a
 * flutter that grows with speed; the two back tails get their own phase so they part and sway apart. Each panel is drawn as a curved
 * strip of columns marched down row by row; a row that would go into a posed leg (or a hanging arm) slides along that limb's face
 * instead and the rows below hang on from there -- so a leg swinging forward carries the front flap, a horizontal thigh (sitting,
 * riding) lays the cloth over it to the knee, and crouching, sprinting and swimming never cut through the legs.
 *
 * <p>Texture: {@code scratchpad/gambit/make_gambit_suit_v2.js} (coat.png; the boxes' texOffs and the panels' UV are its layout).
 */
public class GambitSuitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/gambit/coat.png");
	private static final float TEX = 64f;

	/** Body-local height of the skirt's top edge (the waist), its length to the hem, and its rows (model pixels). */
	private static final float ANCHOR_Y = 11.4f, LENGTH = 10.6f;
	private static final int ROWS = 12;
	/** His right panel's top edge, (x, z) from the open front round the hip to the back split; the left panel mirrors it. */
	private static final float[][] RIGHT = { { -1.75f, -2.62f }, { -3.0f, -2.68f }, { -3.95f, -2.35f }, { -4.42f, -1.3f }, { -4.5f, 0f },
			{ -4.42f, 1.3f }, { -3.95f, 2.35f }, { -3.0f, 2.68f }, { -1.7f, 2.72f }, { -0.4f, 2.74f } };
	/** The panels' texture rects in coat.png units (u0, v0, u1, v1). */
	private static final float[] RIGHT_UV = { 0f, 0f, 13f, 11f }, LEFT_UV = { 14f, 0f, 27f, 11f };
	/** How far the cloth keeps off a limb (model pixels, beyond the trouser / sleeve layer). */
	private static final float GAP = 0.32f;
	private static final float STEP = 1f / 120f;

	private static ModelPart cowl, collar;
	/** [wide, slim] */
	private static final ModelPart[] RIGHT_CUFF = new ModelPart[2], LEFT_CUFF = new ModelPart[2];

	/** Per player: the two panels' simulations. Client-only (cleared on disconnect, {@link #clearAll}). */
	private static final Map<UUID, Sim> SIMS = new ConcurrentHashMap<>();

	public GambitSuitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	public static void clearAll() {
		SIMS.clear();
	}

	private static CubeListBuilder box(int u, int v, double x, double y, double z, int w, int h, int d, CubeDeformation def) {
		return CubeListBuilder.create().texOffs(u, v).addBox((float) x, (float) y, (float) z, w, h, d, def);
	}

	private static PartPose at(double x, double y, double z, double xr, double yr, double zr) {
		return PartPose.offsetAndRotation((float) x, (float) y, (float) z, (float) xr, (float) yr, (float) zr);
	}

	private static void bake() {
		if (cowl != null) {
			return;
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// the cowl: just outside the hat layer (0.5), so it sits over the wearer's hair
		root.addOrReplaceChild("cowl", box(0, 16, -4, -8, -4, 8, 8, 8, new CubeDeformation(0.62f)), PartPose.ZERO);
		PartDefinition c = root.addOrReplaceChild("collar", CubeListBuilder.create(), PartPose.ZERO);
		c.addOrReplaceChild("back", box(32, 16, -5, -4.2, -0.5, 10, 4, 1, new CubeDeformation(0f, 0f, -0.15f)), at(0, 0.5, 2.8, -0.26, 0, 0));
		c.addOrReplaceChild("right", box(32, 22, -0.5, -4.2, -2, 1, 4, 4, new CubeDeformation(-0.15f, 0f, 0f)), at(-4.65, 0.5, 0.7, 0, 0.2, -0.2));
		c.addOrReplaceChild("left", box(44, 22, -0.5, -4.2, -2, 1, 4, 4, new CubeDeformation(-0.15f, 0f, 0f)), at(4.65, 0.5, 0.7, 0, -0.2, 0.2));
		c.addOrReplaceChild("lapel_r", box(0, 32, -1, 0, -0.5, 2, 6, 1, new CubeDeformation(0f, 0f, -0.2f)), at(-2.5, 0.4, -2.62, 0.05, 0.32, -0.18));
		c.addOrReplaceChild("lapel_l", box(8, 32, -1, 0, -0.5, 2, 6, 1, new CubeDeformation(0f, 0f, -0.2f)), at(2.5, 0.4, -2.62, 0.05, -0.32, 0.18));
		for (int slim = 0; slim < 2; slim++) {
			// the arm boxes: right x -3..1 (slim -2..1), left -1..3 (slim -1..2), y -2..10; the cuff sits above the glove
			int w = slim == 1 ? 3 : 4, v = slim == 1 ? 40 : 32;
			CubeDeformation def = new CubeDeformation(0.42f, 0f, 0.42f);
			root.addOrReplaceChild("right_cuff" + slim, box(16, v, slim == 1 ? -2 : -3, 6.6, -2, w, 2, 4, def), PartPose.ZERO);
			root.addOrReplaceChild("left_cuff" + slim, box(36, v, -1, 6.6, -2, w, 2, 4, def), PartPose.ZERO);
		}
		ModelPart baked = LayerDefinition.create(mesh, 64, 64).bakeRoot();
		cowl = baked.getChild("cowl");
		collar = baked.getChild("collar");
		for (int i = 0; i < 2; i++) {
			RIGHT_CUFF[i] = baked.getChild("right_cuff" + i);
			LEFT_CUFF[i] = baked.getChild("left_cuff" + i);
		}
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float partial,
			float age, float netHeadYaw, float headPitch) {
		if (p.isInvisible()) {
			return;
		}
		boolean chest = GambitSuitItem.wornIn(p, EquipmentSlot.CHEST), helmet = GambitSuitItem.wornIn(p, EquipmentSlot.HEAD);
		if (!chest && !helmet) {
			return;
		}
		bake();
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		int overlay = LivingEntityRenderer.getOverlayCoords(p, 0f);
		if (helmet) {
			draw(cowl, m.head, pose, vc, light, overlay);
		}
		if (!chest) {
			return;
		}
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
		draw(RIGHT_CUFF[slim ? 1 : 0], m.rightArm, pose, vc, light, overlay);
		draw(LEFT_CUFF[slim ? 1 : 0], m.leftArm, pose, vc, light, overlay);
		if (!m.body.visible) {
			return;
		}
		draw(collar, m.body, pose, vc, light, overlay);
		if (p.isSleeping() || p.isFallFlying()) {
			return;
		}
		Sim sim = SIMS.computeIfAbsent(p.getUUID(), k -> new Sim());
		float time = age + partial;
		simulate(sim, p, partial, time);
		float speed = (float) Math.min(1.0, new Vec3(p.getX() - p.xo, 0, p.getZ() - p.zo).length() * 3.5);
		Limb[] limbs = limbs(m, slim);
		for (int side = 0; side < 2; side++) {
			int n = RIGHT.length;
			Vector3f[] tops = new Vector3f[n], normals = new Vector3f[n];
			float mirror = side == 0 ? 1f : -1f;
			for (int i = 0; i < n; i++) {
				tops[i] = new Vector3f(RIGHT[i][0] * mirror, ANCHOR_Y, RIGHT[i][1]);
				float[] a = RIGHT[Math.max(0, i - 1)], b = RIGHT[Math.min(n - 1, i + 1)];
				// outward: the right panel's edge runs front -> back round his right side (clockwise seen from above): outward is to its right
				float dx = (b[0] - a[0]) * mirror, dz = b[1] - a[1];
				Vector3f out = new Vector3f(-dz, 0f, dx).mul(mirror).normalize();
				normals[i] = out;
			}
			drawPanel(vc, pose, light, m, limbs, tops, normals, sim.panels[side], sim.lift, side == 0 ? RIGHT_UV : LEFT_UV, time, speed,
					side * 2.3f);
		}
	}

	private static void draw(ModelPart part, ModelPart on, PoseStack pose, VertexConsumer vc, int light, int overlay) {
		if (on.visible) {
			part.copyFrom(on);
			part.render(pose, vc, light, overlay);
		}
	}

	/** First person: only the cuff over the arm (the sleeve itself is the flat suit). */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, ModelPart arm, boolean right) {
		if (GambitSuitItem.wornIn(p, EquipmentSlot.CHEST)) {
			bake();
			int slim = p.getSkin().model() == PlayerSkin.Model.SLIM ? 1 : 0;
			draw((right ? RIGHT_CUFF : LEFT_CUFF)[slim], arm, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light,
					net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
		}
	}

	// ---------------------------------------------------------------- the simulation

	/** One panel: the upper and lower pendulum angles (x = toward his left, z = toward his back, radians) and their speeds. */
	private static final class Panel {
		final float[] up = new float[2], upV = new float[2], lo = new float[2], loV = new float[2];
	}

	private static final class Sim {
		final Panel[] panels = { new Panel(), new Panel() };
		float lift, liftV;
		long lastNanos = System.nanoTime();
		float lastYaw = Float.NaN;
		float yawRate;
	}

	private static void simulate(Sim sim, AbstractClientPlayer player, float pt, float time) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - sim.lastNanos) / 1.0e9f);
		sim.lastNanos = now;
		if (dt <= 0f) {
			return;
		}
		double vx = (player.getX() - player.xo) * 20.0, vy = (player.getY() - player.yo) * 20.0, vz = (player.getZ() - player.zo) * 20.0;
		if (player.isPassenger() && player.getVehicle() != null) {
			var v = player.getVehicle();
			vx = (v.getX() - v.xo) * 20.0;
			vy = (v.getY() - v.yo) * 20.0;
			vz = (v.getZ() - v.zo) * 20.0;
		}
		float yawDeg = Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot);
		float yaw = yawDeg * Mth.DEG_TO_RAD;
		// his movement in the body's frame (model +x = his left, +z = his back)
		float mx = (float) (vx * Mth.cos(yaw) + vz * Mth.sin(yaw));
		float mz = (float) -(-vx * Mth.sin(yaw) + vz * Mth.cos(yaw));
		if (!Float.isNaN(sim.lastYaw)) {
			float d = Mth.wrapDegrees(yawDeg - sim.lastYaw) * Mth.DEG_TO_RAD / dt;
			sim.yawRate += (Mth.clamp(d, -12f, 12f) - sim.yawRate) * Math.min(1f, dt * 10f);
		}
		sim.lastYaw = yawDeg;
		// the wind of his movement (a long leather coat: a little heavier than Arthur's cloth), capped
		float tx = -mx * 0.14f, tz = -mz * 0.14f;
		float len = Mth.sqrt(tx * tx + tz * tz);
		if (len > 1.2f) {
			tx *= 1.2f / len;
			tz *= 1.2f / len;
		}
		// turning: the coat swings out away from the turn
		float turn = -sim.yawRate * 0.07f;
		float liftTarget = vy < -1.6 ? (float) Math.min(1.1, (-vy - 1.6) * 0.12) : vy > 2.0 ? -0.1f : 0f;
		for (float acc = dt; acc > 1e-5f; acc -= STEP) {
			float h = Math.min(STEP, acc);
			for (int i = 0; i < 2; i++) {
				// each tail its own breath of wind, so the split tails part and sway apart
				float gust = 0.04f + 0.03f * Mth.sin(time * 0.05f + i * 2.1f) + 0.015f * Mth.sin(time * 0.17f + i * 0.9f);
				step(sim.panels[i], tx + turn + gust * Mth.cos(yaw), tz + gust * Mth.sin(yaw) * 0.5f, h);
			}
			sim.liftV += (40f * (liftTarget - sim.lift) - 6f * sim.liftV) * h;
			sim.lift += sim.liftV * h;
		}
	}

	private static void step(Panel p, float tx, float tz, float h) {
		float[] t = { tx, tz };
		for (int k = 0; k < 2; k++) {
			float aU = 48f * (t[k] - p.up[k]) - 7f * p.upV[k];
			p.upV[k] += aU * h;
			p.up[k] += p.upV[k] * h;
			float aL = 20f * (t[k] - p.lo[k]) + 24f * (p.up[k] - p.lo[k]) - 3.4f * p.loV[k];
			p.loV[k] += aL * h;
			p.lo[k] += p.loV[k] * h;
			p.up[k] = Mth.clamp(p.up[k], -1.3f, 1.3f);
			p.lo[k] = Mth.clamp(p.lo[k], -1.45f, 1.45f);
		}
	}

	// ---------------------------------------------------------------- the limbs the cloth keeps off

	/** A posed limb as a box in its own frame (model pixels), with the part's pivot and rotation. */
	private record Limb(Vector3f pivot, Quaternionf rot, Quaternionf inv, float x0, float y0, float z0, float x1, float y1, float z1) {
		static Limb of(ModelPart part, float x0, float y0, float z0, float x1, float y1, float z1) {
			Quaternionf q = new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
			return new Limb(new Vector3f(part.x, part.y, part.z), q, new Quaternionf(q).invert(), x0 - GAP, y0, z0 - GAP, x1 + GAP, y1 + GAP,
					z1 + GAP);
		}

		/** The outward normal (model space) of the face {@code p} is nearest to, or null if {@code p} is outside the box. */
		Vector3f inside(Vector3f p, Vector3f outPushed) {
			Vector3f l = new Vector3f(p).sub(pivot).rotate(inv);
			if (l.x <= x0 || l.x >= x1 || l.y <= y0 || l.y >= y1 || l.z <= z0 || l.z >= z1) {
				return null;
			}
			// the nearest face (never the top one: the cloth comes from above, at the hip)
			float[] d = { l.x - x0, x1 - l.x, y1 - l.y, l.z - z0, z1 - l.z };
			int best = 0;
			for (int i = 1; i < d.length; i++) {
				if (d[i] < d[best]) {
					best = i;
				}
			}
			Vector3f n = switch (best) {
				case 0 -> new Vector3f(-1f, 0f, 0f);
				case 1 -> new Vector3f(1f, 0f, 0f);
				case 2 -> new Vector3f(0f, 1f, 0f);
				case 3 -> new Vector3f(0f, 0f, -1f);
				default -> new Vector3f(0f, 0f, 1f);
			};
			Vector3f moved = new Vector3f(l).add(new Vector3f(n).mul(d[best] + 0.01f));
			outPushed.set(moved.rotate(rot).add(pivot));
			return n.rotate(rot);
		}
	}

	private static Limb[] limbs(PlayerModel<?> m, boolean slim) {
		float pants = 0.25f, arm0 = slim ? -2f : -3f, arm1 = 1f;
		return new Limb[] { Limb.of(m.rightLeg, -2f - pants, -1f, -2f - pants, 2f + pants, 12f + pants, 2f + pants),
				Limb.of(m.leftLeg, -2f - pants, -1f, -2f - pants, 2f + pants, 12f + pants, 2f + pants),
				Limb.of(m.rightArm, arm0 - pants, -2f, -2f - pants, arm1 + pants, 10f + pants, 2f + pants),
				Limb.of(m.leftArm, -arm1 - pants, -2f, -2f - pants, -arm0 + pants, 10f + pants, 2f + pants) };
	}

	// ---------------------------------------------------------------- the strip

	private static void drawPanel(VertexConsumer vc, PoseStack pose, int light, PlayerModel<?> model, Limb[] limbs, Vector3f[] tops,
			Vector3f[] normals, Panel p, float lift, float[] uv, float time, float speed, float phase) {
		int cols = tops.length;
		ModelPart body = model.body;
		Quaternionf q = new Quaternionf().rotationZYX(body.zRot, body.yRot, body.xRot);
		Vector3f[][] pts = new Vector3f[cols][ROWS + 1];
		float ds = LENGTH / ROWS;
		float flutter = 0.03f + 0.18f * speed + 0.12f * lift;
		Vector3f pushed = new Vector3f();
		for (int c = 0; c < cols; c++) {
			Vector3f top = new Vector3f(tops[c]).rotate(q).add(body.x, body.y, body.z);
			Vector3f n = new Vector3f(normals[c]).rotate(q);
			n.y = 0f;
			if (n.lengthSquared() < 1e-4f) {
				n.set(0f, 0f, 1f);
			}
			n.normalize();
			Vector3f side = new Vector3f(-n.z, 0f, n.x);
			float outU = p.up[0] * n.x + p.up[1] * n.z, outL = p.lo[0] * n.x + p.lo[1] * n.z;
			float sideU = p.up[0] * side.x + p.up[1] * side.z, sideL = p.lo[0] * side.x + p.lo[1] * side.z;
			// the back columns trail further than the front ones (a front flap is held by the leg in front of it)
			float back = Mth.clamp(n.z, 0f, 1f);
			Vector3f cur = new Vector3f(top);
			pts[c][0] = new Vector3f(cur);
			for (int r = 1; r <= ROWS; r++) {
				float t = (r - 0.5f) / ROWS;
				float s = (float) Math.pow(t, 1.25);
				float out = Mth.lerp(s, outU, outL) * (0.75f + 0.35f * back) + 0.09f + 0.05f * s // a little flare to the hem
						+ lift * (0.5f + 0.5f * s)
						+ s * flutter * (Mth.sin(time * 0.36f + c * 0.5f + t * 3.0f + phase) * 0.7f
								+ Mth.sin(time * 0.69f + c * 0.29f + t * 4.8f + phase * 2f) * 0.3f);
				out = Mth.clamp(out, 0f, 1.4f);
				float sd = Mth.lerp(s, sideU, sideL) * 0.75f;
				Vector3f d = new Vector3f(n.x * Mth.sin(out) + side.x * Mth.sin(sd), 0f, n.z * Mth.sin(out) + side.z * Mth.sin(sd));
				float hl = d.length();
				if (hl > 0.985f) {
					d.mul(0.985f / hl);
					hl = 0.985f;
				}
				d.y = Mth.sqrt(Math.max(0f, 1f - hl * hl));
				Vector3f next = new Vector3f(cur).add(new Vector3f(d).mul(ds));
				// a limb in the way: slide along its face (the rows below hang on from here), and never end up inside it
				for (int pass = 0; pass < 2; pass++) {
					for (Limb limb : limbs) {
						Vector3f face = limb.inside(next, pushed);
						if (face == null) {
							continue;
						}
						float into = d.dot(face);
						if (into < 0f) {
							d.sub(new Vector3f(face).mul(into));
							if (d.lengthSquared() < 0.04f) {
								d.add(new Vector3f(face).mul(0.3f));
							}
							d.normalize();
							next.set(cur).add(new Vector3f(d).mul(ds));
						}
						if (limb.inside(next, pushed) != null) {
							next.set(pushed);
						}
					}
				}
				cur.set(next);
				pts[c][r] = new Vector3f(cur);
			}
		}
		// soften the step between a pushed column and a free one, then make sure nothing was smoothed back into a limb
		for (int r = 2; r <= ROWS; r++) {
			Vector3f[] row = new Vector3f[cols];
			for (int c = 0; c < cols; c++) {
				row[c] = c == 0 || c == cols - 1 ? new Vector3f(pts[c][r])
						: new Vector3f(pts[c][r]).mul(0.5f).add(new Vector3f(pts[c - 1][r]).add(pts[c + 1][r]).mul(0.25f));
			}
			for (int c = 0; c < cols; c++) {
				for (Limb limb : limbs) {
					if (limb.inside(row[c], pushed) != null) {
						row[c].set(pushed);
					}
				}
				pts[c][r] = row[c];
			}
		}
		float[] arc = new float[cols];
		for (int c = 1; c < cols; c++) {
			arc[c] = arc[c - 1] + tops[c].distance(tops[c - 1]);
		}
		float total = Math.max(1e-3f, arc[cols - 1]);
		pose.pushPose();
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		PoseStack.Pose last = pose.last();
		for (int c = 0; c < cols - 1; c++) {
			float u0 = (uv[0] + (uv[2] - uv[0]) * arc[c] / total) / TEX;
			float u1 = (uv[0] + (uv[2] - uv[0]) * arc[c + 1] / total) / TEX;
			for (int r = 0; r < ROWS; r++) {
				float v0 = (uv[1] + (uv[3] - uv[1]) * r / ROWS) / TEX;
				float v1 = (uv[1] + (uv[3] - uv[1]) * (r + 1) / ROWS) / TEX;
				MoonKnightCapeLayer.quad(vc, last, light, vec(pts[c][r]), vec(pts[c + 1][r]), vec(pts[c + 1][r + 1]), vec(pts[c][r + 1]), u0, v0, u1, v1);
			}
		}
		pose.popPose();
	}

	private static Vec3 vec(Vector3f v) {
		return new Vec3(v.x, v.y, v.z);
	}
}
