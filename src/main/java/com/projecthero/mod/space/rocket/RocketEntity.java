package com.projecthero.mod.space.rocket;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.SpaceTravel;
import com.projecthero.mod.space.rocket.RocketMath.Phase;
import com.projecthero.mod.space.rocket.RocketMath.Place;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.18.2: the rocket's body ({@link RocketData} is what is remembered). It never uses physics: both sides put it where
 * {@link RocketMath} says for its phase and tick. Built in four stages (engine, fins, hull, cockpit); from stage 4 it seats four.
 */
public class RocketEntity extends Entity implements GeoEntity, HasCustomInventoryScreen {
	public static final int SEATS = 4, COMPLETE = 4;
	/** The seat's height: eyes level with the windshield. */
	public static final double SEAT_Y = 7.9;
	private static final float[] HEIGHTS = { 2, 2, 3.4f, 8.4f, 12.4f };

	private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TICK = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
	/** from place | to place << 4 */
	private static final EntityDataAccessor<Integer> ROUTE = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
	/** The spot it stands on, rises from or comes down to; in the cruise, the line's start. */
	private static final EntityDataAccessor<BlockPos> BASE = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.BLOCK_POS);
	/** In the cruise, the line's end. */
	private static final EntityDataAccessor<BlockPos> END = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.BLOCK_POS);
	private static final EntityDataAccessor<Boolean> ON_PAD = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.BOOLEAN);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	/** Everyone who was aboard at liftoff and hasn't left for good. */
	private final Set<UUID> crew = new LinkedHashSet<>();
	/** Who pressed launch; null when it flies by itself. */
	private UUID launcher;
	/** Where it will land, chosen when the countdown starts. */
	private BlockPos spot;
	private int epoch;
	private boolean ready, moving;
	private UUID packer;
	private int packUntil;
	/** This side's own tick of the phase. */
	private int t;
	private int lastPhase = -1;
	/** Client: when the last part went on, for it dropping into place. */
	public int builtAt = -100;
	/** Client: the engine loop that is playing for this rocket. */
	public Object engineSound;

	public RocketEntity(EntityType<? extends RocketEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(STAGE, COMPLETE).define(PHASE, 0).define(TICK, 0).define(FUEL, 0).define(ROUTE, 0).define(BASE, BlockPos.ZERO).define(END, BlockPos.ZERO).define(ON_PAD, false);
	}

	public int stage() {
		return entityData.get(STAGE);
	}

	public Phase phase() {
		return Phase.byId(entityData.get(PHASE));
	}

	public int phaseTick() {
		return t;
	}

	public int fuel() {
		return entityData.get(FUEL);
	}

	public Place from() {
		return Place.byId(entityData.get(ROUTE) & 15);
	}

	public Place to() {
		return Place.byId(entityData.get(ROUTE) >> 4);
	}

	public BlockPos base() {
		return entityData.get(BASE);
	}

	/** Off the ground. */
	public boolean flying() {
		return phase().ordinal() > Phase.COUNTDOWN.ordinal();
	}

	/** Nobody gets out and nothing gets in: from just before liftoff until it stands again. */
	public boolean sealed() {
		return flying() || phase() == Phase.COUNTDOWN && t >= RocketMath.COUNTDOWN - 10;
	}

	public float thrust(float partial) {
		return RocketMath.thrust(phase(), to(), t + partial);
	}

	public boolean skippable() {
		return phase() == Phase.ASCENT && t >= RocketMath.SKIP_FROM || phase() == Phase.CRUISE || phase() == Phase.DESCENT && t < RocketMath.SKIP_TO;
	}

	/** Where the rocket is {@code tick} ticks into its phase. */
	public Vec3 at(double tick) {
		BlockPos b = base();
		Vec3 ground = ground();
		return switch (phase()) {
			case PARKED, COUNTDOWN -> ground;
			case ASCENT -> ground.add(0, RocketMath.ascent(from(), tick), 0);
			case CRUISE -> Vec3.atCenterOf(b).lerp(Vec3.atCenterOf(entityData.get(END)), RocketMath.cruise(from(), tick));
			case DESCENT -> ground.add(0, RocketMath.descent(to(), tick), 0);
		};
	}

	/** The spot its feet stand on (meaningless in the cruise). */
	public Vec3 ground() {
		BlockPos b = base();
		return new Vec3(b.getX() + 0.5, b.getY() + (entityData.get(ON_PAD) ? LaunchPadBlock.HEIGHT : 0), b.getZ() + 0.5);
	}

	/** The way the nose points in the cruise. */
	public Vec3 heading() {
		return Vec3.atCenterOf(entityData.get(END)).subtract(Vec3.atCenterOf(base())).normalize();
	}

	private RocketData data() {
		return RocketData.get(getServer());
	}

	/** This rocket's record (server). */
	public RocketData.Record rec() {
		return data().get(getUUID());
	}

	/** Takes the record's state: standing where it says. */
	void load(RocketData.Record r) {
		ready = true;
		epoch = r.epoch;
		entityData.set(STAGE, r.stage);
		entityData.set(FUEL, r.fuel);
		entityData.set(BASE, r.base);
		entityData.set(ON_PAD, LaunchPadBlock.complete(level(), r.base));
		setYRot(r.facing * 90f);
		yRotO = getYRot();
		refreshDimensions();
		setPos(at(0));
	}

	private void setPhase(Phase p, int tick) {
		entityData.set(PHASE, p.ordinal());
		entityData.set(TICK, tick);
		lastPhase = p.ordinal();
		t = tick;
	}

	// ---------------------------------------------------------------- tick

	@Override
	public void tick() {
		if (firstTick && level().isClientSide) {
			t = entityData.get(TICK);
			lastPhase = entityData.get(PHASE);
		}
		baseTick();
		if (level().isClientSide) {
			if (lastPhase != entityData.get(PHASE)) {
				lastPhase = entityData.get(PHASE);
				t = entityData.get(TICK);
			} else if (phase() != Phase.PARKED) {
				t++;
				if (Math.abs(t - entityData.get(TICK)) > 24) {
					t = entityData.get(TICK); // the pilot skipped ahead, or the server lagged
				}
			}
		} else if (!serverTick()) {
			return;
		}
		setPos(at(t));
		setDeltaMovement(Vec3.ZERO);
	}

	/** False when this entity is gone. */
	private boolean serverTick() {
		ServerLevel level = (ServerLevel) level();
		RocketData.Record r = rec();
		if (r == null) {
			if (epoch > 0) {
				discard(); // a leftover of a rocket that was packed up
				return false;
			}
			r = data().create(getUUID()); // summoned by a command: adopt it
			r.stage = COMPLETE;
			r.fuel = RocketMath.TANK;
			r.dim = level.dimension();
			r.base = blockPosition();
			load(r);
		}
		if (epoch < r.epoch || r.dim != level.dimension()) {
			discard();
			return false;
		}
		if (phase() == Phase.PARKED) {
			if (r.flying()) {
				setPos(position()); // saved in mid-flight: Rockets.tick finishes the trip
				return true;
			}
			if (!ready) {
				load(r);
			}
			if (tickCount % 10 == 0) {
				settle(level, r);
			}
			return true;
		}
		t++;
		if (t % 10 == 0) {
			entityData.set(TICK, t);
		}
		if (flying()) {
			keepCrew();
			if (crew.isEmpty() && launcher != null) {
				Rockets.finish(getServer(), r); // everyone logged out: it flies on and waits for them there
				return false;
			}
		}
		if (t % 60 == 0 && launcher != null) {
			hold(getServer().getLevel(to().dimension()), spot);
		}
		burn(level);
		switch (phase()) {
			case COUNTDOWN -> countdown(level, r);
			case ASCENT -> {
				if (t >= RocketMath.ascentTicks(from())) {
					cross(Phase.CRUISE, 0);
					return false;
				}
			}
			case CRUISE -> {
				if (t >= RocketMath.cruiseTicks(from())) {
					cross(Phase.DESCENT, 0);
					return false;
				}
			}
			case DESCENT -> {
				if (t == RocketMath.DESCENT - 85) {
					sound(Rockets.IGNITE, 6, 1.1f);
				}
				if (t >= RocketMath.DESCENT) {
					land(level, r);
				}
			}
			default -> {
			}
		}
		return true;
	}

	/** Dug out from under, it sinks to the next ground. */
	private void settle(ServerLevel level, RocketData.Record r) {
		BlockPos b = base();
		boolean held = b.getY() <= level.getMinBuildHeight() || LaunchPadBlock.centre(level, b) != null;
		for (int i = 0; i < 25 && !held; i++) {
			BlockPos u = b.offset(i % 5 - 2, -1, i / 5 - 2);
			held = !level.getBlockState(u).getCollisionShape(level, u).isEmpty() || !level.getFluidState(u).isEmpty();
		}
		if (!held) {
			r.base = b.below();
			data().setDirty();
			load(r);
			Rockets.tellOwner(getServer(), r);
		} else if (entityData.get(ON_PAD) != LaunchPadBlock.complete(level, b)) {
			entityData.set(ON_PAD, !entityData.get(ON_PAD));
		}
	}

	private void countdown(ServerLevel level, RocketData.Record r) {
		Player pilot = launcher == null ? null : level.getPlayerByUUID(launcher);
		if (pilot == null || pilot.getVehicle() != this) {
			abort("abort");
			return;
		}
		int left = RocketMath.COUNTDOWN - t;
		if (left % 20 == 0 && left > 0) {
			sound(Rockets.BEEP, 3, left <= 60 ? 1.3f : 1);
		}
		if (t == RocketMath.IGNITION) {
			sound(Rockets.IGNITE, 8, 1);
		}
		if (left > 0) {
			return;
		}
		Place to = to();
		Component locked = pilot instanceof ServerPlayer sp ? lockedFor(sp, to) : null;
		if (locked != null) {
			abortWith(locked); // v0.18.2 (user): locked during the countdown -- nothing burnt
			return;
		}
		ServerLevel there = getServer().getLevel(to.dimension());
		if (there != null && data().taken(there.dimension(), spot, getUUID())) {
			spot = RocketLanding.find(there, to, r, data()); // another rocket got there first
		}
		String no = !RocketLanding.openSky(level, r.base) ? "roof" : there == null || spot == null ? "no_spot" : null;
		if (no != null) {
			abort(no);
			return;
		}
		r.dest = GlobalPos.of(to.dimension(), spot);
		r.fuel = Math.max(0, r.fuel - RocketMath.leg(from(), to));
		entityData.set(FUEL, r.fuel);
		data().setDirty();
		crew.clear();
		for (Entity e : List.copyOf(getPassengers())) {
			if (e instanceof ServerPlayer p) {
				crew.add(p.getUUID());
				p.setAttached(Rockets.TICKET, getUUID());
				p.closeContainer();
			} else {
				e.stopRiding();
			}
		}
		setPhase(Phase.ASCENT, 0);
		Rockets.tellOwner(getServer(), r);
	}

	private void abort(String why) {
		abortWith(Component.translatable("projecthero.rocket." + why).withStyle(ChatFormatting.YELLOW));
	}

	private void abortWith(Component why) {
		launcher = null;
		setPhase(Phase.PARKED, 0);
		sound(SoundEvents.FIRE_EXTINGUISH, 1.5f, 0.6f);
		tell(why);
	}

	/** Puts anyone who slipped out (a power, a short teleport) back in their seat, and lets go of those who really left. */
	private void keepCrew() {
		if (moving) {
			return;
		}
		crew.removeIf(id -> {
			ServerPlayer p = getServer().getPlayerList().getPlayer(id);
			if (p == null) {
				return true; // logged out: the ticket brings them back
			}
			if (p.getVehicle() == this) {
				p.fallDistance = 0;
				return false;
			}
			if (p.isAlive() && !p.isSpectator() && p.level() == level() && p.distanceToSqr(this) < 200 * 200) {
				p.startRiding(this, true);
				return false;
			}
			p.removeAttached(Rockets.TICKET);
			return true;
		});
	}

	/** Back in their seat after a reconnect. */
	void board(ServerPlayer p) {
		crew.add(p.getUUID());
	}

	/** Keeps the landing spot loaded while it flies. */
	private static void hold(ServerLevel level, BlockPos at) {
		if (level != null && at != null) {
			level.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(at), 4, at); // v0.18.7: a wider ring, the minute gives it time
		}
	}

	/** Into the next dimension with everyone aboard: a new body there, then each rider through {@link SpaceTravel#seamless}, then back in their seats. */
	private void cross(Phase next, int tick) {
		RocketData.Record r = rec();
		ServerLevel to = getServer().getLevel(next == Phase.CRUISE ? SpaceDimensions.SPACE : to().dimension());
		if (r == null || to == null || r.dest == null) {
			if (r != null) {
				Rockets.finish(getServer(), r);
			}
			return;
		}
		long now = getServer().overworld().getGameTime();
		List<ServerPlayer> riders = new ArrayList<>();
		for (Entity e : getPassengers()) {
			if (e instanceof ServerPlayer p) {
				riders.add(p);
			}
		}
		moving = true;
		ejectPassengers();
		RocketEntity n = new RocketEntity(Rockets.ROCKET, to);
		n.setUUID(getUUID());
		n.ready = true;
		n.launcher = launcher;
		n.spot = spot;
		n.crew.addAll(crew);
		n.moving = true;
		n.epoch = ++r.epoch;
		n.entityData.set(FUEL, r.fuel);
		n.entityData.set(ROUTE, entityData.get(ROUTE));
		n.setYRot(getYRot());
		n.yRotO = getYRot();
		if (next == Phase.CRUISE) {
			Vec3[] line = RocketMath.cruiseLine(from(), to(), now, RocketMath.sun(to.getTimeOfDay(1)));
			n.entityData.set(BASE, BlockPos.containing(line[0]));
			n.entityData.set(END, BlockPos.containing(line[1]));
		} else {
			hold(to, r.dest.pos());
			n.entityData.set(BASE, r.dest.pos());
			n.entityData.set(ON_PAD, LaunchPadBlock.complete(to, r.dest.pos()));
		}
		r.base = n.base();
		r.dim = to.dimension();
		data().setDirty();
		n.setPhase(next, tick);
		n.setPos(n.at(tick));
		discard();
		to.getChunk(n.blockPosition());
		to.addFreshEntity(n);
		// v0.18.2: the locks were checked at launch; the crew goes where the rocket goes
		com.projecthero.mod.server.DimensionLocks.bypassing(() -> {
			for (ServerPlayer p : riders) {
				SpaceTravel.seamless(p, to, n.position().add(0, SEAT_Y, 0), Vec3.ZERO, now);
				p.startRiding(n, true);
			}
		});
		n.moving = false;
		if (next == Phase.CRUISE && to() == Place.EARTH) {
			com.projecthero.mod.viltrumite.ViltrumScout.homeward(riders); // v0.18.7: the shadow that follows an informed crew home
		}
	}

	private void land(ServerLevel level, RocketData.Record r) {
		r.base = base();
		r.dim = level.dimension();
		r.dest = null;
		Place here = Place.of(level.dimension());
		if (here != null) {
			r.last[here.ordinal()] = r.base;
		}
		data().setDirty();
		for (UUID id : crew) {
			ServerPlayer p = getServer().getPlayerList().getPlayer(id);
			if (p != null) {
				p.removeAttached(Rockets.TICKET);
				p.fallDistance = 0;
			}
		}
		if (here == Place.EARTH) { // v0.18.7: the Viltrumite scout comes 60 s after an informed crew lands home
			List<ServerPlayer> home = new ArrayList<>();
			for (UUID id : crew) {
				if (getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p) {
					home.add(p);
				}
			}
			com.projecthero.mod.viltrumite.ViltrumScout.landed(level, home);
		}
		launcher = null;
		crew.clear();
		setPhase(Phase.PARKED, 0);
		sound(Rockets.LAND, 4, 1);
		if (here != null) {
			tell(Component.translatable("projecthero.rocket.landed", Component.translatable(here.langKey())).withStyle(ChatFormatting.GREEN));
		}
		Rockets.tellOwner(getServer(), r);
	}

	/** Comes down on its own (a recall). */
	void arriveEmpty(Place from, Place to) {
		entityData.set(ROUTE, from.ordinal() | to.ordinal() << 4);
		setPhase(Phase.DESCENT, 70); // v0.18.7: about as high as it used to start at 40 of 170
		setPos(at(t));
	}

	/** Standing under the engine hurts. Blocks are never touched. */
	private void burn(ServerLevel level) {
		if (t % 5 != 0 || thrust(0) < 0.3f || phase() == Phase.CRUISE || getY() - base().getY() > 16) {
			return;
		}
		AABB box = new AABB(getX() - 4, base().getY() - 1, getZ() - 4, getX() + 4, getY() + 1.5, getZ() + 4);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.getRootVehicle() != this && e.isAlive() && !e.isSpectator())) {
			Vec3 away = e.position().subtract(position()).multiply(1, 0, 1);
			double d = away.length();
			if (d > 4) {
				continue;
			}
			e.hurt(damageSources().inFire(), d < 2.2 ? 6 : 3);
			e.igniteForSeconds(3);
			away = d < 0.1 ? new Vec3(1, 0, 0) : away.scale(1 / d);
			e.setDeltaMovement(away.x * 0.9, 0.3, away.z * 0.9);
			e.hurtMarked = true;
		}
	}

	private void sound(SoundEvent s, float volume, float pitch) {
		level().playSound(null, getX(), getY() + 2, getZ(), s, SoundSource.NEUTRAL, volume, pitch);
	}

	private void tell(Component c) {
		for (Entity e : getPassengers()) {
			if (e instanceof ServerPlayer p) {
				p.displayClientMessage(c, true);
			}
		}
	}

	// ---------------------------------------------------------------- hands

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || phase() != Phase.PARKED || player.getVehicle() == this) {
			return InteractionResult.PASS;
		}
		if (!(player instanceof ServerPlayer p)) {
			return InteractionResult.SUCCESS;
		}
		RocketData.Record r = rec();
		if (r == null) {
			return InteractionResult.PASS;
		}
		ItemStack held = p.getItemInHand(hand);
		if (held.getItem() instanceof RocketItems.Part) {
			Rockets.fit(p, this, r, held);
		} else if (Rockets.fuelOf(held) > 0 && stage() == COMPLETE) {
			if (r.fuel >= RocketMath.TANK) {
				say(p, "tank_full", ChatFormatting.GRAY);
			} else {
				pour(p, r, held);
				p.displayClientMessage(Component.translatable("projecthero.rocket.fuel", r.fuel, RocketMath.TANK).withStyle(ChatFormatting.GOLD), true);
			}
		} else if (p.isSecondaryUseActive()) {
			askPack(p, r);
		} else if (stage() < COMPLETE) {
			say(p, "next_part", ChatFormatting.AQUA, Component.translatable("item.projecthero." + Rockets.PART_IDS.get(stage())));
		} else {
			String no = Rockets.refuse(p, r, this);
			if (no != null) {
				say(p, no, ChatFormatting.RED);
				return InteractionResult.SUCCESS;
			}
			p.stopRiding();
			if (p.startRiding(this)) {
				sound(Rockets.HATCH, 1, 1);
				openFor(p, Rockets.mayFly(p, r));
			}
		}
		return InteractionResult.SUCCESS;
	}

	/** Sneak + right-click twice packs it up. */
	private void askPack(ServerPlayer p, RocketData.Record r) {
		if (r.owner != null && !r.owner.equals(p.getUUID())) {
			say(p, "not_yours", ChatFormatting.RED);
		} else if (isVehicle()) {
			say(p, "pack_crew", ChatFormatting.RED);
		} else if (!p.getUUID().equals(packer) || tickCount > packUntil) {
			packer = p.getUUID();
			packUntil = tickCount + 60;
			say(p, "pack_confirm", ChatFormatting.YELLOW);
		} else {
			pack(p, r);
		}
	}

	private static void say(ServerPlayer p, String key, ChatFormatting colour, Object... args) {
		p.displayClientMessage(Component.translatable("projecthero.rocket." + key, args).withStyle(colour), true);
	}

	private void pour(ServerPlayer p, RocketData.Record r, ItemStack s) {
		r.fuel = Math.min(RocketMath.TANK, r.fuel + Rockets.fuelOf(s));
		s.consume(1, p);
		entityData.set(FUEL, r.fuel);
		data().setDirty();
		sound(SoundEvents.BUCKET_EMPTY, 0.7f, 0.7f + r.fuel / 200f);
	}

	private void pack(ServerPlayer p, RocketData.Record r) {
		if (r.stage >= COMPLETE) {
			ItemStack s = new ItemStack(Rockets.PACKED);
			s.set(Rockets.FUEL, r.fuel);
			p.getInventory().placeItemBackInInventory(s);
		} else {
			for (int i = 0; i < r.stage; i++) {
				p.getInventory().placeItemBackInInventory(new ItemStack(Rockets.PARTS[i]));
			}
		}
		((ServerLevel) level()).sendParticles(ParticleTypes.CLOUD, getX(), getY() + 5, getZ(), 60, 1, 4, 1, 0.05);
		sound(Rockets.CLAMP, 1.5f, 0.8f);
		data().remove(getUUID());
		Rockets.tellOwner(getServer(), r);
		discard();
	}

	/** A part went on. */
	void fitted(RocketData.Record r) {
		load(r);
		sound(Rockets.CLAMP, 2, 0.8f + r.stage * 0.1f);
		((ServerLevel) level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + r.stage * 2, getZ(), 60, 1.4, 0.4, 1.4, 0.2);
	}

	// ---------------------------------------------------------------- the flight screen

	/** The inventory key, in a seat. */
	@Override
	public void openCustomInventoryScreen(Player player) {
		if (player instanceof ServerPlayer p && phase() == Phase.PARKED) {
			openFor(p, true);
		}
	}

	private void openFor(ServerPlayer p, boolean open) {
		RocketData.Record r = rec();
		if (r == null) {
			return;
		}
		List<RocketNet.Crew> list = new ArrayList<>();
		for (Entity e : getPassengers()) {
			if (e instanceof ServerPlayer c) {
				list.add(new RocketNet.Crew(c.getGameProfile().getName(), Rockets.airFor(c)));
			}
		}
		int carried = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack s = p.getInventory().getItem(i);
			carried += Rockets.fuelOf(s) * s.getCount();
		}
		RocketNet.send(p, new RocketNet.Info(getId(), open, Rockets.mayFly(p, r), carried, list, r.base));
	}

	/** A button on the screen, or the jump key, from someone in a seat (server). */
	public void act(ServerPlayer p, int action, int arg) {
		RocketData.Record r = rec();
		if (r == null || !Rockets.mayFly(p, r)) {
			return;
		}
		switch (action) {
			case RocketNet.Action.LAUNCH -> launch(p, Place.byId(arg));
			case RocketNet.Action.ABORT -> {
				if (phase() == Phase.COUNTDOWN && !sealed()) {
					abort("abort");
				}
			}
			case RocketNet.Action.SKIP -> {
				if (p.getUUID().equals(launcher) && skippable()) {
					if (phase() == Phase.DESCENT) {
						setPhase(Phase.DESCENT, RocketMath.SKIP_TO);
					} else {
						cross(Phase.DESCENT, RocketMath.SKIP_TO);
					}
				}
			}
			case RocketNet.Action.REFUEL -> {
				// the plain fuel first, the Helium-3 only for what's left
				for (int pass = 0; pass < 2 && phase() == Phase.PARKED; pass++) {
					for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
						ItemStack s = p.getInventory().getItem(i);
						while (!s.isEmpty() && Rockets.fuelOf(s) > 0 && (pass == 1 || !s.is(SpaceItems.HELIUM3_CANISTER)) && r.fuel < RocketMath.TANK) {
							pour(p, r, s);
						}
					}
				}
				openFor(p, false);
			}
			default -> {
			}
		}
	}

	/**
	 * v0.18.2 (user): why this flight can't go, when the place (or space, which it flies through) is locked for the pilot or anyone
	 * aboard; null when it can. Operators go anywhere.
	 */
	private Component lockedFor(ServerPlayer pilot, Place to) {
		List<ServerPlayer> aboard = new ArrayList<>();
		aboard.add(pilot);
		for (Entity e : getPassengers()) {
			if (e instanceof ServerPlayer sp && sp != pilot) {
				aboard.add(sp);
			}
		}
		if (!com.projecthero.mod.space.viltrum.ViltrumMod.mayFlyTo(pilot, to)) {
			return Component.translatable("message.projecthero.viltrum.locked"); // v0.18.7: the pilot needs the Viltrum Star Chart
		}
		for (ServerPlayer sp : aboard) {
			for (var dim : List.of(to.dimension(), SpaceDimensions.SPACE)) {
				if (com.projecthero.mod.server.DimensionLocks.lockedUntil(getServer(), dim) != null && !com.projecthero.mod.server.DimensionLocks.bypasses(sp)) {
					return com.projecthero.mod.server.DimensionLocks.message(getServer(), dim);
				}
			}
		}
		return null;
	}

	/** Starts the countdown if everything is in order. */
	public boolean launch(ServerPlayer p, Place to) {
		RocketData.Record r = rec();
		Place here = Place.of(level().dimension());
		if (r == null || phase() != Phase.PARKED || here == null || stage() < COMPLETE || to == here) {
			return false;
		}
		Component locked = lockedFor(p, to);
		if (locked != null) {
			// v0.18.2 (user): a locked dimension -- no countdown, no fuel used
			p.displayClientMessage(locked.copy().withStyle(ChatFormatting.RED), true);
			sound(SoundEvents.FIRE_EXTINGUISH, 1.5f, 0.6f);
			return false;
		}
		ServerLevel there = getServer().getLevel(to.dimension());
		String no = r.fuel < RocketMath.needed(here, to) ? "no_fuel" : !RocketLanding.openSky(level(), base()) ? "roof" : null;
		BlockPos found = no == null && there != null ? RocketLanding.find(there, to, r, data()) : null;
		if (no == null && found == null) {
			no = "no_spot";
		}
		if (no != null) {
			say(p, no, ChatFormatting.RED);
			return false;
		}
		spot = found;
		launcher = p.getUUID();
		hold(there, spot);
		entityData.set(ROUTE, here.ordinal() | to.ordinal() << 4);
		setPhase(Phase.COUNTDOWN, 0);
		return true;
	}

	// ---------------------------------------------------------------- riding

	@Override
	protected boolean canAddPassenger(Entity e) {
		return getPassengers().size() < SEATS && stage() >= COMPLETE && e instanceof Player;
	}

	@Override
	protected void addPassenger(Entity e) {
		super.addPassenger(e);
		crewChanged(e);
	}

	@Override
	protected void removePassenger(Entity e) {
		super.removePassenger(e);
		crewChanged(e);
	}

	/** Keeps the crew list on everyone else's open flight screen right. */
	private void crewChanged(Entity who) {
		if (!level().isClientSide && phase() == Phase.PARKED) {
			for (Entity e : getPassengers()) {
				if (e != who && e instanceof ServerPlayer p) {
					openFor(p, false);
				}
			}
		}
	}

	@Override
	protected void positionRider(Entity e, MoveFunction move) {
		move.accept(e, getX(), getY() + SEAT_Y, getZ());
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return null;
	}

	@Override
	public boolean hasExactlyOnePlayerPassenger() {
		return false; // vanilla would save the whole rocket inside a lone rider who logs out
	}

	/** Out of the hatch to the foot of the ladder, or any clear side. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity e) {
		for (int k = 0; k < 32; k++) {
			double a = Math.toRadians(getYRot() + (k % 2 == 0 ? k / 2 : -k / 2 - 1) * 22.5), d = 3 + (k >= 16 ? 2 : 0) + e.getBbWidth() / 2;
			double x = getX() - Math.sin(a) * d, z = getZ() + Math.cos(a) * d;
			int top = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
			double y = Math.abs(top - base().getY()) <= 3 ? top : base().getY() + 0.2;
			if (level().noCollision(e, e.getDimensions(Pose.STANDING).makeBoundingBox(x, y, z))) {
				return new Vec3(x, y, z);
			}
		}
		return new Vec3(getX(), getY() + 13.6, getZ());
	}

	// ---------------------------------------------------------------- a solid, unbreakable thing

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return EntityDimensions.fixed(2.9f, HEIGHTS[Mth.clamp(stage(), 0, 4)]);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (STAGE.equals(key)) {
			refreshDimensions();
			builtAt = tickCount;
		}
	}

	@Override
	public boolean canBeCollidedWith() {
		return !flying();
	}

	@Override
	public boolean isPickable() {
		return !isRemoved() && !flying();
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean hurt(DamageSource s, float amount) {
		return false;
	}

	@Override
	public boolean isInvulnerableTo(DamageSource s) {
		return true;
	}

	@Override
	public boolean ignoreExplosion(Explosion e) {
		return true;
	}

	@Override
	public PushReaction getPistonPushReaction() {
		return PushReaction.IGNORE;
	}

	@Override
	public boolean canUsePortal(boolean b) {
		return false;
	}

	/** {@code /kill} really removes it. */
	@Override
	public void kill() {
		if (!level().isClientSide) {
			data().remove(getUUID());
		}
		super.kill();
	}

	@Override
	protected void onBelowWorld() {
	}

	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
		setYRot(yaw); // where it is comes from the phase, not from position packets
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 600 * 600;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(4, 6, 4);
	}

	@Override
	public ItemStack getPickResult() {
		return new ItemStack(Rockets.PACKED);
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag c) {
		c.putInt("Epoch", epoch);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag c) {
		epoch = c.getInt("Epoch");
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar c) {
		// the client poses it in code (RocketRenderer)
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}
}
