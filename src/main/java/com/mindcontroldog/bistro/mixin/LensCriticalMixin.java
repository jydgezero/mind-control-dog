package com.mindcontroldog.bistro.mixin;

import com.mindcontroldog.bistro.LensItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class LensCriticalMixin {
	@Inject(method = "canCriticalAttack", at = @At("HEAD"), cancellable = true)
	private void lensCritical(Entity target, CallbackInfoReturnable<Boolean> result) {
		if (target instanceof LivingEntity && ((Player)(Object)this).hasEffect(LensItem.AP)) {
			result.setReturnValue(true);
		}
	}
}
