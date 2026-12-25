package com.projecthero.mod.ironman.ability.era1.sneakc;

import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.ability.IronManSneakC;
import com.projecthero.mod.ironman.entity.ShockTrapEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) the Mk V's Sneak+C, <b>Shock Trap</b>: kneels and presses a small disc into the ground ({@link ShockTrapEntity}). Only
 * he and his squad are ever sent it, so nobody else can see it. The first enemy to step on it is shocked and stunned, with
 * everything close by. {@link #MAX} out at once. Setting one is silent and keeps Active Camo up.
 */
public final class Mk5ShockTrap {
	public static final String SUIT = "mark_v";
	public static final String ID = "e1mk5_shock_trap";
	public static final float DAMAGE = 20f;
	public static final int COOLDOWN_TICKS = 8 * 20;
	public static final float ENERGY = 15f;
	public static final int MAX = 3;
	public static final int ARM_TICKS = 20;
	public static final int LIFE_TICKS = 60 * 20;
	public static final double TRIGGER = 1.2;
	public static final double RADIUS = 2.5;
	public static final int STUN_TICKS = 50;
	/** Bosses are never stunned, only slowed this long. */
	public static final int BOSS_SLOW_TICKS = 30;
	private static final int POSE_TICKS = 16;

	private Mk5ShockTrap() {
	}

	static void register() {
		IronManSneakC.register(SUIT, IronManSneakC.tap(ID, COOLDOWN_TICKS, DAMAGE, Items.STONE_PRESSURE_PLATE, ENERGY), (p, pressed) -> {
			if (pressed) {
				go(p);
			}
		});
	}

	private static void go(ServerPlayer p) {
		IronManSneakC.wentOff(p, SUIT);
		Vec3 dir = EraOneSneakC.flatLook(p);
		ShockTrapEntity.place(p, EraOneSneakC.groundAt(p, p.position().add(dir.scale(EraOneSneakC.clearAhead(p, dir, 0.9)))));
		IronManComicAccess.pose(p, EraOneSneakC.POSE_SHOCK_TRAP, POSE_TICKS);
		// his own ears only: the trap gives nothing away
		p.playNotifySound(IronManSounds.WEAPON_SELECT, SoundSource.PLAYERS, 0.5f, 0.8f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.trap_set", ShockTrapEntity.owned(p).size(), MAX), true);
	}
}
