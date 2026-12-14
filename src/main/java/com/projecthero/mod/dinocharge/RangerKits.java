package com.projecthero.mod.dinocharge;

import java.util.EnumMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.hero.AbilitySlot;

/** v0.18.7: which {@link RangerKitApi} belongs to which {@link Energem}. */
public final class RangerKits {
	private static final Map<Energem, RangerKitApi> KITS = new EnumMap<>(Energem.class);

	private static final RangerKitApi NONE = new RangerKitApi() {
		@Override
		public void handle(net.minecraft.server.level.ServerPlayer player, AbilitySlot slot, boolean pressed, boolean shift) {
		}

		@Override
		public String[] idsOf(AbilitySlot slot) {
			return new String[0];
		}

		@Override
		public int maxCooldown(String abilityId) {
			return 0;
		}
	};

	private RangerKits() {
	}

	public static void register(Energem energem, RangerKitApi kit) {
		KITS.put(energem, kit);
	}

	public static RangerKitApi of(@Nullable Energem energem) {
		return energem == null ? NONE : KITS.getOrDefault(energem, NONE);
	}

	public static void clearSessionState() {
		KITS.values().forEach(RangerKitApi::clearSessionState);
	}
}
