package com.projecthero.mod.space.suit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.item.OxygenTankItem;
import com.projecthero.mod.space.oxygen.SpaceOxygen;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the Space Suit. v0.18.11 (user: "make it so that anyone can wear the space suits please even if you have powers"): for
 * everyone, also while a power is active ({@link #isPiece}). The old Space Helmet is its head; the rest is the chestpiece (air pack and
 * jetpack), the leggings and the magnetic boots.
 *
 * <ul>
 *   <li><b>All four pieces</b>: a third of the air use ({@link #AIR_DIVISOR}), a built-in {@link #RESERVE} used when the tanks are
 *       empty, and no freezing. Not endless air: that stays the Star Alloy armour's.</li>
 *   <li><b>The chestpiece</b>: weak jets, in the space dimensions only. The wearer's client flies them ({@code SpaceSuitClient}) and
 *       reports which ones burn ({@link JetPayload}); the server keeps the fuel and shows the puffs to everyone ({@link #THRUST}).</li>
 *   <li><b>The boots</b>: within {@link #MAGNET_REACH} of a block in space they pull you onto it, so you can walk on an asteroid
 *       and stand firm on the ring. Jumping still breaks free.</li>
 * </ul>
 */
public final class SpaceSuit {
	/** One tick of air lasts this many ticks in a full suit: a 4 minute tank lasts 12. */
	public static final int AIR_DIVISOR = 3;
	/** The built-in reserve in ticks of air (100 s, so 5 minutes in the suit). */
	public static final int RESERVE = 20 * 100;
	/** Reserve back per tick in breathable air (full in 20 s). */
	public static final int RESERVE_REFILL = 5;

	/** {@link #THRUST} bits. */
	public static final int UP = 1, BRAKE = 2, MOVE = 4;
	/** Fuel per tick: lifting in low gravity (5 s of it), steering in space (15 s), braking (10 s). */
	public static final float LIFT_COST = 1f / 100, STEER_COST = 1f / 300, BRAKE_COST = 1f / 200;
	/** Ticks after the jets stop before they recharge; a recharge by itself takes 20 s, from a tank or in fresh air 6 s. */
	public static final int RECHARGE_DELAY = 20;
	public static final float RECHARGE_SLOW = 1f / 400, RECHARGE_FAST = 1f / 120;
	/** Air a fast recharge takes from a tank every 3 ticks (a whole charge costs 10 s of it). */
	private static final int RECHARGE_AIR = 5;

	/** Jet pushes in blocks per tick, and the speeds they stop at. */
	public static final double LIFT = 0.022, LIFT_MAX = 0.2, STEER = 0.018, STEER_MAX = 0.6, SINK = 0.14;

	public static final double MAGNET_REACH = 1.3, MAGNET_GRAVITY = 0.6;

	/** The wearer's reserve (ticks of air) and jet fuel (0..1). */
	public record State(int reserve, float fuel) {
		public static final State FULL = new State(RESERVE, 1f);
		static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("reserve").forGetter(State::reserve),
				Codec.FLOAT.fieldOf("fuel").forGetter(State::fuel)).apply(i, State::new));
		static final StreamCodec<FriendlyByteBuf, State> STREAM = StreamCodec.of((b, s) -> {
			b.writeVarInt(s.reserve);
			b.writeFloat(s.fuel);
		}, b -> new State(b.readVarInt(), b.readFloat()));
	}

	/** Absent = full, so nobody without a used suit carries it. */
	public static final AttachmentType<State> STATE = AttachmentRegistry.create(ProjectHeroMod.id("space_suit"),
			b -> b.persistent(State.CODEC).syncWith(State.STREAM, AttachmentSyncPredicate.targetOnly()));
	/** Which jets burn right now; absent = none. */
	public static final AttachmentType<Integer> THRUST = AttachmentRegistry.create(ProjectHeroMod.id("space_suit_thrust"),
			b -> b.syncWith(StreamCodec.<FriendlyByteBuf, Integer>of((buf, v) -> buf.writeByte(v), buf -> (int) buf.readByte()),
					AttachmentSyncPredicate.all()));
	/** Ticks since the jets last burned (server only). */
	private static final AttachmentType<Integer> IDLE = AttachmentRegistry.create(ProjectHeroMod.id("space_suit_idle"), b -> {
	});

	public static Item CHESTPLATE, LEGGINGS, BOOTS;
	public static SoundEvent JET, BREATH, CLAMP;

	private SpaceSuit() {
	}

	public static void initialize() {
		CHESTPLATE = register("space_suit_chestplate", ArmorItem.Type.CHESTPLATE);
		LEGGINGS = register("space_suit_leggings", ArmorItem.Type.LEGGINGS);
		BOOTS = register("space_suit_boots", ArmorItem.Type.BOOTS);
		JET = sound("space_suit_jet");
		BREATH = sound("space_suit_breath");
		CLAMP = sound("space_suit_clamp");
		PayloadTypeRegistry.playC2S().register(JetPayload.TYPE, JetPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(JetPayload.TYPE, (payload, ctx) -> setThrust(ctx.player(), payload.thrust()));
	}

	private static Item register(String path, ArmorItem.Type type) {
		Item i = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(path), new SpaceSuitItem(SpaceItems.SPACE_SUIT, type,
				new Item.Properties().stacksTo(1).durability(type.getDurability(18)), path));
		SpaceItems.ALL.add(i);
		return i;
	}

	public static SoundEvent sound(String name) {
		var id = ProjectHeroMod.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	// ---------------------------------------------------------------- what is worn

	/** v0.18.11: one of the four pieces. No power and no transformation takes these off ({@code TransformArmourLock}). */
	public static boolean isPiece(ItemStack s) {
		return s.is(SpaceItems.SPACE_HELMET) || s.is(CHESTPLATE) || s.is(LEGGINGS) || s.is(BOOTS);
	}

	public static boolean chest(LivingEntity e) {
		return e.getItemBySlot(EquipmentSlot.CHEST).is(CHESTPLATE);
	}

	public static boolean helmet(LivingEntity e) {
		return e.getItemBySlot(EquipmentSlot.HEAD).is(SpaceItems.SPACE_HELMET);
	}

	/** All four pieces: sealed. */
	public static boolean full(LivingEntity e) {
		return chest(e) && helmet(e) && e.getItemBySlot(EquipmentSlot.LEGS).is(LEGGINGS) && e.getItemBySlot(EquipmentSlot.FEET).is(BOOTS);
	}

	public static State state(Player p) {
		State s = p.getAttached(STATE);
		return s == null ? State.FULL : s;
	}

	public static void setState(Player p, State s) {
		if (!s.equals(state(p))) {
			p.setAttached(STATE, s.equals(State.FULL) ? null : s);
		}
	}

	public static int thrust(Player p) {
		Integer t = p.getAttached(THRUST);
		return t == null ? 0 : t;
	}

	// ---------------------------------------------------------------- the boots

	/** The boots hold this player to a block under them (space and the ring only: planets have their own pull). */
	public static boolean magnetised(Entity e) {
		if (!(e instanceof Player p) || !SpaceDimensions.isSpace(p.level().dimension()) || !p.getItemBySlot(EquipmentSlot.FEET).is(BOOTS)
				|| p.getAbilities().flying || p.isFallFlying() || p.isPassenger() || p.isSpectator() || p.isInWater()) {
			return false;
		}
		return p.level().getBlockCollisions(p, p.getBoundingBox().expandTowards(0, -MAGNET_REACH, 0)).iterator().hasNext();
	}

	// ---------------------------------------------------------------- the jets

	/** Whether the jets can work here at all (either side): the chestpiece, a space dimension, and no other way of flying. */
	public static boolean jetsReady(Player p) {
		return chest(p) && SpaceDimensions.isSpaceRelated(p.level().dimension()) && !p.getAbilities().flying && !p.isFallFlying() && !p.isPassenger()
				&& !p.isInWater() && !p.isSpectator() && !p.isSleeping() && p.isAlive();
	}

	/** Steering in space: {@code v} pushed along {@code dir} (a unit vector), never past {@link #STEER_MAX} that way. */
	public static Vec3 steer(Vec3 v, Vec3 dir) {
		double along = v.dot(dir);
		return along >= STEER_MAX ? v : v.add(dir.scale(Math.min(STEER, STEER_MAX - along)));
	}

	/** Braking in space: straight to a stop. */
	public static Vec3 brake(Vec3 v) {
		double s = v.length();
		return s <= STEER * 1.5 ? Vec3.ZERO : v.scale((s - STEER * 1.5) / s);
	}

	/** The vertical speed while lifting in low gravity ({@code g} per tick). */
	public static double lift(double vy, double g) {
		return vy >= LIFT_MAX ? vy : Math.min(LIFT_MAX, vy + g + LIFT);
	}

	/** The vertical speed while braking a fall. */
	public static double sink(double vy, double g) {
		return vy >= -SINK ? vy : Math.min(-SINK, vy + g + LIFT * 2);
	}

	/** The wearer's client says which jets burn. */
	public static void setThrust(ServerPlayer p, int bits) {
		int t = jetsReady(p) && state(p).fuel() > 0f ? bits & (UP | BRAKE | MOVE) : 0;
		if (t != thrust(p)) {
			p.setAttached(THRUST, t == 0 ? null : t);
		}
	}

	// ---------------------------------------------------------------- the server tick (from SpaceOxygen.tick)

	/** {@code air}: there is air to breathe here. */
	public static void tick(ServerPlayer p, boolean air) {
		int thrust = thrust(p);
		if (!chest(p)) {
			if (thrust != 0) {
				p.setAttached(THRUST, null);
			}
			return;
		}
		State s = state(p);
		if (thrust != 0 && (!jetsReady(p) || s.fuel() <= 0f)) {
			setThrust(p, 0);
			thrust = 0;
		}
		if (thrust == 0 && s.equals(State.FULL)) {
			return;
		}
		int reserve = air ? Math.min(RESERVE, s.reserve() + RESERVE_REFILL) : s.reserve();
		float fuel = s.fuel();
		if (thrust != 0) {
			p.setAttached(IDLE, 0);
			boolean space = SpaceDimensions.isSpace(p.level().dimension()) && !SpaceBodies.inRingZone(p.getX(), p.getY(), p.getZ());
			fuel -= (thrust & (UP | MOVE)) != 0 ? space ? STEER_COST : LIFT_COST : BRAKE_COST;
			// the server's own idea of the fall knows nothing of the jets: take the speed the client really has
			p.resetFallDistance();
			p.setDeltaMovement(p.getKnownMovement());
		} else {
			int idle = p.getAttachedOrElse(IDLE, RECHARGE_DELAY) + 1;
			p.setAttached(IDLE, Math.min(idle, RECHARGE_DELAY));
			if (fuel < 1f && idle >= RECHARGE_DELAY) {
				boolean fast = air;
				if (!air) {
					ItemStack tank = emptiestTank(p.getInventory());
					fast = !tank.isEmpty();
					if (fast && p.tickCount % 3 == 0) {
						OxygenTankItem.setCharge(tank, OxygenTankItem.charge(tank) - RECHARGE_AIR);
					}
				}
				fuel += fast ? RECHARGE_FAST : RECHARGE_SLOW;
			}
		}
		setState(p, new State(reserve, Math.max(0f, Math.min(1f, fuel))));
	}

	// ---------------------------------------------------------------- the air (from SpaceOxygen.tick)

	/** Ticks of air in every tank carried, plus the reserve. */
	public static int air(ServerPlayer p) {
		int n = state(p).reserve();
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack t = inv.getItem(i);
			if (t.is(SpaceItems.OXYGEN_TANK)) {
				n += OxygenTankItem.charge(t);
			}
		}
		return n;
	}

	/** What {@link #air} would be with everything full. */
	public static int airCapacity(ServerPlayer p) {
		return RESERVE + OxygenTankItem.CAPACITY * p.getInventory().countItem(SpaceItems.OXYGEN_TANK);
	}

	/** One tick of breathing: one tick of air in {@link #AIR_DIVISOR}, from the emptiest tank that has any, the reserve last. */
	public static void breathe(ServerPlayer p) {
		if (p.tickCount % AIR_DIVISOR != 0) {
			return;
		}
		ItemStack tank = emptiestTank(p.getInventory());
		if (!tank.isEmpty()) {
			OxygenTankItem.setCharge(tank, OxygenTankItem.charge(tank) - 1);
		} else {
			State s = state(p);
			setState(p, new State(Math.max(0, s.reserve() - 1), s.fuel()));
		}
	}

	/** The tank with the least air that still has some, so they empty one after another. */
	public static ItemStack emptiestTank(Inventory inv) {
		ItemStack best = ItemStack.EMPTY;
		int least = Integer.MAX_VALUE;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			int c = s.is(SpaceItems.OXYGEN_TANK) ? OxygenTankItem.charge(s) : 0;
			if (c > 0 && c < least) {
				best = s;
				least = c;
			}
		}
		return best;
	}

	/** Seconds {@code airTicks} of air last in the suit (the HUD, tests). */
	public static int seconds(int airTicks) {
		return airTicks * AIR_DIVISOR / 20;
	}

	/** Fills every tank carried, the reserve and the jets, with at most {@code store} ticks of air. Returns the air used. */
	public static int fill(ServerPlayer p, int store) {
		int used = 0;
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack t = inv.getItem(i);
			if (t.is(SpaceItems.OXYGEN_TANK)) {
				int take = Math.min(store - used, OxygenTankItem.CAPACITY - OxygenTankItem.charge(t));
				if (take > 0) {
					OxygenTankItem.setCharge(t, OxygenTankItem.charge(t) + take);
					used += take;
				}
			}
		}
		if (chest(p)) {
			State s = state(p);
			int take = Math.min(store - used, RESERVE - s.reserve());
			used += take;
			setState(p, new State(s.reserve() + take, 1f));
		}
		return used;
	}

	/** Air everything this player carries could still take. */
	public static int room(ServerPlayer p) {
		int n = chest(p) ? RESERVE - state(p).reserve() : 0;
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack t = inv.getItem(i);
			if (t.is(SpaceItems.OXYGEN_TANK)) {
				n += OxygenTankItem.CAPACITY - OxygenTankItem.charge(t);
			}
		}
		return n;
	}

	/** Enough air round the wearer to refill the pack? */
	public static boolean breathable(float thin) {
		return thin < SpaceOxygen.TANK_THRESHOLD;
	}
}
