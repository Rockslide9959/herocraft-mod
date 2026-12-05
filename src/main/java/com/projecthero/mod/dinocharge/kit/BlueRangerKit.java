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

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: Blue Ranger (Koda, Stego Energem): the caveman tank. Shields, walls and stone. */
public final class BlueRangerKit extends RangerKit {
	public static final String SHIELD_BASH = "blue_shield_bash";
	public static final String SHIELD_THROW = "blue_shield_throw";
	public static final String STEGO_ROLL = "blue_stego_roll";
	public static final String CAVE_CLIMB = "blue_cave_climb";
	public static final String STEGO_GUARD = "blue_stego_guard";
	public static final String ZORD = "blue_zord_spikes";
	public static final String PLATE_WALL = "blue_plate_wall";
	public static final String PRIMAL_STOMP = "blue_primal_stomp";
	public static final String BOULDER_HURL = "blue_boulder_hurl";

	public static final String V_CLIMB = "dc_climb";
	private static final String V_GUARD = "dc_guard_until";
	private static final String V_WALL = "dc_wall_until";
	private static final String VEC_WALL = "dc_wall_at";
	private static final String VEC_WALL_DIR = "dc_wall_dir";

	public BlueRangerKit() {
		super(Kwami.BLUE_ENERGEM, ZORD, 20 * 60);
		moves(AbilitySlot.SLOT_2, SHIELD_BASH, 70, SHIELD_THROW, 140);
		moves(AbilitySlot.SLOT_3, STEGO_ROLL, 100, CAVE_CLIMB, 10);
		moves(AbilitySlot.SLOT_4, STEGO_GUARD, 240);
		moves(AbilitySlot.SLOT_5, PLATE_WALL, 500);
		moves(AbilitySlot.SLOT_6, PRIMAL_STOMP, 120, BOULDER_HURL, 160);
	}

	/** CLIENT-SAFE: Cave Climb is on (CatNoirClimbMixin lets them climb any wall they touch). */
	public static boolean climbing(Player p) {
		return DinoCharge.morphed(p) && Miraculous.holds(p, Kwami.BLUE_ENERGEM) && val(p, V_CLIMB) != 0L;
	}

	@Override
	protected ZordStrikeEntity.Kind zordKind() {
		return ZordStrikeEntity.Kind.STEGO;
	}

	@Override
	protected void own(ServerPlayer p, AbilitySlot slot, boolean shift) {
		switch (slot) {
			case SLOT_2 -> {
				if (shift) {
					shieldThrow(p);
				} else {
					bash(p);
				}
			}
			case SLOT_3 -> {
				if (shift) {
					climbToggle(p);
				} else {
					roll(p);
				}
			}
			case SLOT_4 -> guard(p);
			case SLOT_5 -> plateWall(p);
			case SLOT_6 -> {
				if (shift) {
					boulder(p);
				} else {
					stomp(p);
				}
			}
			default -> {
			}
		}
	}

	@Override
	protected void release(ServerPlayer p, AbilitySlot slot, boolean shift) {
		if (slot == AbilitySlot.SLOT_4 && !shift && until(p, V_GUARD)) {
			Miraculous.setVal(p, V_GUARD, 0L);
		}
	}

	private void bash(ServerPlayer p) {
		if (!ready(p, SHIELD_BASH)) {
			return;
		}
		cd(p, SHIELD_BASH);
		anim(p, ANIM_PUNCH);
		weapon(p, WEAPON_OWN, 20);
		sound(p, SoundEvents.SHIELD_BLOCK, 1f, 0.7f);
		for (LivingEntity e : RangerCombat.cone(p, 3.5, 50.0)) {
			if (RangerCombat.hit(p, e, p.position(), 13f, 1.2, 0.2)) {
				RangerCombat.stun(e, 20);
			}
		}
	}

