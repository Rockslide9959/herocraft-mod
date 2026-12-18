package com.projecthero.mod.dinocharge.kit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.RangerCombat;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.RangerKitApi;
import com.projecthero.mod.dinocharge.Rangers;
import com.projecthero.mod.dinocharge.data.RangerState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: one Dino Charge Ranger's twelve moves. The shared base: R Dino Saber Combo, Shift+R Morpher Blast, Shift+V Dino Super
 * Charge, Shift+Z the Ranger's own Zord Strike (a glowing energy Zord, {@link ZordStrikeEntity}). Every other key is the subclass's
 * ({@link #own}). Timed moves run through {@link #later} (a per-player task list, dropped on power-down / logout / reset).
 */
public abstract class RangerKit implements RangerKitApi {
	// ---- shared ids
	public static final String SABER = "dino_saber_combo";
	public static final String BLAST = "dino_morpher_blast";
	public static final String SUPER = "dino_super_charge";

	// ---- shared pose ids (client RangerPose), 215..239
	public static final int ANIM_SLASH = 215;
	public static final int ANIM_BLAST = 216;
	public static final int ANIM_SUPER = 217;
	public static final int ANIM_ZORD = 218;
	public static final int ANIM_THROW = 219;
	public static final int ANIM_PUNCH = 220;
	public static final int ANIM_DASH = 221;
	public static final int ANIM_SPIN = 222;
	public static final int ANIM_SLAM = 223;
	public static final int ANIM_GUARD = 224;
	public static final int ANIM_ROAR = 225;
	public static final int ANIM_LEAP = 226;
	public static final int ANIM_STOMP = 227;
	public static final int ANIM_THRUST = 228;
	public static final int ANIM_SLASH2 = 229;

	/** Synced: what is in the Ranger's hand ({@link #WEAPON_SABER} / {@link #WEAPON_OWN}) until {@code dc_weapon_until}. */
	public static final String V_WEAPON = "dc_weapon";
	public static final String V_WEAPON_UNTIL = "dc_weapon_until";
	public static final int WEAPON_SABER = 1;
	public static final int WEAPON_OWN = 2;

	private record Task(long at, Consumer<ServerPlayer> run) {
	}

	private static final Map<UUID, List<Task>> TASKS = new ConcurrentHashMap<>();
	/** Hunter's Mark (any Ranger's hits do +20%): target UUID -> game time it ends. */
	static final Map<UUID, Long> MARKED = new ConcurrentHashMap<>();

	protected final Energem ranger;
	private final Map<String, Integer> cooldowns = new HashMap<>();
	private final String[][] ids = new String[6][];

	protected RangerKit(Energem ranger, String zordId, int zordCooldown) {
		this.ranger = ranger;
		ids[0] = new String[] { SABER, BLAST };
		cooldowns.put(SABER, 30);
		cooldowns.put(BLAST, 50);
		cooldowns.put(SUPER, com.projecthero.mod.dinocharge.DinoCharge.SUPER_TICKS + com.projecthero.mod.dinocharge.DinoCharge.SUPER_COOLDOWN_TICKS);
		cooldowns.put(zordId, zordCooldown);
		this.zordId = zordId;
	}

	private final String zordId;

	/** Subclass: names one key's two moves ([plain, shift]) and their cooldowns (ticks). Shift+V and Shift+Z are filled in. */
	protected final void moves(AbilitySlot slot, String plain, int plainCd, String shift, int shiftCd) {
		ids[slot.ordinal()] = new String[] { plain, shift };
		if (plain != null) {
			cooldowns.put(plain, plainCd);
		}
		if (shift != null) {
			cooldowns.put(shift, shiftCd);
		}
	}

	protected final void moves(AbilitySlot slot, String plain, int plainCd) {
		String shift = slot == AbilitySlot.SLOT_5 ? SUPER : slot == AbilitySlot.SLOT_4 ? zordId : null;
		ids[slot.ordinal()] = new String[] { plain, shift };
		cooldowns.put(plain, plainCd);
	}

	@Override
	public String[] idsOf(AbilitySlot slot) {
		int i = slot.ordinal();
		return i < ids.length && ids[i] != null ? ids[i] : new String[0];
	}

	@Override
	public int maxCooldown(String abilityId) {
		return cooldowns.getOrDefault(abilityId, 0);
	}

	// ---------------------------------------------------------------- routing

	@Override
	public void handle(ServerPlayer player, AbilitySlot slot, boolean pressed, boolean shift) {
		if (!pressed) {
			release(player, slot, shift);
			return;
		}
		switch (slot) {
			case SLOT_1 -> {
				if (shift) {
					morpherBlast(player);
				} else {
					saberCombo(player);
				}
			}
			case SLOT_4 -> {
				if (shift) {
					zordStrike(player); // (Zords.handleKey turns a Shift+Z press into the tap / hold choice first)
				} else {
					own(player, slot, false);
				}
			}
			case SLOT_5 -> {
				if (shift) {
					superCharge(player);
				} else {
					own(player, slot, false);
				}
			}
			default -> own(player, slot, shift);
		}
	}

	/** A Ranger's own move on {@code slot}. */
	protected abstract void own(ServerPlayer player, AbilitySlot slot, boolean shift);

	/** A key let go (only held moves care). */
	protected void release(ServerPlayer player, AbilitySlot slot, boolean shift) {
	}

	/** Which glowing Zord the Shift+Z calls. */
	protected abstract ZordStrikeEntity.Kind zordKind();

	// ---------------------------------------------------------------- helpers for the kits

	/** Ready? If not, a short line with the seconds left. */
	protected boolean ready(ServerPlayer p, String id) {
		if (Rangers.ready(p, id)) {
			return true;
		}
		Rangers.say(p, "message.projecthero.dinocharge.cooldown", ChatFormatting.GRAY,
				net.minecraft.network.chat.Component.translatable("projecthero.miraculous.ability." + id),
				(int) Math.ceil(Rangers.cooldownRemaining(p, id) / 20.0));
		return false;
	}

	/** Starts {@code id}'s cooldown (x0.7 in Super Charge). */
	protected void cd(ServerPlayer p, String id) {
		int t = maxCooldown(id);
		if (DinoCharge.superCharged(p)) {
			t = Math.round(t * DinoCharge.SUPER_COOLDOWN);
		}
		Rangers.setCooldown(p, id, Math.max(1, t));
	}

	protected void anim(ServerPlayer p, int id) {
		Rangers.setAnim(p, id);
	}

	/** Shows a weapon in the hand for {@code ticks}. */
	protected void weapon(ServerPlayer p, int kind, int ticks) {
		long until = p.level().getGameTime() + ticks;
		Rangers.edit(p, n -> {
			n.vals.put(V_WEAPON, (long) kind);
			n.vals.put(V_WEAPON_UNTIL, until);
		});
	}

	/** Runs {@code run} in {@code delay} ticks (only while still morphed). */
	protected static void later(ServerPlayer p, int delay, Consumer<ServerPlayer> run) {
		TASKS.computeIfAbsent(p.getUUID(), k -> new ArrayList<>()).add(new Task(p.level().getGameTime() + Math.max(0, delay), run));
	}

	protected static void sound(ServerPlayer p, net.minecraft.sounds.SoundEvent s, float vol, float pitch) {
		AbilityHelpers.sound(p, s, vol, pitch);
	}

	protected static void sound(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> s, float vol, float pitch) {
		AbilityHelpers.sound(p, s, vol, pitch);
	}

	protected static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	protected static Vec3 flatLook(ServerPlayer p) {
		Vec3 l = p.getLookAngle();
		Vec3 f = new Vec3(l.x, 0, l.z);
		return f.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : f.normalize();
	}

	protected static long now(Player p) {
		return p.level().getGameTime();
	}

	protected static long val(Player p, String key) {
		RangerState s = Rangers.peek(p);
		return s == null ? 0L : s.val(key);
	}

	protected static boolean until(Player p, String key) {
		return val(p, key) > now(p);
	}

	/** Where a dash of {@code blocks} along {@code dir} stops (before a wall). */
	protected static Vec3 dashEnd(ServerPlayer p, Vec3 dir, double blocks) {
		Vec3 from = p.position().add(0, 0.5, 0);
		Vec3 to = from.add(dir.scale(blocks));
		var hit = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 end = hit.getType() == HitResult.Type.MISS ? to : hit.getLocation().subtract(dir.scale(0.6));
		return end.subtract(0, 0.5, 0);
	}

	/**
	 * A dash: launched along {@code dir} at {@code speed} blocks a tick for {@code ticks}, hitting everything within 1.6 once each
	 * ({@code onHit}), and no fall damage at the end.
	 */
	protected void dash(ServerPlayer p, Vec3 dir, double speed, int ticks, Consumer<LivingEntity> onHit) {
		Set<UUID> done = new HashSet<>();
		Rangers.safeLanding(p);
		for (int t = 0; t < ticks; t++) {
			later(p, t, q -> {
				AbilityHelpers.launchSelf(q, new Vec3(dir.x * speed, Math.max(-0.2, q.getDeltaMovement().y * 0.5), dir.z * speed));
				RangerCombat.glow(q, q.position().add(0, 0.9, 0), 3, 0.3);
				for (LivingEntity e : RangerCombat.around(q, q.position().add(0, 0.9, 0), 1.8)) {
					if (done.add(e.getUUID())) {
						onHit.accept(e);
					}
				}
			});
		}
		later(p, ticks, q -> AbilityHelpers.launchSelf(q, q.getDeltaMovement().multiply(0.3, 1, 0.3)));
	}

	/** A leap: launched up by {@code up} and forward by {@code fwd}; {@code onLand} runs when they touch down (max 3 s). */
	protected void leap(ServerPlayer p, double up, double fwd, Consumer<ServerPlayer> onLand) {
		Vec3 d = flatLook(p);
		AbilityHelpers.launchSelf(p, new Vec3(d.x * fwd, up, d.z * fwd));
		Rangers.safeLanding(p);
		if (onLand == null) {
			return;
		}
		boolean[] landed = { false };
		for (int t = 4; t < 60; t++) {
			later(p, t, q -> {
				if (!landed[0] && (q.onGround() || q.isInWater())) {
					landed[0] = true;
					onLand.accept(q);
				}
			});
		}
	}

	/** Hits everything around {@code c} (radius {@code r}) for {@code dmg}, with a ring. */
	protected void burst(ServerPlayer p, Vec3 c, double r, float dmg, double kb, double lift) {
		RangerCombat.ring(p, c, r);
		for (LivingEntity e : RangerCombat.around(p, c, r)) {
			RangerCombat.hit(p, e, c, dmg, kb, lift);
		}
	}

	/** A straight shot / throw along the look: the first creature within {@code range} takes {@code dmg}. Returns it (or null). */
	protected LivingEntity shot(ServerPlayer p, double range, float dmg, double kb) {
		Vec3 eye = p.getEyePosition();
		Vec3 end = eye.add(p.getLookAngle().scale(range));
		var bh = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (bh.getType() != HitResult.Type.MISS) {
			end = bh.getLocation();
		}
		List<LivingEntity> on = RangerCombat.line(p, eye, end, 0.6);
		LivingEntity first = on.isEmpty() ? null : on.get(0);
		Vec3 stop = first == null ? end : first.position().add(0, first.getBbHeight() * 0.5, 0);
		RangerCombat.trail(p, eye.add(p.getLookAngle().scale(0.8)), stop);
		if (first != null) {
			RangerCombat.hit(p, first, eye, dmg, kb, 0.1);
		}
		return first;
	}

	// ---------------------------------------------------------------- the shared moves

	private void saberCombo(ServerPlayer p) {
		if (!ready(p, SABER)) {
			return;
		}
		cd(p, SABER);
		weapon(p, WEAPON_SABER, 20);
		float[] dmg = { 13f, 13f, 15f }; // v0.18.7 balance: was 12 / 12 / 14
		for (int i = 0; i < 3; i++) {
			int swing = i;
			later(p, 3 + 5 * i, q -> {
				anim(q, swing == 1 ? ANIM_SLASH2 : ANIM_SLASH);
				sound(q, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.1f + swing * 0.1f);
				Vec3 c = q.getEyePosition().add(q.getLookAngle().scale(2.0));
				level(q).sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y - 0.3, c.z, 1, 0, 0, 0, 0);
				RangerCombat.glow(q, c, 6, 0.6);
				for (LivingEntity e : RangerCombat.cone(q, 4.0, 60.0)) {
					RangerCombat.hit(q, e, q.position(), dmg[swing], swing == 2 ? 1.2 : 0.4, 0.1);
				}
			});
		}
	}

	private void morpherBlast(ServerPlayer p) {
		if (!ready(p, BLAST)) {
			return;
		}
		cd(p, BLAST);
		for (int i = 0; i < 3; i++) {
			later(p, i * 4, q -> {
				anim(q, ANIM_BLAST);
				sound(q, SoundEvents.FIREWORK_ROCKET_BLAST, 0.6f, 1.8f);
				shot(q, 40.0, 12f, 0.3); // v0.18.7 balance: was 11
			});
		}
	}

	private void superCharge(ServerPlayer p) {
		// v0.18.7: 45 s, then a 3-minute cooldown (was once per morph and it started the forced power-down)
		if (DinoCharge.superCharged(p)) {
			Rangers.say(p, "message.projecthero.dinocharge.super_on_already", ChatFormatting.GOLD);
			return;
		}
		if (!Rangers.ready(p, SUPER)) {
			Rangers.say(p, "message.projecthero.dinocharge.super_cooldown", ChatFormatting.GRAY,
					(int) Math.ceil(Rangers.cooldownRemaining(p, SUPER) / 20.0));
			return;
		}
		long until = now(p) + DinoCharge.SUPER_TICKS;
		long readyAt = until + DinoCharge.SUPER_COOLDOWN_TICKS;
		Rangers.edit(p, n -> {
			n.vals.put(DinoCharge.V_SUPER_UNTIL, until);
			n.abilityReadyAt.put(SUPER, readyAt);
		});
		anim(p, ANIM_SUPER);
		sound(p, SoundEvents.BEACON_POWER_SELECT, 1.0f, 1.3f);
		sound(p, SoundEvents.TOTEM_USE, 0.5f, 1.6f);
		Vec3 c = p.position().add(0, 1, 0);
		RangerCombat.glow(p, c, 40, 0.8);
		level(p).sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 30, 0.5, 0.9, 0.5, 0.1);
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.dinocharge.super_on").withStyle(ChatFormatting.GOLD), true);
	}

	/** v0.18.7: Shift+Z tapped (let go before the Zord summon's 1 s hold): the glowing Zord Strike. Own cooldown, no countdown. */
	public void zordStrike(ServerPlayer p) {
		if (!ready(p, zordId)) {
			return;
		}
		ZordStrikeEntity z = ZordStrikeEntity.summon(p, zordKind(), DinoCharge.superCharged(p));
		if (z == null) {
			return;
		}
		cd(p, zordId);
		anim(p, ANIM_ZORD);
		sound(p, SoundEvents.ENDER_DRAGON_GROWL, 0.6f, 1.4f);
		sound(p, SoundEvents.BEACON_ACTIVATE, 0.9f, 1.2f);
	}

	public String zordId() {
		return zordId;
	}

	// ---------------------------------------------------------------- lifecycle

	@Override
	public void tick(ServerPlayer player) {
		List<Task> tasks = TASKS.get(player.getUUID());
		boolean morphed = Rangers.transformed(player) && player.isAlive();
		if (tasks != null) {
			if (!morphed) {
				TASKS.remove(player.getUUID());
			} else {
				long now = now(player);
				List<Task> due = new ArrayList<>();
				for (Iterator<Task> it = tasks.iterator(); it.hasNext();) {
					Task t = it.next();
					if (t.at() <= now) {
						due.add(t);
						it.remove();
					}
				}
				for (Task t : due) {
					t.run().accept(player);
				}
				if (tasks.isEmpty()) {
					TASKS.remove(player.getUUID(), tasks);
				}
			}
		}
		if (!morphed) {
			return;
		}
		if (player.tickCount % 20 == 0) {
			updateBond(player);
		}
		if (player.tickCount % 200 == 0) {
			// v0.18.7 review: drop finished Hunter's Marks (a mark was only removed when that creature was hit again, so the map
			// grew for the whole session)
			long t = now(player);
			MARKED.values().removeIf(until -> until < t);
		}
		if (DinoCharge.superCharged(player) && player.tickCount % 4 == 0) {
			RangerCombat.glow(player, player.position().add(0, 1.0, 0), 2, 0.4);
		}
		kitTick(player);
	}

	/** Every tick while morphed (the subclass's running moves). */
	protected void kitTick(ServerPlayer player) {
	}

	private void updateBond(ServerPlayer p) {
		int n = 0;
		for (ServerPlayer o : p.serverLevel().players()) {
			if (o != p && o.distanceToSqr(p) <= DinoCharge.BOND_RANGE * DinoCharge.BOND_RANGE && DinoCharge.morphed(o)
					&& com.projecthero.mod.squad.Squads.areAllies(p, o)) {
				n++;
			}
		}
		int bond = Math.min(DinoCharge.BOND_MAX, n);
		if (bond != (int) val(p, DinoCharge.V_BOND)) {
			Rangers.setVal(p, DinoCharge.V_BOND, bond);
		}
	}

	@Override
	public void onDetransform(ServerPlayer player) {
		TASKS.remove(player.getUUID());
		kitDetransform(player);
	}

	/** The subclass drops its running things (effects, modifiers). */
	protected void kitDetransform(ServerPlayer player) {
	}

	@Override
	public void forget(UUID id) {
		TASKS.remove(id);
	}

	@Override
	public void clearSessionState() {
		TASKS.clear();
		MARKED.clear();
	}

	@Override
	public float modifyIncomingDamage(ServerPlayer player, DamageSource source, float amount) {
		return amount;
	}

	/** v0.18.7: mark a creature for {@code ticks} (the Raptor's Megazord assist). */
	public static void mark(LivingEntity e, int ticks) {
		MARKED.put(e.getUUID(), e.level().getGameTime() + ticks);
	}

	/** Hunter's Mark: +20% from any Ranger while it lasts. */
	public static boolean marked(LivingEntity e) {
		Long until = MARKED.get(e.getUUID());
		if (until == null) {
			return false;
		}
		if (until < e.level().getGameTime()) {
			MARKED.remove(e.getUUID());
			return false;
		}
		return true;
	}
}
