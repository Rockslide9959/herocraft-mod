package com.projecthero.mod.client.saiyan;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanLook;

import net.minecraft.world.entity.player.Player;

/**
 * v0.17.3: what the Saiyan visuals read for a player -- the core's {@link Saiyan} state, or a client-only debug override (set only
 * by the filming harness, scratchpad/saiyan/). The override never reaches the server.
 */
public final class SaiyanFx {
	private record Override(SaiyanForm form, boolean charging, long transformAt, int kaioken, SaiyanLook look) {
	}

	private static final Map<UUID, Override> DEBUG = new ConcurrentHashMap<>();

	private SaiyanFx() {
	}

	public static SaiyanForm form(Player p) {
		Override o = DEBUG.get(p.getUUID());
		return o != null ? o.form : Saiyan.form(p);
	}

	public static boolean charging(Player p) {
		Boolean scene = com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.charging(p); // v0.18.5: a cutscene powering up
		if (scene != null) {
			return scene;
		}
		Override o = DEBUG.get(p.getUUID());
		return o != null ? o.charging : Saiyan.charging(p);
	}

	/** Kaioken is on: the red flame outside the aura. */
	public static boolean kaioken(Player p) {
		return kaiokenLevel(p) > 0;
	}

	/** Kaioken's level for its look, 0 (off) to 3. */
	public static int kaiokenLevel(Player p) {
		Override o = DEBUG.get(p.getUUID());
		if (o != null) {
			return o.kaioken;
		}
		SaiyanForm f = Saiyan.form(p);
		// (Super Saiyan Blue Kaioken's look has its red flame built in)
		return f.line == SaiyanForm.Line.KAIOKEN ? f.kaiokenLevel() : f != SaiyanForm.SSB_KAIOKEN && Saiyan.kaioken(p) ? 1 : 0;
	}

	/** The visual style of the form he is in (Kaioken apart): the aura and the tail follow it. */
	public static SaiyanLook look(Player p) {
		SaiyanLook scene = com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.look(p); // v0.18.5: a cutscene's colour changes
		if (scene != null) {
			return scene;
		}
		Override o = DEBUG.get(p.getUUID());
		return o != null ? o.look : Saiyan.form(p).look();
	}

	/** Ticks since the current form began; MAX_VALUE when long settled. */
	public static int transformingTicks(Player p) {
		Override o = DEBUG.get(p.getUUID());
		if (o == null) {
			return Saiyan.transformingTicks(p);
		}
		long t = p.level().getGameTime() - o.transformAt;
		return t < 0 || t > 100000 ? Integer.MAX_VALUE : (int) t;
	}

	/** Anything to draw for {@code p} (Super Saiyan, Kaioken, charging, or boosting through the air). */
	public static boolean active(Player p) {
		return look(p) != SaiyanLook.BASE || charging(p) || kaioken(p) || Saiyan.boosting(p);
	}

	// ---------------------------------------------------------------- debug override (harness only)

	/** Shows {@code look} on {@code p} for this client only; {@code burst} plays the transformation flash. */
	public static void debugLook(Player p, SaiyanLook look, int kaiokenLevel, boolean charging, boolean burst) {
		SaiyanForm f = look == SaiyanLook.BASE ? SaiyanForm.BASE : look == SaiyanLook.UI_MASTERED ? SaiyanForm.ULTRA : SaiyanForm.SSJ;
		Override o = DEBUG.get(p.getUUID());
		DEBUG.put(p.getUUID(), new Override(f, charging, burst ? p.level().getGameTime() : o != null ? o.transformAt : Long.MIN_VALUE / 2, kaiokenLevel, look));
	}

	public static void debugClear(Player p) {
		DEBUG.remove(p.getUUID());
	}

	public static void clearAll() {
		DEBUG.clear();
	}
}
