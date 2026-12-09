package com.projecthero.mod.space.belt;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;

/**
 * v0.18.2: the Voidmaw Pickaxe (three Voidmaw Plates, a Star Alloy Ingot, two sticks). Star Alloy strength, and two tricks of the worm's:
 * it digs at full speed while you float (no "not on the ground" slowdown: {@code PlayerMixin}), and a quarter of the ores it breaks drop
 * twice ("devoured").
 */
public class VoidmawPickaxe extends PickaxeItem {
	public static final float DEVOUR_CHANCE = 0.25f;

	public VoidmawPickaxe(Tier tier, Properties props) {
		super(tier, props);
	}

	/** Lifts the floating penalty for whoever holds one in the main hand. */
	public static boolean floatsFree(Player p) {
		return p.getMainHandItem().getItem() instanceof VoidmawPickaxe;
	}

	public static boolean isOre(BlockState state) {
		Block b = state.getBlock();
		return b instanceof DropExperienceBlock || b instanceof RedStoneOreBlock;
	}

	@Override
	public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
		if (!level.isClientSide && isOre(state) && miner instanceof Player p && !p.getAbilities().instabuild && level.random.nextFloat() < DEVOUR_CHANCE) {
			Block.dropResources(state, level, pos, null, miner, stack);
		}
		return super.mineBlock(stack, level, state, pos, miner);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.voidmaw_pickaxe.desc").withStyle(ChatFormatting.GRAY));
	}
}
