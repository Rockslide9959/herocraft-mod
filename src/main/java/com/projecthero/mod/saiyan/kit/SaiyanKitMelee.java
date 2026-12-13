package com.projecthero.mod.saiyan.kit;

import static com.projecthero.mod.saiyan.kit.SaiyanKit.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.hero.revamp.d.BatchDContent;
import com.projecthero.mod.hero.revamp.d.MirrorImageEntity;
import com.projecthero.mod.miraculous.pegasus.PegasusTeleport;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The body half of the kit:
 * <ul>
 *   <li>Left click, {@code combo}: jab, cross, roundhouse, hook, then a spinning finisher kick that knocks back.</li>
 *   <li>R, {@code rush}: Saiyan Rush -- a 6-block dash into a 4-hit combo. Kaioken: 6 hits. Super Saiyan 3: the last hit is the
 *   Dragon Fist. Super Saiyan 4: claws. Mastered Ultra Instinct: an 8-hit silver flurry.</li>
 *   <li>Shift+R, {@code dragon_throw}: Dragon Throw (v0.18.5) -- grab them, whirl them round twice and hurl them; the crash hurts them and
 *   whoever they crash into.</li>
 *   <li>X, {@code blink}: Instant Transmission -- two fingers to the forehead, then behind whoever was looked at, or to the
 *   point looked at, up to 100 blocks off (no block is ever passed through).</li>
 *   <li>Shift+X, {@code afterimage}: a 5-block sidestep that leaves a decoy mobs go for.</li>
 *   <li>Shift+C, {@code breaker}: Earth Breaker -- leap, dive, and a ring that launches everyone around.</li>
 * </ul>
 * None of these breaks a block: craters are particles only.
 */
final class SaiyanKitMelee {
	private static final int[] COMBO_ANIMS = { ANIM_JAB_R, ANIM_JAB_L, ANIM_KICK, ANIM_HOOK, ANIM_FINISH };
	private static final int[] RUSH_ANIMS = { ANIM_JAB_R, ANIM_JAB_L, ANIM_KICK, ANIM_JAB_L, ANIM_HOOK };

	private SaiyanKitMelee() {
	}

	/** v0.18.5: someone a Dragon Throw hurled, watched for the crash. Holds a creature and a level: dropped by {@link #clearSessionState}. */
	private static final class Fling {
		final UUID owner;
		final LivingEntity target;
		final ServerLevel level;
		final long until;
		final float crash, splash;
		final Set<Integer> hit = new HashSet<>();
		Vec3 last;

		Fling(ServerPlayer p, LivingEntity target, float crash, float splash) {
			this.owner = p.getUUID();
			this.target = target;
			this.level = level(p);
			this.until = p.level().getGameTime() + SaiyanKitConfig.THROW_FLIGHT;
			this.crash = crash;
			this.splash = splash;
			this.last = target.position();
		}
	}

	private static final List<Fling> FLINGS = new ArrayList<>();

	static void clearSessionState() {
		FLINGS.clear();
	}

	static void forget(UUID id) {
		FLINGS.removeIf(f -> f.owner.equals(id));
	}

	// ---------------------------------------------------------------- left click: the combo

