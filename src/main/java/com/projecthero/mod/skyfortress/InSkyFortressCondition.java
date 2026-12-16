package com.projecthero.mod.skyfortress;

import java.util.Set;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7: loot condition {@code projecthero:in_sky_fortress} -- passes when the loot's origin lies inside a Sky Fortress
 * structure registered as the guarded place {@link SkyFortressMod#PROFILE} whose Admiral is no longer alive. The Tier 4
 * vault's artifact pool for Kestrel's Thruster uses it, so the artifact only rolls from the Fortress Vault itself.
 * <pre>{"condition": "projecthero:in_sky_fortress"}</pre>
 */
public record InSkyFortressCondition() implements LootItemCondition {
	public static final InSkyFortressCondition INSTANCE = new InSkyFortressCondition();
	public static final MapCodec<InSkyFortressCondition> CODEC = MapCodec.unit(INSTANCE);

	public static final LootItemConditionType TYPE = Registry.register(BuiltInRegistries.LOOT_CONDITION_TYPE,
			ProjectHeroMod.id("in_sky_fortress"), new LootItemConditionType(CODEC));

	public static void initialize() {
	}

	@Override
	public LootItemConditionType getType() {
		return TYPE;
	}

	@Override
	public Set<LootContextParam<?>> getReferencedContextParams() {
		return Set.of(LootContextParams.ORIGIN);
	}

	@Override
	public boolean test(LootContext ctx) {
		Vec3 origin = ctx.getParamOrNull(LootContextParams.ORIGIN);
		if (origin == null) {
			return false;
		}
		BlockPos pos = BlockPos.containing(origin);
		com.projecthero.mod.alarm.AlarmKeycards.PlaceBox pb = com.projecthero.mod.alarm.AlarmKeycards.placeAt(ctx.getLevel(), pos);
		boolean inFortress = pb != null ? SkyFortressMod.PROFILE.equals(pb.place()) : fortressBlocksNear(ctx.getLevel(), pos);
		return inFortress && SkyFortressClearing.guardianNear(ctx.getLevel(), pos) == null;
	}

	/**
	 * v0.18.7: a fortress with no structure start (built by a command or a test) still counts when the deck's wind vents or
	 * the bow's parachute crates stand within 16 blocks of the vault (the first vent is 13 away).
	 */
	private static boolean fortressBlocksNear(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
		for (BlockPos q : BlockPos.betweenClosed(pos.offset(-16, -16, -16), pos.offset(16, 16, 16))) {
			net.minecraft.world.level.block.state.BlockState s = level.getBlockState(q);
			if (s.is(com.projecthero.mod.skyfortress.block.SkyFortressBlocks.WIND_VENT) || s.is(com.projecthero.mod.skyfortress.block.SkyFortressBlocks.PARACHUTE_CRATE)) {
				return true;
			}
		}
		return false;
	}
}
