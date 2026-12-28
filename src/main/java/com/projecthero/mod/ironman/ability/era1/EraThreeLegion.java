package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.function.Predicate;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Era III: the Mk XIV LEGION COMMAND's own moves (docs/IRONMAN_ERA3_PLAN.md). The field commander: G Commander's Blow / House
 * Party, X Vanguard Dash / Trade Places, C tap Order. It commands up to three of its owner's own suits standing in Sentry Mode; the order
 * itself lives on each suit ({@link Command}, carried out by {@link IronManSentryEntity}) and is never saved: a suit that loses its
 * commander goes back to where it was left.
 */
public final class EraThreeLegion {
	public static final String SUIT = EraThree.LEGION;
	public static final String BLOW_ID = "e3mk15_commanders_blow";
	public static final String PARTY_ID = "e3mk15_house_party";
	public static final String DASH_ID = "e3mk15_vanguard_dash";
	public static final String TRADE_ID = "e3mk15_trade_places";
	/** The C key's kit move; its tap is the order. */
	public static final String C_ID = "e3mk15_order";
	public static final String OVERLOAD_ID = "e3mk15_reactor_overload";

	public static final double BLOW_REACH = 6.0;
	public static final float BLOW_DAMAGE = 28f;
	public static final float BLOW_ENERGY = 14f;
	public static final int BLOW_COOLDOWN_TICKS = 60;
	/** How long suits called in by a blow (or by a parked Legion) stay on that target before going back to what they did. */
	public static final int BRIEF_TICKS = 200;

	public static final double PARTY_RANGE = 48.0;
	public static final double PARTY_RADIUS = 5.0;
	public static final float PARTY_DAMAGE = 30f;
	public static final float PARTY_PER_SUIT = 15f;
	/** The suits turn and charge this long before everyone fires. */
	public static final int PARTY_CHARGE_TICKS = 12;
	public static final float PARTY_ENERGY = 80f;
	public static final int PARTY_COOLDOWN_TICKS = 1200;

	public static final double DASH_BLOCKS = 14.0;
	public static final double DASH_SPEED = 1.75;
	public static final double DASH_WIDTH = 2.2;
	public static final float DASH_DAMAGE = 20f;
	public static final float DASH_ENERGY = 14f;
	public static final int DASH_COOLDOWN_TICKS = 80;

	public static final double TRADE_RANGE = 64.0;
	public static final float TRADE_ENERGY = 20f;
	public static final int TRADE_COOLDOWN_TICKS = 160;

	public static final double ORDER_RANGE = 48.0;
	/** Looking up at least this steeply is "regroup". */
	public static final float ORDER_UP_PITCH = -60f;
	public static final float ORDER_ENERGY = 5f;
	public static final int ORDER_COOLDOWN_TICKS = 20;

	public static final int SQUAD = 3;
	/** Suits join from this near, and the Command Link holds this far. */
	public static final double LINK_RANGE = 48.0;
	/** Farther than this from their commander they drop out (a regrouping suit catches up first). */
	public static final double LOST_RANGE = 72.0;
	public static final float LINK_DAMAGE = 1.25f;
	public static final float LINK_ENERGY = 0.5f;
	/** What each commanded suit costs its commander a second. */
	public static final float COMMAND_COST = 2f;

	/** Which suits can join (never a second Legion). */
	private static final Set<String> JOINS = Set.of("mark_2", "mark_6", "mark_vii", "mark_9", EraThree.SENTINEL, EraThree.WRAITH, EraThree.STARBOUND);

	public enum Kind {
		ATTACK, HOLD, REGROUP
	}

	/**
	 * One standing order. {@code by} = the commanding player, or the parked Legion suit. {@code before} = what the suit goes back to when a
	 * brief attack ends (null = back to its own post and mode).
	 */
	public record Command(Kind kind, UUID by, UUID target, Vec3 at, int slot, long until, Command before) {
	}

	private EraThreeLegion() {
	}

