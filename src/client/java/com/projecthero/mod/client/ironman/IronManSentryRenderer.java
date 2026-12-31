package com.projecthero.mod.client.ironman;

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Rotations;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.15.9 Sentry Mode: the suit's real GeckoLib armour on an invisible, reusable client {@link ArmorStand} (the same trick
 * as {@code IronManDroneRenderer}), so the standing suit looks exactly like the worn one, lights included. Its front opens
 * plate by plate (v0.18.11, {@link SentryFrontPlates}, drawn by {@code SuperheroArmorRenderer}); every limb follows the
 * entity's eased pose channels ({@code IronManSentryEntity#animate}); a powered-down suit's lights are off.
 */
public class IronManSentryRenderer extends EntityRenderer<IronManSentryEntity> {
	private static final ResourceLocation FALLBACK = ProjectHeroMod.id("textures/item/repulsor.png");
	private static final Map<IronManSentryEntity, ArmorStand> STANDS = new WeakHashMap<>();

	/** v0.16.1: a Mark 8 sentry is the Hulkbuster body. */
	private final IronManHulkbusterSentryRenderer hulkbuster;

	public IronManSentryRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.4f;
		this.hulkbuster = new IronManHulkbusterSentryRenderer(context);
	}

	/** v0.18.11: players are drawn at this scale and armour stands are not -- without it a suit shrank as it closed round its owner. */
	static final float PLAYER_SCALE = 0.9375f;

	@Override
	protected float getShadowRadius(IronManSentryEntity sentry) {
		return sentry.away() || SentryFlyOnClient.on(sentry, 0f) > 0f ? 0f : super.getShadowRadius(sentry) * (DogClimbClient.climbing(sentry) ? DogClimbClient.shadow(sentry) : PetAboveClient.showing(sentry) ? PetAboveClient.shadow(sentry) : 1f);
	}

	@Override
	public void render(IronManSentryEntity sentry, float entityYaw, float partialTick, PoseStack pose,
			MultiBufferSource buffers, int packedLight) {
		if (sentry.level() == null || sentry.isInvisible() && !seesGhost(sentry) || sentry.away()) {
			return;
		}
		boolean above = PetAboveClient.showing(sentry), climbing = above || DogClimbClient.climbing(sentry);
		if (climbing && !DogClimbClient.drawing() && !PetAboveClient.drawing()) {
			return; // v0.18.11: coming off a dog (or down on one), drawn after the entities, when the dog's plates are known
		}
		if ("mark_8".equals(sentry.suitId())) {
			hulkbuster.render(sentry, entityYaw, partialTick, pose, buffers, packedLight);
			return;
		}
		if (FallenSuits.showing(sentry)) { // v0.18.11 (user): down at a House Party
			FallenSuits.render(sentry, partialTick, pose, buffers, packedLight);
			if (sentry.downStage() == com.projecthero.mod.ironman.entity.SentryFall.REST) {
				super.render(sentry, entityYaw, partialTick, pose, buffers, packedLight);
			}
			return;
		}
		if (IronManSentryClient.wornAlready(sentry) || SentryFlyOnClient.withWearer(sentry, partialTick)) { // (v0.18.11: on its wearer, drawn with them)
			return;
		}
		pose.pushPose();
		boolean flyingOn = SentryFlyOnClient.place(sentry, partialTick, pose);
		if (!flyingOn) {
			float yaw = above ? entityYaw : climbing ? DogClimbClient.yaw() : sentry.getViewYRot(partialTick);
			float pitch = 0f;
			if (sentry.catching() && sentry.level().getEntity(sentry.stepperId()) instanceof net.minecraft.world.entity.player.Player who) {
				// v0.18.11 mid-air catch: drawn from its owner's own place in this frame, and turned over with them
				Vec3 to = who.getPosition(partialTick).subtract(sentry.getPosition(partialTick)).add(sentry.catchOffset(partialTick));
				pose.translate(to.x, to.y, to.z);
				yaw = net.minecraft.util.Mth.rotLerp(partialTick, who.yBodyRotO, who.yBodyRot);
				pitch = IronManSentryClient.catchPitch(who, partialTick);
			}
			pose.mulPose(Axis.YP.rotationDegrees(-yaw));
			if (pitch != 0f) {
				pose.translate(0.0, 0.95, 0.0);
				pose.mulPose(Axis.XP.rotationDegrees(pitch));
				pose.translate(0.0, -0.95, 0.0);
			}
		}
		try {
			drawSuit(sentry, partialTick, pose, buffers, packedLight, climbing ? 0f : flyingOn ? 1f - SentryFlyOnClient.on(sentry, partialTick) : 1f);
		} finally {
			SentryFlyOnClient.placed();
			pose.popPose();
		}
		if (!climbing) {
			super.render(sentry, entityYaw, partialTick, pose, buffers, packedLight);
		}
	}

	/** The suit itself, standing at the origin of {@code pose} and facing +z; {@code sway} = how much of its own lean and bob it has. */
	static void drawSuit(IronManSentryEntity sentry, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, float sway) {
		ArmorStand stand = STANDS.computeIfAbsent(sentry, IronManSentryRenderer::makeStand);
		for (int i = 0; i < 4; i++) {
			ItemStack want = sentry.stack(i);
			if (!ItemStack.matches(stand.getItemBySlot(IronManSentryEntity.SLOTS[i]), want)) {
				stand.setItemSlot(IronManSentryEntity.SLOTS[i], want.copy());
			}
		}
		boolean powered = sentry.powered();
		// every limb from the entity's eased pose channels (IronManSentryEntity#animate): no snapping between states
		stand.setHeadPose(new Rotations(sentry.pose(IronManSentryEntity.P_HEAD_X, partialTick),
				sentry.pose(IronManSentryEntity.P_HEAD_Y, partialTick), 0f));
		stand.setRightArmPose(new Rotations(sentry.pose(IronManSentryEntity.P_RARM_X, partialTick),
				sentry.pose(IronManSentryEntity.P_RARM_Y, partialTick), sentry.pose(IronManSentryEntity.P_RARM_Z, partialTick)));
		stand.setLeftArmPose(new Rotations(sentry.pose(IronManSentryEntity.P_LARM_X, partialTick),
				sentry.pose(IronManSentryEntity.P_LARM_Y, partialTick), sentry.pose(IronManSentryEntity.P_LARM_Z, partialTick)));
		stand.setRightLegPose(new Rotations(sentry.pose(IronManSentryEntity.P_RLEG_X, partialTick), 0f,
				1f + sentry.pose(IronManSentryEntity.P_RLEG_Z, partialTick)));
		stand.setLeftLegPose(new Rotations(sentry.pose(IronManSentryEntity.P_LLEG_X, partialTick), 0f,
				-1f + sentry.pose(IronManSentryEntity.P_LLEG_Z, partialTick)));
		float lean = sway * sentry.pose(IronManSentryEntity.P_LEAN, partialTick);
		float bob = sway * sentry.pose(IronManSentryEntity.P_BOB, partialTick);

		pose.pushPose();
		pose.translate(0.0, bob, 0.0);
		float size = PLAYER_SCALE * (com.projecthero.mod.ironman.hulkbuster2.HulkbusterWall.is(sentry) ? com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER_SCALE : 1f); // v0.18.11
		pose.scale(size, size, size);
		if (Math.abs(lean) > 0.05f) {
			pose.translate(0.0, 1.0, 0.0);
			pose.mulPose(Axis.XP.rotationDegrees(lean));
			pose.translate(0.0, -1.0, 0.0);
		}
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		dispatcher.setRenderShadow(false);
		SentryFrontPlates.begin(sentry, partialTick); // v0.18.11: the front opens
		IronManSentryClient.dark = sentry.fallen() ? FallenSuits.dark(sentry) : !powered;
		IronManSentryClient.eyesOut = sentry.eyesOut();
		IronManSentryClient.dead = IronManSentryClient.dark && sentry.fallen();
		IronManSentryClient.ghost = sentry.isInvisible();
		IronManSentryClient.flash = Math.max(DogClimbClient.flash(), sentry.pose(IronManSentryEntity.P_FLASH, partialTick));
		IronManBattleDamage.renderingIntegrity = IronManBattleDamage.sentryIntegrity(sentry); // v0.15.15 battle damage
		try {
			dispatcher.render(stand, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, packedLight);
		} finally {
			SentryFrontPlates.end(buffers);
			IronManSentryClient.dark = IronManSentryClient.dead = IronManSentryClient.eyesOut = false;
			IronManSentryClient.ghost = false;
			IronManSentryClient.flash = 0f;
			IronManBattleDamage.renderingIntegrity = Float.NaN;
			dispatcher.setRenderShadow(true);
			pose.popPose();
		}
	}

	/** v0.18.11 Mk XII Wraith: only its owner and their squad see the parked, cloaked suit. */
	static boolean seesGhost(IronManSentryEntity sentry) {
		var me = Minecraft.getInstance().player;
		java.util.UUID owner = sentry.ownerId();
		return me != null && owner != null && (owner.equals(me.getUUID())
				|| com.projecthero.mod.client.squad.SquadClient.get().members().stream().anyMatch(m -> owner.equals(m.id())));
	}

	/** v0.18.11 Era III: the five suits share one body for now, so a parked one carries its name. */
	@Override
	protected boolean shouldShowName(IronManSentryEntity sentry) {
		// (F1 hides it, like every other name)
		return Minecraft.renderNames() && sentry.eraThree() && !sentry.busy() && (!sentry.isInvisible() || seesGhost(sentry)) && entityRenderDispatcher.distanceToSqr(sentry) < 16 * 16 || super.shouldShowName(sentry);
	}

	private static ArmorStand makeStand(IronManSentryEntity sentry) {
		ArmorStand stand = new ArmorStand(sentry.level(), 0, 0, 0);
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
	public ResourceLocation getTextureLocation(IronManSentryEntity sentry) {
		return FALLBACK;
	}
}
