package com.projecthero.mod.client.antman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.antman.AntMan;
import com.projecthero.mod.antman.AntManItems;
import com.projecthero.mod.antman.AntManConfig;
import com.projecthero.mod.antman.AntManSuitUp;
import com.projecthero.mod.antman.data.AntManState;
import com.projecthero.mod.antman.item.AntManSuitItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: the Ant-Man suits, drawn over the wearer the Falcon's way (a second skin a hair over his own, a wide-arm and a slim-arm
 * cut, his jacket / sleeve / trouser layers and the worn armour hidden while it shows). Two suits, painted by
 * {@code scratchpad/antman_assets_v01811.js}: Hank Pym's 1960s-80s suit (silver helmet with big red lenses and antennae, red tunic,
 * black straps, gloves and boots) and Scott Lang's 2015 suit (chrome helmet with red eyes and a mouth grille, dark red and black
 * armoured panels, silver piping, the belt regulator).
 *
 * <p>The helmet is the suit's head and hat layer. N folds it away: cut into slices ({@link AntManHelmet}), it splits just above the
 * mouth, the jaw slides round the sides to the back, then the top rolls over the crown and the slices shrink into the neck (helmet v2).
 */
public final class AntManRender {
	/**
	 * The user's PlanetMinecraft skins (user: "Use this skins for the suits please"), each in a wide and a slim cut by
	 * {@code scratchpad/antman_pmc_skins_v01811.js}:
	 * Hank Pym "Ant-Man | Avengers" by outofspace2, https://www.planetminecraft.com/skin/ant-man-avengers/ ;
	 * Hank as Giant-Man "Giant-Man | Avengers" by outofspace2, https://www.planetminecraft.com/skin/giant-man-avengers/ ;
	 * Scott Lang "Ant-Man" by DoctorBuster, https://www.planetminecraft.com/skin/ant-man-3394674/ (every size: no giant skin given).
	 */
	private static final ResourceLocation[] SKINS = {
			ProjectHeroMod.id("textures/entity/antman/hank_wide.png"), ProjectHeroMod.id("textures/entity/antman/hank_slim.png"),
			ProjectHeroMod.id("textures/entity/antman/scott_wide.png"), ProjectHeroMod.id("textures/entity/antman/scott_slim.png"),
			ProjectHeroMod.id("textures/entity/antman/hank_giant_wide.png"), ProjectHeroMod.id("textures/entity/antman/hank_giant_slim.png") };
	/** Hank's Giant-Man skin takes over once he is this big, part-way through the grow (and gives way part-way back down). */
	private static final float GIANT_SKIN_AT = 1.7f;

	private static PlayerModel<LivingEntity> wide;
	private static PlayerModel<LivingEntity> slim;
	private static PlayerModel<LivingEntity> bareWide;
	private static PlayerModel<LivingEntity> bareSlim;

	private AntManRender() {
	}

	/** Any piece of an Ant-Man suit is worn (each piece draws its part of the suit; v0.18.11 round 10). Client-safe. */
	public static boolean suited(Player player) {
		if (AntManItems.HANK_SUIT == null) {
			return false;
		}
		for (EquipmentSlot slot : AntManItems.ARMOUR_SLOTS) {
			if (AntManItems.pieceIn(player, slot) != null) {
				return true;
			}
		}
		return false;
	}

	/** The whole suit covers him (a full set, not part-way through the suit-up or the pack-away): his own outer layer is hidden. */
	public static boolean hidesSkinOverlay(Player player) {
		if (AntManItems.HANK_SUIT == null || AntManItems.suitWorn(player) == AntManState.SUIT_NONE) {
			return false;
		}
		AntManState s = AntMan.peek(player);
		double time = player.level() == null ? 0 : player.level().getGameTime() + partial();
		return !AntManSuitUp.running(s, AntManState.ANIM_SUIT_ON, time) && !AntManSuitUp.running(s, AntManState.ANIM_SUIT_OFF, time)
				&& (s == null || s.hasPower || s.anim != AntManState.ANIM_SUIT_ON);
	}

