package com.mindcontroldog.mixin.client;

import com.mindcontroldog.mj.MJAerialComboManager;
import com.mindcontroldog.mj.MJClientCombo;
import com.mindcontroldog.mj.MJClientGrapple;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies full-body Spider-Man acrobatic rotations during:
 * - The 5-phase Aerial Slam Combo (360° somersault flip on launch, overhead crouch tilt, arched-back
 *   dual web yank, boot-first meteor axe-kick dive, and 3-point superhero landing crouch).
 * - Dynamic web-swinging banking and forward lean while swinging on spider silk.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Unique
	private static final RenderStateDataKey<Float> SWING_PITCH_KEY = RenderStateDataKey.create();
	@Unique
	private static final RenderStateDataKey<Float> SWING_ROLL_KEY = RenderStateDataKey.create();
	@Unique
	private static final RenderStateDataKey<Float> PARTIAL_TICK_KEY = RenderStateDataKey.create();

	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
		at = @At("TAIL")
	)
	private void mindcontroldog$extractSpiderAcrobatics(
		Avatar entity,
		AvatarRenderState state,
		float partialTick,
		CallbackInfo ci
	) {
		FabricRenderState fabricState = (FabricRenderState) state;
		fabricState.setData(PARTIAL_TICK_KEY, partialTick);

		float pitch = 0.0F;
		float roll = 0.0F;
		if (MJClientGrapple.isPlayerGrappling(entity.getId()) && !MJClientCombo.isPlayerInCombo(entity.getId())) {
			Vec3 vel = entity.getDeltaMovement();
			float bodyYawRad = Mth.lerp(partialTick, entity.yBodyRotO, entity.yBodyRot) * Mth.DEG_TO_RAD;
			double sin = Math.sin(bodyYawRad);
			double cos = Math.cos(bodyYawRad);
			// Forward & lateral velocity components relative to player's body heading
			double fwdSpeed = -sin * vel.x + cos * vel.z;
			double sideSpeed = cos * vel.x + sin * vel.z;
			pitch = Math.clamp((float) (-fwdSpeed * 28.0D + vel.y * 16.0D), -34.0F, 32.0F);
			roll = Math.clamp((float) (sideSpeed * 32.0D), -28.0F, 28.0F);
		}
		fabricState.setData(SWING_PITCH_KEY, pitch);
		fabricState.setData(SWING_ROLL_KEY, roll);
	}

	@Inject(
		method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V",
		at = @At("TAIL")
	)
	private void mindcontroldog$applySpiderBodyRotations(
		AvatarRenderState state,
		PoseStack poseStack,
		float bodyRot,
		float scale,
		CallbackInfo ci
	) {
		FabricRenderState fabricState = (FabricRenderState) state;
		float partialTick = fabricState.getDataOrDefault(PARTIAL_TICK_KEY, 0.0F);

		MJClientCombo.Entry combo = MJClientCombo.get(state.id);
		if (combo != null) {
			float p = combo.progress(partialTick);
			switch (combo.phase) {
				case MJAerialComboManager.PHASE_GRAB -> {
					// Aggressive Spider-Man forward lunge lean
					poseStack.translate(0.0F, 0.9F, 0.0F);
					poseStack.rotateDegrees(Axis.XP, -14.0F * p);
					poseStack.translate(0.0F, -0.9F, 0.0F);
				}
				case MJAerialComboManager.PHASE_KICK_LAUNCH -> {
					// Full blazing 360-degree Spider-Man acrobatic frontflip + rising twist!
					float ease = 1.0F - (1.0F - p) * (1.0F - p);
					poseStack.translate(0.0F, 0.95F, 0.0F);
					poseStack.rotateDegrees(Axis.XP, -360.0F * ease);
					poseStack.rotateDegrees(Axis.ZP, Mth.sin(p * Mth.PI) * 16.0F);
					poseStack.translate(0.0F, -0.95F, 0.0F);
				}
				case MJAerialComboManager.PHASE_VAULT_OVER -> {
					// Classic mid-air Spider-Man crouched perch leaning down toward target
					float tilt = Mth.lerp(p, 15.0F, -36.0F);
					poseStack.translate(0.0F, 0.9F, 0.0F);
					poseStack.rotateDegrees(Axis.XP, tilt);
					poseStack.translate(0.0F, -0.9F, 0.0F);
				}
				case MJAerialComboManager.PHASE_WEB_YANK -> {
					// Dramatic Spider-Man arched-back power pull hauling dual silk strands!
					float pull = Mth.sin(Math.min(1.0F, p * 1.25F) * Mth.HALF_PI);
					float arch = Mth.lerp(pull, -30.0F, 34.0F);
					poseStack.translate(0.0F, 0.95F, 0.0F);
					poseStack.rotateDegrees(Axis.XP, arch);
					poseStack.translate(0.0F, -0.95F, 0.0F);
				}
				case MJAerialComboManager.PHASE_METEOR_SLAM -> {
					// Explosive boot-first Spider-Man overhead axe-kick / meteor dropkick plunge!
					poseStack.translate(0.0F, 0.9F, 0.0F);
					poseStack.rotateDegrees(Axis.XP, 48.0F);
					poseStack.rotateDegrees(Axis.ZP, Mth.sin(state.ageInTicks * 0.9F) * 8.0F);
					poseStack.translate(0.0F, -0.9F, 0.0F);
				}
				case MJAerialComboManager.PHASE_LAND_POSE -> {
					// Iconic low 3-point Spider-Man superhero landing crouch!
					float settle = 1.0F - (1.0F - p) * (1.0F - p);
					poseStack.translate(0.0F, -0.28F * settle, 0.0F);
					poseStack.translate(0.0F, 0.85F, 0.0F);
					poseStack.rotateDegrees(Axis.XP, -20.0F * settle);
					poseStack.translate(0.0F, -0.85F, 0.0F);
				}
				default -> {
				}
			}
			return;
		}

		// Dynamic Spider-Man body lean & banking while swinging on spider silk
		if (MJClientGrapple.isPlayerGrappling(state.id)) {
			float pitch = fabricState.getDataOrDefault(SWING_PITCH_KEY, 0.0F);
			float roll = fabricState.getDataOrDefault(SWING_ROLL_KEY, 0.0F);
			if (Math.abs(pitch) > 0.5F || Math.abs(roll) > 0.5F) {
				poseStack.translate(0.0F, 0.95F, 0.0F);
				poseStack.rotateDegrees(Axis.XP, pitch);
				poseStack.rotateDegrees(Axis.ZP, roll);
				poseStack.translate(0.0F, -0.95F, 0.0F);
			}
		}
	}
}
