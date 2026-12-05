package com.projecthero.mod.dinocharge.kit;

import com.projecthero.mod.dinocharge.RangerCombat;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.miraculous.Kwami;
import com.projecthero.mod.miraculous.Miraculous;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: Pink Ranger (Shelby, Tricera Energem): the driller. Armour-piercing and earth moves. */
public final class PinkRangerKit extends RangerKit {
	public static final String DRILL_THRUST = "pink_drill_thrust";
	public static final String DRILL_UPPERCUT = "pink_drill_uppercut";
	public static final String HORN_CHARGE = "pink_horn_charge";
	public static final String DRILL_DIVE = "pink_drill_dive";
	public static final String DRILL_WHIRL = "pink_drill_whirl";
	public static final String ZORD = "pink_zord_rampage";
	public static final String TUNNEL_BORE = "pink_tunnel_bore";
	public static final String FRILL_GUARD = "pink_frill_guard";
	public static final String TREMOR = "pink_tremor";

	private static final String V_DIVE = "dc_dive_until";
	private static final String V_WHIRL = "dc_whirl_until";
	private static final String V_FRILL = "dc_frill_until";
	private static final String V_FRILL_LEFT = "dc_frill_left";

	public PinkRangerKit() {
		super(Kwami.PINK_ENERGEM, ZORD, 20 * 60);
		moves(AbilitySlot.SLOT_2, DRILL_THRUST, 60, DRILL_UPPERCUT, 120);
		moves(AbilitySlot.SLOT_3, HORN_CHARGE, 100, DRILL_DIVE, 200);
		moves(AbilitySlot.SLOT_4, DRILL_WHIRL, 200);
		moves(AbilitySlot.SLOT_5, TUNNEL_BORE, 160);
		moves(AbilitySlot.SLOT_6, FRILL_GUARD, 400, TREMOR, 160);
	}

	@Override
	protected ZordStrikeEntity.Kind zordKind() {
		return ZordStrikeEntity.Kind.TRICERA;
	}

	@Override
	protected void own(ServerPlayer p, AbilitySlot slot, boolean shift) {
		switch (slot) {
			case SLOT_2 -> {
				if (shift) {
					uppercut(p);
				} else {
					thrust(p);
				}
			}
			case SLOT_3 -> {
				if (shift) {
					dive(p);
				} else {
					charge(p);
				}
			}
			case SLOT_4 -> whirl(p);
			case SLOT_5 -> bore(p);
			case SLOT_6 -> {
				if (shift) {
					tremor(p);
				} else {
					frill(p);
				}
			}
			default -> {
			}
		}
	}

	private void thrust(ServerPlayer p) {
		if (!ready(p, DRILL_THRUST)) {
			return;
		}
		cd(p, DRILL_THRUST);
		anim(p, ANIM_THRUST);
		weapon(p, WEAPON_OWN, 20);
		sound(p, SoundEvents.GRINDSTONE_USE, 1f, 1.4f);
		LivingEntity t = RangerCombat.aimed(p, 4.5);
		if (t != null) {
			// half the armour ignored: the armour's usual cut on 14, given back
			float pierce = Math.min(6f, t.getArmorValue() * 0.5f * 14f / 25f);
			RangerCombat.hit(p, t, p.position(), 14f + pierce, 0.8, 0.1);
		}
	}

	private void uppercut(ServerPlayer p) {
		if (!ready(p, DRILL_UPPERCUT)) {
			return;
		}
		cd(p, DRILL_UPPERCUT);
		anim(p, ANIM_PUNCH);
		weapon(p, WEAPON_OWN, 20);
		sound(p, SoundEvents.GRINDSTONE_USE, 1f, 1.0f);
		for (LivingEntity e : RangerCombat.cone(p, 3.5, 45.0)) {
			RangerCombat.hit(p, e, p.position(), 12f, 0.2, 1.3);
		}
	}

	private void charge(ServerPlayer p) {
		if (!ready(p, HORN_CHARGE)) {
			return;
		}
		cd(p, HORN_CHARGE);
		anim(p, ANIM_DASH);
		sound(p, SoundEvents.RAVAGER_STEP, 1f, 1.2f);
		dash(p, flatLook(p), 1.0, 10, e -> RangerCombat.hit(p, e, p.position(), 12f, 1.8, 0.5));
	}

