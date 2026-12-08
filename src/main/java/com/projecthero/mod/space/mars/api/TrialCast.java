package com.projecthero.mod.space.mars.api;

import java.util.EnumMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/** v0.18.2 Mars: the bodies the Trials borrow from the other packages. Until a role is registered a Martian Raider stands in. */
public final class TrialCast {
	public enum Role {
		/** The net-throwers of the kidnapping (mars-fighters: a Martian soldier). They fight for 20 s, then knock you out. */
		CAPTOR,
		/** Stands guard in the prison and by the lift (mars-fighters). */
		GUARD,
		/** An alien prisoner in the mess hall, variant 0..3: the four of match 4, off duty (mars-fighters). */
		PRISONER,
		/** Sits in the ruler's box (mars-city: their grandest Martian). */
		RULER
	}

	/** Makes the mob, not yet added to the world. {@code variant} picks a look. */
	@FunctionalInterface
	public interface Maker {
		Mob create(ServerLevel level, int variant);
	}

	private static final Map<Role, Maker> MAKERS = new EnumMap<>(Role.class);

	private TrialCast() {
	}

	public static void register(Role role, Maker maker) {
		MAKERS.put(role, maker);
	}

	@Nullable
	public static Mob create(Role role, ServerLevel level, int variant) {
		Maker m = MAKERS.get(role);
		return m == null ? null : m.create(level, variant);
	}
}
