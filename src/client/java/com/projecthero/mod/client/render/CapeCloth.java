package com.projecthero.mod.client.render;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.cloth.ClothBody;
import com.projecthero.mod.cloth.ClothFabric;
import com.projecthero.mod.cloth.ClothSim;
import com.projecthero.mod.cloth.ClothSolid;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11: the capes as cloth (how it works: {@code docs/CAPE_PHYSICS_REFERENCE.md}). One of these per cape layer; it keeps a
 * {@link ClothSim} for every wearer that is on screen, moves it on once a rendered frame and draws it.
 *
 * <p>The simulation reads the pose exactly as it is about to be drawn: the torso, legs and arms off the posed model, and the model's
 * place in the world out of the pose stack. So flight leans, flips, move clips, crouching and size all carry the cape with no
 * code of their own, and it is smooth at any frame rate because it runs on the frames, not on the ticks. Its clock is the
 * wearer's own age, so it stops when the game is paused and slows down with Time Slow.
 *
 * <p>Drawn anywhere but in the world (the inventory, the Guidebook) the wearer gets a second, calm cloth: still air, nothing to
 * collide with, never disturbed by the one in the world.
 *
 * <p>Holds numbers only, no world or entity, and forgets everyone on disconnect.
 */
public final class CapeCloth {
	/** Outside and lining this far apart, blocks. */
	private static final float THICK = 0.022f;
	/** Levels of detail: points across and down, used up to this many blocks away (in the wearer's own size). */
	private static final int[][] GRID = { { 11, 14 }, { 7, 9 }, { 5, 7 } };
	private static final double[] RANGE = { 20, 44 };
	private static final int MAX_BOXES = 80, MAX_OTHERS = 5;

	private static final Set<CapeCloth> LIVE = Collections.newSetFromMap(new WeakHashMap<>());
	private static boolean hooked;

	/** What a layer can ask for beyond the fabric. Reused: set every field you need each frame, then {@link #reset}. */
	public static final class Look {
		/** How much is let out, 0..1. */
		public float shown = 1f;
		/** The surface of the back or whatever is worn on it, and where the cape hangs from, torso space (blocks). */
		public float back = 0.186f, pinY = -0.035f, pinZ = 0.203f;
		/** It hangs from a backpack: the collar goes over the bag. */
		public boolean bag;
		public boolean collar = true;
		/** 0..1: a wind out of nowhere lifts and tosses it (a power gathering). */
		public float billow;
		public int colour = -1;
		public int overlay = OverlayTexture.NO_OVERLAY;
		/** Where the outside and then the lining sit on the texture: u0, v0, u1, v1 each. */
		public float[] uv = HALVES;
		/** Another shape he pulls it into (wrapped round him, held out as wings), and how far, 0..1. */
		public Shape shape;
		public float shaped;
		/** Drawn in the world for certain, however far from his own feet or however large (a giant copy of him). */
		public boolean here;

		public Look reset() {
			shown = 1f;
			back = 0.186f;
			pinY = -0.035f;
			pinZ = 0.203f;
			bag = false;
			collar = true;
			billow = 0f;
			colour = -1;
			overlay = OverlayTexture.NO_OVERLAY;
			uv = HALVES;
			shape = null;
			shaped = 0f;
			here = false;
			return this;
		}
	}

	private static final float[] HALVES = { 0f, 0f, 0.5f, 1f, 0.5f, 0f, 1f, 1f };

	/** A sheet in model space: the point at {@code u} (0 = his right edge .. 1) and {@code v} (0 = collar .. 1 = hem). */
	public interface Shape {
		void at(float u, float v, float[] out);
	}

	private static final class Worn {
		ClothSim sim;
		int detail;
		double clock = Double.NaN;
		long seen;
		int tick = Integer.MIN_VALUE;
		int hurt, swing;
		/** Blocks near the cape, world boxes (doubles: far from the origin a float is too coarse) and the water over it. */
		final double[] boxes = new double[MAX_BOXES * 6];
		int count;
		/** Who stands near: their ids. */
		final int[] others = new int[MAX_OTHERS];
		int otherCount;
		double waterTop = Double.NEGATIVE_INFINITY;
		float outdoors = 1f;
	}

