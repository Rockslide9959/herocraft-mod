package com.projecthero.mod.dinocharge.kit;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.dinocharge.RangerCombat;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.Miraculous;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: Black Ranger (Chase, Para Energem): the skater. Mobility, sound and tricks. */
public final class BlackRangerKit extends RangerKit {
	public static final String CHOPPER_CLEAVE = "black_chopper_cleave";
	public static final String CHOPPER_BOOMERANG = "black_chopper_boomerang";
	public static final String SKATE_DASH = "black_skate_dash";
	public static final String BOARD_GLIDE = "black_board_glide";
	public static final String SONIC_CALL = "black_sonic_call";
	public static final String ZORD = "black_zord_echo";
	public static final String STEALTH = "black_stealth_charger";
	public static final String ECHO_HIT = "black_echo_hit";
	public static final String DECOY_HORN = "black_decoy_horn";

	private static final String V_SKATE_N = "dc_skate_n";
	private static final String V_GLIDE = "dc_glide_until";

	public BlackRangerKit() {
		super(Kwami.BLACK_ENERGEM, ZORD, 20 * 60);
		moves(AbilitySlot.SLOT_2, CHOPPER_CLEAVE, 50, CHOPPER_BOOMERANG, 140);
		moves(AbilitySlot.SLOT_3, SKATE_DASH, 120, BOARD_GLIDE, 200);
		moves(AbilitySlot.SLOT_4, SONIC_CALL, 200);
		moves(AbilitySlot.SLOT_5, STEALTH, 400);
		moves(AbilitySlot.SLOT_6, ECHO_HIT, 100, DECOY_HORN, 300);
	}

	@Override
	protected ZordStrikeEntity.Kind zordKind() {
		return ZordStrikeEntity.Kind.PARA;
	}

	@Override
	protected void own(ServerPlayer p, AbilitySlot slot, boolean shift) {
		switch (slot) {
			case SLOT_2 -> {
				if (shift) {
					boomerang(p);
				} else {
					cleave(p);
				}
			}
			case SLOT_3 -> {
				if (shift) {
					glide(p);
				} else {
					skate(p);
				}
			}
			case SLOT_4 -> sonicCall(p);
			case SLOT_5 -> stealth(p);
			case SLOT_6 -> {
				if (shift) {
					decoy(p);
				} else {
					echoHit(p);
				}
			}
			default -> {
			}
		}
	}

