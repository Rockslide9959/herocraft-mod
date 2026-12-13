package com.projecthero.mod.space.belt;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.gear.SpaceGear;
import com.projecthero.mod.space.item.SpaceMaterialItem;
import com.projecthero.mod.space.mars.rover.Rovers;
import com.projecthero.mod.space.worldgen.SpaceChunkGenerator;
import com.projecthero.mod.space.worldgen.SpaceRocks;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.2: the asteroid belt's mini boss, <b>the Voidmaw</b> -- a 44-block crystal-plated space worm that roams the belt, burrows through
 * asteroids and bursts out of them (docs/SPACE_REFERENCE.md). Registration, natural spawns, rewards and {@code /phvoidmaw summon | attack <name> |
 * clear}. Called once from {@code SpaceMod}.
 */
public final class BeltWorm {
	public static final EntityType<VoidmawEntity> VOIDMAW = entity("voidmaw", EntityType.Builder.<VoidmawEntity>of(VoidmawEntity::new, MobCategory.MONSTER).sized(3, 3).fireImmune().noSave()
			.clientTrackingRange(16).updateInterval(1));
	public static final EntityType<VoidmawPart> PART = entity("voidmaw_part", EntityType.Builder.<VoidmawPart>of(VoidmawPart::new, MobCategory.MISC).sized(3, 3).fireImmune().noSave().noSummon()
			.clientTrackingRange(16).updateInterval(1));
	public static final EntityType<VoidmawDebrisEntity> DEBRIS = entity("voidmaw_debris", EntityType.Builder.<VoidmawDebrisEntity>of(VoidmawDebrisEntity::new, MobCategory.MISC).sized(1, 1)
			.fireImmune().noSave().noSummon().clientTrackingRange(10).updateInterval(1));

	/** Natural spawns: a check every 10 s for each player in the belt; at most one worm within {@link #SPACING}; a cooldown after a kill. */
	public static final int CHECK_TICKS = 200, SPACING = 400, COOLDOWN_TICKS = 5 * 60 * 20;
	public static final float SPAWN_CHANCE = 1 / 24f;
	public static final int SPAWN_MIN = 70, SPAWN_MAX = 100;

	public static Item PLATE, PICKAXE, EGG;

	/** The path the body lies on, for somebody who starts seeing it. */
	public record Path(int id, List<Vector3f> points) implements CustomPacketPayload {
		public static final Type<Path> TYPE = new Type<>(ProjectHeroMod.id("voidmaw_path"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Path> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Path::id, ByteBufCodecs.VECTOR3F.apply(ByteBufCodecs.list()).cast(), Path::points,
				Path::new);

		@Override
		public Type<Path> type() {
			return TYPE;
		}
	}

	/** Where (and when, in game time) worms died: no new one near there until the cooldown is over. Plain values; cleared by ServerStateReset. */
	private record Death(Vec3 at, long when) {
	}

	private static final List<Death> DEATHS = new ArrayList<>();