	static void init() {
		// v0.18.11: they leave: suits off a platform set off for it at once, while the land they stand in is still loaded
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> release(handler.getPlayer(), handler.getPlayer().serverLevel()));
		net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> release(p, from));
		EraOneMk3Moves.tap(BLOW_ID, (p, suit, m) -> blow(p));
		EraOneMk3Moves.tap(PARTY_ID, (p, suit, m) -> houseParty(p));
		EraOneMk3Moves.tap(DASH_ID, (p, suit, m) -> dash(p));
		EraOneMk3Moves.tap(TRADE_ID, (p, suit, m) -> tradePlaces(p));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, ORDER_COOLDOWN_TICKS, ORDER_ENERGY, EraThreeLegion::order));
	}

	private static void say(ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e3mk15." + key, args).withStyle(colour), true);
	}

	private static void noTarget(ServerPlayer p) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.comic.no_target"), true);
	}

	/** {@code p} is gone from {@code level}: their orders there are over. Public for the gametests. */
	public static void release(ServerPlayer p, ServerLevel level) {
		LegionCalls.forget(p.getUUID());
		for (IronManSentryEntity s : level.getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				e -> !e.isRemoved() && e.fromDock() != null && e.isOwner(p))) {
			s.setCommand(null);
			s.goBackToRack(level, null);
		}
	}

	private static boolean leading(ServerPlayer p) {
		return EraThreeCommon.wearing(p, SUIT) && !IronManIntegrity.disabled(p, SUIT);
	}

	// ================================================================== the squad

	private static List<IronManSentryEntity> own(ServerPlayer owner, Predicate<IronManSentryEntity> ok) {
		List<IronManSentryEntity> out = new ArrayList<>();
		// loaded entities only: it never loads a chunk
		for (IronManSentryEntity s : owner.serverLevel().getEntities(EntityTypeTest.forClass(IronManSentryEntity.class),
				e -> !e.isRemoved() && e.isOwner(owner) && ok.test(e))) {
			out.add(s);
		}
		return out;
	}

	/** May this suit join a squad at all? */
	static boolean mayJoin(String suitId) {
		return JOINS.contains(suitId);
	}

	/** Could this suit take orders right now? */
	public static boolean joins(IronManSentryEntity s) {
		return JOINS.contains(s.suitId()) && s.powered() && !s.asleep() && !s.crated() && !s.wrecked() && !s.isOpen() && !s.busy()
				&& s.phase() == IronManSentryEntity.PHASE_IDLE && (s.duty() == null || !s.duty().under());
	}

	/** The suits already under {@code by}. */
	public static List<IronManSentryEntity> commanded(ServerPlayer owner, UUID by) {
		return own(owner, s -> s.command() != null && s.command().by().equals(by));
	}

	/** The suits an order from {@code by}, standing at {@code from}, goes to: those it already leads, then the nearest free ones, up to three. */
	private static List<IronManSentryEntity> squad(ServerPlayer owner, UUID by, Vec3 from) {
		List<IronManSentryEntity> out = commanded(owner, by);
		if (out.size() < SQUAD) {
			List<IronManSentryEntity> free = own(owner, s -> joins(s) && s.position().distanceTo(from) <= LINK_RANGE
					&& (s.command() == null || by.equals(owner.getUUID()) && !s.command().by().equals(by))); // the wearer outranks a parked Legion
			free.sort(Comparator.comparingDouble(s -> s.distanceToSqr(from)));
			for (IronManSentryEntity s : free) {
				if (out.size() < SQUAD) {
					out.add(s);
				}
			}
		}
		out.sort(Comparator.comparingInt(Entity::getId));
		return out;
	}

	private static int attack(ServerPlayer owner, UUID by, Vec3 from, LivingEntity target, boolean brief) {
		List<IronManSentryEntity> squad = squad(owner, by, from);
		long now = owner.level().getGameTime();
		for (int i = 0; i < squad.size(); i++) {
			IronManSentryEntity s = squad.get(i);
			Command was = s.command() != null && s.command().by().equals(by) ? s.command() : null;
			Command before = !brief || was == null ? null : was.until() > 0 ? was.before() : was;
			s.setCommand(new Command(Kind.ATTACK, by, target.getUUID(), null, i, brief ? now + BRIEF_TICKS : 0L, before));
		}
		return squad.size();
	}

	/** Where the commander of this suit is: the wearer, or the parked Legion; null = the command is over. */
	public static Entity commander(IronManSentryEntity s, ServerPlayer owner) {
		Command c = s.command();
		if (c.by().equals(owner.getUUID())) {
			return leading(owner) && IronManEnergy.energy(owner, SUIT) > 0f ? owner : null;
		}
		return owner.serverLevel().getEntity(c.by()) instanceof IronManSentryEntity l && !l.isRemoved() && SUIT.equals(l.suitId()) && l.isOwner(owner) && l.powered()
				&& !l.asleep() && l.phase() == IronManSentryEntity.PHASE_IDLE ? l : null;
	}

	/** Where suit {@code slot} stands in a line across the way from {@code from} to {@code at}: middle, left, right. */
	private static Vec3 line(ServerPlayer p, Vec3 from, Vec3 at, int slot) {
		Vec3 d = at.subtract(from).multiply(1, 0, 1);
		d = d.lengthSqr() < 1.0e-4 ? EraOneMk1Moves.flatLook(p) : d.normalize();
		double side = slot == 0 ? 0 : slot == 1 ? 2.0 : -2.0;
		return at.add(-d.z * side, 0, d.x * side);
	}

	/** Where suit {@code slot} fights {@code t} from: seven blocks off it on the commander's side, the three fanned out. */
	public static Vec3 standoff(Entity chief, LivingEntity t, int slot) {
		Vec3 d = chief.position().subtract(t.position()).multiply(1, 0, 1);
		d = d.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : d.normalize();
		return t.position().add(d.yRot((float) Math.toRadians(slot == 0 ? 0 : slot == 1 ? 40 : -40)).scale(7.0));
	}

	/** The place behind their commander a regrouped suit keeps. */
	public static Vec3 formation(ServerPlayer p, int slot) {
		Vec3 f = EraOneMk1Moves.flatLook(p);
		double side = slot == 0 ? 0 : slot == 1 ? 2.4 : -2.4;
		return p.position().add(f.scale(slot == 0 ? -3.2 : -1.8)).add(-f.z * side, 0, f.x * side);
	}

	// ================================================================== G

	private static boolean blow(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, BLOW_REACH);
		if (t == null || !HeroTargets.canHarm(p, t)) {
			noTarget(p);
			return false;
		}
		EraOneMk34Access.hit(p, t, BLOW_DAMAGE);
		EraOneMk34Access.shove(t, p.position(), 1.1, 0.25);
		Vec3 c = EraOneMk34Access.centre(t);
		ServerLevel level = p.serverLevel();
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 24, 0.3, 0.4, 0.3, 0.5);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_HARPOON, 10);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 1.2f, 0.7f);
		if (t.isAlive() && !spared(p, t)) {
			int n = attack(p, p.getUUID(), p.position(), t, true);
			if (n > 0) {
				EraThreeMarks.show(p, List.of(t), 60, false);
				say(p, ChatFormatting.AQUA, "attack", n, t.getDisplayName());
			}
		}
		return true;
	}

	private static boolean houseParty(ServerPlayer p) {
		LivingEntity aimed = EraOneMk34Access.target(p, PARTY_RANGE);
		Vec3 at = aimed != null ? EraOneMk34Access.centre(aimed) : EraOneMk34Access.aimPoint(p, PARTY_RANGE);
		List<UUID> suits = new ArrayList<>();
		for (IronManSentryEntity s : squad(p, p.getUUID(), p.position())) {
			if (clear(s, at)) {
				suits.add(s.getUUID());
				s.aimAt(at);
				Vec3 c = s.getEyePosition();
				p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y - 0.4, c.z, 16, 0.4, 0.4, 0.4, 0.1);
			}
		}
		EraOneMk34Access.ring(p.serverLevel(), at, PARTY_RADIUS, ParticleTypes.ELECTRIC_SPARK, 40);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_SONAR, PARTY_CHARGE_TICKS + 10);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 1.2f, 0.7f);
		say(p, ChatFormatting.GOLD, "party", suits.size());
		EraOneMk34Access.later(p, PARTY_CHARGE_TICKS, w -> partyFires(w, at, suits));
		return true;
	}

	/** Nothing solid between the suit and the spot. */
	private static boolean clear(IronManSentryEntity s, Vec3 at) {
		Vec3 eye = s.getEyePosition();
		HitResult r = s.level().clip(new ClipContext(eye, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, s));
		return r.getType() == HitResult.Type.MISS || r.getLocation().distanceTo(at) < 1.5;
	}

	private static void partyFires(ServerPlayer p, Vec3 at, List<UUID> suits) {
		if (!leading(p)) {
			return;
		}
		ServerLevel level = p.serverLevel();
		Vec3 from = EraOneMk34Access.chest(p), dir = at.subtract(from);
		if (dir.lengthSqr() > 0.01) {
			BeamClash.report(p, from, dir.normalize(), dir.length(), 2f, 0xFFE7A0);
		}
		EraOneMk34Access.broadcastBeam(p, from, at, EraTwoMk8Moves.BEAM_UNIBEAM);
		int n = 0;
		for (UUID id : suits) {
			if (level.getEntity(id) instanceof IronManSentryEntity s && joins(s)) {
				Vec3 c = s.position().add(0, 1.3, 0);
				EraOneMk34Access.broadcastBeam(p, c, at, EraTwoMk8Moves.BEAM_UNIBEAM);
				s.partyShot(p, at);
				n++;
			}
		}
		// everyone's fire lands as one hit
		for (LivingEntity e : EraOneMk34Access.around(p, at, PARTY_RADIUS)) {
			EraOneMk34Access.hit(p, e, PARTY_DAMAGE + PARTY_PER_SUIT * n);
			EraOneMk34Access.shove(e, at, 0.8, 0.35);
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.ring(level, at, PARTY_RADIUS, ParticleTypes.FLAME, 48);
		EraOneMk34Access.cloud(level, at, ParticleTypes.END_ROD, 40, 1.2, 0.25);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.4f, 0.6f);
		EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE, 1.4f, 0.9f);
	}

	// ================================================================== X

	private static boolean dash(ServerPlayer p) {
		EraThreeDash.start(p, SUIT, DASH_BLOCKS, DASH_SPEED, IronManAbilityFx.MK5_DASH, (w, a, b, dir, hit) -> {
			ServerLevel level = w.serverLevel();
			for (LivingEntity e : EraOneMk34Access.along(w, a.add(0, 1, 0), b.add(dir).add(0, 1, 0), DASH_WIDTH)) {
				if (hit.add(e.getId())) {
					EraOneMk34Access.hit(w, e, DASH_DAMAGE);
					EraOneMk34Access.shove(e, a, 0.7, 0.25);
				}
			}
			Vec3 side = EraOneMk34Access.rightOf(w, dir).scale(0.35);
			for (int i = 0; i < 4; i++) { // repulsor fire off both palms, left hanging on the path
				Vec3 at = a.add(b.subtract(a).scale(i / 4.0)).add(0, 0.9, 0);
				for (int s = -1; s <= 1; s += 2) {
					Vec3 q = at.add(side.scale(s));
					level.sendParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0.03, 0.03, 0.03, 0.01);
					level.sendParticles(ParticleTypes.FLAME, q.x, q.y, q.z, 2, 0.08, 0.08, 0.08, 0.02);
				}
			}
		}, null);
		EraOneMk34Access.sound(p, IronManSounds.FLIGHT_BURST, 1.0f, 1.1f);
		return true;
	}

	/** The suit to swap with: the one looked at (within a narrow cone), else the nearest. */
	private static IronManSentryEntity tradeWith(ServerPlayer p) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle().normalize();
		IronManSentryEntity seen = null, near = null;
		double best = Math.cos(Math.toRadians(8));
		for (IronManSentryEntity s : own(p, s -> s.modeSentry() && s.phase() == IronManSentryEntity.PHASE_IDLE && !s.busy() && !s.isOpen() && !s.crated()
				&& s.distanceTo(p) <= TRADE_RANGE)) {
			double dot = s.position().add(0, 1, 0).subtract(eye).normalize().dot(look);
			if (dot > best) {
				best = dot;
				seen = s;
			}
			if (near == null || s.distanceToSqr(p) < near.distanceToSqr(p)) {
				near = s;
			}
		}
		return seen != null ? seen : near;
	}

	private static boolean tradePlaces(ServerPlayer p) {
		IronManSentryEntity s = tradeWith(p);
		if (s == null) {
			say(p, ChatFormatting.GOLD, "no_suits");
			return false;
		}
		Vec3 mine = p.position(), its = EraOneMk5Moves.fit(p, s.position());
		if (its == null) {
			say(p, ChatFormatting.GOLD, "no_room");
			return false;
		}
		for (Vec3 at : List.of(mine, its)) {
			p.serverLevel().sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 24, 0.3, 0.6, 0.3, 0.08);
			p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 24, 0.3, 0.6, 0.3, 0.2);
			EraOneMk34Access.soundAt(p.serverLevel(), at, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.9f, 1.1f);
		}
		s.tradeTo(mine);
		p.stopRiding();
		EraOneMk5Moves.slip(p, its, p.getYRot(), p.getXRot());
		return true;
	}

	// ================================================================== C: Order

	/** The squad gets the order, those still on their racks too, and (v0.18.11, user) racked suits fill it up to three. False when there is nobody. */
	private static boolean send(ServerPlayer p, List<IronManSentryEntity> squad, IntFunction<Command> order, String key, Object... args) {
		boolean[] used = new boolean[SQUAD];
		for (IronManSentryEntity s : squad) {
			Command c = s.command();
			int slot = c != null && c.by().equals(p.getUUID()) && c.slot() < SQUAD && !used[c.slot()] ? c.slot() : 0;
			while (slot < SQUAD - 1 && used[slot]) {
				slot++;
			}
			used[slot] = true;
			s.setCommand(order.apply(slot));
		}
		LegionCalls.retask(p, order);
		int waiting = LegionCalls.waiting(p), coming = waiting + LegionCalls.fill(p, SQUAD - squad.size() - waiting, order);
		if (squad.isEmpty() && coming == 0) {
			say(p, ChatFormatting.GOLD, "no_suits");
			return false;
		}
		Object[] all = new Object[args.length + 1];
		all[0] = squad.size() + coming;
		System.arraycopy(args, 0, all, 1, args.length);
		net.minecraft.network.chat.MutableComponent line = Component.translatable("message.projecthero.ironman.e3mk15." + key, all);
		if (coming > 0) {
			line.append(" ").append(Component.translatable("message.projecthero.ironman.e3mk15.called", coming));
		}
		p.displayClientMessage(line.withStyle(ChatFormatting.AQUA), true);
		return true;
	}

	/** What a tap of C looking up does now, for the tap and for the HUD alike. {@code n}: to how many suits. */
	private record Next(LegionCalls.Up up, int n) {
	}

	/** v0.18.11 (user: "Yes, C looking up"): fewer than three and more to be had = call them in; else gather; all gathered = dismissed. */
	private static Next next(ServerPlayer p, List<IronManSentryEntity> squad) {
		int waiting = LegionCalls.waiting(p), have = squad.size() + waiting;
		int more = have >= SQUAD ? 0 : Math.min(SQUAD - have, LegionCalls.ready(p).size() + LegionCalls.stored(p).size());
		if (more > 0) {
			return new Next(LegionCalls.Up.CALL, more);
		}
		if (have == 0) {
			return new Next(LegionCalls.Up.NONE, 0);
		}
		boolean together = squad.stream().allMatch(s -> s.command() != null && s.command().by().equals(p.getUUID()) && s.command().kind() == Kind.REGROUP);
		return new Next(together ? LegionCalls.Up.DISMISS : LegionCalls.Up.REGROUP, have);
	}

	/** Villagers, traders, village golems and anybody's pets: the squad is never sent at them, unless they are after its owner. */
	private static boolean spared(ServerPlayer p, LivingEntity e) {
		return (e instanceof net.minecraft.world.entity.npc.AbstractVillager || e instanceof net.minecraft.world.entity.animal.IronGolem || HeroTargets.ownerOf(e) != null)
				&& !HeroTargets.isHostile(p, e);
	}

	/** Who the squad is sent at: what you aim at; with somebody it spares in the way, the enemy nearest your aim instead. */
	private static LivingEntity orderTarget(ServerPlayer p) {
		LivingEntity t = EraOneMk34Access.target(p, ORDER_RANGE);
		if (t == null || HeroTargets.canHarm(p, t) && !spared(p, t)) {
			return t;
		}
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		return EraOneMk34Access.cone(p, eye, look, ORDER_RANGE, 12).stream().filter(e -> HeroTargets.isHostile(p, e) && p.hasLineOfSight(e))
				.max(java.util.Comparator.comparingDouble(e -> EraOneMk34Access.centre(e).subtract(eye).normalize().dot(look))).orElse(null);
	}

	private static boolean order(ServerPlayer p) {
		List<IronManSentryEntity> squad = squad(p, p.getUUID(), p.position());
		LivingEntity t = orderTarget(p);
		if (t != null) {
			UUID id = t.getUUID();
			if (!send(p, squad, i -> new Command(Kind.ATTACK, p.getUUID(), id, null, i, 0L, null), "attack", t.getDisplayName())) {
				return false;
			}
			EraThreeMarks.show(p, List.of(t), 80, false);
		} else if (p.getXRot() <= ORDER_UP_PITCH) {
			Next next = next(p, squad);
			if (next.up() == LegionCalls.Up.DISMISS) {
				int n = next.n();
				LegionCalls.retask(p, null);
				for (IronManSentryEntity s : squad) {
					s.setCommand(null);
				}
				say(p, ChatFormatting.AQUA, "stand_down", n);
			} else if (!send(p, squad, i -> new Command(Kind.REGROUP, p.getUUID(), null, null, i, 0L, null), "regroup")) {
				return false;
			}
		} else {
			Vec3 eye = p.getEyePosition();
			BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(ORDER_RANGE)), ClipContext.Block.COLLIDER,
					ClipContext.Fluid.NONE, p));
			if (hit.getType() == HitResult.Type.MISS) {
				say(p, ChatFormatting.GOLD, "order_where");
				return false;
			}
			Vec3 at = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.4));
			Vec3 from = p.position();
			if (!send(p, squad, i -> {
				Vec3 spot = EraOneMk34Access.groundAt(p, line(p, from, at, i).add(0, 0.5, 0));
				if (Math.abs(spot.y - at.y) > 4) {
					spot = EraOneMk34Access.groundAt(p, at); // off a ledge or into a wall: all on the spot itself
				}
				EraOneMk34Access.ring(p.serverLevel(), spot.add(0, 0.1, 0), 0.7, ParticleTypes.END_ROD, 14);
				return new Command(Kind.HOLD, p.getUUID(), null, spot, i, 0L, null);
			}, "hold")) {
				return false;
			}
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK5_SCAN, IronManAbilityFx.MK5_SCAN_TICKS);
		p.playNotifySound(IronManSounds.SCAN_CHIRP, net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 1.0f);
		return true;
	}

	// ================================================================== the Command Link's upkeep

	static void serverTick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			tickPlayer(p);
		}
	}

	private static void tickPlayer(ServerPlayer p) {
		if (!EraThreeCommon.wearing(p, SUIT) || !leading(p)) {
			LegionCalls.forget(p.getUUID());
			if (p.tickCount % 10 == 0) {
				LegionCalls.roster(p, List.of(), LegionCalls.Up.NONE, 0);
			}
			if (!EraThreeCommon.wearing(p, SUIT)) {
				return;
			}
		}
		LegionCalls.tick(p);
		if (p.tickCount % 10 != 0) {
			return;
		}
		List<IronManSentryEntity> led = commanded(p, p.getUUID());
		Next next = next(p, squad(p, p.getUUID(), p.position()));
		LegionCalls.roster(p, led, next.up(), next.n());
		int n = led.size();
		EraThreeCommon.flag(p, SUIT, 6, n > 0 ? (long) n : null);
		if (n > 0 && p.tickCount % 20 == 0) {
			IronManEraOne.payAmount(p, IronManSuits.byId(SUIT), COMMAND_COST * n);
			if (IronManEnergy.energy(p, SUIT) <= 0f) { // each suit sees its commander go dark and heads back by itself
				say(p, ChatFormatting.RED, "link_lost");
			}
		}
	}

	public static int waitingForTests(ServerPlayer p) {
		return LegionCalls.waiting(p);
	}

	/** Gametests: mock players are not on the server's list. */
	public static void tickForTests(ServerPlayer p) {
		tickPlayer(p);
	}

	// ================================================================== Sentry Mode: the field commander

	/** A parked Legion with something to fight sends up to three parked suits near it at the same target; what they cost it, once a second. */
	public static float sentryCommand(IronManSentryEntity legion, ServerPlayer owner, LivingEntity target) {
		if (target != null && legion.tickCount % 10 == 0) {
			boolean fresh = false;
			for (IronManSentryEntity s : squad(owner, legion.getUUID(), legion.position())) {
				Command c = s.command();
				fresh |= c == null || !target.getUUID().equals(c.target()) || c.until() - legion.level().getGameTime() < 40;
			}
			if (fresh) {
				attack(owner, legion.getUUID(), legion.position(), target, true);
			}
		}
		return legion.tickCount % 20 == 0 ? COMMAND_COST * commanded(owner, legion.getUUID()).size() : 0f;
	}
}
