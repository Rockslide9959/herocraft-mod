package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.stand.TuskCrawlPose;
import com.projecthero.mod.stand.Tusk;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2: a crippled Tusk user crawls like Johnny ({@link TuskCrawlPose}) instead of vanilla's swim-stroke crawl. The player model
 * is shared by every player, so whatever the crawl moved that vanilla does not reset each frame (the body and head pivots) is put
 * back for the next player drawn.
 */
@Mixin(HumanoidModel.class)
public abstract class TuskCrawlAnimMixin<T extends LivingEntity> {
	@Shadow
	@Final
	public ModelPart head;
	@Shadow
	@Final
	public ModelPart hat;
	@Shadow
	@Final
	public ModelPart body;

	@Unique
	private boolean projecthero$crawlPosed;

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$tuskCrawl(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
			CallbackInfo ci) {
		boolean crawl = entity instanceof Player p && Tusk.crawls(p) && ((HumanoidModel<?>) (Object) this).swimAmount > 0f;
		if (crawl) {
			if (!projecthero$crawlPosed) {
				projecthero$reset(); // start the blend from the standing pivots
			}
			TuskCrawlPose.apply((HumanoidModel<?>) (Object) this, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
			projecthero$crawlPosed = true;
		} else if (projecthero$crawlPosed) {
			projecthero$reset();
			hat.copyFrom(head);
			projecthero$crawlPosed = false;
		}
	}

	@Unique
	private void projecthero$reset() {
		body.x = 0f;
		body.z = 0f;
		head.x = 0f;
		head.z = 0f;
	}
}
