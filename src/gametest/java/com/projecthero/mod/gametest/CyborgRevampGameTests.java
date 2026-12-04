package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.cyborg.Cyborg;
import com.projecthero.mod.cyborg.CyborgAbilities;
import com.projecthero.mod.cyborg.CyborgAbilityManager;
import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.CyborgTools;
import com.projecthero.mod.cyborg.data.CyborgState;
import com.projecthero.mod.hero.AbilitySlot;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 Cyborg revamp: never eating, passive Self-Repair, the Tool Wheel binding (V uses the tool, a Shift+tap steps, the wheel's
 * pick equips), the Drill / Saw mining speeds, the Welding Torch mending and cooking, the Medical Arm, Full Arsenal needing a full
 * core (and its nova), the Arm Laser (damage + BeamClash), the Piston Slam ring and the cannon's quick blast. Mock players are not
 * ticked by the server, so tests over time drive {@link Cyborg#tick}. Time-based checks assert on step sizes.
 */
public class CyborgRevampGameTests implements FabricGameTest {
	private static final float EPS = 0.6f;

	private static ServerPlayer mock(GameTestHelper helper, double x, double y, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		p.setYHeadRot(0f);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	/** A Cyborg past his conversion, facing +Z, full core, nothing cooling down. */
	private static ServerPlayer cyborg(GameTestHelper helper, double x, double y, double z) {
		ServerPlayer p = mock(helper, x, y, z);
		Cyborg.grant(p);
		CyborgState n = Cyborg.state(p).copy();
		n.formChangeAt = helper.getLevel().getGameTime() - 400L;
		n.animId = CyborgState.ANIM_NONE;
		n.core = CyborgConfig.CORE_MAX;
		n.abilityReadyAt.clear();
		p.setAttached(ModAttachments.CYBORG_STATE, n);
		p.removeAllEffects();
		return p;
	}

	private static void pump(GameTestHelper helper, ServerPlayer p) {
		helper.onEachTick(() -> {
			p.tickCount++;
			Cyborg.tick(p);
		});
	}

	private static void floor(GameTestHelper helper) {
		for (int x = 0; x <= 7; x++) {
			for (int z = 0; z <= 7; z++) {
				helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 3);
			}
		}
	}

	private static Zombie zombie(GameTestHelper helper, double x, double y, double z) {
		helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
		Zombie m = EntityType.ZOMBIE.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		m.moveTo(at.x, at.y, at.z, 180.0f, 0.0f);
		m.setNoAi(true);
		m.setPersistenceRequired();
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
		m.setHealth(100f);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
		helper.getLevel().addFreshEntity(m);
		return m;
	}

	// ---------------------------------------------------------------- passives

	@GameTest(template = EMPTY_STRUCTURE)
	public void neverEatsNoHungerDrain(GameTestHelper helper) {
		ServerPlayer p = cyborg(helper, 2.5, 2.0, 2.5);
		p.getFoodData().setFoodLevel(20);
		p.causeFoodExhaustion(40f);
		p.getFoodData().tick(p); // vanilla's food tick is skipped for him
		Cyborg.tick(p);
		helper.assertTrue(p.getFoodData().getFoodLevel() == 20, "no hunger drain, food at " + p.getFoodData().getFoodLevel());
		helper.assertTrue(p.getFoodData().getExhaustionLevel() == 0f, "exhaustion wiped");
		p.getFoodData().setFoodLevel(6);
		helper.runAfterDelay(1, () -> { // Cyborg.tick runs once a game tick
			p.tickCount++;
			Cyborg.tick(p);
			helper.assertTrue(p.getFoodData().getFoodLevel() == 20, "the food bar stays full (he can always sprint)");
			helper.assertTrue(Cyborg.neverEats(p), "never eats");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
	public void selfRepairOnlyOutOfCombat(GameTestHelper helper) {
		ServerPlayer p = cyborg(helper, 2.5, 2.0, 2.5);
		p.setHealth(8f);
		Cyborg.markCombat(p);
		pump(helper, p);
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(Math.abs(p.getHealth() - 8f) < 0.01f, "in combat: no repair, at " + p.getHealth());
			float before = p.getHealth();
			helper.runAfterDelay(CyborgConfig.REPAIR_CALM_TICKS + 25, () -> {
				float gained = p.getHealth() - before;
				// full core: each heal is the high-core step
				float steps = gained / CyborgConfig.REPAIR_RATE_HIGH_CORE;
				helper.assertTrue(gained > 0.1f && Math.abs(steps - Math.round(steps)) < 0.05f,
						"out of combat it repairs in high-core steps, gained " + gained);
				helper.succeed();
			});
		});
	}

	// ---------------------------------------------------------------- the Tool Wheel binding

	@GameTest(template = EMPTY_STRUCTURE)
	public void toolWheelBinding(GameTestHelper helper) {
		ServerPlayer p = cyborg(helper, 2.5, 2.0, 2.5);
		helper.assertTrue(CyborgAbilityManager.idsOf(p, AbilitySlot.SLOT_5)[0].equals(CyborgTools.IDS[CyborgTools.DRILL]), "V shows the equipped tool");
		helper.assertTrue(CyborgAbilityManager.idsOf(AbilitySlot.SLOT_4)[0].equals(CyborgAbilities.LASER)
				&& CyborgAbilityManager.idsOf(AbilitySlot.SLOT_4)[1].equals(CyborgAbilities.MISSILES), "Z laser, Shift+Z missiles");
		helper.assertTrue(CyborgAbilityManager.idsOf(AbilitySlot.SLOT_2)[1].equals(CyborgAbilities.SLAM), "Shift+G Piston Slam");
		helper.assertTrue(CyborgAbilityManager.idsOf(AbilitySlot.SLOT_6)[1].equals(CyborgAbilities.ARSENAL), "Shift+C Full Arsenal");
		// the wheel's pick equips, and a hand tool comes straight out
		CyborgTools.select(p, CyborgTools.TORCH);
		helper.assertTrue(CyborgTools.tool(p) == CyborgTools.TORCH && CyborgTools.out(p, CyborgTools.TORCH), "the torch is out");
		helper.assertTrue(CyborgAbilityManager.idsOf(p, AbilitySlot.SLOT_5)[0].equals("welding_torch"), "V now shows the torch");
		// V (no Shift) puts a hand tool away, and out again
		p.setShiftKeyDown(false);
		CyborgAbilityManager.handle(p, AbilitySlot.SLOT_5, true);
		CyborgAbilityManager.handle(p, AbilitySlot.SLOT_5, false);
		helper.assertFalse(CyborgTools.out(p, CyborgTools.TORCH), "V put it away");
		CyborgAbilityManager.handle(p, AbilitySlot.SLOT_5, true);
		CyborgAbilityManager.handle(p, AbilitySlot.SLOT_5, false);
		helper.assertTrue(CyborgTools.out(p, CyborgTools.TORCH), "V put it out again");
		// a quick Shift+V steps to the next tool
		p.setShiftKeyDown(true);
		CyborgAbilityManager.handle(p, AbilitySlot.SLOT_5, true);
		CyborgAbilityManager.handle(p, AbilitySlot.SLOT_5, false);
		helper.assertTrue(CyborgTools.tool(p) == CyborgTools.MEDICAL, "Shift+tap: the next tool, got " + CyborgTools.tool(p));
		// Shift + hold V: the wheel opened, so the release does not also step
		CyborgAbilityManager.handle(p, AbilitySlot.SLOT_5, true);
		CyborgTools.wheelOpened(p);
		CyborgAbilityManager.handle(p, AbilitySlot.SLOT_5, false);
		helper.assertTrue(CyborgTools.tool(p) == CyborgTools.MEDICAL, "the wheel opening drops the pending step");
		CyborgTools.select(p, CyborgTools.BOOM);
		CyborgTools.select(p, -1);
		CyborgTools.select(p, CyborgTools.COUNT);
		helper.assertTrue(CyborgTools.tool(p) == CyborgTools.BOOM && !Cyborg.state(p).kit.toolOut, "bad picks ignored; the Boom Tube is not a hand tool");
		p.setShiftKeyDown(false);
		helper.succeed();
	}

	// ---------------------------------------------------------------- mining

	@GameTest(template = EMPTY_STRUCTURE)
	public void drillAndSawMiningSpeeds(GameTestHelper helper) {
		ServerPlayer p = cyborg(helper, 2.5, 2.0, 2.5);
		BlockState stone = Blocks.STONE.defaultBlockState(), log = Blocks.OAK_LOG.defaultBlockState(), dirt = Blocks.DIRT.defaultBlockState();
		BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
		float handStone = p.getDestroySpeed(stone), handLog = p.getDestroySpeed(log), handDirt = p.getDestroySpeed(dirt);
		helper.assertFalse(p.hasCorrectToolForDrops(stone), "a bare hand gets no stone");
		float pick = new ItemStack(Items.NETHERITE_PICKAXE).getDestroySpeed(stone);
		CyborgTools.select(p, CyborgTools.DRILL);
		helper.assertTrue(Math.abs(p.getDestroySpeed(stone) / handStone - pick) < 0.01f, "the drill digs stone like a netherite pickaxe");
		helper.assertTrue(Math.abs(p.getDestroySpeed(dirt) / handDirt - pick) < 0.01f, "and dirt like a netherite shovel");
		helper.assertTrue(p.hasCorrectToolForDrops(stone) && p.hasCorrectToolForDrops(obsidian), "and harvests like one (obsidian too)");
		CyborgTools.select(p, CyborgTools.SAW);
		helper.assertTrue(Math.abs(p.getDestroySpeed(log) / handLog - pick) < 0.01f, "the saw chops logs like a netherite axe");
		helper.assertFalse(p.hasCorrectToolForDrops(stone), "the saw is no pickaxe");
		helper.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE) - (1.0 + CyborgConfig.MELEE_BONUS + CyborgConfig.SAW_BONUS)) < 0.01,
				"the saw's +10 melee");
		CyborgTools.select(p, CyborgTools.SCANNER);
		helper.assertTrue(Math.abs(p.getDestroySpeed(stone) - handStone) < 0.01f, "nothing out: a bare hand again");
		helper.succeed();
	}

	// ---------------------------------------------------------------- the Welding Torch

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void weldingTorchMendsAndCooks(GameTestHelper helper) {
		ServerPlayer p = cyborg(helper, 2.5, 2.0, 2.5);
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.setDamageValue(100);
		p.setItemInHand(InteractionHand.MAIN_HAND, sword);
		p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BEEF, 2));
		CyborgTools.select(p, CyborgTools.TORCH);
		float core = Cyborg.core(p);
		pump(helper, p);
		helper.runAfterDelay(CyborgConfig.TORCH_COOK_TICKS + 6, () -> {
			int mended = 100 - p.getMainHandItem().getDamageValue();
			helper.assertTrue(mended >= CyborgConfig.TORCH_REPAIR_PER_SECOND && mended % CyborgConfig.TORCH_REPAIR_PER_SECOND == 0,
					"mended in steps of " + CyborgConfig.TORCH_REPAIR_PER_SECOND + ", got " + mended);
			helper.assertTrue(p.getInventory().countItem(Items.COOKED_BEEF) >= 1 && p.getOffhandItem().getCount() <= 1, "a steak cooked");
			helper.assertTrue(Cyborg.core(p) < core + 3f * CyborgConfig.CORE_REGEN, "it costs Power Core");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- the Medical Arm

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void medicalArmHealsWhoHeLooksAt(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = cyborg(helper, 3.5, 2.0, 1.5);
		ServerPlayer friend = mock(helper, 3.5, 2.0, 5.5);
		friend.setHealth(8f);
		CyborgTools.select(p, CyborgTools.MEDICAL);
		helper.assertTrue(CyborgTools.patient(p) == friend, "he treats the hurt player he looks at");
		pump(helper, p);
		helper.runAfterDelay(45, () -> {
			float gained = friend.getHealth() - 8f;
			float steps = gained / CyborgConfig.MEDICAL_HEAL_PER_SECOND;
			helper.assertTrue(gained > 0.1f && Math.abs(steps - Math.round(steps)) < 0.05f, "healed in steps, gained " + gained);
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- Full Arsenal

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void fullArsenalNeedsAFullCore(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = cyborg(helper, 3.5, 2.0, 3.5);
		Zombie z = zombie(helper, 3.5, 2.0, 6.0);
		Cyborg.setCore(p, CyborgConfig.CORE_MAX - 1f);
		helper.assertFalse(CyborgAbilities.arsenal(p) || Cyborg.arsenal(p), "99 core: refused");
		Cyborg.setCore(p, CyborgConfig.CORE_MAX);
		helper.assertTrue(CyborgAbilities.arsenal(p) && Cyborg.arsenal(p), "a full core: Full Arsenal");
		helper.assertTrue(Cyborg.core(p) < 0.01f, "it drains the core");
		helper.assertTrue(Math.abs(Cyborg.damageMultiplier(p) - CyborgConfig.ARSENAL_DAMAGE_MULT) < 0.001f, "+50% damage");
		// skip to its end: the nova
		CyborgState n = Cyborg.state(p).copy();
		n.kit.arsenalUntil = helper.getLevel().getGameTime();
		p.setAttached(ModAttachments.CYBORG_STATE, n);
		p.tickCount++;
		Cyborg.tick(p);
		helper.assertFalse(Cyborg.arsenal(p), "it ended");
		helper.assertTrue(z.getHealth() < 100f, "in the sonic nova, at " + z.getHealth());
		helper.assertTrue(Cyborg.cooldownRemaining(p, CyborgAbilities.ARSENAL) > 0, "then the cooldown");
		helper.succeed();
	}

	// ---------------------------------------------------------------- the Arm Laser, the Piston Slam, the quick blast

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void armLaserBurnsAndClashes(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = cyborg(helper, 3.5, 2.0, 1.5);
		Zombie z = zombie(helper, 3.5, 2.0, 6.5);
		pump(helper, p);
		CyborgAbilities.startLaser(p);
		helper.assertTrue(CyborgAbilities.running(p, CyborgAbilities.LASER), "held: burning");
		helper.runAfterDelay(CyborgConfig.LASER_HIT_INTERVAL * 3 + 1, () -> {
			helper.assertTrue(z.getHealth() < 100f, "it cuts, at " + z.getHealth());
			helper.assertTrue(BeamClash.reportedWithin(p, 2), "it reports to BeamClash every tick");
			helper.assertTrue(Cyborg.state(p).kit.laserUntil > helper.getLevel().getGameTime() - 1, "the beam shows");
			CyborgAbilities.stopLaser(p);
			helper.assertFalse(CyborgAbilities.running(p, CyborgAbilities.LASER), "let go: off");
			helper.assertTrue(Cyborg.cooldownRemaining(p, CyborgAbilities.LASER) > 0, "and cooling down");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void pistonSlamRingHits(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = cyborg(helper, 3.5, 2.0, 3.5);
		Zombie z = zombie(helper, 3.5, 2.0, 6.5);
		pump(helper, p);
		CyborgAbilities.slam(p);
		helper.runAfterDelay(14, () -> {
			helper.assertTrue(Math.abs((100f - z.getHealth()) - CyborgConfig.SLAM_DAMAGE) < EPS, "the ring hits once, took " + (100f - z.getHealth()));
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sonicCannonTapIsAQuickBlast(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = cyborg(helper, 3.5, 2.0, 1.5);
		Zombie z = zombie(helper, 3.5, 2.0, 6.5);
		CyborgAbilities.startCharge(p);
		CyborgAbilities.fireCannon(p);
		helper.assertTrue(Math.abs((100f - z.getHealth()) - CyborgConfig.CANNON_QUICK_DAMAGE) < EPS, "a tap: the quick blast, took " + (100f - z.getHealth()));
		helper.succeed();
	}

	// ---------------------------------------------------------------- v0.17.7 follow-ups: flight speeds, the Flight Boost, two-way Boom Tubes

	@GameTest(template = EMPTY_STRUCTURE)
	public void flightSpeedsCruiseSprintBoost(GameTestHelper helper) {
		double cruise = com.projecthero.mod.flight.DirectionalFlightModel.cyborg(0.05f, false, false).speed() * 20.0;
		double sprint = com.projecthero.mod.flight.DirectionalFlightModel.cyborg(0.05f, true, false).speed() * 20.0;
		double boost = com.projecthero.mod.flight.DirectionalFlightModel.cyborg(0.05f, true, true).speed() * 20.0;
		double notSprinting = com.projecthero.mod.flight.DirectionalFlightModel.cyborg(0.05f, false, true).speed() * 20.0;
		helper.assertTrue(Math.abs(cruise - 10.0) < 0.01 && Math.abs(sprint - 30.0) < 0.01 && Math.abs(boost - 50.0) < 0.01,
				"10 / 30 / 50 b/s, got " + cruise + " / " + sprint + " / " + boost);
		helper.assertTrue(Math.abs(notSprinting - 10.0) < 0.01, "the boost only counts while sprint-flying");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void flightBoostNeedsSprintFlightAndEndsWithIt(GameTestHelper helper) {
		ServerPlayer p = cyborg(helper, 2.5, 4.0, 2.5);
		p.setSprinting(true);
		helper.assertFalse(CyborgAbilities.requestBoost(p), "not flying: no boost");
		CyborgState n = Cyborg.state(p).copy();
		n.hovering = true;
		n.fx.jetChange = helper.getLevel().getGameTime();
		p.setAttached(ModAttachments.CYBORG_STATE, n);
		p.setSprinting(false);
		helper.assertFalse(CyborgAbilities.requestBoost(p), "flying but not sprinting: no boost");
		p.setSprinting(true);
		helper.assertTrue(CyborgAbilities.requestBoost(p) && Cyborg.boosting(p), "sprint-flying: the boost is on");
		helper.assertFalse(CyborgAbilities.requestBoost(p), "already on");
		p.setSprinting(false);
		helper.assertFalse(Cyborg.boosting(p), "sprint let go: no longer boosting");
		helper.runAfterDelay(1, () -> {
			p.tickCount++;
			Cyborg.tick(p);
			helper.assertFalse(Cyborg.state(p).kit.boost, "the flag clears when the sprint flight ends");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void boomTubeIsTwoWay(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = cyborg(helper, 1.5, 2.0, 1.5);
		com.projecthero.mod.cyborg.CyborgBoomTube.saveWaypoint(p, 0, "Base");
		Vec3 waypoint = p.position();
		p.teleportTo(p.getX() + 4, p.getY(), p.getZ() + 4);
		Vec3 origin = p.position();
		helper.assertTrue(com.projecthero.mod.cyborg.CyborgBoomTube.travelToWaypoint(p, 0) == com.projecthero.mod.cyborg.CyborgBoomTube.Result.OK, "opened");
		java.util.List<com.projecthero.mod.darkseid.entity.BoomTubePortalEntity> tubes = helper.getLevel().getEntitiesOfClass(
				com.projecthero.mod.darkseid.entity.BoomTubePortalEntity.class, p.getBoundingBox().inflate(16));
		com.projecthero.mod.darkseid.entity.BoomTubePortalEntity far = tubes.stream().filter(t -> !t.entrance()).findFirst().orElseThrow();
		helper.assertTrue(far.exitFeet() != null && far.exitFeet().distanceTo(origin) < 0.01, "the far end leads back to where it was opened");
		// he is at the waypoint already (as if he had crossed); stepping into the far end takes him back
		helper.runAfterDelay(com.projecthero.mod.darkseid.entity.BoomTubePortalEntity.OPEN_TICKS + 2, () -> {
			p.teleportTo(far.getX(), far.getY() - 0.9, far.getZ());
			p.xo = p.getX();
			p.yo = p.getY();
			p.zo = p.getZ();
		});
		helper.runAfterDelay(com.projecthero.mod.darkseid.entity.BoomTubePortalEntity.OPEN_TICKS + 8, () -> {
			helper.assertTrue(p.position().distanceTo(origin) < 1.5, "the far end took him back, at " + p.position() + " (waypoint " + waypoint + ")");
			for (com.projecthero.mod.darkseid.entity.BoomTubePortalEntity t : tubes) {
				helper.assertTrue(t.lifeTicks() - t.age() >= com.projecthero.mod.darkseid.entity.BoomTubePortalEntity.RETURN_TICKS - 10,
						"a crossing keeps both ends open for the way back");
			}
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void armLaserMatchesMarkSixWristLasers(GameTestHelper helper) {
		var mk6 = com.projecthero.mod.ironman.ability.era1.ArmourySpec.of("mark_2");
		helper.assertTrue(mk6 != null && CyborgConfig.laserDamage() == mk6.laserDamage(), "the Mk VI wrist lasers' damage, got " + CyborgConfig.laserDamage());
		helper.assertTrue(CyborgConfig.LASER_HIT_INTERVAL == com.projecthero.mod.ironman.ability.era1.ArmourySpec.LASER_PULSE_TICKS, "and their pulse rate");
		floor(helper);
		ServerPlayer p = cyborg(helper, 3.5, 2.0, 1.5);
		Zombie z = zombie(helper, 3.5, 2.0, 6.5);
		pump(helper, p);
		CyborgAbilities.startLaser(p);
		helper.runAfterDelay(2, () -> {
			float taken = 100f - z.getHealth();
			helper.assertTrue(Math.abs(taken - mk6.laserDamage()) < 0.6f, "one pulse = one Mk VI wrist laser hit, took " + taken);
			CyborgAbilities.stopLaser(p);
			helper.succeed();
		});
	}
}
