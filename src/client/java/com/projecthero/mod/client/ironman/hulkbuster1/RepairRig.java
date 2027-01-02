package com.projecthero.mod.client.ironman.hulkbuster1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.HulkbusterVeronicaClient;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.client.ironman.IronManHulkbusterModel;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.IronManDamageTiers;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;
import com.projecthero.mod.ironman.hulkbuster1.RepairTime;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopClip;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Hulkbuster I's repair drone at work on a worn suit ({@link RepairTime}); v0.18.12: on all six parts: it fits a new arm or leg on
 * piece by piece where the old one has dropped. The whole thing hangs on the chest bone as it is drawn,
 * so it follows the suit walking about; it is drawn right after the body, or by the pod itself when the body isn't drawn (first person).
 * While the chest / helmet is open the body leaves those faces out and the clip's plates are there instead, over a closed box of machinery:
 * the pilot is never seen. A plate that has been let go belongs to the world: it falls and lies where it lands.
 */
public final class RepairRig {
	private static final ResourceLocation ATLAS = ProjectHeroMod.id("textures/armor/hulkbuster_1_repair.png"),
			ATLAS_GLOW = ProjectHeroMod.id("textures/armor/hulkbuster_1_repair_glowmask.png"),
			SKIN_GLOW = ProjectHeroMod.id("textures/armor/hulkbuster_body_glowmask.png");
	private static final float PX = 1f / 16f;
	/** Blocks / tick² the torn-off plates fall with; how thick they lie. */
	private static final double GRAVITY = 0.024, LIES = 0.06;

	private RepairRig() {
	}

	/** One repair this frame. {@code t} = clip time (under 0 while the pod still comes down); {@code open} = the old piece is still the suit's. */
	public record Job(HulkbusterPodEntity pod, WorkshopClip.Track track, float t, boolean open) {
		public boolean limb() {
			return pod.part() > HulkbusterParts.TORSO;
		}

		public boolean chest() {
			return pod.part() == HulkbusterParts.TORSO;
		}

		/** Are the plates of {@code part} the clip's, not the body's? */
		public boolean owns(int part) {
			return open && t >= 0f && pod.part() == part;
		}
	}

	/** A plate in the world after it was let go: its middle and its shape's turn then, and where it comes to lie. */
	private static final class Drop {
		final WorkshopClip.Shape shape;
		final Vector3f mid;
		final Matrix3f turn;
		final Vec3 from, out;
		final Quaternionf flat;
		final double floor;
		final float at;
		boolean landed;

		Drop(WorkshopClip.Shape shape, Vector3f mid, Matrix3f turn, Vec3 from, Vec3 out, Quaternionf flat, double floor, float at) {
			this.shape = shape;
			this.mid = mid;
			this.turn = turn;
			this.from = from;
			this.out = out;
			this.flat = flat;
			this.floor = floor;
			this.at = at;
		}
	}

