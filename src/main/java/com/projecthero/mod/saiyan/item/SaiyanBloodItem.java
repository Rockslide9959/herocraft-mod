package com.projecthero.mod.saiyan.item;

import java.util.List;

import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.trial.VegetaTrial;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * v0.17.3: Saiyan Blood, the crafted way to the Saiyan power. v0.18.7 (user): drinking it no longer makes a Saiyan at once. With the
 * bottle at the lips ({@link #TRIAL_AT} ticks into the drink) Vegeta appears, takes it and makes them prove themselves
 * ({@link VegetaTrial}); only a won trial gives the drink back and grants the power ({@link #drink}). Already a Saiyan: refused, as
 * before, and no trial. No safe spot for the trial (mid-air, in water or lava, no room): refused with a message and the bottle kept.
 * The recipe is {@link SaiyanBloodRecipe}.
 */
public class SaiyanBloodItem extends Item {
	private static final int DRINK_TICKS = 32;
	/** v0.18.7: how far into the drink Vegeta stops it (the bottle is at the lips by then, first and third person). */
	public static final int TRIAL_AT = 12;

	public SaiyanBloodItem(Properties properties) {
		super(properties.stacksTo(16));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (Saiyan.hasPower(player)) {
			if (!level.isClientSide()) {
				player.displayClientMessage(Component.translatable("message.projecthero.saiyan.already").withStyle(ChatFormatting.GRAY), true);
			}
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		if (player instanceof ServerPlayer sp && com.projecthero.mod.hero.UniquePowers.refuse(sp, Saiyan.KEY)) {
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		if (VegetaTrial.findSpot(player) == null) { // both sides, so the client doesn't start a drink the server refuses
			if (!level.isClientSide()) {
				player.displayClientMessage(Component.translatable("message.projecthero.vegeta.unsafe").withStyle(ChatFormatting.GOLD), true);
			}
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		if (player instanceof ServerPlayer sp && VegetaTrial.active(sp)) {
			sp.displayClientMessage(Component.translatable("message.projecthero.vegeta.busy").withStyle(ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		return ItemUtils.startUsingInstantly(level, player, hand);
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
		if (level.isClientSide() || !(entity instanceof ServerPlayer p) || getUseDuration(stack, entity) - remaining != TRIAL_AT) {
			return;
		}
		if (Saiyan.hasPower(p) || VegetaTrial.begin(p, p.getUsedItemHand()) != VegetaTrial.Result.STARTED) {
			p.stopUsingItem(); // refused: the bottle stays
		}
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		return stack; // v0.18.7: never reached in play (Vegeta stops the drink); the trial's win drinks it (drink)
	}

	/**
	 * v0.18.7: the drink after a won trial (the bottle was his and came back): the power the normal way ({@link Saiyan#grant}: the one
	 * Primary rule, the Guidebook unlock), and the empty glass bottle. If the grant is refused (someone else holds the power), the
	 * Saiyan Blood itself comes back instead. True = granted.
	 */
	public static boolean drink(ServerPlayer player) {
		boolean granted = !Saiyan.hasPower(player) && Saiyan.grant(player);
		ItemStack back = granted ? new ItemStack(Items.GLASS_BOTTLE) : new ItemStack(SaiyanItems.SAIYAN_BLOOD);
		if (granted && player.getAbilities().instabuild) {
			return true;
		}
		if (!player.getInventory().add(back)) {
			player.drop(back, false);
		}
		return granted;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return DRINK_TICKS;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.DRINK;
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.saiyan_blood.desc1").withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("item.projecthero.saiyan_blood.desc3").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.saiyan_blood.desc2").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
	}
}
