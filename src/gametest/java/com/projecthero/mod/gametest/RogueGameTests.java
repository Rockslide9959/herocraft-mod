package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.flight.FlightSpeeds;
import com.projecthero.mod.hero.ExperimentalPowers;
import com.projecthero.mod.hero.HeroTiers;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.hero.Power;
import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.mutant.Mutants;
import com.projecthero.mod.rogue.Rogue;
import com.projecthero.mod.rogue.RogueAbsorb;
import com.projecthero.mod.rogue.RogueMemories;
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

/** v0.18.2: Rogue -- what she steals from whom, her second awakening, the weakened hits. v0.18.5: meters, slots, psyches, Total Drain, memories. */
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
		for (String key : HeroTiers.HERO_KEYS) { // v0.18.7: either stealable or technology (RogueSteal.TECH): every new hero is sorted
			if (RogueSteal.byId("hero/" + key) == null && !RogueSteal.tech(key)) {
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

	/** v0.18.5: three borrowed slots, the oldest goes; C plays the newest (or the selected one); a used-up one leaves. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void sheHoldsThreeBorrowedMoves(GameTestHelper h) {
		ServerPlayer p = rogue(h);
		RogueMoves.steal(p, h.spawnWithNoFreeWill(EntityType.ENDERMAN, AT), 1f);
		h.assertTrue(Rogue.held(p).equals("mob/teleport"), "holds the teleport");
		RogueSteal.give(p, "mob/fireballs", "");
		RogueSteal.give(p, "mob/arrows", "");
		RogueSteal.give(p, "mob/explosion", "");
		List<String> ids = Rogue.peek(p).borrowed.stream().map(b -> b.id()).toList();
		h.assertTrue(ids.equals(List.of("mob/fireballs", "mob/arrows", "mob/explosion")), "three, the oldest gone: " + ids);
		h.assertTrue(Rogue.held(p).equals("mob/explosion") && RogueSteal.usable(p), "C plays the newest");
		RogueSteal.cast(p);
		h.assertTrue(!Rogue.has(p, "mob/explosion") && Rogue.held(p).equals("mob/arrows"), "a Creeper explodes once, then the next newest");
		RogueSteal.select(p, "mob/fireballs");
		h.assertTrue(Rogue.held(p).equals("mob/fireballs"), "the wheel picks what C plays");
		RogueSteal.select(p, "mob/teleport");
		h.assertTrue(Rogue.held(p).equals("mob/fireballs"), "can't pick what she doesn't hold");
		h.succeed();
	}

	/** v0.18.5: bare skin fills a meter; full = a move and a bigger hit each time; three fills, then nothing; gloves on, nothing. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theAbsorbMeterFillsThreeTimes(GameTestHelper h) {
		ServerPlayer p = rogue(h);
		Mob golem = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, AT);
		RogueAbsorb.touch(p, golem, 60f);
		h.assertTrue(RogueAbsorb.meter(p, golem) == 0f, "gloves on: nothing");
		RogueMoves.use(p, RogueMoves.GLOVES);
		h.assertTrue(Rogue.bare(p), "gloves off");
		RogueAbsorb.touch(p, golem, 60f);
		h.assertTrue(RogueAbsorb.meter(p, golem) == 60f && golem.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "60, and slowed");
		float before = golem.getHealth();
		RogueAbsorb.touch(p, golem, 60f);
		float first = before - golem.getHealth();
		h.assertTrue(RogueAbsorb.fills(p, golem) == 1 && RogueAbsorb.meter(p, golem) == 0f && Rogue.has(p, "mob/fling"), "full: the golem's fling");
		golem.invulnerableTime = 0;
		before = golem.getHealth();
		RogueAbsorb.touch(p, golem, 100f);
		float second = before - golem.getHealth();
		h.assertTrue(first > 0f && Math.abs(second / first - 2f) < 0.05f, "the second fill hurts twice as much: " + first + ", " + second);
		golem.invulnerableTime = 0;
		RogueAbsorb.touch(p, golem, 100f);
		RogueAbsorb.touch(p, golem, 100f);
		h.assertTrue(RogueAbsorb.fills(p, golem) == RogueConfig.FILL_DAMAGE_COUNT && RogueAbsorb.meter(p, golem) == 0f, "three fills, then nothing");
		h.succeed();
	}

	/** v0.18.5: each permanent psyche fills slower, 4 at most. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void psychesSlowTheMetersDown(GameTestHelper h) {
		ServerPlayer p = rogue(h);
		h.assertTrue(RogueAbsorb.rate(p) == 1f, "full speed");
		for (String id : List.of("mob/teleport", "mob/fireballs", "mob/arrows", "mob/frost")) {
			h.assertTrue(RogueSteal.keep(p, id, "test"), "keeps " + id);
		}
		h.assertFalse(RogueSteal.keep(p, "mob/wind", "test"), "four at most");
		h.assertTrue(Math.abs(RogueAbsorb.rate(p) - 0.6f) < 0.001f, "four psyches: 60%");
		RogueSteal.letGo(p, "mob/arrows");
		h.assertTrue(Rogue.psycheCount(p) == 3 && Math.abs(RogueAbsorb.rate(p) - 0.7f) < 0.001f, "let one go: 70%");
		Rogue.revoke(p);
		Rogue.grant(p);
		h.assertTrue(Rogue.psycheCount(p) == 3, "psyches stay with the player");
		h.succeed();
	}

	/** v0.18.5: held G to the end on a weak mob, gloves off: knocked out, not killed, and a psyche for good. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aHeldDrainEndsInATotalDrain(GameTestHelper h) {
		ServerPlayer p = rogue(h);
		RogueMoves.use(p, RogueMoves.GLOVES);
		Mob husk = h.spawnWithNoFreeWill(EntityType.HUSK, AT);
		p.moveTo(husk.getX() - 1.2, husk.getY(), husk.getZ(), -90f, 0f);
		husk.setHealth(husk.getMaxHealth() * 0.2f);
		RogueMoves.grip(p, husk, true);
		h.assertTrue(RogueMoves.move(p).equals("drain"), "draining");
		for (int t = 1; t <= RogueConfig.DRAIN_MAX + 4; t++) {
			h.runAfterDelay(t, () -> Rogue.tick(p));
		}
		h.runAfterDelay(RogueConfig.DRAIN_MAX + 8, () -> {
			h.assertTrue(husk.isAlive() && husk.getHealth() <= 1f, "knocked out, not killed: " + husk.getHealth());
			h.assertTrue(Rogue.peek(p).psyches.stream().anyMatch(x -> x.id().equals("mob/strength")), "kept its strength: " + Rogue.peek(p).psyches);
			h.assertTrue(RogueMoves.move(p).isEmpty(), "the drain is over");
			h.succeed();
		});
	}

	/** v0.18.5: a healthy target is never Totally Drained; letting go of G throws it and ends the drain. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void lettingGoEndsTheDrain(GameTestHelper h) {
		ServerPlayer p = rogue(h);
		RogueMoves.use(p, RogueMoves.GLOVES);
		Mob husk = h.spawnWithNoFreeWill(EntityType.HUSK, AT);
		p.moveTo(husk.getX() - 1.2, husk.getY(), husk.getZ(), -90f, 0f);
		RogueMoves.grip(p, husk, true);
		RogueMoves.release(p, RogueMoves.DRAIN);
		h.assertTrue(RogueMoves.move(p).isEmpty() && Rogue.psycheCount(p) == 0, "let go");
		h.succeed();
	}

	/** v0.18.5: a boss's Total Drain offers its attack or its strength, and after ten kinds it is the Ms. Marvel moment. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aBossTotalDrainOffersAChoiceAndAwakens(GameTestHelper h) {
		ServerPlayer p = rogue(h);
		RogueMoves.use(p, RogueMoves.GLOVES);
		List<EntityType<? extends Mob>> kinds = List.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CREEPER, EntityType.SPIDER, EntityType.COW,
				EntityType.PIG, EntityType.SHEEP, EntityType.CHICKEN, EntityType.BLAZE, EntityType.HUSK);
		for (EntityType<? extends Mob> k : kinds) {
			Mob m = h.spawnWithNoFreeWill(k, AT);
			Rogue.drained(p, m, 1f);
			m.discard();
		}
		Mob boss = h.spawnWithNoFreeWill(EntityType.WARDEN, AT);
		boss.setHealth(boss.getMaxHealth() * 0.2f);
		RogueAbsorb.totalDrain(p, boss);
		h.assertTrue(boss.isAlive() && boss.getHealth() <= 1f, "knocked out");
		h.assertTrue(Rogue.peek(p).offer.containsAll(List.of("boss/warden", "mob/strength")), "its attack or its strength: " + Rogue.peek(p).offer);
		h.assertTrue(Rogue.awakened(p), "the Ms. Marvel moment");
		h.assertTrue(RogueSteal.keep(p, "boss/warden", "Warden") && Rogue.peek(p).offer.isEmpty(), "kept, the offer closes");
		h.assertTrue(RogueSteal.cooldown(p, "boss/warden") == 30 * 20, "a kept boss move is slower");
		boss.discard();
		h.succeed();
	}

	/** v0.18.5: memories: a player's notable moments; a mob's kind glows (the glimpse line). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void sheTakesMemories(GameTestHelper h) {
		ServerPlayer p = rogue(h), victim = player(h);
		RogueMemories.record(victim, net.minecraft.network.chat.Component.literal("found the test"));
		RogueMemories.absorb(p, victim);
		h.assertTrue(Rogue.peek(p).memories.stream().anyMatch(m -> m.text().getString().contains("found the test")), "the player's moment");
		Mob cow = h.spawnWithNoFreeWill(EntityType.COW, AT);
		h.spawnWithNoFreeWill(EntityType.COW, AT.east());
		RogueMemories.absorb(p, cow);
		h.assertTrue(Rogue.peek(p).memories.get(0).text().getString().contains("1"), "a glimpse of the other cow: " + Rogue.peek(p).memories.get(0).text().getString());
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
		h.assertFalse(Rogue.awakened(p), "v0.18.5: a plain drain is not enough");
		Rogue.totalDrainedBoss(p, boss);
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

	/** v0.18.7: a suit has nothing in it to take. Filling an Iron Man's meter gives her no move, but he is still weakened. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void techGivesHerNothingButStillWeakens(GameTestHelper h) {
		ServerPlayer p = rogue(h), tony = player(h);
		h.assertTrue(TonyStark.grant(tony) && HeroTiers.holdsHero(tony, "iron_man"), "he is Iron Man");
		h.assertTrue(RogueSteal.pool(tony).isEmpty() && RogueSteal.from(tony) == null, "nothing to take: " + RogueSteal.pool(tony));
		h.assertTrue(RogueSteal.techHeld(tony).equals(List.of("iron_man")), "his tech: " + RogueSteal.techHeld(tony));
		RogueMoves.steal(p, tony, 1f);
		h.assertTrue(Rogue.peek(p).borrowed.isEmpty() && Rogue.held(p).isEmpty(), "no move borrowed: " + Rogue.peek(p).borrowed);
		h.assertTrue(Rogue.outgoing(tony) < 1f, "but he hits weaker: x" + Rogue.outgoing(tony));
		tony.setHealth(tony.getMaxHealth() * 0.2f);
		RogueAbsorb.totalDrain(p, tony);
		h.assertTrue(tony.isAlive() && tony.getHealth() <= 1f, "a Total Drain still knocks him out");
		h.assertTrue(Rogue.psycheCount(p) == 0 && Rogue.peek(p).offer.isEmpty(), "and nothing to keep: " + Rogue.peek(p).offer);
		h.succeed();
	}

	/** v0.18.7: Iron Man with a Mutation too: the Mutation is what she takes. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void techWithAMutationGivesTheMutation(GameTestHelper h) {
		ServerPlayer p = rogue(h), tony = player(h);
		h.assertTrue(TonyStark.grant(tony), "he is Iron Man");
		Power mutation = Powers.mutations().stream().filter(m -> Powers.isEnabled(m) && RogueSteal.byId("power/" + m.key()) != null).findFirst().orElseThrow();
		h.assertTrue(ExperimentalPowers.grant(tony, mutation) && HeroTiers.holdsHero(tony, "iron_man"), "and a mutant: " + mutation.key());
		List<String> pool = RogueSteal.pool(tony).stream().map(RogueSteal.Stolen::id).toList();
		h.assertTrue(pool.equals(List.of("power/" + mutation.key())), "only the mutation: " + pool);
		RogueMoves.steal(p, tony, 1f);
		h.assertTrue(Rogue.held(p).equals("power/" + mutation.key()), "she holds the mutation: " + Rogue.held(p));
		h.assertTrue(Rogue.outgoing(tony) < 1f, "and he hits weaker");
		h.succeed();
	}

	/** v0.18.7: tech only covers Hero-Tier powers, and a move taken from one before v0.18.7 still works. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void oldTechMovesStayWorking(GameTestHelper h) {
		for (String key : RogueSteal.TECH) {
			h.assertTrue(HeroTiers.HERO_KEYS.contains(key), key + " is a Hero-Tier power");
		}
		ServerPlayer p = rogue(h);
		h.assertTrue(RogueSteal.keep(p, "hero/iron_man", "an old save") && Rogue.held(p).equals("hero/iron_man") && RogueSteal.usable(p), "an old psyche plays");
		h.succeed();
	}
}
