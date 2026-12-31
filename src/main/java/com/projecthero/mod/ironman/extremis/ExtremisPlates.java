package com.projecthero.mod.ironman.extremis;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "I really really like this"): the Mk XVI goes on and comes off in 77 pieces. They stream in from where it was kept, whirl
 * round him and shut one by one, the faceplate last; off is the same backwards. The four real pieces are worn from the first tick to the last,
 * so nothing can be lost half-way and the suit takes the hits; what is seen is the client's {@code ExtremisSuitUp}. No sparks and no flash (user).
 */
public final class ExtremisPlates {
	/** Ticks on and off with the virus; without it half as long again. */
	public static final int ON_TICKS = 60, OFF_TICKS = 34;
	public static final float WITHOUT = 1.5f;
	/** How far off the pieces are first and last seen, blocks. */
	public static final double REACH = 9.4;
	/** The clip outlives the armour this long: the empty slots reach the viewers a moment later. */
	private static final int TAIL = 6;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final int NOWHERE = 0, PACK = 1, HOME = 2;

	/** What every viewer is told: {@code dir} 1 on, -1 off, 0 nothing; from or to where, in blocks from his middle; {@code then} = what follows. */
	public record Clip(int dir, long start, int ticks, float x, float y, float z, int then) {
		public static final Clip NONE = new Clip(0, 0L, 1, 0f, 0f, 0f, NOWHERE);
		public static final StreamCodec<RegistryFriendlyByteBuf, Clip> STREAM_CODEC = StreamCodec.of((b, c) -> {
			b.writeByte(c.dir);
			b.writeVarLong(c.start);
			b.writeVarInt(c.ticks);
			b.writeFloat(c.x);
			b.writeFloat(c.y);
			b.writeFloat(c.z);
			b.writeByte(c.then);
		}, b -> new Clip(b.readByte(), b.readVarLong(), b.readVarInt(), b.readFloat(), b.readFloat(), b.readFloat(), b.readByte()));
	}

	/** Not saved: after a log-out he simply wears it. */
	public static final AttachmentType<Clip> CLIP = AttachmentRegistry.create(ProjectHeroMod.id("extremis_plates"),
			b -> b.syncWith(Clip.STREAM_CODEC, AttachmentSyncPredicate.all()));

	private ExtremisPlates() {
	}

	static void initialize() {
	}

	public static Clip clip(Player p) {
		return p.getAttachedOrElse(CLIP, Clip.NONE);
	}

	/** Either side: is it going on or coming off right now? */
	public static boolean running(Player p) {
		Clip c = clip(p);
		return c.dir != 0 && p.level().getGameTime() < c.start + c.ticks;
	}

	private static int ticks(ServerPlayer p, int with) {
		return Extremis.active(p) ? with : Math.round(with * WITHOUT);
	}

	/** Where they come from when it was on him: up to his left and behind. */
	private static Vec3 overTheShoulder(Player p) {
		Vec3 ahead = Vec3.directionFromRotation(0f, p.yBodyRot), left = new Vec3(ahead.z, 0, -ahead.x);
		return left.scale(0.73).add(0, 0.38, 0).subtract(ahead.scale(0.57)).scale(REACH);
	}

	private static void show(ServerPlayer p, int dir, int ticks, Vec3 from, int then) {
		Vec3 v = from == null || from.lengthSqr() < 1 ? overTheShoulder(p) : from.length() > REACH ? from.normalize().scale(REACH) : from;
		p.setAttached(CLIP, new Clip(dir, p.level().getGameTime(), ticks, (float) v.x, (float) v.y, (float) v.z, then));
	}

	/** The whole suit he wears, if it is one that comes in plates (the Mk XVI, and by the virus the Mk I to V); else null. */
	private static String worn(Player p) {
		String id = IronManArmor.wornSuitId(p);
		return id != null && com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.plates(id) && IronManArmor.wearingFullSuit(p, id) ? id : null;
	}

	/** Does {@code suitId} go on and come off {@code p} like this? */
	public static boolean fits(Player p, String suitId) {
		return Extremis.SUIT.equals(suitId) || com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.plates(suitId) && Extremis.active(p);
	}

	/** All four are on him, just now: from {@code from} (blocks from his middle; null = it was on him). */
	public static void on(ServerPlayer p, Vec3 from) {
		if (worn(p) != null) {
			show(p, 1, ticks(p, ON_TICKS), from, NOWHERE);
		}
	}

	/** Off him into his pack. False when it can't. */
	public static boolean intoPack(ServerPlayer p) {
		return off(p, null, PACK);
	}

	/** Off him towards {@code to}; then {@link ExtremisCall#depart}. */
	static boolean home(ServerPlayer p, Vec3 to) {
		return off(p, to, HOME);
	}

	private static boolean off(ServerPlayer p, Vec3 to, int then) {
		String id = worn(p);
		if (id == null || running(p)) {
			return false;
		}
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		}
		com.projecthero.mod.ironman.IronManSuitTicker.shutDownAllSystems(p, com.projecthero.mod.ironman.TonyStark.state(p),
				com.projecthero.mod.ironman.suit.IronManSuits.byId(id));
		show(p, -1, ticks(p, OFF_TICKS), to, then);
		return true;
	}

	/** One tick, from {@link Extremis}. */
	static void tick(ServerPlayer p) {
		Clip c = p.getAttached(CLIP);
		if (c == null) {
			return;
		}
		long left = c.start + c.ticks - p.level().getGameTime();
		boolean worn = p.isAlive() && worn(p) != null;
		if (left <= -TAIL || left > c.ticks || left > 0 && !worn) { // over, or cut short: whatever is worn stays worn
			p.removeAttached(CLIP);
		} else if (left <= 0 && c.dir < 0 && c.then != NOWHERE) {
			p.setAttached(CLIP, new Clip(c.dir, c.start, c.ticks, c.x, c.y, c.z, NOWHERE));
			if (worn && c.then == HOME) {
				ExtremisCall.depart(p, away(p, new Vec3(c.x, c.y, c.z)));
			} else if (worn) {
				stow(p);
			}
		}
	}

	static void stow(ServerPlayer p) {
		String id = IronManArmor.wornSuitId(p);
		for (EquipmentSlot s : SLOTS) {
			if (id != null) {
				IronManSuitUpManager.storeWorn(p, id, s);
			}
		}
		com.projecthero.mod.ironman.TonyStark.setActiveSuit(p, "");
		p.inventoryMenu.broadcastChanges();
	}

	/** Where the last piece has gone: a free place that way, not behind a wall. */
	private static Vec3 away(ServerPlayer p, Vec3 way) {
		Vec3 mid = p.position().add(0, p.getBbHeight() * 0.5, 0);
		HitResult hit = p.level().clip(new ClipContext(mid, mid.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		double far = hit.getType() == HitResult.Type.MISS ? way.length() : hit.getLocation().distanceTo(mid) - 1;
		Vec3 dir = way.normalize();
		for (double d = far; d > 1; d -= 1) {
			Vec3 at = p.position().add(dir.scale(d));
			if (IronManSentryEntity.roomAt(p.serverLevel(), at)) {
				return at;
			}
		}
		return p.position();
	}

	/** A called Mk XVI near enough to come apart and fly onto him from there. */
	public static boolean near(IronManSentryEntity s, ServerPlayer p) {
		return Extremis.SUIT.equals(s.suitId()) && s.distanceTo(p) <= REACH && s.canWrap(p) && (s.distanceTo(p) < 3 || p.hasLineOfSight(s));
	}
}
