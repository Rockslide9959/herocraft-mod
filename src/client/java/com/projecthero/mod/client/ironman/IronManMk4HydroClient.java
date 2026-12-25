package com.projecthero.mod.client.ironman;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves;
import com.projecthero.mod.network.IronManActionPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 round 2 (user) Mk IV Hydro, the client side of its underwater flight: "player can double tap left ctrl while sprint flying
 * to boost their flight and fly at 55 blocks per second ... no time limit on the boosted flight and it ends when player stops sprint
 * flying".
 * <ul>
 *   <li>Two presses of the (physical) sprint key within {@link EraOneMk4Moves#WATER_BOOST_DOUBLE_TAP_TICKS} while the Mk IV
 *       sprint-flies underwater send {@link IronManActionPayload.Action#HYDRO_BOOST} (the server re-checks and sets the synced
 *       flag; the speed itself is {@code DirectionalFlight} reading {@link EraOneMk4Moves#waterBoosting}).</li>
 *   <li>The look of the boost for every Mk IV in view: a thick bubble wake off the boots and palms, a ring of bubbles bursting
 *       out as it kicks in; for you an FOV kick ({@link #fovFactor}, read by {@code IronManSpaceBoostFovMixin}).</li>
 * </ul>
 */
public final class IronManMk4HydroClient {
	private static boolean sprintWasDown;
	private static int sinceSprintPress = Integer.MAX_VALUE;
	private static long localBoostStart = -1L;
	private static final java.util.Set<java.util.UUID> BOOSTED = new java.util.HashSet<>();

	private IronManMk4HydroClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(IronManMk4HydroClient::tick);
	}

	/** The local player sprint-flies underwater in the Mk IV (the boost gesture counts only then). */
	private static boolean sprintFlyingUnderwater(LocalPlayer p) {
		return p.isInWater() && p.isSprinting() && p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)
				&& EraOneMk4Moves.SUIT.equals(IronManArmor.wornSuitId(p));
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		ClientLevel level = mc.level;
		if (p == null || level == null) {
			BOOSTED.clear();
			localBoostStart = -1L;
			return;
		}
		// the double tap of the sprint key (the physical key, so toggle-sprint works too)
		if (sinceSprintPress != Integer.MAX_VALUE) {
			sinceSprintPress++;
		}
		boolean down = mc.screen == null && com.projecthero.mod.client.speedforce.SpeedForceSprintKey.physicallyDown(mc);
		boolean pressed = down && !sprintWasDown;
		sprintWasDown = down;
		if (pressed) {
			boolean second = sinceSprintPress <= EraOneMk4Moves.WATER_BOOST_DOUBLE_TAP_TICKS;
			sinceSprintPress = 0;
			if (second && sprintFlyingUnderwater(p) && !EraOneMk4Moves.waterBoosting(p) && ClientPlayNetworking.canSend(IronManActionPayload.TYPE)) {
				ClientPlayNetworking.send(new IronManActionPayload(IronManActionPayload.Action.HYDRO_BOOST));
				sinceSprintPress = Integer.MAX_VALUE;
			}
		}
		// the boost's look, for every Mk IV in view
		for (Player other : level.players()) {
			boolean on = EraOneMk4Moves.waterBoosting(other);
			if (!on) {
				if (BOOSTED.remove(other.getUUID()) && other == p) {
					localBoostStart = -1L;
				}
				continue;
			}
			if (other.distanceToSqr(p) > 96.0 * 96.0 || other.isInvisible()) {
				continue;
			}
			Vec3 look = other.getViewVector(1f);
			Vec3 mid = other.position().add(0, other.getBbHeight() * 0.5, 0);
			if (BOOSTED.add(other.getUUID())) {
				if (other == p) {
					localBoostStart = level.getGameTime();
				}
				burst(level, mid, look);
			}
			wake(level, other, look);
		}
	}

	/** The boost kicking in: a ring of bubbles blown out round the suit, across the line of flight. */
	private static void burst(ClientLevel level, Vec3 c, Vec3 look) {
		Vec3 a = look.cross(new Vec3(0, 1, 0));
		if (a.lengthSqr() < 1.0e-4) {
			a = new Vec3(1, 0, 0);
		}
		a = a.normalize();
		Vec3 b = look.cross(a).normalize();
		for (int i = 0; i < 36; i++) {
			double t = i * Math.PI * 2 / 36;
			Vec3 dir = a.scale(Math.cos(t)).add(b.scale(Math.sin(t)));
			Vec3 at = c.add(dir.scale(0.6));
			Vec3 v = dir.scale(0.45).subtract(look.scale(0.2));
			level.addParticle(ParticleTypes.BUBBLE, at.x, at.y, at.z, v.x, v.y, v.z);
		}
		for (int i = 0; i < 12; i++) {
			level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, c.x, c.y, c.z, -look.x * 0.4, -look.y * 0.4, -look.z * 0.4);
		}
	}

	/** While boosting: a thick bubble wake streaming back off the boots and palms. */
	private static void wake(ClientLevel level, Player p, Vec3 look) {
		// v0.17.7 (user: boost effects must follow the flight pose): the bubbles stream out of the POSED boot soles and palms
		Vec3[] np = new Vec3[4], nd = new Vec3[4];
		int nn = com.projecthero.mod.client.IronManFlightFxClient.posedNozzles(p, 1f, np, nd);
		if (nn >= 2) {
			for (int i = 0; i < 6; i++) {
				int k = i % Math.min(nn, 4);
				if (com.projecthero.mod.client.IronManFlightFxClient.lit(p, k, 1f) <= 0f) {
					continue; // v0.18.11: that boot or gauntlet is still on its way
				}
				Vec3 at = np[k].add(nd[k].scale(0.2 + level.random.nextDouble() * 1.2));
				level.addParticle(ParticleTypes.BUBBLE, at.x, at.y, at.z, nd[k].x * 0.3, nd[k].y * 0.3 + 0.02, nd[k].z * 0.3);
			}
			if (level.getGameTime() % 2 == 0) {
				Vec3 at = np[0].add(np[1]).scale(0.5).add(nd[0].scale(1.5));
				level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, at.x, at.y, at.z, nd[0].x * 0.2, 0.05, nd[0].z * 0.2);
			}
			return;
		}
		Vec3 back = look.scale(-1);
		Vec3 base = p.position();
		double s = p.getScale();
		for (int i = 0; i < 6; i++) {
			double side = (i % 2 == 0 ? 0.25 : -0.25) * s;
			Vec3 right = look.cross(new Vec3(0, 1, 0));
			right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
			double h = (i < 2 ? 0.1 : i < 4 ? 0.9 : 1.3) * s;
			Vec3 at = base.add(0, h, 0).add(right.scale(side)).add(back.scale(0.4 + level.random.nextDouble() * 1.2));
			level.addParticle(ParticleTypes.BUBBLE, at.x, at.y, at.z, back.x * 0.3, back.y * 0.3 + 0.02, back.z * 0.3);
		}
		if (level.getGameTime() % 2 == 0) {
			Vec3 at = base.add(0, 0.8 * s, 0).add(back.scale(1.5));
			level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, at.x, at.y, at.z, back.x * 0.2, 0.05, back.z * 0.2);
		}
	}

	/** The local player's FOV kick while boosting: hard as it kicks in, then a little wide while it runs. */
	public static float fovFactor() {
		Minecraft mc = Minecraft.getInstance();
		if (localBoostStart < 0L || mc.level == null || mc.player == null || !EraOneMk4Moves.waterBoosting(mc.player)) {
			return 1.0f;
		}
		long age = mc.level.getGameTime() - localBoostStart;
		return age < 5 ? 1.15f : 1.07f;
	}
}
