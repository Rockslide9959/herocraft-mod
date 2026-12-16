package com.projecthero.mod.prison.item;

import java.util.List;

import com.projecthero.mod.prison.PrisonAllies;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Supervillain Prison artifact: the <b>Shock Baton</b> -- the Warden's own stun baton, from Subject Zero and the
 * evidence vault. 8 attack damage; every hit stuns (Slowness II + Weakness, 2 s) with a crackle. Use: <b>Riot Pulse</b> --
 * every hostile within {@link #PULSE_RADIUS} is thrown back, zapped ({@link #PULSE_DAMAGE}) and stunned; {@link #COOLDOWN}
 * ticks cooldown. 1200 uses.
 */
public class RiotBatonItem extends Item {
	public static final double PULSE_RADIUS = 4.0;
	public static final float PULSE_DAMAGE = 5.0f;
	public static final int COOLDOWN = 160;

	public RiotBatonItem(Properties props) {
		super(props.durability(1200).attributes(ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 7.0, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -2.2, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.build()));
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		stun(target);
		if (attacker.level() instanceof ServerLevel server) {
			server.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 10, 0.3, 0.3, 0.3, 0.2);
			server.playSound(null, target.blockPosition(), SoundEvents.BEEHIVE_WORK, SoundSource.PLAYERS, 0.8f, 2.0f);
		}
		return true;
	}

	@Override
	public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		stack.hurtAndBreak(1, attacker, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
	}

	private static void stun(LivingEntity e) {
		e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
		e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel server) {
			pulse(server, player);
			player.getCooldowns().addCooldown(this, COOLDOWN);
			stack.hurtAndBreak(4, player, LivingEntity.getSlotForHand(hand));
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
	}

	/** The Riot Pulse. Returns how many were hit (test hook). */
	public static int pulse(ServerLevel level, Player player) {
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(PULSE_RADIUS),
				e -> e != player && e.isAlive() && e.distanceTo(player) <= PULSE_RADIUS + 0.5 && (e instanceof net.minecraft.world.entity.monster.Enemy
						|| PrisonAllies.isPrisoner(e)))) {
			e.hurt(level.damageSources().playerAttack(player), PULSE_DAMAGE);
			stun(e);
			Vec3 push = e.position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(1.2);
			e.push(push.x, 0.35, push.z);
			e.hurtMarked = true;
			n++;
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1, player.getZ(), 60, PULSE_RADIUS * 0.5, 0.5, PULSE_RADIUS * 0.5, 0.3);
		level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.5f, 1.8f);
		return n;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.shock_baton.hit").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("item.projecthero.shock_baton.use").withStyle(ChatFormatting.GRAY));
	}
}
