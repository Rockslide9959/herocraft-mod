package com.projecthero.mod.gametest;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryBody;
import com.projecthero.mod.ironman.entity.SentryGuard;
import com.projecthero.mod.ironman.entity.SentryPower;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user): standing suits can be hit, Stay rests, Defense guards and draws enemies, powered down, charging, and iron doors. */
public class IronManStandingSuitGameTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	private static final String SUIT = EraThree.SENTINEL, SEVEN = com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SUIT;

	private static ServerPlayer suited(GameTestHelper h, String suit) {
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
		for (int i = 0; i < 4; i++) {
			p.setItemSlot(SLOTS[i], new ItemStack(IronManItems.armor(suit, TYPES[i])));
		}
		TonyStark.setActiveSuit(p, suit);
		IronManEnergy.setIntegrity(p, suit, IronManEnergy.maxIntegrity(suit));
		IronManEnergy.setEnergy(p, suit, IronManEnergy.capacity(suit));
		return p;
	}

	private static IronManSentryEntity park(GameTestHelper h, ServerPlayer p) {
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.assertTrue(s != null, "stepped out");
		s.finishEjectForTests();
		return s;
	}

	private static Mob husk(GameTestHelper h, Vec3 at, boolean still) {
		Mob z = EntityType.HUSK.create(h.getLevel());
		z.moveTo(at.x, at.y, at.z, 0f, 0f);
		z.setNoAi(still);
		z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
		z.setHealth(1000f);
		h.getLevel().addFreshEntity(z);
		return z;
	}

	private static void leave(GameTestHelper h, ServerPlayer p) {
		h.getLevel().getServer().getPlayerList().remove(p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aMobsHitComesOffItsIntegrityInFull(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = park(h, p);
		s.switchOff(p, true); // (it doesn't shoot back)
		Mob z = husk(h, s.position().add(1.5, 0, 0), true);
		h.runAfterDelay(5, () -> {
			SentryBody b = s.body();
			h.assertTrue(b != null && b.isAlive() && b.position().distanceTo(s.position()) < 0.1, "there is something to fight");
			h.assertTrue(z.canAttack(b) && HeroTargets.isOwnedBy(b, p) && !HeroTargets.canHarm(p, b), "a mob may, its owner's powers spare it");
			float full = s.integrity();
			h.assertTrue(b.hurt(h.getLevel().damageSources().mobAttack(z), 20f), "it lands");
			h.assertTrue(Math.abs(full - 20f - s.integrity()) < 0.01f, "all of it: " + (full - s.integrity()));
			h.assertFalse(s.hurt(h.getLevel().damageSources().mobAttack(z), 20f), "the same blow never counts twice");
			h.assertFalse(s.hurt(h.getLevel().damageSources().playerAttack(p), 50f), "its owner's stray hit does nothing");
			h.assertTrue(b.isAlive(), "what is fought never dies itself");
		});
		h.runAfterDelay(30, () -> {
			s.hurt(h.getLevel().damageSources().mobAttack(z), 1.0e6f);
			h.assertTrue(s.integrity() <= 0f && !s.powered() && !s.isRemoved() && s.pieceCount() == 4, "at 0 it shuts down, never lost");
		});
		h.runAfterDelay(34, () -> {
			h.assertTrue(s.body() == null, "nothing left to fight");
			z.discard();
			s.discard();
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void twoModesAndOldFollowIsDefense(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = park(h, p);
		h.assertTrue(IronManSentryEntity.MODE_COUNT == 2 && s.mode() == IronManSentryEntity.REGULAR, "Stay first");
		s.use(p, true);
		h.assertTrue(s.mode() == IronManSentryEntity.DEFENSIVE, "then Defense");
		s.use(p, true);
		h.assertTrue(s.mode() == IronManSentryEntity.REGULAR, "then Stay again");
		CompoundTag tag = new CompoundTag();
		s.saveWithoutId(tag);
		tag.putInt("Mode", 2);
		IronManSentryEntity copy = new IronManSentryEntity(IronManEntityTypes.SENTRY, h.getLevel());
		copy.load(tag);
		h.assertTrue(copy.mode() == IronManSentryEntity.DEFENSIVE, "an old save's Follow guards");
		s.discard();
		leave(h, p);
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aSecondsHoldPowersItDownAndATapDoesWhatItDid(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = park(h, p);
		p.setShiftKeyDown(true);
		s.interact(p, InteractionHand.MAIN_HAND);
		h.assertTrue(s.mode() == IronManSentryEntity.REGULAR && !s.off(), "nothing yet");
		s.power().release(p);
		h.assertTrue(s.mode() == IronManSentryEntity.DEFENSIVE && !s.off(), "let go at once: the next mode");
		int[] t = { 0 };
		h.onEachTick(() -> {
			if (t[0] <= 40 && t[0]++ % 4 == 0) {
				s.interact(p, InteractionHand.MAIN_HAND); // as a held right-click does
			}
		});
		h.runAfterDelay(35, () -> h.assertTrue(s.off() && !s.powered() && s.canWake() && s.lightPos() == null, "held: dark"));
		h.runAfterDelay(60, () -> {
			h.assertTrue(s.off() && s.mode() == IronManSentryEntity.DEFENSIVE, "held on longer: still off, and it keeps its mode");
			CompoundTag tag = new CompoundTag();
			s.saveWithoutId(tag);
			IronManSentryEntity copy = new IronManSentryEntity(IronManEntityTypes.SENTRY, h.getLevel());
			copy.load(tag);
			h.assertTrue(copy.off() && !copy.powered(), "saved");
			s.use(p, true);
			h.assertTrue(s.off() && s.mode() == IronManSentryEntity.DEFENSIVE, "a tap only says how to wake it");
			s.callTo(p, 0f);
			h.assertFalse(s.off(), "called: awake");
			p.setShiftKeyDown(false);
			s.discard();
			leave(h, p);
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sixMinutesAwakeFiveMinutesOff(GameTestHelper h) {
		for (String suit : new String[] { SUIT, SEVEN }) {
			ServerPlayer p = suited(h, suit);
			float cap = IronManEnergy.capacity(suit);
			IronManEnergy.setEnergy(p, suit, cap * 0.3f);
			IronManSentryEntity s = park(h, p);
			h.assertTrue(s.realCharge(), suit + " stands on what is in its reactor");
			for (int mode : new int[] { IronManSentryEntity.REGULAR, IronManSentryEntity.DEFENSIVE }) {
				s.setMode(mode);
				float was = s.reactorCharge();
				s.idleTicksForTests(200);
				float share = (s.reactorCharge() - was) / cap * com.projecthero.mod.ironman.IronManEnergy.WORN_CHARGE_SECONDS;
				// (on Defense it may be shooting at another test's monsters, which costs it)
				boolean fights = mode == IronManSentryEntity.DEFENSIVE && !com.projecthero.mod.combat.HeroTargets.hostiles(h.getLevel(), p,
						com.projecthero.mod.combat.HeroTargets.around(s.position(), 48)).isEmpty();
				h.assertTrue((share > 8.9f || fights) && share < 11.1f, suit + " mode " + mode + ": ten seconds' worth, " + share);
			}
			s.switchOff(p, true);
			float was = s.reactorCharge();
			s.idleTicksForTests(200);
			float share = (s.reactorCharge() - was) / cap * com.projecthero.mod.ironman.IronManEnergy.POWERED_DOWN_CHARGE_SECONDS;
			h.assertTrue(share > 8.9f && share < 11.1f, suit + " off: " + share);
			s.discard();
			leave(h, p);
		}
		h.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void defenseDrawsAMobAndLosesItAgain(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = park(h, p);
		s.setMode(IronManSentryEntity.DEFENSIVE);
		Mob z = husk(h, p.position().add(2, 0, 4), true);
		z.setTarget(p);
		long[] drawn = { -1 };
		h.onEachTick(() -> {
			if (drawn[0] < 0 && z.getTarget() == s.body() && s.body() != null) {
				drawn[0] = h.getTick();
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(drawn[0] >= 0, "it turns on the suit");
			h.assertTrue(z.getTarget() == p && h.getTick() - drawn[0] >= SentryGuard.HOLD - 20, "and in the end back to its owner");
			z.discard();
			s.discard();
			leave(h, p);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
	public void aBossIsDrawnThroughItsThreatTable(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = park(h, p);
		s.setMode(IronManSentryEntity.DEFENSIVE);
		Mob boss = husk(h, p.position().add(2, 0, 4), true);
		BossThreat t = new BossThreat(boss);
		boolean[] seen = { false, false };
		h.onEachTick(() -> {
			if (s.body() == null || seen[0] && seen[1]) {
				return;
			}
			if (h.getTick() % 40 == 5) {
				t.add(p, 30f);
			}
			if (h.getTick() % 10 == 0) {
				SentryGuard.draw(t, boss);
				t.applyNow();
				seen[0] |= boss.getTarget() == s.body();
				seen[1] |= seen[0] && boss.getTarget() == p;
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(seen[0], "the suit has its attention");
			h.assertTrue(seen[1], "not for good");
			boss.discard();
			s.discard();
			leave(h, p);
		});
	}

	/** Bedrock all round: it tries for a while, then it hops out and stands with its owner. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void walledInForGoodItStillComes(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = park(h, p);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 1, z), Blocks.BEDROCK);
				h.setBlock(new BlockPos(x, 7, z), Blocks.BEDROCK);
			}
			for (int y = 2; y < 7; y++) {
				h.setBlock(new BlockPos(x, y, 4), Blocks.BEDROCK);
			}
		}
		Vec3 in = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 6)));
		s.moveTo(in.x, in.y, in.z);
		s.setMode(IronManSentryEntity.DEFENSIVE);
		h.succeedWhen(() -> {
			h.assertTrue(h.relativeVec(s.position()).z < 4, "out: " + h.relativeVec(s.position()));
			h.assertTrue(h.getTick() > 80, "not before it tried");
			s.discard();
			leave(h, p);
		});
	}

	/** Shut in behind an iron door: it opens it, comes, and shuts it behind it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void anIronDoorDoesNotKeepItIn(GameTestHelper h) {
		behindADoor(h, Direction.NORTH);
	}

	/** The same door the other way round: shut, it stands at the far edge of its block, and the suit has room in front of it in the doorway. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void norOneThatStandsAtTheFarEdge(GameTestHelper h) {
		behindADoor(h, Direction.SOUTH);
	}

	/** v0.18.11: pressed up against a ceiling a suit still finds its way (it counted as walled in, and hopped through the wall past a door). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void itsHeadAgainstTheCeilingItStillFliesOn(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 6, z), Blocks.BEDROCK);
			}
		}
		Vec3 feet = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 6, 3))).subtract(0, 1.9, 0);
		h.assertTrue(com.projecthero.mod.ironman.suit.flight.SuitFlight.whole(p, feet, 0f) != null, "it can fly off from under the ceiling");
		h.assertTrue(com.projecthero.mod.ironman.suit.flight.SuitFlight.whole(p, feet.add(0, 0.5, 0), 0f) == null, "but not from inside it");
		leave(h, p);
		h.succeed();
	}

	private static void behindADoor(GameTestHelper h, Direction facing) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = park(h, p);
		for (int x = 0; x < 8; x++) {
			for (int y = 2; y < 8; y++) {
				h.setBlock(new BlockPos(x, y, 4), Blocks.BEDROCK);
			}
		}
		BlockPos low = new BlockPos(4, 2, 4);
		h.setBlock(low, Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing));
		h.setBlock(low.above(), Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				h.setBlock(new BlockPos(x, 7, z), Blocks.BEDROCK);
			}
		}
		Vec3 in = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 6)));
		s.moveTo(in.x, in.y, in.z);
		s.setMode(IronManSentryEntity.DEFENSIVE);
		boolean[] opened = { false };
		String[] how = { "" }; // the first ticks and the moment it got out, for when this fails
		h.onEachTick(() -> {
			opened[0] |= h.getBlockState(low).is(Blocks.IRON_DOOR) && h.getBlockState(low).getValue(DoorBlock.OPEN);
			if (how[0].length() < 900 && h.getTick() % 40 == 0) {
				Vec3 r = h.relativeVec(s.position());
				how[0] += String.format(java.util.Locale.ROOT, " | %d: %.1f,%.1f,%.1f %s", h.getTick(), r.x, r.y, r.z, s.tripForTests());
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(opened[0], "opened" + how[0]);
			h.assertTrue(h.relativeVec(s.position()).z < 4, "through: " + h.relativeVec(s.position()) + how[0]);
			h.assertTrue(h.getBlockState(low).is(Blocks.IRON_DOOR) && !h.getBlockState(low).getValue(DoorBlock.OPEN), "and shut again" + how[0]);
			s.discard();
			leave(h, p);
		});
	}

	/** What it does after a job: the nearest safe ground in sight, not lava, not a doorway, not where somebody stands; from the air, down. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void afterAJobItRestsOnSafeGroundRightThere(GameTestHelper h) {
		ServerPlayer p = suited(h, SUIT);
		IronManSentryEntity s = park(h, p);
		Vec3 mid = h.absoluteVec(new Vec3(4.5, 2, 4.5));
		Vec3 open = com.projecthero.mod.ironman.entity.SentryRest.near(h.getLevel(), s, mid, null);
		h.assertTrue(open != null && open.distanceTo(mid) < 0.8, "open ground: right there (" + open + ")");
		Vec3 above = com.projecthero.mod.ironman.entity.SentryRest.near(h.getLevel(), s, mid.add(0, 4, 0), null);
		h.assertTrue(above != null && Math.abs(above.y - mid.y) < 0.1, "in the air: down on the ground (" + above + ")");
		h.setBlock(new BlockPos(4, 1, 4), Blocks.LAVA);
		Vec3 lava = com.projecthero.mod.ironman.entity.SentryRest.near(h.getLevel(), s, mid, null);
		h.assertTrue(lava != null && lava.distanceTo(mid) > 0.9, "not over lava (" + lava + ")");
		h.setBlock(new BlockPos(4, 1, 4), Blocks.STONE);
		for (int x = 0; x < 8; x++) {
			for (int y = 2; y < 5; y++) {
				if (x != 4 || y == 4) {
					h.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
				}
			}
		}
		Vec3 gap = com.projecthero.mod.ironman.entity.SentryRest.near(h.getLevel(), s, mid, null);
		h.assertTrue(gap != null && Math.abs(gap.z - mid.z) > 0.9, "not in the gap in a wall (" + gap + ")");
		s.discard();
		leave(h, p);
		h.succeed();
	}
}
