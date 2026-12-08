package com.projecthero.mod.gametest;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceSpawnRules;
import com.projecthero.mod.space.gear.AresCrystalCoreItem;
import com.projecthero.mod.space.gear.Helium3Boost;
import com.projecthero.mod.space.gear.SpaceGear;
import com.projecthero.mod.space.mob.CryoStalkerEntity;
import com.projecthero.mod.space.mob.LunarSentinelEntity;
import com.projecthero.mod.space.mob.MartianRaiderEntity;
import com.projecthero.mod.space.mob.RaiderPatrols;
import com.projecthero.mod.space.mob.SpaceBoltEntity;
import com.projecthero.mod.space.mob.SpaceHostile;
import com.projecthero.mod.space.mob.SpaceMobSpawns;
import com.projecthero.mod.space.mob.SpaceMobs;
import com.projecthero.mod.space.mob.SpacePirateEntity;
import com.projecthero.mod.space.oxygen.SpaceLifeSupport;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 space phase 3: the four space mobs (registrations, loot, spawn rules, their attacks and effects) and the new gear (Star
 * Alloy life support, the Ares Crystal Core, the Helium-3 Reactor Cell). Mob hits are asserted as ratios / ranges: other tests can
 * leave the world on Hard.
 */
public class SpaceMobsGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper h, double x, double y, double z) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(x, y, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try { // no spawn invulnerability: these tests hurt the player
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		p.getInventory().clearContent();
		return p;
	}

	private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, double x, double y, double z, boolean ai) {
		T m = type.create(h.getLevel());
		Vec3 at = h.absoluteVec(new Vec3(x, y, z));
		m.moveTo(at.x, at.y, at.z, 0f, 0f);
		m.setNoAi(!ai);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static void floor(GameTestHelper h) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceMobsRegisteredWithLootEggsAndRecipes(GameTestHelper h) {
		var server = h.getLevel().getServer();
		for (EntityType<? extends Mob> t : SpaceMobSpawns.types()) {
			var id = BuiltInRegistries.ENTITY_TYPE.getKey(t);
			h.assertTrue(t.create(h.getLevel()) instanceof SpaceHostile, id + " is a space mob");
			LootTable table = server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("entities/" + id.getPath())));
			h.assertTrue(table != LootTable.EMPTY, id + " has a loot table");
			h.assertTrue(SpawnEggItem.byId(t) != null, id + " has a spawn egg");
		}
		h.assertTrue(SpawnEggItem.byId(SpaceMobs.ARES_COLOSSUS) != null, "the Colossus has a spawn egg");
		for (String r : new String[] { "star_alloy_sword", "star_alloy_pickaxe", "star_alloy_axe", "star_alloy_shovel", "star_alloy_hoe", "star_alloy_helmet",
				"star_alloy_chestplate", "star_alloy_leggings", "star_alloy_boots", "ares_charm", "helium3_reactor_cell" }) {
			h.assertTrue(server.getRecipeManager().byKey(ProjectHeroMod.id(r)).isPresent(), "recipe " + r);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceMobSpawnRulesOnlyInSpaceWithCaps(GameTestHelper h) {
		h.assertTrue(SpaceSpawnRules.rules(Level.OVERWORLD).isEmpty(), "nothing of ours spawns in the overworld");
		h.assertTrue(SpaceSpawnRules.rules(Level.NETHER).isEmpty(), "nor in the Nether");
		for (var dim : java.util.List.of(SpaceDimensions.MOON, SpaceDimensions.MARS, SpaceDimensions.ICY_MOON, SpaceDimensions.SPACE)) {
			h.assertFalse(SpaceSpawnRules.rules(dim).isEmpty(), dim.location() + " has a spawn rule");
		}
		h.assertTrue(SpaceMobSpawns.underCap(3, 4) && !SpaceMobSpawns.underCap(4, 4), "caps stop spawning at the cap");
		h.assertTrue(SpaceMobSpawns.sentinelCap(true) > SpaceMobSpawns.sentinelCap(false), "more Sentinels near the Lunar Base");
		h.assertTrue(SpaceMobSpawns.pirateCap(true) > SpaceMobSpawns.pirateCap(false), "more Pirates near the outpost");
		h.assertTrue(SpaceMobSpawns.STALKER_CAP <= 4, "sensible caps");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spaceBoltHurtsItsTarget(GameTestHelper h) {
		h.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); // a Peaceful world removes the shooter
		floor(h);
		// the target is a husk (a mock player's hit-box is not reliably where it was moved to for projectile ray tests)
		net.minecraft.world.entity.monster.Husk p = mob(h, EntityType.HUSK, 4.5, 2, 6.5, false);
		LunarSentinelEntity s = mob(h, SpaceMobs.LUNAR_SENTINEL, 4.5, 2, 1.5, false);
		float before = p.getHealth();
		SpaceBoltEntity.fire(h.getLevel(), s, s.getEyePosition(), p.position().add(0, 1, 0), LunarSentinelEntity.BOLT_SPEED, 0f,
				LunarSentinelEntity.BOLT_DAMAGE, SpaceBoltEntity.CYAN);
		h.succeedWhen(() -> {
			float lost = before - p.getHealth();
			var bolts = h.getLevel().getEntitiesOfClass(SpaceBoltEntity.class, p.getBoundingBox().inflate(12));
			h.assertTrue(lost > 0f, "the bolt has not hit yet (bolts " + bolts.stream().map(b -> b.position() + " v" + b.getDeltaMovement()).toList() + ", player " + p.position() + " hp " + p.getHealth() + ", shooter alive " + s.isAlive() + ")");
			// a husk has 2 armour: about 92% gets through
			h.assertTrue(lost >= LunarSentinelEntity.BOLT_DAMAGE * 0.8f && lost <= LunarSentinelEntity.BOLT_DAMAGE * 1.01f, "bolt damage " + lost);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void lunarSentinelHoversAimsAndShoots(GameTestHelper h) {
		floor(h);
		ServerPlayer p = mock(h, 4.5, 2, 7.0);
		LunarSentinelEntity s = mob(h, SpaceMobs.LUNAR_SENTINEL, 4.5, 3, 1.0, true);
		h.assertTrue(s.isNoGravity(), "it hovers");
		h.succeedWhen(() -> {
			s.setTarget(p);
			boolean shot = !h.getLevel().getEntitiesOfClass(SpaceBoltEntity.class, s.getBoundingBox().inflate(16)).isEmpty();
			h.assertTrue(s.action() == SpaceHostile.ACTION_AIM || shot, "it aims and fires at its target");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void martianRaidersCallThePack(GameTestHelper h) {
		floor(h);
		ServerPlayer p = mock(h, 1.5, 2, 1.5);
		MartianRaiderEntity a = mob(h, SpaceMobs.MARTIAN_RAIDER, 5.5, 2, 5.5, true);
		MartianRaiderEntity b = mob(h, SpaceMobs.MARTIAN_RAIDER, 6.5, 2, 6.5, true);
		a.hurt(h.getLevel().damageSources().playerAttack(p), 1f);
		h.succeedWhen(() -> h.assertTrue(b.getTarget() == p, "hitting one Raider turns the pack on you"));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void raiderPatrolsNeverAppearOnOrAheadOfAPlayer(GameTestHelper h) {
		Vec3 p = new Vec3(100, 70, 100), still = Vec3.ZERO; // yaw 0 faces +z
		h.assertTrue(RaiderPatrols.allowed(p, 0f, still, p.add(0, 0, -RaiderPatrols.MIN_DIST - 1)), "far behind is fine");
		h.assertFalse(RaiderPatrols.allowed(p, 0f, still, p.add(0, 0, -RaiderPatrols.MIN_DIST + 1)), "too close behind");
		h.assertFalse(RaiderPatrols.allowed(p, 0f, still, p.add(10, -200, 0)), "not under a flier");
		h.assertFalse(RaiderPatrols.allowed(p, 0f, still, p.add(0, 0, 100)), "not ahead");
		h.assertTrue(RaiderPatrols.allowed(p, 0f, still, p.add(100, 0, 0)), "off to the side is fine");
		h.assertFalse(RaiderPatrols.allowed(p, 0f, new Vec3(1.2, 0, 0), p.add(100, 0, 0)), "not in a flier's or driver's path");
		h.assertTrue(RaiderPatrols.MIN_DIST >= 64 && RaiderPatrols.MIN_SIZE >= 3 && RaiderPatrols.MAX_SIZE <= 5 && RaiderPatrols.MAX_PATROLS <= 2, "the numbers");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
	public void raiderPatrolHasOneLeaderAndFollowsIt(GameTestHelper h) {
		h.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		floor(h);
		MartianRaiderEntity lead = mob(h, SpaceMobs.MARTIAN_RAIDER, 1.5, 2, 1.5, false);
		MartianRaiderEntity a = mob(h, SpaceMobs.MARTIAN_RAIDER, 6.5, 2, 6.5, true);
		MartianRaiderEntity b = mob(h, SpaceMobs.MARTIAN_RAIDER, 6.5, 2, 5.5, true);
		RaiderPatrols.form(java.util.List.of(lead, a, b), lead.blockPosition());
		h.assertTrue(lead.patrolLeader() && !a.patrolLeader() && !b.patrolLeader(), "one leader");
		h.assertTrue(lead.getItemBySlot(EquipmentSlot.HEAD).is(net.minecraft.world.item.Items.RED_BANNER) && a.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "only the leader has the banner");
		h.assertTrue(lead.patrol().equals(a.patrol()) && lead.patrol().equals(b.patrol()), "one patrol");
		h.assertTrue(lead.getTarget() == null && a.getTarget() == null && b.getTarget() == null, "no target to begin with");
		h.assertFalse(a.removeWhenFarAway(100 * 100), "a patrol does not vanish at 100 blocks");
		h.succeedWhen(() -> h.assertTrue(a.distanceTo(lead) < 5.6 && b.distanceTo(lead) < 5.6, "they close up on the leader: " + a.distanceTo(lead) + ", " + b.distanceTo(lead)));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void raiderPatrolAttacksTogether(GameTestHelper h) {
		h.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		floor(h);
		ServerPlayer p = mock(h, 1.5, 2, 1.5);
		MartianRaiderEntity a = mob(h, SpaceMobs.MARTIAN_RAIDER, 5.5, 2, 5.5, true);
		MartianRaiderEntity b = mob(h, SpaceMobs.MARTIAN_RAIDER, 6.5, 2, 6.5, false);
		RaiderPatrols.form(java.util.List.of(a, b), a.blockPosition());
		a.setTarget(p);
		h.succeedWhen(() -> h.assertTrue(b.getTarget() == p, "one sees you, all of them come"));
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cryoStalkerChillsThenFreezes(GameTestHelper h) {
		floor(h);
		ServerPlayer p = mock(h, 2.5, 2, 2.5);
		CryoStalkerEntity s = mob(h, SpaceMobs.CRYO_STALKER, 5.5, 2, 5.5, false);
		ServerLevel level = h.getLevel();
		s.freezeHit(level, p);
		MobEffectInstance chill = p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
		h.assertTrue(chill != null && chill.getAmplifier() == 1 && chill.getDuration() <= CryoStalkerEntity.CHILL_TICKS, "the first hit chills (Slowness II)");
		h.assertFalse(s.frozeRecently(level.getGameTime()), "no freeze on the first hit");
		s.freezeHit(level, p);
		MobEffectInstance frozen = p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
		h.assertTrue(frozen != null && frozen.getAmplifier() >= 6, "a hit while chilled freezes (rooted)");
		h.assertTrue(p.getTicksFrozen() >= p.getTicksRequiredToFreeze(), "frozen solid (the frost overlay)");
		h.assertTrue(s.frozeRecently(level.getGameTime()), "it froze");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cryoStalkerAmbushHitsHarderOutOfCamouflage(GameTestHelper h) {
		floor(h);
		h.setBlock(new BlockPos(5, 1, 5), Blocks.PACKED_ICE);
		h.assertTrue(CryoStalkerEntity.isIce(Blocks.PACKED_ICE.defaultBlockState()) && !CryoStalkerEntity.isIce(Blocks.STONE.defaultBlockState()),
				"it hides on ice, not stone");
		ServerPlayer a = mock(h, 2.5, 2, 2.5);
		ServerPlayer b = mock(h, 2.5, 2, 4.5);
		CryoStalkerEntity s = mob(h, SpaceMobs.CRYO_STALKER, 3.5, 2, 3.5, false);
		h.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true); // the difficulty curve is not linear on Easy
		float ha = a.getHealth(), hb = b.getHealth();
		s.doHurtTarget(a); // a plain hit
		s.setCamouflaged(true);
		h.assertTrue(s.camouflaged() && s.isSilent(), "camouflaged and silent");
		s.doHurtTarget(b); // the ambush out of camouflage
		float plain = ha - a.getHealth(), ambush = hb - b.getHealth();
		h.assertTrue(plain > 0f && ambush > 0f, "both hits landed (" + plain + ", " + ambush + ")");
		float ratio = ambush / plain;
		h.assertTrue(Math.abs(ratio - CryoStalkerEntity.AMBUSH_BONUS) < 0.15f, "the ambush hit is x1.5 (" + ratio + ")");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void spacePiratesFlyOnJetpacks(GameTestHelper h) {
		SpacePirateEntity p = mob(h, SpaceMobs.SPACE_PIRATE, 4.5, 4, 4.5, false);
		h.assertTrue(p.isNoGravity(), "a Pirate never falls (jetpack)");
		h.assertTrue(p.getAttribute(Attributes.FLYING_SPEED) != null, "it has a flying speed");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void starAlloySetIsASpaceSuit(GameTestHelper h) {
		ServerPlayer p = mock(h, 3.5, 2, 3.5);
		h.assertFalse(SpaceLifeSupport.immunePower(p), "a bare player needs air");
		p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(SpaceGear.STAR_ALLOY_HELMET));
		p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SpaceGear.STAR_ALLOY_CHESTPLATE));
		p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(SpaceGear.STAR_ALLOY_LEGGINGS));
		h.assertFalse(SpaceLifeSupport.immunePower(p), "three pieces are not sealed");
		p.setItemSlot(EquipmentSlot.FEET, new ItemStack(SpaceGear.STAR_ALLOY_BOOTS));
		h.assertTrue(SpaceLifeSupport.immunePower(p), "the full Star Alloy set is life support");
		h.assertTrue(SpaceGear.STAR_ALLOY_TIER.getUses() > 1561 && SpaceGear.STAR_ALLOY_TIER.getUses() < 2200, "between diamond and Vibranium");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aresCrystalCoreAndCharm(GameTestHelper h) {
		ServerPlayer p = mock(h, 3.5, 2, 3.5);
		AresCrystalCoreItem.fury(h.getLevel(), p);
		MobEffectInstance str = p.getEffect(MobEffects.DAMAGE_BOOST);
		h.assertTrue(str != null && str.getAmplifier() == 1, "Ares' Fury gives Strength II");
		h.assertTrue(p.hasEffect(MobEffects.DAMAGE_RESISTANCE) && p.hasEffect(MobEffects.MOVEMENT_SPEED), "and Resistance + Speed");
		ItemAttributeModifiers mods = new ItemStack(SpaceGear.ARES_CHARM).getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		boolean offhandDamage = mods.modifiers().stream().anyMatch(e -> e.attribute().is(Attributes.ATTACK_DAMAGE) && e.slot() == EquipmentSlotGroup.OFFHAND
				&& e.modifier().amount() == 2.0);
		h.assertTrue(offhandDamage, "the Ares Charm gives +2 damage in the off hand");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void helium3CellsRaiseTheCapThreeTimesPerSuit(GameTestHelper h) {
		ServerPlayer p = mock(h, 3.5, 2, 3.5);
		String suit = EraOneMk3Moves.SUIT;
		h.assertTrue(IronManEnergy.real(suit), "the Mk III has a reactor");
		float base = IronManEnergy.capacity(suit);
		h.assertTrue(IronManEnergy.capacity(p, suit) == base, "no cells: the suit's own capacity");
		for (int i = 0; i < Helium3Boost.MAX_CELLS; i++) {
			h.assertTrue(Helium3Boost.add(p, suit), "cell " + (i + 1) + " fits");
		}
		h.assertFalse(Helium3Boost.add(p, suit), "no fourth cell");
		h.assertTrue(IronManEnergy.capacity(p, suit) == base + Helium3Boost.MAX_CELLS * Helium3Boost.PER_CELL, "+300 capacity");
		h.assertTrue(Helium3Boost.cells(p, "mark_6") == 0, "cells count per suit");
		h.succeed();
	}
}
