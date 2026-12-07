package com.projecthero.mod.space.village;

import java.util.List;
import java.util.UUID;

import com.projecthero.mod.space.moonfolk.MoonfolkEntity;
import com.projecthero.mod.space.moonfolk.MoonfolkMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2: keeps one village's people. Every resident of the plan has a slot: empty slots fill when a player comes near, and someone
 * who died is replaced after {@link #REPLACE_TICKS}.
 */
public class VillageHeartBlockEntity extends BlockEntity {
	/** How long a lost villager's place stays empty (a Minecraft day). */
	public static final int REPLACE_TICKS = 24_000;
	private static final int INTERVAL = 40, RANGE = 110, MISSING_TICKS = 2_400;

	private VillagePlan plan = new VillagePlan();
	private UUID[] who = new UUID[0];
	private long[] backAt = new long[0];
	private int[] missing = new int[0];

	public VillageHeartBlockEntity(BlockPos pos, BlockState state) {
		super(MoonVillageBlocks.HEART_ENTITY, pos, state);
	}

	/** World generation: these people live here. */
	public void settle(VillagePlan p) {
		plan = p;
		who = new UUID[p.people.size()];
		backAt = new long[who.length];
		missing = new int[who.length];
		setChanged();
	}

	public VillagePlan plan() {
		return plan;
	}

	public List<VillagePlan.Spot> spots(VillagePlan.Use use) {
		return plan.of(use);
	}

	/** Does slot {@code i} belong to this villager? */
	public boolean holds(int i, UUID id) {
		return i >= 0 && i < who.length && id.equals(who[i]);
	}

	/** The villager of slot {@code i} died. */
	public void lost(int i, UUID id, long now) {
		if (holds(i, id)) {
			who[i] = null;
			backAt[i] = now + REPLACE_TICKS;
			setChanged();
		}
	}

	public int residents() {
		int n = 0;
		for (UUID u : who) {
			n += u == null ? 0 : 1;
		}
		return n;
	}

	public static void serverTick(Level l, BlockPos pos, BlockState state, VillageHeartBlockEntity h) {
		if (l instanceof ServerLevel level && h.who.length > 0 && (level.getGameTime() + pos.getX()) % INTERVAL == 0
				&& level.hasNearbyAlivePlayer(pos.getX(), pos.getY(), pos.getZ(), RANGE)) {
			h.keep(level);
		}
	}

	/** Fills the empty places whose time has come. */
	public void keep(ServerLevel level) {
		long now = level.getGameTime();
		boolean all = true; // every corner of the village is running, so a villager we can't find is really gone
		for (int dx = -48; dx <= 48; dx += 48) {
			for (int dz = -48; dz <= 48; dz += 48) {
				all &= level.isPositionEntityTicking(worldPosition.offset(dx, 0, dz));
			}
		}
		for (int i = 0; i < who.length; i++) {
			if (who[i] != null) {
				Entity e = level.getEntity(who[i]);
				missing[i] = e == null && all ? missing[i] + INTERVAL : 0;
				if (missing[i] >= MISSING_TICKS) {
					missing[i] = 0;
					who[i] = null;
					backAt[i] = now;
				}
			} else if (now >= backAt[i]) {
				spawn(level, i);
			}
		}
	}

	private void spawn(ServerLevel level, int i) {
		VillagePlan.Resident r = plan.people.get(i);
		VillagePlan.Use work = r.job().work();
		List<VillagePlan.Spot> at = backAt[i] == 0 && work != null ? plan.of(work) : List.of();
		if (at.isEmpty()) {
			at = r.bed() >= 0 && r.bed() < plan.spots.size() ? List.of(plan.spots.get(r.bed())) : plan.of(VillagePlan.Use.SIT);
		}
		VillagePlan.Spot s = at.isEmpty() ? null : at.get(i % at.size());
		BlockPos p = s == null ? worldPosition.above() : s.pos();
		if (!level.isPositionEntityTicking(p)) {
			return;
		}
		MoonfolkEntity e = MoonfolkMod.MOONFOLK.create(level);
		if (e == null) {
			return;
		}
		e.settle(r, worldPosition, i);
		e.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, s == null ? 0 : s.yaw(), 0);
		e.yBodyRot = e.yHeadRot = e.getYRot();
		if (level.addFreshEntity(e)) {
			who[i] = e.getUUID();
			missing[i] = 0;
			setChanged();
		}
	}

	@Override
	protected void saveAdditional(CompoundTag t, HolderLookup.Provider reg) {
		super.saveAdditional(t, reg);
		t.put("Plan", plan.save());
		t.putLongArray("BackAt", backAt);
		for (int i = 0; i < who.length; i++) {
			if (who[i] != null) {
				t.putUUID("Who" + i, who[i]);
			}
		}
	}

	@Override
	protected void loadAdditional(CompoundTag t, HolderLookup.Provider reg) {
		super.loadAdditional(t, reg);
		plan = VillagePlan.load(t.getCompound("Plan"));
		who = new UUID[plan.people.size()];
		missing = new int[who.length];
		long[] b = t.getLongArray("BackAt");
		backAt = b.length == who.length ? b : new long[who.length];
		for (int i = 0; i < who.length; i++) {
			who[i] = t.hasUUID("Who" + i) ? t.getUUID("Who" + i) : null;
		}
	}
}
