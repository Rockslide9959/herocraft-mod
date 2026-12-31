package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.PortableForm;
import com.projecthero.mod.ironman.suit.PortableForms;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.7 (user) Iron Man Era II stage 2: the <b>client</b> half of the portable forms ({@link PortableForm}). Everything
 * here reads the synced pose clock only ({@link IronManSuitFx#STYLE_PORTABLE}, the form from the pose kind), so every
 * viewer sees the same frame:
 * <ul>
 *   <li>{@link #texture} -- the worn pieces built texel by texel ({@code IronManGantryBuild} portable scheme);</li>
 *   <li>{@link #incomplete} / {@link #bare} -- lights dark and the skin overlay showing until a part is on;</li>
 *   <li>{@link #pose} -- the form's body-pose keys;</li>
 *   <li>the prop -- a {@link PortableProp} registered per {@link PortableForm#propId}, drawn in two passes: on the body
 *       (a player layer: in the hand / on the back) and in the world (after entities: on the floor / a block, anchored
 *       where the sequence started -- {@link Anchor}, captured client-side the first frame a viewer sees the clock).</li>
 * </ul>
 */
public final class IronManPortableClient {
	/** Where a running sequence's floor prop sits: the wearer's feet and body yaw when it started. */
	public record Anchor(long poseStart, Vec3 pos, float yaw) {
		/** World position {@code right} / {@code up} / {@code fwd} blocks from the anchor, in its yaw frame. */
		public Vec3 at(double right, double up, double fwd) {
			double r = Math.toRadians(yaw);
			double fx = -Math.sin(r), fz = Math.cos(r);
			return pos.add(-fz * right + fx * fwd, up, fx * right + fz * fwd);
		}
	}

	/**
	 * A packed form's prop renderer. Both passes get the frame on the deploy clock (a fold runs it backwards) and draw
	 * nothing outside their own part of it.
	 */
	public interface PortableProp {
		/** On the body (player render layer, model space): in the hand / on the back. */
		default void renderBody(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
				PlayerModel<AbstractClientPlayer> model, PortableForm form, float frame) {
		}

		/**
		 * In the world (after entities): {@code pose} is already at the anchor, turned to its yaw -- local +z is the
		 * wearer's forward, -x their right, +y up, 1 unit = 1 block.
		 */
		default void renderWorld(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
				PortableForm form, float frame, Anchor anchor) {
		}
	}

	private static final Map<String, PortableProp> PROPS = new HashMap<>();
	private static final Map<Integer, Anchor> ANCHORS = new HashMap<>();

	private IronManPortableClient() {
	}

	/** Register the renderer of a {@link PortableForm#propId}. */
	public static void registerProp(String propId, PortableProp prop) {
		PROPS.put(propId, prop);
	}

	public static void initialize() {
		// v0.17.7 (user): the Mk VI briefcase / Mk VII backpack / Mk VIII thruster pack / Mk IX heat case props are gone with
		// their forms
		// v0.17.7 (user): the Mk III attache case (visual-only forms driven by EraOneAttache)
		registerProp(PortableForms.MK3_ATTACHE_UNFOLD.propId(), new AttacheFilmProp(true));
		registerProp(PortableForms.MK3_ATTACHE_FOLD.propId(), new AttacheFilmProp(false));
		Mk3AttacheProp.registerModels();
		IronManFilmVisor.initialize();
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new BodyLayer(playerRenderer));
			}
		});
		WorldRenderEvents.AFTER_ENTITIES.register(IronManPortableClient::renderWorld);
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(IronManPortableClient::clear));
	}

	/** Leaving a world: drop the anchors. */
	public static void clear() {
		ANCHORS.clear();
		SuitShedLayer.clear();
	}

	// ---------------- reading the clock ----------------

	/** The form {@code player} is deploying / folding right now, or null. */
	public static PortableForm form(Player player) {
		if (player.level() == null) {
			return null;
		}
		IronManSuitFx fx = IronManSuitFx.of(player);
		if (!fx.portable() || fx.poseAge(player.level().getGameTime(), 0f) < 0f) {
			return null;
		}
		return PortableForms.byPoseKind(fx.poseKind());
	}

	/** The frame (deploy clock) {@code player} is at, or NaN outside a portable sequence. */
	public static float frame(Player player, float partialTick) {
		PortableForm form = form(player);
		if (form == null) {
			return Float.NaN;
		}
		IronManSuitFx fx = IronManSuitFx.of(player);
		float age = fx.poseAge(player.level().getGameTime(), partialTick);
		if (age < 0f) {
			return Float.NaN;
		}
		return Mth.clamp(form.frame(PortableForms.deployPose(fx.poseKind()), age), 0f, form.beats().total());
	}

	public static boolean active(Player player) {
		return form(player) != null;
	}

	/** Does the prop own the right hand right now (so the ordinary held item is not drawn)? */
	public static boolean ownsRightHand(Player player) {
		PortableForm form = form(player);
		return form != null && form.rest() == PortableForm.Place.HAND;
	}

	/**
	 * v0.16.7 (user) Era II fold polish, FIRST person: should the vanilla held item be hidden from the main hand? A
	 * hand-carried form's case stays in your hand until it is let go at {@code dropFrom} (the floor prop takes over from
	 * there); a fold hides the hand throughout (the slot does not hold the case until the fold's last tick, when it is
	 * raised into the hand like any newly held item).
	 */
	public static boolean firstPersonHidesHeld(Player player, float partialTick) {
		// v0.16.7 (user) fix: the world pass now draws your own case at the first-person hand from frame 0
		// ({@link #firstPersonHand}), so the vanilla held item is hidden for the whole sequence (no double case)
		// v0.17.7 (user): the Mk III attache fold leaves the vanilla held item alone -- whatever you held while you folded, and the
		// finished case once it is in your hand (the full-body view hides the hands while the suit is still on)
		PortableForm form = form(player);
		if (form == PortableForms.MK3_ATTACHE_FOLD) {
			return false;
		}
		return ownsRightHand(player);
	}

	/** First person: the held case sits this far ahead / to the right / below the eye (blocks, vanilla held-item-ish). */
	static final float FP_HAND_FWD = 0.62f, FP_HAND_RIGHT = 0.36f, FP_HAND_DOWN = 0.40f;

	/**
	 * v0.16.7 (user) fix, FIRST person: where your right hand holds a case in your own view, as a matrix in the anchor
	 * frame (+z the anchor's forward, -x its right, +y up; no scale) -- in front of the camera, low and to the right, turned
	 * with your view's yaw. The case props start their hand-to-floor move from here when drawn for your own eyes (the body
	 * model's hand hangs at the hip, out of view), so the case is seen in your hand and then set down without a gap.
	 */
	public static org.joml.Matrix4f firstPersonHand(Anchor a) {
		net.minecraft.client.Camera c = Minecraft.getInstance().gameRenderer.getMainCamera();
		org.joml.Vector3f look = c.getLookVector(), up = c.getUpVector(), left = c.getLeftVector();
		Vec3 eye = c.getPosition();
		double wx = eye.x + look.x() * FP_HAND_FWD - left.x() * FP_HAND_RIGHT - up.x() * FP_HAND_DOWN;
		double wy = eye.y + look.y() * FP_HAND_FWD - left.y() * FP_HAND_RIGHT - up.y() * FP_HAND_DOWN;
		double wz = eye.z + look.z() * FP_HAND_FWD - left.z() * FP_HAND_RIGHT - up.z() * FP_HAND_DOWN;
		float yaw = (float) Math.toRadians(a.yaw());
		org.joml.Vector3f local = new org.joml.Vector3f((float) (wx - a.pos().x), (float) (wy - a.pos().y), (float) (wz - a.pos().z))
				.rotateY(yaw);
		float relYaw = (float) Math.toRadians(-(c.getYRot() - a.yaw()));
		return new org.joml.Matrix4f().translation(local).rotateY(relYaw);
	}

	/** v0.16.7 (user) fold polish: is {@code player} the one whose eyes this frame is drawn from (first person)? */
	public static boolean viewedFromInside(Player player) {
		Minecraft mc = Minecraft.getInstance();
		return player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
	}

	/**
	 * v0.16.7 (user) fold polish: the scale of a flying plate at anchor-local ({@code x}, {@code y}, {@code z}) -- 1, or, seen
	 * from inside the wearer's own eyes, shrinking to nothing as it nears them. The plates fly to the build height, and at
	 * the helmet that is the camera: they used to fill the screen as big dark blocks in first person.
	 */
	public static float nearEyeScale(boolean inside, float x, float y, float z) {
		if (!inside) {
			return 1f;
		}
		float dy = y - 1.62f;
		float d = (float) Math.sqrt(x * x + dy * dy + z * z);
		return Mth.clamp((d - 0.35f) / 0.4f, 0f, 1f);
	}

	/** The texture of {@code player}'s piece in {@code slot} during a portable sequence, or null outside one. */
	public static ResourceLocation texture(Player player, String setId, EquipmentSlot slot, ResourceLocation base,
			float partialTick) {
		float f = frame(player, partialTick);
		if (!Float.isNaN(f) && AttachePlates.film(form(player))) {
			return base; // v0.18.11: the attache opens and closes the suit in plates (IronManPlates), the texture stays whole
		}
		return Float.isNaN(f) ? null : IronManGantryBuild.portableTexture(form(player), setId, slot, base, f);
	}

	/** Is part of the piece still missing (its lights stay dark until it is whole)? */
	public static boolean incomplete(Player player, EquipmentSlot slot, String setId, float partialTick) {
		float film = AttachePlates.second(player, partialTick);
		if (!Float.isNaN(film)) {
			int bit = com.projecthero.mod.ironman.suit.IronManSuitFx.bit(slot);
			return bit >= 0 && com.projecthero.mod.ironman.suit.AttacheFilm.dark(bit, film);
		}
		float f = frame(player, partialTick);
		return !Float.isNaN(f) && IronManGantryBuild.portableIncomplete(form(player), setId, slot, f);
	}

	/** Should skin-overlay region {@code region} ({@link IronManSkinOverlay}) show although armour is in its slot? */
	public static boolean bare(Player player, int region) {
		float f = frame(player, 0f);
		if (Float.isNaN(f)) {
			return false;
		}
		float film = AttachePlates.second(player, 0f);
		if (!Float.isNaN(film)) {
			return film < switch (region) {
				case IronManSkinOverlay.HAT -> com.projecthero.mod.ironman.suit.AttacheFilm.HAT_OFF;
				case IronManSkinOverlay.JACKET -> com.projecthero.mod.ironman.suit.AttacheFilm.JACKET_OFF;
				case IronManSkinOverlay.SLEEVES -> com.projecthero.mod.ironman.suit.AttacheFilm.SLEEVES_OFF;
				default -> com.projecthero.mod.ironman.suit.AttacheFilm.PANTS_OFF;
			};
		}
		PortableForm form = form(player);
		int first = switch (region) {
			case IronManSkinOverlay.HAT -> form.firstAppear(GantryTimeline.HELMET, GantryTimeline.FACEPLATE);
			case IronManSkinOverlay.JACKET -> form.firstAppear(GantryTimeline.TORSO_TOP, GantryTimeline.TORSO_BOTTOM,
					GantryTimeline.JACKET);
			case IronManSkinOverlay.SLEEVES -> form.firstAppear(GantryTimeline.R_GAUNTLET, GantryTimeline.L_GAUNTLET,
					GantryTimeline.R_ARM, GantryTimeline.L_ARM, GantryTimeline.R_SLEEVE, GantryTimeline.L_SLEEVE);
			default -> form.firstAppear(GantryTimeline.R_BOOT, GantryTimeline.L_BOOT, GantryTimeline.THIGH_TOP,
					GantryTimeline.THIGH_BOTTOM, GantryTimeline.PANTS);
		};
		return f < first - 0.5f;
	}

	/** The body pose {weight, key...} ({@code IronManSuitPoses} layout), or null outside a portable sequence. */
	public static float[] pose(Player player, float partialTick) {
		float f = frame(player, partialTick);
		return Float.isNaN(f) ? null : form(player).pose(f);
	}

	/** The anchor of {@code player}'s running sequence (captured the first time this client sees its clock). */
	public static Anchor anchor(Player player, float partialTick) {
		IronManSuitFx fx = IronManSuitFx.of(player);
		Anchor a = ANCHORS.get(player.getId());
		if (a == null || a.poseStart() != fx.poseStart()) {
			a = new Anchor(fx.poseStart(), player.getPosition(partialTick), Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot));
			ANCHORS.put(player.getId(), a);
		}
		return a;
	}

	// ---------------- the two prop passes ----------------

	private static void renderWorld(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || context.consumers() == null || context.matrixStack() == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = context.camera().getPosition();
		for (AbstractClientPlayer player : mc.level.players()) {
			PortableForm form = form(player);
			if (form == null || player.isInvisible()) {
				continue;
			}
			PortableProp prop = PROPS.get(form.propId());
			if (prop == null) {
				continue;
			}
			Anchor anchor = anchor(player, partial);
			float f = frame(player, partial);
			PoseStack pose = context.matrixStack();
			pose.pushPose();
			pose.translate(anchor.pos().x - cam.x, anchor.pos().y - cam.y, anchor.pos().z - cam.z);
			pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-anchor.yaw()));
			int light = net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level,
					net.minecraft.core.BlockPos.containing(anchor.at(0, 0.3, 0.8)));
			try {
				prop.renderWorld(pose, context.consumers(), light, player, form, f, anchor);
			} finally {
				pose.popPose();
			}
		}
	}


	/** The body pass: a player render layer. */
	static final class BodyLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
		BodyLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
				float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
			if (player.isInvisible()) {
				return;
			}
			SuitShedLayer.render(pose, buffers, light, player, getParentModel(), partialTick);
			IronManGantryFrame.render(pose, buffers, light, player, getParentModel(), partialTick);
			IronManWalkOff.renderFrame(pose, buffers, light, player, getParentModel(), partialTick);
			PortableForm form = form(player);
			if (form == null) {
				return;
			}
			PortableProp prop = PROPS.get(form.propId());
			if (prop != null) {
				prop.renderBody(pose, buffers, light, player, getParentModel(), form, frame(player, partialTick));
			}
		}

	}
}
