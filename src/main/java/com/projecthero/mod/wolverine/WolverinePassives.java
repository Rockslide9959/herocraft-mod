package com.projecthero.mod.wolverine;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.wolverine.data.WolverineState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The passive half of being Wolverine: standing stat modifiers (unique fixed ids, idempotent, removed
 * cleanly with the power), the healing factor (Super Regeneration's base heal scaled by health tier),
 * the emergency heal, and the timed Rage / Dash expiry. Every number lives in {@link WolverineConfig}.
 */
public final class WolverinePassives {
	private static final ResourceLocation SPEED = ProjectHeroMod.id("wolverine_speed");
	private static final ResourceLocation RAGE_SPEED = ProjectHeroMod.id("wolverine_rage_speed");
	private static final ResourceLocation JUMP = ProjectHeroMod.id("wolverine_jump");
	private static final ResourceLocation ATTACK = com.projecthero.mod.combat.MeleeBonus.register(ProjectHeroMod.id("wolverine_attack"));
	private static final ResourceLocation CLAW_ATTACK = ProjectHeroMod.id("wolverine_claw_attack");
	private static final ResourceLocation RAGE_ATTACK = com.projecthero.mod.combat.MeleeBonus.register(ProjectHeroMod.id("wolverine_rage_attack"));
	private static final ResourceLocation KNOCKBACK = ProjectHeroMod.id("wolverine_knockback");
	private static final ResourceLocation BURST_KNOCKBACK = ProjectHeroMod.id("wolverine_burst_knockback");
	private static final ResourceLocation MINING = ProjectHeroMod.id("wolverine_mining");
	private static final ResourceLocation CLAW_MINING = ProjectHeroMod.id("wolverine_claw_mining");

	private WolverinePassives() {
	}

	// ---------------- per-tick upkeep ----------------

	public static void tick(ServerPlayer player) {
		WolverineState s = Wolverine.state(player);
		if (!s.hasPower) {
			return;
		}
		long now = player.level().getGameTime();
		expireTimers(player, s, now);
		reconcile(player);

		WolverineFocus.tick(player);
		healingFactor(player);
		tickLegFlesh(player, now);
		tickEmergency(player, now);
		drainRage(player, now);
		clearHands(player);

		if (Wolverine.raging(player) && player.tickCount % 10 == 0 && player.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.ANGRY_VILLAGER, player.getX(), player.getY() + player.getBbHeight() * 0.85,
					player.getZ(), 1, 0.3, 0.2, 0.3, 0.0);
			level.sendParticles(ParticleTypes.CRIMSON_SPORE, player.getX(), player.getY() + player.getBbHeight() * 0.5,
					player.getZ(), 3, 0.35, 0.5, 0.35, 0.0);
		}
	}

	/**
	 * v0.12.16: nothing may be held while the claws are out. Any item in either hand is moved to a free
	 * inventory slot; with no room, the claws retract instead (so nothing is ever dropped or lost).
	 */
	private static void clearHands(ServerPlayer player) {
		if (!Wolverine.clawsOut(player)) {
			return;
		}
		net.minecraft.world.item.ItemStack main = player.getMainHandItem();
		net.minecraft.world.item.ItemStack off = player.getOffhandItem();
		if (main.isEmpty() && off.isEmpty()) {
			return;
		}
		boolean stowedAll = true;
		if (!main.isEmpty()) {
			int free = player.getInventory().getFreeSlot();
			if (free >= 0) {
				player.getInventory().setItem(free, main.copy());
				player.getInventory().setItem(player.getInventory().selected, net.minecraft.world.item.ItemStack.EMPTY);
			} else {
				stowedAll = false;
			}
		}
		if (!off.isEmpty()) {
			int free = player.getInventory().getFreeSlot();
			if (free >= 0) {
				player.getInventory().setItem(free, off.copy());
				player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, net.minecraft.world.item.ItemStack.EMPTY);
			} else {
				stowedAll = false;
			}
		}
		if (!stowedAll) {
			Wolverine.setClaws(player, false);
			player.displayClientMessage(Component.translatable("message.projecthero.wolverine.hands_full")
					.withStyle(ChatFormatting.GRAY), true);
		} else {
			player.displayClientMessage(Component.translatable("message.projecthero.wolverine.claws_no_items")
					.withStyle(ChatFormatting.GRAY), true);
		}
	}

	/** The Rage bar bleeds off slowly once he has gone {@code RAGE_DRAIN_DELAY_TICKS} without a hit either way. */
	private static void drainRage(ServerPlayer player, long now) {
		WolverineState s = Wolverine.state(player);
		if (s.rageMeter <= 0.0f || Wolverine.raging(player)
				|| now - s.lastCombatAt < WolverineConfig.RAGE_DRAIN_DELAY_TICKS) {
			return;
		}
		// saved once a second -- the HUD does not need per-tick precision
		if (player.tickCount % 20 != 0) {
			return;
		}
		WolverineState c = s.copy();
		c.rageMeter = Math.max(0.0f, s.rageMeter - WolverineConfig.RAGE_DRAIN_PER_TICK * 20);
		Wolverine.save(player, c);
	}

	private static void expireTimers(ServerPlayer player, WolverineState s, long now) {
		boolean rageEnded = s.rageUntil != 0L && now >= s.rageUntil;
		boolean dashEnded = s.dashUntil != 0L && now >= s.dashUntil;
		boolean healEnded = s.emergencyHealUntil != 0L && now >= s.emergencyHealUntil;
		if (!rageEnded && !dashEnded && !healEnded) {
			return;
		}
		WolverineState c = s.copy();
		if (rageEnded) {
			c.rageUntil = 0L;
			player.displayClientMessage(Component.translatable("message.projecthero.wolverine.rage_ended")
					.withStyle(ChatFormatting.GRAY), true);
		}
		if (dashEnded) {
			c.dashUntil = 0L;
		}
		if (healEnded) {
			c.emergencyHealUntil = 0L; // v0.15.18: no longer written (the surge follows skinRecovery); only clears old saves
		}
		Wolverine.save(player, c);
	}

	/** v0.12.43: Slowness VI is kept on him for the 20 s after a survived lethal fall (re-applied because his debuff-halving would shorten it). */
	private static void tickLegFlesh(ServerPlayer player, long now) {
		WolverineState s = Wolverine.state(player);
		if (s.legFleshStartedAt > 0L && now < s.legFleshStartedAt + WolverineConfig.FALL_SLOW_TICKS && player.tickCount % 5 == 0) {
			player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, WolverineConfig.FALL_SLOW_AMPLIFIER, true, false, false));
		}
	}

	// ---------------- healing factor ----------------

	/**
	 * 1.5 HP every 5 ticks (6 HP/s), every HP paid from the Healing Factor pool; with the pool at 0 there is no healing. The pool refills
	 * once he has gone 5 s without taking damage. v0.18.2: an open wound doubles the price until it has closed, under a quarter of the pool
	 * he heals at half speed, and {@link WolverineFocus Focus} heals three times as fast at twice the price.
	 */
	private static void healingFactor(ServerPlayer player) {
		if (player.getAbilities().instabuild || Wolverine.inChamber(player)) {
			return;
		}
		WolverineState s = Wolverine.state(player);
		long now = player.level().getGameTime();
		float pool = s.healPool;
		int wound = s.revamp.woundTicks();
		if (player.tickCount % WolverineConfig.REGEN_INTERVAL_TICKS == 0 && pool > 0.0f) {
			float price = healPrice(s);
			if (player.getHealth() < player.getMaxHealth()) {
				float before = player.getHealth();
				player.heal(Math.min(healStep(s), pool / price));
				float healed = Math.max(0.0f, player.getHealth() - before);
				pool = Math.max(0.0f, pool - healed * price);
				WolverineHealSounds.onHealed(player, healed); // v0.17.3: throttled knitting crackle / burn sizzle
			}
			if (wound > 0) {
				wound = Math.max(0, wound - WolverineConfig.REGEN_INTERVAL_TICKS * (s.revamp.focusing() ? WolverineConfig.FOCUS_SPEED : 1));
			}
		}
		if (player.tickCount % 10 == 0 && pool < WolverineConfig.HEAL_POOL_MAX
				&& now - s.lastHurtAt >= WolverineConfig.HEAL_POOL_REGEN_DELAY_TICKS) {
			pool = Math.min(WolverineConfig.HEAL_POOL_MAX, pool + WolverineConfig.HEAL_POOL_REGEN_PER_SECOND * 10 / 20.0f);
		}
		if (pool != s.healPool || wound != s.revamp.woundTicks()) {
			WolverineState c = s.copy();
			c.healPool = pool;
			c.revamp = c.revamp.wound(wound, s.revamp.woundSpot());
			Wolverine.save(player, c);
		}
	}

	/** Under a quarter of the pool: he heals at half speed. */
	public static boolean lowPool(WolverineState s) {
		return s.healPool < WolverineConfig.HEAL_POOL_MAX * WolverineConfig.LOW_POOL_FRACTION;
	}

	/** HP restored every {@code REGEN_INTERVAL_TICKS} right now. */
	public static float healStep(WolverineState s) {
		return WolverineConfig.REGEN_HP * (lowPool(s) ? WolverineConfig.LOW_POOL_HEAL_FACTOR : 1.0f)
				* (s.revamp.focusing() ? WolverineConfig.FOCUS_SPEED : 1);
	}

	/** Healing Factor paid for each HP right now. */
	public static float healPrice(WolverineState s) {
		return (s.revamp.woundTicks() > 0 ? WolverineConfig.WOUND_COST_FACTOR : 1.0f) * (s.revamp.focusing() ? WolverineConfig.FOCUS_COST_FACTOR : 1.0f);
	}

	/** One hit took a quarter of his health or more: a wound opens (a bigger one over an old one starts its closing again). */
	public static void openWound(ServerPlayer player) {
		Wolverine.revamp(player, r -> r.wound(WolverineConfig.WOUND_TICKS, player.getRandom().nextInt(4)));
		if (player.level() instanceof ServerLevel level) {
			bloodBurst(level, player, 24, 10);
		}
	}

	// ---------------- emergency heal ----------------

	/** v0.18.2: what the next Death Surge costs: 80, plus 40 for each one since his skin was last whole. */
	public static float surgeCost(WolverineState s) {
		return WolverineConfig.SURGE_HEAL_POOL_COST + WolverineConfig.SURGE_COST_STEP * (s.skinRecovery < 1.0f ? s.revamp.surgeChain() : 0);
	}

	/** v0.15.18: whether a Death Surge could fire right now -- he needs {@link #surgeCost} Healing Factor. */
	public static boolean surgeAffordable(WolverineState s) {
		return s != null && s.hasPower && s.healPool >= surgeCost(s);
	}

	/**
	 * The Death Surge, fired by a lethal hit (see {@link WolverineDamage}). v0.15.18: no cooldown or one-use limit -- it fires on
	 * every lethal hit, but each one drains {@link #surgeCost} Healing Factor, and with less than that in the pool it
	 * does not fire (he dies). A surge during the recovery from the last one starts the raw-flesh state over.
	 *
	 * @return true if the resurrection started now
	 */
	public static boolean tryEmergency(ServerPlayer player) {
		WolverineState s = Wolverine.state(player);
		long now = player.level().getGameTime();
		if (!surgeAffordable(s)) {
			return false;
		}
		WolverineState c = s.copy();
		c.healPool = Math.max(0.0f, s.healPool - surgeCost(s));
		c.revamp = c.revamp.chain((s.skinRecovery < 1.0f ? s.revamp.surgeChain() : 0) + 1).wound(0, 0).focus(false);
		c.emergencyHealUntil = 0L;
		c.emergencyReadyAt = 0L;
		c.fleshStartedAt = now;
		c.skinRecovery = 0.0f; // raw flesh; it only grows back at full HP
		Wolverine.save(player, c);
		if (player.level() instanceof ServerLevel level) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WOLF_GROWL,
					SoundSource.PLAYERS, 0.8f, 1.3f);
			bloodBurst(level, player, 260, 140);
		}
		WolverineHealSounds.surge(player); // v0.17.3: the whole body knitting back
		player.displayClientMessage(Component.translatable("message.projecthero.wolverine.emergency")
				.withStyle(ChatFormatting.RED), true);
		return true;
	}

	private static final net.minecraft.core.particles.DustParticleOptions BLOOD =
			new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.65f, 0.0f, 0.02f), 1.8f);

	/** A spray of red: dust plus shattering redstone-block chips around his whole body. */
	private static void bloodBurst(ServerLevel level, ServerPlayer player, int dust, int chips) {
		double y = player.getY() + player.getBbHeight() * 0.55;
		level.sendParticles(BLOOD, player.getX(), y, player.getZ(), dust, 0.6, 0.8, 0.6, 0.15);
		level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
				net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState()),
				player.getX(), y, player.getZ(), chips, 0.5, 0.7, 0.5, 0.25);
	}

	/** Skin recovery advances in steps of this many ticks (and the state is only re-synced that often). */
	private static final int SKIN_STEP_TICKS = 5;

	/**
	 * v0.15.18: the Death Surge recovery. The skin only grows back while he is at full health ({@code SKIN_RECOVERY_TICKS} of full
	 * HP in total; below full HP it pauses, it never resets). Until it is {@code SURGE_DEBUFF_UNTIL} (50%) back he keeps Slowness
	 * III, Blindness and Weakness I -- re-applied every quarter second, so neither his debuff-halving nor milk can clear them early
	 * -- and they come off the moment it reaches 50%. The bleed still runs for the first {@code EMERGENCY_BLEED_TICKS}.
	 */
	private static void tickEmergency(ServerPlayer player, long now) {
		WolverineState s = Wolverine.state(player);
		if (s.skinRecovery >= 1.0f || player.isDeadOrDying()) {
			return;
		}
		boolean debuffed = s.skinRecovery < WolverineConfig.SURGE_DEBUFF_UNTIL;
		if (player.tickCount % SKIN_STEP_TICKS != 0) {
			return;
		}
		if (debuffed && player.level() instanceof ServerLevel level && s.fleshStartedAt > 0L && now >= s.fleshStartedAt
				&& now < s.fleshStartedAt + WolverineConfig.EMERGENCY_BLEED_TICKS) {
			bloodBurst(level, player, 14, 6); // keeps bleeding through the first part of the surge
		}
		float progress = s.skinRecovery;
		// v0.18.2: growing skin costs 2 Healing Factor a second (free in creative); with the pool empty it waits for the refill, which runs alongside
		boolean free = player.getAbilities().instabuild;
		boolean focus = s.revamp.focusing();
		int step = SKIN_STEP_TICKS * (focus ? WolverineConfig.FOCUS_SPEED : 1);
		float price = free ? 0.0f : WolverineConfig.SKIN_POOL_PER_SECOND * step / 20.0f * (focus ? WolverineConfig.FOCUS_COST_FACTOR : 1.0f);
		float pool = s.healPool;
		if (player.getHealth() >= player.getMaxHealth() && pool >= price && !Wolverine.inChamber(player)) {
			pool -= price;
			// counted in whole ticks so 50% and 100% are hit exactly (no float drift)
			int done = Math.round(Math.max(0.0f, progress) * WolverineConfig.SKIN_RECOVERY_TICKS) + step;
			progress = Math.min(1.0f, done / (float) WolverineConfig.SKIN_RECOVERY_TICKS);
		}
		if (progress < WolverineConfig.SURGE_DEBUFF_UNTIL) {
			player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2, true, false, false));
			player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20, 0, true, false, false));
			player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20, 0, true, false, false));
		} else if (debuffed) {
			player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
			player.removeEffect(MobEffects.BLINDNESS);
			player.removeEffect(MobEffects.WEAKNESS);
		}
		if (progress != s.skinRecovery) {
			WolverineState c = s.copy();
			c.skinRecovery = progress;
			c.healPool = pool;
			if (progress >= 1.0f) {
				c.revamp = c.revamp.chain(0); // whole again: the next surge is back to its first price
			}
			Wolverine.save(player, c);
		}
	}

	// ---------------- attribute modifiers ----------------

	/** Bring every modifier in line with the state. Idempotent; safe to call any time. */
	public static void reconcile(ServerPlayer player) {
		boolean power = Wolverine.hasPower(player);
		boolean claws = power && Wolverine.clawsOut(player);
		boolean unarmedClaws = claws && player.getMainHandItem().isEmpty();
		boolean rage = power && Wolverine.raging(player);
		boolean dash = power && Wolverine.dashing(player);

		set(player, Attributes.MOVEMENT_SPEED, SPEED, WolverineConfig.SPEED_BONUS,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE, false);
		set(player, Attributes.MOVEMENT_SPEED, RAGE_SPEED, WolverineConfig.RAGE_SPEED_BONUS,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE, rage);
		set(player, Attributes.JUMP_STRENGTH, JUMP, WolverineConfig.JUMP_BONUS,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE, power);
		set(player, Attributes.ATTACK_DAMAGE, ATTACK, WolverineConfig.MELEE_BONUS_DAMAGE,
				AttributeModifier.Operation.ADD_VALUE, power);
		set(player, Attributes.ATTACK_DAMAGE, CLAW_ATTACK, Wolverine.adamantium(player) ? WolverineConfig.CLAW_MELEE_BONUS : WolverineConfig.BONE_CLAW_MELEE_BONUS,
				AttributeModifier.Operation.ADD_VALUE, unarmedClaws);
		set(player, Attributes.ATTACK_DAMAGE, RAGE_ATTACK, WolverineConfig.RAGE_DAMAGE_BONUS,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, rage);
		set(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK, WolverineConfig.KNOCKBACK_RESISTANCE,
				AttributeModifier.Operation.ADD_VALUE, power);
		set(player, Attributes.KNOCKBACK_RESISTANCE, BURST_KNOCKBACK, WolverineConfig.KNOCKBACK_RESISTANCE_BONUS,
				AttributeModifier.Operation.ADD_VALUE, rage || dash);
		set(player, Attributes.BLOCK_BREAK_SPEED, MINING, WolverineConfig.STRENGTH_MINING_BONUS,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE, power);
		set(player, Attributes.BLOCK_BREAK_SPEED, CLAW_MINING, WolverineConfig.CLAW_MINING_BONUS,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE, claws);
	}

	private static void set(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount,
			AttributeModifier.Operation op, boolean wanted) {
		AttributeInstance inst = player.getAttribute(attribute);
		if (inst == null) {
			return;
		}
		AttributeModifier current = inst.getModifier(id);
		if (wanted) {
			if (current == null || current.amount() != amount || current.operation() != op) {
				inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
			}
		} else if (current != null) {
			inst.removeModifier(id);
		}
	}
}
