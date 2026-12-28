package com.projecthero.mod.client.mixin;

import com.projecthero.mod.incursion.latveria.LatveriaPainter;
import com.projecthero.mod.incursion.latveria.LatveriaSite;

import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** TEMP-HARNESS: how long the painter takes, for the first land and today's. Read through the system properties latveria.time0 and 1. */
@Mixin(value = LatveriaPainter.class, remap = false)
public class IncursionFilmTimeMixin {
	@Unique
	private static final ThreadLocal<Long> START = new ThreadLocal<>();
	@Unique
	private static final long[] SUM = new long[6];

	@Inject(method = "paint", at = @At("HEAD"))
	private static void harness$start(WorldGenLevel level, ChunkAccess chunk, LatveriaSite.Place place, CallbackInfoReturnable<Boolean> ci) {
		START.set(System.nanoTime());
	}

	@Inject(method = "paint", at = @At("RETURN"))
	private static void harness$end(WorldGenLevel level, ChunkAccess chunk, LatveriaSite.Place place, CallbackInfoReturnable<Boolean> ci) {
		long t = System.nanoTime() - START.get();
		int i = place.first() ? 0 : 3;
		synchronized (SUM) {
			SUM[i] += t;
			SUM[i + 1]++;
			SUM[i + 2] = Math.max(SUM[i + 2], t);
			System.setProperty("latveria.time" + i / 3, SUM[i + 1] + " chunks, " + SUM[i] / Math.max(1, SUM[i + 1]) / 1000 + " us each, worst " + SUM[i + 2] / 1000 + " us");
		}
	}
}
