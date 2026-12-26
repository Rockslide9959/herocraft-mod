package com.projecthero.mod.client.cinematic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.cinematic.CameraKey;
import com.projecthero.mod.cinematic.CinematicPayload;
import com.projecthero.mod.cinematic.CinematicScript;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: the shared cinematic camera system, client half. Each {@link CinematicPayload} starts or stops a scene; the one whose owner is
 * this player takes over: the camera flies the script's keyframes ({@link #camera}, {@code CinematicCameraMixin}), black bars slide in,
 * the HUD and the hands are hidden ({@code CinematicGuiMixin}), every key is let go and the mouse can't turn ({@code CinematicInputMixin},
 * {@code CinematicMouseMixin}), and the body is moved along the script's path each tick so it glides. Everyone else near by only sees the
 * scene's own effects ({@link CinematicFx}). Presentation only: the server holds the player and decides when it ends; if its stop never
 * comes, the scene drops itself two seconds after its length.
 */
public final class CinematicClient {
	private static final Map<String, CinematicFx> FX = new HashMap<>();
	private static final Map<Integer, Playing> PLAYING = new HashMap<>();
	/** The owner's look when it began, given back at the end. */
	private static float savedPitch;

	/** A scene playing near this client. */
	public static final class Playing {
		public final CinematicScript script;
		public final int owner;
		public final Vec3 anchor;
		public final float yaw;
		public final Vec3 focus;
		public final float extra;
		public final int[] ids;
		final long start;

		Playing(CinematicScript script, CinematicPayload p, long now) {
			this.script = script;
			this.owner = p.owner();
			this.anchor = new Vec3(p.x(), p.y(), p.z());
			this.yaw = p.yaw();
			this.focus = new Vec3(p.fx(), p.fy(), p.fz());
			this.extra = p.extra();
			this.ids = p.ids();
			this.start = now - p.elapsed();
		}

		/** Ticks since it began, with the partial tick. */
		public float time(float partial) {
			Minecraft mc = Minecraft.getInstance();
			return mc.level == null ? 0f : (mc.level.getGameTime() - start) + partial;
		}

		/** Where the owner's body is (world coordinates). */
		public Vec3 body(float t) {
			return anchor.add(script.body(t, extra, yaw));
		}

		public boolean mine() {
			Minecraft mc = Minecraft.getInstance();
			return mc.player != null && mc.player.getId() == owner;
		}

		public CinematicFx fx() {
			return FX.get(script.id);
		}
	}

	/** v0.18.11: scenes with their own player and camera (Shang-Chi's MasterStage) that want the same: no HUD, no hands, no keys. */
	public interface Other {
		boolean active();

		void hud(GuiGraphics g, float partial);

		/** Not drawn while it plays. */
		boolean hides(net.minecraft.world.entity.Entity e);
	}

	public static Other other;

	private CinematicClient() {
	}