	/** The helmet is folded right away: his own hat layer (hair, hats) shows. */
	public static boolean showsWearerHat(Player player) {
		// while it moves, AntManHelmet draws his hat layer slice by slice as each part is uncovered
		return hidesSkinOverlay(player) && headFold(player, partial()) >= 0.999f;
	}

	/** The helmet over the wearer's head right now: 0 on .. 1 folded away (the power's N, folded through the suit-up and pack-away). */
	public static float headFold(Player player, float partial) {
		if (AntManItems.pieceIn(player, EquipmentSlot.HEAD) == null) {
			return 1f;
		}
		AntManState s = AntMan.peek(player);
		if (AntManItems.suitWorn(player) == AntManState.SUIT_NONE || s == null) {
			return 0f; // a helmet on its own is just a helmet
		}
		double time = player.level().getGameTime() + partial;
		if (s.anim == AntManState.ANIM_SUIT_OFF) {
			float t = (float) Math.min(1.0, Math.max(0.0, (time - s.animStart) / 4.0));
			return Math.max(AntMan.helmetFold(s, time), t);
		}
		if (!s.hasPower) {
			return 1f; // the suit-up ends with the helmet folded
		}
		return AntMan.helmetFold(s, time);
	}

	static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	/** 0 helmet on .. 1 folded into the collar. */
	public static float fold(Player player, float partial) {
		AntManState s = AntMan.peek(player);
		if (s == null || player.level() == null) {
			return 0f;
		}
		return AntMan.helmetFold(s, player.level().getGameTime() + partial);
	}

	static boolean slim(Player p) {
		return p instanceof net.minecraft.client.player.AbstractClientPlayer cp && cp.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
	}

	static ResourceLocation skin(Player p) {
		AntManSuitItem chest = AntManItems.pieceIn(p, EquipmentSlot.CHEST);
		return skinFor(p, AntManItems.suitWorn(p) != AntManState.SUIT_NONE ? AntManItems.suitWorn(p)
				: chest != null ? chest.suit() : AntManState.SUIT_HANK);
	}

	static ResourceLocation skinFor(Player p, int suit) {
		int base = suit == AntManState.SUIT_SCOTT ? 2 : giantNow(p) ? 4 : 0;
		return SKINS[base + (slim(p) ? 1 : 0)];
	}

	/** Hank's or Scott's skin, wide or slim arms, at full size (the miniature item). */
	public static ResourceLocation skinOf(int suit, boolean slimArms) {
		return SKINS[(suit == AntManState.SUIT_SCOTT ? 2 : 0) + (slimArms ? 1 : 0)];
	}

	// ---------------------------------------------------------------- v0.18.11 round 10: the suit-up

	/** How far one segment has grown at {@code time}: 0 none .. 1 (overshooting a touch on the way). */
	static float grown(AntManState s, AntManSuitModel.Seg seg, double time) {
		if (s == null) {
			return 1f;
		}
		double tick = time - s.animStart;
		double gt;
		if (s.anim == AntManState.ANIM_SUIT_ON) {
			if (tick >= AntManConfig.SUIT_ON_TICKS) {
				return 1f;
			}
			gt = (tick - 4.0) * 10.0 / (AntManConfig.SUIT_ON_TICKS - 5);
		} else if (s.anim == AntManState.ANIM_SUIT_OFF) {
			if (tick >= AntManConfig.SUIT_OFF_TICKS) {
				return 0f;
			}
			gt = 10.0 * (AntManConfig.SUIT_OFF_TICKS - tick) / (AntManConfig.SUIT_OFF_TICKS - 4);
		} else {
			return 1f;
		}
		double k = (gt - seg.start()) / 3.0;
		if (k <= 0) {
			return 0f;
		}
		if (k >= 1) {
			return 1f;
		}
		// ease out with a small overshoot: the parts snap into place
		double c1 = 1.4, c3 = c1 + 1, q = k - 1;
		return (float) (1 + c3 * q * q * q + c1 * q * q);
	}

