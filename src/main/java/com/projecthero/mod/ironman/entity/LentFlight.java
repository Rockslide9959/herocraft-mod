package com.projecthero.mod.ironman.entity;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.flight.FlightLanding;
import com.projecthero.mod.flight.FlightSpeeds;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "let them fly but only cruise through the air no fast flight"): a squad mate flying the suit they were sent. The ordinary
 * suit flight -- its flag, take-off, pose, jets and landing -- on the lent suit's own reactor, for somebody who may not be Tony at all: which
 * suit it is comes from {@link ModAttachments#LENT_SUIT}, not from what they wear. Never past the suit's cruise speed: no sprint, boost,
 * dash or landing slam, and the server puts back whoever goes faster. Dry, called back or broken in the air it sinks gently to the ground.
 */
public final class LentFlight {
	/** Over the cruise speed by this much is still lag, not speeding... */
	private static final double SLACK = 1.15;
	/** ...and this many ticks' worth may come at once. */
	private static final int BURST_TICKS = 15;
	/** Farther than this in one tick is a teleport (vanilla itself refuses such a step from a client). */
	private static final double TELEPORT = 10.0;
	/** Out of the suit in the air (it could not land them: logged out, another dimension): this long to float down. */
	private static final int SOFT_TICKS = 800;

	private final IronManSentryEntity suit;
	private Vec3 last;
	private double room;
	private boolean landing, saidDry;

	LentFlight(IronManSentryEntity suit) {
		this.suit = suit;
	}

	/** The suit of a squad mate {@code p} is in, or null (both sides). */
	public static String suitId(Player p) {
		String id = p.getAttachedOrElse(ModAttachments.LENT_SUIT, "");
		return id.isEmpty() ? null : id;
	}

	/** Which Iron Man suit {@code p} flies with: the one lent to them, else the boots they wear; null = none (both sides). */
	public static String flownSuit(Player p) {
		String lent = suitId(p);
		return lent != null ? lent : p.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof IronManArmorItem piece ? piece.suitId() : null;
	}

	/** Blocks a second a lent suit cruises at. */
	public static double cruise(IronManSuit suit) {
		double bps = suit == null ? 0.0 : suit.flightCruiseFor(false);
		FlightSpeeds f = suit == null ? null : FlightSpeeds.ironMan(suit.id());
		return bps > 0.0 ? bps : f == null ? 15.0 : f.cruise;
	}

	/** Double-tap jump: true when it was a lent suit's to answer. */
	public static boolean toggle(ServerPlayer p) {
		IronManSentryEntity s = SentryLend.wornBy(p);
		if (s == null || s.lentFlight() == null) {
			return false;
		}
		LentFlight f = s.lentFlight();
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		} else if (f.landing) {
			return true; // it is letting them down
		} else if (s.reactorCharge() <= 1f) {
			SentryLend.say(p, ChatFormatting.RED, "no_energy");
		} else {
			IronManFlight.setFlying(p, true);
		}
		return true;
	}

	boolean landing() {
		return landing;
	}

	/** Called back, or broken, in the air: down first. Over nothing at all they keep flying until there is ground to go to. */
	void land(ServerPlayer p) {
		if (!landing) {
			landing = true;
			SentryLend.say(p, ChatFormatting.GOLD, "landing");
		}
		if (IronManFlight.isFlying(p) && (groundBelow(p) || suit.reactorCharge() <= 0f)) {
			IronManFlight.setFlying(p, false);
		}
		glide(p);
	}

	private static void glide(ServerPlayer p) {
		if (!IronManFlight.isFlying(p) && !p.onGround() && !p.isInWater()) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 10, 0, false, false, false));
		}
	}

	private static boolean groundBelow(ServerPlayer p) {
		return p.level().getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ()) > p.level().getMinBuildHeight();
	}

	/** One tick in the shut suit. */
	void tick(ServerPlayer p) {
		LentArmour.wear(p, suit); // v0.18.11 (user)
		if (IronManFlight.isFlying(p)) {
			IronManSuit def = suit.suit();
			if (p.getAbilities().instabuild || FlightLanding.landed(p, FlightLanding.IRON_MAN)) {
				IronManFlight.setFlying(p, false);
			} else if (!suit.drain(IronManEnergy.ERA_ONE_FLIGHT_PER_SECOND * (EraOneMk7Moves.SUIT.equals(suit.suitId()) ? EraOneMk7Moves.FLIGHT_DRAIN_MULTIPLIER : 1f) / 20f)) {
				IronManFlight.setFlying(p, false);
			} else {
				p.getAbilities().flying = true;
				holdToCruise(p, cruise(def) / 20.0 * SLACK);
			}
		} else {
			last = null;
		}
		boolean dry = suit.reactorCharge() <= 0f;
		if (dry && !saidDry) {
			SentryLend.say(p, ChatFormatting.RED, "no_energy");
		}
		saidDry = dry;
		if (dry || landing) {
			glide(p);
		}
	}

	private void holdToCruise(ServerPlayer p, double most) {
		Vec3 now = p.position();
		if (last == null) {
			last = now;
			room = most * BURST_TICKS;
			return;
		}
		double gone = Math.max(now.subtract(last).horizontalDistance(), Math.abs(now.y - last.y));
		room = Math.min(room + most, most * BURST_TICKS);
		if (gone > TELEPORT) {
			last = now;
		} else if (gone > room) {
			p.connection.teleport(last.x, last.y, last.z, p.getYRot(), p.getXRot());
		} else {
			room -= gone;
			last = now;
		}
	}

	/** Out of it, wherever they are: nothing of the suit stays on them but, in the air, a gentle way down. */
	static void release(ServerPlayer p) {
		if (suitId(p) == null) {
			return;
		}
		p.removeAttached(ModAttachments.LENT_SUIT);
		p.removeAttached(ModAttachments.LENT_BLAST);
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		} else {
			IronManFlight.clearStale(p); // saved in the air by a server that went down
		}
		p.resetFallDistance();
		if (!p.onGround() && !p.isInWater() && !p.getAbilities().instabuild && !p.isSpectator()) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SOFT_TICKS, 0, false, false, false));
			SentryLend.DRIFTING.add(p.getUUID());
		}
	}
}
