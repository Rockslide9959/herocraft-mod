package com.projecthero.mod.incursion.battleworld;

import java.util.List;

import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.combat.HeroTargets;

import net.minecraft.ChatFormatting;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: one small power for somebody who has none: a dash, a blast of fire or a shield. Doom's magic, so it only works in his world. */
public final class RuneItem extends Item {
	public static final int DASH = 0, FIRE = 1, SHIELD = 2;
	private static final String[] NAMES = { "dash", "fire", "shield" };
	private static final int[] WAIT = { 60, 50, 400 };
	private final int kind;

	public RuneItem(int kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	/** Somebody without a power of their own. */
	public static boolean powerless(Player who) {
		return !(who instanceof net.minecraft.server.level.ServerPlayer p) || !HeroTiers.hasAnyPower(p) && !com.projecthero.mod.falcon.Falcon.hasPower(p); // only the server knows
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer p) || !(level instanceof ServerLevel s)) {
			return InteractionResultHolder.consume(stack);
		}
		if (!ClosedWorld.open(level.dimension()) || !powerless(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.rune." + (powerless(p) ? "elsewhere" : "power")).withStyle(ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(stack);
		}
		Vec3 look = p.getLookAngle();
		switch (kind) {
			case DASH -> {
				p.setDeltaMovement(look.x * 1.7, Math.max(0.25, look.y * 0.9), look.z * 1.7);
				p.hurtMarked = true;
				p.resetFallDistance();
				DoomFx.forced(s, ParticleTypes.CLOUD, p.position().add(0, 0.6, 0), 14, 0.3, 0.05);
				s.playSound(null, p, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1, 1.5f);
			}
			case FIRE -> {
				Vec3 from = p.getEyePosition(), to = s.clip(new ClipContext(from, from.add(look.scale(26)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
				LivingEntity best = null;
				double near = from.distanceTo(to);
				for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(look.scale(26)).inflate(1), e -> e != p && HeroTargets.canHarm(p, e))) {
					var hit = e.getBoundingBox().inflate(0.4).clip(from, to);
					if (hit.isPresent() && from.distanceTo(hit.get()) < near) {
						near = from.distanceTo(hit.get());
						best = e;
					}
				}
				Vec3 at = from.add(look.scale(near));
				DoomFx.line(s, ParticleTypes.FLAME, from.add(look), at, 0.4);
				DoomFx.forced(s, ParticleTypes.EXPLOSION, at, 2, 0.4, 0);
				s.playSound(null, p, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1, 1);
				Vec3 c = at;
				LivingEntity first = best;
				for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(2.6), e -> e != p && HeroTargets.canHarm(p, e))) {
					if (e == first || e.position().distanceToSqr(c) < 9) {
						e.hurt(p.damageSources().playerAttack(p), e == first ? 14 : 8);
						e.igniteForSeconds(3);
					}
				}
			}
			default -> {
				p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 240, 2));
				p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 160, 0));
				DoomFx.ring(s, DoomFx.GREEN_BIG, p.position().add(0, 1, 0), 1.2, 24);
				s.playSound(null, p, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
			}
		}
		p.getCooldowns().addCooldown(this, WAIT[kind]);
		p.swing(hand, true);
		return InteractionResultHolder.success(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("tooltip.projecthero.rune." + NAMES[kind]).withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("tooltip.projecthero.rune.where").withStyle(ChatFormatting.DARK_GREEN));
	}
}
