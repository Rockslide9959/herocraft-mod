package com.projecthero.mod.city.cars;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The parking places of a world's Cities. Each car knows its place; when it was driven off, thrown away or wrecked, another one
 * stands there after a while, but never while somebody is looking.
 */
public final class CarPark extends SavedData {
	/** Until an empty place has a car again. */
	public static final int AGAIN = 20 * 60 * 8;
	private static final String NAME = "projecthero_city_cars";

	private static final class Place {
		float yaw;
		/** -1: whatever parks in the street. */
		int kind = -1;
		/** The car that stands here, or null. */
		UUID car;
		/** When one may come, if there is none; and whether it matters if somebody sees that. */
		long from;
		boolean seen;
	}

	private final Map<BlockPos, Place> places = new HashMap<>();

	public static CarPark get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(new Factory<>(CarPark::new, CarPark::load, null), NAME);
	}

	/** A car is there (again). False if another one already is. */
	boolean arrived(CityCarEntity car, BlockPos at, float yaw) {
		Place p = places.computeIfAbsent(at, k -> new Place());
		if (p.car != null && !p.car.equals(car.getUUID())) {
			return false;
		}
		p.car = car.getUUID();
		p.yaw = yaw;
		p.kind = car.kind().ordinal() >= CarKind.POLICE.ordinal() ? car.kind().ordinal() : -1;
		setDirty();
		return true;
	}

	void left(CityCarEntity car, BlockPos at) {
		Place p = places.get(at);
		if (p != null && car.getUUID().equals(p.car)) {
			p.car = null;
			p.seen = false;
			p.from = car.level().getGameTime() + AGAIN;
			setDirty();
		}
	}

	/** One should stand here from now on (where a car of blocks stood): as soon as there is room, seen or not. {@code kind} null: any. */
	public void expect(BlockPos at, float yaw, CarKind kind) {
		Place p = places.computeIfAbsent(at, k -> new Place());
		if (p.car == null) {
			p.yaw = yaw;
			p.kind = kind == null ? -1 : kind.ordinal();
			p.from = 0;
			p.seen = true;
			setDirty();
		}
	}

	/** How many places there are, and how many of them are empty (tests). */
	public int[] count() {
		return new int[] {places.size(), (int) places.values().stream().filter(p -> p.car == null).count()};
	}

	/** Looks after a share of the places each time. */
	void tick(ServerLevel level) {
		long now = level.getGameTime();
		if (now % 40 != 0 || places.isEmpty()) {
			return;
		}
		for (Iterator<Map.Entry<BlockPos, Place>> i = places.entrySet().iterator(); i.hasNext();) {
			Map.Entry<BlockPos, Place> e = i.next();
			Place p = e.getValue();
			BlockPos at = e.getKey();
			if (p.car == null && now >= p.from && level.isPositionEntityTicking(at) && (p.seen || !watched(level, at)) && free(level, at)) {
				long r = level.random.nextLong();
				CityCarEntity c = CityCars.create(level, at, p.yaw, p.kind >= 0 ? CarKind.of(p.kind) : CarKind.street((int) Math.floorMod(r, 100L)), (int) (r >>> 40));
				p.car = c.getUUID();
				setDirty();
				if (!level.addFreshEntity(c)) {
					p.car = null;
					p.from = now + 200;
				}
			}
		}
	}

	private static boolean free(ServerLevel level, BlockPos at) {
		Vec3 m = Vec3.atBottomCenterOf(at);
		AABB box = new AABB(m.x - 1.1, m.y + 0.05, m.z - 1.1, m.x + 1.1, m.y + 1.9, m.z + 1.1);
		return level.noCollision(box) && !level.noBlockCollision(null, box.move(0, -0.2, 0)) && level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box.inflate(1.4, 0, 1.4)).isEmpty();
	}

	private static boolean watched(ServerLevel level, BlockPos at) {
		Vec3 m = Vec3.atCenterOf(at);
		for (ServerPlayer p : level.players()) {
			Vec3 d = m.subtract(p.getEyePosition());
			double far = d.length();
			if (far < 24 || far < 128 && d.normalize().dot(p.getLookAngle()) > 0.2) {
				return true;
			}
		}
		return false;
	}

	/** Lets time go by for the empty places (tests). */
	public void hurry() {
		places.values().forEach(p -> p.from = 0);
	}

	private static CarPark load(CompoundTag t, HolderLookup.Provider r) {
		CarPark c = new CarPark();
		ListTag l = t.getList("Places", Tag.TAG_COMPOUND);
		for (int i = 0; i < l.size(); i++) {
			CompoundTag q = l.getCompound(i);
			Place p = new Place();
			p.yaw = q.getFloat("Yaw");
			p.kind = q.getInt("Kind");
			p.car = q.hasUUID("Car") ? q.getUUID("Car") : null;
			p.from = q.getLong("From");
			p.seen = q.getBoolean("Seen");
			c.places.put(BlockPos.of(q.getLong("Pos")), p);
		}
		return c;
	}

	@Override
	public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
		ListTag l = new ListTag();
		places.forEach((at, p) -> {
			CompoundTag q = new CompoundTag();
			q.putLong("Pos", at.asLong());
			q.putFloat("Yaw", p.yaw);
			q.putInt("Kind", p.kind);
			if (p.car != null) {
				q.putUUID("Car", p.car);
			}
			q.putLong("From", p.from);
			q.putBoolean("Seen", p.seen);
			l.add(q);
		});
		t.put("Places", l);
		return t;
	}
}
