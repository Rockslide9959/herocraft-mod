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
import net.minecraft.world.entity.LivingEntity;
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
	/** A first-person camera this close (horizontally) to the suit's middle is inside it: it is not drawn then. */
	private static final double CAMERA_CLEAR = 0.55;
	/** For its first {@link #LAUNCH_TICKS} (the eject launch) the berth is wider, so the first-person view never has the back of
	 * the helmet filling it while the wearer flies clear; its readout waits that long too. */
	private static final double LAUNCH_CLEAR = 1.0;
	private static final int LAUNCH_TICKS = 10;

	public StandingSuitRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.4f;
	}

	@Override
	public void render(StandingSuitEntity e, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight) {
		if (e.level() == null || handedOverAndWorn(e) || cameraInside(e, partialTick) || com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits.pilot(e) != null) {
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
		// v0.17.7 (user): a standing Mk IV's glass dome is not on its helmet -- it lies on the ground in front (GlassDomeRenderer)
		IronManMk4DomeClient.standOpen = e.hasDome() ? IronManMk4DomeClient.HIDDEN : 0f;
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

	/**
	 * v0.17.7 (user: the wearer showed without armour for a frame or two after the climb in): the server keeps a handed-over stand
	 * for a few ticks ({@code StandingSuitEntity#HANDOVER_TICKS}); it is drawn until the wearer's own armour is there on this client
	 * and not a frame longer, so exactly one suit shows at every frame whichever packet lands first.
	 */
	private static boolean handedOverAndWorn(StandingSuitEntity e) {
		if (!e.handedOver()) {
			return false;
		}
		String id = e.suitId();
		return e.level().getEntity(e.entererId()) instanceof LivingEntity wearer
				&& wearer.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem a
				&& a.suitId().equals(id);
	}

	/**
	 * v0.17.7 (user: at the eject the first-person camera was briefly inside the standing suit): the stand spawns where the wearer
	 * stood and the launch takes a tick or two to carry the camera out, so a camera inside its body never draws it (the same holds
	 * for anyone walking through it, and for the last steps of a first-person climb in).
	 */
	private static boolean cameraInside(StandingSuitEntity e, float partialTick) {
		var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
		if (!camera.isInitialized() || camera.isDetached()) {
			return false;
		}
		var c = camera.getPosition();
		double dx = c.x - Mth.lerp(partialTick, e.xo, e.getX());
		double dz = c.z - Mth.lerp(partialTick, e.zo, e.getZ());
		double dy = c.y - Mth.lerp(partialTick, e.yo, e.getY());
		double clear = e.tickCount < LAUNCH_TICKS ? LAUNCH_CLEAR : CAMERA_CLEAR; // the launch: a wider berth while the wearer flies clear
		return dx * dx + dz * dz < clear * clear && dy > -0.2 && dy < e.getBbHeight() + 0.3;
	}

	/** "Mk I -- Integrity 64%" over the suit for anyone close (not while it is being climbed into). */
	private void readout(StandingSuitEntity e, PoseStack pose, MultiBufferSource buffers, int light, float partialTick) {
		var cam = Minecraft.getInstance().getCameraEntity();
		if (cam == null || e.entering() || e.tickCount < LAUNCH_TICKS * 2 || cam.distanceToSqr(e) > READOUT_RANGE * READOUT_RANGE || Minecraft.getInstance().options.hideGui) {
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
