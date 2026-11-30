package com.projecthero.mod.client.ironman;

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.crate.GlassDomeEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Rotations;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "make the bowl on the head fall off the player forwards ... then it gets put back on"): draws the Mk IV's loose
 * glass dome ({@link GlassDomeEntity}) with the suit's own model and texture -- the helmet stack on an invisible client armour stand
 * with {@link IronManMk4DomeClient#domeOnly} set, so {@code SuperheroArmorRenderer} draws just the {@code glass_dome} cube, moved
 * here so its centre sits on the entity and turned by its yaw / pitch, at the size it has on the head. While it rises back on it
 * flies from where it lay to the wearer's head (their live head pose, so the hand-over to the worn helmet is seamless) and is not
 * drawn once seated.
 */
public class GlassDomeRenderer extends EntityRenderer<GlassDomeEntity> {
	private static final ResourceLocation FALLBACK = ProjectHeroMod.id("textures/item/repulsor.png");
	private static final Map<GlassDomeEntity, ArmorStand> STANDS = new WeakHashMap<>();
	/**
	 * The dome cube's centre above an armour stand's feet: 28.2 px (the cube is y 23.4..33) less the 1 px the armour stand's armour
	 * model sits its head lower than a player's.
	 */
	private static final float STAND_DOME_Y = (28.2f - 1f) / 16f;
	/** How high the dome arcs on its way back up to the head. */
	private static final double RISE_ARC = 0.35;

	public GlassDomeRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.25f;
	}

	@Override
	public void render(GlassDomeEntity e, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight) {
		ItemStack helmet = e.helmet();
		if (helmet.isEmpty() || e.seated(partialTick)) {
			return; // seated: the worn helmet draws it from this frame on
		}
		Vec3 feet = new Vec3(Mth.lerp(partialTick, e.xo, e.getX()), Mth.lerp(partialTick, e.yo, e.getY()), Mth.lerp(partialTick, e.zo, e.getZ()));
		Vec3 centre = feet.add(0, GlassDomeEntity.HALF, 0);
		float yaw = e.domeYaw();
		float pitch = Mth.lerp(partialTick, e.pitchO, e.domePitch());
		float rise = e.riseProgress(partialTick);
		if (rise >= 0f && e.level().getEntity(e.boundId()) instanceof Player wearer) {
			// up off the ground in a little arc and onto the head, turning to the head's own facing as it goes
			float headYaw = Mth.rotLerp(partialTick, wearer.yHeadRotO, wearer.yHeadRot);
			float headPitch = Mth.lerp(partialTick, wearer.xRotO, wearer.getXRot());
			Vec3 wFeet = new Vec3(Mth.lerp(partialTick, wearer.xo, wearer.getX()), Mth.lerp(partialTick, wearer.yo, wearer.getY()),
					Mth.lerp(partialTick, wearer.zo, wearer.getZ()));
			Vec3 seat = GlassDomeEntity.headCentre(wFeet, headYaw, headPitch, 0f);
			float k = rise * rise * (3f - 2f * rise);
			centre = centre.lerp(seat, k).add(0, Mth.sin(rise * Mth.PI) * RISE_ARC, 0);
			yaw = Mth.rotLerp(k, yaw, headYaw);
			pitch = Mth.lerp(k, pitch, headPitch);
		}
		ArmorStand stand = STANDS.computeIfAbsent(e, GlassDomeRenderer::makeStand);
		if (!ItemStack.matches(stand.getItemBySlot(EquipmentSlot.HEAD), helmet)) {
			stand.setItemSlot(EquipmentSlot.HEAD, helmet.copy());
		}
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		pose.pushPose();
		pose.translate(centre.x - feet.x, centre.y - feet.y, centre.z - feet.z);
		pose.mulPose(Axis.YP.rotationDegrees(-yaw));
		pose.mulPose(Axis.XP.rotationDegrees(pitch)); // + tips the crown forwards
		float s = GlassDomeEntity.PLAYER_SCALE;
		pose.scale(s, s, s);
		pose.translate(0f, -STAND_DOME_Y, 0f);
		dispatcher.setRenderShadow(false);
		IronManMk4DomeClient.domeOnly = true;
		IronManSentryClient.dark = true; // unpowered glass: no light glow
		try {
			dispatcher.render(stand, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, packedLight);
		} finally {
			IronManMk4DomeClient.domeOnly = false;
			IronManSentryClient.dark = false;
			dispatcher.setRenderShadow(true);
			pose.popPose();
		}
		super.render(e, entityYaw, partialTick, pose, buffers, packedLight);
	}

	@Override
	public boolean shouldRender(GlassDomeEntity e, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
		return e.rising() || super.shouldRender(e, frustum, x, y, z); // on its way to a head that may be off its own box
	}

	private static ArmorStand makeStand(GlassDomeEntity e) {
		ArmorStand stand = new ArmorStand(e.level(), 0, 0, 0);
		stand.setInvisible(true);
		stand.setNoBasePlate(true);
		stand.setNoGravity(true);
		stand.setHeadPose(new Rotations(0f, 0f, 0f));
		stand.setYRot(0f);
		stand.yBodyRot = 0f;
		stand.yHeadRot = 0f;
		return stand;
	}

	@Override
	protected boolean shouldShowName(GlassDomeEntity e) {
		return false;
	}

	@Override
	public ResourceLocation getTextureLocation(GlassDomeEntity e) {
		return FALLBACK;
	}
}
