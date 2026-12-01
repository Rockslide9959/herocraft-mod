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
		// v0.17.7 (user) the unified kit: R / Shift+R, Z / Shift+Z and V / Shift+V are the shared IronManArmoury moves
		String[][] keys = { { "im7_repulsor", "im7_barrage" }, { com.projecthero.mod.ironman.ability.era1.ArmouryMelee.PULSE_FIST_ID, com.projecthero.mod.ironman.ability.era1.ArmouryMelee.SHOCKWAVE_ID },
				{ EraOneMk7Moves.DASH_ID, EraOneMk7Moves.CHAMELEON_ID }, { "im7_arm_rocket", "im7_unibeam" }, { "im7_weapon", "im7_wheel" } };
		for (int slot = 1; slot <= 5; slot++) {
			h.assertTrue(keys[slot - 1][0].equals(IronManComicKit.move(SUIT, slot, false).id()), "tap " + slot);
			h.assertTrue(keys[slot - 1][1].equals(IronManComicKit.move(SUIT, slot, true).id()), "shift " + slot);
		}
		IronManComicKit.Move c = IronManComicKit.kit(SUIT).key(C).tap();
		h.assertTrue(EraOneMk7Moves.SENTRY_ID.equals(c.id()) && c.input() == IronManComicKit.Input.HOLD && IronManComicKit.kit(SUIT).key(C).shift() == null,
				"C = tap Energy Redirect / hold Overload (Shift + hold C = Sentry Mode, outside the kit)");
		// the user's numbers
		var spec = com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(SUIT);
		h.assertTrue(spec.repulsor() == 17f && spec.repulsorCooldown() == 15, "Repulsor Blast 17, 0.75 s");
		h.assertTrue(EraOneMk7Moves.DASH_DAMAGE == 22f && EraOneMk7Moves.ABSORB_MAX == 50f && EraOneMk7Moves.MELEE == 9f, "the table");
		h.assertTrue(IronManSuits.MARK_6.strengthBonus() == 9f, "melee 9");
		// above the Mk VI
		h.assertTrue(spec.repulsor() > com.projecthero.mod.ironman.ability.era1.ArmourySpec.of("mark_2").repulsor(), "hits harder than the Mk VI");
		// about 1.5x the Mk III's costs
		h.assertTrue(spec.repulsorEnergy() >= com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(EraOneMk3Moves.SUIT).repulsorEnergy() * 1.5f - 0.01f, "Repulsor costs 1.5x the Mk III's");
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
		fire(p, R, false); // the unified kit's Repulsor checks and pays its own (the router reports false)
		h.assertTrue(near(taken(v), 17f), "17 landed: " + taken(v));
		h.assertTrue(near(IronManEnergy.energy(p, SUIT), e0 - com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(SUIT).repulsorEnergy()), "paid 12");
		leave(h, p);
		v.discard();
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
		fire(p, C, false); // v0.17.7 (user) the unified kit: a C tap is the Energy Redirect (C checks and pays its own)
		h.assertTrue(near(taken(v), 50f), "fires the whole bar: " + taken(v));
		h.assertTrue(EraOneMk7Moves.absorb(p) == 0f, "and empties it");
		cool(p);
		fire(p, C, false);
		h.assertTrue(near(taken(v), 50f), "refused on an empty bar: " + taken(v));
		leave(h, p);
		v.discard();
		h.succeed();
	}

	// ------------------------------------------------------------------ V / Shift+V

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
		h.assertFalse(EraOneMk7Moves.cKeyForTests(p, 2), "C tap: not the overload");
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
