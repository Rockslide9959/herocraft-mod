package com.projecthero.mod.client.ironman.hulkbuster1;

import java.util.HashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import com.projecthero.mod.client.quirk.QuirkCameraFx;
import com.projecthero.mod.ironman.entity.HulkbusterPodEntity;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopClip;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopRoom;
import com.projecthero.mod.ironman.hulkbuster1.WorkshopTime;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster I: this client's side of every suit-up and take-off in view -- one smooth clock each, what is heard and shaken on
 * the way, how the pilot is held and where the first person eyes are.
 */
public final class WorkshopView {
	private static final double PILOT_EYES = 1.62;
	private static final double SUIT_EYES = PILOT_EYES * IronManSuits.MARK_8.scale();
	/** The finished suit's picture is held at most this long for the worn suit's size to arrive. */
	private static final double HOLD_TICKS = 10.0;
	private static final float THIRD_PERSON_TICKS = 14f;
	/** The pod had to come from another side: the view is brought round to face out of it, over this long. */
	private static final int TURN_TICKS = 16;
	private static final float TURN_FROM = 20f;

	/** One suit-up or take-off being watched. */
	static final class Watch {
		final HulkbusterPodEntity pod;
		/** World time as this clip sees it: runs evenly, drifts gently to the world's. */
		double clock;
		private float heard;
		/** Suit-up: the worn suit has taken over. */
		boolean released;
		private int age;
		private float turn;
		/** Blocks of air over the pilot (dust falls out of the ceiling the pod comes through); -1 = open sky. */
		final float ceiling;

		Watch(HulkbusterPodEntity pod, long now) {
			this.pod = pod;
			clock = now;
			heard = up() ? -1f : track().length + 1f;
			ceiling = ceiling(pod);
		}

		boolean up() {
			return pod.goingOn();
		}

		WorkshopClip.Track track() {
			return pod.track();
		}

		float time(float partial) {
			return pod.clip(clock + partial);
		}

		boolean air() {
			return pod.plan().variant() == WorkshopClip.AIR || pod.plan().variant() == WorkshopClip.HOVER;
		}

		/** Is the pilot (or the suit with them in it) drawn by the clip at {@code t}? */
		boolean holds(float t) {
			return up() ? !released : t <= track().end && t > WorkshopTime.releaseAt(false, track());
		}
	}

	private static final Map<Integer, Watch> WATCHES = new HashMap<>(); // by the pilot's entity id
	private static ClientLevel level;

	private WorkshopView() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(WorkshopView::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
	}

	private static void clear() {
		WATCHES.clear();
		level = null;
	}

	static @Nullable Watch of(HulkbusterPodEntity pod) {
		Watch w = WATCHES.get(pod.targetId());
		if (w == null || w.pod != pod) {
			if (!pod.workshop() || w != null && !w.pod.isRemoved() && w.pod.getId() > pod.getId()) {
				return null; // an older pod on its way out: the newer one has the pilot
			}
			w = new Watch(pod, pod.level().getGameTime());
			WATCHES.put(pod.targetId(), w);
		}
		return w;
	}

	/** The suit-up or take-off this player is being held for, or null. */
	private static @Nullable Watch holding(@Nullable Entity p, float partial) {
		if (WATCHES.isEmpty() || !(p instanceof Player) || !p.level().isClientSide()) {
			return null;
		}
		Watch w = WATCHES.get(p.getId());
		return w == null || w.pod.isRemoved() || !w.holds(w.time(partial)) ? null : w;
	}

	/** Is the clip drawing this player (as the pilot, or shut inside the suit)? */
	public static boolean active(@Nullable Entity p) {
		return holding(p, 0f) != null;
	}

	/** No suit readouts before its eyes light / after they go out. */
	public static boolean dark(@Nullable Player p) {
		Watch w = holding(p, 0f);
		return w != null && w.time(0f) < w.track().eyes + (w.up() ? 2f : 0f);
	}

	/** The pilot stands still: every movement key is held off. */
	public static boolean locks(@Nullable Player p) {
		Watch w = holding(p, 0f);
		return w != null && WorkshopTime.held(w.time(0f), w.up(), w.track());
	}

	public static boolean hovering(Player p) {
		Watch w = holding(p, 0f);
		return w != null && w.pod.plan().hovering();
	}

