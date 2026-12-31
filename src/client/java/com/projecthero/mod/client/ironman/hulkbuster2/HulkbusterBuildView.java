package com.projecthero.mod.client.ironman.hulkbuster2;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.client.quirk.QuirkCameraFx;
import com.projecthero.mod.client.ironman.IronManSentryClient;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterBuild;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterUplink;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterWall;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2: this client's side of every suit-up / suit-down in view -- one smooth clock each, what is heard and shaken on
 * the way, and where the first person eyes are. The picture is held on its last frame until the suit's real size has arrived, so the
 * pieces turn into the worn suit without a step.
 */
public final class HulkbusterBuildView {
	/** The worn suit's eyes: a player's at twice the size. */
	static final double SUIT_EYES = 1.62 * EraThree.HULKBUSTER_SCALE, PILOT_EYES = 1.62;
	/** The first person view stays put this long after the end (vanilla eases the eye height in). */
	private static final int EYES_SETTLE_TICKS = 10;
	/** Smoke, dust and sparks burn out after the pieces have become the worn suit. */
	private static final int EMBERS_TICKS = 30;
	private static final float THIRD_PERSON_TICKS = 14f;
	/** This far from the parked suit's middle a stepping pilot has their feet on the ground (blocks). */
	private static final double STEP_CLEAR = 1.2;

	/** One build being watched. */
	static final class Watch {
		HulkbusterBuild build;
		/** Game time as this clip sees it: runs evenly, drifts gently to the world's. */
		double clock;
		float heard;
		/** Suit-down: which way the body stood when it began, against the clip. */
		float startTurn;
		boolean released;
		/** Where it is happening. */
		Vec3 at;
		int releasedFor;
		/** First person: where the mouse was when the view began to follow the pieces; NaN = not yet. */
		float lookYaw = Float.NaN, lookPitch;
		/** Ticks since the pilot took the view back with the mouse (0 = they have not). */
		int ownLook;
		/** What the pilot wears under it (head, chest, legs, feet), or null. */
		private net.minecraft.nbt.CompoundTag innerTag;
		private net.minecraft.world.item.ItemStack @Nullable [] inner;

		/** Kept once seen: at the end of a suit-down it is handed back while the last picture is still up. */
		net.minecraft.world.item.ItemStack @Nullable [] inner(Player p) {
			net.minecraft.nbt.CompoundTag t = p.getAttached(com.projecthero.mod.attachment.ModAttachments.HULKBUSTER_INNER_SUIT);
			if (t != null && t != innerTag && !t.isEmpty()) {
				innerTag = t;
				inner = new net.minecraft.world.item.ItemStack[4];
				for (int i = 0; i < 4; i++) {
					inner[i] = com.projecthero.mod.ironman.HulkbusterInnerSuit.stashed(p, i);
				}
			}
			return inner;
		}

		private final Map<Integer, HulkbusterClip.Frame> frames = new LinkedHashMap<>() {
			@Override
			protected boolean removeEldestEntry(Map.Entry<Integer, HulkbusterClip.Frame> e) {
				return size() > 80;
			}
		};

		Watch(HulkbusterBuild b, long now, Player p) {
			build = b;
			clock = now;
			at = p.position();
			heard = b.up() ? -1f : HulkbusterClip.get().length + 1f;
			startTurn = b.up() ? 0f : Mth.wrapDegrees(p.yBodyRot - b.yaw());
		}

		/** With nobody in it ({@link HulkbusterCarried}). */
		Watch(HulkbusterBuild b, long now, Vec3 at) {
			build = b;
			clock = now;
			this.at = at;
			heard = b.up() ? -1f : HulkbusterClip.get().length + 1f;
		}

		float time(float partial) {
			return build.clipTime(clock + partial);
		}

		float looseTime(float partial) {
			return build.looseTime(clock + partial);
		}

		HulkbusterClip.Track track() {
			return HulkbusterClip.get().track(build.up(), build.air());
		}

		/** A nearby moment for the trails (to a quarter tick, kept). */
		HulkbusterClip.Frame near(float t) {
			int k = Math.round(t * 4f);
			return frames.computeIfAbsent(k, q -> {
				HulkbusterClip.Frame f = HulkbusterClip.get().play(track(), q / 4f, null);
				HulkbusterBuildRenderer.underCeiling(HulkbusterClip.get(), f, build.headroom());
				return f;
			});
		}
	}

