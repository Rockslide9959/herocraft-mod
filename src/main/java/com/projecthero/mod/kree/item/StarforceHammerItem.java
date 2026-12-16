package com.projecthero.mod.kree.item;

import java.util.List;

import com.projecthero.mod.kree.KreeShip;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.7: the <b>Starforce Warhammer</b>, the Kree commander's energy hammer -- the warship's reward (the commander always
 * drops it). A heavy netherite-grade weapon ({@link #DAMAGE_BONUS} over netherite, slow swing). Use it (right-click) on the
 * ground for a <b>Starforce Slam</b>: a green-gold shockwave, {@link #SLAM_DAMAGE} and a throw to everything within
 * {@link #SLAM_RADIUS} (not you, not your pets), then {@link #COOLDOWN} ticks before the next. Costs durability per slam.
 */
public class StarforceHammerItem extends SwordItem {
	public static final int DAMAGE_BONUS = 6;
	public static final float SPEED = -3.0f;
	public static final float SLAM_DAMAGE = 9.0f;
	public static final double SLAM_RADIUS = 4.5;
	public static final int COOLDOWN = 160;
	private static final DustParticleOptions GLOW = new DustParticleOptions(new Vector3f(0.55f, 1.0f, 0.4f), 1.6f);

	public StarforceHammerItem(Tier tier, Properties props) {
		super(tier, props);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(this)) {
			return InteractionResultHolder.pass(stack);
		}
		if (level instanceof ServerLevel server) {
			slam(server, player);
			player.getCooldowns().addCooldown(this, COOLDOWN);
			stack.hurtAndBreak(4, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		}
		player.swing(hand, true);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
	}

	/** The slam itself (tests too). Returns how many were struck. */
	public static int slam(ServerLevel level, Player player) {
		Vec3 c = player.position();
		level.playSound(null, c.x, c.y, c.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.4f, 0.8f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0f, 1.6f);
		for (int i = 0; i < 48; i++) {
			double a = i / 48.0 * Math.PI * 2;
			level.sendParticles(GLOW, c.x + Math.cos(a) * SLAM_RADIUS * 0.8, c.y + 0.2, c.z + Math.sin(a) * SLAM_RADIUS * 0.8, 1, 0.1, 0.05, 0.1, 0.0);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.2, c.z, 1, 0, 0, 0, 0);
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SLAM_RADIUS, 1.5, SLAM_RADIUS),
				e -> e != player && e.isAlive() && !(e instanceof OwnableEntity o && player.getUUID().equals(o.getOwnerUUID())))) {
			if (e.distanceToSqr(player) > SLAM_RADIUS * SLAM_RADIUS) {
				continue;
			}
			if (e.hurt(level.damageSources().playerAttack(player), SLAM_DAMAGE)) {
				n++;
			}
			Vec3 push = e.position().subtract(c).multiply(1, 0, 1);
			push = push.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : push.normalize();
			e.push(push.x * 1.1, 0.5, push.z * 1.1);
			e.hurtMarked = true;
		}
		return n;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.starforce_hammer.hint").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("item.projecthero.starforce_hammer.slam", (int) SLAM_DAMAGE, COOLDOWN / 20).withStyle(s -> s.withColor(KreeShip.COLOUR)));
	}
}
