package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves;
import com.projecthero.mod.ironman.ability.era1.SentryShiftC;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.PortableDeploy;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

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
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "Give the Mark 8 and Mark 9 Sentry Mode"): Shift + hold C on the Mk VIII Space ({@code mark_vii}) and the Mk IX
 * Inferno ({@code mark_9}) steps the wearer out into the Mk VII's three-mode sentry ({@link SentryShiftC},
 * {@code EraOneMk7Moves.MODE_SENTRY_SUITS}) -- powered, Stay / Defense / Follow, the unsuited C / Sneak+C controls -- with each
 * suit's own guns (Mk VIII: Repulsor Blast + Solar Lance shots, Mk IX: Fire Blast). Plain C keeps its own move.
 */
public class IronManSentryMk89GameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
			ArmorItem.Type.BOOTS };
	private static final float HP = 200f;
	private static final String MK8 = EraTwoMk8Moves.SUIT, MK9 = "mark_9";

	private static ServerPlayer tony(GameTestHelper h, String suit) {
		h.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		TonyStark.grant(p);
		p.getInventory().clearContent();
		BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
		p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		p.setYRot(0f);
		p.setOnGround(true);
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit) * 0.7f);
		IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit) * 0.6f);
		return p;
	}

	private static Mob mob(GameTestHelper h, IronManSentryEntity s, double dx, double dz) {
		Mob z = EntityType.ZOMBIE.create(h.getLevel());
		z.moveTo(s.getX() + dx, s.getY(), s.getZ() + dz, 0f, 0f);
		z.setNoAi(true);
		z.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		z.setHealth(HP);
		h.getLevel().addFreshEntity(z);
		return z;
	}

	private static IronManSentryEntity sentry(GameTestHelper h, ServerPlayer p) {
		List<IronManSentryEntity> found = h.getLevel().getEntities(IronManEntityTypes.SENTRY, p.getBoundingBox().inflate(20),
				s -> p.getUUID().equals(s.ownerId()));
		h.assertTrue(found.size() == 1, "exactly one sentry (" + found.size() + ")");
		return found.get(0);
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	/** The shared part: the hold, the powered three-mode sentry with the suit's integrity / energy, Stay / Follow / Defense, unsuited C. */
	private static IronManSentryEntity stepOut(GameTestHelper h, ServerPlayer p, String suit) {
		h.assertTrue(EraOneMk7Moves.ownsShiftC(suit) && SentryShiftC.owns(suit), suit + ": Shift+C is Sentry Mode");
		h.assertFalse(PortableDeploy.foldsOnShiftC(suit), suit + ": no portable fold any more");
		h.assertTrue(EraOneMk7Moves.MODE_SENTRY_SUITS.contains(suit), suit + ": the three-mode sentry");
		// plain C (no Shift) never steps out (it is the suit's own C move)
		AbilityRouter.handleInput(p, AbilitySlot.SLOT_6.number(), true);
		AbilityRouter.handleInput(p, AbilitySlot.SLOT_6.number(), false);
		h.assertTrue(IronManArmor.wearingFullSuit(p, suit), suit + ": plain C keeps the suit on");
		float integ = IronManEnergy.integrity(p, suit), energy = IronManEnergy.energy(p, suit);
		p.setShiftKeyDown(true);
		h.assertFalse(SentryShiftC.holdForTests(p, SentryShiftC.HOLD_TICKS - 2), suit + ": let go early: nothing");
		h.assertTrue(IronManArmor.wearingFullSuit(p, suit), suit + ": still suited");
		// through the real key path: the press starts the hold, the tick after the hold steps out
		AbilityRouter.handleInput(p, AbilitySlot.SLOT_6.number(), true);
		h.assertTrue(EraOneMk7Moves.holdingShiftC(p), suit + ": holding toward Sentry Mode");
		h.assertTrue(SentryShiftC.tick(p, p.level().getGameTime() + SentryShiftC.HOLD_TICKS), suit + ": Shift + hold C (0.5 s): Sentry Mode");
		AbilityRouter.handleInput(p, AbilitySlot.SLOT_6.number(), false);
		p.setShiftKeyDown(false);
		h.assertFalse(IronManArmor.wearingAnyIronMan(p), suit + ": stepped out");
		IronManSentryEntity s = sentry(h, p);
		h.assertTrue(s.modeSentry() && !s.centurion() && s.powered() && suit.equals(s.suitId()), suit + ": a powered three-mode sentry");
		h.assertTrue(Math.abs(s.integrity() - integ) < 0.5f, suit + ": integrity kept (" + integ + " -> " + s.integrity() + ")");
		h.assertTrue(Math.abs(s.reactorCharge() - energy) < 0.5f, suit + ": reactor charge kept (" + energy + " -> " + s.reactorCharge() + ")");
		s.finishEjectForTests();
		return s;
	}

	private static void modes(GameTestHelper h, ServerPlayer p, IronManSentryEntity s, String suit) {
		// the unsuited C cycles its mode
		int m0 = s.mode();
		h.assertTrue(EraOneMk7Moves.unsuitedC(p), suit + ": unsuited C reaches the sentry");
		h.assertTrue(s.mode() != m0, suit + ": and cycles its mode");
		// Follow follows
		s.setMode(IronManSentryEntity.FOLLOW);
		BlockPos away = h.absolutePos(new BlockPos(6, 2, 6));
		p.teleportTo(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
		double before = s.distanceTo(p);
		s.idleTicksForTests(60);
		h.assertTrue(s.distanceTo(p) < before - 1.0, suit + ": Follow follows (" + before + " -> " + s.distanceTo(p) + ")");
		// Defense targets whatever hurt its owner
		s.setMode(IronManSentryEntity.DEFENSIVE);
		Mob attacker = mob(h, s, -2, -1);
		p.setLastHurtByMob(attacker);
		s.idleTicksForTests(6);
		h.assertTrue(s.currentTarget() == attacker, suit + ": Defense targets the owner's attacker");
		attacker.discard();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void mkEightShiftHoldCSentryFiresRepulsorsAndSolarLance(GameTestHelper h) {
		ServerPlayer p = tony(h, MK8);
		IronManSentryEntity s = stepOut(h, p, MK8);
		h.assertTrue(s.mode() == IronManSentryEntity.REGULAR, "starts in Stay");
		Vec3 spot = s.position();
		Mob z = mob(h, s, 2, 2);
		s.idleTicksForTests(40);
		h.assertTrue(s.position().subtract(spot).horizontalDistance() < 0.3, "Stay holds position");
		h.assertTrue(s.shotsFired() + s.punches() > 0 && z.getHealth() < HP, "and shoots the hostile (" + z.getHealth() + ")");
		z.discard();
		// the guns, one by one
		Mob a = mob(h, s, 3, 0);
		EraTwoMk8Moves.sentryRepulsor(p, s.getEyePosition(), a);
		h.assertTrue(Math.abs((HP - a.getHealth()) - EraTwoMk8Moves.REPULSOR_DAMAGE) < 0.6f, "Repulsor Blast 16 (" + (HP - a.getHealth()) + ")");
		Mob b = mob(h, s, -3, 0);
		EraTwoMk8Moves.sunOverrideForTests(false);
		try {
			int hit = EraTwoMk8Moves.sentryLance(p, s, s.getEyePosition(), b);
			h.assertTrue(hit >= 1, "the Solar Lance shot hits");
			h.assertTrue(Math.abs((HP - b.getHealth()) - EraTwoMk8Moves.sentryLanceDamage(false)) < 0.6f,
					"Solar Lance shot 2 x 10 out of the sun (" + (HP - b.getHealth()) + ")");
			h.assertTrue(EraTwoMk8Moves.sentryLanceDamage(true) > EraTwoMk8Moves.sentryLanceDamage(false), "stronger in sunlight");
		} finally {
			EraTwoMk8Moves.sunOverrideForTests(null);
		}
		a.discard();
		b.discard();
		modes(h, p, s, MK8);
		s.discard();
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void mkNineShiftHoldCSentryFiresItsFireBlast(GameTestHelper h) {
		ServerPlayer p = tony(h, MK9);
		IronManSentryEntity s = stepOut(h, p, MK9);
		Vec3 spot = s.position();
		Mob z = mob(h, s, 2, 3);
		s.idleTicksForTests(40);
		h.assertTrue(s.position().subtract(spot).horizontalDistance() < 0.3, "Stay holds position");
		h.assertTrue(s.shotsFired() + s.punches() > 0 && z.getHealth() < HP, "and shoots the hostile (" + z.getHealth() + ")");
		z.discard();
		Mob a = mob(h, s, 3, 0);
		Mob b = mob(h, s, 3, 1.2);
		EraTwoMk9Moves.sentryFireBlast(p, s.getEyePosition(), a);
		h.assertTrue(Math.abs((HP - a.getHealth()) - EraTwoMk9Moves.fireBlastDamage()) < 0.6f, "Fire Blast 18 (" + (HP - a.getHealth()) + ")");
		h.assertTrue(a.getRemainingFireTicks() > 0, "and sets it burning");
		h.assertTrue(b.getHealth() < HP && b.getRemainingFireTicks() > 0, "the splash burns what stands next to it");
		a.discard();
		b.discard();
		modes(h, p, s, MK9);
		s.discard();
		leave(h, p);
		h.succeed();
	}
}