	static void combo(ServerPlayer p) {
		long now = p.level().getGameTime();
		long[] st = COMBO_STATE.computeIfAbsent(p.getUUID(), k -> new long[] { 0, -1000, -1000 });
		if (now >= st[1] && (now < st[2] || now - st[1] < SaiyanKitConfig.COMBO_STEP_TICKS)) {
			return;
		}
		if (now - st[1] > SaiyanKitConfig.COMBO_RESET_TICKS || now < st[1]) {
			st[0] = 0;
		}
		int step = (int) Math.min(SaiyanKitConfig.COMBO_HITS - 1, st[0]);
		boolean last = step == SaiyanKitConfig.COMBO_HITS - 1;
		st[1] = now;
		LivingEntity t = nearestInFront(p, SaiyanKitConfig.COMBO_RANGE);
		anim(p, COMBO_ANIMS[step]);
		if (step == 0 || step == 1 || step == 3) {
			p.swing(step == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, true);
		}
		if (t != null && t.distanceTo(p) > 2.4) {
			// a half step in so the next hit still reaches
			Vec3 in = t.position().subtract(p.position()).multiply(1, 0, 1);
			if (in.lengthSqr() > 1.0e-4) {
				AbilityHelpers.launchSelf(p, in.normalize().scale(0.3).add(0, p.getDeltaMovement().y, 0));
			}
		}
		if (t != null && strike(p, t, p.position(), damage(p, last ? SaiyanKitConfig.FINISHER : SaiyanKitConfig.PUNCH),
				last ? SaiyanKitConfig.COMBO_FINISH_KNOCKBACK : 0.12, last ? SaiyanKitConfig.COMBO_FINISH_LIFT : 0.0, true, last)) {
			if (!last && !isBoss(t)) {
				// hits 1-4 keep them in reach (vanilla's hurt knockback would carry them out of the combo)
				t.setDeltaMovement(t.getDeltaMovement().multiply(0.15, t.onGround() || t.getDeltaMovement().y > 0 ? 0.25 : 1.0, 0.15));
				t.hurtMarked = true;
			}
			impact(p, t, last ? 1.3f : 0.55f);
			sound(p, last ? SaiyanKitSounds.FINISHER : SaiyanKitSounds.PUNCH_LIGHT, last ? 0.65f : 0.5f, last ? 1.0f : 0.96f + step * 0.03f);
		} else {
			sound(p, SaiyanKitSounds.SWING, 0.35f, 0.95f + step * 0.04f);
		}
		st[0] = last ? 0 : step + 1;
		if (last) {
			st[2] = now + SaiyanKitConfig.COMBO_RECOVERY;
		}
	}

	// ---------------------------------------------------------------- R: Saiyan Rush

	static int rushHits(SaiyanForm f) {
		return f == SaiyanForm.MASTERED_UI ? SaiyanKitConfig.RUSH_ULTRA_HITS : f.kaioken() ? SaiyanKitConfig.RUSH_KAIOKEN_HITS : SaiyanKitConfig.RUSH_HITS;
	}

	static void rush(ServerPlayer p) {
		cooldown(p, RUSH);
		Run r = begin(p, RUSH, true);
		r.dir = moveDir(p);
		anim(p, ANIM_RUSH);
		fx(p, SaiyanKitFxPayload.TRAIL, p.getId(), Vec3.ZERO, Vec3.ZERO, 1f, hitColor(Saiyan.form(p)), SaiyanKitConfig.RUSH_TICKS + 5);
		sound(p, SaiyanKitSounds.WHOOSH, 0.6f, 1.0f);
		AbilityHelpers.launchSelf(p, r.dir.scale(SaiyanKitConfig.RUSH_SPEED));
		fallSafe(p);
	}

	static void tickRush(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		SaiyanForm form = Saiyan.form(p);
		long now = p.level().getGameTime();
		if (r.fired < 0) {
			// the dash, until someone is in reach
			r.target = nearestInFront(p, 2.4);
			boolean over = age >= SaiyanKitConfig.RUSH_TICKS;
			if (r.target == null && !over) {
				AbilityHelpers.launchSelf(p, r.dir.scale(SaiyanKitConfig.RUSH_SPEED));
				return;
			}
			if (r.target == null) {
				r.target = nearestInFront(p, SaiyanKitConfig.COMBO_RANGE);
			}
			AbilityHelpers.launchSelf(p, Vec3.ZERO);
			if (r.target == null) {
				anim(p, ANIM_WHIFF_KICK);
				sound(p, SaiyanKitSounds.SWING, 0.4f, 0.85f);
				finish(p, r);
				return;
			}
			r.fired = now;
			r.hits = rushHits(form);
			if (form == SaiyanForm.MASTERED_UI) {
				anim(p, ANIM_FLURRY);
				sound(p, SaiyanKitSounds.FLURRY, 0.55f, 1.15f);
			}
			r.origin = new Vec3(0, r.stage, 0); // the hits already skipped, for the clock below
		}
		LivingEntity t = r.target;
		if (t != null && (!t.isAlive() || t.level() != p.level() || t.distanceTo(p) > 6.0 + t.getBbWidth())) {
			r.target = t = nearestInFront(p, SaiyanKitConfig.COMBO_RANGE);
			r.owed = 0f;
			if (t == null) {
				finish(p, r);
				return;
			}
		}
		// both held where they are
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		if (t != null && !isBoss(t)) {
			t.setDeltaMovement(0, Math.min(0.0, t.getDeltaMovement().y), 0); // (and after each blow, below)
			t.hurtMarked = true;
		}
		int gap = r.hits > SaiyanKitConfig.RUSH_HITS ? 2 : 3;
		int windup = 2;
		int clock = (int) (now - r.fired) + (int) r.origin.y * gap;
		int last = r.hits - 1;
		if (clock == last * gap) {
			anim(p, form == SaiyanForm.SSJ4 ? ANIM_CLAW_FINISH : ANIM_RUSH_FINISH);
		}
		if (r.stage < last && clock >= r.stage * gap) {
			rushHit(p, r, t, form, damage(p, SaiyanKitConfig.RUSH_TOTAL) * (1f - SaiyanKitConfig.RUSH_FINISH_SHARE) / last);
		} else if (r.stage >= last && clock >= last * gap + windup) {
			rushFinish(p, r, t, form, damage(p, SaiyanKitConfig.RUSH_TOTAL) * SaiyanKitConfig.RUSH_FINISH_SHARE + r.owed);
			finish(p, r);
		}
	}

