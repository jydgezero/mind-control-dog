package com.mindcontroldog.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Allows immediately clearing residual cobweb slowdown ({@code stuckSpeedMultiplier})
 * when launching or stepping through the Spider-Man aerial slam combo.
 */
@Mixin(Entity.class)
public interface EntityAccessor {
	@Accessor("stuckSpeedMultiplier")
	void mindcontroldog$setStuckSpeedMultiplier(Vec3 multiplier);
}
