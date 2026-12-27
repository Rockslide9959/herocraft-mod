package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.tony;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.gametest.IronManSendHomeGameTests.Pad;
import com.projecthero.mod.ironman.ability.era1.LegionCalls;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.sorter.SorterStations;
import com.projecthero.mod.ironman.sorter.SortingStationBlockEntity;
import com.projecthero.mod.ironman.sorter.StarkSorter;
import com.projecthero.mod.ironman.suit.SuitErrands;
import com.projecthero.mod.ironman.suit.SuitHold;
import com.projecthero.mod.ironman.suit.SuitMenuOrders;
import com.projecthero.mod.ironman.suit.SuitStatus;
import com.projecthero.mod.network.SuitOrderPayload;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;

/** v0.18.11 (user): a suit fetches through the nearest Stark Sorting Station within 50 blocks; every item is always in exactly one place. */
public class IronManSorterFetchGameTests implements FabricGameTest {
	private static final String SUIT = "mark_6";

	/** A platform with the suit on it, stations and chests round it, its owner beside it (so that all of it is loaded), and a count of the iron every tick. */
	private static final class Yard {
		final GameTestHelper h;
		final ServerPlayer p;
		final Pad pad;
		final List<BlockPos> stations = new ArrayList<>(), chests = new ArrayList<>();
		final Set<SuitStatus.State> seen = EnumSet.noneOf(SuitStatus.State.class);
		boolean sent, bot;
		String said = "", before = "";
		int ticks, took;

		Yard(GameTestHelper h, int x, int z) {
			this.h = h;
			p = tony(h);
			pad = Pad.of(h, p, x, z);
			p.moveTo(pad.pos().getX() + 0.5, pad.pos().getY(), pad.pos().getZ() + 3.5, 180f, 0f);
			pad.rack(SUIT);
		}

		SortingStationBlockEntity station(int x, int z, ItemStack... in) {
			BlockPos at = pad.pos().offset(x, 0, z);
			h.getLevel().setBlockAndUpdate(at, StarkSorter.STATION.defaultBlockState());
			stations.add(at);
			SortingStationBlockEntity be = (SortingStationBlockEntity) h.getLevel().getBlockEntity(at);
			for (int i = 0; i < in.length; i++) {
				be.setItem(i, in[i]);
			}
			return be;
		}

		Container chest(int x, int z, ItemStack... in) {
			BlockPos at = pad.pos().offset(x, 0, z);
			h.getLevel().setBlockAndUpdate(at, Blocks.CHEST.defaultBlockState());
			chests.add(at);
			Container c = (Container) h.getLevel().getBlockEntity(at);
			for (int i = 0; i < in.length; i++) {
				c.setItem(i, in[i]);
			}
			return c;
		}

		void want(Item... items) {
			for (Item i : items) {
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(i));
				SuitMenuOrders.handle(p, new SuitOrderPayload(SuitOrderPayload.WANT, SUIT, 0, ""));
			}
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		}

