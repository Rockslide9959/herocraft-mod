package com.projecthero.mod.ironman.ability.era1;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.TonyStarkState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;

/**
 * v0.17.7 (user: "Add a heat bar to the suit, this fills up when the suit is using the flamethrower ability, in lava or in
 * fire, only make the bar show up [when it has heat]"): the Mk I Cave-Forged's HEAT, 0..{@link #MAX}.
 *
 * <ul>
 *   <li>Rises {@link #FLAME_PER_SECOND} a second while the flamethrower burns, {@link #FIRE_PER_SECOND} while standing in fire,
 *       {@link #LAVA_PER_SECOND} in lava (they add up).</li>
 *   <li>Cools {@link #COOL_PER_SECOND} a second once nothing has heated it for {@link #COOL_DELAY_TICKS}.</li>
 *   <li>At {@link #MAX} the suit <b>overheats</b>: the flamethrower cuts out and will not light again until the heat is back
 *       down to {@link #RESUME_AT}. Nothing else is locked and the suit takes no damage (the Mk I stays fire / lava immune).</li>
 *   <li>The HUD shows it as a Meter row "Heat (x%)" in the top-left block only while it is above 0 ({@link #showsBar}).</li>
 * </ul>
 * The value is the synced {@code TonyStarkState.flamethrowerHeat} (the old Mark 1 flamethrower gauge, unified -- the shared
 * vent in {@code IronManSuitTicker} leaves it alone while a Mk I is worn, {@link #handles}); the overheat lock and the last
 * time anything heated it are two {@code abilityReadyAt} entries ({@link #OVERHEAT_KEY}, {@link #HEATED_KEY}), so both are
 * synced and saved with no new state.
 */
public final class EraOneMk1Heat {
	/** The suit this applies to. */
	public static final String SUIT = "mark_1";
	/** The gauge's top (100 = 100%). */
	public static final float MAX = 100f;
	/** Flamethrower burning: 10 s of steady flame from cold to overheated. */
	public static final float FLAME_PER_SECOND = 10f;
	/** Standing in fire (fire / soul fire blocks). */
	public static final float FIRE_PER_SECOND = 8f;
	/** Standing in lava: 5 s from cold to overheated. */
	public static final float LAVA_PER_SECOND = 20f;
	/** Cooling, once nothing has heated the suit for {@link #COOL_DELAY_TICKS}: ~8 s from full to cold. */
	public static final float COOL_PER_SECOND = 12f;
	public static final int COOL_DELAY_TICKS = 20;
	/** Overheated: the flamethrower is locked until the heat is down to this (50%). */
	public static final float RESUME_AT = 50f;
	/** abilityReadyAt keys (under {@code mark_1/}): overheated since (present = locked), last heated at. */
	public static final String OVERHEAT_KEY = "e1mk1_overheat";
	public static final String HEATED_KEY = "e1mk1_heated";

	private EraOneMk1Heat() {
	}

	// ------------------------------------------------------------------ pure rules (HUD + gametests)

	/** The bar is drawn only while the suit has any heat. */
	public static boolean showsBar(float heat) {
		return heat > 0.01f;
	}

	/** One tick's change: {@code heatPerSecond} > 0 heats, otherwise (past the delay) it cools. Clamped to 0..MAX. */
	public static float step(float heat, float heatPerSecond, boolean coolingAllowed) {
		if (heatPerSecond > 0f) {
			return Math.min(MAX, heat + heatPerSecond / 20f);
		}
		return coolingAllowed ? Math.max(0f, heat - COOL_PER_SECOND / 20f) : heat;
	}

	/** Is an overheated suit cool enough to light the flamethrower again? */
	public static boolean cooledEnough(float heat) {
		return heat <= RESUME_AT;
	}

	// ------------------------------------------------------------------ queries

	/** Is a Mk I worn (the Mk I heat runs and the shared vent stays out)? */
	public static boolean handles(ServerPlayer p) {
		return SUIT.equals(IronManArmor.wornSuitId(p));
	}

	public static float heat(ServerPlayer p) {
		return TonyStark.state(p).flamethrowerHeat;
	}

	/** Server: overheated (flamethrower locked)? */
	public static boolean overheated(ServerPlayer p) {
		return TonyStark.state(p).abilityReadyAt.containsKey(SUIT + "/" + OVERHEAT_KEY);
	}

