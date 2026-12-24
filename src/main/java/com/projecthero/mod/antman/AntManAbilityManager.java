package com.projecthero.mod.antman;

import com.projecthero.mod.hero.AbilitySlot;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11: bridges the universal ability slots to the Ant-Man suit. {@link com.projecthero.mod.hero.AbilityRouter} hands it the
 * slots while {@link #hasContext} (the suit is on and live, Power Armour isn't running), ahead of every Primary. Shift is read
 * server-side. The move on each key depends on his size (normal / tiny / Giant-Man). H (the suit to its miniature) and N (the
 * helmet) are the suit's own payload ({@code AntManActionPayload}); C is read on the client: a tap is Ant Command, held it opens
 * the ant wheel, Shift+C comes here as Call Ants.
 *
 * <pre>
 *  v0.18.11 round 10 (the user's layout)
 *            normal               tiny            Giant-Man
 *   V        Shrink               Full size       Full size (hits miss him for a moment)
 *   Shift+V  Giant-Man            Giant-Man       Size Surge
 *   C        Ant Command (tap) / the ant wheel (hold)
 *   Shift+C  Call Ants
 *   X        Pym Leap             Zip             Giant Stride
 *   Shift+X  ride Antony          ride Antony     Titan Drop
 *   R        Shrink Strike        Bullet Punch    Giant Swat (aimed low: the Punt)
 *   Shift+R  Red Pym Disc         Ricochet        Hammer Fist
 *   G        Grow Uppercut        Pop-Up          Stomp
 *   Shift+G  Tank Toss            Tank Toss       Fault Line
 *   Z        Giant Fist           Trip            Grab &amp; Throw (no mob in reach: Rip &amp; Hurl)
 *   Shift+Z  Pym Barrage          Pym Barrage     Thunder Clap
 * </pre>
 */
public final class AntManAbilityManager {
	private AntManAbilityManager() {
	}

	public static boolean hasContext(ServerPlayer player) {
		return AntMan.ownsKeys(player);
	}

	public static void handle(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		if (!pressed) {
			return;
		}
		if (AntMan.state(player).anim == com.projecthero.mod.antman.data.AntManState.ANIM_SUIT_OFF) {
			return; // H is packing the suit away (the helmet opens first): no moves meanwhile
		}
		boolean shift = player.isShiftKeyDown();
		switch (slot) {
			case SLOT_1 -> AntManAbilities.r(player, shift);
			case SLOT_2 -> AntManAbilities.g(player, shift);
			case SLOT_3 -> AntManAbilities.x(player, shift);
			case SLOT_4 -> AntManAbilities.z(player, shift);
			case SLOT_5 -> AntManAbilities.v(player, shift);
			case SLOT_6 -> AntManAbilities.c(player, shift);
			default -> {
			}
		}
	}

	/** {plain, Shift} move ids on {@code slot} at {@code size} (AntManState.SIZE_*). */
	public static String[] idsOf(AbilitySlot slot, int size) {
		boolean tiny = size == com.projecthero.mod.antman.data.AntManState.SIZE_TINY;
		boolean giant = size == com.projecthero.mod.antman.data.AntManState.SIZE_GIANT;
		return switch (slot) {
			case SLOT_1 -> giant ? new String[] { AntManAbilities.SWAT, AntManAbilities.HAMMER }
					: tiny ? new String[] { AntManAbilities.BULLET_PUNCH, AntManAbilities.RICOCHET }
					: new String[] { AntManAbilities.SHRINK_STRIKE, AntManAbilities.PYM_DISC };
			case SLOT_2 -> giant ? new String[] { AntManAbilities.STOMP, AntManAbilities.FAULT }
					: new String[] { tiny ? AntManAbilities.POP_UP : AntManAbilities.UPPERCUT, AntManAbilities.TANK };
			case SLOT_3 -> giant ? new String[] { AntManAbilities.STRIDE, AntManAbilities.DROP }
					: new String[] { tiny ? AntManAbilities.ZIP : AntManAbilities.LEAP, AntManAbilities.ANTONY };
			case SLOT_4 -> giant ? new String[] { AntManAbilities.GRAB, AntManAbilities.CLAP }
					: new String[] { tiny ? AntManAbilities.TRIP : AntManAbilities.FIST, AntManAbilities.BARRAGE };
			case SLOT_5 -> giant ? new String[] { AntManAbilities.FULL_SIZE, AntManAbilities.SURGE_ID }
					: new String[] { tiny ? AntManAbilities.FULL_SIZE : AntManAbilities.SHRINK, AntManAbilities.GIANT };
			case SLOT_6 -> new String[] { AntManAbilities.COMMAND, AntManAbilities.CALL };
			default -> new String[0];
		};
	}

	public static int maxCooldown(String id) {
		if (id == null) {
			return 1;
		}
		return switch (id) {
			case AntManAbilities.SHRINK_STRIKE -> AntManConfig.SHRINK_STRIKE_COOLDOWN;
			case AntManAbilities.PYM_DISC -> AntManConfig.DISC_COOLDOWN;
			case AntManAbilities.SWARM -> AntManConfig.SWARM_COOLDOWN;
			case AntManAbilities.STING -> AntManConfig.STING_COOLDOWN;
			case AntManAbilities.DISTRACT -> AntManConfig.DISTRACT_COOLDOWN;
			case AntManAbilities.BARRAGE -> AntManConfig.BARRAGE_COOLDOWN;
			case AntManAbilities.LEAP -> AntManConfig.LEAP_COOLDOWN;
			case AntManAbilities.ANTONY -> AntManConfig.MOUNT_COOLDOWN;
			case AntManAbilities.UPPERCUT, AntManAbilities.POP_UP -> AntManConfig.UPPERCUT_COOLDOWN;
			case AntManAbilities.COMMAND -> AntManConfig.COMMAND_COOLDOWN;
			case AntManAbilities.BULLET_PUNCH -> AntManConfig.BULLET_PUNCH_COOLDOWN;
			case AntManAbilities.ZIP -> AntManConfig.ZIP_COOLDOWN;
			case AntManAbilities.SWAT -> AntManConfig.SWAT_COOLDOWN;
			case AntManAbilities.STOMP -> AntManConfig.STOMP_COOLDOWN;
			case AntManAbilities.STRIDE -> AntManConfig.STRIDE_COOLDOWN;
			case AntManAbilities.CLAP -> AntManConfig.CLAP_COOLDOWN;
			case AntManAbilities.HAMMER -> AntManConfig.HAMMER_COOLDOWN;
			case AntManAbilities.FAULT -> AntManConfig.FAULT_COOLDOWN;
			case AntManAbilities.DROP -> AntManConfig.DROP_COOLDOWN;
			case AntManAbilities.PUNT -> AntManConfig.PUNT_COOLDOWN;
			case AntManAbilities.SURGE_ID -> AntManConfig.SURGE_COOLDOWN;
			case AntManAbilities.DODGE -> AntManConfig.DODGE_COOLDOWN;
			case AntManAbilities.GRAB -> AntManConfig.GRAB_COOLDOWN;
			case AntManAbilities.RIP -> AntManConfig.RIP_COOLDOWN;
			case AntManAbilities.RICOCHET -> AntManConfig.RICOCHET_COOLDOWN;
			case AntManAbilities.TANK -> AntManConfig.TANK_COOLDOWN;
			case AntManAbilities.FIST -> AntManConfig.FIST_COOLDOWN;
			case AntManAbilities.TRIP -> AntManConfig.TRIP_COOLDOWN;
			case AntManAbilities.CALL -> AntManConfig.CALL_COOLDOWN;
			case AntManAbilities.GUARD -> AntManConfig.GUARD_COOLDOWN;
			case AntManAbilities.GATHER -> AntManConfig.GATHER_COOLDOWN;
			default -> 1;
		};
	}

	/** {red, blue} a move costs (Hank's suit). */
	public static float[] cost(String id) {
		return cost(id, com.projecthero.mod.antman.data.AntManState.SUIT_HANK);
	}

	/** {red, blue} a move costs in {@code suit} (Scott's shrink and Giant-Man are cheaper). */
	public static float[] cost(String id, int suit) {
		if (AntManAbilities.SHRINK.equals(id)) {
			return new float[] { AntManConfig.shrinkCost(suit), 0f };
		}
		if (AntManAbilities.GIANT.equals(id)) {
			return new float[] { 0f, AntManConfig.growCost(suit) };
		}
		if (id == null) {
			return new float[] { 0f, 0f };
		}
		return switch (id) {
			case AntManAbilities.SHRINK_STRIKE, AntManAbilities.LEAP -> new float[] { AntManConfig.DASH_COST, 0f };
			case AntManAbilities.ZIP -> new float[] { AntManConfig.ZIP_COST, 0f };
			case AntManAbilities.PYM_DISC -> new float[] { AntManConfig.DISC_COST, 0f };
			case AntManAbilities.BARRAGE -> new float[] { AntManConfig.ULT_COST, 0f };
			case AntManAbilities.CLAP -> new float[] { 0f, AntManConfig.ULT_COST };
			case AntManAbilities.DODGE -> new float[] { AntManConfig.DODGE_COST, 0f };
			case AntManAbilities.UPPERCUT, AntManAbilities.POP_UP -> new float[] { 0f, AntManConfig.UPPERCUT_COST };
			case AntManAbilities.RICOCHET -> new float[] { AntManConfig.RICOCHET_COST, 0f };
			case AntManAbilities.TANK -> new float[] { 0f, AntManConfig.TANK_COST };
			case AntManAbilities.FIST -> new float[] { 0f, AntManConfig.FIST_COST };
			case AntManAbilities.TRIP -> new float[] { AntManConfig.TRIP_COST, 0f };
			case AntManAbilities.SHRINK -> new float[] { AntManConfig.SHRINK_COST, 0f };
			case AntManAbilities.GIANT -> new float[] { 0f, AntManConfig.GROW_COST };
			default -> new float[] { 0f, 0f };
		};
	}
}
