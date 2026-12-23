package com.projecthero.mod.antman;

import com.projecthero.mod.hero.AbilitySlot;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11: bridges the universal ability slots to the Ant-Man suit. {@link com.projecthero.mod.hero.AbilityRouter} hands it the
 * slots while {@link #hasContext} (the suit is on and live, Power Armour isn't running), ahead of every Primary. Shift is read
 * server-side. The move on each key depends on his size (normal / tiny / Giant-Man); H, Shift+H and N are the suit's own payload
 * ({@code AntManActionPayload}).
 *
 * <pre>
 *            normal               tiny            Giant-Man (v0.18.11 round 3: the full key set)
 *   R        Shrink Strike        Bullet Punch    Giant Swat
 *   Shift+R  Red Pym Disc         Red Pym Disc    Hammer Fist
 *   G        Ant Swarm            Ant Swarm       Stomp
 *   Shift+G  Bullet Ant Sting     (same)          Fault Line
 *   Z        Crazy-Ant Distraction (same)         Grab & Throw
 *   Shift+Z  Pym Barrage          Pym Barrage     Thunder Clap
 *   X        Pym Leap             Zip             Giant Stride
 *   Shift+X  Call Antony (ride a carpenter ant)   Titan Drop
 *   C        Grow Uppercut        Pop-Up          Rip & Hurl
 *   Shift+C  (later)              (later)         Punt
 *   V        Ant Command          (same)          Size Surge
 *   Shift+V  Recall the ants      (same)          Shrink Dodge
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

	/** {plain, Shift} move ids on {@code slot} at {@code size} (AntManState.SIZE_*); null where the key does nothing yet. */
	public static String[] idsOf(AbilitySlot slot, int size) {
		boolean tiny = size == com.projecthero.mod.antman.data.AntManState.SIZE_TINY;
		boolean giant = size == com.projecthero.mod.antman.data.AntManState.SIZE_GIANT;
		return switch (slot) {
			case SLOT_1 -> giant ? new String[] { AntManAbilities.SWAT, AntManAbilities.HAMMER }
					: new String[] { tiny ? AntManAbilities.BULLET_PUNCH : AntManAbilities.SHRINK_STRIKE, AntManAbilities.PYM_DISC };
			case SLOT_2 -> giant ? new String[] { AntManAbilities.STOMP, AntManAbilities.FAULT } : new String[] { AntManAbilities.SWARM, AntManAbilities.STING };
			case SLOT_3 -> giant ? new String[] { AntManAbilities.STRIDE, AntManAbilities.DROP }
					: new String[] { tiny ? AntManAbilities.ZIP : AntManAbilities.LEAP, AntManAbilities.ANTONY };
			case SLOT_4 -> giant ? new String[] { AntManAbilities.GRAB, AntManAbilities.CLAP } : new String[] { AntManAbilities.DISTRACT, AntManAbilities.BARRAGE };
			case SLOT_5 -> giant ? new String[] { AntManAbilities.SURGE_ID, AntManAbilities.DODGE } : new String[] { AntManAbilities.COMMAND, AntManAbilities.RECALL };
			case SLOT_6 -> giant ? new String[] { AntManAbilities.RIP, AntManAbilities.PUNT }
					: new String[] { tiny ? AntManAbilities.POP_UP : AntManAbilities.UPPERCUT, null };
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
			default -> 1;
		};
	}

	/** {red, blue} a move costs. */
	public static float[] cost(String id) {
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
			default -> new float[] { 0f, 0f };
		};
	}
}
