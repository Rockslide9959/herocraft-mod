package com.projecthero.mod.incursion.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.event.boss.BossTargets;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: <b>Emerald</b>, the jailer (green). {@link #STASIS}: a wave that freezes whoever nothing solid hides. {@link #CHAINS}: two players
 * tied together, or one to a stone. {@link #TURNED}: what is shot at her comes out of a portal beside you. {@link #VAULT}: she shuts
 * herself in crystal walls; one of them has her light inside.
 */
public class EmeraldEntity extends HaazarethEntity {
	public static final int STASIS = 3, CHAINS = 4, TURNED = 5, VAULT = 6;
	public static final int WAVE = 34, STASIS_END = 72, CHAIN_AT = 18, CHAINS_END = 32, TURNED_TIME = 110, VAULT_TIME = 260;
	public static final double WAVE_SPEED = 0.7, WAVE_REACH = 24;
	private final Set<UUID> met = new HashSet<>();
	private final List<UUID> walls = new ArrayList<>();
	private UUID in, out;
	private Vec3 exit = Vec3.ZERO;

	public EmeraldEntity(EntityType<? extends EmeraldEntity> type, Level level) {
		super(type, level, BossEvent.BossBarColor.GREEN);
	}

	/** How far the wave has run, {@code t} ticks into {@link #STASIS}. */
	public static double wave(double t) {
		return Math.max(0, Math.min(WAVE_REACH, (t - WAVE) * WAVE_SPEED));
	}

	@Override
	protected String key() {
		return "emerald";
	}

	@Override
	protected int colour() {
		return HeliodorBoltEntity.GREEN_BOLT;
	}

	@Override
	protected ChatFormatting ink() {
		return ChatFormatting.GREEN;
	}

	@Override
	protected DustParticleOptions dust() {
		return DoomFx.GREEN_BIG;
	}

	@Override
	protected int[] tricks() {
		return new int[] { STASIS, TURNED, CHAINS, VAULT };
	}

	@Override
	protected void starts(ServerLevel level, int move, LivingEntity t) {
		met.clear();
		switch (move) {
			case STASIS -> {
				sound(SoundEvents.WARDEN_SONIC_CHARGE, 1.6f, 0.8f);
				hint("stasis");
			}
			case CHAINS -> sound(SoundEvents.CHAIN_PLACE, 1.6f, 0.6f);
			case TURNED -> {
				say("turned");
				hint("turned");
				turn(t.position(), 360);
				Vec3 f = Vec3.directionFromRotation(0, getYRot()), side = new Vec3(-f.z, 0, f.x).scale(random.nextBoolean() ? 1 : -1);
				exit = IncursionDoomEntity.floor(level, t.position().add(side.scale(5)).add(0, 0.5, 0));
				Vec3 d = t.position().subtract(exit);
				HexEntity a = HexEntity.open(level, HexEntity.DOOR, position().add(f.scale(1.3)), getYRot(), 1.4f, TURNED_TIME, this),
						b = HexEntity.open(level, HexEntity.DOOR, exit, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), 1.4f, TURNED_TIME, this);
				in = a == null ? null : a.getUUID();
				out = b == null ? null : b.getUUID();
			}
			case VAULT -> {
				say("vault");
				hint("vault");
				sound(SoundEvents.AMETHYST_BLOCK_PLACE, 2, 0.5f);
				int n = 7, lit = random.nextInt(n);
				double turn = random.nextDouble() * Math.PI * 2;
				for (int i = 0; i < n; i++) {
					double a = turn + i * Math.PI * 2 / n;
					WitchHexEntity w = WitchHexEntity.wall(level, IncursionDoomEntity.floor(level, position().add(Math.cos(a) * 2.6, 0.5, Math.sin(a) * 2.6)), (float) Math.toDegrees(a) - 90, i == lit, VAULT_TIME, this);
					if (w != null) {
						walls.add(w.getUUID());
					}
				}
			}
			default -> {
			}
		}
	}

	@Override
	protected void trick(ServerLevel level, int move, LivingEntity t) {
		getNavigation().stop();
		switch (move) {
			case STASIS -> {
				if (age < WAVE) {
					turn(t.position(), 8);
					return;
				}
				if (age == WAVE) {
					sound(SoundEvents.WARDEN_SONIC_BOOM, 1.4f, 0.7f);
					DoomFx.shake(level, position(), 0.4f, 12, 24);
				}
				double from = wave(age - 1) - 0.5, to = wave(age) + 0.5;
				for (LivingEntity e : victims(WAVE_REACH + 1)) {
					double r = e.position().subtract(position()).horizontalDistance();
					if (r < from || r > to || !met.add(e.getUUID()) || covered(level, e)) {
						continue;
					}
					WitchHexEntity.freeze(level, e, 90, 6, this);
				}
				if (age >= STASIS_END) {
					done(20);
				}
			}
			case CHAINS -> {
				turn(t.position(), 12);
				if (age == CHAIN_AT) {
					LivingEntity other = victims(26).stream().filter(e -> e instanceof Player && e != t).findFirst().orElse(null);
					WitchHexEntity.chain(level, t, other, 160, this);
					hint(other == null ? "stone" : "chains");
					sound(SoundEvents.CHAIN_FALL, 1.6f, 0.6f);
				}
				if (age >= CHAINS_END) {
					done(20);
				}
			}
			case TURNED -> {
				if (age >= TURNED_TIME) {
					close(level);
					stun(36);
				}
			}
			case VAULT -> {
				if (age % 20 == 0) {
					heal(getMaxHealth() * 0.006f);
				}
				if (age >= VAULT_TIME) { // nobody found it: the walls burst outwards
					sound(SoundEvents.GLASS_BREAK, 2, 0.5f);
					for (LivingEntity e : victims(8)) {
						HeliodorEntity.strike(e, damageSources().indirectMagic(this, this), 9);
						Vec3 d = e.position().subtract(position()).multiply(1, 0, 1);
						d = d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : d.normalize();
						e.push(d.x * 1.2, 0.4, d.z * 1.2);
						e.hurtMarked = true;
					}
					clear(level);
					done(20);
				}
			}
			default -> done(10);
		}
	}

	/** Something solid stands between her hands and the whole of {@code e}. */
	private boolean covered(ServerLevel level, LivingEntity e) {
		Vec3 from = position().add(0, 1.1, 0);
		for (double h : new double[] { 0.25, 0.6, 0.9 }) {
			if (level.clip(new ClipContext(from, e.position().add(0, e.getBbHeight() * h, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) {
				return false;
			}
		}
		return true;
	}

	/** One of her walls broke; {@code lit}: the one with her light. */
	void wallBroken(ServerLevel level, boolean lit) {
		if (lit && action() == VAULT) {
			clear(level);
			say("found");
			stun(100);
		}
	}

	private void close(ServerLevel level) {
		for (UUID id : new UUID[] { in, out }) {
			if (id != null && level.getEntity(id) instanceof HexEntity h) {
				h.discard();
			}
		}
		in = out = null;
	}

	@Override
	protected void clear(ServerLevel level) {
		close(level);
		for (UUID id : walls) {
			if (level.getEntity(id) instanceof WitchHexEntity w) {
				w.shatter(level);
			}
		}
		walls.clear();
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level() instanceof ServerLevel level && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			if (action() == VAULT) {
				return false;
			}
			if (action() == TURNED && source.getEntity() instanceof LivingEntity by && BossTargets.isVictim(this, by) && (source.getDirectEntity() != by || by.distanceToSqr(this) > 36)) {
				if (source.getDirectEntity() instanceof Projectile p) {
					p.discard();
				}
				Vec3 from = exit.add(0, 1.4, 0);
				HeliodorBoltEntity.shoot(level, this, from, by, HeliodorBoltEntity.GREEN_BOLT, Math.min(12, 4 + amount * 0.4f));
				level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDER_EYE_DEATH, getSoundSource(), 1.5f, 0.7f);
				return false;
			}
		}
		return super.hurt(source, amount);
	}

	/** Behind her walls nobody can point at her. */
	@Override
	public boolean isPickable() {
		return action() != VAULT && super.isPickable();
	}
}
