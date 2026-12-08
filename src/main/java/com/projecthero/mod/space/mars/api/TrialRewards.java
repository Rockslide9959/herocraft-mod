package com.projecthero.mod.space.mars.api;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** v0.18.2 Mars: what a champion gets, and what the prison's trader sells for Marks. mars-fighters registers the items. */
public final class TrialRewards {
	/** {@code first}: their first win; {@code hard}: the champions' version. Return new stacks; the framework hands them over safely. */
	@FunctionalInterface
	public interface Reward {
		List<ItemStack> items(ServerPlayer player, boolean first, boolean hard);
	}

	/** @param marks its price; @param fromMatch on sale once the team has reached this match (1..10) */
	public record Offer(Supplier<ItemStack> item, int marks, int fromMatch) {
	}

	private static final List<Reward> REWARDS = new ArrayList<>();
	private static final List<Offer> OFFERS = new ArrayList<>();

	private TrialRewards() {
	}

	public static void register(Reward reward) {
		REWARDS.add(reward);
	}

	/** Adds something to the prison's Marks shop. */
	public static void offer(Supplier<ItemStack> item, int marks, int fromMatch) {
		OFFERS.add(new Offer(item, marks, fromMatch));
	}

	public static List<Offer> offers() {
		return List.copyOf(OFFERS);
	}

	public static List<ItemStack> roll(ServerPlayer player, boolean first, boolean hard) {
		List<ItemStack> out = new ArrayList<>();
		for (Reward r : REWARDS) {
			out.addAll(r.items(player, first, hard));
		}
		return out;
	}
}