	private static void rushHit(ServerPlayer p, Run r, LivingEntity t, SaiyanForm form, float damage) {
		int n = r.stage++;
		if (t == null) {
			return;
		}
		boolean claw = form == SaiyanForm.SSJ4;
		if (form != SaiyanForm.MASTERED_UI) {
			anim(p, claw ? n % 2 == 0 ? ANIM_CLAW_R : ANIM_CLAW_L : RUSH_ANIMS[n % RUSH_ANIMS.length]);
		}
		if (t instanceof Player) {
			r.owed += damage; // it would be lost to their hurt-immunity: the last hit carries it
		} else if (!strike(p, t, p.position(), damage, 0.0, 0.0, true)) {
			return;
		}
		if (!isBoss(t)) {
			t.setDeltaMovement(0, Math.min(0.0, t.getDeltaMovement().y), 0); // vanilla's hurt hop would float them up, blow by blow
			t.hurtMarked = true;
		}
		impact(p, t, 0.6f);
		if (claw) {
			fx(p, SaiyanKitFxPayload.CLAW, t.getId(), centre(t), p.getLookAngle(), 1.0f, 0xFF4A32, n % 2);
		}
		sound(p, SaiyanKitSounds.PUNCH_LIGHT, 0.5f, 0.95f + n * 0.04f);
	}

	private static void rushFinish(ServerPlayer p, Run r, LivingEntity t, SaiyanForm form, float damage) {
		if (t == null || !strike(p, t, p.position(), damage, SaiyanKitConfig.RUSH_KNOCKBACK, SaiyanKitConfig.RUSH_LIFT, true, true)) {
			return;
		}
		impact(p, t, 1.5f);
		if (form == SaiyanForm.SSJ4) {
			fx(p, SaiyanKitFxPayload.CLAW, t.getId(), centre(t), p.getLookAngle(), 1.7f, 0xFF4A32, 2);
		}
		sound(p, SaiyanKitSounds.FINISHER, 0.7f, 1.0f);
	}

	/** Super Saiyan 3's Dragon Fist ({@code SaiyanKitSignature}): a dragon of {@code rgb} bursts from the fist and pierces everyone along {@code reach}. */
	static void dragonFist(ServerPlayer p, LivingEntity held, float damage, float owed, double reach, int rgb) {
		dragonFist(p, held, damage, owed, reach, rgb, p.getLookAngle());
	}

