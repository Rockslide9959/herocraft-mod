package com.projecthero.mod.client.shangchi;

import com.projecthero.mod.shangchi.RingConstructs;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.ShangTable;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: how the rings move him, worked out on his own client so it answers at once whatever the server's lag: the swing on a
 * chain, the pull of the hook, the run through the air, the stilts and the platform. The server only says that they are on. From
 * {@code ShangMoveMixin}, in place of vanilla's {@code travel}.
 */
public final class ShangMoveClient {
	private static int last;
	private static double rope, stand = -1, high = ShangTable.STILT_HEIGHT, told = high;
	private static Vec3 speed = Vec3.ZERO;
	private static int ropeTicks;

	private ShangMoveClient() {
	}

	static void clear() {
		last = 0;
		stand = -1;
	}

	/** True: he has been moved, vanilla's own walking and falling is skipped. */
	public static boolean travel(LocalPlayer p, Vec3 input) {
		int kind = 0;
		RingShape sh = null;
		if (ShangChi.hasPower(p) && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying && !p.isSleeping()) {
			RingsState s = Rings.peek(p);
			for (int k : new int[] { RingShape.SWING, RingShape.PULL, RingShape.DRILL, RingShape.STILTS, RingShape.PLATFORM, RingShape.GIANT }) {
				if (s.shape(k) != null && (k != RingShape.GIANT || rides(p, s.shape(k)))) {
					kind = k;
					sh = s.shape(k);
					break;
				}
			}
			if (kind == 0 && ShangChi.stepping(p)) {
				kind = 100;
			}
		}
		if (kind != last) {
			leave(p, last, kind);
			last = kind;
			speed = p.getDeltaMovement();
			ropeTicks = 0;
			rope = 0;
			stand = -1;
			if (kind == RingShape.STILTS) {
				high = told = ShangTable.STILT_HEIGHT;
			}
		}
		if (kind == 0) {
			vault(p);
		} else {
			vault = 0;
		}
		return switch (kind) {
			case RingShape.SWING -> swing(p, sh, input);
			case RingShape.PULL -> pull(p, sh);
			case RingShape.DRILL -> drill(p);
			case RingShape.STILTS -> stilts(p, input);
			case RingShape.PLATFORM -> platform(p, input);
			case RingShape.GIANT -> wheel(p, sh);
			case 100 -> steps(p, input);
			default -> false;
		};
	}

	/** One thing ends and the next begins: the swing lets go with a throw. */
	private static void leave(LocalPlayer p, int was, int now) {
		if (was == RingShape.SWING && now == 0 && !p.onGround()) {
			Vec3 v = p.getDeltaMovement();
			double sp = v.length();
			if (sp > 0.35) {
				Vec3 look = p.getLookAngle();
				Vec3 out = v.scale(1.16).add(look.x * 0.18, Math.max(0.1, 0.24 + look.y * 0.2), look.z * 0.18);
				p.setDeltaMovement(out.length() > 2.5 ? out.normalize().scale(2.5) : out);
				p.playSound(SoundEvents.BREEZE_JUMP, 0.5f, 1.3f);
			}
		} else if (was == RingShape.PULL && now == 0) {
			Vec3 v = p.getDeltaMovement(), f = RingPaths.flat(p);
			double up = ledge(p, f);
			// up over the edge: exactly high enough when there is one within reach
			p.setDeltaMovement(v.x * 0.45 + f.x * 0.16, up > 0 ? rise(up) : Mth.clamp(v.y * 0.4 + 0.42, 0.2, 0.85), v.z * 0.45 + f.z * 0.16);
			vault = up > 0 ? 34 : 0;
			over = f;
		}
	}

	/** Behind the drill, where he looks. */
	private static boolean drill(LocalPlayer p) {
		if (ropeTicks++ < 4) {
			return false; // it is still forming
		}
		Vec3 look = p.getLookAngle();
		go(p, p.getDeltaMovement().lerp(look.scale(ShangTable.DRILL_SPEED), 0.3));
		return true;
	}

	// ---------------------------------------------------------------- right-click: what a ring would fetch

	private static net.minecraft.world.entity.item.ItemEntity fetch;
	private static long fetchAt = -100, sent = -100;

