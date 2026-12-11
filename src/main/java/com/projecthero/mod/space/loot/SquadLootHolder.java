package com.projecthero.mod.space.loot;

/** v0.18.5: added to every vanilla loot container block entity by {@code SquadLootContainerMixin}. Null = an ordinary container. */
public interface SquadLootHolder {
	SquadLootData projecthero$squadLoot();

	void projecthero$setSquadLoot(SquadLootData data);
}