	/** The same, flying along {@code dir} (v0.18.7: at the locked target). */
	static void dragonFist(ServerPlayer p, LivingEntity held, float damage, float owed, double reach, int rgb, Vec3 dir) {
		Vec3 from = p.getEyePosition().add(0, -0.3, 0);
		Vec3 far = from.add(dir.scale(reach));
		BlockHitResult wall = p.level().clip(new ClipContext(from, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = wall.getType() == HitResult.Type.MISS ? far : wall.getLocation();
		fx(p, SaiyanKitFxPayload.DRAGON, p.getId(), from, end, (float) SaiyanKitConfig.DRAGON_WIDTH, rgb, 16);
		sound(p, SaiyanKitSounds.BEAM_FIRE, 0.6f, 1.25f);
		sound(p, SaiyanKitSounds.FINISHER, 0.8f, 0.85f);
		var hit = along(p, from, end, SaiyanKitConfig.DRAGON_WIDTH);
		if (held != null) {
			hit.add(held);
		}
		for (LivingEntity e : hit) {
			if (strike(p, e, p.position(), e == held ? damage : damage - owed, SaiyanKitConfig.RUSH_KNOCKBACK * 1.2, SaiyanKitConfig.RUSH_LIFT, true, e == held)) {
				impact(p, e, 1.6f);
			}
		}
	}

	private static void finish(ServerPlayer p, Run r) {
		end(p, r);
		fallSafe(p);
	}

	// ---------------------------------------------------------------- Shift+R: Dragon Throw (v0.18.5)

	/** Grab whoever is in reach: pulled in front, whirled round twice, then hurled along the look. A boss is too big to throw: both hits, no spin. */
	static void dragonThrow(ServerPlayer p) {
		LivingEntity t = crosshairTarget(p, SaiyanKitConfig.THROW_RANGE);
		t = t != null ? t : nearestInFront(p, SaiyanKitConfig.THROW_RANGE);
		if (t == null) {
			say(p, "message.projecthero.saiyan.kit.no_target");
			return;
		}
		cooldown(p, DRAGON_THROW);
		Run r = begin(p, DRAGON_THROW, true);
		r.target = t;
		r.origin = p.position();
		anim(p, ANIM_THROW);
		sound(p, SaiyanKitSounds.WHOOSH, 0.6f, 0.8f);
		fallSafe(p);
	}

	static void tickThrow(ServerPlayer p, Run r, long age) {
		LivingEntity t = r.target;
		p.resetFallDistance();
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		if (t == null || !t.isAlive() || t.level() != p.level() || t.distanceTo(p) > 8.0) {
			finish(p, r);
			return;
		}
		boolean boss = isBoss(t);
		int grab = SaiyanKitConfig.THROW_GRAB, spin = SaiyanKitConfig.THROW_SPIN;
		float yaw0 = p.getYRot();
		if (!boss && age <= grab + spin) {
			// held at arm's length: in front for the grab, then swung round him (two turns), back in front to be let go
			double turn = age <= grab ? 0.0 : (age - grab) / (double) spin * 720.0;
			double r0 = age <= grab ? 1.2 + (SaiyanKitConfig.THROW_RADIUS - 1.2) * age / grab : SaiyanKitConfig.THROW_RADIUS;
			Vec3 arm = Vec3.directionFromRotation(0f, (float) (yaw0 + turn)).scale(r0 + t.getBbWidth() * 0.5);
			Vec3 at = r.origin.add(arm).add(0, 0.25 + 0.35 * Math.sin(Math.min(1.0, age / (double) (grab + spin)) * Math.PI), 0);
			if (!clear(t, at)) {
				at = t.position(); // a wall in the way: they stay where they are for this tick
			}
			t.teleportTo(at.x, at.y, at.z);
			t.setDeltaMovement(Vec3.ZERO);
			t.hurtMarked = true;
			t.resetFallDistance();
			if (age % 4 == 0) {
				sound(p, SaiyanKitSounds.WHOOSH, 0.45f, 1.1f + age * 0.02f);
			}
		}
		if (age == grab + spin) {
			float total = damage(p, SaiyanKitConfig.THROW_TOTAL);
			Vec3 look = p.getLookAngle();
			Vec3 dir = new Vec3(look.x, Math.max(-0.3, Math.min(0.5, look.y)), look.z).normalize();
			t.invulnerableTime = 0;
			if (strike(p, t, p.position(), total * SaiyanKitConfig.THROW_RELEASE_SHARE, 0.0, 0.0, true)) {
				impact(p, t, 1.3f);
			}
			if (boss) {
				// no throw: the crash's share lands at once
				t.invulnerableTime = 0;
				if (strike(p, t, p.position(), total * (1f - SaiyanKitConfig.THROW_RELEASE_SHARE), 0.0, 0.0, true, true)) {
					impact(p, t, 1.6f);
				}
			} else if (t.isAlive()) {
				t.setDeltaMovement(dir.scale(SaiyanKitConfig.THROW_SPEED).add(0, SaiyanKitConfig.THROW_LIFT, 0));
				t.hurtMarked = true;
				FLINGS.add(new Fling(p, t, total * (1f - SaiyanKitConfig.THROW_RELEASE_SHARE), total * SaiyanKitConfig.THROW_SPLASH_SHARE));
				fx(p, SaiyanKitFxPayload.TRAIL, t.getId(), Vec3.ZERO, Vec3.ZERO, 0f, hitColor(Saiyan.form(p)), SaiyanKitConfig.THROW_FLIGHT / 2);
			}
			sound(p, SaiyanKitSounds.FINISHER, 0.75f, 0.9f);
		}
		if (age >= grab + spin + 4) {
			finish(p, r);
		}
	}

	/** Every server tick: the thrown crash into a wall, the ground or someone, or the flight runs out. */
	static void serverTick(net.minecraft.server.MinecraftServer server) {
		if (FLINGS.isEmpty()) {
			return;
		}
		for (Fling f : new ArrayList<>(FLINGS)) {
			ServerPlayer p = server.getPlayerList().getPlayer(f.owner);
			LivingEntity t = f.target;
			long now = f.level.getGameTime();
			if (p == null || p.level() != f.level || !t.isAlive() || t.level() != f.level || now > f.until) {
				FLINGS.remove(f);
				continue;
			}
			t.resetFallDistance();
			Vec3 moved = t.position().subtract(f.last);
			f.last = t.position();
			boolean wall = t.horizontalCollision || t.verticalCollision && moved.y >= 0 && now > f.until - SaiyanKitConfig.THROW_FLIGHT + 2;
			boolean ground = t.onGround() && now > f.until - SaiyanKitConfig.THROW_FLIGHT + 3;
			boolean into = false;
			for (LivingEntity e : HeroTargets.harmable(f.level, p, t.getBoundingBox().inflate(0.6))) {
				if (e != t && e != p && e.isAlive() && f.hit.add(e.getId())) {
					into = true;
					if (strike(p, e, t.position(), f.splash, 1.0, 0.3, true)) {
						impact(p, e, 1.2f);
					}
				}
			}
			if (wall || ground || into) {
				FLINGS.remove(f);
				t.invulnerableTime = 0;
				if (strike(p, t, t.position().subtract(moved), f.crash, 0.0, 0.0, true, true)) {
					impact(p, t, 1.7f);
				}
				t.setDeltaMovement(t.getDeltaMovement().multiply(0.2, 0.5, 0.2));
				t.hurtMarked = true;
				Vec3 at = t.position();
				fxAt(f.level, at, SaiyanKitFxPayload.CRATER, p.getId(), at, Vec3.ZERO, 2.0f, hitColor(Saiyan.form(p)), 1);
				soundAt(f.level, at, SaiyanKitSounds.BOOM, 0.6f, 1.1f);
			}
		}
	}

	/** Room for {@code e}'s body at {@code feet}. */
	private static boolean clear(LivingEntity e, Vec3 feet) {
		return e.level().noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(feet));
	}

	/** How many thrown are in flight (tests). */
	static int flingsInFlight() {
		return FLINGS.size();
	}

	// ---------------------------------------------------------------- X: Instant Transmission

	/** Behind the creature looked at, else to the point looked at. */
	static void blink(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		double reach = loadedReach(level(p), eye, look, SaiyanKitConfig.BLINK_RANGE);
		BlockHitResult hit = level(p).clip(new ClipContext(eye, eye.add(look.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		LivingEntity t = lookedAt(p, eye, hit.getLocation());
		Vec3 spot = t != null ? safeSpot(p, t) : point(p, eye, look, hit);
		if (spot == null) {
			say(p, "message.projecthero.saiyan.kit.no_room");
			return;
		}
		cooldown(p, BLINK);
		Run r = begin(p, BLINK, true);
		r.target = t;
		r.origin = spot;
		anim(p, ANIM_BLINK);
	}

	static void tickBlink(ServerPlayer p, Run r, long age) {
		AbilityHelpers.launchSelf(p, Vec3.ZERO);
		if (age < SaiyanKitConfig.BLINK_WINDUP) {
			return;
		}
		finish(p, r);
		LivingEntity t = r.target;
		Vec3 spot = t == null ? PegasusTeleport.fits(level(p), p, r.origin) ? r.origin : null
				: t.isAlive() && t.level() == p.level() ? safeSpot(p, t) : null;
		if (spot == null) {
			Saiyan.startCooldown(p, BLINK, 0); // gone in those 3 ticks
			return;
		}
		float yaw = p.getYRot(), pitch = p.getXRot();
		if (t != null) {
			Vec3 face = centre(t).subtract(spot.add(0, p.getEyeHeight(), 0));
			yaw = (float) Math.toDegrees(Math.atan2(-face.x, face.z));
			pitch = (float) -Math.toDegrees(Math.atan2(face.y, Math.sqrt(face.x * face.x + face.z * face.z)));
		}
		transmit(p, level(p), spot, yaw, pitch);
	}

	/** How far along the look the chunks are loaded: a ray past that would load them. */
	private static double loadedReach(ServerLevel level, Vec3 eye, Vec3 look, double range) {
		for (double d = 0.0; d <= range; d += 1.0) {
			if (!PegasusTeleport.loaded(level, BlockPos.containing(eye.add(look.scale(d))))) {
				return Math.max(0.0, d - 1.0);
			}
		}
		return range;
	}

	/** The first creature on the line. Far ones get a wider margin, as they are tiny to aim at. */
	private static LivingEntity lookedAt(ServerPlayer p, Vec3 eye, Vec3 end) {
		LivingEntity best = null;
		double near = Double.MAX_VALUE;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(2.0),
				e -> e != p && e.isAlive() && e.isPickable() && !e.isInvisibleTo(p) && !e.isPassengerOfSameVehicle(p))) {
			AABB box = e.getBoundingBox().inflate(0.3 + 0.01 * e.distanceTo(p));
			double d = box.contains(eye) ? 0.0 : box.clip(eye, end).map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
			if (d < near && p.hasLineOfSight(e)) {
				near = d;
				best = e;
			}
		}
		return best;
	}

	/** Where the look ends: on the ground, on top of a ledge, against a wall or in the open air; else the last safe spot on the way there. */
	private static Vec3 point(ServerPlayer p, Vec3 eye, Vec3 look, BlockHitResult hit) {
		ServerLevel level = level(p);
		if (hit.getType() != HitResult.Type.MISS && hit.getDirection().getAxis().isHorizontal()) {
			BlockPos b = hit.getBlockPos();
			double top = level.getBlockState(b).getCollisionShape(level, b).max(Direction.Axis.Y);
			Vec3 ledge = new Vec3(b.getX() + 0.5, b.getY() + top, b.getZ() + 0.5);
			if (spotOk(p, ledge)) {
				return ledge;
			}
		}
		double far = eye.distanceTo(hit.getLocation());
		for (double d = far; d >= 2.0; d -= 0.5) {
			Vec3 at = eye.add(look.scale(d));
			for (double down : hit.getType() == HitResult.Type.MISS ? new double[] { p.getEyeHeight() } : new double[] { 0.0, 1.0, p.getEyeHeight() }) {
				Vec3 feet = at.add(0, -down, 0);
				if (feet.distanceToSqr(p.position()) > 2.25 && spotOk(p, feet) && open(level, at, feet)) {
					return feet;
				}
			}
		}
		return null;
	}

	private static boolean spotOk(ServerPlayer p, Vec3 feet) {
		return PegasusTeleport.fits(level(p), p, feet) && harmless(level(p), feet, !floor(level(p), feet));
	}

	/** No wall between the two points. */
	private static boolean open(ServerLevel level, Vec3 a, Vec3 feet) {
		Vec3 body = feet.add(0, 0.9, 0);
		return level.clip(new ClipContext(a, body, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()))
				.getType() == HitResult.Type.MISS;
	}

	/**
	 * v0.18.5 Instant Kamehameha: a spot facing {@code t}, 3 blocks off its body on the Saiyan's side (then further round), with room
	 * and nothing harmful; null if there is none.
	 */
	static Vec3 besideFor(ServerPlayer p, LivingEntity t) {
		Vec3 toMe = p.position().subtract(t.position()).multiply(1, 0, 1);
		float base = toMe.lengthSqr() < 1.0e-4 ? t.getYRot() : (float) Math.toDegrees(Math.atan2(-toMe.x, toMe.z));
		double r = t.getBbWidth() * 0.5 + 3.0;
		boolean air = Saiyan.isFlying(p) || !t.onGround();
		for (int a : new int[] { 0, 30, -30, 60, -60, 90, -90, 135, -135, 180 }) {
			Vec3 at = t.position().add(Vec3.directionFromRotation(0f, base + a).scale(r));
			for (double up : new double[] { 0.0, 1.0, -1.0 }) {
				Vec3 spot = at.add(0, up, 0);
				if (PegasusTeleport.fits(level(p), p, spot) && harmless(level(p), spot, air) && open(level(p), centre(t), spot)) {
					return spot;
				}
			}
		}
		return null;
	}

	/** v0.18.5 Instant Kamehameha with nobody aimed at: up to {@code range} along the look, the last free spot before a wall. */
	static Vec3 alongLook(ServerPlayer p, double range) {
		Vec3 look = p.getLookAngle();
		Vec3 from = p.position();
		Vec3 to = null;
		for (double d = 1.0; d <= range + 1.0e-3; d += 0.5) {
			Vec3 at = from.add(look.scale(d));
			if (!clear(p, at)) {
				break;
			}
			if (harmless(level(p), at, true)) {
				to = at;
			}
		}
		return to;
	}

	/** Behind {@code t}, or the nearest way round to it with room to stand and nothing harmful underfoot; null if there is none. */
	private static Vec3 safeSpot(ServerPlayer p, LivingEntity t) {
		double r = t.getBbWidth() * 0.5 + 0.9;
		boolean air = Saiyan.isFlying(p) || !t.onGround();
		for (int a : new int[] { 180, 150, 210, 120, 240, 90, 270, 45, 315, 0 }) {
			Vec3 at = t.position().add(Vec3.directionFromRotation(0f, t.getYRot() + a).scale(r));
			for (double up : new double[] { 0.0, 1.0, -1.0 }) {
				Vec3 spot = at.add(0, up, 0);
				if (PegasusTeleport.fits(level(p), p, spot) && harmless(level(p), spot, air) && open(level(p), centre(t), spot)) {
					return spot;
				}
			}
		}
		return null;
	}

	/** Nothing harmful at {@code feet}, and (unless in the air) ground within 3 blocks with nothing harmful on the way. */
	static boolean harmless(ServerLevel level, Vec3 feet, boolean air) {
		BlockPos b = BlockPos.containing(feet);
		for (int dy = 0; dy >= (air ? 0 : -3); dy--) {
			BlockPos q = b.above(dy);
			BlockState s = level.getBlockState(q);
			if (s.getFluidState().is(FluidTags.LAVA) || s.getBlock() instanceof BaseFireBlock || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.CAMPFIRE)
					|| s.is(Blocks.CACTUS) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.POWDER_SNOW)) {
				return false;
			}
			if (dy < 0 && !s.getCollisionShape(level, q).isEmpty()) {
				return true;
			}
		}
		return air;
	}

