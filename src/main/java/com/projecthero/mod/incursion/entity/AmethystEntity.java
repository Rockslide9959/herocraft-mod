package com.projecthero.mod.incursion.entity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.joml.Vector3f;

import com.projecthero.mod.doctordoom.DoomFx;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: <b>Amethyst</b> from the land of the dead (blue). {@link #DEAD}: souls that take your health and carry it back to her.
 * {@link #HANDS}: hands that close on your feet unless you jump. {@link #MIST}: smoke that can't be hit. {@link #HEADLESS}: beaten once,
 * she fights on without her head for twenty seconds, fast, blind, and after every sound.
 */
public class AmethystEntity extends HaazarethEntity {
	public static final int DEAD = 3, HANDS = 4, MIST = 5, HEADLESS = 6;
	public static final int DEAD_AT = 16, DEAD_END = 34, HANDS_END = 26, MIST_TIME = 100, HEADLESS_TIME = 400;
	public static final DustParticleOptions BLUE = new DustParticleOptions(new Vector3f(0.12f, 0.3f, 1f), 1.4f), BLUE_BIG = new DustParticleOptions(new Vector3f(0.1f, 0.26f, 0.95f), 2.6f);
	private final Map<UUID, Vec3> were = new HashMap<>();
	private boolean lostHead;
	private Vec3 heard;
	private int nextHit;

	public AmethystEntity(EntityType<? extends AmethystEntity> type, Level level) {
		super(type, level, BossEvent.BossBarColor.BLUE);
	}

	@Override
	protected String key() {
		return "amethyst";
	}

	@Override
	protected int colour() {
		return HeliodorBoltEntity.BLUE_BOLT;
	}

	@Override
	protected ChatFormatting ink() {
		return ChatFormatting.BLUE;
	}

	@Override
	protected DustParticleOptions dust() {
		return BLUE_BIG;
	}

	@Override
	protected int[] tricks() {
		return new int[] { DEAD, HANDS, MIST, HANDS };
	}

	@Override
	protected void starts(ServerLevel level, int move, LivingEntity t) {
		switch (move) {
			case DEAD -> {
				say("dead");
				sound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.3f, 0.6f);
			}
			case HANDS -> {
				sound(SoundEvents.SOUL_ESCAPE.value(), 2, 0.5f);
				hint("hands");
				int n = 0;
				for (LivingEntity e : victims(26)) {
					if (e instanceof Player && n++ < 4) {
						WitchHexEntity.grave(level, IncursionDoomEntity.floor(level, e.position()), this);
					}
				}
			}
			case MIST -> {
				sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4f, 0.6f);
				hint("mist");
			}
			case HEADLESS -> {
				say("headless");
				hint("headless");
				sound(SoundEvents.WITHER_HURT, 1.2f, 0.6f);
				heard = null;
				were.clear();
			}
			default -> {
			}
		}
	}

	@Override
	protected void trick(ServerLevel level, int move, LivingEntity t) {
		switch (move) {
			case DEAD -> {
				getNavigation().stop();
				turn(t.position(), 10);
				if (age == DEAD_AT) {
					raise(level, t);
					hint("dead");
				}
				if (age >= DEAD_END) {
					done(24);
				}
			}
			case HANDS -> {
				getNavigation().stop();
				turn(t.position(), 10);
				if (age >= HANDS_END) {
					done(20);
				}
			}
			case MIST -> {
				getNavigation().stop();
				noPhysics = false;
				Vec3 to = t.position().subtract(position()).multiply(1, 0, 1);
				double d = to.length();
				Vec3 v = d < 0.4 ? Vec3.ZERO : to.scale(0.26 / d);
				setDeltaMovement(v.x, getDeltaMovement().y, v.z);
				turn(t.position(), 20);
				if (age % 12 == 0) {
					for (LivingEntity e : victims(1.9)) {
						HeliodorEntity.strike(e, damageSources().indirectMagic(this, this), 4);
					}
				}
				if (age >= MIST_TIME) {
					smoke(level, position());
					stun(40); // forming again takes all she has
				}
			}
			case HEADLESS -> headless(level);
			default -> done(10);
		}
	}

	/** {@code t} gets the dead of the whole court; also what follows when Emerald has frozen somebody. */
	private void raise(ServerLevel level, LivingEntity t) {
		int n = Math.min(10, 4 + 2 * Math.max(0, victims(30).size() - 1));
		double turn = random.nextDouble() * Math.PI * 2;
		for (int i = 0; i < n; i++) {
			double a = turn + i * Math.PI * 2 / n, r = 4.5 + random.nextDouble() * 3;
			DamnedSoulEntity s = DamnedSoulEntity.rise(level, IncursionDoomEntity.floor(level, t.position().add(Math.cos(a) * r, 0.5, Math.sin(a) * r)), this, false);
			if (s != null) {
				s.carries();
			}
		}
	}

	/** Nothing to see with: she runs at the last thing she heard. */
	private void headless(ServerLevel level) {
		if (age >= HEADLESS_TIME) {
			goDown(level);
			return;
		}
		double loud = 0;
		Vec3 from = null;
		for (Player p : level.players()) {
			if (p.isSpectator() || !com.projecthero.mod.event.boss.BossTargets.isPlayerVictim(this, p) || p.distanceToSqr(this) > 30 * 30) {
				continue;
			}
			Vec3 was = were.put(p.getUUID(), p.position());
			double noise = was == null ? 0 : was.distanceTo(p.position()) * (p.isCrouching() ? 0 : 1);
			if (p.swinging) {
				noise = Math.max(noise, 0.25);
			}
			noise = noise < 0.04 ? 0 : noise / (4 + p.distanceTo(this));
			if (noise > loud) {
				loud = noise;
				from = p.position();
			}
		}
		if (from != null) {
			heard = from;
		}
		if (heard != null) {
			turn(heard, 30);
			if (age % 3 == 0) {
				getNavigation().moveTo(heard.x, heard.y, heard.z, 1.75);
			}
			if (heard.distanceToSqr(position()) < 1.5) {
				heard = null;
			}
		} else if (age % 40 == 0) { // round about, listening
			getNavigation().moveTo(getX() + random.nextInt(13) - 6, getY(), getZ() + random.nextInt(13) - 6, 0.9);
		}
		if (--nextHit <= 0) {
			List<LivingEntity> near = victims(2.4);
			near.removeIf(e -> e instanceof Player p && p.isCrouching() && !p.swinging);
			if (!near.isEmpty()) {
				nextHit = 18;
				swing(net.minecraft.world.InteractionHand.MAIN_HAND);
				turn(near.get(0).position(), 360);
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.7f);
				near.forEach(e -> HeliodorEntity.strike(e, damageSources().mobAttack(this), 9));
			}
		}
		if (age % 6 == 0) {
			DoomFx.forced(level, ParticleTypes.SOUL_FIRE_FLAME, position().add(0, 1.6, 0), 3, 0.15, 0.02);
		}
	}

	/** What a soul brought back to her. */
	void fed(ServerLevel level) {
		if (!down() && action() != HEADLESS) {
			heal(getMaxHealth() * 0.04f);
			DoomFx.forced(level, BLUE, position().add(0, 1.2, 0), 12, 0.4, 0.05);
			sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 0.7f);
		}
	}

	@Override
	protected boolean falls(ServerLevel level) {
		if (action() == HEADLESS) {
			return true;
		}
		if (lostHead) { // a second time she just goes down
			return true;
		}
		lostHead = true;
		setHealth(getMaxHealth() * 0.2f);
		begin(level, HEADLESS, null);
		return false;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return (action() != MIST || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurt(source, amount);
	}

	@Override
	public boolean isPickable() {
		return action() != MIST && super.isPickable();
	}

	@Override
	protected void clear(ServerLevel level) {
		level.getEntitiesOfClass(DamnedSoulEntity.class, getBoundingBox().inflate(64), s -> s.of(this)).forEach(DamnedSoulEntity::fall);
	}
}
