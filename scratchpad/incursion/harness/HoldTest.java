package com.projecthero.mod.incursion.hold;

import net.minecraft.server.level.ServerPlayer;

/** TEMP-HARNESS (not shipped): no waiting for the rest. */
public final class HoldTest {
	/** While filming: the strength never runs out. */
	public static boolean keep;

	public static void full(ServerPlayer p) {
		if (keep && Holding.of(p) != null) {
			try {
				var f = Hold.class.getDeclaredField("strength");
				f.setAccessible(true);
				f.setFloat(Holding.of(p), Hold.FULL);
			} catch (ReflectiveOperationException x) {
				x.printStackTrace(System.out);
			}
		}
	}

	/** As if they had held it this long, with this much strength lost. */
	public static void harder(ServerPlayer p, int ticks, float strength) {
		try {
			var all = Holding.class.getDeclaredField("ALL");
			all.setAccessible(true);
			Object run = ((java.util.Map<?, ?>) all.get(null)).get(p.getUUID());
			var f = run.getClass().getDeclaredField("ticks");
			f.setAccessible(true);
			f.setInt(run, ticks);
			var told = run.getClass().getDeclaredField("told");
			told.setAccessible(true);
			told.setInt(run, ticks);
			while (Holding.of(p).strength() > strength) {
				Holding.of(p).hurt();
			}
		} catch (ReflectiveOperationException x) {
			x.printStackTrace(System.out);
		}
	}

	public static void fresh(ServerPlayer p) {
		var id = com.projecthero.mod.ProjectHeroMod.id("incursion_hold_rest");
		p.removeAttached(net.fabricmc.fabric.impl.attachment.AttachmentRegistryImpl.get(id));
	}
}
