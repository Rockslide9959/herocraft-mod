package com.projecthero.mod.client.ironman;

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

/**
 * v0.17.7 (user): draws the Mk I / Mk II left standing after its eject ({@link StandingSuitEntity}) -- its real GeckoLib armour
 * (the suit's own model and battle damage) on an invisible client {@link ArmorStand} (the Sentry Mode trick), lights off
 * (unpowered), arms hanging a little out. During the 10 s entry each back panel swings open on its own
 * ({@link IronManSentryClient#openDegBySlot}, drawn by {@code SuperheroArmorRenderer}'s back doors) and shuts again boots first;
 * the lights come on as the last panel closes. A small "Mk I -- Integrity 64%" readout floats above it within 8 blocks.
 */
public class StandingSuitRenderer extends EntityRenderer<StandingSuitEntity> {
	private static final ResourceLocation FALLBACK = ProjectHeroMod.id("textures/item/repulsor.png");
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final Map<StandingSuitEntity, ArmorStand> STANDS = new WeakHashMap<>();
	/** The readout shows within this distance. */
	private static final double READOUT_RANGE = 8.0;

	public StandingSuitRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.4f;
	}

	@Override
	public void render(StandingSuitEntity e, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight) {
		if (e.level() == null) {
			return;
		}
		ArmorStand stand = STANDS.computeIfAbsent(e, StandingSuitRenderer::makeStand);
		for (int i = 0; i < 4; i++) {
			ItemStack want = e.stack(i);
			if (!ItemStack.matches(stand.getItemBySlot(SLOTS[i]), want)) {
				stand.setItemSlot(SLOTS[i], want.copy());
			}
		}
		float[] open = new float[4];
		float maxOpen = 0f;
		for (int i = 0; i < 4; i++) {
			open[i] = e.openFraction(i, partialTick) * IronManSentryClient.OPEN_DEG;
			maxOpen = Math.max(maxOpen, open[i]);
		}
		// unpowered: head a little down, arms hanging slightly out (the open-suit pose while it is being climbed into)
		float armOut = 4f + 10f * (maxOpen / IronManSentryClient.OPEN_DEG);
		stand.setHeadPose(new Rotations(8f * (1f - maxOpen / IronManSentryClient.OPEN_DEG), 0f, 0f));
		stand.setRightArmPose(new Rotations(-4f, 0f, armOut));
		stand.setLeftArmPose(new Rotations(-4f, 0f, -armOut));
		stand.setRightLegPose(new Rotations(0f, 0f, 1f));
		stand.setLeftLegPose(new Rotations(0f, 0f, -1f));
		int t = e.entryTick();
		boolean lit = t >= StandingSuitEntity.ENTRY_TICKS - StandingSuitEntity.CLOSE_EACH_TICKS;

		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		dispatcher.setRenderShadow(false);
		IronManSentryClient.openDegBySlot = open;
		IronManSentryClient.dark = !lit;
		IronManMk4DomeClient.standOpen = e.domeOpen(); // v0.17.7 Mk IV round 3: the glass dome stays swung open while it stands
		IronManBattleDamage.renderingIntegrity = Mth.clamp(e.integrity() / Math.max(1f, e.maxIntegrity()), 0f, 1f);
		try {
			dispatcher.render(stand, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, packedLight);
		} finally {
			IronManSentryClient.openDegBySlot = null;
			IronManSentryClient.dark = false;
			IronManMk4DomeClient.standOpen = 0f;
			IronManBattleDamage.renderingIntegrity = Float.NaN;
			dispatcher.setRenderShadow(true);
			pose.popPose();
		}
		readout(e, pose, buffers, packedLight, partialTick);
		super.render(e, entityYaw, partialTick, pose, buffers, packedLight);
	}

	/** "Mk I -- Integrity 64%" over the suit for anyone close (not while it is being climbed into). */
	private void readout(StandingSuitEntity e, PoseStack pose, MultiBufferSource buffers, int light, float partialTick) {
		var cam = Minecraft.getInstance().getCameraEntity();
		if (cam == null || e.entering() || cam.distanceToSqr(e) > READOUT_RANGE * READOUT_RANGE || Minecraft.getInstance().options.hideGui) {
			return;
		}
		String id = e.suitId();
		IronManSuit suit = id == null ? null : IronManSuits.byId(id);
		if (suit == null) {
			return;
		}
		int pct = Math.round(100f * e.integrity() / Math.max(1f, e.maxIntegrity()));
		Component text = Component.translatable("entity.projecthero.standing_suit.readout", Component.translatable(suit.nameKey()), pct);
		renderNameTag(e, text, pose, buffers, light, partialTick);
	}

	private static ArmorStand makeStand(StandingSuitEntity e) {
		ArmorStand stand = new ArmorStand(e.level(), 0, 0, 0);
		stand.setInvisible(true); // only the armour shows
		stand.setNoBasePlate(true);
		stand.setShowArms(true);
		stand.setNoGravity(true);
		stand.setYRot(0f);
		stand.yBodyRot = 0f;
		stand.yHeadRot = 0f;
		return stand;
	}

	@Override
	protected boolean shouldShowName(StandingSuitEntity e) {
		return false; // the readout is drawn by hand
	}

	@Override
	public ResourceLocation getTextureLocation(StandingSuitEntity e) {
		return FALLBACK;
	}

	@Override
	protected int getBlockLightLevel(StandingSuitEntity e, BlockPos pos) {
		return Math.max(super.getBlockLightLevel(e, pos), 4);
	}
}
