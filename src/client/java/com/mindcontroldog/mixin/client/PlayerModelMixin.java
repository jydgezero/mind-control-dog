package com.mindcontroldog.mixin.client;

import com.mindcontroldog.mj.MJClientGrapple;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies MJ's iconic spider-silk swinging pose (matching {@code MJClient.Model.setupAnim} SWING branch)
 * to any player actively grappling with MJ's Dominant Hand (`mj_hand`).
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin extends HumanoidModel<AvatarRenderState> {
	protected PlayerModelMixin(ModelPart root) {
		super(root);
	}

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void mindcontroldog$applyMjSwingPose(AvatarRenderState state, CallbackInfo ci) {
		if (!MJClientGrapple.isPlayerGrappling(state.id)) {
			return;
		}
		boolean rightMain = state.mainArm == HumanoidArm.RIGHT;
		if (rightMain) {
			this.rightArm.xRot = -2.56F;
			this.rightArm.zRot = 0.12F;
			this.leftArm.xRot = 0.86F;
			this.leftArm.zRot = -0.54F;
			this.rightLeg.xRot = 0.95F;
			this.leftLeg.xRot = -0.77F;
		} else {
			this.leftArm.xRot = -2.56F;
			this.leftArm.zRot = -0.12F;
			this.rightArm.xRot = 0.86F;
			this.rightArm.zRot = 0.54F;
			this.leftLeg.xRot = 0.95F;
			this.rightLeg.xRot = -0.77F;
		}
		this.body.xRot = 0.22F;
	}
}