	private BeltWorm() {
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> b) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id(name), b.build(name));
	}

	private static Item item(String name, Item item) {
		SpaceItems.ALL.add(Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(name), item));
		return item;
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(VOIDMAW, VoidmawEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PART, Mob.createMobAttributes());
		PLATE = item("voidmaw_plate", new SpaceMaterialItem(new Item.Properties().rarity(Rarity.RARE).fireResistant(), "voidmaw_plate"));
		PICKAXE = item("voidmaw_pickaxe", new VoidmawPickaxe(SpaceGear.STAR_ALLOY_TIER,
				new Item.Properties().rarity(Rarity.EPIC).fireResistant().attributes(PickaxeItem.createAttributes(SpaceGear.STAR_ALLOY_TIER, 1, -2.8f))));
		EGG = item("voidmaw_spawn_egg", new SpawnEggItem(VOIDMAW, 0x1A0F2E, 0x7FE8FF, new Item.Properties()));
		PayloadTypeRegistry.playS2C().register(Path.TYPE, Path.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(BeltWorm::tick);
		CommandRegistrationCallback.EVENT.register((dispatcher, ctx, env) -> registerCommand(dispatcher));
	}

	/** {@code /phrulk} (the worm shows as Rulk since v0.18.2), with the old {@code /phvoidmaw} kept as an alias. */
	private static void registerCommand(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher) {
		var root = dispatcher.register(Commands.literal("phrulk").requires(s -> s.hasPermission(2))
				.then(Commands.literal("summon").executes(c -> {
					ServerLevel level = c.getSource().getLevel();
					Vec3 look = c.getSource().getEntity() != null ? c.getSource().getEntity().getLookAngle() : new Vec3(0, 0, 1);
					Vec3 at = c.getSource().getPosition().add(look.multiply(1, 0, 1).normalize().scale(30)).add(0, 4, 0);
					return summon(level, at, c.getSource().getPosition()) == null ? 0 : 1;
				}))
				.then(Commands.literal("attack").then(Commands.argument("name", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(VoidmawEntity.ATTACKS.stream().map(a -> a.name().toLowerCase(Locale.ROOT)), b)).executes(c -> {
							String n = StringArgumentType.getString(c, "name");
							List<VoidmawEntity> all = worms(c.getSource().getLevel(), c.getSource().getPosition(), 160);
							VoidmawEntity.ATTACKS.stream().filter(a -> a.name().equalsIgnoreCase(n)).findFirst().ifPresent(a -> all.forEach(w -> w.force(a)));
							return all.size();
						})))
				.then(Commands.literal("clear").executes(c -> {
					List<VoidmawEntity> all = worms(c.getSource().getLevel(), c.getSource().getPosition(), 400);
					all.forEach(Entity::discard);
					DEATHS.clear();
					return all.size();
				})));
		dispatcher.register(Commands.literal("phvoidmaw").requires(s -> s.hasPermission(2)).redirect(root));
	}

	public static List<VoidmawEntity> worms(ServerLevel level, Vec3 at, double radius) {
		return level.getEntitiesOfClass(VoidmawEntity.class, new AABB(at, at).inflate(radius), e -> e.isAlive());
	}

	/** The space dimension's asteroids, or null anywhere else. */
	public static SpaceRocks rocks(ServerLevel level) {
		if (level.getChunkSource().getGenerator() instanceof SpaceChunkGenerator g) {
			return g.rocks(level.getChunkSource().randomState());
		}
		return null;
	}

	public static VoidmawEntity summon(ServerLevel level, Vec3 at, Vec3 lookAt) {
		VoidmawEntity w = VOIDMAW.create(level);
		if (w == null) {
			return null;
		}
		w.begin(at, lookAt);
		level.addFreshEntity(w);
		return w;
	}

	// ---------------------------------------------------------------- natural spawns

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % CHECK_TICKS != 0) {
			return;
		}
		ServerLevel space = server.getLevel(SpaceDimensions.SPACE);
		if (space == null || space.players().isEmpty()) {
			return;
		}
		long now = space.getGameTime();
		DEATHS.removeIf(d -> now - d.when > COOLDOWN_TICKS || now < d.when);
		for (ServerPlayer p : space.players()) {
			if (p.isSpectator() || p.isCreative() || !SpaceBodies.inBelt(p.getX(), p.getY(), p.getZ()) || space.random.nextFloat() >= SPAWN_CHANCE) {
				continue;
			}
			if (!canSpawnNear(p.position(), worms(space, p.position(), SPACING).size(), now)) {
				continue;
			}
			Vec3 at = spawnSpot(space, p);
			if (at != null) {
				VoidmawEntity w = summon(space, at, p.position());
				if (w != null) {
					for (ServerPlayer q : space.players()) {
						if (q.distanceToSqr(at) < 160 * 160) {
							q.displayClientMessage(Component.translatable("entity.projecthero.voidmaw.coming").withStyle(ChatFormatting.LIGHT_PURPLE), true);
						}
					}
				}
			}
		}
	}

	/** True when nothing stops a new worm near {@code at}: no worm within the spacing and no recent kill nearby. */
	public static boolean canSpawnNear(Vec3 at, int wormsNearby, long now) {
		if (wormsNearby > 0) {
			return false;
		}
		for (Death d : DEATHS) {
			if (d.at.distanceToSqr(at) < (double) SPACING * SPACING && now - d.when < COOLDOWN_TICKS && now >= d.when) {
				return false;
			}
		}
		return true;
	}

	/** It comes out of an asteroid {@link #SPAWN_MIN}..{@link #SPAWN_MAX} blocks away, inside the belt and in loaded chunks. */
	private static Vec3 spawnSpot(ServerLevel level, ServerPlayer p) {
		SpaceRocks rocks = rocks(level);
		for (int tries = 0; tries < 8; tries++) {
			double ang = level.random.nextDouble() * Math.PI * 2, r = SPAWN_MIN + level.random.nextDouble() * (SPAWN_MAX - SPAWN_MIN);
			Vec3 at = p.position().add(Math.cos(ang) * r, (level.random.nextDouble() - 0.5) * 40, Math.sin(ang) * r);
			if (!SpaceBodies.inBelt(at.x, at.y, at.z) || !level.hasChunkAt(BlockPos.containing(at))) {
				continue;
			}
			if (rocks != null) {
				SpaceRocks.Asteroid[] best = { null };
				rocks.asteroidsNear((int) at.x - 24, (int) at.x + 24, (int) at.z - 24, (int) at.z + 24, a -> {
					if (a.r() >= 6 && Math.abs(a.y() - at.y) < 24 && (best[0] == null || a.r() > best[0].r())) {
						best[0] = a;
					}
				});
				if (best[0] != null && level.hasChunkAt(BlockPos.containing(best[0].x(), best[0].y(), best[0].z()))) {
					return new Vec3(best[0].x(), best[0].y(), best[0].z());
				}
			}
			return at;
		}
		return null;
	}

	static void died(ServerLevel level, Vec3 at) {
		DEATHS.add(new Death(at, level.getGameTime()));
	}

	// ---------------------------------------------------------------- rewards

	/** One roll of {@code gameplay/voidmaw}. */
	public static List<ItemStack> loot(ServerLevel level, Vec3 at, Entity looter) {
		var table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("gameplay/voidmaw")));
		return new ArrayList<>(table.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at).withParameter(LootContextParams.THIS_ENTITY, looter)
				.create(LootContextParamSets.GIFT)));
	}

	/** One fighter's share: the loot table, some of the ore it swallowed, experience and the advancement. */
	static void reward(ServerPlayer p, Vec3 at, int swallowed) {
		com.projecthero.mod.viltrumite.ViltrumClears.safeRecord(p, com.projecthero.mod.viltrumite.ViltrumClears.Planet.BELT); // v0.18.7: the Viltrumite invasion trigger
		List<ItemStack> loot = loot(p.serverLevel(), at, p);
		int extra = Math.min(24, swallowed / 4);
		if (extra > 0) {
			loot.add(new ItemStack(SpaceItems.RAW_METEORIC_IRON, extra));
		}
		for (ItemStack s : loot) {
			if (!p.getInventory().add(s)) {
				p.drop(s, false);
			}
		}
		p.giveExperiencePoints(VoidmawEntity.EXPERIENCE);
		p.sendSystemMessage(Component.translatable("entity.projecthero.voidmaw.beaten").withStyle(ChatFormatting.GOLD));
		Rovers.award(p, "voidmaw");
	}

	/** Called by {@code ServerStateReset} when the server stops. */
	public static void clearSessionState() {
		DEATHS.clear();
	}
}
