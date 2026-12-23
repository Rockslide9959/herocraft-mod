package com.projecthero.mod.client.antman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.antman.AntMan;
import com.projecthero.mod.antman.AntManItems;
import com.projecthero.mod.antman.data.AntManState;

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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: the Ant-Man suits, drawn over the wearer the Falcon's way (a second skin a hair over his own, a wide-arm and a slim-arm
 * cut, his jacket / sleeve / trouser layers and the worn armour hidden while it shows). Two suits, painted by
 * {@code scratchpad/antman_assets_v01811.js}: Hank Pym's 1960s-80s suit (silver helmet with big red lenses and antennae, red tunic,
 * black straps, gloves and boots) and Scott Lang's 2015 suit (chrome helmet with red eyes and a mouth grille, dark red and black
 * armoured panels, silver piping, the belt regulator).
 *
 * <p>The helmet is the suit's head and hat layer. N folds it away (10 ticks): it tips back and shrinks down into the collar about
 * the neck, the way the film's helmet retracts; with it away his own face and hair show.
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

	/** The suit is worn (shown whenever it is on: the gear is the power; held back, it still shows as the suit). Client-safe. */
	public static boolean suited(Player player) {
		return AntManItems.HANK_SUIT != null && AntManItems.suitWorn(player) != AntManState.SUIT_NONE;
	}

	public static boolean hidesSkinOverlay(Player player) {
		return suited(player);
	}

	/** The helmet is folded right away: his own hat layer (hair, hats) shows. */
	public static boolean showsWearerHat(Player player) {
		return suited(player) && fold(player, partial()) >= 0.999f;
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
		boolean scott = AntManItems.suitWorn(p) == AntManState.SUIT_SCOTT;
		int base = scott ? 2 : giantNow(p) ? 4 : 0;
		return SKINS[base + (slim(p) ? 1 : 0)];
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
		if (fold >= 0.999f) {
			return;
		}
		pose.pushPose();
		m.head.translateAndRotate(pose);
		if (fold > 0.001f) {
			// it tips back as it folds, and shrinks down into the collar about the neck
			float e = fold * fold * (3f - 2f * fold);
			pose.mulPose(Axis.XP.rotationDegrees(-35f * (float) Math.sin(Math.PI * Math.min(1f, e * 1.4f))));
			float k = 1f - e * 0.92f;
			pose.translate(0f, 0.02f * e, 0.04f * e);
			pose.scale(k, k, k);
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

	public static void render(PoseStack pose, MultiBufferSource buffers, int light, int overlay, Player player, HumanoidModel<?> parent, float partial) {
		PlayerModel<LivingEntity> m = posed(parent, slim(player));
		draw(pose, buffers, RenderType.entityTranslucent(skin(player)), light, overlay, 0xFFFFFFFF, m, fold(player, partial));
	}

	/** First person: the suit's sleeve and glove over the arm vanilla just drew. */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, Player player, ModelPart arm, boolean right) {
		PlayerModel<LivingEntity> m = model(slim(player));
		ModelPart a = right ? m.rightArm : m.leftArm;
		ModelPart sleeve = right ? m.rightSleeve : m.leftSleeve;
		a.copyFrom(arm);
		sleeve.copyFrom(arm);
		a.visible = true;
		sleeve.visible = true;
		var vc = buffers.getBuffer(RenderType.entityTranslucent(skin(player)));
		a.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
		sleeve.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
	}
}