		IronManSentryEntity suit() {
			return h.getLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class), s -> !s.isRemoved() && s.isOwner(p)).stream().findFirst().map(s -> (IronManSentryEntity) s).orElse(null);
		}

		private static int in(List<ItemStack> all, Item item) {
			return all.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
		}

		int all(Item item) {
			int n = p.getInventory().countItem(item) + in(SuitHold.read(pad.be().pieces().get(1)), item);
			for (BlockPos b : chests) {
				n += h.getLevel().getBlockEntity(b) instanceof Container c ? c.countItem(item) : 0;
			}
			for (BlockPos b : stations) {
				n += h.getLevel().getBlockEntity(b) instanceof SortingStationBlockEntity be ? in(be.allContents(), item) : 0;
			}
			IronManSentryEntity s = suit();
			n += s == null ? 0 : in(SuitHold.read(s.stack(1)), item);
			return n + h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pad.pos()).inflate(25)).stream().map(ItemEntity::getItem).filter(i -> i.is(item)).mapToInt(ItemStack::getCount).sum();
		}

		/** Sends it once the stations are known, and counts {@code item} every tick from then on. */
		void run(Item item, int total, java.util.function.Consumer<IronManSentryEntity> each) {
			h.onEachTick(() -> {
				if (p.isRemoved()) {
					return;
				}
				LegionCalls.ticket(h.getLevel(), pad.pos());
				stations.forEach(b -> LegionCalls.ticket(h.getLevel(), b));
				if (!sent) {
					if (SorterStations.get(h.getLevel()).near(pad.pos(), 70).size() < stations.size()) {
						return;
					}
					sent = true;
					SuitErrands.takeLastSaid(p);
					SuitMenuOrders.handle(p, new SuitOrderPayload(SuitOrderPayload.FETCH, SUIT, 0, ""));
				}
				SuitErrands.tickPlayer(p);
				String now = SuitErrands.takeLastSaid(p);
				said += now == null ? "" : now + " ";
				h.assertTrue(all(item) == total, "always " + total + ": " + all(item) + " " + this + ", before that " + before);
				before = toString();
				for (BlockPos b : stations) {
					bot |= h.getLevel().getBlockEntity(b) instanceof SortingStationBlockEntity be && be.isFetching();
				}
				IronManSentryEntity s = suit();
				if (s != null) {
					ticks++;
					seen.add(SuitStatus.state(s));
					each.accept(s);
				}
			});
		}

		boolean home() {
			return sent && ticks > 0 && pad.be().isFull() && suit() == null;
		}

		@Override
		public String toString() {
			IronManSentryEntity s = suit();
			return "said " + said + ", seen " + seen + ", bot " + bot + ", ticks " + ticks + (s == null ? "" : ", " + SuitStatus.state(s) + " at " + s.blockPosition().subtract(pad.pos()));
		}

		void end() {
			for (List<BlockPos> l : List.of(stations, chests)) {
				for (BlockPos b : l) {
					if (h.getLevel().getBlockEntity(b) instanceof Container c) {
						c.clearContent();
					}
					h.getLevel().removeBlock(b, false);
				}
			}
			h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pad.pos()).inflate(25)).forEach(ItemEntity::discard);
			if (suit() != null) {
				suit().discard();
			}
			leave(h, p);
			pad.end();
		}
	}

	private static ItemStack iron(int n) {
		return new ItemStack(Items.IRON_INGOT, n);
	}

	/** Out of the chests by the Sorter Bot, out of the station by the suit, to its owner; what else lies in the station stays. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 3000)
	public void throughTheStation(GameTestHelper h) {
		Yard y = new Yard(h, 60, 2000);
		SortingStationBlockEntity be = y.station(3, 3, new ItemStack(Items.DIRT, 5));
		Container c = y.chest(3, -3, iron(64), new ItemStack(Items.DIRT, 64), iron(40), new ItemStack(Items.BREAD, 10));
		y.want(Items.IRON_INGOT, Items.BREAD);
		y.run(Items.IRON_INGOT, 104, s -> { });
		h.succeedWhen(() -> {
			h.assertTrue(y.home() && y.p.getInventory().countItem(Items.IRON_INGOT) == 104 && y.p.getInventory().countItem(Items.BREAD) == 10, "brought: " + y);
			h.assertTrue(y.bot && y.seen.contains(SuitStatus.State.AT_SORTER) && y.seen.contains(SuitStatus.State.BRINGING), "through the station: " + y);
			h.assertTrue(be.countItem(Items.DIRT) == 5 && c.countItem(Items.DIRT) == 64 && be.countItem(Items.IRON_INGOT) == 0, "nothing else touched, nothing left");
			y.end();
		});
	}

	/** It lies in the station already: no bot. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void alreadyInTheStation(GameTestHelper h) {
		Yard y = new Yard(h, 60, 2130);
		y.station(3, 3, iron(30));
		y.want(Items.IRON_INGOT);
		y.run(Items.IRON_INGOT, 30, s -> { });
		h.succeedWhen(() -> {
			h.assertTrue(y.home() && y.p.getInventory().countItem(Items.IRON_INGOT) == 30 && !y.bot, y.toString());
			y.end();
		});
	}

	/** 51 blocks is too far: the chest beside its platform, as ever. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
	public void tooFarIsTooFar(GameTestHelper h) {
		Yard y = new Yard(h, 60, 2260);
		y.station(51, 0, iron(30));
		y.chest(1, 0, iron(20));
		y.want(Items.IRON_INGOT);
		y.run(Items.IRON_INGOT, 50, s -> { });
		h.succeedWhen(() -> {
			h.assertTrue(y.home() && y.p.getInventory().countItem(Items.IRON_INGOT) == 20 && !y.seen.contains(SuitStatus.State.AT_SORTER), y.toString());
			h.assertTrue(SorterStations.get(h.getLevel()).near(y.pad.pos(), 50).isEmpty() && SorterStations.get(h.getLevel()).near(y.pad.pos(), 51).size() == 1, "51 off");
			y.end();
			h.assertTrue(SorterStations.get(h.getLevel()).near(y.pad.pos(), 60).isEmpty(), "broken: struck off");
		});
	}

	/** The nearest one has only one of the two kinds: the other comes from the next. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 3000)
	public void theSecondStation(GameTestHelper h) {
		Yard y = new Yard(h, 60, 2390);
		y.station(3, 3, new ItemStack(Items.BREAD, 7));
		y.station(-4, -4, iron(12));
		y.want(Items.IRON_INGOT, Items.BREAD);
		y.run(Items.IRON_INGOT, 12, s -> { });
		h.succeedWhen(() -> {
			h.assertTrue(y.home() && y.p.getInventory().countItem(Items.IRON_INGOT) == 12 && y.p.getInventory().countItem(Items.BREAD) == 7, y.toString());
			y.end();
		});
	}

	/** Eight jobs before it (all the queue holds): it waits its turn. Loaded again halfway it simply asks again. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 8000)
	public void itWaitsItsTurn(GameTestHelper h) {
		Yard y = new Yard(h, 60, 2520);
		SortingStationBlockEntity be = y.station(3, 3);
		y.chest(3, -3, iron(64), new ItemStack(Items.COBBLESTONE, 64));
		y.want(Items.IRON_INGOT);
		boolean[] filled = { false }, again = { false };
		y.run(Items.IRON_INGOT, 64, s -> {
			if (!filled[0]) {
				filled[0] = true;
				for (int i = 0; i < SortingStationBlockEntity.MAX_FETCH_QUEUE; i++) {
					h.assertTrue(be.enqueueFetch(y.p, new ItemStack(Items.COBBLESTONE), SortingStationBlockEntity.FETCH_ONE).getString().isEmpty(), "queued");
				}
			} else if (!again[0] && SuitStatus.state(s) == SuitStatus.State.AT_SORTER && be.fetchQueueSize() == 3) {
				again[0] = true;
				s.load(s.saveWithoutId(new CompoundTag()));
				h.assertTrue(s.duty() != null && SuitStatus.state(s) == SuitStatus.State.FETCHING, "still on its errand");
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(y.home() && again[0] && y.p.getInventory().countItem(Items.IRON_INGOT) == 64, y + " queue " + be.fetchQueueSize());
			h.assertTrue(be.countItem(Items.COBBLESTONE) == 8, "what the owner had fetched stays: " + be.countItem(Items.COBBLESTONE));
			y.end();
		});
	}

	/** The station is broken while it waits: nothing lost, nothing doubled, and it goes home. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 3000)
	public void theStationIsBroken(GameTestHelper h) {
		Yard y = new Yard(h, 60, 2650);
		SortingStationBlockEntity be = y.station(3, 3);
		y.chest(3, -3, iron(64), iron(64));
		y.want(Items.IRON_INGOT);
		boolean[] broken = { false };
		y.run(Items.IRON_INGOT, 128, s -> {
			if (!broken[0] && !be.carried().isEmpty()) {
				broken[0] = true;
				h.getLevel().removeBlock(y.stations.get(0), false);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(broken[0] && y.home(), y.toString());
			y.end();
		});
	}

	/** Called away while the bot is on its way: that trip still ends in the station, and nobody else's things are touched. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 3000)
	public void calledAwayWhileItWaits(GameTestHelper h) {
		Yard y = new Yard(h, 60, 2780);
		SortingStationBlockEntity be = y.station(3, 3);
		y.chest(3, -3, iron(64), iron(64));
		y.want(Items.IRON_INGOT);
		boolean[] called = { false };
		y.run(Items.IRON_INGOT, 128, s -> {
			if (!called[0] && !be.carried().isEmpty()) {
				called[0] = true;
				s.giveDuty(null, 0f);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(called[0] && !be.isRunning() && !be.hasFetchWork() && be.countItem(Items.IRON_INGOT) == 128, y + " in the station " + be.countItem(Items.IRON_INGOT));
			y.end();
		});
	}
}
