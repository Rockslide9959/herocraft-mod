package com.projecthero.mod.doomarmour.item;

import java.util.List;

import com.projecthero.mod.doomarmour.DoomArmour;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.18.11: the <b>Mask of Doom</b>. Forged cold from a {@code Shard of Doom's Mask}; heated in a cauldron of lava it burns, and the burning
 * one is put on with a right-click, as Doom put his on before it had cooled ({@link DoomArmour}).
 */
public class DoomMaskItem extends Item {
	private final boolean burning;

	public DoomMaskItem(boolean burning, Properties properties) {
		super(properties);
		this.burning = burning;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer sp)) {
			return InteractionResultHolder.sidedSuccess(stack, true);
		}
		if (!burning) {
			sp.displayClientMessage(Component.translatable("message.projecthero.doom_armour.mask_cold").withStyle(ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(stack);
		}
		if (DoomArmour.hasPower(sp)) {
			sp.displayClientMessage(Component.translatable("message.projecthero.doom_armour.already").withStyle(ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(stack);
		}
		if (!DoomArmour.putOnMask(sp)) {
			return InteractionResultHolder.fail(stack);
		}
		stack.consume(1, sp);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
		if (burning && level.isClientSide && selected && level.random.nextInt(4) == 0) {
			level.addParticle(ParticleTypes.SMOKE, entity.getX() + level.random.nextGaussian() * 0.3, entity.getEyeY() - 0.4, entity.getZ() + level.random.nextGaussian() * 0.3, 0, 0.03, 0);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		String key = "item.projecthero." + (burning ? "mask_of_doom_burning" : "mask_of_doom") + ".hint";
		tooltip.add(Component.translatable(key).withStyle(burning ? ChatFormatting.GOLD : ChatFormatting.DARK_GREEN));
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return burning;
	}

	/** The hiss of the lava. */
	public static void heat(Level level, net.minecraft.core.BlockPos pos) {
		level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 0.8f);
		level.playSound(null, pos, SoundEvents.ANVIL_USE, net.minecraft.sounds.SoundSource.BLOCKS, 0.4f, 0.7f);
	}
}
