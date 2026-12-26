package com.projecthero.mod.omnitrix;

import com.projecthero.mod.omnitrix.alien.AlienKit;
import com.projecthero.mod.omnitrix.alien.Aliens;
import com.projecthero.mod.omnitrix.network.OmnitrixActionPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ItemStack;

/**
 * v0.17.1: one entry point for the whole Omnitrix, called once from {@code ProjectHeroMod.onInitialize}: the attachments, the
 * damage types and rules, the items, the Containment Pod, the meteor and pod entities, the alien projectile, the payload, the
 * vanilla attack / use hooks that reach the alien kits, the lifecycle hooks and the alien kits themselves. The per-player tick
 * runs from {@code AbilityRouter.serverTick}; static state is dropped by {@code ServerStateReset} through
 * {@link #clearSessionState}.
 */
public final class OmnitrixMod {
	private OmnitrixMod() {
	}

	public static void initialize() {
		OmnitrixFeature.initialize(); // v0.17.1: the not-yet-public switch (recipes' load condition)
		OmnitrixAttachments.init();
		OmnitrixSounds.initialize();
		OmnitrixDamage.initialize();
		OmnitrixEntities.initialize();
		com.projecthero.mod.omnitrix.pod.OmnitrixPodBlocks.initialize();
		com.projecthero.mod.omnitrix.item.OmnitrixItems.initialize();

		// the alien kits -- ONE LINE PER KIT (the other eight add theirs here)
		com.projecthero.mod.omnitrix.alien.heatblast.HeatblastKit.register();
		com.projecthero.mod.omnitrix.alien.fourarms.FourArmsKit.register();
		com.projecthero.mod.omnitrix.alien.stinkfly.StinkflyKit.register();
		com.projecthero.mod.omnitrix.alien.wildmutt.WildmuttKit.register();
		com.projecthero.mod.omnitrix.alien.ripjaws.RipjawsKit.register();
		com.projecthero.mod.omnitrix.alien.greymatter.GreyMatterKit.register();
		com.projecthero.mod.omnitrix.alien.xlr8.Xlr8Kit.register();
		com.projecthero.mod.omnitrix.alien.diamondhead.DiamondheadKit.register();
		com.projecthero.mod.omnitrix.alien.upgrade.UpgradeKit.register();
		com.projecthero.mod.omnitrix.alien.ghostfreak.GhostfreakKit.register();
		com.projecthero.mod.omnitrix.alien.cannonbolt.CannonboltKit.register(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.waybig.WayBigKit.register(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.wildvine.WildvineKit.register(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.ditto.DittoKit.register(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.upchuck.UpchuckKit.register(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.buzzshock.BuzzshockKit.register(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.feedback.FeedbackKit.register(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.snareoh.SnareohKit.register(); // v0.17.3
		com.projecthero.mod.omnitrix.alien.shockrock.ShockRockKit.register(); // v0.17.3
		com.projecthero.mod.omnitrix.alien.frankenstrike.FrankenstrikeKit.register(); // v0.17.3
		com.projecthero.mod.omnitrix.alien.eyeguy.EyeGuyKit.register(); // v0.17.3
		com.projecthero.mod.omnitrix.alien.benwolf.BenwolfKit.register(); // v0.17.3
		com.projecthero.mod.omnitrix.alien.arctiguana.ArctiguanaKit.register(); // v0.17.3
		// v0.17.2: the Recalibrated Omnitrix's ten (Ben 10: Alien Force)
		com.projecthero.mod.omnitrix.alien.swampfire.SwampfireKit.register();
		com.projecthero.mod.omnitrix.alien.echoecho.EchoEchoKit.register();
		com.projecthero.mod.omnitrix.alien.humungousaur.HumungousaurKit.register();
		com.projecthero.mod.omnitrix.alien.jetray.JetrayKit.register();
		com.projecthero.mod.omnitrix.alien.bigchill.BigChillKit.register();
		com.projecthero.mod.omnitrix.alien.chromastone.ChromastoneKit.register();
		com.projecthero.mod.omnitrix.alien.brainstorm.BrainstormKit.register();
		com.projecthero.mod.omnitrix.alien.spidermonkey.SpidermonkeyKit.register();
		com.projecthero.mod.omnitrix.alien.goop.GoopKit.register();
		com.projecthero.mod.omnitrix.alien.alienx.AlienXKit.register();

		PayloadTypeRegistry.playC2S().register(OmnitrixActionPayload.TYPE, OmnitrixActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(OmnitrixActionPayload.TYPE, (payload, context) -> {
			ServerPlayer p = context.player();
			if (!Omnitrix.hasPower(p)) {
				// v0.17.5 code fix: never drop a request without a trace (the CODE one also tells the player why)
				if (payload.action() == OmnitrixActionPayload.Action.CODE) {
					OmnitrixFunction.submit(p, payload.alien()); // logs it and tells him the watch is not on him any more
				} else {
					OmnitrixFunction.droppedNoWatch(p, payload.action());
				}
				return;
			}
			switch (payload.action()) {
				case SELECT -> {
					if (!Omnitrix.state(p).transformed()) {
						Omnitrix.select(p, payload.alien());
					}
				}
				case CYCLE -> Omnitrix.cycle(p, "-1".equals(payload.alien()) ? -1 : 1);
				case SLAP -> Omnitrix.slap(p, "long".equals(payload.alien())); // v0.17.2: "long" = the right-click (the long transformation)
				case MASTER_PICK -> Omnitrix.masterSwitch(p, payload.alien()); // v0.17.2: the Master Control alien wheel
				case USE_AIR -> {
					AlienKit kit = Aliens.kit(Omnitrix.state(p).active);
					if (kit != null && !com.projecthero.mod.hero.PowerSuppression.isSuppressed(p)) {
						kit.onUse(p, net.minecraft.world.InteractionHand.MAIN_HAND);
					}
				}
				case WALL_KICK -> { // v0.17.2: Wildmutt's wall-kick
					if (Aliens.kit(Omnitrix.state(p).active) instanceof com.projecthero.mod.omnitrix.alien.wildmutt.WildmuttKit k
							&& !com.projecthero.mod.hero.PowerSuppression.isSuppressed(p)) {
						k.wallKick(p);
					}
				}
				case RECAL_CHIP -> OmnitrixRecal.request(p); // v0.17.2: Yes on the Recalibration Chip's screen
				case FUNCTION -> OmnitrixFunction.toggle(p); // v0.17.5: function mode in / out
				case CODE -> OmnitrixFunction.submit(p, payload.alien()); // v0.17.5: a code typed in function mode
			}
		});

		// v0.17.2 (user: "make it so that player can say the alien name in chat to switch to them"): under Master Control a chat
		// message that is just an alien's name turns the wearer into it (the message still goes out -- he called it)
		net.fabricmc.fabric.api.message.v1.ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
			String id = Omnitrix.alienNamed(sender, message.signedContent());
			if (id != null && Omnitrix.masterControl(sender)) {
				sender.server.execute(() -> Omnitrix.masterSwitch(sender, id));
			}
		});
		OmnitrixRiding.initialize(); // v0.17.2: Wildmutt's back, Grey Matter's shoulder ride
		ServerTickEvents.END_SERVER_TICK.register(OmnitrixMeteors::tick);
		ServerTickEvents.END_SERVER_TICK.register(OmnitrixSfx::tick); // v0.17.1: the sound recipes' delayed layers
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && Omnitrix.hasPower(p)) {
				Omnitrix.onDeath(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> Omnitrix.onDimensionChange(player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (handler.getPlayer() != null) {
				Omnitrix.onLogout(handler.getPlayer());
			}
		});

		// the vanilla attack / use keys, for a transformed wearer
		com.projecthero.mod.dampener.PowerHooks.ATTACK.register((player, level, hand, entity, hit) -> {
			if (player instanceof ServerPlayer p && !level.isClientSide()) {
				AlienKit kit = kitOf(p);
				if (kit != null && kit.onAttack(p, entity)) {
					return InteractionResult.FAIL;
				}
			}
			return InteractionResult.PASS;
		});
		com.projecthero.mod.dampener.PowerHooks.USE_ITEM.register((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (player instanceof ServerPlayer p && !level.isClientSide()) {
				AlienKit kit = kitOf(p);
				if (kit != null) {
					InteractionResult r = kit.onUse(p, hand);
					if (r != InteractionResult.PASS) {
						return r.consumesAction() ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
					}
				}
			}
			// v0.17.1 (Wildmutt rework 2): paws cannot use what they "hold" -- refused on both sides, so the client never
			// predicts it (Fabric still sends the use packet, so the kit's own right-click above runs on the server)
			if (!stack.isEmpty() && AlienKit.pawsOnlyNow(player) && !AlienKit.pawsCanUse(stack)) {
				return InteractionResultHolder.fail(stack);
			}
			return InteractionResultHolder.pass(stack);
		});
		com.projecthero.mod.dampener.PowerHooks.USE_BLOCK.register((player, level, hand, hit) -> {
			if (player instanceof ServerPlayer p && !level.isClientSide()) {
				AlienKit kit = kitOf(p);
				if (kit != null) {
					InteractionResult r = kit.onUseBlock(p, hand, hit);
					if (r != InteractionResult.PASS) {
						return r;
					}
				}
			}
			// v0.17.1 (Wildmutt rework 2): no placing or using a held item on a block -- the paw still works the block itself
			// (doors, levers, chests open as with an empty hand), never the item
			if (!player.getItemInHand(hand).isEmpty() && AlienKit.pawsOnlyNow(player)) {
				if (hand != net.minecraft.world.InteractionHand.MAIN_HAND || player.isSecondaryUseActive()) {
					return InteractionResult.FAIL;
				}
				InteractionResult r = level.getBlockState(hit.getBlockPos()).useWithoutItem(level, player, hit);
				return r.consumesAction() ? r : InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		com.projecthero.mod.dampener.PowerHooks.USE_ENTITY.register((player, level, hand, entity, hit) -> {
			if (player instanceof ServerPlayer p && !level.isClientSide()) {
				// v0.17.2: climbing onto Wildmutt's back (anyone) / Grey Matter's shoulder ride -- before the clicker's own kit
				InteractionResult ride = OmnitrixRiding.onUse(p, hand, entity, hit);
				if (ride != InteractionResult.PASS) {
					return ride;
				}
				AlienKit kit = kitOf(p);
				if (kit != null) {
					InteractionResult r = kit.onUseEntity(p, hand, entity);
					if (r != InteractionResult.PASS) {
						return r;
					}
				}
			}
			// v0.17.1 (Wildmutt rework 2): no feeding, shearing or tagging creatures with a held item
			if (!player.getItemInHand(hand).isEmpty() && AlienKit.pawsOnlyNow(player)) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
	}

	private static AlienKit kitOf(ServerPlayer p) {
		if (!Omnitrix.hasPower(p) || com.projecthero.mod.hero.PowerSuppression.isSuppressed(p)) {
			return null;
		}
		return Aliens.kit(Omnitrix.state(p).active);
	}

	public static void clearSessionState() {
		Omnitrix.clearSessionState();
		OmnitrixRiding.clearSessionState(); // v0.17.2
		OmnitrixMeteors.clearSessionState();
		OmnitrixSfx.clearSessionState();
		com.projecthero.mod.omnitrix.alien.heatblast.HeatblastKit.clearSessionState();
		com.projecthero.mod.omnitrix.alien.fourarms.FourArmsKit.clearSessionState();
		com.projecthero.mod.omnitrix.alien.stinkfly.StinkflyKit.clearSessionState();
		com.projecthero.mod.omnitrix.alien.wildmutt.WildmuttKit.clearSessionState();
		com.projecthero.mod.omnitrix.alien.ripjaws.RipjawsKit.clearSessionState();
		com.projecthero.mod.omnitrix.alien.greymatter.GreyMatterKit.clearSessionState();
		com.projecthero.mod.omnitrix.alien.xlr8.Xlr8Kit.clearSessionState();
		com.projecthero.mod.omnitrix.alien.swampfire.SwampfireKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.echoecho.EchoEchoKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.humungousaur.HumungousaurKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.jetray.JetrayKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.bigchill.BigChillKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.chromastone.ChromastoneKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.brainstorm.BrainstormKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.spidermonkey.SpidermonkeyKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.goop.GoopKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.alienx.AlienXKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.diamondhead.DiamondheadKit.clearSessionState();
		com.projecthero.mod.omnitrix.alien.upgrade.UpgradeKit.clearSessionState();
		com.projecthero.mod.omnitrix.alien.ghostfreak.GhostfreakKit.clearSessionState();
		com.projecthero.mod.omnitrix.alien.cannonbolt.CannonboltKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.waybig.WayBigKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.wildvine.WildvineKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.ditto.DittoKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.upchuck.UpchuckKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.buzzshock.BuzzshockKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.feedback.FeedbackKit.clearSessionState(); // v0.17.2
		com.projecthero.mod.omnitrix.alien.snareoh.SnareohKit.clearSessionState(); // v0.17.3
		com.projecthero.mod.omnitrix.alien.shockrock.ShockRockKit.clearSessionState(); // v0.17.3
		com.projecthero.mod.omnitrix.alien.frankenstrike.FrankenstrikeKit.clearSessionState(); // v0.17.3
		com.projecthero.mod.omnitrix.alien.eyeguy.EyeGuyKit.clearSessionState(); // v0.17.3
		com.projecthero.mod.omnitrix.alien.benwolf.BenwolfKit.clearSessionState(); // v0.17.3
		com.projecthero.mod.omnitrix.alien.arctiguana.ArctiguanaKit.clearSessionState(); // v0.17.3
		com.projecthero.mod.omnitrix.alien.AlienConfusion.clearSessionState(); // v0.17.4: Hypno Gaze / Disorienting Howl's turned mobs
	}
}
