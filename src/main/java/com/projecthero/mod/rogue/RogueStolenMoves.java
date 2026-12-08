package com.projecthero.mod.rogue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.mutant.MutantAwakening;
import com.projecthero.mod.quirk.fx.QuirkFx;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 the shapes a stolen move comes in: a ray, a cone, a burst around her or at a point, a lunge, a channel, a boost. The hits are
 * Rogue's own ({@link Rogue#hit}), so a stolen move needs nothing from the power it came from but its looks.
 */
final class RogueStolenMoves {
	private static final List<Channel> CHANNELS = new ArrayList<>();

	private static final class Channel {
		ServerPlayer p;
		int age;
		int length;
		IntConsumer each;
		Runnable end;
	}

	static final BiConsumer<ServerPlayer, LivingEntity> NOTHING = (p, e) -> {
	};

	private RogueStolenMoves() {
	}

	static void clearSessionState() {
		CHANNELS.clear();
	}

	/** Runs {@code each} every tick for {@code length} ticks, then {@code end} (always, also when she dies or is stopped). */
	static void channel(ServerPlayer p, int length, IntConsumer each, Runnable end) {
		Channel c = new Channel();
		c.p = p;
		c.length = length;
		c.each = each;
		c.end = end;
		CHANNELS.add(c);
	}

	static void channel(ServerPlayer p, int length, IntConsumer each) {
		channel(p, length, each, () -> {
		});
	}

	static boolean able(ServerPlayer p) {
		return p.isAlive() && !p.isRemoved() && !p.hasDisconnected() && Rogue.hasPower(p) && !PowerSuppression.isSuppressed(p);
	}

	static void tickChannels() {
		for (Channel c : List.copyOf(CHANNELS)) {
			if (c.age >= c.length || !able(c.p)) {
				CHANNELS.remove(c);
				c.end.run();
			} else {
				c.each.accept(c.age++);
			}
		}
	}

	// ---------------------------------------------------------------- looks

	static ServerLevel lvl(ServerPlayer p) {
		return p.serverLevel();
	}

	static Vec3 hand(ServerPlayer p) {
		return AbilityHelpers.handPosition(p);
	}

	/** To everyone who could see it, her included. */
	static void send(ServerPlayer p, CustomPacketPayload payload) {
		for (ServerPlayer v : lvl(p).players()) {
			if (v.distanceToSqr(p) < 128 * 128 && ServerPlayNetworking.canSend(v, payload.type())) {
				ServerPlayNetworking.send(v, payload);
			}
		}
	}

	static void sound(ServerPlayer p, SoundEvent s, float pitch) {
		Rogue.sound(p, s, 1f, pitch);
	}

	static void light(ServerPlayer p, Vec3 a, Vec3 b, int rgb, float size) {
		ribbon(p, a, b, QuirkFx.RIBBON_LIGHT, 0xFFFFFF, rgb, size);
	}

	static void ribbon(ServerPlayer p, Vec3 a, Vec3 b, int style, int in, int out, float size) {
		QuirkFx.ribbon(lvl(p), a, b).style(style).colours(in, out).size(size).life(10).spawn();
	}

	static void ring(ServerPlayer p, Vec3 at, int rgb, float size) {
		QuirkFx.ring(lvl(p), at).style(QuirkFx.RING_SHOCK).colours(0xFFFFFF, rgb).size(size).life(12).spawn();
	}

	static void puff(ServerPlayer p, Vec3 at, ParticleOptions what, int n, double spread) {
		lvl(p).sendParticles(what, at.x, at.y, at.z, n, spread, spread * 0.6, spread, 0.04);
	}

	static void boom(ServerPlayer p, Vec3 at, double size) {
		puff(p, at, size > 3 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, 1, 0);
	}

	static ParticleOptions dust(int rgb) {
		return MutantAwakening.dust(rgb, 1.4f);
	}

	// ---------------------------------------------------------------- shapes

	/** Where a straight shot ends: the first wall. */
	static Vec3 wall(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		return lvl(p).clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
	}

