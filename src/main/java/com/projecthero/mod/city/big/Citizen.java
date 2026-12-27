package com.projecthero.mod.city.big;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.VillagerProfession;

/** Somebody who lives in a big City: always known to the City, a real villager only while a player is near. */
public final class Citizen {
	public final int id;
	UUID uuid;
	/** Places in {@link CitizenNames}. */
	int first;
	int last;

	int homeLot = -1;
	BlockPos bed;
	BlockPos homeStand;
	int jobLot = -1;
	BlockPos site;
	BlockPos jobStand;
	VillagerProfession profession = VillagerProfession.NONE;

	/** One of the police officers a player paid for: no desk of their own, all day out on the avenues. */
	boolean officer;

	/** Game time of the birth of a child born here, or -1. */
	long born = -1;
	/** Day and tick somebody new comes by train, or -1. */
	long arriveDay = -1;
	int arriveAt;

	/** True while a villager in the world is this person. {@link #serial} says which one, should an old copy turn up. */
	boolean real;
	int serial;
	/** The villager as it last was (trades, health, inventory), or null if there never was one. */
	CompoundTag body;
	/** When {@link #body} was taken (a child grows meanwhile). */
	long bodyAt;

	/** Taken by kidnappers until this game time at the latest, or 0. */
	long away;

	// not saved
	DayPlan plan;
	java.util.concurrent.CompletableFuture<DayPlan> planning;
	long missingSince = -1;
	Walk walk;
	/** Where they have gone below while the sirens go, or null. */
	BlockPos shelter;

	/** How far a real villager has got. */
	/** Their brain works every so many ticks: 1 near a player, 2 or 3 further off. */
	int pace = 1;

	static final class Walk {
		int part = -1;
		long day = -1;
		java.util.List<BlockPos> route;
		int next;
		/** Where on the pavement they walk to: not everybody in the same line. */
		BlockPos to;
		int toFor = -1;
		long movedAt;
		double nearest = Double.MAX_VALUE;
		/** Where they were seen last when they had got no nearer for a while, and since when they stand there. */
		BlockPos mark;
		long markAt;
		BlockPos stroll;
		long strollUntil;
		/** Where they go in the drill with this number. */
		int drill;
		DayPlan.Part drillPart;
	}

	Citizen(int id) {
		this.id = id;
	}

	public String name() {
		return CitizenNames.full(first, last);
	}

	public VillagerProfession profession() {
		return profession;
	}

	public BlockPos bed() {
		return bed;
	}

	public BlockPos workplace() {
		return site;
	}

	public int homeLot() {
		return homeLot;
	}

	public int jobLot() {
		return jobLot;
	}

	public boolean real() {
		return real;
	}

	boolean child(long now) {
		return born >= 0 && now - born < 24000;
	}

	void home(CityPlaces.Home h) {
		homeLot = h == null ? -1 : h.lot();
		bed = h == null ? null : h.bed();
		homeStand = h == null ? null : h.stand();
		plan = null;
	}

	void job(CityPlaces.Job j) {
		jobLot = j == null ? -1 : j.lot();
		site = j == null ? null : j.site();
		jobStand = j == null ? null : j.stand();
		profession = j == null ? VillagerProfession.NONE : j.profession();
		plan = null;
	}

	private static void put(CompoundTag t, String key, BlockPos p) {
		if (p != null) {
			t.putLong(key, p.asLong());
		}
	}

	private static BlockPos pos(CompoundTag t, String key) {
		return t.get(key) instanceof LongTag l ? BlockPos.of(l.getAsLong()) : null;
	}

	CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putInt("Id", id);
		t.putUUID("UUID", uuid);
		t.putIntArray("Name", new int[] {first, last});
		t.putIntArray("Lots", new int[] {homeLot, jobLot});
		put(t, "Bed", bed);
		put(t, "Home", homeStand);
		put(t, "Site", site);
		put(t, "Work", jobStand);
		t.putString("Job", BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession).toString());
		t.putLong("Born", born);
		t.putLong("ArriveDay", arriveDay);
		t.putInt("ArriveAt", arriveAt);
		t.putBoolean("Real", real);
		t.putInt("Serial", serial);
		t.putBoolean("Officer", officer);
		t.putLong("Away", away);
		if (body != null) {
			t.put("Body", body);
			t.putLong("BodyAt", bodyAt);
		}
		return t;
	}

	static Citizen load(CompoundTag t) {
		Citizen c = new Citizen(t.getInt("Id"));
		c.uuid = t.getUUID("UUID");
		int[] n = t.getIntArray("Name");
		c.first = n[0];
		c.last = n[1];
		int[] l = t.getIntArray("Lots");
		c.homeLot = l[0];
		c.jobLot = l[1];
		c.bed = pos(t, "Bed");
		c.homeStand = pos(t, "Home");
		c.site = pos(t, "Site");
		c.jobStand = pos(t, "Work");
		c.profession = BuiltInRegistries.VILLAGER_PROFESSION.get(ResourceLocation.parse(t.getString("Job")));
		c.born = t.getLong("Born");
		c.arriveDay = t.getLong("ArriveDay");
		c.arriveAt = t.getInt("ArriveAt");
		c.real = t.getBoolean("Real");
		c.serial = t.getInt("Serial");
		c.officer = t.getBoolean("Officer");
		c.away = t.getLong("Away");
		if (t.contains("Body", Tag.TAG_COMPOUND)) {
			c.body = t.getCompound("Body");
			c.bodyAt = t.getLong("BodyAt");
		}
		return c;
	}
}
