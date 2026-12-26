package com.projecthero.mod.client.shangchi;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.shangchi.network.MasterScenePayload;
import com.projecthero.mod.shangchi.network.MasterSkipPayload;
import com.projecthero.mod.shangchi.temple.TempleMaster;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.11 Shang-Chi: plays the cutscenes of the Temple Master's fight on this client. The server only says which, where and with whom, and holds
 * everybody; the real ones are not drawn meanwhile, their figures ({@link Stage.Cast}) act instead. Nothing of the fight waits for this.
 */
public final class MasterStage {
	private static final MasterScene[] SCENES = new MasterScene[7];
	private static MasterScene scene;
	private static MasterScenePayload info;
	private static double began;
	private static boolean asked;
	/** The body whose model is being posed right now. */
	static Mime.Rig rig;
	private static int waited;
	/** The sounds of the scene up to here have been heard. */
	private static double heard;

	/** After the last scene: black till he stands at home again. The world it was played in, since when, and since when he is there (-1 not yet). */
	private static net.minecraft.client.multiplayer.ClientLevel left;
	private static double leaves, home;
	private static final double OPENS = 14, GIVE_UP = 160;

	private MasterStage() {
	}

	static void initialize() {
		SCENES[1] = new SceneOpening();
		SCENES[2] = new ScenePillars();
		SCENES[3] = new ScenePunch();
		SCENES[4] = new SceneRitual();
		SCENES[5] = new ScenePlatform();
		SCENES[6] = new SceneVictory();
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			if (scene != null && mc.player != null) {
				mc.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO); // the ground he stands on may be in the air now
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(MasterScenePayload.TYPE, (p, c) -> c.client().execute(() -> accept(p)));
		CinematicClient.other = new CinematicClient.Other() {
			@Override
			public boolean active() {
				return MasterStage.active() || covered();
			}

			@Override
			public void hud(GuiGraphics g, float partial) {
				MasterStage.hud(g);
			}

			@Override
			public boolean hides(Entity e) {
				return MasterStage.hides(e);
			}
		};
		WorldRenderEvents.AFTER_TRANSLUCENT.register(MasterStage::world);
		WorldRenderEvents.LAST.register(MasterStage::stark);
	}

	private static void accept(MasterScenePayload p) {
		if (scene != null && p.scene() > 0 && scene == SCENES[p.scene()] && p.extra() < 0) { // the same scene goes on in the other world
			info = p;
			scene.begin(cast());
			return;
		}
		clear();
		if (p.scene() > 0 && p.scene() < SCENES.length && SCENES[p.scene()] != null && Minecraft.getInstance().level != null) {
			scene = SCENES[p.scene()];
			info = p;
			began = ShangClock.now();
			heard = -1;
			waited = 0;
			scene.begin(cast());
		}
	}

	/** The screen is dark on the way home. */
	public static boolean covered() {
		return left != null;
	}

	static void clear() {
		left = null;
		if (scene != null) {
			Minecraft mc = Minecraft.getInstance();
			if (scene == SCENES[6] && mc.level != null && mc.getConnection() != null && mc.level.dimension() == com.projecthero.mod.shangchi.temple.MasterArena.DIMENSION) {
				left = mc.level;
				leaves = ShangClock.now();
				home = -1;
			}
			scene.end();
			PieceMesh.forget();
		}
		scene = null;
		info = null;
		asked = false;
	}

	/** A figure is being drawn: it holds nothing in its hands. */
	public static boolean acting() {
		return rig != null;
	}

	/** The camera, the figures and the screen of one picture are all of the same moment. */
	public static void frame(float partial) {
		if (scene != null) {
			ShangClock.frame(partial);
		}
	}

	public static boolean active() {
		return scene != null;
	}

	private static double time() {
		return (ShangClock.now() - began) / 20;
	}

	static void tick(Minecraft mc) {
		if (left != null) {
			double now = ShangClock.now();
			if (home < 0 && mc.level != null && mc.level != left && mc.screen == null) {
				home = now;
			}
			if (mc.level == null || home >= 0 && now - home > OPENS || now - leaves > GIVE_UP) {
				left = null;
			}
		}
		if (scene == null) {
			return;
		}
		if (mc.level == null || time() > scene.length() + 0.5) {
			clear();
			return;
		}
		Stage.Cast cast = cast();
		// the camera may start far from the player: the screen stays black until the land there has been built
		if (waited < 12 && time() < 0.15 && !mc.levelRenderer.hasRenderedAllSections() || waited < 40 && scene.waits(cast, time())) {
			waited++;
			began++;
		}
		double t = time();
		scene.sounds(cast, heard, t);
		heard = t;
		if (info.seen() && !asked && t > 0.5 && (mc.screen == null || mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) && held(mc)) {
			asked = true;
			ClientPlayNetworking.send(new MasterSkipPayload(info.master()));
		}
	}

