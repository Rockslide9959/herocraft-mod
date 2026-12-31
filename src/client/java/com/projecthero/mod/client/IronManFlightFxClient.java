package com.projecthero.mod.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.client.ironman.HulkbusterLocators;
import com.projecthero.mod.client.ironman.IronManFlightPose;
import com.projecthero.mod.client.ironman.IronManFlightPose.Kind;
import com.projecthero.mod.client.ironman.IronManMk3Flight;
import com.projecthero.mod.client.sound.IronManThrusterSoundInstance;
import com.projecthero.mod.ironman.IronManFlightLook;
import com.projecthero.mod.ironman.IronManFlightLook.JetState;
import com.projecthero.mod.ironman.IronManFlightLook.ThrusterStyle;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.14.21 flight revamp -- everything Iron Man flight looks and sounds like, client-side for every flier the client can
 * see (own and others). The server no longer sprays particles at the feet centre; this draws:
 * <ul>
 *   <li><b>Thruster jets at the real nozzles</b> -- each palm and each boot sole, every flight state (hover: short
 *   downward stabilising jets; forward: the boots jet back; sprint / supersonic: long strong jets). Particles every
 *   tick plus, at render time, a fullbright additive glow billboard and a tapering jet ribbon per nozzle. The Mark 1 is
 *   boot rockets only (orange, smoky); Repulsor Boots (no suit) get boot jets only.</li>
 *   <li><b>Take-off burst</b> -- a downward blast from the nozzles, a dust ring on the ground below, ignition sounds.</li>
 *   <li><b>Superhero landing impact</b> -- block debris, dust, a ground shock ring and a heavy slam (no block damage).
 *   Soft landings just power down.</li>
 *   <li><b>Supersonic</b> -- a shockwave ring and boom when the burst engages, then a vapour cone around the body.</li>
 *   <li><b>The thruster loop</b> -- {@link IronManThrusterSoundInstance}, three layers per flier.</li>
 * </ul>
 *
 * <p><b>v0.16.7 (user) VFX upgrade</b> ("upgrade the repulsor flight vfx for the iron man armours"), every flier but the
 * Mk I (its rockets are unchanged), styled per suit by {@link IronManFlightLook#style} / {@link IronManFlightLook#thrustColour}:
 * <ul>
 *   <li>REPULSOR: out of both boots and both palms a white-hot core inside a suit-tinted cone (cyan-blue by default; the
 *   palms full while hovering / braking, backed off in forward flight), a fast short flicker, full-bright tinted thrust
 *   puffs ({@code IronManThrusterParticleClient}) and an exhaust / heat-shimmer trail that stretches with speed;</li>
 *   <li>HYDRO (Mk IV): the same in aqua in the air -- in water a stream of bubbles out of every nozzle (water jets);</li>
 *   <li>AIR (Mk V Stealth): no fire, no glow -- pale translucent air puffs and the faintest shimmer, near-silent;</li>
 *   <li>a stronger take-off burst (a flash at the boots, a tinted ground ring) and a sprint-flight boost burst (a flash and
 *   a ring around the body); hovering low a light dust ripple on the blocks below, skimming water spray and sparks;</li>
 *   <li>the Mk II's X boot hover: boot jets only, smaller, in its gold. First person: the boot jets below you stay drawn,
 *   and the gauntlet's palm repulsor burns brighter while you fly ({@code IronManFirstPersonGauntlets}).</li>
 * </ul>
 * All of it is client-side off the synced flight flag (no packets) and capped per flier per tick.
 *
 * <p><b>v0.17.7 round 4 (user: "remove the particle effects from the repulsor flights")</b>: every particle flight spawned is
 * gone -- thrust / core puffs, Mk I rocket flames / smoke / sparks, exhaust and contrail puffs, the Mk III heat haze and wingtip
 * vortices, the supersonic vapour cone, the take-off / boost / Jet Boost / Flight Boost bursts and cloud rings, ground dust and
 * block bits, water spray / wake / bubbles, the Thruster Pack's puffs. Kept (all drawn geometry, not particles): the jet cones,
 * cores and nozzle glows, the Mk III flame cones / shock diamonds / shimmer sheath / light-trail ribbons, the ignition flashes and
 * the shock rings, plus the sounds. The landing impacts ({@link #landingImpact}, {@link #fallTouchdown}) keep their dust.
 *
 * <p><b>v0.17.7 (user: "Give the mark 3s improved flight to every iron man armour please")</b>: every suit's thrusters are now the
 * Mk III's reactive drawn jets ({@link #renderMk3Jets}: flame cone, white-hot core, shimmer, shock diamonds, nozzle glow and the
 * light-trail ribbons, each nozzle as hard as {@link IronManMk3Flight#thrust} says) in that suit's own style and colour: REPULSOR /
 * HYDRO as the Mk III (the Hydro dimmed underwater, where its bubble wake is {@code IronManMk4HydroClient}'s), AIR (Mk V) a clear,
 * reactive air jet and the faintest trail, ROCKET (the Mk I's rocket hops) fire-coloured cones with a hot yellow core that go dark
 * once the rocket stops burning. The Hulkbuster jets from its body's locators, its back pack burning with the boots; the Mk VIII
 * Flight Boost keeps its two back thrusters. Bare Repulsor Boots keep {@link #renderJets}. Still no particles.
 *
 * <h2>Where the nozzles are</h2>
 * Rederived end to end from the model, not guessed: the same chain {@code LivingEntityRenderer} applies -- yaw
 * {@code 180 - bodyYaw}, the entity scale, {@code PlayerRendererMixin}'s {@code Axis.XP.rotationDegrees(-lean)}, the
 * {@code scale(-1,-1,1)}, the player renderer's {@code 0.9375}, {@code translate(0,-1.501,0)} -- then the limb's own
 * pivot and the very rotations {@link IronManFlightPose#targets} poses it with, then the hand end (px {@code (∓1, 11)},
 * the suit's dilated arm) / boot sole (px {@code (0, 13)}). The jet points along the limb's +Y (out of the hand end /
 * sole). Scaled by {@link Player#getScale()} so the 1.25x Mark 1 lines up.
 */
public final class IronManFlightFxClient {
	private static final SoundEvent TAKEOFF = event("ironman_takeoff");
	private static final SoundEvent TAKEOFF_KICK = event("ironman_takeoff_kick");
	private static final SoundEvent LAND_IMPACT = event("ironman_land_impact");
	private static final SoundEvent LAND_BOOM = event("ironman_land_boom");
	private static final SoundEvent SONIC_BOOM = event("ironman_sonic_boom");
	private static final SoundEvent POWER_DOWN = event("ironman_power_down");

	private static final int PALM_GLOW = 0xBFE6FF;
	private static final int PALM_JET = 0x5AB4FF;
	private static final int BOOT_GLOW = 0xFFE6C4;
	private static final int MK1_JET = 0xFF7020;

	/**
	 * Up to 6 nozzles: 0/1 = right / left boot, 2/3 = right / left palm, 4 / 5 = the Hulkbuster's two shoulder-blade thrusters (v0.17.7, user: no more jet out of its hips) (v0.16.7
	 * (user): drawn as VFX at the body's own locators now that its fx cubes are gone -- {@link HulkbusterLocators}).
	 */
	private static final Vector3f[] POS = { new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f() };
	private static final Vector3f[] DIR = { new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f() };

	/** v0.16.7 (user): a nozzle that always runs full (boots, the Hulkbuster's back pack), not a palm. */
	private static boolean fullJet(int i) {
		return i < 2 || i >= 4;
	}
	private static final float[] LIMBS = new float[12];

	private static final Map<UUID, IronManThrusterSoundInstance[]> SOUNDS = new HashMap<>();
	private static final List<Shock> SHOCKS = new ArrayList<>();
	private static final List<Flash> FLASHES = new ArrayList<>();
	/** v0.16.7 (user): the fliers whose Mk VIII Flight Boost is running (for its kick-in edge). */
	private static final java.util.Set<UUID> BOOSTED = new java.util.HashSet<>();
	/** v0.16.7 (user): when the local player's Flight Boost kicked in (game time), or -1 -- the FOV kick reads it. */
	private static long localBoostStart = -1L;

	/**
	 * v0.16.7 (user): the local player's FOV multiplier from the Mk VIII Flight Boost -- a hard kick out for the first
	 * moment, then a steady widening while it runs (vanilla's own FOV easing smooths both edges).
	 */
	public static float boostFovFactor() {
		Minecraft mc = Minecraft.getInstance();
		if (localBoostStart < 0L || mc.level == null || !BOOSTED.contains(mc.player == null ? null : mc.player.getUUID())) {
			return 1.0f;
		}
		long age = mc.level.getGameTime() - localBoostStart;
		return age < 5 ? 1.16f : 1.08f;
	}

	/** An expanding ring: the supersonic shockwave (in the plane across the flight) or a landing's ground ring. */
	private record Shock(Vec3 center, Vec3 normal, long start, float maxRadius, int life, int rgb, float alpha) {
		Shock(Vec3 center, Vec3 normal, long start, float maxRadius, int life) {
			this(center, normal, start, maxRadius, life, 0xDDEEFF, 0.75f);
		}
	}

	/** v0.16.7 (user): a brief swelling glow -- the take-off / boost ignition at a boot. */
	private record Flash(Vec3 at, long start, float size, int life, int rgb) {
	}

	private IronManFlightFxClient() {
	}

	private static SoundEvent event(String name) {
		return SoundEvent.createVariableRangeEvent(ProjectHeroMod.id(name));
	}

	public static void init() {
		WorldRenderEvents.AFTER_ENTITIES.register(IronManFlightFxClient::render);
	}

	/** v0.16.7 (user): this flier's thruster style (the Mk I's rockets keep their old look). */
	private static ThrusterStyle style(IronManFlightPose.Anim a) {
		return a.shownKind == Kind.BOOTS ? ThrusterStyle.REPULSOR : IronManFlightLook.style(a.suitId);
	}

	// ---------------------------------------------------------------- per tick

	public static void clientTick(Minecraft client) {
		ClientLevel level = client.level;
		IronManFlightPose.tick(level);
		HulkbusterLocators.tick(client); // v0.16.7 (user)
		if (level == null || client.player == null) {
			SOUNDS.clear();
			LIT.clear();
			SHOCKS.clear();
			FLASHES.clear();
			return;
		}
		long now = level.getGameTime();
		SHOCKS.removeIf(s -> now - s.start() > s.life() || now < s.start());
		FLASHES.removeIf(f -> now - f.start() > f.life() || now < f.start());
		SOUNDS.keySet().removeIf(id -> {
			IronManThrusterSoundInstance[] s = SOUNDS.get(id);
			return s == null || s[0].isStopped();
		});

		for (Player player : level.players()) {
			IronManFlightPose.Anim a = IronManFlightPose.anim(player);
			if (a == null) {
				continue;
			}
			if (player.distanceToSqr(client.player) > 128.0 * 128.0) {
				continue;
			}
			// v0.16.7 (user): an invisible flier (the Mk V's Active Camo) shows nothing; v0.18.11: nor does one with only the armour cloaked
			boolean hidden = player.isInvisible() || com.projecthero.mod.ironman.SuitCloak.hides(player);
			if (a.evTakeoff && !hidden) {
				takeoffBurst(level, player, a);
			}
			if (hidden && (a.evHardLand || a.evFallSoft)) {
				// v0.18.11: a cloaked suit comes down without its thud, dust and ring
			} else if (a.evHardLand) {
				landingImpact(level, player);
			} else if (a.evFallSoft) {
				fallTouchdown(level, player, a.landScale); // v0.16.7 (user): a light fall landing
			} else if (a.evSoftLand && !com.projecthero.mod.ironman.IronManArmor.stealthed(player)) { // v0.16.1: Stealth is silent
				level.playLocalSound(player.getX(), player.getY(), player.getZ(), POWER_DOWN, SoundSource.PLAYERS,
						0.55f, 1.0f, false);
			}
			// v0.16.7 (user): the Mk VIII Flight Boost kicking in -- a sonic-boom ring. v0.17.7 (user): now the Mk VIII's Escape Velocity
			// (the shared double-tap sprint boost); its FOV kick is FlightBoostClient's, so none is added here
			boolean boosting = a.flying && com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.escaping(player);
			if (boosting && BOOSTED.add(player.getUUID())) {
				if (!hidden) {
					spaceBoom(level, player, a);
				}
			} else if (!boosting && BOOSTED.remove(player.getUUID()) && player == client.player) {
				localBoostStart = -1L;
			}
			if (!a.flying) {
				// v0.17.7 (all suits): a Mk I rocket hop / Mk II boot-jet glide draws the shared thrusters and their light trails
				if (a.airMove && !hidden && IronManMk3Flight.owns(player)) {
					recordMk3Trail(player, a);
				} else {
					IronManMk3Flight.resetTrail(player);
				}
				continue;
			}
			// v0.17.7 (user): the Mk III's X Jet Boost firing in the air -- a burst back along the jets and a double ring
			IronManMk3Flight.State mk3 = IronManMk3Flight.state(player);
			if (mk3 != null && mk3.evJetBoost && !hidden) {
				jetBoostBurst(level, player, a);
			}
			palmsLighting(level, player);
			if (a.evSupersonic) {
				supersonicBoom(level, player, a, hidden);
			}
			// v0.17.7 round 4 (user: "remove the particle effects from the repulsor flights"): no thrust puffs, exhaust, contrail,
			// vapour cone, heat haze, ground dust / water wake or pack puffs any more -- the drawn jets, glows, light trails and
			// shock rings stay (render pass + SHOCKS / FLASHES)
			if (!hidden) {
				if (a.evBoost) {
					boostBurst(level, player, a);
				}
				if (IronManMk3Flight.owns(player)) {
					recordMk3Trail(player, a); // the light-trail ribbons (drawn, not particles), every suit since the all-suits round
				}
				groundWash(level, player, a);
			}
			IronManThrusterSoundInstance[] sounds = SOUNDS.get(player.getUUID());
			// v0.16.1: the Mark 5 Stealth flies without a roar -- v0.16.7 (user): only a very quiet air whoosh
			boolean quiet = style(a) == ThrusterStyle.AIR;
			if (sounds == null || sounds[0].isStopped()) {
				sounds = quiet
						? new IronManThrusterSoundInstance[] { new IronManThrusterSoundInstance(player, IronManThrusterSoundInstance.Layer.WHOOSH) }
						: new IronManThrusterSoundInstance[] {
								new IronManThrusterSoundInstance(player, IronManThrusterSoundInstance.Layer.ROAR),
								new IronManThrusterSoundInstance(player, IronManThrusterSoundInstance.Layer.WHINE),
								new IronManThrusterSoundInstance(player, IronManThrusterSoundInstance.Layer.WIND) };
				for (IronManThrusterSoundInstance s : sounds) {
					client.getSoundManager().play(s);
				}
				SOUNDS.put(player.getUUID(), sounds);
			}
		}
	}

	/**
	 * v0.17.7 (user: "Iron Man boosting trails for mark 6 doesnt match up properly with the players flight pose"): this flier's nozzles in
	 * WORLD space -- 0/1 right / left boot sole, 2/3 right / left palm -- through the same posed limbs, lean, bank and bob the jets and
	 * the body use, so boost effects drawn on top line up with the flight pose. {@code pos} / {@code dir} (out of the nozzle) are filled
	 * up to their length; returns how many nozzles there are (0 when not flying / air-moving). Render thread only.
	 */
	public static int posedNozzles(Player player, float partial, Vec3[] pos, Vec3[] dir) {
		IronManFlightPose.Anim a = IronManFlightPose.anim(player);
		if (a == null || !(a.flying || a.airMove)) {
			return 0;
		}
		int n = nozzles(player, a, partial);
		double fx = Mth.lerp(partial, player.xo, player.getX());
		double fy = Mth.lerp(partial, player.yo, player.getY());
		double fz = Mth.lerp(partial, player.zo, player.getZ());
		for (int i = 0; i < n && i < pos.length; i++) {
			pos[i] = new Vec3(fx + POS[i].x(), fy + POS[i].y(), fz + POS[i].z());
			if (dir != null && i < dir.length) {
				dir[i] = new Vec3(DIR[i].x(), DIR[i].y(), DIR[i].z());
			}
		}
		return n;
	}

	/**
	 * v0.18.11 (user: "dont make the gauntlet repulsors have flight and vfx if the gauntlets are not equipped yet"): how lit nozzle {@code i}
	 * is, 0..1 -- during a Micro-Repeaters call each boot and each palm only once that very part has locked on (it lights over a few
	 * ticks); always 1 otherwise. Every viewer works it out from the same synced call.
	 */
	public static float lit(Player player, int i, float partial) {
		if (i <= 3 && com.projecthero.mod.ironman.HulkbusterParts.wearing(player)) { // v0.18.11: no jet where the Hulkbuster has lost that limb
			int part = i == 0 ? com.projecthero.mod.ironman.HulkbusterParts.RLEG : i == 1 ? com.projecthero.mod.ironman.HulkbusterParts.LLEG
					: i == 2 ? com.projecthero.mod.ironman.HulkbusterParts.RARM : com.projecthero.mod.ironman.HulkbusterParts.LARM;
			return (com.projecthero.mod.ironman.HulkbusterParts.missingPieces(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)) & 1 << part) != 0 ? 0f : 1f;
		}
		var st = com.projecthero.mod.ironman.suit.MicroRepeaterCall.state(player);
		if (i > 3) {
			return 1f;
		}
		if (st == null) { // (only the boots worn: no jets out of bare hands)
			return (i < 2 ? com.projecthero.mod.ironman.suit.MicroRepeaterCall.bootOn(player, i == 0) : com.projecthero.mod.ironman.suit.MicroRepeaterCall.palmOn(player, i == 2)) ? 1f : 0f;
		}
		var part = switch (i) {
			case 0 -> com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part.RIGHT_BOOT;
			case 1 -> com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part.LEFT_BOOT;
			case 2 -> com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part.RIGHT_GAUNTLET;
			default -> com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part.LEFT_GAUNTLET;
		};
		return !st.on(part) ? 0f : Mth.clamp((player.level().getGameTime() - st.start() + partial - st.timing().arrive(part)) / 5f, 0f, 1f);
	}

	private static final Map<UUID, Integer> LIT = new HashMap<>();

	/** A palm coming alight while flying mid-call: a short kick of its own. */
	private static void palmsLighting(ClientLevel level, Player player) {
		if (com.projecthero.mod.ironman.suit.MicroRepeaterCall.state(player) == null) {
			LIT.remove(player.getUUID());
			return;
		}
		int now = (lit(player, 2, 0f) > 0f ? 1 : 0) | (lit(player, 3, 0f) > 0f ? 2 : 0);
		Integer was = LIT.put(player.getUUID(), now);
		if (was != null && (now & ~was) != 0) {
			level.playLocalSound(player.getX(), player.getY(), player.getZ(), TAKEOFF_KICK, SoundSource.PLAYERS, 0.4f, 1.6f, false);
		}
	}

	/** Fills {@link #POS} (relative to the feet) / {@link #DIR} for this flier's nozzles; returns how many (2 or 4). */
	private static int nozzles(Player player, IronManFlightPose.Anim a, float partial) {
		// v0.16.7 (user): a Hulkbuster jets from its own body's boots, palms and back pack, wherever its clip has them
		if ("mark_8".equals(a.suitId)) {
			HulkbusterLocators.Frame hb = HulkbusterLocators.fresh(player);
			if (hb != null) {
				int[] order = { HulkbusterLocators.BOOT_R, HulkbusterLocators.BOOT_L, HulkbusterLocators.PALM_R, HulkbusterLocators.PALM_L,
						HulkbusterLocators.BACK, HulkbusterLocators.BACK_L };
				for (int i = 0; i < order.length; i++) {
					Vec3 p = hb.pos[order[i]];
					POS[i].set((float) p.x, (float) p.y, (float) p.z);
					DIR[i].set(hb.dir[order[i]]);
				}
				return 6;
			}
		}
		Kind kind = a.flying ? a.kind : a.shownKind;
		IronManFlightPose.targets(a, partial, player.tickCount + partial, LIMBS);
		float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
		float lean = FlightPoseHelper.lean(player, partial);
		float s = player.getScale();
		Matrix4f base = new Matrix4f()
				.rotateY((180.0f - yaw) * Mth.DEG_TO_RAD)
				.scale(s)
				// v0.17.7: the hover bob too (Repulsor Boots / Mk III), as PlayerRendererMixin#leanWhileFlying translates it
				.translate(0.0f, IronManFlightPose.bootsBob(player, partial), 0.0f)
				// v0.15.9: the Repulsor Boots bank, in the same order as PlayerRendererMixin#leanWhileFlying
				.rotateZ(-IronManFlightPose.bootsRoll(player, partial) * Mth.DEG_TO_RAD)
				.rotateX(-lean * Mth.DEG_TO_RAD)
				.scale(-0.9375f, -0.9375f, 0.9375f)
				.translate(0.0f, -1.501f, 0.0f);
		// v0.14.21 round two: bare Repulsor Boots jet from just under the worn boot model's lit sole (RepulsorBootsLayer)
		float sole = kind == Kind.BOOTS ? com.projecthero.mod.client.ironman.RepulsorBootsLayer.SOLE_Y + 0.1f : 13.0f;
		limb(base, -IronManFlightPose.LEG_PIVOT_X, IronManFlightPose.LEG_PIVOT_Y, LIMBS[6], LIMBS[7], LIMBS[8], 0f, sole, 0);
		limb(base, IronManFlightPose.LEG_PIVOT_X, IronManFlightPose.LEG_PIVOT_Y, LIMBS[9], LIMBS[10], LIMBS[11], 0f, sole, 1);
		if (kind == Kind.BOOTS || kind == Kind.MARK_ONE || IronManFlightLook.bootsOnly(a.suitId) || style(a) == ThrusterStyle.ROCKET) {
			return 2; // v0.16.7 (user): the Mk II's boot hover is boots only too (v0.17.7: and the Mk I's rocket hops)
		}
		limb(base, -IronManFlightPose.ARM_PIVOT_X, IronManFlightPose.ARM_PIVOT_Y, LIMBS[0], LIMBS[1], LIMBS[2], -1f, 11f, 2);
		limb(base, IronManFlightPose.ARM_PIVOT_X, IronManFlightPose.ARM_PIVOT_Y, LIMBS[3], LIMBS[4], LIMBS[5], 1f, 11f, 3);
		return 4;
	}

	private static void limb(Matrix4f base, float pivotX, float pivotY, float xRot, float yRot, float zRot, float endX,
			float endY, int slot) {
		Matrix4f m = new Matrix4f(base)
				.translate(pivotX / 16f, pivotY / 16f, 0f)
				.rotate(new Quaternionf().rotationZYX(zRot, yRot, xRot));
		m.transformPosition(endX / 16f, endY / 16f, 0f, POS[slot]);
		m.transformDirection(0f, 1f, 0f, DIR[slot]).normalize();
	}

	private static boolean firstPersonSelf(Minecraft client, Player player) {
		return player == client.getCameraEntity() && client.options.getCameraType().isFirstPerson();
	}

	/** v0.16.7 (user): the Hydro's jets run as water jets while it is in water. */
	private static boolean wet(Player player, ThrusterStyle st) {
		return st == ThrusterStyle.HYDRO && player.isInWater();
	}

	/**
	 * v0.16.7 (user): hovering / skimming low over the ground, a faint ripple ring spreading on the blocks below now and then,
	 * strongest right over the surface. v0.17.7 round 4 (user): the dust puffs, block bits, water spray, sparks and the Mk III's
	 * water wake (all particles) are gone; only this drawn ring is left.
	 */
	private static void groundWash(ClientLevel level, Player player, IronManFlightPose.Anim a) {
		ThrusterStyle st = style(a);
		if (st == ThrusterStyle.ROCKET || player.isInWater() || (player.tickCount + (player.getId() & 7)) % 8 != 0) {
			return;
		}
		Vec3 feet = player.position();
		BlockHitResult hit = level.clip(new ClipContext(feet, feet.add(0, -IronManFlightLook.GROUND_WASH_HEIGHT, 0),
				ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
		// not on water: the glow pass is drawn before the water, whose surface it would punch a dark hole in
		if (hit.getType() != HitResult.Type.BLOCK || level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
			return;
		}
		float wash = IronManFlightLook.groundWash(feet.y - hit.getLocation().y);
		if (IronManFlightLook.bootsOnly(a.suitId) || a.shownKind == Kind.BOOTS) {
			wash *= 0.6f;
		}
		if (IronManMk3Flight.owns(player)) {
			// the Mk III's ground blast follows its thrust (a launch or a landing flare blasts the ground, a light hover barely stirs it)
			float time = level.getGameTime();
			float push = 0f;
			for (int i = 0; i < 4; i++) {
				push += 0.25f * IronManMk3Flight.thrust(player, i, 1f, time) * lit(player, i, 1f);
			}
			wash = Math.min(1.4f, wash * (0.55f + 0.5f * push));
		}
		if (wash <= 0.02f) {
			return;
		}
		float s = player.getScale();
		int rgb = st == ThrusterStyle.AIR ? 0xE8ECEF : IronManFlightLook.thrustColour(a.suitId);
		float alpha = (st == ThrusterStyle.AIR ? 0.1f : 0.3f) * wash;
		SHOCKS.add(new Shock(new Vec3(feet.x, hit.getLocation().y + 0.07, feet.z), new Vec3(0, 1, 0), level.getGameTime(),
				(1.2f + 1.6f * wash) * s, 14, rgb, alpha));
	}

	private static void takeoffBurst(ClientLevel level, Player player, IronManFlightPose.Anim a) {
		boolean boots = a.kind == Kind.BOOTS;
		ThrusterStyle st = style(a);
		boolean silent = com.projecthero.mod.ironman.IronManArmor.stealthed(player) || st == ThrusterStyle.AIR; // the Mk V Stealth
		if (!silent) {
			level.playLocalSound(player.getX(), player.getY(), player.getZ(), TAKEOFF, SoundSource.PLAYERS,
					boots ? 0.6f : 0.9f, boots ? 1.25f : 1.0f, false);
		} else {
			// v0.16.7 (user): the Stealth's lift-off is one soft rush of air
			level.playLocalSound(player.getX(), player.getY(), player.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.18f, 1.7f, false);
		}
		if (!boots && !silent) {
			level.playLocalSound(player.getX(), player.getY(), player.getZ(), TAKEOFF_KICK, SoundSource.PLAYERS,
					0.7f, a.kind == Kind.MARK_ONE ? 0.75f : 1.0f, false);
		}
		int count = nozzles(player, a, 1.0f);
		float scale = player.getScale() * IronManFlightLook.jetScale(a.suitId);
		int tint = IronManFlightLook.thrustColour(a.suitId);
		boolean wet = wet(player, st);
		// v0.17.7 round 4 (user): no ignition sparks / flames / bubbles / dust ring any more -- only the drawn boot flashes and
		// the ground shock ring
		// v0.18.11: caught in the air by the first parts of a called suit: the jets simply light, no flash
		boolean caught = player.hasAttached(com.projecthero.mod.attachment.ModAttachments.MICRO_REPEATER_CALL);
		for (int i = 0; i < Math.min(count, 2); i++) {
			Vector3f p = POS[i];
			Vector3f d = DIR[i];
			if (!caught && st != ThrusterStyle.ROCKET && st != ThrusterStyle.AIR && !wet) {
				FLASHES.add(new Flash(new Vec3(player.getX() + p.x(), player.getY() + p.y(), player.getZ() + p.z()).add(d.x() * 0.1, d.y() * 0.1,
						d.z() * 0.1), level.getGameTime(), 0.55f * scale, 7, tint));
			}
		}
		Vec3 feet = player.position();
		BlockHitResult hit = level.clip(new ClipContext(feet, feet.add(0, -4.0, 0), ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, player));
		if (hit.getType() != HitResult.Type.BLOCK) {
			return;
		}
		double gy = hit.getLocation().y + 0.08;
		if (st != ThrusterStyle.ROCKET) {
			// v0.16.7 (user): the take-off shock ring on the ground
			SHOCKS.add(new Shock(new Vec3(feet.x, gy, feet.z), new Vec3(0, 1, 0), level.getGameTime(), (boots ? 1.8f : 2.8f) * scale, 12,
					st == ThrusterStyle.AIR ? 0xE8ECEF : tint, st == ThrusterStyle.AIR ? 0.18f : 0.6f));
		}
	}

	/** v0.16.7 (user): sprint-flight kicking in -- a flash at the boots, a burst back along the jets and a ring round the body. */
	private static void boostBurst(ClientLevel level, Player player, IronManFlightPose.Anim a) {
		ThrusterStyle st = style(a);
		if (st == ThrusterStyle.ROCKET) {
			return;
		}
		boolean wet = wet(player, st);
		if (st == ThrusterStyle.AIR) {
			level.playLocalSound(player.getX(), player.getY(), player.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.12f, 1.9f, false);
		} else {
			level.playLocalSound(player.getX(), player.getY(), player.getZ(), TAKEOFF_KICK, SoundSource.PLAYERS, 0.45f, 1.35f, false);
		}
		int count = Math.min(2, nozzles(player, a, 1.0f));
		float scale = player.getScale() * IronManFlightLook.jetScale(a.suitId);
		int tint = IronManFlightLook.thrustColour(a.suitId);
		// v0.17.7 round 4 (user): the burst of thrust puffs is gone -- the drawn boot flashes and the ring stay
		for (int i = 0; i < count; i++) {
			Vector3f p = POS[i];
			if (st != ThrusterStyle.AIR && !wet) {
				FLASHES.add(new Flash(new Vec3(player.getX() + p.x(), player.getY() + p.y(), player.getZ() + p.z()), level.getGameTime(),
						0.45f * scale, 6, tint));
			}
		}
		Vec3 dir = travel(player, a);
		Vec3 centre = player.position().add(bodyCentre(player, 1.0f)).subtract(dir.scale(0.7 * player.getScale()));
		SHOCKS.add(new Shock(centre, dir, level.getGameTime(), 1.6f * scale, 9, st == ThrusterStyle.AIR ? 0xE8ECEF : tint,
				st == ThrusterStyle.AIR ? 0.14f : 0.55f));
	}

	private static void landingImpact(ClientLevel level, Player player) {
		RandomSource r = level.random;
		Vec3 feet = player.position();
		float s = player.getScale();
		level.playLocalSound(feet.x, feet.y, feet.z, LAND_IMPACT, SoundSource.PLAYERS, 1.0f, 1.0f, false);
		level.playLocalSound(feet.x, feet.y, feet.z, LAND_BOOM, SoundSource.PLAYERS, 0.5f, 1.0f, false);
		BlockState ground = level.getBlockState(player.blockPosition().below());
		boolean debris = !ground.isAir() && ground.getRenderShape() != RenderShape.INVISIBLE;
		for (int i = 0; i < 28; i++) {
			double ang = (Math.PI * 2 * i) / 28 + r.nextDouble() * 0.15;
			double cx = Math.cos(ang);
			double cz = Math.sin(ang);
			level.addParticle(ParticleTypes.POOF, feet.x + cx * 0.5, feet.y + 0.1, feet.z + cz * 0.5,
					cx * 0.3, 0.02, cz * 0.3);
			if (debris) {
				level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), feet.x + cx * 0.7, feet.y + 0.1,
						feet.z + cz * 0.7, cx * 0.25, 0.2 + r.nextDouble() * 0.15, cz * 0.25);
			}
		}
		level.addParticle(ParticleTypes.EXPLOSION, feet.x, feet.y + 0.3, feet.z, 0, 0, 0);
		// the fist hits right in front of the right knee -- a little crater puff there
		level.addParticle(ParticleTypes.DUST_PLUME, feet.x, feet.y + 0.1, feet.z, 0, 0.05, 0);
		SHOCKS.add(new Shock(new Vec3(feet.x, feet.y + 0.06, feet.z), new Vec3(0, 1, 0), level.getGameTime(), 3.4f * s, 10));
	}

	/**
	 * v0.16.7 (user): a light fall landing ({@code scale} 0.3..0.75 of the full one) -- the boots thump down: a smaller
	 * dust ring and a few kicked-up bits of the ground, a muffled impact, a faint shock ring for the bigger drops.
	 */
	private static void fallTouchdown(ClientLevel level, Player player, float scale) {
		RandomSource r = level.random;
		Vec3 feet = player.position();
		float s = player.getScale();
		level.playLocalSound(feet.x, feet.y, feet.z, LAND_IMPACT, SoundSource.PLAYERS, 0.35f + 0.5f * scale, 1.15f - 0.2f * scale, false);
		BlockState ground = level.getBlockState(player.blockPosition().below());
		boolean debris = !ground.isAir() && ground.getRenderShape() != RenderShape.INVISIBLE;
		int n = 10 + Math.round(14 * scale);
		for (int i = 0; i < n; i++) {
			double ang = (Math.PI * 2 * i) / n + r.nextDouble() * 0.2;
			double cx = Math.cos(ang);
			double cz = Math.sin(ang);
			// a low ring of dust rolling out along the ground (white smoke stays small and low, unlike the slam's poofs)
			level.addParticle(ParticleTypes.WHITE_SMOKE, feet.x + cx * 0.4, feet.y + 0.05, feet.z + cz * 0.4,
					cx * (0.08 + 0.1 * scale), 0.0, cz * (0.08 + 0.1 * scale));
			if (debris && i % 2 == 0) {
				level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), feet.x + cx * 0.5, feet.y + 0.1,
						feet.z + cz * 0.5, cx * 0.15, 0.12 + r.nextDouble() * 0.1, cz * 0.15);
			}
		}
		if (scale > 0.5f) {
			SHOCKS.add(new Shock(new Vec3(feet.x, feet.y + 0.06, feet.z), new Vec3(0, 1, 0), level.getGameTime(), 2.0f * s * scale, 8));
		}
	}

	private static Vec3 travel(Player player, IronManFlightPose.Anim a) {
		Vec3 v = new Vec3(a.vx, a.vy, a.vz);
		return v.lengthSqr() > 0.01 ? v.normalize() : player.getLookAngle();
	}

	/** Body centre (relative to feet) -- the model's mid-torso point through the same lean / scale chain. */
	private static Vec3 bodyCentre(Player player, float partial) {
		float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
		float lean = FlightPoseHelper.lean(player, partial);
		Vector3f c = new Matrix4f()
				.rotateY((180.0f - yaw) * Mth.DEG_TO_RAD)
				.scale(player.getScale())
				.rotateX(-lean * Mth.DEG_TO_RAD)
				.scale(-0.9375f, -0.9375f, 0.9375f)
				.translate(0.0f, -1.501f, 0.0f)
				.transformPosition(0f, 6f / 16f, 0f, new Vector3f());
		return new Vec3(c.x(), c.y(), c.z());
	}

	private static void supersonicBoom(ClientLevel level, Player player, IronManFlightPose.Anim a, boolean hidden) {
		if (player != Minecraft.getInstance().player && com.projecthero.mod.ironman.SuitCloak.hides(player)) {
			return; // v0.18.11: only the wearer hears a cloaked suit break the sound barrier
		}
		Vec3 dir = travel(player, a);
		Vec3 centre = player.position().add(bodyCentre(player, 1.0f)).add(dir.scale(0.8));
		level.playLocalSound(centre.x, centre.y, centre.z, SONIC_BOOM, SoundSource.PLAYERS, 1.0f, 1.0f, false);
		level.playLocalSound(centre.x, centre.y, centre.z, LAND_BOOM, SoundSource.PLAYERS, 0.6f, 0.8f, false);
		if (hidden) {
			return; // heard, not seen
		}
		SHOCKS.add(new Shock(centre, dir, level.getGameTime(), 5.0f * player.getScale(), 12)); // round 4: the ring only, no cloud burst
	}

	/**
	 * v0.16.7 (user): the Mk VIII Flight Boost kicking in -- a double sonic-boom ring across the flight just behind the
	 * suit (a wide white one and a tighter suit-tinted one), a burst of vapour flung out round it, ignition flashes at
	 * both boots and the boom.
	 */
	private static void spaceBoom(ClientLevel level, Player player, IronManFlightPose.Anim a) {
		Vec3 dir = travel(player, a);
		float s = player.getScale();
		Vec3 centre = player.position().add(bodyCentre(player, 1.0f)).subtract(dir.scale(0.4 * s));
		level.playLocalSound(centre.x, centre.y, centre.z, SONIC_BOOM, SoundSource.PLAYERS, 1.1f, 1.15f, false);
		level.playLocalSound(centre.x, centre.y, centre.z, TAKEOFF_KICK, SoundSource.PLAYERS, 0.7f, 0.8f, false);
		int tint = IronManFlightLook.thrustColour(a.suitId);
		long now = level.getGameTime();
		SHOCKS.add(new Shock(centre, dir, now, 6.0f * s, 14, 0xF2F8FF, 0.85f));
		SHOCKS.add(new Shock(centre.subtract(dir.scale(0.6 * s)), dir, now, 3.6f * s, 10, tint, 0.7f)); // round 4: no vapour burst
		int count = Math.min(2, nozzles(player, a, 1.0f));
		for (int i = 0; i < count; i++) {
			Vector3f p = POS[i];
			FLASHES.add(new Flash(new Vec3(player.getX() + p.x(), player.getY() + p.y(), player.getZ() + p.z()), now, 0.7f * s, 8, tint));
		}
	}

	/**
	 * v0.16.7 (user): the Mk VIII Flight Boost's two back thrusters -- just behind the shoulder blades, firing straight
	 * back along the flight (relative to the feet). Fills {@code out} (2 positions) and returns the jet direction.
	 */
	private static Vec3 backNozzles(Player player, IronManFlightPose.Anim a, float partial, Vec3[] out) {
		Vec3 dir = travel(player, a);
		float s = player.getScale();
		Vec3 c = bodyCentre(player, partial);
		Vec3 side = dir.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 up = side.cross(dir).normalize();
		Vec3 base = c.add(up.scale(0.22 * s)).subtract(dir.scale(0.2 * s));
		out[0] = base.add(side.scale(0.14 * s));
		out[1] = base.subtract(side.scale(0.14 * s));
		return dir.scale(-1.0);
	}

	/** Two unit vectors perpendicular to {@code n} and each other. */
	private static Vec3[] basis(Vec3 n) {
		Vec3 helper = Math.abs(n.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
		Vec3 u = n.cross(helper).normalize();
		Vec3 v = n.cross(u).normalize();
		return new Vec3[] { u, v };
	}

	// ---------------------------------------------------------------- v0.17.7 (user): the Mk III's reactive thrusters

	/** Beyond this distance (blocks) a Mk III flier's light trails and shimmer are not drawn. */
	private static final double MK3_LOD_FAR = 64.0;
	private static final double[] MK3_NOZZLES = new double[12];

	/**
	 * v0.17.7 round 4 (user: "remove the particle effects from the repulsor flights"): the Mk III used to throw reactive thrust puffs,
	 * a heat shimmer haze, a vapour contrail and wingtip vortices here -- all particles, all gone. What is left is recording where each
	 * nozzle has been, for the light-trail ribbons the render pass draws ({@link #renderMk3Jets}).
	 */
	private static void recordMk3Trail(Player player, IronManFlightPose.Anim a) {
		nozzles(player, a, 1.0f);
		for (int i = 0; i < 4; i++) {
			MK3_NOZZLES[i * 3] = player.getX() + POS[i].x();
			MK3_NOZZLES[i * 3 + 1] = player.getY() + POS[i].y();
			MK3_NOZZLES[i * 3 + 2] = player.getZ() + POS[i].z();
		}
		if (a.speed > 4.0) {
			IronManMk3Flight.resetTrail(player); // a teleport, not flight
		}
		IronManMk3Flight.recordTrail(player, MK3_NOZZLES);
	}

	/** v0.17.7 (user): the Mk III's X Jet Boost firing mid-flight -- the sprint burst plus a wide white ring and a tight tinted one. */
	private static void jetBoostBurst(ClientLevel level, Player player, IronManFlightPose.Anim a) {
		boostBurst(level, player, a);
		Vec3 dir = travel(player, a);
		float s = player.getScale();
		Vec3 centre = player.position().add(bodyCentre(player, 1.0f)).subtract(dir.scale(0.5 * s));
		long now = level.getGameTime();
		int tint = IronManFlightLook.thrustColour(a.suitId);
		SHOCKS.add(new Shock(centre, dir, now, 3.8f * s, 12, 0xF2F8FF, 0.6f));
		SHOCKS.add(new Shock(centre.subtract(dir.scale(0.5 * s)), dir, now, 2.2f * s, 9, tint, 0.7f)); // round 4: no vapour flung out
	}

	/**
	 * v0.17.7 (user): the Mk III's thrusters drawn -- each a white-hot core inside a suit-tinted flame cone whose length and brightness
	 * follow {@link IronManMk3Flight#thrust} (and stretch with speed), a wobbling heat-shimmer sheath, shock diamonds in a jet burning
	 * hard (sprint, the Jet Boost, a launch, a brake), a nozzle glow, and a light trail ribbon along where the nozzle has been (so it
	 * curves through turns and stretches with speed). Past {@link #MK3_LOD_FAR} blocks: no trail, no shimmer.
	 */
	private static void renderMk3Jets(Minecraft client, VertexConsumer vc, PoseStack.Pose pose, Player player, IronManFlightPose.Anim a,
			ThrusterStyle st, int count, double fx, double fy, double fz, Vec3 cam, Vector3f left, Vector3f up, float time, float partial) {
		boolean fp = firstPersonSelf(client, player);
		float s = player.getScale();
		float scale = s * IronManFlightLook.jetScale(a.suitId);
		int tint = IronManFlightLook.thrustColour(a.suitId);
		boolean wet = player.isInWater();
		boolean far = player.distanceToSqr(cam) > MK3_LOD_FAR * MK3_LOD_FAR;
		float stretch = 1f + 0.3f * (float) Math.min(a.speed, 1.8);
		IronManMk3Flight.State ms = IronManMk3Flight.state(player);
		boolean air = st == ThrusterStyle.AIR;
		boolean rocket = st == ThrusterStyle.ROCKET;
		// v0.17.7 (all suits): the Mk I's rocket burns a hot yellow-white in its fire, everything else white-hot
		int core = rocket ? 0xFFE9B0 : 0xFFFFFF;
		// the Mk VIII Flight Boost: its two back thrusters, as before
		if (BOOSTED.contains(player.getUUID()) && !air && !wet && !fp) {
			float bt = 0.5f * (IronManMk3Flight.thrust(player, 0, partial, time) + IronManMk3Flight.thrust(player, 1, partial, time));
			renderBackThrusters(vc, pose, player, a, 0.78f * scale * Math.max(1f, bt) * stretch, scale, tint, fx, fy, fz, cam, left, up, time,
					partial);
		}
		for (int i = 0; i < count; i++) {
			boolean boot = fullJet(i);
			if (fp && !boot) {
				continue;
			}
			Vector3f p = POS[i];
			Vector3f d = DIR[i];
			// nozzle 4 (the Hulkbuster's back pack) burns with the boots
			float t = i < 4 ? IronManMk3Flight.thrust(player, i, partial, time)
					: 0.5f * (IronManMk3Flight.thrust(player, 0, partial, time) + IronManMk3Flight.thrust(player, 1, partial, time));
			t *= lit(player, i, partial); // v0.18.11: no jet, glow or trail where the armour isn't on yet
			if (t < 0.05f) {
				continue; // dark: the Mk I's rocket has stopped burning
			}
			float f = IronManFlightLook.flicker(time, i);
			Vec3 at = new Vec3(fx + p.x() + d.x() * 0.03, fy + p.y() + d.y() * 0.03, fz + p.z() + d.z() * 0.03);
			Vec3 dv = new Vec3(d.x(), d.y(), d.z());
			float l = 0.78f * scale * t * f * stretch * (boot ? 1f : 0.85f) * (rocket ? 1.15f : 1f);
			float am = Math.min(1f, 0.5f + 0.32f * t) * (wet ? 0.45f : 1f) * (fp ? 0.75f : 1f);
			if (air) {
				// the Mk V Stealth: a clear, reactive jet of air -- the faintest shimmer, no flame, no core, no glow
				BeamDraw.segment(vc, pose, at, at.add(dv.scale(l * 1.25)), cam, 0.035f * scale, 0.13f * scale * (0.8f + 0.2f * Math.min(t, 2f)),
						IronManFlightLook.AIR_THRUST, 0.07f * f * Math.min(1.3f, t), 0f);
				if (!far && i < 4) {
					mk3Trail(vc, pose, player, a, ms, i, boot, at, cam, scale, s, IronManFlightLook.AIR_THRUST, 0.16f * am, false, partial);
				}
				continue;
			}
			float wd = (0.85f + 0.2f * Math.min(t, 2f)) * f;
			Vec3 mid = at.add(dv.scale(l * 0.36));
			Vec3 end = at.add(dv.scale(l));
			// the flame cone: a wide soft sheath, then a narrower brighter body, both widening out of the nozzle and tapering away
			BeamDraw.segment(vc, pose, at, mid, cam, 0.08f * scale * wd, 0.18f * scale * wd, tint, 0.3f * am, 0.22f * am);
			BeamDraw.segment(vc, pose, mid, end, cam, 0.18f * scale * wd, 0.02f * scale, tint, 0.22f * am, 0f);
			BeamDraw.segment(vc, pose, at, mid, cam, 0.05f * scale * wd, 0.095f * scale * wd, tint, 0.75f * am, 0.55f * am);
			BeamDraw.segment(vc, pose, mid, at.add(dv.scale(l * 0.8)), cam, 0.095f * scale * wd, 0.012f * scale, tint, 0.55f * am, 0f);
			// the white-hot core, longer the harder it burns
			BeamDraw.segment(vc, pose, at, at.add(dv.scale(l * (0.4f + 0.12f * Math.min(t, 2f)))), cam, 0.038f * scale * wd, 0.008f * scale, core,
					am, 0f);
			if (!far && !wet) {
				// heat shimmer: two faint sheaths wobbling either side of the flame
				Vec3[] b = basis(dv);
				for (int k = 0; k < 2; k++) {
					float wob = Mth.sin(time * (6.3f + k * 2.1f) + i * 1.9f) * 0.035f * scale * (0.6f + 0.4f * t);
					Vec3 off = b[k].scale(wob);
					BeamDraw.segment(vc, pose, at.add(off), at.add(dv.scale(l * 1.15)).add(off.scale(2.5)), cam, 0.06f * scale, 0.2f * scale,
							0xFFF6EC, 0.06f * am, 0f);
				}
			}
			// shock diamonds: bright knots strung along a jet burning hard
			float dia = rocket ? 0f : Mth.clamp((t - 1.1f) / 0.6f, 0f, 1f);
			if (dia > 0f && !wet) {
				for (int k = 0; k < 3; k++) {
					float at01 = 0.26f + 0.19f * k;
					Vec3 c = at.add(dv.scale(l * at01));
					float fade = dia * (1f - 0.28f * k) * am;
					glow(vc, pose, c, left, up, (0.075f - 0.012f * k) * scale * f, 0xFFFFFF, 0.8f * fade);
					glow(vc, pose, c, left, up, (0.16f - 0.02f * k) * scale * f, tint, 0.4f * fade);
				}
			}
			// the nozzle glow: a hot white centre in a soft coloured halo, both swelling with the thrust
			glow(vc, pose, at, left, up, 0.12f * scale * f * (0.75f + 0.25f * Math.min(t, 2f)) * (boot ? 1f : 0.85f), core, 0.95f * am);
			glow(vc, pose, at, left, up, 0.38f * scale * f * (0.65f + 0.35f * Math.min(t, 2f)) * (boot ? 1f : 0.8f), tint, 0.5f * am);

			// the light trail: a ribbon back along where this nozzle has been (not the Hulkbuster's back pack: no history kept for it)
			if (!far && !wet && i < 4) {
				mk3Trail(vc, pose, player, a, ms, i, boot, at, cam, scale, s, tint, am, true, partial);
			}
		}
	}

	/**
	 * The light trail of nozzle {@code i}: a ribbon back along where it has been, fading over a length that grows with speed (about
	 * 1.5 blocks cruising slowly .. 4.7 flat out), not the whole history. {@code hot}: a white inner line near the nozzle.
	 */
	private static void mk3Trail(VertexConsumer vc, PoseStack.Pose pose, Player player, IronManFlightPose.Anim a, IronManMk3Flight.State ms,
			int i, boolean boot, Vec3 at, Vec3 cam, float scale, float s, int tint, float am, boolean hot, float partial) {
		boolean trailOn = boot ? a.speed > 0.12 : a.speed > 0.55 || (ms != null && IronManMk3Flight.sprint(player, partial) > 0.3f);
		if (ms == null || !trailOn || ms.trailCount < 3) {
			return;
		}
		int nPts = ms.trailCount - 1; // the newest sample is a tick ahead of the drawn nozzle
		Vec3 prev = at;
		float wHead = (boot ? 0.075f : 0.05f) * scale;
		float aHead = (boot ? 0.42f : 0.3f) * am * (float) Mth.clamp((a.speed - 0.1) / 0.5, 0.0, 1.0);
		double maxLen = (boot ? 1.0 : 0.6) * (1.2 + 2.2 * Math.min(a.speed, 1.6)) * s;
		double run = 0.0;
		for (int k = 1; k <= nPts && run < maxLen; k++) {
			int idx = Math.floorMod(ms.trailHead - 1 - k, IronManMk3Flight.TRAIL) * 3;
			Vec3 q = new Vec3(ms.trail[i][idx], ms.trail[i][idx + 1], ms.trail[i][idx + 2]);
			double seg = q.distanceTo(prev);
			if (seg < 1.0e-4) {
				continue;
			}
			if (run + seg > maxLen) {
				q = prev.add(q.subtract(prev).scale((maxLen - run) / seg));
				seg = maxLen - run;
			}
			float u0 = (float) (run / maxLen);
			run += seg;
			float u1 = (float) Math.min(1.0, run / maxLen);
			float a0 = aHead * (1f - u0) * (1f - u0);
			float a1 = aHead * (1f - u1) * (1f - u1);
			BeamDraw.segment(vc, pose, prev, q, cam, wHead * (1f - u0 * 0.7f), wHead * (1f - u1 * 0.7f), tint, a0, a1);
			if (hot && u0 < 0.4f) {
				BeamDraw.segment(vc, pose, prev, q, cam, wHead * 0.3f * (1f - u0), wHead * 0.3f * (1f - u1), 0xFFFFFF, a0 * 0.8f, a1 * 0.8f);
			}
			prev = q;
		}
	}

	/** v0.16.7 (user): the Mk VIII Flight Boost's two back thrusters (flame cone, core and glow), {@code len} long. */
	private static void renderBackThrusters(VertexConsumer vc, PoseStack.Pose pose, Player player, IronManFlightPose.Anim a, float len, float scale,
			int tint, double fx, double fy, double fz, Vec3 cam, Vector3f left, Vector3f up, float time, float partial) {
		Vec3[] nz = new Vec3[2];
		Vec3 bd = backNozzles(player, a, partial, nz);
		for (int k = 0; k < 2; k++) {
			float f = IronManFlightLook.flicker(time, 6 + k);
			Vec3 at = new Vec3(fx + nz[k].x, fy + nz[k].y, fz + nz[k].z);
			float l = len * 0.85f * f;
			Vec3 mid = at.add(bd.scale(l * 0.38));
			BeamDraw.segment(vc, pose, at, mid, cam, 0.09f * scale * f, 0.2f * scale * f, tint, 0.4f, 0.28f);
			BeamDraw.segment(vc, pose, mid, at.add(bd.scale(l)), cam, 0.2f * scale * f, 0.02f * scale, tint, 0.28f, 0f);
			BeamDraw.segment(vc, pose, at, at.add(bd.scale(l * 0.6)), cam, 0.05f * scale * f, 0.01f * scale, 0xFFFFFF, 1f, 0f);
			glow(vc, pose, at, left, up, 0.16f * scale * f, 0xFFFFFF, 1f);
			glow(vc, pose, at, left, up, 0.55f * scale * f, tint, 0.6f);
		}
	}

	// ---------------------------------------------------------------- render

	private static void render(WorldRenderContext context) {
		Minecraft client = Minecraft.getInstance();
		ClientLevel level = client.level;
		PoseStack poseStack = context.matrixStack();
		MultiBufferSource consumers = context.consumers();
		if (level == null || poseStack == null || consumers == null) {
			return;
		}
		Camera camera = context.camera();
		Vec3 cam = camera.getPosition();
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		List<Player> fliers = new ArrayList<>();
		for (Player player : level.players()) {
			IronManFlightPose.Anim a = IronManFlightPose.anim(player);
			// v0.17.7 (all suits): the Mk I / Mk II air moves draw their thrusters too
			if (a == null || !(a.flying || a.airMove) || player.isInvisible() || com.projecthero.mod.client.ironman.SuitShade.covers(player)
					|| com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak.cloaked(player) // v0.17.7 (user) a cloaked Mk V shows no jets
					|| player.distanceToSqr(cam) > 96.0 * 96.0) {
				continue;
			}
			// v0.16.7 (user): your own boot jets stay drawn in first person (below you); the Mk I's rockets do not
			if (firstPersonSelf(client, player) && style(a) == ThrusterStyle.ROCKET) {
				continue;
			}
			fliers.add(player);
		}
		if (fliers.isEmpty() && SHOCKS.isEmpty() && FLASHES.isEmpty()) {
			return;
		}
		poseStack.pushPose();
		poseStack.translate(-cam.x, -cam.y, -cam.z);
		PoseStack.Pose pose = poseStack.last();
		VertexConsumer vc = consumers.getBuffer(RenderType.lightning());
		Vector3f left = camera.getLeftVector();
		Vector3f up = camera.getUpVector();
		float time = level.getGameTime() + partial;

		for (Player player : fliers) {
			IronManFlightPose.Anim a = IronManFlightPose.anim(player);
			int count = nozzles(player, a, partial);
			double fx = Mth.lerp(partial, player.xo, player.getX());
			double fy = Mth.lerp(partial, player.yo, player.getY());
			double fz = Mth.lerp(partial, player.zo, player.getZ());
			ThrusterStyle st = style(a);
			if (IronManMk3Flight.owns(player)) {
				// v0.17.7 (user): the Mk III's reactive thrusters, every suit in its own style / colour
				renderMk3Jets(client, vc, pose, player, a, st, count, fx, fy, fz, cam, left, up, time, partial);
			} else if (st == ThrusterStyle.ROCKET) {
				renderRocket(vc, pose, player, a, count, fx, fy, fz, cam, left, up, time);
			} else {
				renderJets(client, vc, pose, player, a, st, count, fx, fy, fz, cam, left, up, time);
			}
			if (a.supersonic && a.flying) {
				cone(vc, pose, player, a, partial, fx, fy, fz, time, 1f);
			}
		}
		for (Shock shock : SHOCKS) {
			ring(vc, pose, shock, level.getGameTime() + partial);
		}
		for (Flash f : FLASHES) {
			float t = (level.getGameTime() + partial - f.start()) / f.life();
			if (t < 0f || t > 1f) {
				continue;
			}
			float ease = 1f - (1f - t) * (1f - t);
			float fade = (1f - t) * (1f - t);
			glow(vc, pose, f.at(), left, up, f.size() * (1.0f + 1.6f * ease), f.rgb(), 0.7f * fade);
			glow(vc, pose, f.at(), left, up, f.size() * (0.45f + 0.5f * ease), 0xFFFFFF, 0.95f * fade);
		}
		poseStack.popPose();
	}

	/** v0.16.7 (user): a white-hot core in a suit-tinted cone, a nozzle glow and the exhaust / heat trail, per nozzle. */
	private static void renderJets(Minecraft client, VertexConsumer vc, PoseStack.Pose pose, Player player, IronManFlightPose.Anim a,
			ThrusterStyle st, int count, double fx, double fy, double fz, Vec3 cam, Vector3f left, Vector3f up, float time) {
		boolean fp = firstPersonSelf(client, player);
		float s = player.getScale();
		float scale = s * IronManFlightLook.jetScale(a.suitId);
		JetState js = a.jetState();
		// the drawn cone reads longer than the old v0.14.21 ribbon: at least half a block, half again as long
		float len = Math.max(0.5f, IronManFlightLook.jetLength(js)) * 1.5f * scale;
		int tint = IronManFlightLook.thrustColour(a.suitId);
		boolean wet = wet(player, st);
		Vec3 vel = new Vec3(a.vx, a.vy, a.vz);
		float trail = IronManFlightLook.trailLength(a.speed) * s;
		Vec3 back = vel.lengthSqr() > 1.0e-4 ? vel.normalize().scale(-1.0) : null;
		// v0.16.7 (user): the Mk VIII Flight Boost -- boot flames nearly twice as long and hotter, plus the back thrusters
		boolean boost = BOOSTED.contains(player.getUUID()) && st != ThrusterStyle.AIR && !wet;
		if (boost) {
			len *= 1.9f;
		}
		if (boost && !fp) {
			renderBackThrusters(vc, pose, player, a, len, scale, tint, fx, fy, fz, cam, left, up, time,
					Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
		}
		for (int i = 0; i < count; i++) {
			boolean boot = fullJet(i);
			if (fp && !boot) {
				continue;
			}
			Vector3f p = POS[i];
			Vector3f d = DIR[i];
			if (lit(player, i, 1f) <= 0f) {
				continue; // v0.18.11
			}
			float w = boot ? 1f : IronManFlightLook.palmWeight(js);
			float f = IronManFlightLook.flicker(time, i);
			Vec3 at = new Vec3(fx + p.x() + d.x() * 0.03, fy + p.y() + d.y() * 0.03, fz + p.z() + d.z() * 0.03);
			Vec3 dv = new Vec3(d.x(), d.y(), d.z());
			float l = len * w * f * (boot ? 1f : 0.9f);
			if (st == ThrusterStyle.AIR) {
				// the Stealth: a clear jet of air -- only the faintest shimmer, no flame, no glow
				BeamDraw.segment(vc, pose, at, at.add(dv.scale(l * 1.25)), cam, 0.035f * scale, 0.13f * scale, IronManFlightLook.AIR_THRUST,
						0.085f * f, 0f);
				if (back != null && trail > 0.05f && boot) {
					BeamDraw.segment(vc, pose, at, at.add(back.scale(trail * 0.6)), cam, 0.05f * scale, 0.15f * scale,
							IronManFlightLook.AIR_THRUST, 0.05f, 0f);
				}
				continue;
			}
			float am = (wet ? 0.45f : 1f) * (fp ? 0.75f : 1f);
			Vec3 mid = at.add(dv.scale(l * 0.38));
			Vec3 end = at.add(dv.scale(l));
			// the coloured cone: widening out of the nozzle, then tapering to nothing (two passes: a wide soft sheath, a
			// narrower brighter body)
			BeamDraw.segment(vc, pose, at, mid, cam, 0.08f * scale * f, 0.17f * scale * f, tint, 0.32f * am, 0.22f * am);
			BeamDraw.segment(vc, pose, mid, end, cam, 0.17f * scale * f, 0.02f * scale, tint, 0.22f * am, 0f);
			BeamDraw.segment(vc, pose, at, mid, cam, 0.05f * scale * f, 0.09f * scale * f, tint, 0.7f * am, 0.5f * am);
			BeamDraw.segment(vc, pose, mid, at.add(dv.scale(l * 0.8)), cam, 0.09f * scale * f, 0.012f * scale, tint, 0.5f * am, 0f);
			// the white-hot core
			BeamDraw.segment(vc, pose, at, at.add(dv.scale(l * 0.5)), cam, 0.036f * scale * f, 0.008f * scale, 0xFFFFFF, am, 0f);
			// the nozzle glow: a hot white centre in a soft coloured halo
			glow(vc, pose, at, left, up, 0.13f * scale * f * (boot ? 1f : 0.85f), 0xFFFFFF, 0.95f * am);
			glow(vc, pose, at, left, up, 0.42f * scale * f * (boot ? 1f : 0.8f), tint, 0.5f * am);
			if (boost && boot) {
				// the boost: a hotter, brighter boot -- a longer white core and a wider halo
				BeamDraw.segment(vc, pose, at, at.add(dv.scale(l * 0.7)), cam, 0.06f * scale * f, 0.01f * scale, 0xFFFFFF, am, 0f);
				glow(vc, pose, at, left, up, 0.7f * scale * f, tint, 0.45f * am);
			}
			// the exhaust / heat-shimmer trail, stretching back along the flight with speed
			if (!wet && back != null && trail > 0.05f) {
				float tl = trail * (boot ? 1f : 0.5f);
				BeamDraw.segment(vc, pose, at, at.add(back.scale(tl)), cam, 0.05f * scale, 0.17f * scale, tint, 0.2f * am, 0f);
				BeamDraw.segment(vc, pose, at, at.add(back.scale(tl * 0.5)), cam, 0.016f * scale, 0.03f * scale, 0xFFFFFF, 0.22f * am, 0f);
			}
		}
	}

	/** The Mk I's rocket glow -- the pre-v0.16.7 render, unchanged. */
	private static void renderRocket(VertexConsumer vc, PoseStack.Pose pose, Player player, IronManFlightPose.Anim a, int count, double fx,
			double fy, double fz, Vec3 cam, Vector3f left, Vector3f up, float time) {
		float s = player.getScale();
		float len = IronManFlightLook.jetLength(a.jetState()) * s;
		for (int i = 0; i < count; i++) {
			boolean boot = i < 2;
			Vector3f p = POS[i];
			Vector3f d = DIR[i];
			float flicker = 0.88f + 0.12f * Mth.sin(time * 2.3f + i * 1.7f) + 0.12f * Mth.sin(time * 5.1f + i);
			Vec3 at = new Vec3(fx + p.x() + d.x() * 0.03, fy + p.y() + d.y() * 0.03, fz + p.z() + d.z() * 0.03);
			Vec3 dv = new Vec3(d.x(), d.y(), d.z());
			float l = len * flicker;
			int jet = boot ? MK1_JET : PALM_JET;
			int core = boot ? BOOT_GLOW : PALM_GLOW;
			BeamDraw.segment(vc, pose, at, at.add(dv.scale(l)), cam, 0.075f * s, 0.018f * s, jet, 0.55f, 0f);
			BeamDraw.segment(vc, pose, at, at.add(dv.scale(l * 0.55)), cam, 0.032f * s, 0.008f * s, 0xFFFFFF, 0.9f, 0f);
			float glow = (boot ? 0.12f : 0.11f) * s * flicker;
			billboard(vc, pose, at, left, up, glow, core, 0.85f);
			billboard(vc, pose, at, left, up, glow * 2.3f, jet, 0.22f);
		}
	}

	/** v0.16.7 (user): a soft round glow -- bright in the middle, fading to nothing at {@code radius} (a fan of quads). */
	public static void glow(VertexConsumer vc, PoseStack.Pose pose, Vec3 c, Vector3f left, Vector3f up, float radius, int rgb, float alpha) {
		Matrix4f m = pose.pose();
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		int a = Mth.clamp((int) (alpha * 255), 0, 255);
		float x = (float) c.x;
		float y = (float) c.y;
		float z = (float) c.z;
		int seg = 12;
		float px = 0f, py = 0f, pz = 0f;
		for (int i = 0; i <= seg; i++) {
			double ang = Math.PI * 2 * i / seg;
			float cs = (float) Math.cos(ang) * radius;
			float sn = (float) Math.sin(ang) * radius;
			float qx = x + left.x() * cs + up.x() * sn;
			float qy = y + left.y() * cs + up.y() * sn;
			float qz = z + left.z() * cs + up.z() * sn;
			if (i > 0) {
				// both windings -- the lightning buffer back-face culls
				vc.addVertex(m, x, y, z).setColor(r, g, b, a);
				vc.addVertex(m, x, y, z).setColor(r, g, b, a);
				vc.addVertex(m, qx, qy, qz).setColor(r, g, b, 0);
				vc.addVertex(m, px, py, pz).setColor(r, g, b, 0);
				vc.addVertex(m, px, py, pz).setColor(r, g, b, 0);
				vc.addVertex(m, qx, qy, qz).setColor(r, g, b, 0);
				vc.addVertex(m, x, y, z).setColor(r, g, b, a);
				vc.addVertex(m, x, y, z).setColor(r, g, b, a);
			}
			px = qx;
			py = qy;
			pz = qz;
		}
	}

	private static void billboard(VertexConsumer vc, PoseStack.Pose pose, Vec3 c, Vector3f left, Vector3f up, float size, int rgb,
			float alpha) {
		Matrix4f m = pose.pose();
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		int a = Mth.clamp((int) (alpha * 255), 0, 255);
		float lx = left.x() * size;
		float ly = left.y() * size;
		float lz = left.z() * size;
		float ux = up.x() * size;
		float uy = up.y() * size;
		float uz = up.z() * size;
		float x = (float) c.x;
		float y = (float) c.y;
		float z = (float) c.z;
		// both windings -- the lightning buffer back-face culls
		vc.addVertex(m, x + lx + ux, y + ly + uy, z + lz + uz).setColor(r, g, b, a);
		vc.addVertex(m, x - lx + ux, y - ly + uy, z - lz + uz).setColor(r, g, b, a);
		vc.addVertex(m, x - lx - ux, y - ly - uy, z - lz - uz).setColor(r, g, b, a);
		vc.addVertex(m, x + lx - ux, y + ly - uy, z + lz - uz).setColor(r, g, b, a);
		vc.addVertex(m, x + lx - ux, y + ly - uy, z + lz - uz).setColor(r, g, b, a);
		vc.addVertex(m, x - lx - ux, y - ly - uy, z - lz - uz).setColor(r, g, b, a);
		vc.addVertex(m, x - lx + ux, y - ly + uy, z - lz + uz).setColor(r, g, b, a);
		vc.addVertex(m, x + lx + ux, y + ly + uy, z + lz + uz).setColor(r, g, b, a);
	}

	private static void quad(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float alphaAB, float alphaCD) {
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int bl = rgb & 0xFF;
		int x = Mth.clamp((int) (alphaAB * 255), 0, 255);
		int y = Mth.clamp((int) (alphaCD * 255), 0, 255);
		vc.addVertex(m, (float) a.x, (float) a.y, (float) a.z).setColor(r, g, bl, x);
		vc.addVertex(m, (float) b.x, (float) b.y, (float) b.z).setColor(r, g, bl, x);
		vc.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(r, g, bl, y);
		vc.addVertex(m, (float) d.x, (float) d.y, (float) d.z).setColor(r, g, bl, y);
		vc.addVertex(m, (float) d.x, (float) d.y, (float) d.z).setColor(r, g, bl, y);
		vc.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(r, g, bl, y);
		vc.addVertex(m, (float) b.x, (float) b.y, (float) b.z).setColor(r, g, bl, x);
		vc.addVertex(m, (float) a.x, (float) a.y, (float) a.z).setColor(r, g, bl, x);
	}

	/** The supersonic vapour cone: a faint white veil flaring back from just ahead of the body. */
	private static void cone(VertexConsumer vc, PoseStack.Pose pose, Player player, IronManFlightPose.Anim a, float partial,
			double fx, double fy, double fz, float time, float strength) {
		Vec3 dir = travel(player, a);
		float s = player.getScale();
		Vec3 centre = bodyCentre(player, partial).add(fx, fy, fz);
		Vec3 apex = centre.add(dir.scale(1.15 * s));
		Vec3 baseC = centre.subtract(dir.scale(0.25 * s));
		Vec3[] basis = basis(dir);
		int seg = 20;
		float radius = 0.95f * s;
		float alpha = (0.16f + 0.05f * Mth.sin(time * 1.9f)) * strength;
		Vec3 prev = null;
		Matrix4f m = pose.pose();
		for (int i = 0; i <= seg; i++) {
			double ang = (Math.PI * 2 * i) / seg;
			Vec3 p = baseC.add(basis[0].scale(Math.cos(ang) * radius)).add(basis[1].scale(Math.sin(ang) * radius));
			if (prev != null) {
				quad(vc, m, apex, apex, p, prev, 0xE8F2FF, 0.0f, alpha);
			}
			prev = p;
		}
	}

	private static void ring(VertexConsumer vc, PoseStack.Pose pose, Shock shock, float now) {
		float age = now - shock.start();
		if (age < 0f || age > shock.life()) {
			return;
		}
		float f = age / shock.life();
		float ease = 1f - (1f - f) * (1f - f);
		float outer = 0.4f + (shock.maxRadius() - 0.4f) * ease;
		float width = 0.45f * (1f - f) + 0.12f;
		float inner = Math.max(0f, outer - width);
		float alpha = shock.alpha() * (float) Math.pow(1f - f, 1.5);
		Vec3[] basis = basis(shock.normal());
		int seg = 40;
		Matrix4f m = pose.pose();
		Vec3 pi = null;
		Vec3 po = null;
		for (int i = 0; i <= seg; i++) {
			double ang = (Math.PI * 2 * i) / seg;
			Vec3 radial = basis[0].scale(Math.cos(ang)).add(basis[1].scale(Math.sin(ang)));
			Vec3 ni = shock.center().add(radial.scale(inner));
			Vec3 no = shock.center().add(radial.scale(outer));
			if (pi != null) {
				quad(vc, m, pi, ni, no, po, shock.rgb(), alpha * 0.35f, alpha);
			}
			pi = ni;
			po = no;
		}
	}

	/** Leaving a world: drop every per-player effect so nothing carries into the next. */
	public static void clear() {
		SOUNDS.clear();
		SHOCKS.clear();
		FLASHES.clear();
		BOOSTED.clear();
		localBoostStart = -1L;
		IronManFlightPose.clear();
	}

}