	// ---------------------------------------------------------------- Shift+X: Afterimage

	static void afterimage(ServerPlayer p) {
		Vec3 go = p.getKnownMovement();
		go = Saiyan.isFlying(p) ? go : go.multiply(1, 0, 1);
		go = go.lengthSqr() > 0.0016 ? go.normalize() : Vec3.directionFromRotation(0f, p.getYRot()).scale(-1);
		Vec3 from = p.position();
		Vec3 to = from;
		for (double d = 0.5; d <= SaiyanKitConfig.AFTERIMAGE_STEP + 1.0e-3; d += 0.5) {
			Vec3 next = to.add(go.scale(0.5));
			if (!clear(p, next)) {
				next = next.add(0, 1.0, 0); // up a step
				if (!clear(p, next)) {
					break;
				}
			}
			to = next;
		}
		if (to == from) {
			say(p, "message.projecthero.saiyan.kit.no_room");
			return;
		}
		cooldown(p, AFTERIMAGE);
		MirrorImageEntity decoy = BatchDContent.MIRROR_IMAGE.create(level(p));
		if (decoy != null) {
			decoy.moveTo(from.x, from.y, from.z, p.getYRot(), p.getXRot());
			decoy.setYHeadRot(p.getYRot());
			decoy.yBodyRot = p.getYRot();
			decoy.copyFrom(p);
			decoy.makeStill(SaiyanKitConfig.AFTERIMAGE_TICKS);
			level(p).addFreshEntity(decoy);
		}
		fx(p, SaiyanKitFxPayload.TRAIL, p.getId(), Vec3.ZERO, Vec3.ZERO, 0f, hitColor(Saiyan.form(p)), 8);
		sound(p, SaiyanKitSounds.VANISH, 0.5f, 1.2f);
		p.teleportTo(to.x, to.y, to.z);
		AbilityHelpers.launchSelf(p, go.scale(0.25));
		anim(p, ANIM_DASH);
		fallSafe(p);
	}

