package com.projecthero.mod.client.ironman;

import java.util.UUID;

import com.projecthero.mod.client.gui.IronManGui;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryMoves;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.ui.IronManUiLayout;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/**
 * v0.15.9 Sentry Mode, client side: the renderer registration, the per-draw hand-off to {@code SuperheroArmorRenderer}
 * (how far the standing suit's back is open, and whether its lights are off) and the owner's small HUD block.
 *
 * <p>v0.15.15 (user requests):
 * <ul>
 *   <li>The back opens as two DOORS -- {@link #doorClip}: each bone's front half is drawn untouched, its back half split
 *       down the middle and each panel swung out on a hinge at the side of the back. Nothing caves in at the front.</li>
 *   <li>The player being walked out of / into the suit ({@link IronManSentryEntity#stepperId}): their body is locked to
 *       the suit's facing ({@link #tick}) and their arms held a little out like the open suit's ({@link #applyStepPose}),
 *       so the shell closes onto the right parts.</li>
 *   <li>The HUD shows the mode's energy drain and when it went Defensive on its own.</li>
 * </ul>
 */
public final class IronManSentryClient {
	/** The back panels swing this far open (degrees) when fully open. */
	public static final float OPEN_DEG = 78f;
	/** The open suit's arm roll (degrees, matches {@code IronManSentryEntity#animate}'s open pose)... */
	public static final float OPEN_ARM_ROLL = 14f;
	/** ...and pitch. */
	public static final float OPEN_ARM_PITCH = -6f;

	/** Set while a sentry's armour stand is being drawn: how far its back is open (degrees, 0 = shut). Render thread. */
	public static float openDeg;
	/**
	 * v0.17.7 (user): set while a standing Mk I / Mk II ({@code StandingSuitEntity}) is drawn -- each piece's own back opening
	 * (degrees; index 0 helmet .. 3 boots), so the panels open one by one. Null = every piece uses {@link #openDeg}.
	 */
	public static float[] openDegBySlot;

	/** The back opening for the piece in {@code slot} (render thread). */
	public static float openDegFor(net.minecraft.world.entity.EquipmentSlot slot) {
		float[] by = openDegBySlot;
		if (by != null && slot != null) {
			int i = switch (slot) {
				case HEAD -> 0;
				case CHEST -> 1;
				case LEGS -> 2;
				case FEET -> 3;
				default -> -1;
			};
			if (i >= 0) {
				return by[i];
			}
		}
		return openDeg;
	}
	/** Set while a powered-down sentry is being drawn: no glow pass. Render thread. */
	/** v0.18.11 Mk XII Wraith: the parked, cloaked suit as its owner sees it -- see-through, a violet cast (SuperheroArmorRenderer). */
	public static boolean ghost;
	public static boolean dark;
	/** v0.18.11: set with it while a suit stands open for somebody: only its eyes are off. Render thread. */
	public static boolean eyesOut;
	/** Set with {@link #dark} for a suit fallen at a House Party: its eyes, reactor and thrusters are painted out as well. Render thread. */
	public static boolean dead;
	/** Set while a sentry is being drawn: its eyes / reactor flash (0..1) during the mode-switch flourish. Render thread. */
	public static float flash;

	private static IronManSentryEntity cached;
	private static long cachedAt = Long.MIN_VALUE;

