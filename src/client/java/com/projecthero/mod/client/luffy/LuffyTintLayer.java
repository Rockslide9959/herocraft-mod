package com.projecthero.mod.client.luffy;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.luffy.Luffy;
import com.projecthero.mod.luffy.LuffyGear;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.7 rework (user: "the gears you made are see through and bad"): each Gear is a <b>solid</b> recolour of the player's own skin
 * (no character skin is drawn or shipped). The skin is read back once, recoloured per Gear into an opaque texture of its own, and the
 * model is drawn again with it (cutout, never translucent) a hair bigger, so it covers the plain skin completely:
 * <ul>
 *   <li>Gear 2: the skin flushed pink-red with the blood pumping (the steam is particles);</li>
 *   <li>Boundman: a deep red-brown body with black Armament arms; Snakeman: dark plum with black arms; Tankman: a warm orange-red;</li>
 *   <li>Gear 5: everything white (the clothes stay as light shades of themselves), the hat layer turned into a white cloud of hair;</li>
 *   <li>Armament Haki in any Gear: the arms black.</li>
 * </ul>
 * Textures are cached per skin and style, released on disconnect ({@link #reset}).
 */
public final class LuffyTintLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final Map<String, ResourceLocation> MADE = new HashMap<>();
	private static final Map<String, DynamicTexture> TEXTURES = new HashMap<>();

	public LuffyTintLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	/** The recolour style: 0 none, 1 Gear 2, 2 Boundman, 3 Snakeman, 4 Tankman, 5 Gear 5; +8 for black (Armament) arms. */
	static int style(AbstractClientPlayer p) {
		LuffyGear g = Luffy.gear(p);
		int s = switch (g) {
			case GEAR2 -> 1;
			case BOUNDMAN -> 2;
			case SNAKEMAN -> 3;
			case TANKMAN -> 4;
			case GEAR5 -> 5;
			default -> 0;
		};
		if (Luffy.armament(p) || g == LuffyGear.BOUNDMAN || g == LuffyGear.SNAKEMAN) {
			s |= 8;
		}
		return s;
	}

	public static void reset() {
		for (DynamicTexture t : TEXTURES.values()) {
			t.close();
		}
		for (ResourceLocation id : MADE.values()) {
			Minecraft.getInstance().getTextureManager().release(id);
		}
		TEXTURES.clear();
		MADE.clear();
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount,
			float partial, float age, float headYaw, float headPitch) {
		if (!Luffy.hasPower(p) || p.isInvisible()) {
			return;
		}
		int style = style(p);
		if (style == 0) {
			return;
		}
		ResourceLocation tex = recoloured(p.getSkin().texture(), style);
		if (tex == null) {
			return;
		}
		PlayerModel<AbstractClientPlayer> m = getParentModel();
		pose.pushPose();
		pose.scale(1.006f, 1.006f, 1.006f);
		m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), light, LivingEntityRenderer.getOverlayCoords(p, 0f), -1);
		pose.popPose();
	}

	/** The skin in {@code style}'s colours (opaque where the skin is), made once and cached; null if the skin can't be read yet. */
	static ResourceLocation recoloured(ResourceLocation skin, int style) {
		String key = skin + "#" + style;
		ResourceLocation made = MADE.get(key);
		if (made != null) {
			return made;
		}
		NativeImage src = read(skin);
		if (src == null) {
			return null;
		}
		NativeImage out = new NativeImage(src.getWidth(), src.getHeight(), true);
		int w = src.getWidth();
		int h = src.getHeight();
		float k = w / 64f;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int abgr = src.getPixelRGBA(x, y);
				int a = (abgr >>> 24) & 255;
				int r = abgr & 255;
				int g = (abgr >> 8) & 255;
				int b = (abgr >> 16) & 255;
				int[] c = recolour(style & 7, r, g, b);
				if ((style & 8) != 0 && arm(x / k, y / k, h / k)) {
					float lum = 0.3f * r + 0.59f * g + 0.11f * b;
					int v = (int) (16 + lum * 0.16f);
					c = new int[] { v, v, v + 4 };
				}
				out.setPixelRGBA(x, y, (a << 24) | (Math.min(255, c[2]) << 16) | (Math.min(255, c[1]) << 8) | Math.min(255, c[0]));
			}
		}
		if ((style & 7) == 5) {
			cloudHair(out, k);
		}
		src.close();
		DynamicTexture dyn = new DynamicTexture(out);
		ResourceLocation id = ProjectHeroMod.id("luffy_skin/" + Integer.toHexString(key.hashCode()));
		Minecraft.getInstance().getTextureManager().register(id, dyn);
		TEXTURES.put(key, dyn);
		MADE.put(key, id);
		return id;
	}

	private static int[] recolour(int style, int r, int g, int b) {
		float lum = 0.3f * r + 0.59f * g + 0.11f * b;
		return switch (style) {
			case 1 -> new int[] { (int) (r * 0.75f + 80), (int) (g * 0.55f + 18), (int) (b * 0.6f + 22) }; // flushed pink-red
			case 2 -> new int[] { (int) (r * 0.6f + 60), (int) (g * 0.4f + 14), (int) (b * 0.38f + 10) }; // Boundman red-brown
			case 3 -> new int[] { (int) (r * 0.45f + 40), (int) (g * 0.3f + 12), (int) (b * 0.45f + 36) }; // Snakeman plum
			case 4 -> new int[] { (int) (r * 0.6f + 90), (int) (g * 0.5f + 40), (int) (b * 0.35f + 10) }; // Tankman orange
			case 5 -> {
				int v = (int) (196 + lum * 0.23f); // white, the clothes as light shades
				yield new int[] { v, v, Math.min(255, v + 6) };
			}
			default -> new int[] { r, g, b };
		};
	}

	/** Is (x, y) (64-px skin space) on an arm, base or sleeve layer? */
	private static boolean arm(float x, float y, float h) {
		if (x >= 40 && x < 56 && y >= 16 && y < 48) {
			return true; // right arm + its sleeve
		}
		return h >= 64 && x >= 32 && x < 64 && y >= 48 && y < 64; // left arm + its sleeve
	}

	/** Gear 5: the head's outer layer (the hat) a cloud of white hair -- the top full, the sides ragged to the brow. */
	private static void cloudHair(NativeImage img, float k) {
		int white = 0xFFFAFAFF;
		int shade = 0xFFE6E8F0;
		for (int y = 0; y < (int) (16 * k); y++) {
			for (int x = (int) (32 * k); x < (int) (64 * k); x++) {
				float sx = x / k - 32;
				float sy = y / k;
				boolean top = sy < 8 && sx >= 8 && sx < 16; // the top face
				boolean side = sy >= 8;
				if (side) {
					float row = sy - 8; // 0 at the top of the head's sides
					float faceX = sx % 8;
					boolean front = sx >= 8 && sx < 16;
					// ragged locks: deeper on the sides and back, only a fringe over the face
					float depth = front ? 2.0f + ((int) faceX % 3 == 0 ? 1f : 0f) : 4.0f + ((int) faceX % 2) * 1.5f;
					if (row < depth) {
						img.setPixelRGBA(x, y, ((int) faceX + (int) row) % 3 == 0 ? shade : white);
					}
				} else if (top) {
					img.setPixelRGBA(x, y, ((int) sx + (int) sy) % 4 == 0 ? shade : white);
				}
			}
		}
	}

	/** The skin texture's pixels, read back from the GPU (as {@code ElasticityClient.skinColour} does); null if not loaded. */
	private static NativeImage read(ResourceLocation skin) {
		try {
			AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(skin);
			RenderSystem.bindTexture(tex.getId());
			int w = GlStateManager._getTexLevelParameter(0x0DE1, 0, 0x1000);
			int h = GlStateManager._getTexLevelParameter(0x0DE1, 0, 0x1001);
			if (w < 64 || h < 32) {
				return null;
			}
			NativeImage img = new NativeImage(w, h, false);
			img.downloadTexture(0, false);
			return img;
		} catch (RuntimeException e) {
			return null;
		}
	}
}
