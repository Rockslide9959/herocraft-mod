package com.projecthero.mod.space.rocket;

import java.util.List;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.SpaceTravel;
import com.projecthero.mod.space.item.OxygenTankItem;
import com.projecthero.mod.space.oxygen.SpaceLifeSupport;
import com.projecthero.mod.space.oxygen.SpaceOxygen;
import com.projecthero.mod.space.suit.SpaceSuit;
import com.projecthero.mod.space.rocket.RocketMath.Phase;
import com.projecthero.mod.space.rocket.RocketMath.Place;
import com.projecthero.mod.squad.SquadManager;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 the rocket (docs/ROCKET_REFERENCE.md): how people without a flying power get to space. Registration, who may use one, building,
 * recalling, and getting everybody safely down after a logout or a crash.
 */
public final class Rockets {
	public static final SoundEvent BEEP = sound("beep"), IGNITE = sound("ignite"), ENGINE = sound("engine"), LAND = sound("land"), CLAMP = sound("clamp"), HATCH = sound("hatch");

	public static final EntityType<RocketEntity> ROCKET = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("rocket"),
			EntityType.Builder.<RocketEntity>of(RocketEntity::new, MobCategory.MISC).sized(2.9f, 12.4f).fireImmune().clientTrackingRange(16).updateInterval(2).build("rocket"));
	public static final Block LAUNCH_PAD = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("rocket_pad"), new LaunchPadBlock(BlockBehaviour.Properties.of()
			.mapColor(MapColor.METAL).strength(2.5f, 1200).requiresCorrectToolForDrops().sound(SoundType.METAL).pushReaction(PushReaction.BLOCK).lightLevel(LaunchPadBlock::light)
			.isValidSpawn((s, l, p, e) -> false)));

	/** The fuel inside a packed-up rocket. */
	public static final DataComponentType<Integer> FUEL = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ProjectHeroMod.id("rocket_fuel"),
			DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
	/** On everyone aboard a flying rocket: which one. If they log out (or the game crashes) it brings them to it. */
	public static final AttachmentType<UUID> TICKET = AttachmentRegistry.create(ProjectHeroMod.id("rocket_ticket"), b -> b.persistent(UUIDUtil.CODEC));

	/** In fitting order. */
	public static final List<String> PART_IDS = List.of("rocket_engine", "rocket_fins", "rocket_hull", "rocket_cockpit");
	public static final Item[] PARTS = new Item[4];
	public static Item PAD_ITEM, PACKED, FUEL_ITEM, DISTRESS;

	private Rockets() {
	}

	private static SoundEvent sound(String name) {
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath("projecthero_rocket", name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	private static Item item(String name, Item item) {
		SpaceItems.ALL.add(Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(name), item));
		return item;
	}

	/** Called once from {@code SpaceMod.initialize}. */
	public static void initialize() {
		PAD_ITEM = item("rocket_pad", new BlockItem(LAUNCH_PAD, new Item.Properties()));
		for (int i = 0; i < PARTS.length; i++) {
			PARTS[i] = item(PART_IDS.get(i), new RocketItems.Part(new Item.Properties().stacksTo(1), i + 1));
		}
		FUEL_ITEM = item("rocket_fuel", new RocketItems.Fuel(new Item.Properties().stacksTo(16)));
		PACKED = item("rocket", new RocketItems.Packed(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.UNCOMMON).component(FUEL, 0)));
		DISTRESS = item("distress_signal", new RocketItems.Distress(new Item.Properties().stacksTo(16)));
		RocketNet.initialize();
		SpaceOxygen.registerCabin(Rockets::cabinAir);
		ServerTickEvents.END_SERVER_TICK.register(Rockets::tick);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !(e.getVehicle() instanceof RocketEntity r && r.sealed())
				|| source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (e instanceof ServerPlayer p) {
				p.removeAttached(TICKET);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
			if (h.player.getVehicle() instanceof RocketEntity) {
				h.player.stopRiding();
			}
		});
		ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> server.execute(() -> {
			tell(h.player);
			rejoin(h.player);
		}));
	}

	// ---------------------------------------------------------------- questions the rest of the mod asks

	/** The cabin has air ({@code SpaceOxygen.registerCabin}). */
	public static boolean cabinAir(Player p) {
		return p.getVehicle() instanceof RocketEntity;
	}

	/** The hook in {@code SpaceTravel}: the rocket moves its crew itself. */
	public static boolean inFlight(ServerPlayer p) {
		if (p.getVehicle() instanceof RocketEntity r && r.flying()) {
			return true;
		}
		UUID id = p.getAttached(TICKET);
		RocketData.Record r = id == null ? null : RocketData.get(p.server).get(id);
		return r != null && r.flying();
	}

	/** Sneak doesn't open the hatch in flight ({@code PlayerMixin}). */
	public static boolean strappedIn(Player p) {
		return p.getVehicle() instanceof RocketEntity r && r.sealed();
	}

	public static int fuelOf(ItemStack s) {
		return s.is(FUEL_ITEM) ? RocketMath.FUEL_ITEM : s.is(SpaceItems.HELIUM3_CANISTER) ? RocketMath.HELIUM3 : 0;
	}

	/** Seconds of air {@code p} has for outside; -1 = needs none. */
	public static int airFor(ServerPlayer p) {
		SpaceLifeSupport.Kind kind = SpaceLifeSupport.of(p);
		if (p.isCreative() || kind == SpaceLifeSupport.Kind.IMMUNE) {
			return -1;
		}
		if (kind == SpaceLifeSupport.Kind.NONE && SpaceSuit.full(p)) {
			return SpaceSuit.seconds(SpaceSuit.air(p));
		}
		ItemStack tank = p.getItemBySlot(EquipmentSlot.HEAD).is(SpaceItems.SPACE_HELMET) ? SpaceOxygen.bestTank(p.getInventory()) : ItemStack.EMPTY;
		return (tank.isEmpty() ? 0 : OxygenTankItem.charge(tank) / 20) + (kind == SpaceLifeSupport.Kind.SUIT_RESERVE ? (int) SpaceOxygen.get(p).reserve() / 20 : 0);
	}

	/** The owner and their squad fly it. */
	public static boolean mayFly(ServerPlayer p, RocketData.Record r) {
		return r.owner == null || r.owner.equals(p.getUUID()) || SquadManager.get(p.server).sameSquad(r.owner, p.getUUID());
	}

	/** Why {@code p} can't climb in, or null. Strangers only ride along with somebody who may fly it. */
	static String refuse(ServerPlayer p, RocketData.Record r, RocketEntity e) {
		if (e.getPassengers().size() >= RocketEntity.SEATS) {
			return "full";
		}
		if (p.getBbHeight() > 3.4f || p.getBbWidth() > 2.4f) {
			return "too_big";
		}
		return mayFly(p, r) || e.getPassengers().stream().anyMatch(c -> c instanceof ServerPlayer s && mayFly(s, r)) ? null : "not_yours";
	}

	// ---------------------------------------------------------------- building

	private static void say(ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		p.displayClientMessage(Component.translatable("projecthero.rocket." + key, args).withStyle(colour), true);
	}

	private static Component part(int i) {
		return Component.translatable("item.projecthero." + PART_IDS.get(i));
	}

	/** A click on a launch pad: a part, a packed rocket, or an empty hand. */
	static void usePad(ServerPlayer p, ServerLevel level, BlockPos pos, ItemStack held) {
		BlockPos c = LaunchPadBlock.centre(level, pos);
		if (c == null || !LaunchPadBlock.complete(level, c)) {
			say(p, ChatFormatting.YELLOW, "pad_incomplete");
			return;
		}
		RocketData data = RocketData.get(p.server);
		RocketData.Record here = data.all().stream().filter(r -> !r.flying() && r.dim == level.dimension() && r.base.equals(c)).findFirst().orElse(null);
		if (held.getItem() instanceof RocketItems.Packed) {
			unpack(p, level, c, held);
		} else if (here != null) {
			if (level.getEntity(here.id) instanceof RocketEntity e) {
				fit(p, e, here, held);
			}
		} else if (held.getItem() instanceof RocketItems.Part part) {
			String no = Place.of(level.dimension()) == null ? "wrong_world" : !RocketLanding.openSky(level, c) ? "roof" : data.taken(level.dimension(), c, null) ? "too_close" : null;
			if (no != null) {
				say(p, ChatFormatting.RED, no);
			} else if (part.stage != 1) {
				say(p, ChatFormatting.YELLOW, "next_part", part(0));
			} else {
				stand(p, level, c, 1, 0).fitted(data.all().stream().filter(r -> r.base.equals(c) && r.dim == level.dimension()).findFirst().orElseThrow());
				held.consume(1, p);
				say(p, ChatFormatting.AQUA, "next_part", part(1));
			}
		} else {
			recall(p, level, c, data);
		}
	}

	/** Fits the next part. */
	static void fit(ServerPlayer p, RocketEntity e, RocketData.Record r, ItemStack held) {
		if (r.stage >= RocketEntity.COMPLETE) {
			say(p, ChatFormatting.GRAY, "ready");
			return;
		}
		if (!(held.getItem() instanceof RocketItems.Part part) || part.stage != r.stage + 1) {
			say(p, ChatFormatting.YELLOW, "next_part", part(r.stage));
			return;
		}
		if (!mayFly(p, r)) {
			say(p, ChatFormatting.RED, "not_yours");
			return;
		}
		held.consume(1, p);
		r.stage++;
		RocketData.get(p.server).setDirty();
		e.fitted(r);
		if (r.stage == RocketEntity.COMPLETE) {
			say(p, ChatFormatting.GREEN, "built");
		} else {
			say(p, ChatFormatting.AQUA, "next_part", part(r.stage));
		}
	}

	private static RocketEntity stand(ServerPlayer p, ServerLevel level, BlockPos base, int stage, int fuel) {
		RocketData.Record r = RocketData.get(p.server).create(UUID.randomUUID());
		r.owner = p.getUUID();
		r.stage = stage;
		r.fuel = fuel;
		r.dim = level.dimension();
		r.base = base;
		r.facing = p.getDirection().getOpposite().get2DDataValue();
		Place here = Place.of(level.dimension());
		if (here == Place.EARTH) {
			r.home = base;
		}
		r.last[here.ordinal()] = base;
		RocketEntity e = spawn(level, r);
		tellOwner(p.server, r);
		return e;
	}

	static RocketEntity spawn(ServerLevel level, RocketData.Record r) {
		return spawn(level, r, e -> {
		});
	}

	/** {@code first} runs before anyone can see it. */
	private static RocketEntity spawn(ServerLevel level, RocketData.Record r, java.util.function.Consumer<RocketEntity> first) {
		r.epoch++;
		RocketData.get(level.getServer()).setDirty();
		RocketEntity e = new RocketEntity(ROCKET, level);
		e.setUUID(r.id);
		e.load(r);
		first.accept(e);
		level.addFreshEntity(e);
		return e;
	}

	/** Stands a packed rocket up with its middle at {@code at}. */
	static void unpack(ServerPlayer p, ServerLevel level, BlockPos at, ItemStack held) {
		BlockPos pad = LaunchPadBlock.centre(level, at);
		if (pad == null) {
			pad = LaunchPadBlock.centre(level, at.below());
		}
		BlockPos base = pad != null ? pad : at;
		String no = Place.of(level.dimension()) == null ? "wrong_world" : RocketData.get(p.server).taken(level.dimension(), base, null) ? "too_close"
				: pad != null ? RocketLanding.openSky(level, base) ? null : "roof" : RocketLanding.good(level, base, 0, false) ? null : "needs_flat";
		if (no != null) {
			say(p, ChatFormatting.RED, no);
			return;
		}
		RocketEntity e = stand(p, level, base, RocketEntity.COMPLETE, held.getOrDefault(FUEL, 0));
		held.consume(1, p);
		level.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 5, e.getZ(), 60, 1, 4, 1, 0.05);
		level.playSound(null, e.blockPosition(), CLAMP, SoundSource.BLOCKS, 1.5f, 0.7f);
	}

	/** An empty hand on an empty pad: says where your rocket is; sneaking calls it here, with nobody aboard. */
	static void recall(ServerPlayer p, ServerLevel level, BlockPos pad, RocketData data) {
		Place here = Place.of(level.dimension());
		RocketData.Record r = data.of(p.getUUID()).stream().filter(q -> q.stage >= RocketEntity.COMPLETE && !q.flying() && Place.of(q.dim) != null).findFirst().orElse(null);
		if (r == null || here == null) {
			say(p, ChatFormatting.AQUA, "next_part", part(0));
			return;
		}
		Place at = Place.of(r.dim);
		if (!p.isSecondaryUseActive()) {
			say(p, ChatFormatting.AQUA, "where", Component.translatable(at.langKey()), r.base.getX(), r.base.getZ());
			return;
		}
		ServerLevel old = p.server.getLevel(r.dim);
		RocketEntity body = old != null && old.getEntity(r.id) instanceof RocketEntity e ? e : null;
		String no = body != null && (body.isVehicle() || body.phase() != Phase.PARKED) ? "recall_crew" : r.fuel < RocketMath.leg(at, here) ? "no_fuel"
				: !RocketLanding.openSky(level, pad) ? "roof" : data.taken(level.dimension(), pad, r.id) ? "too_close" : null;
		if (no != null) {
			say(p, ChatFormatting.RED, no);
			return;
		}
		if (body != null) {
			old.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, body.getX(), body.getY() + 2, body.getZ(), 80, 1.5, 3, 1.5, 0.02);
			old.playSound(null, body.blockPosition(), IGNITE, SoundSource.NEUTRAL, 6, 1);
			body.discard();
		}
		r.fuel -= RocketMath.leg(at, here);
		r.dim = level.dimension();
		r.base = pad;
		if (here == Place.EARTH) {
			r.home = pad;
		}
		r.last[here.ordinal()] = pad;
		spawn(level, r, e -> e.arriveEmpty(at, here));
		say(p, ChatFormatting.GREEN, "recalled");
		tellOwner(p.server, r);
	}

	// ---------------------------------------------------------------- nothing and nobody gets lost

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0) {
			return;
		}
		for (RocketData.Record r : List.copyOf(RocketData.get(server).all())) {
			ServerLevel level = server.getLevel(r.dim);
			if (level != null && level.getEntity(r.id) instanceof RocketEntity e && (!r.flying() || e.phase() != Phase.PARKED)) {
				r.missing = 0;
			} else if (r.flying()) {
				if (++r.missing >= 3) {
					finish(server, r); // a crash or a restart mid-flight
				}
			} else if (level != null && level.isPositionEntityTicking(r.base) && ++r.missing >= 3) {
				r.missing = 0;
				spawn(level, r);
			}
		}
	}

	/** Ends a flight nobody is there to see: the rocket stands at its landing spot. */
	static void finish(MinecraftServer server, RocketData.Record r) {
		ServerLevel old = server.getLevel(r.dim);
		if (old != null && old.getEntity(r.id) instanceof RocketEntity e) {
			e.ejectPassengers();
			e.discard();
		}
		if (r.dest != null) {
			r.dim = r.dest.dimension();
			r.base = r.dest.pos();
			r.dest = null;
			Place p = Place.of(r.dim);
			if (p != null) {
				r.last[p.ordinal()] = r.base;
			}
		}
		r.missing = 0;
		r.epoch++; // any body left in an unloaded chunk is a leftover now
		RocketData.get(server).setDirty();
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (r.id.equals(p.getAttached(TICKET))) {
				rejoin(p);
			}
		}
		tellOwner(server, r);
	}

	/** Somebody who was aboard when they logged out, or when the game stopped: back in their seat, or out beside the rocket. */
	static void rejoin(ServerPlayer p) {
		UUID id = p.getAttached(TICKET);
		if (id == null || !p.isAlive()) {
			return;
		}
		RocketData.Record r = RocketData.get(p.server).get(id);
		ServerLevel level = r == null ? null : p.server.getLevel(r.dim);
		long now = p.server.overworld().getGameTime();
		if (level != null && r.flying()) {
			if (level.getEntity(id) instanceof RocketEntity e && e.flying()) {
				com.projecthero.mod.server.DimensionLocks.bypassing(() -> SpaceTravel.seamless(p, level, e.position().add(0, RocketEntity.SEAT_Y, 0), Vec3.ZERO, now)); // v0.18.2: back in your seat
				if (p.startRiding(e, true)) {
					e.board(p);
					return;
				}
			}
			finish(p.server, r);
			return;
		}
		p.removeAttached(TICKET);
		p.fallDistance = 0;
		if (level == null) {
			if (SpaceDimensions.isSpaceRelated(p.level().dimension()) || p.getY() > 400) {
				RocketItems.Distress.home(p); // its rocket is gone
			}
			return;
		}
		BlockPos at = r.base.offset(4, 0, 0);
		level.getChunk(at);
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
		SpaceTravel.seamless(p, level, new Vec3(at.getX() + 0.5, top + 0.2, at.getZ() + 0.5), Vec3.ZERO, now);
		say(p, ChatFormatting.AQUA, "rejoined");
	}

	/** Sends the owner where their rockets stand (the marker on the HUD). */
	static void tellOwner(MinecraftServer server, RocketData.Record r) {
		ServerPlayer p = r.owner == null ? null : server.getPlayerList().getPlayer(r.owner);
		if (p != null) {
			tell(p);
		}
	}

	private static void tell(ServerPlayer p) {
		RocketNet.send(p, new RocketNet.Parked(RocketData.get(p.server).of(p.getUUID()).stream().filter(r -> !r.flying()).map(r -> GlobalPos.of(r.dim, r.base)).toList()));
	}
}
