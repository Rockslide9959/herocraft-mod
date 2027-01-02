package com.projecthero.mod.ironman.endosym;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.fabricator.StarkWorkbench;
import com.projecthero.mod.ironman.item.IronManItems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 (user): the Mk XVIII as it comes out of the Stark Workbench, one lump of living metal instead of four pieces. In the
 * hands of its maker it doesn't stay an item: it flows out and stands up beside them ({@link EndoSymSuit#born}). It only
 * waits as an item while it can't (no room for a second suit, no power, somebody else's).
 */
public class EndoSymItem extends Item {
	private static final int BENCH_RANGE = 8;

	public EndoSymItem(Properties properties) {
		super(properties);
	}

	/** Why it stays an item in {@code p}'s hands (a {@code message.projecthero.ironman.endo_sym.*} suffix), or null. */
	public static String refusal(ServerPlayer p) {
		return !TonyStark.hasPower(p) ? "not_stark" : !p.hasInfiniteMaterials() && !StarkWorkbench.owned(TonyStark.state(p), EndoSymSuit.SUIT) ? "not_yours"
				: hasOne(p) ? "have_one" : !p.isAlive() || p.isSpectator() || EndoSymSuit.running(p) ? "not_now" : null;
	}

	/** Does {@code p} have the living suit already, on or off? */
	public static boolean hasOne(ServerPlayer p) {
		return EndoSymSuit.home(p) != null || EndoSymSuit.SUIT.equals(IronManArmor.wornSuitId(p)) || EndoSymSuit.racked(p) != null
				|| com.projecthero.mod.ironman.suit.SuitSendTo.lent(p, EndoSymSuit.SUIT) != null; // v0.18.12: on a platform, or a squad mate has it
	}

	/** It flows out, from the Workbench if one is near. False when it can't. */
	public static boolean release(ServerPlayer p) {
		if (refusal(p) != null) {
			return false;
		}
		List<ItemStack> pieces = pieces();
		BlockPos bench = BlockPos.findClosestMatch(p.blockPosition(), BENCH_RANGE, 3, b -> p.level().getBlockState(b).is(IronManBlocks.STARK_FABRICATOR)).orElse(null);
		return bench == null ? EndoSymSuit.born(p, pieces, p.position()) : EndoSymSuit.hatch(p, pieces, bench.immutable());
	}

	/** Out of the Workbench at {@code bench}, by itself, to its maker. False while it can't. */
	public static boolean hatch(ServerPlayer p, BlockPos bench) {
		return refusal(p) == null && EndoSymSuit.hatch(p, pieces(), bench);
	}

	private static List<ItemStack> pieces() {
		List<ItemStack> pieces = new ArrayList<>(4);
		for (int i = 1; i <= 4; i++) {
			pieces.add(new ItemStack(IronManItems.armor(EndoSymSuit.SUIT, StarkWorkbench.pieceType(i))));
		}
		return pieces;
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
		if (entity instanceof ServerPlayer p && (p.tickCount + slot) % 10 == 0 && release(p)) {
			stack.shrink(1);
		}
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer p)) {
			return InteractionResultHolder.consume(stack);
		}
		String why = refusal(p);
		if (why == null && release(p)) {
			stack.shrink(1);
			return InteractionResultHolder.consume(stack);
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.endo_sym." + (why == null ? "not_now" : why)).withStyle(ChatFormatting.RED), true);
		return InteractionResultHolder.fail(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.endo_sym_suit.hint").withStyle(ChatFormatting.GRAY));
	}
}