	private static float ceiling(HulkbusterPodEntity pod) {
		Vec3 at = WorkshopRoom.world(pod.hold(), pod.buildYaw(), 0, 0, 29);
		net.minecraft.core.BlockPos.MutableBlockPos b = new net.minecraft.core.BlockPos.MutableBlockPos();
		for (int y = 4; y < 24; y++) {
			b.set(at.x, at.y + y, at.z);
			if (!pod.level().getBlockState(b).getCollisionShape(pod.level(), b).isEmpty()) {
				return b.getY() - (float) at.y;
			}
		}
		return -1f;
	}

	private static void tick(Minecraft mc) {
		if (mc.level != level) {
			clear();
			level = mc.level;
		}
		if (mc.level == null || mc.isPaused()) {
			return;
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof HulkbusterPodEntity pod && pod.workshop()) {
				of(pod);
			}
		}
		WATCHES.values().removeIf(w -> w.pod.isRemoved());
		for (Watch w : WATCHES.values()) {
			w.clock += 1.0;
			double off = mc.level.getGameTime() - w.clock;
			w.clock += Math.abs(off) > 20 ? off : off * 0.1;
			float t = w.time(0f);
			Entity e = mc.level.getEntity(w.pod.targetId());
			if (w.up() && !w.released && t >= w.track().end) {
				w.released = !(e instanceof Player p) || p.getScale() >= IronManSuits.MARK_8.scale() - 0.01f || w.pod.clip(w.clock - HOLD_TICKS) >= w.track().end;
			}
			if (e instanceof Player p && w.holds(t)) {
				p.yBodyRot = p.yBodyRotO = w.pod.buildYaw();
				if (p == mc.player) {
					bringRound(w, p);
				}
			}
			beats(mc, w, t);
		}
	}

	/** Their view is still coming round: their own arms would only sweep across it. */
	static boolean turning(Watch w) {
		return w.turn != 0f && w.age <= TURN_TICKS;
	}

	/** Away from the wall it found behind them: they look the way they will step out. After that the view is theirs again. */
	private static void bringRound(Watch w, Player p) {
		if (w.age == 0) {
			float off = Mth.wrapDegrees(w.pod.buildYaw() - p.getYRot());
			w.turn = Math.abs(off) > TURN_FROM ? off : 0f;
		}
		if (w.age < TURN_TICKS && w.turn != 0f) {
			p.setYRot(p.getYRot() + w.turn * (ease(w.age + 1, 0, TURN_TICKS) - ease(w.age, 0, TURN_TICKS)));
		}
		w.age++;
	}

	/** Sounds and shakes whose moment has come. */
	private static void beats(Minecraft mc, Watch w, float t) {
		float was = w.heard;
		w.heard = t;
		if (Math.abs(t - was) > 12f && was >= 0f && was <= w.track().length) {
			return; // it was cut short: no rush of everything in between
		}
		for (WorkshopClip.Cue cue : w.track().cues) {
			if (passed(cue.at(), was, t, w.up())) {
				WorkshopSounds.play(w, cue);
			}
		}
		if (mc.player == null) {
			return;
		}
		for (WorkshopClip.Hit hit : w.track().hits) {
			if (hit.power() >= 0.5f && passed(hit.at(), was, t, w.up())) {
				double d = mc.player.getId() == w.pod.targetId() ? 0.0 : mc.player.position().distanceTo(w.pod.hold());
				float k = (float) Math.max(0.0, 1.0 - d / 20.0) * hit.power() * (w.up() ? 1f : 0.45f);
				QuirkCameraFx.shake(0.2f * k, 6);
			}
		}
	}

	private static boolean passed(float at, float was, float t, boolean up) {
		return up ? at > was && at <= t : at < was && at >= t;
	}

	static float ease(float t, float from, float to) {
		float x = Mth.clamp((t - from) / (to - from), 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	// ------------------------------------------------------------------ the pilot

	/** The clip's matrix for the pilot's whole body, or null (not held, or shut inside). */
	static float @Nullable [] pilot(Entity p, float partial) {
		Watch w = holding(p, partial);
		return w == null || shut(w, w.time(partial)) ? null : w.track().pilot(WorkshopClip.PILOT, w.time(partial));
	}

	static float yaw(Entity p, float partial, float otherwise) {
		Watch w = holding(p, partial);
		return w == null ? otherwise : w.pod.buildYaw();
	}

	static boolean shut(Watch w, float t) {
		return t >= w.track().visor;
	}

	/** From the model's own animation: held in the pod the limbs go where the clip has them. */
	public static void pose(Entity entity, HumanoidModel<?> m) {
		if (WATCHES.isEmpty()) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
		Watch w = holding(entity, partial);
		if (w == null || shut(w, w.time(partial))) {
			return;
		}
		float t = w.time(partial);
		limb(m.head, w.track().pilot(WorkshopClip.HEAD, t), 0f, 0f);
		m.hat.copyFrom(m.head);
		limb(m.rightArm, w.track().pilot(WorkshopClip.ARM_R, t), -5f, 2f);
		limb(m.leftArm, w.track().pilot(WorkshopClip.ARM_L, t), 5f, 2f);
		limb(m.rightLeg, w.track().pilot(WorkshopClip.LEG_R, t), -1.9f, 12f);
		limb(m.leftLeg, w.track().pilot(WorkshopClip.LEG_L, t), 1.9f, 12f);
		limb(m.body, w.track().pilot(WorkshopClip.BODY, t), 0f, 0f);
		if (WorkshopRenderer.inside) {
			m.head.visible = m.hat.visible = false; // the lens is in it
		}
	}

	/** The model is every player's: after the pilot all its parts are their own size again. */
	static void whole(net.minecraft.client.model.PlayerModel<?> m) {
		for (ModelPart p : new ModelPart[] { m.head, m.hat, m.body, m.jacket, m.rightArm, m.leftArm, m.rightSleeve, m.leftSleeve, m.rightLeg, m.leftLeg, m.rightPants, m.leftPants }) {
			p.xScale = p.yScale = p.zScale = 1f;
		}
	}

	private static void limb(ModelPart part, float @Nullable [] m, float x, float y) {
		if (m == null) { // shut inside its armour: gone, and what is worn or held on it with it ({@link #whole} puts it back)
			part.xScale = part.yScale = part.zScale = 0f;
			return;
		}
		// the model's space is the clip's with y turned over
		Matrix3f r = new Matrix3f(m[0], -m[4], m[8], -m[1], m[5], -m[9], m[2], -m[6], m[10]);
		Vector3f size = r.getScale(new Vector3f()); // a little smaller in the helmet, the legs cut short inside their armour
		part.xScale = size.x;
		part.yScale = size.y;
		part.zScale = size.z;
		r.scale(1f / size.x, 1f / size.y, 1f / size.z);
		Vector3f e = r.getEulerAnglesZYX(new Vector3f());
		part.setPos(x, y, 0f);
		part.setRotation(e.x, e.y, e.z);
	}

	// ------------------------------------------------------------------ cameras

	/** First person: where the eyes are in the world; null = leave the camera alone. */
	public static @Nullable Vec3 eyes(Player p, float partial) {
		Watch w = holding(p, partial);
		if (w == null) {
			return null;
		}
		float t = w.time(partial);
		float[] m = w.track().pilot(WorkshopClip.EYE, t);
		if (m == null) {
			return null;
		}
		Vec3 eye = WorkshopRoom.world(w.pod.hold(), w.pod.buildYaw(), m[3], m[7], m[11]);
		if (!w.up() && !shut(w, t)) {
			// set down: over to the pilot's own eyes as they are let go
			float from = WorkshopTime.releaseAt(false, w.track());
			eye = p.getPosition(partial).add(0, PILOT_EYES, 0).lerp(eye, ease(t, from, from + 6f));
		}
		return eye;
	}

	/** Third person: 0 = the pilot's own view, 1 = the shut suit's (further back, as high as its eyes); -1 = not held. */
	public static float wide(Player p, float partial) {
		Watch w = holding(p, partial);
		if (w == null) {
			return -1f;
		}
		float t = w.time(partial);
		return w.up() ? ease(t, 0f, THIRD_PERSON_TICKS) : ease(t, WorkshopTime.releaseAt(false, w.track()), WorkshopTime.releaseAt(false, w.track()) + 2f * THIRD_PERSON_TICKS);
	}

	/** Third person: how far back, for the shut suit. */
	public static float wideDistance(float wide) {
		return Mth.lerp(wide, 4f, 4f * (float) IronManSuits.MARK_8.scale());
	}

	public static double wideEyes(float wide) {
		return Mth.lerp(wide, PILOT_EYES, SUIT_EYES);
	}

	static Vec3 world(Watch w, float[] p) {
		return WorkshopRoom.world(w.pod.hold(), w.pod.buildYaw(), p[0], p[1], p[2]);
	}
}
