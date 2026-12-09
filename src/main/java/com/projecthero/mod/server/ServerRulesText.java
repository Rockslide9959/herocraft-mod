package com.projecthero.mod.server;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** v0.18.2 server rules: dimension names and "2 days 3 h" for messages. */
public final class ServerRulesText {
	private ServerRulesText() {
	}

	/** "The Moon", "Mars", "The End"... and the plain id for a dimension nobody named. */
	public static Component dim(ResourceLocation id) {
		return Component.translatableWithFallback("projecthero.server.dim." + id.getNamespace() + "." + id.getPath(), id.toString());
	}

	public static Component dim(ResourceKey<Level> key) {
		return dim(key.location());
	}

	/** Whole days and hours, hours and minutes, or minutes, rounded up to the minute. */
	public static Component duration(long millis) {
		long mins = (Math.max(0, millis) + 59_999L) / 60_000L; // rounded up: "2d3h" reads 2 days 3 h, not 2 h 59
		long days = mins / 1440, hours = mins / 60 % 24, m = mins % 60;
		if (days > 0) {
			return hours > 0 ? Component.translatable("projecthero.server.time.days_hours", days, hours) : Component.translatable("projecthero.server.time.days", days);
		}
		if (hours > 0) {
			return m > 0 ? Component.translatable("projecthero.server.time.hours_minutes", hours, m) : Component.translatable("projecthero.server.time.hours", hours);
		}
		return m > 0 ? Component.translatable("projecthero.server.time.minutes", m) : Component.translatable("projecthero.server.time.under_minute");
	}

	/**
	 * Parses "2d", "6h", "30m", "90s", "1d12h", "1w" into millis; -1 when it isn't one. Units: w, d, h, m, s.
	 */
	public static long parseDuration(String s) {
		if (s == null || s.isEmpty()) {
			return -1;
		}
		long total = 0, n = -1;
		for (char c : s.toLowerCase(java.util.Locale.ROOT).toCharArray()) {
			if (c >= '0' && c <= '9') {
				n = (n < 0 ? 0 : n) * 10 + (c - '0');
				if (n > 1_000_000) {
					return -1;
				}
				continue;
			}
			long unit = switch (c) {
				case 'w' -> 7 * 86_400_000L;
				case 'd' -> 86_400_000L;
				case 'h' -> 3_600_000L;
				case 'm' -> 60_000L;
				case 's' -> 1_000L;
				default -> -1;
			};
			if (unit < 0 || n < 0) {
				return -1;
			}
			total += n * unit;
			n = -1;
		}
		return n >= 0 || total <= 0 ? -1 : total;
	}
}
