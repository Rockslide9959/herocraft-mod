package com.projecthero.mod.client.city;

import com.projecthero.mod.city.CityBlocks;
import com.projecthero.mod.city.CityOfficePayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.gui.screens.MenuScreens;

/** v0.16.2 City part B: client registrations (the Safe Deposit screen). */
public final class CityClient {
	private CityClient() {
	}

	public static void initialize() {
		MenuScreens.register(CityBlocks.SAFE_DEPOSIT_MENU, SafeDepositScreen::new);
		CityBuilderMarks.initialize();
		CityBuilderArms.initialize(); // v0.18.11
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.projecthero.mod.city.crime.CityCrimes.CAR, GetawayCarRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.projecthero.mod.city.crime.CityCrimes.BOMB, TimeBombRenderer::new);
		// v0.18.11 City v2 part 4: the City Table and the Crime Board
		ClientPlayNetworking.registerGlobalReceiver(CityOfficePayload.TYPE, (p, ctx) -> CityOfficeScreen.show(p));
		ClientPlayNetworking.registerGlobalReceiver(CityOfficePayload.Map.TYPE, (p, ctx) -> CityMapTexture.accept(p));
		MetroClient.initialize(); // the trains
		CarClient.initialize(); // and the cars
		CityShiftHud.initialize(); // part 5: jobs for players
		CityAlertHud.initialize(); // part 7: supervillain attacks
		ClientPlayNetworking.registerGlobalReceiver(com.projecthero.mod.city.jobs.JobPayloads.Board.TYPE, (p, ctx) -> JobBoardScreen.show(p));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(CityMapTexture::clear));
	}
}
