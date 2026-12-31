package com.mindcontroldog.mixin.client;

import com.mindcontroldog.mj.MJClientGrapple;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Suppresses vanilla left-click block breaking / melee swinging while holding MJ's Dominant Hand
 * (`mj_hand`) so holding left-click cleanly activates and sustains spider-silk grappling.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void mindcontroldog$interceptMjGrappleStart(CallbackInfoReturnable<Boolean> cir) {
		Minecraft self = (Minecraft) (Object) this;
		if (MJClientGrapple.shouldSuppressVanillaAttack(self)) {
			MJClientGrapple.onAttackPressed(self);
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void mindcontroldog$interceptMjGrappleHold(boolean leftClick, CallbackInfo ci) {
		Minecraft self = (Minecraft) (Object) this;
		if (leftClick && MJClientGrapple.shouldSuppressVanillaAttack(self)) {
			ci.cancel();
		}
	}
}