	private static final Map<UUID, Watch> WATCHES = new HashMap<>();
	private static ClientLevel level;

	private HulkbusterBuildView() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(HulkbusterBuildView::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(HulkbusterBuildRenderer::renderWorld);
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer players) {
				helper.register(new HulkbusterRepairLayer(players));
			}
		});
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((g, delta) -> { // the visor goes dark for a moment while it is changed
			Minecraft mc = Minecraft.getInstance();
			float dark = mc.player == null || !mc.options.getCameraType().isFirstPerson() ? 0f : HulkbusterSwapView.blackout(mc.player, delta.getGameTimeDeltaPartialTick(false));
			if (dark > 0f) {
				g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int) (dark * 255f) << 24 | 0x05080C);
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
	}

	private static void clear() {
		WATCHES.clear();
		HulkbusterCracks.clear();
		HulkbusterCarried.clear();
		com.projecthero.mod.client.ironman.extremis.SuitCarrierRenderer.clear();
		HulkbusterBuildRenderer.clear();
		HulkbusterSteps.clear();
		HulkbusterSwapView.clear();
		level = null;
	}

	/** The build to draw on this player now, or null (none, or the worn suit has taken over). */
	public static @Nullable Watch of(@Nullable Player p) {
		if (p == null || !p.level().isClientSide()) {
			return null;
		}
		HulkbusterBuild b = HulkbusterBuild.of(p);
		Watch w = WATCHES.get(p.getUUID());
		if (!b.active()) {
			return null;
		}
		if (w == null || w.build.start() != b.start() || w.build.kind() != b.kind()) {
			w = new Watch(b, p.level().getGameTime(), p);
			WATCHES.put(p.getUUID(), w);
		}
		if (!w.released) {
			w.at = p.position();
		}
		w.build = b;
		if (!w.released && w.build.over(w.clock)) {
			w.released = b.up() ? p.getScale() >= EraThree.HULKBUSTER_SCALE - 0.01f : !HulkbusterUplink.wearsPiece(p); // (they may be back in the suit they wore under it)
		}
		return w.released ? null : w;
	}

	/** Builds whose pieces are gone from the picture, their smoke not yet. */
	static java.util.List<Watch> embers() {
		return WATCHES.values().stream().filter(w -> w.released && w.releasedFor <= EMBERS_TICKS).toList();
	}

	/** Is this player's suit-up or suit-down on screen? */
	public static boolean active(@Nullable Player p) {
		return of(p) != null;
	}

	/** First person: has the helmet not lit up yet (or gone dark again)? No visor, no suit HUD until then. */
	public static boolean helmetDark(@Nullable Player p) {
		Watch w = of(p);
		return w != null && w.time(0f) < HulkbusterClip.get().beat("eyes") + 4f;
	}

	/** Pilot standing still: every movement key is held off. */
	public static boolean locks(@Nullable Player p) {
		Watch w = of(p);
		return w != null && !w.build.over(w.clock);
	}

	public static boolean hovering(Player p) {
		Watch w = of(p);
		return w != null && w.build.air();
	}

	private static void tick(Minecraft mc) {
		if (mc.level != level) {
			clear();
			level = mc.level;
		}
		if (mc.level == null || mc.isPaused()) {
			return;
		}
		HulkbusterCracks.tick(mc.level);
		HulkbusterCarried.tick(mc.level);
		for (AbstractClientPlayer p : mc.level.players()) {
			Watch w = of(p);
			if (w == null) {
				HulkbusterSwapView.tick(mc, p);
				HulkbusterSteps.tick(mc, p);
				continue;
			}
			w.clock += 1.0;
			double off = mc.level.getGameTime() - w.clock;
			w.clock += Math.abs(off) > 20 ? off : off * 0.1;
			float body = w.build.yaw() + turn(w, p, 0f);
			p.yBodyRot = body;
			p.yBodyRotO = body;
			beats(mc, p, w);
			if (p == mc.player) {
				if (Float.isNaN(w.lookYaw)) {
					w.lookYaw = p.getYRot();
					w.lookPitch = p.getXRot();
				}
				if (w.ownLook > 0 || w.build.rush() != 0L || Math.abs(Mth.wrapDegrees(p.getYRot() - w.lookYaw)) + Math.abs(p.getXRot() - w.lookPitch) > 2f) {
					w.ownLook++;
				}
			}
		}
		for (Iterator<Map.Entry<UUID, Watch>> it = WATCHES.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Watch> e = it.next();
			Watch w = e.getValue();
			Player p = mc.level.getPlayerByUUID(e.getKey());
			if (w.released) {
				w.clock += 1.0;
				w.releasedFor++;
			}
			if (p == null || !w.released && !HulkbusterBuild.of(p).active() || w.releasedFor > EMBERS_TICKS && !HulkbusterBuild.of(p).active()) {
				it.remove();
			}
		}
	}

	/** Sounds, shakes and cracks whose moment has come. */
	private static void beats(Minecraft mc, AbstractClientPlayer p, Watch w) {
		HulkbusterClip c = HulkbusterClip.get();
		boolean up = w.build.up();
		float t = w.time(0f), was = w.heard;
		w.heard = t;
		for (HulkbusterClip.Cue cue : c.cues) {
			float at = HulkbusterSounds.start(cue, up);
			if (up ? at > was && at <= t : at < was && at >= t) {
				HulkbusterSounds.play(p, w, cue, up);
			}
		}
		for (HulkbusterClip.Hit hit : c.hits) {
			if (!(up ? hit.at() > was && hit.at() <= t : hit.at() < was && hit.at() >= t)) {
				continue;
			}
			if (hit.power() >= 0.5f && mc.player != null) {
				double d = mc.player == p ? 0.0 : mc.player.distanceTo(p);
				float k = (float) Math.max(0.0, 1.0 - d / 24.0) * hit.power() * (up ? 1f : 0.45f);
				QuirkCameraFx.shake(0.32f * k * ("stamp".equals(hit.kind()) ? 1.7f : 1f), 8);
			}
			if (up && !w.build.air()) {
				HulkbusterCracks.landed(p, w, hit);
			}
		}
	}

	/** Degrees the shut suit has turned from the clip's own way towards where the pilot looks (only what the neck can't do). */
	static float turn(Watch w, Player p, float partial) {
		float t = w.time(partial), k = ease(t, 208f, 224f);
		if (k <= 0f) {
			return 0f;
		}
		if (!w.build.up()) {
			return w.startTurn * k;
		}
		float d = Mth.wrapDegrees(p.getViewYRot(partial) - w.build.yaw());
		return Math.copySign(Math.max(0f, Math.abs(d) - 45f), d) * k;
	}

	static float ease(float t, float from, float to) {
		float x = Mth.clamp((t - from) / (to - from), 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	// ------------------------------------------------------------------ cameras

	/** A point of the clip (units) in the world, from the player's feet. */
	static Vec3 fromFeet(float[] p, float yaw) {
		double r = Math.toRadians(yaw), x = p[0] * HulkbusterClip.UNIT, z = p[2] * HulkbusterClip.UNIT;
		// the clip faces -z with its right hand at -x: forward is (-sin, cos), right is (-cos, -sin)
		double fx = -Math.sin(r), fz = Math.cos(r), rx = -Math.cos(r), rz = -Math.sin(r);
		return new Vec3(fx * -z + rx * -x, p[1] * HulkbusterClip.UNIT, fz * -z + rz * -x);
	}

	/** First person: where the eyes are, from the feet; null = leave the camera alone. */
	public static @Nullable Vec3 eyes(Player p, float partial) {
		Watch w = of(p);
		if (w == null) {
			IronManSentryEntity s = IronManSentryClient.stepping(p);
			if (s != null) {
				double lift = stepLift(p, s, partial);
				return lift > 0.0 ? new Vec3(0, PILOT_EYES + lift, 0) : null;
			}
			Watch old = WATCHES.get(p.getUUID());
			return old != null && old.released && old.build.up() && p.getScale() > 1.9f && old.releasedFor <= EYES_SETTLE_TICKS && !p.isCrouching()
					? new Vec3(0, SUIT_EYES, 0) : null;
		}
		float t = w.time(partial);
		HulkbusterClip.Frame f = HulkbusterClip.get().play(w.track(), t, null);
		Vec3 seat = fromFeet(HulkbusterClip.pilotEyes(f), w.build.yaw());
		return seat.lerp(new Vec3(0, SUIT_EYES, 0), ease(t, 205f, HulkbusterClip.get().length));
	}

	/** Suit-up, first person: clip time, degrees to the right of the clip's own way, degrees down, how much of the view it takes. */
	private static final float[][] GLANCES = {
			{ 4, 0, 10, 0 }, { 18, 128, 38, 1 }, { 50, 134, 36, 1 }, // over the shoulder: the legs are built right behind the pilot
			{ 66, 0, 26, 1 }, { 88, 0, 34, 1 }, { 108, 0, 30, 1 }, // up into the seat, belly and chest close
			{ 116, 62, 14, 1 }, { 127, 62, 26, 1 }, { 134, -58, 14, 1 }, { 142, -58, 28, 1 }, // a hand into each gauntlet
			{ 154, 0, 6, 1 }, { 166, 0, 0, 0 } };

	/**
	 * First person suit-up: the way the eyes are led, {yaw, pitch}, so that the pilot sees the pieces come. Only the picture turns, never the
	 * player, and it ends the moment they move the mouse; null = they look where they look.
	 */
	public static float @Nullable [] glance(Player p, float yaw, float pitch, float partial) {
		Watch w = of(p);
		if (w == null || !w.build.up() || Float.isNaN(w.lookYaw)) {
			return null;
		}
		float t = w.time(partial), free = w.ownLook == 0 ? 1f : 1f - ease(w.ownLook + partial, 0f, 8f);
		float[] a = GLANCES[0], b = a;
		for (float[] g : GLANCES) {
			b = g;
			if (g[0] >= t) {
				break;
			}
			a = g;
		}
		if (free <= 0f || t <= GLANCES[0][0] || t >= GLANCES[GLANCES.length - 1][0]) {
			return null;
		}
		float k = ease(t, a[0], b[0]), much = Mth.lerp(k, a[3], b[3]) * free;
		float off = Mth.wrapDegrees(w.build.yaw() - yaw); // the clip's way is the way they stood
		return new float[] { yaw + (off + Mth.lerp(k, a[1], b[1])) * much, Mth.lerp(much, pitch, Mth.lerp(k, a[2], b[2])) };
	}

	/**
	 * Stepping into or out of the parked suit: how far up the pilot is drawn, blocks. Its chest is where they sit, so they hop up into it
	 * backwards and jump down out of it; the server only walks them along the ground.
	 */
	public static double stepLift(Player p, IronManSentryEntity s, float partial) {
		if (!HulkbusterWall.is(s)) {
			return 0.0;
		}
		double seat = HulkbusterClip.get().seat() * HulkbusterClip.UNIT;
		if (s.stepKind() == IronManSentryEntity.STEP_WRAP) {
			return seat;
		}
		if (s.stepKind() != IronManSentryEntity.STEP_IN && s.stepKind() != IronManSentryEntity.STEP_OUT) {
			return 0.0;
		}
		double d = p.getPosition(partial).subtract(s.getPosition(partial)).horizontalDistance() / STEP_CLEAR;
		return d >= 1.0 ? 0.0 : seat * (1.0 - d * d);
	}

	/** Third person: 0 = the pilot's own view, 1 = the shut suit's (twice as far back, as high as its eyes); -1 = not building. */
	public static float wide(Player p, float partial) {
		Watch w = of(p);
		if (w == null) {
			return -1f;
		}
		double age = w.clock + partial - w.build.start();
		if (w.build.up()) {
			return ease((float) age, 0f, THIRD_PERSON_TICKS);
		}
		return ease(w.time(partial), HulkbusterBuild.DOWN_END, HulkbusterBuild.DOWN_END + 24f);
	}

	/** Third person: the eye height the shut suit's camera has. */
	public static double wideEyes(float wide) {
		return Mth.lerp(wide, PILOT_EYES, SUIT_EYES);
	}
}
