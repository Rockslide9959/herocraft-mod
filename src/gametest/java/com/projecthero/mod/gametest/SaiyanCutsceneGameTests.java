package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.SaiyanTestKit.player;
import static com.projecthero.mod.gametest.SaiyanTestKit.saiyan;

import java.util.List;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.doomsday.entity.DoomsdayEntity;
import com.projecthero.mod.doomsday.entity.DoomsdayEntityTypes;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: the Super Saiyan God ritual and the Super Saiyan Blue awakening -- the Ritual Beacon's helper count and 20-block reach,
 * its refusals, the two gates ({@code SaiyanUnlocks}), the cutscene camera hold (invulnerable, flying, given back on death and logout),
 * and H's step order Super Saiyan -> God -> Blue. The ritual's helper checks run 100 blocks over the test so no other test's players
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
		SaiyanForms.unlock(p, SaiyanForms.SSG, null);
		helper.assertTrue(GodRitual.tryStart(p, b) == GodRitual.Result.ALREADY_GOD, "already a God");
		helper.assertTrue(Cinematics.count() == 0 || !Cinematics.playing(p) && !Cinematics.playing(human), "none of them plays");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theGatesLiveInSaiyanUnlocks(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		helper.assertTrue(!SaiyanUnlocks.canStartGodRitual(p), "Base only: the ritual can't start");
		SaiyanForms.unlock(p, SaiyanForms.SSJ, null);
		helper.assertTrue(SaiyanUnlocks.canStartGodRitual(p), "for now, reaching Super Saiyan is enough (TODO: Super Saiyan 3)");
		DoomsdayEntity boss = DoomsdayEntityTypes.DOOMSDAY.create(helper.getLevel());
		Zombie z = EntityType.ZOMBIE.create(helper.getLevel());
		helper.assertTrue(SaiyanUnlocks.isBlueBoss(boss) && !SaiyanUnlocks.isBlueBoss(z), "Doomsday is a Blue boss, a zombie isn't");
		SaiyanForms.unlock(p, SaiyanForms.SSG, null);
		SaiyanForms.set(p, SaiyanForm.SSG);
		helper.assertTrue(SaiyanUnlocks.shouldAwakenBlue(p, boss, 0.25f), "God form, 25% of the damage: Blue");
		helper.assertTrue(!SaiyanUnlocks.shouldAwakenBlue(p, boss, 0.24f), "24%: not yet");
		helper.assertTrue(!SaiyanUnlocks.shouldAwakenBlue(p, z, 1f), "a zombie never");
		SaiyanForms.set(p, SaiyanForm.SSJ);
		helper.assertTrue(!SaiyanUnlocks.shouldAwakenBlue(p, boss, 1f), "not in God form when it falls: no");
		SaiyanForms.set(p, SaiyanForm.SSG);
		SaiyanForms.unlock(p, SaiyanForms.SSB, null);
		helper.assertTrue(!SaiyanUnlocks.shouldAwakenBlue(p, boss, 1f), "already Blue: no");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theBossLedgerCountsOnlyGodFormDamage(GameTestHelper helper) {
		ServerPlayer god = saiyan(helper);
		SaiyanForms.unlock(god, SaiyanForms.SSG, null);
		SaiyanForms.set(god, SaiyanForm.SSG);
		ServerPlayer other = saiyan(helper);
		SaiyanForms.unlock(other, SaiyanForms.SSG, null);
		SaiyanForms.set(other, SaiyanForm.SSJ);
		DoomsdayEntity boss = DoomsdayEntityTypes.DOOMSDAY.create(helper.getLevel());
		BlueAwakening.record(boss, god, 30f);
		BlueAwakening.record(boss, other, 60f);
		BlueAwakening.record(boss, null, 10f);
		helper.assertTrue(Math.abs(BlueAwakening.godShare(boss, god) - 0.30f) < 1e-4, "30 of 100 in God form: " + BlueAwakening.godShare(boss, god));
		helper.assertTrue(BlueAwakening.godShare(boss, other) == 0f, "hits outside God form don't count");
		BlueAwakening.bossDied(boss);
		helper.assertTrue(BlueAwakening.pending(god) && !BlueAwakening.pending(other), "the God-form Saiyan is queued, about 2 s after the fall");
		helper.runAfterDelay(BlueAwakening.DELAY + 3, () -> {
			helper.assertTrue(Cinematics.playing(god) && SaiyanScenes.BLUE.id.equals(Cinematics.scene(god)), "the Blue awakening plays");
			Cinematics.stop(god);
			helper.succeed();
		});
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

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void loggingOutMidSceneLosesNothing(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlock(p, SaiyanForms.SSJ, null);
		ItemStack core = new ItemStack(SaiyanItems.DIVINE_KI_CORE, 2);
		p.setItemInHand(InteractionHand.MAIN_HAND, core);
		p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
		helper.assertTrue(Cinematics.playing(p) && p.getMainHandItem().getCount() == 1, "the Divine Ki Core plays the ritual (one used)");
		helper.runAfterDelay(SaiyanScenes.G_SSJ + 30, () -> { // past the transformation's invulnerable second
			helper.assertTrue(Saiyan.form(p).firstSuper(), "shot 5: Super Saiyan");
			Cinematics.logout(p);
			helper.assertTrue(!Cinematics.playing(p) && !SaiyanUnlocks.isGod(p), "logging out ends it: God not unlocked");
			helper.assertTrue(Saiyan.form(p) == SaiyanForm.BASE, "the form goes back to Base");
			helper.assertTrue(p.getInventory().countItem(SaiyanItems.DIVINE_KI_CORE) == 2, "the Core comes back");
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
		helper.assertTrue(!Cinematics.playing(p) && SaiyanForms.has(p, SaiyanForms.SSB), "the boss can't be beaten twice: Blue is still unlocked");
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

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void hStepsUpSuperSaiyanThenGodThenBlue(GameTestHelper helper) {
		ServerPlayer p = saiyan(helper);
		SaiyanForms.unlock(p, SaiyanForms.SSJ, null);
		SaiyanForms.set(p, SaiyanForm.SSJ);
		helper.assertTrue(SaiyanForms.next(p) == SaiyanForm.SSJ2, "no God yet: the Super line as before");
		SaiyanForms.unlock(p, SaiyanForms.SSG, null);
		helper.assertTrue(SaiyanForms.next(p) == SaiyanForm.SSG, "Super Saiyan -> God");
		SaiyanForms.set(p, SaiyanForm.SSG);
		helper.assertTrue(SaiyanForms.next(p) == SaiyanForm.SSB, "God -> Blue (locked until it awakens)");
		SaiyanForms.unlock(p, SaiyanForms.SSB, null);
		SaiyanForms.set(p, SaiyanForm.SSB);
		SaiyanForms.unlock(p, SaiyanForms.UI, null);
		p.setHealth(p.getMaxHealth() * 0.2f);
		helper.assertTrue(SaiyanForms.next(p) == SaiyanForm.UI_SIGN, "Blue -> Ultra Instinct, on its own unlock rule");
		SaiyanForms.unlock(p, SaiyanForms.SSJ2, null);
		p.setHealth(p.getMaxHealth());
		SaiyanForms.set(p, SaiyanForm.SSJ);
		helper.assertTrue(SaiyanForms.next(p) == SaiyanForm.SSJ2, "with Super Saiyan 2 unlocked it comes first");
		SaiyanForms.set(p, SaiyanForm.SSJ2);
		helper.assertTrue(SaiyanForms.next(p) == SaiyanForm.SSG, "...then God past the last Super form unlocked");
		helper.succeed();
	}
}