	public static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(CinematicPayload.TYPE, (p, ctx) -> ctx.client().execute(() -> accept(p)));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(CinematicClient::clear));
		ClientTickEvents.START_CLIENT_TICK.register(CinematicClient::startTick);
		ClientTickEvents.END_CLIENT_TICK.register(CinematicClient::endTick);
		WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> {
			for (Playing s : new ArrayList<>(PLAYING.values())) {
				CinematicFx fx = s.fx();
				if (fx != null) {
					fx.world(ctx, s, s.time(ctx.tickCounter().getGameTimeDeltaPartialTick(false)));
				}
			}
		});
		com.projecthero.mod.client.cutscene.CutsceneHands.register(CinematicClient::active);
	}

	public static void register(String scriptId, CinematicFx fx) {
		FX.put(scriptId, fx);
	}

	static void accept(CinematicPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		Playing old = PLAYING.remove(p.owner());
		if (old != null) {
			ended(old);
		}
		if (p.stops()) {
			return;
		}
		CinematicScript script = CinematicScript.byId(p.scene());
		if (script == null) {
			return;
		}
		Playing s = new Playing(script, p, mc.level.getGameTime());
		PLAYING.put(p.owner(), s);
		if (s.mine() && mc.player != null) {
			savedPitch = mc.player.getXRot();
		}
	}

	private static void ended(Playing s) {
		CinematicFx fx = s.fx();
		if (fx != null) {
			fx.end(s);
		}
		Minecraft mc = Minecraft.getInstance();
		if (s.mine() && mc.player != null) {
			mc.player.setXRot(savedPitch);
			mc.player.xRotO = savedPitch;
		}
	}

	public static void clear() {
		for (Playing s : new ArrayList<>(PLAYING.values())) {
			ended(s);
		}
		PLAYING.clear();
	}

	/** This player's own scene, or null. */
	public static Playing mine() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? null : PLAYING.get(mc.player.getId());
	}

	/** The scene of the player with entity id {@code id}, or null. */
	public static Playing of(int id) {
		return PLAYING.get(id);
	}

	public static List<Playing> all() {
		return new ArrayList<>(PLAYING.values());
	}

	/**
	 * v0.18.5: {@code e} stands between the cutscene camera (at x, y, z) and its owner, so it is not drawn (CinematicClearViewMixin):
	 * a mob thrown into the shot must not fill the frame.
	 */
	/**
	 * v0.18.7: entities a scene is about (Vegeta in his trial close-ups) are never hidden by {@link #blocksView}, however near the lens.
	 */
	private static final java.util.List<java.util.function.Predicate<net.minecraft.world.entity.Entity>> ACTORS = new java.util.concurrent.CopyOnWriteArrayList<>();

	public static void actor(java.util.function.Predicate<net.minecraft.world.entity.Entity> isActor) {
		ACTORS.add(isActor);
	}

	public static boolean blocksView(net.minecraft.world.entity.Entity e, double x, double y, double z) {
		if (other != null && other.hides(e)) {
			return true;
		}
		Playing s = mine();
		Minecraft mc = Minecraft.getInstance();
		if (s == null || mc.player == null || e == mc.player || e.getId() == s.owner) {
			return false;
		}
		for (int id : s.ids) {
			if (e.getId() == id) {
				return false;
			}
		}
		for (java.util.function.Predicate<net.minecraft.world.entity.Entity> act : ACTORS) {
			if (act.test(e)) {
				return false;
			}
		}
		Vec3 cam = new Vec3(x, y, z), target = mc.player.position().add(0, mc.player.getBbHeight() * 0.55, 0);
		double reach = cam.distanceTo(target);
		if (e.getBoundingBox().inflate(2.5).contains(cam)) {
			return true; // right in front of the lens (a thrown mob beside the shot fills half the frame)
		}
		if (reach < 0.5 || e.distanceToSqr(cam) > (reach + 2) * (reach + 2)) {
			return false;
		}
		return e.getBoundingBox().inflate(0.3).clip(cam, target).isPresent() || e.getBoundingBox().inflate(0.2).contains(cam);
	}

	/** This player's camera is taken. */
	public static boolean active() {
		return mine() != null || other != null && other.active();
	}

	private static void startTick(Minecraft mc) {
		if (active()) {
			KeyMapping.releaseAll(); // no move, attack, ability or hotbar key reaches anything while the scene plays
		}
	}

	private static void endTick(Minecraft mc) {
		if (PLAYING.isEmpty()) {
			return;
		}
		if (mc.level == null) {
			clear();
			return;
		}
		for (Playing s : new ArrayList<>(PLAYING.values())) {
			int t = (int) s.time(0f);
			if (t > s.script.length + 40) {
				PLAYING.remove(s.owner);
				ended(s);
				continue;
			}
			CinematicFx fx = s.fx();
			if (fx != null) {
				fx.tick(s, t);
			}
		}
		Playing m = mine();
		LocalPlayer p = mc.player;
		if (m != null && p != null) {
			// glide the body along the path: set after the tick's own move, so the frame between eases from the last tick's spot
			Vec3 want = m.body(Math.min(m.script.length, (int) m.time(0f)));
			p.setDeltaMovement(Vec3.ZERO);
			p.setPos(want.x, want.y, want.z);
			p.setYRot(m.yaw);
			p.setYHeadRot(m.yaw);
			p.yBodyRot = m.yaw;
			CinematicFx fx = m.fx();
			float pitch = fx == null ? 0f : fx.headPitch(m, m.time(0f));
			if (!Float.isNaN(pitch)) {
				p.setXRot(pitch);
			}
			p.fallDistance = 0f;
			if (fx != null && fx.crouch(m, m.time(0f))) {
				p.getAbilities().flying = false; // this client only (vanilla won't crouch a flier); the server keeps holding them
			}
		}
	}

	/** The owner should crouch now (the input mixin). */
	public static boolean crouching() {
		Playing m = mine();
		CinematicFx fx = m == null ? null : m.fx();
		return fx != null && fx.crouch(m, m.time(0f));
	}

	/**
	 * The camera this frame for {@code player} (this client's own), or null when no scene has it: {x, y, z, yaw, pitch}. The view is
	 * pulled in front of any block between the focus and the camera, and trembles by the key's {@code shake}.
	 */
	public static double[] camera(Player player, float partial) {
		Playing m = mine();
		if (m == null) {
			return null;
		}
		float t = m.time(partial);
		CameraKey k = m.script.camera(t);
		Vec3 focus = m.anchor.add(m.script.focus(t, m.extra, m.yaw));
		double ang = Math.toRadians(m.yaw + k.yaw());
		Vec3 out = new Vec3(-Math.sin(ang), 0, Math.cos(ang));
		Vec3 target = focus.add(0, k.look(), 0);
		Vec3 cam = focus.add(out.scale(k.dist())).add(0, k.height(), 0);
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			BlockHitResult hit = mc.level.clip(new ClipContext(target, cam, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
			if (hit.getType() != HitResult.Type.MISS) {
				Vec3 d = cam.subtract(target);
				double len = d.length();
				double keep = Math.max(0.6, hit.getLocation().distanceTo(target) - 0.35);
				cam = target.add(d.scale(keep / Math.max(1.0e-4, len)));
			}
		}
		if (k.shake() > 0.001f) {
			double s = k.shake();
			cam = cam.add(0.09 * s * Math.sin(t * 2.7), 0.07 * s * Math.sin(t * 3.9 + 1.3), 0.09 * s * Math.cos(t * 3.1));
		}
		Vec3 d = target.subtract(cam);
		double horiz = Math.sqrt(d.x * d.x + d.z * d.z);
		float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		float pitch = (float) -Math.toDegrees(Math.atan2(d.y, horiz));
		if (k.shake() > 0.001f) {
			yaw += (float) (0.8 * k.shake() * Math.sin(t * 4.3));
			pitch += (float) (0.6 * k.shake() * Math.cos(t * 5.1));
		}
		return new double[] { cam.x, cam.y, cam.z, yaw, Mth.clamp(pitch, -89f, 89f) };
	}

	/** The owner's screen: the letterbox bars and the scene's own titles. Called instead of the HUD while a scene has the camera. */
	public static void hud(GuiGraphics g, float partial) {
		if (other != null && other.active()) {
			other.hud(g, partial);
			return;
		}
		Playing m = mine();
		if (m == null) {
			return;
		}
		float t = m.time(partial);
		int w = g.guiWidth(), h = g.guiHeight();
		CinematicFx fx = m.fx();
		if (fx != null) {
			fx.hud(g, m, t);
		}
		int bar = Math.round(h * 0.12f * m.script.bars(t));
		if (bar > 0) {
			g.fill(0, 0, w, bar, 0xFF000000);
			g.fill(0, h - bar, w, h, 0xFF000000);
		}
	}

	/**
	 * The sky tint of every scene near by, strongest first: {r, g, b, strength}, or null. Watchers see it fade from 80 to 160 blocks
	 * away.
	 */
	public static float[] sky() {
		if (PLAYING.isEmpty()) {
			return null;
		}
		Minecraft mc = Minecraft.getInstance();
		float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
		float[] best = null;
		for (Playing s : PLAYING.values()) {
			CinematicFx fx = s.fx();
			float[] c = fx == null ? null : fx.sky(s, s.time(partial));
			if (c == null || c[3] <= 0f) {
				continue;
			}
			if (!s.mine() && mc.player != null) {
				double d = Math.sqrt(mc.player.distanceToSqr(s.anchor));
				c = new float[] { c[0], c[1], c[2], c[3] * (float) Mth.clamp(1.0 - (d - 80.0) / 80.0, 0.0, 1.0) };
			}
			if (best == null || c[3] > best[3]) {
				best = c;
			}
		}
		return best;
	}
}
