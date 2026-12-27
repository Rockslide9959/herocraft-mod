package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.park;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;

import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuitCall;
import com.projecthero.mod.ironman.suit.StarboundCall;
import com.projecthero.mod.ironman.suit.StarboundRoute;
import com.projecthero.mod.network.IronManSuitListPayload;
import com.projecthero.mod.space.SpaceDimensions;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 (user): the Mk XIII Starbound comes through dimensions: by a Nether portal that stands there, or out of the sky. */
public class IronManStarboundCallGameTests implements FabricGameTest {
	private static final TicketType<Integer> HOLD = TicketType.create("projecthero_test_starbound", Comparator.<Integer>naturalOrder());

	/** An open room with a stone floor, held loaded. */
	private record Place(ServerLevel level, BlockPos floor, ChunkPos chunk) {
		static Place of(ServerLevel level, int x, int y, int z) {
			ChunkPos cp = new ChunkPos(new BlockPos(x, y, z));
			level.getChunkSource().addRegionTicket(HOLD, cp, 4, x);
			for (BlockPos b : BlockPos.betweenClosed(x - 9, y - 1, z - 9, x + 9, y + 8, z + 9)) {
				level.setBlock(b, (b.getY() < y ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2 | 16);
			}
			return new Place(level, new BlockPos(x, y, z), cp);
		}

		/** A lit portal {@code dx}, {@code dz} from the middle; its lower left block. */
		BlockPos portal(int dx, int dz) {
			BlockPos at = floor.offset(dx, 0, dz);
			for (int i = -1; i <= 2; i++) {
				for (int k = -1; k <= 3; k++) {
					boolean frame = i < 0 || i > 1 || k < 0 || k > 2;
					level.setBlock(at.offset(i, k, 0), frame ? Blocks.OBSIDIAN.defaultBlockState()
							: Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X), 2 | 16);
				}
			}
			return at;
		}

		Vec3 at(double dx, double dz) {
			return Vec3.atBottomCenterOf(floor).add(dx, 0, dz);
		}

		/** All of it runs. */
		boolean ready() {
			return level.isPositionEntityTicking(floor.offset(-9, 0, -9)) && level.isPositionEntityTicking(floor.offset(9, 0, -9)) && level.isPositionEntityTicking(floor.offset(-9, 0, 9))
					&& level.isPositionEntityTicking(floor.offset(9, 0, 9));
		}

