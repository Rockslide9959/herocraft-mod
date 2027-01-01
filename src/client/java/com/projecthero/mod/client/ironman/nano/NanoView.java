package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.client.fpbody.CullingBufferSource;
import com.projecthero.mod.client.fpbody.FirstPersonBody;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.client.ironman.IronManSkinSuits;
import com.projecthero.mod.ironman.SuitCloak;
import com.projecthero.mod.ironman.item.IronManItems;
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
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

import java.util.HashMap;
import java.util.Map;

/**
 * v0.18.11 Mk XII nanotech, the client's side of {@link NanoClip}: the unit on a player's chest, the suit growing out of it and running
 * back into it ({@link NanoPainter}); also the Era IV suits', each at its own speed and in its own colours ({@link NanoShow}). With it the wearer's pose, the view from inside, and the sounds ({@link NanoSounds}). Everything follows
 * the synced clip's clock, so every viewer sees the same moment. What is kept while a clip runs is in {@link NanoBody}.
 */
public final class NanoView {
	/** From here on the worn suit's own model draws: every plate is home and the eyes have caught. */
	static final float WORN_FROM = NanoClip.UP_DONE;
	private static final double FAR = 24.0;
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");
	private static final ResourceLocation SOFT = ProjectHeroMod.id("textures/misc/repulsor_palm_glow.png");

	/** Player id -> the clip's start and the time already heard. */
	private static final Map<Integer, float[]> HEARD = new HashMap<>();
	/** Player id -> the clip ({@link #key}) and how far its clock has come. */
	private static final Map<Integer, double[]> CLOCK = new HashMap<>();
	private static final ResourceLocation HALO = ProjectHeroMod.id("textures/misc/nano_halo.png");
	private static final Map<ResourceLocation, Picture> PIXELS = new HashMap<>();
	/** Pictures that were not there yet, and when to look again (ms). */
	private static final Map<ResourceLocation, Long> LATER = new HashMap<>();
	/** Player id -> what is kept of their clip. */
	private static final Map<Integer, NanoBody> BODIES = new HashMap<>();

	private NanoView() {
	}