	private void shieldThrow(ServerPlayer p) {
		if (!ready(p, SHIELD_THROW)) {
			return;
		}
		LivingEntity first = RangerCombat.aimed(p, 20.0);
		if (first == null) {
			return;
		}
		cd(p, SHIELD_THROW);
		anim(p, ANIM_THROW);
		sound(p, SoundEvents.TRIDENT_THROW.value(), 1f, 0.7f);
		Set<UUID> done = new HashSet<>();
		Vec3[] from = { p.getEyePosition() };
		LivingEntity[] next = { first };
		for (int i = 0; i < 3; i++) {
			later(p, i * 6, q -> {
				LivingEntity t = next[0];
				if (t == null || !t.isAlive()) {
					return;
				}
				Vec3 to = t.position().add(0, t.getBbHeight() / 2, 0);
				RangerCombat.trail(q, from[0], to);
				sound(q, SoundEvents.SHIELD_BLOCK, 0.8f, 1.2f);
				RangerCombat.hit(q, t, from[0], 11f, 0.6, 0.1);
				done.add(t.getUUID());
				from[0] = to;
				next[0] = RangerCombat.around(q, to, 8.0).stream().filter(e -> !done.contains(e.getUUID())).findFirst().orElse(null);
			});
		}
	}

	private void roll(ServerPlayer p) {
		if (!ready(p, STEGO_ROLL)) {
			return;
		}
		cd(p, STEGO_ROLL);
		anim(p, ANIM_SPIN);
		sound(p, SoundEvents.ARMADILLO_ROLL, 1f, 0.8f);
		dash(p, flatLook(p), 0.9, 11, e -> RangerCombat.hit(p, e, p.position(), 11f, 1.4, 0.3));
	}

