package com.mindcontroldog.effect;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.mj.MJAerialComboManager;
import com.mindcontroldog.mj.WebBoundHelper;
import com.mindcontroldog.mj.WebShooter;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * "蛛丝围困" (Web Bound) status effect:
 * - Wraps the target tightly in 3D spider-silk bindings (synced to all clients via {@link WebBoundHelper}).
 * - Completely immobilizes the target for the duration (zero movement speed, jump strength, flying speed,
 *   navigation, and horizontal velocity) unless currently being choreographed by the Spider-Man aerial slam combo.
 */
public class WebBoundMobEffect extends MobEffect {
	public static final int RIGHT_CLICK_DURATION_TICKS = 60; // exact 3 seconds

	public WebBoundMobEffect() {
		super(MobEffectCategory.HARMFUL, 0xEDF5FF);
		this.addAttributeModifier(
			Attributes.MOVEMENT_SPEED,
			MindControlDogMod.id("web_bound_speed"),
			-1.0D,
			AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
		);
		this.addAttributeModifier(
			Attributes.JUMP_STRENGTH,
			MindControlDogMod.id("web_bound_jump"),
			-1.0D,
			AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
		);
		this.addAttributeModifier(
			Attributes.FLYING_SPEED,
			MindControlDogMod.id("web_bound_flying"),
			-1.0D,
			AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
		);
	}

	@Override
	public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
		return true;
	}

	@Override
	public void onEffectStarted(LivingEntity entity, int amplifier) {
		WebBoundHelper.markBound(entity);
	}

	@Override
	public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
		WebBoundHelper.markBound(entity);

		// Emit spiraling spider-silk tension wisps around the cocooned target
		if (entity.tickCount % 4 == 0) {
			double angle = (entity.tickCount * 0.65D) % (Math.PI * 2.0D);
			double r = entity.getBbWidth() * 0.58D;
			double yOff = entity.getBbHeight() * (0.25D + 0.55D * ((entity.tickCount % 16) / 16.0D));
			level.sendParticles(
				WebShooter.THREAD,
				entity.getX() + Math.cos(angle) * r,
				entity.getY() + yOff,
				entity.getZ() + Math.sin(angle) * r,
				1,
				0.02D,
				0.02D,
				0.02D,
				0.0D
			);
		}

		// Allow MJAerialComboManager to launch/yank/slam the cocooned entity freely
		if (MJAerialComboManager.isTargetInCombo(entity.getUUID())) {
			return true;
		}

		if (entity instanceof Mob mob) {
			mob.getNavigation().stop();
		}

		Vec3 vel = entity.getDeltaMovement();
		double clampedY = entity.isNoGravity() ? 0.0D : Math.min(0.0D, vel.y);
		if (Math.abs(vel.x) > 1.0E-4D || Math.abs(vel.z) > 1.0E-4D || vel.y > 1.0E-4D) {
			entity.setDeltaMovement(0.0D, clampedY, 0.0D);
			entity.syncVelocity = true;
			if (entity instanceof ServerPlayer sp) {
				sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
			}
		}
		return true;
	}
}
