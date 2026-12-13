package com.projecthero.mod.space.mars.worm;

import java.util.List;
import java.util.Locale;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.gear.SpaceGear;
import com.projecthero.mod.space.mars.rover.RoverItems;
import com.projecthero.mod.space.mars.rover.Rovers;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import org.joml.Vector3f;

/**
 * v0.18.2 Mars: the Sandworm, the Thumper and the Worm Tooth Blade (docs/MARS_WORM_ROVER_REFERENCE.md). Called once from {@code MarsMod}.
 * {@code /phsandworm summon | attack <name> | reset}.
 */
public final class MarsWorm {
	public static final EntityType<SandwormEntity> SANDWORM = entity("sandworm", EntityType.Builder.<SandwormEntity>of(SandwormEntity::new, MobCategory.MONSTER).sized(2, 2).fireImmune().noSave()
			.clientTrackingRange(16).updateInterval(1));
	public static final EntityType<SandwormPart> PART = entity("sandworm_part", EntityType.Builder.<SandwormPart>of(SandwormPart::new, MobCategory.MISC).sized(4, 4).fireImmune().noSave().noSummon()
			.clientTrackingRange(16).updateInterval(1));
	public static final EntityType<WormSpitEntity> SPIT = entity("worm_spit", EntityType.Builder.<WormSpitEntity>of(WormSpitEntity::new, MobCategory.MISC).sized(1, 1).fireImmune().noSave().noSummon()
			.clientTrackingRange(10).updateInterval(1));
	public static final Block THUMPER = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("thumper"),
			new ThumperBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(2, 6).sound(SoundType.METAL).lightLevel(s -> 6).noOcclusion()));

	public static Item TOOTH, BLADE, THUMPER_ITEM, EGG;

	/** The path the body lies on, for somebody who starts seeing it. */
	public record Path(int id, List<Vector3f> points) implements CustomPacketPayload {
		public static final Type<Path> TYPE = new Type<>(ProjectHeroMod.id("sandworm_path"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Path> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Path::id, ByteBufCodecs.VECTOR3F.apply(ByteBufCodecs.list()).cast(), Path::points,
				Path::new);

		@Override
		public Type<Path> type() {
			return TYPE;
		}
	}

	private MarsWorm() {
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> b) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id(name), b.build(name));
	}

	private static Item item(String name, Item item) {
		SpaceItems.ALL.add(Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(name), item));
		return item;
	}

	public static void initialize() {
		SandwormConfig.load();
		FabricDefaultAttributeRegistry.register(SANDWORM, SandwormEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PART, Mob.createMobAttributes());
		THUMPER_ITEM = item("thumper", new BlockItem(THUMPER, new Item.Properties().stacksTo(16)) {
			@Override
			public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
				lines.add(Component.translatable("block.projecthero.thumper.desc").withStyle(ChatFormatting.GRAY));
			}
		});
		TOOTH = item("worm_tooth", new RoverItems.Described(new Item.Properties().rarity(Rarity.RARE).fireResistant()));
		BLADE = item("worm_tooth_blade", new WormToothBlade(new Item.Properties().rarity(Rarity.EPIC).fireResistant().durability(1800).attributes(SwordItem.createAttributes(SpaceGear.STAR_ALLOY_TIER, 5, -2.4f))));
		EGG = item("sandworm_spawn_egg", new SpawnEggItem(SANDWORM, 0x62291F, 0xFF943C, new Item.Properties()));
		PayloadTypeRegistry.playS2C().register(Path.TYPE, Path.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			WormHunt.tick(server);
			WormToothBlade.tick(server);
			if (server.getTickCount() % 20 == 0) {
				WormData.get(server).tick(server);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> WormToothBlade.stop(h.player));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
			if (e.level() instanceof ServerLevel level && source.getEntity() != null && (e instanceof Player || source.getEntity() instanceof Player)) {
				WormHunt.noise(level, e.position(), SandwormConfig.noise().hit);
			}
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, ctx, env) -> dispatcher.register(Commands.literal("phsandworm").requires(s -> s.hasPermission(2))
				.then(Commands.literal("summon").executes(c -> WormHunt.summon(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()), true, true) == null ? 0 : 1))
				.then(Commands.literal("attack").then(Commands.argument("name", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(ATTACKS.stream().map(a -> a.name().toLowerCase(Locale.ROOT)), b)).executes(c -> {
							String n = StringArgumentType.getString(c, "name");
							List<SandwormEntity> all = WormHunt.worms(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()), 110);
							ATTACKS.stream().filter(a -> a.name().equalsIgnoreCase(n)).findFirst().ifPresent(a -> all.forEach(w -> w.force(a)));
							return all.size();
						})))
				.then(Commands.literal("reset").executes(c -> {
					List<SandwormEntity> all = WormHunt.worms(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()), 110);
					all.forEach(w -> w.leave(c.getSource().getLevel(), "lost"));
					return all.size();
				}))));
	}

	private static final List<SandwormEntity.Act> ATTACKS = List.of(SandwormEntity.Act.BURST, SandwormEntity.Act.BREACH, SandwormEntity.Act.LUNGE, SandwormEntity.Act.SPIT, SandwormEntity.Act.SKY,
			SandwormEntity.Act.WHIRL, SandwormEntity.Act.CIRCLE, SandwormEntity.Act.ROAR);

	/** One fighter's share: {@code gameplay/sandworm}, experience, and the blade for their first worm. */
	static void reward(ServerPlayer p, boolean first) {
		com.projecthero.mod.viltrumite.ViltrumClears.safeRecord(p, com.projecthero.mod.viltrumite.ViltrumClears.Planet.MARS); // v0.18.7: the Viltrumite invasion trigger
		var table = p.server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("gameplay/sandworm")));
		List<ItemStack> loot = new java.util.ArrayList<>(table.getRandomItems(
				new LootParams.Builder(p.serverLevel()).withParameter(LootContextParams.ORIGIN, p.position()).withParameter(LootContextParams.THIS_ENTITY, p).create(LootContextParamSets.GIFT)));
		if (first) {
			loot.add(new ItemStack(BLADE));
		}
		for (ItemStack s : loot) {
			if (!p.getInventory().add(s)) {
				p.drop(s, false);
			}
		}
		p.giveExperiencePoints(SandwormConfig.stats().experience);
		p.sendSystemMessage(Component.translatable("entity.projecthero.sandworm.beaten").withStyle(ChatFormatting.GOLD));
		Rovers.award(p, "sandworm");
	}

	/** Called by {@code ServerStateReset} when the server stops. */
	public static void clearSessionState() {
		WormHunt.clear();
		WormToothBlade.clear();
	}
}
