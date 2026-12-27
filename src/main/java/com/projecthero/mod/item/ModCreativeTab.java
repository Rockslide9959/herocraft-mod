package com.projecthero.mod.item;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModCreativeTab {
	public static final ResourceKey<CreativeModeTab> SUPERHEROES_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
			ProjectHeroMod.id("superheroes"));

	/**
	 * v0.6.19: a dedicated tab for <em>everything</em> Iron Man — the Arc Reactor, the Stark Fabricator
	 * and Suit Platform blocks, every component, every blueprint and all the armour pieces (listed
	 * Mark I → Mark II → …). None of it appears in the main Superheroes tab any more; this is the one
	 * place to find it. (Superseded the old "Iron Man Armour" tab, which held only the armour pieces.)
	 */
	public static final ResourceKey<CreativeModeTab> IRON_MAN_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
			ProjectHeroMod.id("iron_man"));

	public static final CreativeModeTab IRON_MAN = FabricItemGroup.builder()
			.title(Component.translatable("itemGroup.projecthero.iron_man"))
			.icon(() -> new ItemStack(ModItems.TAB_ICON_IRON_MAN)) // v0.16.7: a dedicated icon sprite
			.displayItems((parameters, output) -> {
				// The Arc Reactor, the machines, the reactor core + suitcase, then every blueprint, then
				// the components (basic → advanced), then all the armour ordered by mark. See
				// IronManItems.addToCreativeTab for the exact order.
				com.projecthero.mod.ironman.item.IronManItems.addToCreativeTab(output);
				com.projecthero.mod.ironman.furnace.StarkFurnaces.addToCreativeTab(output); // v0.14.26
			})
			.build();

	/**
	 * The Punisher tab: every firearm, all four ammunition types, the crafting components, the
	 * tactical armour set and the Vigilante Training Manual. Nothing Punisher goes in the Superheroes
	 * tab (spec section 41 -- do not clutter unrelated tabs).
	 */
	public static final ResourceKey<CreativeModeTab> PUNISHER_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
			ProjectHeroMod.id("punisher"));

	public static final CreativeModeTab PUNISHER = FabricItemGroup.builder()
			.title(Component.translatable("itemGroup.projecthero.punisher"))
			.icon(() -> new ItemStack(com.projecthero.mod.firearm.item.FirearmItems.PUNISHER_PISTOL))
			.displayItems((parameters, output) -> {
				com.projecthero.mod.firearm.item.FirearmItems.addToCreativeTab(output);
				com.projecthero.mod.punisher.item.PunisherItems.addToCreativeTab(output);
				// The tactical armour + Vigilante Training Manual are appended here once Phase 4 adds them.
			})
			.build();

	public static final CreativeModeTab SUPERHEROES = FabricItemGroup.builder()
			.title(Component.translatable("itemGroup.projecthero.superheroes"))
			.icon(() -> new ItemStack(ModItems.TAB_ICON_SUPERHEROES)) // v0.16.7: was the tiny 3D Mjolnir
			.displayItems((parameters, output) -> {
				output.accept(ModItems.MJOLNIR);
				output.accept(ModItems.STORMBREAKER);
				output.accept(ModItems.UNFORGED_STORMBREAKER);
				output.accept(ModItems.POWER_SUPPRESSOR);
				output.accept(ModItems.HUSK_HORDE_EGG);
				output.accept(com.projecthero.mod.symbiote.item.SymbioteHostItems.SYMBIOTE_VIAL);
				output.accept(com.projecthero.mod.symbiote.item.SymbioteHostItems.SYMBIOTE_VIAL_FILLED);
				// v0.13.19: the Symbiote Meteorite (break it and a free Symbiote crawls out) -- for admins.
				output.accept(com.projecthero.mod.symbiote.block.SymbioteBlocks.SYMBIOTE_METEORITE_ITEM);
				// HeroPack experimental-power items (research notes, reagents, serums, guide).
				com.projecthero.mod.hero.item.HeroPackItems.addToCreativeTab(output);
				// v0.13.18: the three random-power serums.
				com.projecthero.mod.hero.item.RandomPowerSerumItem.addToCreativeTab(output);
				// v0.17.5: loot & progression -- the four Hero Vaults, gear-tier materials, hero supplies, Locators.
				com.projecthero.mod.loot.LootItems.addToCreativeTab(output);
				com.projecthero.mod.gear.GearItems.addToCreativeTab(output); // v0.17.5: gear tiers I-IV
				com.projecthero.mod.hideout.item.HideoutItems.addToCreativeTab(output); // v0.17.5: hideout artifacts
				com.projecthero.mod.prison.PrisonItems.addToCreativeTab(output); // v0.18.7: Supervillain Prison
				com.projecthero.mod.alarm.block.AlarmBlocks.addToCreativeTab(output); // v0.17.7: alarm blocks + keycard
				com.projecthero.mod.vaultdungeon.item.VaultItems.addToCreativeTab(output); // v0.17.5: The Vault's artifacts + blocks
				com.projecthero.mod.subpen.SubPenMod.addToCreativeTab(output); // v0.18.7: the Sunken Submarine Pen
				com.projecthero.mod.skyfortress.item.SkyFortressItems.addToCreativeTab(output); // v0.17.7: Sky Fortress items + blocks
				com.projecthero.mod.temple.item.TempleItems.addToCreativeTab(output); // v0.17.7: the Ancient Temple
				com.projecthero.mod.coraltemple.CoralTempleMod.addToCreativeTab(output); // v0.18.7: the Coral Temple of the Tide
				com.projecthero.mod.kree.item.KreeItems.addToCreativeTab(output); // v0.18.7: the Kree Warship
				com.projecthero.mod.abyssalrig.item.RigItems.addToCreativeTab(output); // v0.18.7: the Abyssal Research Rig
				com.projecthero.mod.abyssalrig.block.RigBlocks.addToCreativeTab(output);
				com.projecthero.mod.leviathan.item.LeviathanItems.addToCreativeTab(output); // v0.18.7: Leviathan's Graveyard
				com.projecthero.mod.ghostgalleon.GalleonItems.addToCreativeTab(output); // v0.18.7: Ghost Galleon Wreck items + blocks
				com.projecthero.mod.atlantis.item.AtlantisItems.addToCreativeTab(output); // v0.18.7: the Sunken Atlantean City
				com.projecthero.mod.hellgate.item.HellGateItems.addToCreativeTab(output); // v0.18.7: Mephisto's Hell Gate
				com.projecthero.mod.hero.device.ModDevices.addToCreativeTab(output);
				// Iron Man has its own dedicated tab now (v0.6.19) — nothing Iron Man goes in here.
				// Zombie Raid: Grave Essence, artifacts, raid weapons, trophies, the Cursed Grave block.
				com.projecthero.mod.grave.item.GraveItems.addToCreativeTab(output);
				// Supervillain Village Raid: Villain Cache, Supervillain Token, Power Fragment, trophies.
				com.projecthero.mod.event.raid.SupervillainRaidItems.addToCreativeTab(output);
				// v0.14.25: Syndicate Bust: Police Scanner, Villain Dossier, Kingpin's Cane, the stash, spawn eggs.
				com.projecthero.mod.syndicate.SyndicateItems.addToCreativeTab(output);
				// v0.14.25: Carnage: Crimson Biomass and the spawn eggs.
				com.projecthero.mod.carnage.CarnageItems.addToCreativeTab(output);
				// v0.15.1: Sentinel Purge: the Trask Signal, Sentinel Circuitry, the Master Mold Core, spawn eggs.
				com.projecthero.mod.sentinel.item.SentinelItems.addToCreativeTab(output);
				// v0.15.12: Ultron Uprising: the Ultron Beacon, Vibranium Plating, the Ultron Core, the Mind Stone, spawn eggs.
				com.projecthero.mod.ultron.item.UltronItems.addToCreativeTab(output);
				// v0.16.1: Frost Giant Assault: the Jotunheim Rune Stone, Rime Shards, the Jotun Skull, the Casket, spawn eggs.
				com.projecthero.mod.frostgiant.item.FrostGiantItems.addToCreativeTab(output);
				com.projecthero.mod.galactus.item.GalactusItems.addToCreativeTab(output); // v0.16.1
				com.projecthero.mod.doomsday.DoomsdayItems.addToCreativeTab(output); // v0.17.2
				if (!com.projecthero.mod.doctordoom.DoctorDoom.held()) {
					com.projecthero.mod.doctordoom.DoomItems.addToCreativeTab(output); // v0.18.7 (held back from the public release)
				}
				com.projecthero.mod.ultron.contagion.item.ContagionItems.addToCreativeTab(output); // v0.16.1
				// Spider-Man: the Arachnid Mutagen that evolves Spider Adhesion into the Hero Class.
				com.projecthero.mod.spider.item.SpiderItems.addToCreativeTab(output);
				// Max Steel: the T.U.R.B.O. Stabilizer for bonding with Steel below Level 30.
				com.projecthero.mod.maxsteel.item.MaxSteelItems.addToCreativeTab(output);
				// Green Lantern: the Power Ring, Lantern Core, suit pieces and Power Battery block.
				com.projecthero.mod.greenlantern.item.GreenLanternItems.addToCreativeTab(output);
				// Wolverine: the Adamantium Serum that ascends Super Regeneration into the Hero Class.
				com.projecthero.mod.wolverine.item.WolverineItems.addToCreativeTab(output);
				// All Might: the Vestige of One For All and the costume pieces.
				com.projecthero.mod.allmight.item.AllMightItems.addToCreativeTab(output);
				// Hulk: the Gamma Serum (loot-only in survival) and the Gamma Reactor block.
				com.projecthero.mod.hulk.item.HulkItems.addToCreativeTab(output);
				// v0.14.8 Super Soldier: the unrefined and refined Super Soldier Serum.
				com.projecthero.mod.supersoldier.item.SuperSoldierItems.addToCreativeTab(output);
				// Kryptonian (v0.14.8): the Kryptonian Crystal, kryptonite and the Meteor Core.
				com.projecthero.mod.kryptonian.item.KryptonianItems.addToCreativeTab(output);
				// v0.15.13 Nova: the Nova Corps Helmet and the Centurion's spawn egg.
				com.projecthero.mod.nova.item.NovaItems.addToCreativeTab(output);
				// v0.16.5 Ghost Rider: Mephisto's Contract
				com.projecthero.mod.ghostrider.item.GhostRiderItems.addToCreativeTab(output);
				// v0.17.2 Stands: the Stand Arrow
				com.projecthero.mod.stand.item.StandItems.addToCreativeTab(output);
				// v0.16.5 Blue Beetle: the Scarab
				com.projecthero.mod.bluebeetle.item.BlueBeetleItems.addToCreativeTab(output);
				// v0.17.3 Black Panther: the Heart-Shaped Herb and its soup
				com.projecthero.mod.blackpanther.item.BlackPantherItems.addToCreativeTab(output);
				com.projecthero.mod.incursion.IncursionItems.addToCreativeTab(output); // v0.18.11
				com.projecthero.mod.doomarmour.item.DoomArmourItems.addToCreativeTab(output); // v0.18.11
				output.accept(com.projecthero.mod.shangchi.item.TenRingsItem.TEN_RINGS); // v0.18.11
				com.projecthero.mod.shangchi.item.ShangOutfitItem.addToCreativeTab(output);
				// v0.17.3 Undead: the Undead Card
				com.projecthero.mod.undead.item.UndeadItems.addToCreativeTab(output);
				// the Saiyan: Saiyan Blood, the Ki and Ritual Beacons
				com.projecthero.mod.saiyan.item.SaiyanItems.addToCreativeTab(output);
				// v0.17.3 the Spin: the Zeppeli Steel Balls
				com.projecthero.mod.spin.SpinItems.addToCreativeTab(output);
				// v0.17.3 Starfire: the Tamaranean Starstone
				com.projecthero.mod.starfire.item.StarfireItems.addToCreativeTab(output);
				// v0.17.3 Raven: the Book of Azarath
				com.projecthero.mod.raven.RavenItems.addToCreativeTab(output);
				com.projecthero.mod.beastboy.BeastBoyItems.addToCreativeTab(output); // v0.17.3 Beast Boy: the Sakutia Serum
				com.projecthero.mod.doctorfate.DoctorFateItems.addToCreativeTab(output); // v0.17.3: Doctor Fate
				com.projecthero.mod.vision.VisionCradle.addToCreativeTab(output); // v0.17.3: Vision -- the Synthezoid Cradle
				// v0.18.2: these five can be held back from a release (ReleaseGate); held back v0.18.2-v0.18.6, shipped to everyone in v0.18.7
				if (!com.projecthero.mod.hero.ReleaseGate.hidesHero("rogue")) {
					com.projecthero.mod.rogue.RogueItems.addToCreativeTab(output); // v0.18.2: Rogue
				}
				com.projecthero.mod.mutant.XGene.addToCreativeTab(output);
				if (!com.projecthero.mod.hero.ReleaseGate.hidesHero("gambit")) {
					com.projecthero.mod.gambit.item.GambitSuitItem.addToCreativeTab(output); // v0.18.2: Gambit's suit
				}
				if (!com.projecthero.mod.hero.ReleaseGate.hidesHero("adam_warlock")) {
					com.projecthero.mod.adamwarlock.AdamWarlockPod.addToCreativeTab(output); // v0.18.2: Adam Warlock -- the Sovereign Birthing Pod
				}
				if (!com.projecthero.mod.hero.ReleaseGate.hidesHero("asta")) { // v0.18.8: held back again
					com.projecthero.mod.asta.AstaItems.addToCreativeTab(output); // v0.18.7: Asta -- the five-leaf grimoire, the altar, the swords
				}
				if (!com.projecthero.mod.hero.ReleaseGate.hidesHero("arthur")) {
					com.projecthero.mod.arthur.ArthurItems.addToCreativeTab(output); // v0.18.2: Arthur -- the Sword in the Stone, Excalibur
				}
				if (!com.projecthero.mod.hero.ReleaseGate.hidesHero("luffy")) { // v0.18.8: held back again
					com.projecthero.mod.luffy.LuffyItems.addToCreativeTab(output); // v0.18.7: the Gum-Gum Fruit
				}
				com.projecthero.mod.sentry.item.SentryItems.addToCreativeTab(output); // v0.17.5: the Sentry Serum and the O.X.E. vat
				// v0.17.1 the Falcon: the Goggles, the EXO-7 Wing Pack and the Flight Suit
				com.projecthero.mod.falcon.item.FalconItems.addToCreativeTab(output);
				com.projecthero.mod.antman.AntManItems.addToCreativeTab(output); // v0.18.11 Ant-Man (shipped to everyone 2026-12-25)
				// v0.17.1 the Omnitrix: the watch, the Meteor Scanner, the Plumber Alloy, the Containment Core and Pod
				if (com.projecthero.mod.omnitrix.OmnitrixFeature.enabled()) {
					com.projecthero.mod.omnitrix.item.OmnitrixItems.addToCreativeTab(output);
				}
				// v0.16.6 the Miraculous: the Miraculous Box, the three jewels, Camembert and macarons
				com.projecthero.mod.miraculous.item.MiraculousItems.addToCreativeTab(output);
				// v0.16.7 the Quirks: the seven Quirk Serums and the Quirk Trigger
				com.projecthero.mod.quirk.item.QuirkItems.addToCreativeTab(output);
				// v0.14.11: the Flash Suit (the ring itself only exists holding a suit)
				com.projecthero.mod.flash.FlashSuit.addToCreativeTab(output);
				// v0.14.12: the Horde blocks and the new mobs' spawn eggs
				com.projecthero.mod.horde.HordeBlocks.addToCreativeTab(output);
				// Moon Knight: the Scarab of Khonshu (loot-only in survival) and the Altar of Khonshu.
				com.projecthero.mod.moonknight.temple.KhonshuTemple.addToCreativeTab(output);
				// Thor: the H-conjured armour (creative-only for testing; in survival it is summoned, not crafted).
				com.projecthero.mod.thorarmor.ThorArmorItems.addToCreativeTab(output);
				// Titan Shifter: the Titan Serum.
				com.projecthero.mod.titanshifter.item.TitanShifterItems.addToCreativeTab(output);
				// The Abyssal Behemoth: its unique boss material.
				com.projecthero.mod.behemoth.BehemothItems.addToCreativeTab(output);
				// v0.13.18 Darkseid Raid: Boom Tube Beacon, Omega Core/Shard, Mother Box, Omega Relic, spawn eggs.
				com.projecthero.mod.darkseid.item.DarkseidItems.addToCreativeTab(output);
				com.projecthero.mod.cyborg.item.CyborgItems.addToCreativeTab(output); // v0.17.7: the Crude Mother Box
			})
			.build();

	private ModCreativeTab() {
	}

	public static void initialize() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, SUPERHEROES_KEY, SUPERHEROES);
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, IRON_MAN_KEY, IRON_MAN);
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, PUNISHER_KEY, PUNISHER);
	}
}
