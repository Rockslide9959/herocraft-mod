package com.projecthero.mod.client.ironman.nano;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.client.fpbody.FirstPersonBody;
import com.projecthero.mod.client.ironman.IronManBattleDamage;
import com.projecthero.mod.client.ironman.IronManSkinSuits;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak;
import com.projecthero.mod.ironman.nano.NanoClip;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ArmorItem;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

/**
 * v0.18.11 Mk XII nanotech, the client's side of {@link NanoClip}: the unit on a player's chest, the suit growing out of it and running
 * back into it as plain skin pixels ({@link NanoPixels}: the skin and the suit's texture are swapped, the game draws them as ever), the
 * wearer's pose, the view from inside, and the sounds ({@link NanoSounds}). Everything follows
 * the synced clip's clock, so every viewer sees the same moment and nothing has to be remembered but the last tick's time.
 */
public final class NanoView {
	private static final ResourceLocation SUIT = ProjectHeroMod.id("textures/armor/mark_12.png");
	private static final ResourceLocation LIGHTS = ProjectHeroMod.id("textures/armor/mark_12_glowmask.png");
	private static final ResourceLocation UNIT = ProjectHeroMod.id("textures/entity/ironman_nano/nano_unit.png");
	private static final ResourceLocation UNIT_LIGHT = ProjectHeroMod.id("textures/entity/ironman_nano/nano_unit_light.png");

	/** Player id -> the clip's start and the time already heard. */
	private static final Map<Integer, float[]> HEARD = new HashMap<>();
	private static final Map<ResourceLocation, int[]> PIXELS = new HashMap<>();
	/** Player id -> the textures of the clip that runs on them. */
	private static final Map<Integer, Growing> GROWING = new HashMap<>();
	private static NanoPixels wide, slim;

	private NanoView() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(NanoView::tick);
		HudRenderCallback.EVENT.register(NanoView::visor);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			forget(); // renderers are rebuilt with the resource packs
			wide = slim = null;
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

	/** Is the worn armour to stay undrawn, because none of it has come yet or all of it is gone? */
	public static boolean hidesArmour(Player p) {
		NanoClip c = NanoClip.of(p);
		float t = c.active() ? time(p, c, partial()) : 0f;
		return c.active() && (c.up() ? t < NanoPixels.PLATE0 : t > NanoPixels.D_SUIT + NanoPixels.D_SUIT_SPAN + .02);
	}

	/** Is this player's skin the clip's own picture right now? */
	public static boolean skinShows(Player p) {
		NanoClip c = NanoClip.of(p);
		return c.active() && !EraOneMk5Cloak.cloaked(p) && (c.up() ? time(p, c, partial()) < NanoPixels.EYES + .1 : !c.done());
	}

	/** Is the helmet not shut yet, or already gone (its display stays dark)? */
	public static boolean visorOff(Player p) {
		NanoClip c = NanoClip.of(p);
		return c.active() && (!c.up() || time(p, c, partial()) < NanoPixels.EYES + .1);
	}

