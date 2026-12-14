package com.projecthero.mod.client.saiyan.ape;

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.saiyan.ape.ApeConfig;
import com.projecthero.mod.saiyan.ape.ApeState;
import com.projecthero.mod.saiyan.ape.SaiyanApe;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** v0.18.2: the Great Ape on the client: the Mouth Blast, the red eyes before the change, smoothed size and airtime per ape. */
public final class ApeClient {
	private static final ResourceLocation EYES = ProjectHeroMod.id("textures/entity/saiyan/great_ape_eyes.png");
	/** v0.18.7 Vegeta path: Ultra Ego's magenta eyes. */
	private static final ResourceLocation EGO_EYES = ProjectHeroMod.id("textures/entity/saiyan/ultra_ego_eyes.png");

	private static final class Track {
		float scale = 1f;
		float scaleO = 1f;
		int air;
	}

	private static final Map<Player, Track> TRACKS = new WeakHashMap<>();

	private ApeClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(ApeClient::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(ApeClient::render);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer players) {
				helper.register(new Eyes(players));
			}
		});
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null) {
			TRACKS.clear();
			return;
		}
		if (mc.isPaused()) {
			return;
		}
		for (AbstractClientPlayer p : mc.level.players()) {
			ApeState s = SaiyanApe.state(p);
			if (s == null) {
				TRACKS.remove(p);
				continue;
			}
			Track t = TRACKS.computeIfAbsent(p, k -> {
				Track n = new Track();
				n.scale = p.getScale();
				return n;
			});
			t.scaleO = t.scale;
			t.scale = p.getScale();
			t.air = p.onGround() || p.isInWater() ? 0 : t.air + 1;
			if (s.move() != SaiyanApe.MOVE_NONE && s.move() != SaiyanApe.MOVE_LAND) {
				p.yBodyRot = Mth.rotLerp(0.5f, p.yBodyRot, p.getYHeadRot()); // a move faces where he looks
			}
		}
	}

	static float scale(Player p, float partial) {
		Track t = TRACKS.get(p);
		return t == null ? p.getScale() : Mth.lerp(partial, t.scaleO, t.scale);
	}

	static int airTicks(Player p) {
		Track t = TRACKS.get(p);
		return t == null ? 0 : t.air;
	}

	/** The heartbeats: the player's own body shakes harder and harder before the ape bursts out. */
	public static void tremble(AbstractClientPlayer p, ApeState s, float partial, PoseStack pose) {
		float age = p.level().getGameTime() + partial - s.since();
		float k = Mth.clamp(age / ApeConfig.BODY_AT, 0f, 1f) * 0.045f;
		pose.translate(Mth.sin(age * 9.7f) * k, 0f, Mth.cos(age * 8.3f) * k);
	}

	// ---------------------------------------------------------------- the Mouth Blast

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		for (AbstractClientPlayer p : mc.level.players()) {
			ApeState s = SaiyanApe.state(p);
			if (s != null && (s.move() == SaiyanApe.MOVE_CHARGE || s.move() == SaiyanApe.MOVE_FIRE) && !BeamClashClient.hides(p)) {
				blast(ctx.matrixStack(), ctx.consumers(), ctx.camera().getPosition(), p, s, partial);
			}
		}
	}

	private static void blast(PoseStack pose, MultiBufferSource buffers, Vec3 cam, AbstractClientPlayer p, ApeState s, float partial) {
		float t = p.level().getGameTime() + partial;
		float age = t - s.moveAt();
		int rgb = SaiyanApe.blastRgb(s.golden());
		boolean own = ApeRenderer.firstPerson(p);
		Vec3 look = p.getViewVector(partial);
		Vec3 from = SaiyanApe.mouth(p, partial, s.move() == SaiyanApe.MOVE_FIRE);
		if (own) {
			from = p.getEyePosition(partial).add(look.scale(2.6)).add(0, -1.5, 0); // below the eye, or it fills the view
		}
		if (s.move() == SaiyanApe.MOVE_CHARGE) {
			float charge = Mth.clamp(age / ApeConfig.BLAST_FULL_CHARGE, 0f, 1f);
			float rad = (0.15f + 0.6f * charge) * (0.92f + 0.08f * Mth.sin(t * 2.6f)) * (own ? 0.6f : 1f);
			sphere(pose, cam, buffers, false, from, rad * 0.5f, 0xFFFFFF, 1f);
			sphere(pose, cam, buffers, false, from, rad, rgb, 0.5f);
			sphere(pose, cam, buffers, true, from, rad * 1.8f, rgb, 0.18f);
			if (p.getRandom().nextFloat() < 0.5f) { // motes drawn into the mouth
				Vec3 off = new Vec3(p.getRandom().nextGaussian(), p.getRandom().nextGaussian(), p.getRandom().nextGaussian()).normalize().scale(2.2);
				p.level().addParticle(ParticleTypes.END_ROD, from.x + off.x, from.y + off.y, from.z + off.z, -off.x * 0.12, -off.y * 0.12, -off.z * 0.12);
			}
			return;
		}
		Vec3 d = SaiyanApe.blastEnd(p, partial).getLocation().subtract(from);
		float len = (float) d.length();
		float fade = Mth.clamp((ApeConfig.BLAST_TICKS - age) / 5f, 0f, 1f);
		if (len < 0.05f || fade <= 0f) {
			return;
		}
		float grow = Mth.clamp(age / 3f, 0f, 1f);
		float width = (1.2f + 0.6f * s.charge()) * fade * (own ? 0.55f : 1f);
		float pulse = 1f + 0.08f * Mth.sin(t * 3.1f);
		Vector3f dir = new Vector3f((float) d.x, (float) d.y, (float) d.z).normalize();
		Vector3f a = new Vector3f(dir).cross(Math.abs(dir.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize();
		Vector3f b = new Vector3f(dir).cross(a).normalize();
		pose.pushPose();
		pose.translate(from.x - cam.x, from.y - cam.y, from.z - cam.z);
		Matrix4f m = pose.last().pose();
		float reach = len * grow;
		// narrow at the teeth, opening out
		tube(buffer(buffers, false), m, dir, a, b, reach, 0.12f * width * pulse, 0.26f * width * pulse, 12, 0xFFFFFF, 1f);
		// a solid coat of colour (pure glow washes out to white against the day sky), then the glow
		tube(buffer(buffers, false), m, dir, a, b, reach, 0.22f * width * pulse, 0.5f * width * pulse, 14, rgb, 0.5f);
		tube(buffer(buffers, true), m, dir, a, b, reach, 0.35f * width, 0.8f * width, 16, rgb, 0.16f);
		for (int k = 0; k < 3; k++) {
			helix(buffer(buffers, true), m, dir, a, b, reach, 0.6f * width, -t * 0.9f + k * Mth.TWO_PI / 3f, 0.09f);
		}
		pose.popPose();
		Vec3 end = from.add(d.scale(grow));
		float boil = 0.85f + 0.15f * Mth.sin(t * 4.7f);
		sphere(pose, cam, buffers, false, end, 0.6f * width * boil, 0xFFFFFF, 1f);
		sphere(pose, cam, buffers, false, end, 1.0f * width * boil, rgb, 0.45f);
		sphere(pose, cam, buffers, true, end, 1.5f * width * boil, rgb, 0.2f);
		if (!own) {
			sphere(pose, cam, buffers, true, from, 0.4f * width, rgb, 0.3f);
		}
	}

	private static VertexConsumer buffer(MultiBufferSource buffers, boolean glow) {
		return buffers.getBuffer(glow ? RenderType.lightning() : RenderType.debugQuads());
	}

	private static void sphere(PoseStack pose, Vec3 cam, MultiBufferSource buffers, boolean glow, Vec3 at, float rad, int rgb, float alpha) {
		pose.pushPose();
		pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		Matrix4f m = pose.last().pose();
		VertexConsumer vc = buffer(buffers, glow);
		int rings = 7, seg = 12;
		for (int i = 0; i < rings; i++) {
			float t0 = Mth.PI * i / rings - Mth.HALF_PI, t1 = Mth.PI * (i + 1) / rings - Mth.HALF_PI;
			for (int j = 0; j < seg; j++) {
				float p0 = Mth.TWO_PI * j / seg, p1 = Mth.TWO_PI * (j + 1) / seg;
				quad(vc, m, ball(t0, p0, rad), ball(t0, p1, rad), ball(t1, p1, rad), ball(t1, p0, rad), rgb, alpha);
			}
		}
		pose.popPose();
	}

	private static Vector3f ball(float lat, float lon, float rad) {
		return new Vector3f(Mth.cos(lat) * Mth.cos(lon) * rad, Mth.sin(lat) * rad, Mth.cos(lat) * Mth.sin(lon) * rad);
	}

	private static Vector3f round(Vector3f dir, Vector3f a, Vector3f b, float along, float angle, float rad) {
		return new Vector3f(dir).mul(along).add(new Vector3f(a).mul(Mth.cos(angle) * rad)).add(new Vector3f(b).mul(Mth.sin(angle) * rad));
	}

	/** {@code r0} wide at the mouth, {@code r1} from 5 blocks out. */
	private static void tube(VertexConsumer vc, Matrix4f m, Vector3f dir, Vector3f a, Vector3f b, float len, float r0, float r1, int sides, int rgb,
			float alpha) {
		float neck = Math.min(5f, len);
		float mid = Mth.lerp(neck / 5f, r0, r1);
		for (int i = 0; i < sides; i++) {
			float t0 = i * Mth.TWO_PI / sides, t1 = (i + 1) * Mth.TWO_PI / sides;
			quad(vc, m, round(dir, a, b, 0f, t0, r0), round(dir, a, b, 0f, t1, r0), round(dir, a, b, neck, t1, mid), round(dir, a, b, neck, t0, mid), rgb,
					alpha);
			if (len > neck) {
				quad(vc, m, round(dir, a, b, neck, t0, mid), round(dir, a, b, neck, t1, mid), round(dir, a, b, len, t1, r1),
						round(dir, a, b, len, t0, r1), rgb, alpha);
			}
		}
	}

	private static void helix(VertexConsumer vc, Matrix4f m, Vector3f dir, Vector3f a, Vector3f b, float len, float rad, float phase, float w) {
		int steps = Math.max(4, (int) (len * 4));
		for (int i = 0; i < steps; i++) {
			float s0 = i * len / steps, s1 = (i + 1) * len / steps;
			float r0 = rad * Math.min(1f, 0.5f + s0 / 10f), r1 = rad * Math.min(1f, 0.5f + s1 / 10f);
			quad(vc, m, round(dir, a, b, s0, phase + s0, r0 - w), round(dir, a, b, s1, phase + s1, r1 - w), round(dir, a, b, s1, phase + s1, r1 + w),
					round(dir, a, b, s0, phase + s0, r0 + w), 0xFFF4F0, 0.5f);
		}
	}

	/** Both windings, so it shows from either side. */
	private static void quad(VertexConsumer vc, Matrix4f m, Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, int rgb, float alpha) {
		int argb = (Math.round(alpha * 255f) << 24) | (rgb & 0xFFFFFF);
		for (Vector3f p : new Vector3f[] { p0, p1, p2, p3, p3, p2, p1, p0 }) {
			vc.addVertex(m, p.x, p.y, p.z).setColor(argb);
		}
	}

	// ---------------------------------------------------------------- the red eyes

	/** The player's eyes burn red while his heart pounds. */
	private static final class Eyes extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
		Eyes(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
				float partial, float age, float yaw, float pitch) {
			if (SaiyanApe.state(player) != null && !player.isInvisible()) {
				getParentModel().head.render(pose, buffers.getBuffer(RenderType.eyes(EYES)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
			} else if (!player.isInvisible() && com.projecthero.mod.client.saiyan.SaiyanFx.look(player) == com.projecthero.mod.saiyan.SaiyanLook.ULTRA_EGO
					&& getParentModel().head.visible) {
				getParentModel().head.render(pose, buffers.getBuffer(RenderType.eyes(EGO_EYES)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
			}
		}
	}
}