	private IronManSentryClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(IronManEntityTypes.SENTRY, IronManSentryRenderer::new);
		SentryFlyOnClient.initialize();
		SentryHoldClient.initialize(); // v0.18.11
		FallenSuits.initialize();
		EntityRendererRegistry.register(IronManEntityTypes.SUIT_CRATE_FOLD, SuitCrateFoldRenderer::new); // v0.16.7 (user): the eject's folding suit
		EntityRendererRegistry.register(IronManEntityTypes.STANDING_SUIT, StandingSuitRenderer::new); // v0.17.7 (user): Mk I / Mk II standing eject
		EntityRendererRegistry.register(IronManEntityTypes.LEFT_SUIT, LeftSuitRenderer::new); // v0.18.11 (user): the case or unit of someone who died in it
		EntityRendererRegistry.register(IronManEntityTypes.SUIT_CARRIER, com.projecthero.mod.client.ironman.extremis.SuitCarrierRenderer::new); // v0.18.11 Extremis
		EntityRendererRegistry.register(IronManEntityTypes.GLASS_DOME, GlassDomeRenderer::new); // v0.17.7 (user): the Mk IV dome off the head
		EntityRendererRegistry.register(IronManEntityTypes.DEPTH_CHARGE, DepthChargeRenderer::new); // v0.18.11 (user): Mk IV Sneak+C
		EntityRendererRegistry.register(IronManEntityTypes.SHOCK_TRAP, ShockTrapRenderer::new); // v0.18.11 (user): Mk V Sneak+C
		EntityRendererRegistry.register(IronManEntityTypes.SCRAP_MINE, ScrapMineRenderer::new); // v0.17.7 (user): Mk I Shift+V
		EntityRendererRegistry.register(IronManEntityTypes.AEGIS_DOME, AegisDomeRenderer::new); // v0.18.11: the Mk XI Sentinel's dome
		EntityRendererRegistry.register(IronManEntityTypes.ORBITAL_LANCE, OrbitalLanceRenderer::new); // v0.18.11: the Mk XIII Starbound's beam from the sky
		EntityRendererRegistry.register(IronManEntityTypes.BARRIER, BarrierRenderer::new); // v0.18.11: the Mk XI's wall, disc, cage and link
		EntityRendererRegistry.register(IronManEntityTypes.ARSENAL, ArsenalRenderer::new); // v0.18.11: the Mk XII, XIII and XIV wheel weapons
		ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((g, delta) -> lentHud(g));
		WorldRenderEvents.START.register(context -> turnView()); // v0.18.11: turning your back to the open suit
		// v0.15.15: short-lived thruster jets (vanilla flames live ~1 s and settled on the ground as little fires)
		IronManSentryEntity.thrusterSink = (type, at, v, life) -> {
			Minecraft mc = Minecraft.getInstance();
			net.minecraft.client.particle.Particle p = mc.particleEngine.createParticle(type, at.x, at.y, at.z, v.x, v.y, v.z);
			if (p != null) {
				p.setLifetime(Math.max(1, life));
			}
		};
	}

	// ------------------------------------------------------------------ the back doors

	/**
	 * The vertices of {@code quad} for one part of a bone with its back open: {@code part} 0 = the front half (z below the
	 * bone's middle), drawn as it is; -1 / +1 = the back panel on that side, clipped to its quarter and swung {@code deg}
	 * out about a vertical hinge at the side of the back (x = the bone's edge, z = its middle). Null = nothing of the
	 * quad in that part. Cut faces keep their texture (UVs re-interpolated along the cut edge).
	 */
	public static IronManBraceletClient.Vert[] doorClip(GeoQuad quad, float[] bounds, int part, float deg) {
		return doorClip(quad, bounds, part, deg, false);
	}

	/**
	 * v0.15.15: as {@link #doorClip(GeoQuad, float[], int, float)}; {@code front} = the mirror image -- the BACK half stays
	 * put and the FRONT half opens as two doors hinged at the sides of the front (the Mark 7 wrap-on).
	 */
	public static IronManBraceletClient.Vert[] doorClip(GeoQuad quad, float[] bounds, int part, float deg, boolean front) {
		GeoVertex[] vs = quad.vertices();
		IronManBraceletClient.Vert[] v = new IronManBraceletClient.Vert[vs.length];
		for (int i = 0; i < vs.length; i++) {
			v[i] = new IronManBraceletClient.Vert(vs[i].position().x(), vs[i].position().y(), vs[i].position().z(),
					vs[i].texU(), vs[i].texV());
		}
		float zCut = (bounds[2] + bounds[3]) * 0.5f;
		float xCut = (bounds[0] + bounds[1]) * 0.5f;
		if (part == 0) {
			return clip(v, 2, zCut, front); // the front (-z) stays put -- or, opening at the front, the back (+z)
		}
		v = clip(v, 2, zCut, !front);
		if (v == null) {
			return null;
		}
		v = clip(v, 0, xCut, part > 0);
		if (v == null) {
			return null;
		}
		float hingeX = part > 0 ? bounds[1] : bounds[0];
		double a = Math.toRadians((part > 0) != front ? deg : -deg);
		float sin = (float) Math.sin(a), cos = (float) Math.cos(a);
		for (int i = 0; i < v.length; i++) {
			float dx = v[i].x() - hingeX, dz = v[i].z() - zCut;
			v[i] = new IronManBraceletClient.Vert(hingeX + dx * cos + dz * sin, v[i].y(), zCut - dx * sin + dz * cos,
					v[i].u(), v[i].v());
		}
		return v;
	}

	/** The normal of a quad in {@code part} (see {@link #doorClip}). */
	public static float[] doorNormal(float[] bounds, int part, float deg, float nx, float ny, float nz) {
		return doorNormal(bounds, part, deg, nx, ny, nz, false);
	}

	/** v0.15.15: as above, for front doors ({@code front}) too. */
	public static float[] doorNormal(float[] bounds, int part, float deg, float nx, float ny, float nz, boolean front) {
		if (part == 0) {
			return new float[] { nx, ny, nz };
		}
		double a = Math.toRadians((part > 0) != front ? deg : -deg);
		float sin = (float) Math.sin(a), cos = (float) Math.cos(a);
		return new float[] { nx * cos + nz * sin, ny, -nx * sin + nz * cos };
	}

	private static float coord(IronManBraceletClient.Vert v, int axis) {
		return axis == 0 ? v.x() : axis == 1 ? v.y() : v.z();
	}

	/**
	 * Clip a quad (an axis-aligned rectangle) to one side of the plane {@code axis = cut}: vertices past it slide onto
	 * it, their UVs interpolated towards the partner vertex across the cut. Null if no vertex is on the kept side.
	 */
	static IronManBraceletClient.Vert[] clip(IronManBraceletClient.Vert[] in, int axis, float cut, boolean keepGreater) {
		boolean any = false;
		boolean[] keep = new boolean[in.length];
		for (int i = 0; i < in.length; i++) {
			float c = coord(in[i], axis);
			keep[i] = keepGreater ? c >= cut - 1.0e-4f : c <= cut + 1.0e-4f;
			any |= keep[i];
		}
		if (!any) {
			return null;
		}
		IronManBraceletClient.Vert[] out = new IronManBraceletClient.Vert[in.length];
		for (int i = 0; i < in.length; i++) {
			if (keep[i]) {
				out[i] = in[i];
				continue;
			}
			IronManBraceletClient.Vert v = in[i];
			IronManBraceletClient.Vert partner = null;
			for (int j = 0; j < in.length; j++) {
				if (keep[j] && same(in[j], v, axis)) {
					partner = in[j];
					break;
				}
			}
			float u = v.u(), t = v.v();
			if (partner != null) {
				float pc = coord(partner, axis), vc = coord(v, axis);
				if (Math.abs(vc - pc) > 1.0e-6f) {
					float k = (cut - pc) / (vc - pc);
					u = partner.u() + (u - partner.u()) * k;
					t = partner.v() + (t - partner.v()) * k;
				}
			}
			out[i] = new IronManBraceletClient.Vert(axis == 0 ? cut : v.x(), axis == 1 ? cut : v.y(), axis == 2 ? cut : v.z(), u, t);
		}
		return out;
	}

	/** Do {@code a} and {@code b} share the two coordinates other than {@code axis}? */
	private static boolean same(IronManBraceletClient.Vert a, IronManBraceletClient.Vert b, int axis) {
		for (int k = 0; k < 3; k++) {
			if (k != axis && Math.abs(coord(a, k) - coord(b, k)) > 1.0e-4f) {
				return false;
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ the player walking out / in

	/** Is this step kind one where the player's body is locked to the suit (walking out, walking in, closing)? */
	private static boolean locked(int kind) {
		return kind == IronManSentryEntity.STEP_OUT || kind == IronManSentryEntity.STEP_IN
				|| kind == IronManSentryEntity.STEP_WRAP || HulkbusterClimbPose.climbing(kind); // v0.16.7: + the Hulkbuster climbs
	}

	/** The sentry walking {@code player} out of / into it right now, if any (render / client thread). */
	public static IronManSentryEntity stepping(Player player) {
		IronManSentryEntity s = STEPPERS.get(player.getId());
		return s != null && !s.isRemoved() && s.stepperId() == player.getId() && locked(s.stepKind()) ? s : null;
	}

	/** v0.18.11: stepping out of / into a suit that opens at the front (the Hulkbuster has its own climb). */
	public static boolean steppingUpright(Player player) {
		IronManSentryEntity s = stepping(player);
		return s != null && !"mark_8".equals(s.suitId());
	}

	/** Player entity id -> the sentry walking them, rebuilt every client tick. */
	private static final java.util.Map<Integer, IronManSentryEntity> STEPPERS = new java.util.HashMap<>();

	/** End of every client tick: lock each stepping player's body to their suit's facing. */
	private static void tick() {
		Minecraft mc = Minecraft.getInstance();
		STEPPERS.clear();
		CATCHES.clear();
		SentryFlyOnClient.clear();
		LENT.clear();
		OUT.clear();
		waiting = false;
		clock++;
		if (mc.level == null) {
			CLOSED.clear();
			ROUND.clear();
			WRAPPED.clear();
			return;
		}
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof IronManSentryEntity s && s.stepKind() == IronManSentryEntity.STEP_PET && s.targetId() >= 0
					&& mc.level.getEntity(s.stepperId()) instanceof LivingEntity dog && mc.level.getEntity(s.targetId()) instanceof LivingEntity foe
					&& Math.hypot(dog.getX() - dog.xo, dog.getZ() - dog.zo) < 0.01) { // v0.18.11: it faces what it shoots
				com.projecthero.mod.ironman.entity.SentryLend.turnBody(dog,
						(float) Math.toDegrees(Math.atan2(foe.getZ() - dog.getZ(), foe.getX() - dog.getX())) - 90f);
			}
			if (e instanceof IronManSentryEntity s && s.stepKind() == IronManSentryEntity.STEP_LENT && s.stepperId() >= 0) {
				LENT.put(s.stepperId(), s);
			}
			if (e instanceof IronManSentryEntity s && (s.stepKind() == IronManSentryEntity.STEP_LENT || s.stepKind() == IronManSentryEntity.STEP_PET)
					&& mc.player != null && mc.player.getUUID().equals(s.ownerId())) {
				OUT.add(s);
			}
			if (e instanceof IronManSentryEntity s && s.waitingOutside() && mc.player != null && mc.player.getUUID().equals(s.ownerId())) {
				waiting = true;
			}
			if (e instanceof IronManSentryEntity s && s.stepperId() >= 0) {
				SentryFlyOnClient.note(s);
				if (s.stepKind() == IronManSentryEntity.STEP_ROUND) {
					ROUND.put(s.stepperId(), clock);
				}
			}
			if (e instanceof IronManSentryEntity s && s.catching() && s.stepperId() >= 0) {
				CATCHES.put(s.stepperId(), s);
				if (s.stepKind() == IronManSentryEntity.STEP_CATCH) {
					CLOSED.put(s.stepperId(), clock);
				}
			}
			if (!(e instanceof IronManSentryEntity s) || s.stepperId() < 0 || !locked(s.stepKind())) {
				continue;
			}
			STEPPERS.put(s.stepperId(), s);
			if (s.stepKind() == IronManSentryEntity.STEP_WRAP && !"mark_8".equals(s.suitId())) {
				CLOSED.put(s.stepperId(), clock);
				WRAPPED.put(s.getId(), s.stepperId());
				if (s.back() && s.outMove() < 0 && mc.player != null && s.stepperId() == mc.player.getId()) {
					walkedIn = clock;
				}
			}
			if (mc.level.getEntity(s.stepperId()) instanceof LivingEntity le) {
				// v0.16.7 (user): climbing out of a Hulkbuster's back they face away from it
				float yaw = s.getYRot() + (s.stepKind() == IronManSentryEntity.STEP_CLIMB_OUT ? 180f : 0f);
				if (s.stepKind() == IronManSentryEntity.STEP_IN && !"mark_8".equals(s.suitId())) {
					yaw = Mth.approachDegrees(le.yBodyRot, yaw, 36f); // v0.18.11: turning round in front of it, not snapped
				} else {
					le.yBodyRotO = yaw;
				}
				le.yBodyRot = yaw;
				if (Math.abs(Mth.wrapDegrees(le.yHeadRot - yaw)) > 60f) {
					le.yHeadRot = yaw + Mth.clamp(Mth.wrapDegrees(le.yHeadRot - yaw), -60f, 60f);
				}
			}
		}
	}

	/** v0.18.11: player entity id -> the squad mate's suit they are in ({@code SentryLend}), rebuilt every client tick. */
	private static final java.util.Map<Integer, IronManSentryEntity> LENT = new java.util.HashMap<>();

	/** Set by {@code ArmourLookLayerMixin} around the draw of a lent piece ({@code LentSuitSlotMixin}). */
	public static net.minecraft.world.entity.LivingEntity drawingLent;

	/** The squad mate's suit shut round {@code e} right now, or null: its pieces are drawn on them over whatever they wear. */
	public static IronManSentryEntity lent(Entity e) {
		IronManSentryEntity s = e instanceof Player && !LENT.isEmpty() ? LENT.get(e.getId()) : null;
		s = s == null ? SentryFlyOnClient.closed(e) : s; // shut round them since the last tick
		return s != null && !s.isRemoved() && s.stepKind() == IronManSentryEntity.STEP_LENT && s.stepperId() == e.getId() ? s : null;
	}

	/** Do parts of a suit on its way to {@code e}, or off them, hide some of what they wear themself? */
	public static boolean partsOver(Entity e) {
		return LentPartsClient.coversAny(e);
	}

	/** What {@code e} is drawn wearing in {@code slot}: the lent suit's piece, else {@code own}. */
	public static net.minecraft.world.item.ItemStack drawnPiece(Entity e, net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.world.item.ItemStack own) {
		IronManSentryEntity s = lent(e);
		if (s != null) {
			for (int i = 0; i < 4; i++) {
				if (IronManSentryEntity.SLOTS[i] == slot) {
					return s.stack(i);
				}
			}
		}
		return LentPartsClient.covers(e, slot) ? net.minecraft.world.item.ItemStack.EMPTY : own;
	}

	/**
	 * In a squad mate's suit: one small line over the hotbar, which suit, its integrity and energy, and (standing) how to get out. For each
	 * of your own suits somebody has: a small line in the bottom right corner, unless the sentry panel already shows that suit.
	 */
	private static void lentHud(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui) {
			return;
		}
		int y = g.guiHeight() - 84;
		IronManSentryEntity in = lent(mc.player);
		if (in != null) {
			boolean grounded = mc.player.onGround() && !mc.player.getAbilities().flying;
			hudLine(g, Component.translatable(grounded ? "hud.projecthero.ironman.lent" : "hud.projecthero.ironman.lent_air",
					suitName(in), percent(in), in.lentCharge()), y, in);
			blastLine(g, y - 14, in);
		}
		int under = com.projecthero.mod.client.gui.IronManHud.underBlock(); // in a suit the keys have that corner: under the suit block then
		y = under >= 0 ? under + 4 : g.guiHeight() - 11;
		int lines = 0;
		for (IronManSentryEntity s : OUT) {
			if (lines < 3 && s != in && !s.isRemoved() && !(s.getId() == panelOf && mc.level.getGameTime() - panelAt < 3) && mc.level.getEntity(s.stepperId()) instanceof LivingEntity who) {
				Component line = com.projecthero.mod.ironman.entity.PetFlight.kind(who) // v0.18.11: what a mount flies on
						? Component.translatable("hud.projecthero.ironman.lent_out_mount", who.getDisplayName(), suitName(s), percent(s), s.lentCharge())
						: Component.translatable("hud.projecthero.ironman.lent_out", who.getDisplayName(), suitName(s), percent(s));
				if (under >= 0) {
					y = IronManGui.chips(g, mc.font, IronManUiLayout.HUD_X, y, Math.min(IronManUiLayout.HUD_W, g.guiWidth() / 2 - 24), line, percent(s) > 25 ? IronManGui.CYAN : IronManGui.RED);
				} else {
					cornerLine(g, line, y, s);
					y -= 12;
				}
				lines++;
			}
		}
	}

	/** v0.18.11 (user: "players should be able to use repulsor blast if they are given the suit"): its key, and the bar under it fills while it cools down. */
	private static void blastLine(GuiGraphics g, int y, IronManSentryEntity in) {
		var spec = com.projecthero.mod.ironman.ability.era1.ArmourySpec.of(in.suitId());
		Minecraft mc = Minecraft.getInstance();
		if (spec == null) {
			return;
		}
		long left = mc.player.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.LENT_BLAST, 0L) - mc.level.getGameTime();
		float done = left <= 0 || left > 200 ? 1f : 1f - Math.min(1f, left / (float) Math.max(1, spec.repulsorCooldown()));
		boolean can = in.integrity() > 0f && in.lentCharge() * IronManEnergy.capacity(in.suitId()) / 100f >= spec.repulsorEnergy();
		Component line = Component.translatable("hud.projecthero.ironman.lent_blast", com.projecthero.mod.client.ModKeyBindings.ABILITY_SLOTS[0].getTranslatedKeyMessage());
		int w = Math.min(mc.font.width(line), g.guiWidth() - 16), x = g.guiWidth() / 2 - w / 2;
		g.fill(x - 4, y - 3, x + w + 4, y + 11, 0x8C050B12);
		g.drawString(mc.font, line, x, y, !can ? IronManGui.RED : done < 1f ? 0xFF7C93A3 : IronManGui.CYAN);
		g.fill(x - 4, y + 10, x - 4 + Math.round((w + 8) * done), y + 11, can ? IronManGui.CYAN : IronManGui.RED);
	}

	private static Component suitName(IronManSentryEntity s) {
		return s.suit() == null ? s.getDisplayName() : Component.translatable(s.suit().nameKey());
	}

	private static int percent(IronManSentryEntity s) {
		float max = IronManEnergy.maxIntegrity(s.suitId());
		return max <= 0f ? 0 : Mth.ceil(100f * s.integrity() / max);
	}

	/** Right of the hotbar, as small as it has to be to stay clear of it. */
	private static void cornerLine(GuiGraphics g, Component line, int y, IronManSentryEntity s) {
		Minecraft mc = Minecraft.getInstance();
		int w = mc.font.width(line) + 6;
		float k = Mth.clamp((g.guiWidth() / 2f - 97f) / w, 0.5f, 0.8f);
		g.pose().pushPose();
		g.pose().translate(g.guiWidth() - 2f, y, 0f);
		g.pose().scale(k, k, 1f);
		g.fill(-w, -2, 0, 10, 0x8C050B12);
		g.drawString(mc.font, line, -w + 3, 0, percent(s) > 25 ? IronManGui.CYAN : IronManGui.RED);
		g.pose().popPose();
	}

	/** The suit the sentry panel drew last, and when. */
	private static int panelOf = -1;
	private static long panelAt;

	private static void hudLine(GuiGraphics g, Component line, int y, IronManSentryEntity s) {
		Minecraft mc = Minecraft.getInstance();
		int w = mc.font.width(line), most = g.guiWidth() - 16;
		float k = Math.min(1f, most / (float) w); // a long dog's name or a small window: smaller, never off the screen
		g.pose().pushPose();
		g.pose().translate(g.guiWidth() / 2f, y, 0f);
		g.pose().scale(k, k, 1f);
		g.fill(-w / 2 - 4, -3, w - w / 2 + 4, 11, 0x8C050B12);
		g.drawString(mc.font, line, -w / 2, 0, percent(s) > 25 ? IronManGui.CYAN : IronManGui.RED);
		g.pose().popPose();
	}

	/** This player's own suits that a squad mate or a dog has on, rebuilt every client tick. */
	private static final java.util.List<IronManSentryEntity> OUT = new java.util.ArrayList<>();

	/** v0.18.11: player entity id -> the suit catching them out of the air, rebuilt every client tick. */
	private static final java.util.Map<Integer, IronManSentryEntity> CATCHES = new java.util.HashMap<>();

	/** The suit catching {@code player} right now, or null. */
	public static IronManSentryEntity catching(Player player) {
		IronManSentryEntity s = CATCHES.get(player.getId());
		return s != null && !s.isRemoved() && s.catching() && s.stepperId() == player.getId() ? s : null;
	}

	/**
	 * The chestplate whose sleeve is round {@code player}'s own first-person arm: in a mid-air catch the catching suit's, from the moment
	 * that forearm has shut (the hand stayed bare until the whole suit was worn); otherwise {@code own}.
	 */
	public static net.minecraft.world.item.ItemStack sleeve(Player player, boolean right, net.minecraft.world.item.ItemStack own, float partialTick) {
		IronManSentryEntity s = catching(player), on = s == null ? SentryFlyOnClient.suit(player) : null;
		if (on != null) {
			s = on;
		}
		if (s == null || s.stepKind() != (on != null ? IronManSentryEntity.STEP_ROUND : IronManSentryEntity.STEP_CATCH) || s.isOpen()
				|| s.plate(right ? com.projecthero.mod.ironman.entity.SentryPlates.FOREARM : com.projecthero.mod.ironman.entity.SentryPlates.FOREARM, partialTick) > 0.12f) {
			return own;
		}
		return s.stack(1);
	}

	/**
	 * How far {@code player} -- and the suit with them -- is pitched forward in a mid-air catch (degrees): over into the dive, then on
	 * over and up straight as it closes. Not in their own first-person view: there the world stays level.
	 */
	public static float catchPitch(Player player, float partialTick) {
		IronManSentryEntity s = catching(player);
		Minecraft mc = Minecraft.getInstance();
		if (s == null || player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
			return 0f;
		}
		return com.projecthero.mod.ironman.entity.SentryCatch.pitch(s.stepKind() == IronManSentryEntity.STEP_CATCH, s.stepAge(partialTick), s.catchTicks(), s.catchRushed(), s.catchMove());
	}

	/** v0.18.11: how far forward {@code player} is thrown (degrees) as a suit takes them from behind, or as they step in or out of one. Not in their own eyes. */
	public static float stepLean(Player player, float partialTick) {
		Minecraft mc = Minecraft.getInstance();
		if (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson() || player.isVisuallySwimming() || player.isFallFlying()) {
			return 0f;
		}
		IronManSentryEntity on = SentryFlyOnClient.suit(player), s = on == null ? stepping(player) : on;
		if (s == null || "mark_8".equals(s.suitId()) || HulkbusterClimbPose.climbing(s.stepKind())) {
			return 0f;
		}
		float age = s.stepAge(partialTick);
		return switch (s.stepKind()) {
			case IronManSentryEntity.STEP_FLY_ON -> (s.back() ? -1f : 1f) * lean(SentryMoves.BEHIND, SentryMoves.comeOn(false, age));
			case IronManSentryEntity.STEP_ROUND -> (s.back() ? -1f : 1f) * lean(SentryMoves.BEHIND, SentryMoves.round(age));
			case IronManSentryEntity.STEP_IN -> s.back() ? lean(SentryMoves.WALK_IN, SentryMoves.walkIn(age, IronManSentryEntity.STEP_TICKS + 3f)) : 0f;
			case IronManSentryEntity.STEP_WRAP -> s.outMove() >= 0 ? lean(s.outMove(), s.outTime(partialTick)) : lean(SentryMoves.WALK_IN, SentryMoves.wrap(age));
			case IronManSentryEntity.STEP_OUT, IronManSentryEntity.STEP_SLIP_OFF -> s.outMove() >= 0 ? lean(s.outMove(), s.outTime(partialTick)) : 0f;
			default -> 0f;
		};
	}

	private static float lean(int move, float time) {
		return SentryMoves.wearer(move, SentryMoves.LEAN, 0, time);
	}

	/** The wearer's arms as in the approved films, {@code w} of them over their own, and as much of the nod. */
	private static void filmArms(HumanoidModel<?> model, int move, float time, float w) {
		if (w <= 0f) {
			return;
		}
		model.rightArm.xRot = Mth.lerp(w, model.rightArm.xRot, -SentryMoves.wearer(move, SentryMoves.R_ARM, 0, time) * Mth.DEG_TO_RAD);
		model.rightArm.zRot = Mth.lerp(w, model.rightArm.zRot, SentryMoves.wearer(move, SentryMoves.R_ARM, 1, time) * Mth.DEG_TO_RAD);
		model.leftArm.xRot = Mth.lerp(w, model.leftArm.xRot, -SentryMoves.wearer(move, SentryMoves.L_ARM, 0, time) * Mth.DEG_TO_RAD);
		model.leftArm.zRot = Mth.lerp(w, model.leftArm.zRot, -SentryMoves.wearer(move, SentryMoves.L_ARM, 1, time) * Mth.DEG_TO_RAD);
		model.rightArm.yRot *= 1f - w;
		model.leftArm.yRot *= 1f - w;
		model.head.xRot -= w * SentryMoves.wearer(move, SentryMoves.HEAD, 0, time) * Mth.DEG_TO_RAD;
		model.hat.copyFrom(model.head);
	}

	private static float ramp(float a, float b, float t) {
		return com.projecthero.mod.ironman.entity.SentryCatch.ease((t - a) / (b - a));
	}

	/** v0.18.11: player entity id -> the client tick a suit was last closing round them (cleared with the world). */
	private static final java.util.Map<Integer, Long> CLOSED = new java.util.HashMap<>();
	private static long clock;
	/** v0.18.11: the same for one that closed round somebody on the move: they held their head as they liked, so it isn't eased up again. */
	private static final java.util.Map<Integer, Long> ROUND = new java.util.HashMap<>();

	/** v0.18.11: sentry entity id -> the player id it last closed round (cleared with the world). */
	private static final java.util.Map<Integer, Integer> WRAPPED = new java.util.HashMap<>();

	/** v0.18.11: this shut sentry is already on its wearer and only waits to be removed: drawn as well, the two flickered through each other. */
	public static boolean wornAlready(IronManSentryEntity s) {
		if (s.stepKind() == IronManSentryEntity.STEP_ROUND) {
			return s.level().getEntity(s.stepperId()) instanceof Player p && com.projecthero.mod.ironman.IronManArmor.wearingFullSuit(p, s.suitId());
		}
		Integer who = WRAPPED.isEmpty() || s.stepKind() != IronManSentryEntity.STEP_NONE ? null : WRAPPED.get(s.getId());
		return who != null && s.level().getEntity(who) instanceof Player p && closedRound(p)
				&& com.projecthero.mod.ironman.IronManArmor.wearingFullSuit(p, s.suitId());
	}

	/** v0.18.11: has a sentry suit just closed round {@code player}? Its pieces are worn whole at once then, not built on again. */
	static boolean closedRound(Player player) {
		Long at = CLOSED.get(player.getId());
		Long round = ROUND.get(player.getId());
		return at != null && clock - at < 12 || round != null && clock - round < 12;
	}

	private static long viewAt;
	/** The client tick the local player's suit last shut round them after they walked into its back; then how far they have turned round since. */
	private static long walkedIn = Long.MIN_VALUE / 2;
	private static float turned = -1f, turnedTo;

	/** v0.18.11 (user, from the film): in it by the back, they turn round. Only seen from outside: their own eyes are never turned; any key or the mouse ends it. */
	private static void turnRound(Minecraft mc, float dt) {
		if (turned < 0f) {
			if (clock - walkedIn > 8 || stepping(mc.player) != null || !com.projecthero.mod.ironman.IronManArmor.wearingAnyIronMan(mc.player)) {
				return;
			}
			walkedIn = Long.MIN_VALUE / 2;
			if (mc.options.getCameraType().isFirstPerson()) {
				return;
			}
			turned = 0f;
			turnedTo = mc.player.getYRot();
		}
		var in = mc.player.input;
		if (mc.screen != null || in.jumping || in.shiftKeyDown || in.leftImpulse != 0f || in.forwardImpulse != 0f || Math.abs(mc.player.getYRot() - turnedTo) > 0.5f) {
			turned = -1f;
			return;
		}
		float was = 180f * com.projecthero.mod.ironman.entity.SentryCatch.ease(turned);
		turned += dt / 1.1f;
		float by = 180f * com.projecthero.mod.ironman.entity.SentryCatch.ease(turned) - was;
		mc.player.setYRot(mc.player.getYRot() + by);
		mc.player.yRotO += by;
		mc.player.yHeadRot = mc.player.getYRot();
		turnedTo = mc.player.getYRot();
		if (turned >= 1f) {
			turned = -1f;
		}
	}

	/** v0.18.11, every frame: the local player's own view eases round to the suit's facing while they turn to step back in. */
	private static void turnView() {
		long now = net.minecraft.Util.getMillis();
		float dt = Mth.clamp((now - viewAt) / 1000f, 0f, 0.1f);
		viewAt = now;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.isPaused()) {
			return;
		}
		turnRound(mc, dt);
		IronManSentryEntity s = stepping(mc.player);
		if (s == null || "mark_8".equals(s.suitId()) || s.stepKind() == IronManSentryEntity.STEP_OUT) {
			return;
		}
		float off = Mth.wrapDegrees(s.getYRot() - mc.player.getYRot());
		if (Math.abs(off) > 0.5f) {
			float by = Mth.clamp(off, -620f * dt, 620f * dt);
			mc.player.setYRot(mc.player.getYRot() + by);
			mc.player.yRotO += by;
			mc.player.yHeadRot = mc.player.getYRot();
		}
	}

	/** Inside this far off the suit's middle (blocks) a stepping player is drawn lined up with it. */
	private static final double LINE_UP = 0.5;

	/**
	 * v0.18.11: how far to draw a stepping player from where they really are (world space), or null. The walk is a client's own
	 * movement, so it stops a few hundredths of a block off the suit's middle -- enough to put their back out through the shell's.
	 * Drawn: never behind the middle, and eased onto it sideways as they get there. Not in their own first-person view.
	 */
	public static net.minecraft.world.phys.Vec3 stepOffset(Player player, float partialTick) {
		IronManSentryEntity s = stepping(player);
		Minecraft mc = Minecraft.getInstance();
		if (s == null || "mark_8".equals(s.suitId()) || player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
			return null;
		}
		double lift = com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterBuildView.stepLift(player, s, partialTick); // v0.18.11: up into its chest
		net.minecraft.world.phys.Vec3 off = player.getPosition(partialTick).subtract(s.getPosition(partialTick));
		net.minecraft.world.phys.Vec3 fwd = net.minecraft.world.phys.Vec3.directionFromRotation(0f, s.getViewYRot(partialTick));
		double ahead = off.x * fwd.x + off.z * fwd.z, side = off.x * -fwd.z + off.z * fwd.x;
		if (Math.abs(ahead) > LINE_UP || Math.abs(side) > LINE_UP) {
			return lift > 0.0 ? new net.minecraft.world.phys.Vec3(0.0, lift, 0.0) : null;
		}
		double clear = s.back() ? Math.min(0.0, ahead) : Math.max(0.0, ahead); // on the open side of the middle
		double to = clear - ahead;
		double across = -side * (1.0 - Math.abs(clear) / LINE_UP);
		if (s.stepKind() == IronManSentryEntity.STEP_WRAP) {
			to = -ahead;
			across = -side;
		}
		return new net.minecraft.world.phys.Vec3(fwd.x * to - fwd.z * across, lift, fwd.z * to + fwd.x * across);
	}

	/** v0.18.11: is the chest of the suit {@code player} is standing in (as good as) shut over them? */
	public static boolean chestShut(Player player, float partialTick) {
		IronManSentryEntity on = SentryFlyOnClient.suit(player);
		if (on != null) {
			return on.back() ? SentryFlyOnClient.on(on, partialTick) > 0.5f
					: SentryFlyOnClient.on(on, partialTick) >= 1f && on.plate(com.projecthero.mod.ironman.entity.SentryPlates.CHEST, partialTick) < 0.12f;
		}
		IronManSentryEntity s = stepping(player);
		if (s != null && s.back() && !"mark_8".equals(s.suitId())) {
			return s.stepKind() == IronManSentryEntity.STEP_WRAP || s.stepKind() == IronManSentryEntity.STEP_IN && insideShell(player, s, partialTick) > 0.3f; // coming in from behind, its chest never opened
		}
		return s != null && !"mark_8".equals(s.suitId()) && s.stepKind() == IronManSentryEntity.STEP_WRAP
				&& s.plate(com.projecthero.mod.ironman.entity.SentryPlates.CHEST, partialTick) < 0.12f;
	}

	/** How far into the suit's shell a stepping player is: 1 = in it, 0 = clear of it. */
	private static float insideShell(Player player, IronManSentryEntity s, float partialTick) {
		if (s.stepKind() == IronManSentryEntity.STEP_WRAP) {
			return 1f;
		}
		double off = player.getPosition(partialTick).subtract(s.getPosition(partialTick)).horizontalDistance();
		return 1f - Mth.clamp(((float) off - 0.1f) / 0.6f, 0f, 1f);
	}

	/** v0.18.11: in the shell, a skin's raised outer layer (hair, jacket, sleeves, trousers) is pressed flat: it stood out through the plates. */
	public static void flattenSkin(Player player, net.minecraft.client.model.PlayerModel<?> model) {
		float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		IronManSentryEntity on = SentryFlyOnClient.suit(player);
		if (on != null) {
			flatten(model, SentryFlyOnClient.on(on, partialTick));
			return;
		}
		IronManSentryEntity s = stepping(player), c = s == null ? catching(player) : null;
		if (c != null && c.stepKind() == IronManSentryEntity.STEP_CATCH) {
			s = c; // caught out of the air: pressed flat while the suit draws in, before its plates shut
		}
		if (s == null || "mark_8".equals(s.suitId())) {
			return;
		}
		float k = s == c ? com.projecthero.mod.ironman.entity.SentryCatch.ease(s.stepAge(partialTick) / com.projecthero.mod.ironman.entity.SentryCatch.DRAW_IN_TICKS)
				: insideShell(player, s, partialTick);
		flatten(model, k);
	}

	private static void flatten(net.minecraft.client.model.PlayerModel<?> model, float k) {
		if (k <= 0f) {
			return;
		}
		model.hat.xScale = model.hat.zScale = Mth.lerp(k, 1f, 0.892f); // a hair over the head itself: the shell is only 0.05 px off it
		model.hat.yScale = Mth.lerp(k, 1f, 0.944f);
		for (var part : new net.minecraft.client.model.geom.ModelPart[] { model.jacket, model.leftSleeve, model.rightSleeve, model.leftPants, model.rightPants }) {
			boolean sleeve = part == model.leftSleeve || part == model.rightSleeve; // (its joint is off its middle)
			part.xScale = Mth.lerp(k, 1f, part == model.jacket ? 0.95f : sleeve ? 0.83f : 0.9f);
			part.zScale = Mth.lerp(k, 1f, 0.895f);
			part.yScale = Mth.lerp(k, 1f, sleeve ? 0.9f : 0.98f);
		}
	}

	/** v0.18.11: the stepping player's arms: 1 = in the suit's own sleeves, 0 = their own. */
	private static float inSleeves(IronManSentryEntity s, float partialTick) {
		float age = s.stepAge(partialTick);
		return switch (s.stepKind()) {
			case IronManSentryEntity.STEP_WRAP -> 1f;
			// out: one foot, the other, the arms last
			case IronManSentryEntity.STEP_OUT -> 1f - Mth.clamp((age - 7f) / 10f, 0f, 1f);
			// in: arms spread as they turn, into the sleeves as they step back
			case IronManSentryEntity.STEP_IN -> s.back() ? Mth.clamp((age - 5f) / 9f, 0f, 1f) // walking in: reaching into the sleeves ahead
					: Mth.clamp((age - 2f) / 8f, 0f, 1f);
			default -> 0f;
		};
	}

	/**
	 * Called from {@code HumanoidModelMixin}: a player being walked out of / into their suit holds their arms a little
	 * out -- the open suit's own pose ({@link #OPEN_ARM_ROLL}, {@link #OPEN_ARM_PITCH}) -- keeping a trace of the walk's
	 * arm swing, so the closing shell meets the arms where they are.
	 */
	public static void applyStepPose(Player player, HumanoidModel<?> model) {
		IronManSentryEntity on = SentryFlyOnClient.suit(player);
		if (on != null && !"mark_8".equals(on.suitId())) {
			// v0.18.11 (user, from the film): their arms go wide as it takes them, and down as the faceplate shuts; their legs run on
			float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), age = on.stepAge(pt);
			float own = player.getAttackAnim(pt) > 0f || player.isUsingItem() ? 0.3f : 1f; // (busy hands stay busy)
			switch (on.stepKind()) {
				case IronManSentryEntity.STEP_FLY_ON -> {
					float t = SentryMoves.comeOn(false, age);
					filmArms(model, SentryMoves.BEHIND, t, own * ramp(0.95f, 1.35f, t));
				}
				case IronManSentryEntity.STEP_ROUND -> {
					float t = SentryMoves.round(age);
					filmArms(model, SentryMoves.BEHIND, t, own * (1f - ramp(2.95f, 3.3f, t)));
				}
				default -> {
					float t = SentryMoves.stride(age);
					filmArms(model, SentryMoves.STRIDE, t, own * ramp(0.92f, 1.2f, t) * (1f - ramp(1.6f, 2.1f, t)));
				}
			}
			return;
		}
		IronManSentryEntity caught = catching(player);
		if (caught != null) {
			// v0.18.11 mid-air catch: arms and legs thrown wide by the fall, then into the suit's sleeves
			float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
			boolean closing = caught.stepKind() == IronManSentryEntity.STEP_CATCH;
			float in = closing ? Mth.clamp(caught.stepAge(pt) / 4f, 0f, 1f) : 0f;
			float w = closing ? 1f : Mth.clamp(caught.stepAge(pt) / 6f, 0f, 1f);
			float t = SentryMoves.air(closing, caught.stepAge(pt), caught.catchTicks(), com.projecthero.mod.ironman.entity.SentryCatch.closeTicks(caught.catchRushed()));
			model.rightArm.xRot = Mth.lerp(w, model.rightArm.xRot, Mth.lerp(in, air(SentryMoves.R_ARM, 0, -1f, t), caught.pose(IronManSentryEntity.P_RARM_X, pt) * Mth.DEG_TO_RAD));
			model.leftArm.xRot = Mth.lerp(w, model.leftArm.xRot, Mth.lerp(in, air(SentryMoves.L_ARM, 0, -1f, t), caught.pose(IronManSentryEntity.P_LARM_X, pt) * Mth.DEG_TO_RAD));
			model.rightArm.yRot = model.leftArm.yRot = 0f;
			model.rightArm.zRot = Mth.lerp(w, model.rightArm.zRot, Mth.lerp(in, air(SentryMoves.R_ARM, 1, 1f, t), caught.pose(IronManSentryEntity.P_RARM_Z, pt) * Mth.DEG_TO_RAD));
			model.leftArm.zRot = Mth.lerp(w, model.leftArm.zRot, Mth.lerp(in, air(SentryMoves.L_ARM, 1, -1f, t), caught.pose(IronManSentryEntity.P_LARM_Z, pt) * Mth.DEG_TO_RAD));
			model.rightLeg.xRot = Mth.lerp(w, model.rightLeg.xRot, Mth.lerp(in, air(SentryMoves.R_LEG, 0, -1f, t), caught.pose(IronManSentryEntity.P_RLEG_X, pt) * Mth.DEG_TO_RAD));
			model.leftLeg.xRot = Mth.lerp(w, model.leftLeg.xRot, Mth.lerp(in, air(SentryMoves.L_LEG, 0, -1f, t), caught.pose(IronManSentryEntity.P_LLEG_X, pt) * Mth.DEG_TO_RAD));
			model.rightLeg.zRot = w * Mth.lerp(in, air(SentryMoves.R_LEG, 1, 1f, t), (1f + caught.pose(IronManSentryEntity.P_RLEG_Z, pt)) * Mth.DEG_TO_RAD);
			model.leftLeg.zRot = w * Mth.lerp(in, air(SentryMoves.L_LEG, 1, -1f, t), (-1f + caught.pose(IronManSentryEntity.P_LLEG_Z, pt)) * Mth.DEG_TO_RAD);
			model.head.xRot = Mth.lerp(w, model.head.xRot, Mth.lerp(in, air(SentryMoves.HEAD, 0, -1f, t), caught.pose(IronManSentryEntity.P_HEAD_X, pt) * Mth.DEG_TO_RAD));
			model.head.yRot = Mth.lerp(w, model.head.yRot, (1f - in) * air(SentryMoves.HEAD, 1, 1f, t));
			model.hat.copyFrom(model.head);
			return;
		}
		IronManSentryEntity s = stepping(player);
		if (s == null) {
			// the closed suit stays drawn a moment over the worn one: heads level together until it is gone, then up to where they look
			easeHead(player, model, 5f);
			return;
		}
		if (HulkbusterClimbPose.climbing(s.stepKind())) {
			HulkbusterClimbPose.apply(s, model); // v0.16.7 (user): climbing out of / into the Hulkbuster's back
			return;
		}
		if (!"mark_8".equals(s.suitId())) {
			// v0.18.11: their arms are IN the suit's arms -- exactly its pose -- for as long as they are in the sleeves
			float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
			boolean out = s.stepKind() == IronManSentryEntity.STEP_OUT && s.outMove() >= 0, in = s.stepKind() == IronManSentryEntity.STEP_IN && s.back();
			float k = out || in ? 0f : inSleeves(s, pt);
			if (out) {
				filmArms(model, s.outMove(), s.outTime(pt), 1f - Mth.clamp((s.stepAge(pt) - 8f) / 12f, 0f, 1f));
			} else if (in) {
				filmArms(model, SentryMoves.WALK_IN, SentryMoves.walkIn(s.stepAge(pt), IronManSentryEntity.STEP_TICKS + 3f), Mth.clamp(s.stepAge(pt) / 5f, 0f, 1f));
			}
			model.rightArm.xRot = Mth.lerp(k, model.rightArm.xRot, s.pose(IronManSentryEntity.P_RARM_X, pt) * Mth.DEG_TO_RAD);
			model.leftArm.xRot = Mth.lerp(k, model.leftArm.xRot, s.pose(IronManSentryEntity.P_LARM_X, pt) * Mth.DEG_TO_RAD);
			model.rightArm.yRot *= 1f - k;
			model.leftArm.yRot *= 1f - k;
			model.rightArm.zRot = Mth.lerp(k, model.rightArm.zRot, s.pose(IronManSentryEntity.P_RARM_Z, pt) * Mth.DEG_TO_RAD);
			model.leftArm.zRot = Mth.lerp(k, model.leftArm.zRot, s.pose(IronManSentryEntity.P_LARM_Z, pt) * Mth.DEG_TO_RAD);
			if (s.stepKind() == IronManSentryEntity.STEP_WRAP) {
				model.rightLeg.xRot = 0f;
				model.leftLeg.xRot = 0f;
				model.head.xRot = s.pose(IronManSentryEntity.P_HEAD_X, pt) * Mth.DEG_TO_RAD; // in the helmet, so as it is
				model.head.yRot = s.pose(IronManSentryEntity.P_HEAD_Y, pt) * Mth.DEG_TO_RAD;
				model.hat.copyFrom(model.head);
			} else {
				if (s.stepKind() == IronManSentryEntity.STEP_IN) {
					float look = 1f - Mth.clamp((s.stepAge(pt) - 2f) / 10f, 0f, 1f);
					model.head.xRot *= look;
					model.head.yRot *= look;
					model.hat.copyFrom(model.head);
				} else {
					easeHead(player, model, 1f);
				}
				// a stride this close to the shell would put a heel out through its back
				float stride = 1f - insideShell(player, s, pt);
				model.rightLeg.xRot *= stride;
				model.leftLeg.xRot *= stride;
			}
			return;
		}
		float roll = OPEN_ARM_ROLL * Mth.DEG_TO_RAD;
		float pitch = OPEN_ARM_PITCH * Mth.DEG_TO_RAD;
		boolean closing = s.stepKind() == IronManSentryEntity.STEP_WRAP;
		float keep = closing ? 0f : 0.25f;
		model.rightArm.xRot = model.rightArm.xRot * keep + pitch;
		model.leftArm.xRot = model.leftArm.xRot * keep + pitch;
		model.rightArm.yRot = 0f;
		model.leftArm.yRot = 0f;
		model.rightArm.zRot = roll;
		model.leftArm.zRot = -roll;
		if (closing) {
			model.rightLeg.xRot = 0f;
			model.leftLeg.xRot = 0f;
			model.rightLeg.yRot = 0f; // v0.16.7: a Hulkbuster pilot rides the suit while it closes (no sitting splay)
			model.leftLeg.yRot = 0f;
			model.rightLeg.zRot = 0f;
			model.leftLeg.zRot = 0f;
			model.head.xRot = 0f;
			model.head.yRot = 0f;
			model.hat.copyFrom(model.head);
		}
	}

	private static float air(int channel, int part, float sign, float time) {
		return sign * SentryMoves.wearer(SentryMoves.AIR, channel, part, time) * Mth.DEG_TO_RAD;
	}

	/** v0.18.11: out of a closed suit's level helmet, their head eases to where they look over 7 ticks, from {@code hold} ticks after it let go. */
	private static void easeHead(Player player, HumanoidModel<?> model, float hold) {
		Long at = CLOSED.isEmpty() ? null : CLOSED.get(player.getId());
		if (at == null) {
			return;
		}
		float k = (clock - at + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false) - hold) / 7f;
		if (k >= 1f) {
			return;
		}
		k = Math.max(0f, k);
		k = k * k * (3f - 2f * k);
		model.head.xRot *= k;
		model.head.yRot *= k;
		model.hat.copyFrom(model.head);
	}

	// ------------------------------------------------------------------ HUD

	private static boolean waiting;

	/** v0.18.11: does one of the local player's suits wait outside somewhere, with no way in? */
	static boolean waitingOutside() {
		return waiting;
	}

	/** The local player's own sentry, if one is loaded on this client (rescanned once a tick). */
	public static IronManSentryEntity mine() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			cached = null;
			return null;
		}
		long now = mc.level.getGameTime();
		if (now != cachedAt) {
			cachedAt = now;
			cached = null;
			UUID me = mc.player.getUUID();
			double best = Double.MAX_VALUE;
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof IronManSentryEntity s && !s.isRemoved() && me.equals(s.ownerId())) {
					double d = s.distanceToSqr(mc.player);
					if (s.stepKind() == IronManSentryEntity.STEP_LENT || s.stepKind() == IronManSentryEntity.STEP_PET) {
						d -= 1.0e9; // v0.18.11: the one somebody has comes first, as H takes it first
					}
					if (d < best) {
						best = d;
						cached = s;
					}
				}
			}
		}
		return cached;
	}

	/**
	 * The owner's status block while one of their suits stands as a sentry (drawn by {@code IronManHud} when no helmet is
	 * worn): a chip with the mode (v0.15.15: "auto" when it went Defensive on its own), then the suit's energy (with the
	 * mode's drain a second) and integrity Gauges. Returns the next y.
	 */
	public static int renderHud(GuiGraphics g, Font font, int x, int y, int w) {
		IronManSentryEntity s = mine();
		if (s == null) {
			return y;
		}
		IronManSuit suit = s.suit();
		float cap = suit == null ? 0f : suit.energyCapacity();
		float maxInt = IronManEnergy.maxIntegrity(s.suitId());
		float ef = cap <= 0f ? 0f : IronManUiLayout.clamp01(s.shownCharge() / cap);
		float inf = maxInt <= 0f ? 0f : IronManUiLayout.clamp01(s.integrity() / maxInt);
		String head = Component.translatable(s.autoDefending() ? "hud.projecthero.ironman.sentry_auto" : "hud.projecthero.ironman.sentry",
				s.modeLabel()).getString();
		if (s.off() || s.broken()) { // v0.18.11 (user): switched off
			head = Component.translatable("hud.projecthero.ironman.sentry_" + (s.broken() ? "broken" : "off")).getString();
		} else if (!s.powered()) {
			head = Component.translatable(s.downKind() == com.projecthero.mod.ironman.entity.SentryFall.DESTROYED ? "hud.projecthero.ironman.sentry_destroyed"
					: s.fallen() ? "hud.projecthero.ironman.sentry_empty" : "hud.projecthero.ironman.sentry_offline").getString();
		}
		boolean worn = (s.stepKind() == IronManSentryEntity.STEP_LENT || s.stepKind() == IronManSentryEntity.STEP_PET)
				&& s.level().getEntity(s.stepperId()) instanceof LivingEntity;
		if (worn) { // v0.18.11: a squad mate or a dog has it -- who, and which suit
			String suitName = suitName(s).getString(), who = s.level().getEntity(s.stepperId()).getDisplayName().getString();
			int room = w - 14 - font.width(": " + suitName);
			head = IronManGui.fit(font, who, Math.max(24, room)) + ": " + suitName;
			ef = s.lentCharge() / 100f;
		}
		if (s.waitingOutside()) { // v0.18.11: on its way to somebody or somewhere, and there is no way in
			head = Component.translatable("hud.projecthero.ironman.sentry_waiting").getString();
		}
		panelOf = s.getId();
		panelAt = s.level().getGameTime();
		IronManGui.chip(g, font, x, y, w, head, s.powered() ? (s.autoDefending() || s.waitingOutside() ? IronManGui.ORANGE : IronManGui.CYAN) : IronManGui.RED);
		y += 12;
		// v0.18.11: the bars in one plate under it, nothing touching
		int rows = s.realCharge() || worn ? 2 : 1;
		g.fill(x, y, x + w, y + rows * (IronManUiLayout.GAUGE_ROW_H + 1) + 2, 0xB0081018);
		y += 2;
		if (s.realCharge() || worn) { // v0.18.11: a parked suit runs on its real reactor
			IronManGui.gauge(g, font, x + 4, y, w - 8, Component.translatable("hud.projecthero.ironman.sentry_energy").getString(),
					IronManGui.TEXT_DIM, Math.round(ef * 100f) + "%", IronManGui.TEXT, ef, ef > 0.25f ? IronManGui.CYAN : IronManGui.ORANGE);
			y += IronManUiLayout.GAUGE_ROW_H + 1;
		}
		// v0.16.1 comic rework: no suit energy -- a sentry runs for as long as it has integrity, so only that is shown
		IronManGui.gauge(g, font, x + 4, y, w - 8, Component.translatable("hud.projecthero.ironman.sentry_integrity").getString(),
				IronManGui.TEXT_DIM, Math.round(inf * 100f) + "%", IronManGui.TEXT, inf, inf > 0.25f ? IronManGui.GREEN : IronManGui.RED);
		y += IronManUiLayout.GAUGE_ROW_H + 2;
		if (com.projecthero.mod.ironman.HulkbusterHealth.has(s.suitId())) { // v0.18.11: which parts of a parked Hulkbuster work
			com.projecthero.mod.client.gui.HulkbusterHealthHud.loose(g, s.stack(1), s.integrity(), x + (w - com.projecthero.mod.client.gui.HulkbusterHealthHud.W) / 2, y + 2, s.level().getGameTime());
			y += com.projecthero.mod.client.gui.HulkbusterHealthHud.H + 4;
		}
		if (s.canCloak() && s.powered() && !worn && !s.isOpen() && !s.busy()) { // v0.18.11 (user): the standing Mk XII's cloak, and X for it
			Component line = Component.translatable("hud.projecthero.ironman.sentry_cloak." + (s.cloakOn() ? "on" : "off") + (xIsFree() ? "" : ".look"),
					com.projecthero.mod.client.ModKeyBindings.ABILITY_3.getTranslatedKeyMessage());
			java.util.List<net.minecraft.util.FormattedCharSequence> lines = font.split(line, w - 8);
			g.fill(x, y, x + w, y + lines.size() * 10 + 2, 0xB0081018);
			for (net.minecraft.util.FormattedCharSequence l : lines) {
				g.drawString(font, l, x + 4, y + 1, s.cloakOn() ? 0xFFC9B4FF : IronManGui.TEXT_DIM, true);
				y += 10;
			}
			y += 2;
		}
		return y;
	}

	/** Does no other power have X right now ({@code AbilityRouter}'s order)? Else the suit has to be looked at. */
	private static boolean xIsFree() {
		net.minecraft.client.player.LocalPlayer p = Minecraft.getInstance().player;
		return p != null && !com.projecthero.mod.powerarmour.PowerArmour.ownsKeys(p) && !com.projecthero.mod.falcon.Falcon.ownsKeys(p)
				&& !com.projecthero.mod.antman.AntMan.ownsKeys(p) && !com.projecthero.mod.symbiote.Symbiote.isActive(p);
	}
}
