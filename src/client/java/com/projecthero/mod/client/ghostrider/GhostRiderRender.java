package com.projecthero.mod.client.ghostrider;

import java.io.InputStream;
import java.util.Optional;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.data.GhostRiderState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import org.joml.Vector3f;

/**
 * Ghost Rider drawn over a player: a second, wide player model a hair larger than the wearer's (the Nova uniform technique).
 *
 * <p>v0.18.11 (user: "Use this skin for the new ghost rider model please"): the skin is "Ghost Rider Revamped" by Kill3rCreeper,
 * https://www.planetminecraft.com/skin/ghost-rider-revamped/ (64x64, wide arms), prepared by {@code scratchpad/ghostrider_skin_v01811.js}:
 * the flat flames of its hat layer are left out for the 3D fire, and it comes in three states -- {@link #BONE} before he ignites (bare
 * skull, dead sockets, unlit collar), {@link #SKIN} burning, and the same in blue for full Vengeance.
 *
 * <p><b>The change</b> ({@link #anim}) is a function of the ticks since it began, laid out in {@link GhostRiderConfig}; its pieces are
 * {@link GhostRiderChange} (the leather wrapping on, the face melting, the burst) and {@link GhostRiderFlames} (the blaze, settling into
 * his everyday fire). While the face is going, the wearer's own head is hidden ({@link #hidesHead}) and drawn here instead.
 *
 * <p><b>The Half Spirit</b> (by day): only the skull and the hands ({@link #halfMask}) -- the wearer's own body and clothes stay. The
 * same change without the leather. Rising to the full Spirit wraps the leather on with the skull already lit, then flares; sunrise
 * burns the leather off again.
 */
public final class GhostRiderRender {
	public static final ResourceLocation SKIN = tex("ghost_rider"), SKIN_BLUE = tex("ghost_rider_blue"), BONE = tex("ghost_rider_bone");
	public static final ResourceLocation GLOW = tex("ghost_rider_glow"), GLOW_BLUE = tex("ghost_rider_glow_blue");

	private static ResourceLocation tex(String name) {
		return ProjectHeroMod.id("textures/entity/ghost_rider/" + name + ".png");
	}

	/** What of him is drawn: the whole Rider, the Half Spirit's skull and hands only, or the leather going on or off over those. */
	public static final int WHOLE = 0, HALF_ONLY = 1, UNION = 2;

	private static PlayerModel<LivingEntity> model;
	private static final java.util.Map<ResourceLocation, ResourceLocation> HANDS = new java.util.HashMap<>();

