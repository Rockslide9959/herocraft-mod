package com.projecthero.mod.client.stand;

import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.network.StandActionPayload;
import com.projecthero.mod.stand.network.TimeStopPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * v0.17.2: the Stand's client side -- the Stand drawn in the world ({@link StandRender}, Stand users only), the HUD, the
 * Stand Menu (Shift+N), the time stop ({@link TimeStopClient}), the flicked ball bearing, the swing-driven Stand jabs
 * ({@link StandSwing}) and the H request (sent from {@code ProjectHeroModClient}).
 */
public final class StandClient {
	/** The Leap in progress ran into a block. */
	private static boolean leapBlocked;

	private StandClient() {
	}

	public static void initialize() {
		HudRenderCallback.EVENT.register(StandHud::render);
		HudRenderCallback.EVENT.register(TuskAwakening::hud);
		HudRenderCallback.EVENT.register(TuskFinaleClient::hud);
		com.projecthero.mod.client.cutscene.CutsceneHands.register(TuskFinaleClient::localLocked);
		com.projecthero.mod.client.cutscene.CutsceneHands.register(TuskAwakening::active);
		com.projecthero.mod.client.cutscene.CutsceneHands.register(TuskWormhole::active);
		// v0.18.2: Mandom and Ringo's watch ride the player model (MandomLayer / MandomRender)
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr) {
				helper.register(new MandomLayer(pr));
				helper.register(new TuskTea(pr));
				helper.register(new TuskHand(pr)); // round 3: the shooting hand and the stars
			}
		});
		// (after every entity is on screen: thinned out in third person, it must not hide the user it stands behind)
		WorldRenderEvents.AFTER_TRANSLUCENT.register(StandRender::render);
		WorldRenderEvents.AFTER_TRANSLUCENT.register(StandFx::render);
		WorldRenderEvents.AFTER_TRANSLUCENT.register(TuskFx::render);
		// v0.18.2 Nail Glide: his own client carries him where he looks (a player's movement is the client's)
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.START_CLIENT_TICK.register(client -> {
			LocalPlayer p = client.player;
			if (p != null && !client.isPaused() && com.projecthero.mod.stand.Tusk.look(p).gliding() && !p.isPassenger() && !TimeStopClient.localFrozen()) {
				double v = com.projecthero.mod.stand.Tusk.GLIDE_SPEED[Math.max(1, Math.min(4, com.projecthero.mod.stand.Tusk.look(p).act()))] / 20.0;
				float r = p.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD;
				p.setDeltaMovement(-net.minecraft.util.Mth.sin(r) * v, p.getDeltaMovement().y, net.minecraft.util.Mth.cos(r) * v);
			}
			// the Leap, taken right up against a step: the block eats its push, so it is given again once he is over the edge
			if (p != null && !client.isPaused() && com.projecthero.mod.stand.Tusk.crippled(p)) {
				var state = com.projecthero.mod.stand.Stands.peek(p);
				long leap = state == null ? -1L : p.level().getGameTime() - state.tuskLeapAt;
				if (leap < 0 || leap > 14 || p.onGround() && leap > 3 || p.isPassenger()) {
					leapBlocked = false;
				} else {
					leapBlocked |= p.horizontalCollision;
					if (leapBlocked && !p.onGround()) {
						float r = p.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD;
						p.setDeltaMovement(-net.minecraft.util.Mth.sin(r) * 0.28, p.getDeltaMovement().y, net.minecraft.util.Mth.cos(r) * 0.28);
					}
				}
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.stand.network.StandFxPayload.TYPE,
				(payload, context) -> StandFx.receive(payload));
		WorldRenderEvents.END.register(TimeStopClient::render);
		com.projecthero.mod.stand.TimeStop.clientCap = TimeStopClient::speedCap; // v0.17.4: a speedster's pace in a time stop
		ClientPlayNetworking.registerGlobalReceiver(TimeStopPayload.TYPE, (payload, context) -> TimeStopClient.receive(payload));
		// the N pose points down the look: a player standing still lets their body drift up to 50 degrees from it, so while posing it squares up
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.level == null) {
				return;
			}
			StandSwing.tick(client.level);
			TuskAwakeningMusic.tick(client);
			for (net.minecraft.world.entity.player.Player p : client.level.players()) {
				var pose = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.STAND_POSE, null);
				if (pose != null && pose.pose() != 0) {
					p.yBodyRot += net.minecraft.util.Mth.wrapDegrees(p.getYHeadRot() - p.yBodyRot) * 0.5f;
				}
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			TimeStopClient.reset();
			StandRender.reset();
			StandFx.reset();
			StandSwing.reset();
			TuskHand.reset();
			TuskAwakening.reset();
			TuskWormhole.reset();
			StandProjectileRenderers.reset();
			Act4Render.reset();
		});
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.projecthero.mod.stand.entity.StandEntities.BALL_BEARING,
				BallBearingRenderer::new);
		// v0.18.2: DIO's knives, Tusk's nails and holes
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.projecthero.mod.stand.entity.StandEntities.THROWING_KNIFE,
				StandProjectileRenderers.Knife::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.projecthero.mod.stand.entity.StandEntities.TUSK_NAIL,
				StandProjectileRenderers.Nail::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.projecthero.mod.stand.entity.StandEntities.SPIN_HOLE,
				StandProjectileRenderers.Hole::new);
	}

	/** Whether plain H belongs to the Stand for this player. */
	public static boolean ownsH(LocalPlayer player) {
		return Stands.hasPower(player);
	}

	public static void pressH() {
		ClientPlayNetworking.send(new StandActionPayload(StandActionPayload.Action.TOGGLE_SUMMON, 0));
	}

	/** Shift+N. */
	public static void openMenu() {
		Minecraft.getInstance().setScreen(new StandMenuScreen());
	}

}
