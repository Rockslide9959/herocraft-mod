package com.projecthero.mod.client.saiyan.scene;

import static com.projecthero.mod.saiyan.scene.SaiyanScenes.B_BOOM;
import static com.projecthero.mod.saiyan.scene.SaiyanScenes.B_CRACK;
import static com.projecthero.mod.saiyan.scene.SaiyanScenes.B_SWEEP;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.cinematic.SceneDraw;
import com.projecthero.mod.client.saiyan.potara.PotaraClient;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.5 (user): the Blue awakening's crystal shell -- the player's own skin painted over in one flat, glowing light blue, texel for
 * texel (the reference video's crystal). While it's on, the player is drawn with a copy of their skin ({@link #skin}, through
 * {@code SaiyanShellSkinMixin}) in which every texel still covered is that blue -- overlay-layer texels only where the skin has a pixel,
 * so the silhouette is exactly the model's: no inflation, no box, no z-fighting -- drawn fullbright while it's on ({@link #glowing},
 * through {@code SaiyanShellLightMixin}), so it glows its one flat blue in any light. From {@code SaiyanScenes.B_CRACK} the texels clear from the feet up
 * ({@link #breakAt}): each one shows the real skin again and throws a small shard off that very spot with a white glint. The hair is
 * covered too ({@code SaiyanHairRenderer}, through {@link #hairColour}) and goes last.
 */
public final class SceneShell {
	private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath("projecthero", "textures/entity/saiyan/white.png");
	/** The crystal as it reads: the reference's glowing light blue (sampled from its shards: cores 0x88E2F5, body 0x44ACE8). */
	public static final int CRYSTAL = 0x78E6FF;
	/**
	 * What the shell is painted in the skin: a deep saturated blue. On it goes a fullbright additive pass of {@link #GLOW} over exactly the
	 * covered texels -- uniform, so it outweighs the model's face shading: lit faces read ~0x78E6FF, shaded sides ~0x6CC2FF, flat and glowing.
	 */
	private static final int PAINT = 0x1E5A80;
	private static final int GLOW = 0x5A8CC0;
	/** As the skin texture's ABGR. */
	private static final int PAINT_ABGR = abgr(PAINT), GLOW_ABGR = abgr(GLOW);
	/** The tallest thing the sweep reaches (the hair's tips), blocks from the feet. */
	private static final float TOP = 2.5f;
	/** A shard's life once it breaks off, ticks. */
	static final float SHARD = 18f;
	private static final float PX = 1f / 16f;
	/** Each part: base layer u, v, overlay u, v (the 64x64 skin), cube origin x, y, z, height, depth, and its pivot's height above the feet (px). */
	private static final int[][] PARTS = {
			{ 0, 0, 32, 0, -4, -8, -4, 8, 8, 24 }, // head
			{ 16, 16, 16, 32, -4, 0, -2, 12, 4, 24 }, // body
			{ 40, 16, 40, 32, -3, -2, -2, 12, 4, 22 }, // right arm (x -2 when slim)
			{ 32, 48, 48, 48, -1, -2, -2, 12, 4, 22 }, // left arm
			{ 0, 16, 0, 32, -2, 0, -2, 12, 4, 12 }, // right leg
			{ 16, 48, 0, 48, -2, 0, -2, 12, 4, 12 } }; // left leg
	private static final Map<UUID, Mask> MASKS = new HashMap<>();
	private static int serial;

	private SceneShell() {
	}

	private static int abgr(int rgb) {
		return 0xFF000000 | ((rgb & 0xFF) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 0xFF);
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> MASKS.entrySet().removeIf(e -> {
			// let go of a painted skin once its shell is gone
			Player p = mc.level == null ? null : mc.level.getPlayerByUUID(e.getKey());
			boolean gone = p == null || SaiyanSceneFx.shellTime(p, 0f) < 0f;
			if (gone) {
				e.getValue().release();
			}
			return gone;
		}));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> {
			MASKS.values().forEach(Mask::release);
			MASKS.clear();
		}));
	}

	/** Shown at all ({@code t} in scene ticks)? From the explosion's peak until the last shard has fallen. */
	static boolean on(float t) {
		return t >= B_BOOM + 2 && t < B_CRACK + B_SWEEP + SHARD + 4;
	}

	/** When the piece at {@code height} (blocks above the feet) breaks off: the sweep rises from the feet, a little ragged. */
	static float breakAt(float height, long cell) {
		float k = Mth.clamp(height / TOP, 0f, 1f);
		return B_CRACK + 6 + (B_SWEEP - 14) * k + ((float) SceneDraw.hash(cell * 0x9E37L + 11) - 0.5f) * 10f;
	}

	/** One hair cube's colour under the shell, or -1 to draw it as it is; {@code height} blocks above the feet. */
	public static int hairColour(float t, float height, int index, int faceShade) {
		if (!on(t)) {
			return -1;
		}
		float age = t - breakAt(height, index * 31L + 7);
		if (age >= 0f) {
			return age < 4f ? SceneDraw.mix(0xFFFFFF, CRYSTAL, age / 4f) : -1; // a white glint as the piece comes away, then the Blue hair
		}
		return CRYSTAL;
	}

	/** How much of the shell is still on at scene time t (1 whole, 0 gone), for the soft glow round him. */
	static float cover(float t) {
		return on(t) ? 1f - Mth.clamp((t - B_CRACK) / B_SWEEP, 0f, 1f) : 0f;
	}

	/** p is wearing the shell now (drawn fullbright). */
	public static boolean glowing(AbstractClientPlayer p) {
		float t = SaiyanSceneFx.shellTime(p, 0f);
		return t >= 0f && t < B_CRACK + B_SWEEP + 6 && MASKS.containsKey(p.getUUID());
	}

	/** The shell still covers p's head (the hair's skin-tone scalp patch stays off, or it would show through as skin). */
	public static boolean coversHead(AbstractClientPlayer p, float partial) {
		float t = SaiyanSceneFx.shellTime(p, partial);
		return t >= 0f && on(t) && t < breakAt(1.5f, 0L) - 6f && MASKS.containsKey(p.getUUID());
	}

	// ---------------------------------------------------------------- the painted skin

	/** From the player renderer: the skin to draw {@code p} in now, or null for their own. */
	public static ResourceLocation skin(AbstractClientPlayer p) {
		float t = SaiyanSceneFx.shellTime(p, 0f);
		if (t < 0f) {
			return null;
		}
		Mask m = MASKS.get(p.getUUID());
		ResourceLocation own = p.getSkin().texture();
		if (m == null || !m.source.equals(own)) {
			int[] px = PotaraClient.read(own);
			if (px == null) {
				return null; // not loaded yet
			}
			if (m != null) {
				m.release();
			}
			m = new Mask(own, px);
			MASKS.put(p.getUUID(), m);
		}
		m.paint(t, p.getSkin().model() == PlayerSkin.Model.SLIM);
		return m.id;
	}

	/** One player's painted skin and its glow mask (the covered texels, for the additive glow passes). */
	private static final class Mask {
		final ResourceLocation source, id, glowId;
		final int[] skin;
		final DynamicTexture tex, glow;
		int painted = Integer.MIN_VALUE;

		Mask(ResourceLocation source, int[] skin) {
			this.source = source;
			this.skin = skin;
			int n = serial++;
			tex = new DynamicTexture(new NativeImage(64, 64, true));
			id = ProjectHeroMod.id("saiyan_shell/skin_" + n);
			Minecraft.getInstance().getTextureManager().register(id, tex);
			glow = new DynamicTexture(new NativeImage(64, 64, true));
			glowId = ProjectHeroMod.id("saiyan_shell/glow_" + n);
			Minecraft.getInstance().getTextureManager().register(glowId, glow);
		}

		/** Repaints for scene time t (once a tick): covered texels blue, cleared ones the skin. */
		void paint(float t, boolean slim) {
			int tick = (int) t;
			if (tick == painted) {
				return;
			}
			painted = tick;
			NativeImage img = tex.getPixels(), gl = glow.getPixels();
			if (img == null || gl == null) {
				return;
			}
			for (int i = 0; i < 64 * 64; i++) {
				img.setPixelRGBA(i & 63, i >> 6, skin[i]);
				gl.setPixelRGBA(i & 63, i >> 6, 0);
			}
			eachTexel(slim, (pi, f, u, v, height, base, over) -> {
				if (t < breakAt(height, base)) {
					img.setPixelRGBA(base & 63, base >> 6, PAINT_ABGR);
					gl.setPixelRGBA(base & 63, base >> 6, GLOW_ABGR);
					if ((skin[over] >>> 24) != 0) {
						img.setPixelRGBA(over & 63, over >> 6, PAINT_ABGR);
						gl.setPixelRGBA(over & 63, over >> 6, GLOW_ABGR);
					}
				}
			});
			tex.upload();
			glow.upload();
		}

		void release() {
			Minecraft.getInstance().getTextureManager().release(id);
			Minecraft.getInstance().getTextureManager().release(glowId);
		}
	}

	private interface TexelVisitor {
		/** {@code base} / {@code over}: the texel's index (x + 64y) in the base and the overlay layer; {@code height} blocks above the feet. */
		void visit(int part, int f, int u, int v, float height, int base, int over);
	}

	private static int width(int part, boolean slim) {
		return part < 2 ? 8 : part < 4 ? (slim ? 3 : 4) : 4;
	}

	private static int originX(int part, boolean slim) {
		return part == 2 && slim ? -2 : PARTS[part][4];
	}

	/** Every texel of every face of the six parts. Faces: 0 +x, 1 top, 2 +z (back), 3 -x, 4 bottom, 5 -z (front). */
	private static void eachTexel(boolean slim, TexelVisitor out) {
		for (int pi = 0; pi < PARTS.length; pi++) {
			int[] p = PARTS[pi];
			int w = width(pi, slim), h = p[7], d = p[8];
			for (int f = 0; f < 6; f++) {
				int nu = f % 3 == 0 ? d : w, nv = f % 3 == 1 ? d : h;
				for (int u = 0; u < nu; u++) {
					for (int v = 0; v < nv; v++) {
						float cy = f == 1 ? p[5] : f == 4 ? p[5] + h : p[5] + v + 0.5f;
						out.visit(pi, f, u, v, (p[9] - cy) * PX, texel(p[0], p[1], w, h, d, f, u, v), texel(p[2], p[3], w, h, d, f, u, v));
					}
				}
			}
		}
	}

	/** Where face texel (u, v) of a cube with texture origin (U, V) lies in the skin, as x + 64y (vanilla's cube layout). */
	private static int texel(int U, int V, int w, int h, int d, int f, int u, int v) {
		int x, y;
		switch (f) {
			case 5 -> { // front: the skin's left column is the player's right (-x)
				x = U + d + u;
				y = V + d + v;
			}
			case 2 -> { // back
				x = U + 2 * d + w + (w - 1 - u);
				y = V + d + v;
			}
			case 0 -> { // the player's left side, from the front edge
				x = U + d + w + u;
				y = V + d + v;
			}
			case 3 -> { // the player's right side
				x = U + (d - 1 - u);
				y = V + d + v;
			}
			case 1 -> { // top: its lower edge meets the front
				x = U + d + u;
				y = V + (d - 1 - v);
			}
			default -> { // bottom
				x = U + d + w + u;
				y = V + v;
			}
		}
		return Mth.clamp(x, 0, 63) + 64 * Mth.clamp(y, 0, 63);
	}

	// ---------------------------------------------------------------- the glow and the shards

	/** A colour scaled to brightness k (an additive pass's strength), as ARGB. */
	private static int dim(int rgb, float k) {
		k = Mth.clamp(k, 0f, 1f);
		return 0xFF000000 | ((int) (((rgb >> 16) & 0xFF) * k) << 16) | ((int) (((rgb >> 8) & 0xFF) * k) << 8) | (int) ((rgb & 0xFF) * k);
	}

	/**
	 * From SaiyanLayer (through SaiyanSceneFx.shell): the glow -- a fullbright additive pass over exactly the covered texels on the model's
	 * own geometry (no depth writes, so no z-fighting), plus a soft halo of two slightly larger additive copies, pulsing gently while whole --
	 * and the shards flying off as the texels clear.
	 */
	static void render(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, PlayerModel<?> model, float t) {
		if (!on(t)) {
			return;
		}
		ModelPart[] parts = { model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg };
		Mask m = MASKS.get(player.getUUID());
		if (m != null && t < B_CRACK + B_SWEEP) {
			float pulse = t < B_CRACK ? 0.9f + 0.1f * Mth.sin(t * 0.22f) : 1f;
			VertexConsumer glow = buffers.getBuffer(RenderType.eyes(m.glowId));
			// the skin's overlay layer too (hat, jacket, sleeves, trousers): its texels are painted as well
			ModelPart[] layers = { model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg, model.hat, model.jacket,
					model.rightSleeve, model.leftSleeve, model.rightPants, model.leftPants };
			for (ModelPart part : layers) {
				if (part.visible) {
					part.render(pose, glow, 0xF000F0, OverlayTexture.NO_OVERLAY, dim(0xFFFFFF, pulse));
				}
			}
			// the halo: the same covered texels, a little larger and faint (scaled about each part's pivot)
			float[][] halo = { { 1.07f, 0.34f }, { 1.15f, 0.16f } };
			for (float[] h : halo) {
				for (ModelPart part : parts) { // the base parts only: the halo is the silhouette, not the layers
					if (part.visible) {
						float sx = part.xScale, sy = part.yScale, sz = part.zScale;
						part.xScale = sx * h[0];
						part.yScale = sy * h[0];
						part.zScale = sz * h[0];
						part.render(pose, glow, 0xF000F0, OverlayTexture.NO_OVERLAY, dim(0xFFFFFF, h[1] * pulse));
						part.xScale = sx;
						part.yScale = sy;
						part.zScale = sz;
					}
				}
			}
		}
		if (t < B_CRACK) {
			return;
		}
		boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
		VertexConsumer vc = buffers.getBuffer(RenderType.eyes(WHITE)); // the shards glow (additive, fullbright) and fade
		Matrix4f[] mats = new Matrix4f[parts.length];
		Matrix3f[] norms = new Matrix3f[parts.length];
		for (int i = 0; i < parts.length; i++) {
			pose.pushPose();
			parts[i].translateAndRotate(pose);
			mats[i] = new Matrix4f(pose.last().pose());
			norms[i] = new Matrix3f(pose.last().normal());
			pose.popPose();
		}
		eachTexel(slim, (pi, f, u, v, height, base, over) -> {
			float age = t - breakAt(height, base);
			if (age >= 0f && age < SHARD && parts[pi].visible) {
				shard(vc, mats[pi], norms[pi], PARTS[pi], originX(pi, slim), width(pi, slim), f, u, v, age, base);
			}
		});
	}

	private static final Vector3f V = new Vector3f(), N = new Vector3f();

	/** One texel's shard: off its face, falling, shrinking, a white glint first, glowing and fading. In pixels, in the part's space. */
	private static void shard(VertexConsumer vc, Matrix4f m, Matrix3f nm, int[] p, int ox, int w, int f, int u, int v, float age, int cell) {
		float x0 = ox, y0 = p[5], z0 = p[6], x1 = ox + w, y1 = p[5] + p[7], z1 = p[6] + p[8];
		float k = age / SHARD;
		float out = 0.08f + (0.4f + 1.6f * (float) SceneDraw.hash(cell + 5L)) * age * 0.2f, drop = 0.05f * age * age, half = 0.5f * (1f - k);
		float a, b, plane;
		switch (f) {
			case 0, 3 -> {
				a = z0 + u + 0.5f;
				b = y0 + v + 0.5f;
				plane = f == 0 ? x1 + out : x0 - out;
			}
			case 1, 4 -> {
				a = x0 + u + 0.5f;
				b = z0 + v + 0.5f;
				plane = f == 1 ? y0 - out : y1 + out;
			}
			default -> {
				a = x0 + u + 0.5f;
				b = y0 + v + 0.5f;
				plane = f == 2 ? z1 + out : z0 - out;
			}
		}
		int rgb = age < 3f ? SceneDraw.mix(0xFFFFFF, 0x88E2F5, age / 3f) : 0x88E2F5;
		float[][] c;
		switch (f) {
			case 0, 3 -> c = new float[][] { { plane, b - half, a - half }, { plane, b + half, a - half }, { plane, b + half, a + half }, { plane, b - half, a + half } };
			case 1, 4 -> c = new float[][] { { a - half, plane, b - half }, { a + half, plane, b - half }, { a + half, plane, b + half }, { a - half, plane, b + half } };
			default -> c = new float[][] { { a - half, b - half, plane }, { a - half, b + half, plane }, { a + half, b + half, plane }, { a + half, b - half, plane } };
		}
		nm.transform(f == 0 ? 1 : f == 3 ? -1 : 0, f == 1 ? -1 : f == 4 ? 1 : 0, f == 2 ? 1 : f == 5 ? -1 : 0, N);
		int argb = dim(rgb, 1f - k * k);
		for (int side = 0; side < 2; side++) { // both windings: seen from either side
			for (int j = 0; j < 4; j++) {
				float[] q = c[side == 0 ? j : 3 - j];
				m.transformPosition(q[0] * PX, (q[1] + drop) * PX, q[2] * PX, V);
				vc.addVertex(V.x, V.y, V.z, argb, 0.5f, 0.5f, OverlayTexture.NO_OVERLAY, 0xF000F0, N.x, N.y, N.z);
			}
		}
	}
}
