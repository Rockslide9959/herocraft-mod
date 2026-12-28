package com.projecthero.mod.client.incursion;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.incursion.latveria.LatveriaScenes;
import com.projecthero.mod.incursion.other.OtherEarth;
import com.projecthero.mod.incursion.other.OtherItems;
import com.projecthero.mod.incursion.other.OtherPlan;
import com.projecthero.mod.incursion.other.OtherScenes;
import com.projecthero.mod.incursion.other.SpiderBotEntity;
import com.projecthero.mod.incursion.other.SuperiorEntity;
import com.projecthero.mod.incursion.other.SuperiorGear;
import com.projecthero.mod.incursion.other.SuperiorWebEntity;
import com.projecthero.mod.incursion.other.WebBarPayload;
import com.projecthero.mod.incursion.other.WebTrap;
import com.projecthero.mod.space.SpaceDimensions;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: what a player sees of the other Earth outside its scenes: the Superior Spider-Man's things, the rain, the sign, and the Earths in the sky. */
final class OtherClient {
	private static WebBarPayload bar = new WebBarPayload(0, 0, 0, 0);
	private static int barAge, flash;
	private static boolean lastHit;
	private static final int PERIOD = 34;

	private OtherClient() {
	}

	static void initialize() {
		SuperiorFx fx = new SuperiorFx();
		for (LatveriaScenes.Cut c : OtherScenes.all()) {
			CinematicClient.register(c.id, fx);
		}
		EntityRendererRegistry.register(OtherItems.SUPERIOR, SuperiorRenderer::new);
		EntityRendererRegistry.register(OtherItems.WEB, WebRenderer::new);
		EntityRendererRegistry.register(OtherItems.BOT, BotRenderer::new);
		ArmorRenderer.register(new Suit(), OtherItems.suit().toArray(new net.minecraft.world.item.Item[0]));
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
			if (renderer instanceof PlayerRenderer p) {
				helper.register(new OnPlayers(p));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(WebBarPayload.TYPE, (m, ctx) -> ctx.client().execute(() -> {
			if (bar.open() == 0) {
				barAge = 0;
				flash = 0;
			} else if (m.hits() != bar.hits() || m.misses() != bar.misses()) {
				lastHit = m.hits() > bar.hits();
				flash = 8;
			}
			bar = m;
		}));
		ClientPreAttackCallback.EVENT.register((mc, p, clicks) -> {
			if (bar.open() == 0) {
				return false;
			}
			if (clicks > 0) {
				ClientPlayNetworking.send(new WebBarPayload(1, green(0) ? 1 : 0, 0, bar.seed()));
			}
			return true;
		});
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(() -> bar = new WebBarPayload(0, 0, 0, 0)));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.level == null || mc.isPaused()) {
				return;
			}
			barAge++;
			flash--;
			if (mc.level.dimension() == OtherEarth.DIMENSION) {
				mc.level.setRainLevel(1); // it always rains there
			}
		});
		WorldRenderEvents.AFTER_ENTITIES.register(OtherClient::world);
		HudRenderCallback.EVENT.register(OtherClient::hud);
	}

	// ================================================================ the bar

	private static float marker(float partial) {
		float u = (barAge + partial + bar.seed() % PERIOD) % PERIOD / PERIOD * 2;
		return u < 1 ? u : 2 - u;
	}

	/** Where the green part begins: somewhere else after every hit, and narrower. */
	private static float from() {
		return .12f + .5f * Hex.hash(bar.seed(), bar.hits() * 7 + bar.misses(), 5);
	}

	private static float wide() {
		return .26f - .04f * bar.hits();
	}

	private static boolean green(float partial) {
		float m = marker(partial);
		return m >= from() - .015f && m <= from() + wide() + .015f;
	}

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || bar.open() == 0 || CinematicClient.active()) {
			return;
		}
		int w = 160, x = (g.guiWidth() - w) / 2, y = g.guiHeight() / 2 + 28, f = x + Math.round(w * from()), t = f + Math.round(w * wide()), m = x + Math.round(w * marker(delta.getGameTimeDeltaPartialTick(false)));
		g.fill(x - 2, y - 2, x + w + 2, y + 10, 0xD0101216);
		g.fill(x, y, x + w, y + 8, flash > 0 ? lastHit ? 0xFF1E5A2E : 0xFF6A1A1A : 0xFF33363E);
		g.fill(f, y, t, y + 8, 0xFF3CC860);
		g.fill(f, y, t, y + 2, 0xFF8CF0A4);
		g.fill(m - 1, y - 3, m + 2, y + 11, 0xFFFFFFFF);
		for (int i = 0; i < WebTrap.HITS; i++) {
			int px = g.guiWidth() / 2 - WebTrap.HITS * 6 + i * 12;
			g.fill(px, y + 14, px + 10, y + 18, i < bar.hits() ? 0xFF3CC860 : 0xFF33363E);
		}
		Component text = Component.translatable("hud.projecthero.web_bar", mc.options.keyAttack.getTranslatedKeyMessage(), WebTrap.MISSES - bar.misses());
		int tw = mc.font.width(text);
		float fit = Math.min(1, (g.guiWidth() - 20f) / tw);
		g.pose().pushPose();
		g.pose().translate(g.guiWidth() / 2f, y - 14, 0);
		g.pose().scale(fit, fit, 1);
		g.drawString(mc.font, text, -tw / 2, 0, 0xFFFFFFFF, true);
		g.pose().popPose();
	}

	// ================================================================ the world

	/** Where our Earth hangs over his City. */
	private static final Vec3 OURS = MachineClient.OURS;
	static final double YAW = Math.atan2(OURS.z, OURS.x), HEIGHT = Math.asin(OURS.y);

	private static CompletableFuture<OtherPlan> plan;
	private static int planned = Integer.MIN_VALUE;

	private static OtherPlan plan(double x) {
		int n = OtherPlan.numberAt(x);
		if (plan == null || planned != n) {
			planned = n;
			plan = CompletableFuture.supplyAsync(() -> OtherPlan.of(n));
		}
		return plan.isDone() && !plan.isCompletedExceptionally() ? plan.join() : null;
	}

	private static void world(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.matrixStack() == null) {
			return;
		}
		Vec3 eye = ctx.camera().getPosition();
		float time = (mc.level.getGameTime() % 72000 + ctx.tickCounter().getGameTimeDeltaPartialTick(false)) / 20, far = Math.max(48, mc.gameRenderer.getRenderDistance());
		if (mc.level.dimension() == SpaceDimensions.SPACE && IncursionClient.coming()) {
			Vec3 c = OtherEarth.IN_SPACE.subtract(eye);
			double d = c.length();
			float k = d > far * 1.4 ? (float) (far * 1.4 / d) : 1;
			BattleworldFx.earths(b -> BlockEarth.of(true).draw(b, c.scale(k).toVector3f(), (float) OtherEarth.RADIUS * k, .3f, .6f + time * .01f, new Vector3f(-.75f, .28f, .6f).normalize(), 1.2f, null, null, null, 0, 1));
		}
		if (mc.level.dimension() != OtherEarth.DIMENSION) {
			return;
		}
		// our own Earth over his City
		Vec3 c = OURS.scale(far * 1.5);
		if (IncursionClient.orb()) BattleworldFx.earths(b -> BlockEarth.of(false).draw(b, c.toVector3f(), far * 1.5f * IncursionClient.wide(), .3f, 2.2f + time * .02f, null, .5f, null, null, new float[] { .06f, .09f, .17f }, .42f, 1));
		CinematicClient.Playing scene = CinematicClient.mine();
		Vec3 roof = null;
		OtherPlan here = plan(eye.x);
		boolean scenes = scene != null && OtherScenes.all().contains(scene.script);
		if (here != null) {
			RoofGlow.draw(ctx, mc.renderBuffers().bufferSource(), here.onRoof(0, 0, 0), !scenes && mc.player != null && mc.player.getAttachedOrElse(OtherEarth.GUIDED, false), time, far);
		}
		if (scenes) {
			roof = scene.focus;
		} else {
			roof = here == null ? null : here.onRoof(0, 0, 0);
		}
		if (roof != null && roof.distanceToSqr(eye) < 160 * 160) {
			PoseStack stack = ctx.matrixStack();
			MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
			Vec3 o = roof.add(SuperiorFx.CORNER);
			stack.pushPose();
			stack.translate(o.x - eye.x, o.y - eye.y, o.z - eye.z);
			sign(new Strands(buffers.getBuffer(Strands.TYPE), stack.last()));
			stack.popPose();
			buffers.endBatch(Strands.TYPE);
		}
	}

	private static SuperiorFigure hanger;

	/** The steel sign he hangs from, its corner at the origin: a box with a red front on a bent post. */
	private static void sign(Strands s) {
		if (hanger == null) {
			hanger = new SuperiorFigure();
			hanger.solve(SuperiorFx.HANG, 0, 1, true);
		}
		int light = net.minecraft.client.renderer.LightTexture.pack(9, 8), body = 0x2A2C33, rim = 0x44474F, post = 0x26282E;
		Vector3f o = new Vector3f(), r = new Vector3f(-1, 0, 0), f = new Vector3f(0, 0, 1);
		s.box(o, r, f, -.08f, 1.8f, -.62f, .06f, -.85f, -.06f, body, light);
		s.box(o, r, f, -.11f, 1.82f, .02f, .09f, -.88f, -.03f, rim, light);
		s.box(o, r, f, -.11f, 1.82f, -.66f, -.6f, -.88f, -.03f, rim, light);
		s.box(o, r, f, .08f, 1.8f, -.5f, -.08f, -.06f, -.03f, 0xA0282A, Strands.BRIGHT);
		Vector3f rf = new Vector3f(hanger.rf).sub(hanger.rh).add(-.14f, -.1f, -.1f), lf = new Vector3f(hanger.lf).sub(hanger.rh).add(-.16f, 0, -.1f), low = new Vector3f(lf).add(-.1f, -.75f, 0), end = new Vector3f(low).add(.5f, -3.2f, 0);
		Vector3f[] p = { new Vector3f(-.75f, -.6f, -.4f), rf, lf, low, end, new Vector3f(end.x, (float) -SuperiorFx.CORNER.y, end.z) };
		for (int i = 0; i < p.length - 1; i++) {
			s.bar(p[i], p[i + 1], .1f, .1f, post, light);
			s.bar(new Vector3f(p[i]).lerp(p[i + 1], .04f), new Vector3f(p[i]).lerp(p[i + 1], .1f), .125f, .125f, rim, light);
		}
	}

	// ================================================================ his webs and his robots

	private static final class WebRenderer extends EntityRenderer<SuperiorWebEntity> {
		WebRenderer(EntityRendererProvider.Context c) {
			super(c);
		}

		@Override
		public boolean shouldRender(SuperiorWebEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
			return e.kind() == SuperiorWebEntity.ROPE || super.shouldRender(e, f, x, y, z);
		}

		@Override
		public ResourceLocation getTextureLocation(SuperiorWebEntity e) {
			return SuperiorFigure.SKIN;
		}

		@Override
		public void render(SuperiorWebEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
			stack.pushPose();
			Strands s = new Strands(buffers.getBuffer(Strands.TYPE), stack.last());
			float t = e.tickCount + partial;
			Vec3 v = e.getDeltaMovement();
			Vector3f d = v.lengthSqr() < 1e-4 ? new Vector3f(0, 0, 1) : v.normalize().toVector3f(), x = new Vector3f(d).cross(Math.abs(d.y) > .95f ? 1 : 0, Math.abs(d.y) > .95f ? 0 : 1, 0).normalize(), y = new Vector3f(x).cross(d);
			int bright = Math.max(light, net.minecraft.client.renderer.LightTexture.pack(10, 8));
			switch (e.kind()) {
				case SuperiorWebEntity.SHOT -> {
					s.bar(new Vector3f(d).mul(-.15f), new Vector3f(d).mul(.15f), .09f, .09f, Strands.WEB, bright);
					s.bar(new Vector3f(d).mul(-1.1f), new Vector3f(d).mul(-.15f), .008f, .05f, Strands.WEB, bright);
				}
				case SuperiorWebEntity.TIE -> { // two weights with a rope between them, turning
					Vector3f q = new Vector3f(x).mul(Mth.cos(t * .9f)).add(new Vector3f(y).mul(Mth.sin(t * .9f))).mul(.5f), o = new Vector3f(q).negate();
					s.bar(o, q, .02f, .02f, Strands.WEB, bright);
					s.bar(new Vector3f(q).mul(.8f), new Vector3f(q).mul(1.15f), .13f, .13f, Strands.WEB, bright);
					s.bar(new Vector3f(o).mul(.8f), new Vector3f(o).mul(1.15f), .13f, .13f, Strands.WEB, bright);
				}
				case SuperiorWebEntity.ROPE -> {
					Entity who = e.level().getEntity(e.tied());
					if (who != null) {
						Vector3f c = who.getPosition(partial).add(0, who.getBbHeight() * .5, 0).subtract(e.getPosition(partial)).toVector3f();
						for (int i = 0; i < 4; i++) {
							double a = i * 1.571 + .4;
							s.bar(new Vector3f((float) Math.cos(a) * .35f, (float) Math.sin(a) * .45f, (float) Math.cos(a) * .2f), new Vector3f(c).add(0, (i - 1.5f) * .3f, 0), .02f, .03f, Strands.WEB, bright);
						}
						for (int i = 0; i < 5; i++) { // round them
							float h = -.55f + i * .27f, w = .36f, q = i % 2 == 0 ? .07f : -.07f;
							Vector3f[] p = { new Vector3f(-w, h - q, -w), new Vector3f(w, h + q, -w), new Vector3f(w, h - q, w), new Vector3f(-w, h + q, w) };
							for (int j = 0; j < 4; j++) {
								s.bar(new Vector3f(p[j]).add(c), new Vector3f(p[(j + 1) % 4]).add(c), .02f, .02f, Strands.WEB, bright);
							}
						}
					}
				}
				case SuperiorWebEntity.BOMB -> {
					for (int i = 0; i < 3; i++) {
						double a = t * .5 + i * 2.1;
						Vector3f q = new Vector3f((float) Math.cos(a), .6f * (i - 1), (float) Math.sin(a)).normalize().mul(.24f);
						s.bar(new Vector3f(q).negate(), q, .17f, .17f, i == 1 ? 0xC8CDD6 : Strands.WEB, bright);
					}
				}
				case SuperiorWebEntity.NET -> s.web(new Vector3f(), x, y, Math.min(1.25f, .25f + t * .14f), t * .2f, .022f, bright);
				default -> {
					boolean on = t > SuperiorWebEntity.MINE_READY && (int) (t / 5) % 2 == 0;
					s.web(new Vector3f(0, .02f, 0), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), 1.1f * Math.min(1, t / 8), e.getId(), .018f, bright);
					s.bar(new Vector3f(0, 0, 0), new Vector3f(0, .12f, 0), .14f, .1f, 0x34363E, light);
					s.bar(new Vector3f(0, .12f, 0), new Vector3f(0, .17f, 0), .05f, .05f, on ? 0xFF4030 : 0x5A1612, on ? Strands.BRIGHT : light);
				}
			}
			stack.popPose();
		}
	}

	private static final class BotRenderer extends EntityRenderer<SpiderBotEntity> {
		BotRenderer(EntityRendererProvider.Context c) {
			super(c);
			shadowRadius = .25f;
		}

		@Override
		public ResourceLocation getTextureLocation(SpiderBotEntity e) {
			return SuperiorFigure.SKIN;
		}

		@Override
		public void render(SpiderBotEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
			stack.pushPose();
			float t = e.tickCount + partial, face = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot), walk = e.walkAnimation.position(partial) * 2.4f, sp = Math.min(1, e.walkAnimation.speed(partial) * 2);
			Vector3f f = Vec3.directionFromRotation(0, face).toVector3f(), r = new Vector3f(-f.z, 0, f.x), o = new Vector3f(0, .2f, 0);
			if (e.hovers()) {
				stack.translate(0, Mth.sin(t * .5f) * .06f, 0);
			} else if (!e.onGround()) { // thrown or struck: head over heels
				stack.translate(0, .2, 0);
				stack.mulPose(com.mojang.math.Axis.of(r).rotationDegrees(-t * 34));
				stack.translate(0, -.2, 0);
			}
			Strands s = new Strands(buffers.getBuffer(Strands.TYPE), stack.last());
			int eye = e.kind() == SpiderBotEntity.WEBS ? 0xF2F6FF : e.kind() == SpiderBotEntity.BLINDS ? 0xFFC23A : 0xFF3A2A, red = 0xB4121A, dark = 0x26272D;
			s.box(o, r, f, -.13f, .13f, -.06f, .08f, -.24f, .02f, red, light);
			s.box(o, r, f, -.09f, .09f, -.05f, .05f, .02f, .16f, dark, light);
			s.box(o, r, f, -.035f, .035f, .08f, .1f, -.2f, -.04f, dark, light);
			boolean blink = e.kind() == SpiderBotEntity.BLOWS && (int) (t / 3) % 2 == 0;
			s.box(o, r, f, -.06f, -.02f, -.01f, .03f, .16f, .175f, eye, blink ? light : Strands.BRIGHT);
			s.box(o, r, f, .02f, .06f, -.01f, .03f, .16f, .175f, eye, blink ? light : Strands.BRIGHT);
			if (e.hovers()) { // two small jets under it, its legs pulled in
				for (int i = -1; i <= 1; i += 2) {
					s.bar(at(o, r, f, i * .09f, -.05f, -.1f), at(o, r, f, i * .09f, -.13f, -.1f), .05f, .06f, dark, light);
					s.bar(at(o, r, f, i * .09f, -.13f, -.1f), at(o, r, f, i * .09f, -.3f - .08f * Hex.hash((int) t, i, 2), -.1f), .045f, .01f, 0xFF7A3A, Strands.BRIGHT);
				}
				sp = .35f;
				walk = t * .8f;
			}
			for (int i = 0; i < 8; i++) {
				int side = i < 4 ? -1 : 1, n = i % 4;
				float along = .1f - n * .1f, swing = Mth.sin(walk + n * 1.9f + (side > 0 ? 3.1f : 0)) * .09f * sp, up = Math.max(0, Mth.cos(walk + n * 1.9f + (side > 0 ? 3.1f : 0))) * .06f * sp;
				Vector3f hip = at(o, r, f, side * .1f, 0, along * .7f), knee = at(o, r, f, side * .27f, .15f + up, along * 1.7f + swing * .5f), foot = at(o, r, f, side * .4f, -.2f + up, along * 2.3f + swing);
				s.bar(hip, knee, .024f, .018f, red, light);
				s.bar(knee, foot, .02f, .008f, dark, light);
			}
			stack.popPose();
			super.render(e, yaw, partial, stack, buffers, light);
		}

		private static Vector3f at(Vector3f o, Vector3f r, Vector3f f, float x, float y, float z) {
			return new Vector3f(o).add(r.x * x + f.x * z, y, r.z * x + f.z * z);
		}
	}

	// ================================================================ his suit on somebody

	/** His skin, piece by piece, a little outside theirs: mask, top, trousers, boots. */
	private static final class Suit implements ArmorRenderer {
		private final Map<EquipmentSlot, HumanoidModel<LivingEntity>> models = new java.util.EnumMap<>(EquipmentSlot.class);

		private static CubeListBuilder box(int u, int v, float x, float y, float z, float w, float h, float d, float f, int u2, int v2) {
			return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(f)).texOffs(u2, v2).addBox(x, y, z, w, h, d, new CubeDeformation(f + .25f));
		}

		private static HumanoidModel<LivingEntity> bake(EquipmentSlot slot) {
			MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
			PartDefinition root = mesh.getRoot();
			float f = slot == EquipmentSlot.HEAD ? .52f : .28f;
			boolean feet = slot == EquipmentSlot.FEET;
			root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
			root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(f)).texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(f + .2f)), PartPose.ZERO);
			root.addOrReplaceChild("body", box(16, 16, -4, 0, -2, 8, 12, 4, f, 16, 32), PartPose.ZERO);
			root.addOrReplaceChild("right_arm", box(40, 16, -3, -2, -2, 4, 12, 4, f, 40, 32), PartPose.offset(-5, 2, 0));
			root.addOrReplaceChild("left_arm", box(32, 48, -1, -2, -2, 4, 12, 4, f, 48, 48), PartPose.offset(5, 2, 0));
			// the boots are the last five rows of the legs' own picture
			root.addOrReplaceChild("right_leg", feet ? box(0, 23, -2, 7, -2, 4, 5, 4, f + .1f, 0, 39) : box(0, 16, -2, 0, -2, 4, 12, 4, f - .06f, 0, 32), PartPose.offset(-1.9f, 12, 0));
			root.addOrReplaceChild("left_leg", feet ? box(16, 55, -2, 7, -2, 4, 5, 4, f + .1f, 0, 55) : box(16, 48, -2, 0, -2, 4, 12, 4, f - .06f, 0, 48), PartPose.offset(1.9f, 12, 0));
			return new HumanoidModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot());
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, ItemStack stack, LivingEntity e, EquipmentSlot slot, int light, HumanoidModel<LivingEntity> context) {
			HumanoidModel<LivingEntity> m = models.computeIfAbsent(slot, Suit::bake);
			context.copyPropertiesTo(m);
			m.setAllVisible(false);
			m.head.visible = slot == EquipmentSlot.HEAD;
			m.body.visible = m.rightArm.visible = m.leftArm.visible = slot == EquipmentSlot.CHEST;
			m.rightLeg.visible = m.leftLeg.visible = slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
			ArmorRenderer.renderPart(pose, buffers, light, stack, m, SuperiorFigure.SKIN);
		}
	}

	/** How far somebody's arms are out, and whom they reach for. */
	private static final class Worn {
		float out, last = -1, reach;
		int target = -1;
	}

	/** On every player: his four arms if they wear them, and his web if they are caught in it. */
	private static final class OnPlayers extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
		private final SuperiorFigure fig = new SuperiorFigure();
		private final Map<Player, Worn> worn = new WeakHashMap<>();

		OnPlayers(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) {
			super(p);
		}

		@Override
		public void render(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbSpeed, float partial, float age, float yaw, float pitch) {
			int state = p.getAttachedOrElse(SuperiorGear.ARMS, 0);
			if (p.isInvisible()) {
				return;
			}
			if (state > 0) {
				arms(stack, buffers, light, p, state, partial);
			} else {
				worn.remove(p);
			}
			if (p.getAttachedOrElse(WebTrap.CAUGHT, false)) {
				caught(stack, buffers, light);
			}
		}

		private void arms(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer p, int state, float partial) {
			Worn w = worn.computeIfAbsent(p, k -> new Worn());
			float now = p.tickCount + partial, dt = w.last < 0 ? 0 : Mth.clamp(now - w.last, 0, 3);
			w.last = now;
			w.out = Mth.clamp(w.out + dt * (state > 1 ? .12f : -.08f), 0, 1);
			if (state > 2) {
				w.target = state - 3;
			}
			w.reach = Mth.clamp(w.reach + dt * (state > 2 ? .3f : -.2f), 0, 1);
			ModelPart b = getParentModel().body;
			Matrix4f m = new Matrix4f().translation(b.x / 16, b.y / 16, b.z / 16).rotateZYX(b.zRot, b.yRot, b.xRot).scale(1 / 16f);
			Strands s = new Strands(buffers.getBuffer(Strands.TYPE), stack.last()); // the pack they fold into
			Vector3f x = m.transformDirection(new Vector3f(1, 0, 0)).normalize(), z = m.transformDirection(new Vector3f(0, 0, 1)).normalize(), top = m.transformPosition(new Vector3f(0, 1.4f, 2.9f)), low = m.transformPosition(new Vector3f(0, 8.4f, 2.9f));
			s.bar(top, low, .1f, .08f, 0x2A2C33, light);
			for (int i = 0; i < 4; i++) {
				Vector3f q = m.transformPosition(new Vector3f(i % 2 == 0 ? -1.9f : 1.9f, i < 2 ? 2.4f : 7.2f, 2.6f));
				s.bar(new Vector3f(q).add(-z.x * .04f, -z.y * .04f, -z.z * .04f), new Vector3f(q).add(z.x * .06f, z.y * .06f, z.z * .06f), .065f, .05f, 0xB4121A, light);
			}
			if (w.out <= .002f) {
				return;
			}
			Vector3f[] tips = null;
			Entity foe = w.reach > 0 && w.target >= 0 ? p.level().getEntity(w.target) : null;
			if (foe != null) {
				Vec3 at = foe.getPosition(partial).add(0, foe.getBbHeight() * .6, 0).subtract(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
				Vector3f t = new Matrix4f(stack.last().pose()).invert().transformPosition(at.toVector3f());
				if (t.length() < 6) {
					tips = new Vector3f[4];
					tips[p.tickCount / 16 % 2] = t;
				}
			}
			fig.to(buffers.getBuffer(RenderType.entityCutoutNoCull(SuperiorFigure.ARM)), stack.last(), light, OverlayTexture.NO_OVERLAY, 1).arms(m, new float[] { w.out, w.out, w.out, w.out }, tips, w.reach, now / 20, true);
		}

		private static void caught(PoseStack stack, MultiBufferSource buffers, int light) {
			Strands s = new Strands(buffers.getBuffer(Strands.TYPE), stack.last());
			for (int i = 0; i < 11; i++) { // round and round, never level
				float y = -.38f + i * .175f, w = i < 3 ? .3f : i < 8 ? .55f : .3f, d = i < 3 ? .3f : .2f, t = .09f * (i % 2 == 0 ? 1 : -1);
				Vector3f[] p = { new Vector3f(-w, y - t, -d), new Vector3f(w, y + t, -d), new Vector3f(w, y - t, d), new Vector3f(-w, y + t, d) };
				for (int k = 0; k < 4; k++) {
					s.bar(p[k], p[(k + 1) % 4], .018f, .018f, Strands.WEB, Math.max(light, 0xA000A0));
				}
				s.bar(p[0], new Vector3f(p[1]).add(0, .18f, 0), .012f, .012f, Strands.WEB, Math.max(light, 0xA000A0));
			}
		}
	}
}
