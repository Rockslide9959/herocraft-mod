package com.projecthero.mod.hellgate.item;

import java.util.List;

import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.ghostrider.GhostRiderConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * v0.18.7 Hell Gate: <b>Mephisto's Torn Contract</b> (Legendary) -- the Ghost Rider's own contract, torn from the demon lord's
 * keeping. Only a Ghost Rider who wounded Mephisto gets one. Right-click as a Ghost Rider: Hellfire and Vengeance fill to the top
 * and Regeneration II for {@link #REGEN_TICKS}; then it smoulders for {@link #COOLDOWN} ticks (kept on the item, so a relog does
 * not reset it). Anyone else: the ink will not burn for them.
 */
public class TornContractItem extends Item {
	public static final int COOLDOWN = 6000;
	public static final int REGEN_TICKS = 100;
	private static final String READY_AT = "TornReadyAt";

	public TornContractItem(Properties props) {
		super(props);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	public static long readyAt(ItemStack stack) {
		CustomData d = stack.get(DataComponents.CUSTOM_DATA);
		return d == null ? 0L : d.copyTag().getLong(READY_AT);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer sp)) {
			return InteractionResultHolder.success(stack);
		}
		return invoke(sp, stack) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
	}

	/** Burns the contract's power into {@code p}. True if it worked. */
	public static boolean invoke(ServerPlayer p, ItemStack stack) {
		if (!GhostRider.hasPower(p)) {
			p.displayClientMessage(Component.translatable("item.projecthero.torn_contract.not_rider").withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		long now = p.serverLevel().getGameTime();
		long ready = readyAt(stack);
		if (now < ready) {
			p.displayClientMessage(Component.translatable("item.projecthero.torn_contract.smoulder", (ready - now + 19) / 20)
					.withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		GhostRider.setHellfire(p, GhostRiderConfig.HELLFIRE_MAX);
		GhostRider.setVengeance(p, GhostRiderConfig.VENGEANCE_MAX);
		p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGEN_TICKS, 1));
		CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		tag.putLong(READY_AT, now + COOLDOWN);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		p.getCooldowns().addCooldown(stack.getItem(), COOLDOWN);
		p.serverLevel().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX(), p.getY() + 1.0, p.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
		p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0f, 0.5f);
		p.displayClientMessage(Component.translatable("item.projecthero.torn_contract.burned").withStyle(ChatFormatting.AQUA), true);
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.torn_contract.tooltip").withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("item.projecthero.torn_contract.tooltip2").withStyle(ChatFormatting.GRAY));
	}
}
