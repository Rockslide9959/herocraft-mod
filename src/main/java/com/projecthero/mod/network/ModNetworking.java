package com.projecthero.mod.network;

import com.projecthero.mod.hero.AbilityRouter;
import com.projecthero.mod.hero.ExperimentalPowers;
import com.projecthero.mod.hero.Power;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.power.ThorPowers;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.resources.ResourceLocation;

public final class ModNetworking {
	private ModNetworking() {
	}

	public static void initialize() {
		VersionCheck.initialize(); // v0.14.22: kick mismatched clients instead of desyncing block-state ids
		PayloadTypeRegistry.playC2S().register(ThorActionPayload.TYPE, ThorActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(AbilityInputPayload.TYPE, AbilityInputPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PowerSelectPayload.TYPE, PowerSelectPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(IronManActionPayload.TYPE, IronManActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(IronManCallSuitPayload.TYPE, IronManCallSuitPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SuitOrderPayload.TYPE, SuitOrderPayload.CODEC); // v0.18.11: the Call Armour menu's buttons
		PayloadTypeRegistry.playS2C().register(SuitMatesPayload.TYPE, SuitMatesPayload.CODEC); // v0.18.12: who a suit could be sent to
		PayloadTypeRegistry.playS2C().register(SuitStatusPayload.TYPE, SuitStatusPayload.CODEC); // v0.18.11: what every suit is doing
		PayloadTypeRegistry.playC2S().register(StarkGantryActionPayload.TYPE, StarkGantryActionPayload.CODEC); // v0.15.4
		PayloadTypeRegistry.playS2C().register(StarkGantryMenuPayload.TYPE, StarkGantryMenuPayload.CODEC); // v0.15.4
		PayloadTypeRegistry.playC2S().register(IronManWeaponWheelPayload.TYPE, IronManWeaponWheelPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(com.projecthero.mod.ironman.suit.flight.SuitFlightPayload.TYPE, com.projecthero.mod.ironman.suit.flight.SuitFlightPayload.CODEC); // v0.18.11: where a called suit's parts are
		PayloadTypeRegistry.playS2C().register(com.projecthero.mod.hammer.WeaponFlightPayload.TYPE, com.projecthero.mod.hammer.WeaponFlightPayload.CODEC); // v0.18.11: a Thor weapon far off or waiting outside
		PayloadTypeRegistry.playC2S().register(AttacheFoldPayload.TYPE, AttacheFoldPayload.CODEC); // v0.17.7 (user): middle-click fold
		PayloadTypeRegistry.playC2S().register(IronManBlueprintChoicePayload.TYPE, IronManBlueprintChoicePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SpiderActionPayload.TYPE, SpiderActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SpiderStrugglePayload.TYPE, SpiderStrugglePayload.CODEC); // v0.16.4: cocoon struggle
		PayloadTypeRegistry.playC2S().register(IronManTractorDistancePayload.TYPE, IronManTractorDistancePayload.CODEC); // v0.17.7: Mk IV tractor scroll
		PayloadTypeRegistry.playS2C().register(SpiderStruggleSyncPayload.TYPE, SpiderStruggleSyncPayload.CODEC); // v0.16.4
		PayloadTypeRegistry.playC2S().register(StrengthActionPayload.TYPE, StrengthActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(MaxSteelActionPayload.TYPE, MaxSteelActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(MaxSteelModePayload.TYPE, MaxSteelModePayload.CODEC); // v0.17.7 Max Steel mode wheel
		PayloadTypeRegistry.playC2S().register(WolverineActionPayload.TYPE, WolverineActionPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WolverineTrackPayload.TYPE, WolverineTrackPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(TitanShiftPayload.TYPE, TitanShiftPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(AllMightActionPayload.TYPE, AllMightActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(MoonKnightActionPayload.TYPE, MoonKnightActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(HulkActionPayload.TYPE, HulkActionPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(TitanShakePayload.TYPE, TitanShakePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WorldEventZoomPayload.TYPE, WorldEventZoomPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(FirearmFirePayload.TYPE, FirearmFirePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(FirearmActionPayload.TYPE, FirearmActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PunisherArsenalPayload.TYPE, PunisherArsenalPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PunisherActionPayload.TYPE, PunisherActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PortalCreatePayload.TYPE, PortalCreatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PortalPickerPayload.TYPE, PortalPickerPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(BifrostScreenPayload.TYPE, BifrostScreenPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(BifrostActionPayload.TYPE, BifrostActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ThorWeaponTogglePayload.TYPE, ThorWeaponTogglePayload.CODEC); // v0.15.3
		PayloadTypeRegistry.playC2S().register(ThorSuitPayload.TYPE, ThorSuitPayload.CODEC); // v0.18.3
		PayloadTypeRegistry.playC2S().register(FlightAttitudePayload.TYPE, FlightAttitudePayload.CODEC); // v0.16.2
		PayloadTypeRegistry.playS2C().register(IronManBeamPayload.TYPE, IronManBeamPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(EraThreeSneakFxPayload.TYPE, EraThreeSneakFxPayload.CODEC); // v0.18.11 the Sentry Age Sneak+C moves
		PayloadTypeRegistry.playS2C().register(PulseBoltPayload.TYPE, PulseBoltPayload.CODEC); // v0.17.7 Mk VII round: the drawn Pulse Bolt
		PayloadTypeRegistry.playS2C().register(IronManOilPayload.TYPE, IronManOilPayload.CODEC); // v0.17.7 round 3: Mk III oil puddles
		PayloadTypeRegistry.playS2C().register(IronManLockPayload.TYPE, IronManLockPayload.CODEC); // v0.14.26
		PayloadTypeRegistry.playS2C().register(IronManComicMarkPayload.TYPE, IronManComicMarkPayload.CODEC); // v0.16.1 comic kit
		PayloadTypeRegistry.playS2C().register(IronManTargetKindsPayload.TYPE, IronManTargetKindsPayload.CODEC); // v0.18.12: to the wearer alone
		PayloadTypeRegistry.playC2S().register(IronManTargetFilterPayload.TYPE, IronManTargetFilterPayload.CODEC); // v0.18.12
		PayloadTypeRegistry.playS2C().register(IronManPosePayload.TYPE, IronManPosePayload.CODEC); // v0.14.26
		PayloadTypeRegistry.playS2C().register(IronManJarvisPayload.TYPE, IronManJarvisPayload.CODEC); // v0.14.29 agent F
		PayloadTypeRegistry.playS2C().register(LaserBeamPayload.TYPE, LaserBeamPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(IronManSuitListPayload.TYPE, IronManSuitListPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(IronManWeaponWheelPayload.TYPE, IronManWeaponWheelPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(IronManBlueprintPickerPayload.TYPE, IronManBlueprintPickerPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(RaidSkyPayload.TYPE, RaidSkyPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(MaxSteelWarningPayload.TYPE, MaxSteelWarningPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SpiderSenseWarningPayload.TYPE, SpiderSenseWarningPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SpiderSenseGlowPayload.TYPE, SpiderSenseGlowPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WolverineSensePayload.TYPE, WolverineSensePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WolverineExecutionTargetPayload.TYPE, WolverineExecutionTargetPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(TitanRoarSensePayload.TYPE, TitanRoarSensePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WildmuttPingPayload.TYPE, WildmuttPingPayload.CODEC); // v0.17.2 Wildmutt's roar ping
		PayloadTypeRegistry.playS2C().register(TitanPickerPayload.TYPE, TitanPickerPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GrantChooserPayload.TYPE, GrantChooserPayload.CODEC); // v0.18.7 grant chooser
		PayloadTypeRegistry.playC2S().register(GrantChoicePayload.TYPE, GrantChoicePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SpiderClimbGrabPayload.TYPE, SpiderClimbGrabPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SpiderWebStrandPayload.TYPE, SpiderWebStrandPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SpiderWebAlarmPayload.TYPE, SpiderWebAlarmPayload.CODEC); // v0.16.1
		PayloadTypeRegistry.playS2C().register(SpiderCobwebSyncPayload.TYPE, SpiderCobwebSyncPayload.CODEC); // v0.16.1
		PayloadTypeRegistry.playS2C().register(FirearmShotPayload.TYPE, FirearmShotPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(FirearmHeadshotPayload.TYPE, FirearmHeadshotPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(BulletHolePayload.TYPE, BulletHolePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GunTracerPayload.TYPE, GunTracerPayload.CODEC); // v0.15.16
		PayloadTypeRegistry.playS2C().register(ParticleBatchPayload.TYPE, ParticleBatchPayload.CODEC); // v0.16.7 perf
		PayloadTypeRegistry.playS2C().register(PunisherArsenalOpenPayload.TYPE, PunisherArsenalOpenPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PunisherLockOnPayload.TYPE, PunisherLockOnPayload.CODEC); // v0.15.18
		PayloadTypeRegistry.playS2C().register(PunisherIntelPayload.TYPE, PunisherIntelPayload.CODEC); // v0.15.18
		PayloadTypeRegistry.playS2C().register(SquadInfoPayload.TYPE, SquadInfoPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ThorLightningArcPayload.TYPE, ThorLightningArcPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(GreenLanternConstructSelectPayload.TYPE, GreenLanternConstructSelectPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(GreenLanternActionPayload.TYPE, GreenLanternActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(GreenLanternSniperPayload.TYPE, GreenLanternSniperPayload.CODEC); // v0.16.1
		PayloadTypeRegistry.playC2S().register(UndeadFlightPayload.TYPE, UndeadFlightPayload.CODEC); // v0.17.3
		PayloadTypeRegistry.playC2S().register(SymbioteWingsPayload.TYPE, SymbioteWingsPayload.CODEC); // v0.17.5
		PayloadTypeRegistry.playC2S().register(SymbioteKitPayload.TYPE, SymbioteKitPayload.CODEC); // v0.17.5 moveset v3
		PayloadTypeRegistry.playC2S().register(UndeadHeadThrowPayload.TYPE, UndeadHeadThrowPayload.CODEC); // v0.17.3: right click mid-throw
		PayloadTypeRegistry.playS2C().register(GreenLanternRingScanPayload.TYPE, GreenLanternRingScanPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GreenLanternCuePayload.TYPE, GreenLanternCuePayload.CODEC); // v0.17.1 combos + ring voice
		PayloadTypeRegistry.playS2C().register(GreenLanternConstructHealthPayload.TYPE, GreenLanternConstructHealthPayload.CODEC); // v0.17.1
		PayloadTypeRegistry.playS2C().register(GreenLanternTrialPromptPayload.TYPE, GreenLanternTrialPromptPayload.CODEC);
		// Moon Knight Phase 7: the Khonshu ritual's fade to white (cosmetic).
		PayloadTypeRegistry.playS2C().register(com.projecthero.mod.moonknight.temple.MoonKnightRitualFadePayload.TYPE,
				com.projecthero.mod.moonknight.temple.MoonKnightRitualFadePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(GreenLanternTrialAnswerPayload.TYPE, GreenLanternTrialAnswerPayload.CODEC);

		// Thor flight double-tap-jump (unchanged). The other Thor actions now arrive via the universal
		// slot router below, but the enum values are left intact for save/packet compatibility.
		ServerPlayNetworking.registerGlobalReceiver(ThorActionPayload.TYPE, (payload, context) -> {
			// v0.16.7: Erased -- no power actions (PowerSuppression); the same line opens every power receiver below
			if (com.projecthero.mod.hero.PowerSuppression.refuse(context.player(), payload.action())) {
				return;
			}
			if (payload.action() == ThorActionPayload.Action.TOGGLE_FLIGHT) {
				ThorPowers.toggleFlight(context.player());
			} else if (payload.action() == ThorActionPayload.Action.TOGGLE_ARMOUR) {
				com.projecthero.mod.thorarmor.ThorArmor.toggle(context.player());
			}
		});

		// v0.18.11: Apply on the Lantern suit screen's Customize tab
		PayloadTypeRegistry.playC2S().register(GreenLanternLookPayload.TYPE, GreenLanternLookPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SentryHoldPayload.TYPE, SentryHoldPayload.CODEC); // v0.18.11
		ServerPlayNetworking.registerGlobalReceiver(GreenLanternLookPayload.TYPE, (payload, context) -> {
			if (!com.projecthero.mod.hero.PowerSuppression.refuse(context.player())) {
				com.projecthero.mod.greenlantern.GreenLanternSuit.applyLook(context.player(), payload.look());
			}
		});

		// Green Lantern Ring Flight double-tap-jump (v0.11.5 -- moved off the X ability slot, which now
		// fires the "Green Lantern's Light!" Oath empowerment mode instead, v0.11.7).
		ServerPlayNetworking.registerGlobalReceiver(GreenLanternActionPayload.TYPE, (payload, context) -> {
			if (com.projecthero.mod.hero.PowerSuppression.refuse(context.player(), payload.action())) {
				return;
			}
			switch (payload.action()) {
				case TOGGLE_FLIGHT -> com.projecthero.mod.greenlantern.GreenLanternAbilityManager.toggleFlight(context.player());
				// v0.14.3: H / N / Shift + hold N
				case GIANT_HAND -> com.projecthero.mod.greenlantern.GreenLanternAbilityManager.giantHand(context.player());
				case CLEAR_CONSTRUCTS -> com.projecthero.mod.greenlantern.GreenLanternAbilityManager.clearConstructs(context.player());
				case RING_REMOVE_START -> com.projecthero.mod.greenlantern.GreenLanternAbilityManager.ringRemoveStart(context.player());
				case RING_REMOVE_STOP -> com.projecthero.mod.greenlantern.GreenLanternAbilityManager.ringRemoveStop(context.player());
				// v0.15.15: the N suit screen
				case SUIT_STYLE_DEFAULT, SUIT_STYLE_CORPS, SUIT_STYLE_STEWART, SUIT_STYLE_CLASSIC, SUIT_STYLE_MIDNIGHT, SUIT_STYLE_ARMORED, SUIT_STYLE_HAL_MODERN ->
						com.projecthero.mod.greenlantern.GreenLanternSuit.selectStyle(context.player(), payload.action().suitStyle());
				case SUIT_TOGGLE -> com.projecthero.mod.greenlantern.GreenLanternAbilityManager.suitToggle(context.player());
				case REMOVE_RING -> com.projecthero.mod.greenlantern.GreenLanternAbilityManager.removeRingFromMenu(context.player());
				// v0.15.20: the suit screen's glow / trail switches
				case TOGGLE_BODY_GLOW -> com.projecthero.mod.greenlantern.GreenLanternSuit.toggleBodyGlow(context.player());
				case TOGGLE_FLIGHT_TRAIL -> com.projecthero.mod.greenlantern.GreenLanternSuit.toggleFlightTrail(context.player());
				// v0.17.1: the suit screen's Ring Auto-Protection switches
				case TOGGLE_AUTO_PROTECT, TOGGLE_AUTO_DEATH_SAVE, TOGGLE_AUTO_FALL_CUSHION, TOGGLE_AUTO_AIR_BUBBLE, TOGGLE_AUTO_HEAT_SHELL,
						TOGGLE_AUTO_BLIND_SIDE -> com.projecthero.mod.greenlantern.GreenLanternAutoProtect.toggle(context.player(),
								com.projecthero.mod.greenlantern.GreenLanternAutoProtect.SWITCHES[payload.action().autoProtectSwitch()]);
			}
		});

		// The six universal HeroPack ability slots.
		ServerPlayNetworking.registerGlobalReceiver(AbilityInputPayload.TYPE, (payload, context) -> {
			// v0.16.4: Sneak held at the press counts, even if the sneak update has not arrived yet (never un-sneaks him)
			if (payload.pressed() && payload.shift() && !context.player().isShiftKeyDown()) {
				context.player().setShiftKeyDown(true);
			}
			// v0.17.1: the WASD keys held at the press, readable while it is handled (Engine's directional dash)
			com.projecthero.mod.hero.PressInput.move = payload.pressed() ? payload.move() : 0;
			// v0.17.5: the Target Dummy names a power's hits after the key that started them ("Shift+R ability")
			com.projecthero.mod.targetdummy.TargetDummyLabels.notePress(context.player(), payload.slot(), payload.pressed(),
					payload.shift() || context.player().isShiftKeyDown());
			try {
				com.projecthero.mod.dampener.PowersOff.act(context.player(), () -> AbilityRouter.handleInput(context.player(), payload.slot(), payload.pressed()));
			} finally {
				com.projecthero.mod.hero.PressInput.move = 0;
			}
		});

		// Iron Man double-tap-jump gestures: repulsor flight toggle, and suit summon.
		ServerPlayNetworking.registerGlobalReceiver(IronManActionPayload.TYPE, (payload, context) -> {
			switch (payload.action()) {
				// "changes 22": the same gesture drives bare Repulsor boots when there is no suit to fly.
				// The suit path gets first refusal; RepulsorBoots.toggle no-ops unless the boots are on.
				case TOGGLE_FLIGHT -> {
					if (com.projecthero.mod.ironman.entity.LentFlight.suitId(context.player()) != null
							|| !com.projecthero.mod.ironman.RepulsorBoots.worn(context.player())
							&& !com.projecthero.mod.ironman.RepulsorBoots.isFlying(context.player())) {
						com.projecthero.mod.ironman.IronManFlight.toggle(context.player());
					} else {
						com.projecthero.mod.ironman.RepulsorBoots.toggle(context.player());
					}
				}
				case SUMMON_SUIT -> com.projecthero.mod.ironman.suit.IronManSuitCall.callBest(context.player());
				case TOGGLE_FACEPLATE -> com.projecthero.mod.ironman.IronManFaceplate.toggle(context.player());
				// v0.17.7 round 2 (user): the Mk IV Hydro Boost (double-tap sprint while sprint-flying underwater; re-validated)
				case HYDRO_BOOST -> com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.requestWaterBoost(context.player());
				// v0.17.7 (user): the Mk VI Flight Boost (double-tap sprint while sprint-flying; re-validated)
				// v0.17.7 (user): the Mk V's hold-H choice (re-validated in EraOneMk5Cloak)
				case MK5_SUITCASE -> com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.choose(context.player(),
						com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.SUITCASE);
				case MK5_CLOAK -> com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.choose(context.player(),
						com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.CLOAK);
				case MK5_DECLOAK -> com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.choose(context.player(),
						com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.DECLOAK);
				// v0.17.7 Mk VI round (user): the Mk VI's hold-H choice (re-validated in EraTwoMk6Moves.choose)
				case MK6_SUITCASE -> com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.choose(context.player(),
						com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.PICK_SUITCASE);
				case MK6_SENTRY -> com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.choose(context.player(),
						com.projecthero.mod.ironman.ability.era1.EraTwoMk6Moves.PICK_SENTRY);
				// v0.18.11 (user): H -- helmet, stepping out, taking the suit off, calling one
				case H_DOWN -> com.projecthero.mod.ironman.ability.IronManHKey.press(context.player(), false);
				case H_DOWN_SNEAK -> com.projecthero.mod.ironman.ability.IronManHKey.press(context.player(), true);
				case H_UP -> com.projecthero.mod.ironman.ability.IronManHKey.release(context.player(), false);
				case H_CANCEL -> com.projecthero.mod.ironman.ability.IronManHKey.release(context.player(), true);
				case MK12_SENTRY -> com.projecthero.mod.ironman.ability.IronManHKey.chooseSentry(context.player());
				case MK12_NANOTECH -> com.projecthero.mod.ironman.nano.NanoUnit.fold(context.player());
			}
		});

		// Spider-Man jump gestures. Server-validated: a request the player is not entitled to is
		// simply ignored, so neither of these can be abused into free height.
		ServerPlayNetworking.registerGlobalReceiver(SpiderActionPayload.TYPE, (payload, context) -> {
			if (com.projecthero.mod.hero.PowerSuppression.refuse(context.player(), payload.action())) {
				return;
			}
			switch (payload.action()) {
				case DOUBLE_JUMP -> com.projecthero.mod.spider.SpiderAbilities.doubleJump(context.player());
				case SURFACE_LEAP -> com.projecthero.mod.spider.SpiderClimbActions.leap(context.player());
				case CLIMB_GRAB -> com.projecthero.mod.spider.SpiderClimb.requestGrab(context.player());
				case CLIMB_RELEASE -> com.projecthero.mod.spider.SpiderClimb.requestRelease(context.player());
				case SUPER_JUMP -> com.projecthero.mod.spider.SpiderAbilities.superJump(context.player());
				case TOGGLE_MASK -> com.projecthero.mod.spider.SpiderMask.toggle(context.player());
				case TOGGLE_SYMBIOTE -> com.projecthero.mod.symbiote.Symbiote.toggle(context.player());
				case TOGGLE_MODE -> {
					// v0.16.1: the Traversal / Combat toggle is gone (one 18-move kit)
				}
				case SWING_START -> com.projecthero.mod.spider.SpiderMoves.swingStart(context.player());
				case SWING_STOP -> com.projecthero.mod.spider.SpiderMoves.swingStop(context.player());
				case ZIP_BOOST -> com.projecthero.mod.spider.SpiderMoves.zipBoost(context.player());
				case WEAVE_STRAND -> com.projecthero.mod.spider.SpiderMoves.weaveStrand(context.player());
				case CUT_WEB -> com.projecthero.mod.spider.web.WebStructures.cut(context.player());
				case ROPE_HANG -> com.projecthero.mod.spider.SpiderMoves.ropeHang(context.player());
				case ROPE_CLIMB -> com.projecthero.mod.spider.SpiderMoves.ropeClimb(context.player());
				case TOGGLE_WALL_CRAWL -> com.projecthero.mod.spider.SpiderMoves.toggleWallCrawl(context.player());
				case TOGGLE_SOUNDS -> com.projecthero.mod.spider.SpiderMoves.toggleSounds(context.player());
			}
		});

		// v0.17.7 (user): the Mk IV Tractor Beam's scroll-wheel distance (the server checks + clamps it)
		ServerPlayNetworking.registerGlobalReceiver(IronManTractorDistancePayload.TYPE,
				(payload, context) -> com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.setTractorDistance(context.player(), payload.distance()));

		// v0.16.4: a cocooned player struggling (alternate strafe-key presses); the server counts and rate-limits them
		ServerPlayNetworking.registerGlobalReceiver(SpiderStrugglePayload.TYPE,
				(payload, context) -> com.projecthero.mod.spider.SpiderStruggle.press(context.player(), payload.key()));

		// Super Strength: the charged punch and Power Leap are both wound up by a key hold and thrown on
		// release, tracked client-side. Timing comes from the client; the server owns power + cooldown.
		ServerPlayNetworking.registerGlobalReceiver(StrengthActionPayload.TYPE, (payload, context) -> {
			if (com.projecthero.mod.hero.PowerSuppression.refuse(context.player(), payload.action())) {
				return;
			}
			switch (payload.action()) {
				case PERFORM_CHARGED_PUNCH ->
						com.projecthero.mod.hero.power.p01.SuperStrengthHandlers.performChargedPunch(context.player());
				case PERFORM_POWER_LEAP ->
						com.projecthero.mod.hero.power.p01.SuperStrengthHandlers.performPowerLeap(context.player(), payload.value());
			}
		});

		// Max Steel: the dedicated transform key and the H-key helmet toggle.
		ServerPlayNetworking.registerGlobalReceiver(MaxSteelActionPayload.TYPE, (payload, context) -> {
			net.minecraft.server.level.ServerPlayer p = context.player();
			if (!com.projecthero.mod.maxsteel.MaxSteel.hasPower(p)) {
				return;
			}
			if (payload.action() != MaxSteelActionPayload.Action.POWER_DOWN && com.projecthero.mod.hero.PowerSuppression.refuse(p)) {
				return;
			}
			switch (payload.action()) {
				case TRANSFORM_TOGGLE -> com.projecthero.mod.maxsteel.MaxSteelTransform.toggle(p);
				case TOGGLE_HELMET -> com.projecthero.mod.maxsteel.MaxSteelFaceplate.toggle(p);
				case POWER_DOWN -> com.projecthero.mod.maxsteel.MaxSteelTransform.powerDown(p);
			}
		});

		// v0.17.7 Max Steel revamp: the hold-V Turbo Mode wheel (a pick, or "the wheel opened" so V's press is not a tap)
		ServerPlayNetworking.registerGlobalReceiver(MaxSteelModePayload.TYPE, (payload, context) -> {
			net.minecraft.server.level.ServerPlayer p = context.player();
			if (!com.projecthero.mod.maxsteel.MaxSteel.hasPower(p)) {
				return;
			}
			if (payload.mode() == MaxSteelModePayload.WHEEL_OPENED) {
				com.projecthero.mod.maxsteel.MaxSteelAbilityManager.modeWheelOpened(p);
				return;
			}
			if (com.projecthero.mod.hero.PowerSuppression.refuse(p) || payload.mode() < 0
					|| payload.mode() >= com.projecthero.mod.maxsteel.MaxSteelMode.values().length) {
				return;
			}
			com.projecthero.mod.maxsteel.MaxSteelModes.select(p, com.projecthero.mod.maxsteel.MaxSteelMode.byOrdinal(payload.mode()));
		});

		// Titan Shifter: the Titan Shift key (H -- transform / revert). The server re-validates the unlock, phase,
		// Titan Energy, cooldown and room -- this is only a request.
		ServerPlayNetworking.registerGlobalReceiver(TitanShiftPayload.TYPE, (payload, context) -> {
			net.minecraft.server.level.ServerPlayer p = context.player();
			if (payload.action() != TitanShiftPayload.Action.LET_DOWN && com.projecthero.mod.hero.PowerSuppression.refuse(p, payload.action())) {
				return;
			}
			switch (payload.action()) {
				case TOGGLE_SHIFT -> com.projecthero.mod.titanshifter.TitanShifter.requestToggle(p);
				case GRAB_BITE -> com.projecthero.mod.titanshifter.TitanAbilities.grabOrBite(p);
				case LET_DOWN -> com.projecthero.mod.titanshifter.TitanAbilities.letDown(p);
				case SPRINT_ON -> com.projecthero.mod.titanshifter.TitanShifter.setSprintHeld(p, true);
				case SPRINT_OFF -> com.projecthero.mod.titanshifter.TitanShifter.setSprintHeld(p, false);
				case EMERGENCY_RELEASE -> com.projecthero.mod.titanshifter.TitanShifter.cancelEmergencyHold(p);
				case TOGGLE_REGEN -> com.projecthero.mod.titanshifter.TitanShifter.toggleRegen(p);
				case PICK_ATTACK -> com.projecthero.mod.titanshifter.TitanShifter.choose(p, com.projecthero.mod.titanshifter.TitanType.GENERIC_TITAN);
				case PICK_ARMORED -> com.projecthero.mod.titanshifter.TitanShifter.choose(p, com.projecthero.mod.titanshifter.TitanType.ARMORED_TITAN);
				case PICK_FEMALE -> com.projecthero.mod.titanshifter.TitanShifter.choose(p, com.projecthero.mod.titanshifter.TitanType.FEMALE_TITAN);
				case PICK_BEAST -> com.projecthero.mod.titanshifter.TitanShifter.choose(p, com.projecthero.mod.titanshifter.TitanType.BEAST_TITAN);
			}
		});

		// v0.18.7: the grant chooser's pick -- GrantChoices only makes a choice that is pending for this player
		ServerPlayNetworking.registerGlobalReceiver(GrantChoicePayload.TYPE, (payload, context) ->
				com.projecthero.mod.hero.GrantChoices.choose(context.player(), payload.power(), payload.option()));

		// All Might: H (Base Form / Power Form). Server re-validates power, cooldown, OFA and state.
		ServerPlayNetworking.registerGlobalReceiver(AllMightActionPayload.TYPE, (payload, context) -> {
			net.minecraft.server.level.ServerPlayer p = context.player();
			if (!com.projecthero.mod.allmight.AllMight.hasPower(p) || com.projecthero.mod.hero.PowerSuppression.refuse(p, payload.action())) {
				return;
			}
			switch (payload.action()) {
				case TOGGLE_FORM -> com.projecthero.mod.allmight.AllMight.toggleForm(p);
				case OPEN_LOCKER -> com.projecthero.mod.allmight.AllMightSuit.openLocker(p);
				// v0.16.6: the offer screen's choice (sneak + right-click on another player)
				case PASS_ON -> com.projecthero.mod.allmight.AllMightPassOn.offerFromScreen(p, payload.target(),
						com.projecthero.mod.allmight.AllMightPassOn.Kind.PASS_ON);
				case LEND -> com.projecthero.mod.allmight.AllMightPassOn.offerFromScreen(p, payload.target(),
						com.projecthero.mod.allmight.AllMightPassOn.Kind.LEND);
			}
		});

		// Moon Knight (v0.13.19): H suits up / down; the alter picker sends its choice. Server re-validates.
		ServerPlayNetworking.registerGlobalReceiver(MoonKnightActionPayload.TYPE, (payload, context) -> {
			net.minecraft.server.level.ServerPlayer p = context.player();
			if (!com.projecthero.mod.moonknight.MoonKnight.hasPower(p) || com.projecthero.mod.hero.PowerSuppression.refuse(p, payload.action())) {
				return;
			}
			switch (payload.action()) {
				case TOGGLE_SUIT -> com.projecthero.mod.moonknight.MoonKnightTransform.toggle(p);
				case SELECT_ALTER -> {
					if (com.projecthero.mod.moonknight.MoonKnight.isTransformed(p)) {
						com.projecthero.mod.moonknight.ability.MoonKnightAlters.select(p, payload.arg());
					}
				}
				// v0.13.21: hold right click = Cape Block
				case CAPE_BLOCK_START -> com.projecthero.mod.moonknight.ability.MoonKnightCape.startBlock(p);
				case CAPE_BLOCK_STOP -> com.projecthero.mod.moonknight.ability.MoonKnightCape.stopBlock(p);
			}
		});

		// Hulk (v0.13.11): H lets the Hulk out (v0.15.18: at 50+ rage, hold below that; H as the Hulk changes back). Server
		// re-validates the power, rage and state.
		ServerPlayNetworking.registerGlobalReceiver(HulkActionPayload.TYPE, (payload, context) -> {
			net.minecraft.server.level.ServerPlayer p = context.player();
			if (payload.action() == HulkActionPayload.Action.MIND_MIRROR) {
				// v0.16.4 (user): H in the mind room -- before the power exists (the origin grants it on the way back)
				com.projecthero.mod.hulk.HulkMind.onMirrorUsed(p);
				return;
			}
			if (!com.projecthero.mod.hulk.Hulk.hasPower(p)) {
				return;
			}
			// v0.16.7: Erased -- no letting the Hulk out, no Roar / push (the mind-room answers still go through)
			if ((payload.action() == HulkActionPayload.Action.TRANSFORM || payload.action() == HulkActionPayload.Action.ROAR
					|| (payload.action() == HulkActionPayload.Action.PUSH && payload.a() != 0)) && com.projecthero.mod.hero.PowerSuppression.refuse(p)) {
				return;
			}
			switch (payload.action()) {
				case TRANSFORM -> com.projecthero.mod.hulk.Hulk.pressH(p);
				case TRANSFORM_RELEASE -> com.projecthero.mod.hulk.Hulk.releaseH(p);
				case CONTROL -> com.projecthero.mod.hulk.HulkControl.answer(p, payload.a());
				case ROAR -> com.projecthero.mod.hulk.HulkRoar.press(p); // v0.16.4
				case RING -> com.projecthero.mod.hulk.HulkControl.ringResult(p, payload.a() != 0); // v0.16.4
				case PUSH -> com.projecthero.mod.hulk.HulkAbilities.setPushing(p, payload.a() != 0); // v0.16.4
				case MIND_SCREEN -> com.projecthero.mod.hulk.HulkControl.mindScreenReached(p); // v0.16.4
				default -> {
				}
			}
		});

		// Wolverine: the H-key claw toggle, the N sniff and the right-click claw block. Server re-validates.
		ServerPlayNetworking.registerGlobalReceiver(WolverineActionPayload.TYPE, (payload, context) -> {
			if (com.projecthero.mod.hero.PowerSuppression.refuse(context.player(), payload.action())) {
				return;
			}
			if (payload.action() == WolverineActionPayload.Action.BLOCK_START) {
				com.projecthero.mod.wolverine.WolverineBlock.start(context.player());
			} else if (payload.action() == WolverineActionPayload.Action.BLOCK_STOP) {
				com.projecthero.mod.wolverine.WolverineBlock.stop(context.player());
			} else if (payload.action() == WolverineActionPayload.Action.SNIFF) {
				com.projecthero.mod.wolverine.WolverineSense.sniff(context.player());
			} else if (payload.action() == WolverineActionPayload.Action.TOGGLE_CLAWS) {
				com.projecthero.mod.wolverine.Wolverine.toggleClaws(context.player());
			} else if (payload.action() == WolverineActionPayload.Action.FOCUS_START) {
				com.projecthero.mod.wolverine.WolverineFocus.start(context.player());
			} else if (payload.action() == WolverineActionPayload.Action.FOCUS_STOP) {
				com.projecthero.mod.wolverine.WolverineFocus.stop(context.player());
			} else if (payload.action() == WolverineActionPayload.Action.SCENT_TRACK) {
				com.projecthero.mod.wolverine.WolverineTrack.start(context.player());
			}
		});

		// Firearms: the attack button (fire) and the reload / aim / scope gestures. Server-authoritative.
		ServerPlayNetworking.registerGlobalReceiver(FirearmFirePayload.TYPE, (payload, context) -> {
			// v0.13.11: the Hulk fights with his fists -- no guns (a release still goes through)
			if (payload.pressed() && com.projecthero.mod.hulk.Hulk.isHulk(context.player())) {
				return;
			}
			com.projecthero.mod.firearm.FirearmManager.onFireInput(context.player(), payload.pressed());
		});
		ServerPlayNetworking.registerGlobalReceiver(FirearmActionPayload.TYPE, (payload, context) -> {
			net.minecraft.server.level.ServerPlayer p = context.player();
			switch (payload.action()) {
				case RELOAD -> com.projecthero.mod.firearm.FirearmManager.onReloadInput(p);
				case AIM_START -> p.setAttached(com.projecthero.mod.attachment.ModAttachments.FIREARM_AIMING, true);
				case AIM_STOP -> p.setAttached(com.projecthero.mod.attachment.ModAttachments.FIREARM_AIMING, false);
				case CYCLE_ZOOM -> { /* scope zoom is resolved client-side; no server state to change */ }
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(PunisherArsenalPayload.TYPE, (payload, context) ->
				com.projecthero.mod.punisher.ability.PunisherArsenal.equip(context.player(), payload.weaponId()));
		ServerPlayNetworking.registerGlobalReceiver(PunisherActionPayload.TYPE, (payload, context) -> {
			if (payload.action() == PunisherActionPayload.Action.ABANDON_TRAINING) {
				com.projecthero.mod.punisher.VigilanteTraining.abandon(context.player());
			}
			// v0.15.18: N opens the Tactical Satchel (it was R); only while the Punisher holds the keys
			if (payload.action() == PunisherActionPayload.Action.OPEN_SATCHEL
					&& com.projecthero.mod.punisher.PunisherAbilityManager.hasContext(context.player())) {
				com.projecthero.mod.punisher.satchel.PunisherSatchel.open(context.player());
			}
		});

		// Green Lantern construct wheel: the player picked a construct type (hold C).
		ServerPlayNetworking.registerGlobalReceiver(GreenLanternConstructSelectPayload.TYPE, (payload, context) ->
				com.projecthero.mod.greenlantern.GreenLanternAbilityManager.selectConstruct(context.player(), payload.ordinal()));

		// v0.17.5 moveset v3: the Normal Symbiote host's crush click (holding a grab) and the V Form wheel
		ServerPlayNetworking.registerGlobalReceiver(SymbioteKitPayload.TYPE, (payload, context) -> {
			switch (payload.action()) {
				case SymbioteKitPayload.CRUSH -> com.projecthero.mod.symbiote.SymbioteAbilityManager.crush(context.player());
				case SymbioteKitPayload.WHEEL_OPENED -> com.projecthero.mod.symbiote.SymbioteAbilityManager.formWheelOpened(context.player());
				case SymbioteKitPayload.PICK_FORM -> com.projecthero.mod.symbiote.SymbioteAbilityManager.pickForm(context.player(), payload.value());
				default -> {
				}
			}
		});
		// v0.17.5: a Normal Symbiote host double-tapped jump in the air -- the Symbiote Wings grow.
		ServerPlayNetworking.registerGlobalReceiver(SymbioteWingsPayload.TYPE, (payload, context) ->
				com.projecthero.mod.symbiote.SymbioteWings.tryStart(context.player()));
		// v0.17.3: Undead double-tapped jump in the air -- the blood-jet flight on / off.
		ServerPlayNetworking.registerGlobalReceiver(UndeadFlightPayload.TYPE, (payload, context) ->
				com.projecthero.mod.undead.UndeadAbilityManager.doubleJump(context.player()));
		// v0.17.3: Undead's right click held / let go while flying -- the boost (32 b/s, the body burns away).
		// v0.17.3: Undead right-clicked while his thrown head is in the air -- the body grows back now.
		ServerPlayNetworking.registerGlobalReceiver(UndeadHeadThrowPayload.TYPE, (payload, context) ->
				com.projecthero.mod.undead.UndeadHeadThrow.regrowNow(context.player()));

		// v0.16.1: Green Lantern Sniper Rifle construct -- attack charges / fires, right-click scopes.
		ServerPlayNetworking.registerGlobalReceiver(GreenLanternSniperPayload.TYPE, (payload, context) -> {
			if (payload.action() == GreenLanternSniperPayload.Action.CHARGE_START && com.projecthero.mod.hero.PowerSuppression.refuse(context.player())) {
				return;
			}
			switch (payload.action()) {
				case CHARGE_START -> com.projecthero.mod.greenlantern.GreenLanternSniper.chargeStart(context.player());
				case FIRE -> com.projecthero.mod.greenlantern.GreenLanternSniper.release(context.player());
				case SCOPE_ON -> com.projecthero.mod.greenlantern.GreenLanternSniper.setScoped(context.player(), true);
				case SCOPE_OFF -> com.projecthero.mod.greenlantern.GreenLanternSniper.setScoped(context.player(), false);
			}
		});

		// Will Trial "Are you afraid?" answer (v0.11.11).
		ServerPlayNetworking.registerGlobalReceiver(GreenLanternTrialAnswerPayload.TYPE, (payload, context) ->
				com.projecthero.mod.greenlantern.GreenLanternTrial.handleAnswer(context.player(), payload.yes()));

		// Teleportation Portal picker: the player chose a destination + dimension.
		ServerPlayNetworking.registerGlobalReceiver(PortalCreatePayload.TYPE, (payload, context) -> {
			if (com.projecthero.mod.hero.PowerSuppression.refuse(context.player())) {
				return;
			}
			com.projecthero.mod.hero.power.p11.TeleportationHandlers.createDestinationPortal(
					context.player(), payload.x(), payload.y(), payload.z(), payload.dimension());
		});

		// Stormbreaker's Bifrost screen (v0.14.20): travel / save / clear -- all re-validated in Bifrost.handleAction.
		ServerPlayNetworking.registerGlobalReceiver(BifrostActionPayload.TYPE, (payload, context) ->
				context.server().execute(() -> {
					if (!com.projecthero.mod.hero.PowerSuppression.refuse(context.player())) {
						com.projecthero.mod.stormbreaker.Bifrost.handleAction(context.player(), payload);
					}
				}));

		// v0.15.3: Thor's N weapon screen -- one weapon ACTIVE / INACTIVE for R, re-validated in ThorWeaponSelection.
		ServerPlayNetworking.registerGlobalReceiver(ThorWeaponTogglePayload.TYPE, (payload, context) ->
				context.server().execute(() -> com.projecthero.mod.hammer.ThorWeaponSelection.handleToggle(
						context.player(), payload.weapon(), payload.active())));
		// v0.18.3: and the Suit section -- the look of Thor's Armour (cosmetic), re-validated in ThorSuit.
		ServerPlayNetworking.registerGlobalReceiver(ThorSuitPayload.TYPE, (payload, context) ->
				context.server().execute(() -> com.projecthero.mod.thorarmor.ThorSuit.handleRequest(context.player(), payload.suit())));

		// v0.16.2: Physics Flight attitude (mode + roll) -- cosmetic, sanitised and shared in FlightAttitude.handle.
		ServerPlayNetworking.registerGlobalReceiver(FlightAttitudePayload.TYPE, (payload, context) ->
				context.server().execute(() -> com.projecthero.mod.flight.FlightAttitude.handle(
						context.player(), payload.physics(), payload.roll())));

		// v0.15.4: the Stark Gantry -- H on the floor (menu request), a suit picked, or "Remove armour".
		ServerPlayNetworking.registerGlobalReceiver(StarkGantryActionPayload.TYPE, (payload, context) ->
				context.server().execute(() -> StarkGantryActionPayload.handleServer(context.player(), payload)));

		// Iron Man call-armour picker: the player chose a suit from the C-key screen.
		ServerPlayNetworking.registerGlobalReceiver(IronManCallSuitPayload.TYPE, (payload, context) ->
				com.projecthero.mod.ironman.suit.IronManSuitCall.execute(context.player(), payload.suitId(), payload.source()));
		ServerPlayNetworking.registerGlobalReceiver(SuitOrderPayload.TYPE, (payload, context) ->
				com.projecthero.mod.ironman.suit.SuitMenuOrders.handle(context.player(), payload)); // v0.18.11

		// Mark 7 weapon wheel: the player picked which ability slot 3 (X) fires, or toggled entity glow.
		ServerPlayNetworking.registerGlobalReceiver(AttacheFoldPayload.TYPE, (payload, context) ->
				com.projecthero.mod.ironman.ability.era1.EraOneAttache.foldFromInventory(context.player(), payload.slot()));
		ServerPlayNetworking.registerGlobalReceiver(SentryHoldPayload.TYPE, (payload, context) -> { // v0.18.11
			if (context.player().level().getEntity(payload.suit()) instanceof com.projecthero.mod.ironman.entity.IronManSentryEntity s && s.isOwner(context.player())) {
				s.power().release(context.player());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(IronManTargetFilterPayload.TYPE, (payload, context) ->
				com.projecthero.mod.ironman.IronManTargetFilter.set(context.player(), payload.packed()));
		ServerPlayNetworking.registerGlobalReceiver(IronManWeaponWheelPayload.TYPE, (payload, context) ->
				IronManWeaponWheelPayload.handleServer(context.player(), payload.ability()));

		// Blank Blueprint picker ("changes 21"): the player chose a mark to stamp the blank into.
		ServerPlayNetworking.registerGlobalReceiver(IronManBlueprintChoicePayload.TYPE, (payload, context) ->
				com.projecthero.mod.ironman.TonyStark.stampBlueprint(context.player(), payload.suitId()));

		// Power-selection wheel: switch which owned experimental power occupies the six slots.
		ServerPlayNetworking.registerGlobalReceiver(PowerSelectPayload.TYPE, (payload, context) -> {
			// v0.17.1: the Omnitrix lock -- no swapping powers on the wheel while it is worn
			if (!payload.power().isEmpty() && com.projecthero.mod.omnitrix.Omnitrix.rejectsAny(context.player())) {
				return;
			}
			if (payload.power().isEmpty()) {
				ExperimentalPowers.setActive(context.player(), null);
				return;
			}
			Power power = Powers.byKey(payload.power());
			if (power == null) {
				power = Powers.get(ResourceLocation.tryParse(payload.power()));
			}
			if (power != null && ExperimentalPowers.owns(context.player(), power)) {
				ExperimentalPowers.setActive(context.player(), power);
			}
		});
	}
}