	private void cleave(ServerPlayer p) {
		if (!ready(p, CHOPPER_CLEAVE)) {
			return;
		}
		cd(p, CHOPPER_CLEAVE);
		anim(p, ANIM_SPIN);
		weapon(p, WEAPON_OWN, 16);
		sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.7f);
		Vec3 c = p.getEyePosition().add(p.getLookAngle().scale(2));
		level(p).sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y - 0.3, c.z, 2, 0.5, 0, 0.5, 0);
		for (LivingEntity e : RangerCombat.cone(p, 4.0, 80.0)) {
			RangerCombat.hit(p, e, p.position(), 14f, 0.8, 0.1);
		}
	}

	private void boomerang(ServerPlayer p) {
		if (!ready(p, CHOPPER_BOOMERANG)) {
			return;
		}
		cd(p, CHOPPER_BOOMERANG);
		anim(p, ANIM_THROW);
		sound(p, SoundEvents.TRIDENT_THROW.value(), 1f, 0.9f);
		Vec3 eye = p.getEyePosition();
		Vec3 dir = p.getLookAngle();
		Set<UUID> out = new HashSet<>();
		Set<UUID> back = new HashSet<>();
		for (int t = 0; t < 14; t++) {
			int step = t;
			later(p, t / 2, q -> {
				boolean returning = step >= 7;
				double d = returning ? (14 - step) * 2.0 : (step + 1) * 2.0;
				Vec3 at = eye.add(dir.scale(d));
				RangerCombat.glow(q, at, 4, 0.2);
				level(q).sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
				for (LivingEntity e : RangerCombat.around(q, at, 1.4)) {
					if ((returning ? back : out).add(e.getUUID())) {
						RangerCombat.hit(q, e, at, 12f, 0.4, 0.1);
					}
				}
			});
		}
	}

	private void skate(ServerPlayer p) {
		if (!ready(p, SKATE_DASH)) {
			return;
		}
		// two charges: the first dash is nearly free, the second starts the full cooldown
		long n = val(p, V_SKATE_N);
		if (n == 0L) {
			Miraculous.setVal(p, V_SKATE_N, now(p) + 60);
			Miraculous.setCooldown(p, SKATE_DASH, 8);
		} else {
			Miraculous.setVal(p, V_SKATE_N, 0L);
			cd(p, SKATE_DASH);
		}
		anim(p, ANIM_DASH);
		sound(p, SoundEvents.MINECART_RIDING, 0.5f, 1.8f);
		Vec3 d = flatLook(p);
		dash(p, d, 1.0, 8, e -> RangerCombat.hit(p, e, p.position(), 8f, 0.8, 0.2));
	}

	private void glide(ServerPlayer p) {
		if (!ready(p, BOARD_GLIDE)) {
			return;
		}
		cd(p, BOARD_GLIDE);
		anim(p, ANIM_LEAP);
		sound(p, SoundEvents.ELYTRA_FLYING, 0.4f, 1.6f);
		Miraculous.setVal(p, V_GLIDE, now(p) + 80);
		Miraculous.safeLanding(p);
		if (p.onGround()) {
			AbilityHelpers.launchSelf(p, p.getDeltaMovement().add(0, 0.6, 0));
		}
	}

	private void sonicCall(ServerPlayer p) {
		if (!ready(p, SONIC_CALL)) {
			return;
		}
		cd(p, SONIC_CALL);
		anim(p, ANIM_ROAR);
		sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.6f, 1.6f);
		Vec3 eye = p.getEyePosition();
		for (int i = 2; i <= 12; i += 2) {
			Vec3 c = eye.add(p.getLookAngle().scale(i));
			level(p).sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		}
		for (LivingEntity e : RangerCombat.cone(p, 12.0, 30.0)) {
			RangerCombat.hit(p, e, p.position(), 11f, 2.4, 0.4);
		}
	}

	private void stealth(ServerPlayer p) {
		if (!ready(p, STEALTH)) {
			return;
		}
		cd(p, STEALTH);
		sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 1.2f);
		p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 120, 0, false, false, true));
		Miraculous.setVal(p, RangerCombat.V_STEALTH, now(p) + 120);
		level(p).sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.8, 0.4, 0.02);
		// mobs lose track
		for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() == p)) {
			m.setTarget(null);
		}
	}

	private void echoHit(ServerPlayer p) {
		if (!ready(p, ECHO_HIT)) {
			return;
		}
		cd(p, ECHO_HIT);
		anim(p, ANIM_SLASH);
		weapon(p, WEAPON_OWN, 16);
		sound(p, SoundEvents.NOTE_BLOCK_BASS.value(), 1f, 0.6f);
		LivingEntity t = RangerCombat.aimed(p, 4.0);
		if (t == null) {
			return;
		}
		RangerCombat.hit(p, t, p.position(), 11f, 0.4, 0.1);
		later(p, 20, q -> {
			if (t.isAlive()) {
				sound(q, SoundEvents.NOTE_BLOCK_BASS.value(), 1f, 1.2f);
				Vec3 c = t.position().add(0, t.getBbHeight() / 2, 0);
				level(q).sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 1, 0, 0, 0, 0);
				RangerCombat.hit(q, t, c, 5f, 0.2, 0.0);
			}
		});
	}

	private void decoy(ServerPlayer p) {
		if (!ready(p, DECOY_HORN)) {
			return;
		}
		cd(p, DECOY_HORN);
		sound(p, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(), 1f, 1.3f);
		Vec3 spot = AbilityHelpers.aimPoint(p, 12.0);
		for (int t = 0; t < 120; t += 10) {
			later(p, t, q -> {
				level(q).sendParticles(ParticleTypes.NOTE, spot.x, spot.y + 1, spot.z, 2, 0.3, 0.3, 0.3, 1);
				RangerCombat.glow(q, spot.add(0, 0.5, 0), 4, 0.3);
				for (Mob m : q.level().getEntitiesOfClass(Mob.class, new AABB(spot, spot).inflate(12),
						m -> RangerCombat.canHit(q, m) && !RangerCombat.isBoss(m))) {
					m.setTarget(null);
					m.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.2);
				}
			});
		}
	}

	@Override
	protected void kitTick(ServerPlayer p) {
		long n = val(p, V_SKATE_N);
		if (n != 0L && n < now(p)) {
			// the second charge timed out: the full cooldown starts
			Miraculous.setVal(p, V_SKATE_N, 0L);
			cd(p, SKATE_DASH);
		}
		if (until(p, V_GLIDE)) {
			Vec3 d = flatLook(p);
			Vec3 v = p.getDeltaMovement();
			AbilityHelpers.launchSelf(p, new Vec3(d.x * 0.7, Math.max(v.y, -0.08), d.z * 0.7));
			if (p.tickCount % 2 == 0) {
				RangerCombat.glow(p, p.position(), 2, 0.3);
			}
		}
	}

	@Override
	protected void kitDetransform(ServerPlayer p) {
		if (val(p, RangerCombat.V_STEALTH) != 0L) {
			p.removeEffect(MobEffects.INVISIBILITY);
		}
	}

	@Override
	public boolean active(Player player, AbilitySlot slot) {
		return slot == AbilitySlot.SLOT_5 && until(player, RangerCombat.V_STEALTH)
				|| slot == AbilitySlot.SLOT_3 && until(player, V_GLIDE);
	}
}
