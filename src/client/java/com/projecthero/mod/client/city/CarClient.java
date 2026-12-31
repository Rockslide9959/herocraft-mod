package com.projecthero.mod.client.city;

import com.projecthero.mod.city.attack.CityAttacks;
import com.projecthero.mod.city.cars.CityCarEntity;
import com.projecthero.mod.city.cars.CityCars;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** v0.18.11: driving the City's cars: the horn on the jump key, the engine and the siren. */
final class CarClient {
	private static boolean pressed;

	private CarClient() {
	}

	static void initialize() {
		EntityRendererRegistry.register(CityCars.CAR, CityCarRenderer::new);
		CityCars.clientBump = (c, v) -> ClientPlayNetworking.send(new CityCars.Say(c.getId(), Math.max(0.01f, v)));
		ClientTickEvents.END_CLIENT_TICK.register(CarClient::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			return;
		}
		boolean jump = mc.player.input != null && mc.player.input.jumping;
		if (mc.player.getVehicle() instanceof CityCarEntity c && c.getFirstPassenger() == mc.player && jump && !pressed) {
			ClientPlayNetworking.send(new CityCars.Say(c.getId(), 0));
		}
		pressed = jump;
		if (mc.level.getGameTime() % 5 == 0) {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof CityCarEntity c && c.isVehicle()) {
					Hum[] h = c.motor instanceof Hum[] a ? a : new Hum[2];
					c.motor = h;
					if (h[0] == null || h[0].isStopped()) {
						mc.getSoundManager().play(h[0] = new Hum(c, CityCars.ENGINE, false));
					}
					if (c.siren() && (h[1] == null || h[1].isStopped())) {
						mc.getSoundManager().play(h[1] = new Hum(c, CityAttacks.SIREN, true));
					}
				}
			}
		}
	}

	private static final class Hum extends AbstractTickableSoundInstance {
		private final CityCarEntity car;
		private final boolean siren;

		Hum(CityCarEntity c, SoundEvent s, boolean siren) {
			super(s, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
			this.car = c;
			this.siren = siren;
			looping = true;
			delay = 0;
			volume = 0.05f;
			tick();
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			if (car.isRemoved() || !car.isVehicle() || siren && !car.siren()) {
				stop();
				return;
			}
			x = car.getX();
			y = car.getY() + 1;
			z = car.getZ();
			float v = (float) Math.min(1, Math.abs(car.speed()));
			volume += ((siren ? 0.5f : 0.25f + 0.35f * v) - volume) * 0.2f;
			pitch = siren ? 1 : 0.7f + 0.9f * v;
		}
	}
}