	/** Does the unit sit where Tony's own reactor would show? */
	public static boolean unitShows(Player p) {
		NanoClip c = NanoClip.of(p);
		return (c.unit() || c.active()) && !EraOneMk5Cloak.cloaked(p)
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
				Growing g = GROWING.remove(p.getId());
				if (g != null) {
					g.close();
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
				if (!p.isInvisible() && now < c.end() + 1f) {
					NanoSounds.play(p, c, was[1], now);
				}
				was[1] = now;
			}
		}
		GROWING.entrySet().removeIf(g -> {
			if (mc.level.getEntity(g.getKey()) != null) {
				return false;
			}
			g.getValue().close();
			return true;
		});
		if (HEARD.size() > 64) {
			HEARD.keySet().removeIf(id -> mc.level.getEntity(id) == null);
		}
	}

	// ---------------------------------------------------------------- the skin and the suit

	/** One player's clip as textures: their skin, the suit, the suit's lights. Repainted when the clock steps on. */
	private static final class Growing {
		final ResourceLocation[] ids = new ResourceLocation[3];
		final DynamicTexture[] textures = new DynamicTexture[3];
		final long[] painted = { Long.MIN_VALUE, Long.MIN_VALUE };
		final Object[] from = new Object[2];
		final int[] a = new int[64 * 64], b = new int[64 * 64];

		Growing(int id) {
			for (int i = 0; i < 3; i++) {
				textures[i] = new DynamicTexture(64, 64, true);
				ids[i] = ProjectHeroMod.id("nano/" + id + "_" + i);
				Minecraft.getInstance().getTextureManager().register(ids[i], textures[i]);
			}
		}

		void upload(int i, int[] argb) {
			NativeImage image = textures[i].getPixels();
			for (int k = 0; k < argb.length; k++) {
				int c = argb[k];
				image.setPixelRGBA(k & 63, k >> 6, c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF);
			}
			textures[i].upload();
		}

		void close() {
			for (ResourceLocation id : ids) {
				Minecraft.getInstance().getTextureManager().release(id);
			}
		}
	}

	private static void forget() {
		GROWING.values().forEach(Growing::close);
		GROWING.clear();
		PIXELS.clear();
	}

	private static NanoPixels map(boolean slimArms) {
		NanoPixels m = slimArms ? slim : wide;
		if (m == null) {
			String end = slimArms ? "_slim.png" : ".png";
			int[] bones = pixels(ProjectHeroMod.id("textures/entity/ironman_nano/nano_bones" + end)), under = pixels(ProjectHeroMod.id("textures/entity/ironman_nano/nano_under" + end));
			m = new NanoPixels(bones == null ? new int[64 * 64] : bones, under == null ? new int[64 * 64] : under, slimArms);
			if (slimArms) {
				slim = m;
			} else {
				wide = m;
			}
		}
		return m;
	}

	/** The skin the game is about to draw this player with: {@code own}, or the clip's picture of it. */
	public static ResourceLocation skin(AbstractClientPlayer p, ResourceLocation own) {
		if (!skinShows(p)) {
			return own;
		}
		int[] skin = pixels(own);
		if (skin == null) {
			return own;
		}
		NanoClip c = NanoClip.of(p);
		float t = time(p, c, partial());
		boolean[] shown = shown(p);
		int bits = 0;
		for (boolean on : shown) {
			bits = bits << 1 | (on ? 1 : 0);
		}
		long key = (long) NanoPixels.frame(t) << 8 | bits << 1 | (c.up() ? 1 : 0);
		Growing g = GROWING.computeIfAbsent(p.getId(), Growing::new);
		if (g.painted[0] != key || g.from[0] != skin) {
			g.painted[0] = key;
			g.from[0] = skin;
			map(IronManSkinSuits.slim(p)).skin(t, c.up(), skin, shown, g.a);
			g.upload(0, g.a);
		}
		return g.ids[0];
	}

	/** The worn Mk XII's texture ({@code worn}: whole or battered) as far as the suit has come. */
	public static ResourceLocation suit(@Nullable Entity e, ResourceLocation worn) {
		Growing g = suitOf(e, worn);
		return g == null ? worn : g.ids[1];
	}

	/** And its lights. */
	public static ResourceLocation lights(@Nullable Entity e, ResourceLocation worn) {
		Growing g = suitOf(e, null);
		return g == null ? worn : g.ids[2];
	}

	private static @Nullable Growing suitOf(@Nullable Entity e, @Nullable ResourceLocation worn) {
		if (!(e instanceof AbstractClientPlayer p)) {
			return null;
		}
		NanoClip c = NanoClip.of(p);
		float t = c.active() ? time(p, c, partial()) : 0f;
		if (!c.active() || c.up() && t >= NanoPixels.EYES || !c.up() && c.done()) {
			return null;
		}
		int[] suit = pixels(worn != null ? worn : IronManBattleDamage.firstPersonTexture(p, "mark_12", SUIT)), lights = pixels(LIGHTS);
		if (suit == null || lights == null) {
			return null;
		}
		long key = (long) NanoPixels.frame(t) << 1 | (c.up() ? 1 : 0);
		Growing g = GROWING.computeIfAbsent(p.getId(), Growing::new);
		if (g.painted[1] != key || g.from[1] != suit) {
			g.painted[1] = key;
			g.from[1] = suit;
			map(false).suit(t, c.up(), suit, lights, g.a, g.b); // the suit's texture is made for wide arms on every wearer
			g.upload(1, g.a);
			g.upload(2, g.b);
		}
		return g;
	}

	/** Which of the wearer's second layers their skin settings show, in the order of {@code NanoPixels}. */
	private static boolean[] shown(Player p) {
		PlayerModelPart[] order = { PlayerModelPart.HAT, PlayerModelPart.JACKET, PlayerModelPart.RIGHT_SLEEVE, PlayerModelPart.LEFT_SLEEVE,
				PlayerModelPart.RIGHT_PANTS_LEG, PlayerModelPart.LEFT_PANTS_LEG };
		boolean[] on = new boolean[6];
		for (int i = 0; i < 6; i++) {
			on[i] = p.isModelPartShown(order[i]);
		}
		return on;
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

	// ---------------------------------------------------------------- the chest unit

	/** The unit: one flat box of four by four pixels on the chest, its core over the place of the suit's own reactor. */
	private static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
		private final ModelPart unit;

		Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
			super(parent);
			MeshDefinition mesh = new MeshDefinition();
			mesh.getRoot().addOrReplaceChild("unit", CubeListBuilder.create().texOffs(0, 0).addBox(-2f, 1f, -2.8f, 4f, 4f, 1f), PartPose.ZERO);
			unit = LayerDefinition.create(mesh, 16, 16).bakeRoot().getChild("unit");
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float partial,
				float age, float headYaw, float headPitch) {
			if (p.isInvisible() || p.isSpectator() || !unitShows(p)) {
				return;
			}
			NanoClip c = NanoClip.of(p);
			float t = c.active() ? time(p, c, partial) : 0f;
			if (c.active() && (t < c.end() || c.up()) && !NanoPixels.unit(t, c.up())) {
				return;
			}
			pose.pushPose();
			getParentModel().body.translateAndRotate(pose);
			if (p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ArmorItem worn && !(worn instanceof SuperheroArmorItem)) {
				pose.translate(0f, 0f, -.85f / 16f); // on the metal of a worn chestplate
			}
			unit.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(UNIT)), light, LivingEntityRenderer.getOverlayCoords(p, 0f));
			double glow = .45 + .12 * Math.sin((p.tickCount + partial) * .1);
			if (c.active()) {
				glow = c.up() ? t < NanoPixels.WAKE ? glow : 1 : t < NanoPixels.D_SHUT ? 1 : Math.max(glow, 1 - (t - NanoPixels.D_SHUT) * 1.2);
			}
			int g = (int) (255 * Math.min(1, glow));
			unit.render(pose, buffers.getBuffer(RenderType.eyes(UNIT_LIGHT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000 | g << 16 | g << 8 | g);
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- the pose

	private static float bump(double t, double a, double b, double c, double d) {
		return (float) (smooth((t - a) / (b - a)) * (1 - smooth((t - c) / (d - c))));
	}

	private static double smooth(double x) {
		x = Math.max(0, Math.min(1, x));
		return x * x * (3 - 2 * x);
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
			tap = c.from() > 0f ? 0f : bump(t, .02, NanoPixels.TAP - .02, NanoPixels.TAP + .12, NanoPixels.TAP + .5);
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

	/** First person: the helmet's pixels close in from the rim to the eyes, the eyes light, and the view opens from the eyes; going, it runs back. */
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
		if (up ? t < NanoPixels.FACE - .42 || t > NanoPixels.EYES + .5 : t > .55) {
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight(), rows = 14, cols = (int) Math.ceil(w * (double) rows / h / 2) * 2;
		for (int j = 0; j < rows; j++) {
			for (int i = 0; i < cols; i++) {
				double dx = (i + .5) / cols * 2 - 1, dy = (j + .5) / rows * 2 - 1, d = Math.min(1, Math.max(Math.abs(dx), Math.abs(dy))), n = grain(i, j);
				boolean eye = (j == 6 || j == 7) && Math.abs(dx) > .16 && Math.abs(dx) < .72;
				double shut = up ? NanoPixels.FACE - .40 + (1 - d) * .36 + n * .05 : .02 + (1 - d) * .08;
				double open = up ? NanoPixels.EYES + (eye ? 0 : .06 + Math.max(Math.abs(dx) * .5, Math.abs(dy)) * .28 + n * .05) : .16 + d * .28 + n * .05;
				if (t < shut || t >= open) {
					continue;
				}
				int x0 = w * i / cols, x1 = w * (i + 1) / cols, y0 = h * j / rows, y1 = h * (j + 1) / rows;
				boolean edge = t - shut < .035 || open - t < .035;
				int plate = j < 2 || j > 11 || Math.abs(dx) > .86 ? 0x12141C : n > .5 ? 0x1B1E29 : 0x181A25;
				g.fill(x0, y0, x1, y1, 0xFF000000 | (edge ? 0xB02427 : eye ? 0x0B0C11 : plate));
			}
		}
	}

	private static double grain(int i, int j) {
		int h = i * 374761393 + j * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xffffff) / (double) 0x1000000;
	}
}