	/** The Giant Fist's arm, times its normal size. */
	static float fistScale(AntManState s, double time) {
		if (s == null || s.anim != AntManState.ANIM_FIST) {
			return 1f;
		}
		double t = time - s.animStart;
		if (t < 0 || t >= AntManConfig.FIST_TICKS) {
			return 1f;
		}
		double up = Math.min(1.0, t / 4.0), down = t < 9 ? 1.0 : Math.max(0.0, 1.0 - (t - 9) / 4.0);
		double e = Math.min(up, down);
		e = e * e * (3 - 2 * e);
		return (float) (1.0 + 2.6 * e);
	}

	private static float smooth(double x) {
		x = Math.max(0.0, Math.min(1.0, x));
		return (float) (x * x * (3 - 2 * x));
	}

	/**
	 * The arms for the suit-up / pack-away (the film: a hand taps the chest and swings away, arms out a little while the suit grows)
	 * and the Giant Fist (the arm straight down his look). From {@code PlayerModelMixin}, after vanilla posed him.
	 */
	public static void pose(Player player, PlayerModel<?> model) {
		AntManState s = AntMan.peek(player);
		if (s == null || s.anim == AntManState.ANIM_NONE || player.level() == null) {
			return;
		}
		double tick = player.level().getGameTime() + partial() - s.animStart;
		if (s.anim == AntManState.ANIM_FIST) {
			if (tick < 0 || tick >= AntManConfig.FIST_TICKS) {
				return;
			}
			float w = smooth(Math.min(tick / 2.0, (AntManConfig.FIST_TICKS - tick) / 3.0));
			model.rightArm.xRot = lerp(w, model.rightArm.xRot, -(float) Math.PI / 2f + model.head.xRot);
			model.rightArm.yRot = lerp(w, model.rightArm.yRot, model.head.yRot - 0.08f);
			model.rightArm.zRot = lerp(w, model.rightArm.zRot, 0f);
			model.rightSleeve.copyFrom(model.rightArm);
			return;
		}
		int len = s.anim == AntManState.ANIM_SUIT_ON ? AntManConfig.SUIT_ON_TICKS : s.anim == AntManState.ANIM_SUIT_OFF ? AntManConfig.SUIT_OFF_TICKS : 0;
		if (tick < 0 || tick >= len) {
			return;
		}
		float chest, away;
		if (tick < 3) {
			chest = smooth(tick / 3.0);
			away = 0f;
		} else if (tick < 5) {
			chest = 1f;
			away = 0f;
		} else if (tick < 8) {
			away = smooth((tick - 5) / 3.0);
			chest = 1f - away;
		} else {
			chest = 0f;
			away = 1f - smooth((tick - 8) / Math.max(1.0, len - 9.0));
		}
		float base = 1f - chest - away;
		model.rightArm.xRot = model.rightArm.xRot * base + -1.3f * chest + -0.25f * away;
		model.rightArm.yRot = model.rightArm.yRot * base + -0.75f * chest + 0.1f * away;
		model.rightArm.zRot = model.rightArm.zRot * base + 0.15f * chest + 0.85f * away;
		// both arms held a little out while the suit grows over them
		float out = smooth(Math.min((tick - 4) / 2.0, (len - tick) / 3.0)) * 0.3f;
		if (out > 0) {
			model.leftArm.zRot -= out;
			model.rightArm.zRot += out * base;
		}
		model.rightSleeve.copyFrom(model.rightArm);
		model.leftSleeve.copyFrom(model.leftArm);
	}

