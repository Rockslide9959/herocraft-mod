package com.projecthero.mod.client.spider;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.spider.SpiderFlyerTether;
import com.projecthero.mod.spider.SpiderSwing;
import com.projecthero.mod.spider.data.SpiderManState;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the flying player's side of a Spider-Man web line stuck to them ({@link SpiderFlyerTether}). Their client owns their
 * movement, so the two flyer effects run here, the same as the server runs them on a mob:
 * <ul>
 *   <li>20% less ground covered horizontally -- each tick a fifth of the horizontal distance moved is taken back, so elytra,
 *       creative and power flight keep their own speed and steering;</li>
 *   <li>a tug toward Spider-Man while the line is taut past the length it went on at (gentler than on a mob: a feel, not a
 *       hijack -- he does the pulling from his own side as he reels in).</li>
 * </ul>
 * Who holds the line is read from the Spider-Men around: {@link ModAttachments#SPIDER_TETHER_TARGET} naming this player.
 */
public final class SpiderTetheredClient {
	/** The tug on a player: velocity per block past the rope, and its cap (a mob gets 0.03 / 0.12). */
	private static final double TUG_PER_BLOCK = 0.015;
	private static final double TUG_MAX = 0.05;

	private static Vec3 last;

	private SpiderTetheredClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(SpiderTetheredClient::tick);
	}

	/** The Spider-Man whose line is stuck to {@code me}, or null. */
	public static Player holder(LocalPlayer me) {
		for (Player p : me.clientLevel.players()) {
			if (p != me && p.getAttachedOrElse(ModAttachments.SPIDER_TETHER_TARGET, -1) == me.getId() && SpiderSwing.isSwinging(p)) {
				return p;
			}
		}
		return null;
	}

	private static void tick(Minecraft mc) {
		LocalPlayer me = mc.player;
		if (me == null || mc.level == null) {
			last = null;
			return;
		}
		Player spider = holder(me);
		if (spider == null || me.onGround()) {
			last = null;
			return;
		}
		if (last != null) {
			Vec3 moved = me.position().subtract(last);
			double bx = -moved.x * SpiderFlyerTether.SLOW;
			double bz = -moved.z * SpiderFlyerTether.SLOW;
			if (bx * bx + bz * bz > 1.0E-8 && bx * bx + bz * bz < 4.0) {
				me.move(MoverType.SELF, new Vec3(bx, 0.0, bz));
			}
		}
		SpiderManState st = spider.getAttachedOrElse(ModAttachments.SPIDER_MAN_STATE, null);
		if (st != null) {
			Vec3 point = SpiderFlyerTether.bodyPoint(me, 1.0f);
			Vec3 toSpider = spider.getEyePosition().subtract(point);
			double dist = toSpider.length();
			if (dist > st.ropeLength && dist > 1.0E-3) {
				double k = Math.min(TUG_MAX, (dist - st.ropeLength) * TUG_PER_BLOCK) / dist;
				me.setDeltaMovement(me.getDeltaMovement().add(toSpider.scale(k)));
			}
		}
		last = me.position();
	}

	public static void reset() {
		last = null;
	}
}
