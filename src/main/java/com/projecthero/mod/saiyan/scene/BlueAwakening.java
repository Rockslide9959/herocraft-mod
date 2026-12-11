package com.projecthero.mod.saiyan.scene;

import static com.projecthero.mod.saiyan.scene.SaiyanScenes.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.SaiyanSounds;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: the Super Saiyan Blue awakening. After 30 minutes in God form, the next hit from a stronger foe ({@code Saiyan.isStronger})
 * that leaves the Saiyan at or under half health -- in God form -- starts the 50 s cutscene ({@link SaiyanScenes#BLUE}) at once; the
 * rule lives in {@link SaiyanUnlocks#shouldAwakenBlue}. Shot 1 is that hit: thrown back onto one knee with the foe in view. Hostile
 * mobs within {@link SaiyanScenes#B_PUSH_RADIUS} (and the foe) are frozen -- AI off, their blows cancelled -- until the explosion
 * throws them back, then held again until the end. The Saiyan keeps their health. Blue is unlocked at the end, and also if the scene
 * is cut short.
 *
 * <p>The frozen mobs are static scratch state: cleared by {@code ServerStateReset} ({@link #clearStatics}).
 */
public final class BlueAwakening {
	/** How long after the explosion the pushed mobs fly free before being held again. */
	public static final int PUSH_FLIGHT = 30;

	private record Frozen(Mob mob, boolean hadNoAi) {
	}

	/** Owner -> the mobs their scene froze. */
	private static final Map<UUID, List<Frozen>> FROZEN = new HashMap<>();

	private BlueAwakening() {
	}

	public static void initialize() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (taken > 0f && entity instanceof ServerPlayer p && source.getEntity() instanceof LivingEntity foe
					&& SaiyanUnlocks.shouldAwakenBlue(p, foe)) {
				play(p, foe);
			}
		});
		// a frozen mob deals nothing, not even with an arrow already in the air
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !isFrozen(source.getEntity()) && !isFrozen(source.getDirectEntity()));
	}

	/** True while {@code e} is held by an awakening (or is a projectile one of them fired). */
	public static boolean isFrozen(Entity e) {
		if (e instanceof Projectile pr) {
			e = pr.getOwner();
		}
		if (!(e instanceof Mob) || FROZEN.isEmpty()) {
			return false;
		}
		for (List<Frozen> l : FROZEN.values()) {
			for (Frozen f : l) {
				if (f.mob == e) {
					return true;
				}
			}
		}
		return false;
	}

	/** Plays the awakening for {@code p}, knocked down by {@code foe} (the first shot keeps it in view). */
	public static boolean play(ServerPlayer p, LivingEntity foe) {
		Vec3 from = foe.position();
		Vec3 d = p.position().subtract(from);
		Vec3 back = d.horizontalDistanceSqr() < 1.0e-4 ? p.getLookAngle().multiply(-1, 0, -1) : new Vec3(d.x, 0, d.z);
		back = back.normalize();
		float yaw = (float) Math.toDegrees(Math.atan2(-(-back.x), -back.z)); // facing the foe
		ServerLevel level = p.serverLevel();
		Vec3 land = p.position().add(back.scale(B_THROWN));
		BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(land));
		double groundY = Math.min(p.getY(), ground.getY());
		if (groundY < p.getY() - 40) {
			groundY = p.getY(); // high over a pit: hover where they are
		}
		Vec3 anchor = new Vec3(land.x, groundY, land.z);
		float height = (float) Math.max(0.0, p.getY() - groundY);
		return play(p, anchor, yaw, from, height, foe);
	}

	/** The test command and the film: the scene without a real hit (no foe frozen beyond the hostiles around). */
	public static boolean play(ServerPlayer p, Vec3 foeAt) {
		return play(p, p.position(), p.getYRot(), foeAt, 0f, null);
	}

	private static boolean play(ServerPlayer p, Vec3 anchor, float yaw, Vec3 foeAt, float height, LivingEntity foe) {
		if (Cinematics.playing(p)) {
			return false;
		}
		if (Saiyan.form(p) != SaiyanForm.SSG) {
			SaiyanForms.set(p, SaiyanForm.SSG);
		}
		boolean ok = Cinematics.play(p, BLUE, anchor, yaw, foeAt, height, new int[0], new Cinematics.Director() {
			@Override
			public void tick(ServerPlayer sp, int t) {
				cue(sp, t);
				if (t == B_BOOM + PUSH_FLIGHT) {
					hold(sp.getUUID(), true);
				}
			}

			@Override
			public void finish(ServerPlayer sp) {
				thaw(sp.getUUID());
				awaken(sp);
			}

			@Override
			public void abort(ServerPlayer sp, Cinematics.Reason why) {
				if (sp != null) {
					thaw(sp.getUUID());
					awaken(sp); // cut short, Blue is still theirs
				}
			}
		});
		if (ok) {
			freeze(p, foe, anchor);
		}
		return ok;
	}

	/** Holds every hostile mob within the push radius of {@code at} (and {@code foe}): AI off, blows cancelled. */
	static void freeze(ServerPlayer p, LivingEntity foe, Vec3 at) {
		List<Frozen> list = FROZEN.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
		for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(at, at).inflate(B_PUSH_RADIUS),
				m -> m.isAlive() && (m == foe || m instanceof Enemy || m.getTarget() == p) && m.distanceToSqr(at) <= B_PUSH_RADIUS * B_PUSH_RADIUS)) {
			list.add(new Frozen(m, m.isNoAi()));
		}
		hold(p.getUUID(), true);
	}

	private static void hold(UUID owner, boolean on) {
		List<Frozen> list = FROZEN.get(owner);
		if (list == null) {
			return;
		}
		for (Frozen f : list) {
			if (f.mob.isAlive()) {
				f.mob.setNoAi(on || f.hadNoAi);
				if (on) {
					f.mob.setTarget(null);
					f.mob.setDeltaMovement(Vec3.ZERO);
				}
			}
		}
	}

	/** Lets {@code owner}'s frozen mobs go (their own NoAI kept as it was). */
	static void thaw(UUID owner) {
		hold(owner, false);
		FROZEN.remove(owner);
	}

	/** How many mobs {@code p}'s scene holds (the tests). */
	public static int frozen(ServerPlayer p) {
		List<Frozen> l = FROZEN.get(p.getUUID());
		return l == null ? 0 : l.size();
	}

	private static void awaken(ServerPlayer p) {
		SaiyanForms.unlock(p, SaiyanForms.SSB, SaiyanForm.SSB); // the chat lines confirm it
		if (p.isAlive() && !Saiyan.form(p).ape()) {
			SaiyanForms.set(p, SaiyanForm.SSB);
			Saiyan.setKi(p, Saiyan.kiMax(p));
		}
	}

	static void cue(ServerPlayer p, int t) {
		if (t % 20 == 0) {
			Saiyan.setKi(p, Math.max(Saiyan.ki(p), Saiyan.kiMax(p) * 0.9f));
		}
		switch (t) {
			case B_FALL -> {
				GodRitual.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4f, 0.6f);
				GodRitual.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.4f);
			}
			case B_LAND -> GodRitual.sound(p, SoundEvents.ANVIL_LAND, 0.5f, 0.5f);
			case B_STIR -> {
				GodRitual.sound(p, SoundEvents.WARDEN_HEARTBEAT, 1.2f, 0.7f);
				GodRitual.sound(p, SceneSounds.BLUE_RUMBLE, 1.4f, 0.9f); // v0.18.5: the clips cut from the user's reference videos
			}
			case B_CHARGE -> {
				GodRitual.sound(p, SaiyanSounds.KI_CHARGE_START, 1.1f, 0.7f);
				GodRitual.sound(p, SceneSounds.BLUE_RUMBLE, 1.6f, 1.0f);
			}
			case B_COLOURS -> {
				GodRitual.sound(p, SaiyanSounds.KI_CHARGE_LOOP, 1.3f, 0.75f);
				GodRitual.sound(p, SceneSounds.GOD_HUM, 1.4f, 1.1f);
			}
			case B_COLOURS + 60 -> GodRitual.sound(p, SaiyanSounds.KI_CHARGE_LOOP, 1.4f, 0.95f);
			case B_STRAIN -> { // the strain: the green aura and the scream
				GodRitual.sound(p, SceneSounds.BLUE_STRAIN, 2.0f, 1.0f);
				GodRitual.sound(p, SceneSounds.BLUE_GREEN, 1.6f, 1.0f);
			}
			case B_STRAIN + 84 -> GodRitual.sound(p, SceneSounds.BLUE_STRAIN_2, 2.0f, 1.0f);
			case B_BREAK -> {
				GodRitual.sound(p, SceneSounds.BLUE_RUMBLE, 1.8f, 0.85f);
				GodRitual.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.8f, 0.6f);
			}
			case B_BOOM -> {
				GodRitual.sound(p, SceneSounds.BLUE_BOOM, 2.4f, 1.0f);
				GodRitual.sound(p, SoundEvents.GENERIC_EXPLODE, 1.0f, 0.6f);
				SaiyanForms.set(p, SaiyanForm.SSB); // under the crystal shell already
				hold(p.getUUID(), false);
				push(p);
			}
			case B_SHELL -> GodRitual.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 0.9f);
			case B_CRACK + 104 -> GodRitual.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.3f, 1.4f);
			case B_BLUE -> {
				GodRitual.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.2f, 1.3f);
				GodRitual.sound(p, SceneSounds.GOD_ROAR, 1.4f, 1.15f);
			}
			default -> {
			}
		}
		if (t >= B_CRACK && t < B_CRACK + SaiyanScenes.B_SWEEP && (t - B_CRACK) % 14 == 0) {
			GodRitual.sound(p, SceneSounds.BLUE_CRACK, 1.3f, 0.95f + (t - B_CRACK) / (float) SaiyanScenes.B_SWEEP * 0.3f); // the shell breaking away, feet to hair
		}
		if (t > B_STRAIN && t < B_BOOM && (t - B_STRAIN) % 20 == 0) {
			GodRitual.sound(p, SaiyanSounds.WAVE, 0.7f, 0.6f); // a shock ring a second
		}
	}

	/** The explosion: mobs within {@link SaiyanScenes#B_PUSH_RADIUS} thrown back, no damage, no blocks, no players. */
	public static int push(ServerPlayer p) {
		int n = 0;
		for (LivingEntity e : HeroTargets.harmable(p.level(), p, p.getBoundingBox().inflate(B_PUSH_RADIUS))) {
			if (e instanceof Mob && e.isAlive() && e.distanceTo(p) <= B_PUSH_RADIUS) {
				AbilityHelpers.knockbackFrom(e, p.position(), 2.2);
				n++;
			}
		}
		return n;
	}

	public static void clearStatics() {
		FROZEN.clear();
	}
}
