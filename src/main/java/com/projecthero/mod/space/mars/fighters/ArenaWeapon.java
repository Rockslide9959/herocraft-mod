package com.projecthero.mod.space.mars.fighters;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.gear.SpaceGear;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Mars: Kharak's Cleaver, Spear and Maul: a right-click move each, on a cooldown. The {@link ArenaShield Shield} blocks instead. */
abstract class ArenaWeapon extends SwordItem {
	ArenaWeapon(float damage, float speed, double reach) {
		super(SpaceGear.STAR_ALLOY_TIER, new Item.Properties().rarity(Rarity.EPIC).fireResistant().attributes(attributes(damage, speed, reach)));
	}

	private static ItemAttributeModifiers attributes(float damage, float speed, double reach) {
		ItemAttributeModifiers.Builder b = ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, damage - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, speed - 4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		if (reach > 0) {
			b.add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(ProjectHeroMod.id("arena_reach"), reach, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
		}
		return b.build();
	}

	/** Its move. */
	abstract void act(ServerPlayer p, ServerLevel level, ItemStack stack);

	abstract int cooldown();

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResultHolder.pass(stack);
		}
		player.getCooldowns().addCooldown(this, cooldown());
		if (player instanceof ServerPlayer p) {
			act(p, p.serverLevel(), stack);
			stack.hurtAndBreak(2, p, EquipmentSlot.MAINHAND);
		}
		player.swing(hand);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public boolean isValidRepairItem(ItemStack weapon, ItemStack with) {
		return with.is(SpaceItems.CRIMSONITE_INGOT);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
	}

	/** Reap: a full turn that cuts everyone within 4 blocks. */
	static final class Cleaver extends ArenaWeapon {
		Cleaver() {
			super(10, 1.5f, 0);
		}

		@Override
		int cooldown() {
			return 120;
		}

		@Override
		void act(ServerPlayer p, ServerLevel level, ItemStack stack) {
			for (int i = 0; i < 10; i++) {
				double a = i * Math.PI / 5;
				level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + Math.cos(a) * 2.6, p.getY() + 0.9, p.getZ() + Math.sin(a) * 2.6, 1, 0, 0, 0, 0);
			}
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.5f, 0.6f);
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.6f, 1.3f);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4, 1.2, 4), e -> e != p && HeroTargets.canHarm(p, e))) {
				Vec3 d = e.position().subtract(p.position()).multiply(1, 0, 1);
				if (d.length() < 4 + e.getBbWidth() / 2 && e.hurt(p.damageSources().playerAttack(p), GladiatorGear.power(p, 1.2))) {
					d = d.normalize();
					GladiatorGear.shove(e, d.x * 0.7, 0.3, d.z * 0.7);
				}
			}
		}
	}

	/** Thrown: goes through whoever it meets and comes back to the hand. The item itself never leaves the inventory. */
	static final class Spear extends ArenaWeapon {
		static final int AWAY = 100;

		Spear() {
			super(9, 1.3f, 1.25);
		}

		@Override
		int cooldown() {
			return AWAY;
		}

		@Override
		void act(ServerPlayer p, ServerLevel level, ItemStack stack) {
			stack.set(GladiatorGear.AWAY, true);
			level.addFreshEntity(new ThrownArenaSpear(p, stack));
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1, 0.8f);
		}

		@Override
		public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
			if (!level.isClientSide && stack.has(GladiatorGear.AWAY) && holder instanceof Player p && !p.getCooldowns().isOnCooldown(this)) {
				stack.remove(GladiatorGear.AWAY);
			}
		}

		@Override
		public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack old, ItemStack now) {
			return false;
		}
	}

	/** Pillarbreaker: slams the ground; everyone standing within 5 blocks is thrown up and slowed. */
	static final class Maul extends ArenaWeapon {
		Maul() {
			super(14, 0.75f, 0.5);
		}

		@Override
		int cooldown() {
			return 180;
		}

		@Override
		void act(ServerPlayer p, ServerLevel level, ItemStack stack) {
			Vec3 at = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(1.6));
			BlockState under = level.getBlockState(p.getBlockPosBelowThatAffectsMyMovement());
			if (!under.isAir()) {
				for (int i = 0; i < 28; i++) {
					double a = i * Math.PI / 14;
					for (double r = 1.5; r < 5; r += 1.6) {
						level.sendParticles(new BlockParticleOption(ParticleTypes.DUST_PILLAR, under), at.x + Math.cos(a) * r, at.y + 0.1, at.z + Math.sin(a) * r, 1, 0.1, 0, 0.1, 0.2);
					}
				}
			}
			level.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.5f, 0.7f);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(7, 1.5, 7), e -> e != p && HeroTargets.canHarm(p, e))) {
				if (e.position().subtract(at).horizontalDistance() < 5 + e.getBbWidth() / 2 && e.hurt(p.damageSources().playerAttack(p), GladiatorGear.power(p, 1))) {
					GladiatorGear.shove(e, 0, 0.75, 0);
					e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2), p);
				}
			}
		}
	}
}
