package com.projecthero.mod.shangchi.item;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.shangchi.ShangChi;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** v0.18.11 Shang-Chi: the <b>Ten Rings</b>, off anyone's arms. They answer only someone who knows the kung fu already ({@link ShangChi#giveRings}). */
public class TenRingsItem extends Item {
	public static final Item TEN_RINGS = Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id("ten_rings")),
			new TenRingsItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

	private TenRingsItem(Properties properties) {
		super(properties);
	}

	public static void initialize() {
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer p)) {
			return InteractionResultHolder.sidedSuccess(stack, true);
		}
		if (!ShangChi.giveRings(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.shang_chi." + (ShangChi.hasPower(p) ? "already" : "not_ready")).withStyle(ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(stack);
		}
		stack.consume(1, p);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.ten_rings.hint").withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("item.projecthero.ten_rings.hint2").withStyle(ChatFormatting.GRAY));
	}
}
