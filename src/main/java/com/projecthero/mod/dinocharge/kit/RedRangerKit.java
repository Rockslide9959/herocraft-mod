package com.projecthero.mod.dinocharge.kit;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.RangerCombat;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.Miraculous;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: Red Ranger (Tyler, T-Rex Energem): the leader. Raw power and the team buff. */
public final class RedRangerKit extends RangerKit {
	public static final String SMASHER_PUNCH = "red_smasher_punch";
	public static final String SMASHER_CHOMP = "red_smasher_chomp";
	public static final String TREX_CHARGE = "red_trex_charge";
	public static final String ROAR_LEAP = "red_roar_leap";
	public static final String TREX_ROAR = "red_trex_roar";
	public static final String ZORD = "red_zord_stampede";
	public static final String LEADERS_CALL = "red_leaders_call";
	public static final String SPIKE_THROW = "red_spike_throw";
	public static final String FLAME_FIST = "red_flame_fist";

	public RedRangerKit() {
		super(Kwami.RED_ENERGEM, ZORD, 20 * 60);
		moves(AbilitySlot.SLOT_2, SMASHER_PUNCH, 60, SMASHER_CHOMP, 160);
		moves(AbilitySlot.SLOT_3, TREX_CHARGE, 100, ROAR_LEAP, 140);
		moves(AbilitySlot.SLOT_4, TREX_ROAR, 200);
		moves(AbilitySlot.SLOT_5, LEADERS_CALL, 600);
		moves(AbilitySlot.SLOT_6, SPIKE_THROW, 120, FLAME_FIST, 400);
	}

	@Override
	protected ZordStrikeEntity.Kind zordKind() {
		return ZordStrikeEntity.Kind.TREX;
	}

	@Override
	protected void own(ServerPlayer p, AbilitySlot slot, boolean shift) {
		switch (slot) {
			case SLOT_2 -> {
				if (shift) {
					chomp(p);
				} else {
					punch(p);
				}
			}
			case SLOT_3 -> {
				if (shift) {
					roarLeap(p);
				} else {
					charge(p);
				}
			}
			case SLOT_4 -> roar(p);
			case SLOT_5 -> leadersCall(p);
			case SLOT_6 -> {
				if (shift) {
					flameFist(p);
				} else {
					spikeThrow(p);
				}
			}
			default -> {
			}
		}
	}