	/** Every key is let go while it plays, so this asks the keyboard itself. */
	private static boolean held(Minecraft mc) {
		com.mojang.blaze3d.platform.InputConstants.Key k = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(mc.options.keyJump);
		long w = mc.getWindow().getWindow();
		return k.getType() == com.mojang.blaze3d.platform.InputConstants.Type.MOUSE ? org.lwjgl.glfw.GLFW.glfwGetMouseButton(w, k.getValue()) == 1
				: k.getValue() > 0 && com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, k.getValue());
	}

	private static Stage.Cast cast() {
		Minecraft mc = Minecraft.getInstance();
		List<LivingEntity> fighters = new ArrayList<>();
		if (mc.player != null) {
			fighters.add(mc.player); // everybody sees himself in the middle of it
		}
		for (int id : info.fighters()) {
			if (mc.level.getEntity(id) instanceof LivingEntity e && e != mc.player) {
				fighters.add(e);
			}
		}
		return new Stage.Cast(mc.level.getEntity(info.master()) instanceof TempleMaster m ? m : null, fighters, info.middle(), info.turn(), info.extra(), time());
	}

	/** Poses the model that is being drawn, if it is one of the figures. */
	public static boolean pose(net.minecraft.client.model.HumanoidModel<?> m) {
		if (rig != null) {
			rig.put(m);
		}
		return rig != null;
	}

	/** The real ones are not drawn: their figures act. */
	private static boolean hides(Entity e) {
		if (scene == null || rig != null) {
			return false;
		}
		if (e.getId() == info.master() || e == Minecraft.getInstance().player) {
			return true;
		}
		for (int id : info.fighters()) {
			if (e.getId() == id) {
				return true;
			}
		}
		return false;
	}

	/** What the camera mixins need. */
	public record View(net.minecraft.world.phys.Vec3 eye, org.joml.Quaternionf rotation, double fov) {
	}

	/** Where the camera is in the world this frame, or null. */
	public static View view() {
		if (scene == null || Minecraft.getInstance().level == null) {
			return null;
		}
		Stage.Shot s = scene.camera(cast(), time()).in(info.middle(), info.turn());
		return new View(s.eye(), s.rotation(), s.fov());
	}

	// ---------------------------------------------------------------- the picture

	private static Stage stage(WorldRenderContext c, MultiBufferSource buffers) {
		return new Stage(c.world(), new PoseStack(), buffers, c.camera(), info.middle(), info.turn(), time(), c.tickCounter().getGameTimeDeltaPartialTick(false),
				RingInk.of(com.projecthero.mod.shangchi.RingColour.BLUE));
	}

	private static void world(WorldRenderContext c) {
		if (scene == null) {
			return;
		}
		MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
		Stage s = stage(c, buffers);
		play(s);
		buffers.endBatch();
	}

	private static void play(Stage s) {
		s.begin();
		try {
			scene.draw(s, cast());
		} finally {
			s.end();
			rig = null;
		}
	}

	/** Which stark picture it is now: 0 none. */
	private static int impact() {
		if (scene == null || ShangComfort.calm()) {
			return 0;
		}
		for (double[] h : scene.impacts()) {
			int n = Mth.floor((time() - h[0]) * 30 + 0.001);
			if (n >= 0 && n < h.length - 1) {
				return (int) h[n + 1];
			}
		}
		return 0;
	}

	/** An impact frame: the whole picture white or black, only the figures left. */
	private static void stark(WorldRenderContext c) {
		int kind = impact();
		if (kind == 0) {
			return;
		}
		float bg = kind == MasterScene.WHITE ? 0.97f : 0.012f;
		RenderSystem.clearColor(bg, bg, bg, 1);
		RenderSystem.clear(org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT | org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
		MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
		int colour = kind == MasterScene.WHITE ? 0xFF08080C : 0xFFF4F7FF;
		Stage s = stage(c, type -> new Flat(buffers.getBuffer(RenderType.debugQuads()), colour));
		s.flat = colour;
		play(s);
		buffers.endBatch();
	}

	/** Whatever is drawn, only its shape in one colour. */
	private record Flat(VertexConsumer to, int colour) implements VertexConsumer {
		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			to.addVertex(x, y, z).setColor(colour);
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			return this;
		}
	}

	// ---------------------------------------------------------------- the screen

	private static void hud(GuiGraphics g) {
		if (scene == null) {
			if (left != null) {
				over(g, g.guiWidth(), g.guiHeight(), 0, home < 0 ? 1 : 1 - (ShangClock.now() - home) / OPENS);
			}
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		double t = time();
		int w = g.guiWidth(), h = g.guiHeight(), kind = impact();
		if (kind != 0) {
			lines(g, w, h, kind == MasterScene.WHITE ? 0xFF08080C : 0xFFF4F7FF, Mth.floor(t * 30));
		}
		over(g, w, h, 0xFFFFFF, ShangComfort.calm() ? scene.white(t) * 0.35 : scene.white(t));
		over(g, w, h, 0, scene.dark(t));
		int red = (int) (110 * Mth.clamp(scene.red(t), 0, 1));
		if (red > 0 && kind == 0) {
			g.fillGradient(0, 0, w, h / 3, red << 24 | 0x6E0606, 0x6E0606);
			g.fillGradient(0, h - h / 3, w, h, 0x6E0606, red << 24 | 0x6E0606);
		}
		int bar = Math.round(h * 0.1f);
		g.fill(0, 0, w, bar, 0xFF000000);
		g.fill(0, h - bar, w, h, 0xFF000000);
		MasterScene.Line say = scene.line(t);
		if (say != null) {
			double a = Stage.inOut(t, say.in(), say.full(), say.out(), say.gone());
			if (a > 0.03) {
				List<net.minecraft.util.FormattedCharSequence> rows = mc.font.split(Component.translatable("entity.projecthero.temple_master").append(": ").append(Component.translatable(say.key())),
						(int) (w * 0.72));
				int y = h - bar - 6 - rows.size() * 11, c = (int) (255 * a) << 24 | 0xFFFFFF;
				for (net.minecraft.util.FormattedCharSequence r : rows) {
					g.drawCenteredString(mc.font, r, w / 2, y, c);
					y += 11;
				}
			}
		}
		over(g, w, h, 0, 1 - scene.fade(t));
		if (info.seen()) {
			Component hint = asked ? Component.translatable("hud.projecthero.shang_chi.scene.waiting") : Component.translatable("hud.projecthero.shang_chi.scene.skip", mc.options.keyJump.getTranslatedKeyMessage());
			g.drawString(mc.font, hint, w - mc.font.width(hint) - 6, h - bar / 2 - 4, 0xB0FFFFFF);
		}
	}

	private static void over(GuiGraphics g, int w, int h, int rgb, double a) {
		int k = (int) (255 * Mth.clamp(a, 0, 1));
		if (k > 0) {
			g.fill(0, 0, w, h, k << 24 | rgb);
		}
	}

	/** Ink lines from the edges to the middle. */
	private static void lines(GuiGraphics g, int w, int h, int colour, int seed) {
		VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
		Matrix4f m = g.pose().last().pose();
		float cx = w / 2f, cy = h / 2f, r = Mth.sqrt(cx * cx + cy * cy) * 1.05f;
		for (int i = 0; i < 70; i++) {
			float a = (i + RingFire.hash(i, seed)) / 70 * Mth.TWO_PI, in = r * (0.5f + 0.4f * RingFire.hash(i, seed + 9)), wide = 0.003f + 0.014f * RingFire.hash(i, seed + 5);
			float x = cx + Mth.cos(a) * in, y = cy + Mth.sin(a) * in, x1 = cx + Mth.cos(a - wide) * r, y1 = cy + Mth.sin(a - wide) * r, x2 = cx + Mth.cos(a + wide) * r, y2 = cy + Mth.sin(a + wide) * r;
			vc.addVertex(m, x, y, 0).setColor(colour);
			vc.addVertex(m, x2, y2, 0).setColor(colour);
			vc.addVertex(m, x1, y1, 0).setColor(colour);
			vc.addVertex(m, x, y, 0).setColor(colour);
		}
		g.flush();
	}

}
