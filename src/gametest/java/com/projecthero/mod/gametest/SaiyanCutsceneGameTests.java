package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.player;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;

import java.util.List;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.item.SaiyanItems;
import com.projecthero.mod.saiyan.scene.BlueAwakening;
import com.projecthero.mod.saiyan.scene.GodRitual;
import com.projecthero.mod.saiyan.scene.SaiyanScenes;
import com.projecthero.mod.saiyan.scene.SaiyanUnlocks;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: the Super Saiyan God ritual and the Super Saiyan Blue awakening -- the Ritual Beacon's helper count and 20-block reach,
 * its refusals, the two gates ({@code SaiyanUnlocks}), the cutscene camera hold (invulnerable, flying, given back on death and logout),
 * Blue's trigger (30 min in God, a stronger foe's hit to half health) and its frozen mobs. The ritual's helper checks run 100 blocks over the test so no other test's players
 * or pets wander into the 20-block ring.
 */
public class SaiyanCutsceneGameTests implements FabricGameTest {
	/** The beacon spot, high over the test: {x, y, z} absolute. */
	private static BlockPos beacon(GameTestHelper helper) {
		BlockPos at = helper.absolutePos(new BlockPos(3, 100, 3));
		helper.getLevel().setBlockAndUpdate(at, SaiyanItems.RITUAL_BEACON.defaultBlockState());
		return at;
	}

	private static void put(LivingEntity e, BlockPos beacon, double dx, double dz) {
		e.setNoGravity(true);
		e.moveTo(beacon.getX() + 0.5 + dx, beacon.getY(), beacon.getZ() + 0.5 + dz, 0f, 0f);
	}

