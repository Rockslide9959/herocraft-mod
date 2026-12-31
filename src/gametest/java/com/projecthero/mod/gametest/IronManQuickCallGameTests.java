package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.TYPES;
import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.extremis.Extremis;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;
import com.projecthero.mod.ironman.suit.SuitMenuOrders;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user): a suit in plates wastes no time -- each part flies the moment it comes off and goes on the moment it is there, only the
 * faceplate waits for the helmet -- and somebody in mid-air flies by themselves as soon as they can, in Creative too.
 */
public class IronManQuickCallGameTests implements FabricGameTest {
	private static final String SUIT = Extremis.SUIT;

	/** High over the tests' own cages: nothing up there but the platform {@code away} blocks to the south and, if wanted, a floor. */
	private static final class Sky {
		final GameTestHelper h;
		final ServerPlayer p;
		final BlockPos feet, rack;
		final boolean floor;
		final IronManSuitPlatformBlockEntity be;
		int age = -1, flying = -1, suited = -1;
		boolean ordered;

		Sky(GameTestHelper h, GameType mode, int up, int away, boolean floor) {
			this.h = h;
			this.floor = floor;
			p = tony(h);
			p.getInventory().clearContent();
			Extremis.give(p);
			p.setGameMode(mode);
			feet = h.absolutePos(new BlockPos(3, up, 3));
			rack = feet.offset(0, 0, away);
			force(true);
			if (floor) {
				floor(Blocks.STONE);
			}
			h.getLevel().setBlockAndUpdate(rack, IronManBlocks.IRON_MAN_SUIT_PLATFORM.defaultBlockState());
			be = (IronManSuitPlatformBlockEntity) h.getLevel().getBlockEntity(rack);
			be.bindTo(p.getUUID());
			for (var t : TYPES) {
				ItemStack s = new ItemStack(IronManItems.armor(SUIT, t));
				IronManEnergy.stampStack(s, IronManEnergy.capacity(SUIT), IronManEnergy.maxIntegrity(SUIT));
				h.assertTrue(be.store(s), "racked");
			}
			p.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, 0f, 0f);
			p.setDeltaMovement(Vec3.ZERO);
			p.setOnGround(floor);
			p.fallDistance = 0f;
		}

		private void force(boolean on) {
			for (int z = -1; z <= 3; z++) {
				ChunkPos c = new ChunkPos(feet.offset(0, 0, z * 16));
				h.getLevel().setChunkForced(c.x, c.z, on);
				h.getLevel().getChunk(c.x, c.z);
			}
		}

		private void floor(net.minecraft.world.level.block.Block b) {
			for (BlockPos at : BlockPos.betweenClosed(feet.offset(-3, -1, -3), feet.offset(3, -1, 3))) {
				h.getLevel().setBlockAndUpdate(at, b.defaultBlockState());
			}
		}

		/** The order goes out as soon as the far chunks really run (forcing them takes a few ticks); until then the player hangs where they are. */
		void call() {
			ordered = true;
		}

		private boolean running() {
			for (int z = 0; z <= rack.getZ() - feet.getZ() + 16; z += 16) {
				if (!h.getLevel().isPositionEntityTicking(feet.offset(0, 0, Math.min(z, rack.getZ() - feet.getZ())))) {
					return false;
				}
			}
			return true;
		}

		private void order() {
			String row = String.valueOf(com.projecthero.mod.ironman.suit.SuitStatus.row(p, SUIT));
			boolean asked = SuitMenuOrders.one(p, SUIT, true);
			h.assertTrue(asked && MicroRepeaterCall.active(p), "it sets off: " + asked + ", " + row + ", player at " + p.position() + ", platform at " + rack + ", "
					+ (h.getLevel().getBlockEntity(rack) == be) + ", link " + Extremis.active(p));
			age = 0;
		}

		/** One tick of a player without a client: they fall unless something carries them. */
		void tick() {
			if (p.isRemoved()) {
				return;
			}
			if (age < 0) {
				p.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
				p.setDeltaMovement(Vec3.ZERO);
				p.fallDistance = 0f;
				if (!ordered || !running()) {
					return;
				}
				order();
			}
			age++;
			if (!floor && !IronManFlight.isFlying(p)) {
				Vec3 v = p.getDeltaMovement();
				p.setOnGround(false);
				p.setPos(p.getX(), p.getY() + v.y, p.getZ());
				p.fallDistance += (float) -v.y;
				p.setDeltaMovement(0, (v.y - 0.08) * 0.98, 0);
			}
			flying = flying < 0 && IronManFlight.isFlying(p) ? age : flying;
			suited = suited < 0 && IronManArmor.wearingFullSuit(p, SUIT) && !MicroRepeaterCall.active(p) ? age : suited;
		}

