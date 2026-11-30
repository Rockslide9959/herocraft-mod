package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicRouter;
import com.projecthero.mod.ironman.ability.era1.EraOneMk3Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) the Mk VII Silver Centurion's own moveset ({@code era1.EraOneMk7Moves}): the kit numbers (above the Mk VI,
 * costs about 1.5x the Mk III, a heavier flight drain), Repulsor Blast 17, the Pulse Bolt's distance scaling, the Tri-Beam's 22 a
 * damage tick + BeamClash report, Energy Absorption filling the Absorb bar and the Energy Redirect firing it, the weapon module cycle /
 * deploy / swap, the Energy Shield's frontal block, Radar Stealth, and the sentry's Stay / Follow / Defense.
 */
public class IronManCenturionGameTests implements FabricGameTest {
	private static final String SUIT = EraOneMk7Moves.SUIT;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final int R = 1, G = 2, X = 3, Z = 4, V = 5, C = 6;
	private static final float HP = 200f;

	private static void floor(GameTestHelper h) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
	}

	private static ServerPlayer tony(GameTestHelper h) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		floor(h);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(SUIT, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, SUIT);
		IronManEnergy.setIntegrity(p, SUIT, IronManEnergy.maxIntegrity(SUIT));
		IronManEnergy.setEnergy(p, SUIT, IronManSuits.MARK_6.energyCapacity());
		BlockPos at = h.absolutePos(new BlockPos(1, 2, 4));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setYRot(-90f); // facing +x
		p.setXRot(0f);
		EraOneMk7Moves.resetForTests(p);
		return p;
	}

	private static boolean fire(ServerPlayer p, int slot, boolean shift) {
		return IronManComicRouter.fireForTests(p, IronManSuits.MARK_6, slot, shift);
	}

	/** Clears the Mk VII's move cooldowns (keeps the synced module / absorb flags). */
	private static void cool(ServerPlayer p) {
		TonyStarkState c = TonyStark.state(p).copy();
		c.abilityReadyAt.keySet().removeIf(k -> k.startsWith(SUIT + "/") && !k.endsWith(EraOneMk7Moves.ABSORB_KEY)
				&& !k.endsWith(EraOneMk7Moves.MODULE_KEY) && !k.endsWith(EraOneMk7Moves.MODULE_OUT_KEY));
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		EraOneMk7Moves.shutDownForTests(p);
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	private static <T extends Mob> T mob(GameTestHelper h, ServerPlayer p, EntityType<T> type, double dx, double dz) {
		T m = type.create(h.getLevel());
		m.moveTo(p.getX() + dx, p.getY(), p.getZ() + dz, 90f, 0f);
		m.setNoAi(true);
		m.setPersistenceRequired();
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		m.setHealth(HP);
		h.getLevel().addFreshEntity(m);
		return m;
	}

	private static float taken(Mob m) {
		return HP - m.getHealth();
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.05f;
	}

	// ------------------------------------------------------------------ the kit

	@GameTest(template = EMPTY_STRUCTURE)
	public void kitNumbersBeatTheMkSixAndCostMoreThanTheMkThree(GameTestHelper h) {
		String[][] keys = { { EraOneMk7Moves.REPULSOR_ID, EraOneMk7Moves.PULSE_ID }, { EraOneMk7Moves.TRI_BEAM_ID, EraOneMk7Moves.REDIRECT_ID },
				{ EraOneMk7Moves.DASH_ID, EraOneMk7Moves.CHAMELEON_ID }, { EraOneMk7Moves.PRESSOR_ID, EraOneMk7Moves.BARRAGE_ID },
				{ EraOneMk7Moves.MODULE_ID, EraOneMk7Moves.CYCLE_ID } };
		for (int slot = 1; slot <= 5; slot++) {
			h.assertTrue(keys[slot - 1][0].equals(IronManComicKit.move(SUIT, slot, false).id()), "tap " + slot);
			h.assertTrue(keys[slot - 1][1].equals(IronManComicKit.move(SUIT, slot, true).id()), "shift " + slot);
		}
		IronManComicKit.Move c = IronManComicKit.kit(SUIT).key(C).tap();
		h.assertTrue(EraOneMk7Moves.SENTRY_ID.equals(c.id()) && c.input() == IronManComicKit.Input.HOLD && IronManComicKit.kit(SUIT).key(C).shift() == null,
				"C = hold Overload (Shift + hold C = Sentry Mode, outside the kit)");
		// the user's numbers
		h.assertTrue(IronManComicKit.byId(EraOneMk7Moves.REPULSOR_ID).damage() == 17f
				&& IronManComicKit.byId(EraOneMk7Moves.REPULSOR_ID).cooldownTicks() == 15, "Repulsor Blast 17, 0.75 s");
		h.assertTrue(EraOneMk7Moves.PULSE_MAX_RANGE == 50.0 && EraOneMk7Moves.PULSE_FULL_DISTANCE == 50.0, "Pulse Bolt range 50, 10 -> 28 over 50");
		h.assertTrue(EraOneMk7Moves.TRI_BEAM_DAMAGE == 22f && EraOneMk7Moves.PRESSOR_DAMAGE == 15f && EraOneMk7Moves.DASH_DAMAGE == 22f
				&& EraOneMk7Moves.ABSORB_MAX == 50f && EraOneMk7Moves.BASH_DAMAGE == 16f && EraOneMk7Moves.MELEE == 9f, "the table");
		h.assertTrue(IronManSuits.MARK_6.strengthBonus() == 9f, "melee 9");
		// above the Mk VI (Repulsor 14 / Laser Slice 18 / Overcharge 40)
		h.assertTrue(EraOneMk7Moves.REPULSOR_DAMAGE > 14f && EraOneMk7Moves.TRI_BEAM_DAMAGE > 18f && EraOneMk7Moves.ABSORB_MAX > 40f,
				"hits harder than the Mk VI");
		// about 1.5x the Mk III's costs
		h.assertTrue(EraOneMk7Moves.REPULSOR_ENERGY >= EraOneMk3Moves.REPULSOR_ENERGY * 1.5f - 0.01f, "Repulsor costs 1.5x the Mk III's");
		h.assertTrue(EraOneMk7Moves.OVERLOAD_ENERGY >= EraOneMk3Moves.OVERLOAD_ENERGY * 1.5f - 0.01f, "Overload costs 1.5x");
		h.assertTrue(EraOneMk7Moves.DASH_ENERGY > EraOneMk3Moves.JET_BOOST_ENERGY * 1.5f, "the dash costs more than 1.5x the Jet Boost");
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void flightIsFasterAndDrainsMoreThanTheMkThree(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(IronManSuits.MARK_6.flightNormalBps() == 15.0 && IronManSuits.MARK_6.flightSprintBps() == 32.0, "flies 15 / 32");
		float cruise = EraOneMk7Moves.flightDrainPerSecond(p, IronManEnergy.ERA_ONE_FLIGHT_PER_SECOND);
		float sprint = EraOneMk7Moves.flightDrainPerSecond(p, IronManEnergy.ERA_ONE_SPRINT_FLIGHT_PER_SECOND);
		h.assertTrue(near(cruise, 3f) && cruise > IronManEnergy.ERA_ONE_FLIGHT_PER_SECOND, "cruise drains 3/s (Mk III 2): " + cruise);
		h.assertTrue(near(sprint, 6f) && sprint > IronManEnergy.ERA_ONE_SPRINT_FLIGHT_PER_SECOND, "sprint drains 6/s (Mk III 4): " + sprint);
		h.assertTrue(EraOneMk7Moves.AFTERBURNER_DRAIN_PER_SECOND > sprint && EraOneMk7Moves.AFTERBURNER_BPS == 50.0, "the Afterburner: 50, 10/s");
		h.assertFalse(EraOneMk7Moves.afterburning(p), "no Afterburner on the ground");
		h.assertTrue(com.projecthero.mod.ironman.IronManSprintBoost.speedFor(SUIT) == 50.0, "the Afterburner is the shared sprint boost at 50");
		com.projecthero.mod.ironman.IronManSprintBoost.request(p);
		h.assertFalse(EraOneMk7Moves.afterburnerOn(TonyStark.state(p)), "refused without sprint flight");
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ R

	@GameTest(template = EMPTY_STRUCTURE)
	public void repulsorBlastHitsForSeventeen(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 4, 0);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, v.position().add(0, 1.0, 0));
		float e0 = IronManEnergy.energy(p, SUIT);
		h.assertTrue(fire(p, R, false), "R fires");
		h.assertTrue(near(taken(v), 17f), "17 landed: " + taken(v));
		h.assertTrue(near(IronManEnergy.energy(p, SUIT), e0 - EraOneMk7Moves.REPULSOR_ENERGY), "paid 12");
		leave(h, p);
		v.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void pulseBoltGrowsWithDistance(GameTestHelper h) {
		h.assertTrue(near(EraOneMk7Moves.pulseDamage(0), 10f) && near(EraOneMk7Moves.pulseDamage(50), 28f)
				&& near(EraOneMk7Moves.pulseDamage(25), 19f) && near(EraOneMk7Moves.pulseDamage(100), 28f), "10 -> 28 over 50 blocks, capped");
		ServerPlayer p = tony(h);
		Mob close = mob(h, p, EntityType.VINDICATOR, 3, 0);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, close.position().add(0, 1.0, 0));
		h.assertTrue(fire(p, R, true), "Shift+R: Pulse Bolt");
		h.assertTrue(EraOneMk7Moves.boltsInFlight(p) == 1, "a slow bolt in flight (not a hitscan)");
		h.assertTrue(taken(close) == 0f, "nothing yet");
		EraOneMk7Moves.tickBoltsForTests(h.getLevel().getServer(), 10);
		float near3 = taken(close);
		h.assertTrue(near3 >= 10f && near3 < 13f, "about 10 at 3 blocks: " + near3);
		// a bolt that has already flown 25 blocks (the cage is 8 wide)
		Mob far = mob(h, p, EntityType.VINDICATOR, 3, 2);
		Vec3 from = far.position().add(-1.5, 1.0, 0);
		EraOneMk7Moves.launchBoltForTests(p, from, new Vec3(1, 0, 0), 1f, 25.0);
		EraOneMk7Moves.tickBoltsForTests(h.getLevel().getServer(), 5);
		h.assertTrue(taken(far) > 18.5f && taken(far) < 21.5f, "about 19.5 after 26.5 blocks of the 50: " + taken(far));
		// the barrage's bolts at 60%
		Mob b = mob(h, p, EntityType.VINDICATOR, 3, -2);
		EraOneMk7Moves.launchBoltForTests(p, b.position().add(-1.5, 1.0, 0), new Vec3(1, 0, 0), EraOneMk7Moves.BARRAGE_SCALE, 49.0);
		EraOneMk7Moves.tickBoltsForTests(h.getLevel().getServer(), 5);
		h.assertTrue(near(taken(b), 28f * 0.6f), "a barrage bolt is 60%: " + taken(b));
		leave(h, p);
		close.discard();
		far.discard();
		b.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void pulseBoltHomesGentlyTowardItsTarget(GameTestHelper h) {
		// the turn itself: capped per tick, keeps the speed, snaps on once inside the cap
		Vec3 v = new Vec3(1, 0, 0);
		Vec3 t1 = EraOneMk7Moves.turnToward(v, new Vec3(0, 0, 1), EraOneMk7Moves.PULSE_TURN_DEG);
		double turned = Math.toDegrees(Math.acos(t1.normalize().dot(v)));
		h.assertTrue(Math.abs(turned - EraOneMk7Moves.PULSE_TURN_DEG) < 0.05 && Math.abs(t1.length() - 1.0) < 1.0e-6,
				"turns at most " + EraOneMk7Moves.PULSE_TURN_DEG + " degrees a tick, same speed: " + turned);
		Vec3 t2 = EraOneMk7Moves.turnToward(v, new Vec3(1, 0, 0.02), EraOneMk7Moves.PULSE_TURN_DEG);
		h.assertTrue(t2.normalize().distanceTo(new Vec3(1, 0, 0.02).normalize()) < 1.0e-6, "a small error is closed at once");
		// a live bolt fired 10 degrees off a vindicator 5.5 blocks away bends toward it, a little each tick
		ServerPlayer p = tony(h);
		Mob target = mob(h, p, EntityType.VINDICATOR, 5.5, 0);
		Vec3 from = p.getEyePosition();
		Vec3 toTarget = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(from).normalize();
		Vec3 off = Vec3.directionFromRotation(0f, -90f + 10f); // 10 degrees round from +x
		EraOneMk7Moves.launchHomingBoltForTests(p, from, off, target);
		double before = Math.toDegrees(Math.acos(Math.min(1.0, EraOneMk7Moves.boltHeadingForTests(p).dot(toTarget))));
		EraOneMk7Moves.tickBoltsForTests(h.getLevel().getServer(), 1);
		Vec3 head = EraOneMk7Moves.boltHeadingForTests(p);
		h.assertTrue(head != null, "still flying after a step");
		double after = Math.toDegrees(Math.acos(Math.min(1.0, head.dot(toTarget))));
		h.assertTrue(after < before - 1.0 && after > before - EraOneMk7Moves.PULSE_TURN_DEG - 1.5,
				"it turned toward the target by about the turn rate: " + before + " -> " + after);
		EraOneMk7Moves.tickBoltsForTests(h.getLevel().getServer(), 20);
		h.assertTrue(taken(target) > 0f, "and curved onto it: " + taken(target));
		// the same shot with no target flies straight
		EraOneMk7Moves.launchBoltForTests(p, from.add(0, 2, 0), off, 1f, 0.0);
		EraOneMk7Moves.tickBoltsForTests(h.getLevel().getServer(), 1);
		Vec3 straight = EraOneMk7Moves.boltHeadingForTests(p);
		h.assertTrue(straight != null && straight.distanceTo(off.normalize()) < 1.0e-6, "no target: straight");
		leave(h, p);
		target.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void mk7HasNoBackpackFold(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertFalse(com.projecthero.mod.ironman.suit.PortableDeploy.foldsOnShiftC(SUIT), "no Shift+C fold on the Mk VII");
		p.setShiftKeyDown(true);
		com.projecthero.mod.ironman.suit.PortableDeploy.foldKey(p, IronManSuits.MARK_6, true);
		h.assertFalse(com.projecthero.mod.ironman.suit.PortableDeploy.holdingFold(p), "Shift+C never starts the backpack fold hold");
		h.assertFalse(com.projecthero.mod.ironman.suit.PortableDeploy.foldsOnShiftC("mark_vii"), "v0.17.7: the Mk VIII thruster pack is gone too (Sentry Mode)");
		p.setShiftKeyDown(false);
		leave(h, p);
		h.succeed();
	}

	// ------------------------------------------------------------------ G

	@GameTest(template = EMPTY_STRUCTURE)
	public void triBeamHitsTwentyTwoATickAndReportsTheClash(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob v = mob(h, p, EntityType.VINDICATOR, 4, 0);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, v.position().add(0, 1.0, 0));
		float e0 = IronManEnergy.energy(p, SUIT);
		h.assertTrue(EraOneMk7Moves.triBeamForTests(p, 11), "G held 11 ticks");
		h.assertTrue(near(taken(v), 44f), "two damage ticks of 22: " + taken(v));
		float spent = e0 - IronManEnergy.energy(p, SUIT);
		h.assertTrue(Math.abs(spent - (EraOneMk7Moves.TRI_BEAM_ENERGY + EraOneMk7Moves.TRI_BEAM_ENERGY_PER_SECOND * 11f / 20f)) < 0.2f,
				"15 up front + 30 a second: " + spent);
		h.assertTrue(com.projecthero.mod.beamclash.BeamClash.reportedWithin(p, 2), "reported to BeamClash while live");
		h.assertFalse(TonyStark.abilityReady(p, SUIT, EraOneMk7Moves.TRI_BEAM_ID), "the cooldown starts on the release");
		leave(h, p);
		v.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void energyAbsorptionFillsTheBarAndRedirectFiresIt(GameTestHelper h) {
		ServerPlayer p = tony(h);
		float f = EraOneMk7Moves.incomingFactor(p, IronManSuits.MARK_6, p.damageSources().inFire(), 40f);
		h.assertTrue(near(f, 0.5f), "fire is halved: " + f);
		h.assertTrue(near(EraOneMk7Moves.absorb(p), 20f), "the blocked 20 filled the bar: " + EraOneMk7Moves.absorb(p));
		h.assertTrue(near(EraOneMk7Moves.absorbSynced(TonyStark.state(p)), 20f), "synced for the HUD");
		Mob z = mob(h, p, EntityType.ZOMBIE, 2, 0);
		float plain = EraOneMk7Moves.incomingFactor(p, IronManSuits.MARK_6, p.damageSources().mobAttack(z), 10f);
		h.assertTrue(plain == 1f && near(EraOneMk7Moves.absorb(p), 20f), "a punch is not energy");
		EraOneMk7Moves.incomingFactor(p, IronManSuits.MARK_6, p.damageSources().lightningBolt(), 200f);
		h.assertTrue(near(EraOneMk7Moves.absorb(p), EraOneMk7Moves.ABSORB_MAX), "capped at 50");
		z.discard();
		Mob v = mob(h, p, EntityType.VINDICATOR, 4, 0);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, v.position().add(0, 1.0, 0));
		h.assertTrue(fire(p, G, true), "Shift+G: Energy Redirect");
		h.assertTrue(near(taken(v), 50f), "fires the whole bar: " + taken(v));
		h.assertTrue(EraOneMk7Moves.absorb(p) == 0f, "and empties it");
		cool(p);
		h.assertFalse(fire(p, G, true), "refused on an empty bar");
		leave(h, p);
		v.discard();
		h.succeed();
	}

	// ------------------------------------------------------------------ V / Shift+V

	@GameTest(template = EMPTY_STRUCTURE)
	public void moduleCyclesDeploysAndSwaps(GameTestHelper h) {
		ServerPlayer p = tony(h);
		h.assertTrue(EraOneMk7Moves.module(p) == EraOneMk7Moves.MODULE_BLADES, "Blades first");
		h.assertTrue(fire(p, V, true), "Shift+V cycles");
		h.assertTrue(EraOneMk7Moves.module(p) == EraOneMk7Moves.MODULE_SHIELD
				&& EraOneMk7Moves.moduleSynced(TonyStark.state(p)) == EraOneMk7Moves.MODULE_SHIELD, "-> Energy Shield (synced)");
		cool(p);
		fire(p, V, true);
		h.assertTrue(EraOneMk7Moves.module(p) == EraOneMk7Moves.MODULE_TRACTOR, "-> Tractor Beam");
		cool(p);
		fire(p, V, true);
		h.assertTrue(EraOneMk7Moves.module(p) == EraOneMk7Moves.MODULE_BLADES, "-> Blades again");
		// deploy, then swap while out
		h.assertTrue(fire(p, V, false), "V deploys");
		h.assertTrue(EraOneMk7Moves.moduleOut(p) && com.projecthero.mod.ironman.IronManBlade.active(p), "the blades are out");
		cool(p);
		fire(p, V, true);
		h.assertTrue(EraOneMk7Moves.moduleOut(p) && EraOneMk7Moves.module(p) == EraOneMk7Moves.MODULE_SHIELD
				&& !com.projecthero.mod.ironman.IronManBlade.active(p), "a deployed module swaps in place (blades in, shield out)");
		h.assertTrue(EraOneMk7Moves.moduleOutSynced(TonyStark.state(p)), "out flag synced for the HUD");
		cool(p);
		fire(p, V, false);
		h.assertFalse(EraOneMk7Moves.moduleOut(p), "V again stows it");
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void raisedShieldBlocksFrontalHitsAndFillsTheBar(GameTestHelper h) {
		ServerPlayer p = tony(h);
		fire(p, V, true); // -> Energy Shield
		cool(p);
		fire(p, V, false); // deploy
		EraOneMk7Moves.raiseShieldForTests(p, true);
		h.assertTrue(EraOneMk7Moves.blocking(p), "raised");
		Mob front = mob(h, p, EntityType.ZOMBIE, 2, 0);
		float f = EraOneMk7Moves.incomingFactor(p, IronManSuits.MARK_6, p.damageSources().mobAttack(front), 10f);
		h.assertTrue(near(f, 0.2f), "80% of a frontal hit blocked: " + f);
		h.assertTrue(near(EraOneMk7Moves.absorb(p), 8f), "the blocked 8 fills the Absorb bar: " + EraOneMk7Moves.absorb(p));
		Mob back = mob(h, p, EntityType.ZOMBIE, -2, 0);
		float fb = EraOneMk7Moves.incomingFactor(p, IronManSuits.MARK_6, p.damageSources().mobAttack(back), 10f);
		h.assertTrue(fb == 1f, "nothing from behind: " + fb);
		EraOneMk7Moves.raiseShieldForTests(p, false);
		h.assertTrue(EraOneMk7Moves.incomingFactor(p, IronManSuits.MARK_6, p.damageSources().mobAttack(front), 10f) == 1f, "lowered: no block");
		leave(h, p);
		front.discard();
		back.discard();
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void radarStealthHidesFromFarHostiles(GameTestHelper h) {
		ServerPlayer p = tony(h);
		Mob close = mob(h, p, EntityType.ZOMBIE, 4, 0);
		Mob far = mob(h, p, EntityType.ZOMBIE, 20, 0);
		h.assertFalse(EraOneMk7Moves.radarHides(close, p), "a zombie 4 blocks away still sees you");
		h.assertTrue(EraOneMk7Moves.radarHides(far, p), "one 20 blocks away cannot");
		far.setTarget(p);
		h.assertTrue(far.getTarget() == null, "the setTarget hook refuses it");
		leave(h, p);
		close.discard();
		far.discard();
		h.succeed();
	}

	// ------------------------------------------------------------------ the sentry

	private static IronManSentryEntity sentry(GameTestHelper h, ServerPlayer p) {
		List<IronManSentryEntity> found = h.getLevel().getEntities(IronManEntityTypes.SENTRY,
				new AABB(p.position(), p.position()).inflate(40), s -> p.getUUID().equals(s.ownerId()));
		h.assertTrue(found.size() == 1, "exactly one sentry (" + found.size() + ")");
		return found.get(0);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void sentryStayFollowAndDefense(GameTestHelper h) {
		ServerPlayer p = tony(h);
		BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		h.assertFalse(EraOneMk7Moves.cKeyForTests(p, 2), "C tap: nothing now");
		h.assertTrue(EraOneMk7Moves.wearing(p), "still suited after a tap");
		p.setShiftKeyDown(true);
		h.assertFalse(EraOneMk7Moves.shiftCHoldForTests(p, EraOneMk7Moves.SENTRY_HOLD_TICKS - 2), "Shift+C let go early: nothing");
		h.assertTrue(EraOneMk7Moves.shiftCHoldForTests(p, EraOneMk7Moves.SENTRY_HOLD_TICKS), "Shift + hold C (0.5 s): Sentry Mode");
		p.setShiftKeyDown(false);
		IronManSentryEntity s = sentry(h, p);
		h.assertTrue(s.centurion() && s.powered(), "a powered Centurion sentry");
		s.finishEjectForTests();
		h.assertTrue(s.mode() == IronManSentryEntity.REGULAR, "starts in Stay");
		// Stay: holds its spot and shoots a hostile in range
		Vec3 spot = s.position();
		Mob z = mob(h, p, EntityType.ZOMBIE, 3, 3);
		s.idleTicksForTests(40);
		h.assertTrue(s.position().subtract(spot).horizontalDistance() < 0.3, "Stay holds position");
		h.assertTrue(s.shotsFired() + s.punches() > 0 && z.getHealth() < HP, "and shoots the hostile (" + z.getHealth() + ")");
		z.discard();
		// Follow: comes after its owner
		s.setMode(IronManSentryEntity.FOLLOW);
		BlockPos away = h.absolutePos(new BlockPos(6, 2, 6));
		p.teleportTo(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
		double before = s.distanceTo(p);
		s.idleTicksForTests(60);
		h.assertTrue(s.distanceTo(p) < before - 1.0, "Follow follows (" + before + " -> " + s.distanceTo(p) + ")");
		// Defense: targets whatever hurt its owner
		s.setMode(IronManSentryEntity.DEFENSIVE);
		Mob attacker = mob(h, p, EntityType.ZOMBIE, -3, -1);
		p.setLastHurtByMob(attacker);
		s.idleTicksForTests(6);
		h.assertTrue(s.currentTarget() == attacker, "Defense targets the owner's attacker");
		Vec3 block = s.blockSpot(p, attacker);
		h.assertTrue(block.distanceTo(p.position()) < 1.8 && block.subtract(p.position()).dot(attacker.position().subtract(p.position())) > 0,
				"and its spot is between them");
		attacker.discard();
		s.discard();
		leave(h, p);
		h.succeed();
	}
}