	private static Wolf pet(GameTestHelper helper, ServerPlayer owner, BlockPos beacon, double dx, double dz) {
		Wolf w = EntityType.WOLF.create(helper.getLevel());
		w.tame(owner);
		w.setNoAi(true);
		put(w, beacon, dx, dz);
		helper.getLevel().addFreshEntity(w);
		return w;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ritualCountsPlayersAndTamedPetsWithin20Blocks(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos b = beacon(helper);
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlock(p, SaiyanForms.SSJ, null);
		SaiyanForms.unlock(p, SaiyanForms.SSJ3, null);
		put(p, b, 1.5, 0);
		ServerPlayer friend = player(helper);
		put(friend, b, 0, 21.0); // just outside
		for (int i = 0; i < 4; i++) {
			pet(helper, friend, b, -5 + i * 2.5, 6);
		}
		Wolf wild = EntityType.WOLF.create(level);
		wild.setNoAi(true);
		put(wild, b, 3, -3);
		level.addFreshEntity(wild);
		Zombie z = EntityType.ZOMBIE.create(level);
		z.setNoAi(true);
		put(z, b, -3, -3);
		level.addFreshEntity(z);
		List<LivingEntity> helpers = GodRitual.helpers(level, b, p);
		helper.assertTrue(helpers.size() == 4, "4 tamed wolves count; the Saiyan, a wild wolf, a zombie and a player 21 blocks out don't: " + helpers.size());
		helper.assertTrue(GodRitual.tryStart(p, b) == GodRitual.Result.TOO_FEW, "4 / 5: too few");
		helper.assertTrue(!Cinematics.playing(p) && level.getBlockState(b).is(SaiyanItems.RITUAL_BEACON), "a failed try plays nothing and leaves the beacon");
		put(friend, b, 0, 19.0);
		helper.assertTrue(GodRitual.helpers(level, b, p).size() == 5, "the player at 19 blocks counts");
		helper.assertTrue(GodRitual.tryStart(p, b) == GodRitual.Result.STARTED, "5 helpers: it starts");
		helper.assertTrue(Cinematics.playing(p) && SaiyanScenes.GOD.id.equals(Cinematics.scene(p)), "the God cutscene plays");
		helper.assertTrue(level.getBlockState(b).is(SaiyanItems.RITUAL_BEACON), "the beacon stays");
		Cinematics.stop(p);
		helper.assertTrue(!Cinematics.playing(p) && !SaiyanUnlocks.isGod(p), "stopped early: nothing unlocked");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ritualRefusesWhoCantStartIt(GameTestHelper helper) {
		BlockPos b = beacon(helper);
		ServerPlayer human = player(helper);
		put(human, b, 1.5, 0);
		helper.assertTrue(GodRitual.tryStart(human, b) == GodRitual.Result.NOT_SAIYAN, "not a Saiyan");
		ServerPlayer p = saiyan(helper);
		put(p, b, -1.5, 0);
		helper.assertTrue(GodRitual.tryStart(p, b) == GodRitual.Result.NOT_READY, "no Super Saiyan yet: not ready");
		SaiyanForms.unlock(p, SaiyanForms.SSJ, null);
		helper.assertTrue(GodRitual.tryStart(p, b) == GodRitual.Result.NOT_READY, "v0.18.5: Super Saiyan alone isn't enough (it needs 3)");
		SaiyanForms.unlock(p, SaiyanForms.SSG, null);
		helper.assertTrue(GodRitual.tryStart(p, b) == GodRitual.Result.ALREADY_GOD, "already a God");
		helper.assertTrue(Cinematics.count() == 0 || !Cinematics.playing(p) && !Cinematics.playing(human), "none of them plays");
		helper.succeed();
	}

	/** God with {@code minutes} in God form behind them, at {@code health} of max. */
	private static ServerPlayer god(GameTestHelper helper, long minutes, float health) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlock(p, SaiyanForms.SSG, null);
		SaiyanForms.set(p, SaiyanForm.SSG);
		SaiyanTestKit.edit(p, n -> n.progress.put(SaiyanForms.T_SSG, minutes * 60L * 20L));
		p.setHealth(p.getMaxHealth() * health);
		return p;
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theGatesLiveInSaiyanUnlocks(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(!SaiyanUnlocks.canStartGodRitual(p), "Base only: the ritual can't start");
		SaiyanForms.unlock(p, SaiyanForms.SSJ, null);
		helper.assertTrue(!SaiyanUnlocks.canStartGodRitual(p), "Super Saiyan isn't enough");
		SaiyanForms.unlock(p, SaiyanForms.SSJ3, null);
		helper.assertTrue(SaiyanUnlocks.canStartGodRitual(p), "Super Saiyan 3 opens the ritual");
		Ravager strong = EntityType.RAVAGER.create(helper.getLevel());
		Zombie weak = EntityType.ZOMBIE.create(helper.getLevel());
		ServerPlayer g = god(helper, 30, 0.5f);
		helper.assertTrue(SaiyanUnlocks.shouldAwakenBlue(g, strong), "30 min in God, half health, a stronger foe: Blue");
		helper.assertTrue(!SaiyanUnlocks.shouldAwakenBlue(g, weak), "a zombie isn't stronger: no");
		g.setHealth(g.getMaxHealth() * 0.55f);
		helper.assertTrue(!SaiyanUnlocks.shouldAwakenBlue(g, strong), "over half health: not yet");
		ServerPlayer young = god(helper, 29, 0.4f);
		helper.assertTrue(!SaiyanUnlocks.shouldAwakenBlue(young, strong), "29 minutes in God: not yet");
		ServerPlayer out = god(helper, 30, 0.4f);
		SaiyanForms.set(out, SaiyanForm.SSJ);
		helper.assertTrue(!SaiyanUnlocks.shouldAwakenBlue(out, strong), "not in God form: no");
		ServerPlayer blue = god(helper, 30, 0.4f);
		SaiyanForms.unlock(blue, SaiyanForms.SSB, null);
		helper.assertTrue(!SaiyanUnlocks.shouldAwakenBlue(blue, strong), "already Blue: no");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aStrongerFoesHitToHalfHealthAwakensBlueAndFreezesTheMobs(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer early = god(helper, 10, 0.5f);
		Ravager foe = EntityType.RAVAGER.create(level);
		foe.moveTo(early.getX(), early.getY(), early.getZ() + 3, 180f, 0f);
		level.addFreshEntity(foe);
		early.hurt(early.damageSources().mobAttack(foe), 1f);
		helper.assertTrue(!Cinematics.playing(early), "10 minutes in God: the hit is only a hit");
		ServerPlayer p = god(helper, 30, 0.5f);
		Zombie z = SaiyanTestKit.target(helper, 2, 2);
		z.setNoAi(false);
		Zombie other = SaiyanTestKit.target(helper, -2, 2);
		float hp = p.getHealth();
		p.hurt(p.damageSources().mobAttack(foe), 1f);
		helper.assertTrue(Cinematics.playing(p) && SaiyanScenes.BLUE.id.equals(Cinematics.scene(p)), "the hit starts the awakening at once");
		helper.assertTrue(p.getHealth() <= hp && p.getHealth() > 0f, "they keep the health the hit left");
		helper.assertTrue(BlueAwakening.frozen(p) >= 2 && z.isNoAi() && foe.isNoAi(), "the foe and the zombie are frozen: " + BlueAwakening.frozen(p));
		helper.assertTrue(BlueAwakening.isFrozen(z) && !other.hurt(other.damageSources().mobAttack(z), 4f), "a frozen mob deals nothing");
		Cinematics.stop(p);
		helper.assertTrue(!z.isNoAi() && !foe.isNoAi() && BlueAwakening.frozen(p) == 0, "the end lets them go");
		helper.assertTrue(other.isNoAi(), "a mob that had no AI before keeps it that way");
		helper.assertTrue(SaiyanForms.has(p, SaiyanForms.SSB), "Blue is theirs");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void aCutsceneHoldsThePlayerAndGivesEverythingBackOnDeath(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlock(p, SaiyanForms.SSJ, null);
		helper.assertTrue(!p.getAbilities().mayfly, "walking to begin with");
		helper.assertTrue(GodRitual.play(p, p.position(), List.of(), null), "it plays");
		helper.assertTrue(Cinematics.playing(p) && p.getAbilities().mayfly && p.getAbilities().flying, "held in the air: flying is lent");
		helper.assertTrue(!p.hurt(p.damageSources().generic(), 5f), "nothing hurts during it");
		helper.assertTrue(!GodRitual.play(p, p.position(), List.of(), null), "one scene at a time");
		p.die(p.damageSources().generic());
		helper.assertTrue(!Cinematics.playing(p), "death ends it");
		helper.assertTrue(!p.getAbilities().mayfly && !p.getAbilities().flying, "the lent flight is taken back");
		helper.assertTrue(!SaiyanUnlocks.isGod(p), "the ritual unlocked nothing");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 600)
	public void loggingOutMidSceneLosesNothing(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlock(p, SaiyanForms.SSJ, null);
		helper.assertTrue(GodRitual.play(p, p.position(), List.of(), null), "the ritual plays");
		helper.runAfterDelay(SaiyanScenes.G_SSJ + 30, () -> { // past the transformation's invulnerable second
			helper.assertTrue(Saiyan.form(p).firstSuper(), "shot 5: Super Saiyan");
			Cinematics.logout(p);
			helper.assertTrue(!Cinematics.playing(p) && !SaiyanUnlocks.isGod(p), "logging out ends it: God not unlocked");
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE, "the form goes back to Base");
			helper.assertTrue(p.hurt(p.damageSources().generic(), 1f), "no invulnerability left over");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void blueIsKeptIfItsSceneIsCutShort(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlock(p, SaiyanForms.SSG, null);
		helper.assertTrue(BlueAwakening.play(p, p.position().add(0, 0, 6)), "it plays");
		helper.assertTrue(Saiyan.form(p) == SaiyanForm.SSG, "it starts in God form");
		Cinematics.logout(p);
		helper.assertTrue(!Cinematics.playing(p) && SaiyanForms.has(p, SaiyanForms.SSB), "cut short: Blue is still unlocked");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theExplosionPushesMobsButHurtsNoOne(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		Zombie z = SaiyanTestKit.target(helper, 0, 3);
		z.setNoAi(false);
		float hp = z.getHealth();
		Vec3 before = z.position();
		int n = BlueAwakening.push(p);
		helper.assertTrue(n >= 1 && z.getHealth() == hp, "pushed, not hurt: " + n + " / " + z.getHealth());
		helper.assertTrue(z.getDeltaMovement().horizontalDistance() > 0.1 || z.position().distanceTo(before) > 0.1, "it was thrown back");
		helper.succeed();
	}


}
