package com.projecthero.mod.client.space.rocket;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.rocket.RocketEntity;
import com.projecthero.mod.space.rocket.RocketMath;
import com.projecthero.mod.space.rocket.RocketMath.Phase;
import com.projecthero.mod.space.rocket.RocketNet;
import com.projecthero.mod.space.rocket.Rockets;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the rocket on the client: smoke, dust, the engine's roar, the flight HUD, the cockpit window and the parked-rocket marker. */
public final class RocketClient {
	private static final ResourceLocation COCKPIT = ProjectHeroMod.id("textures/gui/rocket_cockpit.png");
	private static List<GlobalPos> parked = List.of();
	private static RocketNet.Info pending;
	private static int pendingFor;
	private static boolean crossing;
	private static boolean jumpHeld;
	/** Ticks since the last phase change seen from a seat (the cut to black between worlds), and how long we have been without our rocket. */
	private static int cut = 100, lost;
	private static Phase lastPhase;

	private RocketClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(Rockets.ROCKET, RocketRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(RocketNet.Info.TYPE, (i, ctx) -> {
			Minecraft mc = ctx.client();
			if (mc.screen instanceof RocketScreen s) {
				s.refresh(i);
			} else if (i.open()) {
				pendingFor = 0;
				pending = i; // this can arrive before we are in our seat
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(RocketNet.Parked.TYPE, (p, ctx) -> parked = p.spots());
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> {
			parked = List.of();
			lastPhase = null;
			lost = 100;
			crossing = false;
			RocketCamera.tick(false);
			RocketCamera.clear();
		}));
		ClientTickEvents.END_CLIENT_TICK.register(RocketClient::tick);
		HudRenderCallback.EVENT.register(RocketClient::hud);
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null || mc.isPaused()) {
			return;
		}
		RocketEntity r = RocketCamera.mine();
		lost = r == null ? lost + 1 : 0;
		crossing = r == null && lost < 60 && lastPhase != null && lastPhase.ordinal() > Phase.COUNTDOWN.ordinal();
		RocketCamera.tick(crossing);
		if (pending != null && (r != null || ++pendingFor > 20)) {
			if (r != null && r.getId() == pending.rocket() && mc.screen == null) {
				mc.setScreen(new RocketScreen(pending));
			}
			pending = null;
		}
		if (r != null) {
			cut = newWorld(r) ? 0 : cut + 1;
			lastPhase = r.phase();
			boolean jump = mc.options.keyJump.isDown() && mc.screen == null;
			if (jump && !jumpHeld) {
				if (r.phase() == Phase.COUNTDOWN) {
					send(r, RocketNet.Action.ABORT, 0);
				} else if (r.skippable()) {
					send(r, RocketNet.Action.SKIP, 0);
				}
			}
			jumpHeld = jump;
		} else if (!crossing) {
			lastPhase = null;
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof RocketEntity k) {
				effects(mc, k);
			}
		}
	}

	/** Just arrived in the next world of the flight, and no tick has noticed yet: a frame can be drawn before that. */
	private static boolean newWorld(RocketEntity r) {
		return r.phase() != lastPhase && lastPhase != null && r.flying() && r.phase() != Phase.ASCENT;
	}

	/** Between two worlds, for a moment out of our seat. */
	static boolean crossing() {
		return crossing;
	}

	static void send(RocketEntity r, int action, int arg) {
		ClientPlayNetworking.send(new RocketNet.Action(r.getId(), action, arg));
	}

	// ---------------------------------------------------------------- smoke, dust, noise

	private static void effects(Minecraft mc, RocketEntity r) {
		float thrust = r.thrust(0);
		if (thrust <= 0) {
			if (r.phase() == Phase.COUNTDOWN && r.phaseTick() > 30) { // cold vapour off the tank while it waits
				RandomSource q = r.getRandom();
				for (int i = 0; i < 2; i++) {
					double a = q.nextDouble() * Math.PI * 2;
					add(mc, ParticleTypes.CLOUD, r.getX() + Math.cos(a) * 1.5, r.getY() + 3 + q.nextDouble(), r.getZ() + Math.sin(a) * 1.5, Math.cos(a) * 0.06, -0.06, Math.sin(a) * 0.06);
				}
			}
			return;
		}
		Engine.ensure(mc, r);
		if (r.phase() == Phase.CRUISE) {
			if (r == RocketCamera.mine() && RocketCamera.outside()) {
				stream(mc, r);
			}
			return;
		}
		RandomSource q = r.getRandom();
		double up = r.getY() - r.ground().y;
		Vec3 ground = r.ground();
		if (up < 22) { // the blast hits the ground and rolls outward
			BlockState under = mc.level.getBlockState(BlockPos.containing(ground.x, ground.y - 0.6, ground.z));
			BlockState top = mc.level.getBlockState(BlockPos.containing(ground.x + 3, ground.y + 0.1, ground.z));
			int dirt = top.is(BlockTags.SNOW) || mc.level.dimension() == SpaceDimensions.ICY_MOON ? 0xF4F8FF : under.isAir() || under.is(Rockets.LAUNCH_PAD) ? 0xB0A89C : under.is(BlockTags.DIRT) ? 0xA58A68 : under.getMapColor(mc.level, BlockPos.containing(ground)).col;
			dirt = (dirt >> 1 & 0x7F7F7F) + (dirt >> 2 & 0x3F3F3F) + 0x383838; // dust is paler than its ground
			float near = (float) (1 - up / 22);
			int n = (int) (14 * thrust * near) + 2;
			for (int i = 0; i < n; i++) {
				double a = q.nextDouble() * Math.PI * 2, c = Math.cos(a), s = Math.sin(a), d = 1.2 + q.nextDouble() * 1.5, v = 0.12 + q.nextDouble() * 0.3 * thrust;
				// white steam and the ground's own dust, rolling out in fat puffs
				RocketPuff.add(mc, i % 5 < 3 ? dirt : i % 5 < 4 ? 0xF2EEE6 : 0xB9B4AE, 1.6f + q.nextFloat() * 1.6f, 45 + q.nextInt(45), ground.x + c * d, ground.y + 0.6 + q.nextDouble() * 0.6, ground.z + s * d, c * v * 2.2,
						0.01 + q.nextDouble() * 0.05, s * v * 2.2);
				if (i % 6 == 0 && !under.isAir()) {
					add(mc, new BlockParticleOption(ParticleTypes.BLOCK, under), ground.x + c * 2.5, ground.y + 0.2, ground.z + s * 2.5, c * 6, 2, s * 6);
				}
			}
			if (up < 4) {
				add(mc, ParticleTypes.LAVA, ground.x + q.nextGaussian(), ground.y + 0.5, ground.z + q.nextGaussian(), 0, 0, 0);
			}
		}
		// the trail: a column of smoke that stays behind
		double step = Math.abs(r.getY() - r.yo);
		int n = r.phase() == Phase.COUNTDOWN ? 1 : r.phase() == Phase.DESCENT ? (int) Mth.clamp(step, 2, 10) : (int) Mth.clamp(step * 2, 4, 22);
		for (int i = 0; i < n && up < 700; i++) {
			double y = r.getY() - (r.phase() == Phase.DESCENT ? -step : step) * q.nextDouble() - 1.5 - q.nextDouble() * 4;
			if (y < ground.y) {
				continue;
			}
			RocketPuff.add(mc, i % 3 == 0 ? 0xC9C4BE : 0xF6F2EA, 1.6f + q.nextFloat() * 1.5f, r.phase() == Phase.DESCENT ? 25 + q.nextInt(20) : 60 + q.nextInt(50), r.getX() + q.nextGaussian() * 0.5, y, r.getZ() + q.nextGaussian() * 0.5, q.nextGaussian() * 0.03,
					r.phase() == Phase.ASCENT ? -0.05 : 0.02, q.nextGaussian() * 0.03);
			if (i % 2 == 0 && (r != RocketCamera.mine() || RocketCamera.outside())) { // never across the cockpit window
				add(mc, ParticleTypes.FLAME, r.getX() + q.nextGaussian() * 0.4, r.getY() - q.nextDouble() * 5, r.getZ() + q.nextGaussian() * 0.4, 0, -0.3, 0);
			}
		}
	}

	/**
	 * v0.18.7: the long cruise needs a sense of speed against stars that never move: specks of dust hang still in a tube ahead of the nose
	 * and the rocket flies through them, so they stream past every shot.
	 */
	private static void stream(Minecraft mc, RocketEntity r) {
		RandomSource q = r.getRandom();
		Vec3 h = r.heading(), side = h.cross(Math.abs(h.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), up = side.cross(h);
		Vec3 mid = r.position().add(0, 6.5, 0);
		for (int i = 0; i < 5; i++) {
			double a = q.nextDouble() * Math.PI * 2, d = 5 + q.nextDouble() * 28;
			Vec3 p = mid.add(h.scale(30 + q.nextDouble() * 70)).add(side.scale(Math.cos(a) * d)).add(up.scale(Math.sin(a) * d));
			add(mc, ParticleTypes.END_ROD, p.x, p.y, p.z, 0, 0, 0);
		}
	}

	private static void add(Minecraft mc, ParticleOptions p, double x, double y, double z, double vx, double vy, double vz) {
		mc.level.addAlwaysVisibleParticle(p, true, x, y, z, vx, vy, vz);
	}

	/** The engine: one loop per rocket, as loud as it burns. */
	private static final class Engine extends AbstractTickableSoundInstance {
		private final RocketEntity rocket;

		private Engine(RocketEntity r) {
			super(Rockets.ENGINE, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
			rocket = r;
			looping = true;
			delay = 0;
			volume = 0.05f;
			tick();
		}

		static void ensure(Minecraft mc, RocketEntity r) {
			if (r.engineSound instanceof Engine e && mc.getSoundManager().isActive(e)) {
				return;
			}
			if (r.tickCount % 10 == 0 || r.engineSound == null) {
				Engine e = new Engine(r);
				r.engineSound = e;
				mc.getSoundManager().play(e);
			}
		}

		@Override
		public void tick() {
			float t = rocket.thrust(0);
			if (rocket.isRemoved() || t <= 0) {
				stop();
				return;
			}
			boolean aboard = RocketCamera.mine() == rocket;
			Vec3 at = aboard ? Minecraft.getInstance().gameRenderer.getMainCamera().getPosition() : rocket.position();
			x = at.x;
			y = at.y;
			z = at.z;
			float want = aboard ? (rocket.phase() == Phase.CRUISE ? 0.35f : 0.9f) * Math.max(0.5f, t) : 5 * t;
			volume += (want - volume) * 0.2f;
			pitch = 0.75f + 0.35f * t;
		}
	}

	// ---------------------------------------------------------------- HUD

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			return;
		}
		RocketEntity r = RocketCamera.mine();
		int w = g.guiWidth(), h = g.guiHeight();
		float pt = delta.getGameTimeDeltaPartialTick(true);
		if (r == null) {
			if (lastPhase != null && lastPhase.ordinal() > Phase.COUNTDOWN.ordinal()) {
				g.fill(0, 0, w, h, 0xFF000000); // between two worlds
			} else if (!mc.options.hideGui) {
				marker(mc, g);
			}
			return;
		}
		if (!RocketCamera.outside()) {
			g.blit(COCKPIT, 0, 0, w, h, 0, 0, 320, 180, 320, 180);
		}
		float t = r.phaseTick() + pt, black = newWorld(r) ? 1 : 1 - Mth.clamp((cut + pt - 4) / 10, 0, 1);
		int end = r.phase() == Phase.ASCENT ? RocketMath.ascentTicks(r.from()) : r.phase() == Phase.CRUISE ? RocketMath.cruiseTicks(r.from()) : Integer.MAX_VALUE;
		black = Math.max(black, Mth.clamp((t - end + 9) / 8, 0, 1));
		if (black > 0) {
			g.fill(0, 0, w, h, (int) (black * 255) << 24);
		}
		if (mc.options.hideGui || mc.screen != null) {
			return;
		}
		switch (r.phase()) {
			case COUNTDOWN -> {
				int left = Math.max(0, (RocketMath.COUNTDOWN - r.phaseTick() + 19) / 20);
				Component n = left == 0 ? Component.translatable("hud.projecthero.rocket.liftoff") : Component.literal(Integer.toString(left));
				float pulse = 1 - ((r.phaseTick() + pt) % 20) / 20f;
				g.pose().pushPose();
				g.pose().translate(w / 2f, 34, 0);
				float s = 4 + pulse * 0.8f;
				g.pose().scale(s, s, 1);
				g.drawString(mc.font, n, -mc.font.width(n) / 2, -4, left <= 3 ? 0xFFFF7A3C : 0xFFFFD66B, true);
				g.pose().popPose();
				lines(mc, g, w / 2, 58, 0xFFE9E1CC, Component.translatable("hud.projecthero.rocket.to", Component.translatable(r.to().langKey())));
				lines(mc, g, w / 2, 70, 0xFFB9B2A0, Component.translatable("hud.projecthero.rocket.abort", mc.options.keyJump.getTranslatedKeyMessage()));
			}
			case ASCENT, CRUISE, DESCENT -> {
				if (r.skippable() && black < 0.2f) {
					lines(mc, g, w / 2, 12, 0xFFB9B2A0, Component.translatable("hud.projecthero.rocket.skip", mc.options.keyJump.getTranslatedKeyMessage()));
				}
			}
			default -> lines(mc, g, w / 2, 12, 0xFFE9E1CC, Component.translatable("hud.projecthero.rocket.seated", mc.options.keyInventory.getTranslatedKeyMessage(),
					mc.options.keyShift.getTranslatedKeyMessage()));
		}
	}

	private static void lines(Minecraft mc, GuiGraphics g, int x, int y, int colour, Component c) {
		for (FormattedCharSequence s : mc.font.split(c, Math.min(260, g.guiWidth() - 20))) {
			g.fill(x - mc.font.width(s) / 2 - 3, y - 2, x + mc.font.width(s) / 2 + 3, y + 9, 0x70000000);
			g.drawString(mc.font, s, x - mc.font.width(s) / 2, y, colour, true);
			y += 11;
		}
	}

	/** Away from Earth: which way your rocket is, and how far. */
	private static void marker(Minecraft mc, GuiGraphics g) {
		if (!SpaceDimensions.isPlanet(mc.level.dimension())) {
			return;
		}
		GlobalPos near = null;
		double best = Double.MAX_VALUE;
		for (GlobalPos p : parked) {
			double d = p.pos().distToCenterSqr(mc.player.position());
			if (p.dimension() == mc.level.dimension() && d < best) {
				best = d;
				near = p;
			}
		}
		if (near == null || best < 12 * 12) {
			return;
		}
		double angle = Math.toDegrees(Math.atan2(-(near.pos().getX() + 0.5 - mc.player.getX()), near.pos().getZ() + 0.5 - mc.player.getZ())) - mc.player.getYRot();
		int i = Math.floorMod(Math.round((float) angle / 45), 8);
		Component c = Component.translatable("hud.projecthero.rocket.marker", "↑↗→↘↓↙←↖".substring(i, i + 1), (int) Math.sqrt(best));
		int x = 8, y = com.projecthero.mod.client.space.SpaceHud.bottomFor(x + mc.font.width(c) + 3, g.guiHeight() - 10) - 10;
		g.fill(x - 3, y - 3, x + mc.font.width(c) + 3, y + 10, 0x80101830);
		g.fill(x - 4, y - 3, x - 3, y + 10, 0xFFE2A12E);
		g.drawString(mc.font, c, x, y, 0xFFF0D9A0, true);
	}
}