		void end() {
			for (BlockPos b : BlockPos.betweenClosed(floor.offset(-9, 0, -9), floor.offset(9, 8, 9))) {
				level.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16);
			}
			level.getChunkSource().removeRegionTicket(HOLD, chunk, 4, floor.getX());
		}
	}

	private static ServerLevel level(GameTestHelper h, ResourceKey<Level> dim) {
		return h.getLevel().getServer().getLevel(dim);
	}

	private static void go(ServerPlayer p, Place to, double dx, double dz) {
		Vec3 at = to.at(dx, dz);
		p.teleportTo(to.level, at.x, at.y, at.z, 0f, 0f);
		p.setInvulnerable(true);
	}

	private static List<IronManSentryEntity> all(GameTestHelper h, ServerPlayer p) {
		List<IronManSentryEntity> out = new java.util.ArrayList<>();
		for (ServerLevel l : h.getLevel().getServer().getAllLevels()) {
			for (var e : l.getAllEntities()) {
				if (e instanceof IronManSentryEntity s && s.ownerId() != null && s.ownerId().equals(p.getUUID()) && !s.isRemoved()) {
					out.add(s);
				}
			}
		}
		return out;
	}

	private static void pick(ServerPlayer p) {
		StarboundCall.takeLastSaid(p);
		IronManSuitCall.execute(p, EraThree.STARBOUND, IronManSuitListPayload.SOURCE_ABROAD);
	}

	private static boolean worn(ServerPlayer p) {
		return EraThree.STARBOUND.equals(IronManArmor.wornSuitId(p));
	}

	/** Parked in the Overworld, its owner in the Nether: into the one portal, out of the other, and round them. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 6000, batch = "starbound")
	public void throughANetherPortal(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.STARBOUND);
		IronManSentryEntity s = park(h, p);
		BlockPos o = h.absolutePos(new BlockPos(3, 2, 3));
		Place here = Place.of(h.getLevel(), o.getX(), o.getY() + 6, o.getZ() + 2400), there = Place.of(level(h, Level.NETHER), here.floor.getX() / 8, 70, here.floor.getZ() / 8);
		here.portal(4, 6);
		there.portal(-3, 5);
		Vec3 post = here.at(-4, -4);
		s.moveTo(post.x, post.y, post.z);
		go(p, there, 3, -4);
		java.util.Set<String> seen = new java.util.HashSet<>();
		h.onEachTick(() -> all(h, p).forEach(e -> seen.add(e.level().dimension().location().getPath() + (e.phase() == IronManSentryEntity.PHASE_CROSS ? "+" : ""))));
		boolean[] called = { false };
		h.onEachTick(() -> { // (CI runs the ticks faster than land loads, and it only waits so many of them)
			if (called[0] || h.getTick() < 20 || !here.ready() || !there.ready()) {
				return;
			}
			called[0] = true;
			var o1 = StarboundCall.option(p);
			h.assertTrue(o1 != null && o1.way() == 1 && o1.cost() >= 38 && o1.cost() <= 45 && "minecraft:overworld".equals(o1.from()), "its card: " + o1);
			pick(p);
			h.assertTrue(StarboundCall.coming(p), "called: " + StarboundCall.takeLastSaid(p));
			h.succeedWhen(() -> {
				List<IronManSentryEntity> now = all(h, p);
				h.assertTrue(now.size() <= 1, "never two of it");
				h.assertTrue(worn(p), "round its owner; it is " + now.stream().map(e -> e.level().dimension().location() + " " + e.position() + " phase " + e.phase() + " "
						+ e.tripForTests()).toList() + ", said " + StarboundCall.takeLastSaid(p) + ", seen " + seen);
				h.assertTrue(seen.contains("overworld+"), "it flew there itself: " + seen);
				float left = IronManEnergy.energy(p, EraThree.STARBOUND) / IronManEnergy.capacity(EraThree.STARBOUND);
				h.assertTrue(left < 0.63f && left > 0.45f, "it took its share: " + left);
				h.assertTrue(StarkSentryRegistry.get(p.getServer()).ownedBy(p.getUUID()).isEmpty(), "off the record");
				here.end();
				there.end();
				leave(h, p);
			});
		});
	}

	/** Parked in the Nether, and nobody has been there for so long that the game has stopped everything in it: it comes all the same. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2400, batch = "starbound_asleep")
	public void outOfADimensionThatSleeps(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.STARBOUND);
		BlockPos o = h.absolutePos(new BlockPos(3, 2, 3));
		Place here = Place.of(h.getLevel(), o.getX(), o.getY() + 6, o.getZ() + 3600), there = Place.of(level(h, Level.NETHER), here.floor.getX() / 8, 70, here.floor.getZ() / 8);
		here.portal(4, 6);
		there.portal(-3, 5);
		go(p, there, 3, -4);
		IronManSentryEntity s = IronManSentryEntity.deploy(p);
		h.assertTrue(s != null, "stepped out of it");
		s.finishEjectForTests();
		go(p, here, -4, -4);
		h.runAfterDelay(360, () -> {
			pick(p);
			h.assertTrue(StarboundCall.coming(p), "called: " + StarboundCall.takeLastSaid(p));
			h.succeedWhen(() -> {
				h.assertTrue(worn(p), "round its owner; it is " + all(h, p).stream().map(e -> e.level().dimension().location() + " " + e.position() + " phase " + e.phase() + " "
						+ e.tripForTests()).toList() + ", said " + StarboundCall.takeLastSaid(p));
				here.end();
				there.end();
				leave(h, p);
			});
		});
	}

	/** Saved in the middle of any call, coming in or already closing round its owner: loaded again it comes down and stands, it does not drift off. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900, batch = "starbound")
	public void savedInFlightItComesDown(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_vii");
		IronManSentryEntity s = park(h, p);
		BlockPos o = h.absolutePos(new BlockPos(3, 2, 3));
		Place here = Place.of(h.getLevel(), o.getX(), o.getY() + 6, o.getZ() + 4000);
		Vec3 up = here.at(0, 0).add(0, 4, 0);
		s.moveTo(up.x, up.y, up.z);
		s.setNoGravity(true);
		s.setDeltaMovement(0.2, 0.4, 0.1);
		CompoundTag tag = new CompoundTag();
		h.assertTrue(s.save(tag), "saved");
		s.discard();
		IronManSentryEntity[] again = { null };
		h.succeedWhen(() -> {
			h.assertTrue(h.getLevel().isPositionEntityTicking(here.floor), "its land");
			if (again[0] == null) {
				again[0] = (IronManSentryEntity) EntityType.loadEntityRecursive(tag, h.getLevel(), e -> e);
				h.getLevel().addFreshEntity(again[0]);
			}
			IronManSentryEntity t = again[0];
			h.assertTrue(t.phase() == IronManSentryEntity.PHASE_IDLE && !t.settling() && t.onGround() && Math.abs(t.getY() - here.floor.getY()) < 0.1,
					"down and standing: " + t.position() + " phase " + t.phase() + " settling " + t.settling());
			t.discard();
			here.end();
			leave(h, p);
		});
	}

	/** Its owner in the End (a test server has no Moon; the way is the same): out of the one sky and down from the other. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600, batch = "starbound")
	public void outOfTheSky(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.STARBOUND);
		IronManSentryEntity s = park(h, p);
		BlockPos o = h.absolutePos(new BlockPos(3, 2, 3));
		Place here = Place.of(h.getLevel(), o.getX(), o.getY() + 6, o.getZ() + 2800), there = Place.of(level(h, Level.END), 40, 200, 40);
		Vec3 post = here.at(0, 0);
		s.moveTo(post.x, post.y, post.z);
		go(p, there, 0, 0);
		h.runAfterDelay(20, () -> {
			var o1 = StarboundCall.option(p);
			h.assertTrue(o1 != null && o1.way() == 0, "its card: " + o1);
			pick(p);
			h.succeedWhen(() -> {
				h.assertTrue(worn(p), "round its owner; it is " + all(h, p).stream().map(e -> e.level().dimension().location() + " " + e.position() + " phase " + e.phase() + " "
						+ e.tripForTests()).toList() + ", said " + StarboundCall.takeLastSaid(p));
				here.end();
				there.end();
				leave(h, p);
			});
		});
	}

	/** Its owner logs out once it has set off: it comes down where it is, stands there, and is on record there; saved in the air it does too. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900, batch = "starbound")
	public void leftAloneItStandsSomewhereSafe(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.STARBOUND);
		IronManSentryEntity s = park(h, p);
		BlockPos o = h.absolutePos(new BlockPos(3, 2, 3));
		Place here = Place.of(h.getLevel(), o.getX(), o.getY() + 6, o.getZ() + 3200), there = Place.of(level(h, Level.END), 440, 200, 40);
		Vec3 post = here.at(0, 0);
		s.moveTo(post.x, post.y, post.z);
		go(p, there, 0, 0);
		s.crossTo(p, 0f, List.of(new StarboundRoute.Leg(Level.END, null, null)));
		int[] step = { 0 };
		h.succeedWhen(() -> {
			if (step[0] == 0) {
				h.assertTrue(s.getY() > post.y + 25, "climbing: " + s.position());
				CompoundTag tag = new CompoundTag();
				h.assertTrue(s.save(tag) && EntityType.loadEntityRecursive(tag, h.getLevel(), e -> e) instanceof IronManSentryEntity again && again.settling(), "saved in the air");
				leave(h, p);
				step[0] = 1;
			}
			h.assertTrue(s.phase() == IronManSentryEntity.PHASE_IDLE && !s.settling() && s.onGround() && s.pieceCount() == 4,
					"down and standing: " + s.position() + " phase " + s.phase() + " " + s.tripForTests());
			h.assertTrue(StarkSentryRegistry.get(h.getLevel().getServer()).get(s.getUUID()).filter(e -> e.dimension() == h.getLevel().dimension()
					&& e.pos().closerThan(s.blockPosition(), 3)).isPresent(), "on record there");
			s.discard();
			here.end();
			there.end();
		});
	}

	/** No portal, too little charge, a place that belongs to an event: a line, and nothing happens to it. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600, batch = "starbound")
	public void refusalsSayWhy(GameTestHelper h) {
		ServerPlayer p = suited(h, EraThree.STARBOUND);
		IronManSentryEntity s = park(h, p);
		BlockPos o = h.absolutePos(new BlockPos(3, 2, 3));
		Place here = Place.of(h.getLevel(), o.getX() + 9000, o.getY() + 6, o.getZ() + 9000), there = Place.of(level(h, Level.NETHER), 3000, 70, 3000);
		Vec3 post = here.at(0, 0);
		s.moveTo(post.x, post.y, post.z);
		go(p, there, 0, 0);
		float full = s.reactorCharge();
		h.runAfterDelay(30, () -> {
			s.recordPosition(h.getLevel());
			s.setEnergy(IronManEnergy.capacity(EraThree.STARBOUND) * 0.3f);
			pick(p);
			String said = StarboundCall.takeLastSaid(p);
			h.assertTrue("low_charge".equals(said) && !StarboundCall.coming(p), "too low, said " + said);
			s.setEnergy(full);
			pick(p);
		});
		h.succeedWhen(() -> {
			h.assertTrue("no_portal".equals(StarboundCall.takeLastSaid(p)), "no portal");
			h.assertTrue(s.phase() == IronManSentryEntity.PHASE_IDLE && !StarboundCall.coming(p) && s.reactorCharge() > full * 0.95f, "it stands where it stood");
			h.assertTrue(!StarboundRoute.open(com.projecthero.mod.space.mars.trials.place.TrialsPlan.TRIALS), "an event's place");
			s.discard();
			here.end();
			there.end();
			leave(h, p);
		});
	}

	/** What it costs, and which dimensions lie on the way. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "starbound")
	public void whatItCosts(GameTestHelper h) {
		h.assertTrue(StarboundRoute.crossings(Level.OVERWORLD, Level.NETHER) == 1 && StarboundRoute.crossings(Level.NETHER, SpaceDimensions.SPACE) == 2
				&& StarboundRoute.crossings(SpaceDimensions.MOON, Level.NETHER) == 2 && StarboundRoute.crossings(SpaceDimensions.MARS, Level.END) == 1, "crossings");
		h.assertTrue(Math.abs(StarboundCall.cost(1, 0) - 0.38f) < 0.001f && StarboundCall.cost(1, 0) > EraThree.CALL_COST_MAX, "one: " + StarboundCall.cost(1, 0));
		h.assertTrue(StarboundCall.cost(2, 4000) == StarboundCall.MOST, "never more than the most");
		ServerPlayer p = tony(h);
		h.assertTrue(StarboundCall.option(p) == null, "none anywhere: no card");
		leave(h, p);
		h.succeed();
	}
}
