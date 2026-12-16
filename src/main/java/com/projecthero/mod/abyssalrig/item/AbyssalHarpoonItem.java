package com.projecthero.mod.abyssalrig.item;

import java.util.List;

import org.joml.Vector3f;


import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Abyssal Research Rig reward: <b>Benthos's Harpoon Launcher</b> -- the mech's own harpoon arm, cut down to a
 * hand-held launcher. Right-click fires a cabled harpoon up to {@link #RANGE} blocks along your look:
 * <ul>
 * <li>into a creature: {@link #DAMAGE} and it is reeled to you (a boss only takes the hit);</li>
 * <li>into a block: you are hauled to it ({@link #MAX_PULL} b/t at most), fall forgiven, a moment of Slow Falling.</li>
 * </ul>
 * {@link #COOLDOWN} ticks between shots (half that under water, where it was built to work). No durability.
 */
public class AbyssalHarpoonItem extends Item {
	public static final double RANGE = 28.0;
	public static final float DAMAGE = 7.0f;
	public static final double MAX_PULL = 2.0;
	public static final int COOLDOWN = 60;
	/** Anything this tough is too heavy to reel in. */
	public static final float BOSS_HEALTH = 300.0f;
	private static final DustParticleOptions CABLE = new DustParticleOptions(new Vector3f(0.75f, 0.8f, 0.85f), 0.7f);

	public AbyssalHarpoonItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) {
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
		}
		fire(server, sp);
		player.getCooldowns().addCooldown(this, player.isInWater() ? COOLDOWN / 2 : COOLDOWN);
		return InteractionResultHolder.success(stack);
	}

	/** One shot. Returns what happened: 2 = reeled a creature, 1 = hauled to a block, 0 = missed. */
	public static int fire(ServerLevel level, ServerPlayer player) {
		Vec3 from = player.getEyePosition();
		Vec3 dir = player.getLookAngle();
		Vec3 to = from.add(dir.scale(RANGE));
		BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
		LivingEntity best = null;
		double bestD = Double.MAX_VALUE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.0),
				e -> e != player && e.isAlive() && !e.isSpectator())) {
			if (e.getBoundingBox().inflate(0.3).clip(from, end).isPresent()) {
				double d = e.distanceToSqr(from);
				if (d < bestD) {
					bestD = d;
					best = e;
				}
			}
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0f, 0.6f);
		Vec3 hitAt = best != null ? best.position().add(0, best.getBbHeight() * 0.5, 0) : end;
		Vec3 d = hitAt.subtract(from);
		double len = d.length();
		for (double s = 0.8; s < len; s += 0.6) {
			Vec3 p = from.add(d.scale(s / len));
			level.sendParticles(CABLE, p.x, p.y - 0.2, p.z, 1, 0, 0, 0, 0);
		}
		if (best != null) {
			best.hurt(level.damageSources().playerAttack(player), DAMAGE);
			level.playSound(null, best.getX(), best.getY(), best.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0f, 0.8f);
			if (best.getMaxHealth() < BOSS_HEALTH) { // bosses only take the hit
				Vec3 pull = player.position().subtract(best.position());
				double dist = pull.length();
				if (dist > 2.0) {
					Vec3 v = pull.normalize().scale(Math.min(1.6, 0.4 + dist * 0.1));
					best.setDeltaMovement(v.x, Math.max(0.25, v.y + 0.2), v.z);
					best.hurtMarked = true;
				}
			}
			return 2;
		}
		if (wall.getType() == HitResult.Type.MISS) {
			return 0;
		}
		Vec3 pull = end.subtract(player.position());
		double dist = pull.length();
		Vec3 v = pull.normalize().scale(Math.min(MAX_PULL, 0.7 + dist * 0.09));
		player.setDeltaMovement(v.x, v.y + 0.25, v.z);
		player.hurtMarked = true;
		player.fallDistance = 0;
		player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false, true));
		level.playSound(null, end.x, end.y, end.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1.0f, 0.9f);
		return 1;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.abyssal_harpoon.tooltip").withStyle(ChatFormatting.GRAY));
	}
}
