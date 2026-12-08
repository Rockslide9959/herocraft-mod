package com.projecthero.mod.space.mars.fighters;

import java.util.List;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.space.SpaceItems;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Mars: Kharak's Shield: blocks like a shield (axes don't knock it aside), and sneak + right-click charges into whoever is ahead. */
final class ArenaShield extends ShieldItem {
	static final int COOLDOWN = 100;

	ArenaShield() {
		super(new Item.Properties().rarity(Rarity.EPIC).fireResistant().durability(1900).attributes(ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 6, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -2.6, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(com.projecthero.mod.ProjectHeroMod.id("arena_shield"), 0.2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HAND)
				.build()));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!player.isSecondaryUseActive() || player.isPassenger()) {
			return super.use(level, player, hand);
		}
		ItemStack stack = player.getItemInHand(hand);
		player.getCooldowns().addCooldown(this, COOLDOWN);
		Vec3 f = Vec3.directionFromRotation(0, player.getYRot());
		player.setDeltaMovement(f.x * 1.3, 0.15, f.z * 1.3);
		if (player instanceof ServerPlayer p) {
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.2f, 0.6f);
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.PLAYERS, 1.5f, 0.7f);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(f.scale(4.5)).inflate(0.7, 0.3, 0.7), e -> e != p && HeroTargets.canHarm(p, e))) {
				if (e.hurt(p.damageSources().playerAttack(p), Math.max(8, GladiatorGear.power(p, 1)))) {
					GladiatorGear.shove(e, f.x * 1.2, 0.4, f.z * 1.2);
					e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80), p);
				}
			}
			stack.hurtAndBreak(2, p, LivingEntity.getSlotForHand(hand));
		}
		player.swing(hand);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public int getEnchantmentValue() {
		return 16;
	}

	@Override
	public boolean isValidRepairItem(ItemStack shield, ItemStack with) {
		return with.is(SpaceItems.CRIMSONITE_INGOT);
	}

	@Override
	public String getDescriptionId(ItemStack stack) {
		return getDescriptionId();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
	}
}