	private final Int2ObjectOpenHashMap<Worn> worn = new Int2ObjectOpenHashMap<>();
	private final ClothBody body = new ClothBody();
	private final float[] rot = new float[9], at = new float[3];
	private final Quaternionf turn = new Quaternionf();
	private final Vector3f v = new Vector3f();
	private final Matrix4f place = new Matrix4f();
	private int calls;
	public final Look look = new Look();

	public CapeCloth() {
		LIVE.add(this);
		if (!hooked) {
			hooked = true;
			ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(CapeCloth::clearAll));
			WorldRenderEvents.START.register(context -> nextFrame());
		}
	}

	/** Forget every cloth (left the world). */
	public static void clearAll() {
		LIVE.forEach(CapeCloth::clear);
	}

	public void clear() {
		worn.clear();
	}

	// ------------------------------------------------------------------------------------------------ one frame

	/**
	 * Moves {@code who}'s cape on to this frame and draws it, with {@link #look} as set. The pose stack must be the model's own (as a
	 * render layer gets it) and {@code model} already posed.
	 */
	public void render(LivingEntity who, HumanoidModel<?> model, PoseStack pose, VertexConsumer vc, int light, float partial, ClothFabric fabric) {
		if (look.shown <= 0.01f) {
			return;
		}
		Matrix4f m = pose.last().pose();
		float size = (float) Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
		if (!(size > 1.0e-4f)) {
			return;
		}
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		readBody(who, model);

		// in the world, on a screen, or somewhere else (a copy of him, a shadow map)?
		double ex = Mth.lerp(partial, who.xo, who.getX()) - cam.x, ey = Mth.lerp(partial, who.yo, who.getY()) - cam.y,
				ez = Mth.lerp(partial, who.zo, who.getZ()) - cam.z;
		double reach = 5.0 + 3.0 * Math.max(size, who.getScale());
		boolean here = look.here || Math.abs(m.m30() - ex) < reach && Math.abs(m.m31() - ey) < reach && Math.abs(m.m32() - ez) < reach && size < 12f * Math.max(1f, who.getScale());
		boolean screen = !here && size > 8f * Math.max(1f, who.getScale());
		int key = who.getId() << 1 | (screen ? 1 : 0);
		Worn w = worn.get(key);
		if (w == null) {
			if (!here && !screen || shadowPass()) {
				key |= 1; // nothing known about him yet: a calm one will do
				screen = true;
				w = worn.get(key);
			}
			if (w == null) {
				w = new Worn();
				worn.put(key, w);
			}
		}
		if (here && !shadowPass() || screen) {
			step(w, who, m, size, cam, partial, fabric, screen);
		}
		mould(w.sim);
		last = w.sim;
		again(pose, vc, light);
		if (++calls > 600) {
			calls = 0;
			long now = System.nanoTime();
			worn.values().removeIf(o -> now - o.seen > 5_000_000_000L);
		}
	}

	private ClothSim last;

	/** Draws the cape just drawn once more (a glow over it), with {@link #look} as it is now. */
	public void again(PoseStack pose, VertexConsumer vc, int light) {
		draw(last, pose.last(), vc, light);
		if (look.collar) {
			collar(last, pose.last(), vc, light);
		}
	}

	/** How many capes in view get the finest cloth and the middle one, the nearest first. The rest get the plainest. */
	private static final int[] MOST = { 4, 14 };
	/** How far away every cape drawn last frame was (squared, in the wearer's own size), and so far this frame. */
	private static double[] ranks = new double[64], ranking = new double[64];
	private static int ranked, rankingCount;

	private static void nextFrame() {
		double[] t = ranks;
		ranks = ranking;
		ranking = t;
		ranked = rankingCount;
		rankingCount = 0;
	}

	/** How many capes are nearer than this one. */
	private static int nearer(double far) {
		if (rankingCount == ranking.length) {
			ranking = java.util.Arrays.copyOf(ranking, rankingCount * 2);
		}
		ranking[rankingCount++] = far;
		int n = 0;
		for (int i = 0; i < ranked; i++) {
			if (ranks[i] < far * 0.999) {
				n++;
			}
		}
		return n;
	}

	private void step(Worn w, LivingEntity who, Matrix4f m, float size, Vec3 cam, float partial, ClothFabric fabric, boolean screen) {
		int detail = 0;
		if (!screen) {
			double far = who.distanceToSqr(cam) / Math.max(1f, size * size);
			for (int i = 0; i < RANGE.length; i++) {
				double r = RANGE[i] * (w.detail > i ? 0.9 : 1.0); // not back and forth on the line
				if (far > r * r) {
					detail = i + 1;
				}
			}
			int rank = nearer(far);
			for (int i = 0; i < MOST.length; i++) {
				if (rank >= MOST[i] + (w.detail > i ? 0 : 2)) { // likewise
					detail = Math.max(detail, i + 1);
				}
			}
		}
		if (w.sim == null || w.detail != detail) {
			ClothSim made = new ClothSim(GRID[detail][0], GRID[detail][1], fabric, (who.getId() * 0.37f) % 61f);
			if (w.sim != null) {
				made.take(w.sim);
			}
			w.sim = made;
			w.detail = detail;
		}
		ClothSim sim = w.sim;
		sim.fabric(fabric);
		sim.show(look.shown);
		double clock = who.tickCount + (double) partial;
		double dt = (clock - w.clock) / 20.0;
		w.clock = clock;
		long now = System.nanoTime();
		if (!(dt > -0.6 && dt < 0.6) || now - w.seen > 700_000_000L && dt != 0.0) {
			sim.reset(); // new, or not drawn for a while: hang it afresh
		}
		w.seen = now;
		if (dt < 0.0) {
			dt = 0.0;
		}

		if (screen) {
			// upright in still air, whatever way the screen turns him
			for (int i = 0; i < 9; i++) {
				rot[i] = i == 0 || i == 4 ? -1f : i == 8 ? 1f : 0f;
			}
			sim.aroundCount = 0;
			sim.water = -100f;
			sim.airX = sim.airY = sim.airZ = 0f;
			sim.startX = sim.startY = sim.startZ = 0f;
			sim.limp = false;
			sim.frame(body, rot, 0, 0, 0, 1f, (float) dt);
			return;
		}
		float inv = 1f / size;
		rot[0] = m.m00() * inv;
		rot[3] = m.m01() * inv;
		rot[6] = m.m02() * inv;
		rot[1] = m.m10() * inv;
		rot[4] = m.m11() * inv;
		rot[7] = m.m12() * inv;
		rot[2] = m.m20() * inv;
		rot[5] = m.m21() * inv;
		rot[8] = m.m22() * inv;
		ClothSim.collar(body, at);
		m.transformPosition(at[0], at[1], at[2], v);
		double px = v.x + cam.x, py = v.y + cam.y, pz = v.z + cam.z;

		Entity mover = who.getVehicle() != null ? who.getRootVehicle() : who;
		sim.startX = (float) (mover.getX() - mover.xo) * 20f;
		sim.startY = (float) (mover.getY() - mover.yo) * 20f;
		sim.startZ = (float) (mover.getZ() - mover.zo) * 20f;
		sim.limp = who.hasPose(Pose.SLEEPING);
		sim.foot(Mth.lerp(partial, mover.xo, mover.getX()), Mth.lerp(partial, mover.yo, mover.getY()), Mth.lerp(partial, mover.zo, mover.getZ()));
		if (w.tick != who.tickCount) {
			w.tick = who.tickCount;
			surroundings(w, who, px, py, pz, size, detail);
		}
		air(w, who, sim);
		around(w, who, sim, px, py, pz, inv, partial);
		sim.water = (float) Math.max(-100.0, (w.waterTop - py) * inv);
		if (sim.started()) {
			jolts(w, who, sim);
		}
		sim.frame(body, rot, px, py, pz, size, (float) dt);
	}

	/** The posed torso, legs and arms, and where this cape hangs from. */
	private void readBody(LivingEntity who, HumanoidModel<?> model) {
		ModelPart b = model.body;
		matrix(b, body.rot);
		body.x = b.x / 16f;
		body.y = b.y / 16f;
		body.z = b.z / 16f;
		body.pinY = look.pinY;
		body.pinZ = look.pinZ;
		body.back = look.back;
		body.pinCurl = look.bag ? 0.03f : 0.05f;
		leg(0, model.rightLeg);
		leg(1, model.leftLeg);
		// what no cloth may be inside of: the parts as they are drawn, as thick as what is worn over them
		boolean plate = plain(who, EquipmentSlot.CHEST) || plain(who, EquipmentSlot.LEGS);
		body.suit = plate ? 0.064f : 0.022f;
		body.partCount = 6;
		limb(ClothBody.TORSO, b);
		limb(ClothBody.HEAD, model.head);
		limb(ClothBody.RIGHT_ARM, model.rightArm);
		limb(ClothBody.LEFT_ARM, model.leftArm);
		limb(ClothBody.RIGHT_LEG, model.rightLeg);
		limb(ClothBody.LEFT_LEG, model.leftLeg);
		if (look.back > 0.19f) { // a backpack, or thicker armour
			body.part(ClothBody.TORSO, body.rot, body.x, body.y, body.z, -0.25f - body.suit, look.bag ? 0.05f : -body.suit, -0.125f - body.suit, 0.25f + body.suit, 0.75f + body.suit, look.back - 0.012f);
		}
		boolean lefty = who.getMainArm() == HumanoidArm.LEFT;
		held(who.getMainHandItem(), lefty ? model.leftArm : model.rightArm, lefty ? 1f : -1f);
		held(who.getOffhandItem(), lefty ? model.rightArm : model.leftArm, lefty ? -1f : 1f);
	}

	/** Vanilla armour is drawn a whole pixel off the skin; the suits lie close. */
	private static boolean plain(LivingEntity who, EquipmentSlot slot) {
		ItemStack s = who.getItemBySlot(slot);
		return s.getItem() instanceof ArmorItem && BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("minecraft");
	}

	private void limb(int i, ModelPart p) {
		body.limb(i, p.x, p.y, p.z, p.xRot, p.yRot, p.zRot);
	}

	/** Something in the hand: a bar out in front of the fist, about as long as a sword. */
	private void held(ItemStack item, ModelPart arm, float side) {
		if (item.isEmpty() || body.partCount >= body.parts.length) {
			return;
		}
		ClothBody.turn(arm.xRot, arm.yRot, arm.zRot, limbTurn);
		float x = side / 16f;
		body.part(body.partCount++, limbTurn, arm.x / 16f, arm.y / 16f, arm.z / 16f, x - 0.05f, 0.5f, -0.75f, x + 0.05f, 0.66f, 0.14f);
	}

	private final float[] limbTurn = new float[9];

	private void matrix(ModelPart p, float[] out) {
		turn.rotationZYX(p.zRot, p.yRot, p.xRot);
		for (int c = 0; c < 3; c++) {
			v.set(c == 0 ? 1f : 0f, c == 1 ? 1f : 0f, c == 2 ? 1f : 0f).rotate(turn);
			out[c] = v.x;
			out[3 + c] = v.y;
			out[6 + c] = v.z;
		}
	}

	private void leg(int i, ModelPart p) {
		body.legX[i] = p.x / 16f;
		body.legY[i] = p.y / 16f;
		body.legZ[i] = p.z / 16f;
		body.legRot[i] = Mth.wrapDegrees(p.xRot * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
	}

	// ------------------------------------------------------------------------------------------------ the world around it

	/** Once a tick: the blocks within the cape's reach, the water over it and whether he stands under the sky. */
	private void surroundings(Worn w, LivingEntity who, double px, double py, double pz, float size, int detail) {
		Level level = who.level();
		w.count = 0;
		w.waterTop = Double.NEGATIVE_INFINITY;
		w.otherCount = 0;
		if (detail > 1) {
			return;
		}
		double r = 1.45 * size;
		if (r < 6.0 && !who.noPhysics) {
			AABB reach = new AABB(px - r, py - r, pz - r, px + r, py + r * 0.6, pz + r);
			for (VoxelShape shape : level.getBlockCollisions(null, reach)) {
				for (AABB b : shape.toAabbs()) {
					if (w.count < MAX_BOXES - 1 && !b.contains(px, py, pz)) {
						box(w, b);
					}
				}
			}
			for (Entity e : level.getEntities(who, reach, e -> (e instanceof LivingEntity || e instanceof Boat || e instanceof AbstractMinecart) && !e.isSpectator() && !e.isInvisible())) {
				if (w.otherCount < MAX_OTHERS) {
					w.others[w.otherCount++] = e.getId();
				}
			}
		}
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		int top = Mth.floor(py) + 2;
		for (int y = Mth.floor(who.getY()); y <= top; y++) {
			FluidState f = level.getFluidState(at.set(px, y, pz));
			if (!f.is(FluidTags.WATER)) {
				break;
			}
			w.waterTop = y + f.getHeight(level, at);
		}
		w.outdoors += ((level.canSeeSky(at.set(px, py + 0.5, pz)) ? 1f : 0.3f) - w.outdoors) * 0.1f;
	}

	private static void box(Worn w, AABB b) {
		int k = w.count++ * 6;
		w.boxes[k] = b.minX;
		w.boxes[k + 1] = b.minY;
		w.boxes[k + 2] = b.minZ;
		w.boxes[k + 3] = b.maxX;
		w.boxes[k + 4] = b.maxY;
		w.boxes[k + 5] = b.maxZ;
	}

	/** Hands the cloth everything solid near it, relative to the collar in the wearer's own size: the blocks, and others where they are drawn this frame. */
	private void around(Worn w, LivingEntity who, ClothSim sim, double px, double py, double pz, float inv, float partial) {
		ClothSolid[] s = sim.room(w.count + w.otherCount * 2);
		int n = 0;
		for (int i = 0; i < w.count; i++) {
			int k = i * 6;
			s[n++].block((float) (w.boxes[k] - px) * inv, (float) (w.boxes[k + 1] - py) * inv, (float) (w.boxes[k + 2] - pz) * inv, (float) (w.boxes[k + 3] - px) * inv,
					(float) (w.boxes[k + 4] - py) * inv, (float) (w.boxes[k + 5] - pz) * inv);
		}
		for (int i = 0; i < w.otherCount; i++) {
			Entity e = who.level().getEntity(w.others[i]);
			if (e == null || e.isRemoved()) {
				continue;
			}
			double x = Mth.lerp(partial, e.xo, e.getX()), y = Mth.lerp(partial, e.yo, e.getY()), z = Mth.lerp(partial, e.zo, e.getZ());
			float wide = e.getBbWidth() / 2, tall = e.getBbHeight(), side = wide, deep = wide;
			float yaw = e instanceof LivingEntity l ? Mth.rotLerp(partial, l.yBodyRotO, l.yBodyRot) : e.getViewYRot(partial);
			if (e instanceof AbstractHorse) { // the barrel of it: shorter than its box, and longer
				side = wide * 0.46f;
				deep = wide * 1.1f;
				tall *= 0.88f;
			} else if (e instanceof LivingEntity && tall > wide * 4.4f) { // on two legs: broad across the arms, flat front to back
				side = wide * 1.5f;
				deep = wide * 0.52f;
			}
			if (e == who.getVehicle()) { // he sits on it (or in it), whatever its box says
				tall = Math.min(tall, (float) (Mth.lerp(partial, who.yo, who.getY()) - y) + 0.55f / inv);
			}
			if (tall < 0.05f) {
				continue;
			}
			float a = -yaw * Mth.DEG_TO_RAD;
			s[n++].turned(e.getId() + 1, (float) (x - px) * inv, (float) (y + tall / 2 - py) * inv, (float) (z - pz) * inv, Mth.cos(a), Mth.sin(a), side * inv, tall / 2 * inv, deep * inv);
			if (e instanceof Zombie) { // arms held out in front of it
				float fx = -Mth.sin(yaw * Mth.DEG_TO_RAD), fz = Mth.cos(yaw * Mth.DEG_TO_RAD), hands = wide * 2.7f;
				double hx = Mth.lerp(partial, who.xo, who.getX()) - x, hz = Mth.lerp(partial, who.zo, who.getZ()) - z, to = hx * fx + hz * fz;
				if (to > 0 && Math.abs(hx * fz - hz * fx) < side + 0.3f / inv) { // hands on his back leave no room for cloth: it stays flat on him under them
					hands = Math.min(hands, (float) to - 0.32f / inv);
				}
				if (hands > wide) {
					s[n++].turned(-e.getId() - 1, (float) (x + fx * hands / 2 - px) * inv, (float) (y + tall * 0.68f - py) * inv, (float) (z + fz * hands / 2 - pz) * inv,
							Mth.cos(a), Mth.sin(a), side * inv, tall * 0.08f * inv, hands / 2 * inv);
				}
			}
		}
		sim.aroundCount = n;
	}

	/** The weather's wind (the same for everyone, drifting round slowly), and a power's own. */
	private void air(Worn w, LivingEntity who, ClothSim sim) {
		Level level = who.level();
		double t = level.getGameTime() * 0.01;
		float weather = 0.5f + 0.35f * Mth.sin((float) (t * 0.37)) + level.getRainLevel(1f) * 1.2f + level.getThunderLevel(1f) * 1.5f;
		float heading = (float) (Math.sin(t * 0.11) * 2.0 + Math.sin(t * 0.043) * 2.6);
		weather *= w.outdoors;
		sim.airX = Mth.cos(heading) * weather;
		sim.airY = 0f;
		sim.airZ = Mth.sin(heading) * weather;
		if (look.billow > 0.001f) {
			float gust = look.billow * (6.5f + 1.8f * Mth.sin(who.tickCount * 0.31f) + 1.2f * Mth.sin(who.tickCount * 0.83f));
			float up = look.billow * (4.5f + 1.5f * Mth.sin(who.tickCount * 0.47f));
			// out behind him and up, in the world
			sim.airX += rot[2] * gust - rot[1] * up;
			sim.airY += rot[5] * gust - rot[4] * up;
			sim.airZ += rot[8] * gust - rot[7] * up;
		}
	}

	/** A hit jolts it; a swing of the arm tugs it. */
	private void jolts(Worn w, LivingEntity who, ClothSim sim) {
		if (who.hurtTime > w.hurt) {
			float side = (who.tickCount & 1) == 0 ? 2.2f : -2.2f;
			sim.kick(rot[2] * 2.4f + rot[0] * side, 1.6f, rot[8] * 2.4f + rot[6] * side);
		}
		w.hurt = who.hurtTime;
		int s = who.swinging ? Math.max(1, who.swingTime + 1) : 0;
		if (s > 0 && (w.swing == 0 || s < w.swing)) {
			sim.kick(rot[2] * 0.9f + rot[0] * 1.1f, 0.3f, rot[8] * 0.9f + rot[6] * 1.1f);
		}
		w.swing = s;
	}

	private static Method irisShadow;
	private static Object iris;
	private static boolean irisLooked;

	/** Iris draws everyone again for its shadow map, from the sun: the cape must not take that for his place in the world. */
	private static boolean shadowPass() {
		if (!irisLooked) {
			irisLooked = true;
			if (FabricLoader.getInstance().isModLoaded("iris")) {
				try {
					Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
					iris = api.getMethod("getInstance").invoke(null);
					irisShadow = api.getMethod("isRenderingShadowPass");
				} catch (ReflectiveOperationException | LinkageError e) {
					irisShadow = null;
				}
			}
		}
		if (irisShadow == null) {
			return false;
		}
		try {
			return (Boolean) irisShadow.invoke(iris);
		} catch (ReflectiveOperationException e) {
			irisShadow = null;
			return false;
		}
	}

	// ------------------------------------------------------------------------------------------------ drawing

	// one row of finished points: position, normal, shade, for the row above and the one being drawn
	private float[] upper = new float[0], lower = new float[0];
	/** The points and normals to draw: the cloth's own, or moulded. */
	private float[] mx, my, mz, nx, ny, nz;
	private final float[][] own = new float[3][];

	/** Pulls the finished cloth toward {@link Look#shape}. */
	private void mould(ClothSim s) {
		mx = s.fx;
		my = s.fy;
		mz = s.fz;
		nx = s.fnx;
		ny = s.fny;
		nz = s.fnz;
		if (look.shape == null || look.shaped <= 0.001f) {
			return;
		}
		if (own[0] == null || own[0].length < s.n) {
			for (int i = 0; i < own.length; i++) {
				own[i] = new float[s.n];
			}
		}
		float to = Math.min(1f, look.shaped);
		for (int k = 0; k < s.n; k++) {
			look.shape.at((float) (k % s.cols) / (s.cols - 1), (float) (k / s.cols) / (s.rows - 1), at);
			own[0][k] = Mth.lerp(to, s.mx[k], at[0]);
			own[1][k] = Mth.lerp(to, s.my[k], at[1]);
			own[2][k] = Mth.lerp(to, s.mz[k], at[2]);
		}
		s.moulded(own[0], own[1], own[2]);
	}

	/**
	 * The cloth: its outside (left half of the texture) and lining (right half) a little apart, closed round the edge.
	 */
	private void draw(ClothSim s, PoseStack.Pose pose, VertexConsumer vc, int light) {
		int cols = s.fineCols, rows = s.fineRows;
		if (upper.length < cols * 7) {
			upper = new float[cols * 7];
			lower = new float[cols * 7];
		}
		row(s, 0, upper);
		float[] t = look.uv;
		float ou = t[0], ow = t[2] - t[0], ov = t[1], oh = t[3] - t[1];
		for (int i = 1; i < rows; i++) {
			row(s, i, lower);
			float v0 = (i - 1f) / (rows - 1), v1 = (float) i / (rows - 1);
			for (int c = 0; c < cols - 1; c++) {
				if (s.hidden[i * cols + c + 1]) {
					continue; // no room for it anywhere this frame
				}
				float u0 = (float) c / (cols - 1), u1 = (c + 1f) / (cols - 1);
				for (int side = 0; side < 2; side++) {
					float to = side == 0 ? THICK / 2 : -THICK / 2, u = t[side * 4], uw = t[side * 4 + 2] - u, tv = t[side * 4 + 1], th = t[side * 4 + 3] - tv;
					point(vc, pose, light, upper, c, to, u + u0 * uw, tv + v0 * th);
					point(vc, pose, light, upper, c + 1, to, u + u1 * uw, tv + v0 * th);
					point(vc, pose, light, lower, c + 1, to, u + u1 * uw, tv + v1 * th);
					point(vc, pose, light, lower, c, to, u + u0 * uw, tv + v1 * th);
				}
			}
			if (!s.hidden[i * cols + 1]) {
				edge(vc, pose, light, upper, 0, lower, 0, ou + 0.008f * ow, ov + v0 * oh, ou + 0.008f * ow, ov + v1 * oh);
			}
			if (!s.hidden[i * cols + cols - 1]) {
				edge(vc, pose, light, upper, cols - 1, lower, cols - 1, ou + 0.992f * ow, ov + v0 * oh, ou + 0.992f * ow, ov + v1 * oh);
			}
			if (i == rows - 1) {
				for (int c = 0; c < cols - 1; c++) {
					if (s.hidden[i * cols + c + 1]) {
						continue;
					}
					edge(vc, pose, light, lower, c, lower, c + 1, ou + (float) c / (cols - 1) * ow, ov + 0.995f * oh, ou + (c + 1f) / (cols - 1) * ow, ov + 0.995f * oh);
				}
			}
			float[] swap = upper;
			upper = lower;
			lower = swap;
		}
	}

	private void row(ClothSim s, int i, float[] out) {
		int cols = s.fineCols, k0 = i * cols;
		for (int c = 0; c < cols; c++) {
			int k = k0 + c, o = c * 7, l = c > 1 ? k - 2 : c > 0 ? k - 1 : k, r = c < cols - 2 ? k + 2 : c < cols - 1 ? k + 1 : k;
			out[o] = mx[k];
			out[o + 1] = my[k];
			out[o + 2] = mz[k];
			out[o + 3] = nx[k];
			out[o + 4] = ny[k];
			out[o + 5] = nz[k];
			// how deep in a fold this point is, seen from behind: + in a valley
			float deep = 0f;
			if (l != k && r != k) {
				deep = ((mx[l] + mx[r]) * 0.5f - mx[k]) * nx[k] + ((my[l] + my[r]) * 0.5f - my[k]) * ny[k] + ((mz[l] + mz[r]) * 0.5f - mz[k]) * nz[k];
			}
			out[o + 6] = Mth.clamp(deep * 11f, -0.3f, 0.3f);
		}
	}

	private void point(VertexConsumer vc, PoseStack.Pose pose, int light, float[] r, int c, float off, float u, float tv) {
		int o = c * 7;
		float side = off < 0f ? -1f : 1f;
		put(vc, pose, light, r[o] + r[o + 3] * off, r[o + 1] + r[o + 4] * off, r[o + 2] + r[o + 5] * off, u, tv, r[o + 3] * side, r[o + 4] * side, r[o + 5] * side,
				0.98f - Math.max(0f, r[o + 6] * side));
	}

	private void edge(VertexConsumer vc, PoseStack.Pose pose, int light, float[] a, int ca, float[] b, int cb, float ua, float va, float ub, float vb) {
		point(vc, pose, light, a, ca, THICK / 2, ua, va);
		point(vc, pose, light, b, cb, THICK / 2, ub, vb);
		point(vc, pose, light, b, cb, -THICK / 2, ub, vb);
		point(vc, pose, light, a, ca, -THICK / 2, ua, va);
	}

	private void put(VertexConsumer vc, PoseStack.Pose pose, int light, float x, float y, float z, float u, float tv, float nx, float ny, float nz, float shade) {
		place.set(pose.pose());
		place.transformPosition(x, y, z, v);
		x = v.x;
		y = v.y;
		z = v.z;
		pose.normal().transform(nx, ny, nz, v);
		float l = v.length();
		l = l < 1.0e-6f ? 1f : 1f / l;
		int c = look.colour, g = (int) (shade * 255f);
		if (g != 255) {
			c = c & 0xFF000000 | (c >> 16 & 255) * g / 255 << 16 | (c >> 8 & 255) * g / 255 << 8 | (c & 255) * g / 255;
		}
		vc.addVertex(x, y, z, c, u, tv, look.overlay, light, v.x * l, v.y * l, v.z * l);
	}

	/** The top edge carried forward over the shoulders (or over a backpack's lid to them), so it hangs from them. */
	private void collar(ClothSim s, PoseStack.Pose pose, VertexConsumer vc, int light) {
		int n = s.fineCols;
		float[] narrow = look.bag ? COLLAR_BAG_X : COLLAR_X;
		int bands = narrow.length;
		for (int c = 0; c < n - 1; c++) {
			for (int b = 0; b < bands; b++) {
				for (int e = 0; e < 4; e++) {
					int col = e == 1 || e == 2 ? c + 1 : c, line = e < 2 ? b : b + 1;
					float u = (float) col / (n - 1);
					collarPoint(s, col, line, narrow);
					put(vc, pose, light, at[0], at[1], at[2], look.uv[0] + u * (look.uv[2] - look.uv[0]),
							look.uv[1] + (0.03f - 0.03f * line / bands) * (look.uv[3] - look.uv[1]), -body.rot[1], -body.rot[4], -body.rot[7], 0.98f);
				}
			}
		}
	}

	private static final float[] COLLAR_X = { 0.84f, 0.6f }, COLLAR_Y = { -0.046f, -0.037f }, COLLAR_Z = { 0.11f, 0.005f };
	private static final float[] COLLAR_BAG_X = { 0.8f, 0.6f };

	/** Collar line 0 is the cape's own top edge, the last lies on the shoulders. */
	private void collarPoint(ClothSim s, int col, int line, float[] narrow) {
		if (line == 0) {
			at[0] = mx[col] + nx[col] * THICK / 2;
			at[1] = my[col] + ny[col] * THICK / 2;
			at[2] = mz[col] + nz[col] * THICK / 2;
			return;
		}
		int i = line - 1;
		float width = s.fabric().width() * 0.94f;
		float px = ((float) col / (s.fineCols - 1) - 0.5f) * width * narrow[i], py, pz;
		if (look.bag) {
			py = i == 0 ? look.pinY - 0.002f : -0.01f;
			pz = i == 0 ? 0.2f : 0f;
		} else {
			py = COLLAR_Y[i];
			pz = COLLAR_Z[i];
		}
		float[] r = body.rot;
		at[0] = body.x + r[0] * px + r[1] * py + r[2] * pz;
		at[1] = body.y + r[3] * px + r[4] * py + r[5] * pz;
		at[2] = body.z + r[6] * px + r[7] * py + r[8] * pz;
	}
}