	/** Everyone along her look, nearest first; {@code width} is how far off the line still counts. */
	static List<LivingEntity> along(ServerPlayer p, Vec3 end, double width) {
		Vec3 eye = p.getEyePosition();
		List<LivingEntity> out = new ArrayList<>(lvl(p).getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(width + 1), e -> {
			AABB box = e.getBoundingBox().inflate(width);
			return HeroTargets.canHarm(p, e) && (box.contains(eye) || box.clip(eye, end).isPresent());
		}));
		out.sort(Comparator.comparingDouble(p::distanceToSqr));
		return out;
	}

	static LivingEntity aimed(ServerPlayer p, double range) {
		List<LivingEntity> line = along(p, wall(p, range), 0.6);
		return line.isEmpty() ? null : line.get(0);
	}

	/** A shot straight ahead. Stops at the first creature unless it pierces. {@code look} draws from her hand to where it ended. */
	static Consumer<ServerPlayer> ray(double range, double width, boolean pierce, float damage, BiConsumer<ServerPlayer, Vec3> look,
			BiConsumer<ServerPlayer, LivingEntity> then) {
		return p -> {
			Vec3 end = wall(p, range);
			for (LivingEntity e : along(p, end, width)) {
				if (Rogue.hit(p, e, damage)) {
					then.accept(p, e);
				}
				if (!pierce) {
					end = e.getBoundingBox().getCenter();
					break;
				}
			}
			look.accept(p, end);
		};
	}

	/** Everything in front of her. */
	static Consumer<ServerPlayer> cone(double range, double minDot, float damage, double knock, Consumer<ServerPlayer> look,
			BiConsumer<ServerPlayer, LivingEntity> then) {
		return p -> {
			look.accept(p);
			for (LivingEntity e : AbilityHelpers.enemiesAround(p, p.getEyePosition(), range)) {
				Vec3 to = e.getBoundingBox().getCenter().subtract(p.getEyePosition());
				if (to.normalize().dot(p.getLookAngle()) >= minDot && p.hasLineOfSight(e)) {
					strike(p, e, damage, knock, p.position(), then);
				}
			}
		};
	}

	/** Everything around her. */
	static Consumer<ServerPlayer> around(double radius, float damage, double knock, Consumer<ServerPlayer> look,
			BiConsumer<ServerPlayer, LivingEntity> then) {
		return p -> {
			look.accept(p);
			burst(p, p.position().add(0, 0.5, 0), radius, damage, knock, then);
		};
	}

	/** A burst where she looks: at the feet of the creature she aims at, or on the block. */
	static Consumer<ServerPlayer> at(double range, double radius, float damage, double knock, BiConsumer<ServerPlayer, Vec3> look,
			BiConsumer<ServerPlayer, LivingEntity> then) {
		return p -> {
			LivingEntity first = aimed(p, range);
			Vec3 at = first == null ? wall(p, range) : first.position();
			look.accept(p, at);
			burst(p, at, radius, damage, knock, then);
		};
	}

	static void burst(ServerPlayer p, Vec3 at, double radius, float damage, double knock, BiConsumer<ServerPlayer, LivingEntity> then) {
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, at, radius)) {
			strike(p, e, damage, knock, at, then);
		}
	}

	private static void strike(ServerPlayer p, LivingEntity e, float damage, double knock, Vec3 from, BiConsumer<ServerPlayer, LivingEntity> then) {
		if (Rogue.hit(p, e, damage)) {
			if (knock > 0 && !Rogue.isBoss(e)) {
				AbilityHelpers.knockbackFrom(e, from, knock);
			}
			then.accept(p, e);
		}
	}

	/** One blow at arm's length. */
	static Consumer<ServerPlayer> blow(float damage, double knock, Consumer<ServerPlayer> look, BiConsumer<ServerPlayer, LivingEntity> then) {
		return cone(4.5, 0.6, damage, knock, look, then);
	}

	/** {@code n} blows, one every {@code every} ticks. */
	static Consumer<ServerPlayer> flurry(int n, int every, float each, Consumer<ServerPlayer> look) {
		Consumer<ServerPlayer> one = blow(each, 0, look, NOTHING);
		return p -> channel(p, n * every, age -> {
			if (age % every == 0) {
				one.accept(p);
			}
		});
	}

	/** Throws her forward; everyone she passes is hit once. */
	static Consumer<ServerPlayer> lunge(double speed, int ticks, float damage, Consumer<ServerPlayer> look) {
		return p -> {
			Vec3 dir = p.getLookAngle();
			Set<UUID> hit = new HashSet<>();
			channel(p, ticks, age -> {
				p.setDeltaMovement(dir.scale(speed));
				p.hurtMarked = true;
				p.resetFallDistance();
				look.accept(p);
				for (LivingEntity e : AbilityHelpers.enemiesAround(p, p.position().add(0, 0.9, 0), 1.8)) {
					if (hit.add(e.getUUID())) {
						strike(p, e, damage, 0.5, p.position(), NOTHING);
					}
				}
			});
		};
	}

	/** Healing and effects for herself. */
	static Consumer<ServerPlayer> self(float heal, int rgb, MobEffectInstance... effects) {
		return p -> {
			p.heal(heal);
			for (MobEffectInstance e : effects) {
				p.addEffect(new MobEffectInstance(e));
			}
			puff(p, p.position().add(0, 1, 0), dust(rgb), 24, 0.5);
			sound(p, net.minecraft.sounds.SoundEvents.ILLUSIONER_CAST_SPELL, 1.4f);
		};
	}

	static MobEffectInstance fx(Holder<MobEffect> effect, int seconds, int amplifier) {
		return new MobEffectInstance(effect, seconds * 20, amplifier, false, true, true);
	}

	/** An effect on whoever was hit; bosses shrug it off. */
	static BiConsumer<ServerPlayer, LivingEntity> give(MobEffectInstance... effects) {
		return (p, e) -> {
			if (!Rogue.isBoss(e)) {
				for (MobEffectInstance i : effects) {
					e.addEffect(new MobEffectInstance(i), p);
				}
			}
		};
	}

	static BiConsumer<ServerPlayer, LivingEntity> burn(int seconds) {
		return (p, e) -> e.igniteForSeconds(seconds);
	}

	static BiConsumer<ServerPlayer, LivingEntity> up(double speed) {
		return (p, e) -> {
			if (!Rogue.isBoss(e)) {
				AbilityHelpers.push(e, new Vec3(0, speed, 0));
			}
		};
	}

	/** Dragged toward her. */
	static final BiConsumer<ServerPlayer, LivingEntity> PULL = (p, e) -> {
		if (!Rogue.isBoss(e)) {
			AbilityHelpers.push(e, p.position().subtract(e.position()).scale(0.15).add(0, 0.25, 0));
		}
	};
}
