package com.projecthero.mod.client.omnitrix.alien;

import java.util.HashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.IronManAssemblyClient;
import com.projecthero.mod.client.ironman.IronManHulkbusterModel;
import com.projecthero.mod.client.ironman.IronManSentryClient;
import com.projecthero.mod.client.ironman.IronManSuitGlowLayer;
import com.projecthero.mod.client.symbiote.SymbioteFxTypes;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.item.IronManItems;
import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.omnitrix.Omnitrix;
import com.projecthero.mod.omnitrix.alien.upgrade.UpgradeKit;
import com.projecthero.mod.omnitrix.alien.upgrade.UpgradeSuits;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * v0.18.11: what the clients see of {@link UpgradeSuits}: the Mechamorph look spreading over the suit he is in and draining off it again, the
 * blaster on its shoulder, the suit round a pilot, and the Charge.
 */
public final class UpgradeSuitClient {
	/** Ticks to run over a suit, and to run off it. */
	private static final float ON = 26f, OFF = 16f;
	/** Ticks he himself is still seen, on his way in. */
	private static final int POUR = 5;
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** Entity id -> the last tick he was in the suit it wears. */
	private static final Map<Integer, Long> LAST = new HashMap<>();
	/** The suit being drawn round a pilot is this far over (the thing "wearing" it is a stand); below 0 = none is. */
	private static float pilotProgress = -1f;
	private static ArmorStand stand;
	private static Level level;