		void done() {
			ProjectHeroMod.LOGGER.info("QUICK CALL from {} blocks, {}: flying after {} ticks, suited after {}", rack.getZ() - feet.getZ(),
					floor ? "on the ground" : "in mid-air", flying, suited);
			h.getLevel().removeBlock(rack, false);
			if (floor) {
				floor(Blocks.AIR);
			}
			force(false);
			leave(h, p);
		}
	}

	private static void midAir(GameTestHelper h, GameType mode, int up, int away) {
		Sky s = new Sky(h, mode, up, away, false);
		s.call();
		h.onEachTick(() -> {
			boolean was = s.flying > 0;
			s.tick();
			if (was && !s.p.isRemoved()) {
				h.assertTrue(IronManFlight.isFlying(s.p) && s.p.getAbilities().flying, "and goes on flying (" + s.age + ")");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(s.flying > 0, "not flying yet after " + s.age);
			h.assertTrue(s.suited > 0, "not suited yet after " + s.age);
			h.assertTrue(s.flying < s.suited, "flying before the suit is whole");
			s.done();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void inMidAirItFliesByItself(GameTestHelper h) {
		midAir(h, GameType.SURVIVAL, 150, 15);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void inMidAirFromFurtherAway(GameTestHelper h) {
		midAir(h, GameType.SURVIVAL, 150, 30);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void inCreativeToo(GameTestHelper h) {
		midAir(h, GameType.CREATIVE, 150, 15);
	}

	/** Whoever flies with Creative's own flight is left alone. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void creativeFlightIsLeftAlone(GameTestHelper h) {
		Sky s = new Sky(h, GameType.CREATIVE, 150, 15, false);
		s.p.getAbilities().flying = true;
		s.call();
		h.onEachTick(() -> {
			if (s.p.isRemoved()) {
				return;
			}
			s.p.setDeltaMovement(Vec3.ZERO);
			s.tick();
			h.assertTrue(s.flying < 0, "the suit doesn't take over");
		});
		h.succeedWhen(() -> {
			h.assertTrue(s.suited > 0, "not suited yet");
			s.done();
		});
	}

	/** Off is off: once they stop flying it isn't switched on again in that call. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void onceStoppedItStaysOff(GameTestHelper h) {
		Sky s = new Sky(h, GameType.SURVIVAL, 180, 30, false);
		s.call();
		boolean[] off = new boolean[1];
		h.onEachTick(() -> {
			s.tick();
			if (s.p.isRemoved()) {
				return;
			}
			if (!off[0] && s.flying > 0) {
				IronManFlight.setFlying(s.p, false);
				off[0] = true;
			}
			h.assertFalse(off[0] && IronManFlight.isFlying(s.p), "it stays off");
		});
		h.succeedWhen(() -> {
			h.assertTrue(off[0] && s.suited > 0, "not suited yet");
			s.done();
		});
	}

	private static void onTheGround(GameTestHelper h, int away) {
		Sky s = new Sky(h, GameType.SURVIVAL, 120, away, true);
		double y = s.p.getY();
		double[] jump = { 0.42, 0.75, 1.0, 1.17, 1.25, 1.24, 1.16, 1.0, 0.77, 0.45, 0.07, 0 };
		boolean[] early = new boolean[1];
		s.call();
		h.onEachTick(() -> {
			s.tick();
			if (s.p.isRemoved()) {
				return;
			}
			double up = jump[Math.max(0, s.age) % jump.length]; // jumping all the while
			s.p.setPos(s.p.getX(), y + up, s.p.getZ());
			s.p.setOnGround(up == 0);
			h.assertTrue(s.flying < 0, "a jump never starts it");
			var f = MicroRepeaterCall.flight(s.p);
			var st = MicroRepeaterCall.state(s.p);
			if (f == null || st == null) {
				return;
			}
			boolean held = false, gone = false;
			for (Part q : MicroRepeaterSchedule.PARTS) {
				held |= f.held(q);
				gone |= !f.held(q) && f.pos(q).distanceTo(st.origin()) > 4;
			}
			early[0] |= held && gone;
			if (st.on(Part.FACEPLATE)) {
				h.assertTrue(st.on(Part.HELMET) && st.timing().arrive(Part.FACEPLATE) >= st.timing().done(Part.HELMET) - 1, "the faceplate after the helmet");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(s.suited > 0, "not suited yet after " + s.age);
			h.assertTrue(early[0], "the first parts are on their way while others are still on the suit");
			s.done();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void onTheGroundItOnlyComes(GameTestHelper h) {
		onTheGround(h, 15);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void onTheGroundFromFurtherAway(GameTestHelper h) {
		onTheGround(h, 30);
	}

	/** Whatever is there goes on, in any order; the faceplate as soon as the helmet is shut, whatever else is missing. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void anyPartGoesOnAsItComes(GameTestHelper h) {
		MicroRepeaterCall.State st = new MicroRepeaterCall.State(SUIT, 0L, 4L, MicroRepeaterSchedule.KIND_SENTRY, Optional.empty(), 0, 0, 0, 0f, 0,
				MicroRepeaterSchedule.CALM, false, -1, MicroRepeaterCall.State.NONE);
		MicroRepeaterCall.Turn turn = new MicroRepeaterCall.Turn();
		int age = 3;
		for (Part p : List.of(Part.LEFT_GAUNTLET, Part.HELMET, Part.BACK, Part.RIGHT_BOOT)) { // all in the same tick, none in the usual order
			Set<Part> here = Set.of(p, Part.FACEPLATE);
			h.assertTrue(MicroRepeaterCall.nextPart(st, age, turn, null, here::contains) == p, p + " goes on at once");
			st = st.withLanded(p, age, false);
			h.assertTrue(MicroRepeaterCall.nextPart(st, age, turn, null, here::contains) == null, "the faceplate waits");
		}
		int shut = st.timing().done(Part.HELMET);
		h.assertTrue(MicroRepeaterCall.nextPart(st, shut - 2, turn, null, q -> true) != Part.FACEPLATE, "still open");
		h.assertTrue(MicroRepeaterCall.nextPart(st, shut, turn, null, Part.FACEPLATE::equals) == Part.FACEPLATE, "the helmet is shut: now, though the chest is missing");
		st = st.withLanded(Part.FACEPLATE, shut, false);
		h.assertTrue(st.timing().total() > 100_000, "the call isn't over before the rest is on");
		h.succeed();
	}
}
