package com.projecthero.mod.space.mars.rover;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.SpaceTravel;
import com.projecthero.mod.space.oxygen.SpaceOxygen;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 the Mars Rover (docs/MARS_WORM_ROVER_REFERENCE.md): registration, repairs, calling it, and keeping it from getting lost. */
public final class Rovers {
	/** What a wreck needs, in any order. */
	public enum Fix {
		WHEEL_LEFT("rover_wheel"), WHEEL_RIGHT("rover_wheel"), MOTOR("rover_motor"), BATTERY("rover_battery"), CANOPY("rover_canopy");

		public final String item;

		Fix(String item) {
			this.item = item;
		}

		public int bit() {
			return 1 << ordinal();
		}
	}

	public static final int ALL_FIXED = (1 << Fix.values().length) - 1;
	public static final List<String> PART_IDS = List.of("rover_wheel", "rover_motor", "rover_battery", "rover_canopy");

	public static final EntityType<MarsRoverEntity> ROVER = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("mars_rover"),
			EntityType.Builder.<MarsRoverEntity>of(MarsRoverEntity::new, MobCategory.MISC).sized(RoverVehicle.WIDTH, RoverVehicle.HEIGHT).fireImmune().clientTrackingRange(12).updateInterval(1)
					.build("mars_rover"));

	/** On someone who logged out in a seat: which rover, so they wake up in its air again. */
	public static final AttachmentType<UUID> SEAT = AttachmentRegistry.create(ProjectHeroMod.id("rover_seat"), b -> b.persistent(UUIDUtil.CODEC));

	public static Item BEACON;

	/** Tells an owner where their rovers stand (the marker on the HUD). */
	public record Parked(List<GlobalPos> spots) implements CustomPacketPayload {
		public static final Type<Parked> TYPE = new Type<>(ProjectHeroMod.id("rover_parked"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Parked> CODEC = StreamCodec.composite(GlobalPos.STREAM_CODEC.apply(ByteBufCodecs.list()).cast(), Parked::spots, Parked::new);

		@Override
		public Type<Parked> type() {
			return TYPE;
		}
	}

	private record Wait(UUID rover, int until) {
	}

	/** People to seat as soon as their rover's chunk is up (ids only; cleared when the server stops). */
	private static final Map<UUID, Wait> WAITING = new HashMap<>();

	private Rovers() {
	}

	private static Item item(String name, Item item) {
		SpaceItems.ALL.add(Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(name), item));
		return item;
	}

	/** Called once from {@code SpaceMod.initialize}. */
	public static void initialize() {
		for (String id : PART_IDS) {
			item(id, new RoverItems.Described(new Item.Properties().stacksTo(id.equals("rover_wheel") ? 4 : 1)));
		}
		BEACON = item("rover_beacon", new RoverItems.Beacon(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
		PayloadTypeRegistry.playS2C().register(Parked.TYPE, Parked.CODEC);
		SpaceOxygen.registerCabin(Rovers::cabinAir);
		ServerTickEvents.END_SERVER_TICK.register(Rovers::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
			if (h.player.getVehicle() instanceof MarsRoverEntity r) {
				h.player.setAttached(SEAT, r.getUUID());
				h.player.stopRiding();
			}
		});
		ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> server.execute(() -> {
			tell(h.player);
			rejoin(h.player);
		}));
	}

	/** The cabin has air. */
	public static boolean cabinAir(Player p) {
		return p.getVehicle() instanceof MarsRoverEntity;
	}

	/** Takes {@code p} out of any rover for good (the kidnapping): the rover stays where it is, and a later login won't seat them again. */
	public static void release(ServerPlayer p) {
		p.removeAttached(SEAT);
		WAITING.remove(p.getUUID());
		if (p.getVehicle() instanceof RoverVehicle) {
			p.stopRiding();
		}
	}

	/** The owner and their squad. */
	public static boolean mayUse(ServerPlayer p, RoverData.Record r) {
		return r.owner == null || r.owner.equals(p.getUUID()) || SquadManager.get(p.server).sameSquad(r.owner, p.getUUID());
	}

	static void say(ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		p.displayClientMessage(Component.translatable("projecthero.rover." + key, args).withStyle(colour), true);
	}

	// ---------------------------------------------------------------- wreck and repair

	/** Puts a wreck here ({@link RoverWrecks} does it for the ones lying around on Mars). */
	public static MarsRoverEntity wreck(ServerLevel level, Vec3 at, float yaw) {
		return make(level, at, yaw, null, 0);
	}

	/** A running rover for {@code owner} (null = anyone's). */
	public static MarsRoverEntity build(ServerLevel level, Vec3 at, float yaw, UUID owner) {
		return make(level, at, yaw, owner, ALL_FIXED);
	}

	private static MarsRoverEntity make(ServerLevel level, Vec3 at, float yaw, UUID owner, int fixed) {
		RoverData.Record r = RoverData.get(level.getServer()).create(UUID.randomUUID());
		r.owner = owner;
		r.fixed = fixed;
		r.dim = level.dimension();
		r.pos = at;
		r.safe = BlockPos.containing(at);
		r.yaw = yaw;
		return spawn(level, r);
	}

	/** A new body for this record; any older one is a leftover from now on. */
	public static MarsRoverEntity spawn(ServerLevel level, RoverData.Record r) {
		r.epoch++;
		r.missing = 0;
		RoverData.get(level.getServer()).setDirty();
		MarsRoverEntity e = new MarsRoverEntity(ROVER, level);
		e.setUUID(r.id);
		e.moveTo(r.pos.x, r.pos.y, r.pos.z, r.yaw, 0);
		e.load(r);
		level.addFreshEntity(e);
		return e;
	}

	/** A click on a wreck: fits the part in hand, or says what is still missing. */
	public static void repair(ServerPlayer p, MarsRoverEntity e, RoverData.Record r, ItemStack held) {
		Fix next = null;
		for (Fix f : Fix.values()) {
			if (next == null && (r.fixed & f.bit()) == 0 && held.is(BuiltInRegistries.ITEM.get(ProjectHeroMod.id(f.item)))) {
				next = f;
			}
		}
		if (next == null) {
			MutableComponent missing = Component.empty();
			for (String id : PART_IDS) {
				int n = 0;
				for (Fix f : Fix.values()) {
					n += f.item.equals(id) && (r.fixed & f.bit()) == 0 ? 1 : 0;
				}
				if (n > 0) {
					missing.append(missing.getSiblings().isEmpty() ? "" : ", ").append(n > 1 ? n + " x " : "").append(Component.translatable("item.projecthero." + id));
				}
			}
			say(p, ChatFormatting.YELLOW, "needs", missing);
			return;
		}
		held.consume(1, p);
		r.fixed |= next.bit();
		RoverData.get(p.server).setDirty();
		e.load(r);
		ServerLevel level = p.serverLevel();
		level.playSound(null, e, SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.7f, 1.2f);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY() + 1.2, e.getZ(), 40, 1.2, 0.6, 1.2, 0.2);
		if (!r.running()) {
			say(p, ChatFormatting.AQUA, "fitted", Component.translatable("item.projecthero." + next.item), Fix.values().length - Integer.bitCount(r.fixed));
			return;
		}
		r.owner = p.getUUID();
		r.used = level.getGameTime();
		level.playSound(null, e, SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 1, 1.3f);
		p.getInventory().placeItemBackInInventory(new ItemStack(BEACON));
		say(p, ChatFormatting.GREEN, "repaired");
		award(p, "mars_rover");
		tell(p);
	}

	/** Grants every criterion of one of our advancements. */
	public static void award(ServerPlayer p, String id) {
		AdvancementHolder a = p.server.getAdvancements().get(ProjectHeroMod.id(id));
		if (a != null) {
			for (String c : p.getAdvancements().getOrStartProgress(a).getRemainingCriteria()) {
				p.getAdvancements().award(a, c);
			}
		}
	}

	// ---------------------------------------------------------------- calling it

	/** The Rover Beacon: your most recently driven rover comes to you, from any world. Says why not (a lang key), or null when it came. */
	public static String call(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		if (!SpaceDimensions.isPlanet(level.dimension())) {
			return "planet";
		}
		RoverData.Record r = RoverData.get(p.server).of(p.getUUID()).stream().filter(RoverData.Record::running).max(Comparator.comparingLong(q -> q.used)).orElse(null);
		if (r == null) {
			return "none";
		}
		ServerLevel old = p.server.getLevel(r.dim);
		if (old != null && old.getEntity(r.id) instanceof MarsRoverEntity e && e.isVehicle()) {
			return "crewed";
		}
		Vec3 at = spot(level, p);
		if (at == null) {
			return "no_room";
		}
		bring(level, r, at, p.getYRot());
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1, at.z, 60, 1.3, 0.8, 1.3, 0.05);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 1, 1.2f);
		tell(p);
		return null;
	}

	/** Moves a rover to a spot in any world, wherever its old body is (an unloaded chunk too). */
	public static MarsRoverEntity bring(ServerLevel level, RoverData.Record r, Vec3 at, float yaw) {
		ServerLevel old = level.getServer().getLevel(r.dim);
		if (old != null && old.getEntity(r.id) instanceof MarsRoverEntity e) {
			old.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 1, e.getZ(), 40, 1.2, 0.6, 1.2, 0.05);
			e.ejectPassengers();
			e.discard();
		}
		r.dim = level.dimension();
		r.pos = at;
		r.safe = BlockPos.containing(at);
		r.yaw = yaw;
		r.used = level.getGameTime();
		return spawn(level, r);
	}

	/** Open ground 5 to 8 blocks from the player, the way they look first. */
	private static Vec3 spot(ServerLevel level, ServerPlayer p) {
		for (int i = 0; i < 24; i++) {
			double a = Math.toRadians(p.getYRot() + (i % 2 == 0 ? i / 2 : -i / 2 - 1) * 30), d = i < 12 ? 5 : 8, x = p.getX() - Math.sin(a) * d, z = p.getZ() + Math.cos(a) * d;
			for (int k = 0; k < 10; k++) {
				double y = Math.floor(p.getY()) + (k % 2 == 0 ? k / 2 : -k / 2 - 1);
				AABB box = ROVER.getDimensions().makeBoundingBox(x, y, z);
				if (level.noCollision(box) && !level.noBlockCollision(null, box.move(0, -1, 0))) {
					return new Vec3(x, y, z);
				}
			}
		}
		return null;
	}

	// ---------------------------------------------------------------- nothing gets lost

	private static void tick(MinecraftServer server) {
		if (!WAITING.isEmpty()) {
			seatWaiting(server);
		}
		if (server.getTickCount() % 20 != 0) {
			return;
		}
		for (RoverData.Record r : List.copyOf(RoverData.get(server).all())) {
			ServerLevel level = server.getLevel(r.dim);
			if (level == null || level.getEntity(r.id) instanceof MarsRoverEntity) {
				r.missing = 0;
			} else if (level.isPositionEntityTicking(BlockPos.containing(r.pos)) && ++r.missing >= 3) {
				spawn(level, r);
			}
		}
		if (server.getTickCount() % 100 == 0) {
			server.getPlayerList().getPlayers().forEach(Rovers::tell);
		}
		RoverWrecks.tick(server);
	}

	/** Back on the last firm ground it stood on, or the top of that column if something is there now. */
	static void rescue(ServerLevel level, MarsRoverEntity e, RoverData.Record r) {
		BlockPos at = r.safe;
		level.getChunk(at);
		double y = at.getY();
		if (y <= level.getMinBuildHeight() || level.getBlockState(at.below()).isAir() || !level.noCollision(e, ROVER.getDimensions().makeBoundingBox(at.getX() + 0.5, y, at.getZ() + 0.5))) {
			y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
		}
		if (y <= level.getMinBuildHeight()) { // no ground left in that column: hold it just above the void on whatever is nearest the spawn
			BlockPos spawn = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, level.getSharedSpawnPos());
			at = spawn;
			y = Math.max(spawn.getY(), level.getMinBuildHeight() + 1);
		}
		Vec3 to = new Vec3(at.getX() + 0.5, y, at.getZ() + 0.5);
		List<Entity> crew = List.copyOf(e.getPassengers());
		crew.forEach(Entity::stopRiding);
		MarsRoverEntity n = bring(level, r, to, e.getYRot());
		for (Entity c : crew) {
			c.teleportTo(to.x, to.y + 1, to.z);
			c.resetFallDistance();
			c.startRiding(n, true);
		}
	}

	/** Somebody who logged out in a seat: back in it, wherever the rover is now on that world, or out on top of it if it's full. */
	private static void rejoin(ServerPlayer p) {
		UUID id = p.getAttached(SEAT);
		if (id == null) {
			return;
		}
		p.removeAttached(SEAT);
		RoverData.Record r = RoverData.get(p.server).get(id);
		if (r == null || !p.isAlive() || r.dim != p.level().dimension()) {
			return;
		}
		if (p.position().distanceToSqr(r.pos) > 12 * 12) {
			p.serverLevel().getChunk(BlockPos.containing(r.pos));
			SpaceTravel.seamless(p, p.serverLevel(), r.pos.add(0, RoverVehicle.HEIGHT + 0.1, 0), Vec3.ZERO, p.serverLevel().getGameTime());
		}
		WAITING.put(p.getUUID(), new Wait(id, p.server.getTickCount() + 100));
	}

	private static void seatWaiting(MinecraftServer server) {
		WAITING.entrySet().removeIf(w -> {
			ServerPlayer p = server.getPlayerList().getPlayer(w.getKey());
			if (p == null || !p.isAlive() || p.isPassenger() || server.getTickCount() > w.getValue().until) {
				return true;
			}
			return p.serverLevel().getEntity(w.getValue().rover) instanceof MarsRoverEntity e && (e.getPassengers().size() >= e.seats() || p.startRiding(e, true));
		});
	}

	/** The server stopped ({@code ServerStateReset}). */
	public static void clearSessionState() {
		WAITING.clear();
	}

	private static void tell(ServerPlayer p) {
		if (ServerPlayNetworking.canSend(p, Parked.TYPE)) {
			ServerPlayNetworking.send(p, new Parked(RoverData.get(p.server).of(p.getUUID()).stream().map(r -> GlobalPos.of(r.dim, BlockPos.containing(r.pos))).toList()));
		}
	}
}
