package com.projecthero.mod.shazam;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.hero.power.PowerToggles;
import com.projecthero.mod.shazam.data.ShazamState;

import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user: "if player presses N they can choose whether to be regular minecraft player sized or child sized, N toggles between
 * these 2 base form sizes"): the champion's size while he is Billy. Regular is the default; the choice ({@link ShazamState#child}) is
 * saved with the power, through death and relog, and goes when the power does. Shazam himself is always his own size.
 *
 * <p>Child size is a multiplier on {@code Attributes.SCALE}, so the hitbox, eye height and camera follow and it stacks cleanly with
 * anything else that changes size (each clears only its own modifier). Nothing but the size changes.
 *
 * <p>Growing back is checked against the world first ({@link #room}): a child standing against a wall is moved out by a few pixels; N
 * is refused where a grown player can't stand; the word lets him grow lying down under a low ceiling (vanilla's crawl) and is refused
 * only where he wouldn't fit at all.
 */
public final class ShazamSize {
	private static final ResourceLocation CHILD_ID = PowerToggles.id("shazam_child");
	/** How far growing may shift him sideways to clear a wall he is up against (the grown body is about 0.1 wider each side). */
	private static final double[] SHIFTS = { 0.0, 0.06, -0.06, 0.115, -0.115, 0.2, -0.2 };

	private ShazamSize() {
	}

	/** The champion, not transformed, with child size chosen. Client-safe. */
	public static boolean childNow(Player player) {
		ShazamState s = Shazam.peek(player);
		return s != null && s.hasPower && s.child && !s.transformed;
	}

	/** N is his: the champion as Billy, with no mutation picked on the wheel. Client-safe. */
	public static boolean ownsN(Player player) {
		ShazamState s = Shazam.peek(player);
		if (s == null || !s.hasPower || s.transformed) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	/** N: regular size / child size. False if nothing changed. */
	public static boolean toggle(ServerPlayer player) {
		if (!ownsN(player) || !player.isAlive() || player.isSpectator() || player.isSleeping()) {
			return false;
		}
		boolean toChild = !Shazam.state(player).child;
		if (!toChild && room(player, 1.0 / ShazamConfig.CHILD_SCALE, false) == null) {
			Shazam.say(player, "message.projecthero.shazam.no_room_grow", ChatFormatting.RED);
			return false;
		}
		ShazamFx.smoke(player, 0.4f); // a small puff over the change
		ShazamState n = Shazam.state(player).copy();
		n.child = toChild;
		Shazam.save(player, n);
		apply(player);
		Shazam.sound(player, SoundEvents.WIND_CHARGE_BURST.value(), 0.25f, toChild ? 1.5f : 1.1f);
		player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
				toChild ? "message.projecthero.shazam.size_child" : "message.projecthero.shazam.size_regular").withStyle(ChatFormatting.GOLD), true);
		return true;
	}

	/** Can he say the word here: always, unless he is child-sized somewhere a grown body doesn't fit even lying down. */
	static boolean canGrowIntoShazam(ServerPlayer player) {
		return !applied(player) || room(player, shazamRatio(), true) != null;
	}

	private static double shazamRatio() {
		return (1.0 + ShazamConfig.SCALE_BONUS) / ShazamConfig.CHILD_SCALE;
	}

	private static boolean applied(ServerPlayer player) {
		AttributeInstance inst = player.getAttribute(Attributes.SCALE);
		return inst != null && inst.getModifier(CHILD_ID) != null;
	}

	/** Puts the size in line with the state (from {@code Shazam.reconcile}, before his own height bonus goes on). */
	static void apply(ServerPlayer player) {
		if (childNow(player)) {
			if (!applied(player)) {
				PowerToggles.modifier(player, Attributes.SCALE, CHILD_ID, ShazamConfig.CHILD_SCALE - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
				player.refreshDimensions();
			}
			return;
		}
		if (!applied(player)) {
			return;
		}
		double ratio = Shazam.transformed(player) ? shazamRatio() : 1.0 / ShazamConfig.CHILD_SCALE;
		boolean stands = !player.isAlive() || room(player, ratio, false) != null;
		Vec3 spot = player.isAlive() ? room(player, ratio, true) : null;
		PowerToggles.clearModifier(player, Attributes.SCALE, CHILD_ID);
		if (spot != null && spot.distanceToSqr(player.position()) > 1.0e-6) {
			player.teleportTo(spot.x, spot.y, spot.z);
		}
		if (spot != null && !stands) {
			player.setPose(Pose.SWIMMING); // under a low ceiling: lying down at once, as vanilla would next tick
		}
		player.refreshDimensions();
	}

	/**
	 * Where he would stand if his body grew {@code ratio} times: his own spot, or one a few pixels aside; null if there is none.
	 * {@code lying}: a spot where he only fits lying down counts too, if there is no room to stand.
	 */
	private static Vec3 room(ServerPlayer player, double ratio, boolean lying) {
		if (player.isPassenger() || player.noPhysics) {
			return player.position();
		}
		Vec3 spot = spot(player, ratio, Pose.STANDING);
		return spot == null && lying ? spot(player, ratio, Pose.SWIMMING) : spot;
	}

	private static Vec3 spot(ServerPlayer player, double ratio, Pose pose) {
		Vec3 best = null;
		double bestSqr = Double.MAX_VALUE;
		for (double dx : SHIFTS) {
			for (double dz : SHIFTS) {
				double sqr = dx * dx + dz * dz;
				if (sqr >= bestSqr) {
					continue;
				}
				Vec3 at = player.position().add(dx, 0, dz);
				AABB box = player.getDimensions(pose).scale((float) ratio).makeBoundingBox(at).deflate(1.0e-5);
				if (player.level().noCollision(player, box)) {
					best = at;
					bestSqr = sqr;
				}
			}
		}
		return best;
	}
}
