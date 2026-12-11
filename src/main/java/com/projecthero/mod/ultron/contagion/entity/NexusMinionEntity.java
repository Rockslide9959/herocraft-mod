package com.projecthero.mod.ultron.contagion.entity;

import java.util.UUID;

import com.projecthero.mod.ultron.contagion.ContagionState;
import com.projecthero.mod.ultron.entity.UltronRobot;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * v0.18.4: a robot an Ultron Nexus builds for itself (the {@link UltronGruntEntity Grunt} and the {@link UltronEnforcerEntity
 * Enforcer}) -- the Contagion's answer to "Nanite Samples only drop from a broken Nexus". It remembers its Nexus (so the spire
 * can count its own), carries {@link com.projecthero.mod.ultron.contagion.Contagion#UNIT_TAG} like every Contagion unit, and
 * {@link #nexusGone} tells it when its spire no longer stands.
 */
public abstract class NexusMinionEntity extends UltronRobot {
	private UUID nexusId;

	protected NexusMinionEntity(EntityType<? extends NexusMinionEntity> type, Level level) {
		super(type, level);
	}

	public UUID nexusId() {
		return nexusId;
	}

	public void bindToNexus(UUID id) {
		this.nexusId = id;
	}

	/** True when this robot was built by a Nexus whose record is gone (it fell, or the Contagion was stopped). */
	protected boolean nexusGone(ServerLevel server) {
		return nexusId != null && !ContagionState.get(server).nexus.containsKey(nexusId);
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (nexusId != null) {
			tag.putUUID("UltronNexus", nexusId);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		nexusId = tag.hasUUID("UltronNexus") ? tag.getUUID("UltronNexus") : null;
	}
}
