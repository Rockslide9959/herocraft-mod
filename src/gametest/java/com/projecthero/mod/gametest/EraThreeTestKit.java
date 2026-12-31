package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManItems;

import net.minecraft.core.BlockPos;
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

/** v0.18.11 Era III: what the Wraith, Starbound and Legion Command tests share. */
final class EraThreeTestKit {
	static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	/** Below 200, or the mob reads as a boss. */
	static final float HP = 190f;

	private EraThreeTestKit() {
	}

	private record Later(long due, Runnable run) {
	}

	private static final java.util.Map<GameTestHelper, java.util.List<Later>> LATER = new java.util.WeakHashMap<>();

	/** {@code runAfterDelay} that may be called from another delayed step (vanilla's breaks there); the test calls {@link #pump} every tick. */
	/** v0.18.11 (user): a suit that has ended a job stands guard near where it ended ({@code where}), on its feet and whole; it doesn't go back to its old spot. */
	static void rested(GameTestHelper h, IronManSentryEntity s, net.minecraft.world.phys.Vec3 where, String what) {
		h.assertTrue(!s.isRemoved() && s.phase() == IronManSentryEntity.PHASE_IDLE && s.pieceCount() == 4 && !s.isNoGravity() && !s.noPhysics
				&& s.position().distanceTo(where) < 6.0, what + ": phase " + s.phase() + ", " + s.pieceCount() + " pieces, " + s.position().subtract(where) + " off");
	}

	static void later(GameTestHelper h, int ticks, Runnable run) {
		LATER.computeIfAbsent(h, k -> new java.util.ArrayList<>()).add(new Later(h.getTick() + ticks, run));
	}

	static void pump(GameTestHelper h) {
		for (Later l : java.util.List.copyOf(LATER.getOrDefault(h, java.util.List.of()))) {
			if (h.getTick() >= l.due) {
				LATER.get(h).remove(l);
				l.run.run();
			}
		}
	}

	/** Tony Stark on a stone floor (y 1), looking south from (3, 2, 1). */
	static ServerPlayer tony(GameTestHelper h) {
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
		BlockPos at = h.absolutePos(new BlockPos(3, 2, 1));
		p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
		p.setOnGround(true);
		BlackPantherGameTests.noSpawnProtection(p);
		return p;
	}

	static void wear(ServerPlayer p, String suit) {
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit));
	}

	static ServerPlayer suited(GameTestHelper h, String suit) {
		ServerPlayer p = tony(h);
		wear(p, suit);
		return p;
	}

	/** A husk that stands where it is put. */
	static Mob mob(GameTestHelper h, Vec3 at) {
		Mob z = EntityType.HUSK.create(h.getLevel());
		z.moveTo(at.x, at.y, at.z, 180f, 0f);
		z.setYBodyRot(180f);
		z.setYHeadRot(180f);
		z.setNoAi(true);
		z.setPersistenceRequired();
		z.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP);
		z.setHealth(HP);
		h.getLevel().addFreshEntity(z);
		return z;
	}

	static void leave(GameTestHelper h, ServerPlayer p) {
		if (!p.isRemoved()) {
			h.getLevel().getServer().getPlayerList().remove(p);
		}
	}

	static boolean near(double a, double b) {
		return Math.abs(a - b) < 0.6;
	}

	static float lost(Mob m) {
		return HP - m.getHealth();
	}

	static void heal(Mob m) {
		m.setHealth(HP);
		m.invulnerableTime = 0;
	}

	static void tap(ServerPlayer p, AbilitySlot slot, boolean shift) {
		p.setShiftKeyDown(shift);
		AbilityRouter.handleInput(p, slot.number(), true);
		AbilityRouter.handleInput(p, slot.number(), false);
		p.setShiftKeyDown(false);
	}

	/** v0.18.11: a quick H, as the client sends it ({@code sneak} = Shift was down at the press). */
	static void tapH(ServerPlayer p, boolean sneak) {
		p.setShiftKeyDown(sneak);
		com.projecthero.mod.ironman.ability.IronManHKey.press(p, sneak);
		com.projecthero.mod.ironman.ability.IronManHKey.release(p, false);
		p.setShiftKeyDown(false);
	}

	/** The worn suit stepped out of and standing idle. */
	static IronManSentryEntity park(GameTestHelper h, ServerPlayer p) {
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.assertTrue(s != null, "stepped out into Sentry Mode");
		s.finishEjectForTests();
		return s;
	}

	/** Breaks these parts of the Hulkbuster {@code p} wears, and takes 15% of its integrity for each, like the hits that would. */
	static void breakParts(ServerPlayer p, int... parts) {
		String suit = com.projecthero.mod.ironman.HulkbusterHealth.worn(p);
		float max = com.projecthero.mod.ironman.IronManEnergy.maxIntegrity(suit);
		net.minecraft.world.item.ItemStack chest = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
		int broken = com.projecthero.mod.ironman.HulkbusterParts.brokenPieces(chest);
		for (int part : parts) {
			broken |= 1 << part;
		}
		com.projecthero.mod.ironman.IronManEnergy.setIntegrity(p, suit, max * (1f - com.projecthero.mod.ironman.HulkbusterHealth.STEP * Integer.bitCount(broken)));
		com.projecthero.mod.ironman.HulkbusterParts.setPieces(chest, broken, com.projecthero.mod.ironman.HulkbusterParts.missingPieces(chest));
	}
}