	/**
	 * Round 10: the wearer's own outer layer goes as soon as the suit has grown over it (his jacket under the grown chest plate, his
	 * sleeves under the grown upper arms, his trousers under the grown thighs), so it never pokes through the finished parts while the
	 * rest is still growing. Also for a single piece worn on its own.
	 */
	public static void hideCovered(Player player, PlayerModel<?> model) {
		if (AntManItems.HANK_SUIT == null || player.level() == null) {
			return;
		}
		AntManState s = AntMan.peek(player);
		double time = player.level().getGameTime() + partial();
		for (AntManSuitModel.Seg seg : AntManSuitModel.segs(slim(player))) {
			if (AntManItems.pieceIn(player, seg.piece()) == null || grown(s, seg, time) < 0.98f) {
				continue;
			}
			switch (seg.name()) {
				case "chest" -> model.jacket.visible = false;
				case "r_upper" -> model.rightSleeve.visible = false;
				case "l_upper" -> model.leftSleeve.visible = false;
				case "rl_thigh" -> model.rightPants.visible = false;
				case "ll_thigh" -> model.leftPants.visible = false;
				default -> {
				}
			}
		}
	}

	private static float lerp(float t, float a, float b) {
		return a + (b - a) * t;
	}

	/** Hank is big enough for the Giant-Man skin right now (the eased scale, not the size he is heading to). */
	static boolean giantNow(Player p) {
		AntManState s = AntMan.peek(p);
		return s != null && s.hasPower && p.level() != null && AntMan.scaleAt(s, p.level().getGameTime() + partial()) >= GIANT_SKIN_AT;
	}