	/** What lies under his crosshair to be fetched, looked for a few times a second; null = nothing. */
	static net.minecraft.world.entity.item.ItemEntity fetchable() {
		var mc = net.minecraft.client.Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.screen != null || !ShangWheelClient.ownsKeys(p) || !ShangChi.ringed(p) || com.projecthero.mod.hero.PowerSuppression.isSuppressed(p)) {
			fetch = null;
			return null;
		}
		long now = p.level().getGameTime();
		if (now - fetchAt > 3 || now < fetchAt) {
			fetchAt = now;
			fetch = com.projecthero.mod.shangchi.ShangMoves.fetchable(p);
		}
		return fetch != null && fetch.isAlive() ? fetch : null;
	}

	/** Right-click did nothing else ({@code ShangFetchMixin}). */
	public static void rightClick() {
		LocalPlayer p = net.minecraft.client.Minecraft.getInstance().player;
		if (p != null && fetchable() != null && Math.abs(p.level().getGameTime() - sent) > 9) {
			sent = p.level().getGameTime();
			net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.projecthero.mod.shangchi.network.ShangActionPayload(com.projecthero.mod.shangchi.network.ShangActionPayload.FETCH));
		}
	}

	private static boolean hooked(RingShape sh) {
		return ropeTicks >= sh.val();
	}

	private static Vec3 middle(LocalPlayer p) {
		return p.position().add(0, p.getBbHeight() * 0.7, 0);
	}

	/** Moves and keeps what is left of the speed after what he ran into. */
	private static void go(LocalPlayer p, Vec3 v) {
		Vec3 was = p.position();
		p.setDeltaMovement(v);
		p.move(MoverType.SELF, v);
		Vec3 real = p.position().subtract(was);
		p.setDeltaMovement(p.horizontalCollision || p.verticalCollision ? new Vec3(Math.abs(real.x - v.x) > 1.0e-4 ? real.x * 0.5 : v.x,
				Math.abs(real.y - v.y) > 1.0e-4 ? 0 : v.y, Math.abs(real.z - v.z) > 1.0e-4 ? real.z * 0.5 : v.z) : v);
		p.resetFallDistance();
		p.calculateEntityAnimation(false);
	}

	private static boolean swing(LocalPlayer p, RingShape sh, Vec3 input) {
		ropeTicks++;
		if (!hooked(sh)) {
			return false; // the hook is still flying: he goes on as he was
		}
		Vec3 at = middle(p), a = sh.a();
		double dist = at.distanceTo(a);
		if (rope <= 0) {
			rope = Math.max(ShangTable.ROPE_MIN, dist);
		}
		// standing on the ground the chain shortens till it lifts him; Space reels in, Sneak lets out
		double low = Math.max(ShangTable.ROPE_MIN, 0);
		if (p.onGround() || ropeTicks < sh.val() + 9) {
			rope = Math.max(low, rope - (p.onGround() ? 0.45 : 0.14));
		}
		if (p.input.jumping) {
			rope = Math.max(low, rope - 0.28);
		} else if (p.input.shiftKeyDown) {
			rope = Math.min(ShangTable.HOOK_RANGE, rope + 0.28);
		}
		Vec3 v = p.getDeltaMovement().add(0, -0.078, 0);
		Vec3 look = RingPaths.flat(p), side = RingPaths.side(look);
		Vec3 up = a.subtract(at).normalize();
		Vec3 push = look.scale(input.z * 0.046).add(side.scale(-input.x * 0.036));
		push = push.subtract(up.scale(push.dot(up)));
		v = v.add(push).scale(0.9945);
		// pumping: with Forward held the way down gives a little more than gravity
		if (input.z > 0 && v.y < 0 && v.dot(look) > 0) {
			v = v.scale(1.012);
		}
		Vec3 next = at.add(v), d = next.subtract(a);
		if (d.length() > rope) {
			Vec3 to = a.add(d.normalize().scale(rope));
			Vec3 taut = to.subtract(at);
			double sp = v.length();
			// taut: the same speed, turned along the arc
			Vec3 along = v.subtract(up.scale(v.dot(up)));
			v = dist > rope + 0.4 ? taut.scale(Math.min(1, 1.1 / Math.max(0.01, taut.length()))) : along.lengthSqr() > 1.0e-6 && taut.lengthSqr() > 1.0e-6
					? taut.normalize().scale(Math.min(taut.length() + 0.05, Math.max(along.length(), sp * 0.985))) : taut;
		}
		if (v.length() > 2.3) {
			v = v.normalize().scale(2.3);
		}
		// kicks off a wall instead of sticking to it
		go(p, v);
		if (p.horizontalCollision && !p.onGround() && ropeTicks % 4 == 0) {
			Vec3 away = middle(p).subtract(a);
			Vec3 back = new Vec3(-v.x, 0, -v.z);
			if (back.lengthSqr() > 0.02) {
				p.setDeltaMovement(p.getDeltaMovement().add(back.normalize().scale(0.16)).add(0, 0.12, 0));
			} else if (away.lengthSqr() > 0) {
				p.setDeltaMovement(p.getDeltaMovement().add(0, 0.1, 0));
			}
		}
		return true;
	}

	private static int vault;
	private static Vec3 over = Vec3.ZERO;

	/** How far above his feet the top of the wall in front of him (up to 2 blocks off) is, with room to stand on it (up to 6 blocks up); 0 = no wall, or no top. */
	private static double ledge(LocalPlayer p, Vec3 f) {
		var level = p.level();
		double far = 0.6;
		while (level.noCollision(p, p.getBoundingBox().move(f.scale(far))) && level.noCollision(p, p.getBoundingBox().move(f.scale(far)).move(0, -0.6, 0))) {
			if ((far += 0.35) > 2.1) {
				return 0;
			}
		}
		for (double y = 0.25; y <= 6.5; y += 0.25) {
			if (!level.noCollision(p, p.getBoundingBox().move(0, y, 0))) {
				return 0; // a ceiling
			}
			if (level.noCollision(p, p.getBoundingBox().move(f.scale(far + 0.1)).move(0, y, 0))) {
				return y;
			}
		}
		return 0;
	}

	/** The speed that carries him {@code up} blocks and a little. */
	private static double rise(double up) {
		return Math.sqrt(0.17 * (up + 0.55)) + 0.06;
	}

	/** On the way over an edge he keeps pressing on to it, until he stands on it. */
	static void vault(LocalPlayer p) {
		if (vault <= 0) {
			return;
		}
		vault--;
		if (vault < 30 && p.onGround()) {
			vault = 0;
			return;
		}
		Vec3 v = p.getDeltaMovement();
		double up = vault > 12 ? ledge(p, over) : 0; // the edge is still above him: he must not run out of speed below it
		p.setDeltaMovement(over.x * 0.22, up > 0.3 ? Math.max(v.y, rise(up)) : v.y, over.z * 0.22);
	}

	private static boolean pull(LocalPlayer p, RingShape sh) {
		ropeTicks++;
		if (!hooked(sh)) {
			return false;
		}
		Vec3 d = sh.a().subtract(p.getEyePosition());
		double dist = d.length(), sp = Math.min(1.75, 0.35 + (ropeTicks - sh.val()) * 0.16);
		Vec3 v = p.getDeltaMovement().lerp(d.normalize().scale(Math.min(sp, dist * 0.6 + 0.1)), 0.45);
		go(p, v);
		if (p.horizontalCollision && d.y > 0.4) { // against the wall he runs up it
			p.setDeltaMovement(p.getDeltaMovement().x, Math.max(p.getDeltaMovement().y, 0.55), p.getDeltaMovement().z);
		}
		return true;
	}

	/** The wheel he let go of (Sneak), or that got away from him. */
	private static long letGo = -1;
	private static Vec3 wheelWas;

	private static boolean rides(LocalPlayer p, RingShape sh) {
		if (sh.at() == letGo || p.level().getGameTime() - sh.at() < 9) {
			return false;
		}
		if (p.input.shiftKeyDown || sh.a().subtract(p.position()).horizontalDistance() > 7 || Math.abs(sh.a().y - p.getY()) > 6) {
			letGo = sh.at();
			return false;
		}
		return true;
	}

	/** The giant energy ring rolls and pulls him along behind it, just over the ground. */
	private static boolean wheel(LocalPlayer p, RingShape sh) {
		if (ropeTicks++ == 0 || wheelWas == null) {
			wheelWas = sh.a();
		}
		Vec3 roll = sh.a().subtract(wheelWas), d = sh.a().subtract(sh.b().multiply(1, 0, 1).normalize().scale(2.9)).subtract(p.position());
		wheelWas = sh.a();
		Vec3 want = new Vec3(d.x * 0.25 + roll.x, 0, d.z * 0.25 + roll.z);
		if (want.length() > 1.1) {
			want = want.normalize().scale(1.1);
		}
		Vec3 v = p.getDeltaMovement();
		double y = Mth.clamp((sh.a().y - RingConstructs.GIANT_RADIUS + 0.08 - p.getY()) * 0.4, -0.7, 0.5);
		go(p, new Vec3(Mth.lerp(0.4, v.x, want.x), y, Mth.lerp(0.4, v.z, want.z)));
		return true;
	}

	private static boolean steps(LocalPlayer p, Vec3 input) {
		ropeTicks++;
		Vec3 look = p.getLookAngle(), f = RingPaths.flat(p);
		double y = ropeTicks < 6 ? Math.max(0.12, p.getDeltaMovement().y * 0.7) : Mth.clamp(look.y * 0.5, -0.4, 0.42) + 0.05 * Math.sin(ropeTicks * Math.PI / 2.5);
		Vec3 want = f.scale(input.z < 0 ? 0.3 : 0.72).add(RingPaths.side(f).scale(-input.x * 0.2));
		Vec3 v = p.getDeltaMovement();
		go(p, new Vec3(Mth.lerp(0.3, v.x, want.x), Mth.lerp(0.4, v.y, y), Mth.lerp(0.3, v.z, want.z)));
		return true;
	}

	private static boolean platform(LocalPlayer p, Vec3 input) {
		Vec3 f = RingPaths.flat(p);
		double sp = p.isSprinting() ? 0.62 : 0.42, up = (p.input.jumping ? 0.34 : 0) - (p.input.shiftKeyDown ? 0.34 : 0);
		if (ropeTicks++ < 6) {
			up = Math.max(up, 0.16); // it lifts him off the ground
		}
		Vec3 want = f.scale(Math.signum(input.z) * sp).add(RingPaths.side(f).scale(-Math.signum(input.x) * sp * 0.8)).add(0, up, 0);
		speed = speed.lerp(want, 0.2);
		go(p, speed.add(0, Math.sin(p.tickCount * 0.11) * 0.006, 0));
		speed = p.getDeltaMovement();
		return true;
	}

	private static boolean stilts(LocalPlayer p, Vec3 input) {
		if (p.input.jumping) {
			high = Math.min(ShangTable.STILT_REACH, high + 0.18);
		} else if (p.input.shiftKeyDown) {
			high = Math.max(ShangTable.STILT_LEAST, high - 0.18);
		}
		if (high != told && (p.tickCount % 2 == 0 || high == ShangTable.STILT_LEAST || high == ShangTable.STILT_REACH)) { // the server counts the rings by it
			told = high;
			net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.projecthero.mod.shangchi.network.ShangActionPayload(
					com.projecthero.mod.shangchi.network.ShangActionPayload.HEIGHT + (int) Math.round(high * 100)));
		}
		Vec3 v = p.getDeltaMovement();
		Vec3 g = RingConstructs.groundUnder(p, p.position().add(0, 0.5, 0), ShangTable.STILT_REACH + 8);
		if (g == null) { // over a chasm: the stacks can't reach, he falls until they do
			stand = -1;
			p.setDeltaMovement(v.x, Math.max(v.y, -1.2), v.z);
			return false;
		}
		// the ground he walks on, slowly followed, so a bush or a fence under him doesn't bump him; what is higher than that is stepped over
		stand = stand < -500 || stand == -1 ? g.y : Math.abs(g.y - stand) > 4 ? Mth.lerp(0.3, stand, g.y) : Mth.lerp(0.10, stand, g.y);
		double need = g.y;
		for (int k = 1; k <= 3; k++) {
			Vec3 q = p.position().add(v.x * k * 4, 0.5, v.z * k * 4);
			Vec3 h = RingConstructs.groundUnder(p, q.add(0, 2.5, 0), 6);
			if (h != null) {
				need = Math.max(need, h.y);
			}
		}
		double to = Math.max(stand + high, need + 0.6);
		// a low ceiling: he bends the stilts, not his neck
		Vec3 head = p.position().add(0, p.getBbHeight(), 0);
		HitResult roof = p.level().clip(new ClipContext(head, head.add(0, Math.max(0.3, to - p.getY() + 0.3), 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (roof.getType() != HitResult.Type.MISS) {
			to = Math.min(to, roof.getLocation().y - p.getBbHeight() - 0.15);
		}
		double dy = Mth.clamp((to - p.getY()) * 0.24, -0.8, 0.55);
		p.setOnGround(true); // he walks, he doesn't fall: vanilla's own steps and speed
		p.moveRelative(p.getSpeed() * 0.75f, input);
		p.setDeltaMovement(p.getDeltaMovement().x, dy, p.getDeltaMovement().z);
		p.resetFallDistance();
		return false;
	}
}
