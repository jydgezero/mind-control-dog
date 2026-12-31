package com.mindcontroldog.mixin.client;

import com.mindcontroldog.mj.MJAerialComboManager;
import com.mindcontroldog.mj.MJClientCombo;
import com.mindcontroldog.mj.MJClientGrapple;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drives expressive Spider-Man / MJ limb choreography on {@link PlayerModel} for:
 * 1. All 6 phases of the Spider-Man Aerial Slam Combo (dual-web grab, rising bicycle launch kick,
 *    overhead spider-perch crouch, dual overhead silk yank, meteor double-foot axe-kick slam, and
 *    iconic 3-point superhero landing).
 * 2. Block wall-clinging crouch and dynamic web-swinging poses while tethered with `mj_hand`.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin extends HumanoidModel<AvatarRenderState> {
	protected PlayerModelMixin(ModelPart root) {
		super(root);
	}

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void mindcontroldog$applyMjSwingPose(AvatarRenderState state, CallbackInfo ci) {
		MJClientCombo.Entry combo = MJClientCombo.get(state.id);
		if (combo != null) {
			applyComboLimbPose(state, combo);
			return;
		}

		if (!MJClientGrapple.isPlayerGrappling(state.id)) {
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		boolean clinging = mc.player != null && mc.player.getId() == state.id && MJClientGrapple.isLocalPlayerClinging();
		if (clinging) {
			// Classic Spider-Man wall/ceiling cling crouched pose
			this.body.xRot = 0.42F;
			this.rightArm.xRot = -2.35F;
			this.rightArm.zRot = 0.35F;
			this.leftArm.xRot = -2.15F;
			this.leftArm.zRot = -0.35F;
			this.rightLeg.xRot = -1.05F;
			this.rightLeg.zRot = 0.28F;
			this.leftLeg.xRot = -0.78F;
			this.leftLeg.zRot = -0.28F;
			return;
		}

		// Classic MJ / Spider-Man sweeping web-swing pose with tucked acrobatic legs
		boolean rightMain = state.mainArm == HumanoidArm.RIGHT;
		float sway = Mth.sin(state.ageInTicks * 0.28F) * 0.08F;
		if (rightMain) {
			this.rightArm.xRot = -2.62F;
			this.rightArm.zRot = 0.14F;
			this.leftArm.xRot = 0.88F + sway;
			this.leftArm.zRot = -0.58F;
			this.rightLeg.xRot = 0.96F + sway;
			this.leftLeg.xRot = -0.82F - sway;
		} else {
			this.leftArm.xRot = -2.62F;
			this.leftArm.zRot = -0.14F;
			this.rightArm.xRot = 0.88F + sway;
			this.rightArm.zRot = 0.58F;
			this.leftLeg.xRot = 0.96F + sway;
			this.rightLeg.xRot = -0.82F - sway;
		}
		this.body.xRot = 0.24F;
	}

	private void applyComboLimbPose(AvatarRenderState state, MJClientCombo.Entry combo) {
		float p = combo.progress(0.0F);
		switch (combo.phase) {
			case MJAerialComboManager.PHASE_GRAB -> {
				// Dual wrist web-shot grab pose snapping forward toward target
				this.body.xRot = 0.22F;
				this.rightArm.xRot = -1.68F;
				this.rightArm.yRot = -0.24F;
				this.rightArm.zRot = 0.08F;
				this.leftArm.xRot = -1.68F;
				this.leftArm.yRot = 0.24F;
				this.leftArm.zRot = -0.08F;
				this.rightLeg.xRot = -0.35F;
				this.leftLeg.xRot = 0.42F;
			}
			case MJAerialComboManager.PHASE_KICK_LAUNCH -> {
				// Explosive Spider-Man rising bicycle launch kick -> tight acrobatic flip tuck
				float kickBlend = p < 0.45F ? 1.0F : Math.clamp(1.0F - (p - 0.45F) / 0.55F, 0.0F, 1.0F);
				this.body.xRot = Mth.lerp(kickBlend, 0.35F, -0.30F);
				this.rightLeg.xRot = Mth.lerp(kickBlend, -1.15F, -2.18F);
				this.rightLeg.zRot = 0.16F;
				this.leftLeg.xRot = Mth.lerp(kickBlend, -0.95F, 0.88F);
				this.leftLeg.zRot = -0.18F;
				this.rightArm.xRot = Mth.lerp(kickBlend, -1.25F, 0.95F);
				this.rightArm.zRot = 0.55F;
				this.leftArm.xRot = Mth.lerp(kickBlend, -1.25F, -0.85F);
				this.leftArm.zRot = -0.55F;
			}
			case MJAerialComboManager.PHASE_VAULT_OVER -> {
				// Iconic crouched Spider-Man aerial perch poised directly above the target
				this.body.xRot = 0.48F;
				this.head.xRot = 0.45F;
				this.rightArm.xRot = -0.92F;
				this.rightArm.zRot = 0.42F;
				this.leftArm.xRot = -0.92F;
				this.leftArm.zRot = -0.42F;
				this.rightLeg.xRot = -1.22F;
				this.rightLeg.zRot = 0.34F;
				this.leftLeg.xRot = -0.92F;
				this.leftLeg.zRot = -0.34F;
			}
			case MJAerialComboManager.PHASE_WEB_YANK -> {
				// Shoot dual silk lines down then violently haul BOTH arms up & back!
				float yank = Math.clamp(p * 1.45F, 0.0F, 1.0F);
				float ease = yank * yank * (3.0F - 2.0F * yank);
				this.body.xRot = Mth.lerp(ease, 0.32F, -0.28F);
				this.head.xRot = 0.55F;
				this.rightArm.xRot = Mth.lerp(ease, -0.55F, -2.68F);
				this.rightArm.zRot = Mth.lerp(ease, 0.22F, 0.62F);
				this.leftArm.xRot = Mth.lerp(ease, -0.55F, -2.68F);
				this.leftArm.zRot = Mth.lerp(ease, -0.22F, -0.62F);
				this.rightLeg.xRot = -0.78F;
				this.rightLeg.zRot = 0.28F;
				this.leftLeg.xRot = 0.55F;
				this.leftLeg.zRot = -0.22F;
			}
			case MJAerialComboManager.PHASE_METEOR_SLAM -> {
				// Blazing Spider-Man double-foot meteor dropkick / overhead axe-kick!
				this.body.xRot = 0.18F;
				this.head.xRot = 0.62F;
				this.rightLeg.xRot = -0.72F;
				this.rightLeg.zRot = 0.12F;
				this.leftLeg.xRot = -0.32F;
				this.leftLeg.zRot = -0.14F;
				this.rightArm.xRot = -2.42F;
				this.rightArm.zRot = 0.72F;
				this.leftArm.xRot = -2.42F;
				this.leftArm.zRot = -0.72F;
			}
			case MJAerialComboManager.PHASE_LAND_POSE -> {
				// Classic Spider-Man 3-point superhero landing crouch!
				this.body.xRot = 0.56F;
				this.head.xRot = -0.25F;
				this.rightArm.xRot = -1.12F;
				this.rightArm.zRot = -0.18F;
				this.leftArm.xRot = 1.28F;
				this.leftArm.zRot = -0.68F;
				this.rightLeg.xRot = -1.18F;
				this.rightLeg.zRot = 0.36F;
				this.leftLeg.xRot = 0.96F;
				this.leftLeg.zRot = -0.32F;
			}
			default -> {
			}
		}
	}
}