	private void punch(ServerPlayer p) {
		if (!ready(p, SMASHER_PUNCH)) {
			return;
		}
		cd(p, SMASHER_PUNCH);
		anim(p, ANIM_PUNCH);
		weapon(p, WEAPON_OWN, 20);
		sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 1f, 0.8f);
		Vec3 d = flatLook(p);
		dash(p, d, 0.9, 4, e -> RangerCombat.hit(p, e, p.position(), 14f, 2.0, 0.3));
	}

	private void chomp(ServerPlayer p) {
		if (!ready(p, SMASHER_CHOMP)) {
			return;
		}
		LivingEntity t = RangerCombat.aimed(p, 4.0);
		if (t == null) {
			return;
		}
		cd(p, SMASHER_CHOMP);
		weapon(p, WEAPON_OWN, 30);
		for (int i = 0; i < 3; i++) {
			int n = i;
			later(p, i * 6, q -> {
				if (!t.isAlive()) {
					return;
				}
				anim(q, ANIM_PUNCH);
				sound(q, SoundEvents.EVOKER_FANGS_ATTACK, 0.9f, 1.2f);
				RangerCombat.hit(q, t, q.position(), 11f, 0.0, 0.0);
				if (n == 2 && !RangerCombat.isBoss(t)) {
					Vec3 back = flatLook(q).scale(-1.4);
					t.setDeltaMovement(back.x, 0.7, back.z);
					t.hurtMarked = true;
				}
			});
		}
	}

	private void charge(ServerPlayer p) {
		if (!ready(p, TREX_CHARGE)) {
			return;
		}
		cd(p, TREX_CHARGE);
		anim(p, ANIM_DASH);
		sound(p, SoundEvents.RAVAGER_ROAR, 0.7f, 1.3f);
		dash(p, flatLook(p), 1.0, 10, e -> RangerCombat.hit(p, e, p.position(), 12f, 1.6, 0.4));
	}

	private void roarLeap(ServerPlayer p) {
		if (!ready(p, ROAR_LEAP)) {
			return;
		}
		cd(p, ROAR_LEAP);
		anim(p, ANIM_LEAP);
		sound(p, SoundEvents.RAVAGER_ROAR, 0.8f, 1.1f);
		leap(p, 1.25, 0.6, q -> {
			anim(q, ANIM_SLAM);
			sound(q, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.2f);
			burst(q, q.position(), 3.0, 12f, 1.2, 0.4);
		});
	}

	private void roar(ServerPlayer p) {
		if (!ready(p, TREX_ROAR)) {
			return;
		}
		cd(p, TREX_ROAR);
		anim(p, ANIM_ROAR);
		sound(p, SoundEvents.RAVAGER_ROAR, 1.2f, 0.8f);
		Vec3 eye = p.getEyePosition();
		for (int i = 1; i <= 8; i++) {
			Vec3 c = eye.add(p.getLookAngle().scale(i));
			level(p).sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, i % 3 == 0 ? 1 : 0, 0, 0, 0, 0);
			RangerCombat.glow(p, c, 3, 0.2 * i);
		}
		for (LivingEntity e : RangerCombat.cone(p, 8.0, 40.0)) {
			if (RangerCombat.hit(p, e, p.position(), 11f, 1.0, 0.2)) {
				RangerCombat.effect(e, MobEffects.WEAKNESS, 80, 0);
				RangerCombat.effect(e, MobEffects.MOVEMENT_SLOWDOWN, 80, 0);
			}
		}
	}

	private void leadersCall(ServerPlayer p) {
		if (!ready(p, LEADERS_CALL)) {
			return;
		}
		cd(p, LEADERS_CALL);
		anim(p, ANIM_ROAR);
		sound(p, SoundEvents.RAID_HORN.value(), 0.6f, 1.5f);
		int n = 0;
		for (Player o : p.level().players()) {
			if (o.distanceToSqr(p) <= 24 * 24 && (o == p || com.projecthero.mod.squad.Squads.areAllies(p, o))) {
				o.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 0));
				o.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0));
				RangerCombat.glow(p, o.position().add(0, 1, 0), 12, 0.5);
				n++;
			}
		}
		Miraculous.say(p, "message.projecthero.dinocharge.leaders_call", net.minecraft.ChatFormatting.RED, n);
	}

	private void spikeThrow(ServerPlayer p) {
		if (!ready(p, SPIKE_THROW)) {
			return;
		}
		cd(p, SPIKE_THROW);
		anim(p, ANIM_THROW);
		sound(p, SoundEvents.TRIDENT_THROW.value(), 1f, 1.1f);
		Vec3 eye = p.getEyePosition();
		Vec3 dir = p.getLookAngle();
		Set<UUID> hit = new HashSet<>();
		// out 16 blocks (pierce 3), back again (anyone not hit on the way out)
		for (int t = 0; t < 16; t++) {
			int step = t;
			later(p, t / 2, q -> {
				double out = step < 8 ? (step + 1) * 2.0 : (16 - step) * 2.0;
				Vec3 at = eye.add(dir.scale(out));
				RangerCombat.glow(q, at, 4, 0.15);
				level(q).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 2, 0.1, 0.1, 0.1, 0);
				for (LivingEntity e : RangerCombat.around(q, at, 1.3)) {
					if (hit.size() < 3 && hit.add(e.getUUID())) {
						RangerCombat.hit(q, e, at, 14f, 0.5, 0.1);
					}
				}
			});
		}
	}

	private void flameFist(ServerPlayer p) {
		if (!ready(p, FLAME_FIST)) {
			return;
		}
		cd(p, FLAME_FIST);
		anim(p, ANIM_PUNCH);
		sound(p, SoundEvents.FIRECHARGE_USE, 1f, 0.9f);
		Miraculous.setVal(p, RangerCombat.V_FLAME, now(p) + 120);
	}

	@Override
	protected void kitTick(ServerPlayer p) {
		if (until(p, RangerCombat.V_FLAME) && p.tickCount % 3 == 0) {
			Vec3 h = com.projecthero.mod.hero.power.AbilityHelpers.handPosition(p);
			level(p).sendParticles(ParticleTypes.FLAME, h.x, h.y, h.z, 2, 0.08, 0.08, 0.08, 0.01);
		}
	}

	@Override
	public boolean active(Player player, AbilitySlot slot) {
		return slot == AbilitySlot.SLOT_6 && until(player, RangerCombat.V_FLAME)
				|| slot == AbilitySlot.SLOT_5 && DinoCharge.superCharged(player);
	}
}
