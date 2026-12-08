package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.flight.FlightSpeeds;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.hero.Power;
import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.mutant.Mutants;
import com.projecthero.mod.rogue.Rogue;
import com.projecthero.mod.rogue.RogueConfig;
import com.projecthero.mod.rogue.RogueMoves;
import com.projecthero.mod.rogue.RogueSteal;
import com.projecthero.mod.wolverine.Wolverine;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;

/** v0.18.2: Rogue -- what she steals from whom, her second awakening, the weakened hits. */
public class RogueGameTests implements FabricGameTest {
	private static final BlockPos AT = new BlockPos(4, 2, 4);

	private static ServerPlayer player(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		return p;
	}

	private static ServerPlayer rogue(GameTestHelper h) {
		ServerPlayer p = player(h);
		h.assertTrue(Rogue.grant(p), "she becomes Rogue");
		return p;
	}

	private static void gives(GameTestHelper h, LivingEntity victim, String id) {
		h.assertTrue(RogueSteal.from(victim).id().equals(id), victim.getType() + " gives " + RogueSteal.from(victim).id() + ", want " + id);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyPowerHasSomethingToSteal(GameTestHelper h) {
		List<String> missing = new ArrayList<>();
		for (String key : HeroTiers.HERO_KEYS) {
			if (RogueSteal.byId("hero/" + key) == null) {
				missing.add(key);
			}
		}
		for (Power p : Powers.mutations()) {
			if (Powers.isEnabled(p) && RogueSteal.byId("power/" + p.key()) == null) {
				missing.add(p.key());
			}
		}
		h.assertTrue(missing.isEmpty(), "nothing to steal from " + missing + " (add it to RogueStolenList)");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void whatEachVictimGives(GameTestHelper h) {
		gives(h, h.spawnWithNoFreeWill(EntityType.ENDERMAN, AT), "mob/teleport");
		gives(h, h.spawnWithNoFreeWill(EntityType.BLAZE, AT), "mob/fireballs");
		gives(h, h.spawnWithNoFreeWill(EntityType.CREEPER, AT), "mob/explosion");
		gives(h, h.spawnWithNoFreeWill(EntityType.ZOMBIE, AT), "mob/strength");
		gives(h, h.spawnWithNoFreeWill(EntityType.COW, AT), "mob/vigour");
		gives(h, h.spawnWithNoFreeWill(EntityType.WARDEN, AT), "boss/warden");
		ServerPlayer logan = player(h);
		gives(h, logan, "mob/strength");
		Wolverine.grant(logan, false);
		gives(h, logan, "hero/wolverine");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sheHoldsOneThingAtATime(GameTestHelper h) {
		ServerPlayer p = rogue(h);
		RogueMoves.steal(p, h.spawnWithNoFreeWill(EntityType.ENDERMAN, AT), 1f);
		h.assertTrue(Rogue.held(p).equals("mob/teleport"), "holds the teleport");
		RogueMoves.steal(p, h.spawnWithNoFreeWill(EntityType.CREEPER, AT), 1f);
		h.assertTrue(Rogue.held(p).equals("mob/explosion") && RogueSteal.usable(p), "now the explosion");
		RogueSteal.cast(p);
		h.assertTrue(Rogue.held(p).isEmpty(), "a Creeper explodes once");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theSecondAwakeningNeedsTenKindsAndAWeakBoss(GameTestHelper h) {
		ServerPlayer p = rogue(h);
		Mob boss = h.spawnWithNoFreeWill(EntityType.WARDEN, AT);
		Rogue.drained(p, boss, 0.1f);
		h.assertFalse(Rogue.awakened(p), "no kinds yet");
		List<EntityType<? extends Mob>> kinds = List.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CREEPER, EntityType.SPIDER, EntityType.COW,
				EntityType.PIG, EntityType.SHEEP, EntityType.CHICKEN, EntityType.BLAZE, EntityType.HUSK);
		for (EntityType<? extends Mob> k : kinds) {
			Mob m = h.spawnWithNoFreeWill(k, AT);
			Rogue.drained(p, m, 1f);
			Rogue.drained(p, m, 1f);
			m.discard();
		}
		h.assertTrue(Rogue.peek(p).kinds.size() == RogueConfig.KINDS_NEEDED, "each kind counts once: " + Rogue.peek(p).kinds);
		Rogue.drained(p, boss, 0.5f);
		h.assertFalse(Rogue.awakened(p), "the boss was too healthy");
		float before = p.getMaxHealth();
		Rogue.drained(p, boss, RogueConfig.BOSS_HEALTH_SHARE);
		h.assertTrue(Rogue.awakened(p) && p.getMaxHealth() > before, "awakened and tougher");
		Rogue.revoke(p);
		h.assertTrue(!Rogue.hasPower(p) && !Rogue.awakened(p) && p.getMaxHealth() == 20f, "all gone with the power");
		Rogue.grant(p);
		h.assertTrue(Rogue.awakened(p), "and back with it, still awakened");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aRobbedPlayerHitsWeaker(GameTestHelper h) {
		ServerPlayer p = rogue(h), victim = player(h);
		Mob golem = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, AT);
		golem.hurt(golem.damageSources().playerAttack(victim), 10f);
		float full = golem.getMaxHealth() - golem.getHealth();
		RogueMoves.steal(p, victim, 1f);
		golem.setHealth(golem.getMaxHealth());
		golem.invulnerableTime = 0;
		golem.hurt(golem.damageSources().playerAttack(victim), 10f);
		float robbed = golem.getMaxHealth() - golem.getHealth();
		h.assertTrue(full > 0 && Math.abs(robbed / full - 0.8f) < 0.01f, "hit " + full + ", then " + robbed);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sheIsAMutantLikeAnyPower(GameTestHelper h) {
		ServerPlayer p = player(h);
		Wolverine.grant(p, false);
		Rogue.grant(p);
		h.assertTrue(HeroTiers.holdsHero(p, "rogue") && !Wolverine.hasPower(p), "she replaces Wolverine");
		h.assertTrue(Mutants.isMutant(p) && Mutants.byKey("rogue") != null, "in the X-Gene's pool");
		h.assertTrue(PowerGrants.HERO_TIER_KEYS.contains("rogue"), "the commands know her");
		h.assertTrue(FlightSpeeds.ROGUE.bps(false, false) == 17 && FlightSpeeds.ROGUE.bps(true, false) == 45 && FlightSpeeds.ROGUE.bps(true, true) == 65, "her flight");
		h.succeed();
	}
}
