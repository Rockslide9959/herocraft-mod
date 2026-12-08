package com.projecthero.mod.space.mars.fighters;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.mars.api.TrialCast;
import com.projecthero.mod.space.mars.rover.RoverVehicle;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

/** v0.18.2 Mars: the ten matches, Kharak, the gladiator gear (docs/MARS_FIGHTERS_REFERENCE.md). Called once from {@code MarsMod}. */
public final class MarsFighters {
	public static final EntityType<LegionaryEntity> RECRUIT = person("mars_recruit", LegionaryEntity::new, 0.6f, 1.95f);
	public static final EntityType<LegionaryEntity> GUARD = person("mars_guard", LegionaryEntity::new, 0.6f, 1.95f);
	public static final EntityType<DustHoundEntity> HOUND = person("dust_hound", DustHoundEntity::new, 1, 1);
	public static final EntityType<CrystalCrawlerEntity> CRAWLER = person("crystal_crawler", CrystalCrawlerEntity::new, 1.5f, 0.95f);
	/** In {@link PrisonerEntity.Who} order. */
	@SuppressWarnings("unchecked")
	public static final EntityType<PrisonerEntity>[] PRISONERS = new EntityType[] { person("prisoner_brute", PrisonerEntity::new, 0.8f, 2), person("prisoner_archer", PrisonerEntity::new, 0.6f, 1.95f),
			person("prisoner_healer", PrisonerEntity::new, 0.6f, 1.95f), person("prisoner_blade", PrisonerEntity::new, 0.6f, 1.95f) };
	public static final EntityType<DustWraithEntity> WRAITH = person("dust_wraith", DustWraithEntity::new, 0.6f, 1.95f);
	public static final EntityType<CinderguardEntity> CINDERGUARD = entity("cinderguard",
			EntityType.Builder.<CinderguardEntity>of(CinderguardEntity::new, MobCategory.MONSTER).sized(0.7f, 2).fireImmune().clientTrackingRange(10));
	public static final EntityType<TwinEntity> PHOBOS = person("phobos", TwinEntity::new, 0.8f, 2);
	public static final EntityType<TwinEntity> DEIMOS = person("deimos", TwinEntity::new, 0.6f, 1.95f);
	public static final EntityType<GorehornEntity> GOREHORN = giant("gorehorn", GorehornEntity::new, MobCategory.MONSTER, 2.8f, 3.4f);
	public static final EntityType<KharakEntity> KHARAK = giant("kharak", KharakEntity::new, MobCategory.MONSTER, 2.2f, 4.9f);
	public static final EntityType<FighterPart> PART = giant("mars_fighter_part", FighterPart::new, MobCategory.MISC, 1, 1);
	public static final EntityType<GladiatorShot> SHOT = giant("gladiator_shot", GladiatorShot::new, MobCategory.MISC, 0.5f, 0.5f);
	public static final EntityType<ThrownArenaSpear> ARENA_SPEAR = giant("thrown_arena_spear", ThrownArenaSpear::new, MobCategory.MISC, 0.4f, 0.4f);
	public static final EntityType<WarChariotEntity> CHARIOT = giant("war_chariot", WarChariotEntity::new, MobCategory.MISC, RoverVehicle.WIDTH, RoverVehicle.HEIGHT);

	private MarsFighters() {
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> b) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id(name), b.build(name));
	}

	private static <T extends Entity> EntityType<T> person(String name, EntityType.EntityFactory<T> f, float w, float h) {
		return entity(name, EntityType.Builder.of(f, MobCategory.MONSTER).sized(w, h).clientTrackingRange(10));
	}

	/** Never saved, seen from far off, moved every tick. */
	private static <T extends Entity> EntityType<T> giant(String name, EntityType.EntityFactory<T> f, MobCategory c, float w, float h) {
		return entity(name, EntityType.Builder.of(f, c).sized(w, h).fireImmune().noSave().clientTrackingRange(16).updateInterval(1));
	}

	private static void egg(String name, EntityType<? extends Mob> type, int a, int b) {
		SpaceItems.ALL.add(Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id(name + "_spawn_egg"), new SpawnEggItem(type, a, b, new Item.Properties())));
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(RECRUIT, LegionaryEntity.recruit());
		FabricDefaultAttributeRegistry.register(GUARD, LegionaryEntity.guard());
		FabricDefaultAttributeRegistry.register(HOUND, DustHoundEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(CRAWLER, CrystalCrawlerEntity.createAttributes());
		for (PrisonerEntity.Who who : PrisonerEntity.Who.values()) {
			FabricDefaultAttributeRegistry.register(PRISONERS[who.ordinal()], PrisonerEntity.attributes(who));
		}
		FabricDefaultAttributeRegistry.register(WRAITH, DustWraithEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(CINDERGUARD, CinderguardEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PHOBOS, TwinEntity.phobos());
		FabricDefaultAttributeRegistry.register(DEIMOS, TwinEntity.deimos());
		FabricDefaultAttributeRegistry.register(GOREHORN, GorehornEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(KHARAK, KharakEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(PART, Mob.createMobAttributes());
		GladiatorGear.initialize();
		Matches.register();
		egg("mars_recruit", RECRUIT, 0x8A1620, 0xBD852F);
		egg("mars_guard", GUARD, 0x450916, 0xDBA747);
		egg("dust_hound", HOUND, 0xA2522B, 0x2A1009);
		egg("crystal_crawler", CRAWLER, 0x833C1E, 0xFF6650);
		egg("dust_wraith", WRAITH, 0xD28A57, 0xFFBE40);
		egg("cinderguard", CINDERGUARD, 0x1A1B22, 0xFF7A20);
		TrialCast.register(TrialCast.Role.CAPTOR, (level, v) -> (v == 0 ? GUARD : RECRUIT).create(level));
		TrialCast.register(TrialCast.Role.GUARD, (level, v) -> GUARD.create(level));
		TrialCast.register(TrialCast.Role.PRISONER, (level, v) -> PRISONERS[Math.floorMod(v, 4)].create(level));
	}

	/** Called by {@code ServerStateReset} when the server stops: clear anything holding worlds, entities or block states. */
	public static void clearSessionState() {
		// the matches hold their own state and the Trials drop those; nothing static here holds a world
	}
}
