package com.projecthero.mod.client.dinocharge;

import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.miraculous.queenbee.QueenBeeRender;
import com.projecthero.mod.client.render.OverlayStrips;
import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.kit.RangerKit;
import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.Miraculous;
import com.projecthero.mod.miraculous.MiraculousConfig;
import com.projecthero.mod.miraculous.data.MiraculousState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2: a Dino Charge Ranger drawn over a player. The suits are the user's PlanetMinecraft skins (sources below), whole
 * skins (helmet and all), each on its own arm model: Red, Black, Blue and Green are wide, Pink is slim.
 *
 * <ul>
 * <li>Red (Tyler Navarro): planetminecraft.com/skin/power-rangers-dino-charge-tyler-navarro-red-tyrannosaurus-ranger/</li>
 * <li>Black (Chase Randall): planetminecraft.com/skin/power-rangers-dino-charge-chase-randall-black-parasaur-ranger/</li>
 * <li>Blue (Koda): planetminecraft.com/skin/power-rangers-dino-charge-koda-blue-stegosaurus-ranger/</li>
 * <li>Green (Riley Griffin): planetminecraft.com/skin/power-rangers-dino-charge-riley-griffin-green-raptor-ranger/</li>
 * <li>Pink (Shelby Watkins): planetminecraft.com/skin/power-rangers-dino-charge-shelby-watkins-pink-triceratops-ranger/</li>
 * </ul>
 *
 * <p>The morph ({@link #cover}): over the core's transformation time the suit builds texel by texel from the boots up (legs,
 * body, arms, the helmet last), its leading edge a band of the Ranger's colour; once it is all on, the wearer's own body is
 * hidden and the suit is drawn at the body's exact size. Super Charge adds a pulsing gold shell. The Dino Com (detransformed)
 * sits on the left wrist; weapons appear in the right hand while a move uses them.
 */
public final class RangerRender {
	private static final int FRAMES = 32;
	public static final float BASE_INFLATE = 0.02f;

	private static final Map<Kwami, ResourceLocation> SKIN = new EnumMap<>(Kwami.class);
	private static final Map<Kwami, ResourceLocation[]> FRAMES_OF = new EnumMap<>(Kwami.class);
	private static final PlayerModel<?>[][] MODELS = new PlayerModel<?>[2][3];

	static {
		for (Kwami k : Kwami.values()) {
			if (k.ranger()) {
				SKIN.put(k, ProjectHeroMod.id("textures/entity/dinocharge/" + k.heroKey + ".png"));
			}
		}
	}

	private RangerRender() {
	}

	/** The skin's arm model: only Pink's is slim. */
	public static boolean slim(Kwami k) {
		return k == Kwami.PINK_ENERGEM;
	}

	public static ResourceLocation skin(Kwami k) {
		return SKIN.get(k);
	}

	// ---------------------------------------------------------------- models

	/** [slim][0 base inflated, 1 overlay, 2 base exact]. */
	@SuppressWarnings("unchecked")
	private static PlayerModel<LivingEntity> model(boolean slim, int kind) {
		int s = slim ? 1 : 0;
		if (MODELS[s][kind] == null) {
			float inflate = kind == 0 ? BASE_INFLATE : 0f;
			MODELS[s][kind] = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(inflate), slim), 64, 64).bakeRoot(),
					slim);
		}
		return (PlayerModel<LivingEntity>) MODELS[s][kind];
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static PlayerModel<LivingEntity> posed(PlayerModel<LivingEntity> m, HumanoidModel<?> parent, boolean overlay) {
		((HumanoidModel) parent).copyPropertiesTo(m);
		m.jacket.copyFrom(m.body);
		m.leftSleeve.copyFrom(m.leftArm);
		m.rightSleeve.copyFrom(m.rightArm);
		m.leftPants.copyFrom(m.leftLeg);
		m.rightPants.copyFrom(m.rightLeg);
		m.hat.copyFrom(m.head);
		m.head.visible = m.body.visible = m.leftArm.visible = m.rightArm.visible = m.leftLeg.visible = m.rightLeg.visible = !overlay;
		m.hat.visible = m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = m.leftPants.visible = m.rightPants.visible = overlay;
		return m;
	}

	// ---------------------------------------------------------------- the morph

	/** How much of the suit shows, 0..1. */
	public static float cover(Player player, float partial) {
		MiraculousState s = Miraculous.peek(player);
		if (s == null || !s.hasPower || player.level() == null) {
			return 0f;
		}
		Kwami k = Kwami.byId(s.kwami);
		if (k == null || !k.ranger()) {
			return 0f;
		}
		float total = MiraculousConfig.TRANSFORM_TICKS;
		float age = player.level().getGameTime() - s.formChangeAt + partial;
		if (age < 0f && age > -40f) {
			age = 0f;
		}
		if (s.transformed) {
			if (s.formChangeAt <= 0L || age >= total || age < 0f) {
				return 1f;
			}
			return Mth.clamp(age / total, 0f, 1f);
		}
		if (s.formChangeAt <= 0L || age >= total || age < 0f) {
			return 0f;
		}
		return 1f - Mth.clamp(age / total, 0f, 1f);
	}

	private static float[] orders;

	/** When skin texel (u, v) appears, 0..1: from the boots (model y 32) up to the top of the helmet (y -8), with grain. */
	public static float order(int u, int v) {
		if (orders == null) {
			float[] o = new float[64 * 64];
			for (int y = 0; y < 64; y++) {
				for (int x = 0; x < 64; x++) {
					o[y * 64 + x] = computeOrder(x, y);
				}
			}
			orders = o;
		}
		return u < 0 || v < 0 || u >= 64 || v >= 64 ? 2f : orders[v * 64 + u];
	}

	private static float computeOrder(int u, int v) {
		if (v < 16 && u >= 32) {
			u -= 32;
		} else if (v >= 32 && v < 48) {
			v -= 16;
		} else if (v >= 48 && u < 16) {
			u += 16;
		} else if (v >= 48 && u >= 48) {
			u -= 16;
		}
		float h = OverlayStrips.height(u, v);
		if (h < 0f) {
			return 2f;
		}
		// h: 0 the top of the head .. 32 the soles; the arms (v 16..32, u 40..56 / 32..48 in the lower half) come after the body
		float up = 1f - h / 32f;
		boolean arm = (v >= 16 && v < 32 && u >= 40 && u < 56) || (v >= 48 && u >= 32 && u < 48);
		if (arm) {
			up = Math.min(0.92f, up + 0.18f);
		}
		return Mth.clamp(0.02f + 0.86f * up + 0.1f * hash(u, v), 0f, 0.995f);
	}

	private static float hash(int x, int y) {
		int h = x * 374761393 + y * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFF) / 65535f;
	}

	public static ResourceLocation texture(Kwami k, float cover) {
		ResourceLocation full = skin(k);
		if (cover >= 0.999f) {
			return full;
		}
		ResourceLocation[] f = FRAMES_OF.get(k);
		if (f == null) {
			f = build(full, k);
			FRAMES_OF.put(k, f);
		}
		if (f.length == 0) {
			return full;
		}
		return f[Math.max(0, Math.min(FRAMES, Math.round(cover * FRAMES)))];
	}

	private static ResourceLocation[] build(ResourceLocation tex, Kwami k) {
		Minecraft mc = Minecraft.getInstance();
		Optional<Resource> res = mc.getResourceManager().getResource(tex);
		if (res.isEmpty()) {
			return new ResourceLocation[0];
		}
		NativeImage src;
		try (InputStream in = res.get().open()) {
			src = NativeImage.read(in);
		} catch (Exception e) {
			ProjectHeroMod.LOGGER.warn("[dinocharge] could not read the suit for the morph", e);
			return new ResourceLocation[0];
		}
		int size = src.getWidth();
		int scale = Math.max(1, size / 64);
		int c = k.color;
		ResourceLocation[] out = new ResourceLocation[FRAMES + 1];
		for (int i = 0; i <= FRAMES; i++) {
			float line = i / (float) FRAMES;
			NativeImage img = new NativeImage(size, size, true);
			for (int y = 0; y < size; y++) {
				for (int x = 0; x < size; x++) {
					int px = src.getPixelRGBA(x, y);
					float o = order(x / scale, y / scale);
					if (o > line || i == 0) {
						img.setPixelRGBA(x, y, 0);
					} else if (i < FRAMES && line - o < 0.08f && ((px >>> 24) & 0xFF) > 0) {
						img.setPixelRGBA(x, y, edge(px, c, (line - o) / 0.08f));
					} else {
						img.setPixelRGBA(x, y, px);
					}
				}
			}
			out[i] = mc.getTextureManager().register("projecthero_ranger_" + k.id + "_" + i, new DynamicTexture(img));
		}
		src.close();
		return out;
	}

	/** The morph's leading edge: the Ranger's colour, brightened, fading into the texel. NativeImage is ABGR. */
	private static int edge(int abgr, int rgb, float t) {
		int a = (abgr >>> 24) & 0xFF, b = (abgr >>> 16) & 0xFF, g = (abgr >>> 8) & 0xFF, r = abgr & 0xFF;
		int er = Math.min(255, ((rgb >> 16) & 0xFF) + 90), eg = Math.min(255, ((rgb >> 8) & 0xFF) + 90), eb = Math.min(255, (rgb & 0xFF) + 90);
		float kk = 1f - t;
		r = (int) Mth.lerp(kk, r, er);
		g = (int) Mth.lerp(kk, g, eg);
		b = (int) Mth.lerp(kk, b, eb);
		return (a << 24) | (b << 16) | (g << 8) | r;
	}

	// ---------------------------------------------------------------- drawing

	public static void renderSuit(PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> parent, Kwami k, float cover, boolean superCharge,
			float age) {
		if (cover <= 0f) {
			return;
		}
		boolean slim = slim(k);
		ResourceLocation tex = texture(k, cover);
		var vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
		posed(model(slim, cover >= 0.999f ? 2 : 0), parent, false).renderToBuffer(pose, vc, light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		posed(model(slim, 1), parent, true).renderToBuffer(pose, vc, light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		if (superCharge && cover >= 0.999f) {
			// Super Charge: a pulsing gold shell round the whole suit
			int alpha = (int) (70 + 50 * Mth.sin(age * 0.35f));
			int argb = (alpha << 24) | 0xFFD040;
			var glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(tex));
			pose.pushPose();
			pose.scale(1.06f, 1.03f, 1.06f);
			pose.translate(0, -0.02f, 0);
			posed(model(slim, 1), parent, true).renderToBuffer(pose, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, argb);
			posed(model(slim, 0), parent, false).renderToBuffer(pose, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, argb);
			pose.popPose();
		}
	}

	/** First person: the suit's sleeve over the arm. */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, ModelPart arm, boolean right, Kwami k, float cover) {
		boolean slim = slim(k);
		PlayerModel<LivingEntity> m = model(slim, 0);
		PlayerModel<LivingEntity> o = model(slim, 1);
		ModelPart a = right ? m.rightArm : m.leftArm;
		ModelPart sleeve = right ? o.rightSleeve : o.leftSleeve;
		a.copyFrom(arm);
		sleeve.copyFrom(arm);
		a.visible = true;
		sleeve.visible = true;
		ResourceLocation tex = texture(k, cover);
		a.render(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY);
		sleeve.render(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY);
	}

	private static VertexConsumer boxes(MultiBufferSource buffers) {
		return buffers.getBuffer(RenderType.entityCutoutNoCull(com.projecthero.mod.client.maxsteel.TurboDraw.WHITE));
	}

	private static final int GREY = 0x3A3D44, GREY_L = 0x8A9099, SILVER = 0xC8CED6, GOLD = 0xE2B23A, BLACK = 0x18181C;

	/**
	 * The Dino Com on the left wrist: a dark grey bracer with a silver face and the Energem set in it (glowing while morphed --
	 * though then the suit covers it).
	 */
	public static void renderDinoCom(PoseStack pose, MultiBufferSource buffers, int light, ModelPart leftArm, Kwami k, boolean on) {
		VertexConsumer vc = boxes(buffers);
		pose.pushPose();
		leftArm.translateAndRotate(pose);
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		float y = 8.6f;
		float ax = 1f; // the arm's centre is x +1 for the left arm (wide); close enough for slim
		QueenBeeRender.box(vc, pose, ax, y, 0f, 2.25f, 1.1f, 2.25f, GREY, light);
		QueenBeeRender.box(vc, pose, ax, y - 1.15f, 0f, 2.3f, 0.12f, 2.3f, GREY_L, light);
		QueenBeeRender.box(vc, pose, ax, y + 1.15f, 0f, 2.3f, 0.12f, 2.3f, GREY_L, light);
		// the face on the outside of the wrist (+x) with the Energem
		QueenBeeRender.box(vc, pose, ax + 2.35f, y, 0f, 0.2f, 0.9f, 1.3f, SILVER, light);
		int gem = k.color & 0xFFFFFF;
		QueenBeeRender.box(vc, pose, ax + 2.6f, y, 0f, 0.18f, 0.55f, 0.55f, gem, LightTexture.FULL_BRIGHT);
		pose.popPose();
	}

	/** A weapon in the right hand (the pose is at the fist, blade along -z). */
	public static void renderWeapon(PoseStack pose, MultiBufferSource buffers, int light, Kwami k, int kind) {
		VertexConsumer vc = boxes(buffers);
		int c = k.color & 0xFFFFFF;
		int glow = LightTexture.FULL_BRIGHT;
		pose.pushPose();
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		if (kind == RangerKit.WEAPON_SABER) {
			// the Dino Saber: a dark grip, the Ranger's colour on the guard, a long silver blade with a gold edge
			QueenBeeRender.box(vc, pose, 0f, 0f, 1.5f, 0.6f, 0.6f, 2.2f, BLACK, light);
			QueenBeeRender.box(vc, pose, 0f, 0f, -1.0f, 1.6f, 0.9f, 0.5f, c, light);
			QueenBeeRender.box(vc, pose, 0f, 0f, -7.5f, 0.25f, 0.8f, 6.2f, SILVER, light);
			QueenBeeRender.box(vc, pose, 0f, 0.85f, -7.5f, 0.2f, 0.12f, 6.0f, GOLD, light);
			QueenBeeRender.box(vc, pose, 0f, -0.1f, -7.5f, 0.28f, 0.2f, 6.0f, c, glow);
		} else {
			switch (k) {
				case RED_ENERGEM -> { // the T-Smasher: a hammer with a jawed head
					QueenBeeRender.box(vc, pose, 0f, 0f, -2f, 0.5f, 0.5f, 5f, BLACK, light);
					QueenBeeRender.box(vc, pose, 0f, 0f, -7.5f, 2.2f, 1.8f, 1.6f, c, light);
					QueenBeeRender.box(vc, pose, 0f, -1.9f, -7.5f, 2f, 0.3f, 1.4f, SILVER, light);
					QueenBeeRender.box(vc, pose, 0f, 1.9f, -7.5f, 2f, 0.3f, 1.4f, SILVER, light);
				}
				case BLACK_ENERGEM -> { // the Para Chopper: an axe
					QueenBeeRender.box(vc, pose, 0f, 0f, -3f, 0.45f, 0.45f, 6f, BLACK, light);
					QueenBeeRender.box(vc, pose, 0f, 1.6f, -8f, 0.3f, 2.2f, 1.6f, SILVER, light);
					QueenBeeRender.box(vc, pose, 0f, 3.6f, -8f, 0.35f, 0.25f, 1.7f, c, glow);
				}
				case BLUE_ENERGEM -> { // the Stego Shield: a spiked plate on the forearm
					QueenBeeRender.box(vc, pose, 0f, 0f, -1f, 0.5f, 4.5f, 3.5f, c, light);
					QueenBeeRender.box(vc, pose, -0.6f, 0f, -1f, 0.2f, 3.5f, 2.5f, SILVER, light);
					for (int i = -1; i <= 1; i++) {
						QueenBeeRender.box(vc, pose, -0.9f, i * 2.2f, -1f, 0.5f, 0.5f, 0.5f, GOLD, light);
					}
				}
				case GREEN_ENERGEM -> { // the Raptor Claw: three blades from the fist
					for (int i = -1; i <= 1; i++) {
						QueenBeeRender.box(vc, pose, 0f, i * 0.9f, -4f, 0.2f, 0.25f, 3.5f, SILVER, light);
						QueenBeeRender.box(vc, pose, 0f, i * 0.9f, -7.6f, 0.15f, 0.18f, 0.3f, c, glow);
					}
					QueenBeeRender.box(vc, pose, 0f, 0f, -0.6f, 1.1f, 1.6f, 0.6f, c, light);
				}
				case PINK_ENERGEM -> { // the Tricera Drill: a cone of rings
					for (int i = 0; i < 5; i++) {
						float r = 1.8f - i * 0.35f;
						QueenBeeRender.box(vc, pose, 0f, 0f, -2f - i * 1.4f, r, r, 0.7f, i % 2 == 0 ? c : SILVER, light);
					}
				}
				default -> {
				}
			}
		}
		pose.popPose();
	}

	/** The weapon a Ranger is holding now (0 none). */
	public static int weaponOf(Player p) {
		MiraculousState s = Miraculous.peek(p);
		if (s == null || p.level() == null) {
			return 0;
		}
		return s.val(RangerKit.V_WEAPON_UNTIL) > p.level().getGameTime() ? (int) s.val(RangerKit.V_WEAPON) : 0;
	}

	public static boolean superCharged(Player p) {
		return DinoCharge.superCharged(p);
	}
}