	private void climbToggle(ServerPlayer p) {
		if (!ready(p, CAVE_CLIMB)) {
			return;
		}
		cd(p, CAVE_CLIMB);
		boolean on = val(p, V_CLIMB) == 0L;
		Miraculous.setVal(p, V_CLIMB, on ? 1L : 0L);
		sound(p, SoundEvents.STONE_PLACE, 0.8f, on ? 1.2f : 0.8f);
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable(on ? "message.projecthero.dinocharge.climb_on"
				: "message.projecthero.dinocharge.climb_off").withStyle(net.minecraft.ChatFormatting.BLUE), true);
	}

	private void guard(ServerPlayer p) {
		if (!ready(p, STEGO_GUARD)) {
			return;
		}
		cd(p, STEGO_GUARD);
		anim(p, ANIM_GUARD);
		weapon(p, WEAPON_OWN, 120);
		sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1f, 0.8f);
		Miraculous.setVal(p, V_GUARD, now(p) + 120);
	}

	private void plateWall(ServerPlayer p) {
		if (!ready(p, PLATE_WALL)) {
			return;
		}
		cd(p, PLATE_WALL);
		anim(p, ANIM_SLAM);
		sound(p, SoundEvents.ANVIL_LAND, 0.7f, 0.6f);
		Vec3 d = flatLook(p);
		Vec3 at = p.position().add(d.scale(3));
		Miraculous.setVal(p, V_WALL, now(p) + 200);
		Miraculous.setVec(p, VEC_WALL, at);
		Miraculous.setVec(p, VEC_WALL_DIR, d);
	}

	private void stomp(ServerPlayer p) {
		if (!ready(p, PRIMAL_STOMP)) {
			return;
		}
		cd(p, PRIMAL_STOMP);
		anim(p, ANIM_STOMP);
		sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 0.9f);
		level(p).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), p.getX(), p.getY() + 0.1,
				p.getZ(), 40, 2, 0.1, 2, 0.1);
		burst(p, p.position(), 4.0, 12f, 1.0, 0.5);
	}

	private void boulder(ServerPlayer p) {
		if (!ready(p, BOULDER_HURL)) {
			return;
		}
		cd(p, BOULDER_HURL);
		anim(p, ANIM_THROW);
		sound(p, SoundEvents.STONE_BREAK, 1f, 0.6f);
		Vec3 eye = p.getEyePosition();
		Vec3 end = com.projecthero.mod.hero.power.AbilityHelpers.aimPoint(p, 24.0);
		var stone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState());
		int ticks = Math.max(3, (int) (eye.distanceTo(end) / 2.5));
		for (int t = 0; t <= ticks; t++) {
			int step = t;
			later(p, t, q -> {
				Vec3 at = eye.lerp(end, step / (double) ticks);
				level(q).sendParticles(stone, at.x, at.y, at.z, 6, 0.25, 0.25, 0.25, 0);
				if (step == ticks) {
					sound(q, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.1f);
					level(q).sendParticles(stone, at.x, at.y, at.z, 40, 1, 0.5, 1, 0.2);
					LivingEntity direct = RangerCombat.around(q, at, 1.6).stream().findFirst().orElse(null);
					if (direct != null) {
						RangerCombat.hit(q, direct, at, 14f, 1.0, 0.3);
					}
					for (LivingEntity e : RangerCombat.around(q, at, 3.0)) {
						if (e != direct) {
							RangerCombat.hit(q, e, at, 6f, 0.6, 0.2);
						}
					}
				}
			});
		}
	}

	@Override
	protected void kitTick(ServerPlayer p) {
		if (until(p, V_GUARD) && p.tickCount % 5 == 0) {
			p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 8, 1, false, false, false));
			RangerCombat.glow(p, p.getEyePosition().add(flatLook(p)), 3, 0.4);
		}
		if (until(p, V_WALL)) {
			var s = Miraculous.peek(p);
			Vec3 at = s == null ? null : Miraculous.vec(s, VEC_WALL);
			Vec3 d = s == null ? null : Miraculous.vec(s, VEC_WALL_DIR);
			if (at != null && d != null) {
				wallTick(p, at, d);
			}
		}
	}

	private void wallTick(ServerPlayer p, Vec3 at, Vec3 d) {
		Vec3 side = new Vec3(-d.z, 0, d.x);
		if (p.tickCount % 3 == 0) {
			for (int i = -2; i <= 2; i++) {
				for (int y = 0; y < 3; y++) {
					RangerCombat.glow(p, at.add(side.scale(i)).add(0, y + 0.5, 0), 1, 0.15);
				}
			}
		}
		AABB box = new AABB(at.add(side.scale(-2.6)), at.add(side.scale(2.6)).add(0, 3, 0)).inflate(0.8);
		for (Entity e : p.level().getEntities(p, box)) {
			if (e instanceof Projectile proj && proj.getOwner() != p) {
				level(p).sendParticles(ParticleTypes.CRIT, e.getX(), e.getY(), e.getZ(), 4, 0.1, 0.1, 0.1, 0.1);
				e.discard();
			} else if (e instanceof LivingEntity le && RangerCombat.canHit(p, le) && !RangerCombat.isBoss(le)) {
				le.setDeltaMovement(d.x * 0.6, 0.15, d.z * 0.6);
				le.hurtMarked = true;
			}
		}
	}

	@Override
	public float modifyIncomingDamage(ServerPlayer p, DamageSource source, float amount) {
		if (!until(p, V_GUARD)) {
			return amount;
		}
		Vec3 from = source.getSourcePosition();
		if (from == null) {
			return amount;
		}
		Vec3 to = from.subtract(p.position());
		Vec3 flat = new Vec3(to.x, 0, to.z);
		if (flat.lengthSqr() < 1.0e-4 || flat.normalize().dot(flatLook(p)) < 0.3) {
			return amount; // from behind / the side
		}
		if (source.getDirectEntity() instanceof Projectile) {
			RangerCombat.glow(p, p.getEyePosition().add(flatLook(p)), 6, 0.3);
			return 0f;
		}
		return amount * 0.25f;
	}

	@Override
	protected void kitDetransform(ServerPlayer p) {
		// V_CLIMB / V_GUARD / V_WALL are kit vals: the core clears them on detransform
	}

	@Override
	public boolean active(Player player, AbilitySlot slot) {
		return slot == AbilitySlot.SLOT_4 && until(player, V_GUARD)
				|| slot == AbilitySlot.SLOT_5 && until(player, V_WALL)
				|| slot == AbilitySlot.SLOT_3 && val(player, V_CLIMB) != 0L;
	}
}