	/** Client / HUD: overheated, from the synced state. */
	public static boolean overheated(TonyStarkState s) {
		return s != null && s.abilityReadyAt.containsKey(SUIT + "/" + OVERHEAT_KEY);
	}

	/** How fast the wearer is being heated right now (flame + fire + lava, per second). */
	public static float heatingPerSecond(ServerPlayer p) {
		float per = 0f;
		if (EraOneMk12State.flaming(p)) {
			per += FLAME_PER_SECOND;
		}
		if (p.isInLava()) {
			per += LAVA_PER_SECOND;
		}
		if (inFire(p)) {
			per += FIRE_PER_SECOND;
		}
		return per;
	}

	/** Standing in fire blocks (the Mk I is fire immune, so its own burn flag never comes on -- look at the blocks). */
	public static boolean inFire(ServerPlayer p) {
		return p.level().getBlockStatesIfLoaded(p.getBoundingBox().deflate(1.0E-3)).anyMatch(s -> s.is(BlockTags.FIRE) || s.is(Blocks.CAMPFIRE)
				&& s.getValue(net.minecraft.world.level.block.CampfireBlock.LIT));
	}

	// ------------------------------------------------------------------ the tick (IronManSuitTicker, Mk I worn)

	/** One server tick of the Mk I heat (runs on a wrecked / browned-out suit too: lava still heats it). */
	public static void tick(ServerPlayer p) {
		TonyStarkState s = TonyStark.state(p);
		long now = p.level().getGameTime();
		float per = heatingPerSecond(p);
		Long heatedAt = s.abilityReadyAt.get(SUIT + "/" + HEATED_KEY);
		boolean cool = heatedAt == null || now - heatedAt >= COOL_DELAY_TICKS;
		float before = s.flamethrowerHeat;
		float after = step(before, per, cool);
		boolean locked = overheated(s);
		boolean lock = locked;
		if (!locked && after >= MAX - 1.0e-3f) {
			lock = true;
		} else if (locked && cooledEnough(after)) {
			lock = false;
		}
		if (after == before && lock == locked && per <= 0f) {
			return; // cold and idle: no write
		}
		TonyStarkState c = s.copy();
		c.flamethrowerHeat = after;
		if (per > 0f) {
			c.abilityReadyAt.put(SUIT + "/" + HEATED_KEY, now);
		}
		if (lock && !locked) {
			c.abilityReadyAt.put(SUIT + "/" + OVERHEAT_KEY, now);
		} else if (!lock && locked) {
			c.abilityReadyAt.remove(SUIT + "/" + OVERHEAT_KEY);
		}
		if (after <= 0f) {
			c.abilityReadyAt.remove(SUIT + "/" + HEATED_KEY);
		}
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
		if (lock && !locked) {
			overheatFx(p);
		} else if (!lock && locked) {
			IronManSounds.play(p, SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.6f);
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk1.heat_ok").withStyle(ChatFormatting.GRAY), true);
		}
		// a hot suit steams
		if (after > 60f && now % 6 == 0 && p.level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1.2, p.getZ(), 1 + (int) ((after - 60f) / 15f), 0.25, 0.4, 0.25, 0.01);
		}
	}

	private static void overheatFx(ServerPlayer p) {
		IronManSounds.play(p, SoundEvents.FIRE_EXTINGUISH, 1.0f, 0.6f);
		IronManSounds.play(p, SoundEvents.LAVA_EXTINGUISH, 0.8f, 0.9f);
		if (p.level() instanceof ServerLevel sl) {
			sl.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1.2, p.getZ(), 14, 0.3, 0.5, 0.3, 0.03);
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk1.overheated").withStyle(ChatFormatting.RED), true);
	}

	/** Gametests: set the heat (and drop / keep the lock as the rules say for that value). */
	public static void setHeatForTests(ServerPlayer p, float heat, boolean overheated) {
		TonyStarkState c = TonyStark.state(p).copy();
		c.flamethrowerHeat = Math.max(0f, Math.min(MAX, heat));
		if (overheated) {
			c.abilityReadyAt.put(SUIT + "/" + OVERHEAT_KEY, p.level().getGameTime());
		} else {
			c.abilityReadyAt.remove(SUIT + "/" + OVERHEAT_KEY);
		}
		c.abilityReadyAt.remove(SUIT + "/" + HEATED_KEY);
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
	}
}
