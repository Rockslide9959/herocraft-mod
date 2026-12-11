package com.projecthero.mod.gametest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.Ticket;
import net.minecraft.util.SortedArraySet;

/** v0.18.5 (tests only): the chunk tickets, so a test can check the Bifrost let go of every chunk it held. */
@Mixin(DistanceManager.class)
public interface DistanceManagerTicketsAccessor {
	@Accessor("tickets")
	Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> projecthero$tickets();
}