	// ---------------------------------------------------------------- Shift+C: Earth Breaker

	static void breaker(ServerPlayer p) {
		cooldown(p, BREAKER);
		Run r = begin(p, BREAKER, true);
		r.hits = p.onGround() ? SaiyanKitConfig.BREAKER_RISE : 3; // already up: a short wind-up, then the dive
		com.projecthero.mod.saiyan.SaiyanFlight.stop(p);
		anim(p, ANIM_LEAP);
		Vec3 ahead = p.getLookAngle().multiply(1, 0, 1).scale(0.35);
		AbilityHelpers.launchSelf(p, new Vec3(ahead.x, p.onGround() ? 0.95 : 0.2, ahead.z));
		sound(p, SaiyanKitSounds.WHOOSH, 0.5f, 0.9f);
		fallSafe(p);
	}

	static void tickBreaker(ServerPlayer p, Run r, long age) {
		p.resetFallDistance();
		if (age < r.hits) {
			return;
		}
		if (r.stage == 0) {
			r.stage = 1;
			anim(p, ANIM_BREAKER);
			fx(p, SaiyanKitFxPayload.TRAIL, p.getId(), Vec3.ZERO, Vec3.ZERO, 1f, hitColor(Saiyan.form(p)), 14);
		}
		boolean down = age > r.hits + 1 && (p.onGround() || p.isInWater());
		if (!down && age < SaiyanKitConfig.BREAKER_MAX) {
			AbilityHelpers.launchSelf(p, new Vec3(0, -2.0, 0));
			return;
		}
		finish(p, r);
		if (!down) {
			return; // a dive into the void or off a cliff: nothing to break
		}
		anim(p, ANIM_GROUND);
		Vec3 at = p.position();
		for (LivingEntity e : around(p, at, SaiyanKitConfig.BREAKER_RADIUS)) {
			if (strike(p, e, at, damage(p, SaiyanKitConfig.BREAKER), 0.5, SaiyanKitConfig.BREAKER_LIFT, true)) {
				impact(p, e, 0.8f);
			}
		}
		fxAt(level(p), at, SaiyanKitFxPayload.CRATER, p.getId(), at, Vec3.ZERO, (float) SaiyanKitConfig.BREAKER_RADIUS, hitColor(Saiyan.form(p)), 2);
		sound(p, SaiyanKitSounds.BOOM, 0.8f, 0.85f);
	}

