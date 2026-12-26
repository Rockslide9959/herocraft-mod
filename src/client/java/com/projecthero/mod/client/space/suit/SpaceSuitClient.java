package com.projecthero.mod.client.space.suit;

import java.util.HashMap;
import java.util.Map;

import com.projecthero.mod.client.FlightPoseHelper;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceGravity;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.filler.OxygenFiller;
import com.projecthero.mod.space.oxygen.SpaceOxygen;
import com.projecthero.mod.space.suit.JetPayload;
import com.projecthero.mod.space.suit.SpaceSuit;
import com.projecthero.mod.spider.SpiderSwing;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Space Suit, client side: flies the wearer's jets, and shows everyone's puffs and sounds.
 *
 * <pre>
 *   weightless (space)    move keys push you the way you look, jump pushes up, sneak brakes to a stop
 *   low gravity           press jump again in the air and hold it to rise, sneak to brake a fall
 * </pre>
 * Any other flight (a power's, creative, an elytra, a web swing) switches the jets off.
 */
public final class SpaceSuitClient {
	private static int sent;
	private static boolean jumpWas, armed, magnetWas;
	private static int breath;
	private static final Map<Integer, JetSound> SOUNDS = new HashMap<>();

	private SpaceSuitClient() {
	}

	public static void initialize() {
		ArmorRenderer.register(new SpaceSuitRenderer(), SpaceItems.SPACE_HELMET, SpaceSuit.CHESTPLATE, SpaceSuit.LEGGINGS, SpaceSuit.BOOTS);
		MenuScreens.register(OxygenFiller.MENU, OxygenFillerScreen::new);
		BlockEntityRenderers.register(OxygenFiller.BLOCK_ENTITY, OxygenFillerRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlock(OxygenFiller.BLOCK, RenderType.cutout());
		ClientTickEvents.START_CLIENT_TICK.register(SpaceSuitClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
			SOUNDS.clear();
			sent = 0;
		});
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || mc.isPaused()) {
			return;
		}
		int thrust = fly(p);
		if (thrust != sent) {
			sent = thrust;
			ClientPlayNetworking.send(new JetPayload(thrust));
		}
		boots(p);
		breathe(mc, p);
		if (SpaceDimensions.isSpaceRelated(mc.level.dimension())) {
			for (AbstractClientPlayer q : mc.level.players()) {
				int t = q == p ? thrust : SpaceSuit.thrust(q);
				if (t != 0) {
					puffs(q, t);
					JetSound s = SOUNDS.get(q.getId());
					if (s == null || s.isStopped()) {
						s = new JetSound(q);
						SOUNDS.put(q.getId(), s);
						mc.getSoundManager().play(s);
					}
					s.heard = 3;
				}
			}
		}
	}

	private static boolean otherFlight(LocalPlayer p) {
		return FlightPoseHelper.airborne(p, 1f) > 0.05f || SpiderSwing.isSwinging(p);
	}

	/** One tick of jets: changes the player's speed and returns what burned. */
	private static int fly(LocalPlayer p) {
		Input in = p.input;
		boolean jump = in.jumping, pressed = jump && !jumpWas;
		jumpWas = jump;
		if (p.onGround() || !jump) {
			armed = false;
		} else if (pressed) {
			armed = true; // a fresh press in the air, so holding jump to bounce along doesn't burn fuel
		}
		if (!SpaceSuit.jetsReady(p) || SpaceSuit.state(p).fuel() <= 0f || otherFlight(p)) {
			return 0;
		}
		Vec3 v = p.getDeltaMovement();
		if (SpaceGravity.zeroG(p)) {
			if (in.shiftKeyDown) {
				if (v.lengthSqr() < 1e-5) {
					return 0;
				}
				p.setDeltaMovement(SpaceSuit.brake(v));
				return SpaceSuit.BRAKE;
			}
			Vec3 dir = SpaceGravity.pushDirection(p.getYRot(), p.getXRot(), new Vec3(in.leftImpulse, 0, in.forwardImpulse), false).add(0, jump ? 1 : 0, 0);
			if (dir.lengthSqr() < 1e-3) {
				return 0;
			}
			p.setDeltaMovement(SpaceSuit.steer(v, dir.normalize()));
			return (in.leftImpulse != 0 || in.forwardImpulse != 0 ? SpaceSuit.MOVE : 0) | (jump ? SpaceSuit.UP : 0);
		}
		if (p.onGround()) {
			return 0;
		}
		double g = p.getGravity();
		if (armed) {
			Vec3 push = SpaceGravity.pushDirection(p.getYRot(), 0, new Vec3(in.leftImpulse, 0, in.forwardImpulse), false);
			if (push.lengthSqr() > 1e-3 && v.horizontalDistance() < 0.32) {
				v = v.add(push.normalize().scale(0.01));
			}
			p.setDeltaMovement(v.x, SpaceSuit.lift(v.y, g), v.z);
			return SpaceSuit.UP;
		}
		if (in.shiftKeyDown && v.y < -SpaceSuit.SINK) {
			p.setDeltaMovement(v.x, SpaceSuit.sink(v.y, g), v.z);
			return SpaceSuit.BRAKE;
		}
		return 0;
	}

	/** The boots' clunk when they catch. */
	private static void boots(LocalPlayer p) {
		boolean on = p.onGround() && SpaceSuit.magnetised(p);
		if (on && !magnetWas) {
			p.playSound(SpaceSuit.CLAMP, 0.5f, 1f);
		}
		magnetWas = on;
	}

	/** A gasp inside the helmet now and then in the last minute of air. v0.18.2 (user: the constant breathing sounded generated): silent otherwise. */
	private static void breathe(Minecraft mc, LocalPlayer p) {
		if (--breath > 0 || !SpaceSuit.full(p) || p.isCreative()) {
			return;
		}
		SpaceOxygen.Air a = SpaceOxygen.get(p);
		if (a.supplyKind() != SpaceOxygen.Supply.SPACE_SUIT || a.tank() >= 20 * 60) {
			breath = 20;
			return;
		}
		breath = 90;
		p.playSound(SpaceSuit.BREATH, 0.4f, 1f);
	}

	/** White gas out of the pack's nozzles, against the push. */
	private static void puffs(AbstractClientPlayer p, int thrust) {
		if (!SpaceSuitRenderer.chestShows(p)) {
			return; // v0.18.11: no pack to see in this form, so no gas out of it
		}
		if (p == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson() && (thrust & SpaceSuit.UP) == 0) {
			return; // they would only drift through the view
		}
		float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
		Vec3 back = new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw)), right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
		boolean brake = (thrust & SpaceSuit.BRAKE) != 0, up = (thrust & SpaceSuit.UP) != 0;
		double top = p.isCrouching() ? 1.0 : 1.2;
		RandomSource r = p.getRandom();
		Vec3 v = p.getDeltaMovement();
		for (int s = -1; s <= 1; s += 2) {
			// the bells under the pack, or the small shoulder thrusters when braking
			Vec3 at = p.position().add(back.scale(0.3)).add(right.scale(s * (brake ? 0.36 : 0.22))).add(0, brake ? top : top - 0.5, 0);
			Vec3 out = brake ? right.scale(s * 0.16) : up ? new Vec3(0, -0.2, 0).add(right.scale(s * 0.03)) : back.scale(0.16).add(0, -0.1, 0);
			var puff = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.POOF, at.x, at.y, at.z, v.x + out.x + r.nextGaussian() * 0.012, v.y + out.y + r.nextGaussian() * 0.012,
					v.z + out.z + r.nextGaussian() * 0.012);
			if (puff != null) {
				puff.scale(0.35f).setLifetime(5 + r.nextInt(5)); // a thin jet of gas, not a cloud over the wearer
			}
		}
	}

	/** The jets' hiss, riding on the wearer while they burn. */
	private static final class JetSound extends AbstractTickableSoundInstance {
		private final AbstractClientPlayer player;
		private int heard = 3;

		JetSound(AbstractClientPlayer player) {
			super(SpaceSuit.JET, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
			this.player = player;
			looping = true;
			delay = 0;
			volume = 0.01f;
			tick();
		}

		@Override
		public void tick() {
			if (player.isRemoved() || heard <= 0 && volume <= 0.02f) {
				stop();
				return;
			}
			x = player.getX();
			y = player.getY() + 1;
			z = player.getZ();
			volume = Mth.clamp(volume + (heard-- > 0 ? 0.08f : -0.07f), 0.01f, 0.35f);
		}
	}
}
