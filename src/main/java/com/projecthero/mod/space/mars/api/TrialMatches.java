package com.projecthero.mod.space.mars.api;

import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

/** v0.18.2 Mars: the ten matches, by number (1..10). */
public final class TrialMatches {
	public static final int COUNT = 10;

	@SuppressWarnings("unchecked")
	private static final Supplier<? extends TrialMatch>[] MATCHES = new Supplier[COUNT + 1];

	private TrialMatches() {
	}

	/** {@code factory} makes a fresh match for every fight: {@code TrialMatches.register(1, DustHoundsMatch::new)}. */
	public static void register(int number, Supplier<? extends TrialMatch> factory) {
		if (number < 1 || number > COUNT) {
			throw new IllegalArgumentException("Trial match " + number);
		}
		MATCHES[number] = factory;
	}

	/** A new match, or null if nobody registered that number yet. */
	@Nullable
	public static TrialMatch create(int number) {
		Supplier<? extends TrialMatch> f = number >= 1 && number <= COUNT ? MATCHES[number] : null;
		return f == null ? null : f.get();
	}

	/** All ten are there. */
	public static boolean complete() {
		for (int i = 1; i <= COUNT; i++) {
			if (MATCHES[i] == null) {
				return false;
			}
		}
		return true;
	}
}
