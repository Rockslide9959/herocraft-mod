package com.projecthero.mod.wolverine.chamber;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The tank's master block: notices who steps in, opens again when a run is over, and tells clients who is inside and when it burst. */
public class AdamantiumChamberBlockEntity extends BlockEntity {
	/** The player in the tank (synced, so the needles and the liquid follow his run), or null. */
	private UUID occupant;
	/** Game time the glass blew out (it grows back {@link AdamantiumChamber#GLASS_TICKS} later), 0 = whole. */
	private long burstAt;
	private final Set<UUID> inside = new HashSet<>();
	/** Client: how far the front is shut, and how full the tank is, 0..1, this tick and the last. */
	public float lid, lidO, fill, fillO;

	public AdamantiumChamberBlockEntity(BlockPos pos, BlockState state) {
		super(AdamantiumChamber.BLOCK_ENTITY, pos, state);
	}

	public UUID occupant() {
		return occupant;
	}

	public boolean glassBroken() {
		return burstAt != 0L && level != null && level.getGameTime() - burstAt < AdamantiumChamber.GLASS_TICKS;
	}

	void occupant(UUID id) {
		occupant = id;
		changed();
	}

	void burst() {
		burstAt = level.getGameTime();
		changed();
	}

	private void changed() {
		setChanged();
		level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, AdamantiumChamberBlockEntity be) {
		if (level.getGameTime() % 5 != 0) {
			return;
		}
		if (state.getValue(AdamantiumChamberBlock.CLOSED)) {
			if (!AdamantiumChamber.busy(level, pos)) {
				AdamantiumChamberBlock.setClosed(level, pos, false); // whoever was in here is gone
				be.occupant(null);
			}
			return;
		}
		Vec3 c = AdamantiumChamberBlock.centre(pos, state.getValue(AdamantiumChamberBlock.FACING));
		Set<UUID> now = new HashSet<>();
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(c.x - 0.45, c.y - 0.1, c.z - 0.45, c.x + 0.45, c.y + 1.8, c.z + 0.45))) {
			if (Math.abs(p.getX() - c.x) < 0.45 && Math.abs(p.getZ() - c.z) < 0.45 && !p.isSpectator()) {
				now.add(p.getUUID());
				if (!be.glassBroken() && be.inside.add(p.getUUID())) { // still in there when the glass is back: asked then
					AdamantiumChamber.offer(p, pos);
				}
			}
		}
		be.inside.retainAll(now);
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, AdamantiumChamberBlockEntity be) {
		be.lidO = be.lid;
		be.fillO = be.fill;
		boolean shut = state.getValue(AdamantiumChamberBlock.CLOSED);
		be.lid = Math.clamp(be.lid + (shut ? 0.08f : -0.08f), 0.0f, 1.0f);
		be.fill = be.glassBroken() ? 0.0f : Math.clamp(be.fill + (shut && be.lid >= 1.0f ? 0.03f : -0.05f), 0.0f, 1.0f);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		if (occupant != null) {
			tag.putUUID("occupant", occupant);
		}
		tag.putLong("burst_at", burstAt);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		occupant = tag.hasUUID("occupant") ? tag.getUUID("occupant") : null;
		burstAt = tag.getLong("burst_at");
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
