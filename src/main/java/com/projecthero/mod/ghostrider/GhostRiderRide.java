package com.projecthero.mod.ghostrider;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.ghostrider.entity.HellCycleEntity;
import com.projecthero.mod.ghostrider.network.GhostRiderFxPayload;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 V: <b>Possess Ride</b>. A horse (donkey, mule, camel), boat or minecart becomes a burning hell version of itself for as long as
 * he sits on it: fast, unhurt, over water and lava, up a block, a trail of fire behind it, and it runs enemies down.
 *
 * <p>It stays the very same entity: nothing about it is rewritten, it only carries {@link #POSSESSED} (synced, never saved) and transient
 * modifiers (never saved either), so its chest, saddle, armour, name and owner cannot be lost, and a server that stops or crashes simply
 * loads it as it was. The movement side is in the {@code Possessed*Mixin}s, on whichever side moves it.
 */
public final class GhostRiderRide {
	/** On a possessed ride: its rider's entity id. */
	public static final AttachmentType<Integer> POSSESSED = AttachmentRegistry.create(ProjectHeroMod.id("possessed_ride"),
			builder -> builder.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
	/** On a ride he just let go: nothing hurts it until this game time (it may be standing in his own fire). */
	private static final AttachmentType<Long> LET_GO = AttachmentRegistry.create(ProjectHeroMod.id("possessed_ride_let_go"));

	private static final ResourceLocation SPEED_ID = ProjectHeroMod.id("possessed_speed"), JUMP_ID = ProjectHeroMod.id("possessed_jump"),
			STEP_ID = ProjectHeroMod.id("possessed_step");

	private static final class Possession {
		final Entity ride;
		Vec3 safe, last;
		final Map<Integer, Long> rammed = new HashMap<>();

		Possession(Entity ride) {
			this.ride = ride;
			this.safe = ride.position();
			this.last = ride.position();
		}
	}

	private static final Map<UUID, Possession> RIDES = new ConcurrentHashMap<>();

	private GhostRiderRide() {
	}

	static void initialize() {
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> server.getPlayerList().getPlayers().forEach(p -> release(p, false)));
	}

	static void clearSessionState() {
		RIDES.clear();
	}

	/** Is this ride burning under a Ghost Rider? (Both sides.) */
	public static boolean possessed(Entity e) {
		return e.hasAttached(POSSESSED);
	}

	/** Nothing can hurt it: possessed, or only just let go. */
	public static boolean shielded(Entity e) {
		if (e.hasAttached(POSSESSED)) {
			return true;
		}
		Long until = e.getAttached(LET_GO);
		return until != null && e.level().getGameTime() < until;
	}

	/** Sitting on a ride he possessed? (Both sides.) */
	public static boolean riding(Player p) {
		return p.getVehicle() != null && possessed(p.getVehicle());
	}

	/** The kinds of ride he can take. */
	private static boolean rideable(Entity e) {
		return e.isAlive() && (e instanceof AbstractHorse h && !(h instanceof Llama) && !h.isBaby() || e instanceof Boat
				|| e instanceof AbstractMinecart c && c.getMinecartType() == AbstractMinecart.Type.RIDEABLE);
	}

	/** V. */
	public static void key(ServerPlayer p) {
		if (RIDES.containsKey(p.getUUID())) {
			release(p, true);
			return;
		}
		Entity ride = p.getVehicle();
		if (ride == null) {
			HitResult hit = ProjectileUtil.getHitResultOnViewVector(p, e -> e != p && e.isPickable() && rideable(e), GhostRiderConfig.POSSESS_RANGE);
			ride = hit instanceof EntityHitResult ehr ? ehr.getEntity() : null;
		} else if (!rideable(ride)) {
			GhostRider.say(p, "message.projecthero.ghost_rider.cycle_busy", ChatFormatting.GRAY);
			return;
		}
		if (ride == null) {
			GhostRider.say(p, "message.projecthero.ghost_rider.no_ride", ChatFormatting.GRAY);
			return;
		}
		possess(p, ride);
	}

	/** Takes {@code ride} if it is his to take: never someone else's pet, nor a ride with anybody else on it. */
	public static boolean possess(ServerPlayer p, Entity ride) {
		if (!rideable(ride) || RIDES.containsKey(p.getUUID())) {
			return false;
		}
		if (ride instanceof AbstractHorse h && h.getOwnerUUID() != null && !h.getOwnerUUID().equals(p.getUUID())) {
			GhostRider.say(p, "message.projecthero.ghost_rider.ride_owned", ChatFormatting.GRAY);
			return false;
		}
		if (possessed(ride) || ride.getPassengers().stream().anyMatch(e -> e != p)) {
			GhostRider.say(p, "message.projecthero.ghost_rider.ride_taken", ChatFormatting.GRAY);
			return false;
		}
		if (GhostRiderChain.busy(p) || !GhostRiderAbilities.begin(p, GhostRiderAbilities.POSSESS, GhostRiderConfig.POSSESS_COST)) {
			return false;
		}
		ride.setAttached(POSSESSED, p.getId()); // (before he is on it: his client must know what it is by then)
		if (p.getVehicle() != ride && !p.startRiding(ride, true)) {
			ride.removeAttached(POSSESSED);
			return false;
		}
		GhostRiderAbilities.cooldown(p, GhostRiderAbilities.POSSESS, GhostRiderConfig.POSSESS_COOLDOWN);
		RIDES.put(p.getUUID(), new Possession(ride));
		ride.removeAttached(LET_GO);
		if (ride instanceof AbstractHorse h) {
			h.setEating(false);
			raise(h, Attributes.MOVEMENT_SPEED, SPEED_ID, GhostRiderConfig.POSSESS_HORSE_SPEED);
			raise(h, Attributes.JUMP_STRENGTH, JUMP_ID, GhostRiderConfig.POSSESS_HORSE_JUMP);
			raise(h, Attributes.STEP_HEIGHT, STEP_ID, GhostRiderConfig.POSSESS_HORSE_STEP);
			h.makeMad(); // it rears up screaming as the fire takes it
		}
		GhostRider.setAnim(p, GhostRiderState.ANIM_POSSESS);
		ServerLevel level = GhostRiderAbilities.level(p);
		Vec3 at = ride.position();
		if (ride.onGround()) {
			GhostRiderFxPayload.send(level, GhostRiderFxPayload.crack(p), at, p.getYRot(), 2.4);
		}
		level.sendParticles(GhostRider.flame(p), at.x, at.y + 0.6, at.z, 60, 0.7, 0.5, 0.7, 0.08);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.3, at.z, 6, 0.6, 0.2, 0.6, 0.0);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.3f, 0.5f);
		level.playSound(null, at.x, at.y, at.z, ride instanceof AbstractHorse ? SoundEvents.SKELETON_HORSE_DEATH : SoundEvents.RAVAGER_ROAR,
				SoundSource.PLAYERS, 0.9f, 0.6f);
		GhostRider.say(p, "message.projecthero.ghost_rider.possessed", ChatFormatting.GOLD);
		return true;
	}

	/** Raises the ride's own value to {@code to} (one that is better already keeps its own). */
	private static void raise(LivingEntity e, Holder<Attribute> attribute, ResourceLocation id, double to) {
		AttributeInstance a = e.getAttribute(attribute);
		if (a != null) {
			a.removeModifier(id);
			if (a.getValue() < to) {
				a.addTransientModifier(new AttributeModifier(id, to - a.getValue(), AttributeModifier.Operation.ADD_VALUE));
			}
		}
	}

	private static void lower(LivingEntity e, Holder<Attribute> attribute, ResourceLocation id) {
		AttributeInstance a = e.getAttribute(attribute);
		if (a != null) {
			a.removeModifier(id);
		}
	}

	/** Gives the ride back as it was: out of the fire, on safe ground, and nothing hurts it for a few seconds more. */
	public static void release(ServerPlayer p, boolean asked) {
		Possession r = RIDES.remove(p.getUUID());
		if (r == null) {
			return;
		}
		Entity ride = r.ride;
		ride.removeAttached(POSSESSED);
		if (ride instanceof AbstractHorse h) {
			lower(h, Attributes.MOVEMENT_SPEED, SPEED_ID);
			lower(h, Attributes.JUMP_STRENGTH, JUMP_ID);
			lower(h, Attributes.STEP_HEIGHT, STEP_ID);
		}
		ride.clearFire();
		ride.resetFallDistance();
		if (!ride.isRemoved()) {
			ride.setAttached(LET_GO, ride.level().getGameTime() + GhostRiderConfig.POSSESS_LET_GO_TICKS);
			if (!settled(ride)) {
				ride.setDeltaMovement(Vec3.ZERO);
				ride.teleportTo(r.safe.x, r.safe.y, r.safe.z);
			}
		}
		if (p.getVehicle() == ride) {
			p.stopRiding();
		}
		if (ride.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, ride.getX(), ride.getY() + 0.7, ride.getZ(), 16, 0.6, 0.4, 0.6, 0.02);
			level.playSound(null, ride.getX(), ride.getY(), ride.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 0.8f);
		}
		if (asked) {
			GhostRiderAbilities.cooldown(p, GhostRiderAbilities.POSSESS, GhostRiderConfig.POSSESS_COOLDOWN);
		}
	}

	/** Somewhere the ride can be left: something solid (or water) close under it, and no lava. */
	private static boolean settled(Entity ride) {
		Level level = ride.level();
		for (int i = 0; i <= 3; i++) {
			BlockPos q = ride.blockPosition().below(i);
			FluidState f = level.getFluidState(q);
			if (f.is(FluidTags.LAVA)) {
				return false;
			}
			if (f.is(FluidTags.WATER) || level.getBlockState(q).getBlock() instanceof BaseRailBlock
					|| !level.getBlockState(q).getCollisionShape(level, q).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	static void tick(ServerPlayer p, long now) {
		Possession r = RIDES.get(p.getUUID());
		if (r == null) {
			return;
		}
		Entity ride = r.ride;
		if (!ride.isAlive() || p.getVehicle() != ride || ride.level() != p.level()) {
			release(p, false);
			return;
		}
		ServerLevel level = GhostRiderAbilities.level(p);
		ride.clearFire();
		ride.resetFallDistance();
		ride.setAirSupply(ride.getMaxAirSupply());
		if (ride instanceof AbstractMinecart cart) {
			steer(p, cart);
		}
		if (settled(ride) && (ride.onGround() || ride.isInWater())) {
			r.safe = ride.position();
		}
		Vec3 moved = ride.position().subtract(r.last).multiply(1, 0, 1);
		r.last = ride.position();
		double speed = moved.length();
		Vec3 way = speed > 0.05 ? moved.normalize() : Vec3.ZERO;
		Vec3 back = ride.position().subtract(way.scale(ride.getBbWidth() * 0.7));
		if (now % 2 == 0) {
			level.sendParticles(GhostRider.flame(p), back.x, back.y + 0.15, back.z, speed > 0.1 ? 3 : 1, 0.3, 0.05, 0.3, 0.01);
			if (speed > 0.15 && GhostRider.transformed(p) && ride.onGround()) {
				HellfireGround.lightFloor(p, back.subtract(way.scale(1.0 + speed * 4)));
			}
		}
		if (ride instanceof AbstractHorse && speed > 0.15 && now % 5 == 0) {
			level.playSound(null, ride.getX(), ride.getY(), ride.getZ(), SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 0.6f, 1.1f);
		}
		if (speed >= GhostRiderConfig.POSSESS_RAM_SPEED && speed < 6) {
			ram(p, r, level, way, now);
		}
	}

	/** What the Hell Cycle does to anyone in its way ({@code HellCycleEntity#ram}), a little lighter. */
	private static void ram(ServerPlayer p, Possession r, ServerLevel level, Vec3 way, long now) {
		r.rammed.values().removeIf(at -> at <= now);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, r.ride.getBoundingBox().inflate(0.4, 0.2, 0.4).expandTowards(way.scale(1.2)),
				e -> e != p && e != r.ride && GhostRiderCombat.isHostile(p, e) && e != GhostRiderChain.hookTarget(p))) {
			if (r.rammed.putIfAbsent(e.getId(), now + GhostRiderConfig.RAM_INTERVAL) == null
					&& GhostRiderCombat.strike(p, e, e.position().subtract(way), GhostRiderConfig.POSSESS_RAM_DAMAGE, GhostRiderConfig.RAM_KNOCKBACK, 0.45, 3)) {
				level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.6f);
				GhostRiderCombat.shake(level, e.position(), 0.4f, 6, 8.0);
			}
		}
	}

	/** A minecart runs where he looks while he holds forward: fast on rails, and off them it needs none. */
	private static void steer(ServerPlayer p, AbstractMinecart cart) {
		Vec3 v = cart.getDeltaMovement();
		if (cart.isInLava() || cart.isInWater()) {
			v = new Vec3(v.x, 0.12, v.z);
		}
		Vec3 look = GhostRiderAbilities.flatLook(p);
		if (p.zza > 0f) {
			if (onRails(cart)) {
				v = v.add(look.scale(0.1));
			} else {
				double push = cart.onGround() ? GhostRiderConfig.POSSESS_CART_SPEED * 2 : GhostRiderConfig.POSSESS_CART_SPEED; // (vanilla halves it on the ground)
				v = new Vec3(look.x * push, v.y, look.z * push);
			}
		} else if (p.zza < 0f) {
			v = new Vec3(v.x * 0.8, v.y, v.z * 0.8);
		}
		cart.setDeltaMovement(v);
		cart.hasImpulse = true;
	}

	public static boolean onRails(AbstractMinecart cart) {
		BlockPos at = cart.blockPosition();
		return cart.level().getBlockState(at).getBlock() instanceof BaseRailBlock || cart.level().getBlockState(at.below()).getBlock() instanceof BaseRailBlock;
	}

	/** On something he can fight from: the Hell Cycle or a possessed ride. */
	public static boolean mounted(Player p) {
		return p.getVehicle() instanceof HellCycleEntity || riding(p);
	}
}
