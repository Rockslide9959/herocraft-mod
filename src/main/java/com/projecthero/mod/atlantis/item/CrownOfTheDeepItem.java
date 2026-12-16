package com.projecthero.mod.atlantis.item;

import java.util.List;

import com.projecthero.mod.atlantis.AtlantisMod;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.18.7: the <b>Crown of the Deep</b> -- Charybdis's prize, a coral-and-gold circlet of the last Atlantean kings. Worn on
 * the head (right-click to put it on): in water or rain it gives Conduit Power (breathe, see and dig underwater), and
 * Dolphin's Grace while swimming. No durability, no armour value; a wearable relic. Applied every second by
 * {@link AtlantisMod}'s tick (refreshed, ambient, so the icons don't flicker).
 */
public class CrownOfTheDeepItem extends Item implements Equipable {
	public static final int REFRESH_TICKS = 20;
	public static final int EFFECT_TICKS = 260;

	public CrownOfTheDeepItem(Item.Properties props) {
		super(props);
	}

	@Override
	public EquipmentSlot getEquipmentSlot() {
		return EquipmentSlot.HEAD;
	}

	@Override
	public Holder<SoundEvent> getEquipSound() {
		return SoundEvents.ARMOR_EQUIP_GOLD;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		return swapWithEquipmentSlot(this, level, player, hand);
	}

	/** Called every {@link #REFRESH_TICKS} for each player: the crown's gifts if they wear it. Returns whether it did anything. */
	public static boolean tickWearer(ServerPlayer p) {
		if (!(p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof CrownOfTheDeepItem)) {
			return false;
		}
		if (!p.isInWaterOrRain()) {
			return false;
		}
		p.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, EFFECT_TICKS, 0, true, true, true));
		if (p.isSwimming() || p.isUnderWater()) {
			p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, true, true));
		}
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.crown_of_the_deep.desc").withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("item.projecthero.crown_of_the_deep.desc2").withStyle(ChatFormatting.GRAY));
	}
}