	private UpgradeSuitClient() {
	}

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(UpgradeSuitClient::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(UpgradeSuitClient::blasters);
		HudRenderCallback.EVENT.register((g, delta) -> hostHud(g));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(UpgradeSuitClient::clear));
		net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
				.registerReloadListener(new net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener() {
					@Override
					public ResourceLocation getFabricId() {
						return ProjectHeroMod.id("upgrade_suit_skins");
					}

					@Override
					public void onResourceManagerReload(net.minecraft.server.packs.resources.ResourceManager manager) {
						UpgradeSuitSkin.forget();
						Pilot.inner = null;
					}
				});
	}

	private static void clear() {
		LAST.clear();
		stand = null;
		level = null;
	}

	private static void tick(Minecraft mc) {
		if (mc.level != level) {
			clear();
			level = mc.level;
		}
		if (level == null) {
			return;
		}
		long now = level.getGameTime();
		for (Player p : level.players()) {
			if (UpgradeSuits.inside(p) && p.getVehicle() != null) {
				LAST.put(p.getVehicle().getId(), now);
			}
		}
		LAST.values().removeIf(t -> now - t > OFF + 2);
	}

	/** How far the look covers what {@code wearer} has on, 0..1. */
	public static float progress(@Nullable Entity wearer, float partial) {
		if (wearer == null) {
			return 0f;
		}
		Player up = UpgradeSuits.upgradeIn(wearer);
		float now = wearer.level().getGameTime() + partial;
		if (up != null) {
			return Mth.clamp((now - UpgradeSuits.since(up)) / ON, 0f, 1f);
		}
		Long last = LAST.isEmpty() ? null : LAST.get(wearer.getId());
		return last == null ? 0f : Mth.clamp(1f - (now - last) / OFF, 0f, 1f);
	}

	/** How far over the suit being drawn on {@code wearer} he is (v0.18.12: also round a pilot). */
	public static float over(@Nullable Entity wearer, float partial) {
		return pilotProgress >= 0f ? pilotProgress : wearer instanceof Player ? progress(wearer, partial) : 0f;
	}

	/** Not drawn: he himself once he has poured into a worn suit (nor his name), and through his own eyes the head he sits in. */
	public static boolean hides(Entity e) {
		if (e instanceof Player up && UpgradeSuits.inside(up)) {
			return up.level().getGameTime() - UpgradeSuits.since(up) >= POUR;
		}
		Minecraft mc = Minecraft.getInstance();
		return mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() instanceof Player p && UpgradeSuits.inside(p) && p.getVehicle() == e;
	}

	/** A pet's plates {body, lights} as they are now. */
	public static ResourceLocation[] plates(Entity pet, ResourceLocation[] own) {
		if (progress(pet, 0f) < 0.5f) {
			return own;
		}
		UpgradeSuitSkin.Look look = UpgradeSuitSkin.plates(own[0], own[1]);
		return look == null ? own : new ResourceLocation[] { look.body(), look.glow() };
	}

	// ---------------------------------------------------------------- the look

	private static <T extends GeoAnimatable> void draw(GeoRenderer<T> r, UpgradeSuitSkin.Look look, PoseStack pose, T animatable, BakedGeoModel model, MultiBufferSource buffers,
			RenderType body, float partial, int light, int overlay) {
		r.reRender(model, pose, buffers, animatable, body, buffers.getBuffer(body), partial, light, overlay, -1);
		RenderType glow = SymbioteFxTypes.glow(look.glow());
		boolean was = IronManAssemblyClient.glowPass;
		IronManAssemblyClient.glowPass = true;
		try {
			r.reRender(model, pose, buffers, animatable, glow, buffers.getBuffer(glow), partial, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
		} finally {
			IronManAssemblyClient.glowPass = was;
		}
	}

	/** On every suit that is worn as armour. */
	public static final class ArmourLayer extends GeoRenderLayer<SuperheroArmorItem> {
		public ArmourLayer(GeoRenderer<SuperheroArmorItem> renderer) {
			super(renderer);
		}

		@Override
		public void render(PoseStack pose, SuperheroArmorItem animatable, BakedGeoModel model, @Nullable RenderType type, MultiBufferSource buffers,
				@Nullable VertexConsumer buffer, float partial, int light, int overlay) {
			if (!(animatable instanceof IronManArmorItem item) || !(getRenderer() instanceof GeoArmorRenderer<?> armour)) {
				return;
			}
			Entity wearer = armour.getCurrentEntity();
			float on = over(wearer, partial);
			ResourceLocation lamps = on <= 0f ? null : IronManSuitGlowLayer.glowmask(item.armorSetId());
			if (lamps == null || pilotProgress < 0f && (wearer.isInvisible() || IronManSuitGlowLayer.building(wearer, armour.getCurrentSlot(), item.armorSetId(), partial))) {
				return;
			}
			UpgradeSuitSkin.Look look = UpgradeSuitSkin.suit(ProjectHeroMod.id("textures/armor/" + item.armorSetId() + ".png"), lamps, on);
			if (look != null) {
				draw(getRenderer(), look, pose, animatable, model, buffers, RenderType.armorCutoutNoCull(look.body()), partial, light, overlay);
			}
		}
	}

	/** On the first Hulkbuster, which is a body of its own. It only goes over the parts that are there. */
	public static final class HulkbusterLayer<T extends GeoAnimatable> extends GeoRenderLayer<T> {
		private final java.util.function.Supplier<? extends Entity> wearer;

		public HulkbusterLayer(GeoRenderer<T> renderer, java.util.function.Supplier<? extends Entity> wearer) {
			super(renderer);
			this.wearer = wearer;
		}

		@Override
		public void render(PoseStack pose, T animatable, BakedGeoModel model, @Nullable RenderType type, MultiBufferSource buffers, @Nullable VertexConsumer buffer,
				float partial, int light, int overlay) {
			float on = progress(wearer.get(), partial);
			UpgradeSuitSkin.Look look = on <= 0f ? null : UpgradeSuitSkin.suit(IronManHulkbusterModel.TEXTURE, ProjectHeroMod.id("textures/armor/hulkbuster_body_glowmask.png"), on);
			if (look != null) {
				draw(getRenderer(), look, pose, animatable, model, buffers, RenderType.entityCutoutNoCull(look.body()), partial, light, overlay);
			}
		}
	}

	// ---------------------------------------------------------------- the pilot of an empty suit

	private static Pilot pilotKit;

	static Pilot pilot() {
		return pilotKit == null ? pilotKit = new Pilot() : pilotKit;
	}

	/** He is the suit: its Mechamorph skin on his body and arms, its pieces over that. */
	static final class Pilot extends UpgradeClient {
		private static HumanoidModel<ArmorStand> inner;

		@Override
		public ResourceLocation skin(AbstractClientPlayer p) {
			String suit = UpgradeSuits.pilotSuit(p);
			ResourceLocation lamps = suit == null ? null : IronManSuitGlowLayer.glowmask(suit);
			UpgradeSuitSkin.Look look = lamps == null ? null : UpgradeSuitSkin.suit(ProjectHeroMod.id("textures/armor/" + suit + ".png"), lamps, 1f);
			return look == null ? skin() : look.body();
		}

		@Override
		public boolean showBadge(AbstractClientPlayer p) {
			return false; // the suit's reactor is there
		}

		@Override
		@SuppressWarnings({ "unchecked", "rawtypes" })
		public void renderExtras(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> model, float partial, float age) {
			String suit = UpgradeSuits.pilotSuit(p);
			if (suit == null) {
				return;
			}
			if (stand == null || stand.level() != p.level()) {
				stand = new ArmorStand(p.level(), 0, 0, 0);
				stand.setInvisible(true);
				stand.setNoGravity(true);
			}
			if (inner == null) {
				inner = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
			}
			Entity body = p.level().getEntity((int) Omnitrix.state(p).readyAt(UpgradeKit.ID + "." + UpgradeKit.T_MERGE_ENT) - 1);
			stand.setPos(p.getX(), p.getY(), p.getZ());
			stand.tickCount = p.tickCount;
			boolean dark = IronManSentryClient.dark;
			IronManSentryClient.dark = false;
			pilotProgress = Mth.clamp((p.level().getGameTime() + partial - UpgradeSuits.since(p)) / ON, 0f, 1f);
			try {
				for (int i = 0; i < 4; i++) {
					ItemStack stack = body instanceof IronManSentryEntity s ? s.stack(i) : body instanceof StandingSuitEntity st ? st.stack(i) : ItemStack.EMPTY;
					if (stack.isEmpty()) {
						stack = new ItemStack(IronManItems.armor(suit, net.minecraft.world.item.ArmorItem.Type.values()[i]));
					}
					model.copyPropertiesTo((HumanoidModel) inner);
					inner.setAllVisible(true);
					if (GeoRenderProvider.of(stack).getGeoArmorRenderer(stand, stack, SLOTS[i], inner) instanceof GeoArmorRenderer<?> armour) {
						armour.prepForRender(stand, stack, SLOTS[i], inner, buffers, partial, 0f, 0f, 0f, 0f);
						inner.copyPropertiesTo((HumanoidModel) armour);
						armour.renderToBuffer(pose, null, light, OverlayTexture.NO_OVERLAY, -1);
					}
				}
			} finally {
				pilotProgress = -1f;
				IronManSentryClient.dark = dark;
			}
		}
	}

	// ---------------------------------------------------------------- the shoulder blaster

	/** Where the blaster sits on {@code host}: the right shoulder, or a pet's back. */
	static Vec3 shoulder(Entity host, float partial) {
		float yaw = (host instanceof LivingEntity le ? Mth.rotLerp(partial, le.yBodyRotO, le.yBodyRot) : host.getViewYRot(partial)) * Mth.DEG_TO_RAD;
		boolean player = host instanceof Player;
		double side = player ? host.getBbWidth() * 0.62 : 0.0;
		return host.getPosition(partial).add(-Mth.cos(yaw) * side, host.getBbHeight() * (player ? 0.86 : 1.0), -Mth.sin(yaw) * side);
	}

	private static void blasters(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || context.consumers() == null || context.matrixStack() == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = context.camera().getPosition();
		for (Player p : mc.level.players()) {
			Entity host = UpgradeSuits.inside(p) ? p.getVehicle() : null;
			if (host == null || host.isInvisible() || mc.options.getCameraType().isFirstPerson() && (mc.getCameraEntity() == p || mc.getCameraEntity() == host)) {
				continue;
			}
			float grow = Mth.clamp((progress(host, partial) - 0.5f) * 2f, 0f, 1f);
			Vec3 at = shoulder(host, partial);
			if (grow <= 0f || at.distanceToSqr(cam) > 64 * 64) {
				continue;
			}
			PoseStack pose = context.matrixStack();
			var st = Omnitrix.state(p);
			float t = mc.level.getGameTime() + partial - st.animStart;
			float kick = st.animId == UpgradeKit.ANIM_ALLY_BEAM && t >= 0f && t < 6f ? 1f - t / 6f : 0f;
			int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(at));
			float size = grow * (host instanceof Player ? host.getBbHeight() / 1.8f : 0.7f);
			pose.pushPose();
			pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
			pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot)));
			pose.scale(-size, -size, size);
			blaster(new UpgradeMachineBody.Draw(pose, context.consumers().getBuffer(RenderType.entityCutoutNoCull(UpgradeMachineBody.MACHINE)), light, false),
					Mth.lerp(partial, p.xRotO, p.getXRot()), kick);
			blaster(new UpgradeMachineBody.Draw(pose, context.consumers().getBuffer(RenderType.eyes(UpgradeMachineBody.MACHINE_GLOW)), LightTexture.FULL_BRIGHT, true),
					Mth.lerp(partial, p.xRotO, p.getXRot()), kick);
			pose.popPose();
		}
	}

	private static void blaster(UpgradeMachineBody.Draw d, float pitch, float kick) {
		d.box(-1.2f, -1.2f, -1.2f, 1.2f, 0.6f, 1.2f, UpgradeMachineBody.JOINT);
		d.at(0f, -2.4f, 0f, pitch * Mth.DEG_TO_RAD, 0f, () -> {
			float z = kick * 1.6f;
			d.box(-1.5f, -4f, -2f + z, 1.5f, -1.2f, 3f + z, UpgradeMachineBody.CIRCUIT);
			d.box(-1.7f, -3.3f, -0.6f + z, 1.7f, -1.9f, 1.8f + z, UpgradeMachineBody.FLAT_BLACK);
			d.box(-0.9f, -3.5f, -5.5f + z, 0.9f, -1.7f, -2f + z, UpgradeMachineBody.JOINT);
			d.box(-1.1f, -3.7f, -6.2f + z, 1.1f, -1.5f, -5.4f + z, UpgradeMachineBody.LENS);
		});
	}

	// ---------------------------------------------------------------- the Charge

	static boolean showsCharge(@Nullable Player p) {
		return p != null && (UpgradeSuits.suitKind(UpgradeSuits.kindOf(p)) || UpgradeSuits.charge(p) < UpgradeSuits.FULL);
	}

	static void chargeHud(GuiGraphics g, LocalPlayer p, int x, int y) {
		float c = UpgradeSuits.charge(p);
		int colour = c < UpgradeSuits.NEEDED ? 0xFFFF5A3C : 0xFF72D12E;
		com.projecthero.mod.client.omnitrix.OmnitrixHud.meter(g, Minecraft.getInstance(), x, y - 8, Component.translatable("hud.projecthero.omnitrix.upgrade.charge"),
				c / UpgradeSuits.FULL, colour, Mth.ceil(c) + "%", colour);
	}

	/** Whoever wears the suit sees how long he can still help. */
	private static void hostHud(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		Player up = mc.player == null || mc.options.hideGui ? null : UpgradeSuits.upgradeIn(mc.player);
		if (up == null) {
			return;
		}
		float c = UpgradeSuits.charge(up);
		int w = 110, colour = c < UpgradeSuits.NEEDED ? 0xFFFF5A3C : 0xFF72D12E;
		com.projecthero.mod.client.gui.VanillaHud.meter(g, g.guiWidth() - w - 5, g.guiHeight() - 40, w, Component.translatable("hud.projecthero.omnitrix.upgrade.host"),
				c / UpgradeSuits.FULL, colour, Mth.ceil(c) + "%", colour);
	}
}
