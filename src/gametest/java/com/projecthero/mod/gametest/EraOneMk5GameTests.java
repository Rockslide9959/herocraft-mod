package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicMk5Access;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.era1.EraOneAttache;
import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak;
import com.projecthero.mod.ironman.ability.era1.IronManEraOne;
import com.projecthero.mod.ironman.item.SuitcaseContents;
import com.projecthero.mod.ironman.ability.era1.EraOneMk12State;
import com.projecthero.mod.ironman.ability.era1.EraOneMk1Smoke;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Stealth;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) Iron Man Era I, the Mk V Stealth moveset: the kit table, the Ambush x2 (unaware only, once), half detection
 * range, Air Repulsor 6 keeps the camo / Repulsor Blast 8 breaks it, Silent Takedown 15 / 30 / the stun from behind, Silenced Darts
 * 3 x 8 + Slowness II + Weakness, the walking Holo Decoy pulling aggro, the Phantom Strike (20 each, the 5 marked, back home), the
 * Shadow Dash through a mob, Active Camo (drain, the 2-block notice range, what breaks it), the Scan's marks, the Signal Jammer
 * (targets dropped, a mob's arrow fizzles), the Smoke Pellet hiding you and the hold-C overload.
 */
public class EraOneMk5GameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final int R = 1, G = 2, X = 3, Z = 4, V = 5, C = 6;
	private static final float HP = 60f;

	private static ServerPlayer tony(GameTestHelper h) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor("mark_v", TYPES[i])));
		}
		TonyStark.setActiveSuit(p, "mark_v");
		IronManEnergy.setIntegrity(p, "mark_v", IronManEnergy.maxIntegrity("mark_v"));
		IronManEnergy.setEnergy(p, "mark_v", IronManSuits.MARK_V.energyCapacity());
		BlockPos at = h.absolutePos(new BlockPos(1, 2, 4)); // inside the 8x8x8 empty test cage, mid-z
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setYRot(-90f); // facing +x
		p.setXRot(0f);
		return p;
	}

	private static boolean fire(ServerPlayer p, int slot, boolean shift) {
		return IronManComicRouter.fireForTests(p, IronManSuits.MARK_V, slot, shift);
	}

	/** Clears the Mk V's move cooldowns (keeps the synced camo / marks flags). */
	private static void cool(ServerPlayer p) {
		TonyStarkState c = TonyStark.state(p).copy();
		c.abilityReadyAt.keySet().removeIf(k -> k.startsWith("mark_v/e1mk5_") && !k.endsWith(EraOneMk5Stealth.CAMO_FLAG)
				&& !k.endsWith(EraOneMk5Stealth.MARKS_KEY));
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		EraOneMk5Stealth.shutDownForTests(p);
		EraOneMk5Cloak.resetForTests(p);
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	/** A mob {@code dx} along +x and {@code dz} along +z from the player, at the player's height, with {@link #HP} health. */
	private static <T extends Mob> T mob(GameTestHelper h, ServerPlayer p, EntityType<T> type, double dx, double dz) {
		T m = type.create(h.getLevel());
		m.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 0f, 0f);
		m.setNoAi(true);
		m.setPersistenceRequired();
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		m.setHealth(HP);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static void face(Mob m, float yaw) {
		m.setYRot(yaw);
		m.setYBodyRot(yaw);
		m.setYHeadRot(yaw);
		m.yBodyRotO = yaw;
	}

	private static void lookAt(ServerPlayer p, Mob m) {
		p.lookAt(EntityAnchorArgument.Anchor.EYES, IronManComicMk5Access.centre(m));
	}

	private static float taken(Mob m) {
		return HP - m.getHealth();
	}

	// ------------------------------------------------------------------ the kit

	@GameTest(template = EMPTY_STRUCTURE)
	public void kitTableNumbersAndEnergy(GameTestHelper h) {
		String[][] keys = { { EraOneMk5Moves.AIR_ID, EraOneMk5Moves.BLAST_ID }, { EraOneMk5Moves.TAKEDOWN_ID, EraOneMk5Moves.DARTS_ID },
				{ EraOneMk5Moves.DASH_ID, EraOneMk5Moves.CAMO_ID }, { EraOneMk5Moves.DECOY_ID, EraOneMk5Moves.PHANTOM_ID },
				{ EraOneMk5Moves.SCAN_ID, EraOneMk5Moves.JAMMER_ID } };
		for (int slot = 1; slot <= 5; slot++) {
			h.assertTrue(keys[slot - 1][0].equals(IronManComicKit.move("mark_v", slot, false).id()), "tap " + slot);
			h.assertTrue(keys[slot - 1][1].equals(IronManComicKit.move("mark_v", slot, true).id()), "shift " + slot);
		}
		h.assertTrue(EraOneMk5Moves.SMOKE_ID.equals(IronManComicKit.kit("mark_v").key(C).tap().id())
				&& IronManComicKit.kit("mark_v").key(C).tap().input() == IronManComicKit.Input.HOLD, "C = Smoke Pellet (a HOLD key)");
		// v0.17.7 (user): Repulsor Blast 1 s cooldown, Silent Takedown 15, darts 8 each
		float[] dmg = { 6f, 8f, 15f, 8f, 0f, 0f, 0f, 20f, 0f, 0f };
		float[] cost = { 4f, 8f, 10f, 10f, 8f, 0f, 15f, 50f, 10f, 20f };
		int[] cd = { 10, 20, 120, 160, 60, 20, 300, 1200, 240, 360 };
		for (int i = 0; i < 10; i++) {
			IronManComicKit.Move m = IronManComicKit.byId(keys[i / 2][i % 2]);
			h.assertTrue(m.damage() == dmg[i], m.id() + " damage " + m.damage());
			h.assertTrue(IronManComicKit.energyCost(m.id()) == cost[i], m.id() + " energy " + IronManComicKit.energyCost(m.id()));
			h.assertTrue(m.cooldownTicks() == cd[i], m.id() + " cooldown " + m.cooldownTicks());
		}
		h.assertTrue(IronManComicKit.energyPerSecond(EraOneMk5Moves.CAMO_ID) == 2f, "camo 2 energy a second");
		for (String old : new String[] { "e1mk5_silenced_dart", "e1mk5_sleeper_dart", "e1mk5_shadow_strike", "e1mk5_light_bend_blink",
				"e1mk5_emp", "e1mk5_radar", "e1mk5_thermal_vision", "e1mk5_silent_running" }) {
			h.assertTrue(IronManComicKit.byId(old) == null, old + " is gone");
		}
		h.succeed();
	}

	// ------------------------------------------------------------------ passives

	@GameTest(template = EMPTY_STRUCTURE)
	public void ambushDoublesTheFirstHitOnAnUnawareMobOnly(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob unaware = mob(h, p, EntityType.VINDICATOR, 3.0, 0.0);
		lookAt(p, unaware);
		h.assertTrue(fire(p, R, false), "Air Repulsor fires");
		h.assertTrue(Math.abs(taken(unaware) - 12f) < 0.01f, "unaware: 6 x2 = 12, got " + taken(unaware));
		cool(p);
		unaware.moveTo(p.getX() + 3.0, p.getY(), p.getZ());
		lookAt(p, unaware);
		fire(p, R, false);
		h.assertTrue(Math.abs(taken(unaware) - 18f) < 0.01f, "only the first hit is an ambush: +6, got " + taken(unaware));
		Mob aware = mob(h, p, EntityType.VINDICATOR, 3.0, 2.5);
		aware.setTarget(p);
		cool(p);
		lookAt(p, aware);
		fire(p, R, false);
		h.assertTrue(Math.abs(taken(aware) - 6f) < 0.01f, "a mob on you: plain 6, got " + taken(aware));
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mobsNoticeTheWearerFromHalfTheRange(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob zombie = mob(h, p, EntityType.VINDICATOR, 0.0, 0.0);
		h.assertTrue(Math.abs(EraOneMk5Stealth.detectionFactor(p) - 0.5) < 1e-6, "half range");
		TargetingConditions sees = TargetingConditions.forCombat().range(16.0).ignoreLineOfSight();
		zombie.moveTo(p.getX() + 10.0, p.getY(), p.getZ());
		h.assertFalse(sees.test(zombie, p), "16-block detection halved: not noticed at 10");
		zombie.moveTo(p.getX() + 6.0, p.getY(), p.getZ());
		h.assertTrue(sees.test(zombie, p), "noticed at 6 (inside 8)");
		p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		zombie.moveTo(p.getX() + 10.0, p.getY(), p.getZ());
		h.assertTrue(sees.test(zombie, p), "without the Mk V: noticed at 10");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ R

	@GameTest(template = EMPTY_STRUCTURE)
	public void airRepulsorKeepsCamoRepulsorBlastBreaksIt(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob near = mob(h, p, EntityType.VINDICATOR, 1.5, 0.0);
		near.setTarget(p);
		h.assertTrue(fire(p, X, true) && EraOneMk5Stealth.camoHidden(p), "camo on");
		h.assertTrue(near.getTarget() == p, "a mob within 2 blocks still has you");
		lookAt(p, near);
		h.assertTrue(fire(p, R, false), "Air Repulsor");
		h.assertTrue(Math.abs(taken(near) - 6f) < 0.01f, "Air Repulsor 6, got " + taken(near));
		h.assertTrue(EraOneMk5Stealth.camoHidden(p), "the Air Repulsor keeps the camo");
		near.discard();
		Mob next = mob(h, p, EntityType.VINDICATOR, 1.5, 0.0);
		next.setTarget(p);
		lookAt(p, next);
		h.assertTrue(fire(p, R, true), "Repulsor Blast");
		h.assertTrue(Math.abs(taken(next) - 8f) < 0.01f, "Repulsor Blast 8, got " + taken(next));
		h.assertTrue(EraOneMk5Stealth.camoBroken(p) && !EraOneMk5Stealth.camoHidden(p), "the Repulsor Blast breaks the camo");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ G

	@GameTest(template = EMPTY_STRUCTURE)
	public void silentTakedown15Or30FromBehindWithAStun(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob front = mob(h, p, EntityType.VINDICATOR, 1.6, 0.0);
		face(front, 90f); // facing -x, at the player
		front.setTarget(p);
		lookAt(p, front);
		h.assertTrue(fire(p, G, false), "takedown");
		h.assertTrue(Math.abs(taken(front) - 15f) < 0.01f, "from the front on an aware mob: 15, got " + taken(front));
		h.assertFalse(EraOneMk5Stealth.frozen(front), "no stun from the front");
		front.discard();
		cool(p);
		Mob back = mob(h, p, EntityType.VINDICATOR, 1.6, 0.0);
		face(back, -90f); // facing +x, away from the player
		back.setTarget(p);
		lookAt(p, back);
		h.assertTrue(EraOneMk5Moves.behind(p, back), "the player is behind it");
		fire(p, G, false);
		h.assertTrue(Math.abs(taken(back) - 30f) < 0.01f, "from behind: 30, got " + taken(back));
		h.assertTrue(EraOneMk5Stealth.frozen(back), "stunned from behind");
		back.discard();
		cool(p);
		Mob unaware = mob(h, p, EntityType.VINDICATOR, 1.6, 0.0);
		face(unaware, 90f);
		lookAt(p, unaware);
		fire(p, G, false);
		h.assertTrue(Math.abs(taken(unaware) - 30f) < 0.01f, "unaware: 30 (no ambush x2 on top), got " + taken(unaware));
		h.assertFalse(EraOneMk5Stealth.frozen(unaware), "the stun is only from behind");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void silencedDartsThreeTimesEightWithSlowAndWeakness(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 4.0, 0.0);
		v.setTarget(p);
		lookAt(p, v);
		h.assertTrue(fire(p, G, true), "darts fired");
		h.assertTrue(EraOneMk5Stealth.dartsInFlight(p) == 3, "three darts in flight");
		for (int i = 0; i < 10; i++) {
			EraOneMk5Stealth.tickDartsForTests(h.getLevel().getServer());
		}
		h.assertTrue(Math.abs(taken(v) - 24f) < 0.01f, "3 x 8 = 24, got " + taken(v));
		MobEffectInstance slow = v.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
		MobEffectInstance weak = v.getEffect(MobEffects.WEAKNESS);
		h.assertTrue(slow != null && slow.getAmplifier() == 1 && slow.getDuration() > 40, "Slowness II for 3 s");
		h.assertTrue(weak != null && weak.getDuration() > 40, "Weakness for 3 s");
		h.assertTrue(EraOneMk5Stealth.dartsInFlight(p) == 0, "all spent");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ Z

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void holoDecoyPullsAggroAndWalksOff(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob zombie = mob(h, p, EntityType.VINDICATOR, 2.0, 2.5);
		zombie.setTarget(p);
		Vec3 start = p.position();
		h.assertTrue(fire(p, Z, false), "the decoy goes up");
		List<IronManHoloDecoyEntity> decoys = h.getLevel().getEntitiesOfClass(IronManHoloDecoyEntity.class, p.getBoundingBox().inflate(8.0));
		h.assertTrue(decoys.size() == 1 && decoys.get(0).style() == IronManHoloDecoyEntity.STYLE_STEALTH, "one stealth decoy");
		IronManHoloDecoyEntity d = decoys.get(0);
		h.assertTrue(zombie.getTarget() == d, "the mob left the wearer for the decoy");
		double x0 = d.getX();
		h.runAfterDelay(40, () -> {
			h.assertTrue(d.isAlive() && d.getX() - x0 > 1.2, "it walked along the look (~1 block/s): moved " + (d.getX() - x0));
			h.assertTrue(p.position().distanceTo(start) < 0.01, "the wearer stayed put");
			leave(h, p);
			h.succeed();
		});
	}

	// its own batch: the Scan reaches 40 blocks, so a neighbouring test's mob could be one of the five nearest
	@GameTest(template = EMPTY_STRUCTURE, batch = "era1_mk5_phantom")
	public void phantomStrikeHitsTheFiveMarkedAndComesHome(GameTestHelper h) {
		ServerPlayer p = tony(h);
		double[][] at = { { 0.8, -1.5 }, { 0.8, 1.5 }, { 2.0, -1.5 }, { 2.0, 1.5 }, { 3.0, -1.5 }, { 3.6, 0.0 }, { 3.4, 1.5 } };
		List<Mob> mobs = new ArrayList<>();
		for (double[] a : at) {
			mobs.add(mob(h, p, EntityType.VINDICATOR, a[0], a[1]));
		}
		Vec3 home = p.position();
		h.assertTrue(fire(p, V, false), "scan");
		h.assertTrue(EraOneMk5Stealth.markCount(p) == 5, "the 5 nearest hostiles are marked, got " + EraOneMk5Stealth.markCount(p));
		h.assertTrue(EraOneMk5Stealth.marksSynced(TonyStark.state(p)) == 5, "the HUD count is synced");
		h.assertTrue(fire(p, Z, true), "Phantom Strike");
		EraOneMk5Stealth.finishPhantomForTests(p);
		for (int i = 0; i < 5; i++) {
			h.assertTrue(Math.abs(taken(mobs.get(i)) - 20f) < 0.01f, "marked #" + i + " took 20 (no ambush), got " + taken(mobs.get(i)) + " all " + mobs.stream().map(m -> taken(m) + "@" + m.position()).toList() + " p " + p.position());
		}
		h.assertTrue(taken(mobs.get(5)) == 0f && taken(mobs.get(6)) == 0f, "the two unmarked are untouched (max 5)");
		h.assertTrue(p.position().distanceTo(home) < 0.3, "back where it started, off by " + p.position().distanceTo(home));
		h.assertFalse(EraOneMk5Stealth.phantomRunning(p), "over");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ X

	@GameTest(template = EMPTY_STRUCTURE)
	public void shadowDashPassesThroughMobsAndKeepsCamo(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob zombie = mob(h, p, EntityType.VINDICATOR, 2.0, 0.0);
		Vec3 zAt = zombie.position();
		fire(p, X, true);
		h.assertTrue(fire(p, X, false), "dash");
		EraOneMk5Stealth.finishDashForTests(p);
		h.assertTrue(p.getX() > zombie.getX() + 0.5, "past the mob: p.x " + p.getX() + " mob " + zombie.getX());
		h.assertTrue(taken(zombie) == 0f && zombie.position().distanceTo(zAt) < 0.01, "the mob was not hit or pushed");
		h.assertTrue(EraOneMk5Stealth.camoHidden(p), "the dash keeps the camo");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void activeCamoDrainsNoticeRangeAndWhatBreaksIt(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob near = mob(h, p, EntityType.VINDICATOR, 1.5, 0.0);
		Mob far = mob(h, p, EntityType.VINDICATOR, 5.0, 0.0);
		far.setTarget(p);
		h.assertTrue(fire(p, X, true) && EraOneMk5Stealth.camoHidden(p) && p.hasEffect(MobEffects.INVISIBILITY), "camo on, invisible");
		h.assertTrue(EraOneMk5Stealth.camoSynced(TonyStark.state(p)), "the HUD flag is up");
		h.assertTrue(far.getTarget() == null, "the far mob dropped you");
		near.setTarget(p);
		far.setTarget(p);
		h.assertTrue(near.getTarget() == p && far.getTarget() == null, "only noticed within 2 blocks");
		float e0 = IronManEnergy.energy(p, "mark_v");
		EraOneMk5Stealth.tickForTests(p);
		h.assertTrue(Math.abs(e0 - IronManEnergy.energy(p, "mark_v") - 0.1f) < 0.02f, "2 energy a second = 0.1 a tick");
		EraOneMk5Stealth.damagedForTests(p, 3f);
		h.assertTrue(EraOneMk5Stealth.camoHidden(p), "a small hit keeps it");
		EraOneMk5Stealth.damagedForTests(p, EraOneMk5Moves.CAMO_BIG_HIT);
		h.assertTrue(EraOneMk5Stealth.camoBroken(p), "a big hit breaks it");
		cool(p);
		fire(p, X, true);
		h.assertFalse(EraOneMk5Stealth.camo(p), "toggled off");
		cool(p);
		fire(p, X, true);
		h.assertTrue(EraOneMk5Stealth.camoHidden(p), "on again");
		h.assertTrue(EraOneMk5Moves.cKeyForTests(p, EraOneMk5Moves.OVERLOAD_HOLD_TICKS), "overload");
		h.assertTrue(EraOneMk5Stealth.camoBroken(p), "Reactor Overload breaks it");
		IronManEnergy.setEnergy(p, "mark_v", 0.01f);
		EraOneMk5Stealth.tickForTests(p);
		h.assertTrue(!EraOneMk5Stealth.camo(p) && !EraOneMk5Stealth.camoSynced(TonyStark.state(p)), "running dry ends it");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ V

	@GameTest(template = EMPTY_STRUCTURE)
	public void signalJammerDropsTargetsAndFizzlesMobShots(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob zombie = mob(h, p, EntityType.VINDICATOR, 3.0, 0.0);
		Mob skeleton = mob(h, p, EntityType.SKELETON, 3.0, 2.0);
		zombie.setTarget(p);
		h.assertTrue(fire(p, V, true), "jammer");
		h.assertTrue(zombie.getTarget() == null, "the zombie inside lost its target");
		zombie.setTarget(p);
		h.assertTrue(zombie.getTarget() == null, "and cannot take one inside the field");
		Arrow arrow = new Arrow(EntityType.ARROW, h.getLevel());
		arrow.setOwner(skeleton);
		arrow.moveTo(skeleton.getX() - 1.0, skeleton.getY() + 1.5, skeleton.getZ());
		arrow.setDeltaMovement(-1.0, 0, 0);
		h.getLevel().addFreshEntity(arrow);
		EraOneMk5Stealth.tickJammersForTests(h.getLevel().getServer());
		h.assertTrue(arrow.isRemoved(), "a mob's arrow inside the field fizzles");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ C

	@GameTest(template = EMPTY_STRUCTURE)
	public void smokePelletHidesAndHoldCOverloads(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob zombie = mob(h, p, EntityType.VINDICATOR, 2.0, 0.0);
		zombie.setTarget(p);
		h.assertTrue(fire(p, C, false) || EraOneMk1Smoke.active(p), "the pellet goes off on a tap");
		h.assertTrue(EraOneMk1Smoke.active(p), "a smoke cloud is up");
		h.assertTrue(zombie.getTarget() == null, "the mob lost you in the smoke");
		zombie.setTarget(p);
		h.assertTrue(zombie.getTarget() == null, "and cannot take you inside it");
		h.assertTrue(!TonyStark.abilityReady(p, "mark_v", EraOneMk5Moves.SMOKE_ID), "the pellet's own cooldown");
		h.assertTrue(TonyStark.abilityReady(p, "mark_v", EraOneMk5Moves.OVERLOAD_ID), "the overload is not blocked by it");
		h.assertTrue(EraOneMk5Moves.cKeyForTests(p, EraOneMk5Moves.OVERLOAD_HOLD_TICKS), "hold C 1 s");
		h.assertTrue(EraOneMk12State.overloadArmed(p), "the next hit x2 is armed");
		h.assertTrue(!TonyStark.abilityReady(p, "mark_v", EraOneMk5Moves.OVERLOAD_ID), "its own cooldown");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ v0.17.7 (user): red 1 s Repulsor Blast, Shift+hold C picker

	@GameTest(template = EMPTY_STRUCTURE)
	public void repulsorBlastIsRedWithAOneSecondCooldown(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraOneMk5Moves.BLAST_COOLDOWN_TICKS == 20, "1 s cooldown");
		h.assertTrue(EraOneMk5Moves.BEAM_RED_REPULSOR == 22 && EraOneMk5Moves.BEAM_RED_REPULSOR != EraOneMk34Access.BEAM_REPULSOR,
				"its own (red) beam kind, not the shared blue-white repulsor");
		h.assertTrue(EraOneMk5Moves.TAKEDOWN_DAMAGE == 15f && EraOneMk5Moves.DART_DAMAGE == 8f && EraOneMk5Moves.DARTS_COOLDOWN_TICKS == 160,
				"Takedown 15, darts 8 each (their 8 s cooldown unchanged)");
		Mob v = mob(h, p, EntityType.VINDICATOR, 3.0, 0.0);
		v.setTarget(p);
		lookAt(p, v);
		h.assertTrue(fire(p, R, true), "Repulsor Blast");
		int left = TonyStark.abilityCooldownRemaining(p, "mark_v", EraOneMk5Moves.BLAST_ID);
		h.assertTrue(left > 0 && left <= 20, "on cooldown for at most 1 s, got " + left);
		h.assertFalse(fire(p, R, true), "not again straight away");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shiftCOnTheMkVNeverStartsTheEject(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraOneMk5Cloak.ownsShiftC("mark_v") && !EraOneMk5Cloak.ownsShiftC("mark_iii") && !EraOneMk5Cloak.ownsShiftC("mark_4"),
				"only the Mk V's Shift+C is the picker");
		h.assertTrue(EraOneAttache.folds("mark_v"), "its Suitcase is the attache fold");
		p.setShiftKeyDown(true);
		IronManEraOne.ejectKey(p, IronManSuits.MARK_V, true);
		h.assertFalse(EraOneEject.holding(p), "no eject hold on the Mk V");
		IronManEraOne.ejectKey(p, IronManSuits.MARK_V, false);
		p.setShiftKeyDown(false);
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cloakHidesTheSuitButKeepsItOnAndDecloaksByHand(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertFalse(EraOneMk5Cloak.cloaked(p), "not cloaked to start");
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "Cloak picked");
		h.assertTrue(EraOneMk5Cloak.cloaked(p) && p.getAttachedOrElse(ModAttachments.IRON_MAN_MK5_CLOAKED, false), "cloaked (synced flag)");
		h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_v"), "the suit is still worn (it still protects)");
		h.assertTrue(EraOneMk5Cloak.taken(p) == 0f, "nothing taken yet");
		h.assertFalse(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "not twice");
		h.assertTrue(fire(p, V, false), "the keys still work while cloaked");
		h.assertTrue(EraOneMk5Cloak.cloaked(p), "and using them keeps the cloak");
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.DECLOAK), "Shift+hold C again: decloak");
		h.assertFalse(EraOneMk5Cloak.cloaked(p), "decloaked");
		h.assertTrue(TonyStark.abilityReady(p, "mark_v", EraOneMk5Cloak.CLOAK_ID), "no wait after decloaking by hand");
		h.assertFalse(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.DECLOAK), "nothing to decloak");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cloakFailsAtTwentyDamageTaken(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraOneMk5Cloak.BREAK_DAMAGE == 20f, "breaks at 20 damage");
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "cloaked");
		EraOneMk5Cloak.damagedForTests(p, 8f);
		EraOneMk5Cloak.damagedForTests(p, 11f);
		h.assertTrue(EraOneMk5Cloak.cloaked(p) && Math.abs(EraOneMk5Cloak.taken(p) - 19f) < 1e-4f, "19 taken: still cloaked");
		EraOneMk5Cloak.damagedForTests(p, 1f);
		h.assertFalse(EraOneMk5Cloak.cloaked(p), "the 20th point of damage reveals the suit");
		h.assertTrue(EraOneMk5Cloak.taken(p) == 0f, "the count resets");
		h.assertTrue(IronManArmor.wearingFullSuit(p, "mark_v"), "the suit is still on");
		int wait = TonyStark.abilityCooldownRemaining(p, "mark_v", EraOneMk5Cloak.CLOAK_ID);
		h.assertTrue(wait > 0 && wait <= EraOneMk5Cloak.RECLOAK_COOLDOWN_TICKS, "it can't go straight back up, got " + wait);
		h.assertFalse(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "recharging");
		// one big hit does it too
		cool(p);
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "cloaked again");
		EraOneMk5Cloak.damagedForTests(p, 25f);
		h.assertFalse(EraOneMk5Cloak.cloaked(p), "a single 25 hit reveals it");
		leave(h, p);
		h.succeed();
	}

	/** The real incoming-hit hook counts each hit's FULL size (the suit soaks 15% of it, and the soaked share still counts). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void cloakCountsFullHitsThroughTheDamageHook(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "cloaked");
		for (int i = 0; i < 2; i++) {
			p.invulnerableTime = 0;
			com.projecthero.mod.ironman.IronManDamage.onAllowDamage(p, p.damageSources().generic(), 7f);
		}
		h.assertTrue(EraOneMk5Cloak.cloaked(p) && Math.abs(EraOneMk5Cloak.taken(p) - 14f) < 1e-3f,
				"two hits of 7 count 14 (not the 85% that lands), got " + EraOneMk5Cloak.taken(p));
		p.invulnerableTime = 15;
		EraOneMk5Cloak.onIncoming(p, p.damageSources().generic(), 7f);
		h.assertTrue(Math.abs(EraOneMk5Cloak.taken(p) - 14f) < 1e-3f, "a hit inside the hurt cooldown is not counted");
		p.invulnerableTime = 0;
		com.projecthero.mod.ironman.IronManDamage.onAllowDamage(p, p.damageSources().generic(), 7f);
		h.assertFalse(EraOneMk5Cloak.cloaked(p), "the third hit (21) reveals the suit");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cloakEndsWhenTheMkVComesOff(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "cloaked");
		p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		EraOneMk5Cloak.tickForTests(p);
		h.assertFalse(EraOneMk5Cloak.cloaked(p), "no Mk V chest: no cloak");
		h.assertFalse(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "and it can't go up without the suit");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
	public void suitcaseFoldsTheMkVIntoTheAttacheCase(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK), "cloaked first");
		h.assertTrue(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.SUITCASE), "Suitcase picked");
		h.assertFalse(EraOneMk5Cloak.cloaked(p), "folding drops the cloak");
		h.assertTrue(EraOneAttache.foldAnimating(p), "the Mk III's fold animation runs");
		h.assertFalse(EraOneMk5Cloak.choose(p, EraOneMk5Cloak.SUITCASE) || EraOneMk5Cloak.choose(p, EraOneMk5Cloak.CLOAK),
				"nothing else while it folds");
		h.runAfterDelay(EraOneAttache.FOLD_TICKS + 6, () -> {
			h.assertFalse(EraOneAttache.foldAnimating(p) || IronManArmor.wearingAnyIronMan(p), "folded away");
			ItemStack c = p.getMainHandItem();
			h.assertTrue(c.is(IronManItems.STARK_ATTACHE) && SuitcaseContents.nonEmpty(c).size() == 4, "the case, all four pieces in it");
			h.assertTrue("mark_v".equals(EraOneAttache.suitId(c)) && p.getUUID().equals(EraOneAttache.owner(c)), "a Mk V case, yours");
			leave(h, p);
			h.succeed();
		});
	}
}