	/** Per pod id: its fallen plates, the last tick heard, when the body last drew it. Client only; let go with the pod. */
	private static final Map<Integer, Map<String, Drop>> DROPS = new HashMap<>();
	private static final Map<Integer, Float> HEARD = new HashMap<>();
	private static final Map<Integer, Long> DRAWN = new HashMap<>();

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(RepairRig::tick);
		HudRenderCallback.EVENT.register((g, delta) -> {
			float dark = visorDark(Minecraft.getInstance(), delta.getGameTimeDeltaPartialTick(false));
			if (dark > 0.01f) {
				g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(dark * 255f) << 24 | 0x02060a);
			}
		});
	}

	public static void clear() {
		DROPS.clear();
		HEARD.clear();
		DRAWN.clear();
	}

	/** The repair running on {@code p}'s suit, or null. */
	@Nullable
	public static Job on(@Nullable Entity p, float partial) {
		if (!(p instanceof Player player) || !(p.level() instanceof ClientLevel level) || !HulkbusterParts.wearing(player)) {
			return null;
		}
		for (Entity e : level.entitiesForRendering()) {
			if (e instanceof HulkbusterPodEntity pod && pod.repairsInPlace() && pod.targetId() == p.getId()) {
				float t = pod.age(partial) - RepairTime.START;
				if (t < RepairTime.end(pod.part())) {
					boolean open = (HulkbusterParts.brokenPieces(player.getItemBySlot(EquipmentSlot.CHEST)) & 1 << pod.part()) != 0;
					return new Job(pod, WorkshopClip.repair(pod.part()), t, open);
				}
			}
		}
		return null;
	}

	/** How still (0..1) the helmet is held while the pod has hold of it. */
	public static float holdsHead(@Nullable Job j) {
		return j == null || j.pod.part() != HulkbusterParts.HEAD ? 0f : ease((j.t - 8f) / 8f) * (1f - ease((j.t - RepairTime.LET_GO) / 8f));
	}

	/** How far (degrees, + = forward) the suit is rocked by the pulls and presses, and slumped until its lights are back. */
	public static float rock(@Nullable Job j) {
		if (j == null || j.t < 0f || j.limb()) {
			return 0f;
		}
		float r = 0f;
		for (WorkshopClip.Hit h : j.track.hits) {
			float d = j.t - h.at(), way = switch (h.kind()) {
				case "pull" -> 1f;
				case "dock", "fit" -> -1f;
				default -> 0f;
			};
			if (way != 0f && d > 0f && d < 24f) {
				r += way * 1.5f * h.power() * (d < 1.5f ? d / 1.5f : Mth.cos((d - 1.5f) / 10f * Mth.TWO_PI) * (float) Math.exp(-(d - 1.5f) * 0.26f));
			}
		}
		return r + 3f * ease(j.t / 14f) * (1f - ease((j.t - RepairTime.HOME) / 6f));
	}

	/** How still (0..1) the suit stands, and the new limb hangs, while the drone fits it: from when it has hold of the chest until it lets go. */
	public static float still(@Nullable Job j) {
		return j == null || !j.limb() ? 0f : ease((j.t - 10f) / 9f) * (1f - ease((j.t - RepairTime.letGo(j.pod.part())) / 10f));
	}

	/** How far (0..1) {@code p}'s suit is standing on one leg and its hip jet: from the old leg dropping until the new one is whole. */
	public static float legGone(Player p, float partial) {
		int legs = 1 << HulkbusterParts.LLEG | 1 << HulkbusterParts.RLEG;
		if ((HulkbusterParts.missingPieces(p.getItemBySlot(EquipmentSlot.CHEST)) & legs) == 0) {
			return 0f;
		}
		HulkbusterPodEntity pod = com.projecthero.mod.client.ironman.HulkbusterVeronicaClient.partPod(p);
		if (pod == null || (1 << pod.part() & legs) == 0) {
			return 1f;
		}
		float t = pod.age(partial);
		return 1f - ease((t - RepairTime.done(pod.part()) + 20f) / 10f);
	}

	private static float ease(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	// ------------------------------------------------------------------ drawing

	/** After the body: {@code chest} is its chest bone as drawn (model blocks; GeckoLib mirrors x). */
	public static void afterBody(Job j, Matrix4f chest, MultiBufferSource buffers, int light, float partial) {
		DRAWN.put(j.pod.getId(), System.nanoTime());
		render(j, new Matrix4f(chest).scale(-PX, PX, PX), buffers, light, partial, false);
	}

	/** From the pod's renderer ({@code pose} at the pod's own drawn position {@code at}): only when nothing draws the body just now. */
	public static void alone(HulkbusterPodEntity pod, Vec3 at, PoseStack pose, MultiBufferSource buffers, int light, float partial) {
		Entity e = pod.level().getEntity(pod.targetId());
		Job j = on(e, partial);
		if (j == null || j.pod != pod) {
			return;
		}
		Long drawn = DRAWN.get(pod.getId());
		Minecraft mc = Minecraft.getInstance();
		boolean inside = e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
		if (!inside && drawn != null && System.nanoTime() - drawn < 150_000_000L) {
			return;
		}
		if (inside && j.pod.part() == HulkbusterParts.HEAD) {
			return; // it works behind and over the pilot's own eyes: the visor flickers instead
		}
		Player p = (Player) e;
		Vec3 feet = p.getPosition(partial).subtract(at);
		Matrix4f base = new Matrix4f(pose.last().pose()).translate((float) feet.x, (float) feet.y, (float) feet.z)
				.rotateY((180f - Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot)) * Mth.DEG_TO_RAD).scale(-PX, PX, PX);
		render(j, base, buffers, light, partial, inside);
	}

	private static void render(Job j, Matrix4f base, MultiBufferSource buffers, int light, float partial, boolean inside) {
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		float t = Math.max(0f, j.t);
		// it comes down beside the suit and swings over to it
		float off = 1f - RepairTime.swing(j.t);
		Matrix4f podBase = base;
		if (off > 0f) {
			float[] first = null;
			for (WorkshopClip.Placed q : j.track.play(0f)) {
				if (q.shape().name().equals("pod")) {
					first = q.matrix();
				}
			}
			Vector3f start = base.transformPosition(first[3], first[7], first[11], new Vector3f());
			Vec3 real = j.pod.podAt(Math.min(j.pod.age(partial), RepairTime.START), partial).subtract(cam);
			podBase = new Matrix4f().translation((float) (real.x - start.x) * off, (float) (real.y - start.y) * off, (float) (real.z - start.z) * off).mul(base);
		}
		List<WorkshopClip.Placed> all = j.track.play(t);
		List<WorkshopClip.Shape> old = new ArrayList<>(), rest = new ArrayList<>();
		List<Matrix4f> oldAt = new ArrayList<>(), restAt = new ArrayList<>();
		Matrix4f podAt = null;
		for (WorkshopClip.Placed q : all) {
			String n = q.shape().name();
			boolean was = n.contains(".old_"), fresh = n.contains(".new_"), under = n.startsWith("bay") || n.startsWith("core");
			if ((was || under) && (!j.open || j.t < 0f) || fresh && !j.open && j.t > RepairTime.home(j.pod.part()) - 9 || n.equals("bolt") && (!j.open || j.t < 0f)) {
				continue; // the body's own plates are there
			}
			Matrix4f m = new Matrix4f(was || under || n.equals("bolt") ? base : podBase).mul(WorkshopRenderer.matrix(q.matrix()));
			if (n.equals("pod")) {
				podAt = m;
			}
			if (inside) { // from behind the visor: no plates or machinery right under the lens
				if (under || n.equals("bolt")) {
					continue;
				}
				Vector3f mid = middle(q.shape());
				if ((was || fresh) && m.transformPosition(mid).length() < 0.85f) {
					continue;
				}
			}
			(was ? old : rest).add(q.shape());
			(was ? oldAt : restAt).add(m);
		}
		List<WorkshopClip.Shape> down = new ArrayList<>();
		List<Matrix4f> downAt = new ArrayList<>();
		if (j.open || !DROPS.getOrDefault(j.pod.getId(), Map.of()).isEmpty()) {
			fallen(j, base, cam, down, downAt);
		}
		int own = IronManDamageTiers.tier(HulkbusterParts.integrityFraction((Player) j.pod.level().getEntity(j.pod.targetId())));
		draw(old, oldAt, IronManDamageTiers.MAX_TIER, j, t, buffers, light, true);
		draw(down, downAt, IronManDamageTiers.MAX_TIER, j, t, buffers, light, false); // dead metal: no lights
		draw(rest, restAt, own, j, t, buffers, light, true);
		new RepairFx(j, t, podAt, base).draw(buffers, WorkshopRenderer.daylight(j.pod.level(), j.pod), inside);
	}

	private static void draw(List<WorkshopClip.Shape> shapes, List<Matrix4f> at, int tier, Job j, float t, MultiBufferSource buffers, int light, boolean lit) {
		if (shapes.isEmpty()) {
			return;
		}
		WorkshopClip.Shape[] s = shapes.toArray(WorkshopClip.Shape[]::new);
		Matrix4f[] m = at.toArray(Matrix4f[]::new);
		ResourceLocation skin = IronManBattleDamage.hulkbusterBody(tier, false), glow = IronManBattleDamage.hulkbusterBody(tier, true);
		WorkshopRenderer.pass(s, m, s.length, buffers.getBuffer(RenderType.entityCutoutNoCull(skin == null ? IronManHulkbusterModel.TEXTURE : skin)), light, true, null, t);
		WorkshopRenderer.pass(s, m, s.length, buffers.getBuffer(RenderType.entityCutoutNoCull(ATLAS)), light, false, null, t);
		if (!lit) {
			return;
		}
		WorkshopRenderer.pass(s, m, s.length, buffers.getBuffer(RenderType.eyes(glow == null ? SKIN_GLOW : glow)), LightTexture.FULL_BRIGHT, true, j.track, t);
		WorkshopRenderer.pass(s, m, s.length, buffers.getBuffer(RenderType.eyes(ATLAS_GLOW)), LightTexture.FULL_BRIGHT, false, j.track, t);
	}

	private static final Map<WorkshopClip.Shape, Vector3f> MIDDLE = new java.util.IdentityHashMap<>();

	private static Vector3f middle(WorkshopClip.Shape s) {
		return new Vector3f(MIDDLE.computeIfAbsent(s, k -> {
			Vector3f sum = new Vector3f();
			for (WorkshopClip.Quad q : k.quads()) {
				for (int i = 0; i < 4; i++) {
					sum.add(q.pos()[i * 3], q.pos()[i * 3 + 1], q.pos()[i * 3 + 2]);
				}
			}
			return sum.div(k.quads().size() * 4f);
		}));
	}

	/** The plates it has let go of: each falls from where it was that moment, turns flat, bounces once and lies there. */
	private static void fallen(Job j, Matrix4f base, Vec3 cam, List<WorkshopClip.Shape> shapes, List<Matrix4f> at) {
		Map<String, Drop> mine = DROPS.computeIfAbsent(j.pod.getId(), k -> new HashMap<>());
		for (WorkshopClip.Track.Last l : j.track.ends(".old_")) {
			if (j.t <= l.at() || mine.containsKey(l.shape().name())) {
				continue;
			}
			Matrix4f m = new Matrix4f(base).mul(WorkshopRenderer.matrix(l.matrix()));
			Vector3f mid = middle(l.shape()), here = m.transformPosition(mid, new Vector3f()), feet = base.transformPosition(0f, mid.y, 0f, new Vector3f());
			Matrix3f turn = m.get3x3(new Matrix3f());
			float[] n = l.shape().quads().get(0).normal();
			Vector3f up = turn.transform(n[0], n[1], n[2], new Vector3f()).normalize();
			Vec3 from = cam.add(here.x, here.y, here.z), out = new Vec3(here.x - feet.x, 0, here.z - feet.z);
			out = out.lengthSqr() < 1.0e-4 ? Vec3.ZERO : out.normalize().scale(0.03);
			HitResult hit = j.pod.level().clip(new ClipContext(from, from.add(out.x * 8, -24, out.z * 8), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, j.pod));
			mine.put(l.shape().name(), new Drop(l.shape(), mid, turn, from, out, new Quaternionf().rotationTo(up, new Vector3f(0f, up.y < 0f ? -1f : 1f, 0f)),
					hit.getType() == HitResult.Type.MISS ? from.y - 200 : hit.getLocation().y + LIES, l.at()));
		}
		float left = 1f - ease((j.t - RepairTime.end(j.pod.part()) + 8f) / 8f);
		for (Drop d : mine.values()) {
			float s = j.t - d.at;
			double fall = Math.sqrt(2 * Math.max(0.01, d.from.y - d.floor) / GRAVITY), e = Math.min(s, fall), y = d.from.y - GRAVITY / 2 * e * e, b = s - fall;
			if (b > 0) {
				y = d.floor + Math.max(0, 0.07 * b - GRAVITY / 2 * b * b);
				if (!d.landed) {
					d.landed = true;
					j.pod.level().playLocalSound(d.from.x, d.floor, d.from.z, IronManSuitUpSounds.PIECE_HIT, SoundSource.PLAYERS, 0.7f, 0.75f, false);
				}
			}
			double k = Math.min(s, fall + 4);
			Matrix4f m = new Matrix4f().translation((float) (d.from.x + d.out.x * k - cam.x), (float) (y - cam.y), (float) (d.from.z + d.out.z * k - cam.z))
					.rotate(new Quaternionf().slerp(d.flat, ease((float) (s / Math.min(fall, 24))))).mul(new Matrix4f(d.turn)).scale(left).translate(-d.mid.x, -d.mid.y, -d.mid.z);
			if (left > 0.02f) {
				shapes.add(d.shape);
				at.add(m);
			}
		}
	}

	// ------------------------------------------------------------------ each tick: what is heard

	private static void tick(Minecraft mc) {
		if (mc.level == null) {
			clear();
			return;
		}
		if (mc.isPaused()) {
			return;
		}
		for (Player p : mc.level.players()) {
			Job j = on(p, 0f);
			if (j == null) {
				continue;
			}
			Float was = HEARD.put(j.pod.getId(), j.t);
			float last = was == null ? j.t - 1f : was;
			for (WorkshopClip.Cue c : j.track.cues) {
				if (c.at() > last && c.at() <= j.t) {
					play(j, p, c);
				}
			}
		}
		HEARD.keySet().removeIf(id -> mc.level.getEntity(id) == null);
		DROPS.keySet().removeIf(id -> mc.level.getEntity(id) == null);
		DRAWN.keySet().removeIf(id -> mc.level.getEntity(id) == null);
	}

	private static void play(Job j, Player p, WorkshopClip.Cue c) {
		SoundEvent s;
		float volume = 0.7f, pitch = 1f;
		switch (c.slot()) {
			case "in" -> s = IronManSuitUpSounds.HB_FLY;
			case "out" -> {
				s = IronManSuitUpSounds.HB_FLY;
				pitch = 0.95f;
			}
			case "dock" -> s = IronManSuitUpSounds.HB_LOCK;
			case "bolt" -> {
				s = IronManSuitUpSounds.HB_RATCHET;
				volume = 0.45f;
				pitch = 1.35f;
			}
			case "servo" -> {
				s = IronManSuitUpSounds.HB_SERVO;
				volume = 0.5f;
				pitch = 1.2f;
			}
			case "tear" -> {
				s = IronManSuitUpSounds.LOCK_HEAVY;
				pitch = 0.7f;
			}
			case "core" -> s = IronManSuitUpSounds.HB_CHARGE;
			case "fit" -> {
				s = IronManSuitUpSounds.HB_LOCK;
				volume = 0.85f;
				pitch = 0.85f;
			}
			case "weld" -> {
				s = SoundEvents.FIRE_AMBIENT;
				volume = 0.6f;
				pitch = 1.9f;
			}
			case "power" -> {
				s = j.chest() ? IronManSuitUpSounds.REACTOR_ON : IronManSounds.POWER_UP;
				volume = 0.85f;
			}
			default -> {
				return;
			}
		}
		Vec3 at = com.projecthero.mod.ironman.hulkbuster1.WorkshopRoom.world(p.position(), p.yBodyRot, c.pos()[0], c.pos()[1], c.pos()[2]);
		p.level().playLocalSound(at.x, at.y, at.z, s, SoundSource.PLAYERS, volume * c.volume(), pitch * (0.97f + 0.06f * p.level().random.nextFloat()), false);
	}

	/** First person, the helmet: the picture stutters as the old faceplate goes and again as the new one shuts. */
	private static float visorDark(Minecraft mc, float partial) {
		if (mc.player == null || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != mc.player) {
			return 0f;
		}
		Job j = on(mc.player, partial);
		if (j == null || j.pod.part() != HulkbusterParts.HEAD || !j.open) {
			return 0f;
		}
		float t = j.t, near = Math.max(1f - Math.abs(t - 30f) / 5f, 1f - Math.abs(t - 86f) / 9f);
		if (near <= 0f) {
			return 0f;
		}
		int step = (int) (t * 0.9f);
		float r = (step * 7919 & 15) / 15f;
		return 0.38f * ease(near) * (0.35f + 0.65f * r);
	}
}
