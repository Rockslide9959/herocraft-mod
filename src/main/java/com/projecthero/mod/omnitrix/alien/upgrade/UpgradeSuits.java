package com.projecthero.mod.omnitrix.alien.upgrade;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.flight.FlightSpeeds;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.era1.ArmourySpec;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.PetBody;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.omnitrix.Omnitrix;
import com.projecthero.mod.omnitrix.OmnitrixSounds;
import com.projecthero.mod.omnitrix.alien.AlienKit;
import com.projecthero.mod.omnitrix.alien.jetray.RecalKitMath;
import com.projecthero.mod.omnitrix.alien.upgrade.UpgradeKit.MergeKind;
import com.projecthero.mod.omnitrix.data.OmnitrixState;
import com.projecthero.mod.squad.Squads;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "Let upgrade upgrade the Iron Man armour please"): Upgrade and the Iron Man suits, two ways.
 *
 * <p><b>Worn</b> ({@link MergeKind#SUIT}, {@link MergeKind#PET_SUIT}): he pours into the suit another player (or a pet) has on and rides
 * inside it, his eyes at its eyes. The suit runs overclocked (harder hits, faster flight, slow repair and charging) and he works a shoulder
 * blaster, a repair pulse and an EMP. Squad mates let him in at once, anybody else is asked.
 *
 * <p><b>Empty</b> ({@link MergeKind#STANDING}): he climbs into a standing suit and pilots it. The entity itself stays in the world, carried
 * along where he is and hidden ({@link #pilot}), so a crash or a lost merge can never lose it, and the moment its owner calls it, it goes.
 *
 * <p>Both run on one Charge that empties in {@link #RUN_TICKS} and fills again in {@link #REFILL_TICKS}. Who is in what is read from the
 * synced merge timers, so both sides agree.
 */
public final class UpgradeSuits {
	/** A full Charge lasts this long merged, and takes this long to come back. */
	public static final int RUN_TICKS = 90 * 20, REFILL_TICKS = 60 * 20;
	public static final float FULL = 100f, NEEDED = 20f;
	/** The overclock. */
	public static final float DAMAGE = 1.25f;
	public static final double FLIGHT = 1.25;
	public static final float REPAIR_PER_SECOND = 0.002f, CHARGE_PER_SECOND = 0.01f;
	/** What a pilot takes of a hit: the plates take the rest, and the suit itself is never worn down by it. */
	public static final float PILOT_TAKES = 0.4f;
	public static final double REACH = 6, STAYS_NEAR = 48;
	public static final int ASK_TICKS = 200, REFUSED_TICKS = 600;

	// the moves: inside a worn suit / piloting an empty one
	public static final String BLASTER = "suit_blaster", PULSE = "suit_repair", SUIT_EMP = "suit_emp";
	public static final String REPULSOR = "suit_repulsor", MISSILES = "suit_missiles", UNIBEAM = "suit_unibeam", FLY = "suit_flight";
	public static final float BLASTER_DAMAGE = 10f, EMP_DAMAGE = 40f, PULSE_REPAIR = 0.05f;
	public static final double BLASTER_RANGE = 40, EMP_RADIUS = 8, UNIBEAM_RANGE = 48;
	public static final int BLASTER_COOLDOWN = 20, PULSE_COOLDOWN = 160, EMP_COOLDOWN = 400, MISSILE_COOLDOWN = 120, UNIBEAM_COOLDOWN = 300;
	static final float BLASTER_COST = 2f, PULSE_COST = 15f, EMP_COST = 25f, MISSILE_COST = 8f, UNIBEAM_COST = 15f, REPULSOR_COST = 1f;

	/** The Charge as it was at a moment (thousandths + 1), and that moment. */
	public static final String T_CHARGE = "suit_charge", T_CHARGE_AT = "suit_charge_at";

	/** An empty suit somebody pilots: the thing itself, whose it is and where it stood. */
	private record Held(Entity suit, UUID owner, ServerLevel level, Vec3 home, float yaw) {
	}

	private record Ask(UUID upgrade, int entity, MergeKind kind, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, long until) {
	}

	/** A suit on its way back to where it stood, as soon as that chunk is there. */
	private record Return(Entity suit, ServerLevel level, Vec3 home, float yaw, long until) {
	}

	private static final Map<UUID, Held> HELD = new ConcurrentHashMap<>();
	private static final Map<UUID, Ask> ASKS = new ConcurrentHashMap<>();
	private static final List<Return> RETURNS = new ArrayList<>();
	/** Whoever has just handed a suit back -> its owner, for {@link #SPARED_TICKS}. */
	private static final Map<UUID, Spared> SPARED = new ConcurrentHashMap<>();
	private static final int SPARED_TICKS = 100;

	private record Spared(UUID owner, long until) {
	}

	private UpgradeSuits() {
	}

	public static void clearSessionState() {
		HELD.clear();
		ASKS.clear();
		RETURNS.clear();
		SPARED.clear();
	}

	/** A suit is on guard again the moment he is out, and may shoot past him: its fire (its owner's, to the game) leaves him alone for 5 s. */
	static boolean spares(LivingEntity hurt, net.minecraft.world.damagesource.DamageSource source) {
		Spared s = SPARED.isEmpty() ? null : SPARED.get(hurt.getUUID());
		if (s == null) {
			return false;
		}
		if (hurt.getServer() == null || hurt.getServer().overworld().getGameTime() >= s.until()) {
			SPARED.remove(hurt.getUUID(), s);
			return false;
		}
		return source.getEntity() != null && s.owner().equals(source.getEntity() instanceof IronManSentryEntity suit ? suit.ownerId() : source.getEntity().getUUID());
	}

	// ---------------------------------------------------------------- both sides

	/** What {@code p} is merged into as Upgrade, or null. */
	@Nullable
	public static MergeKind kindOf(@Nullable Player p) {
		if (p == null || !Omnitrix.hasPower(p)) {
			return null;
		}
		OmnitrixState s = Omnitrix.state(p);
		if (!UpgradeKit.ID.equals(s.active)) {
			return null;
		}
		long k = s.readyAt(UpgradeKit.ID + "." + UpgradeKit.T_MERGE_KIND);
		return k <= 0 || k > MergeKind.values().length ? null : MergeKind.values()[(int) k - 1];
	}

	public static boolean suitKind(@Nullable MergeKind k) {
		return k == MergeKind.SUIT || k == MergeKind.PET_SUIT || k == MergeKind.STANDING;
	}

	/** Is {@code e} an Upgrade inside a suit somebody else (or a pet) is wearing? */
	public static boolean inside(@Nullable Entity e) {
		if (!(e instanceof Player p)) {
			return false;
		}
		MergeKind k = kindOf(p);
		return k == MergeKind.SUIT || k == MergeKind.PET_SUIT;
	}

	public static boolean piloting(@Nullable Entity e) {
		return e instanceof Player p && kindOf(p) == MergeKind.STANDING;
	}

	private static long timer(Player p, String name) {
		return Omnitrix.state(p).readyAt(UpgradeKit.ID + "." + name);
	}

	/** The Upgrade inside {@code host}'s suit, or null. */
	@Nullable
	public static Player upgradeIn(@Nullable Entity host) {
		if (host == null || !host.isVehicle()) {
			return null;
		}
		for (Entity e : host.getPassengers()) {
			if (inside(e) && timer((Player) e, UpgradeKit.T_MERGE_ENT) == host.getId() + 1L) {
				return (Player) e;
			}
		}
		return null;
	}

	/** Whoever pilots this empty suit, or null. */
	@Nullable
	public static Player pilot(Entity suit) {
		for (Player p : suit.level().players()) {
			if (piloting(p) && timer(p, UpgradeKit.T_MERGE_ENT) == suit.getId() + 1L) {
				return p;
			}
		}
		return null;
	}

	/** Server: is this suit only being carried along by its pilot right now? Never once its owner has called it. */
	public static boolean holds(IronManSentryEntity suit) {
		return suit.phase() == IronManSentryEntity.PHASE_IDLE && pilot(suit) != null;
	}

	/** The suit {@code p} pilots, or null. */
	@Nullable
	public static String pilotSuit(Player p) {
		return piloting(p) ? suitAt(timer(p, UpgradeKit.T_MERGE_VARIANT)) : null;
	}

	/** When the merge began (game time). */
	public static long since(Player upgrade) {
		return timer(upgrade, UpgradeKit.T_MERGE_AT);
	}

	private static long variant(String suitId) {
		long i = 1;
		for (IronManSuit s : IronManSuits.all()) {
			if (s.id().equals(suitId)) {
				return i;
			}
			i++;
		}
		return 0;
	}

	@Nullable
	private static String suitAt(long variant) {
		long i = 1;
		for (IronManSuit s : IronManSuits.all()) {
			if (i++ == variant) {
				return s.id();
			}
		}
		return null;
	}

	/** A pilot flies as his suit does. */
	@Nullable
	public static FlightSpeeds pilotFlight(Player p) {
		String suit = pilotSuit(p);
		return suit == null ? null : FlightSpeeds.ironMan(suit);
	}

	/** How much harder {@code host}'s suit hits (1 without him). */
	public static float damage(Player host) {
		return upgradeIn(host) == null ? 1f : DAMAGE;
	}

	/** How much faster it flies. */
	public static double flight(Player host) {
		return upgradeIn(host) == null ? 1.0 : FLIGHT;
	}

	/** The Charge left, 0..100. */
	public static float charge(Player p) {
		long v = timer(p, T_CHARGE);
		if (v <= 0) {
			return FULL;
		}
		float dt = Math.max(0L, p.level().getGameTime() - timer(p, T_CHARGE_AT));
		float now = (v - 1) / 1000f + (suitKind(kindOf(p)) ? -dt * FULL / RUN_TICKS : dt * FULL / REFILL_TICKS);
		return Math.max(0f, Math.min(FULL, now));
	}

	/** Seats him with his eyes at the eyes of whoever wears the suit; null = not his seat. */
	@Nullable
	static Vec3 seat(Entity vehicle, Entity passenger) {
		if (!inside(passenger)) {
			return null;
		}
		return new Vec3(0.0, vehicle.getEyeHeight() - passenger.getEyeHeight() + passenger.getVehicleAttachmentPoint(vehicle).y, 0.0);
	}

	/** Particles for everybody but {@code p}: he is in the middle of them, and they would cover his view. */
	static void burst(ServerPlayer p, net.minecraft.core.particles.ParticleOptions what, Vec3 at, int count, double wide, double high, double speed) {
		ServerLevel l = (ServerLevel) p.level();
		for (ServerPlayer o : l.players()) {
			if (o != p) {
				l.sendParticles(o, what, false, at.x, at.y, at.z, count, wide, high, wide, speed);
			}
		}
	}

	// ---------------------------------------------------------------- going in

	private static void tell(@Nullable ServerPlayer p, ChatFormatting colour, String key, Object... args) {
		if (p != null) {
			p.displayClientMessage(Component.translatable("message.projecthero.omnitrix.upgrade." + key, args).withStyle(colour), true);
		}
	}

	private static Component suitName(String suitId) {
		IronManSuit s = IronManSuits.byId(suitId);
		return s == null ? Component.literal(suitId) : Component.translatable(s.nameKey());
	}

	private static Component yes() {
		return Component.keybind("key.swapOffhand");
	}

	private static Component no() {
		return Component.translatable("message.projecthero.omnitrix.upgrade.keys", Component.keybind("key.sneak"), Component.keybind("key.swapOffhand"));
	}

	/** The suit worn by {@code e}, or null: a player's own armour, or a suit sent to a pet. */
	@Nullable
	private static String wornBy(Entity e) {
		if (e instanceof ServerPlayer host) {
			String id = IronManArmor.wornSuitId(host);
			return id != null && IronManArmor.hasChestplate(host, id) && IronManEnergy.integrity(host, id) > 0f ? id : null;
		}
		IronManSentryEntity on = e instanceof LivingEntity pet ? SentryLend.onPet(pet) : null;
		return on == null || on.stepKind() != IronManSentryEntity.STEP_PET ? null : on.suitId();
	}

	@Nullable
	private static MergeKind kindFor(Entity e) {
		if (e instanceof IronManSentryEntity || e instanceof StandingSuitEntity) {
			return MergeKind.STANDING;
		}
		return wornBy(e) == null ? null : e instanceof ServerPlayer ? MergeKind.SUIT : MergeKind.PET_SUIT;
	}

	@Nullable
	private static UUID ownerOf(Entity e) {
		if (e instanceof IronManSentryEntity s) {
			return s.ownerId();
		}
		if (e instanceof StandingSuitEntity s) {
			return s.ownerId();
		}
		IronManSentryEntity on = e instanceof LivingEntity pet && !(e instanceof Player) ? SentryLend.onPet(pet) : null;
		return on != null ? on.ownerId() : e.getUUID();
	}

	private static String suitOf(Entity e) {
		return e instanceof IronManSentryEntity s ? s.suitId() : e instanceof StandingSuitEntity s ? s.suitId() : wornBy(e);
	}

	/** The suit he looks at within {@link #REACH}, worn or empty; null = none (a wall in between hides it). */
	@Nullable
	static Entity lookedAt(ServerPlayer p) {
		Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(REACH));
		HitResult wall = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		end = wall.getLocation();
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end, new AABB(eye, end).inflate(1.0),
				e -> e != p && e.isAlive() && e.isPickable() && !e.isSpectator() && kindFor(e) != null, REACH * REACH);
		return hit == null ? null : hit.getEntity();
	}

	/** Why he can't go in right now (a message key), or null. */
	@Nullable
	private static String refusal(ServerPlayer p, Entity e, MergeKind kind) {
		if (charge(p) < NEEDED) {
			return "suit_no_charge";
		}
		if (kind == MergeKind.STANDING) {
			IronManSuit suit = IronManSuits.byId(suitOf(e));
			if (suit == null || com.projecthero.mod.ironman.HulkbusterInnerSuit.outer(suit.id())) {
				return "suit_too_big";
			}
			if (pilot(e) != null) {
				return "suit_taken";
			}
			if (e instanceof IronManSentryEntity s) {
				if (s.wrecked() || s.fallen() || s.integrity() <= 0f || s.pieceCount() < 4) {
					return "suit_broken";
				}
				return s.phase() != IronManSentryEntity.PHASE_IDLE || s.busy() || s.isOpen() || s.crated() || s.lending() || s.away() || s.isVehicle() ? "suit_busy" : null;
			}
			StandingSuitEntity s = (StandingSuitEntity) e;
			return s.integrity() <= 0f ? "suit_broken" : s.entering() || s.handedOver() || s.isVehicle() ? "suit_busy" : null;
		}
		if (kind == MergeKind.PET_SUIT && PetBody.of(e) != null && PetBody.of(e).onBack()) {
			return "suit_mount";
		}
		return e.isVehicle() || UpgradeKit.ALLY_HOSTS.containsKey(e.getUUID()) || e.getVehicle() == p ? "suit_taken" : null;
	}

	/** C: true if he was looking at an Iron Man suit (whatever came of it). */
	static boolean tryMerge(UpgradeKit kit, ServerPlayer p, boolean announce) {
		Entity e = lookedAt(p);
		if (e == null) {
			return false;
		}
		MergeKind kind = kindFor(e);
		String why = refusal(p, e, kind);
		if (why != null) {
			if (announce) {
				tell(p, ChatFormatting.GRAY, why);
			}
			return true;
		}
		UUID ownerId = ownerOf(e);
		ServerPlayer owner = ownerId == null ? null : p.getServer().getPlayerList().getPlayer(ownerId);
		if (p.getUUID().equals(ownerId) || UpgradeKit.allyOf(p, owner)) {
			start(kit, p, e, kind);
			return true;
		}
		if (owner == null) {
			tell(p, ChatFormatting.GRAY, "suit_owner_away");
			return true;
		}
		if (!kit.ready(p, UpgradeKit.MERGE)) {
			kit.use(p, UpgradeKit.MERGE); // says how long
			return true;
		}
		long now = p.level().getGameTime();
		Ask open = ASKS.get(ownerId);
		if (open != null) {
			tell(p, ChatFormatting.GRAY, "suit_asked", owner.getDisplayName());
			return true;
		}
		Ask ask = new Ask(p.getUUID(), e.getId(), kind, p.level().dimension(), now + ASK_TICKS);
		ASKS.put(ownerId, ask);
		tell(p, ChatFormatting.GREEN, "suit_asked", owner.getDisplayName());
		prompt(owner, p, ask, now);
		owner.playNotifySound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.6f);
		return true;
	}

	private static void prompt(ServerPlayer owner, ServerPlayer up, Ask ask, long now) {
		tell(owner, ChatFormatting.GREEN, ask.kind() == MergeKind.SUIT ? "suit_ask" : ask.kind() == MergeKind.PET_SUIT ? "suit_ask_pet" : "suit_ask_standing",
				up.getDisplayName(), yes(), no(), (ask.until() - now + 19) / 20);
	}

	/** Goes in (everything has been asked and checked but the cooldown). */
	static boolean start(UpgradeKit kit, ServerPlayer p, Entity e, MergeKind kind) {
		String suit = suitOf(e);
		if (suit == null || UpgradeKit.merge(p) != null || !kit.use(p, UpgradeKit.MERGE)) {
			return false;
		}
		float charge = charge(p);
		if (p.isPassenger()) {
			p.stopRiding();
		}
		UUID ownerId = ownerOf(e);
		if (kind == MergeKind.STANDING) {
			HELD.put(p.getUUID(), new Held(e, ownerId, (ServerLevel) e.level(), e.position(), e.getYRot()));
			p.teleportTo((ServerLevel) e.level(), e.getX(), e.getY(), e.getZ(), e.getYRot(), 0f);
		} else {
			if (!p.startRiding(e, true)) {
				kit.cooldown(p, UpgradeKit.MERGE, 20);
				return false;
			}
			UpgradeKit.ALLY_HOSTS.put(e.getUUID(), p.getUUID());
		}
		kit.begin(p, new UpgradeKit.Merge(kind, p.level().dimension(), e.getId(), null, kind == MergeKind.STANDING ? null : e.getUUID()),
				e.position().add(0, e.getBbHeight() * 0.6, 0), variant(suit));
		saveCharge(kit, p, charge);
		if (kind != MergeKind.STANDING) {
			e.positionRider(p); // his seat is known only now that the merge is: no tick on top of the suit first
		}
		if (kind == MergeKind.STANDING) {
			RecalKitMath.wings(p, false, 0.05f);
		}
		ServerPlayer owner = ownerId == null || ownerId.equals(p.getUUID()) ? null : p.getServer().getPlayerList().getPlayer(ownerId);
		tell(owner, ChatFormatting.GREEN, kind == MergeKind.SUIT ? "suit_on" : kind == MergeKind.PET_SUIT ? "suit_on_pet" : "suit_on_standing", p.getDisplayName(), no());
		return true;
	}

	// ---------------------------------------------------------------- the owner's say: the swap-hands key

	/** The swap-hands key, before the game swaps anything. True = it answered Upgrade, and no hands are swapped. */
	public static boolean swapKey(ServerPlayer owner) {
		boolean shift = owner.isShiftKeyDown();
		Ask ask = ASKS.remove(owner.getUUID());
		UpgradeKit kit = (UpgradeKit) com.projecthero.mod.omnitrix.alien.Aliens.kit(UpgradeKit.ID);
		if (ask != null) {
			ServerPlayer p = owner.getServer().getPlayerList().getPlayer(ask.upgrade());
			if (p == null) {
				return true;
			}
			if (shift) {
				kit.cooldown(p, UpgradeKit.MERGE, REFUSED_TICKS);
				tell(p, ChatFormatting.RED, "suit_refused", owner.getDisplayName());
				tell(owner, ChatFormatting.GRAY, "suit_refused_self");
				return true;
			}
			Entity e = valid(ask, p, owner);
			String why = e == null ? "suit_gone" : refusal(p, e, ask.kind());
			if (why == null) {
				start(kit, p, e, ask.kind());
			} else {
				tell(p, ChatFormatting.GRAY, why);
				tell(owner, ChatFormatting.GRAY, "suit_gone");
			}
			return true;
		}
		if (!shift) {
			return false;
		}
		boolean any = false;
		for (ServerPlayer p : List.copyOf(owner.getServer().getPlayerList().getPlayers())) {
			UpgradeKit.Merge m = p == owner ? null : UpgradeKit.merge(p);
			if (m == null || !suitKind(m.kind())) {
				continue;
			}
			Held h = HELD.get(p.getUUID());
			UUID whose = m.kind() == MergeKind.STANDING ? h == null ? null : h.owner() : p.getVehicle() == null ? null : ownerOf(p.getVehicle());
			if (owner.getUUID().equals(whose)) {
				kit.endMerge(p, true);
				kit.cooldown(p, UpgradeKit.MERGE, REFUSED_TICKS);
				tell(p, ChatFormatting.RED, "suit_ended", owner.getDisplayName());
				tell(owner, ChatFormatting.GRAY, "suit_ended_self", p.getDisplayName());
				any = true;
			}
		}
		return any;
	}

	/** The suit that was asked for, if he is still there, still Upgrade and still beside it. */
	@Nullable
	private static Entity valid(Ask ask, ServerPlayer p, ServerPlayer owner) {
		if (!(AlienKit.activeKit(p) instanceof UpgradeKit) || UpgradeKit.merge(p) != null || !p.isAlive() || p.level().dimension() != ask.dim()) {
			return null;
		}
		Entity e = ((ServerLevel) p.level()).getEntity(ask.entity());
		return e == null || !e.isAlive() || kindFor(e) != ask.kind() || !owner.getUUID().equals(ownerOf(e)) || e.distanceToSqr(p) > 100 ? null : e;
	}

	/** Every server tick: the questions still open, the suits on their way back. */
	static void serverTick(MinecraftServer server) {
		for (Map.Entry<UUID, Ask> en : ASKS.entrySet()) {
			Ask ask = en.getValue();
			ServerPlayer owner = server.getPlayerList().getPlayer(en.getKey()), p = server.getPlayerList().getPlayer(ask.upgrade());
			long now = server.overworld().getGameTime();
			if (owner == null || p == null || valid(ask, p, owner) == null || now >= ask.until()) {
				ASKS.remove(en.getKey(), ask);
				if (now >= ask.until() && p != null) {
					tell(p, ChatFormatting.GRAY, "suit_no_answer");
				}
			} else if (now % 20 == 0) {
				prompt(owner, p, ask, now);
			}
		}
		for (Iterator<Return> it = RETURNS.iterator(); it.hasNext();) {
			Return r = it.next();
			if (r.suit().isRemoved() || r.level().getGameTime() > r.until() || home(r)) {
				it.remove();
			}
		}
	}

	private static boolean home(Return r) {
		if (r.suit() instanceof IronManSentryEntity s && s.phase() != IronManSentryEntity.PHASE_IDLE) {
			return true; // its owner has it
		}
		BlockPos at = BlockPos.containing(r.home());
		SentryLend.ticket(r.level(), at);
		SentryLend.ticket(r.level(), r.suit().blockPosition());
		if (!r.level().hasChunk(at.getX() >> 4, at.getZ() >> 4) || !r.level().areEntitiesLoaded(ChunkPos.asLong(at))) {
			return false;
		}
		put(r.suit(), r.level(), r.home(), r.yaw());
		return true;
	}

	private static void put(Entity suit, ServerLevel level, Vec3 at, float yaw) {
		suit.moveTo(at.x, at.y, at.z, yaw, 0f);
		suit.setDeltaMovement(Vec3.ZERO);
		suit.resetFallDistance();
		if (suit instanceof IronManSentryEntity s) {
			s.recordPosition(level);
		}
	}

	// ---------------------------------------------------------------- while he is in it

	private static void saveCharge(UpgradeKit kit, ServerPlayer p, float charge) {
		kit.putTimers(p, T_CHARGE, (long) (Math.max(0f, charge) * 1000f) + 1L, T_CHARGE_AT, p.level().getGameTime());
	}

	/** Pays for a move; false (and says so) if there isn't enough. */
	private static boolean spend(UpgradeKit kit, ServerPlayer p, String move, float cost, int cooldown) {
		if (!kit.ready(p, move)) {
			kit.use(p, move); // says how long
			return false;
		}
		float c = charge(p);
		if (c < cost) {
			tell(p, ChatFormatting.GRAY, "suit_low");
			return false;
		}
		saveCharge(kit, p, c - cost);
		kit.cooldown(p, move, cooldown);
		return true;
	}

	/** One tick of the merge; false = it is over. */
	static boolean tick(UpgradeKit kit, ServerPlayer p, UpgradeKit.Merge m, ServerLevel l, long now) {
		if (charge(p) <= 0f) {
			tell(p, ChatFormatting.GRAY, "suit_out");
			return false;
		}
		p.resetFallDistance();
		if (m.kind() == MergeKind.STANDING) {
			Held h = HELD.get(p.getUUID());
			if (h == null || h.suit().isRemoved() || h.suit().level() != l || ownerTook(h)) {
				if (h != null) {
					tell(p, ChatFormatting.GRAY, "suit_called");
				}
				return false;
			}
			h.suit().moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0f);
			h.suit().setDeltaMovement(Vec3.ZERO);
			h.suit().resetFallDistance();
			return true;
		}
		Entity host = p.getVehicle();
		if (host == null || host.getId() != m.entityId() || !host.isAlive() || !suitIs(host, timer(p, UpgradeKit.T_MERGE_VARIANT))) {
			return false;
		}
		if (now % 20 == 0) {
			repair(host, REPAIR_PER_SECOND);
			if (host instanceof ServerPlayer w) {
				String id = IronManArmor.wornSuitId(w);
				IronManEnergy.addEnergy(w, id, IronManEnergy.capacity(w, id) * CHARGE_PER_SECOND);
			} else if (host instanceof LivingEntity pet) {
				pet.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 0, false, false));
				pet.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0, false, false));
			}
		}
		return true;
	}

	private static boolean suitIs(Entity host, long variant) {
		String id = wornBy(host);
		return id != null && variant(id) == variant;
	}

	private static boolean ownerTook(Held h) {
		if (h.suit() instanceof IronManSentryEntity s) {
			return s.phase() != IronManSentryEntity.PHASE_IDLE || s.isOpen();
		}
		return h.suit() instanceof StandingSuitEntity s && (s.entering() || s.handedOver());
	}

	/** No suit repairs in a Hulkbuster (the user's rule), so none from him either. */
	private static boolean mendable(Entity host) {
		return !(host instanceof Player w && com.projecthero.mod.ironman.HulkbusterInnerSuit.wearingOuter(w));
	}

	private static void repair(Entity host, float share) {
		if (!mendable(host)) {
			return;
		}
		if (host instanceof ServerPlayer w) {
			String id = IronManArmor.wornSuitId(w);
			float max = IronManEnergy.maxIntegrity(id), cur = IronManEnergy.integrity(w, id);
			if (cur > 0f && cur < max) {
				IronManEnergy.setIntegrity(w, id, Math.min(max, cur + max * share));
			}
			return;
		}
		IronManSentryEntity s = host instanceof LivingEntity pet ? SentryLend.onPet(pet) : null;
		if (s != null && s.integrity() > 0f) {
			s.setIntegrity(s.integrity() + IronManEnergy.maxIntegrity(s.suitId()) * share);
		}
	}

	/** Out of it, however it ended ({@link UpgradeKit#endMerge}); {@code charge} is what was left just before. */
	static void end(UpgradeKit kit, ServerPlayer p, UpgradeKit.Merge m, float charge) {
		saveCharge(kit, p, charge);
		if (m.kind() == MergeKind.STANDING) {
			RecalKitMath.groundWings(p);
			Held h = HELD.remove(p.getUUID());
			if (h != null) {
				leaveStanding(p, h);
			}
		} else {
			UpgradeKit.ALLY_HOSTS.remove(m.ally(), p.getUUID());
			Entity host = p.level() instanceof ServerLevel l ? l.getEntity(m.entityId()) : null;
			if (p.getVehicle() != null && p.getVehicle().getUUID().equals(m.ally())) {
				p.stopRiding();
			}
			if (host != null && p.isAlive() && !p.hasDisconnected() && p.position().distanceToSqr(host.position()) < 25) {
				beside(p, host);
			}
		}
		p.resetFallDistance();
		if (p.isAlive() && !p.onGround()) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false, false));
		}
	}

	/** He steps out next to whoever wears the suit (in front first), not onto their head; with no room round them he stays where he got off. */
	private static void beside(ServerPlayer p, Entity host) {
		ServerLevel l = (ServerLevel) p.level();
		double far = host.getBbWidth() * 0.5 + 0.9;
		for (float turn : new float[] { 0f, 45f, -45f, 90f, -90f, 180f }) {
			Vec3 out = host.position().add(Vec3.directionFromRotation(0f, host.getYRot() + turn).scale(far));
			Vec3 eye = host.position().add(0, 0.9, 0);
			boolean wall = l.clip(new ClipContext(eye, out.add(0, 0.9, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS;
			if (!wall && l.noBlockCollision(p, p.getDimensions(p.getPose()).makeBoundingBox(out).deflate(0.02))) {
				p.teleportTo(out.x, out.y, out.z);
				return;
			}
		}
	}

	private static void leaveStanding(ServerPlayer p, Held h) {
		if (h.owner() != null && !h.owner().equals(p.getUUID())) {
			SPARED.put(p.getUUID(), new Spared(h.owner(), p.getServer().overworld().getGameTime() + SPARED_TICKS));
		}
		if (h.suit().isRemoved() || ownerTook(h)) {
			return;
		}
		ServerPlayer owner = h.owner() == null ? null : p.getServer().getPlayerList().getPlayer(h.owner());
		boolean dome = h.suit() instanceof StandingSuitEntity s && s.hasDome(); // its glass lies in front of where it stood
		Vec3 at = p.level() == h.level() && !dome ? ground(h.level(), p, h.suit()) : null;
		if (at != null && owner != null && owner.level() == h.level() && owner.position().distanceToSqr(at) <= STAYS_NEAR * STAYS_NEAR) {
			put(h.suit(), h.level(), at, p.getYRot());
			Vec3 out = at.add(Vec3.directionFromRotation(0f, p.getYRot()).scale(-1.3));
			if (p.isAlive() && p.position().distanceToSqr(at) < 2.25 && h.level().noCollision(p, p.getBoundingBox().move(out.subtract(p.position())))) {
				p.teleportTo(out.x, out.y, out.z);
			}
			return;
		}
		Return r = new Return(h.suit(), h.level(), h.home(), h.yaw(), h.level().getGameTime() + 600);
		if (!home(r)) {
			RETURNS.add(r);
		}
		if (p.isAlive()) {
			tell(p, ChatFormatting.GRAY, "suit_went_back");
		}
	}

	/** Firm ground under him with room for the suit, or null. */
	@Nullable
	private static Vec3 ground(ServerLevel l, ServerPlayer p, Entity suit) {
		Vec3 from = p.position().add(0, 0.2, 0);
		BlockHitResult hit = l.clip(new ClipContext(from, from.add(0, -STAYS_NEAR, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (hit.getType() != HitResult.Type.BLOCK || hit.isInside()) {
			return null;
		}
		Vec3 at = hit.getLocation();
		return l.getFluidState(BlockPos.containing(at.add(0, 0.1, 0))).is(FluidTags.LAVA) || !l.noCollision(suit, suit.getBoundingBox().move(at.subtract(suit.position())).deflate(0.05))
				? null : at;
	}

	// ---------------------------------------------------------------- the moves

	/** A key while he is in a suit. */
	static void press(UpgradeKit kit, ServerPlayer p, UpgradeKit.Merge m, com.projecthero.mod.hero.AbilitySlot slot) {
		boolean own = m.kind() == MergeKind.STANDING;
		switch (slot) {
			case SLOT_1 -> {
				if (own) {
					repulsor(kit, p);
				} else {
					blaster(kit, p);
				}
			}
			case SLOT_2 -> {
				if (own) {
					missiles(kit, p);
				} else {
					pulse(kit, p);
				}
			}
			case SLOT_3 -> {
				if (own) {
					boolean fly = !p.getAbilities().flying;
					if (fly && p.onGround()) {
						p.setDeltaMovement(p.getDeltaMovement().add(0, 0.5, 0));
						p.hurtMarked = true;
					}
					RecalKitMath.wings(p, fly, 0.05f);
				}
			}
			case SLOT_4 -> {
				if (own) {
					unibeam(kit, p);
				} else {
					emp(kit, p);
				}
			}
			case SLOT_6 -> kit.endMerge(p, true);
			default -> {
			}
		}
	}

	private static ArmourySpec.Spec spec(ServerPlayer p) {
		ArmourySpec.Spec s = ArmourySpec.of(pilotSuit(p));
		return s != null ? s : ArmourySpec.of("mark_1_v2"); // the Mk I has no kit of this sort: it borrows the plainest
	}

	/** Never whoever he is inside, nor their pets and squad. */
	private static boolean spared(ServerPlayer p, LivingEntity e) {
		Entity host = p.getVehicle();
		return e == host || UpgradeTakeover.controlledBy(e, p) || host != null && (Squads.sparesFromHarm(host, e) || Squads.areAllies(host, e)
				|| e instanceof net.minecraft.world.entity.OwnableEntity o && host.getUUID().equals(o.getOwnerUUID()));
	}

	/** R inside a suit: the blaster on its shoulder, aimed by his own look. */
	static boolean blaster(UpgradeKit kit, ServerPlayer p) {
		if (!spend(kit, p, BLASTER, BLASTER_COST, BLASTER_COOLDOWN)) {
			return false;
		}
		Vec3 end = RecalKitMath.beamEnd(p, p.getLookAngle(), BLASTER_RANGE);
		LivingEntity hit = null;
		for (LivingEntity e : RecalKitMath.line(p, p.getLookAngle(), BLASTER_RANGE, 0.3)) {
			if (!spared(p, e)) {
				hit = e;
				end = e.position().add(0, e.getBbHeight() * 0.6, 0);
				break;
			}
		}
		kit.anim(p, UpgradeKit.ANIM_ALLY_BEAM);
		if (hit != null) {
			AlienKit.hurt(p, hit, BLASTER_DAMAGE, false);
		}
		kit.fxTarget(p, end, hit);
		OmnitrixSounds.play((ServerLevel) p.level(), p.position(), UpgradeKit.SND_BEAM, 0.8f, 1.3f);
		return true;
	}

	/** G inside a suit: mends it. */
	static boolean pulse(UpgradeKit kit, ServerPlayer p) {
		if (p.getVehicle() != null && !mendable(p.getVehicle())) {
			tell(p, ChatFormatting.GRAY, "suit_no_mend");
			return false;
		}
		if (p.getVehicle() == null || !spend(kit, p, PULSE, PULSE_COST, PULSE_COOLDOWN)) {
			return false;
		}
		repair(p.getVehicle(), PULSE_REPAIR);
		kit.anim(p, UpgradeKit.ANIM_REPAIR);
		Entity host = p.getVehicle();
		burst(p, UpgradeKit.SPARK, host.position().add(0, host.getBbHeight() * 0.6, 0), 24, 0.35, 0.5, 0.0);
		OmnitrixSounds.play((ServerLevel) p.level(), p.position(), UpgradeKit.SND_TAKEOVER, 0.8f, 1.2f);
		tell(host instanceof ServerPlayer w ? w : null, ChatFormatting.GREEN, "suit_mended", p.getDisplayName());
		return true;
	}

	/** Z inside a suit: an EMP that spares the suit and its own side. */
	static boolean emp(UpgradeKit kit, ServerPlayer p) {
		if (!spend(kit, p, SUIT_EMP, EMP_COST, EMP_COOLDOWN)) {
			return false;
		}
		kit.anim(p, UpgradeKit.ANIM_EMP);
		ServerLevel l = (ServerLevel) p.level();
		Vec3 c = p.position().add(0, 1, 0);
		for (LivingEntity e : AlienKit.around(p, c, EMP_RADIUS)) {
			if (!spared(p, e)) {
				boolean machine = UpgradeKit.machine(e); // (shortOut doubles a machine's)
				kit.shortOut(p, e, 60, machine ? EMP_DAMAGE / 2f : EMP_DAMAGE);
			}
		}
		burst(p, ParticleTypes.ELECTRIC_SPARK, c, 16, 2.5, 1.2, 0.4);
		OmnitrixSounds.play(l, c, UpgradeKit.SND_EMP, 1.2f, 1.0f);
		return true;
	}

	static boolean repulsor(UpgradeKit kit, ServerPlayer p) {
		ArmourySpec.Spec spec = spec(p);
		if (!spend(kit, p, REPULSOR, REPULSOR_COST, Math.max(8, spec.repulsorCooldown()))) {
			return false;
		}
		IronManArmoury.lentBlast(p, spec);
		return true;
	}

	/** G as the suit: three small missiles off its shoulders. */
	static boolean missiles(UpgradeKit kit, ServerPlayer p) {
		if (!spend(kit, p, MISSILES, MISSILE_COST, MISSILE_COOLDOWN)) {
			return false;
		}
		float damage = spec(p).rocket();
		Vec3 aim = RecalKitMath.beamEnd(p, p.getLookAngle(), 64);
		LivingEntity on = RecalKitMath.first(p, p.getLookAngle(), 64, 0.5);
		Vec3 to = on == null ? aim : on.position().add(0, on.getBbHeight() * 0.5, 0);
		for (int i = 0; i < 3; i++) {
			int n = i;
			EraOneMk34Access.later(p, i * 3, q -> {
				if (pilotSuit(q) != null) {
					Vec3 from = EraOneMk34Access.shoulder(q, n);
					EraOneMk34Access.spawn(q, EraOneMk34Access.missile(q, from, to.subtract(from).normalize(), 1.8, damage * 0.6f, damage * 0.3f, 2.2f));
					EraOneMk34Access.sound(q, net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.9f, 0.9f + n * 0.1f);
				}
			});
		}
		return true;
	}

	/** Z as the suit: the chest beam, through everything in line. */
	static boolean unibeam(UpgradeKit kit, ServerPlayer p) {
		if (!spend(kit, p, UNIBEAM, UNIBEAM_COST, UNIBEAM_COOLDOWN)) {
			return false;
		}
		Vec3 from = EraOneMk34Access.chest(p);
		Vec3 dir = RecalKitMath.beamEnd(p, p.getLookAngle(), UNIBEAM_RANGE).subtract(from);
		dir = dir.dot(p.getLookAngle()) < 0.5 ? p.getLookAngle() : dir.normalize();
		EraOneMk34Access.beam(p, from, dir, UNIBEAM_RANGE, 1.0, true, EraOneMk34Access.BEAM_UNIBEAM, spec(p).unibeamDamage(), 0.8);
		EraOneMk34Access.sound(p, net.minecraft.sounds.SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.7f);
		return true;
	}
}
