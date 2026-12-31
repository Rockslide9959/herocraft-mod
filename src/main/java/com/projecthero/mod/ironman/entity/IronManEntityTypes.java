package com.projecthero.mod.ironman.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class IronManEntityTypes {
	public static final EntityType<IronManSuitPartEntity> SUIT_PART = register("iron_man_suit_part",
			EntityType.Builder.<IronManSuitPartEntity>of(IronManSuitPartEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					// wide enough that a piece flown in from across a Hall of Armor is visible the whole way
					.clientTrackingRange(6)
					.updateInterval(1)
					// v0.14.21: saved -- the courier carries the real armour stack, which must survive a chunk unload / restart
					.build("iron_man_suit_part"));

	/** v0.14.21: the Mark VII delivery pod (carries the real stacks; saved for the same reason). */
	public static final EntityType<IronManDeliveryPodEntity> DELIVERY_POD = register("iron_man_delivery_pod",
			EntityType.Builder.<IronManDeliveryPodEntity>of(IronManDeliveryPodEntity::new, MobCategory.MISC)
					.sized(1.1f, 2.2f)
					.clientTrackingRange(8)
					.updateInterval(1)
					.build("iron_man_delivery_pod"));

	public static final EntityType<IronManMissileEntity> MISSILE = register("iron_man_missile",
			EntityType.Builder.<IronManMissileEntity>of(IronManMissileEntity::new, MobCategory.MISC)
					.sized(0.31f, 0.31f)
					.clientTrackingRange(6)
					.updateInterval(2)
					.noSave()
					.build("iron_man_missile"));

	/** v0.17.7 round 2 (user): the Mk IV Hydro Underwater Missile (a torpedo that breaks blocks; drawn like the missile; not saved). */
	public static final EntityType<HydroTorpedoEntity> HYDRO_TORPEDO = register("iron_man_hydro_torpedo",
			EntityType.Builder.<HydroTorpedoEntity>of(HydroTorpedoEntity::new, MobCategory.MISC)
					.sized(0.31f, 0.31f)
					.clientTrackingRange(6)
					.updateInterval(1)
					.noSave()
					.build("iron_man_hydro_torpedo"));

	/** v0.15.9: Sentry Mode -- the empty suit standing on its own (carries the real stacks; saved). */
	public static final EntityType<IronManSentryEntity> SENTRY = register("iron_man_sentry",
			EntityType.Builder.<IronManSentryEntity>of(IronManSentryEntity::new, MobCategory.MISC)
					.sized(0.6f, 1.9f)
					.eyeHeight(1.62f)
					.fireImmune()
					.clientTrackingRange(10)
					.updateInterval(1)
					.build("iron_man_sentry"));

	/** v0.18.11: the Mk XI Sentinel's Aegis Dome (never saved). */
	public static final EntityType<AegisDomeEntity> AEGIS_DOME = register("iron_man_aegis_dome",
			EntityType.Builder.<AegisDomeEntity>of(AegisDomeEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					.fireImmune()
					.clientTrackingRange(8)
					.updateInterval(2)
					.noSave()
					.build("iron_man_aegis_dome"));

	/** v0.18.11: the Mk XI Sentinel's wheel barriers, and the pieces of a broken one (never saved). */
	public static final EntityType<BarrierEntity> BARRIER = register("iron_man_barrier",
			EntityType.Builder.<BarrierEntity>of(BarrierEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					.fireImmune()
					.clientTrackingRange(8)
					.updateInterval(1)
					.noSave()
					.build("iron_man_barrier"));

	/** v0.18.11: the Mk XVIII Endo-Sym's living suit (its body only: the suit is saved with its owner). */
	public static final EntityType<com.projecthero.mod.ironman.endosym.EndoSymEntity> ENDO_SYM = register("iron_man_endo_sym",
			EntityType.Builder.<com.projecthero.mod.ironman.endosym.EndoSymEntity>of(com.projecthero.mod.ironman.endosym.EndoSymEntity::new, MobCategory.MISC)
					.sized(0.6f, 1.9f)
					.fireImmune()
					.clientTrackingRange(10)
					.updateInterval(1)
					.noSave()
					.build("iron_man_endo_sym"));

	/** v0.18.11: the Mk XVIII's Silver Double. */
	public static final EntityType<com.projecthero.mod.ironman.endosym.EndoSymDouble> ENDO_SYM_DOUBLE = register("iron_man_endo_sym_double",
			EntityType.Builder.<com.projecthero.mod.ironman.endosym.EndoSymDouble>of(com.projecthero.mod.ironman.endosym.EndoSymDouble::new, MobCategory.MISC)
					.sized(0.6f, 1.9f)
					.fireImmune()
					.clientTrackingRange(10)
					.updateInterval(1)
					.noSave()
					.build("iron_man_endo_sym_double"));

	/** v0.18.11: what the Mk XII, XIII and XIV wheel weapons leave in the world (never saved). */
	public static final EntityType<ArsenalEntity> ARSENAL = register("iron_man_arsenal",
			EntityType.Builder.<ArsenalEntity>of(ArsenalEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					.fireImmune()
					.clientTrackingRange(8)
					.updateInterval(1)
					.noSave()
					.build("iron_man_arsenal"));

	/** v0.18.11: the Mk XIII Starbound's Orbital Lance (never saved). */
	public static final EntityType<OrbitalLanceEntity> ORBITAL_LANCE = register("iron_man_orbital_lance",
			EntityType.Builder.<OrbitalLanceEntity>of(OrbitalLanceEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.5f)
					.fireImmune()
					.clientTrackingRange(10)
					.updateInterval(1)
					.noSave()
					.build("iron_man_orbital_lance"));

	/** v0.17.7: an ejected Hulkbuster part, blown off the suit (fades after 30 s, never saved). */
	public static final EntityType<HulkbusterDebrisEntity> HULKBUSTER_DEBRIS = register("hulkbuster_debris",
			EntityType.Builder.<HulkbusterDebrisEntity>of(HulkbusterDebrisEntity::new, MobCategory.MISC)
					.sized(0.9f, 0.9f)
					.clientTrackingRange(8)
					.updateInterval(1)
					.noSave()
					.build("hulkbuster_debris"));

	/**
	 * v0.16.7 (user) Era I: the empty suit left standing after a Shift+C emergency eject, folding itself into its Suit
	 * Crate (carries the real stacks; saved).
	 */
	public static final EntityType<com.projecthero.mod.ironman.crate.SuitCrateFoldEntity> SUIT_CRATE_FOLD = register("suit_crate_fold",
			EntityType.Builder.<com.projecthero.mod.ironman.crate.SuitCrateFoldEntity>of(
					com.projecthero.mod.ironman.crate.SuitCrateFoldEntity::new, MobCategory.MISC)
					.sized(0.6f, 1.9f)
					.fireImmune()
					.clientTrackingRange(10)
					.updateInterval(1)
					.build("suit_crate_fold"));

	/** v0.16.7 (user) Era II: the Hulkbuster I's orbital drop crate (drops, opens, closes and lifts off on its own clock). */
	public static final EntityType<com.projecthero.mod.ironman.crate.HulkbusterCrateEntity> HULKBUSTER_CRATE = register("hulkbuster_crate",
			EntityType.Builder.<com.projecthero.mod.ironman.crate.HulkbusterCrateEntity>of(
					com.projecthero.mod.ironman.crate.HulkbusterCrateEntity::new, MobCategory.MISC)
					.sized(2.25f, 3.45f)
					.fireImmune()
					.clientTrackingRange(16)
					.updateInterval(1)
					.build("hulkbuster_crate"));

	/** v0.18.11: the crate of the Hulkbuster V2's Veronica Drop (a picture; never saved). */
	public static final EntityType<com.projecthero.mod.ironman.hulkbuster2.VeronicaCrateEntity> VERONICA_CRATE = register("veronica_crate",
			EntityType.Builder.<com.projecthero.mod.ironman.hulkbuster2.VeronicaCrateEntity>of(
					com.projecthero.mod.ironman.hulkbuster2.VeronicaCrateEntity::new, MobCategory.MISC)
					.sized(2.0f, 2.7f)
					.noSave()
					.fireImmune()
					.clientTrackingRange(10)
					.updateInterval(20)
					.build("veronica_crate"));

	/** v0.16.7 (user): the Hulkbuster's support pod -- the Replacement Pod repair and the mid-air build (one synced clock). */
	public static final EntityType<HulkbusterPodEntity> HULKBUSTER_POD = register("hulkbuster_pod",
			EntityType.Builder.<HulkbusterPodEntity>of(HulkbusterPodEntity::new, MobCategory.MISC)
					.sized(1.6f, 3.4f)
					.fireImmune()
					.clientTrackingRange(16)
					.updateInterval(1)
					.build("hulkbuster_pod"));

	/** v0.17.7 (user): the Mk II's Image Reproducer -- a gold hologram of its owner that mobs go for (never saved). */
	public static final EntityType<IronManHoloDecoyEntity> HOLO_DECOY = register("iron_man_holo_decoy",
			EntityType.Builder.<IronManHoloDecoyEntity>of(IronManHoloDecoyEntity::new, MobCategory.MISC)
					.sized(0.6f, 1.8f)
					.eyeHeight(1.62f)
					.fireImmune()
					.clientTrackingRange(8)
					.updateInterval(2)
					.noSave()
					.build("iron_man_holo_decoy"));

	/** v0.18.11: what mobs fight when they fight a standing suit (server only, never saved, never sent). */
	public static final EntityType<SentryBody> SENTRY_BODY = register("sentry_body",
			EntityType.Builder.<SentryBody>of(SentryBody::new, MobCategory.MISC)
					.sized(0.6f, 1.8f)
					.eyeHeight(1.62f)
					.fireImmune()
					.noSummon()
					.noSave()
					.build("sentry_body"));

	/**
	 * v0.17.7 (user): the Mk I left STANDING after its Shift+C eject (unpowered sentry: right-click to open the back piece by
	 * piece and step in over 10 s, iron repairs it, sneak + right-click packs it into a Suit Crate). Carries the real stacks; saved.
	 */
	public static final EntityType<com.projecthero.mod.ironman.crate.StandingSuitEntity> STANDING_SUIT = register("standing_suit",
			EntityType.Builder.<com.projecthero.mod.ironman.crate.StandingSuitEntity>of(
					com.projecthero.mod.ironman.crate.StandingSuitEntity::new, MobCategory.MISC)
					.sized(0.6f, 1.9f)
					.fireImmune()
					.clientTrackingRange(10)
					.updateInterval(1)
					.build("standing_suit"));

	/** v0.18.11 (user): a suit's case, chest unit or odd pieces where their owner died; only the owner takes it (saved, nothing destroys it). */
	public static final EntityType<LeftSuitEntity> LEFT_SUIT = register("left_suit",
			EntityType.Builder.<LeftSuitEntity>of(LeftSuitEntity::new, MobCategory.MISC)
					.sized(0.6f, 0.6f)
					.fireImmune()
					.clientTrackingRange(10)
					.updateInterval(20)
					.build("left_suit"));

	/** v0.18.11 Extremis: a nanotech suit's chest unit, or the Hulkbuster V2's pieces, on their way ({@code SuitCarrierEntity}). Holds the real stacks; saved. */
	public static final EntityType<com.projecthero.mod.ironman.extremis.SuitCarrierEntity> SUIT_CARRIER = register("suit_carrier",
			EntityType.Builder.<com.projecthero.mod.ironman.extremis.SuitCarrierEntity>of(
					com.projecthero.mod.ironman.extremis.SuitCarrierEntity::new, MobCategory.MISC)
					.sized(0.4f, 0.4f)
					.fireImmune()
					.noSummon()
					.clientTrackingRange(10)
					.updateInterval(1)
					.build("suit_carrier"));

	/**
	 * v0.17.7 (user): the Mk IV's glass dome while it is off the head -- falling off forwards at the eject, lying in front of the
	 * standing suit, rising back onto the head after the climb in. Only drawn (never an item); not saved (the stand lays it again).
	 */
	public static final EntityType<com.projecthero.mod.ironman.crate.GlassDomeEntity> GLASS_DOME = register("glass_dome",
			EntityType.Builder.<com.projecthero.mod.ironman.crate.GlassDomeEntity>of(
					com.projecthero.mod.ironman.crate.GlassDomeEntity::new, MobCategory.MISC)
					.sized(0.6f, 0.58f)
					.fireImmune()
					.clientTrackingRange(10)
					.updateInterval(1)
					.noSave()
					.build("glass_dome"));

	/** v0.17.7 (user): the Mk I's Shift+V Scrap Mine (arms after 1 s, bursts when a hostile steps near; never saved). */
	public static final EntityType<ScrapMineEntity> SCRAP_MINE = register("scrap_mine",
			EntityType.Builder.<ScrapMineEntity>of(ScrapMineEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.15f)
					.fireImmune()
					.clientTrackingRange(8)
					.updateInterval(2)
					.build("scrap_mine"));

	/** v0.18.11 (user): the Mk IV's Sneak+C Depth Charge (never saved). */
	public static final EntityType<DepthChargeEntity> DEPTH_CHARGE = register("iron_man_depth_charge",
			EntityType.Builder.<DepthChargeEntity>of(DepthChargeEntity::new, MobCategory.MISC)
					.sized(0.7f, 0.7f)
					.fireImmune()
					.clientTrackingRange(8)
					.updateInterval(2)
					.noSave()
					.build("iron_man_depth_charge"));

	/** v0.18.11 (user): the Mk V's Sneak+C Shock Trap, sent only to its owner and their squad (never saved). */
	public static final EntityType<ShockTrapEntity> SHOCK_TRAP = register("iron_man_shock_trap",
			EntityType.Builder.<ShockTrapEntity>of(ShockTrapEntity::new, MobCategory.MISC)
					.sized(0.5f, 0.1f)
					.fireImmune()
					.clientTrackingRange(4)
					.updateInterval(4)
					.noSave()
					.build("iron_man_shock_trap"));

	private IronManEntityTypes() {
	}

	public static void initialize() {
		com.projecthero.mod.ironman.IronManSounds.initialize(); // v0.14.21
		com.projecthero.mod.ironman.IronManSuitUpSounds.initialize(); // v0.18.11
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(HOLO_DECOY,
				IronManHoloDecoyEntity.createAttributes());
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(SENTRY_BODY, SentryBody.createAttributes());
	}

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String path, EntityType<T> type) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ProjectHeroMod.id(path));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, type);
	}
}