	public static void initialize() {
		Util.backgroundExecutor().execute(() -> {
			NanoRig.load();
			NanoSkin.load();
			NanoPainter.load();
			NanoBody.load();
			NanoSounds.load();
		});
		ClientTickEvents.END_CLIENT_TICK.register(NanoView::tick);
		HudRenderCallback.EVENT.register(NanoView::visor);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			forget(); // renderers are rebuilt with the resource packs
			if (renderer instanceof PlayerRenderer players) {
				helper.register(new Layer(players));
				helper.register(new EndoHood(players));
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
			c.execute(() -> {
				HEARD.clear();
				CLOCK.clear();
				forget();
			});
		});
		FirstPersonBody.register(p -> building(p, 0f));
	}

	private static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	/** The clip's clock. The server sets the world's clock right once a second: where that is a step back, the clip waits instead of jumping back. */
	private static float time(Player p, NanoShow c, float partial) {
		float t = c.time(p.level().getGameTime() + (double) partial);
		if (!c.active()) {
			return t;
		}
		double[] was = CLOCK.computeIfAbsent(p.getId(), k -> new double[2]);
		if (was[0] != key(c)) {
			was[0] = key(c);
		} else if (t < was[1] && t > was[1] - .5) {
			return (float) was[1];
		}
		was[1] = t;
		return t;
	}

	/** Is the suit growing on or running off right now (first person watches it from the wearer's own body)? */
	private static boolean building(Player p, float partial) {
		NanoShow c = NanoShow.of(p);
		return c.active() && (c.up() ? time(p, c, partial) < NanoClip.UP_DONE : !c.done());
	}

	/** Is the worn armour's own model to stay undrawn, because the clip draws the suit? */
	public static boolean hidesArmour(Player p) {
		NanoShow c = NanoShow.of(p);
		return c.active() && time(p, c, partial()) < (c.up() ? WORN_FROM : NanoClip.DOWN_END) && drawn(p, c);
	}

	/** Does the clip lie over this player's own skin right now, so that the skin shows wherever nothing covers it yet? */
	public static boolean skinShows(Player p) {
		NanoShow c = NanoShow.of(p);
		return c.active() && !p.isInvisible() && !p.isSpectator() && unitShows(p) && (c.up() ? time(p, c, partial()) < WORN_FROM : !c.done())
				&& drawn(p, c);
	}

	/** Suit-up: from the first moment, there is nothing to see yet. Suit-down: once its first moment is worked out; until then the worn suit stays. */
	private static boolean drawn(Player p, NanoShow c) {
		NanoBody b = BODIES.get(p.getId());
		return c.up() ? b == null || !b.failed(key(c)) : b != null && b.ready(key(c));
	}

	private static long key(NanoShow c) {
		return c.clip().start() << 2 | c.clip().kind();
	}

	/** Is the helmet not shut yet, or already gone (its display stays dark)? */
	public static boolean visorOff(Player p) {
		NanoShow c = NanoShow.of(p);
		if (c.active() && EraPainter.draws(c.look())) {
			return EraPainter.seconds(c.look(), time(p, c, partial()), !c.up()) < EraPainter.eyes(c.look()) + .05;
		}
		return c.active() && (!c.up() || time(p, c, partial()) < NanoRig.EYES + .08);
	}

	/** Does the unit sit where Tony's own reactor would show? */
	public static boolean unitShows(Player p) {
		NanoShow c = NanoShow.of(p);
		return (c.unit() || c.active()) && !SuitCloak.hides(p)
				&& (c.active() || !(p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof SuperheroArmorItem) || !c.has(NanoRig.BODY));
	}

	// ---------------------------------------------------------------- each tick

	private static void tick(Minecraft mc) {
		if (mc.level == null) {
			HEARD.clear();
			CLOCK.clear();
			EndoSymBuster.forget();
			if (!BODIES.isEmpty()) {
				forget();
			}
			return;
		}
		if (mc.isPaused()) {
			return;
		}
		EndoSymBuster.tick(mc.level);
		for (AbstractClientPlayer p : mc.level.players()) {
			NanoShow c = NanoShow.of(p);
			if (!c.active()) {
				HEARD.remove(p.getId());
				CLOCK.remove(p.getId());
				NanoBody b = c.unit() ? BODIES.get(p.getId()) : BODIES.remove(p.getId());
				if (b != null) {
					b.rest();
				}
				if (c.unit() || p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem i && (NanoLook.WRAITH.suit.equals(i.suitId()) || com.projecthero.mod.ironman.suit.EraFour.is(i.suitId()))) {
					fetch(p, c.look()); // reading a picture back makes the graphics card wait: long before the clip, not in its first frame
				}
				continue;
			}
			float now = time(p, c, 0f);
			float[] was = HEARD.get(p.getId());
			if (was == null || was[0] != c.clip().start()) {
				was = new float[] { c.clip().start(), Math.max(c.clip().from(), now - 0.1f * c.speed()) };
				HEARD.put(p.getId(), was);
			}
			if (now > was[1]) {
				if (!p.isInvisible() && now < c.end() + 1f && (p == mc.player || !SuitCloak.hides(p))) { // a cloaked suit gives nothing away to others
					NanoSounds.play(p, c, was[1], now);
				}
				was[1] = now;
			}
		}
		BODIES.entrySet().removeIf(b -> {
			if (mc.level.getEntity(b.getKey()) != null) {
				return false;
			}
			b.getValue().rest();
			return true;
		});
		if (HEARD.size() > 64) {
			HEARD.keySet().removeIf(id -> mc.level.getEntity(id) == null);
			CLOCK.keySet().removeIf(id -> mc.level.getEntity(id) == null);
		}
	}

	// ---------------------------------------------------------------- the body

	private static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
		private final NanoEye eye = new NanoEye();

		Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float partial,
				float age, float headYaw, float headPitch) {
			if (p.isInvisible() || p.isSpectator() || !unitShows(p)) {
				return;
			}
			NanoShow c = NanoShow.of(p);
			boolean clip = c.active(), slim = IronManSkinSuits.slim(p);
			float t = clip ? Math.min(time(p, c, partial), c.end()) : (p.tickCount + partial) / 20f;
			if (clip && c.up() && t >= WORN_FROM) {
				return;
			}
			Minecraft mc = Minecraft.getInstance();
			CullingBufferSource inside = buffers instanceof CullingBufferSource s ? s : null;
			eye.look(pose, getParentModel());
			NanoBody body = body(p);
			int overlay = LivingEntityRenderer.getOverlayCoords(p, 0f);
			double clear = 0;
			NanoMesh mesh;
			ResourceLocation picture = WHITE;
			if (clip) {
				// small in the HUD, or far away: larger scales, no sides. In a menu the player is large
				boolean far = eye.world ? p != mc.player && p.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) > FAR * FAR : mc.screen == null;
				Picture suit = pixels(IronManBattleDamage.firstPersonTexture(p, c.look().suit, c.look().texture)), glow = pixels(c.look().glow), own = pixels(p.getSkin().texture());
				if (suit == null || glow == null) {
					return;
				}
				if (c.endo() != null) {
					body.endo = c.endo();
				}
				mesh = body.now(key(c), c.look(), c.parts(), eye, t, c.up() ? WORN_FROM : c.end(), !c.up(), slim, far, inside != null, suit.small, glow.small, own == null ? null : own.small, shown(p));
				if (mesh == null) {
					return;
				}
				picture = body.picture(mesh, suit.small);
				if (picture == null) {
					return;
				}
			} else {
				// over a worn chestplate the unit sits on the metal
				clear = c.has(NanoRig.BODY) && p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ArmorItem ? 0.85 : 0;
				mesh = body.unit(c.look(), eye, t, clear, slim);
			}
			mesh.draw(buffer(buffers, inside, RenderType.entityCutoutNoCull(picture)), eye.pose, light, overlay, inside != null);
			if (mesh instanceof EraMesh) {
				mesh.drawLight(buffer(buffers, inside, RenderType.eyes(picture)), eye.pose, inside != null);
			}
			if (mesh.halos > 0 && eye.world) {
				mesh.halos(buffer(buffers, inside, RenderType.eyes(HALO)), eye.pose, inside != null);
			}
			if (mesh.unitLight > 0.02f) {
				mesh.unitGlow(buffers.getBuffer(RenderType.entityTranslucentEmissive(SOFT)), eye.pose[NanoRig.BODY], clear, overlay);
			}
		}

		private static VertexConsumer buffer(MultiBufferSource buffers, @Nullable CullingBufferSource inside, RenderType type) {
			return inside != null ? inside.raw(type) : buffers.getBuffer(type);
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

	/** The skin the game is about to draw this player with: {@code own}, or its copy with the under-armour on it while the clip runs. */
	public static ResourceLocation skin(AbstractClientPlayer p, ResourceLocation own) {
		if (!skinShows(p)) {
			return own;
		}
		Picture skin = pixels(own);
		if (skin == null) {
			return own;
		}
		NanoShow c = NanoShow.of(p);
		if (EraPainter.draws(c.look())) {
			NanoBody b = BODIES.get(p.getId());
			return b == null || !b.ready(key(c)) ? own : b.skin.bare(key(c), c.parts(), skin); // (until the first moment is there, the wearer as they are)
		}
		ResourceLocation to = body(p).skin.at(key(c), c.parts(), time(p, c, partial()), !c.up(), skin, IronManSkinSuits.slim(p));
		return to == null ? own : to;
	}

	private static NanoBody body(Player p) {
		NanoBody b = BODIES.get(p.getId());
		if (b == null) {
			b = new NanoBody(p.getId());
			BODIES.put(p.getId(), b);
		}
		return b;
	}

	private static void forget() {
		BODIES.values().forEach(NanoBody::rest);
		BODIES.clear();
		PIXELS.clear();
		LATER.clear();
		NanoSkin.forget();
		EndoHood.forget();
		EndoSymRenderer.forget();
		EndoSymBuster.forget();
		com.projecthero.mod.client.ironman.endosym.EndoTint.clear();
	}

	/** The living suit is near its owner: their pictures are read long before it flows on. */
	public static void expect(AbstractClientPlayer p) {
		if (!NanoShow.of(p).active()) {
			fetch(p, NanoLook.of(com.projecthero.mod.ironman.endosym.EndoSymSuit.SUIT));
		}
	}

	/** Reads the pictures a clip of this player will need, one a tick. */
	private static void fetch(AbstractClientPlayer p, NanoLook look) {
		if (EraPainter.draws(look)) {
			if (!surface) {
				surface = true;
				Util.backgroundExecutor().execute(EraSurface::load);
			}
			if (EraSurface.get() == null) {
				return;
			}
		} else {
			NanoSkin.paint(IronManSkinSuits.slim(p));
		}
		ResourceLocation[] all = { look.texture, look.glow, IronManBattleDamage.firstPersonTexture(p, look.suit, look.texture), p.getSkin().texture() };
		for (ResourceLocation id : all) {
			if (!PIXELS.containsKey(id) && Util.getMillis() >= LATER.getOrDefault(id, 0L)) {
				pixels(id);
				return;
			}
		}
		int warmed = WARMED.getOrDefault(look.suit, 0);
		if (warmed < 4) {
			WARMED.put(look.suit, warmed + 1);
			warm(p, look, warmed);
			Picture suit = pixels(look.texture), glow = pixels(look.glow);
			if (warmed == 3 && (EraPainter.draws(look) || !rehearsed) && suit != null && glow != null) {
				rehearsed |= !EraPainter.draws(look);
				NanoBody.rehearse(look, suit.small, glow.small, pixels(p.getSkin().texture()), IronManSkinSuits.slim(p));
			}
		} else if (practised < 24 && !EraPainter.draws(look)) { // (the Mk XII's own pixels and squares)
			practise(p, practised++);
		}
	}

	private static int practised;

	/** What only the render thread can do ahead: the skin's own texture, once, and the helmet's squares, a few moments of them into no part of the screen. */
	private static void practise(AbstractClientPlayer p, int i) {
		if (i == 20) { // (its pixels have been rehearsed by then)
			Picture own = pixels(p.getSkin().texture());
			if (own != null) {
				NanoSkin once = new NanoSkin(ProjectHeroMod.id("nano/practice"));
				once.at(1, NanoShow.ALL, 2, true, own, IronManSkinSuits.slim(p));
				once.release();
			}
		} else if (i < 12) {
			Minecraft mc = Minecraft.getInstance();
			GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
			g.enableScissor(0, 0, 0, 0);
			squares(g, null, .03f + i * .05f, false);
			g.disableScissor();
		}
	}

	private static boolean rehearsed, surface;
	/** Suit -> how many of its four pieces have been drawn for nobody. */
	private static final Map<String, Integer> WARMED = new HashMap<>();

	/** Draws a piece of the worn suit into nothing, before any clip: its model is loaded then, and not in the moment it takes over from the nanotech. */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static void warm(AbstractClientPlayer p, NanoLook look, int i) {
		try {
			ArmorItem.Type type = ArmorItem.Type.values()[i];
			ItemStack stack = new ItemStack(IronManItems.armor(look.suit, type));
			HumanoidModel<AbstractClientPlayer> body = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
			if (GeoRenderProvider.of(stack).getGeoArmorRenderer(p, stack, type.getSlot(), body) instanceof GeoArmorRenderer<?> suit) {
				MultiBufferSource nowhere = kind -> new Nothing();
				suit.prepForRender(p, stack, type.getSlot(), body, nowhere, 0f, 0f, 0f, 0f, 0f);
				body.copyPropertiesTo((HumanoidModel) suit);
				suit.renderToBuffer(new PoseStack(), nowhere.getBuffer(RenderType.armorCutoutNoCull(look.texture)), 0xF000F0, OverlayTexture.NO_OVERLAY, -1);
			}
			Minecraft.getInstance().getTextureManager().getTexture(HALO);
			Minecraft.getInstance().getTextureManager().getTexture(SOFT);
		} catch (RuntimeException e) { // then it loads when it is first worn, as ever
			ProjectHeroMod.LOGGER.debug("A nanotech suit could not be drawn ahead", e);
		}
	}

	/** Takes everything and draws nothing. */
	private static final class Nothing implements VertexConsumer {
		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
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

	/** A texture's colours: 64 x 64 ARGB, and as fine as it is (ABGR, {@code width} squared, at most 512). */
	static final class Picture {
		final int[] small;
		private final int[] full;
		private final int width;

		private Picture(int[] small, int[] full, int width) {
			this.small = small;
			this.full = full;
			this.width = width;
		}

		int width() {
			return width;
		}

		int abgr(int x, int y) {
			return full[y * width + x];
		}
	}

	/** A texture read back from the graphics card (skins and battered suits have no file); null while it isn't there yet. */
	static @Nullable Picture pixels(ResourceLocation id) {
		Picture known = PIXELS.get(id);
		if (known != null) {
			return known;
		}
		long now = Util.getMillis();
		if (now < LATER.getOrDefault(id, 0L)) {
			return null;
		}
		LATER.put(id, now + 250L);
		if (PIXELS.size() > 96) { // skins of players long gone
			PIXELS.clear();
			LATER.clear();
		}
		GlStateManager._bindTexture(Minecraft.getInstance().getTextureManager().getTexture(id).getId());
		int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH), h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
		if (w < 64 || h < 64 || w > 1024 || h > 1024) {
			return null;
		}
		int fine = w >= 512 ? 512 : w >= 256 ? 256 : w >= 128 ? 128 : 64;
		int[] small = new int[64 * 64], full = new int[fine * fine];
		boolean any = false;
		try (NativeImage image = new NativeImage(NativeImage.Format.RGBA, w, h, false)) {
			image.downloadTexture(0, false);
			for (int i = 0; i < full.length; i++) {
				full[i] = image.getPixelRGBA(i % fine * w / fine, i / fine * h / fine);
				any |= full[i] != 0;
			}
		}
		if (!any) {
			return null;
		}
		int k = fine / 64;
		for (int i = 0; i < small.length; i++) {
			small[i] = NanoBody.abgr(full[(i >> 6) * k * fine + (i & 63) * k]); // and so ARGB
		}
		Picture out = new Picture(small, full, fine);
		LATER.remove(id);
		PIXELS.put(id, out);
		return out;
	}

	// ---------------------------------------------------------------- the pose

	private static float bump(double t, double a, double b, double c, double d) {
		return (float) (NanoRig.sm((t - a) / (b - a)) * (1 - NanoRig.sm((t - c) / (d - c))));
	}

	/** After every other pose: the hand to the chest, the arms opening for the nanotech to pass, the head up as the helmet shuts. */
	public static void pose(Player p, HumanoidModel<?> model) {
		if (EndoSymBuster.on(p)) {
			model.head.visible = model.hat.visible = false; // the big form carries it up with it
		}
		NanoShow c = NanoShow.of(p);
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
		if (c.up() && !EraPainter.draws(c.look())) {
			tap = c.clip().from() > 0f ? 0f : bump(t, .0, NanoRig.TAP - .01, NanoRig.TAP + .08, NanoRig.TAP + .40);
			open = bump(t, .50, 1.0, 3.45, 3.98);
			chin = .20f * bump(t, .02, .26, .65, 1.05) - .10f * bump(t, 2.95, 3.3, 3.7, 3.98);
			look = bump(t, .40, .85, 3.40, 3.75);
		} else if (!EraPainter.draws(c.look())) {
			tap = 0f;
			open = bump(t, .05, .5, 3.35, 3.95);
			chin = -.06f * bump(t, .05, .3, .5, .9) + .16f * bump(t, 2.75, 3.15, 3.7, 4.1);
			look = bump(t, .1, .5, 3.0, 3.55);
		} else { // each of the five stands its own way; a suit-down is the same backwards
			double s = EraPainter.seconds(c.look(), t, !c.up()), all = EraPainter.length(c.look());
			float mid = (float) Math.pow(Math.sin(Math.PI * NanoRig.cl(s / all)), .7);
			tap = 0f;
			look = bump(s / all, .04, .24, .74, .97);
			switch (c.look().mark) {
				case 16 -> {
					open = 1.1f * mid;
					chin = .26f * bump(s, .1, .5, 1.5, 2.1) - .22f * bump(s, 1.9, 2.5, 2.9, 3.4);
				}
				case 17 -> {
					open = .8f * mid;
					chin = .10f * bump(s, .02, .2, .4, .7);
					tap = c.up() ? bump(s, 0, .24, .34, .72) : 0f;
				}
				case 18 -> { // the arms open a little for the metal to run round them, and the head comes up as the face shuts
					open = .9f * mid;
					chin = -.14f * mid;
					if (self && body(p).armsUnder(s)) { // the metal right at the lens is cut away: no bare skin in the gap
						model.rightArm.visible = model.leftArm.visible = false;
						if (model instanceof net.minecraft.client.model.PlayerModel<?> skin) {
							skin.rightSleeve.visible = skin.leftSleeve.visible = false;
						}
					}
				}
				case 19 -> {
					open = .45f * mid;
					chin = 0f;
				}
				default -> {
					open = .6f * mid;
					chin = -.08f * mid;
				}
			}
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
		NanoShow c = NanoShow.of(mc.player);
		if (!c.active() || !c.has(NanoRig.HEAD)) {
			return;
		}
		float t = time(mc.player, c, delta.getGameTimeDeltaPartialTick(false));
		boolean up = c.up();
		if (EraPainter.draws(c.look())) {
			g.drawManaged(() -> eraScales(g, c.look(), EraPainter.seconds(c.look(), t, !up)));
			return;
		}
		if (up ? t < NanoRig.FACE - .35 || t > NanoRig.EYES + .42 : t > .75) {
			return;
		}
		squares(g, c, t, up);
	}

	private static void squares(GuiGraphics g, @Nullable NanoShow c, float t, boolean up) {
		g.drawManaged(() -> scales(g, c, t, up)); // all in one go: each square by itself is a draw call
	}

	/** When the helmet closes over the view (s), how long that takes, and when the view opens, for the Mk XVI to XX. */
	private static final double[] SHUT = { 2.62, 1.80, 2.60, .88, .40 }, SHUTS = { .42, .32, .40, .28, .08 }, OPENS = { 3.18, 2.20, 3.12, 1.24, .60 };

	/** The same for the Mk XVI to XX, each in its own metal, and backwards when it comes off. */
	private static void eraScales(GuiGraphics g, NanoLook look, double t) {
		int m = look.mark - 16, w = g.guiWidth(), h = g.guiHeight(), s = Math.max(6, Math.round(h / 20f)), cols = w / s + 2, rows = h / s + 2;
		if (t < SHUT[m] - .02 || t > OPENS[m] + .32) {
			return;
		}
		int metal = new int[] { 0x8A6A28, 0x2C2D32, 0xB4C0CC, 0x4A1024, 0x34353A }[m];
		for (int j = 0; j < rows; j++) {
			for (int i = 0; i < cols; i++) {
				float x = i * s + ((j & 1) == 0 ? 0 : -s / 2f), y = j * s, dx = (x + s / 2f) / w * 2 - 1, dy = (y + s / 2f) / h * 2 - 1;
				double d = m == 2 ? NanoRig.cl(.5 - dy * .5 + .1 * Math.sin(i * 1.7)) : Math.min(1, Math.sqrt(dx * dx + dy * dy) / 1.35), n = m == 4 ? 0 : NanoRig.hash(i, j, 7, 2); // liquid runs down from the top
				boolean slit = Math.abs(dy + .06) < .17 && Math.abs(dx) > .10 && Math.abs(dx) < .74;
				double at = SHUT[m] + (1 - d) * SHUTS[m] * .8 + n * .04, off = OPENS[m] + (slit ? 0 : .04 + d * .14) + n * .03;
				double k = NanoRig.out((t - at) / .07) * (1 - NanoRig.sm((t - off) / .08)), fresh = Math.exp(-Math.max(0, t - at) * 14);
				if (k <= .02) {
					continue;
				}
				int half = (int) Math.ceil(s * k / 2), cx = Math.round(x + s / 2f), cy = Math.round(y + s / 2f);
				double b = (.62 + .3 * n) * (m == 2 ? .7 + .3 * Math.sin(y * .05 - t * 9) : 1);
				int c = 0;
				for (int sh = 0; sh <= 16; sh += 8) {
					double base = (metal >> sh & 255) * b, hot = (look.light >> sh & 255) * fresh * (m == 2 ? .2 : .6);
					c |= (int) Math.min(255, base * (1 - fresh * .4) + hot) << sh;
				}
				g.fill(cx - half, cy - half, cx + half, cy + half, 0xF6000000 | (c & 0xFEFEFE) >> 1);
				if (half > 1) {
					g.fill(cx - half, cy - half, cx + half - 1, cy + half - 1, 0xF6000000 | c);
				}
			}
		}
	}

	private static void scales(GuiGraphics g, @Nullable NanoShow c, float t, boolean up) {
		int w = g.guiWidth(), h = g.guiHeight(), s = Math.max(6, Math.round(h / 20f)), cols = w / s + 2, rows = h / s + 2;
		for (int j = 0; j < rows; j++) {
			for (int i = 0; i < cols; i++) {
				float x = i * s + ((j & 1) == 0 ? 0 : -s / 2f), y = j * s, dx = (x + s / 2f) / w * 2 - 1, dy = (y + s / 2f) / h * 2 - 1;
				double d = Math.min(1, Math.sqrt(dx * dx + dy * dy) / 1.35), n = NanoRig.hash(i, j, 7, 2), k, fresh;
				boolean slit = Math.abs(dy + .06) < .17 && Math.abs(dx) > .10 && Math.abs(dx) < .74;
				if (up) {
					double at = NanoRig.FACE - .32 + (1 - d) * .40 + n * .05, off = NanoRig.EYES + (slit ? 0 : .06 + d * .18) + n * .04;
					k = NanoRig.out((t - at) / .09) * (1 - NanoRig.sm((t - off) / .09));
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
				g.fill(w / 2 - half, y - 1, w / 2 + half, y + 1, a << 24 | (c.look().hot == null ? 0xFF4030 : c.look().light));
				g.fill(w / 2 - half, y - 4, w / 2 + half, y + 4, a / 4 << 24 | (c.look().hot == null ? 0xFF2010 : c.look().light));
			}
		}
	}
}
