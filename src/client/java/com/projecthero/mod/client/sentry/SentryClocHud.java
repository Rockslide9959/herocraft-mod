package com.projecthero.mod.client.sentry;

import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.sentry.SentryReform;
import com.projecthero.mod.sentry.network.SentryClocPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * v0.18.11 CLOC on the client: the lines in the Sentry's own HUD column (so it can cover nothing) that says which event is running, how
 * far off, and with an arrow which way to turn for it. It fades out at the end of its time.
 */
final class SentryClocHud {
	/** Ahead, then clockwise. */
	private static final String[] ARROWS = { "\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196" };
	private static SentryClocPayload shown;
	private static long since;

	private SentryClocHud() {
	}

	static void receive(SentryClocPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			shown = p;
			since = mc.level.getGameTime();
		}
	}

	static void clear() {
		shown = null;
	}

	/** The lines right now (none: empty). */
	static java.util.List<VanillaHud.Tag> tags(LocalPlayer p, float partial) {
		if (shown == null || SentryReform.reforming(p)) {
			return java.util.List.of();
		}
		float age = p.level().getGameTime() - since + partial;
		if (age < 0f || age >= shown.ticks()) {
			shown = null;
			return java.util.List.of();
		}
		double dx = shown.at().getX() + 0.5 - p.getX(), dz = shown.at().getZ() + 0.5 - p.getZ();
		float turn = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f - p.getYRot());
		String arrow = ARROWS[Math.floorMod(Math.round(turn / 45f), 8)];
		float alpha = Math.min(1f, Math.min(age / 10f, (shown.ticks() - age) / 30f));
		int a = Math.max(8, Math.round(255 * alpha)); // (a font alpha under 4 draws solid)
		int colour = a << 24 | 0x9FD8FF;
		// two tags: the column breaks between them, so a long event name never pushes the distance off its end
		return java.util.List.of(new VanillaHud.Tag(Component.translatable("hud.projecthero.sentry.cloc", arrow, (int) Math.round(Math.sqrt(dx * dx + dz * dz))).getString(), colour),
				new VanillaHud.Tag(shown.name().getString(), colour));
	}
}
