package com.projecthero.mod.adamwarlock;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.adamwarlock.data.AdamWarlockState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.18.2 Adam Warlock: how you become him. The <b>Sovereign Birthing Pod</b> (the golden pod the Sovereign grew him in) is crafted:
 * Gold Block / Emerald / Gold Block, Echo Shard / Nether Star / Echo Shard, Gold Block / Emerald / Gold Block. Right-click it: you are
 * sealed in the golden cocoon for 5 s and come out as Adam Warlock, the Soul Gem on your brow. The pod is used up.
 */
public final class AdamWarlockPod {
	public static Item POD;

	private AdamWarlockPod() {
	}

	public static void initialize() {
		if (POD != null) {
			return;
		}
		POD = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("sovereign_birthing_pod"),
				new PodItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
		com.projecthero.mod.adamwarlock.item.AdamWarlockSuitItem.register(); // v0.18.7: the cosmetic armour
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(POD);
		com.projecthero.mod.adamwarlock.item.AdamWarlockSuitItem.addToCreativeTab(output); // v0.18.7
	}

	/** {@code player} uses the pod in {@code hand}: the power, the cocoon. False (pod kept) if refused. Public for the tests. */
	public static boolean use(ServerPlayer player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (POD == null || !stack.is(POD)) {
			return false;
		}
		if (AdamWarlock.hasPower(player)) {
			player.displayClientMessage(Component.translatable("message.projecthero.adam_warlock.already").withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		if (!AdamWarlock.grant(player)) {
			return false;
		}
		if (!player.getAbilities().instabuild) {
			stack.shrink(1);
		}
		AdamWarlock.startCocoon(player, AdamWarlockState.COCOON_BIRTH, AdamWarlockConfig.BIRTH_TICKS);
		return true;
	}

	public static class PodItem extends Item {
		public PodItem(Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (level.isClientSide()) {
				return InteractionResultHolder.success(stack);
			}
			return AdamWarlockPod.use((ServerPlayer) player, hand) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
			tooltip.add(Component.translatable("item.projecthero.sovereign_birthing_pod.tip").withStyle(ChatFormatting.GOLD));
			tooltip.add(Component.translatable("item.projecthero.sovereign_birthing_pod.tip2").withStyle(ChatFormatting.GRAY));
		}

		@Override
		public boolean isFoil(ItemStack stack) {
			return true;
		}
	}
}
