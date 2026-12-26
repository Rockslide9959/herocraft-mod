package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.client.fpbody.FirstPersonBody;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.client.ironman.IronManMk5CloakClient;
import com.projecthero.mod.client.ironman.IronManSkinSuits;
import com.projecthero.mod.ironman.SuitCloak;
import com.projecthero.mod.ironman.nano.NanoClip;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

/**
 * v0.18.11 Mk XII nanotech, the client's side of {@link NanoClip}: the unit on a player's chest, the suit growing out of it and running
 * back into it ({@link NanoPainter}), the wearer's pose, the view from inside, and the sounds ({@link NanoSounds}). Everything follows
 * the synced clip's clock, so every viewer sees the same moment and nothing has to be remembered but the last tick's time.
 */
public final class NanoView {
	/** From here on the worn suit's own model draws: every plate is home and the eyes have caught. */
	private static final float WORN_FROM = 5.0f;
	private static final double FAR = 24.0;
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");
	private static final ResourceLocation SOFT = ProjectHeroMod.id("textures/misc/repulsor_palm_glow.png");
	private static final ResourceLocation SUIT = ProjectHeroMod.id("textures/armor/mark_12.png");
	private static final ResourceLocation GLOW = ProjectHeroMod.id("textures/armor/mark_12_glowmask.png");

	/** Player id -> the clip's start and the time already heard. */
	private static final Map<Integer, float[]> HEARD = new HashMap<>();
	private static final Map<ResourceLocation, int[]> PIXELS = new HashMap<>();
	/** Player id -> their skin with holes where the nanotech covers it. */
	private static final Map<Integer, Skin> SKINS = new HashMap<>();

	private NanoView() {
	}

