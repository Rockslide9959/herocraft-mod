package com.projecthero.mod.ironman.hulkbuster2;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2: the server's side of its suit-up and suit-down ({@link HulkbusterBuild}).
 *
 * <p>Going on, all four pieces are worn from the first tick and coming off they stay worn until the last one, so a log-out, a death or a
 * trip to another dimension half-way through always leaves the armour in one place: on the player. Meanwhile the pilot keeps their own
 * size, stands still (or hovers) and can't use the suit; being in danger makes it hurry.
 */
public final class HulkbusterAssembly {
	public static final String SUIT = EraThree.HULKBUSTER;
	/** The room the shut suit needs. */
	public static final double WIDTH = 1.2, HEIGHT = 3.65;
	private static final double DANGER_RANGE = 24.0;
	private static final int DANGER_MEMORY_TICKS = 100;
	/** The clip's record stays this long after its end, so every client can hold the last picture until the suit's size arrives. */
	private static final int LINGER_TICKS = 10;
	static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	/** One running build: where it happens. Numbers and keys only. */
	private static final class Run {
		final ResourceKey<Level> dimension;
		final Vec3 at;
		long doneAt = -1L;
		/** We let them hover (vanilla kicks a floating player); taken back at the end. */
		boolean lentFlight;
		/** Coming off for its Uplink: at the end the pieces go up to orbit, not into the inventory. */
		boolean toOrbit;
		/** v0.18.11 Extremis: or on to this platform. */
		BlockPos home;

		Run(ResourceKey<Level> dimension, Vec3 at) {
			this.dimension = dimension;
			this.at = at;
		}
	}

	private static final Map<UUID, Run> RUNS = new java.util.concurrent.ConcurrentHashMap<>(); // a disconnect can be told on the network thread

	private HulkbusterAssembly() {
	}

