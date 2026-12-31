package com.mindcontroldog.mixin.client;

import com.mindcontroldog.mj.MJClientCombo;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses WASD / Jump / Sneak / Sprint keyboard movement drift while the local player is
 * executing the choreographed Spider-Man aerial slam combo so user keyholds never fight the combo arc.
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
	@Inject(method = "tick", at = @At("TAIL"))
	private void mindcontroldog$lockInputDuringAerialCombo(CallbackInfo ci) {
		if (MJClientCombo.isLocalPlayerInCombo()) {
			this.keyPresses = Input.EMPTY;
			this.moveVector = Vec2.ZERO;
		}
	}
}