	public static void initialize() {
		Util.backgroundExecutor().execute(() -> {
			NanoRig.load();
			NanoUndersuit.load();
		});
		ClientTickEvents.END_CLIENT_TICK.register(NanoView::tick);
		HudRenderCallback.EVENT.register(NanoView::visor);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			forget(); // renderers are rebuilt with the resource packs
			if (renderer instanceof PlayerRenderer players) {
				helper.register(new Layer(players));
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
			HEARD.clear();
			c.execute(NanoView::forget);
		});
		FirstPersonBody.register(p -> building(p, 0f));
	}

	private static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	private static float time(Player p, NanoClip c, float partial) {
		return c.time(p.level().getGameTime() + (double) partial);
	}

	/** Is the suit growing on or running off right now (first person watches it from the wearer's own body)? */
	private static boolean building(Player p, float partial) {
		NanoClip c = NanoClip.of(p);
		return c.active() && (c.up() ? time(p, c, partial) < NanoClip.UP_DONE : !c.done());
	}

	/** Is the worn armour's own model to stay undrawn, because the clip draws the suit? */
	public static boolean hidesArmour(Player p) {
		NanoClip c = NanoClip.of(p);
		return c.active() && time(p, c, partial()) < (c.up() ? WORN_FROM : NanoClip.DOWN_END);
	}

	/** Does the clip lie over this player's own skin right now, so that the skin shows wherever nothing covers it yet? */
	public static boolean skinShows(Player p) {
		NanoClip c = NanoClip.of(p);
		return c.active() && !p.isInvisible() && !p.isSpectator() && unitShows(p) && (c.up() ? time(p, c, partial()) < WORN_FROM : !c.done());
	}

	/** Is the helmet not shut yet, or already gone (its display stays dark)? */
	public static boolean visorOff(Player p) {
		NanoClip c = NanoClip.of(p);
		return c.active() && (!c.up() || time(p, c, partial()) < NanoRig.EYES + .1);
	}

	/** Does the unit sit where Tony's own reactor would show? */
	public static boolean unitShows(Player p) {
		NanoClip c = NanoClip.of(p);
		return (c.unit() || c.active()) && !SuitCloak.hides(p)
				&& (c.active() || !(p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof SuperheroArmorItem));
	}

	// ---------------------------------------------------------------- each tick

	private static void tick(Minecraft mc) {
		if (mc.level == null) {
			HEARD.clear();
			return;
		}
		if (mc.isPaused()) {
			return;
		}
		for (AbstractClientPlayer p : mc.level.players()) {
			NanoClip c = NanoClip.of(p);
			if (!c.active()) {
				HEARD.remove(p.getId());
				Skin s = SKINS.remove(p.getId());
				if (s != null) {
					s.close();
				}
				continue;
			}
			float now = time(p, c, 0f);
			float[] was = HEARD.get(p.getId());
			if (was == null || was[0] != c.start()) {
				was = new float[] { c.start(), Math.max(c.from(), now - 0.1f) };
				HEARD.put(p.getId(), was);
			}
			if (now > was[1]) {
				NanoSounds.load();
				if (!p.isInvisible() && now < c.end() + 1f && (p == mc.player || !SuitCloak.hides(p))) { // a cloaked suit gives nothing away to others
					NanoSounds.play(p, c, was[1], now);
					if (c.up() && was[1] < NanoRig.CLOAK0 && now >= NanoRig.CLOAK0) {
						IronManMk5CloakClient.ripple(p); // the suit tries its cloak once
					}
				}
				was[1] = now;
			}
		}
		SKINS.entrySet().removeIf(s -> {
			if (mc.level.getEntity(s.getKey()) != null) {
				return false;
			}
			s.getValue().close();
			return true;
		});
		if (HEARD.size() > 64) {
			HEARD.keySet().removeIf(id -> mc.level.getEntity(id) == null);
		}
	}

	// ---------------------------------------------------------------- the body

	private static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
		private final NanoPainter painter = new NanoPainter();

		Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float partial,
				float age, float headYaw, float headPitch) {
			if (p.isInvisible() || p.isSpectator() || !unitShows(p)) {
				return;
			}
			NanoClip c = NanoClip.of(p);
			PlayerModel<AbstractClientPlayer> model = getParentModel();
			boolean clip = c.active();
			float t = clip ? Math.min(time(p, c, partial), c.end()) : (p.tickCount + partial) / 20f;
			if (clip && c.up() && t >= WORN_FROM) {
				return;
			}
			Minecraft mc = Minecraft.getInstance();
			boolean far = p != mc.player && p.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > FAR * FAR;
			painter.begin(pose, model, IronManSkinSuits.slim(p), light, t, clip && !c.up(), far);
			// over a worn chestplate the unit sits on the metal
			double clear = !clip && p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ArmorItem ? 0.85 : 0;
			painter.overlay = LivingEntityRenderer.getOverlayCoords(p, 0f);
			if (skinShows(p)) {
				int[] suit = pixels(IronManBattleDamage.firstPersonTexture(p, "mark_12", SUIT)), glow = pixels(GLOW);
				painter.suit = suit == null ? NONE : suit;
				painter.glow = glow == null ? NONE : glow;
				painter.skin = pixels(p.getSkin().texture());
				painter.shown = shown(p);
				painter.draw(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)));
				if (painter.hot()) {
					painter.halos(buffers.getBuffer(com.projecthero.mod.client.eyebeam.EyeBeamRenderType.ADD));
				}
			}
			painter.unit(buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), clear, !clip);
			if (painter.unitLight > 0.02f) {
				painter.unitGlow(buffers.getBuffer(RenderType.entityTranslucentEmissive(SOFT)), clear);
			}
		}

		/** Which of the wearer's outer layers their skin settings show, in the order of {@code NanoRig.PARTS}. */
		private static boolean[] shown(Player p) {
			PlayerModelPart[] order = { PlayerModelPart.HAT, PlayerModelPart.JACKET, PlayerModelPart.RIGHT_SLEEVE, PlayerModelPart.LEFT_SLEEVE,
					PlayerModelPart.RIGHT_PANTS_LEG, PlayerModelPart.LEFT_PANTS_LEG };
			boolean[] on = new boolean[6];
			for (int i = 0; i < 6; i++) {
				on[i] = p.isModelPartShown(order[i]);
			}
			return on;
		}
	}

	// ---------------------------------------------------------------- the wearer's skin

	private static final int[] NONE = new int[64 * 64];

	/**
	 * The wearer's skin for the game to draw as ever, lit and shadowed like any player's, with holes where the nanotech covers it (the
	 * under-armour is drawn tighter than the body, which would show through it). Twice the resolution: a scale is half a pixel wide.
	 */
	private static final class Skin {
		final ResourceLocation id;
		final DynamicTexture texture = new DynamicTexture(128, 128, true);
		long painted = Long.MIN_VALUE;
		int[] from;

		Skin(int player) {
			id = ProjectHeroMod.id("nano/skin_" + player);
			Minecraft.getInstance().getTextureManager().register(id, texture);
		}

		void paint(int[] skin, float t, boolean down, boolean slim) {
			NativeImage image = texture.getPixels();
			for (int y = 0; y < 128; y++) {
				for (int x = 0; x < 128; x++) {
					int c = skin[(y >> 1) * 64 + (x >> 1)];
					image.setPixelRGBA(x, y, c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF);
				}
			}
			for (NanoRig.Part p : NanoRig.PARTS) {
				boolean arm = slim && (p.id() == NanoRig.RARM || p.id() == NanoRig.LARM);
				for (int f = 0; f < 6; f++) {
					boolean squeeze = arm && f != NanoRig.R && f != NanoRig.L;
					int off = !arm ? p.texU(f, false) - p.bu() : f == NanoRig.R ? 0 : f == NanoRig.B ? 11 : f == NanoRig.L || f == NanoRig.D ? 7 : 4;
					int w = (squeeze ? 3 : p.fw(f)) * 2, h = p.fh(f) * 2, v = p.texV(f, false) * 2, vo = p.texV(f, true) * 2;
					int[][] cells = NanoRig.AT[p.id()][f];
					for (int i = 0; i < w; i++) {
						for (int j = 0; j < h; j++) {
							if (!NanoPainter.bare(NanoRig.CELLS.get(cells[squeeze ? i * 4 / 3 : i][j]), t, down)) {
								image.setPixelRGBA((p.bu() + off) * 2 + i, v + j, 0);
								image.setPixelRGBA((p.ou() + off) * 2 + i, vo + j, 0);
							}
						}
					}
				}
			}
			texture.upload();
		}

		void close() {
			Minecraft.getInstance().getTextureManager().release(id);
		}
	}

	/** The skin the game is about to draw this player with: {@code own}, or its picture with holes while the clip runs. */
	public static ResourceLocation skin(AbstractClientPlayer p, ResourceLocation own) {
		if (!skinShows(p)) {
			return own;
		}
		int[] skin = pixels(own);
		if (skin == null) {
			return own;
		}
		NanoClip c = NanoClip.of(p);
		float t = Math.min(time(p, c, partial()), c.end());
		long key = (long) (t * 60) << 1 | (c.up() ? 1 : 0);
		Skin s = SKINS.computeIfAbsent(p.getId(), Skin::new);
		if (s.painted != key || s.from != skin) {
			s.painted = key;
			s.from = skin;
			s.paint(skin, t, !c.up(), IronManSkinSuits.slim(p));
		}
		return s.id;
	}

	private static void forget() {
		SKINS.values().forEach(Skin::close);
		SKINS.clear();
		PIXELS.clear();
	}

	/** A texture's colours as 64 x 64 ARGB, read back from the graphics card (skins and battered suits have no file); null while it isn't there yet. */
	private static int @Nullable [] pixels(ResourceLocation id) {
		int[] known = PIXELS.get(id);
		if (known != null) {
			return known;
		}
		GlStateManager._bindTexture(Minecraft.getInstance().getTextureManager().getTexture(id).getId());
		int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
		if (w < 64 || h < 64 || w > 1024 || h > 1024) {
			return null;
		}
		int[] out = new int[64 * 64];
		boolean any = false;
		try (NativeImage image = new NativeImage(NativeImage.Format.RGBA, w, h, false)) {
			image.downloadTexture(0, false);
			for (int i = 0; i < out.length; i++) {
				int c = image.getPixelRGBA((i & 63) * w / 64, (i >> 6) * h / 64); // ABGR
				out[i] = c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF;
				any |= c != 0;
			}
		}
		if (!any) {
			return null;
		}
		PIXELS.put(id, out);
		return out;
	}

	// ---------------------------------------------------------------- the pose

	private static float bump(double t, double a, double b, double c, double d) {
		return (float) (NanoRig.sm((t - a) / (b - a)) * (1 - NanoRig.sm((t - c) / (d - c))));
	}

	/** After every other pose: the hand to the chest, the arms opening for the nanotech to pass, the head up as the helmet shuts. */
	public static void pose(Player p, HumanoidModel<?> model) {
		NanoClip c = NanoClip.of(p);
		if (!c.active()) {
			return;
		}
		float t = time(p, c, partial());
		if (t > c.end()) {
			return;
		}
		boolean self = FirstPersonBody.renderingSelf(p);
		boolean lying = p.isVisuallySwimming() || p.isFallFlying();
		float tap, open, chin, look;
		if (c.up()) {
			tap = c.from() > 0f ? 0f : bump(t, .02, NanoRig.TAP - .02, NanoRig.TAP + .12, NanoRig.TAP + .5);
			open = bump(t, .75, 1.35, 3.9, 4.9);
			chin = .20f * bump(t, .05, .35, .85, 1.3) - .10f * bump(t, 3.3, 3.8, 4.3, 4.8);
			look = bump(t, .55, 1.1, 3.85, 4.3);
		} else {
			tap = 0f;
			open = bump(t, .05, .5, 2.25, 2.9);
			chin = -.06f * bump(t, .05, .3, .5, .9) + .16f * bump(t, 1.6, 2.0, 2.6, 3.1);
			look = bump(t, .1, .5, 1.95, 2.5);
		}
		if (lying) {
			open = look = 0f;
		}
		model.rightArm.zRot += .30f * open;
		model.leftArm.zRot -= .30f * open;
		model.rightArm.xRot -= .12f * open;
		model.leftArm.xRot -= .12f * open;
		if (self && look > 0f) { // from inside: both hands up in front of the eyes, to watch the suit reach them
			model.rightArm.xRot = mix(look, model.rightArm.xRot, -1.92f);
			model.rightArm.yRot = mix(look, model.rightArm.yRot, -.16f);
			model.rightArm.zRot = mix(look, model.rightArm.zRot, .10f);
			model.leftArm.xRot = mix(look, model.leftArm.xRot, -1.82f);
			model.leftArm.yRot = mix(look, model.leftArm.yRot, .16f);
			model.leftArm.zRot = mix(look, model.leftArm.zRot, -.10f);
		}
		if (tap > 0f) { // the fingertips meet the unit, the elbow goes out
			model.rightArm.xRot = mix(tap, model.rightArm.xRot, -.707f);
			model.rightArm.yRot = mix(tap, model.rightArm.yRot, 0f);
			model.rightArm.zRot = mix(tap, model.rightArm.zRot, -1.345f);
			model.rightArm.x -= 2.3f * tap;
			model.rightArm.y -= .5f * tap;
			model.rightArm.z += 2.0f * tap;
		}
		if (!lying && !self) {
			model.head.xRot += chin;
			model.hat.copyFrom(model.head);
		}
	}

	private static float mix(float k, float a, float b) {
		return a + (b - a) * k;
	}

	// ---------------------------------------------------------------- from inside

	/** First person: the helmet's scales close in over the view, the eyes light, and the view opens; going, they run off outwards. */
	private static void visor(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson() || mc.getCameraEntity() != mc.player) {
			return;
		}
		NanoClip c = NanoClip.of(mc.player);
		if (!c.active()) {
			return;
		}
		float t = time(mc.player, c, delta.getGameTimeDeltaPartialTick(false));
		boolean up = c.up();
		if (up ? t < NanoRig.FACE - .45 || t > NanoRig.EYES + .75 : t > .75) {
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight(), s = Math.max(6, Math.round(h / 20f)), cols = w / s + 2, rows = h / s + 2;
		for (int j = 0; j < rows; j++) {
			for (int i = 0; i < cols; i++) {
				float x = i * s + ((j & 1) == 0 ? 0 : -s / 2f), y = j * s, dx = (x + s / 2f) / w * 2 - 1, dy = (y + s / 2f) / h * 2 - 1;
				double d = Math.min(1, Math.sqrt(dx * dx + dy * dy) / 1.35), n = NanoRig.hash(i, j, 7, 2), k, fresh;
				boolean slit = Math.abs(dy + .06) < .17 && Math.abs(dx) > .10 && Math.abs(dx) < .74;
				if (up) {
					double at = NanoRig.FACE - .42 + (1 - d) * .5 + n * .06, off = NanoRig.EYES + (slit ? 0 : .12 + d * .34) + n * .05;
					k = NanoRig.out((t - at) / .12) * (1 - NanoRig.sm((t - off) / .12));
					fresh = Math.exp(-Math.max(0, t - at) * 12);
				} else {
					double at = (1 - d) * .06, off = .10 + (1 - d) * .06 + d * .34 + n * .06;
					k = d < .35 ? 0 : NanoRig.out((t - at) / .06) * (1 - NanoRig.sm((t - off) / .12));
					fresh = NanoRig.cl((t - off) / .1);
				}
				if (k <= .02) {
					continue;
				}
				int half = (int) Math.ceil(s * k / 2), cx = Math.round(x + s / 2f), cy = Math.round(y + s / 2f);
				int v = (int) (34 + 26 * n + 40 * fresh), a = slit && up ? 0xB0 : 0xF6;
				g.fill(cx - half, cy - half, cx + half, cy + half, a << 24 | v / 2 << 16 | v / 2 + 1 << 8 | v / 2 + 4);
				if (half > 1) {
					g.fill(cx - half, cy - half, cx + half - 1, cy + half - 1, a << 24 | v << 16 | v + 2 << 8 | v + 7);
				}
			}
		}
		if (up && t > NanoRig.EYES - .04) { // the eyes catch: a red line through the slit
			float k = (float) (Math.exp(-Math.max(0, t - NanoRig.EYES) * 7) * NanoRig.cl((t - NanoRig.EYES + .04) / .04));
			int y = Math.round(h * .47f), half = Math.round(w * .37f), a = (int) (200 * k);
			if (a > 4) {
				g.fill(w / 2 - half, y - 1, w / 2 + half, y + 1, a << 24 | 0xFF4030);
				g.fill(w / 2 - half, y - 4, w / 2 + half, y + 4, a / 4 << 24 | 0xFF2010);
			}
		}
	}
}
