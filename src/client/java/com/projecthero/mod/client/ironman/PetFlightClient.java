package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.client.IronManFlightFxClient;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.client.sound.IronManThrusterSoundInstance;
import com.projecthero.mod.ironman.IronManFlightLook;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.PetBody;
import com.projecthero.mod.ironman.entity.PetFlight;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: how a mount flying in a suit ({@link PetFlight}) looks and sounds: jets under its hooves and at its shoulders, its legs and its tilt. */
public final class PetFlightClient {
	private static final int NOZZLES = 6;

	/** What one mount is doing, smoothed over ticks; {@code o} = a tick ago. */
	private static final class Look {
		float in, inO, fast, fastO, pitch, pitchO, bank, bankO, thrust, thrustO, yaw;
		double speed;
		Vec3 last;
		/** Where the layer last drew its nozzles, and which way they point (world). */
		final Vec3[] at = new Vec3[NOZZLES], dir = new Vec3[NOZZLES];
		long drawn;
	}

	private static final Map<Integer, Look> LOOKS = new HashMap<>();

	private PetFlightClient() {
	}

	public static void initialize() {
		PetFlight.climb = () -> Minecraft.getInstance().options.keyJump.isDown() && Minecraft.getInstance().screen == null;
		PetFlight.sprint = () -> Minecraft.getInstance().options.keySprint.isDown() && Minecraft.getInstance().screen == null;
		ClientTickEvents.END_CLIENT_TICK.register(PetFlightClient::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(PetFlightClient::jets);
	}

	/** In the saddle of a mount that is wearing a suit: a double tap of jump is the mount's. */
	public static boolean mounted(Player p) {
		return p.getVehicle() instanceof AbstractHorse h && PetFlight.kind(h)
				&& (PetFlight.airborne(h) || WolfArmorClient.on(h) != null && WolfArmorClient.on(h).stepKind() == IronManSentryEntity.STEP_PET);
	}

	/** Ticks in this saddle; a word about the keys once vanilla's own (how to get off) has gone. */
	private static int saddled;

	private static void hint(Minecraft mc) {
		saddled = mc.player != null && mounted(mc.player) && ((AbstractHorse) mc.player.getVehicle()).isSaddled() ? saddled + 1 : 0;
		if (saddled == 70 && !PetFlight.airborne(mc.player.getVehicle())) {
			mc.gui.setOverlayMessage(Component.translatable("message.projecthero.ironman.lend.pet_fly_hint", mc.options.keyJump.getTranslatedKeyMessage()), false);
		}
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null) {
			LOOKS.clear();
			return;
		}
		if (mc.isPaused()) {
			return;
		}
		hint(mc);
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof AbstractHorse h && PetFlight.airborne(h) && !LOOKS.containsKey(h.getId())) {
				LOOKS.put(h.getId(), new Look());
				mc.getSoundManager().play(new Burn(h, IronManThrusterSoundInstance.ROAR));
				mc.getSoundManager().play(new Burn(h, IronManThrusterSoundInstance.WIND));
			}
		}
		LOOKS.entrySet().removeIf(l -> !(mc.level.getEntity(l.getKey()) instanceof AbstractHorse h) || !tick(h, l.getValue()));
	}

	private static boolean tick(AbstractHorse h, Look l) {
		boolean on = PetFlight.airborne(h);
		Vec3 now = h.position(), v = l.last == null ? Vec3.ZERO : now.subtract(l.last);
		float turn = l.last == null ? 0f : Mth.wrapDegrees(h.getYRot() - l.yaw);
		l.last = now;
		l.yaw = h.getYRot();
		l.speed = v.length();
		l.inO = l.in;
		l.fastO = l.fast;
		l.pitchO = l.pitch;
		l.bankO = l.bank;
		l.thrustO = l.thrust;
		l.in = Mth.approach(l.in, on ? 1f : 0f, 0.1f);
		float fast = on ? (float) Mth.clamp((v.horizontalDistance() - 0.25) / (PetFlight.CRUISE - 0.35), 0.0, 1.0) : 0f;
		l.fast += (fast - l.fast) * 0.12f;
		float pitch = on ? Mth.clamp((float) v.y * 38f, -26f, 30f) - fast * 4f : 0f;
		l.pitch += (pitch - l.pitch) * 0.14f;
		l.bank += ((on ? Mth.clamp(turn * 3.2f, -28f, 28f) * (0.35f + 0.65f * fast) : 0f) - l.bank) * 0.12f;
		float burn = !on ? 0f : PetFlight.state(h) == PetFlight.SINKING ? 0.55f : 0.65f + 0.35f * fast + (float) Mth.clamp(v.y, -0.2, 0.5) * 0.8f;
		l.thrust += (burn - l.thrust) * 0.25f;
		return on || l.in > 0f || Math.abs(l.pitch) > 0.3f || Math.abs(l.bank) > 0.3f;
	}

	private static Look look(Entity e) {
		return LOOKS.isEmpty() ? null : LOOKS.get(e.getId());
	}

	// ------------------------------------------------------------------ body

	/** From the mixin on {@code setupRotations}: the mount tilts round its saddle, and whoever sits there leans along, so they stay in it. */
	public static void tilt(LivingEntity e, PoseStack pose, float partialTick) {
		if (LOOKS.isEmpty()) {
			return;
		}
		boolean rider = !(e instanceof AbstractHorse);
		Look l = look(rider ? e.getVehicle() == null ? e : e.getVehicle() : e);
		if (l == null) {
			return;
		}
		float seat = rider ? 0.65f : PetBody.of(e) == null ? 1.2f : (float) PetBody.of(e).back() * PetBody.size(e);
		float share = rider ? 0.75f : 1f;
		pose.translate(0f, seat, 0f);
		pose.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(partialTick, l.bankO, l.bank) * (rider ? 0.9f : 1f)));
		pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, l.pitchO, l.pitch) * share));
		pose.translate(0f, -seat, 0f);
	}

	/** From the model mixins, after vanilla's own pose: hovering, a slow gallop on the spot; at speed, all four swept back, front ones a little less. */
	public static void legs(AbstractHorse h, float age, ModelPart rightFront, ModelPart leftFront, ModelPart rightHind, ModelPart leftHind) {
		Look l = look(h);
		if (l == null) {
			return;
		}
		float partial = age - Mth.floor(age);
		float in = Mth.lerp(partial, l.inO, l.in), fast = Mth.lerp(partial, l.fastO, l.fast);
		in = in * in * (3f - 2f * in);
		float t = age * Mth.lerp(fast, 0.16f, 0.26f), stride = Mth.lerp(fast, 0.2f, 0.11f);
		leg(rightFront, in, fast * 0.42f + Mth.sin(t) * stride);
		leg(leftFront, in, fast * 0.42f + Mth.sin(t + 0.7f) * stride);
		leg(rightHind, in, fast * 0.8f + Mth.sin(t + 2.6f) * stride);
		leg(leftHind, in, fast * 0.8f + Mth.sin(t + 3.3f) * stride);
	}

	/** A camel's long neck stays up in the air: its leap and its gallop would throw it down between its legs. */
	public static void neck(AbstractHorse h, float age, ModelPart neck) {
		Look l = look(h);
		if (l != null) {
			float in = Mth.lerp(age - Mth.floor(age), l.inO, l.in);
			neck.xRot = Mth.lerp(in, neck.xRot, Mth.clamp(neck.xRot, -0.3f, 0.3f));
		}
	}

	private static void leg(ModelPart p, float in, float xRot) {
		p.xRot = Mth.lerp(in, p.xRot, xRot);
		p.zRot = Mth.lerp(in, p.zRot, 0f);
	}

	// ------------------------------------------------------------------ jets

	/** From the layer, in the camera's space: nozzle {@code i} (0..3 the hooves, 4 and 5 the shoulders) and a point down its jet. */
	static void nozzle(LivingEntity pet, int i, Vector3f at, Vector3f to) {
		Look l = look(pet);
		if (l == null) {
			return;
		}
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		l.at[i] = cam.add(at.x, at.y, at.z);
		l.dir[i] = new Vec3(to.x - at.x, to.y - at.y, to.z - at.z).normalize();
		l.drawn = pet.level().getGameTime();
	}

	/** Is the viewer sitting on {@code mount} and looking out of their own eyes, with a suit on it? */
	public static boolean fromTheSaddle(AbstractHorse mount) {
		Minecraft mc = Minecraft.getInstance();
		return mount.level().isClientSide() && mc.player != null && mc.player.getVehicle() == mount && mc.options.getCameraType().isFirstPerson() && WolfArmorClient.on(mount) != null;
	}

	static boolean burning(LivingEntity pet) {
		Look l = look(pet);
		return l != null && l.thrust > 0.02f;
	}

	/** The suits' own jets (a white core in a cone of the Mark's light and its glow), as {@code IronManFlightFxClient} draws a flying suit's. */
	private static void jets(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (LOOKS.isEmpty() || mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		Camera camera = ctx.camera();
		Vec3 cam = camera.getPosition();
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false), time = mc.level.getGameTime() + partial;
		PoseStack stack = ctx.matrixStack();
		stack.pushPose();
		stack.translate(-cam.x, -cam.y, -cam.z);
		PoseStack.Pose pose = stack.last();
		VertexConsumer vc = ctx.consumers().getBuffer(RenderType.lightning());
		for (Map.Entry<Integer, Look> e : LOOKS.entrySet()) {
			Look l = e.getValue();
			if (!(mc.level.getEntity(e.getKey()) instanceof AbstractHorse h) || mc.level.getGameTime() - l.drawn > 1) {
				continue; // not on screen
			}
			IronManSentryEntity suit = WolfArmorClient.on(h);
			if (suit == null) {
				continue;
			}
			int tint = IronManFlightLook.thrustColour(suit.suitId());
			float burn = Mth.lerp(partial, l.thrustO, l.thrust), size = PetBody.size(h) * 1.25f;
			for (int i = 0; i < NOZZLES; i++) {
				if (l.at[i] == null) {
					continue;
				}
				boolean hoof = i < 4;
				float f = IronManFlightLook.flicker(time, i), s = size * (hoof ? 1f : 0.55f), len = (hoof ? 1.15f : 0.6f) * burn * f * size;
				Vec3 at = l.at[i], mid = at.add(l.dir[i].scale(len * 0.38)), end = at.add(l.dir[i].scale(len));
				BeamDraw.segment(vc, pose, at, mid, cam, 0.1f * s * f, 0.2f * s * f, tint, 0.32f, 0.22f);
				BeamDraw.segment(vc, pose, mid, end, cam, 0.2f * s * f, 0.02f * s, tint, 0.22f, 0f);
				BeamDraw.segment(vc, pose, at, mid, cam, 0.06f * s * f, 0.11f * s * f, tint, 0.7f, 0.5f);
				BeamDraw.segment(vc, pose, mid, at.add(l.dir[i].scale(len * 0.8)), cam, 0.11f * s * f, 0.014f * s, tint, 0.5f, 0f);
				BeamDraw.segment(vc, pose, at, at.add(l.dir[i].scale(len * 0.5)), cam, 0.045f * s * f, 0.01f * s, 0xFFFFFF, 1f, 0f);
				IronManFlightFxClient.glow(vc, pose, at, camera.getLeftVector(), camera.getUpVector(), 0.14f * s * f * Math.min(1f, burn * 1.5f), 0xFFFFFF, 0.95f);
				IronManFlightFxClient.glow(vc, pose, at, camera.getLeftVector(), camera.getUpVector(), 0.45f * s * f * Math.min(1f, burn * 1.5f), tint, 0.5f);
			}
		}
		stack.popPose();
	}

	/** The suits' own engine loop, on a mount. */
	private static final class Burn extends AbstractTickableSoundInstance {
		private final AbstractHorse horse;
		private final boolean wind;
		private float fade;

		Burn(AbstractHorse horse, SoundEvent sound) {
			super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
			this.horse = horse;
			this.wind = sound == IronManThrusterSoundInstance.WIND;
			this.looping = true;
			this.delay = 0;
			this.volume = 0f;
			this.x = horse.getX();
			this.y = horse.getY();
			this.z = horse.getZ();
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			Look l = look(horse);
			boolean on = l != null && !horse.isRemoved() && PetFlight.airborne(horse);
			fade = Mth.approach(fade, on ? 1f : 0f, 1f / (on ? IronManFlightLook.SOUND_FADE_IN_TICKS : IronManFlightLook.SOUND_FADE_OUT_TICKS));
			if (l == null || !on && fade <= 0f) {
				stop();
				return;
			}
			volume = fade * (wind ? IronManFlightLook.windVolume(l.speed) : IronManFlightLook.thrusterVolume(l.speed, false) * 0.85f);
			pitch = wind ? 0.8f + (float) Math.min(1.0, l.speed / 3.0) * 0.4f : IronManFlightLook.thrusterPitch(l.speed, false) * 0.92f;
			x = horse.getX();
			y = horse.getY();
			z = horse.getZ();
		}
	}
}
