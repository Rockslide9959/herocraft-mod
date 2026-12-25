package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.IronManAbilityFx;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.14.26: real geometry for the Iron Man abilities, drawn in the world for everyone who can see the wearer:
 * <ul>
 *   <li><b>Repulsor / charged repulsor / Unibeam / wrist laser</b> -- glowing beams (soft outer glow + additive hot core)
 *       with a flare ring at the muzzle, fading out over a few ticks, instead of particle lines.</li>
 *   <li><b>Repulsor Shield</b> -- a hexagonal energy shield in front of the palms (a full-body sphere of hex cells on the
 *       Mark VII), rippling.</li>
 *   <li><b>Flamethrower</b> -- a flickering cone of flame from the wrist.</li>
 *   <li><b>Strong punch</b> -- an expanding shockwave ring off the fist.</li>
 * </ul>
 * Glow quads go into {@code debugQuads}, cores into {@code lightning}; every glow is drawn before any core (asking a
 * batched buffer for a second type closes the first -- see {@link BeamDraw}).
 */
public final class IronManAbilityVisuals {
	private record Beam(Vec3 a, Vec3 b, int kind, long born) {
	}

	private static final List<Beam> BEAMS = new ArrayList<>();

	private IronManAbilityVisuals() {
	}

	public static void initialize() {
		WorldRenderEvents.AFTER_ENTITIES.register(IronManAbilityVisuals::render);
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
			BEAMS.clear();
			com.projecthero.mod.ironman.IronManHighlight.clearClientMarks();
		});
		// v0.16.1 comic kit: this client's own private marks (Searchlight, Sonar, JARVIS scan, Marked Shot)
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
				com.projecthero.mod.network.IronManComicMarkPayload.TYPE, (payload, context) -> context.client().execute(() -> {
					if (context.client().level != null) {
						com.projecthero.mod.ironman.IronManHighlight.addClientMarks(payload.entityIds(),
								context.client().level.getGameTime() + payload.ticks());
					}
				}));
	}

	/** Called by {@code IronManBeamClient} for every beam packet. */
	public static void addBeam(Vec3 a, Vec3 b, int kind) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		if (BEAMS.size() > 64) {
			BEAMS.remove(0);
		}
		BEAMS.add(new Beam(a, b, kind, mc.level.getGameTime()));
	}

	private static int life(int kind) {
		return switch (kind) {
			case 1 -> 9;
			case 2 -> 3;
			case 3 -> 2;
			case 4 -> 3; // v0.14.27 minigun tracer
			case 5 -> 3; // v0.15.4 Mark 7 held red laser (re-sent every 2 ticks)
			case 8, 11 -> 3; // v0.16.1 tractor / mega-beam (re-sent while held)
			case 6, 10 -> 5; // v0.16.1 pulse bolt / stealth shot
			case 12 -> 7; // v0.16.7 Mk IX Fire Blast
			case 13 -> 5; // v0.16.7 (user) Mk VI Wrist Laser
			case 15 -> 8; // v0.16.7 (user) Hulkbuster Palm Cannon
			case 16 -> 3; // v0.17.7 round 3 (user) Mk III Unibeam (re-sent every 2 ticks while it fires)
			case 30 -> 3; // v0.17.7 (user) Mk VII Tri-Beam Unibeam (re-sent every 2 ticks while it fires)
			case 22 -> 3; // v0.17.7 (user) Mk VI held Wrist Lasers (re-sent every 2 ticks while held)
			case 31, 32 -> 3; // v0.17.7 (user) Mk VIII Solar Lance / Unibeam (re-sent every 2 ticks while held)
			case 33 -> 12; // v0.17.7 (user) Mk VIII Orbital Strike column
			case 34 -> 9; // v0.17.7 (user) Mk VIII Particle Cannon
			case 35 -> 4; // v0.17.7 (user) Mk VIII Satellite Drone bolt
			case 36 -> 6; // v0.17.7 (user) Mk IX Fire Blast bolt
			case 37 -> 3; // v0.17.7 (user) Mk IX Inferno Stream (re-sent every 2 ticks while held)
			case 38 -> 8; // v0.17.7 (user) Mk IX pink-red Charged Repulsor bolt
			case 41 -> 5; // v0.18.11 Mk XIII star laser (Star Cutter, its sentry)
			case 39, 40 -> 3; // v0.17.7 (user) Mk IX pink-red Unibeam / Wrist Lasers (re-sent every 2 ticks while held)
			case 17, 18, 19, 20, 21 -> IronManMk4Visuals.life(kind); // v0.17.7 (user) the Mk IV Hydro's air / eel / tractor / harpoon
			case 60, 61, 62 -> SneakCEraOneVisuals.life(kind); // v0.18.11 (user) the Mk I-V Sneak+C attacks
			default -> 6;
		};
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		MultiBufferSource buffers = ctx.consumers();
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		float now = mc.level.getGameTime() + pt;
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		PoseStack.Pose last = pose.last();

		Iterator<Beam> it = BEAMS.iterator();
		while (it.hasNext()) {
			Beam b = it.next();
			if (now - b.born() > life(b.kind()) + 1) {
				it.remove();
			}
		}
		List<Player> users = new ArrayList<>();
		for (Player p : mc.level.players()) {
			if (IronManAbilityPose.current(p) != null) {
				users.add(p);
			}
		}

		for (int pass = 0; pass < 2; pass++) {
			boolean glow = pass == 0;
			VertexConsumer vc = buffers.getBuffer(glow ? RenderType.debugQuads() : RenderType.lightning());
			for (Beam b : BEAMS) {
				drawBeam(vc, glow, last, b, now, cam);
			}
			IronManPulseBoltClient.draw(vc, glow, last, now, pt, cam); // v0.17.7 Mk VII round (user): the drawn Pulse Bolts
			for (Player p : users) {
				IronManAbilityPose.Play play = IronManAbilityPose.current(p);
				if (play == null) {
					continue;
				}
				float age = IronManAbilityPose.age(play);
				switch (play.anim()) {
					case IronManAbilityFx.BARRIER -> shield(vc, glow, last, p, pt, now, cam);
					case IronManAbilityFx.FLAME -> flame(vc, glow, last, p, pt, now, cam);
					case IronManAbilityFx.PUNCH -> punch(vc, glow, last, p, pt, age, cam);
					case IronManAbilityFx.SONIC_CLAP -> sonicClap(vc, glow, last, p, pt, age, cam);
					case IronManAbilityFx.DASH -> dash(vc, glow, last, p, pt, now, cam);
					// v0.16.7 (user) Era II stage 3: the Mk IX Inferno
					case IronManAbilityFx.MK9_HEAT_DUMP -> heatDump(vc, glow, last, p, pt, age, play.ticks(), cam);
					case IronManAbilityFx.MK9_ERUPTION -> eruption(vc, glow, last, p, pt, age, cam);
					case IronManAbilityFx.MK9_MAGMA_FIST -> magmaFist(vc, glow, last, p, pt, age, cam);
					case IronManAbilityFx.MK9_SIPHON -> siphon(vc, glow, last, p, pt, age, cam);
					// v0.17.7 (user): the Mk IX Inferno moveset -- the Afterburner's hot rings, the Nova's burst rings, the overload charge
					case IronManAbilityFx.MK9I_DASH -> dash(vc, glow, last, p, pt, now, cam);
					case IronManAbilityFx.MK9I_NOVA_BURST -> eruption(vc, glow, last, p, pt, age, cam);
					case IronManAbilityFx.MK9I_OVERLOAD_CHARGE -> mk1Overload(vc, glow, last, p, pt, age, cam);
					// v0.17.7 (user): the Mk I Cave-Forged moveset
					case IronManAbilityFx.MK1_GAUNTLET_SMASH -> mk1Smash(vc, glow, last, p, pt, age, cam);
					case IronManAbilityFx.MK1_FIRE_NOVA -> mk1Nova(vc, glow, last, p, pt, age, cam);
					case IronManAbilityFx.MK1_SCRAP_SHOTGUN -> mk1Muzzle(vc, glow, last, p, pt, age, cam, 1.0f);
					case IronManAbilityFx.MK1_ARM_ROCKET -> mk1Muzzle(vc, glow, last, p, pt, age, cam, 0.6f);
					case IronManAbilityFx.MK1_IRON_SHELL -> mk1Shell(vc, glow, last, p, pt, now, cam);
					case IronManAbilityFx.MK1_OVERLOAD_CHARGE -> mk1Overload(vc, glow, last, p, pt, age, cam);
					case IronManAbilityFx.MK1_SMASH_WINDUP -> mk1Windup(vc, glow, last, p, pt, age, cam);
					// v0.17.7 (user): the Mk III Classic moveset (its overload charge draws like the Mk I's)
					case IronManAbilityFx.MK3_OVERLOAD_CHARGE, IronManAbilityFx.MK4_OVERLOAD_CHARGE -> mk1Overload(vc, glow, last, p, pt, age, cam);
					// v0.17.7 (user): the Mk V Stealth moveset (its overload charge draws like the Mk I's)
					case IronManAbilityFx.MK5_OVERLOAD_CHARGE -> mk1Overload(vc, glow, last, p, pt, age, cam);
					// v0.17.7 (user): the Mk VII Silver Centurion (its overload charge draws like the Mk I's)
					case IronManAbilityFx.MK7_OVERLOAD_CHARGE -> mk1Overload(vc, glow, last, p, pt, age, cam);
					// v0.17.7 (user): the Mk VI Suitcase moveset (its overload charge draws like the Mk I's)
					case IronManAbilityFx.MK6_OVERLOAD_CHARGE -> mk1Overload(vc, glow, last, p, pt, age, cam);
					// v0.17.7 (user): the Mk VIII Space moveset (its overload charge draws like the Mk I's)
					case IronManAbilityFx.MK8S_OVERLOAD_CHARGE -> mk1Overload(vc, glow, last, p, pt, age, cam);
					default -> {
						if (com.projecthero.mod.ironman.ability.era1.sneakc.EraOneSneakC.isPose(play.anim())) {
							SneakCEraOneVisuals.draw(vc, glow, last, p, play.anim(), pt, age, now, cam); // v0.18.11 (user)
						} else if (IronManAbilityFx.isMkThreePose(play.anim())) {
							IronManMk3Visuals.draw(vc, glow, last, p, play.anim(), pt, age, now, cam);
						} else if (IronManAbilityFx.isMkFourPose(play.anim())) {
							IronManMk4Visuals.draw(vc, glow, last, p, play.anim(), pt, age, now, cam); // v0.17.7 (user) Mk IV Hydro
						} else if (IronManAbilityFx.isMkFivePose(play.anim())) {
							IronManMk5Visuals.draw(vc, glow, last, p, play.anim(), pt, age, now, cam);
						} else if (IronManAbilityFx.isMkSevenPose(play.anim())) {
							IronManMk7Visuals.draw(vc, glow, last, p, play.anim(), pt, age, now, cam); // v0.17.7 (user) Mk VII
						} else if (IronManAbilityFx.isMkSixPose(play.anim())) {
							IronManMk6Visuals.draw(vc, glow, last, p, play.anim(), pt, age, now, cam); // v0.17.7 (user) Mk VI
						}
					}
				}
			}
		}
		pose.popPose();
	}

	// ---------------------------------------------------------------- beams

	private static void drawBeam(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Beam b, float now, Vec3 cam) {
		float age = now - b.born();
		float fade = Mth.clamp(1f - age / life(b.kind()), 0f, 1f);
		if (fade <= 0f) {
			return;
		}
		if (com.projecthero.mod.ironman.ability.era1.sneakc.EraOneSneakC.isBeam(b.kind())) {
			SneakCEraOneVisuals.beam(vc, glow, pose, b.a(), b.b(), b.kind(), age, b.born(), cam); // v0.18.11 (user)
			return;
		}
		if (IronManMk4Visuals.owns(b.kind())) {
			// v0.17.7 (user) Mk IV Hydro: the clear air shockwaves, the eel arcs, the tractor beam and the harpoon cable
			IronManMk4Visuals.beam(vc, glow, pose, b.a(), b.b(), b.kind(), age, b.born(), cam);
			return;
		}
		if (b.kind() == com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.BEAM_TRI) {
			IronManMk7Visuals.triBeam(vc, glow, pose, b.a(), b.b(), now, cam); // v0.17.7 (user) Mk VII Tri-Beam Unibeam
			return;
		}
		float width;
		int colour;
		switch (b.kind()) {
			case 1 -> {
				width = 0.34f;
				colour = 0xBFF4FF;
			}
			case 2 -> {
				width = 0.55f;
				colour = 0xD8F8FF;
				fade = 1f;
			}
			case 3 -> {
				width = 0.07f;
				colour = 0xFF2A2A;
				fade = 1f;
			}
			case 4 -> {
				// v0.14.27: Mark III minigun tracer -- a thin hot-yellow streak
				width = 0.045f;
				colour = 0xFFD24A;
			}
			case 5 -> {
				// v0.15.4: the Mark 7's held RED LASER -- a solid, saturated red beam from the wrist
				width = 0.2f;
				colour = 0xFF1A1A;
				fade = 1f;
			}
			// v0.16.1 comic kit beams
			case 6 -> { // pulse bolt -- violet
				width = 0.16f;
				colour = 0xB46CFF;
			}
			case 7 -> { // lamp / headlamp / searchlight -- warm white light
				width = 0.45f;
				colour = 0xFFF2B0;
			}
			case 8 -> { // tractor beam / gravity tether -- teal
				width = 0.22f;
				colour = 0x4AFFD8;
				fade = 1f;
			}
			case 9 -> { // solar beam -- gold-orange
				width = 0.6f;
				colour = 0xFFB030;
			}
			case 10 -> { // stealth low-glow shot -- a dim thin cyan line
				width = 0.06f;
				colour = 0x3A90A0;
			}
			case 11 -> { // Hulkbuster mega-beam / Centurion overcharge -- huge white-blue
				width = 1.1f;
				colour = 0xCDEBFF;
				fade = 1f;
			}
			case 12 -> { // v0.16.7 (user) Mk IX Fire Blast -- a fat orange-red plasma bolt
				width = 0.36f;
				colour = 0xFF5A14;
			}
			case 13 -> { // v0.16.7 (user) Mk VI Wrist Laser -- a thin, hot red cutting beam
				width = 0.1f;
				colour = 0xFF2418;
			}
			case 15 -> { // v0.16.7 (user) Hulkbuster Palm Cannon -- a fat white-gold palm blast
				width = 0.75f;
				colour = 0xFFE9A8;
			}
			case 16 -> { // v0.17.7 round 3 (user) Mk III chest Unibeam -- a thick steady white-blue beam with a slight flicker
				width = 0.62f + 0.05f * Mth.sin(now * 2.3f);
				colour = 0xA8E6FF;
				fade = 1f;
			}
			case 22 -> { // v0.17.7 (user) Mk VI held Wrist Lasers -- thin, hot, steady red cutting beams with a faint shimmer
				width = 0.075f + 0.012f * Mth.sin(now * 3.1f);
				colour = 0xFF3020;
				fade = 1f;
			}
			case 31 -> { // v0.17.7 (user) Mk VIII Solar Lance -- a thin, steady gold beam with a shimmer
				width = 0.11f + 0.015f * Mth.sin(now * 2.7f);
				colour = 0xFFD24A;
				fade = 1f;
			}
			case 32 -> { // v0.17.7 (user) Mk VIII Unibeam -- a thick white-gold chest beam
				width = 0.6f + 0.05f * Mth.sin(now * 2.1f);
				colour = 0xFFE7A0;
				fade = 1f;
			}
			case 33 -> { // v0.17.7 (user) Mk VIII Orbital Strike -- a fat white-gold column from the sky
				width = 1.6f;
				colour = 0xFFE9A8;
			}
			case 34 -> { // v0.17.7 (user) Mk VIII Particle Cannon -- a violet-white bolt
				width = 0.5f;
				colour = 0xC8A0FF;
			}
			case 35 -> { // v0.17.7 (user) Mk VIII Satellite Drone bolt -- a thin gold streak
				width = 0.06f;
				colour = 0xFFD860;
			}
			case 36 -> { // v0.17.7 (user) Mk IX Fire Blast -- a fat orange-pink plasma bolt (the skin's pink-red glow)
				width = 0.34f;
				colour = 0xFF5A6A;
			}
			case 37 -> { // v0.17.7 (user) Mk IX Inferno Stream -- a wide, flickering flamethrower jet, orange into pink
				width = 0.45f + 0.08f * Mth.sin(now * 3.7f) + 0.05f * Mth.sin(now * 5.3f);
				colour = 0xFF6A3C;
				fade = 1f;
			}
			case 38 -> { // v0.17.7 (user) Mk IX Charged Repulsor -- a fat pink-red bolt (its repulsors' colour)
				width = 0.52f;
				colour = 0xFF5A6A;
			}
			case 39 -> { // v0.17.7 (user) Mk IX Unibeam -- a thick steady pink-red chest beam with a slight flicker
				width = 0.62f + 0.05f * Mth.sin(now * 2.3f);
				colour = 0xFF5A6A;
				fade = 1f;
			}
			case 40 -> { // v0.17.7 (user) Mk IX Wrist Lasers -- thin, steady pink-red cutting beams
				width = 0.075f + 0.012f * Mth.sin(now * 3.1f);
				colour = 0xFF4A62;
				fade = 1f;
			}
			case com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.BEAM_STAR -> { // v0.18.11 Mk XIII: a thin blue-white star laser
				width = 0.13f;
				colour = com.projecthero.mod.ironman.ability.era1.EraThreeStarbound.BEAM_STAR_COLOUR;
			}
			case com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.BEAM_RED_REPULSOR -> { // v0.17.7 (user) Mk V: a RED repulsor blast
				width = 0.26f;
				colour = 0xFF2A1E;
			}
			default -> {
				width = 0.2f;
				colour = 0x9FE8FF;
			}
		}
		boolean red = b.kind() == com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.BEAM_RED_REPULSOR;
		// the beam thins as it fades
		float w = width * (0.5f + 0.5f * fade);
		// v0.15.4: the red laser keeps a hot-red core (not white) so it reads unmistakably red (v0.17.7: the Mk V's red blast too)
		BeamDraw.beam(vc, glow, pose, b.a(), b.b(), cam, w, glow ? colour : b.kind() == 5 || b.kind() == 13 || red ? 0xFF8A8A : b.kind() == 12 || b.kind() == 37 ? 0xFFE08A : b.kind() == 36 || b.kind() == 38 || b.kind() == 39 || b.kind() == 40 ? 0xFFD0D8 : 0xFFFFFF, fade);
		// a flare ring at the palm / chest
		if (b.kind() != 3 && b.kind() != 4 && b.kind() != 33 && b.kind() != 35) { // (v0.17.7: not at the Mk VIII's sky / drone end)
			ring(vc, glow, pose, b.a(), b.b().subtract(b.a()).normalize(), width * (1.2f + (1f - fade) * 1.5f), glow ? colour : red ? 0xFFB0A8 : b.kind() >= 38 && b.kind() <= 40 ? 0xFFC8D0 : 0xFFFFFF,
					fade * 0.9f, cam, 16);
		}
	}

	// ---------------------------------------------------------------- shield

	private static void shield(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float now, Vec3 cam) {
		Vec3 look = p.getViewVector(pt);
		Vec3 base = p.getPosition(pt);
		boolean full = isFullBodyShield(p);
		float pulse = 0.85f + 0.15f * Mth.sin(now * 0.5f);
		if (full) {
			// Mark VII: a full-body sphere of hex cells -- drawn as latitude / longitude rings
			Vec3 c = base.add(0, p.getBbHeight() * 0.5, 0);
			double r = 1.7;
			for (int i = 1; i < 6; i++) {
				double lat = -Math.PI / 2 + Math.PI * i / 6;
				ring(vc, glow, pose, c.add(0, Math.sin(lat) * r, 0), new Vec3(0, 1, 0), (float) (Math.cos(lat) * r), 0x7FDFFF,
						0.45f * pulse, cam, 28);
			}
			for (int i = 0; i < 6; i++) {
				double lon = Math.PI * i / 6 + now * 0.02;
				ring(vc, glow, pose, c, new Vec3(Math.cos(lon), 0, Math.sin(lon)), (float) r, 0x7FDFFF, 0.35f * pulse, cam, 28);
			}
			return;
		}
		Vec3 c = base.add(0, p.getBbHeight() * 0.55, 0).add(look.scale(1.1));
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 up = right.cross(look).normalize();
		double r = 1.35;
		// the hexagon's rim and spokes, and a smaller inner hexagon
		Vec3[] outer = hex(c, right, up, r, now * 0.01);
		Vec3[] inner = hex(c, right, up, r * 0.5, -now * 0.015);
		for (int i = 0; i < 6; i++) {
			BeamDraw.segment(vc, pose, outer[i], outer[(i + 1) % 6], cam, 0.06f, 0.06f, glow ? 0x7FDFFF : 0xE0FFFF, 0.8f * pulse, 0.8f * pulse);
			BeamDraw.segment(vc, pose, inner[i], inner[(i + 1) % 6], cam, 0.04f, 0.04f, glow ? 0x7FDFFF : 0xE0FFFF, 0.6f * pulse, 0.6f * pulse);
			BeamDraw.segment(vc, pose, inner[i], outer[i], cam, 0.025f, 0.025f, glow ? 0x7FDFFF : 0xE0FFFF, 0.5f * pulse, 0.5f * pulse);
		}
		if (glow) {
			// the faint fill: wide soft spokes from the centre
			for (int i = 0; i < 6; i++) {
				BeamDraw.segment(vc, pose, c, outer[i].add(outer[(i + 1) % 6]).scale(0.5), cam, 0.55f, 0.55f, 0x40C8FF, 0.16f * pulse, 0.05f);
			}
		}
	}

	private static Vec3[] hex(Vec3 c, Vec3 right, Vec3 up, double r, double turn) {
		Vec3[] out = new Vec3[6];
		for (int i = 0; i < 6; i++) {
			double a = turn + i * Math.PI / 3;
			out[i] = c.add(right.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r));
		}
		return out;
	}

	private static boolean isFullBodyShield(Player p) {
		var chest = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem();
		if (chest instanceof com.projecthero.mod.ironman.item.IronManArmorItem piece) {
			var suit = com.projecthero.mod.ironman.suit.IronManSuits.byId(piece.suitId());
			return suit != null && suit.fullBodyShield();
		}
		return false;
	}

	// ---------------------------------------------------------------- flame

	private static void flame(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float now, Vec3 cam) {
		Vec3 look = p.getViewVector(pt);
		Vec3 right = new Vec3(-look.z, 0, look.x);
		right = right.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 nozzle = p.getEyePosition(pt).add(look.scale(0.7)).add(right.scale(0.35)).add(0, -0.35, 0);
		int tongues = 5;
		// v0.14.28: as long as the suit's stream (Mark 1: 10 blocks, others 6)
		double reach = com.projecthero.mod.ironman.ability.IronManAbilities.flamethrowerReach(
				com.projecthero.mod.ironman.suit.IronManSuits.byId(com.projecthero.mod.ironman.IronManArmor.wornSuitId(p)));
		for (int i = 0; i < tongues; i++) {
			double jitter = Math.sin(now * 1.7 + i * 2.3) * 0.12;
			double len = (reach - 1.0) * (1.0 + Math.sin(now * 2.1 + i) * 0.16);
			Vec3 dir = look.add(right.scale(jitter)).add(0, Math.cos(now * 1.3 + i) * 0.06, 0).normalize();
			Vec3 end = nozzle.add(dir.scale(len));
			if (glow) {
				BeamDraw.segment(vc, pose, nozzle, end, cam, 0.05f, 0.42f, i % 2 == 0 ? 0xFF7A1A : 0xFFB030, 0.4f, 0.0f);
			} else {
				BeamDraw.segment(vc, pose, nozzle, nozzle.add(dir.scale(len * 0.55)), cam, 0.03f, 0.16f, 0xFFE070, 0.8f, 0.0f);
			}
		}
	}

	// ---------------------------------------------------------------- punch

	private static void punch(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, Vec3 cam) {
		if (age < 3f) {
			return; // the wind-up
		}
		float k = Mth.clamp((age - 3f) / 6f, 0f, 1f);
		Vec3 look = p.getViewVector(pt);
		Vec3 fist = p.getEyePosition(pt).add(look.scale(1.3)).add(0, -0.4, 0);
		float fade = 1f - k;
		ring(vc, glow, pose, fist.add(look.scale(k * 0.8)), look, 0.2f + k * 1.5f, glow ? 0x9FE8FF : 0xFFFFFF, fade, cam, 24);
		ring(vc, glow, pose, fist.add(look.scale(k * 0.4)), look, 0.1f + k * 0.9f, glow ? 0xFFC24A : 0xFFFFFF, fade * 0.7f, cam, 20);
	}

	// ---------------------------------------------------------------- v0.14.27 sonic clap / dash

	/** Sonic clap: shock rings rolling out down the 60-degree cone once the hands meet. */
	private static void sonicClap(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, Vec3 cam) {
		if (age < 4f) {
			return; // arms still flung wide
		}
		Vec3 look = p.getViewVector(pt);
		Vec3 hands = p.getEyePosition(pt).add(look.scale(0.9)).add(0, -0.35, 0);
		for (int i = 0; i < 3; i++) {
			float k = Mth.clamp((age - 4f - i * 1.5f) / 8f, 0f, 1f);
			if (k <= 0f) {
				continue;
			}
			double d = k * 12.0;
			float radius = (float) (0.2 + Math.tan(Math.toRadians(30)) * d);
			float fade = 1f - k;
			ring(vc, glow, pose, hands.add(look.scale(d)), look, radius, glow ? 0x9FE8FF : 0xFFFFFF, fade, cam, 28);
		}
	}

	/** Repulsor dash: a ring of repulsor glow round the wearer and a short wake behind. */
	private static void dash(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float now, Vec3 cam) {
		Vec3 centre = p.getPosition(pt).add(0, p.getBbHeight() * 0.5, 0);
		Vec3 motion = p.getDeltaMovement();
		Vec3 dir = motion.lengthSqr() < 1.0e-4 ? p.getViewVector(pt) : motion.normalize();
		float pulse = 0.6f + 0.4f * Mth.sin(now * 1.3f);
		// v0.16.7 (user) Era II: the Mk IX Inferno's Afterburner rings burn orange
		int c = com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves.SUIT.equals(com.projecthero.mod.ironman.IronManArmor.wornSuitId(p)) ? MK9_HOT : 0x7FD8FF;
		ring(vc, glow, pose, centre, dir, 1.2f + 0.2f * pulse, glow ? c : 0xFFFFFF, 0.7f, cam, 24);
		for (int i = 1; i <= 3; i++) {
			ring(vc, glow, pose, centre.subtract(dir.scale(i * 0.9)), dir, 0.9f - i * 0.2f, glow ? c : 0xFFFFFF,
					0.5f - i * 0.12f, cam, 18);
		}
	}

	// ---------------------------------------------------------------- v0.16.7 (user) Era II stage 3: the Mk IX Inferno

	private static final int MK9_HOT = 0xFF5A14;
	private static final int MK9_GOLD = 0xFFC040;

	/**
	 * A Mk IX ring: the shared {@link #ring} drawn thin (in-client check: the shared ring's width grows with its radius, so a
	 * 12-block nova became a block-wide slab across the ground) -- a hot glow band at most {@code 0.3} wide, a thin core.
	 */
	private static void heatRing(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 centre, Vec3 normal, float radius, int colour,
			float alpha, Vec3 cam, int n) {
		if (alpha <= 0.01f || radius <= 0.01f) {
			return;
		}
		Vec3 nrm = normal.normalize();
		Vec3 a = nrm.cross(new Vec3(0, 1, 0));
		if (a.lengthSqr() < 1.0e-6) {
			a = nrm.cross(new Vec3(1, 0, 0));
		}
		a = a.normalize();
		Vec3 b = nrm.cross(a).normalize();
		float w = glow ? Math.min(0.3f, Math.max(0.05f, radius * 0.06f)) : Math.min(0.06f, Math.max(0.015f, radius * 0.02f));
		Vec3 prev = null;
		for (int i = 0; i <= n; i++) {
			double t = i * Math.PI * 2 / n;
			Vec3 pt = centre.add(a.scale(Math.cos(t) * radius)).add(b.scale(Math.sin(t) * radius));
			if (prev != null) {
				BeamDraw.segment(vc, pose, prev, pt, cam, w, w, colour, alpha, alpha);
			}
			prev = pt;
		}
	}

	/**
	 * Heat Dump: once the arms fly open (age 4), three fire rings roll out flat from the chest to the nova radius (it rides
	 * in the pose length: ticks - {@link IronManAbilityFx#MK9_HEAT_DUMP_BASE_TICKS}), a shock ring on the ground, two tilted
	 * rings round the body and a vent column straight up.
	 */
	private static void heatDump(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, int ticks, Vec3 cam) {
		if (age < 4f) {
			// the build-up: a tight hot ring pulsing round the chest
			Vec3 chest = p.getPosition(pt).add(0, p.getBbHeight() * 0.6, 0);
			float k = age / 4f;
			ring(vc, glow, pose, chest, new Vec3(0, 1, 0), 0.9f - k * 0.4f, glow ? MK9_HOT : 0xFFE08A, 0.4f + k * 0.5f, cam, 20);
			return;
		}
		float radius = Mth.clamp(ticks - IronManAbilityFx.MK9_HEAT_DUMP_BASE_TICKS, 4, 12);
		Vec3 base = p.getPosition(pt);
		Vec3 chest = base.add(0, p.getBbHeight() * 0.6, 0);
		for (int i = 0; i < 3; i++) {
			float k = Mth.clamp((age - 4f - i * 1.5f) / 7f, 0f, 1f);
			if (k <= 0f || k >= 1f) {
				continue;
			}
			float fade = 1f - k;
			heatRing(vc, glow, pose, chest, new Vec3(0, 1, 0), 0.4f + radius * k, glow ? (i == 1 ? MK9_GOLD : MK9_HOT) : 0xFFE8A0, fade, cam, 64);
		}
		float g = Mth.clamp((age - 4f) / 6f, 0f, 1f);
		if (g < 1f) {
			heatRing(vc, glow, pose, base.add(0, 0.1, 0), new Vec3(0, 1, 0), 0.5f + radius * 0.8f * g, glow ? MK9_HOT : 0xFFFFFF, (1f - g) * 0.8f, cam, 56);
			ring(vc, glow, pose, chest, new Vec3(1, 0.6, 0), 1.0f + 2.2f * g, glow ? MK9_GOLD : 0xFFFFFF, (1f - g) * 0.7f, cam, 28);
			ring(vc, glow, pose, chest, new Vec3(-0.5, 0.6, 1), 1.0f + 2.2f * g, glow ? MK9_HOT : 0xFFFFFF, (1f - g) * 0.7f, cam, 28);
			// the vent column, shooting up and thinning
			Vec3 top = chest.add(0, 1.0 + 4.0 * g, 0);
			BeamDraw.segment(vc, pose, chest, top, cam, glow ? 0.45f * (1f - g) + 0.1f : 0.15f * (1f - g) + 0.03f, glow ? 0.05f : 0.02f,
					glow ? MK9_HOT : 0xFFE08A, (1f - g) * 0.8f, 0f);
		}
	}

	/** Eruption: once the fists land (age 6), a molten ring rolls out over the ground to 5 blocks, a second one behind it. */
	private static void eruption(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, Vec3 cam) {
		if (age < 6f) {
			return;
		}
		Vec3 base = p.getPosition(pt).add(0, 0.12, 0);
		for (int i = 0; i < 2; i++) {
			float k = Mth.clamp((age - 6f - i * 2f) / 8f, 0f, 1f);
			if (k <= 0f || k >= 1f) {
				continue;
			}
			heatRing(vc, glow, pose, base, new Vec3(0, 1, 0), 0.5f + 4.5f * k, glow ? (i == 0 ? MK9_HOT : MK9_GOLD) : 0xFFE8A0, 1f - k, cam, 48);
		}
	}

	/** Magma Fist: a hot shock ring off the fist once the punch lands (age 3). */
	private static void magmaFist(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, Vec3 cam) {
		if (age < 3f) {
			return;
		}
		float k = Mth.clamp((age - 3f) / 6f, 0f, 1f);
		Vec3 look = p.getViewVector(pt);
		Vec3 fist = p.getEyePosition(pt).add(look.scale(1.3)).add(0, -0.4, 0);
		float fade = 1f - k;
		ring(vc, glow, pose, fist.add(look.scale(k * 0.8)), look, 0.2f + k * 1.6f, glow ? MK9_HOT : 0xFFE08A, fade, cam, 24);
		ring(vc, glow, pose, fist.add(look.scale(k * 0.4)), look, 0.1f + k * 0.9f, glow ? MK9_GOLD : 0xFFFFFF, fade * 0.7f, cam, 20);
	}

	/** Thermal Siphon: rings shrinking into the chest over and over -- heat being drawn in. */
	private static void siphon(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, Vec3 cam) {
		Vec3 chest = p.getPosition(pt).add(0, p.getBbHeight() * 0.6, 0);
		for (int i = 0; i < 3; i++) {
			float k = ((age + i * 2.7f) % 8f) / 8f;
			float alpha = Mth.sin(k * Mth.PI) * 0.8f;
			heatRing(vc, glow, pose, chest, new Vec3(0, 1, 0), 0.3f + (1f - k) * 3.0f, glow ? (i == 1 ? MK9_GOLD : MK9_HOT) : 0xFFE8A0, alpha, cam, 32);
		}
	}

	// ---------------------------------------------------------------- v0.17.7 (user): the Mk I Cave-Forged moveset

	private static final int MK1_HOT = 0xFF7A1E;
	private static final int MK1_DUST = 0xB8A890;
	private static final int MK1_ARC = 0x9FE8FF;

	/** The point on the ground the Gauntlet Smash comes down on: two blocks ahead of the feet, along the body's facing. */
	private static Vec3 smashPoint(Player p, float pt) {
		Vec3 look = p.getViewVector(pt);
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : flat.normalize();
		return p.getPosition(pt).add(flat.scale(1.6)).add(0, 0.08, 0);
	}

	/** Gauntlet Smash: once the fists land (age 4) a dust shock ring and a hot crack ring roll out over the ground to 3 blocks. */
	private static void mk1Smash(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, Vec3 cam) {
		if (age < 4f) {
			return;
		}
		Vec3 at = smashPoint(p, pt);
		for (int i = 0; i < 2; i++) {
			float k = Mth.clamp((age - 4f - i * 1.5f) / 7f, 0f, 1f);
			if (k <= 0f || k >= 1f) {
				continue;
			}
			heatRing(vc, glow, pose, at, new Vec3(0, 1, 0), 0.3f + 2.9f * k, glow ? (i == 0 ? MK1_DUST : MK1_HOT) : 0xFFFFFF, (1f - k) * 0.9f, cam, 44);
		}
		// eight short crack lines radiating out, glowing hot for a moment
		float g = Mth.clamp((age - 4f) / 5f, 0f, 1f);
		if (g < 1f) {
			for (int i = 0; i < 8; i++) {
				double a = Math.PI * 2 * i / 8 + 0.2 * (i % 2);
				Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
				Vec3 end = at.add(dir.scale(0.4 + 2.6 * g));
				BeamDraw.segment(vc, pose, at.add(dir.scale(0.3)), end, cam, glow ? 0.12f : 0.035f, glow ? 0.04f : 0.015f,
						glow ? MK1_HOT : 0xFFE0A0, (1f - g) * 0.9f, 0.1f);
			}
		}
	}

	/** Gauntlet Smash wind-up: a hot ring tightening round the locked fists overhead. */
	private static void mk1Windup(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, Vec3 cam) {
		Vec3 fists = p.getEyePosition(pt).add(0, 0.65 * p.getScale(), 0);
		float k = Mth.clamp(age / 20f, 0f, 1f);
		float pulse = 0.5f + 0.5f * Mth.sin(age * 0.9f);
		heatRing(vc, glow, pose, fists, new Vec3(0, 1, 0), 0.55f - 0.25f * k, glow ? MK1_HOT : 0xFFE8B0, (0.25f + 0.6f * k) * (0.6f + 0.4f * pulse),
				cam, 18);
	}

	/** Fire Nova: once the arms fly open (age 4), two fire rings roll out flat to 5 blocks, a ground shock ring and a heat column. */
	private static void mk1Nova(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, Vec3 cam) {
		Vec3 base = p.getPosition(pt);
		Vec3 chest = base.add(0, p.getBbHeight() * 0.55, 0);
		if (age < 4f) {
			float k = age / 4f;
			ring(vc, glow, pose, chest, new Vec3(0, 1, 0), 0.8f - k * 0.35f, glow ? MK1_HOT : 0xFFE08A, 0.4f + k * 0.5f, cam, 20);
			return;
		}
		float radius = (float) com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves.FIRE_NOVA_RADIUS;
		for (int i = 0; i < 2; i++) {
			float k = Mth.clamp((age - 4f - i * 1.5f) / 7f, 0f, 1f);
			if (k <= 0f || k >= 1f) {
				continue;
			}
			heatRing(vc, glow, pose, i == 0 ? chest : base.add(0, 0.15, 0), new Vec3(0, 1, 0), 0.4f + radius * k,
					glow ? (i == 0 ? MK1_HOT : 0xFFC040) : 0xFFE8A0, (1f - k), cam, 60);
		}
		float g = Mth.clamp((age - 4f) / 6f, 0f, 1f);
		if (g < 1f) {
			Vec3 top = chest.add(0, 0.8 + 3.0 * g, 0);
			BeamDraw.segment(vc, pose, chest, top, cam, glow ? 0.4f * (1f - g) + 0.08f : 0.12f * (1f - g) + 0.03f, glow ? 0.05f : 0.02f,
					glow ? MK1_HOT : 0xFFE08A, (1f - g) * 0.7f, 0f);
		}
	}

	/** Scrap Shotgun / Arm Rocket: a muzzle shock ring off the right hand as it goes off (the first 4 ticks). */
	private static void mk1Muzzle(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, Vec3 cam, float size) {
		if (age > 5f) {
			return;
		}
		float k = Mth.clamp(age / 5f, 0f, 1f);
		Vec3 look = p.getViewVector(pt);
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		Vec3 hand = p.getEyePosition(pt).add(look.scale(0.9)).add(right.scale(0.3)).add(0, -0.35, 0);
		ring(vc, glow, pose, hand.add(look.scale(k * 0.7)), look, (0.15f + k * 0.8f) * size, glow ? MK1_HOT : 0xFFFFFF, (1f - k) * 0.85f, cam, 18);
	}

	/** Iron Shell: a slow grey-steel ring pulsing round the braced body, low and at the chest. */
	private static void mk1Shell(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float now, Vec3 cam) {
		Vec3 base = p.getPosition(pt);
		float pulse = 0.5f + 0.5f * Mth.sin(now * 0.35f);
		heatRing(vc, glow, pose, base.add(0, 0.12, 0), new Vec3(0, 1, 0), 0.85f, glow ? 0xA8B4C0 : 0xFFFFFF, 0.35f + 0.3f * pulse, cam, 28);
		heatRing(vc, glow, pose, base.add(0, p.getBbHeight() * 0.55, 0), new Vec3(0, 1, 0), 0.75f + 0.05f * pulse, glow ? 0x8C98A4 : 0xFFFFFF,
				0.25f + 0.2f * pulse, cam, 28);
	}

	/** Reactor Overload charging: rings shrinking into the chest reactor, faster as the second runs out. */
	private static void mk1Overload(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Player p, float pt, float age, Vec3 cam) {
		Vec3 chest = p.getPosition(pt).add(0, p.getBbHeight() * 0.68, 0).add(p.getViewVector(pt).scale(0.3));
		float speed = 6f - Mth.clamp(age / 16f, 0f, 1f) * 3f;
		for (int i = 0; i < 3; i++) {
			float k = ((age + i * speed / 3f) % speed) / speed;
			float alpha = Mth.sin(k * Mth.PI) * 0.8f;
			Vec3 look = p.getViewVector(pt);
			ring(vc, glow, pose, chest, new Vec3(look.x, 0, look.z).lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : new Vec3(look.x, 0, look.z), 0.1f
					+ (1f - k) * 0.9f, glow ? (i == 1 ? MK1_HOT : MK1_ARC) : 0xFFFFFF, alpha, cam, 20);
		}
	}

	// ---------------------------------------------------------------- shared

	/** A camera-facing-segment ring of {@code n} pieces round {@code centre}, in the plane normal to {@code normal}. */
	private static void ring(VertexConsumer vc, boolean glow, PoseStack.Pose pose, Vec3 centre, Vec3 normal, float radius, int colour,
			float alpha, Vec3 cam, int n) {
		if (alpha <= 0.01f || radius <= 0.01f) {
			return;
		}
		Vec3 nrm = normal.normalize();
		Vec3 a = nrm.cross(new Vec3(0, 1, 0));
		if (a.lengthSqr() < 1.0e-6) {
			a = nrm.cross(new Vec3(1, 0, 0));
		}
		a = a.normalize();
		Vec3 b = nrm.cross(a).normalize();
		float w = glow ? Math.max(0.04f, radius * 0.08f) : Math.max(0.015f, radius * 0.025f);
		Vec3 prev = null;
		for (int i = 0; i <= n; i++) {
			double t = i * Math.PI * 2 / n;
			Vec3 pt = centre.add(a.scale(Math.cos(t) * radius)).add(b.scale(Math.sin(t) * radius));
			if (prev != null) {
				BeamDraw.segment(vc, pose, prev, pt, cam, w, w, colour, alpha, alpha);
			}
			prev = pt;
		}
	}

	/** Entities by id, for callers holding only an id. */
	static Entity byId(int id) {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? null : mc.level.getEntity(id);
	}
}
