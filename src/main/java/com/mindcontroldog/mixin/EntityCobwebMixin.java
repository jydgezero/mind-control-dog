package com.mindcontroldog.mixin;

import com.mindcontroldog.mj.MJAerialComboManager;
import com.mindcontroldog.mj.MJPack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents cobwebs from slowing down players holding MJ's Dominant Hand (`mj_hand`)
 * or any entity currently participating in the Spider-Man aerial slam combo, so right-click
 * cobwebs never kill 95% of upward launch/slam velocity or trigger server rubberbanding.
 */
@Mixin(Entity.class)
public abstract class EntityCobwebMixin {
	@Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
	private void mindcontroldog$ignoreCobwebForSpiderManAndCombo(
		BlockState state,
		Vec3 motionMultiplier,
		CallbackInfo ci
	) {
		if (!state.is(Blocks.COBWEB)) {
			return;
		}
		Entity self = (Entity) (Object) this;
		if (self instanceof Player player
			&& (player.getMainHandItem().is(MJPack.HAND) || player.getOffhandItem().is(MJPack.HAND))) {
			ci.cancel();
			return;
		}
		if (MJAerialComboManager.isEntityInCombo(self)) {
			ci.cancel();
		}
	}
}
