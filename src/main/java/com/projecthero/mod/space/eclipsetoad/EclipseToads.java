package com.projecthero.mod.space.eclipsetoad;

import java.util.Arrays;
import java.util.List;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.gear.SpaceGear;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.2: everything of the Eclipse Toad, the boss under the Maw (docs/SPACE_REFERENCE.md): its entities, sounds, items, the horn's way in
 * ({@link #hornBlown}), the rewards and {@code /pheclipse summon | phase <1-3> | attack <name> | reset}.
 */
public final class EclipseToads {
	public static final SoundEvent CROAK = sound("croak"), ROAR = sound("roar"), WAKE = sound("wake"), SLAM = sound("slam"), BITE = sound("bite"), STEP = sound("step"), INHALE = sound("inhale"),
			GULP = sound("gulp"), TONGUE = sound("tongue"), SPIT = sound("spit"), HEART_BEAT = sound("heart"), DEATH = sound("death"), MUSIC = sound("music"), HURT = sound("hurt");

	public static final EntityType<EclipseToadEntity> TOAD = entity("eclipse_toad", EntityType.Builder.<EclipseToadEntity>of(EclipseToadEntity::new, MobCategory.MONSTER)
			.sized(EclipseToadEntity.WIDTH, EclipseToadEntity.HEIGHT).fireImmune().noSave().clientTrackingRange(16).updateInterval(1));
	public static final EntityType<EclipseToadPart> PART = entity("eclipse_toad_part", EntityType.Builder.<EclipseToadPart>of(EclipseToadPart::new, MobCategory.MISC)
			.sized(4, 4).fireImmune().noSave().noSummon().clientTrackingRange(16).updateInterval(1));
	public static final EntityType<ToadHeartEntity> HEART = entity("toad_heart", EntityType.Builder.<ToadHeartEntity>of(ToadHeartEntity::new, MobCategory.MISC)
			.sized(ToadHeartEntity.WIDTH, ToadHeartEntity.HEIGHT).fireImmune().noSave().noSummon().clientTrackingRange(4));

	public static final Block FLESH = block("toad_flesh", new Block(flesh().lightLevel(s -> 4)));
	public static final Block FLESH_FOLD = block("toad_flesh_fold", new Block(flesh().lightLevel(s -> 4)));
	public static final Block BILE = block("toad_bile", new BileBlock(flesh().lightLevel(s -> 11).noOcclusion()));
	public static final Block TROPHY = block("eclipse_toad_trophy", new ToadTrophyBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(2, 12).sound(SoundType.BONE_BLOCK)
			.lightLevel(s -> 5).noOcclusion()));

	/** Where somebody in its stomach goes back to if they log out in there. */
	public static final AttachmentType<GlobalPos> SWALLOWED = AttachmentRegistry.create(ProjectHeroMod.id("toad_swallowed"), b -> b.persistent(GlobalPos.CODEC));

	public static Item TOOTH, MOONBITE, TROPHY_ITEM, EGG;

	private EclipseToads() {
	}

	private static SoundEvent sound(String name) {
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath("projecthero_eclipse_toad", name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> b) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id(name), b.build(name));
	}

	private static BlockBehaviour.Properties flesh() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(-1, 3600000).noLootTable().sound(SoundType.SLIME_BLOCK).pushReaction(PushReaction.BLOCK)
				.isValidSpawn((s, l, p, t) -> false);
	}

	private static <T extends Block> T block(String name, T block) {
		return Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id(name), block);
	}

	private static Item item(String name, Item item) {
		SpaceItems.ALL.add(Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(name), item));
		return item;
	}

	/** Called once from {@code SpaceMod.initialize}, after the space gear and mobs. */
	public static void initialize() {
		EclipseToadConfig.load();
		FabricDefaultAttributeRegistry.register(TOAD, EclipseToadEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PART, Mob.createMobAttributes());
		FabricDefaultAttributeRegistry.register(HEART, Mob.createMobAttributes().add(Attributes.MAX_HEALTH, EclipseToadConfig.swallow().heartHealth).add(Attributes.KNOCKBACK_RESISTANCE, 1));
		TOOTH = item("moon_eater_tooth", new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
		MOONBITE = item("moonbite", new MoonbiteItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant().durability(2200)
				.attributes(SwordItem.createAttributes(SpaceGear.STAR_ALLOY_TIER, 6, -2.8f))));
		TROPHY_ITEM = item("eclipse_toad_trophy", new BlockItem(TROPHY, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
		EGG = item("eclipse_toad_spawn_egg", new SpawnEggItem(TOAD, 0x2C2E38, 0xFFB02E, new Item.Properties()));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 == 0) {
				ToadData.get(server).tick(server);
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			GlobalPos back = handler.player.getAttached(SWALLOWED);
			if (back != null) {
				handler.player.removeAttached(SWALLOWED);
				ServerLevel level = server.getLevel(back.dimension());
				if (level != null) {
					handler.player.teleportTo(level, back.pos().getX() + 0.5, back.pos().getY(), back.pos().getZ() + 0.5, handler.player.getYRot(), 0);
				}
			}
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, ctx, env) -> dispatcher.register(Commands.literal("pheclipse").requires(s -> s.hasPermission(2))
				.then(Commands.literal("summon").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					return raise(p.serverLevel(), p.blockPosition(), p.getYRot()) == null ? 0 : 1;
				}))
				.then(Commands.literal("phase").then(Commands.argument("phase", IntegerArgumentType.integer(1, 3)).executes(c -> each(c.getSource(),
						t -> t.forcePhase(IntegerArgumentType.getInteger(c, "phase"))))))
				.then(Commands.literal("attack").then(Commands.argument("name", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(ATTACKS.stream().map(a -> a.name().toLowerCase(java.util.Locale.ROOT)), b))
						.executes(c -> {
							String n = StringArgumentType.getString(c, "name");
							return ATTACKS.stream().filter(a -> a.name().equalsIgnoreCase(n)).findFirst().map(a -> each(c.getSource(), t -> t.force(a))).orElse(0);
						})))
				.then(Commands.literal("reset").executes(c -> each(c.getSource(), t -> t.sink(c.getSource().getLevel()))))));
	}

	private static final List<EclipseToadEntity.Act> ATTACKS = Arrays.asList(EclipseToadEntity.Act.BITE, EclipseToadEntity.Act.SLAM, EclipseToadEntity.Act.SWAT_R, EclipseToadEntity.Act.SWAT_L,
			EclipseToadEntity.Act.INHALE, EclipseToadEntity.Act.TONGUE, EclipseToadEntity.Act.LEAP, EclipseToadEntity.Act.DIVE, EclipseToadEntity.Act.ROAR);

	private static int each(CommandSourceStack source, java.util.function.Consumer<EclipseToadEntity> what) {
		List<EclipseToadEntity> all = near(source.getLevel(), BlockPos.containing(source.getPosition()));
		all.forEach(what);
		source.sendSuccess(() -> Component.literal("Eclipse Toads: " + all.size()), false);
		return all.size();
	}

	public static List<EclipseToadEntity> near(ServerLevel level, BlockPos pos) {
		return level.getEntitiesOfClass(EclipseToadEntity.class, new AABB(pos).inflate(110), e -> !e.isRemoved());
	}

	/** It comes up out of the ground at {@code pos} (its home), with the whole wake-up. */
	public static EclipseToadEntity raise(ServerLevel level, BlockPos pos, float yaw) {
		EclipseToadEntity e = TOAD.create(level);
		if (e != null) {
			e.setHome(pos);
			e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
			e.setYBodyRot(yaw);
			e.setYHeadRot(yaw);
			e.bury();
			level.addFreshEntity(e);
			e.beginWake();
		}
		return e;
	}

	/** <b>The Bone Horn's way in:</b> blown at the bottom of the Maw whose floor's middle is {@code marker}. One toad at a time. */
	public static void hornBlown(ServerLevel level, BlockPos marker, ServerPlayer player) {
		if (near(level, marker).isEmpty()) {
			double dx = player.getX() - marker.getX() - 0.5, dz = player.getZ() - marker.getZ() - 0.5;
			raise(level, marker, (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90);
		}
	}

	/** One fighter's share: {@code gameplay/eclipse_toad}, experience, and the Moonfolk's thanks. */
	static void reward(ServerPlayer p) {
		com.projecthero.mod.viltrumite.ViltrumClears.safeRecord(p, com.projecthero.mod.viltrumite.ViltrumClears.Planet.MOON); // v0.18.7: the Viltrumite invasion trigger
		var table = p.server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("gameplay/eclipse_toad")));
		for (ItemStack s : table.getRandomItems(new LootParams.Builder(p.serverLevel()).withParameter(LootContextParams.ORIGIN, p.position())
				.withParameter(LootContextParams.THIS_ENTITY, p).create(LootContextParamSets.GIFT))) {
			if (!p.getInventory().add(s)) {
				p.drop(s, false);
			}
		}
		p.giveExperiencePoints(EclipseToadConfig.stats().experience);
		p.sendSystemMessage(Component.translatable("entity.projecthero.eclipse_toad.beaten").withStyle(ChatFormatting.GOLD));
		com.projecthero.mod.space.village.MoonVillages.bossBeaten(java.util.List.of(p));
	}
}
