package com.projecthero.mod.incursion.other;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.spider.SpiderMan;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: what his things do by themselves. The four arms: stab whoever attacks from close by, now and then stop a blow from behind, and take
 * the end off a fall. The whole suit on somebody with the Spider-Man power: three Spider-Bots that hunt what they fight.
 */
public final class SuperiorGear {
	/** What the arms are doing: 0 not worn, 1 worn and folded away, 2 out; from 3 on: out, and {@code value - 3} is the entity id they strike at. */
	public static final AttachmentType<Integer> ARMS = AttachmentRegistry.create(ProjectHeroMod.id("superior_arms"), b -> b.initializer(() -> 0).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
	/** They have had his suit and his arms. */
	public static final AttachmentType<Boolean> REWARDED = AttachmentRegistry.create(ProjectHeroMod.id("superior_rewarded"), b -> b.persistent(Codec.BOOL).copyOnDeath().initializer(() -> false));
	public static final float STAB = 7;
	public static final int STAB_EVERY = 16, BLOCK_EVERY = 160, BOT_BACK = 400;
	public static final double REACH = 4.2;

	private static final class Worn {
		int stab, block, out, bots;
	}

	private static final Map<UUID, Worn> WORN = new HashMap<>();

	private SuperiorGear() {
	}

	static void initialize() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !(e instanceof ServerPlayer p && stopped(p, source, amount)));
	}

	static void clear() {
		WORN.clear();
	}

	public static boolean wears(Player p) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			if (SuperiorArmsItem.worn(p.getInventory().getItem(i))) {
				return true;
			}
		}
		return false;
	}

	static void tick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			boolean on = p.isAlive() && !p.isSpectator() && wears(p), suit = SuperiorSuitItem.whole(p) && SpiderMan.hasPower(p);
			if (!on && p.getAttachedOrElse(ARMS, 0) != 0) {
				p.setAttached(ARMS, 0);
			}
			if (!on && !suit) {
				WORN.remove(p.getUUID());
				continue;
			}
			Worn w = WORN.computeIfAbsent(p.getUUID(), k -> new Worn());
			w.stab--;
			w.block--;
			w.out--;
			LivingEntity near = w.stab <= 0 || w.out <= 0 && p.tickCount % 5 == 0 || suit && w.bots <= 0 ? enemy(p, suit ? 14 : REACH + 3) : null;
			if (on) {
				arms(p, w, near);
			}
			if (suit && --w.bots <= 0 && near != null) {
				w.bots = BOT_BACK;
				for (int i = 0; i < 3; i++) {
					SpiderBotEntity.send(p.serverLevel(), p, p.position().add(0, 0.6, 0), i, true);
				}
				p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.SPIDER_STEP, SoundSource.PLAYERS, 1, 1.6f);
			}
		}
	}

	private static void arms(ServerPlayer p, Worn w, LivingEntity near) {
		if (near != null && near.distanceToSqr(p) < (REACH + 3) * (REACH + 3)) {
			w.out = 50;
		}
		int show = w.out > 0 || p.fallDistance > 3 ? 2 : 1;
		if (near != null && w.stab <= 0 && near.distanceTo(p) < REACH + near.getBbWidth() / 2 && p.hasLineOfSight(near)) {
			w.stab = STAB_EVERY;
			show = 3 + near.getId();
			near.hurt(p.damageSources().playerAttack(p), STAB);
			p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.7f, 1.5f);
			DoomFx.forced(p.serverLevel(), ParticleTypes.CRIT, near.position().add(0, near.getBbHeight() * 0.6, 0), 6, 0.2, 0.2);
		}
		int is = p.getAttachedOrElse(ARMS, 0);
		if (is != show && (is < 3 || w.stab < STAB_EVERY - 6 || show >= 3)) {
			if (is == 1 && show >= 2) {
				p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.6f, 1.7f);
			}
			p.setAttached(ARMS, show);
		}
	}

	/** Somebody who means harm: monsters, and whatever hunts them. */
	private static LivingEntity enemy(ServerPlayer p, double range) {
		List<LivingEntity> l = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), e -> foe(p, e));
		return l.stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
	}

	static boolean foe(LivingEntity of, LivingEntity e) {
		return e != of && e.isAlive() && !(e instanceof Player) && !(e instanceof SpiderBotEntity) && !(e instanceof SuperiorEntity s && !s.hostile()) && (e instanceof Enemy || e instanceof Mob m && m.getTarget() == of)
				&& !(e instanceof net.minecraft.world.entity.NeutralMob n && e instanceof Mob q && q.getTarget() == null && !n.isAngry()) && !(e instanceof com.projecthero.mod.incursion.entity.WarSoldierEntity w && w.ours());
	}

	/** The arms catch a fall, and now and then a blow that comes from behind. */
	private static boolean stopped(ServerPlayer p, DamageSource source, float amount) {
		if (p.getAttachedOrElse(ARMS, 0) == 0) {
			return false;
		}
		Worn w = WORN.computeIfAbsent(p.getUUID(), k -> new Worn());
		if (source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
			w.out = 30;
			DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.ANVIL_LAND, 0.5f, 1.8f);
			DoomFx.forced(p.serverLevel(), ParticleTypes.CLOUD, p.position(), 12, 0.6, 0.05);
			return true;
		}
		Entity by = source.getDirectEntity();
		if (by == null || w.block > 0 || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || amount <= 0) {
			return false;
		}
		Vec3 to = by.position().subtract(p.position()).multiply(1, 0, 1);
		if (to.lengthSqr() < 1e-3 || to.normalize().dot(Vec3.directionFromRotation(0, p.getYRot())) > -0.2) {
			return false;
		}
		w.block = BLOCK_EVERY;
		w.out = 50;
		DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.SHIELD_BLOCK, 1, 1.3f);
		return true;
	}

	/** The suit and the arms, once per player. */
	public static void reward(ServerPlayer p) {
		if (p.getAttachedOrElse(REWARDED, false)) {
			return;
		}
		p.setAttached(REWARDED, true);
		for (net.minecraft.world.item.Item i : List.of(OtherItems.MASK, OtherItems.TOP, OtherItems.LEGS, OtherItems.BOOTS, OtherItems.ARMS)) {
			net.minecraft.world.item.ItemStack s = new net.minecraft.world.item.ItemStack(i);
			if (!p.getInventory().add(s)) {
				p.drop(s, false);
			}
		}
		p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.superior.reward").withStyle(net.minecraft.ChatFormatting.GOLD));
	}

	/** Jammed: whatever is worn or carried that has a battery does less for {@code ticks}. Nobody falls out of the sky for it. */
	static void jam(LivingEntity e, int ticks) {
		boolean tech = e instanceof Player p && com.projecthero.mod.dampener.DampenedTech.suited(p);
		e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, tech ? 1 : 0));
		if (tech) {
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 1));
		}
		if (e instanceof ServerPlayer p) {
			p.setAttached(ARMS, Math.min(1, p.getAttachedOrElse(ARMS, 0)));
			Worn w = WORN.get(p.getUUID());
			if (w != null) {
				w.stab = w.block = Math.max(w.stab, ticks);
				w.out = 0;
			}
		}
	}
}