	private void dive(ServerPlayer p) {
		if (!ready(p, DRILL_DIVE)) {
			return;
		}
		cd(p, DRILL_DIVE);
		anim(p, ANIM_SPIN);
		sound(p, SoundEvents.ROOTED_DIRT_BREAK, 1f, 0.7f);
		Miraculous.setVal(p, V_DIVE, now(p) + 40);
		p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, false, false, false));
		p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 2, false, false, false));
		later(p, 40, q -> {
			q.removeEffect(MobEffects.INVISIBILITY);
			anim(q, ANIM_LEAP);
			sound(q, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.3f);
			AbilityHelpers.launchSelf(q, q.getDeltaMovement().add(0, 0.7, 0));
			Miraculous.safeLanding(q);
			burst(q, q.position(), 3.0, 12f, 0.6, 0.8);
		});
	}

	private void whirl(ServerPlayer p) {
		if (!ready(p, DRILL_WHIRL)) {
			return;
		}
		cd(p, DRILL_WHIRL);
		weapon(p, WEAPON_OWN, 60);
		Miraculous.setVal(p, V_WHIRL, now(p) + 60);
		for (int t = 0; t < 60; t += 10) {
			later(p, t, q -> {
				anim(q, ANIM_SPIN);
				sound(q, SoundEvents.GRINDSTONE_USE, 0.6f, 1.6f);
				RangerCombat.ring(q, q.position(), 3.0);
				for (LivingEntity e : RangerCombat.around(q, q.position().add(0, 1, 0), 3.0)) {
					RangerCombat.hit(q, e, q.position(), 5f, 0.3, 0.0);
				}
			});
		}
	}

	private void bore(ServerPlayer p) {
		if (!ready(p, TUNNEL_BORE)) {
			return;
		}
		cd(p, TUNNEL_BORE);
		anim(p, ANIM_THRUST);
		weapon(p, WEAPON_OWN, 30);
		sound(p, SoundEvents.GRINDSTONE_USE, 1f, 0.8f);
		Direction face = p.getDirection();
		BlockPos base = p.blockPosition().relative(face);
		for (int i = 0; i < 8; i++) {
			int n = i;
			later(p, i * 2, q -> {
				for (int y = 0; y < 2; y++) {
					BlockPos at = base.relative(face, n).above(y);
					BlockState s = q.level().getBlockState(at);
					float hard = s.getDestroySpeed(q.level(), at);
					if (s.isAir() || hard < 0f || hard >= 50f || !q.level().mayInteract(q, at) || !q.mayBuild()) {
						continue;
					}
					level(q).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5,
							10, 0.3, 0.3, 0.3, 0.1);
					q.level().destroyBlock(at, true, q);
				}
			});
		}
	}

	private void frill(ServerPlayer p) {
		if (!ready(p, FRILL_GUARD)) {
			return;
		}
		cd(p, FRILL_GUARD);
		anim(p, ANIM_GUARD);
		sound(p, SoundEvents.ARMOR_EQUIP_DIAMOND.value(), 1f, 0.8f);
		Miraculous.edit(p, n -> {
			n.vals.put(V_FRILL, now(p) + 120);
			n.vals.put(V_FRILL_LEFT, 20L);
		});
	}

	private void tremor(ServerPlayer p) {
		if (!ready(p, TREMOR)) {
			return;
		}
		cd(p, TREMOR);
		anim(p, ANIM_STOMP);
		sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 0.7f);
		var dirt = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState());
		level(p).sendParticles(dirt, p.getX(), p.getY() + 0.1, p.getZ(), 80, 3, 0.1, 3, 0.2);
		RangerCombat.ring(p, p.position(), 6.0);
		for (LivingEntity e : RangerCombat.around(p, p.position(), 6.0)) {
			if (e.onGround() && RangerCombat.hit(p, e, p.position(), 11f, 0.3, 0.4)) {
				RangerCombat.effect(e, MobEffects.MOVEMENT_SLOWDOWN, 100, 1);
			}
		}
	}

	@Override
	public float modifyIncomingDamage(ServerPlayer p, DamageSource source, float amount) {
		if (until(p, V_DIVE)) {
			return 0f;
		}
		if (until(p, V_FRILL)) {
			long left = val(p, V_FRILL_LEFT);
			float soak = Math.min(left, amount);
			long rest = left - (long) Math.ceil(soak);
			Miraculous.edit(p, n -> {
				if (rest <= 0) {
					n.vals.remove(V_FRILL);
					n.vals.remove(V_FRILL_LEFT);
				} else {
					n.vals.put(V_FRILL_LEFT, rest);
				}
			});
			RangerCombat.glow(p, p.position().add(0, 1.2, 0), 8, 0.5);
			return amount - soak;
		}
		return amount;
	}

	@Override
	protected void kitTick(ServerPlayer p) {
		if (until(p, V_DIVE) && p.tickCount % 2 == 0) {
			var dirt = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState());
			level(p).sendParticles(dirt, p.getX(), p.getY() + 0.1, p.getZ(), 6, 0.4, 0.05, 0.4, 0.05);
		}
		if (until(p, V_FRILL) && p.tickCount % 6 == 0) {
			RangerCombat.glow(p, p.position().add(0, 1.2, 0), 3, 0.6);
		}
	}

	@Override
	protected void kitDetransform(ServerPlayer p) {
		if (val(p, V_DIVE) != 0L) {
			p.removeEffect(MobEffects.INVISIBILITY);
		}
	}

	@Override
	public boolean active(Player player, AbilitySlot slot) {
		return slot == AbilitySlot.SLOT_4 && until(player, V_WHIRL)
				|| slot == AbilitySlot.SLOT_6 && until(player, V_FRILL)
				|| slot == AbilitySlot.SLOT_3 && until(player, V_DIVE);
	}
}
