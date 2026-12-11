package com.projecthero.mod.client.doctorfate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.moonknight.MoonKnightCapeLayer;
import com.projecthero.mod.doctorfate.DoctorFate;
import com.projecthero.mod.doctorfate.DoctorFateConfig;
import com.projecthero.mod.doctorfate.data.FateState;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user: "make the giant Doctor Fate avatar look like a giant regular player model wearing the Doctor Fate armour that's
 * translucent and gold"): the <b>Avatar of Order</b> is a 40-block standard player model (wide or slim like the caster's skin)
 * wearing the caster's own Doctor Fate suit -- the Helmet of Fate, the gold collar and trim, the suit and the Cloak of Destiny --
 * turned into a see-through golden projection. Gameplay (Shift+Z, 12 s, the slams) is untouched; this is only the look.
 *
 * <p><b>Pose.</b> The giant is posed by the vanilla {@link PlayerModel#setupAnim} with the caster as the entity, so it mirrors him:
 * the walk cycle, the attack swing, the head turning and looking up and down, and every pose the mod's model mixins set on a player
 * (Doctor Fate's levitation pose among them). On top of that the arms are held a little out from the sides, breathing, and each
 * slam ({@link FateState#avatarSlamAt}) raises the right arm high and smashes it down. It stands 7 blocks behind him and follows
 * with a soft lag (position and facing eased per caster), rising out of the ground in the first second and sinking at the end.
 *
 * <p><b>Look.</b> Textures from {@code scratchpad/doctorfate/build_avatar_texture_v0185.js}: the suit remapped onto a gold ramp
 * ({@code avatar.png} / {@code avatar_slim.png}) and the helmet's eye slits ({@code avatar_eyes.png}). Drawn after the translucent
 * world (water already down) through this class's own buffers, in three steps:
 * <ol>
 *   <li><b>depth pass</b>: the giant and its cloak into the depth buffer only (pushed back a hair), so</li>
 *   <li>the <b>colour pass</b> (strict {@code LESS}, full-bright) blends only the frontmost surface over the world, once: no hat over
 *       head, sleeve over arm or cloak-in-front-of-body double layers, no sorting flicker, at {@link #ALPHA};</li>
 *   <li><b>glow</b>: additive, no depth writes: the suit again on two puffed-out shells (a soft gold glow round the edge), the
 *       eye slits blazing, and a few faint ankhs drifting up round it; dust motes rise through it ({@link #tick}).</li>
 * </ol>
 */
public final class FateAvatarRender {
	private static final ResourceLocation TEX = ProjectHeroMod.id("textures/entity/doctor_fate/avatar.png");
	private static final ResourceLocation TEX_SLIM = ProjectHeroMod.id("textures/entity/doctor_fate/avatar_slim.png");
	private static final ResourceLocation EYES = ProjectHeroMod.id("textures/entity/doctor_fate/avatar_eyes.png");
	private static final ResourceLocation CLOAK = ProjectHeroMod.id("textures/entity/doctor_fate/cloak.png");

	/** Height in blocks (unchanged from v0.17.3). */
	private static final float HEIGHT = 40f;
	/** How far behind the caster it stands (blocks; the server's rise effects use the same 7). */
	private static final double BEHIND = 7.0;
	/** The see-through body's opacity, before the rise / fade. */
	private static final float ALPHA = 0.42f;
	/** By full day: this much denser, and the edge glow this much fainter. */
	private static final float DAY_ALPHA = 0.2f, DAY_DIM = 0.6f;
	/** The edge glow: shell size (model px) and strength. */
	private static final float SHELL_NEAR = 0.55f, SHELL_FAR = 1.6f;
	private static final float GLOW_NEAR = 0.22f, GLOW_FAR = 0.09f;

	private static final Map<Boolean, PlayerModel<AbstractClientPlayer>> BODY = new HashMap<>();
	private static final Map<Boolean, PlayerModel<AbstractClientPlayer>> NEAR = new HashMap<>();
	private static final Map<Boolean, PlayerModel<AbstractClientPlayer>> FAR = new HashMap<>();
	private static PlayerModel<AbstractClientPlayer> eyeModel, eyeBloom;

	/** Per caster: eased {x, y, z, yaw, last nanos}. Plain numbers only, emptied whenever no Avatar stands. */
	private static final Map<UUID, double[]> FOLLOW = new HashMap<>();
	private static MultiBufferSource.BufferSource source;

	private FateAvatarRender() {
	}

	public static void initialize() {
		WorldRenderEvents.AFTER_TRANSLUCENT.register(FateAvatarRender::render);
		ClientTickEvents.END_CLIENT_TICK.register(FateAvatarRender::tick);
	}

	/** One standing Avatar this frame: its caster, where its feet are (camera-relative), its facing, size and opacity. */
	private record Avatar(AbstractClientPlayer player, FateState state, Vec3 feet, float yaw, float scale, float alpha, float age, float day) {
	}

	// ---------------------------------------------------------------- the frame

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.matrixStack() == null) {
			FOLLOW.clear();
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.camera().getPosition();
		List<Avatar> avatars = new ArrayList<>();
		for (AbstractClientPlayer p : mc.level.players()) {
			FateState s = DoctorFate.peek(p);
			if (s == null || !s.hasPower || p.isInvisible() || !DoctorFate.avatarActive(p)) {
				FOLLOW.remove(p.getUUID());
				continue;
			}
			Avatar a = place(p, s, partial, cam);
			if (a != null) {
				avatars.add(a);
			}
		}
		if (avatars.isEmpty()) {
			FOLLOW.clear();
			return;
		}
		if (source == null) {
			source = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 16));
		}
		PoseStack pose = ctx.matrixStack();
		// 1 + 2: every giant's depth, then every giant's colour (frontmost surface only)
		for (Pass pass : new Pass[] { Pass.DEPTH, Pass.COLOUR }) {
			for (Avatar a : avatars) {
				pose.pushPose();
				transform(pose, a);
				body(pose, a, pass, partial);
				pose.popPose();
			}
			source.endBatch();
		}
		// 3: the glow, additive
		for (Avatar a : avatars) {
			pose.pushPose();
			transform(pose, a);
			glow(pose, a, partial);
			pose.popPose();
		}
		source.endBatch();
		FateGlyphs.begin(source.getBuffer(RenderType.lightning()), pose.last().pose(), cam);
		for (Avatar a : avatars) {
			ankhs(a, cam);
		}
		source.endBatch();
	}

	/** Where the giant stands this frame (eased behind its caster), or null while it's still invisible. */
	private static Avatar place(AbstractClientPlayer p, FateState s, float partial, Vec3 cam) {
		long now = p.level().getGameTime();
		float age = now - (s.avatarUntil - DoctorFateConfig.AVATAR_TICKS) + partial;
		float left = s.avatarUntil - now - partial;
		float rise = Mth.clamp(age / 20f, 0f, 1f);
		float fade = Mth.clamp(left / 20f, 0f, 1f);
		float alpha = smooth(rise) * smooth(fade);
		float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
		Vec3 at = p.getPosition(partial);
		double yr = Math.toRadians(yaw);
		Vec3 target = at.add(Math.sin(yr) * BEHIND, 0, -Math.cos(yr) * BEHIND);
		// a soft lag: the projection drifts after him rather than being bolted to his back
		long nanos = System.nanoTime();
		double[] f = FOLLOW.get(p.getUUID());
		if (f == null || target.distanceToSqr(f[0], f[1], f[2]) > 30 * 30) {
			f = new double[] { target.x, target.y, target.z, yaw, nanos };
			FOLLOW.put(p.getUUID(), f);
		}
		double dt = Math.min(0.1, (nanos - f[4]) / 1.0e9);
		f[4] = nanos;
		double k = 1.0 - Math.exp(-dt * 5.0);
		f[0] += (target.x - f[0]) * k;
		f[1] += (target.y - f[1]) * k;
		f[2] += (target.z - f[2]) * k;
		f[3] += Mth.wrapDegrees(yaw - (float) f[3]) * (1.0 - Math.exp(-dt * 7.0));
		if (alpha <= 0.01f) {
			return null;
		}
		Vec3 feet = new Vec3(f[0] - cam.x, f[1] - (1f - smooth(rise)) * 22f - cam.y, f[2] - cam.z);
		float scale = HEIGHT / 1.8f * (0.85f + 0.15f * rise);
		// by day the glow would wash out to white against the sky: the body is denser and the glow fainter
		float day = Mth.clamp((((net.minecraft.client.multiplayer.ClientLevel) p.level()).getSkyDarken(partial) - 0.2f) / 0.8f, 0f, 1f);
		return new Avatar(p, s, feet, (float) f[3], scale, alpha, age, day);
	}

	private static float smooth(float t) {
		return t * t * (3f - 2f * t);
	}

	/** The vanilla living-entity transform, at the giant's feet and size. */
	private static void transform(PoseStack pose, Avatar a) {
		pose.translate(a.feet.x, a.feet.y, a.feet.z);
		pose.mulPose(Axis.YP.rotationDegrees(180f - a.yaw));
		pose.scale(-a.scale, -a.scale, a.scale);
		pose.translate(0.0, -1.501, 0.0);
	}

	// ---------------------------------------------------------------- the pose

	private static boolean slim(AbstractClientPlayer p) {
		return p.getSkin().model() == PlayerSkin.Model.SLIM;
	}

	private static PlayerModel<AbstractClientPlayer> model(Map<Boolean, PlayerModel<AbstractClientPlayer>> cache, boolean slim, float grow) {
		return cache.computeIfAbsent(slim,
				s -> new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(grow), s), 64, 64).bakeRoot(), s));
	}

	/** Poses {@code m} like its caster (vanilla's own animation, so the mod's pose mixins apply too), then the Avatar's own touches. */
	private static void pose(PlayerModel<AbstractClientPlayer> m, Avatar a, float partial) {
		AbstractClientPlayer p = a.player;
		m.attackTime = p.getAttackAnim(partial);
		m.riding = false;
		m.young = false;
		m.crouching = p.isCrouching();
		float walk = p.walkAnimation.position(partial);
		float speed = Math.min(1f, p.walkAnimation.speed(partial)) * 0.55f; // a giant's stride: slower-looking, never a splits
		float body = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
		float head = Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot);
		float pitch = Mth.clamp(p.getViewXRot(partial), -60f, 60f);
		m.setupAnim(p, walk, speed, p.tickCount + partial, Mth.clamp(Mth.wrapDegrees(head - body), -75f, 75f), pitch);
		// arms a little out from the sides, breathing
		float breathe = Mth.sin(a.age * 0.08f) * 0.04f;
		m.leftArm.zRot -= 0.14f + breathe;
		m.rightArm.zRot += 0.14f + breathe;
		// the slam: the right arm swept up high, then smashed down in front
		float slam = a.player.level().getGameTime() - a.state.avatarSlamAt + partial;
		if (a.state.avatarSlamAt > 0L && slam < 16f) {
			float t = slam / 16f;
			float x = t < 0.35f ? Mth.lerp(smooth(t / 0.35f), -0.4f, -2.95f) : Mth.lerp(smooth(Math.min(1f, (t - 0.35f) / 0.2f)), -2.95f, -1.0f);
			float w = t < 0.8f ? 1f : 1f - smooth((t - 0.8f) / 0.2f);
			m.rightArm.xRot = Mth.lerp(w, m.rightArm.xRot, x);
			m.rightArm.yRot = Mth.lerp(w, m.rightArm.yRot, 0f);
			m.rightArm.zRot = Mth.lerp(w, m.rightArm.zRot, 0.08f);
			m.head.xRot = Mth.lerp(w * (t < 0.35f ? 0.3f : 1f), m.head.xRot, 0.35f);
		}
		// the mixins may have hidden a part for the caster's own suit; the projection wears everything
		for (ModelPart part : new ModelPart[] { m.head, m.hat, m.body, m.jacket, m.leftArm, m.leftSleeve, m.rightArm, m.rightSleeve, m.leftLeg,
				m.leftPants, m.rightLeg, m.rightPants }) {
			part.visible = true;
		}
		m.hat.copyFrom(m.head);
		m.jacket.copyFrom(m.body);
		m.leftSleeve.copyFrom(m.leftArm);
		m.rightSleeve.copyFrom(m.rightArm);
		m.leftPants.copyFrom(m.leftLeg);
		m.rightPants.copyFrom(m.rightLeg);
	}

	// ---------------------------------------------------------------- drawing

	private static void body(PoseStack pose, Avatar a, Pass pass, float partial) {
		boolean slim = slim(a.player);
		PlayerModel<AbstractClientPlayer> m = model(BODY, slim, 0f);
		pose(m, a, partial);
		int colour = (Math.round(255 * (ALPHA + DAY_ALPHA * a.day) * a.alpha) << 24) | 0xFFF4D8;
		m.renderToBuffer(pose, source.getBuffer(pass.type(slim ? TEX_SLIM : TEX)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, colour);
		cloak(pose, a, new Tint(source.getBuffer(pass.type(CLOAK)), colour), m, partial);
	}

	/** The Cloak of Destiny on the shared cloth mesh, hanging from the shoulders, swinging with the walk and streaming in flight. */
	private static void cloak(PoseStack pose, Avatar a, VertexConsumer vc, PlayerModel<AbstractClientPlayer> m, float partial) {
		AbstractClientPlayer p = a.player;
		double speed = p.getDeltaMovement().horizontalDistance();
		float walk = Math.min(1f, p.walkAnimation.speed(partial));
		float swing = 7f + walk * 28f + Mth.sin(a.age * 0.06f) * 2.5f;
		if (DoctorFate.isFlying(p)) {
			swing = Math.max(swing, (float) Mth.clamp(10.0 + speed * 110.0, 10.0, 75.0));
		}
		float side = Mth.sin(a.age * 0.045f) * 3f;
		pose.pushPose();
		if (m.crouching) {
			pose.translate(0f, 1.85f / 16f, 1.4f / 16f);
		}
		pose.translate(0f, -0.035f, 0.195f);
		collar(vc, pose.last());
		pose.mulPose(Axis.XP.rotationDegrees(swing));
		pose.mulPose(Axis.ZP.rotationDegrees(side / 2f));
		pose.mulPose(Axis.YP.rotationDegrees(-side / 2f));
		MoonKnightCapeLayer.drawCape(vc, pose.last(), LightTexture.FULL_BRIGHT, 0.0, a.age, speed, true);
		pose.popPose();
	}

	/** The cloak's top edge carried forward over the shoulders (as {@code FlowingCapeLayer} draws it). */
	private static void collar(VertexConsumer vc, PoseStack.Pose pose) {
		Vec3[] back = MoonKnightCapeLayer.section(0.0, 0.0, 0.0);
		int n = back.length;
		for (int i = 0; i < n - 1; i++) {
			Vec3 b0 = back[i];
			Vec3 b1 = back[i + 1];
			Vec3 f0 = new Vec3(b0.x * 0.6, -0.002, -0.19);
			Vec3 f1 = new Vec3(b1.x * 0.6, -0.002, -0.19);
			float u0 = (float) i / (n - 1) * 0.5f;
			float u1 = (float) (i + 1) / (n - 1) * 0.5f;
			MoonKnightCapeLayer.quad(vc, pose, LightTexture.FULL_BRIGHT, f0, f1, b1, b0, u0, 0f, u1, 0.03f);
		}
	}

	/** The additive glow: the suit on two puffed-out shells, then the eye slits. */
	private static void glow(PoseStack pose, Avatar a, float partial) {
		boolean slim = slim(a.player);
		ResourceLocation tex = slim ? TEX_SLIM : TEX;
		float pulse = (0.9f + 0.1f * Mth.sin(a.age * 0.12f)) * (1f - DAY_DIM * a.day);
		PlayerModel<AbstractClientPlayer> near = model(NEAR, slim, SHELL_NEAR);
		pose(near, a, partial);
		near.renderToBuffer(pose, source.getBuffer(RenderType.eyes(tex)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, grey(GLOW_NEAR * a.alpha * pulse));
		PlayerModel<AbstractClientPlayer> far = model(FAR, slim, SHELL_FAR);
		pose(far, a, partial);
		far.renderToBuffer(pose, source.getBuffer(RenderType.eyes(tex)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, grey(GLOW_FAR * a.alpha * pulse));
		// the eyes: blazing slits, and a wider bloom round them
		if (eyeModel == null) {
			eyeModel = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.08f), false), 64, 64).bakeRoot(), false);
			eyeBloom = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.4f), false), 64, 64).bakeRoot(), false);
		}
		for (PlayerModel<AbstractClientPlayer> e : List.of(eyeModel, eyeBloom)) {
			e.head.copyFrom(near.head);
			e.head.visible = true;
			e.head.render(pose, source.getBuffer(RenderType.eyes(EYES)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
					grey((e == eyeModel ? 1f : 0.45f) * a.alpha * (0.85f + 0.15f * Mth.sin(a.age * 0.3f))));
		}
	}

	/** A few faint ankhs drifting up round the giant, facing the camera (world space, camera-relative through FateGlyphs). */
	private static void ankhs(Avatar a, Vec3 cam) {
		Vec3 centre = a.feet.add(cam);
		for (int i = 0; i < 6; i++) {
			float t = (a.age * 0.006f + i / 6f) % 1f;
			double ang = i * 1.047 + a.age * 0.004;
			double r = 10.0 + 2.0 * Math.sin(i * 2.3);
			Vec3 c = centre.add(Math.cos(ang) * r, 4.0 + t * 32.0, Math.sin(ang) * r);
			Vec3 toCam = cam.subtract(c);
			Vec3 flat = new Vec3(toCam.x, 0, toCam.z);
			if (flat.lengthSqr() < 1.0e-4) {
				continue;
			}
			flat = flat.normalize();
			Vec3 right = new Vec3(flat.z, 0, -flat.x);
			float fade = Mth.sin(t * Mth.PI);
			FateGlyphs.ankh(c, right, new Vec3(0, 1, 0), 2.6, 0.07, 0xFFC93A, 0.38f * fade * a.alpha);
		}
	}

	private static int grey(float k) {
		int g = Math.round(255 * Mth.clamp(k, 0f, 1f));
		return 0xFF000000 | (g << 16) | (g << 8) | g;
	}

	// ---------------------------------------------------------------- dust motes

	/** Gold motes rising through each standing giant. */
	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.isPaused() || FOLLOW.isEmpty()) {
			return;
		}
		RandomSource r = mc.level.random;
		for (AbstractClientPlayer p : mc.level.players()) {
			double[] f = FOLLOW.get(p.getUUID());
			if (f == null || !DoctorFate.avatarActive(p)) {
				continue;
			}
			for (int i = 0; i < 3; i++) {
				double x = f[0] + (r.nextDouble() - 0.5) * 12.0;
				double y = f[1] + r.nextDouble() * HEIGHT;
				double z = f[2] + (r.nextDouble() - 0.5) * 12.0;
				mc.level.addParticle(DoctorFate.dust(DoctorFate.GOLD, 1.6f), x, y, z, 0.0, 0.04, 0.0);
			}
		}
	}

	// ---------------------------------------------------------------- render types

	private enum Pass {
		DEPTH, COLOUR;

		RenderType type(ResourceLocation texture) {
			return (this == DEPTH ? AvatarRenderType.DEPTH : AvatarRenderType.COLOUR).apply(texture);
		}
	}

	/**
	 * The two see-through passes (the speedster after-images' recipe, {@code GhostCopies}, but with culling off so the cloak shows
	 * from both sides): depth only, pushed back by polygon offset; then colour with a strict {@code LESS} test that writes depth.
	 */
	private static final class AvatarRenderType extends RenderType {
		static final Function<ResourceLocation, RenderType> DEPTH = Util.memoize(t -> new AvatarRenderType(t, true));
		static final Function<ResourceLocation, RenderType> COLOUR = Util.memoize(t -> new AvatarRenderType(t, false));

		private AvatarRenderType(ResourceLocation texture, boolean depth) {
			super("projecthero_fate_avatar_" + (depth ? "depth" : "colour"), DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false,
					false, setup(texture, depth), clear(depth));
		}

		private static Runnable setup(ResourceLocation texture, boolean depth) {
			TextureStateShard tex = new TextureStateShard(texture, false, false);
			return () -> {
				RENDERTYPE_ENTITY_TRANSLUCENT_SHADER.setupRenderState();
				tex.setupRenderState();
				LIGHTMAP.setupRenderState();
				OVERLAY.setupRenderState();
				RenderSystem.disableCull();
				RenderSystem.enableDepthTest();
				if (depth) {
					NO_TRANSPARENCY.setupRenderState();
					RenderSystem.depthFunc(GL11.GL_LEQUAL);
					DEPTH_WRITE.setupRenderState();
					RenderSystem.enablePolygonOffset();
					RenderSystem.polygonOffset(1.0f, 2.0f);
				} else {
					TRANSLUCENT_TRANSPARENCY.setupRenderState();
					RenderSystem.depthFunc(GL11.GL_LESS);
					COLOR_DEPTH_WRITE.setupRenderState();
				}
			};
		}

		private static Runnable clear(boolean depth) {
			return () -> {
				if (depth) {
					RenderSystem.polygonOffset(0.0f, 0.0f);
					RenderSystem.disablePolygonOffset();
					DEPTH_WRITE.clearRenderState();
					NO_TRANSPARENCY.clearRenderState();
				} else {
					COLOR_DEPTH_WRITE.clearRenderState();
					TRANSLUCENT_TRANSPARENCY.clearRenderState();
				}
				RenderSystem.depthFunc(GL11.GL_LEQUAL);
				RenderSystem.enableCull();
				OVERLAY.clearRenderState();
				LIGHTMAP.clearRenderState();
				RENDERTYPE_ENTITY_TRANSLUCENT_SHADER.clearRenderState();
			};
		}
	}

	/** Multiplies every vertex colour by {@code argb} (the cloak's mesh writes plain white). */
	private record Tint(VertexConsumer d, int argb) implements VertexConsumer {
		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			d.addVertex(x, y, z);
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			d.setColor(r * ((argb >> 16) & 255) / 255, g * ((argb >> 8) & 255) / 255, b * (argb & 255) / 255, a * ((argb >>> 24) & 255) / 255);
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			d.setUv(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			d.setUv1(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			d.setUv2(u, v);
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			d.setNormal(x, y, z);
			return this;
		}
	}
}
