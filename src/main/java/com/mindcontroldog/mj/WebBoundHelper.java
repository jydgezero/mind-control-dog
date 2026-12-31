package com.mindcontroldog.mj;

import com.mindcontroldog.MindControlDogMod;
import com.mindcontroldog.registry.ModEffects;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Tracks and syncs the "蛛丝围困" (Web Bound) state to all clients so any bound LivingEntity
 * renders a snug 3D spider-silk cocoon around its body, even on remote clients where vanilla
 * active MobEffects are not synced.
 */
public final class WebBoundHelper {
	public static final AttachmentType<Boolean> BOUND_ATTACHMENT = AttachmentRegistry.create(
		MindControlDogMod.id("web_bound_visual"),
		builder -> builder.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all())
	);

	private static final Map<ServerLevel, Set<UUID>> TRACKED = new WeakHashMap<>();

	private WebBoundHelper() {
	}

	public static void init() {
		// Triggers static registration of BOUND_ATTACHMENT.
	}

	public static boolean isVisuallyBound(LivingEntity entity) {
		return ((AttachmentTarget) entity).getAttachedOrElse(BOUND_ATTACHMENT, false)
			|| entity.hasEffect(ModEffects.WEB_BOUND);
	}

	public static void markBound(LivingEntity entity) {
		if (!((AttachmentTarget) entity).getAttachedOrElse(BOUND_ATTACHMENT, false)) {
			((AttachmentTarget) entity).setAttached(BOUND_ATTACHMENT, true);
		}
		if (entity.level() instanceof ServerLevel level) {
			TRACKED.computeIfAbsent(level, k -> new HashSet<>()).add(entity.getUUID());
		}
	}

	public static void apply(ServerLevel level, LivingEntity target, int durationTicks) {
		if (!target.isAlive() || durationTicks <= 0) {
			return;
		}
		target.addEffect(new MobEffectInstance(ModEffects.WEB_BOUND, durationTicks, 0, false, true, true));
		markBound(target);
		if (target instanceof Mob mob) {
			mob.getNavigation().stop();
		}
		Vec3 vel = target.getDeltaMovement();
		target.setDeltaMovement(0.0D, Math.min(0.0D, vel.y), 0.0D);
		target.syncVelocity = true;

		// Dramatic spiraling silk-cocoon snap visual + audio
		double r = Math.max(0.45D, target.getBbWidth() * 0.65D);
		for (int i = 0; i < 20; i++) {
			double t = i / 20.0D;
			double angle = t * Math.PI * 6.0D;
			double px = target.getX() + Math.cos(angle) * r;
			double py = target.getY() + target.getBbHeight() * (0.12D + 0.78D * t);
			double pz = target.getZ() + Math.sin(angle) * r;
			level.sendParticles(WebShooter.THREAD, px, py, pz, 1, 0.02D, 0.02D, 0.02D, 0.0D);
		}
		level.playSound(
			null,
			target.getX(),
			target.getY() + target.getBbHeight() * 0.5D,
			target.getZ(),
			SoundEvents.SPIDER_STEP,
			SoundSource.PLAYERS,
			1.15F,
			1.35F
		);
	}

	public static void clear(ServerLevel level, LivingEntity target, boolean shatterParticles) {
		target.removeEffect(ModEffects.WEB_BOUND);
		if (((AttachmentTarget) target).getAttachedOrElse(BOUND_ATTACHMENT, false)) {
			((AttachmentTarget) target).setAttached(BOUND_ATTACHMENT, false);
		}
		Set<UUID> set = TRACKED.get(level);
		if (set != null) {
			set.remove(target.getUUID());
		}
		if (shatterParticles) {
			Vec3 center = target.getBoundingBox().getCenter();
			for (int i = 0; i < 18; i++) {
				double angle = (Math.PI * 2.0D * i) / 18.0D;
				double r = Math.max(0.5D, target.getBbWidth() * 0.7D);
				level.sendParticles(
					WebShooter.THREAD,
					center.x + Math.cos(angle) * r,
					center.y + (level.getRandom().nextDouble() - 0.5D) * target.getBbHeight() * 0.6D,
					center.z + Math.sin(angle) * r,
					2,
					0.12D,
					0.12D,
					0.12D,
					0.06D
				);
			}
			level.sendParticles(ParticleTypes.CLOUD, center.x, center.y, center.z, 12, 0.45D, 0.45D, 0.45D, 0.08D);
		}
	}

	public static void tick(ServerLevel level) {
		Set<UUID> set = TRACKED.get(level);
		if (set == null || set.isEmpty()) {
			return;
		}
		Iterator<UUID> it = set.iterator();
		while (it.hasNext()) {
			UUID uuid = it.next();
			Entity entity = level.getEntity(uuid);
			if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
				it.remove();
				continue;
			}
			if (!living.hasEffect(ModEffects.WEB_BOUND)) {
				if (((AttachmentTarget) living).getAttachedOrElse(BOUND_ATTACHMENT, false)) {
					((AttachmentTarget) living).setAttached(BOUND_ATTACHMENT, false);
				}
				it.remove();
			}
		}
	}
}
