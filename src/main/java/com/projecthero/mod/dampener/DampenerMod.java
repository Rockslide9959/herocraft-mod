package com.projecthero.mod.dampener;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.gamerule.v1.rule.EnumRule;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;

/** v0.18.11: Power Dampeners and Power Cuffs: gamerules, ticks and the shared vetoes. {@code docs/POWER_DAMPENER_REFERENCE.md}. */
public final class DampenerMod {
	/** Who may put a Power Dampener down. */
	public enum Placing {
		EVERYONE, OPS, NOBODY
	}

	/** Runs before any power's own hooks. */
	static final ResourceLocation EARLY = ProjectHeroMod.id("powers_off_early");

	private static GameRules.Key<GameRules.BooleanValue> cuffsOnPlayers, prisonCells;
	private static GameRules.Key<EnumRule<Placing>> placing;

	private DampenerMod() {
	}

	public static boolean cuffsOnPlayers(ServerLevel l) {
		return l.getGameRules().getBoolean(cuffsOnPlayers);
	}

	public static boolean prisonCells(ServerLevel l) {
		return l.getGameRules().getBoolean(prisonCells);
	}

	public static Placing placing(ServerLevel l) {
		return l.getGameRules().getRule(placing).get();
	}

	/** Tests only. */
	public static void rules(ServerLevel l, boolean cuffPlayers, boolean cells, Placing who) {
		l.getGameRules().getRule(cuffsOnPlayers).set(cuffPlayers, l.getServer());
		l.getGameRules().getRule(prisonCells).set(cells, l.getServer());
		l.getGameRules().getRule(placing).set(who, l.getServer());
	}

	public static void initialize() {
		cuffsOnPlayers = GameRuleRegistry.register("projectheroCuffsOnPlayers", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(true));
		prisonCells = GameRuleRegistry.register("projectheroPrisonCells", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(false));
		placing = GameRuleRegistry.register("projectheroPlaceDampeners", GameRules.Category.PLAYER, GameRuleFactory.createEnumRule(Placing.EVERYONE));
		PowersOff.initialize();
		Dampeners.initialize();
		Cuffs.initialize();
		Arrests.initialize();

		ServerTickEvents.START_SERVER_TICK.register(server -> {
			DampenerFields.tick(server);
			Cuffs.tick(server);
			Arrests.tick(server);
			PowersOff.tick(server);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PowersOff.forget(handler.getPlayer()));

		ServerLivingEntityEvents.ALLOW_DAMAGE.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(EARLY, (victim, source, amount) -> {
			if (source.is(DamageTypeTags.IS_FALL) && victim instanceof ServerPlayer p && PowersOff.floating(p)) {
				return false;
			}
			return !DampenedTech.refusesHit(victim, source);
		});

		// a hero's weapon swings, but what it does on a right-click is a power
		UseItemCallback.EVENT.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
		UseItemCallback.EVENT.register(EARLY, (player, level, hand) -> {
			ItemStack held = player.getItemInHand(hand);
			if (!refusesItem(player, held)) {
				return InteractionResultHolder.pass(held);
			}
			tell(player);
			return InteractionResultHolder.fail(held);
		});
		UseBlockCallback.EVENT.addPhaseOrdering(EARLY, Event.DEFAULT_PHASE);
		UseBlockCallback.EVENT.register(EARLY, (player, level, hand, hit) -> {
			if (!refusesItem(player, player.getItemInHand(hand)) || player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.BlockItem) {
				return InteractionResult.PASS;
			}
			// the block still answers (a chest, a door); only the item stays quiet
			InteractionResult block = player.isSecondaryUseActive() ? InteractionResult.PASS
					: level.getBlockState(hit.getBlockPos()).useWithoutItem(level, player, hit);
			if (!block.consumesAction()) {
				tell(player);
				return InteractionResult.FAIL;
			}
			return block;
		});
	}

	static boolean refusesItem(Player player, ItemStack held) {
		return PowersOff.off(player) && held.is(DampenedTech.ITEMS);
	}

	private static void tell(Player player) {
		if (player instanceof ServerPlayer p) {
			p.displayClientMessage(Component.translatable(PowersOff.cuffed(p) ? "projecthero.cuffs.no_powers" : "projecthero.dampener.no_powers")
					.withStyle(ChatFormatting.RED), true);
		}
	}

	public static void clearSessionState() {
		DampenerFields.clearSessionState();
		PowersOff.clearSessionState();
		Cuffs.clearSessionState();
	}
}
