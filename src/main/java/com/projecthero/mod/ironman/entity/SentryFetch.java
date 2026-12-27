package com.projecthero.mod.ironman.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.sorter.SorterStations;
import com.projecthero.mod.ironman.sorter.SortingStationBlockEntity;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.StarboundCall;
import com.projecthero.mod.ironman.suit.SuitHold;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "it searches for the nearest stark sorter within 50 blocks and then searches for the item in the stark sorter and then if it finds
 * it, uses the stark sorter to fetch the item, then it grabs the item from the stark sorter and brings it back to you"): one suit's errand.
 *
 * <p>The nearest Sorting Station first; what that one doesn't have, the next one is asked for, and at last the chests beside its platform. At a
 * station the suit waits while the Sorter Bot brings things out of the chests ({@link SortingStationBlockEntity#askForSuit}: the station's own queue),
 * and takes them out of it. Things are only ever in a chest, with the bot, in the station or in the hold: a suit called away leaves them where they
 * are, and after a restart it simply asks again.
 */
final class SentryFetch {
	static final double RANGE = 50;
	/** Nothing has moved for it in this long: the sorter is busy. */
	private static final int PATIENCE = 900;
	private static final int LAND = 120;

	private enum Leg {
		LOOK, PAD, SORTER, OWNER
	}

	private final SentryDuty d;
	private Leg leg = Leg.LOOK;
	/** The platform whose chests it may use, or null; and round which point it looks for stations. */
	private BlockPos pad, centre;
	private boolean padDone, begun;
	/** The kinds it still has to find, and how many stacks it has. */
	private List<ResourceLocation> left = new ArrayList<>();
	private int kinds = 1, got;

	// (not saved: after a restart it looks round again)
	private final Set<BlockPos> tried = new HashSet<>();
	private BlockPos sorter;
	private int look, patience, moved;
	private boolean arrived, unloadOnly, busy, full;
	/** At the station: which of {@link #left}, how many slots that kind has filled, and which sorts were asked for already. */
	private int kind, mine;
	private final List<ItemStack> asked = new ArrayList<>();
	private SortingStationBlockEntity.FetchJob job;

	SentryFetch(SentryDuty d, BlockPos pad, BlockPos centre) {
		this.d = d;
		this.pad = pad;
		this.centre = centre;
	}

	boolean atSorter() {
		return leg == Leg.SORTER && arrived;
	}

	boolean bringing() {
		return leg == Leg.OWNER;
	}

	/** Is it still standing there for {@code j}? */
	boolean awaits(SortingStationBlockEntity.FetchJob j) {
		return leg == Leg.SORTER && job == j;
	}

	boolean tick(IronManSentryEntity s, ServerLevel level) {
		ServerPlayer who = StarboundCall.owner(level.getServer(), s.ownerId());
		if (d.rest > 0) {
			d.rest--;
			s.standStill();
			return true;
		}
		s.reaching(false);
		if (who == null || who.level() != level || !who.isAlive()) {
			d.done(s, level, null); // nobody to ask whether it may, nobody to bring it to (what it has stays in the hold)
			return true;
		}
		if (!begun) {
			begun = true;
			left = new ArrayList<>(SuitOrders.of(who).wanted().getOrDefault(s.suitId(), List.of()));
			kinds = Math.max(1, left.size());
			unloadOnly = pad != null && SuitHold.used(s.stack(1)) > 0; // room first
		}
		switch (leg) {
			case LOOK -> look(s, level, who);
			case PAD -> {
				int there = d.fly(s, level);
				if (there < 0) {
					padDone = true;
					unloadOnly = false;
					away(s);
				} else if (there > 0) {
					atPad(s, level, who);
				}
			}
			case SORTER -> {
				if (arrived) {
					atSorter(s, level, who);
					return true;
				}
				int there = d.fly(s, level);
				if (there < 0) {
					tried.add(sorter);
					away(s);
				} else if (there > 0) {
					arrived = true;
					s.standAt(d.spot, facing(d.spot, Vec3.atCenterOf(sorter)), IronManSentryEntity.REGULAR);
				}
			}
			case OWNER -> bring(s, level, who);
		}
		return true;
	}

	/** On to wherever is next. */
	private void away(IronManSentryEntity s) {
		s.forgetTrip();
		leg = Leg.LOOK;
		arrived = false;
		job = null;
		look = 0;
	}

	private void to(Leg to, Vec3 spot) {
		leg = to;
		d.spot = spot;
		d.ticks = 0;
		arrived = false;
	}

	// ------------------------------------------------------------------ where?

	private void look(IronManSentryEntity s, ServerLevel level, ServerPlayer who) {
		if (unloadOnly) {
			to(Leg.PAD, Vec3.atBottomCenterOf(pad.above()));
			return;
		}
		SorterStations stations = SorterStations.get(level);
		for (BlockPos at : left.isEmpty() ? List.<BlockPos>of() : stations.near(centre, RANGE)) {
			if (tried.contains(at)) {
				continue;
			}
			if (!level.isPositionEntityTicking(at)) {
				if (look % 40 == 0) {
					SentryLend.ticket(level, at);
				}
				if (++look < LAND) { // (that land is still coming)
					hold(s);
					return;
				}
				look = 0;
				tried.add(at);
				continue;
			}
			look = 0;
			SortingStationBlockEntity be = level.getBlockEntity(at) instanceof SortingStationBlockEntity b ? b : null;
			if (be == null) {
				stations.remove(at);
				continue;
			}
			Vec3 by = !level.mayInteract(who, at) || left.stream().allMatch(k -> be.offers(BuiltInRegistries.ITEM.get(k), who).isEmpty()) ? null : SentrySendHome.beside(level, s, at);
			if (by == null) {
				tried.add(at);
				continue;
			}
			sorter = at;
			kind = mine = patience = 0;
			asked.clear();
			to(Leg.SORTER, by);
			return;
		}
		if (!padDone && pad != null && !left.isEmpty()
				&& (!level.isPositionEntityTicking(pad) || left.stream().anyMatch(k -> SuitHold.beside(level, pad, who, BuiltInRegistries.ITEM.get(k))))) {
			to(Leg.PAD, Vec3.atBottomCenterOf(pad.above()));
			return;
		}
		if (got > 0) {
			to(Leg.OWNER, s.position());
		} else {
			d.done(s, level, busy ? "sorter_busy" : full ? "sorter_full" : "nothing");
		}
	}

	private static void hold(IronManSentryEntity s) {
		if (s.onGround()) {
			s.standStill();
		} else {
			s.hang();
		}
	}

	// ------------------------------------------------------------------ the chests beside its platform

	private void atPad(IronManSentryEntity s, ServerLevel level, ServerPlayer who) {
		s.standAt(d.spot, s.getYRot(), IronManSentryEntity.REGULAR);
		ItemStack chest = s.stack(1).copy();
		SuitHold.unload(level, pad, chest, who);
		if (!unloadOnly) {
			padDone = true;
			got += SuitHold.load(level, pad, chest, who, left, SuitHold.SLOTS / kinds);
			left.clear();
			d.rest = SentryDuty.REST / 2;
		}
		unloadOnly = false;
		s.hold(SuitHold.read(chest));
		away(s);
	}

	// ------------------------------------------------------------------ at a station

	private void atSorter(IronManSentryEntity s, ServerLevel level, ServerPlayer who) {
		s.standStill();
		if (d.ticks % 40 == 1) {
			SentryLend.ticket(level, sorter);
		}
		if (!(level.getBlockEntity(sorter) instanceof SortingStationBlockEntity be)) { // broken: what it held lies there
			tried.add(sorter);
			away(s);
			return;
		}
		if (job != null) {
			boolean over = be.isOver(job);
			int now = be.progress(job);
			patience = now != moved ? 0 : patience + 1;
			moved = now;
			if (!over && patience > PATIENCE) {
				be.cancel(job);
				busy = over = true;
			}
			if (over) {
				full |= job.full();
				take(s, level, be, job.proto(), job.fetched(), true);
				job = null;
				patience = 0;
			}
			return;
		}
		if (kind >= left.size()) { // everything this one can give
			tried.add(sorter);
			d.rest = Math.max(d.rest, 6);
			away(s);
			return;
		}
		for (SortingStationBlockEntity.Offer o : be.offers(BuiltInRegistries.ITEM.get(left.get(kind)), who)) {
			int room = room(s, o.proto());
			if (room <= 0 || asked.stream().anyMatch(a -> ItemStack.isSameItemSameComponents(a, o.proto()))) {
				continue;
			}
			if (o.inStation() > 0) {
				take(s, level, be, o.proto(), Math.min(room, o.inStation()), false);
				return;
			}
			if (be.roomFor(o.proto()) <= 0) {
				full = true;
				continue;
			}
			job = be.askForSuit(who, s.getUUID(), o.proto(), Math.min(room, o.inChests()));
			if (job != null) {
				asked.add(o.proto().copy());
				moved = be.progress(job);
				patience = 0;
			} else if (++patience > PATIENCE) {
				busy = true;
				tried.add(sorter);
				away(s);
			}
			return;
		}
		if (mine > 0) {
			left.remove(kind);
		} else {
			kind++;
		}
		mine = 0;
	}

	/** How many of {@code proto} still go into its hold as part of this kind's share. */
	private int room(IronManSentryEntity s, ItemStack proto) {
		int room = 0, free = SuitHold.SLOTS / kinds - mine;
		for (ItemStack i : SuitHold.read(s.stack(1))) {
			if (i.isEmpty()) {
				room += free-- > 0 ? proto.getMaxStackSize() : 0;
			} else if (ItemStack.isSameItemSameComponents(i, proto)) {
				room += Math.max(0, proto.getMaxStackSize() - i.getCount());
			}
		}
		return room;
	}

	/** Out of the station into the hold. */
	private void take(IronManSentryEntity s, ServerLevel level, SortingStationBlockEntity be, ItemStack proto, int n, boolean fetched) {
		int room = Math.min(n, room(s, proto));
		int have = room <= 0 ? 0 : be.takeForSuit(proto, room, fetched);
		if (have <= 0) {
			return; // somebody was quicker
		}
		List<ItemStack> all = SuitHold.read(s.stack(1));
		for (boolean fresh : new boolean[] { false, true }) {
			for (int i = 0; i < all.size() && have > 0; i++) {
				ItemStack in = all.get(i);
				int add = fresh ? in.isEmpty() ? Math.min(have, proto.getMaxStackSize()) : 0
						: ItemStack.isSameItemSameComponents(in, proto) ? Math.min(have, proto.getMaxStackSize() - in.getCount()) : 0;
				if (add <= 0) {
					continue;
				}
				all.set(i, proto.copyWithCount(in.getCount() + add));
				have -= add;
				mine += fresh ? 1 : 0;
				got++;
			}
		}
		s.hold(all);
		s.reaching(true);
		d.rest = 12;
		level.playSound(null, sorter, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7f, 0.8f);
	}

	// ------------------------------------------------------------------ and to its owner

	private void bring(IronManSentryEntity s, ServerLevel level, ServerPlayer who) {
		if (d.ticks % 20 == 1) {
			d.spot = s.landingSpot(level, who);
		}
		int there = d.fly(s, level);
		if (there < 0) {
			SentryDuty.noWay(s);
		} else if (there > 0) {
			s.standAt(d.spot, who.getYRot() + 180f, IronManSentryEntity.REGULAR);
			if (SuitHold.handOver(who, s)) {
				d.done(s, level, "brought");
			} else { // it waits here with the rest
				s.endDuty();
				SentryDuty.say(s, ChatFormatting.GOLD, "pockets", EraThreeCall.name(s.suitId()));
			}
		}
	}

	private static float facing(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * (180.0 / Math.PI)) - 90f;
	}

	// ------------------------------------------------------------------ saved with the duty

	void save(CompoundTag t) {
		if (pad != null) {
			t.putLong("Pad", pad.asLong());
		}
		t.putLong("Centre", centre.asLong());
		t.putBoolean("PadDone", padDone);
		t.putBoolean("Loaded", leg == Leg.OWNER);
		if (begun) {
			ListTag l = new ListTag();
			left.forEach(k -> l.add(StringTag.valueOf(k.toString())));
			t.put("Left", l);
			t.putInt("Kinds", kinds);
			t.putInt("Got", got);
		}
	}

	static SentryFetch load(SentryDuty d, CompoundTag t) {
		BlockPos old = BlockPos.containing(d.spot).below();
		SentryFetch f = new SentryFetch(d, t.contains("Centre") ? t.contains("Pad") ? BlockPos.of(t.getLong("Pad")) : null : old,
				t.contains("Centre") ? BlockPos.of(t.getLong("Centre")) : old);
		f.padDone = t.getBoolean("PadDone");
		if (t.contains("Left")) {
			f.begun = true;
			t.getList("Left", Tag.TAG_STRING).forEach(k -> {
				ResourceLocation id = ResourceLocation.tryParse(k.getAsString());
				if (id != null) {
					f.left.add(id);
				}
			});
			f.kinds = Math.max(1, t.getInt("Kinds"));
			f.got = t.getInt("Got");
		}
		if (t.getBoolean("Loaded")) {
			f.begun = true;
			f.leg = Leg.OWNER;
		}
		return f;
	}
}
