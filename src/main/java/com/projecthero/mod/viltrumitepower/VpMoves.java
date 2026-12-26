package com.projecthero.mod.viltrumitepower;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.combat.HeroToughness;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.kryptonian.KryptonianCombat;
import com.projecthero.mod.titanshifter.TitanCombat;
import com.projecthero.mod.viltrumite.ViltrumiteEntity;
import com.projecthero.mod.viltrumitepower.data.VpState;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 the Viltrumite power's moves (docs/VILTRUMITE_POWER_REFERENCE.md). A blow lands on its clip's hit tick ({@link VpAnim#hit}). A move
 * that flies his body is a {@link Flight}: one at a time. No move breaks a block.
 */
public final class VpMoves {
	private enum Kind {
		RUSH, GRAB, DRAG, DASH, FLYBY, SLAM, RISE, DIVE
	}

	/** A move that carries him through the air. */
	private static final class Flight {
		final Kind kind;
		final long start;
		Vec3 dir, last;
		int target = -1, count;
		double travelled;
		long next;
		float power = 1;
		final Set<Integer> hit = new HashSet<>();

		Flight(Kind kind, ServerPlayer p, Vec3 dir) {
			this.kind = kind;
			this.start = ViltrumitePower.now(p);
			this.dir = dir;
			this.last = p.position();
		}
	}

	/** Who he carries. */
	private static final class Hold {
		final int id;
		final long start;
		final boolean hadNoGravity;
		int blows;
		long nextBlow;
		boolean beating;
		Vec3 last;

		Hold(LivingEntity e, ServerPlayer p) {
			id = e.getId();
			start = ViltrumitePower.now(p);
			hadNoGravity = e.isNoGravity();
			last = p.position();
		}
	}

	private static final class Run {
		final List<Later> later = new ArrayList<>();
		int step;
		long lastBlow;
		boolean queued;
		Flight flight;
		Hold hold;
	}

	private record Later(long at, Runnable run) {
	}

	private record Thrown(UUID by, long at, float damage) {
	}

	private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();
	private static final Map<Integer, Thrown> THROWN = new ConcurrentHashMap<>();

	private VpMoves() {
	}

	static void clearSessionState() {
		RUNS.clear();
		THROWN.clear();
	}

	static void forget(UUID id) {
		RUNS.remove(id);
		THROWN.values().removeIf(t -> t.by().equals(id));
	}

	private static Run run(ServerPlayer p) {
		return RUNS.computeIfAbsent(p.getUUID(), k -> new Run());
	}

	private static void later(ServerPlayer p, int ticks, Runnable r) {
		run(p).later.add(new Later(ViltrumitePower.now(p) + ticks, r));
	}

	/** Everything ends and he lets go. */
	static void stopAll(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		if (r != null) {
			letGo(p, r);
			RUNS.remove(p.getUUID());
		}
	}

	public static boolean carrying(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		return r != null && r.hold != null;
	}

	/** Carried by anyone with this power: it can't hit anybody. */
	public static boolean isCarried(LivingEntity e) {
		for (Run r : RUNS.values()) {
			if (r.hold != null && r.hold.id == e.getId()) {
				return true;
			}
		}
		return false;
	}

	// ================================================================ keys

	static void key(ServerPlayer p, AbilitySlot slot, boolean down, boolean shift) {
		Run r = run(p);
		if (!down) {
			if (slot == AbilitySlot.SLOT_1 && r.hold != null) {
				r.hold.beating = false;
			} else if (slot == AbilitySlot.SLOT_6) {
				endBrace(p);
			}
			return;
		}
		if (r.flight != null || ViltrumitePower.state(p).braceAt > 0L) {
			return;
		}
		if (r.hold != null) {
			switch (slot) {
				case SLOT_1 -> r.hold.beating = true;
				case SLOT_2 -> {
					if (shift) {
						slam(p, r);
					} else {
						throwHeld(p, r);
					}
				}
				case SLOT_5 -> ViltrumitePower.switchRelentless(p);
				case SLOT_6 -> {
					if (shift) {
						skyfall(p, r);
					}
				}
				default -> {
				}
			}
			return;
		}
		switch (slot) {
			case SLOT_1 -> {
				if (shift) {
					rush(p, r);
				} else {
					combo(p, r);
				}
			}
			case SLOT_2 -> seize(p, r, shift);
			case SLOT_3 -> {
				if (shift) {
					flyby(p, r);
				} else {
					dash(p, r);
				}
			}
			case SLOT_4 -> {
				if (shift) {
					clap(p);
				} else {
					hammer(p);
				}
			}
			case SLOT_5 -> {
				if (shift) {
					challenge(p);
				} else {
					ViltrumitePower.switchRelentless(p);
				}
			}
			case SLOT_6 -> {
				if (shift) {
					skyfall(p, r);
				} else if (ready(p, VpKeys.CLASH)) {
					ViltrumitePower.edit(p, s -> s.braceAt = ViltrumitePower.now(p));
					ViltrumitePower.anim(p, VpAnim.BRACE);
				}
			}
			default -> {
			}
		}
	}

	private static boolean ready(ServerPlayer p, String id) {
		int cd = ViltrumitePower.cooldown(p, id);
		if (cd > 0) {
			ViltrumitePower.say(p, "cooldown", net.minecraft.network.chat.Component.translatable("projecthero.viltrumite.ability." + id),
					String.format(java.util.Locale.ROOT, "%.1f", cd / 20f));
			return false;
		}
		return true;
	}

	// ================================================================ hits

	public static boolean isBoss(LivingEntity e) {
		return e.getMaxHealth() >= VpTable.BOSS_HEALTH || TitanCombat.isBoss(e);
	}

	/** Light enough to carry; a player only while the server lets powers hold players. Public for the tests. */
	public static boolean canHold(ServerPlayer p, LivingEntity e) {
		if (!HeroTargets.canHarm(p, e) || isBoss(e) || e.isPassenger() || e.isVehicle() || e.getBbWidth() > 2.2f || isCarried(e)) {
			return false;
		}
		// an ordinary Viltrumite (250 health) is over the shared limit, and wrestling them is what this power is for
		return e instanceof ViltrumiteEntity ? e.getMaxHealth() <= VpTable.GRAB_MAX_HEALTH : AbilityHelpers.isValidGrabTarget(e, p);
	}

	/** One blow: {@code amount} times his state and the Momentum {@code power}; a boss never loses more than its share. */
	static boolean strike(ServerPlayer p, LivingEntity e, float amount, float power) {
		float dmg = VpTable.blow(amount, power * ViltrumitePower.damageFactor(p));
		if (isBoss(e)) {
			dmg = Math.min(dmg, e.getMaxHealth() * VpTable.BOSS_CAP);
		}
		ViltrumitePower.fought(p);
		Vec3 moving = e.getDeltaMovement();
		if (!HeroTargets.canHarm(p, e) || !AbilityHelpers.hurtBurst(p, e, p.damageSources().playerAttack(p), dmg)) {
			return false;
		}
		e.setDeltaMovement(moving); // the move itself says where a blow sends it, not the ordinary knockback
		Vec3 m = middle(e);
		p.serverLevel().sendParticles(ParticleTypes.CRIT, m.x, m.y, m.z, 8, 0.3, 0.3, 0.3, 0.3);
		return true;
	}

	private static void wave(ServerPlayer p, Vec3 at, double radius, float amount, float power, Set<Integer> not) {
		for (LivingEntity e : AbilityHelpers.enemiesAround(p, at, radius)) {
			if (!not.contains(e.getId()) && strike(p, e, amount, power) && !isBoss(e)) {
				AbilityHelpers.knockbackFrom(e, at, 1.1);
				AbilityHelpers.push(e, new Vec3(0, 0.35, 0));
			}
		}
	}

	private static Vec3 middle(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	/** Under the crosshair, else the nearest just in front. */
	private static LivingEntity aimed(ServerPlayer p, double range, double degrees) {
		LivingEntity t = AbilityHelpers.raycastEntity(p, range);
		if (t != null && HeroTargets.canHarm(p, t)) {
			return t;
		}
		LivingEntity best = null;
		for (LivingEntity e : KryptonianCombat.cone(p, p.getEyePosition(), p.getLookAngle(), range, degrees)) {
			if (p.hasLineOfSight(e) && (best == null || p.distanceToSqr(e) < p.distanceToSqr(best))) {
				best = e;
			}
		}
		return best;
	}

	private static void launch(LivingEntity e, Vec3 v) {
		if (e.isAlive() && !isBoss(e)) {
			AbilityHelpers.push(e, v);
		}
	}

	/** Dust and a ring where somebody hits the ground, in the ground's own colour. Nothing breaks. */
	private static void impact(ServerPlayer p, Vec3 at, double size) {
		ServerLevel level = p.serverLevel();
		BlockState st = level.getBlockState(BlockPos.containing(at.x, at.y - 0.3, at.z));
		if (!st.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), at.x, at.y + 0.2, at.z, (int) (24 * size), size * 0.5, 0.2, size * 0.5, 0.2);
		}
		KryptonianCombat.ring(level, ParticleTypes.CLOUD, at.add(0, 0.15, 0), size, 28);
		KryptonianCombat.shake(level, at, (float) Math.min(0.8, 0.18 * size), 12, 10 + size * 4);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.PLAYERS, 1.2f, 1.1f);
	}

	private static void thud(ServerPlayer p, float pitch) {
		ViltrumitePower.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 1.2f, pitch);
	}

	// ================================================================ R

	private static void combo(ServerPlayer p, Run r) {
		long now = ViltrumitePower.now(p);
		if (r.step == 0 && !ready(p, VpKeys.COMBO)) {
			return;
		}
		if (r.step > 0 && now - r.lastBlow < VpTable.COMBO_GAP) {
			r.queued = true;
			return;
		}
		blow(p, r, now);
	}

	private static void blow(ServerPlayer p, Run r, long now) {
		int i = r.step;
		boolean last = i == VpTable.COMBO.length - 1;
		r.queued = false;
		r.lastBlow = now;
		r.step = last ? 0 : i + 1;
		if (last) {
			ViltrumitePower.cool(p, VpKeys.COMBO, VpTable.COMBO_CD);
		}
		int clip = VpAnim.HOOK_R + i;
		ViltrumitePower.anim(p, clip);
		LivingEntity near = aimed(p, 5, 70);
		if (near != null && p.onGround()) { // a step in
			Vec3 to = near.position().subtract(p.position());
			double gap = to.horizontalDistance() - 1.4 - near.getBbWidth() * 0.5;
			if (gap > 0.3) {
				AbilityHelpers.launchSelf(p, new Vec3(to.x, 0, to.z).normalize().scale(Math.min(1.5, gap * 0.31)));
			}
		}
		later(p, VpAnim.hit(clip), () -> {
			LivingEntity t = aimed(p, 4.5, 80);
			if (t == null) {
				ViltrumitePower.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.7f + i * 0.08f);
				return;
			}
			if (strike(p, t, VpTable.COMBO[i], ViltrumitePower.spendMomentum(p))) {
				Vec3 look = p.getLookAngle();
				launch(t, last ? look.scale(1.8).add(0, 0.45, 0) : new Vec3(look.x * 0.1, 0.05, look.z * 0.1));
			}
			thud(p, last ? 0.55f : 0.8f + i * 0.06f);
			KryptonianCombat.shake(p.serverLevel(), middle(t), last ? 0.4f : 0.12f, last ? 9 : 4, 12);
		});
	}

	private static void rush(ServerPlayer p, Run r) {
		if (!ready(p, VpKeys.RUSH)) {
			return;
		}
		LivingEntity t = aimed(p, VpTable.RUSH_RANGE, 40);
		if (t == null) {
			ViltrumitePower.say(p, "no_target");
			return;
		}
		ViltrumitePower.cool(p, VpKeys.RUSH, VpTable.RUSH_CD);
		begin(p, r, Kind.RUSH, middle(t).subtract(p.getEyePosition()).normalize(), VpAnim.RUSH).target = t.getId();
	}

	// ================================================================ G

	private static void seize(ServerPlayer p, Run r, boolean drag) {
		String id = drag ? VpKeys.DRAG : VpKeys.GRAB;
		if (!ready(p, id)) {
			return;
		}
		LivingEntity t = aimed(p, VpTable.GRAB_RANGE, 40);
		if (t == null) {
			ViltrumitePower.say(p, "no_target");
			return;
		}
		ViltrumitePower.cool(p, id, VpKeys.maxCooldown(id));
		Flight f = begin(p, r, drag ? Kind.DRAG : Kind.GRAB, middle(t).subtract(p.getEyePosition()).normalize(), VpAnim.GRAB);
		f.target = t.getId();
	}

	private static void hold(ServerPlayer p, Run r, LivingEntity e) {
		r.hold = new Hold(e, p);
		e.setNoGravity(true);
		if (e instanceof ViltrumiteEntity v) {
			v.stagger(); // its own flight and grabs stop while he has it
		}
		ViltrumitePower.edit(p, s -> s.heldId = e.getId());
		ViltrumitePower.anim(p, VpAnim.HOLD);
		ViltrumitePower.sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1f, 0.6f);
	}

	private static LivingEntity letGo(ServerPlayer p, Run r) {
		Hold h = r.hold;
		if (h == null) {
			return null;
		}
		r.hold = null;
		ViltrumitePower.edit(p, s -> s.heldId = -1);
		ViltrumitePower.stopAnim(p, VpAnim.HOLD);
		if (!(p.level().getEntity(h.id) instanceof LivingEntity e)) {
			return null;
		}
		e.setNoGravity(h.hadNoGravity);
		e.setDeltaMovement(Vec3.ZERO);
		e.resetFallDistance();
		e.hurtMarked = true;
		return e;
	}

	/** Where the carried one hangs. Client-safe: every client pins it there. */
	public static Vec3 holdSpot(Player p, LivingEntity e) {
		Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
		double d = (p.getBbWidth() + e.getBbWidth()) * 0.5 + 0.35;
		return p.position().add(f.scale(d)).add(0, Math.max(0, p.getEyeHeight() - e.getEyeHeight()) + (p.onGround() ? 0.15 : -0.1), 0);
	}

	private static void tickHold(ServerPlayer p, Run r, long now) {
		Hold h = r.hold;
		boolean flown = r.flight != null; // Drag, the slam and Skyfall end it themselves
		boolean teleported = p.position().distanceTo(h.last) > 12;
		h.last = p.position();
		if (!(p.level().getEntity(h.id) instanceof LivingEntity e) || !e.isAlive() || teleported || !flown && now - h.start > VpTable.HOLD_MAX) {
			letGo(p, r);
			return;
		}
		Vec3 at = holdSpot(p, e);
		if (e instanceof ServerPlayer held) {
			held.teleportTo(at.x, at.y, at.z);
		} else {
			e.moveTo(at.x, at.y, at.z, p.getYRot() + 180, 0);
			e.setYHeadRot(p.getYRot() + 180);
			e.setYBodyRot(p.getYRot() + 180);
		}
		e.setDeltaMovement(Vec3.ZERO);
		e.resetFallDistance();
		if (e instanceof Mob m) {
			m.getNavigation().stop();
		}
		if (h.beating && !flown && now >= h.nextBlow) {
			if (h.blows++ >= VpTable.PUMMEL_MAX) {
				throwHeld(p, r);
				return;
			}
			h.nextBlow = now + VpTable.PUMMEL_GAP;
			ViltrumitePower.anim(p, VpAnim.PUMMEL);
			strike(p, e, VpTable.PUMMEL, ViltrumitePower.spendMomentum(p));
			thud(p, 0.9f);
		} else if (!h.beating && !flown && ViltrumitePower.state(p).anim == VpAnim.PUMMEL && now >= h.nextBlow) {
			ViltrumitePower.anim(p, VpAnim.HOLD);
		}
	}

	private static void throwHeld(ServerPlayer p, Run r) {
		LivingEntity e = letGo(p, r);
		ViltrumitePower.anim(p, VpAnim.THROW);
		if (e != null) {
			hurl(p, e, VpTable.THROW, ViltrumitePower.spendMomentum(p));
		}
	}

	/** He lets it fly: it takes the damage where it hits something. */
	private static void hurl(ServerPlayer p, LivingEntity e, float damage, float power) {
		e.setDeltaMovement(p.getLookAngle().scale(2).add(0, 0.2, 0));
		e.hasImpulse = true;
		e.hurtMarked = true;
		THROWN.put(e.getId(), new Thrown(p.getUUID(), ViltrumitePower.now(p), damage * power));
		thud(p, 0.5f);
	}

	private static void tickThrown(ServerPlayer p, long now) {
		for (var it = THROWN.entrySet().iterator(); it.hasNext();) {
			var en = it.next();
			Thrown t = en.getValue();
			if (!t.by().equals(p.getUUID())) {
				continue;
			}
			long age = now - t.at();
			if (!(p.level().getEntity(en.getKey()) instanceof LivingEntity e) || !e.isAlive()) {
				it.remove();
			} else if (age > 40 || age > 2 && (e.horizontalCollision || e.verticalCollision || e.onGround())) {
				it.remove();
				strike(p, e, t.damage(), 1);
				impact(p, e.position(), 1.6);
				e.resetFallDistance();
			}
		}
	}

	private static void slam(ServerPlayer p, Run r) {
		begin(p, r, Kind.SLAM, new Vec3(0, -1, 0), VpAnim.DIVE).target = r.hold.id;
	}

	// ================================================================ Z

	private static void hammer(ServerPlayer p) {
		if (!ready(p, VpKeys.HAMMER)) {
			return;
		}
		ViltrumitePower.cool(p, VpKeys.HAMMER, VpTable.HAMMER_CD);
		ViltrumitePower.anim(p, VpAnim.HAMMER);
		later(p, VpAnim.hit(VpAnim.HAMMER), () -> {
			LivingEntity t = aimed(p, 5, 80);
			if (t == null) {
				ViltrumitePower.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
				return;
			}
			boolean air = !t.onGround();
			strike(p, t, VpTable.HAMMER, ViltrumitePower.spendMomentum(p));
			thud(p, 0.5f);
			if (t instanceof ViltrumiteEntity v && !isBoss(t)) {
				v.stagger();
			}
			if (!isBoss(t) && t.isAlive()) {
				t.setDeltaMovement(0, air ? -3 : -0.4, 0);
				t.hurtMarked = true;
				AbilityHelpers.applyControl(t, MobEffects.MOVEMENT_SLOWDOWN, 30, 3);
			}
			impact(p, air ? middle(t) : t.position(), 1.8);
		});
	}

	private static void clap(ServerPlayer p) {
		if (!ready(p, VpKeys.CLAP)) {
			return;
		}
		ViltrumitePower.cool(p, VpKeys.CLAP, VpTable.CLAP_CD);
		ViltrumitePower.anim(p, VpAnim.CLAP);
		later(p, VpAnim.hit(VpAnim.CLAP), () -> {
			ServerLevel level = p.serverLevel();
			Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
			float power = ViltrumitePower.spendMomentum(p);
			for (LivingEntity e : KryptonianCombat.cone(p, eye, look, VpTable.CLAP_RANGE, 80)) {
				if (p.hasLineOfSight(e) && strike(p, e, VpTable.CLAP, power)) {
					launch(e, look.scale(1.8).add(0, 0.4, 0));
				}
			}
			for (Projectile shot : level.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(VpTable.CLAP_RANGE), s -> s.getOwner() != p)) {
				if (shot.position().subtract(eye).normalize().dot(look) > 0.6) {
					shot.setDeltaMovement(look.scale(Math.max(1, shot.getDeltaMovement().length())));
					shot.setOwner(p);
					shot.hurtMarked = true;
				}
			}
			for (int i = 1; i <= 5; i++) {
				Vec3 c = eye.add(look.scale(i * 1.8));
				level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 6 * i, 0.3 * i, 0.3 * i, 0.3 * i, 0.03);
			}
			ViltrumitePower.sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.6f, 0.8f);
			KryptonianCombat.shake(level, eye, 0.5f, 10, 18);
		});
	}

	// ================================================================ X

	private static void dash(ServerPlayer p, Run r) {
		if (!ready(p, VpKeys.DASH)) {
			return;
		}
		ViltrumitePower.cool(p, VpKeys.DASH, VpTable.DASH_CD);
		LivingEntity t = aimed(p, VpTable.DASH_RANGE, 20);
		Vec3 dir = t == null ? p.getLookAngle() : middle(t).subtract(p.getEyePosition()).normalize();
		begin(p, r, Kind.DASH, dir, VpAnim.DASH).target = t == null ? -1 : t.getId();
	}

	private static void flyby(ServerPlayer p, Run r) {
		if (!ready(p, VpKeys.FLYBY)) {
			return;
		}
		LivingEntity t = aimed(p, 20, 50);
		if (t == null) {
			ViltrumitePower.say(p, "no_target");
			return;
		}
		ViltrumitePower.cool(p, VpKeys.FLYBY, VpTable.FLYBY_CD);
		begin(p, r, Kind.FLYBY, middle(t).subtract(p.position()).normalize(), VpAnim.FLYBY).target = t.getId();
	}

	// ================================================================ C and Shift+V

	private static void endBrace(ServerPlayer p) {
		if (ViltrumitePower.state(p).braceAt > 0L) {
			ViltrumitePower.edit(p, s -> s.braceAt = 0L);
			ViltrumitePower.stopAnim(p, VpAnim.BRACE);
			ViltrumitePower.cool(p, VpKeys.CLASH, VpTable.CLASH_CD);
		}
	}

	private static void skyfall(ServerPlayer p, Run r) {
		if (!ready(p, VpKeys.SKYFALL)) {
			return;
		}
		LivingEntity t = r.hold != null && p.level().getEntity(r.hold.id) instanceof LivingEntity h ? h : aimed(p, 12, 40);
		if (t == null) {
			ViltrumitePower.say(p, "no_target");
			return;
		}
		ViltrumitePower.cool(p, VpKeys.SKYFALL, VpTable.SKYFALL_CD);
		if (r.hold == null && canHold(p, t)) {
			hold(p, r, t);
		}
		begin(p, r, Kind.RISE, new Vec3(0, 1, 0), VpAnim.RISE).target = t.getId();
	}

	private static void challenge(ServerPlayer p) {
		if (!ready(p, VpKeys.CHALLENGE)) {
			return;
		}
		ViltrumitePower.cool(p, VpKeys.CHALLENGE, VpTable.CHALLENGE_CD);
		ViltrumitePower.anim(p, VpAnim.ROAR);
		later(p, VpAnim.hit(VpAnim.ROAR), () -> {
			for (LivingEntity e : AbilityHelpers.hostilesAround(p, p.position(), VpTable.CHALLENGE_RANGE)) {
				if (e instanceof Mob m && !(e instanceof Player)) {
					m.setTarget(p);
				}
				if (!isBoss(e)) {
					AbilityHelpers.applyControl(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 1);
				}
			}
			ViltrumitePower.sound(p, SoundEvents.RAVAGER_ROAR, 1.6f, 1.2f);
			KryptonianCombat.ring(p.serverLevel(), ParticleTypes.CLOUD, p.position().add(0, 0.2, 0), 3, 32);
			KryptonianCombat.shake(p.serverLevel(), p.position(), 0.4f, 14, VpTable.CHALLENGE_RANGE);
		});
	}

	// ================================================================ the moves that fly him

	private static Flight begin(ServerPlayer p, Run r, Kind kind, Vec3 dir, int clip) {
		Flight f = new Flight(kind, p, dir);
		f.power = kind == Kind.GRAB ? 1 : ViltrumitePower.spendMomentum(p);
		r.flight = f;
		r.step = 0;
		r.queued = false;
		ViltrumitePower.anim(p, clip);
		ViltrumitePower.sound(p, SoundEvents.PHANTOM_SWOOP, 1f, 1.3f);
		return f;
	}

	private static void end(ServerPlayer p, Run r, Vec3 after) {
		if (r.flight != null) { // the flying pose goes with the flight; a blow gets a moment to follow through
			int clip = switch (r.flight.kind) {
				case RUSH -> VpAnim.RUSH;
				case GRAB -> VpAnim.GRAB;
				case DRAG -> VpAnim.DRAG;
				case DASH -> VpAnim.DASH;
				case FLYBY -> VpAnim.FLYBY;
				case RISE -> VpAnim.RISE;
				case SLAM, DIVE -> VpAnim.DIVE;
			};
			later(p, 3, () -> ViltrumitePower.stopAnim(p, clip));
		}
		r.flight = null;
		AbilityHelpers.launchSelf(p, after);
	}

	private static LivingEntity target(ServerPlayer p, Flight f) {
		return p.level().getEntity(f.target) instanceof LivingEntity e && e.isAlive() ? e : null;
	}

	private static void tickFlight(ServerPlayer p, Run r, Flight f, long now) {
		long age = now - f.start;
		double moved = p.position().distanceTo(f.last);
		f.travelled += moved;
		f.last = p.position();
		LivingEntity t = target(p, f);
		switch (f.kind) {
			case DASH -> {
				AABB sweep = p.getBoundingBox().expandTowards(f.dir.scale(1.6)).inflate(0.7);
				for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, sweep, x -> HeroTargets.canHarm(p, x))) {
					strike(p, e, VpTable.DASH, f.power);
					launch(e, f.dir.scale(1.5).add(0, 0.3, 0));
					thud(p, 0.6f);
					KryptonianCombat.shake(p.serverLevel(), middle(e), 0.35f, 8, 16);
					end(p, r, f.dir.scale(0.2));
					return;
				}
				if (f.travelled >= VpTable.DASH_RANGE || age > 12 || age > 4 && moved < 0.2) {
					end(p, r, f.dir.scale(0.3));
					return;
				}
				AbilityHelpers.launchSelf(p, f.dir.scale(VpTable.DASH_SPEED));
			}
			case RUSH, GRAB, DRAG -> {
				if (f.kind == Kind.DRAG && r.hold != null) {
					tickDrag(p, r, f, now, moved);
					return;
				}
				if (t == null || age > 45) {
					end(p, r, Vec3.ZERO);
					return;
				}
				Vec3 to = middle(t).subtract(p.position().add(0, 0.9, 0));
				if (to.length() > 1.8 + t.getBbWidth() * 0.5) {
					if (age > 14) {
						end(p, r, Vec3.ZERO); // it got away
						return;
					}
					f.dir = to.normalize();
					AbilityHelpers.launchSelf(p, f.dir.scale(Math.min(VpTable.DASH_SPEED, Math.max(0.3, (to.length() - 1.4) * 0.45))));
				} else if (f.kind == Kind.RUSH) {
					Vec3 flat = new Vec3(to.x, 0, to.z); // stays at arm's length
					double off = flat.length() - 1.3 - t.getBbWidth() * 0.5;
					AbilityHelpers.launchSelf(p, flat.lengthSqr() < 1.0e-3 ? p.getLookAngle().scale(-0.3) : flat.normalize().scale(Math.max(-0.4, Math.min(0.4, off * 0.4))));
					if (now >= f.next) {
						f.next = now + 3;
						boolean last = f.count++ >= VpTable.RUSH_HITS;
						strike(p, t, last ? VpTable.RUSH_LAST : VpTable.RUSH, f.count == 1 ? f.power : 1);
						thud(p, last ? 0.5f : 0.95f);
						if (last) {
							launch(t, p.getLookAngle().scale(1.6).add(0, 0.4, 0));
							end(p, r, Vec3.ZERO);
						}
					}
				} else {
					caught(p, r, f, t);
				}
			}
			case FLYBY -> tickFlyby(p, r, f, t, age);
			case SLAM, DIVE -> {
				boolean down = p.onGround() || p.verticalCollisionBelow || age > 3 && moved < 0.1;
				if (!down && age < 60) {
					if (f.kind == Kind.DIVE && r.hold == null && t != null) { // a boss waits below: onto it
						Vec3 to = middle(t).subtract(p.position());
						if (to.length() < 2.5 + t.getBbWidth()) {
							land(p, r, f, t);
							return;
						}
						f.dir = to.normalize();
					}
					AbilityHelpers.launchSelf(p, f.dir.scale(f.kind == Kind.DIVE ? 3 : 2.2));
					return;
				}
				land(p, r, f, t);
			}
			case RISE -> {
				if (age < 16 && !(age > 4 && moved < 0.2)) {
					AbilityHelpers.launchSelf(p, new Vec3(0, 1.5, 0));
				} else {
					Flight dive = new Flight(Kind.DIVE, p, new Vec3(0, -1, 0));
					dive.target = f.target;
					dive.power = f.power;
					r.flight = dive;
					ViltrumitePower.anim(p, VpAnim.DIVE);
				}
			}
		}
	}

	/** His hands reach it: he has it, or (too big to carry) his forehead does the talking. */
	private static void caught(ServerPlayer p, Run r, Flight f, LivingEntity t) {
		if (!canHold(p, t)) {
			end(p, r, Vec3.ZERO);
			ViltrumitePower.anim(p, VpAnim.HEADBUTT);
			later(p, VpAnim.hit(VpAnim.HEADBUTT), () -> {
				if (t.isAlive() && t.distanceTo(p) < 5 + t.getBbWidth()) {
					strike(p, t, VpTable.HEADBUTT, ViltrumitePower.spendMomentum(p));
					thud(p, 0.45f);
				}
			});
			return;
		}
		hold(p, r, t);
		if (f.kind == Kind.GRAB) {
			end(p, r, Vec3.ZERO);
			ViltrumitePower.say(p, "grab_hint");
		} else {
			Vec3 look = p.getLookAngle();
			Vec3 flat = new Vec3(look.x, 0, look.z);
			f.dir = flat.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : flat.normalize();
			f.next = ViltrumitePower.now(p) + 2;
			ViltrumitePower.anim(p, VpAnim.DRAG);
		}
	}

	private static void tickDrag(ServerPlayer p, Run r, Flight f, long now, double moved) {
		LivingEntity e = target(p, f);
		if (e == null || now - f.start > 60) {
			letGo(p, r);
			end(p, r, Vec3.ZERO);
			return;
		}
		if (now >= f.next) {
			f.next = now + 2;
			if (f.count++ >= VpTable.DRAG_HITS || f.count > 3 && moved < 0.1) {
				letGo(p, r);
				hurl(p, e, VpTable.DRAG_LAST, 1);
				ViltrumitePower.anim(p, VpAnim.THROW);
				end(p, r, Vec3.ZERO);
				return;
			}
			strike(p, e, VpTable.DRAG, f.power);
			BlockState st = p.level().getBlockState(BlockPos.containing(e.getX(), e.getY() - 0.4, e.getZ()));
			if (!st.isAir()) {
				p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), e.getX(), e.getY() + 0.1, e.getZ(), 14, 0.3, 0.1, 0.3, 0.15);
				ViltrumitePower.sound(p, st.getSoundType().getBreakSound(), 1f, 0.7f);
			}
		}
		AbilityHelpers.launchSelf(p, new Vec3(f.dir.x * 1.1, p.onGround() ? 0 : -0.7, f.dir.z * 1.1));
	}

	private static void tickFlyby(ServerPlayer p, Run r, Flight f, LivingEntity t, long age) {
		if (t == null || age > 70) {
			end(p, r, Vec3.ZERO);
			return;
		}
		AABB sweep = p.getBoundingBox().expandTowards(f.dir.scale(2)).inflate(0.8);
		boolean last = f.count >= VpTable.FLYBY_PASSES;
		for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, sweep, x -> HeroTargets.canHarm(p, x) && !f.hit.contains(x.getId()))) {
			f.hit.add(e.getId());
			strike(p, e, last ? VpTable.FLYBY_LAST : VpTable.FLYBY, f.count == 0 ? f.power : 1);
			thud(p, last ? 0.5f : 0.9f);
			if (last && e == t) {
				launch(e, f.dir.scale(1.6).add(0, 0.4, 0));
				end(p, r, f.dir.scale(0.3));
				return;
			}
		}
		Vec3 to = middle(t).subtract(p.position().add(0, 0.9, 0));
		Vec3 side = new Vec3(-f.dir.z, 0, f.dir.x); // past its shoulder, never through its head
		if (!f.hit.contains(t.getId()) && side.lengthSqr() > 0.01 && to.length() > 2) {
			to = to.add(side.normalize().scale(0.7 + t.getBbWidth() * 0.5));
		}
		// past it and some way on, then round again
		if (f.hit.contains(t.getId()) && (to.length() > 6 || p.horizontalCollision)) {
			f.hit.clear();
			f.count++;
			f.dir = to.normalize();
		} else if (!f.hit.contains(t.getId())) {
			f.dir = to.normalize();
		}
		AbilityHelpers.launchSelf(p, f.dir.scale(1.9));
	}

	/** The ground: the slam or Skyfall lands. */
	private static void land(ServerPlayer p, Run r, Flight f, LivingEntity t) {
		boolean sky = f.kind == Kind.DIVE;
		LivingEntity held = letGo(p, r);
		LivingEntity e = held != null ? held : t;
		if (held != null) { // on the ground in front of him, not in his face
			held.move(net.minecraft.world.entity.MoverType.SELF, Vec3.directionFromRotation(0, p.getYRot()).scale(1.4));
		}
		Set<Integer> not = new HashSet<>();
		if (e != null && e.isAlive() && e.distanceTo(p) < 6 + e.getBbWidth()) {
			strike(p, e, sky ? VpTable.SKYFALL : VpTable.SLAM, f.power);
			not.add(e.getId());
		}
		wave(p, p.position(), sky ? 8 : 4, sky ? VpTable.SKYFALL_WAVE : VpTable.SLAM_WAVE, 1, not);
		impact(p, p.position(), sky ? 5 : 2.5);
		ViltrumitePower.anim(p, VpAnim.SLAM);
		end(p, r, Vec3.ZERO);
	}

	// ================================================================ every tick, and hits on him

	static void tick(ServerPlayer p) {
		Run r = run(p);
		long now = ViltrumitePower.now(p);
		if (!r.later.isEmpty()) {
			List<Later> due = new ArrayList<>(r.later);
			due.removeIf(l -> l.at() > now);
			r.later.removeAll(due);
			due.forEach(l -> l.run().run());
		}
		if (r.queued && now - r.lastBlow >= VpTable.COMBO_GAP && r.flight == null && r.hold == null) {
			blow(p, r, now);
		} else if (r.step > 0 && now - r.lastBlow > VpTable.COMBO_WINDOW) {
			ViltrumitePower.cool(p, VpKeys.COMBO, 15 * r.step); // broken off: a share of the wait
			r.step = 0;
		}
		VpState s = ViltrumitePower.state(p);
		if (s.braceAt > 0L && now - s.braceAt >= VpTable.CLASH_MAX) {
			endBrace(p);
		}
		if (r.flight != null) {
			tickFlight(p, r, r.flight, now);
			p.resetFallDistance();
		}
		if (r.hold != null) {
			tickHold(p, r, now);
		}
		if (!THROWN.isEmpty()) {
			tickThrown(p, now);
		}
	}

	static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		if (source.getEntity() instanceof LivingEntity by && !(by instanceof Player) && isCarried(by)) {
			return false; // it has its hands full
		}
		if (!(victim instanceof ServerPlayer p) || !ViltrumitePower.hasPower(p) || HeroToughness.bypasses(source) || HeroToughness.reissuing()) {
			return true;
		}
		if (source.is(DamageTypeTags.IS_FALL) || ViltrumitePower.awakening(p)) {
			return false;
		}
		ViltrumitePower.fought(p);
		long brace = ViltrumitePower.state(p).braceAt;
		Vec3 from = source.getSourcePosition();
		if (brace <= 0L || from == null || from.subtract(p.position()).normalize().dot(Vec3.directionFromRotation(0, p.getYRot())) < 0.2) {
			return true;
		}
		LivingEntity by = source.getEntity() instanceof LivingEntity le && le != p ? le : null;
		if (by != null && !(source.getDirectEntity() instanceof Projectile) && ViltrumitePower.now(p) - brace <= VpTable.CLASH_WINDOW) {
			endBrace(p);
			ViltrumitePower.anim(p, VpAnim.ANSWER);
			strike(p, by, VpTable.CLASH, ViltrumitePower.spendMomentum(p));
			if (by instanceof ViltrumiteEntity v) {
				v.stagger();
			}
			launch(by, by.position().subtract(p.position()).normalize().scale(1.2).add(0, 0.25, 0));
			impact(p, p.position(), 2.2);
			return false;
		}
		ViltrumitePower.sound(p, SoundEvents.SHIELD_BLOCK, 0.9f, 0.7f);
		return HeroToughness.cut(p, source, amount, (float) ViltrumitePower.takenFactor(p) * VpTable.CLASH_TAKEN);
	}
}