	static PlayerModel<LivingEntity> model(boolean slimArms) {
		if (slimArms) {
			if (slim == null) {
				slim = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.05f), true), 64, 64).bakeRoot(), true);
			}
			return slim;
		}
		if (wide == null) {
			wide = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.05f), false), 64, 64).bakeRoot(), false);
		}
		return wide;
	}

	/** The wearer's own model shape (no inflation), for the afterimages' head: the suit's face window shows the wearer's own face. */
	static PlayerModel<LivingEntity> bare(boolean slimArms) {
		if (slimArms) {
			if (bareSlim == null) {
				bareSlim = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64).bakeRoot(), true);
			}
			return bareSlim;
		}
		if (bareWide == null) {
			bareWide = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), false);
		}
		return bareWide;
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	static PlayerModel<LivingEntity> posed(HumanoidModel<?> parent, boolean slimArms) {
		PlayerModel<LivingEntity> m = model(slimArms);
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

	/** The suit and (unless folded away) the helmet on {@code m}, tinted {@code color} (ARGB). */
	static void draw(PoseStack pose, MultiBufferSource buffers, RenderType type, int light, int overlay, int color, PlayerModel<LivingEntity> m, float fold) {
		var vc = buffers.getBuffer(type);
		for (ModelPart part : new ModelPart[] { m.body, m.jacket, m.rightArm, m.rightSleeve, m.leftArm, m.leftSleeve, m.rightLeg, m.rightPants, m.leftLeg,
				m.leftPants }) {
			part.render(pose, vc, light, overlay, color);
		}
		drawHead(pose, vc, light, overlay, color, m, fold);
	}

	static void drawHead(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer vc, int light, int overlay, int color, PlayerModel<LivingEntity> m, float fold) {
		drawHead(pose, vc, null, light, overlay, color, m, fold);
	}

	/**
	 * The helmet on {@code m}'s head at {@code fold}: shut, the suit skin's head and hat boxes exactly as always; moving, those cut
	 * into slices that fold away ({@link AntManHelmet}), with the wearer's own hat layer ({@code wearer}, their skin) under each slice
	 * that has left its place; folded away, nothing (vanilla draws their hat layer then).
	 */
	static void drawHead(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer vc, java.util.function.Supplier<com.mojang.blaze3d.vertex.VertexConsumer> wearer, int light, int overlay,
			int color, PlayerModel<LivingEntity> m, float fold) {
		if (fold >= 0.999f) {
			return;
		}
		pose.pushPose();
		m.head.translateAndRotate(pose);
		if (fold > 0.001f) {
			AntManHelmet.draw(pose, vc, wearer, light, overlay, color, fold);
			pose.popPose();
			return;
		}
		// the head parts are drawn here in their own frame (their pose is already applied above)
		ModelPart head = m.head, hat = m.hat;
		float hx = head.xRot, hy = head.yRot, hz = head.zRot, px = head.x, py = head.y, pz = head.z;
		head.setPos(0, 0, 0);
		head.setRotation(0, 0, 0);
		hat.setPos(0, 0, 0);
		hat.setRotation(0, 0, 0);
		head.render(pose, vc, light, overlay, color);
		hat.render(pose, vc, light, overlay, color);
		head.setPos(px, py, pz);
		head.setRotation(hx, hy, hz);
		hat.copyFrom(head);
		pose.popPose();
	}

	/**
	 * v0.18.11 round 10: each worn piece draws its part of the suit (helmet the head, chestplate the chest and arms, leggings the waist
	 * and thighs, boots the shins), segment by segment, grown as far as the suit-up / pack-away has got ({@link #grown}).
	 */
	public static void render(PoseStack pose, MultiBufferSource buffers, int light, int overlay, Player player, HumanoidModel<?> parent, float partial) {
		boolean slimArms = slim(player);
		PlayerModel<LivingEntity> m = posed(parent, slimArms);
		AntManState s = AntMan.peek(player);
		double time = player.level().getGameTime() + partial;
		float fist = fistScale(s, time);
		for (AntManSuitModel.Seg seg : AntManSuitModel.segs(slimArms)) {
			AntManSuitItem piece = AntManItems.pieceIn(player, seg.piece());
			if (piece == null) {
				continue;
			}
			float e = grown(s, seg, time);
			var vc = buffers.getBuffer(RenderType.entityTranslucent(skinFor(player, piece.suit())));
			AntManSuitModel.draw(pose, vc, light, overlay, 0xFFFFFFFF, m, seg, e, seg.follows() == AntManSuitModel.RIGHT_ARM ? fist : 1f);
		}
		AntManSuitItem helmet = AntManItems.pieceIn(player, EquipmentSlot.HEAD);
		if (helmet != null) {
			float fold = headFold(player, partial);
			java.util.function.Supplier<com.mojang.blaze3d.vertex.VertexConsumer> wearer = null;
			if (fold > 0.001f && fold < 0.999f && player instanceof net.minecraft.client.player.AbstractClientPlayer cp
					&& cp.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.HAT)) {
				wearer = () -> buffers.getBuffer(RenderType.entityTranslucent(cp.getSkin().texture()));
			}
			drawHead(pose, buffers.getBuffer(RenderType.entityTranslucent(skinFor(player, helmet.suit()))), wearer, light, overlay, 0xFFFFFFFF, m, fold);
		}
	}

	/** First person: the suit's sleeve and glove over the arm vanilla just drew. */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, Player player, ModelPart arm, boolean right) {
		AntManSuitItem chest = AntManItems.pieceIn(player, EquipmentSlot.CHEST);
		if (chest == null) {
			return;
		}
		boolean slimArms = slim(player);
		PlayerModel<LivingEntity> m = model(slimArms);
		(right ? m.rightArm : m.leftArm).copyFrom(arm);
		AntManState s = AntMan.peek(player);
		double time = player.level().getGameTime() + partial();
		var vc = buffers.getBuffer(RenderType.entityTranslucent(skinFor(player, chest.suit())));
		int follows = right ? AntManSuitModel.RIGHT_ARM : AntManSuitModel.LEFT_ARM;
		for (AntManSuitModel.Seg seg : AntManSuitModel.segs(slimArms)) {
			if (seg.follows() == follows) {
				AntManSuitModel.draw(pose, vc, light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, m, seg, grown(s, seg, time), right ? fistScale(s, time) : 1f);
			}
		}
	}
}
