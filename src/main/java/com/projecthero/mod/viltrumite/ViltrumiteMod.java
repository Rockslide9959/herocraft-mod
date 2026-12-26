package com.projecthero.mod.viltrumite;

import java.util.EnumMap;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.item.ModCreativeTab;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * v0.18.7: Planet Viltrum's invasion of Earth (Invincible), the registration. The trigger ({@link ViltrumClears}), the return home and
 * the scout ({@link ViltrumScout}), the invasion with its outposts ({@link ViltrumInvasion}, {@link ViltrumOutposts}), the named bosses
 * and Thragg ({@link ViltrumiteBossEntity}, {@link ThraggDuel}). See {@code docs/VILTRUMITE_INVASION_REFERENCE.md}.
 *
 * <p>The {@code space/viltrum} package (the planet, its arena, the plating, the fragments and the Star Chart) belongs to the planet
 * half; this package only owns the soldiers, the bosses, the outposts and Viltrumite Blood.
 */
public final class ViltrumiteMod {
	public static final EntityType<ViltrumiteEntity> VILTRUMITE = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("viltrumite"),
			EntityType.Builder.<ViltrumiteEntity>of(ViltrumiteEntity::new, MobCategory.MONSTER).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(10)
					.build("viltrumite"));
	private static final Map<ViltrumKind, EntityType<ViltrumiteBossEntity>> BOSSES = new EnumMap<>(ViltrumKind.class);

	public static Block HULL, HULL_LIT, CORE, PYLON;
	public static Item VILTRUMITE_BLOOD, SPAWN_EGG;

	static {
		for (ViltrumKind k : ViltrumKind.values()) {
			if (k == ViltrumKind.REGULAR) {
				continue;
			}
			BOSSES.put(k, Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id(k.id),
					EntityType.Builder.<ViltrumiteBossEntity>of((t, l) -> new ViltrumiteBossEntity(t, l, k), MobCategory.MONSTER)
							.sized(k.width(), k.height()).eyeHeight(k.height() * 0.9f).clientTrackingRange(k == ViltrumKind.THRAGG ? 16 : 12).fireImmune().build(k.id)));
		}
	}

	private ViltrumiteMod() {
	}

	public static EntityType<ViltrumiteBossEntity> boss(ViltrumKind k) {
		return BOSSES.get(k);
	}

	public static Map<ViltrumKind, EntityType<ViltrumiteBossEntity>> bosses() {
		return BOSSES;
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(VILTRUMITE, ViltrumiteEntity.createAttributes());
		BOSSES.forEach((k, t) -> FabricDefaultAttributeRegistry.register(t, ViltrumiteEntity.attributes(k)));

		BlockBehaviour.Properties hull = BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(30f, 1200f).sound(SoundType.NETHERITE_BLOCK)
				.requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK);
		HULL = block("viltrumite_hull", new Block(hull));
		HULL_LIT = block("viltrumite_hull_lit", new Block(BlockBehaviour.Properties.ofFullCopy(HULL).lightLevel(s -> 10).mapColor(MapColor.COLOR_RED)));
		CORE = block("viltrumite_core", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(20f, 1200f).sound(SoundType.NETHERITE_BLOCK)
				.lightLevel(s -> 14).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)));
		// v0.18.8: the Shield Pylons on an outpost's pillars; quick to break with a pickaxe, and while any stands the core is shielded
		PYLON = block("viltrumite_pylon", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(6f, 1200f).sound(SoundType.AMETHYST)
				.lightLevel(s -> 12).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)));
		VILTRUMITE_BLOOD = item("viltrumite_blood", new ViltrumiteBloodItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));
		SPAWN_EGG = item("viltrumite_spawn_egg", new SpawnEggItem(VILTRUMITE, 0xE8E6EC, 0x6F797A, new Item.Properties()));
		ItemGroupEvents.modifyEntriesEvent(ModCreativeTab.SUPERHEROES_KEY).register(e -> {
			if (!held()) {
				addToCreativeTab(e::accept); // v0.18.7: held back from the public release (ReleaseGate)
			}
		});

		com.projecthero.mod.viltrumite.gear.ViltrumGear.initialize(); // v0.18.11: Plating armour and weapons, the bosses' own items, trophies
		ViltrumNet.initialize();
		ViltrumScenes.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (held()) {
				return; // v0.18.7: held back from the public release -- no scout, no invasion
			}
			ViltrumScout.tick(server);
			ViltrumInvasion.tick(server);
			ViltrumRewards.tick(server); // v0.18.11: shares kept for the dead and the logged out
		});
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (state.is(CORE) && level instanceof ServerLevel sl) {
				return ViltrumInvasion.mayBreakCore(sl, pos, player);
			}
			return true;
		});
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
			if (state.is(CORE) && level instanceof ServerLevel sl) {
				ViltrumInvasion.onCoreBroken(sl, pos, player);
			} else if (state.is(PYLON) && level instanceof ServerLevel sl) {
				ViltrumInvasion.onPylonBroken(sl, pos, player);
			}
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> {
			if (!held()) {
				ViltrumCommand.register(dispatcher); // v0.18.7: no /projecthero viltrum in a public install
			}
		});
		ThraggDuel.initialize();
	}

	/** v0.18.7: the Viltrumites are held back from this release ({@code ReleaseGate.VILTRUMITES}) and the gate is off. */
	public static boolean held() {
		return com.projecthero.mod.hero.ReleaseGate.hidesFeature(com.projecthero.mod.hero.ReleaseGate.VILTRUMITES);
	}

	/** The Viltrumite items, in creative-tab order (the tab and {@code ReleaseGate}'s JEI list). */
	public static void addToCreativeTab(java.util.function.Consumer<net.minecraft.world.level.ItemLike> out) {
		out.accept(VILTRUMITE_BLOOD);
		out.accept(SPAWN_EGG);
		out.accept(HULL);
		out.accept(HULL_LIT);
		out.accept(PYLON);
	}

	private static Block block(String path, Block b) {
		Registry.register(BuiltInRegistries.BLOCK, ResourceKey.create(Registries.BLOCK, ProjectHeroMod.id(path)), b);
		Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), new BlockItem(b, new Item.Properties()));
		return b;
	}

	private static Item item(String path, Item i) {
		return Registry.register(BuiltInRegistries.ITEM, ResourceKey.create(Registries.ITEM, ProjectHeroMod.id(path)), i);
	}

	/** Whether {@code b} is one of the outposts' own blocks. */
	public static boolean ours(Block b) {
		return b == HULL || b == HULL_LIT || b == CORE || b == PYLON;
	}
}
