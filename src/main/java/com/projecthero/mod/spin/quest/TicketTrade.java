package com.projecthero.mod.spin.quest;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * v0.18.2: every desert-type leatherworker sells the Steel Ball Run Entry Ticket. The offer is put on top of his list as a player
 * opens it, so villagers that already had their trades locked in sell it too, and it is never there twice. The price never moves.
 */
public final class TicketTrade {
	private TicketTrade() {
	}

	static void initialize() {
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!level.isClientSide() && entity instanceof Villager v) {
				ensure(v);
			}
			return InteractionResult.PASS;
		});
	}

	/** True if he sells the ticket (now). */
	public static boolean ensure(Villager v) {
		if (v.isBaby() || v.getVillagerData().getProfession() != VillagerProfession.LEATHERWORKER
				|| v.getVillagerData().getType() != VillagerType.DESERT) {
			return false;
		}
		for (MerchantOffer o : v.getOffers()) {
			if (o.getResult().is(QuestItems.ENTRY_TICKET)) {
				return true;
			}
		}
		v.getOffers().add(0, new MerchantOffer(new ItemCost(Items.EMERALD, QuestConfig.TICKET_EMERALDS), new ItemStack(QuestItems.ENTRY_TICKET),
				16, 0, 0f));
		return true;
	}
}
