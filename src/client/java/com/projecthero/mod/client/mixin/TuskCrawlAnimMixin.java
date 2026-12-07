package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.client.stand.TuskCrawlPose;
import com.projecthero.mod.stand.Tusk;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2: a crippled Tusk user crawls like Johnny ({@link TuskCrawlPose}) instead of vanilla's swim-stroke crawl, and drinks his tea.
 * <p>
 * Priority 2000: it must be the last word on the pose. In round 1 it ran before {@code HumanoidModelMixin#projecthero$resetTorsoZ},
 * which put {@code body.z} back to 0 under a raised head and arms -- the "detached torso". That same reset (every player, every
 * frame) is what returns the pivots for the next player drawn, so nothing needs undoing here.
 */
@Mixin(value = HumanoidModel.class, priority = 2000)
public abstract class TuskCrawlAnimMixin<T extends LivingEntity> {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$tuskCrawl(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
			CallbackInfo ci) {
		if (!(entity instanceof Player p) || !Tusk.crippled(p)) {
			return;
		}
		HumanoidModel<?> m = (HumanoidModel<?>) (Object) this;
		if (Tusk.crawls(p) || m.swimAmount > 0f && Tusk.evolveAge(p, 0f) >= 0f && !p.isPassenger()) { // (and getting up from it: the Act 4 scene)
			TuskCrawlPose.apply(m, p, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
		}
		if (JointedLimbs.inRender()) {
			TuskCrawlPose.extras(m, p); // round 3: the shooting hand, Act 4's glide, standing up
		}
		float tea = TuskCrawlPose.teaAge(p);
		if (tea >= 0f && JointedLimbs.inRender()) { // the first-person arm is TuskTea's
			TuskCrawlPose.tea(m, tea);
		}
	}
}