	/** The animated fire sprites: hellfire, or its blue while Vengeance burns. */
	static TextureAtlasSprite fire(int i, boolean blue) {
		if (blue) {
			return net.minecraft.client.Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS)
					.getSprite(ResourceLocation.withDefaultNamespace(i == 0 ? "block/soul_fire_0" : "block/soul_fire_1"));
		}
		return (i == 0 ? ModelBakery.FIRE_0 : ModelBakery.FIRE_1).sprite();
	}

	private GhostRiderRender() {
	}

	/**
	 * Where the change is at this frame.
	 *
	 * @param wrap how far the leather has come round him, 0..1
	 * @param melt how far the face has gone, 0 his own .. 1 bare skull (past 1 while the bone cools)
	 * @param skull the size of his fire: 0 unlit, 1 normal, more with Vengeance
	 * @param blaze how far the fire has swallowed his head, 0..1
	 * @param age ticks into the change ({@link GhostRiderConfig#changeAge}), or -1 when nothing is changing
	 * @param back he is turning human again
	 */
	public record Anim(float wrap, float melt, float skull, float blaze, int mask, float age, boolean back, boolean blue) {
		/** The Half Spirit's burning hands go out as the gloves close at nightfall, and catch again at sunrise. */
		float handFire() {
			if (mask != UNION) {
				return 1f;
			}
			return back ? GhostRiderFlames.smooth(age / 12f) : 1f - GhostRiderFlames.smooth((age - GhostRiderConfig.RISE_FLARE) / 14f);
		}

		static final Anim NONE = new Anim(0f, 0f, 0f, 0f, WHOLE, -1f, false, false);
		static final Anim FULL = new Anim(1f, 1f, 1f, 0f, WHOLE, -1f, false, false);
		static final Anim HALF = new Anim(0f, 1f, 1f, 0f, HALF_ONLY, -1f, false, false);

		/** v0.18.11: the fire grows with his Vengeance, and burns tallest while it is blue. */
		Anim burning(float vengeance, boolean blue) {
			return new Anim(wrap, melt, skull * (blue ? 1.45f : 0.9f + 0.4f * vengeance), blaze, mask, age, back, blue);
		}

		/** Is base texel ({@code u}, {@code v}) hidden under Ghost Rider at this frame? (The wearer's second layer there goes.) */
		public boolean shows(int u, int v, float time) {
			int[] b = toBase(u, v);
			if (b[1] < 16) {
				return melt > 0f;
			}
			if (mask != WHOLE && halfMask(b[0], b[1])) {
				return handCover() >= handOrder(b[0], b[1]);
			}
			return mask != HALF_ONLY && GhostRiderChange.covered(b[0], b[1], wrap, time);
		}

		/** The Half Spirit's hands char over while the face goes. */
		float handCover() {
			return melt;
		}

		public boolean anything() {
			return wrap > 0f || melt > 0f || skull > 0f;
		}

		/** Nothing is under way: draw the finished form. */
		boolean settled() {
			return age < 0f;
		}

		/** How far inside its finished size the skull is drawn: it fits inside the face while there is one. */
		float inset() {
			if (settled() || mask == UNION) {
				return 0f;
			}
			return back ? Mth.clamp(age / 6f, 0f, 1f) : 1f - GhostRiderFlames.smooth((age - GhostRiderConfig.BURST_TICK - 3f) / 12f);
		}

		/** The wearer's own head is not drawn: this class draws what is left of it. */
		boolean ownHead() {
			return melt > 0f && inset() > 0f;
		}

		/** Ticks since the skull burst alight, or -1. */
		float sinceBurst() {
			return settled() || back || mask == UNION ? -1f : age - GhostRiderConfig.BURST_TICK;
		}
	}

	public static PlayerModel<LivingEntity> model() {
		if (model == null) {
			MeshDefinition mesh = PlayerModel.createMesh(new CubeDeformation(0.04f), false);
			model = new PlayerModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot(), false);
		}
		return model;
	}

	private static GhostRiderState state(Player player) {
		return player.getAttachedOrElse(ModAttachments.GHOST_RIDER_STATE, null);
	}

	public static Anim anim(Player player, float partial) {
		Anim a = change(player, partial);
		GhostRiderState s = state(player);
		return a.skull() <= 0f || s == null ? a
				: a.burning(Mth.clamp(s.vengeance / GhostRiderConfig.VENGEANCE_MAX, 0f, 1f), com.projecthero.mod.ghostrider.GhostRider.blue(player));
	}

	private static Anim change(Player player, float partial) {
		GhostRiderState s = state(player);
		if (s == null || !s.hasPower || player.level() == null) {
			return Anim.NONE;
		}
		float since = player.level().getGameTime() - s.formChangeAt + partial;
		if (since < 0f && since > -40f) {
			since = 0f;
		}
		boolean idle = s.formChangeAt <= 0L || since < 0f;
		if (s.transformed && s.halfShift) {
			if (!s.half) {
				// Half -> full: the leather wraps on, the skull already lit, and the fire flares as it closes
				if (idle || since >= GhostRiderConfig.RISE_TICKS) {
					return Anim.FULL;
				}
				float flare = GhostRiderFlames.smooth((since - GhostRiderConfig.RISE_FLARE + 3f) / 4f)
						* (1f - GhostRiderFlames.smooth((since - GhostRiderConfig.RISE_FLARE - 3f) / 15f));
				return new Anim(Math.min(1f, since / GhostRiderConfig.WRAP_TICKS), 1f, 1f + 0.25f * flare, 0.75f * flare, UNION, since, false, false);
			}
			// sunrise, full -> Half: the leather burns off, the skull and hands stay
			if (idle || since >= GhostRiderConfig.REVERT_TICKS) {
				return Anim.HALF;
			}
			return new Anim(1f - since / GhostRiderConfig.REVERT_TICKS, 1f, 1f, 0f, UNION, since, true, false);
		}
		int mask = s.half ? HALF_ONLY : WHOLE;
		if (s.transformed) {
			float age = GhostRiderConfig.changeAge(s.half, since);
			if (idle || age >= GhostRiderConfig.TRANSFORM_TICKS) {
				return s.half ? Anim.HALF : Anim.FULL;
			}
			float wrap = s.half ? 0f : Math.min(1f, age / GhostRiderConfig.WRAP_TICKS);
			float melt = Math.max(0f, (age - GhostRiderConfig.MELT_START) / (GhostRiderConfig.MELT_END - GhostRiderConfig.MELT_START));
			float lit = GhostRiderFlames.smooth((age - GhostRiderConfig.BURST_TICK) / 2.5f);
			float blaze = lit * (1f - GhostRiderFlames.smooth((age - GhostRiderConfig.CALM_TICK) / (GhostRiderConfig.TRANSFORM_TICKS - GhostRiderConfig.CALM_TICK)));
			return new Anim(wrap, melt, lit, blaze, mask, age, false, false);
		}
		if (idle || since >= GhostRiderConfig.REVERT_TICKS) {
			return Anim.NONE;
		}
		// back to human: the fire flares once and gutters, the flesh closes over the bone, the leather burns off him
		float skull = (1f - GhostRiderFlames.smooth((since - 2f) / 11f)) * (1f + 0.35f * Mth.sin(Math.min(1f, since / 6f) * Mth.PI));
		float melt = 1f - Mth.clamp((since - 8f) / 30f, 0f, 1f);
		float wrap = s.half ? 0f : 1f - Mth.clamp((since - 4f) / 36f, 0f, 1f);
		return new Anim(wrap, melt, skull, 0f, mask, since, true, false);
	}

	private static boolean[] halfMasks;

	/**
	 * v0.18.7: the Half Spirit's texels -- the head (the skull) and both hands (the lowest 4 rows of each arm and the arm's bottom
	 * face). Overlay texels map to the base texel under them, as in {@link #order}.
	 */
	public static boolean halfMask(int u, int v) {
		if (halfMasks == null) {
			boolean[] m = new boolean[64 * 64];
			for (int y = 0; y < 64; y++) {
				for (int x = 0; x < 64; x++) {
					m[y * 64 + x] = computeHalf(x, y);
				}
			}
			halfMasks = m;
		}
		return u >= 0 && v >= 0 && u < 64 && v < 64 && halfMasks[v * 64 + u];
	}

	/** Hands: right arm (40, 16) and left arm (32, 48), 4 wide and deep, 12 tall. */
	private static final int[][] ARMS = { { 40, 16 }, { 32, 48 } };
	private static final int HAND_ROWS = 4;

	private static boolean computeHalf(int u, int v) {
		int[] b = toBase(u, v);
		u = b[0];
		v = b[1];
		if (v < 16 && u < 32) {
			return true; // the head
		}
		for (int[] a : ARMS) {
			int u0 = a[0], v0 = a[1];
			if (u < u0 || u >= u0 + 16 || v < v0 || v >= v0 + 16) {
				continue;
			}
			if (v < v0 + 4) {
				return u >= u0 + 8 && u < u0 + 12; // the bottom face (the palm's end); the top face is the shoulder
			}
			return v >= v0 + 16 - HAND_ROWS;
		}
		return false;
	}

	/** Overlay regions -> the base texel under them. */
	private static int[] toBase(int u, int v) {
		if (v < 16 && u >= 32) {
			u -= 32; // hat -> head
		} else if (v >= 32 && v < 48) {
			v -= 16; // jacket / right sleeve / right trousers -> body / right arm / right leg
		} else if (v >= 48 && u < 16) {
			u += 16; // left trousers -> left leg
		} else if (v >= 48 && u >= 48) {
			u -= 16; // left sleeve -> left arm
		}
		return new int[] { u, v };
	}

	public static boolean hidesSkinOverlay(Player player) {
		return anim(player, 0f).anything();
	}

	/** While the face burns off (or grows back) the wearer's own head is drawn by {@link GhostRiderChange#melt}, not by vanilla. */
	public static boolean hidesHead(Player player) {
		if (player.isInvisible()) {
			return false;
		}
		Anim a = anim(player, net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
		return a.ownHead() || a.blaze() > 0.05f; // (inside the blaze the skull is drawn small, or not at all: nothing else covers his own head)
	}

	/** When a texel of a hand chars over, 0..1: from the fingertips up, ragged. */
	private static float handOrder(int u, int v) {
		int[] b = toBase(u, v);
		int row = (b[1] % 16) < 4 ? 16 : b[1] % 16; // (both arms start on a multiple of 16)
		return Mth.clamp(0.1f + 0.2f * (15 - row) + 0.18f * hash(b[0], b[1]), 0.05f, 0.98f);
	}

	private static float hash(int x, int y) {
		int h = x * 374761393 + y * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFF) / 65535f;
	}

	// ---------------------------------------------------------------- the body

	@SuppressWarnings({ "unchecked", "rawtypes" })
	public static PlayerModel<LivingEntity> posed(HumanoidModel<?> parent) {
		PlayerModel<LivingEntity> m = model();
		((HumanoidModel) parent).copyPropertiesTo(m);
		m.jacket.copyFrom(m.body);
		m.leftSleeve.copyFrom(m.leftArm);
		m.rightSleeve.copyFrom(m.rightArm);
		m.leftPants.copyFrom(m.leftLeg);
		m.rightPants.copyFrom(m.rightLeg);
		m.hat.copyFrom(m.head);
		m.setAllVisible(true);
		return m;
	}

	private static ResourceLocation skin(Anim a) {
		return a.skull() <= 0f ? BONE : a.blue() ? SKIN_BLUE : SKIN;
	}

	private static int lit(int light, float block) {
		return LightTexture.pack(Math.max(LightTexture.block(light), Math.min(15, Math.round(block))), LightTexture.sky(light));
	}

	public static void render(PoseStack pose, MultiBufferSource buffers, int light, net.minecraft.client.player.AbstractClientPlayer player, HumanoidModel<?> parent,
			Anim a, float ageInTicks, float partial) {
		PlayerModel<LivingEntity> m = posed(parent);
		ResourceLocation tex = skin(a);
		// his own fire lights him: the head most, the rest a little; the heat of the change too
		float fire = Math.max(Math.min(1f, a.skull()), a.back() ? 0f : 0.6f * Mth.clamp(a.melt(), 0f, 1f));
		int bodyLight = lit(light, fire * (6f + 5f * a.blaze()));
		light = lit(light, fire * 13f);
		Vector3f up = GhostRiderFlames.lean(player, partial);
		boolean own = a.ownHead(), whole = a.mask() != HALF_ONLY && a.wrap() >= 1f;
		// the body: his leather, on or on its way
		m.setAllVisible(whole);
		m.head.visible = m.hat.visible = a.melt() >= 1f && !own && a.blaze() < 0.5f;
		boolean headShows = m.head.visible;
		// thrown back, the skull would stick out of the far side of the blaze: at its height there is only fire, and the skull grows back in the heart of it
		float lost = 1f - 0.5f * GhostRiderFlames.smooth((a.blaze() - 0.12f) / 0.38f);
		for (ModelPart part : new ModelPart[] { m.head, m.hat }) {
			part.xScale = part.yScale = part.zScale = lost;
		}
		if (whole) {
			m.head.visible = m.hat.visible = false;
			m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), bodyLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		}
		if (headShows) {
			m.setAllVisible(false);
			m.head.visible = m.hat.visible = true;
			m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		}
		if (a.mask() != WHOLE && a.handCover() > 0f) {
			m.setAllVisible(false);
			m.rightArm.visible = m.leftArm.visible = m.rightSleeve.visible = m.leftSleeve.visible = true;
			m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(hands(a.blue() ? SKIN_BLUE : SKIN, a.handCover()))), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		}
		if (a.mask() != HALF_ONLY && a.wrap() > 0f && a.wrap() < 1f) {
			for (GhostRiderChange.Limb l : GhostRiderChange.limbs(m)) {
				boolean arm = l.part() == m.rightArm || l.part() == m.leftArm;
				GhostRiderChange.cloth(pose, buffers, bodyLight, l, tex, a.wrap(), ageInTicks, a.mask() == UNION && arm ? 12 - HAND_ROWS : 12, up, a.blue());
			}
		}
		// the head
		float grow = 0.04f - 0.64f * a.inset();
		float eyes = a.skull() > 0f ? Math.min(1f, a.skull()) : a.back() || a.settled() ? 0f : GhostRiderFlames.smooth((a.age() - GhostRiderConfig.MELT_END + 8f) / 10f)
				* (0.75f + 0.25f * Mth.sin(a.age() * 2.1f));
		if (own) {
			GhostRiderChange.skullBox(pose, buffers, light, m.head, a.sinceBurst() > 4f ? tex : BONE, grow, Mth.lerp(Mth.clamp(a.melt(), 0f, 1f), 0.6f, 1f));
			if (a.melt() < 1f || !a.back() && a.melt() < 1.5f) {
				GhostRiderChange.melt(pose, buffers, light, parent.head, player.getSkin().texture(), a.melt(), ageInTicks, a.back(), a.blue());
			}
			if (!a.back()) {
				GhostRiderChange.drips(pose, buffers, light, parent.head, player.getSkin().texture(), a.age() - GhostRiderConfig.MELT_START,
						GhostRiderConfig.MELT_END - GhostRiderConfig.MELT_START, a.blue());
				GhostRiderChange.smoulder(pose, buffers, parent.head, a.melt(), 1f - GhostRiderFlames.smooth((a.age() - GhostRiderConfig.MELT_END + 4f) / 6f), up, ageInTicks, a.blue());
			}
		}
		if (own || headShows) {
			GhostRiderChange.eyes(pose, buffers, m.head, a.blue() ? GLOW_BLUE : GLOW, headShows ? 0.04f : grow, eyes, a.blue());
		}
		if (a.skull() > 0f && !own) {
			// the skin's own painted fire (collar, eyes, the back of the skull) at full brightness
			int k = Math.round(255 * Mth.clamp(a.skull(), 0f, 1f));
			m.setAllVisible(false);
			m.head.visible = headShows;
			m.body.visible = m.jacket.visible = whole;
			m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(a.blue() ? GLOW_BLUE : GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
					FastColor.ARGB32.color(k, 255, 255, 255));
		}
		GhostRiderFlames.skull(pose, buffers, parent.head, a.skull(), a.blaze(), up, ageInTicks, a.blue());
		if (a.mask() != WHOLE) {
			// v0.18.7 the Half Spirit's burning hands
			float hands = Mth.clamp(a.skull(), 0f, 1f) * (1f + 0.8f * a.blaze()) * a.handFire();
			GhostRiderFlames.hand(pose, buffers, parent.rightArm, true, hands, up, ageInTicks, 5, a.blue());
			GhostRiderFlames.hand(pose, buffers, parent.leftArm, false, hands, up, ageInTicks, 8, a.blue());
		}
		if (!a.settled() && !a.back() && a.mask() != UNION) {
			PoseStack hs = new PoseStack();
			parent.head.translateAndRotate(hs);
			Vector3f centre = hs.last().pose().transformPosition(new Vector3f(0f, -0.26f, 0f));
			float beat = (a.age() - GhostRiderConfig.MELT_END) / (GhostRiderConfig.BURST_TICK - GhostRiderConfig.MELT_END);
			if (beat > 0f && beat < 1f) {
				GhostRiderChange.gather(pose, buffers, centre, beat, a.blue());
			} else if (a.sinceBurst() >= 0f && a.sinceBurst() < 34f) {
				GhostRiderChange.burst(pose, buffers, centre, a.sinceBurst(), ageInTicks, a.blue());
			}
		}
		for (ModelPart part : new ModelPart[] { m.head, m.hat }) {
			part.xScale = part.yScale = part.zScale = 1f;
		}
		m.setAllVisible(true);
	}

	/** First person: the Ghost Rider arm over the arm vanilla just drew (the Half Spirit's burning hand only; the leather mid-wrap). */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, ModelPart arm, boolean right, Anim a, float ageInTicks) {
		PlayerModel<LivingEntity> m = model();
		ModelPart limb = right ? m.rightArm : m.leftArm;
		ModelPart sleeve = right ? m.rightSleeve : m.leftSleeve;
		limb.copyFrom(arm);
		sleeve.copyFrom(arm);
		limb.visible = true;
		sleeve.visible = true;
		boolean whole = a.mask() != HALF_ONLY && a.wrap() >= 1f;
		if (whole || a.mask() != WHOLE && a.handCover() > 0f) {
			ResourceLocation tex = whole ? skin(a) : hands(a.blue() ? SKIN_BLUE : SKIN, a.handCover());
			limb.render(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY);
			sleeve.render(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY);
		}
		if (a.mask() != HALF_ONLY && a.wrap() > 0f && a.wrap() < 1f) {
			GhostRiderChange.Limb l = GhostRiderChange.limbs(m).get(right ? 3 : 4);
			GhostRiderChange.cloth(pose, buffers, light, l, skin(a), a.wrap(), ageInTicks, a.mask() == UNION ? 12 - HAND_ROWS : 12, new Vector3f(0f, -1f, 0f), a.blue());
		}
		if (a.mask() != WHOLE) {
			GhostRiderFlames.hand(pose, buffers, arm, right, Mth.clamp(a.skull(), 0f, 1f) * 0.8f * a.handFire(), new Vector3f(0f, -1f, 0f), ageInTicks, right ? 5 : 8, a.blue());
		}
	}

	// ---------------------------------------------------------------- the Half Spirit's hands

	/** The Half Spirit's hands out of {@code skin}, {@code cover} of the way burnt on (8 steps; the newest texels charred). */
	private static ResourceLocation hands(ResourceLocation skin, float cover) {
		int step = Mth.clamp(Math.round(cover * 8f), 0, 8);
		return HANDS.computeIfAbsent(skin.withSuffix("." + step), key -> {
			Minecraft mc = Minecraft.getInstance();
			Optional<Resource> res = mc.getResourceManager().getResource(skin);
			if (res.isEmpty()) {
				return skin;
			}
			try (InputStream in = res.get().open(); NativeImage src = NativeImage.read(in)) {
				NativeImage img = new NativeImage(64, 64, true);
				float line = step / 8f;
				for (int y = 0; y < 64; y++) {
					for (int x = 0; x < 64; x++) {
						int px = src.getPixelRGBA(x, y);
						int[] b = toBase(x, y);
						boolean hand = b[1] >= 16 && halfMask(x, y);
						float o = hand ? handOrder(x, y) : 2f;
						img.setPixelRGBA(x, y, o > line ? 0 : step < 8 && line - o < 0.13f && ((px >>> 24) & 0xFF) > 0 ? charred(px, x, y) : px);
					}
				}
				return mc.getTextureManager().register("projecthero_ghost_rider_hands_" + (skin == SKIN_BLUE ? "blue_" : "") + step, new DynamicTexture(img));
			} catch (Exception e) {
				ProjectHeroMod.LOGGER.warn("[ghost_rider] could not read the skin for the hands", e);
				return skin;
			}
		});
	}

	/** A charred rim: soot black with the odd dull ember-red texel (not emissive). */
	private static int charred(int abgr, int x, int y) {
		boolean ember = ((x * 7 + y * 13) % 5) == 0;
		int r = ember ? 120 : 28, g = ember ? 22 : 18, b = ember ? 10 : 16;
		return (0xFF << 24) | (b << 16) | (g << 8) | r;
	}
}
