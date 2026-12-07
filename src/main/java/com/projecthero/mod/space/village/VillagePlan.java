package com.projecthero.mod.space.village;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.space.moonfolk.MoonfolkJob;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** v0.18.2: what a village's people need to know about it: who lives there and where they sleep, work, sit and stroll. */
public final class VillagePlan {
	public enum Use {
		BED, SIT, STROLL, MINER, AIR_KEEPER, FARMER, SMITH, ELDER
	}

	/** A place to be: the feet cell, the way to face there, and what for. */
	public record Spot(Use use, BlockPos pos, float yaw) {
	}

	/** One of the villagers. {@code bed} indexes {@link #spots}, or -1. */
	public record Resident(MoonfolkJob job, boolean female, boolean child, int look, int bed) {
	}

	public final List<Spot> spots = new ArrayList<>();
	public final List<Resident> people = new ArrayList<>();

	public List<Spot> of(Use use) {
		return spots.stream().filter(s -> s.use == use).toList();
	}

	/** The same plan moved sideways (local to world). */
	public VillagePlan moved(int dx, int dz) {
		VillagePlan p = new VillagePlan();
		for (Spot s : spots) {
			p.spots.add(new Spot(s.use, s.pos.offset(dx, 0, dz), s.yaw));
		}
		p.people.addAll(people);
		return p;
	}

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		ListTag sl = new ListTag();
		for (Spot s : spots) {
			CompoundTag c = new CompoundTag();
			c.putString("use", s.use.name());
			c.putLong("pos", s.pos.asLong());
			c.putFloat("yaw", s.yaw);
			sl.add(c);
		}
		t.put("spots", sl);
		ListTag pl = new ListTag();
		for (Resident r : people) {
			CompoundTag c = new CompoundTag();
			c.putString("job", r.job.name());
			c.putBoolean("female", r.female);
			c.putBoolean("child", r.child);
			c.putInt("look", r.look);
			c.putInt("bed", r.bed);
			pl.add(c);
		}
		t.put("people", pl);
		return t;
	}

	public static VillagePlan load(CompoundTag t) {
		VillagePlan p = new VillagePlan();
		for (Tag x : t.getList("spots", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) x;
			p.spots.add(new Spot(Use.valueOf(c.getString("use")), BlockPos.of(c.getLong("pos")), c.getFloat("yaw")));
		}
		for (Tag x : t.getList("people", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) x;
			p.people.add(new Resident(MoonfolkJob.valueOf(c.getString("job")), c.getBoolean("female"), c.getBoolean("child"), c.getInt("look"), c.getInt("bed")));
		}
		return p;
	}
}
