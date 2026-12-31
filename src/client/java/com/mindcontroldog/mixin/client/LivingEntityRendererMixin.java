package com.mindcontroldog.mixin.client;

import com.mindcontroldog.mj.MJAerialComboManager;
import com.mindcontroldog.mj.MJClientCombo;
import com.mindcontroldog.mj.WebBoundHelper;
import com.mindcontroldog.mj.WebCocoonRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders:
 * 1. The 3D coiled white spider-silk cocoon ("蛛丝围困") around ANY bound LivingEntity.
 * 2. Dual taut glowing white spider-silk strands from both of the player's hands to the cocooned
 *    target during the Spider-Man aerial slam combo's GRAB and WEB_YANK phases.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState> {
	@Unique
	private static final RenderStateDataKey<Boolean> WEB_BOUND_KEY = RenderStateDataKey.create();
	@Unique
	private static final RenderStateDataKey<Vec3[][]> COMBO_STRANDS_KEY = RenderStateDataKey.create();

	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
		at = @At("TAIL")
	)
	private void mindcontroldog$extractWebBoundState(T entity, S state, float partialTick, CallbackInfo ci) {
		FabricRenderState fabricState = (FabricRenderState) state;
		fabricState.setData(WEB_BOUND_KEY, WebBoundHelper.isVisuallyBound(entity));

		Vec3[][] strands = null;
		if (entity instanceof Player player) {
			MJClientCombo.Entry combo = MJClientCombo.get(player.getId());
			if (combo != null
				&& (combo.phase == MJAerialComboManager.PHASE_GRAB || combo.phase == MJAerialComboManager.PHASE_WEB_YANK)) {
				Entity targetEntity = player.level().getEntity(combo.targetId);
				if (targetEntity instanceof LivingEntity target && target.isAlive()) {
					Vec3 playerFeet = player.getPosition(partialTick);
					Vec3 targetCenter = target.getPosition(partialTick).add(0.0D, target.getBbHeight() * 0.55D, 0.0D);
					Vec3 targetRel = targetCenter.subtract(playerFeet);

					float bodyYaw = Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
					double sin = Math.sin(bodyYaw);
					double cos = Math.cos(bodyYaw);
					double handY = combo.phase == MJAerialComboManager.PHASE_WEB_YANK ? 1.25D : 1.32D;
					double fwd = combo.phase == MJAerialComboManager.PHASE_WEB_YANK ? 0.25D : 0.52D;
					double sideSpan = 0.42D;

					Vec3 rightHand = new Vec3(-cos * sideSpan - sin * fwd, handY, -sin * sideSpan + cos * fwd);
					Vec3 leftHand = new Vec3(cos * sideSpan - sin * fwd, handY, sin * sideSpan + cos * fwd);
					Vec3 targetRight = targetRel.add(-cos * 0.22D, 0.14D, -sin * 0.22D);
					Vec3 targetLeft = targetRel.add(cos * 0.22D, -0.08D, sin * 0.22D);
					strands = new Vec3[][] {
						{rightHand, targetRight},
						{leftHand, targetLeft}
					};
				}
			}
		}
		fabricState.setData(COMBO_STRANDS_KEY, strands);
	}

	@Inject(
		method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At("TAIL")
	)
	private void mindcontroldog$submitWebBoundAndStrands(
		S state,
		PoseStack poseStack,
		SubmitNodeCollector collector,
		CameraRenderState camera,
		CallbackInfo ci
	) {
		FabricRenderState fabricState = (FabricRenderState) state;
		if (Boolean.TRUE.equals(fabricState.getDataOrDefault(WEB_BOUND_KEY, Boolean.FALSE))) {
			WebCocoonRenderer.submitCocoon(state, poseStack, collector);
		}
		Vec3[][] strands = fabricState.getData(COMBO_STRANDS_KEY);
		if (strands != null) {
			WebCocoonRenderer.submitDualSilkStrands(state, poseStack, collector, strands);
		}
	}
}