	public static void initialize() {
		net.minecraft.Util.backgroundExecutor().execute(HulkbusterClip::get); // read before anybody needs it, off the game's own thread
		ServerTickEvents.END_SERVER_TICK.register(HulkbusterAssembly::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> RUNS.remove(handler.getPlayer().getUUID()));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof ServerPlayer p) {
				hurry(p);
			}
		});
	}

	public static void clearSessionState() {
		RUNS.clear();
	}

	/** Gametests: only this player's (the tests run side by side, and {@link #clearSessionState} would end the others' suit-ups). */
	public static void forgetForTests(ServerPlayer p) {
		RUNS.remove(p.getUUID());
	}

	/** Is the suit still going on or coming off? (Not the short linger after it.) */
	public static boolean running(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		return r != null && r.doneAt < 0L;
	}

	// ------------------------------------------------------------------ room

	/** The nearest spot (within a block) the shut suit fits in with its feet on the player's level, or null. */
	public static Vec3 room(ServerPlayer p) {
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		Vec3 best = null;
		double bd = Double.MAX_VALUE;
		for (int i = -4; i <= 4; i++) {
			for (int k = -4; k <= 4; k++) {
				Vec3 q = at.add(i * 0.25, 0, k * 0.25);
				double d = i * i + k * k;
				if (d < bd && d <= 16 && fits(p, level, q) && (d == 0 || !p.onGround() || !level.noCollision(p, box(q).move(0, -0.1, 0)))) {
					bd = d;
					best = q;
				}
			}
		}
		return best;
	}

	private static AABB box(Vec3 at) {
		return new AABB(at.x - WIDTH / 2, at.y + 0.01, at.z - WIDTH / 2, at.x + WIDTH / 2, at.y + HEIGHT, at.z + WIDTH / 2);
	}

	static boolean fits(ServerPlayer p, ServerLevel level, Vec3 at) {
		return level.noCollision(p, box(at));
	}

	/** Does the shut suit fit at {@code at}, whoever is near? */
	public static boolean fitsAt(ServerLevel level, Vec3 at) {
		return level.noCollision(box(at));
	}

	public static float headroomAt(ServerLevel level, Vec3 at) {
		for (int y = 4; y < 24; y++) {
			if (!level.getBlockState(BlockPos.containing(at.x, at.y + y, at.z)).getCollisionShape(level, BlockPos.containing(at.x, at.y + y, at.z)).isEmpty()) {
				return y - (float) (at.y - Math.floor(at.y));
			}
		}
		return 24f;
	}

	/** The ground's height at a spot, near the feet; NaN = a drop. */
	private static double groundUnder(ServerLevel level, Vec3 at) {
		for (int dy = 1; dy >= -1; dy--) {
			BlockPos b = BlockPos.containing(at.x, at.y + dy - 0.01, at.z);
			var shape = level.getBlockState(b).getCollisionShape(level, b);
			if (!shape.isEmpty()) {
				return b.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
			}
		}
		return Double.NaN;
	}

	/**
	 * Which way the pilot faces: their own way, or the nearest one with level, open ground behind them where the suit is built. NaN =
	 * no such way (a narrow ledge, stairs all round): it is built hovering instead.
	 */
	private static float facing(ServerPlayer p, ServerLevel level, Vec3 at) {
		double z0 = HulkbusterClip.get().behind * HulkbusterClip.UNIT;
		float levelOnly = Float.NaN;
		for (int i = 0; i < 24; i++) {
			float yaw = p.getYRot() + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 15f;
			Vec3 back = Vec3.directionFromRotation(0f, yaw).scale(-z0);
			Vec3 side = Vec3.directionFromRotation(0f, yaw + 90f).scale(0.35);
			Vec3 q = at.add(back);
			boolean flat = true;
			for (int s = -1; s <= 1 && flat; s += 2) {
				double g = groundUnder(level, q.add(side.scale(s)));
				flat = Math.abs(g - at.y) < 0.13; // NaN fails too
			}
			if (!flat) {
				continue;
			}
			if (fits(p, level, q)) {
				return yaw;
			}
			if (Float.isNaN(levelOnly)) {
				levelOnly = yaw;
			}
		}
		return levelOnly;
	}

	// ------------------------------------------------------------------ starting

	/** Tell the player the shut suit doesn't fit here. */
	public static void noRoom(ServerPlayer p) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.hulkbuster_2.no_room").withStyle(ChatFormatting.RED), true);
	}

	/** All four pieces are on the player (just now): build them round the pilot. False = no room, they are simply worn. */
	public static boolean startUp(ServerPlayer p) {
		Vec3 at = room(p);
		if (at == null) {
			return false;
		}
		start(p, HulkbusterBuild.UP, at);
		p.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		p.displayClientMessage(Component.empty(), true); // "online" is said when it is
		if (inDanger(p)) {
			hurry(p);
		}
		return true;
	}

	/** Take the worn suit off (the caller has checked there is somewhere to put it). */
	public static void startDown(ServerPlayer p) {
		start(p, HulkbusterBuild.DOWN, p.position());
		if (inDanger(p)) {
			hurry(p);
		}
	}

	/** Take the worn suit off, the same way, and send it up to orbit at the end (its Uplink). Cut short, it simply stays worn. */
	static void startDownToOrbit(ServerPlayer p) {
		startDown(p);
		RUNS.get(p.getUUID()).toOrbit = true;
	}

	/** v0.18.11 Extremis: take it off, and its pieces go on to the platform at {@code dock}. Cut short, it simply stays worn. */
	public static void startDownHome(ServerPlayer p, BlockPos dock) {
		startDown(p);
		RUNS.get(p.getUUID()).home = dock;
	}

	private static void start(ServerPlayer p, int kind, Vec3 at) {
		ServerLevel level = p.serverLevel();
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		}
		double ground = groundUnder(level, at);
		boolean onGround = !p.isInWater() && (p.onGround() || at.y - ground < 0.6 && at.y >= ground - 0.01);
		float yaw = onGround ? facing(p, level, at) : Float.NaN;
		boolean air = Float.isNaN(yaw);
		if (air) {
			yaw = p.getYRot();
		} else if (!p.onGround()) {
			at = new Vec3(at.x, ground, at.z);
		}
		if (at.distanceToSqr(p.position()) > 1.0e-4) {
			p.teleportTo(at.x, at.y, at.z);
		}
		p.setDeltaMovement(Vec3.ZERO);
		p.hurtMarked = true;
		p.resetFallDistance();
		p.stopUsingItem();
		RUNS.put(p.getUUID(), new Run(level.dimension(), at));
		p.setAttached(ModAttachments.HULKBUSTER_2_BUILD, new HulkbusterBuild(kind, level.getGameTime(), 0L, yaw, air, headroomAt(level, at)));
	}

	/** Somebody is after this player: a hit in the last seconds, or a mob that has picked them. */
	private static boolean inDanger(ServerPlayer p) {
		if (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < DANGER_MEMORY_TICKS) {
			return true;
		}
		return !p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(DANGER_RANGE), m -> m.isAlive() && m.getTarget() == p).isEmpty();
	}

	/** Danger: whatever is running hurries up. */
	public static void hurry(ServerPlayer p) {
		if (running(p)) {
			p.setAttached(ModAttachments.HULKBUSTER_2_BUILD, HulkbusterBuild.of(p).rushed(p.level().getGameTime()));
		}
	}

	// ------------------------------------------------------------------ running

	private static void serverTick(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, Run>> it = RUNS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Run> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null || !tick(p, e.getValue())) {
				it.remove();
				if (p != null) {
					giveBackFlight(p, e.getValue());
					p.removeAttached(ModAttachments.HULKBUSTER_2_BUILD);
				}
			}
		}
	}

	/** Gametests: mock players are not on the server's list, so the test ticks its own. */
	public static void tickForTests(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		if (r != null && !tick(p, r)) {
			RUNS.remove(p.getUUID());
			p.removeAttached(ModAttachments.HULKBUSTER_2_BUILD);
		}
	}

	private static void giveBackFlight(ServerPlayer p, Run r) {
		if (r.lentFlight) {
			r.lentFlight = false;
			if (!p.getAbilities().instabuild && !p.isSpectator() && !IronManFlight.isFlying(p)) {
				p.getAbilities().mayfly = false;
			}
		}
	}

	private static boolean tick(ServerPlayer p, Run r) {
		HulkbusterBuild b = HulkbusterBuild.of(p);
		if (!b.active() || !p.isAlive() || p.isSpectator() || !r.dimension.equals(p.level().dimension())) {
			return false;
		}
		long now = p.level().getGameTime();
		if (r.doneAt >= 0L) {
			return now - r.doneAt < LINGER_TICKS;
		}
		if (!IronManArmor.wearingFullSuit(p, SUIT)) {
			return false; // a piece was taken off by something else: what is left is simply worn
		}
		double off = p.position().distanceTo(r.at);
		if (off > 4.0) {
			return false; // carried off (a pearl, a command): the suit just closes / stays on
		}
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		p.setSprinting(false);
		if (off > 0.35) {
			p.connection.teleport(r.at.x, r.at.y, r.at.z, p.getYRot(), p.getXRot());
		}
		if (b.air()) {
			// held up by the thrusters: vanilla must not take the hovering pilot for a cheater
			if (!p.getAbilities().mayfly) {
				p.getAbilities().mayfly = true;
				r.lentFlight = true;
			}
		}
		if (now % 10 == 0 && b.rush() == 0L && inDanger(p)) {
			hurry(p);
			b = HulkbusterBuild.of(p);
		}
		if (!b.over(now)) {
			return true;
		}
		r.doneAt = now;
		giveBackFlight(p, r);
		if (b.up()) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.hulkbuster_2.online",
					Component.translatable("projecthero.ironman.suit." + SUIT + ".name")).withStyle(ChatFormatting.AQUA), true);
			if (b.air() && !p.isInWater() && Double.isNaN(groundUnder(p.serverLevel(), p.position()))) {
				IronManFlight.setFlying(p, true);
			}
			return true;
		}
		if (r.toOrbit) {
			HulkbusterUplink.stow(p);
		} else if (r.home != null) {
			com.projecthero.mod.ironman.extremis.EveryMark.heavyHome(p, r.home);
		} else {
			for (EquipmentSlot slot : SLOTS) {
				IronManSuitUpManager.storeWorn(p, SUIT, slot);
			}
		}
		if (!IronManArmor.wearingAnyIronMan(p)) {
			TonyStark.setActiveSuit(p, "");
		}
		com.projecthero.mod.ironman.HulkbusterInnerSuit.tick(p); // back in what they wore under it, the moment it is off
		p.containerMenu.broadcastChanges();
		return true;
	}
}
