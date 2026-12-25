package com.projecthero.mod.gametest;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.entity.DoomEntityTypes;
import com.projecthero.mod.doctordoom.DoomItems;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.doomarmour.DoomArmour;
import com.projecthero.mod.doomarmour.DoomArmourConfig;
import com.projecthero.mod.doomarmour.DoomArmourKeys;
import com.projecthero.mod.doomarmour.DoomArmourMoves;
import com.projecthero.mod.doomarmour.entity.LegionBotEntity;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.HeroNames;
import com.projecthero.mod.hero.PowerGrants;
import com.projecthero.mod.hero.guide.HeroPackGuide;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Doom's Armour (docs/DOOM_ARMOUR_DESIGN.md). Damage checks use ratios (other tests can leave the world on Hard). */
public class DoomArmourGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	/** In the armour with every rank up to {@code rank}, all the way on. */
	private static ServerPlayer doom(GameTestHelper helper, double x, double z, int rank) {
		ServerPlayer p = mock(helper, x, z);
		helper.assertTrue(DoomArmour.grant(p), "the grant works");
		DoomArmour.setRank(p, rank);
		DoomArmour.suitUp(p, true);
		DoomArmour.state(p).changeAt = helper.getLevel().getGameTime() - 200;
		helper.assertTrue(DoomArmour.ready(p), "the armour is on");
		return p;
	}

	private static Zombie zombie(GameTestHelper helper, double x, double z) {
		Zombie zb = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(x, 2.0, z));
		zb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
		zb.setHealth(400f);
		return zb;
	}

	private static void look(ServerPlayer p, LivingEntity at) {
		p.lookAt(EntityAnchorArgument.Anchor.EYES, at.position().add(0, at.getBbHeight() * 0.55, 0));
	}

	private static void tap(ServerPlayer p, AbilitySlot slot) {
		DoomArmourKeys.handle(p, slot, true);
		DoomArmourKeys.handle(p, slot, false);
	}

	private static void done(GameTestHelper helper, ServerPlayer p) {
		DoomArmour.revoke(p);
		p.discard();
		helper.succeed();
	}

	/** The burning mask: one heart left, never dead, the only Primary, and the name while it is worn. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theMaskBurnsAndMakesHimDoom(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 4.5, 4.5);
		p.setHealth(1f);
		helper.assertTrue(DoomArmour.putOnMask(p), "the mask goes on");
		helper.assertTrue(p.isAlive() && p.getHealth() == 1f, "it never kills, and never heals: " + p.getHealth());
		helper.assertTrue(DoomArmour.hasPower(p) && DoomArmour.worn(p), "the power, and the armour with it");
		helper.assertFalse(DoomArmour.putOnMask(p), "a second mask does nothing");
		helper.assertTrue(HeroNames.heroName(p) != null, "Doctor Doom on the name tag");
		com.projecthero.mod.adamwarlock.AdamWarlock.grant(p);
		helper.assertFalse(DoomArmour.hasPower(p), "one Primary power: another one takes its place");
		com.projecthero.mod.adamwarlock.AdamWarlock.revoke(p);
		p.discard();
		helper.succeed();
	}

	/** Spare shards are ranks; the rank outlives the power. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void shardsRaiseTheRankAndItIsKept(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 4.5, 4.5);
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DoomItems.SHARD, 5));
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(p.getMainHandItem().getCount() == 5, "without the power a shard is not used up");
		helper.assertTrue(DoomArmour.grant(p), "the grant works");
		for (int rank = 2; rank <= DoomArmourConfig.MAX_RANK; rank++) {
			p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
			helper.assertTrue(DoomArmour.state(p).rank == rank && p.getMainHandItem().getCount() == 6 - rank, "one shard, one rank: " + rank);
		}
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(p.getMainHandItem().getCount() == 2, "at the top a shard is not used up");
		DoomArmour.revoke(p);
		helper.assertFalse(DoomArmour.hasPower(p), "gone");
		helper.assertTrue(DoomArmour.grant(p) && DoomArmour.state(p).rank == DoomArmourConfig.MAX_RANK, "the rank waited for him");
		done(helper, p);
	}

	/** Each mode has a soft side, and the cut is the only one. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void eachModeHasASoftSide(GameTestHelper helper) {
		ServerPlayer p = doom(helper, 4.5, 4.5, 1);
		DamageSource plain = p.damageSources().starve(), magic = p.damageSources().indirectMagic(p, null);
		float[] want = { DoomArmourConfig.TECH_NORMAL, DoomArmourConfig.TECH_MAGIC, DoomArmourConfig.SORCERY_NORMAL, DoomArmourConfig.SORCERY_MAGIC };
		for (int i = 0; i < 4; i++) {
			DoomArmour.state(p).sorcery = i >= 2;
			float f = com.projecthero.mod.doomarmour.DoomArmourDamage.factor(p, i % 2 == 0 ? plain : magic);
			helper.assertTrue(Math.abs(f - want[i]) < 1.0e-4f, "case " + i + ": takes " + f);
		}
		DoomArmour.state(p).sorcery = false;
		p.setHealth(p.getMaxHealth());
		p.invulnerableTime = 0;
		float before = p.getHealth();
		p.hurt(plain, 10f); // ignores armour and difficulty: only the cut
		helper.assertTrue(Math.abs((before - p.getHealth()) / 10f - DoomArmourConfig.TECH_NORMAL) < 0.02f, "one cut, got " + (before - p.getHealth()));
		before = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().fall(), 40f);
		helper.assertTrue(p.getHealth() == before, "no fall damage");
		done(helper, p);
	}

	/** The Force Field soaks, breaks and cools down; a held key's repeats don't drop it. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void forceFieldSoaksAndBreaks(GameTestHelper helper) {
		ServerPlayer p = doom(helper, 4.5, 4.5, 1);
		DoomArmourKeys.handle(p, AbilitySlot.SLOT_2, true);
		DoomArmourKeys.handle(p, AbilitySlot.SLOT_2, true); // the client repeats a held key
		helper.assertTrue(DoomArmour.fieldUp(p), "still up while G is held");
		p.setHealth(p.getMaxHealth());
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().generic(), 20f);
		helper.assertTrue(p.getHealth() == p.getMaxHealth(), "the field took it");
		helper.assertTrue(DoomArmour.state(p).field < DoomArmourConfig.FIELD_SOAK, "and wore down");
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().generic(), 5000f);
		helper.assertFalse(DoomArmour.fieldUp(p), "a big enough hit breaks it");
		helper.assertTrue(p.getHealth() == p.getMaxHealth(), "that hit goes with it");
		helper.assertTrue(DoomArmour.cooldownRemaining(p, DoomArmourKeys.FIELD) > 0, "and it has to come back");
		done(helper, p);
	}

	/** A bar spent to nothing burns that half out; the other half still works. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void anEmptyBarBurnsOut(GameTestHelper helper) {
		ServerPlayer p = doom(helper, 4.5, 4.5, 1);
		DoomArmour.setBar(p, false, DoomArmourConfig.MISSILE_COST);
		helper.assertTrue(DoomArmourMoves.use(p, DoomArmourKeys.MISSILES), "just enough for the missiles");
		helper.assertTrue(DoomArmour.bar(p, false) == 0f && DoomArmour.burnout(p, false) > 0, "the reactor is burnt out");
		helper.assertFalse(DoomArmourMoves.use(p, DoomArmourKeys.FIELD), "no Tech now");
		tap(p, AbilitySlot.SLOT_5);
		helper.assertTrue(DoomArmour.sorcery(p), "V: Sorcery");
		helper.assertTrue(DoomArmourMoves.use(p, DoomArmourKeys.DEMONS), "which still works");
		done(helper, p);
	}

	/** Ranks open moves; H and N do nothing. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ranksOpenMovesAndHAndNStayFree(GameTestHelper helper) {
		ServerPlayer p = doom(helper, 4.5, 4.5, 1);
		helper.assertFalse(DoomArmourMoves.use(p, DoomArmourKeys.REPULSE), "rank II");
		DoomArmour.setRank(p, 2);
		helper.assertTrue(DoomArmourMoves.use(p, DoomArmourKeys.REPULSE), "opened");
		for (AbilitySlot slot : new AbilitySlot[] { AbilitySlot.SLOT_7, AbilitySlot.SLOT_8 }) {
			for (int i = 0; i < 4; i++) {
				helper.assertTrue(DoomArmourKeys.moveFor(slot, i % 2 == 1, i >= 2) == null, slot + " is not a move");
			}
		}
		done(helper, p);
	}

	/** The moves with a wind-up land on the one he aims at. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void repulseBindAndBoltsLand(GameTestHelper helper) {
		ServerPlayer p = doom(helper, 1.5, 4.5, 2);
		Zombie z = zombie(helper, 4.5, 4.5);
		look(p, z);
		float[] hp = { z.getHealth() };
		helper.assertTrue(DoomArmourMoves.use(p, DoomArmourKeys.REPULSE), "Kinetic Repulse");
		helper.onEachTick(() -> DoomArmour.tick(p)); // mock players are not ticked by the server
		helper.startSequence().thenWaitUntil(() -> helper.assertTrue(z.getHealth() < hp[0], "the repulse lands")).thenExecute(() -> {
			hp[0] = z.getHealth();
			z.invulnerableTime = 0;
			z.setDeltaMovement(Vec3.ZERO);
			Vec3 at = helper.absoluteVec(new Vec3(4.5, 2.0, 4.5));
			z.teleportTo(at.x, at.y, at.z);
			look(p, z);
			DoomArmour.state(p).sorcery = true;
			helper.assertTrue(DoomArmourMoves.use(p, DoomArmourKeys.BIND), "Binding Circle");
		}).thenWaitUntil(() -> helper.assertTrue(z.getHealth() < hp[0], "the circle lands")).thenExecute(() -> {
			hp[0] = z.getHealth();
			z.invulnerableTime = 0;
			look(p, z);
			helper.assertTrue(DoomArmourMoves.use(p, DoomArmourKeys.BOLTS), "Mystic Bolts");
		}).thenWaitUntil(() -> helper.assertTrue(z.getHealth() < hp[0], "a bolt lands")).thenExecute(() -> {
			DoomArmour.revoke(p);
			p.discard();
		}).thenSucceed();
	}

	/** His Doombots are on his side, the boss's are not. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void legionBotsKnowTheirSide(GameTestHelper helper) {
		ServerPlayer p = doom(helper, 4.5, 4.5, 1);
		Vec3 at = helper.absoluteVec(new Vec3(3.5, 3.0, 3.5));
		LegionBotEntity mine = LegionBotEntity.spawn(helper.getLevel(), p, at, DoombotEntity.BLASTER, 600);
		LegionBotEntity too = LegionBotEntity.spawn(helper.getLevel(), p, at.add(1, 0, 0), DoombotEntity.BRUISER, 600);
		DoombotEntity his = helper.spawn(DoomEntityTypes.DOOMBOT, new net.minecraft.core.BlockPos(6, 3, 6));
		Zombie z = zombie(helper, 6.5, 2.5);
		helper.assertFalse(DoomCombat.mayHit(mine, p), "never its owner");
		helper.assertFalse(DoomCombat.mayHit(mine, too), "never one of its own");
		helper.assertTrue(DoomCombat.mayHit(mine, his), "Doom's own Doombots: yes");
		helper.assertTrue(DoomCombat.mayHit(mine, z), "a zombie: yes");
		helper.assertFalse(DoomCombat.mayHit(p, mine), "his moves pass his Doombots by");
		float hp = mine.getHealth();
		mine.hurt(p.damageSources().playerAttack(p), 10f);
		helper.assertTrue(mine.getHealth() == hp, "and his fists don't hurt them");
		his.discard();
		mine.discard();
		too.discard();
		done(helper, p);
	}

	/** Eight missiles: at most four at one target. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void missilesAreShared(GameTestHelper helper) {
		for (int targets = 0; targets <= DoomArmourConfig.MISSILE_MARKS; targets++) {
			Map<Integer, Integer> on = new HashMap<>();
			for (int m = 0; m < DoomArmourConfig.MISSILES; m++) {
				on.merge(DoomArmourMoves.targetOf(m, targets), 1, Integer::sum);
			}
			for (int t = 0; t < targets; t++) {
				int n = on.getOrDefault(t, 0);
				helper.assertTrue(n >= 1 && n <= DoomArmourConfig.MISSILE_PER_TARGET, targets + " targets, number " + t + " gets " + n);
			}
		}
		helper.succeed();
	}

	/** Every move, its description and every line of the chapter has a text. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void everyTextIsThere(GameTestHelper helper) {
		helper.assertTrue(PowerGrants.HERO_TIER_KEYS.contains(DoomArmour.KEY), "/projecthero power grant knows it");
		int chapter = HeroPackGuide.doomArmourChapterIndex();
		helper.assertTrue(key(HeroPackGuide.chapters().get(chapter).title()).equals("projecthero.guide.doom_armour"), "the chapter sits at its index");
		for (Component line : HeroPackGuide.doomArmourChapter().lines()) {
			has(helper, line);
			line.getSiblings().forEach(c -> has(helper, c));
		}
		for (String move : DoomArmourKeys.MOVES) {
			helper.assertTrue(Language.getInstance().has("projecthero.doom_armour.ability." + move), move);
		}
		helper.succeed();
	}

	private static String key(Component c) {
		return c.getContents() instanceof TranslatableContents t ? t.getKey() : "";
	}

	private static void has(GameTestHelper helper, Component c) {
		String k = key(c);
		helper.assertTrue(k.isEmpty() || Language.getInstance().has(k), "no text for " + k);
	}
}