	// ---------------------------------------------------------------- helpers

	/** The creature under the crosshair within {@code range} (through no block), else the nearest one close to the look. */
	static LivingEntity crosshairTarget(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		Vec3 far = eye.add(p.getLookAngle().scale(range));
		BlockHitResult bhr = p.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = bhr.getType() == HitResult.Type.MISS ? far : bhr.getLocation();
		EntityHitResult ehr = ProjectileUtil.getEntityHitResult(p, eye, end, new AABB(eye, end).inflate(1.5),
				e -> e instanceof LivingEntity le && le != p && le.isAlive() && e.isPickable() && HeroTargets.canHarm(p, e), eye.distanceToSqr(end));
		if (ehr != null && ehr.getEntity() instanceof LivingEntity le) {
			return le;
		}
		for (LivingEntity e : inFront(p, range, 0.97)) {
			if (p.hasLineOfSight(e)) {
				return e;
			}
		}
		return null;
	}

	/** The look, flattened on the ground when aiming down (so a dash never drives into the floor). */
	static Vec3 moveDir(ServerPlayer p) {
		Vec3 d = p.getLookAngle();
		if (p.onGround() && d.y < 0.05) {
			d = new Vec3(d.x, 0, d.z);
		}
		if (d.lengthSqr() < 1.0e-4) {
			d = Vec3.directionFromRotation(0f, p.getYRot());
		}
		return d.normalize();
	}

	static boolean clear(ServerPlayer p, Vec3 feet) {
		return p.level().noCollision(p, p.getDimensions(p.getPose()).makeBoundingBox(feet));
	}

	/** The top of the first solid block at or under {@code pos} (8 blocks down at most), else {@code pos}. */
	static Vec3 groundBelow(ServerLevel level, Vec3 pos) {
		BlockPos b = BlockPos.containing(pos);
		for (int i = 0; i < 9; i++) {
			BlockPos q = b.below(i);
			if (!level.getBlockState(q).getCollisionShape(level, q).isEmpty()) {
				return new Vec3(pos.x, q.getY() + level.getBlockState(q).getCollisionShape(level, q).max(Direction.Axis.Y), pos.z);
			}
		}
		return pos;
	}
}
