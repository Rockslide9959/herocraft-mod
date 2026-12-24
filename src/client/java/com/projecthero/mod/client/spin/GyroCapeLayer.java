package com.projecthero.mod.client.spin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.render.CapeCloth;
import com.projecthero.mod.client.render.CapeFabrics;
import com.projecthero.mod.spin.GyroSuitItem;

import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * v0.17.4 (user: "make a cape model and remove the cape from the back of the skin"): Gyro's green cape as real cloth instead of paint
 * on the suit's back. Drawn while his coat is worn, hung where vanilla hangs a cape (the cloak's spot over a chestplate) with exactly
 * vanilla's cape swing ({@link MoonKnightCapeLayer#cloakSwing}: lags behind when he moves, bobs with his walk, lifts when he crouches);
 * the wearer's own Minecraft cape is hidden meanwhile ({@code GyroCoatCapeMixin}).
 *
 * <p>v0.17.5 (user: "his cape almost splits off into 2 capes ... make it look like that"): one 10 x 9 panel across the shoulders that
 * splits below the waist into two tails, a 2 px gap between them. Each tail is a chain of three boxes (4 x 4, 3 x 3, 2 x 2: it narrows
 * from the gap side, so the split opens up like an inverted V) hinged at the top of each box, flaring out to its side and trailing back
 * a little more, the further down and the faster he moves; the tips sway gently. 18 px long in all (mid-calf), like the old 16 px panel
 * plus a little.
 *
 * <p>Also v0.17.5 (user: "make the rim of gyros hat come out slightly further"): while his hat is worn, a flat 11 x 1 x 11 brim on the
 * head at the hat's painted brim line (tipped up 5 degrees at the front like the paint), 1 px further out on every side than the hat
 * layer's painted brim.
 *
 * <p>Texture {@code textures/entity/spin/gyro_cape.png} is an atlas for both (cape boxes in the top 20 rows, the brim below; layout in
 * {@code scratchpad/spin/fix_gyro_suit_skin.js}, which makes it, like the suit skins); without it nothing is drawn.
 */
public class GyroCapeLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/spin/gyro_cape.png");
	/** The texture is there (null: not looked up since the last resource reload). */
	private static Boolean present;
	/** The same art laid out for cloth: outside left, lining right, the gap between the tails see-through ({@code scratchpad/capes/gyro_cloth.js}). */
	private static final ResourceLocation CLOTH_TEXTURE = ProjectHeroMod.id("textures/entity/spin/gyro_cape_cloth.png");
	private static final CapeCloth CLOTH = new CapeCloth();
	/** The hat brim, baked once. */
	private static ModelPart brim;

	public GyroCapeLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	static void initialize() {
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return ProjectHeroMod.id("gyro_cape");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				present = null;
			}
		});
	}

	/** The brim box (depth 1 px; uv layout matches the atlas the skin script writes). */
	private static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// the hat brim, in head space: centred on the brim line (y -4), front tipped up
		root.addOrReplaceChild("brim", CubeListBuilder.create().texOffs(0, 20).addBox(-5.5F, -0.5F, -5.5F, 11, 1, 11),
				PartPose.offsetAndRotation(0.0F, -4.0F, 0.0F, -5.0F * Mth.DEG_TO_RAD, 0.0F, 0.0F));
		return LayerDefinition.create(mesh, 64, 32);
	}

	private static void bake() {
		if (brim != null) {
			return;
		}
		ModelPart root = createLayer().bakeRoot();
		brim = root.getChild("brim");
	}

	private static boolean present() {
		if (present == null) {
			present = Minecraft.getInstance().getResourceManager().getResource(TEXTURE).isPresent();
		}
		return present;
	}

	/** Gyro's cape is drawn on this player (the coat is on and the cape texture exists). */
	public static boolean shown(AbstractClientPlayer player) {
		return GyroSuitItem.wornIn(player, EquipmentSlot.CHEST) && present();
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (player.isInvisible() || !present()) {
			return;
		}
		bake();
		VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		if (GyroSuitItem.wornIn(player, EquipmentSlot.HEAD) && model.head.visible) {
			pose.pushPose();
			model.head.translateAndRotate(pose);
			brim.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		if (!GyroSuitItem.wornIn(player, EquipmentSlot.CHEST) || !model.body.visible) {
			return;
		}
		// v0.18.11: cloth; the two tails are cut out of its texture
		CapeCloth.Look look = CLOTH.look.reset();
		look.pinZ = 0.185f;
		look.collar = false;
		float bagZ = com.projecthero.mod.client.backpack.BackpackLayer.capePivotZ(player);
		if (bagZ > 0f) {
			look.bag = true;
			look.back = com.projecthero.mod.client.backpack.BackpackLayer.outerZ(player) / 16f;
			look.pinY = -1.7f / 16f;
			look.pinZ = bagZ / 16f;
		}
		CLOTH.render(player, model, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(CLOTH_TEXTURE)), light, partialTick, CapeFabrics.GYRO);
	}

	/** v0.18.2: Gyro himself (the Steel Ball Run NPC): the brim and the cape. */
	public static void renderNpc(PoseStack pose, MultiBufferSource buffers, int light, net.minecraft.world.entity.LivingEntity who, PlayerModel<?> model, float partial) {
		if (!present()) {
			return;
		}
		bake();
		pose.pushPose();
		model.head.translateAndRotate(pose);
		brim.render(pose, buffers.getBuffer(RenderType.entitySolid(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
		CapeCloth.Look look = CLOTH.look.reset();
		look.pinZ = 0.185f;
		look.collar = false;
		CLOTH.render(who, model, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(CLOTH_TEXTURE)), light, partial, CapeFabrics.GYRO);
	}
}
