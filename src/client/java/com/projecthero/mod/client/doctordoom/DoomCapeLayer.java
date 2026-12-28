package com.projecthero.mod.client.doctordoom;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.render.CapeCloth;
import com.projecthero.mod.client.render.CapeFabrics;
import com.projecthero.mod.doctordoom.entity.DoctorDoomEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.7: Doctor Doom's cloth cape -- a real 3D cape on the player model (the skin's painted cape was removed from the back).
 * v0.18.11: the same simulated cloth as the heroes' capes ({@link CapeCloth}), heavy and slow; during his big moves (phase changes,
 * ultimates, the power steal, summons, his entrance) it <b>billows</b> -- lifted and tossed by a wind of its own.
 */
public final class DoomCapeLayer extends RenderLayer<DoctorDoomEntity, DoctorDoomRenderer.Model> {
	static final ResourceLocation CAPE = ProjectHeroMod.id("textures/entity/doctor_doom/cape.png");
	// v0.18.8: the cape in each look (scratchpad/doctor_doom/make_doom_textures_v0188.js)
	static final ResourceLocation CAPE_RIFT = ProjectHeroMod.id("textures/entity/doctor_doom/cape_rift.png");
	static final ResourceLocation CAPE_GOD = ProjectHeroMod.id("textures/entity/incursion/god_emperor_cape.png");
	static final ResourceLocation CAPE_2099 = ProjectHeroMod.id("textures/entity/doctor_doom/cape_2099.png");
	static final ResourceLocation CAPE_SORCERER = ProjectHeroMod.id("textures/entity/doctor_doom/cape_sorcerer.png");
	private final CapeCloth cloth = new CapeCloth();
	/** Per entity id: {billow, last nanos}. Cleared when it grows (entities come and go). */
	private final Map<Integer, double[]> ease = new ConcurrentHashMap<>();

	public DoomCapeLayer(RenderLayerParent<DoctorDoomEntity, DoctorDoomRenderer.Model> parent) {
		super(parent);
	}

	public static boolean billows(DoctorDoomEntity e) {
		byte a = e.action();
		return a == DoctorDoomEntity.TRANSITION || a == DoctorDoomEntity.KNEEL || a == DoctorDoomEntity.STARFALL || a == DoctorDoomEntity.UNMAKE
				|| a == DoctorDoomEntity.STEAL || a == DoctorDoomEntity.DEMONS || a == DoctorDoomEntity.CLONES || a == DoctorDoomEntity.ARRIVE
				|| a == DoctorDoomEntity.STOLEN || a == DoctorDoomEntity.SHIELD || DoctorDoomEntity.isSetPiece(a);
	}

	static ResourceLocation capeFor(DoctorDoomEntity e) {
		return switch (e.variant()) {
			case DoctorDoomEntity.V_2099 -> CAPE_2099;
			case DoctorDoomEntity.V_SORCERER -> CAPE_SORCERER;
			default -> e.god() ? CAPE_GOD : e.phase() == 3 && !e.cracked() ? CAPE_RIFT : CAPE;
		};
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, DoctorDoomEntity e, float limbSwing, float limbSwingAmount, float pt,
			float age, float headYaw, float headPitch) {
		if (e.isInvisible()) {
			return;
		}
		// v0.18.11: real cloth; during the big moves a wind out of nowhere takes it
		if (ease.size() > 128) {
			ease.clear();
		}
		double[] s = ease.computeIfAbsent(e.getId(), k -> new double[] { 0, System.nanoTime() });
		double dt = Math.min(0.2, (System.nanoTime() - s[1]) / 1.0e9);
		s[1] = System.nanoTime();
		s[0] += ((billows(e) ? 1 : 0) - s[0]) * (1.0 - Math.exp(-dt * 5.0));
		cloth.look.reset().billow = (float) s[0];
		cloth.render(e, getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(capeFor(e))), light, pt, CapeFabrics.DOCTOR_DOOM);
	}
}
